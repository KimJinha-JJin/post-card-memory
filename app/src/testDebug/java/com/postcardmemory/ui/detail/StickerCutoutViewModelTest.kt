package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModelStore
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.internal.CommonComponentRegistrar
import com.google.mlkit.common.sdkinternal.MlKitContext
import com.google.mlkit.vision.segmentation.subject.Subject
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentationResult
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.utils.PostcardDeletionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration

/**
 * 172일차 배경 제거와 누끼 윤곽: 실제 DetailViewModel에서 ML Kit 분리기만 가짜로 바꿔 결과 저장·실패·취소를
 * 확인한다. 누끼 담당을 나누기 전 코드에서 먼저 통과시킨 시험이다. ML Kit이 실제 사진에서 피사체를
 * 제대로 떼어내는지, 사진을 읽지 못할 때 어떻게 되는지는 여기서 알 수 없다(Robolectric이 사진 읽기를
 * 가짜로 바꾼다 — 실기기 확인 몫).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StickerCutoutViewModelTest {
    @get:Rule val temp = TemporaryFolder()
    private val exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private lateinit var files: File
    private lateinit var cache: File
    private lateinit var photo: Uri
    private lateinit var vm: DetailViewModel
    private val store = ViewModelStore()
    private var closed = 0
    private var processed = 0
    private var answer: () -> Task<SubjectSegmentationResult> = { error("답을 정하지 않음") }

    @Before
    fun setUp() {
        // 앱에서는 매니페스트가 하는 ML Kit 부품 등록. 사진을 InputImage로 읽는 데만 쓰인다.
        MlKitContext.initializeIfNeeded(RuntimeEnvironment.getApplication(), listOf(CommonComponentRegistrar()))
        files = temp.newFolder(); cache = temp.newFolder()
        photo = png("photo.png", solid(8, 8))
        val context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir() = files
            override fun getCacheDir() = cache
        }
        val dao = Proxy.newProxyInstance(PostcardDao::class.java.classLoader, arrayOf(PostcardDao::class.java)) { _, m, _ ->
            if (m.name == "getPostcardById") Postcard(id = 1, imagePath = "x", title = "엽서") else Unit
        } as PostcardDao
        val repo = PostcardRepository(dao)
        vm = DetailViewModel(repo, PostcardDeletionManager(context, repo), context, exit)
        store.put("vm", vm)
        useFakeSegmenter()
        vm.loadPostcard(1)
        await("엽서") { vm.postcard.value != null }
    }

    @After fun tearDown() { store.clear(); exit.cancel() }

    private fun useFakeSegmenter() {
        val fake = Proxy.newProxyInstance(SubjectSegmenter::class.java.classLoader, arrayOf(SubjectSegmenter::class.java)) { _, m, _ ->
            when (m.name) {
                "process" -> { processed++; answer() }
                "close" -> { closed++; Unit }
                else -> null
            }
        } as SubjectSegmenter
        val maker = DetailViewModel::class.java.getDeclaredField("cutoutMaker").apply { isAccessible = true }.get(vm)
        StickerCutoutMaker::class.java.getDeclaredField("segmenter").apply { isAccessible = true }.set(maker, fake)
    }

    private fun pump() { repeat(15) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5)); Thread.sleep(1) } }

    private fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5))
            if (condition()) return
            Thread.sleep(2)
        }
        fail("대기 실패: $label")
    }

    private fun solid(w: Int, h: Int, config: Bitmap.Config = Bitmap.Config.ARGB_8888) =
        Bitmap.createBitmap(w, h, config).apply { eraseColor(Color.RED) }

    /** 왼쪽 절반만 보이는 누끼. */
    private fun half(w: Int = 40, h: Int = 40) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
        for (y in 0 until h) for (x in 0 until w / 2) setPixel(x, y, Color.BLUE)
    }

    private fun png(name: String, bitmap: Bitmap): Uri = Uri.fromFile(temp.newFile(name).apply {
        outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    })

    private fun result(bitmap: Bitmap?) = Tasks.forResult(SubjectSegmentationResult(emptyList<Subject>(), null, bitmap))
    private fun cached() = File(cache, "photo_stickers").listFiles().orEmpty().toList()
    private fun silhouetteOf(b: Bitmap) = photoStickerCutoutSilhouette(b.width, b.height) { x, y ->
        (b.getPixel(x, y) ushr 24) >= PHOTO_STICKER_CUTOUT_ALPHA_THRESHOLD
    }

    private fun assertSamePixels(expected: Bitmap, uri: Uri) {
        val actual = BitmapFactory.decodeFile(uri.path)
        assertEquals(expected.width to expected.height, actual.width to actual.height)
        for (y in 0 until expected.height) for (x in 0 until expected.width) assertEquals("$x,$y", expected.getPixel(x, y), actual.getPixel(x, y))
    }

    @Test
    fun removal_showsProgress_thenSavesTransparentPngIntoTheStickerCache() {
        val source = TaskCompletionSource<SubjectSegmentationResult>()
        answer = { source.task }
        vm.removeStickerBackground("s1", photo)
        assertEquals(StickerBackgroundRemovalState.Removing("s1", photo), vm.stickerBackgroundRemovalState.value)
        await("분리 시작") { processed == 1 }
        vm.removeStickerBackground("s2", photo); pump()
        assertEquals("진행 중에는 두 번째 요청을 받지 않는다", 1, processed)

        val foreground = half()
        source.setResult(SubjectSegmentationResult(emptyList<Subject>(), null, foreground))
        await("완료") { vm.stickerBackgroundRemovalState.value is StickerBackgroundRemovalState.Success }
        val done = vm.stickerBackgroundRemovalState.value as StickerBackgroundRemovalState.Success
        assertEquals("s1" to photo, done.stickerId to done.sourceUri)
        val file = cached().single()
        assertEquals(Uri.fromFile(file), done.resultUri)
        assertTrue(file.name, Regex("""removed_background_\d+\.png""").matches(file.name))
        assertSamePixels(half(), done.resultUri)
        assertTrue("다 쓴 그림은 메모리에서 놓는다", foreground.isRecycled)
        assertFalse("화면 이동 없이 분리기를 닫지 않는다", closed > 0)
        vm.resetStickerBackgroundRemovalState()
        assertEquals(StickerBackgroundRemovalState.Idle, vm.stickerBackgroundRemovalState.value)
    }

    @Test
    fun removal_convertsOtherBitmapFormats_andReusesOneSegmenter() {
        repeat(2) {
            answer = { result(solid(6, 4, Bitmap.Config.RGB_565)) }
            vm.removeStickerBackground("s$it", photo)
            await("완료 $it") { vm.stickerBackgroundRemovalState.value is StickerBackgroundRemovalState.Success }
            assertSamePixels(solid(6, 4), (vm.stickerBackgroundRemovalState.value as StickerBackgroundRemovalState.Success).resultUri)
            vm.resetStickerBackgroundRemovalState()
        }
        assertEquals(2, processed); assertEquals(0, closed)
    }

    @Test
    fun everyKindOfFailure_showsTheSameMessage_leavesNoFile_andRetryWorks() {
        val blocked = File(cache, "photo_stickers")
        val cases = listOf<Pair<String, () -> Uri>>(
            "분리 실패" to { answer = { Tasks.forException(IllegalStateException("x")) }; photo },
            "결과 없음" to { answer = { result(null) }; photo },
            "저장 폴더 실패" to { answer = { result(half()) }; blocked.writeText("폴더 자리를 막음"); photo }
        )
        cases.forEach { (label, prepare) ->
            vm.removeStickerBackground("s1", prepare())
            await(label) { vm.stickerBackgroundRemovalState.value !is StickerBackgroundRemovalState.Removing }
            assertEquals(label, StickerBackgroundRemovalState.Error("s1", "배경 제거를 준비하지 못했어. 잠시 뒤 다시 시도해줘."), vm.stickerBackgroundRemovalState.value)
            if (blocked.isFile) blocked.delete()
            assertTrue(label, cached().isEmpty())

            var failed = 0
            vm.removeAimStickerBackground(prepare(), { _, _ -> fail("$label: 성공으로 처리됨") }, { failed++ })
            await("조준 $label") { failed == 1 }
            if (blocked.isFile) blocked.delete()
        }
        answer = { result(half()) }
        vm.removeStickerBackground("s1", photo)
        await("다시 시도") { vm.stickerBackgroundRemovalState.value is StickerBackgroundRemovalState.Success }
    }

    @Test
    fun leavingTheScreen_cancelsWithoutError_andClosesTheSegmenterOnce() {
        val source = TaskCompletionSource<SubjectSegmentationResult>()
        answer = { source.task }
        var aimCalls = 0
        vm.removeStickerBackground("s1", photo)
        vm.removeAimStickerBackground(photo, { _, _ -> aimCalls++ }, { aimCalls++ })
        await("둘 다 시작") { processed == 2 }
        store.clear()
        assertEquals(1, closed)
        source.setResult(SubjectSegmentationResult(emptyList<Subject>(), null, half())); pump()
        assertEquals("취소는 실패로 보이지 않는다", StickerBackgroundRemovalState.Removing("s1", photo), vm.stickerBackgroundRemovalState.value)
        assertEquals(0, aimCalls)
        assertTrue("늦게 온 결과를 저장하지 않는다", cached().isEmpty())
        store.clear(); assertEquals(1, closed)
    }

    @Test
    fun aimRemoval_returnsFileAndSilhouette_withoutTouchingStickerState() {
        answer = { result(half()) }
        var got: Pair<Uri, List<Offset>>? = null
        vm.removeAimStickerBackground(photo, { uri, points -> got = uri to points }, { fail("실패로 처리됨") })
        await("조준 완료") { got != null }
        assertSamePixels(half(), got!!.first)
        assertEquals(silhouetteOf(half()), got!!.second)
        assertTrue(got!!.second.isNotEmpty() && got!!.second.all { it.x <= 0f })
        assertEquals(StickerBackgroundRemovalState.Idle, vm.stickerBackgroundRemovalState.value)
        assertFalse(vm.canUndoSticker.value); assertTrue(vm.photoStickers.value.isEmpty())
    }

    /**
     * 현재 동작 기록(기존 결함 후보, 172일차에 고치지 않음): 크기만 먼저 읽는 decodeStream은 정상일 때도 null을
     * 돌려주는데 그것을 읽기 실패로 여겨, 멀쩡한 누끼도 윤곽이 늘 비어 있다. 그래서 다시 연 누끼 스티커는
     * 보이는 부분이 아니라 느슨한 경계로 움직인다. 결함을 고치는 작업에서 이 시험의 기대값을 바꾼다.
     */
    @Test
    fun knownBehavior_silhouetteReadFromAFile_isAlwaysEmpty() {
        val good = png("good.png", half())
        val broken = Uri.fromFile(temp.newFile("broken.png").apply { writeText("그림 아님") })
        val gone = Uri.fromFile(File(cache, "gone.png"))
        listOf(good, broken, gone).forEach { uri ->
            vm.loadStickerCutoutSilhouette(uri)
            await("윤곽 $uri") { uri in vm.stickerCutoutSilhouettes.value }
            assertEquals(emptyList<Offset>(), vm.stickerCutoutSilhouettes.value[uri])
        }
        assertTrue("파일은 읽기만 한다", File(good.path!!).length() > 0)
    }

    @Test
    fun rememberedSilhouette_isNotOverwrittenByALaterRead() {
        val known = png("known.png", half()); val points = listOf(Offset(.1f, .2f))
        vm.rememberStickerCutoutSilhouette(known, points)
        vm.loadStickerCutoutSilhouette(known); pump()
        assertEquals(points, vm.stickerCutoutSilhouettes.value[known])
    }

    private fun sticker(removed: Uri) = PhotoStickerItem(
        id = "s1", originalUri = photo, displayedUri = removed, removedBgUri = removed, isBackgroundRemoved = true, offset = Offset(1f, 2f)
    )

    @Test
    fun duplicate_getsItsOwnCopyOfTheCutout() {
        val cutout = png("cutout.png", half())
        vm.setPhotoStickers(listOf(sticker(cutout)))
        vm.duplicateSticker("s1")
        await("복제") { vm.photoStickers.value.size == 2 }
        val copy = vm.photoStickers.value[1]
        val file = File(copy.removedBgUri!!.path!!)
        assertEquals(File(cache, "photo_stickers"), file.parentFile)
        assertTrue(file.name, Regex("duplicated_${copy.id}_\\d+\\.png").matches(file.name))
        assertTrue(File(cutout.path!!).readBytes().contentEquals(file.readBytes()))
        assertEquals(copy.removedBgUri, copy.displayedUri); assertEquals(Offset(41f, 42f), copy.offset)
        assertEquals(copy.id, vm.selectedStickerId.value); assertTrue(vm.canUndoSticker.value)
    }

    @Test
    fun duplicate_sharesTheSourceWhenCopyFails_andFallsBackWhenItIsGone() {
        val cutout = png("cutout.png", half())
        File(cache, "photo_stickers").writeText("폴더 자리를 막음")
        vm.setPhotoStickers(listOf(sticker(cutout)))
        vm.duplicateSticker("s1")
        await("복사 실패 복제") { vm.photoStickers.value.size == 2 }
        assertEquals(cutout, vm.photoStickers.value[1].removedBgUri)

        val gone = Uri.fromFile(File(files, "gone.png"))
        vm.setPhotoStickers(listOf(sticker(gone)))
        vm.duplicateSticker("s1")
        await("원본 없는 복제") { vm.photoStickers.value.size == 2 }
        val copy = vm.photoStickers.value[1]
        assertEquals(null, copy.removedBgUri); assertFalse(copy.isBackgroundRemoved); assertEquals(photo, copy.displayedUri)
    }
}
