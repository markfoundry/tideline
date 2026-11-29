package com.priyanshu.tideline.widget

import android.graphics.Bitmap
import androidx.core.graphics.get
import java.lang.ref.WeakReference

/** How bright the cover is, read from the blurred backdrop once per bitmap. */
internal object ArtTone {
    private const val GRID = 6

    /** The placeholder art, a coral to indigo gradient. */
    private const val PLACEHOLDER = 0.6f
    private var source: WeakReference<Bitmap>? = null
    private var value = 0f

    @Synchronized
    fun brightness(backdrop: Bitmap?): Float {
        if (backdrop == null || backdrop.isRecycled) return PLACEHOLDER
        if (source?.get() === backdrop) return value
        val pixels = IntArray(GRID * GRID) { i ->
            backdrop[(i % GRID * 2 + 1) * backdrop.width / (GRID * 2), (i / GRID * 2 + 1) * backdrop.height / (GRID * 2)]
        }
        value = brightestLuma(pixels)
        source = WeakReference(backdrop)
        return value
    }
}
