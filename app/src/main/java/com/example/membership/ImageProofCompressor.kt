package com.example.membership

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class CompressedProof(
    val base64Data: String,
    val previewBytes: ByteArray,
    val approxSizeKb: Int,
)

/**
 * Compresses payment proof screenshots picked via the zero-permission Android Photo Picker
 * into compact JPEG Base64 strings capped well within Firestore's Spark-Plan document limits.
 */
object ImageProofCompressor {

    private const val MAX_DIMENSION_PX = 960

    suspend fun compressFromUri(context: Context, uri: Uri): Result<CompressedProof> =
        withContext(Dispatchers.IO) {
            try {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("Could not read selected image."))
                }

                var sampleSize = 1
                val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
                while (maxSide / sampleSize > MAX_DIMENSION_PX * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext Result.failure(IllegalArgumentException("Unable to decode image."))

                var working = scaleDown(decoded, MAX_DIMENSION_PX)
                if (working !== decoded) decoded.recycle()

                var quality = 78
                var finalBytes: ByteArray
                var finalBase64: String
                while (true) {
                    val out = ByteArrayOutputStream()
                    working.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    finalBytes = out.toByteArray()
                    finalBase64 = Base64.encodeToString(finalBytes, Base64.NO_WRAP)
                    if (finalBase64.length <= MembershipConstants.MAX_PROOF_BASE64_CHARS) break
                    if (quality > 34) {
                        quality -= 12
                    } else if (max(working.width, working.height) > 520) {
                        val smaller = scaleDown(working, (max(working.width, working.height) * 0.75f).toInt())
                        if (smaller !== working) working.recycle()
                        working = smaller
                        quality = 62
                    } else {
                        break
                    }
                }
                working.recycle()

                if (finalBase64.length > MembershipConstants.MAX_PROOF_BASE64_CHARS) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Screenshot is too large. Please pick a smaller image.")
                    )
                }

                Result.success(
                    CompressedProof(
                        base64Data = finalBase64,
                        previewBytes = finalBytes,
                        approxSizeKb = (finalBytes.size / 1024).coerceAtLeast(1),
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun decodeBase64(base64Data: String): Bitmap? = try {
        val bytes = Base64.decode(base64Data, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }
}
