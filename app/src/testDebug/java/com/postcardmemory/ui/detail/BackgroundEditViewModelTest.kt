package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.os.Looper
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.utils.DoodlePoint
import com.postcardmemory.utils.HandDrawnPatternCodec
import com.postcardmemory.utils.HandDrawnPatternMotif
import com.postcardmemory.utils.HandDrawnPatternStashResult
import com.postcardmemory.utils.HandDrawnPatternStashStorage
import com.postcardmemory.utils.HandDrawnPatternStorage
import com.postcardmemory.utils.PostcardDeletionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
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
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.postcardmemory.utils.PostcardImageExporter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 156일차 배경 리뉴얼: 실제 DetailViewModel + 실제 PostcardRepository, DAO만 메모리 Fake.
 * Fake DAO의 [rows]가 "Room에 실제로 있는 값"이다. 기기·사용자 저장소 접근 없음.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class BackgroundEditViewModelTest {
    @get:Rule val temp = TemporaryFolder()

    private val colorA = 0xFF123456L // 막대 밖 직접 고른 색
    private val colorB = 0xFFFFF1C7L // 막대 위 기본색
    private val colorC = 0xFF8A6F5BL // 사진에서 뽑은 색(가정)

    private val rows = mutableMapOf<Long, Postcard>()
    private val writes = mutableListOf<String>()
    @Volatile private var failNextWrite = false
    /** 다음 쓰기 하나를 이 래치가 열릴 때까지 붙잡는다(저장 경합을 결정적으로 재현). */
    @Volatile private var holdNextWrite: CountDownLatch? = null
    private val heldWriteEntered = CountDownLatch(1)
    private lateinit var vm: DetailViewModel
    private lateinit var exit: CoroutineScope
    private lateinit var filesDir: File
    private lateinit var deleter: PostcardDeletionManager
    @Volatile private var failNextDelete = false

    @Suppress("UNCHECKED_CAST")
    private fun <T> fake(type: Class<T>, block: (String, Array<Any?>) -> Any?): T =
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, m, args -> block(m.name, args ?: emptyArray()) } as T

    @Before
    fun setUp() {
        rows[1] = Postcard(id = 1, imagePath = "x", title = "엽서1", backgroundColorArgb = colorA, backgroundPattern = "NONE", backgroundPatternDensity = 1f)
        rows[2] = Postcard(id = 2, imagePath = "y", title = "엽서2", backgroundColorArgb = colorB, backgroundPattern = "DOTS", backgroundPatternDensity = 1.2f)
        val dao = fake(PostcardDao::class.java) { name, args ->
            fun write(update: (Postcard) -> Postcard) {
                holdNextWrite?.let { gate ->
                    holdNextWrite = null
                    heldWriteEntered.countDown()
                    check(gate.await(20, TimeUnit.SECONDS)) { "붙잡은 쓰기가 풀리지 않음" }
                }
                synchronized(rows) {
                    if (failNextWrite) { failNextWrite = false; throw IllegalStateException("저장 실패 주입") }
                    val id = args[0] as Long
                    rows[id] = update(rows.getValue(id))
                    writes += name
                }
            }
            when (name) {
                "getPostcardById" -> synchronized(rows) { rows[args[0] as Long] }
                "getAllPostcards", "getFutureMailPostcards" -> flowOf(rows.values.toList())
                "updatePostcardBackground" -> write { it.copy(backgroundColorArgb = args[1] as Long, backgroundImagePath = args[2] as String?) }
                "updatePostcardBackgroundPattern" -> write { it.copy(backgroundPattern = args[1] as String) }
                "updatePostcardBackgroundPatternDensity" -> write { it.copy(backgroundPatternDensity = args[1] as Float) }
                // 157일차 I / 178일차 확장: 배경·보더 일곱 칸을 한 문장으로 — 실패하면 아무 칸도 바뀌지 않는다.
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
                "deletePostcardById" -> synchronized(rows) {
                    if (failNextDelete) { failNextDelete = false; throw IllegalStateException("삭제 실패 주입") }
                    rows.remove(args[0] as Long)
                    Unit
                }
                "toString" -> "FakePostcardDao"
                else -> Unit
            }
        }
        val files = temp.newFolder()
        filesDir = files
        val cache = temp.newFolder()
        val context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir() = files
            override fun getCacheDir() = cache
        }
        val repo = PostcardRepository(dao)
        exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        deleter = PostcardDeletionManager(context, repo)
        vm = DetailViewModel(repo, deleter, context, exit)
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
        await("배경 저장 완료") { vm.backgroundUpdateState.value !is BackgroundUpdateState.Saving }

    private fun ui() = vm.postcard.value!!.let { Triple(it.backgroundColorArgb, it.backgroundPattern, it.backgroundPatternDensity) }
    private fun room(id: Long = 1) = synchronized(rows) { rows.getValue(id) }.let { Triple(it.backgroundColorArgb, it.backgroundPattern, it.backgroundPatternDensity) }

    private fun assertBoth(expected: Triple<Long, String, Float>) {
        settle()
        assertEquals("화면 확정값", expected, ui())
        assertEquals("Room 값", expected, room())
    }

    @Test
    fun requiredScenario_undoAndRedoReplayExactOrder() {
        val a = Triple(colorA, "NONE", 1f)
        vm.previewBackgroundColor(0xFFFFEEDDL)
        vm.commitBackgroundColor(colorB); assertBoth(Triple(colorB, "NONE", 1f))
        vm.updateBackgroundPattern("DOTS"); assertBoth(Triple(colorB, "DOTS", 1f))
        vm.previewBackgroundPatternDensity(1.1f)
        vm.commitBackgroundPatternDensity(1.3f); assertBoth(Triple(colorB, "DOTS", 1.3f))
        vm.commitBackgroundColor(colorC); assertBoth(Triple(colorC, "DOTS", 1.3f))

        vm.undoBackgroundChange(); assertBoth(Triple(colorB, "DOTS", 1.3f))
        vm.undoBackgroundChange(); assertBoth(Triple(colorB, "DOTS", 1f))
        vm.undoBackgroundChange(); assertBoth(Triple(colorB, "NONE", 1f))
        vm.undoBackgroundChange(); assertBoth(a)
        assertFalse(vm.canUndoBackground.value)
        assertEquals("직접 고른 막대 밖 색이 정확히 복원돼야 함", colorA, ui().first)

        vm.redoBackgroundChange(); assertBoth(Triple(colorB, "NONE", 1f))
        vm.redoBackgroundChange(); assertBoth(Triple(colorB, "DOTS", 1f))
        vm.redoBackgroundChange(); assertBoth(Triple(colorB, "DOTS", 1.3f))
        vm.redoBackgroundChange(); assertBoth(Triple(colorC, "DOTS", 1.3f))
        assertFalse(vm.canRedoBackground.value)

        vm.undoBackgroundChange(); settle()
        assertTrue(vm.canRedoBackground.value)
        vm.updateBackgroundPattern("GRID"); settle()
        assertFalse("새 변경은 다시하기 기록을 비워야 함", vm.canRedoBackground.value)
    }

    @Test
    fun previewNeverReachesRoomOrPostcardAndCancelRestores() {
        val before = room()
        vm.previewBackgroundColor(colorB)
        vm.previewBackgroundColor(0xFFEEDDCCL)
        vm.previewBackgroundPatternDensity(1.4f)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
        assertEquals(0xFFEEDDCCL, vm.backgroundPreview.value?.colorArgb)
        assertEquals("미리보기는 확정 엽서 상태(내보내기 근거)에 섞이면 안 됨", before, ui())
        assertEquals("드래그 중 Room 쓰기 0회", 0, writes.size)
        assertFalse("드래그 중 기록 0개", vm.canUndoBackground.value)

        vm.cancelBackgroundPreview()
        assertNull(vm.backgroundPreview.value)
        assertBoth(before)
        assertEquals(0, writes.size)
    }

    @Test
    fun sameValueCommitCreatesNoSaveAndNoHistory() {
        vm.commitBackgroundColor(colorA)
        vm.updateBackgroundPattern("NONE")
        vm.commitBackgroundPatternDensity(1f)
        settle()
        assertEquals(0, writes.size)
        assertFalse(vm.canUndoBackground.value)
    }

    @Test
    fun densityPreservedWhenPatternTurnedOffAndBackOn() {
        vm.updateBackgroundPattern("DOTS"); settle()
        vm.commitBackgroundPatternDensity(1.35f); settle()
        vm.updateBackgroundPattern("NONE"); assertBoth(Triple(colorA, "NONE", 1.35f))
        vm.updateBackgroundPattern("WAVES"); assertBoth(Triple(colorA, "WAVES", 1.35f))
    }

    @Test
    fun saveFailureRestoresLastGoodStateAndHistory() {
        vm.commitBackgroundColor(colorB); settle()
        failNextWrite = true
        vm.updateBackgroundPattern("CHECKER")
        settle()
        assertTrue(vm.backgroundUpdateState.value is BackgroundUpdateState.Error)
        assertEquals("실패하면 마지막 저장값으로 되돌아감", Triple(colorB, "NONE", 1f), ui())
        assertEquals(Triple(colorB, "NONE", 1f), room())
        assertFalse("실패한 작업의 기록은 남지 않음", vm.canRedoBackground.value)
        // 남은 기록은 성공한 colorB 한 개뿐이어야 한다.
        vm.undoBackgroundChange(); assertBoth(Triple(colorA, "NONE", 1f))
        assertFalse(vm.canUndoBackground.value)

        // 실패 뒤에도 이후 변경은 막히지 않는다.
        vm.updateBackgroundPattern("CHECKER"); assertBoth(Triple(colorA, "CHECKER", 1f))
    }

    @Test
    fun undoFailureKeepsStacksConsistent() {
        vm.commitBackgroundColor(colorB); settle()
        failNextWrite = true
        vm.undoBackgroundChange(); settle()
        assertEquals(Triple(colorB, "NONE", 1f), ui())
        assertTrue("되돌리기 실패 후에도 같은 기록으로 다시 되돌릴 수 있어야 함", vm.canUndoBackground.value)
        assertFalse(vm.canRedoBackground.value)
        vm.undoBackgroundChange(); assertBoth(Triple(colorA, "NONE", 1f))
    }

    @Test
    fun switchingPostcardClearsHistoryAndPreview() {
        vm.commitBackgroundColor(colorB); settle()
        vm.previewBackgroundColor(0xFF010203L)
        assertTrue(vm.canUndoBackground.value)
        load(2)
        assertFalse(vm.canUndoBackground.value)
        assertNull(vm.backgroundPreview.value)
        vm.undoBackgroundChange(); settle()
        assertEquals(Triple(colorB, "DOTS", 1.2f), room(2))
        assertEquals(Triple(colorB, "NONE", 1f), room(1))
    }

    // ---- 157일차: 누락 시나리오 보완 ----

    @Test
    fun staleInFlightSaveCannotOverwriteLatestCommit() {
        val gate = CountDownLatch(1)
        holdNextWrite = gate
        vm.commitBackgroundColor(colorB) // 첫 저장: 색 쓰기 도중 붙잡힘
        assertTrue(heldWriteEntered.await(20, TimeUnit.SECONDS))
        vm.commitBackgroundColor(colorC) // 두 번째 확정: 앞 저장을 취소하고 뒤에서 기다림
        vm.updateBackgroundPattern("GRID")
        gate.countDown()
        assertBoth(Triple(colorC, "GRID", 1f))
        assertEquals("마지막 쓰기는 최신 확정값", "updatePostcardBackgroundState", writes.last())
        vm.undoBackgroundChange(); assertBoth(Triple(colorC, "NONE", 1f))
        vm.undoBackgroundChange(); assertBoth(Triple(colorB, "NONE", 1f))
        vm.undoBackgroundChange(); assertBoth(Triple(colorA, "NONE", 1f))
        assertFalse(vm.canUndoBackground.value)
    }

    /** 앞 저장이 DB까지 끝내고 화면으로 돌아오기 직전에 고른 새 색이 밀려나면 안 된다. */
    @Test
    fun saveReturningLate_doesNotPutTheOldColorBack() {
        vm.commitBackgroundColor(colorB)
        val deadline = System.nanoTime() + 20_000_000_000L
        while (synchronized(rows) { writes.isEmpty() }) { check(System.nanoTime() < deadline); Thread.sleep(2) } // 메인 스레드는 일부러 돌리지 않는다.
        vm.commitBackgroundColor(colorC)
        assertBoth(Triple(colorC, "NONE", 1f))
        assertEquals(BackgroundUpdateState.Success, vm.backgroundUpdateState.value)
        vm.undoBackgroundChange(); assertBoth(Triple(colorB, "NONE", 1f))
    }

    /** 밀려난 저장이 취소가 아니라 실패로 끝나도 오류를 띄우거나 새 색을 되돌리지 않는다. */
    @Test
    fun failureOfASupersededSave_showsNoErrorAndKeepsTheNewerColor() {
        val states = mutableListOf<BackgroundUpdateState>()
        exit.launch { vm.backgroundUpdateState.collect { states += it } }
        val gate = CountDownLatch(1)
        failNextWrite = true
        holdNextWrite = gate
        vm.commitBackgroundColor(colorB)
        assertTrue(heldWriteEntered.await(20, TimeUnit.SECONDS))
        vm.commitBackgroundColor(colorC)
        gate.countDown()
        assertBoth(Triple(colorC, "NONE", 1f))
        assertTrue("$states", states.none { it is BackgroundUpdateState.Error })
        assertEquals(1, writes.size)
    }

    /** 배경 저장은 이미지 경로 칸도 함께 쓴다. 지금 앱에 그 값을 바꾸는 화면은 없지만 옛 엽서에는 남아 있을 수 있다. */
    @Test
    fun everyBackgroundSave_keepsTheOldImagePathAndItsFile() {
        val image = File(filesDir, "postcard_backgrounds/background_old.jpg").apply { parentFile!!.mkdirs(); writeText("옛 배경") }
        for (path in listOf(image.absolutePath, null)) {
            synchronized(rows) { rows[1] = rows.getValue(1).copy(backgroundImagePath = path) }
            load(2); load(1)
            fun check(label: String) {
                settle()
                assertEquals(label, path, synchronized(rows) { rows.getValue(1) }.backgroundImagePath)
                assertEquals(label, path, vm.postcard.value!!.backgroundImagePath)
            }
            vm.commitBackgroundColor(colorB); check("색")
            vm.updateBackgroundPattern("DOTS"); check("무늬")
            vm.commitBackgroundPatternDensity(1.3f); check("세기")
            vm.undoBackgroundChange(); check("되돌리기")
            vm.redoBackgroundChange(); check("다시하기")
            failNextWrite = true
            vm.commitBackgroundColor(colorC); check("실패")
            assertTrue(vm.backgroundUpdateState.value is BackgroundUpdateState.Error)
            repeat(3) { vm.undoBackgroundChange(); settle() }
        }
        assertEquals("옛 배경", image.readText())
    }

    @Test
    fun redoFailureRestoresHistory() {
        vm.commitBackgroundColor(colorB); settle()
        vm.undoBackgroundChange(); assertBoth(Triple(colorA, "NONE", 1f))
        failNextWrite = true
        vm.redoBackgroundChange(); settle()
        assertTrue(vm.backgroundUpdateState.value is BackgroundUpdateState.Error)
        assertEquals(Triple(colorA, "NONE", 1f), ui())
        assertEquals(Triple(colorA, "NONE", 1f), room())
        assertTrue("다시하기 실패 뒤에도 다시하기 기록이 남아야 함", vm.canRedoBackground.value)
        assertFalse(vm.canUndoBackground.value)
        vm.redoBackgroundChange(); assertBoth(Triple(colorB, "NONE", 1f))
    }

    @Test
    fun inFlightSaveOfPreviousPostcardNeverAffectsNewPostcard() {
        val gate = CountDownLatch(1)
        holdNextWrite = gate
        vm.commitBackgroundColor(colorC) // 엽서1 저장이 쓰기 도중 붙잡힘
        assertTrue(heldWriteEntered.await(20, TimeUnit.SECONDS))
        load(2)
        gate.countDown()
        await("엽서1 저장 끝") { synchronized(rows) { writes.size } >= 1 }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
        assertEquals("이전 엽서 저장은 이전 엽서 행에만", colorC, room(1).first)
        assertEquals(Triple(colorB, "DOTS", 1.2f), room(2))
        assertEquals(Triple(colorB, "DOTS", 1.2f), ui())
        assertFalse(vm.canUndoBackground.value)

        // 새 엽서에서 저장이 실패하면 새 엽서의 저장값으로 돌아가야 한다(이전 엽서 값이 아니라).
        failNextWrite = true
        vm.updateBackgroundPattern("WAVES")
        await("엽서2 저장 실패") { vm.backgroundUpdateState.value is BackgroundUpdateState.Error }
        assertEquals(Triple(colorB, "DOTS", 1.2f), ui())
        assertEquals(Triple(colorB, "DOTS", 1.2f), room(2))
        vm.updateBackgroundPattern("WAVES"); settle()
        assertEquals(Triple(colorB, "WAVES", 1.2f), room(2))
        assertEquals(colorC, room(1).first)
    }

    @Test
    fun backgroundHistoryIsIsolatedFromOtherDecorationHistories() {
        fun others() = listOf(
            vm.canUndoSeal, vm.canRedoSeal, vm.canUndoTextSticker, vm.canRedoTextSticker,
            vm.canUndoMaskingTape, vm.canRedoMaskingTape, vm.canUndoLabelSticker, vm.canRedoLabelSticker,
            vm.canUndoDoodle, vm.canRedoDoodle, vm.canUndoSticker, vm.canRedoSticker
        ).map { it.value }
        val before = others()
        vm.commitBackgroundColor(colorB); settle()
        vm.updateBackgroundPattern("DOTS"); settle()
        assertEquals("배경 기록이 다른 꾸미기 기록에 섞이면 안 됨", before, others())
        vm.undoSealChange(); vm.undoDoodleChange(); vm.undoMaskingTapeChange(); vm.undoStickerChange()
        vm.undoTextStickerChange(); vm.undoLabelStickerChange()
        assertBoth(Triple(colorB, "DOTS", 1f))
        assertTrue("다른 꾸미기 되돌리기가 배경 기록을 건드리면 안 됨", vm.canUndoBackground.value)
        vm.undoBackgroundChange(); assertBoth(Triple(colorB, "NONE", 1f))
        assertEquals(before, others())
    }

    /**
     * 실제 공유 경로(sharePostcard → PostcardImageExporter.exportForSharing, 실제 렌더러·실제 PNG 인코딩)로
     * 미확정 색·세기가 출력에 들어가지 않는지 본다. 출력은 임시 폴더(cacheDir)에만 생긴다.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun exportUsesOnlyConfirmedBackground() {
        val photoFile = File(temp.newFolder(), "photo.png")
        Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888).apply {
            eraseColor(0xFF7A8C9EL.toInt())
            photoFile.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
            recycle()
        }
        val lightA = 0xFFFFE8D6L
        val darkB = 0xFF2E2638L
        rows[3] = Postcard(id = 3, imagePath = photoFile.path, title = "내보내기", backgroundColorArgb = lightA, backgroundPattern = "NONE", backgroundPatternDensity = 1f)
        load(3)
        val overlays = PostcardImageExporter.FrontOverlays(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())

        fun export(): Pair<ByteArray, IntArray> {
            vm.resetShareState()
            vm.sharePostcard(overlays)
            await("공유 이미지") { vm.shareState.value is ShareState.Ready || vm.shareState.value is ShareState.Error }
            val file = (vm.shareState.value as? ShareState.Ready)?.file ?: throw AssertionError("공유 실패: ${vm.shareState.value}")
            val bytes = file.readBytes()
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            val px = IntArray(bmp.width * bmp.height).also { bmp.getPixels(it, 0, bmp.width, 0, 0, bmp.width, bmp.height) }
            bmp.recycle()
            return bytes to px
        }
        fun corner(px: IntArray) = px[8 * 2048 + 8].toLong() and 0xFFFFFFFFL

        // C-1 배경색
        val a = export()
        assertEquals(lightA, corner(a.second))
        vm.previewBackgroundColor(darkB)
        assertEquals(darkB, vm.backgroundPreview.value?.colorArgb)
        val during = export()
        assertArrayEquals("미확정 색은 출력에 안 들어감(파일 바이트)", a.first, during.first)
        assertArrayEquals("미확정 색은 출력에 안 들어감(픽셀)", a.second, during.second)
        vm.cancelBackgroundPreview()
        assertEquals(lightA, ui().first)
        assertArrayEquals(a.first, export().first)
        vm.commitBackgroundColor(darkB); settle()
        val b = export()
        assertEquals(darkB, corner(b.second))
        assertNotEquals(a.second.toList(), b.second.toList())
        vm.undoBackgroundChange(); settle()
        assertEquals(lightA, room(3).first)
        val restored = export()
        assertArrayEquals("되돌린 뒤 출력은 처음과 같은 파일", a.first, restored.first)

        // C-2 무늬 세기
        vm.updateBackgroundPattern("DOTS"); settle()
        val d = export()
        vm.previewBackgroundPatternDensity(1.5f)
        val dDuring = export()
        assertArrayEquals("미확정 세기는 출력에 안 들어감", d.first, dDuring.first)
        vm.cancelBackgroundPreview()
        assertArrayEquals(d.first, export().first)
        vm.commitBackgroundPatternDensity(1.5f); settle()
        val dStrong = export()
        assertNotEquals("확정 세기는 출력에 반영", d.second.toList(), dStrong.second.toList())
        vm.undoBackgroundChange(); settle()
        assertEquals(1f, room(3).third)
        assertArrayEquals("세기 되돌린 뒤 출력은 확정 전과 같은 파일", d.first, export().first)
    }

    // ---- 157일차 추가 작업 I: 손그림 무늬 영구 저장·보관 ----

    private val heartMotif = HandDrawnPatternMotif(
        listOf(
            listOf(
                DoodlePoint(0.5f, 0.85f), DoodlePoint(0.2f, 0.5f), DoodlePoint(0.35f, 0.18f),
                DoodlePoint(0.5f, 0.32f), DoodlePoint(0.66f, 0.17f), DoodlePoint(0.8f, 0.5f), DoodlePoint(0.5f, 0.85f)
            )
        )
    )
    private val heartHash = HandDrawnPatternCodec.hash(HandDrawnPatternCodec.encode(heartMotif)!!)
    private val heartRef = HandDrawnPatternCodec.reference(heartHash)

    private fun exportShare(): Pair<ByteArray, IntArray> {
        val overlays = PostcardImageExporter.FrontOverlays(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        vm.resetShareState()
        vm.sharePostcard(overlays)
        await("공유 이미지") { vm.shareState.value is ShareState.Ready || vm.shareState.value is ShareState.Error }
        val file = (vm.shareState.value as? ShareState.Ready)?.file ?: throw AssertionError("공유 실패: ${vm.shareState.value}")
        val bytes = file.readBytes()
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        val px = IntArray(bmp.width * bmp.height).also { bmp.getPixels(it, 0, bmp.width, 0, 0, bmp.width, bmp.height) }
        bmp.recycle()
        return bytes to px
    }

    private fun photoPath(): String {
        val photoFile = File(temp.newFolder(), "photo.png")
        Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888).apply {
            eraseColor(0xFF7A8C9EL.toInt())
            photoFile.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
            recycle()
        }
        return photoFile.path
    }

    private fun copyFile(id: Long, hash: String = heartHash) = HandDrawnPatternStorage.file(filesDir, id, hash)!!

    private fun applyAndSettle(keep: Boolean) {
        val applied = vm.handDrawnAppliedCount.value
        vm.applyHandDrawnPattern(heartMotif, keep)
        await("손그림 적용 끝") { !vm.handDrawnApplying.value }
        settle()
        if (vm.handDrawnAppliedCount.value > applied && keep) {
            await("보관 결과") { vm.handDrawnStash.value.entries.any { it.hash == heartHash } || vm.handDrawnNotice.value != null }
        }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun applyOnce_persistsReferenceAndPngAndSurvivesReopenAndUndo() {
        rows[3] = Postcard(id = 3, imagePath = photoPath(), title = "손그림", backgroundColorArgb = colorB, backgroundPattern = "NONE", backgroundPatternDensity = 1.3f)
        load(3)
        val plainPng = exportShare()

        // 그리는 중(작성 중 그림)은 Room·기록·PNG 어디에도 들어가지 않는다.
        vm.updateHandDrawnDraft(heartMotif)
        assertEquals(heartMotif, vm.handDrawnDraft.value)
        assertEquals(0, writes.size)
        assertFalse(vm.canUndoBackground.value)
        assertArrayEquals(plainPng.first, exportShare().first)

        // 이번 엽서에만: 파일 → Room(HAND:, 세기 그대로) → 작성 중 그림 비움, 보관함 무변화.
        applyAndSettle(keep = false)
        assertEquals(Triple(colorB, heartRef, 1.3f), room(3))
        assertEquals(Triple(colorB, heartRef, 1.3f), ui())
        assertEquals("배경 저장은 한 문장 1회", listOf("updatePostcardBackgroundState"), writes)
        assertTrue(copyFile(3).isFile)
        assertNull(vm.handDrawnDraft.value)
        assertEquals(1, vm.handDrawnAppliedCount.value)
        assertTrue("보관하지 않음", HandDrawnPatternStashStorage.read(filesDir).entries.isEmpty())
        assertTrue(vm.canUndoBackground.value)
        val handPng = exportShare()
        assertNotEquals("PNG에 손그림 반영", plainPng.second.toList(), handPng.second.toList())

        // 다시 열기(재시작과 같은 경로: Room 값 + 엽서 사본 파일)로 그대로 복원된다.
        load(1)
        assertTrue(vm.handDrawnPatterns.value.isEmpty())
        load(3)
        await("무늬 복원") { vm.handDrawnPatterns.value.containsKey(heartHash) }
        assertNull(vm.handDrawnNotice.value)
        assertArrayEquals("다시 연 뒤 PNG 동일", handPng.first, exportShare().first)

        // 손그림 세기는 기존 확정 경로(기록 하나)로 바뀐다.
        vm.commitBackgroundPatternDensity(1.5f); settle()
        assertEquals(Triple(colorB, heartRef, 1.5f), room(3))
        val densePng = exportShare()
        assertNotEquals(handPng.second.toList(), densePng.second.toList())
        vm.undoBackgroundChange(); settle()
        assertEquals(Triple(colorB, heartRef, 1.3f), room(3))
        assertArrayEquals(handPng.first, exportShare().first)
        assertFalse("다시 연 뒤에는 기록이 비어 있음", vm.canUndoBackground.value)

        // 다른 무늬로 바꿨다가 되돌려도 사본 파일은 남아 다시 그린다.
        vm.updateBackgroundPattern("DOTS"); settle()
        assertTrue(copyFile(3).isFile)
        vm.undoBackgroundChange(); settle()
        assertEquals(Triple(colorB, heartRef, 1.3f), room(3))
        assertArrayEquals("되돌린 뒤 PNG 동일", handPng.first, exportShare().first)
        vm.redoBackgroundChange(); settle()
        assertEquals(Triple(colorB, "DOTS", 1.3f), room(3))
        assertTrue("다시 실행으로 다시 가리킬 수 있게 파일 유지", copyFile(3).isFile)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun keepThenUseOnTwoPostcards_deletePostcardAndStashLeaveOthersIntact() {
        val photo = photoPath()
        rows[1] = rows.getValue(1).copy(imagePath = photo)
        rows[2] = rows.getValue(2).copy(imagePath = photo)
        load(1)
        applyAndSettle(keep = true)
        assertEquals(heartRef, room(1).second)
        assertEquals(listOf(heartHash), vm.handDrawnStash.value.newestFirst.map { it.hash })
        assertNull(vm.handDrawnNotice.value)

        // 보관하고 또 보관하면 중복을 만들지 않는다.
        applyAndSettle(keep = true)
        assertEquals(1, HandDrawnPatternStashStorage.read(filesDir).entries.size)

        // 엽서 B: 보관함 무늬를 쓰면 B 소유 사본이 새로 생긴다.
        load(2)
        await("보관함 읽기") { vm.handDrawnStash.value.entries.isNotEmpty() }
        vm.useStashedHandDrawnPattern(heartHash)
        await("B 적용") { room(2).second == heartRef && !vm.handDrawnApplying.value }
        settle()
        assertTrue(copyFile(2).isFile)
        val pngB = exportShare()

        // 엽서 A 삭제(DB 먼저) — B의 사본과 보관함은 그대로.
        failNextDelete = true
        val failed = kotlinx.coroutines.runBlocking { deleter.deletePostcard(rows.getValue(1)) }
        assertFalse(failed.databaseDeleted)
        assertTrue("DB 삭제 실패 시 파일 0건 삭제", copyFile(1).isFile)
        val result = kotlinx.coroutines.runBlocking { deleter.deletePostcard(rows.getValue(1)) }
        assertTrue(result.databaseDeleted)
        assertFalse("A 사본은 A 삭제와 함께 정리", copyFile(1).exists())
        assertTrue(copyFile(2).isFile)
        assertEquals(listOf(heartHash), HandDrawnPatternStashStorage.read(filesDir).entries.map { it.hash })

        // 보관함에서 지워도 B의 무늬·Room·PNG는 그대로.
        val writesBefore = writes.size
        vm.removeStashedHandDrawnPattern(heartHash)
        await("보관함 삭제") { vm.handDrawnStash.value.entries.isEmpty() }
        assertEquals(heartRef, room(2).second)
        assertEquals(writesBefore, writes.size)
        assertTrue(copyFile(2).isFile)
        assertArrayEquals("보관함 삭제 뒤 PNG 동일", pngB.first, exportShare().first)

        // 되돌리기는 보관함 항목을 지우지도 되살리지도 않는다.
        vm.undoBackgroundChange(); settle()
        assertEquals("DOTS", room(2).second)
        assertTrue(HandDrawnPatternStashStorage.read(filesDir).entries.isEmpty())
    }

    @Test
    fun applyFailures_fileOrRoomFailureKeepsDraftAndDoesNotKeep() {
        vm.updateHandDrawnDraft(heartMotif)
        val before = room()

        // 1) 사본 파일 실패: 엽서 폴더 자리를 파일이 막고 있음 → Room 쓰기 0회, 보관 없음, 그림 유지.
        val blocker = File(filesDir, "background_motifs/1")
        blocker.parentFile!!.mkdirs()
        blocker.writeText("block")
        applyAndSettle(keep = true)
        assertEquals(before, room()); assertEquals(before, ui())
        assertEquals(0, writes.size)
        assertEquals(heartMotif, vm.handDrawnDraft.value)
        assertTrue(vm.handDrawnNotice.value!!.message.contains("깔지 못했어"))
        assertTrue(HandDrawnPatternStashStorage.read(filesDir).entries.isEmpty())
        assertFalse(vm.canUndoBackground.value)
        blocker.delete()

        // 2) Room 실패: 화면은 마지막 저장값으로, 보관 없음, 그림 유지, 기록 없음.
        failNextWrite = true
        applyAndSettle(keep = true)
        assertEquals(before, room()); assertEquals(before, ui())
        assertEquals(heartMotif, vm.handDrawnDraft.value)
        assertTrue(HandDrawnPatternStashStorage.read(filesDir).entries.isEmpty())
        assertFalse(vm.canUndoBackground.value)
        assertTrue(vm.handDrawnNotice.value!!.message.contains("깔지 못했어"))

        // 3) 다시 시도하면 정상.
        applyAndSettle(keep = false)
        assertEquals(Triple(colorA, heartRef, 1f), room())
        assertNull(vm.handDrawnDraft.value)
    }

    @Test
    fun keepFailureKeepsPostcardMotifAndOffersRetry() {
        // 보관함 폴더 자리를 파일이 막아 보관만 실패.
        val blocker = File(filesDir, "background_motif_stash")
        blocker.writeText("block")
        applyAndSettle(keep = true)
        assertEquals("엽서 적용은 먼저 성공", heartRef, room().second)
        assertNull(vm.handDrawnDraft.value)
        val notice = vm.handDrawnNotice.value!!
        assertEquals(heartMotif.let(HandDrawnPatternCodec::normalize), notice.retryStash)
        blocker.delete()
        vm.retryStashHandDrawnPattern()
        await("다시 보관") { vm.handDrawnStash.value.entries.any { it.hash == heartHash } }
        assertEquals(heartRef, room().second)
    }

    @Test
    fun fullStashStillAppliesAndNeverEvicts() {
        repeat(HandDrawnPatternStashStorage.MAX) { i ->
            val m = HandDrawnPatternMotif(listOf(listOf(DoodlePoint(0.1f, 0.1f), DoodlePoint(0.2f + i / 100f, 0.9f))))
            assertTrue(HandDrawnPatternStashStorage.stash(filesDir, m, now = i.toLong()) is HandDrawnPatternStashResult.Saved)
        }
        val before = HandDrawnPatternStashStorage.read(filesDir)
        load(2); load(1)
        applyAndSettle(keep = true)
        assertEquals(heartRef, room().second)
        assertTrue(vm.handDrawnNotice.value!!.message.contains("꽉 찼어"))
        assertEquals(before, HandDrawnPatternStashStorage.read(filesDir))
    }

    @Test
    fun draftIsPerPostcardAndDiscardedOnMove() {
        vm.updateHandDrawnDraft(heartMotif)
        load(2)
        assertNull("다른 엽서로 가면 작성 중 그림 폐기", vm.handDrawnDraft.value)
        assertEquals(0, writes.size)
        vm.updateHandDrawnDraft(HandDrawnPatternMotif(emptyList()))
        assertNull("빈 그림은 기억하지 않음", vm.handDrawnDraft.value)
    }

    @Test
    fun missingOrCorruptFileNotifiesAndNeverRewritesRoom() {
        rows[4] = Postcard(id = 4, imagePath = "z", title = "파일 없음", backgroundColorArgb = colorB, backgroundPattern = heartRef, backgroundPatternDensity = 1f)
        load(4)
        await("없음 안내") { vm.handDrawnNotice.value != null }
        assertTrue(vm.handDrawnNotice.value!!.message.contains("찾지 못했어"))
        assertFalse(vm.handDrawnPatterns.value.containsKey(heartHash))
        assertEquals(heartRef, room(4).second)
        assertEquals(0, writes.size)

        // 색을 바꿔도 HAND 참조는 그대로 실려 간다(자동 NONE 덮어쓰기 없음).
        vm.commitBackgroundColor(colorC); settle()
        assertEquals(Triple(colorC, heartRef, 1f), room(4))

        // 손상된 파일.
        copyFile(4).parentFile!!.mkdirs()
        copyFile(4).writeText("broken")
        load(1); load(4)
        await("손상 안내") { vm.handDrawnNotice.value != null }
        assertTrue(vm.handDrawnNotice.value!!.message.contains("손상"))
        assertEquals(heartRef, room(4).second)
        assertEquals("broken", copyFile(4).readText())
    }

    @Test
    fun handReferenceNormalizationAcceptsOnlyValidHashes() {
        HandDrawnPatternStorage.write(filesDir, 1L, heartMotif)
        vm.updateBackgroundPattern(heartRef); settle()
        assertEquals(heartRef, room().second)
        vm.updateBackgroundPattern("HAND:not-a-hash"); settle()
        assertEquals("형식이 틀린 참조는 없음으로", "NONE", room().second)
    }

    @Test
    fun applyInFlightWhenMovingPostcardStaysWithOriginalPostcard() {
        val gate = CountDownLatch(1)
        holdNextWrite = gate
        vm.applyHandDrawnPattern(heartMotif, keep = true)
        // 파일 쓰기(IO) 뒤 메인에서 Room 저장이 시작되므로 메인 루퍼를 돌리며 기다린다.
        await("Room 쓰기 진입") { heldWriteEntered.count == 0L }
        load(2)
        gate.countDown()
        await("엽서1 저장 끝") { synchronized(rows) { writes.size } >= 1 }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        assertEquals(heartRef, room(1).second)
        assertEquals(Triple(colorB, "DOTS", 1.2f), room(2))
        assertEquals(Triple(colorB, "DOTS", 1.2f), ui())
        assertFalse(vm.handDrawnApplying.value)
        assertFalse(vm.canUndoBackground.value)
    }
}
