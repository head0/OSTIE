package ostie.core.log

import ostie.core.Event
import ostie.core.EventTypes
import ostie.core.Fields
import ostie.core.ObjectId
import ostie.core.Stamp
import kotlin.math.abs

/** The lines of the session log, version 1. Format: `docs/formats/session-log.md`. */
object SessionLogFormat {
    const val HEADER = "# ostie-session-log 1"

    /** No line is longer than this many UTF-16 units: a longer one is cut and ends with `…`. */
    const val MAX_LINE_CHARS = 600

    /** A value longer than this is summarised: its first [SHOWN_CHARS] characters, then its length. */
    private const val LONG_VALUE_CHARS = 60
    private const val SHOWN_CHARS = 40

    /** An edit whose stamp is this far from the time it is logged shows its stamp too. */
    private const val STAMP_SHOWN_FROM_MILLIS = 1_000L

    fun packet(
        nowMillis: Long,
        packet: PacketEntry,
    ): String {
        val author = packet.author?.let { token(it.value) } ?: "unknown"
        val details = "${token(packet.channel)} ${token(packet.type)} ${packet.sizeBytes} B by $author"
        return line(nowMillis, packet.direction.name, details)
    }

    /** `description` comes from [JournalView.describe]. */
    internal fun edit(
        nowMillis: Long,
        event: Event,
        description: String,
    ): String {
        val late = abs(nowMillis - event.stamp.millis) >= STAMP_SHOWN_FROM_MILLIS
        val stamped = if (late) " stamped ${isoUtc(event.stamp.millis)}" else ""
        return line(nowMillis, "EDIT", "${token(event.author.value)}$stamped $description")
    }

    /** First entry of every segment but the first of a log: the reader of one file learns there is an earlier one. */
    internal fun continued(
        nowMillis: Long,
        previousStartMillis: Long,
    ): String = line(nowMillis, "LOG", "continued: the previous segment started ${isoUtc(previousStartMillis)}")

    internal fun rolled(
        nowMillis: Long,
        droppedLines: Int,
        fromMillis: Long,
        toMillis: Long,
    ): String {
        val period = "written from ${isoUtc(fromMillis)} to ${isoUtc(toMillis)}"
        return line(nowMillis, "LOG", "rolled: $droppedLines lines dropped, $period")
    }

    /** The name of the file a segment is stored in: by UTC start time, so that files sort by name. */
    internal fun fileName(startMillis: Long): String =
        "session-log-" + isoUtc(startMillis).filter { it.isLetterOrDigit() } + ".txt"

    /** The time at the start of an entry line. */
    internal fun timeOf(line: String): Long = parseIsoUtc(line.take(TIME_CHARS))

    private const val TIME_CHARS = 24

    internal fun freshStart(
        nowMillis: Long,
        handedOver: Int,
    ): String = line(nowMillis, "LOG", "fresh start: $handedOver earlier lines handed over to be saved")

    internal fun cleared(
        nowMillis: Long,
        removed: Int,
    ): String = line(nowMillis, "LOG", "cleared: $removed lines removed")

    private fun line(
        nowMillis: Long,
        entryClass: String,
        details: String,
    ): String {
        val line = "${isoUtc(nowMillis)} $entryClass $details"
        return if (line.length <= MAX_LINE_CHARS) line else cut(line, MAX_LINE_CHARS - 1) + "…"
    }

    /** A value between double quotes, on one line whatever it holds. */
    internal fun quote(value: String): String {
        val long = value.length > LONG_VALUE_CHARS
        val shown = if (long) cut(value, SHOWN_CHARS) else value
        val text = StringBuilder("\"")
        for (c in shown) {
            when {
                c == '\\' -> text.append("\\\\")
                c == '"' -> text.append("\\\"")
                c == '\n' -> text.append("\\n")
                c == '\r' -> text.append("\\r")
                c == '\t' -> text.append("\\t")
                c < ' ' || c == '\u007f' -> text.append("\\u").append(c.code.toString(16).padStart(4, '0'))
                else -> text.append(c)
            }
        }
        return if (long) "$text…\" (${value.length} chars)" else "$text\""
    }

    /** An identifier as one word: the line stays cut into fields by single spaces. */
    internal fun token(text: String): String =
        if (text.isEmpty()) "-" else text.map { if (it <= ' ' || it == '\u007f') '_' else it }.joinToString("")

    /** The first `length` characters, without leaving half of a character that takes two UTF-16 units. */
    private fun cut(
        text: String,
        length: Int,
    ): String = if (text[length - 1].isHighSurrogate()) text.take(length - 1) else text.take(length)
}

/**
 * What this device has seen of the journal so far, kept only to word each edit as before → after.
 *
 * It follows the merge rules of `SessionState` (the newest stamp wins each field) but is fed in the order
 * events reach the device, since the log tells what the device saw and when. It is not the session's state.
 */
internal class JournalView {
    private class Seen {
        val values = HashMap<String, Pair<String, Stamp>>()
        var deleted = false
    }

    private val objects = HashMap<ObjectId, Seen>()
    private val meta = HashMap<String, Pair<String, Stamp>>()

    /** Takes the event in and returns the wording of what it changed. */
    fun describe(event: Event): String {
        val id = event.objectId
        return when {
            event.type == EventTypes.SESSION_META -> {
                "changed session" + details(merge(meta, event, creating = false))
            }

            id != null && (event.type == EventTypes.CREATE || event.type == EventTypes.UPDATE) -> {
                val seen = objects.getOrPut(id) { Seen() }
                val creating = event.type == EventTypes.CREATE
                val changes = merge(seen.values, event, creating)
                (if (creating) "created " else "changed ") + title(id, seen) + details(changes)
            }

            id != null && event.type == EventTypes.DELETE -> {
                val seen = objects.getOrPut(id) { Seen() }
                val title = title(id, seen)
                seen.deleted = true
                "deleted $title"
            }

            else -> {
                // A type owned by a module, or a generic one without its object: shown as it is.
                val target = if (id == null) "" else " [${SessionLogFormat.token(id.value)}]"
                val fields =
                    event.fields.keys.sorted().map {
                        "${SessionLogFormat.token(
                            it,
                        )}: ${shown(event.fields[it])}"
                    }
                "event ${SessionLogFormat.token(event.type)}$target" + details(fields)
            }
        }
    }

    private fun title(
        id: ObjectId,
        seen: Seen,
    ): String {
        val kind = seen.values[Fields.KIND]?.first?.takeIf { it.isNotEmpty() } ?: "object"
        val name = seen.values[Fields.NAME]?.first?.takeIf { it.isNotEmpty() }
        val named = if (name == null) "(unnamed)" else SessionLogFormat.quote(name)
        val deleted = if (seen.deleted) " (deleted)" else ""
        return "${SessionLogFormat.token(kind)} $named [${SessionLogFormat.token(id.value)}]$deleted"
    }

    /** Applies the fields of the event to `target` and words each one, in the order of the field names. */
    private fun merge(
        target: MutableMap<String, Pair<String, Stamp>>,
        event: Event,
        creating: Boolean,
    ): List<String> {
        val changes = ArrayList<String>()
        for (key in event.fields.keys.sorted()) {
            val value = event.fields.getValue(key)
            val current = target[key]
            val before = current?.first.orEmpty()
            val applied = current == null || event.stamp > current.second
            if (applied) target[key] = value to event.stamp
            // The kind of a new object is already in the title of its line.
            if (creating && key == Fields.KIND && applied) continue
            val field = SessionLogFormat.token(key)
            changes +=
                when {
                    !applied -> "$field: ${shown(value)} not applied, newer ${shown(before)} kept"
                    creating && before.isEmpty() -> "$field: ${shown(value)}"
                    before == value -> "$field: ${shown(value)} (unchanged)"
                    else -> "$field: ${shown(before)} → ${shown(value)}"
                }
        }
        return changes
    }

    /** An empty value is how the journal clears a field. */
    private fun shown(value: String?): String = if (value.isNullOrEmpty()) "(none)" else SessionLogFormat.quote(value)

    private fun details(changes: List<String>): String =
        if (changes.isEmpty()) {
            ""
        } else {
            ": " +
                changes.joinToString(", ")
        }
}
