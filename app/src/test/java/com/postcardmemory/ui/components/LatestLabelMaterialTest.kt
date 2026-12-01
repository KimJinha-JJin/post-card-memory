package com.postcardmemory.ui.components

import com.postcardmemory.ui.detail.LabelTapeStyle
import com.postcardmemory.ui.detail.labelTapePalette
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * 149일차 C4 라벨 재질 비트맵의 재사용·무효화·최신 입력만 반영 규칙.
 * 실제 비트맵 대신 문자열 결과로 [LatestLabelMaterial]의 순서 규칙만 본다.
 */
class LatestLabelMaterialTest {

    private val pal = labelTapePalette(LabelTapeStyle.BLACK, null)

    @Test
    fun sameKey_isRenderedOnlyOnce() = runBlocking {
        val holder = LatestLabelMaterial<LabelMaterialKey, String>(Dispatchers.Default)
        val count = AtomicInteger()
        val key = LabelMaterialKey("SUMMER", pal, 42f)
        repeat(3) { holder.refresh(key) { k, _ -> count.incrementAndGet(); k.text } }
        // 위치·회전·선택 변경은 키를 바꾸지 않으므로 이 경우와 같다.
        assertEquals(1, count.get())
        assertEquals("SUMMER", holder.shown?.value)
    }

    @Test
    fun textColorOrResolutionChange_invalidates() = runBlocking {
        val holder = LatestLabelMaterial<LabelMaterialKey, String>(Dispatchers.Default)
        val count = AtomicInteger()
        val keys = listOf(
            LabelMaterialKey("SUMMER", pal, 42f),
            LabelMaterialKey("SUMMER!", pal, 42f),
            LabelMaterialKey("SUMMER!", labelTapePalette(LabelTapeStyle.YELLOW, null), 42f),
            LabelMaterialKey("SUMMER!", labelTapePalette(LabelTapeStyle.CUSTOM, 0xFF8FB8D8L), 42f),
            LabelMaterialKey("SUMMER!", labelTapePalette(LabelTapeStyle.CUSTOM, 0xFF8FB8D8L), 45f)
        )
        for (k in keys) holder.refresh(k) { kk, _ -> count.incrementAndGet(); "${kk.text}/${kk.fontSizePx}" }
        assertEquals(keys.size, count.get())
        assertEquals(keys.last(), holder.shown?.key)
    }

    @Test
    fun materialKey_hasNoPositionRotationOrSelection() {
        val fields = LabelMaterialKey::class.java.declaredFields.map { it.name }.filterNot { it.startsWith("$") }.toSet()
        assertEquals(setOf("text", "palette", "fontSizePx"), fields)
    }

    @Test
    fun cancelledRender_stopsAtCheckpoint_andIsNeverShown() = runBlocking {
        val holder = LatestLabelMaterial<LabelMaterialKey, String>(Dispatchers.Default)
        val started = CompletableDeferred<Unit>()
        val iterations = AtomicInteger()
        val stopped = CompletableDeferred<Throwable?>()
        val job = launch {
            holder.refresh(LabelMaterialKey("old", pal, 42f)) { _, checkpoint ->
                started.complete(Unit)
                try {
                    while (true) { iterations.incrementAndGet(); checkpoint() }
                    @Suppress("UNREACHABLE_CODE") "old"
                } catch (t: Throwable) {
                    stopped.complete(t); throw t
                }
            }
        }
        started.await()
        job.cancel()
        job.join()
        assertTrue("계산 루프가 취소로 멈춰야 함", stopped.await() is kotlinx.coroutines.CancellationException)
        assertNull(holder.shown)
    }

    @Test
    fun lateResultOfOutdatedInput_isNotApplied() = runBlocking {
        val holder = LatestLabelMaterial<LabelMaterialKey, String>(Dispatchers.Default)
        lateinit var oldJob: Job
        oldJob = launch {
            holder.refresh(LabelMaterialKey("old", pal, 42f)) { _, _ ->
                // 계산은 끝났지만 그 사이 새 입력이 들어와 옛 작업이 취소된 상황
                oldJob.cancel()
                "old"
            }
        }
        oldJob.join()
        assertNull("취소된 옛 결과가 반영되면 안 됨", holder.shown)
        holder.refresh(LabelMaterialKey("new", pal, 42f)) { k, _ -> k.text }
        assertEquals("new", holder.shown?.value)
    }

    @Test
    fun rapidSuccessiveInputs_onlyLatestEndsUpShown() = runBlocking {
        val holder = LatestLabelMaterial<LabelMaterialKey, String>(Dispatchers.Default)
        var current: Job? = null
        for (t in listOf("제", "제주", "제주 ", "제주 바", "제주 바다")) {
            current?.cancel()
            current = launch {
                holder.refresh(LabelMaterialKey(t, pal, 42f)) { k, checkpoint ->
                    repeat(2000) { checkpoint() }
                    k.text
                }
            }
            yield()
        }
        current!!.join()
        assertEquals("제주 바다", holder.shown?.value)
    }

    @Test
    fun severalLabels_renderIndependently() = runBlocking {
        val holders = List(4) { LatestLabelMaterial<LabelMaterialKey, String>(Dispatchers.Default) }
        holders.mapIndexed { i, h -> async { h.refresh(LabelMaterialKey("L$i", pal, 42f)) { k, _ -> k.text } } }
            .forEach { it.await() }
        assertEquals(listOf("L0", "L1", "L2", "L3"), holders.map { it.shown?.value })
    }

    @Test
    fun labelStickerContent_rendersOffMainThread_andHasNoGlobalCache() {
        val src = listOf("src", "app/src")
            .map { File("$it/main/java/com/postcardmemory/ui/components/LabelStickerContent.kt") }
            .first { it.exists() }
            .readText()
        assertTrue(src.contains("Dispatchers.Default"))
        assertTrue(src.contains("LaunchedEffect(materialKey)"))
        assertTrue("라벨별 remember 보관(전역 캐시 금지)", src.contains("remember { LatestLabelMaterial"))
        assertTrue(!src.contains("LruCache") && !src.contains("object LabelBitmapCache"))
    }
}
