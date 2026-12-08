package ostie.core

import ostie.core.grid.LatLon
import ostie.core.io.SessionFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lines, areas, colours and photo references, as described in `docs/formats/objects.md`. */
class ObjectFieldsTest {
    private val hugo = AuthorId("hugo")
    private val margaux = AuthorId("margaux")

    private val corners = listOf(LatLon(49.61, 6.13), LatLon(49.61, 6.14), LatLon(49.62, 6.14), LatLon(49.62, 6.13))
    private val photoA = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08"
    private val photoB = "60303ae22b998861bce3b28f33eec1be758a213c86c93c076dbe9f558c11c752"

    private fun clock(author: AuthorId): HybridClock {
        var t = 1_000L
        return HybridClock(author) { t++ }
    }

    private fun reload(s: Session): Session = SessionFile.read(SessionFile.backup(s), hugo, clock(hugo))

    @Test
    fun F20_aFourPointAreaSurvivesBackupAndRead() {
        val s = Session.create("Exercise", hugo, clock(hugo))
        val area =
            s.createObject(
                Kinds.AREA,
                mapOf(
                    Fields.NAME to "Danger zone",
                    Fields.COLOUR to Colours.ORANGE,
                    LinePath.field(0) to LinePath.encode(corners),
                ),
            )

        val back = reload(s)
        assertEquals(s.state().objects, back.state().objects)
        val read = back.state().objects.getValue(area)
        assertEquals(Kinds.AREA, read.kind)
        assertEquals("Danger zone", read.name)
        assertEquals(Colours.ORANGE, read.colour)
        assertEquals(corners, LinePath.decode(read.fields))
    }

    @Test
    fun F20_aLineWithNameAndColourSurvivesBackupAndRead() {
        val s = Session.create("Exercise", hugo, clock(hugo))
        val line = s.createObject(Kinds.LINE, mapOf(Fields.NAME to "Route north", Fields.COLOUR to Colours.BLUE))
        // Drawn in two goes: the second go adds a chunk, as a track does.
        s.update(line, mapOf(LinePath.field(0) to LinePath.encode(corners.take(2))))
        s.update(line, mapOf(LinePath.field(1) to LinePath.encode(corners.drop(2))))

        val back = reload(s)
        assertEquals(s.state().objects, back.state().objects)
        val read = back.state().objects.getValue(line)
        assertEquals(Kinds.LINE, read.kind)
        assertEquals("Route north", read.name)
        assertEquals(Colours.BLUE, read.colour)
        assertEquals(corners, LinePath.decode(read.fields))
    }

    @Test
    fun F20_anUnknownOrMissingColourReadsAsTheDefault() {
        val s = Session.create("Exercise", hugo, clock(hugo))
        val unknown = s.createObject(Kinds.LINE, mapOf(Fields.COLOUR to "#ff00ff"))
        val missing = s.createObject(Kinds.LINE)

        val objects = reload(s).state().objects
        assertEquals(Colours.DEFAULT, objects.getValue(unknown).colour)
        assertEquals(Colours.DEFAULT, objects.getValue(missing).colour)
        // The value written stays in the journal: a newer version that knows the colour will show it.
        assertEquals("#ff00ff", objects.getValue(unknown).fields[Fields.COLOUR])
    }

    @Test
    fun F03_aPointWithSymbolTextAndPhotoSurvivesBackupAndRead() {
        val s = Session.create("Exercise", hugo, clock(hugo))
        val point =
            s.createObject(
                Kinds.POI,
                mapOf(
                    Fields.LAT to "49.6116",
                    Fields.LON to "6.1319",
                    Fields.SYMBOL to "water",
                    Fields.NAME to "Spring, clear water",
                    Fields.PHOTO to photoA,
                ),
            )

        val back = reload(s)
        assertEquals(s.state().objects, back.state().objects)
        val read = back.state().objects.getValue(point)
        assertEquals("water", read.fields[Fields.SYMBOL])
        assertEquals("Spring, clear water", read.name)
        assertEquals(photoA, read.photo)
    }

    @Test
    fun F03_aMalformedPhotoReferenceIsRejectedWhenSet() {
        val s = Session.create("Exercise", hugo, clock(hugo))
        val point = s.createObject(Kinds.POI)
        val malformed =
            listOf("IMG_0042.jpg", photoA.uppercase(), photoA.dropLast(1), photoA + "0", photoA.replace('9', 'g'))
        for (value in malformed) {
            assertFailsWith<IllegalArgumentException>(value) { s.update(point, mapOf(Fields.PHOTO to value)) }
            assertFailsWith<IllegalArgumentException>(value) {
                s.createObject(Kinds.POI, mapOf(Fields.PHOTO to value))
            }
        }
        assertNull(
            s
                .state()
                .objects
                .getValue(point)
                .photo,
        )

        s.update(point, mapOf(Fields.PHOTO to photoA))
        assertEquals(
            photoA,
            s
                .state()
                .objects
                .getValue(point)
                .photo,
        )
        // An empty value removes the photo, like any other field.
        s.update(point, mapOf(Fields.PHOTO to ""))
        assertNull(
            s
                .state()
                .objects
                .getValue(point)
                .photo,
        )
    }

    @Test
    fun F03_aMalformedPhotoReferenceReceivedFromElsewhereReadsAsNoPhoto() {
        val theirs = Session.create("Exercise", margaux, clock(margaux))
        val point = theirs.createObject(Kinds.POI, visibility = Visibility.SHARED)
        val forged =
            theirs.log
                .events()
                .last()
                .let { it.copy(fields = it.fields + (Fields.PHOTO to "../../secret")) }

        val mine = Session(theirs.id, hugo, clock(hugo))
        mine.receive(listOf(forged))
        assertNull(
            mine
                .state()
                .objects
                .getValue(point)
                .photo,
        )
    }

    @Test
    fun F17_aPrivateObjectsPhotoAndPathAreNeverInAnExport() {
        val s = Session.create("Exercise", hugo, clock(hugo))
        val secretPath = LinePath.encode(corners)
        val sharedPath = LinePath.encode(listOf(LatLon(50.1, 5.1), LatLon(50.2, 5.2)))
        s.createObject(Kinds.POI, mapOf(Fields.NAME to "Cache", Fields.PHOTO to photoA))
        s.createObject(Kinds.AREA, mapOf(Fields.NAME to "Hide", LinePath.field(0) to secretPath))
        val line = s.createObject(Kinds.LINE, mapOf(Fields.NAME to "Way in"))
        s.update(line, mapOf(LinePath.field(0) to secretPath))
        s.createObject(Kinds.POI, mapOf(Fields.NAME to "Car park", Fields.PHOTO to photoB), Visibility.SHARED)
        s.createObject(Kinds.LINE, mapOf(LinePath.field(0) to sharedPath), Visibility.SHARED)

        val export = SessionFile.export(s)
        assertFalse(export.contains(photoA))
        assertFalse(export.contains(secretPath))
        for (name in listOf("Cache", "Hide", "Way in")) assertFalse(export.contains(name), name)
        // The export is not empty for all that: what is shared is in it.
        assertTrue(export.contains(photoB))
        assertTrue(export.contains(sharedPath))
        // The backup, for oneself only, holds everything.
        assertTrue(SessionFile.backup(s).contains(photoA))
    }
}
