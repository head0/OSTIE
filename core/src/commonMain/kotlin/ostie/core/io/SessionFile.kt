package ostie.core.io

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ostie.core.AuthorId
import ostie.core.Event
import ostie.core.HybridClock
import ostie.core.Session
import ostie.core.SessionId

/**
 * Session file `.ostie`: one header line, then one JSON event per line.
 * Format described in `docs/formats/session-file.md`.
 *
 * Two uses in V0.1: saving one's own sessions, and passing a session on without a network
 * (messaging app, USB stick). One event per line keeps it readable by eye.
 */
object SessionFile {
    const val FORMAT = "ostie-session"
    const val VERSION = "1"

    @Serializable
    private data class Header(
        val format: String,
        val version: String,
        val session: SessionId,
    )

    private val json =
        Json {
            // Every field is always written, so a file reads the same whatever the defaults become.
            encodeDefaults = true
            // A newer app may add fields; an older one must still open the file (CONTRIBUTING, section 6).
            ignoreUnknownKeys = true
        }

    fun encodeEvent(e: Event): String = json.encodeToString(Event.serializer(), e)

    fun decodeEvent(line: String): Event = json.decodeFromString(Event.serializer(), line)

    /** Full backup, private objects included: for oneself only. */
    fun backup(session: Session): String = write(session.id, session.log.events())

    /** Export to pass on: shared objects only. A private object never leaves the device this way (F-17). */
    fun export(session: Session): String = write(session.id, session.shareableEvents())

    /**
     * Reads a file. `me` and `clock` belong to the device opening it, so one can go on
     * working in a session received from someone else.
     */
    fun read(
        text: String,
        me: AuthorId,
        clock: HybridClock,
    ): Session {
        val lines = text.lineSequence().filter { it.isNotBlank() }.iterator()
        require(lines.hasNext()) { "Empty file" }
        val header = json.decodeFromString(Header.serializer(), lines.next())
        require(header.format == FORMAT) { "Not an OSTIE session file" }
        require(header.version == VERSION) { "Unsupported file version: ${header.version}" }
        val session = Session(header.session, me, clock)
        session.receive(lines.asSequence().map(::decodeEvent).toList())
        return session
    }

    private fun write(
        id: SessionId,
        events: List<Event>,
    ): String =
        buildString {
            append(json.encodeToString(Header.serializer(), Header(FORMAT, VERSION, id)))
            append('\n')
            for (e in events) {
                append(encodeEvent(e))
                append('\n')
            }
        }
}
