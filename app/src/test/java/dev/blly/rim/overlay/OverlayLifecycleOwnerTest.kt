package dev.blly.rim.overlay

import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Top-level so the default ViewModel factory can instantiate it reflectively. */
class RecordingViewModel : ViewModel() {
    var cleared = false
    override fun onCleared() {
        cleared = true
    }
}

@RunWith(RobolectricTestRunner::class)
class OverlayLifecycleOwnerTest {

    @Test
    fun onCreate_resumesAndRestoresSavedState() {
        val owner = OverlayLifecycleOwner()
        owner.onCreate()

        assertEquals(Lifecycle.State.RESUMED, owner.lifecycle.currentState)
        assertTrue(owner.savedStateRegistry.isRestored)
    }

    @Test
    fun onDestroy_destroysLifecycleAndClearsViewModels() {
        val owner = OverlayLifecycleOwner()
        owner.onCreate()
        val provider = ViewModelProvider(owner)
        val first = provider[RecordingViewModel::class.java]
        assertSame(first, provider[RecordingViewModel::class.java])

        owner.onDestroy()

        assertEquals(Lifecycle.State.DESTROYED, owner.lifecycle.currentState)
        assertTrue(first.cleared)
        assertNotSame(first, provider[RecordingViewModel::class.java])
    }

    @Test
    fun attachToView_publishesOwnersInViewTree() {
        val owner = OverlayLifecycleOwner()
        val view = View(RuntimeEnvironment.getApplication())

        owner.attachToView(view)

        assertSame(owner, view.findViewTreeLifecycleOwner())
        assertSame(owner, view.findViewTreeViewModelStoreOwner())
        assertSame(owner, view.findViewTreeSavedStateRegistryOwner())
    }
}
