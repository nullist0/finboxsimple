package org.nullist.finbox.domain.repository

import org.nullist.finbox.domain.model.WatchedDirectory
import org.nullist.finbox.domain.vo.DirectoryPath

interface WatchedDirectoryRepository {
    suspend fun findById(id: Long): WatchedDirectory?
    suspend fun findByPath(path: DirectoryPath): WatchedDirectory?
    suspend fun findAll(): List<WatchedDirectory>
    suspend fun save(directory: WatchedDirectory): WatchedDirectory
    suspend fun delete(id: Long)
    suspend fun existsByPath(path: DirectoryPath): Boolean
}
