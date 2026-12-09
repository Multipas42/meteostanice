package cz.meteostanice.app.data.page

import cz.meteostanice.app.data.FailureReason
import cz.meteostanice.app.data.WeatherSource
import cz.meteostanice.app.data.WeatherSourceException
import cz.meteostanice.app.domain.Observation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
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
                val code = response.code
                when {
                    code == 404 -> throw WeatherSourceException(FailureReason.NOT_FOUND, "HTTP 404", code)
                    code == 403 || code == 429 || code == 401 ->
                        throw WeatherSourceException(FailureReason.REFUSED, "HTTP $code", code)
                    code >= 500 -> throw WeatherSourceException(FailureReason.SERVER_ERROR, "HTTP $code", code)
                    !response.isSuccessful ->
                        throw WeatherSourceException(FailureReason.OTHER, "HTTP $code", code)
                }
                response.body?.string()
                    ?: throw WeatherSourceException(FailureReason.PAGE_CHANGED, "Prázdná odpověď")
            }
        } catch (e: UnknownHostException) {
            throw WeatherSourceException(FailureReason.NO_INTERNET, "DNS", cause = e)
        } catch (e: ConnectException) {
            throw WeatherSourceException(FailureReason.NO_INTERNET, "Spojení odmítnuto", cause = e)
        } catch (e: SocketTimeoutException) {
            throw WeatherSourceException(FailureReason.TIMEOUT, "Vypršel čas", cause = e)
        } catch (e: IOException) {
            throw WeatherSourceException(FailureReason.TIMEOUT, e.message ?: "Chyba spojení", cause = e)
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
