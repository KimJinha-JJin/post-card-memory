package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.utils.PostcardDeletionManager
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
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

/** 167일차: 조준한 자리가 실행 취소·다시 실행과 저장 후 재진입을 거쳐도 그대로인지 본다(DAO만 Fake). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class PhotoStickerLandingPersistenceTest {
    @get:Rule val temp = TemporaryFolder()
    private val exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val postcard = IntSize(800, 800)
    private val base = 360f

    @After
    fun tearDown() = exit.cancel()

    private fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))
            if (condition()) return
            Thread.sleep(2)
        }
        fail("대기 실패: $label")
    }

    private fun open(files: File, cache: File): DetailViewModel {
        val row = Postcard(id = 1, imagePath = "x", title = "엽서")
        val dao =
            Proxy.newProxyInstance(PostcardDao::class.java.classLoader, arrayOf(PostcardDao::class.java)) { _, m, _ ->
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
        // 불러오기가 끝나면 선택이 비워진다 — 그 전에 붙이면 늦게 온 불러오기가 덮어쓴다.
        vm.setSelectedStickerId("불러오는 중")
        await("엽서 로드") { vm.postcard.value?.id == 1L && vm.selectedStickerId.value == null }
        return vm
    }

    private fun PhotoStickerItem.center(): Offset {
        val half = photoStickerSidePx(base, scale, postcard) / 2f
        return offset!! + Offset(half, half)
    }

    @Test
    fun aimedCenter_survivesUndoRedoAndReopeningAfterSave() {
        val files = temp.newFolder()
        val cache = temp.newFolder()
        val photo = File(temp.newFolder(), "photo.png")
        Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888).apply {
            photo.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val vm = open(files, cache)
        val session = PhotoStickerPlaceSession<Uri>()
        session.startAiming(Uri.fromFile(photo), postcard, base)
        session.transformAim(2.5f, 20f, postcard, base)
        session.transformAim(0.4f, 10f, postcard, base)
        session.moveAim(Offset(250f, 510f), postcard, base)
        session.beginPlace()
        vm.addPlacedPhotoSticker(session.takeContactPlacement(base, postcard)!!.toPhotoStickerItem())
        assertEquals(Offset(250f, 510f), vm.photoStickers.value.single().center())

        vm.undoStickerChange()
        assertTrue(vm.photoStickers.value.isEmpty())
        vm.redoStickerChange()
        assertEquals(Offset(250f, 510f), vm.photoStickers.value.single().center())

        vm.saveEditsAndClearDraft(1)
        await("저장") { vm.confirmSaveState.value is ConfirmSaveState.Saved }

        val reopened = open(files, cache)
        val back = reopened.photoStickers.value.single()
        assertEquals(Offset(250f, 510f), back.center())
        assertEquals(30f, back.rotationDegrees, 0.001f)
    }

    @Test
    fun unifiedHistoryAndTextLabelStash_surviveMixedEditsAndReopening() {
        val files = temp.newFolder()
        val cache = temp.newFolder()
        val vm = open(files, cache)
        val photoFile = File(temp.newFolder(), "photo.png")
        Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888).apply {
            photoFile.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val photoUri = Uri.fromFile(photoFile)
        val photo = PhotoStickerItem(originalUri = photoUri, displayedUri = photoUri)
        val text = TextStickerItem(text = "오늘", outlineColorArgb = 0xFFFFCCDDL)
        val label = LabelStickerItem(text = "SUMMER", style = LabelTapeStyle.BLUE)

        vm.addPlacedPhotoSticker(photo)
        vm.recordTextStickerSnapshotForUndo()
        vm.setTextStickers(listOf(text))
        vm.setSelectedTextStickerId(text.id)
        vm.recordLabelStickerSnapshotForUndo()
        vm.setLabelStickers(listOf(label))
        vm.setSelectedLabelStickerId(label.id)
        vm.stashTextSticker(text.id)
        vm.stashLabelSticker(label.id)
        await("텍스트·라벨 보관") { vm.stashedTextStickers.value.size == 1 && vm.stashedLabelStickers.value.size == 1 }

        vm.undoStickerChange()
        assertTrue(vm.labelStickers.value.isEmpty())
        assertEquals(listOf(text), vm.textStickers.value)
        vm.undoTextStickerChange()
        assertTrue(vm.textStickers.value.isEmpty())
        assertEquals(listOf(photo), vm.photoStickers.value)
        vm.undoLabelStickerChange()
        assertTrue(vm.photoStickers.value.isEmpty())
        vm.redoStickerChange()
        vm.redoLabelStickerChange()
        vm.redoTextStickerChange()
        assertEquals(listOf(photo), vm.photoStickers.value)
        assertEquals(listOf(text), vm.textStickers.value)
        assertEquals(listOf(label), vm.labelStickers.value)

        // A photo edit completed while a recorded text gesture was in progress.
        vm.recordTextStickerSnapshotForUndo()
        vm.setTextStickers(listOf(text.copy(scale = 1.2f)))
        vm.recordStickerSnapshotForUndo()
        vm.setPhotoStickers(listOf(photo.copy(rotationDegrees = 15f)))
        vm.setTextStickers(listOf(text.copy(scale = 1.5f)))
        vm.undoStickerChange()
        assertEquals(listOf(photo), vm.photoStickers.value)
        assertEquals(1.5f, vm.textStickers.value.single().scale, 0f)
        vm.undoStickerChange()
        assertEquals(listOf(text), vm.textStickers.value)
        vm.recordLabelStickerSnapshotForUndo()
        vm.setLabelStickers(listOf(label.copy(text = "NEW")))
        assertTrue(!vm.canRedoSticker.value)

        assertEquals("오늘", vm.stashedTextStickers.value.single().text)
        assertEquals("SUMMER", vm.stashedLabelStickers.value.single().text)
        vm.saveEditsAndClearDraft(1)
        await("혼합 스티커 저장") { vm.confirmSaveState.value is ConfirmSaveState.Saved }
        assertTrue(!vm.canUndoSticker.value && !vm.canRedoSticker.value)
        val reopened = open(files, cache)
        reopened.loadStashedTextAndLabelStickers()
        await("보관 목록 다시 읽기") { reopened.stashedTextStickers.value.size == 1 && reopened.stashedLabelStickers.value.size == 1 }
        await("저장된 텍스트·라벨 복원") { reopened.textStickers.value.size == 1 && reopened.labelStickers.value.size == 1 }
        assertEquals("오늘", reopened.textStickers.value.single().text)
        assertEquals("NEW", reopened.labelStickers.value.single().text)
        assertEquals(vm.stashedTextStickers.value, reopened.stashedTextStickers.value)
        assertEquals(vm.stashedLabelStickers.value, reopened.stashedLabelStickers.value)
    }
}
