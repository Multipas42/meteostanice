package cz.meteostanice.app.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import cz.meteostanice.app.domain.WindUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val repo by lazy {
        SettingsRepository(
            PreferenceDataStoreFactory.create(scope = scope) { tmp.newFile("settings.preferences_pb") }
        )
    }

    @After fun tearDown() = scope.cancel()

    @Test fun defaults() = runBlocking {
        val s = repo.settings.first()
        assertEquals(SourceType.PUBLIC_PAGE, s.source)
        assertEquals(5, s.refreshMinutes)
        assertEquals(WindUnit.METERS_PER_SECOND, s.windUnit)
        assertEquals(15, s.offlineMinutes)
        assertEquals("", s.apiKey)
        assertEquals("IBRNO343", s.stationId)
        assertEquals("Slezak Hill", s.stationName)
    }

    @Test fun savesAndClamps() = runBlocking {
        repo.setRefreshMinutes(1)
        repo.setOfflineMinutes(500)
        repo.setWindUnit(WindUnit.KILOMETERS_PER_HOUR)
        repo.setApiKey("  abc123  ")
        repo.setStationId(" ibrno999 ")
        val s = repo.settings.first()
        assertEquals(2, s.refreshMinutes)
        assertEquals(120, s.offlineMinutes)
        assertEquals(WindUnit.KILOMETERS_PER_HOUR, s.windUnit)
        assertEquals("abc123", s.apiKey)
        assertEquals("IBRNO999", s.stationId)
    }

    @Test fun unavailableSourceFallsBackToDefault() = runBlocking {
        repo.setSource(SourceType.API)
        assertEquals(SourceType.PUBLIC_PAGE, repo.settings.first().source)
    }

    @Test fun blankStationIdFallsBackToDefault() = runBlocking {
        repo.setStationId("   ")
        assertEquals("IBRNO343", repo.settings.first().stationId)
    }
}
