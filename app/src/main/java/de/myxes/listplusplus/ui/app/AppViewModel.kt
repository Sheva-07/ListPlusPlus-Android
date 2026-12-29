package de.myxes.listplusplus.ui.app

import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.data.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Loads the inventory when the app is opened and forgets it when the app is closed. */
class AppViewModel(
    private val inventory: InventoryRepository,
    private val settings: SettingsRepository
) : AppViewModelApi() {
    override val loaded = inventory.state.map { it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, inventory.isLoaded)
    override val unsaved = inventory.unsaved

    private val _loadFailed = MutableStateFlow(false)
    override val loadFailed = _loadFailed.asStateFlow()

    private var loading: Job? = null

    init {
        settings.tagUses.onEach(inventory::updateTagUses).launchIn(viewModelScope)
        // Not only at the start: if the app is closed and reopened at once, the previous view model
        // may forget the inventory when this one is already using it.
        inventory.state.onEach { if (it == null) load() }.launchIn(viewModelScope)
    }

    override fun load() {
        if (loading?.isActive == true || inventory.isLoaded) return
        loading = viewModelScope.launch {
            _loadFailed.value = false
            try {
                // Read first, so that the tag column does not reorder right after it appears.
                inventory.updateTagUses(settings.tagUses.first())
                inventory.load()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _loadFailed.value = true
            }
        }
    }

    override fun retrySave() = inventory.retrySave()

    override fun selectTag(id: String) = inventory.select(id)

    override fun onCleared() = inventory.close()
}
