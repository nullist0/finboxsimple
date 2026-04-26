package org.nullist.finbox.usecase

import org.nullist.finbox.domain.gateway.FileSystemGateway
import org.nullist.finbox.domain.vo.DirectoryPath
import javax.inject.Inject

class HasDirectoryHistoryUseCase @Inject constructor(
    private val gateway: FileSystemGateway
) {
    suspend fun execute(path: DirectoryPath): Boolean = try {
        gateway.listImageFiles(path).any { it.isInFinbox }
    } catch (e: Exception) {
        false
    }
}
