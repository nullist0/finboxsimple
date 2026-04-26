package org.nullist.finbox.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.nullist.finbox.domain.gateway.RawFileSnapshot
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.usecase.fixtures.FakeFileSystemGateway

class HasDirectoryHistoryUseCaseTest {
    private lateinit var gateway: FakeFileSystemGateway
    private lateinit var useCase: HasDirectoryHistoryUseCase

    @Before
    fun setup() {
        gateway = FakeFileSystemGateway()
        useCase = HasDirectoryHistoryUseCase(gateway)
    }

    @Test
    fun `finbox 파일이 있으면 true를 반환한다`() = runTest {
        gateway.rawSnapshots = listOf(
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = true)
        )

        assertTrue(useCase.execute(DirectoryPath("/sdcard/DCIM")))
    }

    @Test
    fun `finbox 파일이 없으면 false를 반환한다`() = runTest {
        gateway.rawSnapshots = listOf(
            RawFileSnapshot("photo.jpg", 1000L, isInFinbox = false)
        )

        assertFalse(useCase.execute(DirectoryPath("/sdcard/DCIM")))
    }

    @Test
    fun `파일이 없으면 false를 반환한다`() = runTest {
        gateway.rawSnapshots = emptyList()

        assertFalse(useCase.execute(DirectoryPath("/sdcard/DCIM")))
    }

    @Test
    fun `listImageFiles 예외 발생 시 false를 반환한다`() = runTest {
        gateway.listException = RuntimeException("Permission denied")

        assertFalse(useCase.execute(DirectoryPath("/sdcard/DCIM")))
    }
}
