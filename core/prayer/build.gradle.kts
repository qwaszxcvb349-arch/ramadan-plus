import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.ramadanplus.core.prayer"
    compileSdk = 35
    defaultConfig { minSdk = 24 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    api(libs.adhan)
    testImplementation(libs.junit)
}

/**
 * A failing check has to say what it saw.
 *
 * Gradle's default prints one line with the file and the line number, which on a timing check is
 * useless: the whole question is which of the numbers moved. Full messages and the tests' own output
 * go to the log, so the next failure answers itself.
 */
tasks.withType<Test>().configureEach {
    testLogging {
        exceptionFormat = TestExceptionFormat.FULL
        showStandardStreams = true
    }
}
