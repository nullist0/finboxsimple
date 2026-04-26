package org.nullist.finbox.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import org.nullist.finbox.domain.model.ImageFileState
import org.nullist.finbox.usecase.fixtures.makeImage

class UiMapperTest {

    @Test
    fun `all UiImageState values map to domain`() {
        UiImageState.entries.forEach { ui ->
            val domain = ui.toDomain()
            assertEquals(ui.name, domain.name)
        }
    }

    @Test
    fun `all ImageFileState values map to ui`() {
        ImageFileState.entries.forEach { domain ->
            val ui = domain.toUi()
            assertEquals(domain.name, ui.name)
        }
    }

    @Test
    fun `round-trip UiImageState toDomain toUi`() {
        UiImageState.entries.forEach { original ->
            assertEquals(original, original.toDomain().toUi())
        }
    }

    @Test
    fun `ImageFile toUi maps all fields`() {
        val image = makeImage(id = 42L, fileName = "photo.jpg", state = ImageFileState.KEPT)
        val ui = image.toUi(directoryId = 7L, directoryPath = "/sdcard/DCIM")
        assertEquals(42L, ui.id)
        assertEquals("photo.jpg", ui.fileName)
        assertEquals(UiImageState.KEPT, ui.state)
        assertEquals(7L, ui.directoryId)
        assertEquals("/sdcard/DCIM/photo.jpg", ui.filePath)
    }

    @Test
    fun `ImageFile toUi computes finbox path when hidden`() {
        val image = makeImage(fileName = "hidden.jpg", hidden = true)
        val ui = image.toUi(directoryId = 1L, directoryPath = "/sdcard/DCIM")
        assertEquals("/sdcard/DCIM/.finbox/hidden.jpg", ui.filePath)
    }
}
