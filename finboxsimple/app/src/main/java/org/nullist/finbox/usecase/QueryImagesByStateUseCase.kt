package org.nullist.finbox.usecase

import org.nullist.finbox.domain.model.CommandResult
import org.nullist.finbox.domain.model.DomainError
import org.nullist.finbox.domain.model.ImageFile
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.domain.repository.WatchedDirectoryRepository
import javax.inject.Inject

class QueryImagesByStateUseCase @Inject constructor(
    private val repository: WatchedDirectoryRepository
) {
    suspend fun execute(directoryId: Long, state: ImageFileState): Result<List<ImageFile>> {
        val directory = repository.findById(directoryId)
            ?: return Result.failure(DomainException(DomainError.DirectoryNotFound(directoryId)))
        return Result.success(directory.images.filter { it.state == state })
    }
}

class DomainException(val error: DomainError) : Exception(error.toString())
