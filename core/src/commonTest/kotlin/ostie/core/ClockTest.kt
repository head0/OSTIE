package ostie.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClockTest {
    private val me = AuthorId("me")

    @Test
    fun strictlyIncreasingWhenWallClockStalls() {
        val clock = HybridClock(me) { 1_000L }
        val a = clock.now()
        val b = clock.now()
        assertTrue(b > a)
    }

    @Test
    fun strictlyIncreasingWhenWallClockGoesBack() {
        var t = 5_000L
        val clock = HybridClock(me) { t }
        val a = clock.now()
        t = 1_000L
        assertTrue(clock.now() > a)
    }

    @Test
    fun receivedEventMovesClockForward() {
        val clock = HybridClock(me) { 1_000L }
        val remote = Stamp(9_000L, 3, AuthorId("other"))
        clock.observe(remote)
        assertTrue(clock.now() > remote)
    }

    @Test
    fun stampRoundTrip() {
        val s = Stamp(1_730_000_000_000L, 7, AuthorId("ab12-cd34"))
        assertEquals(s, Stamp.decode(s.encode()))
    }
}
