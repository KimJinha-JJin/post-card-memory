package com.postcardmemory.ui.detail

import android.app.Application
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
import java.io.File
import java.time.Duration

/**
 * 158일차 글귀 편지지·작성 창을 실제 Compose로 그린다. 키보드는 실제로 띄울 수 없어, 키보드가
 * 떴을 때 남는 높이(384×832 → 498 등, 추정값)의 화면으로 대신한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class LetterWriteComposeTest {

    private class Screen(val root: View, val width: Int, val height: Int, val settle: () -> Unit) {
        private fun owner(view: View): RootForTest? =
            view as? RootForTest ?: (view as? ViewGroup)?.let { group ->
                (0 until group.childCount).firstNotNullOfOrNull { owner(group.getChildAt(it)) }
            }

        fun nodes(): List<SemanticsNode> {
            fun all(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::all)
            return all(owner(root)!!.semanticsOwner.unmergedRootSemanticsNode)
        }

        fun text(value: String) = nodes().firstOrNull { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == value } == true
        }

        fun described(prefix: String) = nodes().firstOrNull { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith(prefix) } == true
        }

        fun tag(value: String) = nodes().first { it.config.getOrNull(SemanticsProperties.TestTag) == value }

        fun click(node: SemanticsNode?) {
            var current = node
            while (current != null && current.config.getOrNull(SemanticsActions.OnClick) == null) current = current.parent
            current!!.config[SemanticsActions.OnClick].action!!.invoke()
            settle()
        }

        fun capture(): Bitmap =
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
    }

    private fun show(w: Int, h: Int, fontScale: Float = 1f, content: @Composable () -> Unit, check: (Screen) -> Unit) {
        RuntimeEnvironment.setQualifiers("w${w}dp-h${h}dp-mdpi")
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        try {
            val activity = controller.get()
            @Suppress("DEPRECATION")
            activity.resources.updateConfiguration(
                activity.resources.configuration.apply { this.fontScale = fontScale }, activity.resources.displayMetrics
            )
            val linked = File(
                if (File("src/main").exists()) "build" else "app/build",
                "intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_"
            )
            assertTrue("현재 빌드의 리소스 패키지 필요", linked.isFile)
            AssetManager::class.java.getDeclaredMethod("addAssetPath", String::class.java)
                .invoke(activity.assets, linked.absolutePath)
            activity.setContent { Box(Modifier.fillMaxSize().background(Color(0xFFF4ECDE))) { content() } }
            val root = activity.findViewById<View>(android.R.id.content)
            fun settle() = repeat(12) {
                Snapshot.sendApplyNotifications()
                root.measure(
                    View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
                )
                root.layout(0, 0, w, h)
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            }
            settle()
            check(Screen(root, w, h, ::settle))
        } finally {
            controller.pause().stop().destroy()
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
        }
    }

    private fun save(bitmap: Bitmap, name: String) {
        val out = File(if (File("src/main").exists()) "build" else "app/build", "reports/letter-day158").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val longMessage = "오늘은 바람이 좋아서 오래 걸었다. ".repeat(7).take(120)

    @Test
    fun paperStack_emptyAndWritten_opensOnceAndReturns() {
        for ((w, h) in listOf(384 to 832, 360 to 640)) {
            var message by mutableStateOf("")
            var open by mutableStateOf(false)
            var opened = 0
            show(w, h, content = {
                LetterPaperStack(message, enabled = true, isOpen = open, onOpen = { opened++; open = true })
            }) { screen ->
                val paper = screen.described("글귀 쓰기")
                assertNotNull("빈 편지지", paper)
                val expected = letterPaperSize(h)
                assertEquals(expected.width.value, paper!!.boundsInRoot.width, 1f)
                assertEquals(expected.height.value, paper.boundsInRoot.height, 1f)
                assertTrue("화면 안에 들어감", paper.boundsInRoot.right <= w)
                save(screen.capture(), "paper-empty-$w")

                // 애니메이션이 끝나기 전에 연달아 눌러도 한 번만 열린다.
                val tap = paper.config[SemanticsActions.OnClick].action!!
                tap(); tap()
                screen.settle()
                assertEquals("창은 하나만", 1, opened)

                open = false
                message = "처음 같이 본 바다\n바람이 많이 불었지"
                screen.settle()
                assertNotNull("쓴 편지지", screen.described("글귀 고치기"))
                assertNull(screen.described("글귀 쓰기"))
                save(screen.capture(), "paper-written-$w")

                screen.click(screen.described("글귀 고치기"))
                assertEquals("닫았다 다시 열 수 있음", 2, opened)
                open = false
                message = longMessage
                screen.settle()
                save(screen.capture(), "paper-long-$w")
            }
        }
    }

    @Test
    fun paperStack_disabledDoesNotOpen() {
        var opened = 0
        show(384, 832, content = { LetterPaperStack("글", enabled = false, isOpen = false, onOpen = { opened++ }) }) { screen ->
            val node = screen.described("글귀 고치기")!!
            assertNotNull(node.config.getOrNull(SemanticsProperties.Disabled))
            assertEquals(0, opened)
        }
    }

    @Composable
    private fun Frame(
        message: String, saved: String = message, savedScale: Float = 1f, layout: String = "STAMP",
        state: MessageSaveState = MessageSaveState.Idle, onScale: (Float) -> Unit = {}, onSave: () -> Unit = {}, onCancel: () -> Unit = {}
    ) {
        var picked by remember { mutableStateOf<Float?>(null) }
        LetterWriteFrame(
            draft = message, savedMessage = saved, savedScale = savedScale,
            scale = letterScaleToSave(savedScale, picked), messageFont = "SERIF", layoutStyle = layout, saveState = state,
            onDraftChange = {}, onPickScale = { picked = it; onScale(it) }, onCancel = onCancel, onTapOutside = {}, onSave = onSave
        )
    }

    @Test
    fun keyboardHeights_keepPreviewAndButtonsVisible() {
        // 네 폰·360×800·360×640에서 키보드(300·280·256dp)와 상태바를 뺀 남는 높이.
        for ((w, h) in listOf(384 to 498, 360 to 496, 360 to 360)) for (font in listOf(0.9f, 1.3f)) for (layout in listOf("STAMP", "LETTER")) {
            show(w, h, font, content = { Frame(longMessage, layout = layout) }) { screen ->
                val label = "$w×$h 글꼴 $font $layout"
                val actions = screen.tag("letterActions").boundsInRoot
                val preview = screen.described("엽서에 보일")!!.boundsInRoot
                val sheet = screen.tag("letterWrite").boundsInRoot
                println("LETTER_LAYOUT $label sheet=$sheet preview=$preview actions=$actions")
                assertTrue("$label 버튼 보임", actions.bottom <= h && actions.height >= 48f)
                assertTrue("$label 미리보기 보임", preview.top >= 0 && preview.bottom <= actions.top)
                assertTrue("$label 입력 자리 남음", actions.top - preview.bottom >= 48f)
                assertTrue("$label 좌우 여백", sheet.left >= 24f - 1 && sheet.right <= w - 24f + 1)
                if (layout == "STAMP") save(screen.capture(), "dialog-$w-$h-font$font")
            }
        }
    }

    @Test
    fun scaleChoices_currentSizeOnlyWhenNeeded_andSelectable() {
        show(384, 832, content = { Frame("글", savedScale = 1f) }) { screen ->
            assertNull(screen.text("지금 크기"))
            assertNotNull(screen.text("작게")); assertNotNull(screen.text("보통")); assertNotNull(screen.text("크게"))
        }
        val picks = mutableListOf<Float>()
        show(384, 832, content = { Frame("처음 같이 본 바다", savedScale = 0.9f, onScale = { picks += it }) }) { screen ->
            assertNotNull(screen.text("지금 크기"))
            save(screen.capture(), "dialog-current-size")
            val before = screen.capture()
            screen.click(screen.text("크게"))
            assertFalse("크기를 고르면 미리보기가 바로 바뀜", before.sameAs(screen.capture()))
            assertNotNull("다른 크기를 골라도 지금 크기로 돌아올 수 있음", screen.text("지금 크기"))
            screen.click(screen.text("지금 크기"))
            assertEquals(listOf(1.25f, 0.9f), picks)
        }
    }

    @Test
    fun notices_andButtonsWhileSaving() {
        show(384, 832, content = { Frame("", saved = "원래 글") }) { screen ->
            assertNotNull(screen.text("이대로 저장하면 글귀가 지워져."))
            save(screen.capture(), "dialog-empty")
        }
        show(384, 832, content = { Frame("", saved = "") }) { screen ->
            assertNull("지울 글이 없으면 안내 없음", screen.text("이대로 저장하면 글귀가 지워져."))
        }
        show(384, 832, content = { Frame("새 글", saved = "원래", state = MessageSaveState.Error) }) { screen ->
            assertNotNull(screen.text("글귀를 저장하지 못했어. 다시 눌러줘."))
        }
        show(384, 832, content = { Frame("새 글", saved = "원래", state = MessageSaveState.Saving) }) { screen ->
            val disabled = screen.nodes().count {
                it.config.getOrNull(SemanticsProperties.Role) == androidx.compose.ui.semantics.Role.Button &&
                    it.config.getOrNull(SemanticsProperties.Disabled) != null
            }
            assertEquals("저장 중에는 취소·저장 모두 잠김", 2, disabled)
        }
        var saved = 0; var cancelled = 0
        show(384, 832, content = { Frame("새 글", onSave = { saved++ }, onCancel = { cancelled++ }) }) { screen ->
            screen.click(screen.text("저장")); screen.click(screen.text("취소"))
            assertEquals(1, saved); assertEquals(1, cancelled)
        }
    }
}
