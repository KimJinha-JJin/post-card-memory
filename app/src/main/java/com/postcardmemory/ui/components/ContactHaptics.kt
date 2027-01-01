package com.postcardmemory.ui.components

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator

/**
 * 접촉 순간의 "톡" 한 번. 편지지·사진 스티커·도장·갤러리·방문 달력·인트로가 함께 쓴다.
 * 시간·세기 값과 울리는 시점은 각 화면이 그대로 갖고, 여기서는 내보내기만 한다.
 *
 * 68일차 실기기 QA에서 `LocalHapticFeedback.performHapticFeedback()`이 느껴지지 않아
 * [Vibrator]를 직접 쓴다. 미니 도장 인주통은 시스템 터치 진동 설정을 따르는 별도 방식이라 쓰지 않는다.
 */
internal fun vibrateOnce(context: Context, durationMillis: Long, amplitude: Int) {
    val vibrator = context.getSystemService(Vibrator::class.java) ?: return
    if (!vibrator.hasVibrator()) return
    vibrator.vibrate(VibrationEffect.createOneShot(durationMillis, amplitude))
}
