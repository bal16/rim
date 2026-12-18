package dev.blly.rim.ui.screens.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.blly.rim.data.EdgeSide
import dev.blly.rim.data.HandleStyle
import dev.blly.rim.data.PanelStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EdgeSideSelector(
    selected: EdgeSide,
    onSelect: (EdgeSide) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = "Edge Side", style = MaterialTheme.typography.bodyLarge)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            EdgeSide.entries.forEachIndexed { index, side ->
                SegmentedButton(
                    selected = selected == side,
                    onClick = { onSelect(side) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = EdgeSide.entries.size,
                    ),
                    icon = {},
                ) {
                    Text(side.label())
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HandleStyleSelector(
    selected: HandleStyle,
    onSelect: (HandleStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = "Handle Style", style = MaterialTheme.typography.bodyLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HandleStyle.entries.forEach { style ->
                FilterChip(
                    selected = selected == style,
                    onClick = { onSelect(style) },
                    label = { Text(style.label()) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PanelStyleSelector(
    selected: PanelStyle,
    onSelect: (PanelStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = "Floating Panel Style", style = MaterialTheme.typography.bodyLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PanelStyle.entries.forEach { style ->
                FilterChip(
                    selected = selected == style,
                    onClick = { onSelect(style) },
                    label = { Text(style.label()) },
                )
            }
        }
    }
}

private fun EdgeSide.label(): String = when (this) {
    EdgeSide.LEFT -> "Left"
    EdgeSide.RIGHT -> "Right"
    EdgeSide.BOTH -> "Both"
}

private fun HandleStyle.label(): String = when (this) {
    HandleStyle.PILL -> "Pill"
    HandleStyle.THIN_LINE -> "Thin Line"
    HandleStyle.EDGE_TAB -> "Edge Tab"
    HandleStyle.GHOST -> "Ghost"
}

private fun PanelStyle.label(): String = when (this) {
    PanelStyle.SOLID -> "Solid"
    PanelStyle.LIQUID_GLASS -> "Liquid Glass"
    PanelStyle.TRANSPARENT -> "Transparent"
    PanelStyle.AMOLED_DARK -> "AMOLED Dark"
    PanelStyle.TINTED -> "Tinted"
}
