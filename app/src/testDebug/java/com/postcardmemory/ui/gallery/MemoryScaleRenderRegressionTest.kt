package com.postcardmemory.ui.gallery

import android.app.Application
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.postcardmemory.data.Postcard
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
import java.io.File
import java.time.Duration
import java.time.Instant

/**
 * 180일차 S3-A 크림 법랑 창문 저울(Balanced) 실제 Compose Canvas 렌더링 회귀 검증.
 * 0/1/21/60/125/12,500장 표시·눈금·접근성, 가시성 이탈/재진입, 축소 모션을 검증한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MemoryScaleRenderRegressionTest {

    private data class Scene(
        val id: Int,
        val postcards: List<Postcard>,
        val isPageVisible: Boolean
    )

    private var scene by mutableStateOf(Scene(0, emptyList(), true))
    private lateinit var activity: ComponentActivity

    private val root: View by lazy {
        RuntimeEnvironment.setQualifiers("w360dp-h844dp-mdpi")
        val controller = Robolectric.buildActivity(ComponentActivity::class.java)
        activity = controller.get()
        activity.setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        controller.setup().visible()
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val build = File(if (File("src/main").exists()) "build" else "app/build")
        val resource = File(build, "intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_")
        if (resource.exists()) {
            AssetManager::class.java.getDeclaredMethod("addAssetPath", String::class.java)
                .invoke(activity.assets, resource.absolutePath)
        }
        val tile = ImageBitmap(16, 16)
        activity.setContent {
            key(scene.id) {
                GalleryMemoryScalePage(
                    postcards = scene.postcards,
                    paddingValues = PaddingValues(),
                    paperTile = tile,
                    futureMailGroups = emptyList(),
                    onOpenFutureMailbox = {},
                    isPageVisible = scene.isPageVisible
                )
            }
        }
        activity.findViewById(android.R.id.content)
    }

    private fun fakePostcards(n: Int): List<Postcard> {
        val base = Instant.parse("2026-12-01T10:00:00Z").toEpochMilli()
        return List(n) { i ->
            Postcard(
                id = i + 1L,
                imagePath = "/fake/$i",
                title = "p$i",
                capturedAt = base + i * 1_000L
            )
        }
    }

    private fun renderBitmap(
        postcards: List<Postcard>,
        isPageVisible: Boolean = true,
        reducedMotion: Boolean = true,
        reuseKey: Boolean = false
    ): Pair<Bitmap, List<SemanticsNode>> {
        val view = root
        Settings.Global.putFloat(
            activity.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            if (reducedMotion) 0f else 1f
        )
        scene = Scene(
            id = if (reuseKey) scene.id else scene.id + 1,
            postcards = postcards,
            isPageVisible = isPageVisible
        )
        val bmp = Bitmap.createBitmap(360, 760, Bitmap.Config.ARGB_8888)
        repeat(6) {
            Snapshot.sendApplyNotifications()
            view.measure(
                View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(760, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, 360, 760)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40))
            bmp.eraseColor(0)
            view.draw(Canvas(bmp))
        }
        return bmp to collectNodes(view)
    }

    private fun collectNodes(view: View): List<SemanticsNode> {
        val out = mutableListOf<SemanticsNode>()
        fun walk(node: SemanticsNode) { out += node; node.children.forEach(::walk) }
        fun visit(v: View) {
            val getter = v.javaClass.methods.firstOrNull { it.name == "getSemanticsOwner" && it.parameterCount == 0 }
            if (getter != null) walk((getter.invoke(v) as SemanticsOwner).unmergedRootSemanticsNode)
            else if (v is ViewGroup) (0 until v.childCount).forEach { visit(v.getChildAt(it)) }
        }
        visit(view)
        return out
    }

    private fun diffPixelCount(a: Bitmap, b: Bitmap): Int {
        var diffs = 0
        for (y in 0 until a.height step 2) {
            for (x in 0 until a.width step 2) {
                if (a.getPixel(x, y) != b.getPixel(x, y)) diffs++
            }
        }
        return diffs
    }

    @Test
    fun rendersAllRequiredCountsAndPreservesAccessibilitySemantics() {
        val cases = listOf(
            0 to ("0장" to 60L),
            1 to ("1장" to 60L),
            21 to ("21장" to 60L),
            60 to ("60장" to 60L),
            125 to ("125장" to 200L),
            12500 to ("12,500장" to 20000L)
        )
        val bitmaps = mutableMapOf<Int, Bitmap>()
        cases.forEach { (count, expected) ->
            val (bmp, nodes) = renderBitmap(fakePostcards(count), reducedMotion = true)
            bitmaps[count] = bmp
            val texts = nodes.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { t -> t.text } }
            val descs = nodes.flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
            assertTrue("count=$count 텍스트 누락: $texts", texts.contains(expected.first))
            assertTrue(
                "count=$count 접근성 설명 누락: $descs",
                descs.contains("기억 저울, 엽서 ${count}장, 최대 눈금 ${expected.second}장")
            )
        }
        // 0장, 21장, 60장의 실제 저울 렌더링 픽셀이 분명히 달라져야 한다(엽서·트레이·지침·코일 이동).
        assertTrue("0장과 21장 렌더 차이 필요", diffPixelCount(bitmaps.getValue(0), bitmaps.getValue(21)) > 500)
        assertTrue("21장과 60장 렌더 차이 필요", diffPixelCount(bitmaps.getValue(21), bitmaps.getValue(60)) > 200)
    }

    @Test
    fun visibilityExitAndReentrySettlesWithoutCrash() {
        val cards = fakePostcards(21)
        val (_, hiddenNodes) = renderBitmap(cards, isPageVisible = false, reducedMotion = false, reuseKey = false)
        val hiddenTexts = hiddenNodes.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { t -> t.text } }
        assertTrue("비가시 상태에서 최종 수치 유지", hiddenTexts.contains("21장"))

        val (_, reenteredNodes) = renderBitmap(cards, isPageVisible = true, reducedMotion = false, reuseKey = true)
        val reenteredTexts = reenteredNodes.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { t -> t.text } }
        assertTrue("재진입 시 측정 중 또는 수치 표시", reenteredTexts.contains("측정 중") || reenteredTexts.contains("21장"))

        val (_, reducedNodes) = renderBitmap(cards, isPageVisible = true, reducedMotion = true, reuseKey = false)
        val reducedTexts = reducedNodes.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { t -> t.text } }
        assertFalse("축소 모션에서는 측정 중으로 남지 않음", reducedTexts.contains("측정 중"))
        assertTrue("축소 모션에서 즉시 최종 수치 표시", reducedTexts.contains("21장"))
    }
}
