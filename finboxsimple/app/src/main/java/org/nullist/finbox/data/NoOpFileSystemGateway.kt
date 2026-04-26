package org.nullist.finbox.data

import org.nullist.finbox.domain.gateway.FileSystemGateway
import org.nullist.finbox.domain.gateway.RawFileSnapshot
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FileHash
import org.nullist.finbox.domain.vo.FilePath
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoOpFileSystemGateway @Inject constructor() : FileSystemGateway {
    override suspend fun listImageFiles(directory: DirectoryPath): List<RawFileSnapshot> = emptyList()
    override suspend fun moveToFinbox(directory: DirectoryPath, fileName: String) = Unit
    override suspend fun restoreFromFinbox(directory: DirectoryPath, fileName: String) = Unit
    override suspend fun deleteFile(path: FilePath) = Unit
    override suspend fun hasNomedia(directory: DirectoryPath): Boolean = false
    override suspend fun createFinboxFolder(directory: DirectoryPath) = Unit
    override suspend fun deleteFinboxFolderIfEmpty(directory: DirectoryPath) = Unit
    override suspend fun readBytes(path: FilePath): ByteArray = byteArrayOf()
    override suspend fun computeHash(path: FilePath): FileHash = FileHash(path.fileName)
    override suspend fun fileExists(path: FilePath): Boolean = false
    override suspend fun moveFile(src: FilePath, dst: FilePath) = Unit
}
