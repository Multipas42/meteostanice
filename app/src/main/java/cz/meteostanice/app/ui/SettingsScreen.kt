package cz.meteostanice.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import cz.meteostanice.app.domain.WindUnit
import cz.meteostanice.app.settings.AppSettings
import cz.meteostanice.app.settings.SourceType
import kotlin.math.roundToInt

/** Co může obrazovka Nastavení změnit. */
interface SettingsActions {
    fun setSource(v: SourceType)
    fun setRefreshMinutes(v: Int)
    fun setWindUnit(v: WindUnit)
    fun setOfflineMinutes(v: Int)
    fun setApiKey(v: String)
    fun setStations(v: List<cz.meteostanice.app.settings.Station>)
    fun setDimPercent(v: Int) {}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    actions: SettingsActions,
    historyInfo: String = "",
    onExportHistory: () -> Unit = {},
    onShareApp: () -> Unit = {},
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nastavení") },
                navigationIcon = { TextButton(onClick = onBack) { Text("‹ Zpět") } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section("Zdroj dat") {
                SourceType.entries.forEach { type ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = settings.source == type,
                                enabled = type.available,
                                role = Role.RadioButton,
                                onClick = { actions.setSource(type) },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = settings.source == type, onClick = null, enabled = type.available)
                        Text(
                            type.label,
                            modifier = Modifier.padding(start = 8.dp),
                            color = if (type.available) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            HorizontalDivider()
            MinutesSlider(
                title = "Interval obnovy",
                value = settings.refreshMinutes,
                range = AppSettings.REFRESH_RANGE,
                hint = "Jak často se stahují data, když je aplikace otevřená.",
                onDone = actions::setRefreshMinutes,
            )
            HorizontalDivider()
            Section("Jednotka větru") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    WindUnit.entries.forEachIndexed { i, unit ->
                        SegmentedButton(
                            selected = settings.windUnit == unit,
                            onClick = { actions.setWindUnit(unit) },
                            shape = SegmentedButtonDefaults.itemShape(i, WindUnit.entries.size),
                        ) { Text(unit.label) }
                    }
                }
            }
            HorizontalDivider()
            MinutesSlider(
                title = "Stanice offline po",
                value = settings.offlineMinutes,
                range = AppSettings.OFFLINE_RANGE,
                hint = "Po kolika minutách bez nového měření se stanice označí jako offline.",
                onDone = actions::setOfflineMinutes,
            )
            // Jen tablet: stolní režim (displej nezhasíná, po minutě se ztlumí, ťuknutí rozsvítí)
            if (cz.meteostanice.app.BuildConfig.FLAVOR == "tablet") {
                HorizontalDivider()
                MinutesSlider(
                    title = "Ztlumený jas",
                    value = settings.dimPercent,
                    range = AppSettings.DIM_RANGE,
                    hint = "Displej nezhasíná. Po minutě bez dotyku se ztlumí na tento jas, " +
                        "ťuknutím se rozsvítí na minutu (první ťuknutí jen rozsvítí).",
                    onDone = actions::setDimPercent,
                    unit = "%",
                )
            }
            HorizontalDivider()
            Section("API klíč") {
                var visible by remember { mutableStateOf(false) }
                var key by remember { mutableStateOf(settings.apiKey) }
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it; actions.setApiKey(it) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("nevyplněno") },
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { visible = !visible }) { Text(if (visible) "Skrýt" else "Ukázat") }
                    },
                )
                Hint("Použije se až po přechodu na API s klíčem. Ukládá se jen v telefonu.")
            }
            HorizontalDivider()
            Section("Stanice") {
                // Úpravy se drží lokálně a uloží se tlačítkem (ať se data nestahují při každém písmenu).
                var list by remember(settings.stations) { mutableStateOf(settings.stations) }
                list.forEachIndexed { i, st ->
                    Text("${i + 1}. ${st.label.ifBlank { "Stanice" }}", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = st.label,
                            onValueChange = { v -> list = list.toMutableList().also { it[i] = st.copy(label = v) } },
                            label = { Text("Popisek") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = st.id,
                            onValueChange = { v -> list = list.toMutableList().also { it[i] = st.copy(id = v) } },
                            label = { Text("ID") },
                            modifier = Modifier.weight(1.2f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        )
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = st.name,
                            onValueChange = { v -> list = list.toMutableList().also { it[i] = st.copy(name = v) } },
                            label = { Text("Název (nepovinný)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        if (list.size > 1) {
                            TextButton(onClick = { list = list.toMutableList().also { it.removeAt(i) } }) { Text("Odebrat") }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (list.size < cz.meteostanice.app.settings.AppSettings.MAX_STATIONS) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = { list = list + cz.meteostanice.app.settings.Station("Chata ${list.size - 1}", "", "") },
                        ) { Text("Přidat stanici") }
                    }
                    Button(
                        onClick = { actions.setStations(list) },
                        enabled = list != settings.stations && list.all { it.id.isNotBlank() },
                    ) { Text("Uložit stanice") }
                }
                Hint("ID najdeš v adrese stránky stanice: wunderground.com/dashboard/pws/<ID>. Sbírá se historie ze všech stanic.")
            }
            Section("Historie měření") {
                Text(historyInfo, style = MaterialTheme.typography.bodyMedium)
                Hint(
                    "Aplikace ukládá každé stažené měření a na pozadí stahuje jednou za 15 minut. " +
                        "Aby ji Samsung neuspával, nastav v Nastavení telefonu → Aplikace → Meteostanice → Baterie „Neomezeno“.",
                )
                androidx.compose.material3.OutlinedButton(onClick = onExportHistory) { Text("Exportovat CSV") }
            }
            Section("Aplikace") {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(
                        "Verze ${cz.meteostanice.app.BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = onShareApp) { Text("Sdílet aplikaci") }
                }
                Hint("Pošle odkaz na stažení nejnovější verze (WhatsApp, SMS, e-mail…).")
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun Hint(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** Posuvník po celých minutách; uloží se až po puštění prstu. */
@Composable
private fun MinutesSlider(title: String, value: Int, range: IntRange, hint: String, onDone: (Int) -> Unit, unit: String = "min") {
    var current by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Section("$title: ${current.roundToInt()} $unit") {
        Slider(
            value = current,
            onValueChange = { current = it },
            onValueChangeFinished = { onDone(current.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = range.last - range.first - 1,
        )
        Hint(hint)
    }
}
