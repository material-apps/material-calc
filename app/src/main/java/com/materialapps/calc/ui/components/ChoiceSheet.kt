@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.materialapps.calc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.materialapps.calc.R
import com.materialapps.calc.full

/** Layout constants (no inline dp at call sites). */
private val ChoiceSheetHorizontalPadding = 24.dp
private val ChoiceSheetTopPadding = 24.dp
private val ChoiceSheetTitleBottomPadding = 8.dp
private val ChoiceSheetBottomPadding = 12.dp
private val ChoiceSheetMaxHeight = 360.dp
private val ChoiceRowHorizontalPadding = 16.dp
private val ChoiceRowMinHeight = 56.dp
private val ChoiceRowSelectedStart = 16.dp
private val ChoiceRowUnselectedStart = 56.dp
private val ChoiceIconSize = 24.dp
private val ChoiceIconSpacing = 16.dp

/**
 * One shared selection sheet for every single-choice list (dark mode, angle unit,
 * decimal separator, language). Stock [ModalBottomSheet] with no drag handle: the
 * title carries its own top padding so it does not sit tight under the sheet edge.
 */
@Composable
fun <T> ChoiceSheet(
    title: String,
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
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
                .padding(bottom = ChoiceSheetBottomPadding),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(
                        start = ChoiceSheetHorizontalPadding,
                        end = ChoiceSheetHorizontalPadding,
                        top = ChoiceSheetTopPadding,
                        bottom = ChoiceSheetTitleBottomPadding,
                    )
                    .semantics { heading() },
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = ChoiceSheetMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
            ) {
                options.forEach { (label, value) ->
                    ChoiceRow(
                        label = label,
                        selected = value == selected,
                        onClick = { onSelect(value) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    // Unselected rows use the same 56dp leading offset as selected rows so text columns align.
    val leadingPadding = if (selected) ChoiceRowSelectedStart else ChoiceRowUnselectedStart
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ChoiceRowHorizontalPadding)
            .heightIn(min = ChoiceRowMinHeight)
            .clip(MaterialTheme.shapes.full)
            .then(
                if (selected) {
                    Modifier.background(MaterialTheme.colorScheme.secondaryContainer)
                } else {
                    Modifier
                },
            )
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(start = leadingPadding, end = ChoiceRowHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(ChoiceIconSize),
            )
            Spacer(Modifier.width(ChoiceIconSpacing))
        }
        Text(
            text = label,
            style = if (selected) {
                MaterialTheme.typography.bodyLargeEmphasized
            } else {
                MaterialTheme.typography.bodyLarge
            },
            color = if (selected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
