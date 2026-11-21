package it.volley.ostellato.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Session 2: registry tests — 5 entries with verified IDs and N. */
class CampionatiTest {

    @Test
    fun hasFiveCampionatiInDisplayOrder() {
        val list = Campionati.list()
        assertEquals(
            listOf("prima-divisione", "serie-c", "17fc", "u15f", "u13f"),
            list.map { it.key },
        )
    }

    @Test
    fun pastTeamCountsPerCampionato() {
        assertEquals(13, Campionati.PRIMA_DIVISIONE.pastTeamCount)
        assertEquals(14, Campionati.SERIE_C.pastTeamCount)
        assertEquals(6, Campionati.FC17.pastTeamCount)
        assertEquals(7, Campionati.U15F.pastTeamCount)
        assertEquals(5, Campionati.U13F.pastTeamCount)
    }

    @Test
    fun verifiedSeasonAndCampionatoIds() {
        assertEquals(2451 to 93377, Campionati.PRIMA_DIVISIONE.currentSeasonId to Campionati.PRIMA_DIVISIONE.currentCampionatoId)
        assertEquals(2333 to 85911, Campionati.PRIMA_DIVISIONE.pastSeasonId to Campionati.PRIMA_DIVISIONE.pastCampionatoId)

        assertEquals(2415 to 92491, Campionati.SERIE_C.currentSeasonId to Campionati.SERIE_C.currentCampionatoId)
        assertEquals(2297 to 84901, Campionati.SERIE_C.pastSeasonId to Campionati.SERIE_C.pastCampionatoId)

        assertEquals(2415 to 93822, Campionati.FC17.currentSeasonId to Campionati.FC17.currentCampionatoId)
        assertEquals(2297 to 86104, Campionati.FC17.pastSeasonId to Campionati.FC17.pastCampionatoId)

        assertEquals(2451 to 93454, Campionati.U15F.currentSeasonId to Campionati.U15F.currentCampionatoId)
        assertEquals(2333 to 86312, Campionati.U15F.pastSeasonId to Campionati.U15F.pastCampionatoId)

        assertEquals(2451 to 94544, Campionati.U13F.currentSeasonId to Campionati.U13F.currentCampionatoId)
        assertEquals(2333 to 87871, Campionati.U13F.pastSeasonId to Campionati.U13F.pastCampionatoId)
    }

    @Test
    fun getFallsBackToDefault() {
        assertEquals(Campionati.PRIMA_DIVISIONE, Campionati.get("prima-divisione"))
        assertEquals(Campionati.SERIE_C, Campionati.get("serie-c"))
        assertEquals(Campionati.FC17, Campionati.get("17fc"))
        assertEquals(Campionati.U15F, Campionati.get("u15f"))
        assertEquals(Campionati.U13F, Campionati.get("u13f"))
        assertEquals(Campionati.PRIMA_DIVISIONE, Campionati.get("unknown"))
        assertEquals(Campionati.PRIMA_DIVISIONE, Campionati.get(null))
    }

    @Test
    fun getByCampionatoId() {
        assertEquals(Campionati.PRIMA_DIVISIONE, Campionati.getByCampionatoId(93377))
        assertEquals(Campionati.PRIMA_DIVISIONE, Campionati.getByCampionatoId(85911))
        assertEquals(Campionati.SERIE_C, Campionati.getByCampionatoId(92491))
        assertEquals(Campionati.FC17, Campionati.getByCampionatoId(93822))
        assertEquals(Campionati.U15F, Campionati.getByCampionatoId(93454))
        assertEquals(Campionati.U15F, Campionati.getByCampionatoId(86312))
        assertEquals(Campionati.U13F, Campionati.getByCampionatoId(94544))
        assertEquals(Campionati.U13F, Campionati.getByCampionatoId(87871))
        assertNull(Campionati.getByCampionatoId(1))
    }

    @Test
    fun getBySeasonCampionato() {
        assertEquals(Campionati.SERIE_C, Campionati.getBySeasonCampionato(2415, 92491))
        assertEquals(Campionati.FC17, Campionati.getBySeasonCampionato(2297, 86104))
        assertEquals(Campionati.U15F, Campionati.getBySeasonCampionato(2451, 93454))
        assertEquals(Campionati.U13F, Campionati.getBySeasonCampionato(2451, 94544))
        assertNull(Campionati.getBySeasonCampionato(0, 0))
    }

    @Test
    fun titleIncludesLabelAndSeason() {
        assertEquals(
            "Prima Divisione Femminile — Stagione 2026/2027",
            Campionati.PRIMA_DIVISIONE.title,
        )
    }

    @Test
    fun ostellatoSocietaId() {
        assertEquals(4010, Campionati.OSTELLATO_SOCIETA_ID)
    }
}
