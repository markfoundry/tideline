package com.priyanshu.tideline.ui

import androidx.annotation.StringRes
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.R

/**
 * The sensitive accesses Tideline asks for. Each one is explained in plain words, with Continue and Not now, before
 * Android's own settings page opens, because Google Play requires an in-app disclosure for them. Keep the wording in
 * step with docs/play/permissions-declarations.md. The text is in res/values/strings.xml (disclosure_*). It lists
 * every network request the build makes, so one paragraph (disclosure_access_other_requests) is written per build:
 * the direct build also checks GitHub for updates, the play build does not.
 */
enum class Disclosure(@StringRes val title: Int, val paragraphs: List<Int>) {
    NOTIFICATION_ACCESS(
        R.string.notification_access,
        listOf(
            R.string.disclosure_access_1, R.string.disclosure_access_2, R.string.disclosure_access_lyrics,
            R.string.disclosure_access_cover, R.string.disclosure_access_other_requests,
            R.string.disclosure_access_4, R.string.disclosure_access_5,
        ),
    ),
    /**
     * Access is already on (granted in Android's settings without the dialog). Same list of what is read and sent,
     * but no "next screen": Continue only allows the lookups, Not now keeps them off.
     */
    LOOKUPS(
        R.string.disclosure_lookups_title,
        listOf(
            R.string.disclosure_access_1, R.string.disclosure_access_2, R.string.disclosure_access_lyrics,
            R.string.disclosure_access_cover, R.string.disclosure_access_other_requests,
            R.string.disclosure_access_4, R.string.disclosure_lookups_last,
        ),
    ),
    OVERLAY(
        R.string.show_over_apps,
        listOf(R.string.disclosure_overlay_1, R.string.disclosure_overlay_2, R.string.disclosure_overlay_3),
    ),
}

/** The disclosure as a dialog. [onContinue] opens Android's page (or, for LOOKUPS, allows the lookups), [onDismiss] (Not now) changes nothing. */
@Composable
fun DisclosureDialog(disclosure: Disclosure, onContinue: () -> Unit, onDismiss: () -> Unit) {
    val dark = isSystemInDarkTheme()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Glass.surface(dark),
        title = { Text(stringResource(disclosure.title), color = Glass.fg(dark), fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                disclosure.paragraphs.forEach { Text(stringResource(it), color = Glass.fg(dark), fontSize = 14.5.sp, lineHeight = 20.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = onContinue) { Text(stringResource(R.string.action_continue), color = Glass.accent(dark), fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_not_now), color = Glass.fg2(dark)) }
        },
    )
}
