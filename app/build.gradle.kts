plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

// One preview key, every build.
//
// Android refuses to install a package over one signed with a different key, and an uninstall takes
// the khatma progress, the adhkar counters and the deeds with it - so the key the app is signed with
// has to be the same one from build to build. It is named here instead of being left to Android
// Gradle's default debug key, because that default is created wherever the runner's home happens to
// be and was never the file CI cached: every build came out with a fresh key and could not install
// over the one before it. scripts/preview-key.sh creates this file when it is missing, CI caches the
// directory it lives in, and scripts/check-signing.py fails the build when the APK's certificate is
// not the pinned one. A missing key stops the build instead of silently producing an APK that
// cannot install over the last one.
val previewKeyStore = file(
    System.getenv("PREVIEW_KEYSTORE_PATH")
        ?: "${System.getProperty("user.home")}/.ramadan-preview/ramadan-preview.jks",
)

// version.properties is the single source of the app's version. A missing or malformed file stops
// the build rather than producing an APK that lies about what it is.
val appVersion: Map<String, String> = run {
    val file = rootProject.file("version.properties")
    check(file.exists()) { "version.properties is missing; the app's version has one home" }
    file.readLines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .mapNotNull { line ->
            val index = line.indexOf('=')
            if (index <= 0) null else line.substring(0, index).trim() to line.substring(index + 1).trim()
        }
        .toMap()
        .also { values ->
            check(values["code"]?.toIntOrNull() != null) { "version.properties needs a numeric code" }
            check(!values["name"].isNullOrBlank()) { "version.properties needs a name" }
        }
}

android {
    namespace = "com.ramadanplus"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ramadanplus"
        minSdk = 24
        targetSdk = 35
        // Read from version.properties, which is the one place these numbers live. They used to be
        // typed here and were never moved: 0.6 through 0.13 all reported themselves as
        // 0.6.0-preview. scripts/check-version.py reads the built APK back and fails the build when
        // what it says disagrees with that file.
        versionCode = appVersion.getValue("code").toInt()
        versionName = appVersion.getValue("name")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resourceConfigurations += listOf("ar")

        // The payload signing key. Empty unless CI injects it from its secret store, which is why it
        // is a build value and not a file in this repository: a key in the repo is a key everyone can
        // read. With no key the FCM path still works, because Google authenticates the sender; the
        // ntfy path refuses every payload until one exists. See docs/PUSH_REGISTRATION_CONTRACT.md.
        buildConfigField(
            "String",
            "PUSH_SIGNING_SECRET",
            "\"" + (System.getenv("RAMADAN_PUSH_SIGNING_SECRET") ?: "") + "\"",
        )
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
            applicationIdSuffix = ""
            // No "-debug" suffix: this debug build is the preview a person installs, and the version
            // it reports about itself has to be the version on the release link. The suffix made the
            // APK say 0.14-debug while the file said 0.14, which is the same class of lie as 0.13
            // calling itself 0.6.0-preview.
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:design"))
    implementation(project(":core:quran"))
    implementation(project(":core:points"))
    implementation(project(":core:prayer"))
    implementation(project(":core:recitation"))
    implementation(project(":core:selfheal"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    // Google sign-in through Credential Manager: the prompt, the account picker and the ID token.
    // The client IDs these call with are public by design; the client secret is not in the app.
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    // FCM: the only channel that reliably wakes this app while it is closed. The project is
    // ramadan-plus-c79d6 on his own account; the BoM keeps the SDK versions compatible, and the
    // service-account key that sends never comes near this app.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    // The polling channel: the app asks the server every fifteen minutes, which is the platform's
    // floor for periodic work and the ceiling promised to the person.
    implementation(libs.androidx.work)

    // Pictures that come from the server, decoded and cached. One library, Apache 2.0: it draws the
    // peer's avatar in a chat row, and the initials badge underneath stays the fallback when there
    // is no picture or it cannot be fetched.
    implementation(libs.coil.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    // The shell's own menu and header need glyphs the core set does not carry (reply, forward,
    // copy, pin, video). R8 strips the unused ones from a release build.
    implementation(libs.compose.material.icons.extended)
    // §37: the QR scanner. CameraX for the preview and the frame, zxing core to read a code out of
    // it - a pure-Java decoder, so the scanner does not depend on Play Services being installed.
    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.zxing.core)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    // A view model's work runs on viewModelScope, which needs a main dispatcher in a JVM test.
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
