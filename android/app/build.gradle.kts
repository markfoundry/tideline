import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Version: the defaults below are the checked-in values. The release workflow passes the tag's version:
//   ./gradlew assembleRelease -PversionName=1.2.3 -PversionCode=10203   (see scripts/release-version.sh)
val appVersionName = (findProperty("versionName") as String?)?.takeIf { it.isNotBlank() } ?: "0.1.0"
val appVersionCode = (findProperty("versionCode") as String?)?.takeIf { it.isNotBlank() }?.toInt() ?: 1

// Optional release key, from Gradle properties or environment variables. With all four set, the release build is
// signed with it. Without them it keeps using the debug key, like a local build always did. -PrequireReleaseSigning
// (used by the release workflow) makes a missing value an error, so a release can never fall back to the debug key.
fun signingValue(name: String): String? =
    ((findProperty(name) as String?) ?: System.getenv(name))?.takeIf { it.isNotBlank() }

val releaseKeyNames = listOf("TIDELINE_KEYSTORE_FILE", "TIDELINE_KEYSTORE_PASSWORD", "TIDELINE_KEY_ALIAS", "TIDELINE_KEY_PASSWORD")
val releaseKey = releaseKeyNames.associateWith(::signingValue)
val hasReleaseKey = releaseKey.values.all { it != null }
if (hasProperty("requireReleaseSigning") && !hasReleaseKey) {
    val missing = releaseKey.filterValues { it == null }.keys
    throw GradleException("Release signing is required but these are not set: $missing")
}

android {
    namespace = "com.priyanshu.tideline"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.markfoundry.tideline"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
    }

    // direct: the GitHub release APK and sideloading, with the in-app updater. play: the Google Play build, which
    // must not update itself or ask to install packages (Play does the updating). Both keep one application id.
    flavorDimensions += "channel"
    productFlavors {
        create("direct") { dimension = "channel" }
        create("play") { dimension = "channel" }
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = file(releaseKey.getValue("TIDELINE_KEYSTORE_FILE")!!)
                storePassword = releaseKey.getValue("TIDELINE_KEYSTORE_PASSWORD")
                keyAlias = releaseKey.getValue("TIDELINE_KEY_ALIAS")
                keyPassword = releaseKey.getValue("TIDELINE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // The release key when configured above, else the debug key so a local build still installs. Never commit a keystore.
            signingConfig = signingConfigs.getByName(if (hasReleaseKey) "release" else "debug")
            // Not minified on purpose: R8 strips constructors that WorkManager (used by Glance) and Room create by
            // reflection, so widgets never leave the loading spinner. APK size does not matter for a sideload.
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation(platform("androidx.compose:compose-bom:2025.10.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.glance:glance-appwidget:1.2.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
