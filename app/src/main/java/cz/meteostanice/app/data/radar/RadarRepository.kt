package cz.meteostanice.app.data.radar

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/** Jeden snímek radaru. [leadMinutes] > 0 = předpověď ČHMÚ (extrapolace). */
data class RadarFrame(val time: Instant, val leadMinutes: Int, val bitmap: Bitmap)

data class RadarState(
    /** Snímky seřazené v čase; poslední naměřený je [latestIndex]. */
    val frames: List<RadarFrame> = emptyList(),
    val latestIndex: Int = -1,
    val isLoading: Boolean = false,
    val animationLoaded: Boolean = false,
    val error: String? = null,
    val fetchedAt: Instant? = null,
)

/**
 * Stahuje radar ČHMÚ. Nejdřív jen poslední snímek; hodinu zpět a předpověď
 * až při spuštění animace (šetří data).
 */
class RadarRepository(
    cacheDir: File,
    private val clock: () -> Instant = Instant::now,
) {
    val client: OkHttpClient = OkHttpClient.Builder()
        .cache(Cache(File(cacheDir, "radar-http"), 20L * 1024 * 1024))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", "Meteostanice-Android/0.2 (osobni aplikace)")
                    .build(),
            )
        }
        .build()

    private val _state = MutableStateFlow(RadarState())
    val state: StateFlow<RadarState> = _state
    private val mutex = Mutex()

    /** Stáhne poslední snímek, pokud je starší než 5 minut. */
    suspend fun refreshIfDue() = mutex.withLock {
        val last = _state.value.fetchedAt
        if (last != null && Duration.between(last, clock()) < Duration.ofMinutes(5)) return@withLock
        _state.value = _state.value.copy(isLoading = true, error = null)
        val latest = findLatest()
        _state.value = if (latest == null) {
            _state.value.copy(isLoading = false, error = "Radar ČHMÚ se nepodařilo stáhnout.")
        } else {
            RadarState(frames = listOf(latest), latestIndex = 0, fetchedAt = clock())
        }
    }

    /** Doplní hodinu zpět (po 10 min) a předpověď na hodinu dopředu. */
    suspend fun loadAnimation() = mutex.withLock {
        val s = _state.value
        val latest = s.frames.getOrNull(s.latestIndex) ?: return@withLock
        if (s.animationLoaded) return@withLock
        _state.value = s.copy(isLoading = true)
        val past = coroutineScope {
            (6 downTo 1).map { k ->
                async { observed(latest.time.minusSeconds(k * 600L)) }
            }.awaitAll().filterNotNull()
        }
        val forecast = forecastFrames(latest.time)
        val frames = past + latest + forecast
        _state.value = s.copy(
            frames = frames, latestIndex = past.size, isLoading = false, animationLoaded = true,
        )
    }

    private suspend fun findLatest(): RadarFrame? {
        var t = ChmiRadar.floor5(clock())
        // Snímek se zveřejňuje s několikaminutovým zpožděním → zkusí až 45 min zpět.
        repeat(10) {
            observed(t)?.let { return it }
            t = t.minusSeconds(300)
        }
        return null
    }

    private suspend fun observed(t: Instant): RadarFrame? =
        download(ChmiRadar.observedUrl(t))?.let { decode(it) }?.let { RadarFrame(t, 0, it) }

    private suspend fun forecastFrames(base: Instant): List<RadarFrame> {
        val tar = download(ChmiRadar.forecastUrl(base)) ?: return emptyList()
        return runCatching {
            readTar(tar).filter { it.first.endsWith(".png") }
                .mapIndexedNotNull { i, (_, bytes) ->
                    decode(bytes)?.let { RadarFrame(base.plusSeconds((i + 1) * 600L), (i + 1) * 10, it) }
                }
        }.getOrDefault(emptyList())
    }

    /**
     * Dlaždice podkladové mapy: CARTO Voyager (data © přispěvatelé OpenStreetMap, styl © CARTO),
     * ve 2× rozlišení (512 px). Jednodušší než standardní OSM – obce, čtvrti, hlavní silnice.
     * HTTP cache drží staženou dlaždici, takže se běžně stahuje jen jednou.
     */
    suspend fun tile(z: Int, x: Int, y: Int): Bitmap? =
        download("https://basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y@2x.png")
            ?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }

    private suspend fun download(url: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (r.isSuccessful) r.body?.bytes() else null
            }
        }.getOrNull()
    }

    /** Dekóduje PNG a šedé/bílé/černé pixely (podklad, hranice) zprůhlední – zůstanou jen barevné srážky. */
    private fun decode(bytes: ByteArray): Bitmap? {
        val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val bmp = src.copy(Bitmap.Config.ARGB_8888, true)
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        for (i in px.indices) {
            val c = px[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            if (maxOf(r, g, b) - minOf(r, g, b) < 24) px[i] = 0
        }
        bmp.setPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        return bmp
    }
}
