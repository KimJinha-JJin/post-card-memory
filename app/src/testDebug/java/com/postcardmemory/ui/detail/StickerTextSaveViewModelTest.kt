package com.postcardmemory.ui.detail

import android.app.Application
import androidx.compose.ui.geometry.Offset
import com.postcardmemory.data.Postcard
import com.postcardmemory.ui.ScreenViewModelHarness
import com.postcardmemory.utils.PostcardDeletionManager
import com.postcardmemory.utils.PostcardDraftStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 172일차: 구분자가 섞인 문구가 실제 저장 → 다시 열기를 거쳐도 스티커가 빠지지 않는다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class StickerTextSaveViewModelTest : ScreenViewModelHarness() {
    private val exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @After fun stopExit() = exit.cancel()

    private fun open(): DetailViewModel {
        onDao = { name, _ -> if (name == "getPostcardById") Postcard(id = 1, imagePath = "x", title = "엽서") else Unit }
        val vm = DetailViewModel(repository, PostcardDeletionManager(context, repository), context, exit)
        vm.loadPostcard(1)
        vm.loadStickerSealStateAndAutoRestoreDraft(1)
        val created = DetailViewModel::class.java.getDeclaredField("draftCreatedAtMillis").apply { isAccessible = true }
        await("불러오기") { vm.postcard.value?.id == 1L && created.getLong(vm) != 0L }
        repeat(20) { settle() }
        return vm
    }

    private val texts = listOf("오늘\t산책", "가\r나", "그대로 🌿").mapIndexed { i, v -> TextStickerItem("t$i", v, Offset(3f, 4f)) }
    private val labels = listOf("SUMMER\tDAY", "A\rB", "PLAIN").mapIndexed { i, v -> LabelStickerItem("l$i", v, offset = Offset(7f, 8f)) }

    private fun DetailViewModel.expectAll() {
        // 임시 저장은 불러오기 신호가 켜진 뒤에 화면에 올라오므로 개수가 찰 때까지 기다린다.
        await("스티커 세 개씩") { textStickers.value.size == 3 && labelStickers.value.size == 3 }
        assertEquals(texts.zip(listOf("오늘 산책", "가 나", "그대로 🌿")) { item, v -> item.copy(text = v) }, textStickers.value)
        assertEquals(labels.zip(listOf("SUMMER DAY", "A B", "PLAIN")) { item, v -> item.copy(text = v) }, labelStickers.value)
    }

    @Test
    fun confirmedSave_reopensEverySticker() {
        val vm = open()
        vm.setTextStickers(texts); vm.setLabelStickers(labels)
        vm.saveEditsAndClearDraft(1)
        await("완료 저장") { vm.confirmSaveState.value == ConfirmSaveState.Saved }
        open().expectAll()
    }

    @Test
    fun autoDraft_reopensEverySticker() {
        val vm = open()
        vm.setTextStickers(texts); vm.setLabelStickers(labels)
        vm.flushDraftNow()
        await("임시 저장") { PostcardDraftStorage.draftFile(files, 1).exists() }
        repeat(20) { settle() }
        open().expectAll()
    }
}
