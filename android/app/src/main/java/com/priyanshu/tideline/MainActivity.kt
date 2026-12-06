package com.priyanshu.tideline

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.priyanshu.tideline.core.Consent
import com.priyanshu.tideline.core.ConsentPrompt
import com.priyanshu.tideline.data.TidelineStore
import com.priyanshu.tideline.media.ControllerPicker
import com.priyanshu.tideline.media.NotificationAccess
import com.priyanshu.tideline.media.PlayerControls
import com.priyanshu.tideline.media.TrackerHolder
import com.priyanshu.tideline.media.Transport
import com.priyanshu.tideline.ui.Disclosure
import com.priyanshu.tideline.ui.DisclosureDialog
import com.priyanshu.tideline.ui.HomeFlavor
import com.priyanshu.tideline.ui.LyricsActivity
import com.priyanshu.tideline.ui.SettingsActions
import com.priyanshu.tideline.ui.SettingsScreen
import com.priyanshu.tideline.ui.SettingsState
import com.priyanshu.tideline.ui.TidelineTheme
import com.priyanshu.tideline.ui.createHomeFlavor
import com.priyanshu.tideline.ui.rememberHeroState
import com.priyanshu.tideline.ui.startFirst
import com.priyanshu.tideline.widget.TidelineWidget
import com.priyanshu.tideline.widget.TidelineWidgetReceiver
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Home: what is playing, the setup still to do, and the settings. */
class MainActivity : ComponentActivity() {
    // Bumped in onResume so the access status is re-read after the user comes back from system settings.
    private var resumes by mutableIntStateOf(0)
    // The wall clock for the now-playing card's lyric and progress line, ticking only while the screen is visible.
    private val now = mutableLongStateOf(System.currentTimeMillis())
    private var ticker: Job? = null
    private var anyPlayer by mutableStateOf(false)
    private var lyrics by mutableStateOf(true)
    private var floating by mutableStateOf(false)
    private var awaitingOverlayPermission = false
    private var style by mutableStateOf(WidgetStyle.CARD)
    private lateinit var flavor: HomeFlavor

    // Android's own settings page for a sensitive access only opens after the user has read what it is for.
    private var disclosure by mutableStateOf<Disclosure?>(null)
    // "Not now" on the lookups prompt: do not bring it back by itself until the app is opened again.
    private var declinedLookups = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TidelineStore.init(this)
        flavor = createHomeFlavor(this)
        disclosure = savedInstanceState?.getString(DISCLOSURE)?.let { name -> Disclosure.entries.firstOrNull { it.name == name } }
        // Android may recreate the activity while its permission page is open; onResume must still know to look.
        awaitingOverlayPermission = savedInstanceState?.getBoolean(AWAITING_OVERLAY) ?: false
        declinedLookups = savedInstanceState?.getBoolean(DECLINED_LOOKUPS) ?: false
        if (savedInstanceState == null) askConsentIfSentFor(intent)
        anyPlayer = Prefs.anyPlayer(this)
        lyrics = Prefs.lyricsEnabled(this)
        floating = Prefs.floatingLyrics(this) && Settings.canDrawOverlays(this)
        style = Prefs.widgetStyle(this)
        flavor.onCreate()
        val actions = SettingsActions(
            onOpenAccess = ::openNotificationAccess,
            onOpenAppInfo = { startActivity(appInfoIntent()) },
            onOpenBattery = { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
            onAnyPlayer = { value ->
                anyPlayer = value
                Prefs.setAnyPlayer(this, value)
                TrackerHolder.tracker?.reselect()
            },
            onLyrics = { value ->
                lyrics = value
                Prefs.setLyricsEnabled(this, value)
                TrackerHolder.tracker?.onLyricsSettingChanged()
                // Switched on with access granted behind the dialog's back: nothing is looked up until this is answered.
                if (value && consentPrompt() == ConsentPrompt.LOOKUPS) disclosure = Disclosure.LOOKUPS
            },
            onFloating = ::changeFloating,
            onStyle = { value ->
                style = value
                Prefs.setWidgetStyle(this, value)
                lifecycleScope.launch { TidelineWidget.refresh(applicationContext) }
            },
            onAddWidget = ::pinWidget,
            onOpenLyrics = { startActivity(Intent(this, LyricsActivity::class.java)) },
            onPlayPause = { lifecycleScope.launch { PlayerControls.togglePlayPause(applicationContext) } },
            onNext = { Transport.next(applicationContext) },
            onPrevious = { Transport.previous(applicationContext) },
            onOpenSpotify = { spotifyIntent()?.let(::startActivity) },
        )
        setContent {
            TidelineTheme {
                val resumed = resumes // read, so a resume recomposes
                val granted = NotificationAccess.isGranted(this)
                val hero = rememberHeroState(now, lyrics)
                val canOpenSpotify = remember(resumed) { spotifyIntent() != null }
                // Re-read on resume: the launcher's pin dialog and the widget picker both return here.
                val widgetAdded = remember(resumed) { widgetIds().isNotEmpty() }
                val batteryUnrestricted = remember(resumed) {
                    getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
                }
                SettingsScreen(
                    SettingsState(
                        accessGranted = granted,
                        anyPlayer = anyPlayer,
                        lyrics = lyrics,
                        // Re-read on resume and when a dialog closes (Continue may just have accepted it).
                        lyricsWaiting = remember(resumed, disclosure, lyrics) { Consent.lyricsWaitingForConsent(lyrics, Prefs.disclosureAccepted(this)) },
                        floating = floating,
                        style = style,
                        showRestrictedHelp = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                        canPinWidget = AppWidgetManager.getInstance(this).isRequestPinAppWidgetSupported,
                        hero = hero,
                        canOpenSpotify = canOpenSpotify,
                        widgetAdded = widgetAdded,
                        batteryUnrestricted = batteryUnrestricted,
                    ),
                    actions,
                    flavor,
                )
                disclosure?.let { DisclosureDialog(it, onContinue = ::continueDisclosure, onDismiss = ::dismissDisclosure) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        flavor.onScreenChanged(true)
        ticker = lifecycleScope.launch {
            while (true) {
                now.longValue = System.currentTimeMillis()
                delay(TICK_MS)
            }
        }
    }

    override fun onStop() {
        ticker?.cancel()
        flavor.onScreenChanged(false)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        resumes += 1
        // Back from the permission screen: switch it on if the user allowed it. The floating line may also have been
        // closed from its own cross while we were away.
        if (awaitingOverlayPermission) {
            awaitingOverlayPermission = false
            if (Settings.canDrawOverlays(this)) Prefs.setFloatingLyrics(this, true)
            TrackerHolder.tracker?.syncOverlay()
        }
        floating = Prefs.floatingLyrics(this) && Settings.canDrawOverlays(this)
        // The widget's lyrics bubble may have flipped it while we were away.
        lyrics = Prefs.lyricsEnabled(this)
        // Access switched on straight from Android's settings, without the explanation: ask now, once per visit.
        // Until it is accepted nothing is looked up or downloaded.
        if (disclosure == null &&
            Consent.disclosureDue(NotificationAccess.isGranted(this), Prefs.disclosureAccepted(this), declinedLookups)
        ) {
            disclosure = Disclosure.LOOKUPS
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        askConsentIfSentFor(intent)
    }

    private fun consentPrompt(): ConsentPrompt? = Consent.prompt(NotificationAccess.isGranted(this), Prefs.disclosureAccepted(this))

    /** The widget's lyrics bubble sends the user here while the disclosure is not accepted yet. */
    private fun askConsentIfSentFor(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_ASK_CONSENT, false) != true) return
        disclosure = when (consentPrompt()) {
            ConsentPrompt.ACCESS -> Disclosure.NOTIFICATION_ACCESS
            ConsentPrompt.LOOKUPS -> Disclosure.LOOKUPS
            null -> disclosure
        }
    }

    private fun dismissDisclosure() {
        if (disclosure == Disclosure.LOOKUPS) declinedLookups = true
        disclosure = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        disclosure?.let { outState.putString(DISCLOSURE, it.name) }
        outState.putBoolean(AWAITING_OVERLAY, awaitingOverlayPermission)
        outState.putBoolean(DECLINED_LOOKUPS, declinedLookups)
    }

    /**
     * The disclosure stands in front of granting access, until it was accepted once. With access already on the row
     * opens Android's page directly: no dialog, and nothing is recorded as consent.
     */
    private fun openNotificationAccess() {
        if (Consent.accessRowOpensSettings(NotificationAccess.isGranted(this), Prefs.disclosureAccepted(this))) {
            NotificationAccess.openSettings(this)
        } else {
            disclosure = Disclosure.NOTIFICATION_ACCESS
        }
    }

    /** The user read the disclosure and chose Continue. */
    private fun continueDisclosure() {
        val shown = disclosure ?: return
        disclosure = null
        when (shown) {
            // It promised "the next screen": Android's page always opens.
            Disclosure.NOTIFICATION_ACCESS -> {
                Prefs.setDisclosureAccepted(this, true)
                // The widget's lyrics bubble goes back to being a switch.
                lifecycleScope.launch { TidelineWidget.refresh(applicationContext) }
                NotificationAccess.openSettings(this)
            }
            // Access is already on: lookups may start now, for the song that is playing.
            Disclosure.LOOKUPS -> {
                Prefs.setDisclosureAccepted(this, true)
                TrackerHolder.tracker?.onLyricsSettingChanged()
                lifecycleScope.launch { TidelineWidget.refresh(applicationContext) }
            }
            Disclosure.OVERLAY -> {
                // Tideline's own page, else the list of all apps. Some phones have neither.
                val pages = listOf(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", packageName, null)),
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
                )
                if (startFirst(pages, ::startActivity) != null) {
                    awaitingOverlayPermission = true
                } else {
                    Log.e("Tideline", "MainActivity.continueDisclosure: no screen for the display over other apps permission")
                    Toast.makeText(this, R.string.overlay_settings_missing, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun changeFloating(value: Boolean) {
        if (value && !Settings.canDrawOverlays(this)) {
            disclosure = Disclosure.OVERLAY
            return
        }
        floating = value
        Prefs.setFloatingLyrics(this, value)
        TrackerHolder.tracker?.syncOverlay()
    }

    private fun appInfoIntent() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))

    private fun spotifyIntent(): Intent? = packageManager.getLaunchIntentForPackage(ControllerPicker.SPOTIFY)

    private fun widgetComponent() = ComponentName(this, TidelineWidgetReceiver::class.java)

    private fun widgetIds(): IntArray = AppWidgetManager.getInstance(this).getAppWidgetIds(widgetComponent())

    private fun pinWidget() {
        val requested = AppWidgetManager.getInstance(this).requestPinAppWidget(widgetComponent(), null, null)
        if (!requested) Toast.makeText(this, R.string.could_not_add_widget, Toast.LENGTH_LONG).show()
    }

    companion object {
        /** Set by the widget's lyrics bubble: open with the consent prompt that is still due. */
        const val EXTRA_ASK_CONSENT = "com.priyanshu.tideline.ASK_CONSENT"
        private const val DECLINED_LOOKUPS = "declinedLookups"
        private const val TICK_MS = 250L
        private const val DISCLOSURE = "disclosure"
        private const val AWAITING_OVERLAY = "awaitingOverlayPermission"
    }
}
