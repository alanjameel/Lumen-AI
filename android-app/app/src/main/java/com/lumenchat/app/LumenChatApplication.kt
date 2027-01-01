package com.lumenchat.app

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.lumenchat.app.data.remote.CloudApp

class LumenChatApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val initialized = FirebaseApp.initializeApp(this)
        if (initialized == null && FirebaseApp.getApps(this).isEmpty()) {
            // Normal builds: use the same Firebase project as the website
            CloudApp.initialize(this)
            return
        }

        // Protect Firebase AI Logic & Firestore calls with Firebase App Check
        if (BuildConfig.DEBUG) {
            try {
                val debugFactoryClass = Class.forName(
                    "com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory"
                )
                val getInstance = debugFactoryClass.getMethod("getInstance")
                val factory =
                    getInstance.invoke(null) as com.google.firebase.appcheck.AppCheckProviderFactory
                Firebase.appCheck.installAppCheckProviderFactory(factory)
            } catch (_: Exception) {
                Firebase.appCheck.installAppCheckProviderFactory(
                    PlayIntegrityAppCheckProviderFactory.getInstance()
                )
            }
        } else {
            Firebase.appCheck.installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance()
            )
        }
    }
}
