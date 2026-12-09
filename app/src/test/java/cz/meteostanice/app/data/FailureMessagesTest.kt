package cz.meteostanice.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FailureMessagesTest {
    private fun msg(reason: FailureReason, code: Int? = null) =
        describeFailure(WeatherSourceException(reason, "x", code), "IBRNO343")

    @Test fun texts() {
        assertEquals("Telefon není připojený k internetu.", msg(FailureReason.NO_INTERNET))
        assertEquals("Weather Underground neodpovídá.", msg(FailureReason.TIMEOUT))
        assertEquals(
            "Weather Underground odmítl požadavek (kód 403). Možná omezuje automatické stahování.",
            msg(FailureReason.REFUSED, 403),
        )
        assertEquals("Weather Underground má technické potíže (kód 503).", msg(FailureReason.SERVER_ERROR, 503))
        assertEquals("Stanice IBRNO343 nebyla nalezena. Zkontroluj ID v Nastavení.", msg(FailureReason.NOT_FOUND, 404))
        assertEquals(
            "Stránka stanice změnila podobu a aplikace z ní neumí přečíst data. Je potřeba upravit aplikaci.",
            msg(FailureReason.PAGE_CHANGED),
        )
        assertEquals("Neočekávaná chyba: boom", describeFailure(IllegalStateException("boom"), "IBRNO343"))
    }
}
