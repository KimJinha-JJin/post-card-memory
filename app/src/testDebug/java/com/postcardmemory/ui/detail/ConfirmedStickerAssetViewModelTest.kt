package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.utils.PostcardDeletionManager
import com.postcardmemory.utils.PostcardDraftStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
 * 173일차 선행 테스트: 실제 DetailViewModel과 임시 디렉터리의 실제 파일로
 * 확정 스티커 원본·누끼 및 마스킹테이프 사진의 지연 삭제·확정 기준선 보호를 직접 검증한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class ConfirmedStickerAssetViewModelTest {
    @get:Rule val temp = TemporaryFolder()
    private val exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private lateinit var files: File
    private lateinit var cache: File
    private lateinit var context: ContextWrapper

    @Before
    fun setUp() {
        files = temp.newFolder()
        cache = temp.newFolder()
        context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir() = files
            override fun getCacheDir() = cache
        }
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

    private fun settleIo() {
        repeat(40) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))
            Thread.sleep(2)
        }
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
        val repo = PostcardRepository(dao)
        val vm = DetailViewModel(repo, PostcardDeletionManager(context, repo), context, exit)
        vm.loadPostcard(1)
        vm.loadStickerSealStateAndAutoRestoreDraft(1)
        val created = DetailViewModel::class.java.getDeclaredField("draftCreatedAtMillis")
            .apply { isAccessible = true }
        await("불러오기") { vm.postcard.value?.id == 1L && created.getLong(vm) != 0L }
        settleIo()
        return vm
    }

    private fun save(vm: DetailViewModel, expected: ConfirmSaveState) {
        vm.acknowledgeConfirmSaveResult()
        vm.saveEditsAndClearDraft(1)
        await("완료 저장 $expected") { vm.confirmSaveState.value !is ConfirmSaveState.Saving }
        assertEquals(expected, vm.confirmSaveState.value)
        settleIo()
    }

    private fun stickerOriginalFile(name: String): File =
        File(files, "sticker_originals/1/$name.jpg").apply {
            parentFile!!.mkdirs()
            writeText("original-$name")
        }

    private fun cacheCutoutFile(name: String): File =
        File(cache, "photo_stickers/$name.png").apply {
            parentFile!!.mkdirs()
            writeText("cutout-$name")
        }

    private fun confirmedCutoutFile(id: String): File =
        File(files, "sticker_bgs/1/$id.png")

    private fun tapePhotoFile(name: String): File =
        File(files, "masking_tape_photos/1/$name.jpg").apply {
            parentFile!!.mkdirs()
            writeText("tape-$name")
        }

    private fun deleteStickerLikeUi(vm: DetailViewModel, targetId: String) {
        val target = vm.photoStickers.value.first { it.id == targetId }
        val remaining = vm.photoStickers.value.filterNot { it.id == targetId }
        vm.recordStickerSnapshotForUndo()
        vm.setPhotoStickers(remaining)
        vm.deleteStickerCacheUri(target.removedBgUri)
        vm.deleteStickerOriginalIfUnreferenced(target.originalUri, remaining)
    }

    @Test
    fun deleteConfirmedSticker_thenUndo_andRedo_keepsConfirmedOriginalAndCutoutFiles() {
        val vm = open()
        val origX = stickerOriginalFile("x")
        val cutX = cacheCutoutFile("x")
        val origY = stickerOriginalFile("y")
        val sx = PhotoStickerItem(
            id = "x",
            originalUri = Uri.fromFile(origX),
            displayedUri = Uri.fromFile(cutX),
            removedBgUri = Uri.fromFile(cutX),
            isBackgroundRemoved = true
        )
        val sy = PhotoStickerItem(
            id = "y",
            originalUri = Uri.fromFile(origY),
            displayedUri = Uri.fromFile(origY)
        )
        vm.setPhotoStickers(listOf(sx, sy))
        save(vm, ConfirmSaveState.Saved)
        val confirmedX = confirmedCutoutFile("x")
        assertTrue(origX.exists())
        assertTrue(confirmedX.exists())

        deleteStickerLikeUi(vm, "x")
        settleIo()
        assertTrue("삭제 직후 undo 참조로 원본 유지", origX.exists())
        assertTrue("삭제 직후 undo 참조로 확정 누끼 유지", confirmedX.exists())

        vm.undoStickerChange()
        settleIo()
        assertEquals(listOf("x", "y"), vm.photoStickers.value.map { it.id })
        assertTrue(origX.exists())
        assertTrue(confirmedX.exists())

        vm.redoStickerChange()
        settleIo()
        assertEquals(listOf("y"), vm.photoStickers.value.map { it.id })
        assertTrue("redo 뒤에도 확정 기준선·undo로 원본 유지", origX.exists())
        assertTrue("redo 뒤에도 확정 기준선·undo로 누끼 유지", confirmedX.exists())
    }

    @Test
    fun deleteConfirmedSticker_thenHistoryOverflow_keepsConfirmedFilesUntilNextConfirmSave() {
        val vm = open()
        val origX = stickerOriginalFile("x")
        val cutX = cacheCutoutFile("x")
        val origY = stickerOriginalFile("y")
        vm.setPhotoStickers(
            listOf(
                PhotoStickerItem(
                    id = "x",
                    originalUri = Uri.fromFile(origX),
                    displayedUri = Uri.fromFile(cutX),
                    removedBgUri = Uri.fromFile(cutX),
                    isBackgroundRemoved = true
                ),
                PhotoStickerItem(
                    id = "y",
                    originalUri = Uri.fromFile(origY),
                    displayedUri = Uri.fromFile(origY)
                )
            )
        )
        save(vm, ConfirmSaveState.Saved)
        val confirmedX = confirmedCutoutFile("x")

        deleteStickerLikeUi(vm, "x")
        // 51회 편집으로 삭제 전 기록이 undo 스택에서 완전히 밀려나게 한다.
        repeat(STICKER_HISTORY_LIMIT + 2) { step ->
            vm.recordStickerSnapshotForUndo()
            vm.setPhotoStickers(
                vm.photoStickers.value.map {
                    if (it.id == "y") it.copy(offset = Offset(step.toFloat(), 0f)) else it
                }
            )
        }
        settleIo()

        assertTrue("undo 오버플로 뒤에도 확정 기준선 원본 보존", origX.exists())
        assertTrue("undo 오버플로 뒤에도 확정 기준선 누끼 보존", confirmedX.exists())

        // 다음 완료 저장 성공 시에만 탈락한 x의 원본·확정 누끼가 정리된다.
        save(vm, ConfirmSaveState.Saved)
        await("확정 저장 뒤 탈락 파일 정리") { !origX.exists() && !confirmedX.exists() }
        assertTrue("남은 스티커 y의 원본은 보존", origY.exists())
    }

    @Test
    fun deleteConfirmedSticker_thenFailedConfirmSave_keepsConfirmedFiles() {
        val vm = open()
        val origX = stickerOriginalFile("x")
        val cutX = cacheCutoutFile("x")
        val origY = stickerOriginalFile("y")
        vm.setPhotoStickers(
            listOf(
                PhotoStickerItem(
                    id = "x",
                    originalUri = Uri.fromFile(origX),
                    displayedUri = Uri.fromFile(cutX),
                    removedBgUri = Uri.fromFile(cutX),
                    isBackgroundRemoved = true
                ),
                PhotoStickerItem(
                    id = "y",
                    originalUri = Uri.fromFile(origY),
                    displayedUri = Uri.fromFile(origY)
                )
            )
        )
        save(vm, ConfirmSaveState.Saved)
        val confirmedX = confirmedCutoutFile("x")

        deleteStickerLikeUi(vm, "x")
        // y에 존재하지 않는 누끼 경로를 넣어 완료 저장 실패를 유도한다.
        val missingCutout = Uri.fromFile(File(cache, "photo_stickers/missing.png"))
        vm.setPhotoStickers(
            listOf(
                PhotoStickerItem(
                    id = "y",
                    originalUri = Uri.fromFile(origY),
                    displayedUri = missingCutout,
                    removedBgUri = missingCutout,
                    isBackgroundRemoved = true
                )
            )
        )
        save(vm, ConfirmSaveState.Failed)

        assertTrue("저장 실패 시 이전 확정 원본 보존", origX.exists())
        assertTrue("저장 실패 시 이전 확정 누끼 보존", confirmedX.exists())
    }

    @Test
    fun sharedOriginal_staysWhileDuplicateExists_andDeletesAfterBothAreConfirmedRemoved() {
        val vm = open()
        val origX = stickerOriginalFile("shared")
        val cutX1 = cacheCutoutFile("x1")
        val cutX2 = cacheCutoutFile("x2")
        vm.setPhotoStickers(
            listOf(
                PhotoStickerItem(
                    id = "x1",
                    originalUri = Uri.fromFile(origX),
                    displayedUri = Uri.fromFile(cutX1),
                    removedBgUri = Uri.fromFile(cutX1),
                    isBackgroundRemoved = true
                ),
                PhotoStickerItem(
                    id = "x2",
                    originalUri = Uri.fromFile(origX),
                    displayedUri = Uri.fromFile(cutX2),
                    removedBgUri = Uri.fromFile(cutX2),
                    isBackgroundRemoved = true
                )
            )
        )
        save(vm, ConfirmSaveState.Saved)
        val confirmedX1 = confirmedCutoutFile("x1")
        val confirmedX2 = confirmedCutoutFile("x2")

        deleteStickerLikeUi(vm, "x1")
        save(vm, ConfirmSaveState.Saved)
        await("x1 누끼 정리") { !confirmedX1.exists() }
        assertTrue("x2가 공유 중인 원본은 보존", origX.exists())
        assertTrue("x2 누끼는 보존", confirmedX2.exists())

        deleteStickerLikeUi(vm, "x2")
        save(vm, ConfirmSaveState.Saved)
        await("둘 다 삭제 확정 후 원본·누끼 정리") { !origX.exists() && !confirmedX2.exists() }
    }

    @Test
    fun reopenedWithDraftRemovingConfirmedSticker_stillProtectsConfirmedFilesOnExitSweep() {
        val first = open()
        val origX = stickerOriginalFile("x")
        val cutX = cacheCutoutFile("x")
        first.setPhotoStickers(
            listOf(
                PhotoStickerItem(
                    id = "x",
                    originalUri = Uri.fromFile(origX),
                    displayedUri = Uri.fromFile(cutX),
                    removedBgUri = Uri.fromFile(cutX),
                    isBackgroundRemoved = true
                )
            )
        )
        save(first, ConfirmSaveState.Saved)
        val confirmedX = confirmedCutoutFile("x")

        // 완료 저장 없이 삭제 후 초안만 디스크에 저장하고 화면 이탈
        deleteStickerLikeUi(first, "x")
        first.flushDraftNow()
        await("초안 저장") { PostcardDraftStorage.loadDraft(context, 1) != null }

        // 재진입: 초안(x 없음)이 복원되고 이력은 비지만, 확정 기준선이 x를 보호한다.
        val reopened = open()
        assertTrue(reopened.photoStickers.value.isEmpty())
        reopened.deleteStickerCacheUri(Uri.fromFile(confirmedX))
        reopened.deleteStickerOriginalIfUnreferenced(Uri.fromFile(origX), emptyList())
        var exitDone = false
        exit.launch {
            reopened.awaitPendingStyleSaves()
            exitDone = true
        }
        await("이탈 정리 대기") { exitDone }
        settleIo()

        assertTrue("재진입 초안 세션에서도 확정 원본 보존", origX.exists())
        assertTrue("재진입 초안 세션에서도 확정 누끼 보존", confirmedX.exists())
    }

    @Test
    fun maskingTapePhoto_protectedByDuplicateAndUndo_andDeletedOnceUnreferenced() {
        val vm = open()
        val photoFile = tapePhotoFile("t1")
        val photoUri = Uri.fromFile(photoFile)
        val tape1 = MaskingTapeItem(
            id = "t1",
            style = MaskingTapeStyle.PHOTO,
            photoUri = photoUri,
            offset = Offset(20f, 30f)
        )
        vm.addPlacedMaskingTape(tape1)
        vm.duplicateMaskingTape("t1")
        assertEquals(2, vm.photoMaskingTapes.value.size)
        val dupId = vm.photoMaskingTapes.value[1].id

        // 하나 삭제해도 복제본이 같은 photoUri를 공유하므로 파일 생존
        val afterFirstDelete = vm.photoMaskingTapes.value.filterNot { it.id == dupId }
        vm.recordMaskingTapeSnapshotForUndo()
        vm.setPhotoMaskingTapes(afterFirstDelete)
        vm.deleteMaskingTapePhotoIfUnreferenced(photoUri, afterFirstDelete)
        settleIo()
        assertTrue("복제 테이프가 참조 중이라 파일 유지", photoFile.exists())

        // 두 번째도 삭제하지만 undo 스택이 참조 중이라 아직 지연 보관
        vm.recordMaskingTapeSnapshotForUndo()
        vm.setPhotoMaskingTapes(emptyList())
        vm.deleteMaskingTapePhotoIfUnreferenced(photoUri, emptyList())
        settleIo()
        assertTrue("undo 스택 참조로 파일 유지", photoFile.exists())

        // 완료 저장으로 테이프 이력이 비워지면 미참조 파일이 정리된다.
        save(vm, ConfirmSaveState.Saved)
        await("테이프 미참조 파일 삭제") { !photoFile.exists() }
        assertFalse(photoFile.exists())
    }

    @Test
    fun confirmedMaskingTapePhoto_survivesHistoryOverflow_andDeletesAfterNextConfirmSave() {
        val vm = open()
        val photoFile = tapePhotoFile("confirmed_t1")
        val photoUri = Uri.fromFile(photoFile)
        vm.addPlacedMaskingTape(
            MaskingTapeItem(
                id = "t1",
                style = MaskingTapeStyle.PHOTO,
                photoUri = photoUri,
                offset = Offset(20f, 30f)
            )
        )
        save(vm, ConfirmSaveState.Saved)
        assertTrue(photoFile.exists())

        // 확정 테이프 삭제 후 완료 저장 없이 51회 편집해 undo 스택에서 밀어낸다.
        vm.recordMaskingTapeSnapshotForUndo()
        vm.setPhotoMaskingTapes(emptyList())
        vm.deleteMaskingTapePhotoIfUnreferenced(photoUri, emptyList())
        repeat(MASKING_TAPE_HISTORY_LIMIT + 1) { index ->
            vm.recordMaskingTapeSnapshotForUndo()
            vm.setPhotoMaskingTapes(
                listOf(
                    MaskingTapeItem(
                        id = "preset",
                        style = MaskingTapeStyle.LAVENDER_DOT,
                        offset = Offset(index.toFloat(), 0f)
                    )
                )
            )
        }
        settleIo()
        assertTrue(
            "미확정 상태에서 이력이 밀려나도 확정 기준선이 마스킹테이프 사진 파일을 보호해야 한다",
            photoFile.exists()
        )

        // 완료 저장이 성공해 확정 기준선이 옮겨진 뒤에만 파일이 정리된다.
        save(vm, ConfirmSaveState.Saved)
        await("확정 저장 후 탈락 마스킹테이프 사진 정리") { !photoFile.exists() }
        assertFalse(photoFile.exists())
    }

    @Test
    fun confirmedMaskingTapePhoto_survivesSaveFailure_andRevertToConfirmedState() {
        val vm = open()
        val origY = stickerOriginalFile("y_for_tape_fail")
        val photoFile = tapePhotoFile("confirmed_fail")
        val photoUri = Uri.fromFile(photoFile)
        vm.setPhotoStickers(
            listOf(
                PhotoStickerItem(
                    id = "y",
                    originalUri = Uri.fromFile(origY),
                    displayedUri = Uri.fromFile(origY)
                )
            )
        )
        vm.addPlacedMaskingTape(
            MaskingTapeItem(
                id = "t1",
                style = MaskingTapeStyle.PHOTO,
                photoUri = photoUri,
                offset = Offset(10f, 20f)
            )
        )
        save(vm, ConfirmSaveState.Saved)

        // 확정 테이프 삭제 + 이력 오버플로 후 완료 저장 실패를 유도한다.
        vm.recordMaskingTapeSnapshotForUndo()
        vm.setPhotoMaskingTapes(emptyList())
        vm.deleteMaskingTapePhotoIfUnreferenced(photoUri, emptyList())
        repeat(MASKING_TAPE_HISTORY_LIMIT + 1) { index ->
            vm.recordMaskingTapeSnapshotForUndo()
            vm.setPhotoMaskingTapes(
                listOf(
                    MaskingTapeItem(
                        id = "other",
                        style = MaskingTapeStyle.MINT_CHECK,
                        offset = Offset(index.toFloat(), 1f)
                    )
                )
            )
        }
        val missingCutout = Uri.fromFile(File(cache, "photo_stickers/missing_tape_fail.png"))
        vm.setPhotoStickers(
            listOf(
                PhotoStickerItem(
                    id = "y",
                    originalUri = Uri.fromFile(origY),
                    displayedUri = missingCutout,
                    removedBgUri = missingCutout,
                    isBackgroundRemoved = true
                )
            )
        )
        save(vm, ConfirmSaveState.Failed)
        settleIo()

        assertTrue("저장 실패 시 확정 마스킹테이프 사진 보존", photoFile.exists())

        // 원래대로 복원 시 확정 테이프와 사진 파일이 모두 온전해야 한다.
        vm.revertToConfirmedState()
        settleIo()
        assertEquals(listOf("t1"), vm.photoMaskingTapes.value.map { it.id })
        assertTrue("원래대로 복원 후에도 확정 마스킹테이프 사진 보존", photoFile.exists())
    }

    @Test
    fun reopenedWithDraftRemovingConfirmedMaskingTape_protectsFileUntilConfirmedSave_thenDeletesOrphan() {
        val first = open()
        val photoFile = tapePhotoFile("reopen_t1")
        val photoUri = Uri.fromFile(photoFile)
        first.addPlacedMaskingTape(
            MaskingTapeItem(
                id = "t1",
                style = MaskingTapeStyle.PHOTO,
                photoUri = photoUri,
                offset = Offset(12f, 18f)
            )
        )
        save(first, ConfirmSaveState.Saved)

        // 완료 저장 없이 삭제 후 초안만 저장하고 이탈
        first.recordMaskingTapeSnapshotForUndo()
        first.setPhotoMaskingTapes(emptyList())
        first.deleteMaskingTapePhotoIfUnreferenced(photoUri, emptyList())
        first.flushDraftNow()
        await("초안 저장") { PostcardDraftStorage.loadDraft(context, 1) != null }

        // 재진입: 초안(t1 없음)이 복원되고 이력이 비어 있어도 확정 기준선이 파일을 보호해야 한다.
        val reopened = open()
        assertTrue(reopened.photoMaskingTapes.value.isEmpty())
        reopened.deleteMaskingTapePhotoIfUnreferenced(photoUri, emptyList())
        var exitDone = false
        exit.launch {
            reopened.awaitPendingStyleSaves()
            exitDone = true
        }
        await("이탈 정리 대기") { exitDone }
        settleIo()
        assertTrue("초안 재진입 이탈 정리에서도 확정 마스킹테이프 사진 보존", photoFile.exists())

        // 재진입 세션에서 완료 저장하면 탈락한 이전 확정 파일이 고아로 남지 않고 정리된다.
        save(reopened, ConfirmSaveState.Saved)
        await("재진입 완료 저장 후 탈락 마스킹테이프 사진 정리") { !photoFile.exists() }
        assertFalse(photoFile.exists())
    }

    @Test
    fun revertToConfirmedState_cleansUpUnconfirmedMaskingTapePhoto_whileProtectingConfirmedPhoto() {
        val vm = open()
        val confirmedFile = tapePhotoFile("keep_confirmed")
        val confirmedUri = Uri.fromFile(confirmedFile)
        vm.addPlacedMaskingTape(
            MaskingTapeItem(
                id = "t1",
                style = MaskingTapeStyle.PHOTO,
                photoUri = confirmedUri,
                offset = Offset(10f, 10f)
            )
        )
        save(vm, ConfirmSaveState.Saved)

        val draftOnlyFile = tapePhotoFile("discard_unconfirmed")
        val draftOnlyUri = Uri.fromFile(draftOnlyFile)
        vm.addPlacedMaskingTape(
            MaskingTapeItem(
                id = "t2",
                style = MaskingTapeStyle.PHOTO,
                photoUri = draftOnlyUri,
                offset = Offset(40f, 50f)
            )
        )
        vm.flushDraftNow()
        await("미확정 초안 저장") { PostcardDraftStorage.loadDraft(context, 1) != null }

        vm.revertToConfirmedState()
        await("원래대로 복원 후 미확정 사진 파일 정리") {
            PostcardDraftStorage.loadDraft(context, 1) == null && !draftOnlyFile.exists()
        }
        settleIo()

        assertTrue("확정 사진 파일은 보존", confirmedFile.exists())
        assertFalse("폐기된 미확정 사진 파일은 고아로 남지 않고 정리", draftOnlyFile.exists())
    }

    @Test
    fun undoThenNewEditDroppingRedo_cleansUpUnconfirmedTapePhoto_whileProtectingConfirmedAndSharedPhoto() {
        val vm = open()
        val confirmedFile = tapePhotoFile("shared_confirmed")
        val confirmedUri = Uri.fromFile(confirmedFile)
        vm.addPlacedMaskingTape(
            MaskingTapeItem(
                id = "t1",
                style = MaskingTapeStyle.PHOTO,
                photoUri = confirmedUri,
                offset = Offset(10f, 10f)
            )
        )
        save(vm, ConfirmSaveState.Saved)

        // 1) 확정 테이프를 복제한 뒤 Undo → 새 편집으로 Redo 소멸: 원본이 공유 참조하므로 파일 생존
        vm.duplicateMaskingTape("t1")
        vm.undoMaskingTapeChange()
        assertTrue(vm.canRedoMaskingTape.value)
        vm.addPlacedMaskingTape(
            MaskingTapeItem(
                id = "preset-1",
                style = MaskingTapeStyle.MINT_CHECK,
                offset = Offset(30f, 30f)
            )
        )
        settleIo()
        assertTrue("공유·확정 참조 중인 파일은 Redo 소멸 후에도 보존", confirmedFile.exists())

        // 2) 미확정 새 사진 테이프를 붙였다가 Undo(Redo에만 남음) → 새 편집으로 Redo 소멸 시 고아 정리
        val unconfirmedFile = tapePhotoFile("dropped_redo_t2")
        val unconfirmedUri = Uri.fromFile(unconfirmedFile)
        vm.addPlacedMaskingTape(
            MaskingTapeItem(
                id = "t2",
                style = MaskingTapeStyle.PHOTO,
                photoUri = unconfirmedUri,
                offset = Offset(60f, 60f)
            )
        )
        vm.undoMaskingTapeChange()
        assertTrue(vm.canRedoMaskingTape.value)
        assertTrue("Redo 스택이 참조 중이라 아직 파일 보존", unconfirmedFile.exists())

        vm.addPlacedMaskingTape(
            MaskingTapeItem(
                id = "preset-2",
                style = MaskingTapeStyle.LAVENDER_DOT,
                offset = Offset(80f, 80f)
            )
        )
        await("Redo 소멸로 미참조된 미확정 사진 파일 정리") { !unconfirmedFile.exists() }
        settleIo()

        assertFalse("Redo 소멸 후 미참조 미확정 사진 파일 정리", unconfirmedFile.exists())
        assertTrue("확정 사진 파일은 계속 보존", confirmedFile.exists())
    }
}
