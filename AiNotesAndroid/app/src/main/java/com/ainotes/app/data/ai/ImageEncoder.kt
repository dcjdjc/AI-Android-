package com.ainotes.app.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageEncoder {

    private const val MAX_DIMENSION_PX = 1600
    private const val JPEG_QUALITY = 85

    suspend fun encodeUriToJpegBase64(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                } ?: return@withContext Result.failure(IllegalStateException("无法读取所选图片"))

                val srcWidth = bounds.outWidth
                val srcHeight = bounds.outHeight
                if (srcWidth <= 0 || srcHeight <= 0) {
                    return@withContext Result.failure(IllegalStateException("图片格式无效或已损坏"))
                }

                var sampleSize = 1
                while (srcWidth / sampleSize > MAX_DIMENSION_PX * 2 ||
                    srcHeight / sampleSize > MAX_DIMENSION_PX * 2
                ) {
                    sampleSize *= 2
                }

                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                } ?: return@withContext Result.failure(IllegalStateException("图片解码失败"))

                val scaled = scaleDownIfNeeded(decoded)
                if (scaled !== decoded) {
                    decoded.recycle()
                }

                encodeBitmapInternal(scaled)
            } catch (e: Exception) {
                Result.failure(IllegalStateException("图片处理失败：${e.localizedMessage ?: e.javaClass.simpleName}"))
            }
        }

    suspend fun encodeBitmapToJpegBase64(bitmap: Bitmap): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val scaled = scaleDownIfNeeded(bitmap)
                val result = encodeBitmapInternal(scaled)
                if (scaled !== bitmap) {
                    scaled.recycle()
                }
                result
            } catch (e: Exception) {
                Result.failure(IllegalStateException("手写画板导出失败：${e.localizedMessage ?: e.javaClass.simpleName}"))
            }
        }

    private fun encodeBitmapInternal(bitmap: Bitmap): Result<String> {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
        bitmap.recycle()
        val base64 = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        return Result.success(base64)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= MAX_DIMENSION_PX) return bitmap
        val ratio = MAX_DIMENSION_PX.toFloat() / longest.toFloat()
        val targetWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }
}
