package it.volley.ostellato.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 10: JVM tests for the palestra-navigation helpers (no emulator,
 * no Maps app). The 17FC address mirrors gara 3012 from
 * `FipavParserTest.fc17_firstMatchIsOstellatoAtHome`.
 */
class VenueMapsTest {

    @Test
    fun venueQuery_nullAndBlank() {
        assertNull(venueQuery(null))
        assertNull(venueQuery(""))
        assertNull(venueQuery("   "))
    }

    @Test
    fun venueQuery_trims() {
        assertEquals(
            "PALAZZETTO DELLO SPORT, OSTELLATO FE, VIA MARCAVALLO 35-B",
            venueQuery("  PALAZZETTO DELLO SPORT, OSTELLATO FE, VIA MARCAVALLO 35-B\n"),
        )
    }

    @Test
    fun mapsUri_encodes17FCAddress() {
        val query = "PALAZZETTO DELLO SPORT, OSTELLATO FE, VIA MARCAVALLO 35-B"
        assertEquals(
            "geo:0,0?q=PALAZZETTO%20DELLO%20SPORT%2C%20OSTELLATO%20FE%2C%20VIA%20MARCAVALLO%2035-B",
            mapsUri(query),
        )
        assertEquals(mapsUri(query), mapsGeoUri(query))
    }

    @Test
    fun mapsWebUri_fallbackEncodesSameQuery() {
        val query = "PALAZZETTO DELLO SPORT, OSTELLATO FE, VIA MARCAVALLO 35-B"
        assertEquals(
            "https://www.google.com/maps/search/?api=1&query=" +
                "PALAZZETTO%20DELLO%20SPORT%2C%20OSTELLATO%20FE%2C%20VIA%20MARCAVALLO%2035-B",
            mapsWebUri(query),
        )
    }

    @Test
    fun mapsUri_noPlusForSpacesAndCommaEncoded() {
        val uri = mapsUri("Palasport nuovo Pederzini, CALDERARA DI RENO BO, Via Garibaldi, 8")
        assertTrue(uri.startsWith("geo:0,0?q="))
        assertFalse("spaces must be %20, not +", uri.contains("+"))
        assertTrue(uri.contains("%20"))
        assertTrue(uri.contains("%2C"))
    }

    @Test
    fun mapsUri_encodesNonAscii() {
        assertEquals(
            "geo:0,0?q=CITT%C3%80%20FE%2C%20VIA%20ROMA%201",
            mapsUri("CITTÀ FE, VIA ROMA 1"),
        )
    }
}
