package cz.meteostanice.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateCheckerTest {
    @Test fun parsesRunNumberFromTitle() {
        val r = parseRelease("""{"name":"Verze 0.2.31 (main)","target_commitish":"abcdef1234"}""")
        assertEquals(LatestRelease(31, "abcdef1234"), r)
    }

    @Test fun oldTitleWithoutNumber() {
        val r = parseRelease("""{"name":"Nejnovější verze (main)","target_commitish":"abcdef1234"}""")
        assertEquals(null, r.runNumber)
    }

    @Test fun newerRunIsAvailable() {
        assertEquals(UpdateStatus.Available("0.2.31"), compareVersions(LatestRelease(31, "x"), 29, "abcdef1"))
    }

    @Test fun sameOrOlderRunIsUpToDate() {
        assertEquals(UpdateStatus.UpToDate, compareVersions(LatestRelease(29, "x"), 29, "abcdef1"))
        assertEquals(UpdateStatus.UpToDate, compareVersions(LatestRelease(28, "x"), 29, "abcdef1"))
    }

    @Test fun fallbackToCommit() {
        assertEquals(UpdateStatus.UpToDate, compareVersions(LatestRelease(null, "abcdef1234"), 29, "abcdef1"))
        assertEquals(UpdateStatus.Available(null), compareVersions(LatestRelease(null, "9999991234"), 29, "abcdef1"))
        assertEquals(UpdateStatus.Unknown, compareVersions(LatestRelease(null, "9999991234"), 1, "lokální"))
    }
}
