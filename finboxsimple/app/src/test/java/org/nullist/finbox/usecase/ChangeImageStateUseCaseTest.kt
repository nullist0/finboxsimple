package org.nullist.finbox.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.nullist.finbox.domain.model.CommandResult
import org.nullist.finbox.domain.model.DomainError
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.domain.vo.FilePath
import org.nullist.finbox.usecase.fixtures.FakeFileSystemGateway
import org.nullist.finbox.usecase.fixtures.FakeWatchedDirectoryRepository
import org.nullist.finbox.usecase.fixtures.makeDirectory
import org.nullist.finbox.usecase.fixtures.makeImage

class ChangeImageStateUseCaseTest {
    private lateinit var repository: FakeWatchedDirectoryRepository
    private lateinit var gateway: FakeFileSystemGateway
    private lateinit var useCase: ChangeImageStateUseCase

    @Before
    fun setup() {
        repository = FakeWatchedDirectoryRepository()
        gateway = FakeFileSystemGateway()
        useCase = ChangeImageStateUseCase(repository, gateway)
    }

    @Test
    fun `UNPROCESSED에서 HIDDEN으로 전이 시 파일을 finbox로 이동한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", state = ImageFileState.UNPROCESSED)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(1L, 1L, ImageFileState.HIDDEN)

        assertTrue(result is CommandResult.Success)
        assertTrue(gateway.movedToFinbox.any { it.second == "photo.jpg" })
    }

    @Test
    fun `UNPROCESSED에서 HIDDEN 전이 후 저장된 파일은 HIDDEN 상태다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", state = ImageFileState.UNPROCESSED)
        ))
        repository.addDirectory(dir)

        useCase.execute(1L, 1L, ImageFileState.HIDDEN)

        val saved = repository.lastSaved!!
        assertTrue(saved.images.any { it.id == 1L && it.state == ImageFileState.HIDDEN })
    }

    @Test
    fun `HIDDEN에서 KEPT로 전이 시 파일을 부모 폴더로 복원한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", state = ImageFileState.HIDDEN, hidden = true)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(1L, 1L, ImageFileState.KEPT)

        assertTrue(result is CommandResult.Success)
        assertTrue(gateway.restoredFromFinbox.any { it.second == "photo.jpg" })
    }

    @Test
    fun `KEPT에서 UNPROCESSED로 전이 시 파일 이동 없이 저장된다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", state = ImageFileState.KEPT)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(1L, 1L, ImageFileState.UNPROCESSED)

        assertTrue(result is CommandResult.Success)
        assertTrue(gateway.movedToFinbox.isEmpty())
        assertTrue(gateway.restoredFromFinbox.isEmpty())
    }

    @Test
    fun `마지막 숨긴 파일 복원 시 finbox 폴더를 삭제한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", state = ImageFileState.HIDDEN, hidden = true)
        ))
        repository.addDirectory(dir)

        useCase.execute(1L, 1L, ImageFileState.KEPT)

        assertTrue(gateway.finboxFoldersDeleted.isNotEmpty())
    }

    @Test
    fun `숨긴 파일이 아직 남아 있으면 finbox 폴더를 삭제하지 않는다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "a.jpg", state = ImageFileState.HIDDEN, hidden = true),
            makeImage(id = 2L, fileName = "b.jpg", state = ImageFileState.HIDDEN, hidden = true)
        ))
        repository.addDirectory(dir)

        useCase.execute(1L, 1L, ImageFileState.KEPT)

        assertTrue(gateway.finboxFoldersDeleted.isEmpty())
    }

    @Test
    fun `CONFLICT 상태 파일의 전이 시도 시 ConflictStateBlocked 에러가 반환된다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, state = ImageFileState.CONFLICT)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(1L, 1L, ImageFileState.HIDDEN)

        assertTrue(result is CommandResult.Failure)
        assertTrue((result as CommandResult.Failure).error is DomainError.ConflictStateBlocked)
    }

    @Test
    fun `CONFLICT 상태 파일 전이 실패 시 저장하지 않는다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, state = ImageFileState.CONFLICT)
        ))
        repository.addDirectory(dir)

        useCase.execute(1L, 1L, ImageFileState.HIDDEN)

        assertNull(repository.lastSaved)
    }

    @Test
    fun `존재하지 않는 디렉토리 요청 시 DirectoryNotFound 에러가 반환된다`() = runTest {
        val result = useCase.execute(999L, 1L, ImageFileState.HIDDEN)

        assertTrue(result is CommandResult.Failure)
        assertTrue((result as CommandResult.Failure).error is DomainError.DirectoryNotFound)
    }

    @Test
    fun `FS 이동 실패 시 저장 없이 에러를 반환한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, state = ImageFileState.UNPROCESSED)
        ))
        repository.addDirectory(dir)
        gateway.fsOperationException = RuntimeException("Disk full")

        val result = useCase.execute(1L, 1L, ImageFileState.HIDDEN)

        assertTrue(result is CommandResult.Failure)
        assertNull(repository.lastSaved)
    }

    @Test
    fun `이미 같은 상태로 전이 시도 시 성공을 반환한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, state = ImageFileState.UNPROCESSED)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(1L, 1L, ImageFileState.UNPROCESSED)

        assertTrue(result is CommandResult.Success)
    }

    @Test
    fun `전략 없이 충돌 시 MoveNameCollision 에러를 반환한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", state = ImageFileState.UNPROCESSED)
        ))
        repository.addDirectory(dir)
        gateway.throwMoveCollisionOnce = true

        val result = useCase.execute(1L, 1L, ImageFileState.HIDDEN)

        assertTrue(result is CommandResult.Failure)
        assertTrue((result as CommandResult.Failure).error is DomainError.MoveNameCollision)
    }

    @Test
    fun `OVERWRITE 전략 충돌 시 대상 삭제 후 이동 성공`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", state = ImageFileState.UNPROCESSED)
        ))
        repository.addDirectory(dir)
        gateway.throwMoveCollisionOnce = true

        val result = useCase.execute(1L, 1L, ImageFileState.HIDDEN, MoveConflictStrategy.OVERWRITE)

        assertTrue(result is CommandResult.Success)
        assertTrue(gateway.deletedFiles.isNotEmpty())
        assertTrue(gateway.movedToFinbox.any { it.second == "photo.jpg" })
    }

    @Test
    fun `RENAME 전략 충돌 시 새 이름 패턴으로 파일을 이동한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", state = ImageFileState.UNPROCESSED)
        ))
        repository.addDirectory(dir)
        gateway.throwMoveCollisionOnce = true

        val result = useCase.execute(1L, 1L, ImageFileState.HIDDEN, MoveConflictStrategy.RENAME)

        assertTrue(result is CommandResult.Success)
        val (_, dst) = gateway.movedFiles.first()
        assertTrue(dst.fileName.matches(Regex("photo\\(\\d+\\)\\.jpg")))
    }

    @Test
    fun `RENAME 전략 첫 후보 이름도 충돌 시 n을 증가시켜 재시도한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", state = ImageFileState.UNPROCESSED)
        ))
        repository.addDirectory(dir)
        gateway.throwMoveCollisionOnce = true
        val finboxDir = makeDirectory(id = 1L).path.finboxPath
        gateway.existingFiles += FilePath("${finboxDir.value}/photo(1).jpg")

        val result = useCase.execute(1L, 1L, ImageFileState.HIDDEN, MoveConflictStrategy.RENAME)

        assertTrue(result is CommandResult.Success)
        val (_, dst) = gateway.movedFiles.first()
        assertTrue(dst.fileName == "photo(2).jpg")
    }
}
