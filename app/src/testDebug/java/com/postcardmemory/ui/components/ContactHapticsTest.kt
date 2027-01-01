package com.postcardmemory.ui.components

import android.app.Application
import android.content.Context
import android.os.Vibrator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowVibrator

/**
 * 179일차: 여섯 화면의 접촉 진동이 실제로 내보내는 시간·세기를 가짜 진동기로 확인한다.
 * 손끝 느낌과 울리는 시점은 여기서 보장하지 않는다(시점은 각 화면 시험, 느낌은 실기기 QA).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class ContactHapticsTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val vibrator get() = shadowOf(context.getSystemService(Vibrator::class.java))

    @Before fun reset() {
        ShadowVibrator.reset()
        vibrator.setHasVibrator(true)
    }

    private fun segments(): List<*> = ShadowVibrator::class.java.getDeclaredField("vibrationEffectSegments")
        .apply { isAccessible = true }.get(null) as List<*>

    private fun read(step: Any, getter: String): Any? = step.javaClass.getMethod(getter).invoke(step)

    private fun file(name: String) = Class.forName("com.postcardmemory.ui.$name")
    private fun call(file: String, function: String, vararg extra: Any) {
        file(file).declaredMethods.single { it.name == function }.apply { isAccessible = true }.invoke(null, context, *extra)
    }
    private fun constant(name: String): Any =
        file("gallery.GalleryScreenKt").getDeclaredField(name).apply { isAccessible = true }.get(null)!!

    private val haptics: List<Triple<String, Pair<Long, Int>, () -> Unit>> = listOf(
        Triple("편지지 탭", 10L to 90) { call("detail.LetterPaperStackKt", "vibrateLetterTap") },
        Triple("사진 스티커 붙이기", 14L to 120) { call("detail.PhotoStickerPlaceInteractionKt", "vibratePhotoStickerContact") },
        Triple("도장 찍기", 28L to 200) { call("detail.SealStampInteractionKt", "vibrateSealStampContact") },
        Triple("달력 오늘로", 14L to 120) { call("gallery.VisitCalendarDrawerKt", "vibrateVisitCalendarTodayReturn") },
        Triple("인트로 소인", 24L to 175) { call("intro.AppIntroScreenKt", "vibrateIntroPostmark") },
        Triple("갤러리 손잡이", 10L to 90) { gallery("GalleryFabHapticAnchorTap") },
        Triple("갤러리 기능 선택", 22L to 160) { gallery("GalleryFabHapticConfirm") },
        Triple("갤러리 흔들기", 18L to 120) { gallery("GalleryShakeHaptic") }
    )
    private fun gallery(prefix: String) =
        call("gallery.GalleryScreenKt", "vibrateGalleryFab", constant(prefix + "DurationMs"), constant(prefix + "Amplitude"))

    @Test fun everyScreen_sendsItsOwnDurationAndStrengthOnce() {
        haptics.forEach { (name, expected, fire) ->
            reset()
            fire()
            val step = segments().single()!!
            assertEquals("$name 시간", expected.first, read(step, "getDuration"))
            assertEquals("$name 세기", expected.second / 255f, read(step, "getAmplitude") as Float, 0.0001f)
            assertNull("$name 용도 속성을 새로 붙이지 않음", vibrator.audioAttributesFromLastVibration)
        }
    }

    @Test fun withoutVibrator_nothingIsSentAndNothingCrashes() {
        haptics.forEach { (name, _, fire) ->
            reset()
            vibrator.setHasVibrator(false)
            fire()
            assertFalse(name, vibrator.isVibrating)
            assertTrue(name, segments().isEmpty())
        }
    }
}
