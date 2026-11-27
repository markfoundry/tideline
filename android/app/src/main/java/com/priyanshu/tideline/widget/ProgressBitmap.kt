package com.priyanshu.tideline.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.max

/**
 * A slim rounded progress bar drawn as a bitmap. The stock Glance progress bar is a thick platform widget
 * that cannot be slimmed down, and Glance has no way to give a box a fractional width.
 */
internal fun progressBitmap(fraction: Float, fill: Int, track: Int, width: Int = 900, height: Int = 12): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val radius = height / 2f
    paint.color = track
    canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
    val filled = width * fraction.coerceIn(0f, 1f)
    if (filled > 0f) {
        paint.color = fill
        canvas.drawRoundRect(0f, 0f, max(filled, height.toFloat()), height.toFloat(), radius, radius, paint)
    }
    return bitmap
}

/** A hairline progress track with a small tick at the current position, for the art style. */
internal fun progressLineBitmap(fraction: Float, color: Int, trackAlpha: Float = 0.35f, width: Int = 720, height: Int = 36): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val lineH = 4f
    val mid = height / 2f
    val x = (width * fraction.coerceIn(0f, 1f)).coerceIn(2f, width - 2f)
    val alpha = android.graphics.Color.alpha(color)
    paint.color = color
    paint.alpha = (alpha * trackAlpha).toInt()
    canvas.drawRect(0f, mid - lineH / 2, width.toFloat(), mid + lineH / 2, paint)
    paint.color = color
    canvas.drawRect(0f, mid - lineH / 2, x, mid + lineH / 2, paint)
    canvas.drawRect(x - 2f, mid - height * 0.38f, x + 2f, mid + height * 0.38f, paint)
    return bitmap
}
