package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.DemoFestContent
import com.khetantechnologies.urja.model.EraContent
import com.khetantechnologies.urja.model.FestConfig
import com.khetantechnologies.urja.model.FestDay
import com.khetantechnologies.urja.model.FutureChampion
import com.khetantechnologies.urja.model.HeritageSport
import com.khetantechnologies.urja.model.KeyMomentContent
import com.khetantechnologies.urja.model.LegendProfile
import com.khetantechnologies.urja.model.PastEdition
import com.khetantechnologies.urja.model.PrimaryCta
import com.khetantechnologies.urja.model.TransformationMilestone
import com.khetantechnologies.urja.model.UrjaEra
import kotlinx.serialization.Serializable

/**
 * Fest config and era hero content (#107). The demo repository returns the labelled sample
 * content; a server-backed one returns only what the organisers published, or nothing.
 */
interface FestContentRepository {
    /** True when this content (and the heritage catalogue) comes from the server after sign-in. */
    val servesServerContent: Boolean get() = false

    suspend fun getFestConfig(): FestConfig? = DemoFestContent.config

    suspend fun getEraContent(): Map<UrjaEra, EraContent> = DemoFestContent.eras
}

/*
 * Firestore documents written by the #106 content callables (`functions/src/content.ts`).
 * Every field has a default so a missing optional field never drops the document; timestamps
 * are read separately by the repository.
 */

@Serializable
data class FestDayDoc(val dayNumber: Int = 0, val date: String = "", val era: String = "")

@Serializable
data class FestConfigDoc(
    val editionLabel: String = "",
    val hostInstitution: String = "",
    val days: List<FestDayDoc> = emptyList(),
)

@Serializable
data class KeyMomentDoc(val label: String = "", val iconKey: String = "")

@Serializable
data class EraContentDoc(
    val heroTitle: String = "",
    val heroMatchId: String? = null,
    val heroVenueText: String? = null,
    val heroKickoffText: String? = null,
    val primaryCta: String = "NONE",
    val rewardText: String? = null,
    val keyMoments: List<KeyMomentDoc> = emptyList(),
)

@Serializable
data class HeritageSportDoc(
    val era: String = "",
    val name: String = "",
    val traditionalTitle: String = "",
    val period: String = "",
    val originRegion: String = "",
    val summary: String = "",
    val historyStory: String = "",
    val howItIsPlayed: String = "",
    val urjaFormatAndRules: List<String> = emptyList(),
    val iconKey: String = "",
    val linkedSportId: String? = null,
)

@Serializable
data class LegendDoc(
    val name: String = "",
    val sport: String = "",
    val eraYears: String = "",
    val headline: String = "",
    val story: String = "",
    val keyStats: List<String> = emptyList(),
    val quote: String? = null,
    val imageDescription: String = "",
    val imageUrl: String? = null,
    val era: String? = null,
)

@Serializable
data class PastEditionDoc(
    val year: Int = 0,
    val tagline: String = "",
    val championCollegeId: String? = null,
    val runnerUpCollegeId: String? = null,
    val collegesCount: Int = 0,
    val athletesCount: Int = 0,
    val highlights: List<String> = emptyList(),
)

@Serializable
data class MilestoneDoc(val year: String = "", val title: String = "", val detail: String = "")

@Serializable
data class ChampionDoc(
    val name: String = "",
    val discipline: String = "",
    val badge: String = "",
    val achievement: String = "",
)

private fun eraOf(value: String): UrjaEra? = UrjaEra.entries.firstOrNull { it.name == value }

fun FestConfigDoc.toFestConfig(startMillis: Long?, endMillis: Long?): FestConfig? {
    if (startMillis == null || endMillis == null || editionLabel.isBlank()) return null
    return FestConfig(
        editionLabel = editionLabel,
        hostInstitution = hostInstitution,
        festStartAtMillis = startMillis,
        festEndAtMillis = endMillis,
        days = days.mapNotNull { day -> eraOf(day.era)?.let { FestDay(day.dayNumber, day.date, it) } }
            .sortedBy { it.dayNumber },
    )
}

/** [id] is the era in lowercase, as the server requires. */
fun EraContentDoc.toEraContent(id: String): EraContent? {
    val era = eraOf(id.uppercase()) ?: return null
    if (heroTitle.isBlank()) return null
    return EraContent(
        era = era,
        heroTitle = heroTitle,
        heroMatchId = heroMatchId,
        heroVenueText = heroVenueText,
        heroKickoffText = heroKickoffText,
        primaryCta = PrimaryCta.entries.firstOrNull { it.name == primaryCta } ?: PrimaryCta.NONE,
        rewardText = rewardText,
        keyMoments = keyMoments.filter { it.label.isNotBlank() }.map { KeyMomentContent(it.label, it.iconKey) },
    )
}

fun HeritageSportDoc.toHeritageSport(id: String, sportNames: Map<String, String>): HeritageSport? {
    val era = eraOf(era) ?: return null
    if (name.isBlank()) return null
    return HeritageSport(
        id = id,
        era = era,
        name = name,
        traditionalTitle = traditionalTitle,
        period = period,
        originRegion = originRegion,
        summary = summary,
        historyStory = historyStory,
        howItIsPlayed = howItIsPlayed,
        urjaFormatAndRules = urjaFormatAndRules,
        iconKey = iconKey,
        linkedSportName = linkedSportId?.let { sportNames[it] }.orEmpty(),
    )
}

fun LegendDoc.toLegend(id: String): LegendProfile? =
    if (name.isBlank()) null else LegendProfile(
        id = id,
        name = name,
        sport = sport,
        eraYears = eraYears,
        headline = headline,
        story = story,
        keyStats = keyStats,
        quote = quote.orEmpty(),
        imageDescription = imageDescription,
        imageUrl = imageUrl?.takeIf { it.startsWith("https://") },
        era = era?.let(::eraOf),
    )

/** College ids are shown by name ([collegeNames]); an unknown id shows nothing. */
fun PastEditionDoc.toPastEdition(collegeNames: Map<String, String>): PastEdition? =
    if (year == 0) null else PastEdition(
        year = year,
        tagline = tagline,
        championCollege = championCollegeId?.let { collegeNames[it] }.orEmpty(),
        runnerUpCollege = runnerUpCollegeId?.let { collegeNames[it] }.orEmpty(),
        collegesCount = collegesCount,
        athletesCount = athletesCount,
        highlights = highlights,
    )

fun MilestoneDoc.toMilestone(id: String): TransformationMilestone? =
    if (title.isBlank()) null else TransformationMilestone(id = id, year = year, title = title, detail = detail)

fun ChampionDoc.toChampion(id: String): FutureChampion? =
    if (name.isBlank()) null else FutureChampion(id = id, name = name, discipline = discipline, badge = badge, achievement = achievement)
