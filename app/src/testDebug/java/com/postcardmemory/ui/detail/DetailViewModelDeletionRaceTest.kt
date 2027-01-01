package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModelStore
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
import kotlinx.coroutines.job
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 173일차 선행 테스트: 실제 DetailViewModel.deletePostcard()와 PostcardDeletionManager,
 * DraftDeletionGate, exitSaveScope의 경합·화면 종료 생존·DB 실패 초안 복구를 직접 검증한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class DetailViewModelDeletionRaceTest {
    @get:Rule val temp = TemporaryFolder()

    private lateinit var files: File
    private lateinit var cache: File
    private lateinit var context: ContextWrapper
    private lateinit var vm: DetailViewModel
    private var store = ViewModelStore()
    private var exit = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val rows = mutableMapOf<Long, Postcard>()
    @Volatile private var failNextDelete = false
    @Volatile private var holdDelete: CountDownLatch? = null
    @Volatile private var deleteEntered = CountDownLatch(1)

    @After
    fun tearDown() {
        holdDelete?.countDown()
        store.clear()
        exit.cancel()
    }

    private fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5))
            if (condition()) return
            Thread.sleep(2)
        }
        fail("대기 실패: $label / 초안 ${vm.draftSaveStatus.value}, 삭제 ${vm.deleteState.value}")
    }

    private fun open() {
        holdDelete?.countDown()
        store.clear()
        exit.cancel()
        store = ViewModelStore()
        exit = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        files = temp.newFolder()
        cache = temp.newFolder()
        failNextDelete = false
        holdDelete = null
        deleteEntered = CountDownLatch(1)

        val imageFile = File(files, "postcard_1.jpg").apply { writeText("photo") }
        val card = Postcard(id = 1, imagePath = imageFile.absolutePath, title = "엽서1")
        synchronized(rows) {
            rows.clear()
            rows[1] = card
        }

        val dao = Proxy.newProxyInstance(
            PostcardDao::class.java.classLoader,
            arrayOf(PostcardDao::class.java)
        ) { _, m, args ->
            when (m.name) {
                "getPostcardById" -> synchronized(rows) { rows[args[0] as Long] }
                "getAllPostcards", "getFutureMailPostcards" -> flowOf(synchronized(rows) { rows.values.toList() })
                "deletePostcardById" -> {
                    holdDelete?.let { gate ->
                        holdDelete = null
                        deleteEntered.countDown()
                        check(gate.await(20, TimeUnit.SECONDS)) { "붙잡은 삭제가 풀리지 않음" }
                    }
                    synchronized(rows) {
                        if (failNextDelete) {
                            failNextDelete = false
                            throw IllegalStateException("DB 삭제 실패 주입")
                        }
                        rows.remove(args[0] as Long)
                    }
                    Unit
                }
                "toString" -> "FakePostcardDao"
                else -> Unit
            }
        } as PostcardDao

        context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir() = files
            override fun getCacheDir() = cache
        }
        val repo = PostcardRepository(dao)
        vm = DetailViewModel(repo, PostcardDeletionManager(context, repo), context, exit)
        store.put("vm", vm)
        vm.loadPostcard(1)
        vm.loadStickerSealStateAndAutoRestoreDraft(1)
        val created = DetailViewModel::class.java.getDeclaredField("draftCreatedAtMillis")
            .apply { isAccessible = true }
        await("불러오기") { vm.postcard.value?.id == 1L && created.getLong(vm) != 0L }
        repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5)); Thread.sleep(1) }
    }

    @Test
    fun deletePostcard_whileDraftAutosavePending_deletesRowAndLeavesNoDraft() {
        open()
        vm.setPhotoSeals(listOf(PostcardSealItem(id = "s1", type = SealType.HEART, offset = Offset(10f, 10f))))
        assertEquals(DraftSaveStatus.PendingChanges, vm.draftSaveStatus.value)

        vm.deletePostcard()
        await("삭제 완료") { vm.deleteState.value is PostcardDeleteState.Deleted }

        // 삭제 후 시간이 지나거나 flushDraftNow를 불러도 초안이 되살아나지 않는다.
        vm.flushDraftNow()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        await("exitScope 안정화") { exit.coroutineContext.job.children.none { it.isActive } }

        assertNull(synchronized(rows) { rows[1] })
        assertNull(PostcardDraftStorage.loadDraft(context, 1))
    }

    @Test
    fun deletePostcard_survivesScreenCloseDuringDatabaseWrite_andLeavesNoDraft() {
        open()
        vm.setPhotoSeals(listOf(PostcardSealItem(id = "s1", type = SealType.HEART, offset = Offset(10f, 10f))))

        val gate = CountDownLatch(1)
        holdDelete = gate
        vm.deletePostcard()
        assertTrue("DB 삭제 진입", deleteEntered.await(10, TimeUnit.SECONDS))

        // 화면이 닫혀 ViewModelStore.clear()가 viewModelScope를 취소해도 exitSaveScope에서 완주한다.
        store.clear()
        gate.countDown()

        await("삭제 완주") { vm.deleteState.value is PostcardDeleteState.Deleted }
        assertNull(synchronized(rows) { rows[1] })
        assertNull(PostcardDraftStorage.loadDraft(context, 1))
    }

    @Test
    fun deletePostcard_whenDatabaseDeleteFails_recoversUnsavedDraftAndAllowsSubsequentEdits() {
        open()
        val seal1 = PostcardSealItem(id = "s1", type = SealType.HEART, offset = Offset(15f, 25f))
        vm.setPhotoSeals(listOf(seal1))
        assertNull("디바운스 전이라 아직 디스크에 초안 없음", PostcardDraftStorage.loadDraft(context, 1))

        failNextDelete = true
        vm.deletePostcard()

        await("삭제 실패 상태") { vm.deleteState.value is PostcardDeleteState.Error }
        assertNotNull("DB 행 보존", synchronized(rows) { rows[1] })
        val recovered = PostcardDraftStorage.loadDraft(context, 1)
        assertNotNull("삭제 실패 뒤 미저장 초안이 디스크에 복구돼야 한다", recovered)
        assertEquals(listOf("s1"), recovered!!.seals.map { it.id })

        // 오류 확인 뒤 편집·저장이 다시 정상 작동한다.
        vm.acknowledgeDeleteError()
        assertEquals(PostcardDeleteState.Idle, vm.deleteState.value)
        val seal2 = PostcardSealItem(id = "s2", type = SealType.PIGEON_TRACK, offset = Offset(30f, 40f))
        vm.setPhotoSeals(listOf(seal1, seal2))
        vm.flushDraftNow()
        // 파일을 반복해 읽으며 기다리면 Windows가 열린 파일의 교체를 거부해 저장 자체가 실패할 수 있다(179일차).
        await("재편집 초안 저장") { vm.draftSaveStatus.value == DraftSaveStatus.Saved }
        assertEquals(listOf("s1", "s2"), PostcardDraftStorage.loadDraft(context, 1)!!.seals.map { it.id })
    }

    @Test
    fun deletePostcard_whenDatabaseDeleteFailsAfterScreenClose_stillRecoversUnsavedDraft() {
        open()
        vm.setPhotoSeals(listOf(PostcardSealItem(id = "s1", type = SealType.HEART, offset = Offset(12f, 18f))))

        val gate = CountDownLatch(1)
        holdDelete = gate
        failNextDelete = true
        vm.deletePostcard()
        assertTrue("DB 삭제 진입", deleteEntered.await(10, TimeUnit.SECONDS))

        // 화면 종료 뒤 DB 삭제 실패 → exitSaveScope가 미저장 초안 복구까지 끝낸다.
        store.clear()
        gate.countDown()

        await("실패 후 초안 복구") {
            vm.deleteState.value is PostcardDeleteState.Error &&
                PostcardDraftStorage.loadDraft(context, 1) != null
        }
        assertNotNull("DB 행 보존", synchronized(rows) { rows[1] })
        assertEquals(listOf("s1"), PostcardDraftStorage.loadDraft(context, 1)!!.seals.map { it.id })
    }
}
