package com.postcardmemory.ui.detail

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File

/**
 * 172일차: 화면이나 도구가 바뀐 뒤 **첫 번째** 터치가 버려지지 않는지 실제 `DetailScreen`에 터치를 보내 본다.
 * 제스처 처리기를 한 박자 늦게 띄우면 첫 손가락 닿음을 놓쳐 그 손짓이 통째로 무시된다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class FirstTouchIntegrationTest : DetailScreenIntegrationHarness() {
    /** 390x844 화면에서 엽서 미리보기의 왼쪽 위. */
    private val card = Offset(55f, 116f)

    private fun gesture(vararg steps: Pair<Int, List<Offset>>) {
        val start = SystemClock.uptimeMillis()
        for ((action, points) in steps) {
            val props = Array(points.size) { i -> MotionEvent.PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER } }
            val coords = Array(points.size) { i ->
                MotionEvent.PointerCoords().apply { x = card.x + points[i].x; y = card.y + points[i].y; pressure = 1f; size = 1f }
            }
            MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, points.size, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
                .also { root.dispatchTouchEvent(it); it.recycle() }
            tick(16)
        }
        repeat(4) { tick() }
    }

    private fun drag(from: Offset, by: Offset, end: Int = MotionEvent.ACTION_UP) = gesture(
        MotionEvent.ACTION_DOWN to listOf(from),
        MotionEvent.ACTION_MOVE to listOf(from + by * 0.5f),
        MotionEvent.ACTION_MOVE to listOf(from + by),
        end to listOf(from + by)
    )

    private fun tap(at: Offset) = gesture(MotionEvent.ACTION_DOWN to listOf(at), MotionEvent.ACTION_UP to listOf(at))

    private fun photoX() = vm.postcard.value!!.polaroidPhotoOffsetX

    @Test
    fun cardPhoto_firstDragMoves_andKeepsMovingAfterLayoutChange() = screen(400) {
        val at = Offset(140f, 100f)
        drag(at, Offset(60f, 0f))
        val first = photoX()
        assertTrue("첫 끌기에 사진이 따라온다: $first", first < 0f)
        drag(at, Offset(60f, 0f))
        assertTrue("이어진 끌기도 계속 움직인다", photoX() < first)
        await("실행 취소 켜짐") { enabled("실행 취소") }
        click("실행 취소")
        assertEquals("한 번의 끌기는 기록 하나", first, photoX(), 0.0001f)

        vm.updateLayoutStyle("STAMP")
        await("모양 바뀜") { vm.postcard.value!!.layoutStyle == "STAMP" && vm.layoutUpdateState.value !is LayoutUpdateState.Saving }
        repeat(5) { tick() }
        drag(at, Offset(60f, 0f))
        assertTrue("모양을 바꾼 뒤에도 첫 끌기가 먹힌다", vm.postcard.value!!.stampPhotoOffsetX < 0f)
    }

    @Test
    fun cardPhoto_firstPinchZooms() = screen(410) {
        val a = Offset(120f, 100f); val b = Offset(160f, 100f)
        val down2 = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val up2 = MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val wide = listOf(a - Offset(50f, 0f), b + Offset(50f, 0f))
        gesture(
            MotionEvent.ACTION_DOWN to listOf(a), down2 to listOf(a, b),
            MotionEvent.ACTION_MOVE to listOf(a - Offset(25f, 0f), b + Offset(25f, 0f)), MotionEvent.ACTION_MOVE to wide,
            up2 to wide, MotionEvent.ACTION_UP to wide.take(1)
        )
        assertTrue("첫 두 손가락 벌리기에 커진다", vm.postcard.value!!.polaroidPhotoZoom > 1.2f)
    }

    @Test
    fun cardPhoto_cancelledFirstDrag_doesNotBlockTheNextOne() = screen(420) {
        val at = Offset(140f, 100f)
        drag(at, Offset(40f, 0f), end = MotionEvent.ACTION_CANCEL)
        val cancelled = photoX()
        drag(at, Offset(60f, 0f))
        assertTrue("취소된 손짓 다음의 끌기", photoX() < cancelled)
    }

    /** 붙은 장식을 첫 손짓으로 끌면 장식만 움직이고 뒤의 사진은 그대로다. 되돌리기도 한 건이다. */
    private fun placedItem(tab: String, at: Offset, offset: () -> Offset, selected: () -> String?) {
        click("$tab 편집"); repeat(8) { tick() }
        val before = offset()
        drag(at, Offset(50f, 30f))
        val first = offset()
        assertTrue("$tab: 첫 끌기에 따라온다 $before → $first", first.x > before.x + 15f && first.y > before.y + 8f)
        assertEquals("$tab: 뒤의 사진은 그대로", 0f, photoX(), 0f)
        assertNotNull("$tab: 끌면 골라진다", selected())
        val moved = first - before
        drag(at + moved, Offset(20f, 40f))
        assertTrue("$tab: 다음 끌기", offset().y > first.y + 8f)
        await("실행 취소 켜짐") { enabled("실행 취소") }
        click("실행 취소"); assertEquals("$tab: 끌기 하나 = 기록 하나", first, offset())
        click("실행 취소"); assertEquals(before, offset())
    }

    @Test
    fun photoSticker_firstDragMovesOnlyTheSticker() = screen(430) {
        val file = File(files, "piece.png")
        Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888).apply {
            eraseColor(0xFFCC7755.toInt()); file.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }; recycle()
        }
        val uri = Uri.fromFile(file)
        vm.setPhotoStickers(listOf(PhotoStickerItem(id = "p", originalUri = uri, displayedUri = uri, offset = Offset(30f, 40f))))
        placedItem("스티커", Offset(90f, 100f), { vm.photoStickers.value.single().offset!! }, { vm.selectedStickerId.value })
    }

    @Test
    fun textSticker_firstDragMovesOnlyTheSticker() = screen(440) {
        vm.setTextStickers(listOf(TextStickerItem(id = "t", text = "오늘의 산책", offset = Offset(60f, 80f))))
        placedItem("스티커", Offset(100f, 98f), { vm.textStickers.value.single().offset!! }, { vm.selectedTextStickerId.value })
    }

    @Test
    fun labelSticker_firstDragMovesOnlyTheSticker() = screen(450) {
        vm.setLabelStickers(listOf(LabelStickerItem(id = "l", text = "SUMMER", offset = Offset(60f, 80f))))
        placedItem("스티커", Offset(100f, 92f), { vm.labelStickers.value.single().offset!! }, { vm.selectedLabelStickerId.value })
    }

    @Test
    fun seal_firstDragMovesOnlyTheSeal() = screen(460) {
        vm.setPhotoSeals(listOf(PostcardSealItem(id = "s", type = SealType.HEART, offset = Offset(60f, 60f))))
        placedItem("도장", Offset(100f, 100f), { vm.photoSeals.value.single().offset!! }, { vm.selectedSealId.value })
    }

    @Test
    fun placedSticker_firstTapSelects_secondTapReleases() = screen(470) {
        vm.setTextStickers(listOf(TextStickerItem(id = "t", text = "오늘의 산책", offset = Offset(60f, 80f))))
        click("스티커 편집"); repeat(8) { tick() }
        tap(Offset(100f, 98f)); assertEquals("t", vm.selectedTextStickerId.value)
        repeat(5) { tick() }
        tap(Offset(100f, 98f)); assertEquals(null, vm.selectedTextStickerId.value)
        assertEquals("누르기만으로는 움직이지 않는다", Offset(60f, 80f), vm.textStickers.value.single().offset)
    }
}
