package org.nullist.finbox.domain.model

import org.nullist.finbox.domain.event.DomainEvent
import org.nullist.finbox.domain.gateway.FileSnapshot
import org.nullist.finbox.domain.vo.DirectoryPath
import org.nullist.finbox.domain.vo.FileIdentity
import org.nullist.finbox.domain.vo.FilePath

data class WatchedDirectory(
    val id: Long,
    val path: DirectoryPath,
    val images: List<ImageFile>
) {
    fun registerImage(snapshot: FileSnapshot): CommandResult {
        val identity = FileIdentity(snapshot.fileName, snapshot.hash)
        val conflictCandidate = images.find { it.identity == identity && it.hidden != snapshot.isInFinbox }

        if (conflictCandidate != null) {
            val newImage = buildNewImage(snapshot)
            val newDirectory = copy(images = images + newImage)
            val path1 = filePath(conflictCandidate)
            val path2 = filePath(newImage)
            val event = DomainEvent.BitComparisonNeeded(conflictCandidate.id, newImage.id, path1, path2)
            return CommandResult.Success(newDirectory, listOf(event))
        }

        val newImage = buildNewImage(snapshot)
        return CommandResult.Success(copy(images = images + newImage), emptyList())
    }

    fun changeState(imageId: Long, newState: ImageFileState): CommandResult {
        val image = images.find { it.id == imageId }
            ?: return CommandResult.Failure(DomainError.ImageNotFound(imageId))

        if (image.state == ImageFileState.CONFLICT) {
            return CommandResult.Failure(DomainError.ConflictStateBlocked(imageId))
        }

        if (image.state == newState) {
            return CommandResult.Success(this, emptyList())
        }

        val events = mutableListOf<DomainEvent>()
        when {
            newState == ImageFileState.HIDDEN ->
                events += DomainEvent.ImageMovedToFinbox(imageId, image.fileName, path)
            image.state == ImageFileState.HIDDEN ->
                events += DomainEvent.ImageRestoredFromFinbox(imageId, image.fileName, path)
        }

        val updatedImage = image.copy(state = newState, hidden = newState == ImageFileState.HIDDEN)
        val updatedImages = images.map { if (it.id == imageId) updatedImage else it }
        val newDirectory = copy(images = updatedImages)

        if (updatedImages.none { it.hidden }) {
            events += DomainEvent.FinboxFolderEmpty(path)
        }

        return CommandResult.Success(newDirectory, events)
    }

    fun sync(snapshots: List<FileSnapshot>): CommandResult =
        detectRenames(snapshots)
            .then { it.detectDeletions(snapshots) }
            .then { it.detectContentChanges(snapshots) }
            .then { it.registerNewFiles(snapshots) }
            .then { it.checkConflicts() }

    fun resolveConflict(keepImageId: Long): CommandResult {
        val keepImage = images.find { it.id == keepImageId }
            ?: return CommandResult.Failure(DomainError.ImageNotFound(keepImageId))

        if (keepImage.state != ImageFileState.CONFLICT) {
            return CommandResult.Failure(DomainError.ConflictNotFound(keepImageId))
        }

        val discardImage = images.find {
            it.id != keepImageId && it.state == ImageFileState.CONFLICT && it.fileName == keepImage.fileName
        } ?: return CommandResult.Failure(DomainError.ConflictNotFound(keepImageId))

        val restoredState = keepImage.previousState ?: ImageFileState.UNPROCESSED
        val restoredImage = keepImage.copy(state = restoredState, previousState = null, hidden = restoredState == ImageFileState.HIDDEN)
        val updatedImages = images
            .filter { it.id != discardImage.id }
            .map { if (it.id == keepImageId) restoredImage else it }

        val events = mutableListOf<DomainEvent>(
            DomainEvent.ImageDeleted(discardImage.id, filePath(discardImage), discardImage.hidden),
            DomainEvent.ConflictResolved(keepImageId)
        )
        if (updatedImages.none { it.hidden }) {
            events += DomainEvent.FinboxFolderEmpty(path)
        }

        return CommandResult.Success(copy(images = updatedImages), events)
    }

    fun applyBitComparisonResult(image1Id: Long, image2Id: Long, areSame: Boolean): CommandResult {
        val image1 = images.find { it.id == image1Id }
            ?: return CommandResult.Failure(DomainError.ImageNotFound(image1Id))
        val image2 = images.find { it.id == image2Id }
            ?: return CommandResult.Failure(DomainError.ImageNotFound(image2Id))

        if (!areSame) return CommandResult.Success(this, emptyList())

        // Idempotent: if both already CONFLICT, nothing to do
        if (image1.state == ImageFileState.CONFLICT && image2.state == ImageFileState.CONFLICT) {
            return CommandResult.Success(this, emptyList())
        }

        val updated1 = if (image1.state != ImageFileState.CONFLICT)
            image1.copy(state = ImageFileState.CONFLICT, previousState = image1.state)
        else image1
        val updated2 = if (image2.state != ImageFileState.CONFLICT)
            image2.copy(state = ImageFileState.CONFLICT, previousState = image2.state)
        else image2

        val updatedImages = images.map {
            when (it.id) {
                image1Id -> updated1
                image2Id -> updated2
                else -> it
            }
        }

        return CommandResult.Success(
            copy(images = updatedImages),
            listOf(DomainEvent.ConflictDetected(image1Id, image2Id))
        )
    }

    fun unregister(restoreHidden: Boolean): CommandResult {
        val hiddenImages = images.filter { it.hidden }
        val events = mutableListOf<DomainEvent>()

        for (image in hiddenImages) {
            if (restoreHidden) {
                events += DomainEvent.ImageRestoredFromFinbox(image.id, image.fileName, path)
            } else {
                events += DomainEvent.ImageDeleted(image.id, filePath(image), fromFinbox = true)
            }
        }
        if (hiddenImages.isNotEmpty()) {
            events += DomainEvent.FinboxFolderEmpty(path)
        }

        return CommandResult.Success(this, events)
    }

    private fun detectRenames(snapshots: List<FileSnapshot>): CommandResult {
        val snapshotByIdentity = snapshots.associateBy { FileIdentity(it.fileName, it.hash) }
        val snapshotFileNames = snapshots.map { it.fileName }.toSet()

        var current = this
        for (image in images) {
            // Image is gone by identity but might have been renamed (same hash, different name)
            if (snapshotByIdentity.containsKey(image.identity)) continue
            if (image.fileName in snapshotFileNames) continue

            val renamed = snapshots.find { snap ->
                snap.hash == image.hash &&
                    snap.fileName !in images.map { it.fileName } &&
                    snap.isInFinbox == image.hidden
            } ?: continue

            // Multiple images with same hash: skip rename detection to avoid ambiguity
            if (images.count { it.hash == image.hash } > 1) continue

            val updatedImage = image.copy(fileName = renamed.fileName)
            current = current.copy(images = current.images.map { if (it.id == image.id) updatedImage else it })
        }

        return CommandResult.Success(current, emptyList())
    }

    private fun detectDeletions(snapshots: List<FileSnapshot>): CommandResult {
        val snapshotIdentities = snapshots.map { FileIdentity(it.fileName, it.hash) }.toSet()
        val snapshotFileNames = snapshots.map { it.fileName }.toSet()

        val remaining = images.filter { image ->
            image.identity in snapshotIdentities || image.fileName in snapshotFileNames
        }

        return CommandResult.Success(copy(images = remaining), emptyList())
    }

    private fun detectContentChanges(snapshots: List<FileSnapshot>): CommandResult {
        val snapshotByName = snapshots.associateBy { it.fileName }

        val remaining = images.filter { image ->
            val snap = snapshotByName[image.fileName] ?: return@filter true
            snap.hash == image.hash
        }

        return CommandResult.Success(copy(images = remaining), emptyList())
    }

    private fun registerNewFiles(snapshots: List<FileSnapshot>): CommandResult {
        val existingFileNames = images.map { it.fileName }.toSet()
        val newSnapshots = snapshots.filter { it.fileName !in existingFileNames }

        return newSnapshots.fold(CommandResult.Success(this, emptyList()) as CommandResult) { acc, snap ->
            acc.then { it.registerImage(snap) }
        }
    }

    private fun checkConflicts(): CommandResult {
        val hiddenByName = images.filter { it.hidden }.groupBy { it.fileName }
        val visibleByName = images.filter { !it.hidden }.groupBy { it.fileName }

        val events = mutableListOf<DomainEvent>()
        for ((name, hiddenGroup) in hiddenByName) {
            val visibleGroup = visibleByName[name] ?: continue
            for (hidden in hiddenGroup) {
                for (visible in visibleGroup) {
                    if (hidden.hash == visible.hash) {
                        events += DomainEvent.BitComparisonNeeded(
                            hidden.id, visible.id,
                            filePath(hidden), filePath(visible)
                        )
                    }
                }
            }
        }

        return CommandResult.Success(this, events)
    }

    private fun buildNewImage(snapshot: FileSnapshot): ImageFile {
        val nextId = (images.maxOfOrNull { it.id } ?: 0L) + 1L
        return ImageFile(
            id = nextId,
            fileName = snapshot.fileName,
            hash = snapshot.hash,
            lastModified = snapshot.lastModified,
            state = if (snapshot.isInFinbox) ImageFileState.HIDDEN else ImageFileState.UNPROCESSED,
            previousState = null,
            hidden = snapshot.isInFinbox
        )
    }

    private fun filePath(image: ImageFile): FilePath {
        val dir = if (image.hidden) path.finboxPath.value else path.value
        return FilePath("$dir/${image.fileName}")
    }
}
