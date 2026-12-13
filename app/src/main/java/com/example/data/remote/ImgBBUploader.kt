package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.max

/**
 * External image upload pipeline (zero Firebase Storage):
 * Photo Picker Uri -> EXIF orientation check + 2-pass Bitmap downsample & JPEG compression -> ImgBB HTTPS upload -> HTTPS URL.
 */
class ImgBBUploader {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(35, TimeUnit.SECONDS)
        .build()

    fun isConfigured(): Boolean {
        val apiKey = BuildConfig.IMGBB_API_KEY.trim()
        return apiKey.isNotEmpty() && !apiKey.startsWith("MY_")
    }

    suspend fun checkHealth(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.IMGBB_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey.startsWith("MY_")) {
            return@withContext false to "IMGBB_API_KEY কনফিগার করা হয়নি (Secrets প্যানেলে যুক্ত করুন)"
        }
        try {
            val probeReq = Request.Builder()
                .url("https://api.imgbb.com/1/upload")
                .head()
                .build()
            client.newCall(probeReq).execute().use { resp ->
                if (resp.code in 200..499) {
                    true to "ImgBB কী সক্রিয় ও সার্ভার সংযোগযোগ্য (HTTP ${resp.code})"
                } else {
                    false to "ImgBB সার্ভার থেকে অপ্রত্যাশিত সাড়া (HTTP ${resp.code})"
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false to "ImgBB সার্ভার সংযোগ ব্যর্থ: ${e.localizedMessage ?: "নেটওয়ার্ক সমস্যা"}"
        }
    }

    suspend fun uploadImage(context: Context, imageUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val apiKey = BuildConfig.IMGBB_API_KEY.trim()
            if (apiKey.isEmpty() || apiKey.startsWith("MY_")) {
                return@withContext Result.failure(
                    IllegalStateException("ImgBB API Key কনফিগার করা হয়নি। AI Studio Secrets প্যানেলে IMGBB_API_KEY যুক্ত করুন।")
                )
            }

            val compressedBytes = compressUriToJpeg(context, imageUri)
                ?: return@withContext Result.failure(
                    IllegalStateException("নির্বাচিত ছবি পড়া যায়নি। অনুগ্রহ করে অন্য একটি ছবি বেছে নিন।")
                )

            val base64Image = Base64.encodeToString(compressedBytes, Base64.NO_WRAP)
            val body = FormBody.Builder()
                .add("key", apiKey)
                .add("image", base64Image)
                .build()

            val request = Request.Builder()
                .url("https://api.imgbb.com/1/upload")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val responseText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverMsg = runCatching {
                        JSONObject(responseText).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("")
                    return@withContext Result.failure(
                        IllegalStateException(
                            if (serverMsg.isNotBlank()) "ছবি আপলোড ব্যর্থ ($serverMsg)"
                            else "ছবি আপলোড ব্যর্থ হয়েছে (HTTP ${response.code})"
                        )
                    )
                }
                val json = JSONObject(responseText)
                val success = json.optBoolean("success", false)
                if (!success) {
                    val errMsg = json.optJSONObject("error")?.optString("message")
                        ?: "ImgBB আপলোড ত্রুটি"
                    return@withContext Result.failure(IllegalStateException(errMsg))
                }
                val dataObj = json.getJSONObject("data")
                val url = dataObj.optString("display_url")
                    .ifBlank { dataObj.optString("url") }
                if (url.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("আপলোডের পর ছবির URL পাওয়া যায়নি"))
                }
                Result.success(url)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: OutOfMemoryError) {
            Result.failure(IllegalStateException("ছবির আকার অনেক বড় হওয়ায় প্রসেস করা যায়নি। অনুগ্রহ করে ছোট ছবি বেছে নিন।"))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("ছবি আপলোড করা যায়নি: ${e.localizedMessage ?: "নেটওয়ার্ক ত্রুটি"}"))
        }
    }

    private fun compressUriToJpeg(context: Context, uri: Uri): ByteArray? {
        val resolver = context.applicationContext.contentResolver
        val maxDim = 1280

        // Pass 1: Bounds only (prevents OOM on high-megapixel photos)
        val boundsOpts = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: return null

        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var inSampleSize = 1
        while ((rawW / inSampleSize) > maxDim * 2 || (rawH / inSampleSize) > maxDim * 2) {
            inSampleSize *= 2
        }

        // Read EXIF orientation safely before decoding pixels
        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { exifStream ->
                ExifInterface(exifStream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        // Pass 2: Decode downsampled bitmap
        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val oriented = applyExifOrientation(decoded, orientation)

        val scale = if (oriented.width > maxDim || oriented.height > maxDim) {
            maxDim.toFloat() / max(oriented.width, oriented.height).toFloat()
        } else {
            1f
        }
        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                oriented,
                (oriented.width * scale).toInt().coerceAtLeast(1),
                (oriented.height * scale).toInt().coerceAtLeast(1),
                true
            ).also {
                if (it != oriented) oriented.recycle()
            }
        } else {
            oriented
        }

        val baos = ByteArrayOutputStream()
        var quality = 88
        do {
            baos.reset()
            resized.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            quality -= 10
        } while (baos.size() > 900_000 && quality >= 40)

        resized.recycle()
        return baos.toByteArray()
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return try {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated != bitmap) bitmap.recycle()
            rotated
        } catch (_: OutOfMemoryError) {
            bitmap
        }
    }
}

