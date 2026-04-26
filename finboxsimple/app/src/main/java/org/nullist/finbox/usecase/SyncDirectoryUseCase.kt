package org.nullist.finbox.usecase

import org.nullist.finbox.domain.event.DomainEvent
import org.nullist.finbox.domain.gateway.FileSnapshot
import org.nullist.finbox.domain.gateway.FileSystemGateway
import org.nullist.finbox.domain.model.CommandResult
import org.nullist.finbox.domain.model.DomainError
import org.nullist.finbox.domain.model.then
import org.nullist.finbox.domain.repository.WatchedDirectoryRepository
import org.nullist.finbox.domain.vo.FilePath
import javax.inject.Inject

class SyncDirectoryUseCase @Inject constructor(
    private val repository: WatchedDirectoryRepository,
    private val gateway: FileSystemGateway
) {
    suspend fun execute(id: Long): CommandResult {
        val directory = repository.findById(id)
            ?: return CommandResult.Failure(DomainError.DirectoryNotFound(id))

        val rawSnapshots = try {
            gateway.listImageFiles(directory.path)
        } catch (e: Exception) {
            return CommandResult.Failure(DomainError.FileSystemError(e))
        }

        // Hash optimization: reuse existing hash when lastModified is unchanged
        val existingByName = directory.images.associateBy { it.fileName }
        val snapshots = rawSnapshots.map { raw ->
            val existing = existingByName[raw.fileName]
            if (existing != null && existing.lastModified == raw.lastModified) {
                FileSnapshot(raw.fileName, raw.lastModified, existing.hash, raw.isInFinbox)
            } else {
                val filePath = if (raw.isInFinbox)
                    "${directory.path.finboxPath.value}/${raw.fileName}"
                else
                    "${directory.path.value}/${raw.fileName}"
                FileSnapshot(
                    raw.fileName,
                    raw.lastModified,
                    gateway.computeHash(FilePath(filePath)),
                    raw.isInFinbox
                )
            }
        }

        var result: CommandResult = directory.sync(snapshots)
        result = resolveBitComparisons(result)
        if (result !is CommandResult.Success) return result

        return try {
            executeEvents(result.events)
            val saved = repository.save(result.directory)
            CommandResult.Success(saved, result.events)
        } catch (e: Exception) {
            CommandResult.Failure(DomainError.FileSystemError(e))
        }
    }

    private suspend fun resolveBitComparisons(initial: CommandResult): CommandResult {
        var result = initial
        while (true) {
            val pending = (result as? CommandResult.Success)
                ?.events?.filterIsInstance<DomainEvent.BitComparisonNeeded>()
                ?.takeIf { it.isNotEmpty() } ?: break

            for (event in pending) {
                val areSame = gateway.readBytes(event.path1)
                    .contentEquals(gateway.readBytes(event.path2))
                result = result.then { it.applyBitComparisonResult(event.image1Id, event.image2Id, areSame) }
                if (result is CommandResult.Failure) return result
            }
        }
        return result
    }

    private suspend fun executeEvents(events: List<DomainEvent>) {
        for (event in events) {
            when (event) {
                is DomainEvent.ImageMovedToFinbox -> {
                    gateway.createFinboxFolder(event.directoryPath)
                    gateway.moveToFinbox(event.directoryPath, event.fileName)
                }
                is DomainEvent.ImageRestoredFromFinbox ->
                    gateway.restoreFromFinbox(event.directoryPath, event.fileName)
                is DomainEvent.ImageDeleted ->
                    gateway.deleteFile(event.filePath)
                is DomainEvent.FinboxFolderEmpty ->
                    gateway.deleteFinboxFolderIfEmpty(event.directoryPath)
                is DomainEvent.BitComparisonNeeded -> { /* already handled */ }
                is DomainEvent.ConflictDetected -> { /* UI notification only */ }
                is DomainEvent.ConflictResolved -> { /* UI notification only */ }
            }
        }
    }
}
