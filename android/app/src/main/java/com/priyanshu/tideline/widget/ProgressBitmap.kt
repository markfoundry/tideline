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
