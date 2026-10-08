package it.volley.ostellato.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 4: URL contract — `btFiltro=CERCA` + browser UA + registry sources. */
class FipavUrlsTest {

    @Test
    fun buildUrl_hasMandatoryFilterFlag() {
        val url = FipavUrls.buildUrl(2451, 93377)
        assertTrue("btFiltro=CERCA" in url)
        assertTrue("StId=2451" in url)
        assertTrue("CId=93377" in url)
        assertTrue("ComitatoId=71" in url)
        assertTrue("PId=10133" in url)
    }

    @Test
    fun buildUrl_addsGiornataFilter() {
        assertTrue("GG=12" in FipavUrls.buildUrl(2451, 93377, giornata = 12))
        assertTrue("GG=" !in FipavUrls.buildUrl(2451, 93377))
    }

    @Test
    fun sourceFor_knownAndUnknownIds() {
        assertEquals(
            Triple("https://crer.portalefipav.net/risultati-classifiche.aspx", 29422, 35),
            FipavUrls.sourceFor(2415, 92491),
        )
        assertTrue(FipavUrls.sourceFor(2297, 84901).first.startsWith("https://crer."))
        assertEquals(
            Triple("https://ferrara.portalefipav.net/risultati-classifiche.aspx", 10133, 71),
            FipavUrls.sourceFor(1, 2),
        )
    }

    @Test
    fun buildUrlFor_registryEntries() {
        val serieC = FipavUrls.buildUrlFor("serie-c", "current")
        assertTrue("btFiltro=CERCA" in serieC)
        assertTrue("PId=29422" in serieC && "ComitatoId=35" in serieC)
        assertTrue("StId=2415" in serieC && "CId=92491" in serieC)
        val past = FipavUrls.buildUrlFor("serie-c", "past")
        assertTrue("StId=2297" in past && "CId=84901" in past)

        val fc17 = FipavUrls.buildUrlFor("17fc", "current")
        assertTrue("StId=2415" in fc17 && "CId=93822" in fc17)
        val fc17past = FipavUrls.buildUrlFor("17fc", "past")
        assertTrue("StId=2297" in fc17past && "CId=86104" in fc17past)
    }

    @Test
    fun browserUa_isBrowserLike() {
        assertTrue("Mozilla" in FipavUrls.BROWSER_UA)
    }
}
