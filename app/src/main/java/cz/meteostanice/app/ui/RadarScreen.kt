package cz.meteostanice.app.ui

import android.graphics.Bitmap
import android.graphics.Color as AColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cz.meteostanice.app.data.radar.ChmiRadar
import cz.meteostanice.app.domain.Commute
import cz.meteostanice.app.data.radar.RadarFrame
import cz.meteostanice.app.data.radar.RadarState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngQuad
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.ImageSource
import org.maplibre.geojson.Point
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.ln

/**
 * Výchozí výřez podle Radkova screenshotu (9. 12. 21:05): ~7,5 km na šířku,
 * od Lesné po Holásky, Zábrdovice – Vinohrady. Vidět je domov (stanice) i práce.
 */
private const val DEFAULT_KM = 7.5
private const val VIEW_LAT = 49.186
private const val VIEW_LON = 16.638
private const val RADAR_OPACITY = 0.55f

/** Mapový styl bez klíče (OpenFreeMap, data © OpenStreetMap). */
private const val STYLE_URL = "https://tiles.openfreemap.org/styles/positron"

/** Vrstvy, které skryjeme: ulice, budovy, železnice, drobnosti (přání Radka – stačí obce a čtvrti). */
private val HIDE_LAYER_PARTS = listOf(
    "minor", "path", "service", "building", "highway_name_other", "aeroway", "tunnel",
    "railway", "poi", "housenumber", "park_outline", "highway-name-minor", "highway-name-path",
)
private val clock = DateTimeFormatter.ofPattern("H:mm")

/** Zoom mapy (dlaždice 512 dp), aby se do [widthDp] vešlo [km] kilometrů. */
private fun zoomFor(km: Double, lat: Double, widthDp: Float): Double =
    ln(40075016.0 * cos(Math.toRadians(lat)) * widthDp / (512.0 * km * 1000.0)) / ln(2.0)

/**
 * Druhá stránka: radar ČHMÚ na mapě. Gesta řeší mapa (dva prsty zoom, jeden posun),
 * klepnutí spustí / zastaví animaci, „Výchozí“ vrátí původní výřez.
 */
@Composable
fun RadarScreen(
    state: RadarState,
    lat: Double,
    lon: Double,
    onLoadAnimation: suspend () -> Unit,
    onBack: () -> Unit = {},
) {
    var playing by remember { mutableStateOf(false) }
    var index by remember { mutableIntStateOf(-1) }
    val frames = state.frames
    // Animace proběhne jednou a zastaví se na posledním snímku (přání Radka).
    LaunchedEffect(playing, frames.size) {
        if (!playing) return@LaunchedEffect
        if (!state.animationLoaded) {
            onLoadAnimation()
            return@LaunchedEffect // po načtení se efekt spustí znovu (změní se počet snímků)
        }
        for (i in frames.indices) {
            index = i
            if (i < frames.lastIndex) delay(if (i == state.latestIndex) 1200 else 700)
        }
        playing = false
    }
    val frame: RadarFrame? = frames.getOrNull(index) ?: frames.getOrNull(state.latestIndex)
    var resetCamera by remember { mutableIntStateOf(0) }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Počasí") }
                Column(Modifier.weight(1f)) {
                    Text("Radar ČHMÚ", style = MaterialTheme.typography.titleMedium)
                    Text(
                        frameLabel(frame),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if ((frame?.leadMinutes ?: 0) > 0) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { resetCamera++ }) { Text("Výchozí") }
            }
            TimeBar(
                frames = frames,
                shown = frames.indexOf(frame),
                latestIndex = state.latestIndex,
                playing = playing,
                onPlay = { if (playing) playing = false else { index = 0; playing = true } },
                onPick = { i -> playing = false; index = i },
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp)),
            ) {
                RadarMap(frame?.bitmap, lat, lon, resetCamera) {
                    if (playing) playing = false else { index = 0; playing = true }
                }
                if (state.isLoading) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                } else if (!playing && frames.isNotEmpty()) {
                    Text(
                        "▶ klepni pro animaci",
                        fontSize = 13.sp,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 28.dp)
                            .background(Color(0x99000000), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            Legend()
            Text(
                "Radar: ČHMÚ · Mapa: OpenFreeMap © OpenMapTiles, data © OpenStreetMap",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
    }
}

private val BarGreen = Color(0xFF2E9E44)

/**
 * Lišta s časy snímků (přání Radka): okýnko právě zobrazeného snímku je zelené,
 * „teď“ tučně orámované, předpověď světle fialová. Klepnutím na okýnko se ukáže ten snímek.
 */
@Composable
private fun TimeBar(
    frames: List<RadarFrame>,
    shown: Int,
    latestIndex: Int,
    playing: Boolean,
    onPlay: () -> Unit,
    onPick: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (playing) "■" else "▶",
            fontSize = 18.sp,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(end = 4.dp)
                .size(width = 30.dp, height = 44.dp)
                .background(BarGreen, RoundedCornerShape(6.dp))
                .clickable(onClick = onPlay)
                .wrapContentHeight(),
        )
        if (frames.size <= 1) {
            Text(
                "Klepni na ▶: načte se hodina zpět a předpověď na hodinu",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp),
            )
        } else frames.forEachIndexed { i, f ->
            val current = i == shown
            val forecast = f.leadMinutes > 0
            val bg = when {
                current -> BarGreen
                forecast -> Color(0xFFEDE3F7)
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val fg = if (current) Color.White else MaterialTheme.colorScheme.onSurface
            val rel = when {
                i == latestIndex -> "teď"
                forecast -> "+${f.leadMinutes}"
                else -> "−${(latestIndex - i) * 10}"
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 0.5.dp)
                    .height(44.dp)
                    .background(bg, RoundedCornerShape(5.dp))
                    .then(
                        if (i == latestIndex) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(5.dp))
                        else Modifier,
                    )
                    .clickable { onPick(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    clock.format(f.time.atZone(ZoneId.systemDefault())),
                    fontSize = 10.sp, letterSpacing = (-0.4).sp, fontWeight = FontWeight.SemiBold, color = fg,
                    maxLines = 1, softWrap = false,
                )
                Text(rel, fontSize = 9.sp, color = fg, maxLines = 1, softWrap = false)
            }
        }
    }
}

private fun frameLabel(f: RadarFrame?): String {
    if (f == null) return "Načítám…"
    val t = clock.format(f.time.atZone(ZoneId.systemDefault()))
    return if (f.leadMinutes > 0) "předpověď +${f.leadMinutes} min (v $t)" else "naměřeno v $t"
}

/** Mapa MapLibre s vrstvou radaru a tečkou stanice. */
@Composable
private fun RadarMap(
    radar: Bitmap?,
    lat: Double,
    lon: Double,
    resetCamera: Int,
    onTap: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val holder = remember { MapHolder() }
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).also { it.onCreate(null) }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }
    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            holder.map = map
            map.uiSettings.isRotateGesturesEnabled = false
            map.uiSettings.isTiltGesturesEnabled = false
            map.uiSettings.isCompassEnabled = false
            map.uiSettings.isLogoEnabled = false
            map.addOnMapClickListener { onTap(); true }
            moveToDefault(map, mapView, animate = false)
            map.setStyle(Style.Builder().fromUri(STYLE_URL)) { style ->
                style.layers.forEach { layer ->
                    if (HIDE_LAYER_PARTS.any { layer.id.contains(it) }) {
                        layer.setProperties(PropertyFactory.visibility(Property.NONE))
                    }
                }
                val firstSymbol = style.layers.firstOrNull { it is SymbolLayer }?.id
                val quad = LatLngQuad(
                    LatLng(ChmiRadar.NORTH, ChmiRadar.WEST),
                    LatLng(ChmiRadar.NORTH, ChmiRadar.EAST),
                    LatLng(ChmiRadar.SOUTH, ChmiRadar.EAST),
                    LatLng(ChmiRadar.SOUTH, ChmiRadar.WEST),
                )
                val empty = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                style.addSource(ImageSource("radar", quad, holder.pending ?: empty))
                val layer = RasterLayer("radar", "radar").withProperties(
                    PropertyFactory.rasterOpacity(RADAR_OPACITY),
                    PropertyFactory.rasterResampling(Property.RASTER_RESAMPLING_LINEAR),
                    PropertyFactory.rasterFadeDuration(0f),
                )
                if (firstSymbol != null) style.addLayerBelow(layer, firstSymbol) else style.addLayer(layer)
                style.addSource(
                    GeoJsonSource(
                        "stanice",
                        org.maplibre.geojson.FeatureCollection.fromFeatures(
                            listOf(
                                org.maplibre.geojson.Feature.fromGeometry(Point.fromLngLat(lon, lat)),
                                // práce Jahodová 60 (Nominatim/OSM, č. p. 494/60)
                                org.maplibre.geojson.Feature.fromGeometry(
                                    Point.fromLngLat(Commute.WORK_LON, Commute.WORK_LAT),
                                ),
                            ),
                        ),
                    ),
                )
                style.addLayer(
                    CircleLayer("stanice", "stanice").withProperties(
                        PropertyFactory.circleRadius(6f),
                        PropertyFactory.circleColor(AColor.rgb(186, 26, 26)),
                        PropertyFactory.circleStrokeColor(AColor.WHITE),
                        PropertyFactory.circleStrokeWidth(2.5f),
                    ),
                )
                holder.style = style
            }
        }
    }
    // nový snímek radaru (i během animace) jen vymění obrázek ve zdroji
    LaunchedEffect(radar, holder.style) {
        val bmp = radar ?: return@LaunchedEffect
        holder.pending = bmp
        (holder.style?.getSource("radar") as? ImageSource)?.setImage(bmp)
    }
    LaunchedEffect(resetCamera) {
        if (resetCamera > 0) holder.map?.let { moveToDefault(it, mapView, animate = true) }
    }
    AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
}

private fun moveToDefault(map: MapLibreMap, view: MapView, animate: Boolean) {
    val dm = view.resources.displayMetrics
    val widthDp = (if (view.width > 0) view.width else dm.widthPixels) / dm.density
    val pos = CameraPosition.Builder()
        .target(LatLng(VIEW_LAT, VIEW_LON))
        .zoom(zoomFor(DEFAULT_KM, VIEW_LAT, widthDp))
        .build()
    if (animate) map.animateCamera(CameraUpdateFactory.newCameraPosition(pos), 400)
    else map.cameraPosition = pos
}

/** Drží mapu a styl mezi rekompozicemi; [style] je stav, aby se po načtení stylu dosadil radar. */
private class MapHolder {
    var map: MapLibreMap? = null
    var style: Style? by mutableStateOf(null)
    var pending: Bitmap? = null
}

/** Přibližná barevná stupnice radaru (modrá = slabé, červená/fialová = přívalové). */
@Composable
private fun Legend() {
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF3A3AFF), Color(0xFF00C8FF), Color(0xFF00B400),
                            Color(0xFFFFFF00), Color(0xFFFF8C00), Color(0xFFFF0000), Color(0xFFC800FF),
                        ),
                    ),
                ),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("slabé", style = MaterialTheme.typography.labelSmall)
            Text("silné", style = MaterialTheme.typography.labelSmall)
            Text("přívalové", style = MaterialTheme.typography.labelSmall)
        }
    }
}
