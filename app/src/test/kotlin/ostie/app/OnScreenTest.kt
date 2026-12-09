package ostie.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class OnScreenTest {
    private val logs = mutableListOf<String>()
    private val screen = OnScreen { logs += it }

    @Test
    fun A4_downloadEndedWhileStoppedWaitsForTheReturnAndIsAppliedOnce() =
        runBlocking {
            screen.set(true)
            screen.set(false)
            var applied = 0
            val job =
                launch(Dispatchers.Unconfined) {
                    screen.await("Map Luxembourg")
                    applied++
                }
            delay(50)
            assertEquals(0, applied)

            screen.set(true)
            job.join()
            screen.set(false)
            screen.set(true)

            assertEquals(1, applied)
            assertEquals(
                listOf(
                    "Map Luxembourg waits for OSTIE to be back on screen",
                    "Map Luxembourg goes on: OSTIE is back on screen",
                ),
                logs,
            )
        }

    @Test
    fun A4_downloadEndedOnScreenIsAppliedAtOnce() =
        runBlocking {
            screen.set(true)
            var applied = 0

            launch(Dispatchers.Unconfined) {
                screen.await("Map Luxembourg")
                applied++
            }

            assertEquals(1, applied)
            assertEquals(emptyList(), logs)
        }

    @Test
    fun A4_nothingIsPolledWhileStopped() =
        runBlocking {
            var polls = 0
            val job =
                launch(Dispatchers.Default) {
                    screen.poll(everyMs = 1, "Download of Luxembourg") { ++polls >= 5 }
                }
            delay(100)
            assertEquals(0, polls)

            screen.set(true)
            job.join()

            assertEquals(5, polls)
        }
}
