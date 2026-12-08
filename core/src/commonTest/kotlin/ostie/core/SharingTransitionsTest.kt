package ostie.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * One test per row of the table "What each transition sends" of `docs/formats/objects.md`.
 * The rules are those of D-35 (taking an object back reaches the others) and D-36 (only the
 * creator decides the visibility of an object).
 */
class SharingTransitionsTest {
    private val hugo = AuthorId("hugo")
    private val margaux = AuthorId("margaux")
    private val lea = AuthorId("lea")

    private val create = EventTypes.CREATE
    private val update = EventTypes.UPDATE
    private val delete = EventTypes.DELETE

    private fun clock(
        author: AuthorId,
        start: Long = 1_000L,
    ): HybridClock {
        var t = start
        return HybridClock(author) { t++ }
    }

    private fun session(): Session = Session.create("Exercise", hugo, clock(hugo))

    /** The device of someone else in the session, its clock ahead of Hugo's. */
    private fun otherDevice(
        of: Session,
        who: AuthorId = margaux,
    ): Session = Session(of.id, who, clock(who, start = 100_000))

    /** What `shareableEvents()` holds about one object, in journal order. */
    private fun Session.sent(id: ObjectId): List<Event> = shareableEvents().filter { it.objectId == id }

    private fun Session.sentTypes(id: ObjectId): List<String> = sent(id).map { it.type }

    /** An event written by a device that goes around the checks of [Session]: what a faulty peer could send. */
    private fun forged(
        session: Session,
        author: AuthorId,
        objectId: ObjectId,
        fields: Map<String, String>,
        millis: Long = 900_000,
    ): Event = Event(EventId.new(), session.id, Stamp(millis, 0, author), update, objectId, fields)

    private val onlyPrivate = mapOf(Fields.VISIBILITY to Visibility.PRIVATE.code)

    @Test
    fun F17_row1_createdPrivate_sendsNothing() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Cache"))
        assertEquals(emptyList(), s.sent(o))
    }

    @Test
    fun F17_row2_createdShared_sendsItsCreation() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Car park"), Visibility.SHARED)
        assertEquals(listOf(create), s.sentTypes(o))
    }

    @Test
    fun F17_row3_privateToShared_sendsTheWholeHistory() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"))
        s.update(o, mapOf(Fields.NOTE to "written while private"))
        s.setVisibility(o, Visibility.SHARED)

        assertEquals(listOf(create, update, update), s.sentTypes(o))
        // What was written while the object was private leaves with it.
        assertTrue(s.sent(o).any { it.fields[Fields.NOTE] == "written while private" })
    }

    @Test
    fun F17_row4_sharedToPrivate_sendsOnlyTheWithdrawal_andTheObjectLeavesTheOthers() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"), Visibility.SHARED)
        val other = otherDevice(s)
        other.receive(s.shareableEvents())
        assertTrue(o in other.state().objects)

        s.setVisibility(o, Visibility.PRIVATE)

        // One event, and nothing in it but the visibility: the others learn nothing they did not have.
        assertEquals(listOf(onlyPrivate), s.sent(o).map { it.fields })
        assertEquals(1, other.receive(s.shareableEvents()))
        assertTrue(o !in other.state().objects)
        assertTrue(o in other.state().withdrawn)
        // The owner keeps the object.
        assertEquals(
            "Shelter",
            s
                .state()
                .objects
                .getValue(o)
                .name,
        )
        assertTrue(s.state().withdrawn.isEmpty())
    }

    @Test
    fun F17_row5_editWhilePrivate_sendsNothing() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Cache"))
        s.update(o, mapOf(Fields.NOTE to "under the stone"))
        assertEquals(emptyList(), s.sent(o))
    }

    @Test
    fun F17_row6_editWhileShared_sendsTheEdit() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Car park"), Visibility.SHARED)
        val other = otherDevice(s)
        other.receive(s.shareableEvents())

        s.update(o, mapOf(Fields.NOTE to "full on Sundays"))

        assertEquals(listOf(create, update), s.sentTypes(o))
        other.receive(s.shareableEvents())
        assertEquals(
            "full on Sundays",
            other
                .state()
                .objects
                .getValue(o)
                .fields[Fields.NOTE],
        )
    }

    @Test
    fun F17_row7_deleteWhileShared_sendsTheDeletion() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Car park"), Visibility.SHARED)
        val other = otherDevice(s)
        other.receive(s.shareableEvents())

        s.delete(o)

        assertEquals(listOf(create, delete), s.sentTypes(o))
        other.receive(s.shareableEvents())
        assertTrue(o !in other.state().objects)
        assertTrue(o in other.state().deleted)
    }

    @Test
    fun F17_row8_deleteWhilePrivate_sendsNothing() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Cache"))
        s.delete(o)
        assertEquals(emptyList(), s.sent(o))
    }

    @Test
    fun F17_row9_editAfterSharedToPrivate_sendsOnlyTheWithdrawal() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"), Visibility.SHARED)
        s.setVisibility(o, Visibility.PRIVATE)
        s.update(o, mapOf(Fields.NOTE to "for me only", Fields.NAME to "My shelter"))

        assertEquals(listOf(onlyPrivate), s.sent(o).map { it.fields })
    }

    @Test
    fun F17_row10_deleteAfterSharedToPrivate_sendsOnlyTheWithdrawal() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"), Visibility.SHARED)
        val early = otherDevice(s)
        early.receive(s.shareableEvents())
        // Léa has the object too, but is out of reach when it is taken back and deleted.
        val late = otherDevice(s, lea)
        late.receive(s.shareableEvents())
        s.setVisibility(o, Visibility.PRIVATE)
        early.receive(s.shareableEvents())

        s.delete(o)

        // The deletion is not sent, and need not be: the withdrawal already removed the object from the
        // others, and it stays sendable for the device that has not heard it yet.
        assertEquals(listOf(onlyPrivate), s.sent(o).map { it.fields })
        assertEquals(0, early.receive(s.shareableEvents()))
        assertTrue(o !in early.state().objects)
        assertEquals(1, late.receive(s.shareableEvents()))
        assertTrue(o !in late.state().objects)
    }

    @Test
    fun F17_row11_sharedAgain_sendsTheWholeHistory_andTheObjectComesBack() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"), Visibility.SHARED)
        val other = otherDevice(s)
        other.receive(s.shareableEvents())
        s.setVisibility(o, Visibility.PRIVATE)
        s.update(o, mapOf(Fields.NOTE to "written while private"))
        other.receive(s.shareableEvents())
        assertTrue(o !in other.state().objects)

        s.setVisibility(o, Visibility.SHARED)

        // As in row 3: what was written while private leaves with the object.
        assertEquals(listOf(create, update, update, update), s.sentTypes(o))
        other.receive(s.shareableEvents())
        val back = other.state().objects.getValue(o)
        assertEquals(Visibility.SHARED, back.visibility)
        assertEquals("written while private", back.fields[Fields.NOTE])
        assertTrue(other.state().withdrawn.isEmpty())
    }

    @Test
    fun F17_row12_visibilityWrittenBySomeoneElse_hasNoEffect() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"), Visibility.SHARED)
        val other = otherDevice(s)
        other.receive(s.shareableEvents())

        // Someone else cannot take Hugo's object back: the app refuses, and an event written anyway is ignored.
        assertFailsWith<IllegalArgumentException> { other.setVisibility(o, Visibility.PRIVATE) }
        s.receive(listOf(forged(s, margaux, o, onlyPrivate)))
        assertEquals(
            Visibility.SHARED,
            s
                .state()
                .objects
                .getValue(o)
                .visibility,
        )
        assertEquals(Visibility.SHARED, s.state().visibilityOf(o))

        // Nor share it again once Hugo has taken it back. This was the hole of the first version of this
        // table: the most recent `visibility` won, whoever wrote it, and Hugo's private note became sendable.
        s.setVisibility(o, Visibility.PRIVATE)
        s.update(o, mapOf(Fields.NOTE to "for me only"))
        assertFailsWith<IllegalArgumentException> { other.setVisibility(o, Visibility.SHARED) }
        val reshare = forged(s, margaux, o, mapOf(Fields.VISIBILITY to Visibility.SHARED.code), millis = 950_000)
        assertEquals(1, s.receive(listOf(reshare)))

        assertEquals(
            Visibility.PRIVATE,
            s
                .state()
                .objects
                .getValue(o)
                .visibility,
        )
        assertEquals(listOf(onlyPrivate), s.sent(o).map { it.fields })
        assertFalse(s.shareableEvents().any { it.fields[Fields.NOTE] == "for me only" })
        // The ignored event stays in the journal (D-05: nothing received is thrown away).
        assertTrue(s.log.events().any { it.id == reshare.id })
    }

    @Test
    fun F17_row13_withdrawalIsRelayedByTheOthers_andNothingElse() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"), Visibility.SHARED)
        val relay = otherDevice(s)
        relay.receive(s.shareableEvents())
        // Léa got the object through Margaux and never hears Hugo directly.
        val far = otherDevice(s, lea)
        far.receive(relay.shareableEvents())
        assertTrue(o in far.state().objects)

        s.setVisibility(o, Visibility.PRIVATE)
        relay.receive(s.shareableEvents())

        assertEquals(listOf(onlyPrivate), relay.sent(o).map { it.fields })
        far.receive(relay.shareableEvents())
        assertTrue(o !in far.state().objects)
    }

    @Test
    fun F17_row14_withdrawalReachingADeviceThatNeverHadTheObject_showsNothing() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"), Visibility.SHARED)
        s.setVisibility(o, Visibility.PRIVATE)

        val other = otherDevice(s)
        other.receive(s.shareableEvents())

        // All it learns: an object it never saw, made by Hugo, was taken back at that time.
        assertEquals(
            listOf(onlyPrivate),
            other.log
                .events()
                .filter { it.objectId == o }
                .map { it.fields },
        )
        assertTrue(other.state().objects.isEmpty())
        // It does not pass on what it cannot check: without the creation, it does not know who may decide.
        assertEquals(emptyList(), other.sent(o))
    }

    @Test
    fun F17_row15_eventsArrivingInAnyOrder_giveTheSameResult() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"))
        s.setVisibility(o, Visibility.SHARED)
        s.update(o, mapOf(Fields.NOTE to "open"))
        val whileShared = s.shareableEvents()
        s.setVisibility(o, Visibility.PRIVATE)
        val all = (whileShared + s.shareableEvents()).distinctBy { it.id }

        repeat(30) { seed ->
            val other = otherDevice(s)
            for (e in all.shuffled(Random(seed))) {
                other.receive(listOf(e))
                // Whatever has arrived so far, an object whose creation is not known yet is never passed on.
                if (other.log.events().none { it.type == create }) assertEquals(emptyList(), other.sent(o))
            }
            assertTrue(o !in other.state().objects, "seed $seed")
            assertEquals(listOf(onlyPrivate), other.sent(o).map { it.fields }, "seed $seed")
        }

        // The withdrawal lost on the way: the others still have the object, as before D-35. Nothing worse.
        val missed = otherDevice(s)
        missed.receive(whileShared)
        assertTrue(o in missed.state().objects)
    }

    @Test
    fun F17_row16_takenBackAndEditedInOneGo_stillSendsOnlyTheVisibility() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"), Visibility.SHARED)
        val other = otherDevice(s)
        other.receive(s.shareableEvents())

        s.update(o, mapOf(Fields.NOTE to "for me only") + onlyPrivate)

        assertEquals(listOf(onlyPrivate), s.sent(o).map { it.fields })
        other.receive(s.shareableEvents())
        assertTrue(o !in other.state().objects)
        assertEquals(
            "for me only",
            s
                .state()
                .objects
                .getValue(o)
                .fields[Fields.NOTE],
        )
    }

    @Test
    fun F17_row17_redundantPrivateOnANeverSharedObject_sendsNothing() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Cache"))
        s.setVisibility(o, Visibility.PRIVATE)
        // No withdrawal for what was never shared: it would tell the others that the object exists.
        assertEquals(emptyList(), s.sent(o))
    }

    /** A deletion written by a device that goes around the checks of [Session]. */
    private fun forgedDelete(
        session: Session,
        author: AuthorId,
        objectId: ObjectId,
    ): Event = Event(EventId.new(), session.id, Stamp(900_000, 0, author), delete, objectId)

    @Test
    fun F17_row18_deleteBySomeoneElse_hasNoEffect() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Car park"), Visibility.SHARED)
        val other = otherDevice(s)
        other.receive(s.shareableEvents())
        val third = otherDevice(s, lea)
        third.receive(s.shareableEvents())

        // Margaux cannot remove Hugo's point for everyone (D-42): the device refuses to write it…
        assertFailsWith<IllegalArgumentException> { other.delete(o) }
        assertFalse(other.mayDecide(o))
        assertTrue(s.mayDecide(o))
        // …and a deletion written anyway is ignored by everyone, the device that wrote it included.
        val forgedDeletion = forgedDelete(s, margaux, o)
        for (device in listOf(s, other, third)) {
            assertEquals(1, device.receive(listOf(forgedDeletion)))
            assertTrue(o in device.state().objects)
            assertTrue(o !in device.state().deleted)
            // It stays in the journal (D-05) and is passed on with the rest of the shared object.
            assertTrue(device.sent(o).any { it.id == forgedDeletion.id })
        }
    }

    @Test
    fun F17_row19_deleteBySomeoneElseOfAPrivateObject_hasNoEffect() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"), Visibility.SHARED)
        s.setVisibility(o, Visibility.PRIVATE)

        // Margaux knows the object's id from the time it was shared.
        s.receive(listOf(forgedDelete(s, margaux, o)))

        assertEquals(
            "Shelter",
            s
                .state()
                .objects
                .getValue(o)
                .name,
        )
        assertEquals(listOf(onlyPrivate), s.sent(o).map { it.fields })
    }

    @Test
    fun F17_row20_deleteArrivingBeforeTheCreation_givesTheSameResultInAnyOrder() {
        val s = session()
        val kept = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Kept"), Visibility.SHARED)
        val gone = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Gone"), Visibility.SHARED)
        s.delete(gone)
        // One deletion by the creator, one by someone else.
        val all = s.shareableEvents() + forgedDelete(s, margaux, kept)

        repeat(30) { seed ->
            val other = otherDevice(s, lea)
            for (e in all.shuffled(Random(seed))) {
                other.receive(listOf(e))
                // As long as the creation is missing nobody is known to have authority: nothing is deleted.
                val created =
                    other.log
                        .events()
                        .filter { it.type == create }
                        .map { it.objectId }
                assertTrue(other.state().deleted.all { it in created }, "seed $seed")
            }
            assertEquals(setOf(kept), other.state().objects.keys, "seed $seed")
            assertEquals(setOf(gone), other.state().deleted, "seed $seed")
        }
    }

    @Test
    fun F17_row21_aDeletionByTheCreatorIsFinal() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Car park"), Visibility.SHARED)
        val other = otherDevice(s)
        other.receive(s.shareableEvents())
        s.delete(o)

        // Nothing written afterwards brings the object back, by the creator or by anyone.
        s.update(o, mapOf(Fields.NAME to "Car park again"))
        other.receive(s.shareableEvents())
        other.update(o, mapOf(Fields.NOTE to "too late"))
        s.receive(other.shareableEvents())

        for (device in listOf(s, other)) {
            assertTrue(o !in device.state().objects)
            assertTrue(o in device.state().deleted)
        }
    }
}
