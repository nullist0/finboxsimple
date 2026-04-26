package org.nullist.finbox.ui

import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.usecase.ChangeImageStateUseCase
import org.nullist.finbox.usecase.HasDirectoryHistoryUseCase
import org.nullist.finbox.usecase.QueryDirectoriesUseCase
import org.nullist.finbox.usecase.QueryImagesByStateUseCase
import org.nullist.finbox.usecase.RegisterDirectoryUseCase
import org.nullist.finbox.usecase.ResolveConflictUseCase
import org.nullist.finbox.usecase.SyncDirectoryUseCase
import org.nullist.finbox.usecase.UnregisterDirectoryUseCase
import org.nullist.finbox.domain.gateway.RawFileSnapshot
import org.nullist.finbox.usecase.fixtures.FakeFileSystemGateway
import org.nullist.finbox.usecase.fixtures.FakeWatchedDirectoryRepository
import org.nullist.finbox.usecase.fixtures.makeDirectory
import org.nullist.finbox.usecase.fixtures.makeImage

class FinboxViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repo: FakeWatchedDirectoryRepository
    private lateinit var gateway: FakeFileSystemGateway
    private lateinit var vm: FinboxViewModel

    @Before
    fun setUp() {
        repo = FakeWatchedDirectoryRepository()
        gateway = FakeFileSystemGateway()

        val dir = makeDirectory(
            id = 1L,
            path = "/sdcard/DCIM",
            images = listOf(
                makeImage(id = 1L, fileName = "a.jpg", state = ImageFileState.UNPROCESSED),
                makeImage(id = 2L, fileName = "b.jpg", state = ImageFileState.KEPT),
                makeImage(id = 3L, fileName = "c.jpg", state = ImageFileState.HIDDEN, hidden = true),
            )
        )
        repo.addDirectory(dir)

        vm = FinboxViewModel(
            queryImages = QueryImagesByStateUseCase(repo),
            syncDirectory = SyncDirectoryUseCase(repo, gateway),
            changeImageState = ChangeImageStateUseCase(repo, gateway),
            registerDirectory = RegisterDirectoryUseCase(repo, gateway),
            unregisterDirectory = UnregisterDirectoryUseCase(repo, gateway),
            queryDirectories = QueryDirectoriesUseCase(repo),
            resolveConflictUseCase = ResolveConflictUseCase(repo, gateway),
            hasDirectoryHistory = HasDirectoryHistoryUseCase(gateway),
        )
        // init block runs synchronously with UnconfinedTestDispatcher
    }

    // --- Selection ---

    @Test
    fun `selectImage enters selection mode`() {
        val imageId = vm.state.filteredImages.first().id
        vm.selectImage(imageId)
        assertTrue(vm.state.isSelectionMode)
        assertTrue(vm.state.selectedIds.contains(imageId))
    }

    @Test
    fun `selectImage again deselects`() {
        val imageId = vm.state.filteredImages.first().id
        vm.selectImage(imageId)
        vm.selectImage(imageId)
        assertFalse(vm.state.isSelectionMode)
    }

    @Test
    fun `clearSelection exits selection mode`() {
        vm.selectImage(vm.state.filteredImages.first().id)
        vm.clearSelection()
        assertFalse(vm.state.isSelectionMode)
        assertTrue(vm.state.selectedIds.isEmpty())
    }

    // --- Tab ---

    @Test
    fun `changeTab clears selection`() {
        vm.selectImage(vm.state.filteredImages.first().id)
        vm.changeTab(UiImageState.KEPT)
        assertFalse(vm.state.isSelectionMode)
    }

    @Test
    fun `changeTab loads images for new state`() {
        vm.changeTab(UiImageState.KEPT)
        assertTrue(vm.state.filteredImages.all { it.state == UiImageState.KEPT })
    }

    // --- Directory ---

    @Test
    fun `init loads directories from repository`() {
        assertEquals(1, vm.state.directories.size)
        assertEquals("/sdcard/DCIM", vm.state.currentDirectory?.path)
    }

    @Test
    fun `init loads images for first directory`() {
        assertTrue(vm.state.images.isNotEmpty())
    }

    @Test
    fun `switchDirectory changes currentDirectory`() {
        val second = makeDirectory(id = 2L, path = "/sdcard/Pictures")
        repo.addDirectory(second)
        val uiDir = UiDirectory(id = 2L, path = "/sdcard/Pictures")
        vm.switchDirectory(uiDir)
        assertEquals(uiDir, vm.state.currentDirectory)
    }

    @Test
    fun `switchDirectory clears selection`() {
        vm.selectImage(vm.state.filteredImages.first().id)
        vm.switchDirectory(vm.state.currentDirectory!!)
        assertFalse(vm.state.isSelectionMode)
    }

    // --- State Change ---

    @Test
    fun `changeImageState removes image from current tab`() {
        val image = vm.state.filteredImages.first()
        vm.changeImageState(image.id, UiImageState.HIDDEN)
        assertFalse(vm.state.filteredImages.any { it.id == image.id })
    }

    @Test
    fun `changeImageState shows snackbar on success`() {
        val image = vm.state.filteredImages.first()
        vm.changeImageState(image.id, UiImageState.KEPT)
        assertNotNull(vm.state.snackbarMessage)
    }

    @Test
    fun `bulkChangeState clears selection`() {
        val ids = vm.state.filteredImages.map { it.id }
        ids.forEach { vm.selectImage(it) }
        vm.bulkChangeState(UiImageState.HIDDEN)
        assertFalse(vm.state.isSelectionMode)
    }

    @Test
    fun `bulkChangeState shows snackbar`() {
        val ids = vm.state.filteredImages.map { it.id }
        ids.forEach { vm.selectImage(it) }
        vm.bulkChangeState(UiImageState.KEPT)
        assertNotNull(vm.state.snackbarMessage)
    }

    // --- Dialog ---

    @Test
    fun `showDialog Manager opens manager dialog`() {
        vm.showDialog(DialogState.Manager)
        assertEquals(DialogState.Manager, vm.state.dialogState)
    }

    @Test
    fun `closeDialog resets to None`() {
        vm.showDialog(DialogState.Manager)
        vm.closeDialog()
        assertEquals(DialogState.None, vm.state.dialogState)
    }

    // --- Snackbar ---

    @Test
    fun `showSnackbar sets message`() {
        vm.showSnackbar("테스트 메시지")
        assertEquals("테스트 메시지", vm.state.snackbarMessage)
    }

    @Test
    fun `dismissSnackbar clears message`() {
        vm.showSnackbar("테스트 메시지")
        vm.dismissSnackbar()
        assertNull(vm.state.snackbarMessage)
    }

    // --- Add / Remove Directory ---

    @Test
    fun `addDirectory shows duplicate error snackbar when already registered`() {
        vm.addDirectory("/sdcard/DCIM", restoreHistory = false)
        assertNotNull(vm.state.snackbarMessage)
        assertTrue(vm.state.snackbarMessage!!.contains("이미"))
    }

    // --- submitAddDirectory ---

    @Test
    fun `submitAddDirectory with no finbox history calls addDirectory directly`() {
        gateway.rawSnapshots = emptyList()
        vm.submitAddDirectory("/sdcard/Pictures")
        assertNotNull(vm.state.snackbarMessage)
    }

    @Test
    fun `submitAddDirectory with finbox history shows Restore dialog`() {
        gateway.rawSnapshots = listOf(RawFileSnapshot("hidden.jpg", 1000L, isInFinbox = true))
        vm.submitAddDirectory("/sdcard/DCIM/Camera")
        val dialog = vm.state.dialogState
        assertTrue(dialog is DialogState.Restore)
        assertTrue((dialog as DialogState.Restore).directory.hasHistory)
    }

    @Test
    fun `removeDirectory removes directory from list`() {
        val dir = vm.state.currentDirectory!!
        vm.removeDirectory(dir, restoreHidden = false)
        assertFalse(vm.state.directories.any { it.id == dir.id })
    }
}
