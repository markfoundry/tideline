package com.priyanshu.tideline.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The sensitive accesses Tideline asks for. Each one is explained in plain words, with Continue and Not now, before
 * Android's own settings page opens, because Google Play requires an in-app disclosure for them. Keep the wording in
 * step with docs/play/permissions-declarations.md.
 */
enum class Disclosure(val title: String, val paragraphs: List<String>) {
    NOTIFICATION_ACCESS(
        "Notification access",
        listOf(
            "Tideline needs notification access to see which song is playing. It reads the title, artist, album and " +
                "length that your music player puts in its media notification, and it uses the player's play, pause, " +
                "next and previous controls.",
            "Tideline does not read, keep or send your other notifications or messages.",
            "To find synced lyrics, the title, artist, album and length of the song are sent to the lyrics service " +
                "LRCLIB (lrclib.net). Nothing else leaves your phone, and Tideline has no accounts and no analytics.",
            "Only Spotify is followed unless you turn on Any player in the settings. With Any player on, other apps " +
                "that show media controls are followed too.",
            "On the next screen, switch Tideline on. You can switch it off in Android settings at any time. Tideline " +
                "then shows nothing playing.",
        ),
    ),
    OVERLAY(
        "Show over other apps",
        listOf(
            "Tideline can float one line of lyrics over other apps while a song plays, so you can keep reading along. " +
                "For that, Android asks you to allow Display over other apps.",
            "Tideline uses this permission only to draw that one line. It does not read, record or capture what is on " +
                "your screen or in other apps.",
            "On the next screen, allow Tideline. You can turn the floating line off in Tideline, or take the " +
                "permission back in Android settings, at any time.",
        ),
    ),
}

/** The disclosure as a dialog. [onContinue] opens Android's page, [onDismiss] (Not now) changes nothing. */
@Composable
fun DisclosureDialog(disclosure: Disclosure, onContinue: () -> Unit, onDismiss: () -> Unit) {
    val dark = isSystemInDarkTheme()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Glass.surface(dark),
        title = { Text(disclosure.title, color = Glass.fg(dark), fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                disclosure.paragraphs.forEach { Text(it, color = Glass.fg(dark), fontSize = 14.5.sp, lineHeight = 20.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = onContinue) { Text("Continue", color = Glass.accent(dark), fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Not now", color = Glass.fg2(dark)) }
        },
    )
}
