package com.materialapps.calc.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.materialapps.calc.R

/** Temporary placeholder; replaced by the history screen in S13. */
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        title = stringResource(R.string.screen_history),
        body = stringResource(R.string.history_placeholder),
        onBack = onBack,
        modifier = modifier,
    )
}
