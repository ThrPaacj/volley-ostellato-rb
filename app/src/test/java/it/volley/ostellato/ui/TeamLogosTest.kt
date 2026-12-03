package it.volley.ostellato.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Session 12: JVM tests for the logo-URL resolver (no network, no Coil).
 * Fixture paths mirror `FipavParserTest` (`/mngArea/Societa/img/<id>/...`).
 */
class TeamLogosTest {

    @Test
    fun nullAndBlank_resolveToNull() {
        assertNull(resolveLogoUrl(null, "prima-divisione"))
        assertNull(resolveLogoUrl("", "prima-divisione"))
        assertNull(resolveLogoUrl("   ", "serie-c"))
    }

    @Test
    fun absoluteUrl_passesThrough() {
        val absolute = "https://ferrara.portalefipav.net/mngArea/Societa/img/4010/Loghi/LogoS4010.png"
        assertEquals(absolute, resolveLogoUrl(absolute, "prima-divisione"))
        assertEquals(absolute, resolveLogoUrl("  $absolute  ", "serie-c"))
    }

    @Test
    fun relativePd_resolvesToFerraraHost() {
        assertEquals(
            "https://ferrara.portalefipav.net/mngArea/Societa/img/4010/Loghi/LogoS4010.png",
            resolveLogoUrl("/mngArea/Societa/img/4010/Loghi/LogoS4010.png", "prima-divisione"),
        )
    }

    @Test
    fun relativeSerieC_resolvesToCrerHost() {
        assertEquals(
            "https://crer.portalefipav.net/mngArea/Societa/img/4732/Loghi/LogoS4732.jpg",
            resolveLogoUrl("/mngArea/Societa/img/4732/Loghi/LogoS4732.jpg", "serie-c"),
        )
    }

    @Test
    fun relative17fc_resolvesToCrerHost() {
        assertEquals(
            "https://crer.portalefipav.net/mngArea/Societa/img/4010/Loghi/LogoS4010.png",
            resolveLogoUrl("/mngArea/Societa/img/4010/Loghi/LogoS4010.png", "17fc"),
        )
    }

    @Test
    fun relativeYouth_resolveToFerraraHost() {
        assertEquals(
            "https://ferrara.portalefipav.net/mngArea/Societa/img/4010/Loghi/LogoS4010.png",
            resolveLogoUrl("/mngArea/Societa/img/4010/Loghi/LogoS4010.png", "u15f"),
        )
        assertEquals(
            "https://ferrara.portalefipav.net/mngArea/Societa/img/4010/Loghi/LogoS4010.png",
            resolveLogoUrl("/mngArea/Societa/img/4010/Loghi/LogoS4010.png", "u13f"),
        )
    }

    @Test
    fun unknownKey_fallsBackToDefaultHost() {
        assertEquals(
            "https://crer.portalefipav.net/mngArea/Societa/img/4010/Loghi/LogoS4010.png",
            resolveLogoUrl("/mngArea/Societa/img/4010/Loghi/LogoS4010.png", "unknown-key"),
        )
        assertEquals(
            "https://crer.portalefipav.net/mngArea/Societa/img/4010/Loghi/LogoS4010.png",
            resolveLogoUrl("/mngArea/Societa/img/4010/Loghi/LogoS4010.png", null),
        )
    }
}
