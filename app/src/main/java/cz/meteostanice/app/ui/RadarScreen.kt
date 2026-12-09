package cz.meteostanice.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.meteostanice.app.data.radar.ChmiRadar
import cz.meteostanice.app.data.radar.Mercator
import cz.meteostanice.app.data.radar.RadarFrame
import cz.meteostanice.app.data.radar.RadarState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt

/** Výchozí šířka výřezu a meze přiblížení (km). */
private const val DEFAULT_KM = 17.0
private const val MIN_KM = 4.0
private const val MAX_KM = 200.0
private val clock = DateTimeFormatter.ofPattern("H:mm")

/** Klíč dlaždice OSM. */
private data class TileKey(val z: Int, val x: Int, val y: Int)

/**
 * Druhá stránka: radar ČHMÚ kolem stanice.
 * Dva prsty = zoom, jeden = posun, klepnutí = animace, dvojklep = výchozí výřez.
 */
@Composable
fun RadarScreen(
    state: RadarState,
    lat: Double,
    lon: Double,
    loadTile: suspend (z: Int, x: Int, y: Int) -> android.graphics.Bitmap?,
    onLoadAnimation: suspend () -> Unit,
    onBack: () -> Unit = {},
) {
    // Výřez v jednotkách Mercatoru: střed a šířka.
    val defaultWidth = remember(lat) { Mercator.kmToUnits(DEFAULT_KM, lat) }
    val minWidth = remember(lat) { Mercator.kmToUnits(MIN_KM, lat) }
    val maxWidth = remember(lat) { Mercator.kmToUnits(MAX_KM, lat) }
    var cx by remember(lon) { mutableDoubleStateOf(Mercator.x(lon)) }
    var cy by remember(lat) { mutableDoubleStateOf(Mercator.y(lat)) }
    var width by remember(lat) { mutableDoubleStateOf(defaultWidth) }
    var px by remember { mutableStateOf(IntSize.Zero) }

    // Podrobnost mapy: dlaždice 512 px zobrazená spíš větší (méně detailů, větší popisky);
    // nejvýš úroveň 12, ať se nikdy neukazují jednotlivé ulice (přání Radka).
    val zoom = if (px.width == 0) 11 else
        floor(ln(px.width / (width * 512.0)) / ln(2.0)).toInt().coerceIn(6, 12)
    val tiles = remember { mutableStateMapOf<TileKey, ImageBitmap>() }
    val loading = remember { mutableStateMapOf<TileKey, Boolean>() }
    val scope = rememberCoroutineScope()
    if (px.width > 0) {
        val h = width * px.height / px.width
        val n = 1 shl zoom
        val x0 = floor((cx - width / 2) * n).toInt()
        val x1 = floor((cx + width / 2) * n).toInt()
        val y0 = floor((cy - h / 2) * n).toInt()
        val y1 = floor((cy + h / 2) * n).toInt()
        LaunchedEffect(zoom, x0, x1, y0, y1) {
            if (tiles.size > 300) tiles.keys.filter { it.z != zoom }.forEach { tiles.remove(it) }
            for (ty in y0..y1) for (tx in x0..x1) {
                val k = TileKey(zoom, tx, ty)
                if (k in tiles || loading[k] == true) continue
                loading[k] = true
                scope.launch {
                    loadTile(k.z, k.x, k.y)?.let { tiles[k] = it.asImageBitmap() }
                    loading.remove(k)
                }
            }
        }
    }

    var playing by remember { mutableStateOf(false) }
    var index by remember { mutableIntStateOf(-1) }
    val frames = state.frames
    LaunchedEffect(playing, frames.size) {
        if (!playing) {
            index = state.latestIndex
            return@LaunchedEffect
        }
        if (!state.animationLoaded) {
            onLoadAnimation()
            return@LaunchedEffect // po načtení se efekt spustí znovu (změní se počet snímků)
        }
        var i = 0
        while (true) {
            index = i
            delay(if (i == frames.lastIndex) 1500 else if (i == state.latestIndex) 1000 else 500)
            i = if (i >= frames.lastIndex) 0 else i + 1
        }
    }
    val frame: RadarFrame? = frames.getOrNull(index) ?: frames.getOrNull(state.latestIndex)
    val radarImage = remember(frame) { frame?.bitmap?.asImageBitmap() }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Počasí") }
                Column(Modifier.weight(1f)) {
                    Text("Radar ČHMÚ", style = MaterialTheme.typography.titleMedium)
                    Text(
                        frameLabel(frame),
                        style = MaterialTheme.typography.bodySmall,
                        color = if ((frame?.leadMinutes ?: 0) > 0) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFE8E8E8))
                    .onSizeChanged { px = it }
                    .pointerInput(lat, lon) {
                        detectTapGestures(
                            onTap = { playing = !playing },
                            onDoubleTap = {
                                cx = Mercator.x(lon); cy = Mercator.y(lat); width = defaultWidth
                            },
                        )
                    }
                    .pointerInput(lat, lon) {
                        detectTransformGestures { centroid, pan, gestureZoom, _ ->
                            if (size.width == 0) return@detectTransformGestures
                            val unitsPerPx = width / size.width
                            // bod pod prsty zůstane na místě
                            val fx = cx + (centroid.x - size.width / 2f) * unitsPerPx
                            val fy = cy + (centroid.y - size.height / 2f) * unitsPerPx
                            val newWidth = (width / gestureZoom).coerceIn(minWidth, maxWidth)
                            val k = newWidth / width
                            cx = fx - (fx - cx) * k - pan.x * newWidth / size.width
                            cy = fy - (fy - cy) * k - pan.y * newWidth / size.width
                            width = newWidth
                        }
                    },
            ) {
                RadarMap(cx, cy, width, tiles, radarImage, lat, lon)
                if (state.isLoading) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                } else if (!playing && frames.isNotEmpty()) {
                    Text(
                        "▶ klepni pro animaci",
                        fontSize = 13.sp,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(8.dp)
                            .background(Color(0x99000000), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Text(
                    "${(width / Mercator.kmToUnits(1.0, lat)).roundToInt()} km",
                    fontSize = 11.sp,
                    color = Color(0xFF333333),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(Color(0xCCFFFFFF), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            Legend()
            Text(
                "Radar: ČHMÚ · Mapa: © OpenStreetMap, © CARTO · dvojklep = výchozí výřez",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
    }
}

private fun frameLabel(f: RadarFrame?): String {
    if (f == null) return "Načítám…"
    val t = clock.format(f.time.atZone(ZoneId.systemDefault()))
    return if (f.leadMinutes > 0) "předpověď +${f.leadMinutes} min (v $t)" else "naměřeno v $t"
}

@Composable
private fun RadarMap(
    cx: Double,
    cy: Double,
    width: Double,
    tiles: Map<TileKey, ImageBitmap>,
    radar: ImageBitmap?,
    lat: Double,
    lon: Double,
) {
    val dot = MaterialTheme.colorScheme.error
    Canvas(Modifier.fillMaxSize()) {
        val scale = size.width / width // px na jednotku Mercatoru
        val left = cx - width / 2
        val top = cy - (size.height / scale) / 2
        fun sx(x: Double) = ((x - left) * scale).toFloat()
        fun sy(y: Double) = ((y - top) * scale).toFloat()
        val right = left + width
        val bottom = top + size.height / scale
        // hrubší dlaždice první, podrobnější přes ně
        tiles.entries.sortedBy { it.key.z }.forEach { (k, img) ->
            val n = (1 shl k.z).toDouble()
            val tx0 = k.x / n
            val ty0 = k.y / n
            if (tx0 > right || tx0 + 1 / n < left || ty0 > bottom || ty0 + 1 / n < top) return@forEach
            val l = sx(tx0).roundToInt()
            val t = sy(ty0).roundToInt()
            val r = sx(tx0 + 1 / n).roundToInt()
            val b = sy(ty0 + 1 / n).roundToInt()
            drawImage(img, dstOffset = IntOffset(l, t), dstSize = IntSize(r - l, b - t), filterQuality = FilterQuality.Low)
        }
                if (radar != null) {
            val l = sx(Mercator.x(ChmiRadar.WEST))
            val t = sy(Mercator.y(ChmiRadar.NORTH))
            val r = sx(Mercator.x(ChmiRadar.EAST))
            val b = sy(Mercator.y(ChmiRadar.SOUTH))
            drawImage(
                radar,
                dstOffset = IntOffset(l.roundToInt(), t.roundToInt()),
                dstSize = IntSize((r - l).roundToInt(), (b - t).roundToInt()),
                alpha = 0.55f,
                filterQuality = FilterQuality.Low, // vyhlazení kostiček 1 km
            )
        }
        val c = Offset(sx(Mercator.x(lon)), sy(Mercator.y(lat)))
        drawCircle(Color.White, radius = 7.dp.toPx(), center = c)
        drawCircle(dot, radius = 5.dp.toPx(), center = c)
    }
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
