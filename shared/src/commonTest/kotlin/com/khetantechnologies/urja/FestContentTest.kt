package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.EraContentDoc
import com.khetantechnologies.urja.data.FestConfigDoc
import com.khetantechnologies.urja.data.FestDayDoc
import com.khetantechnologies.urja.data.KeyMomentDoc
import com.khetantechnologies.urja.data.LegendDoc
import com.khetantechnologies.urja.data.PastEditionDoc
import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.data.toEraContent
import com.khetantechnologies.urja.data.toFestConfig
import com.khetantechnologies.urja.data.toLegend
import com.khetantechnologies.urja.data.toPastEdition
import com.khetantechnologies.urja.model.DemoFestContent
import com.khetantechnologies.urja.model.EraContent
import com.khetantechnologies.urja.model.FestConfig
import com.khetantechnologies.urja.model.FestDay
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.LegendProfile
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.PrimaryCta
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.model.toHero
import com.khetantechnologies.urja.state.UrjaAppStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The organisers' fest content (#107): mapping, the hero card, and the store. */
class FestContentTest {

    private val start = 1_802_953_800_000L
    private val end = 1_803_320_999_000L

    @Test
    fun festConfigMapsDaysErasAndDates() {
        val config = FestConfigDoc(
            editionLabel = "12th Edition",
            hostInstitution = "TIET Patiala",
            days = listOf(FestDayDoc(2, "2027-03-01", "VIJAY"), FestDayDoc(1, "2027-02-28", "UDAAN")),
        ).toFestConfig(start, end)!!
        assertEquals(listOf(1, 2), config.days.map { it.dayNumber })
        assertEquals(UrjaEra.UDAAN, config.eraForDay(1))
        assertNull(config.eraForDay(9))
        assertEquals("FEB 28 – MAR 1", config.datesLabel)
        assertEquals("FEB 18 – 22", DemoFestContent.config.datesLabel)
        assertNull(FestConfigDoc(editionLabel = "x").toFestConfig(null, end), "no window, no countdown")
    }

    @Test
    fun eraHeroUsesItsMatchWhenSet() = runTest {
        val match: FestMatch = DemoUrjaRepository().getInitialMatches().first().copy(id = "m_final", status = MatchStatus.LIVE)
        val content = EraContentDoc(
            heroTitle = "Finals night", heroMatchId = "m_final", primaryCta = "WATCH_LIVE", rewardText = "+300",
            keyMoments = listOf(KeyMomentDoc("Torch", "fire"), KeyMomentDoc("", "x")),
        ).toEraContent("vijay")!!
        assertEquals(UrjaEra.VIJAY, content.era)
        assertEquals(1, content.keyMoments.size, "a blank moment is dropped")
        val hero = content.toHero(listOf(match))
        assertEquals(match.venueName, hero.venue)
        assertTrue(hero.live)
        assertEquals(PrimaryCta.WATCH_LIVE, hero.primary)

        val textOnly = EraContentDoc(heroTitle = "Opening", heroVenueText = "Track", heroKickoffText = "6 PM", primaryCta = "??")
            .toEraContent("aadi")!!.toHero(emptyList())
        assertEquals("Track" to "6 PM", textOnly.venue to textOnly.kickoff)
        assertEquals(PrimaryCta.NONE, textOnly.primary)
        assertNull(EraContentDoc(heroTitle = "x").toEraContent("modern"))
    }

    @Test
    fun legendsKeepHttpsImagesAndEditionsNameColleges() {
        val legend = LegendDoc(name = "Asha", imageDescription = "Asha lifting the cup", imageUrl = "https://img.example/asha.jpg").toLegend("l1")!!
        assertEquals("https://img.example/asha.jpg", legend.imageUrl)
        assertEquals("Asha lifting the cup", legend.imageDescription)
        assertNull(LegendDoc(name = "Ravi", imageUrl = "http://insecure/x.jpg").toLegend("l2")!!.imageUrl)
        assertEquals(UrjaEra.AADI, LegendDoc(name = "Asha", era = "AADI").toLegend("l3")!!.era)
        assertNull(LegendDoc(name = "Asha", era = "MODERN").toLegend("l4")!!.era, "an unknown era is dropped")
        val edition = PastEditionDoc(year = 2026, championCollegeId = "col_tiet", runnerUpCollegeId = "col_gone")
            .toPastEdition(mapOf("col_tiet" to "Thapar Institute"))!!
        assertEquals("Thapar Institute" to "", edition.championCollege to edition.runnerUpCollege)
    }

    // --- Store ---

    private class ServerRepo : DemoUrjaRepository() {
        var config: FestConfig? = null
        var fail = false
        var failLegends = false
        override val servesServerFixtures: Boolean get() = true
        override val servesServerContent: Boolean get() = true
        override suspend fun getInitialMatches(): List<FestMatch> = emptyList()
        override suspend fun getFestConfig(): FestConfig? = if (fail) throw IllegalStateException("offline") else config
        override suspend fun getEraContent(): Map<UrjaEra, EraContent> =
            mapOf(UrjaEra.AADI to EraContent(UrjaEra.AADI, "Server hero", primaryCta = PrimaryCta.TICKET))
        override suspend fun getLegends(): List<LegendProfile> =
            if (failLegends) throw IllegalStateException("offline") else emptyList()
        override suspend fun getAadiOriginSports() = emptyList<com.khetantechnologies.urja.model.HeritageSport>()
        override suspend fun getVirasatTraditionalSports() = emptyList<com.khetantechnologies.urja.model.HeritageSport>()
        override suspend fun getPastEditions() = emptyList<com.khetantechnologies.urja.model.PastEdition>()
        override suspend fun getUdaanMilestones() = emptyList<com.khetantechnologies.urja.model.TransformationMilestone>()
        override suspend fun getVijayFutureChampions() = emptyList<com.khetantechnologies.urja.model.FutureChampion>()
        override suspend fun restoreSession(): UserProfile = UserProfile(
            id = "athlete-1", name = "Athlete", email = "athlete@example.test", college = "TIET", rollNumber = "R123",
            sportsOfInterest = listOf("Hockey"), passCode = "URJA27-TEST", branch = "CSE", phone = "9876543210",
            profileComplete = true,
        )
    }

    private suspend fun waitFor(condition: () -> Boolean) = withContext(Dispatchers.Default) {
        repeat(500) {
            if (condition()) return@withContext
            delay(10)
        }
        error("Timed out.")
    }

    @Test
    fun firebaseUsersSeeOnlyPublishedContentAndARefreshPicksUpChanges() = runTest {
        clearCachedProfile()
        val repo = ServerRepo()
        val store = UrjaAppStore(authRepo = repo)
        store.loadInitialData()
        assertNull(store.festConfig, "no sample dates before sign-in")
        assertTrue(store.eraContent.isEmpty() && store.legends.isEmpty() && store.aadiSports.isEmpty())

        assertTrue(store.restoreSession())
        waitFor { store.eraContent.isNotEmpty() }
        assertNull(store.festConfig, "nothing published yet: no countdown, never the sample one")
        assertEquals("Server hero", store.eraHero(UrjaEra.AADI)?.title)
        assertNull(store.eraHero(UrjaEra.VIJAY), "no hero for an era without content")
        assertEquals(UrjaEra.VIJAY, store.eraForDay(4))

        // The organisers publish festConfig; a refresh shows the new countdown and day → era.
        repo.config = FestConfig("12th Edition", "TIET", start, end, listOf(FestDay(4, "2027-02-21", UrjaEra.AADI)))
        waitFor { store.matchesLoad !is com.khetantechnologies.urja.state.MatchesLoad.Loading }
        store.refreshMatches(userInitiated = true)
        waitFor { store.festConfig != null }
        assertEquals("12th Edition", store.festConfig?.editionLabel)
        assertEquals(UrjaEra.AADI, store.eraForDay(4))

        // A failed refresh keeps what was shown.
        repo.fail = true
        store.loadFestContent()
        assertEquals("12th Edition", store.festConfig?.editionLabel)

        // Each section loads on its own: failing legends don't hold back a new festConfig.
        repo.fail = false
        repo.failLegends = true
        repo.config = repo.config!!.copy(editionLabel = "13th Edition")
        store.loadFestContent()
        assertEquals("13th Edition", store.festConfig?.editionLabel)
        assertEquals("Server hero", store.eraHero(UrjaEra.AADI)?.title)

        store.signOut()
        assertNull(store.festConfig)
        assertTrue(store.eraContent.isEmpty())
    }

    @Test
    fun aResumeReloadsContentAtMostEvery15Minutes() = runTest {
        clearCachedProfile()
        var now = start
        val repo = object : DemoUrjaRepository() {
            var configReads = 0
            override val servesServerFixtures: Boolean get() = true
            override val servesServerContent: Boolean get() = true
            override suspend fun getInitialMatches(): List<FestMatch> = emptyList()
            override suspend fun getFestConfig(): FestConfig? {
                configReads++
                return null
            }
            override suspend fun getEraContent(): Map<UrjaEra, EraContent> =
                mapOf(UrjaEra.AADI to EraContent(UrjaEra.AADI, "Server hero"))
            override suspend fun restoreSession(): UserProfile = ServerRepo().restoreSession()
        }
        val store = UrjaAppStore(authRepo = repo, nowMillis = { now })
        store.loadInitialData()
        assertTrue(store.restoreSession())
        waitFor { store.eraContent.isNotEmpty() }
        waitFor { store.matchesLoad !is com.khetantechnologies.urja.state.MatchesLoad.Loading }
        assertEquals(1, repo.configReads)

        // A resume (and a finished match's re-fetch) soon after: no content reload.
        now += 60_000
        store.refreshMatches()
        store.refreshMatchesNow()
        withContext(Dispatchers.Default) { delay(200) }
        assertEquals(1, repo.configReads)

        // Pull-to-refresh always reloads.
        store.refreshMatches(userInitiated = true)
        waitFor { repo.configReads == 2 }

        // A resume after 15 minutes reloads.
        now += com.khetantechnologies.urja.state.CONTENT_RESUME_REFRESH_MS
        store.refreshMatches()
        waitFor { repo.configReads == 3 }
    }

    @Test
    fun eraScreensListLegendsByTheirEra() = runTest {
        val store = UrjaAppStore()
        store.loadInitialData()
        assertEquals(listOf("leg_balbir", "leg_dhyanchand", "leg_jadhav"), store.legendsFor(UrjaEra.AADI).map { it.id }.sorted())
        assertTrue(store.legendsFor(UrjaEra.VIRASAT).none { it.era == UrjaEra.AADI })
        assertEquals(store.legends.size, store.legendsFor(UrjaEra.AADI).size + store.legendsFor(UrjaEra.VIRASAT).size)
        assertTrue(store.legendsFor(UrjaEra.UDAAN).isEmpty())
    }

    @Test
    fun predictOpensTheHeroMatchWhileOpenElseTheNextOne() = runTest {
        val store = UrjaAppStore()
        store.loadInitialData()
        val next = store.nextPredictableMatch!!
        val open = store.matches.last { store.grader.canPredict(it) }
        val closed = store.matches.firstOrNull { !store.grader.canPredict(it) }
        fun hero(matchId: String?) = EraContent(UrjaEra.VIJAY, "Finals", heroMatchId = matchId, primaryCta = PrimaryCta.PREDICT)
            .toHero(store.matches)
        assertEquals(open.id, store.predictMatchIdFor(hero(open.id)))
        assertEquals(next.id, store.predictMatchIdFor(hero(null)))
        if (closed != null) assertEquals(next.id, store.predictMatchIdFor(hero(closed.id)))
    }

    @Test
    fun theDemoAppKeepsItsLabelledSampleContent() = runTest {
        val store = UrjaAppStore()
        store.loadInitialData()
        assertEquals(DemoFestContent.config, store.festConfig)
        assertTrue(store.festConfig!!.editionLabel.contains("SAMPLE"))
        assertEquals("Opening Ceremony:\nThe Torch of Aadi", store.eraHero(UrjaEra.AADI)?.title)
        assertTrue(store.legends.isNotEmpty())
    }
}
