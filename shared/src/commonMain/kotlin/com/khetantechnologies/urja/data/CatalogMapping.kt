package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.CollegeInfo
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.SportCategory
import com.khetantechnologies.urja.model.SportEvent
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.VenueInfo
import kotlinx.serialization.Serializable

/*
 * The fest catalogue as stored by the admin callables (#96, `functions/src/catalog.ts`), read
 * from Firestore by signed-in athletes (#105). Every field has a default, so a field the server
 * adds later, or a missing optional one, never breaks the list. Queries ask only for
 * `published == true`; the rules refuse anything else.
 */

@Serializable
data class SportDoc(
    val name: String = "",
    val category: String = "",
    val eraLink: String = "",
)

@Serializable
data class EventDoc(
    val name: String = "",
    val sportId: String = "",
    val category: String = "",
    val eraLink: String = "",
    val rulesSummary: String = "",
    val minTeamSize: Int = 1,
    val maxTeamSize: Int = 1,
    val scheduleLabel: String = "",
    val venueId: String = "",
    val venueName: String = "",
    val prizePool: String = "",
    val slotsTaken: Int = 0,
    val maxSlots: Int = 0,
    val registrationOpen: Boolean = false,
)

@Serializable
data class VenueDoc(
    val name: String = "",
    val campusZone: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val addressText: String = "",
    val mapsUrl: String? = null,
    val sportsHosted: List<String> = emptyList(),
    val capacity: Int = 0,
    val coordinatesLabel: String = "",
)

@Serializable
data class CollegeDoc(
    val name: String = "",
    val shortName: String = "",
    val city: String = "",
)

/**
 * Reads each item with [read], skipping any that can't be read (a malformed document) or that
 * [read] rejects with null. One bad catalogue document must not hide all the others.
 */
fun <D, T> readEach(items: List<D>, read: (D) -> T?): List<T> =
    items.mapNotNull { item ->
        try {
            read(item)
        } catch (malformed: Exception) {
            null
        }
    }

private fun era(value: String): UrjaEra = UrjaEra.entries.firstOrNull { it.name == value } ?: UrjaEra.VIJAY

private fun category(value: String): SportCategory =
    if (value == SportCategory.TRADITIONAL.name) SportCategory.TRADITIONAL else SportCategory.MODERN

/** Maps an event; the sport's display name comes from [sportNames] (sport id → name). */
fun EventDoc.toSportEvent(id: String, sportNames: Map<String, String>): SportEvent? {
    if (name.isBlank()) return null
    return SportEvent(
        id = id,
        name = name,
        sport = sportNames[sportId] ?: name,
        category = category(category),
        eraLink = era(eraLink),
        rulesSummary = rulesSummary,
        minTeamSize = minTeamSize,
        maxTeamSize = maxOf(minTeamSize, maxTeamSize),
        scheduleLabel = scheduleLabel,
        venueId = venueId,
        venueName = venueName,
        prizePool = prizePool,
        slotsTaken = slotsTaken,
        maxSlots = maxSlots,
        registrationOpen = registrationOpen,
    )
}

fun VenueDoc.toVenueInfo(id: String): VenueInfo? {
    if (name.isBlank()) return null
    return VenueInfo(
        id = id,
        name = name,
        campusZone = campusZone,
        coordinatesLabel = coordinatesLabel,
        sportsHosted = sportsHosted,
        capacity = capacity,
        addressText = addressText,
        lat = lat,
        lng = lng,
        mapsUrl = mapsUrl,
    )
}

fun CollegeDoc.toCollegeInfo(id: String): CollegeInfo? =
    if (name.isBlank()) null else CollegeInfo(id = id, name = name, shortName = shortName, city = city)

/** The fest runs in India: a match is "today" by the IST calendar, whatever the phone's zone. */
private const val IST_OFFSET_MILLIS = 330 * 60_000L
private const val DAY_MILLIS = 24 * 60 * 60_000L

private fun istDay(millis: Long): Long = (millis + IST_OFFSET_MILLIS).floorDiv(DAY_MILLIS)

/**
 * The matches at [venueId] today (IST): those with a kickoff today, plus any that are LIVE.
 * Matches with no kickoff time can't be placed on a day, so only a LIVE one shows.
 */
fun matchesAtVenueToday(matches: List<FestMatch>, venueId: String, nowMillis: Long): List<FestMatch> {
    val today = istDay(nowMillis)
    return matches
        .filter { it.venueId == venueId }
        .filter { match ->
            match.status == MatchStatus.LIVE || match.kickoffAtMillis?.let { istDay(it) == today } == true
        }
        .sortedBy { it.kickoffAtMillis ?: Long.MIN_VALUE }
}
