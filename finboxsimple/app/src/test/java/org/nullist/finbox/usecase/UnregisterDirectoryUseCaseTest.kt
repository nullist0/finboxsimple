package org.nullist.finbox.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.nullist.finbox.domain.model.CommandResult
import org.nullist.finbox.domain.model.DomainError
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.usecase.fixtures.FakeFileSystemGateway
import org.nullist.finbox.usecase.fixtures.FakeWatchedDirectoryRepository
import org.nullist.finbox.usecase.fixtures.makeDirectory
import org.nullist.finbox.usecase.fixtures.makeImage

class UnregisterDirectoryUseCaseTest {
    private lateinit var repository: FakeWatchedDirectoryRepository
    private lateinit var gateway: FakeFileSystemGateway
    private lateinit var useCase: UnregisterDirectoryUseCase

    @Before
    fun setup() {
        repository = FakeWatchedDirectoryRepository()
        gateway = FakeFileSystemGateway()
        useCase = UnregisterDirectoryUseCase(repository, gateway)
    }

    @Test
    fun `restoreHidden=true 시 숨긴 파일을 부모 폴더로 복원한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", state = ImageFileState.HIDDEN, hidden = true)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(id = 1L, restoreHidden = true)

        assertTrue(result is CommandResult.Success)
        assertTrue(gateway.restoredFromFinbox.any { it.second == "photo.jpg" })
    }

    @Test
    fun `restoreHidden=false 시 숨긴 파일을 물리 삭제한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", state = ImageFileState.HIDDEN, hidden = true)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(id = 1L, restoreHidden = false)

        assertTrue(result is CommandResult.Success)
        assertTrue(gateway.deletedFiles.isNotEmpty())
    }

    @Test
    fun `해제 후 디렉토리 레코드를 DB에서 삭제한다`() = runTest {
        val dir = makeDirectory(id = 1L)
        repository.addDirectory(dir)

        useCase.execute(id = 1L, restoreHidden = true)

        assertTrue(repository.deletedIds.contains(1L))
    }

    @Test
    fun `존재하지 않는 디렉토리 해제 시 DirectoryNotFound 에러가 반환된다`() = runTest {
        val result = useCase.execute(id = 999L, restoreHidden = true)

        assertTrue(result is CommandResult.Failure)
        assertTrue((result as CommandResult.Failure).error is DomainError.DirectoryNotFound)
    }

    @Test
    fun `숨긴 파일이 없는 디렉토리 해제 시 FS 조작 없이 성공한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, state = ImageFileState.UNPROCESSED, hidden = false)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(id = 1L, restoreHidden = true)

        assertTrue(result is CommandResult.Success)
        assertTrue(gateway.restoredFromFinbox.isEmpty())
        assertTrue(gateway.deletedFiles.isEmpty())
    }

    @Test
    fun `숨긴 파일이 있으면 해제 시 finbox 폴더도 삭제한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, state = ImageFileState.HIDDEN, hidden = true)
        ))
        repository.addDirectory(dir)

        useCase.execute(id = 1L, restoreHidden = true)

        assertTrue(gateway.finboxFoldersDeleted.isNotEmpty())
    }

    @Test
    fun `restoreHidden=true 시 여러 숨긴 파일 모두 복원한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "a.jpg", state = ImageFileState.HIDDEN, hidden = true),
            makeImage(id = 2L, fileName = "b.jpg", state = ImageFileState.HIDDEN, hidden = true),
            makeImage(id = 3L, fileName = "c.jpg", state = ImageFileState.UNPROCESSED, hidden = false)
        ))
        repository.addDirectory(dir)

        useCase.execute(id = 1L, restoreHidden = true)

        assertTrue(gateway.restoredFromFinbox.any { it.second == "a.jpg" })
        assertTrue(gateway.restoredFromFinbox.any { it.second == "b.jpg" })
        assertTrue(gateway.restoredFromFinbox.none { it.second == "c.jpg" })
    }
}
