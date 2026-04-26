package org.nullist.finbox.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FilePath
import java.io.File

@RunWith(AndroidJUnit4::class)
class AndroidFileSystemGatewayTest {

    private lateinit var tempDir: File
    private lateinit var directory: DirectoryPath
    private val gateway = AndroidFileSystemGateway()

    @Before
    fun setUp() {
        tempDir = createTempDir("finbox_test")
        directory = DirectoryPath(tempDir.absolutePath)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun listImageFiles_listsJpgAndPng() = runTest {
        File(tempDir, "photo.jpg").createNewFile()
        File(tempDir, "image.png").createNewFile()
        File(tempDir, "doc.txt").createNewFile()
        val snapshots = gateway.listImageFiles(directory)
        val names = snapshots.map { it.fileName }
        assertTrue(names.contains("photo.jpg"))
        assertTrue(names.contains("image.png"))
        assertFalse(names.contains("doc.txt"))
    }

    @Test
    fun listImageFiles_listsFinboxFilesAsHidden() = runTest {
        val finboxDir = File(tempDir, ".finbox").also { it.mkdirs() }
        File(finboxDir, "hidden.jpg").createNewFile()
        val snapshots = gateway.listImageFiles(directory)
        val hidden = snapshots.find { it.fileName == "hidden.jpg" }
        assertFalse(snapshots.isEmpty())
        assertTrue(hidden!!.isInFinbox)
    }

    @Test
    fun listImageFiles_ignoresNonImageFiles() = runTest {
        File(tempDir, "readme.txt").createNewFile()
        File(tempDir, ".nomedia").createNewFile()
        val snapshots = gateway.listImageFiles(directory)
        assertTrue(snapshots.isEmpty())
    }

    @Test
    fun createFinboxFolder_createsDirectoryWithNomedia() = runTest {
        gateway.createFinboxFolder(directory)
        assertTrue(File(tempDir, ".finbox").isDirectory)
        assertTrue(File(tempDir, ".finbox/.nomedia").exists())
    }

    @Test
    fun moveToFinbox_movesFileIntoFinbox() = runTest {
        File(tempDir, "photo.jpg").writeText("data")
        gateway.createFinboxFolder(directory)
        gateway.moveToFinbox(directory, "photo.jpg")
        assertFalse(File(tempDir, "photo.jpg").exists())
        assertTrue(File(tempDir, ".finbox/photo.jpg").exists())
    }

    @Test
    fun restoreFromFinbox_movesFileBack() = runTest {
        val finboxDir = File(tempDir, ".finbox").also { it.mkdirs() }
        File(finboxDir, "photo.jpg").writeText("data")
        gateway.restoreFromFinbox(directory, "photo.jpg")
        assertTrue(File(tempDir, "photo.jpg").exists())
        assertFalse(File(finboxDir, "photo.jpg").exists())
    }

    @Test
    fun deleteFile_removesFile() = runTest {
        val file = File(tempDir, "photo.jpg").also { it.writeText("data") }
        gateway.deleteFile(FilePath(file.absolutePath))
        assertFalse(file.exists())
    }

    @Test
    fun hasNomedia_returnsTrueWhenPresent() = runTest {
        File(tempDir, ".nomedia").createNewFile()
        assertTrue(gateway.hasNomedia(directory))
    }

    @Test
    fun hasNomedia_returnsFalseWhenAbsent() = runTest {
        assertFalse(gateway.hasNomedia(directory))
    }

    @Test
    fun deleteFinboxFolderIfEmpty_deletesWhenNoImages() = runTest {
        val finboxDir = File(tempDir, ".finbox").also { it.mkdirs() }
        File(finboxDir, ".nomedia").createNewFile()
        gateway.deleteFinboxFolderIfEmpty(directory)
        assertFalse(finboxDir.exists())
    }

    @Test
    fun deleteFinboxFolderIfEmpty_keepsWhenHasImages() = runTest {
        val finboxDir = File(tempDir, ".finbox").also { it.mkdirs() }
        File(finboxDir, ".nomedia").createNewFile()
        File(finboxDir, "photo.jpg").writeText("data")
        gateway.deleteFinboxFolderIfEmpty(directory)
        assertTrue(finboxDir.exists())
    }

    @Test
    fun computeHash_sameContentProducesSameHash() = runTest {
        val file1 = File(tempDir, "a.jpg").also { it.writeBytes(byteArrayOf(1, 2, 3)) }
        val file2 = File(tempDir, "b.jpg").also { it.writeBytes(byteArrayOf(1, 2, 3)) }
        assertEquals(
            gateway.computeHash(FilePath(file1.absolutePath)),
            gateway.computeHash(FilePath(file2.absolutePath))
        )
    }

    @Test
    fun computeHash_differentContentProducesDifferentHash() = runTest {
        val file1 = File(tempDir, "a.jpg").also { it.writeBytes(byteArrayOf(1, 2, 3)) }
        val file2 = File(tempDir, "b.jpg").also { it.writeBytes(byteArrayOf(4, 5, 6)) }
        val hash1 = gateway.computeHash(FilePath(file1.absolutePath))
        val hash2 = gateway.computeHash(FilePath(file2.absolutePath))
        assertTrue(hash1 != hash2)
    }

    @Test
    fun readBytes_returnsFileContents() = runTest {
        val file = File(tempDir, "photo.jpg").also { it.writeBytes(byteArrayOf(10, 20, 30)) }
        val bytes = gateway.readBytes(FilePath(file.absolutePath))
        assertTrue(bytes.contentEquals(byteArrayOf(10, 20, 30)))
    }
}
