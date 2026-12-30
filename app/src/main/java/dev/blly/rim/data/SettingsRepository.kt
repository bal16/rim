package dev.blly.rim.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

// Top-level on purpose: DataStore forbids two instances for the same file, so this
// delegate must stay the single process-wide owner of "edge_vol_settings".
private val Context.edgeVolDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "edge_vol_settings")

/**
 * Persists [EdgeSettings] in Preferences DataStore.
 *
 * The primary constructor takes a [DataStore] so JVM tests can point it at a temporary
 * file; production code uses [create], which reuses the app-wide delegate instance.
 */
class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    /** Live settings, falling back to defaults when the backing file cannot be read. */
    val settings: Flow<EdgeSettings> = dataStore.data
        .catch { error ->
            // An unreadable file must not crash the overlay service; defaults are recoverable.
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences -> preferences.toEdgeSettings().clamped() }

    suspend fun updateEnabled(enabled: Boolean) = write(PreferenceKeys.ENABLED, enabled)

    suspend fun updateEdgeSide(edgeSide: EdgeSide) = write(PreferenceKeys.EDGE_SIDE, edgeSide.name)

    suspend fun updateHandleStyle(style: HandleStyle) =
        write(PreferenceKeys.HANDLE_STYLE, style.name)

    suspend fun updatePanelStyle(style: PanelStyle) =
        write(PreferenceKeys.PANEL_STYLE, style.name)

    suspend fun updateVerticalPositionPercent(percent: Float) = write(
        PreferenceKeys.VERTICAL_POSITION_PERCENT,
        percent.coerceIn(
            EdgeSettings.VERTICAL_POSITION_PERCENT_MIN,
            EdgeSettings.VERTICAL_POSITION_PERCENT_MAX,
        ),
    )

    suspend fun updateHandleHeightDp(heightDp: Int) = write(
        PreferenceKeys.HANDLE_HEIGHT_DP,
        heightDp.coerceIn(EdgeSettings.HANDLE_HEIGHT_DP_MIN, EdgeSettings.HANDLE_HEIGHT_DP_MAX),
    )

    suspend fun updateHandleWidthDp(widthDp: Int) = write(
        PreferenceKeys.HANDLE_WIDTH_DP,
        widthDp.coerceIn(EdgeSettings.HANDLE_WIDTH_DP_MIN, EdgeSettings.HANDLE_WIDTH_DP_MAX),
    )

    suspend fun updateHandleOpacity(opacity: Float) = write(
        PreferenceKeys.HANDLE_OPACITY,
        opacity.coerceIn(EdgeSettings.HANDLE_OPACITY_MIN, EdgeSettings.HANDLE_OPACITY_MAX),
    )

    suspend fun updateDragSensitivityDpPerStep(dpPerStep: Int) = write(
        PreferenceKeys.DRAG_SENSITIVITY_DP_PER_STEP,
        dpPerStep.coerceIn(
            EdgeSettings.DRAG_SENSITIVITY_DP_PER_STEP_MIN,
            EdgeSettings.DRAG_SENSITIVITY_DP_PER_STEP_MAX,
        ),
    )

    suspend fun updateHapticsEnabled(enabled: Boolean) =
        write(PreferenceKeys.HAPTICS_ENABLED, enabled)

    suspend fun updatePanelEnabled(enabled: Boolean) =
        write(PreferenceKeys.PANEL_ENABLED, enabled)

    suspend fun updateAutoDismissMs(dismissMs: Long) = write(
        PreferenceKeys.AUTO_DISMISS_MS,
        dismissMs.coerceIn(EdgeSettings.AUTO_DISMISS_MS_MIN, EdgeSettings.AUTO_DISMISS_MS_MAX),
    )

    suspend fun updateAutoHideInLandscape(enabled: Boolean) =
        write(PreferenceKeys.AUTO_HIDE_IN_LANDSCAPE, enabled)

    suspend fun updateStartOnBoot(enabled: Boolean) = write(PreferenceKeys.START_ON_BOOT, enabled)

    private suspend fun <T> write(key: Preferences.Key<T>, value: T) {
        dataStore.edit { preferences -> preferences[key] = value }
    }

    companion object {
        /** Builds the production repository on top of the app-wide DataStore. */
        fun create(context: Context): SettingsRepository =
            SettingsRepository(context.applicationContext.edgeVolDataStore)
    }
}

private object PreferenceKeys {
    val ENABLED = booleanPreferencesKey("enabled")
    val EDGE_SIDE = stringPreferencesKey("edge_side")
    val HANDLE_STYLE = stringPreferencesKey("handle_style")
    val PANEL_STYLE = stringPreferencesKey("panel_style")
    val VERTICAL_POSITION_PERCENT = floatPreferencesKey("vertical_position_percent")
    val HANDLE_HEIGHT_DP = intPreferencesKey("handle_height_dp")
    val HANDLE_WIDTH_DP = intPreferencesKey("handle_width_dp")
    val HANDLE_OPACITY = floatPreferencesKey("handle_opacity")
    val DRAG_SENSITIVITY_DP_PER_STEP = intPreferencesKey("drag_sensitivity_dp_per_step")
    val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    val PANEL_ENABLED = booleanPreferencesKey("panel_enabled")
    val AUTO_DISMISS_MS = longPreferencesKey("auto_dismiss_ms")
    val AUTO_HIDE_IN_LANDSCAPE = booleanPreferencesKey("auto_hide_in_landscape")
    val START_ON_BOOT = booleanPreferencesKey("start_on_boot")
}

private fun Preferences.toEdgeSettings(): EdgeSettings = EdgeSettings(
    enabled = this[PreferenceKeys.ENABLED] ?: EdgeSettings.DEFAULT_ENABLED,
    edgeSide = EdgeSide.fromName(this[PreferenceKeys.EDGE_SIDE]),
    handleStyle = HandleStyle.fromName(this[PreferenceKeys.HANDLE_STYLE]),
    panelStyle = PanelStyle.fromName(this[PreferenceKeys.PANEL_STYLE]),
    verticalPositionPercent = this[PreferenceKeys.VERTICAL_POSITION_PERCENT]
        ?: EdgeSettings.DEFAULT_VERTICAL_POSITION_PERCENT,
    handleHeightDp = this[PreferenceKeys.HANDLE_HEIGHT_DP]
        ?: EdgeSettings.DEFAULT_HANDLE_HEIGHT_DP,
    handleWidthDp = this[PreferenceKeys.HANDLE_WIDTH_DP]
        ?: EdgeSettings.DEFAULT_HANDLE_WIDTH_DP,
    handleOpacity = this[PreferenceKeys.HANDLE_OPACITY]
        ?: EdgeSettings.DEFAULT_HANDLE_OPACITY,
    dragSensitivityDpPerStep = this[PreferenceKeys.DRAG_SENSITIVITY_DP_PER_STEP]
        ?: EdgeSettings.DEFAULT_DRAG_SENSITIVITY_DP_PER_STEP,
    hapticsEnabled = this[PreferenceKeys.HAPTICS_ENABLED]
        ?: EdgeSettings.DEFAULT_HAPTICS_ENABLED,
    // Additive key: existing installations without it keep the panel enabled.
    panelEnabled = this[PreferenceKeys.PANEL_ENABLED]
        ?: EdgeSettings.DEFAULT_PANEL_ENABLED,
    autoDismissMs = this[PreferenceKeys.AUTO_DISMISS_MS]
        ?: EdgeSettings.DEFAULT_AUTO_DISMISS_MS,
    autoHideInLandscape = this[PreferenceKeys.AUTO_HIDE_IN_LANDSCAPE]
        ?: EdgeSettings.DEFAULT_AUTO_HIDE_IN_LANDSCAPE,
    startOnBoot = this[PreferenceKeys.START_ON_BOOT]
        ?: EdgeSettings.DEFAULT_START_ON_BOOT,
)
