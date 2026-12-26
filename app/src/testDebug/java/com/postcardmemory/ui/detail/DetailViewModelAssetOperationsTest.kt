package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.viewModelScope
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.utils.DoodlePoint
import com.postcardmemory.utils.HandDrawnPatternCodec
import com.postcardmemory.utils.HandDrawnPatternMotif
import com.postcardmemory.utils.HandDrawnPatternStorage
import com.postcardmemory.utils.PostcardDeletionManager
import com.postcardmemory.utils.PostcardDraftStorage
import com.postcardmemory.utils.StashedPhotoSticker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration

/**
 * 173일차 선행 테스트: DetailViewModel V1~V3 분리 전 손그림 무늬 IO·보관함,
 * 스티커 통 담기/꺼내기/롤백, 사진 스티커 원본 가져오기·초안 복원 검증·Z-order/오림 스타일의
 * 실제 DetailViewModel 동작을 고정한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class DetailViewModelAssetOperationsTest {
    @get:Rule val temp = TemporaryFolder()
    private val exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private lateinit var files: File
    private lateinit var cache: File
    private lateinit var context: ContextWrapper
    private val rows = mutableMapOf<Long, Postcard>()

    @Before
    fun setUp() {
        files = temp.newFolder()
        cache = temp.newFolder()
        context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir() = files
            override fun getCacheDir() = cache
        }
        rows.clear()
        rows[1] = Postcard(id = 1, imagePath = "x", title = "엽서1")
    }

    @After
    fun tearDown() = exit.cancel()

    private fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5))
            if (condition()) return
            Thread.sleep(2)
        }
        fail("대기 실패: $label")
    }

    private fun createValidPng(file: File, color: Int = 0xFF4488CC.toInt()): File {
        file.parentFile?.mkdirs()
        Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(color)
            file.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
            recycle()
        }
        return file
    }

    private fun open(): DetailViewModel {
        val dao = Proxy.newProxyInstance(
            PostcardDao::class.java.classLoader,
            arrayOf(PostcardDao::class.java)
        ) { _, m, args ->
            when (m.name) {
                "getPostcardById" -> synchronized(rows) { rows[args[0] as Long] }
                "getAllPostcards", "getFutureMailPostcards" -> flowOf(synchronized(rows) { rows.values.toList() })
                "updatePostcardBackgroundState" -> synchronized(rows) {
                    val id = args[0] as Long
                    rows[id] = rows.getValue(id).copy(
                        backgroundColorArgb = args[1] as Long,
                        backgroundImagePath = args[2] as String?,
                        backgroundPattern = args[3] as String,
                        backgroundPatternDensity = args[4] as Float
                    )
                    Unit
                }
                "toString" -> "FakePostcardDao"
                else -> Unit
            }
        } as PostcardDao
        val repo = PostcardRepository(dao)
        val vm = DetailViewModel(repo, PostcardDeletionManager(context, repo), context, exit)
        vm.loadPostcard(1)
        vm.loadStickerSealStateAndAutoRestoreDraft(1)
        val created = DetailViewModel::class.java.getDeclaredField("draftCreatedAtMillis")
            .apply { isAccessible = true }
        await("불러오기") { vm.postcard.value?.id == 1L && created.getLong(vm) != 0L }
        repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5)); Thread.sleep(1) }
        return vm
    }

    @Test
    fun handDrawnPattern_applyKeepUseAndRemoveFromStash_preservesPostcardCopy() {
        val vm = open()
        val motif = HandDrawnPatternMotif(
            listOf(listOf(DoodlePoint(0.2f, 0.2f), DoodlePoint(0.8f, 0.7f)))
        )

        vm.updateHandDrawnDraft(motif)
        assertEquals(motif, vm.handDrawnDraft.value)

        vm.applyHandDrawnPattern(motif, keep = true)
        await("손그림 적용 및 보관 완료") {
            vm.handDrawnAppliedCount.value == 1 &&
                !vm.handDrawnApplying.value &&
                vm.handDrawnStash.value.entries.size == 1
        }
        val hash = HandDrawnPatternCodec.hashOf(vm.postcard.value!!.backgroundPattern)!!
        assertNull("적용 성공 뒤 작성 중 그림 비움", vm.handDrawnDraft.value)
        assertTrue(vm.handDrawnPatterns.value.containsKey(hash))

        // 다른 기본 무늬로 바꿨다가 보관함에서 다시 적용
        vm.updateBackgroundPattern("DOTS")
        await("기본 무늬 저장") { vm.postcard.value!!.backgroundPattern == "DOTS" }

        vm.useStashedHandDrawnPattern(hash)
        await("보관 무늬 재적용") {
            vm.postcard.value!!.backgroundPattern == HandDrawnPatternCodec.reference(hash) &&
                !vm.handDrawnApplying.value
        }

        // 보관함에서 제거해도 엽서 사본 파일은 그대로 남는다.
        vm.removeStashedHandDrawnPattern(hash)
        await("보관함 제거") {
            vm.handDrawnStash.value.entries.isEmpty() &&
                vm.handDrawnNotice.value?.message == "보관함에서 뺐어. 엽서에 깐 무늬는 그대로야."
        }
        assertTrue(
            HandDrawnPatternStorage.read(files, 1L, hash)
                is com.postcardmemory.utils.HandDrawnPatternReadResult.Loaded
        )
    }

    @Test
    fun textAndLabelStash_stashDuplicateAndRemove_updatesStateAndMessages() {
        val vm = open()
        val messages = mutableListOf<String>()
        val collectJob = exit.launch { vm.stickerStashMessages.collect { messages += it } }
        try {
            val text = TextStickerItem(id = "t1", text = "산책")
            val label = LabelStickerItem(id = "l1", text = "DAY173")
            vm.setTextStickers(listOf(text))
            vm.setLabelStickers(listOf(label))

            vm.stashTextSticker("t1")
            await("텍스트 담기") { vm.stashedTextStickers.value.size == 1 && messages.size == 1 }
            assertEquals("스티커 통에 담았어.", messages.last())

            vm.stashTextSticker("t1")
            await("텍스트 중복 안내") { messages.size == 2 }
            assertEquals("이미 스티커 통에 있는 조각이야.", messages.last())

            vm.stashLabelSticker("l1")
            await("라벨 담기") { vm.stashedLabelStickers.value.size == 1 && messages.size == 3 }

            vm.removeStashedTextSticker(vm.stashedTextStickers.value.single().id)
            await("텍스트 제거") { vm.stashedTextStickers.value.isEmpty() }

            vm.removeStashedLabelSticker(vm.stashedLabelStickers.value.single().id)
            await("라벨 제거") { vm.stashedLabelStickers.value.isEmpty() }
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun photoStickerStash_stashAndImport_andRollbackOriginalWhenCutoutCopyFails() {
        val vm = open()
        val messages = mutableListOf<String>()
        val collectJob = exit.launch { vm.stickerStashMessages.collect { messages += it } }
        try {
            val origFile = createValidPng(File(files, "sticker_originals/1/orig.png"), 0xFFAA4433.toInt())
            val cutFile = createValidPng(File(cache, "photo_stickers/cut.png"), 0xFF33AA55.toInt())
            val sticker = PhotoStickerItem(
                id = "p1",
                originalUri = Uri.fromFile(origFile),
                displayedUri = Uri.fromFile(cutFile),
                removedBgUri = Uri.fromFile(cutFile),
                isBackgroundRemoved = true,
                edgeStyle = PhotoStickerEdgeStyle.POLAROID,
                edgeSeed = 42L,
                flipHorizontal = true
            )
            vm.setPhotoStickers(listOf(sticker))

            vm.stashPhotoSticker("p1")
            await("사진 스티커 담기") { vm.stashedPhotoStickers.value.size == 1 && messages.size == 1 }
            assertEquals("스티커 통에 담았어.", messages.last())

            val stashed = vm.stashedPhotoStickers.value.single()
            var importedResult: Triple<Uri, Uri?, List<Offset>?>? = null
            vm.importStashedPhotoSticker(1L, stashed) { o, c, s ->
                importedResult = Triple(o, c, s)
            }
            await("통에서 꺼내기") { importedResult != null }
            val importedOriginal = File(importedResult!!.first.path!!)
            val importedCutout = File(importedResult.second!!.path!!)
            assertTrue(importedOriginal.exists())
            assertTrue(importedCutout.exists())
            assertTrue("엽서 소유 원본 폴더로 복사", importedOriginal.path.contains("sticker_originals"))
            assertTrue("캐시 누끼 폴더로 복사", importedCutout.path.contains("photo_stickers"))

            // 누끼 파일이 사라진 스태시 항목을 꺼내려 하면 복사한 원본도 롤백 삭제되고 안내한다.
            val beforeOriginalsCount = File(files, "sticker_originals/1").listFiles().orEmpty().size
            val brokenStashed = stashed.copy(
                id = "broken-stash",
                cutoutFile = File(files, "nonexistent_cutout.png"),
                isBackgroundRemoved = true
            )
            var brokenCallbackCalled = false
            vm.importStashedPhotoSticker(1L, brokenStashed) { _, _, _ -> brokenCallbackCalled = true }
            await("누끼 복사 실패 안내") { messages.size == 2 }
            assertFalse(brokenCallbackCalled)
            assertEquals("스티커 통에서 꺼내지 못했어.", messages.last())
            assertEquals(
                "실패 시 방금 복사한 원본을 롤백 정리",
                beforeOriginalsCount,
                File(files, "sticker_originals/1").listFiles().orEmpty().size
            )
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun cameraAndGalleryImport_copyToPostcardStorage_andCleanUpCaptureFile() {
        val vm = open()
        val errors = mutableListOf<String>()
        val collectJob = exit.launch { vm.textScaleSaveErrors.collect { errors += it } }
        try {
            val captureFile = createValidPng(temp.newFile("capture.jpg"), 0xFF778899.toInt())
            var cameraUri: Uri? = null
            vm.importCameraPhotoStickerOriginal(1L, captureFile) { cameraUri = it }
            await("카메라 복사") { cameraUri != null }
            assertFalse("임시 캡처 파일은 복사 후 삭제", captureFile.exists())
            assertTrue(File(cameraUri!!.path!!).exists())

            val badCapture = temp.newFile("bad_capture.jpg").apply { writeText("not an image") }
            vm.importCameraPhotoStickerOriginal(1L, badCapture) { fail("깨진 이미지에 성공 콜백 불가") }
            await("깨진 카메라 오류") { errors.size == 1 }
            assertFalse("실패해도 임시 캡처 파일은 삭제", badCapture.exists())
            assertEquals("스티커 사진을 저장하지 못했어.", errors.last())

            val galleryFile = createValidPng(temp.newFile("gallery.png"), 0xFF116688.toInt())
            var galleryUri: Uri? = null
            vm.importGalleryPhotoStickerOriginal(1L, Uri.fromFile(galleryFile)) { galleryUri = it }
            await("갤러리 복사") { galleryUri != null }
            assertTrue(File(galleryUri!!.path!!).exists())
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun stickerZOrderAndEdgeStyle_updateWithUndo_andIgnoreNoOpBoundaries() {
        val vm = open()
        val img = Uri.fromFile(createValidPng(temp.newFile("s.png")))
        val s1 = PhotoStickerItem(id = "s1", originalUri = img, displayedUri = img)
        val s2 = PhotoStickerItem(id = "s2", originalUri = img, displayedUri = img)
        vm.setPhotoStickers(listOf(s1, s2))

        // 경계에서는 no-op이며 undo 기록을 남기지 않는다.
        vm.moveStickerBackward("s1")
        vm.moveStickerForward("s2")
        assertFalse(vm.canUndoSticker.value)

        vm.moveStickerForward("s1")
        assertEquals(listOf("s2", "s1"), vm.photoStickers.value.map { it.id })
        assertTrue(vm.canUndoSticker.value)

        vm.moveStickerBackward("s1")
        assertEquals(listOf("s1", "s2"), vm.photoStickers.value.map { it.id })

        vm.setPhotoStickerEdgeStyle("s1", PhotoStickerEdgeStyle.POLAROID)
        assertEquals(PhotoStickerEdgeStyle.POLAROID, vm.photoStickers.value.first().edgeStyle)

        vm.undoStickerChange()
        assertEquals(PhotoStickerEdgeStyle.DEFAULT, vm.photoStickers.value.first().edgeStyle)
    }

    @Test
    fun draftAutoRestore_dropsMissingOriginals_andFallsBackMissingCutoutToOriginal() {
        val validOrig = createValidPng(File(files, "sticker_originals/1/valid.png"))
        val missingOrig = File(files, "sticker_originals/1/gone.png")
        val missingCutout = File(files, "draft_sticker_bgs/1/gone_cutout.png")

        val draft = PostcardEditDraft(
            postcardId = 1L,
            createdAtMillis = 100L,
            updatedAtMillis = 200L,
            revision = 3L,
            stickers = listOf(
                PhotoStickerItem(
                    id = "dropped",
                    originalUri = Uri.fromFile(missingOrig),
                    displayedUri = Uri.fromFile(missingOrig)
                ),
                PhotoStickerItem(
                    id = "repaired",
                    originalUri = Uri.fromFile(validOrig),
                    displayedUri = Uri.fromFile(missingCutout),
                    removedBgUri = Uri.fromFile(missingCutout),
                    isBackgroundRemoved = true
                )
            ),
            selectedStickerId = null,
            seals = emptyList(),
            selectedSealId = null
        )
        assertTrue(PostcardDraftStorage.saveDraftAtomically(context, draft))

        val vm = open()
        await("초안 복원 반영") { vm.photoStickers.value.size == 1 }
        val restored = vm.photoStickers.value.single()
        assertEquals("repaired", restored.id)
        assertFalse("유실된 누끼는 원본으로 복구", restored.isBackgroundRemoved)
        assertNull(restored.removedBgUri)
        assertEquals(Uri.fromFile(validOrig), restored.displayedUri)
    }

    private fun awaitBackground(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (System.nanoTime() < deadline) {
            if (condition()) return
            Thread.sleep(5)
        }
        fail("백그라운드 대기 실패: $label")
    }

    private fun settleIoWithoutPendingError() {
        repeat(15) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))
            Thread.sleep(10)
        }
    }

    @Test
    fun extractBackgroundColorsFromPhoto_cancellation_doesNotPolluteErrorState() {
        val photoFile = createValidPng(File(files, "extract_source.png"), 0xFFCC4422.toInt())
        rows[1] = Postcard(id = 1, imagePath = photoFile.absolutePath, title = "엽서1")
        val vm = open()

        vm.extractBackgroundColorsFromPhoto()
        vm.viewModelScope.cancel()
        settleIoWithoutPendingError()

        assertFalse(
            "코루틴 취소가 일반 Error 상태로 오염되면 안 된다: ${vm.photoColorExtractionState.value}",
            vm.photoColorExtractionState.value is PhotoColorExtractionState.Error
        )
    }

    @Test
    fun importCameraPhotoStickerOriginal_cancellationAcrossLifecycle_cleansTempAndOrphanWithoutTouchingCommitted() {
        val originalsDir = File(files, "sticker_originals/1")

        // 1) IO 시작 전 취소: 이미 취소된 scope에서 호출돼도 임시 촬영 파일을 정리하고 복사본·오류를 남기지 않는다.
        val vmBeforeIo = open()
        val preCancelErrors = mutableListOf<String>()
        val preCancelJob = exit.launch { vmBeforeIo.textScaleSaveErrors.collect { preCancelErrors += it } }
        try {
            val preCancelCapture = createValidPng(temp.newFile("pre_cancel_capture.jpg"), 0xFF2266AA.toInt())
            vmBeforeIo.viewModelScope.cancel()
            var called = false
            vmBeforeIo.importCameraPhotoStickerOriginal(1L, preCancelCapture) { called = true }
            settleIoWithoutPendingError()
            assertFalse("취소된 작업은 콜백 호출 불가", called)
            assertTrue("취소를 일반 오류로 알리지 않음", preCancelErrors.isEmpty())
            assertFalse("IO 진입 전 취소돼도 임시 촬영 파일 정리", preCancelCapture.exists())
            assertTrue("복사된 원본 파일 없음", originalsDir.listFiles().orEmpty().isEmpty())
        } finally {
            preCancelJob.cancel()
        }

        // 2) 복사 완료 후 IO→Main 복귀/상태 반영 직전 취소: 복사된 미부착 고아 원본을 회수한다.
        val vmMid = open()
        val midErrors = mutableListOf<String>()
        val midJob = exit.launch { vmMid.textScaleSaveErrors.collect { midErrors += it } }
        try {
            val midCapture = createValidPng(temp.newFile("mid_cancel_capture.jpg"), 0xFF8844AA.toInt())
            var called = false
            vmMid.importCameraPhotoStickerOriginal(1L, midCapture) { called = true }
            // Main Looper는 PAUSED 상태라 IO가 끝난 뒤 Main 복귀 직전에 정확히 정지한다.
            awaitBackground("카메라 원본 복사 완료") {
                originalsDir.listFiles().orEmpty().isNotEmpty() && !midCapture.exists()
            }
            vmMid.viewModelScope.cancel()
            await("취소 후 미부착 카메라 원본 정리") {
                originalsDir.listFiles().orEmpty().isEmpty()
            }
            settleIoWithoutPendingError()
            assertFalse("Main 복귀 전 취소 시 콜백 미호출", called)
            assertTrue("취소를 일반 오류로 알리지 않음", midErrors.isEmpty())
            assertFalse("임시 촬영 파일 정리됨", midCapture.exists())
        } finally {
            midJob.cancel()
        }

        // 3) 편집 상태에 반영된 이후 취소: 소유권이 이미 스티커로 넘어갔으므로 원본을 보존한다.
        val vmAfter = open()
        val afterCapture = createValidPng(temp.newFile("after_commit_capture.jpg"), 0xFF33AA77.toInt())
        var committedUri: Uri? = null
        vmAfter.importCameraPhotoStickerOriginal(1L, afterCapture) { uri ->
            committedUri = uri
            vmAfter.addPlacedPhotoSticker(
                PhotoStickerItem(id = "committed-cam", originalUri = uri, displayedUri = uri)
            )
        }
        await("카메라 원본 반영 완료") { committedUri != null }
        vmAfter.viewModelScope.cancel()
        settleIoWithoutPendingError()
        assertTrue(
            "편집 상태에 반영된 원본은 이후 취소로 삭제되면 안 된다",
            File(committedUri!!.path!!).exists()
        )
    }

    @Test
    fun importGalleryPhotoStickerOriginal_cancelledBeforeMainResume_cleansOrphanAndKeepsSource() {
        val originalsDir = File(files, "sticker_originals/1")
        val vm = open()
        val errors = mutableListOf<String>()
        val collectJob = exit.launch { vm.textScaleSaveErrors.collect { errors += it } }
        try {
            val gallerySource = createValidPng(temp.newFile("gallery_cancel_src.png"), 0xFF449955.toInt())
            var called = false
            vm.importGalleryPhotoStickerOriginal(1L, Uri.fromFile(gallerySource)) { called = true }
            awaitBackground("갤러리 원본 복사 완료") {
                originalsDir.listFiles().orEmpty().isNotEmpty()
            }
            vm.viewModelScope.cancel()
            await("취소 후 미부착 갤러리 원본 정리") {
                originalsDir.listFiles().orEmpty().isEmpty()
            }
            settleIoWithoutPendingError()
            assertFalse("취소 시 콜백 미호출", called)
            assertTrue("취소를 일반 오류로 알리지 않음", errors.isEmpty())
            assertTrue("사용자 원본 파일은 절대 삭제하지 않음", gallerySource.exists())
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun importStashedPhotoSticker_cancelledBeforeMainResume_cleansCopiedAssetsAndPreservesStash() {
        val originalsDir = File(files, "sticker_originals/1")
        val cutoutCacheDir = File(cache, "photo_stickers")
        val vm = open()
        val messages = mutableListOf<String>()
        val collectJob = exit.launch { vm.stickerStashMessages.collect { messages += it } }
        try {
            val origFile = createValidPng(File(files, "sticker_originals/1/existing.png"), 0xFFAA4433.toInt())
            val cutFile = createValidPng(File(cache, "photo_stickers/existing_cut.png"), 0xFF33AA55.toInt())
            vm.setPhotoStickers(
                listOf(
                    PhotoStickerItem(
                        id = "existing",
                        originalUri = Uri.fromFile(origFile),
                        displayedUri = Uri.fromFile(cutFile),
                        removedBgUri = Uri.fromFile(cutFile),
                        isBackgroundRemoved = true
                    )
                )
            )
            vm.stashPhotoSticker("existing")
            await("스티커 통 담기") { vm.stashedPhotoStickers.value.size == 1 && messages.size == 1 }
            val stashed = vm.stashedPhotoStickers.value.single()
            val beforeOriginals = originalsDir.listFiles().orEmpty().map { it.name }.toSet()
            val beforeCacheCutouts = cutoutCacheDir.listFiles().orEmpty().map { it.name }.toSet()

            var called = false
            vm.importStashedPhotoSticker(1L, stashed) { _, _, _ -> called = true }
            awaitBackground("통 복사 완료") {
                originalsDir.listFiles().orEmpty().any { it.name !in beforeOriginals } &&
                    cutoutCacheDir.listFiles().orEmpty().any { it.name !in beforeCacheCutouts }
            }
            vm.viewModelScope.cancel()
            await("취소 후 복사된 미부착 통 자산 정리") {
                originalsDir.listFiles().orEmpty().map { it.name }.toSet() == beforeOriginals &&
                    cutoutCacheDir.listFiles().orEmpty().map { it.name }.toSet() == beforeCacheCutouts
            }
            settleIoWithoutPendingError()

            assertFalse("취소 시 콜백 미호출", called)
            assertEquals("취소를 일반 실패 안내로 추가하지 않음", 1, messages.size)
            assertTrue("통 원본 파일 보존", stashed.originalFile.exists())
            assertTrue("통 누끼 파일 보존", stashed.cutoutFile!!.exists())
            assertTrue("기존 참조 중인 원본 파일 보존", origFile.exists())
            assertTrue("기존 참조 중인 누끼 파일 보존", cutFile.exists())
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun stickerImportOperations_rethrowCancellationException_insteadOfSwallowing() {
        val cancellingContext = object : ContextWrapper(context) {
            override fun getFilesDir(): File = throw CancellationException("cancelled")
        }
        val assetOps = PhotoStickerAssetOperations(cancellingContext, StickerCutoutMaker(cancellingContext))
        val stashOps = StickerStashOperations(cancellingContext, StickerCutoutMaker(cancellingContext))

        val captureFile = createValidPng(temp.newFile("rethrow_capture.jpg"))
        var cameraCancelled = false
        try {
            assetOps.copyCameraOriginal(1L, captureFile)
        } catch (_: CancellationException) {
            cameraCancelled = true
        }
        assertTrue("copyCameraOriginal은 CancellationException을 재전파해야 한다", cameraCancelled)
        assertFalse("CancellationException 재전파 시에도 임시 촬영 파일은 finally에서 정리", captureFile.exists())

        var galleryCancelled = false
        try {
            assetOps.copyGalleryOriginal(1L, Uri.fromFile(temp.newFile("rethrow_gallery.png")))
        } catch (_: CancellationException) {
            galleryCancelled = true
        }
        assertTrue("copyGalleryOriginal은 CancellationException을 재전파해야 한다", galleryCancelled)

        val stashedFile = createValidPng(temp.newFile("rethrow_stash.png"))
        val stashed = StashedPhotoSticker(
            id = "s-cancel",
            originalFile = stashedFile,
            cutoutFile = null,
            isBackgroundRemoved = false,
            edgeStyle = PhotoStickerEdgeStyle.DEFAULT,
            edgeSeed = 1L,
            flipHorizontal = false,
            flipVertical = false,
            createdAtMillis = 1L,
            contentKey = "cancel-key"
        )
        var stashCancelled = false
        try {
            stashOps.importStashedPhoto(1L, stashed, emptyList())
        } catch (_: CancellationException) {
            stashCancelled = true
        }
        assertTrue("importStashedPhoto는 CancellationException을 재전파해야 한다", stashCancelled)
    }
}
