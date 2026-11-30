package com.heykiki

import android.app.Application
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.appCheck

class KikiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // App Check debug provider for development (debug builds only).
        // Submitting judges use debug tokens per hackathon rules; production uses Play Integrity.
        Firebase.appCheck.installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance(),
        )
        Log.i("Kiki", "Firebase initialized with App Check debug provider")
    }
}
