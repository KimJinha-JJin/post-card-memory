package com.postcardmemory.ui.detail

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import com.postcardmemory.utils.DoodlePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowToast
import java.io.File

/**
 * 171일차 DetailScreen 2차 책임 분리의 회귀 방지: 탭 내용·하단 작업대·알림·조준과 붙이는 손·한 번만
 * 알리는 결과가 예전과 같이 연결돼 있는지 본다. 손끝 움직임과 감촉은 다루지 않는다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class DetailScreenWorkspaceIntegrationTest : DetailScreenIntegrationHarness() {
    private fun openTab(label: String) { click("$label 편집"); repeat(6) { tick() } }

    /** 자동 임시 저장 문구는 실제 시계로 뜨고 사라지므로, 비교할 장면에서는 비워 두고 남긴다. */
    private fun calmRecord(name: String) { force("_draftSaveStatus", DraftSaveStatus.Idle, ticks = 3); record(name) }

    private fun undoRedo(size: () -> Int, before: Int, after: Int) {
        await("실행 취소 켜짐") { enabled("실행 취소") }
        click("실행 취소"); await("실행 취소") { size() == before }
        await("다시 실행 켜짐") { enabled("다시 실행") }
        click("다시 실행"); await("다시 실행") { size() == after }
    }

    /** 통에 담기 알림 → 통에서 꺼내기 → 조준 → 취소 → 다시 조준 → 붙이기 → 실행 취소까지 한 줄로 본다. */
    @Test
    fun textSticker_stashAimPlaceUndo() = screen(100) {
        val origin = TextStickerItem(id = "t1", text = "오늘", offset = Offset(40f, 60f))
        vm.setTextStickers(listOf(origin))
        openTab("스티커")
        vm.setSelectedTextStickerId("t1"); repeat(6) { tick() }; calmRecord("text-selected")
        vm.stashTextSticker("t1")
        await("통 알림") { shows("스티커 통에 담았어.") }
        assertTrue("통에 들어감", vm.stashedTextStickers.value.size == 1)
        click("붙인 조각"); assertTrue(shows("붙인 조각 고르기")); calmRecord("placed-picker"); click("닫기")
        vm.setSelectedTextStickerId(null); repeat(6) { tick() }

        fun takeFromTin() {
            val piece = nodes(root).last { it.config.getOrNull(SemanticsActions.OnLongClick) != null }
            assertTrue(piece.config.getOrNull(SemanticsActions.OnClick)!!.action!!.invoke())
            await("조준") { shows("붙이기") }; repeat(6) { tick() }
        }
        takeFromTin(); calmRecord("text-aiming")
        assertEquals("조준만으로는 붙지 않는다", 1, vm.textStickers.value.size)
        click("취소"); assertFalse(shows("붙이기")); assertEquals(1, vm.textStickers.value.size)
        takeFromTin(); click("붙이기")
        await("손이 닿아 붙음") { vm.textStickers.value.size == 2 }
        val placed = vm.textStickers.value.last()
        assertEquals("오늘", placed.text); assertTrue(placed.id != "t1")
        await("붙인 글자가 골라짐") { vm.selectedTextStickerId.value == placed.id && !shows("붙이기") }
        repeat(20) { tick() }; calmRecord("text-placed")
        undoRedo({ vm.textStickers.value.size }, 1, 2)
        vm.setSelectedTextStickerId(placed.id); repeat(3) { tick() }
        click("삭제"); assertEquals(listOf("t1"), vm.textStickers.value.map { it.id })
        assertEquals(null, vm.selectedTextStickerId.value)
    }

    @Test
    fun labelSticker_stashAimPlaceUndo() = screen(120) {
        vm.setLabelStickers(listOf(LabelStickerItem(id = "l1", text = "HELLO", offset = Offset(40f, 60f))))
        openTab("스티커")
        vm.setSelectedLabelStickerId("l1"); repeat(6) { tick() }; calmRecord("label-selected")
        vm.stashLabelSticker("l1"); await("통에 들어감") { vm.stashedLabelStickers.value.size == 1 }
        vm.setSelectedLabelStickerId(null); repeat(6) { tick() }
        val piece = nodes(root).last { it.config.getOrNull(SemanticsActions.OnLongClick) != null }
        assertTrue(piece.config.getOrNull(SemanticsActions.OnClick)!!.action!!.invoke())
        await("조준") { shows("붙이기") }; repeat(6) { tick() }; calmRecord("label-aiming")
        assertEquals(1, vm.labelStickers.value.size)
        click("붙이기"); await("손이 닿아 붙음") { vm.labelStickers.value.size == 2 }
        val placed = vm.labelStickers.value.last()
        await("붙인 라벨이 골라짐") { vm.selectedLabelStickerId.value == placed.id && !shows("붙이기") }
        repeat(20) { tick() }; calmRecord("label-placed")
        undoRedo({ vm.labelStickers.value.size }, 1, 2)
        vm.setSelectedLabelStickerId(placed.id); repeat(3) { tick() }
        click("삭제"); assertEquals(listOf("l1"), vm.labelStickers.value.map { it.id })
    }

    @Test
    fun photoSticker_stashAimSweepUndo() = screen(140) {
        val file = File(files, "piece.png")
        Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888).apply {
            eraseColor(0xFFCC7755.toInt()); file.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }; recycle()
        }
        val uri = Uri.fromFile(file)
        vm.setPhotoStickers(listOf(PhotoStickerItem(id = "p1", originalUri = uri, displayedUri = uri, offset = Offset(30f, 40f))))
        openTab("스티커")
        vm.setSelectedStickerId("p1"); repeat(12) { tick() }; calmRecord("photo-selected")
        vm.stashPhotoSticker("p1"); await("통에 들어감") { vm.stashedPhotoStickers.value.size == 1 }
        vm.setSelectedStickerId(null); repeat(6) { tick() }
        click("사진 조각"); await("조준") { shows("붙이기") }; repeat(12) { tick() }; calmRecord("photo-aiming")
        assertEquals(1, vm.photoStickers.value.size)
        click("붙이기"); await("쓸어 붙이기 층") { shows("자리 다시 잡기") }
        click("자리 다시 잡기"); await("조준으로 돌아감") { shows("붙이기") && !shows("자리 다시 잡기") }
        assertEquals(1, vm.photoStickers.value.size)
        click("붙이기"); await("쓸어 붙이기 층") { shows("자리 다시 잡기") }; repeat(6) { tick() }
        click("엽서에 붙일 사진 스티커")
        await("다 쓸어 붙음") { vm.photoStickers.value.size == 2 }
        await("연출 종료") { !shows("엽서에 붙일 사진 스티커") }; repeat(20) { tick() }; calmRecord("photo-placed")
        undoRedo({ vm.photoStickers.value.size }, 1, 2)
    }

    @Test
    fun sealTab_selectRestoreEditDeleteAndLimit() = screen(160) {
        openTab("도장")
        vm.setPhotoSeals(listOf(
            PostcardSealItem(id = "s1", type = SealType.HEART, offset = Offset(60f, 60f)),
            PostcardSealItem(id = "s2", type = SealType.AIR_MAIL, offset = Offset(-86f, 100f))
        ))
        vm.setSelectedSealId("s2"); repeat(10) { tick() }; calmRecord("seal-out-of-bounds")
        click("편집"); repeat(10) { tick() }; click("위치 되돌리기"); assertTrue(vm.photoSeals.value.last().offset!!.x > 0f)
        repeat(6) { tick() }; assertFalse(shows("위치 되돌리기")); calmRecord("seal-restored")
        vm.setSelectedSealId(null); repeat(3) { tick() }
        assertTrue(shows("도장은 최대 2개까지 찍을 수 있어."))
        vm.setSelectedSealId("s2"); repeat(3) { tick() }
        click("삭제"); assertEquals(listOf("s1"), vm.photoSeals.value.map { it.id }); assertEquals("s1", vm.selectedSealId.value)
        undoRedo({ vm.photoSeals.value.size }, 2, 1)
        vm.setSelectedSealId(null); repeat(3) { tick() }
        click("하트 미니 도장"); await("도장을 듦") { shows("도장 찍기") }; repeat(20) { tick() }; calmRecord("seal-aiming")
        click("도장 찍기"); await("찍힘") { vm.photoSeals.value.size == 2 }
        await("찍은 도장이 골라짐") { vm.selectedSealId.value == vm.photoSeals.value.last().id }
        undoRedo({ vm.photoSeals.value.size }, 1, 2)
        // 조준만 하고 탭을 떠나면 아무것도 생기지 않는다.
        vm.setPhotoSeals(emptyList()); vm.setSelectedSealId(null); repeat(3) { tick() }
        click("하트 미니 도장"); await("도장을 듦") { shows("도장 찍기") }
        openTab("사진"); openTab("도장"); assertFalse(shows("도장 찍기")); assertTrue(vm.photoSeals.value.isEmpty())
    }

    @Test
    fun doodleAndTapeDocks_followTheirTabs() = screen(180) {
        assertFalse(shows("형광펜") || shows("테이프 만들기"))
        openTab("낙서"); assertTrue(shows("필기구를 하나 집어 봐"))
        click("형광펜"); assertFalse(shows("필기구를 하나 집어 봐")); repeat(20) { tick() }; calmRecord("doodle-highlighter")
        click("굵게"); repeat(3) { tick() }
        openTab("사진"); assertFalse(shows("형광펜")); openTab("낙서")
        assertFalse("다른 탭을 다녀와도 집은 도구가 남는다", shows("필기구를 하나 집어 봐"))
        repeat(20) { tick() }; calmRecord("doodle-kept")
        vm.setDoodleStrokes(listOf(com.postcardmemory.utils.DoodleStroke(id = "d1", points = listOf(DoodlePoint(.1f, .1f), DoodlePoint(.6f, .7f)), colorArgb = 0xFF252525L, width = com.postcardmemory.utils.DoodleStrokeWidth.THICK)))
        repeat(3) { tick() }; assertTrue(shows("1개"))
        click("전체 지우기"); repeat(3) { tick() }
        if (shows("지우기")) click("지우기")
        await("전체 지움") { vm.doodleStrokes.value.isEmpty() }
        undoRedo({ vm.doodleStrokes.value.size }, 1, 0)

        openTab("테이프"); assertTrue(shows("테이프 만들기"))
        vm.setPhotoMaskingTapes(listOf(MaskingTapeItem(id = "m1", style = MaskingTapeStyle.MINT_CHECK, offset = Offset(50f, 80f))))
        vm.setSelectedMaskingTapeId("m1"); repeat(10) { tick() }; calmRecord("tape-selected")
        click("복제"); await("복제") { vm.photoMaskingTapes.value.size == 2 }
        click("삭제"); await("삭제") { vm.photoMaskingTapes.value.size == 1 }
        undoRedo({ vm.photoMaskingTapes.value.size }, 2, 1)
        openTab("스티커"); assertFalse(shows("테이프 만들기"))
    }

    @Test
    fun photoAndBackgroundTabs_changeAndUndo() = screen(200) {
        openTab("사진"); val start = vm.postcard.value!!
        fun slider(label: String) = allNodes().filter { it.config.getOrNull(SemanticsActions.SetProgress) != null }
            .let { if (label == "크기") it.first() else it[1] }
        fun slide(label: String, value: Float) {
            assertTrue(slider(label).config.getOrNull(SemanticsActions.SetProgress)!!.action!!.invoke(value)); repeat(6) { tick() }
        }
        slide("크기", 90f); val size = vm.postcard.value!!.polaroidPhotoScale; assertTrue(size != start.polaroidPhotoScale)
        slide("블러", 40f); assertTrue(vm.postcard.value!!.photoEdgeBlur != start.photoEdgeBlur); calmRecord("photo-changed")
        click("실행 취소"); await("블러만 되돌림") { vm.postcard.value!!.photoEdgeBlur == start.photoEdgeBlur }
        assertEquals(size, vm.postcard.value!!.polaroidPhotoScale, 0f)
        click("실행 취소"); await("크기까지 되돌림") { vm.postcard.value!!.polaroidPhotoScale == start.polaroidPhotoScale }
        click("다시 실행"); await("다시 실행") { vm.postcard.value!!.polaroidPhotoScale == size }

        openTab("배경")
        vm.commitBackgroundColor(0xFFAACCEEL); await("배경 바뀜") { vm.postcard.value!!.backgroundColorArgb == 0xFFAACCEEL && enabled("공유") }
        repeat(6) { tick() }; calmRecord("background-changed")
        click("배경 실행 취소"); await("배경 되돌림") { vm.postcard.value!!.backgroundColorArgb == start.backgroundColorArgb }
        vm.previewBackgroundColor(0xFF112233L); repeat(3) { tick() }
        openTab("글귀"); assertEquals("탭을 떠나면 임시 색을 버린다", null, vm.backgroundPreview.value)
    }

    @Test
    fun oneShotResults_showOnceAndReset() = screen(220) {
        fun toast(field: String, value: Any, message: String, settled: () -> Boolean) {
            ShadowToast.reset(); force(field, value)
            assertEquals(message, ShadowToast.getTextOfLatestToast()); assertEquals("한 번만", 1, ShadowToast.shownToastCount())
            assertTrue("[$field] 처리 끝", settled())
        }
        toast("_deleteState", PostcardDeleteState.Error("삭제 오류"), "삭제 오류") { vm.deleteState.value !is PostcardDeleteState.Error }
        toast("_futureMailSendState", FutureMailSendState.Error("발송 오류"), "발송 오류") { vm.futureMailSendState.value !is FutureMailSendState.Error }
        toast("_confirmSaveState", ConfirmSaveState.Saved, "꾸미기를 저장했어!") { vm.confirmSaveState.value !is ConfirmSaveState.Saved }
        toast("_confirmSaveState", ConfirmSaveState.Failed, "꾸미기를 저장하지 못했어. 다시 시도해줘.") { vm.confirmSaveState.value !is ConfirmSaveState.Failed }
        toast("_shareState", ShareState.Error("공유 오류"), "공유 오류") { vm.shareState.value is ShareState.Idle }
        force("_backgroundUpdateState", BackgroundUpdateState.Success); assertTrue(vm.backgroundUpdateState.value is BackgroundUpdateState.Idle)
        force("_layoutUpdateState", LayoutUpdateState.Success); assertTrue(vm.layoutUpdateState.value is LayoutUpdateState.Idle)
        assertEquals(0, navigatedBack)
        force("_futureMailSendState", FutureMailSendState.Sent); assertEquals("발송되면 한 번 나간다", 1, navigatedBack)
    }

    @Test
    fun sentPostcard_neverShowsTheEditor() {
        prepareCard = { it.copy(futureMailState = com.postcardmemory.data.FUTURE_MAIL_STATE_SENT, futureMailDeliverAt = 4_102_444_800_000L) }
        ready = { shows("뒤로가기") }
        screen(240) {
            repeat(6) { tick() }
            assertFalse(shows("배경 편집") || shows("공유") || shows("더보기") || shows("꾸미기 완료 저장"))
            val lines = allNodes().map(::text)
            assertTrue("도착 날짜 안내: $lines", lines.any { it.contains("2100년") })
            click("뒤로가기"); await("화면 나가기") { navigatedBack == 1 }
        }
    }
}
