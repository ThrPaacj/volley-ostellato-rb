package it.volley.ostellato.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate
import it.volley.ostellato.data.MatchEntity
import it.volley.ostellato.data.MatchWithTeams
import it.volley.ostellato.data.StandingEntity
import it.volley.ostellato.data.StandingWithTeam
import it.volley.ostellato.data.TeamEntity

/**
 * Session 7 core UI: header + campionato/giornata dropdowns + partite list
 * (with win probability `%` next to each team and last-5 forma `V/S + ▲/▼/▬`
 * below the name, mirroring the web `home.html`) + classifica table
 * (offline seed data). Ostellato rows are highlighted; Italian strings and
 * the web empty states are preserved.
 *
 * The header mirrors the web `site-head`: `Ultimo aggiornamento: ...` stamp
 * (per-campionato `last_refresh:<chiave>`) + `Aggiorna dati` button for the
 * current campionato; the transient refresh outcome (`flash`, web
 * `_refresh_flash`) renders above the giornata banner. Offline the cached
 * data keeps showing with the error flash.
 *
 * Session 8: `VolleyApp` auto-refreshes stale campionati on `ON_START`
 * (silent, throttled at 6h) so opening the app updates the data without
 * tapping the button.
 *
 * Session 11: the `Aggiorna dati` button is additionally gated on manual
 * staleness (`canManualRefresh`, 15 min per campionato): continuous taps
 * stay disabled and a blocked tap shows an info flash instead of fetching.
 *
 * Session 10: each match shows its palestra address (`matches.venue`,
 * offline from Room) with a `Naviga` button opening Maps via
 * `ACTION_VIEW` (`geo:0,0?q=` + Google-Maps-https fallback); the venue
 * line is bold when Ostellato plays at home, hidden when unknown.
 *
 * Session 12: team logos near names (`teams.logo_url` resolved per
 * campionato host via `resolveLogoUrl`, Coil `AsyncImage` with
 * initial-letter placeholder; offline shows cache/placeholder, never
 * crashes).
 */
@Composable
fun VolleyApp(
    viewModel: VolleyViewModel = viewModel(),
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) viewModel.autoRefreshOnStart()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    VolleyScreen(
        state = state,
        onCampionato = viewModel::selectCampionato,
        onGiornata = viewModel::selectGiornata,
        onRefresh = viewModel::refreshData,
        onTeamClick = viewModel::selectTeam,
        onDismissTeam = viewModel::clearSelectedTeam,
        modifier = modifier,
    )
}

@Composable
fun VolleyScreen(
    state: VolleyUiState,
    onCampionato: (String) -> Unit,
    onGiornata: (Int?) -> Unit,
    onRefresh: () -> Unit,
    onTeamClick: (Long) -> Unit = {},
    onDismissTeam: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showSchedule by remember { mutableStateOf(false) }
    Scaffold(modifier = modifier) { innerPadding ->
        // The Calendario tab owns its scroll (LazyColumn auto-scrolls to
        // the first upcoming match), so the outer Column scrolls only for
        // the Campionati tab.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(if (showSchedule) Modifier else Modifier.verticalScroll(rememberScrollState()))
                .padding(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0D47A1))
                    .padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    OstellatoLogo(modifier = Modifier.size(44.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Volley Ostellato",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFEB00),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            TabRow(selectedTabIndex = if (showSchedule) 1 else 0) {
                Tab(
                    selected = !showSchedule,
                    onClick = { showSchedule = false },
                    text = { Text("Campionati") },
                )
                Tab(
                    selected = showSchedule,
                    onClick = { showSchedule = true },
                    text = { Text("Calendario") },
                )
            }
            Spacer(Modifier.height(8.dp))
            if (showSchedule) {
                OstellatoSchedule(
                    schedule = state.ostellatoSchedule,
                    today = state.today,
                    modifier = Modifier.weight(1f),
                )
                return@Column
            }
            Text(state.title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Ultimo aggiornamento: ${state.lastUpdate}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onRefresh,
                    enabled = !state.refreshing && !state.loading && state.canManualRefresh,
                ) {
                    Text(if (state.refreshing) "Aggiornamento…" else "Aggiorna dati")
                }
            }
            Spacer(Modifier.height(12.dp))

            CampionatoDropdown(state, onCampionato)
            Spacer(Modifier.height(8.dp))
            GiornataDropdown(state, onGiornata)
            Spacer(Modifier.height(12.dp))

            if (state.loading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                return@Column
            }

            state.flash?.let { Flash(text = it, isError = state.flashIsError) }
            state.banner?.let { Banner(text = it) }

            Text(state.matchesHeading, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (state.matches.isEmpty()) {
                Text("Nessuna gara da mostrare.", style = MaterialTheme.typography.bodyMedium)
            } else {
                state.matches.forEach { row -> MatchCard(row, state.probs, state.forma, onTeamClick) }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                "Classifica — Stagione ${state.seasonName}",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            if (state.standings.isEmpty()) {
                Text("Classifica non ancora disponibile.", style = MaterialTheme.typography.bodyMedium)
            } else {
                StandingsTable(state.standings, onTeamClick)
            }
            state.selectedTeam?.let { team ->
                TeamMatchesDialog(
                    teamName = team.nameDisplay,
                    campionatoLabel = state.campionati.firstOrNull { it.key == state.campionatoKey }?.label
                        ?: state.title,
                    matches = state.teamMatches,
                    selectedTeamId = team.id,
                    onDismiss = onDismissTeam,
                )
            }
        }
    }
}

@Composable
private fun Banner(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(8.dp),
    )
}

@Composable
private fun Flash(text: String, isError: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold,
        color = if (isError) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .background(
                if (isError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
            )
            .padding(8.dp),
    )
}

/**
 * "Calendario" tab: all Ostellato matches across the 5 leagues (current
 * seasons), ordered by kickoff date (DAO order, nulls last). Each row shows
 * date, campionato, teams, result and palestra. On open (and when the data
 * arrives) the list jumps to the first row with kickoff date >= [today].
 */
@Composable
private fun OstellatoSchedule(
    schedule: List<MatchWithTeams>,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val targetIndex = remember(schedule, today) { firstUpcomingIndex(schedule, today) }
    val listState = rememberLazyListState()
    LaunchedEffect(schedule, today) {
        // +1: the header occupies item 0.
        if (targetIndex >= 0) listState.scrollToItem(targetIndex + 1)
    }
    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        item {
            Text("Calendario Ostellato", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                if (schedule.isEmpty()) {
                    "Nessuna gara dell'Ostellato in programma."
                } else {
                    "${schedule.size} gare — Prima Divisione, Serie C, 17FC, U15F, U13F"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            if (schedule.isEmpty()) {
                Text("Nessuna gara da mostrare.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        items(schedule, key = { it.match.id }) { row -> OstellatoScheduleCard(row) }
    }
}

@Composable
private fun OstellatoScheduleCard(row: MatchWithTeams) {
    val context = LocalContext.current
    val venue = venueQuery(row.match.venue)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    formatKickoff(row.match.kickoffAt),
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    scheduleCampionatoLabel(row),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                "${row.match.giornata}ª giornata · ${formatResult(row.match.result)}",
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(4.dp))
            ScheduleTeamRow(row.home)
            ScheduleTeamRow(row.away)
            row.match.setsDetail?.let { detail ->
                Spacer(Modifier.height(4.dp))
                Text(detail, style = MaterialTheme.typography.bodySmall)
            }
            if (venue != null) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = venue,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (row.home.isOstellato) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { openVenueInMaps(context, venue) }) {
                        Text("Naviga")
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleTeamRow(team: it.volley.ostellato.data.TeamEntity) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamLogo(
            logoUrl = team.logoUrl,
            campionatoKey = team.campionato,
            teamName = team.nameDisplay,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = team.nameDisplay,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (team.isOstellato) FontWeight.Bold else FontWeight.Normal,
            color = if (team.isOstellato) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CampionatoDropdown(state: VolleyUiState, onCampionato: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val current = state.campionati.firstOrNull { it.key == state.campionatoKey }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
    ) {
        OutlinedTextField(
            value = current?.label ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text("Campionato") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            state.campionati.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        expanded = false
                        if (option.key != state.campionatoKey) onCampionato(option.key)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GiornataDropdown(state: VolleyUiState, onGiornata: (Int?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
    ) {
        OutlinedTextField(
            value = state.selectedGiornata?.toString() ?: "Oggi",
            onValueChange = {},
            readOnly = true,
            label = { Text("Giornata") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text("Oggi") },
                onClick = {
                    expanded = false
                    if (state.selectedGiornata != null) onGiornata(null)
                },
            )
            state.giornate.forEach { giornata ->
                DropdownMenuItem(
                    text = { Text(giornata.toString()) },
                    onClick = {
                        expanded = false
                        if (giornata != state.selectedGiornata) onGiornata(giornata)
                    },
                )
            }
        }
    }
}

@Composable
private fun MatchCard(
    row: MatchWithTeams,
    probs: Map<Long, Pair<Int, Int>>,
    forma: Map<Long, FormaDisplay>,
    onTeamClick: (Long) -> Unit = {},
) {
    val context = LocalContext.current
    val ostellato = row.home.isOstellato || row.away.isOstellato
    val (homePct, awayPct) = probs[row.match.id] ?: (null to null)
    val venue = venueQuery(row.match.venue)
    Card(
        colors = if (ostellato) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "${formatKickoff(row.match.kickoffAt)} · ${row.match.giornata}ª giornata",
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    formatResult(row.match.result),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(4.dp))
            TeamLine(
                teamId = row.home.id,
                name = row.home.nameDisplay,
                logoUrl = row.home.logoUrl,
                campionatoKey = row.home.campionato,
                probPct = homePct,
                forma = forma[row.home.id],
                isOstellato = row.home.isOstellato,
                onTeamClick = onTeamClick,
            )
            TeamLine(
                teamId = row.away.id,
                name = row.away.nameDisplay,
                logoUrl = row.away.logoUrl,
                campionatoKey = row.away.campionato,
                probPct = awayPct,
                forma = forma[row.away.id],
                isOstellato = row.away.isOstellato,
                onTeamClick = onTeamClick,
            )
            row.match.setsDetail?.let { detail ->
                Spacer(Modifier.height(4.dp))
                Text(detail, style = MaterialTheme.typography.bodySmall)
            }
            if (venue != null) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = venue,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (row.home.isOstellato) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { openVenueInMaps(context, venue) }) {
                        Text("Naviga")
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamLine(
    teamId: Long,
    name: String,
    logoUrl: String?,
    campionatoKey: String?,
    probPct: Int?,
    forma: FormaDisplay?,
    isOstellato: Boolean,
    onTeamClick: (Long) -> Unit = {},
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TeamLogo(
                logoUrl = logoUrl,
                campionatoKey = campionatoKey,
                teamName = name,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isOstellato) FontWeight.Bold else FontWeight.Normal,
                color = if (isOstellato) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier
                    .weight(1f)
                    .clickable { onTeamClick(teamId) },
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatProb(probPct),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        forma?.let { FormaLine(it) }
    }
}

private val FormaGreen = Color(0xFF1A7F37)
private val FormaRed = Color(0xFFD1242F)

@Composable
private fun FormaLine(forma: FormaDisplay) {
    Text(
        text = buildAnnotatedString {
            forma.letters.forEach { letter ->
                withStyle(SpanStyle(color = if (letter == "V") FormaGreen else FormaRed, fontWeight = FontWeight.Bold)) {
                    append(letter)
                }
                append(" ")
            }
            val arrowColor = when (forma.dir) {
                "up" -> FormaGreen
                "down" -> FormaRed
                else -> Color.Gray
            }
            val arrowWeight = if (forma.dir == "flat") FontWeight.Normal else FontWeight.Bold
            withStyle(SpanStyle(color = arrowColor, fontWeight = arrowWeight)) {
                append(forma.arrow)
            }
        },
        style = MaterialTheme.typography.bodySmall,
    )
}

private val PosWidth = 44.dp
private val TeamWidth = 190.dp
private val NumWidth = 52.dp

@Composable
private fun StandingsTable(
    rows: List<StandingWithTeam>,
    onTeamClick: (Long) -> Unit = {},
) {
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeaderCell("Pos.", PosWidth)
                HeaderCell("Squadra", TeamWidth, alignStart = true)
                HeaderCell("Punti", NumWidth)
                HeaderCell("PG", NumWidth)
                HeaderCell("PV", NumWidth)
                HeaderCell("PP", NumWidth)
                HeaderCell("SF", NumWidth)
                HeaderCell("SS", NumWidth)
                HeaderCell("QS", NumWidth)
                HeaderCell("PF", NumWidth)
                HeaderCell("PS", NumWidth)
                HeaderCell("QP", NumWidth)
                HeaderCell("Pen.", NumWidth)
            }
            rows.forEach { row ->
                val highlight = row.team.isOstellato
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.background(
                        if (highlight) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface,
                    ),
                ) {
                    BodyCell(row.standing.pos?.toString() ?: "-", PosWidth, highlight)
                    StandingTeamCell(row.team, highlight, onTeamClick)
                    BodyCell(row.standing.points?.toString() ?: "-", NumWidth, highlight)
                    BodyCell(row.standing.pg?.toString() ?: "-", NumWidth, highlight)
                    BodyCell(row.standing.pv?.toString() ?: "-", NumWidth, highlight)
                    BodyCell(row.standing.pp?.toString() ?: "-", NumWidth, highlight)
                    BodyCell(row.standing.sf?.toString() ?: "-", NumWidth, highlight)
                    BodyCell(row.standing.ss?.toString() ?: "-", NumWidth, highlight)
                    BodyCell(formatItNum(row.standing.qs), NumWidth, highlight)
                    BodyCell(row.standing.pf?.toString() ?: "-", NumWidth, highlight)
                    BodyCell(row.standing.ps?.toString() ?: "-", NumWidth, highlight)
                    BodyCell(formatItNum(row.standing.qp), NumWidth, highlight)
                    BodyCell(row.standing.penalty?.toString() ?: "-", NumWidth, highlight)
                }
            }
        }
    }
}

/**
 * Tap-on-team detail: every current-season match of [teamName] in this
 * campionato, ordered by giornata. Played matches show the result,
 * upcoming ones show `-`.
 */
@Composable
private fun TeamMatchesDialog(
    teamName: String,
    campionatoLabel: String,
    matches: List<MatchWithTeams>,
    selectedTeamId: Long,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Chiudi")
            }
        },
        title = { Text(teamName) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = if (matches.isEmpty()) {
                        campionatoLabel
                    } else {
                        "$campionatoLabel · ${matches.size} gare"
                    },
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(Modifier.height(8.dp))
                if (matches.isEmpty()) {
                    Text(
                        "Nessuna gara da mostrare.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    matches.forEach { row ->
                        TeamMatchRow(
                            row = row,
                            highlightHome = row.home.id == selectedTeamId,
                            highlightAway = row.away.id == selectedTeamId,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        },
    )
}

@Composable
private fun TeamMatchRow(
    row: MatchWithTeams,
    highlightHome: Boolean,
    highlightAway: Boolean,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            "${formatKickoff(row.match.kickoffAt)} · ${row.match.giornata}ª giornata · ${formatResult(row.match.result)}",
            style = MaterialTheme.typography.labelMedium,
        )
        Text(
            text = row.home.nameDisplay,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlightHome) FontWeight.Bold else FontWeight.Normal,
        )
        Text(
            text = row.away.nameDisplay,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlightAway) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, alignStart: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
        modifier = Modifier.width(width).padding(vertical = 4.dp),
    )
}

@Composable
private fun BodyCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    highlight: Boolean,
    alignStart: Boolean = false,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
        textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
        maxLines = 1,
        modifier = Modifier.width(width).padding(vertical = 4.dp),
    )
}

@Composable
private fun StandingTeamCell(
    team: TeamEntity,
    highlight: Boolean,
    onTeamClick: (Long) -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.width(TeamWidth).padding(vertical = 4.dp),
    ) {
        TeamLogo(
            logoUrl = team.logoUrl,
            campionatoKey = team.campionato,
            teamName = team.nameDisplay,
            size = 24.dp,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = team.nameDisplay,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Start,
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .clickable { onTeamClick(team.id) },
        )
    }
}

private fun previewState(): VolleyUiState {
    val home = TeamEntity(
        id = 1, societaId = 4016, campionato = "prima-divisione", nameDisplay = "ARREDO UNO WORBAS",
    )
    val away = TeamEntity(
        id = 2, societaId = 4010, campionato = "prima-divisione",
        nameDisplay = "MAZZANTI VOLLEY OSTELLATO", isOstellato = true,
    )
    return VolleyUiState(
        campionatoKey = "prima-divisione",
        title = "Prima Divisione Femminile — Stagione 2026/2027",
        seasonName = "2026/2027",
        giornate = listOf(1, 2),
        selectedGiornata = null,
        matchesHeading = "Gare — 1ª giornata",
        banner = "Nessuna gara oggi — prossima giornata: 1",
        matches = listOf(
            MatchWithTeams(
                match = MatchEntity(
                    id = 10, campionatoId = 93377, giornata = 1, gara = 1,
                    kickoffAt = "2026-10-15T21:15:00",
                    homeTeamId = 1, awayTeamId = 2, result = "3 - 0",
                    setsDetail = "25-20, 25-18, 25-22",
                    venue = "PALAZZETTO DELLO SPORT, OSTELLATO FE, VIA MARCAVALLO 35-B",
                ),
                home = home,
                away = away,
            ),
        ),
        probs = mapOf(10L to (13 to 87)),
        forma = mapOf(
            2L to FormaDisplay(listOf("V", "V", "V"), "▲", "up"),
            1L to FormaDisplay(listOf("S", "S"), "▼", "down"),
        ),
        standings = listOf(
            StandingWithTeam(
                standing = StandingEntity(
                    campionatoId = 93377, teamId = 2, pos = 1, points = 3, pg = 1,
                    pv = 1, pp = 0, sf = 3, ss = 0, qs = 4.18, pf = 75, ps = 60,
                    qp = 1.25, penalty = 0,
                ),
                team = away,
            ),
            StandingWithTeam(
                standing = StandingEntity(
                    campionatoId = 93377, teamId = 1, pos = 2, points = 0, pg = 1,
                    pv = 0, pp = 1, sf = 0, ss = 3, qs = 0.0, pf = 60, ps = 75,
                    qp = 0.8, penalty = 0,
                ),
                team = home,
            ),
        ),
        loading = false,
        lastUpdate = "08/10/2026 09:30",
        refreshing = false,
        flash = null,
        flashIsError = false,
    )
}

@Preview(showBackground = true)
@Composable
fun VolleyScreenPreview() {
    MaterialTheme {
        VolleyScreen(state = previewState(), onCampionato = {}, onGiornata = {}, onRefresh = {})
    }
}
