package ostie.app

import android.content.Context
import android.net.Uri
import ostie.core.map.MapFile
import ostie.core.map.MapInfo
import java.io.File
import java.io.IOException
import java.io.InputStream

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

    /** The names file of the region map (F-21), if it came with it. */
    fun names(): File? = File(mapsDir, NAMES).takeIf { it.exists() }

    /** Puts a downloaded names file next to the region map. */
    fun installNames(file: File) = move(file, File(mapsDir, NAMES))

    /** The relief file of the region map (D-19), if it came with it. */
    fun relief(): File? = File(mapsDir, RELIEF).takeIf { it.exists() }

    /** Puts a downloaded relief file next to the region map. */
    fun installRelief(file: File) = move(file, File(mapsDir, RELIEF))

    /** Area and zooms of a map file, from its header; `null` if unreadable. */
    fun info(file: File): MapInfo? =
        try {
            file.inputStream().use { MapFile.info(readHeader(it, MapFile.FULL_HEADER_BYTES)) }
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
                val header = readHeader(it, MapFile.HEADER_BYTES)
                if (!MapFile.isPmtiles(header)) return InstallResult.NOT_A_MAP
                part.outputStream().use { out ->
                    out.write(header)
                    it.copyTo(out)
                }
            }
            replaceRegion(part)
        } catch (e: IOException) {
            InstallResult.FAILED
        } finally {
            part.delete()
        }
    }

    /** Installs a map downloaded into the app's own storage, replacing the previous region map. */
    fun install(file: File): InstallResult =
        try {
            val header = file.inputStream().use { readHeader(it, MapFile.HEADER_BYTES) }
            if (MapFile.isPmtiles(header)) replaceRegion(file) else InstallResult.NOT_A_MAP
        } catch (e: IOException) {
            InstallResult.FAILED
        }

    private fun replaceRegion(newMap: File): InstallResult {
        mapsDir.listFiles { f -> f.extension == "pmtiles" }?.forEach { it.delete() }
        // The names and the relief belonged to the previous map.
        File(mapsDir, NAMES).delete()
        File(mapsDir, RELIEF).delete()
        move(newMap, File(mapsDir, REGION))
        return InstallResult.INSTALLED
    }

    private fun move(
        from: File,
        to: File,
    ) {
        if (from.renameTo(to)) return
        // Not on the same storage: copy instead.
        from.copyTo(to, overwrite = true)
        from.delete()
    }

    /** Reads up to `size` bytes. InputStream.readNBytes only exists from Android 13; the floor device runs 12 (D-18). */
    private fun readHeader(
        input: InputStream,
        size: Int,
    ): ByteArray {
        val header = ByteArray(size)
        var read = 0
        while (read < size) {
            val n = input.read(header, read, size - read)
            if (n < 0) break
            read += n
        }
        return if (read == size) header else header.copyOf(read)
    }

    private companion object {
        const val WORLD = "world.pmtiles"
        const val REGION = "region.pmtiles"
        const val NAMES = "region.names"

        // Not ".pmtiles", although it is one: the region map is "the PMTiles file of the folder".
        const val RELIEF = "region.relief"
    }
}
