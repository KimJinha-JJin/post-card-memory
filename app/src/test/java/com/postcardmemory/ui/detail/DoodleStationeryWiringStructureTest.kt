package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.readStructureTestSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 152일차 작업대 연결(구조 테스트 — JVM에서 Composable·제스처를 직접 돌릴 수 없어
 * `readStructureTestSource` 근거로): 선택 없음으로 시작, 선택 없으면 획 시작 안 함,
 * 획 시작 때 도구·색·굵기를 고정해 확정·미리보기·지우개 모두 그 값을 씀, 모션 값.
 */
class DoodleStationeryWiringStructureTest {

    private val detail: String by lazy {
        readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt"
            )
        )
    }

    private val tray: String by lazy {
        readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/DoodleStationeryTray.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/DoodleStationeryTray.kt"
            )
        )
    }

    @Test
    fun doodleTool_startsWithNothingPickedUp() {
        assertTrue(detail.contains("mutableStateOf<DoodleTool?>(null)"))
        assertFalse("예전 펜 기본값이 남지 않음", detail.contains("mutableStateOf(DoodleTool.PEN)"))
    }

    @Test
    fun gesture_returnsWithoutStrokeWhenNoTool_beforeEraserOrDrawing() {
        val start = detail.indexOf("doodleStrokeStyleAtStart(")
        val guard = detail.indexOf("?: return@awaitEachGesture", start)
        val eraser = detail.indexOf("if (strokeStyle.tool == DoodleTool.ERASER)", start)
        assertTrue("획 시작 스타일 계산", start > 0)
        assertTrue("도구 없으면 제스처 종료", guard in start..eraser)
        assertTrue("지우개 판정은 고정된 스타일 기준", eraser > guard)
    }

    @Test
    fun committedAndPreviewStrokes_useStyleFixedAtStrokeStart() {
        assertFalse("손 뗄 때의 최신 도구로 확정하지 않음", detail.contains("tool = latestDoodleTool"))
        assertFalse(detail.contains("doodleStrokeColorFor(latestDoodleTool"))
        assertTrue(detail.contains("tool = strokeStyle.tool"))
        assertTrue(detail.contains("width = strokeStyle.width"))
        assertTrue(detail.contains("colorArgb = strokeStyle.colorArgb"))
        assertTrue(detail.contains("eraserWidth = strokeStyle.width"))
        assertTrue("미리보기도 고정 스타일", detail.contains("tool = activeStyle.tool"))
        assertFalse("미리보기가 현재 선택을 쓰지 않음", detail.contains("tool = doodleTool\n"))
        assertTrue("획 끝에 고정 스타일 해제", detail.contains("activeDoodleStrokeStyle = null"))
    }

    @Test
    fun tray_isWiredWithToggleAndInkAndHint() {
        assertTrue(detail.contains("doodleTool = nextDoodleToolSelection(doodleTool, tool)"))
        assertTrue(detail.contains("inkColorArgb = doodleColorArgb"))
        assertTrue(detail.contains("pickToolHintVisible = doodleTool == null"))
        // 155일차: 마스킹테이프 선택줄은 TapeWorkspaceDock으로 바뀌었다. 156일차: 배경은 한 화면으로 합쳐 도크가 없어져 사진·스티커 2곳.
        // 171일차: 사진 탭도 사진첩 한 장으로 합쳐 공용 선택줄이 없다.
        assertEquals("사진 탭의 공용 선택줄은 없음", 0, Regex("""EditorSubcategoryNavBar\(""").findAll(detail).count())
        assertEquals("스티커 작업 공간은 1곳", 1, Regex("""StickerWorkspace\(""").findAll(detail).count())
        assertEquals("테이프 도크 1곳", 1, Regex("""TapeWorkspaceDock\(""").findAll(detail).count())
    }

    @Test
    fun tray_usesMockupMotionAndRespectsReducedMotion() {
        assertTrue(tray.contains("CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)"))
        assertTrue(tray.contains("rememberSystemReducedMotion()"))
        assertTrue(tray.contains("if (reduceMotion) snap() else tween(DOODLE_TOOL_MOTION_MS"))
        assertTrue("접근성 이름·선택 상태", tray.contains("contentDescription = item.name") && tray.contains("this.selected = selected"))
        assertFalse("선택 표시 밑줄·타원 구멍 없음", tray.contains("Oval") || tray.contains("drawOval"))
    }
}
