package ostie.core

/**
 * In-memory journal of a session's events.
 *
 * Adding the same event twice changes nothing: that is what makes reception over radio
 * reliable (duplicates, retransmissions, disorder).
 */
class EventLog {
    private val byId = LinkedHashMap<EventId, Event>()

    val size: Int get() = byId.size

    /** Adds the event. Returns `false` if it was already known. */
    fun add(event: Event): Boolean {
        if (event.id in byId) return false
        byId[event.id] = event
        return true
    }

    /** Adds several events. Returns how many were new. */
    fun addAll(events: Iterable<Event>): Int = events.count { add(it) }

    operator fun contains(id: EventId): Boolean = id in byId

    /** All events, in stamp order. */
    fun events(): List<Event> = byId.values.sortedBy { it.stamp }

    fun ids(): Set<EventId> = byId.keys.toSet()

    /** What the other side lacks, given the list of what it knows: the basis of synchronisation. */
    fun missingFrom(known: Set<EventId>): List<Event> = byId.values.filter { it.id !in known }.sortedBy { it.stamp }
}
