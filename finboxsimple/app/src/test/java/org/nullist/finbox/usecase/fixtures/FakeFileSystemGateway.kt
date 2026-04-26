package org.nullist.finbox.usecase.fixtures

import org.nullist.finbox.domain.gateway.FileSystemGateway
import org.nullist.finbox.domain.gateway.RawFileSnapshot
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FileHash
import org.nullist.finbox.domain.vo.FilePath
import org.nullist.finbox.usecase.MoveCollisionException

class FakeFileSystemGateway : FileSystemGateway {
    var rawSnapshots: List<RawFileSnapshot> = emptyList()
    var listException: Exception? = null
    var fsOperationException: Exception? = null
    var throwMoveCollisionOnce: Boolean = false
    private var collisionThrown = false

    var computeHashFn: suspend (FilePath) -> FileHash = { FileHash(it.fileName) }
    var readBytesFn: suspend (FilePath) -> ByteArray = { byteArrayOf() }
    var computeHashCallCount = 0

    val movedToFinbox = mutableListOf<Pair<DirectoryPath, String>>()
    val restoredFromFinbox = mutableListOf<Pair<DirectoryPath, String>>()
    val deletedFiles = mutableListOf<FilePath>()
    val finboxFoldersCreated = mutableListOf<DirectoryPath>()
    val finboxFoldersDeleted = mutableListOf<DirectoryPath>()
    val movedFiles = mutableListOf<Pair<FilePath, FilePath>>()
    val existingFiles = mutableSetOf<FilePath>()

    private fun failIfConfigured() {
        fsOperationException?.let { throw it }
    }

    private fun throwCollisionIfConfigured(fileName: String) {
        if (throwMoveCollisionOnce && !collisionThrown) {
            collisionThrown = true
            throw MoveCollisionException(fileName)
        }
    }

    override suspend fun listImageFiles(directory: DirectoryPath): List<RawFileSnapshot> {
        listException?.let { throw it }
        return rawSnapshots
    }

    override suspend fun moveToFinbox(directory: DirectoryPath, fileName: String) {
        throwCollisionIfConfigured(fileName)
        failIfConfigured()
        movedToFinbox += directory to fileName
    }

    override suspend fun restoreFromFinbox(directory: DirectoryPath, fileName: String) {
        throwCollisionIfConfigured(fileName)
        failIfConfigured()
        restoredFromFinbox += directory to fileName
    }

    override suspend fun deleteFile(path: FilePath) {
        failIfConfigured()
        deletedFiles += path
    }

    override suspend fun hasNomedia(directory: DirectoryPath): Boolean = false

    override suspend fun createFinboxFolder(directory: DirectoryPath) {
        failIfConfigured()
        finboxFoldersCreated += directory
    }

    override suspend fun deleteFinboxFolderIfEmpty(directory: DirectoryPath) {
        failIfConfigured()
        finboxFoldersDeleted += directory
    }

    override suspend fun readBytes(path: FilePath): ByteArray = readBytesFn(path)

    override suspend fun computeHash(path: FilePath): FileHash {
        computeHashCallCount++
        return computeHashFn(path)
    }

    override suspend fun fileExists(path: FilePath): Boolean = path in existingFiles

    override suspend fun moveFile(src: FilePath, dst: FilePath) {
        failIfConfigured()
        movedFiles += src to dst
    }
}
