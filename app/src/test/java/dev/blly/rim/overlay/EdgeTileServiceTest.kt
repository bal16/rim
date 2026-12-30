package dev.blly.rim.overlay

import android.app.Application
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dev.blly.rim.data.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSettings
import org.robolectric.util.ReflectionHelpers

/** Exposes hooks that TileService normally delegates to SystemUI / Activity APIs. */
internal open class TestTileService : EdgeTileService() {
    var permissionSettingsOpened = false
    var committedTile: Tile? = null

    override fun openPermissionSettings() {
        permissionSettingsOpened = true
    }

    override fun commitTile(tile: Tile) {
        committedTile = tile
    }
}

@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.PAUSED)
class EdgeTileServiceTest {

    private val application: Application
        get() = RuntimeEnvironment.getApplication()

    private val repository by lazy { SettingsRepository.create(application) }

    private fun awaitCondition(timeoutMs: Long = 10_000, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            if (condition()) return true
            Thread.sleep(50)
        }
        return condition()
    }

    private fun nextStartedServiceComponent(): String? =
        shadowOf(application).nextStartedService?.component?.className

    private fun nextStoppedServiceComponent(): String? =
        shadowOf(application).nextStoppedService?.component?.className

    /**
     * Robolectric may not bind a real SystemUI tile; inject one so applyTileState()
     * exercises the same code path it takes on device.
     */
    private fun ensureQsTile(service: TileService): Tile {
        service.qsTile?.let { return it }
        val tile = ReflectionHelpers.callConstructor(Tile::class.java)
        val field = TileService::class.java.getDeclaredField("mTile")
        field.isAccessible = true
        field.set(service, tile)
        return tile
    }

    // TileService.onDestroy() trips a Robolectric shadow cast bug in this setup;
    // our onDestroy() already cancelled the scope before calling super.
    private fun safelyDestroy(controller: org.robolectric.android.controller.ServiceController<out TestTileService>) {
        try {
            controller.destroy()
        } catch (_: ClassCastException) {
            // Expected with Robolectric's TileService shadow.
        }
    }

    @Test
    fun isTileActive_allCombinations() {
        assertFalse(isTileActive(enabled = false, hasOverlayPermission = false))
        assertFalse(isTileActive(enabled = false, hasOverlayPermission = true))
        assertFalse(isTileActive(enabled = true, hasOverlayPermission = false))
        assertTrue(isTileActive(enabled = true, hasOverlayPermission = true))
    }

    @Test
    fun resolveTileClickAction_allCombinations() {
        assertEquals(
            TileClickAction.OPEN_PERMISSIONS,
            resolveTileClickAction(enabled = false, hasOverlayPermission = false),
        )
        assertEquals(
            TileClickAction.ENABLE,
            resolveTileClickAction(enabled = false, hasOverlayPermission = true),
        )
        assertEquals(
            TileClickAction.OPEN_PERMISSIONS,
            resolveTileClickAction(enabled = true, hasOverlayPermission = false),
        )
        assertEquals(
            TileClickAction.DISABLE,
            resolveTileClickAction(enabled = true, hasOverlayPermission = true),
        )
    }

    @Test
    fun onClick_withoutOverlayPermission_opensPermissionFlowWithoutChangingState() {
        ShadowSettings.setCanDrawOverlays(false)
        runBlocking { repository.updateEnabled(false) }
        val controller = Robolectric.buildService(TestTileService::class.java).create()
        val service = controller.get()

        service.onClick()

        assertTrue(
            "permission flow was not launched",
            awaitCondition { service.permissionSettingsOpened },
        )
        // The persisted switch must not flip when the permission is missing.
        val enabled = runBlocking { repository.settings.first().enabled }
        assertFalse("enabled was changed without overlay permission", enabled)
        assertNull(nextStartedServiceComponent())
        assertNull(nextStoppedServiceComponent())
        safelyDestroy(controller)
    }

    @Test
    fun onClick_withPermissionAndDisabled_enablesAndStartsOverlayService() {
        ShadowSettings.setCanDrawOverlays(true)
        runBlocking { repository.updateEnabled(false) }
        val controller = Robolectric.buildService(TestTileService::class.java).create()
        val service = controller.get()

        service.onClick()

        assertTrue(
            "overlay service was not started",
            awaitCondition {
                nextStartedServiceComponent() == EdgeOverlayService::class.java.name
            },
        )
        val enabled = runBlocking { repository.settings.first().enabled }
        assertTrue("enabled was not persisted", enabled)
        assertNull("service was stopped during enable", nextStoppedServiceComponent())
        safelyDestroy(controller)
    }

    @Test
    fun onClick_withPermissionAndEnabled_disablesAndStopsOverlayService() {
        ShadowSettings.setCanDrawOverlays(true)
        runBlocking { repository.updateEnabled(true) }
        val controller = Robolectric.buildService(TestTileService::class.java).create()
        val service = controller.get()

        service.onClick()

        assertTrue(
            "overlay service was not stopped",
            awaitCondition {
                nextStoppedServiceComponent() == EdgeOverlayService::class.java.name
            },
        )
        val enabled = runBlocking { repository.settings.first().enabled }
        assertFalse("enabled was not persisted", enabled)
        assertNull("service was started during disable", nextStartedServiceComponent())
        safelyDestroy(controller)
    }

    @Test
    fun applyTileState_reflectsActiveAndInactiveState() {
        val controller = Robolectric.buildService(TestTileService::class.java).create()
        val service = controller.get()
        ensureQsTile(service)

        service.applyTileState(true)
        val activeTile = service.committedTile
        assertNotNull("tile was not committed for active state", activeTile)
        assertEquals(Tile.STATE_ACTIVE, activeTile?.state)
        assertEquals(service.getString(dev.blly.rim.R.string.qs_tile_label), activeTile?.label)
        assertEquals(
            service.getString(dev.blly.rim.R.string.qs_tile_content_description),
            activeTile?.contentDescription?.toString(),
        )

        service.applyTileState(false)
        val inactiveTile = service.committedTile
        assertNotNull("tile was not committed for inactive state", inactiveTile)
        assertEquals(Tile.STATE_INACTIVE, inactiveTile?.state)

        safelyDestroy(controller)
    }

    @Test
    fun onStartListening_reflectsPersistedState() {
        ShadowSettings.setCanDrawOverlays(true)
        runBlocking { repository.updateEnabled(true) }
        val controller = Robolectric.buildService(TestTileService::class.java).create()
        val service = controller.get()
        ensureQsTile(service)

        service.onStartListening()

        assertTrue(
            "tile was not updated from onStartListening",
            awaitCondition { service.committedTile?.state == Tile.STATE_ACTIVE },
        )
        safelyDestroy(controller)
    }
}
