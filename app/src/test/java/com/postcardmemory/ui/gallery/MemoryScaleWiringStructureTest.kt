package com.postcardmemory.ui.gallery

import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** 연결 구조 검사다. 실제 lifecycle·프레임·TalkBack 동작 검증과 구분한다. */
class MemoryScaleWiringStructureTest {
    private fun source(name: String): String = listOf("src/main/java", "app/src/main/java")
        .map { File("$it/com/postcardmemory/ui/gallery/$name.kt") }.first(File::exists).readText()
    private val page get() = source("GalleryMemoryScalePage")
    private val drawing get() = source("MemoryScaleDrawing")

    @Test fun sourceAndPeriodSelectionUseOrdinaryGalleryFlowWithoutMockControls() {
        val screen = source("GalleryScreen")
        assertTrue(screen.contains("GalleryMemoryScalePage("))
        assertTrue(screen.contains("postcards = displayedPostcards"))
        assertTrue(page.contains("memoryScalePostcards(postcards, period, date, zone)"))
        assertTrue(page.contains("mutableStateOf(MemoryScalePeriod.ALL.name)"))
        assertFalse(page.contains("Slider("))
        assertFalse(page.contains("OutlinedTextField("))
        assertFalse(page.contains("ImageBitmap.imageResource"))
        // 180일차 정책: 무진동 유지 및 저울 직접 탭/길게 누르기 미채택
        assertFalse(page.contains("vibrateOnce"))
        assertFalse(drawing.contains("vibrateOnce"))
        assertFalse(drawing.contains("clickable"))
        assertFalse(drawing.contains("pointerInput"))
    }

    @Test fun animationKeyIsActualTargetAndVisibilityLifecycleInsteadOfComposition() {
        assertTrue(page.contains("measured.map { it.id }.toSet()"))
        assertTrue(page.contains("LaunchedEffect(measurementKey, active, reducedMotion)"))
        assertTrue(page.contains("val active = isPageVisible && resumed"))
        assertTrue(page.contains("Lifecycle.State.RESUMED"))
        assertTrue(page.contains("if (!active || reducedMotion || count == 0)"))
        assertTrue(source("GalleryScreen").contains("isPageVisible = pagerState.currentPage == page"))
        assertTrue(page.contains("lifecycle.removeObserver(observer)"))
        assertTrue(page.contains("resolver.unregisterContentObserver(settingsObserver)"))
    }

    @Test fun drawingReadsFramesOnlyInDrawReusesPathsAndAvoidsExtraBitmaps() {
        assertTrue(drawing.contains("drawWithCache"))
        assertTrue(drawing.indexOf("onDrawBehind {") < drawing.indexOf("memoryScaleFrame(count, elapsedMs())"))
        val trayBlock = drawing.substring(
            drawing.indexOf("translate(top = trayY)"),
            drawing.indexOf("drawPath(archOuterPath, frameBrush)")
        )
        assertTrue(trayBlock.contains("drawPath(trayPath, trayBrush)"))
        assertTrue(trayBlock.contains("drawPostcardStack(frame.layers)"))
        assertTrue(drawing.contains("38f - trayY"))
        assertTrue(drawing.contains("count.coerceIn(0, 12)"))

        // 180일차 Balanced 원칙: 추가 오프스크린/질감 비트맵 0개, 프레임 내 Path/Brush 할당 0개
        assertFalse(drawing.contains("AsyncImage"))
        assertFalse(drawing.contains("Bitmap.createBitmap"))
        assertFalse(drawing.contains("ImageBitmap("))
        val perFrame = drawing.substring(drawing.indexOf("onDrawBehind {"))
        assertTrue(perFrame.contains("coilBackPath.reset()"))
        assertTrue(perFrame.contains("coilFrontPath.reset()"))
        assertTrue(perFrame.contains("pointerPath.reset()"))
        assertFalse(perFrame.contains("Path()"))
        assertFalse(perFrame.contains("Brush."))

        // 145일차·180일차 사용자 결정: 영문 문구 및 창문 상단 세리프 '엽서 · 장' 문구 표시 안 함
        assertFalse(drawing.contains("M E M O R Y"))
        assertFalse(drawing.contains("POST OFFICE"))
        assertFalse(drawing.contains("\"엽서 · 장\""))
    }

    @Test fun resultHasActualCountAndDecorativeTicksAreNotIndividualSemantics() {
        assertTrue(page.contains("contentDescription = \"기억 저울, 엽서 \${count}장, 최대 눈금 \${capacity}장\""))
        assertTrue(page.contains("Settings.Global.ANIMATOR_DURATION_SCALE"))
        assertTrue(page.contains("override fun onChange(selfChange: Boolean)"))
        assertTrue(drawing.contains("clearAndSetSemantics { }"))
    }

    @Test fun monthlyAggregationSurvivesWithoutGraphAndSavedPageIdentifierIsCompatible() {
        assertFalse(page.contains("GalleryPostcardYearChart"))
        assertFalse(source("GalleryScreen").contains("GalleryMemoryDensityBar"))
        assertFalse(source("GalleryScreen").contains("MEMORY_DENSITY_"))
        assertTrue(source("MemoryScaleModel").contains("postcardMonthsForYear(ordinary, date.year, zone)"))
        assertTrue(drawing.contains("aspectRatio(SCALE_W / SCALE_H)"))
        assertTrue(source("GalleryPageFormat").contains("DENSITY"))
        assertTrue(source("GalleryScreen").contains("save = { it.name }"))
        assertTrue(source("GalleryScreen").contains("GalleryPageFormat.valueOf(saved)"))
    }
}
