package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.FirebaseEmulators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Release builds never point at the Firebase emulators (#93). Runs for each build type
 * (`testDebugUnitTest`, `testReleaseUnitTest`) against that type's BuildConfig.
 */
class ReleaseBackendTest {
    @Test
    fun releaseBuildHasNoEmulatorHost() {
        if (BuildConfig.DEBUG) return
        assertEquals("", BuildConfig.FIREBASE_EMULATOR_HOST)
        assertNull(FirebaseEmulators.hostFor(BuildConfig.DEBUG, BuildConfig.FIREBASE_EMULATOR_HOST))
    }
}
