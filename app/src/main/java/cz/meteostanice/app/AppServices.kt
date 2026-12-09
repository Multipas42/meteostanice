package cz.meteostanice.app

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import cz.meteostanice.app.data.history.HistoryStore
import cz.meteostanice.app.data.page.PublicPageSource
import java.io.File

/** Společné pro aplikaci i sběr na pozadí (jedno úložiště nastavení, jeden soubor historie). */
internal val Context.settingsStore by preferencesDataStore(name = "settings")

internal val publicPageSource by lazy { PublicPageSource() }

private var history: HistoryStore? = null

@Synchronized
internal fun Context.historyStore(): HistoryStore =
    history ?: HistoryStore(File(applicationContext.filesDir, "historie.csv")).also { history = it }
