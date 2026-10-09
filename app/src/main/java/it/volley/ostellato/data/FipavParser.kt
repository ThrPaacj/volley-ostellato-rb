package it.volley.ostellato.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Jsoup port of the `volley/app/scrape.py` parsers (Session 4).
 *
 * Quirks preserved from the Python source:
 * - `table.tbl-risultati` rows must have exactly 8 `td` cells (header rows
 *   use `th` and are skipped);
 * - `table.tbl-classifica` rows need at least 13 cells;
 * - team identity comes from the logo URL (`/Societa/img/<id>/`), standings
 *   cells carry no `title` attribute;
 * - standings decimals use the Italian comma (`4,18` -> `4.18`);
 * - kickoff dates are `dd/MM/yy HH:mm` (or 4-digit year);
 * - venue comes from the HTML-encoded `info` tooltip: the first
 *   `<p>` (non-`designazione`) holds `NAME<br/>CITY<br/>ADDRESS`,
 *   joined as `NAME, CITY, ADDRESS`; referee `<p class="designazione">`
 *   paragraphs are skipped.
 */
object FipavParser {
    private val LOGO_ID_RE = Regex("""/Societa/img/(\d+)/""")
    private val RESULT_RE = Regex("""(\d+)\s*-\s*(\d+)""")
    private val ID_RE = Regex("""_(\d+)$""")
    private val INT_RE = Regex("""-?\d+""")
    private val FLOAT_RE = Regex("""-?\d+(?:[.,]\d+)?""")

    private val DATE_FORMATS = listOf(
        DateTimeFormatter.ofPattern("dd/MM/yy HH:mm"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"),
    )

    fun parseMatches(html: String, campionatoName: String? = null): List<ScrapedMatch> {
        val doc = Jsoup.parse(html)
        val table = doc.selectFirst("table.tbl-risultati") ?: return emptyList()
        val resolvedName = campionatoName
            ?: table.selectFirst("caption")?.text()?.trim()?.takeIf { it.isNotEmpty() }
        val out = mutableListOf<ScrapedMatch>()
        for (row in table.select("tr")) {
            val cells = directCells(row)
            if (cells.size != 8) continue
            val kickoff = parseKickoff(cells[2].text())
            val home = parseTeamCell(cells[3])
            val away = parseTeamCell(cells[4])
            val resultText = cells[5].text().trim()
            val resultMatch = RESULT_RE.find(resultText)
            val setsHome = resultMatch?.groupValues?.get(1)?.toIntOrNull()
            val setsAway = resultMatch?.groupValues?.get(2)?.toIntOrNull()
            val parziali = cells[6].select("span.parziali").map { it.text().trim() }
                .filter { it.isNotEmpty() }
            out.add(
                ScrapedMatch(
                    gara = toInt(cells[0].text()),
                    giornata = toInt(cells[1].text()),
                    kickoffAt = kickoff,
                    home = home,
                    away = away,
                    sourceMatchId = matchIdFrom(cells[5]),
                    setsHome = setsHome,
                    setsAway = setsAway,
                    result = if (resultMatch != null) resultText else null,
                    setsDetail = parziali.joinToString(" ").takeIf { it.isNotEmpty() },
                    status = parseStatus(cells[7]),
                    venue = parseVenue(cells[7]),
                    campionatoName = resolvedName,
                ),
            )
        }
        return out
    }

    fun parseStandings(html: String): List<ScrapedStanding> {
        val doc = Jsoup.parse(html)
        val table = doc.selectFirst("table.tbl-classifica") ?: return emptyList()
        val out = mutableListOf<ScrapedStanding>()
        for (row in table.select("tr")) {
            val cells = directCells(row)
            if (cells.size < 13) continue
            out.add(
                ScrapedStanding(
                    pos = toInt(cells[0].text()),
                    team = parseTeamCell(cells[1]),
                    points = toInt(cells[2].text()),
                    pg = toInt(cells[3].text()),
                    pv = toInt(cells[4].text()),
                    pp = toInt(cells[5].text()),
                    sf = toInt(cells[6].text()),
                    ss = toInt(cells[7].text()),
                    qs = toFloat(cells[8].text()),
                    pf = toInt(cells[9].text()),
                    ps = toInt(cells[10].text()),
                    qp = toFloat(cells[11].text()),
                    penalty = toInt(cells[12].text()),
                ),
            )
        }
        return out
    }

    fun parsePage(html: String, seasonId: Int, campionatoId: Int): ScrapedPage {
        val doc = Jsoup.parse(html)
        val table = doc.selectFirst("table.tbl-risultati")
        val name = table?.selectFirst("caption")?.text()?.trim()?.takeIf { it.isNotEmpty() }
        return ScrapedPage(
            seasonId = seasonId,
            campionatoId = campionatoId,
            campionatoName = name,
            matches = parseMatches(html, name),
            standings = parseStandings(html),
        )
    }

    // --- helpers (mirrors the private helpers in scrape.py) ---

    /** Direct `td` children only (mirrors `find_all("td", recursive=False)`). */
    private fun directCells(row: Element): List<Element> =
        row.children().filter { it.tagName() == "td" }

    internal fun toInt(value: String?, default: Int = 0): Int {
        if (value == null) return default
        val match = INT_RE.find(value.replace(".", ""))
        return match?.value?.toIntOrNull() ?: default
    }

    internal fun toFloat(value: String?, default: Double = 0.0): Double {
        if (value == null) return default
        val match = FLOAT_RE.find(value) ?: return default
        return match.value.replace(",", ".").toDoubleOrNull() ?: default
    }

    internal fun societaIdFromLogo(src: String?): Int? {
        if (src.isNullOrEmpty()) return null
        return LOGO_ID_RE.find(src)?.groupValues?.get(1)?.toIntOrNull()
    }

    /** `16/10/26 21:00` -> `2026-10-16T21:00:00` (null when unparseable). */
    internal fun parseKickoff(value: String): String? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return null
        for (fmt in DATE_FORMATS) {
            try {
                val dt = LocalDateTime.parse(trimmed, fmt)
                return dt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
            } catch (_: DateTimeParseException) {
                continue
            }
        }
        return null
    }

    internal fun parseTeamCell(cell: Element): ScrapedTeam {
        val img = cell.selectFirst("img")
        val logoUrl = img?.attr("src")?.takeIf { it.isNotEmpty() }
        return ScrapedTeam(
            societaId = societaIdFromLogo(logoUrl),
            nameDisplay = cell.text().trim(),
            nameSocieta = cell.attr("title").takeIf { it.isNotEmpty() },
            logoUrl = logoUrl,
        )
    }

    internal fun matchIdFrom(cell: Element): Long? {
        val id = cell.id().takeIf { it.isNotEmpty() } ?: return null
        return ID_RE.find(id)?.groupValues?.get(1)?.toLongOrNull()
    }

    internal fun parseStatus(cell: Element): String? =
        cell.selectFirst("span[id^=StatoGara_] img")?.attr("title")?.takeIf { it.isNotEmpty() }

    internal fun parseVenue(cell: Element): String? {
        val title = cell.selectFirst("img[src*=info]")?.attr("title")?.takeIf { it.isNotEmpty() }
            ?: return null
        // Jsoup already decodes entities in attribute values; handle both
        // the decoded fragment and a still-encoded fallback.
        val candidates = listOf(
            title,
            Parser.unescapeEntities(title, false),
        ).distinct()
        for (fragmentHtml in candidates) {
            val body = Jsoup.parseBodyFragment(fragmentHtml)
            val venueP = body.select("p").firstOrNull { !it.hasClass("designazione") }
            if (venueP != null) {
                val parts = venueParts(venueP)
                if (parts.isNotEmpty()) return parts.joinToString(", ")
            }
            // Fallback for tooltips without a <p> wrapper: old <b>-only.
            val bold = body.selectFirst("b")?.text()?.trim()?.takeIf { it.isNotEmpty() }
            if (bold != null) return bold
        }
        return null
    }

    /** Split a venue `<p>` on `<br/>` into `NAME, CITY, ADDRESS` parts. */
    internal fun venueParts(paragraph: Element): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        fun flush() {
            val cleaned = current.toString().trim().replace(Regex("\\s+"), " ")
            if (cleaned.isNotEmpty()) parts.add(cleaned)
            current.clear()
        }
        for (node in paragraph.childNodes()) {
            when (node) {
                is Element ->
                    if (node.tagName() == "br") {
                        flush()
                    } else {
                        current.append(node.text()).append(' ')
                    }
                is TextNode -> current.append(node.text())
                else -> current.append(node.outerHtml())
            }
        }
        flush()
        return parts
    }
}
