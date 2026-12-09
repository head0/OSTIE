package ostie.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PointEditsTest {
    private val hugo = AuthorId("hugo")
    private val session =
        run {
            var t = 1_000L
            Session.create("Ernz valley", hugo, HybridClock(hugo) { t++ })
        }
    private var saves = 0
    private val points = PointEdits({ session }) { saves++ }

    @Test
    fun A3_droppingAPointSavesTheSession() {
        val id = points.drop(mapOf(Fields.NAME to "Point 1"))

        assertEquals(1, saves)
        assertEquals(
            "Point 1",
            session
                .state()
                .objects[id]
                ?.fields
                ?.get(Fields.NAME),
        )
        assertEquals(Kinds.POI, session.state().objects[id]?.kind)
    }

    @Test
    fun A3_givingASymbolSavesTheSession() {
        val id = points.drop(mapOf(Fields.NAME to "Point 1"))

        points.update(id, mapOf(Fields.SYMBOL to "danger"))

        assertEquals(2, saves)
        assertEquals(
            "danger",
            session
                .state()
                .objects[id]
                ?.fields
                ?.get(Fields.SYMBOL),
        )
    }

    @Test
    fun A3_deletingAPointSavesTheSession() {
        val id = points.drop(mapOf(Fields.NAME to "Point 1"))

        points.delete(id)

        assertEquals(2, saves)
        assertNull(session.state().objects[id])
    }
}
