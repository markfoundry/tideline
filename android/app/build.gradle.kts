import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Version: the defaults below are the checked-in values. The release workflow passes the tag's version:
//   ./gradlew assembleDirectRelease -PversionName=1.2.3 -PversionCode=10203   (see scripts/release-version.sh)
val appVersionName = (findProperty("versionName") as String?)?.takeIf { it.isNotBlank() } ?: "0.1.0"
val appVersionCode = (findProperty("versionCode") as String?)?.takeIf { it.isNotBlank() }?.toInt() ?: 1

// Release signing key (the Play upload key, or the GitHub release key), read from the first place that has a value:
// a Gradle property (-P), an environment variable, or android/keystore.properties (git-ignored; see
// keystore.properties.example). The four names are the same everywhere. With all four set, the release build is signed
// with that key. Without them it falls back to the debug key, like a local build always did, and says so loudly.
// -PrequireReleaseSigning (used by the release workflow) makes a missing value an error instead, so a release can
// never fall back to the debug key.
val keystoreFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply { if (keystoreFile.isFile) keystoreFile.inputStream().use(::load) }

fun signingValue(name: String): String? =
    ((findProperty(name) as String?) ?: System.getenv(name) ?: keystoreProperties.getProperty(name))?.takeIf { it.isNotBlank() }

val releaseKeyNames = listOf("TIDELINE_KEYSTORE_FILE", "TIDELINE_KEYSTORE_PASSWORD", "TIDELINE_KEY_ALIAS", "TIDELINE_KEY_PASSWORD")
val releaseKey = releaseKeyNames.associateWith(::signingValue)
val hasReleaseKey = releaseKey.values.all { it != null }
if (hasProperty("requireReleaseSigning") && !hasReleaseKey) {
    val missing = releaseKey.filterValues { it == null }.keys
    throw GradleException("Release signing is required but these are not set: $missing")
}

// A release APK or bundle signed with the debug key installs on your own phone but Google Play rejects it, and nobody
// can update from it to a properly signed build. Say so every time it happens.
gradle.taskGraph.whenReady {
    val releaseOutputs = allTasks.filter { it.path.matches(Regex(":app:(assemble|bundle)\\w*Release")) }
    if (!hasReleaseKey && releaseOutputs.isNotEmpty()) {
        val missing = releaseKey.filterValues { it == null }.keys.joinToString()
        logger.warn(
            """
            |
            |*********************************************************************************
            |WARNING: this release build (${releaseOutputs.joinToString { it.name }}) is signed with the DEBUG key.
            |No release key was found (missing: $missing).
            |Google Play rejects a build signed this way, and a phone that installed it cannot update to a
            |properly signed one. Put the upload key in android/keystore.properties or set the
            |TIDELINE_KEYSTORE_FILE, TIDELINE_KEYSTORE_PASSWORD, TIDELINE_KEY_ALIAS and TIDELINE_KEY_PASSWORD
            |environment variables. See docs/play/RELEASING.md.
            |*********************************************************************************
            |
            """.trimMargin()
        )
    }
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
                storeFile = rootProject.file(releaseKey.getValue("TIDELINE_KEYSTORE_FILE")!!)
                storePassword = releaseKey.getValue("TIDELINE_KEYSTORE_PASSWORD")
                keyAlias = releaseKey.getValue("TIDELINE_KEY_ALIAS")
                keyPassword = releaseKey.getValue("TIDELINE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // The release key when configured above, else the debug key so a local build still installs (with a warning). Never commit a keystore.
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

// Some unit tests read files that are not on their classpath (the words in strings.xml, the backup rules, the
// manifest, the asset name in the release workflow). Declared as inputs so a change to either reruns the tests instead of reusing an old result.
tasks.withType<Test>().configureEach {
    inputs.files(rootProject.file("../.github/workflows/release.yml"), fileTree("src") { include("**/res/values/*.xml", "**/res/xml/*.xml", "**/AndroidManifest.xml") })
        .withPropertyName("filesReadByTests")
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
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
