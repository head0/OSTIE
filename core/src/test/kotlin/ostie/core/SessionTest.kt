package ostie.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionTest {
    private val hugo = AuthorId("hugo")
    private val margaux = AuthorId("margaux")

    /** Horloge déterministe pour les tests. */
    private fun clock(author: AuthorId, start: Long = 1_000L): HybridClock {
        var t = start
        return HybridClock(author) { t++ }
    }

    @Test
    fun creerModifierSupprimer() {
        val s = Session.create("Forêt de Grünewald", hugo, clock(hugo))
        val poi = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Source", Fields.LAT to "49.65", Fields.LON to "6.17"))
        s.update(poi, mapOf(Fields.NOTE to "Eau claire"))

        val state = s.state()
        assertEquals("Forêt de Grünewald", state.name)
        val obj = state.objects.getValue(poi)
        assertEquals("Source", obj.name)
        assertEquals("Eau claire", obj.fields[Fields.NOTE])
        assertEquals(hugo, obj.createdBy)
        assertEquals(Visibility.PERSO, obj.visibility)

        s.delete(poi)
        assertTrue(poi !in s.state().objects)
        assertTrue(poi in s.state().deleted)
    }

    @Test
    fun uneValeurVideEffaceLeChamp() {
        val s = Session.create("Test", hugo, clock(hugo))
        val poi = s.createObject(Kinds.POI, mapOf(Fields.NOTE to "à effacer"))
        s.update(poi, mapOf(Fields.NOTE to ""))
        assertNull(s.state().objects.getValue(poi).fields[Fields.NOTE])
    }

    @Test
    fun lOrdreDArriveeNeChangeRien() {
        val a = Session.create("Partagée", hugo, clock(hugo))
        val p1 = a.createObject(Kinds.POI, mapOf(Fields.NAME to "A"), Visibility.PARTAGE)
        val p2 = a.createObject(Kinds.POI, mapOf(Fields.NAME to "B"), Visibility.PARTAGE)
        a.update(p1, mapOf(Fields.NAME to "A2"))
        a.delete(p2)
        a.appendCustom("module.futur", p1, mapOf("x" to "1"))
        val events = a.log.events()
        val reference = a.state()

        repeat(50) { seed ->
            val shuffled = events.shuffled(Random(seed))
            val withDuplicates = shuffled + shuffled.take(3)
            val state = SessionState.from(withDuplicates.distinctBy { it.id }.shuffled(Random(seed + 1)))
            assertEquals(reference.objects, state.objects)
            assertEquals(reference.deleted, state.deleted)
            assertEquals(reference.meta, state.meta)
        }
    }

    @Test
    fun modificationsConcurrentesLaPlusRecenteGagneEtRienNestPerdu() {
        val hugoSession = Session.create("Crew", hugo, clock(hugo, start = 1_000))
        val poi = hugoSession.createObject(Kinds.POI, mapOf(Fields.NAME to "Rendez-vous"), Visibility.PARTAGE)

        val margauxSession = Session(hugoSession.id, margaux, clock(margaux, start = 5_000))
        margauxSession.receive(hugoSession.shareableEvents())

        // Les deux modifient des champs différents, et le même champ, sans s'être vus.
        hugoSession.update(poi, mapOf(Fields.NOTE to "côté Hugo"))
        margauxSession.update(poi, mapOf(Fields.NAME to "RDV parking", Fields.NOTE to "côté Margaux"))

        hugoSession.receive(margauxSession.shareableEvents())
        margauxSession.receive(hugoSession.shareableEvents())

        val h = hugoSession.state().objects.getValue(poi)
        val m = margauxSession.state().objects.getValue(poi)
        assertEquals(h, m)
        assertEquals("RDV parking", h.name)
        // L'horloge de Margaux est en avance : sa note est la plus récente.
        assertEquals("côté Margaux", h.fields[Fields.NOTE])
    }

    @Test
    fun lesDoublonsSontIgnores() {
        val a = Session.create("A", hugo, clock(hugo))
        a.createObject(Kinds.POI, visibility = Visibility.PARTAGE)
        val b = Session(a.id, margaux, clock(margaux))
        assertEquals(2, b.receive(a.log.events()))
        assertEquals(0, b.receive(a.log.events()))
    }

    @Test
    fun lesEvenementsDUneAutreSessionSontIgnores() {
        val a = Session.create("A", hugo, clock(hugo))
        val b = Session.create("B", margaux, clock(margaux))
        assertEquals(0, b.receive(a.log.events()))
    }

    @Test
    fun unObjetPersoNeSortJamais() {
        val s = Session.create("Mon coin", hugo, clock(hugo))
        val secret = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Planque à clés"))
        val public = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Parking"), Visibility.PARTAGE)
        s.update(secret, mapOf(Fields.NOTE to "sous la pierre"))

        val shared = s.shareableEvents()
        assertFalse(shared.any { it.objectId == secret })
        assertTrue(shared.any { it.objectId == public })
    }

    @Test
    fun passerEnPartageEnvoieLHistoriqueEtLaSuppressionSePropage() {
        val s = Session.create("Mon coin", hugo, clock(hugo))
        val poi = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Abri"))
        s.setVisibility(poi, Visibility.PARTAGE)

        val other = Session(s.id, margaux, clock(margaux, start = 10_000))
        other.receive(s.shareableEvents())
        assertEquals("Abri", other.state().objects.getValue(poi).name)

        s.delete(poi)
        other.receive(s.shareableEvents())
        assertTrue(poi !in other.state().objects)
    }

    @Test
    fun lesEvenementsInconnusSontConservesEtRelayes() {
        val s = Session.create("A", hugo, clock(hugo))
        s.appendCustom("module.inconnu", fields = mapOf("data" to "42"))
        assertEquals(1, s.state().unknownEvents)
        assertTrue(s.shareableEvents().any { it.type == "module.inconnu" })
    }
}
