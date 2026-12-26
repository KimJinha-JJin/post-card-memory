package com.postcardmemory.ui.detail

import com.postcardmemory.utils.HandDrawnPatternCodec
import com.postcardmemory.utils.HandDrawnPatternMotif
import com.postcardmemory.utils.HandDrawnPatternReadResult
import com.postcardmemory.utils.HandDrawnPatternStashResult
import com.postcardmemory.utils.HandDrawnPatternStashSnapshot
import com.postcardmemory.utils.HandDrawnPatternStashStorage
import com.postcardmemory.utils.HandDrawnPatternStorage
import com.postcardmemory.utils.ResolvedHandDrawnPattern
import java.io.File
import kotlinx.coroutines.CancellationException

internal class HandDrawnStashRead(
    val snapshot: HandDrawnPatternStashSnapshot,
    val loadedPatterns: List<ResolvedHandDrawnPattern>,
    val notice: HandDrawnPatternNotice?
)

internal class HandDrawnPatternReadOutcome(
    val pattern: ResolvedHandDrawnPattern?,
    val notice: HandDrawnPatternNotice?
)

/**
 * 173일차 V1: 나만의 손그림 무늬의 엽서 사본 쓰기·보관함 IO·결과 안내 문구 변환만 맡는다.
 * 화면 상태·세대 번호·Room 배경 저장 순서를 모르고 코루틴을 시작하지 않는다.
 * 모든 파일 접근은 호출자(DetailViewModel)가 Dispatchers.IO에서 부른다.
 */
internal class HandDrawnPatternStore(
    private val filesDir: () -> File
) {

    fun writePostcardCopy(
        postcardId: Long,
        motif: HandDrawnPatternMotif
    ): String? =
        try {
            HandDrawnPatternStorage.write(filesDir(), postcardId, motif)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    fun resolveAndCopyStashedMotif(
        postcardId: Long,
        hash: String,
        cachedMotif: HandDrawnPatternMotif?
    ): Pair<HandDrawnPatternMotif?, String?> {
        val motif = cachedMotif
            ?: (HandDrawnPatternStashStorage.readMotif(filesDir(), hash)
                as? HandDrawnPatternReadResult.Loaded)?.pattern?.motif
        val copied = motif?.let { writePostcardCopy(postcardId, it) }?.takeIf { it == hash }
        return motif to copied
    }

    fun removeFromStash(hash: String): HandDrawnPatternNotice {
        val removed = HandDrawnPatternStashStorage.remove(filesDir(), hash)
        return HandDrawnPatternNotice(
            if (removed) "보관함에서 뺐어. 엽서에 깐 무늬는 그대로야." else "보관함에서 빼지 못했어."
        )
    }

    fun stash(motif: HandDrawnPatternMotif): HandDrawnPatternNotice? {
        val result = try {
            HandDrawnPatternStashStorage.stash(filesDir(), motif)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            HandDrawnPatternStashResult.Failed
        }
        return when (result) {
            is HandDrawnPatternStashResult.Saved -> null
            is HandDrawnPatternStashResult.Duplicate -> HandDrawnPatternNotice("이미 보관한 무늬야.")
            HandDrawnPatternStashResult.Full ->
                HandDrawnPatternNotice("보관함이 꽉 찼어(${HandDrawnPatternStashStorage.MAX}개). 엽서에는 깔았어.")
            HandDrawnPatternStashResult.Failed ->
                HandDrawnPatternNotice("보관하지 못했어. 엽서에는 깔았어.", retryStash = motif)
        }
    }

    fun readStashSnapshot(): HandDrawnStashRead {
        val snap = HandDrawnPatternStashStorage.read(filesDir())
        val loaded = snap.entries.mapNotNull {
            (HandDrawnPatternStashStorage.readMotif(filesDir(), it.hash)
                as? HandDrawnPatternReadResult.Loaded)?.pattern
        }
        val notice = if (!snap.writable) {
            HandDrawnPatternNotice("보관함을 읽지 못했어. 기존 자료를 보호하려고 변경을 멈췄어.")
        } else {
            null
        }
        return HandDrawnStashRead(
            snapshot = snap,
            loadedPatterns = loaded,
            notice = notice
        )
    }

    fun readPostcardPattern(
        postcardId: Long,
        hash: String
    ): HandDrawnPatternReadOutcome =
        when (val result = HandDrawnPatternStorage.read(filesDir(), postcardId, hash)) {
            is HandDrawnPatternReadResult.Loaded ->
                HandDrawnPatternReadOutcome(pattern = result.pattern, notice = null)

            HandDrawnPatternReadResult.Missing ->
                HandDrawnPatternReadOutcome(
                    pattern = null,
                    notice = HandDrawnPatternNotice("무늬 파일을 찾지 못했어. 엽서 기록은 그대로 두었어.")
                )

            HandDrawnPatternReadResult.Corrupt ->
                HandDrawnPatternReadOutcome(
                    pattern = null,
                    notice = HandDrawnPatternNotice("무늬 파일이 손상됐어. 엽서 기록은 그대로 두었어.")
                )
        }

    fun normalizePattern(motif: HandDrawnPatternMotif): HandDrawnPatternMotif =
        HandDrawnPatternCodec.normalize(motif)
}
