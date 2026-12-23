@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.materialapps.calc.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.materialapps.calc.R
import com.materialapps.calc.engine.AngleUnit
import com.materialapps.calc.engine.CalcError
import com.materialapps.calc.engine.Fn
import com.materialapps.calc.engine.InputAction
import com.materialapps.calc.engine.InputMode
import com.materialapps.calc.engine.NumberFormatter
import com.materialapps.calc.full
import com.materialapps.calc.state.CalculatorReducer
import com.materialapps.calc.state.CalculatorUiState
import com.materialapps.calc.state.CalculatorViewModel
import com.materialapps.calc.ui.CalculatorLayout
import com.materialapps.calc.ui.calculatorLayoutFor
import com.materialapps.calc.ui.components.MemorySheet
import com.materialapps.calc.ui.isolateLtr
import java.math.BigDecimal
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Layout constants (no inline dp at call sites). */
private val ScreenPadding = 16.dp
private val KeyGap = 8.dp
private val KeyMinHeight = 48.dp
private val DisplayVerticalPadding = 12.dp
private val DisplayVerticalPaddingScientific = 4.dp
private val ChipHorizontalPadding = 12.dp
private val ExpressionResultSpacing = 4.dp
private val ResultMinHeight = 48.dp
private val ResultMinTouch = 48.dp
private val MemoryButtonMinWidth = 48.dp
private val ChipMinWidth = 48.dp
private val TwoColumnHorizontalPadding = 12.dp
private val TwoColumnVerticalPadding = 12.dp
private val TwoColumnGap = 12.dp
private val KeyGapShort = 4.dp
private val KeyTextHorizontalPadding = 4.dp
private val KeyTextVerticalPadding = 4.dp

/** At or above this system font scale, keys step down one M3 token and rows grow. */
private const val LargeFontScaleThreshold = 1.5f

/** Basic keypad rows counting the full-width equals row (spec §12). */
private const val BasicRowCount = 6

/** Scientific panel rows when scientific is on (spec §12). */
private const val ScientificRowCount = 4

/** Expression length thresholds for stepping down the one-line typography scale. */
private const val ExpressionShortMaxChars = 12
private const val ExpressionMediumMaxChars = 24
private const val ExpressionLongMaxChars = 40

/**
 * Calculator screen (spec §6, §7, §12, §13): utility row (memory button,
 * DEG/RAD chip, scientific toggle, history, settings), expression/result
 * display, the optional 4×4 scientific panel above the basic 4×5 keypad, and
 * the full-width `=` key. All state lives in [CalculatorViewModel].
 *
 * Responsive behavior (STYLE.md §7, S16): the available space, not the raw
 * window, decides the arrangement. Compact portrait keeps the single-column
 * stack; medium-width or landscape panes split into two columns with the
 * utility row and display on the start side and the keypad on the end side.
 * Keypad rows always stay at least 48dp tall and the keypad scrolls when the
 * viewport is shorter than its rows instead of compressing them.
 *
 * [showHistoryAction] is false when the expanded history pane already shows
 * history beside the calculator.
 */
@Composable
fun CalculatorScreen(
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    showHistoryAction: Boolean = true,
    viewModel: CalculatorViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.result_copied)
    var showMemorySheet by rememberSaveable { mutableStateOf(false) }

    val clickKey: (InputAction) -> Unit = { action ->
        if (state.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        }
        viewModel.onAction(action)
    }
    val onEquals: () -> Unit = {
        if (state.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        }
        viewModel.onEquals()
    }
    val clearByLongPress: () -> Unit = {
        if (state.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        viewModel.onAction(InputAction.Clear)
    }
    val onToggleScientific: () -> Unit = {
        if (state.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        }
        viewModel.toggleScientific()
    }
    val onToggleInverse: () -> Unit = {
        if (state.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        }
        viewModel.toggleInverse()
    }
    val onToggleAngleUnit: () -> Unit = {
        if (state.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        }
        viewModel.toggleAngleUnit()
    }
    val onCopyResult: (String) -> Unit = { text ->
        clipboard.setText(AnnotatedString(text))
        if (state.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
    }
    val onOpenMemory: () -> Unit = {
        if (state.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        }
        showMemorySheet = true
    }
    val runMemoryAction: (() -> Unit) -> Unit = { action ->
        if (state.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        }
        action()
        showMemorySheet = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layout = remember(maxWidth, maxHeight) {
                calculatorLayoutFor(
                    widthDp = maxWidth.value.roundToInt(),
                    heightDp = maxHeight.value.roundToInt(),
                )
            }
            CalculatorContent(
                layout = layout,
                state = state,
                showHistoryAction = showHistoryAction,
                onOpenHistory = onOpenHistory,
                onOpenSettings = onOpenSettings,
                onToggleScientific = onToggleScientific,
                onToggleAngleUnit = onToggleAngleUnit,
                onOpenMemory = onOpenMemory,
                onKey = clickKey,
                onEquals = onEquals,
                onClearLongPress = clearByLongPress,
                onToggleInverse = onToggleInverse,
                onCopyResult = onCopyResult,
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(ScreenPadding),
        )
        if (showMemorySheet) {
            val currentMemory = remember(state.memoryValue, state.format) {
                NumberFormatter.format(
                    state.memoryValue.toBigDecimalOrNull() ?: BigDecimal.ZERO,
                    state.format,
                )
            }
            MemorySheet(
                currentValue = currentMemory,
                canStore = state.currentRaw != null,
                canClear = state.memoryActive,
                onStore = { runMemoryAction { viewModel.memoryStore() } },
                onAdd = { runMemoryAction { viewModel.memoryAdd() } },
                onSubtract = { runMemoryAction { viewModel.memorySubtract() } },
                onRecall = { runMemoryAction { viewModel.memoryRecall() } },
                onClear = { runMemoryAction { viewModel.memoryClear() } },
                onDismiss = { showMemorySheet = false },
            )
        }
    }
}

@Composable
private fun CalculatorContent(
    layout: CalculatorLayout,
    state: CalculatorUiState,
    showHistoryAction: Boolean,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleScientific: () -> Unit,
    onToggleAngleUnit: () -> Unit,
    onOpenMemory: () -> Unit,
    onKey: (InputAction) -> Unit,
    onEquals: () -> Unit,
    onClearLongPress: () -> Unit,
    onToggleInverse: () -> Unit,
    onCopyResult: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (layout) {
        CalculatorLayout.SINGLE_PANE -> Column(
            modifier = modifier
                .fillMaxSize()
                .padding(ScreenPadding),
        ) {
            UtilityRow(
                memoryActive = state.memoryActive,
                scientific = state.scientific,
                angleUnit = state.angleUnit,
                showHistoryAction = showHistoryAction,
                onToggleScientific = onToggleScientific,
                onToggleAngleUnit = onToggleAngleUnit,
                onOpenMemory = onOpenMemory,
                onOpenHistory = onOpenHistory,
                onOpenSettings = onOpenSettings,
            )
            DisplayArea(
                state = state,
                onCopyResult = onCopyResult,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        vertical = if (state.scientific) {
                            DisplayVerticalPaddingScientific
                        } else {
                            DisplayVerticalPadding
                        },
                    ),
            )
            Keypad(
                decimalSeparator = state.format.decimalSeparator,
                scientific = state.scientific,
                inverse = state.inverse,
                hasAns = state.hasAns,
                onKey = onKey,
                onEquals = onEquals,
                onClearLongPress = onClearLongPress,
                onToggleInverse = onToggleInverse,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }

        CalculatorLayout.TWO_COLUMN -> Row(
            modifier = modifier
                .fillMaxSize()
                .padding(
                    horizontal = TwoColumnHorizontalPadding,
                    vertical = TwoColumnVerticalPadding,
                ),
            horizontalArrangement = Arrangement.spacedBy(TwoColumnGap),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                UtilityRow(
                    memoryActive = state.memoryActive,
                    scientific = state.scientific,
                    angleUnit = state.angleUnit,
                    showHistoryAction = showHistoryAction,
                    onToggleScientific = onToggleScientific,
                    onToggleAngleUnit = onToggleAngleUnit,
                    onOpenMemory = onOpenMemory,
                    onOpenHistory = onOpenHistory,
                    onOpenSettings = onOpenSettings,
                )
                DisplayArea(
                    state = state,
                    onCopyResult = onCopyResult,
                    arrangement = Arrangement.spacedBy(
                        ExpressionResultSpacing,
                        Alignment.Bottom,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = DisplayVerticalPadding),
                )
            }
            Keypad(
                decimalSeparator = state.format.decimalSeparator,
                scientific = state.scientific,
                inverse = state.inverse,
                hasAns = state.hasAns,
                onKey = onKey,
                onEquals = onEquals,
                onClearLongPress = onClearLongPress,
                onToggleInverse = onToggleInverse,
                gap = KeyGapShort,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun UtilityRow(
    memoryActive: Boolean,
    scientific: Boolean,
    angleUnit: AngleUnit,
    showHistoryAction: Boolean,
    onToggleScientific: () -> Unit,
    onToggleAngleUnit: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    // Wraps to a second line on narrow panes or at large font scales instead of clipping.
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(KeyGap),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            MemoryButton(active = memoryActive, onClick = onOpenMemory)
            AnimatedVisibility(
                visible = scientific,
                enter = fadeIn(effectsSpec),
                exit = fadeOut(effectsSpec),
            ) {
                AngleUnitChip(angleUnit = angleUnit, onClick = onToggleAngleUnit)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconToggleButton(
                checked = scientific,
                onCheckedChange = { onToggleScientific() },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_functions),
                    contentDescription = stringResource(R.string.action_scientific),
                )
            }
            if (showHistoryAction) {
                IconButton(onClick = onOpenHistory) {
                    Icon(
                        painter = painterResource(R.drawable.ic_history),
                        contentDescription = stringResource(R.string.action_history),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = stringResource(R.string.action_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AngleUnitChip(
    angleUnit: AngleUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(angleUnitLabelRes(angleUnit))
    val description = stringResource(R.string.angle_unit_desc)
    Box(
        modifier = modifier
            .widthIn(min = ChipMinWidth)
            .heightIn(min = KeyMinHeight)
            .clip(MaterialTheme.shapes.full)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                stateDescription = label
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 1,
            modifier = Modifier
                .padding(horizontal = ChipHorizontalPadding)
                .clearAndSetSemantics {},
        )
    }
}

private fun angleUnitLabelRes(angleUnit: AngleUnit): Int = when (angleUnit) {
    AngleUnit.DEG -> R.string.angle_deg
    AngleUnit.RAD -> R.string.angle_rad
}

@Composable
private fun MemoryButton(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.memory_button_desc)
    val activeDescription = stringResource(R.string.memory_indicator_desc)
    Box(
        modifier = modifier
            .heightIn(min = KeyMinHeight)
            .widthIn(min = MemoryButtonMinWidth)
            .clip(MaterialTheme.shapes.full)
            .background(
                if (active) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                if (active) stateDescription = activeDescription
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.memory_indicator),
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = if (active) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            modifier = Modifier
                .padding(horizontal = ChipHorizontalPadding)
                .clearAndSetSemantics {},
        )
    }
}

@Composable
private fun DisplayArea(
    state: CalculatorUiState,
    onCopyResult: (String) -> Unit,
    modifier: Modifier = Modifier,
    arrangement: Arrangement.Vertical = Arrangement.spacedBy(ExpressionResultSpacing),
) {
    val expression = CalculatorReducer.displayExpression(state)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = arrangement,
    ) {
        if (expression.isNotEmpty()) {
            ExpressionLine(expression = expression)
        }
        ResultLine(state = state, onCopyResult = onCopyResult)
    }
}

@Composable
private fun ExpressionLine(expression: String, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    LaunchedEffect(expression, scroll.maxValue) {
        scroll.scrollTo(scroll.maxValue)
    }
    Text(
        text = isolateLtr(expression),
        style = expressionStyle(expression.length, MaterialTheme.typography),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Clip,
        textAlign = TextAlign.End,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scroll),
    )
}

/**
 * Steps the expression line through one-line styles as it grows: short
 * expressions use headlineSmall, then titleLarge, titleMedium, and finally
 * bodyLarge beyond [ExpressionLongMaxChars] characters. Widths that still
 * overflow scroll horizontally to keep the end visible.
 */
private fun expressionStyle(length: Int, typography: Typography): TextStyle = when {
    length <= ExpressionShortMaxChars -> typography.headlineSmallEmphasized
    length <= ExpressionMediumMaxChars -> typography.titleLargeEmphasized
    length <= ExpressionLongMaxChars -> typography.titleMediumEmphasized
    else -> typography.bodyLargeEmphasized
}

@Composable
private fun ResultLine(
    state: CalculatorUiState,
    onCopyResult: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val errorRes = state.error?.let(::errorMessageRes)
    val resultText = state.resultText
    val preview = state.preview
    when {
        errorRes != null -> ResultText(
            text = stringResource(errorRes),
            color = MaterialTheme.colorScheme.error,
            modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )

        state.input.mode == InputMode.RESULT && resultText != null -> {
            val copyLabel = stringResource(R.string.result_copy_desc)
            ResultText(
                text = isolateLtr(resultText),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = modifier
                    .heightIn(min = ResultMinTouch)
                    .clip(MaterialTheme.shapes.small)
                    .combinedClickable(
                        onClick = {},
                        onClickLabel = null,
                        onLongClickLabel = copyLabel,
                        onLongClick = { onCopyResult(resultText) },
                        hapticFeedbackEnabled = false,
                    )
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        state.input.mode == InputMode.EDITING && preview != null -> ResultText(
            text = isolateLtr(preview),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )

        else -> Box(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = ResultMinHeight),
        )
    }
}

@Composable
private fun ResultText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    LaunchedEffect(text, scroll.maxValue) {
        scroll.scrollTo(scroll.maxValue)
    }
    Text(
        text = text,
        style = MaterialTheme.typography.displaySmallEmphasized,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Clip,
        textAlign = TextAlign.End,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scroll),
    )
}

private fun errorMessageRes(error: CalcError): Int? = when (error) {
    CalcError.INCOMPLETE -> null
    CalcError.SYNTAX -> R.string.error_syntax
    CalcError.DIVISION_BY_ZERO -> R.string.error_division_by_zero
    CalcError.DOMAIN -> R.string.error_domain
    CalcError.OVERFLOW -> R.string.error_overflow
}

@Composable
private fun Keypad(
    decimalSeparator: Char,
    scientific: Boolean,
    inverse: Boolean,
    hasAns: Boolean,
    onKey: (InputAction) -> Unit,
    onEquals: () -> Unit,
    onClearLongPress: () -> Unit,
    onToggleInverse: () -> Unit,
    modifier: Modifier = Modifier,
    gap: Dp = KeyGap,
) {
    val motionScheme = MaterialTheme.motionScheme
    val spatialSpec = motionScheme.defaultSpatialSpec<IntSize>()
    val effectsSpec = motionScheme.fastEffectsSpec<Float>()
    // Rows keep a 48dp floor. When the viewport is taller than the rows need,
    // the basic rows share the spare height evenly; when it is shorter (short
    // landscape / scientific on), rows stay at 48dp and the keypad scrolls
    // vertically instead of compressing below the touch target size.
    BoxWithConstraints(modifier = modifier) {
        val basicMinHeight = minKeyHeightFor(basicKeyTextStyle())
        val scientificMinHeight = minKeyHeightFor(scientificKeyTextStyle())
        val rowHeight = if (constraints.hasBoundedHeight) {
            val scientificBlockHeight = if (scientific) {
                scientificMinHeight * ScientificRowCount +
                    gap * (ScientificRowCount - 1) + gap
            } else {
                0.dp
            }
            val basicAvailable = maxHeight - scientificBlockHeight
            ((basicAvailable - gap * (BasicRowCount - 1)) / BasicRowCount)
                .coerceAtLeast(basicMinHeight)
        } else {
            basicMinHeight
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            AnimatedVisibility(
                visible = scientific,
                enter = expandVertically(animationSpec = spatialSpec) + fadeIn(effectsSpec),
                exit = shrinkVertically(animationSpec = spatialSpec) + fadeOut(effectsSpec),
            ) {
                ScientificKeypad(
                    inverse = inverse,
                    hasAns = hasAns,
                    onKey = onKey,
                    onToggleInverse = onToggleInverse,
                    gap = gap,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = gap),
                )
            }
            BasicKeypad(
                decimalSeparator = decimalSeparator,
                onKey = onKey,
                onEquals = onEquals,
                onClearLongPress = onClearLongPress,
                gap = gap,
                rowHeight = rowHeight,
            )
        }
    }
}

@Composable
private fun BasicKeypad(
    decimalSeparator: Char,
    onKey: (InputAction) -> Unit,
    onEquals: () -> Unit,
    onClearLongPress: () -> Unit,
    gap: Dp,
    rowHeight: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        KeyRow(height = rowHeight, gap = gap) {
            FunctionKey(
                label = stringResource(R.string.key_clear),
                description = stringResource(R.string.key_clear_desc),
                onClick = { onKey(InputAction.Clear) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            BackspaceKey(
                onClick = { onKey(InputAction.Backspace) },
                onLongClick = onClearLongPress,
                longClickLabel = stringResource(R.string.key_clear_desc),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            FunctionKey(
                label = stringResource(R.string.key_percent),
                description = stringResource(R.string.key_percent_desc),
                onClick = { onKey(InputAction.Percent) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            OperatorKey(
                label = stringResource(R.string.key_divide),
                description = stringResource(R.string.key_divide_desc),
                onClick = { onKey(InputAction.Divide) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
        KeyRow(height = rowHeight, gap = gap) {
            DigitKey(7, onKey, Modifier.weight(1f).fillMaxHeight())
            DigitKey(8, onKey, Modifier.weight(1f).fillMaxHeight())
            DigitKey(9, onKey, Modifier.weight(1f).fillMaxHeight())
            OperatorKey(
                label = stringResource(R.string.key_multiply),
                description = stringResource(R.string.key_multiply_desc),
                onClick = { onKey(InputAction.Multiply) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
        KeyRow(height = rowHeight, gap = gap) {
            DigitKey(4, onKey, Modifier.weight(1f).fillMaxHeight())
            DigitKey(5, onKey, Modifier.weight(1f).fillMaxHeight())
            DigitKey(6, onKey, Modifier.weight(1f).fillMaxHeight())
            OperatorKey(
                label = stringResource(R.string.key_minus),
                description = stringResource(R.string.key_minus_desc),
                onClick = { onKey(InputAction.Subtract) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
        KeyRow(height = rowHeight, gap = gap) {
            DigitKey(1, onKey, Modifier.weight(1f).fillMaxHeight())
            DigitKey(2, onKey, Modifier.weight(1f).fillMaxHeight())
            DigitKey(3, onKey, Modifier.weight(1f).fillMaxHeight())
            OperatorKey(
                label = stringResource(R.string.key_plus),
                description = stringResource(R.string.key_plus_desc),
                onClick = { onKey(InputAction.Add) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
        KeyRow(height = rowHeight, gap = gap) {
            FunctionKey(
                label = stringResource(R.string.key_left_paren),
                description = stringResource(R.string.key_left_paren_desc),
                onClick = { onKey(InputAction.LeftParen) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            FunctionKey(
                label = stringResource(R.string.key_right_paren),
                description = stringResource(R.string.key_right_paren_desc),
                onClick = { onKey(InputAction.RightParen) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            DigitKey(0, onKey, Modifier.weight(1f).fillMaxHeight())
            CalcKey(
                label = decimalSeparator.toString(),
                description = stringResource(R.string.key_decimal_desc),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = { onKey(InputAction.Decimal) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
        KeyRow(height = rowHeight, gap = gap) {
            CalcKey(
                label = stringResource(R.string.key_equals),
                description = stringResource(R.string.key_equals_desc),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                onClick = onEquals,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = MaterialTheme.shapes.full,
            )
        }
    }
}

/** Scientific block (spec §12): 4 rows × 4 keys inserted above the basic keypad. */
@Composable
private fun ScientificKeypad(
    inverse: Boolean,
    hasAns: Boolean,
    onKey: (InputAction) -> Unit,
    onToggleInverse: () -> Unit,
    gap: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        ScientificRow(gap) {
            InverseKey(
                inverse = inverse,
                onToggle = onToggleInverse,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
            ScientificKey(
                label = stringResource(R.string.key_pi),
                description = stringResource(R.string.key_pi_desc),
                onClick = { onKey(InputAction.Pi) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
            ScientificKey(
                label = stringResource(R.string.key_e),
                description = stringResource(R.string.key_e_desc),
                onClick = { onKey(InputAction.E) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
            ScientificKey(
                label = stringResource(R.string.key_ans),
                description = stringResource(R.string.key_ans_desc),
                onClick = { onKey(InputAction.Ans) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
                enabled = hasAns,
            )
        }
        ScientificRow(gap) {
            TrigKey(
                inverse = inverse,
                normalLabel = R.string.key_sin,
                normalDesc = R.string.key_sin_desc,
                inverseLabel = R.string.key_asin,
                inverseDesc = R.string.key_asin_desc,
                normalFn = Fn.SIN,
                inverseFn = Fn.ASIN,
                onKey = onKey,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
            TrigKey(
                inverse = inverse,
                normalLabel = R.string.key_cos,
                normalDesc = R.string.key_cos_desc,
                inverseLabel = R.string.key_acos,
                inverseDesc = R.string.key_acos_desc,
                normalFn = Fn.COS,
                inverseFn = Fn.ACOS,
                onKey = onKey,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
            TrigKey(
                inverse = inverse,
                normalLabel = R.string.key_tan,
                normalDesc = R.string.key_tan_desc,
                inverseLabel = R.string.key_atan,
                inverseDesc = R.string.key_atan_desc,
                normalFn = Fn.TAN,
                inverseFn = Fn.ATAN,
                onKey = onKey,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
            ScientificKey(
                label = stringResource(R.string.key_ln),
                description = stringResource(R.string.key_ln_desc),
                onClick = { onKey(InputAction.Fn(Fn.LN)) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
        }
        ScientificRow(gap) {
            ScientificKey(
                label = stringResource(R.string.key_square),
                description = stringResource(R.string.key_square_desc),
                onClick = { onKey(InputAction.Square) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
            ScientificKey(
                label = stringResource(R.string.key_reciprocal),
                description = stringResource(R.string.key_reciprocal_desc),
                onClick = { onKey(InputAction.Reciprocal) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
            ScientificKey(
                label = stringResource(R.string.key_power),
                description = stringResource(R.string.key_power_desc),
                onClick = { onKey(InputAction.Power) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
            ScientificKey(
                label = stringResource(R.string.key_log),
                description = stringResource(R.string.key_log_desc),
                onClick = { onKey(InputAction.Fn(Fn.LOG)) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
        }
        ScientificRow(gap) {
            ScientificKey(
                label = stringResource(R.string.key_sqrt),
                description = stringResource(R.string.key_sqrt_desc),
                onClick = { onKey(InputAction.Fn(Fn.SQRT)) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
            ScientificKey(
                label = stringResource(R.string.key_cbrt),
                description = stringResource(R.string.key_cbrt_desc),
                onClick = { onKey(InputAction.Fn(Fn.CBRT)) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
            ScientificKey(
                label = stringResource(R.string.key_factorial),
                description = stringResource(R.string.key_factorial_desc),
                onClick = { onKey(InputAction.Factorial) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
            ScientificKey(
                label = stringResource(R.string.key_percent),
                description = stringResource(R.string.key_percent_desc),
                onClick = { onKey(InputAction.Percent) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeyMinHeight),
            )
        }
    }
}

@Composable
private fun ScientificRow(
    gap: Dp,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

@Composable
private fun ScientificKey(
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    CalcKey(
        label = label,
        description = description,
        containerColor = if (enabled) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (enabled) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        textStyle = scientificKeyTextStyle(),
        maxLines = 2,
    )
}

@Composable
private fun TrigKey(
    inverse: Boolean,
    normalLabel: Int,
    normalDesc: Int,
    inverseLabel: Int,
    inverseDesc: Int,
    normalFn: Fn,
    inverseFn: Fn,
    onKey: (InputAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    ScientificKey(
        label = stringResource(if (inverse) inverseLabel else normalLabel),
        description = stringResource(if (inverse) inverseDesc else normalDesc),
        onClick = { onKey(InputAction.Fn(if (inverse) inverseFn else normalFn)) },
        modifier = modifier,
    )
}

@Composable
private fun InverseKey(
    inverse: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CalcKey(
        label = stringResource(R.string.key_inv),
        description = stringResource(R.string.key_inv_desc),
        containerColor = if (inverse) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        contentColor = if (inverse) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        onClick = onToggle,
        modifier = modifier,
        textStyle = scientificKeyTextStyle(),
        toggleState = inverse,
    )
}

@Composable
private fun KeyRow(
    height: Dp,
    gap: Dp,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

@Composable
private fun DigitKey(
    digit: Int,
    onKey: (InputAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(digitLabelRes(digit))
    CalcKey(
        label = label,
        description = label,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        onClick = { onKey(InputAction.Digit(digit)) },
        modifier = modifier,
    )
}

private fun digitLabelRes(digit: Int): Int = when (digit) {
    0 -> R.string.key_digit_0
    1 -> R.string.key_digit_1
    2 -> R.string.key_digit_2
    3 -> R.string.key_digit_3
    4 -> R.string.key_digit_4
    5 -> R.string.key_digit_5
    6 -> R.string.key_digit_6
    7 -> R.string.key_digit_7
    8 -> R.string.key_digit_8
    else -> R.string.key_digit_9
}

@Composable
private fun FunctionKey(
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CalcKey(
        label = label,
        description = description,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun OperatorKey(
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CalcKey(
        label = label,
        description = description,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun basicKeyTextStyle(): TextStyle = if (isLargeFontScale()) {
    MaterialTheme.typography.titleMediumEmphasized
} else {
    MaterialTheme.typography.titleLargeEmphasized
}

@Composable
private fun scientificKeyTextStyle(): TextStyle = if (isLargeFontScale()) {
    MaterialTheme.typography.bodyMediumEmphasized
} else {
    MaterialTheme.typography.titleMediumEmphasized
}

@Composable
private fun isLargeFontScale(): Boolean =
    LocalDensity.current.fontScale >= LargeFontScaleThreshold

/** Key floor that grows with the scaled line height so labels never clip vertically. */
@Composable
private fun minKeyHeightFor(style: TextStyle): Dp {
    val density = LocalDensity.current
    return remember(style, density) {
        val lineHeight = style.lineHeight
        val lineHeightDp = if (lineHeight.value.isFinite() && lineHeight.value > 0f) {
            with(density) { lineHeight.toDp() }
        } else {
            0.dp
        }
        maxOf(KeyMinHeight, lineHeightDp + KeyTextVerticalPadding * 2)
    }
}

@Composable
private fun CalcKey(
    label: String,
    description: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    enabled: Boolean = true,
    textStyle: TextStyle? = null,
    toggleState: Boolean? = null,
    maxLines: Int = 1,
) {
    val resolvedTextStyle = textStyle ?: basicKeyTextStyle()
    val minHeight = minKeyHeightFor(resolvedTextStyle)
    val interactionModifier = if (toggleState != null) {
        Modifier.toggleable(
            value = toggleState,
            onValueChange = { onClick() },
            enabled = enabled,
            role = Role.Switch,
        )
    } else {
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    }
    Box(
        modifier = modifier
            .heightIn(min = minHeight)
            .clip(shape)
            .background(containerColor)
            .then(interactionModifier)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = if (toggleState != null) Role.Switch else Role.Button
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = resolvedTextStyle,
            color = contentColor,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = KeyTextHorizontalPadding, vertical = KeyTextVerticalPadding)
                .clearAndSetSemantics {},
        )
    }
}

@Composable
private fun BackspaceKey(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    longClickLabel: String,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.key_backspace_desc)
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .combinedClickable(
                onClick = onClick,
                onClickLabel = null,
                role = Role.Button,
                onLongClickLabel = longClickLabel,
                onLongClick = onLongClick,
                hapticFeedbackEnabled = false,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_backspace),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}
