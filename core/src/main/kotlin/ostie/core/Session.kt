package ostie.core

/**
 * Une session : une zone explorée, ses objets, son journal.
 *
 * En solo, c'est un carnet. En groupe, c'est la même chose, avec des événements qui arrivent
 * d'autres appareils via [receive]. Rien ne change dans le modèle entre les deux : c'est le
 * principe « solo conçu comme déjà partagé ».
 */
class Session(
    val id: SessionId,
    val me: AuthorId,
    private val clock: HybridClock = HybridClock(me),
    val log: EventLog = EventLog(),
) {
    /** État courant. Recalculé à chaque appel ; à rendre incrémental quand le volume le demandera. */
    fun state(): SessionState = SessionState.from(log.events())

    fun rename(name: String) {
        append(EventTypes.SESSION_META, null, mapOf(Fields.NAME to name))
    }

    /** Crée un objet. Perso par défaut : rien ne sort de l'appareil sans décision explicite. */
    fun createObject(
        kind: String,
        fields: Map<String, String> = emptyMap(),
        visibility: Visibility = Visibility.PERSO,
    ): ObjectId {
        val id = ObjectId.new()
        append(EventTypes.CREATE, id, fields + mapOf(Fields.KIND to kind, Fields.VISIBILITY to visibility.code))
        return id
    }

    /** Modifie des champs. Une valeur vide efface le champ. */
    fun update(id: ObjectId, fields: Map<String, String>) {
        require(Fields.KIND !in fields) { "Le type d'un objet ne change pas" }
        append(EventTypes.UPDATE, id, fields)
    }

    fun setVisibility(id: ObjectId, visibility: Visibility) {
        update(id, mapOf(Fields.VISIBILITY to visibility.code))
    }

    fun delete(id: ObjectId) {
        append(EventTypes.DELETE, id, emptyMap())
    }

    /**
     * Ajoute un événement d'un type propre à un module (voir le registre de modules).
     * Le cœur le conserve et le relaie sans le comprendre.
     */
    fun appendCustom(type: String, objectId: ObjectId? = null, fields: Map<String, String> = emptyMap()): Event {
        require(type !in EventTypes.generic) { "Utiliser les méthodes dédiées pour '$type'" }
        return append(type, objectId, fields)
    }

    /**
     * Intègre des événements reçus (autre appareil, fichier importé).
     * Les doublons et les événements d'une autre session sont ignorés.
     * Renvoie le nombre d'événements nouveaux.
     */
    fun receive(events: Iterable<Event>): Int {
        val mine = events.filter { it.session == id }
        mine.forEach { clock.observe(it.stamp) }
        return log.addAll(mine)
    }

    /**
     * Événements que l'on a le droit d'envoyer : jamais ceux d'un objet perso.
     *
     * La visibilité prise en compte est la visibilité actuelle. Un objet passé de perso à
     * partageable part avec tout son historique ; un objet repassé en perso n'envoie plus rien,
     * mais ce qui a déjà été envoyé ne peut pas être repris.
     */
    fun shareableEvents(): List<Event> {
        val state = state()
        return log.events().filter { e ->
            val objectId = e.objectId
            objectId == null || state.visibilityOf(objectId) == Visibility.PARTAGE
        }
    }

    private fun append(type: String, objectId: ObjectId?, fields: Map<String, String>): Event {
        val event = Event(EventId.new(), id, clock.now(), type, objectId, fields)
        log.add(event)
        return event
    }

    companion object {
        fun create(name: String, me: AuthorId, clock: HybridClock = HybridClock(me)): Session =
            Session(SessionId.new(), me, clock).also { it.rename(name) }
    }
}
