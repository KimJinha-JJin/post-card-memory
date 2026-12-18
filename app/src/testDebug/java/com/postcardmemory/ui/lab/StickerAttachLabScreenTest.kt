package com.postcardmemory.ui.lab

import android.app.Application
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.postcardmemory.ui.detail.stickerpaper.StickerAttachBend
import com.postcardmemory.ui.detail.stickerpaper.StickerAttachGeometry
import com.postcardmemory.ui.detail.stickerpaper.StickerAttachSession
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelGeometry
import java.io.File
import java.time.Duration
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowChoreographer

/**
 * 166일차 부착 실험 화면을 JVM에서 실제 Android 그리기·터치 이벤트로 돌린다. 실기기의 손맛·프레임은 확인하지 못한다.
 * 눈으로 볼 장면은 build/reports/sticker-attach-day166/에 남긴다(검토용, 커밋 대상 아님).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class StickerAttachLabScreenTest {
    private val module = if (File("src/main").exists()) File(".") else File("app")
    private val out = File(module, "build/reports/sticker-attach-day166").apply { mkdirs() }
    private val w = 390
    private val h = 844

    private fun withLabResources(activity: ComponentActivity) = activity.apply {
        val linked = File(module, "build/intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_")
        assertTrue("현재 빌드의 리소스 패키지 필요", linked.isFile)
        AssetManager::class.java.getDeclaredMethod("addAssetPath", String::class.java).invoke(assets, linked.absolutePath)
    }

    private fun Bitmap.save(name: String) =
        File(out, "$name.png").outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun Bitmap.all() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    private fun StickerAttachArt.scene(width: Int, contact: Double, hover: Double = 0.0): Bitmap =
        Bitmap.createBitmap(width, width * 282 / 280, Bitmap.Config.ARGB_8888)
            .also { draw(Canvas(it), width.toFloat(), contact, hover) }

    private fun withArt(block: (StickerAttachArt) -> Unit) {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            block(StickerAttachArt.load(withLabResources(controller.get()).resources))
        } finally {
            controller.pause().stop().destroy()
        }
    }

    /** 붙은 자리는 다 붙은 뒤의 화소와 처음부터 같아야 한다 — 밀림·떨림·색 변화가 모두 여기서 걸린다. */
    @Test
    fun attachedPartIsAlreadyInItsFinalPlace() = withArt { art ->
        val width = 1120
        val done = art.scene(width, 1.0).all()
        for (step in 3..40) {
            val contact = step / 40.0
            val now = art.scene(width, contact).all()
            var compared = 0
            for (py in 240 until 800 step 2) for (px in 240 until 800 step 2) {
                val x = (px + .5) / 4 - StickerAttachArt.CENTER_X
                val y = (py + .5) / 4 - StickerAttachArt.CENTER_Y
                val root = StickerAttachGeometry.root(contact, StickerPeelGeometry.acrossPeel(x, y))
                if (StickerPeelGeometry.alongPeel(x, y) > root - 1) continue
                if (!art.surface.contains(x, y)) continue
                if (listOf(-1.0, 1.0).any { d -> !art.surface.contains(x + d, y) || !art.surface.contains(x, y + d) }) continue
                assertEquals("contact=$contact ($px,$py)", done[py * width + px], now[py * width + px])
                compared++
            }
            if (contact >= .5) assertTrue("contact=$contact 비교한 화소 $compared", compared > 5000)
        }
    }

    /** 마지막 프레임에서 평평한 그림으로 바뀔 때 튀지 않는다. */
    @Test
    fun lastFrameFlowsIntoTheFlatSticker() = withArt { art ->
        val a = art.scene(560, .985).all()
        val b = art.scene(560, 1.0).all()
        val jump = a.indices.maxOf { i -> listOf(0, 8, 16).maxOf { abs((a[i] shr it and 255) - (b[i] shr it and 255)) } }
        assertTrue("가장 큰 화소 차 $jump", jump <= 24)
    }

    @Test
    fun writesScenesForReview() = withArt { art ->
        art.scene(960, 0.0, 1.0).save("scene-0-hover")
        art.scene(960, 0.0, .4).save("scene-1-landing")
        for (c in listOf(12, 30, 50, 70, 85, 94, 100)) art.scene(960, c / 100.0).save("scene-contact-%03d".format(c))
        // 한 프레임 계산 시간(개발 PC JVM 참고값 — 휴대폰 프레임이 아니다)
        fun run(i: Int) = art.surface.fold(StickerAttachBend(i % 200 / 200.0, 0.0))
        repeat(1000) { run(it) }
        val times = (0 until 200).map { val t = System.nanoTime(); run(it); (System.nanoTime() - t) / 1e6 }.sorted()
        File(out, "fold-ms.txt").writeText("median=${times[100]} p95=${times[190]} max=${times.last()}\n")
    }

    @Test
    fun touchAttachesPausesResumesCompletesAndResets() {
        RuntimeEnvironment.setQualifiers("w${w}dp-h${h}dp-mdpi")
        val previousDelay = ShadowChoreographer.getFrameDelay()
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        try {
            val activity = withLabResources(controller.get())
            var peelOpened = 0
            val session = StickerAttachSession()
            activity.setContent { StickerAttachLabScreen(session, onOpenPeel = { peelOpened++ }) }
            val root = activity.findViewById<View>(android.R.id.content)
            fun step(ms: Long) {
                repeat((ms / 16).toInt().coerceAtLeast(1)) {
                    Snapshot.sendApplyNotifications()
                    root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                    root.layout(0, 0, w, h)
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
                }
            }
            fun owner(view: View): RootForTest? = view as? RootForTest
                ?: (view as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { owner(g.getChildAt(it)) } }
            fun nodes(): List<SemanticsNode> {
                fun all(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::all)
                return all(owner(root)!!.semanticsOwner.unmergedRootSemanticsNode)
            }
            fun node(text: String) = nodes().firstOrNull { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true }
            fun click(text: String) {
                var n = node(text)
                while (n != null && n.config.getOrNull(SemanticsActions.OnClick) == null) n = n.parent
                n!!.config[SemanticsActions.OnClick].action!!.invoke()
            }
            step(64)
            fun stageBounds() = nodes().first { it.config.getOrNull(SemanticsProperties.ContentDescription)?.isNotEmpty() == true }.boundsInRoot
            assertEquals(320f, stageBounds().width, 1f)
            // 붉은 끝 쪽으로 d만큼 쓸어간 자리의 화면 좌표(누르는 자리: 잎 -20, -35)
            fun at(d: Double): FloatArray {
                val stage = stageBounds()
                val unit = stage.width / 280f
                return floatArrayOf(
                    stage.left + ((128 - 20 + d * StickerPeelGeometry.COS) * unit).toFloat(),
                    stage.top + ((132 - 35 + d * StickerPeelGeometry.SIN) * unit).toFloat()
                )
            }
            var down = 0L
            fun touch(action: Int, d: Double) {
                val now = SystemClock.uptimeMillis()
                if (action == MotionEvent.ACTION_DOWN) down = now
                val (x, y) = at(d)
                root.dispatchTouchEvent(MotionEvent.obtain(down, now, action, x, y, 0))
            }
            fun shot(name: String) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }.save(name)
            assertEquals(1.0, session.hover, 0.0)
            shot("screen-1-hover")

            // 엽서 빈자리는 눌러도 아무 일 없다
            touch(MotionEvent.ACTION_DOWN, -80.0); touch(MotionEvent.ACTION_UP, -80.0); step(64)
            assertEquals(1.0, session.hover, 0.0)

            touch(MotionEvent.ACTION_DOWN, 0.0); step(600)
            assertEquals("누르면 잎 끝이 닿는다", 0.0, session.hover, 0.0)
            assertEquals(.12, session.contact, 1e-9)
            assertTrue(node("붙이고 있어") != null)
            shot("screen-2-touch")
            touch(MotionEvent.ACTION_MOVE, 50.0); step(600)
            val half = .12 + 50 / StickerAttachGeometry.TRAVEL
            assertEquals(half, session.contact, 2e-2)
            shot("screen-3-partial")
            val stuck = session.contact
            touch(MotionEvent.ACTION_MOVE, 10.0); step(300)
            assertEquals("되밀어도 떨어지지 않는다", stuck, session.contact, 0.0)
            touch(MotionEvent.ACTION_UP, 10.0); step(300)
            assertEquals("손을 놓아도 그대로", stuck, session.contact, 0.0)
            assertTrue(node("여기까지 붙었어. 이어서 쓸어 봐") != null)

            // 이어 붙이다가 시스템이 터치를 거둠, 화면 이탈
            touch(MotionEvent.ACTION_DOWN, 20.0); touch(MotionEvent.ACTION_MOVE, 30.0); step(300)
            assertTrue(session.contact > stuck)
            touch(MotionEvent.ACTION_CANCEL, 30.0); step(64)
            assertFalse(session.held || session.moving)
            touch(MotionEvent.ACTION_DOWN, 20.0); step(32)
            controller.pause()
            assertFalse(session.held)
            controller.resume(); step(64)
            touch(MotionEvent.ACTION_UP, 20.0); step(32)
            assertFalse(session.complete)

            // 화면 밖까지 빠르게 쓸고 놓아도 완전 부착 한 번
            touch(MotionEvent.ACTION_DOWN, 0.0); touch(MotionEvent.ACTION_MOVE, 500.0); touch(MotionEvent.ACTION_UP, 500.0); step(1000)
            assertTrue(session.complete)
            assertTrue(node("다 붙었어") != null)
            shot("screen-4-attached")
            touch(MotionEvent.ACTION_DOWN, 0.0); step(32); touch(MotionEvent.ACTION_UP, 0.0); step(200)
            assertEquals(1, session.completions)

            repeat(5) { click("초기화") }
            step(64)
            assertEquals(0.0, session.contact, 0.0)
            assertEquals(1.0, session.hover, 0.0)
            assertTrue(node("스티커가 떠 있어") != null)
            click("확대"); step(64)
            assertEquals(366f, stageBounds().width, 1f)
            touch(MotionEvent.ACTION_DOWN, 0.0); step(600)
            assertEquals("확대해도 같은 자리가 눌린다", .12, session.contact, 1e-9)
            touch(MotionEvent.ACTION_MOVE, 50.0); step(600)
            assertEquals("확대해도 쓴 만큼 붙는다", half, session.contact, 2e-2)
            click("떼기 화면")
            assertEquals(1, peelOpened)
        } finally {
            controller.pause().stop().destroy()
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
            ShadowChoreographer.setFrameDelay(previousDelay)
        }
    }
}
