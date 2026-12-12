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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.meteostanice.app.data.radar.RadarRepository
import cz.meteostanice.app.data.history.CollectWorker
import cz.meteostanice.app.data.history.HistoryOrigin
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import cz.meteostanice.app.ui.RadarScreen
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cz.meteostanice.app.data.FakeWeatherSource
import cz.meteostanice.app.data.WeatherRepository
import cz.meteostanice.app.data.WeatherSource
import cz.meteostanice.app.data.forecast.ForecastRepository
import cz.meteostanice.app.data.forecast.OpenMeteoForecastSource
import cz.meteostanice.app.domain.WindUnit
import cz.meteostanice.app.settings.AppSettings
import cz.meteostanice.app.settings.SettingsRepository
import cz.meteostanice.app.settings.SourceType
import cz.meteostanice.app.ui.MainScreen
import cz.meteostanice.app.ui.MainViewModel
import cz.meteostanice.app.ui.MeteostaniceTheme
import cz.meteostanice.app.ui.SettingsActions
import cz.meteostanice.app.ui.SettingsScreen
import cz.meteostanice.app.ui.TabletScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Vždy nejnovější sestavení (GitHub Releases; telefon „nejnovejsi“, tablet „tablet“). */
private const val UPDATE_URL =
    "https://github.com/Multipas42/meteostanice/releases/download/" +
        BuildConfig.RELEASE_TAG + "/" + BuildConfig.APK_NAME

private val updateChecker = GitHubUpdateChecker()

/** Tabletová aplikace (Android 7, na výšku): všechny stanice najednou. */
private val IS_TABLET = BuildConfig.FLAVOR == "tablet"
private const val TABLET_STATIONS = 4
/** Aplikace „Meteor - Aladin“ od Androworks (ID podle odkazu do Google Play). */
private const val ALADIN_APP = "org.androworks.meteorgram"
/** Web místo aplikace: ČHMÚ. */
private const val FORECAST_WEB = "https://www.chmi.cz/"
/** Po jak dlouhé době bez dotyku se tablet ztlumí. */
private const val DIM_AFTER_MS = 60_000L


/** Jediné místo, kde se podle nastavení vybírá zdroj dat. */
private fun sourceFor(type: SourceType): WeatherSource = when (type) {
    SourceType.DEMO -> FakeWeatherSource()
    SourceType.PUBLIC_PAGE -> publicPageSource
    // API s klíčem přijde později.
    SourceType.API -> publicPageSource
}

class MainActivity : ComponentActivity() {
    // ---- Stolní režim (jen tablet) ----
    /** Jas ztlumené obrazovky 0–1 (z nastavení). */
    @Volatile private var dimLevel = AppSettings.DEFAULT_DIM_PERCENT / 100f
    private var lastTouch = android.os.SystemClock.uptimeMillis()
    private var dimmed = false
    /** Ťuknutí, které jen rozsvítilo: celé gesto se dál nepředává. */
    private var swallowGesture = false
    private val dimHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val dimCheck = object : Runnable {
        override fun run() {
            if (!dimmed && android.os.SystemClock.uptimeMillis() - lastTouch >= DIM_AFTER_MS) setDimmed(true)
            dimHandler.postDelayed(this, 2_000)
        }
    }

    private fun setDimmed(on: Boolean) {
        dimmed = on
        window.attributes = window.attributes.apply {
            screenBrightness = if (on) dimLevel else android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
    }

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (IS_TABLET) {
            lastTouch = android.os.SystemClock.uptimeMillis()
            if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN && dimmed) {
                setDimmed(false)
                swallowGesture = true
            }
            if (swallowGesture) {
                if (ev.actionMasked == android.view.MotionEvent.ACTION_UP ||
                    ev.actionMasked == android.view.MotionEvent.ACTION_CANCEL
                ) swallowGesture = false
                return true
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() {
        super.onResume()
        if (IS_TABLET) {
            lastTouch = android.os.SystemClock.uptimeMillis()
            setDimmed(false)
            dimHandler.post(dimCheck)
        }
    }

    override fun onPause() {
        dimHandler.removeCallbacks(dimCheck)
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Tablet na stole: displej nezhasíná, místo toho se ztlumí (přání Radka).
        if (IS_TABLET) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window.decorView.keepScreenOn = true
        }
        val settingsRepository = SettingsRepository(applicationContext.settingsStore)
        val radar = RadarRepository(cacheDir)
        val history = historyStore()
        CollectWorker.schedule(applicationContext)
        if (IS_TABLET) {
            lifecycleScope.launch {
                settingsRepository.settings.collect { s ->
                    dimLevel = s.dimPercent / 100f
                    if (dimmed) setDimmed(true) // nový jas hned platí
                }
            }
        }
        // Model pro jednu stanici; index = pevná stanice (tablet), null = vybraná (telefon).
        fun factoryFor(index: Int?) = viewModelFactory {
            initializer {
                lateinit var vm: MainViewModel
                val repo = WeatherRepository(
                    sourceProvider = { sourceFor(vm.settings.value.source) },
                    stationIdProvider = { vm.stationId() },
                )
                vm = MainViewModel(
                    settingsRepository, repo, ForecastRepository(OpenMeteoForecastSource()),
                    settingsRepository.settings,
                    record = { o ->
                        lifecycleScope.launch(Dispatchers.IO) { history.append(o, HistoryOrigin.APP) }
                    },
                    // kontrola verze jen jednou (telefon / první stanice tabletu)
                    checkLatest = if ((index ?: 0) != 0) null else {
                        { compareVersions(updateChecker.latest(), BuildConfig.VERSION_CODE, BuildConfig.GIT_SHA) }
                    },
                    stationIndex = index,
                )
                vm
            }
        }
        setContent {
            MeteostaniceTheme {
                val vm: MainViewModel = viewModel(factory = factoryFor(if (IS_TABLET) 0 else null))
                // Tablet: další stanice (2.–4.) mají vlastní modely, obnovují se samy.
                val others: List<MainViewModel> = if (IS_TABLET) {
                    (1 until TABLET_STATIONS).map { i -> viewModel(key = "stanice$i", factory = factoryFor(i)) }
                } else emptyList()
                val tabletVms = listOf(vm) + others
                val stationCount by remember { vm.settings.map { it.stations.size } }.collectAsState(initial = 1)
                val lifecycleOwner = LocalLifecycleOwner.current
                LaunchedEffect(lifecycleOwner) {
                    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.autoRefresh() }
                }
                others.forEachIndexed { k, m ->
                    val active = k + 1 < stationCount
                    LaunchedEffect(lifecycleOwner, active) {
                        if (active) lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { m.autoRefresh() }
                    }
                }
                val scope = rememberCoroutineScope()
                // Režim pro náhledovou stránku (snímky z emulátoru v GitHubu):
                // --ei stanice N vybere stanici, --es stranka radar|nastaveni otevře stránku.
                val shotPage = remember { intent?.getStringExtra("stranka") }
                val shotStation = remember { intent?.getIntExtra("stanice", -1) ?: -1 }
                LaunchedEffect(shotStation) {
                    if (shotStation >= 0) vm.settingsRepository.selectStation(shotStation)
                }
                var showSettings by remember { mutableStateOf(shotPage == "nastaveni") }
                if (showSettings) {
                    BackHandler { showSettings = false }
                    val settings by vm.settings.collectAsState()
                    var historyInfo by remember { mutableStateOf("") }
                    LaunchedEffect(Unit) {
                        historyInfo = withContext(Dispatchers.IO) { describeHistory(history.summary()) }
                    }
                    SettingsScreen(
                        settings, actionsFor(vm.settingsRepository, scope),
                        historyInfo = historyInfo,
                        onExportHistory = { exportHistory(history.file) },
                        onShareApp = { shareApp() },
                    ) { showSettings = false }
                } else {
                    val screen by vm.screen.collectAsState(initial = null)
                    val updateStatus by vm.updateStatus.collectAsState()
                    val settingsNow by vm.settings.collectAsState()
                    val radarState by radar.state.collectAsState()
                    // Stránky: 0 = počasí, 1 = radar (přejetím doleva).
                    val pager = rememberPagerState(initialPage = if (shotPage == "radar") 1 else 0, pageCount = { 2 })
                    LaunchedEffect(pager.currentPage, lifecycleOwner) {
                        if (pager.currentPage == 1) {
                            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                                while (true) {
                                    radar.refreshIfDue()
                                    delay(60_000)
                                }
                            }
                        }
                    }
                    Box(Modifier.fillMaxSize()) {
                        // Na radaru gesta patří mapě; zpět tlačítkem „‹ Počasí“.
                        HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = pager.currentPage == 0) { page ->
                            if (page == 0 && IS_TABLET) {
                                val shown = tabletVms.take(stationCount.coerceIn(1, TABLET_STATIONS))
                                val states = shown.map { m -> m.screen.collectAsState(initial = null).value }
                                if (states.all { it != null }) {
                                    TabletScreen(
                                        stations = states.filterNotNull(),
                                        onRefresh = { shown.forEach { m -> scope.launch { m.manualRefresh() } } },
                                        onOpenSettings = { showSettings = true },
                                        onOpenStation = { i ->
                                            val id = shown[i].stationId()
                                            startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.wunderground.com/dashboard/pws/$id")),
                                            )
                                        },
                                        onUpdate = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UPDATE_URL))) },
                                        updateStatus = updateStatus,
                                        onOpenForecast = { openForecast() },
                                    )
                                }
                            } else if (page == 0) {
                                screen?.let {
                                    MainScreen(
                                        it,
                                        onRefresh = { scope.launch { vm.manualRefresh() } },
                                        onOpenSettings = { showSettings = true },
                                        updateStatus = updateStatus,
                                        onUpdate = {
                                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UPDATE_URL)))
                                        },
                                        stationLabels = settingsNow.stations.map { s -> s.label },
                                        selectedStation = settingsNow.selected,
                                        onSelectStation = { i -> scope.launch { vm.settingsRepository.selectStation(i) } },
                                        onOpenForecast = { openForecast() },
                                        onOpenStation = {
                                            val id = vm.settings.value.stationId
                                            startActivity(
                                                Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse("https://www.wunderground.com/dashboard/pws/$id"),
                                                ),
                                            )
                                        },
                                    )
                                }
                            } else {
                                val obs = vm.observation()
                                RadarScreen(
                                    radarState,
                                    lat = obs?.latitude ?: MainViewModel.DEFAULT_LAT,
                                    lon = obs?.longitude ?: MainViewModel.DEFAULT_LON,
                                    onLoadAnimation = { radar.loadAnimation() },
                                    onBack = { scope.launch { pager.animateScrollToPage(0) } },
                                )
                            }
                        }
                        PageDots(pager.currentPage, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
                    }
                }
            }
        }
    }
}

/**
 * Klepnutí na předpověď: v telefonu Radkova aplikace Meteor - Aladin (Androworks),
 * v tabletu (nebo když aplikace není) webová stránka ČHMÚ.
 */
private fun ComponentActivity.openForecast() {
    if (!IS_TABLET) {
        packageManager.getLaunchIntentForPackage(ALADIN_APP)?.let { launch ->
            if (runCatching { startActivity(launch) }.isSuccess) return
        }
    }
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FORECAST_WEB))) }
}

/** Text do nastavení: kolik měření je uloženo a od kdy. */
private fun describeHistory(summary: Pair<Int, java.time.Instant?>): String {
    val (count, first) = summary
    if (count == 0 || first == null) return "Zatím nic uloženo. Sbírá se každých 15 minut."
    val since = java.time.format.DateTimeFormatter.ofPattern("d. M. yyyy H:mm")
        .format(first.atZone(java.time.ZoneId.systemDefault()))
    return "Uloženo $count měření od $since."
}

/** Dvě tečky dole: která stránka je vidět. */
@Composable
private fun PageDots(current: Int, modifier: Modifier = Modifier) {
    Row(modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(2) { i ->
            Box(
                Modifier
                    .size(7.dp)
                    .background(
                        if (i == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape,
                    ),
            )
        }
    }
}

/** Nabídne soubor historie ke sdílení (e-mail, Disk, …). */
private fun ComponentActivity.exportHistory(file: java.io.File) {
    if (!file.exists()) return
    val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.soubory", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Meteostanice – historie měření")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    startActivity(Intent.createChooser(send, "Exportovat historii"))
}

/** Systémová nabídka sdílení s odkazem na nejnovější APK. */
private fun ComponentActivity.shareApp() {
    val text = "Meteostanice Slezak Hill (IBRNO343) – aplikace pro Android:\n$UPDATE_URL\n\n" +
        "Po stažení otevři soubor a povol instalaci z neznámých zdrojů."
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Aplikace Meteostanice")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(send, "Sdílet aplikaci"))
}

private fun actionsFor(repo: SettingsRepository, scope: CoroutineScope) = object : SettingsActions {
    override fun setSource(v: SourceType) { scope.launch { repo.setSource(v) } }
    override fun setRefreshMinutes(v: Int) { scope.launch { repo.setRefreshMinutes(v) } }
    override fun setWindUnit(v: WindUnit) { scope.launch { repo.setWindUnit(v) } }
    override fun setOfflineMinutes(v: Int) { scope.launch { repo.setOfflineMinutes(v) } }
    override fun setApiKey(v: String) { scope.launch { repo.setApiKey(v) } }
    override fun setStations(v: List<cz.meteostanice.app.settings.Station>) { scope.launch { repo.setStations(v) } }
    override fun setDimPercent(v: Int) { scope.launch { repo.setDimPercent(v) } }
}
