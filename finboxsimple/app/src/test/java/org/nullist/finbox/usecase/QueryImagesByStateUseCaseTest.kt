package org.nullist.finbox.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.usecase.fixtures.FakeWatchedDirectoryRepository
import org.nullist.finbox.usecase.fixtures.makeDirectory
import org.nullist.finbox.usecase.fixtures.makeImage

class QueryImagesByStateUseCaseTest {
    private lateinit var repository: FakeWatchedDirectoryRepository
    private lateinit var useCase: QueryImagesByStateUseCase

    @Before
    fun setup() {
        repository = FakeWatchedDirectoryRepository()
        useCase = QueryImagesByStateUseCase(repository)
    }

    @Test
    fun `UNPROCESSED 쿼리 시 UNPROCESSED 파일만 반환된다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, state = ImageFileState.UNPROCESSED),
            makeImage(id = 2L, state = ImageFileState.HIDDEN, hidden = true),
            makeImage(id = 3L, state = ImageFileState.KEPT)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(1L, ImageFileState.UNPROCESSED)

        assertTrue(result.isSuccess)
        val images = result.getOrThrow()
        assertEquals(1, images.size)
        assertEquals(ImageFileState.UNPROCESSED, images[0].state)
    }

    @Test
    fun `HIDDEN 쿼리 시 HIDDEN 파일만 반환된다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, state = ImageFileState.UNPROCESSED),
            makeImage(id = 2L, state = ImageFileState.HIDDEN, hidden = true),
            makeImage(id = 3L, state = ImageFileState.HIDDEN, hidden = true)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(1L, ImageFileState.HIDDEN)

        assertTrue(result.isSuccess)
        val images = result.getOrThrow()
        assertEquals(2, images.size)
        assertTrue(images.all { it.state == ImageFileState.HIDDEN })
    }

    @Test
    fun `KEPT 쿼리 시 KEPT 파일만 반환된다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, state = ImageFileState.UNPROCESSED),
            makeImage(id = 2L, state = ImageFileState.KEPT)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(1L, ImageFileState.KEPT)

        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrThrow().size)
    }

    @Test
    fun `CONFLICT 쿼리 시 CONFLICT 파일만 반환된다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, state = ImageFileState.UNPROCESSED),
            makeImage(id = 2L, state = ImageFileState.CONFLICT)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(1L, ImageFileState.CONFLICT)

        assertTrue(result.isSuccess)
        val images = result.getOrThrow()
        assertEquals(1, images.size)
        assertEquals(ImageFileState.CONFLICT, images[0].state)
    }

    @Test
    fun `상태에 해당하는 파일이 없으면 빈 목록을 반환한다`() = runTest {
        val dir = makeDirectory(id = 1L, images = listOf(
            makeImage(id = 1L, state = ImageFileState.UNPROCESSED)
        ))
        repository.addDirectory(dir)

        val result = useCase.execute(1L, ImageFileState.HIDDEN)

        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isEmpty())
    }

    @Test
    fun `이미지가 없는 디렉토리 쿼리 시 빈 목록을 반환한다`() = runTest {
        repository.addDirectory(makeDirectory(id = 1L))

        val result = useCase.execute(1L, ImageFileState.UNPROCESSED)

        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isEmpty())
    }

    @Test
    fun `존재하지 않는 디렉토리 쿼리 시 실패를 반환한다`() = runTest {
        val result = useCase.execute(999L, ImageFileState.UNPROCESSED)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is DomainException)
    }
}
