package cz.meteostanice.app.data.forecast

import cz.meteostanice.app.data.FailureReason
import cz.meteostanice.app.data.WeatherSourceException
import cz.meteostanice.app.domain.Forecast
import cz.meteostanice.app.domain.ForecastHour
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.Instant
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Zdroj hodinové předpovědi pro zadanou polohu. */
interface ForecastSource {
    suspend fun fetch(latitude: Double, longitude: Double): Forecast
}

/**
 * Předpověď modelu ALADIN (ČHMÚ) přes Open-Meteo, https://open-meteo.com/en/docs/chmi-api.
 * Bez API klíče, zdarma pro nekomerční použití (CC BY 4.0, < 10 000 dotazů/den).
 */
class OpenMeteoForecastSource(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) : ForecastSource {

    override suspend fun fetch(latitude: Double, longitude: Double): Forecast = withContext(Dispatchers.IO) {
        val url = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                "&hourly=temperature_2m,precipitation,wind_speed_10m,weather_code" +
                "&models=chmi_aladin_seamless&forecast_days=2&timeformat=unixtime",
            latitude, longitude,
        )
        val body = try {
            client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful) {
                    throw WeatherSourceException(
                        if (r.code >= 500) FailureReason.SERVER_ERROR else FailureReason.OTHER,
                        "HTTP ${r.code}", r.code,
                    )
                }
                r.body?.string() ?: throw WeatherSourceException(FailureReason.PAGE_CHANGED, "Prázdná odpověď")
            }
        } catch (e: UnknownHostException) {
            throw WeatherSourceException(FailureReason.NO_INTERNET, "DNS", cause = e)
        } catch (e: SocketTimeoutException) {
            throw WeatherSourceException(FailureReason.TIMEOUT, "Vypršel čas", cause = e)
        } catch (e: IOException) {
            throw WeatherSourceException(FailureReason.TIMEOUT, e.message ?: "Chyba spojení", cause = e)
        }
        parseOpenMeteo(body)
    }
}

/** Rozebere JSON odpověď Open-Meteo (hourly pole, čas v unixtime). Chybějící hodnoty = null. */
fun parseOpenMeteo(json: String): Forecast {
    val hourly = try {
        JSONObject(json).getJSONObject("hourly")
    } catch (e: Exception) {
        throw WeatherSourceException(FailureReason.PAGE_CHANGED, "Neznámý tvar předpovědi", cause = e)
    }
    val times = hourly.optJSONArray("time")
        ?: throw WeatherSourceException(FailureReason.PAGE_CHANGED, "Předpověď bez časů")
    val temp = hourly.optJSONArray("temperature_2m")
    val precip = hourly.optJSONArray("precipitation")
    val wind = hourly.optJSONArray("wind_speed_10m")
    val code = hourly.optJSONArray("weather_code")
    fun JSONArray?.num(i: Int): Double? =
        if (this == null || i >= length() || isNull(i)) null else optDouble(i).takeIf { !it.isNaN() }
    val hours = (0 until times.length()).map { i ->
        ForecastHour(
            time = Instant.ofEpochSecond(times.getLong(i)),
            temperatureC = temp.num(i),
            precipitationMm = precip.num(i),
            windKmh = wind.num(i),
            weatherCode = code.num(i)?.toInt(),
        )
    }
    return Forecast(hours)
}
