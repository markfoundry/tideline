package com.priyanshu.tideline.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.R
import com.priyanshu.tideline.WidgetStyle

/** The widget style picker: a tiny drawing of each style instead of a row of buttons. */
@Composable
internal fun StyleTiles(selected: WidgetStyle, onSelect: (WidgetStyle) -> Unit, dark: Boolean) {
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 12.dp)) {
        Text(stringResource(R.string.style_title), color = Glass.fg(dark), fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            StyleTile(WidgetStyle.CARD, stringResource(R.string.style_card), stringResource(R.string.style_card_caption), selected == WidgetStyle.CARD, onSelect, dark)
            Spacer(Modifier.size(10.dp))
            StyleTile(WidgetStyle.ART, stringResource(R.string.style_art), stringResource(R.string.style_art_caption), selected == WidgetStyle.ART, onSelect, dark)
            Spacer(Modifier.size(10.dp))
            StyleTile(WidgetStyle.CLEAN, stringResource(R.string.style_clean), stringResource(R.string.style_clean_caption), selected == WidgetStyle.CLEAN, onSelect, dark)
        }
    }
}

@Composable
private fun RowScope.StyleTile(
    style: WidgetStyle,
    label: String,
    caption: String,
    selected: Boolean,
    onSelect: (WidgetStyle) -> Unit,
    dark: Boolean,
) {
    val accent = Glass.accent(dark)
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(style) })
            .padding(2.dp),
    ) {
        val ring = RoundedCornerShape(18.dp)
        Box(
            Modifier.fillMaxWidth().aspectRatio(1.55f)
                .border(if (selected) 2.5.dp else 1.dp, if (selected) accent else Glass.hairline(dark), ring)
                .padding(5.dp).clip(RoundedCornerShape(13.dp)),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                when (style) {
                    WidgetStyle.CARD -> drawCardWidget()
                    WidgetStyle.ART -> drawArtWidget()
                    WidgetStyle.CLEAN -> drawCleanWidget(dark)
                }
            }
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(accent),
                    contentAlignment = Alignment.Center,
                ) { Glyph(R.drawable.ic_check, Glass.onAccent(dark), 14.dp) }
            }
        }
        Text(
            label, Modifier.padding(start = 4.dp, top = 8.dp), color = if (selected) accent else Glass.fg(dark),
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
        )
        Text(caption, Modifier.padding(start = 4.dp, bottom = 2.dp), color = Glass.fg2(dark), fontSize = 12.5.sp, lineHeight = 16.sp)
    }
}

private fun DrawScope.bar(color: Color, x: Float, y: Float, w: Float, h: Float) =
    drawRoundRect(color, Offset(x * size.width, y * size.height), Size(w * size.width, h * size.height), CornerRadius(h * size.height / 2))

/** The Card style in miniature: a cover card on the left of a cover-tinted backdrop, text and controls on the right. */
private fun DrawScope.drawCardWidget() {
    val w = size.width
    val h = size.height
    drawRect(Brush.linearGradient(listOf(Color(0xFFB04A72), Color(0xFF8A2E78), Color(0xFF3A2670)), start = Offset.Zero, end = Offset(w, h)))
    val side = h * 0.7f
    val artTopLeft = Offset(h * 0.15f, h * 0.15f)
    drawRoundRect(
        Brush.linearGradient(Glass.dusk, start = artTopLeft, end = artTopLeft + Offset(side, side)),
        artTopLeft, Size(side, side), CornerRadius(side * 0.16f),
    )
    drawCircle(Color(0xFFFFD98A), radius = side * 0.13f, center = artTopLeft + Offset(side * 0.68f, side * 0.32f))
    val x = (artTopLeft.x + side) / w + 0.06f
    val room = 0.93f - x
    bar(Color.White, x, 0.17f, room * 0.62f, 0.075f)
    bar(Color.White.copy(alpha = 0.6f), x, 0.29f, room * 0.42f, 0.05f)
    bar(Color.White, x, 0.43f, room * 0.9f, 0.065f)
    bar(Color.White.copy(alpha = 0.35f), x, 0.6f, room, 0.025f)
    bar(Color.White, x, 0.6f, room * 0.45f, 0.025f)
    drawCircle(Color.White, radius = h * 0.085f, center = Offset(w * (x + room / 2), h * 0.79f))
    drawCircle(Color.White.copy(alpha = 0.8f), radius = h * 0.035f, center = Offset(w * (x + room * 0.18f), h * 0.79f))
    drawCircle(Color.White.copy(alpha = 0.8f), radius = h * 0.035f, center = Offset(w * (x + room * 0.82f), h * 0.79f))
}

/** The Art style in miniature: the cover fills the card, white text and controls on a bottom scrim. */
private fun DrawScope.drawArtWidget() {
    val w = size.width
    val h = size.height
    drawRect(Brush.linearGradient(Glass.dusk, start = Offset.Zero, end = Offset(w, h)))
    drawCircle(Color(0xFFFFD98A), radius = h * 0.17f, center = Offset(w * 0.72f, h * 0.3f))
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)), startY = h * 0.35f, endY = h))
    // the wave mark, as in ic_wave
    val stroke = h * 0.03f
    listOf(0.0f to 0.04f, 0.035f to 0.08f, 0.07f to 0.03f, 0.1f to 0.01f).forEach { (dx, half) ->
        drawLine(Color.White, Offset(w * (0.1f + dx), h * (0.17f - half)), Offset(w * (0.1f + dx), h * (0.17f + half)), stroke, StrokeCap.Round)
    }
    bar(Color.White, 0.09f, 0.53f, 0.46f, 0.085f)
    bar(Color.White.copy(alpha = 0.7f), 0.09f, 0.66f, 0.28f, 0.055f)
    drawCircle(Color.White.copy(alpha = 0.92f), radius = h * 0.11f, center = Offset(w * 0.83f, h * 0.6f))
    bar(Color.White.copy(alpha = 0.4f), 0.09f, 0.85f, 0.82f, 0.025f)
    bar(Color.White, 0.09f, 0.85f, 0.32f, 0.025f)
}

/** The Clean style in miniature: a plain card with the art small, in the system's light or dark. */
private fun DrawScope.drawCleanWidget(dark: Boolean) {
    val w = size.width
    val h = size.height
    // The widget's own Clean palette (widget/WidgetContent.kt).
    val bg = if (dark) Color(0xFF141414) else Color(0xFFF6F6F8)
    val fg = if (dark) Color.White else Color(0xFF111111)
    val fg2 = if (dark) Color(0xFF8E8E93) else Color(0xFF6B6B70)
    val track = if (dark) Color(0xFF3A3A3C) else Color(0xFFDADADD)
    drawRect(bg)
    val side = h * 0.36f
    val artTopLeft = Offset(w * 0.08f, h * 0.12f)
    drawRoundRect(
        Brush.linearGradient(Glass.dusk, start = artTopLeft, end = artTopLeft + Offset(side, side)),
        artTopLeft, Size(side, side), CornerRadius(side * 0.2f),
    )
    val textX = (artTopLeft.x + side) / w + 0.05f
    bar(fg, textX, 0.17f, 0.36f, 0.08f)
    bar(fg2, textX, 0.31f, 0.22f, 0.055f)
    bar(track, 0.08f, 0.64f, 0.84f, 0.03f)
    bar(fg2, 0.08f, 0.64f, 0.34f, 0.03f)
    listOf(0.38f to 0.045f, 0.5f to 0.065f, 0.62f to 0.045f).forEach { (x, r) ->
        drawCircle(fg, radius = h * r, center = Offset(w * x, h * 0.83f))
    }
}
