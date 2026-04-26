package org.nullist.finbox.data.room

import androidx.room.Embedded
import androidx.room.Relation

data class WatchedDirectoryWithImages(
    @Embedded val directory: WatchedDirectoryEntity,
    @Relation(parentColumn = "id", entityColumn = "directoryId")
    val images: List<ImageFileEntity>
)
