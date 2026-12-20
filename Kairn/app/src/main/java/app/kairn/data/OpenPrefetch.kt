package app.kairn.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.readium.r2.shared.publication.Publication
import java.util.concurrent.ConcurrentHashMap

/** See `docs/adr/0006-open-prefetch.md`. */
object OpenPrefetch {
    private val warmed = ConcurrentHashMap<String, Deferred<Publication?>>()

    /** Start opening [uri] off the main thread. Any earlier warm that was never taken is closed first. */
    fun warm(scope: CoroutineScope, uri: String, open: suspend () -> Publication?) {
        if (warmed.containsKey(uri)) return
        for (k in warmed.keys.toList()) {
            val d = warmed.remove(k) ?: continue
            // Not cancelled: the open is already in flight, and cancelling it mid-parse is how a partially built
            // publication would be left holding the zip. Waiting for it and closing is one wasted open, once.
            scope.launch(Dispatchers.IO) { runCatching { d.await()?.close() } }
        }
        warmed[uri] = scope.async(Dispatchers.IO) { runCatching { open() }.getOrNull() }
    }

    /** The warmed publication for [uri], or null when there is none. Consumed - a second call returns null. */
    suspend fun take(uri: String): Publication? {
        val d = warmed.remove(uri) ?: return null
        return runCatching { d.await() }.getOrNull()
    }
}
