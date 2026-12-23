@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.materialapps.calc.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.materialapps.calc.R
import com.materialapps.calc.ui.ExpandedContentMaxWidth
import com.materialapps.calc.ui.components.SettingsCard
import com.materialapps.calc.ui.components.SettingsRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Layout constants (no inline dp at call sites). */
private val LicensesHorizontalPadding = 16.dp
private val LicensesVerticalPadding = 12.dp
private val LicensesRowSpacing = 4.dp
private val LicensesBodyPadding = 16.dp

private const val LicensesAssetDir = "licenses"

/**
 * Licenses screen (spec §1): lists the license documents bundled in `assets/licenses`
 * (sorted by file name) with localized titles, and opens each document in a scrollable
 * sub-view. System back pops a document back to the list; back on the list leaves the
 * screen. Missing or unreadable assets degrade gracefully.
 */
@Composable
fun LicensesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val files = remember(context) { licenseFiles(context) }

    BackHandler {
        if (selected != null) selected = null else onBack()
    }

    val current = selected
    if (current != null) {
        LicenseDetail(
            assetName = current,
            onBack = { selected = null },
            modifier = modifier,
        )
    } else {
        LicenseList(
            files = files,
            onBack = onBack,
            onSelect = { selected = it },
            modifier = modifier,
        )
    }
}

@Composable
private fun LicenseList(
    files: List<String>,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.screen_licenses),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.nav_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        // Wider windows keep the license list at a readable measure, centered.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (files.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(LicensesBodyPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.licenses_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = ExpandedContentMaxWidth)
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = LicensesHorizontalPadding, vertical = LicensesVerticalPadding),
                    verticalArrangement = Arrangement.spacedBy(LicensesRowSpacing),
                ) {
                    files.forEach { file ->
                        SettingsCard {
                            SettingsRow(
                                title = licenseDisplayTitle(file),
                                supporting = stringResource(R.string.license_view),
                                trailing = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_chevron_right),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                onClick = { onSelect(file) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LicenseDetail(
    assetName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val content by produceState<Pair<Boolean, String?>>(
        initialValue = false to null,
        assetName,
    ) {
        value = withContext(Dispatchers.IO) {
            true to runCatching {
                context.assets
                    .open("$LicensesAssetDir/$assetName")
                    .bufferedReader()
                    .use { it.readText() }
            }.getOrNull()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = licenseDisplayTitle(assetName),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.nav_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        // Wider windows keep the license text at a readable measure, centered.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val (loaded, text) = content
            when {
                !loaded -> Unit
                text == null -> Text(
                    text = stringResource(R.string.license_unavailable),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .widthIn(max = ExpandedContentMaxWidth)
                        .fillMaxWidth()
                        .padding(LicensesBodyPadding),
                )

                else -> Column(
                    modifier = Modifier
                        .widthIn(max = ExpandedContentMaxWidth)
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(LicensesBodyPadding),
                ) {
                    SelectionContainer {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun licenseDisplayTitle(fileName: String): String {
    val titleRes = licenseTitleRes(fileName)
    return if (titleRes != null) stringResource(titleRes) else licenseFallbackTitle(fileName)
}

@StringRes
private fun licenseTitleRes(fileName: String): Int? = when (licenseTitleKey(fileName)) {
    "apache" -> R.string.license_title_apache
    "cc_by" -> R.string.license_title_cc_by
    "gpl" -> R.string.license_title_gpl
    "mit" -> R.string.license_title_mit
    "ofl" -> R.string.license_title_ofl
    "third_party_notices" -> R.string.license_title_notices
    else -> null
}

/** Maps a bundled license asset file name to its localized title key, or null if unknown. */
internal fun licenseTitleKey(fileName: String): String? = when (fileName) {
    "Apache-2.0.txt" -> "apache"
    "CC-BY-4.0.txt" -> "cc_by"
    "GPL-3.0.txt" -> "gpl"
    "MIT.txt" -> "mit"
    "OFL-1.1.txt" -> "ofl"
    "THIRD-PARTY-NOTICES.txt" -> "third_party_notices"
    else -> null
}

/** Readable fallback title for an unknown license file: drops the extension and separators. */
internal fun licenseFallbackTitle(fileName: String): String =
    fileName
        .substringBeforeLast('.')
        .replace('-', ' ')
        .replace('_', ' ')

private fun licenseFiles(context: Context): List<String> = runCatching {
    context.assets.list(LicensesAssetDir)?.toList()
}.getOrNull()
    .orEmpty()
    .filter { it.isNotBlank() }
    .sorted()
