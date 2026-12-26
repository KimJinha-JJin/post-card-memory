package com.postcardmemory.ui.detail

import android.app.Application
import android.content.res.AssetManager
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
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
import kotlin.math.abs

/**
 * 173일차 작업 D 회귀 테스트: 실제 [PlacedPhotoStickersLayer]의 [PhotoStickerScaleHandle]에
 * 실제 MotionEvent 드래그를 보내 startOffset 좌표계 누락, 특이점 폭발, 회전·반전 및 연속 조절,
 * IntSize.Zero 가드를 검증한다(비활성 UI 경로를 활성화하지 않고 레이어에 Scale 모드를 직접 전달).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class PhotoStickerScaleHandleRegressionTest {
    private lateinit var root: View

    private fun idle(millis: Long) =
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun drag(from: Offset, by: Offset) {
        val t = SystemClock.uptimeMillis()
        val steps = listOf(
            MotionEvent.ACTION_DOWN to from,
            MotionEvent.ACTION_MOVE to (from + by * 0.25f),
            MotionEvent.ACTION_MOVE to (from + by * 0.5f),
            MotionEvent.ACTION_MOVE to (from + by * 0.75f),
            MotionEvent.ACTION_MOVE to (from + by),
            MotionEvent.ACTION_UP to (from + by)
        )
        for ((action, point) in steps) {
            MotionEvent.obtain(t, SystemClock.uptimeMillis(), action, point.x, point.y, 0).also {
                root.dispatchTouchEvent(it)
                it.recycle()
            }
            idle(16)
        }
        idle(200)
    }

    private fun hostScaleLayer(
        initialSticker: PhotoStickerItem,
        postcardSize: IntSize = IntSize(300, 300),
        block: (current: () -> PhotoStickerItem, undoCount: () -> Int) -> Unit
    ) {
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
        val controller = Robolectric.buildActivity(ComponentActivity::class.java)
        controller.get().setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        controller.setup().visible()
        try {
            ShadowChoreographer.setPaused(true)
            ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
            val activity = controller.get()
            val build = File(if (File("src/main").exists()) "build" else "app/build")
            val resource = File(
                build,
                "intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_"
            )
            AssetManager::class.java
                .getDeclaredMethod("addAssetPath", String::class.java)
                .invoke(activity.assets, resource.absolutePath)

            var stickers by mutableStateOf(listOf(initialSticker))
            var sizes by mutableStateOf(mapOf<String, IntSize>())
            var undoRecorded = 0

            activity.setContent {
                Box(modifier = Modifier.size(300.dp)) {
                    PlacedPhotoStickersLayer(
                        photoStickers = stickers,
                        selectedStickerId = initialSticker.id,
                        resolvedStickerEditMode = StickerEditMode.Scale,
                        stickerSizes = sizes,
                        postcardPreviewSize = postcardSize,
                        baseStickerPx = 120f,
                        isStickerTab = true,
                        stickerSubTabIndex = 0,
                        stickerWorkspaceBusy = false,
                        focusedPlacedStickerId = null,
                        controlsEnabled = true,
                        stickerScaleHandleTouchSize = 44.dp,
                        stickerScaleHandleVisibleSize = 24.dp,
                        stickerScaleHandleTouchPx = 44f,
                        dieLineCache = DieLineCache(),
                        clampPlacedStickerOffset = { _, offset, size, _ ->
                            if (postcardSize == IntSize.Zero) offset
                            else clampStickerOffset(offset, postcardSize, size)
                        },
                        rotatedStickerOffset = { item, _ -> item.offset },
                        onStickerSizeChanged = { id, size -> sizes = sizes + (id to size) },
                        onClearEditModeOwner = {},
                        onSelectSticker = {},
                        onRecordUndo = { undoRecorded++ },
                        onUpdateStickers = { stickers = it }
                    )
                }
            }
            root = activity.findViewById(android.R.id.content)
            idle(400)
            block({ stickers.single() }, { undoRecorded })
        } finally {
            controller.pause().stop().destroy()
            repeat(10) { idle(100) }
        }
    }

    private fun centerOf(item: PhotoStickerItem): Offset {
        val side = 120f * item.scale
        val topLeft = item.offset ?: Offset((300f - side) / 2f, (300f - side) / 2f)
        return topLeft + Offset(side / 2f, side / 2f)
    }

    @Test
    fun scaleHandle_centeredSticker_dragOutwardEnlarges_withoutInversionOrCenterDrift() {
        // 300x300 엽서 중앙(offset=null -> startOffset=(90,90), side=120, center=(150,150))
        // 우하단 24dp 핸들 중심 = (90 + 108, 90 + 108) = (198, 198)
        val initial = PhotoStickerItem(
            id = "center-scale",
            originalUri = Uri.parse("file:///none.png"),
            displayedUri = Uri.parse("file:///none.png"),
            offset = null,
            scale = 1f
        )
        hostScaleLayer(initial) { current, undoCount ->
            drag(from = Offset(198f, 198f), by = Offset(40f, 40f))
            val updated = current()
            assertEquals("드래그 1회당 Undo 1회", 1, undoCount())
            // step 2(+20,+20)에서 touchSlop 초과로 드래그 시작(중심 거리 68√2) -> 끝점(+40,+40, 거리 88√2)
            // 이론 배율 = 88 / 68 ≈ 1.2941 (핸들 이동 상쇄 없이 정확히 일치해야 함)
            assertEquals(
                "중앙 스티커 핸들을 바깥으로 끌면 이론 배율(88/68)과 정확히 일치해야 한다",
                88f / 68f,
                updated.scale,
                0.02f
            )
            val center = centerOf(updated)
            assertTrue(
                "크기 조절 중 스티커 중심이 유지돼야 한다: center=$center",
                abs(center.x - 150f) < 2f && abs(center.y - 150f) < 2f
            )
        }
    }

    @Test
    fun scaleHandle_nearSingularityOffset_doesNotExplodeToMaxScale() {
        // startOffset=(48, 48), side=120 -> center=(108, 108), 핸들 중앙 터치=(48+108, 48+108)=(156, 156)
        // startOffset이 빠지면 gestureStartTouch=(108, 108) == center -> distance=1f 특이점 폭발
        val initial = PhotoStickerItem(
            id = "singularity-scale",
            originalUri = Uri.parse("file:///none.png"),
            displayedUri = Uri.parse("file:///none.png"),
            offset = Offset(48f, 48f),
            scale = 1f
        )
        hostScaleLayer(initial) { current, _ ->
            drag(from = Offset(156f, 156f), by = Offset(20f, 20f))
            val updated = current()
            assertTrue(
                "특이점 좌표에서 소폭 드래그에 최대치(2.5배)로 폭발하면 안 된다: scale=${updated.scale}",
                updated.scale > 1.05f && updated.scale < 1.6f
            )
        }
    }

    @Test
    fun scaleHandle_rotatedAndFlippedSticker_scalesProportionallyAcrossConsecutiveDrags() {
        val initial = PhotoStickerItem(
            id = "rotated-scale",
            originalUri = Uri.parse("file:///none.png"),
            displayedUri = Uri.parse("file:///none.png"),
            offset = Offset(80f, 70f),
            scale = 1f,
            rotationDegrees = 45f,
            flipHorizontal = true
        )
        hostScaleLayer(initial) { current, undoCount ->
            val initialCenter = centerOf(initial)
            // 1차 드래그: 바깥으로 확대 (핸들 중심 = (80+108, 70+108) = (188, 178))
            drag(from = Offset(188f, 178f), by = Offset(36f, 36f))
            val afterFirst = current()
            assertTrue("회전·반전 스티커 1차 바깥 드래그 확대: ${afterFirst.scale}", afterFirst.scale > 1.25f)
            val centerAfterFirst = centerOf(afterFirst)
            assertTrue(
                "1차 조절 후 중심 유지: $centerAfterFirst vs $initialCenter",
                abs(centerAfterFirst.x - initialCenter.x) < 2f && abs(centerAfterFirst.y - initialCenter.y) < 2f
            )

            // 2차 연속 드래그: 새 핸들 중심에서 안쪽으로 축소
            val side2 = 120f * afterFirst.scale
            val handleCenter2 = afterFirst.offset!! + Offset(side2 - 12f, side2 - 12f)
            drag(from = handleCenter2, by = Offset(-32f, -32f))
            val afterSecond = current()
            assertEquals("연속 드래그 2회 = Undo 2회", 2, undoCount())
            assertTrue(
                "2차 안쪽 드래그 축소: ${afterFirst.scale} -> ${afterSecond.scale}",
                afterSecond.scale < afterFirst.scale - 0.1f && afterSecond.scale > 0.7f
            )
            val centerAfterSecond = centerOf(afterSecond)
            assertTrue(
                "연속 조절 후 중심 오차 누적 없음: $centerAfterSecond vs $initialCenter",
                abs(centerAfterSecond.x - initialCenter.x) < 2.5f && abs(centerAfterSecond.y - initialCenter.y) < 2.5f
            )
        }
    }

    @Test
    fun scaleHandle_zeroPostcardSize_ignoresDragSafely() {
        val initial = PhotoStickerItem(
            id = "zero-size-scale",
            originalUri = Uri.parse("file:///none.png"),
            displayedUri = Uri.parse("file:///none.png"),
            offset = Offset(90f, 90f),
            scale = 1f
        )
        hostScaleLayer(initial, postcardSize = IntSize.Zero) { current, undoCount ->
            drag(from = Offset(198f, 198f), by = Offset(30f, 30f))
            assertEquals("엽서 크기 0에서는 Undo 기록 없음", 0, undoCount())
            assertEquals("엽서 크기 0에서는 scale 무변경", 1f, current().scale, 0.0001f)
            assertEquals("엽서 크기 0에서는 offset 무변경", Offset(90f, 90f), current().offset)
        }
    }
}
