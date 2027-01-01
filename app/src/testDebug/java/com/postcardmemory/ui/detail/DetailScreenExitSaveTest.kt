package com.postcardmemory.ui.detail

import android.app.Application
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import com.postcardmemory.utils.PostcardDraftStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 172일차 화면 이탈 순서: 실제 DetailScreen의 뒤로가기 두 길(시스템·상단 버튼)이 "저장 대기 → 화면 닫기" 순서를
 * 지키는지 확인한다. 어떤 저장을 기다리는지는 PendingSaveViewModelTest가 맡는다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DetailScreenExitSaveTest : DetailScreenIntegrationHarness() {

    private fun leavesOnlyAfterTheSave(goBack: () -> Unit) {
        val gate = CountDownLatch(1)
        val entered = CountDownLatch(1)
        onDao = {
            if (it == "updatePostcardBackMessage") {
                entered.countDown()
                check(gate.await(20, TimeUnit.SECONDS)) { "붙잡은 저장이 풀리지 않음" }
            }
        }
        screen(80) {
            try {
                vm.updateBackMessage("나가기 직전에 쓴 글")
                await("저장 시작") { entered.count == 0L }
                val pressedAt = System.nanoTime()
                goBack()
                // 이탈 대기 상한 2초는 실제 시계로 흐른다. 여기서 화면을 그리면 그리는 시간만으로 상한을 넘길 수 있어
                // (Windows 실측 약 2.5초) 예약된 일만 돌린다. 기다리지 않는 구현이면 이 안에서 닫힌다.
                repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16)) }
                val elapsed = (System.nanoTime() - pressedAt) / 1_000_000
                assertEquals("저장이 끝나기 전에 닫히면 안 된다(누른 뒤 ${elapsed}ms)", 0, navigatedBack)
                gate.countDown()
                await("저장 뒤 닫기") { navigatedBack == 1 }
            } finally {
                gate.countDown()
            }
        }
    }

    @Test
    fun systemBack_closesOnlyAfterThePendingSave() =
        leavesOnlyAfterTheSave { controller.get().onBackPressedDispatcher.onBackPressed() }

    @Test
    fun backButton_closesOnlyAfterThePendingSave() = leavesOnlyAfterTheSave { press("뒤로") }

    /** 저장을 기다리는 동안과 닫힌 직후에 뒤로를 더 눌러도 한 번만 닫는다. 두 번 닫으면 갤러리까지 닫혀 빈 화면이 된다. */
    @Test
    fun repeatedBack_closesOnlyOnce() {
        val gate = CountDownLatch(1)
        val entered = CountDownLatch(1)
        onDao = {
            if (it == "updatePostcardBackMessage") {
                entered.countDown()
                check(gate.await(20, TimeUnit.SECONDS)) { "붙잡은 저장이 풀리지 않음" }
            }
        }
        screen(84) {
            val systemBack = { controller.get().onBackPressedDispatcher.onBackPressed() }
            try {
                vm.updateBackMessage("나가기 직전에 쓴 글")
                await("저장 시작") { entered.count == 0L }
                press("뒤로"); systemBack(); press("뒤로")
                gate.countDown()
                await("저장 뒤 닫기") { navigatedBack > 0 }
                press("뒤로"); systemBack()
                repeat(6) { tick() }
                assertEquals(1, navigatedBack)
            } finally {
                gate.countDown()
            }
        }
    }

    @Test
    fun goingToBackground_savesThePendingDraft() = screen(82) {
        val draft = PostcardDraftStorage.draftFile(files, 77)
        // 시스템 뒤로가기와 달리 화면이 닫히지 않으므로 ON_STOP이 직접 저장해야 한다.
        vm.setTextStickers(listOf(TextStickerItem(id = "t", text = "글", offset = Offset(1f, 2f))))
        assertFalse(draft.exists())
        controller.pause().stop()
        val deadline = System.nanoTime() + 20_000_000_000L
        while (vm.draftSaveStatus.value !is DraftSaveStatus.Saved) {
            check(System.nanoTime() < deadline) { "초안 저장 안 됨: ${vm.draftSaveStatus.value}" }
            // 시계를 멈춘 채 이미 예약된 일만 돌린다 — 900ms 자동저장이 대신 해 주면 이 시험의 뜻이 없다.
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(2)
        }
        assertEquals(listOf("t"), PostcardDraftStorage.loadDraft(files, 77)!!.textStickers.map { it.id })
        assertEquals(0, navigatedBack)
        controller.restart().start().resume()
    }
}
