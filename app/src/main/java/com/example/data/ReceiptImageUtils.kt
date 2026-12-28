package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

object ReceiptImageUtils {
    private const val MAX_BASE64_CHARS = 420_000

    fun createTempCameraFile(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "mandat_${System.currentTimeMillis()}.jpg")
    }

    fun uriForFile(context: Context, file: File): Uri {
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, file)
    }

    suspend fun compressUriToBase64(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = decodeBitmapFromUri(context, uri)
                    ?: error("Fotoja nuk mund të lexohej. Provoni një foto tjetër (JPG/PNG).")

                val attempts = listOf(
                    960 to 72,
                    760 to 60,
                    600 to 50,
                    480 to 40,
                    380 to 32,
                    320 to 26
                )
                try {
                    for ((maxDim, quality) in attempts) {
                        val scaled = scaleDownIfNeeded(source, maxDim)
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                        if (scaled !== source) scaled.recycle()
                        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                        if (b64.length <= MAX_BASE64_CHARS) {
                            return@runCatching b64
                        }
                    }
                    error("Fotoja është shumë e madhe. Ju lutem zgjidhni një foto më të lehtë.")
                } finally {
                    if (!source.isRecycled) source.recycle()
                }
            }
        }

    private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver

        // Prefer ImageDecoder on API 28+ (handles HEIC/WebP and EXIF rotation automatically)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val src = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val longest = max(info.size.width, info.size.height)
                    if (longest > 1400) {
                        val ratio = 1400f / longest.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                            (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
            if (decoded != null) return decoded
        }

        // Single-read ByteArray fallback (avoids opening ContentResolver stream twice)
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Fotoja nuk mund të hapej.")
        if (rawBytes.isEmpty()) error("Fotoja është bosh.")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val maxOriginalDim = max(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxOriginalDim > 0 && maxOriginalDim / sampleSize > 1600) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
    }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val width = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }
}
