package com.postcardmemory.ui.detail.inkpad

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow

/*
 * 162일차 미니 도장 인주 묻히기 — 순수 계산부(정식 앱과 디버그 조작감 실험실이 함께 쓴다).
 *
 * 시간표(PressTimeline)와 인주 표면 합성(composeInkPixels)은 실험실에서 실기기로 확정한 계산 그대로다.
 * 정식 앱은 [PressMotion.CONFIRMED]·[InkLook.CONFIRMED]만 쓴다. 어떤 값도 저장하지 않는다.
 */

/** 인주에 닿은 뒤 최대 깊이까지 들어가는 모양. */
enum class PressCurve(val label: String) {
    /** 처음엔 비교적 빠르게, 깊어질수록 느려진다(밀도 있는 재질의 저항). */
    RESIST("저항 곡선"),
    /** 161일차 목업의 코사인 곡선(천천히 시작해 천천히 멈춤). */
    COSINE("H4 원래 곡선");

    fun at(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return when (this) {
            RESIST -> 1f - (1f - t).pow(3)
            COSINE -> cosineEase(t)
        }
    }
}

fun cosineEase(x: Float): Float = (0.5f - cos(PI * x.coerceIn(0f, 1f)).toFloat() * 0.5f)

data class PressMotion(
    val descentMs: Int = 270,
    val reachMs: Int = 350,
    val holdMs: Int = 520,
    val depthPct: Int = 91,
    val riseMs: Int = 255,
    val recoverMs: Int = 420,
    val stickPct: Int = 50,
    val curve: PressCurve = PressCurve.RESIST
) {
    fun clamped(): PressMotion =
        copy(
            descentMs = descentMs.coerceIn(MIN_DESCENT_MS, MAX_DESCENT_MS),
            reachMs = reachMs.coerceIn(MIN_REACH_MS, MAX_REACH_MS),
            holdMs = holdMs.coerceIn(0, MAX_HOLD_MS),
            depthPct = depthPct.coerceIn(0, 100),
            riseMs = riseMs.coerceIn(MIN_RISE_MS, MAX_RISE_MS),
            recoverMs = recoverMs.coerceIn(0, MAX_RECOVER_MS),
            stickPct = stickPct.coerceIn(0, 100)
        )

    fun summary(): String =
        "하강 $descentMs · 도달 $reachMs · 유지 $holdMs · 깊이 $depthPct% · 상승 $riseMs · " +
            "복원 $recoverMs · 점착 $stickPct% · ${curve.label}"

    companion object {
        /** 162일차 실기기 QA 확정값(H4): 하강 270 · 도달 350 · 유지 520 · 깊이 91% · 상승 255 · 복원 420 · 점착 50% · 저항 곡선. */
        val CONFIRMED = PressMotion()

        const val MIN_DESCENT_MS = 80
        const val MAX_DESCENT_MS = 900
        const val MIN_REACH_MS = 40
        const val MAX_REACH_MS = 1200
        const val MAX_HOLD_MS = 1500
        const val MIN_RISE_MS = 60
        const val MAX_RISE_MS = 900
        const val MAX_RECOVER_MS = 2000
    }
}

enum class PressPhase(val label: String) {
    APPROACH("접근"),
    PRESS("압착"),
    HOLD("최대 압착 유지"),
    SEPARATE("분리"),
    RECOVER("복원"),
    DONE("찍을 준비")
}

/**
 * @property heightMm 도장 인면이 눌리지 않은 인주 표면보다 얼마나 위에 있는지. 음수면 그만큼 눌려 들어감.
 * @property dentMm 인주 표면이 패인 깊이.
 * @property tack 0..1, 인면과 표면 사이에 가늘게 따라붙는 점착의 세기.
 */
data class PressPose(
    val heightMm: Float,
    val dentMm: Float,
    val tack: Float,
    val phase: PressPhase
)

/** 인주 위 한 번 누르기의 시간표. 시각은 모두 누르기 시작(도장이 인주 위에 떠 있는 순간) 기준 ms. */
class PressTimeline(motion: PressMotion) {
    val motion: PressMotion = motion.clamped()
    val contactMs: Float = this.motion.descentMs.toFloat()
    val maxMs: Float = contactMs + this.motion.reachMs
    val liftMs: Float = maxMs + this.motion.holdMs
    val riseEndMs: Float = liftMs + this.motion.riseMs
    val depthMm: Float = MAX_DEPTH_MM * this.motion.depthPct / 100f * A3_DEPTH_FACTOR
    private val stick: Float = this.motion.stickPct / 100f
    val stickBreakMm: Float = STICK_MAX_MM * stick
    val totalMs: Float = max(riseEndMs, liftMs + this.motion.recoverMs)

    /** 인면이 인주에서 완전히 떨어지는(점착이 끊기는) 시각. */
    val separationMs: Float = run {
        var t = liftMs
        while (t < riseEndMs && heightDuringRise(t) < stickBreakMm) t += 1f
        t.coerceAtMost(riseEndMs)
    }

    private fun heightDuringRise(t: Float): Float {
        val r = ((t - liftMs) / this.motion.riseMs).coerceIn(0f, 1f)
        // 점착이 셀수록 처음 떨어지는 순간이 굼뜨다 — 반죽에서 살짝 붙잡혔다 빠지는 느낌
        val sticky = r.pow(1f + STICK_SLOWDOWN * stick)
        return -depthMm + (HOVER_MM + depthMm) * cosineEase(sticky)
    }

    private fun recoveryDent(t: Float): Float {
        if (t < liftMs) return depthMm
        if (this.motion.recoverMs == 0) return 0f
        val x = ((t - liftMs) / this.motion.recoverMs).coerceIn(0f, 1f)
        return depthMm * (1f - x).pow(2)
    }

    fun poseAt(t: Float): PressPose {
        if (t < contactMs) {
            val f = t.coerceAtLeast(0f) / contactMs
            return PressPose(HOVER_MM * (1f - cosineEase(f)), 0f, 0f, PressPhase.APPROACH)
        }
        if (t < maxMs) {
            val p = this.motion.curve.at((t - contactMs) / this.motion.reachMs) * depthMm
            return PressPose(-p, p, 0f, PressPhase.PRESS)
        }
        if (t < liftMs) return PressPose(-depthMm, depthMm, 0f, PressPhase.HOLD)
        val h = if (t < riseEndMs) heightDuringRise(t) else HOVER_MM
        val surfaceFollow = if (h < 0f) -h else 0f
        val dent = max(surfaceFollow, recoveryDent(t))
        val tack =
            if (stickBreakMm > 0f && h >= 0f && t < separationMs) (1f - h / stickBreakMm).coerceIn(0f, 1f) else 0f
        val phase =
            when {
                t < separationMs -> PressPhase.SEPARATE
                dent > 0.001f -> PressPhase.RECOVER
                else -> PressPhase.DONE
            }
        return PressPose(h, dent, tack, phase)
    }

    companion object {
        /** 깊이 100%일 때 인면이 들어가는 최대 깊이(mm, A3 계수 적용 전). */
        const val MAX_DEPTH_MM = 1.4f
        /** A3 반죽형 재질의 깊이 계수(161일차 목업). */
        const val A3_DEPTH_FACTOR = 0.78f
        /** 누르기 전후 도장이 인주 위에 떠 있는 높이. */
        const val HOVER_MM = 6f
        /** 점착 100%일 때 실이 끊기는 높이. */
        const val STICK_MAX_MM = 0.9f
        const val STICK_SLOWDOWN = 0.8f
    }
}

// ---------------------------------------------------------------- 인주 표면 합성

/**
 * 인주 윗면·옆면 한 장을 미리 합성한다(색이나 질감 설정이 바뀔 때만).
 * 평평한 원색 × 명암(요철 세기만큼) → 어두운 색 요철 보정(screen) → 광택(흰색 덮기). 알파는 명암 자원 그대로.
 * 색 필터·블렌드 모드 구현 차이를 피하려고 화소 계산으로 직접 만든다. 입력·출력은 비곱셈 ARGB.
 */
fun composeInkPixels(
    shade: IntArray,
    gloss: IntArray,
    inkArgb: Int,
    strengthPct: Int,
    glossPct: Int,
    darkLift: Boolean,
    /** 명암 자원의 "평평한 윗면" 기준 밝기. 이 밝기에서 원색 그대로가 되도록 맞춘다(1이면 곱하기 그대로). */
    shadeRef: Float = 1f,
    /** 기준 밝기 대비 요철 명암을 얼마나 살릴지(L3 절제). */
    reliefContrast: Float = 1f
): IntArray {
    require(shade.size == gloss.size)
    val ir = ((inkArgb shr 16) and 0xFF) / 255f
    val ig = ((inkArgb shr 8) and 0xFF) / 255f
    val ib = (inkArgb and 0xFF) / 255f
    val relief = (strengthPct / 110f).coerceIn(0f, 1f)
    val dark = if (darkLift) ((0.12f - relativeLuminance(inkArgb)) / 0.12f).coerceIn(0f, 1f) else 0f
    val lift = DARK_LIFT_MAX * dark * relief
    val glossK = (glossPct / 100f * GLOSS_MAX_ALPHA * (strengthPct / 110f).coerceIn(0f, 1.4f)).coerceIn(0f, 1f)
    val out = IntArray(shade.size)
    for (i in shade.indices) {
        val s = shade[i]
        val a = (s ushr 24) and 0xFF
        if (a == 0) continue
        val d = ((s shr 16) and 0xFF) / 255f
        val m = (1f + relief * reliefContrast * (d / shadeRef - 1f)).coerceIn(0f, 1.6f)
        val g = glossK * (((gloss[i] ushr 24) and 0xFF) / 255f)
        fun ch(c: Float): Int {
            var v = c * m
            if (lift > 0f) v = 1f - (1f - v) * (1f - d * lift)
            v += (1f - v) * g
            return (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        }
        out[i] = (a shl 24) or (ch(ir) shl 16) or (ch(ig) shl 8) or ch(ib)
    }
    return out
}

const val DARK_LIFT_MAX = 0.16f
/** 앱 실험실 기본 요철 대비 — 기준 밝기에서 벗어난 명암을 이만큼만 살린다. */
const val INK_RELIEF_CONTRAST = 0.55f

/** 불투명 화소의 평균 밝기(명암 기준). */
fun shadeReference(shade: IntArray): Float {
    var sum = 0.0
    var n = 0
    for (p in shade) if ((p ushr 24) == 0xFF) {
        sum += ((p shr 16) and 0xFF) / 255.0
        n++
    }
    return if (n == 0) 1f else (sum / n).toFloat().coerceAtLeast(0.05f)
}
const val GLOSS_MAX_ALPHA = 0.6f

fun relativeLuminance(argb: Int): Float {
    fun lin(c: Int): Float {
        val v = c / 255f
        return if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    }
    return 0.2126f * lin((argb shr 16) and 0xFF) + 0.7152f * lin((argb shr 8) and 0xFF) + 0.0722f * lin(argb and 0xFF)
}

/** 인주 표면 표현 설정. 요철 세기·광택은 실험실 슬라이더와 같은 % 단위. */
data class InkLook(val strengthPct: Int = 110, val glossPct: Int = 50, val darkLift: Boolean = true) {
    companion object {
        /** 162일차 실기기 QA 확정: 요철 21 · 광택 31 · 어두운 색 요철 보정 켬. */
        val CONFIRMED = InkLook(strengthPct = 21, glossPct = 31, darkLift = true)
    }
}
