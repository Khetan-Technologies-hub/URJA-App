package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.CollegeDoc
import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.EventDoc
import com.khetantechnologies.urja.data.VenueDoc
import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.data.matchesAtVenueToday
import com.khetantechnologies.urja.data.readEach
import com.khetantechnologies.urja.data.toCollegeInfo
import com.khetantechnologies.urja.data.toSportEvent
import com.khetantechnologies.urja.data.toVenueInfo
import com.khetantechnologies.urja.model.CollegeInfo
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.OTHER_COLLEGE_ID
import com.khetantechnologies.urja.model.SportCategory
import com.khetantechnologies.urja.model.SportEvent
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.model.VenueInfo
import com.khetantechnologies.urja.state.CatalogueLoad
import com.khetantechnologies.urja.state.UrjaAppStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The server catalogue (#105): mapping, today's matches at a venue, and the store's behaviour. */
class ServerCatalogueTest {

    // --- Mapping ---

    @Test
    fun eventsTakeTheSportNameAndKeepServerValues() {
        val event = EventDoc(
            name = "Hockey Men", sportId = "sport_hockey", category = "TRADITIONAL", eraLink = "VIRASAT",
            minTeamSize = 11, maxTeamSize = 16, venueId = "v1", venueName = "Hockey Turf", slotsTaken = 3,
            maxSlots = 12, registrationOpen = true,
        ).toSportEvent("ev_hockey", mapOf("sport_hockey" to "Hockey"))!!
        assertEquals("Hockey", event.sport)
        assertEquals(SportCategory.TRADITIONAL, event.category)
        assertEquals(UrjaEra.VIRASAT, event.eraLink)
        assertEquals(3 to 12, event.slotsTaken to event.maxSlots)
        assertTrue(event.registrationOpen)
        assertNull(EventDoc(name = "").toSportEvent("blank", emptyMap()), "a nameless document is skipped")
        assertEquals("Odd", EventDoc(name = "Odd", sportId = "unknown").toSportEvent("e", emptyMap())!!.sport)
    }

    @Test
    fun venuesLinkToMapsFromTheirOwnLinkOrCoordinates() {
        val venue = VenueDoc(name = "Turf", lat = 30.35, lng = 76.36, addressText = "Thapar campus", capacity = 900)
            .toVenueInfo("v1")!!
        assertEquals("Thapar campus", venue.addressText)
        assertEquals("https://www.google.com/maps/search/?api=1&query=30.35,76.36", venue.mapLink)
        assertEquals("https://maps.example/turf", venue.copy(mapsUrl = "https://maps.example/turf").mapLink)
        assertNull(venue.copy(lat = null).mapLink)
        assertEquals(CollegeInfo("c1", "Thapar Institute", "TIET", "Patiala"), CollegeDoc("Thapar Institute", "TIET", "Patiala").toCollegeInfo("c1"))
    }

    @Test
    fun aDocumentThatCantBeReadIsSkippedAndTheRestStillShow() {
        val docs = listOf("good", "malformed", "nameless", "also good")
        val read: (String) -> String? = { doc ->
            when (doc) {
                "malformed" -> throw IllegalArgumentException("expected Double, found String")
                "nameless" -> null
                else -> doc
            }
        }
        assertEquals(listOf("good", "also good"), readEach(docs, read))
    }

    @Test
    fun todayAtAVenueUsesTheIndianCalendar() = runTest {
        val demoMatch = DemoUrjaRepository().getInitialMatches().first()
        // 2027-02-19 18:00 UTC is 23:30 IST on the 19th; 18:31 UTC is already the 20th in India.
        val now = 1_803_060_000_000L // 2027-02-19 18:00 UTC
        fun match(id: String, kickoff: Long?, venue: String = "v1", status: MatchStatus = MatchStatus.UPCOMING) =
            demoMatch.copy(id = id, venueId = venue, kickoffAtMillis = kickoff, status = status)
        val matches = listOf(
            match("later_today", now + 20 * 60_000),
            match("tomorrow_ist", now + 31 * 60_000),
            match("earlier_today", now - 10 * 3_600_000),
            match("other_venue", now, venue = "v2"),
            match("untimed", null),
            match("live_untimed", null, status = MatchStatus.LIVE),
        )
        assertEquals(listOf("live_untimed", "earlier_today", "later_today"), matchesAtVenueToday(matches, "v1", now).map { it.id })
    }

    // --- Store ---

    private val serverEvent = SportEvent(
        id = "ev_server", name = "Server Hockey", sport = "Hockey", category = SportCategory.TRADITIONAL,
        eraLink = UrjaEra.VIRASAT, rulesSummary = "", minTeamSize = 11, maxTeamSize = 16, scheduleLabel = "",
        venueId = "v_server", venueName = "Server Turf", prizePool = "", slotsTaken = 0, maxSlots = 8,
    )
    private val serverVenue = VenueInfo("v_server", "Server Turf", "", "", emptyList(), 100, addressText = "Real address")
    private val colleges = listOf(CollegeInfo("col_tiet", "Thapar Institute", "TIET", "Patiala"))

    private class ServerRepo(
        val profile: UserProfile,
        val events: suspend () -> List<SportEvent>,
        val venues: List<VenueInfo>,
        val collegeList: List<CollegeInfo>,
    ) : DemoUrjaRepository() {
        override val servesServerCatalogue: Boolean get() = true
        override suspend fun getEvents(): List<SportEvent> = events()
        override suspend fun getVenues(): List<VenueInfo> = venues
        override suspend fun getColleges(): List<CollegeInfo> = collegeList
        override suspend fun restoreSession(): UserProfile = profile
    }

    private val legacyProfile = UserProfile(
        id = "athlete-1", name = "Athlete", email = "athlete@example.test", college = "Thapar",
        rollNumber = "R123", sportsOfInterest = listOf("Hockey"), passCode = "URJA27-TEST", branch = "CSE",
        phone = "9876543210", profileComplete = true,
    )

    private suspend fun UrjaAppStore.awaitCatalogue() = withContext(Dispatchers.Default) {
        repeat(500) {
            if (catalogueLoad == CatalogueLoad.READY || catalogueLoad == CatalogueLoad.FAILED) return@withContext
            delay(10)
        }
        error("The catalogue never finished loading.")
    }

    private suspend fun signedIn(repo: ServerRepo): UrjaAppStore {
        clearCachedProfile()
        return UrjaAppStore(authRepo = repo).also {
            it.loadInitialData()
            assertTrue(it.events.isEmpty() && it.venues.isEmpty(), "Nothing before sign-in, never the demo catalogue.")
            assertTrue(it.restoreSession())
            it.awaitCatalogue()
        }
    }

    @Test
    fun aSignedInAthleteSeesOnlyTheServerCatalogue() = runTest {
        val store = signedIn(ServerRepo(legacyProfile.copy(collegeId = "col_tiet"), { listOf(serverEvent) }, listOf(serverVenue), colleges))
        assertEquals(listOf("ev_server"), store.events.map { it.id })
        assertEquals(listOf("v_server"), store.venues.map { it.id })
        assertEquals(colleges, store.colleges)
        assertFalse(store.needsProfileSetup)

        store.signOut()
        assertTrue(store.events.isEmpty() && store.venues.isEmpty() && store.colleges.isEmpty())
    }

    @Test
    fun aFailedLoadShowsNothingRatherThanDemoData() = runTest {
        val store = signedIn(ServerRepo(legacyProfile, { throw IllegalStateException("offline") }, listOf(serverVenue), colleges))
        assertEquals(CatalogueLoad.FAILED, store.catalogueLoad)
        assertTrue(store.events.isEmpty())
        assertTrue(store.venues.isEmpty())
    }

    @Test
    fun aProfileWithATypedCollegeLoadsAndIsAskedToPickOne() = runTest {
        val repo = ServerRepo(legacyProfile, { listOf(serverEvent) }, listOf(serverVenue), colleges)
        val store = signedIn(repo)
        assertEquals("Thapar", store.currentUser?.college, "the old profile still loads")
        assertTrue(store.needsCollegePick)
        assertTrue(store.needsProfileSetup)

        // A pick is required; an unknown id is refused.
        assertTrue(store.completeProfile("R123", "CSE", "Thapar", "9876543210").isFailure)
        assertTrue(store.completeProfile("R123", "CSE", "Thapar", "9876543210", collegeId = "col_nope").isFailure)

        val saved = store.completeProfile("R123", "CSE", "anything", "9876543210", collegeId = "col_tiet").getOrThrow()
        assertEquals("col_tiet", saved.collegeId)
        assertEquals("Thapar Institute", saved.college, "a picked college is saved by its listed name")
        assertFalse(store.needsProfileSetup)
    }

    @Test
    fun otherKeepsATypedCollege() = runTest {
        val store = signedIn(ServerRepo(legacyProfile, { emptyList() }, emptyList(), colleges))
        assertTrue(store.completeProfile("R123", "CSE", "  ", "9876543210", collegeId = OTHER_COLLEGE_ID).isFailure)
        val saved = store.completeProfile("R123", "CSE", "Small College", "9876543210", collegeId = OTHER_COLLEGE_ID).getOrThrow()
        assertEquals(OTHER_COLLEGE_ID to "Small College", saved.collegeId to saved.college)
        assertFalse(store.needsCollegePick)
    }

    @Test
    fun theDemoCatalogueNeverAsksForACollege() = runTest {
        val store = UrjaAppStore()
        store.loadInitialData()
        assertTrue(store.events.isNotEmpty(), "the demo app keeps its sample catalogue")
        assertTrue(store.colleges.isEmpty())
        assertFalse(store.needsCollegePick)
    }
}
