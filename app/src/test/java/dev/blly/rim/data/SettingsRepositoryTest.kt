package dev.blly.rim.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsRepositoryTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var repository: SettingsRepository

    @Before
    fun setUp() {
        repository = SettingsRepository(
            PreferenceDataStoreFactory.create(
                produceFile = {
                    temporaryFolder.newFile("edge_vol_settings.preferences_pb")
                },
            ),
        )
    }

    @Test
    fun settings_emitsDefaultsWhenNothingWasPersisted() = runTest {
        assertEquals(EdgeSettings(), repository.settings.first())
    }

    @Test
    fun updateEnabled_persistsValue() = runTest {
        repository.updateEnabled(true)

        assertEquals(true, repository.settings.first().enabled)
    }

    @Test
    fun updateEdgeSide_persistsValue() = runTest {
        repository.updateEdgeSide(EdgeSide.LEFT)

        assertEquals(EdgeSide.LEFT, repository.settings.first().edgeSide)
    }

    @Test
    fun updateHandleStyle_persistsValue() = runTest {
        repository.updateHandleStyle(HandleStyle.EDGE_TAB)

        assertEquals(HandleStyle.EDGE_TAB, repository.settings.first().handleStyle)
    }

    @Test
    fun updatePanelStyle_persistsValue() = runTest {
        repository.updatePanelStyle(PanelStyle.LIQUID_GLASS)

        assertEquals(PanelStyle.LIQUID_GLASS, repository.settings.first().panelStyle)
    }

    @Test
    fun numericUpdaters_clampToEdgeSettingsBounds() = runTest {
        repository.updateVerticalPositionPercent(0.99f)
        repository.updateHandleHeightDp(500)
        repository.updateHandleWidthDp(1)
        repository.updateHandleOpacity(1.5f)
        repository.updateDragSensitivityDpPerStep(0)
        repository.updateAutoDismissMs(100L)

        val settings = repository.settings.first()
        assertEquals(
            EdgeSettings.VERTICAL_POSITION_PERCENT_MAX,
            settings.verticalPositionPercent,
            0.0001f,
        )
        assertEquals(EdgeSettings.HANDLE_HEIGHT_DP_MAX, settings.handleHeightDp)
        assertEquals(EdgeSettings.HANDLE_WIDTH_DP_MIN, settings.handleWidthDp)
        assertEquals(EdgeSettings.HANDLE_OPACITY_MAX, settings.handleOpacity, 0.0001f)
        assertEquals(EdgeSettings.DRAG_SENSITIVITY_DP_PER_STEP_MIN, settings.dragSensitivityDpPerStep)
        assertEquals(EdgeSettings.AUTO_DISMISS_MS_MIN, settings.autoDismissMs)
    }

    @Test
    fun updateHandleOpacity_acceptsFullOpacity() = runTest {
        repository.updateHandleOpacity(1.0f)

        assertEquals(1.0f, repository.settings.first().handleOpacity, 0.0001f)
    }

    @Test
    fun booleanUpdaters_persistValues() = runTest {
        repository.updateHapticsEnabled(false)
        repository.updatePanelEnabled(false)
        repository.updateAutoHideInLandscape(false)
        repository.updateStartOnBoot(true)

        val settings = repository.settings.first()
        assertEquals(false, settings.hapticsEnabled)
        assertEquals(false, settings.panelEnabled)
        assertEquals(false, settings.autoHideInLandscape)
        assertEquals(true, settings.startOnBoot)
    }

    @Test
    fun updatePanelEnabled_roundTripsBothValues() = runTest {
        repository.updatePanelEnabled(false)
        assertEquals(false, repository.settings.first().panelEnabled)

        repository.updatePanelEnabled(true)
        assertEquals(true, repository.settings.first().panelEnabled)
    }
}
