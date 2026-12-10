package com.postcardmemory.utils

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 157일차 I: 손그림 무늬의 형식(정규화·인코딩·해시)·렌더러·화면 캐시·엽서 사본 저장소·보관함을
 * 실제 Android Canvas(Robolectric NATIVE)와 임시 폴더로 확인한다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class HandDrawnPatternRendererTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val light = 0xFFFFF1C7L
    private val dark = 0xFF2E2638L

    /** 삐뚤빼뚤한 하트 비슷한 획 하나 + 점 하나. */
    private val heart = HandDrawnPatternMotif(
        listOf(
            listOf(
                DoodlePoint(0.5f, 0.85f), DoodlePoint(0.2f, 0.55f), DoodlePoint(0.18f, 0.3f),
                DoodlePoint(0.35f, 0.18f), DoodlePoint(0.5f, 0.32f), DoodlePoint(0.66f, 0.17f),
                DoodlePoint(0.83f, 0.31f), DoodlePoint(0.8f, 0.56f), DoodlePoint(0.5f, 0.85f)
            ),
            listOf(DoodlePoint(0.9f, 0.9f))
        )
    )
    private val star = HandDrawnPatternMotif(
        listOf(listOf(DoodlePoint(0.5f, 0.1f), DoodlePoint(0.62f, 0.9f), DoodlePoint(0.1f, 0.4f), DoodlePoint(0.9f, 0.4f)))
    )

    private fun render(motif: HandDrawnPatternMotif, bg: Long, density: Float, size: Int = 512): IntArray {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(bg.toInt())
        val canvas = Canvas(bmp)
        canvas.scale(size / PostcardRenderSpec.LOGICAL_SIZE, size / PostcardRenderSpec.LOGICAL_SIZE)
        HandDrawnPatternRenderer.draw(canvas, motif, bg, density)
        return IntArray(size * size).also { bmp.getPixels(it, 0, size, 0, 0, size, size); bmp.recycle() }
    }

    private fun inkCount(px: IntArray, bg: Long) = px.count { it != bg.toInt() }

    private fun resolved(motif: HandDrawnPatternMotif): ResolvedHandDrawnPattern {
        val text = HandDrawnPatternCodec.encode(motif)!!
        return ResolvedHandDrawnPattern(HandDrawnPatternCodec.hash(text), HandDrawnPatternCodec.decode(text)!!)
    }

    private val drawBackground by lazy {
        PostcardRenderSpec::class.java.getDeclaredMethod(
            "drawBackground",
            Canvas::class.java, Long::class.javaPrimitiveType, String::class.java,
            Float::class.javaPrimitiveType, ResolvedHandDrawnPattern::class.java,
            HandDrawnPatternLayerCache::class.java, Float::class.javaPrimitiveType
        ).apply { isAccessible = true }
    }

    private fun background(
        size: Int,
        bg: Long,
        pattern: String,
        density: Float,
        hand: ResolvedHandDrawnPattern?,
        cache: HandDrawnPatternLayerCache?
    ): IntArray {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val scale = size / PostcardRenderSpec.LOGICAL_SIZE
        Canvas(bmp).apply {
            scale(scale, scale)
            drawBackground.invoke(PostcardRenderSpec, this, bg, pattern, density, hand, cache, size.toFloat())
        }
        return IntArray(size * size).also { bmp.getPixels(it, 0, size, 0, 0, size, size) }
    }

    // ---- 렌더러 ----

    @Test
    fun emptyMotifDrawsNothing() {
        val px = render(HandDrawnPatternMotif(emptyList()), light, 1f)
        assertEquals(0, inkCount(px, light))
        assertTrue(HandDrawnPatternMotif(listOf(emptyList())).isEmpty)
    }

    @Test
    fun motifRepeatsAcrossWholePostcardDeterministically() {
        val a = render(heart, light, 1f)
        val b = render(heart, light, 1f)
        assertArrayEquals("같은 입력 — 매번 같은 결과", a, b)
        val size = 512
        for ((qx, qy) in listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)) {
            var count = 0
            for (y in qy * size / 2 until (qy + 1) * size / 2) for (x in qx * size / 2 until (qx + 1) * size / 2) {
                if (a[y * size + x] != light.toInt()) count++
            }
            assertTrue("사분면($qx,$qy)에 무늬가 없음", count > 200)
        }
    }

    @Test
    fun densityMeansTighterSpacing() {
        val sparse = inkCount(render(heart, light, 0.7f), light)
        val normal = inkCount(render(heart, light, 1.0f), light)
        val dense = inkCount(render(heart, light, 1.5f), light)
        assertTrue("세기가 올라가면 촘촘해짐: $sparse < $normal < $dense", sparse < normal && normal < dense)
    }

    @Test
    fun inkFollowsExistingPatternColorRule() {
        fun luma(c: Int) = 0.299 * (c shr 16 and 0xFF) + 0.587 * (c shr 8 and 0xFF) + 0.114 * (c and 0xFF)
        val onLight = render(heart, light, 1f).filter { it != light.toInt() }
        val onDark = render(heart, dark, 1f).filter { it != dark.toInt() }
        assertTrue(onLight.isNotEmpty() && onDark.isNotEmpty())
        assertTrue(onLight.all { luma(it) < luma(light.toInt()) })
        assertTrue(onDark.all { luma(it) > luma(dark.toInt()) })
    }

    @Test
    fun tiltDependsOnlyOnTilePosition() {
        // 같은 칸은 언제나 같은 각도, 범위 안, 칸마다 다양하다. 세기·크기·그리는 순서는 입력이 아니다.
        val first = (-1..12).flatMap { r -> (-1..12).map { c -> HandDrawnPatternRenderer.tiltDegrees(r, c) } }
        val second = (-1..12).flatMap { r -> (-1..12).map { c -> HandDrawnPatternRenderer.tiltDegrees(r, c) } }
        assertEquals(first, second)
        val max = HandDrawnPatternRenderer.MAX_TILT_DEGREES
        assertTrue(first.all { it in -max..max })
        assertTrue("칸마다 각도가 달라야 손맛이 남는다", first.toSet().size > first.size / 2)
    }

    @Test
    fun tileCountAtEachDensityIsCalculated() {
        // 계산값(측정 아님): 엽서 한 장에 그리는 칸 수. 150%가 가장 많다.
        val low = HandDrawnPatternRenderer.tileCount(0.7f)
        val normal = HandDrawnPatternRenderer.tileCount(1.0f)
        val high = HandDrawnPatternRenderer.tileCount(1.5f)
        println("HAND_TILE_COUNT 0.7=$low 1.0=$normal 1.5=$high")
        assertTrue(low < normal && normal < high)
        assertTrue("150% 칸 수 상한(성능 가드): $high", high <= 256)
    }

    // ---- 배경 그리기·화면 캐시 ----

    @Test
    fun withoutHandDrawnPatternExistingNinePatternsAreUnchanged() {
        // 손그림 무늬가 없을 때 배경 그리기는 157일차 이전과 같다(바탕색 → 기존 무늬 → 안쪽 테두리).
        val patterns = listOf("NONE", "DOTS", "CHECKER", "STRIPES", "WAVES", "GRID", "CROSSHATCH", "SPECKLE", "HEISEI")
        val size = 256
        val scale = size / PostcardRenderSpec.LOGICAL_SIZE
        var compared = 0
        for (pattern in patterns) for (bg in listOf(light, dark, 0xFFDDEFFFL)) for (density in listOf(0.7f, 1.5f)) {
            // 손그림 무늬·캐시를 넘겨도 HAND: 참조가 아니면 쓰지 않아야 한다.
            val actual = background(size, bg, pattern, density, resolved(heart), HandDrawnPatternLayerCache(2))
            val expected = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            Canvas(expected).apply {
                scale(scale, scale)
                drawColor(bg.toInt())
                PostcardRenderSpec.drawBackgroundPattern(this, pattern, bg, density)
                val border = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(115, 255, 255, 255)
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 8f
                }
                val l = PostcardRenderSpec.LOGICAL_SIZE
                drawRect(32f, 32f, l - 32f, l - 32f, border)
            }
            val e = IntArray(size * size).also { expected.getPixels(it, 0, size, 0, 0, size, size) }
            assertArrayEquals("$pattern / ${bg.toString(16)} / $density", e, actual)
            compared++
        }
        assertEquals(54, compared)
    }

    @Test
    fun handReferenceDrawsOnlyMatchingMotifAndNothingWhenMissing() {
        val r = resolved(heart)
        val none = background(256, light, "NONE", 1f, null, null)
        val drawn = background(256, light, HandDrawnPatternCodec.reference(r.hash), 1f, r, null)
        val missing = background(256, light, HandDrawnPatternCodec.reference(r.hash), 1f, null, null)
        val wrong = background(256, light, HandDrawnPatternCodec.reference(resolved(star).hash), 1f, r, null)
        assertFalse("확정 손그림은 그려져야 함", none.contentEquals(drawn))
        assertArrayEquals("파일이 없으면(무늬 없음) 아무것도 그리지 않음", none, missing)
        assertArrayEquals("해시가 다른 무늬는 쓰지 않음", none, wrong)
    }

    @Test
    fun screenLayerCacheMatchesDirectDrawing() {
        val r = resolved(heart)
        val ref = HandDrawnPatternCodec.reference(r.hash)
        val cache = HandDrawnPatternLayerCache(2)
        for (density in listOf(0.7f, 1f, 1.5f)) {
            val direct = background(512, light, ref, density, r, null)
            val cached = background(512, light, ref, density, r, cache)
            var diff = 0
            for (i in direct.indices) {
                val a = direct[i]
                val b = cached[i]
                val d = maxOf(
                    kotlin.math.abs((a shr 16 and 0xFF) - (b shr 16 and 0xFF)),
                    kotlin.math.abs((a shr 8 and 0xFF) - (b shr 8 and 0xFF)),
                    kotlin.math.abs((a and 0xFF) - (b and 0xFF))
                )
                if (d > 8) diff++
            }
            assertTrue("캐시 층과 직접 그리기 차이(픽셀 수 $diff, 세기 $density)", diff <= direct.size / 500)
        }
        assertEquals("상한 2개를 넘겨 쌓이지 않음", 2, cache.size)
        val scale = 512 / PostcardRenderSpec.LOGICAL_SIZE
        val a = cache.layer(r, light, 1.5f, 512, 512, scale)
        val b = cache.layer(r, light, 1.5f, 512, 512, scale)
        assertTrue("같은 키는 같은 층을 다시 쓴다", a === b)
    }

    // ---- 형식(정규화·인코딩·해시) ----

    @Test
    fun normalizeQuantizesClampsAndDropsTooClosePoints() {
        val raw = HandDrawnPatternMotif(
            listOf(
                listOf(
                    DoodlePoint(-0.2f, 1.4f), DoodlePoint(0.10049f, 0.2f), DoodlePoint(0.1011f, 0.2001f),
                    DoodlePoint(Float.NaN, 0.5f), DoodlePoint(0.3f, 0.3f), DoodlePoint(0.3012f, 0.3f)
                )
            )
        )
        val n = HandDrawnPatternCodec.normalize(raw).strokes.single()
        // 0.1011은 앞 점(0.100)과 0.004보다 가까워 빠지고, 숫자가 아닌 점도 빠진다. 획의 마지막 점은 남긴다.
        assertEquals(
            listOf(DoodlePoint(0f, 1f), DoodlePoint(0.1f, 0.2f), DoodlePoint(0.3f, 0.3f), DoodlePoint(0.301f, 0.3f)),
            n
        )
        val once = HandDrawnPatternCodec.normalize(raw)
        assertEquals("정규화는 한 번 더 해도 같다", once, HandDrawnPatternCodec.normalize(once))
    }

    @Test
    fun normalizationKeepsTheLook() {
        // 화면에서 그린 원본과 저장 후 정규화본의 엽서 결과가 거의 같아야 한다(형태 보정 없음).
        val wobbly = HandDrawnPatternMotif(
            listOf((0..120).map { i ->
                val t = i / 120f * 6.283f
                DoodlePoint(0.5f + 0.35f * kotlin.math.cos(t) + 0.0013f * (i % 3), 0.5f + 0.35f * kotlin.math.sin(t))
            })
        )
        val original = render(wobbly, light, 1f)
        val normalized = render(HandDrawnPatternCodec.normalize(wobbly), light, 1f)
        val ink = inkCount(original, light)
        val changed = original.indices.count { original[it] != normalized[it] }
        println("HAND_NORMALIZE_LOOK changed=$changed ink=$ink")
        assertTrue("정규화로 바뀐 픽셀 $changed / 잉크 $ink", changed <= ink / 10)
    }

    @Test
    fun encodeDecodeRoundTripAndHashIsStable() {
        val text = HandDrawnPatternCodec.encode(heart)!!
        assertTrue(text.startsWith("POSTCARD_HAND_MOTIF\t1\t2\t"))
        val decoded = HandDrawnPatternCodec.decode(text)!!
        assertEquals(HandDrawnPatternCodec.normalize(heart), decoded)
        assertEquals("다시 인코딩해도 같은 글", text, HandDrawnPatternCodec.encode(decoded))
        val hash = HandDrawnPatternCodec.hash(text)
        assertTrue(HandDrawnPatternCodec.isHash(hash))
        assertEquals(hash, HandDrawnPatternCodec.hashOf(HandDrawnPatternCodec.reference(hash)))
    }

    @Test
    fun invalidReferencesAndCorruptTextAreRejected() {
        val hash = HandDrawnPatternCodec.hash(HandDrawnPatternCodec.encode(heart)!!)
        for (bad in listOf("HAND:", "HAND:abc", "HAND:" + hash.uppercase(), "HAND:../" + hash.drop(3), "hand:$hash", "HAND:$hash ", "DOTS", "NONE")) {
            assertNull(bad, HandDrawnPatternCodec.hashOf(bad))
        }
        val good = HandDrawnPatternCodec.encode(star)!!
        assertNotNull(HandDrawnPatternCodec.decode(good))
        val corrupt = listOf(
            "",
            good.replace("POSTCARD_HAND_MOTIF", "OTHER"),
            good.replaceFirst("\t1\t", "\t2\t"),
            good.replace("500,100", "500,1001"),
            good.replace("500,100", "500,-1"),
            good.replace("500,100", "500,x"),
            good.replaceFirst("\t1\t4", "\t2\t4"),
            good.replaceFirst("\t1\t4", "\t1\t5"),
            "POSTCARD_HAND_MOTIF\t1\t65\t65\n" + "1,1\n".repeat(65),
            "POSTCARD_HAND_MOTIF\t1\t1\t2001\n" + (0..2000).joinToString(";") { "1,1" } + "\n"
        )
        corrupt.forEach { assertNull(it.take(60), HandDrawnPatternCodec.decode(it)) }
    }

    @Test
    fun overLimitOrEmptyMotifIsNotEncoded() {
        assertNull(HandDrawnPatternCodec.encode(HandDrawnPatternMotif(emptyList())))
        val tooManyStrokes = HandDrawnPatternMotif((0..64).map { listOf(DoodlePoint(it / 100f, 0.5f)) })
        assertNull(HandDrawnPatternCodec.encode(tooManyStrokes))
        val tooManyPoints = HandDrawnPatternMotif(listOf((0..2000).map { DoodlePoint((it % 200) / 200f, (it / 200) / 10f) }))
        assertNull(HandDrawnPatternCodec.encode(tooManyPoints))
        val atLimit = HandDrawnPatternMotif((0 until 64).map { listOf(DoodlePoint(it / 100f, 0.5f)) })
        assertNotNull(HandDrawnPatternCodec.encode(atLimit))
    }

    // ---- 엽서 사본 저장소 ----

    @Test
    fun postcardCopyIsWrittenReadAndVerified() {
        val files = temp.newFolder("files")
        val hash = HandDrawnPatternStorage.write(files, 7L, heart)!!
        val file = HandDrawnPatternStorage.file(files, 7L, hash)!!
        assertEquals(File(files, "background_motifs/7/$hash.txt").canonicalPath, file.canonicalPath)
        val loaded = HandDrawnPatternStorage.read(files, 7L, hash) as HandDrawnPatternReadResult.Loaded
        assertEquals(HandDrawnPatternCodec.normalize(heart), loaded.pattern.motif)
        // 같은 내용은 다시 쓰지 않는다(불변 파일).
        assertEquals(hash, HandDrawnPatternStorage.write(files, 7L, heart) { _, _ -> error("다시 쓰면 안 됨") })
        // 다른 엽서에는 없다.
        assertEquals(HandDrawnPatternReadResult.Missing, HandDrawnPatternStorage.read(files, 8L, hash))
    }

    @Test
    fun missingCorruptOrMismatchedCopyIsNotLoaded() {
        val files = temp.newFolder("files")
        val hash = HandDrawnPatternStorage.write(files, 1L, heart)!!
        val other = HandDrawnPatternStorage.write(files, 1L, star)!!
        val file = HandDrawnPatternStorage.file(files, 1L, hash)!!
        // 다른 무늬 내용이 이 해시 이름으로 있으면 손상.
        file.writeText(HandDrawnPatternStorage.file(files, 1L, other)!!.readText())
        assertEquals(HandDrawnPatternReadResult.Corrupt, HandDrawnPatternStorage.read(files, 1L, hash))
        file.writeText("garbage")
        assertEquals(HandDrawnPatternReadResult.Corrupt, HandDrawnPatternStorage.read(files, 1L, hash))
        file.writeText("x".repeat((HAND_DRAWN_PATTERN_MAX_FILE_BYTES + 1).toInt()))
        assertEquals(HandDrawnPatternReadResult.Corrupt, HandDrawnPatternStorage.read(files, 1L, hash))
        file.delete()
        assertEquals(HandDrawnPatternReadResult.Missing, HandDrawnPatternStorage.read(files, 1L, hash))
        assertEquals(HandDrawnPatternReadResult.Corrupt, HandDrawnPatternStorage.read(files, 1L, "../../x"))
    }

    @Test
    fun failedCopyWriteReturnsNull() {
        val files = temp.newFolder("files")
        assertNull(HandDrawnPatternStorage.write(files, 1L, heart) { _, _ -> false })
        assertNull(HandDrawnPatternStorage.write(files, 1L, HandDrawnPatternMotif(emptyList())))
    }

    // ---- 보관함 ----

    private fun motifNo(i: Int) =
        HandDrawnPatternMotif(listOf(listOf(DoodlePoint(0.1f, 0.1f), DoodlePoint(0.2f + i / 100f, 0.9f))))

    @Test
    fun stashSavesNewestLastAndRejectsDuplicates() {
        val files = temp.newFolder("files")
        val a = HandDrawnPatternStashStorage.stash(files, heart, now = 1L) as HandDrawnPatternStashResult.Saved
        val b = HandDrawnPatternStashStorage.stash(files, star, now = 2L) as HandDrawnPatternStashResult.Saved
        val dup = HandDrawnPatternStashStorage.stash(files, heart, now = 3L)
        assertTrue(dup is HandDrawnPatternStashResult.Duplicate)
        val snap = HandDrawnPatternStashStorage.read(files)
        assertTrue(snap.writable)
        assertEquals(listOf(b.entry.hash, a.entry.hash), snap.newestFirst.map { it.hash })
        assertTrue(HandDrawnPatternStashStorage.readMotif(files, a.entry.hash) is HandDrawnPatternReadResult.Loaded)
    }

    @Test
    fun fullStashNeverEvictsOrReplaces() {
        val files = temp.newFolder("files")
        repeat(HandDrawnPatternStashStorage.MAX) {
            assertTrue(HandDrawnPatternStashStorage.stash(files, motifNo(it), now = it.toLong()) is HandDrawnPatternStashResult.Saved)
        }
        val before = HandDrawnPatternStashStorage.read(files)
        assertEquals(HandDrawnPatternStashResult.Full, HandDrawnPatternStashStorage.stash(files, heart, now = 99L))
        assertEquals(before, HandDrawnPatternStashStorage.read(files))
        val items = File(files, "background_motif_stash/items").listFiles()!!.filter { it.name.endsWith(".txt") }
        assertEquals(HandDrawnPatternStashStorage.MAX, items.size)
    }

    @Test
    fun failedIndexWriteRollsBackNewItemOnly() {
        val files = temp.newFolder("files")
        HandDrawnPatternStashStorage.stash(files, heart, now = 1L)
        val before = HandDrawnPatternStashStorage.read(files)
        val result = HandDrawnPatternStashStorage.stash(files, star, now = 2L) { file, text ->
            if (file.name == "index.txt") false else ConfirmedEditStateStorage.writeTextAtomically(file, text)
        }
        assertEquals(HandDrawnPatternStashResult.Failed, result)
        assertEquals(before, HandDrawnPatternStashStorage.read(files))
        val starHash = HandDrawnPatternCodec.hash(HandDrawnPatternCodec.encode(star)!!)
        assertFalse("목록에 못 들어간 새 항목 파일은 지운다", HandDrawnPatternStashStorage.itemFile(files, starHash)!!.exists())
        assertTrue(HandDrawnPatternStashStorage.readMotif(files, before.entries.single().hash) is HandDrawnPatternReadResult.Loaded)
    }

    @Test
    fun corruptIndexIsReadOnly() {
        val files = temp.newFolder("files")
        HandDrawnPatternStashStorage.stash(files, heart, now = 1L)
        val index = File(files, "background_motif_stash/index.txt")
        val damaged = index.readText() + "not-a-line\n"
        index.writeText(damaged)
        assertFalse(HandDrawnPatternStashStorage.read(files).writable)
        assertEquals(HandDrawnPatternStashResult.Failed, HandDrawnPatternStashStorage.stash(files, star, now = 2L))
        val hash = HandDrawnPatternCodec.hash(HandDrawnPatternCodec.encode(heart)!!)
        assertFalse(HandDrawnPatternStashStorage.remove(files, hash))
        assertEquals("손상된 목록은 덮어쓰지 않는다", damaged, index.readText())
    }

    @Test
    fun removingFromStashLeavesPostcardCopiesAlone() {
        val files = temp.newFolder("files")
        val saved = HandDrawnPatternStashStorage.stash(files, heart, now = 1L) as HandDrawnPatternStashResult.Saved
        val hash = saved.entry.hash
        assertEquals(hash, HandDrawnPatternStorage.write(files, 10L, heart))
        assertEquals(hash, HandDrawnPatternStorage.write(files, 11L, heart))
        assertTrue(HandDrawnPatternStashStorage.remove(files, hash))
        assertTrue(HandDrawnPatternStashStorage.read(files).entries.isEmpty())
        assertFalse(HandDrawnPatternStashStorage.itemFile(files, hash)!!.exists())
        assertTrue(HandDrawnPatternStorage.read(files, 10L, hash) is HandDrawnPatternReadResult.Loaded)
        assertTrue(HandDrawnPatternStorage.read(files, 11L, hash) is HandDrawnPatternReadResult.Loaded)
        assertFalse("없는 항목 지우기는 실패", HandDrawnPatternStashStorage.remove(files, hash))
    }

    // ---- 연결 구조 ----

    private fun source(rel: String): String =
        listOf("src/main/java/com/postcardmemory/$rel", "app/src/main/java/com/postcardmemory/$rel")
            .map(::File).first { it.exists() }.readText()

    @Test
    fun handDrawnDensityUsesTheConfirmedBackgroundPath() {
        // 157일차 I: 손그림도 확정 무늬라 세기는 기존 미리보기·확정(되돌리기 기록 포함) 경로 하나를 쓴다.
        val panel = source("ui/detail/BackgroundWorkspacePanel.kt")
        assertTrue(panel.contains("onPreviewPercentChanged = onPreviewDensityPercent"))
        assertTrue(panel.contains("onPercentConfirmed = onCommitDensityPercent"))
        assertFalse(panel.contains("onHandDrawnDensityPercent"))
        val vm = source("ui/detail/DetailViewModel.kt")
        assertFalse("157일차 H 임시 세기 경로는 남지 않음", vm.contains("setHandDrawnPatternDensity") || vm.contains("HandDrawnPatternExperiment"))
    }
}
