@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.materialapps.calc.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.materialapps.calc.R
import com.materialapps.calc.engine.CalcError
import com.materialapps.calc.full
import com.materialapps.calc.engine.InputAction
import com.materialapps.calc.engine.InputMode
import com.materialapps.calc.state.CalculatorReducer
import com.materialapps.calc.state.CalculatorUiState
import com.materialapps.calc.state.CalculatorViewModel
import kotlinx.coroutines.launch

/** Layout constants (no inline dp at call sites). */
private val ScreenPadding = 16.dp
private val KeyGap = 8.dp
private val KeyMinHeight = 48.dp
private val DisplayVerticalPadding = 12.dp
private val ExpressionResultSpacing = 4.dp
private val ResultMinHeight = 48.dp
private val ResultMinTouch = 48.dp
private val MemoryBadgeHorizontalPadding = 12.dp
private val MemoryBadgeVerticalPadding = 4.dp

/** Expression length thresholds for stepping down the one-line typography scale. */
private const val ExpressionShortMaxChars = 12
private const val ExpressionMediumMaxChars = 24
private const val ExpressionLongMaxChars = 40

/**
 * Calculator screen (spec §6, §7, §12, §13): utility row (memory indicator,
 * history, settings), expression/result display, and the basic 4×5 keypad
 * plus the full-width `=` key. All state lives in [CalculatorViewModel].
 */
@Composable
fun CalculatorScreen(
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalculatorViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.result_copied)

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
    val onCopyResult: (String) -> Unit = { text ->
        clipboard.setText(AnnotatedString(text))
        if (state.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(ScreenPadding),
        ) {
            UtilityRow(
                memoryActive = state.memoryActive,
                onOpenHistory = onOpenHistory,
                onOpenSettings = onOpenSettings,
            )
            DisplayArea(
                state = state,
                onCopyResult = onCopyResult,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = DisplayVerticalPadding),
            )
            Keypad(
                decimalSeparator = state.format.decimalSeparator,
                onKey = clickKey,
                onEquals = onEquals,
                onClearLongPress = clearByLongPress,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(ScreenPadding),
        )
    }
}

@Composable
private fun UtilityRow(
    memoryActive: Boolean,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (memoryActive) {
            MemoryIndicator()
        }
        Box(modifier = Modifier.weight(1f))
        IconButton(onClick = onOpenHistory) {
            Icon(
                painter = painterResource(R.drawable.ic_history),
                contentDescription = stringResource(R.string.action_history),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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

@Composable
private fun MemoryIndicator(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.memory_indicator_desc)
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.full)
            .background(MaterialTheme.colorScheme.tertiaryContainer)
            .padding(
                horizontal = MemoryBadgeHorizontalPadding,
                vertical = MemoryBadgeVerticalPadding,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.memory_indicator),
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

@Composable
private fun DisplayArea(
    state: CalculatorUiState,
    onCopyResult: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val expression = CalculatorReducer.displayExpression(state)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(ExpressionResultSpacing),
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
        text = expression,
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
                text = resultText,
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
            text = preview,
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
    onKey: (InputAction) -> Unit,
    onEquals: () -> Unit,
    onClearLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(KeyGap),
    ) {
        KeyRow {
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
        KeyRow {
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
        KeyRow {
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
        KeyRow {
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
        KeyRow {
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
        KeyRow {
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

@Composable
private fun ColumnScope.KeyRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .heightIn(min = KeyMinHeight),
        horizontalArrangement = Arrangement.spacedBy(KeyGap),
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
private fun CalcKey(
    label: String,
    description: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = contentColor,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.clearAndSetSemantics {},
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
