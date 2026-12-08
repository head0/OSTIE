package ostie.core.log

import ostie.core.AuthorId
import ostie.core.Fields
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.ObjectId
import ostie.core.Session
import ostie.core.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SessionLogBudgetTest {
    /**
     * A full day as F-22 counts it: 24 h, one edit a minute, one position every ten seconds from each of
     * four members. Identifiers are real random ones, because their length is most of a packet line.
     */
    @Test
    fun F22_aFullDayOfLoggingStaysUnder5MB() {
        var now = 1_796_724_000_000L
        var warnings = 0
        val members = List(4) { AuthorId.new() }
        val me = members.first()
        val session = Session.create("Grünewald forest", me, HybridClock(me) { now })
        val log = SessionLog(wallClock = { now }, onTooManySegments = { warnings++ })
        log.logNewEvents(session.log)

        var point: ObjectId? = null
        for (minute in 0 until 24 * 60) {
            val current = point
            when {
                current == null || minute % 10 == 0 -> {
                    val fields =
                        mapOf(
                            Fields.NAME to "Observation post $minute",
                            Fields.LAT to "49.${650_000 + minute}",
                            Fields.LON to "6.${170_000 + minute}",
                            Fields.SYMBOL to "flag",
                        )
                    point = session.createObject(Kinds.POI, fields, Visibility.SHARED)
                }

                minute % 3 == 0 -> {
                    session.update(current, mapOf(Fields.NOTE to "Seen from the ridge at minute $minute, to check"))
                }

                minute % 3 == 1 -> {
                    val fields = mapOf(Fields.LAT to "49.${660_000 + minute}", Fields.LON to "6.${180_000 + minute}")
                    session.update(current, fields)
                }

                else -> {
                    session.update(current, mapOf(Fields.NAME to "Observation post $minute, moved"))
                }
            }
            log.logNewEvents(session.log)

            repeat(6) { tenSeconds ->
                members.forEachIndexed { index, member ->
                    val direction = if (index == 0) PacketDirection.SENT else PacketDirection.RECEIVED
                    val channel = if (tenSeconds % 2 == 0) "wifi" else "meshtastic"
                    log.logPacket(PacketEntry(direction, channel, "position", 86, member))
                    now += 2_500
                }
            }
        }

        val segments = log.segments()
        val lines = segments.sumOf { it.lineCount }
        val bytes = segments.sumOf { it.sizeBytes }
        println(
            "F-22 full day: $bytes bytes in ${segments.map {
                it.sizeBytes
            }}, $lines lines, ${bytes / lines} bytes per line",
        )
        // Three segments of eight hours (D-37); the second and third start with their "continued" line.
        assertEquals(3, segments.size)
        assertEquals(1 + 24 * 60 + 24 * 60 * 6 * 4 + 2, lines)
        assertEquals(segments.sumOf { it.text().encodeToByteArray().size }, bytes)
        assertTrue(bytes < 5_000_000, "A full day takes $bytes bytes")
        assertEquals(0, warnings, "A full day stays far from the number of segments kept")
    }
}
