package ostie.core.module

import ostie.core.EventTypes

/** Boutons physiques que l'appli sait lire : volume, touches dédiées, manette. */
enum class Button { VOLUME_UP, VOLUME_DOWN, PTT, SOS, A, B, X, Y, BACK, HOME, FN }

/** Une action déclenchable au bouton, sans toucher l'écran (exigence F-05). */
data class Action(
    val id: String,
    val label: String,
    val defaultButton: Button? = null,
)

/**
 * Une fonction d'OSTIE (points, navigation, groupe, chat, PTT…).
 *
 * Toutes s'enregistrent de la même façon dans le [ModuleRegistry]. C'est la forme d'une API
 * de plugins, mais interne : on peut la faire évoluer librement. Pas d'API publique avant la V1.
 */
interface OstieModule {
    val id: String

    /** Types d'objets dont le module est responsable (ex. « poi »). */
    val objectKinds: Set<String> get() = emptySet()

    /** Types d'événements propres au module, en plus des événements d'objet génériques. */
    val eventTypes: Set<String> get() = emptySet()

    /** Actions proposées aux boutons. */
    val actions: List<Action> get() = emptyList()

    /** Vrai si le module ne s'active que dans une session de groupe (positions, chat, PTT…). */
    val groupOnly: Boolean get() = false
}

class ModuleRegistry {
    private val modules = LinkedHashMap<String, OstieModule>()

    val all: List<OstieModule> get() = modules.values.toList()

    /** Enregistre un module. Refuse les doublons d'identifiant, de type d'objet, d'événement ou d'action. */
    fun register(module: OstieModule) {
        require(module.id !in modules) { "Module déjà enregistré : ${module.id}" }
        for (other in modules.values) {
            val kinds = other.objectKinds intersect module.objectKinds
            require(kinds.isEmpty()) { "Types d'objets déjà pris par ${other.id} : $kinds" }
            val events = other.eventTypes intersect module.eventTypes
            require(events.isEmpty()) { "Types d'événements déjà pris par ${other.id} : $events" }
            val actions = other.actions.map { it.id } intersect module.actions.map { it.id }.toSet()
            require(actions.isEmpty()) { "Actions déjà prises par ${other.id} : $actions" }
        }
        val generic = module.eventTypes intersect EventTypes.generic
        require(generic.isEmpty()) { "Types réservés au cœur : $generic" }
        modules[module.id] = module
    }

    /** Modules actifs : tous en groupe, seulement les modules solo sinon. */
    fun active(isGroup: Boolean): List<OstieModule> = modules.values.filter { isGroup || !it.groupOnly }

    fun ownerOfKind(kind: String): OstieModule? = modules.values.firstOrNull { kind in it.objectKinds }

    fun ownerOfEvent(type: String): OstieModule? = modules.values.firstOrNull { type in it.eventTypes }

    /** Un événement inconnu de tous est conservé et relayé, jamais rejeté. */
    fun isKnownEvent(type: String): Boolean = type in EventTypes.generic || ownerOfEvent(type) != null

    /**
     * Affectation des boutons pour la session courante. `overrides` = les choix de
     * l'utilisateur dans les réglages, qui priment sur les affectations par défaut.
     */
    fun bindings(isGroup: Boolean, overrides: Map<Button, String> = emptyMap()): Map<Button, Action> {
        val available = active(isGroup).flatMap { it.actions }
        val byId = available.associateBy { it.id }
        val result = LinkedHashMap<Button, Action>()
        for (action in available) {
            val button = action.defaultButton ?: continue
            result.putIfAbsent(button, action)
        }
        for ((button, actionId) in overrides) {
            byId[actionId]?.let { result[button] = it }
        }
        return result
    }
}
