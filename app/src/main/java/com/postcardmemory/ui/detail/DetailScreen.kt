package com.postcardmemory.ui.detail

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import androidx.activity.compose.BackHandler
import androidx.core.content.FileProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.coroutineScope
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.postcardmemory.R
import com.postcardmemory.ui.bookmark.MemoryBookmarkStudio
import com.postcardmemory.ui.bookmark.MemoryBookmarkViewModel
import com.postcardmemory.ui.components.BackgroundColorSwatch
import com.postcardmemory.ui.components.EditorUndoRedoButtons
import com.postcardmemory.ui.components.LABEL_STICKER_BASE_FONT_SIZE_SP
import com.postcardmemory.ui.components.LabelStickerContent
import com.postcardmemory.ui.components.PostcardBackgroundColorPicker
import com.postcardmemory.ui.components.PostcardBackgroundPattern
import com.postcardmemory.ui.components.PostcardBackFaceContent
import com.postcardmemory.ui.components.PostcardBackExportCapture
import com.postcardmemory.data.Postcard
import androidx.compose.ui.platform.LocalFocusManager
import com.postcardmemory.ui.components.PostcardBackgroundPatternPicker
import com.postcardmemory.ui.components.PostcardCustomColorPicker
import com.postcardmemory.ui.components.PostcardDateFormat
import com.postcardmemory.ui.components.PostcardLayoutPicker
import com.postcardmemory.ui.components.MaskingTapeContent
import com.postcardmemory.ui.components.PostcardLayoutStyle
import com.postcardmemory.ui.components.PostcardTextFont
import com.postcardmemory.ui.components.SealPreviewContent
import com.postcardmemory.ui.components.TEXT_STICKER_BASE_FONT_SIZE_SP
import com.postcardmemory.ui.components.TextStickerContent
import com.postcardmemory.data.FUTURE_MAIL_STATE_SENT
import com.postcardmemory.ui.futuremail.daysUntilFutureMail
import com.postcardmemory.ui.futuremail.isFutureMailArrived
import com.postcardmemory.ui.futuremail.isSelectableFutureMailDate
import com.postcardmemory.ui.futuremail.localStartOfDayToMaterialDatePickerUtcMillis
import com.postcardmemory.ui.futuremail.materialDatePickerUtcMillisToLocalStartOfDay
import com.postcardmemory.ui.futuremail.startOfDayMillis
import com.postcardmemory.ui.gallery.rememberTodayDate
import com.postcardmemory.ui.theme.BrutalBlack
import com.postcardmemory.ui.theme.SunsetGold
import com.postcardmemory.ui.theme.GalleryDangerRed
import com.postcardmemory.ui.theme.GalleryPaperWhite
import com.postcardmemory.ui.theme.GraphiteAccent
import com.postcardmemory.ui.theme.BrutalWhite
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.ui.theme.InkSecondary
import com.postcardmemory.ui.theme.PaperDivider
import com.postcardmemory.ui.theme.PaperField
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.ui.theme.PaperTray
import com.postcardmemory.ui.theme.ScreenBackgroundGray
import com.postcardmemory.ui.theme.SealInkBlack
import com.postcardmemory.ui.theme.SurfaceGray
import com.postcardmemory.utils.DoodlePoint
import com.postcardmemory.utils.DoodleStroke
import com.postcardmemory.utils.DoodleStrokeWidth
import com.postcardmemory.utils.DoodleTool
import com.postcardmemory.utils.PostcardImageExporter
import com.postcardmemory.utils.PostcardRenderSpec
import com.postcardmemory.utils.SealInkWearRenderer
import com.postcardmemory.utils.StashedPhotoSticker
import com.postcardmemory.utils.renderWidth
import com.postcardmemory.utils.sanitizedDoodlePoint

internal enum class StickerEditMode {
    Move,
    Scale,
    Rotate
}

internal fun clampStickerOffset(
    offset: Offset,
    postcardSize: IntSize,
    stickerSize: IntSize
): Offset {
    val maxX =
        (postcardSize.width - stickerSize.width)
            .coerceAtLeast(0)
            .toFloat()
    val maxY =
        (postcardSize.height - stickerSize.height)
            .coerceAtLeast(0)
            .toFloat()

    return Offset(
        x = offset.x.coerceIn(
            minimumValue = 0f,
            maximumValue = maxX
        ),
        y = offset.y.coerceIn(
            minimumValue = 0f,
            maximumValue = maxY
        )
    )
}

private fun localStickerDeltaToParent(
    localDelta: Offset,
    rotationDegrees: Float,
    flipHorizontal: Boolean,
    flipVertical: Boolean
): Offset {
    val flippedX =
        if (flipHorizontal) -localDelta.x else localDelta.x
    val flippedY =
        if (flipVertical) -localDelta.y else localDelta.y

    if (rotationDegrees == 0f) {
        return Offset(flippedX, flippedY)
    }

    val radians =
        Math.toRadians(rotationDegrees.toDouble())
    val cos = kotlin.math.cos(radians).toFloat()
    val sin = kotlin.math.sin(radians).toFloat()

    return Offset(
        x = flippedX * cos - flippedY * sin,
        y = flippedX * sin + flippedY * cos
    )
}

/** 도장이 화면 밖으로 완전히 사라지지 않도록 남겨두는 가로·세로 최소 가시 길이. */
private val SEAL_MIN_VISIBLE_EDGE = 24.dp
private const val SEAL_MIN_VISIBLE_FRACTION = 0.30f

/**
 * 스티커·도장의 기준(scale=1) 렌더 크기. 실제 렌더 크기는 항상
 * `기준 크기 * item.scale`이라 stickerSizes/sealSizes 측정값이 아직 없을 때도
 * (예: 방금 추가해 첫 컴포지션이 안 끝난 경우) 이 상수와 scale만으로 미리보기와
 * 동일한 크기를 다시 계산할 수 있다 — Export가 이 값으로 fallback한다.
 */
private val STICKER_BASE_SIZE = 120.dp
private val SEAL_BASE_SIZE = 90.dp

/**
 * 마스킹테이프 기준(scale=1) 렌더 크기. 가로로 긴 다꾸 테이프 형태를
 * 유지하기 위해 스티커·도장과 달리 가로·세로를 따로 둔다(길이·폭을
 * 따로 조절하는 기능은 만들지 않되, 기본 형태 자체는 직사각형).
 */
internal val MASKING_TAPE_BASE_WIDTH = 132.dp
internal val MASKING_TAPE_BASE_HEIGHT = 40.dp

/**
 * 회전·확대가 반영된 도장의 최종 시각 경계(AABB)를 기준으로, 도장이 최소 가시 영역
 * 밑으로 사라지는 경우에만 가장 가까운 안전 위치로 offset(회전 전 좌상단 좌표)을
 * 보정한다. 이미 안전하면 원래 offset을 그대로 반환한다.
 *
 * Compose 상태나 UI 객체에 의존하지 않는 순수 함수라 미리보기 드래그 종료
 * 시점과 Export 오버레이 생성(createSealOverlayForExport) 양쪽에서 그대로
 * 재사용한다 — 화면에서 허용된 가장자리 걸침이 Export에서도 유지되게 하는
 * 핵심 함수다. internal은 순수 JUnit 테스트를 위함(같은 패키지에서 호출).
 */
internal fun correctSealOffsetForMinimumVisibility(
    offset: Offset,
    sealSize: IntSize,
    rotationDegrees: Float,
    postcardSize: IntSize,
    minimumVisibleEdgePx: Float
): Offset {
    if (
        sealSize == IntSize.Zero ||
        postcardSize == IntSize.Zero
    ) {
        return offset
    }

    val radians =
        Math.toRadians(rotationDegrees.toDouble())
    val absCos =
        kotlin.math.abs(kotlin.math.cos(radians)).toFloat()
    val absSin =
        kotlin.math.abs(kotlin.math.sin(radians)).toFloat()

    val rotatedWidth =
        sealSize.width * absCos + sealSize.height * absSin
    val rotatedHeight =
        sealSize.width * absSin + sealSize.height * absCos

    val minVisibleWidth =
        minOf(
            rotatedWidth,
            maxOf(rotatedWidth * SEAL_MIN_VISIBLE_FRACTION, minimumVisibleEdgePx)
        )
    val minVisibleHeight =
        minOf(
            rotatedHeight,
            maxOf(rotatedHeight * SEAL_MIN_VISIBLE_FRACTION, minimumVisibleEdgePx)
        )

    val centerX = offset.x + sealSize.width / 2f
    val centerY = offset.y + sealSize.height / 2f

    val aabbLeft = centerX - rotatedWidth / 2f
    val aabbTop = centerY - rotatedHeight / 2f

    val minAabbLeft = minVisibleWidth - rotatedWidth
    val maxAabbLeft = postcardSize.width - minVisibleWidth
    val correctedAabbLeft =
        if (minAabbLeft <= maxAabbLeft) {
            aabbLeft.coerceIn(minAabbLeft, maxAabbLeft)
        } else {
            (postcardSize.width - rotatedWidth) / 2f
        }

    val minAabbTop = minVisibleHeight - rotatedHeight
    val maxAabbTop = postcardSize.height - minVisibleHeight
    val correctedAabbTop =
        if (minAabbTop <= maxAabbTop) {
            aabbTop.coerceIn(minAabbTop, maxAabbTop)
        } else {
            (postcardSize.height - rotatedHeight) / 2f
        }

    val correctedCenterX = correctedAabbLeft + rotatedWidth / 2f
    val correctedCenterY = correctedAabbTop + rotatedHeight / 2f

    return Offset(
        x = correctedCenterX - sealSize.width / 2f,
        y = correctedCenterY - sealSize.height / 2f
    )
}

/** 렌더 크기와 무관하게 도장 선택 판정에 확보하는 최소 터치 영역. 미리보기/저장 이미지 모양에는 영향 없음. */
private val SEAL_MIN_HIT_TARGET_SIZE = 56.dp

/** 선택된 도장에 한해 확보하는 최소 멀티터치(핀치·회전) 영역. 작은 도장도 두 손가락을 올릴 여유를 준다. */
private val SEAL_SELECTED_MIN_GESTURE_SIZE = 120.dp

/** 엽서 한 장에 추가할 수 있는 도장 총 개수(종류 무관 합산). */
const val MAX_SEAL_COUNT = 2

/**
 * 낙서 미리보기 화면 좌표(postcardPreviewSize 기준 px)를 엽서 정규화 좌표로
 * 변환한다. 경계를 살짝 벗어난 좌표는 sanitizedDoodlePoint가 [0,1]로
 * 고정해 그리는 도중 엽서 밖으로 나가도 안전하게 경계선을 따라 이어진다.
 * postcardSize가 아직 측정되지 않았으면(0 이하) null을 반환한다.
 */
internal fun normalizedDoodlePoint(
    offset: Offset,
    postcardSize: IntSize
): DoodlePoint? {
    if (postcardSize.width <= 0 || postcardSize.height <= 0) {
        return null
    }

    return sanitizedDoodlePoint(
        x = offset.x / postcardSize.width.toFloat(),
        y = offset.y / postcardSize.height.toFloat()
    )
}

/** 낙서 직선이 화면상 수평·수직 중 어디에 붙어 있는지, 혹은 자유 각도인지. */
internal enum class DoodleLineSnapDirection {
    NONE,
    HORIZONTAL,
    VERTICAL
}

/** 진입 각도가 이 값(도) 이내면 수평·수직으로 붙는다. */
private const val DOODLE_SNAP_ENTRY_DEGREES = 12f

/** 이미 붙은 상태에서는 이 값(도)을 벗어나야 풀린다 — 경계에서 떨리지 않도록 진입보다 넓게 잡는다. */
private const val DOODLE_SNAP_EXIT_DEGREES = 18f

/**
 * 화면 픽셀 기준 dx/dy(정규화 좌표가 아닌 raw 좌표)로 수평·수직 정렬
 * 상태를 판정한다. 정규화 좌표는 가로/세로를 각각 postcardSize.width,
 * height로 나눠서 만들어지므로, 만약 미리보기가 정사각형이 아니게 되면
 * 그 각도가 화면에 실제로 보이는 각도와 달라진다 — raw 좌표로 판정해
 * 그런 경우에도 시각적으로 정확한 수평·수직을 보장한다. 진입·해제
 * 임계값을 분리해 경계에서 반복적으로 붙었다 풀리지 않게 하고, 현재
 * 상태를 벗어났을 때는 곧바로 반대 방향 진입 여부를 다시 평가해
 * 수평→수직 전환이 자연스럽게 이어지게 한다.
 */
internal fun resolveDoodleLineSnapDirection(
    current: DoodleLineSnapDirection,
    dx: Float,
    dy: Float,
    minDistancePx: Float
): DoodleLineSnapDirection {
    val distanceSq = dx * dx + dy * dy
    if (distanceSq < minDistancePx * minDistancePx) {
        // 아주 짧은 거리에서는 각도가 불안정하므로 판정을 보류하고 직전 상태를 유지한다.
        return current
    }

    val angleDeg = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
    val angleMod180 = ((angleDeg % 180f) + 180f) % 180f
    val distanceToHorizontal = min(angleMod180, 180f - angleMod180)
    val distanceToVertical = abs(angleMod180 - 90f)

    val staysHorizontal =
        current == DoodleLineSnapDirection.HORIZONTAL &&
                distanceToHorizontal <= DOODLE_SNAP_EXIT_DEGREES
    val staysVertical =
        current == DoodleLineSnapDirection.VERTICAL &&
                distanceToVertical <= DOODLE_SNAP_EXIT_DEGREES

    return when {
        staysHorizontal -> DoodleLineSnapDirection.HORIZONTAL
        staysVertical -> DoodleLineSnapDirection.VERTICAL
        distanceToHorizontal <= DOODLE_SNAP_ENTRY_DEGREES -> DoodleLineSnapDirection.HORIZONTAL
        distanceToVertical <= DOODLE_SNAP_ENTRY_DEGREES -> DoodleLineSnapDirection.VERTICAL
        else -> DoodleLineSnapDirection.NONE
    }
}

/**
 * [direction]에 따라 끝점을 보정한다. 시작점·현재 손가락 위치와 같은 좌표
 * 공간(화면 raw px)을 그대로 받아 같은 공간의 보정된 끝점을 돌려주므로,
 * 호출부에서 정규화하기 전에 적용해야 시각적으로 정확한 수평·수직이 된다.
 */
internal fun snappedDoodleLineEndpoint(
    direction: DoodleLineSnapDirection,
    start: Offset,
    current: Offset
): Offset = when (direction) {
    DoodleLineSnapDirection.HORIZONTAL -> Offset(current.x, start.y)
    DoodleLineSnapDirection.VERTICAL -> Offset(start.x, current.y)
    DoodleLineSnapDirection.NONE -> current
}

/** 사진 탭의 페이지 인덱스. 하단 고정 영역에 레이아웃/사진 편집 선택 EditorSubcategoryNavBar가 이 탭에서만 얹힌다. */
internal const val PHOTO_TAB_PAGE_INDEX = 0

/** 배경 탭의 페이지 인덱스. 하단 고정 영역에 색상/패턴 선택 EditorSubcategoryNavBar가 이 탭에서만 얹힌다. */
internal const val BACKGROUND_TAB_PAGE_INDEX = 1

/** 스티커 탭의 페이지 인덱스. 다른 탭에서는 스티커 선택 표시·조작 손잡이·제스처를 시작하지 않는다. */
internal const val STICKER_TAB_PAGE_INDEX = 3

/** 마스킹테이프 탭의 페이지 인덱스. 다른 탭에서는 마스킹테이프 선택 표시·제스처를 시작하지 않는다. */
internal const val MASKING_TAPE_TAB_PAGE_INDEX = 4

/** 도장 탭의 페이지 인덱스. 다른 탭에서는 도장 선택 표시·제스처를 시작하지 않는다. */
internal const val SEAL_TAB_PAGE_INDEX = 5

/**
 * 낙서 탭의 페이지 인덱스. 다른 탭에서는 낙서 입력·지우개 판정을 시작하지
 * 않는다. 하단 고정 영역에 낙서 전용 문구류 작업대(DoodleStationeryTray)도 이
 * 탭에서만 추가로 얹힌다.
 */
internal const val DOODLE_TAB_PAGE_INDEX = 6

/** 이 거리(정규화 좌표 기준 화면 px)보다 가까운 점은 새로 추가하지 않아 획 데이터가 과도하게 촘촘해지지 않게 한다. */
private const val MIN_DOODLE_POINT_SPACING_PX = 3f

private fun distanceFromPointToSegment(
    px: Float,
    py: Float,
    ax: Float,
    ay: Float,
    bx: Float,
    by: Float
): Float {
    val abx = bx - ax
    val aby = by - ay
    val lengthSquared = abx * abx + aby * aby

    if (lengthSquared <= 0f) {
        val dx = px - ax
        val dy = py - ay
        return sqrt(dx * dx + dy * dy)
    }

    val t = (((px - ax) * abx) + ((py - ay) * aby)) / lengthSquared
    val clampedT = t.coerceIn(0f, 1f)
    val closestX = ax + clampedT * abx
    val closestY = ay + clampedT * aby
    val dx = px - closestX
    val dy = py - closestY

    return sqrt(dx * dx + dy * dy)
}

/**
 * 지우개가 이 획에 닿았는지 판정한다. 판정 반경은 지우개로 선택한 굵기와
 * 지워질 획 자체의 굵기를 함께 고려한다(굵은 획일수록, 굵은 지우개일수록
 * 쉽게 지워짐). 정규화 좌표(0..1) 공간에서 계산하므로 미리보기·exporter의
 * 화면 크기 차이와 무관하게 항상 같은 획이 지워진다.
 *
 * 획 쪽 반경은 저장된 굵기가 아니라 renderWidth(도구 배율 반영)를 쓴다 —
 * 형광펜처럼 화면에 더 넓게 그려지는 도구도 보이는 만큼 지워져야 한다.
 */
internal fun doodleEraserHitsStroke(
    touchPoint: DoodlePoint,
    stroke: DoodleStroke,
    eraserWidth: DoodleStrokeWidth
): Boolean {
    if (stroke.points.isEmpty()) return false

    val hitRadius =
        (eraserWidth.logicalWidth / 2f + stroke.renderWidth / 2f) /
                PostcardRenderSpec.LOGICAL_SIZE

    if (stroke.points.size == 1) {
        val point = stroke.points[0]
        val dx = touchPoint.x - point.x
        val dy = touchPoint.y - point.y
        return sqrt(dx * dx + dy * dy) <= hitRadius
    }

    for (index in 0 until stroke.points.size - 1) {
        val a = stroke.points[index]
        val b = stroke.points[index + 1]
        val distance =
            distanceFromPointToSegment(
                px = touchPoint.x,
                py = touchPoint.y,
                ax = a.x,
                ay = a.y,
                bx = b.x,
                by = b.y
            )
        if (distance <= hitRadius) return true
    }

    return false
}

internal fun createStickerOverlayForExport(
    stickerUri: Uri?,
    originalStickerUri: Uri?,
    isBackgroundRemoved: Boolean,
    rotationDegrees: Float,
    flipHorizontal: Boolean,
    flipVertical: Boolean,
    stickerOffset: Offset?,
    postcardSize: IntSize,
    stickerSize: IntSize,
    edgeStyle: PhotoStickerEdgeStyle = PhotoStickerEdgeStyle.DEFAULT,
    edgeSeed: Long = 0L
): PostcardImageExporter.StickerOverlay? {
    val selectedUri =
        stickerUri
            ?: return null

    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0 ||
        stickerSize.width <= 0 ||
        stickerSize.height <= 0
    ) {
        return null
    }

    // 일반 사진 스티커는 도장과 달리 가장자리 걸침을 허용하지 않는다 —
    // 항상 엽서 내부에 완전히 들어오도록 clampStickerOffset을 그대로 쓴다.
    // 누끼 스티커는 투명 여백이 엽서 밖으로 나갈 수 있어서, 화면에서 저장된 자리를
    // 다시 맞출 때와 같은 느슨한 규칙(clampPhotoStickerOffset, 표본점 없이)을 쓴다.
    val resolvedOffset =
        clampPhotoStickerOffset(
            offset =
                stickerOffset
                    ?: centeredStickerOffset(
                        postcardSize = postcardSize,
                        stickerSize = stickerSize
                    ),
            postcardSize = postcardSize,
            stickerSize = stickerSize,
            isBackgroundRemoved = isBackgroundRemoved,
            cutoutSilhouette = null,
            rotationDegrees = rotationDegrees,
            flipHorizontal = flipHorizontal,
            flipVertical = flipVertical
        )
    // 누끼는 엽서 밖으로 나간 투명 여백 때문에 좌상단이 0보다 작거나 1보다 클 수 있다.
    val normalizedRange = if (isBackgroundRemoved) -1f..2f else 0f..1f
    return PostcardImageExporter.StickerOverlay(
        uri = selectedUri,
        originalUri = originalStickerUri,
        isBackgroundRemoved = isBackgroundRemoved,
        rotationDegrees = rotationDegrees,
        flipHorizontal = flipHorizontal,
        flipVertical = flipVertical,
        edgeStyle = edgeStyle,
        edgeSeed = edgeSeed,
        normalizedX =
            (resolvedOffset.x /
                    postcardSize.width.toFloat())
                .coerceIn(normalizedRange),
        normalizedY =
            (resolvedOffset.y /
                    postcardSize.height.toFloat())
                .coerceIn(normalizedRange),
        sizeRatio =
            stickerSize.width.toFloat() /
                    postcardSize.width.toFloat()
    )
}

/**
 * stickerSizes[id] 측정값이 아직 없어도(방금 추가한 스티커 등) 조용히 건너뛰지
 * 않고 computeFallbackOverlaySize로 계산한 크기를 사용한다 — 미리보기와 같은
 * 공식(STICKER_BASE_SIZE * sticker.scale)이라 실질적으로 동일한 결과다.
 */
internal fun createStickerOverlaysForExport(
    photoStickers: List<PhotoStickerItem>,
    postcardSize: IntSize,
    stickerSizes: Map<String, IntSize>,
    baseStickerPx: Float
): List<PostcardImageExporter.StickerOverlay> {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0
    ) {
        return emptyList()
    }

    return photoStickers.mapNotNull { sticker ->
        val stickerSize =
            stickerSizes[sticker.id]
                ?: computeFallbackOverlaySize(
                    basePx = baseStickerPx,
                    scale = sticker.scale
                )

        createStickerOverlayForExport(
            stickerUri = sticker.displayedUri,
            originalStickerUri = sticker.originalUri,
            isBackgroundRemoved = sticker.isBackgroundRemoved,
            rotationDegrees = sticker.rotationDegrees,
            flipHorizontal = sticker.flipHorizontal,
            flipVertical = sticker.flipVertical,
            stickerOffset = sticker.offset,
            postcardSize = postcardSize,
            stickerSize = stickerSize,
            edgeStyle = sticker.renderedEdgeStyle(),
            edgeSeed = sticker.edgeSeed
        )
    }
}

internal fun createSealOverlayForExport(
    type: SealType,
    colorArgb: Long,
    rotationDegrees: Float,
    sealOffset: Offset?,
    postcardSize: IntSize,
    sealSize: IntSize,
    minimumVisibleEdgePx: Float,
    capturedAtMillis: Long?,
    inkSeed: Long
): PostcardImageExporter.SealOverlay? {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0 ||
        sealSize.width <= 0 ||
        sealSize.height <= 0
    ) {
        return null
    }

    // 도장은 미리보기 드래그 종료 시점과 같은 최소 가시 영역 정책을 쓴다 —
    // 화면에서 허용된 가장자리 걸침을 Export가 안쪽으로 다시 밀어넣지 않도록,
    // 스티커용 clampStickerOffset이 아니라 도장 전용 함수를 그대로 재사용한다.
    val resolvedOffset =
        correctSealOffsetForMinimumVisibility(
            offset =
                sealOffset
                    ?: centeredStickerOffset(
                        postcardSize = postcardSize,
                        stickerSize = sealSize
                    ),
            sealSize = sealSize,
            rotationDegrees = rotationDegrees,
            postcardSize = postcardSize,
            minimumVisibleEdgePx = minimumVisibleEdgePx
        )

    return PostcardImageExporter.SealOverlay(
        type = type.name,
        // 가장자리 걸침을 표현해야 하므로 [0,1]로 재클램프하지 않는다 —
        // correctSealOffsetForMinimumVisibility가 이미 안전한 범위로 보정했다.
        normalizedX =
            resolvedOffset.x / postcardSize.width.toFloat(),
        normalizedY =
            resolvedOffset.y / postcardSize.height.toFloat(),
        sizeRatio =
            sealSize.width.toFloat() /
                    postcardSize.width.toFloat(),
        rotationDegrees = rotationDegrees,
        colorArgb = colorArgb,
        capturedAtMillis = capturedAtMillis,
        inkSeed = inkSeed
    )
}

/**
 * sealSizes[id] 측정값이 아직 없어도(방금 추가한 도장 등) 조용히 건너뛰지
 * 않고 computeFallbackOverlaySize로 계산한 크기를 사용한다 — 미리보기와 같은
 * 공식(SEAL_BASE_SIZE * seal.scale)이라 실질적으로 동일한 결과다.
 */
internal fun createSealOverlaysForExport(
    photoSeals: List<PostcardSealItem>,
    postcardSize: IntSize,
    sealSizes: Map<String, IntSize>,
    baseSealPx: Float,
    minimumVisibleEdgePx: Float,
    capturedAtMillis: Long?
): List<PostcardImageExporter.SealOverlay> {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0
    ) {
        return emptyList()
    }

    return photoSeals.mapNotNull { seal ->
        val sealSize =
            sealSizes[seal.id]
                ?: computeFallbackOverlaySize(
                    basePx = baseSealPx,
                    scale = seal.scale
                )

        createSealOverlayForExport(
            type = seal.type,
            colorArgb = seal.colorArgb,
            minimumVisibleEdgePx = minimumVisibleEdgePx,
            rotationDegrees = seal.rotationDegrees,
            sealOffset = seal.offset,
            postcardSize = postcardSize,
            sealSize = sealSize,
            capturedAtMillis = capturedAtMillis,
            // 화면(SealPreviewContent)도 같은 seal.id로 결손 지도를 만든다.
            inkSeed = sealInkSeed(seal.id)
        )
    }
}

/**
 * fontSizeRatio는 다른 오버레이의 sizeRatio(박스 너비 비율)와 다르게
 * "글자 크기 자체"의 postcard 너비 대비 비율이다 — 문자열 길이마다 박스
 * 가로세로 비율이 제각각이라, 화면과 export 양쪽에서 동일한 fontSizePx로
 * 각자 다시 측정해 그려야(PostcardImageExporter.drawTextStickerOverlay와
 * TextStickerContent가 같은 절차) 두 렌더 결과가 어긋나지 않는다.
 */
internal fun createTextStickerOverlayForExport(
    text: String,
    colorArgb: Long,
    rotationDegrees: Float,
    textStickerOffset: Offset?,
    postcardSize: IntSize,
    textStickerSize: IntSize,
    fontSizePx: Float,
    outlineColorArgb: Long = DEFAULT_TEXT_STICKER_OUTLINE_COLOR_ARGB
): PostcardImageExporter.TextStickerOverlay? {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0 ||
        textStickerSize.width <= 0 ||
        textStickerSize.height <= 0 ||
        fontSizePx <= 0f
    ) {
        return null
    }

    val resolvedOffset =
        clampStickerOffset(
            offset =
                textStickerOffset
                    ?: centeredStickerOffset(
                        postcardSize = postcardSize,
                        stickerSize = textStickerSize
                    ),
            postcardSize = postcardSize,
            stickerSize = textStickerSize
        )

    return PostcardImageExporter.TextStickerOverlay(
        text = text,
        colorArgb = colorArgb,
        rotationDegrees = rotationDegrees,
        normalizedX =
            (resolvedOffset.x /
                    postcardSize.width.toFloat())
                .coerceIn(0f, 1f),
        normalizedY =
            (resolvedOffset.y /
                    postcardSize.height.toFloat())
                .coerceIn(0f, 1f),
        fontSizeRatio =
            fontSizePx / postcardSize.width.toFloat(),
        outlineColorArgb = outlineColorArgb
    )
}

/**
 * 아직 크기가 측정되지 않은 텍스트 스티커(방금 추가한 직후 등)는 이번
 * export에서 건너뛴다 — 사진/도장과 달리 문자열마다 폭이 전혀 달라 하나의
 * 고정 fallback 크기로 대체할 수 없고, export는 항상 사용자가 이미 화면에서
 * 한 번 이상 본 뒤에 실행하는 동작이라 이 경로에 도달할 일이 실질적으로 없다.
 */
internal fun createTextStickerOverlaysForExport(
    textStickers: List<TextStickerItem>,
    postcardSize: IntSize,
    textStickerSizes: Map<String, IntSize>,
    baseFontSizePx: Float
): List<PostcardImageExporter.TextStickerOverlay> {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0
    ) {
        return emptyList()
    }

    return textStickers.mapNotNull { textSticker ->
        val size =
            textStickerSizes[textSticker.id]
                ?: return@mapNotNull null

        createTextStickerOverlayForExport(
            text = textSticker.text,
            colorArgb = textSticker.colorArgb,
            rotationDegrees = textSticker.rotationDegrees,
            textStickerOffset = textSticker.offset,
            postcardSize = postcardSize,
            textStickerSize = size,
            fontSizePx = baseFontSizePx * textSticker.scale,
            outlineColorArgb = textSticker.outlineColorArgb
        )
    }
}

/**
 * 라벨은 텍스트 스티커와 같은 이유로 폭이 아니라 fontSizeRatio를 넘긴다 —
 * 화면과 export가 같은 LabelStickerRenderer로 폭을 각자 계산하므로, 미리
 * 잰 값을 실어 보내는 것보다 규칙 하나를 공유하는 편이 어긋날 여지가 없다.
 */
internal fun createLabelStickerOverlayForExport(
    text: String,
    style: LabelTapeStyle,
    rotationDegrees: Float,
    labelStickerOffset: Offset?,
    postcardSize: IntSize,
    labelStickerSize: IntSize,
    fontSizePx: Float,
    customTapeColorArgb: Long? = null
): PostcardImageExporter.LabelStickerOverlay? {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0 ||
        labelStickerSize.width <= 0 ||
        labelStickerSize.height <= 0 ||
        fontSizePx <= 0f
    ) {
        return null
    }

    val resolvedOffset =
        clampStickerOffset(
            offset =
                labelStickerOffset
                    ?: centeredStickerOffset(
                        postcardSize = postcardSize,
                        stickerSize = labelStickerSize
                    ),
            postcardSize = postcardSize,
            stickerSize = labelStickerSize
        )

    return PostcardImageExporter.LabelStickerOverlay(
        text = text,
        style = style,
        rotationDegrees = rotationDegrees,
        normalizedX =
            (resolvedOffset.x /
                    postcardSize.width.toFloat())
                .coerceIn(0f, 1f),
        normalizedY =
            (resolvedOffset.y /
                    postcardSize.height.toFloat())
                .coerceIn(0f, 1f),
        fontSizeRatio =
            fontSizePx / postcardSize.width.toFloat(),
        customTapeColorArgb = customTapeColorArgb
    )
}

/**
 * 아직 크기가 측정되지 않은 라벨(방금 뽑은 직후 등)은 이번 export에서
 * 건너뛴다 — 텍스트 스티커와 같은 이유이며, export는 항상 사용자가 화면에서
 * 한 번 이상 본 뒤에 실행하는 동작이라 이 경로에 도달할 일이 실질적으로 없다.
 */
internal fun createLabelStickerOverlaysForExport(
    labelStickers: List<LabelStickerItem>,
    postcardSize: IntSize,
    labelStickerSizes: Map<String, IntSize>,
    baseFontSizePx: Float
): List<PostcardImageExporter.LabelStickerOverlay> {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0
    ) {
        return emptyList()
    }

    return labelStickers.mapNotNull { labelSticker ->
        val size =
            labelStickerSizes[labelSticker.id]
                ?: return@mapNotNull null

        createLabelStickerOverlayForExport(
            text = labelSticker.text,
            style = labelSticker.style,
            rotationDegrees = labelSticker.rotationDegrees,
            labelStickerOffset = labelSticker.offset,
            postcardSize = postcardSize,
            labelStickerSize = size,
            fontSizePx = baseFontSizePx * labelSticker.scale,
            customTapeColorArgb = labelSticker.customTapeColorArgb
        )
    }
}

/**
 * 마스킹테이프는 사진 스티커·텍스트 스티커와 같이 가장자리 걸침을 허용하지
 * 않는다(clampStickerOffset) — 도장과 달리 우편 소인처럼 걸쳐 보일 이유가
 * 없는 장식 재료라 항상 엽서 안쪽에 완전히 들어오게 한다.
 */
internal fun createMaskingTapeOverlayForExport(
    tape: MaskingTapeItem,
    postcardSize: IntSize,
    tapeSize: IntSize
): PostcardImageExporter.MaskingTapeOverlay? {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0 ||
        tapeSize.width <= 0 ||
        tapeSize.height <= 0
    ) {
        return null
    }

    val resolvedOffset =
        clampStickerOffset(
            offset =
                tape.offset
                    ?: centeredStickerOffset(
                        postcardSize = postcardSize,
                        stickerSize = tapeSize
                    ),
            postcardSize = postcardSize,
            stickerSize = tapeSize
        )

    return PostcardImageExporter.MaskingTapeOverlay(
        normalizedX =
            (resolvedOffset.x /
                    postcardSize.width.toFloat())
                .coerceIn(0f, 1f),
        normalizedY =
            (resolvedOffset.y /
                    postcardSize.height.toFloat())
                .coerceIn(0f, 1f),
        widthRatio =
            tapeSize.width.toFloat() /
                    postcardSize.width.toFloat(),
        heightRatio =
            tapeSize.height.toFloat() /
                    postcardSize.width.toFloat(),
        rotationDegrees = tape.rotationDegrees,
        edgeStyle = tape.edgeStyle,
        baseColorArgb = tape.effectiveBaseColorArgb(),
        patternColorArgb = tape.effectivePatternColorArgb(),
        patternKind = tape.effectivePatternKind(),
        alpha = tape.style.alpha,
        isPhoto = tape.style == MaskingTapeStyle.PHOTO,
        photoUri = tape.photoUri
    )
}

/**
 * maskingTapeSizes[id] 측정값이 아직 없어도(방금 추가한 테이프 등) 조용히
 * 건너뛰지 않고 computeFallbackOverlaySize로 계산한 크기를 사용한다 —
 * 미리보기와 같은 공식(MASKING_TAPE_BASE_WIDTH * tape.scale * tape.lengthScale,
 * MASKING_TAPE_BASE_HEIGHT * tape.scale * tape.thicknessScale)이라 실질적으로
 * 동일한 결과다.
 */
internal fun createMaskingTapeOverlaysForExport(
    maskingTapes: List<MaskingTapeItem>,
    postcardSize: IntSize,
    maskingTapeSizes: Map<String, IntSize>,
    baseMaskingTapeWidthPx: Float,
    baseMaskingTapeHeightPx: Float
): List<PostcardImageExporter.MaskingTapeOverlay> {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0
    ) {
        return emptyList()
    }

    return maskingTapes.mapNotNull { tape ->
        val tapeSize =
            maskingTapeSizes[tape.id]
                ?: computeFallbackOverlaySize(
                    basePxWidth = baseMaskingTapeWidthPx * tape.lengthScale,
                    basePxHeight = baseMaskingTapeHeightPx * tape.thicknessScale,
                    scale = tape.scale
                )

        createMaskingTapeOverlayForExport(
            tape = tape,
            postcardSize = postcardSize,
            tapeSize = tapeSize
        )
    }
}

/**
 * 공유와 갤러리 저장이 같은 앞면 오버레이를 쓰도록 5종 조립을 한 곳에 모은다.
 * 종류별 규칙(도장 가장자리 걸침, 글·라벨의 미측정 건너뛰기 등)은 각 함수가 그대로 맡는다.
 */
internal fun createFrontOverlaysForExport(
    postcardSize: IntSize,
    photoStickers: List<PhotoStickerItem>,
    stickerSizes: Map<String, IntSize>,
    baseStickerPx: Float,
    photoSeals: List<PostcardSealItem>,
    sealSizes: Map<String, IntSize>,
    baseSealPx: Float,
    sealMinVisibleEdgePx: Float,
    capturedAtMillis: Long?,
    textStickers: List<TextStickerItem>,
    textStickerSizes: Map<String, IntSize>,
    baseTextStickerFontPx: Float,
    maskingTapes: List<MaskingTapeItem>,
    maskingTapeSizes: Map<String, IntSize>,
    baseMaskingTapeWidthPx: Float,
    baseMaskingTapeHeightPx: Float,
    labelStickers: List<LabelStickerItem>,
    labelStickerSizes: Map<String, IntSize>,
    baseLabelStickerFontPx: Float
): PostcardImageExporter.FrontOverlays =
    PostcardImageExporter.FrontOverlays(
        stickers =
            createStickerOverlaysForExport(
                photoStickers = photoStickers,
                postcardSize = postcardSize,
                stickerSizes = stickerSizes,
                baseStickerPx = baseStickerPx
            ),
        seals =
            createSealOverlaysForExport(
                photoSeals = photoSeals,
                postcardSize = postcardSize,
                sealSizes = sealSizes,
                baseSealPx = baseSealPx,
                minimumVisibleEdgePx = sealMinVisibleEdgePx,
                capturedAtMillis = capturedAtMillis
            ),
        textStickers =
            createTextStickerOverlaysForExport(
                textStickers = textStickers,
                postcardSize = postcardSize,
                textStickerSizes = textStickerSizes,
                baseFontSizePx = baseTextStickerFontPx
            ),
        maskingTapes =
            createMaskingTapeOverlaysForExport(
                maskingTapes = maskingTapes,
                postcardSize = postcardSize,
                maskingTapeSizes = maskingTapeSizes,
                baseMaskingTapeWidthPx = baseMaskingTapeWidthPx,
                baseMaskingTapeHeightPx = baseMaskingTapeHeightPx
            ),
        labelStickers =
            createLabelStickerOverlaysForExport(
                labelStickers = labelStickers,
                postcardSize = postcardSize,
                labelStickerSizes = labelStickerSizes,
                baseFontSizePx = baseLabelStickerFontPx
            )
    )

/**
 * 편집 패널의 보조 행동(예: 사진에서 색 가져오기)에 쓰는 가벼운 외곽선
 * 버튼. 주요 선택지와 달리 검은 풀폭 버튼으로 강조하지 않고, 아이콘+라벨만
 * 얇은 테두리로 보여 준다.
 */
@Composable
private fun EditorSecondaryButton(
    text: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SurfaceGray),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = BrutalBlack
        ),
        modifier = modifier
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )

        Spacer(
            modifier = Modifier.size(6.dp)
        )

        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun isPositionInsideTapedFilmPhotoBounds(
    position: Offset,
    previewSize: IntSize,
    stampPhotoScale: Float
): Boolean {
    if (previewSize.width <= 0) {
        return false
    }

    val scale =
        previewSize.width / PostcardRenderSpec.LOGICAL_SIZE
    val photoBounds =
        PostcardRenderSpec.layoutFor(
            layoutStyle = "TAPED_FILM",
            stampPhotoScale = stampPhotoScale
        ).photoBounds

    return position.x >= photoBounds.left * scale &&
            position.x <= photoBounds.right * scale &&
            position.y >= photoBounds.top * scale &&
            position.y <= photoBounds.bottom * scale
}

@Composable
private fun PostcardPreviewContent(
    imagePath: String,
    message: String,
    backgroundColorArgb: Long,
    backgroundPattern: String,
    messageFont: String,
    layoutStyle: String,
    capturedAt: Long,
    dateFormat: String,
    messageTextScale: Float = 1f,
    dateTextScale: Float = 1f,
    backgroundPatternDensity: Float = 1f,
    stampPhotoScale: Float = 1f,
    polaroidPhotoScale: Float = 1f,
    photoEdgeBlur: Float = 0f,
    stampPhotoOffsetX: Float = 0f,
    stampPhotoOffsetY: Float = 0f,
    polaroidPhotoOffsetX: Float = 0f,
    polaroidPhotoOffsetY: Float = 0f,
    tapedFilmPhotoOffsetX: Float = 0f,
    tapedFilmPhotoOffsetY: Float = 0f,
    stampPhotoZoom: Float = 1f,
    polaroidPhotoZoom: Float = 1f,
    tapedFilmPhotoZoom: Float = 1f
) {
    val sourceBitmap =
        remember(imagePath) {
            runCatching {
                PostcardRenderSpec.decodeSourceBitmap(
                    File(imagePath)
                )
            }.getOrNull()
        }

    DisposableEffect(sourceBitmap) {
        onDispose {
            if (
                sourceBitmap != null &&
                !sourceBitmap.isRecycled
            ) {
                sourceBitmap.recycle()
            }
        }
    }

    Canvas(
        modifier = Modifier.fillMaxSize()
    ) {
        val bitmap =
            sourceBitmap ?: return@Canvas

        drawIntoCanvas { composeCanvas ->
            PostcardRenderSpec.drawBaseContent(
                canvas = composeCanvas.nativeCanvas,
                sourceBitmap = bitmap,
                backgroundColorArgb = backgroundColorArgb,
                backgroundPattern = backgroundPattern,
                message = message,
                messageFont = messageFont,
                layoutStyle = layoutStyle,
                capturedAt = capturedAt,
                dateFormat = dateFormat,
                targetSize = size.width,
                messageTextScale = messageTextScale,
                dateTextScale = dateTextScale,
                backgroundPatternDensity = backgroundPatternDensity,
                stampPhotoScale = stampPhotoScale,
                polaroidPhotoScale = polaroidPhotoScale,
                photoEdgeBlur = photoEdgeBlur,
                stampPhotoOffsetX = stampPhotoOffsetX,
                stampPhotoOffsetY = stampPhotoOffsetY,
                polaroidPhotoOffsetX = polaroidPhotoOffsetX,
                polaroidPhotoOffsetY = polaroidPhotoOffsetY,
                tapedFilmPhotoOffsetX = tapedFilmPhotoOffsetX,
                tapedFilmPhotoOffsetY = tapedFilmPhotoOffsetY,
                stampPhotoZoom = stampPhotoZoom,
                polaroidPhotoZoom = polaroidPhotoZoom,
                tapedFilmPhotoZoom = tapedFilmPhotoZoom
            )
        }
    }
}

/**
 * 앞↔뒤 page-turn 접힘선의 위치와 방향. 오른쪽 아래 모서리(anchor, 종이
 * dog-ear 관용구가 흔히 쓰이는 자리)에서 왼쪽 위 모서리(opposite)로 이어지는
 * 대각선 위를 진행률만큼 이동하는 한 점(point)과, 그 대각선 방향
 * (alongDiagonal) · 대각선에 수직인 접힘선 방향(perpendicular).
 */
private data class CornerFoldCrease(
    val point: Offset,
    val alongDiagonal: Offset,
    val perpendicular: Offset
)

private fun cornerFoldCrease(size: Size, revealProgress: Float): CornerFoldCrease? {
    val anchor = Offset(size.width, size.height)
    val opposite = Offset(0f, 0f)
    val diagonal = opposite - anchor
    val diagonalLength = sqrt(diagonal.x * diagonal.x + diagonal.y * diagonal.y)
    if (diagonalLength <= 0f) {
        return null
    }
    val diagonalDir = Offset(diagonal.x / diagonalLength, diagonal.y / diagonalLength)
    val perpDir = Offset(-diagonalDir.y, diagonalDir.x)
    val progress = revealProgress.coerceIn(0f, 1f)
    return CornerFoldCrease(
        point = anchor + diagonal * progress,
        alongDiagonal = diagonalDir,
        perpendicular = perpDir
    )
}

private fun halfPlaneQuad(crease: CornerFoldCrease, size: Size, towardAnchor: Boolean): Path {
    val big = 4f * max(size.width, size.height) + 1f
    val sign = if (towardAnchor) -1f else 1f
    val q1 = crease.point + crease.perpendicular * big
    val q2 = crease.point - crease.perpendicular * big
    val q3 = q2 + crease.alongDiagonal * (sign * big)
    val q4 = q1 + crease.alongDiagonal * (sign * big)
    return Path().apply {
        moveTo(q1.x, q1.y)
        lineTo(q2.x, q2.y)
        lineTo(q3.x, q3.y)
        lineTo(q4.x, q4.y)
        close()
    }
}

/**
 * 접힘선 기준으로 정사각형을 "이미 넘어간 쪽"(revealed)과 "아직 안 넘어간
 * 쪽"(remaining=!revealed)으로 나눈다. 손가락으로 모서리를 잡고 대각선으로
 * 넘기면 생기는 삼각형이 점점 커지는 모양을 흉내내기 위함 — 단순 반투명
 * crossfade나 중앙축 3D 회전과는 다른, Path 기반 2D 클리핑이다.
 */
private fun cornerFoldClipPath(
    size: Size,
    revealProgress: Float,
    revealed: Boolean
): Path {
    val square = Path().apply {
        addRect(Rect(0f, 0f, size.width, size.height))
    }
    val progress = revealProgress.coerceIn(0f, 1f)
    if (progress <= 0f) {
        return if (revealed) Path() else square
    }
    if (progress >= 1f) {
        return if (revealed) square else Path()
    }
    val crease = cornerFoldCrease(size, progress) ?: return if (revealed) Path() else square
    val halfPlaneFromAnchor = halfPlaneQuad(crease, size, towardAnchor = true)
    val result = Path()
    result.op(
        square,
        halfPlaneFromAnchor,
        if (revealed) PathOperation.Intersect else PathOperation.Difference
    )
    return result
}

/**
 * 접힘선 바로 옆, 방금 드러난 면(revealed) 쪽에 접혀 올라간 종이가 드리우는
 * 옅은 그림자를 얹는다. remaining 쪽 접힘선 옆은 [drawCornerFoldFlap]의 종이
 * 날개가 덮으므로 따로 그리지 않는다. 이게 없으면 단순 대각선 wipe처럼 보인다.
 */
private fun DrawScope.drawCornerFoldCreaseShade(
    revealProgress: Float,
    revealed: Boolean,
    bandWidthPx: Float
) {
    val progress = revealProgress.coerceIn(0f, 1f)
    if (!revealed || progress <= 0f || progress >= 1f || bandWidthPx <= 0f) {
        return
    }
    val crease = cornerFoldCrease(size, progress) ?: return
    val square = Path().apply {
        addRect(Rect(0f, 0f, size.width, size.height))
    }
    val sign = if (revealed) -1f else 1f
    val farPoint = crease.point + crease.alongDiagonal * (sign * bandWidthPx)
    val nearEdgeQuad = Path().apply {
        val q1 = crease.point + crease.perpendicular * (2f * max(size.width, size.height))
        val q2 = crease.point - crease.perpendicular * (2f * max(size.width, size.height))
        val q3 = farPoint - crease.perpendicular * (2f * max(size.width, size.height))
        val q4 = farPoint + crease.perpendicular * (2f * max(size.width, size.height))
        moveTo(q1.x, q1.y)
        lineTo(q2.x, q2.y)
        lineTo(q3.x, q3.y)
        lineTo(q4.x, q4.y)
        close()
    }
    val bandPath = Path().apply {
        op(square, nearEdgeQuad, PathOperation.Intersect)
    }
    drawPath(
        path = bandPath,
        brush = Brush.linearGradient(
            colors = listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent),
            start = crease.point,
            end = farPoint
        )
    )
}

/**
 * 넘어가는 면(remaining)의 모서리 부분이 접힘선을 따라 접혀 올라간 종이 날개.
 * 방문 달력 Page Curl처럼 같은 인쇄면을 접힘선에 반사해 다시 그리고 그 위를
 * 반대쪽 면의 종이색으로 덮어, 앞뒤가 한 장의 종이로 이어져 보이게 한다.
 * 비트맵 캡처 없이 live 콘텐츠를 한 번 더 replay할 뿐이고, 날개는 엽서
 * 사각형 밖으로 나가지 않는다(후반부엔 남은 면 전체를 덮으며 줄어든다).
 */
private fun ContentDrawScope.drawCornerFoldFlap(
    revealProgress: Float,
    flapPaperColor: Color,
    curlShadePx: Float
) {
    val progress = revealProgress.coerceIn(0f, 1f)
    if (progress <= 0f || progress >= 1f) {
        return
    }
    val crease = cornerFoldCrease(size, progress) ?: return
    val lifted = cornerFoldClipPath(size, progress, revealed = true)
    val reflection = Matrix().apply {
        setCreaseReflection(crease.point, crease.alongDiagonal)
    }
    val flap = Path().apply {
        addPath(lifted)
        transform(reflection)
    }
    clipRect(0f, 0f, size.width, size.height) {
        withTransform({ transform(reflection) }) {
            clipPath(lifted) {
                this@drawCornerFoldFlap.drawContent()
                drawRect(flapPaperColor.copy(alpha = 0.955f))
            }
        }
        clipPath(flap) {
            // 접힘선 쪽은 종이가 둥글게 말려 빛을 덜 받고, 날개 끝으로 갈수록 평평해진다.
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.10f), Color.Transparent),
                    start = crease.point,
                    end = crease.point + crease.alongDiagonal * curlShadePx
                )
            )
        }
        drawPath(
            path = flap,
            color = Color.Black.copy(alpha = 0.10f),
            style = Stroke(width = density)
        )
    }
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
    val photoColorExtractionState by viewModel.photoColorExtractionState.collectAsState()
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

    var showMessageDialog by remember {
        mutableStateOf(false)
    }

    var messageDraft by remember {
        mutableStateOf("")
    }

    val photoStickers by viewModel.photoStickers.collectAsState()
    val selectedStickerId by viewModel.selectedStickerId.collectAsState()
    val latestPhotoStickers by rememberUpdatedState(photoStickers)
    val canUndoSticker by viewModel.canUndoSticker.collectAsState()
    val canRedoSticker by viewModel.canRedoSticker.collectAsState()

    val photoSeals by viewModel.photoSeals.collectAsState()
    val selectedSealId by viewModel.selectedSealId.collectAsState()
    val latestPhotoSeals by rememberUpdatedState(photoSeals)
    val canUndoSeal by viewModel.canUndoSeal.collectAsState()
    val canRedoSeal by viewModel.canRedoSeal.collectAsState()

    val textStickers by viewModel.textStickers.collectAsState()
    val selectedTextStickerId by viewModel.selectedTextStickerId.collectAsState()
    val latestTextStickers by rememberUpdatedState(textStickers)
    val canUndoTextSticker by viewModel.canUndoTextSticker.collectAsState()
    val canRedoTextSticker by viewModel.canRedoTextSticker.collectAsState()
    val labelStickers by viewModel.labelStickers.collectAsState()
    val selectedLabelStickerId by viewModel.selectedLabelStickerId.collectAsState()
    val latestLabelStickers by rememberUpdatedState(labelStickers)
    val canUndoLabelSticker by viewModel.canUndoLabelSticker.collectAsState()
    val canRedoLabelSticker by viewModel.canRedoLabelSticker.collectAsState()

    val photoMaskingTapes by viewModel.photoMaskingTapes.collectAsState()
    val selectedMaskingTapeId by viewModel.selectedMaskingTapeId.collectAsState()
    val latestPhotoMaskingTapes by rememberUpdatedState(photoMaskingTapes)
    val canUndoMaskingTape by viewModel.canUndoMaskingTape.collectAsState()
    val canRedoMaskingTape by viewModel.canRedoMaskingTape.collectAsState()

    val doodleStrokes by viewModel.doodleStrokes.collectAsState()
    val latestDoodleStrokes by rememberUpdatedState(doodleStrokes)
    val canUndoDoodle by viewModel.canUndoDoodle.collectAsState()
    val canRedoDoodle by viewModel.canRedoDoodle.collectAsState()
    val canUndoPhotoTransform by viewModel.canUndoPhotoTransform.collectAsState()
    val canRedoPhotoTransform by viewModel.canRedoPhotoTransform.collectAsState()
    var stampPhotoScaleDragSnapshotTaken by remember {
        mutableStateOf(false)
    }
    var polaroidPhotoScaleDragSnapshotTaken by remember {
        mutableStateOf(false)
    }
    var photoEdgeBlurDragSnapshotTaken by remember {
        mutableStateOf(false)
    }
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
    val latestDoodleTool by rememberUpdatedState(doodleTool)
    var doodleColorArgb by remember {
        mutableStateOf(SealInkBlack.toArgb().toLong() and 0xFFFFFFFFL)
    }
    val latestDoodleColorArgb by rememberUpdatedState(doodleColorArgb)
    var doodleWidth by remember {
        mutableStateOf(DoodleStrokeWidth.MEDIUM)
    }
    val latestDoodleWidth by rememberUpdatedState(doodleWidth)
    var currentDoodleStrokePoints by remember {
        mutableStateOf(listOf<DoodlePoint>())
    }
    // 152일차: 그리는 중인 획의 id를 손을 뗄 때까지 고정한다. 연필·색연필의 2차 종이 결
    // 패스가 획 id로 정해지므로, 미리보기와 확정 획이 같은 id여야 손을 뗄 때 질감이 바뀌지 않는다.
    var currentDoodleStrokeId by remember {
        mutableStateOf(UUID.randomUUID().toString())
    }
    var isDrawingDoodle by remember {
        mutableStateOf(false)
    }
    // 그리는 중인 획의 도구·색·굵기. 획을 시작할 때 고정해서, 도중에 작업대에서 다른
    // 도구를 집거나 내려놓아도 이 획은 시작한 도구로 끝난다(바뀐 선택은 다음 획부터).
    var activeDoodleStrokeStyle by remember {
        mutableStateOf<DoodleStrokeStyle?>(null)
    }

    /** 낙서가 직선 입력으로 전환된 순간을 손끝으로 알리는 데만 쓴다. */
    val hapticFeedback = LocalHapticFeedback.current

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
    // 라벨 스티커 붙이기(조준 + 핀셋 손) 연출 상태. 사진 스티커와 같은 문법이다.
    val labelStickerPlaceSession = remember { LabelStickerPlaceSession() }
    // 텍스트 스티커 붙이기(조준 + 핀셋 손) 연출 상태. 미리보기가 잰 실제 크기를 함께 둔다.
    val textStickerPlaceSession = remember { TextStickerPlaceSession() }
    var textStickerAimSize by remember { mutableStateOf(IntSize.Zero) }
    // 마스킹테이프 붙이기(조준 + 쓸어 붙이는 손) 연출 상태. 스티커와 같은 문법이다.
    val maskingTapePlaceSession = remember { MaskingTapePlaceSession() }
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
    val stickerScaleHandleTouchSize = 44.dp
    val stickerScaleHandleVisibleSize = 24.dp
    val stickerScaleHandleTouchPx = with(LocalDensity.current) {
        stickerScaleHandleTouchSize.toPx()
    }
    val context = LocalContext.current

    var showCustomColorDialog by rememberSaveable {
        mutableStateOf(false)
    }

    val customizationPagerState = rememberPagerState(
        pageCount = { 7 }
    )
    val latestCustomizationPage by rememberUpdatedState(
        customizationPagerState.currentPage
    )
    val customizationPagerScope = rememberCoroutineScope()
    val customizationPageLabels = remember {
        listOf("사진", "배경", "글귀", "스티커", "테이프", "도장", "낙서")
    }
    // 102일차: 기능마다 잡지에서 오려낸 인쇄 삽화(drawable-nodpi/editor_cutout_*.png).
    val customizationPageIcons = remember {
        listOf(
            R.drawable.editor_cutout_photo,
            R.drawable.editor_cutout_background,
            R.drawable.editor_cutout_text,
            R.drawable.editor_cutout_sticker,
            R.drawable.editor_cutout_tape,
            R.drawable.editor_cutout_stamp,
            R.drawable.editor_cutout_doodle
        )
    }

    /**
     * "사진" 탭 안의 레이아웃 선택과 사진 편집(크기·블러)을 하위 선택으로
     * 나눈다. 엽서 데이터가 아니라 지금 어떤 패널을 보여줄지만 나타내는
     * 값이라 Room·ViewModel로 확장하지 않고 화면 로컬 상태로 둔다.
     */
    var photoSubTabIndex by rememberSaveable {
        mutableStateOf(0)
    }

    /**
     * "배경" 탭 안의 색상 선택(프리셋/기타 색상/사진에서 가져오기)과 패턴
     * 선택(종류/세기)을 하위 선택으로 나눈다. 엽서 데이터가 아니라 지금
     * 어떤 패널을 보여줄지만 나타내는 값이라 Room·ViewModel로 확장하지
     * 않고 화면 로컬 상태로 둔다.
     */
    var backgroundSubTabIndex by rememberSaveable {
        mutableStateOf(0)
    }

    /**
     * "스티커" 탭 안에 사진·텍스트·라벨 세 패널이 한 번에 세로로 쌓여 있던 것을
     * 하위 선택 칩으로 나눈다. 엽서 데이터가 아니라 지금 어떤 패널을 보여줄지
     * 만 나타내는 값이라 Room·ViewModel로 확장하지 않고 화면 로컬 상태로 둔다.
     * 기본값은 기존 최상단이던 사진 스티커(0)를 유지한다.
     */
    var stickerSubTabIndex by rememberSaveable {
        mutableStateOf(0)
    }

    /**
     * 마스킹테이프 탭의 생성 방식(기본 디자인/커스텀/사진) 선택. 54일차부터
     * stickerSubTabIndex와 같은 방식(고정 하단 EditorSubcategoryNavBar가
     * 값을 바꾸고, MaskingTapePickerPanel은 결과만 받아 콘텐츠를 나눔)으로
     * 다룬다 — 화면 로컬 상태라 Room·ViewModel로 확장하지 않는다.
     */
    var maskingTapeCreationTabIndex by rememberSaveable {
        mutableStateOf(0)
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

    val selectedPattern =
        remember(postcard?.backgroundPattern) {
            PostcardBackgroundPattern.entries
                .firstOrNull { pattern ->
                    pattern.name ==
                            postcard?.backgroundPattern
                }
                ?: PostcardBackgroundPattern.NONE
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

    val messageTextScalePercent =
        ((postcard?.messageTextScale ?: 1f) * 100f)
            .roundToInt()

    val backgroundPatternDensityPercent =
        (
            (postcard?.backgroundPatternDensity ?: 1f) *
                    100f
            ).roundToInt()

    val stampPhotoScalePercent =
        ((postcard?.stampPhotoScale ?: 1f) * 100f)
            .roundToInt()

    val polaroidPhotoScalePercent =
        ((postcard?.polaroidPhotoScale ?: 1f) * 100f)
            .roundToInt()

    val photoEdgeBlurPercent =
        ((postcard?.photoEdgeBlur ?: 0f) * 100f)
            .roundToInt()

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
    val navigateBackAfterPendingStyleSaves: () -> Unit = {
        if (deleteState !is PostcardDeleteState.Deleting) {
            exitScope.launch {
                viewModel.awaitPendingStyleSaves()
                onNavigateBack()
            }
        }
    }

    BackHandler {
        navigateBackAfterPendingStyleSaves()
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

    // 110일차: 스티커 통 칸을 열 때마다 통 목록을 새로 읽는다(갤러리에서 뺀 조각 반영).
    val stashedPhotoStickers by viewModel.stashedPhotoStickers.collectAsState()

    LaunchedEffect(customizationPagerState.currentPage, stickerSubTabIndex) {
        if (
            customizationPagerState.currentPage == STICKER_TAB_PAGE_INDEX &&
            stickerSubTabIndex == STICKER_STASH_SUB_TAB_INDEX
        ) {
            viewModel.loadStashedPhotoStickers()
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
                cutoutSilhouette = cutoutSilhouette
            )
            .forEach(::discardPhotoStickerAimOriginal)
        pendingStashedStickerShape =
            (photoStickerPlaceSession.phase as? PhotoStickerPlacePhase.Aiming)
                ?.let { aim -> stashed.shapeFor(aim.stickerId) }
    }

    // 사진 스티커 탭을 벗어나거나 뒷면으로 바뀌면 조준을 접는다(스티커 생성 없음).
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

    // 새 테이프는 바로 붙이지 않고 조준부터 한다. 조준할 수 없는 상태(엽서 크기를 아직
    // 모르거나, 사진을 복사하는 사이 탭·화면이 바뀜)면 예전처럼 가운데에 바로 붙인다.
    fun startMaskingTapeAim(draft: MaskingTapeItem) {
        val canAim =
            postcardPreviewSize != IntSize.Zero &&
                    customizationPagerState.currentPage == MASKING_TAPE_TAB_PAGE_INDEX &&
                    !isBackFace
        if (!canAim) {
            viewModel.addPlacedMaskingTape(draft)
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
            maskingTapePlaceSession.abandon()
                .forEach(::discardMaskingTapeAimDraft)
        }
    }

    // 도장과 같은 규칙: 조준 중 뒤로가기는 조준만 취소하고, 핀셋 손이 움직이는
    // 짧은 동안에는 뒤로가기를 흘려보낸다.
    BackHandler(
        enabled = photoStickerPlaceSession.isAiming || photoStickerPlaceSession.isPlacing
    ) {
        photoStickerPlaceSession.cancelAiming()
            .forEach(::discardPhotoStickerAimOriginal)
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

    LaunchedEffect(deleteState) {
        when (val currentDeleteState = deleteState) {
            is PostcardDeleteState.Deleted -> {
                onNavigateBack()
            }

            is PostcardDeleteState.Error -> {
                Toast.makeText(
                    context,
                    currentDeleteState.message,
                    Toast.LENGTH_SHORT
                ).show()
                viewModel.acknowledgeDeleteError()
            }

            else -> Unit
        }
    }

    LaunchedEffect(futureMailSendState) {
        when (val currentFutureMailSendState = futureMailSendState) {
            is FutureMailSendState.Sent -> {
                onNavigateBack()
            }

            is FutureMailSendState.Error -> {
                Toast.makeText(
                    context,
                    currentFutureMailSendState.message,
                    Toast.LENGTH_SHORT
                ).show()
                viewModel.acknowledgeFutureMailSendError()
            }

            else -> Unit
        }
    }

    LaunchedEffect(backgroundUpdateState) {
        if (backgroundUpdateState is BackgroundUpdateState.Success) {
            viewModel.resetBackgroundUpdateState()
        }
    }

    LaunchedEffect(layoutUpdateState) {
        if (layoutUpdateState is LayoutUpdateState.Success) {
            viewModel.resetLayoutUpdateState()
        }
    }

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

                val updatedStickers = photoStickers.map { sticker ->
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

                viewModel.setPhotoStickers(updatedStickers)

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

    LaunchedEffect(confirmSaveState) {
        when (confirmSaveState) {
            is ConfirmSaveState.Saved -> {
                Toast.makeText(
                    context,
                    "꾸미기를 저장했어!",
                    Toast.LENGTH_SHORT
                ).show()
                viewModel.acknowledgeConfirmSaveResult()
            }

            is ConfirmSaveState.Failed -> {
                Toast.makeText(
                    context,
                    "꾸미기를 저장하지 못했어. 다시 시도해줘.",
                    Toast.LENGTH_SHORT
                ).show()
                viewModel.acknowledgeConfirmSaveResult()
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
     * 배경색 HSV 피커(PostcardCustomColorPicker) 전용 — controlsEnabled에서
     * backgroundUpdateState 조건만 뺀 값. updateBackgroundColor()는 HSV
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

    LaunchedEffect(shareState) {
        val currentShareState = shareState
        if (currentShareState is ShareState.Error) {
            Toast.makeText(
                context,
                currentShareState.message,
                Toast.LENGTH_SHORT
            ).show()
            viewModel.resetShareState()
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
            // 125일차: 상단바 56dp + 구분선 1dp 아래에 기존과 같은 7dp 간격을 두도록
            // 바가 8dp 얇아진 만큼 엽서도 72dp → 64dp로 함께 올린다.
            Spacer(
                modifier = Modifier.height(64.dp)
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth(
                            postcardPreviewWidthFraction
                        )
                ) {
                if (!isBackFace || isFlipAnimating) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .drawWithContent {
                                val legProgress = if (isBackFace) {
                                    (flipRotation.value / 180f).coerceIn(0f, 1f)
                                } else {
                                    1f - (flipRotation.value / 180f).coerceIn(0f, 1f)
                                }
                                val foldPath = cornerFoldClipPath(
                                    size = size,
                                    revealProgress = legProgress,
                                    revealed = !isBackFace
                                )
                                clipPath(foldPath) {
                                    this@drawWithContent.drawContent()
                                }
                                if (isFlipAnimating) {
                                    drawCornerFoldCreaseShade(
                                        revealProgress = legProgress,
                                        revealed = !isBackFace,
                                        bandWidthPx = 24f * density
                                    )
                                    if (isBackFace) {
                                        // 앞면이 넘어가는 중: 날개에 보이는 건 뒷면 종이.
                                        drawCornerFoldFlap(
                                            revealProgress = legProgress,
                                            flapPaperColor = PaperSurface,
                                            curlShadePx = 40f * density
                                        )
                                    }
                                }
                            }
                            .clip(RectangleShape)
                            .background(
                                color = Color(
                                    pc.backgroundColorArgb
                                ),
                                shape = RectangleShape
                            )
                            .onSizeChanged { size ->
                                postcardPreviewSize = size
                            }
                            .onGloballyPositioned {
                                postcardPositionInRoot = it.positionInRoot()
                            }
                            .pointerInput(
                                selectedLayout
                            ) {
                                val panSensitivity = 0.45f
                                var tapedFilmDragArmed = true
                                var photoTransformGestureSnapshotPending = true

                                coroutineScope {
                                    launch {
                                        awaitEachGesture {
                                            val down =
                                                awaitFirstDown(
                                                    requireUnconsumed = false
                                                )
                                            tapedFilmDragArmed =
                                                selectedLayout !=
                                                        PostcardLayoutStyle.TAPED_FILM ||
                                                        isPositionInsideTapedFilmPhotoBounds(
                                                            position = down.position,
                                                            previewSize = postcardPreviewSize,
                                                            stampPhotoScale =
                                                                latestPostcard
                                                                    ?.stampPhotoScale
                                                                    ?: 1f
                                                        )
                                            photoTransformGestureSnapshotPending = true
                                        }
                                    }

                                    launch {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        if (
                                            !latestControlsEnabled ||
                                            latestCustomizationPage ==
                                            DOODLE_TAB_PAGE_INDEX ||
                                            latestCustomizationPage ==
                                            MASKING_TAPE_TAB_PAGE_INDEX
                                        ) {
                                            // 마스킹테이프 탭에서는 사진 레이어의 pan/zoom을
                                            // 꺼둔다 — 그렇지 않으면 이 Box(부모)와 개별
                                            // 마스킹테이프(자식)가 같은 두 손가락을 동시에
                                            // transform gesture로 해석하려 경쟁해서, 손가락
                                            // 하나가 얇은 테이프 밖으로 살짝만 벗어나도
                                            // 사진이 확대되며 테이프 pinch가 먹히지 않았다.
                                            return@detectTransformGestures
                                        }

                                        if (
                                            selectedLayout ==
                                                    PostcardLayoutStyle.TAPED_FILM &&
                                                    !tapedFilmDragArmed
                                        ) {
                                            return@detectTransformGestures
                                        }

                                        val current =
                                            latestPostcard
                                                ?: return@detectTransformGestures

                                        if (photoTransformGestureSnapshotPending) {
                                            viewModel.recordPhotoTransformSnapshotForUndo()
                                            photoTransformGestureSnapshotPending = false
                                        }

                                        val oldOffsetX =
                                            when (selectedLayout) {
                                                PostcardLayoutStyle.POLAROID ->
                                                    current.polaroidPhotoOffsetX
                                                PostcardLayoutStyle.TAPED_FILM ->
                                                    current.tapedFilmPhotoOffsetX
                                                PostcardLayoutStyle.STAMP,
                                                PostcardLayoutStyle.LETTER ->
                                                    current.stampPhotoOffsetX
                                            }
                                        val oldOffsetY =
                                            when (selectedLayout) {
                                                PostcardLayoutStyle.POLAROID ->
                                                    current.polaroidPhotoOffsetY
                                                PostcardLayoutStyle.TAPED_FILM ->
                                                    current.tapedFilmPhotoOffsetY
                                                PostcardLayoutStyle.STAMP,
                                                PostcardLayoutStyle.LETTER ->
                                                    current.stampPhotoOffsetY
                                            }
                                        val oldZoom =
                                            when (selectedLayout) {
                                                PostcardLayoutStyle.POLAROID ->
                                                    current.polaroidPhotoZoom
                                                PostcardLayoutStyle.TAPED_FILM ->
                                                    current.tapedFilmPhotoZoom
                                                PostcardLayoutStyle.STAMP,
                                                PostcardLayoutStyle.LETTER ->
                                                    current.stampPhotoZoom
                                            }

                                        val newZoom =
                                            (oldZoom * zoom).coerceIn(1f, 3f)

                                        val newOffsetX =
                                            if (postcardPreviewSize.width > 0) {
                                                (
                                                        oldOffsetX -
                                                                (pan.x / postcardPreviewSize.width) *
                                                                panSensitivity * 2f
                                                        ).coerceIn(-1f, 1f)
                                            } else {
                                                oldOffsetX
                                            }
                                        val newOffsetY =
                                            if (postcardPreviewSize.height > 0) {
                                                (
                                                        oldOffsetY -
                                                                (pan.y / postcardPreviewSize.height) *
                                                                panSensitivity * 2f
                                                        ).coerceIn(-1f, 1f)
                                            } else {
                                                oldOffsetY
                                            }

                                        when (selectedLayout) {
                                            PostcardLayoutStyle.POLAROID -> {
                                                viewModel.setPolaroidPhotoOffsetPreview(
                                                    newOffsetX,
                                                    newOffsetY
                                                )
                                                viewModel.savePolaroidPhotoOffset(
                                                    newOffsetX,
                                                    newOffsetY
                                                )
                                                viewModel.setPolaroidPhotoZoomPreview(newZoom)
                                                viewModel.savePolaroidPhotoZoom(newZoom)
                                            }

                                            PostcardLayoutStyle.TAPED_FILM -> {
                                                viewModel.setTapedFilmPhotoOffsetPreview(
                                                    newOffsetX,
                                                    newOffsetY
                                                )
                                                viewModel.saveTapedFilmPhotoOffset(
                                                    newOffsetX,
                                                    newOffsetY
                                                )
                                                viewModel.setTapedFilmPhotoZoomPreview(newZoom)
                                                viewModel.saveTapedFilmPhotoZoom(newZoom)
                                            }

                                            PostcardLayoutStyle.STAMP,
                                            PostcardLayoutStyle.LETTER -> {
                                                viewModel.setStampPhotoOffsetPreview(
                                                    newOffsetX,
                                                    newOffsetY
                                                )
                                                viewModel.saveStampPhotoOffset(
                                                    newOffsetX,
                                                    newOffsetY
                                                )
                                                viewModel.setStampPhotoZoomPreview(newZoom)
                                                viewModel.saveStampPhotoZoom(newZoom)
                                            }
                                        }
                                    }
                                    }
                                }
                            }
                    ) {
                        PostcardPreviewContent(
                            imagePath = pc.imagePath,
                            message = pc.message,
                            backgroundColorArgb =
                                pc.backgroundColorArgb,
                            backgroundPattern =
                                selectedPattern.name,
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
                                pc.backgroundPatternDensity,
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
                                pc.tapedFilmPhotoZoom
                        )

                        // 마스킹테이프는 "사진 위에 붙이는 얇은 다꾸 재료"라는 제품
                        // 의미상 사진 바로 위, 스티커·도장·텍스트 스티커보다는 아래에
                        // 그린다 — Export(PostcardImageExporter.createPostcardBitmap)도
                        // 같은 순서로 그려 화면과 저장 결과의 z-order를 맞춘다.
                        photoMaskingTapes.forEach { tape ->
                            val isMaskingTapeSelected =
                                tape.id == selectedMaskingTapeId
                            val isMaskingTapeVisuallySelected =
                                isMaskingTapeSelected &&
                                        latestCustomizationPage ==
                                        MASKING_TAPE_TAB_PAGE_INDEX
                            val currentMaskingTapeOffset =
                                tape.offset

                            val maskingTapePositionModifier =
                                if (currentMaskingTapeOffset == null) {
                                    Modifier.align(
                                        Alignment.Center
                                    )
                                } else {
                                    Modifier
                                        .align(
                                            Alignment.TopStart
                                        )
                                        .offset {
                                            IntOffset(
                                                x = currentMaskingTapeOffset.x
                                                    .roundToInt(),
                                                y = currentMaskingTapeOffset.y
                                                    .roundToInt()
                                            )
                                        }
                                }

                            // 131일차: 붙은 테이프를 잡으면 낮게 들리고 놓으면 밀착(그리기 전용).
                            val tapeLift =
                                rememberDecorationLiftState(tape.id, MaskingTapeLiftSpec)

                            Box(
                                modifier = maskingTapePositionModifier
                                    .size(
                                        width = MASKING_TAPE_BASE_WIDTH * tape.scale * tape.lengthScale,
                                        height = MASKING_TAPE_BASE_HEIGHT * tape.scale * tape.thicknessScale
                                    )
                                    .decorationLiftTransform(tapeLift)
                                    .graphicsLayer {
                                        rotationZ = tape.rotationDegrees
                                    }
                                    .onSizeChanged { size ->
                                        maskingTapeSizes += (tape.id to size)
                                    }
                                    .then(
                                        if (
                                            latestCustomizationPage ==
                                            MASKING_TAPE_TAB_PAGE_INDEX
                                        ) {
                                            Modifier.pointerInput(
                                        tape.id,
                                        postcardPreviewSize,
                                        tapeLift
                                    ) {
                                        var maskingTapeGestureSnapshotPending = true

                                        coroutineScope {
                                            launch {
                                                // 131일차: 닿음·이동·뗌만 지켜본다(소비 없음).
                                                trackDecorationLift(tapeLift) { localDelta ->
                                                    val current =
                                                        latestPhotoMaskingTapes.find {
                                                            it.id == tape.id
                                                        } ?: tape
                                                    localStickerDeltaToParent(
                                                        localDelta = localDelta,
                                                        rotationDegrees = current.rotationDegrees,
                                                        flipHorizontal = false,
                                                        flipVertical = false
                                                    ).x
                                                }
                                            }
                                            launch {
                                                awaitEachGesture {
                                                    awaitFirstDown(
                                                        requireUnconsumed = false
                                                    )
                                                    maskingTapeGestureSnapshotPending = true
                                                }
                                            }
                                            launch {
                                                detectTapGestures(
                                                    onTap = {
                                                        viewModel.setSelectedMaskingTapeId(
                                                            if (selectedMaskingTapeId == tape.id) {
                                                                null
                                                            } else {
                                                                tape.id
                                                            }
                                                        )
                                                    }
                                                )
                                            }
                                            launch {
                                                // 마스킹테이프는 캔버스에서 한 손가락 이동만
                                                // 담당한다 — 크기(scale)/회전은 편집 패널
                                                // slider로 옮겨졌다(45일차). zoom/rotationChange는
                                                // 더 이상 반영하지 않는다.
                                                detectTransformGestures { _, pan, _, _ ->
                                                    val currentTape =
                                                        latestPhotoMaskingTapes.find {
                                                            it.id == tape.id
                                                        } ?: return@detectTransformGestures

                                                    if (maskingTapeGestureSnapshotPending) {
                                                        viewModel.recordMaskingTapeSnapshotForUndo()
                                                        maskingTapeGestureSnapshotPending = false
                                                    }

                                                    val currentSize =
                                                        maskingTapeSizes[tape.id]
                                                            ?: IntSize.Zero

                                                    val oldOffset =
                                                        currentTape.offset
                                                            ?: centeredStickerOffset(
                                                                postcardSize = postcardPreviewSize,
                                                                stickerSize = currentSize
                                                            )

                                                    val parentDelta =
                                                        localStickerDeltaToParent(
                                                            localDelta = pan,
                                                            rotationDegrees = currentTape.rotationDegrees,
                                                            flipHorizontal = false,
                                                            flipVertical = false
                                                        )

                                                    val newOffset =
                                                        clampStickerOffset(
                                                            offset = oldOffset + parentDelta,
                                                            postcardSize = postcardPreviewSize,
                                                            stickerSize = currentSize
                                                        )

                                                    viewModel.setSelectedMaskingTapeId(tape.id)
                                                    viewModel.setPhotoMaskingTapes(
                                                        latestPhotoMaskingTapes.map {
                                                            if (it.id == tape.id) {
                                                                it.copy(offset = newOffset)
                                                            } else {
                                                                it
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .then(
                                        if (isMaskingTapeVisuallySelected) {
                                            Modifier.border(
                                                width = 2.dp,
                                                color = GraphiteAccent,
                                                shape = RoundedCornerShape(4.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                MaskingTapeContent(
                                    tape = tape,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .decorationLiftShadow(
                                            tapeLift,
                                            tape.rotationDegrees
                                        )
                                )
                            }
                        }

                        photoStickers.forEach { sticker ->
                            val isSelected =
                                sticker.id == selectedStickerId
                            val isVisuallySelected =
                                isSelected &&
                                        latestCustomizationPage ==
                                        STICKER_TAB_PAGE_INDEX &&
                                        stickerSubTabIndex == 0
                            val perStickerEditMode =
                                if (isSelected) {
                                    resolvedStickerEditMode
                                } else {
                                    StickerEditMode.Move
                                }
                            val currentOffset =
                                sticker.offset

                            val stickerPositionModifier =
                                if (currentOffset == null) {
                                    Modifier.align(
                                        Alignment.Center
                                    )
                                } else {
                                    Modifier
                                        .align(
                                            Alignment.TopStart
                                        )
                                        .offset {
                                            IntOffset(
                                                x = currentOffset.x
                                                    .roundToInt(),
                                                y = currentOffset.y
                                                    .roundToInt()
                                            )
                                        }
                                }

                            val renderedEdgeStyle =
                                sticker.renderedEdgeStyle()
                            // 오림 외곽은 style·seed로만 정해지므로 제스처 중 매 프레임
                            // 다시 계산하지 않고 재사용한다.
                            val paperSpec =
                                remember(renderedEdgeStyle, sticker.edgeSeed) {
                                    photoStickerPaperSpec(
                                        style = renderedEdgeStyle,
                                        edgeSeed = sticker.edgeSeed
                                    )
                                }

                            // 같은 modifier 인스턴스를 재사용해야 제스처로 재구성될 때
                            // 종이 path·망점 shader 캐시(drawWithCache)가 유지된다.
                            val paperModifier =
                                remember(
                                    paperSpec,
                                    sticker.flipHorizontal,
                                    sticker.flipVertical,
                                    isVisuallySelected
                                ) {
                                    if (paperSpec != null) {
                                        Modifier.photoStickerPaper(
                                            spec = paperSpec,
                                            flipHorizontal = sticker.flipHorizontal,
                                            flipVertical = sticker.flipVertical,
                                            selectionColor =
                                                if (isVisuallySelected) {
                                                    GraphiteAccent
                                                } else {
                                                    null
                                                }
                                        )
                                    } else {
                                        Modifier
                                    }
                                }

                            val imageModifier =
                                when {
                                    paperSpec != null ->
                                        Modifier.fillMaxSize()
                                    sticker.isBackgroundRemoved && isVisuallySelected ->
                                        Modifier
                                            .fillMaxSize()
                                            .border(
                                                width = 3.dp,
                                                color = GraphiteAccent,
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                    sticker.isBackgroundRemoved ->
                                        Modifier.fillMaxSize()
                                    isVisuallySelected ->
                                        Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(
                                                width = 3.dp,
                                                color = GraphiteAccent,
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                    else ->
                                        Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(16.dp))
                                }

                            // 130일차 B: 잡으면 들리고 놓으면 내려앉는 그리기 전용 효과.
                            val stickerLift =
                                rememberPhotoStickerLiftState(sticker.id)

                            Box(
                                modifier = stickerPositionModifier
                                    .size(STICKER_BASE_SIZE * sticker.scale)
                                    .onSizeChanged { size ->
                                        stickerSizes += (sticker.id to size)
                                    }
                                    .photoStickerLiftTransform(stickerLift)
                            ) {
                                PhotoStickerLiftShadow(
                                    state = stickerLift,
                                    model = sticker.displayedUri,
                                    isCutout =
                                        paperSpec == null &&
                                                sticker.isBackgroundRemoved,
                                    cornerRadius =
                                        if (paperSpec == null) {
                                            16.dp
                                        } else {
                                            STICKER_BASE_SIZE * sticker.scale *
                                                    paperSpec.paperCornerRadius
                                        },
                                    rotationDegrees = sticker.rotationDegrees,
                                    flipHorizontal = sticker.flipHorizontal,
                                    flipVertical = sticker.flipVertical
                                )

                                AsyncImage(
                                    model = sticker.displayedUri,
                                    contentDescription =
                                        "포스트카드 스티커 사진",
                                    contentScale =
                                        if (sticker.isBackgroundRemoved) {
                                            ContentScale.Fit
                                        } else {
                                            ContentScale.Crop
                                        },
                                    modifier = imageModifier
                                        .graphicsLayer {
                                            rotationZ =
                                                sticker.rotationDegrees
                                            scaleX =
                                                if (sticker.flipHorizontal) -1f else 1f
                                            scaleY =
                                                if (sticker.flipVertical) -1f else 1f
                                        }
                                        .then(
                                            if (
                                                latestCustomizationPage ==
                                                STICKER_TAB_PAGE_INDEX &&
                                                stickerSubTabIndex == 0
                                            ) {
                                                Modifier.pointerInput(
                                            sticker.id,
                                            postcardPreviewSize,
                                            perStickerEditMode,
                                            stickerLift
                                        ) {
                                            var stickerGestureSnapshotPending = true
                                            var activeStickerPointerCount = 0

                                            coroutineScope {
                                            launch {
                                                // 130일차 B: 닿음·이동·뗌만 지켜본다(소비 없음).
                                                trackPhotoStickerLift(stickerLift) { localDelta ->
                                                    val current =
                                                        latestPhotoStickers.find {
                                                            it.id == sticker.id
                                                        } ?: sticker
                                                    localStickerDeltaToParent(
                                                        localDelta = localDelta,
                                                        rotationDegrees = current.rotationDegrees,
                                                        flipHorizontal = current.flipHorizontal,
                                                        flipVertical = current.flipVertical
                                                    ).x
                                                }
                                            }
                                            launch {
                                                awaitEachGesture {
                                                    awaitFirstDown(
                                                        requireUnconsumed = false
                                                    )
                                                    stickerGestureSnapshotPending = true
                                                }
                                            }
                                            launch {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        val event =
                                                            awaitPointerEvent(
                                                                PointerEventPass.Initial
                                                            )
                                                        activeStickerPointerCount =
                                                            event.changes.count {
                                                                it.pressed
                                                            }
                                                    }
                                                }
                                            }
                                            launch {
                                                detectTapGestures(
                                                    onTap = {
                                                        if (selectedStickerId == sticker.id) {
                                                            stickerEditModeOwnerId = null
                                                            viewModel.setSelectedStickerId(null)
                                                        } else {
                                                            viewModel.setSelectedStickerId(
                                                                sticker.id
                                                            )
                                                        }
                                                    }
                                                )
                                            }
                                            launch {
                                            when (perStickerEditMode) {
                                                StickerEditMode.Move -> {
                                                    detectTransformGestures {
                                                        _, pan, zoom, rotationChange ->

                                                        if (postcardPreviewSize == IntSize.Zero) {
                                                            return@detectTransformGestures
                                                        }

                                                        val currentSticker =
                                                            latestPhotoStickers.find {
                                                                it.id == sticker.id
                                                            } ?: return@detectTransformGestures

                                                        viewModel.setSelectedStickerId(
                                                            sticker.id
                                                        )

                                                        if (stickerGestureSnapshotPending) {
                                                            viewModel.recordStickerSnapshotForUndo()
                                                            stickerGestureSnapshotPending = false
                                                        }

                                                        val currentStickerSize =
                                                            stickerSizes[sticker.id]
                                                                ?: IntSize.Zero

                                                        // 두 손가락 이상일 때는 pan(위치 이동)을
                                                        // 적용하지 않는다 — 확대·축소·회전만 적용한다
                                                        // (도장 gesture와 동일 패턴).
                                                        val isMultiTouch =
                                                            activeStickerPointerCount >= 2

                                                        val newScale =
                                                            (currentSticker.scale * zoom)
                                                                .coerceIn(0.5f, 2.5f)

                                                        val newRotation =
                                                            normalizeStickerRotation(
                                                                currentSticker.rotationDegrees +
                                                                        rotationChange
                                                            )

                                                        val newOffset =
                                                            if (isMultiTouch) {
                                                                // 누끼는 키우거나 돌린 뒤에도 보이는 부분이 엽서 안에 남게.
                                                                val multiTouchOffset = currentSticker.offset
                                                                if (
                                                                    currentSticker.isBackgroundRemoved &&
                                                                    multiTouchOffset != null
                                                                ) {
                                                                    val newSidePx =
                                                                        (baseStickerPx * newScale).roundToInt()
                                                                    clampPlacedStickerOffset(
                                                                        sticker = currentSticker,
                                                                        offset = multiTouchOffset,
                                                                        stickerSize = IntSize(newSidePx, newSidePx),
                                                                        rotationDegrees = newRotation
                                                                    )
                                                                } else {
                                                                    multiTouchOffset
                                                                }
                                                            } else {
                                                                val oldOffset =
                                                                    currentSticker.offset
                                                                        ?: centeredStickerOffset(
                                                                            postcardSize = postcardPreviewSize,
                                                                            stickerSize = currentStickerSize
                                                                        )

                                                                val parentSpaceDrag =
                                                                    localStickerDeltaToParent(
                                                                        localDelta = pan,
                                                                        rotationDegrees =
                                                                            currentSticker.rotationDegrees,
                                                                        flipHorizontal =
                                                                            currentSticker.flipHorizontal,
                                                                        flipVertical =
                                                                            currentSticker.flipVertical
                                                                    )

                                                                clampPlacedStickerOffset(
                                                                    sticker = currentSticker,
                                                                    offset = oldOffset + parentSpaceDrag,
                                                                    stickerSize = currentStickerSize,
                                                                    rotationDegrees =
                                                                        currentSticker.rotationDegrees
                                                                )
                                                            }

                                                        viewModel.setPhotoStickers(
                                                            latestPhotoStickers.map {
                                                                if (it.id == sticker.id) {
                                                                    it.copy(
                                                                        offset = newOffset,
                                                                        scale = newScale,
                                                                        rotationDegrees = newRotation
                                                                    )
                                                                } else {
                                                                    it
                                                                }
                                                            }
                                                        )
                                                    }
                                                }

                                                StickerEditMode.Scale -> {
                                                    detectTransformGestures {
                                                        centroid, _, zoom, _ ->

                                                        viewModel.setSelectedStickerId(sticker.id)

                                                        val currentSticker =
                                                            latestPhotoStickers.find {
                                                                it.id == sticker.id
                                                            } ?: return@detectTransformGestures

                                                        if (stickerGestureSnapshotPending) {
                                                            viewModel.recordStickerSnapshotForUndo()
                                                            stickerGestureSnapshotPending = false
                                                        }

                                                        val oldScale = currentSticker.scale
                                                        val newScale =
                                                            (oldScale * zoom).coerceIn(0.5f, 2.5f)
                                                        val actualZoom =
                                                            newScale / oldScale

                                                        if (postcardPreviewSize == IntSize.Zero) {
                                                            viewModel.setPhotoStickers(
                                                                latestPhotoStickers.map {
                                                                    if (it.id == sticker.id) {
                                                                        it.copy(scale = newScale)
                                                                    } else {
                                                                        it
                                                                    }
                                                                }
                                                            )
                                                            return@detectTransformGestures
                                                        }

                                                        val currentStickerSize =
                                                            stickerSizes[sticker.id]
                                                                ?: IntSize.Zero

                                                        val oldOffset =
                                                            currentSticker.offset
                                                                ?: centeredStickerOffset(
                                                                    postcardSize = postcardPreviewSize,
                                                                    stickerSize = currentStickerSize
                                                                )

                                                        val correctedOffset =
                                                            oldOffset +
                                                                    localStickerDeltaToParent(
                                                                        localDelta =
                                                                            centroid * (1f - actualZoom),
                                                                        rotationDegrees =
                                                                            currentSticker.rotationDegrees,
                                                                        flipHorizontal =
                                                                            currentSticker.flipHorizontal,
                                                                        flipVertical =
                                                                            currentSticker.flipVertical
                                                                    )

                                                        val newSizePx =
                                                            (baseStickerPx * newScale).roundToInt()
                                                        val newEffectiveSize =
                                                            IntSize(newSizePx, newSizePx)

                                                        viewModel.setPhotoStickers(
                                                            latestPhotoStickers.map {
                                                                if (it.id == sticker.id) {
                                                                    it.copy(
                                                                        scale = newScale,
                                                                        offset = clampPlacedStickerOffset(
                                                                            sticker = currentSticker,
                                                                            offset = correctedOffset,
                                                                            stickerSize = newEffectiveSize,
                                                                            rotationDegrees =
                                                                                currentSticker.rotationDegrees
                                                                        )
                                                                    )
                                                                } else {
                                                                    it
                                                                }
                                                            }
                                                        )
                                                    }
                                                }

                                                StickerEditMode.Rotate -> {
                                                    detectTransformGestures {
                                                        _, _, _, rotationChange ->

                                                        viewModel.setSelectedStickerId(sticker.id)

                                                        val currentSticker =
                                                            latestPhotoStickers.find {
                                                                it.id == sticker.id
                                                            } ?: return@detectTransformGestures

                                                        if (stickerGestureSnapshotPending) {
                                                            viewModel.recordStickerSnapshotForUndo()
                                                            stickerGestureSnapshotPending = false
                                                        }

                                                        val newRotation =
                                                            normalizeStickerRotation(
                                                                currentSticker.rotationDegrees +
                                                                        rotationChange
                                                            )

                                                        viewModel.setPhotoStickers(
                                                            latestPhotoStickers.map {
                                                                if (it.id == sticker.id) {
                                                                    it.copy(
                                                                        rotationDegrees = newRotation,
                                                                        offset = rotatedStickerOffset(it, newRotation)
                                                                    )
                                                                } else {
                                                                    it
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        }  // launch (mode gesture)
                                        }  // coroutineScope
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .then(paperModifier)
                                )

                                if (isVisuallySelected && perStickerEditMode == StickerEditMode.Rotate) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .offset(y = (-22).dp)
                                            .size(stickerScaleHandleTouchSize)
                                            .then(
                                                if (
                                                    latestCustomizationPage ==
                                                    STICKER_TAB_PAGE_INDEX
                                                ) {
                                                    Modifier.pointerInput(
                                                sticker.id,
                                                postcardPreviewSize,
                                                stickerScaleHandleTouchPx
                                            ) {
                                                var rotationGestureActive = false
                                                var gestureStartRotation = 0f
                                                var gestureStartCenter = Offset.Zero
                                                var gestureStartTouch = Offset.Zero
                                                var gestureStartAngle = 0f
                                                var accumulatedDrag = Offset.Zero

                                                detectDragGestures(
                                                    onDragStart = { startTouch ->
                                                        rotationGestureActive =
                                                            latestControlsEnabled
                                                        val currentSticker =
                                                            if (rotationGestureActive) {
                                                                latestPhotoStickers.find {
                                                                    it.id == sticker.id
                                                                }
                                                            } else {
                                                                null
                                                            }

                                                        if (
                                                            currentSticker == null ||
                                                            postcardPreviewSize == IntSize.Zero
                                                        ) {
                                                            rotationGestureActive = false
                                                        } else {
                                                            viewModel.setSelectedStickerId(
                                                                sticker.id
                                                            )
                                                            viewModel.recordStickerSnapshotForUndo()

                                                            gestureStartRotation =
                                                                currentSticker.rotationDegrees
                                                            val startSidePx =
                                                                baseStickerPx *
                                                                        currentSticker.scale
                                                            val startSize =
                                                                IntSize(
                                                                    startSidePx
                                                                        .roundToInt(),
                                                                    startSidePx
                                                                        .roundToInt()
                                                                )
                                                            val startOffset =
                                                                currentSticker.offset
                                                                    ?: centeredStickerOffset(
                                                                        postcardSize =
                                                                            postcardPreviewSize,
                                                                        stickerSize =
                                                                            startSize
                                                                    )
                                                            gestureStartCenter =
                                                                startOffset +
                                                                        Offset(
                                                                            x = startSidePx / 2f,
                                                                            y = startSidePx / 2f
                                                                        )

                                                            val handleTopLeft =
                                                                Offset(
                                                                    x = (
                                                                        startSidePx -
                                                                                stickerScaleHandleTouchPx
                                                                        ) / 2f,
                                                                    y = -stickerScaleHandleTouchPx / 2f
                                                                )
                                                            gestureStartTouch =
                                                                startOffset +
                                                                        handleTopLeft +
                                                                        startTouch
                                                            gestureStartAngle =
                                                                atan2(
                                                                    gestureStartTouch.y -
                                                                            gestureStartCenter.y,
                                                                    gestureStartTouch.x -
                                                                            gestureStartCenter.x
                                                                )
                                                            accumulatedDrag =
                                                                Offset.Zero
                                                        }
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        if (rotationGestureActive) {
                                                            change.consume()
                                                            accumulatedDrag += dragAmount

                                                            val currentTouch =
                                                                gestureStartTouch +
                                                                        accumulatedDrag
                                                            val currentAngle =
                                                                atan2(
                                                                    currentTouch.y -
                                                                            gestureStartCenter.y,
                                                                    currentTouch.x -
                                                                            gestureStartCenter.x
                                                                )
                                                            val angleDeltaDegrees =
                                                                (
                                                                    currentAngle -
                                                                            gestureStartAngle
                                                                    ) * 180f /
                                                                        kotlin.math.PI.toFloat()
                                                            val newRotation =
                                                                normalizeStickerRotation(
                                                                    gestureStartRotation +
                                                                            angleDeltaDegrees
                                                                )

                                                            viewModel.setPhotoStickers(
                                                                latestPhotoStickers.map {
                                                                    if (it.id == sticker.id) {
                                                                        it.copy(
                                                                            rotationDegrees =
                                                                                newRotation,
                                                                            offset =
                                                                                rotatedStickerOffset(it, newRotation)
                                                                        )
                                                                    } else {
                                                                        it
                                                                    }
                                                                }
                                                            )
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        rotationGestureActive = false
                                                    },
                                                    onDragCancel = {
                                                        rotationGestureActive = false
                                                    }
                                                )
                                            }
                                                } else {
                                                    Modifier
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(
                                                    stickerScaleHandleVisibleSize
                                                )
                                                .background(
                                                    color = BrutalWhite,
                                                    shape = CircleShape
                                                )
                                                .border(
                                                    width = 2.dp,
                                                    color = BrutalBlack,
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                }

                                if (isVisuallySelected && perStickerEditMode == StickerEditMode.Scale) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(stickerScaleHandleTouchSize)
                                            .then(
                                                if (
                                                    latestCustomizationPage ==
                                                    STICKER_TAB_PAGE_INDEX
                                                ) {
                                                    Modifier.pointerInput(
                                                sticker.id,
                                                postcardPreviewSize,
                                                stickerScaleHandleTouchPx
                                            ) {
                                                var scaleGestureActive = false
                                                var gestureStartScale = 1f
                                                var gestureStartCenter = Offset.Zero
                                                var gestureStartTouch = Offset.Zero
                                                var gestureStartDistance = 1f
                                                var accumulatedDrag = Offset.Zero

                                                detectDragGestures(
                                                    onDragStart = { startTouch ->
                                                        scaleGestureActive =
                                                            latestControlsEnabled
                                                        val currentSticker =
                                                            if (scaleGestureActive) {
                                                                latestPhotoStickers.find {
                                                                    it.id == sticker.id
                                                                }
                                                            } else {
                                                                null
                                                            }

                                                        if (currentSticker == null) {
                                                            scaleGestureActive = false
                                                        } else {
                                                            viewModel.setSelectedStickerId(
                                                                sticker.id
                                                            )
                                                            viewModel.recordStickerSnapshotForUndo()

                                                            gestureStartScale =
                                                                currentSticker.scale
                                                            val startSidePx =
                                                                baseStickerPx *
                                                                        gestureStartScale
                                                            val startSize =
                                                                IntSize(
                                                                    startSidePx
                                                                        .roundToInt(),
                                                                    startSidePx
                                                                        .roundToInt()
                                                                )
                                                            val startOffset =
                                                                currentSticker.offset
                                                                    ?: centeredStickerOffset(
                                                                        postcardSize =
                                                                            postcardPreviewSize,
                                                                        stickerSize =
                                                                            startSize
                                                                    )
                                                            gestureStartCenter =
                                                                startOffset +
                                                                        Offset(
                                                                            x = startSidePx / 2f,
                                                                            y = startSidePx / 2f
                                                                        )

                                                            val handleTopLeft =
                                                                Offset(
                                                                    x = (
                                                                        startSidePx -
                                                                                stickerScaleHandleTouchPx
                                                                        ).coerceAtLeast(0f),
                                                                    y = (
                                                                        startSidePx -
                                                                                stickerScaleHandleTouchPx
                                                                        ).coerceAtLeast(0f)
                                                                )
                                                            gestureStartTouch =
                                                                handleTopLeft + startTouch
                                                            gestureStartDistance =
                                                                (
                                                                    gestureStartTouch -
                                                                            gestureStartCenter
                                                                    ).getDistance()
                                                                    .coerceAtLeast(1f)
                                                            accumulatedDrag =
                                                                Offset.Zero
                                                        }
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        if (scaleGestureActive) {
                                                            change.consume()
                                                            accumulatedDrag += dragAmount

                                                            val currentTouch =
                                                                gestureStartTouch +
                                                                        accumulatedDrag
                                                            val currentDistance =
                                                                (
                                                                    currentTouch -
                                                                            gestureStartCenter
                                                                    ).getDistance()
                                                                    .coerceAtLeast(1f)
                                                            val newScale =
                                                                (
                                                                    gestureStartScale *
                                                                            currentDistance /
                                                                            gestureStartDistance
                                                                    ).coerceIn(0.5f, 2.5f)
                                                            val newSidePx =
                                                                baseStickerPx * newScale
                                                            val newSize =
                                                                IntSize(
                                                                    newSidePx
                                                                        .roundToInt(),
                                                                    newSidePx
                                                                        .roundToInt()
                                                                )
                                                            val newOffset =
                                                                gestureStartCenter -
                                                                        Offset(
                                                                            x = newSidePx / 2f,
                                                                            y = newSidePx / 2f
                                                                        )

                                                            viewModel.setPhotoStickers(
                                                                latestPhotoStickers.map {
                                                                    if (it.id == sticker.id) {
                                                                        it.copy(
                                                                            scale = newScale,
                                                                            offset =
                                                                                clampPlacedStickerOffset(
                                                                                    sticker = it,
                                                                                    offset =
                                                                                        newOffset,
                                                                                    stickerSize =
                                                                                        newSize,
                                                                                    rotationDegrees =
                                                                                        it.rotationDegrees
                                                                                )
                                                                        )
                                                                    } else {
                                                                        it
                                                                    }
                                                                }
                                                            )
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        scaleGestureActive = false
                                                    },
                                                    onDragCancel = {
                                                        scaleGestureActive = false
                                                    }
                                                )
                                            }
                                                } else {
                                                    Modifier
                                                }
                                            ),
                                        contentAlignment = Alignment.BottomEnd
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(
                                                    stickerScaleHandleVisibleSize
                                                )
                                                .background(
                                                    color = BrutalWhite,
                                                    shape = CircleShape
                                                )
                                                .border(
                                                    width = 2.dp,
                                                    color = GraphiteAccent,
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                }
                            }
                        }

                        photoSeals.forEach { seal ->
                            val isSealSelected =
                                seal.id == selectedSealId
                            val isSealVisuallySelected =
                                isSealSelected &&
                                        latestCustomizationPage ==
                                        SEAL_TAB_PAGE_INDEX
                            val currentSealOffset =
                                seal.offset

                            val sealVisualSize = SEAL_BASE_SIZE * seal.scale
                            val sealHitAreaSize =
                                if (isSealSelected) {
                                    maxOf(sealVisualSize, SEAL_SELECTED_MIN_GESTURE_SIZE)
                                } else {
                                    maxOf(sealVisualSize, SEAL_MIN_HIT_TARGET_SIZE)
                                }
                            val sealHitAreaPadding =
                                (sealHitAreaSize - sealVisualSize) / 2f

                            val sealPositionModifier =
                                if (currentSealOffset == null) {
                                    Modifier.align(
                                        Alignment.Center
                                    )
                                } else {
                                    Modifier
                                        .align(
                                            Alignment.TopStart
                                        )
                                        .offset {
                                            val paddingPx =
                                                sealHitAreaPadding.toPx()
                                            IntOffset(
                                                x = (currentSealOffset.x - paddingPx)
                                                    .roundToInt(),
                                                y = (currentSealOffset.y - paddingPx)
                                                    .roundToInt()
                                            )
                                        }
                                }

                            Box(
                                modifier = sealPositionModifier
                                    .size(sealHitAreaSize)
                                    .graphicsLayer {
                                        rotationZ =
                                            seal.rotationDegrees
                                    }
                                    .then(
                                        if (
                                            latestCustomizationPage ==
                                            SEAL_TAB_PAGE_INDEX
                                        ) {
                                            Modifier.pointerInput(
                                        seal.id,
                                        postcardPreviewSize
                                    ) {
                                        var sealGestureSnapshotPending = true
                                        var activeSealPointerCount = 0

                                        coroutineScope {
                                            launch {
                                                awaitEachGesture {
                                                    awaitFirstDown(
                                                        requireUnconsumed = false
                                                    )
                                                    sealGestureSnapshotPending = true
                                                }
                                            }
                                            launch {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        val event =
                                                            awaitPointerEvent(
                                                                PointerEventPass.Initial
                                                            )
                                                        val pressedCount =
                                                            event.changes.count {
                                                                it.pressed
                                                            }

                                                        // 마지막 손가락이 방금 떨어진 순간(제스처 종료) —
                                                        // 최소 가시 영역을 벗어났다면 가장 가까운 안전
                                                        // 위치로만 즉시 보정한다(새 Undo 스냅샷 없음).
                                                        if (
                                                            activeSealPointerCount > 0 &&
                                                            pressedCount == 0
                                                        ) {
                                                            val currentSeal =
                                                                latestPhotoSeals.find {
                                                                    it.id == seal.id
                                                                }
                                                            val currentSealSize =
                                                                sealSizes[seal.id]

                                                            if (
                                                                currentSeal?.offset != null &&
                                                                currentSealSize != null &&
                                                                postcardPreviewSize != IntSize.Zero
                                                            ) {
                                                                val correctedOffset =
                                                                    correctSealOffsetForMinimumVisibility(
                                                                        offset = currentSeal.offset,
                                                                        sealSize = currentSealSize,
                                                                        rotationDegrees = currentSeal.rotationDegrees,
                                                                        postcardSize = postcardPreviewSize,
                                                                        minimumVisibleEdgePx =
                                                                            SEAL_MIN_VISIBLE_EDGE.toPx()
                                                                    )

                                                                if (correctedOffset != currentSeal.offset) {
                                                                    viewModel.setPhotoSeals(
                                                                        latestPhotoSeals.map {
                                                                            if (it.id == seal.id) {
                                                                                it.copy(offset = correctedOffset)
                                                                            } else {
                                                                                it
                                                                            }
                                                                        }
                                                                    )
                                                                }
                                                            }
                                                        }

                                                        activeSealPointerCount = pressedCount
                                                    }
                                                }
                                            }
                                            launch {
                                                detectTapGestures(
                                                    onTap = {
                                                        viewModel.setSelectedSealId(
                                                            if (selectedSealId == seal.id) {
                                                                null
                                                            } else {
                                                                seal.id
                                                            }
                                                        )
                                                    }
                                                )
                                            }
                                            launch {
                                                detectTransformGestures { _, pan, zoom, rotationChange ->
                                                    if (postcardPreviewSize == IntSize.Zero) {
                                                        return@detectTransformGestures
                                                    }

                                                    val currentSeal =
                                                        latestPhotoSeals.find {
                                                            it.id == seal.id
                                                        } ?: return@detectTransformGestures

                                                    if (sealGestureSnapshotPending) {
                                                        viewModel.recordSealSnapshotForUndo()
                                                        sealGestureSnapshotPending = false
                                                    }

                                                    // 두 손가락 이상일 때는 중심점 이동(pan)으로
                                                    // 위치를 바꾸지 않는다 — 확대·축소·회전만 적용.
                                                    val isMultiTouch =
                                                        activeSealPointerCount >= 2

                                                    val newOffset =
                                                        if (isMultiTouch) {
                                                            currentSeal.offset
                                                        } else {
                                                            val currentSealSize =
                                                                sealSizes[seal.id]
                                                                    ?: IntSize.Zero

                                                            val oldOffset =
                                                                currentSeal.offset
                                                                    ?: centeredStickerOffset(
                                                                        postcardSize = postcardPreviewSize,
                                                                        stickerSize = currentSealSize
                                                                    )

                                                            val parentDelta =
                                                                localStickerDeltaToParent(
                                                                    localDelta = pan,
                                                                    rotationDegrees = currentSeal.rotationDegrees,
                                                                    flipHorizontal = false,
                                                                    flipVertical = false
                                                                )

                                                            // 제스처 도중에는 벽에 막힌 느낌을 주지 않도록
                                                            // 손가락을 그대로 따라간다 — 경계 보정은 제스처
                                                            // 종료 시점(위 포인터 카운트 감시부)에서 한다.
                                                            oldOffset + parentDelta
                                                        }

                                                    val newScale =
                                                        (currentSeal.scale * zoom)
                                                            .coerceIn(0.5f, 3f)

                                                    val newRotation =
                                                        normalizeStickerRotation(
                                                            currentSeal.rotationDegrees +
                                                                    rotationChange
                                                        )

                                                    viewModel.setSelectedSealId(seal.id)
                                                    viewModel.setPhotoSeals(
                                                        latestPhotoSeals.map {
                                                            if (it.id == seal.id) {
                                                                it.copy(
                                                                    offset = newOffset,
                                                                    scale = newScale,
                                                                    rotationDegrees = newRotation
                                                                )
                                                            } else {
                                                                it
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sealVisualSize)
                                        .onSizeChanged { size ->
                                            sealSizes += (seal.id to size)
                                        }
                                        .then(
                                            if (isSealVisuallySelected) {
                                                val selectionShape =
                                                    when (seal.type) {
                                                        SealType.CIRCLE_POSTMARK,
                                                        SealType.STAR,
                                                        SealType.DOG_PAW,
                                                        SealType.PIGEON_TRACK,
                                                        SealType.HEART,
                                                        SealType.STAR_STAMP -> CircleShape
                                                        SealType.WAVE_CANCEL,
                                                        SealType.AIR_MAIL ->
                                                            RoundedCornerShape(8.dp)
                                                    }

                                                Modifier.border(
                                                    width = 2.dp,
                                                    color = GraphiteAccent,
                                                    shape = selectionShape
                                                )
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // 도장 id에서 결정론적으로 만든 잉크 결손 지도 —
                                    // export(createSealOverlaysForExport)도 같은 id를 seed로 쓴다.
                                    val inkEraseMask =
                                        remember(seal.id) {
                                            SealInkWearRenderer.createEraseMask(
                                                sealInkWear(sealInkSeed(seal.id))
                                            )
                                        }
                                    SealPreviewContent(
                                        type = seal.type,
                                        color = Color(seal.colorArgb),
                                        capturedAtMillis = pc.capturedAt,
                                        modifier = Modifier.fillMaxSize(),
                                        inkEraseMask = inkEraseMask
                                    )
                                }
                            }
                        }

                        textStickers.forEach { textSticker ->
                            val isTextStickerSelected =
                                textSticker.id == selectedTextStickerId
                            val isTextStickerVisuallySelected =
                                isTextStickerSelected &&
                                        latestCustomizationPage ==
                                        STICKER_TAB_PAGE_INDEX &&
                                        stickerSubTabIndex == 1
                            val currentTextStickerOffset =
                                textSticker.offset

                            val textStickerPositionModifier =
                                if (currentTextStickerOffset == null) {
                                    Modifier.align(
                                        Alignment.Center
                                    )
                                } else {
                                    Modifier
                                        .align(
                                            Alignment.TopStart
                                        )
                                        .offset {
                                            IntOffset(
                                                x = currentTextStickerOffset.x
                                                    .roundToInt(),
                                                y = currentTextStickerOffset.y
                                                    .roundToInt()
                                            )
                                        }
                                }

                            // 131일차: 잡으면 가볍게 들리고 놓으면 복귀(그리기 전용).
                            val textStickerLift =
                                rememberDecorationLiftState(textSticker.id, TextStickerLiftSpec)

                            Box(
                                modifier = textStickerPositionModifier
                                    .decorationLiftTransform(textStickerLift)
                                    .graphicsLayer {
                                        rotationZ =
                                            textSticker.rotationDegrees
                                    }
                                    .onSizeChanged { size ->
                                        textStickerSizes += (textSticker.id to size)
                                    }
                                    .then(
                                        if (
                                            latestCustomizationPage ==
                                            STICKER_TAB_PAGE_INDEX &&
                                            stickerSubTabIndex == 1
                                        ) {
                                            Modifier.pointerInput(
                                        textSticker.id,
                                        postcardPreviewSize,
                                        textStickerLift
                                    ) {
                                        var textStickerGestureSnapshotPending = true

                                        coroutineScope {
                                            launch {
                                                // 131일차: 닿음·이동·뗌만 지켜본다(소비 없음).
                                                trackDecorationLift(textStickerLift) { localDelta ->
                                                    val current =
                                                        latestTextStickers.find {
                                                            it.id == textSticker.id
                                                        } ?: textSticker
                                                    localStickerDeltaToParent(
                                                        localDelta = localDelta,
                                                        rotationDegrees = current.rotationDegrees,
                                                        flipHorizontal = false,
                                                        flipVertical = false
                                                    ).x
                                                }
                                            }
                                            launch {
                                                awaitEachGesture {
                                                    awaitFirstDown(
                                                        requireUnconsumed = false
                                                    )
                                                    textStickerGestureSnapshotPending = true
                                                }
                                            }
                                            launch {
                                                detectTapGestures(
                                                    onTap = {
                                                        viewModel.setSelectedTextStickerId(
                                                            if (selectedTextStickerId == textSticker.id) {
                                                                null
                                                            } else {
                                                                textSticker.id
                                                            }
                                                        )
                                                    }
                                                )
                                            }
                                            launch {
                                                detectTransformGestures { _, pan, zoom, rotationChange ->
                                                    val currentTextSticker =
                                                        latestTextStickers.find {
                                                            it.id == textSticker.id
                                                        } ?: return@detectTransformGestures

                                                    if (textStickerGestureSnapshotPending) {
                                                        viewModel.recordTextStickerSnapshotForUndo()
                                                        textStickerGestureSnapshotPending = false
                                                    }

                                                    val currentSize =
                                                        textStickerSizes[textSticker.id]
                                                            ?: IntSize.Zero

                                                    val oldOffset =
                                                        currentTextSticker.offset
                                                            ?: centeredStickerOffset(
                                                                postcardSize = postcardPreviewSize,
                                                                stickerSize = currentSize
                                                            )

                                                    val parentDelta =
                                                        localStickerDeltaToParent(
                                                            localDelta = pan,
                                                            rotationDegrees = currentTextSticker.rotationDegrees,
                                                            flipHorizontal = false,
                                                            flipVertical = false
                                                        )

                                                    val newScale =
                                                        (currentTextSticker.scale * zoom)
                                                            .coerceIn(0.5f, 3f)

                                                    val newRotation =
                                                        normalizeStickerRotation(
                                                            currentTextSticker.rotationDegrees +
                                                                    rotationChange
                                                        )

                                                    val newOffset =
                                                        clampStickerOffset(
                                                            offset = oldOffset + parentDelta,
                                                            postcardSize = postcardPreviewSize,
                                                            stickerSize = currentSize
                                                        )

                                                    viewModel.setSelectedTextStickerId(textSticker.id)
                                                    viewModel.setTextStickers(
                                                        latestTextStickers.map {
                                                            if (it.id == textSticker.id) {
                                                                it.copy(
                                                                    offset = newOffset,
                                                                    scale = newScale,
                                                                    rotationDegrees = newRotation
                                                                )
                                                            } else {
                                                                it
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .then(
                                        if (isTextStickerVisuallySelected) {
                                            Modifier.border(
                                                width = 2.dp,
                                                color = GraphiteAccent,
                                                shape = RoundedCornerShape(6.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                TextStickerContent(
                                    text = textSticker.text,
                                    colorArgb = textSticker.colorArgb,
                                    fontSizeSp =
                                        TEXT_STICKER_BASE_FONT_SIZE_SP *
                                                textSticker.scale,
                                    outlineColorArgb = textSticker.outlineColorArgb,
                                    modifier = Modifier.decorationLiftShadow(
                                        textStickerLift,
                                        textSticker.rotationDegrees
                                    )
                                )
                            }
                        }

                        // 낙서는 사진·스티커·도장·텍스트 스티커보다 위에 그린다 —
                        // 이 Box에서 라벨 바로 앞 자식이라 라벨만 낙서 위로
                        // 올라오고 나머지 요소와의 관계는 그대로다. pointerInput 블록
                        // 안에서 return하는 것만으로는 이 Canvas가 다른 탭에서도
                        // 터치를 가로채는 걸 막지 못했다(스티커·도장 드래그·삭제
                        // 버튼이 전부 막히는 회귀가 실기기에서 확인됨) — 그래서
                        // 낙서 탭이 아닐 때는 pointerInput 자체를 아예 붙이지
                        // 않는다(Modifier.then으로 조건부 부착).
                        val isDoodleInputActive =
                            customizationPagerState.currentPage ==
                            DOODLE_TAB_PAGE_INDEX

                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (isDoodleInputActive) {
                                        Modifier.pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down =
                                            awaitFirstDown(
                                                requireUnconsumed = false
                                            )
                                        down.consume()

                                        // 집은 필기구가 없으면 새 획을 시작하지 않는다(사진
                                        // 이동·확대로 넘기지도 않는다 — 터치는 여기서 끝).
                                        val strokeStyle =
                                            doodleStrokeStyleAtStart(
                                                latestDoodleTool,
                                                latestDoodleColorArgb,
                                                latestDoodleWidth
                                            ) ?: return@awaitEachGesture

                                        if (strokeStyle.tool == DoodleTool.ERASER) {
                                            var erasedAnyInThisGesture = false

                                            fun eraseAt(position: Offset) {
                                                val touchPoint =
                                                    normalizedDoodlePoint(
                                                        position,
                                                        postcardPreviewSize
                                                    ) ?: return

                                                val remaining =
                                                    latestDoodleStrokes.filterNot { stroke ->
                                                        doodleEraserHitsStroke(
                                                            touchPoint = touchPoint,
                                                            stroke = stroke,
                                                            eraserWidth = strokeStyle.width
                                                        )
                                                    }

                                                if (remaining.size != latestDoodleStrokes.size) {
                                                    if (!erasedAnyInThisGesture) {
                                                        viewModel.recordDoodleSnapshotForUndo()
                                                        erasedAnyInThisGesture = true
                                                    }
                                                    viewModel.setDoodleStrokes(remaining)
                                                }
                                            }

                                            eraseAt(down.position)

                                            var keepGoing = true
                                            while (keepGoing) {
                                                val event = awaitPointerEvent()
                                                val change =
                                                    event.changes.firstOrNull {
                                                        it.id == down.id
                                                    }
                                                if (change != null && change.pressed) {
                                                    change.consume()
                                                    eraseAt(change.position)
                                                }
                                                keepGoing =
                                                    event.changes.any { it.pressed }
                                            }
                                        } else {
                                            var lastRawPosition = down.position
                                            val firstPoint =
                                                normalizedDoodlePoint(
                                                    down.position,
                                                    postcardPreviewSize
                                                )
                                            currentDoodleStrokePoints =
                                                if (firstPoint != null) {
                                                    listOf(firstPoint)
                                                } else {
                                                    emptyList()
                                                }
                                            activeDoodleStrokeStyle = strokeStyle
                                            isDrawingDoodle = true

                                            // 그리는 도중 탭이 바뀌거나 화면을 벗어나면 이
                                            // pointerInput 코루틴이 취소되는데, finally가 없으면
                                            // isDrawingDoodle/currentDoodleStrokePoints가 남아
                                            // 다음 낙서 탭 재진입 시 미완성 선이 잠깐 보일 수 있다.
                                            try {
                                                // 1단계: 자유곡선인지 직선인지 정한다.
                                                // 손가락을 가만히 두면 포인터 이벤트가 오지 않으므로
                                                // 길게 누르기는 타임아웃으로만 판정할 수 있다. 시간 안에
                                                // touchSlop을 넘게 움직이면 자유곡선, 넘지 않은 채로
                                                // 시간이 지나면 직선이다. 판정 기준은 Android 기본
                                                // 제스처 값을 그대로 쓴다(마법 숫자를 새로 만들지 않는다).
                                                // 한 번 정해진 모드는 손가락을 뗄 때까지 바뀌지 않는다.
                                                val slop = viewConfiguration.touchSlop
                                                var freeDrawResumeAt: Offset? = null
                                                var allPointersUp = false

                                                val decidedBeforeHold =
                                                    withTimeoutOrNull(
                                                        viewConfiguration.longPressTimeoutMillis
                                                    ) {
                                                        while (true) {
                                                            val event = awaitPointerEvent()
                                                            val change =
                                                                event.changes.firstOrNull {
                                                                    it.id == down.id
                                                                }

                                                            if (change != null && change.pressed) {
                                                                change.consume()

                                                                val dx =
                                                                    change.position.x -
                                                                            down.position.x
                                                                val dy =
                                                                    change.position.y -
                                                                            down.position.y

                                                                if (
                                                                    dx * dx + dy * dy >
                                                                    slop * slop
                                                                ) {
                                                                    freeDrawResumeAt =
                                                                        change.position
                                                                    return@withTimeoutOrNull Unit
                                                                }
                                                            }

                                                            if (event.changes.none { it.pressed }) {
                                                                allPointersUp = true
                                                                return@withTimeoutOrNull Unit
                                                            }
                                                        }
                                                    }

                                                val straightLineMode =
                                                    decidedBeforeHold == null
                                                var doodleLineSnapDirection =
                                                    DoodleLineSnapDirection.NONE

                                                if (!allPointersUp) {
                                                    if (straightLineMode) {
                                                        // 직선 상태로 처음 들어간 순간에만 한 번 알린다.
                                                        hapticFeedback.performHapticFeedback(
                                                            HapticFeedbackType.LongPress
                                                        )
                                                    } else {
                                                        // slop을 넘은 그 지점부터 자유곡선을 이어 그린다.
                                                        freeDrawResumeAt?.let { resumePosition ->
                                                            normalizedDoodlePoint(
                                                                resumePosition,
                                                                postcardPreviewSize
                                                            )?.let { resumePoint ->
                                                                currentDoodleStrokePoints += resumePoint
                                                            }
                                                            lastRawPosition = resumePosition
                                                        }
                                                    }

                                                    var keepGoing = true
                                                    while (keepGoing) {
                                                        val event = awaitPointerEvent()
                                                        val change =
                                                            event.changes.firstOrNull {
                                                                it.id == down.id
                                                            }
                                                        if (change != null && change.pressed) {
                                                            change.consume()

                                                            if (straightLineMode) {
                                                                // 시작점은 고정하고 끝점만 따라간다 —
                                                                // 손가락이 굽은 경로로 지나가도
                                                                // 중간 경로는 남기지 않는다. 수평·수직
                                                                // 근접 각도는 화면 raw 좌표 기준으로
                                                                // 판정한 뒤 정규화 직전에 보정한다.
                                                                val previousSnapDirection =
                                                                    doodleLineSnapDirection
                                                                doodleLineSnapDirection =
                                                                    resolveDoodleLineSnapDirection(
                                                                        current = doodleLineSnapDirection,
                                                                        dx = change.position.x -
                                                                                down.position.x,
                                                                        dy = change.position.y -
                                                                                down.position.y,
                                                                        minDistancePx = slop
                                                                    )

                                                                if (
                                                                    doodleLineSnapDirection !=
                                                                    DoodleLineSnapDirection.NONE &&
                                                                    doodleLineSnapDirection !=
                                                                    previousSnapDirection
                                                                ) {
                                                                    // 수평·수직에 처음 붙는 순간에만 알린다 —
                                                                    // 직선 모드 진입 진동과는 구분된다.
                                                                    hapticFeedback.performHapticFeedback(
                                                                        HapticFeedbackType.TextHandleMove
                                                                    )
                                                                }

                                                                val snappedRawEndpoint =
                                                                    snappedDoodleLineEndpoint(
                                                                        direction = doodleLineSnapDirection,
                                                                        start = down.position,
                                                                        current = change.position
                                                                    )

                                                                val endPoint =
                                                                    normalizedDoodlePoint(
                                                                        snappedRawEndpoint,
                                                                        postcardPreviewSize
                                                                    )
                                                                if (
                                                                    firstPoint != null &&
                                                                    endPoint != null
                                                                ) {
                                                                    currentDoodleStrokePoints =
                                                                        listOf(
                                                                            firstPoint,
                                                                            endPoint
                                                                        )
                                                                }
                                                            } else {
                                                                val dx =
                                                                    change.position.x -
                                                                            lastRawPosition.x
                                                                val dy =
                                                                    change.position.y -
                                                                            lastRawPosition.y

                                                                if (
                                                                    dx * dx + dy * dy >=
                                                                    MIN_DOODLE_POINT_SPACING_PX *
                                                                    MIN_DOODLE_POINT_SPACING_PX
                                                                ) {
                                                                    val point =
                                                                        normalizedDoodlePoint(
                                                                            change.position,
                                                                            postcardPreviewSize
                                                                        )
                                                                    if (point != null) {
                                                                        currentDoodleStrokePoints += point
                                                                    }
                                                                    lastRawPosition = change.position
                                                                }
                                                            }
                                                        }
                                                        keepGoing =
                                                            event.changes.any { it.pressed }
                                                    }
                                                }

                                                // 직선인데 시작점에서 사실상 움직이지 않았다면 길이 0짜리
                                                // 획 대신 짧은 탭과 같은 점 하나로 남긴다.
                                                val confirmedPoints =
                                                    currentDoodleStrokePoints.let { points ->
                                                        if (
                                                            points.size == 2 &&
                                                            points[0] == points[1]
                                                        ) {
                                                            listOf(points[0])
                                                        } else {
                                                            points
                                                        }
                                                    }

                                                if (confirmedPoints.isNotEmpty()) {
                                                    viewModel.recordDoodleSnapshotForUndo()
                                                    viewModel.setDoodleStrokes(
                                                        latestDoodleStrokes + DoodleStroke(
                                                            id = currentDoodleStrokeId,
                                                            points = confirmedPoints,
                                                            colorArgb = strokeStyle.colorArgb,
                                                            width = strokeStyle.width,
                                                            tool = strokeStyle.tool
                                                        )
                                                    )
                                                }
                                            } finally {
                                                currentDoodleStrokePoints = emptyList()
                                                currentDoodleStrokeId = UUID.randomUUID().toString()
                                                activeDoodleStrokeStyle = null
                                                isDrawingDoodle = false
                                            }
                                        }
                                    }
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            val activeStyle = activeDoodleStrokeStyle
                            val visibleStrokes =
                                if (
                                    isDrawingDoodle &&
                                    activeStyle != null &&
                                    currentDoodleStrokePoints.isNotEmpty()
                                ) {
                                    doodleStrokes + DoodleStroke(
                                        id = currentDoodleStrokeId,
                                        points = currentDoodleStrokePoints,
                                        colorArgb = activeStyle.colorArgb,
                                        width = activeStyle.width,
                                        tool = activeStyle.tool
                                    )
                                } else {
                                    doodleStrokes
                                }

                            drawIntoCanvas { canvas ->
                                PostcardRenderSpec.drawDoodleStrokes(
                                    canvas = canvas.nativeCanvas,
                                    strokes = visibleStrokes,
                                    targetSize = size.width
                                )
                            }
                        }

                        // 라벨은 "이미 꾸며놓은 종이 위에 나중에 붙이는 물리적인
                        // 스티커"라, 낙서 Canvas까지 전부 그린 뒤 이 Box의 마지막
                        // 자식으로 맨 위에 올린다 — exporter도 drawDoodleStrokes
                        // 다음에 labelStickerOverlays를 돌려 같은 순서를 지킨다.
                        // 낙서 Canvas가 앞에 있어도 제스처는 겹치지 않는다: 그
                        // Canvas는 낙서 탭에서만 pointerInput을 붙이고, 라벨은
                        // 스티커 탭에서만 붙는다.
                        labelStickers.forEach { labelSticker ->
                            val isLabelStickerSelected =
                                labelSticker.id == selectedLabelStickerId
                            val isLabelStickerVisuallySelected =
                                isLabelStickerSelected &&
                                        latestCustomizationPage ==
                                        STICKER_TAB_PAGE_INDEX &&
                                        stickerSubTabIndex == 2
                            val currentLabelStickerOffset =
                                labelSticker.offset

                            val labelStickerPositionModifier =
                                if (currentLabelStickerOffset == null) {
                                    Modifier.align(
                                        Alignment.Center
                                    )
                                } else {
                                    Modifier
                                        .align(
                                            Alignment.TopStart
                                        )
                                        .offset {
                                            IntOffset(
                                                x = currentLabelStickerOffset.x
                                                    .roundToInt(),
                                                y = currentLabelStickerOffset.y
                                                    .roundToInt()
                                            )
                                        }
                                }

                            // 131일차: 라벨 한 덩어리로 들리고 놓으면 짧게 밀착(그리기 전용).
                            val labelStickerLift =
                                rememberDecorationLiftState(labelSticker.id, LabelStickerLiftSpec)

                            Box(
                                modifier = labelStickerPositionModifier
                                    .decorationLiftTransform(labelStickerLift)
                                    .graphicsLayer {
                                        rotationZ =
                                            labelSticker.rotationDegrees
                                    }
                                    .onSizeChanged { size ->
                                        labelStickerSizes += (labelSticker.id to size)
                                    }
                                    .then(
                                        if (
                                            latestCustomizationPage ==
                                            STICKER_TAB_PAGE_INDEX &&
                                            stickerSubTabIndex == 2
                                        ) {
                                            Modifier.pointerInput(
                                        labelSticker.id,
                                        postcardPreviewSize,
                                        labelStickerLift
                                    ) {
                                        var labelStickerGestureSnapshotPending = true

                                        coroutineScope {
                                            launch {
                                                // 131일차: 닿음·이동·뗌만 지켜본다(소비 없음).
                                                trackDecorationLift(labelStickerLift) { localDelta ->
                                                    val current =
                                                        latestLabelStickers.find {
                                                            it.id == labelSticker.id
                                                        } ?: labelSticker
                                                    localStickerDeltaToParent(
                                                        localDelta = localDelta,
                                                        rotationDegrees = current.rotationDegrees,
                                                        flipHorizontal = false,
                                                        flipVertical = false
                                                    ).x
                                                }
                                            }
                                            launch {
                                                awaitEachGesture {
                                                    awaitFirstDown(
                                                        requireUnconsumed = false
                                                    )
                                                    labelStickerGestureSnapshotPending = true
                                                }
                                            }
                                            launch {
                                                detectTapGestures(
                                                    onTap = {
                                                        viewModel.setSelectedLabelStickerId(
                                                            if (selectedLabelStickerId == labelSticker.id) {
                                                                null
                                                            } else {
                                                                labelSticker.id
                                                            }
                                                        )
                                                    }
                                                )
                                            }
                                            launch {
                                                // zoom은 의도적으로 무시한다 — 라벨은 문구에
                                                // 맞춰 기계가 뽑아 주는 고정 크기의 물건이라
                                                // 사용자가 크기를 바꾸는 조작 자체를 두지 않는다.
                                                detectTransformGestures { _, pan, _, rotationChange ->
                                                    val currentLabelSticker =
                                                        latestLabelStickers.find {
                                                            it.id == labelSticker.id
                                                        } ?: return@detectTransformGestures

                                                    if (labelStickerGestureSnapshotPending) {
                                                        viewModel.recordLabelStickerSnapshotForUndo()
                                                        labelStickerGestureSnapshotPending = false
                                                    }

                                                    val currentSize =
                                                        labelStickerSizes[labelSticker.id]
                                                            ?: IntSize.Zero

                                                    val oldOffset =
                                                        currentLabelSticker.offset
                                                            ?: centeredStickerOffset(
                                                                postcardSize = postcardPreviewSize,
                                                                stickerSize = currentSize
                                                            )

                                                    val parentDelta =
                                                        localStickerDeltaToParent(
                                                            localDelta = pan,
                                                            rotationDegrees = currentLabelSticker.rotationDegrees,
                                                            flipHorizontal = false,
                                                            flipVertical = false
                                                        )

                                                    val newRotation =
                                                        normalizeStickerRotation(
                                                            currentLabelSticker.rotationDegrees +
                                                                    rotationChange
                                                        )

                                                    val newOffset =
                                                        clampStickerOffset(
                                                            offset = oldOffset + parentDelta,
                                                            postcardSize = postcardPreviewSize,
                                                            stickerSize = currentSize
                                                        )

                                                    viewModel.setSelectedLabelStickerId(labelSticker.id)
                                                    viewModel.setLabelStickers(
                                                        latestLabelStickers.map {
                                                            if (it.id == labelSticker.id) {
                                                                it.copy(
                                                                    offset = newOffset,
                                                                    rotationDegrees = newRotation
                                                                )
                                                            } else {
                                                                it
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .then(
                                        if (isLabelStickerVisuallySelected) {
                                            Modifier.border(
                                                width = 2.dp,
                                                color = GraphiteAccent,
                                                shape = RoundedCornerShape(4.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                LabelStickerContent(
                                    text = labelSticker.text,
                                    style = labelSticker.style,
                                    fontSizeSp =
                                        LABEL_STICKER_BASE_FONT_SIZE_SP *
                                                labelSticker.scale,
                                    customTapeColorArgb =
                                        labelSticker.customTapeColorArgb,
                                    modifier = Modifier.decorationLiftShadow(
                                        labelStickerLift,
                                        labelSticker.rotationDegrees
                                    )
                                )
                            }
                        }

                        val stampAim =
                            sealStampSession.phase as? SealStampPhase.Aiming
                        if (stampAim != null) {
                            SealStampAimLayer(
                                aim = stampAim,
                                capturedAtMillis = pc.capturedAt,
                                sealBaseSize = SEAL_BASE_SIZE,
                                postcardSize = postcardPreviewSize,
                                onMoveAim = sealStampSession::moveAim,
                                onTransformAim = sealStampSession::transformAim
                            )
                        }

                        // 사진 스티커 조준: 조준 중에는 조작 가능한 미리보기 + 십자,
                        // 핀셋이 오는 동안에는 목표 자리 표시만. 닿는 순간 사라진다.
                        val stickerPlacePhase = photoStickerPlaceSession.phase
                        val stickerAim =
                            when (stickerPlacePhase) {
                                is PhotoStickerPlacePhase.Aiming -> stickerPlacePhase
                                is PhotoStickerPlacePhase.Placing ->
                                    stickerPlacePhase.aim.takeIf { !stickerPlacePhase.placed }
                                PhotoStickerPlacePhase.Idle -> null
                            }
                        if (stickerAim != null) {
                            PhotoStickerAimLayer(
                                aim = stickerAim,
                                stickerBaseSize = STICKER_BASE_SIZE,
                                interactive = stickerPlacePhase is PhotoStickerPlacePhase.Aiming,
                                onMoveAim = { center ->
                                    photoStickerPlaceSession.moveAim(
                                        center = center,
                                        postcardSize = postcardPreviewSize,
                                        baseStickerSidePx = baseStickerPx
                                    )
                                },
                                onTransformAim = { zoom, rotationChange ->
                                    photoStickerPlaceSession.transformAim(
                                        zoom = zoom,
                                        rotationChange = rotationChange,
                                        postcardSize = postcardPreviewSize,
                                        baseStickerSidePx = baseStickerPx
                                    )
                                }
                            )
                        }

                        val textPlacePhase = textStickerPlaceSession.phase
                        val textAim =
                            when (textPlacePhase) {
                                is TextStickerPlacePhase.Aiming -> textPlacePhase
                                is TextStickerPlacePhase.Placing ->
                                    textPlacePhase.aim.takeIf { !textPlacePhase.placed }
                                TextStickerPlacePhase.Idle -> null
                            }
                        if (textAim != null) {
                            TextStickerAimLayer(
                                aim = textAim,
                                textSize = textStickerAimSize,
                                interactive = textPlacePhase is TextStickerPlacePhase.Aiming,
                                onMeasured = { size -> textStickerAimSize = size },
                                onMoveAim = { center ->
                                    textStickerPlaceSession.moveAim(
                                        center = center,
                                        postcardSize = postcardPreviewSize,
                                        textSize = textStickerAimSize
                                    )
                                },
                                onTransformAim = { zoom, rotationChange ->
                                    textStickerPlaceSession.transformAim(
                                        zoom = zoom,
                                        rotationChange = rotationChange,
                                        postcardSize = postcardPreviewSize,
                                        textSize = textStickerAimSize
                                    )
                                }
                            )
                        }

                        // 라벨 조준: 사진 스티커 조준과 같은 규칙(조준 중 조작, 손이 오는 동안 표시만).
                        val labelPlacePhase = labelStickerPlaceSession.phase
                        val labelAim =
                            when (labelPlacePhase) {
                                is LabelStickerPlacePhase.Aiming -> labelPlacePhase
                                is LabelStickerPlacePhase.Placing ->
                                    labelPlacePhase.aim.takeIf { !labelPlacePhase.placed }
                                LabelStickerPlacePhase.Idle -> null
                            }
                        if (labelAim != null) {
                            val labelAimSize = rememberLabelStickerSizePx(labelAim.draft)
                            LabelStickerAimLayer(
                                aim = labelAim,
                                labelSize = labelAimSize,
                                interactive = labelPlacePhase is LabelStickerPlacePhase.Aiming,
                                onMoveAim = { center ->
                                    labelStickerPlaceSession.moveAim(
                                        center = center,
                                        postcardSize = postcardPreviewSize,
                                        labelSize = labelAimSize
                                    )
                                },
                                onRotateAim = labelStickerPlaceSession::rotateAim
                            )
                        }

                        // 테이프 조준: 스티커 조준과 같은 규칙(조준 중 조작, 손이 오는 동안 표시만).
                        val tapePlacePhase = maskingTapePlaceSession.phase
                        val tapeAim =
                            when (tapePlacePhase) {
                                is MaskingTapePlacePhase.Aiming -> tapePlacePhase
                                is MaskingTapePlacePhase.Placing ->
                                    tapePlacePhase.aim.takeIf { !tapePlacePhase.placed }
                                MaskingTapePlacePhase.Idle -> null
                            }
                        if (tapeAim != null) {
                            MaskingTapeAimLayer(
                                aim = tapeAim,
                                interactive = tapePlacePhase is MaskingTapePlacePhase.Aiming,
                                onMoveAim = { center ->
                                    maskingTapePlaceSession.moveAim(
                                        center = center,
                                        postcardSize = postcardPreviewSize,
                                        tapeSize = maskingTapeSizePx(
                                            tapeAim.draft,
                                            stickerPlaceDensity
                                        )
                                    )
                                },
                                onRotateAim = maskingTapePlaceSession::rotateAim
                            )
                        }
                    }
                }
                if (isBackFace || isFlipAnimating) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .drawWithContent {
                                val legProgress = if (isBackFace) {
                                    (flipRotation.value / 180f).coerceIn(0f, 1f)
                                } else {
                                    1f - (flipRotation.value / 180f).coerceIn(0f, 1f)
                                }
                                val foldPath = cornerFoldClipPath(
                                    size = size,
                                    revealProgress = legProgress,
                                    revealed = isBackFace
                                )
                                clipPath(foldPath) {
                                    this@drawWithContent.drawContent()
                                }
                                if (isFlipAnimating) {
                                    drawCornerFoldCreaseShade(
                                        revealProgress = legProgress,
                                        revealed = isBackFace,
                                        bandWidthPx = 24f * density
                                    )
                                    if (!isBackFace) {
                                        // 뒷면이 넘어가는 중: 날개에 보이는 건 앞면 종이색.
                                        drawCornerFoldFlap(
                                            revealProgress = legProgress,
                                            flapPaperColor = Color(pc.backgroundColorArgb),
                                            curlShadePx = 40f * density
                                        )
                                    }
                                }
                            }
                            .clip(RectangleShape)
                    ) {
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
                }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(
                        rememberScrollState()
                    )
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            postcard?.let { pc ->

                val selectedSticker =
                    photoStickers.find {
                        it.id == selectedStickerId
                    }
                val selectedStickerIndex =
                    photoStickers.indexOfFirst {
                        it.id == selectedStickerId
                    }
                val canMoveSelectedStickerForward =
                    selectedStickerIndex != -1 &&
                            selectedStickerIndex < photoStickers.lastIndex
                val canMoveSelectedStickerBackward =
                    selectedStickerIndex > 0

                Spacer(
                    modifier = Modifier.height(14.dp)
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
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment =
                                    Alignment.CenterHorizontally
                            ) {
                            Column(
                                modifier =
                                    Modifier.fillMaxWidth(0.92f)
                            ) {
                    if (photoSubTabIndex == 0) {
                    PostcardLayoutPicker(
                        selectedLayout =
                            selectedLayout,
                        onLayoutSelected = { layout ->
                            viewModel.updateLayoutStyle(
                                layout.name
                            )
                        },
                        enabled = controlsEnabled,
                        modifier =
                            Modifier.fillMaxWidth()
                    )
                    } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        EditorUndoRedoButtons(
                            canUndo = canUndoPhotoTransform,
                            canRedo = canRedoPhotoTransform,
                            onUndo = {
                                viewModel.undoPhotoTransformChange()
                            },
                            onRedo = {
                                viewModel.redoPhotoTransformChange()
                            },
                            enabled = controlsEnabled,
                            undoContentDescription = "실행 취소",
                            redoContentDescription = "다시 실행"
                        )
                    }

                    Spacer(
                        modifier = Modifier.height(10.dp)
                    )

                    if (
                        selectedLayout ==
                        PostcardLayoutStyle.POLAROID
                    ) {
                        EditorPercentSlider(
                            label = "크기",
                            percent =
                                polaroidPhotoScalePercent,
                            minPercent = 75,
                            maxPercent = 105,
                            enabled = controlsEnabled,
                            onPreviewPercentChanged = { percent ->
                                if (!polaroidPhotoScaleDragSnapshotTaken) {
                                    viewModel.recordPhotoTransformSnapshotForUndo()
                                    polaroidPhotoScaleDragSnapshotTaken = true
                                }
                                viewModel
                                    .setPolaroidPhotoScalePreview(
                                        percent / 100f
                                    )
                            },
                            onPercentConfirmed = { percent ->
                                if (!polaroidPhotoScaleDragSnapshotTaken) {
                                    viewModel.recordPhotoTransformSnapshotForUndo()
                                }
                                polaroidPhotoScaleDragSnapshotTaken = false
                                viewModel
                                    .savePolaroidPhotoScale(
                                        percent / 100f
                                    )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        // TAPED_FILM·LETTER는 layoutFor()에서 0.85~1.15로
                        // 클램프하므로 슬라이더 범위도 동일하게 맞춘다.
                        val isNarrowScaleRange =
                            selectedLayout ==
                                    PostcardLayoutStyle.TAPED_FILM ||
                                    selectedLayout ==
                                    PostcardLayoutStyle.LETTER

                        EditorPercentSlider(
                            label = "크기",
                            percent =
                                stampPhotoScalePercent,
                            minPercent = if (isNarrowScaleRange) 85 else 70,
                            maxPercent = if (isNarrowScaleRange) 115 else 130,
                            enabled = controlsEnabled,
                            onPreviewPercentChanged = { percent ->
                                if (!stampPhotoScaleDragSnapshotTaken) {
                                    viewModel.recordPhotoTransformSnapshotForUndo()
                                    stampPhotoScaleDragSnapshotTaken = true
                                }
                                viewModel
                                    .setStampPhotoScalePreview(
                                        percent / 100f
                                    )
                            },
                            onPercentConfirmed = { percent ->
                                if (!stampPhotoScaleDragSnapshotTaken) {
                                    viewModel.recordPhotoTransformSnapshotForUndo()
                                }
                                stampPhotoScaleDragSnapshotTaken = false
                                viewModel
                                    .saveStampPhotoScale(
                                        percent / 100f
                                    )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(
                        modifier = Modifier.height(14.dp)
                    )

                    EditorPercentSlider(
                        label = "블러",
                        percent =
                            photoEdgeBlurPercent,
                        minPercent = 0,
                        maxPercent = 100,
                        enabled = controlsEnabled,
                        onPreviewPercentChanged = { percent ->
                            if (!photoEdgeBlurDragSnapshotTaken) {
                                viewModel.recordPhotoTransformSnapshotForUndo()
                                photoEdgeBlurDragSnapshotTaken = true
                            }
                            viewModel
                                .setPhotoEdgeBlurPreview(
                                    percent / 100f
                                )
                        },
                        onPercentConfirmed = { percent ->
                            if (!photoEdgeBlurDragSnapshotTaken) {
                                viewModel.recordPhotoTransformSnapshotForUndo()
                            }
                            photoEdgeBlurDragSnapshotTaken = false
                            viewModel
                                .savePhotoEdgeBlur(
                                    percent / 100f
                                )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    }
                            }
                            }
                        }

                        1 -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment =
                                    Alignment.CenterHorizontally
                            ) {
                            Column(
                                modifier =
                                    Modifier.fillMaxWidth(0.92f)
                            ) {
                    if (backgroundSubTabIndex == 0) {
                    PostcardBackgroundColorPicker(
                        selectedColorArgb =
                            pc.backgroundColorArgb,
                        enabled = controlsEnabled,
                        onColorSelected = { colorArgb ->
                            viewModel.updateBackgroundColor(
                                colorArgb
                            )
                        },
                        modifier =
                            Modifier.fillMaxWidth()
                    )

                    Spacer(
                        modifier = Modifier.height(8.dp)
                    )

                    TextButton(
                        onClick = {
                            showCustomColorDialog = true
                        },
                        enabled = controlsEnabled,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = BrutalBlack
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )

                        Spacer(
                            modifier = Modifier.size(6.dp)
                        )

                        Text(
                            text = "직접 고르기",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(
                        modifier = Modifier.height(14.dp)
                    )

                    EditorSecondaryButton(
                        text =
                            if (
                                photoColorExtractionState is
                                        PhotoColorExtractionState.Extracting
                            ) {
                                "색 추출 중..."
                            } else {
                                "사진에서 색 가져오기"
                            },
                        icon = Icons.Default.Palette,
                        enabled =
                            controlsEnabled &&
                                    photoColorExtractionState !is
                                            PhotoColorExtractionState.Extracting,
                        onClick = {
                            viewModel
                                .extractBackgroundColorsFromPhoto()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    (
                            photoColorExtractionState as?
                                    PhotoColorExtractionState.Success
                            )?.let { successState ->
                        Spacer(
                            modifier = Modifier.height(14.dp)
                        )

                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            successState.colors.forEach { extractedColor ->
                                BackgroundColorSwatch(
                                    colorArgb = extractedColor.colorArgb,
                                    selected =
                                        pc.backgroundColorArgb ==
                                                extractedColor.colorArgb,
                                    enabled = controlsEnabled,
                                    onClick = {
                                        viewModel
                                            .updateBackgroundColor(
                                                extractedColor
                                                    .colorArgb
                                            )
                                    }
                                )
                            }
                        }
                    }

                    (
                            photoColorExtractionState as?
                                    PhotoColorExtractionState.Error
                            )?.let { errorState ->
                        Spacer(
                            modifier = Modifier.height(10.dp)
                        )

                        Text(
                            text = errorState.message,
                            color = GalleryDangerRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    } else {
                    PostcardBackgroundPatternPicker(
                        selectedPattern = selectedPattern,
                        enabled = controlsEnabled,
                        onPatternSelected = { pattern ->
                            viewModel
                                .updateBackgroundPattern(
                                    pattern.name
                                )
                        },
                        modifier =
                            Modifier.fillMaxWidth()
                    )

                    Spacer(
                        modifier = Modifier.height(14.dp)
                    )

                    EditorPercentSlider(
                        label = "패턴 세기",
                        percent =
                            backgroundPatternDensityPercent,
                        minPercent = 70,
                        maxPercent = 150,
                        enabled = controlsEnabled,
                        onPreviewPercentChanged = { percent ->
                            viewModel
                                .setBackgroundPatternDensityPreview(
                                    percent / 100f
                                )
                        },
                        onPercentConfirmed = { percent ->
                            viewModel
                                .saveBackgroundPatternDensity(
                                    percent / 100f
                                )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    }
                            }
                            }
                        }

                        2 -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment =
                                    Alignment.CenterHorizontally
                            ) {
                            Column(
                                modifier =
                                    Modifier.fillMaxWidth(0.92f)
                            ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text =
                                if (pc.message.isBlank()) {
                                    "글귀가 비어 있어."
                                } else {
                                    pc.message
                                },
                            color =
                                if (pc.message.isBlank()) {
                                    GraphiteAccent
                                } else {
                                    BrutalBlack
                                },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        TextButton(
                            onClick = {
                                messageDraft = pc.message
                                showMessageDialog = true
                            },
                            enabled = controlsEnabled,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = BrutalBlack
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )

                            Spacer(
                                modifier = Modifier.size(6.dp)
                            )

                            Text(
                                text = "편집",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(
                        modifier = Modifier.height(14.dp)
                    )

                    EditorPercentSlider(
                        label = "크기",
                        percent = messageTextScalePercent,
                        minPercent = 60,
                        maxPercent = 140,
                        enabled = controlsEnabled,
                        onPreviewPercentChanged = { percent ->
                            viewModel.setMessageTextScalePreview(
                                percent / 100f
                            )
                        },
                        onPercentConfirmed = { percent ->
                            viewModel.saveMessageTextScale(
                                percent / 100f
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                            }
                            }
                        }

                        3 -> {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(0.92f)
                                ) {
                                // 사진/텍스트/라벨 선택 navigation은 53일차
                                // 제7단계에서 하단 고정 영역(EditorSubcategoryNavBar)
                                // 으로 옮겨졌다. 여기서는 stickerSubTabIndex가
                                // 가리키는 하위 패널만 그린다.
                                if (stickerSubTabIndex == 0) {
                                PhotoStickerPickerPanel(
                                    photoStickers = photoStickers,
                                    selectedStickerId = selectedStickerId,
                                    backgroundRemovalError = backgroundRemovalError,
                                    onSelectSticker = { id ->
                                        viewModel.setSelectedStickerId(id)
                                    },
                                    onAddFromGallery = { uri ->
                                        backgroundRemovalError = null
                                        viewModel.resetStickerBackgroundRemovalState()
                                        viewModel.importGalleryPhotoStickerOriginal(
                                            postcardId,
                                            uri,
                                            onImported = ::startPhotoStickerAim
                                        )
                                    },
                                    onAddFromFile = { uri ->
                                        backgroundRemovalError = null
                                        viewModel.resetStickerBackgroundRemovalState()
                                        startPhotoStickerAim(uri)
                                    },
                                    onAddFromCamera = { captureFile ->
                                        backgroundRemovalError = null
                                        viewModel.resetStickerBackgroundRemovalState()
                                        viewModel.importCameraPhotoStickerOriginal(
                                            postcardId,
                                            captureFile,
                                            onImported = ::startPhotoStickerAim
                                        )
                                    },
                                    isPlaceAiming = photoStickerPlaceSession.isAiming,
                                    onPlaceSticker = {
                                        photoStickerPlaceSession.beginPlace()
                                    },
                                    onCancelPlaceAim = {
                                        photoStickerPlaceSession.cancelAiming()
                                            .forEach(::discardPhotoStickerAimOriginal)
                                    },
                                    placeAimBackgroundState =
                                        (photoStickerPlaceSession.phase as? PhotoStickerPlacePhase.Aiming)
                                            ?.let { aim ->
                                                PhotoStickerAimBackgroundState(
                                                    isRemoved = aim.isBackgroundRemoved,
                                                    isRemoving = aim.isRemovingBackground,
                                                    error = photoStickerAimBackgroundError
                                                )
                                            },
                                    onTogglePlaceAimBackground = {
                                        togglePhotoStickerAimBackground()
                                    },
                                    onStashSticker = { id ->
                                        viewModel.stashPhotoSticker(id)
                                    },
                                    onDeleteSticker = { id ->
                                        val sticker = photoStickers.find { it.id == id }
                                        val removedBgUriToDelete = sticker?.removedBgUri

                                        viewModel.recordStickerSnapshotForUndo()

                                        val remaining = photoStickers.filter { it.id != id }
                                        viewModel.setPhotoStickers(remaining)

                                        removedBgUriToDelete?.let { uri ->
                                            viewModel.deleteStickerCacheUri(uri)
                                        }
                                        sticker?.originalUri?.let { uri ->
                                            viewModel.deleteStickerOriginalIfUnreferenced(
                                                uri,
                                                remaining
                                            )
                                        }
                                        stickerSizes -= id
                                        if (selectedStickerId == id) {
                                            viewModel.setSelectedStickerId(
                                                remaining.lastOrNull()?.id
                                            )
                                        }
                                    },
                                    onDuplicateSticker = { id ->
                                        viewModel.duplicateSticker(id)
                                    },
                                    onUndoSticker = {
                                        viewModel.undoStickerChange()
                                    },
                                    onRedoSticker = {
                                        viewModel.redoStickerChange()
                                    },
                                    canUndoSticker = canUndoSticker,
                                    canRedoSticker = canRedoSticker,
                                    isRemovingBackground = isRemovingBackground,
                                    onSelectEdgeStyle = { style ->
                                        selectedStickerId?.let { id ->
                                            viewModel.setPhotoStickerEdgeStyle(
                                                stickerId = id,
                                                style = style
                                            )
                                        }
                                    },
                                    onToggleBackgroundRemoval = {
                                        selectedSticker?.let { sticker ->
                                            if (sticker.isBackgroundRemoved) {
                                                viewModel.recordStickerSnapshotForUndo()
                                                viewModel.setPhotoStickers(
                                                    photoStickers.map {
                                                        if (it.id == sticker.id) {
                                                            it.copy(
                                                                displayedUri = it.originalUri,
                                                                isBackgroundRemoved = false
                                                            )
                                                        } else {
                                                            it
                                                        }
                                                    }
                                                )
                                                backgroundRemovalError = null
                                            } else {
                                                backgroundRemovalError = null
                                                @Suppress("SpellCheckingInspection")
                                                val removedBgUri =
                                                    sticker.removedBgUri
                                                if (removedBgUri != null) {
                                                    viewModel.recordStickerSnapshotForUndo()
                                                    viewModel.setPhotoStickers(
                                                        photoStickers.map {
                                                            if (it.id == sticker.id) {
                                                                it.copy(
                                                                    displayedUri = removedBgUri,
                                                                    isBackgroundRemoved = true
                                                                )
                                                            } else {
                                                                it
                                                            }
                                                        }
                                                    )
                                                } else {
                                                    viewModel.removeStickerBackground(
                                                        stickerId = sticker.id,
                                                        sourceUri = sticker.originalUri
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    canMoveForward = canMoveSelectedStickerForward,
                                    canMoveBackward = canMoveSelectedStickerBackward,
                                    onMoveForward = {
                                        selectedSticker?.let {
                                            viewModel.moveStickerForward(it.id)
                                        }
                                    },
                                    onMoveBackward = {
                                        selectedSticker?.let {
                                            viewModel.moveStickerBackward(it.id)
                                        }
                                    },
                                    enabled = controlsEnabled && !photoStickerPlaceSession.isPlacing,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                } else if (stickerSubTabIndex == 1) {
                                TextStickerPickerPanel(
                                    textStickers = textStickers,
                                    selectedTextStickerId = selectedTextStickerId,
                                    onSelectTextSticker = { id ->
                                        viewModel.setSelectedTextStickerId(
                                            if (selectedTextStickerId == id) {
                                                null
                                            } else {
                                                id
                                            }
                                        )
                                    },
                                    onAddTextSticker = { text, colorArgb, outlineColorArgb ->
                                        val newTextSticker = TextStickerItem(
                                            text = text,
                                            colorArgb = colorArgb,
                                            outlineColorArgb = outlineColorArgb
                                        )
                                        if (postcardPreviewSize == IntSize.Zero) {
                                            // 엽서 크기를 아직 모르면 조준 없이 예전처럼 가운데에 붙인다.
                                            viewModel.recordTextStickerSnapshotForUndo()
                                            viewModel.setTextStickers(textStickers + newTextSticker)
                                            viewModel.setSelectedTextStickerId(newTextSticker.id)
                                        } else {
                                            // 바로 붙이지 않고 조준부터 — 실제 스티커는 핀셋이
                                            // 종이에 닿는 순간 undo 한 건으로 만들어진다.
                                            viewModel.setSelectedTextStickerId(null)
                                            textStickerAimSize = IntSize.Zero
                                            textStickerPlaceSession.startAiming(
                                                draft = newTextSticker,
                                                postcardSize = postcardPreviewSize
                                            )
                                        }
                                    },
                                    isPlaceAiming = textStickerPlaceSession.isAiming,
                                    onPlaceTextSticker = {
                                        textStickerPlaceSession.beginPlace(
                                            textSize = textStickerAimSize,
                                            postcardSize = postcardPreviewSize
                                        )
                                    },
                                    onCancelPlaceAim = {
                                        textStickerPlaceSession.cancelAiming()
                                    },
                                    onEditTextSticker = { id, text, colorArgb, outlineColorArgb ->
                                        viewModel.recordTextStickerSnapshotForUndo()
                                        viewModel.setTextStickers(
                                            textStickers.map {
                                                if (it.id == id) {
                                                    it.copy(
                                                        text = text,
                                                        colorArgb = colorArgb,
                                                        outlineColorArgb = outlineColorArgb
                                                    )
                                                } else {
                                                    it
                                                }
                                            }
                                        )
                                    },
                                    onDeleteTextSticker = { id ->
                                        viewModel.recordTextStickerSnapshotForUndo()
                                        val remaining = textStickers.filter { it.id != id }
                                        viewModel.setTextStickers(remaining)
                                        textStickerSizes -= id
                                        if (selectedTextStickerId == id) {
                                            viewModel.setSelectedTextStickerId(null)
                                        }
                                    },
                                    onUndoTextSticker = {
                                        viewModel.undoTextStickerChange()
                                    },
                                    onRedoTextSticker = {
                                        viewModel.redoTextStickerChange()
                                    },
                                    canUndoTextSticker = canUndoTextSticker,
                                    canRedoTextSticker = canRedoTextSticker,
                                    enabled = controlsEnabled && !textStickerPlaceSession.isPlacing,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                } else if (stickerSubTabIndex == STICKER_STASH_SUB_TAB_INDEX) {
                                // 110일차: 통의 조각을 고르면 사진 칸으로 넘어가 기존 핀셋 조준을 쓴다.
                                StickerStashPickerPanel(
                                    stashedStickers = stashedPhotoStickers,
                                    enabled = controlsEnabled && !photoStickerPlaceSession.isPlacing,
                                    onPick = { stashed ->
                                        backgroundRemovalError = null
                                        viewModel.resetStickerBackgroundRemovalState()
                                        stickerSubTabIndex = 0
                                        viewModel.importStashedPhotoSticker(
                                            postcardId = postcardId,
                                            stashed = stashed
                                        ) { originalUri, cutoutUri, cutoutSilhouette ->
                                            startStashedPhotoStickerAim(
                                                originalUri = originalUri,
                                                cutoutUri = cutoutUri,
                                                cutoutSilhouette = cutoutSilhouette,
                                                stashed = stashed
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                } else {
                                LabelStickerPickerPanel(
                                    labelStickers = labelStickers,
                                    selectedLabelStickerId = selectedLabelStickerId,
                                    onSelectLabelSticker = { id ->
                                        viewModel.setSelectedLabelStickerId(
                                            if (selectedLabelStickerId == id) {
                                                null
                                            } else {
                                                id
                                            }
                                        )
                                    },
                                    onAddLabelSticker = { text, style, customTapeColorArgb ->
                                        val newLabelSticker = LabelStickerItem(
                                            text = text,
                                            style = style,
                                            customTapeColorArgb = customTapeColorArgb
                                        )
                                        if (postcardPreviewSize == IntSize.Zero) {
                                            // 엽서 크기를 아직 모르면 조준 없이 예전처럼 가운데에 붙인다.
                                            viewModel.recordLabelStickerSnapshotForUndo()
                                            viewModel.setLabelStickers(
                                                labelStickers + newLabelSticker
                                            )
                                            viewModel.setSelectedLabelStickerId(
                                                newLabelSticker.id
                                            )
                                        } else {
                                            // 바로 붙이지 않고 조준부터 — 실제 라벨은 핀셋이
                                            // 종이에 닿는 순간 undo 한 건으로 만들어진다.
                                            viewModel.setSelectedLabelStickerId(null)
                                            labelStickerPlaceSession.startAiming(
                                                draft = newLabelSticker,
                                                postcardSize = postcardPreviewSize,
                                                labelSize = labelStickerSizePx(
                                                    newLabelSticker,
                                                    stickerPlaceDensity
                                                )
                                            )
                                        }
                                    },
                                    onEditLabelSticker = { id, text, style, customTapeColorArgb ->
                                        viewModel.recordLabelStickerSnapshotForUndo()
                                        viewModel.setLabelStickers(
                                            labelStickers.map {
                                                if (it.id == id) {
                                                    it.copy(
                                                        text = text,
                                                        style = style,
                                                        customTapeColorArgb = customTapeColorArgb
                                                    )
                                                } else {
                                                    it
                                                }
                                            }
                                        )
                                    },
                                    onDeleteLabelSticker = { id ->
                                        viewModel.recordLabelStickerSnapshotForUndo()
                                        val remaining = labelStickers.filter { it.id != id }
                                        viewModel.setLabelStickers(remaining)
                                        labelStickerSizes -= id
                                        if (selectedLabelStickerId == id) {
                                            viewModel.setSelectedLabelStickerId(null)
                                        }
                                    },
                                    onUndoLabelSticker = {
                                        viewModel.undoLabelStickerChange()
                                    },
                                    onRedoLabelSticker = {
                                        viewModel.redoLabelStickerChange()
                                    },
                                    canUndoLabelSticker = canUndoLabelSticker,
                                    canRedoLabelSticker = canRedoLabelSticker,
                                    enabled = controlsEnabled && !labelStickerPlaceSession.isPlacing,
                                    modifier = Modifier.fillMaxWidth(),
                                    isPlaceAiming = labelStickerPlaceSession.isAiming,
                                    onPlaceLabelSticker = {
                                        labelStickerPlaceSession.beginPlace()
                                    },
                                    onCancelPlaceAim = {
                                        labelStickerPlaceSession.cancelAiming()
                                    }
                                )
                                }
                                }
                            }
                        }

                        4 -> {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                MaskingTapePickerPanel(
                                    photoMaskingTapes = photoMaskingTapes,
                                    selectedMaskingTapeId = selectedMaskingTapeId,
                                    creationTabIndex = maskingTapeCreationTabIndex,
                                    onSelectMaskingTape = { id ->
                                        viewModel.setSelectedMaskingTapeId(
                                            if (selectedMaskingTapeId == id) {
                                                null
                                            } else {
                                                id
                                            }
                                        )
                                    },
                                    // 세 생성 방식 모두 바로 붙이지 않고 조준부터 — 실제 테이프는
                                    // 손가락이 종이에 닿는 순간 undo 한 건으로 만들어진다.
                                    onAddMaskingTape = { style ->
                                        startMaskingTapeAim(MaskingTapeItem(style = style))
                                    },
                                    onAddCustomMaskingTape = { baseColorArgb, patternColorArgb, patternKind ->
                                        startMaskingTapeAim(
                                            MaskingTapeItem(
                                                style = MaskingTapeStyle.CUSTOM,
                                                customBaseColorArgb = baseColorArgb,
                                                customPatternColorArgb = patternColorArgb,
                                                customPatternKind = patternKind
                                            )
                                        )
                                    },
                                    onAddPhotoMaskingTape = { uri ->
                                        viewModel.importMaskingTapePhoto(
                                            postcardId = postcardId,
                                            sourceUri = uri
                                        ) { photoUri ->
                                            startMaskingTapeAim(
                                                MaskingTapeItem(
                                                    style = MaskingTapeStyle.PHOTO,
                                                    photoUri = photoUri
                                                )
                                            )
                                        }
                                    },
                                    onDeleteMaskingTape = { id ->
                                        val tape =
                                            photoMaskingTapes.find {
                                                it.id == id
                                            }
                                        val photoUriToDelete =
                                            tape?.photoUri

                                        viewModel.recordMaskingTapeSnapshotForUndo()
                                        val remaining =
                                            photoMaskingTapes.filter {
                                                it.id != id
                                            }
                                        viewModel.setPhotoMaskingTapes(remaining)

                                        photoUriToDelete?.let { uri ->
                                            viewModel.deleteMaskingTapePhotoIfUnreferenced(
                                                uri,
                                                remaining
                                            )
                                        }

                                        maskingTapeSizes -= id
                                        if (selectedMaskingTapeId == id) {
                                            viewModel.setSelectedMaskingTapeId(
                                                remaining.lastOrNull()?.id
                                            )
                                        }
                                    },
                                    onDuplicateMaskingTape = { id ->
                                        viewModel.duplicateMaskingTape(id)
                                    },
                                    onEditMaskingTapeProperties = {
                                        id, edgeStyle, lengthScale, thicknessScale, rotationDegrees ->
                                        viewModel.recordMaskingTapeSnapshotForUndo()
                                        viewModel.setPhotoMaskingTapes(
                                            photoMaskingTapes.map {
                                                if (it.id == id) {
                                                    it.copy(
                                                        edgeStyle = edgeStyle,
                                                        lengthScale = lengthScale,
                                                        thicknessScale = thicknessScale,
                                                        rotationDegrees = rotationDegrees
                                                    )
                                                } else {
                                                    it
                                                }
                                            }
                                        )
                                    },
                                    onUndoMaskingTape = {
                                        viewModel.undoMaskingTapeChange()
                                    },
                                    onRedoMaskingTape = {
                                        viewModel.redoMaskingTapeChange()
                                    },
                                    canUndoMaskingTape = canUndoMaskingTape,
                                    canRedoMaskingTape = canRedoMaskingTape,
                                    enabled = controlsEnabled && !maskingTapePlaceSession.isPlacing,
                                    modifier = Modifier.fillMaxWidth(0.92f),
                                    isPlaceAiming = maskingTapePlaceSession.isAiming,
                                    placeAimTape =
                                        (maskingTapePlaceSession.phase as? MaskingTapePlacePhase.Aiming)
                                            ?.let { it.draft.copy(rotationDegrees = it.rotationDegrees) },
                                    onEditPlaceAim = { edgeStyle, lengthScale, thicknessScale, rotationDegrees ->
                                        maskingTapePlaceSession.editAim(
                                            edgeStyle = edgeStyle,
                                            lengthScale = lengthScale,
                                            thicknessScale = thicknessScale,
                                            rotationDegrees = rotationDegrees,
                                            postcardSize = postcardPreviewSize
                                        ) { tape -> maskingTapeSizePx(tape, stickerPlaceDensity) }
                                    },
                                    onPlaceMaskingTape = {
                                        maskingTapePlaceSession.beginPlace()
                                    },
                                    onCancelPlaceAim = {
                                        maskingTapePlaceSession.cancelAiming()
                                            .forEach(::discardMaskingTapeAimDraft)
                                    }
                                )
                            }
                        }

                        5 -> {
                            val selectedSealForBoundsCheck =
                                photoSeals.find { it.id == selectedSealId }
                            val selectedSealOutOfBounds =
                                selectedSealForBoundsCheck?.offset != null &&
                                        postcardPreviewSize != IntSize.Zero &&
                                        sealSizes[selectedSealForBoundsCheck.id]?.let { sealSize ->
                                            correctSealOffsetForMinimumVisibility(
                                                offset = selectedSealForBoundsCheck.offset,
                                                sealSize = sealSize,
                                                rotationDegrees = selectedSealForBoundsCheck.rotationDegrees,
                                                postcardSize = postcardPreviewSize,
                                                minimumVisibleEdgePx = sealMinVisibleEdgePx
                                            ) != selectedSealForBoundsCheck.offset
                                        } == true

                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                SealPickerPanel(
                                    photoSeals = photoSeals,
                                    selectedSealId = selectedSealId,
                                    isSelectedSealOutOfBounds = selectedSealOutOfBounds,
                                    onRestoreSealPosition = {
                                        val target = selectedSealForBoundsCheck
                                        val targetSize =
                                            target?.let { sealSizes[it.id] }

                                        if (target != null && targetSize != null) {
                                            viewModel.recordSealSnapshotForUndo()
                                            val restoredOffset =
                                                centeredStickerOffset(
                                                    postcardSize = postcardPreviewSize,
                                                    stickerSize = targetSize
                                                )
                                            viewModel.setPhotoSeals(
                                                photoSeals.map {
                                                    if (it.id == target.id) {
                                                        it.copy(offset = restoredOffset)
                                                    } else {
                                                        it
                                                    }
                                                }
                                            )
                                        }
                                    },
                                    onSelectSeal = { id ->
                                        viewModel.setSelectedSealId(
                                            if (selectedSealId == id) {
                                                null
                                            } else {
                                                id
                                            }
                                        )
                                    },
                                    onAddSeal = { type, colorArgb ->
                                        if (photoSeals.size >= MAX_SEAL_COUNT) {
                                            Toast.makeText(
                                                context,
                                                "도장은 엽서 한 장에 최대 ${MAX_SEAL_COUNT}개까지만 붙일 수 있어.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else if (postcardPreviewSize != IntSize.Zero) {
                                            // 바로 붙이지 않고 조준부터 — 실제 도장은 손이
                                            // 종이에 닿는 순간(SealStampHandOverlay onContact)에
                                            // 기존과 같은 undo 한 건으로 만들어진다.
                                            viewModel.setSelectedSealId(null)
                                            sealStampSession.startAiming(
                                                type = type,
                                                colorArgb = colorArgb,
                                                center = Offset(
                                                    postcardPreviewSize.width / 2f,
                                                    postcardPreviewSize.height / 2f
                                                )
                                            )
                                        }
                                    },
                                    isStampAiming = sealStampSession.isAiming,
                                    onStampSeal = {
                                        sealStampSession.beginStamp()
                                    },
                                    onCancelStampAim = {
                                        sealStampSession.cancelAiming()
                                    },
                                    onDeleteSeal = { id ->
                                        viewModel.recordSealSnapshotForUndo()
                                        val remaining =
                                            photoSeals.filter {
                                                it.id != id
                                            }
                                        viewModel.setPhotoSeals(remaining)
                                        sealSizes -= id
                                        if (selectedSealId == id) {
                                            viewModel.setSelectedSealId(
                                                remaining.lastOrNull()?.id
                                            )
                                        }
                                    },
                                    onEditSeal = { id, type, colorArgb ->
                                        viewModel.recordSealSnapshotForUndo()
                                        viewModel.setPhotoSeals(
                                            photoSeals.map {
                                                if (it.id == id) {
                                                    it.copy(
                                                        type = type,
                                                        colorArgb = colorArgb
                                                    )
                                                } else {
                                                    it
                                                }
                                            }
                                        )
                                    },
                                    onUndoSeal = {
                                        viewModel.undoSealChange()
                                    },
                                    onRedoSeal = {
                                        viewModel.redoSealChange()
                                    },
                                    canUndoSeal = canUndoSeal,
                                    canRedoSeal = canRedoSeal,
                                    enabled = controlsEnabled && !sealStampSession.isStamping,
                                    modifier = Modifier.fillMaxWidth(0.92f)
                                )
                            }
                        }

                        6 -> {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                DoodlePanel(
                                    doodleColorArgb = doodleColorArgb,
                                    onColorSelected = { doodleColorArgb = it },
                                    colorSelectionEnabled = doodleTool != DoodleTool.PENCIL,
                                    pickToolHintVisible = doodleTool == null,
                                    previewTool = doodleTool,
                                    postcardWidthPx = postcardPreviewSize.width,
                                    doodleWidth = doodleWidth,
                                    onWidthSelected = { doodleWidth = it },
                                    strokeCount = doodleStrokes.size,
                                    onClearAll = {
                                        if (doodleStrokes.isNotEmpty()) {
                                            viewModel.recordDoodleSnapshotForUndo()
                                            viewModel.setDoodleStrokes(emptyList())
                                        }
                                    },
                                    onUndo = {
                                        viewModel.undoDoodleChange()
                                    },
                                    onRedo = {
                                        viewModel.redoDoodleChange()
                                    },
                                    canUndo = canUndoDoodle,
                                    canRedo = canRedoDoodle,
                                    enabled = controlsEnabled,
                                    modifier = Modifier.fillMaxWidth(0.92f)
                                )
                            }
                        }
                    }
                }

                Spacer(
                    modifier = Modifier.height(14.dp)
                )
                if (
                    layoutUpdateState
                            is LayoutUpdateState.Saving
                ) {
                    Spacer(
                        modifier = Modifier.height(14.dp)
                    )

                    Row(
                        verticalAlignment =
                            Alignment.CenterVertically,
                        horizontalArrangement =
                            Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = BrutalBlack,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(22.dp)
                        )

                        Text(
                            text = "레이아웃 저장 중...",
                            color = BrutalBlack,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (
                    backgroundUpdateState
                            is BackgroundUpdateState.Saving
                ) {
                    Spacer(
                        modifier = Modifier.height(14.dp)
                    )

                    Row(
                        verticalAlignment =
                            Alignment.CenterVertically,
                        horizontalArrangement =
                            Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = BrutalBlack,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(22.dp)
                        )

                        Text(
                            text = "배경 저장 중...",
                            color = BrutalBlack,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                run {
                    // "저장됨"은 잠깐 보였다 스스로 사라진다. 나머지 상태는 그대로 유지된다.
                    var showSavedBriefly by remember { mutableStateOf(false) }

                    LaunchedEffect(draftSaveStatus) {
                        if (draftSaveStatus is DraftSaveStatus.Saved) {
                            showSavedBriefly = true
                            delay(1500.milliseconds)
                            showSavedBriefly = false
                        } else {
                            showSavedBriefly = false
                        }
                    }

                    val draftSaveStatusText = when (draftSaveStatus) {
                        DraftSaveStatus.PendingChanges,
                        DraftSaveStatus.Saving -> "꾸미기 저장 중…"
                        DraftSaveStatus.Saved ->
                            "✓ 편집 내용 임시 저장됨".takeIf { showSavedBriefly }
                        DraftSaveStatus.Failed -> "꾸미기를 저장하지 못했어"
                        DraftSaveStatus.Idle -> null
                    }

                    AnimatedVisibility(
                        visible = draftSaveStatusText != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Column {
                            Spacer(
                                modifier = Modifier.height(6.dp)
                            )

                            Text(
                                text = draftSaveStatusText.orEmpty(),
                                color =
                                    if (draftSaveStatus is DraftSaveStatus.Failed) {
                                        GalleryDangerRed
                                    } else {
                                        InkSecondary
                                    },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(
                    modifier = Modifier.height(
                        if (
                            customizationPagerState.currentPage == STICKER_TAB_PAGE_INDEX ||
                            customizationPagerState.currentPage == MASKING_TAPE_TAB_PAGE_INDEX ||
                            customizationPagerState.currentPage == DOODLE_TAB_PAGE_INDEX
                        ) {
                            // 스티커·마스킹테이프·낙서 탭에서만 고정 영역에
                            // EditorSubcategoryNavBar가 한 줄 더 얹히므로
                            // 그만큼 스크롤 하단 여백을 더 확보한다.
                            152.dp
                        } else {
                            96.dp
                        }
                    )
                )
            }
            }
        }

        Column {
            // 125일차: 화면에 보이는 제목은 없앴지만 접근성 서비스가 이 화면의 목적을
            // 알 수 있게 상단바에 같은 이름을 paneTitle로 남긴다.
            // 높이 56dp = 버튼 터치 칸 48dp + 위아래 4dp(실기기 비교 후 64dp에서 축소).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GalleryPaperWhite)
                    .semantics { paneTitle = "엽서 꾸미기" }
                    .padding(
                        horizontal = 8.dp,
                        vertical = 4.dp
                    ),
                verticalAlignment =
                    Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = navigateBackAfterPendingStyleSaves,
                    enabled = controlsEnabled
                ) {
                    Icon(
                        imageVector =
                            Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "뒤로",
                        tint = BrutalBlack
                    )
                }

                // 뒤로가기와 오른쪽 기능 묶음을 양끝으로 나눈다.
                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = triggerFlip,
                    enabled = controlsEnabled && !isFlipAnimating
                ) {
                    Icon(
                        imageVector = Icons.Default.Flip,
                        contentDescription =
                            if (isBackFace) {
                                "앞면으로 뒤집기"
                            } else {
                                "뒷면으로 뒤집기"
                            },
                        tint = BrutalBlack
                    )
                }

                IconButton(
                    onClick = {
                        viewModel.saveEditsAndClearDraft(
                            postcardId
                        )
                    },
                    enabled = controlsEnabled
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = "꾸미기 완료 저장",
                        tint = SunsetGold
                    )
                }

                // 125일차: 공유·파일 내보내기는 케밥 메뉴에서 상단바로 옮겼다. 실행 블록은
                // 메뉴에 있던 그대로다(뒷면 분기 → 크기 미측정 안내 → 공통 조립 진입점).
                // 준비 중에는 controlsEnabled가 꺼져 다시 누를 수 없고, 아이콘 자리에
                // 같은 크기의 진행 표시를 보여 준다(버튼 칸 48dp는 그대로).
                IconButton(
                    onClick = {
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
                    enabled = controlsEnabled
                ) {
                    if (shareState is ShareState.Preparing) {
                        CircularProgressIndicator(
                            color = BrutalBlack,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .size(18.dp)
                                .semantics { contentDescription = "공유 준비 중" }
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "공유",
                            tint = BrutalBlack
                        )
                    }
                }

                IconButton(
                    onClick = {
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
                    enabled = controlsEnabled
                ) {
                    if (exportState is ExportState.Exporting) {
                        CircularProgressIndicator(
                            color = BrutalBlack,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .size(18.dp)
                                .semantics { contentDescription = "파일 내보내는 중" }
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "파일 내보내기",
                            tint = BrutalBlack
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = {
                            moreMenuExpanded = true
                        },
                        enabled = controlsEnabled
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "더보기",
                            tint = BrutalBlack
                        )
                    }

                    DropdownMenu(
                        expanded = moreMenuExpanded,
                        onDismissRequest = {
                            moreMenuExpanded = false
                        },
                        shape = RectangleShape,
                        containerColor = PaperSurface
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (hasBookmark) "기억 책갈피 다시 꾸미기" else "기억 책갈피 만들기",
                                    color = BrutalBlack
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.BookmarkBorder,
                                    contentDescription = null,
                                    tint = BrutalBlack
                                )
                            },
                            enabled = controlsEnabled && postcard != null,
                            onClick = {
                                moreMenuExpanded = false
                                bookmarkViewModel.session.open(postcardId)
                            }
                        )

                        DropdownMenuItem(
                            text = {
                                Text(text = "미래 우체통", color = BrutalBlack)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.MailOutline,
                                    contentDescription = null,
                                    tint = BrutalBlack
                                )
                            },
                            enabled = controlsEnabled,
                            onClick = {
                                moreMenuExpanded = false
                                showFutureMailDatePicker = true
                            }
                        )

                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "삭제",
                                    color = GalleryDangerRed
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = GalleryDangerRed
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                showDeleteDialog = true
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = SurfaceGray, thickness = 1.dp)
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
    if (showMessageDialog) {
        AlertDialog(
            onDismissRequest = {
                showMessageDialog = false
            },
            containerColor = PaperSurface,
            titleContentColor = InkPrimary,
            textContentColor = InkPrimary,
            shape = RectangleShape,
            title = {
                Text(
                    text = "글귀 남기기",
                    color = InkPrimary,
                    fontSize = 18.sp,
                    fontWeight =
                        FontWeight.SemiBold
                )
            },
            text = {
                Column {
                    Text(
                        text =
                            "기억하고 싶은 말을 적어봐.",
                        color = InkSecondary,
                        fontSize = 14.sp,
                        modifier =
                            Modifier.padding(
                                bottom = 12.dp
                            )
                    )

                    OutlinedTextField(
                        value = messageDraft,
                        onValueChange = { newValue ->
                            if (newValue.length <= 120) {
                                messageDraft = newValue
                            }
                        },
                        label = {
                            Text("글귀")
                        },
                        placeholder = {
                            Text(
                                "오늘의 순간을 남겨봐"
                            )
                        },
                        minLines = 3,
                        maxLines = 5,
                        shape = RectangleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = PaperField,
                            unfocusedContainerColor = PaperField,
                            disabledContainerColor =
                                PaperField.copy(alpha = 0.6f),
                            focusedBorderColor = SunsetGold,
                            unfocusedBorderColor = PaperDivider,
                            disabledBorderColor =
                                PaperDivider.copy(alpha = 0.6f),
                            focusedLabelColor = SunsetGold,
                            unfocusedLabelColor = InkSecondary,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
                            focusedPlaceholderColor = InkSecondary,
                            unfocusedPlaceholderColor = InkSecondary,
                            cursorColor = SunsetGold
                        ),
                        modifier =
                            Modifier.fillMaxWidth()
                    )

                    Text(
                        text =
                            "${messageDraft.length} / 120",
                        color = InkSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    )

                    Text(
                        text =
                            "글귀를 비우고 저장하면 기존 글귀가 삭제돼.",
                        color = InkSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .background(
                                color =
                                    PaperTray.copy(alpha = 0.65f),
                                shape = RectangleShape
                            )
                            .padding(10.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateMessage(
                            messageDraft
                        )

                        showMessageDialog = false
                    }
                ) {
                    Text(
                        text = "저장",
                        color = SunsetGold,
                        fontWeight =
                            FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showMessageDialog = false
                    }
                ) {
                    Text(
                        text = "취소",
                        color = InkSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        )
    }

    if (showCustomColorDialog) {
        postcard?.let { pc ->
            AlertDialog(
                onDismissRequest = {
                    showCustomColorDialog = false
                },
                containerColor = PaperSurface,
                titleContentColor = InkPrimary,
                textContentColor = InkPrimary,
                shape = RectangleShape,
                text = {
                    PostcardCustomColorPicker(
                        selectedColorArgb = pc.backgroundColorArgb,
                        enabled = backgroundColorPickerEnabled,
                        onColorSelected = { colorArgb ->
                            viewModel.updateBackgroundColor(colorArgb)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showCustomColorDialog = false
                        }
                    ) {
                        Text(
                            text = "닫기",
                            color = SunsetGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            )
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = {
                showDeleteDialog = false
            },
            // 148일차: Material 기본(28dp·기본 바탕) 대신 다른 꾸미기 창과 같은 종이색·직각.
            // 위험 강조는 아래 "삭제" 버튼의 GalleryDangerRed가 그대로 맡는다.
            containerColor = PaperSurface,
            titleContentColor = InkPrimary,
            textContentColor = InkPrimary,
            shape = RectangleShape,
            title = {
                Text(
                    text = "이 엽서를 삭제할까?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text =
                        "삭제하면 되돌릴 수 없어."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deletePostcard()
                        showDeleteDialog = false
                    }
                ) {
                    Text(
                        text = "삭제",
                        color = GalleryDangerRed,
                        fontWeight =
                            FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                    }
                ) {
                    Text("취소")
                }
            }
        )
    }

    if (showFutureMailDatePicker) {
        val nowMillis = remember { System.currentTimeMillis() }

        val tomorrowLocalStartOfDay = remember(nowMillis) {
            startOfDayMillis(nowMillis + 24L * 60 * 60 * 1000)
        }

        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis =
                localStartOfDayToMaterialDatePickerUtcMillis(tomorrowLocalStartOfDay),
            selectableDates = remember {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        isSelectableFutureMailDate(
                            selectedDateMillis =
                                materialDatePickerUtcMillisToLocalStartOfDay(utcTimeMillis),
                            nowMillis = nowMillis
                        )
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = {
                showFutureMailDatePicker = false
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedUtcMillis = datePickerState.selectedDateMillis
                        if (selectedUtcMillis != null) {
                            pendingFutureMailDeliverAt =
                                materialDatePickerUtcMillisToLocalStartOfDay(selectedUtcMillis)
                            showFutureMailDatePicker = false
                            showFutureMailConfirmDialog = true
                        }
                    },
                    enabled = datePickerState.selectedDateMillis != null
                ) {
                    Text("다음")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showFutureMailDatePicker = false
                    }
                ) {
                    Text("취소")
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = "이 엽서를 언제 다시 만나고 싶어?",
                        modifier = Modifier.padding(
                            start = 24.dp,
                            end = 12.dp,
                            top = 16.dp
                        )
                    )
                },
                headline = {
                    Text(
                        text = "한 번 보낸 엽서는 도착하는 날까지\n다시 열어볼 수 없어.",
                        color = InkSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(
                            start = 24.dp,
                            end = 12.dp,
                            bottom = 8.dp
                        )
                    )
                }
            )
        }
    }

    if (showFutureMailConfirmDialog) {
        val deliverAt = pendingFutureMailDeliverAt

        if (deliverAt != null) {
            val formattedDate = remember(deliverAt) {
                DateTimeFormatter
                    .ofPattern("yyyy년 M월 d일", Locale.KOREA)
                    .format(Instant.ofEpochMilli(deliverAt).atZone(ZoneId.systemDefault()))
            }

            AlertDialog(
                onDismissRequest = {
                    showFutureMailConfirmDialog = false
                },
                // 148일차: 종이색 바탕·잉크 글자·직각(Material 기본 28dp 대신).
                containerColor = PaperSurface,
                titleContentColor = InkPrimary,
                textContentColor = InkPrimary,
                shape = RectangleShape,
                title = {
                    Text(
                        text = "정말 보낼까?",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "${formattedDate}까지\n이 엽서를 다시 열어볼 수 없어."
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.sendToFuture(deliverAt)
                            showFutureMailConfirmDialog = false
                            pendingFutureMailDeliverAt = null
                        }
                    ) {
                        Text(
                            text = "엽서 보내기",
                            color = SunsetGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showFutureMailConfirmDialog = false
                        }
                    ) {
                        Text("아직 안 보낼래")
                    }
                }
            )
        }
    }

    if (exportState is ExportState.Success) {
        SaveResultAlertDialog(
            title = "저장 완료!",
            titleColor = BrutalBlack,
            body = "1:1 포스트카드 이미지를 휴대폰 갤러리에 저장했어.\n\nPictures/PostcardMemory 앨범에서 확인할 수 있어.",
            onAcknowledge = { viewModel.resetExportState() },
            // 상단 내보내기 버튼 연타가 창을 닫고 새 내보내기로 이어지지 않게 한다.
            dismissOnClickOutside = false
        )
    }

    (exportState as? ExportState.Error)?.let {
            exportError ->

        SaveResultAlertDialog(
            title = "저장하지 못했어",
            titleColor = GalleryDangerRed,
            body = exportError.message,
            onAcknowledge = { viewModel.resetExportState() }
        )
    }

    (
            backgroundUpdateState
                    as? BackgroundUpdateState.Error
            )?.let { backgroundError ->

            SaveResultAlertDialog(
                title = "배경을 저장하지 못했어",
                titleColor = GalleryDangerRed,
                body = backgroundError.message,
                onAcknowledge = { viewModel.resetBackgroundUpdateState() }
            )
        }

    (
            layoutUpdateState
                    as? LayoutUpdateState.Error
            )?.let { layoutError ->

            SaveResultAlertDialog(
                title = "레이아웃을 저장하지 못했어",
                titleColor = GalleryDangerRed,
                body = layoutError.message,
                onAcknowledge = { viewModel.resetLayoutUpdateState() }
            )
        }

        if (postcard != null) {
            // 102일차: 하단 편집 메뉴 바닥에도 엽서 바깥과 같은 종이를 깐다. 무늬 기준점을 화면
            // 종이와 맞춰(이 영역의 위치만큼 옮김) 경계에서 섬유가 끊겨 보이지 않게 한다.
            var editorDockOffsetInRoot by remember { mutableStateOf(Offset.Zero) }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onGloballyPositioned {
                        editorDockOffsetInRoot = it.positionInParent()
                        editorDockHeightPx = it.size.height
                    }
                    .editorPaperBackground(editorPaperTile) { editorDockOffsetInRoot }
                    .navigationBarsPadding()
                    .padding(top = 4.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (customizationPagerState.currentPage == PHOTO_TAB_PAGE_INDEX) {
                        EditorSubcategoryNavBar(
                            options = listOf("레이아웃", "사진 편집"),
                            selectedIndex = photoSubTabIndex,
                            onOptionSelected = { photoSubTabIndex = it },
                            enabled = controlsEnabled
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                    } else if (customizationPagerState.currentPage == BACKGROUND_TAB_PAGE_INDEX) {
                        EditorSubcategoryNavBar(
                            options = listOf("색상", "패턴"),
                            selectedIndex = backgroundSubTabIndex,
                            onOptionSelected = { backgroundSubTabIndex = it },
                            enabled = controlsEnabled
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                    } else if (customizationPagerState.currentPage == STICKER_TAB_PAGE_INDEX) {
                        EditorSubcategoryNavBar(
                            options = listOf("사진", "텍스트", "라벨", "스티커 통"),
                            selectedIndex = stickerSubTabIndex,
                            onOptionSelected = { stickerSubTabIndex = it },
                            enabled = controlsEnabled
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                    } else if (customizationPagerState.currentPage == MASKING_TAPE_TAB_PAGE_INDEX) {
                        EditorSubcategoryNavBar(
                            options = listOf("기본 디자인", "커스텀", "사진"),
                            selectedIndex = maskingTapeCreationTabIndex,
                            onOptionSelected = { maskingTapeCreationTabIndex = it },
                            enabled = controlsEnabled
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                    } else if (customizationPagerState.currentPage == DOODLE_TAB_PAGE_INDEX) {
                        DoodleStationeryTray(
                            selectedTool = doodleTool,
                            inkColorArgb = doodleColorArgb,
                            onToolTapped = { tool ->
                                doodleTool = nextDoodleToolSelection(doodleTool, tool)
                            },
                            enabled = controlsEnabled
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    EditorBottomTabBar(
                        selectedPage = customizationPagerState.currentPage,
                        labels = customizationPageLabels,
                        icons = customizationPageIcons,
                        enabled = controlsEnabled,
                        onTabSelected = { pageIndex ->
                            customizationPagerScope.launch {
                                customizationPagerState
                                    .animateScrollToPage(pageIndex)
                            }
                        }
                    )
                }
            }
        }

        // 101일차: 하단 편집 메뉴를 가리지 않도록 상단 바(125일차부터 높이 56dp) 바로 아래에 띄운다.
        // 알림창 색(종이 배경·잉크 글자·금갈색 버튼)은 테마의 inverse 색이 정한다.
        SnackbarHost(
            hostState = detailSnackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
        )

        SnackbarHost(
            hostState = stickerStashSnackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = with(LocalDensity.current) { editorDockHeightPx.toDp() })
        )

        // 신문지 손은 엽서 밖(화면 아래)에서 올라와야 하므로 엽서 clip 바깥,
        // 화면 전체 위에 그린다. 엽서 콘텐츠가 아니라 저장·export와 무관하다.
        val stamping = sealStampSession.phase as? SealStampPhase.Stamping
        if (stamping != null) {
            SealStampHandOverlay(
                target = postcardPositionInRoot - detailRootPositionInRoot + stamping.aim.center,
                onContact = {
                    val newSeal =
                        sealStampSession.takeContactSeal(
                            baseSealSidePx = baseSealPx
                        )
                    if (newSeal != null && latestPhotoSeals.size < MAX_SEAL_COUNT) {
                        vibrateSealStampContact(context)
                        viewModel.recordSealSnapshotForUndo()
                        viewModel.setPhotoSeals(latestPhotoSeals + newSeal)
                    }
                },
                onFinished = {
                    val stampedId = sealStampSession.finish()
                    if (stampedId != null && latestPhotoSeals.any { it.id == stampedId }) {
                        viewModel.setSelectedSealId(stampedId)
                    }
                }
            )
        }

        // 핀셋 손도 도장 손과 같이 엽서 clip 바깥, 화면 전체 위에 그린다.
        val placingSticker = photoStickerPlaceSession.phase as? PhotoStickerPlacePhase.Placing
        if (placingSticker != null) {
            PhotoStickerTweezerHandOverlay(
                stickerUri = placingSticker.aim.displayedSource,
                isBackgroundRemoved = placingSticker.aim.isBackgroundRemoved,
                cutoutSilhouette = placingSticker.aim.activeCutoutSilhouette,
                stickerCenter =
                    postcardPositionInRoot - detailRootPositionInRoot + placingSticker.aim.center,
                stickerSide = STICKER_BASE_SIZE * placingSticker.aim.scale,
                stickerRotationDegrees = placingSticker.aim.rotationDegrees,
                onContact = {
                    val newSticker =
                        photoStickerPlaceSession.takeContactPlacement(
                            baseStickerSidePx = baseStickerPx
                        )?.toPhotoStickerItem()?.let { placed ->
                            pendingStashedStickerShape?.applyTo(placed) ?: placed
                        }
                    if (newSticker != null) {
                        val aimSilhouette = placingSticker.aim.activeCutoutSilhouette
                        if (newSticker.isBackgroundRemoved && aimSilhouette != null) {
                            viewModel.rememberStickerCutoutSilhouette(
                                newSticker.displayedUri,
                                aimSilhouette
                            )
                        }
                        vibratePhotoStickerContact(context)
                        viewModel.addPlacedPhotoSticker(newSticker)
                    }
                },
                onFinished = {
                    photoStickerPlaceSession.finish()
                }
            )
        }

        val placingText = textStickerPlaceSession.phase as? TextStickerPlacePhase.Placing
        if (placingText != null) {
            TextStickerTweezerHandOverlay(
                aim = placingText.aim,
                textSize = textStickerAimSize,
                textCenter =
                    postcardPositionInRoot - detailRootPositionInRoot + placingText.aim.center,
                onContact = {
                    val newText =
                        textStickerPlaceSession.takeContactText(textStickerAimSize)
                    if (newText != null) {
                        vibratePhotoStickerContact(context)
                        viewModel.recordTextStickerSnapshotForUndo()
                        viewModel.setTextStickers(viewModel.textStickers.value + newText)
                        viewModel.setSelectedTextStickerId(newText.id)
                    }
                },
                onFinished = {
                    textStickerPlaceSession.finish()
                }
            )
        }

        val placingLabel = labelStickerPlaceSession.phase as? LabelStickerPlacePhase.Placing
        if (placingLabel != null) {
            val placingLabelSize = rememberLabelStickerSizePx(placingLabel.aim.draft)
            LabelStickerTweezerHandOverlay(
                label = placingLabel.aim.draft,
                labelSize = placingLabelSize,
                labelCenter =
                    postcardPositionInRoot - detailRootPositionInRoot + placingLabel.aim.center,
                labelRotationDegrees = placingLabel.aim.rotationDegrees,
                onContact = {
                    val newLabel =
                        labelStickerPlaceSession.takeContactLabel(placingLabelSize)
                    if (newLabel != null) {
                        vibratePhotoStickerContact(context)
                        viewModel.recordLabelStickerSnapshotForUndo()
                        viewModel.setLabelStickers(viewModel.labelStickers.value + newLabel)
                        viewModel.setSelectedLabelStickerId(newLabel.id)
                    }
                },
                onFinished = {
                    labelStickerPlaceSession.finish()
                }
            )
        }

        val placingTape = maskingTapePlaceSession.phase as? MaskingTapePlacePhase.Placing
        if (placingTape != null) {
            MaskingTapePressHandOverlay(
                tape = placingTape.aim.draft,
                tapeCenter =
                    postcardPositionInRoot - detailRootPositionInRoot + placingTape.aim.center,
                rotationDegrees = placingTape.aim.rotationDegrees,
                onContact = {
                    val newTape =
                        maskingTapePlaceSession.takeContactTape(
                            maskingTapeSizePx(placingTape.aim.draft, stickerPlaceDensity)
                        )
                    if (newTape != null) {
                        vibratePhotoStickerContact(context)
                        viewModel.addPlacedMaskingTape(newTape)
                    }
                },
                onFinished = {
                    maskingTapePlaceSession.finish()
                }
            )
        }
    }

    val readyShareState = shareState as? ShareState.Ready
    if (readyShareState != null) {
        val shareSheetState = rememberModalBottomSheetState()
        val shareScope = rememberCoroutineScope()
        var isLaunchingShareChooser by remember { mutableStateOf(false) }

        fun dismissShareSheet() {
            shareScope.launch {
                shareSheetState.hide()
                viewModel.resetShareState()
            }
        }

        fun launchShareChooser() {
            if (isLaunchingShareChooser) return

            val file = readyShareState.file

            if (!file.exists() || file.length() == 0L) {
                Toast.makeText(
                    context,
                    "공유 이미지를 준비하지 못했어",
                    Toast.LENGTH_SHORT
                ).show()
                return
            }

            isLaunchingShareChooser = true

            val shareUri =
                runCatching {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                }.getOrNull()

            if (shareUri == null) {
                Toast.makeText(
                    context,
                    "엽서를 공유할 수 없어",
                    Toast.LENGTH_SHORT
                ).show()
                isLaunchingShareChooser = false
                return
            }

            val shareIntent =
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

            runCatching {
                context.startActivity(
                    Intent.createChooser(shareIntent, "엽서 공유하기")
                )
            }.onFailure {
                Toast.makeText(
                    context,
                    "이 이미지를 받을 수 있는 앱이 없어",
                    Toast.LENGTH_SHORT
                ).show()
            }

            isLaunchingShareChooser = false
            dismissShareSheet()
        }

        SharePreviewBottomSheet(
            file = readyShareState.file,
            enabled = !isLaunchingShareChooser,
            sheetState = shareSheetState,
            onDismissed = { viewModel.resetShareState() },
            onShare = { launchShareChooser() }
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
private fun Modifier.editorPaperBackground(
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
