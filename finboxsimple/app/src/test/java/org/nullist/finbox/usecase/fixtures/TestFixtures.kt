package org.nullist.finbox.usecase.fixtures

import org.nullist.finbox.domain.model.ImageFile
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.domain.model.WatchedDirectory
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FileHash

fun makeDirectory(
    id: Long = 1L,
    path: String = "/sdcard/DCIM",
    images: List<ImageFile> = emptyList()
) = WatchedDirectory(id = id, path = DirectoryPath(path), images = images)

fun makeImage(
    id: Long = 1L,
    fileName: String = "image.jpg",
    hash: String = "hash-$id",
    lastModified: Long = 1000L,
    state: ImageFileState = ImageFileState.UNPROCESSED,
    previousState: ImageFileState? = null,
    hidden: Boolean = false
) = ImageFile(
    id = id,
    fileName = fileName,
    hash = FileHash(hash),
    lastModified = lastModified,
    state = state,
    previousState = previousState,
    hidden = hidden
)

fun makeConflictPair(
    dirId: Long = 1L,
    fileName: String = "photo.jpg",
    hash: String = "conflict-hash"
): WatchedDirectory = makeDirectory(
    id = dirId,
    images = listOf(
        makeImage(id = 1L, fileName = fileName, hash = hash, state = ImageFileState.CONFLICT, previousState = ImageFileState.UNPROCESSED, hidden = false),
        makeImage(id = 2L, fileName = fileName, hash = hash, state = ImageFileState.CONFLICT, previousState = ImageFileState.HIDDEN, hidden = true)
    )
)
