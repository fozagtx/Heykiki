package com.heykiki

import android.app.Application
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * App Check.
 *
 * Debug builds print a token to logcat that you register in the console.
 * Release builds use Play Integrity, which needs the signing fingerprints
 * registered and a Play-certified device.
 *
 * Note: enforcement is a project setting. If it is on and the device cannot
 * produce a valid token (uncertified phone, outdated Play Store on an emulator),
 * every AI call is rejected with "App Check token is invalid" no matter what the
 * app does here.
 */
class KikiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Firebase.appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance(),
            )
            Log.i("Kiki", "Firebase App Check: debug provider")
        } else {
            Firebase.appCheck.installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance(),
            )
            Log.i("Kiki", "Firebase App Check: Play Integrity")
        }
    }
}
