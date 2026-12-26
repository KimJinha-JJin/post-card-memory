package com.postcardmemory.ui.lab

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import kotlin.math.roundToInt

/*
 * 실험실 전용 진동 실행부. 기존 앱의 날인·스티커·편지지 진동(createOneShot)과 완전히 별개이며
 * 그 코드는 건드리지 않는다. 지원 여부는 추측하지 않고 이 기기의 API 응답으로 판정해
 * 실제로 쓴 방식을 문자열로 돌려준다. "호출 시각"은 vibrate()를 부른 순간이고, 모터가
 * 실제로 떨린 시각은 앱에서 알 수 없다(별도 측정 필요).
 */
class StampFeelHaptics(context: Context) {
    private val appContext = context.applicationContext

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Vibrator::class.java)
        }

    val hasVibrator: Boolean = vibrator?.hasVibrator() == true
    val hasAmplitudeControl: Boolean = vibrator?.hasAmplitudeControl() == true

    private fun primitiveId(p: HapticPrimitive): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return when (p) {
            HapticPrimitive.CLICK -> VibrationEffect.Composition.PRIMITIVE_CLICK
            HapticPrimitive.TICK -> VibrationEffect.Composition.PRIMITIVE_TICK
            HapticPrimitive.THUD -> VibrationEffect.Composition.PRIMITIVE_THUD
            HapticPrimitive.SLOW_RISE -> VibrationEffect.Composition.PRIMITIVE_SLOW_RISE
            HapticPrimitive.LOW_TICK ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) VibrationEffect.Composition.PRIMITIVE_LOW_TICK else null
        }
    }

    fun isSupported(p: HapticPrimitive): Boolean {
        val v = vibrator ?: return false
        val id = primitiveId(p) ?: return false
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && v.areAllPrimitivesSupported(id)
    }

    /** 기기가 알려 준 프리미티브 길이(ms). 모르면 null. */
    fun durationMs(p: HapticPrimitive): Int? {
        val v = vibrator ?: return null
        val id = primitiveId(p) ?: return null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return v.getPrimitiveDurations(id).firstOrNull()?.takeIf { it > 0 }
    }

    /** 시스템 '터치 시 진동' 설정 값(읽기만 함). 1 켜짐, 0 꺼짐, -1 알 수 없음. */
    fun systemHapticFeedbackSetting(): Int =
        try {
            Settings.System.getInt(appContext.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, -1)
        } catch (e: SecurityException) {
            -1
        }

    fun capabilitySummary(): String {
        if (!hasVibrator) return "진동 장치 없음"
        val prims =
            HapticPrimitive.entries.joinToString(", ") { p ->
                if (isSupported(p)) "${p.label}(${durationMs(p) ?: "?"}ms)" else "${p.label} 미지원"
            }
        val touch =
            when (systemHapticFeedbackSetting()) {
                1 -> "켜짐"
                0 -> "꺼짐"
                else -> "알 수 없음"
            }
        return "Android ${Build.VERSION.RELEASE}(API ${Build.VERSION.SDK_INT}) · 진폭 조절 " +
            (if (hasAmplitudeControl) "있음" else "없음") + "\n프리미티브: $prims\n시스템 터치 진동 설정: $touch"
    }

    data class PlayResult(val method: String, val callUptimeMs: Long, val note: String = "")

    /**
     * 한 묶음을 지금 재생한다. 묶음 안 시각은 첫 펄스(=지금) 기준 지연으로 바꾼다.
     */
    fun play(group: List<HapticPulse>, settings: HapticSettings): PlayResult {
        val v = vibrator
        val now = SystemClock.uptimeMillis()
        if (v == null || !hasVibrator) return PlayResult("진동 장치 없음 → 생략", now)
        if (group.isEmpty()) return PlayResult("없음", now)
        val usesWave = group.any { it.primitive == null }
        val allPrimsSupported =
            group.filter { it.primitive != null }.all { isSupported(it.primitive!!) }
        val method =
            when {
                settings.mode == HapticMode.FORCE_ONESHOT -> Method.ONESHOT
                settings.mode == HapticMode.FORCE_WAVEFORM -> if (hasAmplitudeControl) Method.WAVEFORM else Method.ONESHOT
                usesWave -> if (hasAmplitudeControl) Method.WAVEFORM else Method.ONESHOT
                allPrimsSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Method.COMPOSITION
                hasAmplitudeControl -> Method.WAVEFORM
                else -> Method.ONESHOT
            }
        var note = ""
        val effect: VibrationEffect =
            when {
                method == Method.COMPOSITION && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val c = VibrationEffect.startComposition()
                    val base = group.first().atMs
                    var prevEnd = base
                    val parts = mutableListOf<String>()
                    var shifted = 0
                    for (p in group) {
                        val prim = p.primitive!!
                        val wanted = (p.atMs - prevEnd).roundToInt()
                        val delay = wanted.coerceIn(0, MAX_PRIMITIVE_DELAY_MS)
                        if (wanted != delay) shifted += 1
                        c.addPrimitive(primitiveId(prim)!!, p.scale.coerceIn(0f, 1f), delay)
                        // delay는 앞 프리미티브가 끝난 뒤부터 센다. 겹치면 뒤로 밀린다.
                        prevEnd = prevEnd + delay + (durationMs(prim) ?: 20)
                        parts += "${prim.label} ${"%.2f".format(p.scale)}@+${(p.atMs - base).roundToInt()}"
                    }
                    note = parts.joinToString(", ") + if (shifted > 0) " · 겹쳐서 밀린 조각 ${shifted}개" else ""
                    c.compose()
                }
                method == Method.WAVEFORM -> {
                    val timings = mutableListOf<Long>()
                    val amps = mutableListOf<Int>()
                    val base = group.first().atMs
                    var cursor = base
                    for (p in group) {
                        val gap = (p.atMs - cursor).roundToInt()
                        if (gap > 0) {
                            timings += gap.toLong()
                            amps += 0
                        }
                        val dur = if (p.primitive == null) p.durationMs else pulseMs(p.event)
                        timings += dur.toLong()
                        amps += (p.scale.coerceIn(0f, 1f) * 255).roundToInt().coerceIn(1, 255)
                        cursor += gap.coerceAtLeast(0) + dur
                    }
                    note = "조각 ${timings.size}개 · 총 ${timings.sum()}ms"
                    VibrationEffect.createWaveform(timings.toLongArray(), amps.toIntArray(), -1)
                }
                else -> {
                    // 진폭 조절이 없으면 기본 세기, 첫 펄스만
                    val p = group.first()
                    val amp =
                        if (hasAmplitudeControl) (p.scale.coerceIn(0f, 1f) * 255).roundToInt().coerceIn(1, 255)
                        else VibrationEffect.DEFAULT_AMPLITUDE
                    note = "첫 펄스(${p.event.label})만 ${pulseMs(p.event)}ms" + if (group.size > 1) " · 나머지 ${group.size - 1}개 생략" else ""
                    VibrationEffect.createOneShot(pulseMs(p.event).toLong(), amp)
                }
            }
        val call = SystemClock.uptimeMillis()
        if (settings.touchUsage && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            v.vibrate(effect)
        }
        val usage =
            when {
                settings.touchUsage && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> "USAGE_TOUCH"
                settings.touchUsage -> "용도 지정 불가(API<33) → 기본"
                else -> "용도 지정 없음"
            }
        return PlayResult("${method.label} · $usage", call, note)
    }

    fun cancel() {
        vibrator?.cancel()
    }

    private fun pulseMs(e: HapticEvent): Int =
        when (e) {
            HapticEvent.CONTACT -> 16
            HapticEvent.PRESS -> 10
            HapticEvent.MAX -> 12
            HapticEvent.SEPARATE -> 8
        }

    private enum class Method(val label: String) {
        COMPOSITION("Composition 프리미티브"),
        WAVEFORM("진폭 파형(createWaveform)"),
        ONESHOT("단발(createOneShot)")
    }

    companion object {
        const val MAX_PRIMITIVE_DELAY_MS = 1000
    }
}
