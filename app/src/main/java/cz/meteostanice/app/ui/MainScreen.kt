package cz.meteostanice.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.meteostanice.app.BuildConfig
import cz.meteostanice.app.domain.Commute
import cz.meteostanice.app.data.update.UpdateStatus
import cz.meteostanice.app.domain.BikeColor
import cz.meteostanice.app.domain.BikeIndicator
import cz.meteostanice.app.domain.BikeRing

private val OnlineGreen = Color(0xFF2E9E44)

/** „ W/m²“ s nezlomitelnou mezerou a spojovači kolem lomítka. */
private const val NO_BREAK_WM2 = "\u00A0W\u2060/\u2060m²"

/** Jemné odstíny dlaždic; v tmavém režimu tmavší varianty, aby šel číst text. */
@Composable
private fun toneColor(tone: TileTone): Color {
    val dark = isSystemInDarkTheme()
    return when (tone) {
        TileTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant
        TileTone.GREEN -> if (dark) Color(0xFF1E3A26) else Color(0xFFDFF3E3)
        TileTone.YELLOW -> if (dark) Color(0xFF433A14) else Color(0xFFFFF3C4)
        TileTone.RED -> if (dark) Color(0xFF4A1E1C) else Color(0xFFFADBD8)
        TileTone.PINK -> if (dark) Color(0xFF45202F) else Color(0xFFFBE0EA)
        TileTone.BLUE -> if (dark) Color(0xFF1C2F45) else Color(0xFFDCEBFA)
        TileTone.GREY -> if (dark) Color(0xFF44474C) else Color(0xFFD5D7DB)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    state: ScreenState,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onUpdate: () -> Unit = {},
    updateStatus: UpdateStatus = UpdateStatus.Unknown,
    onOpenStation: () -> Unit = {},
    stationLabels: List<String> = emptyList(),
    selectedStation: Int = 0,
    onSelectStation: (Int) -> Unit = {},
    onOpenForecast: () -> Unit = {},
) {
    Scaffold { padding ->
        PullToRefreshBox(
            isRefreshing = state.isLoading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Header(state, onOpenSettings, updateStatus, onUpdate, onOpenStation, stationLabels, selectedStation, onSelectStation)
                StationBody(state, onOpenForecast)
                Spacer(Modifier.height(8.dp))
                Footer(onUpdate, updateStatus)
            }
        }
    }
}

/** Obsah jedné stanice pod hlavičkou: teplota s předpovědí a všechny dlaždice (telefon i tablet). */
@Composable
internal fun StationBody(state: ScreenState, onOpenForecast: () -> Unit = {}) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.loadProblem?.let { LoadProblemBanner(it, state.loadReason, state.loadNext) }
        TemperatureAndForecast(state, onOpenForecast)
        WindTile(state)
        // Pořadí podle Radka: srážky + záření, vlhkost + rosný bod, UV + tlak.
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Srážky", state.precipRate, state.precipTotal, Modifier.weight(1f).fillMaxHeight(), state.rainTone)
            // Odhad oblačnosti je hlavní údaj, W/m² pod ním; bez odhadu jen W/m².
            val hasSky = state.solarCondition.isNotEmpty()
            Tile(
                "Sluneční záření",
                if (hasSky) state.solarCondition else state.solar,
                if (hasSky) {
                    listOf(state.solarPercent, state.solar).filter { it.isNotEmpty() }.joinToString(" · ")
                        .replace(" W/m²", NO_BREAK_WM2) // jednotka se nerozdělí na dva řádky
                } else null,
                Modifier.weight(1f).fillMaxHeight(),
                state.solarTone, icon = state.solarIcon, smallSub = true,
                valueSize = if (hasSky) 20 else 22,
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Vlhkost", state.humidity, null, Modifier.weight(1f).fillMaxHeight())
            Tile("Rosný bod", state.dewPoint, null, Modifier.weight(1f).fillMaxHeight())
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("UV index", state.uvIndex, state.uvLevel, Modifier.weight(1f).fillMaxHeight())
            Tile("Tlak", state.pressure, null, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Header(
    state: ScreenState,
    onOpenSettings: () -> Unit,
    updateStatus: UpdateStatus = UpdateStatus.Unknown,
    onUpdate: () -> Unit = {},
    onOpenStation: () -> Unit = {},
    stationLabels: List<String> = emptyList(),
    selectedStation: Int = 0,
    onSelectStation: (Int) -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Klepnutím na název se otevře stránka stanice na Weather Underground (přání Radka).
            Text(
                state.stationTitle + " ↗",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).clickable(onClick = onOpenStation),
            )
            TextButton(onClick = onOpenSettings) { Text("Nastavení") }
        }
        // Přepínače stanic (Domov, Práce, později chaty).
        if (stationLabels.size > 1) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                stationLabels.forEachIndexed { i, label ->
                    FilterChip(
                        selected = i == selectedStation,
                        onClick = { onSelectStation(i) },
                        label = { Text(label) },
                        // aktivní stanice světle žlutě (přání Radka)
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFFFF3B0),
                            selectedLabelColor = Color(0xFF3A3000),
                        ),
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val dot = when (state.stationOnline) {
                true -> OnlineGreen
                false -> MaterialTheme.colorScheme.error
                null -> MaterialTheme.colorScheme.outline
            }
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Spacer(Modifier.size(8.dp))
            Text(
                state.statusLine,
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.stationOnline == false) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (updateStatus is UpdateStatus.Available) {
            // Stejně červeně jako tlačítko Aktualizovat dole (přání Radka); klepnutím stáhne.
            Text(
                "Je dostupná nová verze" + (updateStatus.version?.let { " $it" } ?: "") + " – klepni a aktualizuj",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onError,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.error, RoundedCornerShape(6.dp))
                    .clickable(onClick = onUpdate)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        } else {
            Text(
                "Stažením obrazovky dolů obnovíš data",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Patička: odkud jsou data, verze aplikace a tlačítko pro stažení nové verze. */
@Composable
private fun Footer(onUpdate: () -> Unit, status: UpdateStatus) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Text("Aktuální data: Weather Underground, stanice ze stránky", style = MaterialTheme.typography.bodySmall, color = quiet)
        Text("Předpověď: model ALADIN (ČHMÚ) přes Open-Meteo, CC BY 4.0", style = MaterialTheme.typography.bodySmall, color = quiet)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Verze ${BuildConfig.VERSION_NAME} (${BuildConfig.GIT_SHA})",
                style = MaterialTheme.typography.bodySmall,
                color = quiet,
                modifier = Modifier.padding(end = 12.dp),
            )
            // Zelená = máš nejnovější, červená = je novější verze, obrys = nezjištěno.
            when (status) {
                UpdateStatus.UpToDate -> Button(
                    onClick = onUpdate,
                    colors = ButtonDefaults.buttonColors(containerColor = OnlineGreen, contentColor = Color.White),
                ) { Text("Aktualizovat") }
                is UpdateStatus.Available -> Button(
                    onClick = onUpdate,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("Aktualizovat") }
                UpdateStatus.Unknown -> OutlinedButton(onClick = onUpdate) { Text("Aktualizovat") }
            }
        }
        val note = when (status) {
            UpdateStatus.UpToDate -> "Máš nejnovější verzi"
            is UpdateStatus.Available -> "Je k dispozici nová verze" + (status.version?.let { " $it" } ?: "")
            UpdateStatus.Unknown -> "Nejnovější verzi se zatím nepodařilo ověřit"
        }
        Text(
            note,
            style = MaterialTheme.typography.bodySmall,
            color = if (status is UpdateStatus.Available) MaterialTheme.colorScheme.error else quiet,
        )
    }
}

/** Vlevo předpověď na nejbližší hodiny (2/3), tučná svislá čára, vpravo teplota a kolo (1/3). */
@Composable
private fun TemperatureAndForecast(state: ScreenState, onOpenForecast: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        // klepnutím na předpověď se otevře Meteor - Aladin / web (přání Radka)
        Column(Modifier.weight(2f).clickable(onClick = onOpenForecast), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "Předpověď",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.forecastRows.isEmpty()) {
                Text(
                    state.forecastNote ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.forecastRows.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val small = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp)
                    Text(r.time, style = small, maxLines = 1, softWrap = false, modifier = Modifier.weight(1.15f))
                    Text(r.icon, style = small, maxLines = 1, softWrap = false, modifier = Modifier.weight(0.7f))
                    Text(r.temperature, style = small, maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.8f))
                    Text(r.precipitation, style = small, maxLines = 1, softWrap = false, modifier = Modifier.weight(1.3f))
                    Text(r.wind, style = small, maxLines = 1, softWrap = false, modifier = Modifier.weight(1.1f))
                }
            }
        }
        Box(
            Modifier
                .padding(horizontal = 10.dp)
                .width(3.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.onSurface),
        )
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                state.temperature,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                // Pod nulou tmavě modře (přání Radka), v tmavém režimu světlejší modrá.
                color = if (state.freezing) {
                    if (isSystemInDarkTheme()) Color(0xFF8AB4F8) else Color(0xFF0D3B8C)
                } else Color.Unspecified,
            )
            ShrinkText(
                state.feelsLike,
                MaterialTheme.typography.bodySmall.fontSize.value,
                null,
                Modifier,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.bike?.let {
                Spacer(Modifier.height(6.dp))
                BikeBadge(it)
            }
        }
    }
}

private val BikeBlue = Color(0xFF1E88E5)
private val BikeYellow = Color(0xFFF2B705)
private val BikeGreen = Color(0xFF2E9E44)
private val BikeOrange = Color(0xFFF57C00)
private val BikeRed = Color(0xFFD32F2F)

/** Kolo nakreslené čarami, barva podle teploty, kroužek podle srážek, vykřičník při sněžení. */
@Composable
private fun BikeBadge(b: BikeIndicator) {
    val bikeColor = when (b.color) {
        BikeColor.BLUE -> BikeBlue
        BikeColor.YELLOW -> BikeYellow
        BikeColor.GREEN -> BikeGreen
        BikeColor.ORANGE -> BikeOrange
        BikeColor.RED -> BikeRed
        BikeColor.UNKNOWN -> MaterialTheme.colorScheme.outline
    }
    val ringColor = when (b.ring) {
        BikeRing.GREY -> MaterialTheme.colorScheme.outline
        BikeRing.BLUE -> BikeBlue
        BikeRing.RED -> BikeRed
    }
    Box {
        Canvas(Modifier.size(64.dp)) {
            val w = size.width
            val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(ringColor, radius = w / 2 - 2.dp.toPx(), style = Stroke(width = 3.dp.toPx()))
            // kola
            val r = w * 0.15f
            val rear = Offset(w * 0.30f, w * 0.60f)
            val front = Offset(w * 0.70f, w * 0.60f)
            drawCircle(bikeColor, radius = r, center = rear, style = stroke)
            drawCircle(bikeColor, radius = r, center = front, style = stroke)
            // rám: zadní kolo – šlapky – sedlo – řídítka – přední kolo
            val pedal = Offset(w * 0.48f, w * 0.60f)
            val seat = Offset(w * 0.42f, w * 0.38f)
            val bar = Offset(w * 0.64f, w * 0.36f)
            val frame = Path().apply {
                moveTo(rear.x, rear.y); lineTo(pedal.x, pedal.y); lineTo(bar.x, bar.y + w * 0.04f)
                lineTo(seat.x, seat.y); lineTo(pedal.x, pedal.y)
                moveTo(rear.x, rear.y); lineTo(seat.x, seat.y)
                moveTo(front.x, front.y); lineTo(bar.x, bar.y)
            }
            drawPath(frame, bikeColor, style = stroke)
            drawLine(bikeColor, Offset(seat.x - w * 0.06f, seat.y), Offset(seat.x + w * 0.04f, seat.y), 3.dp.toPx(), StrokeCap.Round)
            drawLine(bikeColor, Offset(bar.x, bar.y), Offset(bar.x + w * 0.06f, bar.y - w * 0.02f), 3.dp.toPx(), StrokeCap.Round)
        }
        if (b.warning) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .background(BikeRed, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("!", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

/** Červený pruh: data se nepodařilo načíst v nastaveném intervalu. */
@Composable
private fun LoadProblemBanner(text: String, reason: String?, next: String?) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(12.dp)),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(text, fontWeight = FontWeight.SemiBold)
            reason?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            next?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun TileSurface(modifier: Modifier, tone: TileTone = TileTone.NEUTRAL, content: @Composable () -> Unit) {
    Surface(
        color = toneColor(tone),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier,
    ) {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) { content() }
    }
}

@Composable
private fun Tile(
    label: String,
    value: String,
    sub: String?,
    modifier: Modifier = Modifier,
    tone: TileTone = TileTone.NEUTRAL,
    icon: String = "",
    smallSub: Boolean = false,
    valueSize: Int = 22,
) {
    TileSurface(modifier.heightIn(min = 88.dp), tone) {
        Column(Modifier.fillMaxSize()) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // jeden řádek; když se slovo nevejde (velké písmo v telefonu), písmo se zmenší
            ShrinkText(value, valueSize.toFloat(), FontWeight.SemiBold, Modifier.fillMaxWidth())
            // s ikonkou jde spodní řádek dolů (místo pro velkou ikonku), jinak hned pod hodnotu
            if (icon.isNotEmpty()) Spacer(Modifier.weight(1f))
            // ikonka (oblačnost) vpravo dole, kde je místo – větší (přání Radka)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    sub.orEmpty(),
                    style = if (smallSub) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (icon.isNotEmpty()) Text(icon, fontSize = 46.sp, modifier = Modifier.offset(x = 4.dp, y = 4.dp))
            }
        }
    }
}

@Composable
private fun WindTile(state: ScreenState) {
    TileSurface(Modifier.fillMaxWidth(), state.windTone) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Vítr", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(withBoldSeparator(state.windSpeed), fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    withBoldSeparator(state.windDetail),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.windArrowDeg?.let { deg -> WindArrow(deg) }
        }
    }
}

/** Oddělovač m/s | km/h vykreslí extra tučně v barvě hlavního textu (černá ve světlém režimu). */
@Composable
private fun withBoldSeparator(text: String): AnnotatedString {
    val ink = MaterialTheme.colorScheme.onSurface
    val sep = UNIT_SEPARATOR.trim()
    return buildAnnotatedString {
        text.split(UNIT_SEPARATOR).forEachIndexed { i, part ->
            if (i > 0) {
                append("  ")
                withStyle(SpanStyle(fontWeight = FontWeight.Black, color = ink)) { append(sep) }
                append("  ")
            }
            append(part)
        }
    }
}

/**
 * Výrazná šipka ve kruhu, otočená tam, kam vítr fouká.
 * Kružnice je natočená podle cesty (přání Radka): 🏠 nahoře, 💼 dole, sever (S) mírně vpravo.
 * Šipka nahoru = cestou domů vítr v zádech, dolů = v zádech cestou do práce.
 */
@Composable
private fun WindArrow(deg: Float) {
    val arrow = MaterialTheme.colorScheme.primary
    val ring = MaterialTheme.colorScheme.outline
    val markRadius = 46.dp
    // natočení: směr domů míří nahoru
    val turn = -Commute.TO_HOME_DEG
    Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
        CompassMark("S", 0f + turn, markRadius, label = true)
        Canvas(Modifier.size(72.dp)) {
            val r = size.minDimension / 2
            drawCircle(ring, radius = r - 2.dp.toPx(), style = Stroke(width = 2.dp.toPx()))
            rotate(deg + turn) {
                val cx = center.x
                val headTop = center.y - r * 0.72f
                val headBase = center.y - r * 0.18f
                val headHalf = r * 0.32f
                // ocas šipky
                drawLine(
                    arrow,
                    start = Offset(cx, center.y + r * 0.62f),
                    end = Offset(cx, headBase + 1f),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                // hrot
                val head = Path().apply {
                    moveTo(cx, headTop)
                    lineTo(cx + headHalf, headBase)
                    lineTo(cx - headHalf, headBase)
                    close()
                }
                drawPath(head, arrow)
            }
        }
        CompassMark("💼", Commute.TO_WORK_DEG + turn, markRadius)
        CompassMark("🏠", Commute.TO_HOME_DEG + turn, markRadius)
    }
}

/** Značka na kružnici v daném azimutu (0° nahoře, po směru hodinek). */
@Composable
private fun CompassMark(icon: String, bearingDeg: Float, radius: androidx.compose.ui.unit.Dp, label: Boolean = false) {
    val a = Math.toRadians(bearingDeg.toDouble())
    Text(
        icon,
        fontSize = if (label) 12.sp else 18.sp,
        fontWeight = if (label) FontWeight.Bold else null,
        color = if (label) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
        modifier = Modifier.offset(
            x = radius * kotlin.math.sin(a).toFloat(),
            y = -radius * kotlin.math.cos(a).toFloat(),
        ),
    )
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun MainScreenPreview() {
    val sample = ScreenState(
        stationTitle = "Slezak Hill · IBRNO343", stationOnline = true,
        statusLine = "online · změřeno 7:01 (před 2 min)",
        loadProblem = "Data se nepodařilo načíst od 7:01",
        loadReason = "Telefon není připojený k internetu.",
        loadNext = "Další pokus v 7:06. Zobrazuju poslední načtené hodnoty.",
        temperature = "−2,3 °C", feelsLike = "pocitově −2,3 °C",
        forecastRows = listOf(
            ForecastRow("12:00", "☁️", "−1 °C", "0,0 mm", "2 m/s"),
            ForecastRow("13:00", "🌨️", "−1 °C", "0,4 mm", "3 m/s"),
        ),
        bike = BikeIndicator(BikeColor.BLUE, BikeRing.RED, true),
        windSpeed = "0,0 m/s | 0,0 km/h", windDetail = "nárazy 0,0 m/s | 0,0 km/h · směr S (0°)",
        windTone = TileTone.GREEN, windArrowDeg = 180f,
        precipRate = "0,0 mm/h", precipTotal = "dnes 0,0 mm", rainTone = TileTone.GREEN, pressure = "1017,3 hPa",
        humidity = "92 %", dewPoint = "−3,2 °C", uvIndex = "0", uvLevel = "nízký",
        solar = "0,0 W/m²", solarSub = "zataženo · 16 % jasna", solarIcon = "☁️", solarCondition = "zataženo", solarPercent = "16 % jasna", solarTone = TileTone.GREY, isLoading = false,
    )
    MeteostaniceTheme { MainScreen(sample, onRefresh = {}) }
}

/**
 * Tablet na výšku (přání Radka): všechny stanice najednou v mřížce 2 × 2.
 * Každá buňka je stejné rozložení jako v telefonu, jen zmenšené, aby se vešlo bez posouvání.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabletScreen(
    stations: List<ScreenState>,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStation: (Int) -> Unit,
    onUpdate: () -> Unit,
    updateStatus: UpdateStatus,
    onOpenForecast: () -> Unit = {},
) {
    Scaffold { padding ->
        PullToRefreshBox(
            isRefreshing = stations.any { it.isLoading },
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            // Obsah je posouvatelný (o nulu), jinak by gesto „stáhnout dolů“ nefungovalo.
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                val h = maxHeight
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Box(Modifier.fillMaxWidth().height(h)) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Meteostanice", style = MaterialTheme.typography.titleLarge)
                    // viditelně: kdy se naposledy stahovalo a že jde obnovit stažením dolů
                    val loading = stations.any { it.isLoading }
                    var refreshedAt by remember { androidx.compose.runtime.mutableStateOf("") }
                    androidx.compose.runtime.LaunchedEffect(loading) {
                        if (!loading) refreshedAt = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("H:mm"))
                    }
                    Row(Modifier.weight(1f).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (loading) {
                            androidx.compose.material3.CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.size(6.dp))
                        }
                        Text(
                            if (loading) "obnovuji data…" else "↓ stažením dolů obnovíš · obnoveno $refreshedAt",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                            if (updateStatus is UpdateStatus.Available) {
                                Text(
                                    "Nová verze" + (updateStatus.version?.let { " $it" } ?: "") + " – klepni",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onError,
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.error, RoundedCornerShape(6.dp))
                                        .clickable(onClick = onUpdate)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            TextButton(onClick = onOpenSettings) { Text("Nastavení") }
                        }
                        // Na výšku mřížka 2 × 2, na šířku všechny vedle sebe (přání Radka).
                        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                            val perRow = if (maxWidth > maxHeight) stations.size.coerceAtLeast(1) else 2
                            Column(Modifier.fillMaxSize()) {
                                stations.chunked(perRow).forEachIndexed { row, group ->
                                    Row(
                                        Modifier.weight(1f).fillMaxWidth().padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        group.forEachIndexed { col, st ->
                                            val i = row * perRow + col
                                            StationCell(st, { onOpenStation(i) }, Modifier.weight(1f).fillMaxHeight(), onOpenForecast)
                                        }
                                        repeat(perRow - group.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                        Text(
                            "Verze ${BuildConfig.VERSION_NAME} (${BuildConfig.GIT_SHA}) · data: Weather Underground · " +
                                "předpověď: ALADIN (ČHMÚ) přes Open-Meteo, CC BY 4.0 · stažením dolů obnovíš",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                    }
                }
            }
        }
    }
}

/**
 * Jedna stanice v mřížce tabletu. Dlaždice vyplní celou výšku buňky a písmo každé
 * hodnoty je tak velké, jak dovolí místo (přání Radka: co největší čísla).
 */
@Composable
private fun StationCell(state: ScreenState, onOpenStation: () -> Unit, modifier: Modifier, onOpenForecast: () -> Unit = {}) {
    Surface(
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().padding(6.dp)) {
            // Úzký vysoký sloupec (na šířku 4 vedle sebe) = dlaždice pod sebou, jinak po dvou.
            val cols = if (maxWidth / maxHeight < 0.5f) 1 else 2
            val gap = 6.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                // jen název stanice, ID je v Nastavení (přání Radka)
                FitText(
                    state.stationTitle.substringBefore(" · ") + " ↗", Modifier.weight(0.32f).fillMaxWidth().clickable(onClick = onOpenStation),
                    weight = FontWeight.SemiBold, maxSp = 30f,
                )
                Row(Modifier.weight(0.2f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val dot = when (state.stationOnline) {
                        true -> OnlineGreen
                        false -> MaterialTheme.colorScheme.error
                        null -> MaterialTheme.colorScheme.outline
                    }
                    Box(Modifier.size(8.dp).background(dot, CircleShape))
                    Spacer(Modifier.size(6.dp))
                    FitText(
                        state.statusLine, Modifier.weight(1f).fillMaxHeight(), maxSp = 18f,
                        color = if (state.stationOnline == false) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.loadProblem?.let {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(0.3f).fillMaxWidth(),
                    ) {
                        FitText(it, Modifier.padding(horizontal = 6.dp), maxSp = 20f, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
                // Důležité nahoře větší, vlhkost/rosný bod/UV/tlak menší po dvou (přání Radka).
                TabletTemperature(state, Modifier.weight(if (cols == 1) 2.0f else 1.7f).fillMaxWidth(), onOpenForecast)
                TabletWind(state, Modifier.weight(if (cols == 1) 1.5f else 1.25f).fillMaxWidth())
                val hasSky = state.solarCondition.isNotEmpty()
                val tiles = listOf(
                    TabletTileData("Srážky", state.precipRate, state.precipTotal, state.rainTone),
                    TabletTileData(
                        "Sluneční záření",
                        if (hasSky) state.solarCondition.replace("\n", " ") else state.solar,
                        if (hasSky) listOf(state.solarPercent, state.solar).filter { it.isNotEmpty() }.joinToString(" · ") else null,
                        state.solarTone, state.solarIcon,
                    ),
                    TabletTileData("Vlhkost", state.humidity, null),
                    TabletTileData("Rosný bod", state.dewPoint, null),
                    // hodnocení na stejném řádku, ať je číslo větší (přání Radka)
                    TabletTileData(
                        "UV index",
                        if (state.uvLevel.isNullOrEmpty()) state.uvIndex else "${state.uvIndex} – ${state.uvLevel}",
                        null,
                    ),
                    TabletTileData("Tlak", state.pressure, null),
                )
                // horní dvě (srážky, oblačnost): na šířku každá zvlášť, na výšku vedle sebe
                tiles.take(2).chunked(cols).forEach { row ->
                    Row(
                        Modifier.weight(if (cols == 1) 1.1f else 1.3f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        row.forEach { t -> TabletTile(t, Modifier.weight(1f).fillMaxHeight(), bigIcon = cols == 1) }
                    }
                }
                // spodní čtyři vždy po dvou, menší
                tiles.drop(2).chunked(2).forEach { row ->
                    Row(
                        Modifier.weight(if (cols == 1) 0.75f else 0.85f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        row.forEach { t -> TabletTile(t, Modifier.weight(1f).fillMaxHeight(), bigIcon = false) }
                    }
                }
            }
        }
    }
}

private data class TabletTileData(
    val label: String,
    val value: String,
    val sub: String?,
    val tone: TileTone = TileTone.NEUTRAL,
    val icon: String = "",
)

@Composable
private fun TabletTile(t: TabletTileData, modifier: Modifier, bigIcon: Boolean) {
    Surface(color = toneColor(t.tone), shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Row(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                FitText(t.label, Modifier.weight(0.28f).fillMaxWidth(), maxSp = 22f, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // bez druhého řádku dostane hodnota i jeho místo
                val hasSub = !t.sub.isNullOrEmpty()
                Row(Modifier.weight(if (hasSub) 0.5f else 0.72f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    FitText(t.value, Modifier.weight(1f).fillMaxHeight(), weight = FontWeight.SemiBold)
                    // na výšku zůstává ikonka vedle hodnoty (Radkovi stačí)
                    if (!bigIcon && t.icon.isNotEmpty()) IconFill(t.icon, Modifier.fillMaxHeight().aspectRatio(1f))
                }
                if (hasSub) {
                    FitText(
                        t.sub.orEmpty(), Modifier.weight(0.22f).fillMaxWidth(), maxSp = 20f,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            // ikonka (oblačnost) přes celou výšku dlaždice, co největší (přání Radka)
            // na šířku přes celou výšku dlaždice, co největší (přání Radka)
            if (bigIcon && t.icon.isNotEmpty()) IconFill(t.icon, Modifier.fillMaxHeight().aspectRatio(1.1f))
        }
    }
}

/**
 * Emoji ikonka vyplňující přidělený čtverec. Velikost se počítá z výšky,
 * ne měřením textu (na Androidu 7 měření emoji nesedí a vycházela drobná).
 */
@Composable
private fun IconFill(icon: String, modifier: Modifier) {
    // Oblačnost kreslíme sami výraznými barvami s tmavým obrysem (emoji na Androidu 7 jsou bledé).
    val kind = skyKindOf(icon)
    if (kind != null) {
        SkyIcon(kind, modifier.padding(2.dp))
    } else {
        androidx.compose.foundation.layout.BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            val size = with(androidx.compose.ui.platform.LocalDensity.current) { (side * 0.78f).toSp() }
            Text(icon, fontSize = size, lineHeight = size, maxLines = 1, softWrap = false)
        }
    }
}

/** Předpověď (vlevo) a velká teplota s kolem (vpravo), vše podle dostupného místa. */
@Composable
private fun TabletTemperature(state: ScreenState, modifier: Modifier, onOpenForecast: () -> Unit = {}) {
    Row(modifier) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier.weight(1.45f).fillMaxHeight().clickable(onClick = onOpenForecast),
        ) {
            val rows = state.forecastRows.take(3) // na tabletu 3 hodiny, ať je písmo větší
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            val lineH = constraints.maxHeight / (rows.size + 1).coerceAtLeast(2)
            // jedna velikost písma pro celou tabulku: nejdelší řádek se musí vejít
            val longest = rows.maxByOrNull { rowText(it).length }?.let { rowText(it) } ?: "Předpověď"
            val sp = remember(longest, constraints.maxWidth, lineH) {
                fitSp(measurer, longest, (constraints.maxWidth * 0.72f).toInt(), lineH, 1, 6f, 30f)
            }
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                Text("Předpověď", fontSize = sp.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                if (rows.isEmpty()) {
                    Text(state.forecastNote ?: "", fontSize = sp.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                rows.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val st = androidx.compose.ui.text.TextStyle(fontSize = sp.sp)
                        Text(r.time, style = st, maxLines = 1, softWrap = false, modifier = Modifier.weight(1.15f))
                        Text(r.icon, style = st, maxLines = 1, softWrap = false, modifier = Modifier.weight(0.7f))
                        Text(r.temperature, style = st, maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.8f))
                        Text(r.precipitation, style = st, maxLines = 1, softWrap = false, modifier = Modifier.weight(1.55f))
                        Text(r.wind, style = st, maxLines = 1, softWrap = false, modifier = Modifier.weight(1.3f))
                    }
                }
            }
        }
        Box(
            Modifier
                .padding(horizontal = 6.dp)
                .width(3.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.onSurface),
        )
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FitText(
                state.temperature, Modifier.weight(0.42f).fillMaxWidth(), weight = FontWeight.SemiBold,
                align = TextAlign.Center,
                color = if (state.freezing) {
                    if (isSystemInDarkTheme()) Color(0xFF8AB4F8) else Color(0xFF0D3B8C)
                } else Color.Unspecified,
            )
            FitText(
                state.feelsLike, Modifier.weight(0.16f).fillMaxWidth(), maxSp = 20f, align = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.bike?.let { b -> ScaledBox(64.dp, Modifier.weight(0.42f).fillMaxWidth()) { BikeBadge(b) } }
        }
    }
}

// bez emoji (na Androidu 7 se špatně měří); sloupec s ikonkou má vlastní místo
private fun rowText(r: ForecastRow) = "${r.time}  ${r.temperature}  ${r.precipitation}  ${r.wind}"

@Composable
private fun TabletWind(state: ScreenState, modifier: Modifier) {
    Surface(color = toneColor(state.windTone), shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Row(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                FitText("Vítr", Modifier.weight(0.22f).fillMaxWidth(), maxSp = 22f, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // „obojí“ = m/s a km/h na dvou řádcích (jako v telefonu)
                FitText(
                    withBoldSeparator(state.windSpeed), Modifier.weight(0.5f).fillMaxWidth(), weight = FontWeight.SemiBold,
                    maxLines = state.windSpeed.lines().size.coerceAtLeast(1),
                )
                FitText(
                    withBoldSeparator(state.windDetail.replace("\n", " · ")), Modifier.weight(0.28f).fillMaxWidth(), maxSp = 20f,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.windArrowDeg?.let { deg ->
                ScaledBox(112.dp, Modifier.fillMaxHeight().aspectRatio(1f)) { WindArrow(deg) }
            }
        }
    }
}

/** Obsah pevné velikosti [base] zvětšený/zmenšený tak, aby vyplnil místo. */
@Composable
private fun ScaledBox(base: androidx.compose.ui.unit.Dp, modifier: Modifier, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val scale = minOf(maxWidth / base, maxHeight / base)
        Box(
            Modifier
                .requiredSize(base)
                .graphicsLayer { scaleX = scale; scaleY = scale },
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

/** Největší velikost písma (sp), při které se text vejde do šířky [w] a výšky [h] (px). */
private fun fitSp(
    measurer: androidx.compose.ui.text.TextMeasurer,
    text: Any,
    w: Int,
    h: Int,
    maxLines: Int,
    minSp: Float,
    maxSp: Float,
    weight: FontWeight? = null,
): Float {
    if (w <= 0 || h <= 0) return minSp
    var lo = minSp
    var hi = maxSp
    repeat(10) {
        val mid = (lo + hi) / 2
        val style = androidx.compose.ui.text.TextStyle(fontSize = mid.sp, fontWeight = weight)
        val r = when (text) {
            is AnnotatedString -> measurer.measure(
                text, style, maxLines = maxLines, softWrap = maxLines > 1,
                constraints = androidx.compose.ui.unit.Constraints(maxWidth = w),
            )
            else -> measurer.measure(
                AnnotatedString(text.toString()), style, maxLines = maxLines, softWrap = maxLines > 1,
                constraints = androidx.compose.ui.unit.Constraints(maxWidth = w),
            )
        }
        if (!r.hasVisualOverflow && r.size.height <= h) lo = mid else hi = mid
    }
    return lo
}

/** Text, který si sám zvolí co největší písmo, aby vyplnil přidělené místo. */
@Composable
private fun FitText(
    text: Any,
    modifier: Modifier,
    weight: FontWeight? = null,
    color: Color = Color.Unspecified,
    maxSp: Float = 120f,
    maxLines: Int = 1,
    align: TextAlign? = null,
) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier,
        contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.CenterStart,
    ) {
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val sp = remember(text, w, h, maxSp, maxLines, weight) { fitSp(measurer, text, w, h, maxLines, 6f, maxSp, weight) }
        val style = androidx.compose.ui.text.TextStyle(fontSize = sp.sp, fontWeight = weight, color = color, textAlign = align ?: TextAlign.Unspecified)
        if (text is AnnotatedString) {
            Text(text, style = style, maxLines = maxLines, softWrap = maxLines > 1)
        } else {
            Text(text.toString(), style = style, maxLines = maxLines, softWrap = maxLines > 1)
        }
    }
}

/**
 * Text na jeden řádek: když se nevejde do šířky, zmenšuje písmo (po 8 %), dokud se nevejde.
 * Na rozdíl od [FitText] funguje i v řádcích s výškou podle obsahu.
 */
@Composable
private fun ShrinkText(
    text: String,
    sizeSp: Float,
    weight: FontWeight?,
    modifier: Modifier,
    color: Color = Color.Unspecified,
) {
    var size by androidx.compose.runtime.remember(text, sizeSp) { androidx.compose.runtime.mutableFloatStateOf(sizeSp) }
    var ready by androidx.compose.runtime.remember(text, sizeSp) { androidx.compose.runtime.mutableStateOf(false) }
    Text(
        text,
        fontSize = size.sp,
        fontWeight = weight,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        onTextLayout = { r ->
            if (r.didOverflowWidth && size > sizeSp * 0.4f) size *= 0.92f else ready = true
        },
    )
}

private enum class SkyKind { SUN, PARTLY, CLOUD, MOON, HORIZON }

private fun skyKindOf(icon: String): SkyKind? = when (icon) {
    "☀️", "☀" -> SkyKind.SUN
    "⛅" -> SkyKind.PARTLY
    "☁️", "☁" -> SkyKind.CLOUD
    "🌙", "🌆", "🌄" -> SkyKind.MOON
    "🌇", "🌅" -> SkyKind.HORIZON
    else -> null
}

private val SunFill = Color(0xFFFFB300)
private val SunRay = Color(0xFFF57C00)
private val SkyOutline = Color(0xFF263238)

/** Výrazná kreslená ikonka oblačnosti: slunce, polojasno, mrak, měsíc. */
@Composable
private fun SkyIcon(kind: SkyKind, modifier: Modifier) {
    Canvas(modifier) {
        val d = size.minDimension
        val o = Offset((size.width - d) / 2f, (size.height - d) / 2f)
        val line = d * 0.045f
        fun p(x: Float, y: Float) = Offset(o.x + x * d, o.y + y * d)

        fun sun(cx: Float, cy: Float, r: Float) {
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                val c = kotlin.math.cos(a).toFloat()
                val sn = kotlin.math.sin(a).toFloat()
                drawLine(
                    SunRay, p(cx + c * r * 1.3f, cy + sn * r * 1.3f), p(cx + c * r * 1.8f, cy + sn * r * 1.8f),
                    strokeWidth = line * 1.6f, cap = StrokeCap.Round,
                )
            }
            drawCircle(SkyOutline, radius = r * d + line, center = p(cx, cy))
            drawCircle(SunFill, radius = r * d, center = p(cx, cy))
        }

        fun cloud(cx: Float, cy: Float, w: Float, fill: Color) {
            // mrak = tři kruhy + zaoblený spodek; nejdřív obrys (o tloušťku větší), pak výplň
            val parts = listOf(
                Triple(cx - w * 0.22f, cy + w * 0.02f, w * 0.2f),
                Triple(cx + 0.02f * w, cy - w * 0.1f, w * 0.27f),
                Triple(cx + w * 0.26f, cy + w * 0.04f, w * 0.18f),
            )
            val baseTop = cy + w * 0.02f
            val baseH = w * 0.2f
            for (grow in listOf(line, 0f)) {
                val col = if (grow > 0f) SkyOutline else fill
                parts.forEach { (x, y, r) -> drawCircle(col, radius = r * d + grow, center = p(x, y)) }
                drawRoundRect(
                    col,
                    topLeft = Offset(p(cx - w * 0.42f, baseTop).x - grow, p(0f, baseTop).y - grow),
                    size = androidx.compose.ui.geometry.Size(w * 0.86f * d + 2 * grow, baseH * d + 2 * grow),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(baseH * d / 2 + grow),
                )
            }
        }

        when (kind) {
            SkyKind.SUN -> sun(0.5f, 0.5f, 0.24f)
            SkyKind.HORIZON -> {
                // slunce napůl nad obzorem (východ / západ)
                sun(0.5f, 0.62f, 0.22f)
                drawRect(
                    Color(0xFF8D6E63),
                    topLeft = p(0.05f, 0.64f),
                    size = androidx.compose.ui.geometry.Size(0.9f * d, 0.3f * d),
                )
                drawLine(SkyOutline, p(0.05f, 0.64f), p(0.95f, 0.64f), strokeWidth = line * 1.4f, cap = StrokeCap.Round)
            }
            SkyKind.PARTLY -> {
                sun(0.36f, 0.36f, 0.19f)
                cloud(0.56f, 0.62f, 0.78f, Color(0xFFF5F7F8))
            }
            SkyKind.CLOUD -> cloud(0.5f, 0.52f, 0.95f, Color(0xFF607D8B))
            SkyKind.MOON -> {
                val c = p(0.5f, 0.5f)
                val r = 0.32f * d
                drawCircle(SkyOutline, radius = r + line, center = c)
                drawCircle(Color(0xFFFFD54F), radius = r, center = c)
                // srpek: zakrýt kus kruhu barvou pozadí nelze (různé dlaždice) → tmavý stín
                drawCircle(Color(0xFF37474F), radius = r * 0.86f, center = Offset(c.x + r * 0.45f, c.y - r * 0.3f))
            }
        }
    }
}
