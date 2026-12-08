import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    id("com.google.gms.google-services")
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}
dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-messaging")
}

// Debug builds can point at the local Firebase emulators (#93). Opt in per machine with
// `urja.emulatorHost=10.0.2.2` (Android emulator) or your computer's LAN IP (a phone) in
// local.properties. Release builds never read it: their host is always empty.
val emulatorHost: String = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}.getProperty("urja.emulatorHost", "").trim()
require(emulatorHost.all { it.isLetterOrDigit() || it == '.' || it == '-' || it == ':' }) {
    "urja.emulatorHost must be a host name or IP address, not \"$emulatorHost\"."
}

android {
    namespace = "com.khetantechnologies.urja"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.khetantechnologies.urja"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        debug {
            buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"$emulatorHost\"")
        }
        release {
            // Never the emulators in a release build, whatever local.properties says.
            buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"\"")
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// A release build must never point at the Firebase emulators (#93). Reads the generated release
// BuildConfig, so it catches any change to the release field above; CI runs it on every push.
val verifyReleaseBackend by tasks.registering {
    group = "verification"
    description = "Fails if the release BuildConfig carries a Firebase emulator host."
    dependsOn("generateReleaseBuildConfig")
    val releaseBuildConfig = layout.buildDirectory.file(
        "generated/source/buildConfig/release/com/khetantechnologies/urja/BuildConfig.java",
    )
    inputs.file(releaseBuildConfig)
    doLast {
        val source = releaseBuildConfig.get().asFile.readText()
        val field = Regex("""FIREBASE_EMULATOR_HOST\s*=\s*"([^"]*)"""").find(source)
            ?: throw GradleException("Release BuildConfig has no FIREBASE_EMULATOR_HOST field.")
        if (field.groupValues[1].isNotEmpty()) {
            throw GradleException(
                "Release BuildConfig points at the Firebase emulators (${field.groupValues[1]}). " +
                    "Release builds must use the real backend.",
            )
        }
    }
}
tasks.named("check") { dependsOn(verifyReleaseBackend) }
