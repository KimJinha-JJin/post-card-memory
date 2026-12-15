package com.postcardmemory.ui.detail.inkpad

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 미니 도장 작업대: 확정 모션·햅틱 값, 압착 1회, 도장 전환·취소 때 햅틱 누락·지연·중복 방지. */
class MiniStampInkBenchStateTest {
    private val bench = List(4) { floatArrayOf(-91f + 29f * it, 4f) }
    private val pad = floatArrayOf(36f, -4f)
    private val travel = MiniStampInkBenchState.TRAVEL_MS
    private val contact = InkBenchCue.CONTACT
    private val separate = InkBenchCue.SEPARATE

    private fun run(s: MiniStampInkBenchState, from: Float, to: Float, step: Float = 16f): List<Pair<InkBenchCue, Float>> {
        val out = mutableListOf<Pair<InkBenchCue, Float>>()
        var t = from
        while (t <= to) {
            s.update(t).forEach { out += it to t }
            t += step
        }
        return out
    }

    @Test
    fun confirmedMotionAndHapticValues() {
        assertEquals(PressMotion(270, 350, 520, 91, 255, 420, 50, PressCurve.RESIST), PressMotion.CONFIRMED)
        assertEquals(InkLook(21, 31, true), InkLook.CONFIRMED)
        assertEquals(InkpadPulse(16L, 179), inkpadPulseFor(contact, true))
        assertEquals(InkpadPulse(8L, 64), inkpadPulseFor(separate, true))
        assertNull(inkpadPulseFor(separate, false))
    }

    @Test
    fun onePressWithOneContactAndOneSeparationEvenWhenTappedRepeatedly() {
        val s = MiniStampInkBenchState(4)
        val cues = mutableListOf<InkBenchCue>()
        var t = 0f
        while (t < 4000f) {
            cues += s.select(1, t)
            cues += s.update(t)
            t += 16f
        }
        assertEquals(listOf(contact, separate), cues)
        assertEquals(1, s.pressCount)
        assertEquals(InkBenchPhase.READY, s.phase)
    }

    @Test
    fun cuesPassingOnTheSelectionFrameAreReturnedNotLost() {
        val tl = PressTimeline(PressMotion.CONFIRMED)
        for ((cue, at) in listOf(contact to tl.contactMs, separate to tl.separationMs)) {
            val s = MiniStampInkBenchState(4)
            s.select(0, 0f)
            run(s, 0f, travel + at - 5f, 1f)
            val fromSelect = s.select(2, travel + at + 4f)
            assertEquals(listOf(cue), fromSelect)
            assertTrue("같은 신호를 다시 내지 않는다", s.update(travel + at + 4f).isEmpty())
        }
    }

    @Test
    fun switchingWhileTravellingCancelsThatPressAndItsHaptics() {
        val s = MiniStampInkBenchState(4)
        s.select(0, 0f)
        run(s, 0f, 240f)
        val before = s.activeWorld(bench, pad, 240f)!!
        assertTrue(s.select(3, 240f).isEmpty())
        assertEquals(InkBenchPhase.RETURNING, s.phase)
        assertArrayEquals("되돌아가기 시작할 때 튀지 않는다", before, s.activeWorld(bench, pad, 240f)!!, 0.01f)
        val cues = run(s, 240f, 5000f)
        assertEquals(listOf(contact, separate), cues.map { it.first })
        assertEquals("취소된 도장은 누르지 않고 새 도장만 한 번 누른다", 1, s.pressCount)
        assertEquals(3, s.activeIndex)
        // 새 도장의 접촉 시각: 복귀(온 만큼) + 이동 + 하강
        assertEquals(240f + 210f + travel + 270f, cues[0].second, 40f)
    }

    @Test
    fun deselectingWhileTravellingLeavesNoHaptics() {
        val s = MiniStampInkBenchState(4)
        s.select(0, 0f)
        run(s, 0f, 300f)
        s.select(null, 300f)
        assertTrue(run(s, 300f, 5000f).isEmpty())
        assertEquals(0, s.pressCount)
        assertEquals(InkBenchPhase.RESTING, s.phase)
        assertNull(s.activeIndex)
    }

    @Test
    fun switchingWhilePressingFinishesOncePerStamp() {
        val s = MiniStampInkBenchState(4)
        s.select(0, 0f)
        val cues = run(s, 0f, travel + 400f).map { it.first }.toMutableList()
        cues += s.select(1, travel + 401f)
        cues += s.select(2, travel + 402f)
        cues += run(s, travel + 403f, 9000f).map { it.first }
        assertEquals(listOf(contact, separate, contact, separate), cues)
        assertEquals("가운데 고른 도장은 건너뛴다", 2, s.pressCount)
        assertEquals(2, s.activeIndex)
    }

    @Test
    fun lateSelectionFrameAfterTravelEndDoesNotCancelStartedPress() {
        val s = MiniStampInkBenchState(4)
        s.select(0, 0f)
        run(s, 0f, travel - 4f)
        s.select(1, travel + 12f)
        assertEquals(InkBenchPhase.PRESSING, s.phase)
        assertEquals(0, s.activeIndex)
    }

    @Test
    fun longStallDropsStaleCuesInsteadOfPlayingLate() {
        val s = MiniStampInkBenchState(4)
        s.select(0, 0f)
        run(s, 0f, travel + 100f)
        assertTrue("화면이 멈췄다 돌아오면 지난 진동은 울리지 않는다", s.update(20_000f).isEmpty())
        assertEquals(InkBenchPhase.READY, s.phase)
        assertTrue(run(s, 20_016f, 22_000f).isEmpty())
    }

    @Test
    fun showReadyDuringPressIsSilent() {
        val s = MiniStampInkBenchState(4)
        s.select(0, 0f)
        run(s, 0f, travel + 100f)
        s.showReady(1, travel + 110f)
        assertTrue(run(s, travel + 111f, 5000f).isEmpty())
        assertEquals(InkBenchPhase.READY, s.phase)
    }

    /** 프레임을 한 장씩 직접 보내 실제 화면 루프([driveInkBench])를 돌린다. */
    private class Loop {
        val state = MiniStampInkBenchState(4)
        val cues = mutableListOf<InkBenchCue>()
        private val clock = BroadcastFrameClock()
        private val scope = CoroutineScope(Dispatchers.Unconfined + clock)
        private val base = longArrayOf(-1L)
        private var job: Job? = null
        private var nowMs = 1000L

        fun choose(index: Int?, immediate: Boolean = false) {
            job?.cancel()
            job = scope.launch { driveInkBench(state, base, index, immediate, { cues += it }) {} }
        }

        fun frames(ms: Long) = repeat((ms / 16).toInt()) {
            nowMs += 16
            clock.sendFrame(nowMs * 1_000_000L)
        }

        fun close() = job!!.cancel()
    }

    @Test
    fun frameLoopPlaysEachCueOnceAndStopsWhenReady() {
        val loop = Loop()
        loop.choose(2)
        loop.frames(6000)
        assertEquals(listOf(contact, separate), loop.cues)
        assertEquals(InkBenchPhase.READY, loop.state.phase)
    }

    @Test
    fun switchingOnEveryPossibleFrameNeverLosesOrDuplicatesACue() {
        for (at in 0L..2400L step 16L) {
            val loop = Loop()
            loop.choose(0)
            loop.frames(at)
            loop.choose(1)
            loop.frames(9000)
            val expected = List(loop.state.pressCount) { listOf(contact, separate) }.flatten()
            assertEquals("전환 시점 ${at}ms", expected, loop.cues)
            assertEquals(1, loop.state.activeIndex)
            assertEquals(InkBenchPhase.READY, loop.state.phase)
        }
    }

    @Test
    fun closingTheScreenAtAnyMomentLeavesNoLateCue() {
        for (at in 0L..2400L step 16L) {
            val loop = Loop()
            loop.choose(0)
            loop.frames(at)
            val played = loop.cues.toList()
            loop.close()
            loop.frames(5000)
            assertEquals("닫은 시점 ${at}ms", played, loop.cues)
        }
    }

    @Test
    fun editingOrReducedMotionStartsReadyAndSilent() {
        val loop = Loop()
        loop.choose(3, immediate = true)
        loop.frames(5000)
        assertTrue(loop.cues.isEmpty())
        assertEquals(0, loop.state.pressCount)
        assertEquals(InkBenchPhase.READY, loop.state.phase)
    }

    @Test
    fun stampCanBePickedUpOnlyAfterInkingIsFinished() {
        val s = MiniStampInkBenchState(4)
        s.select(2, 0f)
        val done = MiniStampInkBenchState.TRAVEL_MS + s.timeline.totalMs
        var t = 0f
        while (t < done - 16f) {
            s.update(t)
            assertEquals("$t ms", null, s.readyIndex)
            t += 16f
        }
        s.update(done)
        assertEquals(2, s.readyIndex)
        s.select(1, done + 16f)
        assertEquals("바꿔 고르면 바로 집을 수 없다", null, s.readyIndex)
    }
}
