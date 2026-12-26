package com.postcardmemory.ui.detail

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File

/**
 * 173일차 선행 테스트: DetailScreen 캔버스·제스처·플립 분리 전 실제 DetailScreen에
 * MotionEvent와 클릭을 보내 낙서 그리기/지우개, 붙은 테이프 드래그, 사진 스티커 2손가락
 * 확대·회전, 앞/뒤 플립의 현재 동작을 고정한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class DetailScreenCanvasGestureRegressionTest : DetailScreenIntegrationHarness() {
    /** 390x844 화면에서 엽서 미리보기의 왼쪽 위. */
    private val card = Offset(55f, 116f)

    private fun openTab(label: String) {
        click("$label 편집")
        repeat(8) { tick() }
    }

    private fun gesture(vararg steps: Pair<Int, List<Offset>>) {
        val start = SystemClock.uptimeMillis()
        for ((action, points) in steps) {
            val props = Array(points.size) { i ->
                MotionEvent.PointerProperties().apply {
                    id = i
                    toolType = MotionEvent.TOOL_TYPE_FINGER
                }
            }
            val coords = Array(points.size) { i ->
                MotionEvent.PointerCoords().apply {
                    x = card.x + points[i].x
                    y = card.y + points[i].y
                    pressure = 1f
                    size = 1f
                }
            }
            MotionEvent.obtain(
                start,
                SystemClock.uptimeMillis(),
                action,
                points.size,
                props,
                coords,
                0,
                0,
                1f,
                1f,
                0,
                0,
                0,
                0
            ).also {
                root.dispatchTouchEvent(it)
                it.recycle()
            }
            tick(16)
        }
        repeat(5) { tick() }
    }

    private fun drag(from: Offset, by: Offset) = gesture(
        MotionEvent.ACTION_DOWN to listOf(from),
        MotionEvent.ACTION_MOVE to listOf(from + by * 0.25f),
        MotionEvent.ACTION_MOVE to listOf(from + by * 0.5f),
        MotionEvent.ACTION_MOVE to listOf(from + by * 0.75f),
        MotionEvent.ACTION_MOVE to listOf(from + by),
        MotionEvent.ACTION_UP to listOf(from + by)
    )

    @Test
    fun doodle_drawFreehandUndoRedo_andEraserRemovesStroke() = screen(500) {
        openTab("낙서")
        // 필기구를 집지 않은 상태에서는 드래그해도 획이 생기지 않고 뒤의 사진도 움직이지 않는다.
        val beforePhotoX = vm.postcard.value!!.polaroidPhotoOffsetX
        drag(Offset(80f, 90f), Offset(90f, 40f))
        assertTrue(vm.doodleStrokes.value.isEmpty())
        assertEquals(beforePhotoX, vm.postcard.value!!.polaroidPhotoOffsetX, 0f)

        // 형광펜을 집고 자유곡선 드래그 → 획 1개 생성 + Undo/Redo
        click("형광펜")
        repeat(10) { tick() }
        drag(Offset(80f, 100f), Offset(100f, 40f))
        assertEquals(1, vm.doodleStrokes.value.size)
        assertTrue(vm.doodleStrokes.value.single().points.size >= 2)
        assertEquals(beforePhotoX, vm.postcard.value!!.polaroidPhotoOffsetX, 0f)

        await("낙서 실행 취소 켜짐") { enabled("실행 취소") }
        click("실행 취소")
        assertTrue(vm.doodleStrokes.value.isEmpty())
        click("다시 실행")
        assertEquals(1, vm.doodleStrokes.value.size)

        // 지우개로 같은 경로를 문지르면 획이 지워지고 Undo로 복구된다.
        click("지우개")
        repeat(10) { tick() }
        drag(Offset(80f, 100f), Offset(100f, 40f))
        assertTrue(vm.doodleStrokes.value.isEmpty())
        click("실행 취소")
        assertEquals(1, vm.doodleStrokes.value.size)
    }

    @Test
    fun placedMaskingTape_dragMovesTapeOnly_andUndoRestores() = screen(520) {
        vm.setPhotoMaskingTapes(
            listOf(
                MaskingTapeItem(
                    id = "tape-1",
                    style = MaskingTapeStyle.MINT_CHECK,
                    offset = Offset(40f, 80f)
                )
            )
        )
        openTab("테이프")
        val beforeOffset = vm.photoMaskingTapes.value.single().offset!!
        val beforePhotoX = vm.postcard.value!!.polaroidPhotoOffsetX

        drag(Offset(100f, 100f), Offset(40f, 35f))

        val movedOffset = vm.photoMaskingTapes.value.single().offset!!
        assertTrue("테이프가 드래그 방향으로 이동한다: $beforeOffset -> $movedOffset", movedOffset.x > beforeOffset.x + 15f)
        assertEquals("뒤의 사진은 움직이지 않는다", beforePhotoX, vm.postcard.value!!.polaroidPhotoOffsetX, 0f)
        assertEquals("tape-1", vm.selectedMaskingTapeId.value)

        await("테이프 실행 취소 켜짐") { enabled("실행 취소") }
        click("실행 취소")
        assertEquals(beforeOffset, vm.photoMaskingTapes.value.single().offset)
    }

    @Test
    fun photoSticker_twoFingerPinchScalesAndRotates_withoutMovingPhoto() = screen(540) {
        val file = File(files, "sticker_pinch.png")
        Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply {
            eraseColor(0xFFDD8844.toInt())
            file.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
            recycle()
        }
        val uri = Uri.fromFile(file)
        vm.setPhotoStickers(
            listOf(
                PhotoStickerItem(
                    id = "p-pinch",
                    originalUri = uri,
                    displayedUri = uri,
                    offset = Offset(60f, 60f),
                    scale = 1f,
                    rotationDegrees = 0f
                )
            )
        )
        openTab("스티커")
        val beforePhotoZoom = vm.postcard.value!!.polaroidPhotoZoom
        val center = Offset(120f, 120f)
        val p1Start = center + Offset(-20f, 0f)
        val p2Start = center + Offset(20f, 0f)
        val p1Mid = center + Offset(-30f, -15f)
        val p2Mid = center + Offset(30f, 15f)
        val p1End = center + Offset(-45f, -35f)
        val p2End = center + Offset(45f, 35f)

        val down2 = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val up2 = MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        gesture(
            MotionEvent.ACTION_DOWN to listOf(p1Start),
            down2 to listOf(p1Start, p2Start),
            MotionEvent.ACTION_MOVE to listOf(p1Mid, p2Mid),
            MotionEvent.ACTION_MOVE to listOf(p1End, p2End),
            up2 to listOf(p1End, p2End),
            MotionEvent.ACTION_UP to listOf(p1End)
        )

        val updated = vm.photoStickers.value.single()
        assertTrue("두 손가락 벌리기로 스티커 크기가 커진다: ${updated.scale}", updated.scale > 1.2f)
        assertNotEquals("두 손가락 회전이 반영된다", 0f, updated.rotationDegrees)
        assertEquals("뒤의 사진 확대는 변하지 않는다", beforePhotoZoom, vm.postcard.value!!.polaroidPhotoZoom, 0f)

        await("스티커 실행 취소 켜짐") { enabled("실행 취소") }
        click("실행 취소")
        assertEquals(1f, vm.photoStickers.value.single().scale, 0.0001f)
        assertEquals(0f, vm.photoStickers.value.single().rotationDegrees, 0.0001f)
    }

    @Test
    fun flipButton_togglesBetweenFrontAndBackFace() = screen(560) {
        assertTrue(shows("뒷면으로 뒤집기"))
        click("뒷면으로 뒤집기")
        repeat(60) { tick(20) }
        assertTrue(shows("앞면으로 뒤집기"))
        assertFalse(shows("뒷면으로 뒤집기"))

        click("앞면으로 뒤집기")
        repeat(60) { tick(20) }
        assertTrue(shows("뒷면으로 뒤집기"))
    }

    private fun twoFingerTransform(
        startA: Offset,
        startB: Offset,
        midA: Offset,
        midB: Offset,
        endA: Offset,
        endB: Offset
    ) {
        val down2 = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val up2 = MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        gesture(
            MotionEvent.ACTION_DOWN to listOf(startA),
            down2 to listOf(startA, startB),
            MotionEvent.ACTION_MOVE to listOf(midA, midB),
            MotionEvent.ACTION_MOVE to listOf(endA, endB),
            up2 to listOf(endA, endB),
            MotionEvent.ACTION_UP to listOf(endA)
        )
    }

    @Test
    fun controlsDisabled_blocksPlacedDecorationsAndDoodleInput_andResumesWhenEnabled() = screen(580) {
        val file = File(files, "guard_sticker.png")
        Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply {
            eraseColor(0xFFCC7744.toInt())
            file.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
            recycle()
        }
        val uri = Uri.fromFile(file)
        val photoInitial = Offset(80f, 80f)
        val textInitial = Offset(90f, 90f)
        val labelInitial = Offset(80f, 150f)
        val tapeInitial = Offset(50f, 90f)
        val sealInitial = Offset(90f, 90f)

        vm.setPhotoStickers(
            listOf(PhotoStickerItem(id = "p-guard", originalUri = uri, displayedUri = uri, offset = photoInitial))
        )
        vm.setPhotoMaskingTapes(
            listOf(MaskingTapeItem(id = "t-guard", style = MaskingTapeStyle.MINT_CHECK, offset = tapeInitial))
        )
        vm.setPhotoSeals(
            listOf(PostcardSealItem(id = "s-guard", type = SealType.CIRCLE_POSTMARK, offset = sealInitial))
        )

        // 저장 중(controlsEnabled = false) 상태에서 사진 스티커 드래그 차단
        openTab("스티커")
        force("_confirmSaveState", ConfirmSaveState.Saving)
        drag(Offset(130f, 130f), Offset(40f, 30f))
        assertEquals("저장 중 사진 스티커 이동 차단", photoInitial, vm.photoStickers.value.single().offset)

        // 글자·라벨 스티커도 저장 중 이동 차단
        vm.setPhotoStickers(emptyList())
        vm.setTextStickers(listOf(TextStickerItem(id = "txt-guard", text = "가드테스트", offset = textInitial)))
        vm.setLabelStickers(listOf(LabelStickerItem(id = "lbl-guard", text = "LABEL", offset = labelInitial)))
        repeat(6) { tick() }
        drag(Offset(125f, 105f), Offset(40f, 30f))
        drag(Offset(125f, 165f), Offset(40f, 30f))
        assertEquals("저장 중 글자 스티커 이동 차단", textInitial, vm.textStickers.value.single().offset)
        assertEquals("저장 중 라벨 스티커 이동 차단", labelInitial, vm.labelStickers.value.single().offset)

        // 테이프 탭 저장 중 이동 차단
        force("_confirmSaveState", ConfirmSaveState.Idle)
        openTab("테이프")
        force("_confirmSaveState", ConfirmSaveState.Saving)
        drag(Offset(110f, 110f), Offset(40f, 30f))
        assertEquals("저장 중 마스킹테이프 이동 차단", tapeInitial, vm.photoMaskingTapes.value.single().offset)

        // 도장 탭 저장 중 이동 차단
        force("_confirmSaveState", ConfirmSaveState.Idle)
        openTab("도장")
        force("_confirmSaveState", ConfirmSaveState.Saving)
        drag(Offset(130f, 130f), Offset(40f, 30f))
        assertEquals("저장 중 도장 이동 차단", sealInitial, vm.photoSeals.value.single().offset)

        // 낙서 탭: 형광펜을 집은 뒤 저장 중이 되면 그리기가 차단되고, 저장이 끝나면 정상 재개
        force("_confirmSaveState", ConfirmSaveState.Idle)
        openTab("낙서")
        click("형광펜")
        repeat(8) { tick() }
        force("_confirmSaveState", ConfirmSaveState.Saving)
        drag(Offset(80f, 100f), Offset(100f, 40f))
        assertTrue("저장 중 낙서 입력 차단", vm.doodleStrokes.value.isEmpty())

        force("_confirmSaveState", ConfirmSaveState.Idle)
        drag(Offset(80f, 100f), Offset(100f, 40f))
        assertEquals("저장 종료 후 낙서 입력 정상 재개", 1, vm.doodleStrokes.value.size)
    }

    @Test
    fun flipAnimationInProgress_blocksFrontStickerDrag() = screen(600) {
        val initialOffset = Offset(80f, 90f)
        vm.setTextStickers(
            listOf(TextStickerItem(id = "txt-flip", text = "뒤집기차단", offset = initialOffset))
        )
        openTab("스티커")

        // 앞→뒤 800ms 뒤집기 애니메이션 시작 직후(160ms 경과) 앞면 스티커를 끌어도 움직이면 안 된다.
        click("뒷면으로 뒤집기")
        repeat(4) { tick(16) }
        drag(Offset(120f, 105f), Offset(50f, 35f))
        assertEquals(
            "뒤집기 애니메이션 중 앞면 스티커 조작 차단",
            initialOffset,
            vm.textStickers.value.single().offset
        )
    }

    @Test
    fun textAndLabelStickers_twoFingerTransform_suppressesPan_andLabelKeepsFixedScale() = screen(620) {
        val textInitial = Offset(70f, 70f)
        val labelInitial = Offset(70f, 160f)
        vm.setTextStickers(
            listOf(
                TextStickerItem(
                    id = "txt-multi",
                    text = "회전테스트",
                    offset = textInitial,
                    scale = 1.5f,
                    rotationDegrees = 0f
                )
            )
        )
        vm.setLabelStickers(
            listOf(
                LabelStickerItem(
                    id = "lbl-multi",
                    text = "LABEL-ROT",
                    offset = labelInitial,
                    scale = 1f,
                    rotationDegrees = 0f
                )
            )
        )
        openTab("스티커")

        // 글자 스티커 위에서 두 손가락이 회전+확대하면서 무게중심도 (+30, +20) 이동
        val textCenter = Offset(130f, 95f)
        twoFingerTransform(
            startA = textCenter + Offset(-22f, 0f),
            startB = textCenter + Offset(22f, 0f),
            midA = textCenter + Offset(-10f, -20f) + Offset(15f, 10f),
            midB = textCenter + Offset(10f, 20f) + Offset(15f, 10f),
            endA = textCenter + Offset(0f, -35f) + Offset(30f, 20f),
            endB = textCenter + Offset(0f, 35f) + Offset(30f, 20f)
        )
        val updatedText = vm.textStickers.value.single()
        assertNotEquals("글자 스티커 두 손가락 회전 반영", 0f, updatedText.rotationDegrees)
        assertEquals("글자 스티커 두 손가락 조작 중 위치 밀림 금지", textInitial, updatedText.offset)

        // 라벨 스티커 위에서 두 손가락이 회전+벌리기하면서 무게중심도 (+30, +20) 이동
        val labelCenter = Offset(125f, 178f)
        twoFingerTransform(
            startA = labelCenter + Offset(-22f, 0f),
            startB = labelCenter + Offset(22f, 0f),
            midA = labelCenter + Offset(-12f, -18f) + Offset(15f, 10f),
            midB = labelCenter + Offset(12f, 18f) + Offset(15f, 10f),
            endA = labelCenter + Offset(0f, -32f) + Offset(30f, 20f),
            endB = labelCenter + Offset(0f, 32f) + Offset(30f, 20f)
        )
        val updatedLabel = vm.labelStickers.value.single()
        assertNotEquals("라벨 스티커 두 손가락 회전 반영", 0f, updatedLabel.rotationDegrees)
        assertEquals("라벨 스티커 고정 크기 유지", 1f, updatedLabel.scale, 0.0001f)
        assertEquals("라벨 스티커 두 손가락 조작 중 위치 밀림 금지", labelInitial, updatedLabel.offset)
    }

    @Test
    fun placedSeal_dragCancelledOutsideBounds_correctsToMinimumVisibility() = screen(640) {
        val sealInitial = Offset(100f, 100f)
        vm.setPhotoSeals(
            listOf(PostcardSealItem(id = "s-cancel", type = SealType.CIRCLE_POSTMARK, offset = sealInitial))
        )
        openTab("도장")

        // 도장을 엽서 바깥으로 끌어낸 뒤 손을 떼지 않은 상태에서 입력을 차단(제스처 강제 취소)한다.
        val from = Offset(145f, 145f)
        val farOut = Offset(420f, 420f)
        gesture(
            MotionEvent.ACTION_DOWN to listOf(from),
            MotionEvent.ACTION_MOVE to listOf(from + Offset(100f, 100f)),
            MotionEvent.ACTION_MOVE to listOf(farOut)
        )
        val draggedOut = vm.photoSeals.value.single().offset!!
        assertTrue("드래그 중에는 자유롭게 가장자리 밖으로 이동: $draggedOut", draggedOut.x > 260f)

        // 손을 떼지 않은 상태에서 저장 진입으로 pointerInput이 취소되면 최소 가시 영역으로 보정돼야 한다.
        force("_confirmSaveState", ConfirmSaveState.Saving)
        val corrected = vm.photoSeals.value.single().offset!!
        assertTrue(
            "취소된 도장 드래그도 최소 가시 영역 안으로 보정돼야 한다: before=$draggedOut after=$corrected",
            corrected.x < draggedOut.x - 10f && corrected.y < draggedOut.y - 10f
        )
    }
}
