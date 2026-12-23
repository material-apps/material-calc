@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.materialapps.calc.ui.screens

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.materialapps.calc.R
import com.materialapps.calc.ui.ExpandedContentMaxWidth
import com.materialapps.calc.ui.components.SettingsCard
import com.materialapps.calc.ui.components.SettingsRow
import com.materialapps.calc.ui.components.SettingsSection

/** Layout constants (no inline dp at call sites). */
private val AboutPadding = 16.dp
private val AboutVerticalPadding = 12.dp
private val AboutSectionSpacing = 20.dp
private val AboutHeaderSpacing = 4.dp
private val AboutLogoSize = 72.dp
private val AboutMoreAppsIconSize = 48.dp
private val AboutExternalIconSize = 20.dp
private val AboutMoreAppsMinHeight = 56.dp
private val AboutMoreAppsHorizontalPadding = 16.dp
private val AboutMoreAppsVerticalPadding = 12.dp
private val AboutMoreAppsIconSpacing = 12.dp
private val AboutPrivacyTextSpacing = 8.dp

/**
 * About screen (STYLE.md §6): centered logo, name, tagline and version header, followed by
 * Privacy (policy dialog, source code, licenses), Support (issue tracker), More Material
 * Apps, Contact and the app license footer. External links open through the platform
 * browser; a missing handler is ignored so the screen never crashes.
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenLicenses: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = remember(context) { appVersion(context) }
    val sourceUrl = stringResource(R.string.about_url_source)
    val issuesUrl = stringResource(R.string.about_url_issues)
    val orgUrl = stringResource(R.string.about_url_org)
    val mailUrl = stringResource(R.string.about_url_mail)
    var showPrivacy by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.screen_about),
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
        // Wider windows keep the About column at a readable measure, centered.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = ExpandedContentMaxWidth)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AboutPadding, vertical = AboutVerticalPadding),
                verticalArrangement = Arrangement.spacedBy(AboutSectionSpacing),
            ) {
                AboutHeader(version = version)

            SettingsSection(title = stringResource(R.string.about_privacy_section)) {
                SettingsCard {
                    SettingsRow(
                        title = stringResource(R.string.about_privacy),
                        supporting = stringResource(R.string.about_privacy_desc),
                        onClick = { showPrivacy = true },
                    )
                }
                SettingsCard {
                    SettingsRow(
                        title = stringResource(R.string.about_source),
                        supporting = stringResource(R.string.about_source_desc),
                        trailing = { TrailingIcon(R.drawable.ic_open_in_new) },
                        onClick = { openUrl(uriHandler, sourceUrl) },
                    )
                }
                SettingsCard {
                    SettingsRow(
                        title = stringResource(R.string.about_licenses),
                        supporting = stringResource(R.string.about_licenses_desc),
                        trailing = { TrailingIcon(R.drawable.ic_chevron_right) },
                        onClick = onOpenLicenses,
                    )
                }
            }

            SettingsSection(title = stringResource(R.string.about_support)) {
                SettingsCard {
                    SettingsRow(
                        title = stringResource(R.string.about_support_issue),
                        supporting = stringResource(R.string.about_support_issue_desc),
                        trailing = { TrailingIcon(R.drawable.ic_open_in_new) },
                        onClick = { openUrl(uriHandler, issuesUrl) },
                    )
                }
            }

            MoreAppsCard(onClick = { openUrl(uriHandler, orgUrl) })

            SettingsSection(title = stringResource(R.string.about_contact)) {
                SettingsCard {
                    SettingsRow(
                        title = stringResource(R.string.contact_github),
                        supporting = stringResource(R.string.contact_github_desc),
                        trailing = { TrailingIcon(R.drawable.ic_open_in_new) },
                        onClick = { openUrl(uriHandler, sourceUrl) },
                    )
                }
                SettingsCard {
                    SettingsRow(
                        title = stringResource(R.string.contact_email),
                        supporting = stringResource(R.string.contact_email_address),
                        trailing = { TrailingIcon(R.drawable.ic_open_in_new) },
                        onClick = { openUrl(uriHandler, mailUrl) },
                    )
                }
            }

            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.about_app_license),
                    supporting = stringResource(R.string.license_gpl),
                )
            }

                Text(
                    text = stringResource(R.string.about_copyright),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = {
                Text(
                    text = stringResource(R.string.privacy_title),
                    modifier = Modifier.semantics { heading() },
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(AboutPrivacyTextSpacing),
                ) {
                    Text(
                        text = stringResource(R.string.privacy_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacy = false }) {
                    Text(text = stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun AboutHeader(version: String?) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AboutHeaderSpacing),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_material_apps),
            contentDescription = null,
            modifier = Modifier
                .size(AboutLogoSize)
                .clip(MaterialTheme.shapes.large),
        )
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(R.string.about_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (!version.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.about_version, version),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MoreAppsCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = AboutMoreAppsMinHeight)
                .padding(
                    horizontal = AboutMoreAppsHorizontalPadding,
                    vertical = AboutMoreAppsVerticalPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_material_apps),
                contentDescription = null,
                modifier = Modifier
                    .size(AboutMoreAppsIconSize)
                    .clip(MaterialTheme.shapes.medium),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = AboutMoreAppsIconSpacing),
            ) {
                Text(
                    text = stringResource(R.string.about_more_apps),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.about_more_apps_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_open_in_new),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(AboutExternalIconSize),
            )
        }
    }
}

@Composable
private fun TrailingIcon(
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
) {
    Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = if (iconRes == R.drawable.ic_open_in_new) {
            modifier.size(AboutExternalIconSize)
        } else {
            modifier
        },
    )
}

private fun openUrl(uriHandler: UriHandler, url: String) {
    runCatching { uriHandler.openUri(url) }
}

@Suppress("DEPRECATION")
private fun appVersion(context: Context): String? = runCatching {
    context.packageManager
        .getPackageInfo(context.packageName, 0)
        .versionName
}.getOrNull()
