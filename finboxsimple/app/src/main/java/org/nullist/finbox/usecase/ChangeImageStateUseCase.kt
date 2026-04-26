package org.nullist.finbox.usecase

import org.nullist.finbox.domain.event.DomainEvent
import org.nullist.finbox.domain.gateway.FileSystemGateway
import org.nullist.finbox.domain.model.CommandResult
import org.nullist.finbox.domain.model.DomainError
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.domain.repository.WatchedDirectoryRepository
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FilePath
import javax.inject.Inject

class ChangeImageStateUseCase @Inject constructor(
    private val repository: WatchedDirectoryRepository,
    private val gateway: FileSystemGateway
) {
    suspend fun execute(
        directoryId: Long,
        imageId: Long,
        newState: ImageFileState,
        conflictStrategy: MoveConflictStrategy? = null
    ): CommandResult {
        val directory = repository.findById(directoryId)
            ?: return CommandResult.Failure(DomainError.DirectoryNotFound(directoryId))

        val result = directory.changeState(imageId, newState)
        if (result !is CommandResult.Success) return result

        return try {
            for (event in result.events) {
                when (event) {
                    is DomainEvent.ImageMovedToFinbox -> {
                        gateway.createFinboxFolder(event.directoryPath)
                        executeMoveWithStrategy(
                            conflictStrategy,
                            directory = event.directoryPath,
                            fileName = event.fileName,
                            isMovingToFinbox = true,
                            move = { gateway.moveToFinbox(event.directoryPath, event.fileName) },
                        )
                    }
                    is DomainEvent.ImageRestoredFromFinbox ->
                        executeMoveWithStrategy(
                            conflictStrategy,
                            directory = event.directoryPath,
                            fileName = event.fileName,
                            isMovingToFinbox = false,
                            move = { gateway.restoreFromFinbox(event.directoryPath, event.fileName) },
                        )
                    is DomainEvent.FinboxFolderEmpty ->
                        gateway.deleteFinboxFolderIfEmpty(event.directoryPath)
                    else -> { /* BitComparisonNeeded not emitted by changeState; ConflictDetected/Resolved UI only */ }
                }
            }
            val saved = repository.save(result.directory)
            CommandResult.Success(saved, result.events)
        } catch (e: MoveCollisionException) {
            if (conflictStrategy == null) {
                CommandResult.Failure(DomainError.MoveNameCollision(e.fileName))
            } else {
                CommandResult.Failure(DomainError.FileSystemError(e))
            }
        } catch (e: Exception) {
            CommandResult.Failure(DomainError.FileSystemError(e))
        }
    }

    private suspend fun executeMoveWithStrategy(
        strategy: MoveConflictStrategy?,
        directory: DirectoryPath,
        fileName: String,
        isMovingToFinbox: Boolean,
        move: suspend () -> Unit,
    ) {
        try {
            move()
        } catch (e: MoveCollisionException) {
            when (strategy) {
                MoveConflictStrategy.OVERWRITE -> {
                    val dstPath = if (isMovingToFinbox)
                        FilePath("${directory.finboxPath.value}/$fileName")
                    else
                        FilePath("${directory.value}/$fileName")
                    gateway.deleteFile(dstPath)
                    move()
                }
                MoveConflictStrategy.RENAME -> {
                    val srcPath = if (isMovingToFinbox)
                        FilePath("${directory.value}/$fileName")
                    else
                        FilePath("${directory.finboxPath.value}/$fileName")
                    val dstDir = if (isMovingToFinbox) directory.finboxPath else directory
                    val newName = generateNonCollidingName(fileName, dstDir)
                    gateway.moveFile(srcPath, FilePath("${dstDir.value}/$newName"))
                }
                null -> throw MoveCollisionException(fileName)
            }
        }
    }

    private suspend fun generateNonCollidingName(fileName: String, dstDir: DirectoryPath): String {
        val dot = fileName.lastIndexOf('.')
        val base = if (dot >= 0) fileName.substring(0, dot) else fileName
        val ext = if (dot >= 0) fileName.substring(dot) else ""
        var n = 1
        while (true) {
            val candidate = "$base($n)$ext"
            if (!gateway.fileExists(FilePath("${dstDir.value}/$candidate"))) return candidate
            n++
        }
    }
}


// Thrown by FileSystemGateway implementations when a destination file already exists
class MoveCollisionException(val fileName: String) : Exception("Move collision: $fileName")
