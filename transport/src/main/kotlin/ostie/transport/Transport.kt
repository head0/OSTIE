package ostie.transport

/**
 * Un canal radio ou réseau : Wi-Fi local ou mesh OpenMANET, réseau mobile (Nostr),
 * Meshtastic, audio d'un talkie.
 *
 * Le cœur produit des messages ; les canaux ne voient que des octets. Ajouter un canal,
 * c'est implémenter cette interface, sans toucher au reste de l'appli.
 */
interface Transport {
    /** Identifiant stable, ex. « lan », « meshtastic », « nostr ». */
    val id: String

    /** Ordre de préférence : le plus petit est essayé en premier. */
    val priority: Int

    /** Taille maximale d'un message sur ce canal (Meshtastic : quelques centaines d'octets). */
    val maxPayloadBytes: Int

    /** Le canal peut-il émettre maintenant ? */
    fun isAvailable(): Boolean

    /** Émet le message. Renvoie `false` en cas d'échec. */
    fun send(payload: ByteArray): Boolean

    /** Reçoit les messages entrants. */
    fun setReceiver(receiver: (ByteArray) -> Unit)
}

/**
 * Choisit le canal pour chaque message : le premier disponible, par ordre de préférence,
 * qui accepte la taille du message (exigence F-10). Porte aussi l'interrupteur
 * « silence radio » (exigence F-13) : activé, plus rien ne sort.
 */
class TransportRouter(transports: List<Transport>) {
    private val ordered = transports.sortedBy { it.priority }

    @Volatile
    var radioSilence: Boolean = false

    /** Envoie par le premier canal qui convient. Renvoie l'identifiant du canal utilisé, ou `null`. */
    fun send(payload: ByteArray): String? {
        if (radioSilence) return null
        for (t in ordered) {
            if (payload.size > t.maxPayloadBytes) continue
            if (!t.isAvailable()) continue
            if (t.send(payload)) return t.id
        }
        return null
    }

    /** Envoie sur tous les canaux disponibles à la fois (SOS, exigence F-09). */
    fun broadcast(payload: ByteArray): List<String> {
        if (radioSilence) return emptyList()
        return ordered.filter { payload.size <= it.maxPayloadBytes && it.isAvailable() && it.send(payload) }
            .map { it.id }
    }

    fun setReceiver(receiver: (transportId: String, payload: ByteArray) -> Unit) {
        for (t in ordered) t.setReceiver { bytes -> receiver(t.id, bytes) }
    }
}
