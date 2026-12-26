package com.postcardmemory.ui.detail

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 120일차 확정 스티커 자산 보호(173일차 정비):
 * 기존 EditorHistory 복제 모형 8건은 실제 DetailViewModel과 임시 폴더 파일로 검증하는
 * ConfirmedStickerAssetViewModelTest(src/testDebug)로 교체했다.
 * 여기에는 순수 판정 함수 [isStickerFileReferenced]의 직접 검증과 DetailViewModel 연결 구조 가드를 남긴다.
 */
class ConfirmedStickerAssetProtectionTest {

    private data class Sticker(val id: String, val original: String, val cutout: String?)

    private val x = Sticker("x", "sticker_originals/1/x.jpg", "sticker_bgs/1/x.png")
    private val y = Sticker("y", "sticker_originals/1/y.jpg", "sticker_bgs/1/y.png")

    @Test
    fun isStickerFileReferenced_protectsBaselineEvenWhenCurrentAndHistoryDroppedIt() {
        assertTrue(
            isStickerFileReferenced(
                uri = x.cutout!!,
                currentStickers = listOf(y),
                confirmedBaseline = listOf(x, y),
                historyStickers = emptyList(),
                fileUrisOf = { listOf(it.original, it.cutout) }
            )
        )
        assertTrue(
            isStickerFileReferenced(
                uri = x.original,
                currentStickers = listOf(y),
                confirmedBaseline = listOf(x, y),
                historyStickers = emptyList(),
                fileUrisOf = { listOf(it.original, it.cutout) }
            )
        )
    }

    @Test
    fun isStickerFileReferenced_returnsFalseOnlyWhenCurrentBaselineAndHistoryAllDropIt() {
        assertFalse(
            isStickerFileReferenced(
                uri = x.cutout!!,
                currentStickers = listOf(y),
                confirmedBaseline = listOf(y),
                historyStickers = listOf(y),
                fileUrisOf = { listOf(it.original, it.cutout) }
            )
        )
        assertTrue(
            isStickerFileReferenced(
                uri = x.original,
                currentStickers = listOf(y),
                confirmedBaseline = listOf(y),
                historyStickers = listOf(x),
                fileUrisOf = { listOf(it.original, it.cutout) }
            )
        )
    }

    // ---- DetailViewModel이 위 판정에 확정 기준선을 실제로 넘기는지(소스 구조) ----

    private val source: String by lazy {
        listOf(
            "src/main/java/com/postcardmemory/ui/detail/DetailViewModel.kt",
            "app/src/main/java/com/postcardmemory/ui/detail/DetailViewModel.kt"
        )
            .map { File(it) }
            .firstOrNull { it.exists() }
            ?.readText()
            ?: error("DetailViewModel.kt를 찾을 수 없음(cwd=${File(".").absolutePath})")
    }

    /** 시그니처부터 다음 멤버 선언 직전까지(식 본문 함수도 포함). */
    private fun declaration(signature: String): String {
        val start = source.indexOf(signature)
        assertTrue("$signature 를 찾지 못했다", start >= 0)
        val next =
            Regex("\n    (private |internal |override |suspend )*(fun|val|var) ")
                .find(source, start + signature.length)
                ?.range?.first
                ?: source.length
        return source.substring(start, next)
    }

    private fun assertOrdered(body: String, vararg markers: String) {
        var previous = -1
        markers.forEach { marker ->
            val index = body.indexOf(marker, previous + 1)
            assertTrue("[$marker]가 앞 단계 뒤에 없다", index > previous)
            previous = index
        }
    }

    @Test
    fun sweepReferenceCheck_includesConfirmedBaseline() {
        val body = declaration("private fun isStickerFileStillReferenced(")
        assertTrue(body.contains("isStickerFileReferenced("))
        assertTrue(body.contains("confirmedBaseline = confirmedStickersBaseline"))
        assertTrue(body.contains("stickerUndoStack.flatMap"))
        assertTrue(body.contains("stickerRedoStack.flatMap"))
    }

    @Test
    fun originalCleanupPaths_keepConfirmedBaselineOriginals() {
        assertTrue(
            declaration("fun deleteStickerOriginalIfUnreferenced(")
                .contains("confirmedStickersBaseline +")
        )
        assertTrue(
            declaration("private suspend fun awaitStickerCleanupSweep(")
                .contains("_photoStickers.value + confirmedStickersBaseline")
        )
    }

    @Test
    fun baseline_isFilledBeforeStickersAppear_andMovesOnlyAfterSuccessfulSave() {
        assertOrdered(
            declaration("fun loadStickerSealStateAndAutoRestoreDraft("),
            "confirmedStickersBaseline = confirmedStickers",
            "_photoStickers.value = confirmedStickers"
        )
        assertOrdered(
            declaration("fun saveEditsAndClearDraft("),
            "withContext(Dispatchers.Main) {",
            "if (allSaved) {",
            "confirmedStickersBaseline = _photoStickers.value",
            "clearStickerHistory()"
        )
    }

    @Test
    fun maskingTapePhotoCleanup_protectsConfirmedBaseline_andOrdersLoadAndSave() {
        val refCheck = declaration("private fun isMaskingTapePhotoStillReferenced(")
        assertTrue(refCheck.contains("isStickerFileReferenced("))
        assertTrue(refCheck.contains("confirmedBaseline = confirmedMaskingTapesBaseline"))
        assertTrue(refCheck.contains("maskingTapeHistory.retainedSnapshots().flatMap { it.maskingTapes }"))

        assertTrue(
            declaration("fun deleteMaskingTapePhotoIfUnreferenced(")
                .contains("confirmedMaskingTapesBaseline +")
        )
        assertTrue(
            declaration("private suspend fun awaitMaskingTapePhotoCleanupSweep(")
                .contains("_photoMaskingTapes.value + confirmedMaskingTapesBaseline")
        )
        assertOrdered(
            declaration("fun loadStickerSealStateAndAutoRestoreDraft("),
            "confirmedMaskingTapesBaseline = confirmedMaskingTapes",
            "_photoMaskingTapes.value = confirmedMaskingTapes"
        )
        assertOrdered(
            declaration("fun saveEditsAndClearDraft("),
            "val previousConfirmedTapePhotoUris =",
            "confirmedMaskingTapesBaseline = _photoMaskingTapes.value",
            "clearMaskingTapeHistory()"
        )
    }
}
