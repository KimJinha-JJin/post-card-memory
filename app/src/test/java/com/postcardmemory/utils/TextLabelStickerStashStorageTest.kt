package com.postcardmemory.utils

import androidx.compose.ui.geometry.Offset
import com.postcardmemory.ui.detail.LabelStickerItem
import com.postcardmemory.ui.detail.LabelTapeStyle
import com.postcardmemory.ui.detail.TextStickerItem
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TextLabelStickerStashStorageTest {
    @get:Rule val folder = TemporaryFolder()
    private val root get() = folder.root

    @Test fun independentCopiesPreserveAppearanceAndOriginalPhotoIndex() {
        val photoIndex = File(root, "sticker_stash/index.txt").apply { parentFile!!.mkdirs(); writeText("original") }
        val text = TextStickerItem(text = "오늘", offset = Offset(4f, 8f), scale = 2f, rotationDegrees = 43f, colorArgb = 12L, outlineColorArgb = 34L)
        val label = LabelStickerItem(text = "SUMMER", style = LabelTapeStyle.CUSTOM, customTapeColorArgb = 99L, offset = Offset(8f, 4f), rotationDegrees = 10f)
        assertEquals(TextLabelStickerStashStorage.Result.Saved, TextLabelStickerStashStorage.stashText(root, text))
        assertEquals(TextLabelStickerStashStorage.Result.Saved, TextLabelStickerStashStorage.stashLabel(root, label))
        val storedText = TextLabelStickerStashStorage.texts(root).single()
        val storedLabel = TextLabelStickerStashStorage.labels(root).single()
        assertNotEquals(text.id, storedText.id)
        assertEquals(text.copy(id = storedText.id, offset = null, scale = 1f, rotationDegrees = 0f), storedText)
        assertEquals(label.copy(id = storedLabel.id, offset = null, scale = 1f, rotationDegrees = 0f), storedLabel)
        assertEquals(TextLabelStickerStashStorage.Result.Duplicate, TextLabelStickerStashStorage.stashText(root, text))
        assertEquals("original", photoIndex.readText())
        assertTrue(TextLabelStickerStashStorage.removeText(root, storedText.id))
        assertTrue(TextLabelStickerStashStorage.texts(root).isEmpty())
        assertEquals(listOf(storedLabel), TextLabelStickerStashStorage.labels(root))
        assertEquals("original", photoIndex.readText())
    }

    @Test fun corruptOrFutureIndexIsNeverOverwritten() {
        val path = File(root, "text_sticker_stash/index.txt").apply { parentFile!!.mkdirs() }
        for (content in listOf("99\nfuture data", "1\nbad row")) {
            path.writeText(content)
            assertEquals(TextLabelStickerStashStorage.Result.Failed, TextLabelStickerStashStorage.stashText(root, TextStickerItem(text = "new")))
            assertFalse(TextLabelStickerStashStorage.removeText(root, "unknown"))
            assertEquals(content, path.readText())
        }
    }

    @Test fun capacityAndInvalidTextDoNotAlterExistingItems() {
        repeat(TextLabelStickerStashStorage.MAX_ITEMS) { index ->
            assertEquals(TextLabelStickerStashStorage.Result.Saved, TextLabelStickerStashStorage.stashText(root, TextStickerItem(text = "$index")))
        }
        val before = TextLabelStickerStashStorage.texts(root)
        assertEquals(TextLabelStickerStashStorage.Result.Full, TextLabelStickerStashStorage.stashText(root, TextStickerItem(text = "extra")))
        assertEquals(TextLabelStickerStashStorage.Result.Failed, TextLabelStickerStashStorage.stashText(root, TextStickerItem(text = "x\ty")))
        assertEquals(before, TextLabelStickerStashStorage.texts(root))
    }
}
