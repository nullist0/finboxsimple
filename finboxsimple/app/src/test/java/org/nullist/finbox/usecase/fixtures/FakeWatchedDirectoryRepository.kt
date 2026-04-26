package org.nullist.finbox.usecase.fixtures

import org.nullist.finbox.domain.model.WatchedDirectory
import org.nullist.finbox.domain.repository.WatchedDirectoryRepository
import org.nullist.finbox.domain.vo.DirectoryPath

class FakeWatchedDirectoryRepository : WatchedDirectoryRepository {
    private val store = mutableMapOf<Long, WatchedDirectory>()
    private var nextId = 1L
    var lastSaved: WatchedDirectory? = null
    val deletedIds = mutableListOf<Long>()

    override suspend fun findById(id: Long): WatchedDirectory? = store[id]
    override suspend fun findByPath(path: DirectoryPath): WatchedDirectory? =
        store.values.find { it.path == path }
    override suspend fun findAll(): List<WatchedDirectory> = store.values.toList()
    override suspend fun save(directory: WatchedDirectory): WatchedDirectory {
        val toSave = if (directory.id == 0L) directory.copy(id = nextId++) else directory
        store[toSave.id] = toSave
        lastSaved = toSave
        return toSave
    }
    override suspend fun delete(id: Long) {
        store.remove(id)
        deletedIds += id
    }
    override suspend fun existsByPath(path: DirectoryPath): Boolean =
        store.values.any { it.path == path }

    fun addDirectory(directory: WatchedDirectory) {
        store[directory.id] = directory
    }
}
