package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.utils.DecorationStateFile
import com.postcardmemory.utils.DoodlePoint
import com.postcardmemory.utils.DoodleStroke
import com.postcardmemory.utils.DoodleStrokeWidth
import com.postcardmemory.utils.PostcardDeletionManager
import com.postcardmemory.utils.PostcardDraftStorage
import com.postcardmemory.utils.serialize as serializeDoodleStroke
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
 * 172일차 장식 확정 파일과 누끼 파일: 실제 DetailViewModel을 임시 폴더에 연결해 저장 → 다시 열기까지 확인한다.
 * 파일 담당을 나누기 전 코드에서 먼저 통과시킨 시험이다. 기기·사용자 저장소 접근 없음.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class ConfirmedDecorationPersistenceTest {
    @get:Rule val temp = TemporaryFolder()
    private val exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private lateinit var files: File
    private lateinit var cache: File
    private lateinit var original: Uri

    @Before
    fun setUp() {
        files = temp.newFolder(); cache = temp.newFolder()
        original = Uri.fromFile(temp.newFile("original.png").apply { writeText("원본") })
    }

    @After fun tearDown() = exit.cancel()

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
        val dao = Proxy.newProxyInstance(PostcardDao::class.java.classLoader, arrayOf(PostcardDao::class.java)) { _, m, _ ->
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
        // draftCreatedAtMillis는 불러오기의 마지막 단계에서 채워진다.
        val created = DetailViewModel::class.java.getDeclaredField("draftCreatedAtMillis").apply { isAccessible = true }
        await("불러오기") { vm.postcard.value?.id == 1L && created.getLong(vm) != 0L }
        repeat(20) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5)); Thread.sleep(1) }
        return vm
    }

    private fun save(vm: DetailViewModel, expected: ConfirmSaveState) {
        vm.acknowledgeConfirmSaveResult()
        vm.saveEditsAndClearDraft(1)
        await("완료 저장 $expected") { vm.confirmSaveState.value !is ConfirmSaveState.Saving }
        assertEquals(expected, vm.confirmSaveState.value)
        repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5)); Thread.sleep(1) }
    }

    private fun cutout(name: String, content: String): Uri =
        Uri.fromFile(File(cache, "photo_stickers/$name.png").apply { parentFile!!.mkdirs(); writeText(content) })

    private fun sticker(id: String, removed: Uri?) = PhotoStickerItem(
        id = id, originalUri = original, displayedUri = removed ?: original, removedBgUri = removed,
        isBackgroundRemoved = removed != null, offset = Offset(12f, 34f), rotationDegrees = 15f
    )

    private fun confirmedCutout(id: String) = File(files, "sticker_bgs/1/$id.png")
    private fun Uri.file() = File(path!!)
    /** 임시 폴더의 모든 확정 자료(초안 제외): 경로 → 내용. */
    private fun confirmed() = files.walkTopDown().filter { it.isFile && !it.path.contains("draft") }
        .associate { it.relativeTo(files).invariantSeparatorsPath to it.readText() }

    private val seal = PostcardSealItem(id = "seal", type = SealType.entries.first(), offset = Offset(1f, 2f), scale = 1.2f)
    private val text = TextStickerItem(id = "text", text = "오늘 하루", offset = Offset(3f, 4f))
    private val tape = MaskingTapeItem(id = "tape", style = MaskingTapeStyle.entries.first(), offset = Offset(5f, 6f), lengthScale = 1.4f)
    private val label = LabelStickerItem(id = "label", text = "SUMMER", style = LabelTapeStyle.BLUE, offset = Offset(7f, 8f))
    private val stroke = DoodleStroke(id = "doodle", points = listOf(DoodlePoint(0.1f, 0.2f), DoodlePoint(0.3f, 0.4f)), colorArgb = 0xFF112233L, width = DoodleStrokeWidth.entries.first())

    private fun DetailViewModel.decorate(suffix: String = "") {
        setPhotoSeals(listOf(seal.copy(id = "seal$suffix"))); setTextStickers(listOf(text.copy(id = "text$suffix")))
        setPhotoMaskingTapes(listOf(tape.copy(id = "tape$suffix"))); setLabelStickers(listOf(label.copy(id = "label$suffix")))
        setDoodleStrokes(listOf(stroke.copy(id = "doodle$suffix")))
    }

    @Test
    fun allSixKinds_areWrittenToTheirOwnFiles_andComeBackOnReopen() {
        val vm = open()
        val source = cutout("a", "누끼 A")
        vm.setPhotoStickers(listOf(sticker("s1", source), sticker("s2", null))); vm.decorate()
        save(vm, ConfirmSaveState.Saved)

        val dest = confirmedCutout("s1").canonicalFile
        val shown = vm.photoStickers.value
        assertEquals("화면도 확정 누끼를 가리킨다", dest, shown[0].removedBgUri!!.file())
        assertEquals(shown[0].removedBgUri, shown[0].displayedUri)
        assertEquals("누끼 없는 스티커는 그대로", sticker("s2", null), shown[1])
        await("옮긴 캐시 정리") { !source.file().exists() }
        val expected = mapOf(
            "sticker_bgs/1/s1.png" to "누끼 A",
            "sticker_states/1.txt" to shown.joinToString("\n") { it.serialize() },
            "seal_states/1.txt" to seal.serialize(),
            "doodle_states/1.txt" to stroke.serializeDoodleStroke(),
            "text_sticker_states/1.txt" to text.serialize(),
            "masking_tape_states/1.txt" to tape.serialize(),
            "label_sticker_states/1.txt" to label.serialize()
        )
        assertEquals(expected, confirmed())
        assertFalse("저장 뒤 초안은 없다", PostcardDraftStorage.draftFile(files, 1).exists())

        val back = open()
        assertEquals(shown, back.photoStickers.value)
        assertEquals(listOf(seal), back.photoSeals.value); assertEquals(listOf(text), back.textStickers.value)
        assertEquals(listOf(tape), back.photoMaskingTapes.value); assertEquals(listOf(label), back.labelStickers.value)
        assertEquals(listOf(stroke), back.doodleStrokes.value)
        assertEquals("열기만으로 파일이 바뀌지 않는다", expected, confirmed())
    }

    @Test
    fun clearingEverything_savesEmptyLists() {
        val vm = open()
        vm.setPhotoStickers(listOf(sticker("s1", null))); vm.decorate(); save(vm, ConfirmSaveState.Saved)
        vm.setPhotoStickers(emptyList()); vm.setPhotoSeals(emptyList()); vm.setTextStickers(emptyList())
        vm.setPhotoMaskingTapes(emptyList()); vm.setLabelStickers(emptyList()); vm.setDoodleStrokes(emptyList())
        save(vm, ConfirmSaveState.Saved)
        assertEquals(DecorationStateFile.entries.associate { "${it.directoryName}/1.txt" to "" }, confirmed())
        val back = open()
        assertTrue(listOf(back.photoStickers.value, back.photoSeals.value, back.textStickers.value, back.photoMaskingTapes.value,
            back.labelStickers.value, back.doodleStrokes.value).all { it.isEmpty() })
    }

    @Test
    fun damagedAndBlankLines_areSkippedWithoutLosingTheRest() {
        mapOf(
            DecorationStateFile.SEAL to seal.serialize(), DecorationStateFile.TEXT_STICKER to text.serialize(),
            DecorationStateFile.MASKING_TAPE to tape.serialize(), DecorationStateFile.LABEL_STICKER to label.serialize(),
            DecorationStateFile.DOODLE to stroke.serializeDoodleStroke(), DecorationStateFile.PHOTO_STICKER to sticker("s", null).serialize()
        ).forEach { (kind, line) -> kind.file(files, 1).apply { parentFile!!.mkdirs(); writeText("깨진 줄\n\n   \n$line\n") } }
        val vm = open()
        assertEquals(listOf(seal), vm.photoSeals.value); assertEquals(listOf(text), vm.textStickers.value)
        assertEquals(listOf(tape), vm.photoMaskingTapes.value); assertEquals(listOf(label), vm.labelStickers.value)
        assertEquals(listOf(stroke), vm.doodleStrokes.value); assertEquals(listOf(sticker("s", null)), vm.photoStickers.value)
    }

    /** 어느 종류의 준비가 실패해도 이미 저장돼 있던 여섯 종과 누끼는 한 글자도 바뀌지 않는다. */
    @Test
    fun stagingFailureOfAnyKind_keepsEveryConfirmedFile_andRetryWorks() {
        val vm = open()
        vm.setPhotoStickers(listOf(sticker("s1", cutout("a", "누끼 A")))); vm.decorate()
        save(vm, ConfirmSaveState.Saved)
        val before = confirmed()

        // 같은 스티커에 새 누끼: 확정 누끼 파일도 교체 대상이 된다.
        val fresh = cutout("b", "누끼 B")
        val edited = listOf(sticker("s1", fresh))
        vm.recordStickerSnapshotForUndo(); vm.setPhotoStickers(edited); vm.decorate("2")
        val blocks = DecorationStateFile.entries.map { File(files, "${it.directoryName}/1.txt.tmp") } + File(files, "sticker_bgs/1/s1.png.tmp")
        blocks.forEach { block ->
            assertTrue(block.mkdirs())
            save(vm, ConfirmSaveState.Failed)
            assertEquals("[$block] 기존 확정본 보존", before, confirmed())
            assertEquals("화면 편집 유지", edited, vm.photoStickers.value)
            assertTrue("되돌리기 유지", vm.canUndoSticker.value)
            assertEquals("누끼 원본 유지", "누끼 B", fresh.file().readText())
            assertTrue(block.delete() || !block.exists())
        }
        assertTrue("준비 파일이 남지 않는다", files.walkTopDown().none { it.name.endsWith(".tmp") })

        save(vm, ConfirmSaveState.Saved)
        assertEquals("누끼 B", confirmedCutout("s1").readText())
        assertEquals("seal2", open().photoSeals.value.single().id)
    }

    @Test
    fun missingCutoutSource_failsSave_unlessConfirmedCopyExists() {
        val vm = open()
        val gone = cutout("gone", "x").also { it.file().delete() }
        vm.setPhotoStickers(listOf(sticker("s1", gone))); vm.decorate()
        save(vm, ConfirmSaveState.Failed)
        assertTrue("상태 파일을 하나도 만들지 않는다", confirmed().isEmpty())
        assertEquals("조용히 누끼를 끄지 않는다", gone, vm.photoStickers.value.single().removedBgUri)

        confirmedCutout("s1").apply { parentFile!!.mkdirs(); writeText("먼저 저장한 누끼") }
        save(vm, ConfirmSaveState.Saved)
        assertEquals(confirmedCutout("s1").canonicalFile, vm.photoStickers.value.single().removedBgUri!!.file())
        assertEquals("먼저 저장한 누끼", confirmedCutout("s1").readText())

        // 주소는 비었지만 누끼가 켜져 있고 확정 사본이 있는 경우도 그 사본을 쓴다.
        vm.setPhotoStickers(listOf(sticker("s1", null).copy(isBackgroundRemoved = true)))
        save(vm, ConfirmSaveState.Saved)
        assertEquals(confirmedCutout("s1").canonicalFile, vm.photoStickers.value.single().removedBgUri!!.file())
    }

    @Test
    fun savingAgain_keepsTheConfirmedCutout_andContentAddressesAreNotCopied() {
        val vm = open()
        val content = Uri.parse("content://media/cutout/1")
        vm.setPhotoStickers(listOf(sticker("s1", cutout("a", "누끼 A")), sticker("s2", content))); save(vm, ConfirmSaveState.Saved)
        val first = vm.photoStickers.value
        assertEquals(content, first[1].removedBgUri); assertFalse(confirmedCutout("s2").exists())
        save(vm, ConfirmSaveState.Saved)
        assertEquals(first, vm.photoStickers.value)
        assertEquals("누끼 A", confirmedCutout("s1").readText())
    }

    @Test
    fun reopening_picksUsableCutout_orFallsBackToOriginal() {
        val state = DecorationStateFile.PHOTO_STICKER.file(files, 1).apply { parentFile!!.mkdirs() }
        val alive = cutout("alive", "캐시 누끼")
        val gone = cutout("gone", "x").also { it.file().delete() }
        confirmedCutout("copy").apply { parentFile!!.mkdirs(); writeText("확정 누끼") }
        state.writeText(
            listOf(sticker("alive", alive), sticker("copy", gone), sticker("lost", gone),
                sticker("off", alive).copy(isBackgroundRemoved = false)).joinToString("\n") { it.serialize() }
        )
        val (a, copy, lost, off) = open().photoStickers.value
        assertEquals(alive.file(), a.removedBgUri!!.file()); assertEquals(a.removedBgUri, a.displayedUri)
        assertEquals(confirmedCutout("copy"), copy.removedBgUri!!.file()); assertEquals(copy.removedBgUri, copy.displayedUri)
        listOf(lost, off).forEach { assertNull(it.removedBgUri); assertFalse(it.isBackgroundRemoved); assertEquals(original, it.displayedUri) }
    }

    @Test
    fun draftSave_copiesCutoutNextToTheDraft_keepsCacheForUndo_andRestores() {
        val vm = open()
        val source = cutout("a", "누끼 A")
        vm.setPhotoStickers(listOf(sticker("s1", source))); vm.decorate()
        await("초안 저장") { vm.draftSaveStatus.value is DraftSaveStatus.Saved }
        val copy = File(PostcardDraftStorage.draftStickerBackgroundDir(files, 1), "s1.png").canonicalFile
        assertEquals(copy, vm.photoStickers.value.single().removedBgUri!!.file())
        assertEquals("누끼 A", copy.readText())
        assertTrue("되돌리기가 가리킬 수 있어 캐시를 지우지 않는다", source.file().exists())
        assertTrue("초안은 확정 파일을 만들지 않는다", confirmed().isEmpty())

        val back = open()
        assertEquals(vm.photoStickers.value, back.photoStickers.value)
        assertEquals(listOf(seal), back.photoSeals.value)
        save(back, ConfirmSaveState.Saved)
        assertEquals("누끼 A", confirmedCutout("s1").readText())
    }

    @Test
    fun draftSaveThenConfirm_releasesTheOldCacheCutout() {
        val vm = open()
        val source = cutout("a", "누끼 A")
        vm.setPhotoStickers(listOf(sticker("s1", source)))
        await("초안 저장") { vm.draftSaveStatus.value is DraftSaveStatus.Saved }
        save(vm, ConfirmSaveState.Saved)
        await("초안으로 옮긴 캐시 정리") { !source.file().exists() }
        assertEquals("누끼 A", confirmedCutout("s1").readText())
    }

    @Test
    fun draftSave_withMissingCutout_failsAndKeepsThePreviousDraft() {
        val vm = open()
        vm.setPhotoSeals(listOf(seal)); await("첫 초안") { vm.draftSaveStatus.value is DraftSaveStatus.Saved }
        val before = PostcardDraftStorage.draftFile(files, 1).readText()
        val gone = cutout("gone", "x").also { it.file().delete() }
        vm.setPhotoStickers(listOf(sticker("s1", gone)))
        await("초안 실패") { vm.draftSaveStatus.value is DraftSaveStatus.Failed }
        assertEquals(before, PostcardDraftStorage.draftFile(files, 1).readText())
    }

    @Test
    fun revert_returnsAllSixKindsToTheConfirmedState() {
        val vm = open()
        vm.setPhotoStickers(listOf(sticker("s1", cutout("a", "누끼 A")))); vm.decorate(); save(vm, ConfirmSaveState.Saved)
        val stickers = vm.photoStickers.value
        vm.setPhotoStickers(emptyList()); vm.decorate("2")
        vm.revertToConfirmedState()
        assertEquals(stickers, vm.photoStickers.value)
        assertEquals(listOf("seal", "text", "tape", "label", "doodle"), listOf(vm.photoSeals.value.single().id, vm.textStickers.value.single().id,
            vm.photoMaskingTapes.value.single().id, vm.labelStickers.value.single().id, vm.doodleStrokes.value.single().id))
        await("되돌리기 마무리") { vm.draftSaveStatus.value is DraftSaveStatus.Idle }
    }
}
