plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.ramadanplus.core.quran"
    compileSdk = 35
    defaultConfig { minSdk = 24 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    androidResources { noCompress += "txt" }
}

dependencies {
    testImplementation(libs.junit)
    // Unit tests run against the real org.json, not the Android stub that throws.
    testImplementation(libs.org.json)
}
