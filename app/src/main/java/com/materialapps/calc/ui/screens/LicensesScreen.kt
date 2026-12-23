package com.materialapps.calc.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.materialapps.calc.R

/** Temporary placeholder; replaced by the licenses viewer in S15. */
@Composable
fun LicensesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        title = stringResource(R.string.screen_licenses),
        body = stringResource(R.string.licenses_placeholder),
        onBack = onBack,
        modifier = modifier,
    )
}
