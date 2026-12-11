package com.imagevault.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Metadata for one vaulted image. The bytes live in app-private storage, never in the database. */
@Entity(tableName = "images", indices = [Index(value = ["fileName"], unique = true)])
data class ImageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** User-facing name, taken from the picker (may be non-unique). */
    val displayName: String,
    /** Unique app-generated filename inside the vault directory (not a path). */
    val fileName: String,
    /** Epoch milliseconds when the image was imported. */
    val dateAdded: Long,
    val mimeType: String?,
    val fileSizeBytes: Long?
)
