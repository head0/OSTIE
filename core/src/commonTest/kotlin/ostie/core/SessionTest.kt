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

    /** Deterministic clock for tests. */
    private fun clock(
        author: AuthorId,
        start: Long = 1_000L,
    ): HybridClock {
        var t = start
        return HybridClock(author) { t++ }
    }

    @Test
    fun F16_createUpdateDelete() {
        val s = Session.create("Grünewald forest", hugo, clock(hugo))
        val poi = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Spring", Fields.LAT to "49.65", Fields.LON to "6.17"))
        s.update(poi, mapOf(Fields.NOTE to "Clear water"))

        val state = s.state()
        assertEquals("Grünewald forest", state.name)
        val obj = state.objects.getValue(poi)
        assertEquals("Spring", obj.name)
        assertEquals("Clear water", obj.fields[Fields.NOTE])
        assertEquals(hugo, obj.createdBy)
        assertEquals(Visibility.PRIVATE, obj.visibility)

        s.delete(poi)
        assertTrue(poi !in s.state().objects)
        assertTrue(poi in s.state().deleted)
    }

    @Test
    fun emptyValueClearsField() {
        val s = Session.create("Test", hugo, clock(hugo))
        val poi = s.createObject(Kinds.POI, mapOf(Fields.NOTE to "to clear"))
        s.update(poi, mapOf(Fields.NOTE to ""))
        assertNull(
            s
                .state()
                .objects
                .getValue(poi)
                .fields[Fields.NOTE],
        )
    }

    @Test
    fun F08_arrivalOrderChangesNothing() {
        val a = Session.create("Shared", hugo, clock(hugo))
        val p1 = a.createObject(Kinds.POI, mapOf(Fields.NAME to "A"), Visibility.SHARED)
        val p2 = a.createObject(Kinds.POI, mapOf(Fields.NAME to "B"), Visibility.SHARED)
        a.update(p1, mapOf(Fields.NAME to "A2"))
        a.delete(p2)
        a.appendCustom("module.future", p1, mapOf("x" to "1"))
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
    fun F08_concurrentEditsLatestWinsAndNothingIsLost() {
        val hugoSession = Session.create("Crew", hugo, clock(hugo, start = 1_000))
        val poi = hugoSession.createObject(Kinds.POI, mapOf(Fields.NAME to "Meeting point"), Visibility.SHARED)

        val margauxSession = Session(hugoSession.id, margaux, clock(margaux, start = 5_000))
        margauxSession.receive(hugoSession.shareableEvents())

        // Both edit different fields, and the same field, without having seen each other.
        hugoSession.update(poi, mapOf(Fields.NOTE to "Hugo's side"))
        margauxSession.update(poi, mapOf(Fields.NAME to "Car park RV", Fields.NOTE to "Margaux's side"))

        hugoSession.receive(margauxSession.shareableEvents())
        margauxSession.receive(hugoSession.shareableEvents())

        val h = hugoSession.state().objects.getValue(poi)
        val m = margauxSession.state().objects.getValue(poi)
        assertEquals(h, m)
        assertEquals("Car park RV", h.name)
        // Margaux's clock is ahead: her note is the most recent.
        assertEquals("Margaux's side", h.fields[Fields.NOTE])
    }

    @Test
    fun duplicatesAreIgnored() {
        val a = Session.create("A", hugo, clock(hugo))
        a.createObject(Kinds.POI, visibility = Visibility.SHARED)
        val b = Session(a.id, margaux, clock(margaux))
        assertEquals(2, b.receive(a.log.events()))
        assertEquals(0, b.receive(a.log.events()))
    }

    @Test
    fun eventsOfAnotherSessionAreIgnored() {
        val a = Session.create("A", hugo, clock(hugo))
        val b = Session.create("B", margaux, clock(margaux))
        assertEquals(0, b.receive(a.log.events()))
    }

    @Test
    fun F17_privateObjectIsNeverSent() {
        val s = Session.create("My area", hugo, clock(hugo))
        val secret = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Key hiding place"))
        val public = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Car park"), Visibility.SHARED)
        s.update(secret, mapOf(Fields.NOTE to "under the stone"))

        val shared = s.shareableEvents()
        assertFalse(shared.any { it.objectId == secret })
        assertTrue(shared.any { it.objectId == public })
    }

    @Test
    fun F17_sharingSendsHistoryAndDeletionPropagates() {
        val s = Session.create("My area", hugo, clock(hugo))
        val poi = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"))
        s.setVisibility(poi, Visibility.SHARED)

        val other = Session(s.id, margaux, clock(margaux, start = 10_000))
        other.receive(s.shareableEvents())
        assertEquals(
            "Shelter",
            other
                .state()
                .objects
                .getValue(poi)
                .name,
        )

        s.delete(poi)
        other.receive(s.shareableEvents())
        assertTrue(poi !in other.state().objects)
    }

    @Test
    fun unknownEventsAreKeptAndRelayed() {
        val s = Session.create("A", hugo, clock(hugo))
        s.appendCustom("module.unknown", fields = mapOf("data" to "42"))
        assertEquals(1, s.state().unknownEvents)
        assertTrue(s.shareableEvents().any { it.type == "module.unknown" })
    }
}
