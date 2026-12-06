package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.FestTab
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.state.UrjaAppStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ticket #79: the UrjaRoute back stack decides which screen is showing. */
class NavigationTest {

    private suspend fun signedInStore(): UrjaAppStore {
        // iOS tests share persistent NSUserDefaults across cases.
        clearCachedProfile()
        return UrjaAppStore().also {
            it.loadInitialData()
            it.signInWithDemoAccount()
        }
    }

    private fun UrjaAppStore.firstMatchId() = matches.first().id
    private fun UrjaAppStore.firstVenueId() = venues.first().id

    @Test
    fun pushPopAndReplaceFollowTheStack() = runTest {
        val store = signedInStore()
        try {
            val match = UrjaRoute.MatchDetail(store.firstMatchId())
            val predict = UrjaRoute.PredictMatch(store.firstMatchId())

            assertEquals(listOf<UrjaRoute>(UrjaRoute.Hub), store.backStack)

            store.navigate(match)
            assertEquals(listOf(UrjaRoute.Hub, match), store.backStack)

            // Pushing the route already on top does nothing.
            store.navigate(match)
            assertEquals(2, store.backStack.size)

            store.replaceTop(predict)
            assertEquals(listOf(UrjaRoute.Hub, predict), store.backStack)

            assertTrue(store.popBack())
            assertEquals(UrjaRoute.Hub, store.currentRoute)
            assertFalse(store.popBack())

            store.navigate(match)
            store.replaceRoot(UrjaRoute.Schedule)
            assertEquals(listOf<UrjaRoute>(UrjaRoute.Schedule), store.backStack)
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun backClosesTheMostRecentlyOpenedScreenFirst() = runTest {
        val store = signedInStore()
        try {
            val venue = UrjaRoute.VenueDetail(store.firstVenueId())
            val match = UrjaRoute.MatchDetail(store.firstMatchId())
            val sheet = UrjaRoute.Sheet(FestModal.NOTIFICATIONS)

            store.navigate(venue)
            store.navigate(match)
            store.navigate(sheet)

            assertTrue(store.handleBack())
            assertEquals(match, store.currentRoute)
            assertTrue(store.handleBack())
            assertEquals(venue, store.currentRoute)
            assertTrue(store.handleBack())
            assertEquals(UrjaRoute.Hub, store.currentRoute)
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun backAtARootTabGoesHomeAndBackAtHomeLeavesTheApp() = runTest {
        val store = signedInStore()
        try {
            store.selectTab(FestTab.LIVE)
            assertEquals(FestTab.LIVE, store.selectedTab)
            assertTrue(store.canGoBack)

            assertTrue(store.handleBack())
            assertEquals(listOf<UrjaRoute>(UrjaRoute.Hub), store.backStack)
            assertEquals(FestTab.HOME, store.selectedTab)

            assertFalse(store.canGoBack)
            assertFalse(store.handleBack())
            assertEquals(listOf<UrjaRoute>(UrjaRoute.Hub), store.backStack)
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun aRouteOpenedWithoutItsParentShowsAndBackReturnsHome() = runTest {
        val store = UrjaAppStore().also { it.loadInitialData() }
        val match = UrjaRoute.MatchDetail(store.firstMatchId())

        // The stack holds only the signed-out Intro route, which is not a tab.
        assertEquals(listOf<UrjaRoute>(UrjaRoute.Intro), store.backStack)
        store.navigate(match)

        assertEquals(match, store.currentRoute)
        assertEquals(listOf(UrjaRoute.Hub, match), store.backStack)
        assertTrue(store.handleBack())
        assertEquals(UrjaRoute.Hub, store.currentRoute)
    }

    @Test
    fun theSelectedTabSurvivesOpeningAndClosingADetailScreen() = runTest {
        val store = signedInStore()
        try {
            store.selectTab(FestTab.SCHEDULE)
            store.navigate(UrjaRoute.MatchDetail(store.firstMatchId()))
            assertEquals(FestTab.SCHEDULE, store.selectedTab)

            store.navigate(UrjaRoute.EraDetail(UrjaEra.VIRASAT))
            assertEquals(FestTab.SCHEDULE, store.selectedTab)

            assertTrue(store.handleBack())
            assertTrue(store.handleBack())
            assertEquals(listOf<UrjaRoute>(UrjaRoute.Schedule), store.backStack)
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun aNotificationRouteIsHeldUntilSignInThenOpensOnTopOfHome() = runTest {
        clearCachedProfile()
        val store = UrjaAppStore().also { it.loadInitialData() }
        try {
            val match = UrjaRoute.MatchDetail(store.firstMatchId())

            store.openWhenSignedIn(match)
            assertEquals(match, store.pendingRoute)
            assertEquals(UrjaRoute.Intro, store.currentRoute)

            store.signInWithDemoAccount()
            assertNull(store.pendingRoute)
            assertEquals(listOf(UrjaRoute.Hub, match), store.backStack)

            assertTrue(store.handleBack())
            assertEquals(UrjaRoute.Hub, store.currentRoute)
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun aNotificationRouteOpensAtOnceWhenAlreadySignedIn() = runTest {
        val store = signedInStore()
        try {
            store.selectTab(FestTab.REWARDS)
            val match = UrjaRoute.MatchDetail(store.firstMatchId())

            store.openWhenSignedIn(match)

            assertNull(store.pendingRoute)
            assertEquals(listOf(UrjaRoute.Rewards, match), store.backStack)
        } finally {
            clearCachedProfile()
        }
    }
}
