package it.volley.ostellato.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Session 5: pure JVM tests for the UI selection/formatting logic
 * (no database, no emulator). Mirrors `volley/app/main.py` semantics.
 */
class VolleyUiLogicTest {

    // --- matchesHeadingFor (mirrors _select_view headings) ---

    @Test
    fun heading_explicitGiornata() {
        assertEquals("Gare — 1ª giornata", matchesHeadingFor(1, false, 1))
        assertEquals("Gare — 13ª giornata", matchesHeadingFor(13, false, 13))
    }

    @Test
    fun heading_todayMatches() {
        assertEquals("Gare di oggi", matchesHeadingFor(null, true, null))
    }

    @Test
    fun heading_fallbackToUpcoming() {
        assertEquals("Gare — 2ª giornata", matchesHeadingFor(null, false, 2))
    }

    @Test
    fun heading_nothingScheduled() {
        assertEquals("Gare", matchesHeadingFor(null, false, null))
    }

    // --- bannerFor ---

    @Test
    fun banner_emptySeed() {
        assertEquals(
            "Dati non ancora caricati",
            bannerFor(null, false, null, isEmptySeed = true),
        )
    }

    @Test
    fun banner_explicitGiornataHasNone() {
        assertNull(bannerFor(3, false, null, isEmptySeed = false))
    }

    @Test
    fun banner_todayMatchesHaveNone() {
        assertNull(bannerFor(null, true, null, isEmptySeed = false))
    }

    @Test
    fun banner_fallbackToUpcoming() {
        assertEquals(
            "Nessuna gara oggi — prossima giornata: 1",
            bannerFor(null, false, 1, isEmptySeed = false),
        )
    }

    @Test
    fun banner_nothingScheduled() {
        assertEquals("Nessuna gara oggi.", bannerFor(null, false, null, isEmptySeed = false))
    }

    // --- GiornataMemory (giornata preserved across campionato switch) ---

    @Test
    fun giornataMemory_defaultsToOggi() {
        assertNull(GiornataMemory().restore("prima-divisione"))
    }

    @Test
    fun giornataMemory_preservedAcrossSwitch() {
        val memory = GiornataMemory()
        memory.save("prima-divisione", 5)
        memory.save("prima-divisione", memory.restore("prima-divisione"))
        // Switch away (serie-c untouched -> Oggi) and back.
        assertNull(memory.restore("serie-c"))
        memory.save("serie-c", null)
        assertEquals(5, memory.restore("prima-divisione"))
        assertNull(memory.restore("serie-c"))
    }

    @Test
    fun giornataMemory_explicitOggiIsKept() {
        val memory = GiornataMemory()
        memory.save("17fc", 2)
        memory.save("17fc", null) // user picks "Oggi"
        assertNull(memory.restore("17fc"))
        assertEquals(mapOf("17fc" to null), memory.snapshot())
    }

    // --- formatKickoff (mirrors strftime('%d/%m/%y %H:%M')) ---

    @Test
    fun formatKickoff_fullTimestamp() {
        assertEquals("15/10/26 21:15", formatKickoff("2026-10-15T21:15:00"))
    }

    @Test
    fun formatKickoff_nullBlankOrGarbage() {
        assertEquals("-", formatKickoff(null))
        assertEquals("-", formatKickoff(""))
        assertEquals("-", formatKickoff("  "))
        assertEquals("-", formatKickoff("not-a-date"))
        assertEquals("-", formatKickoff("2026-10-15"))
    }

    // --- formatItNum (mirrors the it_num filter) ---

    @Test
    fun formatItNum_commaDecimals() {
        assertEquals("4,18", formatItNum(4.18))
        assertEquals("1,25", formatItNum(1.25))
        assertEquals("-", formatItNum(null))
    }

    // --- formatResult ---

    @Test
    fun formatResult_unplayedIsDash() {
        assertEquals("-", formatResult(null))
        assertEquals("3 - 0", formatResult("3 - 0"))
    }
}
