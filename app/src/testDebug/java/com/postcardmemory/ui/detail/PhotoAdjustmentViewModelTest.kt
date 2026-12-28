package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.os.Looper
import androidx.lifecycle.viewModelScope
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.utils.PostcardDeletionManager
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
import org.junit.Assert.assertNull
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
import java.lang.reflect.Proxy
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 172일차 사진 조정 9종(크기·블러·위치·확대): 실제 DetailViewModel + 실제 PostcardRepository, DAO만 메모리
 * Fake. [rows]가 "Room에 실제로 있는 값"이다. 9종을 같은 표로 돌려 한 종류만 다르게 동작하는 일을 막는다.
 * 공통화 전 코드에서 먼저 통과시킨 시험이라, 공통화 전후 동작이 같은지의 기준이다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class PhotoAdjustmentViewModelTest {
    @get:Rule val temp = TemporaryFolder()

    /** 값은 한 칸이면 [v], 위치면 [v, -v]로 넣어 가로·세로가 뒤바뀌는 실수도 잡는다. */
    private class Kind(
        val daoCall: String,
        val min: Float,
        val max: Float,
        val message: String,
        val read: (Postcard) -> List<Float>,
        val write: (Postcard, List<Float>) -> Postcard,
        val preview: (DetailViewModel, List<Float>) -> Unit,
        val save: (DetailViewModel, List<Float>) -> Unit
    ) {
        val isOffset get() = min == -1f
        fun value(v: Float) = if (isOffset) listOf(v, -v) else listOf(v)
        /** 범위 안의 서로 다른 값 셋. */
        val samples = listOf(.25f, .45f, .8f).map { value(min + (max - min) * it) }
    }

    private val kinds = listOf(
        Kind("updatePostcardStampPhotoScale", .7f, 1.3f, "사진 크기를 저장하지 못했어.",
            { listOf(it.stampPhotoScale) }, { p, v -> p.copy(stampPhotoScale = v[0]) },
            { vm, v -> vm.setStampPhotoScalePreview(v[0]) }, { vm, v -> vm.saveStampPhotoScale(v[0]) }),
        Kind("updatePostcardPolaroidPhotoScale", .75f, 1.05f, "사진 크기를 저장하지 못했어.",
            { listOf(it.polaroidPhotoScale) }, { p, v -> p.copy(polaroidPhotoScale = v[0]) },
            { vm, v -> vm.setPolaroidPhotoScalePreview(v[0]) }, { vm, v -> vm.savePolaroidPhotoScale(v[0]) }),
        Kind("updatePostcardPhotoEdgeBlur", 0f, 1f, "가장자리 블러를 저장하지 못했어.",
            { listOf(it.photoEdgeBlur) }, { p, v -> p.copy(photoEdgeBlur = v[0]) },
            { vm, v -> vm.setPhotoEdgeBlurPreview(v[0]) }, { vm, v -> vm.savePhotoEdgeBlur(v[0]) }),
        Kind("updatePostcardStampPhotoOffset", -1f, 1f, "사진 위치를 저장하지 못했어.",
            { listOf(it.stampPhotoOffsetX, it.stampPhotoOffsetY) }, { p, v -> p.copy(stampPhotoOffsetX = v[0], stampPhotoOffsetY = v[1]) },
            { vm, v -> vm.setStampPhotoOffsetPreview(v[0], v[1]) }, { vm, v -> vm.saveStampPhotoOffset(v[0], v[1]) }),
        Kind("updatePostcardPolaroidPhotoOffset", -1f, 1f, "사진 위치를 저장하지 못했어.",
            { listOf(it.polaroidPhotoOffsetX, it.polaroidPhotoOffsetY) }, { p, v -> p.copy(polaroidPhotoOffsetX = v[0], polaroidPhotoOffsetY = v[1]) },
            { vm, v -> vm.setPolaroidPhotoOffsetPreview(v[0], v[1]) }, { vm, v -> vm.savePolaroidPhotoOffset(v[0], v[1]) }),
        Kind("updatePostcardTapedFilmPhotoOffset", -1f, 1f, "사진 위치를 저장하지 못했어.",
            { listOf(it.tapedFilmPhotoOffsetX, it.tapedFilmPhotoOffsetY) }, { p, v -> p.copy(tapedFilmPhotoOffsetX = v[0], tapedFilmPhotoOffsetY = v[1]) },
            { vm, v -> vm.setTapedFilmPhotoOffsetPreview(v[0], v[1]) }, { vm, v -> vm.saveTapedFilmPhotoOffset(v[0], v[1]) }),
        Kind("updatePostcardStampPhotoZoom", 1f, 3f, "사진 확대 배율을 저장하지 못했어.",
            { listOf(it.stampPhotoZoom) }, { p, v -> p.copy(stampPhotoZoom = v[0]) },
            { vm, v -> vm.setStampPhotoZoomPreview(v[0]) }, { vm, v -> vm.saveStampPhotoZoom(v[0]) }),
        Kind("updatePostcardPolaroidPhotoZoom", 1f, 3f, "사진 확대 배율을 저장하지 못했어.",
            { listOf(it.polaroidPhotoZoom) }, { p, v -> p.copy(polaroidPhotoZoom = v[0]) },
            { vm, v -> vm.setPolaroidPhotoZoomPreview(v[0]) }, { vm, v -> vm.savePolaroidPhotoZoom(v[0]) }),
        Kind("updatePostcardTapedFilmPhotoZoom", 1f, 3f, "사진 확대 배율을 저장하지 못했어.",
            { listOf(it.tapedFilmPhotoZoom) }, { p, v -> p.copy(tapedFilmPhotoZoom = v[0]) },
            { vm, v -> vm.setTapedFilmPhotoZoomPreview(v[0]) }, { vm, v -> vm.saveTapedFilmPhotoZoom(v[0]) })
    )

    private val rows = mutableMapOf<Long, Postcard>()
    private val calls = mutableListOf<Pair<String, List<Any?>>>()
    private val messages = mutableListOf<String>()
    @Volatile private var failNext = false
    @Volatile private var beforeRead: ((Long) -> Unit)? = null
    @Volatile private var afterRead: (() -> Unit)? = null
    /** 다음 쓰기 하나를 이 래치가 열릴 때까지 붙잡는다(저장 경합을 결정적으로 재현). */
    @Volatile private var hold: CountDownLatch? = null
    @Volatile private var entered = CountDownLatch(1)
    @Volatile private var afterWrite: CountDownLatch? = null
    private lateinit var vm: DetailViewModel
    private lateinit var newEditor: () -> DetailViewModel
    private lateinit var start: Postcard
    private var exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @After fun tearDown() { hold?.countDown(); exit.cancel() }

    private fun open(load: Boolean = true, card: Postcard = Postcard(id = 1, imagePath = "x", title = "엽서")) {
        exit.cancel()
        exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        start = card
        synchronized(rows) { rows.clear(); rows[1] = start; rows[2] = start.copy(id = 2); calls.clear() }
        messages.clear(); failNext = false; hold = null; entered = CountDownLatch(1); afterWrite = null
        val dao = Proxy.newProxyInstance(PostcardDao::class.java.classLoader, arrayOf(PostcardDao::class.java)) { _, m, args ->
            when (m.name) {
                "getPostcardById" -> {
                    val id = args[0] as Long
                    beforeRead?.invoke(id)
                    synchronized(rows) { rows[id] }.also { afterRead?.invoke() }
                }
                "getAllPostcards", "getFutureMailPostcards" -> flowOf(rows.values.toList())
                "updatePostcardBackgroundState" -> synchronized(rows) {
                    rows[1] = rows.getValue(1).copy(backgroundColorArgb = args[1] as Long, backgroundPattern = args[3] as String); Unit
                }
                "toString" -> "FakePostcardDao"
                else -> {
                    val kind = kinds.firstOrNull { it.daoCall == m.name } ?: return@newProxyInstance Unit
                    hold?.let { gate ->
                        hold = null
                        entered.countDown()
                        check(gate.await(20, TimeUnit.SECONDS)) { "붙잡은 쓰기가 풀리지 않음" }
                    }
                    synchronized(rows) {
                        if (failNext) { failNext = false; throw IllegalStateException("저장 실패 주입") }
                        val id = args[0] as Long
                        val value = args.drop(1).filterIsInstance<Float>()
                        rows[id] = kind.write(rows.getValue(id), value)
                        calls += m.name to listOf(id) + value
                    }
                    afterWrite?.let { done ->
                        afterWrite = null
                        done.countDown()
                    }
                    Unit
                }
            }
        } as PostcardDao
        val files = temp.newFolder()
        val cache = temp.newFolder()
        val context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir() = files
            override fun getCacheDir() = cache
        }
        val repo = PostcardRepository(dao)
        newEditor = { DetailViewModel(repo, PostcardDeletionManager(context, repo), context, exit) }
        vm = newEditor()
        exit.launch { vm.textScaleSaveErrors.collect { messages += it } }
        if (load) { vm.loadPostcard(1); await("엽서 로드") { ui()?.id == 1L } }
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))

    private fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            idle()
            if (condition()) return
            Thread.sleep(2)
        }
        fail("대기 실패: $label")
    }

    /** 나가기 직전과 같은 방법으로 진행 중인 저장을 모두 끝낸다. */
    private fun settle() {
        var done = false
        exit.launch(Dispatchers.Main) { vm.awaitPendingStyleSaves(); done = true }
        await("저장 마무리") { done }
        repeat(3) { idle() }
    }

    private fun ui() = vm.postcard.value
    private fun room(id: Long = 1) = synchronized(rows) { rows.getValue(id) }
    private fun written() = synchronized(rows) { calls.toList() }
    private fun saving() = vm.viewModelScope.coroutineContext.job.children.count { !it.isCompleted }
    /** 가상 시계를 앞당기지 않고(2초 상한 조기 만료 방지) 메인 루퍼의 준비된 작업만 처리한다. */
    private fun awaitNoClockAdvance(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(2)
        }
        fail("대기 실패: $label")
    }
    private fun awaitIdleViewModel() = awaitNoClockAdvance("초기 작업 마무리") { saving() == 0 }
    private fun settleWithoutClockSkew() {
        var done = false
        exit.launch(Dispatchers.Main) { vm.awaitPendingStyleSaves(); done = true }
        awaitNoClockAdvance("저장 마무리") { done }
        awaitNoClockAdvance("남은 작업 마무리") { saving() == 0 }
    }
    private fun holdNext(): CountDownLatch = CountDownLatch(1).also { entered = CountDownLatch(1); hold = it }
    private fun afterNextWrite(): CountDownLatch = CountDownLatch(1).also { afterWrite = it }
    private fun awaitHeld() = await("쓰기 붙잡힘") { entered.count == 0L }

    private fun forEachKind(block: (Kind) -> Unit) = kinds.forEach { kind ->
        open()
        try { block(kind) } catch (e: Throwable) { throw AssertionError("[${kind.daoCall}] ${e.message}", e) }
    }

    @Test
    fun save_writesOnlyItsOwnColumnsOnce() = forEachKind { kind ->
        val value = kind.samples[0]
        kind.save(vm, value)
        assertEquals("화면은 저장을 기다리지 않고 바뀐다", kind.write(start, value), ui())
        settle()
        assertEquals(listOf(kind.daoCall to listOf<Any?>(1L) + value), written())
        assertEquals(kind.write(start, value), room())
        assertEquals(kind.write(start, value), ui())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun saveAndPreview_keepValuesInsideTheAllowedRange() = forEachKind { kind ->
        for ((raw, expected) in listOf(
            -99f to kind.min, 99f to kind.max, kind.min to kind.min, kind.max to kind.max
        )) {
            val input = if (kind.isOffset) listOf(raw, -raw) else listOf(raw)
            kind.preview(vm, input)
            assertEquals("미리보기 $raw", kind.value(expected), kind.read(ui()!!))
            kind.save(vm, input)
            settle()
            assertEquals("화면 $raw", kind.value(expected), kind.read(ui()!!))
            assertEquals("Room $raw", kind.value(expected), kind.read(room()))
        }
    }

    @Test
    fun preview_changesScreenOnly() = forEachKind { kind ->
        kind.samples.forEach { kind.preview(vm, it) }
        settle()
        assertEquals(kind.write(start, kind.samples.last()), ui())
        assertEquals(start, room())
        assertTrue(written().isEmpty())
        assertFalse("미리보기는 되돌리기 기록을 만들지 않는다", vm.canUndoPhotoTransform.value)
    }

    @Test
    fun sameValue_isStillWritten() = forEachKind { kind ->
        val same = kind.read(start)
        kind.save(vm, same)
        settle()
        assertEquals(listOf(kind.daoCall to listOf<Any?>(1L) + same), written())
        assertEquals(start, ui())
    }

    @Test
    fun rapidSaves_cancelTheMiddleOneAndEndOnTheLast() = forEachKind { kind ->
        val (a, b, c) = kind.samples
        val gate = holdNext()
        kind.save(vm, a); awaitHeld()
        kind.save(vm, b); repeat(3) { idle() }
        kind.save(vm, c); repeat(3) { idle() }
        gate.countDown()
        settle()
        assertEquals("이미 쓰던 첫 값과 마지막 값만 쓴다", listOf(a, c), written().map { it.second.drop(1) })
        assertEquals(kind.write(start, c), room())
        assertEquals(kind.write(start, c), ui())
        assertTrue("취소는 실패 안내를 띄우지 않는다", messages.isEmpty())
    }

    private fun leave(editor: DetailViewModel) {
        var left = false
        exit.launch(Dispatchers.Main) { editor.awaitPendingStyleSaves(); left = true }
        await("화면 이탈 또는 대기 상한") { left }
    }

    @Test
    fun twoEditors_lateFirstWriteCannotReplaceSecondEdit() = forEachKind { kind ->
        val second = newEditor()
        second.loadPostcard(1)
        await("같은 엽서의 둘째 화면") { second.postcard.value == start }
        val gate = holdNext()
        try {
            kind.save(vm, kind.samples[0])
            awaitHeld()
            kind.save(second, kind.samples[1])
            leave(second)
        } finally {
            gate.countDown()
        }
        settleWithoutClockSkew()
        awaitNoClockAdvance("둘째 저장 완료") { written().size == 2 }
        assertEquals(listOf(kind.samples[0], kind.samples[1]), written().map { it.second.drop(1) })
        assertEquals(second.postcard.value, room())
    }

    @Test
    fun secondEditor_doesNotShowAReadThatPredatesTheFirstEditorsCommit() {
        open()
        val next = newEditor()
        val read = CountDownLatch(1)
        val resume = CountDownLatch(1)
        afterRead = {
            read.countDown()
            check(resume.await(20, TimeUnit.SECONDS))
        }
        try {
            next.loadPostcard(1)
            awaitNoClockAdvance("이전 값 조회") { read.count == 0L }
            afterRead = null
            val kind = kinds[6]
            kind.save(vm, kind.samples[2])
            settleWithoutClockSkew()
            assertEquals(kind.samples[2], kind.read(room()))
        } finally {
            resume.countDown()
        }
        awaitNoClockAdvance("둘째 화면 로드") { next.postcard.value != null }
        assertEquals(room(), next.postcard.value)
    }

    @Test
    fun exitTimeoutThenReopen_keepsQueuedSaveAfterViewModelCancellation() {
        open()
        val kind = kinds[6]
        val gate = holdNext()
        val next = newEditor()
        try {
            kinds[0].save(vm, kinds[0].samples[0])
            awaitHeld()
            kind.save(vm, kind.samples[1])
            leave(vm)
            assertTrue(written().isEmpty())
            vm.viewModelScope.cancel()
            next.loadPostcard(1)
        } finally {
            gate.countDown()
        }
        awaitNoClockAdvance("재진입과 이전 화면 종료") {
            next.postcard.value != null && vm.viewModelScope.coroutineContext.job.isCompleted
        }
        assertEquals(kind.samples[1], kind.read(room()))
        assertEquals(room(), next.postcard.value)
    }

    private fun checkQueuedSwitch(kind: Kind, saveSecond: Boolean) {
        val other = kinds.first { it !== kind }
        val (requested, preview, second) = kind.samples
        synchronized(rows) { rows[2] = kind.write(rows.getValue(2), second) }
        val gate = holdNext()
        try {
            other.save(vm, other.samples[0])
            awaitHeld()
            kind.save(vm, requested)
            kind.preview(vm, preview)
            vm.loadPostcard(2)
            awaitNoClockAdvance("둘째 엽서") { ui()?.id == 2L }
            if (saveSecond) kind.save(vm, preview)
            assertTrue(written().isEmpty())
        } finally {
            gate.countDown()
        }
        settleWithoutClockSkew()
        assertEquals(requested, kind.read(room(1)))
        assertEquals(if (saveSecond) preview else second, kind.read(room(2)))
        assertEquals(room(2), ui())
    }

    @Test
    fun queuedSave_usesRequestedValueAfterSwitch() = forEachKind { checkQueuedSwitch(it, false) }

    @Test
    fun sameKindOnSecondPostcard_doesNotCancelFirstSave() = forEachKind { checkQueuedSwitch(it, true) }

    @Test
    fun oldFailure_doesNotRollbackMatchingValueOnSecondPostcard() = forEachKind { kind ->
        val value = kind.samples[0]
        synchronized(rows) { rows[2] = kind.write(rows.getValue(2), value) }
        val gate = holdNext()
        try {
            failNext = true
            kind.save(vm, value)
            awaitHeld()
            vm.loadPostcard(2)
            awaitNoClockAdvance("둘째 엽서") { ui()?.id == 2L }
        } finally {
            gate.countDown()
        }
        settleWithoutClockSkew()
        assertEquals(start, room(1))
        assertEquals(room(2), ui())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun reopeningFirstPostcard_readsAfterItsPendingSave() = forEachKind { kind ->
        val value = kind.samples[0]
        val gate = holdNext()
        try {
            kind.save(vm, value)
            awaitHeld()
            vm.loadPostcard(2)
            awaitNoClockAdvance("둘째 엽서") { ui()?.id == 2L }
            vm.loadPostcard(1)
        } finally {
            gate.countDown()
        }
        awaitIdleViewModel()
        assertEquals(kind.write(start, value), room(1))
        assertEquals(room(1), ui())
    }

    @Test
    fun requestingVisibleCardAgain_supersedesSlowLoad() {
        open()
        val reading = CountDownLatch(1)
        val gate = CountDownLatch(1)
        beforeRead = { id ->
            if (id == 2L) {
                reading.countDown()
                check(gate.await(20, TimeUnit.SECONDS))
            }
        }
        try {
            vm.loadPostcard(2)
            awaitNoClockAdvance("둘째 엽서 읽기 시작") { reading.count == 0L }
            vm.loadPostcard(1)
        } finally {
            gate.countDown()
        }
        awaitIdleViewModel()
        assertEquals(room(1), ui())
    }

    @Test
    fun save_writesTheLatestScreenValueAtWriteTime() = forEachKind { kind ->
        val other = kinds.first { it !== kind }
        val gate = holdNext()
        other.save(vm, other.samples[0]); awaitHeld()
        kind.save(vm, kind.samples[0]); repeat(3) { idle() }
        kind.preview(vm, kind.samples[2])
        gate.countDown()
        settle()
        val expected = kind.write(other.write(start, other.samples[0]), kind.samples[2])
        assertEquals("줄을 서는 동안 바뀐 화면 값을 쓴다", expected, room())
        assertEquals(expected, ui())
    }

    @Test
    fun failure_restoresPreviousValue_tellsOnce_andRetryWorks() = forEachKind { kind ->
        failNext = true
        kind.save(vm, kind.samples[0])
        settle()
        assertEquals(start, ui())
        assertEquals(start, room())
        assertEquals(listOf(kind.message), messages)

        kind.save(vm, kind.samples[1])
        settle()
        assertEquals(kind.write(start, kind.samples[1]), room())
        assertEquals(1, messages.size)
    }

    @Test
    fun failure_doesNotOverwriteANewerScreenValue() = forEachKind { kind ->
        val gate = holdNext()
        failNext = true
        kind.save(vm, kind.samples[0]); awaitHeld()
        kind.preview(vm, kind.samples[1])
        gate.countDown()
        settle()
        assertEquals(kind.write(start, kind.samples[1]), ui())
        assertEquals(start, room())
        assertEquals(listOf(kind.message), messages)
    }

    /**
     * 지금 동작을 기록해 둔 시험이다(바람직하다는 뜻이 아니다). 미리보기가 화면 값을 먼저 바꾸므로 저장이
     * 보는 "이전 값"도 이미 새 값이고, 그래서 저장에 실패해도 화면이 원래 값으로 돌아가지 않는다.
     * 별도 작업에서 고치면 이 시험의 기대값도 [start]로 바꾼다.
     */
    @Test
    fun knownBehavior_failureAfterPreview_leavesScreenOnTheUnsavedValue() = forEachKind { kind ->
        kind.preview(vm, kind.samples[0])
        failNext = true
        kind.save(vm, kind.samples[0])
        settle()
        assertEquals(listOf(kind.message), messages)
        assertEquals(start, room())
        assertEquals(kind.write(start, kind.samples[0]), ui())
    }

    @Test
    fun undoRedo_restoreEachKindOnScreenAndRoom_andTouchNothingElse() = forEachKind { kind ->
        val value = kind.samples[0]
        vm.recordPhotoTransformSnapshotForUndo()
        assertTrue(vm.canUndoPhotoTransform.value)
        kind.preview(vm, value); kind.save(vm, value); settle()

        vm.undoPhotoTransformChange()
        assertEquals("화면은 바로 돌아온다", start, ui())
        assertFalse(vm.canUndoPhotoTransform.value); assertTrue(vm.canRedoPhotoTransform.value)
        settle(); assertEquals(start, room())

        vm.redoPhotoTransformChange()
        assertTrue(vm.canUndoPhotoTransform.value); assertFalse(vm.canRedoPhotoTransform.value)
        settle()
        assertEquals(kind.write(start, value), ui()); assertEquals(kind.write(start, value), room())
        assertEquals("바뀐 종류만 다시 쓴다", setOf(kind.daoCall), written().map { it.first }.toSet())
        assertEquals(3, written().size)
    }

    @Test
    fun undoRedo_replayMixedEditsInOrder() {
        open()
        val states = mutableListOf(start)
        kinds.forEach { kind ->
            vm.recordPhotoTransformSnapshotForUndo()
            kind.save(vm, kind.samples[1]); settle()
            states += ui()!!
        }
        for (i in states.lastIndex - 1 downTo 0) { vm.undoPhotoTransformChange(); settle(); assertEquals(states[i], ui()); assertEquals(states[i], room()) }
        val before = written().size
        vm.undoPhotoTransformChange(); settle()
        assertEquals("빈 기록은 아무것도 하지 않는다", before, written().size)
        for (i in 1..states.lastIndex) { vm.redoPhotoTransformChange(); settle(); assertEquals(states[i], ui()); assertEquals(states[i], room()) }

        // 한 기록에 여러 종류가 함께 바뀐 경우(두 손가락 조정)도 한 번에 돌아온다.
        val beforePinch = ui()!!
        vm.recordPhotoTransformSnapshotForUndo()
        kinds.forEach { it.save(vm, it.samples[2]) }; settle()
        vm.undoPhotoTransformChange(); settle()
        assertEquals(beforePinch, ui()); assertEquals(beforePinch, room())
    }

    @Test
    fun history_limitAndRedoReset() {
        open()
        val zoom = kinds[6]
        repeat(51) { vm.recordPhotoTransformSnapshotForUndo(); zoom.save(vm, listOf(1f + (it + 1) / 100f)) }
        settle()
        var undone = 0
        while (vm.canUndoPhotoTransform.value) { vm.undoPhotoTransformChange(); undone++ }
        settle()
        assertEquals("최근 50번까지만", 50, undone)
        assertEquals(1.01f, ui()!!.stampPhotoZoom, 0f); assertEquals(1.01f, room().stampPhotoZoom, 0f)
        assertTrue(vm.canRedoPhotoTransform.value)
        vm.recordPhotoTransformSnapshotForUndo()
        assertFalse("새 편집은 다시 실행을 비운다", vm.canRedoPhotoTransform.value)
        assertTrue(vm.canUndoPhotoTransform.value)
    }

    @Test
    fun undoFailure_keepsScreenAndHistoryMoved() = forEachKind { kind ->
        vm.recordPhotoTransformSnapshotForUndo()
        kind.save(vm, kind.samples[0]); settle()
        failNext = true
        vm.undoPhotoTransformChange(); settle()
        assertEquals("되돌리기 저장이 실패하면 저장돼 있던 값으로", kind.write(start, kind.samples[0]), ui())
        assertEquals(kind.write(start, kind.samples[0]), room())
        assertEquals(listOf(kind.message), messages)
        assertFalse(vm.canUndoPhotoTransform.value); assertTrue(vm.canRedoPhotoTransform.value)
    }

    /** 0과 -0은 같은 값이다. 상자에 담긴 Float로 비교하면 다르다고 나와 필요 없는 저장이 생긴다. */
    @Test
    fun undo_treatsNegativeZeroAsTheSameValue() {
        open(card = Postcard(id = 1, imagePath = "x", title = "엽서", stampPhotoOffsetX = -0f, stampPhotoOffsetY = -0f, photoEdgeBlur = -0f))
        vm.recordPhotoTransformSnapshotForUndo()
        vm.setStampPhotoOffsetPreview(0f, 0f); vm.setPhotoEdgeBlurPreview(0f)
        vm.undoPhotoTransformChange(); settle()
        assertTrue(written().isEmpty())

        failNext = true
        val gate = holdNext()
        vm.setStampPhotoOffsetPreview(.4f, .4f); vm.saveStampPhotoOffset(0f, 0f); awaitHeld()
        vm.setStampPhotoOffsetPreview(-0f, -0f); gate.countDown(); settle()
        assertEquals("같은 값으로 보고 되돌린다", .4f, ui()!!.stampPhotoOffsetX, 0f)
    }

    @Test
    fun history_isIndependentFromBackgroundAndDecorations() {
        open()
        vm.loadStickerSealStateAndAutoRestoreDraft(1); repeat(20) { idle(); Thread.sleep(2) }
        val text = TextStickerItem(text = "글")
        vm.recordPhotoTransformSnapshotForUndo(); kinds[0].save(vm, kinds[0].samples[0])
        vm.commitBackgroundColor(0xFFAACCEEL)
        vm.recordTextStickerSnapshotForUndo(); vm.setTextStickers(listOf(text))
        vm.recordSealSnapshotForUndo()
        settle()

        vm.undoPhotoTransformChange(); settle()
        assertEquals(start.stampPhotoScale, ui()!!.stampPhotoScale, 0f)
        assertEquals(0xFFAACCEEL, ui()!!.backgroundColorArgb); assertEquals(listOf(text), vm.textStickers.value)
        assertTrue(vm.canUndoBackground.value && vm.canUndoSticker.value && vm.canUndoSeal.value)

        vm.undoBackgroundChange(); vm.undoStickerChange(); vm.undoSealChange(); settle()
        assertFalse(vm.canUndoPhotoTransform.value); assertTrue(vm.canRedoPhotoTransform.value)
        vm.redoPhotoTransformChange(); settle()
        assertEquals(kinds[0].samples[0], kinds[0].read(room()))
        assertEquals(start.backgroundColorArgb, room().backgroundColorArgb)
    }

    @Test
    fun exit_waitsForEveryKindOfSave() = forEachKind { kind ->
        val gate = holdNext()
        kind.save(vm, kind.samples[0]); awaitHeld()
        var left = false
        exit.launch(Dispatchers.Main) { vm.awaitPendingStyleSaves(); left = true }
        repeat(5) { idle() }
        assertFalse("저장이 끝나기 전에 나가면 안 된다", left)
        gate.countDown()
        await("저장 뒤 나가기") { left }
        assertEquals(kind.write(start, kind.samples[0]), room())
    }

    @Test
    fun openingAnotherPostcard_clearsPhotoHistory_andWritesGoToThatPostcard() {
        open()
        vm.recordPhotoTransformSnapshotForUndo(); kinds[0].save(vm, kinds[0].samples[0]); settle()
        vm.recordPhotoTransformSnapshotForUndo(); vm.undoPhotoTransformChange(); settle()
        vm.loadPostcard(2); await("둘째 엽서") { ui()?.id == 2L }
        assertFalse(vm.canUndoPhotoTransform.value); assertFalse(vm.canRedoPhotoTransform.value)
        synchronized(rows) { calls.clear() }
        kinds.forEach { it.save(vm, it.samples[1]) }; settle()
        assertEquals(setOf<Any?>(2L), written().map { it.second.first() }.toSet())
        assertEquals(kinds.map { it.daoCall }.toSet(), written().map { it.first }.toSet())
    }

    @Test
    fun beforeLoading_nothingHappens() {
        open(load = false)
        kinds.forEach { it.preview(vm, it.samples[0]); it.save(vm, it.samples[0]) }
        vm.recordPhotoTransformSnapshotForUndo(); vm.undoPhotoTransformChange(); vm.redoPhotoTransformChange()
        settle()
        assertNull(ui()); assertTrue(written().isEmpty()); assertTrue(messages.isEmpty())
        assertFalse(vm.canUndoPhotoTransform.value); assertFalse(vm.canRedoPhotoTransform.value)
    }

    // ---- 사진 조정 저장 경합 재현 및 대조군 ----

    @Test
    fun previewThenSave_normalControl_updatesScreenAndRoomToAdjustedValue() = forEachKind { kind ->
        awaitIdleViewModel()
        val first = kind.samples[0]

        kind.preview(vm, first)
        assertEquals(kind.write(start, first), ui())
        assertEquals(start, room())
        assertTrue(written().isEmpty())
        assertEquals(0, saving())

        kind.save(vm, first)
        settleWithoutClockSkew()
        assertEquals(kind.write(start, first), ui())
        assertEquals(kind.write(start, first), room())
        assertEquals(listOf(kind.daoCall to listOf<Any?>(1L) + first), written())
        assertEquals(0, saving())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun previewDuringInFlightSave_keepsNewerPreviewWhenFirstSaveCompletes() = forEachKind { kind ->
        awaitIdleViewModel()
        val first = kind.samples[0]
        val second = kind.samples[2]

        kind.preview(vm, first)
        assertEquals(kind.write(start, first), ui())
        assertEquals(start, room())

        val gate = holdNext()
        try {
            kind.save(vm, first)
            awaitHeld()
            assertEquals(kind.write(start, first), ui())
            assertEquals(start, room())
            assertTrue(written().isEmpty())
            assertEquals(1, saving())

            // 두 번째 조정은 미리보기만 시작하고 아직 저장하지 않는다.
            kind.preview(vm, second)
            assertEquals(kind.write(start, second), ui())
            assertEquals(start, room())
            assertTrue(written().isEmpty())
            assertEquals(1, saving())
        } finally {
            gate.countDown()
        }

        settleWithoutClockSkew()
        assertEquals(0, saving())
        assertEquals(listOf(kind.daoCall to listOf<Any?>(1L) + first), written())
        assertEquals(kind.write(start, first), room())
        assertTrue(messages.isEmpty())
        assertEquals("첫 저장 완료가 최신 미리보기 값을 덮어쓰면 안 된다", kind.write(start, second), ui())
    }

    @Test
    fun previewWhileFirstSaveIsReturningToMain_keepsNewerPreviewOnScreen() = forEachKind { kind ->
        awaitIdleViewModel()
        val first = kind.samples[0]
        val second = kind.samples[2]

        kind.preview(vm, first)
        val gate = holdNext()
        val persisted = afterNextWrite()
        try {
            kind.save(vm, first)
            awaitHeld()
        } finally {
            gate.countDown()
        }
        // 메인 루퍼를 돌리지 않고 IO 쓰기 완료까지만 기다린다.
        assertTrue("첫 저장 IO 완료 대기", persisted.await(20, TimeUnit.SECONDS))
        assertEquals(kind.write(start, first), room())
        assertEquals(1, saving())

        kind.preview(vm, second)
        assertEquals(kind.write(start, second), ui())
        assertEquals(1, saving())

        settleWithoutClockSkew()
        assertEquals(0, saving())
        assertEquals(listOf(kind.daoCall to listOf<Any?>(1L) + first), written())
        assertEquals(kind.write(start, first), room())
        assertTrue(messages.isEmpty())
        assertEquals("메인 복귀 시점의 첫 저장 완료가 최신 미리보기를 덮어쓰면 안 된다", kind.write(start, second), ui())
    }

    @Test
    fun secondSaveAfterPreviewDuringFirstSave_convergesScreenAndRoomToSecondValue() = forEachKind { kind ->
        awaitIdleViewModel()
        val first = kind.samples[0]
        val second = kind.samples[2]

        kind.preview(vm, first)
        val gate = holdNext()
        try {
            kind.save(vm, first)
            awaitHeld()
            kind.preview(vm, second)
            assertEquals(kind.write(start, second), ui())
        } finally {
            gate.countDown()
        }

        settleWithoutClockSkew()
        assertEquals(kind.write(start, first), room())
        assertEquals(listOf(kind.daoCall to listOf<Any?>(1L) + first), written())

        // 두 번째 조정값까지 저장을 확정하면 최종 화면과 저장값이 두 번째 값으로 수렴한다.
        kind.save(vm, second)
        settleWithoutClockSkew()
        assertEquals(0, saving())
        assertEquals(kind.write(start, second), ui())
        assertEquals(kind.write(start, second), room())
        assertEquals(
            listOf(
                kind.daoCall to listOf<Any?>(1L) + first,
                kind.daoCall to listOf<Any?>(1L) + second
            ),
            written()
        )
        assertTrue(messages.isEmpty())
    }

    @Test
    fun previewAfterFirstSaveCompleted_control_keepsNewPreviewOnScreen() = forEachKind { kind ->
        awaitIdleViewModel()
        val first = kind.samples[0]
        val second = kind.samples[2]

        kind.preview(vm, first)
        kind.save(vm, first)
        settleWithoutClockSkew()
        assertEquals(0, saving())
        assertEquals(kind.write(start, first), ui())
        assertEquals(kind.write(start, first), room())

        kind.preview(vm, second)
        settleWithoutClockSkew()
        assertEquals(0, saving())
        assertEquals(kind.write(start, second), ui())
        assertEquals(kind.write(start, first), room())
        assertEquals(listOf(kind.daoCall to listOf<Any?>(1L) + first), written())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun previewAndImmediateSaveDuringInFlightSave_counterexample_cancelsFirstWriteBack() = forEachKind { kind ->
        awaitIdleViewModel()
        val first = kind.samples[0]
        val second = kind.samples[2]

        kind.preview(vm, first)
        val firstGate = holdNext()
        var secondGate: CountDownLatch? = null
        try {
            kind.save(vm, first)
            awaitHeld()

            // 제스처 경로처럼 preview 직후 같은 틱에서 save를 호출하면 첫 저장 Job이 취소된다.
            kind.preview(vm, second)
            kind.save(vm, second)
            repeat(3) { shadowOf(Looper.getMainLooper()).idle() }
            assertEquals(kind.write(start, second), ui())

            secondGate = holdNext()
            firstGate.countDown()
            awaitHeld()
            repeat(5) { shadowOf(Looper.getMainLooper()).idle() }
            assertEquals("첫 저장 취소로 인해 중간에도 화면이 첫 값으로 되돌아가지 않는다", kind.write(start, second), ui())
            assertEquals(kind.write(start, first), room())
        } finally {
            firstGate.countDown()
            secondGate?.countDown()
        }

        settleWithoutClockSkew()
        assertEquals(0, saving())
        assertEquals(kind.write(start, second), ui())
        assertEquals(kind.write(start, second), room())
        assertEquals(
            listOf(
                kind.daoCall to listOf<Any?>(1L) + first,
                kind.daoCall to listOf<Any?>(1L) + second
            ),
            written()
        )
        assertTrue(messages.isEmpty())
    }

    @Test
    fun differentAdjustments_changedConcurrently_preserveBothScreenAndRoomValues() {
        kinds.forEachIndexed { index, kind ->
            open()
            awaitIdleViewModel()
            val other = kinds[(index + 1) % kinds.size]
            val kindValue = kind.samples[0]
            val otherValue = other.samples[2]

            kind.preview(vm, kindValue)
            val gate = holdNext()
            try {
                kind.save(vm, kindValue)
                awaitHeld()

                other.preview(vm, otherValue)
                other.save(vm, otherValue)
                repeat(3) { shadowOf(Looper.getMainLooper()).idle() }
                assertEquals(other.write(kind.write(start, kindValue), otherValue), ui())
            } finally {
                gate.countDown()
            }

            settleWithoutClockSkew()
            val expected = other.write(kind.write(start, kindValue), otherValue)
            assertEquals(0, saving())
            assertEquals(expected, ui())
            assertEquals(expected, room())
            assertEquals(
                listOf(
                    kind.daoCall to listOf<Any?>(1L) + kindValue,
                    other.daoCall to listOf<Any?>(1L) + otherValue
                ),
                written()
            )
            assertTrue(messages.isEmpty())
        }
    }

    @Test
    fun firstPostcardSaveCompletingAfterSwitch_doesNotOverwriteOtherPostcardScreen() = forEachKind { kind ->
        awaitIdleViewModel()
        val firstValue = kind.samples[0]
        val secondPostcard = start.copy(id = 2)

        kind.preview(vm, firstValue)
        val gate = holdNext()
        try {
            kind.save(vm, firstValue)
            awaitHeld()

            vm.loadPostcard(2)
            awaitNoClockAdvance("둘째 엽서 로드") { ui()?.id == 2L }
            assertEquals(secondPostcard, ui())
        } finally {
            gate.countDown()
        }

        settleWithoutClockSkew()
        assertEquals("이전 엽서의 저장 완료가 현재 열린 다른 엽서의 화면 상태를 바꾸면 안 된다", secondPostcard, ui())
        assertEquals(kind.write(start, firstValue), room(1))
        assertEquals(secondPostcard, room(2))
        assertEquals(listOf(kind.daoCall to listOf<Any?>(1L) + firstValue), written())
        assertTrue(messages.isEmpty())
    }
}
