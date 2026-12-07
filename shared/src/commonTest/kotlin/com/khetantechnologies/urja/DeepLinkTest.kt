package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.FestTab
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.navigation.UrjaDeepLink
import com.khetantechnologies.urja.state.UrjaAppStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Ticket #80: `urja://` links. */
class DeepLinkTest {

    private val linkable: List<Pair<String, UrjaRoute>> = listOf(
        "urja://home" to UrjaRoute.Hub,
        "urja://schedule" to UrjaRoute.Schedule,
        "urja://live" to UrjaRoute.Live,
        "urja://rewards" to UrjaRoute.Rewards,
        "urja://profile" to UrjaRoute.Profile,
        "urja://match/m_cric_live" to UrjaRoute.MatchDetail("m_cric_live"),
        "urja://match/m_cric_live/stream" to UrjaRoute.LiveStream("m_cric_live"),
        "urja://match/m_cric_live/predict" to UrjaRoute.PredictMatch("m_cric_live"),
        "urja://match/m_cric_live/check-in" to UrjaRoute.VenueCheckIn("m_cric_live"),
        "urja://venue/v-01" to UrjaRoute.VenueDetail("v-01"),
        "urja://sport/kabaddi" to UrjaRoute.SportDetail("kabaddi"),
        "urja://legend/L_7" to UrjaRoute.LegendDetail("L_7"),
    )

    @Test
    fun everyRowOfTheTableParsesAndFormats() {
        linkable.forEach { (uri, route) ->
            assertEquals(route, UrjaDeepLink.parse(uri), uri)
            assertEquals(uri, UrjaDeepLink.format(route), uri)
        }
    }

    @Test
    fun parseOfFormatIsTheSameRouteForEveryLinkableRoute() {
        linkable.forEach { (_, route) ->
            assertEquals(route, UrjaDeepLink.parse(UrjaDeepLink.format(route)!!))
        }
    }

    @Test
    fun routesThatAreNotLinkableHaveNoLink() {
        listOf(
            UrjaRoute.Intro,
            UrjaRoute.Welcome,
            UrjaRoute.ProfileEdit,
            UrjaRoute.EraDetail(UrjaEra.UDAAN),
            UrjaRoute.Sheet(FestModal.NOTIFICATIONS),
            UrjaRoute.MatchDetail("has space"),
            UrjaRoute.VenueDetail(""),
        ).forEach { assertNull(UrjaDeepLink.format(it), it.toString()) }
    }

    @Test
    fun forgivingButStrictWhereItMatters() {
        assertEquals(UrjaRoute.MatchDetail("m1"), UrjaDeepLink.parse("URJA://Match/m1"))
        assertEquals(UrjaRoute.MatchDetail("m1"), UrjaDeepLink.parse("urja://match/m1/"))
        assertEquals(UrjaRoute.MatchDetail("m1"), UrjaDeepLink.parse("urja://match/m1?utm_source=qr#top"))
        assertEquals(UrjaRoute.Schedule, UrjaDeepLink.parse("  urja://schedule  "))
        // IDs keep their case.
        assertEquals(UrjaRoute.VenueDetail("Hall_A"), UrjaDeepLink.parse("urja://venue/Hall_A"))
        assertEquals(UrjaRoute.MatchDetail("x".repeat(64)), UrjaDeepLink.parse("urja://match/${"x".repeat(64)}"))
    }

    @Test
    fun invalidLinksDoNotParse() {
        listOf(
            // Unknown path
            "urja://",
            "urja://settings",
            "urja://match",
            "urja://team/t1",
            "urja://match/m1/score",
            "urja://home/now",
            // Bad ID
            "urja://match/has space",
            "urja://match/m1%20x",
            "urja://venue/../etc",
            "urja://sport/${"x".repeat(65)}",
            "urja://match//predict",
            // Extra path segment
            "urja://match/m1/predict/extra",
            "urja://venue/v1/extra",
            "urja://match/m1//",
            // Another scheme or not a link
            "https://urja.app/match/m1",
            "urjax://match/m1",
            "com.googleusercontent.apps.123:/oauth2redirect",
            "match/m1",
            "",
        ).forEach { assertNull(UrjaDeepLink.parse(it), it) }
    }

    @Test
    fun aNotificationMatchUsesTheSameParser() {
        assertEquals(
            UrjaRoute.MatchDetail("m_cric_live"),
            UrjaDeepLink.parse(UrjaDeepLink.forNotificationMatch("m_cric_live")),
        )
        assertNull(UrjaDeepLink.parse(UrjaDeepLink.forNotificationMatch("bad id")))
    }

    // --- Opening links through the store ---

    private suspend fun signedInStore(): UrjaAppStore {
        // iOS tests share persistent NSUserDefaults across cases.
        clearCachedProfile()
        return UrjaAppStore().also {
            it.loadInitialData()
            it.signInWithDemoAccount()
        }
    }

    @Test
    fun aLinkOpensOnTopOfWhereTheUserWas() = runTest {
        val store = signedInStore()
        try {
            store.selectTab(FestTab.SCHEDULE)
            val matchId = store.matches.first().id

            store.openDeepLink("urja://match/$matchId/predict")

            assertEquals(listOf(UrjaRoute.Schedule, UrjaRoute.PredictMatch(matchId)), store.backStack)
            store.handleBack()
            assertEquals(UrjaRoute.Schedule, store.currentRoute)
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun aBadLinkOpensHome() = runTest {
        val store = signedInStore()
        try {
            store.navigate(UrjaRoute.MatchDetail(store.matches.first().id))

            store.openDeepLink("urja://match/m1/predict/extra")

            assertEquals(listOf<UrjaRoute>(UrjaRoute.Hub), store.backStack)
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun anUnknownPopupIdOpensHomeButAnUnknownMatchShowsNotFound() = runTest {
        val store = signedInStore()
        try {
            store.openDeepLink("urja://venue/no_such_venue")
            assertEquals(listOf<UrjaRoute>(UrjaRoute.Hub), store.backStack)
            store.openDeepLink("urja://sport/no_such_sport")
            assertEquals(listOf<UrjaRoute>(UrjaRoute.Hub), store.backStack)
            store.openDeepLink("urja://legend/no_such_legend")
            assertEquals(listOf<UrjaRoute>(UrjaRoute.Hub), store.backStack)

            // The match screens have their own "Match not found." state.
            store.openDeepLink("urja://match/no_such_match")
            assertEquals(UrjaRoute.MatchDetail("no_such_match"), store.currentRoute)
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun knownPopupIdsOpenTheirPopup() = runTest {
        val store = signedInStore()
        try {
            val venue = store.venues.first().id
            val sport = (store.aadiSports + store.virasatSports).first().id
            val legend = store.legends.first().id

            store.openDeepLink("urja://venue/$venue")
            assertEquals(UrjaRoute.VenueDetail(venue), store.currentRoute)
            store.openDeepLink("urja://sport/$sport")
            assertEquals(UrjaRoute.SportDetail(sport), store.currentRoute)
            store.openDeepLink("urja://legend/$legend")
            assertEquals(UrjaRoute.LegendDetail(legend), store.currentRoute)
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun aLinkOpenedWhileSignedOutOpensRightAfterSignIn() = runTest {
        clearCachedProfile()
        val store = UrjaAppStore().also { it.loadInitialData() }
        try {
            val venue = store.venues.first().id

            store.openDeepLink("urja://venue/$venue")
            assertEquals(UrjaRoute.VenueDetail(venue), store.pendingRoute)

            store.signInWithDemoAccount()
            assertNull(store.pendingRoute)
            assertEquals(listOf(UrjaRoute.Hub, UrjaRoute.VenueDetail(venue)), store.backStack)
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun anUnknownPopupHeldUntilSignInOpensHome() = runTest {
        clearCachedProfile()
        val store = UrjaAppStore().also { it.loadInitialData() }
        try {
            store.openDeepLink("urja://legend/no_such_legend")
            store.signInWithDemoAccount()
            assertEquals(listOf<UrjaRoute>(UrjaRoute.Hub), store.backStack)
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun signingOutDropsAHeldLink() = runTest {
        val store = signedInStore()
        try {
            store.signOut()
            store.openDeepLink("urja://match/${store.matches.first().id}")
            assertEquals(UrjaRoute.MatchDetail(store.matches.first().id), store.pendingRoute)

            store.signOut()
            assertNull(store.pendingRoute)
        } finally {
            clearCachedProfile()
        }
    }
}
