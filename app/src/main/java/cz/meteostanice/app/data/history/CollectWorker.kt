package cz.meteostanice.app.data.history

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import cz.meteostanice.app.historyStore
import cz.meteostanice.app.publicPageSource
import cz.meteostanice.app.settings.SettingsRepository
import cz.meteostanice.app.settings.SourceType
import cz.meteostanice.app.settingsStore
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Sběr na pozadí: jednou za 15 minut (nejkratší interval, který Android dovolí)
 * stáhne aktuální měření a připíše ho do historie. Ukázková data se neukládají.
 */
class CollectWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = SettingsRepository(applicationContext.settingsStore).settings.first()
        if (settings.source == SourceType.DEMO) return Result.success()
        // Všechny sledované stanice (Domov, Práce, chaty…); chyba u jedné nezastaví ostatní.
        for (station in settings.stations) {
            try {
                val o = publicPageSource.fetchCurrent(station.id)
                applicationContext.historyStore().append(o, HistoryOrigin.BACKGROUND)
            } catch (e: Exception) {
                // Chyba sítě apod.: další pokus přijde v příštím intervalu.
            }
        }
        return Result.success()
    }

    companion object {
        private const val NAME = "sber-dat"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<CollectWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
