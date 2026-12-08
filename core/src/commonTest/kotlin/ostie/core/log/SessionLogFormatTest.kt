package ostie.core.log

import ostie.core.AuthorId
import ostie.core.Event
import ostie.core.EventId
import ostie.core.EventLog
import ostie.core.EventTypes
import ostie.core.Fields
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.ObjectId
import ostie.core.SessionId
import ostie.core.Stamp
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionLogFormatTest {
    private val hugo = AuthorId("hugo")
    private val margaux = AuthorId("margaux")
    private val session = SessionId("s1")
    private val camp = ObjectId("camp")
    private val trail = ObjectId("trail")

    /** 8 December 2026, 10:00:00.000 UTC. */
    private val t0 = 1_796_724_000_000L

    private var count = 0

    private fun event(
        author: AuthorId,
        stampMillis: Long,
        type: String,
        objectId: ObjectId?,
        vararg fields: Pair<String, String>,
    ) = Event(EventId("e${count++}"), session, Stamp(stampMillis, 0, author), type, objectId, mapOf(*fields))

    @Test
    fun F22_aFixedJournalAndFixedPacketsGiveExactlyTheExpectedText() {
        var now = t0
        val journal = EventLog()
        val log = SessionLog(wallClock = { now })

        fun edit(
            author: AuthorId,
            stampMillis: Long,
            type: String,
            objectId: ObjectId?,
            vararg fields: Pair<String, String>,
        ) {
            journal.add(event(author, stampMillis, type, objectId, *fields))
            log.logNewEvents(journal)
        }

        edit(hugo, now, EventTypes.SESSION_META, null, Fields.NAME to "Grünewald")
        now = t0 + 1_500
        edit(
            hugo,
            now,
            EventTypes.CREATE,
            camp,
            Fields.KIND to Kinds.POI,
            Fields.VISIBILITY to "private",
            Fields.NAME to "Camp",
            Fields.LAT to "49.65",
            Fields.LON to "6.17",
        )
        now = t0 + 60_000
        edit(hugo, now, EventTypes.UPDATE, camp, Fields.NAME to "Base \"camp\"", Fields.NOTE to "Water\nnearby")
        now = t0 + 61_250
        log.logPacket(PacketEntry(PacketDirection.SENT, "wifi", "position", 86, hugo))
        now = t0 + 62_000
        log.logPacket(PacketEntry(PacketDirection.RECEIVED, "lora 2", "position", 41, null))
        now = t0 + 120_000
        val chunk = List(40) { "49.6116${it % 10},6.1319${it % 10}" }.joinToString(" ")
        edit(
            hugo,
            now,
            EventTypes.CREATE,
            trail,
            Fields.KIND to Kinds.TRACK,
            Fields.VISIBILITY to "shared",
            LinePath.field(0) to chunk,
        )
        // Margaux renamed the camp and gave it a symbol 30 s after the session started, but her event only
        // arrives now: the name loses against Hugo's newer one, the symbol is new.
        now = t0 + 180_000
        edit(margaux, t0 + 30_000, EventTypes.UPDATE, camp, Fields.NAME to "Bivouac", Fields.SYMBOL to "tent")
        now = t0 + 240_000
        edit(hugo, now, EventTypes.UPDATE, camp, Fields.NOTE to "", Fields.LAT to "49.65")
        now = t0 + 300_000
        edit(hugo, now, "chat.message", null, "text" to "On our way")
        now = t0 + 360_000
        edit(hugo, now, EventTypes.DELETE, camp)
        now = t0 + 420_000
        edit(margaux, now, EventTypes.UPDATE, camp, Fields.NOTE to "Too late")

        assertEquals(GOLDEN, log.segments().single().text())
    }

    @Test
    fun F22_aLaterSegmentIsACompleteFileThatSaysWhatCameBeforeIt() {
        var now = t0
        val log = SessionLog(wallClock = { now }, keptSegments = 1)
        log.logPacket(PacketEntry(PacketDirection.SENT, "wifi", "position", 86, hugo))
        log.keepRolling()
        now = t0 + 8 * 3_600_000 + 250
        log.logPacket(PacketEntry(PacketDirection.RECEIVED, "wifi", "position", 86, margaux))

        assertEquals(GOLDEN_LATER_SEGMENT, log.segments().single().text())
    }

    @Test
    fun utcTimeIsIso8601() {
        assertEquals("1970-01-01T00:00:00.000Z", isoUtc(0))
        assertEquals("2026-12-08T10:00:00.000Z", isoUtc(t0))
        assertEquals("2024-02-29T23:59:59.999Z", isoUtc(1_709_251_199_999L))
        assertEquals("2000-03-01T00:00:00.000Z", isoUtc(951_868_800_000L))
        assertEquals("1969-12-31T23:59:59.999Z", isoUtc(-1))
    }

    @Test
    fun anOverlongLineIsCutSoThatOneEntryStaysOneBoundedLine() {
        val journal = EventLog()
        val log = SessionLog(wallClock = { t0 })
        val fields = (1..80).map { "field$it" to "value $it" }.toTypedArray()
        journal.add(event(hugo, t0, EventTypes.CREATE, camp, Fields.KIND to Kinds.POI, *fields))
        log.logNewEvents(journal)
        val line =
            log
                .segments()
                .single()
                .lines()
                .single()
        assertEquals(SessionLogFormat.MAX_LINE_CHARS, line.length)
        assertEquals('…', line.last())
    }

    private companion object {
        @Suppress("ktlint:standard:max-line-length")
        val GOLDEN_LATER_SEGMENT =
            """
            # ostie-session-log 1
            2026-12-08T18:00:00.250Z LOG continued: the previous segment started 2026-12-08T10:00:00.000Z
            2026-12-08T18:00:00.250Z LOG rolled: 1 lines dropped, written from 2026-12-08T10:00:00.000Z to 2026-12-08T10:00:00.000Z
            2026-12-08T18:00:00.250Z RECEIVED wifi position 86 B by margaux

            """.trimIndent()

        /** The same text as the example of `docs/formats/session-log.md`. */
        @Suppress("ktlint:standard:max-line-length")
        val GOLDEN =
            """
            # ostie-session-log 1
            2026-12-08T10:00:00.000Z EDIT hugo changed session: name: (none) → "Grünewald"
            2026-12-08T10:00:01.500Z EDIT hugo created poi "Camp" [camp]: lat: "49.65", lon: "6.17", name: "Camp", visibility: "private"
            2026-12-08T10:01:00.000Z EDIT hugo changed poi "Base \"camp\"" [camp]: name: "Camp" → "Base \"camp\"", note: (none) → "Water\nnearby"
            2026-12-08T10:01:01.250Z SENT wifi position 86 B by hugo
            2026-12-08T10:01:02.000Z RECEIVED lora_2 position 41 B by unknown
            2026-12-08T10:02:00.000Z EDIT hugo created track (unnamed) [trail]: path.0: "49.61160,6.13190 49.61161,6.13191 49.611…" (679 chars), visibility: "shared"
            2026-12-08T10:03:00.000Z EDIT margaux stamped 2026-12-08T10:00:30.000Z changed poi "Base \"camp\"" [camp]: name: "Bivouac" not applied, newer "Base \"camp\"" kept, symbol: (none) → "tent"
            2026-12-08T10:04:00.000Z EDIT hugo changed poi "Base \"camp\"" [camp]: lat: "49.65" (unchanged), note: "Water\nnearby" → (none)
            2026-12-08T10:05:00.000Z EDIT hugo event chat.message: text: "On our way"
            2026-12-08T10:06:00.000Z EDIT hugo deleted poi "Base \"camp\"" [camp]
            2026-12-08T10:07:00.000Z EDIT margaux changed poi "Base \"camp\"" [camp] (deleted): note: (none) → "Too late"

            """.trimIndent()
    }
}
