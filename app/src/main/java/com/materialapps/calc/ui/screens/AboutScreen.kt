package com.materialapps.calc.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.materialapps.calc.R

/** Temporary placeholder; replaced by the about screen in S15. */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        title = stringResource(R.string.screen_about),
        body = stringResource(R.string.about_placeholder),
        onBack = onBack,
        modifier = modifier,
    )
}
