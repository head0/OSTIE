package ostie.transport

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransportRouterTest {
    private class FakeTransport(
        override val id: String,
        override val priority: Int,
        override val maxPayloadBytes: Int,
        var available: Boolean = true,
    ) : Transport {
        val sent = mutableListOf<ByteArray>()

        override fun isAvailable() = available

        override fun send(payload: ByteArray): Boolean {
            sent += payload
            return true
        }

        override fun setReceiver(receiver: (ByteArray) -> Unit) = Unit
    }

    @Test
    fun F10_takesFirstAvailableChannel() {
        val lan = FakeTransport("lan", 0, 65_000, available = false)
        val mesh = FakeTransport("meshtastic", 2, 200)
        val router = TransportRouter(listOf(mesh, lan))
        assertEquals("meshtastic", router.send(ByteArray(50)))
        lan.available = true
        assertEquals("lan", router.send(ByteArray(50)))
    }

    @Test
    fun F10_skipsChannelsTooSmall() {
        val mesh = FakeTransport("meshtastic", 0, 200)
        val internet = FakeTransport("nostr", 1, 60_000)
        val router = TransportRouter(listOf(mesh, internet))
        assertEquals("nostr", router.send(ByteArray(1_000)))
        assertTrue(mesh.sent.isEmpty())
    }

    @Test
    fun F13_radioSilenceLetsNothingOut() {
        val lan = FakeTransport("lan", 0, 65_000)
        val router = TransportRouter(listOf(lan))
        router.radioSilence = true
        assertNull(router.send(ByteArray(10)))
        assertTrue(router.broadcast(ByteArray(10)).isEmpty())
        assertTrue(lan.sent.isEmpty())
    }

    @Test
    fun F09_sosGoesOutOnEveryChannel() {
        val lan = FakeTransport("lan", 0, 65_000)
        val mesh = FakeTransport("meshtastic", 2, 200)
        val off = FakeTransport("nostr", 1, 60_000, available = false)
        val router = TransportRouter(listOf(lan, mesh, off))
        assertEquals(listOf("lan", "meshtastic"), router.broadcast(ByteArray(40)))
    }
}
