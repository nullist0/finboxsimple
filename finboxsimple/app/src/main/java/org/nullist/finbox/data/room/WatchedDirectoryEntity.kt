package org.nullist.finbox.data.room

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watched_directory")
data class WatchedDirectoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val path: String
)
