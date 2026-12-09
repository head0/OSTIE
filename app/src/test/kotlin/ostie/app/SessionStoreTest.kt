package ostie.app

import ostie.core.AuthorId
import ostie.core.Fields
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.Session
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionStoreTest {
    private val hugo = AuthorId("hugo")
    private val dir: File = Files.createTempDirectory("sessions").toFile()

    private fun clock(): HybridClock {
        var t = 1_000L
        return HybridClock(hugo) { t++ }
    }

    private fun store() = SessionStore(dir, hugo, clock())

    private fun sessionWithPoints(
        name: String,
        points: Int,
    ): Session {
        val s = Session.create(name, hugo, clock())
        repeat(points) { s.createObject(Kinds.POI, mapOf(Fields.NAME to "Point ${it + 1}")) }
        return s
    }

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    @Test
    fun F16_savedSessionComesBackWithItsPoints() {
        val saved = sessionWithPoints("Ernz valley", 3)
        store().save(saved)
        store().save(saved) // saving again replaces the file, it does not add one

        val loaded = store().loadLatest()

        val session = assertNotNull(loaded.session)
        assertEquals(0, loaded.unreadable)
        assertEquals(saved.id, session.id)
        assertEquals(3, session.state().objects.size)
        assertEquals(listOf("${saved.id}.ostie"), dir.list()?.toList())
    }

    @Test
    fun F16_cutShortFileIsKeptAndTheNewestReadableOneOpens() {
        val older = sessionWithPoints("Older", 2)
        store().save(older)
        val newer = sessionWithPoints("Newer", 5)
        store().save(newer).get()
        // The newest file was cut in the middle, as a save interrupted by a power cut used to leave it.
        val newerFile = File(dir, "${newer.id}.ostie")
        newerFile.writeText(newerFile.readText().take(150))
        File(dir, "${older.id}.ostie").setLastModified(newerFile.lastModified() - 60_000)

        val loaded = store().loadLatest()

        val session = assertNotNull(loaded.session)
        assertEquals(1, loaded.unreadable)
        assertEquals(older.id, session.id)
        assertEquals(2, session.state().objects.size)
        assertTrue(newerFile.exists())
    }

    @Test
    fun F16_noReadableFileGivesNoSessionAndSaysHowManyFailed() {
        File(dir, "broken.ostie").writeText("not a session")

        val loaded = store().loadLatest()

        assertNull(loaded.session)
        assertEquals(1, loaded.unreadable)
    }

    @Test
    fun A3_twoSavesInARowLeaveTheLastState() {
        val s = sessionWithPoints("Ernz valley", 1)
        val store = store()
        store.save(s)
        s.createObject(Kinds.POI, mapOf(Fields.NAME to "Point 2"))
        store.save(s)
        s.createObject(Kinds.POI, mapOf(Fields.NAME to "Point 3"))
        store.save(s)

        val loaded = store().loadLatest()

        assertEquals(3, assertNotNull(loaded.session).state().objects.size)
        assertEquals(listOf("${s.id}.ostie"), dir.list()?.toList())
    }

    @Test
    fun A3_leftoverPartFileIsNotASessionAndIsCleanedUpAtStart() {
        val s = sessionWithPoints("Ernz valley", 2)
        store().save(s).get()
        // What a crash in the middle of a save leaves, newer than the session itself.
        val part = File(dir, "${s.id}.ostie.part")
        part.writeText("{\"cut sh")
        part.setLastModified(File(dir, "${s.id}.ostie").lastModified() + 60_000)

        val loaded = store().loadLatest()

        assertEquals(s.id, assertNotNull(loaded.session).id)
        assertEquals(0, loaded.unreadable)
        assertFalse(part.exists())
        s.createObject(Kinds.POI, mapOf(Fields.NAME to "Point 3"))
        store().save(s).get()
        assertEquals(3, assertNotNull(store().loadLatest().session).state().objects.size)
    }

    @Test
    fun A3_aSaveThatFailsSaysSo() {
        val s = sessionWithPoints("Ernz valley", 1)
        dir.deleteRecursively()
        var failed = false

        store().save(s) { failed = true }.get()

        assertTrue(failed)
    }
}
