package com.postcardmemory.ui.detail.inkpad

import androidx.compose.ui.geometry.Offset
import com.postcardmemory.ui.detail.SealType
import com.postcardmemory.ui.detail.dragStampPxPerMm
import com.postcardmemory.ui.detail.heldStampPxPerMm
import kotlin.math.abs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 164일차 확정 가안(미니 4 + 큰 소인 4 + 공용 인주통): 크기·누르는 칸·잘림·옮기는 경로·인주 접촉·그림자 방향. */
class MiniStampBenchLayoutTest {
    private val pad = STAMP_BENCH_PAD_POS
    private val widths = listOf(252f, 280f, 316f, 480f)
    private val specs = STAMP_BENCH_TYPES.map { it.inkStampSpec }
    private val largeIndices = STAMP_BENCH_TYPES.indices.filter { !STAMP_BENCH_TYPES[it].isMiniStamp }

    @Test
    fun confirmedSizeAndNothingIsCutWhileMoving() {
        assertEquals("미니 4종 먼저, 큰 소인 4종", listOf(true, true, true, true, false, false, false, false), STAMP_BENCH_TYPES.map { it.isMiniStamp })
        assertEquals(2.09f, fitStampBenchStage(316f, 1f).pxPerMm, 0.02f)
        for (density in listOf(1f, 2.8125f)) for (w in widths) {
            val stage = fitStampBenchStage(w * density, density)
            val b = stampBenchBounds(stage)
            assertTrue("$w: $b", b.left >= 0f && b.top >= 0f && b.right <= stage.width && b.bottom <= stage.height)
            STAMP_BENCH_POSITIONS.forEachIndexed { i, p ->
                for (k in 0..40) {
                    val m = stampImageBounds(stage, specs[i], inkpadTravelPos(p, pad, k / 40f, specs[i].liftMm))
                    assertTrue("옮기는 동안 옆·아래로 넘지 않음 $w: $m", m.left >= -1f && m.right <= stage.width + 1f && m.bottom <= stage.height)
                    assertTrue("위로는 그리기 여유 안에서만 $w: $m", m.top >= -BENCH_LIFT_OVERFLOW_DP * density)
                }
            }
            assertEquals("가운데 정렬", stage.width / 2f, b.center.x, 0.5f)
            assertEquals(stage.height / 2f, b.center.y, 0.5f)
        }
    }

    @Test
    fun touchCellsNeverOverlapAndStayLargeEnough() {
        for (density in listOf(1f, 2.8125f)) for (w in widths) {
            val stage = fitStampBenchStage(w * density, density)
            val cells = STAMP_BENCH_TYPES.indices.map { stampTouchRect(stage, it) }
            cells.take(4).zipWithNext { a, b -> assertEquals("이웃 칸은 맞닿기만 한다", a.right, b.left) }
            for (a in cells.indices) for (b in a + 1 until cells.size) {
                val o = cells[a].intersect(cells[b])
                assertTrue("$w: $a 번과 $b 번 칸이 겹침 $o", o.width <= 0 || o.height <= 0)
            }
            val slot = inkSlotRange(stage)
            val bottomRow = listOf(SealType.WAVE_CANCEL, SealType.AIR_MAIL).map { cells[STAMP_BENCH_TYPES.indexOf(it)] }
            assertTrue("잉크색 자리는 양옆 칸과 겹치지 않는다", bottomRow[0].right <= slot.first && slot.last <= bottomRow[1].left)
            cells.forEachIndexed { i, c ->
                assertTrue("$w 칸 $c", c.width >= 48 * density && c.height >= 48 * density)
                assertTrue("$w 칸 $c", c.left >= 0 && c.right <= stage.width && c.top >= 0 && c.bottom <= stage.height)
                val p = STAMP_BENCH_POSITIONS[i]
                val label = stage.project(p[0], specs[i].labelY, p[1] + specs[i].labelZ)
                assertTrue("문양이 자기 칸 안에 있다", label.x.toInt() in c.left until c.right && label.y.toInt() in c.top until c.bottom)
            }
        }
    }

    /** 두 볼록 윤곽이 [slack]mm 넘게 겹치는지(분리축). */
    private fun overlaps(a: List<Offset>, b: List<Offset>, slack: Float = 0.2f): Boolean =
        listOf(a, b).none { poly ->
            poly.indices.any { i ->
                val e = poly[(i + 1) % poly.size] - poly[i]
                val n = Offset(e.y, -e.x) / e.getDistance()
                val pa = a.map { it.x * n.x + it.y * n.y }
                val pb = b.map { it.x * n.x + it.y * n.y }
                pa.min() > pb.max() - slack || pb.min() > pa.max() - slack
            }
        }

    @Test
    fun stampRisesStraightUpBeforeMovingAndNeverCutsThroughAnything() {
        class Solid(val name: String, val outline: List<Offset>, val y0: Float, val y1: Float)
        fun at(outline: List<Offset>, x: Float, z: Float) = outline.map { it + Offset(x, z) }
        val padSolids = InkPadSpec.WIDE.tiers.map { (half, top) -> Solid("인주통", at(rectOutline(half), pad[0], pad[1]), 0f, top) }
        for ((i, p) in STAMP_BENCH_POSITIONS.withIndex()) {
            val spec = specs[i]
            assertArrayEquals(floatArrayOf(p[0], 0f, p[1]), inkpadTravelPos(p, pad, 0f, spec.liftMm), 0.001f)
            assertArrayEquals(
                "누르기 시작 자리와 이어진다",
                inkpadPressPos(pad, PressTimeline(PressMotion.CONFIRMED).poseAt(0f)), inkpadTravelPos(p, pad, 1f, spec.liftMm), 0.001f
            )
            val others =
                padSolids + STAMP_BENCH_POSITIONS.indices.filter { it != i }.flatMap { j ->
                    val o = STAMP_BENCH_POSITIONS[j]
                    specs[j].parts.map { Solid(STAMP_BENCH_TYPES[j].label, at(it.lower, o[0], o[1]), it.y0, it.y1) }
                }
            var previous = 0f
            for (k in 0..500) {
                val w = inkpadTravelPos(p, pad, k / 500f, spec.liftMm)
                assertTrue("내려갔다 올라가지 않는다", w[1] >= previous - 0.02f)
                previous = w[1]
                if (abs(w[0] - p[0]) > 0.5f || abs(w[2] - p[1]) > 0.5f) assertTrue("먼저 들어 올린다: ${w[1]}", w[1] > spec.liftMm * 0.85f)
                for (part in spec.parts) for (o in others) {
                    if (w[1] + part.y0 >= o.y1 - 0.05f || w[1] + part.y1 <= o.y0 + 0.05f) continue
                    assertTrue("${STAMP_BENCH_TYPES[i].label}이(가) ${o.name}을(를) 뚫음 (${k / 5f}%)", !overlaps(at(part.lower, w[0], w[2]), o.outline))
                }
            }
        }
    }

    @Test
    fun everyStampFaceFitsTheWidenedInkAndSinksBehindItsOwnFrontEdge() {
        val stage = fitStampBenchStage(316f, 1f)
        for ((i, spec) in specs.withIndex()) {
            val name = STAMP_BENCH_TYPES[i].label
            assertTrue("$name 바닥이 인주 밖으로 나감", spec.base.all { abs(it.x) <= InkPadSpec.WIDE.inkHalfMm + 0.01f && abs(it.y) <= InkPadSpec.WIDE.inkHalfMm + 0.01f })
            assertTrue("$name 자국이 바닥보다 큼", spec.dent.maxOf { it.x } < spec.base.maxOf { it.x })
            val edge = sinkEdge(stage, spec, InkPadSpec.WIDE)
            edge.zipWithNext { a, b -> assertTrue("$name 가림선은 오른쪽에서 왼쪽으로 이어진다", a.x >= b.x) }
            val front = stage.project(pad[0], InkpadGeo.INK_TOP_MM, pad[1] + frontEdge(spec.base, 0f))
            assertTrue("$name 가림선이 앞 가장자리까지 내려온다", edge.maxOf { it.y } >= front.y - 0.5f)
        }
        // 둥근 도장은 네모 모서리가 아니라 둥근 가장자리를 따라 잠긴다
        val round = sinkEdge(stage, SealType.CIRCLE_POSTMARK.inkStampSpec, InkPadSpec.WIDE)
        val square = sinkEdge(stage, SealType.AIR_MAIL.inkStampSpec, InkPadSpec.WIDE)
        assertTrue(round.size > 8 && square.size <= 4 && round.maxOf { it.y } < square.maxOf { it.y })
    }

    @Test
    fun heldStampMatchesTheMarkAndLargeOnesGrowOnlyTowardThePostcard() {
        val density = 2.8125f
        val mini = SealType.HEART
        val miniSide = 90f * 0.55f * density
        assertEquals("미니 기본 크기는 작업대와 같다", MAX_DP_PER_MM * density, heldStampPxPerMm(mini.inkStampSpec, miniSide, density), 0.001f)
        assertEquals("도장 면이 문양과 같은 폭", 180f * density, heldStampPxPerMm(mini.inkStampSpec, 180f * density, density) * 25f, 0.01f)
        val bench = fitStampBenchStage(316f * density, density).pxPerMm
        for (approach in listOf(0f, 0.5f, 1f)) {
            assertEquals("미니 도장은 끄는 동안 크기가 그대로", MAX_DP_PER_MM * density, dragStampPxPerMm(mini, miniSide, density, bench, approach), 0.001f)
        }
        for (i in largeIndices) {
            val type = STAMP_BENCH_TYPES[i]
            val side = 90f * density
            assertEquals("집는 순간은 작업대 크기", bench, dragStampPxPerMm(type, side, density, bench, 0f), 0.001f)
            val full = dragStampPxPerMm(type, side, density, bench, 1f)
            assertEquals("엽서에서는 도장 면 = 문양 폭", side, full * 32f, 0.01f)
            assertEquals("약 1.35배", 1.35f, full / bench, 0.02f)
        }
    }

    @Test
    fun shadowsFollowTheBakedLightAndFadeInOnlyWhereTheyFall() {
        val stage = fitStampBenchStage(316f, 1f)
        val p = STAMP_BENCH_POSITIONS[0]
        val onFloor = shadowsOnLevel(stage, MINI_STAMP_SPEC, floatArrayOf(p[0], 0f, p[1]), 0f).single()
        val foot = stage.project(p[0], 0f, p[1])
        assertTrue("빛이 왼쪽에서 오니 그림자는 오른쪽으로 길다", onFloor.maxOf { it.x } - foot.x > foot.x - onFloor.minOf { it.x } + 10f)
        // 옆 도장 앞면: 빛 쪽(왼쪽) 도장만 오른쪽 도장에 그림자를 드리운다
        val right = STAMP_BENCH_POSITIONS[1]
        assertTrue(shadowsOnFront(stage, MINI_STAMP_SPEC, floatArrayOf(p[0], 0f, p[1]), right[1] + InkpadGeo.F_HALF_MM).isNotEmpty())
        // 인주 속으로 다 들어간 부분은 인주 위에 그림자를 만들지 않는다
        specs.forEach { assertTrue(shadowsOnLevel(stage, it, floatArrayOf(0f, -30f, 0f), 0f).isEmpty()) }
    }
}
