package com.priyanshu.tideline.widget

import kotlin.math.max

// Plain logic behind the widget layouts, kept free of Android types so it runs in JVM tests.

internal fun clock(ms: Long): String {
    val total = max(ms, 0) / 1000
    return "%d:%02d".format(total / 60, total % 60)
}

/** Time left, as the macOS widget shows it: -2:06. Empty when the player gave no duration. */
internal fun remainingClock(positionMs: Long, durationMs: Long): String =
    if (durationMs <= 0) "" else "-" + clock(durationMs - positionMs.coerceIn(0, durationMs))

internal enum class CardVariant {
    /** About 2x2: the cover fills it, title and play. */
    SMALL,

    /** About 4x1: one row. */
    STRIP,

    /** The macOS medium widget: cover card on the left, title, one lyric line, bar and controls on the right. */
    MEDIUM,

    /** The macOS large widget: a small cover in the header and several lyric lines. */
    TALL,

    /** No lyric lines to show: the cover fills the widget. */
    COVER,
}

/** Picks the Card layout from the size the user sees (dp) and whether there are lyric lines to draw. */
internal fun cardVariant(visibleWidth: Float, visibleHeight: Float, lyricLines: Boolean): CardVariant = when {
    visibleWidth < 200f -> CardVariant.SMALL
    visibleHeight < 150f -> CardVariant.STRIP
    !lyricLines -> CardVariant.COVER
    visibleHeight >= 240f -> CardVariant.TALL
    else -> CardVariant.MEDIUM
}

/** The largest text size setting the widget and the floating line follow. Past it the fixed layouts overflow. */
internal const val MAX_TEXT_SCALE = 1.3f

/** The smallest text size setting Android offers. */
internal const val MIN_TEXT_SCALE = 0.85f

/**
 * How much of the user's text size setting ([fontScale], 1 is the default) the widget and the floating line apply.
 * They follow it, smaller and larger, up to [MAX_TEXT_SCALE]: a widget cannot grow or scroll, so text bigger than
 * that would be cut off instead of read.
 */
internal fun textScale(fontScale: Float): Float = fontScale.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE)

/** What sp sizes are multiplied by so that the system, which applies the whole [fontScale], ends up at [textScale]. */
internal fun spCorrection(fontScale: Float): Float = if (fontScale > 0f) textScale(fontScale) / fontScale else 1f

/** How many lyric rows the tall layout has room for. */
internal data class LyricRoom(val previous: Boolean, val currentLines: Int, val next: Int)

/**
 * [textScale] is the text size the widget applies ([textScale] of the font scale, 1 is the default). Larger text
 * makes every row taller and the header's three text lines too, so fewer rows fit: without this the last row was
 * cut in half by the progress bar on a 4x3 widget at a large text size.
 */
internal fun lyricRoom(visibleHeight: Float, textScale: Float = 1f): LyricRoom {
    val grow = textScale.coerceAtLeast(1f)
    val space = visibleHeight - TALL_FIXED_DP - TALL_HEADER_TEXT_DP * (grow - 1f)
    val currentLines = if (space >= 150f * grow) 2 else 1
    val others = ((space - currentLines * CURRENT_ROW_DP * grow) / (ROW_DP * grow)).toInt().coerceAtLeast(0)
    val previous = others >= 2
    return LyricRoom(previous, currentLines, (others - if (previous) 1 else 0).coerceIn(0, 3))
}

private const val TALL_FIXED_DP = 180f
// Title, artist and album in the header: as tall as the cover beside them at the default size, taller than it above.
private const val TALL_HEADER_TEXT_DP = 60f
private const val CURRENT_ROW_DP = 25f
private const val ROW_DP = 21f

/** Perceived brightness of an ARGB colour, 0 to 1. */
internal fun luma(argb: Int): Float =
    (0.2126f * ((argb shr 16) and 0xFF) + 0.7152f * ((argb shr 8) and 0xFF) + 0.0722f * (argb and 0xFF)) / 255f

internal fun brightestLuma(pixels: IntArray): Float = pixels.maxOfOrNull(::luma) ?: 0f

/**
 * Opacity of the dark veil that goes between a cover of the given [brightness] and white text, so the text stays
 * readable over a pale cover. Never below [floor], so a dark cover keeps its colour.
 */
internal fun veilAlpha(brightness: Float, floor: Float = 0f, cap: Float = 0.85f): Float {
    if (brightness <= TEXT_SAFE_LUMA) return floor
    val needed = (brightness - TEXT_SAFE_LUMA) / (brightness - VEIL_LUMA)
    return max(floor, needed).coerceAtMost(max(floor, cap))
}

/** Bottom scrims over a full-bleed cover: a second one for a pale cover, so the top of the picture stays bright. */
internal fun coverScrimLayers(brightness: Float): Int = if (isPale(brightness)) 2 else 1

/** A cover light enough that white text over it needs more than the usual scrim. */
internal fun isPale(brightness: Float): Boolean = brightness > PALE_LUMA

private const val PALE_LUMA = 0.6f

/** White text on a backdrop this bright or darker has a contrast of about 5:1. */
internal const val TEXT_SAFE_LUMA = 0.42f
private const val VEIL_LUMA = 0.08f
