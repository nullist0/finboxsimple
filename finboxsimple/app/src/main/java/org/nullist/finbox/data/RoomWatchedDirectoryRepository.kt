package org.nullist.finbox.data

import androidx.room.withTransaction
import org.nullist.finbox.data.room.FinboxDatabase
import org.nullist.finbox.data.room.ImageFileEntity
import org.nullist.finbox.data.room.WatchedDirectoryEntity
import org.nullist.finbox.data.room.WatchedDirectoryWithImages
import org.nullist.finbox.domain.model.ImageFile
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.domain.model.WatchedDirectory
import org.nullist.finbox.domain.repository.WatchedDirectoryRepository
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FileHash
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomWatchedDirectoryRepository @Inject constructor(
    private val db: FinboxDatabase
) : WatchedDirectoryRepository {

    private val dao get() = db.watchedDirectoryDao()

    override suspend fun findById(id: Long): WatchedDirectory? =
        dao.findById(id)?.toDomain()

    override suspend fun findByPath(path: DirectoryPath): WatchedDirectory? =
        dao.findByPath(path.value)?.toDomain()

    override suspend fun findAll(): List<WatchedDirectory> =
        dao.findAll().map { it.toDomain() }

    override suspend fun save(directory: WatchedDirectory): WatchedDirectory =
        db.withTransaction {
            val dirId = if (directory.id == 0L) {
                dao.insertDirectory(WatchedDirectoryEntity(path = directory.path.value))
            } else {
                dao.updateDirectory(WatchedDirectoryEntity(id = directory.id, path = directory.path.value))
                directory.id
            }

            val existing = dao.getImageLocalIds(dirId).toSet()
            val updated = directory.images.map { it.id }.toSet()
            val toDelete = (existing - updated).toList()

            if (toDelete.isNotEmpty()) dao.deleteImages(dirId, toDelete)
            dao.insertOrReplaceImages(directory.images.map { it.toEntity(dirId) })
            directory.copy(id = dirId)
        }

    override suspend fun delete(id: Long) = dao.deleteDirectory(id)

    override suspend fun existsByPath(path: DirectoryPath): Boolean =
        dao.existsByPath(path.value)

    private fun WatchedDirectoryWithImages.toDomain() = WatchedDirectory(
        id = directory.id,
        path = DirectoryPath(directory.path),
        images = images.map { it.toDomain() }
    )

    private fun ImageFileEntity.toDomain() = ImageFile(
        id = localId,
        fileName = fileName,
        hash = FileHash(hash),
        lastModified = lastModified,
        state = ImageFileState.valueOf(state),
        previousState = previousState?.let { ImageFileState.valueOf(it) },
        hidden = hidden
    )

    private fun ImageFile.toEntity(directoryId: Long) = ImageFileEntity(
        directoryId = directoryId,
        localId = id,
        fileName = fileName,
        hash = hash.value,
        lastModified = lastModified,
        state = state.name,
        previousState = previousState?.name,
        hidden = hidden
    )
}
