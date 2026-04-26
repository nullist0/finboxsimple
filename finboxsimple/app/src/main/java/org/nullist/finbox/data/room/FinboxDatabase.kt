package org.nullist.finbox.data.room

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [WatchedDirectoryEntity::class, ImageFileEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FinboxDatabase : RoomDatabase() {
    abstract fun watchedDirectoryDao(): WatchedDirectoryDao
}
