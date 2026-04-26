package org.nullist.finbox.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.nullist.finbox.domain.model.CommandResult
import org.nullist.finbox.domain.model.DomainError
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.usecase.fixtures.FakeFileSystemGateway
import org.nullist.finbox.usecase.fixtures.FakeWatchedDirectoryRepository
import org.nullist.finbox.usecase.fixtures.makeConflictPair
import org.nullist.finbox.usecase.fixtures.makeDirectory
import org.nullist.finbox.usecase.fixtures.makeImage

class ResolveConflictUseCaseTest {
    private lateinit var repository: FakeWatchedDirectoryRepository
    private lateinit var gateway: FakeFileSystemGateway
    private lateinit var useCase: ResolveConflictUseCase

    @Before
    fun setup() {
        repository = FakeWatchedDirectoryRepository()
        gateway = FakeFileSystemGateway()
        useCase = ResolveConflictUseCase(repository, gateway)
    }

    @Test
    fun `선택된 파일은 충돌 이전 상태로 복원된다`() = runTest {
        repository.addDirectory(makeConflictPair(dirId = 1L))

        val result = useCase.execute(directoryId = 1L, keepImageId = 1L)

        assertTrue(result is CommandResult.Success)
        val saved = repository.lastSaved!!
        val kept = saved.images.find { it.id == 1L }!!
        assertEquals(ImageFileState.UNPROCESSED, kept.state) // previousState was UNPROCESSED
    }

    @Test
    fun `선택된 파일의 previousState가 null이면 UNPROCESSED로 복원된다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", state = ImageFileState.CONFLICT, previousState = null, hidden = false),
            makeImage(id = 2L, fileName = "photo.jpg", state = ImageFileState.CONFLICT, previousState = null, hidden = true)
        ))
        repository.addDirectory(dir)

        useCase.execute(1L, 1L)

        val kept = repository.lastSaved!!.images.find { it.id == 1L }!!
        assertEquals(ImageFileState.UNPROCESSED, kept.state)
    }

    @Test
    fun `선택되지 않은 파일은 물리 삭제된다`() = runTest {
        repository.addDirectory(makeConflictPair(dirId = 1L))

        useCase.execute(directoryId = 1L, keepImageId = 1L)

        assertTrue(gateway.deletedFiles.isNotEmpty())
    }

    @Test
    fun `충돌 해소 후 디렉토리에는 선택된 파일만 남는다`() = runTest {
        repository.addDirectory(makeConflictPair(dirId = 1L))

        useCase.execute(directoryId = 1L, keepImageId = 1L)

        val saved = repository.lastSaved!!
        assertEquals(1, saved.images.size)
        assertEquals(1L, saved.images[0].id)
    }

    @Test
    fun `충돌 해소 후 리포지토리에 저장된다`() = runTest {
        repository.addDirectory(makeConflictPair(dirId = 1L))

        useCase.execute(1L, 1L)

        assertTrue(repository.lastSaved != null)
    }

    @Test
    fun `마지막 숨긴 파일이 삭제되면 finbox 폴더도 삭제한다`() = runTest {
        // keep non-hidden (id=1), discard hidden (id=2) → finbox becomes empty
        repository.addDirectory(makeConflictPair(dirId = 1L))

        useCase.execute(1L, keepImageId = 1L)

        assertTrue(gateway.finboxFoldersDeleted.isNotEmpty())
    }

    @Test
    fun `숨긴 파일을 keep하고 비숨긴 파일을 삭제하면 finbox 폴더를 삭제하지 않는다`() = runTest {
        // keep hidden (id=2), discard non-hidden (id=1) → finbox still has a file
        repository.addDirectory(makeConflictPair(dirId = 1L))

        useCase.execute(1L, keepImageId = 2L)

        assertTrue(gateway.finboxFoldersDeleted.isEmpty())
    }

    @Test
    fun `존재하지 않는 디렉토리 충돌 해소 시 DirectoryNotFound 에러가 반환된다`() = runTest {
        val result = useCase.execute(999L, 1L)

        assertTrue(result is CommandResult.Failure)
        assertTrue((result as CommandResult.Failure).error is DomainError.DirectoryNotFound)
    }

    @Test
    fun `CONFLICT 아닌 파일로 해소 시도 시 ConflictNotFound 에러가 반환된다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, state = ImageFileState.UNPROCESSED)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(1L, 1L)

        assertTrue(result is CommandResult.Failure)
        assertTrue((result as CommandResult.Failure).error is DomainError.ConflictNotFound)
    }

    @Test
    fun `존재하지 않는 이미지 id로 해소 시도 시 에러가 반환된다`() = runTest {
        repository.addDirectory(makeDirectory(id = 1L))

        val result = useCase.execute(1L, keepImageId = 999L)

        assertTrue(result is CommandResult.Failure)
    }
}
