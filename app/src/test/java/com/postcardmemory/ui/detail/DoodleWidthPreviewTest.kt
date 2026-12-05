package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.readStructureTestSource
import com.postcardmemory.utils.DoodleStrokeWidth
import com.postcardmemory.utils.DoodleTool
import com.postcardmemory.utils.PENCIL_GRAPHITE_ARGB
import com.postcardmemory.utils.renderWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 153일차 굵기 견본 3칸: 견본 획이 칸 안(엽서 비율)에 놓이고, 집은 필기구·잉크·굵기를
 * 그대로 따르며, 엽서와 같은 렌더러로 그려지는지(구조) 확인한다.
 */
class DoodleWidthPreviewTest {

    private val red = 0xFFB33A32L

    private fun sample(tool: DoodleTool?, width: DoodleStrokeWidth = DoodleStrokeWidth.MEDIUM) =
        doodleWidthPreviewStroke(tool, red, width, tileWidthPx = 300f, tileHeightPx = 110f, postcardWidthPx = 840f)

    @Test
    fun sample_staysInsideTile_inPostcardProportion() {
        val stroke = sample(DoodleTool.PEN)
        val maxX = 300f / 840f
        val maxY = 110f / 840f
        val thickHalf = DoodleStrokeWidth.THICK.logicalWidth * 1.9f * 0.82f / 2f / 2048f
        assertTrue(stroke.points.size > 2)
        stroke.points.forEach { p ->
            assertTrue("가로가 칸 안(굵은 형광펜 반폭 여유)", p.x - thickHalf >= 0f && p.x + thickHalf <= maxX)
            assertTrue("세로가 칸 안(굵은 형광펜 반폭 여유)", p.y - thickHalf >= 0f && p.y + thickHalf <= maxY)
        }
        assertTrue("가로 직선 한 획", stroke.points.all { it.y == stroke.points.first().y })
        assertTrue("왼쪽에서 오른쪽으로", stroke.points.zipWithNext().all { (a, b) -> b.x > a.x })
    }

    @Test
    fun sample_followsToolInkAndWidth() {
        DoodleStrokeWidth.entries.forEach { w -> assertEquals(w, sample(DoodleTool.PEN, w).width) }
        assertEquals(DoodleTool.HIGHLIGHTER, sample(DoodleTool.HIGHLIGHTER).tool)
        assertTrue("형광펜 견본은 실제 형광펜 렌더 굵기", sample(DoodleTool.HIGHLIGHTER).renderWidth > sample(DoodleTool.PEN).renderWidth)
        assertEquals(red, sample(DoodleTool.COLORED_PENCIL).colorArgb)
        assertEquals("연필은 흑연색", PENCIL_GRAPHITE_ARGB, sample(DoodleTool.PENCIL).colorArgb)
        assertEquals("안 집었으면 펜", DoodleTool.PEN, sample(null).tool)
        val eraser = sample(DoodleTool.ERASER)
        assertEquals("지우개는 획 도구가 아니라 펜 모양 띠", DoodleTool.PEN, eraser.tool)
        assertNotEquals("지우개 띠는 잉크색이 아님", red, eraser.colorArgb)
        assertEquals("같은 칸은 같은 id(결 고정)", sample(DoodleTool.PENCIL).id, sample(DoodleTool.PENCIL).id)
    }

    @Test
    fun panel_drawsSamplesWithSharedRenderer_andNoSlider() {
        val panel = readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/DoodleDetailScreen.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/DoodleDetailScreen.kt"
            )
        )
        assertTrue(panel.contains("PostcardRenderSpec.drawDoodleStrokes("))
        assertTrue(panel.contains("targetSize = postcardWidth"))
        assertTrue(panel.contains("DoodleStrokeWidth.entries.forEach"))
        assertFalse("슬라이더 제거", panel.contains("EditorSlider("))
        assertTrue("접근성 이름·선택", panel.contains("contentDescription = doodleWidthDescription(width)") && panel.contains("selected = isWidthSelected"))
        val detail = readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt"
            )
        )
        assertTrue(detail.contains("previewTool = doodleTool") && detail.contains("postcardWidthPx = postcardPreviewSize.width"))
    }
}
