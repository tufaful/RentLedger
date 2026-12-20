package com.example.core.storage

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import java.io.File
import java.util.UUID

/**
 * Copies user-selected images from temporary Photo Picker URIs into app-private
 * directories (`filesDir/attachments` or `filesDir/receipts`) so images remain
 * readable across restarts and are automatically bundled into `.rledger` backups.
 */
object AttachmentStorage {

    private const val MAX_FILE_BYTES = 10L * 1024L * 1024L // 10 MB guard
    private val ALLOWED_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic", "heif")

    enum class Bucket(val folderName: String) {
        ATTACHMENTS("attachments"),
        RECEIPTS("receipts")
    }

    /**
     * Copies [sourceUri] into the specified internal [bucket] and returns a
     * `file://` URI string pointing at the persisted copy. If [sourceUri] is
     * already stored inside app files, returns it unchanged.
     */
    fun persistImageUri(
        context: Context,
        sourceUri: Uri,
        bucket: Bucket
    ): String? {
        val raw = sourceUri.toString()
        val bucketDir = File(context.filesDir, bucket.folderName).apply { mkdirs() }
        val canonicalBucket = bucketDir.canonicalPath + File.separator

        if (sourceUri.scheme == "file") {
            val existing = sourceUri.path?.let { File(it) }
            if (existing != null && existing.exists() &&
                existing.canonicalPath.startsWith(canonicalBucket)
            ) {
                return existing.toURI().toString()
            }
        }

        val mime = runCatching { context.contentResolver.getType(sourceUri) }.getOrNull()
        val detectedExt = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            ?.lowercase()
            ?.takeIf { it in ALLOWED_EXTENSIONS }
            ?: "jpg"

        val targetFile = File(bucketDir, "${UUID.randomUUID()}.$detectedExt")
        if (!targetFile.canonicalPath.startsWith(canonicalBucket)) {
            return null
        }

        return try {
            val copied = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                targetFile.outputStream().use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_FILE_BYTES) {
                            throw IllegalStateException("Image exceeds 10 MB limit")
                        }
                        output.write(buffer, 0, read)
                    }
                    total > 0L
                }
            } ?: false
            if (copied) {
                targetFile.toURI().toString()
            } else {
                targetFile.delete()
                null
            }
        } catch (_: Exception) {
            targetFile.delete()
            // Do not keep a broken temporary URI; return null so caller can notify user.
            null
        }
    }

    /**
     * Resolves a stored URI string into a readable URI only if valid (internal file
     * or content URI). Returns null for blank or missing internal files.
     */
    fun isReadable(context: Context, uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val file = uri.path?.let { File(it) } ?: return@runCatching false
                val filesRoot = context.filesDir.canonicalPath + File.separator
                file.exists() && file.canonicalPath.startsWith(filesRoot)
            } else {
                uri.scheme == "content"
            }
        }.getOrDefault(false)
    }
}
