package ostie.core

/**
 * Horodatage d'un événement : horloge logique hybride (HLC).
 *
 * Ordre total : millisecondes, puis compteur, puis auteur. Deux appareils dont les horloges
 * divergent restent cohérents : un événement reçu fait avancer l'horloge locale, donc tout
 * ce qui est écrit ensuite passe après lui.
 */
data class Stamp(val millis: Long, val counter: Int, val author: AuthorId) : Comparable<Stamp> {

    override fun compareTo(other: Stamp): Int =
        compareValuesBy(this, other, { it.millis }, { it.counter }, { it.author.value })

    fun encode(): String = "$millis.$counter.${author.value}"

    companion object {
        fun decode(text: String): Stamp {
            val parts = text.split('.', limit = 3)
            require(parts.size == 3) { "Horodatage invalide : '$text'" }
            return Stamp(parts[0].toLong(), parts[1].toInt(), AuthorId(parts[2]))
        }
    }
}

/** Horloge d'un appareil. `wallClock` est injectable pour les tests. */
class HybridClock(
    private val author: AuthorId,
    private val wallClock: () -> Long = System::currentTimeMillis,
) {
    private var last: Stamp? = null

    /** Horodatage pour un nouvel événement local, toujours strictement croissant. */
    @Synchronized
    fun now(): Stamp {
        val wall = wallClock()
        val previous = last
        val next = if (previous == null || wall > previous.millis) {
            Stamp(wall, 0, author)
        } else {
            Stamp(previous.millis, previous.counter + 1, author)
        }
        last = next
        return next
    }

    /** À appeler pour chaque événement reçu : l'horloge locale ne reste jamais derrière. */
    @Synchronized
    fun observe(remote: Stamp) {
        val previous = last
        val wall = wallClock()
        val localMillis = previous?.millis ?: Long.MIN_VALUE
        val millis = maxOf(wall, localMillis, remote.millis)
        val counter = when {
            millis == localMillis && millis == remote.millis -> maxOf(previous!!.counter, remote.counter) + 1
            millis == localMillis -> previous!!.counter + 1
            millis == remote.millis -> remote.counter + 1
            else -> 0
        }
        last = Stamp(millis, counter, author)
    }
}
