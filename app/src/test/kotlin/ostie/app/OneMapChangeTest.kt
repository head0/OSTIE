package ostie.app

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** A6 (D-63): one map change at a time, the last request wins (audit, finding 8); the index written safely (finding 19). */
class OneMapChangeTest {
    private val dir: File = Files.createTempDirectory("maps").toFile()

    @AfterTest
    fun clean() {
        dir.deleteRecursively()
    }

    @Test
    fun twentyChangesAtOnceRunOneAtATimeAndTheLastOneRunsLast() =
        runBlocking {
            val changes = LatestOnly()
            val running = AtomicInteger()
            var most = 0
            val ran = mutableListOf<Int>()
            val jobs =
                (1..20).map { n ->
                    launch {
                        changes.run {
                            most = maxOf(most, running.incrementAndGet())
                            delay(5)
                            ran += n
                            running.decrementAndGet()
                        }
                    }
                }
            jobs.forEach { it.join() }
            assertEquals(1, most)
            // The first starts at once; the 18 asked for while it ran are overtaken by the last one.
            assertEquals(listOf(1, 20), ran)
        }

    @Test
    fun aChangeAskedWhileOneRunsStillRunsAfterIt() =
        runBlocking {
            val changes = LatestOnly()
            val ran = mutableListOf<String>()
            val first =
                launch {
                    changes.run {
                        delay(20)
                        ran += "first"
                    }
                }
            delay(5)
            changes.run { ran += "second" }
            first.join()
            assertEquals(listOf("first", "second"), ran)
        }

    @Test
    fun aFileWrittenSafelyLeavesNoPartBehindAndReplacesTheOldOne() {
        val target = File(dir, "index.json")
        writeSafely(target, "old")
        writeSafely(target, "new")
        assertEquals("new", target.readText())
        assertEquals(listOf("index.json"), dir.list()?.toList())
    }
}
