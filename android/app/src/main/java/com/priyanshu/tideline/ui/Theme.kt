package com.priyanshu.tideline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** The glass palette, shared with the macOS app (Sources/TidelineUI/GlassTheme.swift) and the widget. */
object Glass {
    val ink = Color(0xFF1C1730)
    val darkVeil = Color(0xFF171233)

    fun fg(dark: Boolean) = if (dark) Color.White else ink
    fun fg2(dark: Boolean) = if (dark) Color.White.copy(alpha = 0.68f) else ink.copy(alpha = 0.62f)
    fun veil(dark: Boolean) = if (dark) darkVeil.copy(alpha = 0.44f) else Color.White.copy(alpha = 0.48f)
    fun chip(dark: Boolean) = if (dark) Color.White.copy(alpha = 0.22f) else ink.copy(alpha = 0.10f)
    fun base(dark: Boolean) = if (dark) darkVeil else Color(0xFFF3EEFF)

    /** The dusk of the widget placeholder art, top left to bottom right: coral, magenta, indigo. */
    val dusk = listOf(Color(0xFFFF7E5F), Color(0xFFD6408F), Color(0xFF3D2A86))
    val duskBrush get() = Brush.linearGradient(dusk, start = Offset.Zero, end = Offset.Infinite)

    /** Grouped settings and the update banner sit on this. */
    fun surface(dark: Boolean) = if (dark) Color(0xFF231C4A) else Color.White
    fun hairline(dark: Boolean) = if (dark) Color.White.copy(alpha = 0.10f) else ink.copy(alpha = 0.09f)

    /** Switches, selection and text buttons: at least 4.5:1 against [surface] and [base]. */
    fun accent(dark: Boolean) = if (dark) Color(0xFFFF9AC8) else Color(0xFFB8357F)
    fun onAccent(dark: Boolean) = if (dark) ink else Color.White
}

@Composable
fun TidelineTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFFC9BDFF), onPrimary = Glass.ink,
            background = Glass.darkVeil, onBackground = Color.White,
            surface = Color(0xFF211B45), onSurface = Color.White,
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF4A3AA7), onPrimary = Color.White,
            background = Glass.base(false), onBackground = Glass.ink,
            surface = Color.White, onSurface = Glass.ink,
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

/**
 * The cover shown when a song has none: the same sunset gradient as res/drawable/art_placeholder.xml, which the
 * widget uses. It is drawn here because that file is a shape, and painterResource throws on anything but a vector
 * or a picture (PainterResourceTest).
 */
@Composable
fun ArtPlaceholder(modifier: Modifier = Modifier) {
    // angle 315 in the XML: from the top left corner to the bottom right.
    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFFFF7E5F), Color(0xFFD6408F), Color(0xFF3D2A86)))))
}
