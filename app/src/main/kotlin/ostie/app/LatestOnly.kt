package ostie.app

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.atomic.AtomicInteger

/**
 * Runs one call at a time; a call overtaken by a newer one while it waited is skipped, so the last
 * one asked for always runs, and runs last (audit, finding 8).
 */
class LatestOnly {
    private val lock = Mutex()
    private val asked = AtomicInteger()

    suspend fun run(block: suspend () -> Unit) {
        val mine = asked.incrementAndGet()
        lock.withLock { if (mine == asked.get()) block() }
    }
}

/**
 * Writes `text` to a temporary file, forces it to storage, then swaps it in: a power cut leaves the
 * old file or the new one, never a broken one. Throws [java.io.IOException] if any step fails.
 */
fun writeSafely(
    target: File,
    text: String,
) {
    val part = File(target.parentFile, "${target.name}.part")
    FileOutputStream(part).use { out ->
        out.write(text.toByteArray())
        out.fd.sync()
    }
    Files.move(part.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
}
