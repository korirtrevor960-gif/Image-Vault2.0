package com.imagevault.app.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/** Thrown when the selected item is not a decodable image. */
class UnsupportedImageException : IOException("Not a readable image")

data class StoredFile(val fileName: String, val sizeBytes: Long, val mimeType: String)

/**
 * Owns the private vault directory (filesDir/vault). Files are written to a temporary ".part" file,
 * validated, and only then renamed to their final app-generated name.
 *
 * NOTE: files are stored unencrypted (v1). They are protected only by Android's app sandbox.
 */
class VaultFileStorage(context: Context) {

    private val dir = File(context.applicationContext.filesDir, "vault")

    private fun ensureDir() {
        if (!dir.isDirectory && !dir.mkdirs() && !dir.isDirectory) {
            throw IOException("Cannot create vault directory")
        }
    }

    /** Copies the picked item into the vault. On any failure the temporary file is removed. */
    suspend fun copyIn(resolver: ContentResolver, uri: Uri): StoredFile = withContext(Dispatchers.IO) {
        ensureDir()
        val baseName = UUID.randomUUID().toString()
        val temp = File(dir, baseName + TEMP_SUFFIX)
        try {
            val input = resolver.openInputStream(uri) ?: throw IOException("Cannot open selected image")
            var size = 0L
            input.use { source ->
                FileOutputStream(temp).use { out ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        ensureActive()
                        val read = source.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        size += read
                    }
                    out.fd.sync()
                }
            }

            // Validate by content, not by extension: only bounds are decoded, never the full bitmap.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temp.path, bounds)
            val mime = bounds.outMimeType
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || mime == null) {
                throw UnsupportedImageException()
            }

            val finalName = baseName + "." + extensionFor(mime)
            if (!temp.renameTo(File(dir, finalName))) throw IOException("Could not store image")
            StoredFile(finalName, size, mime)
        } catch (t: Throwable) {
            temp.delete()
            throw t
        }
    }

    /** Resolves a stored filename to a File. Rejects anything that is not a plain generated name. */
    fun file(fileName: String): File {
        require(SAFE_NAME.matches(fileName)) { "Invalid vault file name" }
        return File(dir, fileName)
    }

    /** True if the file no longer exists afterwards (already missing counts as success). */
    suspend fun delete(fileName: String): Boolean = withContext(Dispatchers.IO) {
        val f = file(fileName)
        !f.exists() || f.delete()
    }

    /** Names of completed vault files, or null if the directory could not be listed. */
    suspend fun listStoredFileNames(): Set<String>? = withContext(Dispatchers.IO) {
        ensureDir()
        dir.list()?.filter { !it.endsWith(TEMP_SUFFIX) }?.toSet()
    }

    /** Removes leftover temporary files from interrupted imports. */
    suspend fun cleanTemporaryFiles() = withContext(Dispatchers.IO) {
        dir.listFiles { f -> f.name.endsWith(TEMP_SUFFIX) }?.forEach { it.delete() }
        Unit
    }

    private fun extensionFor(mime: String): String = when (mime.lowercase()) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/heic" -> "heic"
        "image/heif" -> "heif"
        "image/avif" -> "avif"
        "image/bmp" -> "bmp"
        else -> "img"
    }

    private companion object {
        const val TEMP_SUFFIX = ".part"
        const val BUFFER_SIZE = 64 * 1024
        val SAFE_NAME = Regex("^[A-Za-z0-9][A-Za-z0-9._-]*$")
    }
}
