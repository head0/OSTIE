package ostie.core

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Identifier of a session (an explored area, its objects, its journal). */
@Serializable
@JvmInline
value class SessionId(
    val value: String,
) {
    override fun toString() = value

    companion object {
        fun new() = SessionId(randomId())
    }
}

/** Identifier of a map object: point, note, track, measure. */
@Serializable
@JvmInline
value class ObjectId(
    val value: String,
) {
    override fun toString() = value

    companion object {
        fun new() = ObjectId(randomId())
    }
}

/** Identifier of a journal event. Used to drop duplicates on reception. */
@Serializable
@JvmInline
value class EventId(
    val value: String,
) {
    override fun toString() = value

    companion object {
        fun new() = EventId(randomId())
    }
}

/**
 * Identity of a device. No account: eventually the fingerprint of the public key
 * generated on the phone (D-04). Must not contain a dot, the separator of [Stamp.encode].
 */
@Serializable
@JvmInline
value class AuthorId(
    val value: String,
) {
    init {
        require(value.isNotBlank() && '.' !in value) { "Invalid AuthorId: '$value'" }
    }

    override fun toString() = value

    companion object {
        fun new() = AuthorId(randomId())
    }
}

// The standard library's UUID is still marked experimental; the opt-in is kept in this one place.
@OptIn(ExperimentalUuidApi::class)
private fun randomId(): String = Uuid.random().toString()
