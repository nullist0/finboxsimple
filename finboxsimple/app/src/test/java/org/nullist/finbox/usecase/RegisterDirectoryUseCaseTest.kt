package org.nullist.finbox.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.nullist.finbox.domain.gateway.RawFileSnapshot
import org.nullist.finbox.domain.model.CommandResult
import org.nullist.finbox.domain.model.DomainError
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FileHash
import org.nullist.finbox.usecase.fixtures.FakeFileSystemGateway
import org.nullist.finbox.usecase.fixtures.FakeWatchedDirectoryRepository
import org.nullist.finbox.usecase.fixtures.makeDirectory

class RegisterDirectoryUseCaseTest {
    private lateinit var repository: FakeWatchedDirectoryRepository
    private lateinit var gateway: FakeFileSystemGateway
    private lateinit var useCase: RegisterDirectoryUseCase

    @Before
    fun setup() {
        repository = FakeWatchedDirectoryRepository()
        gateway = FakeFileSystemGateway()
        useCase = RegisterDirectoryUseCase(repository, gateway)
    }

    @Test
    fun `파일이 없는 새 디렉토리를 등록하면 빈 디렉토리로 저장된다`() = runTest {
        val path = DirectoryPath("/sdcard/DCIM")
        gateway.rawSnapshots = emptyList()

        val result = useCase.execute(path)

        assertTrue(result is CommandResult.Success)
        val saved = repository.lastSaved!!
        assertEquals(path, saved.path)
        assertTrue(saved.images.isEmpty())
    }

    @Test
    fun `부모 폴더의 이미지 파일은 UNPROCESSED 상태로 등록된다`() = runTest {
        val path = DirectoryPath("/sdcard/DCIM")
        gateway.rawSnapshots = listOf(
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = false)
        )
        gateway.computeHashFn = { FileHash("hash-photo") }

        val result = useCase.execute(path)

        assertTrue(result is CommandResult.Success)
        val saved = repository.lastSaved!!
        assertEquals(1, saved.images.size)
        assertEquals("photo.jpg", saved.images[0].fileName)
        assertEquals(ImageFileState.UNPROCESSED, saved.images[0].state)
    }

    @Test
    fun `finbox 폴더 내 이미지 파일은 HIDDEN 상태로 등록된다`() = runTest {
        val path = DirectoryPath("/sdcard/DCIM")
        gateway.rawSnapshots = listOf(
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = true)
        )
        gateway.computeHashFn = { FileHash("hash-photo") }

        val result = useCase.execute(path)

        assertTrue(result is CommandResult.Success)
        val saved = repository.lastSaved!!
        assertEquals(1, saved.images.size)
        assertEquals(ImageFileState.HIDDEN, saved.images[0].state)
        assertTrue(saved.images[0].hidden)
    }

    @Test
    fun `이미 등록된 경로를 중복 등록하면 DuplicateDirectory 에러가 반환된다`() = runTest {
        val path = DirectoryPath("/sdcard/DCIM")
        repository.addDirectory(makeDirectory(path = path.value))

        val result = useCase.execute(path)

        assertTrue(result is CommandResult.Failure)
        assertTrue((result as CommandResult.Failure).error is DomainError.DuplicateDirectory)
    }

    @Test
    fun `중복 등록 시 디렉토리를 저장하지 않는다`() = runTest {
        val path = DirectoryPath("/sdcard/DCIM")
        repository.addDirectory(makeDirectory(path = path.value))

        useCase.execute(path)

        assertNull(repository.lastSaved)
    }

    @Test
    fun `파일 목록 조회 중 예외 발생 시 InvalidPath 에러가 반환된다`() = runTest {
        val path = DirectoryPath("/sdcard/DCIM")
        gateway.listException = RuntimeException("Permission denied")

        val result = useCase.execute(path)

        assertTrue(result is CommandResult.Failure)
        assertTrue((result as CommandResult.Failure).error is DomainError.InvalidPath)
    }

    @Test
    fun `startFresh true이면 finbox 파일을 복원 후 전부 UNPROCESSED로 등록한다`() = runTest {
        val path = DirectoryPath("/sdcard/DCIM")
        gateway.rawSnapshots = listOf(
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = false),
            RawFileSnapshot("hidden.jpg", 1000L, isInFinbox = true),
        )
        gateway.computeHashFn = { FileHash(it.fileName) }

        val result = useCase.execute(path, startFresh = true)

        assertTrue(result is CommandResult.Success)
        assertTrue(gateway.restoredFromFinbox.any { it.second == "hidden.jpg" })
        val saved = repository.lastSaved!!
        assertTrue(saved.images.all { it.state == ImageFileState.UNPROCESSED })
    }

    @Test
    fun `startFresh false이면 finbox 파일이 HIDDEN으로 등록된다`() = runTest {
        val path = DirectoryPath("/sdcard/DCIM")
        gateway.rawSnapshots = listOf(
            RawFileSnapshot("hidden.jpg", 1000L, isInFinbox = true),
        )
        gateway.computeHashFn = { FileHash(it.fileName) }

        val result = useCase.execute(path, startFresh = false)

        assertTrue(result is CommandResult.Success)
        val saved = repository.lastSaved!!
        assertTrue(saved.images.any { it.state == ImageFileState.HIDDEN })
    }

    @Test
    fun `파일시스템 오류 시 디렉토리를 저장하지 않는다`() = runTest {
        val path = DirectoryPath("/sdcard/DCIM")
        gateway.listException = RuntimeException("Permission denied")

        useCase.execute(path)

        assertNull(repository.lastSaved)
    }

    @Test
    fun `부모 폴더와 finbox에 동일 이름과 내용의 파일이 존재하면 두 파일 모두 CONFLICT 상태가 된다`() = runTest {
        val path = DirectoryPath("/sdcard/DCIM")
        gateway.rawSnapshots = listOf(
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = false),
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = true)
        )
        gateway.computeHashFn = { FileHash("same-hash") }
        gateway.readBytesFn = { byteArrayOf(1, 2, 3) }

        val result = useCase.execute(path)

        assertTrue(result is CommandResult.Success)
        val saved = repository.lastSaved!!
        assertEquals(2, saved.images.size)
        assertTrue(saved.images.all { it.state == ImageFileState.CONFLICT })
    }

    @Test
    fun `동일 이름이지만 내용이 다른 파일은 충돌 없이 공존한다`() = runTest {
        val path = DirectoryPath("/sdcard/DCIM")
        gateway.rawSnapshots = listOf(
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = false),
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = true)
        )
        gateway.computeHashFn = { FileHash("same-hash") }
        // different bytes → not identical → no conflict
        var callCount = 0
        gateway.readBytesFn = { if (callCount++ % 2 == 0) byteArrayOf(1) else byteArrayOf(2) }

        val result = useCase.execute(path)

        assertTrue(result is CommandResult.Success)
        val saved = repository.lastSaved!!
        assertTrue(saved.images.none { it.state == ImageFileState.CONFLICT })
    }
}
