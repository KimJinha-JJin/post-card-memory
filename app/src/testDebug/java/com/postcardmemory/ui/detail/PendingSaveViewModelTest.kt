package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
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
    @Volatile private var failures = 0
    /** DB 쓰기를 이 래치가 열릴 때까지 붙잡는다. */
    @Volatile private var hold: CountDownLatch? = null
    @Volatile private var entered = CountDownLatch(1)
    /** 배경 스레드의 파일 접근을 이 래치가 열릴 때까지 붙잡는다. */
    @Volatile private var holdFiles: CountDownLatch? = null
    private lateinit var files: File
    private lateinit var vm: DetailViewModel
    private var store = ViewModelStore()
    private var exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @After fun tearDown() { hold?.countDown(); holdFiles?.countDown(); store.clear(); exit.cancel() }

    private fun gate(latch: CountDownLatch) {
        entered.countDown()
        check(latch.await(20, TimeUnit.SECONDS)) { "붙잡은 저장이 풀리지 않음" }
    }

    private fun open() {
        store.clear(); exit.cancel()
        store = ViewModelStore()
        exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        synchronized(writes) { row = start; writes.clear() }
        failures = 0; hold = null; holdFiles = null; entered = CountDownLatch(1)
        val dao = Proxy.newProxyInstance(PostcardDao::class.java.classLoader, arrayOf(PostcardDao::class.java)) { _, m, args ->
            when (m.name) {
                "getPostcardById" -> synchronized(writes) { row }
                "getAllPostcards", "getFutureMailPostcards" -> flowOf(listOf(start))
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
        val context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir(): File {
                if (Thread.currentThread() !== main) holdFiles?.let(::gate)
                return files
            }
            override fun getCacheDir() = cache
        }
        val repo = PostcardRepository(dao)
        vm = DetailViewModel(repo, PostcardDeletionManager(context, repo), context, exit)
        store.put("vm", vm)
        vm.loadPostcard(1)
        vm.loadStickerSealStateAndAutoRestoreDraft(1)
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
}
