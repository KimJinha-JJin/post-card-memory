package com.postcardmemory.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import com.postcardmemory.utils.DoodlePoint
import com.postcardmemory.utils.DoodleStroke
import com.postcardmemory.utils.DoodleStrokeWidth
import com.postcardmemory.utils.DoodleTool
import com.postcardmemory.utils.PostcardRenderSpec
import java.util.UUID

/**
 * 낙서 캔버스 렌더링과 자유곡선·직선(길게 누르기+수평/수직 스냅)·지우개 제스처를 전담한다.
 * 그리는 동안 포인터 이동마다 바뀌는 진행 중 상태 4개를 이 레이어 안에 가둬, 낙서 중
 * DetailScreen 전체 스코프가 불필요하게 흔들리지 않게 한다.
 *
 * 낙서 탭이 아닐 때는 pointerInput 자체를 붙이지 않아 다른 탭의 스티커·도장 터치를 가로채지 않는다.
 */
@Composable
internal fun DoodleCanvasLayer(
    doodleStrokes: List<DoodleStroke>,
    doodleTool: DoodleTool?,
    doodleColorArgb: Long,
    doodleWidth: DoodleStrokeWidth,
    postcardPreviewSize: IntSize,
    isDoodleInputActive: Boolean,
    onRecordUndo: () -> Unit,
    onUpdateStrokes: (List<DoodleStroke>) -> Unit
) {
    val latestDoodleStrokes by rememberUpdatedState(doodleStrokes)
    val latestDoodleTool by rememberUpdatedState(doodleTool)
    val latestDoodleColorArgb by rememberUpdatedState(doodleColorArgb)
    val latestDoodleWidth by rememberUpdatedState(doodleWidth)
    val latestPostcardPreviewSize by rememberUpdatedState(postcardPreviewSize)
    val latestOnRecordUndo by rememberUpdatedState(onRecordUndo)
    val latestOnUpdateStrokes by rememberUpdatedState(onUpdateStrokes)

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
                                            latestPostcardPreviewSize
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
                                            latestOnRecordUndo()
                                            erasedAnyInThisGesture = true
                                        }
                                        latestOnUpdateStrokes(remaining)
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
                                        latestPostcardPreviewSize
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
                                                    latestPostcardPreviewSize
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
                                                            latestPostcardPreviewSize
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
                                                                latestPostcardPreviewSize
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
                                        latestOnRecordUndo()
                                        latestOnUpdateStrokes(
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
}
