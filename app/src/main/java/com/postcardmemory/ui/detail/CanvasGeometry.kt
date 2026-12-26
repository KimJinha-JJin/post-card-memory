package com.postcardmemory.ui.detail

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.postcardmemory.utils.DoodlePoint
import com.postcardmemory.utils.DoodleStroke
import com.postcardmemory.utils.DoodleStrokeWidth
import com.postcardmemory.utils.PostcardRenderSpec
import com.postcardmemory.utils.renderWidth
import com.postcardmemory.utils.sanitizedDoodlePoint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal enum class StickerEditMode {
    Move,
    Scale,
    Rotate
}

internal data class PhotoStickerScaleHandleAnchor(
    val startScale: Float,
    val startCenter: Offset,
    val startTouch: Offset,
    val startDistance: Float
)

/**
 * 사진 스티커 크기 조절 핸들(비회전 외곽 Box의 우하단 자식)의 드래그 시작 기준점을
 * 캔버스 좌표계로 계산한다. 회전·반전은 형제 이미지의 graphicsLayer에만 걸리므로
 * 핸들과 스티커 외곽 Box는 항상 비회전 캔버스 축을 공유한다.
 */
internal fun beginPhotoStickerScaleHandleGesture(
    stickerOffset: Offset?,
    stickerScale: Float,
    baseStickerPx: Float,
    postcardSize: IntSize,
    handleTouchPx: Float,
    startTouchInHandle: Offset
): PhotoStickerScaleHandleAnchor? {
    if (postcardSize == IntSize.Zero || baseStickerPx <= 0f) {
        return null
    }
    val startSidePx = baseStickerPx * stickerScale
    val startSize =
        IntSize(
            startSidePx.roundToInt(),
            startSidePx.roundToInt()
        )
    val startOffset =
        stickerOffset
            ?: centeredStickerOffset(
                postcardSize = postcardSize,
                stickerSize = startSize
            )
    val startCenter =
        startOffset +
            Offset(
                x = startSidePx / 2f,
                y = startSidePx / 2f
            )
    val handleTopLeft =
        Offset(
            x = (startSidePx - handleTouchPx).coerceAtLeast(0f),
            y = (startSidePx - handleTouchPx).coerceAtLeast(0f)
        )
    val startTouch =
        startOffset +
            handleTopLeft +
            startTouchInHandle
    val startDistance =
        (startTouch - startCenter)
            .getDistance()
            .coerceAtLeast(1f)
    return PhotoStickerScaleHandleAnchor(
        startScale = stickerScale,
        startCenter = startCenter,
        startTouch = startTouch,
        startDistance = startDistance
    )
}

internal fun computePhotoStickerScaleHandleDrag(
    anchor: PhotoStickerScaleHandleAnchor,
    accumulatedDrag: Offset,
    baseStickerPx: Float
): Pair<Float, Offset> {
    val currentTouch = anchor.startTouch + accumulatedDrag
    val currentDistance =
        (currentTouch - anchor.startCenter)
            .getDistance()
            .coerceAtLeast(1f)
    val newScale =
        (anchor.startScale * currentDistance / anchor.startDistance)
            .coerceIn(0.5f, 2.5f)
    val newSidePx = baseStickerPx * newScale
    val newOffset =
        anchor.startCenter -
            Offset(
                x = newSidePx / 2f,
                y = newSidePx / 2f
            )
    return newScale to newOffset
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

internal fun localStickerDeltaToParent(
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
internal val SEAL_MIN_VISIBLE_EDGE = 24.dp
private const val SEAL_MIN_VISIBLE_FRACTION = 0.30f

/**
 * 스티커·도장의 기준(scale=1) 렌더 크기. 실제 렌더 크기는 항상
 * `기준 크기 * item.scale`이라 stickerSizes/sealSizes 측정값이 아직 없을 때도
 * (예: 방금 추가해 첫 컴포지션이 안 끝난 경우) 이 상수와 scale만으로 미리보기와
 * 동일한 크기를 다시 계산할 수 있다 — Export가 이 값으로 fallback한다.
 */
internal val STICKER_BASE_SIZE = 120.dp
internal val SEAL_BASE_SIZE = 90.dp
internal const val SEAL_MARK_REVEAL_MS = 60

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
internal val SEAL_MIN_HIT_TARGET_SIZE = 56.dp

/** 선택된 도장에 한해 확보하는 최소 멀티터치(핀치·회전) 영역. 작은 도장도 두 손가락을 올릴 여유를 준다. */
internal val SEAL_SELECTED_MIN_GESTURE_SIZE = 120.dp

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
internal const val MIN_DOODLE_POINT_SPACING_PX = 3f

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

internal fun isPositionInsideTapedFilmPhotoBounds(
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
