package com.postcardmemory.ui.detail

import android.net.Uri
import com.postcardmemory.utils.ConfirmedEditTransaction
import com.postcardmemory.utils.DecorationStateFile
import com.postcardmemory.utils.PostcardAssetDirectory
import com.postcardmemory.utils.PostcardDraftStorage
import com.postcardmemory.utils.isInsideDirectory
import java.io.File
import java.io.IOException

/**
 * 121일차: 완료 저장에서 준비까지 끝난 스티커 목록(확정 누끼 경로로 바뀐 상태)과, 교체가
 * 성공하면 더 이상 화면이 가리키지 않게 될 캐시 누끼. 교체 성공 전에는 화면에도 캐시에도
 * 반영하지 않는다.
 */
internal class StagedStickerSave(
    val stickers: List<PhotoStickerItem>,
    val releasedCacheSources: List<Uri>
)

/**
 * 장식 여섯 종의 확정 상태 파일과 누끼 파일을 읽고, 저장할 내용을 준비하는 일만 맡는다.
 * 172일차에 DetailViewModel에서 나눴다.
 *
 * 화면 상태·"원래대로" 기준선·되돌리기 기록을 모르고 아무것도 기억하지 않는다. 넘겨받은 목록만
 * 보고 결과를 돌려준다. 언제 무엇을 어떤 순서로 저장할지, 준비한 것을 실제로 교체할지
 * ([ConfirmedEditTransaction.commit]), 결과를 화면에 반영할지는 DetailViewModel이 정한다.
 *
 * 파일을 다루므로 Dispatchers.IO에서 부른다. 폴더 위치는 처음 쓸 때 읽는다.
 */
internal class ConfirmedDecorationFiles(
    private val filesDir: () -> File,
    private val cacheDir: () -> File
) {

    /** 한 종류의 확정 상태를 [transaction]에 준비한다. 확정 파일은 교체 전까지 그대로다. */
    fun <T> stage(
        kind: DecorationStateFile,
        postcardId: Long,
        items: List<T>,
        transaction: ConfirmedEditTransaction,
        serialize: (T) -> String
    ): Boolean =
        transaction.stageText(
            targetFile = kind.file(filesDir(), postcardId),
            content = items.joinToString("\n") { serialize(it) }
        )

    /** 확정 저장된 한 종류를 읽는다. 파일이 없으면 빈 목록이고, 읽지 못한 줄만 건너뛴다. */
    fun <T : Any> read(
        kind: DecorationStateFile,
        postcardId: Long,
        deserialize: (String) -> T?
    ): List<T> {
        val file = kind.file(filesDir(), postcardId)
        if (!file.exists()) return emptyList()
        return file.readLines()
            .filter { it.isNotBlank() }
            .mapNotNull(deserialize)
    }

    /**
     * 스티커 확정 상태를 [transaction]에 준비한다. 확정 누끼 복사와 상태 파일은 임시 파일로만
     * 쓰고, 기존 확정 파일·캐시 누끼는 건드리지 않는다. 준비에 실패하면 null을 반환한다(호출자가
     * [ConfirmedEditTransaction.discard]).
     */
    fun stageStickers(
        postcardId: Long,
        stickers: List<PhotoStickerItem>,
        transaction: ConfirmedEditTransaction
    ): StagedStickerSave? {
        val persisted =
            persistAll(
                stickers = stickers,
                persistDir = confirmedBackgroundDir(postcardId),
                transaction = transaction
            ) ?: return null

        val staged =
            stage(
                kind = DecorationStateFile.PHOTO_STICKER,
                postcardId = postcardId,
                items = persisted,
                transaction = transaction
            ) { it.serialize() }
        if (!staged) {
            return null
        }

        return StagedStickerSave(
            stickers = persisted,
            releasedCacheSources = releasedCacheSources(before = stickers, after = persisted)
        )
    }

    /** 확정 저장된 스티커를 읽고, 누끼가 가리키는 파일이 살아 있는지 확인해 고친다. */
    fun readStickers(postcardId: Long): List<PhotoStickerItem> {
        val persistDir = confirmedBackgroundDir(postcardId)
        return read(DecorationStateFile.PHOTO_STICKER, postcardId, ::deserializePhotoStickerItem)
            .map { restoreBackground(sticker = it, persistDir = persistDir) }
    }

    /**
     * 초안을 저장하기 전에 배경제거된 스티커의 누끼 파일을 캐시에서
     * draft_sticker_bgs/<postcardId>/로 승격한다. 캐시는 OS가 언제든 비울 수 있어, 이 승격이
     * 없으면 완료 버튼을 누르지 않고 나간 초안이 참조하는 누끼 파일이 다음 진입 전에 사라질 수
     * 있다. 승격에 실패한 스티커가 하나라도 있으면 null을 반환해 이번 초안 저장 전체를 실패로
     * 처리하고, 이미 저장된 초안은 손상시키지 않는다.
     *
     * undo/redo 스택이 아직 캐시 경로를 참조 중일 수 있으니 캐시 원본은 지우지 않는다.
     */
    fun promoteDraftStickers(
        postcardId: Long,
        stickers: List<PhotoStickerItem>
    ): List<PhotoStickerItem>? =
        persistAll(
            stickers = stickers,
            persistDir = PostcardDraftStorage.draftStickerBackgroundDir(filesDir(), postcardId),
            transaction = null
        )

    /**
     * 누끼 파일이 사라졌지만 확정 사본이 남은 스티커는 그 사본을 가리키게 한다. 완료 저장이
     * 쓰는 것과 같은 대체본이라, 완료 직전 초안이 완료 저장보다 먼저 실패하지 않는다(179일차).
     */
    fun withConfirmedCutoutFallback(
        postcardId: Long,
        stickers: List<PhotoStickerItem>
    ): List<PhotoStickerItem> =
        stickers.map { sticker ->
            val source = sticker.removedBgUri
            val missing = source == null || uriToLocalStickerFile(source)?.canRead() == false
            val confirmed = File(confirmedBackgroundDir(postcardId), "${sticker.id}.png").canonicalFile
            if (sticker.isBackgroundRemoved && missing && confirmed.canRead()) {
                Uri.fromFile(confirmed).let { sticker.copy(displayedUri = it, removedBgUri = it) }
            } else {
                sticker
            }
        }

    /**
     * 누끼를 옮겨 적은 뒤([after]) 스티커가 더 이상 가리키지 않게 된 캐시 누끼 주소. 지워도
     * 되는지는 여기서 정하지 않는다 — undo/redo와 확정 기준선을 아는 호출자가 확인하고 지운다.
     */
    fun releasedCacheSources(
        before: List<PhotoStickerItem>,
        after: List<PhotoStickerItem>
    ): List<Uri> {
        val stickerCacheDir =
            File(cacheDir(), "photo_stickers").canonicalFile

        return before.zip(after).mapNotNull { (previous, persisted) ->
            val source = previous.removedBgUri ?: return@mapNotNull null
            if (source == persisted.removedBgUri) return@mapNotNull null
            val sourceFile = uriToLocalStickerFile(source) ?: return@mapNotNull null
            source.takeIf { isInsideDirectory(stickerCacheDir, sourceFile.canonicalFile) }
        }
    }

    private fun confirmedBackgroundDir(postcardId: Long): File =
        PostcardAssetDirectory.CONFIRMED_STICKER_BACKGROUNDS
            .directory(filesDir(), postcardId)

    /** 하나라도 실패하면 거기서 멈추고 null. */
    private fun persistAll(
        stickers: List<PhotoStickerItem>,
        persistDir: File,
        transaction: ConfirmedEditTransaction?
    ): List<PhotoStickerItem>? {
        if (
            !persistDir.exists() &&
            !persistDir.mkdirs()
        ) {
            return null
        }

        return stickers.map { sticker ->
            persistBackground(
                sticker = sticker,
                persistDir = persistDir,
                transaction = transaction
            ) ?: return null
        }
    }

    /**
     * 스티커의 누끼(배경제거) 이미지를 persistDir로 승격한다. 초안 저장
     * (draft_sticker_bgs/<postcardId>)과 확정 저장(sticker_bgs/<postcardId>)
     * 양쪽에서 재사용하므로, 원본 위치가 캐시든 다른 영구 디렉터리(예: 초안
     * 전용 폴더)든 모두 처리할 수 있어야 한다. 승격에 필요한 원본 파일을
     * 끝내 찾지 못하면 null을 반환해 저장 전체를 실패로 처리하게 한다 —
     * 이전에는 이 경우 조용히 isBackgroundRemoved=false로 격하시켜 사용자가
     * 모르는 새 누끼 편집 내용이 사라졌다.
     *
     * transaction(121일차): 확정 저장은 [ConfirmedEditTransaction]을 넘겨 누끼를
     * `<id>.png` 옆 임시 파일로만 준비한다. 같은 id의 기존 확정 누끼는 교체 전까지
     * 그대로라, 뒤이은 다른 종류의 저장이 실패해도 기존 확정본이 바뀌지 않는다. 초안
     * 자동저장은 null을 넘겨 초안 전용 폴더에 바로 복사한다.
     *
     * 이 함수는 캐시 원본을 지우지 않는다. 확정 저장은 교체가 성공한 뒤 정리 후보로
     * 넘겨 참조 확인을 거쳐 지우고(DetailViewModel.saveEditsAndClearDraft), 초안 자동저장은
     * undo/redo가 아직 캐시 경로를 가리킬 수 있어 남겨 둔다 — cacheDir는 OS가 회수 가능한
     * 영역이다.
     */
    private fun persistBackground(
        sticker: PhotoStickerItem,
        persistDir: File,
        transaction: ConfirmedEditTransaction?
    ): PhotoStickerItem? {
        if (!sticker.isBackgroundRemoved) {
            return sticker
        }

        val removedUri =
            sticker.removedBgUri
        val destFile =
            File(
                persistDir,
                "${sticker.id}.png"
            ).canonicalFile

        if (removedUri == null) {
            val restoredFile =
                destFile.takeIf {
                    it.exists() && it.canRead()
                }
            val restoredUri =
                restoredFile?.let { Uri.fromFile(it) }
                    ?: return null

            return sticker.copy(
                displayedUri = restoredUri,
                removedBgUri = restoredUri,
                isBackgroundRemoved = true
            )
        }

        if (removedUri.scheme != "file") {
            return sticker.copy(
                displayedUri = removedUri,
                removedBgUri = removedUri,
                isBackgroundRemoved = true
            )
        }

        val srcPath =
            removedUri.path
                ?: return null
        val srcFile =
            File(srcPath).canonicalFile

        // 이미 이 목적지 파일 자체를 가리키고 있다면(같은 postcardId로
        // 같은 종류의 디렉터리에 재저장하는 경우) 복사가 필요 없다.
        val finalFile =
            if (srcFile == destFile) {
                srcFile.takeIf { it.exists() && it.canRead() }
                    ?: destFile.takeIf { it.exists() && it.canRead() }
            } else if (
                srcFile.exists() &&
                srcFile.canRead()
            ) {
                if (transaction != null) {
                    // 교체(commit)가 끝나면 destFile이 생긴다. 준비 실패는 저장 실패다.
                    if (!transaction.stageCopy(srcFile, destFile)) {
                        return null
                    }
                    destFile
                } else {
                    val copied =
                        try {
                            srcFile.copyTo(
                                destFile,
                                overwrite = true
                            )
                            true
                        } catch (_: IOException) {
                            // 예전에는 잡지 않아 초안 자동저장 코루틴이 앱을 종료시켰다(121일차).
                            false
                        }
                    if (!copied) {
                        return null
                    }
                    if (
                        destFile.exists() &&
                        destFile.canRead()
                    ) {
                        destFile
                    } else {
                        srcFile
                    }
                }
            } else if (
                destFile.exists() &&
                destFile.canRead()
            ) {
                destFile
            } else {
                null
            }

        val finalUri =
            finalFile?.let { Uri.fromFile(it) }
                ?: return null

        return sticker.copy(
            displayedUri = finalUri,
            removedBgUri = finalUri,
            isBackgroundRemoved = true
        )
    }

    private fun restoreBackground(
        sticker: PhotoStickerItem,
        persistDir: File
    ): PhotoStickerItem {
        if (!sticker.isBackgroundRemoved) {
            return sticker.copy(
                displayedUri = sticker.originalUri,
                removedBgUri = null,
                isBackgroundRemoved = false
            )
        }

        val persistedFile =
            File(
                persistDir,
                "${sticker.id}.png"
            )
        val removedFile =
            sticker.removedBgUri
                ?.takeIf { it.scheme == "file" }
                ?.path
                ?.let { File(it) }
        val validFile =
            when {
                removedFile?.exists() == true &&
                        removedFile.canRead() ->
                    removedFile

                persistedFile.exists() &&
                        persistedFile.canRead() ->
                    persistedFile

                else -> null
            }

        val validUri =
            validFile?.let { Uri.fromFile(it) }
                ?: return sticker.copy(
                    displayedUri = sticker.originalUri,
                    removedBgUri = null,
                    isBackgroundRemoved = false
                )

        return sticker.copy(
            displayedUri = validUri,
            removedBgUri = validUri,
            isBackgroundRemoved = true
        )
    }
}

/** 앱이 직접 다루는 파일 주소(file://)만 파일로 바꾼다. content:// 같은 주소는 null이다. */
internal fun uriToLocalStickerFile(
    uri: Uri
): File? =
    uri
        .takeIf { cachedUri ->
            cachedUri.scheme == "file"
        }
        ?.path
        ?.let { path ->
            File(path)
        }
