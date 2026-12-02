package com.saathi.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.FileOutputStream

/**
 * Decoded wallpaper image along with whether the header zone (top 25%) is visually dark,
 * allowing text directly over the wallpaper to pick light or dark ink automatically.
 */
data class WallpaperBitmapResult(
    val imageBitmap: ImageBitmap,
    val isTopDark: Boolean
)

/**
 * Handles persisting, downscaling, deleting, and decoding Grandpa's custom home wallpaper
 * completely locally inside app-private storage so gallery permissions never expire across restarts.
 */
object WallpaperStorage {

    private const val WALLPAPER_DIR_NAME = "home_wallpapers"
    private const val MAX_STORAGE_DIMENSION_PX = 2048
    private const val MAX_RENDER_DIMENSION_PX = 1920

    /**
     * Copies and safely downscales an image picked from the device gallery into internal filesDir.
     * Deletes older stored wallpapers only after the new file is written cleanly.
     */
    fun copyWallpaperToAppStorage(context: Context, sourceUriString: String): String? {
        if (sourceUriString.isBlank()) return null
        val sourceUri = runCatching { Uri.parse(sourceUriString) }.getOrNull() ?: return null
        val wallpapersDir = File(context.filesDir, WALLPAPER_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
        val destFile = File(wallpapersDir, "home_wallpaper_${System.currentTimeMillis()}.jpg")

        val saved = runCatching {
            val scaledBitmap = decodeScaledBitmap(context, sourceUri, MAX_STORAGE_DIMENSION_PX, software = true)
                ?: return@runCatching false
            try {
                FileOutputStream(destFile).use { out ->
                    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
            } finally {
                scaledBitmap.recycle()
            }
            true
        }.getOrDefault(false)

        if (!saved || !destFile.exists() || destFile.length() <= 0L) {
            runCatching { destFile.delete() }
            return null
        }

        // Remove older wallpaper files so storage remains tidy
        wallpapersDir.listFiles()?.forEach { file ->
            if (file.name != destFile.name) {
                runCatching { file.delete() }
            }
        }
        return Uri.fromFile(destFile).toString()
    }

    /**
     * Deletes a previously saved local wallpaper file inside app-private storage.
     */
    fun deleteStoredWallpaper(context: Context, uriString: String?) {
        if (uriString.isNullOrBlank()) return
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val target = uri.path?.let { File(it) } ?: return@runCatching
                val wallpapersDir = File(context.filesDir, WALLPAPER_DIR_NAME)
                if (target.canonicalPath.startsWith(wallpapersDir.canonicalPath)) {
                    target.delete()
                }
            }
        }
    }

    /**
     * Decodes a wallpaper URI (file:// or content://) for display and estimates header-region brightness.
     */
    fun decodeWallpaperWithLuminance(
        context: Context,
        uriString: String,
        maxDimensionPx: Int = MAX_RENDER_DIMENSION_PX
    ): WallpaperBitmapResult? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val bitmap = decodeScaledBitmap(context, uri, maxDimensionPx, software = true) ?: return null
        val isTopDark = estimateTopRegionIsDark(bitmap)
        return WallpaperBitmapResult(
            imageBitmap = bitmap.asImageBitmap(),
            isTopDark = isTopDark
        )
    }

    private fun decodeScaledBitmap(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int,
        software: Boolean
    ): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    if (software) {
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                    val maxSide = maxOf(info.size.width, info.size.height)
                    if (maxSide > maxDimensionPx) {
                        val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * ratio).toInt().coerceAtLeast(1),
                            (info.size.height * ratio).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                var sampleSize = 1
                val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                while (maxSide > 0 && (maxSide / sampleSize) > maxDimensionPx) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
        }.getOrNull()
    }

    private fun estimateTopRegionIsDark(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return false

        val topLimit = (h * 0.28f).toInt().coerceAtLeast(1)
        val stepX = (w / 16).coerceAtLeast(1)
        val stepY = (topLimit / 8).coerceAtLeast(1)

        var totalLum = 0.0
        var samples = 0
        var y = 0
        while (y < topLimit) {
            var x = 0
            while (x < w) {
                val pixel = bitmap.getPixel(x, y)
                val r = Color.red(pixel) / 255.0
                val g = Color.green(pixel) / 255.0
                val b = Color.blue(pixel) / 255.0
                totalLum += (0.2126 * r + 0.7152 * g + 0.0722 * b)
                samples++
                x += stepX
            }
            y += stepY
        }
        val avgLum = if (samples > 0) totalLum / samples else 1.0
        return avgLum < 0.54
    }
}
