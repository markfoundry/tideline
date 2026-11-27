package com.priyanshu.tideline.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.view.WindowManager
import java.io.File
import kotlin.math.max

// RemoteViews carries bitmaps over IPC with a hard cap of about 6 x screen pixels per update. Decoding
// every image down to the size it is drawn at keeps us far below it (also after unfolding a foldable).

/** Best estimate of the cap. The system does not expose it; calling WindowManager here logs a harmless StrictMode note. */
fun calculateWidgetMemoryCapBytes(context: Context): Long {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val bounds = context.getSystemService(WindowManager::class.java)?.currentWindowMetrics?.bounds
        if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
            return 6L * bounds.width() * bounds.height()
        }
    }
    val dm = context.resources.displayMetrics
    return 6L * dm.widthPixels * dm.heightPixels
}

/** Decodes [sourceFile] no larger than [maxWidthDp] x [maxHeightDp], within a per-image share of the cap. */
fun decodeDownsampledWidgetBitmap(
    context: Context,
    sourceFile: File,
    distinctImageCount: Int,
    maxWidthDp: Int,
    maxHeightDp: Int,
    config: Bitmap.Config = Bitmap.Config.RGB_565,
): Bitmap? {
    if (!sourceFile.exists()) return null
    val density = context.resources.displayMetrics.density
    val targetWidthPx = max(1, (maxWidthDp * density).toInt())
    val targetHeightPx = max(1, (maxHeightDp * density).toInt())
    val bytesPerPixel = if (config == Bitmap.Config.RGB_565) 2L else 4L
    val perImageCapBytes = calculateWidgetMemoryCapBytes(context) / max(1, distinctImageCount)
    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        inPreferredConfig = config
    }
    BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
    var sampleSize = 1
    while (
        (bounds.outWidth / (sampleSize * 2) >= targetWidthPx && bounds.outHeight / (sampleSize * 2) >= targetHeightPx) ||
        (bounds.outWidth / sampleSize > targetWidthPx * 2) || (bounds.outHeight / sampleSize > targetHeightPx * 2)
    ) {
        sampleSize *= 2
    }
    while (max(1, bounds.outWidth / sampleSize).toLong() * max(1, bounds.outHeight / sampleSize) * bytesPerPixel > perImageCapBytes) {
        sampleSize *= 2
    }
    return BitmapFactory.decodeFile(
        sourceFile.absolutePath,
        BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = config
        },
    )
}
