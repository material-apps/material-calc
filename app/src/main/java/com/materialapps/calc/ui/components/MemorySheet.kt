@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.materialapps.calc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.materialapps.calc.R
import com.materialapps.calc.full
import com.materialapps.calc.ui.isolateLtr

/** Layout constants (no inline dp at call sites). */
private val MemorySheetHorizontalPadding = 24.dp
private val MemorySheetTopPadding = 24.dp
private val MemorySheetTitleBottomPadding = 4.dp
private val MemorySheetSubtitleBottomPadding = 12.dp
private val MemorySheetBottomPadding = 12.dp
private val MemorySheetListMaxHeight = 360.dp
private val MemoryRowHorizontalPadding = 16.dp
private val MemoryRowSpacing = 8.dp
private val MemoryRowMinHeight = 56.dp
private val MemoryRowTextHorizontalPadding = 16.dp
private val MemoryRowTextVerticalPadding = 8.dp

/**
 * Memory action sheet (spec §9, §12): stock [ModalBottomSheet] with no drag
 * handle. Shows the current memory value and five full-width action rows
 * (Store/MS, Add/M+, Subtract/M−, Recall/MR, Clear/MC). Disabled rows use
 * token colors, show disabled semantics, and ignore clicks. The caller applies
 * the action and dismisses the sheet.
 */
@Composable
fun MemorySheet(
    currentValue: String,
    canStore: Boolean,
    canClear: Boolean,
    onStore: () -> Unit,
    onAdd: () -> Unit,
    onSubtract: () -> Unit,
    onRecall: () -> Unit,
    onClear: () -> Unit,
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
                .padding(bottom = MemorySheetBottomPadding),
        ) {
            Text(
                text = stringResource(R.string.memory_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(
                        start = MemorySheetHorizontalPadding,
                        end = MemorySheetHorizontalPadding,
                        top = MemorySheetTopPadding,
                        bottom = MemorySheetTitleBottomPadding,
                    )
                    .semantics { heading() },
            )
            Text(
                text = stringResource(R.string.memory_current, isolateLtr(currentValue)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    start = MemorySheetHorizontalPadding,
                    end = MemorySheetHorizontalPadding,
                    bottom = MemorySheetSubtitleBottomPadding,
                ),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = MemorySheetListMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MemoryRowHorizontalPadding),
                verticalArrangement = Arrangement.spacedBy(MemoryRowSpacing),
            ) {
                MemoryActionRow(
                    label = stringResource(R.string.memory_ms),
                    enabled = canStore,
                    onClick = onStore,
                )
                MemoryActionRow(
                    label = stringResource(R.string.memory_add),
                    enabled = canStore,
                    onClick = onAdd,
                )
                MemoryActionRow(
                    label = stringResource(R.string.memory_subtract),
                    enabled = canStore,
                    onClick = onSubtract,
                )
                MemoryActionRow(
                    label = stringResource(R.string.memory_recall),
                    enabled = true,
                    onClick = onRecall,
                )
                MemoryActionRow(
                    label = stringResource(R.string.memory_clear),
                    enabled = canClear,
                    onClick = onClear,
                )
            }
        }
    }
}

@Composable
private fun MemoryActionRow(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MemoryRowMinHeight)
            .clip(MaterialTheme.shapes.full)
            .background(
                if (enabled) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLargeEmphasized,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = MemoryRowTextHorizontalPadding,
                vertical = MemoryRowTextVerticalPadding,
            ),
        )
    }
}
