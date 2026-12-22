package com.postcardmemory.utils

import com.postcardmemory.ui.detail.LabelStickerItem
import com.postcardmemory.ui.detail.TextStickerItem
import com.postcardmemory.ui.detail.deserializeLabelStickerItem
import com.postcardmemory.ui.detail.deserializeTextStickerItem
import com.postcardmemory.ui.detail.serialize
import java.io.File
import java.io.IOException
import java.util.UUID

/** Independent of the existing photo stash and the postcard's draft/confirmed files. */
internal object TextLabelStickerStashStorage {
    private const val VERSION = "1"
    const val MAX_ITEMS = 60

    enum class Result { Saved, Duplicate, Full, Failed }

    @Synchronized
    fun texts(root: File): List<TextStickerItem> = file(root, "text")?.let(::readTexts).orEmpty()

    @Synchronized
    fun labels(root: File): List<LabelStickerItem> = file(root, "label")?.let(::readLabels).orEmpty()

    @Synchronized
    fun stashText(root: File, item: TextStickerItem): Result {
        val stored = item.copy(id = UUID.randomUUID().toString(), offset = null, scale = 1f, rotationDegrees = 0f)
        if (!validText(stored.text)) return Result.Failed
        val path = file(root, "text") ?: return Result.Failed
        val list = readTexts(path) ?: return Result.Failed
        if (list.any { it.text == stored.text && it.colorArgb == stored.colorArgb && it.outlineColorArgb == stored.outlineColorArgb }) return Result.Duplicate
        if (list.size >= MAX_ITEMS) return Result.Full
        return if (write(path, listOf(stored) + list, TextStickerItem::serialize)) Result.Saved else Result.Failed
    }

    @Synchronized
    fun stashLabel(root: File, item: LabelStickerItem): Result {
        val stored = item.copy(id = UUID.randomUUID().toString(), offset = null, scale = 1f, rotationDegrees = 0f)
        if (!validText(stored.text)) return Result.Failed
        val path = file(root, "label") ?: return Result.Failed
        val list = readLabels(path) ?: return Result.Failed
        if (list.any { it.text == stored.text && it.style == stored.style && it.customTapeColorArgb == stored.customTapeColorArgb }) return Result.Duplicate
        if (list.size >= MAX_ITEMS) return Result.Full
        return if (write(path, listOf(stored) + list, LabelStickerItem::serialize)) Result.Saved else Result.Failed
    }

    @Synchronized
    fun removeText(root: File, id: String): Boolean {
        val path = file(root, "text") ?: return false
        val list = readTexts(path) ?: return false
        return list.any { it.id == id } && write(path, list.filterNot { it.id == id }, TextStickerItem::serialize)
    }

    @Synchronized
    fun removeLabel(root: File, id: String): Boolean {
        val path = file(root, "label") ?: return false
        val list = readLabels(path) ?: return false
        return list.any { it.id == id } && write(path, list.filterNot { it.id == id }, LabelStickerItem::serialize)
    }

    private fun validText(text: String) = text.isNotBlank() && text.none { it == '\n' || it == '\r' || it == '\t' }

    private fun file(root: File, kind: String): File? = try {
        val expected = File(root.canonicalFile, "${kind}_sticker_stash/index.txt")
        expected.takeIf { it.canonicalFile == it }
    } catch (_: IOException) { null }

    private fun readTexts(path: File) = read(path, ::deserializeTextStickerItem, TextStickerItem::serialize, TextStickerItem::id)
    private fun readLabels(path: File) = read(path, ::deserializeLabelStickerItem, LabelStickerItem::serialize, LabelStickerItem::id)

    private fun <T> read(path: File, decode: (String) -> T?, encode: (T) -> String, id: (T) -> String): List<T>? {
        if (!path.exists()) return emptyList()
        return try {
            val lines = path.readLines()
            if (lines.firstOrNull() != VERSION) return null
            val entries = lines.drop(1).map { line ->
                val item = decode(line) ?: return null
                if (encode(item) != line) return null
                item
            }
            if (entries.map(id).distinct().size != entries.size) return null
            entries
        } catch (_: IOException) {
            null
        }
    }

    private fun <T> write(path: File, list: List<T>, encode: (T) -> String): Boolean =
        ConfirmedEditStateStorage.writeTextAtomically(path, (listOf(VERSION) + list.map(encode)).joinToString("\n"))
}
