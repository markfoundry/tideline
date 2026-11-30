package com.priyanshu.tideline.widget

import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as FixedColorProvider
import com.priyanshu.tideline.ui.Glass

/** The same glass palette as the macOS app (Sources/TidelineUI/GlassTheme.swift), light and dark. */
object GlassColors {
    private val ink = Glass.ink
    private val darkVeil = Glass.darkVeil

    val fg = ColorProvider(day = ink, night = Color.White)
    val fg2 = ColorProvider(day = ink.copy(alpha = 0.62f), night = Color.White.copy(alpha = 0.68f))
    val veil = ColorProvider(day = Color.White.copy(alpha = 0.48f), night = darkVeil.copy(alpha = 0.44f))
    val chip = ColorProvider(day = ink.copy(alpha = 0.10f), night = Color.White.copy(alpha = 0.22f))

    /** Icon colour on a filled [fg] circle. */
    val onFg = ColorProvider(day = Color.White, night = ink)

    /** [fg2] at a given strength, for lyric lines dimming with distance. */
    fun fgFaded(alpha: Float) = ColorProvider(
        day = ink.copy(alpha = alpha * 0.8f),
        night = Color.White.copy(alpha = alpha),
    )

    // Cover layouts put text straight on the art, so they are always white.
    val onArt = FixedColorProvider(Color.White)
    val onArt2 = FixedColorProvider(Color.White.copy(alpha = 0.75f))
    val onArtDark = FixedColorProvider(ink)
    val onArtChipBg = FixedColorProvider(Color.Black.copy(alpha = 0.28f))
    val onArtPill = FixedColorProvider(Color.Black.copy(alpha = 0.32f))
    val bubbleOn = FixedColorProvider(Color.White.copy(alpha = 0.24f))
    val bubbleOff = FixedColorProvider(Color.Black.copy(alpha = 0.18f))
    val spotifyGreen = FixedColorProvider(Color(0xFF1ED760))
}
