package com.postcardmemory.ui.detail.inkpad

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import kotlin.math.roundToInt

/*
 * 162일차 인주 묻히기 햅틱 — 실기기 QA 확정: 단발 두 번.
 *   인면이 인주에 처음 닿을 때 16ms · 세기 0.70
 *   인주에서 떨어질 때       8ms · 세기 0.25
 * 압착 중·최대 깊이 유지 중에는 울리지 않는다. 엽서에 찍을 때의 28ms 햅틱(SealStampInteraction)과는
 * 다른 동작이며 그쪽은 건드리지 않는다.
 *
 * 시스템 "터치 시 진동" 설정을 따른다: Android 13+는 TOUCH 용도로 보내 시스템이 거르고(세기 보정 포함),
 * 그 아래 버전은 설정을 직접 읽어 꺼져 있으면 울리지 않는다.
 * 진폭 조절이 없는 기기는 접촉만 기본 세기로 울리고, 약해야 하는 분리는 생략한다(분리가 접촉보다 세지지 않게).
 * 진동은 화면 프레임에서 그 순간에만 바로 호출하고 미리 예약하지 않으므로, 화면이 닫힌 뒤 늦게 울릴 것이 없다.
 */

data class InkpadPulse(val durationMs: Long, val amplitude: Int)

/** 실험실과 같은 변환: 정규화 세기 × 255 반올림. */
fun inkpadPulseFor(cue: InkBenchCue, hasAmplitudeControl: Boolean): InkpadPulse? =
    when (cue) {
        InkBenchCue.CONTACT ->
            InkpadPulse(
                CONTACT_MS,
                if (hasAmplitudeControl) (CONTACT_LEVEL * 255f).roundToInt() else VibrationEffect.DEFAULT_AMPLITUDE
            )
        InkBenchCue.SEPARATE ->
            if (hasAmplitudeControl) InkpadPulse(SEPARATE_MS, (SEPARATE_LEVEL * 255f).roundToInt()) else null
    }

const val CONTACT_MS = 16L
const val CONTACT_LEVEL = 0.70f
const val SEPARATE_MS = 8L
const val SEPARATE_LEVEL = 0.25f

class MiniStampInkHaptics(private val context: Context) {
    private val vibrator: Vibrator? = context.getSystemService(Vibrator::class.java)

    fun play(cue: InkBenchCue) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val pulse = inkpadPulseFor(cue, v.hasAmplitudeControl()) ?: return
        val effect = VibrationEffect.createOneShot(pulse.durationMs, pulse.amplitude)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                if (!touchFeedbackEnabled()) return
                v.vibrate(
                    effect,
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build()
                )
            }
        }
    }

    private fun touchFeedbackEnabled(): Boolean =
        runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
        }.getOrDefault(true)
}
