package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.utils.DecorationStateFile
import com.postcardmemory.utils.PostcardDeletionManager
import com.postcardmemory.utils.PostcardDraftStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 172일차 저장 경합과 화면 이탈: 실제 DetailViewModel + 실제 PostcardRepository, DAO만 메모리 Fake이고 파일은
 * 임시 폴더에 쓴다. 같은 규칙을 가짜 ViewModel에 옮겨 적어 검사하던 시험(StyleSaveRace, DetailScreenExitSave*)을
 * 대신한다. 배경은 BackgroundEditViewModelTest, 사진 조정 9종은 PhotoAdjustmentViewModelTest가 맡는다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class PendingSaveViewModelTest {
    @get:Rule val temp = TemporaryFolder()

    /** 고치는 즉시 저장하는 값들. */
    private class Kind(
        val daoCall: String,
        val values: List<String>,
        val read: (Postcard) -> String?,
        val edit: (DetailViewModel, String) -> Unit
    )

    private val kinds = listOf(
        Kind("updatePostcardLayoutStyle", listOf("POLAROID", "TAPED_FILM", "LETTER"), { it.layoutStyle }, { vm, v -> vm.updateLayoutStyle(v) }),
        Kind("updatePostcardBackRecipientModifier", listOf("그", "그리", "그리운"), { it.backRecipientModifier }, { vm, v -> vm.updateBackRecipientModifier(v) }),
        Kind("updatePostcardBackMessage", listOf("안", "안녕", "안녕!"), { it.backMessage }, { vm, v -> vm.updateBackMessage(v) }),
        Kind("updatePostcardBackPostscript", listOf("추", "추신", "추신!"), { it.backPostscript }, { vm, v -> vm.updateBackPostscript(v) })
    )
    private val layout = kinds[0]

    private val start = Postcard(
        id = 1, imagePath = "x", title = "엽서", layoutStyle = "STAMP", message = "원래 글",
        backRecipientModifier = "처음", backMessage = "처음 편지", backPostscript = "처음 추신", backWrittenAt = 1_000L, backWrittenOffsetMinutes = 540
    )

    /** "Room에 실제로 있는 값". */
    private var row = start
    private val writes = mutableListOf<String>()
    private val deletedRows = mutableListOf<Long>()
    @Volatile private var failures = 0
    /** DB 쓰기를 이 래치가 열릴 때까지 붙잡는다. */
    @Volatile private var hold: CountDownLatch? = null
    @Volatile private var entered = CountDownLatch(1)
    /** 배경 스레드의 파일 접근을 이 래치가 열릴 때까지 붙잡는다. */
    @Volatile private var holdFiles: CountDownLatch? = null
    /** 지정한 함수가 파일 폴더를 [skipFileWork]번 지나 다시 찾는 순간 하나만 붙잡는다(나머지 파일 접근은 흐른다). */
    @Volatile private var holdFileWorkIn: Pair<String, CountDownLatch>? = null
    @Volatile private var skipFileWork = 0
    private lateinit var files: File
    private lateinit var repo: PostcardRepository
    private lateinit var context: ContextWrapper
    private lateinit var vm: DetailViewModel
    private var store = ViewModelStore()
    private var exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @After fun tearDown() { hold?.countDown(); holdFiles?.countDown(); holdFileWorkIn?.second?.countDown(); store.clear(); exit.cancel() }

    private fun gate(latch: CountDownLatch) {
        entered.countDown()
        check(latch.await(20, TimeUnit.SECONDS)) { "붙잡은 저장이 풀리지 않음" }
    }

    private fun open() {
        store.clear(); exit.cancel()
        store = ViewModelStore()
        exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        synchronized(writes) { row = start; writes.clear(); deletedRows.clear() }
        failures = 0; hold = null; holdFiles = null; holdFileWorkIn = null; entered = CountDownLatch(1)
        val dao = Proxy.newProxyInstance(PostcardDao::class.java.classLoader, arrayOf(PostcardDao::class.java)) { _, m, args ->
            when (m.name) {
                "getPostcardById" -> synchronized(writes) { row }
                "getAllPostcards", "getFutureMailPostcards" -> flowOf(listOf(start))
                "deletePostcardById" -> synchronized(writes) { deletedRows += args[0] as Long }
                "toString" -> "FakePostcardDao"
                else -> {
                    hold?.let { hold = null; gate(it) }
                    synchronized(writes) {
                        if (failures > 0) { failures--; throw IllegalStateException("저장 실패 주입") }
                        row = when (m.name) {
                            "updatePostcardLayoutStyle" -> row.copy(layoutStyle = args[1] as String)
                            "updatePostcardBackRecipientModifier" -> row.copy(backRecipientModifier = args[1] as String)
                            "updatePostcardBackMessage" -> row.copy(backMessage = args[1] as String, backWrittenAt = args[2] as Long?, backWrittenOffsetMinutes = args[3] as Int?)
                            "updatePostcardBackPostscript" -> row.copy(backPostscript = args[1] as String?)
                            "updatePostcardMessageAndScale" -> row.copy(message = args[1] as String, messageTextScale = args[2] as Float)
                            "updatePostcardBackgroundState" -> row.copy(backgroundColorArgb = args[1] as Long)
                            else -> error("예상 밖 DB 호출: ${m.name}")
                        }
                        writes += m.name
                    }
                    Unit
                }
            }
        } as PostcardDao
        files = temp.newFolder()
        val cache = temp.newFolder()
        val main = Thread.currentThread()
        context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir(): File {
                if (Thread.currentThread() !== main) {
                    holdFiles?.let(::gate)
                    holdFileWorkIn?.let { (caller, latch) ->
                        if (Thread.currentThread().stackTrace.any { it.methodName == caller } && skipFileWork-- == 0) {
                            holdFileWorkIn = null
                            gate(latch)
                        }
                    }
                }
                return files
            }
            override fun getCacheDir() = cache
        }
        repo = PostcardRepository(dao)
        enter()
    }

    /** 같은 저장소·파일로 엽서 화면을 새로 연다. [waitForLoad]가 false면 불러오기를 기다리지 않는다. */
    private fun enter(waitForLoad: Boolean = true) {
        store = ViewModelStore()
        vm = DetailViewModel(repo, PostcardDeletionManager(context, repo), context, exit)
        store.put("vm", vm)
        vm.loadPostcard(1)
        vm.loadStickerSealStateAndAutoRestoreDraft(1)
        if (waitForLoad) awaitLoaded()
    }

    private fun awaitLoaded() {
        // draftCreatedAtMillis는 불러오기의 마지막 단계에서 채워진다.
        val created = DetailViewModel::class.java.getDeclaredField("draftCreatedAtMillis").apply { isAccessible = true }
        await("불러오기") { ui()?.id == 1L && created.getLong(vm) != 0L }
        await("불러오기 마무리") { saving() == 0 }
    }

    private fun idle(millis: Long = 5) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            idle()
            if (condition()) return
            Thread.sleep(2)
        }
        fail("대기 실패: $label")
    }

    /** 시계를 멈춘 채 이미 예약된 일만 돌린다. 900ms 자동저장이 대신 해 줄 수 없다. */
    private fun awaitWithStoppedClock(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (!condition()) {
            if (System.nanoTime() > deadline) fail("대기 실패: $label")
            idle(0); Thread.sleep(2)
        }
    }

    private fun ui() = vm.postcard.value
    private fun room() = synchronized(writes) { row }
    private fun written() = synchronized(writes) { writes.toList() }
    private fun holdNext() = CountDownLatch(1).also { entered = CountDownLatch(1); hold = it }
    private fun holdFileWork() = CountDownLatch(1).also { entered = CountDownLatch(1); holdFiles = it }
    private fun holdFileWorkIn(caller: String, skip: Int = 0) = CountDownLatch(1).also {
        entered = CountDownLatch(1); skipFileWork = skip; holdFileWorkIn = caller to it
    }
    private fun awaitHeld() = await("저장 붙잡힘") { entered.count == 0L }
    private fun draft() = PostcardDraftStorage.draftFile(files, 1)

    /** 아직 끝나지 않은 저장 수. 순서가 중요한 시험은 시간이 아니라 이 수로 앞 저장이 끝났는지 안다. */
    private fun saving() = vm.viewModelScope.coroutineContext.job.children.count { !it.isCompleted }

    /** 화면의 뒤로가기와 같은 대기. 반환값이 1이 되면 화면이 닫혀도 되는 시점이다. */
    private fun startLeaving(): () -> Boolean {
        var left = false
        exit.launch(Dispatchers.Main) { vm.awaitPendingStyleSaves(); left = true }
        return { left }
    }

    private fun settle() {
        await("저장 마무리", startLeaving())
        repeat(3) { idle() }
    }

    private fun forEachKind(block: (Kind) -> Unit) = kinds.forEach { kind ->
        open()
        try { block(kind) } catch (e: Throwable) { throw AssertionError("[${kind.daoCall}] ${e.message}", e) }
    }

    // ---- 연속 편집과 실패 ----

    @Test
    fun edit_showsAtOnce_andWritesOnlyItsOwnValue() = forEachKind { kind ->
        kind.edit(vm, kind.values[0])
        assertEquals("화면은 저장을 기다리지 않는다", kind.values[0], kind.read(ui()!!))
        settle()
        assertEquals(listOf(kind.daoCall), written())
        assertEquals("다른 칸은 그대로", ui(), room())
        assertEquals(kinds.filter { it !== kind }.map { it.read(start) }, kinds.filter { it !== kind }.map { it.read(room()) })
    }

    @Test
    fun rapidEdits_endOnTheLastValue() = kinds.drop(1).forEach { kind ->
        open()
        val gate = holdNext()
        kind.edit(vm, kind.values[0]); awaitHeld()
        kind.edit(vm, kind.values[1]); kind.edit(vm, kind.values[2]); repeat(3) { idle() }
        gate.countDown(); settle()
        assertEquals(kind.daoCall, kind.values[2], kind.read(ui()!!))
        assertEquals(ui(), room())
    }

    /**
     * 앞 저장이 DB에서 끝나고([firstFails]면 실패하고) 화면으로 돌아오기 전에 값을 다시 고치고, 그 새 저장은 다른 저장 뒤에 줄을 선 상황.
     * 메인 스레드를 일부러 돌리지 않아 순서가 늘 같다. 반환값은 (화면, DB)에 남은 값.
     */
    private fun editWhileThePreviousSaveIsReturning(kind: Kind, firstFails: Boolean = false): Pair<String?, String?> {
        // 메인 스레드는 돌리지 않는다.
        fun waitOnBackground(condition: () -> Boolean) {
            val deadline = System.nanoTime() + 20_000_000_000L
            while (!condition()) { check(System.nanoTime() < deadline) { "뒤쪽 저장 대기 실패" }; Thread.sleep(2) }
        }
        open()
        failures = if (firstFails) 1 else 0
        // 아주 빠른 Fake 쓰기도 launch가 반환하기 전에는 끝나지 않도록 첫 DAO 진입부터 통제한다.
        val first = holdNext()
        try {
            kind.edit(vm, kind.values[0])
            waitOnBackground { entered.count == 0L }
        } finally {
            first.countDown()
        }
        waitOnBackground { if (firstFails) failures == 0 else written().isNotEmpty() }
        val other = kinds.last { it !== kind }
        val gate = holdNext()
        try {
            other.edit(vm, other.values[0]); waitOnBackground { entered.count == 0L }
            kind.edit(vm, kind.values[1])
            assertEquals("첫 저장은 아직 화면으로 돌아오지 않았다", 3, saving())
            await("첫 저장 복귀") { saving() == 2 }
        } finally {
            gate.countDown()
        }
        settle()
        return kind.read(ui()!!) to kind.read(room())
    }

    @Test
    fun saveReturningLate_doesNotPutTheOldValueBack() = kinds.forEach { kind ->
        assertEquals(kind.daoCall, kind.values[1] to kind.values[1], editWhileThePreviousSaveIsReturning(kind))
    }

    @Test
    fun failure_returnsToTheSavedValue_andNextSaveWorks() = forEachKind { kind ->
        failures = 1
        kind.edit(vm, kind.values[0]); settle()
        assertEquals("쓴 시각까지 저장된 값으로", start, ui())
        assertEquals(start, room())

        kind.edit(vm, kind.values[1]); settle()
        assertEquals(kind.values[1], kind.read(room()))
        assertEquals(ui(), room())
    }

    @Test
    fun failure_doesNotOverwriteANewerEdit() = kinds.forEach { kind ->
        assertEquals(kind.daoCall, kind.values[1] to kind.values[1], editWhileThePreviousSaveIsReturning(kind, firstFails = true))
    }

    @Test
    fun twoBackFailuresInARow_restoreSavedValue() = kinds.drop(1).forEach(::checkTwoFailures)

    @Test
    fun twoLayoutFailuresInARow_restoreSavedValue() = checkTwoFailures(layout)

    private fun checkTwoFailures(kind: Kind) {
        open()
        failures = 2
        val first = holdNext()
        kind.edit(vm, kind.values[0]); awaitHeld()
        val second = holdNext()
        kind.edit(vm, kind.values[1])
        first.countDown(); awaitHeld()
        await("첫 실패 처리") { saving() == 1 }
        second.countDown(); settle()
        assertEquals(start, room())
        assertEquals(kind.daoCall, kind.read(start), kind.read(ui()!!))
    }

    // ---- 화면 이탈 ----

    private val exitSaves: List<Triple<String, () -> Unit, (Postcard) -> Boolean>> =
        kinds.map { k -> Triple(k.daoCall, { k.edit(vm, k.values[0]) }, { p: Postcard -> k.read(p) == k.values[0] }) } +
            Triple("글귀", { vm.saveMessage("새 글", 1f) }, { p: Postcard -> p.message == "새 글" }) +
            Triple("배경", { vm.commitBackgroundColor(0xFF123456L) }, { p: Postcard -> p.backgroundColorArgb == 0xFF123456L })

    @Test
    fun leaving_waitsForEverySave() = exitSaves.forEach { (name, edit, saved) ->
        open()
        val gate = holdNext()
        edit(); awaitHeld()
        val left = startLeaving()
        repeat(5) { idle() }
        assertFalse("[$name] 저장이 끝나기 전에 나가면 안 된다", left())
        gate.countDown()
        await("[$name] 저장 뒤 나가기", left)
        assertTrue("[$name] 나가는 순간 DB에 있다", saved(room()))
    }

    /** 앞 저장 뒤에 줄을 선 저장. 기다리지 않고 닫으면 사라지고(위 대기가 필요한 이유), 기다리면 남는다. */
    @Test
    fun queuedSave_isLostWithoutTheWait_andKeptWithIt() = exitSaves.drop(1).forEach { (name, edit, saved) ->
        for (wait in listOf(false, true)) {
            open()
            val gate = holdNext()
            layout.edit(vm, layout.values[0]); awaitHeld()
            edit(); repeat(3) { idle() }
            if (wait) {
                val left = startLeaving()
                repeat(3) { idle() }
                gate.countDown()
                await("[$name] 나가기", left)
                store.clear()
            } else {
                store.clear()
                await("[$name] 줄 선 저장 취소") { saving() == 1 }
                gate.countDown()
                await("[$name] 붙잡힌 저장 종료") { saving() == 0 }
            }
            assertEquals("[$name] 대기=$wait", wait, saved(room()))
        }
    }

    @Test
    fun exitTimeout_doesNotCancelQueuedStyleWrites() = exitSaves.forEachIndexed { index, (_, edit, saved) ->
        open()
        val gate = holdNext()
        try {
            val blocker = kinds[if (index == 0) 1 else 0]
            blocker.edit(vm, blocker.values[0])
            awaitHeld()
            edit()
            val left = startLeaving()
            await("대기 상한", left)
            assertEquals(start, room())
            store.clear()
        } finally {
            gate.countDown()
        }
        await("화면 종료 후 쓰기") { saving() == 0 }
        assertTrue("대기 상한 뒤에도 저장해야 한다: $index", saved(room()))
    }

    @Test
    fun leaving_isNotStuckForever_andTheSlowSaveStillFinishes() {
        open()
        val gate = holdNext()
        val before = SystemClock.uptimeMillis()
        layout.edit(vm, layout.values[0]); awaitHeld()
        val left = startLeaving()
        await("상한 시간 뒤 나가기", left)
        assertTrue("2초는 기다린다", SystemClock.uptimeMillis() - before >= 2_000)
        assertEquals("아직 저장 전", start, room())
        gate.countDown()
        await("늦은 저장") { layout.read(room()) == layout.values[0] }
        assertEquals("대기만 끊고 저장은 끊지 않는다", layout.values[0], layout.read(ui()!!))
    }

    // ---- 꾸미기 초안과 완료 저장 ----

    private fun text(id: String) = TextStickerItem(id = id, text = "글 $id", offset = Offset(3f, 4f))
    /** 파일을 거듭 읽으며 기다리지 않는다. Windows에서는 읽는 중인 파일을 바꿔치기할 수 없어 저장이 실패한다. */
    private fun awaitDraftSaved() {
        await("초안 저장 끝") { vm.draftSaveStatus.value.let { it is DraftSaveStatus.Saved || it is DraftSaveStatus.Failed } }
        assertEquals(DraftSaveStatus.Saved, vm.draftSaveStatus.value)
    }
    private fun draftTexts() = PostcardDraftStorage.loadDraft(files, 1)?.textStickers?.map { it.id }

    @Test
    fun leaving_savesThePendingDraftWithoutWaitingForTheAutosaveDelay() {
        open()
        vm.setTextStickers(listOf(text("a"))); vm.setTextStickers(listOf(text("b")))
        assertFalse(draft().exists())
        awaitWithStoppedClock("자동저장을 기다리지 않고 나가기", startLeaving())
        store.clear()
        assertEquals(listOf("b"), draftTexts())
    }

    @Test
    fun closingWithoutTheWait_losesThePendingDraft() {
        open()
        vm.setTextStickers(listOf(text("a")))
        store.clear()
        idle(2_000); repeat(10) { idle(); Thread.sleep(2) }
        assertFalse(draft().exists())
    }

    @Test
    fun leavingWithNoEdits_writesNothing() {
        open()
        settle()
        assertFalse(draft().exists()); assertTrue(written().isEmpty())
        assertTrue("파일을 하나도 만들지 않는다", files.walkTopDown().none { it.isFile })
    }

    /** 초안 쓰기가 상한 시간보다 느려도, 화면이 닫힌 뒤까지 살아남아 끝난다. */
    @Test
    fun slowDraftSave_survivesTheTimeoutAndTheClosedScreen() {
        open()
        vm.setTextStickers(listOf(text("a")))
        val gate = holdFileWork()
        val left = startLeaving()
        awaitHeld()
        await("상한 시간 뒤 나가기", left)
        assertFalse(draft().exists())
        store.clear()
        holdFiles = null; gate.countDown()
        awaitDraftSaved()
        assertEquals("닫힌 뒤에도 저장된다", listOf("a"), draftTexts())
    }

    @Test
    fun goingToBackground_savesTheDraftAtOnce_andOnlyWhenEdited() {
        open()
        vm.flushDraftNow(); repeat(5) { idle(); Thread.sleep(2) }
        assertFalse("고친 것이 없으면 쓰지 않는다", draft().exists())

        vm.setTextStickers(listOf(text("a")))
        vm.flushDraftNow()
        awaitWithStoppedClock("바로 저장") { vm.draftSaveStatus.value is DraftSaveStatus.Saved }
        assertEquals(listOf("a"), draftTexts())

        val first = draft().readText()
        vm.flushDraftNow(); idle(2_000); repeat(5) { idle(); Thread.sleep(2) }
        assertEquals("같은 내용을 다시 쓰지 않는다", first, draft().readText())
        vm.setTextStickers(listOf(text("b"))); vm.flushDraftNow()
        awaitDraftSaved()
        assertEquals(listOf("b"), draftTexts())
        assertNotEquals(first, draft().readText())
    }

    @Test
    fun leaving_waitsForTheConfirmSave() {
        open()
        vm.setTextStickers(listOf(text("a")))
        val gate = holdFileWork()
        vm.saveEditsAndClearDraft(1); awaitHeld()
        val left = startLeaving()
        repeat(5) { idle() }
        assertFalse("완료 저장이 끝나기 전에 나가면 안 된다", left())
        holdFiles = null; gate.countDown()
        await("완료 저장 뒤 나가기", left)
        assertEquals(text("a").serialize(), DecorationStateFile.TEXT_STICKER.file(files, 1).readText())
        assertFalse("완료한 초안은 남지 않는다", draft().exists())
    }

    // ---- 완료 저장 도중의 편집, 저장 실패 뒤 이탈, 늦은 저장과 재진입 (175일차 독립 감사) ----

    private fun shown() = vm.textStickers.value.map { it.id }
    private fun confirmedTexts() = DecorationStateFile.TEXT_STICKER.file(files, 1)
        .takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() }?.mapNotNull(::deserializeTextStickerItem)?.map { it.id }.orEmpty()

    private fun leaveAndReenter() {
        await("나가기", startLeaving())
        store.clear()
        enter()
    }

    /** 여섯 종 중 마지막(라벨)을 준비하는 순간. 앞의 다섯 종은 이미 준비됐다. */
    private fun confirmUntilLastKind(): CountDownLatch {
        val gate = holdFileWorkIn("stage", skip = 5)
        vm.saveEditsAndClearDraft(1); awaitHeld()
        return gate
    }

    private fun awaitConfirmed(expected: ConfirmSaveState = ConfirmSaveState.Saved) {
        await("완료 저장") { vm.confirmSaveState.value !is ConfirmSaveState.Saving }
        assertEquals(expected, vm.confirmSaveState.value)
    }

    @Test
    fun editAutosavedDuringConfirm_isNotDeletedWithTheOldDraft() {
        open()
        vm.setTextStickers(listOf(text("a")))
        val gate = confirmUntilLastKind()
        vm.setTextStickers(listOf(text("a"), text("b")))
        idle(1_000)
        awaitDraftSaved()
        gate.countDown(); awaitConfirmed()
        assertEquals(listOf("a", "b"), shown())
        assertEquals("완료를 누른 순간의 상태만 확정한다", listOf("a"), confirmedTexts())
        leaveAndReenter()
        assertEquals("완료 저장 중 고친 것도 남는다", listOf("a", "b"), shown())
    }

    @Test
    fun stickerAddedDuringConfirm_staysOnScreenAndSurvivesReentry() {
        open()
        fun sticker(id: String, cutout: Boolean): PhotoStickerItem {
            val original = File(files, "sticker_originals/1/$id.jpg").apply { parentFile!!.mkdirs(); writeText("사진 $id") }
            val cut = File(context.cacheDir, "photo_stickers/$id.png").apply { parentFile!!.mkdirs(); writeText("누끼 $id") }
            val shownUri = Uri.fromFile(if (cutout) cut else original)
            return PhotoStickerItem(
                id = id, originalUri = Uri.fromFile(original), displayedUri = shownUri,
                removedBgUri = shownUri.takeIf { cutout }, isBackgroundRemoved = cutout, offset = Offset(1f, 2f)
            )
        }
        vm.addPlacedPhotoSticker(sticker("a", cutout = true))
        vm.flushDraftNow(); awaitDraftSaved()
        val gate = confirmUntilLastKind()
        vm.addPlacedPhotoSticker(sticker("b", cutout = false))
        gate.countDown(); awaitConfirmed()
        assertEquals(listOf("a", "b"), vm.photoStickers.value.map { it.id })
        leaveAndReenter()
        assertEquals(listOf("a", "b"), vm.photoStickers.value.map { it.id })
        val kept = vm.photoStickers.value.first()
        assertTrue("누끼가 유지된다", kept.isBackgroundRemoved)
        assertEquals("누끼 a", File(kept.removedBgUri!!.path!!).readText())
    }

    @Test
    fun editDuringConfirm_revertGoesBackToWhatWasReallySaved() {
        open()
        vm.setTextStickers(listOf(text("a")))
        val gate = confirmUntilLastKind()
        vm.setTextStickers(listOf(text("a"), text("b")))
        gate.countDown(); awaitConfirmed()
        vm.revertToConfirmedState()
        assertEquals(listOf("a"), confirmedTexts())
        assertEquals("원래대로 = 디스크의 확정본", listOf("a"), shown())
    }

    @Test
    fun confirmFailedRightAfterAnEdit_leavingStillKeepsTheEdit() {
        open()
        val blocker = File(files, "seal_states").apply { writeText("폴더를 만들 수 없게 막음") }
        vm.setTextStickers(listOf(text("a")))
        vm.saveEditsAndClearDraft(1)
        awaitConfirmed(ConfirmSaveState.Failed)
        assertTrue(blocker.delete())
        leaveAndReenter()
        assertEquals(listOf("a"), shown())
    }

    @Test
    fun failedAutosave_isRetriedWhenLeaving() {
        open()
        val blocker = File(files, "drafts").apply { writeText("폴더를 만들 수 없게 막음") }
        vm.setTextStickers(listOf(text("a")))
        idle(1_000)
        await("자동저장 실패") { vm.draftSaveStatus.value is DraftSaveStatus.Failed }
        assertTrue(blocker.delete())
        leaveAndReenter()
        assertEquals(listOf("a"), shown())
    }

    @Test
    fun reenteringBeforeTheSlowExitDraftIsWritten_showsTheLastEdit() {
        open()
        vm.setTextStickers(listOf(text("a")))
        val gate = holdFileWorkIn("saveDraftAtomically")
        val left = startLeaving(); awaitHeld()
        await("상한 시간 뒤 나가기", left)
        store.clear()
        enter(waitForLoad = false)
        idle(200); repeat(20) { idle(); Thread.sleep(2) }
        gate.countDown(); awaitLoaded()
        assertEquals(listOf("a"), shown())
        vm.setTextStickers(vm.textStickers.value + text("b"))
        leaveAndReenter()
        assertEquals(listOf("a", "b"), shown())
    }

    @Test
    fun reenteringDuringASlowConfirm_startsFromTheNewConfirmedState() {
        open()
        vm.setTextStickers(listOf(text("a")))
        val gate = confirmUntilLastKind()
        await("상한 시간 뒤 나가기", startLeaving())
        store.clear()
        enter(waitForLoad = false)
        repeat(20) { idle(); Thread.sleep(2) }
        gate.countDown(); awaitLoaded()
        assertEquals(listOf("a"), shown())
        await("확정 저장") { confirmedTexts() == listOf("a") }
        vm.revertToConfirmedState()
        assertEquals("방금 확정한 상태가 기준이다", listOf("a"), shown())
    }

    @Test
    fun revertThenLeavingAtOnce_doesNotBringTheDiscardedDraftBack() {
        open()
        vm.setTextStickers(listOf(text("a")))
        val gate = holdFileWorkIn("saveDraftAtomically")
        vm.flushDraftNow(); awaitHeld()
        vm.revertToConfirmedState()
        val left = startLeaving()
        repeat(5) { idle() }
        if (left()) store.clear()
        gate.countDown()
        await("나가기", left)
        store.clear()
        repeat(20) { idle(); Thread.sleep(2) }
        enter()
        assertEquals(emptyList<String>(), shown())
    }

    /** 되돌린 직후의 새 편집은, 폐기가 먼저든 나중이든 폐기에 휩쓸리지 않는다. */
    @Test
    fun editRightAfterRevert_survivesTheDiscard() {
        open()
        vm.setTextStickers(listOf(text("a")))
        val gate = holdFileWorkIn("saveDraftAtomically")
        vm.flushDraftNow(); awaitHeld()
        vm.revertToConfirmedState()
        vm.setTextStickers(listOf(text("b")))
        vm.flushDraftNow(); repeat(5) { idle(); Thread.sleep(2) }
        gate.countDown()
        leaveAndReenter()
        assertEquals(listOf("b"), shown())
    }

    @Test
    fun savingBeforeTheSlowLoadEnds_doesNotReplaceTheStoredDraft() {
        open()
        vm.setTextStickers(listOf(text("a"))); vm.setPhotoSeals(emptyList())
        leaveAndReenter()
        assertEquals(listOf("a"), shown())
        store.clear()

        val gate = holdFileWorkIn("loadDraft")
        enter(waitForLoad = false); awaitHeld()
        vm.setTextStickers(listOf(text("b"))); idle(1_000)
        vm.saveEditsAndClearDraft(1)
        repeat(40) { idle(); Thread.sleep(2) }
        gate.countDown(); awaitLoaded()
        assertEquals("저장돼 있던 초안을 잃지 않는다", listOf("a"), shown())
    }

    // ---- 완료 저장 도중 앱이 강제로 꺼진 경우 (179일차 ARCH-03) ----
    // 프로세스를 실제로 죽이는 대신, 그 순간의 폴더를 복사해 두었다가 되살려 새 화면으로 연다. 전원 차단처럼
    // 디스크에 아직 안 내려간 내용을 잃는 상황은 이 방식으로 재현할 수 없다.

    private fun label(id: String) = LabelStickerItem(id = id, text = "라벨 $id", offset = Offset(5f, 6f))
    private fun seal(id: String) = PostcardSealItem(id = id, type = SealType.entries.first(), offset = Offset(7f, 8f))
    private fun decorate(id: String) {
        vm.setPhotoSeals(listOf(seal(id))); vm.setTextStickers(listOf(text(id))); vm.setLabelStickers(listOf(label(id)))
    }
    private fun shownKinds() =
        vm.photoSeals.value.map { it.id } + vm.textStickers.value.map { it.id } + vm.labelStickers.value.map { it.id }
    private fun stateFiles() = DecorationStateFile.entries.map { it.file(files, 1) }

    /** "옛것"을 확정하고, [withDraft]면 "중간"을 초안으로 남긴 뒤, 아직 초안에 없는 "최신"을 편집한다. */
    private fun editLatest(withDraft: Boolean) {
        open()
        decorate("옛것"); vm.saveEditsAndClearDraft(1); awaitConfirmed()
        if (withDraft) { decorate("중간"); vm.flushDraftNow(); awaitDraftSaved() }
        decorate("최신")
    }

    private fun snapshot() = temp.newFolder().also { files.copyRecursively(it, overwrite = true) }

    /** [caller]가 파일 폴더를 찾는 순간의 디스크를 복사하고, 그 저장은 끝까지 흘려보낸다. */
    private fun confirmAndSnapshotAt(caller: String, skip: Int = 0): File {
        val gate = holdFileWorkIn(caller, skip)
        vm.saveEditsAndClearDraft(1); awaitHeld()
        return snapshot().also { gate.countDown(); awaitConfirmed(); await("저장 마무리") { saving() == 0 } }
    }

    /** 꺼진 순간의 디스크 [crashed]에서 앱을 다시 켠다. 사진 주소가 절대 경로라 원래 자리에 되살린다. */
    private fun restartFrom(crashed: File) {
        store.clear()
        assertTrue(files.deleteRecursively())
        crashed.copyRecursively(files)
        enter()
    }

    private val latest = listOf("최신", "최신", "최신")

    @Test
    fun killedWhileStaging_reopensWithTheLatestEdit_andKeepsTheOldConfirmed() = listOf(true, false).forEach { withDraft ->
        editLatest(withDraft)
        restartFrom(confirmAndSnapshotAt("stage", skip = 5))
        assertEquals("초안=$withDraft", latest, shownKinds())
        vm.revertToConfirmedState()
        assertEquals("정식본은 바뀌기 전이다", listOf("옛것", "옛것", "옛것"), shownKinds())
    }

    /** 여섯 파일 중 앞의 몇 개만 바뀐 모든 경우. 정식본은 섞이지만 다시 열면 최신 편집이 보여야 한다. */
    @Test
    fun killedBetweenReplacements_reopensWithTheLatestEdit_overAnOlderDraft() = checkKilledBetweenReplacements(withDraft = true)

    @Test
    fun killedBetweenReplacements_reopensWithTheLatestEdit_withoutAnyDraft() = checkKilledBetweenReplacements(withDraft = false)

    private fun checkKilledBetweenReplacements(withDraft: Boolean) {
        for (replaced in 1..5) {
            editLatest(withDraft)
            val old = stateFiles().map { it.readBytes() }
            val crashed = confirmAndSnapshotAt("deleteDraft")
            stateFiles().drop(replaced).forEachIndexed { i, target ->
                val path = target.relativeTo(files).path
                File(crashed, path).copyTo(File(crashed, "$path.tmp"))
                File(crashed, path).writeBytes(old[replaced + i])
            }
            restartFrom(crashed)
            assertEquals("초안=$withDraft, 바뀐 파일=$replaced", latest, shownKinds())
            vm.saveEditsAndClearDraft(1); awaitConfirmed()
            assertFalse("다시 완료하면 초안이 정리된다", draft().exists())
            leaveAndReenter()
            assertEquals("다시 완료하면 정식본도 모두 최신이다", latest, shownKinds())
        }
    }

    @Test
    fun killedBeforeTheOldDraftIsDeleted_doesNotPutTheOlderDraftOnTop() {
        editLatest(withDraft = true)
        restartFrom(confirmAndSnapshotAt("deleteDraft"))
        assertEquals(latest, shownKinds())
        vm.revertToConfirmedState()
        assertEquals("정식본도 최신이다", latest, shownKinds())
    }

    /** 누끼 사진도 중단 뒤 초안 쪽 사본으로 열린다(완료가 끝나며 지우는 초안 폴더를 가리키지 않아야 한다). */
    @Test
    fun killedWithACutoutSticker_keepsTheCutoutReadable() = listOf("stage" to 5, "deleteDraft" to 0).forEach { (caller, skip) ->
        open()
        val original = File(files, "sticker_originals/1/a.jpg").apply { parentFile!!.mkdirs(); writeText("사진") }
        val cut = File(context.cacheDir, "photo_stickers/a.png").apply { parentFile!!.mkdirs(); writeText("누끼") }
        vm.addPlacedPhotoSticker(
            PhotoStickerItem(
                id = "a", originalUri = Uri.fromFile(original), displayedUri = Uri.fromFile(cut),
                removedBgUri = Uri.fromFile(cut), isBackgroundRemoved = true, offset = Offset(1f, 2f)
            )
        )
        restartFrom(confirmAndSnapshotAt(caller, skip))
        val sticker = vm.photoStickers.value.single()
        assertTrue("[$caller] 누끼가 유지된다", sticker.isBackgroundRemoved)
        assertEquals("누끼", File(sticker.removedBgUri!!.path!!).readText())
    }

    @Test
    fun latestDraftCannotBeSaved_replacesNothing_andRetryWorks() {
        open()
        decorate("옛것"); vm.saveEditsAndClearDraft(1); awaitConfirmed()
        val old = stateFiles().map { it.readText() }
        File(files, "drafts").deleteRecursively()
        val blocker = File(files, "drafts").apply { writeText("폴더를 만들 수 없게 막음") }
        decorate("최신")
        vm.saveEditsAndClearDraft(1)
        awaitConfirmed(ConfirmSaveState.Failed)
        assertEquals("정식 파일은 하나도 바뀌지 않는다", old, stateFiles().map { it.readText() })
        assertTrue("준비 파일도 남지 않는다", files.walkTopDown().none { it.name.endsWith(".tmp") })
        assertEquals("화면의 편집은 그대로다", latest, shownKinds())
        assertTrue(blocker.delete())
        vm.acknowledgeConfirmSaveResult()
        vm.saveEditsAndClearDraft(1); awaitConfirmed()
        assertFalse(draft().exists())
        leaveAndReenter()
        assertEquals(latest, shownKinds())
    }

    /** 교체가 중간에 실패해도(앱은 살아 있음) 누른 순간의 상태가 초안에 남는다. */
    @Test
    fun replacementFailsMidway_keepsTheLatestDraft() {
        open()
        decorate("옛것"); vm.saveEditsAndClearDraft(1); awaitConfirmed()
        val lastTarget = stateFiles().last()
        assertTrue(lastTarget.delete())
        File(lastTarget, "막음").apply { parentFile!!.mkdirs(); writeText("파일로 바꿀 수 없게 막음") }
        decorate("최신")
        vm.saveEditsAndClearDraft(1)
        awaitConfirmed(ConfirmSaveState.Failed)
        assertEquals(listOf("최신"), draftTexts())
        assertTrue(lastTarget.deleteRecursively())
        leaveAndReenter()
        assertEquals(latest, shownKinds())
    }

    /** 앞선 자동저장 → 완료 → 완료 뒤 편집이 한 줄로 밀려 있어도 완료는 누른 순간을, 초안은 마지막 편집을 남긴다. */
    @Test
    fun editsBeforeAndAfterConfirm_queuedBehindASlowDraft_keepTheirOrder() {
        open()
        vm.setTextStickers(listOf(text("a")))
        val gate = holdFileWorkIn("saveDraftAtomically")
        vm.flushDraftNow(); awaitHeld()
        vm.setTextStickers(listOf(text("b")))
        vm.saveEditsAndClearDraft(1)
        vm.setTextStickers(listOf(text("c")))
        vm.flushDraftNow(); repeat(5) { idle(); Thread.sleep(2) }
        gate.countDown(); awaitConfirmed()
        assertEquals("완료는 누른 순간의 상태", listOf("b"), confirmedTexts())
        leaveAndReenter()
        assertEquals("그 뒤의 편집은 초안에 남는다", listOf("c"), shown())
    }

    /** 완료 직전 초안을 쓰는 동안 들어온 편집도 완료가 지우지 않는다. */
    @Test
    fun editWhileTheLatestDraftIsBeingSaved_isKept() {
        open()
        vm.setTextStickers(listOf(text("a")))
        val gate = holdFileWorkIn("saveDraftAtomically")
        vm.saveEditsAndClearDraft(1); awaitHeld()
        vm.setTextStickers(listOf(text("a"), text("b")))
        gate.countDown(); awaitConfirmed()
        assertEquals(listOf("a"), confirmedTexts())
        leaveAndReenter()
        assertEquals(listOf("a", "b"), shown())
    }

    // ---- 늦은 저장과 엽서 삭제 (179일차) ----

    private fun remainingFiles() = files.walkTopDown().filter { it.isFile }.map { it.relativeTo(files).path }.toList()

    /** 갤러리에서 누른 삭제. 반환값이 1이 되면 끝난 것이다. */
    private fun deleteFromGallery(id: Long = 1): () -> Boolean {
        var done = false
        exit.launch(Dispatchers.Main) {
            PostcardDeletionManager(context, repo).deletePostcards(listOf(start.copy(id = id)))
            done = true
        }
        return { done }
    }

    /** 대기 상한 2초를 넘긴 저장이 [caller]에서 아직 파일을 쓰는 동안 화면을 떠나 갤러리에서 지운다. */
    private fun checkGalleryDeleteDuringSlowSave(caller: String, skip: Int, save: () -> Unit) {
        open()
        decorate("a")
        val gate = holdFileWorkIn(caller, skip)
        save(); awaitHeld()
        await("상한 시간 뒤 나가기", startLeaving())
        store.clear()
        val deleted = deleteFromGallery()
        await("DB 행 삭제") { synchronized(writes) { deletedRows.isNotEmpty() } }
        repeat(20) { idle(); Thread.sleep(2) }
        gate.countDown()
        await("삭제", deleted)
        repeat(50) { idle(); Thread.sleep(2) }
        assertEquals("[$caller] 지운 엽서의 파일이 다시 생기지 않는다", emptyList<String>(), remainingFiles())
    }

    @Test
    fun galleryDelete_duringASlowConfirm_leavesNoFiles() =
        checkGalleryDeleteDuringSlowSave("stage", skip = 5) { vm.saveEditsAndClearDraft(1) }

    @Test
    fun galleryDelete_duringASlowDraftSave_leavesNoFiles() =
        checkGalleryDeleteDuringSlowSave("saveDraftAtomically", skip = 0) { vm.flushDraftNow() }

    @Test
    fun galleryDelete_doesNotWaitForAnotherPostcard() {
        open()
        decorate("a")
        val gate = holdFileWorkIn("stage", skip = 5)
        vm.saveEditsAndClearDraft(1); awaitHeld()
        await("다른 엽서 삭제", deleteFromGallery(id = 2))
        assertEquals("1번의 저장은 아직 붙잡혀 있다", 1L, gate.count)
        gate.countDown(); awaitConfirmed()
        assertEquals(listOf("a"), confirmedTexts())
    }

    /** 저장을 기다리는 사이 갤러리를 떠나도, 이미 지운 행의 파일 정리까지는 끝낸다. */
    @Test
    fun galleryDelete_finishesCleanup_evenIfTheGalleryCloses() {
        open()
        decorate("a")
        val gate = holdFileWorkIn("stage", skip = 5)
        vm.saveEditsAndClearDraft(1); awaitHeld()
        val gallery = exit.launch(Dispatchers.Main) {
            PostcardDeletionManager(context, repo).deletePostcards(listOf(start))
        }
        await("DB 행 삭제") { synchronized(writes) { deletedRows.isNotEmpty() } }
        gallery.cancel()
        gate.countDown()
        await("정리") { gallery.isCompleted }
        assertEquals(emptyList<String>(), remainingFiles())
    }

    @Test
    fun detailDelete_duringASlowConfirm_leavesNoFiles() {
        open()
        decorate("a")
        val gate = holdFileWorkIn("stage", skip = 5)
        vm.saveEditsAndClearDraft(1); awaitHeld()
        vm.deletePostcard()
        repeat(20) { idle(); Thread.sleep(2) }
        gate.countDown()
        await("삭제") { vm.deleteState.value is PostcardDeleteState.Deleted }
        await("저장 마무리") { saving() == 0 }
        repeat(20) { idle(); Thread.sleep(2) }
        assertEquals(emptyList<String>(), remainingFiles())
    }

    // ---- 초안 누끼 교체 (179일차) ----

    private fun cutoutSticker(id: String, cutout: File): PhotoStickerItem {
        val original = File(files, "sticker_originals/1/$id.jpg").apply { parentFile!!.mkdirs(); writeText("사진") }
        return PhotoStickerItem(
            id = id, originalUri = Uri.fromFile(original), displayedUri = Uri.fromFile(cutout),
            removedBgUri = Uri.fromFile(cutout), isBackgroundRemoved = true, offset = Offset(1f, 2f)
        )
    }

    private fun cachedCutout(name: String, content: String) =
        File(context.cacheDir, "photo_stickers/$name.png").apply { parentFile!!.mkdirs(); writeText(content) }

    /** 초안 저장이 누끼 하나에서 실패하면, 저장돼 있던 초안의 다른 누끼도 바뀌지 않는다. */
    @Test
    fun draftCutoutCopyFails_keepsTheStoredDraftCutouts() {
        open()
        vm.addPlacedPhotoSticker(cutoutSticker("a", cachedCutout("a1", "옛 누끼 a")))
        vm.addPlacedPhotoSticker(cutoutSticker("b", cachedCutout("b1", "옛 누끼 b")))
        vm.flushDraftNow(); awaitDraftSaved()
        val dir = PostcardDraftStorage.draftStickerBackgroundDir(files, 1)
        assertEquals("옛 누끼 a", File(dir, "a.png").readText())

        val missing = cachedCutout("b2", "새 누끼 b")
        vm.setPhotoStickers(listOf(cutoutSticker("a", cachedCutout("a2", "새 누끼 a")), cutoutSticker("b", missing)))
        assertTrue(File(dir, "b.png").delete()); assertTrue(missing.delete())
        vm.flushDraftNow()
        await("초안 저장 실패") { vm.draftSaveStatus.value == DraftSaveStatus.Failed }
        assertEquals("옛 누끼 a", File(dir, "a.png").readText())
        assertEquals("준비 파일이 남지 않는다", emptyList<String>(), remainingFiles().filter { it.endsWith(".tmp") })
    }
}
