package com.postcardmemory.ui.detail

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.postcardmemory.ui.components.PostcardBackgroundPattern
import com.postcardmemory.utils.DEFAULT_BORDER_INTENSITY
import com.postcardmemory.utils.DEFAULT_BORDER_TONE
import com.postcardmemory.utils.PostcardBorderIntensity
import com.postcardmemory.utils.PostcardBorderStyle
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
 * 178일차 STOP 6-2: A-2 종이 견본집(바탕 무늬 | 엽서 테두리)과 C안 물성 견본 조각 4단계의
 * 활성화·접힘 조건, 즉시 콜백, 360dp/390dp 폭 대응, 접근성 속성을 실제 Compose 트리로 검증한다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class BorderWorkspaceUiTest {

    private fun mountPanel(
        widthDp: Int,
        heightDp: Int = 780,
        content: @Composable () -> Unit,
        verify: (PanelHandle) -> Unit
    ) {
        RuntimeEnvironment.setQualifiers("w${widthDp}dp-h${heightDp}dp-mdpi")
        val controller = Robolectric.buildActivity(ComponentActivity::class.java)
        controller.get().setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        controller.setup().visible()
        try {
            ShadowChoreographer.setPaused(true)
            ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
            val activity = controller.get()
            activity.setContent(content = content)
            val root = activity.findViewById<View>(android.R.id.content)
            val handle = PanelHandle(root, widthDp, heightDp)
            repeat(5) { handle.tick() }
            verify(handle)
        } finally {
            controller.pause().stop().destroy()
            repeat(5) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50)) }
        }
    }

    private class PanelHandle(
        private val root: View,
        private val widthPx: Int,
        private val heightPx: Int
    ) {
        fun tick() {
            Snapshot.sendApplyNotifications()
            root.measure(
                View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
            )
            root.layout(0, 0, widthPx, heightPx)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            root.draw(Canvas(Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)))
        }

        fun nodes(): List<SemanticsNode> {
            val out = mutableListOf<SemanticsNode>()
            fun walk(node: SemanticsNode) {
                out += node
                node.children.forEach(::walk)
            }
            fun visit(v: View) {
                val getter = v.javaClass.methods.firstOrNull { it.name == "getSemanticsOwner" && it.parameterCount == 0 }
                if (getter != null) walk((getter.invoke(v) as SemanticsOwner).unmergedRootSemanticsNode)
                else if (v is ViewGroup) (0 until v.childCount).forEach { visit(v.getChildAt(it)) }
            }
            visit(root)
            return out
        }

        private fun textOf(n: SemanticsNode) =
            n.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }.orEmpty()

        private fun descOf(n: SemanticsNode) =
            n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()

        fun find(label: String): SemanticsNode? =
            nodes().firstOrNull { textOf(it) == label || descOf(it) == label }

        fun shows(label: String): Boolean = find(label) != null

        fun isSelected(label: String): Boolean {
            val node = find(label) ?: return false
            return generateSequence(node) { it.parent }
                .firstOrNull { SemanticsProperties.Selected in it.config }
                ?.config?.getOrNull(SemanticsProperties.Selected) == true
        }

        fun click(label: String) {
            val node = find(label) ?: error("노드를 찾지 못함: $label")
            val clickable = generateSequence(node) { it.parent }
                .first { it.config.getOrNull(SemanticsActions.OnClick) != null }
            assertFalse("[$label] 비활성 상태", SemanticsProperties.Disabled in clickable.config)
            assertTrue(clickable.config.getOrNull(SemanticsActions.OnClick)!!.action!!.invoke())
            repeat(5) { tick() }
        }
    }

    private fun assertIntensityCollapsedFor(baseline: PostcardBorderStyle) {
        mountPanel(
            widthDp = 360,
            content = {
                BackgroundWorkspacePanel(
                    displayColorArgb = 0xFFFFFBF7L,
                    confirmedColorArgb = 0xFFFFFBF7L,
                    selectedPattern = PostcardBackgroundPattern.NONE,
                    displayDensity = 1f,
                    postcardPreviewWidthPx = 640,
                    photoColorExtractionState = PhotoColorExtractionState.Idle,
                    canUndo = false,
                    canRedo = false,
                    enabled = true,
                    onPreviewColor = {},
                    onCommitColor = {},
                    onCancelPreview = {},
                    onExtractPhotoColors = {},
                    onUndo = {},
                    onRedo = {},
                    onSelectPattern = {},
                    onPreviewDensityPercent = {},
                    onCommitDensityPercent = {},
                    selectedBorderStyleKey = baseline.name,
                    selectedBorderToneKey = DEFAULT_BORDER_TONE,
                    selectedBorderIntensityKey = DEFAULT_BORDER_INTENSITY,
                    initialSwatchBookPage = BackgroundSwatchBookPage.BORDER
                )
            }
        ) { h ->
            assertFalse("$baseline 에서는 세공 강도 헤더가 접혀야 함", h.shows("세공 강도"))
            assertFalse("$baseline 에서는 담백한 견본이 접혀야 함", h.shows("담백한"))
            assertFalse("$baseline 에서는 정교한 견본이 접혀야 함", h.shows("정교한"))
        }
    }

    @Test
    fun intensitySwatches_collapseOnNone_at360dp() {
        assertIntensityCollapsedFor(PostcardBorderStyle.NONE)
    }

    @Test
    fun intensitySwatches_collapseOnCurrentWhite_at360dp() {
        assertIntensityCollapsedFor(PostcardBorderStyle.CURRENT_WHITE)
    }

    @Test
    fun craftBorder_showsAllFourSwatchesInBoundsAndDispatchesClicks_at360dp() {
        var clickedIntensity: PostcardBorderIntensity? = null
        var clickedTone: String? = null

        mountPanel(
            widthDp = 360,
            content = {
                BackgroundWorkspacePanel(
                    displayColorArgb = 0xFFFFFBF7L,
                    confirmedColorArgb = 0xFFFFFBF7L,
                    selectedPattern = PostcardBackgroundPattern.NONE,
                    displayDensity = 1f,
                    postcardPreviewWidthPx = 640,
                    photoColorExtractionState = PhotoColorExtractionState.Idle,
                    canUndo = false,
                    canRedo = false,
                    enabled = true,
                    onPreviewColor = {},
                    onCommitColor = {},
                    onCancelPreview = {},
                    onExtractPhotoColors = {},
                    onUndo = {},
                    onRedo = {},
                    onSelectPattern = {},
                    onPreviewDensityPercent = {},
                    onCommitDensityPercent = {},
                    selectedBorderStyleKey = PostcardBorderStyle.BOTANICAL_CORNER.name,
                    selectedBorderToneKey = DEFAULT_BORDER_TONE,
                    selectedBorderIntensityKey = DEFAULT_BORDER_INTENSITY,
                    onSelectBorderTone = { clickedTone = it },
                    onSelectBorderIntensity = { clickedIntensity = it },
                    initialSwatchBookPage = BackgroundSwatchBookPage.BORDER
                )
            }
        ) { h ->
            assertTrue(h.shows("세공 강도"))
            val expectedLabels = listOf("담백한", "단정한", "섬세한", "정교한")
            for (label in expectedLabels) {
                val node = h.find("들꽃 모서리 세공 강도 $label")
                assertTrue("360dp 폭에서 [$label] 견본이 표시되어야 함", node != null)
                assertTrue("[$label] 견본 폭이 양수여야 함", node!!.boundsInRoot.width > 40f)
                assertTrue("[$label] 견본 터치 높이가 48dp 이상이어야 함", node.boundsInRoot.height >= 48f)
            }
            assertTrue(h.isSelected("들꽃 모서리 세공 강도 단정한"))

            h.click("들꽃 모서리 세공 강도 정교한")
            assertEquals(PostcardBorderIntensity.INTRICATE, clickedIntensity)

            h.click("들꽃 모서리 배색 올리브 · 말린장미")
            assertEquals("rose", clickedTone)
        }
    }

    @Test
    fun swatchBookTabs_switchBetweenPatternAndBorderCleanly_at390dp() {
        mountPanel(
            widthDp = 390,
            heightDp = 844,
            content = {
                BackgroundWorkspacePanel(
                    displayColorArgb = 0xFFFFFBF7L,
                    confirmedColorArgb = 0xFFFFFBF7L,
                    selectedPattern = PostcardBackgroundPattern.DOTS,
                    displayDensity = 1f,
                    postcardPreviewWidthPx = 700,
                    photoColorExtractionState = PhotoColorExtractionState.Idle,
                    canUndo = false,
                    canRedo = false,
                    enabled = true,
                    onPreviewColor = {},
                    onCommitColor = {},
                    onCancelPreview = {},
                    onExtractPhotoColors = {},
                    onUndo = {},
                    onRedo = {},
                    onSelectPattern = {},
                    onPreviewDensityPercent = {},
                    onCommitDensityPercent = {},
                    selectedBorderStyleKey = PostcardBorderStyle.COLORED_PENCIL_FOUR.name,
                    selectedBorderToneKey = "indigo",
                    selectedBorderIntensityKey = PostcardBorderIntensity.FINE.name
                )
            }
        ) { h ->
            assertTrue("초기 바탕 무늬 탭에 무늬 세기가 보여야 함", h.shows("무늬 세기"))
            assertFalse(h.shows("세공 강도"))

            h.click("엽서 테두리")
            assertTrue("엽서 테두리 탭에 세공 강도가 보여야 함", h.shows("세공 강도"))
            assertTrue(h.isSelected("색연필 네 변 세공 강도 섬세한"))
            assertTrue(h.isSelected("색연필 네 변 배색 군청"))

            h.click("바탕 무늬")
            assertTrue("바탕 무늬 탭 복귀 시 무늬 세기가 다시 보여야 함", h.shows("무늬 세기"))
            assertFalse(h.shows("세공 강도"))
        }
    }
}
