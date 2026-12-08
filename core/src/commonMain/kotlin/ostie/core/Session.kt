package ostie.core

/**
 * A session: an explored area, its objects, its journal.
 *
 * Solo, it is a notebook. In a group, it is the same thing, with events arriving from
 * other devices through [receive]. Nothing in the model changes between the two:
 * solo is designed as already shared (D-05).
 *
 * Not thread-safe: the app uses each session from a single thread (D-21).
 */
class Session(
    val id: SessionId,
    val me: AuthorId,
    private val clock: HybridClock,
    val log: EventLog = EventLog(),
) {
    /** Current state. Rebuilt on every call; to be made incremental when the volume calls for it. */
    fun state(): SessionState = SessionState.from(log.events())

    fun rename(name: String) {
        append(EventTypes.SESSION_META, null, mapOf(Fields.NAME to name))
    }

    /** Creates an object. Private by default: nothing leaves the device without an explicit choice. */
    fun createObject(
        kind: String,
        fields: Map<String, String> = emptyMap(),
        visibility: Visibility = Visibility.PRIVATE,
    ): ObjectId {
        checkValues(fields)
        val id = ObjectId.new()
        append(EventTypes.CREATE, id, fields + mapOf(Fields.KIND to kind, Fields.VISIBILITY to visibility.code))
        return id
    }

    /** Changes some fields. An empty value clears the field. */
    fun update(
        id: ObjectId,
        fields: Map<String, String>,
    ) {
        require(Fields.KIND !in fields) { "The kind of an object never changes" }
        checkValues(fields)
        append(EventTypes.UPDATE, id, fields)
    }

    fun setVisibility(
        id: ObjectId,
        visibility: Visibility,
    ) {
        update(id, mapOf(Fields.VISIBILITY to visibility.code))
    }

    fun delete(id: ObjectId) {
        append(EventTypes.DELETE, id, emptyMap())
    }

    /**
     * Appends an event of a type owned by a module (see the module registry).
     * The core keeps and relays it without understanding it.
     */
    fun appendCustom(
        type: String,
        objectId: ObjectId? = null,
        fields: Map<String, String> = emptyMap(),
    ): Event {
        require(type !in EventTypes.generic) { "Use the dedicated method for '$type'" }
        return append(type, objectId, fields)
    }

    /**
     * Merges received events (another device, an imported file).
     * Duplicates and events of another session are ignored.
     * Returns the number of new events.
     */
    fun receive(events: Iterable<Event>): Int {
        val mine = events.filter { it.session == id }
        mine.forEach { clock.observe(it.stamp) }
        return log.addAll(mine)
    }

    /**
     * Events that may be sent: never those of a private object.
     *
     * The visibility used is the current one. An object switched from private to shared
     * leaves with its whole history; an object switched back to private sends nothing more,
     * but what was already sent cannot be taken back.
     */
    fun shareableEvents(): List<Event> {
        val state = state()
        return log.events().filter { e ->
            val objectId = e.objectId
            objectId == null || state.visibilityOf(objectId) == Visibility.SHARED
        }
    }

    /** Refuses what this device must never write itself. What others send is read leniently instead. */
    private fun checkValues(fields: Map<String, String>) {
        val photo = fields[Fields.PHOTO]
        require(photo.isNullOrEmpty() || PhotoRef.isValid(photo)) { "A photo reference is 64 lowercase hex digits" }
    }

    private fun append(
        type: String,
        objectId: ObjectId?,
        fields: Map<String, String>,
    ): Event {
        val event = Event(EventId.new(), id, clock.now(), type, objectId, fields)
        log.add(event)
        return event
    }

    companion object {
        fun create(
            name: String,
            me: AuthorId,
            clock: HybridClock,
        ): Session = Session(SessionId.new(), me, clock).also { it.rename(name) }
    }
}
