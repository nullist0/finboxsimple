package org.nullist.finbox.domain.vo

@JvmInline
value class FilePath(val value: String) {
    val parent: DirectoryPath get() = DirectoryPath(value.substringBeforeLast('/'))
    val fileName: String get() = value.substringAfterLast('/')
    val extension: String get() = fileName.substringAfterLast('.', "")
}
