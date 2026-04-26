package org.nullist.finbox.domain.vo

@JvmInline
value class DirectoryPath(val value: String) {
    val finboxPath: DirectoryPath get() = DirectoryPath("$value/.finbox")
}
