package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.os.Looper
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.utils.DEFAULT_BORDER_INTENSITY
import com.postcardmemory.utils.DEFAULT_BORDER_STYLE
import com.postcardmemory.utils.DEFAULT_BORDER_TONE
import com.postcardmemory.utils.PostcardBorderIntensity
import com.postcardmemory.utils.PostcardBorderStyle
import com.postcardmemory.utils.PostcardDeletionManager
import java.lang.reflect.Proxy
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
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

/**
 * 178일차 STOP 6-1: 실제 DetailViewModel에서 보더 종류·배색·4단계 강도의
 * 원자적 저장, Undo/Redo 통합, 보더 전환 강도 보존 정책, 엽서별 격리,
 * 빠른 연속 선택 저장 경합, 실패 롤백을 검증한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class BorderEditViewModelTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val rows = mutableMapOf<Long, Postcard>()
    private val writes = mutableListOf<String>()
    @Volatile private var failNextWrite = false
    @Volatile private var holdNextWrite: CountDownLatch? = null
    @Volatile private var heldWriteEntered = CountDownLatch(1)

    private lateinit var vm: DetailViewModel
    private lateinit var exit: CoroutineScope

    @Suppress("UNCHECKED_CAST")
    private fun <T> fake(type: Class<T>, block: (String, Array<Any?>) -> Any?): T =
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, m, args -> block(m.name, args ?: emptyArray()) } as T

    @Before
    fun setUp() {
        rows[1] = Postcard(id = 1, imagePath = "p1", title = "엽서1")
        rows[2] = Postcard(id = 2, imagePath = "p2", title = "엽서2")
        val dao = fake(PostcardDao::class.java) { name, args ->
            fun write(update: (Postcard) -> Postcard) {
                holdNextWrite?.let { gate ->
                    holdNextWrite = null
                    heldWriteEntered.countDown()
                    check(gate.await(20, TimeUnit.SECONDS)) { "붙잡은 쓰기가 풀리지 않음" }
                }
                synchronized(rows) {
                    if (failNextWrite) {
                        failNextWrite = false
                        throw IllegalStateException("저장 실패 주입")
                    }
                    val id = args[0] as Long
                    rows[id] = update(rows.getValue(id))
                    writes += name
                }
            }
            when (name) {
                "getPostcardById" -> synchronized(rows) { rows[args[0] as Long] }
                "getAllPostcards", "getFutureMailPostcards" -> flowOf(rows.values.toList())
                "updatePostcardBackgroundState" -> write {
                    it.copy(
                        backgroundColorArgb = args[1] as Long,
                        backgroundImagePath = args[2] as String?,
                        backgroundPattern = args[3] as String,
                        backgroundPatternDensity = args[4] as Float,
                        borderStyle = args[5] as String,
                        borderTone = args[6] as String,
                        borderIntensity = args[7] as String
                    )
                }
                "toString" -> "FakePostcardDao"
                else -> Unit
            }
        }
        val files = temp.newFolder()
        val cache = temp.newFolder()
        val context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir() = files
            override fun getCacheDir() = cache
        }
        val repo = PostcardRepository(dao)
        exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        vm = DetailViewModel(repo, PostcardDeletionManager(context, repo), context, exit)
        load(1)
    }

    @After
    fun tearDown() {
        exit.cancel()
    }

    private fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))
            if (condition()) return
            Thread.sleep(2)
        }
        fail("대기 실패: $label")
    }

    private fun load(id: Long) {
        vm.loadPostcard(id)
        await("엽서 $id 로드") { vm.postcard.value?.id == id }
    }

    private fun settle() =
        await("배경·보더 저장 완료") { vm.backgroundUpdateState.value !is BackgroundUpdateState.Saving }

    @Test
    fun borderStyleToneIntensity_atomicSaveAndSingleUndoPerChange() {
        val initial = vm.postcard.value!!
        assertEquals(DEFAULT_BORDER_STYLE, initial.borderStyle)
        assertEquals(DEFAULT_BORDER_TONE, initial.borderTone)
        assertEquals(DEFAULT_BORDER_INTENSITY, initial.borderIntensity)

        // 1) 보더 종류 변경
        vm.updateBorderStyle(PostcardBorderStyle.BOTANICAL_CORNER.name)
        settle()
        assertEquals(listOf("updatePostcardBackgroundState"), writes)
        assertEquals(PostcardBorderStyle.BOTANICAL_CORNER.name, rows.getValue(1).borderStyle)

        // 이미 기본 적용 중인 첫 배색("meadow") 탭은 빈 Undo 기록을 만들지 않는다.
        vm.updateBorderTone("meadow")
        assertEquals(1, writes.size)

        // 2) 배색 변경
        vm.updateBorderTone("rose")
        settle()
        assertEquals(2, writes.size)
        assertEquals("rose", rows.getValue(1).borderTone)

        // 3) 강도 변경 (1회 변경 = Undo 1칸)
        vm.updateBorderIntensity(PostcardBorderIntensity.INTRICATE.name)
        settle()
        assertEquals(3, writes.size)
        assertEquals(PostcardBorderIntensity.INTRICATE.name, rows.getValue(1).borderIntensity)

        // Undo 3회 → 원래 상태 정확 복원
        vm.undoBackgroundChange(); settle()
        assertEquals(PostcardBorderIntensity.REGULAR.name, vm.postcard.value!!.borderIntensity)
        assertEquals("rose", vm.postcard.value!!.borderTone)

        vm.undoBackgroundChange(); settle()
        assertEquals(DEFAULT_BORDER_TONE, vm.postcard.value!!.borderTone)
        assertEquals(PostcardBorderStyle.BOTANICAL_CORNER.name, vm.postcard.value!!.borderStyle)

        vm.undoBackgroundChange(); settle()
        assertEquals(DEFAULT_BORDER_STYLE, vm.postcard.value!!.borderStyle)
        assertFalse(vm.canUndoBackground.value)

        // Redo 3회 → 최종 상태 정확 복원
        repeat(3) {
            vm.redoBackgroundChange()
            settle()
        }
        val finalPc = vm.postcard.value!!
        assertEquals(PostcardBorderStyle.BOTANICAL_CORNER.name, finalPc.borderStyle)
        assertEquals("rose", finalPc.borderTone)
        assertEquals(PostcardBorderIntensity.INTRICATE.name, finalPc.borderIntensity)
        assertEquals(finalPc.borderIntensity, rows.getValue(1).borderIntensity)
    }

    @Test
    fun borderSwitchPolicy_preservesIntensityThroughNoneAndCurrentWhite_andRestoresOnCraftBorder() {
        vm.updateBorderStyle(PostcardBorderStyle.COLORED_PENCIL_FOUR.name)
        settle()
        vm.updateBorderIntensity(PostcardBorderIntensity.FINE.name)
        settle()

        // 보더 없음으로 전환해도 저장된 강도(FINE)는 보존된다.
        vm.updateBorderStyle(PostcardBorderStyle.NONE.name)
        settle()
        assertEquals(PostcardBorderStyle.NONE.name, rows.getValue(1).borderStyle)
        assertEquals(PostcardBorderIntensity.FINE.name, rows.getValue(1).borderIntensity)

        // 비활성 보더(NONE/CURRENT_WHITE)에서 강도 변경 요청은 무시된다.
        val writesBeforeIgnored = writes.size
        vm.updateBorderIntensity(PostcardBorderIntensity.LIGHT.name)
        assertEquals(writesBeforeIgnored, writes.size)
        assertEquals(PostcardBorderIntensity.FINE.name, vm.postcard.value!!.borderIntensity)

        // 현행 흰선 경유 후 신규 보더로 돌아오면 마지막 강도(FINE)가 그대로 복원된다.
        vm.updateBorderStyle(PostcardBorderStyle.CURRENT_WHITE.name)
        settle()
        vm.updateBorderStyle(PostcardBorderStyle.RISO_OFFSET.name)
        settle()
        assertEquals(PostcardBorderStyle.RISO_OFFSET.name, rows.getValue(1).borderStyle)
        assertEquals(PostcardBorderIntensity.FINE.name, rows.getValue(1).borderIntensity)
        assertEquals(DEFAULT_BORDER_TONE, rows.getValue(1).borderTone)
    }

    @Test
    fun borderState_isStrictlyIsolatedPerPostcard() {
        vm.updateBorderStyle(PostcardBorderStyle.AIRMAIL_RHYTHM.name)
        settle()
        vm.updateBorderTone("vintage")
        settle()
        vm.updateBorderIntensity(PostcardBorderIntensity.INTRICATE.name)
        settle()

        load(2)
        val pc2 = vm.postcard.value!!
        assertEquals(DEFAULT_BORDER_STYLE, pc2.borderStyle)
        assertEquals(DEFAULT_BORDER_TONE, pc2.borderTone)
        assertEquals(DEFAULT_BORDER_INTENSITY, pc2.borderIntensity)
        assertFalse(vm.canUndoBackground.value)
        assertEquals(DEFAULT_BORDER_STYLE, rows.getValue(2).borderStyle)
    }

    @Test
    fun rapidConsecutiveIntensityChanges_convergeOnLatestValueWithoutStaleOverwrite() {
        vm.updateBorderStyle(PostcardBorderStyle.BLIND_DEBOSS.name)
        settle()

        val gate = CountDownLatch(1)
        heldWriteEntered = CountDownLatch(1)
        holdNextWrite = gate

        vm.updateBorderIntensity(PostcardBorderIntensity.LIGHT.name)
        assertTrue(heldWriteEntered.await(10, TimeUnit.SECONDS))

        // 첫 쓰기가 진행 중인 동안 연속 선택
        vm.updateBorderIntensity(PostcardBorderIntensity.FINE.name)
        vm.updateBorderIntensity(PostcardBorderIntensity.INTRICATE.name)
        gate.countDown()
        settle()

        assertEquals(PostcardBorderIntensity.INTRICATE.name, vm.postcard.value!!.borderIntensity)
        assertEquals(PostcardBorderIntensity.INTRICATE.name, rows.getValue(1).borderIntensity)
    }

    @Test
    fun failedBorderSave_rollsBackUiAndUndoHistoryToPersistedState() {
        vm.updateBorderStyle(PostcardBorderStyle.LETTERPRESS_RULE.name)
        settle()
        assertTrue(vm.canUndoBackground.value)

        failNextWrite = true
        vm.updateBorderIntensity(PostcardBorderIntensity.INTRICATE.name)
        settle()

        assertTrue(vm.backgroundUpdateState.value is BackgroundUpdateState.Error)
        assertEquals(PostcardBorderIntensity.REGULAR.name, vm.postcard.value!!.borderIntensity)
        assertEquals(PostcardBorderIntensity.REGULAR.name, rows.getValue(1).borderIntensity)
    }
}
