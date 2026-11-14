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
        store().save(newer)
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
}
