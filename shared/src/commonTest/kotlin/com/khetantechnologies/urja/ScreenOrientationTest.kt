package com.khetantechnologies.urja

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** #121: phones stay in portrait, tablets turn freely, and the full-screen stream is landscape. */
class ScreenOrientationTest {

    @Test
    fun phonesStayInPortrait() {
        assertEquals(ScreenOrientation.Portrait, screenOrientationFor(isPhone = true, fullScreenStream = false))
    }

    @Test
    fun tabletsTurnFreely() {
        assertEquals(ScreenOrientation.Unlocked, screenOrientationFor(isPhone = false, fullScreenStream = false))
    }

    @Test
    fun theFullScreenStreamIsLandscapeOnEveryDevice() {
        assertEquals(ScreenOrientation.Landscape, screenOrientationFor(isPhone = true, fullScreenStream = true))
        assertEquals(ScreenOrientation.Landscape, screenOrientationFor(isPhone = false, fullScreenStream = true))
    }

    @Test
    fun aPhoneIsUnder600dpAtItsSmallestWidth() {
        assertTrue(isPhoneSize(360))
        assertTrue(isPhoneSize(599))
        assertFalse(isPhoneSize(600))
        // The Lenovo TB336ZU tablet (#120).
        assertFalse(isPhoneSize(800))
    }
}
