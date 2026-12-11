package com.imagevault.app.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

data class ImportResult(val imported: Int, val failed: Int)

/**
 * Coordinates the private files and the Room metadata so the two stay consistent.
 * All mutating operations share one mutex so an import, a delete and an integrity scan never interleave.
 */
class ImageRepository(
    private val resolver: ContentResolver,
    private val dao: ImageDao,
    private val storage: VaultFileStorage
) {
    private val mutex = Mutex()

    val images: Flow<List<ImageEntity>> = dao.observeAll()

    fun fileFor(image: ImageEntity): File = storage.file(image.fileName)

    /**
     * Imports each URI independently. Per item: copy to a temp file, validate, rename, then insert the row.
     * If the insert fails the new file is removed, so no orphan is left behind.
     */
    suspend fun importImages(uris: List<Uri>): ImportResult = mutex.withLock {
        var imported = 0
        var failed = 0
        for (uri in uris) {
            try {
                importOne(uri)
                imported++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed++ // unreadable, unsupported, revoked, storage full, ...
            }
        }
        ImportResult(imported, failed)
    }

    private suspend fun importOne(uri: Uri) {
        val displayName = queryDisplayName(uri)
        val stored = storage.copyIn(resolver, uri)
        try {
            dao.insert(
                ImageEntity(
                    displayName = displayName,
                    fileName = stored.fileName,
                    dateAdded = System.currentTimeMillis(),
                    mimeType = stored.mimeType,
                    fileSizeBytes = stored.sizeBytes
                )
            )
        } catch (t: Throwable) {
            storage.delete(stored.fileName)
            throw t
        }
    }

    /**
     * Deletes the file first. The row is only removed once the file is really gone, so a failed file
     * deletion is reported (returns false) and the image stays listed instead of being silently lost.
     */
    suspend fun delete(image: ImageEntity): Boolean = mutex.withLock {
        try {
            if (!storage.delete(image.fileName)) return false
            dao.deleteById(image.id)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Integrity scan: drops rows whose file is missing and removes files no row refers to.
     * Skipped entirely if the directory cannot be listed, so an I/O error never wipes the database.
     */
    suspend fun reconcile() = mutex.withLock {
        try {
            storage.cleanTemporaryFiles()
            val onDisk = storage.listStoredFileNames() ?: return@withLock
            val rows = dao.getAll()
            val known = rows.mapTo(HashSet()) { it.fileName }
            rows.filter { it.fileName !in onDisk }.forEach { dao.deleteById(it.id) }
            onDisk.filter { it !in known }.forEach { storage.delete(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Best effort; the gallery already tolerates missing files.
        }
    }

    private suspend fun queryDisplayName(uri: Uri): String = withContext(Dispatchers.IO) {
        val name = try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
        (name?.takeIf { it.isNotBlank() } ?: "Image").take(MAX_NAME_LENGTH)
    }

    private companion object {
        const val MAX_NAME_LENGTH = 120
    }
}
