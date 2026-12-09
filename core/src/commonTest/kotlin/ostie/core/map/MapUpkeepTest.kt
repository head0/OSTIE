package ostie.core.map

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** D-53: what a region is missing, updates, sizes. */
class MapUpkeepTest {
    private fun file(
        name: String,
        sha: String,
        bytes: Long = 1_000_000,
    ) = CatalogueFile(name, "https://example.org/$name", bytes, sha)

    private fun entry(
        names: String? = "n1",
        relief: String? = "r1",
        contours: String? = "c1",
        map: String = "m1",
    ) = CatalogueEntry(
        id = "lux",
        name = "Luxembourg",
        file = "lux.pmtiles",
        url = "https://example.org/lux.pmtiles",
        bytes = 50_000_000,
        sha256 = map,
        bbox = listOf(5.6, 49.4, 6.6, 50.2),
        maxzoom = 15,
        names = names?.let { file("lux.names", it) },
        relief = relief?.let { file("lux.relief", it) },
        contours = contours?.let { file("lux.contours", it, 17_000_000) },
    )

    /** A region installed from `entry`, as the app records it. */
    private fun installed(entry: CatalogueEntry) = InstalledMap("region-1", "Luxembourg", entry.id, entry.shas())

    private val all = setOf("map", "names", "relief", "contours")

    @Test
    fun D53_missingContoursAreReportedWhenTheCatalogueOffersThem() {
        val map = installed(entry())
        assertEquals(listOf("contours"), map.missing(all - "contours"))
        assertEquals(listOf("names", "contours"), map.missing(setOf("map", "relief")))
        assertEquals(emptyList(), map.missing(all))
    }

    @Test
    fun D53_aRegionTheCatalogueGivesNoContoursToIsMissingNothing() {
        val map = installed(entry(contours = null))
        assertEquals(emptyList(), map.missing(setOf("map", "names", "relief")))
    }

    @Test
    fun D53_aMapOfUnknownOriginIsMissingNothing() {
        // Opened from a file, cut from a source, or installed before C2b: nothing says what it should have.
        val map = InstalledMap("region-1", "Old", "lux")
        assertEquals(emptyList(), map.missing(setOf("map")))
        assertFalse(map.updateAvailable(entry()))
        assertEquals(emptyMap(), map.toFetch(setOf("map"), entry()))
    }

    @Test
    fun D53_onlyTheMissingFilesAreAskedFor() {
        val e = entry()
        val map = installed(e)
        val wanted = map.toFetch(setOf("map", "names"), e)
        assertEquals(listOf("relief", "contours"), wanted.keys.toList())
        // Each one is checked against the checksum the region was installed with.
        assertEquals("r1", wanted.getValue("relief").sha256)
        assertEquals(17_000_000L + 1_000_000L, wanted.values.sumOf { it.bytes })
    }

    @Test
    fun D53_nothingIsFetchedWithoutTheCatalogueOrWhenAnotherVersionIsOut() {
        val map = installed(entry())
        assertEquals(emptyMap(), map.toFetch(setOf("map"), null))
        // The catalogue moved on: a file of the new version must not be mixed with the old map.
        assertEquals(emptyMap(), map.toFetch(setOf("map"), entry(map = "m2")))
    }

    @Test
    fun D53_anInterruptedDownloadNamesWhatDidNotArrive() {
        val wanted = installed(entry()).toFetch(setOf("map"), entry())
        val asked = mutableListOf<String>()
        // The third file (contours) fails, as when the Wi-Fi goes away.
        val failed =
            blocking {
                fetchParts(wanted) { kind, _ ->
                    asked += kind
                    kind != "contours"
                }
            }
        assertEquals(listOf("contours"), failed)
        assertEquals(listOf("names", "relief", "contours"), asked)
        // The region is then listed with that gap.
        assertEquals(listOf("contours"), installed(entry()).missing(all - "contours"))
    }

    @Test
    fun D53_anUpdateIsSignalledWhenTheChecksumDiffers() {
        val map = installed(entry())
        assertFalse(map.updateAvailable(entry()), "same checksums: nothing to announce")
        assertTrue(map.updateAvailable(entry(map = "m2")))
        assertTrue(map.updateAvailable(entry(contours = "c2")))
        assertFalse(map.updateAvailable(entry(names = null)), "a file the catalogue dropped is not an update")
        assertFalse(map.updateAvailable(null), "offline: nothing is known")
    }

    @Test
    fun D53_aFileTheCatalogueAddedIsAnUpdate() {
        val map = installed(entry(contours = null))
        assertTrue(map.updateAvailable(entry()))
    }

    @Test
    fun D53_aMapInstalledBeforeFingerprintsIsNotUpdated() {
        val map = InstalledMap("region-1", "Luxembourg", "lux")
        assertFalse(map.updateAvailable(entry(map = "other")))
    }

    @Test
    fun D53_theWeightOfAMapIsTheSumOfItsFiles() {
        val sizes = mapOf("map" to 50L, "names" to 4L, "contours" to 17L)
        assertEquals(71L, weightOf { sizes[it] })
        assertEquals(0L, weightOf { null })
    }

    @Test
    fun D53_theIndexOfC2aStillReads() {
        val old =
            """{"version":1,"maps":[{"stem":"region-2","name":"Thionville – Metz","regionId":"thionville-metz"},""" +
                """{"stem":"region-1","name":"Dec 9, 2026"}],"retired":["region-0"]}"""
        val index = MapIndex.decode(old)
        assertEquals(listOf("region-2", "region-1"), index.maps.map { it.stem })
        assertEquals("thionville-metz", index.maps[0].regionId)
        assertNull(index.maps[0].catalogued)
        assertEquals(listOf("region-0"), index.retired)
    }

    @Test
    fun D53_whatIsRecordedSurvivesTheIndexFile() {
        val map = installed(entry())
        val back = MapIndex.decode(MapIndex().install(map).encode())
        assertEquals(map, back.maps.single())
        assertEquals(3, back.version)
    }

    /** Runs a suspend block that never really suspends: the tests need no coroutine library. */
    private fun <T> blocking(block: suspend () -> T): T {
        var out: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { out = it })
        return out!!.getOrThrow()
    }
}
