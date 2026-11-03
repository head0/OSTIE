package ostie.core.map

/** OSTIE reads maps in one format only: PMTiles version 3 (D-09). */
object MapFile {
    /** Number of bytes [isPmtiles] needs from the start of a file. */
    const val HEADER_BYTES = 8

    private val MAGIC = "PMTiles".encodeToByteArray()
    private const val VERSION: Byte = 3

    /**
     * True if `header` starts like a PMTiles version 3 file. Checked before copying a file the
     * user opened: Android offers OSTIE for any file of unknown type, so most will not be maps.
     */
    fun isPmtiles(header: ByteArray): Boolean =
        header.size >= HEADER_BYTES &&
            MAGIC.indices.all { header[it] == MAGIC[it] } &&
            header[MAGIC.size] == VERSION
}
