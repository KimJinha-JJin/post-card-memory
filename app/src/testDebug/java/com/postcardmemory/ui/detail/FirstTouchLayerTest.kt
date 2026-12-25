package com.postcardmemory.ui.detail

import android.app.Application
import android.content.res.AssetManager
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.postcardmemory.data.Postcard
import com.postcardmemory.ui.components.StampCard
import com.postcardmemory.ui.gallery.GalleryPlayStage
import com.postcardmemory.ui.gallery.PondController
import org.junit.Assert.assertEquals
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

/**
 * 172일차: 조준층 다섯 가지와 갤러리의 연못 엽서·놀이 무대 카드가 뜨자마자 받는 **첫 번째** 터치.
 * 층마다 새로 띄워 한 번은 누르고, 한 번은 끈다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class FirstTouchLayerTest {
    private lateinit var root: View
    private val start = Offset(150f, 150f)
    private var center by mutableStateOf(start)

    private fun idle(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun host(content: @Composable () -> Unit, block: () -> Unit) {
        RuntimeEnvironment.setQualifiers("w390dp-h844dp-mdpi")
        val controller = Robolectric.buildActivity(ComponentActivity::class.java)
        controller.get().setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        controller.setup().visible()
        try {
            ShadowChoreographer.setPaused(true)
            ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
            val activity = controller.get()
            val build = File(if (File("src/main").exists()) "build" else "app/build")
            val resource = File(build, "intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_")
            AssetManager::class.java.getDeclaredMethod("addAssetPath", String::class.java).invoke(activity.assets, resource.absolutePath)
            activity.setContent(content = content)
            root = activity.findViewById(android.R.id.content)
            idle(400)
            block()
        } finally {
            controller.pause().stop().destroy()
            repeat(10) { idle(100) }
        }
    }

    private fun touch(from: Offset, to: Offset = from) {
        val t = SystemClock.uptimeMillis()
        val steps = if (from == to) listOf(MotionEvent.ACTION_DOWN to from, MotionEvent.ACTION_UP to from)
        else listOf(MotionEvent.ACTION_DOWN to from, MotionEvent.ACTION_MOVE to (from + to) / 2f, MotionEvent.ACTION_MOVE to to, MotionEvent.ACTION_UP to to)
        for ((action, p) in steps) {
            MotionEvent.obtain(t, SystemClock.uptimeMillis(), action, p.x, p.y, 0).also { root.dispatchTouchEvent(it); it.recycle() }
            idle(16)
        }
        idle(400)
    }

    private fun aimLayer(content: @Composable () -> Unit) {
        center = start
        host(content) {
            touch(Offset(80f, 220f))
            assertEquals("뜨자마자 누른 자리로 간다", Offset(80f, 220f), center)
            touch(Offset(220f, 90f))
            assertEquals("두 번째 누르기", Offset(220f, 90f), center)
        }
        center = start
        host(content) {
            touch(Offset(100f, 100f), Offset(170f, 140f))
            assertTrue("뜨자마자 끌면 따라온다: $center", center.x > start.x + 20f && center.y > start.y + 10f)
            val first = center
            touch(Offset(200f, 200f), Offset(130f, 200f))
            assertTrue("두 번째 끌기: $center", center.x < first.x - 20f)
        }
    }

    private val card = IntSize(300, 300)

    @Test
    fun photoStickerAim() = aimLayer {
        PhotoStickerAimLayer(
            PhotoStickerPlacePhase.Aiming("p", Uri.parse("file:///none.png"), center, 1f, 0f), 120.dp, card, true,
            { center = it }, { _, _ -> }, Modifier.size(300.dp)
        )
    }

    @Test
    fun textStickerAim() = aimLayer {
        TextStickerAimLayer(
            TextStickerPlacePhase.Aiming(TextStickerItem(id = "t", text = "오늘"), center, 1f, 0f), IntSize(60, 30), true,
            {}, { center = it }, { _, _ -> }, Modifier.size(300.dp)
        )
    }

    @Test
    fun labelStickerAim() = aimLayer {
        LabelStickerAimLayer(
            LabelStickerPlacePhase.Aiming(LabelStickerItem(id = "l", text = "HI"), center, 0f), IntSize(60, 30), true,
            { center = it }, {}, Modifier.size(300.dp)
        )
    }

    @Test
    fun maskingTapeAim() = aimLayer {
        MaskingTapeAimLayer(
            MaskingTapePlacePhase.Aiming(MaskingTapeItem(id = "m", style = MaskingTapeStyle.entries.first()), center, 0f), true,
            { center = it }, {}, Modifier.size(300.dp)
        )
    }

    @Test
    fun sealStampAim() = aimLayer {
        SealStampAimLayer(
            SealStampPhase.Aiming("s", SealType.HEART, 0xFF3A7BC8L, center, 1f, 0f), null, 80.dp, card,
            { center = it }, { _, _ -> }, Modifier.size(300.dp)
        )
    }

    @Test
    fun pondCard_firstTapOpensOnce() {
        var opened = 0
        val pond = PondController()
        host({
            Box(Modifier.size(200.dp)) {
                StampCard(Postcard(id = 5, imagePath = "/none.png", title = "시험"), { opened++ }, Modifier.size(180.dp), isPondModeOn = true, pondController = pond)
            }
        }) {
            touch(Offset(90f, 90f)); assertEquals("첫 누르기에 열린다", 1, opened)
            touch(Offset(90f, 90f)); assertEquals("한 번에 하나씩", 2, opened)
        }
    }

    private fun nodes(): List<SemanticsNode> {
        val out = mutableListOf<SemanticsNode>()
        fun walk(n: SemanticsNode) { out += n; n.children.forEach(::walk) }
        fun visit(v: View) {
            val getter = v.javaClass.methods.firstOrNull { it.name == "getSemanticsOwner" && it.parameterCount == 0 }
            if (getter != null) walk((getter.invoke(v) as SemanticsOwner).unmergedRootSemanticsNode)
            else if (v is ViewGroup) (0 until v.childCount).forEach { visit(v.getChildAt(it)) }
        }
        visit(root)
        return out
    }

    @Test
    fun playStageCard_firstTapOpensOnce() {
        val opened = mutableListOf<Long>()
        val cards = listOf(Postcard(id = 5, imagePath = "/none.png", title = "시험"))
        host({ Box(Modifier.fillMaxSize()) { GalleryPlayStage(cards, PaddingValues(0.dp), { opened += it }) } }) {
            fun tapCard() {
                val picture = nodes().filter { it.config.getOrNull(SemanticsProperties.ContentDescription) != null }
                val box = (picture.firstOrNull { "시험" in it.config[SemanticsProperties.ContentDescription].joinToString() }
                    ?: error("카드 없음: ${picture.map { it.config[SemanticsProperties.ContentDescription] }}")).boundsInRoot
                touch(box.center)
            }
            tapCard(); assertEquals("첫 누르기에 열린다", listOf(5L), opened)
            tapCard(); assertEquals(listOf(5L, 5L), opened)
        }
    }
}
