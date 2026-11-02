package ostie.core

import java.util.UUID

/** Identifiant d'une session (une zone explorée, ses objets, son journal). */
@JvmInline
value class SessionId(val value: String) {
    override fun toString() = value

    companion object {
        fun new() = SessionId(UUID.randomUUID().toString())
    }
}

/** Identifiant d'un objet de la carte : point, note, trace, mesure. */
@JvmInline
value class ObjectId(val value: String) {
    override fun toString() = value

    companion object {
        fun new() = ObjectId(UUID.randomUUID().toString())
    }
}

/** Identifiant d'un événement du journal. Sert à dédoublonner à la réception. */
@JvmInline
value class EventId(val value: String) {
    override fun toString() = value

    companion object {
        fun new() = EventId(UUID.randomUUID().toString())
    }
}

/**
 * Identité d'un appareil. Pas de compte : à terme, c'est l'empreinte de la clé publique
 * générée sur le téléphone. Ne doit contenir ni point ni tabulation (voir [Stamp.encode]).
 */
@JvmInline
value class AuthorId(val value: String) {
    init {
        require(value.isNotBlank() && '.' !in value) { "AuthorId invalide : '$value'" }
    }

    override fun toString() = value

    companion object {
        fun new() = AuthorId(UUID.randomUUID().toString())
    }
}
