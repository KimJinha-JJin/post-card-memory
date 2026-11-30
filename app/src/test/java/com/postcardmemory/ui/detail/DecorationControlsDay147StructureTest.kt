package com.postcardmemory.ui.detail

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 147일차 D: 승인된 꾸미기 도구 UI 선택(테이프 칩 C 사각 체크 목록형 · 테이프 개선 표기 ·
 * 저장 결과 창 종이색 + 모서리 — 148일차 승인으로 4dp → 0dp)이 실제 코드에 반영됐는지 구조로 확인한다. 저장되는 enum 이름은 그대로여야 한다.
 * (대화창 C 하단 편집 작업대형은 실기기 QA 뒤 사용자 결정으로 되돌려 기존 AlertDialog를 유지한다.)
 */
class DecorationControlsDay147StructureTest {

    private fun read(path: String): String =
        File(listOf("src/main", "app/src/main").first { File(it).exists() }, "java/com/postcardmemory/$path").readText()

    @Test
    fun tapeChips_useSquareCheckGrid_andImprovedLabels_withSameEnumNames() {
        val screen = read("ui/detail/MaskingTapeDetailScreen.kt")
        assertEquals("무늬·가장자리 두 곳", 2, Regex("""\n\s+MaskingTapeCheckGrid\(\n""").findAll(screen).count())
        assertFalse("옛 틴트 상자 칩 제거", screen.contains("SunsetGold.copy(alpha = 0.16f)"))
        assertTrue(screen.contains("MaskingTapePatternKind.PLAIN -> \"무늬 없음\""))

        val item = read("ui/detail/MaskingTapeItem.kt")
        assertTrue(item.contains("NOTCHED_BOTH(\"모서리 자름\")"))
        assertTrue(item.contains("STRAIGHT(\"일자\")"))
        assertTrue(item.contains("TORN_ONE_SIDE(\"한쪽 찢김\")"))
        assertTrue(item.contains("JAGGED_BOTH(\"양쪽 찢김\")"))
        assertEquals(
            listOf("NOTCHED_BOTH", "STRAIGHT", "TORN_ONE_SIDE", "JAGGED_BOTH"),
            MaskingTapeEdgeStyle.entries.map { it.name }
        )
    }

    @Test
    fun saveResultDialog_usesPaperSurfaceAndSquareCorner() {
        val text = read("ui/detail/SaveResultAlertDialog.kt")
        assertTrue(text.contains("containerColor = PaperSurface"))
        assertTrue(text.contains("shape = RoundedCornerShape(SAVE_RESULT_DIALOG_CORNER_DP.dp)"))
        assertEquals(0, SAVE_RESULT_DIALOG_CORNER_DP)
    }
}
