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
    fun state(): SessionState = SessionState.from(log.events(), me)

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
        val visibility = fields[Fields.VISIBILITY]
        if (visibility == null) {
            append(EventTypes.UPDATE, id, fields)
            return
        }
        require(mayDecide(id)) { "Only its creator shares an object or takes it back" }
        // The visibility goes in an event of its own, written first: taking an object back sends that
        // event to the others (D-35), and it must hold nothing else.
        append(EventTypes.UPDATE, id, mapOf(Fields.VISIBILITY to visibility))
        val rest = fields - Fields.VISIBILITY
        if (rest.isNotEmpty()) append(EventTypes.UPDATE, id, rest)
    }

    /**
     * Whether this device may share the object, take it back or delete it (D-36, D-41). For the
     * screens: an action that would be refused should not be offered.
     */
    fun mayDecide(id: ObjectId): Boolean = hasAuthority(me, state().creatorOf(id))

    fun setVisibility(
        id: ObjectId,
        visibility: Visibility,
    ) {
        update(id, mapOf(Fields.VISIBILITY to visibility.code))
    }

    /** Deletes an object for good, for everyone who has it. Only its creator can (D-41). */
    fun delete(id: ObjectId) {
        require(mayDecide(id)) { "Only its creator deletes an object" }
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
     * Events that may be sent: never those of a private object, with one exception (F-17, D-35).
     *
     * The visibility used is the current one, and only the object's creator decides it (D-36).
     * - Shared: every event of the object, its whole history. An object switched from private to
     *   shared, for the first time or again, leaves with all that was written while it was private.
     * - Private: nothing, except, for an object that was shared and has been taken back, the one
     *   event that took it back. It holds only `visibility: private`; with it the other devices stop
     *   showing the object. Nothing written after it is ever sent. What the others already
     *   received stays in their journal: it cannot be taken back.
     * - Other devices pass that event on too, and nothing else of a private object.
     */
    fun shareableEvents(): List<Event> {
        val state = state()
        return log.events().filter(state::maySend)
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
