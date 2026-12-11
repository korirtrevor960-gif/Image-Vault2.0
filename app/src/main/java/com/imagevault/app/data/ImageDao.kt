package com.imagevault.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ImageDao {
    @Query("SELECT * FROM images ORDER BY dateAdded DESC, id DESC")
    fun observeAll(): Flow<List<ImageEntity>>

    @Query("SELECT * FROM images")
    suspend fun getAll(): List<ImageEntity>

    @Insert
    suspend fun insert(image: ImageEntity): Long

    @Query("DELETE FROM images WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
