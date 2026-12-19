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
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelGeometry
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelSession
import java.io.File
import java.time.Duration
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
 * 165일차 박리 실험 화면을 JVM에서 실제 Android 그리기·터치 이벤트로 돌린다. 실기기의 손맛·프레임은 확인하지 못한다.
 * 목업과 견줄 장면은 build/reports/sticker-peel-day165/에 남긴다(검토용, 커밋 대상 아님).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class StickerPeelLabScreenTest {
    private val module = if (File("src/main").exists()) File(".") else File("app")
    private val out = File(module, "build/reports/sticker-peel-day165").apply { mkdirs() }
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

    private fun StickerPeelArt.scene(width: Int, progress: Double, lean: Double): Bitmap =
        Bitmap.createBitmap(width, width * 282 / 280, Bitmap.Config.ARGB_8888)
            .also { draw(Canvas(it), width.toFloat(), progress, lean) }

    @Test
    fun attachedPartNeverMovesWhilePeeling() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            val art = StickerPeelArt.load(withLabResources(controller.get()).resources)
            val width = 1120
            val rest = art.scene(width, 0.0, 0.0).all()
            for (step in 1..40) for (lean in listOf(-5.0, 0.0, 5.0)) {
                val p = step / 40.0
                val now = art.scene(width, p, lean).all()
                val surface = art.surface
                var compared = 0
                for (py in 180 until 660 step 2) for (px in 560 until width step 2) {
                    val x = (px + .5) / 4 - StickerPeelGeometry.CENTER_X
                    val y = (py + .5) / 4 - StickerPeelGeometry.CENTER_Y
                    val u = StickerPeelGeometry.alongPeel(x, y)
                    val v = StickerPeelGeometry.acrossPeel(x, y)
                    if (u > StickerPeelGeometry.boundary(p, v, lean) - 1) continue
                    // 반칼 테두리 한 겹은 아래 이형지 색이 비치므로 안쪽만 본다
                    if (listOf(-1.0, 1.0).any { d -> !surface.contains(x + d, y) || !surface.contains(x, y + d) }) continue
                    // 말려 되돌아온 종이가 위를 덮은 자리는 제외
                    val row = ((v + 80) * 4).toInt()
                    val col = ((u + 80) * 4).toInt()
                    if ((-2..2).any { r -> (-2..2).any { c -> surface.face[(row + r) * surface.size + col + c] != 0 } }) continue
                    assertEquals("p=$p lean=$lean ($px,$py)", rest[py * width + px], now[py * width + px])
                    compared++
                }
                if (p <= .5) assertTrue("p=$p 비교한 화소 $compared", compared > 1000)
            }
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun releasePaperCoversTheWholeCutWithoutASeam() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            val resources = withLabResources(controller.get()).resources
            fun image(id: Int) = android.graphics.BitmapFactory.decodeResource(
                resources, id, android.graphics.BitmapFactory.Options().apply { inScaled = false }
            )
            val sheet = image(com.postcardmemory.R.drawable.sticker_lab_sheet)
            val liner = image(com.postcardmemory.R.drawable.sticker_lab_liner)
            assertEquals(1120, sheet.width)
            assertEquals(1128, sheet.height)
            assertEquals(116 * 4, liner.width)
            // 이형지 조각의 가장자리는 배경 용지와 같은 그림이어야 한다 — 윤곽이 잘리면 여기서 갈린다
            val left = (201 - 58) * 4
            val top = (103 - 58) * 4
            val end = liner.width - 1
            for (i in 0..end) for ((x, y) in listOf(i to 0, i to end, 0 to i, end to i)) {
                assertEquals("($x,$y)", sheet.getPixel(left + x, top + y), liner.getPixel(x, y))
            }
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun writesScenesForMockupComparison() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            val art = StickerPeelArt.load(withLabResources(controller.get()).resources)
            for ((p, lean) in listOf(0.0 to 0, .055 to 0, .2 to 2, .35 to 0, .5 to -5, .5 to 5, .7 to 0, .9 to 3, .97 to 0, 1.0 to 0)) {
                val name = "${if (p == 0.0 || p == 1.0) p.toInt().toString() else p.toString()}_$lean"
                art.scene(560, p, lean.toDouble()).save("scene560_$name")
                art.scene(960, p, lean.toDouble()).save("scene960_$name")
            }
            // 떼는 동안 한 프레임 계산 시간(개발 PC JVM 참고값 — 휴대폰 프레임이 아니다)
            repeat(1000) { art.surface.fold(it % 200 / 200.0, 0.0) }
            val times = (1..200).map { val t = System.nanoTime(); art.surface.fold(it / 200.0, 3.0); (System.nanoTime() - t) / 1e6 }.sorted()
            File(out, "fold-ms.txt").writeText("median=${times[100]} p95=${times[190]} max=${times.last()}\n")
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun touchPeelsCancelsCompletesAndResets() {
        RuntimeEnvironment.setQualifiers("w${w}dp-h${h}dp-mdpi")
        val previousDelay = ShadowChoreographer.getFrameDelay()
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        try {
            val activity = withLabResources(controller.get())
            val session = StickerPeelSession()
            activity.setContent { StickerPeelLabScreen(session) }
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
            // 떼는 방향으로 d만큼 당긴 자리의 화면 좌표(잡는 자리: 붉은 끝 25, 35)
            fun at(d: Double): FloatArray {
                val stage = stageBounds()
                val unit = stage.width / 280f
                return floatArrayOf(
                    stage.left + ((201 + 25 - d * StickerPeelGeometry.COS) * unit).toFloat(),
                    stage.top + ((103 + 35 - d * StickerPeelGeometry.SIN) * unit).toFloat()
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
            shot("screen-1-start")

            // 잎 쪽은 잡히지 않는다
            touch(MotionEvent.ACTION_DOWN, 70.0); touch(MotionEvent.ACTION_UP, 70.0); step(32)
            assertFalse(session.held)

            touch(MotionEvent.ACTION_DOWN, 0.0); step(200)
            assertEquals(.055, session.progress, 1e-6)
            assertTrue(node("당기고 있어") != null)
            shot("screen-2-edge")
            touch(MotionEvent.ACTION_MOVE, 59.0); step(300)
            assertEquals(.555, session.progress, 2e-3)
            shot("screen-3-partial")
            touch(MotionEvent.ACTION_MOVE, 20.0); step(300)
            assertEquals("되밀면 줄어든다", .055 + 20 / 118.0, session.progress, 2e-3)
            // 시스템이 터치를 거둠
            touch(MotionEvent.ACTION_CANCEL, 20.0); step(400)
            assertFalse(session.held)
            assertEquals(0.0, session.progress, 0.0)
            assertTrue(node("가장자리를 잡아 봐") != null)

            // 화면 이탈(일시정지)
            touch(MotionEvent.ACTION_DOWN, 0.0); touch(MotionEvent.ACTION_MOVE, 59.0); step(200)
            assertTrue(session.held)
            controller.pause()
            assertFalse(session.held)
            controller.resume(); step(400)
            assertEquals(0.0, session.progress, 0.0)
            touch(MotionEvent.ACTION_UP, 59.0); step(32)

            // 화면 밖까지 빠르게 끌고 놓아도 완전 박리 한 번
            touch(MotionEvent.ACTION_DOWN, 0.0); touch(MotionEvent.ACTION_MOVE, 500.0); touch(MotionEvent.ACTION_UP, 500.0); step(500)
            assertTrue(session.complete)
            assertTrue(node("한 장을 다 떼었어") != null)
            shot("screen-4-detached")
            touch(MotionEvent.ACTION_DOWN, 0.0); step(32); touch(MotionEvent.ACTION_UP, 0.0); step(200)
            assertEquals(1, session.completions)
            assertEquals(1.0, session.progress, 0.0)

            repeat(5) { click("초기화") }
            step(64)
            assertEquals(0.0, session.progress, 0.0)
            assertTrue(node("가장자리를 잡아 봐") != null)
            click("확대"); step(64)
            assertEquals(366f, stageBounds().width, 1f)
            shot("screen-5-zoom")
            touch(MotionEvent.ACTION_DOWN, 0.0); step(64)
            assertTrue("확대해도 같은 자리가 잡힌다", session.held)
        } finally {
            controller.pause().stop().destroy()
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
            ShadowChoreographer.setFrameDelay(previousDelay)
        }
    }
}
