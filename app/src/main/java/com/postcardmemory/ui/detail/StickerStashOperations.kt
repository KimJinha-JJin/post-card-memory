package com.postcardmemory.ui.detail

import android.content.Context
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import com.postcardmemory.utils.PhotoStickerImageStorage
import com.postcardmemory.utils.PhotoStickerStashSource
import com.postcardmemory.utils.StashedPhotoSticker
import com.postcardmemory.utils.StickerStashResult
import com.postcardmemory.utils.StickerStashStorage
import com.postcardmemory.utils.TextLabelStickerStashStorage
import com.postcardmemory.utils.imageFileExtensionForMimeType
import com.postcardmemory.utils.isDecodableStashImage
import java.util.UUID
import kotlinx.coroutines.CancellationException

internal class StashWriteOutcome(
    val saved: Boolean,
    val message: String
)

internal class ImportedStashedPhoto(
    val originalUri: Uri,
    val cutoutUri: Uri?,
    val cutoutSilhouette: List<Offset>?
)

/**
 * 173일차 V2: 스티커 통(사진·텍스트·라벨)의 파일 IO, 꺼내기 복사 및 실패 롤백, 안내 문구 매핑만 맡는다.
 * 화면 상태·코루틴·엽서 Room 저장을 모르고, 모든 IO는 호출자(DetailViewModel)가 Dispatchers.IO에서 부른다.
 */
internal class StickerStashOperations(
    private val context: Context,
    private val cutoutMaker: StickerCutoutMaker
) {

    fun readTextAndLabelStash(): Pair<List<TextStickerItem>, List<LabelStickerItem>> =
        TextLabelStickerStashStorage.texts(context.filesDir) to
            TextLabelStickerStashStorage.labels(context.filesDir)

    fun stashText(item: TextStickerItem): StashWriteOutcome =
        mapTextLabelStashResult(TextLabelStickerStashStorage.stashText(context.filesDir, item))

    fun stashLabel(item: LabelStickerItem): StashWriteOutcome =
        mapTextLabelStashResult(TextLabelStickerStashStorage.stashLabel(context.filesDir, item))

    fun removeText(id: String): Boolean =
        TextLabelStickerStashStorage.removeText(context.filesDir, id)

    fun removeLabel(id: String): Boolean =
        TextLabelStickerStashStorage.removeLabel(context.filesDir, id)

    fun listStashedPhotos(): List<StashedPhotoSticker> =
        StickerStashStorage.list(context.filesDir)

    fun stashPhoto(sticker: PhotoStickerItem): StashWriteOutcome {
        val cutoutUri = sticker.removedBgUri.takeIf { sticker.isBackgroundRemoved }
        val result =
            StickerStashStorage.stash(
                filesDir = context.filesDir,
                source = PhotoStickerStashSource(
                    openOriginal = {
                        context.contentResolver.openInputStream(sticker.originalUri)
                    },
                    originalExtension = stashExtensionFor(sticker.originalUri),
                    openCutout = cutoutUri?.let { uri ->
                        { context.contentResolver.openInputStream(uri) }
                    },
                    isBackgroundRemoved = cutoutUri != null,
                    edgeStyle = sticker.edgeStyle,
                    edgeSeed = sticker.edgeSeed,
                    flipHorizontal = sticker.flipHorizontal,
                    flipVertical = sticker.flipVertical
                ),
                isReadableImage = ::isDecodableStashImage
            )
        val message =
            when (result) {
                is StickerStashResult.Stashed -> "스티커 통에 담았어."
                StickerStashResult.AlreadyStashed -> "이미 스티커 통에 있는 조각이야."
                StickerStashResult.Full ->
                    "스티커 통이 가득 찼어. 갤러리 달력 아래 통에서 조각을 빼고 다시 담아줘."
                StickerStashResult.Failed -> "스티커를 통에 담지 못했어."
            }
        return StashWriteOutcome(
            saved = result is StickerStashResult.Stashed,
            message = message
        )
    }

    /**
     * 통의 조각을 이 엽서 몫으로 복사한다. 통의 파일은 읽기만 하며, 누끼 복사가 실패하면
     * 방금 복사한 원본만 정리하고 null을 돌려 반쪽 스티커가 생기지 않게 한다.
     */
    fun importStashedPhoto(
        postcardId: Long,
        stashed: StashedPhotoSticker,
        remainingStickers: List<PhotoStickerItem>
    ): ImportedStashedPhoto? {
        val originalUri =
            try {
                PhotoStickerImageStorage.copyToStickerOriginalStorage(
                    context = context,
                    postcardId = postcardId,
                    sourceFile = stashed.originalFile
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                null
            } ?: return null

        val cutoutFile = stashed.cutoutFile
            ?: return ImportedStashedPhoto(originalUri, null, null)
        val cutoutUri =
            cutoutMaker.copyToCache(
                sourceUri = Uri.fromFile(cutoutFile),
                newId = UUID.randomUUID().toString()
            )
        if (cutoutUri == null) {
            PhotoStickerImageStorage.deleteOriginalIfUnreferenced(
                context = context,
                deletedUri = originalUri,
                remainingStickers = remainingStickers
            )
            return null
        }
        val silhouette =
            runCatching { cutoutMaker.readSilhouette(cutoutUri) }.getOrNull()
        return ImportedStashedPhoto(originalUri, cutoutUri, silhouette)
    }

    private fun mapTextLabelStashResult(
        result: TextLabelStickerStashStorage.Result
    ): StashWriteOutcome =
        StashWriteOutcome(
            saved = result == TextLabelStickerStashStorage.Result.Saved,
            message = when (result) {
                TextLabelStickerStashStorage.Result.Saved -> "스티커 통에 담았어."
                TextLabelStickerStashStorage.Result.Duplicate -> "이미 스티커 통에 있는 조각이야."
                TextLabelStickerStashStorage.Result.Full ->
                    "이 칸이 가득 찼어. 조각을 길게 눌러 빼고 다시 담아줘."
                TextLabelStickerStashStorage.Result.Failed -> "스티커를 통에 담지 못했어."
            }
        )

    private fun stashExtensionFor(uri: Uri): String =
        if (uri.scheme == "file") {
            uri.path
                ?.substringAfterLast('/')
                ?.substringAfterLast('.', missingDelimiterValue = "")
                ?.takeIf { it.isNotEmpty() }
                ?.let { ".$it" }
                ?: ".jpg"
        } else {
            imageFileExtensionForMimeType(context.contentResolver.getType(uri))
        }
}
