package com.priyanshu.tideline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.R

/** "Finish setup": shown while a step is left, gone once both are done. */
@Composable
internal fun SetupChecklist(state: SettingsState, actions: SettingsActions, dark: Boolean) {
    val pending = pendingSetupSteps(state.accessGranted, state.widgetAdded)
    if (pending.isEmpty()) return
    val total = SetupStep.entries.size
    Column(Modifier.fillMaxWidth().clip(GroupShape).background(Glass.surface(dark)).padding(bottom = 4.dp)) {
        Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Finish setup", Modifier.weight(1f).semantics { heading() },
                color = Glass.fg(dark), fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            )
            Text("${total - pending.size} of $total done", color = Glass.fg2(dark), fontSize = 13.sp)
        }
        Step(
            number = 1, done = state.accessGranted, dark = dark,
            title = "Allow notification access",
            summary = "So Tideline can see what's playing. It never reads your notifications.",
            action = "Allow" to actions.onOpenAccess,
        ) {
            if (!state.accessGranted && state.showRestrictedHelp) RestrictedHelp(dark, actions.onOpenAppInfo)
        }
        RowDivider(dark)
        Step(
            number = 2, done = state.widgetAdded, dark = dark,
            title = "Add the widget",
            summary = if (state.canPinWidget) "Put Tideline on your home screen." else HOW_TO_ADD_WIDGET,
            action = if (state.canPinWidget) "Add" to actions.onAddWidget else null,
        )
    }
}

internal const val HOW_TO_ADD_WIDGET = "Touch and hold the home screen, tap Widgets, then Tideline."

@Composable
private fun Step(
    number: Int,
    done: Boolean,
    dark: Boolean,
    title: String,
    summary: String,
    action: Pair<String, () -> Unit>?,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // With the first line of the title, not the middle of a wrapped step.
            StepMark(number, done, dark, Modifier.align(Alignment.Top))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title, color = if (done) Glass.fg2(dark) else Glass.fg(dark),
                    fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium,
                )
                Text(if (done) "Done" else summary, Modifier.padding(top = 2.dp), color = Glass.fg2(dark), fontSize = 13.5.sp, lineHeight = 18.sp)
            }
            if (!done && action != null) {
                Spacer(Modifier.width(12.dp))
                PillButton(action.first, action.second, container = Glass.accent(dark), content = Glass.onAccent(dark))
            }
        }
        if (!done) Column(Modifier.padding(start = 40.dp), content = extra)
    }
}

@Composable
private fun StepMark(number: Int, done: Boolean, dark: Boolean, modifier: Modifier) {
    val mark = modifier.size(26.dp).clip(CircleShape).semantics { contentDescription = if (done) "Done" else "To do" }
    if (done) {
        Box(mark.background(Glass.accent(dark)), contentAlignment = Alignment.Center) {
            Glyph(R.drawable.ic_check, Glass.onAccent(dark), 16.dp)
        }
    } else {
        Box(mark.border(1.5.dp, Glass.fg2(dark), CircleShape), contentAlignment = Alignment.Center) {
            Text("$number", color = Glass.fg2(dark), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Android 13+ greys out notification access for sideloaded apps until "Allow restricted settings" is ticked. */
@Composable
private fun RestrictedHelp(dark: Boolean, onOpenAppInfo: () -> Unit) {
    Column(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Glass.hairline(dark)).padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 2.dp),
    ) {
        Text(
            "Switch greyed out? Open App info, tap the three dots at the top, then Allow restricted settings.",
            Modifier.padding(end = 8.dp), color = Glass.fg2(dark), fontSize = 13.sp, lineHeight = 18.sp,
        )
        TextButton(onClick = onOpenAppInfo, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)) {
            Text("Open App info", color = Glass.accent(dark), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
