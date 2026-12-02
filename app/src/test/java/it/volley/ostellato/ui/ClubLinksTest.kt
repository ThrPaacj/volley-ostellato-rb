package it.volley.ostellato.ui

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies external club links stay HTTPS-only (matching network_security_config.xml).
 */
class ClubLinksTest {

    @Test
    fun clubWebsiteUrl_isHttpsAndOfficialDomain() {
        assertTrue(CLUB_WEBSITE_URL.startsWith("https://"))
        assertTrue(CLUB_WEBSITE_URL.contains("volleyostellato.com"))
    }
}
