package org.nullist.finbox.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import org.nullist.finbox.domain.model.CommandResult
import org.nullist.finbox.domain.model.DomainError
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.usecase.ChangeImageStateUseCase
import org.nullist.finbox.usecase.HasDirectoryHistoryUseCase
import org.nullist.finbox.usecase.MoveConflictStrategy
import org.nullist.finbox.usecase.QueryDirectoriesUseCase
import org.nullist.finbox.usecase.QueryImagesByStateUseCase
import org.nullist.finbox.usecase.RegisterDirectoryUseCase
import org.nullist.finbox.usecase.ResolveConflictUseCase
import org.nullist.finbox.usecase.SyncDirectoryUseCase
import org.nullist.finbox.usecase.UnregisterDirectoryUseCase
import javax.inject.Inject

@HiltViewModel
class FinboxViewModel @Inject constructor(
    private val queryImages: QueryImagesByStateUseCase,
    private val syncDirectory: SyncDirectoryUseCase,
    private val changeImageState: ChangeImageStateUseCase,
    private val registerDirectory: RegisterDirectoryUseCase,
    private val unregisterDirectory: UnregisterDirectoryUseCase,
    private val queryDirectories: QueryDirectoriesUseCase,
    private val resolveConflictUseCase: ResolveConflictUseCase,
    private val hasDirectoryHistory: HasDirectoryHistoryUseCase,
) : ViewModel() {

    var state by mutableStateOf(FinboxUiState())
        private set

    init {
        viewModelScope.launch { loadDirectories() }
    }

    // --- Selection ---

    fun selectImage(id: Long) {
        state = if (state.selectedIds.contains(id))
            state.copy(selectedIds = state.selectedIds - id)
        else
            state.copy(selectedIds = state.selectedIds + id)
    }

    fun clearSelection() {
        state = state.copy(selectedIds = emptySet())
    }

    // --- Tab ---

    fun changeTab(tab: UiImageState) {
        state = state.copy(currentTab = tab, selectedIds = emptySet())
        val directoryId = state.currentDirectory?.id ?: return
        viewModelScope.launch {
            val directoryPath = state.currentDirectory?.path ?: ""
            val result = queryImages.execute(directoryId, tab.toDomain())
            state = state.copy(
                images = result.getOrElse { emptyList() }.map { it.toUi(directoryId, directoryPath) },
                snackbarMessage = if (result.isFailure) errorMessage(result.exceptionOrNull()) else state.snackbarMessage,
            )
        }
    }

    // --- Directory ---

    fun switchDirectory(directory: UiDirectory) {
        state = state.copy(
            currentDirectory = directory,
            selectedIds = emptySet(),
            dialogState = DialogState.None,
            isLoading = true,
        )
        viewModelScope.launch {
            syncDirectory.execute(directory.id) // best-effort
            val images = queryImages.execute(directory.id, state.currentTab.toDomain())
                .getOrElse { emptyList() }
                .map { it.toUi(directory.id, directory.path) }
            val hasConflicts = queryImages.execute(directory.id, UiImageState.CONFLICT.toDomain())
                .getOrElse { emptyList() }
                .isNotEmpty()
            state = state.copy(images = images, hasConflicts = hasConflicts, isLoading = false)
        }
    }

    // --- Image State ---

    fun changeImageState(imageId: Long, newState: UiImageState) {
        val directoryId = state.currentDirectory?.id ?: return
        viewModelScope.launch {
            val result = changeImageState.execute(directoryId, imageId, newState.toDomain())
            when {
                result is CommandResult.Failure && result.error is DomainError.MoveNameCollision ->
                    state = state.copy(dialogState = DialogState.MoveConflict(imageId, newState))
                result is CommandResult.Failure ->
                    state = state.copy(snackbarMessage = errorMessage(result.error))
                else -> {
                    val imageName = state.images.find { it.id == imageId }?.fileName ?: ""
                    reloadImages(directoryId)
                    state = state.copy(
                        viewingImage = null,
                        snackbarMessage = "'$imageName' 항목이 ${newState.label()} 상태로 변경됨",
                    )
                }
            }
        }
    }

    fun retryChangeImageStateWithStrategy(imageId: Long, newState: UiImageState, strategy: MoveConflictStrategy) {
        val directoryId = state.currentDirectory?.id ?: return
        state = state.copy(dialogState = DialogState.None)
        viewModelScope.launch {
            val result = changeImageState.execute(directoryId, imageId, newState.toDomain(), strategy)
            if (result is CommandResult.Failure) {
                state = state.copy(snackbarMessage = errorMessage(result.error))
            } else {
                val imageName = state.images.find { it.id == imageId }?.fileName ?: ""
                reloadImages(directoryId)
                state = state.copy(
                    viewingImage = null,
                    snackbarMessage = "'$imageName' 항목이 ${newState.label()} 상태로 변경됨",
                )
            }
        }
    }

    fun bulkChangeState(newState: UiImageState) {
        val directoryId = state.currentDirectory?.id ?: return
        val ids = state.selectedIds.toList()
        state = state.copy(selectedIds = emptySet())
        viewModelScope.launch {
            var successCount = 0
            var failCount = 0
            for (id in ids) {
                val result = changeImageState.execute(directoryId, id, newState.toDomain())
                if (result is CommandResult.Failure) failCount++ else successCount++
            }
            reloadImages(directoryId)
            state = state.copy(
                snackbarMessage = if (failCount == 0)
                    "${successCount}개 항목이 ${newState.label()} 상태로 변경되었습니다."
                else
                    "${successCount}개 변경됨, ${failCount}개 실패",
            )
        }
    }

    // --- Directory Management ---

    fun submitAddDirectory(path: String) {
        viewModelScope.launch {
            val hasHistory = hasDirectoryHistory.execute(DirectoryPath(path))
            if (hasHistory) {
                val dir = UiDirectory(id = 0L, path = path, hasHistory = true)
                state = state.copy(dialogState = DialogState.Restore(dir))
            } else {
                addDirectory(path, restoreHistory = false)
            }
        }
    }

    fun addDirectory(path: String, restoreHistory: Boolean) {
        viewModelScope.launch {
            val result = registerDirectory.execute(DirectoryPath(path), startFresh = !restoreHistory)
            when (result) {
                is CommandResult.Failure -> {
                    val msg = if (result.error is DomainError.DuplicateDirectory)
                        "'${path.substringAfterLast('/')}' 폴더는 이미 등록되어 있습니다."
                    else
                        errorMessage(result.error)
                    state = state.copy(snackbarMessage = msg)
                }
                is CommandResult.Success -> {
                    val newDir = result.directory
                    syncDirectory.execute(newDir.id)
                    val dirs = queryDirectories.execute().map { it.toUiDirectory() }
                    val uiDir = newDir.toUiDirectory()
                    state = state.copy(
                        directories = dirs,
                        currentDirectory = uiDir,
                        dialogState = DialogState.None,
                        snackbarMessage = if (restoreHistory) "'${uiDir.name}' 설정 복구됨" else "'${uiDir.name}' 추가됨",
                    )
                    reloadImages(uiDir.id)
                }
            }
        }
    }

    fun removeDirectory(directory: UiDirectory, restoreHidden: Boolean) {
        viewModelScope.launch {
            val result = unregisterDirectory.execute(directory.id, restoreHidden)
            if (result is CommandResult.Failure) {
                state = state.copy(snackbarMessage = errorMessage(result.error))
                return@launch
            }
            val dirs = queryDirectories.execute().map { it.toUiDirectory() }
            val newCurrent = if (state.currentDirectory?.id == directory.id) dirs.firstOrNull()
            else state.currentDirectory
            state = state.copy(
                directories = dirs,
                currentDirectory = newCurrent,
                images = emptyList(),
                hasConflicts = false,
                dialogState = DialogState.None,
                snackbarMessage = if (restoreHidden) "숨김 해제 후 삭제됨" else "유지한 채로 삭제됨",
            )
            newCurrent?.let { reloadImages(it.id) }
        }
    }

    // --- Sync ---

    fun syncCurrentDirectory() {
        val directory = state.currentDirectory ?: return
        viewModelScope.launch {
            state = state.copy(isLoading = true)
            syncDirectory.execute(directory.id)
            reloadImages(directory.id)
            state = state.copy(isLoading = false)
        }
    }

    // --- Conflict ---

    fun resolveConflict(keepImageId: Long) {
        val directoryId = state.currentDirectory?.id ?: return
        viewModelScope.launch {
            val result = resolveConflictUseCase.execute(directoryId, keepImageId)
            if (result is CommandResult.Failure) {
                state = state.copy(snackbarMessage = errorMessage(result.error))
            } else {
                state = state.copy(viewingImage = null)
                reloadImages(directoryId)
                state = state.copy(snackbarMessage = "충돌이 해소되었습니다.")
            }
        }
    }

    // --- Viewer ---

    fun viewImage(image: UiImageFile) {
        state = state.copy(viewingImage = image)
    }

    fun closeImageViewer() {
        state = state.copy(viewingImage = null)
    }

    // --- Dialog ---

    fun showDialog(dialogState: DialogState) {
        state = state.copy(dialogState = dialogState)
    }

    fun closeDialog() {
        state = state.copy(dialogState = DialogState.None)
    }

    // --- Snackbar ---

    fun showSnackbar(message: String) {
        state = state.copy(snackbarMessage = message)
    }

    fun dismissSnackbar() {
        state = state.copy(snackbarMessage = null)
    }

    // --- Helpers ---

    private suspend fun loadDirectories() {
        val dirs = queryDirectories.execute().map { it.toUiDirectory() }
        val first = dirs.firstOrNull()
        state = state.copy(directories = dirs, currentDirectory = first)
        if (first != null) reloadImages(first.id)
    }

    private suspend fun reloadImages(directoryId: Long) {
        val directoryPath = state.directories.find { it.id == directoryId }?.path ?: ""
        val images = queryImages.execute(directoryId, state.currentTab.toDomain())
            .getOrElse { emptyList() }
            .map { it.toUi(directoryId, directoryPath) }
        val hasConflicts = queryImages.execute(directoryId, UiImageState.CONFLICT.toDomain())
            .getOrElse { emptyList() }
            .isNotEmpty()
        state = state.copy(images = images, hasConflicts = hasConflicts)
    }

    private fun errorMessage(error: DomainError?): String = when (error) {
        is DomainError.ConflictStateBlocked -> "충돌 상태이므로 변경할 수 없습니다."
        is DomainError.DuplicateDirectory -> "이미 등록된 폴더입니다."
        is DomainError.InvalidPath -> "유효하지 않은 경로입니다: ${error.reason}"
        is DomainError.ImageNotFound -> "이미지를 찾을 수 없습니다."
        is DomainError.DirectoryNotFound -> "폴더를 찾을 수 없습니다."
        is DomainError.ConflictNotFound -> "충돌 항목을 찾을 수 없습니다."
        is DomainError.MoveNameCollision -> "'${error.fileName}' 이름이 충돌합니다."
        is DomainError.FileSystemError -> "파일 시스템 오류: ${error.cause.message}"
        null -> "알 수 없는 오류가 발생했습니다."
    }

    private fun errorMessage(throwable: Throwable?): String =
        throwable?.message ?: "알 수 없는 오류가 발생했습니다."
}
