@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.materialapps.calc.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.materialapps.calc.PRESETS_ARGB
import com.materialapps.calc.R
import com.materialapps.calc.full
import com.materialapps.calc.presetIndexOf

/** Layout constants (no inline dp at call sites). */
private val PresetSheetTopPadding = 24.dp
private val PresetSheetHorizontalPadding = 24.dp
private val PresetSheetTitleBottomPadding = 12.dp
private val PresetSheetBottomPadding = 24.dp
private val PresetRowHorizontalPadding = 16.dp
private val PresetRowSpacing = 8.dp
private val PresetOptionWidth = 64.dp
private val PresetOptionMinHeight = 48.dp
private val PresetOptionVerticalPadding = 4.dp
private val PresetSwatchBorderSize = 44.dp
private val PresetSwatchSize = 36.dp
private val PresetSelectedBorderWidth = 2.dp
private val PresetLabelTopPadding = 2.dp
private val SeedSwatchBorderWidth = 1.dp

/**
 * Resource names for [PRESETS_ARGB], in the same spectrum order (STYLE.md §1):
 * lime, yellow, amber, orange, cyan, green, blue, teal, red, pink, purple, sepia, olive,
 * ocean, rose, lavender, paper, moss, slate, wisteria, sand, monochrome (last).
 */
private val PRESET_NAME_RES: List<Int> = listOf(
    R.string.theme_preset_lime,
    R.string.theme_preset_yellow,
    R.string.theme_preset_amber,
    R.string.theme_preset_orange,
    R.string.theme_preset_cyan,
    R.string.theme_preset_green,
    R.string.theme_preset_blue,
    R.string.theme_preset_teal,
    R.string.theme_preset_red,
    R.string.theme_preset_pink,
    R.string.theme_preset_purple,
    R.string.theme_preset_sepia,
    R.string.theme_preset_olive,
    R.string.theme_preset_ocean,
    R.string.theme_preset_rose,
    R.string.theme_preset_lavender,
    R.string.theme_preset_paper,
    R.string.theme_preset_moss,
    R.string.theme_preset_slate,
    R.string.theme_preset_wisteria,
    R.string.theme_preset_sand,
    R.string.theme_preset_monochrome,
)

/** Preset name for [seed], or `theme_custom` when the seed is not one of the 22 presets. */
@StringRes
fun presetLabelRes(seed: Int): Int {
    val index = presetIndexOf(seed)
    return if (index in PRESET_NAME_RES.indices) PRESET_NAME_RES[index] else R.string.theme_custom
}

@Composable
fun SeedSwatch(
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val fullShape = MaterialTheme.shapes.full
    Box(
        modifier = modifier
            .size(size)
            .clip(fullShape)
            .background(color, fullShape)
            .border(
                width = SeedSwatchBorderWidth,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = fullShape,
            ),
    )
}

/**
 * One seed-preset bottom sheet: the 22 presets scroll horizontally as a single row of
 * swatch plus localized name in spectrum order (STYLE.md §1, §6). Selecting a seed forces
 * dynamic color off in the caller.
 */
@Composable
fun ThemePresetSheet(
    title: String,
    subtitle: String?,
    selectedSeed: Int,
    onSelect: (index: Int, seed: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = PresetSheetBottomPadding),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(
                        start = PresetSheetHorizontalPadding,
                        end = PresetSheetHorizontalPadding,
                        top = PresetSheetTopPadding,
                    )
                    .semantics { heading() },
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(
                        start = PresetSheetHorizontalPadding,
                        end = PresetSheetHorizontalPadding,
                        top = PresetLabelTopPadding,
                        bottom = PresetSheetTitleBottomPadding,
                    ),
                )
            } else {
                Spacer(Modifier.height(PresetSheetTitleBottomPadding))
            }
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                contentPadding = PaddingValues(horizontal = PresetRowHorizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(PresetRowSpacing),
            ) {
                itemsIndexed(PRESETS_ARGB) { index, seed ->
                    val selected = selectedSeed == seed
                    Column(
                        modifier = Modifier
                            .width(PresetOptionWidth)
                            .heightIn(min = PresetOptionMinHeight)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { onSelect(index, seed) },
                            )
                            .padding(vertical = PresetOptionVerticalPadding),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(PresetSwatchBorderSize)
                                .then(
                                    if (selected) {
                                        Modifier.border(
                                            width = PresetSelectedBorderWidth,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = MaterialTheme.shapes.full,
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            SeedSwatch(color = Color(seed), size = PresetSwatchSize)
                        }
                        Text(
                            text = stringResource(PRESET_NAME_RES[index]),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = PresetLabelTopPadding),
                        )
                    }
                }
            }
        }
    }
}
