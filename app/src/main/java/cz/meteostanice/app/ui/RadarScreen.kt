package cz.meteostanice.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.meteostanice.app.data.radar.ChmiRadar
import cz.meteostanice.app.data.radar.MapWindow
import cz.meteostanice.app.data.radar.Mercator
import cz.meteostanice.app.data.radar.RadarFrame
import cz.meteostanice.app.data.radar.RadarState
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.floor
import kotlin.math.roundToInt

/** Poloměr výřezu kolem stanice v km (výřez je tedy 150 × 150 km). */
private const val HALF_KM = 75.0
private const val TILE_ZOOM = 9
private val clock = DateTimeFormatter.ofPattern("H:mm")

/**
 * Druhá stránka: radar ČHMÚ ve výřezu kolem stanice.
 * Klepnutí spustí / zastaví animaci (hodina zpět + předpověď na hodinu).
 */
@Composable
fun RadarScreen(
    state: RadarState,
    lat: Double,
    lon: Double,
    loadTile: suspend (z: Int, x: Int, y: Int) -> android.graphics.Bitmap?,
    onLoadAnimation: suspend () -> Unit,
) {
    val window = remember(lat, lon) { MapWindow.around(lat, lon, HALF_KM) }
    val tiles = remember(window) { mutableStateMapOf<Pair<Int, Int>, ImageBitmap>() }
    LaunchedEffect(window) {
        val n = 1 shl TILE_ZOOM
        for (ty in floor(window.top * n).toInt()..floor(window.bottom * n).toInt()) {
            for (tx in floor(window.left * n).toInt()..floor(window.right * n).toInt()) {
                if ((tx to ty) !in tiles) loadTile(TILE_ZOOM, tx, ty)?.let { tiles[tx to ty] = it.asImageBitmap() }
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Radar ČHMÚ", style = MaterialTheme.typography.titleLarge)
            Text(
                frameLabel(frame),
                style = MaterialTheme.typography.bodyMedium,
                color = if ((frame?.leadMinutes ?: 0) > 0) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFE8E8E8))
                    .clickable(enabled = frames.isNotEmpty()) { playing = !playing },
            ) {
                RadarMap(window, tiles, radarImage, lat, lon)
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
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            Legend()
            Spacer(Modifier.height(4.dp))
            Text(
                "Radar: ČHMÚ (otevřená data) · Mapa: © přispěvatelé OpenStreetMap\n" +
                    "Výřez 150 × 150 km, tečka = stanice. Předpověď je posun srážek spočítaný ČHMÚ.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    w: MapWindow,
    tiles: Map<Pair<Int, Int>, ImageBitmap>,
    radar: ImageBitmap?,
    lat: Double,
    lon: Double,
) {
    val dot = MaterialTheme.colorScheme.error
    Canvas(Modifier.fillMaxSize()) {
        val scale = size.width / w.size
        val n = 1 shl TILE_ZOOM
        val tilePx = (scale / n).toFloat()
        tiles.forEach { (key, img) ->
            val (tx, ty) = key
            val left = ((tx.toDouble() / n - w.left) * scale).toFloat()
            val top = ((ty.toDouble() / n - w.top) * scale).toFloat()
            drawImage(
                img,
                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                dstSize = IntSize(tilePx.roundToInt() + 1, tilePx.roundToInt() + 1),
            )
        }
        // lehce zesvětlit mapu, ať vyniknou srážky
        drawRect(Color.White.copy(alpha = 0.25f))
        if (radar != null) {
            val rx0 = Mercator.x(ChmiRadar.WEST)
            val rx1 = Mercator.x(ChmiRadar.EAST)
            val ry0 = Mercator.y(ChmiRadar.NORTH)
            val ry1 = Mercator.y(ChmiRadar.SOUTH)
            val px = radar.width / (rx1 - rx0)
            val py = radar.height / (ry1 - ry0)
            drawImage(
                radar,
                srcOffset = IntOffset(((w.left - rx0) * px).roundToInt(), ((w.top - ry0) * py).roundToInt()),
                srcSize = IntSize((w.size * px).roundToInt(), (w.size * py).roundToInt()),
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                alpha = 0.8f,
                filterQuality = FilterQuality.None,
            )
        }
        val c = Offset(
            ((Mercator.x(lon) - w.left) * scale).toFloat(),
            ((Mercator.y(lat) - w.top) * scale).toFloat(),
        )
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
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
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
