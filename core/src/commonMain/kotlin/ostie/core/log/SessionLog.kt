package ostie.core.log

import ostie.core.EventId
import ostie.core.EventLog

/**
 * One segment of the session log: a complete log file on its own (header, then entries).
 * Once a later segment exists, a segment never changes.
 */
class LogSegment internal constructor(
    /** Time of the first line. */
    val startMillis: Long,
) {
    private val lines = ArrayList<String>()

    /** Time of the last line. */
    var endMillis: Long = startMillis
        private set

    /** Size of [text] in UTF-8 bytes. */
    var sizeBytes: Int = bytesOf(SessionLogFormat.HEADER)
        private set

    /** Number of lines, the header not counted. */
    val lineCount: Int get() = lines.size

    /** The name to store this segment under: files then sort by name in the order of time. */
    val fileName: String get() = SessionLogFormat.fileName(startMillis)

    /** Every line but the header. */
    fun lines(): List<String> = lines

    /** The whole segment as text, ready to be shown, stored or exported. */
    fun text(): String =
        buildString {
            append(SessionLogFormat.HEADER).append('\n')
            for (line in lines) append(line).append('\n')
        }

    internal fun add(
        line: String,
        nowMillis: Long,
    ) {
        lines += line
        endMillis = nowMillis
        sizeBytes += bytesOf(line)
    }

    internal companion object {
        /** UTF-8 size of a line with its line feed. */
        fun bytesOf(line: String): Int = line.encodeToByteArray().size + 1
    }
}

/**
 * The session log (F-22): a readable record of what this device saw, one text line per entry.
 * Format and rules: `docs/formats/session-log.md`.
 *
 * It is not the session: it only reads the journal, and nothing done to the log changes anything there.
 *
 * The log is a series of segments (D-37): a new one starts when a line is written `segmentMillis` or more
 * after the first line of the current one, or when the current one would pass `segmentCapBytes`.
 * The log holds them in memory; storing one file per segment is the app's part.
 *
 * Too many segments. The log never drops a line on its own. When a new segment makes more than
 * `keptSegments`, `onTooManySegments` is called once and [warningUp] stays true until the user chooses:
 * [keepRolling] (the oldest segments are dropped from then on) or [saveAndStartFresh]. Until then
 * segments keep adding up.
 *
 * `wallClock` gives the time in milliseconds since 1970, as for `HybridClock`.
 * Not thread-safe, like the rest of the core (D-21).
 */
class SessionLog(
    private val wallClock: () -> Long,
    private val segmentMillis: Long = DEFAULT_SEGMENT_MILLIS,
    private val segmentCapBytes: Int = DEFAULT_SEGMENT_CAP_BYTES,
    private val keptSegments: Int = DEFAULT_KEPT_SEGMENTS,
    private val onTooManySegments: () -> Unit = {},
) {
    private val segments = ArrayList<LogSegment>()
    private val logged = HashSet<EventId>()
    private val view = JournalView()
    private var warned = false

    /** True once the user chose to keep rolling, until the log is cleared or started fresh. */
    var isRolling = false
        private set

    init {
        require(segmentCapBytes >= MIN_SEGMENT_CAP_BYTES) { "A segment needs at least $MIN_SEGMENT_CAP_BYTES bytes" }
        require(keptSegments >= 1) { "At least one segment is kept" }
    }

    /** True while there are more segments than kept and the user has not chosen what to do. */
    val warningUp: Boolean get() = warned && !isRolling

    /** The segments, oldest first. The last one is the one being written. */
    fun segments(): List<LogSegment> = segments.toList()

    /**
     * Writes one line for each event of the journal not logged yet, oldest stamp first.
     * Returns how many there were.
     */
    fun logNewEvents(journal: EventLog): Int {
        val new = journal.missingFrom(logged)
        val now = wallClock()
        for (event in new) {
            logged += event.id
            append(SessionLogFormat.edit(now, event, view.describe(event)), now)
        }
        return new.size
    }

    fun logPacket(packet: PacketEntry) {
        val now = wallClock()
        append(SessionLogFormat.packet(now, packet), now)
    }

    /** Choice 1: from now on, only the newest segments are kept; the oldest go each time a new one starts. */
    fun keepRolling() {
        isRolling = true
        dropOldest(wallClock())
    }

    /** Choice 2: returns every segment, for the caller to save, and starts the log again. */
    fun saveAndStartFresh(): List<LogSegment> {
        val saved = segments()
        val now = wallClock()
        reset()
        append(SessionLogFormat.freshStart(now, saved.sumOf { it.lineCount }), now)
        return saved
    }

    /** Removes every segment. The journal is not touched, and the edits already logged are not written again. */
    fun clear() {
        val removed = segments.sumOf { it.lineCount }
        val now = wallClock()
        reset()
        append(SessionLogFormat.cleared(now, removed), now)
    }

    /**
     * After a restart of the app: takes back the stored segments (their texts, oldest first) and the user's
     * rolling choice, and counts every event of the journal as already logged.
     */
    fun restore(
        segmentTexts: List<String>,
        journal: EventLog,
        rolling: Boolean,
    ) {
        check(segments.isEmpty() && logged.isEmpty()) { "Only a new log can be restored" }
        for (text in segmentTexts) {
            val lines = text.lines().drop(1).filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val segment = LogSegment(SessionLogFormat.timeOf(lines.first()))
            for (line in lines) segment.add(line, SessionLogFormat.timeOf(line))
            segments += segment
        }
        // The wording is thrown away: this only brings the "before" of the next edits up to date.
        for (event in journal.events()) {
            logged += event.id
            view.describe(event)
        }
        isRolling = rolling
        warned = segments.size > keptSegments
    }

    private fun reset() {
        segments.clear()
        isRolling = false
        warned = false
    }

    private fun append(
        line: String,
        now: Long,
    ) {
        val current = segments.lastOrNull()
        val full =
            current != null &&
                (
                    now - current.startMillis >= segmentMillis ||
                        current.sizeBytes + LogSegment.bytesOf(line) > segmentCapBytes
                )
        if (current == null || full) start(now, current)
        segments.last().add(line, now)
    }

    private fun start(
        now: Long,
        previous: LogSegment?,
    ) {
        val segment = LogSegment(now)
        segments += segment
        if (previous != null) segment.add(SessionLogFormat.continued(now, previous.startMillis), now)
        if (isRolling) {
            dropOldest(now)
        } else if (!warned && segments.size > keptSegments) {
            warned = true
            onTooManySegments()
        }
    }

    /** Drops the segments beyond the number kept, and says so in the segment being written. */
    private fun dropOldest(now: Long) {
        if (segments.size <= keptSegments) return
        val dropped = segments.take(segments.size - keptSegments)
        segments.subList(0, dropped.size).clear()
        val lines = dropped.sumOf { it.lineCount }
        segments.last().add(
            SessionLogFormat.rolled(now, lines, dropped.first().startMillis, dropped.last().endMillis),
            now,
        )
    }

    companion object {
        /** D-37: a new segment every 8 hours. */
        const val DEFAULT_SEGMENT_MILLIS = 8 * 3_600_000L

        /**
         * A safety net, not the normal way a segment ends: at the measured full-day rate
         * (`SessionLogBudgetTest`) eight hours are about 1.2 MB, so only abnormal traffic gets here.
         */
        const val DEFAULT_SEGMENT_CAP_BYTES = 5_000_000

        /** D-37: about three days of continuous use, about 11 MB at the full-day rate. */
        const val DEFAULT_KEPT_SEGMENTS = 9

        /** Room for the header, the two `LOG` lines that can open a segment and one line of the greatest length. */
        const val MIN_SEGMENT_CAP_BYTES = 4_096
    }
}
