package com.postcardmemory.utils

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 178일차 STOP 6-2: 보더 6종 × 4단계(24종), 19종 배색, 4종 레이아웃, 기준 2종(없음·현행 흰선),
 * 편지지 96px 안전 영역, 캐시 생성·적중·무효화·수명주기, 결정적 렌더링, 미리보기·출력 일관성 검증.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class PostcardBorderRendererTest {

    private val lightBg = 0xFFFFFBF7L
    private val darkBg = 0xFF223044L

    private fun renderBorderPixels(
        style: PostcardBorderStyle,
        toneId: String = DEFAULT_BORDER_TONE,
        intensity: PostcardBorderIntensity = PostcardBorderIntensity.REGULAR,
        bgArgb: Long = lightBg,
        size: Int = 512,
        cache: PostcardBorderLayerCache? = null
    ): IntArray {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(bgArgb.toInt())
        val canvas = Canvas(bmp)
        val scale = size / PostcardRenderSpec.LOGICAL_SIZE
        canvas.scale(scale, scale)
        PostcardBorderRenderer.drawBorder(
            canvas = canvas,
            borderStyle = style.name,
            borderTone = toneId,
            borderIntensity = intensity.name,
            backgroundColorArgb = bgArgb,
            targetSize = size.toFloat(),
            borderLayerCache = cache
        )
        return IntArray(size * size).also {
            bmp.getPixels(it, 0, size, 0, 0, size, size)
            bmp.recycle()
        }
    }

    private fun diffCount(a: IntArray, b: IntArray): Int {
        var count = 0
        for (i in a.indices) if (a[i] != b[i]) count++
        return count
    }

    private fun nonBgCount(pixels: IntArray, bgArgb: Long): Int {
        val bg = bgArgb.toInt()
        return pixels.count { it != bg }
    }

    private fun samplePhotoBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(180, 140, 110))
        return bmp
    }

    @Test
    fun specMetadata_matchesApprovedDay178Constants() {
        assertEquals(6, PostcardBorderStyle.craftStyles.size)
        assertEquals(8, PostcardBorderStyle.entries.size)
        assertEquals(4, PostcardBorderIntensity.entries.size)
        assertEquals(19, PostcardBorderStyle.totalApprovedToneCount)
        assertFalse(PostcardBorderStyle.NONE.supportsIntensity)
        assertFalse(PostcardBorderStyle.CURRENT_WHITE.supportsIntensity)
        assertTrue(PostcardBorderStyle.craftStyles.all { it.supportsIntensity })

        // 표시명 및 저장 식별자 정합성
        assertEquals("담백한", PostcardBorderIntensity.LIGHT.label)
        assertEquals("단정한", PostcardBorderIntensity.REGULAR.label)
        assertEquals("섬세한", PostcardBorderIntensity.FINE.label)
        assertEquals("정교한", PostcardBorderIntensity.INTRICATE.label)

        // 하위 호환 및 방어적 별칭 수렴
        assertEquals(PostcardBorderStyle.CURRENT_WHITE, PostcardBorderSpec.resolveStyle("CLASSIC_WHITE"))
        assertEquals(PostcardBorderStyle.CURRENT_WHITE, PostcardBorderSpec.resolveStyle("UNKNOWN_FUTURE"))
        assertEquals(PostcardBorderIntensity.REGULAR, PostcardBorderSpec.resolveIntensity("MEDIUM"))
        assertEquals(PostcardBorderIntensity.REGULAR, PostcardBorderSpec.resolveIntensity("UNKNOWN"))
        assertNull(PostcardBorderSpec.resolveTone(PostcardBorderStyle.BLIND_DEBOSS, "anything"))
    }

    @Test
    fun noneDrawsZeroPixels_andCurrentWhiteMatchesLegacyExactPixels() {
        val nonePx = renderBorderPixels(PostcardBorderStyle.NONE, size = 512)
        assertEquals("보더 없음은 픽셀을 그리지 않아야 함", 0, nonBgCount(nonePx, lightBg))

        val currentWhitePx = renderBorderPixels(PostcardBorderStyle.CURRENT_WHITE, size = 512)
        assertTrue("현행 흰선은 보이는 픽셀이 있어야 함", nonBgCount(currentWhitePx, lightBg) > 500)

        // 기존 drawCurrentWhite 직접 호출과 픽셀 100% 일치
        val direct = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        direct.eraseColor(lightBg.toInt())
        val c = Canvas(direct)
        c.scale(512f / PostcardRenderSpec.LOGICAL_SIZE, 512f / PostcardRenderSpec.LOGICAL_SIZE)
        PostcardBorderRenderer.drawCurrentWhite(c)
        val expected = IntArray(512 * 512).also {
            direct.getPixels(it, 0, 512, 0, 0, 512, 512)
            direct.recycle()
        }
        assertArrayEquals(expected, currentWhitePx)
    }

    @Test
    fun allSixCraftBordersAcrossAllFourIntensities_renderDistinctCraftLevelsOnLightAndDarkBg() {
        var renderedCombinations = 0
        for (bg in listOf(lightBg, darkBg)) {
            for (style in PostcardBorderStyle.craftStyles) {
                val levels = PostcardBorderIntensity.entries.map { intensity ->
                    renderedCombinations++
                    val px = renderBorderPixels(style = style, intensity = intensity, bgArgb = bg, size = 512)
                    assertTrue(
                        "$style / $intensity / bg=${bg.toString(16)} 가시 픽셀이 있어야 함",
                        nonBgCount(px, bg) > 200
                    )
                    px
                }
                // 인접 단계(L1↔L2, L2↔L3, L3↔L4)가 모두 서로 구별되는 픽셀 차이를 만든다.
                for (i in 0 until levels.lastIndex) {
                    val diff = diffCount(levels[i], levels[i + 1])
                    assertTrue(
                        "$style 단계 ${i + 1}→${i + 2} 차이가 충분해야 함 (diff=$diff)",
                        diff > 40
                    )
                }
            }
        }
        assertEquals(48, renderedCombinations)
    }

    @Test
    fun allNineteenApprovedTones_renderDistinctOutputs() {
        var toneChecks = 0
        for (style in PostcardBorderStyle.craftStyles) {
            if (style.tones.isEmpty()) continue
            val renderedByTone = style.tones.map { tone ->
                toneChecks++
                tone.id to renderBorderPixels(
                    style = style,
                    toneId = tone.id,
                    intensity = PostcardBorderIntensity.REGULAR,
                    bgArgb = lightBg,
                    size = 384
                )
            }
            for (i in renderedByTone.indices) {
                assertTrue(
                    "$style/${renderedByTone[i].first} 가시 픽셀 존재",
                    nonBgCount(renderedByTone[i].second, lightBg) > 150
                )
                for (j in i + 1 until renderedByTone.size) {
                    assertTrue(
                        "$style 배색 ${renderedByTone[i].first} vs ${renderedByTone[j].first} 구별",
                        diffCount(renderedByTone[i].second, renderedByTone[j].second) > 30
                    )
                }
            }
        }
        assertEquals(19, toneChecks)
    }

    @Test
    fun letter96pxSafetyZone_isNeverViolatedByAnyOf24CraftCombinations() {
        val size = 512
        val scale = size / PostcardRenderSpec.LOGICAL_SIZE
        // 논리 좌표 96px ~ 1952px 안전 영역(반올림 안티앨리어싱 1px 여유 제외 = 98px ~ 1950px)
        val safeMin = (98f * scale).toInt()
        val safeMax = (1950f * scale).toInt()

        var checked = 0
        for (style in PostcardBorderStyle.craftStyles) {
            for (intensity in PostcardBorderIntensity.entries) {
                checked++
                val px = renderBorderPixels(style = style, intensity = intensity, bgArgb = lightBg, size = size)
                val bg = lightBg.toInt()
                var violations = 0
                for (y in safeMin until safeMax) {
                    val rowStart = y * size
                    for (x in safeMin until safeMax) {
                        if (px[rowStart + x] != bg) violations++
                    }
                }
                assertEquals(
                    "$style / $intensity 보더가 편지지 96px 안전 영역을 침범하면 안 됨",
                    0,
                    violations
                )
            }
        }
        assertEquals(24, checked)
    }

    @Test
    fun deterministicRendering_producesIdenticalPixelsForAllSixCraftBordersAtMaxIntensity() {
        for (style in PostcardBorderStyle.craftStyles) {
            val first = renderBorderPixels(style = style, intensity = PostcardBorderIntensity.INTRICATE, size = 384)
            val second = renderBorderPixels(style = style, intensity = PostcardBorderIntensity.INTRICATE, size = 384)
            assertArrayEquals("$style L4 결정적 렌더링 일치", first, second)
        }
    }

    @Test
    fun borderLayerCache_hitsInvalidatesEvictsAndIgnoresBackgroundPattern() {
        val cache = PostcardBorderLayerCache(maxEntries = 3, maxBytes = 16 * 1024 * 1024)
        assertNull(cache.layer(PostcardBorderStyle.NONE, DEFAULT_BORDER_TONE, PostcardBorderIntensity.REGULAR, lightBg, 256, 256))
        assertNull(cache.layer(PostcardBorderStyle.CURRENT_WHITE, DEFAULT_BORDER_TONE, PostcardBorderIntensity.REGULAR, lightBg, 256, 256))
        assertEquals(0, cache.size)

        val a1 = cache.layer(PostcardBorderStyle.BOTANICAL_CORNER, "meadow", PostcardBorderIntensity.INTRICATE, lightBg, 256, 256)
        val a2 = cache.layer(PostcardBorderStyle.BOTANICAL_CORNER, "meadow", PostcardBorderIntensity.INTRICATE, lightBg, 256, 256)
        assertNotNull(a1)
        assertSame("동일 키는 캐시 히트해야 함", a1, a2)
        assertEquals(1, cache.size)

        // 강도·배색·배경색 변경 시 각각 새 항목 생성
        val b = cache.layer(PostcardBorderStyle.BOTANICAL_CORNER, "meadow", PostcardBorderIntensity.FINE, lightBg, 256, 256)
        val c = cache.layer(PostcardBorderStyle.BOTANICAL_CORNER, "rose", PostcardBorderIntensity.INTRICATE, lightBg, 256, 256)
        assertNotSame(a1, b)
        assertNotSame(a1, c)
        assertEquals(3, cache.size)

        // 상한(3) 초과 시 LRU 방출
        val d = cache.layer(PostcardBorderStyle.COLORED_PENCIL_FOUR, "brick", PostcardBorderIntensity.INTRICATE, darkBg, 256, 256)
        assertNotNull(d)
        assertEquals(3, cache.size)
        assertTrue(cache.cachedBytes <= 3L * 256L * 256L * 4L)

        // 배경 무늬 변경은 보더 캐시 키에 영향 없음 (drawBaseContent 경유 검증)
        val photo = samplePhotoBitmap()
        try {
            cache.clear()
            assertEquals(0, cache.size)
            assertEquals(0L, cache.cachedBytes)

            val out1 = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
            val out2 = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
            PostcardRenderSpec.drawBaseContent(
                canvas = Canvas(out1),
                sourceBitmap = photo,
                backgroundColorArgb = lightBg,
                backgroundPattern = "NONE",
                message = "hello",
                messageFont = "SERIF",
                layoutStyle = "STAMP",
                capturedAt = 1000L,
                dateFormat = "DOT",
                targetSize = 256f,
                borderStyle = PostcardBorderStyle.RISO_OFFSET.name,
                borderTone = "tealCoral",
                borderIntensity = PostcardBorderIntensity.INTRICATE.name,
                borderLayerCache = cache
            )
            assertEquals(1, cache.size)
            PostcardRenderSpec.drawBaseContent(
                canvas = Canvas(out2),
                sourceBitmap = photo,
                backgroundColorArgb = lightBg,
                backgroundPattern = "DOTS",
                backgroundPatternDensity = 1.4f,
                message = "hello",
                messageFont = "SERIF",
                layoutStyle = "STAMP",
                capturedAt = 1000L,
                dateFormat = "DOT",
                targetSize = 256f,
                borderStyle = PostcardBorderStyle.RISO_OFFSET.name,
                borderTone = "tealCoral",
                borderIntensity = PostcardBorderIntensity.INTRICATE.name,
                borderLayerCache = cache
            )
            assertEquals("배경 무늬 변경은 보더 캐시 항목을 늘리지 않아야 함", 1, cache.size)
            out1.recycle()
            out2.recycle()
        } finally {
            photo.recycle()
        }
    }

    @Test
    fun previewCachedAndExportDirectPaths_produceIdenticalPixelsAcrossAllFourLayouts() {
        val photo = samplePhotoBitmap()
        val cache = PostcardBorderLayerCache(maxEntries = 4)
        try {
            val size = 512
            val layouts = PostcardRenderSpec.LayoutStyle.entries
            assertEquals(4, layouts.size)
            for (layout in layouts) {
                for (style in listOf(
                    PostcardBorderStyle.BLIND_DEBOSS,
                    PostcardBorderStyle.BOTANICAL_CORNER,
                    PostcardBorderStyle.COLORED_PENCIL_FOUR,
                    PostcardBorderStyle.RISO_OFFSET
                )) {
                    val previewBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                    val exportBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                    PostcardRenderSpec.drawBaseContent(
                        canvas = Canvas(previewBmp),
                        sourceBitmap = photo,
                        backgroundColorArgb = lightBg,
                        backgroundPattern = "GRID",
                        message = "오늘의 기록",
                        messageFont = "SERIF",
                        layoutStyle = layout.name,
                        capturedAt = 1700000000000L,
                        dateFormat = "DOT",
                        targetSize = size.toFloat(),
                        borderStyle = style.name,
                        borderTone = DEFAULT_BORDER_TONE,
                        borderIntensity = PostcardBorderIntensity.INTRICATE.name,
                        borderLayerCache = cache
                    )
                    PostcardRenderSpec.drawBaseContent(
                        canvas = Canvas(exportBmp),
                        sourceBitmap = photo,
                        backgroundColorArgb = lightBg,
                        backgroundPattern = "GRID",
                        message = "오늘의 기록",
                        messageFont = "SERIF",
                        layoutStyle = layout.name,
                        capturedAt = 1700000000000L,
                        dateFormat = "DOT",
                        targetSize = size.toFloat(),
                        borderStyle = style.name,
                        borderTone = DEFAULT_BORDER_TONE,
                        borderIntensity = PostcardBorderIntensity.INTRICATE.name,
                        borderLayerCache = null
                    )
                    val pPx = IntArray(size * size).also { previewBmp.getPixels(it, 0, size, 0, 0, size, size) }
                    val ePx = IntArray(size * size).also { exportBmp.getPixels(it, 0, size, 0, 0, size, size) }
                    previewBmp.recycle()
                    exportBmp.recycle()
                    // 다중 반투명 패스(형압 4중 그라데이션·들꽃 세밀 잎맥·색연필 덧긋기 등)의 8비트 오프스크린
                    // premultiplied-alpha 양자화 오차(<= 8/255, HandDrawnPatternRendererTest 동일 기준) 외에는
                    // 미리보기 캐시와 출력 직렌더가 픽셀 단위로 일치한다.
                    var maxChannelDiff = 0
                    var mismatchedPixels = 0
                    for (idx in pPx.indices) {
                        val a = pPx[idx]
                        val b = ePx[idx]
                        if (a == b) continue
                        val dr = kotlin.math.abs(Color.red(a) - Color.red(b))
                        val dg = kotlin.math.abs(Color.green(a) - Color.green(b))
                        val db = kotlin.math.abs(Color.blue(a) - Color.blue(b))
                        val da = kotlin.math.abs(Color.alpha(a) - Color.alpha(b))
                        val m = maxOf(dr, dg, db, da)
                        if (m > maxChannelDiff) maxChannelDiff = m
                        if (m > 8) mismatchedPixels++
                    }
                    assertEquals(
                        "미리보기 캐시와 출력 직렌더 결과가 일치해야 함 ($layout / $style, maxDiff=$maxChannelDiff)",
                        0,
                        mismatchedPixels
                    )
                }
            }
        } finally {
            cache.clear()
            photo.recycle()
        }
    }

    @Test
    fun sampleTileRendering_showsVisibleDistinctCornerCropsForAllCraftIntensities() {
        val cache = PostcardBorderLayerCache(maxEntries = 24)
        for (style in PostcardBorderStyle.craftStyles) {
            val tiles = PostcardBorderIntensity.entries.map { intensity ->
                val bmp = Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888)
                PostcardBorderRenderer.drawBorderSampleTile(
                    canvas = Canvas(bmp),
                    widthPx = 120,
                    heightPx = 90,
                    borderStyle = style,
                    borderTone = DEFAULT_BORDER_TONE,
                    borderIntensity = intensity,
                    backgroundColorArgb = lightBg,
                    cache = cache
                )
                IntArray(120 * 90).also {
                    bmp.getPixels(it, 0, 120, 0, 0, 120, 90)
                    bmp.recycle()
                }
            }
            for (i in tiles.indices) {
                assertTrue("$style 견본 L${i + 1} 가시 픽셀 존재", nonBgCount(tiles[i], lightBg) > 60)
            }
            assertNotEquals("$style 견본 L1 vs L4 차이", 0, diffCount(tiles.first(), tiles.last()))
        }
        cache.clear()
    }
}
