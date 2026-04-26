package org.nullist.finbox.ui

enum class UiImageState { UNPROCESSED, KEPT, HIDDEN, CONFLICT }

fun UiImageState.label() = when (this) {
    UiImageState.UNPROCESSED -> "미처리"
    UiImageState.KEPT -> "유지"
    UiImageState.HIDDEN -> "숨김"
    UiImageState.CONFLICT -> "분쟁"
}

data class UiImageFile(
    val id: Long,
    val fileName: String,
    val state: UiImageState,
    val directoryId: Long,
    val filePath: String,
)

data class UiDirectory(
    val id: Long,
    val path: String,
    val hasHistory: Boolean = false,
) {
    val name: String get() = path.substringAfterLast('/')
}

sealed class DialogState {
    object None : DialogState()
    object Manager : DialogState()
    object Add : DialogState()
    data class Restore(val directory: UiDirectory) : DialogState()
    data class Delete(val directory: UiDirectory) : DialogState()
    data class MoveConflict(val imageId: Long, val newState: UiImageState) : DialogState()
}


data class FinboxUiState(
    val directories: List<UiDirectory> = emptyList(),
    val currentDirectory: UiDirectory? = null,
    val currentTab: UiImageState = UiImageState.UNPROCESSED,
    val images: List<UiImageFile> = emptyList(),
    val hasConflicts: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val viewingImage: UiImageFile? = null,
    val dialogState: DialogState = DialogState.None,
    val snackbarMessage: String? = null,
    val isLoading: Boolean = false,
) {
    val filteredImages: List<UiImageFile> get() = images.filter { it.state == currentTab }

    val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
}
