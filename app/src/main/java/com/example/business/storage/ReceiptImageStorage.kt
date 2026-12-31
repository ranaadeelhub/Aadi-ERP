package com.example.business.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

data class EmbeddedReceiptFile(
    val originalUri: String,
    val extension: String,
    val mimeType: String,
    val base64Data: String,
)

object ReceiptImageStorage {
    private const val RECEIPTS_DIR = "business_receipts"
    private const val CAMERA_TMP_DIR = "camera_tmp"
    private const val MAX_INLINE_FILE_BYTES = 12 * 1024 * 1024 // 12 MB safety ceiling

    fun receiptsDir(context: Context): File =
        File(context.applicationContext.filesDir, RECEIPTS_DIR).apply { mkdirs() }

    private fun cameraTmpDir(context: Context): File =
        File(context.applicationContext.cacheDir, CAMERA_TMP_DIR).apply { mkdirs() }

    fun createTempCameraFileAndUri(context: Context): Pair<File, Uri> {
        val dir = cameraTmpDir(context)
        val file = File(dir, "cam_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg")
        val uri = FileProvider.getUriForFile(
            context.applicationContext,
            "${context.applicationContext.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    /**
     * Copies a selected gallery image into app-private `filesDir/business_receipts/`
     * preserving original quality and bytes whenever possible so the receipt stays
     * accessible offline, survives gallery cleanup, and can be bundled into `.ffbak`.
     */
    fun persistImageFromUri(context: Context, uriString: String): String {
        val parsed = runCatching { Uri.parse(uriString) }.getOrNull()
        val appCtx = context.applicationContext
        val dir = receiptsDir(appCtx)

        if (parsed?.scheme == "file" && parsed.path != null) {
            val existingFile = File(parsed.path!!)
            if (existingFile.exists() && existingFile.parentFile?.absolutePath == dir.absolutePath) {
                return Uri.fromFile(existingFile).toString()
            }
        } else if (!uriString.contains("://")) {
            val existingFile = File(uriString)
            if (existingFile.exists() && existingFile.parentFile?.absolutePath == dir.absolutePath) {
                return Uri.fromFile(existingFile).toString()
            }
        }

        val ext = if (parsed != null) {
            val mime = runCatching { appCtx.contentResolver.getType(parsed) }.getOrNull()
            val mapped = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            val pathExt = parsed.lastPathSegment?.substringAfterLast('.', "")?.takeIf { it.length in 2..5 }
            (mapped ?: pathExt ?: "jpg").lowercase()
        } else {
            "jpg"
        }

        val dest = File(dir, "rcpt_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext")

        if (parsed != null) {
            val copied = runCatching {
                val input = when (parsed.scheme) {
                    "file" -> parsed.path?.let { FileInputStream(File(it)) }
                    else -> appCtx.contentResolver.openInputStream(parsed)
                }
                input?.use { stream ->
                    FileOutputStream(dest).use { out ->
                        stream.copyTo(out)
                    }
                    true
                } ?: false
            }.getOrDefault(false)

            if (copied && dest.exists() && dest.length() > 0L) {
                return Uri.fromFile(dest).toString()
            }

            // Fallback bitmap decode + high-quality JPEG write
            val bmp = runCatching {
                appCtx.contentResolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) {
                val jpgDest = File(dir, "rcpt_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg")
                FileOutputStream(jpgDest).use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
                bmp.recycle()
                if (dest.exists()) dest.delete()
                return Uri.fromFile(jpgDest).toString()
            }
        }

        return uriString
    }

    fun persistCapturedPhoto(context: Context, tempFile: File): String {
        if (!tempFile.exists() || tempFile.length() == 0L) {
            error("Captured photo file is empty or missing")
        }
        val dest = File(
            receiptsDir(context),
            "rcpt_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
        )
        tempFile.inputStream().use { input ->
            FileOutputStream(dest).use { out ->
                input.copyTo(out)
            }
        }
        runCatching { tempFile.delete() }
        return Uri.fromFile(dest).toString()
    }

    fun resolveLocalFile(uriOrPath: String?): File? {
        if (uriOrPath.isNullOrBlank()) return null
        val parsed = runCatching { Uri.parse(uriOrPath) }.getOrNull()
        val candidate = when {
            parsed?.scheme == "file" && !parsed.path.isNullOrBlank() -> File(parsed.path!!)
            !uriOrPath.contains("://") -> File(uriOrPath)
            else -> null
        }
        return candidate?.takeIf { it.exists() && it.length() > 0L }
    }

    fun encodeReceiptFileToBase64(context: Context, uriOrPath: String): EmbeddedReceiptFile? {
        if (uriOrPath.isBlank()) return null
        val appCtx = context.applicationContext
        val localFile = resolveLocalFile(uriOrPath)
        val parsed = runCatching { Uri.parse(uriOrPath) }.getOrNull()

        val bytes: ByteArray? = when {
            localFile != null && localFile.length() <= MAX_INLINE_FILE_BYTES -> {
                runCatching { localFile.readBytes() }.getOrNull()
            }
            parsed != null && parsed.scheme == "content" -> {
                runCatching {
                    appCtx.contentResolver.openInputStream(parsed)?.use { stream ->
                        val buffer = ByteArrayOutputStream()
                        val chunk = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val read = stream.read(chunk)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_INLINE_FILE_BYTES) return@use null
                            buffer.write(chunk, 0, read)
                        }
                        buffer.toByteArray()
                    }
                }.getOrNull()
            }
            else -> null
        }

        if (bytes == null || bytes.isEmpty()) return null
        val ext = (localFile?.extension?.takeIf { it.isNotBlank() }
            ?: parsed?.lastPathSegment?.substringAfterLast('.', "")?.takeIf { it.length in 2..5 }
            ?: "jpg").lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "image/jpeg"
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return EmbeddedReceiptFile(
            originalUri = uriOrPath,
            extension = ext,
            mimeType = mime,
            base64Data = encoded,
        )
    }

    fun restoreReceiptFileFromBase64(context: Context, extension: String, base64Data: String): String? {
        if (base64Data.isBlank()) return null
        val bytes = runCatching {
            com.example.data.security.SecurityManager.decodeBase64Flexible(base64Data)
        }.getOrNull() ?: return null
        if (bytes.isEmpty()) return null
        val cleanExt = extension.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "jpg" }.lowercase()
        val dest = File(
            receiptsDir(context),
            "rcpt_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$cleanExt"
        )
        return runCatching {
            FileOutputStream(dest).use { it.write(bytes) }
            Uri.fromFile(dest).toString()
        }.getOrNull()
    }
}
