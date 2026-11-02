package ostie.core.module

import ostie.core.EventTypes

/** Physical buttons the app can read: volume keys, dedicated keys, gamepad. */
enum class Button { VOLUME_UP, VOLUME_DOWN, PTT, SOS, A, B, X, Y, BACK, HOME, FN }

/** An action triggered by a button, without touching the screen (F-05). */
data class Action(
    val id: String,
    val label: String,
    val defaultButton: Button? = null,
)

/**
 * One OSTIE function (markers, navigation, group, chat, PTT…).
 *
 * They all register the same way in the [ModuleRegistry]. It has the shape of a plugin API,
 * but internal, so it can change freely. No public API before V1 (D-07).
 */
interface OstieModule {
    val id: String

    /** Object kinds the module is responsible for (e.g. "poi"). */
    val objectKinds: Set<String> get() = emptySet()

    /** Event types owned by the module, on top of the generic object events. */
    val eventTypes: Set<String> get() = emptySet()

    /** Actions offered on buttons. */
    val actions: List<Action> get() = emptyList()

    /** True if the module is only active in a group session (positions, chat, PTT…). */
    val groupOnly: Boolean get() = false
}

class ModuleRegistry {
    private val modules = LinkedHashMap<String, OstieModule>()

    val all: List<OstieModule> get() = modules.values.toList()

    /** Registers a module. Rejects duplicate ids, object kinds, event types or actions. */
    fun register(module: OstieModule) {
        require(module.id !in modules) { "Module already registered: ${module.id}" }
        for (other in modules.values) {
            val kinds = other.objectKinds intersect module.objectKinds
            require(kinds.isEmpty()) { "Object kinds already owned by ${other.id}: $kinds" }
            val events = other.eventTypes intersect module.eventTypes
            require(events.isEmpty()) { "Event types already owned by ${other.id}: $events" }
            val actions = other.actions.map { it.id } intersect module.actions.map { it.id }.toSet()
            require(actions.isEmpty()) { "Actions already owned by ${other.id}: $actions" }
        }
        val generic = module.eventTypes intersect EventTypes.generic
        require(generic.isEmpty()) { "Types reserved for the core: $generic" }
        modules[module.id] = module
    }

    /** Active modules: all of them in a group, only the solo ones otherwise. */
    fun active(isGroup: Boolean): List<OstieModule> = modules.values.filter { isGroup || !it.groupOnly }

    fun ownerOfKind(kind: String): OstieModule? = modules.values.firstOrNull { kind in it.objectKinds }

    fun ownerOfEvent(type: String): OstieModule? = modules.values.firstOrNull { type in it.eventTypes }

    /** An event nobody knows is kept and relayed, never rejected. */
    fun isKnownEvent(type: String): Boolean = type in EventTypes.generic || ownerOfEvent(type) != null

    /**
     * Button bindings for the current session. `overrides` = the user's choices in the
     * settings, which win over the default bindings.
     */
    fun bindings(
        isGroup: Boolean,
        overrides: Map<Button, String> = emptyMap(),
    ): Map<Button, Action> {
        val available = active(isGroup).flatMap { it.actions }
        val byId = available.associateBy { it.id }
        val result = LinkedHashMap<Button, Action>()
        for (action in available) {
            val button = action.defaultButton ?: continue
            // The first module registered keeps the button.
            if (button !in result) result[button] = action
        }
        for ((button, actionId) in overrides) {
            byId[actionId]?.let { result[button] = it }
        }
        return result
    }
}
