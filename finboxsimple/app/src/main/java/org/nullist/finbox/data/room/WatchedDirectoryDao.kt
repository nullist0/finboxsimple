package org.nullist.finbox.data.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update

@Dao
interface WatchedDirectoryDao {
    @Transaction
    @Query("SELECT * FROM watched_directory WHERE id = :id")
    suspend fun findById(id: Long): WatchedDirectoryWithImages?

    @Transaction
    @Query("SELECT * FROM watched_directory WHERE path = :path")
    suspend fun findByPath(path: String): WatchedDirectoryWithImages?

    @Transaction
    @Query("SELECT * FROM watched_directory")
    suspend fun findAll(): List<WatchedDirectoryWithImages>

    @Insert
    suspend fun insertDirectory(entity: WatchedDirectoryEntity): Long

    @Update
    suspend fun updateDirectory(entity: WatchedDirectoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplaceImages(entities: List<ImageFileEntity>)

    @Query("SELECT localId FROM image_file WHERE directoryId = :directoryId")
    suspend fun getImageLocalIds(directoryId: Long): List<Long>

    @Query("DELETE FROM image_file WHERE directoryId = :directoryId AND localId IN (:localIds)")
    suspend fun deleteImages(directoryId: Long, localIds: List<Long>)

    @Query("DELETE FROM watched_directory WHERE id = :id")
    suspend fun deleteDirectory(id: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM watched_directory WHERE path = :path)")
    suspend fun existsByPath(path: String): Boolean
}
