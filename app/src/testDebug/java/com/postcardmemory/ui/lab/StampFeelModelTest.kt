package com.postcardmemory.ui.lab

import com.postcardmemory.ui.detail.inkpad.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 162일차 도장 조작감 실험실의 시간표·햅틱 계획·작업대 흐름. 감각(좋고 나쁨)은 실기기 QA의
 * 몫이고, 여기서는 "화면과 햅틱이 같은 시각표를 쓰는지"와 "연타·중도 변경 규칙"만 고정한다.
 */
class StampFeelModelTest {
    private val h4 = PressMotion()

    @Test
    fun h4StartValuesMatchDay161Preset() {
        assertEquals(270, h4.descentMs)
        assertEquals(350, h4.reachMs)
        assertEquals(520, h4.holdMs)
        assertEquals(255, h4.riseMs)
        assertEquals(91, h4.depthPct)
        val tl = PressTimeline(h4)
        assertEquals(270f, tl.contactMs, 0f)
        assertEquals(620f, tl.maxMs, 0f)
        assertEquals(1140f, tl.liftMs, 0f)
        assertEquals(1395f, tl.riseEndMs, 0f)
        assertEquals(1.4f * 0.91f * 0.78f, tl.depthMm, 1e-4f)
    }

    @Test
    fun stampTouchesSurfaceExactlyAtContactAndReachesMaxDepth() {
        val tl = PressTimeline(h4)
        assertTrue(tl.poseAt(tl.contactMs - 1f).heightMm > 0f)
        assertEquals(0f, tl.poseAt(tl.contactMs).heightMm, 1e-4f)
        assertEquals(-tl.depthMm, tl.poseAt(tl.maxMs).heightMm, 1e-4f)
        assertEquals(PressPhase.HOLD, tl.poseAt(tl.maxMs + 1f).phase)
        assertEquals(-tl.depthMm, tl.poseAt(tl.liftMs - 1f).heightMm, 1e-4f)
    }

    @Test
    fun resistCurveGoesInFastThenSlowsDown() {
        val tl = PressTimeline(h4.copy(curve = PressCurve.RESIST))
        val reach = tl.maxMs - tl.contactMs
        val first = -tl.poseAt(tl.contactMs + reach * 0.25f).heightMm
        val last = tl.depthMm + tl.poseAt(tl.contactMs + reach * 0.75f).heightMm
        assertTrue("처음 1/4에 더 많이 들어가야 해", first > last * 4f)
        // 등속도 아니다
        assertTrue(first > tl.depthMm * 0.25f)
    }

    @Test
    fun pressNeverOvershootsOrBouncesPastMaxDepth() {
        for (curve in PressCurve.entries) {
            val tl = PressTimeline(h4.copy(curve = curve))
            var prev = 0f
            var t = tl.contactMs
            while (t <= tl.liftMs) {
                val d = -tl.poseAt(t).heightMm
                assertTrue("젤리처럼 되튀면 안 돼($curve, t=$t)", d >= prev - 1e-4f && d <= tl.depthMm + 1e-4f)
                prev = d
                t += 1f
            }
        }
    }

    @Test
    fun dentRecoversOverRecoverTimeWithoutGoingNegative() {
        val tl = PressTimeline(h4.copy(recoverMs = 600))
        assertEquals(tl.depthMm, tl.poseAt(tl.liftMs).dentMm, 1e-4f)
        assertTrue(tl.poseAt(tl.liftMs + 300f).dentMm in 0f..tl.depthMm)
        assertEquals(0f, tl.poseAt(tl.liftMs + 600f).dentMm, 1e-4f)
        assertEquals(PressPhase.DONE, tl.poseAt(tl.totalMs + 1f).phase)
    }

    @Test
    fun stickinessDelaysSeparationAndZeroStickHasNoTack() {
        val none = PressTimeline(h4.copy(stickPct = 0))
        val strong = PressTimeline(h4.copy(stickPct = 100))
        assertTrue(strong.separationMs > none.separationMs)
        var t = none.liftMs
        while (t < none.riseEndMs) {
            assertEquals(0f, none.poseAt(t).tack, 0f)
            t += 5f
        }
        val mid = (strong.liftMs + strong.separationMs) / 2f
        val pose = strong.poseAt(mid)
        if (pose.heightMm >= 0f) assertTrue(pose.tack > 0f)
        assertEquals(0f, strong.poseAt(strong.separationMs + 1f).tack, 0f)
    }

    @Test
    fun motionValuesAreClampedIndependently() {
        val c = PressMotion(descentMs = 5, reachMs = 99999, holdMs = -3, depthPct = 400, riseMs = 1, recoverMs = -1, stickPct = 900).clamped()
        assertEquals(PressMotion.MIN_DESCENT_MS, c.descentMs)
        assertEquals(PressMotion.MAX_REACH_MS, c.reachMs)
        assertEquals(0, c.holdMs)
        assertEquals(100, c.depthPct)
        assertEquals(PressMotion.MIN_RISE_MS, c.riseMs)
        assertEquals(0, c.recoverMs)
        assertEquals(100, c.stickPct)
        // 유지 시간만 바꾸면 접촉·도달 시각은 그대로
        val a = PressTimeline(h4)
        val b = PressTimeline(h4.copy(holdMs = 900))
        assertEquals(a.contactMs, b.contactMs, 0f)
        assertEquals(a.maxMs, b.maxMs, 0f)
    }

    @Test
    fun hapticVariantsFireOnTheVisualTimeline() {
        val tl = PressTimeline(h4)
        assertTrue(hapticPlan(tl, HapticSettings(variant = HapticVariant.V0)).isEmpty())

        val v1 = hapticPlan(tl, HapticSettings(variant = HapticVariant.V1))
        assertEquals(listOf(HapticEvent.CONTACT), v1.map { it.event })
        assertEquals(tl.contactMs, v1.single().atMs, 0f)

        val v2 = hapticPlan(tl, HapticSettings(variant = HapticVariant.V2, pressTicks = 5))
        assertEquals(1 + 5, v2.size)
        assertTrue(v2.drop(1).all { it.event == HapticEvent.PRESS && it.atMs > tl.contactMs && it.atMs < tl.maxMs })
        // 저항 곡선: 같은 깊이마다 틱 → 간격이 점점 벌어진다
        val gaps = v2.drop(1).zipWithNext { a, b -> b.atMs - a.atMs }
        assertTrue(gaps.zipWithNext().all { (a, b) -> b > a })

        val v3 = hapticPlan(tl, HapticSettings(variant = HapticVariant.V3))
        assertEquals(listOf(HapticEvent.CONTACT, HapticEvent.MAX), v3.map { it.event })
        assertEquals(tl.maxMs, v3.last().atMs, 0f)

        val v4 = hapticPlan(tl, HapticSettings(variant = HapticVariant.V4))
        assertEquals(HapticEvent.SEPARATE, v4.last().event)
        assertEquals(tl.separationMs, v4.last().atMs, 0f)
        assertEquals(2, hapticGroups(v4).size)
    }

    @Test
    fun hapticIntensityScalesEveryPulseAndZeroMeansSilent() {
        val tl = PressTimeline(h4)
        val full = hapticPlan(tl, HapticSettings(variant = HapticVariant.V4, intensityPct = 100))
        val half = hapticPlan(tl, HapticSettings(variant = HapticVariant.V4, intensityPct = 50))
        full.zip(half).forEach { (f, h) -> assertEquals(f.scale / 2f, h.scale, 1e-4f) }
        assertTrue(full.all { it.scale <= 1f })
        assertTrue(hapticPlan(tl, HapticSettings(variant = HapticVariant.V4, intensityPct = 0)).isEmpty())
    }

    @Test
    fun sameHapticDifferentMotionMovesPulsesWithMotion() {
        val slow = PressTimeline(h4.copy(descentMs = 500))
        val plan = hapticPlan(slow, HapticSettings(variant = HapticVariant.V3))
        assertEquals(500f, plan.first().atMs, 0f)
        assertEquals(500f + 350f, plan.last().atMs, 0f)
    }

    @Test
    fun benchFlowIgnoresRepeatTapsAndOtherStampsWhileBusy() {
        val s = StampBenchSession(3)
        val cfg = LabConfig()
        assertEquals(TapResult.STARTED, s.tapStamp(0, 0f, cfg))
        assertEquals(TapResult.IGNORED_BUSY, s.tapStamp(0, 10f, cfg))
        assertEquals(TapResult.IGNORED_BUSY, s.tapStamp(1, 20f, cfg))
        assertEquals(0, s.activeStamp)
        s.update(StampBenchSession.TRAVEL_MS)
        assertEquals(BenchState.PRESSING, s.state)
        assertEquals(1, s.pressCount)
        assertEquals(TapResult.IGNORED_BUSY, s.repeatPress(600f, cfg))
        val end = s.pressStartMs + s.pressTimeline!!.riseEndMs
        s.update(end)
        assertEquals(BenchState.READY, s.state)
        assertEquals(TapResult.IGNORED_SAME, s.tapStamp(0, end + 1f, cfg))
        assertEquals(TapResult.STARTED, s.repeatPress(end + 2f, cfg))
        assertEquals(2, s.pressCount)
    }

    @Test
    fun choosingAnotherStampWhileReadyReturnsTheFirstThenPicksTheNext() {
        val s = StampBenchSession(3)
        s.tapStamp(0, 0f, LabConfig())
        s.update(StampBenchSession.TRAVEL_MS)
        val end = s.pressStartMs + s.pressTimeline!!.riseEndMs
        s.update(end)
        assertEquals(TapResult.STARTED, s.tapStamp(2, end, LabConfig()))
        assertEquals(BenchState.RETURNING, s.state)
        s.update(end + StampBenchSession.RETURN_MS)
        assertEquals(BenchState.TRAVEL, s.state)
        assertEquals(2, s.activeStamp)
    }

    @Test
    fun inkChangeWhileMovingWaitsUntilTheMotionEnds() {
        val s = StampBenchSession(3)
        assertTrue(s.setInk(0xFF30415F))
        s.tapStamp(0, 0f, LabConfig())
        assertFalse(s.setInk(0xFF252525))
        assertEquals(0xFF30415F, s.inkArgb)
        assertEquals(0xFF252525, s.pendingInkArgb)
        s.update(StampBenchSession.TRAVEL_MS)
        assertEquals(0xFF30415F, s.inkArgb)
        s.update(s.pressStartMs + s.pressTimeline!!.riseEndMs)
        assertEquals(0xFF252525, s.inkArgb)
        assertEquals(null, s.pendingInkArgb)
    }

    @Test
    fun pressUsesTheConfigSnapshotTakenWhenItStarted() {
        val s = StampBenchSession(3)
        val a = LabConfig(motion = h4.copy(holdMs = 100))
        s.tapStamp(1, 0f, a)
        s.update(StampBenchSession.TRAVEL_MS)
        assertEquals(100, s.pressTimeline!!.motion.holdMs)
    }

    private fun px(a: Int, v: Int) = (a shl 24) or (v shl 16) or (v shl 8) or v

    @Test
    fun inkCompositeKeepsAlphaAndOriginalColorWhenFlat() {
        val shade = intArrayOf(px(255, 255), px(128, 255), 0)
        val gloss = IntArray(3)
        val ink = 0xFFB33A32.toInt()
        val out = composeInkPixels(shade, gloss, ink, strengthPct = 110, glossPct = 0, darkLift = true)
        assertEquals(ink, out[0]) // 명암 1·광택 0이면 원래 색 그대로
        assertEquals(128, out[1] ushr 24)
        assertEquals(0, out[2])
        // 요철 세기 0이면 명암과 무관하게 원색
        val flat = composeInkPixels(intArrayOf(px(255, 60)), IntArray(1), ink, strengthPct = 0, glossPct = 0, darkLift = false)
        assertEquals(ink, flat[0])
    }

    @Test
    fun darkInkKeepsVisibleReliefOnlyWithLift() {
        val shade = intArrayOf(px(255, 90), px(255, 230))
        val black = 0xFF252525.toInt()
        fun spread(o: IntArray) = ((o[1] shr 16) and 0xFF) - ((o[0] shr 16) and 0xFF)
        val off = composeInkPixels(shade, IntArray(2), black, 110, 0, darkLift = false)
        val on = composeInkPixels(shade, IntArray(2), black, 110, 0, darkLift = true)
        assertTrue("검정에서 보정하면 요철 차이가 커져야 해", spread(on) > spread(off))
        // 밝은 색에는 보정이 끼어들지 않는다
        val pastel = 0xFFF2B8C3.toInt()
        assertTrue(composeInkPixels(shade, IntArray(2), pastel, 110, 0, true).contentEquals(composeInkPixels(shade, IntArray(2), pastel, 110, 0, false)))
    }

    @Test
    fun glossOnlyLightensWherePatchExists() {
        val shade = intArrayOf(px(255, 200), px(255, 200))
        val gloss = intArrayOf(0, (255 shl 24) or 0xFFFFFF)
        val out = composeInkPixels(shade, gloss, 0xFF30415F.toInt(), 110, 100, false)
        assertTrue(((out[1] shr 16) and 0xFF) > ((out[0] shr 16) and 0xFF))
    }

    @Test
    fun averageSurfaceKeepsTheOriginalInkColorForLightAndDarkInks() {
        // 기준 밝기에 맞춘 화소는 어떤 색이든 원색 그대로 — 파스텔이 탁해지지 않는다
        val ref = 0.55f
        val v = (ref * 255f).toInt()
        val shade = intArrayOf(px(255, v), px(255, 40), px(255, 220))
        assertEquals(ref, shadeReference(intArrayOf(px(255, v))), 0.01f)
        for (ink in listOf(0xFFF2B8C3.toInt(), 0xFF30415F.toInt(), 0xFFB33A32.toInt())) {
            val out = composeInkPixels(shade, IntArray(3), ink, 110, 0, false, v / 255f, INK_RELIEF_CONTRAST)
            assertEquals(ink and 0xFFFFFF, out[0] and 0xFFFFFF)
            assertTrue(((out[1] shr 16) and 0xFF) <= ((ink shr 16) and 0xFF))
            assertTrue(((out[2] shr 16) and 0xFF) >= ((ink shr 16) and 0xFF))
        }
    }
}
