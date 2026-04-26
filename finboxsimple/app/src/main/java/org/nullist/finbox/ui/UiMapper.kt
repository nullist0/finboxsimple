package org.nullist.finbox.ui

import org.nullist.finbox.domain.model.ImageFile
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.domain.model.WatchedDirectory

fun UiImageState.toDomain(): ImageFileState = when (this) {
    UiImageState.UNPROCESSED -> ImageFileState.UNPROCESSED
    UiImageState.KEPT -> ImageFileState.KEPT
    UiImageState.HIDDEN -> ImageFileState.HIDDEN
    UiImageState.CONFLICT -> ImageFileState.CONFLICT
}

fun ImageFileState.toUi(): UiImageState = when (this) {
    ImageFileState.UNPROCESSED -> UiImageState.UNPROCESSED
    ImageFileState.KEPT -> UiImageState.KEPT
    ImageFileState.HIDDEN -> UiImageState.HIDDEN
    ImageFileState.CONFLICT -> UiImageState.CONFLICT
}

fun ImageFile.toUi(directoryId: Long, directoryPath: String): UiImageFile {
    val filePath = if (hidden) "$directoryPath/.finbox/$fileName" else "$directoryPath/$fileName"
    return UiImageFile(
        id = id,
        fileName = fileName,
        state = state.toUi(),
        directoryId = directoryId,
        filePath = filePath,
    )
}

fun WatchedDirectory.toUiDirectory() = UiDirectory(
    id = id,
    path = path.value,
)
