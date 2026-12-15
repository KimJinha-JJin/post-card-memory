package com.postcardmemory.ui.lab

import com.postcardmemory.ui.detail.inkpad.PressCurve
import com.postcardmemory.ui.detail.inkpad.PressMotion
import com.postcardmemory.ui.detail.inkpad.PressPhase
import com.postcardmemory.ui.detail.inkpad.PressTimeline

import kotlin.math.roundToInt

/*
 * 162일차 도장·인주 조작감 실험실(디버그 빌드 전용) — 순수 계산부.
 *
 * 화면·진동과 분리해 JVM 테스트로 시간표와 햅틱 계획을 고정한다. 여기 값은 실험
 * 시작값일 뿐 확정값이 아니며, 어떤 값도 저장하지 않는다(화면을 닫으면 사라진다).
 * 시작값은 161일차 H4(하강 270 · 최대 깊이까지 350 · 유지 520 · 상승 255 · 깊이 91%)와
 * A3 반죽형(깊이 계수 0.78)을 그대로 옮겼다. 복원 시간과 점착 강도는 이번에 새로 분리한 조절값이다.
 */

// ---------------------------------------------------------------- 햅틱 계획

enum class HapticVariant(val label: String, val note: String) {
    V0("V0 없음", "햅틱 없이 화면만"),
    V1("V1 접촉", "인면이 닿는 순간 한 번"),
    V2("V2 접촉+압착", "닿고 나서 눌리는 동안 점점 성기게"),
    V3("V3 접촉+최대", "닿음 + 최대 깊이에서 절제된 한 번"),
    V4("V4 접촉+압착+분리", "V2 + 떨어지는 순간 아주 약하게");

    val hasPress: Boolean get() = this == V2 || this == V4
    val hasMax: Boolean get() = this == V3
    val hasSeparate: Boolean get() = this == V4
    val hasContact: Boolean get() = this != V0
}

/** Android VibrationEffect.Composition 프리미티브와 1:1. 실제 지원 여부는 기기에서 확인한다. */
enum class HapticPrimitive(val label: String) {
    CLICK("CLICK"),
    TICK("TICK"),
    LOW_TICK("LOW_TICK"),
    THUD("THUD"),
    SLOW_RISE("SLOW_RISE")
}

enum class PressTexture(val label: String) {
    TICKS("틱 계단"),
    SLOW_RISE("SLOW_RISE 한 번"),
    WAVE("진폭 파형")
}

enum class HapticMode(val label: String) {
    AUTO("자동(지원 순서대로)"),
    FORCE_WAVEFORM("진폭 파형 강제"),
    FORCE_ONESHOT("단발 강제")
}

data class HapticSettings(
    val variant: HapticVariant = HapticVariant.V1,
    val intensityPct: Int = 60,
    val contactPrimitive: HapticPrimitive = HapticPrimitive.LOW_TICK,
    val texture: PressTexture = PressTexture.TICKS,
    val pressTicks: Int = 5,
    val mode: HapticMode = HapticMode.AUTO,
    val touchUsage: Boolean = true
) {
    fun summary(): String =
        "${variant.label} · 세기 $intensityPct% · 접촉 ${contactPrimitive.label} · " +
            "${texture.label}${if (texture == PressTexture.TICKS) " ${pressTicks}개" else ""} · " +
            "${mode.label} · ${if (touchUsage) "TOUCH 용도" else "용도 지정 없음"}"
}

enum class HapticEvent(val label: String) {
    CONTACT("접촉"),
    PRESS("압착"),
    MAX("최대 압착"),
    SEPARATE("분리")
}

/**
 * @property primitive null이면 진폭 파형 조각(durationMs 동안 scale 세기).
 */
data class HapticPulse(
    val atMs: Float,
    val event: HapticEvent,
    val primitive: HapticPrimitive?,
    val scale: Float,
    val durationMs: Int = 0
)

const val CONTACT_SCALE = 0.7f
const val PRESS_TICK_SCALE = 0.3f
const val PRESS_RISE_SCALE = 0.4f
const val PRESS_WAVE_SCALE = 0.35f
const val MAX_SCALE = 0.5f
const val SEPARATE_SCALE = 0.25f
const val WAVE_SEGMENT_MS = 20

fun hapticPlan(timeline: PressTimeline, settings: HapticSettings): List<HapticPulse> {
    val k = settings.intensityPct.coerceIn(0, 100) / 100f
    val v = settings.variant
    if (!v.hasContact || k == 0f) return emptyList()
    val out = mutableListOf<HapticPulse>()
    out += HapticPulse(timeline.contactMs, HapticEvent.CONTACT, settings.contactPrimitive, CONTACT_SCALE * k)
    if (v.hasPress) {
        val reach = timeline.maxMs - timeline.contactMs
        when (settings.texture) {
            PressTexture.TICKS -> {
                // 같은 깊이만큼 들어갈 때마다 한 번 — 저항 곡선이면 간격이 점점 벌어진다
                val n = settings.pressTicks.coerceIn(1, 12)
                for (i in 1..n) {
                    val target = i / (n + 1f)
                    val x = solveCurve(timeline.motion.curve, target)
                    out += HapticPulse(timeline.contactMs + x * reach, HapticEvent.PRESS, HapticPrimitive.LOW_TICK, PRESS_TICK_SCALE * k)
                }
            }
            PressTexture.SLOW_RISE ->
                out += HapticPulse(timeline.contactMs + 20f, HapticEvent.PRESS, HapticPrimitive.SLOW_RISE, PRESS_RISE_SCALE * k)
            PressTexture.WAVE -> {
                // 들어가는 속도에 비례하는 세기 — 빠르게 들어갈 때 진하고 멈출수록 옅어진다
                val segments = (reach / WAVE_SEGMENT_MS).roundToInt().coerceAtLeast(1)
                for (i in 0 until segments) {
                    val x0 = i / segments.toFloat()
                    val x1 = (i + 1) / segments.toFloat()
                    val speed = (timeline.motion.curve.at(x1) - timeline.motion.curve.at(x0)) * segments
                    val s = (speed / 3f).coerceIn(0f, 1f) * PRESS_WAVE_SCALE * k
                    if (s > 0.01f) {
                        out += HapticPulse(timeline.contactMs + x0 * reach, HapticEvent.PRESS, null, s, WAVE_SEGMENT_MS)
                    }
                }
            }
        }
    }
    if (v.hasMax) out += HapticPulse(timeline.maxMs, HapticEvent.MAX, HapticPrimitive.TICK, MAX_SCALE * k)
    if (v.hasSeparate) out += HapticPulse(timeline.separationMs, HapticEvent.SEPARATE, HapticPrimitive.TICK, SEPARATE_SCALE * k)
    return out.sortedBy { it.atMs }
}

/** curve.at(x) == target 인 x(0..1)를 이분법으로 찾는다. */
internal fun solveCurve(curve: PressCurve, target: Float): Float {
    var lo = 0f
    var hi = 1f
    repeat(40) {
        val mid = (lo + hi) / 2f
        if (curve.at(mid) < target) lo = mid else hi = mid
    }
    return (lo + hi) / 2f
}

/**
 * 화면 프레임에서 한 번에 호출할 묶음으로 나눈다. 접촉~최대 압착은 접촉 프레임에서 한 번에
 * (기기 안에서 지연을 두고) 재생하고, 분리는 시간이 멀어 그 프레임에서 따로 호출한다.
 */
fun hapticGroups(plan: List<HapticPulse>): List<List<HapticPulse>> {
    if (plan.isEmpty()) return emptyList()
    val first = plan.filter { it.event != HapticEvent.SEPARATE }
    val sep = plan.filter { it.event == HapticEvent.SEPARATE }
    return listOfNotNull(first.takeIf { it.isNotEmpty() }, sep.takeIf { it.isNotEmpty() })
}

// ---------------------------------------------------------------- 작업대 흐름

enum class BenchState(val label: String) {
    RESTING("작업대"),
    TRAVEL("들어 올려 이동"),
    PRESSING("인주 누르기"),
    READY("찍을 준비"),
    RETURNING("작업대로 돌아감")
}

data class LabConfig(
    val motion: PressMotion = PressMotion(),
    val haptic: HapticSettings = HapticSettings()
)

enum class TapResult { STARTED, IGNORED_BUSY, IGNORED_SAME }

/**
 * 도장 고르기 → 들어 올려 인주 위로 → 한 번 누르기 → 찍을 준비. 연타·진행 중 다른 도장 선택은
 * 무시하고, 진행 중 인주색 변경은 끝난 뒤 적용한다. 화면을 닫으면 상태째 사라진다(저장 없음).
 */
class StampBenchSession(private val stampCount: Int) {
    var state: BenchState = BenchState.RESTING
        private set
    /** 작업대를 떠나 있는(또는 떠나는) 도장. */
    var activeStamp: Int? = null
        private set
    private var queuedStamp: Int? = null
    var stateStartMs: Float = 0f
        private set
    var pressConfig: LabConfig? = null
        private set
    var pressTimeline: PressTimeline? = null
        private set
    var inkArgb: Long = 0xFFB33A32
        private set
    var pendingInkArgb: Long? = null
        private set
    var pressCount: Int = 0
        private set
    /** 마지막 누르기를 시작한 시각 — 찍을 준비 상태에서도 인주 복원은 이 시각 기준으로 이어진다. */
    var pressStartMs: Float = 0f
        private set

    val busy: Boolean
        get() = state == BenchState.TRAVEL || state == BenchState.PRESSING || state == BenchState.RETURNING

    fun tapStamp(index: Int, nowMs: Float, config: LabConfig): TapResult {
        require(index in 0 until stampCount)
        if (busy) return TapResult.IGNORED_BUSY
        if (state == BenchState.READY && activeStamp == index) return TapResult.IGNORED_SAME
        pressConfig = config
        if (state == BenchState.READY) {
            queuedStamp = index
            enter(BenchState.RETURNING, nowMs)
        } else {
            activeStamp = index
            enter(BenchState.TRAVEL, nowMs)
        }
        return TapResult.STARTED
    }

    /** 같은 도장으로 다시 한 번 누르기(인주 위에 떠 있을 때만). */
    fun repeatPress(nowMs: Float, config: LabConfig): TapResult {
        if (busy) return TapResult.IGNORED_BUSY
        if (state != BenchState.READY) return TapResult.IGNORED_SAME
        startPress(nowMs, config)
        return TapResult.STARTED
    }

    /** 도장을 작업대로 돌려놓는다(처음부터 다시). */
    fun putBack(nowMs: Float): TapResult {
        if (busy) return TapResult.IGNORED_BUSY
        if (state != BenchState.READY) return TapResult.IGNORED_SAME
        queuedStamp = null
        enter(BenchState.RETURNING, nowMs)
        return TapResult.STARTED
    }

    /** 진행 중이면 끝난 뒤 적용하고 false. */
    fun setInk(argb: Long): Boolean {
        if (busy) {
            pendingInkArgb = argb
            return false
        }
        inkArgb = argb
        pendingInkArgb = null
        return true
    }

    /** 매 프레임 호출. 상태가 바뀌면 true. */
    fun update(nowMs: Float): Boolean {
        val elapsed = nowMs - stateStartMs
        when (state) {
            BenchState.TRAVEL ->
                if (elapsed >= TRAVEL_MS) {
                    startPress(nowMs, pressConfig ?: LabConfig())
                    return true
                }
            BenchState.PRESSING -> {
                val tl = pressTimeline ?: return false
                if (elapsed >= tl.riseEndMs) {
                    enter(BenchState.READY, nowMs)
                    return true
                }
            }
            BenchState.RETURNING ->
                if (elapsed >= RETURN_MS) {
                    val next = queuedStamp
                    queuedStamp = null
                    if (next != null) {
                        activeStamp = next
                        enter(BenchState.TRAVEL, nowMs)
                    } else {
                        activeStamp = null
                        enter(BenchState.RESTING, nowMs)
                    }
                    return true
                }
            BenchState.RESTING, BenchState.READY -> Unit
        }
        return false
    }

    private fun startPress(nowMs: Float, config: LabConfig) {
        pressConfig = config
        pressTimeline = PressTimeline(config.motion)
        pressCount += 1
        pressStartMs = nowMs
        enter(BenchState.PRESSING, nowMs)
    }

    private fun enter(next: BenchState, nowMs: Float) {
        state = next
        stateStartMs = nowMs
        if (!busy) {
            pendingInkArgb?.let { inkArgb = it }
            pendingInkArgb = null
        }
    }

    companion object {
        const val TRAVEL_MS = 480f
        const val RETURN_MS = 420f
    }
}
