package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.EventRegistration
import com.khetantechnologies.urja.model.HeritageSport
import com.khetantechnologies.urja.model.RegistrationStatus
import com.khetantechnologies.urja.model.SportCategory
import com.khetantechnologies.urja.model.SportEvent
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.EraCard
import com.khetantechnologies.urja.ui.components.EraHeroBanner
import com.khetantechnologies.urja.ui.components.EraJourneyRail
import com.khetantechnologies.urja.ui.components.FilterChipsBar
import com.khetantechnologies.urja.ui.components.NextEraJourneyCard
import com.khetantechnologies.urja.ui.components.PillTag
import com.khetantechnologies.urja.ui.components.SectionHeader
import com.khetantechnologies.urja.ui.components.UrjaIcons
import com.khetantechnologies.urja.ui.theme.LocalEraTokens

/**
 * Chapter I: AADI — The Origin
 * Origin sports (Wrestling, Archery, Kalaripayattu, Chaturanga), Athlete Pass summary,
 * and Sports & Events Catalogue + Team Registration (E2.4, E2.5).
 */
@Composable
fun AadiTabScreen(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    val originSports = remember { store.catalogRepo.getAadiOriginSports() }
    val allEvents = remember { store.catalogRepo.getEvents() }
    var selectedCategory by remember { mutableStateOf(SportCategory.ALL) }
    var activeRegistrationEvent by remember { mutableStateOf<SportEvent?>(null) }

    val filteredEvents = remember(selectedCategory, allEvents) {
        if (selectedCategory == SportCategory.ALL) allEvents else allEvents.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            EraJourneyRail(activeEra = store.activeEra, onSelectEra = store::selectEra)
        }

        item {
            EraHeroBanner(
                era = UrjaEra.AADI,
                pointsBalance = store.pointsBalance,
                isGuest = !store.isSignedIn,
                onPointsClick = { store.selectEra(UrjaEra.VIJAY) },
                onProfileClick = { store.navigate(UrjaRoute.Profile) },
            )
        }

        // Athlete Pass or Guest Callout
        item {
            val user = store.currentUser
            if (user != null) {
                EraCard(highlightBorder = true, onClick = { store.navigate(UrjaRoute.Profile) }) {
                    Column(
                        modifier = Modifier
                            .background(Brush.horizontalGradient(listOf(tokens.surfaceElevated, tokens.surface)))
                            .padding(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "URJA 2027 ATHLETE PASS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.primary,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = user.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = tokens.onBackground,
                                )
                                Text(
                                    text = "${user.college}  •  ID ${user.rollNumber}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.onSurfaceMuted,
                                )
                            }
                            PillTag(text = user.passCode, color = tokens.primary)
                        }
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = tokens.border.copy(alpha = 0.5f))
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Events Registered: ${store.registrations.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.onBackground,
                            )
                            Text(
                                text = "Rank #${store.currentUserRank}  •  Tap for Profile →",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.primary,
                            )
                        }
                    }
                }
            } else {
                EraCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Exploring as Guest",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = tokens.onBackground,
                            )
                            Text(
                                text = "Sign in to register teams, predict winners, check in at venues & earn goodies.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.onSurfaceMuted,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = { store.navigate(UrjaRoute.SignIn) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.primary,
                                contentColor = tokens.onPrimary,
                            ),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Sign In", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Section 1: Ancient Origins
        item {
            SectionHeader(
                title = "Where Indian Sports Began",
                subtitle = "Tap any discipline to read its origin story, URJA rules & fixtures",
            )
        }

        items(originSports, key = { it.id }) { sport ->
            AadiOriginSportCard(
                sport = sport,
                onClick = { store.navigate(UrjaRoute.SportDetail(sport.id)) },
            )
        }

        // Section 2: Sports & Events Catalogue + Registrations (E2.4, E2.5)
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Sports & Events Catalogue",
                subtitle = "Traditional & Modern events • Register teams with live status tracking",
            )
        }

        item {
            FilterChipsBar(
                options = SportCategory.entries.map { it.label },
                selected = selectedCategory.label,
                onSelect = { label -> selectedCategory = SportCategory.entries.first { it.label == label } },
            )
        }

        items(filteredEvents, key = { it.id }) { event ->
            val existingReg = store.registrations.firstOrNull { it.eventId == event.id }
            EventCatalogueCard(
                event = event,
                registration = existingReg,
                onOpenVenue = { store.navigate(UrjaRoute.VenueDetail(event.venueId)) },
                onRegisterClick = {
                    if (store.requireSignedInOrPrompt()) {
                        activeRegistrationEvent = event
                    }
                },
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            NextEraJourneyCard(
                nextEra = UrjaEra.VIRASAT,
                description = "Explore Kabaddi, Kho-Kho, Mallakhamb, Kushti, Hockey's Golden Era & Legends Wall",
                onClick = { store.selectEra(UrjaEra.VIRASAT) },
            )
            Spacer(Modifier.height(12.dp))
        }
    }

    activeRegistrationEvent?.let { event ->
        val existingReg = store.registrations.firstOrNull { it.eventId == event.id }
        TeamRegistrationDialog(
            event = event,
            existing = existingReg,
            defaultCaptainName = store.currentUser?.name ?: "",
            onDismiss = { activeRegistrationEvent = null },
            onSubmit = { teamName, contact, members ->
                store.registerTeamForEvent(event.id, teamName, contact, members)
                    .onSuccess { activeRegistrationEvent = null }
            },
        )
    }
}

@Composable
private fun AadiOriginSportCard(
    sport: HeritageSport,
    onClick: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    EraCard(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = tokens.eraAnchorColor.copy(alpha = 0.28f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.55f)),
                modifier = Modifier.size(52.dp),
            ) {
                Icon(
                    imageVector = UrjaIcons.sportPictogram(sport.name),
                    contentDescription = sport.name,
                    tint = tokens.primary,
                    modifier = Modifier.padding(13.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sport.period.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.primary,
                )
                Text(
                    text = "${sport.name} · ${sport.traditionalTitle}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.onBackground,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = sport.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.onSurfaceMuted,
                )
            }
        }
    }
}

@Composable
private fun EventCatalogueCard(
    event: SportEvent,
    registration: EventRegistration?,
    onOpenVenue: () -> Unit,
    onRegisterClick: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val teamRule = if (event.minTeamSize == event.maxTeamSize) {
        if (event.minTeamSize == 1) "Solo (1 player)" else "${event.minTeamSize} players"
    } else {
        "${event.minTeamSize}–${event.maxTeamSize} players"
    }
    val slotsLeft = (event.maxSlots - event.slotsTaken).coerceAtLeast(0)

    EraCard(highlightBorder = registration != null) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PillTag(text = event.sport.uppercase(), color = tokens.secondary)
                    PillTag(text = event.category.label.uppercase(), color = tokens.primary)
                }
                if (registration != null) {
                    val statusColor = when (registration.status) {
                        RegistrationStatus.APPROVED -> tokens.success
                        RegistrationStatus.PENDING -> tokens.warning
                        RegistrationStatus.REJECTED -> tokens.liveRed
                    }
                    PillTag(text = registration.status.label.uppercase(), color = statusColor)
                } else {
                    Text(
                        text = "$slotsLeft slots open",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (slotsLeft <= 3) tokens.warning else tokens.success,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = event.name,
                style = MaterialTheme.typography.titleLarge,
                color = tokens.onBackground,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = event.rulesSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.onSurfaceMuted,
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Squad: $teamRule",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = tokens.onBackground,
                )
                Text(
                    text = event.prizePool,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = tokens.primary,
                )
            }
            Text(
                text = "${event.scheduleLabel}  •  ${event.venueName}",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                color = tokens.onSurfaceMuted,
            )

            if (registration != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = tokens.surfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Team \"${registration.teamName}\" (${registration.members.size} members) • ${registration.submittedAtLabel}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = tokens.onBackground,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenVenue,
                    border = BorderStroke(1.dp, tokens.border),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Venue & Fixtures", style = MaterialTheme.typography.labelLarge, color = tokens.onBackground)
                }

                Button(
                    onClick = onRegisterClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (registration != null) tokens.surfaceElevated else tokens.primary,
                        contentColor = if (registration != null) tokens.primary else tokens.onPrimary,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (registration != null) "Edit Entry" else "Register (+50 pts)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamRegistrationDialog(
    event: SportEvent,
    existing: EventRegistration?,
    defaultCaptainName: String,
    onDismiss: () -> Unit,
    onSubmit: (teamName: String, contact: String, members: List<String>) -> Result<EventRegistration>,
) {
    val tokens = LocalEraTokens.current
    val prefillMembers = remember(event.id, existing) {
        existing?.members?.joinToString(", ")
            ?: List(event.minTeamSize) { idx ->
                if (idx == 0 && defaultCaptainName.isNotBlank()) defaultCaptainName else "Athlete ${idx + 1}"
            }.joinToString(", ")
    }

    var teamName by remember(event.id) { mutableStateOf(existing?.teamName ?: "") }
    var contact by remember(event.id) { mutableStateOf(existing?.captainContact ?: "") }
    var membersCsv by remember(event.id) { mutableStateOf(prefillMembers) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.primary,
        unfocusedBorderColor = tokens.border,
        focusedLabelColor = tokens.primary,
        unfocusedLabelColor = tokens.onSurfaceMuted,
        focusedTextColor = tokens.onBackground,
        unfocusedTextColor = tokens.onBackground,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        titleContentColor = tokens.onBackground,
        textContentColor = tokens.onSurfaceMuted,
        title = {
            Column {
                Text(text = "Register · ${event.name}", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Required squad size: ${event.minTeamSize}–${event.maxTeamSize} member(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.primary,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = teamName,
                    onValueChange = {
                        teamName = it
                        errorMsg = null
                    },
                    label = { Text("Team / Participant Name") },
                    placeholder = { Text("e.g., Patiala Titans") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = contact,
                    onValueChange = {
                        contact = it
                        errorMsg = null
                    },
                    label = { Text("Captain Phone or Email") },
                    placeholder = { Text("+91 98765-43210") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = membersCsv,
                    onValueChange = {
                        membersCsv = it
                        errorMsg = null
                    },
                    label = { Text("Members (comma-separated)") },
                    colors = fieldColors,
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                val count = membersCsv.split(",").map { it.trim() }.count { it.isNotEmpty() }
                Text(
                    text = "Listed members: $count (allowed: ${event.minTeamSize}..${event.maxTeamSize})",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (count in event.minTeamSize..event.maxTeamSize) tokens.success else tokens.warning,
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.liveRed,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val memberList = membersCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSubmit(teamName, contact, memberList).onFailure { err ->
                        errorMsg = err.message
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.primary,
                    contentColor = tokens.onPrimary,
                ),
            ) {
                Text("Submit Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.onSurfaceMuted)
            }
        },
    )
}
