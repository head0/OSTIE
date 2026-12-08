package ostie.core.log

import ostie.core.AuthorId

enum class PacketDirection { SENT, RECEIVED }

/**
 * One packet as the session log records it (F-22). The transports fill it; the log only writes it down.
 *
 * `author` is who wrote the content, not the device the packet came through: a relayed packet keeps its
 * author. `null` when the transport cannot tell (a packet it could not read, for instance).
 */
data class PacketEntry(
    val direction: PacketDirection,
    /** Identifier of the channel the packet went through, as the transport names it. */
    val channel: String,
    /** Message type, as the protocol names it. */
    val type: String,
    /** Size on the channel, in bytes. */
    val sizeBytes: Int,
    val author: AuthorId?,
)
