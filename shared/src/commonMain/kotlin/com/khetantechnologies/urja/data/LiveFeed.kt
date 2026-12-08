package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus

/**
 * One document of the server's `liveMatchFeed` collection (#94), written by `publishMatchUpdate`
 * whenever a match starts, changes score or clock, or finishes. A match has no feed document
 * until it goes LIVE.
 *
 * [clockOrDetail] is null when the document doesn't carry it (written before #98).
 * [updatedAtMillis] is null while the server timestamp hasn't resolved.
 */
data class LiveFeedUpdate(
    val matchId: String,
    val status: MatchStatus,
    val scoreA: String,
    val scoreB: String,
    val clockOrDetail: String? = null,
    val updatedAtMillis: Long? = null,
)

/**
 * Everything the feed currently holds, as delivered by one snapshot of the listener.
 * [fromCache] is true when Firestore could not reach the server, so the scores may be stale.
 */
data class LiveFeedSnapshot(
    val updates: List<LiveFeedUpdate>,
    val fromCache: Boolean,
)

/**
 * Applies feed [updates] to [matches]: status, scores and (when the feed carries it) clock text.
 * Feed documents for matches not in the list are ignored, and a match the feed says nothing
 * about is left as it is. Returns the same list instance when nothing changed, so the store
 * doesn't trigger a redraw for a no-op snapshot.
 *
 * A COMPLETED feed document carries no official result; callers re-fetch fixtures for that.
 */
fun mergeLiveFeed(matches: List<FestMatch>, updates: List<LiveFeedUpdate>): List<FestMatch> {
    if (updates.isEmpty()) return matches
    val byId = updates.associateBy { it.matchId }
    var changed = false
    val merged = matches.map { match ->
        val update = byId[match.id] ?: return@map match
        val next = match.copy(
            status = update.status,
            scoreA = update.scoreA,
            scoreB = update.scoreB,
            clockOrDetail = update.clockOrDetail ?: match.clockOrDetail,
        )
        if (next != match) changed = true
        next
    }
    return if (changed) merged else matches
}
