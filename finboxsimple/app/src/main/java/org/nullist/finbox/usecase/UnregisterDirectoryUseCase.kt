package org.nullist.finbox.usecase

import org.nullist.finbox.domain.event.DomainEvent
import org.nullist.finbox.domain.gateway.FileSystemGateway
import org.nullist.finbox.domain.model.CommandResult
import org.nullist.finbox.domain.model.DomainError
import org.nullist.finbox.domain.repository.WatchedDirectoryRepository
import javax.inject.Inject

class UnregisterDirectoryUseCase @Inject constructor(
    private val repository: WatchedDirectoryRepository,
    private val gateway: FileSystemGateway
) {
    suspend fun execute(id: Long, restoreHidden: Boolean): CommandResult {
        val directory = repository.findById(id)
            ?: return CommandResult.Failure(DomainError.DirectoryNotFound(id))

        val result = directory.unregister(restoreHidden)
        if (result !is CommandResult.Success) return result

        return try {
            for (event in result.events) {
                when (event) {
                    is DomainEvent.ImageRestoredFromFinbox ->
                        gateway.restoreFromFinbox(event.directoryPath, event.fileName)
                    is DomainEvent.ImageDeleted ->
                        gateway.deleteFile(event.filePath)
                    is DomainEvent.FinboxFolderEmpty ->
                        gateway.deleteFinboxFolderIfEmpty(event.directoryPath)
                    else -> { /* not emitted by unregister */ }
                }
            }
            repository.delete(id)
            result
        } catch (e: Exception) {
            CommandResult.Failure(DomainError.FileSystemError(e))
        }
    }
}
