package ostie.app

import android.content.Context
import android.net.Uri
import ostie.core.map.MapFile
import ostie.core.map.MapInfo
import java.io.File
import java.io.IOException

/**
 * Where the maps live on the phone (D-23):
 * - the light world map, shipped in the app and copied once to private storage;
 * - one region map, in the app's own folder `Android/data/ostie.app/files/maps/`
 *   (also reachable with adb for testing).
 */
class MapFiles(
    private val context: Context,
) {
    enum class InstallResult { INSTALLED, NOT_A_MAP, FAILED }

    private val mapsDir: File
        get() = File(context.getExternalFilesDir(null), "maps").apply { mkdirs() }

    private val worldFile: File
        get() = File(context.filesDir, WORLD)

    /** The region map, if any: the first PMTiles file in the maps folder. */
    fun region(): File? = mapsDir.listFiles { f -> f.extension == "pmtiles" }?.firstOrNull()

    /** Area and zooms of a map file, from its header; `null` if unreadable. */
    fun info(file: File): MapInfo? =
        try {
            file.inputStream().use { input ->
                val header = ByteArray(MapFile.FULL_HEADER_BYTES)
                var read = 0
                while (read < header.size) {
                    val n = input.read(header, read, header.size - read)
                    if (n < 0) break
                    read += n
                }
                MapFile.info(header)
            }
        } catch (e: IOException) {
            null
        }

    /**
     * The world map, copied out of the app on first use or after an app update that changed it.
     * `null` for a build made without it (see tools/map). Slow the first time: not on the main thread.
     */
    fun world(): File? {
        val size =
            try {
                context.assets.openFd("map/$WORLD").use { it.length }
            } catch (e: IOException) {
                return null
            }
        if (!worldFile.exists() || worldFile.length() != size) {
            val part = File(worldFile.path + ".part")
            context.assets.open("map/$WORLD").use { input -> part.outputStream().use { input.copyTo(it) } }
            part.renameTo(worldFile)
        }
        return worldFile
    }

    /**
     * Copies a map the user opened with OSTIE into the maps folder, replacing the previous
     * region map (one at a time until sessions choose their own). Slow: not on the main thread.
     */
    fun install(uri: Uri): InstallResult {
        val part = File(mapsDir, "incoming.part")
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return InstallResult.FAILED
            input.use {
                val header = ByteArray(MapFile.HEADER_BYTES)
                var read = 0
                // InputStream.readNBytes only exists from Android 13; the floor device runs 12 (D-18).
                while (read < header.size) {
                    val n = it.read(header, read, header.size - read)
                    if (n < 0) break
                    read += n
                }
                if (read < header.size || !MapFile.isPmtiles(header)) return InstallResult.NOT_A_MAP
                part.outputStream().use { out ->
                    out.write(header)
                    it.copyTo(out)
                }
            }
            mapsDir.listFiles { f -> f.extension == "pmtiles" }?.forEach { it.delete() }
            if (part.renameTo(File(mapsDir, REGION))) InstallResult.INSTALLED else InstallResult.FAILED
        } catch (e: IOException) {
            InstallResult.FAILED
        } finally {
            part.delete()
        }
    }

    private companion object {
        const val WORLD = "world.pmtiles"
        const val REGION = "region.pmtiles"
    }
}
