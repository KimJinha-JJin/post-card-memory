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
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.sync.Mutex

/**
 * 174일차: 붙인 스티커를 지우거나 되돌린 뒤 원본·초안 누끼가 남던 문제의 회귀 테스트.
 * 실제 DetailViewModel과 임시 폴더의 실제 파일로, 버려진 파일은 정리되고 아직 쓰는 파일은
 * 저장 실패·시간 초과에서도 남는지 확인한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class StickerFileLeakViewModelTest {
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

    private fun deleteStickerLikeUi(vm: DetailViewModel, targetId: String) {
        val target = vm.photoStickers.value.first { it.id == targetId }
        val remaining = vm.photoStickers.value.filterNot { it.id == targetId }
        vm.recordStickerSnapshotForUndo()
        vm.setPhotoStickers(remaining)
        vm.deleteStickerCacheUri(target.removedBgUri)
        vm.deleteStickerOriginalIfUnreferenced(target.originalUri, remaining)
    }

    private class StickerFiles(val original: File, val draftCutout: File)

    private fun flush(vm: DetailViewModel) {
        vm.flushDraftNow()
        settleIo()
        await("초안 저장") { vm.draftSaveStatus.value == DraftSaveStatus.Saved }
    }

    /** 핀셋으로 붙인 누끼 스티커가 초안까지 저장된 상태. */
    private fun place(vm: DetailViewModel, id: String, original: File = stickerOriginalFile(id)): StickerFiles {
        val cutout = cacheCutoutFile(id)
        vm.addPlacedPhotoSticker(
            PhotoStickerItem(
                id = id,
                originalUri = Uri.fromFile(original),
                displayedUri = Uri.fromFile(cutout),
                removedBgUri = Uri.fromFile(cutout),
                isBackgroundRemoved = true
            )
        )
        flush(vm)
        val draftCutout = File(files, "draft_sticker_bgs/1/$id.png")
        assertTrue("초안 누끼로 옮겨 적힘", draftCutout.exists())
        return StickerFiles(original, draftCutout)
    }

    private fun leave(vm: DetailViewModel) {
        var done = false
        exit.launch {
            vm.awaitPendingStyleSaves()
            done = true
        }
        await("이탈") { done }
        settleIo()
    }

    private fun assertGone(sticker: StickerFiles) {
        settleIo()
        assertFalse("원본이 남음", sticker.original.exists())
        assertFalse("초안 누끼가 남음", sticker.draftCutout.exists())
    }

    private fun assertKept(sticker: StickerFiles) {
        settleIo()
        assertTrue("원본이 지워짐", sticker.original.exists())
        assertTrue("초안 누끼가 지워짐", sticker.draftCutout.exists())
    }

    private fun ids(vm: DetailViewModel) = vm.photoStickers.value.map { it.id }

    private fun field(vm: DetailViewModel, name: String): Any =
        DetailViewModel::class.java.getDeclaredField(name).apply { isAccessible = true }.get(vm)!!

    // ---- 버려진 파일은 정리된다 ----

    @Test
    fun deleteThenLeave_removesFiles_includingTheCacheCutout() {
        val vm = open()
        val a = place(vm, "a")
        deleteStickerLikeUi(vm, "a")
        leave(vm)
        assertGone(a)
        assertFalse("초안으로 옮겨 적은 뒤의 캐시 누끼", File(cache, "photo_stickers/a.png").exists())
    }

    @Test
    fun undoThenLeave_removesFiles() {
        val vm = open()
        val a = place(vm, "a")
        vm.undoStickerChange()
        leave(vm)
        assertGone(a)
    }

    @Test
    fun undoThenNewEditThenConfirm_removesOnlyTheUndoneSticker() {
        val vm = open()
        val a = place(vm, "a")
        vm.undoStickerChange()
        val b = place(vm, "b")
        save(vm, ConfirmSaveState.Saved)
        assertGone(a)
        assertTrue(b.original.exists())
        assertTrue(File(files, "sticker_bgs/1/b.png").exists())
    }

    @Test
    fun deleteLeaveReopenConfirm_removesOnlyTheDeletedSticker() {
        val vm = open()
        val a = place(vm, "a")
        val b = place(vm, "b")
        deleteStickerLikeUi(vm, "a")
        leave(vm)
        val reopened = open()
        assertEquals(listOf("b"), ids(reopened))
        save(reopened, ConfirmSaveState.Saved)
        assertGone(a)
        assertTrue(b.original.exists())
    }

    @Test
    fun revert_removesFilesOfDiscardedStickers() {
        val vm = open()
        val a = place(vm, "a")
        vm.revertToConfirmedState()
        assertGone(a)
    }

    @Test
    fun undoThenConfirm_removesFiles() {
        val vm = open()
        val a = place(vm, "a")
        vm.undoStickerChange()
        save(vm, ConfirmSaveState.Saved)
        assertGone(a)
    }

    @Test
    fun deleteThenHistoryOverflowThenLeave_removesFiles() {
        val vm = open()
        val a = place(vm, "a")
        deleteStickerLikeUi(vm, "a")
        repeat(STICKER_HISTORY_LIMIT + 2) { vm.recordStickerSnapshotForUndo() }
        leave(vm)
        assertGone(a)
    }

    @Test
    fun deleteThenConfirm_removesFiles() {
        val vm = open()
        val a = place(vm, "a")
        deleteStickerLikeUi(vm, "a")
        save(vm, ConfirmSaveState.Saved)
        assertGone(a)
    }

    // ---- 아직 쓰는 파일은 남는다 ----

    @Test
    fun keptSticker_survivesLeaving_andIsRestoredFromTheDraft() {
        val vm = open()
        val a = place(vm, "a")
        val b = place(vm, "b")
        deleteStickerLikeUi(vm, "b")
        leave(vm)
        assertKept(a)
        assertGone(b)
        val restored = open().photoStickers.value.single()
        assertEquals("a", restored.id)
        assertTrue(restored.isBackgroundRemoved)
        assertEquals(Uri.fromFile(a.draftCutout.canonicalFile), restored.removedBgUri)
    }

    @Test
    fun undoAndRedo_keepFilesWhileTheScreenIsOpen() {
        val vm = open()
        val a = place(vm, "a")
        vm.undoStickerChange()
        flush(vm)
        assertKept(a)
        vm.redoStickerChange()
        assertEquals(listOf("a"), ids(vm))
        assertKept(a)
        deleteStickerLikeUi(vm, "a")
        flush(vm)
        assertKept(a)
        vm.undoStickerChange()
        assertEquals(listOf("a"), ids(vm))
        assertKept(a)
    }

    @Test
    fun leaving_closesHistoryTogetherWithItsFiles() {
        val vm = open()
        place(vm, "a")
        deleteStickerLikeUi(vm, "a")
        assertTrue(vm.canUndoSticker.value)
        leave(vm)
        assertFalse("파일이 없는 스티커로 되돌아갈 수 없어야 함", vm.canUndoSticker.value)
        vm.undoStickerChange()
        assertTrue(ids(vm).isEmpty())
    }

    @Test
    fun leavingWithNothingToDelete_keepsTheSharedTextAndLabelHistory() {
        val vm = open()
        place(vm, "a")
        save(vm, ConfirmSaveState.Saved)
        vm.recordTextStickerSnapshotForUndo()
        vm.setTextStickers(listOf(TextStickerItem(text = "글")))
        leave(vm)
        assertTrue("지울 파일이 없으면 기록을 비울 이유가 없다", vm.canUndoSticker.value)
        vm.undoStickerChange()
        assertTrue(vm.textStickers.value.isEmpty())
    }

    @Test
    fun draftSaveFailure_onLeave_deletesNothing() {
        val vm = open()
        val a = place(vm, "a")
        deleteStickerLikeUi(vm, "a")
        val drafts = File(files, "drafts")
        assertTrue(drafts.renameTo(File(files, "drafts_old")))
        drafts.writeText("폴더를 만들 수 없게 막음")
        leave(vm)
        assertEquals(DraftSaveStatus.Failed, vm.draftSaveStatus.value)
        assertKept(a)
        assertTrue("정리하지 않았으면 되돌리기도 그대로", vm.canUndoSticker.value)
        // 디스크의 옛 초안으로 다시 열면 스티커가 온전하다.
        drafts.delete()
        assertTrue(File(files, "drafts_old").renameTo(drafts))
        assertTrue(open().photoStickers.value.single().isBackgroundRemoved)
    }

    @Test
    fun historyOverflow_beforeTheDraftIsRewritten_keepsFilesTheSavedDraftStillUses() {
        val vm = open()
        val a = place(vm, "a")
        deleteStickerLikeUi(vm, "a")
        repeat(STICKER_HISTORY_LIMIT + 2) { vm.recordStickerSnapshotForUndo() }
        // 삭제가 초안에 저장되기 전에 앱이 끝나면 디스크의 옛 초안으로 복원된다.
        assertKept(a)
        assertEquals(listOf("a"), PostcardDraftStorage.loadDraft(context, 1)!!.stickers.map { it.id })
    }

    @Test
    fun draftSaveTimeout_onLeave_deletesNothing_evenAfterTheSlowSaveFinishes() {
        val vm = open()
        val a = place(vm, "a")
        deleteStickerLikeUi(vm, "a")
        val mutex = field(vm, "draftSaveMutex") as Mutex
        assertTrue(mutex.tryLock())
        leave(vm)
        assertKept(a)
        mutex.unlock()
        await("늦은 저장") { vm.draftSaveStatus.value == DraftSaveStatus.Saved }
        assertKept(a)
    }

    @Test
    fun fileJobInProgress_onLeave_deletesNothing() {
        val vm = open()
        val a = place(vm, "a")
        deleteStickerLikeUi(vm, "a")
        val jobs = field(vm, "stickerFileJobCount") as AtomicInteger
        jobs.incrementAndGet()
        leave(vm)
        assertKept(a)
        jobs.decrementAndGet()
        leave(vm)
        assertGone(a)
    }

    @Test
    fun confirmedSticker_survivesDeleteAndLeave_andRevertBringsItBack() {
        val vm = open()
        val a = place(vm, "a")
        save(vm, ConfirmSaveState.Saved)
        val confirmedCutout = File(files, "sticker_bgs/1/a.png")
        deleteStickerLikeUi(vm, "a")
        leave(vm)
        assertTrue(a.original.exists())
        assertTrue(confirmedCutout.exists())
        val reopened = open()
        assertTrue(ids(reopened).isEmpty())
        reopened.revertToConfirmedState()
        settleIo()
        assertEquals(listOf("a"), ids(reopened))
        assertTrue(a.original.exists())
        assertTrue(confirmedCutout.exists())
    }

    @Test
    fun duplicatedSticker_keepsTheSharedOriginal() {
        val vm = open()
        val a = place(vm, "a")
        vm.duplicateSticker("a")
        await("복제") { vm.photoStickers.value.size == 2 }
        deleteStickerLikeUi(vm, "a")
        leave(vm)
        assertTrue("복제본이 같은 원본을 쓴다", a.original.exists())
        assertFalse(a.draftCutout.exists())
        assertEquals(1, open().photoStickers.value.size)
    }

    @Test
    fun filesOwnedByTheStashOrAnotherPostcard_areNeverDeleted() {
        val vm = open()
        val stashed = File(files, "sticker_stash/items/s/original.jpg")
        val otherPostcard = File(files, "sticker_originals/2/other.jpg")
        listOf(stashed, otherPostcard).forEach {
            it.parentFile!!.mkdirs()
            it.writeText("다른 주인")
        }
        place(vm, "a", original = stashed)
        place(vm, "b", original = otherPostcard)
        vm.undoStickerChange()
        vm.undoStickerChange()
        leave(vm)
        assertTrue("스티커 통", stashed.exists())
        assertTrue("다른 엽서", otherPostcard.exists())
    }

    @Test
    fun failedConfirmSave_keepsFiles_andUndoStillWorks() {
        val vm = open()
        val a = place(vm, "a")
        save(vm, ConfirmSaveState.Saved)
        val b = place(vm, "b")
        deleteStickerLikeUi(vm, "a")
        flush(vm)
        val stateDir = File(files, "sticker_states")
        assertTrue(stateDir.renameTo(File(files, "sticker_states_old")))
        stateDir.writeText("폴더를 만들 수 없게 막음")
        save(vm, ConfirmSaveState.Failed)
        assertTrue(a.original.exists())
        assertTrue(File(files, "sticker_bgs/1/a.png").exists())
        assertKept(b)
        vm.undoStickerChange()
        assertEquals(listOf("a", "b"), ids(vm))
        leave(vm)
        assertTrue(a.original.exists())
        assertKept(b)
    }

    @Test
    fun partlyCommittedConfirmSave_keepsFilesOfBothStates() {
        val vm = open()
        val a = place(vm, "a")
        save(vm, ConfirmSaveState.Saved)
        val b = place(vm, "b")
        deleteStickerLikeUi(vm, "a")
        flush(vm)
        // 마지막에 교체되는 라벨 상태 파일 자리만 막아 앞의 스티커 상태는 이미 바뀌게 한다.
        val label = File(files, "label_sticker_states/1.txt")
        label.delete()
        assertTrue(File(label, "막음").mkdirs())
        save(vm, ConfirmSaveState.Failed)
        assertTrue(
            "스티커 상태는 이미 새 내용",
            File(files, "sticker_states/1.txt").readText().startsWith("b\t")
        )
        deleteStickerLikeUi(vm, "b")
        leave(vm)
        assertTrue("옛 기준선의 원본", a.original.exists())
        assertTrue("이미 바뀐 확정 파일이 가리키는 원본", b.original.exists())
    }
}
