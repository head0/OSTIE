package ostie.app

import ostie.core.AuthorId
import ostie.core.HybridClock
import ostie.core.Session
import ostie.core.io.SessionFile
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The sessions saved on the phone (F-16): one `.ostie` file per session, full backup.
 *
 * A save never damages the previous one, even if the phone dies in the middle of it,
 * and an unreadable file is never deleted or silently replaced.
 */
class SessionStore(
    private val dir: File,
    private val me: AuthorId,
    private val clock: HybridClock,
) {
    /** The newest session that can be read (`null` if none), and how many newer files could not be read. */
    class Loaded(
        val session: Session?,
        val unreadable: Int,
    )

    fun loadLatest(): Loaded {
        val files = dir.listFiles { f -> f.extension == EXTENSION }.orEmpty().sortedByDescending { it.lastModified() }
        for ((index, file) in files.withIndex()) {
            val session = runCatching { SessionFile.read(file.readText(), me, clock) }.getOrNull() ?: continue
            return Loaded(session, unreadable = index)
        }
        return Loaded(null, unreadable = files.size)
    }

    /**
     * Writes a temporary file, then swaps it in: if the save is cut short, the previous file stays intact.
     * Throws [java.io.IOException] if the file cannot be written, e.g. storage full.
     */
    fun save(session: Session) {
        val target = File(dir, "${session.id}.$EXTENSION")
        val part = File(dir, "${target.name}.part")
        FileOutputStream(part).use { out ->
            out.write(SessionFile.backup(session).toByteArray())
            // On disk before the swap, so a power cut cannot leave an empty file in its place.
            out.fd.sync()
        }
        Files.move(part.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private companion object {
        const val EXTENSION = "ostie"
    }
}
