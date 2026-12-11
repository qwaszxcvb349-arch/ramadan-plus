plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

// No Android imports in this module on purpose: the whole self-heal layer is plain Kotlin, so the
// unit tests run on the JVM in seconds and every decision the layer takes is testable without a
// device. The Android side (notification channels, the crash handler) lives in :app and reaches
// this module through the interfaces it declares here.
android {
    namespace = "com.ramadanplus.core.selfheal"
    compileSdk = 35
    defaultConfig { minSdk = 24 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    testImplementation(libs.junit)
}
