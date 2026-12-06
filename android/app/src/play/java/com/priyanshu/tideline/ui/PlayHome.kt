package com.priyanshu.tideline.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.BuildConfig
import com.priyanshu.tideline.R

/** The Google Play build: Play does the updating, so the last group is About (version, privacy policy, notice). */
fun createHomeFlavor(activity: ComponentActivity): HomeFlavor = PlayHomeFlavor(activity)

private class PlayHomeFlavor(private val activity: ComponentActivity) : HomeFlavor {
    @Composable
    override fun LastGroup(dark: Boolean) = AboutGroup(BuildConfig.VERSION_NAME, ::openPrivacyPolicy, dark)

    private fun openPrivacyPolicy() {
        val page = Intent(Intent.ACTION_VIEW, Uri.parse(activity.getString(R.string.privacy_policy_url)))
        try {
            activity.startActivity(page)
        } catch (e: ActivityNotFoundException) {
            Log.e("Tideline", "PlayHomeFlavor.openPrivacyPolicy: no app can open the page: ${e.message}")
        }
    }
}

@Composable
internal fun AboutGroup(versionName: String, onPrivacyPolicy: () -> Unit, dark: Boolean) = SettingsGroup("About", dark) {
    ActionRow("Privacy policy", "What Tideline reads, sends and keeps.", dark, onPrivacyPolicy)
    RowDivider(dark)
    ActionRow(
        "Independent app",
        "Tideline is not affiliated with or endorsed by Spotify. Spotify is a trademark of Spotify AB.",
        dark, onClick = null, trailing = null,
    )
    RowDivider(dark)
    ActionRow("Version", null, dark, onClick = null, trailing = {
        Text(versionName, color = Glass.fg2(dark), fontSize = 15.sp)
    })
}
