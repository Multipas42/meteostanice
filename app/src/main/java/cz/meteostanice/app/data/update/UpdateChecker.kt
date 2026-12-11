package cz.meteostanice.app.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import cz.meteostanice.app.BuildConfig
import java.util.concurrent.TimeUnit

/** Stav kontroly verze: neznámý (ještě nezjištěno / chyba), aktuální, nebo je novější. */
sealed interface UpdateStatus {
    data object Unknown : UpdateStatus
    data object UpToDate : UpdateStatus
    data class Available(val version: String?) : UpdateStatus
}

/** Co o nejnovějším sestavení říká GitHub Release „nejnovejsi“. */
data class LatestRelease(val runNumber: Int?, val sha: String)

/** Z odpovědi GitHub API vytáhne číslo sestavení (z názvu „Verze 0.2.N …“) a commit. */
fun parseRelease(json: String): LatestRelease {
    val o = JSONObject(json)
    val name = o.optString("name", "")
    val run = Regex("""0\.2\.(\d+)""").find(name)?.groupValues?.get(1)?.toIntOrNull()
    return LatestRelease(run, o.optString("target_commitish", ""))
}

/**
 * Porovná nainstalovanou verzi s nejnovější. Přednostně podle čísla sestavení,
 * u starších vydání bez čísla podle commitu.
 */
fun compareVersions(latest: LatestRelease, myRun: Int, mySha: String): UpdateStatus = when {
    latest.runNumber != null ->
        if (latest.runNumber > myRun) UpdateStatus.Available("0.2.${latest.runNumber}") else UpdateStatus.UpToDate
    latest.sha.isEmpty() || !mySha.matches(Regex("[0-9a-f]{7,}")) -> UpdateStatus.Unknown
    latest.sha.startsWith(mySha) -> UpdateStatus.UpToDate
    else -> UpdateStatus.Available(null)
}

/** Stáhne údaje o vydání „nejnovejsi“ z veřejného GitHub API (bez přihlášení, limit 60 dotazů/h). */
class GitHubUpdateChecker(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun latest(): LatestRelease = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Meteostanice-Android")
            .build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
            parseRelease(r.body?.string() ?: throw java.io.IOException("Prázdná odpověď"))
        }
    }

    companion object {
        // Telefon: vydání „nejnovejsi“, tablet: vydání „tablet“ (viz productFlavors).
        const val RELEASE_API = "https://api.github.com/repos/Multipas42/meteostanice/releases/tags/" + BuildConfig.RELEASE_TAG
    }
}
