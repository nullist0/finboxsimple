package org.nullist.finbox.domain.model

enum class SyncLogType {
    FILE_DISCOVERED, FILE_REMOVED, FILE_RENAMED,
    CONTENT_CHANGED, STATE_CHANGED, DIRECTORY_REGISTERED, DIRECTORY_UNREGISTERED
}

data class SyncLog(
    val type: SyncLogType,
    val fileName: String,
    val detail: String? = null
)
