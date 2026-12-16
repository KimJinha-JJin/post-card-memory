package com.postcardmemory.ui.detail.inkpad

/*
 * 162일차 미니 도장 인주 묻히기 — 작업대 상태(순수 계산, 화면·진동·저장과 분리).
 *
 * 화면은 "지금 골라 둔 도장"(desired)만 알려 주고, 상태는 거기로 한 단계씩 수렴한다:
 * 작업대 → 들어 올려 인주 위로(TRAVEL) → 한 번 꾹 누르기(PRESSING) → 찍을 준비(READY).
 * 누르는 중에 다른 도장을 고르면 지금 도장이 끝까지 누른 뒤 작업대로 돌아가고(RETURNING) 새 도장이 나온다.
 * 인주에 내려가기 전(TRAVEL)에 바꾸면 누르지 않고 그 자리에서 되돌아간다 — 취소된 도장은 햅틱도 없다.
 * 움직이는 중에 다시 골라도 쌓이지 않고 마지막 선택만 남는다 — 압착은 도장이 나올 때 1회뿐이다.
 */

enum class InkBenchPhase { RESTING, TRAVEL, PRESSING, READY, RETURNING }

/** 화면이 그 프레임에 울릴 햅틱 신호. */
enum class InkBenchCue { CONTACT, SEPARATE }

class MiniStampInkBenchState(
    val stampCount: Int,
    motion: PressMotion = PressMotion.CONFIRMED
) {
    val timeline = PressTimeline(motion)

    var phase: InkBenchPhase = InkBenchPhase.RESTING
        private set

    /** 작업대를 떠나 있는(이동·누르기·준비·복귀 중인) 도장. */
    var activeIndex: Int? = null
        private set

    /** 사용자가 마지막으로 고른 도장(null = 고른 도장 없음). */
    var desiredIndex: Int? = null
        private set

    var phaseStartMs: Float = 0f
        private set

    /** 지금까지 시작한 압착 횟수(테스트·중복 방지 확인용). */
    var pressCount: Int = 0
        private set

    private var lastPressLocalMs: Float = -1f

    /** 인주를 묻혀 지금 집어서 찍을 수 있는 도장. */
    val readyIndex: Int?
        get() = activeIndex?.takeIf { phase == InkBenchPhase.READY && desiredIndex == it }

    val isBusy: Boolean
        get() = phase == InkBenchPhase.TRAVEL || phase == InkBenchPhase.PRESSING || phase == InkBenchPhase.RETURNING

    /**
     * 도장을 고른다. 같은 도장을 다시 골라도 다시 누르지 않는다.
     * 직전 프레임 이후 지나간 햅틱 신호를 돌려주므로 호출부가 [update]와 똑같이 울려야 한다(버리면 누락된다).
     */
    fun select(index: Int?, nowMs: Float): List<InkBenchCue> {
        require(index == null || index in 0 until stampCount)
        // 고르기 전까지의 시간을 먼저 진행해, 이미 시작된 압착을 뒤늦게 "이동 중 취소"로 보지 않는다
        val cues = update(nowMs)
        desiredIndex = index
        return cues + update(nowMs)
    }

    /**
     * 움직임 없이 바로 "찍을 준비"로 둔다 — 이미 붙인 미니 도장을 편집하러 열었을 때,
     * 시스템 애니메이션이 꺼져 있을 때. 햅틱도 울리지 않는다.
     */
    fun showReady(index: Int?, nowMs: Float) {
        require(index == null || index in 0 until stampCount)
        desiredIndex = index
        activeIndex = index
        phase = if (index == null) InkBenchPhase.RESTING else InkBenchPhase.READY
        phaseStartMs = nowMs
        lastPressLocalMs = -1f
    }

    /**
     * 시간을 [nowMs]까지 진행하고 그 사이에 지나간 햅틱 신호를 돌려준다.
     * 프레임이 오래 멈췄다가 한꺼번에 지나간 신호는 늦게 울리지 않도록 버린다([CUE_STALE_MS]).
     */
    fun update(nowMs: Float): List<InkBenchCue> {
        val cues = mutableListOf<InkBenchCue>()
        var guard = 0
        while (guard++ < 8) {
            val elapsed = nowMs - phaseStartMs
            when (phase) {
                InkBenchPhase.RESTING -> {
                    val target = desiredIndex ?: return cues
                    activeIndex = target
                    enter(InkBenchPhase.TRAVEL, nowMs)
                }
                InkBenchPhase.TRAVEL -> {
                    if (desiredIndex != activeIndex && elapsed < TRAVEL_MS) {
                        // 온 만큼만 거꾸로 — 지금 위치에서 끊김 없이 되돌아간다
                        enter(InkBenchPhase.RETURNING, nowMs - (1f - elapsed / TRAVEL_MS) * RETURN_MS)
                        continue
                    }
                    if (elapsed < TRAVEL_MS) return cues
                    enter(InkBenchPhase.PRESSING, phaseStartMs + TRAVEL_MS)
                    pressCount++
                    lastPressLocalMs = 0f
                }
                InkBenchPhase.PRESSING -> {
                    val local = elapsed
                    collectCue(InkBenchCue.CONTACT, timeline.contactMs, local, cues)
                    collectCue(InkBenchCue.SEPARATE, timeline.separationMs, local, cues)
                    lastPressLocalMs = local
                    if (local < timeline.totalMs) return cues
                    enter(InkBenchPhase.READY, phaseStartMs + timeline.totalMs)
                }
                InkBenchPhase.READY -> {
                    if (desiredIndex == activeIndex) return cues
                    enter(InkBenchPhase.RETURNING, nowMs)
                }
                InkBenchPhase.RETURNING -> {
                    if (elapsed < RETURN_MS) return cues
                    activeIndex = null
                    enter(InkBenchPhase.RESTING, phaseStartMs + RETURN_MS)
                }
            }
        }
        return cues
    }

    private fun collectCue(cue: InkBenchCue, atMs: Float, local: Float, out: MutableList<InkBenchCue>) {
        if (lastPressLocalMs < atMs && local >= atMs && local - atMs <= CUE_STALE_MS) out += cue
    }

    private fun enter(next: InkBenchPhase, atMs: Float) {
        phase = next
        phaseStartMs = atMs
    }

    /** 인주 표면 상태(누르기 중에만). */
    fun pose(nowMs: Float): PressPose? =
        if (phase == InkBenchPhase.PRESSING) timeline.poseAt(nowMs - phaseStartMs) else null

    /** 작업대를 떠난 도장의 세계 좌표. */
    fun activeWorld(
        benchPositions: List<FloatArray>,
        padPos: FloatArray,
        nowMs: Float,
        liftMm: (Int) -> Float = { TRAVEL_LIFT_MM }
    ): FloatArray? {
        val i = activeIndex ?: return null
        val bench = benchPositions[i]
        val elapsed = nowMs - phaseStartMs
        return when (phase) {
            InkBenchPhase.TRAVEL -> inkpadTravelPos(bench, padPos, elapsed / TRAVEL_MS, liftMm(i))
            InkBenchPhase.RETURNING -> inkpadTravelPos(bench, padPos, 1f - elapsed / RETURN_MS, liftMm(i))
            InkBenchPhase.PRESSING -> inkpadPressPos(padPos, pose(nowMs))
            InkBenchPhase.READY -> inkpadPressPos(padPos, null)
            InkBenchPhase.RESTING -> floatArrayOf(bench[0], 0f, bench[1])
        }
    }

    /** 다음 프레임이 필요한지(움직이는 중이거나, 골라 둔 도장으로 아직 가는 중). */
    fun needsFrames(): Boolean = isBusy || desiredIndex != activeIndex

    companion object {
        /** 작업대 → 인주 위 이동, 인주 위 → 작업대 복귀(실험실에서 QA한 값 그대로). */
        const val TRAVEL_MS = 480f
        const val RETURN_MS = 420f
        /** 이만큼보다 늦게 처리된 접촉·분리 신호는 울리지 않는다. */
        const val CUE_STALE_MS = 100f
    }
}
