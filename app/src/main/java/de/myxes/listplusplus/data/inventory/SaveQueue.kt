package de.myxes.listplusplus.data.inventory

import de.myxes.listplusplus.domain.model.Inventory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.completeWith
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray

/**
 * All reads and writes run one after another in a single coroutine, in the order they were requested.
 * That coroutine lives in the application scope, so closing a screen never cancels a queued save.
 */
class SaveQueue(
    private val storage: InventoryStorage,
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val commands = Channel<() -> Unit>(Channel.UNLIMITED)

    /** The newest change, as long as it could not be written. Only the coroutine below uses it. */
    private var pending: String? = null

    private val _unsaved = MutableStateFlow(false)
    /** True while the newest change could not be written. */
    val unsaved = _unsaved.asStateFlow()

    init {
        scope.launch(dispatcher) {
            for (command in commands) command()
        }
    }

    suspend fun load(): Inventory = enqueue {
        pending?.let { InventoryJson.read(JSONArray(it)) } ?: storage.load()
    }

    /** A restore succeeds only on its own write. Never retry a rejected backup as a normal edit. */
    suspend fun restore(snapshot: String): Inventory = enqueue {
        val inventory = InventoryJson.read(JSONArray(snapshot))
        storage.save(InventoryJson.write(inventory))
        setPending(null)
        inventory
    }

    fun save(snapshot: String) {
        commands.trySend { write(snapshot) }
    }

    fun retry() {
        commands.trySend { pending?.let(::write) }
    }

    private suspend fun <T> enqueue(action: () -> T): T {
        val result = CompletableDeferred<T>()
        commands.trySend { result.completeWith(runCatching(action)) }
        return result.await()
    }

    private fun write(snapshot: String) {
        val written = runCatching { storage.save(snapshot) }.isSuccess
        setPending(if (written) null else snapshot)
    }

    private fun setPending(snapshot: String?) {
        pending = snapshot
        _unsaved.value = snapshot != null
    }
}
