package com.priyanshu.tideline.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.R
import com.priyanshu.tideline.update.DownloadUi
import com.priyanshu.tideline.update.UpdateStatus

/** A newer release: download, then install, with the release page always one tap away. */
@Composable
internal fun UpdateBanner(update: UpdateStatus.Available, download: DownloadUi, actions: UpdateActions, dark: Boolean) {
    val ui = bannerUi(download)
    Column(
        Modifier.fillMaxWidth().clip(GroupShape).background(Glass.surface(dark)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Glass.duskBrush), contentAlignment = Alignment.Center) {
                Glyph(R.drawable.ic_download, Color.White, 20.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.update_available), color = Glass.fg(dark), fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.update_version, update.version), color = Glass.fg2(dark), fontSize = 13.5.sp)
            }
        }
        Text(ui.message.resolve(), color = Glass.fg(dark), fontSize = 14.5.sp, lineHeight = 20.sp)
        if (ui.busy) {
            val modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
            val progress = ui.progress
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress }, modifier, color = Glass.accent(dark), trackColor = Glass.hairline(dark),
                    strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {},
                )
            } else {
                LinearProgressIndicator(modifier, color = Glass.accent(dark), trackColor = Glass.hairline(dark), strokeCap = StrokeCap.Round, gapSize = 0.dp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                stringResource(if (ui.install) R.string.action_install else R.string.action_download),
                if (ui.install) actions.onInstall else actions.onDownload,
                container = Glass.accent(dark), content = Glass.onAccent(dark),
                modifier = Modifier.weight(1f), enabled = !ui.busy,
            )
            OutlinedButton(
                onClick = actions.onOpenReleasePage, modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, Glass.fg2(dark).copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(stringResource(R.string.release_page), color = Glass.fg(dark), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
