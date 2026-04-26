package org.nullist.finbox.usecase

import org.nullist.finbox.domain.event.DomainEvent
import org.nullist.finbox.domain.gateway.FileSnapshot
import org.nullist.finbox.domain.gateway.FileSystemGateway
import org.nullist.finbox.domain.model.CommandResult
import org.nullist.finbox.domain.model.DomainError
import org.nullist.finbox.domain.model.WatchedDirectory
import org.nullist.finbox.domain.model.then
import org.nullist.finbox.domain.repository.WatchedDirectoryRepository
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FilePath
import javax.inject.Inject

class RegisterDirectoryUseCase @Inject constructor(
    private val repository: WatchedDirectoryRepository,
    private val gateway: FileSystemGateway
) {
    suspend fun execute(path: DirectoryPath, startFresh: Boolean = false): CommandResult {
        if (repository.existsByPath(path)) {
            return CommandResult.Failure(DomainError.DuplicateDirectory(path))
        }

        if (startFresh) {
            val existing = try { gateway.listImageFiles(path) } catch (e: Exception) { emptyList() }
            for (file in existing.filter { it.isInFinbox }) {
                try { gateway.restoreFromFinbox(path, file.fileName) } catch (e: Exception) { /* collision: skip */ }
            }
            gateway.deleteFinboxFolderIfEmpty(path)
        }

        val rawSnapshots = try {
            gateway.listImageFiles(path)
        } catch (e: Exception) {
            return CommandResult.Failure(DomainError.InvalidPath(path, e.message ?: ""))
        }

        val snapshots = rawSnapshots.map { raw ->
            val filePath = if (raw.isInFinbox)
                "${path.finboxPath.value}/${raw.fileName}"
            else
                "${path.value}/${raw.fileName}"
            FileSnapshot(raw.fileName, raw.lastModified, gateway.computeHash(FilePath(filePath)), raw.isInFinbox)
        }

        val initial = WatchedDirectory(id = 0L, path = path, images = emptyList())
        var result: CommandResult = snapshots.fold(
            CommandResult.Success(initial, emptyList()) as CommandResult
        ) { acc, snap -> acc.then { it.registerImage(snap) } }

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
