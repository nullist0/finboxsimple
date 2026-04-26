package org.nullist.finbox.domain.model

import org.nullist.finbox.domain.vo.DirectoryPath

sealed class DomainError {
    data class ConflictStateBlocked(val imageId: Long) : DomainError()
    data class DuplicateDirectory(val path: DirectoryPath) : DomainError()
    data class InvalidPath(val path: DirectoryPath, val reason: String = "") : DomainError()
    data class ImageNotFound(val imageId: Long) : DomainError()
    data class DirectoryNotFound(val id: Long) : DomainError()
    data class ConflictNotFound(val imageId: Long) : DomainError()
    data class MoveNameCollision(val fileName: String) : DomainError()
    data class FileSystemError(val cause: Exception) : DomainError()
}
