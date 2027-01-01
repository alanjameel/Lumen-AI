import groovy.json.JsonSlurper

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Apply google-services plugin automatically when google-services.json is present
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.lumenchat.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.lumenchat.app"
        minSdk = 26
        targetSdk = 35
        versionCode = (project.findProperty("appVersionCode") as String?)?.toIntOrNull() ?: 1
        versionName = (project.findProperty("appVersionName") as String?)?.takeIf { it.isNotBlank() } ?: "1.0.0"

        // Published server address, so chat works without typing it in Settings
        val defaultServerUrl = (project.findProperty("defaultServerUrl") as String?)
            .orEmpty().trim().trimEnd('/')
        require(defaultServerUrl.isEmpty() || Regex("https://[A-Za-z0-9.-]+").matches(defaultServerUrl)) {
            "LUMEN_SERVER_URL must look like https://your-app.run.app"
        }
        buildConfigField("String", "DEFAULT_SERVER_URL", "\"$defaultServerUrl\"")

        // The website's public Firebase settings, for Google sign-in and saved chats
        val firebaseConfig = rootProject.file("../firebase-applet-config.json")
            .takeIf { it.exists() }
            ?.let { JsonSlurper().parse(it) as Map<*, *> }
            .orEmpty()
        mapOf(
            "FIREBASE_PROJECT_ID" to "projectId",
            "FIREBASE_APP_ID" to "appId",
            "FIREBASE_API_KEY" to "apiKey",
            "FIRESTORE_DATABASE_ID" to "firestoreDatabaseId",
            "GOOGLE_CLIENT_ID" to "oAuthClientId"
        ).forEach { (field, key) ->
            val value = (firebaseConfig[key] as? String).orEmpty()
            require(Regex("[A-Za-z0-9_.:-]*").matches(value)) { "Unexpected $key in firebase-applet-config.json" }
            buildConfigField("String", field, "\"$value\"")
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        getByName("debug") {
            val projectDebugKeystore = file("debug.keystore")
            if (projectDebugKeystore.exists()) {
                storeFile = projectDebugKeystore
                storeType = "PKCS12"
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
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
        buildConfig = true
    }
}

dependencies {
    // Core & Lifecycle
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.10.1")

    // Jetpack Compose + Material 3
    val composeBom = platform("androidx.compose:compose-bom:2025.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Firebase BoM: AI Logic (Gemini), App Check, Firestore, Auth
    val firebaseBom = platform("com.google.firebase:firebase-bom:34.7.0")
    implementation(firebaseBom)
    implementation("com.google.firebase:firebase-ai")
    implementation("com.google.firebase:firebase-appcheck")
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-auth")

    // Google sign-in
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    // Room Local Persistence (Offline-first chat history)
    val roomVersion = "2.7.0"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // DataStore Preferences (Settings)
    implementation("androidx.datastore:datastore-preferences:1.1.4")

    // Real background blur for the glass surfaces
    implementation("dev.chrisbanes.haze:haze:1.6.5")

    // Coil Image Loading
    implementation("io.coil-kt.coil3:coil-compose:3.1.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.1")
}
