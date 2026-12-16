package com.postcardmemory.ui.detail

import android.app.Application
import android.content.res.AssetManager
import android.os.Looper
import android.os.SystemClock
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** 실제 날인 장면에서 종이에 닿는 순간(진동·도장 데이터)과 떼는 순간(큰 소인 문양이 보이기 시작)의 시각. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SealStampContactTimingTest {
    private class Times(val contact: Long, val released: Long, val finished: Long)

    private fun run(type: SealType?, fromDrag: Boolean): Times {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        val activity = controller.get()
        var start = -1L
        val contacts = mutableListOf<Long>()
        val releases = mutableListOf<Long>()
        val finishes = mutableListOf<Long>()
        val shown = mutableStateOf(true)
        fun now() = SystemClock.uptimeMillis()
        try {
            val build = File(if (File("src/main").exists()) "build" else "app/build")
            val linked = File(build, "intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_")
            assertTrue("현재 빌드의 리소스 패키지 필요", linked.isFile)
            AssetManager::class.java.getDeclaredMethod("addAssetPath", String::class.java).invoke(activity.assets, linked.absolutePath)
            activity.setContent {
                if (shown.value) {
                    LaunchedEffect(Unit) { withFrameNanos { start = now() } }
                    SealStampHandOverlay(
                        target = Offset(180f, 260f),
                        onContact = { contacts += now() },
                        onFinished = { finishes += now(); shown.value = false },
                        stampType = type,
                        sealSide = 90.dp,
                        fromDrag = fromDrag,
                        onReleased = { releases += now() }
                    )
                }
            }
            val root = activity.findViewById<View>(android.R.id.content)
            // 누른 채 머무는 delay만 실제 시계로 흐르므로, 끝날 때까지 실제 시간도 함께 보낸다
            val giveUp = System.nanoTime() + 10_000_000_000L
            while (finishes.isEmpty() && System.nanoTime() < giveUp) {
                if (contacts.isNotEmpty() && releases.isEmpty()) Thread.sleep(1)
                Snapshot.sendApplyNotifications()
                root.measure(View.MeasureSpec.makeMeasureSpec(384, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(750, View.MeasureSpec.EXACTLY))
                root.layout(0, 0, 384, 750)
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
            }
            assertEquals("접촉(진동·데이터)은 한 번", 1, contacts.size)
            assertEquals("떼기는 한 번", 1, releases.size)
            assertEquals("끝도 한 번", 1, finishes.size)
            return Times(contacts[0] - start, releases[0] - start, finishes[0] - start)
        } finally {
            controller.pause().stop().destroy()
            // 남은 프레임을 비워 다음 테스트의 화면 갱신이 멈추지 않게 한다
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
        }
    }

    @Test
    fun contactComesWhenTheStampReachesThePaperAndTheMarkIsRevealedAfterLifting() {
        for (type in SealType.entries) for (fromDrag in listOf(true, false)) {
            val t = run(type, fromDrag)
            // 끌어 놓기: 내려오는 160ms(큰 소인은 바로 접촉, 미니는 163일차 확정 박자대로 300ms 더). 버튼: 올라오는 300ms.
            val arrival = if (!fromDrag) 300L else if (type.isMiniStamp) 460L else 160L
            assertTrue("$type drag=$fromDrag 접촉 ${t.contact}ms", t.contact in arrival..arrival + FRAMES_MS)
            assertTrue("$type 문양은 누름이 끝난 뒤에 드러난다", t.released > t.contact && t.finished > t.released)
        }
    }

    private companion object {
        /** 장면이 뜨는 첫 프레임과 단계 사이에서 프레임 경계로 밀리는 여유. */
        const val FRAMES_MS = 64L
    }
}
