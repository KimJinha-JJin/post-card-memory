package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.os.Looper
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.utils.PostcardDeletionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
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
import java.lang.reflect.Proxy
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 158일차 글귀 저장: 실제 DetailViewModel + 실제 PostcardRepository, DAO만 메모리 Fake.
 * [row]가 "Room에 실제로 있는 값"이다. 기기·사용자 저장소 접근 없음.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class LetterSaveViewModelTest {
    @get:Rule val temp = TemporaryFolder()

    @Volatile private var row = Postcard(
        id = 1, imagePath = "x", title = "엽서", message = "원래 글", messageTextScale = 0.9f, backgroundPattern = "NONE"
    )
    private val letterWrites = mutableListOf<String>()
    @Volatile private var failNext = false
    @Volatile private var gate: CountDownLatch? = null
    private lateinit var vm: DetailViewModel
    private lateinit var exit: CoroutineScope

    @Before
    fun setUp() {
        val dao = Proxy.newProxyInstance(PostcardDao::class.java.classLoader, arrayOf(PostcardDao::class.java)) { _, m, args ->
            when (m.name) {
                "getPostcardById" -> row
                "getAllPostcards", "getFutureMailPostcards" -> flowOf(listOf(row))
                "updatePostcardMessageAndScale" -> {
                    gate?.let { check(it.await(20, TimeUnit.SECONDS)) { "붙잡은 쓰기가 풀리지 않음" } }
                    if (failNext) { failNext = false; throw IllegalStateException("저장 실패 주입") }
                    row = row.copy(message = args[1] as String, messageTextScale = args[2] as Float)
                    synchronized(letterWrites) { letterWrites += row.message }
                    Unit
                }
                "updatePostcardBackgroundState" -> { row = row.copy(backgroundPattern = args[3] as String); Unit }
                "toString" -> "FakePostcardDao"
                else -> Unit
            }
        } as PostcardDao
        val files = temp.newFolder()
        val cache = temp.newFolder()
        val context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir() = files
            override fun getCacheDir() = cache
        }
        val repo = PostcardRepository(dao)
        exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        vm = DetailViewModel(repo, PostcardDeletionManager(context, repo), context, exit)
        vm.loadPostcard(1)
        await("엽서 로드") { vm.postcard.value?.id == 1L }
    }

    @After fun tearDown() { gate?.countDown(); exit.cancel() }

    private fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))
            if (condition()) return
            Thread.sleep(2)
        }
        fail("대기 실패: $label")
    }

    private fun ui() = vm.postcard.value!!.let { it.message to it.messageTextScale }
    private fun room() = row.message to row.messageTextScale

    @Test
    fun success_changesScreenAndRoomTogetherInOneWrite() {
        vm.saveMessage("새 글", 1.25f)
        await("성공") { vm.messageSaveState.value is MessageSaveState.Success }
        assertEquals("새 글" to 1.25f, ui())
        assertEquals("새 글" to 1.25f, room())
        assertEquals("글귀와 크기는 쓰기 한 번", 1, letterWrites.size)
    }

    @Test
    fun screenKeepsOldValueUntilRoomWriteSucceeds() {
        gate = CountDownLatch(1)
        vm.saveMessage("새 글", 1.25f)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
        assertTrue(vm.messageSaveState.value is MessageSaveState.Saving)
        assertEquals("저장 전에는 엽서가 바뀌면 안 됨", "원래 글" to 0.9f, ui())
        gate!!.countDown()
        await("성공") { vm.messageSaveState.value is MessageSaveState.Success }
        assertEquals("새 글" to 1.25f, ui())
    }

    @Test
    fun failure_leavesBothUntouched_andRetrySucceeds() {
        failNext = true
        vm.saveMessage("새 글", 1.25f)
        await("실패 알림") { vm.messageSaveState.value is MessageSaveState.Error }
        assertEquals("원래 글" to 0.9f, ui())
        assertEquals("원래 글" to 0.9f, room())

        vm.saveMessage("새 글", 1.25f)
        await("다시 저장") { vm.messageSaveState.value is MessageSaveState.Success }
        assertEquals("새 글" to 1.25f, room())
    }

    @Test
    fun secondTapWhileSaving_isIgnored_andResetDoesNotHideSaving() {
        gate = CountDownLatch(1)
        vm.saveMessage("첫 글", 1f)
        vm.saveMessage("둘째 글", 0.8f)
        vm.resetMessageSaveState()
        assertTrue("저장 중 상태는 지워지지 않음", vm.messageSaveState.value is MessageSaveState.Saving)
        gate!!.countDown()
        await("성공") { vm.messageSaveState.value is MessageSaveState.Success }
        assertEquals(listOf("첫 글"), letterWrites)
        assertEquals("첫 글" to 1f, ui())
    }

    @Test
    fun otherEditDuringSave_isNotLost() {
        gate = CountDownLatch(1)
        vm.saveMessage("새 글", 1f)
        vm.updateBackgroundPattern("DOTS")
        gate!!.countDown()
        await("둘 다 저장") {
            vm.messageSaveState.value is MessageSaveState.Success && row.backgroundPattern == "DOTS"
        }
        assertEquals("새 글" to 1f, ui())
        assertEquals("저장 중 바꾼 배경 유지", "DOTS", vm.postcard.value!!.backgroundPattern)
        assertEquals("새 글" to 1f, room())
    }

    @Test
    fun emptyMessage_deletesLetterAndKeepsScale() {
        vm.saveMessage("", 0.9f)
        await("성공") { vm.messageSaveState.value is MessageSaveState.Success }
        assertEquals("" to 0.9f, room())
    }
}
