package com.priyanshu.tideline.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import java.io.FileOutputStream

/**
 * Widgets cannot blur and have a hard cap on bitmap memory, so the art is prepared here once per track:
 * a small sharp copy for the cover and a pre-blurred, saturated copy for the glass backdrop.
 */
object ArtProcessor {
    private const val ART_PX = 384
    private const val BACKDROP_PX = 256
    private const val BLUR_PX = 20
    private const val SATURATION = 1.35f

    /** Writes art.jpg and backdrop.jpg. Returns a new version stamp. */
    fun process(context: Context, source: Bitmap): Long {
        save(scaledToFit(source, ART_PX), TidelineStore.artFile(context), 88)
        save(blurred(source), TidelineStore.backdropFile(context), 82)
        return System.currentTimeMillis()
    }

    fun clear(context: Context) {
        TidelineStore.artFile(context).delete()
        TidelineStore.backdropFile(context).delete()
    }

    private fun scaledToFit(source: Bitmap, maxPx: Int): Bitmap {
        val scale = maxPx.toFloat() / maxOf(source.width, source.height)
        if (scale >= 1f) return source
        return Bitmap.createScaledBitmap(source, (source.width * scale).toInt().coerceAtLeast(1),
            (source.height * scale).toInt().coerceAtLeast(1), true)
    }

    /** Shrinking hard and scaling back up with filtering gives a smooth blur without RenderScript. */
    private fun blurred(source: Bitmap): Bitmap {
        val tiny = Bitmap.createScaledBitmap(source, BLUR_PX, BLUR_PX, true)
        val big = Bitmap.createScaledBitmap(tiny, BACKDROP_PX, BACKDROP_PX, true)
        val out = Bitmap.createBitmap(BACKDROP_PX, BACKDROP_PX, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(SATURATION) })
        }
        Canvas(out).drawBitmap(big, 0f, 0f, paint)
        return out
    }

    private fun save(bitmap: Bitmap, file: java.io.File, quality: Int) {
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }
    }
}
