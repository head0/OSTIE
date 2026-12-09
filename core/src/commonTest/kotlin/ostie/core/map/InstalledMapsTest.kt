package ostie.core.map

import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** D-53: several maps on the phone, the last installed on top. */
class InstalledMapsTest {
    private fun map(
        stem: String,
        region: String? = null,
    ) = InstalledMap(stem, "Name of $stem", region)

    private fun stems(index: MapIndex) = index.maps.map { it.stem }

    @Test
    fun D53_aNewMapDoesNotReplaceTheOthers() {
        val index = MapIndex().install(map("a1", "a")).install(map("b1", "b"))
        assertEquals(listOf("b1", "a1"), stems(index))
    }

    @Test
    fun D53_aRegionDownloadedAgainReplacesItsOwnCopyOnly() {
        val index = MapIndex().install(map("a1", "a")).install(map("b1", "b")).install(map("a2", "a"))
        assertEquals(listOf("a2", "b1"), stems(index))
        // The old copy is not listed any more, and waits to be deleted once the style no longer reads it.
        assertEquals(listOf("a1"), index.retired)
    }

    @Test
    fun D53_aMapWithoutARegionNeverReplacesAnother() {
        val index = MapIndex().install(map("f1")).install(map("f2"))
        assertEquals(listOf("f2", "f1"), stems(index))
        assertEquals(emptyList(), index.retired)
    }

    @Test
    fun D53_putOnTopChangesTheOrder() {
        val index =
            MapIndex()
                .install(map("a1"))
                .install(map("b1"))
                .install(map("c1"))
                .putOnTop("a1")
        assertEquals(listOf("a1", "c1", "b1"), stems(index))
        assertEquals(index, index.putOnTop("nothing"), "an unknown map changes nothing")
    }

    @Test
    fun D59_nextOnTopWithOneMapChangesNothing() {
        val one = MapIndex().install(map("a1"))
        assertEquals(one, one.nextOnTop())
        assertEquals(MapIndex(), MapIndex().nextOnTop())
    }

    @Test
    fun D59_nextOnTopWithTwoMapsSwapsThem() {
        val two = MapIndex().install(map("a1")).install(map("b1"))
        assertEquals(listOf("b1", "a1"), stems(two))
        assertEquals(listOf("a1", "b1"), stems(two.nextOnTop()))
        assertEquals(listOf("b1", "a1"), stems(two.nextOnTop().nextOnTop()))
    }

    @Test
    fun D59_nextOnTopWithThreeMapsBringsEachOneUpInTurn() {
        val three = MapIndex().install(map("a1")).install(map("b1")).install(map("c1"))
        val start = stems(three)
        val tops = mutableListOf<String>()
        var index = three
        repeat(3) {
            index = index.nextOnTop()
            tops += index.maps.first().stem
        }
        // Each map came up once, and the third press is back to the order of the start.
        assertEquals(start.toSet(), tops.toSet())
        assertEquals(3, tops.distinct().size)
        assertEquals(start, stems(index))
    }

    @Test
    fun D59_theOrderAfterNextOnTopIsReadBackAsItWas() {
        val index =
            MapIndex()
                .install(map("a1", "a"))
                .install(map("b1", "b"))
                .install(map("c1", "c"))
                .nextOnTop()
        assertEquals(index, MapIndex.decode(index.encode()))
        assertEquals(stems(index), stems(MapIndex.decode(index.encode())))
    }

    @Test
    fun D53_theOrderSurvivesBeingWrittenAndRead() {
        val index =
            MapIndex()
                .install(map("a1", "a"))
                .install(map("b1", "b"))
                .putOnTop("a1")
                .delete("b1")
        assertEquals(index, MapIndex.decode(index.encode()))
        assertEquals(listOf("a1"), stems(MapIndex.decode(index.encode())))
    }

    @Test
    fun D53_aDamagedIndexIsAnEmptyOne() {
        assertEquals(MapIndex(), MapIndex.decode("not json"))
        assertEquals(MapIndex(), MapIndex.decode(""))
    }

    @Test
    fun D53_deletingAMapLeavesTheOthersAndRetiresItsFiles() {
        val index = MapIndex().install(map("a1", "a")).install(map("b1", "b")).delete("a1")
        assertEquals(listOf("b1"), stems(index))
        assertEquals(listOf("a1"), index.retired)
        assertEquals(emptyList(), index.deleted().retired)
    }

    @Test
    fun D53_anOldMapWithNoKnownRegionIsListedUnderItsDate() {
        val index = MapIndex().settle(mapOf("region-1700" to 1700L)) { "day $it" }
        assertEquals(listOf(InstalledMap("region-1700", "day 1700", null)), index.maps)
    }

    @Test
    fun D53_filesUnknownToTheIndexGoUnderTheOthersNewestFirst() {
        val known = MapIndex().install(map("a1", "a"))
        val index = known.settle(mapOf("a1" to 50L, "old1" to 10L, "old2" to 20L)) { "day $it" }
        assertEquals(listOf("a1", "old2", "old1"), stems(index))
    }

    @Test
    fun D53_aMapWhoseFileIsGoneLeavesTheList_andARetiredFileIsNotTakenForAMap() {
        val index =
            MapIndex()
                .install(map("a1", "a"))
                .install(map("b1", "b"))
                .install(map("a2", "a"))
                .settle(mapOf("a1" to 1L, "a2" to 3L)) { "day $it" }
        assertEquals(listOf("a2"), stems(index), "b1 has no file; a1 is retired, not an old map")
        assertEquals(listOf("a1"), index.retired)
        assertEquals(emptyList(), index.settle(mapOf("a2" to 3L)) { "d" }.retired, "retired and gone: forgotten")
    }

    @Test
    fun D53_theUpperMapThatCoversAPointAnswers() {
        val upper = MapCoverage("upper", LatLon(49.0, 5.0), LatLon(50.0, 6.0))
        val lower = MapCoverage("lower", LatLon(48.0, 4.0), LatLon(49.5, 5.5))
        val both = LatLon(49.2, 5.2)
        val lowerOnly = LatLon(48.5, 4.5)
        val answers = mapOf("upper" to 10.0, "lower" to 20.0)
        val topFirst = listOf(upper, lower)
        assertEquals(10.0, topFirst.firstAnswer(both) { answers[it.stem] })
        assertEquals(20.0, topFirst.firstAnswer(lowerOnly) { answers[it.stem] })
        assertNull(topFirst.firstAnswer(LatLon(10.0, 10.0)) { answers[it.stem] })
    }

    @Test
    fun D53_aCoveringMapWithoutAnAnswerLeavesItToTheNext() {
        val upper = MapCoverage("upper", LatLon(49.0, 5.0), LatLon(50.0, 6.0))
        val lower = MapCoverage("lower", LatLon(48.0, 4.0), LatLon(49.5, 5.5))
        val relief = mapOf("lower" to 300.0)
        assertEquals(300.0, listOf(upper, lower).firstAnswer(LatLon(49.2, 5.2)) { relief[it.stem] })
    }
}
