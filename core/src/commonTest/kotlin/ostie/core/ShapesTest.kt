package ostie.core

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Block L1 (F-20): lines and areas drawn by hand, their length and surface, and what is stored. */
class ShapesTest {
    // A square of about 1 km a side near Metz: 0.009° of latitude is about 1 km.
    private val sw = LatLon(49.10, 6.20)
    private val nw = UtmProjection.destination(sw, 0.0, 1000.0)
    private val ne = UtmProjection.destination(nw, 90.0, 1000.0)
    private val se = UtmProjection.destination(sw, 90.0, 1000.0)

    @Test
    fun F20_aLineMeasuresItsSegmentsAndAnAreaAlsoItsClosingSide() {
        assertEquals(2000.0, Shapes.length(listOf(sw, nw, ne), closed = false), 5.0)
        assertEquals(4000.0, Shapes.length(listOf(sw, nw, ne, se), closed = true), 10.0)
        assertEquals(0.0, Shapes.length(listOf(sw), closed = true))
    }

    @Test
    fun F20_theSurfaceOfAnAreaInSquareMetresWhicheverWayItIsDrawn() {
        assertEquals(1_000_000.0, Shapes.surface(listOf(sw, nw, ne, se)), 10_000.0)
        assertEquals(1_000_000.0, Shapes.surface(listOf(se, ne, nw, sw)), 10_000.0)
        assertEquals(500_000.0, Shapes.surface(listOf(sw, nw, ne)), 5_000.0)
        // Fewer than three points enclose nothing.
        assertEquals(0.0, Shapes.surface(listOf(sw, nw)))
    }

    @Test
    fun F20_aShapeIsStoredWithTheFieldsOfFormatVersion1Only() {
        val me = AuthorId("hugo")
        var t = 1L
        val session = Session.create("Test", me, HybridClock(me) { t++ })
        val id = Shapes.save(session, Kinds.AREA, "Zone 1", Colours.BLUE, listOf(sw, nw, ne))
        val o = session.state().objects.getValue(id)
        assertEquals(Kinds.AREA, o.kind)
        assertEquals("Zone 1", o.name)
        assertEquals(Colours.BLUE, o.colour)
        assertEquals(listOf(sw, nw, ne).size, LinePath.decode(o.fields).size)
        assertEquals(
            setOf(Fields.KIND, Fields.VISIBILITY, Fields.NAME, Fields.COLOUR, LinePath.field(0)),
            o.fields.keys,
        )
        // One event: a shape is written when it is done, not point by point.
        assertEquals(1, session.log.events().count { it.objectId == id })
    }

    @Test
    fun F20_anAreaNeedsThreePointsALineTwoAndOnlyLinesAndAreasAreShapes() {
        val me = AuthorId("hugo")
        val session = Session.create("Test", me, HybridClock(me) { 1L })
        assertFailsWith<IllegalArgumentException> { Shapes.save(session, Kinds.AREA, "A", Colours.RED, listOf(sw, nw)) }
        assertFailsWith<IllegalArgumentException> { Shapes.save(session, Kinds.LINE, "L", Colours.RED, listOf(sw)) }
        assertFailsWith<IllegalArgumentException> {
            Shapes.save(
                session,
                Kinds.POI,
                "P",
                Colours.RED,
                listOf(sw, nw, ne),
            )
        }
        assertFailsWith<IllegalArgumentException> { Shapes.save(session, Kinds.LINE, "L", "pink", listOf(sw, nw)) }
        assertEquals(2, Shapes.minPoints(Kinds.LINE))
        assertEquals(3, Shapes.minPoints(Kinds.AREA))
    }
}
