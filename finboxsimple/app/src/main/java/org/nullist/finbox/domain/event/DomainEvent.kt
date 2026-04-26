package org.nullist.finbox.domain.event

import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FilePath

sealed class DomainEvent {
    data class ImageMovedToFinbox(
        val imageId: Long,
        val fileName: String,
        val directoryPath: DirectoryPath
    ) : DomainEvent()

    data class ImageRestoredFromFinbox(
        val imageId: Long,
        val fileName: String,
        val directoryPath: DirectoryPath
    ) : DomainEvent()

    data class ImageDeleted(
        val imageId: Long,
        val filePath: FilePath,
        val fromFinbox: Boolean
    ) : DomainEvent()

    data class FinboxFolderEmpty(
        val directoryPath: DirectoryPath
    ) : DomainEvent()

    data class BitComparisonNeeded(
        val image1Id: Long,
        val image2Id: Long,
        val path1: FilePath,
        val path2: FilePath
    ) : DomainEvent()

    data class ConflictDetected(
        val image1Id: Long,
        val image2Id: Long
    ) : DomainEvent()

    data class ConflictResolved(
        val imageId: Long
    ) : DomainEvent()
}
