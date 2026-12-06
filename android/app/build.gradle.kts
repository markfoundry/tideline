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

// Release signing: each flavour has its own key, under its own names, so one can never be used for the other.
//   direct (the GitHub APK): the GitHub release key, in TIDELINE_KEYSTORE_FILE, TIDELINE_KEYSTORE_PASSWORD,
//                            TIDELINE_KEY_ALIAS and TIDELINE_KEY_PASSWORD (the names the release workflow sets)
//   play (Google Play):      the Play upload key, in the same four names with TIDELINE_PLAY_ in place of TIDELINE_
// Each value is read from the first place that has it: a Gradle property (-P), an environment variable, or
// android/keystore.properties (git-ignored; see keystore.properties.example). A flavour with all four values is
// signed with that key. Without them its release build falls back to the debug key, like a local build always did,
// and says so loudly. -PrequireReleaseSigning (used by the release workflow) makes that an error instead, so a
// release can never fall back to the debug key. Every release build logs which key and alias signed it.
val keystoreFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply { if (keystoreFile.isFile) keystoreFile.inputStream().use(::load) }

fun signingValue(name: String): String? =
    ((findProperty(name) as String?) ?: System.getenv(name) ?: keystoreProperties.getProperty(name))?.takeIf { it.isNotBlank() }

val releaseKeyNames = listOf("TIDELINE_KEYSTORE_FILE", "TIDELINE_KEYSTORE_PASSWORD", "TIDELINE_KEY_ALIAS", "TIDELINE_KEY_PASSWORD")

/** The key of one flavour. [values] is keyed by the four base names, whatever prefix the flavour reads them under. */
class FlavourKey(val flavour: String, val label: String, val names: List<String>, val values: Map<String, String?>) {
    val complete: Boolean get() = values.values.all { it != null }
    val missing: List<String> get() = names.zip(values.values).filter { it.second == null }.map { it.first }
    val alias: String? get() = values["TIDELINE_KEY_ALIAS"]
    val configName: String get() = "${flavour}Release"
}

fun flavourKey(flavour: String, label: String, prefix: String): FlavourKey {
    val names = releaseKeyNames.map { it.replaceFirst("TIDELINE_", prefix) }
    return FlavourKey(flavour, label, names, releaseKeyNames.zip(names).associate { (base, name) -> base to signingValue(name) })
}

val flavourKeys = listOf(
    flavourKey("direct", "the GitHub release key", "TIDELINE_"),
    flavourKey("play", "the Google Play upload key", "TIDELINE_PLAY_"),
)

// A release APK or bundle signed with the debug key installs on your own phone but Google Play rejects it, and nobody
// can update from it to a properly signed build. Say which key signed each release build, every time.
gradle.taskGraph.whenReady {
    for (key in flavourKeys) {
        val outputs = allTasks.filter { it.path.matches(Regex(":app:(assemble|bundle|package)${key.flavour.replaceFirstChar(Char::uppercase)}Release")) }
        if (outputs.isEmpty()) continue
        val built = outputs.joinToString { it.name }
        if (key.complete) {
            logger.lifecycle("Signing: $built with ${key.label} (alias '${key.alias}', from ${key.names.first()} and the three names beside it).")
            continue
        }
        if (hasProperty("requireReleaseSigning")) {
            throw GradleException("Release signing is required for the ${key.flavour} build but these are not set: ${key.missing}")
        }
        logger.warn(
            """
            |
            |*********************************************************************************
            |WARNING: this release build ($built) is signed with the DEBUG key.
            |${key.label.replaceFirstChar(Char::uppercase)} was not found (missing: ${key.missing.joinToString()}).
            |Google Play rejects a build signed this way, and a phone that installed it cannot update to a
            |properly signed one. Put the key in android/keystore.properties or set the four names above as
            |environment variables. The play and direct builds use different names on purpose.
            |See docs/RELEASING.md (direct) and docs/play/RELEASING.md (play).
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
    signingConfigs {
        for (key in flavourKeys.filter { it.complete }) {
            val releaseKey = key.values
            create(key.configName) {
                storeFile = rootProject.file(releaseKey.getValue("TIDELINE_KEYSTORE_FILE")!!)
                storePassword = releaseKey.getValue("TIDELINE_KEYSTORE_PASSWORD")
                keyAlias = releaseKey.getValue("TIDELINE_KEY_ALIAS")
                keyPassword = releaseKey.getValue("TIDELINE_KEY_PASSWORD")
            }
        }
    }

    // Each flavour signs its release build with its own key when it is configured above, else with the debug key so
    // a local build still installs (with a warning). Never commit a keystore.
    productFlavors {
        for (key in flavourKeys) {
            create(key.flavour) {
                dimension = "channel"
                signingConfig = signingConfigs.getByName(if (key.complete) key.configName else "debug")
            }
        }
    }

    buildTypes {
        release {
            // No signing config here: the flavour's own (above) is used. One set here would win over both flavours.
            signingConfig = null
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
