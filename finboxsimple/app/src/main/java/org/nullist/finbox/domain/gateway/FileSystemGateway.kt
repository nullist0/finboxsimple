package org.nullist.finbox.domain.gateway

import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FileHash
import org.nullist.finbox.domain.vo.FilePath

interface FileSystemGateway {
    suspend fun listImageFiles(directory: DirectoryPath): List<RawFileSnapshot>
    suspend fun moveToFinbox(directory: DirectoryPath, fileName: String)
    suspend fun restoreFromFinbox(directory: DirectoryPath, fileName: String)
    suspend fun deleteFile(path: FilePath)
    suspend fun hasNomedia(directory: DirectoryPath): Boolean
    suspend fun createFinboxFolder(directory: DirectoryPath)
    suspend fun deleteFinboxFolderIfEmpty(directory: DirectoryPath)
    suspend fun readBytes(path: FilePath): ByteArray
    suspend fun computeHash(path: FilePath): FileHash
    suspend fun fileExists(path: FilePath): Boolean
    suspend fun moveFile(src: FilePath, dst: FilePath)
}
