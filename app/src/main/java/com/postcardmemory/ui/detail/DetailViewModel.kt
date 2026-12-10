package com.postcardmemory.ui.detail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.di.ExitSaveScope
import com.postcardmemory.ui.components.BACK_MESSAGE_MAX_LENGTH
import com.postcardmemory.ui.components.BACK_POSTSCRIPT_MAX_LENGTH
import com.postcardmemory.ui.components.withBackMessage
import com.postcardmemory.ui.components.writingOffsetMinutes
import com.postcardmemory.ui.components.BACK_RECIPIENT_MODIFIER_MAX_LENGTH
import com.postcardmemory.utils.HandDrawnPatternCodec
import com.postcardmemory.utils.HandDrawnPatternMotif
import com.postcardmemory.utils.HandDrawnPatternReadResult
import com.postcardmemory.utils.HandDrawnPatternStashResult
import com.postcardmemory.utils.HandDrawnPatternStashSnapshot
import com.postcardmemory.utils.HandDrawnPatternStashStorage
import com.postcardmemory.utils.HandDrawnPatternStorage
import com.postcardmemory.utils.ResolvedHandDrawnPattern
import com.postcardmemory.utils.ConfirmedEditTransaction
import com.postcardmemory.utils.ConfirmedStickerBackgroundCleanup
import com.postcardmemory.utils.DecorationStateFile
import com.postcardmemory.utils.DoodleStroke
import com.postcardmemory.utils.MaskingTapePhotoStorage
import com.postcardmemory.utils.PhotoColorExtractor
import com.postcardmemory.utils.PhotoStickerImageStorage
import com.postcardmemory.utils.PostcardAssetDirectory
import com.postcardmemory.utils.PostcardDeletionManager
import com.postcardmemory.utils.PostcardDraftStorage
import com.postcardmemory.utils.PostcardImageExporter
import com.postcardmemory.utils.PhotoStickerStashSource
import com.postcardmemory.utils.StashedPhotoSticker
import com.postcardmemory.utils.StickerStashResult
import com.postcardmemory.utils.StickerStashStorage
import com.postcardmemory.utils.deserializeDoodleStroke
import com.postcardmemory.utils.imageFileExtensionForMimeType
import com.postcardmemory.utils.isDecodableStashImage
import com.postcardmemory.utils.isInsideDirectory
import com.postcardmemory.utils.serialize as serializeDoodleStroke
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "DetailViewModel"
internal const val SEAL_HISTORY_LIMIT = 50
internal const val STICKER_HISTORY_LIMIT = 30
internal const val DOODLE_HISTORY_LIMIT = 50
internal const val TEXT_STICKER_HISTORY_LIMIT = 50
internal const val MASKING_TAPE_HISTORY_LIMIT = 50
internal const val LABEL_STICKER_HISTORY_LIMIT = 50
private const val PHOTO_TRANSFORM_HISTORY_LIMIT = 50
private const val DRAFT_AUTOSAVE_DEBOUNCE_MS = 900L
private const val PENDING_STYLE_SAVE_TIMEOUT_MS = 2_000L

sealed interface DraftSaveStatus {

    data object Idle : DraftSaveStatus

    data object PendingChanges : DraftSaveStatus

    data object Saving : DraftSaveStatus

    data object Saved : DraftSaveStatus

    data object Failed : DraftSaveStatus
}

/** 완료 버튼(확정 저장)의 상태. 꾸미기 여섯 종의 확정 저장 결과를 이 상태로만 판단한다. */
sealed interface ConfirmSaveState {

    data object Idle : ConfirmSaveState

    data object Saving : ConfirmSaveState

    data object Saved : ConfirmSaveState

    data object Failed : ConfirmSaveState
}

/**
 * 꾸미기 여섯 종(스티커·도장·낙서·텍스트·마스킹테이프·라벨) 저장이 모두 성공했을 때만
 * 확정 저장 전체를 성공으로 본다. 기본값을 두지 않는다 — 기본값 `true`가 있으면 저장
 * 결과 하나를 넘기는 것을 잊어도 컴파일되고, 그 종류의 저장 실패가 전체 성공으로
 * 처리돼 초안이 지워질 수 있다. 꾸미기 종류를 추가하면 여기에 인자를 추가해 모든
 * 호출부가 그 결과를 명시적으로 넘기게 한다.
 */
internal fun shouldConfirmSaveSucceed(
    stickersSaved: Boolean,
    sealsSaved: Boolean,
    doodlesSaved: Boolean,
    textStickersSaved: Boolean,
    maskingTapesSaved: Boolean,
    labelStickersSaved: Boolean
): Boolean =
    stickersSaved &&
            sealsSaved &&
            doodlesSaved &&
            textStickersSaved &&
            maskingTapesSaved &&
            labelStickersSaved

/**
 * 120일차: 사진 스티커 파일(누끼·원본) 하나를 아직 누가 쓰는지 판정한다. 지금 화면과
 * undo/redo뿐 아니라 마지막 완료 저장 상태(확정 기준선)도 본다 — 확정 상태 파일은 다음 완료
 * 저장이 성공하기 전까지 그 파일을 가리키므로, 화면에서 지우고 undo 기록(상한 30)에서 밀려났다는
 * 이유로 지우면 "원래대로"나 초안 폐기 뒤 확정 스티커의 누끼·원본이 사라진다. 완료 저장이
 * 성공하면 기준선이 새 상태로 옮겨 가므로 그때부터 정리된다.
 *
 * Uri 없이 순수 JUnit에서 검증하려고 스티커 타입과 파일 위치 추출을 인자로 받는다.
 */
internal fun <S, U> isStickerFileReferenced(
    uri: U,
    currentStickers: List<S>,
    confirmedBaseline: List<S>,
    historyStickers: List<S>,
    fileUrisOf: (S) -> List<U?>
): Boolean =
    sequenceOf(currentStickers, confirmedBaseline, historyStickers)
        .flatMap { it.asSequence() }
        .any { sticker -> uri in fileUrisOf(sticker) }

/** 이미 확정 저장이 진행 중이면 완료 버튼 연타로 새 저장을 또 시작하지 않는다. */
internal fun canStartConfirmSave(
    currentState: ConfirmSaveState
): Boolean = currentState !is ConfirmSaveState.Saving

/** 실제로 읽을 수 있는 파일인지(존재+읽기가능+빈 파일 아님) 확인하는 순수 판정. */
internal fun isReadableNonEmptyFile(file: File): Boolean =
    file.exists() && file.canRead() && file.length() > 0L

/**
 * 초안 복원 시 배경제거 상태를 유지할지 판정한다. isBackgroundRemoved=true인데
 * removedBgUri를 실제로 열 수 없다면(파일 유실) 배경제거 상태를 지워야
 * displayedUri/removedBgUri/isBackgroundRemoved가 서로 모순되지 않는다.
 */
internal fun shouldClearBackgroundRemoval(
    isBackgroundRemoved: Boolean,
    removedBgUsable: Boolean
): Boolean = isBackgroundRemoved && !removedBgUsable

sealed interface ExportState {

    data object Idle : ExportState

    data object Exporting : ExportState

    data class Success(
        val uri: Uri
    ) : ExportState

    data class Error(
        val message: String
    ) : ExportState
}

sealed interface ShareState {

    data object Idle : ShareState

    data object Preparing : ShareState

    data class Ready(
        val file: File
    ) : ShareState

    data class Error(
        val message: String
    ) : ShareState
}

/** 상세 화면 엽서 삭제(3일차 공통 삭제 정책) 상태. */
sealed interface PostcardDeleteState {

    data object Idle : PostcardDeleteState

    data object Deleting : PostcardDeleteState

    data object Deleted : PostcardDeleteState

    data class Error(
        val message: String
    ) : PostcardDeleteState
}

/** "미래의 나에게 보내기" 발송 상태. */
sealed interface FutureMailSendState {

    data object Idle : FutureMailSendState

    data object Sending : FutureMailSendState

    data object Sent : FutureMailSendState

    data class Error(
        val message: String
    ) : FutureMailSendState
}

sealed interface BackgroundUpdateState {

    data object Idle : BackgroundUpdateState

    data object Saving : BackgroundUpdateState

    data object Success : BackgroundUpdateState

    data class Error(
        val message: String
    ) : BackgroundUpdateState
}

sealed interface LayoutUpdateState {

    data object Idle : LayoutUpdateState

    data object Saving : LayoutUpdateState

    data object Success : LayoutUpdateState

    data class Error(
        val message: String
    ) : LayoutUpdateState
}

sealed interface StickerBackgroundRemovalState {

    data object Idle : StickerBackgroundRemovalState

    data class Removing(
        val stickerId: String,
        val sourceUri: Uri
    ) : StickerBackgroundRemovalState

    data class Success(
        val stickerId: String,
        val sourceUri: Uri,
        val resultUri: Uri
    ) : StickerBackgroundRemovalState

    data class Error(
        val stickerId: String,
        val message: String
    ) : StickerBackgroundRemovalState
}

sealed interface PhotoColorExtractionState {

    data object Idle : PhotoColorExtractionState

    data object Extracting : PhotoColorExtractionState

    data class Success(
        val colors: List<PhotoColorExtractor.ExtractedColor>
    ) : PhotoColorExtractionState

    data class Error(
        val message: String
    ) : PhotoColorExtractionState
}

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val repository: PostcardRepository,
    private val deletionManager: PostcardDeletionManager,
    @param:ApplicationContext private val context: Context,
    /**
     * 화면 이탈 직전의 마지막 초안 저장 전용 scope. viewModelScope는
     * navigation 직후 ViewModelStore.clear()로 취소되므로, 상한 시간을
     * 넘긴 저장이 여기서 끝까지 진행될 수 있도록 ViewModel보다 오래 사는
     * scope를 주입받는다([ExitSaveScope] 참고).
     */
    @param:ExitSaveScope private val exitSaveScope: CoroutineScope
) : ViewModel() {

    private val _postcard =
        MutableStateFlow<Postcard?>(null)

    val postcard: StateFlow<Postcard?> =
        _postcard

    private val _deleteState =
        MutableStateFlow<PostcardDeleteState>(PostcardDeleteState.Idle)

    val deleteState: StateFlow<PostcardDeleteState> =
        _deleteState

    /** 실패 Toast 등을 보여준 뒤 다시 삭제를 시도할 수 있도록 Idle로 되돌린다. */
    fun acknowledgeDeleteError() {
        if (_deleteState.value is PostcardDeleteState.Error) {
            _deleteState.value = PostcardDeleteState.Idle
        }
    }

    private val _futureMailSendState =
        MutableStateFlow<FutureMailSendState>(FutureMailSendState.Idle)

    val futureMailSendState: StateFlow<FutureMailSendState> =
        _futureMailSendState

    fun acknowledgeFutureMailSendError() {
        if (_futureMailSendState.value is FutureMailSendState.Error) {
            _futureMailSendState.value = FutureMailSendState.Idle
        }
    }

    private val _exportState =
        MutableStateFlow<ExportState>(
            ExportState.Idle
        )

    val exportState: StateFlow<ExportState> =
        _exportState

    private val _shareState =
        MutableStateFlow<ShareState>(
            ShareState.Idle
        )

    val shareState: StateFlow<ShareState> =
        _shareState

    private val _backgroundUpdateState =
        MutableStateFlow<BackgroundUpdateState>(
            BackgroundUpdateState.Idle
        )

    val backgroundUpdateState:
            StateFlow<BackgroundUpdateState> =
        _backgroundUpdateState

    private val _layoutUpdateState =
        MutableStateFlow<LayoutUpdateState>(
            LayoutUpdateState.Idle
        )

    val layoutUpdateState:
            StateFlow<LayoutUpdateState> =
        _layoutUpdateState

    private val _stickerBackgroundRemovalState =
        MutableStateFlow<StickerBackgroundRemovalState>(
            StickerBackgroundRemovalState.Idle
        )

    val stickerBackgroundRemovalState:
            StateFlow<StickerBackgroundRemovalState> =
        _stickerBackgroundRemovalState

    // 누끼 스티커 그림(uri)별 불투명 표본점. 스티커를 끌거나 키울 때 "보이는 부분만
    // 엽서 안" 경계를 계산하는 화면 전용 값이라 저장하지 않는다. 읽기 실패는 빈 목록.
    private val _stickerCutoutSilhouettes =
        MutableStateFlow<Map<Uri, List<Offset>>>(emptyMap())

    val stickerCutoutSilhouettes: StateFlow<Map<Uri, List<Offset>>> =
        _stickerCutoutSilhouettes

    private val stickerCutoutSilhouetteLoads = mutableSetOf<Uri>()

    private val _photoColorExtractionState =
        MutableStateFlow<PhotoColorExtractionState>(
            PhotoColorExtractionState.Idle
        )

    val photoColorExtractionState:
            StateFlow<PhotoColorExtractionState> =
        _photoColorExtractionState

    private val _textScaleSaveErrors =
        Channel<String>(Channel.BUFFERED)

    val textScaleSaveErrors: Flow<String> =
        _textScaleSaveErrors.receiveAsFlow()

    // 110일차: 스티커 통 담기·꺼내기 결과. 엽서를 가리지 않게 화면이 하단 메뉴 위에 따로 띄운다.
    private val _stickerStashMessages =
        Channel<String>(Channel.BUFFERED)

    val stickerStashMessages: Flow<String> =
        _stickerStashMessages.receiveAsFlow()

    private var messageTextScaleSaveJob: Job? = null


    private var stampPhotoScaleSaveJob: Job? = null

    private var polaroidPhotoScaleSaveJob: Job? = null

    private var photoEdgeBlurSaveJob: Job? = null

    private var stampPhotoOffsetSaveJob: Job? = null

    private var polaroidPhotoOffsetSaveJob: Job? = null

    private var tapedFilmPhotoOffsetSaveJob: Job? = null

    private var stampPhotoZoomSaveJob: Job? = null

    private var polaroidPhotoZoomSaveJob: Job? = null

    private var tapedFilmPhotoZoomSaveJob: Job? = null

    // 156일차: 배경 세 값(색·무늬·세기)을 함께 쓰는 유일한 배경 저장 Job(launchBackgroundSave).
    private var backgroundColorSaveJob: Job? = null
    private val backgroundHistory = BackgroundEditHistory()
    private var backgroundColorDialogSession: BackgroundColorDialogSession? = null
    private class BackgroundColorDialogSession(var recorded: Boolean = false)
    private var backgroundSaveGeneration = 0L
    /**
     * Room에 실제로 있다고 확인된 배경 값과 그 엽서 id. 불러올 때와 값 하나를 쓸 때마다 갱신한다(저장 실패 복원 기준).
     * 157일차: 엽서 id를 함께 둬서, 엽서를 바꾼 뒤 끝난 이전 엽서의 저장이 새 엽서의 기준값을 덮지 못하게 한다.
     */
    private class PersistedBackground(val postcardId: Long, val state: BackgroundState)
    private val persistedBackgroundLock = Any()
    @Volatile
    private var persistedBackground: PersistedBackground? = null
    private val _backgroundPreview = MutableStateFlow<BackgroundPreview?>(null)
    internal val backgroundPreview: StateFlow<BackgroundPreview?> = _backgroundPreview
    // 157일차 I: 나만의 손그림 무늬.
    // 작성 중 그림 — 같은 엽서를 편집하는 동안만 기억한다(창을 닫아도 유지, 엽서 이동·화면 종료 때 폐기).
    // Room·편집 파일·배경 되돌리기 기록·내보내기와 무관한 화면 상태다.
    private val _handDrawnDraft = MutableStateFlow<HandDrawnPatternMotif?>(null)
    internal val handDrawnDraft: StateFlow<HandDrawnPatternMotif?> = _handDrawnDraft
    // 해시 → 무늬 내용. 현재 엽서·되돌리기 기록·보관함이 가리키는 무늬를 화면이 그릴 때 쓴다.
    private val _handDrawnPatterns = MutableStateFlow<Map<String, ResolvedHandDrawnPattern>>(emptyMap())
    internal val handDrawnPatterns: StateFlow<Map<String, ResolvedHandDrawnPattern>> = _handDrawnPatterns
    private val _handDrawnStash = MutableStateFlow(HandDrawnPatternStashSnapshot(emptyList(), true))
    internal val handDrawnStash: StateFlow<HandDrawnPatternStashSnapshot> = _handDrawnStash
    private val _handDrawnNotice = MutableStateFlow<HandDrawnPatternNotice?>(null)
    internal val handDrawnNotice: StateFlow<HandDrawnPatternNotice?> = _handDrawnNotice
    private val _handDrawnApplying = MutableStateFlow(false)
    internal val handDrawnApplying: StateFlow<Boolean> = _handDrawnApplying
    /** 엽서 적용이 성공할 때마다 1씩 오른다. 화면은 이 값으로 그리기 창을 닫는다. */
    private val _handDrawnAppliedCount = MutableStateFlow(0)
    internal val handDrawnAppliedCount: StateFlow<Int> = _handDrawnAppliedCount
    private var handDrawnLoadGeneration = 0
    private val _canUndoBackground = MutableStateFlow(false)
    val canUndoBackground: StateFlow<Boolean> = _canUndoBackground
    private val _canRedoBackground = MutableStateFlow(false)
    val canRedoBackground: StateFlow<Boolean> = _canRedoBackground


    private var layoutStyleSaveJob: Job? = null

    private var messageUpdateJob: Job? = null

    private var backRecipientModifierSaveJob: Job? = null

    private var backMessageSaveJob: Job? = null
    private var backPostscriptSaveJob: Job? = null
    private var backMessageEditVersion = 0L
    private var backPostscriptEditVersion = 0L

    private var confirmSaveJob: Job? = null

    /**
     * 개별 스타일 저장(위 Job들)의 실제 DAO 쓰기 구간을 직렬화한다.
     * 각 저장은 이 Mutex를 획득한 시점에
     * _postcard.value에서 자신이 쓸 값을 다시 읽어서 DAO에 넘기므로(호출
     * 시점에 캡처해둔 값이 아니라), 완료 순서가 뒤바뀌어도 가장 나중에
     * 커밋하는 저장이 항상 그 순간의 실제 화면 상태를 그대로 쓰게 된다 —
     * 서로 다른 개별 저장 중 어느 쪽이 사용자의 시간상 마지막
     * 조작이었는지와 무관하게, "다시 읽기 + 직렬화"만으로 항상 최신 조작이
     * 최종 Room 상태가 된다. Mutex 없이 다시 읽기만 하면 읽기와 커밋 사이의
     * 시간차 때문에 오래된 읽기가 나중에 커밋되며 다시 역전될 수 있어 두
     * 가지를 함께 써야 한다.
     *
     * 새 저장이 이전 Job을 cancel()하지 않는 저장도 재읽기+직렬화만으로
     * 최종 상태에 수렴한다(da80596). backgroundColorSaveJob은 HSV drag에서
     * 유일하게 연속 호출되므로 이전 Job을 취소해 불필요한 Room 쓰기를 줄이고,
     * 나머지 단발성 저장은 이 수렴 보장을 그대로 사용한다.
     */
    private val styleWriteMutex = Mutex()

    // ---- 편집 초안(스티커·도장) 자동저장 ----

    private val _draftSaveStatus =
        MutableStateFlow<DraftSaveStatus>(DraftSaveStatus.Idle)

    val draftSaveStatus: StateFlow<DraftSaveStatus> =
        _draftSaveStatus

    private val _confirmSaveState =
        MutableStateFlow<ConfirmSaveState>(ConfirmSaveState.Idle)

    val confirmSaveState: StateFlow<ConfirmSaveState> =
        _confirmSaveState

    /** 완료 버튼 결과(성공/실패)를 화면이 확인 처리한 뒤 Idle로 되돌린다. */
    fun acknowledgeConfirmSaveResult() {
        _confirmSaveState.value = ConfirmSaveState.Idle
    }

    /** 임시저장 상태가 자동 복원된 순간에만 한 번 발행되는 이벤트(Snackbar 트리거용). */
    @Suppress("SpellCheckingInspection")
    private val _draftAutoRestoredEvents =
        Channel<Unit>(Channel.BUFFERED)

    val draftAutoRestoredEvents: Flow<Unit> =
        _draftAutoRestoredEvents.receiveAsFlow()

    private var currentDraftPostcardId: Long = 0L
    private var draftCreatedAtMillis: Long = 0L
    private val draftRevisionCounter = AtomicLong(0L)
    private var latestPersistedDraftRevision: Long = 0L
    private val draftSaveMutex = Mutex()
    private val draftDeletionGate = DraftDeletionGate(draftSaveMutex)
    private var draftAutosaveJob: Job? = null
    private var postcardDeleteJob: Job? = null

    // 119일차: 꾸미기 내용이 바뀔 때마다 오르는 편집 세대와, 그 세대가 초안 저장·완료
    // 저장으로 디스크에 반영된 마지막 값(hasUnpersistedDraftEdits 참고). 이탈 flush는
    // exitSaveScope(Dispatchers.Default)에서도 돌므로 Atomic으로 둔다.
    private val draftEditGeneration = AtomicLong(0L)
    private val draftPersistedGeneration = AtomicLong(0L)

    // 119일차: 초안 자동저장이 draft_sticker_bgs/로 옮겨 적어 화면이 더 이상 가리키지 않게 된
    // cache/photo_stickers/ 누끼. undo/redo가 아직 가리킬 수 있어 그때는 지우지 않고,
    // 완료 저장 성공 시 정리 후보(stickerCleanupCandidates)로 넘겨 기존 참조 확인을 거쳐 지운다.
    private val promotedStickerCacheSources =
        java.util.concurrent.ConcurrentHashMap.newKeySet<Uri>()

    /** "원래대로"를 눌렀을 때 되돌아갈 확정 저장 상태(임시저장 적용 직전 스냅샷). */
    private var confirmedStickersBaseline: List<PhotoStickerItem> = emptyList()
    private var confirmedSealsBaseline: List<PostcardSealItem> = emptyList()
    private var confirmedDoodlesBaseline: List<DoodleStroke> = emptyList()
    private var confirmedTextStickersBaseline: List<TextStickerItem> = emptyList()
    private var confirmedMaskingTapesBaseline: List<MaskingTapeItem> = emptyList()
    private var confirmedLabelStickersBaseline: List<LabelStickerItem> = emptyList()

    /**
     * 새 postcardId로 상세 화면에 진입할 때 한 번만 호출한다.
     * 확정 스티커·도장 상태를 먼저 로드한 뒤, 저장하지 않은 임시저장이
     * 있으면 그 위에 자동으로 덮어 적용한다. 사용자 확인은 요구하지 않는다.
     *
     * 이미 같은 postcardId로 초기화된 세션이면 아무 것도 하지 않는다 —
     * 화면 회전 등으로 Activity가 재생성돼 LaunchedEffect가 다시 실행돼도
     * (ViewModel 자체는 살아남으므로) 확정 상태를 다시 덮어써 진행 중인
     * 편집을 잃거나 복원 Snackbar가 중복 표시되는 일이 없게 한다.
     */
    @Suppress("SpellCheckingInspection")
    fun loadStickerSealStateAndAutoRestoreDraft(postcardId: Long) {
        if (currentDraftPostcardId == postcardId) {
            return
        }

        currentDraftPostcardId = postcardId
        draftAutosaveJob?.cancel()
        draftRevisionCounter.set(0L)
        latestPersistedDraftRevision = 0L
        draftEditGeneration.set(0L)
        draftPersistedGeneration.set(0L)
        _draftSaveStatus.value = DraftSaveStatus.Idle
        confirmedStickersBaseline = emptyList()
        confirmedSealsBaseline = emptyList()
        confirmedDoodlesBaseline = emptyList()
        confirmedTextStickersBaseline = emptyList()
        confirmedMaskingTapesBaseline = emptyList()
        confirmedLabelStickersBaseline = emptyList()

        clearStickerHistory()
        clearSealHistory()
        clearDoodleHistory()
        clearTextStickerHistory()
        clearMaskingTapeHistory()
        clearLabelStickerHistory()

        viewModelScope.launch(Dispatchers.IO) {
            val confirmedStickers = readConfirmedStickerState(postcardId)
            val confirmedSeals = readConfirmedSealState(postcardId)
            val confirmedDoodles = readConfirmedDoodleState(postcardId)
            val confirmedTextStickers = readConfirmedTextStickerState(postcardId)
            val confirmedMaskingTapes = readConfirmedMaskingTapeState(postcardId)
            val confirmedLabelStickers = readConfirmedLabelStickerState(postcardId)

            // 120일차: 화면에 스티커를 올리기 전에 확정 기준선부터 채운다. 그래야 화면에 보인
            // 확정 스티커를 지울 때 정리 판정(isStickerFileStillReferenced)이 늘 그 확정
            // 상태를 함께 본다.
            confirmedStickersBaseline = confirmedStickers

            withContext(Dispatchers.Main) {
                _photoStickers.value = confirmedStickers
                _selectedStickerId.value = null
                _photoSeals.value = confirmedSeals
                _selectedSealId.value = null
                _doodleStrokes.value = confirmedDoodles
                _textStickers.value = confirmedTextStickers
                _selectedTextStickerId.value = null
                _photoMaskingTapes.value = confirmedMaskingTapes
                _selectedMaskingTapeId.value = null
                _labelStickers.value = confirmedLabelStickers
                _selectedLabelStickerId.value = null
            }

            confirmedSealsBaseline = confirmedSeals
            confirmedDoodlesBaseline = confirmedDoodles
            confirmedTextStickersBaseline = confirmedTextStickers
            confirmedMaskingTapesBaseline = confirmedMaskingTapes
            confirmedLabelStickersBaseline = confirmedLabelStickers

            val existingDraft =
                PostcardDraftStorage.loadDraft(context, postcardId)

            if (existingDraft != null && existingDraft.postcardId == postcardId) {
                draftCreatedAtMillis = existingDraft.createdAtMillis
                draftRevisionCounter.set(existingDraft.revision)
                latestPersistedDraftRevision = existingDraft.revision

                val restoredStickers =
                    validateAndRepairRestoredStickers(existingDraft.stickers)

                withContext(Dispatchers.Main) {
                    _photoStickers.value = restoredStickers
                    _selectedStickerId.value = existingDraft.selectedStickerId
                    _photoSeals.value = existingDraft.seals
                    _selectedSealId.value = existingDraft.selectedSealId
                    _doodleStrokes.value = existingDraft.doodleStrokes
                    _textStickers.value = existingDraft.textStickers
                    _selectedTextStickerId.value = existingDraft.selectedTextStickerId
                    _photoMaskingTapes.value = existingDraft.maskingTapes
                    _selectedMaskingTapeId.value = existingDraft.selectedMaskingTapeId
                    _labelStickers.value = existingDraft.labelStickers
                    _selectedLabelStickerId.value = existingDraft.selectedLabelStickerId
                }

                _draftAutoRestoredEvents.trySend(Unit)
            } else {
                draftCreatedAtMillis = System.currentTimeMillis()
            }
        }
    }

    /**
     * 초안에 기록된 URI가 실제로 열 수 있는 파일/콘텐츠를 가리키는지 검증하고
     * 모순된 상태를 복구한다. 원본(originalUri)까지 열 수 없는 스티커는
     * 복원 목록에서 제외한다(깨진 이미지를 화면에 남기지 않기 위함) — 손상된
     * 스티커 하나 때문에 나머지 스티커의 복원이 실패하지는 않는다.
     */
    private fun validateAndRepairRestoredStickers(
        stickers: List<PhotoStickerItem>
    ): List<PhotoStickerItem> {
        return stickers.mapNotNull { sticker ->
            if (!isUriUsable(sticker.originalUri)) {
                Log.w(
                    TAG,
                    "초안 복원 제외(원본 유실): stickerId=${sticker.id}"
                )
                return@mapNotNull null
            }

            val removedBgUsable =
                sticker.removedBgUri?.let { isUriUsable(it) } ?: false

            if (
                shouldClearBackgroundRemoval(
                    isBackgroundRemoved = sticker.isBackgroundRemoved,
                    removedBgUsable = removedBgUsable
                )
            ) {
                Log.w(
                    TAG,
                    "초안 복원 중 누끼 파일 유실, 원본으로 복구: " +
                            "stickerId=${sticker.id}"
                )
                sticker.copy(
                    displayedUri = sticker.originalUri,
                    removedBgUri = null,
                    isBackgroundRemoved = false
                )
            } else {
                sticker
            }
        }
    }

    private fun isUriUsable(uri: Uri): Boolean {
        if (uri.scheme == "file") {
            val path = uri.path ?: return false
            return isReadableNonEmptyFile(File(path))
        }

        return runCatching {
            context.contentResolver
                .openInputStream(uri)
                ?.use { true }
                ?: false
        }.getOrDefault(false)
    }

    /**
     * Snackbar의 "원래대로"를 눌렀을 때 호출한다. 임시저장을 폐기하고 확정
     * 상태로 되돌리며, 삭제도 revision을 올려 진행 중이던 자동저장이
     * 되살리지 못하게 막는다(saveEditsAndClearDraft와 동일한 보호 방식).
     */
    @Suppress("SpellCheckingInspection")
    fun revertToConfirmedState() {
        val postcardId = currentDraftPostcardId
        if (postcardId <= 0L) {
            return
        }

        draftAutosaveJob?.cancel()
        // 확정 상태로 되돌리고 초안을 지우므로 디스크에 반영되지 않은 편집은 없다.
        draftPersistedGeneration.set(draftEditGeneration.get())

        _photoStickers.value = confirmedStickersBaseline
        _selectedStickerId.value = null
        _photoSeals.value = confirmedSealsBaseline
        _selectedSealId.value = null
        _doodleStrokes.value = confirmedDoodlesBaseline
        _textStickers.value = confirmedTextStickersBaseline
        _selectedTextStickerId.value = null
        _photoMaskingTapes.value = confirmedMaskingTapesBaseline
        _selectedMaskingTapeId.value = null
        _labelStickers.value = confirmedLabelStickersBaseline
        _selectedLabelStickerId.value = null

        clearStickerHistory()
        clearSealHistory()
        clearDoodleHistory()
        clearTextStickerHistory()
        clearMaskingTapeHistory()
        clearLabelStickerHistory()

        viewModelScope.launch(Dispatchers.IO) {
            draftSaveMutex.withLock {
                latestPersistedDraftRevision =
                    draftRevisionCounter.incrementAndGet()
                PostcardDraftStorage.deleteDraft(context, postcardId)
            }

            withContext(Dispatchers.Main) {
                _draftSaveStatus.value = DraftSaveStatus.Idle
            }
        }
    }

    private fun scheduleDraftAutosave() {
        if (currentDraftPostcardId <= 0L) {
            return
        }

        draftEditGeneration.incrementAndGet()
        _draftSaveStatus.value = DraftSaveStatus.PendingChanges

        draftAutosaveJob?.cancel()
        draftAutosaveJob = viewModelScope.launch {
            delay(DRAFT_AUTOSAVE_DEBOUNCE_MS.milliseconds)
            persistDraftNow()
        }
    }

    /**
     * 디바운스를 건너뛰고 즉시 flush한다. 화면 이탈·백그라운드 전환 시 사용한다.
     * 마지막 초안 저장·완료 저장 뒤 편집이 없으면 아무것도 쓰지 않는다(119일차).
     */
    fun flushDraftNow() {
        if (currentDraftPostcardId <= 0L) {
            return
        }

        if (
            !hasUnpersistedDraftEdits(
                editGeneration = draftEditGeneration.get(),
                persistedGeneration = draftPersistedGeneration.get()
            )
        ) {
            return
        }

        draftAutosaveJob?.cancel()
        viewModelScope.launch {
            persistDraftNow()
        }
    }

    /**
     * 초안을 저장하기 전에 배경제거된 스티커의 누끼 파일을 캐시에서
     * draft_sticker_bgs/<postcardId>/로 승격한다. onCleared()가 화면
     * 이탈 시 cacheDir/photo_stickers를 정리하므로, 이 승격이 없으면
     * 완료 버튼을 누르지 않고 나간 초안이 참조하는 누끼 파일이 다음 진입
     * 전에 사라질 수 있다. 승격에 실패한 스티커가 하나라도 있으면 null을
     * 반환해 이번 초안 저장 전체를 실패로 처리하고, 이미 저장된 초안은
     * 손상시키지 않는다.
     */
    private fun promoteDraftStickerBackgrounds(
        postcardId: Long,
        stickers: List<PhotoStickerItem>
    ): List<PhotoStickerItem>? {
        val draftPersistDir =
            PostcardDraftStorage.draftStickerBackgroundDir(context, postcardId)

        if (
            !draftPersistDir.exists() &&
            !draftPersistDir.mkdirs()
        ) {
            return null
        }

        val promoted = mutableListOf<PhotoStickerItem>()
        for (sticker in stickers) {
            val persisted =
                persistStickerBackground(
                    sticker = sticker,
                    // undo/redo 스택이 아직 캐시 경로를 참조 중일 수 있으니
                    // 초안 자동저장에서는 캐시 원본을 지우지 않는다(이 함수는 지우지 않음).
                    persistDir = draftPersistDir
                ) ?: return null
            promoted.add(persisted)
        }
        return promoted
    }

    /**
     * 119일차: 초안 승격으로 화면 상태가 draft_sticker_bgs/ 사본을 가리키게 되면, 그 전의
     * cache/photo_stickers/ 누끼는 화면에서 빠진다. 다만 undo/redo가 아직 가리킬 수 있어
     * 여기서는 기억만 하고, 완료 저장 성공 시 정리 후보로 넘긴다(saveEditsAndClearDraft).
     */
    private fun rememberPromotedStickerCacheSources(
        before: List<PhotoStickerItem>,
        after: List<PhotoStickerItem>
    ) {
        val stickerCacheDir =
            File(context.cacheDir, "photo_stickers").canonicalFile

        before.zip(after).forEach { (previous, promoted) ->
            val source = previous.removedBgUri ?: return@forEach
            if (source == promoted.removedBgUri) return@forEach
            val sourceFile = uriToLocalStickerFile(source) ?: return@forEach
            if (isInsideDirectory(stickerCacheDir, sourceFile.canonicalFile)) {
                promotedStickerCacheSources.add(source)
            }
        }
    }

    private suspend fun persistDraftNow() {
        val postcardId = currentDraftPostcardId
        if (postcardId <= 0L) {
            return
        }

        val candidateRevision = draftRevisionCounter.incrementAndGet()
        val snapshotEditGeneration = draftEditGeneration.get()
        val snapshotStickers = _photoStickers.value
        val snapshotSelectedStickerId = _selectedStickerId.value
        val snapshotSeals = _photoSeals.value
        val snapshotSelectedSealId = _selectedSealId.value
        val snapshotDoodleStrokes = _doodleStrokes.value
        val snapshotTextStickers = _textStickers.value
        val snapshotSelectedTextStickerId = _selectedTextStickerId.value
        val snapshotMaskingTapes = _photoMaskingTapes.value
        val snapshotSelectedMaskingTapeId = _selectedMaskingTapeId.value
        val snapshotLabelStickers = _labelStickers.value
        val snapshotSelectedLabelStickerId = _selectedLabelStickerId.value

        _draftSaveStatus.value = DraftSaveStatus.Saving

        var promotedStickers: List<PhotoStickerItem>? = null

        val success = withContext(Dispatchers.IO) {
            // 124일차: 삭제 중이거나 삭제된 엽서면 폴더도 만들지 않고 건너뛴다. 건너뛴 편집은
            // 세대가 오르지 않아 남아 있으므로, 삭제가 실패하면 deletePostcard가 바로 저장한다.
            draftDeletionGate.writeUnlessClosed(
                postcardId = postcardId,
                whenClosed = true
            ) {
                if (
                    !shouldPersistDraftRevision(
                        candidateRevision = candidateRevision,
                        latestPersistedRevision = latestPersistedDraftRevision
                    )
                ) {
                    return@writeUnlessClosed true
                }

                val promoted =
                    promoteDraftStickerBackgrounds(
                        postcardId = postcardId,
                        stickers = snapshotStickers
                    ) ?: return@writeUnlessClosed false

                val draft = PostcardEditDraft(
                    postcardId = postcardId,
                    createdAtMillis = draftCreatedAtMillis,
                    updatedAtMillis = System.currentTimeMillis(),
                    revision = candidateRevision,
                    stickers = promoted,
                    selectedStickerId = snapshotSelectedStickerId,
                    seals = snapshotSeals,
                    selectedSealId = snapshotSelectedSealId,
                    doodleStrokes = snapshotDoodleStrokes,
                    textStickers = snapshotTextStickers,
                    selectedTextStickerId = snapshotSelectedTextStickerId,
                    maskingTapes = snapshotMaskingTapes,
                    selectedMaskingTapeId = snapshotSelectedMaskingTapeId,
                    labelStickers = snapshotLabelStickers,
                    selectedLabelStickerId = snapshotSelectedLabelStickerId
                )

                val saved =
                    PostcardDraftStorage.saveDraftAtomically(context, draft)

                if (saved) {
                    latestPersistedDraftRevision = candidateRevision
                    promotedStickers = promoted
                }

                saved
            }
        }

        // 승격된 URI를 실제 화면 상태에도 반영한다. 단, 승격이 진행되는 동안
        // 사용자가 스티커를 더 편집했다면(스냅샷과 현재 값이 달라졌다면)
        // 되돌아온 결과가 그 편집을 덮어쓰지 않도록 건너뛴다 — 다음 자동저장
        // 사이클이 최신 상태로 다시 승격을 시도한다.
        val promoted = promotedStickers
        if (promoted != null) {
            // 실제로 초안 파일을 쓴 경우에만(오래된 revision이라 건너뛴 경우 제외) 이 스냅샷의
            // 편집 세대를 디스크에 반영된 것으로 본다.
            draftPersistedGeneration.accumulateAndGet(snapshotEditGeneration, ::maxOf)
        }
        if (
            success &&
            promoted != null &&
            _photoStickers.value == snapshotStickers
        ) {
            _photoStickers.value = promoted
            rememberPromotedStickerCacheSources(
                before = snapshotStickers,
                after = promoted
            )
        }

        _draftSaveStatus.value =
            if (success) DraftSaveStatus.Saved else DraftSaveStatus.Failed
    }

    /**
     * 확정 저장(완료 버튼)이 꾸미기 여섯 종 모두 실제로 성공한 뒤에만 초안을
     * 지운다. 하나라도 실패하면 초안을 유지해 사용자가 다시 시도할 수 있게
     * 한다. 121일차부터 여섯 종과 확정 누끼는 모두 준비된 뒤에만 한 번에 교체되므로,
     * 준비 단계 실패는 기존 확정 파일을 하나도 바꾸지 않는다. 이미 저장이 진행
     * 중이면 새 요청은 무시해 완료 버튼 연타로 같은 파일에 저장이 중복 실행되는
     * 것을 막는다.
     *
     * 초안 삭제 자체의 실패(드문 파일시스템 오류)는 정리 실패로만 취급하고
     * 전체 결과는 성공으로 본다 — 이 시점엔 여섯 종의 확정 상태가 이미
     * 안전하게 저장됐고, deleteDraft는 예외를 던지지 않으므로 재시도 시
     * 자동저장이 다음 임시저장에서 초안 파일을 다시 갱신해 자연히 해소된다.
     */
    fun saveEditsAndClearDraft(postcardId: Long) {
        if (!canStartConfirmSave(_confirmSaveState.value)) {
            return
        }

        draftAutosaveJob?.cancel()
        _confirmSaveState.value = ConfirmSaveState.Saving
        val confirmEditGeneration = draftEditGeneration.get()

        confirmSaveJob = viewModelScope.launch(Dispatchers.IO) {
            // 119일차: 이번 저장 직전의 확정 스티커 id. 저장 뒤 목록에서 빠진 id의 확정 누끼만
            // 정리 대상이 된다(이 세션 이전부터 남아 있던 잔여 파일은 건드리지 않는다).
            val previouslyConfirmedStickerIds =
                ConfirmedStickerBackgroundCleanup.readStickerIds(
                    DecorationStateFile.PHOTO_STICKER.file(context.filesDir, postcardId)
                )
            // 121일차: 여섯 종과 확정 누끼를 먼저 모두 임시 파일로 준비하고(확정 파일은 그대로),
            // 전부 준비된 뒤에만 한 번에 교체한다. 준비가 하나라도 실패하면 임시 파일만 버려
            // 기존 확정본이 일부만 새 내용으로 바뀌는 일이 없다(ConfirmedEditTransaction 참고).
            val transaction = ConfirmedEditTransaction()
            var stagedStickers: StagedStickerSave? = null
            val allStaged =
                try {
                    stagedStickers = persistStickerEditState(postcardId, transaction)
                    val stickersSaved = stagedStickers != null
                    val sealsSaved =
                        stickersSaved && persistSealEditState(postcardId, transaction)
                    val doodlesSaved =
                        sealsSaved && persistDoodleEditState(postcardId, transaction)
                    val textStickersSaved =
                        doodlesSaved && persistTextStickerEditState(postcardId, transaction)
                    val maskingTapesSaved =
                        textStickersSaved && persistMaskingTapeEditState(postcardId, transaction)
                    val labelStickersSaved =
                        maskingTapesSaved && persistLabelStickerEditState(postcardId, transaction)
                    shouldConfirmSaveSucceed(
                        stickersSaved = stickersSaved,
                        sealsSaved = sealsSaved,
                        doodlesSaved = doodlesSaved,
                        textStickersSaved = textStickersSaved,
                        maskingTapesSaved = maskingTapesSaved,
                        labelStickersSaved = labelStickersSaved
                    )
                } catch (exception: CancellationException) {
                    transaction.discard()
                    throw exception
                } catch (exception: Exception) {
                    Log.w(TAG, "완료 저장 준비 중 오류: postcardId=$postcardId", exception)
                    false
                }

            val commitResult =
                if (allStaged) {
                    transaction.commit()
                } else {
                    transaction.discard()
                    null
                }
            if (commitResult == ConfirmedEditTransaction.CommitResult.PARTIALLY_COMMITTED) {
                // 드문 교체(rename) 실패. 성공으로 다루지 않아 초안·기준선을 그대로 둔다.
                Log.w(TAG, "완료 저장 교체 일부 실패: postcardId=$postcardId")
            }
            val allSaved =
                commitResult == ConfirmedEditTransaction.CommitResult.COMMITTED

            if (allSaved) {
                // 확정 파일 교체가 끝났으므로 화면이 닫혀 scope가 취소돼도 초안 삭제까지는 끝낸다.
                // 여기서 멈추면 다음 진입 때 확정본보다 오래된 초안이 그 위에 복원될 수 있다.
                withContext(NonCancellable) {
                    draftSaveMutex.withLock {
                        latestPersistedDraftRevision =
                            draftRevisionCounter.incrementAndGet()
                        PostcardDraftStorage.deleteDraft(context, postcardId)
                    }
                }
            }

            withContext(Dispatchers.Main) {
                // 스티커 저장 자체는 성공해도 도장·낙서 저장이 실패하면 전체 결과는
                // Failed이므로, 이 시점(allSaved 확정 후)에야 스티커 undo/redo
                // 이력을 지운다. persistStickerEditState 안에서 자신의 성공만
                // 보고 바로 지우면, 도장·낙서 저장 실패로 사용자가 재시도해야 하는
                // 상황에서 스티커 되돌리기 능력만 먼저 사라지는 비대칭이 생긴다.
                //
                // 여기서 지우는 목록은 초기 로드(loadStickerSealStateAndAutoRestoreDraft)
                // 및 "원래대로"(revertToConfirmedState)와 같은 여섯 개여야 한다 —
                // 하나라도 빠지면 그 요소만 확정 저장 후에도 이전 상태로 undo돼
                // 저장된 결과와 화면이 어긋난다.
                if (allSaved) {
                    // 121일차: 확정 누끼 경로로 바뀐 스티커 목록은 교체가 끝난 지금에야 화면에 반영한다.
                    val committedStickers = stagedStickers?.stickers
                    if (committedStickers != null && committedStickers != _photoStickers.value) {
                        _photoStickers.value = committedStickers
                    }

                    // 119일차: 방금 저장한 상태가 새 확정 상태다. "원래대로"가 이보다 오래된
                    // 상태(그 사이 정리된 누끼를 가리킬 수 있음)로 돌아가지 않게 기준선을 옮긴다.
                    confirmedStickersBaseline = _photoStickers.value
                    confirmedSealsBaseline = _photoSeals.value
                    confirmedDoodlesBaseline = _doodleStrokes.value
                    confirmedTextStickersBaseline = _textStickers.value
                    confirmedMaskingTapesBaseline = _photoMaskingTapes.value
                    confirmedLabelStickersBaseline = _labelStickers.value
                    draftPersistedGeneration.accumulateAndGet(confirmEditGeneration, ::maxOf)

                    // 초안 폴더로 옮겨 적은 캐시 누끼를 정리 후보로 넘긴다. 바로 아래 스티커
                    // 이력 정리의 sweep이 지금 상태·undo/redo 어디에서도 참조하지 않을 때만 지운다.
                    val promotedCacheSources = promotedStickerCacheSources.toList()
                    promotedStickerCacheSources.removeAll(promotedCacheSources.toSet())
                    stickerCleanupCandidates.addAll(promotedCacheSources)
                    // 121일차: 확정 누끼로 복사한 캐시 누끼도 교체 성공 뒤에야 같은 참조 확인을 거쳐
                    // 지운다(예전에는 다른 종류 저장 결과를 보기 전에 바로 지웠다).
                    stickerCleanupCandidates.addAll(
                        stagedStickers?.releasedCacheSources.orEmpty()
                    )

                    clearStickerHistory()
                    clearSealHistory()
                    clearDoodleHistory()
                    clearTextStickerHistory()
                    clearMaskingTapeHistory()
                    clearLabelStickerHistory()
                    _draftSaveStatus.value = DraftSaveStatus.Idle
                }
                _confirmSaveState.value =
                    if (allSaved) {
                        ConfirmSaveState.Saved
                    } else {
                        ConfirmSaveState.Failed
                    }
            }

            // 119일차: 확정 상태 파일 쓰기를 포함한 여섯 종 저장이 모두 성공하고 초안·undo/redo가
            // 비워진 뒤에만, 이번 저장에서 목록에서 빠진 스티커의 확정 누끼를 지운다. 지금 화면
            // 상태·"원래대로" 기준선·undo/redo가 가리키는 id는 남긴다. 이전 확정 목록을 읽지
            // 못했으면 아무것도 지우지 않는다.
            if (allSaved && previouslyConfirmedStickerIds != null) {
                val keepStickerIds =
                    withContext(Dispatchers.Main) {
                        (
                            _photoStickers.value +
                                confirmedStickersBaseline +
                                stickerUndoStack.flatMap { it.stickers } +
                                stickerRedoStack.flatMap { it.stickers }
                            ).map { it.id }.toSet()
                    }
                ConfirmedStickerBackgroundCleanup.deleteDroppedBackgrounds(
                    directory = PostcardAssetDirectory.CONFIRMED_STICKER_BACKGROUNDS
                        .directory(context.filesDir, postcardId),
                    previousStickerIds = previouslyConfirmedStickerIds,
                    keepStickerIds = keepStickerIds
                )
            }
        }
    }

    // ---- 스티커/도장 상태 ----

    private val _photoStickers =
        MutableStateFlow(listOf<PhotoStickerItem>())

    val photoStickers: StateFlow<List<PhotoStickerItem>> =
        _photoStickers

    // 110일차: 스티커 통(엽서와 독립된 보관함)의 사진 스티커 목록. 스티커 통 칸을 열 때 읽는다.
    private val _stashedPhotoStickers =
        MutableStateFlow(listOf<StashedPhotoSticker>())

    internal val stashedPhotoStickers: StateFlow<List<StashedPhotoSticker>> =
        _stashedPhotoStickers

    private val _selectedStickerId =
        MutableStateFlow<String?>(null)

    val selectedStickerId: StateFlow<String?> =
        _selectedStickerId

    fun setPhotoStickers(
        stickers: List<PhotoStickerItem>
    ) {
        _photoStickers.value = stickers
        scheduleDraftAutosave()
    }

    fun setSelectedStickerId(
        id: String?
    ) {
        _selectedStickerId.value = id
    }

    /**
     * 121일차: 완료 저장에서 준비까지 끝난 스티커 목록(확정 누끼 경로로 바뀐 상태)과, 교체가
     * 성공하면 더 이상 화면이 가리키지 않게 될 캐시 누끼. 교체 성공 전에는 화면에도 캐시에도
     * 반영하지 않는다.
     */
    private class StagedStickerSave(
        val stickers: List<PhotoStickerItem>,
        val releasedCacheSources: List<Uri>
    )

    /**
     * 스티커 확정 상태를 [transaction]에 준비한다. 확정 누끼 복사와 상태 파일은 임시 파일로만
     * 쓰고, 기존 확정 파일·StateFlow·undo/redo·캐시 누끼는 건드리지 않는다. 준비에 실패하면
     * null을 반환한다(호출자가 [ConfirmedEditTransaction.discard]).
     */
    private fun persistStickerEditState(
        postcardId: Long,
        transaction: ConfirmedEditTransaction
    ): StagedStickerSave? {
        val stickerCacheDir =
            File(
                context.cacheDir,
                "photo_stickers"
            ).canonicalFile
        val persistDir =
            PostcardAssetDirectory.CONFIRMED_STICKER_BACKGROUNDS
                .directory(context.filesDir, postcardId)
        if (
            !persistDir.exists() &&
            !persistDir.mkdirs()
        ) {
            return null
        }

        val currentStickers = _photoStickers.value
        val updatedStickers = mutableListOf<PhotoStickerItem>()
        for (sticker in currentStickers) {
            val persisted =
                persistStickerBackground(
                    sticker = sticker,
                    persistDir = persistDir,
                    transaction = transaction
                ) ?: return null
            updatedStickers.add(persisted)
        }

        val stateFile =
            DecorationStateFile.PHOTO_STICKER.file(context.filesDir, postcardId)
        val staged =
            transaction.stageText(
                targetFile = stateFile,
                content = updatedStickers.joinToString("\n") {
                    it.serialize()
                }
            )

        if (!staged) {
            return null
        }

        val releasedCacheSources =
            currentStickers.zip(updatedStickers).mapNotNull { (before, after) ->
                val source = before.removedBgUri ?: return@mapNotNull null
                if (source == after.removedBgUri) return@mapNotNull null
                val sourceFile = uriToLocalStickerFile(source) ?: return@mapNotNull null
                source.takeIf { isInsideDirectory(stickerCacheDir, sourceFile.canonicalFile) }
            }

        return StagedStickerSave(
            stickers = updatedStickers,
            releasedCacheSources = releasedCacheSources
        )
    }

    /** 확정 저장된 스티커 상태만 읽어 반환한다(StateFlow는 건드리지 않음). */
    private fun readConfirmedStickerState(
        postcardId: Long
    ): List<PhotoStickerItem> {
        val file =
            DecorationStateFile.PHOTO_STICKER.file(context.filesDir, postcardId)
        if (!file.exists()) return emptyList()

        val persistDir =
            PostcardAssetDirectory.CONFIRMED_STICKER_BACKGROUNDS
                .directory(context.filesDir, postcardId)

        return file.readLines()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val item =
                    deserializePhotoStickerItem(
                        line
                    ) ?: return@mapNotNull null
                restorePersistedStickerBackground(
                    sticker = item,
                    persistDir = persistDir
                )
            }
    }

    private val _photoSeals =
        MutableStateFlow(listOf<PostcardSealItem>())

    val photoSeals: StateFlow<List<PostcardSealItem>> =
        _photoSeals

    private val _selectedSealId =
        MutableStateFlow<String?>(null)

    val selectedSealId: StateFlow<String?> =
        _selectedSealId

    fun setPhotoSeals(
        seals: List<PostcardSealItem>
    ) {
        _photoSeals.value = seals
        scheduleDraftAutosave()
    }

    fun setSelectedSealId(
        id: String?
    ) {
        _selectedSealId.value = id
    }

    /** 도장 확정 상태를 [transaction]에 준비한다(121일차). 확정 파일은 교체 전까지 그대로다. */
    private fun persistSealEditState(
        postcardId: Long,
        transaction: ConfirmedEditTransaction
    ): Boolean {
        val stateFile =
            DecorationStateFile.SEAL.file(context.filesDir, postcardId)

        return transaction.stageText(
            targetFile = stateFile,
            content = _photoSeals.value.joinToString("\n") {
                it.serialize()
            }
        )
    }

    /** 확정 저장된 도장 상태만 읽어 반환한다(StateFlow는 건드리지 않음). */
    private fun readConfirmedSealState(
        postcardId: Long
    ): List<PostcardSealItem> {
        val file =
            DecorationStateFile.SEAL.file(context.filesDir, postcardId)
        if (!file.exists()) return emptyList()

        return file.readLines()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                deserializePostcardSealItem(line)
            }
    }

    // ---- 텍스트 스티커 상태 ----

    private val _textStickers =
        MutableStateFlow(listOf<TextStickerItem>())

    val textStickers: StateFlow<List<TextStickerItem>> =
        _textStickers

    private val _selectedTextStickerId =
        MutableStateFlow<String?>(null)

    val selectedTextStickerId: StateFlow<String?> =
        _selectedTextStickerId

    fun setTextStickers(
        textStickers: List<TextStickerItem>
    ) {
        _textStickers.value = textStickers
        scheduleDraftAutosave()
    }

    fun setSelectedTextStickerId(
        id: String?
    ) {
        _selectedTextStickerId.value = id
    }

    /** 텍스트 스티커 확정 상태를 [transaction]에 준비한다(121일차). 확정 파일은 교체 전까지 그대로다. */
    private fun persistTextStickerEditState(
        postcardId: Long,
        transaction: ConfirmedEditTransaction
    ): Boolean {
        val stateFile =
            DecorationStateFile.TEXT_STICKER.file(context.filesDir, postcardId)

        return transaction.stageText(
            targetFile = stateFile,
            content = _textStickers.value.joinToString("\n") {
                it.serialize()
            }
        )
    }

    /** 확정 저장된 텍스트 스티커 상태만 읽어 반환한다(StateFlow는 건드리지 않음). */
    private fun readConfirmedTextStickerState(
        postcardId: Long
    ): List<TextStickerItem> {
        val file =
            DecorationStateFile.TEXT_STICKER.file(context.filesDir, postcardId)
        if (!file.exists()) return emptyList()

        return file.readLines()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                deserializeTextStickerItem(line)
            }
    }

    // ---- 마스킹테이프 상태 ----

    private val _photoMaskingTapes =
        MutableStateFlow(listOf<MaskingTapeItem>())

    val photoMaskingTapes: StateFlow<List<MaskingTapeItem>> =
        _photoMaskingTapes

    private val _selectedMaskingTapeId =
        MutableStateFlow<String?>(null)

    val selectedMaskingTapeId: StateFlow<String?> =
        _selectedMaskingTapeId

    fun setPhotoMaskingTapes(
        maskingTapes: List<MaskingTapeItem>
    ) {
        _photoMaskingTapes.value = maskingTapes
        scheduleDraftAutosave()
    }

    fun setSelectedMaskingTapeId(
        id: String?
    ) {
        _selectedMaskingTapeId.value = id
    }

    /**
     * importCameraPhotoStickerOriginal과 동일한 정책 — Photo Picker로 고른 사진을 즉시
     * 앱 소유 파일(masking_tape_photos/<postcardId>/)로 복사한 뒤에만
     * 조준을 시작한다. Photo Picker가 돌려주는 URI는 persistable
     * grant를 지원하지 않아 그대로 오래 보관할 수 없기 때문이다. 복사만 하고
     * 테이프는 만들지 않으므로 undo도 남기지 않는다(붙일 때 [addPlacedMaskingTape]).
     */
    fun importMaskingTapePhoto(
        postcardId: Long,
        sourceUri: Uri,
        onImported: (Uri) -> Unit
    ) {
        viewModelScope.launch {
            val photoUri =
                withContext(Dispatchers.IO) {
                    try {
                        MaskingTapePhotoStorage
                            .copyToMaskingTapePhotoStorage(
                                context = context,
                                postcardId = postcardId,
                                sourceUri = sourceUri
                            )
                    } catch (_: Exception) {
                        null
                    }
                }

            if (photoUri != null) {
                onImported(photoUri)
            } else {
                _textScaleSaveErrors.trySend(
                    "마스킹테이프 사진을 저장하지 못했어."
                )
            }
        }
    }

    /**
     * 손이 테이프를 종이에 댄 순간(또는 조준을 쓸 수 없을 때 바로) 새 테이프를
     * 추가한다. 추가 한 번 = undo 한 건이며, 붙인 테이프를 선택 상태로 둔다.
     */
    fun addPlacedMaskingTape(
        tape: MaskingTapeItem
    ) {
        if (_photoMaskingTapes.value.any { it.id == tape.id }) return

        recordMaskingTapeSnapshotForUndo()
        _photoMaskingTapes.value += tape
        _selectedMaskingTapeId.value = tape.id
        scheduleDraftAutosave()
    }

    /**
     * duplicateSticker와 동일한 정책 — 살짝 어긋난 위치(40,40 px)에 같은
     * 디자인의 새 테이프를 추가한다. photoUri는 파일을 복사하지 않고 그대로
     * 공유한다 — importMaskingTapePhoto()가 이미 앱 소유 파일(masking_tape_photos/)로
     * 복사해 둔 뒤라 여러 테이프가 같은 파일을 공유해도 안전하고, 삭제 시
     * deleteMaskingTapePhotoIfUnreferenced()가 참조 여부를 확인한 뒤에만 지운다
     * (사진 스티커의 originalUri 공유와 동일한 이유).
     */
    fun duplicateMaskingTape(
        maskingTapeId: String
    ) {
        val original =
            _photoMaskingTapes.value.find {
                it.id == maskingTapeId
            } ?: return

        recordMaskingTapeSnapshotForUndo()

        val duplicate =
            original.copy(
                id = UUID.randomUUID().toString(),
                offset = original.offset?.plus(Offset(40f, 40f))
            )

        _photoMaskingTapes.value += duplicate
        _selectedMaskingTapeId.value = duplicate.id
        scheduleDraftAutosave()
    }

    /** 마스킹테이프 확정 상태를 [transaction]에 준비한다(121일차). 확정 파일은 교체 전까지 그대로다. */
    private fun persistMaskingTapeEditState(
        postcardId: Long,
        transaction: ConfirmedEditTransaction
    ): Boolean {
        val stateFile =
            DecorationStateFile.MASKING_TAPE.file(context.filesDir, postcardId)

        return transaction.stageText(
            targetFile = stateFile,
            content = _photoMaskingTapes.value.joinToString("\n") {
                it.serialize()
            }
        )
    }

    /** 확정 저장된 마스킹테이프 상태만 읽어 반환한다(StateFlow는 건드리지 않음). */
    private fun readConfirmedMaskingTapeState(
        postcardId: Long
    ): List<MaskingTapeItem> {
        val file =
            DecorationStateFile.MASKING_TAPE.file(context.filesDir, postcardId)
        if (!file.exists()) return emptyList()

        return file.readLines()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                deserializeMaskingTapeItem(line)
            }
    }

    // ---- 라벨 스티커 상태 ----

    private val _labelStickers =
        MutableStateFlow(listOf<LabelStickerItem>())

    val labelStickers: StateFlow<List<LabelStickerItem>> =
        _labelStickers

    private val _selectedLabelStickerId =
        MutableStateFlow<String?>(null)

    val selectedLabelStickerId: StateFlow<String?> =
        _selectedLabelStickerId

    fun setLabelStickers(
        labelStickers: List<LabelStickerItem>
    ) {
        _labelStickers.value = labelStickers
        scheduleDraftAutosave()
    }

    fun setSelectedLabelStickerId(
        id: String?
    ) {
        _selectedLabelStickerId.value = id
    }

    /** 라벨 스티커 확정 상태를 [transaction]에 준비한다(121일차). 확정 파일은 교체 전까지 그대로다. */
    private fun persistLabelStickerEditState(
        postcardId: Long,
        transaction: ConfirmedEditTransaction
    ): Boolean {
        val stateFile =
            DecorationStateFile.LABEL_STICKER.file(context.filesDir, postcardId)

        return transaction.stageText(
            targetFile = stateFile,
            content = _labelStickers.value.joinToString("\n") {
                it.serialize()
            }
        )
    }

    /** 확정 저장된 라벨 스티커 상태만 읽어 반환한다(StateFlow는 건드리지 않음). */
    private fun readConfirmedLabelStickerState(
        postcardId: Long
    ): List<LabelStickerItem> {
        val file =
            DecorationStateFile.LABEL_STICKER.file(context.filesDir, postcardId)
        if (!file.exists()) return emptyList()

        return file.readLines()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                deserializeLabelStickerItem(line)
            }
    }

    // ---- 낙서 상태 ----

    private val _doodleStrokes =
        MutableStateFlow(listOf<DoodleStroke>())

    val doodleStrokes: StateFlow<List<DoodleStroke>> =
        _doodleStrokes

    fun setDoodleStrokes(
        strokes: List<DoodleStroke>
    ) {
        _doodleStrokes.value = strokes
        scheduleDraftAutosave()
    }

    /** 낙서 확정 상태를 [transaction]에 준비한다(121일차). 확정 파일은 교체 전까지 그대로다. */
    private fun persistDoodleEditState(
        postcardId: Long,
        transaction: ConfirmedEditTransaction
    ): Boolean {
        val stateFile =
            DecorationStateFile.DOODLE.file(context.filesDir, postcardId)

        return transaction.stageText(
            targetFile = stateFile,
            content = _doodleStrokes.value.joinToString("\n") {
                it.serializeDoodleStroke()
            }
        )
    }

    /** 확정 저장된 낙서 상태만 읽어 반환한다(StateFlow는 건드리지 않음). */
    private fun readConfirmedDoodleState(
        postcardId: Long
    ): List<DoodleStroke> {
        val file =
            DecorationStateFile.DOODLE.file(context.filesDir, postcardId)
        if (!file.exists()) return emptyList()

        return file.readLines()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                deserializeDoodleStroke(line)
            }
    }

    private data class SealSnapshot(
        val seals: List<PostcardSealItem>,
        val selectedSealId: String?
    )

    private val sealHistory =
        DecorationEditHistory<SealSnapshot>(SEAL_HISTORY_LIMIT)

    private val _canUndoSeal =
        MutableStateFlow(false)

    val canUndoSeal: StateFlow<Boolean> =
        _canUndoSeal

    private val _canRedoSeal =
        MutableStateFlow(false)

    val canRedoSeal: StateFlow<Boolean> =
        _canRedoSeal

    private fun currentSealSnapshot() =
        SealSnapshot(
            seals = _photoSeals.value,
            selectedSealId = _selectedSealId.value
        )

    private fun applySealSnapshot(snapshot: SealSnapshot) {
        _photoSeals.value = snapshot.seals
        _selectedSealId.value = snapshot.selectedSealId
    }

    private fun updateSealHistoryAvailability() {
        _canUndoSeal.value = sealHistory.canUndo
        _canRedoSeal.value = sealHistory.canRedo
    }

    private fun clearSealHistory() {
        sealHistory.clear()
        updateSealHistoryAvailability()
    }

    fun recordSealSnapshotForUndo() {
        sealHistory.record(currentSealSnapshot())
        updateSealHistoryAvailability()
    }

    fun undoSealChange() {
        val previous =
            sealHistory.undo(currentSealSnapshot()) ?: return

        applySealSnapshot(previous)
        updateSealHistoryAvailability()
        scheduleDraftAutosave()
    }

    fun redoSealChange() {
        val next =
            sealHistory.redo(currentSealSnapshot()) ?: return

        applySealSnapshot(next)
        updateSealHistoryAvailability()
        scheduleDraftAutosave()
    }

    private data class TextStickerSnapshot(
        val textStickers: List<TextStickerItem>,
        val selectedTextStickerId: String?
    )

    private val textStickerHistory =
        DecorationEditHistory<TextStickerSnapshot>(TEXT_STICKER_HISTORY_LIMIT)

    private val _canUndoTextSticker =
        MutableStateFlow(false)

    val canUndoTextSticker: StateFlow<Boolean> =
        _canUndoTextSticker

    private val _canRedoTextSticker =
        MutableStateFlow(false)

    val canRedoTextSticker: StateFlow<Boolean> =
        _canRedoTextSticker

    private fun currentTextStickerSnapshot() =
        TextStickerSnapshot(
            textStickers = _textStickers.value,
            selectedTextStickerId = _selectedTextStickerId.value
        )

    private fun applyTextStickerSnapshot(snapshot: TextStickerSnapshot) {
        _textStickers.value = snapshot.textStickers
        _selectedTextStickerId.value = snapshot.selectedTextStickerId
    }

    private fun updateTextStickerHistoryAvailability() {
        _canUndoTextSticker.value = textStickerHistory.canUndo
        _canRedoTextSticker.value = textStickerHistory.canRedo
    }

    private fun clearTextStickerHistory() {
        textStickerHistory.clear()
        updateTextStickerHistoryAvailability()
    }

    fun recordTextStickerSnapshotForUndo() {
        textStickerHistory.record(currentTextStickerSnapshot())
        updateTextStickerHistoryAvailability()
    }

    fun undoTextStickerChange() {
        val previous =
            textStickerHistory.undo(currentTextStickerSnapshot()) ?: return

        applyTextStickerSnapshot(previous)
        updateTextStickerHistoryAvailability()
        scheduleDraftAutosave()
    }

    fun redoTextStickerChange() {
        val next =
            textStickerHistory.redo(currentTextStickerSnapshot()) ?: return

        applyTextStickerSnapshot(next)
        updateTextStickerHistoryAvailability()
        scheduleDraftAutosave()
    }

    private data class MaskingTapeSnapshot(
        val maskingTapes: List<MaskingTapeItem>,
        val selectedMaskingTapeId: String?
    )

    private val maskingTapeHistory =
        DecorationEditHistory<MaskingTapeSnapshot>(MASKING_TAPE_HISTORY_LIMIT)

    private val _canUndoMaskingTape =
        MutableStateFlow(false)

    val canUndoMaskingTape: StateFlow<Boolean> =
        _canUndoMaskingTape

    private val _canRedoMaskingTape =
        MutableStateFlow(false)

    val canRedoMaskingTape: StateFlow<Boolean> =
        _canRedoMaskingTape

    private fun currentMaskingTapeSnapshot() =
        MaskingTapeSnapshot(
            maskingTapes = _photoMaskingTapes.value,
            selectedMaskingTapeId = _selectedMaskingTapeId.value
        )

    private fun applyMaskingTapeSnapshot(snapshot: MaskingTapeSnapshot) {
        _photoMaskingTapes.value = snapshot.maskingTapes
        _selectedMaskingTapeId.value = snapshot.selectedMaskingTapeId
    }

    private fun updateMaskingTapeHistoryAvailability() {
        _canUndoMaskingTape.value = maskingTapeHistory.canUndo
        _canRedoMaskingTape.value = maskingTapeHistory.canRedo
    }

    /*
     * 삭제로 masking_tape_photos/ 파일이 지워질 뻔했지만 undo/redo 스택이
     * 아직 참조 중이라 미룬 파일들. stickerCleanupCandidates와 동일한 이유
     * (스택에서 완전히 밀려나야 실제로 지운다).
     */
    private val maskingTapePhotoCleanupCandidates =
        mutableSetOf<Uri>()

    private fun isMaskingTapePhotoStillReferenced(
        uri: Uri
    ): Boolean {
        val allReachableTapes =
            _photoMaskingTapes.value +
                    maskingTapeHistory.retainedSnapshots().flatMap { it.maskingTapes }

        return allReachableTapes.any {
            it.photoUri == uri
        }
    }

    private fun sweepMaskingTapePhotoCleanupCandidates() {
        val stillPending =
            maskingTapePhotoCleanupCandidates.toList()

        stillPending.forEach { uri ->
            if (!isMaskingTapePhotoStillReferenced(uri)) {
                maskingTapePhotoCleanupCandidates.remove(uri)
                deleteMaskingTapePhotoIfUnreferenced(
                    uri = uri,
                    remainingTapes = _photoMaskingTapes.value
                )
            }
        }
    }

    /**
     * sweepMaskingTapePhotoCleanupCandidates()와 같은 판정 로직을 쓰지만,
     * awaitStickerCleanupSweep과 동일한 이유로 화면을 완전히 나가기 직전
     * (awaitPendingStyleSaves) 실제 파일 삭제를 끝까지 기다리는 용도다.
     */
    private suspend fun awaitMaskingTapePhotoCleanupSweep() {
        val stillPending =
            maskingTapePhotoCleanupCandidates.toList()

        stillPending.forEach { uri ->
            if (!isMaskingTapePhotoStillReferenced(uri)) {
                maskingTapePhotoCleanupCandidates.remove(uri)

                withContext(Dispatchers.IO) {
                    MaskingTapePhotoStorage
                        .deleteIfUnreferenced(
                            context = context,
                            deletedUri = uri,
                            remainingTapes = _photoMaskingTapes.value
                        )
                }
            }
        }
    }

    /** deleteStickerOriginalIfUnreferenced와 동일한 정책. */
    fun deleteMaskingTapePhotoIfUnreferenced(
        uri: Uri?,
        remainingTapes: List<MaskingTapeItem>
    ) {
        if (uri != null && isMaskingTapePhotoStillReferenced(uri)) {
            maskingTapePhotoCleanupCandidates.add(uri)
            return
        }

        if (uri != null) {
            maskingTapePhotoCleanupCandidates.remove(uri)
        }

        val reachableTapes =
            (
                remainingTapes +
                        maskingTapeHistory.retainedSnapshots().flatMap { it.maskingTapes }
                ).distinctBy { it.id }

        viewModelScope.launch(Dispatchers.IO) {
            MaskingTapePhotoStorage
                .deleteIfUnreferenced(
                    context = context,
                    deletedUri = uri,
                    remainingTapes = reachableTapes
                )
        }
    }

    private fun clearMaskingTapeHistory() {
        maskingTapeHistory.clear()
        updateMaskingTapeHistoryAvailability()
        sweepMaskingTapePhotoCleanupCandidates()
    }

    fun recordMaskingTapeSnapshotForUndo() {
        if (maskingTapeHistory.record(currentMaskingTapeSnapshot())) {
            sweepMaskingTapePhotoCleanupCandidates()
        }
        updateMaskingTapeHistoryAvailability()
    }

    fun undoMaskingTapeChange() {
        val previous =
            maskingTapeHistory.undo(currentMaskingTapeSnapshot()) ?: return

        applyMaskingTapeSnapshot(previous)
        updateMaskingTapeHistoryAvailability()
        sweepMaskingTapePhotoCleanupCandidates()
        scheduleDraftAutosave()
    }

    fun redoMaskingTapeChange() {
        val next =
            maskingTapeHistory.redo(currentMaskingTapeSnapshot()) ?: return

        applyMaskingTapeSnapshot(next)
        updateMaskingTapeHistoryAvailability()
        sweepMaskingTapePhotoCleanupCandidates()
        scheduleDraftAutosave()
    }

    private data class LabelStickerSnapshot(
        val labelStickers: List<LabelStickerItem>,
        val selectedLabelStickerId: String?
    )

    private val labelStickerHistory =
        DecorationEditHistory<LabelStickerSnapshot>(LABEL_STICKER_HISTORY_LIMIT)

    private val _canUndoLabelSticker =
        MutableStateFlow(false)

    val canUndoLabelSticker: StateFlow<Boolean> =
        _canUndoLabelSticker

    private val _canRedoLabelSticker =
        MutableStateFlow(false)

    val canRedoLabelSticker: StateFlow<Boolean> =
        _canRedoLabelSticker

    private fun currentLabelStickerSnapshot() =
        LabelStickerSnapshot(
            labelStickers = _labelStickers.value,
            selectedLabelStickerId = _selectedLabelStickerId.value
        )

    private fun applyLabelStickerSnapshot(snapshot: LabelStickerSnapshot) {
        _labelStickers.value = snapshot.labelStickers
        _selectedLabelStickerId.value = snapshot.selectedLabelStickerId
    }

    private fun updateLabelStickerHistoryAvailability() {
        _canUndoLabelSticker.value = labelStickerHistory.canUndo
        _canRedoLabelSticker.value = labelStickerHistory.canRedo
    }

    private fun clearLabelStickerHistory() {
        labelStickerHistory.clear()
        updateLabelStickerHistoryAvailability()
    }

    fun recordLabelStickerSnapshotForUndo() {
        labelStickerHistory.record(currentLabelStickerSnapshot())
        updateLabelStickerHistoryAvailability()
    }

    fun undoLabelStickerChange() {
        val previous =
            labelStickerHistory.undo(currentLabelStickerSnapshot()) ?: return

        applyLabelStickerSnapshot(previous)
        updateLabelStickerHistoryAvailability()
        scheduleDraftAutosave()
    }

    fun redoLabelStickerChange() {
        val next =
            labelStickerHistory.redo(currentLabelStickerSnapshot()) ?: return

        applyLabelStickerSnapshot(next)
        updateLabelStickerHistoryAvailability()
        scheduleDraftAutosave()
    }

    private data class DoodleSnapshot(
        val strokes: List<DoodleStroke>
    )

    private val doodleHistory =
        DecorationEditHistory<DoodleSnapshot>(DOODLE_HISTORY_LIMIT)

    private val _canUndoDoodle =
        MutableStateFlow(false)

    val canUndoDoodle: StateFlow<Boolean> =
        _canUndoDoodle

    private val _canRedoDoodle =
        MutableStateFlow(false)

    val canRedoDoodle: StateFlow<Boolean> =
        _canRedoDoodle

    private fun currentDoodleSnapshot() =
        DoodleSnapshot(strokes = _doodleStrokes.value)

    private fun applyDoodleSnapshot(snapshot: DoodleSnapshot) {
        _doodleStrokes.value = snapshot.strokes
    }

    private fun updateDoodleHistoryAvailability() {
        _canUndoDoodle.value = doodleHistory.canUndo
        _canRedoDoodle.value = doodleHistory.canRedo
    }

    private fun clearDoodleHistory() {
        doodleHistory.clear()
        updateDoodleHistoryAvailability()
    }

    /**
     * 낙서 한 획(펜 확정, 지우개 동작, 전체 지우기)을 시작하기 직전에 호출한다.
     * 도장·스티커 기록과 동일하게 변경 직전의 전체 목록을
     * 스냅샷으로 남기는 방식이라, 별도 재설계 없이 기존 Undo/Redo 체계에
     * 그대로 편입된다.
     */
    fun recordDoodleSnapshotForUndo() {
        doodleHistory.record(currentDoodleSnapshot())
        updateDoodleHistoryAvailability()
    }

    fun undoDoodleChange() {
        val previous =
            doodleHistory.undo(currentDoodleSnapshot()) ?: return

        applyDoodleSnapshot(previous)
        updateDoodleHistoryAvailability()
        scheduleDraftAutosave()
    }

    fun redoDoodleChange() {
        val next =
            doodleHistory.redo(currentDoodleSnapshot()) ?: return

        applyDoodleSnapshot(next)
        updateDoodleHistoryAvailability()
        scheduleDraftAutosave()
    }

    private data class StickerSnapshot(
        val stickers: List<PhotoStickerItem>,
        val selectedStickerId: String?
    )

    private val stickerUndoStack =
        ArrayDeque<StickerSnapshot>()

    private val stickerRedoStack =
        ArrayDeque<StickerSnapshot>()

    private val _canUndoSticker =
        MutableStateFlow(false)

    val canUndoSticker: StateFlow<Boolean> =
        _canUndoSticker

    private val _canRedoSticker =
        MutableStateFlow(false)

    val canRedoSticker: StateFlow<Boolean> =
        _canRedoSticker

    /*
     * 삭제/배경제거 재실행으로 파일이 삭제될 뻔했지만
     * undo/redo 스택이 아직 참조 중이라 미룬 파일들.
     * 스택에서 완전히 밀려나야 실제로 지운다.
     */
    private val stickerCleanupCandidates =
        mutableSetOf<Uri>()

    private fun updateStickerHistoryAvailability() {
        _canUndoSticker.value = stickerUndoStack.isNotEmpty()
        _canRedoSticker.value = stickerRedoStack.isNotEmpty()
    }

    private fun isStickerFileStillReferenced(
        uri: Uri
    ): Boolean =
        isStickerFileReferenced(
            uri = uri,
            currentStickers = _photoStickers.value,
            confirmedBaseline = confirmedStickersBaseline,
            historyStickers =
                stickerUndoStack.flatMap { it.stickers } +
                    stickerRedoStack.flatMap { it.stickers },
            fileUrisOf = { listOf(it.originalUri, it.removedBgUri) }
        )

    private fun sweepStickerCleanupCandidates() {
        val stillPending =
            stickerCleanupCandidates.toList()

        stillPending.forEach { uri ->
            if (!isStickerFileStillReferenced(uri)) {
                stickerCleanupCandidates.remove(uri)
                deleteStickerCacheUri(uri)
                deleteStickerOriginalIfUnreferenced(
                    uri = uri,
                    remainingStickers = _photoStickers.value
                )
            }
        }
    }

    /**
     * sweepStickerCleanupCandidates()와 같은 판정 로직을 쓰지만, 화면을
     * 완전히 나가기 직전(awaitPendingStyleSaves) 호출용으로 실제 파일 삭제를
     * viewModelScope에 새 Job으로 던지지 않고 이 자리에서 끝까지 기다린다.
     * onCleared() 시점에는 viewModelScope가 이미 취소된 뒤라 그 안에서
     * launch한 정리 작업은 시작도 못 하고 취소되므로, sticker_originals/
     * 아래 아직 정리되지 않은 원본 파일이 영구적으로 남는다 — 그래서
     * onCleared()가 아니라 scope가 살아있는 이 시점에 직접 기다려야 한다.
     */
    private suspend fun awaitStickerCleanupSweep() {
        val stillPending =
            stickerCleanupCandidates.toList()

        stillPending.forEach { uri ->
            if (!isStickerFileStillReferenced(uri)) {
                stickerCleanupCandidates.remove(uri)

                withContext(Dispatchers.IO) {
                    uriToLocalStickerFile(uri)
                        ?.let { file -> deleteStickerCacheFile(file) }

                    PhotoStickerImageStorage
                        .deleteOriginalIfUnreferenced(
                            context = context,
                            deletedUri = uri,
                            remainingStickers =
                                _photoStickers.value + confirmedStickersBaseline
                        )
                }
            }
        }
    }

    private fun clearStickerHistory() {
        stickerUndoStack.clear()
        stickerRedoStack.clear()
        updateStickerHistoryAvailability()
        sweepStickerCleanupCandidates()
    }

    fun recordStickerSnapshotForUndo() {
        stickerUndoStack.addLast(
            StickerSnapshot(
                stickers = _photoStickers.value,
                selectedStickerId = _selectedStickerId.value
            )
        )
        if (stickerUndoStack.size > STICKER_HISTORY_LIMIT) {
            stickerUndoStack.removeFirst()
            sweepStickerCleanupCandidates()
        }
        stickerRedoStack.clear()
        updateStickerHistoryAvailability()
    }

    fun undoStickerChange() {
        val previous =
            stickerUndoStack.removeLastOrNull() ?: return

        stickerRedoStack.addLast(
            StickerSnapshot(
                stickers = _photoStickers.value,
                selectedStickerId = _selectedStickerId.value
            )
        )
        _photoStickers.value = previous.stickers
        _selectedStickerId.value = previous.selectedStickerId
        updateStickerHistoryAvailability()
        sweepStickerCleanupCandidates()
        scheduleDraftAutosave()
    }

    fun redoStickerChange() {
        val next =
            stickerRedoStack.removeLastOrNull() ?: return

        stickerUndoStack.addLast(
            StickerSnapshot(
                stickers = _photoStickers.value,
                selectedStickerId = _selectedStickerId.value
            )
        )
        _photoStickers.value = next.stickers
        _selectedStickerId.value = next.selectedStickerId
        updateStickerHistoryAvailability()
        sweepStickerCleanupCandidates()
        scheduleDraftAutosave()
    }

    private data class PhotoTransformSnapshot(
        val stampPhotoScale: Float,
        val polaroidPhotoScale: Float,
        val stampPhotoOffsetX: Float,
        val stampPhotoOffsetY: Float,
        val polaroidPhotoOffsetX: Float,
        val polaroidPhotoOffsetY: Float,
        val tapedFilmPhotoOffsetX: Float,
        val tapedFilmPhotoOffsetY: Float,
        val stampPhotoZoom: Float,
        val polaroidPhotoZoom: Float,
        val tapedFilmPhotoZoom: Float,
        val photoEdgeBlur: Float
    )

    private val photoTransformUndoStack =
        ArrayDeque<PhotoTransformSnapshot>()

    private val photoTransformRedoStack =
        ArrayDeque<PhotoTransformSnapshot>()

    private val _canUndoPhotoTransform =
        MutableStateFlow(false)

    val canUndoPhotoTransform: StateFlow<Boolean> =
        _canUndoPhotoTransform

    private val _canRedoPhotoTransform =
        MutableStateFlow(false)

    val canRedoPhotoTransform: StateFlow<Boolean> =
        _canRedoPhotoTransform

    private fun currentPhotoTransformSnapshot(): PhotoTransformSnapshot? {
        val current =
            _postcard.value ?: return null

        return PhotoTransformSnapshot(
            stampPhotoScale = current.stampPhotoScale,
            polaroidPhotoScale = current.polaroidPhotoScale,
            stampPhotoOffsetX = current.stampPhotoOffsetX,
            stampPhotoOffsetY = current.stampPhotoOffsetY,
            polaroidPhotoOffsetX = current.polaroidPhotoOffsetX,
            polaroidPhotoOffsetY = current.polaroidPhotoOffsetY,
            tapedFilmPhotoOffsetX = current.tapedFilmPhotoOffsetX,
            tapedFilmPhotoOffsetY = current.tapedFilmPhotoOffsetY,
            stampPhotoZoom = current.stampPhotoZoom,
            polaroidPhotoZoom = current.polaroidPhotoZoom,
            tapedFilmPhotoZoom = current.tapedFilmPhotoZoom,
            photoEdgeBlur = current.photoEdgeBlur
        )
    }

    private fun updatePhotoTransformHistoryAvailability() {
        _canUndoPhotoTransform.value =
            photoTransformUndoStack.isNotEmpty()
        _canRedoPhotoTransform.value =
            photoTransformRedoStack.isNotEmpty()
    }

    private fun clearPhotoTransformHistory() {
        photoTransformUndoStack.clear()
        photoTransformRedoStack.clear()
        updatePhotoTransformHistoryAvailability()
    }

    fun recordPhotoTransformSnapshotForUndo() {
        val snapshot =
            currentPhotoTransformSnapshot() ?: return

        photoTransformUndoStack.addLast(snapshot)
        if (photoTransformUndoStack.size > PHOTO_TRANSFORM_HISTORY_LIMIT) {
            photoTransformUndoStack.removeFirst()
        }
        photoTransformRedoStack.clear()
        updatePhotoTransformHistoryAvailability()
    }

    private fun applyPhotoTransformSnapshot(
        snapshot: PhotoTransformSnapshot
    ) {
        val current =
            _postcard.value ?: return

        if (current.stampPhotoScale != snapshot.stampPhotoScale) {
            saveStampPhotoScale(snapshot.stampPhotoScale)
        }
        if (current.polaroidPhotoScale != snapshot.polaroidPhotoScale) {
            savePolaroidPhotoScale(snapshot.polaroidPhotoScale)
        }
        if (
            current.stampPhotoOffsetX != snapshot.stampPhotoOffsetX ||
            current.stampPhotoOffsetY != snapshot.stampPhotoOffsetY
        ) {
            saveStampPhotoOffset(
                snapshot.stampPhotoOffsetX,
                snapshot.stampPhotoOffsetY
            )
        }
        if (
            current.polaroidPhotoOffsetX != snapshot.polaroidPhotoOffsetX ||
            current.polaroidPhotoOffsetY != snapshot.polaroidPhotoOffsetY
        ) {
            savePolaroidPhotoOffset(
                snapshot.polaroidPhotoOffsetX,
                snapshot.polaroidPhotoOffsetY
            )
        }
        if (
            current.tapedFilmPhotoOffsetX != snapshot.tapedFilmPhotoOffsetX ||
            current.tapedFilmPhotoOffsetY != snapshot.tapedFilmPhotoOffsetY
        ) {
            saveTapedFilmPhotoOffset(
                snapshot.tapedFilmPhotoOffsetX,
                snapshot.tapedFilmPhotoOffsetY
            )
        }
        if (current.stampPhotoZoom != snapshot.stampPhotoZoom) {
            saveStampPhotoZoom(snapshot.stampPhotoZoom)
        }
        if (current.polaroidPhotoZoom != snapshot.polaroidPhotoZoom) {
            savePolaroidPhotoZoom(snapshot.polaroidPhotoZoom)
        }
        if (current.tapedFilmPhotoZoom != snapshot.tapedFilmPhotoZoom) {
            saveTapedFilmPhotoZoom(snapshot.tapedFilmPhotoZoom)
        }
        if (current.photoEdgeBlur != snapshot.photoEdgeBlur) {
            savePhotoEdgeBlur(snapshot.photoEdgeBlur)
        }
    }

    fun undoPhotoTransformChange() {
        val previous =
            photoTransformUndoStack.removeLastOrNull() ?: return
        val current =
            currentPhotoTransformSnapshot()

        if (current != null) {
            photoTransformRedoStack.addLast(current)
        }

        applyPhotoTransformSnapshot(previous)
        updatePhotoTransformHistoryAvailability()
    }

    fun redoPhotoTransformChange() {
        val next =
            photoTransformRedoStack.removeLastOrNull() ?: return
        val current =
            currentPhotoTransformSnapshot()

        if (current != null) {
            photoTransformUndoStack.addLast(current)
        }

        applyPhotoTransformSnapshot(next)
        updatePhotoTransformHistoryAvailability()
    }

    private var subjectSegmenter: SubjectSegmenter? =
        null

    fun loadPostcard(
        postcardId: Long
    ) {
        // Activity recreation must not replace in-flight text with an older Room read.
        if (_postcard.value?.id == postcardId) return
        clearPhotoTransformHistory()
        clearBackgroundEditing()
        synchronized(persistedBackgroundLock) { persistedBackground = null }

        viewModelScope.launch {
            val loadedPostcard =
                withContext(Dispatchers.IO) {
                    repository.getPostcardById(
                        postcardId
                    )
                }

            synchronized(persistedBackgroundLock) {
                persistedBackground =
                    loadedPostcard?.let {
                        PersistedBackground(
                            it.id,
                            BackgroundState(it.backgroundColorArgb, it.backgroundPattern, it.backgroundPatternDensity)
                        )
                    }
            }
            _postcard.value =
                loadedPostcard
            // 157일차 I: 확정 손그림 무늬와 보관함을 읽는다(화면 상태만, 아무것도 쓰지 않는다).
            if (loadedPostcard != null) {
                ensureHandDrawnPatternLoaded()
                refreshHandDrawnStash()
            }
        }
    }

    /**
     * 스티커의 누끼(배경제거) 이미지를 persistDir로 승격한다. 초안 저장
     * (draft_sticker_bgs/<postcardId>)과 확정 저장(sticker_bgs/<postcardId>)
     * 양쪽에서 재사용하므로, 원본 위치가 캐시든 다른 영구 디렉터리(예: 초안
     * 전용 폴더)든 모두 처리할 수 있어야 한다. 승격에 필요한 원본 파일을
     * 끝내 찾지 못하면 null을 반환해 저장 전체를 실패로 처리하게 한다 —
     * 이전에는 이 경우 조용히 isBackgroundRemoved=false로 격하시켜 사용자가
     * 모르는 새 누끼 편집 내용이 사라졌다.
     *
     * transaction(121일차): 확정 저장은 [ConfirmedEditTransaction]을 넘겨 누끼를
     * `<id>.png` 옆 임시 파일로만 준비한다. 같은 id의 기존 확정 누끼는 교체 전까지
     * 그대로라, 뒤이은 다른 종류의 저장이 실패해도 기존 확정본이 바뀌지 않는다. 초안
     * 자동저장은 null을 넘겨 초안 전용 폴더에 바로 복사한다.
     *
     * 이 함수는 캐시 원본을 지우지 않는다. 확정 저장은 교체가 성공한 뒤 정리 후보로
     * 넘겨 참조 확인을 거쳐 지우고(saveEditsAndClearDraft), 초안 자동저장은 undo/redo가
     * 아직 캐시 경로를 가리킬 수 있어 남겨 둔다 — cacheDir는 OS가 회수 가능한 영역이다.
     */
    private fun persistStickerBackground(
        sticker: PhotoStickerItem,
        persistDir: File,
        transaction: ConfirmedEditTransaction? = null
    ): PhotoStickerItem? {
        if (!sticker.isBackgroundRemoved) {
            return sticker
        }

        val removedUri =
            sticker.removedBgUri
        val destFile =
            File(
                persistDir,
                "${sticker.id}.png"
            ).canonicalFile

        if (removedUri == null) {
            val restoredFile =
                destFile.takeIf {
                    it.exists() && it.canRead()
                }
            val restoredUri =
                restoredFile?.let { Uri.fromFile(it) }
                    ?: return null

            return sticker.copy(
                displayedUri = restoredUri,
                removedBgUri = restoredUri,
                isBackgroundRemoved = true
            )
        }

        if (removedUri.scheme != "file") {
            return sticker.copy(
                displayedUri = removedUri,
                removedBgUri = removedUri,
                isBackgroundRemoved = true
            )
        }

        val srcPath =
            removedUri.path
                ?: return null
        val srcFile =
            File(srcPath).canonicalFile

        // 이미 이 목적지 파일 자체를 가리키고 있다면(같은 postcardId로
        // 같은 종류의 디렉터리에 재저장하는 경우) 복사가 필요 없다.
        val finalFile =
            if (srcFile == destFile) {
                srcFile.takeIf { it.exists() && it.canRead() }
                    ?: destFile.takeIf { it.exists() && it.canRead() }
            } else if (
                srcFile.exists() &&
                srcFile.canRead()
            ) {
                if (transaction != null) {
                    // 교체(commit)가 끝나면 destFile이 생긴다. 준비 실패는 저장 실패다.
                    if (!transaction.stageCopy(srcFile, destFile)) {
                        return null
                    }
                    destFile
                } else {
                    val copied =
                        try {
                            srcFile.copyTo(
                                destFile,
                                overwrite = true
                            )
                            true
                        } catch (_: IOException) {
                            // 예전에는 잡지 않아 초안 자동저장 코루틴이 앱을 종료시켰다(121일차).
                            false
                        }
                    if (!copied) {
                        return null
                    }
                    if (
                        destFile.exists() &&
                        destFile.canRead()
                    ) {
                        destFile
                    } else {
                        srcFile
                    }
                }
            } else if (
                destFile.exists() &&
                destFile.canRead()
            ) {
                destFile
            } else {
                null
            }

        val finalUri =
            finalFile?.let { Uri.fromFile(it) }
                ?: return null

        return sticker.copy(
            displayedUri = finalUri,
            removedBgUri = finalUri,
            isBackgroundRemoved = true
        )
    }

    private fun restorePersistedStickerBackground(
        sticker: PhotoStickerItem,
        persistDir: File
    ): PhotoStickerItem {
        if (!sticker.isBackgroundRemoved) {
            return sticker.copy(
                displayedUri = sticker.originalUri,
                removedBgUri = null,
                isBackgroundRemoved = false
            )
        }

        val persistedFile =
            File(
                persistDir,
                "${sticker.id}.png"
            )
        val removedFile =
            sticker.removedBgUri
                ?.takeIf { it.scheme == "file" }
                ?.path
                ?.let { File(it) }
        val validFile =
            when {
                removedFile?.exists() == true &&
                        removedFile.canRead() ->
                    removedFile

                persistedFile.exists() &&
                        persistedFile.canRead() ->
                    persistedFile

                else -> null
            }

        val validUri =
            validFile?.let { Uri.fromFile(it) }
                ?: return sticker.copy(
                    displayedUri = sticker.originalUri,
                    removedBgUri = null,
                    isBackgroundRemoved = false
                )

        return sticker.copy(
            displayedUri = validUri,
            removedBgUri = validUri,
            isBackgroundRemoved = true
        )
    }

    /** updateBackRecipientModifier와 동일한 이유로 styleWriteMutex를 재사용한다. */
    fun updateMessage(
        message: String
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        val normalizedMessage =
            message.take(120)

        val previous =
            currentPostcard.message

        _postcard.value =
            currentPostcard.copy(
                message = normalizedMessage
            )

        messageUpdateJob = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    styleWriteMutex.withLock {
                        val latest =
                            _postcard.value
                                ?: return@withLock
                        repository.updatePostcardMessage(
                            id = currentPostcard.id,
                            message = latest.message
                        )
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                if (_postcard.value?.message == normalizedMessage) {
                    _postcard.value =
                        _postcard.value?.copy(
                            message = previous
                        )
                }

                Log.w(
                    TAG,
                    "글귀 저장 실패: ${exception.message}"
                )
            }
        }
    }

    /**
     * 뒷면 편지는 타이핑 중 계속 저장을 트리거하므로 updateMessage(다이얼로그
     * "저장" 클릭 시 1회만 호출)와 달리 짧은 시간에 여러 번 겹쳐 호출될 수
     * 있다. Mutex 없이 매번 저장하면 완료 순서가 뒤바뀌어 나중에 입력한
     * 내용이 먼저 입력한 내용에 덮여 사라질 수 있으므로, updateBackgroundColor와
     * 동일하게 styleWriteMutex로 직렬화하고 획득 시점에 _postcard.value를
     * 다시 읽어서 쓴다.
     */
    fun updateBackRecipientModifier(
        backRecipientModifier: String
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        val normalized =
            backRecipientModifier.take(
                BACK_RECIPIENT_MODIFIER_MAX_LENGTH
            )

        val previous =
            currentPostcard.backRecipientModifier

        _postcard.value =
            currentPostcard.copy(
                backRecipientModifier = normalized
            )

        backRecipientModifierSaveJob = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    styleWriteMutex.withLock {
                        val latest =
                            _postcard.value
                                ?: return@withLock
                        repository.updatePostcardBackRecipientModifier(
                            id = currentPostcard.id,
                            backRecipientModifier =
                                latest.backRecipientModifier
                        )
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                if (
                    _postcard.value?.backRecipientModifier ==
                    normalized
                ) {
                    _postcard.value =
                        _postcard.value?.copy(
                            backRecipientModifier = previous
                        )
                }

                Log.w(
                    TAG,
                    "받는 사람 수식언 저장 실패: ${exception.message}"
                )
            }
        }
    }

    /** updateBackRecipientModifier와 동일한 이유로 styleWriteMutex를 재사용한다. */
    fun updateBackMessage(
        backMessage: String
    ) {
        val editVersion = ++backMessageEditVersion
        val currentPostcard =
            _postcard.value
                ?: return

        val normalized =
            backMessage.take(
                BACK_MESSAGE_MAX_LENGTH
            )

        val now = System.currentTimeMillis()
        _postcard.value = currentPostcard.withBackMessage(normalized, now, writingOffsetMinutes(now))

        backMessageSaveJob = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    styleWriteMutex.withLock {
                        val latest =
                            _postcard.value
                                ?: return@withLock
                        repository.updatePostcardBackMessage(
                            id = currentPostcard.id,
                            backMessage = latest.backMessage,
                            writtenAt = latest.backWrittenAt,
                            offsetMinutes = latest.backWrittenOffsetMinutes
                        )
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val persisted = readAfterBackSaveFailure(currentPostcard)
                if (backMessageEditVersion == editVersion) {
                    _postcard.value =
                        _postcard.value?.copy(
                            backMessage = persisted.backMessage,
                            backWrittenAt = persisted.backWrittenAt,
                            backWrittenOffsetMinutes = persisted.backWrittenOffsetMinutes
                        )
                }

                Log.w(
                    TAG,
                    "뒷면 편지 저장 실패: ${exception.message}"
                )
            }
        }
    }

    fun updateBackPostscript(value: String) {
        val current = _postcard.value ?: return
        val editVersion = ++backPostscriptEditVersion
        val normalized = value.take(BACK_POSTSCRIPT_MAX_LENGTH).takeUnless { it.isBlank() }
        _postcard.value = current.copy(backPostscript = normalized)
        backPostscriptSaveJob = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    styleWriteMutex.withLock {
                        val latest = _postcard.value ?: return@withLock
                        repository.updatePostcardBackPostscript(current.id, latest.backPostscript)
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val persisted = readAfterBackSaveFailure(current)
                if (backPostscriptEditVersion == editVersion) {
                    _postcard.value = _postcard.value?.copy(backPostscript = persisted.backPostscript)
                }
                Log.w(TAG, "추신 저장 실패", exception)
            }
        }
    }

    private suspend fun readAfterBackSaveFailure(fallback: Postcard): Postcard =
        withContext(Dispatchers.IO) {
            try {
                repository.getPostcardById(fallback.id) ?: fallback
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                fallback
            }
        }

    fun updateLayoutStyle(
        layoutStyle: String
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        val normalizedLayoutStyle =
            normalizeLayoutStyle(
                layoutStyle
            )

        if (
            normalizedLayoutStyle ==
            currentPostcard.layoutStyle
        ) {
            return
        }

        val previousLayoutStyle =
            currentPostcard.layoutStyle

        _postcard.value =
            currentPostcard.copy(
                layoutStyle = normalizedLayoutStyle
            )

        _layoutUpdateState.value =
            LayoutUpdateState.Saving

        layoutStyleSaveJob = viewModelScope.launch {
            try {
                val writtenLayoutStyle =
                    withContext(Dispatchers.IO) {
                        styleWriteMutex.withLock {
                            val latestLayoutStyle =
                                _postcard.value?.layoutStyle
                                    ?: return@withLock null
                            repository
                                .updatePostcardLayoutStyle(
                                    id = currentPostcard.id,
                                    layoutStyle = latestLayoutStyle
                                )
                            latestLayoutStyle
                        }
                    }

                if (writtenLayoutStyle != null) {
                    _postcard.value =
                        _postcard.value?.copy(
                            layoutStyle = writtenLayoutStyle
                        )
                }

                _layoutUpdateState.value =
                    LayoutUpdateState.Success
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                if (_postcard.value?.layoutStyle == normalizedLayoutStyle) {
                    _postcard.value =
                        _postcard.value?.copy(
                            layoutStyle = previousLayoutStyle
                        )
                }
                _layoutUpdateState.value =
                    LayoutUpdateState.Error(
                        exception.message
                            ?: "레이아웃을 저장하지 못했어."
                    )
            }
        }
    }

    fun setMessageTextScalePreview(
        scale: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        _postcard.value =
            currentPostcard.copy(
                messageTextScale =
                    scale.coerceIn(0.6f, 1.4f)
            )
    }

    fun saveMessageTextScale(
        scale: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return
        val previousScale =
            currentPostcard.messageTextScale
        val normalizedScale =
            scale.coerceIn(0.6f, 1.4f)

        _postcard.value =
            currentPostcard.copy(
                messageTextScale = normalizedScale
            )

        messageTextScaleSaveJob?.cancel()
        messageTextScaleSaveJob =
            viewModelScope.launch {
                try {
                    val writtenScale =
                        withContext(Dispatchers.IO) {
                            styleWriteMutex.withLock {
                                // 다른 스타일 저장과의 경합 방지: 이 순간
                                // _postcard.value에 남아있는 값을 다시 읽어서
                                // 쓴다(호출 당시 캡처한 normalizedScale이
                                // 아니라) — 그 사이 더 최신 조작이 반영됐다면
                                // 그 값을 그대로 유지하고, 재확인(reconfirm)도
                                // 이 값 기준으로 해야 최신 값을 되돌리지 않는다.
                                val latestScale =
                                    _postcard.value?.messageTextScale
                                        ?: return@withLock null
                                repository
                                    .updatePostcardMessageTextScale(
                                        id = currentPostcard.id,
                                        messageTextScale =
                                            latestScale
                                    )
                                latestScale
                            }
                        }

                    if (writtenScale != null) {
                        _postcard.value =
                            _postcard.value?.copy(
                                messageTextScale = writtenScale
                            )
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    if (_postcard.value?.messageTextScale == normalizedScale) {
                        _postcard.value =
                            _postcard.value?.copy(
                                messageTextScale = previousScale
                            )
                    }
                    _textScaleSaveErrors.trySend(
                        "글귀 크기를 저장하지 못했어."
                    )
                }
            }
    }

    /** 156일차: 세기 슬라이더를 움직이는 동안 화면에만 보여 준다(엽서 상태·Room·내보내기에는 안 섞임). */
    fun previewBackgroundPatternDensity(
        density: Float
    ) {
        if (_postcard.value == null) return
        _backgroundPreview.value =
            (_backgroundPreview.value ?: BackgroundPreview())
                .copy(density = density.coerceIn(0.7f, 1.5f))
    }

    /** 세기 슬라이더에서 손을 뗐을 때 한 번 확정한다(드래그 한 번 = 되돌리기 기록 하나). */
    fun commitBackgroundPatternDensity(
        density: Float
    ) {
        val current = currentBackgroundState() ?: return
        _backgroundPreview.value = _backgroundPreview.value?.copy(density = null)?.takeUnless { it.colorArgb == null }
        commitBackgroundState(
            current.copy(density = density.coerceIn(0.7f, 1.5f)),
            "무늬 세기를 저장하지 못했어."
        )
    }

    fun setStampPhotoScalePreview(
        scale: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        _postcard.value =
            currentPostcard.copy(
                stampPhotoScale =
                    scale.coerceIn(0.7f, 1.3f)
            )
    }

    fun saveStampPhotoScale(
        scale: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return
        val previousScale =
            currentPostcard.stampPhotoScale
        val normalizedScale =
            scale.coerceIn(0.7f, 1.3f)

        _postcard.value =
            currentPostcard.copy(
                stampPhotoScale = normalizedScale
            )

        stampPhotoScaleSaveJob?.cancel()
        stampPhotoScaleSaveJob =
            viewModelScope.launch {
                try {
                    val writtenScale =
                        withContext(Dispatchers.IO) {
                            styleWriteMutex.withLock {
                                val latestScale =
                                    _postcard.value?.stampPhotoScale
                                        ?: return@withLock null
                                repository
                                    .updatePostcardStampPhotoScale(
                                        id = currentPostcard.id,
                                        stampPhotoScale =
                                            latestScale
                                    )
                                latestScale
                            }
                        }

                    if (writtenScale != null) {
                        _postcard.value =
                            _postcard.value?.copy(
                                stampPhotoScale = writtenScale
                            )
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    if (_postcard.value?.stampPhotoScale == normalizedScale) {
                        _postcard.value =
                            _postcard.value?.copy(
                                stampPhotoScale = previousScale
                            )
                    }
                    _textScaleSaveErrors.trySend(
                        "사진 크기를 저장하지 못했어."
                    )
                }
            }
    }

    fun setPolaroidPhotoScalePreview(
        scale: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        _postcard.value =
            currentPostcard.copy(
                polaroidPhotoScale =
                    scale.coerceIn(0.75f, 1.05f)
            )
    }

    fun savePolaroidPhotoScale(
        scale: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return
        val previousScale =
            currentPostcard.polaroidPhotoScale
        val normalizedScale =
            scale.coerceIn(0.75f, 1.05f)

        _postcard.value =
            currentPostcard.copy(
                polaroidPhotoScale = normalizedScale
            )

        polaroidPhotoScaleSaveJob?.cancel()
        polaroidPhotoScaleSaveJob =
            viewModelScope.launch {
                try {
                    val writtenScale =
                        withContext(Dispatchers.IO) {
                            styleWriteMutex.withLock {
                                val latestScale =
                                    _postcard.value?.polaroidPhotoScale
                                        ?: return@withLock null
                                repository
                                    .updatePostcardPolaroidPhotoScale(
                                        id = currentPostcard.id,
                                        polaroidPhotoScale =
                                            latestScale
                                    )
                                latestScale
                            }
                        }

                    if (writtenScale != null) {
                        _postcard.value =
                            _postcard.value?.copy(
                                polaroidPhotoScale = writtenScale
                            )
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    if (_postcard.value?.polaroidPhotoScale == normalizedScale) {
                        _postcard.value =
                            _postcard.value?.copy(
                                polaroidPhotoScale = previousScale
                            )
                    }
                    _textScaleSaveErrors.trySend(
                        "사진 크기를 저장하지 못했어."
                    )
                }
            }
    }

    fun setPhotoEdgeBlurPreview(
        edgeBlur: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        _postcard.value =
            currentPostcard.copy(
                photoEdgeBlur =
                    edgeBlur.coerceIn(0f, 1f)
            )
    }

    fun savePhotoEdgeBlur(
        edgeBlur: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return
        val previousEdgeBlur =
            currentPostcard.photoEdgeBlur
        val normalizedEdgeBlur =
            edgeBlur.coerceIn(0f, 1f)

        _postcard.value =
            currentPostcard.copy(
                photoEdgeBlur = normalizedEdgeBlur
            )

        photoEdgeBlurSaveJob?.cancel()
        photoEdgeBlurSaveJob =
            viewModelScope.launch {
                try {
                    val writtenEdgeBlur =
                        withContext(Dispatchers.IO) {
                            styleWriteMutex.withLock {
                                val latestEdgeBlur =
                                    _postcard.value?.photoEdgeBlur
                                        ?: return@withLock null
                                repository
                                    .updatePostcardPhotoEdgeBlur(
                                        id = currentPostcard.id,
                                        photoEdgeBlur =
                                            latestEdgeBlur
                                    )
                                latestEdgeBlur
                            }
                        }

                    if (writtenEdgeBlur != null) {
                        _postcard.value =
                            _postcard.value?.copy(
                                photoEdgeBlur = writtenEdgeBlur
                            )
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    if (_postcard.value?.photoEdgeBlur == normalizedEdgeBlur) {
                        _postcard.value =
                            _postcard.value?.copy(
                                photoEdgeBlur = previousEdgeBlur
                            )
                    }
                    _textScaleSaveErrors.trySend(
                        "가장자리 블러를 저장하지 못했어."
                    )
                }
            }
    }

    fun setStampPhotoOffsetPreview(
        offsetX: Float,
        offsetY: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        _postcard.value =
            currentPostcard.copy(
                stampPhotoOffsetX = offsetX.coerceIn(-1f, 1f),
                stampPhotoOffsetY = offsetY.coerceIn(-1f, 1f)
            )
    }

    fun saveStampPhotoOffset(
        offsetX: Float,
        offsetY: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return
        val previousOffsetX =
            currentPostcard.stampPhotoOffsetX
        val previousOffsetY =
            currentPostcard.stampPhotoOffsetY
        val normalizedOffsetX =
            offsetX.coerceIn(-1f, 1f)
        val normalizedOffsetY =
            offsetY.coerceIn(-1f, 1f)

        _postcard.value =
            currentPostcard.copy(
                stampPhotoOffsetX = normalizedOffsetX,
                stampPhotoOffsetY = normalizedOffsetY
            )

        stampPhotoOffsetSaveJob?.cancel()
        stampPhotoOffsetSaveJob =
            viewModelScope.launch {
                try {
                    val written =
                        withContext(Dispatchers.IO) {
                            styleWriteMutex.withLock {
                                val latest =
                                    _postcard.value
                                        ?: return@withLock null
                                repository
                                    .updatePostcardStampPhotoOffset(
                                        id = currentPostcard.id,
                                        stampPhotoOffsetX = latest.stampPhotoOffsetX,
                                        stampPhotoOffsetY = latest.stampPhotoOffsetY
                                    )
                                latest.stampPhotoOffsetX to latest.stampPhotoOffsetY
                            }
                        }

                    if (written != null) {
                        _postcard.value =
                            _postcard.value?.copy(
                                stampPhotoOffsetX = written.first,
                                stampPhotoOffsetY = written.second
                            )
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    if (
                        _postcard.value?.stampPhotoOffsetX == normalizedOffsetX &&
                        _postcard.value?.stampPhotoOffsetY == normalizedOffsetY
                    ) {
                        _postcard.value =
                            _postcard.value?.copy(
                                stampPhotoOffsetX = previousOffsetX,
                                stampPhotoOffsetY = previousOffsetY
                            )
                    }
                    _textScaleSaveErrors.trySend(
                        "사진 위치를 저장하지 못했어."
                    )
                }
            }
    }

    fun setPolaroidPhotoOffsetPreview(
        offsetX: Float,
        offsetY: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        _postcard.value =
            currentPostcard.copy(
                polaroidPhotoOffsetX = offsetX.coerceIn(-1f, 1f),
                polaroidPhotoOffsetY = offsetY.coerceIn(-1f, 1f)
            )
    }

    fun savePolaroidPhotoOffset(
        offsetX: Float,
        offsetY: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return
        val previousOffsetX =
            currentPostcard.polaroidPhotoOffsetX
        val previousOffsetY =
            currentPostcard.polaroidPhotoOffsetY
        val normalizedOffsetX =
            offsetX.coerceIn(-1f, 1f)
        val normalizedOffsetY =
            offsetY.coerceIn(-1f, 1f)

        _postcard.value =
            currentPostcard.copy(
                polaroidPhotoOffsetX = normalizedOffsetX,
                polaroidPhotoOffsetY = normalizedOffsetY
            )

        polaroidPhotoOffsetSaveJob?.cancel()
        polaroidPhotoOffsetSaveJob =
            viewModelScope.launch {
                try {
                    val written =
                        withContext(Dispatchers.IO) {
                            styleWriteMutex.withLock {
                                val latest =
                                    _postcard.value
                                        ?: return@withLock null
                                repository
                                    .updatePostcardPolaroidPhotoOffset(
                                        id = currentPostcard.id,
                                        polaroidPhotoOffsetX = latest.polaroidPhotoOffsetX,
                                        polaroidPhotoOffsetY = latest.polaroidPhotoOffsetY
                                    )
                                latest.polaroidPhotoOffsetX to latest.polaroidPhotoOffsetY
                            }
                        }

                    if (written != null) {
                        _postcard.value =
                            _postcard.value?.copy(
                                polaroidPhotoOffsetX = written.first,
                                polaroidPhotoOffsetY = written.second
                            )
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    if (
                        _postcard.value?.polaroidPhotoOffsetX == normalizedOffsetX &&
                        _postcard.value?.polaroidPhotoOffsetY == normalizedOffsetY
                    ) {
                        _postcard.value =
                            _postcard.value?.copy(
                                polaroidPhotoOffsetX = previousOffsetX,
                                polaroidPhotoOffsetY = previousOffsetY
                            )
                    }
                    _textScaleSaveErrors.trySend(
                        "사진 위치를 저장하지 못했어."
                    )
                }
            }
    }

    fun setTapedFilmPhotoOffsetPreview(
        offsetX: Float,
        offsetY: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        _postcard.value =
            currentPostcard.copy(
                tapedFilmPhotoOffsetX = offsetX.coerceIn(-1f, 1f),
                tapedFilmPhotoOffsetY = offsetY.coerceIn(-1f, 1f)
            )
    }

    fun saveTapedFilmPhotoOffset(
        offsetX: Float,
        offsetY: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return
        val previousOffsetX =
            currentPostcard.tapedFilmPhotoOffsetX
        val previousOffsetY =
            currentPostcard.tapedFilmPhotoOffsetY
        val normalizedOffsetX =
            offsetX.coerceIn(-1f, 1f)
        val normalizedOffsetY =
            offsetY.coerceIn(-1f, 1f)

        _postcard.value =
            currentPostcard.copy(
                tapedFilmPhotoOffsetX = normalizedOffsetX,
                tapedFilmPhotoOffsetY = normalizedOffsetY
            )

        tapedFilmPhotoOffsetSaveJob?.cancel()
        tapedFilmPhotoOffsetSaveJob =
            viewModelScope.launch {
                try {
                    val written =
                        withContext(Dispatchers.IO) {
                            styleWriteMutex.withLock {
                                val latest =
                                    _postcard.value
                                        ?: return@withLock null
                                repository
                                    .updatePostcardTapedFilmPhotoOffset(
                                        id = currentPostcard.id,
                                        tapedFilmPhotoOffsetX = latest.tapedFilmPhotoOffsetX,
                                        tapedFilmPhotoOffsetY = latest.tapedFilmPhotoOffsetY
                                    )
                                latest.tapedFilmPhotoOffsetX to latest.tapedFilmPhotoOffsetY
                            }
                        }

                    if (written != null) {
                        _postcard.value =
                            _postcard.value?.copy(
                                tapedFilmPhotoOffsetX = written.first,
                                tapedFilmPhotoOffsetY = written.second
                            )
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    if (
                        _postcard.value?.tapedFilmPhotoOffsetX == normalizedOffsetX &&
                        _postcard.value?.tapedFilmPhotoOffsetY == normalizedOffsetY
                    ) {
                        _postcard.value =
                            _postcard.value?.copy(
                                tapedFilmPhotoOffsetX = previousOffsetX,
                                tapedFilmPhotoOffsetY = previousOffsetY
                            )
                    }
                    _textScaleSaveErrors.trySend(
                        "사진 위치를 저장하지 못했어."
                    )
                }
            }
    }

    fun setStampPhotoZoomPreview(
        zoom: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        _postcard.value =
            currentPostcard.copy(
                stampPhotoZoom = zoom.coerceIn(1f, 3f)
            )
    }

    fun saveStampPhotoZoom(
        zoom: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return
        val previousZoom =
            currentPostcard.stampPhotoZoom
        val normalizedZoom =
            zoom.coerceIn(1f, 3f)

        _postcard.value =
            currentPostcard.copy(
                stampPhotoZoom = normalizedZoom
            )

        stampPhotoZoomSaveJob?.cancel()
        stampPhotoZoomSaveJob =
            viewModelScope.launch {
                try {
                    val writtenZoom =
                        withContext(Dispatchers.IO) {
                            styleWriteMutex.withLock {
                                val latestZoom =
                                    _postcard.value?.stampPhotoZoom
                                        ?: return@withLock null
                                repository
                                    .updatePostcardStampPhotoZoom(
                                        id = currentPostcard.id,
                                        stampPhotoZoom = latestZoom
                                    )
                                latestZoom
                            }
                        }

                    if (writtenZoom != null) {
                        _postcard.value =
                            _postcard.value?.copy(
                                stampPhotoZoom = writtenZoom
                            )
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    if (_postcard.value?.stampPhotoZoom == normalizedZoom) {
                        _postcard.value =
                            _postcard.value?.copy(
                                stampPhotoZoom = previousZoom
                            )
                    }
                    _textScaleSaveErrors.trySend(
                        "사진 확대 배율을 저장하지 못했어."
                    )
                }
            }
    }

    fun setPolaroidPhotoZoomPreview(
        zoom: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        _postcard.value =
            currentPostcard.copy(
                polaroidPhotoZoom = zoom.coerceIn(1f, 3f)
            )
    }

    fun savePolaroidPhotoZoom(
        zoom: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return
        val previousZoom =
            currentPostcard.polaroidPhotoZoom
        val normalizedZoom =
            zoom.coerceIn(1f, 3f)

        _postcard.value =
            currentPostcard.copy(
                polaroidPhotoZoom = normalizedZoom
            )

        polaroidPhotoZoomSaveJob?.cancel()
        polaroidPhotoZoomSaveJob =
            viewModelScope.launch {
                try {
                    val writtenZoom =
                        withContext(Dispatchers.IO) {
                            styleWriteMutex.withLock {
                                val latestZoom =
                                    _postcard.value?.polaroidPhotoZoom
                                        ?: return@withLock null
                                repository
                                    .updatePostcardPolaroidPhotoZoom(
                                        id = currentPostcard.id,
                                        polaroidPhotoZoom = latestZoom
                                    )
                                latestZoom
                            }
                        }

                    if (writtenZoom != null) {
                        _postcard.value =
                            _postcard.value?.copy(
                                polaroidPhotoZoom = writtenZoom
                            )
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    if (_postcard.value?.polaroidPhotoZoom == normalizedZoom) {
                        _postcard.value =
                            _postcard.value?.copy(
                                polaroidPhotoZoom = previousZoom
                            )
                    }
                    _textScaleSaveErrors.trySend(
                        "사진 확대 배율을 저장하지 못했어."
                    )
                }
            }
    }

    fun setTapedFilmPhotoZoomPreview(
        zoom: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        _postcard.value =
            currentPostcard.copy(
                tapedFilmPhotoZoom = zoom.coerceIn(1f, 3f)
            )
    }

    fun saveTapedFilmPhotoZoom(
        zoom: Float
    ) {
        val currentPostcard =
            _postcard.value
                ?: return
        val previousZoom =
            currentPostcard.tapedFilmPhotoZoom
        val normalizedZoom =
            zoom.coerceIn(1f, 3f)

        _postcard.value =
            currentPostcard.copy(
                tapedFilmPhotoZoom = normalizedZoom
            )

        tapedFilmPhotoZoomSaveJob?.cancel()
        tapedFilmPhotoZoomSaveJob =
            viewModelScope.launch {
                try {
                    val writtenZoom =
                        withContext(Dispatchers.IO) {
                            styleWriteMutex.withLock {
                                val latestZoom =
                                    _postcard.value?.tapedFilmPhotoZoom
                                        ?: return@withLock null
                                repository
                                    .updatePostcardTapedFilmPhotoZoom(
                                        id = currentPostcard.id,
                                        tapedFilmPhotoZoom = latestZoom
                                    )
                                latestZoom
                            }
                        }

                    if (writtenZoom != null) {
                        _postcard.value =
                            _postcard.value?.copy(
                                tapedFilmPhotoZoom = writtenZoom
                            )
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    if (_postcard.value?.tapedFilmPhotoZoom == normalizedZoom) {
                        _postcard.value =
                            _postcard.value?.copy(
                                tapedFilmPhotoZoom = previousZoom
                            )
                    }
                    _textScaleSaveErrors.trySend(
                        "사진 확대 배율을 저장하지 못했어."
                    )
                }
            }
    }

    /**
     * 직접 고르기(HSV) 창의 실시간 저장. 기존처럼 바꿀 때마다 저장하고, 창을 한 번 열었다 닫는
     * 동안의 변경은 되돌리기 기록 하나로 묶는다([beginBackgroundColorDialog]~[endBackgroundColorDialog]).
     * 창 밖에서 불리면 한 번 = 기록 하나다.
     */
    fun updateBackgroundColor(
        backgroundColorArgb: Long
    ) {
        val currentPostcard =
            _postcard.value
                ?: return
        val current = currentBackgroundState() ?: return
        if (backgroundColorArgb == current.colorArgb) return
        _backgroundPreview.value = null
        val session = backgroundColorDialogSession
        val checkpoint: BackgroundEditHistory.Checkpoint?
        if (session != null) {
            checkpoint = null
            if (!session.recorded) {
                backgroundHistory.record(current)
                session.recorded = true
            }
        } else {
            checkpoint = backgroundHistory.checkpoint()
            backgroundHistory.record(current)
        }
        _postcard.value =
            currentPostcard.copy(
                backgroundColorArgb = backgroundColorArgb
            )
        updateBackgroundHistoryAvailability()
        launchBackgroundSave(
            postcardId = currentPostcard.id,
            rollback = checkpoint,
            errorMessage = "배경색을 저장하지 못했어."
        )
    }

    /** 직접 고르기 창을 열 때. 이번 창에서 바뀐 색은 기록 하나로 묶인다. */
    fun beginBackgroundColorDialog() {
        _backgroundPreview.value = null
        backgroundColorDialogSession = BackgroundColorDialogSession()
    }

    /** 직접 고르기 창을 닫을 때. 결국 처음 색으로 돌아왔다면 빈 기록을 남기지 않는다. */
    fun endBackgroundColorDialog() {
        val session = backgroundColorDialogSession ?: return
        backgroundColorDialogSession = null
        if (session.recorded) {
            currentBackgroundState()?.let { backgroundHistory.dropTopIfEquals(it) }
            updateBackgroundHistoryAvailability()
        }
    }

    /** 색 바를 끄는 동안 화면에만 보여 준다. Room·되돌리기 기록·내보내기에는 아무것도 남기지 않는다. */
    fun previewBackgroundColor(
        backgroundColorArgb: Long
    ) {
        if (_postcard.value == null) return
        _backgroundPreview.value =
            (_backgroundPreview.value ?: BackgroundPreview())
                .copy(colorArgb = backgroundColorArgb)
    }

    /**
     * 색 바에서 손을 뗐거나(드래그 한 번) 눌렀을 때, 사진 색을 골랐을 때 한 번 확정한다.
     * 확정값과 같으면 저장도 기록도 하지 않는다.
     */
    fun commitBackgroundColor(
        backgroundColorArgb: Long
    ) {
        val current = currentBackgroundState() ?: return
        _backgroundPreview.value = _backgroundPreview.value?.copy(colorArgb = null)?.takeUnless { it.density == null }
        commitBackgroundState(
            current.copy(colorArgb = backgroundColorArgb),
            "배경색을 저장하지 못했어."
        )
    }

    /** 157일차 I: 작성 중 그림을 기억한다(빈 그림이면 지운다). 저장하지 않는다. */
    internal fun updateHandDrawnDraft(motif: HandDrawnPatternMotif?) {
        if (_postcard.value == null) return
        _handDrawnDraft.value = motif?.takeUnless { it.isEmpty }
    }

    internal fun dismissHandDrawnNotice() {
        _handDrawnNotice.value = null
    }

    /**
     * 157일차 I: 그린 무늬를 이 엽서의 확정 배경으로 쓴다. 순서: (1) 이 엽서 소유 사본 파일을 원자적으로
     * 쓰고 (2) 성공하면 배경 확정(HAND:<해시>, 지금 세기 그대로 — 되돌리기 기록 하나)을 저장하고
     * (3) [keep]이면 그다음에 보관함에 등록한다. 엽서 적용이 실패하면 보관하지 않고 작성 중 그림을 남긴다.
     * 보관만 실패하면 엽서 무늬는 그대로 두고 다시 보관할 수 있게 안내한다.
     */
    internal fun applyHandDrawnPattern(motif: HandDrawnPatternMotif, keep: Boolean) {
        val postcardId = _postcard.value?.id ?: return
        if (_handDrawnApplying.value) return
        val normalized = HandDrawnPatternCodec.normalize(motif)
        if (normalized.isEmpty || !HandDrawnPatternCodec.fitsLimits(normalized)) return
        _handDrawnApplying.value = true
        _handDrawnNotice.value = null
        viewModelScope.launch {
            val hash = writeHandDrawnCopy(postcardId, normalized)
            commitHandDrawnPattern(postcardId, hash, normalized) { saved ->
                // null = 더 새 배경 저장에 밀림: 결과를 단정하지 않고 작성 중 그림을 남긴다.
                if (saved == null) return@commitHandDrawnPattern
                if (!saved) {
                    _handDrawnNotice.value = HandDrawnPatternNotice("엽서에 깔지 못했어. 그린 무늬는 그대로 있어.")
                    return@commitHandDrawnPattern
                }
                // 저장 중 다른 엽서로 옮겼다면 그 엽서의 작성 중 그림·창은 건드리지 않는다(보관 요청은 그대로 처리).
                if (_postcard.value?.id == postcardId) {
                    _handDrawnDraft.value = null
                    _handDrawnAppliedCount.value++
                }
                if (keep) stashHandDrawnPattern(normalized)
            }
        }
    }

    /** 157일차 I: 보관함 무늬를 이 엽서에 쓴다 — 보관함 파일을 가리키지 않고 이 엽서 소유 사본을 새로 쓴다. */
    internal fun useStashedHandDrawnPattern(hash: String) {
        val postcardId = _postcard.value?.id ?: return
        if (_handDrawnApplying.value) return
        if (HandDrawnPatternCodec.hashOf(_postcard.value?.backgroundPattern.orEmpty()) == hash) return
        _handDrawnApplying.value = true
        _handDrawnNotice.value = null
        viewModelScope.launch {
            val motif = _handDrawnPatterns.value[hash]?.motif
                ?: (withContext(Dispatchers.IO) { HandDrawnPatternStashStorage.readMotif(context.filesDir, hash) }
                    as? HandDrawnPatternReadResult.Loaded)?.pattern?.motif
            val copied = motif?.let { writeHandDrawnCopy(postcardId, it) }?.takeIf { it == hash }
            commitHandDrawnPattern(postcardId, copied, motif) { saved ->
                if (saved == false) _handDrawnNotice.value = HandDrawnPatternNotice("엽서에 깔지 못했어.")
            }
        }
    }

    /** 157일차 I: 보관함에서만 지운다. 이미 깐 엽서의 사본·Room 값은 건드리지 않는다. */
    internal fun removeStashedHandDrawnPattern(hash: String) {
        viewModelScope.launch {
            val removed = withContext(Dispatchers.IO) { HandDrawnPatternStashStorage.remove(context.filesDir, hash) }
            refreshHandDrawnStash()
            _handDrawnNotice.value = HandDrawnPatternNotice(
                if (removed) "보관함에서 지웠어. 엽서에 깐 무늬는 그대로야." else "보관함에서 지우지 못했어."
            )
        }
    }

    internal fun retryStashHandDrawnPattern() {
        val motif = _handDrawnNotice.value?.retryStash ?: return
        _handDrawnNotice.value = null
        stashHandDrawnPattern(motif)
    }

    private suspend fun writeHandDrawnCopy(postcardId: Long, motif: HandDrawnPatternMotif): String? =
        try {
            withContext(Dispatchers.IO) { HandDrawnPatternStorage.write(context.filesDir, postcardId, motif) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    /** 파일이 준비된 뒤에만 포인터를 확정한다. 파일이 없거나 엽서가 바뀌었으면 저장하지 않는다. */
    private fun commitHandDrawnPattern(
        postcardId: Long,
        hash: String?,
        motif: HandDrawnPatternMotif?,
        onResult: (Boolean?) -> Unit
    ) {
        if (_postcard.value?.id != postcardId) {
            _handDrawnApplying.value = false
            return
        }
        if (hash == null || motif == null) {
            _handDrawnApplying.value = false
            onResult(false)
            return
        }
        rememberHandDrawnPattern(ResolvedHandDrawnPattern(hash, HandDrawnPatternCodec.normalize(motif)))
        val current = currentBackgroundState() ?: run {
            _handDrawnApplying.value = false
            return
        }
        val launched = commitBackgroundState(
            current.copy(pattern = HandDrawnPatternCodec.reference(hash)),
            "무늬를 저장하지 못했어."
        ) { saved ->
            _handDrawnApplying.value = false
            onResult(saved)
        }
        if (!launched) {
            _handDrawnApplying.value = false
            onResult(true)
        }
    }

    private fun stashHandDrawnPattern(motif: HandDrawnPatternMotif) {
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { HandDrawnPatternStashStorage.stash(context.filesDir, motif) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                HandDrawnPatternStashResult.Failed
            }
            refreshHandDrawnStash()
            _handDrawnNotice.value = when (result) {
                is HandDrawnPatternStashResult.Saved -> null
                is HandDrawnPatternStashResult.Duplicate -> HandDrawnPatternNotice("이미 보관한 무늬야.")
                HandDrawnPatternStashResult.Full ->
                    HandDrawnPatternNotice("보관함이 꽉 찼어(${HandDrawnPatternStashStorage.MAX}개). 엽서에는 깔았어.")
                HandDrawnPatternStashResult.Failed ->
                    HandDrawnPatternNotice("보관하지 못했어. 엽서에는 깔았어.", retryStash = motif)
            }
        }
    }

    private fun rememberHandDrawnPattern(pattern: ResolvedHandDrawnPattern) {
        if (_handDrawnPatterns.value[pattern.hash] == pattern) return
        _handDrawnPatterns.value = _handDrawnPatterns.value + (pattern.hash to pattern)
    }

    /** 보관함 목록과 그 무늬들을 다시 읽는다. 읽지 못한 항목은 그리지 않을 뿐 목록을 바꾸지 않는다. */
    private suspend fun refreshHandDrawnStash() {
        val generation = handDrawnLoadGeneration
        val (snapshot, loaded) = withContext(Dispatchers.IO) {
            val snap = HandDrawnPatternStashStorage.read(context.filesDir)
            snap to snap.entries.mapNotNull {
                (HandDrawnPatternStashStorage.readMotif(context.filesDir, it.hash) as? HandDrawnPatternReadResult.Loaded)?.pattern
            }
        }
        if (generation != handDrawnLoadGeneration) return
        _handDrawnStash.value = snapshot
        loaded.forEach(::rememberHandDrawnPattern)
        if (!snapshot.writable) {
            _handDrawnNotice.value = HandDrawnPatternNotice("보관함을 읽지 못했어. 기존 자료를 보호하려고 변경을 멈췄어.")
        }
    }

    /**
     * 현재 확정 무늬가 HAND:<해시>인데 아직 내용을 모르면 이 엽서 사본 파일에서 읽는다(엽서 열기·되돌리기·
     * 다시 실행). 없거나 손상됐으면 안내만 하고 Room 참조는 그대로 둔다.
     */
    private fun ensureHandDrawnPatternLoaded() {
        val postcard = _postcard.value ?: return
        val hash = HandDrawnPatternCodec.hashOf(postcard.backgroundPattern) ?: return
        if (_handDrawnPatterns.value.containsKey(hash)) return
        val generation = handDrawnLoadGeneration
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { HandDrawnPatternStorage.read(context.filesDir, postcard.id, hash) }
            if (generation != handDrawnLoadGeneration || _postcard.value?.id != postcard.id) return@launch
            when (result) {
                is HandDrawnPatternReadResult.Loaded -> rememberHandDrawnPattern(result.pattern)
                HandDrawnPatternReadResult.Missing ->
                    _handDrawnNotice.value = HandDrawnPatternNotice("무늬 파일을 찾지 못했어. 엽서 기록은 그대로 두었어.")
                HandDrawnPatternReadResult.Corrupt ->
                    _handDrawnNotice.value = HandDrawnPatternNotice("무늬 파일이 손상됐어. 엽서 기록은 그대로 두었어.")
            }
        }
    }

    /** 제스처 취소·탭 이동·화면 이탈 때 임시 값을 버린다. 확정값은 처음부터 바뀌지 않았다. */
    fun cancelBackgroundPreview() {
        _backgroundPreview.value = null
    }

    fun undoBackgroundChange() {
        val currentPostcard = _postcard.value ?: return
        val current = currentBackgroundState() ?: return
        _backgroundPreview.value = null
        val checkpoint = backgroundHistory.checkpoint()
        val previous = backgroundHistory.undo(current) ?: return
        applyBackgroundState(previous)
        updateBackgroundHistoryAvailability()
        launchBackgroundSave(currentPostcard.id, checkpoint, "배경을 되돌리지 못했어.")
    }

    fun redoBackgroundChange() {
        val currentPostcard = _postcard.value ?: return
        val current = currentBackgroundState() ?: return
        _backgroundPreview.value = null
        val checkpoint = backgroundHistory.checkpoint()
        val next = backgroundHistory.redo(current) ?: return
        applyBackgroundState(next)
        updateBackgroundHistoryAvailability()
        launchBackgroundSave(currentPostcard.id, checkpoint, "배경을 다시 적용하지 못했어.")
    }

    private fun persistedBackgroundFor(postcardId: Long): BackgroundState? =
        persistedBackground?.takeIf { it.postcardId == postcardId }?.state

    /** 같은 엽서의 기준값일 때만 갱신한다(엽서가 바뀐 뒤 늦게 끝난 이전 엽서 저장은 무시). */
    private fun markBackgroundPersisted(postcardId: Long, state: BackgroundState) {
        synchronized(persistedBackgroundLock) {
            if (persistedBackground?.postcardId == postcardId) {
                persistedBackground = PersistedBackground(postcardId, state)
            }
        }
    }

    private fun currentBackgroundState(): BackgroundState? =
        _postcard.value?.let {
            BackgroundState(
                colorArgb = it.backgroundColorArgb,
                pattern = it.backgroundPattern,
                density = it.backgroundPatternDensity
            )
        }

    private fun applyBackgroundState(state: BackgroundState) {
        _postcard.value =
            _postcard.value?.copy(
                backgroundColorArgb = state.colorArgb,
                backgroundPattern = state.pattern,
                backgroundPatternDensity = state.density
            )
        ensureHandDrawnPatternLoaded()
    }

    private fun updateBackgroundHistoryAvailability() {
        _canUndoBackground.value = backgroundHistory.canUndo
        _canRedoBackground.value = backgroundHistory.canRedo
    }

    private fun clearBackgroundEditing() {
        backgroundHistory.clear()
        backgroundColorDialogSession = null
        _backgroundPreview.value = null
        _handDrawnDraft.value = null
        _handDrawnNotice.value = null
        _handDrawnApplying.value = false
        _handDrawnPatterns.value = emptyMap()
        handDrawnLoadGeneration++
        backgroundSaveGeneration++
        updateBackgroundHistoryAvailability()
    }

    /** 확정 한 번: 변경이 있을 때만 기록 하나를 남기고 저장한다. 실패하면 기록도 작업 전으로 돌아간다. */
    private fun commitBackgroundState(
        target: BackgroundState,
        errorMessage: String,
        onResult: ((Boolean?) -> Unit)? = null
    ): Boolean {
        val currentPostcard = _postcard.value ?: return false
        val current = currentBackgroundState() ?: return false
        if (target == current) return false
        val checkpoint = backgroundHistory.checkpoint()
        backgroundHistory.record(current)
        applyBackgroundState(target)
        updateBackgroundHistoryAvailability()
        launchBackgroundSave(currentPostcard.id, checkpoint, errorMessage, onResult)
        return true
    }

    /**
     * 배경 세 값(색·무늬·세기)의 유일한 저장 경로. 이전 저장 Job을 취소하고, 공유 styleWriteMutex
     * 안에서 그 순간의 확정 상태를 다시 읽어 세 값을 모두 쓴다 — 취소된 저장이 무엇을 썼든 마지막
     * 저장이 화면의 최종 확정 상태로 덮으므로 오래된 저장이 최신 값을 이기지 못한다.
     *
     * 157일차 I부터 네 칸(색·이미지 경로·무늬·세기)을 UPDATE 한 문장으로 쓰고, 성공하면 [persistedBackground]를
     * 갱신해 "Room에 실제로 있는 값"을 안다. 실패하면
     * (그 사이 더 새 저장이 없을 때만) 화면을 그 값으로 되돌리고, 확정 한 번에 해당하는 기록은
     * [rollback] 시점으로 되돌린다. 직접 고르기 창처럼 rollback이 없는 저장은 빈 기록만 정리한다.
     * updatePostcardBackground는 색과 이미지 경로를 한 쿼리로 함께 UPDATE하므로 경로도 이 순간의
     * 값을 그대로 되쓴다(경로를 고정값으로 넘기면 더 최신 경로를 지울 수 있다).
     */
    private fun launchBackgroundSave(
        postcardId: Long,
        rollback: BackgroundEditHistory.Checkpoint?,
        errorMessage: String,
        onResult: ((Boolean?) -> Unit)? = null
    ) {
        val generation = ++backgroundSaveGeneration
        _backgroundUpdateState.value =
            BackgroundUpdateState.Saving
        backgroundColorSaveJob?.cancel()
        backgroundColorSaveJob = viewModelScope.launch {
            try {
                var written = false
                withContext(Dispatchers.IO) {
                    styleWriteMutex.withLock {
                        val latest =
                            _postcard.value
                                ?.takeIf { it.id == postcardId }
                                ?: return@withLock
                        // 157일차 I: 네 칸을 UPDATE 한 문장으로 쓴다 — 실패하면 아무 칸도 바뀌지 않는다.
                        repository.updatePostcardBackgroundState(
                            id = postcardId,
                            backgroundColorArgb = latest.backgroundColorArgb,
                            backgroundImagePath = latest.backgroundImagePath,
                            backgroundPattern = latest.backgroundPattern,
                            backgroundPatternDensity = latest.backgroundPatternDensity
                        )
                        markBackgroundPersisted(
                            postcardId,
                            BackgroundState(latest.backgroundColorArgb, latest.backgroundPattern, latest.backgroundPatternDensity)
                        )
                        written = true
                    }
                }
                if (generation == backgroundSaveGeneration) {
                    _backgroundUpdateState.value =
                        BackgroundUpdateState.Success
                }
                // 쓰기 전에 엽서가 바뀌어 아무것도 쓰지 않았다면 결과를 단정하지 않는다(null).
                onResult?.invoke(if (written) true else null)
            } catch (exception: CancellationException) {
                // 더 새 저장에 밀려 취소됐다 — 결과는 그 저장이 정한다(알 수 없음 = null).
                onResult?.invoke(null)
                throw exception
            } catch (exception: Exception) {
                // 더 새 배경 저장이 이미 시작됐다면 그 저장이 최신 확정 상태를 쓰므로 여기서는 건드리지 않는다.
                if (generation == backgroundSaveGeneration && _postcard.value?.id == postcardId) {
                    persistedBackgroundFor(postcardId)?.let { applyBackgroundState(it) }
                    rollback?.let { backgroundHistory.restore(it) }
                    currentBackgroundState()?.let { state ->
                        if (backgroundHistory.dropTopIfEquals(state)) {
                            backgroundColorDialogSession?.recorded = false
                        }
                    }
                    updateBackgroundHistoryAvailability()
                    _backgroundUpdateState.value =
                        BackgroundUpdateState.Error(
                            exception.message
                                ?: errorMessage
                        )
                }
                onResult?.invoke(false)
            }
        }
    }

    fun extractBackgroundColorsFromPhoto() {
        val currentPostcard =
            _postcard.value
                ?: return

        _photoColorExtractionState.value =
            PhotoColorExtractionState.Extracting

        viewModelScope.launch {
            try {
                val colors = withContext(Dispatchers.IO) {
                    PhotoColorExtractor.extractColors(
                        currentPostcard.imagePath
                    )
                }

                _photoColorExtractionState.value =
                    if (colors.isEmpty()) {
                        PhotoColorExtractionState.Error(
                            "사진에서 색을 찾지 못했어."
                        )
                    } else {
                        PhotoColorExtractionState.Success(
                            colors
                        )
                    }
            } catch (exception: Exception) {
                _photoColorExtractionState.value =
                    PhotoColorExtractionState.Error(
                        exception.message
                            ?: "색을 추출하지 못했어."
                    )
            }
        }
    }

    /** 무늬 선택·해제. 세기 값은 건드리지 않아 "없음"에서도 이전 세기가 그대로 남는다. */
    fun updateBackgroundPattern(
        backgroundPattern: String
    ) {
        val current = currentBackgroundState() ?: return
        commitBackgroundState(
            current.copy(pattern = normalizeBackgroundPattern(backgroundPattern)),
            "배경 패턴을 저장하지 못했어."
        )
    }

    fun resetBackgroundUpdateState() {
        _backgroundUpdateState.value =
            BackgroundUpdateState.Idle
    }

    /**
     * 슬라이더 계열 저장(saveStampPhotoScale 등), 배경색·배경 패턴·폰트·
     * 레이아웃·날짜 형식 저장(updateBackgroundColor 등), 글귀 저장
     * (updateMessage), 뒷면 편지 저장(updateBackRecipientModifier,
     * updateBackMessage), 스티커·도장 확정 저장(saveEditsAndClearDraft)은
     * DetailScreen의 controlsEnabled가 확인하는 Saving 상태만으로는 뒤로
     * 가기를 막지 못한다 — 아이콘 뒤로 가기 버튼은 enabled=controlsEnabled로
     * 저장 중 클릭을 막지만, 시스템 back(BackHandler)은 이 플래그를 전혀
     * 확인하지 않아 저장이 실제 DAO/파일 쓰기에 닿기 전에도 화면을 나갈 수
     * 있다. 화면 이탈 직전 이 함수로 아직 끝나지 않은 저장들이 완료되기를
     * 기다린 뒤 navigation을 진행해야, ViewModelStore가 clear()되어
     * viewModelScope가 취소되기 전에 마지막 값이 Room/파일에 반영된다.
     * 각 Job은 실패를 자체적으로 롤백하고 CancellationException을 rethrow하므로
     * 여기서는 완료 여부만 기다리면 된다(join은 예외를 전파하지 않는다). 혹시
     * 모를 비정상적 지연으로 navigation이 무기한 멈추지 않도록 상한 시간을 둔다.
     *
     * **상한 시간의 의미**: 여기 있는 모든 상한 시간은 "얼마나 기다릴지"만
     * 제한하며 "저장을 취소할지"를 정하지 않는다. style-save Job들은
     * viewModelScope에 있으므로 join()을 끊어도 Job 자체는 취소되지 않는다.
     * 반면 초안 flush는 예전에 이 대기 coroutine 안에서 직접 실행돼
     * 상한 시간이 저장까지 함께 취소했고, debounce Job은 이미 cancel한
     * 뒤라 재시도하는 주체도 없어 사용자의 마지막 편집이 사라질 수 있었다.
     * 그래서 초안 flush만 exitSaveScope(ViewModel보다 오래 사는 scope)에서
     * 실행하고 여기서는 join만 기다린다
     * ([launchSaveAndAwaitWithUiTimeout] 참고).
     *
     * 마지막으로 stickerCleanupCandidates/maskingTapePhotoCleanupCandidates도
     * 여기서 함께 정리한다(awaitStickerCleanupSweep/
     * awaitMaskingTapePhotoCleanupSweep) — onCleared()는 viewModelScope가
     * 이미 취소된 뒤 호출되므로 그 안에서 정리를 시도하면 아무 파일도
     * 지워지지 않는다. 이 둘은 "이미 아무도 참조하지 않는 파일 삭제"라
     * 중간에 끊겨도 사용자 데이터가 사라지지 않으므로(다음 정리 기회에 다시
     * 후보가 된다) 위 저장들과 달리 상한 시간이 지나면 그대로 중단한다 —
     * 상한을 두지 않으면 파일시스템이 느릴 때 navigation이 무기한 멈춘다.
     *
     * draftAutosaveJob(초안 자동저장 debounce)은 위 style-save Job 목록과
     * 별개다 — flushDraftNow()가 ON_STOP(백그라운드 전환)에서 이미 하는
     * 것과 동일하게, 아직 debounce 대기 중인 초안 저장이 있으면 그 debounce를
     * 건너뛰고 즉시 persistDraftNow()를 실행한다. 단순히 draftAutosaveJob을
     * join()하면 남은 debounce 시간(최대 DRAFT_AUTOSAVE_DEBOUNCE_MS)만큼
     * 불필요하게 기다리게 되므로, 대신 flushDraftNow()와 같은 방식으로 즉시
     * 실행한다.
     */
    suspend fun awaitPendingStyleSaves() {
        val pendingJobs =
            listOfNotNull(
                messageTextScaleSaveJob,
                stampPhotoScaleSaveJob,
                polaroidPhotoScaleSaveJob,
                photoEdgeBlurSaveJob,
                stampPhotoOffsetSaveJob,
                polaroidPhotoOffsetSaveJob,
                tapedFilmPhotoOffsetSaveJob,
                stampPhotoZoomSaveJob,
                polaroidPhotoZoomSaveJob,
                tapedFilmPhotoZoomSaveJob,
                postcardDeleteJob,
                backgroundColorSaveJob,
                layoutStyleSaveJob,
                messageUpdateJob,
                backRecipientModifierSaveJob,
                backMessageSaveJob,
                backPostscriptSaveJob,
                confirmSaveJob
            ).filter { it.isActive }

        if (pendingJobs.isNotEmpty()) {
            withTimeoutOrNull(PENDING_STYLE_SAVE_TIMEOUT_MS.milliseconds) {
                pendingJobs.joinAll()
            }
        }

        if (draftAutosaveJob?.isActive == true) {
            draftAutosaveJob?.cancel()
            launchSaveAndAwaitWithUiTimeout(
                saveScope = exitSaveScope,
                timeoutMillis = PENDING_STYLE_SAVE_TIMEOUT_MS
            ) {
                persistDraftNow()
            }
        }

        withTimeoutOrNull(PENDING_STYLE_SAVE_TIMEOUT_MS.milliseconds) {
            awaitStickerCleanupSweep()
            awaitMaskingTapePhotoCleanupSweep()
        }
    }

    fun resetLayoutUpdateState() {
        _layoutUpdateState.value =
            LayoutUpdateState.Idle
    }

    @Suppress("SpellCheckingInspection")
    fun removeStickerBackground(
        stickerId: String,
        sourceUri: Uri
    ) {
        if (
            _stickerBackgroundRemovalState.value
                    is StickerBackgroundRemovalState.Removing
        ) {
            return
        }

        recordStickerSnapshotForUndo()

        _stickerBackgroundRemovalState.value =
            StickerBackgroundRemovalState.Removing(
                stickerId = stickerId,
                sourceUri = sourceUri
            )

        viewModelScope.launch {
            val result =
                runCatching {
                    val inputImage =
                        withContext(Dispatchers.IO) {
                            InputImage.fromFilePath(
                                context,
                                sourceUri
                            )
                        }

                    val foregroundBitmap =
                        getSubjectSegmenter()
                            .process(inputImage)
                            .awaitResult()
                            .foregroundBitmap
                            ?: throw IllegalStateException(
                                "\uBC30\uACBD \uC81C\uAC70 \uACB0\uACFC\uB97C \uB9CC\uB4E4\uC9C0 \uBABB\uD588\uC5B4."
                            )

                    try {
                        withContext(Dispatchers.IO) {
                            saveStickerForegroundBitmap(
                                foregroundBitmap
                            )
                        }
                    } finally {
                        if (!foregroundBitmap.isRecycled) {
                            foregroundBitmap.recycle()
                        }
                    }
                }

            result.fold(
                onSuccess = { resultUri ->
                    _stickerBackgroundRemovalState.value =
                        StickerBackgroundRemovalState.Success(
                            stickerId = stickerId,
                            sourceUri = sourceUri,
                            resultUri = resultUri
                        )
                },
                onFailure = { exception ->
                    if (exception is CancellationException) {
                        throw exception
                    }

                    _stickerBackgroundRemovalState.value =
                        StickerBackgroundRemovalState.Error(
                            stickerId = stickerId,
                            message = "\uBC30\uACBD \uC81C\uAC70\uB97C \uC900\uBE44\uD558\uC9C0 \uBABB\uD588\uC5B4. \uC7A0\uC2DC \uB4A4 \uB2E4\uC2DC \uC2DC\uB3C4\uD574\uC918."
                        )
                }
            )
        }
    }

    /**
     * 87일차 후속: 붙이기 전 조준 중인 사진의 배경제거. 아직 스티커가 아니므로
     * [removeStickerBackground]와 달리 undo·[stickerBackgroundRemovalState]를 건드리지
     * 않고, 결과 PNG(cache/photo_stickers/)와 핀셋이 집을 자리를 정할 불투명 표본점을
     * [onRemoved]로 넘긴다. 결과가 늦게 도착해 쓸 곳이 없으면 호출자가 정리한다.
     */
    fun removeAimStickerBackground(
        sourceUri: Uri,
        onRemoved: (resultUri: Uri, cutoutSilhouette: List<Offset>) -> Unit,
        onFailed: () -> Unit
    ) {
        viewModelScope.launch {
            val result =
                runCatching {
                    val inputImage =
                        withContext(Dispatchers.IO) {
                            InputImage.fromFilePath(
                                context,
                                sourceUri
                            )
                        }

                    val foregroundBitmap =
                        getSubjectSegmenter()
                            .process(inputImage)
                            .awaitResult()
                            .foregroundBitmap
                            ?: throw IllegalStateException(
                                "배경 제거 결과를 만들지 못했어."
                            )

                    try {
                        withContext(Dispatchers.IO) {
                            val silhouette =
                                photoStickerCutoutSilhouette(
                                    width = foregroundBitmap.width,
                                    height = foregroundBitmap.height
                                ) { x, y ->
                                    (foregroundBitmap.getPixel(x, y) ushr 24) >=
                                            PHOTO_STICKER_CUTOUT_ALPHA_THRESHOLD
                                }
                            saveStickerForegroundBitmap(foregroundBitmap) to silhouette
                        }
                    } finally {
                        if (!foregroundBitmap.isRecycled) {
                            foregroundBitmap.recycle()
                        }
                    }
                }

            result.fold(
                onSuccess = { (resultUri, silhouette) ->
                    onRemoved(resultUri, silhouette)
                },
                onFailure = { exception ->
                    if (exception is CancellationException) {
                        throw exception
                    }
                    onFailed()
                }
            )
        }
    }

    /** 이미 계산한 표본점(조준 중 배경제거 결과)을 붙인 스티커용으로 그대로 기억한다. */
    fun rememberStickerCutoutSilhouette(
        cutoutUri: Uri,
        cutoutSilhouette: List<Offset>
    ) {
        stickerCutoutSilhouetteLoads += cutoutUri
        _stickerCutoutSilhouettes.value += (cutoutUri to cutoutSilhouette)
    }

    /**
     * 누끼 스티커 그림을 줄여 읽어 불투명 표본점을 만든다(uri당 한 번). 파일은 읽기만 한다.
     * 결과는 [stickerCutoutSilhouettes]에 쌓이고, 읽기 실패는 빈 목록(느슨한 경계)이다.
     */
    fun loadStickerCutoutSilhouette(
        cutoutUri: Uri
    ) {
        if (!stickerCutoutSilhouetteLoads.add(cutoutUri)) return

        viewModelScope.launch {
            val silhouette =
                withContext(Dispatchers.IO) {
                    runCatching { decodeStickerCutoutSilhouette(cutoutUri) }
                        .getOrNull()
                        .orEmpty()
                }
            _stickerCutoutSilhouettes.value += (cutoutUri to silhouette)
        }
    }

    private fun decodeStickerCutoutSilhouette(
        cutoutUri: Uri
    ): List<Offset> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(cutoutUri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: return emptyList()
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return emptyList()

        var sampleSize = 1
        while (
            maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >=
            STICKER_CUTOUT_SILHOUETTE_DECODE_SIDE
        ) {
            sampleSize *= 2
        }
        val options =
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        val bitmap =
            context.contentResolver.openInputStream(cutoutUri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return emptyList()
        return try {
            photoStickerCutoutSilhouette(
                width = bitmap.width,
                height = bitmap.height
            ) { x, y ->
                (bitmap.getPixel(x, y) ushr 24) >= PHOTO_STICKER_CUTOUT_ALPHA_THRESHOLD
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun resetStickerBackgroundRemovalState() {
        _stickerBackgroundRemovalState.value =
            StickerBackgroundRemovalState.Idle
    }

    private fun uriToLocalStickerFile(
        uri: Uri
    ): File? =
        uri
            .takeIf { cachedUri ->
                cachedUri.scheme == "file"
            }
            ?.path
            ?.let { path ->
                File(path)
            }

    private fun deleteStickerCacheFile(
        file: File
    ) {
        val stickerCacheDir =
            File(
                context.cacheDir,
                "photo_stickers"
            )
        val stickerPersistDir =
            PostcardAssetDirectory.CONFIRMED_STICKER_BACKGROUNDS
                .root(context.filesDir)
        val targetFile =
            file.canonicalFile

        if (
            isInsideDirectory(stickerCacheDir, targetFile) ||
            isInsideDirectory(stickerPersistDir, targetFile)
        ) {
            targetFile.delete()
        }
    }

    fun deleteStickerCacheUri(
        uri: Uri?
    ) {
        val file =
            uri
                ?.let(::uriToLocalStickerFile)
                ?: return

        if (isStickerFileStillReferenced(uri)) {
            stickerCleanupCandidates.add(uri)
            return
        }

        stickerCleanupCandidates.remove(uri)

        viewModelScope.launch(Dispatchers.IO) {
            deleteStickerCacheFile(file)
        }
    }

    fun deleteStickerOriginalIfUnreferenced(
        uri: Uri?,
        remainingStickers: List<PhotoStickerItem>
    ) {
        if (uri != null && isStickerFileStillReferenced(uri)) {
            stickerCleanupCandidates.add(uri)
            return
        }

        if (uri != null) {
            stickerCleanupCandidates.remove(uri)
        }

        // 120일차: 확정 기준선도 남는 쪽에 넣는다(isStickerFileReferenced와 같은 이유).
        val reachableStickers =
            (
                remainingStickers +
                        confirmedStickersBaseline +
                        stickerUndoStack.flatMap { it.stickers } +
                        stickerRedoStack.flatMap { it.stickers }
                ).distinctBy { it.id }

        viewModelScope.launch(Dispatchers.IO) {
            PhotoStickerImageStorage
                .deleteOriginalIfUnreferenced(
                    context = context,
                    deletedUri = uri,
                    remainingStickers = reachableStickers
                )
        }
    }

    /**
     * 87일차: 촬영한 스티커 원본을 앱 저장소로 복사만 하고, 스티커는 만들지 않는다.
     * 복사가 끝나면 [onImported]로 원본 URI를 넘겨 조준(핀셋 붙이기)을 시작한다 —
     * 실제 스티커와 undo 기록은 핀셋이 닿는 순간 [addPlacedPhotoSticker]에서 한 번에 생긴다.
     */
    fun importCameraPhotoStickerOriginal(
        postcardId: Long,
        captureFile: File,
        onImported: (Uri) -> Unit
    ) {
        viewModelScope.launch {
            val originalUri =
                withContext(Dispatchers.IO) {
                    try {
                        PhotoStickerImageStorage
                            .copyToStickerOriginalStorage(
                                context = context,
                                postcardId = postcardId,
                                sourceFile = captureFile
                            )
                    } catch (_: Exception) {
                        null
                    } finally {
                        if (captureFile.exists()) {
                            captureFile.delete()
                        }
                    }
                }

            if (originalUri != null) {
                onImported(originalUri)
            } else {
                _textScaleSaveErrors.trySend(
                    "스티커 사진을 저장하지 못했어."
                )
            }
        }
    }

    /**
     * importCameraPhotoStickerOriginal과 동일한 정책 — Photo Picker(갤러리)로 고른
     * 사진은 content://media/picker/... URI라 persistable grant를 지원하지
     * 않으므로, onAddFromGallery 콜백에서 이 함수를 호출해 즉시 앱 소유
     * 파일(sticker_originals/<postcardId>/)로 복사한 뒤에만 조준을 시작한다.
     * OpenDocument(파일에서 추가, onAddFromFile)로 고른 URI는 SAF
     * 표준상 persistable grant가 실제로 성립해 이 복사가 필요 없으므로
     * 그 경로는 그대로 둔다.
     */
    fun importGalleryPhotoStickerOriginal(
        postcardId: Long,
        sourceUri: Uri,
        onImported: (Uri) -> Unit
    ) {
        viewModelScope.launch {
            val originalUri =
                withContext(Dispatchers.IO) {
                    try {
                        PhotoStickerImageStorage
                            .copyToStickerOriginalStorage(
                                context = context,
                                postcardId = postcardId,
                                sourceUri = sourceUri
                            )
                    } catch (_: Exception) {
                        null
                    }
                }

            if (originalUri != null) {
                onImported(originalUri)
            } else {
                _textScaleSaveErrors.trySend(
                    "스티커 사진을 저장하지 못했어."
                )
            }
        }
    }

    /**
     * 핀셋이 스티커를 종이에 놓은 순간(또는 조준을 쓸 수 없을 때 바로) 새 스티커를
     * 추가한다. 추가 한 번 = undo 한 건이며, 붙인 스티커를 선택 상태로 둔다.
     */
    fun addPlacedPhotoSticker(
        sticker: PhotoStickerItem
    ) {
        if (_photoStickers.value.any { it.id == sticker.id }) return

        recordStickerSnapshotForUndo()
        _photoStickers.value += sticker
        _selectedStickerId.value = sticker.id
        scheduleDraftAutosave()
    }

    fun loadStashedPhotoStickers() {
        viewModelScope.launch {
            _stashedPhotoStickers.value =
                withContext(Dispatchers.IO) {
                    StickerStashStorage.list(context.filesDir)
                }
        }
    }

    /**
     * 110일차: 선택한 사진 스티커를 스티커 통에 담는다. 원본(과 켜져 있는 누끼)을 통 전용
     * 폴더로 복사할 뿐 이 엽서의 스티커·파일·undo는 그대로다. 배경제거를 꺼 둔 스티커는
     * 원본만 담는다(누끼는 다시 쓸 때 조준에서 새로 만들 수 있다).
     */
    fun stashPhotoSticker(
        stickerId: String
    ) {
        val sticker =
            _photoStickers.value.find { it.id == stickerId } ?: return
        val cutoutUri =
            sticker.removedBgUri.takeIf { sticker.isBackgroundRemoved }

        viewModelScope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    StickerStashStorage.stash(
                        filesDir = context.filesDir,
                        source = PhotoStickerStashSource(
                            openOriginal = {
                                context.contentResolver.openInputStream(sticker.originalUri)
                            },
                            originalExtension = stashExtensionFor(sticker.originalUri),
                            openCutout = cutoutUri?.let { uri ->
                                { context.contentResolver.openInputStream(uri) }
                            },
                            isBackgroundRemoved = cutoutUri != null,
                            edgeStyle = sticker.edgeStyle,
                            edgeSeed = sticker.edgeSeed,
                            flipHorizontal = sticker.flipHorizontal,
                            flipVertical = sticker.flipVertical
                        ),
                        isReadableImage = ::isDecodableStashImage
                    )
                }

            _stickerStashMessages.trySend(
                when (result) {
                    is StickerStashResult.Stashed -> "스티커 통에 담았어."
                    StickerStashResult.AlreadyStashed -> "이미 스티커 통에 있는 조각이야."
                    StickerStashResult.Full ->
                        "스티커 통이 가득 찼어. 갤러리 달력 아래 통에서 조각을 빼고 다시 담아줘."
                    StickerStashResult.Failed -> "스티커를 통에 담지 못했어."
                }
            )
            if (result is StickerStashResult.Stashed) {
                loadStashedPhotoStickers()
            }
        }
    }

    private fun stashExtensionFor(
        uri: Uri
    ): String =
        if (uri.scheme == "file") {
            uri.path
                ?.substringAfterLast('/')
                ?.substringAfterLast('.', missingDelimiterValue = "")
                ?.takeIf { it.isNotEmpty() }
                ?.let { ".$it" }
                ?: ".jpg"
        } else {
            imageFileExtensionForMimeType(context.contentResolver.getType(uri))
        }

    /**
     * 110일차: 통의 조각을 이 엽서 몫으로 복사한 뒤 조준을 시작하게 넘긴다. 원본은 기존
     * 사진 스티커와 같은 sticker_originals/<postcardId>/로, 누끼는 배경제거 결과와 같은
     * cache/photo_stickers/로 복사해 기존 저장 시 승격·정리 경로를 그대로 탄다. 통의 파일은
     * 읽기만 한다. 누끼 복사가 실패하면 반쪽 스티커를 만들지 않고 복사한 원본도 정리한다.
     */
    internal fun importStashedPhotoSticker(
        postcardId: Long,
        stashed: StashedPhotoSticker,
        onImported: (originalUri: Uri, cutoutUri: Uri?, cutoutSilhouette: List<Offset>?) -> Unit
    ) {
        viewModelScope.launch {
            val imported =
                withContext(Dispatchers.IO) {
                    val originalUri =
                        try {
                            PhotoStickerImageStorage.copyToStickerOriginalStorage(
                                context = context,
                                postcardId = postcardId,
                                sourceFile = stashed.originalFile
                            )
                        } catch (_: Exception) {
                            null
                        } ?: return@withContext null

                    val cutoutFile = stashed.cutoutFile
                        ?: return@withContext Triple(originalUri, null, null)
                    val cutoutUri =
                        copyStickerBackgroundToCache(
                            sourceUri = Uri.fromFile(cutoutFile),
                            newId = UUID.randomUUID().toString()
                        )
                    if (cutoutUri == null) {
                        PhotoStickerImageStorage.deleteOriginalIfUnreferenced(
                            context = context,
                            deletedUri = originalUri,
                            remainingStickers = _photoStickers.value
                        )
                        return@withContext null
                    }
                    val silhouette =
                        runCatching { decodeStickerCutoutSilhouette(cutoutUri) }.getOrNull()
                    Triple(originalUri, cutoutUri, silhouette)
                }

            if (imported != null) {
                onImported(imported.first, imported.second, imported.third)
            } else {
                _stickerStashMessages.trySend(
                    "스티커 통에서 꺼내지 못했어."
                )
            }
        }
    }

    fun duplicateSticker(
        stickerId: String
    ) {
        val original =
            _photoStickers.value.find {
                it.id == stickerId
            } ?: return

        recordStickerSnapshotForUndo()

        val newId =
            UUID.randomUUID().toString()
        val duplicateOffset =
            original.offset?.plus(
                Offset(40f, 40f)
            )
        val needsFileCopy =
            original.isBackgroundRemoved &&
                    original.removedBgUri?.scheme == "file"

        if (!needsFileCopy) {
            val duplicate =
                original.copy(
                    id = newId,
                    offset = duplicateOffset
                )

            _photoStickers.value += duplicate
            _selectedStickerId.value = newId
            scheduleDraftAutosave()
            return
        }

        val sourceUri = original.removedBgUri

        viewModelScope.launch {
            val duplicate =
                withContext(Dispatchers.IO) {
                    val copiedUri =
                        copyStickerBackgroundToCache(
                            sourceUri = sourceUri,
                            newId = newId
                        )

                    val fallbackUri =
                        copiedUri ?: sourceUri.takeIf {
                            isFileUriReadable(it)
                        }

                    if (fallbackUri != null) {
                        original.copy(
                            id = newId,
                            offset = duplicateOffset,
                            removedBgUri = fallbackUri,
                            displayedUri = fallbackUri
                        )
                    } else {
                        // 원본 누끼 파일이 복사 도중 사라진 경우 원본 사진으로 대체
                        original.copy(
                            id = newId,
                            offset = duplicateOffset,
                            removedBgUri = null,
                            displayedUri = original.originalUri,
                            isBackgroundRemoved = false
                        )
                    }
                }

            _photoStickers.value += duplicate
            _selectedStickerId.value = newId
            scheduleDraftAutosave()
        }
    }

    private fun isFileUriReadable(
        uri: Uri
    ): Boolean {
        val path = uri.path ?: return false
        val file = File(path)
        return file.exists() && file.canRead()
    }

    private fun copyStickerBackgroundToCache(
        sourceUri: Uri,
        newId: String
    ): Uri? {
        val sourcePath =
            sourceUri.path ?: return null
        val sourceFile =
            File(sourcePath)

        if (!sourceFile.exists() || !sourceFile.canRead()) {
            return null
        }

        val stickerCacheDir =
            File(
                context.cacheDir,
                "photo_stickers"
            )

        if (
            !stickerCacheDir.exists() &&
            !stickerCacheDir.mkdirs()
        ) {
            return null
        }

        val destFile =
            File(
                stickerCacheDir,
                "duplicated_" +
                        newId +
                        "_" +
                        System.currentTimeMillis() +
                        ".png"
            )

        return runCatching {
            sourceFile.copyTo(
                destFile,
                overwrite = true
            )
            Uri.fromFile(destFile)
        }.getOrNull()
    }

    fun moveStickerForward(
        stickerId: String
    ) {
        val stickers = _photoStickers.value
        val index =
            stickers.indexOfFirst { it.id == stickerId }

        if (index == -1 || index == stickers.lastIndex) {
            return
        }

        recordStickerSnapshotForUndo()

        _photoStickers.value =
            stickers.toMutableList().apply {
                val temp = this[index]
                this[index] = this[index + 1]
                this[index + 1] = temp
            }
        scheduleDraftAutosave()
    }

    fun moveStickerBackward(
        stickerId: String
    ) {
        val stickers = _photoStickers.value
        val index =
            stickers.indexOfFirst { it.id == stickerId }

        if (index <= 0) {
            return
        }

        recordStickerSnapshotForUndo()

        _photoStickers.value =
            stickers.toMutableList().apply {
                val temp = this[index]
                this[index] = this[index - 1]
                this[index - 1] = temp
            }
        scheduleDraftAutosave()
    }

    /** 오림 스타일 변경도 다른 스티커 속성 편집과 같은 undo/redo 스냅샷 경로를 쓴다. */
    fun setPhotoStickerEdgeStyle(
        stickerId: String,
        style: PhotoStickerEdgeStyle
    ) {
        val updated =
            _photoStickers.value.withStickerEdgeStyle(
                stickerId = stickerId,
                style = style
            ) ?: return

        recordStickerSnapshotForUndo()
        _photoStickers.value = updated
        scheduleDraftAutosave()
    }

    /** Takes ownership of the snapshot. Even a canceled launch releases it. */
    fun exportBackPostcard(postcardId: Long, bitmap: Bitmap, sharing: Boolean) {
        // 125일차: 앞면 내보내기와 같이 결과 창을 닫은 대기 상태에서만 받는다.
        if (_exportState.value !is ExportState.Idle || _shareState.value !is ShareState.Idle) {
            bitmap.recycle()
            return
        }
        if (sharing) _shareState.value = ShareState.Preparing
        else _exportState.value = ExportState.Exporting
        viewModelScope.launch {
            if (sharing) {
                val result = withContext(Dispatchers.IO) {
                    PostcardImageExporter.exportBackForSharing(context, postcardId, bitmap)
                }
                _shareState.value = result.fold(
                    onSuccess = { ShareState.Ready(it) },
                    onFailure = { ShareState.Error(it.message ?: "뒷면 이미지를 준비하지 못했어.") }
                )
            } else {
                val result = withContext(Dispatchers.IO) {
                    PostcardImageExporter.exportBackToGallery(context, bitmap)
                }
                _exportState.value = result.fold(
                    onSuccess = { ExportState.Success(it) },
                    onFailure = { ExportState.Error(it.message ?: "뒷면 이미지를 저장하지 못했어.") }
                )
            }
        }.invokeOnCompletion { bitmap.recycle() }
    }

    fun exportPostcardToGallery(
        overlays: PostcardImageExporter.FrontOverlays
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        // 125일차: 공유처럼 대기 상태에서만 받는다. 완료·오류 창을 확인으로 닫기 전에는
        // (창이 그려지기 직전의 틈에 들어온 연타 포함) 새 내보내기를 시작하지 않는다.
        if (_exportState.value !is ExportState.Idle) {
            return
        }

        _exportState.value =
            ExportState.Exporting

        viewModelScope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    PostcardImageExporter
                        .exportToGallery(
                            context = context,
                            postcard = currentPostcard,
                            overlays = overlays,
                            doodleStrokes = _doodleStrokes.value
                        )
                }

            result.fold(
                onSuccess = { uri ->
                    _exportState.value =
                        ExportState.Success(uri)
                },
                onFailure = { exception ->
                    _exportState.value =
                        ExportState.Error(
                            exception.message
                                ?: "이미지를 저장하지 못했어."
                        )
                }
            )
        }
    }

    fun resetExportState() {
        _exportState.value =
            ExportState.Idle
    }

    fun sharePostcard(
        overlays: PostcardImageExporter.FrontOverlays
    ) {
        val currentPostcard =
            _postcard.value
                ?: return

        if (
            _shareState.value !is
                    ShareState.Idle
        ) {
            return
        }

        _shareState.value =
            ShareState.Preparing

        viewModelScope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    PostcardImageExporter
                        .exportForSharing(
                            context = context,
                            postcard = currentPostcard,
                            overlays = overlays,
                            doodleStrokes = _doodleStrokes.value
                        )
                }

            result.fold(
                onSuccess = { file ->
                    _shareState.value =
                        ShareState.Ready(file)
                },
                onFailure = { exception ->
                    _shareState.value =
                        ShareState.Error(
                            exception.message
                                ?: "엽서 이미지를 준비하지 못했어."
                        )
                }
            )
        }
    }

    fun resetShareState() {
        _shareState.value =
            ShareState.Idle
    }

    /**
     * 상세 화면 삭제. 갤러리 삭제(GalleryViewModel.deletePostcards)와 동일한
     * PostcardDeletionManager를 사용해 두 경로가 같은 자산을 정리하게 한다.
     * Room 삭제 자체가 실패하면 화면을 종료하지 않고 재시도할 수 있게 두며,
     * Room은 삭제됐지만 일부 파일 정리만 실패했다면(고아 파일) 화면은
     * 정상 종료하되 그 사실을 로그로 남긴다.
     *
     * 124일차: 초안 저장을 먼저 닫아([DraftDeletionGate]) 삭제 뒤에 늦은 자동저장이나
     * 화면 이탈 flush가 이 엽서의 초안을 다시 만들지 못하게 한다.
     *
     * 삭제는 exitSaveScope에서 끝까지 실행한다. viewModelScope에서 실행하면 화면이 닫힐 때
     * DB 삭제 전에 취소될 수 있고, 그러면 엽서는 남는데 예약을 취소한 마지막 편집은 사라진다.
     * 삭제가 실패하면 화면이 닫혔어도 그 자리에서 초안을 저장한다. 메인 스레드에서 실행해
     * 상태 접근은 기존 viewModelScope 경로와 같은 스레드에 둔다.
     */
    fun deletePostcard() {
        val currentPostcard =
            _postcard.value
                ?: return

        if (_deleteState.value is PostcardDeleteState.Deleting) {
            return
        }

        _deleteState.value = PostcardDeleteState.Deleting
        draftDeletionGate.close(currentPostcard.id)
        draftAutosaveJob?.cancel()

        postcardDeleteJob = exitSaveScope.launch(Dispatchers.Main.immediate) {
            val outcome =
                draftDeletionGate.deleteThenRecoverDraft(
                    postcardId = currentPostcard.id,
                    delete = {
                        withContext(Dispatchers.IO) {
                            deletionManager.deletePostcard(currentPostcard)
                        }
                    },
                    recoverDraft = {
                        if (
                            hasUnpersistedDraftEdits(
                                editGeneration = draftEditGeneration.get(),
                                persistedGeneration = draftPersistedGeneration.get()
                            )
                        ) {
                            persistDraftNow()
                        }
                    }
                )

            _deleteState.value =
                when (outcome) {
                    is PostcardDeletionOutcome.RowDeleted -> {
                        val result = outcome.result
                        if (result.failedAssets.isNotEmpty()) {
                            Log.w(
                                TAG,
                                "엽서 삭제: DB는 지워졌지만 일부 파일 정리 실패 " +
                                        "postcardId=${result.postcardId} " +
                                        "failed=${result.failedAssets}"
                            )
                        }
                        PostcardDeleteState.Deleted
                    }

                    is PostcardDeletionOutcome.RowKept -> {
                        outcome.recoveryFailure?.let { failure ->
                            Log.e(TAG, "엽서 삭제 실패 뒤 초안 복구 실패", failure)
                        }
                        PostcardDeleteState.Error(
                            "엽서를 삭제하지 못했어. 다시 시도해줘."
                        )
                    }

                    is PostcardDeletionOutcome.Uncertain -> {
                        Log.e(TAG, "엽서 삭제 결과를 확인하지 못함", outcome.cause)
                        PostcardDeleteState.Error(
                            "엽서를 삭제하지 못했어. 다시 시도해줘."
                        )
                    }
                }
        }
    }

    /**
     * 완성된 엽서를 미래 날짜로 봉인해 보낸다. 삭제와 달리 어떤 파일도
     * 지우지 않는다 — futureMailState/futureMailDeliverAt만 바뀌어 갤러리
     * 조회에서 제외될 뿐, 사진·스티커·도장 등 실제 자산은 그대로 보존된다.
     * deletionManager를 재사용하지 않는 이유가 바로 이것이다.
     */
    fun sendToFuture(deliverAtMillis: Long) {
        val currentPostcard =
            _postcard.value
                ?: return

        if (_futureMailSendState.value is FutureMailSendState.Sending) {
            return
        }

        _futureMailSendState.value = FutureMailSendState.Sending

        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repository.sendToFutureMailbox(
                        id = currentPostcard.id,
                        deliverAt = deliverAtMillis
                    )
                }

                _futureMailSendState.value = FutureMailSendState.Sent
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                _futureMailSendState.value =
                    FutureMailSendState.Error(
                        "보내지 못했어. 다시 시도해줘."
                    )
            }
        }
    }

    private fun normalizeBackgroundPattern(
        backgroundPattern: String
    ): String {
        return when (backgroundPattern) {
            "DOTS",
            "CHECKER",
            "STRIPES",
            "WAVES",
            "GRID",
            "CROSSHATCH",
            "SPECKLE",
            "HEISEI" -> backgroundPattern

            // 157일차 I: 손그림 무늬 참조(HAND:<64자 해시>)는 형식이 맞을 때만 그대로 둔다.
            else -> backgroundPattern.takeIf(HandDrawnPatternCodec::isReference) ?: "NONE"
        }
    }

    private fun normalizeLayoutStyle(
        layoutStyle: String
    ): String {
        return when (layoutStyle) {
            "STAMP",
            "POLAROID",
            "TAPED_FILM",
            "LETTER" -> layoutStyle

            else -> "STAMP"
        }
    }

    private fun getSubjectSegmenter():
            SubjectSegmenter {
        val currentSegmenter =
            subjectSegmenter

        if (currentSegmenter != null) {
            return currentSegmenter
        }

        val options =
            SubjectSegmenterOptions.Builder()
                .enableForegroundBitmap()
                .build()
        val newSegmenter =
            SubjectSegmentation.getClient(
                options
            )

        subjectSegmenter =
            newSegmenter

        return newSegmenter
    }

    private fun saveStickerForegroundBitmap(
        bitmap: Bitmap
    ): Uri {
        val stickerCacheDir =
            File(
                context.cacheDir,
                "photo_stickers"
            )

        if (
            !stickerCacheDir.exists() &&
            !stickerCacheDir.mkdirs()
        ) {
            throw IllegalStateException(
                "\uC2A4\uD2F0\uCEE4 \uCE90\uC2DC \uD3F4\uB354\uB97C \uB9CC\uB4E4\uC9C0 \uBABB\uD588\uC5B4."
            )
        }

        val outputFile =
            File(
                stickerCacheDir,
                "removed_background_" +
                        System.currentTimeMillis() +
                        ".png"
            )

        val outputBitmap =
            if (
                bitmap.config ==
                Bitmap.Config.ARGB_8888
            ) {
                bitmap
            } else {
                bitmap.copy(
                    Bitmap.Config.ARGB_8888,
                    false
                )
            }

        FileOutputStream(outputFile).use { stream ->
            val saved =
                outputBitmap.compress(
                    Bitmap.CompressFormat.PNG,
                    100,
                    stream
                )

            if (!saved) {
                throw IllegalStateException(
                    "\uC2A4\uD2F0\uCEE4 PNG\uB97C \uC800\uC7A5\uD558\uC9C0 \uBABB\uD588\uC5B4."
                )
            }
        }

        if (outputBitmap != bitmap) {
            outputBitmap.recycle()
        }

        return Uri.fromFile(outputFile)
    }

    private suspend fun <T> Task<T>.awaitResult(): T =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { result ->
                if (continuation.isActive) {
                    continuation.resume(result)
                }
            }

            addOnFailureListener { exception ->
                if (continuation.isActive) {
                    continuation.resumeWithException(
                        exception
                    )
                }
            }
        }

    /**
     * cacheDir/photo_stickers를 여기서 더 이상 정리하지 않는다. 예전에는
     * 화면을 나갈 때(완료 버튼을 안 눌러도) 현재 스티커가 참조하는 캐시
     * 파일을 무조건 지웠는데, 이러면 막 배경을 제거하고 나간 초안이
     * 참조하는 누끼 파일까지 함께 사라졌다. 이제 배경제거 파일은
     * persistDraftNow()가 자동저장 시점에 draft_sticker_bgs/<postcardId>/
     * 로 승격해 초안이 그 durable 경로를 가리키게 하므로, 캐시에 남는
     * 파일은 승격이 끝난 뒤의 여분 사본이거나 애초에 아무 저장도 참조하지
     * 않는 파일뿐이다 — cacheDir는 OS가 알아서 회수할 수 있는 임시 영역이라
     * 여기서 강제로 지우지 않아도 안전하다.
     */
    override fun onCleared() {
        subjectSegmenter?.close()
        subjectSegmenter = null
        super.onCleared()
    }
}

// 표본점 계산용으로 누끼 그림을 줄여 읽을 때의 긴 변 기준(px).
private const val STICKER_CUTOUT_SILHOUETTE_DECODE_SIDE = 512
