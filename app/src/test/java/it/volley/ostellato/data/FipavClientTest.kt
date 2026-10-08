package it.volley.ostellato.data

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 4: the fetch layer sends a browser UA (never hits live FIPAV). */
class FipavClientTest {

    @Test
    fun fetch_sendsBrowserUserAgent() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("<html></html>"))
        server.start()
        try {
            val client = FipavClient()
            val body = client.fetch(server.url("/page?btFiltro=CERCA").toString())
            assertEquals("<html></html>", body)
            val recorded = server.takeRequest()
            val ua = recorded.getHeader("User-Agent") ?: ""
            assertTrue("Mozilla" in ua)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun scrape_parsesFetchedHtml() {
        val html = javaClass.getResourceAsStream("/fixtures/current_2026_2027.html")!!
            .bufferedReader(Charsets.UTF_8).readText()
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(html))
        server.start()
        try {
            // Bypass URL building: fetch from the mock server, parse as PD current.
            val client = FipavClient()
            val fetched = client.fetch(server.url("/x").toString())
            val page = FipavParser.parsePage(fetched, seasonId = 2451, campionatoId = 93377)
            assertEquals(182, page.matches.size)
            assertEquals(14, page.standings.size)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun scrapeFor_usesRegistryIds() {
        var capturedUrl: String? = null
        val client = object : FipavClient() {
            override fun fetch(url: String): String {
                capturedUrl = url
                return "<html></html>"
            }
        }
        // Pure JVM: no Robolectric needed (no ApplicationProvider).
        val page = client.scrapeFor("serie-c", season = "past")
        assertEquals(2297, page.seasonId)
        assertEquals(84901, page.campionatoId)
        val url = requireNotNull(capturedUrl)
        assertTrue("StId=2297" in url && "CId=84901" in url)
        assertTrue("PId=29422" in url && "ComitatoId=35" in url)
        assertTrue("btFiltro=CERCA" in url)
    }
}
