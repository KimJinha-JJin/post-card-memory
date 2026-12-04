package com.postcardmemory.ui.detail

import com.postcardmemory.utils.DoodleStrokeWidth
import com.postcardmemory.utils.DoodleTool
import com.postcardmemory.utils.PENCIL_GRAPHITE_ARGB
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 152일차 낙서 문구류 작업대: 선택·해제 규칙, 획 시작 시 상태 고정, 잉크 색 합성,
 * 그리고 B 재질 앱 리소스가 연구 원본과 같은 자원인지를 행동·파일 기준으로 확인한다.
 */
class DoodleStationeryTrayTest {

    private fun projectFile(path: String): File =
        listOf(File(path), File("app/$path"), File("../$path")).firstOrNull { it.exists() }
            ?: error("파일을 찾지 못함: $path (cwd=${File(".").absolutePath})")

    @Test
    fun tray_holdsSixToolsOnceInMockupOrder() {
        assertEquals(
            listOf(DoodleTool.PEN, DoodleTool.HIGHLIGHTER, DoodleTool.DOTTED, DoodleTool.PENCIL, DoodleTool.COLORED_PENCIL, DoodleTool.ERASER),
            DOODLE_STATIONERY_TOOLS.map { it.tool }
        )
        assertEquals(DoodleTool.entries.toSet(), DOODLE_STATIONERY_TOOLS.map { it.tool }.toSet())
        assertEquals(listOf("펜", "형광펜", "점선", "연필", "색연필", "지우개"), DOODLE_STATIONERY_TOOLS.map { it.name })
    }

    @Test
    fun trayAndToolSizes_areMockupTimesPointSeven() {
        val heights = DOODLE_STATIONERY_TOOLS.associate { it.tool to it.height.value }
        assertEquals(112f, heights[DoodleTool.PEN])
        assertEquals(98f, heights[DoodleTool.HIGHLIGHTER])
        assertEquals(112f, heights[DoodleTool.DOTTED])
        assertEquals(63f, heights[DoodleTool.ERASER])
        assertEquals(148f, DOODLE_TRAY_HEIGHT.value)
        assertEquals(17f, DOODLE_TOOL_LIFT.value)
        assertEquals(240, DOODLE_TOOL_MOTION_MS)
        // 가장 큰 필기구가 기준선(17) + 상승(17) 뒤에도 작업대 안에 들어간다.
        assertTrue(heights.values.max() + 17f + DOODLE_TOOL_LIFT.value <= DOODLE_TRAY_HEIGHT.value)
    }

    @Test
    fun tapRules_pickUpPutDownAndSwap() {
        assertEquals(DoodleTool.PEN, nextDoodleToolSelection(null, DoodleTool.PEN))
        assertNull("같은 도구 재터치 → 내려놓음", nextDoodleToolSelection(DoodleTool.PEN, DoodleTool.PEN))
        assertEquals(DoodleTool.ERASER, nextDoodleToolSelection(DoodleTool.PEN, DoodleTool.ERASER))
        // 빠른 연속 전환: 마지막으로 누른 도구가 남고, 같은 걸 두 번이면 없음.
        var current: DoodleTool? = null
        listOf(DoodleTool.PEN, DoodleTool.PENCIL, DoodleTool.COLORED_PENCIL, DoodleTool.COLORED_PENCIL, DoodleTool.DOTTED)
            .forEach { current = nextDoodleToolSelection(current, it) }
        assertEquals(DoodleTool.DOTTED, current)
    }

    @Test
    fun strokeStyle_noToolMeansNoStroke_andToolDecidesColor() {
        assertNull(doodleStrokeStyleAtStart(null, 0xFFB33A32L, DoodleStrokeWidth.THICK))
        val pencil = doodleStrokeStyleAtStart(DoodleTool.PENCIL, 0xFFB33A32L, DoodleStrokeWidth.THIN)!!
        assertEquals(DoodleStrokeStyle(DoodleTool.PENCIL, PENCIL_GRAPHITE_ARGB, DoodleStrokeWidth.THIN), pencil)
        val colored = doodleStrokeStyleAtStart(DoodleTool.COLORED_PENCIL, 0xFFFFFFFFL, DoodleStrokeWidth.MEDIUM)!!
        assertEquals(0xFFFFFFFFL, colored.colorArgb)
        assertEquals(DoodleStrokeWidth.MEDIUM, colored.width)
    }

    @Test
    fun inkComposite_followsMockupMultiplyAndMask() {
        val base = intArrayOf(0xFFE0DCD4.toInt(), 0xFFE0DCD4.toInt(), 0xFFE0DCD4.toInt(), 0x00000000, 0xFFE0DCD4.toInt())
        val mask = intArrayOf(0x00000000, 0xFF000000.toInt(), 0xFF000000.toInt(), 0xFF000000.toInt(), 0x80000000.toInt())
        val shade = intArrayOf(0xFF808080.toInt(), 0x00000000, 0xFF808080.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt())
        val ink = 0xFFC86440.toInt()

        val out = compositeDoodleToolInk(base, mask, shade, ink)

        assertEquals("마스크 밖은 원본 그대로", base[0], out[0])
        assertEquals("투명 명암층 → 잉크 그대로", ink, out[1])
        assertEquals("회색 명암 곱하기 → 잉크 약 절반 밝기", 0xFF64_3220.toInt(), out[2])
        assertEquals("투명 바탕 위 마스크 → 불투명 잉크", ink, out[3])
        val half = out[4]
        assertEquals("반 마스크 → 원본과 잉크 사이", 0xFF, half ushr 24)
        assertTrue((half ushr 16 and 0xFF) in 0xC9..0xE0 && (half ushr 8 and 0xFF) in 0x64..0xDC)
    }

    @Test
    fun appResources_areByteCopiesOfApprovedMaterialB() {
        val research = "docs/ai/mockups/day151-doodle-stationery/assets"
        val res = "src/main/res/drawable-nodpi"
        val pairs = mutableListOf("b_eraser.webp" to "doodle_tool_eraser.webp")
        listOf("pen", "highlighter", "dotted").forEach { t ->
            pairs += "b_$t.webp" to "doodle_tool_$t.webp"
            pairs += "b_$t-mask.png" to "doodle_tool_${t}_mask.png"
            pairs += "b_$t-shade.png" to "doodle_tool_${t}_shade.png"
        }
        pairs.forEach { (from, to) ->
            assertArrayEquals("$to = $from", projectFile("$research/$from").readBytes(), projectFile("$res/$to").readBytes())
        }
        assertTrue("지우개는 고정색(마스크 없음)", !projectFile(res).resolve("doodle_tool_eraser_mask.png").exists())
    }

    @Test
    fun realPenMask_tintsOnlyTheColorBand() {
        val dir = "docs/ai/mockups/day151-doodle-stationery/assets"
        fun pixels(name: String) = ImageIO.read(projectFile("$dir/$name")).let { img ->
            IntArray(img.width * img.height).also { img.getRGB(0, 0, img.width, img.height, it, 0, img.width) } to (img.width to img.height)
        }
        val (base, size) = pixels("b_pen.png")
        val (mask, maskSize) = pixels("b_pen-mask.png")
        val (shade, _) = pixels("b_pen-shade.png")
        assertEquals("마스크·이미지 크기 일치", size, maskSize)
        val red = compositeDoodleToolInk(base, mask, shade, 0xFFB33A32.toInt())
        val navy = compositeDoodleToolInk(base, mask, shade, 0xFF30415F.toInt())
        val masked = mask.count { (it ushr 24) > 0 }
        val changed = base.indices.count { red[it] != base[it] }
        // 보고서 maskPixels(3993)는 원본 해상도 기준이라 39×640 마스크에서는 수백 칸이다.
        assertTrue("색 영역 존재 $masked", masked > 200)
        assertTrue("마스크 밖은 안 바뀜", base.indices.filter { (mask[it] ushr 24) == 0 }.all { red[it] == base[it] })
        assertTrue("마스크 안만 바뀜 $changed ≤ $masked", changed <= masked)
        val fullyMasked = base.indices.first { (mask[it] ushr 24) == 255 }
        assertTrue("빨강 잉크는 붉게", (red[fullyMasked] ushr 16 and 0xFF) > (red[fullyMasked] and 0xFF))
        assertTrue("남색 잉크는 푸르게", (navy[fullyMasked] and 0xFF) > (navy[fullyMasked] ushr 16 and 0xFF))
    }
}
