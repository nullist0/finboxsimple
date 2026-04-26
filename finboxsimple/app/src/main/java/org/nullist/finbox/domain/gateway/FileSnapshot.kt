package org.nullist.finbox.domain.gateway

import org.nullist.finbox.domain.vo.FileHash

data class FileSnapshot(
    val fileName: String,
    val lastModified: Long,
    val hash: FileHash,
    val isInFinbox: Boolean
)

data class RawFileSnapshot(
    val fileName: String,
    val lastModified: Long,
    val isInFinbox: Boolean
)
