@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.materialapps.calc.ui.screens

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.materialapps.calc.AppLocale
import com.materialapps.calc.R
import com.materialapps.calc.data.AppSettings
import com.materialapps.calc.data.BackupParseResult
import com.materialapps.calc.data.DarkMode
import com.materialapps.calc.data.DecimalSeparatorSetting
import com.materialapps.calc.data.HistoryBackup
import com.materialapps.calc.data.HistoryEntry
import com.materialapps.calc.engine.AngleUnit
import com.materialapps.calc.ui.ExpandedContentMaxWidth
import com.materialapps.calc.ui.components.ChoiceSheet
import com.materialapps.calc.ui.components.SeedSwatch
import com.materialapps.calc.ui.components.SettingsCard
import com.materialapps.calc.ui.components.SettingsCardPosition
import com.materialapps.calc.ui.components.SettingsRow
import com.materialapps.calc.ui.components.SettingsSection
import com.materialapps.calc.ui.components.SettingsSwitchRow
import com.materialapps.calc.ui.components.ThemePresetSheet
import com.materialapps.calc.ui.components.presetLabelRes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Layout constants (no inline dp at call sites). */
private val ScreenPadding = 16.dp
private val ScreenVerticalPadding = 12.dp
private val SectionSpacing = 24.dp
private val ThemeColorSwatchSize = 24.dp

private const val DialogDarkMode = "dark_mode"
private const val DialogAngleUnit = "angle_unit"
private const val DialogDecimalSeparator = "decimal_separator"
private const val DialogLanguage = "language"

/** MIME types offered by the import picker; octet-stream covers generic `.json` providers. */
private val ImportMimeTypes = arrayOf(
    "application/json",
    "text/plain",
    "application/octet-stream",
)

/** Number of saved string fields per entry in [PendingImportSaver]. */
private const val PendingImportFields = 4

/** Character budget for saved pending-import state, kept well under the Binder transaction limit. */
private const val PendingImportMaxChars = 100_000

/**
 * Saves the pending import confirmation as a flat list of strings (four fields per
 * entry: expression, display result, raw value, timestamp) so an open confirmation
 * survives rotation and process death without depending on a Parcelable. Payloads
 * above [PendingImportMaxChars] save an empty list, which restores as `null` so an
 * oversized dialog simply drops after recreation instead of risking
 * `TransactionTooLargeException`.
 */
private val PendingImportSaver = listSaver<List<HistoryEntry>?, String>(
    save = { entries ->
        val flat = entries?.flatMap { entry ->
            listOf(
                entry.expression,
                entry.displayResult,
                entry.rawValue,
                entry.timestamp.toString(),
            )
        }.orEmpty()
        if (flat.sumOf { it.length } > PendingImportMaxChars) emptyList() else flat
    },
    restore = { flat ->
        if (flat.isEmpty() || flat.size % PendingImportFields != 0) {
            null
        } else {
            val entries = flat.chunked(PendingImportFields).mapNotNull { fields ->
                val timestamp = fields[3].toLongOrNull() ?: return@mapNotNull null
                HistoryEntry(fields[0], fields[1], fields[2], timestamp)
            }
            if (entries.isEmpty()) null else entries
        }
    },
)

/**
 * Settings screen (spec §8–§11): Appearance (dynamic color, 22 seed presets, dark theme),
 * Calculator (scientific default, angle unit, decimal separator, grouping, haptics),
 * Language (system + 20 locales), Data (history export/import via SAF, Clear ANS), and the
 * About entry. All settings live in the single [AppSettings] state owned by the root and
 * are persisted through [onSettingsChange].
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    history: List<HistoryEntry>,
    onImportHistory: (List<HistoryEntry>) -> Unit,
    onClearAns: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    var showThemeSheet by rememberSaveable { mutableStateOf(false) }
    var pendingImport by rememberSaveable(stateSaver = PendingImportSaver) {
        mutableStateOf<List<HistoryEntry>?>(null)
    }

    val dynamicColorAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val exportDone = stringResource(R.string.export_done)
    val exportFailed = stringResource(R.string.export_failed)
    val importDone = stringResource(R.string.import_done)
    val importFailed = stringResource(R.string.import_failed)
    val importInvalid = stringResource(R.string.import_invalid)
    val importUnsupported = stringResource(R.string.import_unsupported)
    val ansCleared = stringResource(R.string.ans_cleared)
    val backupFileName = stringResource(R.string.history_backup_file_name)

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = HistoryBackup.export(history)
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("No output stream")
                    }.isSuccess
                }
                snackbarHostState.showSnackbar(if (ok) exportDone else exportFailed)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                // Read, size-cap, and parse the whole document off the main thread.
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: error("No input stream")
                        val text = stream.use { HistoryBackup.readText(it) }
                            ?: error("Backup exceeds ${HistoryBackup.MAX_BYTES} bytes")
                        HistoryBackup.parse(text)
                    }.getOrNull()
                }
                when (result) {
                    null -> snackbarHostState.showSnackbar(importFailed)
                    is BackupParseResult.Success -> pendingImport = result.entries
                    BackupParseResult.UnsupportedVersion ->
                        snackbarHostState.showSnackbar(importUnsupported)
                    BackupParseResult.Invalid ->
                        snackbarHostState.showSnackbar(importInvalid)
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.screen_settings),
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
        // Wider windows keep the settings column at a readable measure, centered.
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
                    .padding(horizontal = ScreenPadding, vertical = ScreenVerticalPadding),
                verticalArrangement = Arrangement.spacedBy(SectionSpacing),
            ) {
            SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
                SettingsCard(position = SettingsCardPosition.Top) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.setting_dynamic_color),
                        supporting = stringResource(
                            if (dynamicColorAvailable) {
                                R.string.setting_dynamic_color_desc
                            } else {
                                R.string.setting_dynamic_color_unavailable
                            },
                        ),
                        checked = settings.dynamicColor,
                        enabled = dynamicColorAvailable,
                        onCheckedChange = { enabled ->
                            onSettingsChange(settings.copy(dynamicColor = enabled))
                        },
                    )
                }
                val themeColorEnabled = !dynamicColorAvailable || !settings.dynamicColor
                SettingsCard(position = SettingsCardPosition.Middle) {
                    SettingsRow(
                        title = stringResource(R.string.setting_theme_color),
                        supporting = stringResource(
                            if (themeColorEnabled) {
                                R.string.setting_theme_color_desc
                            } else {
                                R.string.setting_theme_color_disabled
                            },
                        ),
                        value = stringResource(presetLabelRes(settings.themeSeedArgb)),
                        enabled = themeColorEnabled,
                        onClick = { showThemeSheet = true },
                        trailing = {
                            SeedSwatch(
                                color = Color(settings.themeSeedArgb),
                                size = ThemeColorSwatchSize,
                            )
                        },
                    )
                }
                SettingsCard(position = SettingsCardPosition.Bottom) {
                    SettingsRow(
                        title = stringResource(R.string.setting_dark_mode),
                        value = stringResource(darkModeLabelRes(settings.darkMode)),
                        onClick = { dialog = DialogDarkMode },
                    )
                }
            }

            SettingsSection(title = stringResource(R.string.settings_section_calculator)) {
                SettingsCard(position = SettingsCardPosition.Top) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.setting_scientific_default),
                        checked = settings.scientificDefault,
                        onCheckedChange = { onSettingsChange(settings.copy(scientificDefault = it)) },
                    )
                }
                SettingsCard(position = SettingsCardPosition.Middle) {
                    SettingsRow(
                        title = stringResource(R.string.setting_angle_unit),
                        value = stringResource(
                            if (settings.angleUnit == AngleUnit.DEG) {
                                R.string.angle_deg
                            } else {
                                R.string.angle_rad
                            },
                        ),
                        onClick = { dialog = DialogAngleUnit },
                    )
                }
                SettingsCard(position = SettingsCardPosition.Middle) {
                    SettingsRow(
                        title = stringResource(R.string.setting_decimal_separator),
                        value = stringResource(decimalLabelRes(settings.decimalSeparator)),
                        onClick = { dialog = DialogDecimalSeparator },
                    )
                }
                SettingsCard(position = SettingsCardPosition.Middle) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.setting_grouping),
                        checked = settings.grouping,
                        onCheckedChange = { onSettingsChange(settings.copy(grouping = it)) },
                    )
                }
                SettingsCard(position = SettingsCardPosition.Bottom) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.setting_haptics),
                        checked = settings.haptics,
                        onCheckedChange = { onSettingsChange(settings.copy(haptics = it)) },
                    )
                }
            }

            SettingsSection(title = stringResource(R.string.settings_section_language)) {
                SettingsCard {
                    SettingsRow(
                        title = stringResource(R.string.setting_language),
                        value = stringResource(
                            languageLabelRes(AppLocale.normalizeStored(settings.appLocale)),
                        ),
                        onClick = { dialog = DialogLanguage },
                    )
                }
            }

            SettingsSection(title = stringResource(R.string.settings_section_data)) {
                SettingsCard(position = SettingsCardPosition.Top) {
                    SettingsRow(
                        title = stringResource(R.string.setting_export_history),
                        enabled = history.isNotEmpty(),
                        onClick = { exportLauncher.launch(backupFileName) },
                    )
                }
                SettingsCard(position = SettingsCardPosition.Middle) {
                    SettingsRow(
                        title = stringResource(R.string.setting_import_history),
                        onClick = { importLauncher.launch(ImportMimeTypes) },
                    )
                }
                SettingsCard(position = SettingsCardPosition.Bottom) {
                    SettingsRow(
                        title = stringResource(R.string.setting_clear_ans),
                        enabled = settings.ansValue.isNotEmpty(),
                        onClick = {
                            onClearAns()
                            scope.launch { snackbarHostState.showSnackbar(ansCleared) }
                        },
                    )
                }
            }

                SettingsSection(title = stringResource(R.string.settings_section_about)) {
                    SettingsCard {
                        SettingsRow(
                            title = stringResource(R.string.setting_about),
                            onClick = onOpenAbout,
                        )
                    }
                }
            }
        }
    }

    when (dialog) {
        DialogDarkMode -> ChoiceSheet(
            title = stringResource(R.string.setting_dark_mode),
            options = listOf(
                stringResource(R.string.dark_system) to DarkMode.SYSTEM,
                stringResource(R.string.dark_light) to DarkMode.LIGHT,
                stringResource(R.string.dark_dark) to DarkMode.DARK,
            ),
            selected = settings.darkMode,
            onDismiss = { dialog = null },
            onSelect = { mode ->
                onSettingsChange(settings.copy(darkMode = mode))
                dialog = null
            },
        )

        DialogAngleUnit -> ChoiceSheet(
            title = stringResource(R.string.setting_angle_unit),
            options = listOf(
                stringResource(R.string.angle_deg) to AngleUnit.DEG,
                stringResource(R.string.angle_rad) to AngleUnit.RAD,
            ),
            selected = settings.angleUnit,
            onDismiss = { dialog = null },
            onSelect = { unit ->
                onSettingsChange(settings.copy(angleUnit = unit))
                dialog = null
            },
        )

        DialogDecimalSeparator -> ChoiceSheet(
            title = stringResource(R.string.setting_decimal_separator),
            options = listOf(
                stringResource(R.string.decimal_auto) to DecimalSeparatorSetting.AUTO,
                stringResource(R.string.decimal_point) to DecimalSeparatorSetting.POINT,
                stringResource(R.string.decimal_comma) to DecimalSeparatorSetting.COMMA,
            ),
            selected = settings.decimalSeparator,
            onDismiss = { dialog = null },
            onSelect = { separator ->
                onSettingsChange(settings.copy(decimalSeparator = separator))
                dialog = null
            },
        )

        DialogLanguage -> ChoiceSheet(
            title = stringResource(R.string.setting_language),
            options = LanguageOptions.map { stringResource(it.nameRes) to it.tag },
            selected = AppLocale.normalizeStored(settings.appLocale),
            onDismiss = { dialog = null },
            onSelect = { tag ->
                dialog = null
                val clean = AppLocale.normalizeStored(tag)
                AppLocale.select(context, clean)
                onSettingsChange(settings.copy(appLocale = clean))
                // Android 13+ recreates the activity itself when LocaleManager changes.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    activity?.recreate()
                }
            },
        )
    }

    if (showThemeSheet) {
        ThemePresetSheet(
            title = stringResource(R.string.setting_theme_color),
            subtitle = stringResource(R.string.setting_theme_color_desc),
            selectedSeed = settings.themeSeedArgb,
            onSelect = { index, seed ->
                onSettingsChange(
                    settings.copy(
                        themeSeedArgb = seed,
                        themePreset = index,
                        dynamicColor = false,
                    ),
                )
                showThemeSheet = false
            },
            onDismiss = { showThemeSheet = false },
        )
    }

    pendingImport?.let { entries ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = {
                Text(
                    text = stringResource(R.string.import_confirm_title),
                    modifier = Modifier.semantics { heading() },
                )
            },
            text = {
                Text(
                    text = pluralStringResource(
                        R.plurals.import_confirm_message,
                        entries.size,
                        entries.size,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingImport = null
                        onImportHistory(entries)
                        scope.launch { snackbarHostState.showSnackbar(importDone) }
                    },
                ) {
                    Text(text = stringResource(R.string.import_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@StringRes
private fun darkModeLabelRes(mode: DarkMode): Int = when (mode) {
    DarkMode.SYSTEM -> R.string.dark_system
    DarkMode.LIGHT -> R.string.dark_light
    DarkMode.DARK -> R.string.dark_dark
}

@StringRes
private fun decimalLabelRes(value: DecimalSeparatorSetting): Int = when (value) {
    DecimalSeparatorSetting.AUTO -> R.string.decimal_auto
    DecimalSeparatorSetting.POINT -> R.string.decimal_point
    DecimalSeparatorSetting.COMMA -> R.string.decimal_comma
}

private data class LanguageOption(val tag: String, @StringRes val nameRes: Int)

/**
 * Picker order matches DESIGN.md Localization and [AppLocale.SUPPORTED_TAGS]:
 * system default first, then English, then the remaining languages alphabetically
 * by English language name. Language names stay in their own language.
 */
private val LanguageOptions = listOf(
    LanguageOption(AppLocale.SYSTEM_TAG, R.string.language_system),
    LanguageOption("en", R.string.language_option_en),
    LanguageOption("ar", R.string.language_option_ar),
    LanguageOption("bn", R.string.language_option_bn),
    LanguageOption("zh-CN", R.string.language_option_zh_cn),
    LanguageOption("zh-TW", R.string.language_option_zh_tw),
    LanguageOption("nl", R.string.language_option_nl),
    LanguageOption("fr", R.string.language_option_fr),
    LanguageOption("de", R.string.language_option_de),
    LanguageOption("hi", R.string.language_option_hi),
    LanguageOption("id", R.string.language_option_id),
    LanguageOption("it", R.string.language_option_it),
    LanguageOption("ja", R.string.language_option_ja),
    LanguageOption("ko", R.string.language_option_ko),
    LanguageOption("pl", R.string.language_option_pl),
    LanguageOption("pt", R.string.language_option_pt),
    LanguageOption("ru", R.string.language_option_ru),
    LanguageOption("es", R.string.language_option_es),
    LanguageOption("tr", R.string.language_option_tr),
    LanguageOption("ur", R.string.language_option_ur),
    LanguageOption("vi", R.string.language_option_vi),
)

@StringRes
private fun languageLabelRes(tag: String): Int =
    LanguageOptions.firstOrNull { it.tag == tag }?.nameRes ?: R.string.language_option_en
