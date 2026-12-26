package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.utils.DoodlePoint
import com.postcardmemory.utils.DoodleStroke
import com.postcardmemory.utils.DoodleStrokeWidth
import com.postcardmemory.utils.PostcardDeletionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration

/**
 * 173일차 선행 테스트: 실제 DetailViewModel의 꾸미기 Undo/Redo 전체(도장·마스킹테이프·낙서·통합 스티커)를
 * 복제 모형 없이 직접 실행해 검증한다. 기존 제품 코드에서 먼저 통과시켜 리팩터링 전후 기준선으로 삼는다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class DecorationUndoRedoViewModelTest {
    @get:Rule val temp = TemporaryFolder()
    private val exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private lateinit var files: File
    private lateinit var cache: File
    private lateinit var photoUri: Uri

    @Before
    fun setUp() {
        files = temp.newFolder()
        cache = temp.newFolder()
        photoUri = Uri.fromFile(temp.newFile("sticker_origin.png").apply { writeText("원본") })
    }

    @After
    fun tearDown() = exit.cancel()

    private fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5))
            if (condition()) return
            Thread.sleep(2)
        }
        fail("대기 실패: $label")
    }

    private fun open(): DetailViewModel {
        val row = Postcard(id = 1, imagePath = "x", title = "엽서")
        val dao = Proxy.newProxyInstance(
            PostcardDao::class.java.classLoader,
            arrayOf(PostcardDao::class.java)
        ) { _, m, _ ->
            when (m.name) {
                "getPostcardById" -> row
                "getAllPostcards", "getFutureMailPostcards" -> flowOf(listOf(row))
                "toString" -> "FakePostcardDao"
                else -> Unit
            }
        } as PostcardDao
        val context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir() = files
            override fun getCacheDir() = cache
        }
        val repo = PostcardRepository(dao)
        val vm = DetailViewModel(repo, PostcardDeletionManager(context, repo), context, exit)
        vm.loadPostcard(1)
        vm.loadStickerSealStateAndAutoRestoreDraft(1)
        val created = DetailViewModel::class.java.getDeclaredField("draftCreatedAtMillis")
            .apply { isAccessible = true }
        await("불러오기") { vm.postcard.value?.id == 1L && created.getLong(vm) != 0L }
        repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5)); Thread.sleep(1) }
        return vm
    }

    private fun seal(i: Int) =
        PostcardSealItem(id = "seal-$i", type = SealType.HEART, offset = Offset(i.toFloat(), 1f))

    private fun tape(i: Int) =
        MaskingTapeItem(id = "tape-$i", style = MaskingTapeStyle.LAVENDER_DOT, offset = Offset(i.toFloat(), 2f))

    private fun stroke(i: Int) = DoodleStroke(
        id = "stroke-$i",
        points = listOf(DoodlePoint(0.1f, 0.2f), DoodlePoint(0.3f, 0.4f)),
        colorArgb = 0xFF222222L,
        width = DoodleStrokeWidth.MEDIUM
    )

    private fun photoSticker(i: Int) = PhotoStickerItem(
        id = "photo-$i",
        originalUri = photoUri,
        displayedUri = photoUri,
        offset = Offset(i.toFloat(), 3f)
    )

    private fun textSticker(i: Int) =
        TextStickerItem(id = "text-$i", text = "글-$i", offset = Offset(i.toFloat(), 4f))

    private fun labelSticker(i: Int) =
        LabelStickerItem(id = "label-$i", text = "LABEL-$i", offset = Offset(i.toFloat(), 5f))

    @Test
    fun emptyHistories_undoAndRedo_keepStateAndIdleDraftStatus() {
        val vm = open()
        assertEquals(DraftSaveStatus.Idle, vm.draftSaveStatus.value)

        vm.undoSealChange(); vm.redoSealChange()
        vm.undoMaskingTapeChange(); vm.redoMaskingTapeChange()
        vm.undoDoodleChange(); vm.redoDoodleChange()
        vm.undoStickerChange(); vm.redoStickerChange()
        vm.undoTextStickerChange(); vm.redoTextStickerChange()
        vm.undoLabelStickerChange(); vm.redoLabelStickerChange()

        assertEquals(DraftSaveStatus.Idle, vm.draftSaveStatus.value)
        assertFalse(vm.canUndoSeal.value); assertFalse(vm.canRedoSeal.value)
        assertFalse(vm.canUndoMaskingTape.value); assertFalse(vm.canRedoMaskingTape.value)
        assertFalse(vm.canUndoDoodle.value); assertFalse(vm.canRedoDoodle.value)
        assertFalse(vm.canUndoSticker.value); assertFalse(vm.canRedoSticker.value)
    }

    @Test
    fun seal_undoRedo_restoresItemsSelectionLimitAndSchedulesAutosave() {
        val vm = open()
        val states = mutableListOf(vm.photoSeals.value)

        repeat(5) { i ->
            vm.recordSealSnapshotForUndo()
            vm.setPhotoSeals(vm.photoSeals.value + seal(i))
            vm.setSelectedSealId("seal-$i")
            states += vm.photoSeals.value
        }

        assertTrue(vm.canUndoSeal.value)
        assertFalse(vm.canRedoSeal.value)

        for (i in 4 downTo 0) {
            vm.undoSealChange()
            assertEquals(states[i], vm.photoSeals.value)
            assertEquals(if (i == 0) null else "seal-${i - 1}", vm.selectedSealId.value)
            assertEquals(DraftSaveStatus.PendingChanges, vm.draftSaveStatus.value)
        }
        assertFalse(vm.canUndoSeal.value)
        assertTrue(vm.canRedoSeal.value)

        for (i in 1..5) {
            vm.redoSealChange()
            assertEquals(states[i], vm.photoSeals.value)
            assertEquals("seal-${i - 1}", vm.selectedSealId.value)
        }
        assertFalse(vm.canRedoSeal.value)

        // Undo 뒤 새 편집은 redo 기록을 비운다.
        vm.undoSealChange()
        assertTrue(vm.canRedoSeal.value)
        vm.recordSealSnapshotForUndo()
        vm.setPhotoSeals(vm.photoSeals.value + seal(99))
        assertFalse(vm.canRedoSeal.value)

        // 50건 상한 확인
        val vmLimit = open()
        repeat(SEAL_HISTORY_LIMIT + 5) { i ->
            vmLimit.recordSealSnapshotForUndo()
            vmLimit.setPhotoSeals(vmLimit.photoSeals.value + seal(i))
        }
        var undoCount = 0
        while (vmLimit.canUndoSeal.value) {
            vmLimit.undoSealChange()
            undoCount++
        }
        assertEquals(SEAL_HISTORY_LIMIT, undoCount)
        assertEquals((0 until 5).map(::seal), vmLimit.photoSeals.value)
    }

    @Test
    fun maskingTape_undoRedo_restoresItemsSelectionLimitAndSchedulesAutosave() {
        val vm = open()
        val states = mutableListOf(vm.photoMaskingTapes.value)

        repeat(4) { i ->
            vm.addPlacedMaskingTape(tape(i))
            states += vm.photoMaskingTapes.value
        }

        for (i in 3 downTo 0) {
            vm.undoMaskingTapeChange()
            assertEquals(states[i], vm.photoMaskingTapes.value)
            assertEquals(if (i == 0) null else "tape-${i - 1}", vm.selectedMaskingTapeId.value)
            assertEquals(DraftSaveStatus.PendingChanges, vm.draftSaveStatus.value)
        }
        assertFalse(vm.canUndoMaskingTape.value)
        assertTrue(vm.canRedoMaskingTape.value)

        for (i in 1..4) {
            vm.redoMaskingTapeChange()
            assertEquals(states[i], vm.photoMaskingTapes.value)
            assertEquals("tape-${i - 1}", vm.selectedMaskingTapeId.value)
        }
        assertFalse(vm.canRedoMaskingTape.value)

        // 50건 상한 확인
        val vmLimit = open()
        repeat(MASKING_TAPE_HISTORY_LIMIT + 4) { i ->
            vmLimit.addPlacedMaskingTape(tape(i))
        }
        var undoCount = 0
        while (vmLimit.canUndoMaskingTape.value) {
            vmLimit.undoMaskingTapeChange()
            undoCount++
        }
        assertEquals(MASKING_TAPE_HISTORY_LIMIT, undoCount)
        assertEquals((0 until 4).map(::tape), vmLimit.photoMaskingTapes.value)
    }

    @Test
    fun doodle_undoRedo_restoresStrokesLimitAndSchedulesAutosave() {
        val vm = open()
        val states = mutableListOf(vm.doodleStrokes.value)

        repeat(4) { i ->
            vm.recordDoodleSnapshotForUndo()
            vm.setDoodleStrokes(vm.doodleStrokes.value + stroke(i))
            states += vm.doodleStrokes.value
        }

        for (i in 3 downTo 0) {
            vm.undoDoodleChange()
            assertEquals(states[i], vm.doodleStrokes.value)
            assertEquals(DraftSaveStatus.PendingChanges, vm.draftSaveStatus.value)
        }
        assertFalse(vm.canUndoDoodle.value)
        assertTrue(vm.canRedoDoodle.value)

        for (i in 1..4) {
            vm.redoDoodleChange()
            assertEquals(states[i], vm.doodleStrokes.value)
        }
        assertFalse(vm.canRedoDoodle.value)

        val vmLimit = open()
        repeat(DOODLE_HISTORY_LIMIT + 3) { i ->
            vmLimit.recordDoodleSnapshotForUndo()
            vmLimit.setDoodleStrokes(vmLimit.doodleStrokes.value + stroke(i))
        }
        var undoCount = 0
        while (vmLimit.canUndoDoodle.value) {
            vmLimit.undoDoodleChange()
            undoCount++
        }
        assertEquals(DOODLE_HISTORY_LIMIT, undoCount)
        assertEquals((0 until 3).map(::stroke), vmLimit.doodleStrokes.value)
    }

    @Test
    fun unifiedStickerHistory_isSharedAcrossPhotoTextLabel_andIndependentFromSealTapeDoodle() {
        val vm = open()

        // 스티커 3종 순서대로 편집 (사진 → 텍스트 → 라벨)
        vm.addPlacedPhotoSticker(photoSticker(0))
        vm.recordTextStickerSnapshotForUndo()
        vm.setTextStickers(listOf(textSticker(0)))
        vm.setSelectedTextStickerId("text-0")
        vm.recordLabelStickerSnapshotForUndo()
        vm.setLabelStickers(listOf(labelSticker(0)))
        vm.setSelectedLabelStickerId("label-0")

        // 다른 3종도 각각 편집
        vm.recordSealSnapshotForUndo(); vm.setPhotoSeals(listOf(seal(0)))
        vm.addPlacedMaskingTape(tape(0))
        vm.recordDoodleSnapshotForUndo(); vm.setDoodleStrokes(listOf(stroke(0)))

        // 텍스트·라벨 canUndo/canRedo는 통합 스티커와 동일
        assertTrue(vm.canUndoSticker.value)
        assertTrue(vm.canUndoTextSticker.value)
        assertTrue(vm.canUndoLabelSticker.value)

        // 통합 스티커 Undo 3회 → 라벨 → 텍스트 → 사진 순서로 역순 복원, 도장·테이프·낙서는 무영향
        vm.undoLabelStickerChange()
        assertTrue(vm.labelStickers.value.isEmpty())
        assertEquals(1, vm.textStickers.value.size)
        assertEquals(1, vm.photoStickers.value.size)

        vm.undoTextStickerChange()
        assertTrue(vm.textStickers.value.isEmpty())
        assertEquals(1, vm.photoStickers.value.size)

        vm.undoStickerChange()
        assertTrue(vm.photoStickers.value.isEmpty())
        assertFalse(vm.canUndoSticker.value)
        assertTrue(vm.canRedoSticker.value)

        // 도장·테이프·낙서 상태와 이력은 그대로
        assertEquals(1, vm.photoSeals.value.size); assertTrue(vm.canUndoSeal.value)
        assertEquals(1, vm.photoMaskingTapes.value.size); assertTrue(vm.canUndoMaskingTape.value)
        assertEquals(1, vm.doodleStrokes.value.size); assertTrue(vm.canUndoDoodle.value)

        // 도장만 되돌려도 테이프·낙서·스티커 Redo는 그대로
        vm.undoSealChange()
        assertTrue(vm.photoSeals.value.isEmpty())
        assertTrue(vm.canRedoSticker.value)
        assertEquals(1, vm.photoMaskingTapes.value.size)
        assertEquals(1, vm.doodleStrokes.value.size)
    }

    @Test
    fun confirmSaveSuccess_clearsAllHistories_andFailurePreservesThem() {
        val vm = open()

        // 4종 모두 편집 + 누끼 원본이 없는 스티커를 넣어 첫 완료 저장 실패 유도
        val brokenCutoutSticker = PhotoStickerItem(
            id = "broken",
            originalUri = photoUri,
            displayedUri = Uri.fromFile(File(cache, "photo_stickers/missing.png")),
            removedBgUri = Uri.fromFile(File(cache, "photo_stickers/missing.png")),
            isBackgroundRemoved = true
        )
        vm.addPlacedPhotoSticker(brokenCutoutSticker)
        vm.recordSealSnapshotForUndo(); vm.setPhotoSeals(listOf(seal(0)))
        vm.addPlacedMaskingTape(tape(0))
        vm.recordDoodleSnapshotForUndo(); vm.setDoodleStrokes(listOf(stroke(0)))

        vm.saveEditsAndClearDraft(1)
        await("완료 저장 실패") { vm.confirmSaveState.value is ConfirmSaveState.Failed }
        assertTrue("실패 시 스티커 이력 유지", vm.canUndoSticker.value)
        assertTrue("실패 시 도장 이력 유지", vm.canUndoSeal.value)
        assertTrue("실패 시 테이프 이력 유지", vm.canUndoMaskingTape.value)
        assertTrue("실패 시 낙서 이력 유지", vm.canUndoDoodle.value)

        // 정상 스티커로 교체 후 완료 저장 성공 → 모든 장식 이력 초기화
        vm.acknowledgeConfirmSaveResult()
        vm.setPhotoStickers(listOf(photoSticker(1)))
        vm.saveEditsAndClearDraft(1)
        await("완료 저장 성공") { vm.confirmSaveState.value is ConfirmSaveState.Saved }

        assertFalse(vm.canUndoSticker.value); assertFalse(vm.canRedoSticker.value)
        assertFalse(vm.canUndoSeal.value); assertFalse(vm.canRedoSeal.value)
        assertFalse(vm.canUndoMaskingTape.value); assertFalse(vm.canRedoMaskingTape.value)
        assertFalse(vm.canUndoDoodle.value); assertFalse(vm.canRedoDoodle.value)
        assertEquals(listOf("photo-1"), vm.photoStickers.value.map { it.id })
        assertEquals(listOf("seal-0"), vm.photoSeals.value.map { it.id })

        // 저장 이후 새 편집은 새 이력으로 시작해 저장 직전 상태로만 돌아감
        vm.recordSealSnapshotForUndo()
        vm.setPhotoSeals(vm.photoSeals.value + seal(1))
        vm.undoSealChange()
        assertEquals(listOf("seal-0"), vm.photoSeals.value.map { it.id })
        assertFalse(vm.canUndoSeal.value)
    }

    @Test
    fun revertToConfirmedState_restoresBaselineAndClearsAllHistories() {
        val vm = open()
        vm.addPlacedPhotoSticker(photoSticker(0))
        vm.recordSealSnapshotForUndo(); vm.setPhotoSeals(listOf(seal(0)))
        vm.saveEditsAndClearDraft(1)
        await("기준 저장") { vm.confirmSaveState.value is ConfirmSaveState.Saved }

        // 기준 저장 뒤 추가 편집
        vm.addPlacedPhotoSticker(photoSticker(1))
        vm.recordSealSnapshotForUndo(); vm.setPhotoSeals(vm.photoSeals.value + seal(1))
        vm.addPlacedMaskingTape(tape(0))
        vm.recordDoodleSnapshotForUndo(); vm.setDoodleStrokes(listOf(stroke(0)))
        assertTrue(vm.canUndoSticker.value && vm.canUndoSeal.value && vm.canUndoMaskingTape.value && vm.canUndoDoodle.value)

        vm.revertToConfirmedState()
        await("원래대로 정리") { vm.draftSaveStatus.value is DraftSaveStatus.Idle }

        assertEquals(listOf("photo-0"), vm.photoStickers.value.map { it.id })
        assertEquals(listOf("seal-0"), vm.photoSeals.value.map { it.id })
        assertTrue(vm.photoMaskingTapes.value.isEmpty())
        assertTrue(vm.doodleStrokes.value.isEmpty())
        assertNull(vm.selectedStickerId.value)
        assertNull(vm.selectedSealId.value)
        assertFalse(vm.canUndoSticker.value); assertFalse(vm.canRedoSticker.value)
        assertFalse(vm.canUndoSeal.value); assertFalse(vm.canRedoSeal.value)
        assertFalse(vm.canUndoMaskingTape.value); assertFalse(vm.canRedoMaskingTape.value)
        assertFalse(vm.canUndoDoodle.value); assertFalse(vm.canRedoDoodle.value)
    }
}
