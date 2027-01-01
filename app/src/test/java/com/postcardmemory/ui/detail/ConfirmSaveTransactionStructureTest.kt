package com.postcardmemory.ui.detail

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 121일차: 완료 저장이 여섯 종과 확정 누끼를 [com.postcardmemory.utils.ConfirmedEditTransaction]으로
 * "모두 준비 → 한 번에 교체"하도록 연결된 구조를 고정한다.
 *
 * 소스 텍스트로 연결과 순서를 확인한다. 준비 실패 시 확정 파일이 그대로인지는
 * ConfirmedEditTransactionTest(파일)와 ConfirmedDecorationPersistenceTest(실제 DetailViewModel)가
 * 실행해서 검증한다. 실제 화면 경로는 실기기 QA 몫이다.
 *
 * 172일차: 파일 준비·읽기는 ConfirmedDecorationFiles로 나눴고, 순서·교체·화면 반영은
 * DetailViewModel에 남았다.
 */
class ConfirmSaveTransactionStructureTest {

    private fun readSource(name: String): String =
        listOf(
            "src/main/java/com/postcardmemory/ui/detail/$name",
            "app/src/main/java/com/postcardmemory/ui/detail/$name"
        )
            .map { File(it) }
            .firstOrNull { it.exists() }
            ?.readText()
            ?: error("$name 를 찾을 수 없음(cwd=${File(".").absolutePath})")

    private val source: String by lazy { readSource("DetailViewModel.kt") }

    private val filesSource: String by lazy { readSource("ConfirmedDecorationFiles.kt") }

    private fun functionBody(signature: String, source: String = this.source): String {
        val start = source.indexOf(signature)
        assertTrue("$signature 를 찾지 못했다", start >= 0)
        // 시그니처의 반환 타입 등에 '{'가 없으므로 첫 '{'가 본문 시작이다.
        val open = source.indexOf('{', source.indexOf(')', start))
        var depth = 0
        for (index in open until source.length) {
            when (source[index]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return source.substring(open, index + 1)
                }
            }
        }
        error("$signature 의 끝을 찾지 못했다")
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
    fun confirmSave_stagesAllSixKinds_thenCommitsOnce_thenDeletesDraft() {
        val body = functionBody("fun saveEditsAndClearDraft(")
        assertOrdered(
            body,
            "val latestDraft = currentDraft(postcardId, confirmRevision)",
            "val stickers = _photoStickers.value",
            "val seals = _photoSeals.value",
            "val doodles = _doodleStrokes.value",
            "val textStickers = _textStickers.value",
            "val maskingTapes = _photoMaskingTapes.value",
            "val labelStickers = _labelStickers.value",
            "viewModelScope.launch(Dispatchers.IO)",
            "val transaction = ConfirmedEditTransaction()",
            "writeDraft(",
            "latestDraft.copy(",
            "confirmEditGeneration,",
            "whenClosed = false",
            "if (draftKept) {",
            "decorationFiles.stageStickers(postcardId, stickers, transaction)",
            "DecorationStateFile.SEAL, postcardId, seals, transaction",
            "DecorationStateFile.DOODLE, postcardId, doodles, transaction",
            "DecorationStateFile.TEXT_STICKER, postcardId, textStickers, transaction",
            "DecorationStateFile.MASKING_TAPE, postcardId, maskingTapes, transaction",
            "DecorationStateFile.LABEL_STICKER, postcardId, labelStickers, transaction",
            "shouldConfirmSaveSucceed(",
            "transaction.commit()",
            "transaction.discard()",
            "commitResult == ConfirmedEditTransaction.CommitResult.COMMITTED",
            "withContext(NonCancellable)",
            "discardDraftUpTo(postcardId, confirmEditGeneration, confirmRevision)"
        )
        assertOrdered(
            functionBody("private suspend fun discardDraftUpTo("),
            "draftSaveMutex.withLock {",
            "if (draftPersistedGeneration.get() > generation) return@withLock",
            "PostcardDraftStorage.deleteDraft(context, postcardId)"
        )
        assertEquals(
            "교체는 한 번만 한다",
            1,
            Regex(Regex.escape("transaction.commit()")).findAll(body).count()
        )
        assertEquals(
            "스티커를 뺀 다섯 종은 모두 같은 준비 함수를 거친다",
            5,
            Regex(Regex.escape("decorationFiles.stage(")).findAll(body).count()
        )
    }

    @Test
    fun confirmSave_stagingException_discardsAndCountsAsFailure() {
        val body = functionBody("fun saveEditsAndClearDraft(")
        assertOrdered(
            body,
            "} catch (exception: CancellationException) {",
            "transaction.discard()",
            "throw exception",
            "} catch (exception: Exception) {",
            "false"
        )
    }

    @Test
    fun confirmSave_screenAndCacheChangeOnlyAfterSuccessfulCommit() {
        val body = functionBody("fun saveEditsAndClearDraft(")
        assertOrdered(
            body,
            "transaction.commit()",
            "withContext(Dispatchers.Main) {",
            "if (allSaved) {",
            "_photoStickers.value =",
            "committedStickers",
            "confirmedStickersBaseline = committedStickers",
            "stagedStickers?.releasedCacheSources.orEmpty()",
            "clearStickerHistory()"
        )
    }

    @Test
    fun confirmedStateFiles_areNeverWrittenOutsideTheTransaction() {
        listOf(source, filesSource).forEach { text ->
            assertFalse(
                "확정 상태 파일을 종류마다 곧바로 교체하는 예전 방식이 남아 있다",
                text.contains("writeTextAtomically") || text.contains(".writeText(")
            )
        }
        assertEquals(
            "확정 상태 파일을 쓰는 곳은 트랜잭션 준비 한 곳뿐이다",
            1,
            Regex(Regex.escape("transaction.stageText(")).findAll(filesSource).count()
        )
        assertTrue(
            "스티커도 같은 준비 함수를 거친다",
            functionBody("fun stageStickers(", filesSource)
                .contains("kind = DecorationStateFile.PHOTO_STICKER")
        )
    }

    /** 파일 담당은 준비만 한다. 교체·초안 삭제·화면 상태·기록을 알게 되면 순서의 주인이 둘이 된다. */
    @Test
    fun decorationFiles_neverCommitOrTouchScreenState() {
        listOf(
            ".commit()", ".discard()", ".delete()", "deleteDraft", "StateFlow",
            "_photoStickers", "Baseline", "launch", "CoroutineScope", "Mutex", "var "
        ).forEach { forbidden ->
            assertFalse("파일 담당에 [$forbidden]", filesSource.contains(forbidden))
        }
    }

    @Test
    fun stickerBackground_isStagedForConfirmSave_andNeverDeletesItsSource() {
        val body = functionBody("private fun persistBackground(", filesSource)
        assertTrue(body.contains("transaction.stageCopy(srcFile, destFile)"))
        assertFalse(
            "누끼 준비 중에 원본(캐시)을 지우면 뒤이은 실패 때 화면·undo가 지워진 파일을 가리킨다",
            body.contains(".delete()")
        )
    }
}
