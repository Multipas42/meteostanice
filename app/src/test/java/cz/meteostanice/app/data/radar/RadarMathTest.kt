package cz.meteostanice.app.data.radar

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class RadarMathTest {
    @Test fun fileNamesUseUtc5MinSteps() {
        val t = ChmiRadar.floor5(Instant.parse("2026-12-09T14:37:41Z"))
        assertEquals(Instant.parse("2026-12-09T14:35:00Z"), t)
        assertTrue(ChmiRadar.observedUrl(t).endsWith("/maxz/png/pacz2gmaps3.z_max3d.20261209.1435.0.png"))
        assertTrue(ChmiRadar.forecastUrl(t).endsWith("/fct_maxz/png/pacz2gmaps3.fct_z_max.20261209.1435.ft60s10.tar"))
    }

    @Test fun mercatorBasics() {
        assertEquals(0.5, Mercator.x(0.0), 1e-9)
        assertEquals(0.5, Mercator.y(0.0), 1e-9)
        assertTrue(Mercator.y(50.0) < 0.5) // sever je nahoře
    }

    @Test fun windowAroundBrnoIsInsideRadar() {
        val w = MapWindow.around(49.218, 16.631, 75.0)
        assertTrue(w.left > Mercator.x(ChmiRadar.WEST))
        assertTrue(w.right < Mercator.x(ChmiRadar.EAST))
        assertTrue(w.top > Mercator.y(ChmiRadar.NORTH))
        assertTrue(w.bottom < Mercator.y(ChmiRadar.SOUTH))
    }

    @Test fun readsTarEntries() {
        fun entry(name: String, data: ByteArray): ByteArray {
            val h = ByteArray(512)
            name.toByteArray().copyInto(h)
            String.format("%011o", data.size).toByteArray().copyInto(h, 124)
            h[156] = '0'.code.toByte()
            val padded = ByteArray(((data.size + 511) / 512) * 512)
            data.copyInto(padded)
            return h + padded
        }
        val tar = entry("b_20.png", byteArrayOf(2, 2)) + entry("a_10.png", byteArrayOf(1)) + ByteArray(1024)
        val files = readTar(tar)
        assertEquals(listOf("a_10.png", "b_20.png"), files.map { it.first })
        assertArrayEquals(byteArrayOf(2, 2), files[1].second)
    }
}
