package com.postcardmemory.ui.detail

import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.postcardmemory.utils.HandDrawnPatternCodec
import com.postcardmemory.R
import com.postcardmemory.ui.detail.inkpad.HELD_COVER_MM
import com.postcardmemory.ui.detail.inkpad.MiniStampDragListener
import com.postcardmemory.ui.detail.inkpad.inkStampSpec
import com.postcardmemory.ui.bookmark.MemoryBookmarkStudio
import com.postcardmemory.ui.bookmark.MemoryBookmarkViewModel
import com.postcardmemory.ui.components.LABEL_STICKER_BASE_FONT_SIZE_SP
import com.postcardmemory.ui.components.PostcardBackFaceContent
import com.postcardmemory.ui.components.PostcardBackExportCapture
import com.postcardmemory.data.Postcard
import androidx.compose.ui.platform.LocalFocusManager
import com.postcardmemory.ui.components.PostcardDateFormat
import com.postcardmemory.ui.components.PostcardLayoutStyle
import com.postcardmemory.ui.components.PostcardTextFont
import com.postcardmemory.ui.components.TEXT_STICKER_BASE_FONT_SIZE_SP
import com.postcardmemory.data.FUTURE_MAIL_STATE_SENT
import com.postcardmemory.ui.futuremail.daysUntilFutureMail
import com.postcardmemory.ui.futuremail.isFutureMailArrived
import com.postcardmemory.ui.gallery.rememberTodayDate
import com.postcardmemory.ui.theme.GraphiteAccent
import com.postcardmemory.ui.theme.ScreenBackgroundGray
import com.postcardmemory.ui.theme.SealInkBlack
import com.postcardmemory.ui.theme.SurfaceGray
import com.postcardmemory.utils.DoodleStrokeWidth
import com.postcardmemory.utils.DoodleTool
import com.postcardmemory.utils.StashedPhotoSticker

/** 화면을 한 번만 닫는다. [waiting]은 닫기 전 저장을 기다리는 작업이다. 메인 스레드에서만 쓴다. */
private class ExitOnce {
    var waiting: Job? = null
    private var left = false

    fun claim(): Boolean = !left.also { left = true }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    postcardId: Long,
    onNavigateBack: () -> Unit,
    viewModel: DetailViewModel = hiltViewModel(),
    bookmarkViewModel: MemoryBookmarkViewModel = hiltViewModel()
) {
    val postcard by viewModel.postcard.collectAsState()
    // 143일차 기억 책갈피: 편집 상태와 나뉜 별도 ViewModel. 편집 저장·초안·되돌리기를 부르지 않는다.
    val bookmarkStudio by bookmarkViewModel.session.state.collectAsState()
    val hasBookmark by remember(postcardId) { bookmarkViewModel.hasBookmark(postcardId) }
        .collectAsState(initial = false)
    val deleteState by viewModel.deleteState.collectAsState()
    val futureMailSendState by viewModel.futureMailSendState.collectAsState()
    val exportState by viewModel.exportState.collectAsState()
    val shareState by viewModel.shareState.collectAsState()
    val draftSaveStatus by viewModel.draftSaveStatus.collectAsState()
    val confirmSaveState by viewModel.confirmSaveState.collectAsState()
    val backgroundUpdateState by viewModel.backgroundUpdateState.collectAsState()
    val layoutUpdateState by viewModel.layoutUpdateState.collectAsState()
    // 156일차: 색 바·세기 슬라이더를 끄는 동안의 임시 배경. 엽서 미리보기에만 보이고 저장·내보내기에는 안 쓴다.
    val backgroundPreview by viewModel.backgroundPreview.collectAsState()
    // 157일차 I: 나만의 손그림 무늬.
    val handDrawnDraft by viewModel.handDrawnDraft.collectAsState()
    val handDrawnPatterns by viewModel.handDrawnPatterns.collectAsState()
    val handDrawnApplying by viewModel.handDrawnApplying.collectAsState()
    val handDrawnAppliedCount by viewModel.handDrawnAppliedCount.collectAsState()
    var showHandDrawnPatternDialog by remember { mutableStateOf(false) }
    var pendingRemoveStashedHash by remember { mutableStateOf<String?>(null) }
    // 엽서 적용이 성공하면 그리기 창을 닫는다(실패하면 열어 둔 채 그린 그림을 남긴다).
    LaunchedEffect(handDrawnAppliedCount) {
        if (handDrawnAppliedCount > 0) showHandDrawnPatternDialog = false
    }
    val stickerBackgroundRemovalState by
        viewModel.stickerBackgroundRemovalState.collectAsState()

    var showDeleteDialog by remember {
        mutableStateOf(false)
    }

    var showFutureMailDatePicker by remember {
        mutableStateOf(false)
    }

    var showFutureMailConfirmDialog by remember {
        mutableStateOf(false)
    }

    var pendingFutureMailDeliverAt by remember {
        mutableStateOf<Long?>(null)
    }

    var moreMenuExpanded by remember {
        mutableStateOf(false)
    }

    // 앞/뒤 어느 면을 보고 있는지는 일시적 UI 상태로만 취급한다 — DB에
    // 저장하지 않으며, 화면에 새로 진입하면 항상 앞면부터 시작한다.
    var isBackFace by remember {
        mutableStateOf(false)
    }
    var backExportRequest by remember { mutableStateOf<Pair<Postcard, Boolean>?>(null) }
    val backFocusManager = LocalFocusManager.current

    // 0f=앞면, 180f=뒷면. 90f를 넘는 순간 렌더 내용을 앞면→뒷면으로
    // 교체한다(가운데 지점에서 자연스럽게 면이 바뀜). isFlipAnimating으로
    // 애니메이션 도중 추가 플립 입력을 막아 연속 탭으로 상태가 꼬이지
    // 않게 한다.
    val flipRotation = remember {
        Animatable(0f)
    }

    var isFlipAnimating by remember {
        mutableStateOf(false)
    }

    val flipCoroutineScope = rememberCoroutineScope()

    val triggerFlip: () -> Unit = {
        if (!isFlipAnimating) {
            backFocusManager.clearFocus()
            isFlipAnimating = true
            val targetRotation =
                if (isBackFace) 0f else 180f
            isBackFace = !isBackFace

            flipCoroutineScope.launch {
                // 단일 이징 곡선(tween)은 처음부터 끝까지 균일하게 매끈해서
                // "스무스한 슬라이드" 느낌을 벗어나지 못했다 — 대신 손끝으로
                // 모서리를 집어드는 구간(0~200ms, 전체 이동량의 10%만 진행)
                // → 후루룩 넘어가는 구간(200~560ms, 나머지의 대부분을 처리)
                // → 사뿐히 내려앉는 구간(560~800ms)으로 나눈 keyframes를 쓴다.
                val startRotation = flipRotation.value
                val rotationRange = targetRotation - startRotation
                flipRotation.animateTo(
                    targetValue = targetRotation,
                    animationSpec = keyframes {
                        durationMillis = POSTCARD_FLIP_DURATION_MS
                        startRotation at 0
                        (startRotation + rotationRange * 0.10f) at 200 using LinearEasing
                        (startRotation + rotationRange * 0.88f) at 560 using FastOutSlowInEasing
                        targetRotation at POSTCARD_FLIP_DURATION_MS using LinearOutSlowInEasing
                    }
                )
                isFlipAnimating = false
            }
        }
    }

    // 158일차: 글귀 작성 창. 화면이 돌아가도 열린 상태와 쓰던 글이 남는다.
    var letterWriteOpen by rememberSaveable { mutableStateOf(false) }
    val messageSaveState by viewModel.messageSaveState.collectAsState()

    val photoStickers by viewModel.photoStickers.collectAsState()
    val selectedStickerId by viewModel.selectedStickerId.collectAsState()

    val photoSeals by viewModel.photoSeals.collectAsState()
    val selectedSealId by viewModel.selectedSealId.collectAsState()
    val latestPhotoSeals by rememberUpdatedState(photoSeals)

    val textStickers by viewModel.textStickers.collectAsState()
    val selectedTextStickerId by viewModel.selectedTextStickerId.collectAsState()
    val labelStickers by viewModel.labelStickers.collectAsState()
    val selectedLabelStickerId by viewModel.selectedLabelStickerId.collectAsState()

    val photoMaskingTapes by viewModel.photoMaskingTapes.collectAsState()
    val selectedMaskingTapeId by viewModel.selectedMaskingTapeId.collectAsState()

    val doodleStrokes by viewModel.doodleStrokes.collectAsState()
    val photoScaleDrag = remember { PhotoScaleDragSnapshots() }
    val latestPostcard by rememberUpdatedState(postcard)

    var stickerEditMode by remember {
        mutableStateOf(StickerEditMode.Move)
    }
    var stickerEditModeOwnerId by remember {
        mutableStateOf<String?>(null)
    }
    val resolvedStickerEditMode =
        if (
            selectedStickerId != null &&
            selectedStickerId == stickerEditModeOwnerId
        ) {
            stickerEditMode
        } else {
            StickerEditMode.Move
        }

    var stickerSizes by remember {
        mutableStateOf(mapOf<String, IntSize>())
    }

    var sealSizes by remember {
        mutableStateOf(mapOf<String, IntSize>())
    }

    var textStickerSizes by remember {
        mutableStateOf(mapOf<String, IntSize>())
    }

    var maskingTapeSizes by remember {
        mutableStateOf(mapOf<String, IntSize>())
    }

    var labelStickerSizes by remember {
        mutableStateOf(mapOf<String, IntSize>())
    }

    // 152일차 작업대: 처음엔 아무 필기구도 집지 않은 상태(null)로 시작한다. 같은 편집
    // 화면 안에서는 탭을 오가도 마지막 선택이 유지된다.
    var doodleTool by remember {
        mutableStateOf<DoodleTool?>(null)
    }
    var doodleColorArgb by remember {
        mutableStateOf(SealInkBlack.toArgb().toLong() and 0xFFFFFFFFL)
    }
    var doodleWidth by remember {
        mutableStateOf(DoodleStrokeWidth.MEDIUM)
    }

    var backgroundRemovalError by remember {
        mutableStateOf<String?>(null)
    }

    var postcardPreviewSize by remember {
        mutableStateOf(IntSize.Zero)
    }

    // 도장 찍기(조준 + 신문지 손) 연출 상태. 화면에만 잠깐 있는 상태라 remember로만
    // 두고, 화면을 떠나면 함께 사라진다 — 저장·복원·export에는 들어가지 않는다.
    val sealStampSession = remember { SealStampSession() }
    // 사진 스티커 붙이기(조준 + 핀셋 손) 연출 상태. 도장과 같이 화면에만 있는 상태다.
    val photoStickerPlaceSession = remember { PhotoStickerPlaceSession<Uri>() }
    // 떠 있는 종이 스티커가 그려지기 시작하면 조준 미리보기를 걷는다(준비 전에는 그대로 보임).
    var isPhotoStickerSweepReady by remember { mutableStateOf(false) }
    // 라벨 스티커 붙이기(조준 + 핀셋 손) 연출 상태. 사진 스티커와 같은 문법이다.
    val labelStickerPlaceSession = remember { LabelStickerPlaceSession() }
    // 텍스트 스티커 붙이기(조준 + 핀셋 손) 연출 상태. 미리보기가 잰 실제 크기를 함께 둔다.
    val textStickerPlaceSession = remember { TextStickerPlaceSession() }
    var textStickerAimSize by remember { mutableStateOf(IntSize.Zero) }
    // 마스킹테이프 붙이기(조준 + 쓸어 붙이는 손) 연출 상태. 스티커와 같은 문법이다.
    val maskingTapePlaceSession = remember { MaskingTapePlaceSession() }
    val tapeWorkspace = remember { TapeWorkspaceInteraction() }
    val maskingTapeLiftStates = remember { HashMap<String, DecorationLiftState>() }
    val stickerPlaceDensity = LocalDensity.current
    var postcardPositionInRoot by remember { mutableStateOf(Offset.Zero) }
    var detailRootPositionInRoot by remember { mutableStateOf(Offset.Zero) }

    val baseStickerPx = with(LocalDensity.current) {
        STICKER_BASE_SIZE.toPx()
    }

    val baseSealPx = with(LocalDensity.current) {
        SEAL_BASE_SIZE.toPx()
    }

    val baseTextStickerFontPx = with(LocalDensity.current) {
        TEXT_STICKER_BASE_FONT_SIZE_SP.sp.toPx()
    }

    val baseLabelStickerFontPx = with(LocalDensity.current) {
        LABEL_STICKER_BASE_FONT_SIZE_SP.sp.toPx()
    }

    val baseMaskingTapeWidthPx = with(LocalDensity.current) {
        MASKING_TAPE_BASE_WIDTH.toPx()
    }

    val baseMaskingTapeHeightPx = with(LocalDensity.current) {
        MASKING_TAPE_BASE_HEIGHT.toPx()
    }

    val sealMinVisibleEdgePx = with(LocalDensity.current) {
        SEAL_MIN_VISIBLE_EDGE.toPx()
    }

    // 메뉴를 누른 시점의 화면 상태를 읽는다. 공유와 파일 내보내기가 이 하나를 함께 쓴다.
    val createCurrentFrontOverlaysForExport = { capturedAtMillis: Long? ->
        createFrontOverlaysForExport(
            postcardSize = postcardPreviewSize,
            photoStickers = photoStickers,
            stickerSizes = stickerSizes,
            baseStickerPx = baseStickerPx,
            photoSeals = photoSeals,
            sealSizes = sealSizes,
            baseSealPx = baseSealPx,
            sealMinVisibleEdgePx = sealMinVisibleEdgePx,
            capturedAtMillis = capturedAtMillis,
            textStickers = textStickers,
            textStickerSizes = textStickerSizes,
            baseTextStickerFontPx = baseTextStickerFontPx,
            maskingTapes = photoMaskingTapes,
            maskingTapeSizes = maskingTapeSizes,
            baseMaskingTapeWidthPx = baseMaskingTapeWidthPx,
            baseMaskingTapeHeightPx = baseMaskingTapeHeightPx,
            labelStickers = labelStickers,
            labelStickerSizes = labelStickerSizes,
            baseLabelStickerFontPx = baseLabelStickerFontPx
        )
    }
    val dieLineCache = remember { DieLineCache() }
    val textStickerBaseFontDp =
        with(LocalDensity.current) { TEXT_STICKER_BASE_FONT_SIZE_SP.sp.toDp().value }

    val stickerScaleHandleTouchSize = 44.dp
    val stickerScaleHandleVisibleSize = 24.dp
    val stickerScaleHandleTouchPx = with(LocalDensity.current) {
        stickerScaleHandleTouchSize.toPx()
    }
    val context = LocalContext.current

    val customizationPagerState = rememberPagerState(
        pageCount = { 7 }
    )

    // 156일차: 배경 탭을 떠나거나 화면을 벗어나면 확정하지 않은 배경 임시 값을 버린다.
    LaunchedEffect(customizationPagerState.currentPage) {
        if (customizationPagerState.currentPage != BACKGROUND_TAB_PAGE_INDEX) {
            viewModel.cancelBackgroundPreview()
        }
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.cancelBackgroundPreview() }
    }
    val latestCustomizationPage by rememberUpdatedState(
        customizationPagerState.currentPage
    )
    val customizationPagerScope = rememberCoroutineScope()
    val customizationPageLabels = remember {
        listOf("사진", "배경", "글귀", "스티커", "테이프", "도장", "낙서")
    }

    // 통합 작업 공간에서 선택한 조각이나 조준 중인 제작 도구의 종류만 보관한다.
    var stickerSubTabIndex by rememberSaveable {
        mutableStateOf(0)
    }
    var workspaceCreateRequest by remember { mutableIntStateOf(-1) }
    var showPlacedStickerPicker by remember { mutableStateOf(false) }
    var focusedPlacedStickerId by remember { mutableStateOf<String?>(null) }
    val stickerWorkspaceBusy = photoStickerPlaceSession.isAiming || photoStickerPlaceSession.isPlacing ||
        textStickerPlaceSession.isAiming || textStickerPlaceSession.isPlacing ||
        labelStickerPlaceSession.isAiming || labelStickerPlaceSession.isPlacing
    LaunchedEffect(selectedStickerId, selectedTextStickerId, selectedLabelStickerId) {
        if (focusedPlacedStickerId !in listOf(selectedStickerId, selectedTextStickerId, selectedLabelStickerId)) {
            focusedPlacedStickerId = null
        }
        stickerSubTabIndex = when {
            selectedLabelStickerId != null -> 2
            selectedTextStickerId != null -> 1
            selectedStickerId != null -> 0
            else -> stickerSubTabIndex.coerceIn(0, 2)
        }
    }

    val selectedLayout =
        remember(postcard?.layoutStyle) {
            PostcardLayoutStyle.entries
                .firstOrNull { layout ->
                    layout.name ==
                            postcard?.layoutStyle
                }
                ?: PostcardLayoutStyle.STAMP
        }

    val selectedFont =
        remember(postcard?.messageFont) {
            PostcardTextFont.entries
                .firstOrNull { font ->
                    font.name ==
                            postcard?.messageFont
                }
                ?: PostcardTextFont.SERIF
        }

    val selectedDateFormat =
        remember(postcard?.dateFormat) {
            PostcardDateFormat.entries
                .firstOrNull { dateFormat ->
                    dateFormat.name ==
                            postcard?.dateFormat
                }
                ?: PostcardDateFormat.DOT
        }

    LaunchedEffect(postcardId) {
        viewModel.resetShareState()
        viewModel.loadPostcard(postcardId)
        viewModel.loadStickerSealStateAndAutoRestoreDraft(postcardId)
    }

    val exitScope = rememberCoroutineScope()
    // 아래 시스템 back(BackHandler)은 controlsEnabled(backgroundUpdateState 등
    // Saving 플래그)를 전혀 확인하지 않으므로, 저장이 실제 DAO 쓰기에 닿기 전에도
    // 화면을 나갈 수 있다. 나가기 전 아직 끝나지 않은 저장을 기다려야
    // ViewModelStore가 clear()되기 전에 마지막 값이 Room에 반영된다.
    // 124일차: 삭제 중에는 나가지 않는다. 상단 뒤로 버튼처럼 막아, 삭제가 끝나기 전에 같은
    // 엽서로 다시 들어오거나 삭제 완료 복귀와 겹쳐 화면이 두 번 닫히는 일을 막는다.
    // 179일차: 기다리는 동안이나 닫히는 중에 뒤로를 더 눌러도, 삭제·보내기 완료와 겹쳐도 한 번만 닫는다.
    // 두 번 닫으면 그 아래 갤러리까지 닫힌다.
    val exitOnce = remember { ExitOnce() }
    val leaveOnce: () -> Unit = { if (exitOnce.claim()) onNavigateBack() }
    val navigateBackAfterPendingStyleSaves: () -> Unit = {
        if (deleteState !is PostcardDeleteState.Deleting) {
            if (exitOnce.waiting?.isActive != true) {
                exitOnce.waiting = exitScope.launch {
                    viewModel.awaitPendingStyleSaves()
                    leaveOnce()
                }
            }
        }
    }

    BackHandler {
        navigateBackAfterPendingStyleSaves()
    }

    // 인주를 묻힌 도장을 작업대에서 엽서로 끌어와 손을 떼면 그 자리에 찍는다.
    val stampFingerOffset = with(LocalDensity.current) { SEAL_STAMP_FINGER_OFFSET.toPx() }
    val stampDragListener =
        remember(stampFingerOffset) {
            object : MiniStampDragListener {
                private fun contact(finger: Offset) =
                    finger - Offset(0f, stampFingerOffset) - postcardPositionInRoot

                override fun onStart(finger: Offset, foot: Offset, benchPxPerMm: Float) {
                    val contact = contact(finger)
                    val aim = sealStampSession.phase as? SealStampPhase.Aiming ?: return
                    val side = baseSealPx * aim.scale
                    val density = stampFingerOffset / SEAL_STAMP_FINGER_OFFSET.value
                    val pxPerMm = dragStampPxPerMm(aim.type, side, density, benchPxPerMm, approach = 0f)
                    val heldFoot =
                        contact + Offset(0f, HELD_COVER_MM * pxPerMm - heldStampLiftPx(aim.type.inkStampSpec, side, pxPerMm))
                    sealStampSession.startDrag(contact, foot - postcardPositionInRoot - heldFoot, postcardPreviewSize, benchPxPerMm)
                }

                override fun onMove(finger: Offset) = sealStampSession.dragTo(contact(finger), postcardPreviewSize)

                override fun onDrop() {
                    sealStampSession.dropDrag(postcardPreviewSize)
                }

                override fun onCancel() = sealStampSession.cancelDrag()
            }
        }

    // 도장 탭을 벗어나거나 뒷면으로 바뀌면 조준을 접는다(도장 생성 없음).
    LaunchedEffect(
        customizationPagerState.currentPage,
        isBackFace
    ) {
        if (
            customizationPagerState.currentPage != SEAL_TAB_PAGE_INDEX ||
            isBackFace
        ) {
            sealStampSession.cancelAiming()
        }
    }

    // 조준 중 뒤로가기는 조준만 취소한다. 손이 움직이는 짧은 동안에는 뒤로가기를
    // 흘려보내 도장이 반쯤 찍힌 채 화면이 닫히지 않게 한다.
    BackHandler(
        enabled = sealStampSession.isAiming || sealStampSession.isStamping
    ) {
        sealStampSession.cancelAiming()
    }

    // 조준에 쓰다 버린 파일(원본 또는 조준 중 배경제거 결과)을 기존 정리 경로로 지운다.
    // 두 함수 모두 자기 폴더(sticker_originals/ 또는 cache/photo_stickers/·sticker_bgs/)
    // 안의 file:// 이면서 지금 스티커·undo/redo 어디에서도 참조하지 않을 때만 지우고,
    // 다른 폴더의 파일이나 SAF(파일에서 추가) URI는 건드리지 않는다.
    fun discardPhotoStickerAimOriginal(uri: Uri) {
        viewModel.deleteStickerCacheUri(uri)
        viewModel.deleteStickerOriginalIfUnreferenced(
            uri,
            viewModel.photoStickers.value
        )
    }

    var photoStickerAimBackgroundError by remember {
        mutableStateOf<String?>(null)
    }

    // 누끼 스티커의 보이는 부분 표본점. 끌기·크기·회전 때 "보이는 부분만 엽서 안" 경계에 쓴다.
    val stickerCutoutSilhouettes by viewModel.stickerCutoutSilhouettes.collectAsState()
    val latestStickerCutoutSilhouettes by rememberUpdatedState(stickerCutoutSilhouettes)

    LaunchedEffect(photoStickers) {
        photoStickers
            .filter { it.isBackgroundRemoved }
            .forEach { viewModel.loadStickerCutoutSilhouette(it.displayedUri) }
    }

    // 통합 스티커 작업 공간을 열 때 세 종류를 새로 읽는다.
    val stashedPhotoStickers by viewModel.stashedPhotoStickers.collectAsState()
    val stashedTextStickers by viewModel.stashedTextStickers.collectAsState()
    val stashedLabelStickers by viewModel.stashedLabelStickers.collectAsState()

    LaunchedEffect(customizationPagerState.currentPage) {
        if (customizationPagerState.currentPage == STICKER_TAB_PAGE_INDEX) {
            viewModel.loadStashedPhotoStickers()
            viewModel.loadStashedTextAndLabelStickers()
        }
    }

    // 사용자가 붙인 사진 스티커를 끌거나 키우거나 돌릴 때의 경계. 기본 모양은 칸 전체,
    // 누끼는 보이는 부분만 엽서 안(표본점을 아직 모르면 느슨한 규칙).
    fun clampPlacedStickerOffset(
        sticker: PhotoStickerItem,
        offset: Offset,
        stickerSize: IntSize,
        rotationDegrees: Float
    ): Offset =
        clampPhotoStickerOffset(
            offset = offset,
            postcardSize = postcardPreviewSize,
            stickerSize = stickerSize,
            isBackgroundRemoved = sticker.isBackgroundRemoved,
            cutoutSilhouette = latestStickerCutoutSilhouettes[sticker.displayedUri],
            rotationDegrees = rotationDegrees,
            flipHorizontal = sticker.flipHorizontal,
            flipVertical = sticker.flipVertical
        )

    // 돌린 뒤 누끼의 보이는 부분이 엽서 밖으로 나가지 않게 자리만 다시 맞춘다.
    fun rotatedStickerOffset(sticker: PhotoStickerItem, rotationDegrees: Float): Offset? {
        val offset = sticker.offset ?: return null
        val size = stickerSizes[sticker.id] ?: return offset
        if (!sticker.isBackgroundRemoved || postcardPreviewSize == IntSize.Zero) return offset
        return clampPlacedStickerOffset(sticker, offset, size, rotationDegrees)
    }

    // 조준 중 `배경제거`/`원본복원`. 결과가 도착했을 때 조준이 이미 바뀌었으면 결과를 정리한다.
    fun togglePhotoStickerAimBackground() {
        photoStickerAimBackgroundError = null
        val request =
            photoStickerPlaceSession.toggleAimBackground(
                postcardSize = postcardPreviewSize,
                baseStickerSidePx = baseStickerPx
            ) ?: return
        viewModel.removeAimStickerBackground(
            sourceUri = request.source,
            onRemoved = { resultUri, silhouette ->
                photoStickerPlaceSession
                    .applyAimBackgroundRemoval(
                        stickerId = request.stickerId,
                        removedBgSource = resultUri,
                        cutoutSilhouette = silhouette
                    )
                    ?.let(::discardPhotoStickerAimOriginal)
            },
            onFailed = {
                photoStickerPlaceSession.failAimBackgroundRemoval(request.stickerId)
                photoStickerAimBackgroundError =
                    "배경 제거를 준비하지 못했어. 잠시 뒤 다시 시도해줘."
            }
        )
    }

    // 고른 사진(복사 완료 또는 SAF URI)으로 조준을 시작한다. 바로 붙이지 않고 조준부터 —
    // 실제 스티커는 핀셋이 종이에 닿는 순간 undo 한 건으로 만들어진다.
    // 복사를 기다리는 사이 조준할 수 없는 상태(엽서 크기 미측정, 다른 탭, 뒷면)가
    // 됐으면 고른 사진을 잃지 않도록 예전처럼 가운데에 바로 붙인다.
    fun startPhotoStickerAim(originalUri: Uri) {
        val canAim =
            postcardPreviewSize != IntSize.Zero &&
                    customizationPagerState.currentPage == STICKER_TAB_PAGE_INDEX &&
                    stickerSubTabIndex == 0 &&
                    !isBackFace
        if (!canAim) {
            viewModel.addPlacedPhotoSticker(
                PhotoStickerItem(
                    originalUri = originalUri,
                    displayedUri = originalUri
                )
            )
            return
        }
        viewModel.setSelectedStickerId(null)
        photoStickerAimBackgroundError = null
        photoStickerPlaceSession
            .startAiming(
                source = originalUri,
                postcardSize = postcardPreviewSize,
                baseStickerSidePx = baseStickerPx
            )
            .forEach(::discardPhotoStickerAimOriginal)
    }

    // 110일차: 스티커 통에서 꺼낸 조각의 오림·뒤집기. 핀셋이 닿아 그 조준의 스티커가
    // 생길 때만 입힌다(일반 사진 조준은 id가 달라 영향 없음).
    var pendingStashedStickerShape by remember {
        mutableStateOf<StashedStickerShape?>(null)
    }

    // 스티커 통 조각(이미 이 엽서 몫으로 복사됨)으로 조준을 시작한다. 누끼가 있으면 다시
    // 배경제거를 돌리지 않고 그대로 쓴다. 조준할 수 없는 상태면 일반 사진처럼 바로 붙인다.
    fun startStashedPhotoStickerAim(
        originalUri: Uri,
        cutoutUri: Uri?,
        cutoutSilhouette: List<Offset>?,
        stashed: StashedPhotoSticker
    ) {
        val isBackgroundRemoved = stashed.isBackgroundRemoved && cutoutUri != null
        val canAim =
            postcardPreviewSize != IntSize.Zero &&
                    customizationPagerState.currentPage == STICKER_TAB_PAGE_INDEX &&
                    stickerSubTabIndex == 0 &&
                    !isBackFace
        if (!canAim) {
            viewModel.addPlacedPhotoSticker(
                PhotoStickerItem(
                    originalUri = originalUri,
                    displayedUri = cutoutUri?.takeIf { isBackgroundRemoved } ?: originalUri,
                    removedBgUri = cutoutUri,
                    isBackgroundRemoved = isBackgroundRemoved,
                    edgeStyle = stashed.edgeStyle,
                    edgeSeed = stashed.edgeSeed,
                    flipHorizontal = stashed.flipHorizontal,
                    flipVertical = stashed.flipVertical
                )
            )
            return
        }
        viewModel.setSelectedStickerId(null)
        photoStickerAimBackgroundError = null
        photoStickerPlaceSession
            .startAiming(
                source = originalUri,
                postcardSize = postcardPreviewSize,
                baseStickerSidePx = baseStickerPx,
                removedBgSource = cutoutUri,
                isBackgroundRemoved = isBackgroundRemoved,
                cutoutSilhouette = cutoutSilhouette,
                flipHorizontal = stashed.flipHorizontal,
                flipVertical = stashed.flipVertical,
                edgeStyle = stashed.edgeStyle,
                edgeSeed = stashed.edgeSeed
            )
            .forEach(::discardPhotoStickerAimOriginal)
        pendingStashedStickerShape =
            (photoStickerPlaceSession.phase as? PhotoStickerPlacePhase.Aiming)
                ?.let { aim -> stashed.shapeFor(aim.stickerId) }
    }

    fun clearWorkspaceSelection() {
        focusedPlacedStickerId = null
        viewModel.setSelectedStickerId(null)
        viewModel.setSelectedTextStickerId(null)
        viewModel.setSelectedLabelStickerId(null)
    }

    fun startWorkspaceTextSticker(item: TextStickerItem) {
        if (postcardPreviewSize == IntSize.Zero) {
            viewModel.recordTextStickerSnapshotForUndo()
            viewModel.setTextStickers(viewModel.textStickers.value + item)
            viewModel.setSelectedTextStickerId(item.id)
        } else {
            clearWorkspaceSelection()
            textStickerAimSize = IntSize.Zero
            textStickerPlaceSession.startAiming(draft = item, postcardSize = postcardPreviewSize)
        }
    }

    fun startWorkspaceLabelSticker(item: LabelStickerItem) {
        if (postcardPreviewSize == IntSize.Zero) {
            viewModel.recordLabelStickerSnapshotForUndo()
            viewModel.setLabelStickers(viewModel.labelStickers.value + item)
            viewModel.setSelectedLabelStickerId(item.id)
        } else {
            clearWorkspaceSelection()
            labelStickerPlaceSession.startAiming(draft = item, postcardSize = postcardPreviewSize, labelSize = labelStickerSizePx(item, stickerPlaceDensity))
        }
    }

    // 스티커 탭 밖에서는 선택을 남기지 않는다. 떠날 때 풀고, 편집 초안이 되살린 지난 선택도
    // 여기서 풀어 탭을 열자마자 고른 적 없는 스티커가 선택돼 보이지 않게 한다.
    LaunchedEffect(
        customizationPagerState.currentPage,
        selectedStickerId,
        selectedTextStickerId,
        selectedLabelStickerId
    ) {
        if (customizationPagerState.currentPage != STICKER_TAB_PAGE_INDEX) {
            clearWorkspaceSelection()
        }
    }

    // 다른 제작 종류나 탭으로 바뀌면 조준만 접는다.
    LaunchedEffect(
        customizationPagerState.currentPage,
        stickerSubTabIndex,
        isBackFace
    ) {
        if (
            customizationPagerState.currentPage != STICKER_TAB_PAGE_INDEX ||
            stickerSubTabIndex != 0 ||
            isBackFace
        ) {
            photoStickerPlaceSession.cancelAiming()
                .forEach(::discardPhotoStickerAimOriginal)
        }
    }

    // 라벨 탭을 벗어나거나 뒷면으로 바뀌면 라벨 조준을 접는다(라벨 생성 없음).
    LaunchedEffect(
        customizationPagerState.currentPage,
        stickerSubTabIndex,
        isBackFace
    ) {
        if (
            customizationPagerState.currentPage != STICKER_TAB_PAGE_INDEX ||
            stickerSubTabIndex != 2 ||
            isBackFace
        ) {
            labelStickerPlaceSession.cancelAiming()
        }
    }

    BackHandler(
        enabled = labelStickerPlaceSession.isAiming || labelStickerPlaceSession.isPlacing
    ) {
        labelStickerPlaceSession.cancelAiming()
    }

    // 텍스트 탭을 벗어나거나 뒷면으로 바뀌면 텍스트 조준을 접는다(스티커 생성 없음).
    LaunchedEffect(
        customizationPagerState.currentPage,
        stickerSubTabIndex,
        isBackFace
    ) {
        if (
            customizationPagerState.currentPage != STICKER_TAB_PAGE_INDEX ||
            stickerSubTabIndex != 1 ||
            isBackFace
        ) {
            textStickerPlaceSession.cancelAiming()
        }
    }

    BackHandler(
        enabled = textStickerPlaceSession.isAiming || textStickerPlaceSession.isPlacing
    ) {
        textStickerPlaceSession.cancelAiming()
    }

    // 조준하다 버린 사진 테이프의 복사본만 정리한다. 붙은 테이프·undo/redo가 쓰는
    // 파일은 deleteMaskingTapePhotoIfUnreferenced가 남겨 둔다.
    fun discardMaskingTapeAimDraft(draft: MaskingTapeItem) {
        val photoUri = draft.photoUri ?: return
        viewModel.deleteMaskingTapePhotoIfUnreferenced(
            photoUri,
            viewModel.photoMaskingTapes.value
        )
    }

    // 새 테이프는 조준부터 한다. 늦은 복사 결과는 화면/엽서가 맞지 않으면 부착하지 않는다.
    fun startMaskingTapeAim(draft: MaskingTapeItem) {
        val canAim =
            postcardPreviewSize != IntSize.Zero &&
                    viewModel.postcard.value?.id == postcardId &&
                    customizationPagerState.currentPage == MASKING_TAPE_TAB_PAGE_INDEX &&
                    !isBackFace
        if (!canAim) {
            discardMaskingTapeAimDraft(draft)
            return
        }
        viewModel.setSelectedMaskingTapeId(null)
        maskingTapePlaceSession
            .startAiming(
                draft = draft,
                postcardSize = postcardPreviewSize,
                tapeSize = maskingTapeSizePx(draft, stickerPlaceDensity)
            )
            .forEach(::discardMaskingTapeAimDraft)
    }

    // 테이프 탭을 벗어나거나 뒷면으로 바뀌면 테이프 조준을 접는다(테이프 생성 없음).
    LaunchedEffect(
        customizationPagerState.currentPage,
        isBackFace
    ) {
        if (
            customizationPagerState.currentPage != MASKING_TAPE_TAB_PAGE_INDEX ||
            isBackFace
        ) {
            tapeWorkspace.invalidate()
            maskingTapePlaceSession.cancelAiming()
                .forEach(::discardMaskingTapeAimDraft)
        }
    }

    BackHandler(
        enabled = maskingTapePlaceSession.isAiming || maskingTapePlaceSession.isPlacing
    ) {
        maskingTapePlaceSession.cancelAiming()
            .forEach(::discardMaskingTapeAimDraft)
    }

    // 화면을 떠나면 아직 붙지 않은 조준 사진만 정리한다.
    DisposableEffect(Unit) {
        onDispose {
            photoStickerPlaceSession.abandon()
                .forEach(::discardPhotoStickerAimOriginal)
            tapeWorkspace.invalidate()
            maskingTapePlaceSession.abandon()
                .forEach(::discardMaskingTapeAimDraft)
        }
    }

    // 조준 중 뒤로가기는 조준만 취소하고, 쓸어 붙이는 중에는 자리 잡기로 돌아간다.
    BackHandler(
        enabled = photoStickerPlaceSession.isAiming || photoStickerPlaceSession.isPlacing
    ) {
        if (photoStickerPlaceSession.isPlacing) {
            photoStickerPlaceSession.returnToAiming()
        } else {
            photoStickerPlaceSession.cancelAiming()
                .forEach(::discardPhotoStickerAimOriginal)
        }
    }

    // 미래로 발송된 엽서는 직접 detail/{id} 딥링크로 들어오더라도 편집
    // UI/미리보기를 절대 그리지 않는다 — 아래 이 시점 이후의 코드(편집기,
    // 상단 액션 바, 공유·내보내기 다이얼로그 등)는 SENT 상태에서는 아예
    // 도달하지 않는다. 편집 UI가 없으니 어떤 조작도 트리거될 수 없어
    // controlsEnabled 등 다른 가드와 별개로 완전히 차단된다.
    val sealedPostcard = postcard
    if (sealedPostcard != null && sealedPostcard.futureMailState == FUTURE_MAIL_STATE_SENT) {
        val deliverAtMillis = sealedPostcard.futureMailDeliverAt
        // 도착 여부와 D-day는 자정 기준 날짜 비교라(FutureMailLogic), 날짜가
        // 바뀔 때만 시각을 다시 읽으면 충분하다. key 없는 remember로 두면 앱을
        // 켜 둔 채 자정을 넘겼을 때 봉인 화면이 어제에 머문다.
        val today = rememberTodayDate()
        val now = remember(today) { System.currentTimeMillis() }

        val arrived = remember(deliverAtMillis, now) {
            deliverAtMillis != null && isFutureMailArrived(deliverAtMillis, now)
        }

        val daysLeft = remember(deliverAtMillis, now) {
            deliverAtMillis?.let { daysUntilFutureMail(it, now) }
        }

        val formattedDate = remember(deliverAtMillis) {
            deliverAtMillis?.let {
                DateTimeFormatter
                    .ofPattern("yyyy년 M월 d일", Locale.KOREA)
                    .format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))
            }
        }

        FutureMailSealedContent(
            arrived = arrived,
            daysLeft = daysLeft,
            formattedDate = formattedDate,
            onNavigateBack = navigateBackAfterPendingStyleSaves
        )
        return
    }

    EditorResultEffects(
        viewModel = viewModel,
        deleteState = deleteState,
        futureMailSendState = futureMailSendState,
        backgroundUpdateState = backgroundUpdateState,
        layoutUpdateState = layoutUpdateState,
        confirmSaveState = confirmSaveState,
        shareState = shareState,
        onNavigateBack = leaveOnce
    )

    LaunchedEffect(
        photoStickers,
        postcardPreviewSize,
        stickerSizes
    ) {
        if (postcardPreviewSize == IntSize.Zero) {
            return@LaunchedEffect
        }

        val updated = photoStickers.map { sticker ->
            val stickerSize =
                stickerSizes[sticker.id]

            if (
                stickerSize == null ||
                stickerSize == IntSize.Zero
            ) {
                return@map sticker
            }

            val newOffset =
                if (sticker.offset == null) {
                    centeredStickerOffset(
                        postcardSize = postcardPreviewSize,
                        stickerSize = stickerSize
                    )
                } else {
                    // 누끼는 느슨한 규칙(표본점 없이)으로만 — 끌어서 놓은 자리를 당기지 않는다.
                    clampPhotoStickerOffset(
                        offset = sticker.offset,
                        postcardSize = postcardPreviewSize,
                        stickerSize = stickerSize,
                        isBackgroundRemoved = sticker.isBackgroundRemoved,
                        cutoutSilhouette = null,
                        rotationDegrees = sticker.rotationDegrees
                    )
                }

            sticker.copy(offset = newOffset)
        }

        if (updated != photoStickers) {
            viewModel.setPhotoStickers(updated)
        }
    }

    LaunchedEffect(stickerBackgroundRemovalState) {
        when (
            val removalState =
                stickerBackgroundRemovalState
        ) {
            is StickerBackgroundRemovalState.Success -> {
                val targetId = removalState.stickerId

                val cacheUrisToDelete = mutableListOf<Uri>()
                val currentStickers = viewModel.photoStickers.value

                val updatedStickers = currentStickers.map { sticker ->
                    if (sticker.id != targetId) {
                        return@map sticker
                    }

                    if (sticker.originalUri != removalState.sourceUri) {
                        cacheUrisToDelete += removalState.resultUri
                        return@map sticker
                    }

                    sticker.removedBgUri?.let { oldUri ->
                        if (oldUri != removalState.resultUri) {
                            cacheUrisToDelete += oldUri
                        }
                    }

                    sticker.copy(
                        removedBgUri = removalState.resultUri,
                        displayedUri = removalState.resultUri,
                        isBackgroundRemoved = true
                    )
                }

                if (updatedStickers != currentStickers) {
                    viewModel.recordStickerSnapshotForUndo()
                    viewModel.setPhotoStickers(updatedStickers)
                } else if (currentStickers.none { it.id == targetId }) {
                    cacheUrisToDelete += removalState.resultUri
                }

                cacheUrisToDelete.distinct().forEach { uri ->
                    viewModel.deleteStickerCacheUri(uri)
                }

                backgroundRemovalError = null
                viewModel.resetStickerBackgroundRemovalState()
            }

            is StickerBackgroundRemovalState.Error -> {
                backgroundRemovalError =
                    removalState.message
                viewModel
                    .resetStickerBackgroundRemovalState()
            }

            else -> Unit
        }
    }

    val isRemovingBackground =
        stickerBackgroundRemovalState is StickerBackgroundRemovalState.Removing

    val controlsEnabled =
        backExportRequest == null &&
                !isFlipAnimating &&
                exportState !is ExportState.Exporting &&
                shareState !is ShareState.Preparing &&
                backgroundUpdateState !is BackgroundUpdateState.Saving &&
                layoutUpdateState !is LayoutUpdateState.Saving &&
                confirmSaveState !is ConfirmSaveState.Saving &&
                deleteState !is PostcardDeleteState.Deleting &&
                !isRemovingBackground
    val latestControlsEnabled by rememberUpdatedState(controlsEnabled)

    /**
     * 배경색 선택(160일차부터 색 견본집 팬덱, 이전 HSV 피커) 전용 — controlsEnabled에서
     * backgroundUpdateState 조건만 뺀 값. 당시 배경색 저장은 HSV
     * 드래그 프레임마다 즉시 호출돼 backgroundUpdateState를 Saving→Success로
     * 매우 빠르게 반복 전환시키므로, controlsEnabled를 그대로 이 피커의
     * enabled로 넘기면 피커 자신의 저장 상태가 자신의 입력을 계속 막았다
     * 풀었다 하는 자기참조 피드백 루프가 생겨 드래그 중 화면이 빠르게
     * 깜빡인다(57일차 실기기 회귀 — enabled wiring 수정 직후 발견). 스티커/
     * 마스킹테이프 등 다른 곳의 같은 HSV 컴포넌트는 커스텀 색상을 로컬
     * draft로만 들고 있다가 확정 시에만 저장하므로 이 문제가 없다. export/
     * 공유/폰트/레이아웃/날짜형식 저장·확정 저장·삭제·배경제거처럼 이
     * 피커와 무관한 다른 진짜 차단 상태에서는 controlsEnabled와 동일하게
     * 계속 막는다.
     */
    val backgroundColorPickerEnabled =
        exportState !is ExportState.Exporting &&
                shareState !is ShareState.Preparing &&
                layoutUpdateState !is LayoutUpdateState.Saving &&
                confirmSaveState !is ConfirmSaveState.Saving &&
                deleteState !is PostcardDeleteState.Deleting &&
                !isRemovingBackground

    val detailSnackbarHostState =
        remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.textScaleSaveErrors.collect { message ->
            detailSnackbarHostState.showSnackbar(message)
        }
    }

    // 110일차 QA: 스티커 통 알림이 위쪽에서 엽서를 가린다는 피드백으로, 이 알림만
    // 하단 편집 메뉴 바로 위에 띄운다(다른 편집 알림의 위쪽 자리는 그대로).
    val stickerStashSnackbarHostState =
        remember { SnackbarHostState() }
    var editorDockHeightPx by remember { mutableIntStateOf(0) }
    var editorTopHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.stickerStashMessages.collect { message ->
            stickerStashSnackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.draftAutoRestoredEvents.collect {
            val result =
                detailSnackbarHostState.showSnackbar(
                    message = "이전에 꾸미던 상태를 불러왔어",
                    actionLabel = "원래대로",
                    duration = SnackbarDuration.Short
                )

            if (result == SnackbarResult.ActionPerformed) {
                viewModel.revertToConfirmedState()
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.flushDraftNow()
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                detailRootPositionInRoot = it.positionInRoot()
            }
    ) {
    val editorPaperTile = ImageBitmap.imageResource(R.drawable.gallery_paper_tile)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .editorPaperBackground(editorPaperTile)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = 20.dp
                ),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 행동바+구분선+기능줄의 실제 높이 아래에 4dp 간격을 둔다(156일차: 7→4).
            // 선택 라벨이 4dp 내려오고 접촉 그림자가 최대 약 2.1dp라 엽서와 닿지 않는 최소값이다.
            Spacer(
                modifier = Modifier.height(with(LocalDensity.current) { editorTopHeightPx.toDp() } + 4.dp)
            )

            postcard?.let { pc ->
                val postcardPreviewWidthFraction = 0.8f

                // 앞↔뒤 page-turn: 카드를 회전시키는 대신, 오른쪽 아래 모서리에서
                // 왼쪽 위로 이어지는 대각선을 따라 "이미 넘어간 삼각형"이
                // 점점 커지는 clip으로 두 면을 합성하고, 넘어가는 면 위에는
                // 접힘선에 반사한 종이 날개(drawCornerFoldFlap)를 얹는다. 앞/뒤
                // 콘텐츠 자체는 그대로 두고, 각 Box의 drawWithContent만 쓴다.
                // (transformOrigin을 옮겨 카드 전체를 rotationY로 돌리던 이전
                // 시도는 실기기에서 "화면 밖으로 튀어나가는 느낌"으로 확인돼
                // 폐기했다 — cornerFoldClipPath 참고.)
                PostcardFlipCanvasFrame(
                    widthFraction = postcardPreviewWidthFraction,
                    isBackFace = isBackFace,
                    flipRotationDegrees = flipRotation.value,
                    isFlipAnimating = isFlipAnimating,
                    frontBackgroundColorArgb = pc.backgroundColorArgb,
                    modifier = Modifier
                        .background(
                            color = Color(
                                backgroundPreview?.colorArgb ?: pc.backgroundColorArgb
                            ),
                            shape = RectangleShape
                        )
                        .onSizeChanged { size ->
                            postcardPreviewSize = size
                        }
                        .onGloballyPositioned {
                            postcardPositionInRoot = it.positionInRoot()
                        }
                        .postcardPhotoTransformGesture(
                            selectedLayout = selectedLayout,
                            postcardPreviewSize = { postcardPreviewSize },
                            latestPostcard = { latestPostcard },
                            latestControlsEnabled = { latestControlsEnabled },
                            latestCustomizationPage = { latestCustomizationPage },
                            viewModel = viewModel
                        ),
                    frontContent = {
                        PostcardPreviewContent(
                            imagePath = pc.imagePath,
                            message = pc.message,
                            backgroundColorArgb =
                                backgroundPreview?.colorArgb ?: pc.backgroundColorArgb,
                            // 저장된 무늬 값 그대로(HAND:<해시> 포함) — enum 이름으로 바꾸면 손그림 무늬가 사라진다.
                            backgroundPattern =
                                pc.backgroundPattern,
                            messageFont = selectedFont.name,
                            layoutStyle = selectedLayout.name,
                            capturedAt = pc.capturedAt,
                            dateFormat =
                                selectedDateFormat.name,
                            messageTextScale =
                                pc.messageTextScale,
                            dateTextScale =
                                pc.dateTextScale,
                            backgroundPatternDensity =
                                backgroundPreview?.density
                                    ?: pc.backgroundPatternDensity,
                            stampPhotoScale =
                                pc.stampPhotoScale,
                            polaroidPhotoScale =
                                pc.polaroidPhotoScale,
                            photoEdgeBlur =
                                pc.photoEdgeBlur,
                            stampPhotoOffsetX =
                                pc.stampPhotoOffsetX,
                            stampPhotoOffsetY =
                                pc.stampPhotoOffsetY,
                            polaroidPhotoOffsetX =
                                pc.polaroidPhotoOffsetX,
                            polaroidPhotoOffsetY =
                                pc.polaroidPhotoOffsetY,
                            tapedFilmPhotoOffsetX =
                                pc.tapedFilmPhotoOffsetX,
                            tapedFilmPhotoOffsetY =
                                pc.tapedFilmPhotoOffsetY,
                            stampPhotoZoom =
                                pc.stampPhotoZoom,
                            polaroidPhotoZoom =
                                pc.polaroidPhotoZoom,
                            tapedFilmPhotoZoom =
                                pc.tapedFilmPhotoZoom,
                            // 157일차 I: 확정 손그림 무늬(exporter는 같은 무늬를 엽서 사본 파일에서 읽는다).
                            handDrawnPattern =
                                HandDrawnPatternCodec.hashOf(pc.backgroundPattern)?.let(handDrawnPatterns::get),
                            borderStyle = pc.borderStyle,
                            borderTone = pc.borderTone,
                            borderIntensity = pc.borderIntensity
                        )

                        PlacedMaskingTapesLayer(
                            photoMaskingTapes = photoMaskingTapes,
                            selectedMaskingTapeId = selectedMaskingTapeId,
                            isMaskingTapeTab = latestCustomizationPage == MASKING_TAPE_TAB_PAGE_INDEX,
                            maskingTapeLiftStates = maskingTapeLiftStates,
                            dieLineCache = dieLineCache,
                            onTapeSizeChanged = { id, size -> maskingTapeSizes += (id to size) }
                        )

                        PlacedPhotoStickersLayer(
                            photoStickers = photoStickers,
                            selectedStickerId = selectedStickerId,
                            resolvedStickerEditMode = resolvedStickerEditMode,
                            stickerSizes = stickerSizes,
                            postcardPreviewSize = postcardPreviewSize,
                            baseStickerPx = baseStickerPx,
                            isStickerTab = latestCustomizationPage == STICKER_TAB_PAGE_INDEX,
                            stickerSubTabIndex = stickerSubTabIndex,
                            stickerWorkspaceBusy = stickerWorkspaceBusy,
                            focusedPlacedStickerId = focusedPlacedStickerId,
                            controlsEnabled = controlsEnabled,
                            stickerScaleHandleTouchSize = stickerScaleHandleTouchSize,
                            stickerScaleHandleVisibleSize = stickerScaleHandleVisibleSize,
                            stickerScaleHandleTouchPx = stickerScaleHandleTouchPx,
                            dieLineCache = dieLineCache,
                            clampPlacedStickerOffset = ::clampPlacedStickerOffset,
                            rotatedStickerOffset = ::rotatedStickerOffset,
                            onStickerSizeChanged = { id, size -> stickerSizes += (id to size) },
                            onClearEditModeOwner = { stickerEditModeOwnerId = null },
                            onSelectSticker = viewModel::setSelectedStickerId,
                            onRecordUndo = viewModel::recordStickerSnapshotForUndo,
                            onUpdateStickers = viewModel::setPhotoStickers
                        )

                        PlacedSealsLayer(
                            photoSeals = photoSeals,
                            selectedSealId = selectedSealId,
                            sealSizes = sealSizes,
                            postcardPreviewSize = postcardPreviewSize,
                            capturedAtMillis = pc.capturedAt,
                            isSealTab = latestCustomizationPage == SEAL_TAB_PAGE_INDEX,
                            controlsEnabled = controlsEnabled,
                            sealStampSession = sealStampSession,
                            dieLineCache = dieLineCache,
                            onSealSizeChanged = { id, size -> sealSizes += (id to size) },
                            onSelectSeal = viewModel::setSelectedSealId,
                            onRecordUndo = viewModel::recordSealSnapshotForUndo,
                            onUpdateSeals = viewModel::setPhotoSeals
                        )

                        PlacedTextStickersLayer(
                            textStickers = textStickers,
                            selectedTextStickerId = selectedTextStickerId,
                            textStickerSizes = textStickerSizes,
                            postcardPreviewSize = postcardPreviewSize,
                            textStickerBaseFontDp = textStickerBaseFontDp,
                            isStickerTab = latestCustomizationPage == STICKER_TAB_PAGE_INDEX,
                            stickerSubTabIndex = stickerSubTabIndex,
                            stickerWorkspaceBusy = stickerWorkspaceBusy,
                            focusedPlacedStickerId = focusedPlacedStickerId,
                            controlsEnabled = controlsEnabled,
                            dieLineCache = dieLineCache,
                            onTextStickerSizeChanged = { id, size -> textStickerSizes += (id to size) },
                            onSelectTextSticker = viewModel::setSelectedTextStickerId,
                            onRecordUndo = viewModel::recordTextStickerSnapshotForUndo,
                            onUpdateTextStickers = viewModel::setTextStickers
                        )

                        // 낙서는 사진·스티커·도장·텍스트 스티커보다 위에, 라벨 스티커보다 아래에 그린다.
                        DoodleCanvasLayer(
                            doodleStrokes = doodleStrokes,
                            doodleTool = doodleTool,
                            doodleColorArgb = doodleColorArgb,
                            doodleWidth = doodleWidth,
                            postcardPreviewSize = postcardPreviewSize,
                            isDoodleInputActive =
                                controlsEnabled &&
                                    customizationPagerState.currentPage == DOODLE_TAB_PAGE_INDEX,
                            onRecordUndo = viewModel::recordDoodleSnapshotForUndo,
                            onUpdateStrokes = viewModel::setDoodleStrokes
                        )

                        PlacedLabelStickersLayer(
                            labelStickers = labelStickers,
                            selectedLabelStickerId = selectedLabelStickerId,
                            labelStickerSizes = labelStickerSizes,
                            postcardPreviewSize = postcardPreviewSize,
                            isStickerTab = latestCustomizationPage == STICKER_TAB_PAGE_INDEX,
                            stickerSubTabIndex = stickerSubTabIndex,
                            stickerWorkspaceBusy = stickerWorkspaceBusy,
                            focusedPlacedStickerId = focusedPlacedStickerId,
                            controlsEnabled = controlsEnabled,
                            dieLineCache = dieLineCache,
                            onLabelStickerSizeChanged = { id, size -> labelStickerSizes += (id to size) },
                            onSelectLabelSticker = viewModel::setSelectedLabelStickerId,
                            onRecordUndo = viewModel::recordLabelStickerSnapshotForUndo,
                            onUpdateLabelStickers = viewModel::setLabelStickers
                        )

                        SealAimPreview(
                            session = sealStampSession,
                            capturedAtMillis = pc.capturedAt,
                            sealBaseSize = SEAL_BASE_SIZE,
                            postcardSize = postcardPreviewSize
                        )
                        PhotoStickerAimPreview(
                            session = photoStickerPlaceSession,
                            stickerBaseSize = STICKER_BASE_SIZE,
                            baseStickerPx = baseStickerPx,
                            postcardSize = { postcardPreviewSize },
                            sweepReady = isPhotoStickerSweepReady
                        )
                        TextStickerAimPreview(
                            session = textStickerPlaceSession,
                            textSize = { textStickerAimSize },
                            onMeasured = { size -> textStickerAimSize = size },
                            postcardSize = { postcardPreviewSize }
                        )
                        LabelStickerAimPreview(
                            session = labelStickerPlaceSession,
                            postcardSize = { postcardPreviewSize }
                        )

                        if(controlsEnabled && latestCustomizationPage==MASKING_TAPE_TAB_PAGE_INDEX && !maskingTapePlaceSession.isAiming && !maskingTapePlaceSession.isPlacing) {
                            TapePlacedSelectionLayer(photoMaskingTapes,maskingTapeSizes,postcardPreviewSize,selectedMaskingTapeId,
                                onSelect={viewModel.setSelectedMaskingTapeId(it)},
                                onDragStart={viewModel.recordMaskingTapeSnapshotForUndo()},
                                onMove={id,delta->
                                    if(postcardPreviewSize==IntSize.Zero) return@TapePlacedSelectionLayer
                                    val tape=viewModel.photoMaskingTapes.value.find {it.id==id}
                                    if(tape!=null){
                                        val size=maskingTapeSizes[id]?:maskingTapeSizePx(tape,stickerPlaceDensity)
                                        val old=tape.offset?:centeredStickerOffset(postcardPreviewSize,size)
                                        val offset=clampStickerOffset(old+delta,postcardPreviewSize,size)
                                        viewModel.setPhotoMaskingTapes(viewModel.photoMaskingTapes.value.map {if(it.id==id)it.copy(offset=offset) else it})
                                    }
                                },
                                liftFor={maskingTapeLiftStates[it]})
                        }
                        MaskingTapeAimPreview(
                            session = maskingTapePlaceSession,
                            postcardSize = { postcardPreviewSize },
                            density = stickerPlaceDensity
                        )
                    },
                    backContent = {
                        PostcardBackFaceContent(
                            recipientModifier =
                                pc.backRecipientModifier,
                            onRecipientModifierChanged = { newValue ->
                                viewModel.updateBackRecipientModifier(
                                    newValue
                                )
                            },
                            message = pc.backMessage,
                            onMessageChanged = { newValue ->
                                viewModel.updateBackMessage(
                                    newValue
                                )
                            },
                            capturedAt = pc.capturedAt,
                            enabled = controlsEnabled,
                            postscript = pc.backPostscript,
                            onPostscriptChanged = viewModel::updateBackPostscript,
                            writtenAt = pc.backWrittenAt,
                            writtenOffsetMinutes = pc.backWrittenOffsetMinutes
                        )
                    }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(
                        rememberScrollState(),
                        enabled = !(customizationPagerState.currentPage == MASKING_TAPE_TAB_PAGE_INDEX && tapeWorkspace.pull != null)
                    )
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            postcard?.let { pc ->

                // 156일차: 엽서 아래 첫 줄까지 14→6dp. 모든 꾸미기 탭에 공통으로 적용된다.
                Spacer(
                    modifier = Modifier.height(6.dp)
                )

                HorizontalPager(
                    state = customizationPagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(),
                    verticalAlignment = Alignment.Top
                ) { page ->
                    when (page) {
                        0 -> {
                            PhotoTabContent(
                                viewModel = viewModel,
                                postcard = pc,
                                selectedLayout = selectedLayout,
                                handDrawnPatterns = handDrawnPatterns,
                                scaleDrag = photoScaleDrag,
                                enabled = controlsEnabled
                            )
                        }

                        1 -> {
                            BackgroundTabContent(
                                viewModel = viewModel,
                                postcard = pc,
                                backgroundPreview = backgroundPreview,
                                handDrawnPatterns = handDrawnPatterns,
                                postcardPreviewWidthPx = postcardPreviewSize.width,
                                enabled = controlsEnabled,
                                colorPickerEnabled = backgroundColorPickerEnabled,
                                onOpenHandDrawnPattern = { showHandDrawnPatternDialog = true },
                                onAskRemoveStashedPattern = { hash -> pendingRemoveStashedHash = hash }
                            )
                        }

                        2 -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment =
                                    Alignment.CenterHorizontally
                            ) {
                            LetterPaperStack(
                                message = pc.message,
                                enabled = controlsEnabled,
                                isOpen = letterWriteOpen,
                                onOpen = {
                                    viewModel.resetMessageSaveState()
                                    letterWriteOpen = true
                                }
                            )
                            }
                        }

                        3 -> {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                val workspacePicker: @Composable () -> Unit = {
                                    if (!stickerWorkspaceBusy) {
                                        if (photoStickers.isNotEmpty() || textStickers.isNotEmpty() || labelStickers.isNotEmpty()) {
                                            StickerPlacedPickerAction(controlsEnabled) { showPlacedStickerPicker = true }
                                        } else {
                                            Text("도구를 눌러 스티커를 만들어 봐.", fontSize = 11.sp, color = GraphiteAccent)
                                        }
                                    }
                                }
                                if (stickerSubTabIndex == 0) {
                                PhotoStickerTools(
                                    viewModel = viewModel,
                                    postcardId = postcardId,
                                    photoStickers = photoStickers,
                                    selectedStickerId = selectedStickerId,
                                    placeSession = photoStickerPlaceSession,
                                    createRequested = workspaceCreateRequest == 0,
                                    onCreateOpened = { workspaceCreateRequest = -1 },
                                    workspacePicker = workspacePicker,
                                    backgroundRemovalError = backgroundRemovalError,
                                    onClearBackgroundRemovalError = { backgroundRemovalError = null },
                                    aimBackgroundError = photoStickerAimBackgroundError,
                                    isRemovingBackground = isRemovingBackground,
                                    enabled = controlsEnabled,
                                    onStartAim = ::startPhotoStickerAim,
                                    onToggleAimBackground = { togglePhotoStickerAimBackground() },
                                    onDiscardAimOriginal = ::discardPhotoStickerAimOriginal,
                                    onStickerRemoved = { id -> stickerSizes -= id }
                                )
                                } else if (stickerSubTabIndex == 1) {
                                TextStickerTools(
                                    viewModel = viewModel,
                                    textStickers = textStickers,
                                    selectedTextStickerId = selectedTextStickerId,
                                    placeSession = textStickerPlaceSession,
                                    aimTextSize = { textStickerAimSize },
                                    postcardSize = { postcardPreviewSize },
                                    createRequested = workspaceCreateRequest == 1,
                                    onCreateOpened = { workspaceCreateRequest = -1 },
                                    workspacePicker = workspacePicker,
                                    enabled = controlsEnabled,
                                    onStartAim = ::startWorkspaceTextSticker,
                                    onStickerRemoved = { id -> textStickerSizes -= id }
                                )
                                } else {
                                LabelStickerTools(
                                    viewModel = viewModel,
                                    labelStickers = labelStickers,
                                    selectedLabelStickerId = selectedLabelStickerId,
                                    placeSession = labelStickerPlaceSession,
                                    createRequested = workspaceCreateRequest == 2,
                                    onCreateOpened = { workspaceCreateRequest = -1 },
                                    workspacePicker = workspacePicker,
                                    enabled = controlsEnabled,
                                    onStartAim = ::startWorkspaceLabelSticker,
                                    onStickerRemoved = { id -> labelStickerSizes -= id }
                                )
                                }
                                StickerWorkspace(
                                    photos = stashedPhotoStickers, texts = stashedTextStickers, labels = stashedLabelStickers,
                                    enabled = controlsEnabled && !isBackFace && !stickerWorkspaceBusy,
                                    onMake = { kind ->
                                        clearWorkspaceSelection()
                                        stickerSubTabIndex = kind
                                        workspaceCreateRequest = kind
                                    },
                                    onPhoto = { stashed ->
                                        clearWorkspaceSelection()
                                        backgroundRemovalError = null
                                        viewModel.resetStickerBackgroundRemovalState()
                                        stickerSubTabIndex = 0
                                        viewModel.importStashedPhotoSticker(postcardId, stashed) { originalUri, cutoutUri, silhouette ->
                                            startStashedPhotoStickerAim(originalUri, cutoutUri, silhouette, stashed)
                                        }
                                    },
                                    onText = { item ->
                                        clearWorkspaceSelection()
                                        stickerSubTabIndex = 1
                                        startWorkspaceTextSticker(item.copy(id = UUID.randomUUID().toString()))
                                    },
                                    onLabel = { item ->
                                        clearWorkspaceSelection()
                                        stickerSubTabIndex = 2
                                        startWorkspaceLabelSticker(item.copy(id = UUID.randomUUID().toString()))
                                    },
                                    onRemoveText = viewModel::removeStashedTextSticker,
                                    onRemoveLabel = viewModel::removeStashedLabelSticker,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                }
                            }
                        }

                        4 -> {
                            TapeTabContent(
                                viewModel = viewModel,
                                postcardId = postcardId,
                                photoMaskingTapes = photoMaskingTapes,
                                selectedMaskingTapeId = selectedMaskingTapeId,
                                workspace = tapeWorkspace,
                                placeSession = maskingTapePlaceSession,
                                active = customizationPagerState.currentPage == MASKING_TAPE_TAB_PAGE_INDEX && !isBackFace,
                                postcardSize = { postcardPreviewSize },
                                density = stickerPlaceDensity,
                                enabled = controlsEnabled,
                                onStartAim = ::startMaskingTapeAim,
                                onDiscardAimDraft = ::discardMaskingTapeAimDraft,
                                onTapeRemoved = { id -> maskingTapeSizes -= id }
                            )
                        }

                        5 -> {
                            SealTabContent(
                                viewModel = viewModel,
                                photoSeals = photoSeals,
                                selectedSealId = selectedSealId,
                                sealSizes = sealSizes,
                                stampSession = sealStampSession,
                                stampDragListener = stampDragListener,
                                postcardSize = { postcardPreviewSize },
                                minimumVisibleEdgePx = sealMinVisibleEdgePx,
                                enabled = controlsEnabled,
                                onSealRemoved = { id -> sealSizes -= id }
                            )
                        }

                        6 -> {
                            DoodleTabContent(
                                viewModel = viewModel,
                                doodleStrokes = doodleStrokes,
                                doodleTool = doodleTool,
                                doodleColorArgb = doodleColorArgb,
                                onColorSelected = { doodleColorArgb = it },
                                doodleWidth = doodleWidth,
                                onWidthSelected = { doodleWidth = it },
                                postcardWidthPx = postcardPreviewSize.width,
                                enabled = controlsEnabled
                            )
                        }
                    }
                }

                Spacer(
                    modifier = Modifier.height(14.dp)
                )
                EditorSaveProgress(
                    layoutSaving = layoutUpdateState is LayoutUpdateState.Saving,
                    backgroundSaving = backgroundUpdateState is BackgroundUpdateState.Saving,
                    draftSaveStatus = draftSaveStatus
                )

                Spacer(
                    modifier = Modifier.height(
                        with(LocalDensity.current) { editorDockHeightPx.toDp() }
                    )
                )
            }
            }
        }

        Column(
            modifier = Modifier.onGloballyPositioned { editorTopHeightPx = it.size.height }
        ) {
            EditorTopActionBar(
                enabled = controlsEnabled,
                isBackFace = isBackFace,
                isFlipAnimating = isFlipAnimating,
                sharePreparing = shareState is ShareState.Preparing,
                exporting = exportState is ExportState.Exporting,
                hasBookmark = hasBookmark,
                canOpenBookmark = postcard != null,
                menuExpanded = moreMenuExpanded,
                onMenuExpandedChange = { moreMenuExpanded = it },
                onBack = navigateBackAfterPendingStyleSaves,
                onFlip = triggerFlip,
                onSave = { viewModel.saveEditsAndClearDraft(postcardId) },
                onShare = {
                    postcard?.let { pc ->
                        if (isBackFace) {
                            backFocusManager.clearFocus()
                            backExportRequest = pc to true
                            return@let
                        }
                        if (postcardPreviewSize == IntSize.Zero) {
                            Toast.makeText(
                                context,
                                "엽서를 준비하는 중이야. 잠시 후 다시 시도해줘.",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@let
                        }

                        viewModel.sharePostcard(
                            createCurrentFrontOverlaysForExport(pc.capturedAt)
                        )
                    }
                },
                onExport = {
                    postcard?.let { pc ->
                        if (isBackFace) {
                            backFocusManager.clearFocus()
                            backExportRequest = pc to false
                            return@let
                        }
                        if (postcardPreviewSize == IntSize.Zero) {
                            Toast.makeText(
                                context,
                                "엽서를 준비하는 중이야. 잠시 후 다시 시도해줘.",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@let
                        }

                        viewModel.exportPostcardToGallery(
                            createCurrentFrontOverlaysForExport(pc.capturedAt)
                        )
                    }
                },
                onOpenBookmark = { bookmarkViewModel.session.open(postcardId) },
                onSendToFuture = { showFutureMailDatePicker = true },
                onDelete = { showDeleteDialog = true }
            )

            HorizontalDivider(color = SurfaceGray, thickness = 1.dp)
            if (postcard != null) {
                EditorTopTabBar(
                    selectedPage = customizationPagerState.currentPage,
                    labels = customizationPageLabels,
                    enabled = controlsEnabled,
                    onTabSelected = { pageIndex ->
                        customizationPagerScope.launch {
                            customizationPagerState.animateScrollToPage(pageIndex)
                        }
                    }
                )
            }
        }
    }

    LaunchedEffect(bookmarkViewModel) {
        bookmarkViewModel.session.messages.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    bookmarkStudio?.let { studio ->
        postcard?.let { pc ->
            MemoryBookmarkStudio(
                session = bookmarkViewModel.session,
                state = studio,
                imagePath = pc.imagePath
            )
        }
    }

    backExportRequest?.let { (snapshot, sharing) ->
        PostcardBackExportCapture(snapshot) { result ->
            result.fold(
                onSuccess = { viewModel.exportBackPostcard(snapshot.id, it, sharing) },
                onFailure = {
                    Toast.makeText(context, "뒷면 이미지를 준비하지 못했어. 다시 시도해줘.", Toast.LENGTH_SHORT).show()
                }
            )
            backExportRequest = null
        }
    }
    if (showHandDrawnPatternDialog) {
        postcard?.let { pc ->
            HandDrawnPatternDialog(
                draft = handDrawnDraft,
                backgroundColorArgb = pc.backgroundColorArgb,
                density = pc.backgroundPatternDensity,
                applying = handDrawnApplying,
                onDraftChange = viewModel::updateHandDrawnDraft,
                onApplyOnce = { motif -> viewModel.applyHandDrawnPattern(motif, keep = false) },
                onApplyAndKeep = { motif -> viewModel.applyHandDrawnPattern(motif, keep = true) },
                onDismiss = { showHandDrawnPatternDialog = false }
            )
        }
    }

    pendingRemoveStashedHash?.let { hash ->
        RemoveStashedPatternDialog(
            onConfirm = {
                viewModel.removeStashedHandDrawnPattern(hash)
                pendingRemoveStashedHash = null
            },
            onDismiss = { pendingRemoveStashedHash = null }
        )
    }

    LaunchedEffect(messageSaveState) {
        if (messageSaveState is MessageSaveState.Success) {
            letterWriteOpen = false
            viewModel.resetMessageSaveState()
        }
    }

    if (letterWriteOpen) {
        postcard?.let { pc ->
            LetterWriteDialog(
                savedMessage = pc.message,
                savedScale = pc.messageTextScale,
                messageFont = pc.messageFont,
                layoutStyle = pc.layoutStyle,
                saveState = messageSaveState,
                onSave = viewModel::saveMessage,
                onClose = {
                    letterWriteOpen = false
                    viewModel.resetMessageSaveState()
                }
            )
        }
    }

    if (showDeleteDialog) {
        DeletePostcardDialog(
            onConfirm = {
                viewModel.deletePostcard()
                showDeleteDialog = false
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showFutureMailDatePicker) {
        FutureMailDatePickerDialog(
            onDateChosen = { deliverAt ->
                pendingFutureMailDeliverAt = deliverAt
                showFutureMailDatePicker = false
                showFutureMailConfirmDialog = true
            },
            onDismiss = { showFutureMailDatePicker = false }
        )
    }

    if (showFutureMailConfirmDialog) {
        val deliverAt = pendingFutureMailDeliverAt

        if (deliverAt != null) {
            FutureMailConfirmDialog(
                deliverAt = deliverAt,
                onConfirm = {
                    viewModel.sendToFuture(deliverAt)
                    showFutureMailConfirmDialog = false
                    pendingFutureMailDeliverAt = null
                },
                onDismiss = { showFutureMailConfirmDialog = false }
            )
        }
    }

        EditorSaveResultDialogs(
            exportState = exportState,
            backgroundUpdateState = backgroundUpdateState,
            layoutUpdateState = layoutUpdateState,
            onResetExport = { viewModel.resetExportState() },
            onResetBackground = { viewModel.resetBackgroundUpdateState() },
            onResetLayout = { viewModel.resetLayoutUpdateState() }
        )

        if (postcard != null) {
            EditorBottomDock(
                paperTile = editorPaperTile,
                currentPage = customizationPagerState.currentPage,
                enabled = controlsEnabled,
                tapeWorkspace = tapeWorkspace,
                tapePlaceSession = maskingTapePlaceSession,
                doodleTool = doodleTool,
                doodleColorArgb = doodleColorArgb,
                onDoodleToolChange = { doodleTool = it },
                onHeightChanged = { editorDockHeightPx = it }
            )
        }

        EditorSnackbars(
            hostState = detailSnackbarHostState,
            stashHostState = stickerStashSnackbarHostState,
            topHeightPx = editorTopHeightPx,
            dockHeightPx = editorDockHeightPx
        )

        TapePullOverlay(tapeWorkspace,detailRootPositionInRoot,Modifier.navigationBarsPadding())
        BackHandler(enabled=tapeWorkspace.pull!=null) {tapeWorkspace.invalidate()}
        val postcardOrigin = { postcardPositionInRoot - detailRootPositionInRoot }
        SealStampHand(
            session = sealStampSession,
            postcardOrigin = postcardOrigin,
            sealBaseSize = SEAL_BASE_SIZE,
            baseSealPx = baseSealPx,
            onContact = { newSeal ->
                if (latestPhotoSeals.size < MAX_SEAL_COUNT) {
                    vibrateSealStampContact(context)
                    viewModel.recordSealSnapshotForUndo()
                    viewModel.setPhotoSeals(latestPhotoSeals + newSeal)
                }
            },
            onFinished = { stampedId ->
                if (latestPhotoSeals.any { it.id == stampedId }) {
                    viewModel.setSelectedSealId(stampedId)
                }
            }
        )
        PhotoStickerAttachHand(
            session = photoStickerPlaceSession,
            postcardOrigin = postcardOrigin,
            baseStickerPx = baseStickerPx,
            postcardSize = { postcardPreviewSize },
            onSweepReadyChange = { isPhotoStickerSweepReady = it },
            onAttached = { placed, aimSilhouette ->
                val newSticker = pendingStashedStickerShape?.applyTo(placed) ?: placed
                if (newSticker.isBackgroundRemoved && aimSilhouette != null) {
                    viewModel.rememberStickerCutoutSilhouette(
                        newSticker.displayedUri,
                        aimSilhouette
                    )
                }
                vibratePhotoStickerContact(context)
                viewModel.addPlacedPhotoSticker(newSticker)
            }
        )
        TextStickerAttachHand(
            session = textStickerPlaceSession,
            postcardOrigin = postcardOrigin,
            textSize = { textStickerAimSize },
            onContact = { newText ->
                vibratePhotoStickerContact(context)
                viewModel.recordTextStickerSnapshotForUndo()
                viewModel.setTextStickers(viewModel.textStickers.value + newText)
                viewModel.setSelectedTextStickerId(newText.id)
            }
        )
        LabelStickerAttachHand(
            session = labelStickerPlaceSession,
            postcardOrigin = postcardOrigin,
            onContact = { newLabel ->
                vibratePhotoStickerContact(context)
                viewModel.recordLabelStickerSnapshotForUndo()
                viewModel.setLabelStickers(viewModel.labelStickers.value + newLabel)
                viewModel.setSelectedLabelStickerId(newLabel.id)
            }
        )
        MaskingTapeAttachHand(
            session = maskingTapePlaceSession,
            postcardOrigin = postcardOrigin,
            density = stickerPlaceDensity,
            onContact = { newTape ->
                vibratePhotoStickerContact(context)
                viewModel.addPlacedMaskingTape(newTape)
            }
        )
    }

    if (showPlacedStickerPicker) {
        PlacedStickerPicker(
            photos = photoStickers, texts = textStickers, labels = labelStickers,
            onDismiss = { showPlacedStickerPicker = false },
            onChoose = { kind, id ->
                focusedPlacedStickerId = id
                stickerSubTabIndex = kind
                when (kind) {
                    0 -> viewModel.setSelectedStickerId(id)
                    1 -> viewModel.setSelectedTextStickerId(id)
                    2 -> viewModel.setSelectedLabelStickerId(id)
                }
                showPlacedStickerPicker = false
            }
        )
    }

    (shareState as? ShareState.Ready)?.let { ready ->
        PostcardShareSheet(
            file = ready.file,
            onFinished = { viewModel.resetShareState() }
        )
    }
}

/** 종이 타일 한 장이 화면에 보이는 크기. 갤러리(GALLERY_PAPER_TILE_SIZE)와 같은 섬유 크기로 둔다. */
private val EDITOR_PAPER_TILE_SIZE = 360.dp

/**
 * 94일차: 엽서 꾸미기 화면의 앱 배경(엽서 바깥)에 까는 종이. 갤러리
 * GalleryPaperBackground와 같은 타일·같은 문법 — 같은 밑색을 먼저 칠하고
 * 타일을 가로·세로 같은 배율로만 줄여 반복한다. 엽서 캔버스와 저장·공유
 * 이미지에는 들어가지 않는다.
 *
 * 102일차: 하단 편집 메뉴 바닥에도 같은 종이를 깐다. [patternOrigin]은 이 영역이 화면
 * 종이 기준점에서 떨어진 거리로, 그만큼 무늬를 거꾸로 옮겨 두 영역의 섬유가 이어지게 한다.
 * 그리기 단계에서만 읽으므로 위치가 바뀌어도 다시 그리기만 한다.
 */
internal fun Modifier.editorPaperBackground(
    tile: ImageBitmap,
    patternOrigin: () -> Offset = { Offset.Zero }
): Modifier =
    drawWithCache {
        val shader = ImageShader(tile, TileMode.Repeated, TileMode.Repeated)
        val scale = EDITOR_PAPER_TILE_SIZE.toPx() / tile.width
        val matrix = android.graphics.Matrix()
        val brush = ShaderBrush(shader)

        onDrawBehind {
            val origin = patternOrigin()
            matrix.setScale(scale, scale)
            matrix.postTranslate(-origin.x, -origin.y)
            shader.setLocalMatrix(matrix)
            drawRect(ScreenBackgroundGray)
            drawRect(brush)
        }
    }
