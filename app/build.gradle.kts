import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.bd2germany.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bd2germany.app"
        minSdk = 26
        targetSdk = 35
        // GitHub raises both automatically for every release (.github/workflows/release-apk.yml).
        // Change versionName yourself only for a bigger jump, e.g. 0.6.0; never lower either one.
        versionCode = 11
        versionName = "0.6.0"
        vectorDrawables { useSupportLibrary = true }
    }

    // In-app updates only install over the old app if every APK is signed with the same key.
    // Put your keystore details in keystore.properties (never commit it); see README.
    val keystoreFile = rootProject.file("keystore.properties")
    val releaseSigning = if (keystoreFile.exists()) {
        val p = Properties().apply { keystoreFile.inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile = rootProject.file(p.getProperty("storeFile"))
            storePassword = p.getProperty("storePassword")
            keyAlias = p.getProperty("keyAlias")
            keyPassword = p.getProperty("keyPassword")
        }
    } else {
        null
    }

    buildTypes {
        release {
            if (releaseSigning != null) signingConfig = releaseSigning
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        // Android's own classes, such as Log, do nothing in unit tests instead of failing.
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)

    // On-device translation and text recognition (free, offline after first download)
    implementation(libs.mlkit.translate)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.kotlinx.coroutines.play.services)

    // Camera for "point and translate"
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // Map of Germany with OpenStreetMap tiles (free, no API key)
    implementation(libs.osmdroid.android)

    // Accounts and sync, in the same Firebase project as the website (data/account/FirebaseSetup.kt)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play)
    implementation(libs.googleid)
    // Firebase replaces the small ListenableFuture library with an empty one, but CameraX needs the class to compile.
    implementation(libs.guava)

    testImplementation(libs.junit)
    // Real org.json for unit tests (Android's copy only exists on a phone)
    testImplementation(libs.json)
    debugImplementation(libs.androidx.ui.tooling)
}
