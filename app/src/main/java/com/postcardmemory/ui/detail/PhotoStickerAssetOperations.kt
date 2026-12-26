package com.postcardmemory.ui.detail

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.ui.geometry.Offset
import com.postcardmemory.utils.PhotoStickerImageStorage
import java.io.File
import kotlinx.coroutines.CancellationException

private const val ASSET_OPS_TAG = "DetailViewModel"

/**
 * 173일차 V3: 사진 스티커의 초안 복원 검증·복구, 카메라/갤러리 원본 복사, 누끼 복제 IO만 맡는다.
 * 화면 상태·Undo 기록·참조 기반 삭제 판단을 모르고 코루틴을 시작하지 않는다.
 * 모든 파일 접근은 호출자(DetailViewModel)가 Dispatchers.IO에서 부른다.
 */
internal class PhotoStickerAssetOperations(
    private val context: Context,
    private val cutoutMaker: StickerCutoutMaker
) {

    fun stickerCacheDir(): File = File(context.cacheDir, "photo_stickers")

    /**
     * 초안에 기록된 URI가 실제로 열 수 있는 파일/콘텐츠를 가리키는지 검증하고
     * 모순된 상태를 복구한다. 원본(originalUri)까지 열 수 없는 스티커는
     * 복원 목록에서 제외한다.
     */
    fun validateAndRepairRestoredStickers(
        stickers: List<PhotoStickerItem>
    ): List<PhotoStickerItem> =
        stickers.mapNotNull { sticker ->
            if (!isUriUsable(sticker.originalUri)) {
                Log.w(
                    ASSET_OPS_TAG,
                    "초안 복원 제외(원본 유실): stickerId=${sticker.id}"
                )
                return@mapNotNull null
            }

            val removedBgUsable =
                sticker.removedBgUri?.let { isUriUsable(it) } ?: false

            if (
                shouldClearBackgroundRemoval(
                    isBackgroundRemoved = sticker.isBackgroundRemoved,
                    removedBgUsable = removedBgUsable
                )
            ) {
                Log.w(
                    ASSET_OPS_TAG,
                    "초안 복원 중 누끼 파일 유실, 원본으로 복구: " +
                        "stickerId=${sticker.id}"
                )
                sticker.copy(
                    displayedUri = sticker.originalUri,
                    removedBgUri = null,
                    isBackgroundRemoved = false
                )
            } else {
                sticker
            }
        }

    fun copyCameraOriginal(
        postcardId: Long,
        captureFile: File
    ): Uri? =
        try {
            PhotoStickerImageStorage.copyToStickerOriginalStorage(
                context = context,
                postcardId = postcardId,
                sourceFile = captureFile
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            null
        } finally {
            if (captureFile.exists()) {
                captureFile.delete()
            }
        }

    fun copyGalleryOriginal(
        postcardId: Long,
        sourceUri: Uri
    ): Uri? =
        try {
            PhotoStickerImageStorage.copyToStickerOriginalStorage(
                context = context,
                postcardId = postcardId,
                sourceUri = sourceUri
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            null
        }

    fun buildDuplicatedCutoutSticker(
        original: PhotoStickerItem,
        sourceUri: Uri,
        newId: String,
        duplicateOffset: Offset?
    ): PhotoStickerItem {
        val copiedUri =
            cutoutMaker.copyToCache(
                sourceUri = sourceUri,
                newId = newId
            )

        val fallbackUri =
            copiedUri ?: sourceUri.takeIf {
                isFileUriReadable(it)
            }

        return if (fallbackUri != null) {
            original.copy(
                id = newId,
                offset = duplicateOffset,
                removedBgUri = fallbackUri,
                displayedUri = fallbackUri
            )
        } else {
            // 원본 누끼 파일이 복사 도중 사라진 경우 원본 사진으로 대체
            original.copy(
                id = newId,
                offset = duplicateOffset,
                removedBgUri = null,
                displayedUri = original.originalUri,
                isBackgroundRemoved = false
            )
        }
    }

    private fun isUriUsable(uri: Uri): Boolean {
        if (uri.scheme == "file") {
            val path = uri.path ?: return false
            return isReadableNonEmptyFile(File(path))
        }

        return runCatching {
            context.contentResolver
                .openInputStream(uri)
                ?.use { true }
                ?: false
        }.getOrDefault(false)
    }

    private fun isFileUriReadable(uri: Uri): Boolean {
        val path = uri.path ?: return false
        val file = File(path)
        return file.exists() && file.canRead()
    }
}
