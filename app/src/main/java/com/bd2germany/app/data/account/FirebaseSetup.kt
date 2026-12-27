package com.bd2germany.app.data.account

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.memoryCacheSettings

/**
 * The Firebase project that holds accounts and synced data, shared with the website. The key and app ID belong to
 * the Android app registered there. These values are public by design: firebase/firestore.rules decides who may
 * read what. Never put a service account key here. google-services.json is not needed, because this replaces it.
 */
object FirebaseSetup {
    private const val API_KEY = "AIzaSyAPov_XMnNvr-RWKEEoSYLpPXpPz2j4RPI"
    private const val PROJECT_ID = "bd2germany"
    private const val APP_ID = "1:950024820280:android:254e9a64af990f5f96f8cd"

    /** The website's Google client, for which Google issues the sign-in token. */
    const val GOOGLE_CLIENT_ID = "950024820280-b18fmr82f1m6tfstfpbmad6let0hcvc5.apps.googleusercontent.com"

    fun start(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context, FirebaseOptions.Builder().setApiKey(API_KEY).setProjectId(PROJECT_ID).setApplicationId(APP_ID).build())
        }
    }

    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()

    /** The app keeps its own copy of everything, so Firestore needs none on disk. */
    val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance().apply { firestoreSettings = firestoreSettings { setLocalCacheSettings(memoryCacheSettings {}) } }
    }
}
