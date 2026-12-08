package ostie.core.log

import ostie.core.AuthorId
import ostie.core.Fields
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.Session
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The log cut into segments, and what happens when there are too many of them (F-22, D-37). */
class SessionLogTest {
    private val hugo = AuthorId("hugo")
    private val hour = 3_600_000L
    private val kept = 3

    /** 8 December 2026, 10:00:00.000 UTC. */
    private val t0 = 1_796_724_000_000L
    private var now = t0
    private var warnings = 0

    /** One-hour segments, three kept: small numbers so that a test fills the log in a few lines. */
    private val log =
        SessionLog(wallClock = { now }, segmentMillis = hour, keptSegments = kept, onTooManySegments = { warnings++ })

    /** Every packet line this test ever asked the log to keep, oldest first. */
    private val written = ArrayList<String>()

    private fun addPacket(to: SessionLog = log) {
        val packet = PacketEntry(PacketDirection.RECEIVED, "wifi", "position", written.size, hugo)
        written += SessionLogFormat.packet(now, packet)
        to.logPacket(packet)
    }

    /** Six packets, ten minutes apart: one segment's worth. */
    private fun addAnHour() {
        repeat(6) {
            addPacket()
            now += hour / 6
        }
    }

    private fun entries(segments: List<LogSegment> = log.segments()): List<String> =
        segments.flatMap { it.lines() }.filterNot { " LOG " in it }

    @Test
    fun F22_aNewSegmentStartsEightHoursAfterTheFirstLineOfTheCurrentOne() {
        val day = SessionLog(wallClock = { now })
        addPacket(day)
        now = t0 + 8 * hour - 1
        addPacket(day)
        assertEquals(1, day.segments().size)
        val first = day.segments().single()
        val firstText = first.text()
        assertEquals(SessionLogFormat.HEADER + "\n" + written[0] + "\n" + written[1] + "\n", firstText)

        now = t0 + 8 * hour
        addPacket(day)

        assertEquals(2, day.segments().size)
        assertEquals(firstText, day.segments()[0].text())
        val second = day.segments()[1]
        val continued = "2026-12-08T18:00:00.000Z LOG continued: the previous segment started 2026-12-08T10:00:00.000Z"
        assertEquals(SessionLogFormat.HEADER + "\n" + continued + "\n" + written[2] + "\n", second.text())

        assertEquals(t0, first.startMillis)
        assertEquals(t0 + 8 * hour - 1, first.endMillis)
        assertEquals(2, first.lineCount)
        assertEquals(firstText.encodeToByteArray().size, first.sizeBytes)
        assertEquals("session-log-20261208T100000000Z.txt", first.fileName)
        assertEquals("session-log-20261208T180000000Z.txt", second.fileName)
        assertEquals(second.text().encodeToByteArray().size, second.sizeBytes)
    }

    @Test
    fun F22_aSegmentThatReachesTheSafetySizeIsClosedWithoutLosingALine() {
        val cap = SessionLog.MIN_SEGMENT_CAP_BYTES
        val small = SessionLog(wallClock = { now }, segmentCapBytes = cap)
        repeat(300) {
            addPacket(small)
            now += 10
        }
        assertTrue(small.segments().size > 3)
        assertTrue(small.segments().all { it.sizeBytes <= cap })
        assertEquals(written, entries(small.segments()))
    }

    @Test
    fun F22_theWarningIsRaisedExactlyOnceWhenThereAreMoreSegmentsThanKept() {
        repeat(kept) { addAnHour() }
        assertEquals(kept, log.segments().size)
        assertEquals(0, warnings)
        assertFalse(log.warningUp)

        addPacket()
        assertEquals(1, warnings)
        assertTrue(log.warningUp)

        repeat(4) { addAnHour() }
        assertEquals(1, warnings)
        assertTrue(log.warningUp)
    }

    @Test
    fun F22_nothingIsDroppedBeforeAChoiceIsMadeAndClosedSegmentsAreNeverModified() {
        repeat(kept) { addAnHour() }
        val closed = log.segments().take(kept - 1).map { it.text() }

        repeat(5) { addAnHour() }

        assertEquals(kept + 5, log.segments().size)
        assertEquals(written, entries())
        assertEquals(closed, log.segments().take(kept - 1).map { it.text() })
    }

    @Test
    fun F22_afterKeepRollingOnlyTheNewestSegmentsAreKeptAndAllTheirEntriesAreThere() {
        repeat(kept + 2) { addAnHour() }
        log.keepRolling()
        assertEquals(kept, log.segments().size)
        // The two oldest hours went at once; the open segment says so.
        val atChoice = "${isoUtc(now)} LOG rolled: 13 lines dropped, written from ${isoUtc(t0)} to ${isoUtc(
            t0 + 110 * 60_000,
        )}"
        assertEquals(
            atChoice,
            log
                .segments()
                .last()
                .lines()
                .last(),
        )

        repeat(50) {
            addAnHour()
            assertEquals(kept, log.segments().size)
            assertEquals(
                written.last(),
                log
                    .segments()
                    .last()
                    .lines()
                    .last(),
            )
        }

        // What is left is the newest entries without a gap.
        val left = entries()
        assertEquals(6 * kept, left.size)
        assertEquals(written.takeLast(left.size), left)
        // The newest segment names the hour that was dropped to make room for it.
        val newest = log.segments().last()
        val droppedFrom = newest.startMillis - kept * hour
        val rolled =
            "${isoUtc(newest.startMillis)} LOG rolled: 8 lines dropped, " +
                "written from ${isoUtc(droppedFrom)} to ${isoUtc(droppedFrom + 50 * 60_000)}"
        assertEquals(rolled, newest.lines()[1])
        assertEquals(1, warnings)
        assertFalse(log.warningUp)
    }

    @Test
    fun F22_saveAndStartFreshReturnsEveryLineThatWasInTheLog() {
        repeat(kept + 2) { addAnHour() }
        val before = log.segments().map { it.text() }

        val saved = log.saveAndStartFresh()

        assertEquals(before, saved.map { it.text() })
        assertEquals(written, entries(saved))
        val lines = saved.sumOf { it.lineCount }
        val marker = "${isoUtc(now)} LOG fresh start: $lines earlier lines handed over to be saved"
        assertEquals(listOf(marker), log.segments().single().lines())
        assertFalse(log.warningUp)
    }

    @Test
    fun F22_theWarningComesBackWhenTheFreshLogHasTooManySegmentsAgain() {
        repeat(kept + 1) { addAnHour() }
        log.saveAndStartFresh()
        repeat(kept + 1) { addAnHour() }
        assertEquals(2, warnings)
    }

    @Test
    fun F22_theRollingChoiceIsRememberedUntilTheLogIsCleared() {
        repeat(kept + 1) { addAnHour() }
        log.keepRolling()
        repeat(10) { addAnHour() }
        assertTrue(log.isRolling)
        assertEquals(kept, log.segments().size)

        log.clear()

        assertFalse(log.isRolling)
        val marker = "${isoUtc(now)} LOG cleared: ${6 * kept + 2 * kept} lines removed"
        assertEquals(listOf(marker), log.segments().single().lines())
        repeat(kept + 1) { addAnHour() }
        assertEquals(kept + 1, log.segments().size)
        assertEquals(2, warnings)
    }

    @Test
    fun F22_nothingDoneToTheLogChangesTheSessionOrItsJournal() {
        var tick = now
        val session = Session.create("Grünewald", hugo, HybridClock(hugo) { tick++ })
        val spring = session.createObject(Kinds.POI, mapOf(Fields.NAME to "Spring", Fields.LAT to "49.65"))
        val hut = session.createObject(Kinds.POI, mapOf(Fields.NAME to "Hut"))
        session.update(spring, mapOf(Fields.NOTE to "Clear water"))
        session.delete(hut)
        assertEquals(5, log.logNewEvents(session.log))

        val journalBefore = session.log.events()
        val stateBefore = session.state()

        repeat(kept + 2) { addAnHour() }
        log.keepRolling()
        repeat(kept + 2) { addAnHour() }
        log.saveAndStartFresh()
        log.clear()

        assertEquals(journalBefore, session.log.events())
        val stateAfter = session.state()
        assertEquals(stateBefore.objects, stateAfter.objects)
        assertEquals(stateBefore.meta, stateAfter.meta)
        assertEquals(stateBefore.deleted, stateAfter.deleted)
        // And the other way round: a cleared log does not write the old edits again.
        assertEquals(0, log.logNewEvents(session.log))
    }

    @Test
    fun F22_aRestartedAppHandsItsStoredSegmentsBackAndTheJournalIsNotLoggedTwice() {
        var tick = now
        val session = Session.create("Grünewald", hugo, HybridClock(hugo) { tick++ })
        val spring = session.createObject(Kinds.POI, mapOf(Fields.NAME to "Spring"))
        log.logNewEvents(session.log)
        repeat(2) { addAnHour() }
        val stored = log.segments().map { it.text() }
        assertEquals(2, stored.size)

        val restarted = SessionLog(wallClock = { now }, segmentMillis = hour, keptSegments = kept)
        restarted.restore(stored, session.log, rolling = true)

        assertEquals(stored, restarted.segments().map { it.text() })
        assertEquals(log.segments().map { it.startMillis }, restarted.segments().map { it.startMillis })
        assertEquals(log.segments().map { it.endMillis }, restarted.segments().map { it.endMillis })
        assertEquals(log.segments().map { it.sizeBytes }, restarted.segments().map { it.sizeBytes })
        assertTrue(restarted.isRolling)
        assertEquals(0, restarted.logNewEvents(session.log))

        // The log goes on where it stopped: a new edit knows the value before it, and the hour that ended
        // while the app was closed starts a third segment.
        session.update(spring, mapOf(Fields.NAME to "Source"))
        assertEquals(1, restarted.logNewEvents(session.log))
        assertEquals(3, restarted.segments().size)
        val line =
            restarted
                .segments()
                .last()
                .lines()
                .last()
        assertTrue(line.endsWith("""name: "Spring" → "Source""""), line)
    }

    @Test
    fun timeReadBackFromALineIsTheTimeWritten() {
        for (millis in listOf(0L, t0, 1_709_251_199_999L, 951_868_800_000L, 4_102_444_800_000L)) {
            assertEquals(millis, parseIsoUtc(isoUtc(millis)))
        }
    }
}
