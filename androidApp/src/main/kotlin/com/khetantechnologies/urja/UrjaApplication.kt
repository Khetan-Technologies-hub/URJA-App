package com.khetantechnologies.urja

import android.app.Application
import com.khetantechnologies.urja.data.FirebaseEmulators

/**
 * Process start-up. Points Firebase at the local emulators before anything uses it, in debug
 * builds that set `urja.emulatorHost` (#93). Release builds always use the real backend.
 */
class UrjaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseEmulators.connect(
            isDebugBuild = BuildConfig.DEBUG,
            configuredHost = BuildConfig.FIREBASE_EMULATOR_HOST,
        )
    }
}
