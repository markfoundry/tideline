package com.priyanshu.tideline.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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
