plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// The wrapper is signed with the same key as the app, for the same reason: Android refuses to
// install a package over one signed with a different key, and a key that changes between builds
// means the person has to uninstall - which takes their progress with it. The key file, its cache
// in CI and the pinned certificate are the ones app/build.gradle.kts already uses.
val previewKeyStore = file(
    System.getenv("PREVIEW_KEYSTORE_PATH")
        ?: "${System.getProperty("user.home")}/.ramadan-preview/ramadan-preview.jks",
)

android {
    namespace = "com.ramadanplus.web"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ramadanplus.web"
        minSdk = 24
        targetSdk = 35
        versionCode = 15
        versionName = "1.7.0-widgets"

        // The chat section (the «شات» door in the wrapper and the friends/chat screens behind it) is
        // one switch. Ahmed asked for it to go, so it is off: the door is not drawn and the screens
        // close themselves. Nothing is deleted - the whole section is still here, behind this line.
        buildConfigField("boolean", "CHAT_ENABLED", "false")
    }

    signingConfigs {
        create("preview") {
            storeFile = previewKeyStore
            storePassword = System.getenv("PREVIEW_KEYSTORE_PASS") ?: "ramadanpreview"
            keyAlias = System.getenv("PREVIEW_KEY_ALIAS") ?: "ramadan-preview"
            keyPassword = System.getenv("PREVIEW_KEYSTORE_PASS") ?: "ramadanpreview"
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("preview")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("preview")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // The prayer times, and only them: the same calculator the app uses, so the adhan the wrapper
    // rings is the timetable this product already trusts rather than a second implementation of it.
    implementation(project(":core:prayer"))
}
