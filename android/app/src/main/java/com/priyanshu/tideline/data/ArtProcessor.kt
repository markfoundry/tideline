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
    private const val ART_PX = 640
    private const val BACKDROP_PX = 256
    private const val BLUR_PX = 48
    private const val BLUR_RADIUS = 5
    private const val BLUR_PASSES = 3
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

    /**
     * A small thumbnail, three box-blur passes (close to a Gaussian), then a staged upscale. Scaling a tiny
     * image up alone shows blocky shapes however smooth the filter, so the blur has to be real.
     */
    private fun blurred(source: Bitmap): Bitmap {
        var small = source
        while (small.width / 2 >= BLUR_PX) {
            small = Bitmap.createScaledBitmap(small, small.width / 2, small.height / 2, true)
        }
        small = Bitmap.createScaledBitmap(small, BLUR_PX, BLUR_PX, true)
        val pixels = IntArray(BLUR_PX * BLUR_PX)
        small.getPixels(pixels, 0, BLUR_PX, 0, 0, BLUR_PX, BLUR_PX)
        repeat(BLUR_PASSES) { boxBlur(pixels, BLUR_PX, BLUR_RADIUS) }
        var big = Bitmap.createBitmap(pixels, BLUR_PX, BLUR_PX, Bitmap.Config.ARGB_8888)
        while (big.width < BACKDROP_PX) {
            val next = minOf(big.width * 2, BACKDROP_PX)
            big = Bitmap.createScaledBitmap(big, next, next, true)
        }
        val out = Bitmap.createBitmap(BACKDROP_PX, BACKDROP_PX, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(SATURATION) })
        }
        Canvas(out).drawBitmap(big, 0f, 0f, paint)
        return out
    }

    /** One horizontal then one vertical box-blur pass over a square ARGB image, edges clamped. */
    private fun boxBlur(pixels: IntArray, size: Int, radius: Int) {
        val window = radius * 2 + 1
        val line = IntArray(size)
        for (axis in 0..1) {
            for (outer in 0 until size) {
                for (i in 0 until size) line[i] = pixels[if (axis == 0) outer * size + i else i * size + outer]
                for (shift in intArrayOf(24, 16, 8, 0)) {
                    var sum = 0
                    for (k in -radius..radius) sum += (line[k.coerceIn(0, size - 1)] ushr shift) and 0xFF
                    for (i in 0 until size) {
                        val index = if (axis == 0) outer * size + i else i * size + outer
                        val value = sum / window
                        pixels[index] = (pixels[index] and (0xFF shl shift).inv()) or (value shl shift)
                        sum += ((line[(i + radius + 1).coerceIn(0, size - 1)] ushr shift) and 0xFF) -
                            ((line[(i - radius).coerceIn(0, size - 1)] ushr shift) and 0xFF)
                    }
                }
            }
        }
    }

    private fun save(bitmap: Bitmap, file: java.io.File, quality: Int) {
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }
    }
}
