package ostie.app

import ostie.core.AuthorId
import ostie.core.HybridClock
import ostie.core.Session
import ostie.core.io.SessionFile
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * The sessions saved on the phone (F-16): one `.ostie` file per session, full backup.
 *
 * A save never damages the previous one, even if the phone dies in the middle of it,
 * and an unreadable file is never deleted or silently replaced. Files are read and written one
 * after the other, off the caller's thread, in the order asked: the last save asked for is the
 * one on disk, and a read waits for the saves before it.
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

    fun loadLatest(): Loaded = queue.submit(Callable { readLatest() }).get()

    private fun readLatest(): Loaded {
        // What a save cut short by a crash leaves; the session it was replacing is still whole.
        dir.listFiles { f -> f.name.endsWith(".$EXTENSION.part") }.orEmpty().forEach { it.delete() }
        val files = dir.listFiles { f -> f.extension == EXTENSION }.orEmpty().sortedByDescending { it.lastModified() }
        for ((index, file) in files.withIndex()) {
            val session = runCatching { SessionFile.read(file.readText(), me, clock) }.getOrNull() ?: continue
            return Loaded(session, unreadable = index)
        }
        return Loaded(null, unreadable = files.size)
    }

    /**
     * Saves the session as it is now. The text is made on the caller's thread (the session is not
     * thread-safe, D-21), then written to a temporary file which is swapped in: if the save is cut
     * short, the previous file stays intact. [onFailed] runs on the writing thread when the file
     * cannot be written, e.g. storage full.
     */
    fun save(
        session: Session,
        onFailed: (IOException) -> Unit = {},
    ): Future<*> {
        val text = SessionFile.backup(session)
        val target = File(dir, "${session.id}.$EXTENSION")
        return queue.submit(
            Runnable {
                try {
                    write(target, text)
                } catch (e: IOException) {
                    onFailed(e)
                }
            },
        )
    }

    private fun write(
        target: File,
        text: String,
    ) {
        val part = File(dir, "${target.name}.part")
        FileOutputStream(part).use { out ->
            out.write(text.toByteArray())
            // On disk before the swap, so a power cut cannot leave an empty file in its place.
            out.fd.sync()
        }
        Files.move(part.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private companion object {
        const val EXTENSION = "ostie"

        // One for the whole app: a screen rebuilt by Android reads after the old one's last save.
        val queue = Executors.newSingleThreadExecutor { Thread(it, "sessions").apply { isDaemon = true } }
    }
}
