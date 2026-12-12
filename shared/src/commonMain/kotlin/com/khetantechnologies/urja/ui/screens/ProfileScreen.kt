package com.khetantechnologies.urja.ui.screens

import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import com.khetantechnologies.urja.ui.components.StackAtLargeText
import com.khetantechnologies.urja.ui.components.SpreadRow
import androidx.compose.foundation.layout.FlowRow

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import com.khetantechnologies.urja.data.isDeleteConfirmed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.PaperCard
import com.khetantechnologies.urja.ui.components.Pill
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.components.SecondaryButton
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.content.passportStamps
import com.khetantechnologies.urja.ui.content.ticketStubs
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import com.khetantechnologies.urja.ui.theme.EraStyle
import com.khetantechnologies.urja.ui.theme.accentFor
import com.khetantechnologies.urja.ui.theme.eraStyle

/**
 * `5. Profile & 4-Era Passport`: athlete identity, the four era stamps, the perforated ticket
 * wallet and the coin ledger.
 */
@Composable
fun ProfileScreen(store: UrjaAppStore, onModal: (FestModal) -> Unit, onEditProfile: () -> Unit = {}) {
    val type = LocalPaperType.current
    val user = store.currentUser
    val name = user?.name ?: "Guest Athlete"
    val college = user?.college ?: "TIET Patiala"
    val roll = user?.rollNumber ?: "—"
    val branch = user?.branch.orEmpty()
    // Sample stamps and tickets are for the demo athlete only.
    val stamps = store.passportStamps()
    val tickets = store.ticketStubs()
    val stamped = stamps.count { it.verified }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageMargin),
    ) {
        Spacer(Modifier.height(Space.sm))

        PaperCard(padding = Space.md) {
            // Avatar beside the name at normal text; above it at large text, so a long name
            // gets the full width instead of breaking mid-word.
            StackAtLargeText(
                leading = {
                Box(
                    Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(Paper.pageGradient)
                        .border(1.dp, Paper.ruleStrong, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        name.split(" ").take(2).joinToString("") { it.take(1) },
                        style = type.monoBig,
                        color = Paper.goldInk,
                        // The initials repeat the name beside them, so readers skip them (TalkBack pass, #123).
                        modifier = Modifier.semantics { hideFromAccessibility() },
                    )
                }
                },
                details = { m ->
                Column(m) {
                    Text("HOST CONTINGENT", style = type.eyebrow, color = Paper.mutedInk)
                    Spacer(Modifier.height(3.dp))
                    Text(name, style = type.h2, color = Paper.ink)
                    Spacer(Modifier.height(4.dp))
                    Text(college, style = type.meta, color = Paper.mutedInk)
                    if (branch.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(branch, style = type.meta, color = Paper.mutedInk)
                    }
                    Spacer(Modifier.height(Space.sm))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Space.xs),
                        verticalArrangement = Arrangement.spacedBy(Space.xxs),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Pill(if (store.pointsReady) "${formatPoints(store.pointsBalance)} 🪙" else "… 🪙", Paper.dark, Paper.page)
                        if (store.pointsReady) Pill(store.rankName, Paper.page, Paper.goldInk, borderColor = Paper.goldInk)
                    }
                }
                },
            )
            Spacer(Modifier.height(Space.sm))
            Hairline()
            Spacer(Modifier.height(Space.sm))
            SpreadRow {
                Column {
                    Text("ROLL NUMBER", style = type.eyebrow, color = Paper.mutedInk)
                    Spacer(Modifier.height(3.dp))
                    Text(roll, style = type.monoCode, color = Paper.ink)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("PASSPORT", style = type.eyebrow, color = Paper.mutedInk)
                    Spacer(Modifier.height(3.dp))
                    Text("$stamped / 4", style = type.monoCode, color = Paper.goldInk)
                }
            }
        }

        Spacer(Modifier.height(Space.sm))
        PrimaryButton(
            text = "Edit profile",
            modifier = Modifier.fillMaxWidth(),
            onClick = onEditProfile,
        )
        Spacer(Modifier.height(4.dp))
        SecondaryButton(
            text = "Sign out",
            modifier = Modifier.fillMaxWidth(),
            enabled = !store.isDeletingAccount,
            onClick = { store.signOut() },
        )
        if (store.canDeleteAccount) {
            var confirming by remember { mutableStateOf(false) }
            Spacer(Modifier.height(4.dp))
            SecondaryButton(
                text = if (store.isDeletingAccount) "Deleting account…" else "Delete account",
                modifier = Modifier.fillMaxWidth(),
                enabled = !store.isDeletingAccount,
                onClick = { confirming = true },
            )
            if (confirming) {
                DeleteAccountDialog(
                    onConfirm = {
                        confirming = false
                        store.deleteAccount()
                    },
                    onDismiss = { confirming = false },
                )
            }
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("4-Era Digital Passport", index = "01", hint = "$stamped OF 4")
        Spacer(Modifier.height(Space.sm))
        val stampColumns = LocalUrjaLayoutInfo.current.catalogColumns.coerceAtLeast(2)
        stamps.chunked(stampColumns).forEach { row ->
            // Tiles in a row share one height: 140dp, or the tallest tile's content at large text.
            Row(
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            ) {
                row.forEach { stamp -> StampTile(stamp, Modifier.weight(1f).fillMaxHeight()) }
                repeat(stampColumns - row.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(Space.xs))
        }

        Spacer(Modifier.height(SectionGap - Space.xs))
        SectionTitle(
            "My Tickets Wallet",
            index = "02",
            hint = if (tickets.isEmpty()) null else "VIEW FULL STUB",
            onHint = if (tickets.isEmpty()) null else ({ onModal(FestModal.TICKET_STUB) }),
        )
        Spacer(Modifier.height(Space.sm))
        if (tickets.isEmpty()) {
            Text("No tickets yet. Free match tickets will appear here.", style = type.meta, color = Paper.mutedInk)
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
            contentPadding = PaddingValues(end = PageMargin),
        ) {
            items(tickets) { stub ->
                Box(Modifier.width(284.dp)) {
                    TicketStubCard(stub) { onModal(FestModal.TICKET_STUB) }
                }
            }
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Coin Ledger", index = "03", hint = "BALANCE ${formatPoints(store.pointsBalance)}")
        Spacer(Modifier.height(Space.sm))
        PaperCard(padding = 0.dp) {
            var balance = store.pointsBalance
            store.transactions.take(5).forEachIndexed { index, tx ->
                val balanceAfter = balance
                balance -= tx.pointsDelta
                if (index > 0) Hairline()
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Space.sm, vertical = Space.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            tx.title,
                            style = type.title,
                            color = Paper.ink,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            // No dangling "•" when an entry has no detail (phone test).
                            listOf(tx.timestampLabel, tx.detail).filter { it.isNotBlank() }.joinToString(" • "),
                            style = type.meta,
                            color = Paper.mutedInk,
                        )
                    }
                    Spacer(Modifier.width(Space.sm))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            (if (tx.pointsDelta >= 0) "+" else "") + formatPoints(tx.pointsDelta),
                            style = type.monoValue,
                            color = if (tx.pointsDelta >= 0) Paper.successInk else Paper.ink,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text("BAL ${formatPoints(balanceAfter)}", style = type.eyebrow, color = Paper.mutedInk)
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.xl))
    }
}

@Composable
private fun StampTile(stamp: FestShowcase.PassportStamp, modifier: Modifier) {
    val type = LocalPaperType.current
    val accent = accentFor(stamp.era)
    val modern = eraStyle(stamp.era) >= EraStyle.Transitional
    val stampBorder = if (stamp.verified) {
        if (modern) Paper.goldInk else accent.ink
    } else Paper.ruleStrong
    // One reader item per stamp ("ERA 1, Verified, AADI…"), not a lone "Verified" and
    // "VERIFIED OFFLINE" repeated on every card (Accessibility Scanner, audit #66).
    Box(modifier.semantics(mergeDescendants = true) {}) {
        PaperCard(
            modifier = Modifier.heightIn(min = 140.dp).fillMaxHeight(),
            padding = Space.sm,
            selected = stamp.verified,
            borderColor = stampBorder,
        ) {
            if (!modern && stamp.verified) {
                // Ornamental top rule for the traditional chapters.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(accent.ink.copy(alpha = 0.7f)),
                )
                Spacer(Modifier.height(Space.xs))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("ERA ${stamp.era.chapterNumber}", style = type.eyebrow, color = if (stamp.verified) accent.ink else Paper.mutedInk)
                Spacer(Modifier.weight(1f))
                Icon(
                    if (stamp.verified) Icons.Outlined.CheckCircle else Icons.Outlined.Lock,
                    // The icon is the only sign of the stamp's state, so it is named.
                    contentDescription = if (stamp.verified) "Verified" else "Locked",
                    modifier = Modifier.size(14.dp),
                    tint = if (stamp.verified) Paper.successInk else Paper.mutedInk,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                stamp.era.title,
                style = type.h2,
                color = if (stamp.verified) Paper.ink else Paper.mutedInk,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (stamp.verified) stamp.venue else (stamp.lockedHint ?: ""),
                style = type.meta,
                color = Paper.mutedInk,
                minLines = 2,
            )
            Spacer(Modifier.weight(1f))
            Text(
                if (stamp.verified) "VERIFIED OFFLINE" else "LOCKED",
                style = type.eyebrow,
                color = if (stamp.verified) Paper.successInk else Paper.mutedInk,
            )
        }
    }
}

@Composable
private fun TicketStubCard(stub: FestShowcase.TicketStub, onClick: () -> Unit) {
    val type = LocalPaperType.current
    val accent = accentFor(stub.era)
    val modern = eraStyle(stub.era) >= EraStyle.Transitional
    val stubInk = if (modern) Paper.goldInk else accent.ink
    Box {
        PaperCard(padding = Space.sm, onClick = onClick) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                Column(Modifier.weight(1f)) {
                    Text(stub.code, style = type.monoCode, color = stubInk)
                    Spacer(Modifier.height(4.dp))
                    Text(stub.title, style = type.h2, color = Paper.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text(stub.where, style = type.meta, color = Paper.mutedInk, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Pill(
                        if (stub.active) "ACTIVE" else stub.statusLabel.uppercase(),
                        if (stub.active) Paper.success else Paper.page,
                        if (stub.active) Paper.white else stubInk,
                        borderColor = if (stub.active) null else stubInk,
                    )
                }
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(Radius.control))
                        .background(Paper.pageGradient)
                        .border(1.dp, Paper.ruleStrong, RoundedCornerShape(Radius.control)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(30.dp), tint = Paper.ink)
                }
            }
        }
        // Semicircular die-cut notches.
        listOf(Alignment.CenterStart to (-7).dp, Alignment.CenterEnd to 7.dp).forEach { (align, offset) ->
            Box(
                Modifier
                    .align(align)
                    .offset(x = offset)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Paper.pageGradient)
                    .border(1.dp, stubInk, CircleShape),
            )
        }
    }
}

/** Two steps: what is lost, then type DELETE; the sign-in prompt that follows is the third check. */
@Composable
private fun DeleteAccountDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val type = LocalPaperType.current
    var step by remember { mutableStateOf(1) }
    var typed by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(step) { if (step == 2) runCatching { focusRequester.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Paper.page,
        title = {
            Text(
                if (step == 1) "Delete your account?" else "Confirm deletion",
                style = type.h2, color = Paper.ink, modifier = Modifier.semantics { heading() },
            )
        },
        text = {
            // The dialog is its own window, so App's tap-to-dismiss-keyboard doesn't reach it.
            val focusManager = LocalFocusManager.current
            Column(Modifier.pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } }) {
                // A live region announces the step change to screen readers.
                Text(
                    "STEP $step OF 2", style = type.eyebrow, color = Paper.mutedInk,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Spacer(Modifier.height(Space.xs))
                if (step == 1) {
                    Text("This is permanent and can't be undone. You will lose:", style = type.bodyText, color = Paper.ink)
                    Spacer(Modifier.height(Space.xs))
                    listOf("Your profile", "Your registrations", "Your predictions", "Your points", "Your check-ins").forEach {
                        Text("•  $it", style = type.bodyText, color = Paper.ink)
                    }
                    Spacer(Modifier.height(Space.xs))
                    Text("Next you'll type DELETE, then sign in again to prove it's you.", style = type.meta, color = Paper.mutedInk)
                } else {
                    Text("Type DELETE to confirm. We'll then ask you to sign in again, and delete everything right after.", style = type.bodyText, color = Paper.ink)
                    Spacer(Modifier.height(Space.xs))
                    androidx.compose.foundation.text.BasicTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        singleLine = true,
                        textStyle = type.bodyText.copy(color = Paper.ink),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Paper.ink),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters,
                            autoCorrectEnabled = false,
                            imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                if (isDeleteConfirmed(typed)) onConfirm()
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .semantics { contentDescription = "Type DELETE to confirm" },
                        decorationBox = { inner ->
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(Radius.control))
                                    .background(Paper.white)
                                    .border(1.dp, Paper.ruleStrong, RoundedCornerShape(Radius.control))
                                    .padding(horizontal = Space.sm, vertical = 12.dp),
                            ) {
                                if (typed.isEmpty()) Text("DELETE", style = type.bodyText, color = Paper.mutedInk)
                                inner()
                            }
                        },
                    )
                }
            }
        },
        confirmButton = {
            val ready = step == 1 || isDeleteConfirmed(typed)
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(Radius.control))
                    .background(if (ready) Paper.live else Paper.disabled)
                    .clickable(enabled = ready, role = Role.Button) { if (step == 1) step = 2 else onConfirm() }
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (step == 1) "Continue" else "Delete permanently",
                    style = type.button, color = if (ready) Paper.white else Paper.disabledText,
                )
            }
        },
        dismissButton = { SecondaryButton(text = "Cancel", onClick = onDismiss) },
    )
}
