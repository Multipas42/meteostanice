package cz.meteostanice.app

import android.content.Context
import cz.meteostanice.app.data.update.GitHubUpdateChecker
import cz.meteostanice.app.data.update.compareVersions
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cz.meteostanice.app.data.FakeWeatherSource
import cz.meteostanice.app.data.WeatherRepository
import cz.meteostanice.app.data.WeatherSource
import cz.meteostanice.app.data.page.PublicPageSource
import cz.meteostanice.app.data.forecast.ForecastRepository
import cz.meteostanice.app.data.forecast.OpenMeteoForecastSource
import cz.meteostanice.app.domain.WindUnit
import cz.meteostanice.app.settings.SettingsRepository
import cz.meteostanice.app.settings.SourceType
import cz.meteostanice.app.ui.MainScreen
import cz.meteostanice.app.ui.MainViewModel
import cz.meteostanice.app.ui.MeteostaniceTheme
import cz.meteostanice.app.ui.SettingsActions
import cz.meteostanice.app.ui.SettingsScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Vždy nejnovější sestavení (GitHub Releases, tag „nejnovejsi“). */
private const val UPDATE_URL =
    "https://github.com/Multipas42/meteostanice/releases/download/nejnovejsi/meteostanice.apk"

private val updateChecker = GitHubUpdateChecker()

private val Context.settingsStore by preferencesDataStore(name = "settings")

private val publicPageSource by lazy { PublicPageSource() }

/** Jediné místo, kde se podle nastavení vybírá zdroj dat. */
private fun sourceFor(type: SourceType): WeatherSource = when (type) {
    SourceType.DEMO -> FakeWeatherSource()
    SourceType.PUBLIC_PAGE -> publicPageSource
    // API s klíčem přijde později.
    SourceType.API -> publicPageSource
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsRepository = SettingsRepository(applicationContext.settingsStore)
        val factory = viewModelFactory {
            initializer {
                lateinit var vm: MainViewModel
                val repo = WeatherRepository(
                    sourceProvider = { sourceFor(vm.settings.value.source) },
                    stationIdProvider = { vm.settings.value.stationId },
                )
                vm = MainViewModel(
                    settingsRepository, repo, ForecastRepository(OpenMeteoForecastSource()),
                    settingsRepository.settings,
                    checkLatest = {
                        compareVersions(updateChecker.latest(), BuildConfig.VERSION_CODE, BuildConfig.GIT_SHA)
                    },
                )
                vm
            }
        }
        setContent {
            MeteostaniceTheme {
                val vm: MainViewModel = viewModel(factory = factory)
                val lifecycleOwner = LocalLifecycleOwner.current
                LaunchedEffect(lifecycleOwner) {
                    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.autoRefresh() }
                }
                val scope = rememberCoroutineScope()
                var showSettings by remember { mutableStateOf(false) }
                if (showSettings) {
                    BackHandler { showSettings = false }
                    val settings by vm.settings.collectAsState()
                    SettingsScreen(settings, actionsFor(vm.settingsRepository, scope)) { showSettings = false }
                } else {
                    val screen by vm.screen.collectAsState(initial = null)
                    val updateStatus by vm.updateStatus.collectAsState()
                    screen?.let {
                        MainScreen(
                            it,
                            onRefresh = { scope.launch { vm.manualRefresh() } },
                            onOpenSettings = { showSettings = true },
                            updateStatus = updateStatus,
                            onUpdate = {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UPDATE_URL)))
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun actionsFor(repo: SettingsRepository, scope: CoroutineScope) = object : SettingsActions {
    override fun setSource(v: SourceType) { scope.launch { repo.setSource(v) } }
    override fun setRefreshMinutes(v: Int) { scope.launch { repo.setRefreshMinutes(v) } }
    override fun setWindUnit(v: WindUnit) { scope.launch { repo.setWindUnit(v) } }
    override fun setOfflineMinutes(v: Int) { scope.launch { repo.setOfflineMinutes(v) } }
    override fun setApiKey(v: String) { scope.launch { repo.setApiKey(v) } }
    override fun setStationId(v: String) { scope.launch { repo.setStationId(v) } }
    override fun setStationName(v: String) { scope.launch { repo.setStationName(v) } }
}
