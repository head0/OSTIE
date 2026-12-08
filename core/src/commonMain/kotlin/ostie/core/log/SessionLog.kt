package ostie.core.log

import ostie.core.EventId
import ostie.core.EventLog

/**
 * The session log (F-22): a readable record of what this device saw, one text line per entry.
 * Format and rules: `docs/formats/session-log.md`.
 *
 * It is not the session: it only reads the journal, and clearing or rolling it changes nothing there.
 *
 * Size cap. The log never drops a line on its own. When its size reaches 90 % of the cap, `onNearlyFull`
 * is called once and [warningUp] stays true until the user chooses: [keepRolling] (the oldest lines are
 * dropped from then on) or [saveAndStartFresh]. Until then every new line is kept, even past the cap.
 *
 * `wallClock` gives the time in milliseconds since 1970, as for `HybridClock`.
 * Not thread-safe, like the rest of the core (D-21).
 */
class SessionLog(
    private val wallClock: () -> Long,
    val capBytes: Int = DEFAULT_CAP_BYTES,
    private val onNearlyFull: () -> Unit = {},
) {
    private val lines = ArrayDeque<String>()
    private var linesBytes = 0

    /** Says how many lines rolling has dropped; kept apart because it is rewritten at each drop. */
    private var rollMarker: String? = null
    private var dropped = 0
    private var firstDropMillis = 0L

    private val logged = HashSet<EventId>()
    private val view = JournalView()
    private var warned = false

    /** True once the user chose to keep rolling, until the log is cleared or started fresh. */
    var isRolling = false
        private set

    init {
        require(capBytes >= MIN_CAP_BYTES) { "A session log needs a cap of at least $MIN_CAP_BYTES bytes" }
    }

    /** Size of [text] in UTF-8 bytes. */
    val sizeBytes: Int get() = HEADER_BYTES + (rollMarker?.let { bytesOf(it) } ?: 0) + linesBytes

    /** True while the log is nearly full, or over its cap, and waits for the user's choice. */
    val warningUp: Boolean get() = warned && !isRolling

    /**
     * Writes one line for each event of the journal not logged yet, oldest stamp first.
     * Returns how many there were.
     */
    fun logNewEvents(journal: EventLog): Int {
        val new = journal.missingFrom(logged)
        for (event in new) {
            logged += event.id
            append(SessionLogFormat.edit(wallClock(), event, view.describe(event)))
        }
        return new.size
    }

    fun logPacket(packet: PacketEntry) {
        append(SessionLogFormat.packet(wallClock(), packet))
    }

    /** Every line but the header, in the order of the text. */
    fun lines(): List<String> = listOfNotNull(rollMarker) + lines

    /** The whole log as text, ready to be shown or exported. */
    fun text(): String =
        buildString {
            append(SessionLogFormat.HEADER).append('\n')
            // Named in full: inside buildString a bare lines() would be the text being built, cut into lines.
            for (line in this@SessionLog.lines()) append(line).append('\n')
        }

    /** Choice 1: from now on the oldest lines are dropped so that the log stays within its cap. */
    fun keepRolling() {
        isRolling = true
        roll()
    }

    /** Choice 2: returns the whole text, for the caller to save, and starts the log again. */
    fun saveAndStartFresh(): String {
        val saved = text()
        val handedOver = lines().size
        reset()
        append(SessionLogFormat.freshStart(wallClock(), handedOver))
        return saved
    }

    /** Empties the log. The journal is not touched, and the edits already logged are not written again. */
    fun clear() {
        val removed = lines().size
        reset()
        append(SessionLogFormat.cleared(wallClock(), removed))
    }

    private fun reset() {
        lines.clear()
        linesBytes = 0
        rollMarker = null
        dropped = 0
        isRolling = false
        warned = false
    }

    private fun append(line: String) {
        lines.addLast(line)
        linesBytes += bytesOf(line)
        if (isRolling) {
            roll()
        } else if (!warned && sizeBytes >= capBytes.toLong() * WARNING_PERCENT / 100) {
            warned = true
            onNearlyFull()
        }
    }

    /** Drops the oldest lines until the text fits. The newest line always stays: [MIN_CAP_BYTES] has room for it. */
    private fun roll() {
        while (sizeBytes > capBytes && lines.size > 1) {
            linesBytes -= bytesOf(lines.removeFirst())
            val now = wallClock()
            if (dropped == 0) firstDropMillis = now
            dropped++
            rollMarker = SessionLogFormat.rolled(now, dropped, firstDropMillis)
        }
    }

    /** UTF-8 size of a line with its line feed. */
    private fun bytesOf(line: String): Int = line.encodeToByteArray().size + 1

    companion object {
        /**
         * F-22 allows 5 MB for a full day; a measured full day takes about two thirds of it
         * (`SessionLogBudgetTest`), so the default cap holds a day without the warning.
         */
        const val DEFAULT_CAP_BYTES = 5_000_000

        /** Room for the header, the roll marker and one line of the greatest length, whatever its characters. */
        const val MIN_CAP_BYTES = 4_096

        private const val WARNING_PERCENT = 90
        private const val HEADER_BYTES = SessionLogFormat.HEADER.length + 1
    }
}
