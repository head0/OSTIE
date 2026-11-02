package ostie.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Timestamp of an event: hybrid logical clock (HLC).
 *
 * Total order: milliseconds, then counter, then author. Two devices whose clocks drift
 * stay consistent: a received event moves the local clock forward, so anything written
 * afterwards sorts after it.
 */
@Serializable(with = StampSerializer::class)
data class Stamp(
    val millis: Long,
    val counter: Int,
    val author: AuthorId,
) : Comparable<Stamp> {
    override fun compareTo(other: Stamp): Int =
        compareValuesBy(this, other, { it.millis }, { it.counter }, { it.author.value })

    fun encode(): String = "$millis.$counter.${author.value}"

    companion object {
        fun decode(text: String): Stamp {
            val parts = text.split('.', limit = 3)
            require(parts.size == 3) { "Invalid stamp: '$text'" }
            return Stamp(parts[0].toLong(), parts[1].toInt(), AuthorId(parts[2]))
        }
    }
}

/** A stamp is written as one short string, "millis.counter.author", to keep files and messages small. */
internal object StampSerializer : KSerializer<Stamp> {
    override val descriptor = PrimitiveSerialDescriptor("ostie.core.Stamp", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: Stamp,
    ) = encoder.encodeString(value.encode())

    override fun deserialize(decoder: Decoder): Stamp = Stamp.decode(decoder.decodeString())
}

/**
 * Clock of one device.
 *
 * `wallClock` gives the time in milliseconds since 1970. It comes from the platform
 * (D-17), which also lets tests drive time by hand.
 *
 * Not thread-safe: a session and its clock are used from a single thread (D-21).
 */
class HybridClock(
    private val author: AuthorId,
    private val wallClock: () -> Long,
) {
    private var last: Stamp? = null

    /** Stamp for a new local event, always strictly increasing. */
    fun now(): Stamp {
        val wall = wallClock()
        val previous = last
        val next =
            if (previous == null || wall > previous.millis) {
                Stamp(wall, 0, author)
            } else {
                Stamp(previous.millis, previous.counter + 1, author)
            }
        last = next
        return next
    }

    /** Call for every received event: the local clock never stays behind. */
    fun observe(remote: Stamp) {
        val previous = last
        val wall = wallClock()
        val localMillis = previous?.millis ?: Long.MIN_VALUE
        val millis = maxOf(wall, localMillis, remote.millis)
        val counter =
            when {
                millis == localMillis && millis == remote.millis -> maxOf(previous!!.counter, remote.counter) + 1
                millis == localMillis -> previous!!.counter + 1
                millis == remote.millis -> remote.counter + 1
                else -> 0
            }
        last = Stamp(millis, counter, author)
    }
}
