package ostie.core

/**
 * Un événement du journal d'une session. Immuable.
 *
 * Tout ce que fait l'utilisateur devient un événement : créer un point, modifier une note,
 * supprimer une trace. L'état affiché se recalcule à partir du journal ([SessionState]).
 * Partager une session revient à envoyer les événements que l'autre n'a pas.
 *
 * `fields` est volontairement une simple table texte → texte : un module peut ajouter ses
 * propres champs sans changer le format, et un champ inconnu est conservé tel quel.
 */
data class Event(
    val id: EventId,
    val session: SessionId,
    val stamp: Stamp,
    val type: String,
    val objectId: ObjectId? = null,
    val fields: Map<String, String> = emptyMap(),
) {
    val author: AuthorId get() = stamp.author
}

/** Types d'événements génériques compris par le cœur. Les modules peuvent en ajouter d'autres. */
object EventTypes {
    /** Création d'un objet ; `fields` contient au moins [Fields.KIND]. */
    const val CREATE = "object.create"

    /** Modification de champs d'un objet ; une valeur vide efface le champ. */
    const val UPDATE = "object.update"

    /** Suppression définitive d'un objet. */
    const val DELETE = "object.delete"

    /** Métadonnées de la session (nom, zone…). */
    const val SESSION_META = "session.meta"

    val generic = setOf(CREATE, UPDATE, DELETE, SESSION_META)
}

/** Noms de champs communs. */
object Fields {
    const val KIND = "kind"
    const val VISIBILITY = "visibility"
    const val NAME = "name"
    const val NOTE = "note"
    const val LAT = "lat"
    const val LON = "lon"
}

/** Types d'objets de base. */
object Kinds {
    const val POI = "poi"
    const val NOTE = "note"
    const val TRACE = "trace"
    const val MEASURE = "measure"
}

/** Un objet est perso (jamais envoyé) ou partageable. Perso par défaut. */
enum class Visibility(val code: String) {
    PERSO("perso"),
    PARTAGE("partage");

    companion object {
        fun from(code: String?): Visibility = entries.firstOrNull { it.code == code } ?: PERSO
    }
}
