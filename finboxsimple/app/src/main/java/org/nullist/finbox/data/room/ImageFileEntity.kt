package org.nullist.finbox.data.room

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "image_file",
    primaryKeys = ["directoryId", "localId"],
    foreignKeys = [ForeignKey(
        entity = WatchedDirectoryEntity::class,
        parentColumns = ["id"],
        childColumns = ["directoryId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("directoryId")]
)
data class ImageFileEntity(
    val directoryId: Long,
    val localId: Long,
    val fileName: String,
    val hash: String,
    val lastModified: Long,
    val state: String,
    val previousState: String?,
    val hidden: Boolean
)
