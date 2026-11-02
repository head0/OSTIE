package ostie.core

/**
 * Journal d'événements d'une session, en mémoire.
 *
 * Ajouter deux fois le même événement ne change rien : c'est ce qui rend la réception
 * sur radio fiable (doublons, retransmissions, désordre).
 */
class EventLog {
    private val byId = LinkedHashMap<EventId, Event>()

    val size: Int get() = byId.size

    /** Ajoute l'événement. Renvoie `false` s'il était déjà connu. */
    @Synchronized
    fun add(event: Event): Boolean {
        if (event.id in byId) return false
        byId[event.id] = event
        return true
    }

    /** Ajoute plusieurs événements. Renvoie le nombre de nouveaux. */
    fun addAll(events: Iterable<Event>): Int = events.count { add(it) }

    operator fun contains(id: EventId): Boolean = id in byId

    /** Tous les événements, dans l'ordre de leurs horodatages. */
    @Synchronized
    fun events(): List<Event> = byId.values.sortedBy { it.stamp }

    @Synchronized
    fun ids(): Set<EventId> = byId.keys.toSet()

    /** Ce que l'autre n'a pas, à partir de la liste de ce qu'il connaît : base de la synchronisation. */
    @Synchronized
    fun missingFrom(known: Set<EventId>): List<Event> =
        byId.values.filter { it.id !in known }.sortedBy { it.stamp }
}
