package it.volley.ostellato.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import it.volley.ostellato.BuildConfig
import it.volley.ostellato.data.MatchEntity
import it.volley.ostellato.data.MatchWithTeams
import it.volley.ostellato.data.StandingEntity
import it.volley.ostellato.data.StandingWithTeam
import it.volley.ostellato.data.TeamEntity
import it.volley.ostellato.ui.theme.VoBorderSubtle
import it.volley.ostellato.ui.theme.VoCanvasLight
import it.volley.ostellato.ui.theme.VoDividerSubtle
import it.volley.ostellato.ui.theme.VoErrorBg
import it.volley.ostellato.ui.theme.VoErrorBorder
import it.volley.ostellato.ui.theme.VoErrorText
import it.volley.ostellato.ui.theme.VoFormaGreen
import it.volley.ostellato.ui.theme.VoFormaRed
import it.volley.ostellato.ui.theme.VoGold
import it.volley.ostellato.ui.theme.VoGoldBorder
import it.volley.ostellato.ui.theme.VoGoldSoft
import it.volley.ostellato.ui.theme.VoNavy
import it.volley.ostellato.ui.theme.VoNavyDeep
import it.volley.ostellato.ui.theme.VoNavyMid
import it.volley.ostellato.ui.theme.VoSuccessBg
import it.volley.ostellato.ui.theme.VoSuccessBorder
import it.volley.ostellato.ui.theme.VoSuccessText
import it.volley.ostellato.ui.theme.VoSurfaceAlt
import it.volley.ostellato.ui.theme.VoSurfaceWhite
import it.volley.ostellato.ui.theme.VoTextMuted
import it.volley.ostellato.ui.theme.VolleyOstellatoTheme
import java.time.LocalDate

/**
 * Core Compose UI styled after https://volleyostellato.com (Gialloblù dark-navy
 * header chrome + signature #FFD700 gold accents + crisp #F4F6F9 / #FFFFFF
 * rounded cards and tables).
 *
 * Preserves all offline-first, per-campionato refresh, 6h silent auto-refresh,
 * 15-minute manual throttle, venue Maps navigation, team logos, and tap-on-team
 * match detail flows.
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
    appVersion: String = BuildConfig.VERSION_NAME,
) {
    var showSchedule by remember { mutableStateOf(false) }
    var showClubInfo by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = VoCanvasLight,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            VolleyHeaderChrome(
                showSchedule = showSchedule,
                onSelectTab = { showSchedule = it },
                onInfoClick = { showClubInfo = true },
            )
        },
    ) { innerPadding ->
        if (showSchedule) {
            OstellatoSchedule(
                schedule = state.ostellatoSchedule,
                seasonName = state.seasonName,
                today = state.today,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                LeagueControlCard(
                    state = state,
                    onCampionato = onCampionato,
                    onGiornata = onGiornata,
                    onRefresh = onRefresh,
                )

                Spacer(Modifier.height(14.dp))

                if (state.loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = VoNavy)
                    }
                    return@Column
                }

                state.flash?.let { Flash(text = it, isError = state.flashIsError) }
                state.banner?.let { Banner(text = it) }

                SectionHeading(text = state.matchesHeading)
                Spacer(Modifier.height(10.dp))

                if (state.matches.isEmpty()) {
                    EmptyStateCard("Nessuna gara da mostrare.")
                } else {
                    state.matches.forEach { row ->
                        MatchCard(row, state.probs, state.forma, onTeamClick)
                    }
                }

                Spacer(Modifier.height(22.dp))
                SectionHeading(text = "Classifica — Stagione ${state.seasonName}")
                Spacer(Modifier.height(10.dp))

                if (state.standings.isEmpty()) {
                    EmptyStateCard("Classifica non ancora disponibile.")
                } else {
                    StandingsTable(state.standings, onTeamClick)
                }

                Spacer(Modifier.height(16.dp))
            }
        }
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

    if (showClubInfo) {
        ClubInfoDialog(
            appVersion = appVersion,
            onDismiss = { showClubInfo = false },
        )
    }
}

/**
 * Full-bleed dark-navy header matching the volleyostellato.com navbar:
 * deep midnight gradient (#061527 -> #0A2540 -> #061527), official crest,
 * bold uppercase wordmark, integrated Gialloblù tabs, and a crisp 3dp #FFD700
 * bottom accent bar.
 */
@Composable
private fun VolleyHeaderChrome(
    showSchedule: Boolean,
    onSelectTab: (Boolean) -> Unit,
    onInfoClick: () -> Unit,
) {
    val headerBrush = Brush.horizontalGradient(
        colors = listOf(VoNavyDeep, VoNavy, VoNavyDeep),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerBrush)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OstellatoLogo(size = 46.dp, showGoldRing = true)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "VOLLEY OSTELLATO",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "ASD 2008 · GIALLOBLÙ",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = VoGold,
                    letterSpacing = 1.2.sp,
                )
            }
            IconButton(onClick = onInfoClick) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Informazioni sull'app",
                    tint = Color.White.copy(alpha = 0.85f),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HeaderTab(
                label = "Campionati",
                selected = !showSchedule,
                onClick = { onSelectTab(false) },
                modifier = Modifier.weight(1f),
            )
            HeaderTab(
                label = "Calendario",
                selected = showSchedule,
                onClick = { onSelectTab(true) },
                modifier = Modifier.weight(1f),
            )
        }

        // Signature 3dp gold divider mirroring volleyostellato.com header border.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(VoGold),
        )
    }
}

@Composable
private fun HeaderTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            .background(if (selected) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(top = 10.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) VoGold else Color.White.copy(alpha = 0.78f),
            letterSpacing = 0.8.sp,
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.65f)
                .height(3.dp)
                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                .background(if (selected) VoGold else Color.Transparent),
        )
    }
}

@Composable
private fun GoldPillBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = VoGold,
        shape = CircleShape,
        modifier = modifier,
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = VoNavy,
            letterSpacing = 0.9.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun SectionHeading(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(22.dp)
                .clip(CircleShape)
                .background(VoGold),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = VoNavy,
        )
    }
}

@Composable
private fun LeagueControlCard(
    state: VolleyUiState,
    onCampionato: (String) -> Unit,
    onGiornata: (Int?) -> Unit,
    onRefresh: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = VoSurfaceWhite),
        border = BorderStroke(1.5.dp, VoBorderSubtle),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            GoldPillBadge(text = "Stagione ${state.seasonName}")
            Spacer(Modifier.height(8.dp))
            Text(
                text = state.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = VoNavy,
            )
            Spacer(Modifier.height(12.dp))

            CampionatoDropdown(state, onCampionato)
            Spacer(Modifier.height(10.dp))
            GiornataDropdown(state, onGiornata)

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = VoDividerSubtle)
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ultimo aggiornamento:",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoTextMuted,
                    )
                    Text(
                        text = state.lastUpdate,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = VoNavy,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = onRefresh,
                    enabled = !state.refreshing && !state.loading && state.canManualRefresh,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoGold,
                        contentColor = VoNavy,
                        disabledContainerColor = VoCanvasLight,
                        disabledContentColor = VoTextMuted,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (state.refreshing) "Aggiornamento…" else "Aggiorna dati",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

/**
 * Info banner styled after the volleyostellato.com Live Match bar:
 * deep navy gradient bar with a bold gold accent strip on the left.
 */
@Composable
private fun Banner(text: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = VoNavy,
        border = BorderStroke(1.dp, VoGold.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(VoNavyDeep, VoNavyMid)))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(VoGold),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun Flash(text: String, isError: Boolean) {
    val bgColor = if (isError) VoErrorBg else VoSuccessBg
    val borderColor = if (isError) VoErrorBorder else VoSuccessBorder
    val textColor = if (isError) VoErrorText else VoSuccessText

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.5.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
        )
    }
}

@Composable
private fun EmptyStateCard(text: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = VoSurfaceWhite,
        border = BorderStroke(1.5.dp, VoBorderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = VoTextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
        )
    }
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
    seasonName: String,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val targetIndex = remember(schedule, today) { firstUpcomingIndex(schedule, today) }
    val listState = rememberLazyListState()
    LaunchedEffect(schedule, today) {
        // +1: the header occupies item 0.
        if (targetIndex >= 0) listState.scrollToItem(targetIndex + 1)
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = VoSurfaceWhite),
                border = BorderStroke(1.5.dp, VoBorderSubtle),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    GoldPillBadge(text = "Stagione $seasonName")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Calendario Ostellato",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = VoNavy,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (schedule.isEmpty()) {
                            "Nessuna gara dell'Ostellato in programma."
                        } else {
                            "${schedule.size} gare — Prima Divisione, Serie C, 17FC, U15F, U13F"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = VoTextMuted,
                    )
                }
            }
            if (schedule.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                EmptyStateCard("Nessuna gara da mostrare.")
            }
        }
        items(schedule, key = { it.match.id }) { row -> OstellatoScheduleCard(row) }
    }
}

@Composable
private fun OstellatoScheduleCard(row: MatchWithTeams) {
    val context = LocalContext.current
    val venue = venueQuery(row.match.venue)
    val played = !row.match.result.isNullOrBlank()
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VoSurfaceWhite),
        border = BorderStroke(1.5.dp, if (row.home.isOstellato) VoGoldBorder else VoBorderSubtle),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = VoNavy,
                    shape = CircleShape,
                ) {
                    Text(
                        text = scheduleCampionatoLabel(row),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = VoGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                ScorePill(result = formatResult(row.match.result), played = played)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${formatKickoff(row.match.kickoffAt)} · ${row.match.giornata}ª giornata",
                style = MaterialTheme.typography.labelMedium,
                color = VoTextMuted,
            )
            Spacer(Modifier.height(8.dp))
            ScheduleTeamRow(row.home)
            Spacer(Modifier.height(6.dp))
            ScheduleTeamRow(row.away)
            row.match.setsDetail?.let { detail ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = VoTextMuted,
                )
            }
            if (venue != null) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = VoDividerSubtle)
                Spacer(Modifier.height(8.dp))
                VenueRow(
                    venue = venue,
                    isOstellatoHome = row.home.isOstellato,
                    onNavigate = { openVenueInMaps(context, venue) },
                )
            }
        }
    }
}

@Composable
private fun ScheduleTeamRow(team: TeamEntity) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamLogo(
            logoUrl = team.logoUrl,
            campionatoKey = team.campionato,
            teamName = team.nameDisplay,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = team.nameDisplay,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (team.isOstellato) FontWeight.ExtraBold else FontWeight.Medium,
            color = if (team.isOstellato) VoNavy else VoNavy.copy(alpha = 0.85f),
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
            shape = RoundedCornerShape(14.dp),
            colors = dropdownFieldColors(),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = VoSurfaceWhite,
        ) {
            state.campionati.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.label,
                            fontWeight = if (option.key == state.campionatoKey) FontWeight.Bold else FontWeight.Normal,
                            color = VoNavy,
                        )
                    },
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
            shape = RoundedCornerShape(14.dp),
            colors = dropdownFieldColors(),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = VoSurfaceWhite,
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Oggi",
                        fontWeight = if (state.selectedGiornata == null) FontWeight.Bold else FontWeight.Normal,
                        color = VoNavy,
                    )
                },
                onClick = {
                    expanded = false
                    if (state.selectedGiornata != null) onGiornata(null)
                },
            )
            state.giornate.forEach { giornata ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = giornata.toString(),
                            fontWeight = if (giornata == state.selectedGiornata) FontWeight.Bold else FontWeight.Normal,
                            color = VoNavy,
                        )
                    },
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
private fun dropdownFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = VoNavy,
    unfocusedBorderColor = Color(0xFFCBD5E1),
    focusedLabelColor = VoNavy,
    unfocusedLabelColor = VoTextMuted,
    focusedTextColor = VoNavy,
    unfocusedTextColor = VoNavy,
    focusedContainerColor = VoSurfaceAlt,
    unfocusedContainerColor = VoSurfaceAlt,
)

@Composable
private fun ScorePill(result: String, played: Boolean) {
    Surface(
        color = if (played) VoNavy else VoCanvasLight,
        shape = CircleShape,
        border = if (played) null else BorderStroke(1.dp, VoBorderSubtle),
    ) {
        Text(
            text = result,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = if (played) VoGold else VoTextMuted,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun VenueRow(
    venue: String,
    isOstellatoHome: Boolean,
    onNavigate: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.LocationOn,
            contentDescription = null,
            tint = if (isOstellatoHome) VoNavy else VoTextMuted,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = venue,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isOstellatoHome) FontWeight.Bold else FontWeight.Normal,
            color = if (isOstellatoHome) VoNavy else VoTextMuted,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        OutlinedButton(
            onClick = onNavigate,
            shape = CircleShape,
            border = BorderStroke(1.dp, VoNavy.copy(alpha = 0.25f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = VoSurfaceWhite,
                contentColor = VoNavy,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier.height(32.dp),
        ) {
            Text(
                text = "Naviga",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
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
    val played = !row.match.result.isNullOrBlank()

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (ostellato) VoGoldSoft else VoSurfaceWhite,
        ),
        border = BorderStroke(
            width = if (ostellato) 2.dp else 1.5.dp,
            color = if (ostellato) VoGold else VoBorderSubtle,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (ostellato) 3.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    if (ostellato) {
                        GoldPillBadge(text = "Ostellato")
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = "${formatKickoff(row.match.kickoffAt)} · ${row.match.giornata}ª giornata",
                        style = MaterialTheme.typography.labelMedium,
                        color = VoTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                ScorePill(result = formatResult(row.match.result), played = played)
            }

            Spacer(Modifier.height(10.dp))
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
            Spacer(Modifier.height(8.dp))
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
                Spacer(Modifier.height(8.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = VoTextMuted,
                )
            }

            if (venue != null) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = VoDividerSubtle)
                Spacer(Modifier.height(8.dp))
                VenueRow(
                    venue = venue,
                    isOstellatoHome = row.home.isOstellato,
                    onNavigate = { openVenueInMaps(context, venue) },
                )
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
            Spacer(Modifier.width(10.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isOstellato) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = VoNavy,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onTeamClick(teamId) },
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                color = if (isOstellato) VoNavy else VoCanvasLight,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = formatProb(probPct),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isOstellato) VoGold else VoNavy,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        forma?.let {
            Spacer(Modifier.height(2.dp))
            Box(modifier = Modifier.padding(start = 38.dp)) {
                FormaLine(it)
            }
        }
    }
}

@Composable
private fun FormaLine(forma: FormaDisplay) {
    Text(
        text = buildAnnotatedString {
            forma.letters.forEach { letter ->
                withStyle(
                    SpanStyle(
                        color = if (letter == "V") VoFormaGreen else VoFormaRed,
                        fontWeight = FontWeight.Bold,
                    ),
                ) {
                    append(letter)
                }
                append(" ")
            }
            val arrowColor = when (forma.dir) {
                "up" -> VoFormaGreen
                "down" -> VoFormaRed
                else -> VoTextMuted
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
private val TeamWidth = 196.dp
private val NumWidth = 52.dp
private val StandingsTableWidth = PosWidth + TeamWidth + (NumWidth * 11)

@Composable
private fun StandingsTable(
    rows: List<StandingWithTeam>,
    onTeamClick: (Long) -> Unit = {},
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = VoSurfaceWhite),
        border = BorderStroke(1.5.dp, VoBorderSubtle),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            Column(modifier = Modifier.width(StandingsTableWidth)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VoNavy)
                        .padding(vertical = 8.dp),
                ) {
                    HeaderCell("Pos.", PosWidth)
                    HeaderCell("Squadra", TeamWidth, alignStart = true)
                    HeaderCell("Punti", NumWidth, accent = true)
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(VoGold),
                )
                rows.forEachIndexed { index, row ->
                    val highlight = row.team.isOstellato
                    val rowBg = when {
                        highlight -> VoGoldSoft
                        index % 2 == 1 -> VoSurfaceAlt
                        else -> VoSurfaceWhite
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .padding(vertical = 4.dp),
                    ) {
                        BodyCell(row.standing.pos?.toString() ?: "-", PosWidth, highlight)
                        StandingTeamCell(row.team, highlight, onTeamClick)
                        BodyCell(
                            text = row.standing.points?.toString() ?: "-",
                            width = NumWidth,
                            highlight = true,
                        )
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
                    if (index < rows.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.fillMaxWidth(),
                            color = VoBorderSubtle,
                        )
                    }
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
        containerColor = VoSurfaceWhite,
        shape = RoundedCornerShape(20.dp),
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoNavy,
                    contentColor = VoGold,
                ),
            ) {
                Text("Chiudi", fontWeight = FontWeight.Bold)
            }
        },
        title = {
            Column {
                GoldPillBadge(
                    text = if (matches.isEmpty()) campionatoLabel else "$campionatoLabel · ${matches.size} gare",
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = teamName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = VoNavy,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                if (matches.isEmpty()) {
                    Text(
                        "Nessuna gara da mostrare.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VoTextMuted,
                    )
                } else {
                    matches.forEachIndexed { idx, row ->
                        TeamMatchRow(
                            row = row,
                            highlightHome = row.home.id == selectedTeamId,
                            highlightAway = row.away.id == selectedTeamId,
                        )
                        if (idx < matches.lastIndex) {
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = VoDividerSubtle)
                            Spacer(Modifier.height(8.dp))
                        }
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
    val played = !row.match.result.isNullOrBlank()
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${formatKickoff(row.match.kickoffAt)} · ${row.match.giornata}ª giornata",
                style = MaterialTheme.typography.labelMedium,
                color = VoTextMuted,
            )
            ScorePill(result = formatResult(row.match.result), played = played)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = row.home.nameDisplay,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlightHome) FontWeight.ExtraBold else FontWeight.Normal,
            color = VoNavy,
        )
        Text(
            text = row.away.nameDisplay,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlightAway) FontWeight.ExtraBold else FontWeight.Normal,
            color = VoNavy,
        )
    }
}

/**
 * Club info, official website link, FIPAV data attribution and privacy notice
 * (useful for users and Google Play Store compliance transparency).
 */
@Composable
private fun ClubInfoDialog(
    appVersion: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VoSurfaceWhite,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OstellatoLogo(size = 44.dp, showGoldRing = true)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Volley Ostellato",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = VoNavy,
                    )
                    Text(
                        text = "ASD Volley Ostellato 2008 · v$appVersion",
                        style = MaterialTheme.typography.labelMedium,
                        color = VoTextMuted,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Calendario, risultati, classifiche e statistiche delle formazioni gialloblù.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VoNavy,
                )
                Text(
                    text = "Dati gare e classifiche dai portali pubblici FIPAV Ferrara e FIPAV Emilia-Romagna.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VoTextMuted,
                )
                Text(
                    text = "Privacy: l'app non raccoglie, non memorizza e non condivide dati personali. Funziona anche offline mostrando gli ultimi dati scaricati.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VoTextMuted,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = { openExternalUrl(context, CLUB_WEBSITE_URL) }) {
                Text(
                    text = "volleyostellato.com",
                    fontWeight = FontWeight.Bold,
                    color = VoNavy,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoGold,
                    contentColor = VoNavy,
                ),
            ) {
                Text("Chiudi", fontWeight = FontWeight.ExtraBold)
            }
        },
    )
}

@Composable
private fun HeaderCell(
    text: String,
    width: Dp,
    alignStart: Boolean = false,
    accent: Boolean = false,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.ExtraBold,
        color = if (accent) VoGold else Color.White,
        textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
        modifier = Modifier
            .width(width)
            .padding(vertical = 4.dp, horizontal = if (alignStart) 4.dp else 0.dp),
    )
}

@Composable
private fun BodyCell(
    text: String,
    width: Dp,
    highlight: Boolean,
    alignStart: Boolean = false,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
        color = VoNavy,
        textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
        maxLines = 1,
        modifier = Modifier
            .width(width)
            .padding(vertical = 4.dp),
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
        modifier = Modifier
            .width(TeamWidth)
            .padding(vertical = 4.dp, horizontal = 4.dp),
    ) {
        TeamLogo(
            logoUrl = team.logoUrl,
            campionatoKey = team.campionato,
            teamName = team.nameDisplay,
            size = 24.dp,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = team.nameDisplay,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlight) FontWeight.ExtraBold else FontWeight.Medium,
            color = VoNavy,
            textAlign = TextAlign.Start,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
    VolleyOstellatoTheme {
        VolleyScreen(
            state = previewState(),
            onCampionato = {},
            onGiornata = {},
            onRefresh = {},
            appVersion = "1.0.0",
        )
    }
}
