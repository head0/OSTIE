package ostie.app

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first

/**
 * Whether OSTIE is on screen (between Android's start and stop). Map work waits for it: the
 * Galaxy S7 froze on waking around a download that reloaded the map while OSTIE was stopped
 * (audit, finding 4). The download itself goes on in Android's download manager meanwhile.
 */
class OnScreen(
    private val log: (String) -> Unit,
) {
    private val shown = MutableStateFlow(false)

    fun set(on: Boolean) {
        shown.value = on
    }

    /** Returns at once while OSTIE is on screen; otherwise keeps [what] until it is back. */
    suspend fun await(what: String) {
        if (shown.value) return
        log("$what waits for OSTIE to be back on screen")
        shown.first { it }
        log("$what goes on: OSTIE is back on screen")
    }

    /** Calls [check] every [everyMs] until it returns `true`; never while OSTIE is stopped. */
    suspend fun poll(
        everyMs: Long,
        what: String,
        check: suspend () -> Boolean,
    ) {
        while (true) {
            delay(everyMs)
            await(what)
            if (check()) return
        }
    }
}
