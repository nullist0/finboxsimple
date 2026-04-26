package org.nullist.finbox.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.nullist.finbox.domain.gateway.RawFileSnapshot
import org.nullist.finbox.domain.model.CommandResult
import org.nullist.finbox.domain.model.DomainError
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.domain.vo.FileHash
import org.nullist.finbox.usecase.fixtures.FakeFileSystemGateway
import org.nullist.finbox.usecase.fixtures.FakeWatchedDirectoryRepository
import org.nullist.finbox.usecase.fixtures.makeDirectory
import org.nullist.finbox.usecase.fixtures.makeImage

class SyncDirectoryUseCaseTest {
    private lateinit var repository: FakeWatchedDirectoryRepository
    private lateinit var gateway: FakeFileSystemGateway
    private lateinit var useCase: SyncDirectoryUseCase

    @Before
    fun setup() {
        repository = FakeWatchedDirectoryRepository()
        gateway = FakeFileSystemGateway()
        useCase = SyncDirectoryUseCase(repository, gateway)
    }

    @Test
    fun `존재하지 않는 디렉토리 동기화 시 DirectoryNotFound 에러가 반환된다`() = runTest {
        val result = useCase.execute(id = 999L)

        assertTrue(result is CommandResult.Failure)
        assertTrue((result as CommandResult.Failure).error is DomainError.DirectoryNotFound)
    }

    @Test
    fun `파일시스템 조회 실패 시 FileSystemError가 반환된다`() = runTest {
        repository.addDirectory(makeDirectory(id = 1L))
        gateway.listException = RuntimeException("IO error")

        val result = useCase.execute(id = 1L)

        assertTrue(result is CommandResult.Failure)
        assertTrue((result as CommandResult.Failure).error is DomainError.FileSystemError)
    }

    @Test
    fun `새로 발견된 파일은 UNPROCESSED 상태로 등록된다`() = runTest {
        repository.addDirectory(makeDirectory(id = 1L))
        gateway.rawSnapshots = listOf(RawFileSnapshot("photo.jpg", 1000L, isInFinbox = false))
        gateway.computeHashFn = { FileHash("hash-photo") }

        val result = useCase.execute(id = 1L)

        assertTrue(result is CommandResult.Success)
        val saved = repository.lastSaved!!
        assertEquals(1, saved.images.size)
        assertEquals("photo.jpg", saved.images[0].fileName)
        assertEquals(ImageFileState.UNPROCESSED, saved.images[0].state)
    }

    @Test
    fun `파일시스템에서 사라진 파일은 디렉토리에서 제거된다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", hash = "hash-photo")
        ))
        repository.addDirectory(dir)
        gateway.rawSnapshots = emptyList()

        val result = useCase.execute(id = 1L)

        assertTrue(result is CommandResult.Success)
        assertTrue(repository.lastSaved!!.images.isEmpty())
    }

    @Test
    fun `이름이 변경된 파일을 감지하고 상태를 유지하며 이름을 갱신한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "old.jpg", hash = "hash-abc", state = ImageFileState.KEPT, hidden = false)
        ))
        repository.addDirectory(dir)
        gateway.rawSnapshots = listOf(RawFileSnapshot("new.jpg", 1000L, isInFinbox = false))
        gateway.computeHashFn = { FileHash("hash-abc") }

        val result = useCase.execute(id = 1L)

        assertTrue(result is CommandResult.Success)
        val saved = repository.lastSaved!!
        assertEquals(1, saved.images.size)
        assertEquals("new.jpg", saved.images[0].fileName)
        assertEquals(ImageFileState.KEPT, saved.images[0].state)
    }

    @Test
    fun `파일 내용이 변경되면 기존 레코드를 제거하고 UNPROCESSED로 새 등록한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", hash = "old-hash", lastModified = 1000L, state = ImageFileState.KEPT)
        ))
        repository.addDirectory(dir)
        gateway.rawSnapshots = listOf(RawFileSnapshot("photo.jpg", 2000L, isInFinbox = false))
        gateway.computeHashFn = { FileHash("new-hash") }

        val result = useCase.execute(id = 1L)

        assertTrue(result is CommandResult.Success)
        val saved = repository.lastSaved!!
        assertEquals(1, saved.images.size)
        assertEquals("photo.jpg", saved.images[0].fileName)
        assertEquals("new-hash", saved.images[0].hash.value)
        assertEquals(ImageFileState.UNPROCESSED, saved.images[0].state)
    }

    @Test
    fun `lastModified가 동일한 기존 파일은 해시를 재계산하지 않는다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, fileName = "photo.jpg", hash = "hash-photo", lastModified = 1000L)
        ))
        repository.addDirectory(dir)
        gateway.rawSnapshots = listOf(RawFileSnapshot("photo.jpg", 1000L, isInFinbox = false))

        useCase.execute(id = 1L)

        assertEquals(0, gateway.computeHashCallCount)
    }

    @Test
    fun `동일 이름과 내용의 파일이 부모와 finbox에 동시에 존재하면 충돌 상태가 된다`() = runTest {
        repository.addDirectory(makeDirectory(id = 1L))
        gateway.rawSnapshots = listOf(
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = false),
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = true)
        )
        gateway.computeHashFn = { FileHash("same-hash") }
        gateway.readBytesFn = { byteArrayOf(1, 2, 3) }

        val result = useCase.execute(id = 1L)

        assertTrue(result is CommandResult.Success)
        val saved = repository.lastSaved!!
        assertEquals(2, saved.images.size)
        assertTrue(saved.images.all { it.state == ImageFileState.CONFLICT })
    }

    @Test
    fun `해시만 같고 비트 내용이 다른 파일은 충돌 없이 공존한다`() = runTest {
        repository.addDirectory(makeDirectory(id = 1L))
        gateway.rawSnapshots = listOf(
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = false),
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = true)
        )
        gateway.computeHashFn = { FileHash("same-hash") }
        var callCount = 0
        gateway.readBytesFn = { if (callCount++ % 2 == 0) byteArrayOf(1) else byteArrayOf(2) }

        val result = useCase.execute(id = 1L)

        assertTrue(result is CommandResult.Success)
        assertTrue(repository.lastSaved!!.images.none { it.state == ImageFileState.CONFLICT })
    }

    @Test
    fun `동기화 결과를 리포지토리에 저장한다`() = runTest {
        val dir = makeDirectory(id = 1L)
        repository.addDirectory(dir)
        gateway.rawSnapshots = listOf(RawFileSnapshot("photo.jpg", 1000L, isInFinbox = false))
        gateway.computeHashFn = { FileHash("hash-photo") }

        useCase.execute(id = 1L)

        assertTrue(repository.lastSaved != null)
    }
}
