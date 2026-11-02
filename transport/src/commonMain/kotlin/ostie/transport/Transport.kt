package ostie.transport

/**
 * A radio or network channel: local Wi-Fi or OpenMANET mesh, mobile network (Nostr),
 * Meshtastic, walkie-talkie audio.
 *
 * The core produces messages; channels only see bytes (D-08). Adding a channel means
 * implementing this interface, without touching the rest of the app.
 */
interface Transport {
    /** Stable identifier, e.g. "lan", "meshtastic", "nostr". */
    val id: String

    /** Order of preference: the lowest is tried first. */
    val priority: Int

    /** Largest message this channel can carry (Meshtastic: a few hundred bytes). */
    val maxPayloadBytes: Int

    /** Can the channel transmit now? */
    fun isAvailable(): Boolean

    /** Transmits the message. Returns `false` on failure. */
    fun send(payload: ByteArray): Boolean

    /** Receives incoming messages. */
    fun setReceiver(receiver: (ByteArray) -> Unit)
}

/**
 * Picks the channel for each message: the first available one, in order of preference,
 * that accepts the message size (F-10). Also holds the radio silence switch (F-13):
 * when on, nothing goes out.
 *
 * Not thread-safe: the app calls it from a single thread (D-21).
 */
class TransportRouter(
    transports: List<Transport>,
) {
    private val ordered = transports.sortedBy { it.priority }

    var radioSilence: Boolean = false

    /** Sends through the first suitable channel. Returns the id of the channel used, or `null`. */
    fun send(payload: ByteArray): String? {
        if (radioSilence) return null
        for (t in ordered) {
            if (payload.size > t.maxPayloadBytes) continue
            if (!t.isAvailable()) continue
            if (t.send(payload)) return t.id
        }
        return null
    }

    /** Sends on every available channel at once (SOS, F-09). */
    fun broadcast(payload: ByteArray): List<String> {
        if (radioSilence) return emptyList()
        return ordered
            .filter { payload.size <= it.maxPayloadBytes && it.isAvailable() && it.send(payload) }
            .map { it.id }
    }

    fun setReceiver(receiver: (transportId: String, payload: ByteArray) -> Unit) {
        for (t in ordered) t.setReceiver { bytes -> receiver(t.id, bytes) }
    }
}
