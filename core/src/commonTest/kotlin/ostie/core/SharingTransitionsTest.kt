package ostie.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * One test per row of the table "What each transition sends" of `docs/formats/objects.md`.
 * The tests state what the code does today; rows 9 and 10 carry an open question, marked below.
 */
class SharingTransitionsTest {
    private val hugo = AuthorId("hugo")
    private val margaux = AuthorId("margaux")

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
    private fun otherDevice(of: Session): Session = Session(of.id, margaux, clock(margaux, start = 100_000))

    /** What `shareableEvents()` holds about one object: the event types, in journal order. */
    private fun Session.sent(id: ObjectId): List<String> =
        shareableEvents().filter { it.objectId == id }.map { it.type }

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
        assertEquals(listOf(create), s.sent(o))
    }

    @Test
    fun F17_row3_privateToShared_sendsTheWholeHistory() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"))
        s.update(o, mapOf(Fields.NOTE to "written while private"))
        s.setVisibility(o, Visibility.SHARED)

        assertEquals(listOf(create, update, update), s.sent(o))
        // What was written while the object was private leaves with it.
        assertTrue(s.shareableEvents().any { it.fields[Fields.NOTE] == "written while private" })
    }

    @Test
    fun F17_row4_sharedToPrivate_sendsNothingMore_andTheOtherSideIsNotTold() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"), Visibility.SHARED)
        val other = otherDevice(s)
        other.receive(s.shareableEvents())

        s.setVisibility(o, Visibility.PRIVATE)

        // Nothing of the object is sendable any more, not even the change of visibility itself.
        assertEquals(emptyList(), s.sent(o))
        assertEquals(0, other.receive(s.shareableEvents()))
        // The other side keeps what it received, still marked shared.
        assertEquals(
            Visibility.SHARED,
            other
                .state()
                .objects
                .getValue(o)
                .visibility,
        )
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

        assertEquals(listOf(create, update), s.sent(o))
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

        assertEquals(listOf(create, delete), s.sent(o))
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
    fun F17_row9_deleteAfterSharedToPrivate_sendsNothing_andTheOtherSideKeepsTheObject() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"), Visibility.SHARED)
        val other = otherDevice(s)
        other.receive(s.shareableEvents())

        s.setVisibility(o, Visibility.PRIVATE)
        s.delete(o)

        // OPEN QUESTION (docs/formats/objects.md, "Open questions", 1): the deletion is not sent, so the
        // other side keeps the object for ever and never learns it is gone. This test states today's
        // behaviour; it is not a decision that the behaviour is right.
        assertEquals(emptyList(), s.sent(o))
        assertEquals(0, other.receive(s.shareableEvents()))
        assertEquals(
            "Shelter",
            other
                .state()
                .objects
                .getValue(o)
                .name,
        )
    }

    @Test
    fun F17_row10_sharedAgainBySomeoneElse_sendsWhatWasWrittenWhilePrivate() {
        val s = session()
        val o = s.createObject(Kinds.POI, mapOf(Fields.NAME to "Shelter"), Visibility.SHARED)
        val other = otherDevice(s)
        other.receive(s.shareableEvents())

        s.setVisibility(o, Visibility.PRIVATE)
        s.update(o, mapOf(Fields.NOTE to "for me only"))
        assertEquals(emptyList(), s.sent(o))

        // The other device still holds the object as shared and writes its visibility again, later.
        other.setVisibility(o, Visibility.SHARED)
        s.receive(other.shareableEvents())

        // OPEN QUESTION (docs/formats/objects.md, "Open questions", 2): visibility is a field like any
        // other, so the most recent value wins, whoever wrote it. Someone else's device has made Hugo's
        // object shared again, and the note Hugo wrote while it was private is now sendable.
        assertEquals(
            Visibility.SHARED,
            s
                .state()
                .objects
                .getValue(o)
                .visibility,
        )
        assertTrue(s.shareableEvents().any { it.fields[Fields.NOTE] == "for me only" })
    }
}
