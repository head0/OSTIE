package ostie.app

import kotlinx.coroutines.runBlocking
import ostie.core.map.Tile
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A5 (D-63, audit finding 6): a cut counts the tiles that did not arrive and tries them once more,
 * so a map with holes is never installed without a word. A fake source stands for the network.
 */
class AreaCutterTest {
    private val tiles = (0 until 20).map { Tile(5, it, 0) }

    private fun cut(fetch: (Tile) -> ByteArray?): Pair<Int, List<Tile>> {
        val kept = ArrayList<Tile>()
        val missing = runBlocking { fetchTiles(tiles, fetch, { tile, _ -> kept += tile }) {} }
        return missing to kept
    }

    @Test
    fun everyTileArrives() {
        val (missing, kept) = cut { byteArrayOf(1) }
        assertEquals(0, missing)
        assertEquals(tiles, kept)
    }

    @Test
    fun aTileThatFailsOnceIsTriedAgain() {
        val tried = HashSet<Tile>()
        val (missing, kept) =
            cut {
                if (tried.add(it) &&
                    it.x % 3 == 0
                ) {
                    throw IOException("timeout")
                } else {
                    byteArrayOf(1)
                }
            }
        assertEquals(0, missing)
        assertEquals(tiles.toSet(), kept.toSet())
    }

    @Test
    fun networkCutHalfwayIsCounted() {
        val (missing, kept) = cut { if (it.x >= 10) throw IOException("no network") else byteArrayOf(1) }
        assertEquals(10, missing)
        assertEquals(tiles.take(10), kept)
    }

    @Test
    fun noTileThereIsNotMissing() {
        // The server answers that it has nothing there (the sea, outside its coverage): not a hole.
        val (missing, kept) = cut { if (it.x % 2 == 0) null else byteArrayOf(1) }
        assertEquals(0, missing)
        assertEquals(10, kept.size)
    }
}
