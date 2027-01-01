package com.postcardmemory.ui.gallery

import android.app.Application
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import com.postcardmemory.ui.futuremail.FutureMailGroup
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
 * 179일차: 기억 저울 아래 미래 우체통 종이의 실제 표시·배치. 짧은 화면과 큰 글꼴에서도 숨지 않고, 줄지 않고,
 * 눌러서 우체통으로 갈 수 있어야 한다(옛 "남는 칸이 부족하면 숨김" 규칙은 이날 퇴역).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class GalleryFutureMailDioramaLayoutTest {
    private var opened = 0

    private fun nodes(view: View): List<SemanticsNode> {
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

    private data class Scene(val id: Int, val fontScale: Float, val groups: List<FutureMailGroup>?)

    private var scene by mutableStateOf(Scene(0, 1f, null))

    /** 창 하나를 계속 쓰고 장면만 바꾼다(한 시험 안에서 창을 다시 열면 두 번째 창이 붙지 않는다). */
    private val root: View by lazy {
        RuntimeEnvironment.setQualifiers("w360dp-h844dp-mdpi")
        val controller = Robolectric.buildActivity(ComponentActivity::class.java)
        controller.get().setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        controller.setup().visible()
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val activity = controller.get()
        val build = File(if (File("src/main").exists()) "build" else "app/build")
        val resource = File(build, "intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_")
        AssetManager::class.java.getDeclaredMethod("addAssetPath", String::class.java).invoke(activity.assets, resource.absolutePath)
        val tile = ImageBitmap(8, 8)
        activity.setContent {
            key(scene.id) {
                CompositionLocalProvider(LocalDensity provides Density(1f, scene.fontScale)) {
                    GalleryMemoryScalePage(emptyList(), PaddingValues(), tile, scene.groups, { opened++ }, isPageVisible = true)
                }
            }
        }
        activity.findViewById(android.R.id.content)
    }

    private fun page(heightPx: Int, fontScale: Float, groups: List<FutureMailGroup>?, check: (SemanticsNode?) -> Unit) {
        val view = root
        scene = Scene(scene.id + 1, fontScale, groups)
        repeat(8) {
            Snapshot.sendApplyNotifications()
            view.measure(
                View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, 360, heightPx)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            view.draw(Canvas(Bitmap.createBitmap(360, heightPx, Bitmap.Config.ARGB_8888)))
        }
        assertTrue("기억 저울이 그려져야 함", nodes(view).any { it.config.getOrNull(SemanticsProperties.Text)?.joinToString { t -> t.text } == "기억 저울" })
        check(
            nodes(view).singleOrNull {
                it.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty().startsWith("미래 우체통.")
            }
        )
    }

    private fun heightOf(screen: Int, fontScale: Float): Int {
        var height = 0
        page(screen, fontScale, emptyList()) { mailbox ->
            assertTrue("${screen}dp·글꼴 ${fontScale}배에서 우체통이 사라짐", mailbox != null)
            assertEquals("좌우 16dp 여백", 328, mailbox!!.size.width)
            height = mailbox.size.height
            val before = opened
            assertTrue(mailbox.config.getOrNull(SemanticsActions.OnClick)!!.action!!.invoke())
            assertEquals("누르면 우체통이 한 번 열림", before + 1, opened)
        }
        return height
    }

    @Test
    fun mailbox_staysVisibleAtFullHeightOnShortScreens() {
        listOf(320, 480, 844).forEach { screen ->
            assertEquals("${screen}dp 화면의 종이 높이", FUTURE_MAIL_DIORAMA_MIN_SHEET_HEIGHT.value.toInt(), heightOf(screen, 1f))
        }
    }

    @Test
    fun mailbox_growsWithLargeFontInsteadOfHiding() {
        val large = heightOf(320, 2f)
        assertTrue("큰 글꼴에서는 종이가 커져야 함($large)", large > FUTURE_MAIL_DIORAMA_MIN_SHEET_HEIGHT.value)
        assertEquals("화면 높이는 종이 높이를 바꾸지 않음", heightOf(844, 2f), large)
    }

    @Test
    fun mailbox_isAbsentOnlyWhileMailIsStillUnknown() =
        page(844, 1f, groups = null) { assertEquals(null, it) }
}
