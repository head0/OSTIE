package ostie.core.map

import ostie.core.grid.LatLon
import ostie.core.map.MbTiles.Problem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** C7b, D-54: an MBTiles file made on a computer, converted on the phone. Untrusted input. */
class MbTilesTest {
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3)
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 9, 9)
    private val gzip = byteArrayOf(0x1F, 0x8B.toByte(), 8, 0, 0)

    private fun problem(block: () -> Unit) = assertFailsWith<MbTiles.Refused> { block() }.problem

    @Test
    fun C7b_anSqliteFileIsToldApart() {
        assertTrue(MbTiles.isSqlite("SQLite format 3".encodeToByteArray() + byteArrayOf(0, 16, 0)))
        assertFalse(MbTiles.isSqlite("SQLite format 2".encodeToByteArray() + byteArrayOf(0)))
        assertFalse(MbTiles.isSqlite("PMTiles".encodeToByteArray() + byteArrayOf(3)))
        assertFalse(MbTiles.isSqlite(ByteArray(0)))
    }

    @Test
    fun C7b_rowsCountedFromTheSouthLandOnTheRightTile() {
        // Around Marseille, the tile (12, 2108, 1500) of TileSourceTest: from the south it is row 4095 - 1500.
        val converter = MbTiles.Converter(format = "png")
        converter.add(12, 2108, 2595, png.size)
        val map = converter.finish(bounds = null)
        assertEquals(Tile(12, 2108, 1500).id, map.entries.single().tileId)
        val marseille = LatLon(43.30, 5.33)
        assertTrue(marseille.lat in map.southWest.lat..map.northEast.lat, "${map.southWest} ${map.northEast}")
        assertTrue(marseille.lon in map.southWest.lon..map.northEast.lon)
        // One tile at zoom 12 is about 0.088 degrees wide.
        assertEquals(0.0879, map.northEast.lon - map.southWest.lon, 0.0001)
        // The whole world at zoom 0: row 0 counted either way.
        assertEquals(Tile(0, 0, 0).id, MbTiles.tileId(0, 0, 0))
        assertEquals(Tile(1, 0, 1).id, MbTiles.tileId(1, 0, 0))
    }

    @Test
    fun C7b_tilesInAnyOrderComeOutInFileOrderWithTheirPlaceInTheData() {
        val converter = MbTiles.Converter(format = null)
        converter.add(13, 4217, 5191, 100) // row 3000 from the north
        converter.add(12, 2108, 2595, 40)
        converter.add(13, 4216, 5191, 60)
        val map = converter.finish(bounds = "5.30,43.28,5.36,43.32")
        assertEquals(map.entries.sortedBy { it.tileId }, map.entries)
        assertEquals(
            mapOf(Tile(12, 2108, 1500).id to 100L, Tile(13, 4216, 3000).id to 140L, Tile(13, 4217, 3000).id to 0L),
            map.entries.associate { it.tileId to it.offset },
        )
        assertEquals(200L, map.tilesLength)
        assertEquals(12 to 13, map.minZoom to map.maxZoom)
        assertEquals(LatLon(43.28, 5.30), map.southWest)
        assertEquals(LatLon(43.32, 5.36), map.northEast)
    }

    @Test
    fun C7b_imageTypeComesFromTheTilesAndMustBeOne() {
        val converter = MbTiles.Converter(format = "jpg")
        converter.type(jpeg)
        converter.type(jpeg)
        converter.add(0, 0, 0, jpeg.size)
        assertEquals(PmtilesWriter.TILES_JPEG, converter.finish(null).tileType)
        assertEquals(Problem.MIXED_TYPES, problem { MbTiles.Converter(null).apply { type(png) }.type(jpeg) })
        assertEquals(Problem.UNKNOWN_TYPE, problem { MbTiles.Converter(null).type("<html>".encodeToByteArray()) })
    }

    @Test
    fun C7b_vectorTilesAreRefused() {
        assertEquals(Problem.VECTOR, problem { MbTiles.Converter(format = "pbf") })
        assertEquals(Problem.VECTOR, problem { MbTiles.Converter(format = null).type(gzip) })
    }

    @Test
    fun C7b_noTilesIsRefused() {
        assertEquals(Problem.NO_TILES, problem { MbTiles.Converter(null).finish(null) })
    }

    @Test
    fun C7b_absurdZoomsOrPlacesAreRefused() {
        assertEquals(Problem.BAD_ZOOMS, problem { MbTiles.Converter(null).add(23, 0, 0, 5) })
        assertEquals(Problem.BAD_ZOOMS, problem { MbTiles.Converter(null).add(-1, 0, 0, 5) })
        assertEquals(Problem.BAD_BOUNDS, problem { MbTiles.Converter(null).add(2, 4, 0, 5) })
        assertEquals(Problem.BAD_BOUNDS, problem { MbTiles.Converter(null).add(2, 0, -1, 5) })
        assertNull(MbTiles.tileId(3, 0, 8))
        assertEquals(Problem.DAMAGED, problem { MbTiles.Converter(null).add(2, 0, 0, 0) })
        for (bounds in listOf(
            "5.36,43.28,5.30,43.32",
            "5,44,6,43",
            "-200,0,10,10",
            "0,-95,10,10",
            "a,b,c,d",
            "1,2,3",
        )) {
            val converter = MbTiles.Converter(null).apply { add(2, 0, 0, 5) }
            assertEquals(Problem.BAD_BOUNDS, problem { converter.finish(bounds) }, bounds)
        }
        // An empty bounds line is as good as none: the tiles give the area.
        assertEquals(
            LatLon(0.0, -180.0),
            MbTiles
                .Converter(null)
                .apply { add(1, 0, 1, 5) }
                .finish(" ")
                .southWest,
        )
    }

    @Test
    fun C7b_theSameTileTwiceIsADamagedFile() {
        val converter = MbTiles.Converter(null).apply { add(1, 0, 0, 5) }
        converter.add(1, 0, 0, 5)
        assertEquals(Problem.DAMAGED, problem { converter.finish(null) })
    }

    @Test
    fun C7b_tooManyTilesIsRefusedBeforeReadingThem() {
        assertEquals(Problem.TOO_MANY, problem { MbTiles.checkCount(MbTiles.MAX_TILES + 1L) })
        assertEquals(Problem.NO_TILES, problem { MbTiles.checkCount(0) })
        MbTiles.checkCount(MbTiles.MAX_TILES.toLong())
    }

    @Test
    fun C7b_theNameIsCleaned() {
        assertEquals("Ma carte", MbTiles.name("  Ma\u0007 carte "))
        assertEquals(SourceFile.MAX_NAME, MbTiles.name("x".repeat(500))?.length)
        assertNull(MbTiles.name("   "))
        assertNull(MbTiles.name(null))
    }
}
