package org.nullist.finbox.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.nullist.finbox.domain.gateway.FileSystemGateway
import org.nullist.finbox.domain.gateway.RawFileSnapshot
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FileHash
import org.nullist.finbox.domain.vo.FilePath
import org.nullist.finbox.domain.vo.ImageFormat
import org.nullist.finbox.usecase.MoveCollisionException
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidFileSystemGateway @Inject constructor() : FileSystemGateway {

    override suspend fun listImageFiles(directory: DirectoryPath): List<RawFileSnapshot> =
        withContext(Dispatchers.IO) {
            val main = listImagesIn(File(directory.value), isInFinbox = false)
            val finboxDir = File(directory.finboxPath.value)
            val hidden = if (finboxDir.isDirectory) listImagesIn(finboxDir, isInFinbox = true) else emptyList()
            main + hidden
        }

    override suspend fun moveToFinbox(directory: DirectoryPath, fileName: String) =
        withContext(Dispatchers.IO) {
            val src = File(directory.value, fileName)
            val dst = File(directory.finboxPath.value, fileName)
            if (dst.exists()) throw MoveCollisionException(fileName)
            if (!src.renameTo(dst)) throw IOException("Failed to move $fileName to .finbox")
        }

    override suspend fun restoreFromFinbox(directory: DirectoryPath, fileName: String) =
        withContext(Dispatchers.IO) {
            val src = File(directory.finboxPath.value, fileName)
            val dst = File(directory.value, fileName)
            if (dst.exists()) throw MoveCollisionException(fileName)
            if (!src.renameTo(dst)) throw IOException("Failed to restore $fileName from .finbox")
        }

    override suspend fun deleteFile(path: FilePath) = withContext(Dispatchers.IO) {
        File(path.value).delete()
        Unit
    }

    override suspend fun hasNomedia(directory: DirectoryPath): Boolean =
        withContext(Dispatchers.IO) { File(directory.value, ".nomedia").exists() }

    override suspend fun createFinboxFolder(directory: DirectoryPath) =
        withContext(Dispatchers.IO) {
            val finboxDir = File(directory.finboxPath.value)
            finboxDir.mkdirs()
            File(finboxDir, ".nomedia").createNewFile()
            Unit
        }

    override suspend fun deleteFinboxFolderIfEmpty(directory: DirectoryPath) =
        withContext(Dispatchers.IO) {
            val finboxDir = File(directory.finboxPath.value)
            if (!finboxDir.isDirectory) return@withContext
            val hasImages = finboxDir.listFiles()?.any { it.isFile && isImageFile(it.name) } ?: false
            if (!hasImages) finboxDir.deleteRecursively()
        }

    override suspend fun fileExists(path: FilePath): Boolean =
        withContext(Dispatchers.IO) { File(path.value).exists() }

    override suspend fun moveFile(src: FilePath, dst: FilePath) = withContext(Dispatchers.IO) {
        if (File(dst.value).exists()) throw MoveCollisionException(dst.fileName)
        if (!File(src.value).renameTo(File(dst.value))) throw IOException("Failed to move ${src.fileName}")
    }

    override suspend fun readBytes(path: FilePath): ByteArray =
        withContext(Dispatchers.IO) { File(path.value).readBytes() }

    override suspend fun computeHash(path: FilePath): FileHash =
        withContext(Dispatchers.IO) {
            val digest = MessageDigest.getInstance("MD5")
            File(path.value).inputStream().buffered().use { stream ->
                val buffer = ByteArray(8192)
                var read: Int
                while (stream.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                }
            }
            FileHash(digest.digest().joinToString("") { "%02x".format(it) })
        }

    private fun listImagesIn(dir: File, isInFinbox: Boolean): List<RawFileSnapshot> =
        dir.listFiles()
            ?.filter { it.isFile && isImageFile(it.name) }
            ?.map { RawFileSnapshot(it.name, it.lastModified(), isInFinbox) }
            ?: emptyList()

    private fun isImageFile(name: String): Boolean =
        ImageFormat.fromExtension(name.substringAfterLast('.', "")) != null
}
