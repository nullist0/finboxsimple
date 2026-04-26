package org.nullist.finbox.usecase

import org.nullist.finbox.domain.model.WatchedDirectory
import org.nullist.finbox.domain.repository.WatchedDirectoryRepository
import javax.inject.Inject

class QueryDirectoriesUseCase @Inject constructor(
    private val repository: WatchedDirectoryRepository
) {
    suspend fun execute(): List<WatchedDirectory> = repository.findAll()
}
