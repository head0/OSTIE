package ostie.core.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** D-55: how an installed map is shown over the one below it, kept per map in the index. */
class MapLookTest {
    private fun map(stem: String) = InstalledMap(stem, "Name of $stem")

    @Test
    fun D55_theLookIsWrittenAndReadBack() {
        val index =
            MapIndex()
                .install(map("a"))
                .install(map("b"))
                .cycleLook("a", vector = false)
                .cycleLook("b", vector = true)
        val back = MapIndex.decode(index.encode())
        assertEquals(index, back)
        assertEquals(SeeThrough.SIXTY, back.maps.first { it.stem == "a" }.seeThrough)
        assertTrue(back.maps.first { it.stem == "b" }.linesOnly)
    }

    @Test
    fun D55_anIndexOfVersion2ReadsWithoutLossAndShowsEveryMapOpaqueAndComplete() {
        val v2 =
            """{"maps":[{"stem":"s1","name":"Luxembourg","regionId":"luxembourg","catalogued":{"map":"ab"}},""" +
                """{"stem":"s2","name":"Dec 9"}],"retired":["old"],"version":2}"""
        val index = MapIndex.decode(v2)
        assertEquals(listOf("s1", "s2"), index.maps.map { it.stem })
        assertEquals("luxembourg", index.maps[0].regionId)
        assertEquals(mapOf("map" to "ab"), index.maps[0].catalogued)
        assertEquals(listOf("old"), index.retired)
        assertTrue(index.maps.all { it.seeThrough == SeeThrough.OPAQUE && !it.linesOnly })
        // Written back as the current version, with nothing of the old one lost.
        assertEquals(index.copy(version = 3), MapIndex.decode(index.encode()))
    }

    @Test
    fun D55_anImageMapGoesOpaqueThenSixtyThirtyOwnThenOpaqueAgain() {
        var m = map("a")
        val seen = mutableListOf(m.seeThrough)
        repeat(4) {
            m = m.cycled(vector = false)
            seen += m.seeThrough
        }
        assertEquals(
            listOf(SeeThrough.OPAQUE, SeeThrough.SIXTY, SeeThrough.THIRTY, SeeThrough.OWN, SeeThrough.OPAQUE),
            seen,
        )
        assertFalse(m.linesOnly, "an image map never gets lines only")
    }

    @Test
    fun D55_aDrawnMapOnlyGoesBetweenCompleteAndLinesOnly() {
        val once = map("a").cycled(vector = true)
        assertTrue(once.linesOnly)
        assertEquals(SeeThrough.OPAQUE, once.seeThrough, "a drawn map has no see-through")
        assertFalse(once.cycled(vector = true).linesOnly)
    }

    @Test
    fun D55_theStepsAreOpaqueSixtyThirtyAndTheUsersOwnValue() {
        assertEquals(1.0, SeeThrough.OPAQUE.opacity(own = 50))
        assertEquals(0.6, SeeThrough.SIXTY.opacity(own = 50))
        assertEquals(0.3, SeeThrough.THIRTY.opacity(own = 50))
        assertEquals(0.2, SeeThrough.OWN.opacity(own = 20))
    }

    @Test
    fun D55_theOwnValueMovesByTenAndStaysBetweenTenAndNinety() {
        assertEquals(60, SeeThrough.ownAfter(50, +1))
        assertEquals(40, SeeThrough.ownAfter(50, -1))
        assertEquals(90, SeeThrough.ownAfter(90, +1))
        assertEquals(10, SeeThrough.ownAfter(10, -1))
    }

    @Test
    fun D55_cyclingOneMapLeavesTheOthersAndTheOrder() {
        val index = MapIndex().install(map("a")).install(map("b")).cycleLook("a", vector = false)
        assertEquals(listOf("b", "a"), index.maps.map { it.stem })
        assertEquals(SeeThrough.OPAQUE, index.maps.first { it.stem == "b" }.seeThrough)
        assertEquals(index, index.cycleLook("nothing", vector = false))
    }

    @Test
    fun D55_expertModeOffShowsEveryMapOpaqueAndCompleteWhateverIsSaved() {
        val image = map("a").copy(seeThrough = SeeThrough.THIRTY)
        val drawn = map("b").copy(linesOnly = true)
        assertEquals(MapLook(), image.look(expert = false, vector = false, own = 50))
        assertEquals(MapLook(), drawn.look(expert = false, vector = true, own = 50))
        // And the saved choice is back when expert mode is turned on again.
        assertEquals(MapLook(opacity = 0.3), image.look(expert = true, vector = false, own = 50))
        assertEquals(MapLook(linesOnly = true), drawn.look(expert = true, vector = true, own = 50))
    }

    @Test
    fun D55_aSettingThatDoesNotFitTheKindOfMapIsIgnored() {
        val stale = map("a").copy(seeThrough = SeeThrough.SIXTY, linesOnly = true)
        assertEquals(MapLook(opacity = 0.6), stale.look(expert = true, vector = false, own = 50))
        assertEquals(MapLook(linesOnly = true), stale.look(expert = true, vector = true, own = 50))
    }

    @Test
    fun D55_aNewMapIsOpaqueAndComplete() {
        assertEquals(MapLook(), map("a").look(expert = true, vector = false, own = 50))
        assertEquals(MapLook(), map("a").look(expert = true, vector = true, own = 50))
    }
}
