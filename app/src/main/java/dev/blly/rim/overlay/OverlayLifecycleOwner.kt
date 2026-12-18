package dev.blly.rim.overlay

import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Minimal lifecycle, ViewModel and SavedState host for a `ComposeView` mounted
 * directly in a [android.app.Service].
 *
 * A Service is none of the owners Compose expects from an Activity, so a
 * ComposeView attached to one would fail with "ViewTreeLifecycleOwner not
 * found". An instance is created with the on-demand panel and destroyed with
 * it, keeping the 24/7 overlay free of Compose lifecycle overhead.
 */
class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val _lifecycleRegistry = LifecycleRegistry(this)
    private val _savedStateRegistryController = SavedStateRegistryController.create(this)
    private val _viewModelStore = ViewModelStore()

    override val lifecycle: Lifecycle get() = _lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = _savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = _viewModelStore

    /** Restores an empty state and marks the owner ready for composition. */
    fun onCreate() {
        _savedStateRegistryController.performRestore(null)
        _lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    /** Ends the composition and releases retained ViewModels. */
    fun onDestroy() {
        _lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        _viewModelStore.clear()
    }

    /** Publishes this owner through the view tree so Compose can find it. */
    fun attachToView(view: View) {
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeViewModelStoreOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
    }
}
