package com.materialapps.calc

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.materialapps.calc.data.AppSettings
import com.materialapps.calc.data.SettingsMapper
import com.materialapps.calc.data.SharedPrefsStore
import com.materialapps.calc.state.CalculatorViewModel
import com.materialapps.calc.ui.nav.NavState
import com.materialapps.calc.ui.nav.Route
import com.materialapps.calc.ui.rememberWindowSize
import com.materialapps.calc.ui.screens.AboutScreen
import com.materialapps.calc.ui.screens.CalculatorScreen
import com.materialapps.calc.ui.screens.HistoryPane
import com.materialapps.calc.ui.screens.HistoryScreen
import com.materialapps.calc.ui.screens.LicensesScreen
import com.materialapps.calc.ui.screens.SettingsScreen

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        // Android 12L and older: apply the stored in-app language before the activity
        // inflates. Android 13+ applies the platform LocaleManager choice instead.
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val appContext = LocalContext.current.applicationContext
            val prefs = remember(appContext) { SharedPrefsStore(appContext) }
            var settings by remember(appContext) {
                mutableStateOf(SettingsMapper.read(prefs))
            }
            val calculatorViewModel: CalculatorViewModel = viewModel()
            val updateSettings: (AppSettings) -> Unit = { updated ->
                SettingsMapper.write(prefs, updated)
                settings = updated
                calculatorViewModel.reloadSettings()
            }
            val refreshSettings: () -> Unit = { settings = SettingsMapper.read(prefs) }
            val clearAns: () -> Unit = {
                calculatorViewModel.clearAns()
                refreshSettings()
            }
            MaterialCalcTheme(
                themeSeedArgb = settings.themeSeedArgb,
                dynamicColor = settings.dynamicColor,
                darkMode = settings.darkMode,
            ) {
                PreloadCalcFont()
                CalcApp(
                    settings = settings,
                    calculatorViewModel = calculatorViewModel,
                    onSettingsChange = updateSettings,
                    onRefreshSettings = refreshSettings,
                    onClearAns = clearAns,
                )
            }
        }
    }
}

/** Saves the navigation stack as its route names list for `rememberSaveable`. */
private val NavStateSaver = listSaver<NavState, String>(
    save = { it.toKeys() },
    restore = { NavState.fromKeys(it) },
)

private fun forwardContentTransform(): ContentTransform =
    (fadeIn(tween(420, easing = FastOutSlowInEasing)) +
        scaleIn(
            tween(420, easing = FastOutSlowInEasing),
            initialScale = 0.94f,
        )) togetherWith
        (fadeOut(tween(420, easing = FastOutSlowInEasing)) +
            scaleOut(
                tween(420, easing = FastOutSlowInEasing),
                targetScale = 0.98f,
            ))

private fun backContentTransform(): ContentTransform =
    (fadeIn(tween(360, easing = FastOutSlowInEasing)) +
        scaleIn(
            tween(360, easing = FastOutSlowInEasing),
            initialScale = 0.98f,
        )) togetherWith
        (fadeOut(tween(360, easing = FastOutSlowInEasing)) +
            scaleOut(
                tween(360, easing = FastOutSlowInEasing),
                targetScale = 0.94f,
            ))

@Composable
private fun CalcApp(
    settings: AppSettings,
    calculatorViewModel: CalculatorViewModel,
    onSettingsChange: (AppSettings) -> Unit,
    onRefreshSettings: () -> Unit,
    onClearAns: () -> Unit,
) {
    var nav by rememberSaveable(stateSaver = NavStateSaver) { mutableStateOf(NavState()) }
    val windowSize = rememberWindowSize()
    val expandedPanes = windowSize.isExpanded
    val goBackFrom: (Route) -> Unit = { from ->
        // Only pop when [from] is still on top so a double-tap during the exit
        // transition cannot pop the route below it as well.
        if (nav.current == from) nav = nav.back() ?: nav
    }

    // Expanded with Calculator at the root leaves canGoBack false, so the system
    // back gesture is not intercepted and exits the activity normally.
    BackHandler(enabled = nav.canGoBack) {
        nav = nav.back() ?: nav
    }

    LaunchedEffect(nav.current) {
        when (nav.current) {
            Route.Calculator -> calculatorViewModel.reloadSettings()
            Route.Settings -> onRefreshSettings()
            else -> Unit
        }
    }

    // The page color paints the root behind the fade+scale transitions, so the window
    // background cannot flash through while screens swap.
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        AnimatedContent(
            targetState = nav,
            transitionSpec = {
                if (targetState.stack.size > initialState.stack.size) {
                    forwardContentTransform()
                } else {
                    backContentTransform()
                }
            },
            label = "screen",
            modifier = Modifier.fillMaxSize(),
        ) { state ->
            when (state.current) {
                Route.Calculator -> if (expandedPanes) {
                    ExpandedPanes(
                        viewModel = calculatorViewModel,
                        onOpenSettings = { nav = nav.open(Route.Settings) },
                    )
                } else {
                    CalculatorScreen(
                        onOpenHistory = { nav = nav.open(Route.History) },
                        onOpenSettings = { nav = nav.open(Route.Settings) },
                        viewModel = calculatorViewModel,
                    )
                }
                Route.History -> HistoryScreen(
                    viewModel = calculatorViewModel,
                    onBack = { goBackFrom(Route.History) },
                    onEntrySelected = {
                        if (nav.current == Route.History) {
                            nav = nav.back() ?: nav.open(Route.Calculator)
                        }
                    },
                )
                Route.Settings -> {
                    val calcState by calculatorViewModel.uiState.collectAsStateWithLifecycle()
                    SettingsScreen(
                        settings = settings,
                        onSettingsChange = onSettingsChange,
                        history = calcState.history,
                        onImportHistory = { calculatorViewModel.historyImport(it) },
                        onClearAns = onClearAns,
                        onOpenAbout = { nav = nav.open(Route.About) },
                        onBack = { goBackFrom(Route.Settings) },
                    )
                }
                Route.About -> AboutScreen(
                    onBack = { goBackFrom(Route.About) },
                    onOpenLicenses = { nav = nav.open(Route.Licenses) },
                )
                Route.Licenses -> LicensesScreen(onBack = { goBackFrom(Route.Licenses) })
            }
        }
    }
}

/**
 * Expanded-window layout (STYLE.md §7, spec §12): calculator pane beside a
 * persistent history pane. The calculator hides its history button because
 * the pane is always visible; selecting an entry inserts it into the
 * calculator and stays on the panes. Settings and the other routes still
 * push full-screen routes over them through the normal nav stack.
 */
@Composable
private fun ExpandedPanes(
    viewModel: CalculatorViewModel,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxSize()) {
        CalculatorScreen(
            onOpenHistory = {},
            onOpenSettings = onOpenSettings,
            showHistoryAction = false,
            viewModel = viewModel,
            modifier = Modifier.weight(1f),
        )
        VerticalDivider()
        HistoryPane(
            viewModel = viewModel,
            onEntrySelected = {},
            modifier = Modifier.weight(1f),
        )
    }
}
