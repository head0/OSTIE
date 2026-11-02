package ostie.core.io

import ostie.core.AuthorId
import ostie.core.Fields
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.Session
import ostie.core.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionFileTest {
    private val hugo = AuthorId("hugo")
    private val margaux = AuthorId("margaux")

    private fun clock(author: AuthorId): HybridClock {
        var t = 1_000L
        return HybridClock(author) { t++ }
    }

    private fun session(): Session {
        val s = Session.create("Valley \"of the Ernz\"\nblack", hugo, clock(hugo))
        s.createObject(
            Kinds.POI,
            mapOf(Fields.NAME to "Bridge", Fields.NOTE to "accents é, quotes \" and \\"),
            Visibility.SHARED,
        )
        s.createObject(Kinds.POI, mapOf(Fields.NAME to "Secret"))
        return s
    }

    @Test
    fun F16_backupRestoresSessionIdentically() {
        val s = session()
        val back = SessionFile.read(SessionFile.backup(s), hugo, clock(hugo))
        assertEquals(s.id, back.id)
        assertEquals(s.state().objects, back.state().objects)
        assertEquals(s.state().name, back.state().name)
    }

    @Test
    fun F17_exportCarriesOnlySharedObjects() {
        val s = session()
        val received = SessionFile.read(SessionFile.export(s), margaux, clock(margaux))
        val names =
            received
                .state()
                .objects.values
                .map { it.name }
        assertTrue("Bridge" in names)
        assertFalse("Secret" in names)
        assertFalse(SessionFile.export(s).contains("Secret"))
    }

    @Test
    fun F18_receivedSessionCanBeContinued() {
        val received = SessionFile.read(SessionFile.export(session()), margaux, clock(margaux))
        val mine = received.createObject(Kinds.NOTE, mapOf(Fields.NOTE to "added by Margaux"), Visibility.SHARED)
        assertEquals(
            margaux,
            received
                .state()
                .objects
                .getValue(mine)
                .createdBy,
        )
    }

    @Test
    fun fileFormatIsStable() {
        // Pins the layout described in docs/formats/session-file.md: any change here is a format change.
        val line =
            """{"id":"e1","session":"s1","stamp":"1000.0.hugo","type":"object.create",""" +
                """"object":"o1","fields":{"kind":"poi","visibility":"shared"}}"""
        val event = SessionFile.decodeEvent(line)
        assertEquals("o1", event.objectId?.value)
        assertEquals(hugo, event.author)
        assertEquals(line, SessionFile.encodeEvent(event))
    }

    @Test
    fun unknownFieldsFromNewerVersionsAreIgnored() {
        val line =
            """{"id":"e1","session":"s1","stamp":"1000.0.hugo",""" +
                """"type":"object.delete","object":"o1","later":"x"}"""
        assertEquals("object.delete", SessionFile.decodeEvent(line).type)
    }

    @Test
    fun rejectsForeignFile() {
        assertFailsWith<IllegalArgumentException> { SessionFile.read("{\"format\":\"other\"}", hugo, clock(hugo)) }
    }
}
