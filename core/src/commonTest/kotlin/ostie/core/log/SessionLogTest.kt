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

class SessionLogTest {
    private val hugo = AuthorId("hugo")
    private val cap = SessionLog.MIN_CAP_BYTES
    private var now = 1_796_724_000_000L
    private var warnings = 0
    private val log = SessionLog(wallClock = { now }, capBytes = cap, onNearlyFull = { warnings++ })

    /** Every packet line this test ever asked the log to keep, oldest first. */
    private val written = ArrayList<String>()

    private fun addPacket() {
        now += 10_000
        val packet = PacketEntry(PacketDirection.RECEIVED, "wifi", "position", written.size, hugo)
        written += SessionLogFormat.packet(now, packet)
        log.logPacket(packet)
    }

    private fun fillPastTheCap() {
        while (log.sizeBytes <= cap) addPacket()
        repeat(20) { addPacket() }
    }

    @Test
    fun F22_theWarningIsRaisedExactlyOnceWhenTheThresholdIsCrossed() {
        while (log.sizeBytes < cap * 9 / 10) {
            assertEquals(0, warnings)
            assertFalse(log.warningUp)
            addPacket()
        }
        assertEquals(1, warnings)
        assertTrue(log.warningUp)

        fillPastTheCap()
        assertEquals(1, warnings)
        assertTrue(log.warningUp)
    }

    @Test
    fun F22_noLineIsDroppedBeforeAChoiceIsMade() {
        fillPastTheCap()
        assertTrue(log.sizeBytes > cap)
        assertEquals(written, log.lines())
        assertEquals(SessionLogFormat.HEADER + "\n" + written.joinToString("") { it + "\n" }, log.text())
    }

    @Test
    fun F22_afterKeepRollingTheSizeStaysUnderTheCapAndTheNewestEntriesAreAllThere() {
        fillPastTheCap()
        log.keepRolling()
        assertTrue(log.sizeBytes <= cap)

        repeat(2_000) {
            addPacket()
            assertTrue(log.sizeBytes <= cap)
            assertEquals(written.last(), log.lines().last())
        }
        assertEquals(log.text().encodeToByteArray().size, log.sizeBytes)

        // What is left is one marker, then the newest entries without a gap.
        val lines = log.lines()
        val kept = lines.drop(1)
        assertTrue(kept.size > 10)
        assertEquals(written.takeLast(kept.size), kept)
        val dropped = written.size - kept.size
        assertTrue(lines.first().contains(" LOG rolled: $dropped oldest lines dropped since "), lines.first())
        assertEquals(1, warnings)
        assertFalse(log.warningUp)
    }

    @Test
    fun F22_saveAndStartFreshReturnsEveryLineThatWasInTheLog() {
        fillPastTheCap()
        val before = log.text()

        val saved = log.saveAndStartFresh()

        assertEquals(before, saved)
        assertEquals(written, saved.lines().drop(1).dropLast(1))
        val marker = "${isoUtc(now)} LOG fresh start: ${written.size} earlier lines handed over to be saved"
        assertEquals(listOf(marker), log.lines())
        assertFalse(log.warningUp)
    }

    @Test
    fun F22_theWarningComesBackWhenTheFreshLogFillsUpAgain() {
        fillPastTheCap()
        log.saveAndStartFresh()
        fillPastTheCap()
        assertEquals(2, warnings)
    }

    @Test
    fun F22_theRollingChoiceIsRememberedUntilTheLogIsCleared() {
        fillPastTheCap()
        log.keepRolling()
        repeat(200) { addPacket() }
        assertTrue(log.isRolling)
        assertTrue(log.sizeBytes <= cap)

        log.clear()

        assertFalse(log.isRolling)
        assertEquals(1, log.lines().size)
        assertTrue(log.lines().single().contains(" LOG cleared: "), log.lines().single())
        fillPastTheCap()
        assertTrue(log.sizeBytes > cap)
        assertEquals(2, warnings)
    }

    @Test
    fun F22_clearingOrRollingTheLogLeavesTheSessionAndItsJournalIdentical() {
        var tick = now
        val session = Session.create("Grünewald", hugo, HybridClock(hugo) { tick++ })
        val spring = session.createObject(Kinds.POI, mapOf(Fields.NAME to "Spring", Fields.LAT to "49.65"))
        val hut = session.createObject(Kinds.POI, mapOf(Fields.NAME to "Hut"))
        session.update(spring, mapOf(Fields.NOTE to "Clear water"))
        session.delete(hut)
        assertEquals(5, log.logNewEvents(session.log))

        val journalBefore = session.log.events()
        val stateBefore = session.state()

        fillPastTheCap()
        log.keepRolling()
        repeat(200) { addPacket() }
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
}
