package org.nullist.finbox.domain.model

import org.nullist.finbox.domain.vo.FileHash
import org.nullist.finbox.domain.vo.FileIdentity

data class ImageFile(
    val id: Long,
    val fileName: String,
    val hash: FileHash,
    val lastModified: Long,
    val state: ImageFileState,
    // non-null only when state == CONFLICT; stores state to restore on conflict resolution
    val previousState: ImageFileState?,
    val hidden: Boolean
) {
    val identity: FileIdentity get() = FileIdentity(fileName, hash)
}
