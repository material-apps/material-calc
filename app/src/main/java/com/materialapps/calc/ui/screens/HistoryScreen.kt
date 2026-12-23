package com.materialapps.calc.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.materialapps.calc.R
import com.materialapps.calc.data.HistoryEntry
import com.materialapps.calc.state.CalculatorViewModel
import com.materialapps.calc.ui.ExpandedContentMaxWidth
import com.materialapps.calc.ui.isolateLtr
import java.text.DateFormat
import java.util.Date

/** Layout constants (no inline dp at call sites). */
private val HistoryScreenPadding = 16.dp
private val HistoryItemSpacing = 8.dp
private val HistoryItemMinHeight = 48.dp
private val HistoryItemHorizontalPadding = 16.dp
private val HistoryItemVerticalPadding = 12.dp
private val HistoryTextSpacing = 2.dp
private val HistoryIconSpacing = 8.dp
private val EmptyStatePadding = 24.dp
private val EmptyIconSize = 48.dp

/**
 * History screen (spec §8, §12, §13): newest-first list of saved calculations.
 * Tapping an entry reuses its value and returns to the calculator; the trailing
 * button deletes a single entry; the top-bar action clears all after confirmation.
 * All state lives in the shared [CalculatorViewModel].
 */
@Composable
fun HistoryScreen(
    viewModel: CalculatorViewModel,
    onBack: () -> Unit,
    onEntrySelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HistoryContent(
        viewModel = viewModel,
        onBack = onBack,
        onEntrySelected = onEntrySelected,
        modifier = modifier,
    )
}

/**
 * Persistent history pane shown beside the calculator on expanded windows
 * (spec §12, S16). Reuses the same list, delete and clear actions as
 * [HistoryScreen] but has no back arrow because it is not a pushed route.
 */
@Composable
internal fun HistoryPane(
    viewModel: CalculatorViewModel,
    onEntrySelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HistoryContent(
        viewModel = viewModel,
        onBack = null,
        onEntrySelected = onEntrySelected,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryContent(
    viewModel: CalculatorViewModel,
    onBack: (() -> Unit)?,
    onEntrySelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    // On the pushed History route the screen stays composed through its exit
    // transition; consume the first tap so a rapid double-tap cannot insert the
    // entry twice (the expanded pane keeps allowing repeated inserts).
    var selectionConsumed by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.screen_history),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_back),
                                contentDescription = stringResource(R.string.nav_back),
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showClearDialog = true },
                        enabled = state.history.isNotEmpty(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete_sweep),
                            contentDescription = stringResource(R.string.history_clear),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        // Wider windows keep the list at a readable measure, centered under the top bar.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (state.history.isEmpty()) {
                HistoryEmptyState(
                    modifier = Modifier
                        .widthIn(max = ExpandedContentMaxWidth)
                        .fillMaxSize(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = ExpandedContentMaxWidth)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(HistoryScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(HistoryItemSpacing),
                ) {
                    itemsIndexed(state.history) { index, entry ->
                        HistoryRow(
                            entry = entry,
                            onSelect = {
                                if (!selectionConsumed) {
                                    if (onBack != null) selectionConsumed = true
                                    viewModel.historySelect(entry)
                                    onEntrySelected()
                                }
                            },
                            onDelete = { viewModel.historyDelete(index) },
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.history_clear_title),
                    modifier = Modifier.semantics { heading() },
                )
            },
            text = { Text(text = stringResource(R.string.history_clear_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.historyClear()
                        showClearDialog = false
                    },
                ) {
                    Text(text = stringResource(R.string.history_clear_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun HistoryEmptyState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = EmptyStatePadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(HistoryIconSpacing),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_history),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(EmptyIconSize),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(HistoryTextSpacing),
            ) {
                Text(
                    text = stringResource(R.string.history_empty),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.history_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemDescription = stringResource(
        R.string.history_item_desc,
        entry.expression,
        entry.displayResult,
    )
    val reuseLabel = stringResource(R.string.history_reuse_action)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = HistoryItemMinHeight)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(
                onClickLabel = reuseLabel,
                role = Role.Button,
                onClick = onSelect,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = itemDescription
                role = Role.Button
            }
            .padding(
                start = HistoryItemHorizontalPadding,
                top = HistoryItemVerticalPadding,
                bottom = HistoryItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics {},
            verticalArrangement = Arrangement.spacedBy(HistoryTextSpacing),
        ) {
            Text(
                text = isolateLtr(entry.expression),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = isolateLtr(entry.displayResult),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = remember(entry.timestamp) { formatTimestamp(entry.timestamp) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                painter = painterResource(R.drawable.ic_delete),
                contentDescription = stringResource(R.string.history_delete_desc),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatTimestamp(timestamp: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        .format(Date(timestamp))
