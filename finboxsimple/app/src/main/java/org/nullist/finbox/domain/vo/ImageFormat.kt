package org.nullist.finbox.domain.vo

enum class ImageFormat {
    JPG, PNG, WEBP;

    companion object {
        fun fromExtension(ext: String): ImageFormat? = when (ext.lowercase()) {
            "jpg", "jpeg" -> JPG
            "png" -> PNG
            "webp" -> WEBP
            else -> null
        }
    }
}
