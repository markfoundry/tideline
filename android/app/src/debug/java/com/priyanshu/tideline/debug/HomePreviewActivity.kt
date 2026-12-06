package com.priyanshu.tideline.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.asImageBitmap
import com.priyanshu.tideline.WidgetStyle
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlaybackState
import com.priyanshu.tideline.ui.HeroState
import com.priyanshu.tideline.ui.SettingsActions
import com.priyanshu.tideline.ui.SettingsScreen
import com.priyanshu.tideline.ui.SettingsState
import com.priyanshu.tideline.ui.TidelineTheme
import com.priyanshu.tideline.ui.UpdateUiState
import com.priyanshu.tideline.update.CheckUi
import com.priyanshu.tideline.update.DownloadUi
import com.priyanshu.tideline.update.UpdateStatus
import kotlinx.coroutines.flow.first

/**
 * Debug only. The real home screen with made-up state, one scenario per launch, for screenshots:
 *   adb shell am start -n com.markfoundry.tideline/com.priyanshu.tideline.debug.HomePreviewActivity --es scenario playing [--ef scroll 1.0]
 * Scenarios: setup-needed, setup-partial, idle, idle-any, playing, paused, playing-no-lyrics, playing-any,
 * playing-long, playing-pale, floating-on, update-available, preparing, downloading, downloading-unknown, verifying,
 * ready, ready-needs-permission, failed, check-checking, check-up-to-date, check-failed.
 * Extras: --ef scroll 0..1 (fraction of the page), --ez restrictedHelp false (as below Android 13),
 * --ez canPin false (launcher cannot pin), --es style CLEAN.
 */
class HomePreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val scenario = intent.getStringExtra("scenario") ?: "playing"
        val scrollTo = intent.getFloatExtra("scroll", 0f)
        val state = scenarioState(
            scenario,
            restrictedHelp = intent.getBooleanExtra("restrictedHelp", true),
            canPin = intent.getBooleanExtra("canPin", true),
            style = intent.getStringExtra("style")?.let(WidgetStyle::valueOf) ?: WidgetStyle.ART,
        )
        Log.i("Tideline", "HomePreviewActivity.onCreate: scenario=$scenario scroll=$scrollTo")
        setContent {
            TidelineTheme {
                val scroll = rememberScrollState()
                if (scrollTo > 0f) {
                    LaunchedEffect(Unit) {
                        val max = snapshotFlow { scroll.maxValue }.first { it in 1 until Int.MAX_VALUE }
                        scroll.scrollTo((max * scrollTo.coerceAtMost(1f)).toInt())
                    }
                }
                SettingsScreen(state, NO_ACTIONS, scroll)
            }
        }
    }

    private fun scenarioState(scenario: String, restrictedHelp: Boolean, canPin: Boolean, style: WidgetStyle): SettingsState {
        val update = UpdateStatus.Available("0.2.0", "https://example.invalid/notes", "https://example.invalid/app.apk", "tideline-0.2.0.apk", null)
        val download = when (scenario) {
            "preparing" -> DownloadUi.Preparing
            "downloading" -> DownloadUi.Downloading(42)
            "downloading-unknown" -> DownloadUi.Downloading(-1)
            "verifying" -> DownloadUi.Verifying
            "ready" -> DownloadUi.Ready(needsInstallPermission = false)
            "ready-needs-permission" -> DownloadUi.Ready(needsInstallPermission = true)
            "failed" -> DownloadUi.Failed("The download did not finish. The release page is open in your browser.")
            else -> DownloadUi.None
        }
        val updateScenarios = setOf("update-available", "preparing", "downloading", "downloading-unknown", "verifying", "ready", "ready-needs-permission", "failed")
        val check = when (scenario) {
            "check-checking" -> CheckUi.CHECKING
            "check-up-to-date" -> CheckUi.UP_TO_DATE
            "check-failed" -> CheckUi.FAILED
            else -> CheckUi.IDLE
        }
        val access = scenario != "setup-needed"
        val lyricsOn = scenario != "playing-no-lyrics"
        val anyPlayer = scenario.endsWith("-any")
        val pale = scenario == "playing-pale"
        // setup-needed keeps a stored track on purpose: without access it must not show.
        val track = when {
            scenario.startsWith("idle") -> null
            scenario == "playing-long" -> fakeTrack().copy(
                title = "A Much Longer Song Title That Keeps Going Past the Edge (Extended Night Mix)",
                artist = "Halcyon Static, The Low Orbit Choir and Friends",
            )
            scenario == "paused" -> fakeTrack().copy(state = PlaybackState.PAUSED)
            anyPlayer -> fakeTrack().copy(source = "YouTube Music", sourcePackage = "com.google.android.apps.youtube.music")
            else -> fakeTrack()
        }
        val lyric = when (scenario) {
            "playing-long" -> "And all our small hours start to pass, like boats along the bay that never reach the shore"
            else -> "Hold the signal, hold it slow"
        }
        val art = coverArt(pale)
        return SettingsState(
            accessGranted = access,
            anyPlayer = anyPlayer,
            lyrics = lyricsOn,
            floating = scenario == "floating-on",
            style = style,
            showRestrictedHelp = restrictedHelp,
            canPinWidget = canPin,
            updates = UpdateUiState("0.1.0", autoCheck = true, check = check, available = update.takeIf { scenario in updateScenarios }, download = download),
            hero = HeroState(
                track = track, art = art.asImageBitmap(), backdrop = blurred(art).asImageBitmap(), hasLyrics = lyricsOn,
                lyric = { if (lyricsOn) lyric else null }, progress = { 0.38f },
            ),
            canOpenSpotify = true,
            widgetAdded = scenario != "setup-needed" && scenario != "setup-partial",
        )
    }

    private fun fakeTrack() = NowPlaying(
        trackId = "preview", title = "Slow Tide Signal", artist = "Halcyon Static", album = "Low Orbit Summer",
        durationMs = 228_000, positionMs = 86_000, positionAtMs = System.currentTimeMillis(), state = PlaybackState.PLAYING,
        source = "Spotify", sourcePackage = "com.spotify.music", artVersion = 1,
    )

    /** The fake player's cover, or a near-white one to check text contrast on a pale backdrop. */
    private fun coverArt(pale: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (pale) {
            canvas.drawColor(0xFFF4F1EA.toInt())
            paint.color = 0xFFE7DCC8.toInt()
            canvas.drawCircle(256f, 256f, 150f, paint)
            return bitmap
        }
        paint.shader = LinearGradient(0f, 0f, 512f, 512f, intArrayOf(0xFFFF7E5F.toInt(), 0xFFD6408F.toInt(), 0xFF3D2A86.toInt()), null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, 512f, 512f, paint)
        paint.shader = null
        paint.color = 0xFFFFD98A.toInt()
        canvas.drawCircle(350f, 160f, 60f, paint)
        paint.color = 0xFF140F36.toInt()
        canvas.drawOval(-120f, 360f, 640f, 760f, paint)
        return bitmap
    }

    /** A stand-in for the real pre-blurred backdrop: shrink hard, then scale up in steps so it comes out smooth. */
    private fun blurred(source: Bitmap): Bitmap {
        var image = Bitmap.createScaledBitmap(source, 8, 8, true)
        while (image.width < 256) image = Bitmap.createScaledBitmap(image, image.width * 2, image.height * 2, true)
        return image
    }

    private companion object {
        val NO_ACTIONS = SettingsActions(
            onOpenAccess = {}, onOpenAppInfo = {}, onOpenBattery = {}, onAnyPlayer = {}, onLyrics = {}, onFloating = {},
            onStyle = {}, onAddWidget = {}, onOpenLyrics = {}, onAutoCheckUpdates = {}, onCheckUpdates = {},
            onDownloadUpdate = {}, onInstallUpdate = {}, onOpenReleasePage = {}, onPlayPause = {}, onNext = {},
            onPrevious = {}, onOpenSpotify = {},
        )
    }
}
