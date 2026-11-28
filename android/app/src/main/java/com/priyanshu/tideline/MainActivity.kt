package com.priyanshu.tideline

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.priyanshu.tideline.media.NotificationAccess
import com.priyanshu.tideline.media.TrackerHolder
import com.priyanshu.tideline.ui.LyricsActivity
import com.priyanshu.tideline.ui.SettingsActions
import com.priyanshu.tideline.ui.SettingsScreen
import com.priyanshu.tideline.ui.SettingsState
import com.priyanshu.tideline.ui.TidelineTheme
import com.priyanshu.tideline.ui.UpdateUiState
import com.priyanshu.tideline.update.UpdateViewModel
import com.priyanshu.tideline.widget.TidelineWidget
import com.priyanshu.tideline.widget.TidelineWidgetReceiver
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/** Setup and settings: notification access, player choice, battery hint and adding the widget. */
class MainActivity : ComponentActivity() {
    // Bumped in onResume so the access status is re-read after the user comes back from system settings.
    private var resumes by mutableIntStateOf(0)
    private var anyPlayer by mutableStateOf(false)
    private var lyrics by mutableStateOf(true)
    private var floating by mutableStateOf(false)
    private var awaitingOverlayPermission = false
    private var style by mutableStateOf(WidgetStyle.ART)
    private var autoUpdates by mutableStateOf(true)
    private val updates: UpdateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        anyPlayer = Prefs.anyPlayer(this)
        lyrics = Prefs.lyricsEnabled(this)
        floating = Prefs.floatingLyrics(this) && Settings.canDrawOverlays(this)
        style = Prefs.widgetStyle(this)
        autoUpdates = Prefs.checkForUpdates(this)
        updates.checkOnOpen()
        val actions = SettingsActions(
            onOpenAccess = { NotificationAccess.openSettings(this) },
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
            },
            onFloating = ::changeFloating,
            onStyle = { value ->
                style = value
                Prefs.setWidgetStyle(this, value)
                lifecycleScope.launch { TidelineWidget.refresh(applicationContext) }
            },
            onAddWidget = ::pinWidget,
            onOpenLyrics = { startActivity(Intent(this, LyricsActivity::class.java)) },
            onAutoCheckUpdates = { value ->
                autoUpdates = value
                Prefs.setCheckForUpdates(this, value)
            },
            onCheckUpdates = updates::checkNow,
            onDownloadUpdate = updates::startDownload,
            onInstallUpdate = updates::continueInstall,
            onOpenReleasePage = updates::openReleasePage,
        )
        setContent {
            TidelineTheme {
                resumes // read, so a resume recomposes
                val granted = NotificationAccess.isGranted(this)
                SettingsScreen(
                    SettingsState(
                        accessGranted = granted,
                        anyPlayer = anyPlayer,
                        lyrics = lyrics,
                        floating = floating,
                        style = style,
                        showRestrictedHelp = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                        canPinWidget = AppWidgetManager.getInstance(this).isRequestPinAppWidgetSupported,
                        updates = UpdateUiState(BuildConfig.VERSION_NAME, autoUpdates, updates.check, updates.available, updates.download),
                    ),
                    actions,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        updates.onScreenChanged(true)
    }

    override fun onStop() {
        updates.onScreenChanged(false)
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
    }

    private fun changeFloating(value: Boolean) {
        if (value && !Settings.canDrawOverlays(this)) {
            awaitingOverlayPermission = true
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", packageName, null)))
            return
        }
        floating = value
        Prefs.setFloatingLyrics(this, value)
        TrackerHolder.tracker?.syncOverlay()
    }

    private fun appInfoIntent() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))

    private fun pinWidget() {
        val component = ComponentName(this, TidelineWidgetReceiver::class.java)
        val requested = AppWidgetManager.getInstance(this).requestPinAppWidget(component, null, null)
        if (!requested) Toast.makeText(this, "Could not add the widget. Try the Widgets list on your home screen.", Toast.LENGTH_LONG).show()
    }
}
