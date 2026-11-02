package ostie.core.io

import ostie.core.AuthorId
import ostie.core.Event
import ostie.core.EventId
import ostie.core.ObjectId
import ostie.core.Session
import ostie.core.SessionId
import ostie.core.Stamp

/**
 * Fichier de session `.ostie` : une ligne d'en-tête, puis un événement JSON par ligne.
 *
 * Sert à deux choses en V0.1 : sauvegarder ses propres sessions, et transmettre une session
 * sans réseau (messagerie, clé USB). Lisible à l'œil, et un fichier tronqué reste exploitable
 * jusqu'à la dernière ligne complète.
 */
object SessionFile {
    const val FORMAT = "ostie-session"
    const val VERSION = "1"

    fun encodeEvent(e: Event): String = MiniJson.write(
        linkedMapOf(
            "id" to e.id.value,
            "session" to e.session.value,
            "stamp" to e.stamp.encode(),
            "type" to e.type,
            "object" to e.objectId?.value,
            "fields" to e.fields,
        ),
    )

    fun decodeEvent(line: String): Event {
        val m = MiniJson.read(line)
        fun str(key: String): String = m[key] as? String ?: throw IllegalArgumentException("Champ '$key' manquant")

        @Suppress("UNCHECKED_CAST")
        val fields = (m["fields"] as? Map<String, Any?>).orEmpty()
            .mapValues { it.value as? String ?: throw IllegalArgumentException("Champ '${it.key}' non texte") }
        return Event(
            id = EventId(str("id")),
            session = SessionId(str("session")),
            stamp = Stamp.decode(str("stamp")),
            type = str("type"),
            objectId = (m["object"] as? String)?.let(::ObjectId),
            fields = fields,
        )
    }

    /**
     * Sauvegarde complète, objets perso compris : pour soi uniquement.
     */
    fun backup(session: Session): String = write(session.id, session.log.events())

    /**
     * Export pour transmettre : seulement les objets partageables. Un objet perso ne quitte
     * jamais l'appareil par ce chemin.
     */
    fun export(session: Session): String = write(session.id, session.shareableEvents())

    /**
     * Relit un fichier. `me` est l'identité de l'appareil qui l'ouvre : on peut ainsi
     * continuer à travailler dans une session reçue de quelqu'un d'autre.
     */
    fun read(text: String, me: AuthorId): Session {
        val lines = text.lineSequence().filter { it.isNotBlank() }.iterator()
        require(lines.hasNext()) { "Fichier vide" }
        val header = MiniJson.read(lines.next())
        require(header["format"] == FORMAT) { "Ce n'est pas un fichier de session OSTIE" }
        require(header["version"] == VERSION) { "Version de fichier non gérée : ${header["version"]}" }
        val sessionId = SessionId(header["session"] as? String ?: throw IllegalArgumentException("Session manquante"))
        val session = Session(sessionId, me)
        val events = buildList { lines.forEach { add(decodeEvent(it)) } }
        session.receive(events)
        return session
    }

    private fun write(id: SessionId, events: List<Event>): String = buildString {
        append(MiniJson.write(linkedMapOf("format" to FORMAT, "version" to VERSION, "session" to id.value)))
        append('\n')
        for (e in events) {
            append(encodeEvent(e))
            append('\n')
        }
    }
}
