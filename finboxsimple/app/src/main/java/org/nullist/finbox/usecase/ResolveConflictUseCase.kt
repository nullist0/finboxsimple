package org.nullist.finbox.usecase

import org.nullist.finbox.domain.event.DomainEvent
import org.nullist.finbox.domain.gateway.FileSystemGateway
import org.nullist.finbox.domain.model.CommandResult
import org.nullist.finbox.domain.model.DomainError
import org.nullist.finbox.domain.repository.WatchedDirectoryRepository
import javax.inject.Inject

class ResolveConflictUseCase @Inject constructor(
    private val repository: WatchedDirectoryRepository,
    private val gateway: FileSystemGateway
) {
    suspend fun execute(directoryId: Long, keepImageId: Long): CommandResult {
        val directory = repository.findById(directoryId)
            ?: return CommandResult.Failure(DomainError.DirectoryNotFound(directoryId))

        val result = directory.resolveConflict(keepImageId)
        if (result !is CommandResult.Success) return result

        return try {
            executeEvents(result.events)
            val saved = repository.save(result.directory)
            CommandResult.Success(saved, result.events)
        } catch (e: Exception) {
            CommandResult.Failure(DomainError.FileSystemError(e))
        }
    }

    private suspend fun executeEvents(events: List<DomainEvent>) {
        for (event in events) {
            when (event) {
                is DomainEvent.ImageDeleted -> gateway.deleteFile(event.filePath)
                is DomainEvent.FinboxFolderEmpty -> gateway.deleteFinboxFolderIfEmpty(event.directoryPath)
                is DomainEvent.ConflictResolved -> { /* UI notification only */ }
                else -> { /* not emitted by resolveConflict */ }
            }
        }
    }
}
