package com.postcardmemory.ui.lab

import com.postcardmemory.ui.detail.inkpad.*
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.io.File
import java.time.Duration

/**
 * 162일차 실험실 화면이 JVM(Robolectric)에서 실제로 그려지고, 도장을 고르면 이동 → 누르기 →
 * 찍을 준비까지 진행되며 그 사이 햅틱 호출 기록이 남는지 확인한다. 실기기 감각·실제 진동은 확인하지 못한다.
 * 단계별 화면은 build/reports/stamp-lab-day162/에 남긴다(검토용, 커밋 대상 아님).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class StampFeelLabScreenTest {
    private val w = 390
    private val h = 844

    private fun owner(view: View): RootForTest? =
        view as? RootForTest ?: (view as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { owner(g.getChildAt(it)) } }

    private fun nodes(root: View): List<SemanticsNode> {
        fun all(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::all)
        return all(owner(root)!!.semanticsOwner.unmergedRootSemanticsNode)
    }

    private fun textNode(root: View, prefix: String) =
        nodes(root).firstOrNull { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text.startsWith(prefix) } == true }

    private fun allText(root: View): String =
        nodes(root).flatMap { n -> n.config.getOrNull(SemanticsProperties.Text)?.map { it.text } ?: emptyList() }.joinToString("\n")

    private fun click(node: SemanticsNode?) {
        var c = node
        while (c != null && c.config.getOrNull(SemanticsActions.OnClick) == null) c = c.parent
        c!!.config[SemanticsActions.OnClick].action!!.invoke()
    }

    @Test
    fun labRendersAndRunsOnePressWithHapticLog() {
        RuntimeEnvironment.setQualifiers("w${w}dp-h${h}dp-mdpi")
        // 실험실은 움직이는 동안 매 프레임을 요청한다 — 프레임 간격을 기기처럼 16ms로 둔다
        val previousDelay = ShadowChoreographer.getFrameDelay()
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        try {
            val activity = controller.get()
            val linked = File(
                if (File("src/main").exists()) "build" else "app/build",
                "intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_"
            )
            assertTrue("현재 빌드의 리소스 패키지 필요", linked.isFile)
            AssetManager::class.java.getDeclaredMethod("addAssetPath", String::class.java).invoke(activity.assets, linked.absolutePath)
            activity.setContent { StampFeelLabScreen(StampFeelHaptics(activity)) }
            val root = activity.findViewById<View>(android.R.id.content)
            fun step(ms: Long) {
                var left = ms
                while (left > 0) {
                    val d = minOf(left, 16L)
                    Snapshot.sendApplyNotifications()
                    root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                    root.layout(0, 0, w, h)
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(d))
                    left -= d
                }
            }
            val out = File(if (File("src/main").exists()) "build" else "app/build", "reports/stamp-lab-day162").apply { mkdirs() }
            fun save(name: String) {
                val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(b))
                File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            fun tap(x: Float, y: Float) {
                val t = SystemClock.uptimeMillis()
                root.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
                root.dispatchTouchEvent(MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, x, y, 0))
            }
            step(200)
            save("01-bench")
            assertNotNull(textNode(root, "작업대"))

            // 두 번째 도장(하트) 몸통 가운데를 누른다 — 무대 높이 72mm×2dp+24
            val stage = StageLayout(w.toFloat(), 72f * 2f + 24f, 2f, false)
            val p = STAMP_BENCH_POS[1]
            val c = stage.project(p[0], 12f, p[1])
            tap(c.x, c.y)
            var guard = 0
            while (textNode(root, "찍을 준비") == null && guard < 400) {
                step(16)
                guard++
            }
            assertNotNull("이동 → 누르기 → 찍을 준비까지 가야 해", textNode(root, "찍을 준비"))

            // 단계별 무대 그림: 시뮬레이터 프레임 시각이 실제 대기와 맞지 않아, 같은 그리기 함수를 정한 시각으로 직접 부른다
            val res = activity.resources
            fun img(id: Int) = android.graphics.BitmapFactory.decodeResource(res, id, android.graphics.BitmapFactory.Options().apply { inScaled = false }).asImageBitmap()
            val fBody = img(com.postcardmemory.R.drawable.stamp_lab_f_body)
            val pad = img(com.postcardmemory.R.drawable.stamp_lab_p1_body)
            val cache = InkLayerCache(img(com.postcardmemory.R.drawable.stamp_lab_p1_ink_shade), img(com.postcardmemory.R.drawable.stamp_lab_p1_ink_gloss))
            val pats = listOf(com.postcardmemory.R.drawable.seal_dog_paw, com.postcardmemory.R.drawable.seal_heart, com.postcardmemory.R.drawable.seal_star).map { img(it) }
            fun stageShot(name: String, ink: Long, scaleDpPerMm: Float, big: Boolean, setup: (StampBenchSession) -> Float) {
                val sw = 390 * 3
                val sh = ((if (big) 66f else 72f) * scaleDpPerMm + 24f).toInt() * 3
                val sess = StampBenchSession(3)
                sess.setInk(ink)
                val now = setup(sess)
                val bmp = ImageBitmap(sw, sh)
                CanvasDrawScope().draw(Density(3f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(bmp), Size(sw.toFloat(), sh.toFloat())) {
                    drawStage(StageLayout(sw.toFloat(), sh.toFloat(), scaleDpPerMm * 3f, big), sess, now, fBody, pad, cache.get(sess.inkArgb, InkLook()), pats, Color(sess.inkArgb))
                }
                File(out, "$name.png").outputStream().use { bmp.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            val tl = PressTimeline(PressMotion())
            fun pressAt(local: Float): (StampBenchSession) -> Float = { s ->
                s.tapStamp(1, 0f, LabConfig())
                s.update(StampBenchSession.TRAVEL_MS)
                StampBenchSession.TRAVEL_MS + local
            }
            val red = 0xFFB33A32
            stageShot("s1-bench", red, 2f, false) { 0f }
            stageShot("s2-travel", red, 2f, false) { s -> s.tapStamp(1, 0f, LabConfig()); 240f }
            stageShot("s3-approach", red, 2f, false, pressAt(tl.contactMs * 0.5f))
            stageShot("s4-contact", red, 2f, false, pressAt(tl.contactMs))
            stageShot("s5-pressing", red, 2f, false, pressAt(tl.contactMs + 120f))
            stageShot("s6-max-hold", red, 2f, false, pressAt(tl.maxMs + 200f))
            stageShot("s7-separate", red, 2f, false, pressAt((tl.liftMs + tl.separationMs) / 2f))
            stageShot("s8-recover", red, 2f, false, pressAt(tl.riseEndMs - 20f))
            stageShot("b4-contact-big", red, 3.5f, true, pressAt(tl.contactMs))
            stageShot("b6-max-big", red, 3.5f, true, pressAt(tl.maxMs + 200f))
            stageShot("b7-separate-big", red, 3.5f, true, pressAt((tl.liftMs + tl.separationMs) / 2f))
            stageShot("b8-recover-big", red, 3.5f, true, pressAt(tl.riseEndMs - 20f))
            for ((n, c) in listOf("pastel-pink" to 0xFFF2B8C3, "pastel-sky" to 0xFFB9D7EA, "navy" to 0xFF30415F, "black" to 0xFF252525, "sage" to 0xFF8C9A87)) {
                stageShot("c-$n", c, 3.5f, true) { 0f }
            }
            val log = allText(root)
            assertTrue("접촉 햅틱 기록:\n$log", log.contains("접촉: 계획 270ms"))

            // 같은 설정 반복은 B칸으로도 바로 된다
            click(textNode(root, "B로 누르기"))
            step(1500)
            assertTrue(allText(root).contains("2번째"))

            // 인주색 비교(밝은·어두운 색)
            click(textNode(root, "인주·보기"))
            step(50)
            for ((name, file) in listOf("파스텔 분홍" to "08-ink-pastel", "검정" to "09-ink-black", "남색" to "10-ink-navy", "저채도 세이지" to "11-ink-sage")) {
                click(textNode(root, name))
                step(60)
                save(file)
            }
            click(textNode(root, "크게"))
            step(100)
            save("12-big-view")
        } finally {
            controller.pause().stop().destroy()
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
            ShadowChoreographer.setFrameDelay(previousDelay)
        }
    }
}
