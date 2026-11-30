package com.heykiki

import android.app.Application
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class KikiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Debug builds print a token to logcat that you register in the console.
        // Release builds must never ship that: a debug token is unique per install,
        // so real users would be rejected the moment App Check enforcement is on.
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
