package cz.meteostanice.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cz.meteostanice.app.data.FakeWeatherSource
import cz.meteostanice.app.data.WeatherRepository
import cz.meteostanice.app.domain.WindUnit
import cz.meteostanice.app.ui.MainScreen
import cz.meteostanice.app.ui.MainViewModel
import cz.meteostanice.app.ui.MeteostaniceTheme
import kotlinx.coroutines.launch
import java.time.Duration

private const val STATION_ID = "IBRNO343"
private const val STATION_NAME = "Slezak Hill"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Zatím ukázková data a pevné nastavení; zdroj ze stránky přijde v kroku 6,
        // interval a jednotka v Nastavení v kroku 5.
        val factory = viewModelFactory {
            initializer {
                MainViewModel(
                    repository = WeatherRepository(FakeWeatherSource(), STATION_ID),
                    stationId = STATION_ID,
                    stationName = STATION_NAME,
                    refreshInterval = Duration.ofMinutes(5),
                    windUnit = WindUnit.METERS_PER_SECOND,
                )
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
                val screen by vm.screen.collectAsState(initial = null)
                screen?.let { MainScreen(it, onRefresh = { scope.launch { vm.manualRefresh() } }) }
            }
        }
    }
}
