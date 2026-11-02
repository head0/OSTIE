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

    private fun session(): Session {
        var t = 1_000L
        val s = Session.create("Vallée \"de l'Ernz\"\nnoire", hugo, HybridClock(hugo) { t++ })
        s.createObject(Kinds.POI, mapOf(Fields.NAME to "Pont", Fields.NOTE to "accents é, guillemets \" et \\"), Visibility.PARTAGE)
        s.createObject(Kinds.POI, mapOf(Fields.NAME to "Secret"))
        return s
    }

    @Test
    fun sauvegardeEtRelectureAlIdentique() {
        val s = session()
        val back = SessionFile.read(SessionFile.backup(s), hugo)
        assertEquals(s.id, back.id)
        assertEquals(s.state().objects, back.state().objects)
        assertEquals(s.state().name, back.state().name)
    }

    @Test
    fun lExportNEmporteQueLePartageable() {
        val s = session()
        val received = SessionFile.read(SessionFile.export(s), margaux)
        val names = received.state().objects.values.map { it.name }
        assertTrue("Pont" in names)
        assertFalse("Secret" in names)
        assertFalse(SessionFile.export(s).contains("Secret"))
    }

    @Test
    fun onPeutContinuerUneSessionRecue() {
        val received = SessionFile.read(SessionFile.export(session()), margaux)
        val mine = received.createObject(Kinds.NOTE, mapOf(Fields.NOTE to "ajout de Margaux"), Visibility.PARTAGE)
        assertEquals(margaux, received.state().objects.getValue(mine).createdBy)
    }

    @Test
    fun refuseUnFichierEtranger() {
        assertFailsWith<IllegalArgumentException> { SessionFile.read("{\"format\":\"autre\"}", hugo) }
    }
}
