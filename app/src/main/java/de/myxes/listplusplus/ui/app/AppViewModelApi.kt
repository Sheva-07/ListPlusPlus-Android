package de.myxes.listplusplus.ui.app

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow

/** What [ListPlusPlusApp] uses. The app binds [AppViewModel] to it. */
abstract class AppViewModelApi : ViewModel() {
    /** The screens need a loaded inventory. */
    abstract val loaded: StateFlow<Boolean>
    abstract val loadFailed: StateFlow<Boolean>

    /** True while the newest change could not be written. */
    abstract val unsaved: StateFlow<Boolean>

    abstract fun load()

    abstract fun retrySave()

    /** Shows only the entries of this tag on the home screen. */
    abstract fun selectTag(id: String)
}
