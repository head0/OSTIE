package ostie.core

/** A map object as it stands after the whole journal has been applied. */
data class MapObject(
    val id: ObjectId,
    val kind: String,
    val fields: Map<String, String>,
    val createdBy: AuthorId,
    val updatedAt: Stamp,
) {
    val visibility: Visibility get() = Visibility.from(fields[Fields.VISIBILITY])
    val name: String? get() = fields[Fields.NAME]
    val lat: Double? get() = fields[Fields.LAT]?.toDoubleOrNull()
    val lon: Double? get() = fields[Fields.LON]?.toDoubleOrNull()

    /** Always one of [Colours]: the default when the field is absent or not known to this version. */
    val colour: String get() = Colours.from(fields[Fields.COLOUR])

    /** `null` when there is no photo, or when the value received is not a well-formed reference. */
    val photo: String? get() = fields[Fields.PHOTO]?.takeIf(PhotoRef::isValid)
}

/**
 * State of a session, rebuilt from its journal.
 *
 * Merge rules, chosen so that the order in which events arrive never changes the result (D-05):
 * - each field keeps the value of the most recent event ([Stamp]);
 * - a deletion is final;
 * - an unknown event type is counted but ignored (it stays in the journal and is relayed).
 */
class SessionState private constructor(
    val objects: Map<ObjectId, MapObject>,
    val meta: Map<String, String>,
    /** Visibility of every known object, deleted ones included: used to filter before sending. */
    private val visibilities: Map<ObjectId, Visibility>,
    val deleted: Set<ObjectId>,
    val unknownEvents: Int,
) {
    val name: String? get() = meta[Fields.NAME]

    fun visibilityOf(id: ObjectId): Visibility = visibilities[id] ?: Visibility.PRIVATE

    companion object {
        private class Acc {
            val values = HashMap<String, Pair<String, Stamp>>()
            var deleted = false
            var creator: Stamp? = null
            var last: Stamp? = null
        }

        fun from(events: Iterable<Event>): SessionState {
            val accs = HashMap<ObjectId, Acc>()
            val meta = HashMap<String, Pair<String, Stamp>>()
            var unknown = 0

            fun applyFields(
                target: MutableMap<String, Pair<String, Stamp>>,
                e: Event,
            ) {
                for ((key, value) in e.fields) {
                    val current = target[key]
                    if (current == null || e.stamp > current.second) target[key] = value to e.stamp
                }
            }

            for (e in events) {
                when (e.type) {
                    EventTypes.CREATE, EventTypes.UPDATE -> {
                        val id = e.objectId ?: continue
                        val acc = accs.getOrPut(id) { Acc() }
                        applyFields(acc.values, e)
                        if (e.type == EventTypes.CREATE) {
                            val c = acc.creator
                            if (c == null || e.stamp < c) acc.creator = e.stamp
                        }
                        val l = acc.last
                        if (l == null || e.stamp > l) acc.last = e.stamp
                    }

                    EventTypes.DELETE -> {
                        val id = e.objectId ?: continue
                        accs.getOrPut(id) { Acc() }.deleted = true
                    }

                    EventTypes.SESSION_META -> {
                        applyFields(meta, e)
                    }

                    else -> {
                        unknown++
                    }
                }
            }

            val objects = LinkedHashMap<ObjectId, MapObject>()
            val visibilities = HashMap<ObjectId, Visibility>()
            val deleted = HashSet<ObjectId>()
            for ((id, acc) in accs) {
                visibilities[id] = Visibility.from(acc.values[Fields.VISIBILITY]?.first)
                if (acc.deleted) {
                    deleted += id
                    continue
                }
                val fields = acc.values.mapValues { it.value.first }.filterValues { it.isNotEmpty() }
                val kind = fields[Fields.KIND] ?: continue
                val creator = acc.creator ?: acc.last ?: continue
                objects[id] = MapObject(id, kind, fields, creator.author, acc.last ?: creator)
            }

            return SessionState(
                objects = objects,
                meta = meta.mapValues { it.value.first }.filterValues { it.isNotEmpty() },
                visibilities = visibilities,
                deleted = deleted,
                unknownEvents = unknown,
            )
        }
    }
}
