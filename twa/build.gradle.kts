plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// The Trusted Web Activity build of the same page.
//
// It shares the wrapper's applicationId on purpose: it is the same app, done the better way, and an
// APK with the same id and the same signing key installs straight over the wrapper with nothing to
// uninstall. The version code is higher for exactly that reason.
val previewKeyStore = file(
    System.getenv("PREVIEW_KEYSTORE_PATH")
        ?: "${System.getProperty("user.home")}/.ramadan-preview/ramadan-preview.jks",
)

android {
    namespace = "com.ramadanplus.twa"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ramadanplus.web"
        minSdk = 24
        targetSdk = 35
        versionCode = 29
        versionName = "1.1.0-twa"
    }

    signingConfigs {
        create("preview") {
            storeFile = previewKeyStore
            storePassword = System.getenv("PREVIEW_KEYSTORE_PASS") ?: "ramadanpreview"
            keyAlias = System.getenv("PREVIEW_KEY_ALIAS") ?: "ramadan-preview"
            keyPassword = System.getenv("PREVIEW_KEYSTORE_PASS") ?: "ramadanpreview"
        }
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
    // The only dependency in either build: Custom Tabs, which is what a Trusted Web Activity is.
    implementation("androidx.browser:browser:1.8.0")
}
