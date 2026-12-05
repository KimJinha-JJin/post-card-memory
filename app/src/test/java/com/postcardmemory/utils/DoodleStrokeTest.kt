package com.postcardmemory.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * DoodleStroke는 Float/Long/String만 다루는 순수 데이터 클래스라
 * Robolectric 없이 검증할 수 있다(PostcardSealItemTest와 동일한 전제).
 */
class DoodleStrokeTest {

    private fun sampleStroke() =
        DoodleStroke(
            id = "stroke-1",
            points = listOf(
                DoodlePoint(0f, 0f),
                DoodlePoint(0.25f, 0.5f),
                DoodlePoint(1f, 1f)
            ),
            colorArgb = 0xFF252525L,
            width = DoodleStrokeWidth.MEDIUM
        )

    @Test
    fun serialize_thenParse_roundTripsExactly() {
        val stroke = sampleStroke()

        val parsed = deserializeDoodleStroke(stroke.serialize())

        assertEquals(stroke, parsed)
    }

    @Test
    fun serialize_thenParse_roundTripsSinglePointDot() {
        val stroke = sampleStroke().copy(
            points = listOf(DoodlePoint(0.4f, 0.6f))
        )

        val parsed = deserializeDoodleStroke(stroke.serialize())

        assertEquals(stroke, parsed)
    }

    @Test
    fun serialize_thenParse_roundTripsAllWidths() {
        DoodleStrokeWidth.entries.forEach { width ->
            val stroke = sampleStroke().copy(width = width)
            assertEquals(stroke, deserializeDoodleStroke(stroke.serialize()))
        }
    }

    @Test
    fun parse_tooFewFields_returnsNull() {
        assertNull(deserializeDoodleStroke("only\tthree\tfields"))
    }

    @Test
    fun parse_unknownWidth_returnsNull_doesNotSubstituteDefault() {
        val line =
            listOf("stroke-1", "16777215", "UNKNOWN_FUTURE_WIDTH", "0.1,0.1")
                .joinToString("\t")

        assertNull(deserializeDoodleStroke(line))
    }

    @Test
    fun parse_emptyPointsList_returnsNull() {
        val line =
            listOf("stroke-1", "16777215", "MEDIUM", "")
                .joinToString("\t")

        assertNull(deserializeDoodleStroke(line))
    }

    @Test
    fun parse_nonNumericColor_returnsNull() {
        val line =
            listOf("stroke-1", "not-a-long", "MEDIUM", "0.1,0.1")
                .joinToString("\t")

        assertNull(deserializeDoodleStroke(line))
    }

    @Test
    fun parse_skipsSingleCorruptedPointButKeepsRestOfStroke() {
        // 두 번째 점만 깨진 경우, 그 점만 버리고 나머지 점으로 획을 복구한다.
        val line =
            listOf(
                "stroke-1",
                "16777215",
                "MEDIUM",
                "0.1,0.1;garbage;0.9,0.9"
            ).joinToString("\t")

        val parsed = deserializeDoodleStroke(line)

        assertEquals(
            listOf(DoodlePoint(0.1f, 0.1f), DoodlePoint(0.9f, 0.9f)),
            parsed?.points
        )
    }

    @Test
    fun parse_doesNotThrowOnGarbageInput() {
        val result = deserializeDoodleStroke(" random\tgarbage\twith\ttabs\t\t")
        // 예외를 던지지 않는지가 핵심 — null이든 아니든 크래시하지 않으면 통과.
        assertTrue(result == null || result.points.isNotEmpty())
    }

    // ---- tool 필드 (형광펜·점선 도입) ----

    @Test
    fun serialize_thenParse_roundTripsAllStorableTools() {
        // ERASER는 획으로 저장되지 않으므로 왕복 대상이 아니다.
        listOf(DoodleTool.PEN, DoodleTool.HIGHLIGHTER, DoodleTool.DOTTED)
            .forEach { tool ->
                val stroke = sampleStroke().copy(tool = tool)
                assertEquals(stroke, deserializeDoodleStroke(stroke.serialize()))
            }
    }

    @Test
    fun parse_legacyFourFieldLine_restoresAsPen_doesNotDiscardStroke() {
        // 도구 필드가 없던 시절에 저장된 낙서. 반드시 살아남아야 한다.
        val line =
            listOf("stroke-1", "16777215", "MEDIUM", "0.1,0.1;0.9,0.9")
                .joinToString("\t")

        val parsed = deserializeDoodleStroke(line)

        assertEquals(DoodleTool.PEN, parsed?.tool)
        assertEquals(
            listOf(DoodlePoint(0.1f, 0.1f), DoodlePoint(0.9f, 0.9f)),
            parsed?.points
        )
    }

    @Test
    fun parse_unknownTool_restoresAsPen_doesNotDiscardStroke() {
        val line =
            listOf(
                "stroke-1",
                "16777215",
                "MEDIUM",
                "0.1,0.1",
                "UNKNOWN_FUTURE_TOOL"
            ).joinToString("\t")

        val parsed = deserializeDoodleStroke(line)

        assertEquals(DoodleTool.PEN, parsed?.tool)
        assertEquals(listOf(DoodlePoint(0.1f, 0.1f)), parsed?.points)
    }

    @Test
    fun parse_blankTool_restoresAsPen() {
        val line =
            listOf("stroke-1", "16777215", "MEDIUM", "0.1,0.1", "")
                .joinToString("\t")

        assertEquals(DoodleTool.PEN, deserializeDoodleStroke(line)?.tool)
    }

    @Test
    fun parse_storedEraserTool_restoresAsPen() {
        // 지우개는 획을 남기지 않는 도구라 저장값으로 들어오면 펜으로 본다.
        val line =
            listOf("stroke-1", "16777215", "MEDIUM", "0.1,0.1", "ERASER")
                .joinToString("\t")

        assertEquals(DoodleTool.PEN, deserializeDoodleStroke(line)?.tool)
    }

    // ---- renderWidth (렌더러와 지우개 판정이 공유하는 값) ----

    @Test
    fun renderWidth_highlighterIsWiderThanSameWidthPen() {
        val pen = sampleStroke().copy(tool = DoodleTool.PEN)
        val highlighter = sampleStroke().copy(tool = DoodleTool.HIGHLIGHTER)

        assertTrue(highlighter.renderWidth > pen.renderWidth)
        assertEquals(
            DoodleStrokeWidth.MEDIUM.logicalWidth * HIGHLIGHTER_WIDTH_MULTIPLIER *
                HIGHLIGHTER_NIB_SIZE_FACTOR,
            highlighter.renderWidth
        )
    }

    @Test
    fun renderWidth_highlighterUsesDay151NibSizeForAllWidths() {
        // 151일차 승인값: 1.9 × 0.82. 굵기 3단계의 상대 관계(16:30:50)는 그대로다.
        assertEquals(0.82f, HIGHLIGHTER_NIB_SIZE_FACTOR)
        DoodleStrokeWidth.entries.forEach { width ->
            val stroke = sampleStroke().copy(tool = DoodleTool.HIGHLIGHTER, width = width)
            assertEquals(width.logicalWidth * 1.9f * 0.82f, stroke.renderWidth, 0.001f)
        }
    }

    @Test
    fun renderWidth_penUsesStoredWidth_dottedIsThinnerPenDash() {
        DoodleStrokeWidth.entries.forEach { width ->
            assertEquals(width.logicalWidth, sampleStroke().copy(tool = DoodleTool.PEN, width = width).renderWidth)
            // 153일차: 점선은 펜의 0.6배 굵기(저장값은 그대로, 렌더·지우개 판정만).
            assertEquals(
                width.logicalWidth * 0.6f,
                sampleStroke().copy(tool = DoodleTool.DOTTED, width = width).renderWidth,
                0.001f
            )
        }
    }

    @Test
    fun dottedDash_isShortPenDash_notRoundDot() {
        // Paint는 Cap.ROUND라 조각 양끝이 굵기/2씩 늘어난다 → 보이는 조각 = on + w, 보이는 간격 = off - w.
        listOf(9.6f, 18f, 30f).forEach { w ->
            val (on, off) = PostcardRenderSpec.dottedDashIntervals(w).let { it[0] to it[1] }
            assertEquals("보이는 조각 = 굵기×3", w * 3f, on + w, 0.001f)
            assertEquals("보이는 간격 = 굵기×1.5", w * 1.5f, off - w, 0.001f)
            assertTrue("동그란 점이 아니라 길쭉한 조각", on + w > 2f * w)
        }
    }

    @Test
    fun sanitizedDoodlePoint_clampsOutOfRangeValues() {
        val point = sanitizedDoodlePoint(1.5f, -0.5f)

        assertEquals(1f, point.x)
        assertEquals(0f, point.y)
    }

    @Test
    fun sanitizedDoodlePoint_replacesNaNAndInfiniteWithCenter() {
        assertEquals(DoodlePoint(0.5f, 0.5f), sanitizedDoodlePoint(Float.NaN, Float.NaN))
        assertEquals(
            DoodlePoint(0.5f, 0.5f),
            sanitizedDoodlePoint(Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)
        )
    }

    @Test
    fun deserializeDoodleStroke_sanitizesOutOfRangeStoredCoordinates() {
        val line =
            listOf("stroke-1", "16777215", "MEDIUM", "2.0,-3.0")
                .joinToString("\t")

        val parsed = deserializeDoodleStroke(line)

        assertEquals(listOf(DoodlePoint(1f, 0f)), parsed?.points)
    }

    // ---- 152일차: 연필·색연필 ----

    @Test
    fun pencilAndColoredPencil_roundTripWithToolAndColor() {
        val pencil = sampleStroke().copy(id = "p", tool = DoodleTool.PENCIL, colorArgb = PENCIL_GRAPHITE_ARGB)
        val colored = sampleStroke().copy(id = "c", tool = DoodleTool.COLORED_PENCIL, colorArgb = 0xFFFFFFFFL, width = DoodleStrokeWidth.THICK)

        assertEquals(pencil, deserializeDoodleStroke(pencil.serialize()))
        assertEquals(colored, deserializeDoodleStroke(colored.serialize()))
        assertTrue(pencil.serialize().endsWith("\tPENCIL"))
        assertTrue(colored.serialize().endsWith("\tCOLORED_PENCIL"))
    }

    @Test
    fun coloredPencil_keepsEverySharedInkIncludingWhite() {
        val inks = listOf(0xFF252525L, 0xFFB33A32L, 0xFF30415FL, 0xFF704E38L, 0xFF365C4AL, 0xFFFFFFFFL)

        inks.forEach { ink ->
            val stroke = sampleStroke().copy(id = "ink-$ink", tool = DoodleTool.COLORED_PENCIL, colorArgb = ink)
            assertEquals(stroke, deserializeDoodleStroke(stroke.serialize()))
        }
    }

    @Test
    fun confirmedStateFileFormat_roundTripsMixedToolsLineByLine() {
        // 확정 상태 파일은 획마다 serialize()를 한 줄씩 잇고, 읽을 때 줄마다 되살린다.
        val strokes = listOf(
            sampleStroke().copy(id = "1", tool = DoodleTool.PEN),
            sampleStroke().copy(id = "2", tool = DoodleTool.HIGHLIGHTER),
            sampleStroke().copy(id = "3", tool = DoodleTool.DOTTED),
            sampleStroke().copy(id = "4", tool = DoodleTool.PENCIL, colorArgb = PENCIL_GRAPHITE_ARGB),
            sampleStroke().copy(id = "5", tool = DoodleTool.COLORED_PENCIL, colorArgb = 0xFF30415FL)
        )
        val content = strokes.joinToString("\n") { it.serialize() }

        val parsed = content.split("\n").mapNotNull { deserializeDoodleStroke(it) }

        assertEquals(strokes, parsed)
    }

    @Test
    fun pencilStrokeColor_isGraphiteRegardlessOfSelectedInk_othersKeepSelection() {
        val selected = 0xFFB33A32L

        assertEquals(PENCIL_GRAPHITE_ARGB, doodleStrokeColorFor(DoodleTool.PENCIL, selected))
        assertEquals(selected, doodleStrokeColorFor(DoodleTool.COLORED_PENCIL, selected))
        assertEquals(selected, doodleStrokeColorFor(DoodleTool.PEN, selected))
        assertEquals(selected, doodleStrokeColorFor(DoodleTool.HIGHLIGHTER, selected))
    }

    @Test
    fun grainTexturedTools_keepPenWidthForRenderAndEraser() {
        DoodleStrokeWidth.entries.forEach { width ->
            val pencil = sampleStroke().copy(tool = DoodleTool.PENCIL, width = width)
            val colored = sampleStroke().copy(tool = DoodleTool.COLORED_PENCIL, width = width)
            assertEquals(width.logicalWidth, pencil.renderWidth)
            assertEquals(width.logicalWidth, colored.renderWidth)
        }
        assertTrue(DoodleTool.PENCIL.isGrainTextured)
        assertTrue(DoodleTool.COLORED_PENCIL.isGrainTextured)
        assertTrue(DoodleTool.entries.filter { it.isGrainTextured }.size == 2)
    }

    @Test
    fun unknownToolName_restoresAsPenKeepingGeometry_butResaveLosesToolName() {
        // 이전 버전 앱이 처음 보는 도구 이름을 만난 상황과 같은 규칙: 획은 살리되 PEN으로 본다.
        // 그 상태로 다시 저장하면 도구 이름은 PEN으로 바뀐다 — 좌표·색·굵기 보존과
        // 도구 정보 보존은 별개라는 점을 고정해 둔다(152일차 HANDOFF 위험 항목).
        val line = "s1\t4283322970\tTHICK\t0.1,0.2;0.3,0.4\tFUTURE_BRUSH"

        val parsed = deserializeDoodleStroke(line)!!

        assertEquals(DoodleTool.PEN, parsed.tool)
        assertEquals(4283322970L, parsed.colorArgb)
        assertEquals(DoodleStrokeWidth.THICK, parsed.width)
        assertEquals(listOf(DoodlePoint(0.1f, 0.2f), DoodlePoint(0.3f, 0.4f)), parsed.points)
        assertTrue(parsed.serialize().endsWith("\tPEN"))
    }
}
