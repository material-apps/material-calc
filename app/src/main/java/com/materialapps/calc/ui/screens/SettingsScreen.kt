package com.materialapps.calc.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.materialapps.calc.R

/** Temporary placeholder; replaced by the settings screen in S14. */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        title = stringResource(R.string.screen_settings),
        body = stringResource(R.string.settings_placeholder),
        onBack = onBack,
        modifier = modifier,
    )
}
