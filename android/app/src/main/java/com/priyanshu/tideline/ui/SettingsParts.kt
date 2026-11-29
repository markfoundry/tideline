package com.priyanshu.tideline.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.R

internal val GroupShape = RoundedCornerShape(24.dp)
private val RowPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)

@Composable
internal fun Glyph(@DrawableRes icon: Int, tint: Color, size: Dp, modifier: Modifier = Modifier, description: String? = null) {
    Image(painterResource(icon), description, modifier.size(size), colorFilter = ColorFilter.tint(tint))
}

/** One rounded surface holding a few rows, with the group's name above it. */
@Composable
internal fun SettingsGroup(title: String, dark: Boolean, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            title, Modifier.padding(start = 6.dp, bottom = 8.dp).semantics { heading() },
            color = Glass.fg2(dark), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        )
        Column(Modifier.fillMaxWidth().clip(GroupShape).background(Glass.surface(dark)), content = content)
    }
}

@Composable
internal fun RowDivider(dark: Boolean) {
    HorizontalDivider(Modifier.padding(start = 18.dp), thickness = 1.dp, color = Glass.hairline(dark))
}

@Composable
private fun RowText(title: String, summary: String?, dark: Boolean, enabled: Boolean, modifier: Modifier) {
    Column(modifier) {
        Text(
            title, color = Glass.fg(dark).copy(alpha = if (enabled) 1f else 0.45f),
            fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium,
        )
        if (summary != null) {
            Text(summary, Modifier.padding(top = 2.dp), color = Glass.fg2(dark), fontSize = 13.5.sp, lineHeight = 18.sp)
        }
    }
}

/** The whole row toggles. The switch only mirrors [checked], so nothing flips before the caller says so. */
@Composable
internal fun SwitchRow(
    title: String,
    summary: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    dark: Boolean,
    enabled: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 64.dp).padding(RowPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(title, summary, dark, enabled, Modifier.weight(1f))
        Spacer(Modifier.width(14.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled, colors = switchColors(dark))
    }
}

@Composable
private fun switchColors(dark: Boolean) = SwitchDefaults.colors(
    checkedThumbColor = Glass.onAccent(dark),
    checkedTrackColor = Glass.accent(dark),
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = Glass.fg2(dark),
    uncheckedTrackColor = Glass.hairline(dark),
    uncheckedBorderColor = Glass.fg2(dark),
    disabledCheckedThumbColor = Glass.onAccent(dark).copy(alpha = 0.6f),
    disabledCheckedTrackColor = Glass.accent(dark).copy(alpha = 0.35f),
    disabledUncheckedThumbColor = Glass.fg2(dark).copy(alpha = 0.35f),
    disabledUncheckedTrackColor = Glass.hairline(dark),
    disabledUncheckedBorderColor = Glass.fg2(dark).copy(alpha = 0.3f),
)

/** A row that opens something. Without [onClick] it is a plain line of text, with an optional [trailing] value. */
@Composable
internal fun ActionRow(
    title: String,
    summary: String?,
    dark: Boolean,
    onClick: (() -> Unit)?,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = { Chevron(dark) },
) {
    var modifier = Modifier.fillMaxWidth()
    if (onClick != null) modifier = modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    Row(modifier.heightIn(min = 64.dp).padding(RowPadding), verticalAlignment = Alignment.CenterVertically) {
        RowText(title, summary, dark, enabled, Modifier.weight(1f))
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
internal fun Chevron(dark: Boolean) = Glyph(R.drawable.ic_chevron, Glass.fg2(dark), 20.dp)

/** A filled pill in the given colours. */
@Composable
internal fun PillButton(
    text: String,
    onClick: () -> Unit,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick, modifier = modifier, enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = container, contentColor = content,
            disabledContainerColor = container.copy(alpha = 0.35f), disabledContentColor = content.copy(alpha = 0.7f),
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}
