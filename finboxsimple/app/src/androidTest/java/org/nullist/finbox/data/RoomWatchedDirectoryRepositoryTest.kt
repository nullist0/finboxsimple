package org.nullist.finbox.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.nullist.finbox.data.room.FinboxDatabase
import org.nullist.finbox.domain.model.ImageFile
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.domain.model.WatchedDirectory
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FileHash

@RunWith(AndroidJUnit4::class)
class RoomWatchedDirectoryRepositoryTest {

    private lateinit var db: FinboxDatabase
    private lateinit var repository: RoomWatchedDirectoryRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            FinboxDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = RoomWatchedDirectoryRepository(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun save_newDirectory_canBeFoundByPath() = runTest {
        val dir = WatchedDirectory(id = 0L, path = DirectoryPath("/sdcard/DCIM"), images = emptyList())
        repository.save(dir)
        val found = repository.findByPath(DirectoryPath("/sdcard/DCIM"))
        assertNotNull(found)
        assertEquals(DirectoryPath("/sdcard/DCIM"), found!!.path)
    }

    @Test
    fun save_newDirectory_assignsPositiveId() = runTest {
        val dir = WatchedDirectory(id = 0L, path = DirectoryPath("/sdcard/DCIM"), images = emptyList())
        repository.save(dir)
        val found = repository.findByPath(DirectoryPath("/sdcard/DCIM"))
        assertTrue(found!!.id > 0L)
    }

    @Test
    fun save_newDirectoryWithImages_persistsImages() = runTest {
        val image = ImageFile(
            id = 1L, fileName = "photo.jpg", hash = FileHash("abc123"),
            lastModified = 1000L, state = ImageFileState.UNPROCESSED,
            previousState = null, hidden = false
        )
        val dir = WatchedDirectory(id = 0L, path = DirectoryPath("/sdcard/DCIM"), images = listOf(image))
        repository.save(dir)
        val found = repository.findByPath(DirectoryPath("/sdcard/DCIM"))
        assertEquals(1, found!!.images.size)
        assertEquals("photo.jpg", found.images[0].fileName)
        assertEquals(FileHash("abc123"), found.images[0].hash)
    }

    @Test
    fun save_existingDirectory_updatesImages() = runTest {
        val dir = WatchedDirectory(id = 0L, path = DirectoryPath("/sdcard/DCIM"), images = emptyList())
        repository.save(dir)
        val saved = repository.findByPath(DirectoryPath("/sdcard/DCIM"))!!

        val image = ImageFile(
            id = 1L, fileName = "photo.jpg", hash = FileHash("abc123"),
            lastModified = 1000L, state = ImageFileState.KEPT,
            previousState = null, hidden = false
        )
        repository.save(saved.copy(images = listOf(image)))
        val updated = repository.findById(saved.id)
        assertEquals(1, updated!!.images.size)
        assertEquals(ImageFileState.KEPT, updated.images[0].state)
    }

    @Test
    fun save_removedImage_isDeletedFromDb() = runTest {
        val image = ImageFile(
            id = 1L, fileName = "photo.jpg", hash = FileHash("abc"),
            lastModified = 1000L, state = ImageFileState.UNPROCESSED,
            previousState = null, hidden = false
        )
        val dir = WatchedDirectory(id = 0L, path = DirectoryPath("/sdcard/DCIM"), images = listOf(image))
        repository.save(dir)
        val saved = repository.findByPath(DirectoryPath("/sdcard/DCIM"))!!
        repository.save(saved.copy(images = emptyList()))

        val updated = repository.findById(saved.id)
        assertTrue(updated!!.images.isEmpty())
    }

    @Test
    fun findById_unknownId_returnsNull() = runTest {
        assertNull(repository.findById(999L))
    }

    @Test
    fun findAll_returnsAllSaved() = runTest {
        repository.save(WatchedDirectory(id = 0L, path = DirectoryPath("/sdcard/A"), images = emptyList()))
        repository.save(WatchedDirectory(id = 0L, path = DirectoryPath("/sdcard/B"), images = emptyList()))
        assertEquals(2, repository.findAll().size)
    }

    @Test
    fun delete_removesDirectory() = runTest {
        val dir = WatchedDirectory(id = 0L, path = DirectoryPath("/sdcard/DCIM"), images = emptyList())
        repository.save(dir)
        val saved = repository.findByPath(DirectoryPath("/sdcard/DCIM"))!!
        repository.delete(saved.id)
        assertNull(repository.findById(saved.id))
    }

    @Test
    fun existsByPath_returnsTrueAfterSave() = runTest {
        repository.save(WatchedDirectory(id = 0L, path = DirectoryPath("/sdcard/DCIM"), images = emptyList()))
        assertTrue(repository.existsByPath(DirectoryPath("/sdcard/DCIM")))
    }

    @Test
    fun save_imageWithConflictState_preservesPreviousState() = runTest {
        val image = ImageFile(
            id = 1L, fileName = "photo.jpg", hash = FileHash("abc"),
            lastModified = 1000L, state = ImageFileState.CONFLICT,
            previousState = ImageFileState.KEPT, hidden = false
        )
        val dir = WatchedDirectory(id = 0L, path = DirectoryPath("/sdcard/DCIM"), images = listOf(image))
        repository.save(dir)
        val found = repository.findByPath(DirectoryPath("/sdcard/DCIM"))!!
        assertEquals(ImageFileState.CONFLICT, found.images[0].state)
        assertEquals(ImageFileState.KEPT, found.images[0].previousState)
    }
}
