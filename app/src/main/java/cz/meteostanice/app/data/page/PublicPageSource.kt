package cz.meteostanice.app.data.page

import cz.meteostanice.app.data.WeatherSource
import cz.meteostanice.app.data.WeatherSourceException
import cz.meteostanice.app.domain.Observation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Zdroj dat z veřejné stránky stanice na Weather Underground.
 * Stáhne HTML a předá ho [StationPageParser].
 */
class PublicPageSource(
    private val client: OkHttpClient = defaultClient(),
    private val parser: StationPageParser = StationPageParser(),
    private val now: () -> Instant = Instant::now,
) : WeatherSource {

    override suspend fun fetchCurrent(stationId: String): Observation = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://www.wunderground.com/dashboard/pws/$stationId")
            .header("Accept", "text/html")
            .header("Accept-Language", "en-US")
            .header("User-Agent", "Meteostanice-Android/0.1 (osobni aplikace)")
            .build()
        val html = try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw WeatherSourceException("Stránka vrátila chybu ${response.code}")
                }
                response.body?.string() ?: throw WeatherSourceException("Stránka je prázdná")
            }
        } catch (e: IOException) {
            throw WeatherSourceException("Bez spojení se stránkou", e)
        }
        parser.parse(html, stationId, now())
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
