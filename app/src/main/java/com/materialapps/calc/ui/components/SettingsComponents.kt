package com.materialapps.calc.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.materialapps.calc.none

/** Layout constants (no inline dp at call sites). */
private val SettingsCardCorner = 16.dp
private val SettingsCardGap = 4.dp
private val SettingsRowMinHeight = 56.dp
private val SettingsRowHorizontalPadding = 16.dp
private val SettingsRowVerticalPadding = 12.dp
private val SettingsTextSpacing = 2.dp
private val SettingsValueStartPadding = 12.dp
private val SettingsValueMaxWidth = 160.dp
private val SectionTitleStartPadding = 4.dp
private val SectionTitleBottomPadding = 8.dp

/** At or above this font scale, row values move under the title instead of crushing it. */
private const val LargeFontScaleThreshold = 1.5f

/** Where a card sits in a section stack, which decides which outer corners are rounded. */
enum class SettingsCardPosition { Single, Top, Middle, Bottom }

@Composable
fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(start = SectionTitleStartPadding, bottom = SectionTitleBottomPadding)
                .semantics { heading() },
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(SettingsCardGap),
            content = content,
        )
    }
}

/** Segmented settings card (STYLE.md §10): 16dp outer corners and 4dp gaps between rows. */
@Composable
fun SettingsCard(
    position: SettingsCardPosition = SettingsCardPosition.Single,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = when (position) {
        SettingsCardPosition.Single -> RoundedCornerShape(SettingsCardCorner)
        SettingsCardPosition.Top -> RoundedCornerShape(
            topStart = SettingsCardCorner,
            topEnd = SettingsCardCorner,
        )
        SettingsCardPosition.Middle -> MaterialTheme.shapes.none
        SettingsCardPosition.Bottom -> RoundedCornerShape(
            bottomStart = SettingsCardCorner,
            bottomEnd = SettingsCardCorner,
        )
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun SettingsSwitchRow(
    title: String,
    supporting: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .then(if (enabled) Modifier else Modifier.semantics { disabled() })
            .heightIn(min = SettingsRowMinHeight)
            .padding(
                horizontal = SettingsRowHorizontalPadding,
                vertical = SettingsRowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = SettingsTextSpacing),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            modifier = Modifier.padding(start = SettingsValueStartPadding),
        )
    }
}

@Composable
fun SettingsRow(
    title: String,
    supporting: String? = null,
    value: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val clickModifier = if (onClick != null && enabled) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    val stackValue = LocalDensity.current.fontScale >= LargeFontScaleThreshold
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(clickModifier)
            .then(if (enabled) Modifier else Modifier.semantics { disabled() })
            .heightIn(min = SettingsRowMinHeight)
            .padding(
                horizontal = SettingsRowHorizontalPadding,
                vertical = SettingsRowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = SettingsTextSpacing),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (value != null && stackValue) {
                SettingsValueText(
                    text = value,
                    maxLines = 2,
                    modifier = Modifier.padding(top = SettingsTextSpacing),
                )
            }
        }
        if (value != null && !stackValue) {
            SettingsValueText(
                text = value,
                maxLines = 1,
                modifier = Modifier
                    .padding(start = SettingsValueStartPadding)
                    .widthIn(max = SettingsValueMaxWidth),
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(SettingsValueStartPadding))
            trailing()
        }
    }
}

@Composable
private fun SettingsValueText(
    text: String,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}
