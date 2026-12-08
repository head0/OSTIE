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
 * Who has authority over an object, that is who may share it, take it back (D-36) or delete it
 * (D-42): its creator, the author of its creation event. `creator` is `null` as long as that event
 * has not arrived: nobody has authority then, the object stays private and cannot be deleted.
 *
 * The one place to extend when groups get roles: "or `author` is the leader of the group".
 */
internal fun hasAuthority(
    author: AuthorId,
    creator: AuthorId?,
): Boolean = author == creator

/**
 * State of a session, rebuilt from its journal.
 *
 * Merge rules, chosen so that the order in which events arrive never changes the result (D-05):
 * - each field keeps the value of the most recent event ([Stamp]);
 * - except `visibility`: only what the object's creator wrote counts ([hasAuthority]), the rest is ignored;
 * - an object its creator has taken back (private again) is not shown on the other devices (D-35);
 * - a deletion is final, but only the object's creator deletes it: any other deletion is ignored (D-42);
 * - an unknown event type is counted but ignored (it stays in the journal and is relayed).
 */
class SessionState private constructor(
    val objects: Map<ObjectId, MapObject>,
    val meta: Map<String, String>,
    /** Visibility of every known object, deleted ones included: used to filter before sending. */
    private val visibilities: Map<ObjectId, Visibility>,
    val deleted: Set<ObjectId>,
    val unknownEvents: Int,
    /**
     * Objects made by someone else that are private: taken back by their creator, or their creation
     * has not arrived yet. They are in the journal but not in [objects].
     */
    val withdrawn: Set<ObjectId>,
    private val creators: Map<ObjectId, AuthorId>,
    private val withdrawals: Map<ObjectId, EventId>,
) {
    val name: String? get() = meta[Fields.NAME]

    fun visibilityOf(id: ObjectId): Visibility = visibilities[id] ?: Visibility.PRIVATE

    /** The author of the object's creation event, `null` if that event is not in the journal. */
    fun creatorOf(id: ObjectId): AuthorId? = creators[id]

    /**
     * Whether an event may leave the device (F-17):
     * - an event about no object: yes;
     * - an event of a shared object: yes, the whole history;
     * - of a private object: no, except the one event by which its creator took it back after having
     *   shared it, and only if that event holds nothing but the visibility (D-35).
     */
    fun maySend(event: Event): Boolean {
        val id = event.objectId ?: return true
        return visibilityOf(id) == Visibility.SHARED || withdrawals[id] == event.id
    }

    companion object {
        private class Acc {
            val values = HashMap<String, Pair<String, Stamp>>()

            /** Who wrote a deletion: whether one of them had the authority is only known at the end. */
            val deletedBy = HashSet<AuthorId>()
            var creator: Stamp? = null
            var last: Stamp? = null

            /** Every event that writes the visibility: who may decide is only known once all are read. */
            val visibilityWrites = ArrayList<Event>()
        }

        /** The state as the journal gives it, nothing hidden: what the device of nobody in particular sees. */
        fun from(events: Iterable<Event>): SessionState = from(events, null)

        /**
         * The state as `viewer`'s device shows it: private objects made by someone else are left out
         * ([withdrawn]). `null` hides nothing.
         */
        fun from(
            events: Iterable<Event>,
            viewer: AuthorId?,
        ): SessionState {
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
                        if (Fields.VISIBILITY in e.fields) acc.visibilityWrites += e
                        if (e.type == EventTypes.CREATE) {
                            val c = acc.creator
                            if (c == null || e.stamp < c) acc.creator = e.stamp
                        }
                        val l = acc.last
                        if (l == null || e.stamp > l) acc.last = e.stamp
                    }

                    EventTypes.DELETE -> {
                        val id = e.objectId ?: continue
                        accs.getOrPut(id) { Acc() }.deletedBy += e.author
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
            val withdrawn = HashSet<ObjectId>()
            val creators = HashMap<ObjectId, AuthorId>()
            val withdrawals = HashMap<ObjectId, EventId>()
            for ((id, acc) in accs) {
                val creatorId = acc.creator?.author
                if (creatorId != null) creators[id] = creatorId
                val decisions = acc.visibilityWrites.filter { hasAuthority(it.author, creatorId) }
                val decision = decisions.maxByOrNull { it.stamp }
                val visibility = Visibility.from(decision?.fields?.get(Fields.VISIBILITY))
                visibilities[id] = visibility
                // The event that took a once-shared object back may be sent, so the others learn it. Only if
                // it says nothing else: what else it holds was written for a private object.
                if (
                    decision != null &&
                    decision.type == EventTypes.UPDATE &&
                    decision.fields == mapOf(Fields.VISIBILITY to Visibility.PRIVATE.code) &&
                    decisions.any { it.fields[Fields.VISIBILITY] == Visibility.SHARED.code }
                ) {
                    withdrawals[id] = decision.id
                }
                if (acc.deletedBy.any { hasAuthority(it, creatorId) }) {
                    deleted += id
                    continue
                }
                if (viewer != null && visibility == Visibility.PRIVATE && viewer != creatorId) {
                    withdrawn += id
                    continue
                }
                // The visibility shown is the one decided above, not the last one anybody wrote.
                acc.values[Fields.VISIBILITY]?.let { acc.values[Fields.VISIBILITY] = visibility.code to it.second }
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
                withdrawn = withdrawn,
                creators = creators,
                withdrawals = withdrawals,
            )
        }
    }
}
