package com.postcardmemory.ui.detail

import com.postcardmemory.ui.theme.InkPrimary
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.components.EditorUndoRedoButtons
import com.postcardmemory.ui.components.PostcardBackgroundPattern
import com.postcardmemory.ui.theme.BrutalBlack
import com.postcardmemory.ui.theme.GalleryDangerRed
import com.postcardmemory.utils.PhotoColorExtractor
import com.postcardmemory.utils.PostcardRenderSpec

/*
 * 156일차 배경 리뉴얼: 색상·패턴 세부 탭과 하단 도크를 없애고 한 화면에 모은 배경 작업 영역.
 * 위에서부터 색 바 + 직접 고르기 / 사진에서 색 가져오기 + 되돌리기 / 사진 색 / 무늬 견본 띠 / 무늬 세기.
 */

private val BarHeight = 12.dp
private val ThumbRadius = 11.dp
private val ChipSlotWidth = 22.dp
private val ChipSize = 16.dp

/** 무늬 견본 한 칸(dp). */
internal const val BACKGROUND_PATTERN_SAMPLE_WIDTH_DP = 60
internal const val BACKGROUND_PATTERN_SAMPLE_HEIGHT_DP = 52

/** 고른 견본이 올라오는 거리(dp). 157일차 실기기 QA: 내려오기보다 올라오는 쪽이 더 잘 보인다. */
internal const val BACKGROUND_PATTERN_SELECTED_LIFT_DP = 6

/** 고른 견본의 직각 잉크 테두리 굵기(dp). 157일차 실기기 QA 요청. */
internal const val BACKGROUND_PATTERN_SELECTED_BORDER_DP = 2

/**
 * 견본은 엽서와 같은 축척의 0.8배로 그린다(엽서 무늬 배율은 그대로). 157일차 실기기 QA: 0.55배는 선이
 * 1px 안팎으로 가늘어져 흐렸고, 1.0배는 땡땡이·잔꽃이 칸에 하나만 남아 0.8배로 정했다.
 */
internal const val BACKGROUND_PATTERN_SAMPLE_SCALE = 0.8f

/** 견본이 보여 줄 무늬 영역의 시작점(논리 좌표). 가장자리 반쪽 무늬를 피하려고 조금 안쪽에서 시작한다. */
private const val SAMPLE_ORIGIN_LOGICAL = 300f

@Composable
internal fun BackgroundWorkspacePanel(
    displayColorArgb: Long,
    confirmedColorArgb: Long,
    selectedPattern: PostcardBackgroundPattern,
    displayDensity: Float,
    postcardPreviewWidthPx: Int,
    photoColorExtractionState: PhotoColorExtractionState,
    canUndo: Boolean,
    canRedo: Boolean,
    enabled: Boolean,
    onPreviewColor: (Long) -> Unit,
    onCommitColor: (Long) -> Unit,
    onCancelPreview: () -> Unit,
    onOpenColorDialog: () -> Unit,
    onExtractPhotoColors: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSelectPattern: (PostcardBackgroundPattern) -> Unit,
    onPreviewDensityPercent: (Int) -> Unit,
    onCommitDensityPercent: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BackgroundColorGradientBar(
                colorArgb = displayColorArgb,
                enabled = enabled,
                onPreview = onPreviewColor,
                onCommit = onCommitColor,
                onCancel = onCancelPreview,
                modifier = Modifier.weight(1f)
            )
            // 칩 자리는 늘 비워 둔다 — 칩이 생기고 사라져도 바 길이와 터치 좌표가 바뀌지 않는다.
            Box(
                modifier = Modifier.width(ChipSlotWidth),
                contentAlignment = Alignment.Center
            ) {
                if (backgroundGradientPositionFor(displayColorArgb) == null) {
                    Box(
                        modifier = Modifier
                            .size(ChipSize)
                            .background(Color(displayColorArgb), RectangleShape)
                            .border(1.dp, BrutalBlack.copy(alpha = 0.45f), RectangleShape)
                            .semantics { contentDescription = "지금 배경색, 색 바에 없는 색" }
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onOpenColorDialog)
                    .semantics { contentDescription = "직접 색상 고르기" }
                    .alpha(if (enabled) 1f else 0.38f),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = BrutalBlack,
                    modifier = Modifier.size(22.dp)
                )
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = BrutalBlack,
                    modifier = Modifier
                        .size(12.dp)
                        .align(Alignment.BottomEnd)
                        .offset(x = (-8).dp, y = (-9).dp)
                )
            }
        }

        val extracting = photoColorExtractionState is PhotoColorExtractionState.Extracting
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(
                        enabled = enabled && !extracting,
                        role = Role.Button,
                        onClick = onExtractPhotoColors
                    ),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = if (extracting) "색 추출 중..." else "사진에서 색 가져오기",
                    color = if (enabled && !extracting) BrutalBlack else BrutalBlack.copy(alpha = 0.4f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            EditorUndoRedoButtons(
                canUndo = canUndo,
                canRedo = canRedo,
                onUndo = onUndo,
                onRedo = onRedo,
                enabled = enabled,
                undoContentDescription = "배경 실행 취소",
                redoContentDescription = "배경 다시 실행"
            )
        }

        when (photoColorExtractionState) {
            is PhotoColorExtractionState.Success ->
                ExtractedColorRow(
                    colors = photoColorExtractionState.colors,
                    confirmedColorArgb = confirmedColorArgb,
                    enabled = enabled,
                    onPick = onCommitColor
                )
            is PhotoColorExtractionState.Error ->
                Text(
                    text = photoColorExtractionState.message,
                    color = GalleryDangerRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
            else -> Unit
        }

        Spacer(modifier = Modifier.height(8.dp))
        BackgroundPatternSampleStrip(
            selectedPattern = selectedPattern,
            backgroundColorArgb = displayColorArgb,
            density = displayDensity,
            postcardPreviewWidthPx = postcardPreviewWidthPx,
            enabled = enabled,
            onSelect = onSelectPattern
        )
        Spacer(modifier = Modifier.height(8.dp))
        EditorPercentSlider(
            label = "패턴 세기",
            percent = Math.round(displayDensity * 100f),
            minPercent = 70,
            maxPercent = 150,
            // 무늬가 없으면 세기를 바꿔도 보이는 게 없어 비활성. 값은 그대로 남아 다시 무늬를 고르면 이어진다.
            enabled = enabled && selectedPattern != PostcardBackgroundPattern.NONE,
            onPreviewPercentChanged = onPreviewDensityPercent,
            onPercentConfirmed = onCommitDensityPercent,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ExtractedColorRow(
    colors: List<PhotoColorExtractor.ExtractedColor>,
    confirmedColorArgb: Long,
    enabled: Boolean,
    onPick: (Long) -> Unit
) {
    Row(modifier = Modifier.selectableGroup()) {
        colors.forEachIndexed { index, extracted ->
            val selected = extracted.colorArgb == confirmedColorArgb
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onPick(extracted.colorArgb) }
                    )
                    .semantics { contentDescription = "사진 색 ${index + 1}" },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(Color(extracted.colorArgb), RectangleShape)
                        .border(1.dp, BrutalBlack.copy(alpha = 0.35f), RectangleShape)
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp)
                            .width(28.dp)
                            .height(2.dp)
                            .background(BrutalBlack)
                    )
                }
            }
        }
    }
}

/**
 * 색 바. 외형·보간은 [DoodleInkGradientBar]와 같고(낙서 바 코드는 건드리지 않음) 배경 전용 규칙을 더했다.
 * - 끄는 동안 [onPreview]만 부르고, 손을 떼면 [onCommit] 한 번, 취소되면 [onCancel](시작 색 그대로).
 * - 정지점 ±[BACKGROUND_STOP_SNAP_DP] 안에서는 기존 12색 정확값으로 붙는다. 눈금은 그리지 않는다.
 * - 바 위에 정확히 없는 색(직접 고른 색·사진 색)이면 손잡이를 숨긴다. 값은 바꾸지 않는다.
 */
@Composable
internal fun BackgroundColorGradientBar(
    colorArgb: Long,
    enabled: Boolean,
    onPreview: (Long) -> Unit,
    onCommit: (Long) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestColor by rememberUpdatedState(colorArgb)
    val latestOnPreview by rememberUpdatedState(onPreview)
    val latestOnCommit by rememberUpdatedState(onCommit)
    val latestOnCancel by rememberUpdatedState(onCancel)
    val brushColors = remember { BACKGROUND_GRADIENT_STOPS.map { Color(it.toInt()) } }
    val position = backgroundGradientPositionFor(colorArgb)
    val stopIndex = BACKGROUND_GRADIENT_STOPS.indexOf(colorArgb)
    val snapPx = with(LocalDensity.current) { BACKGROUND_STOP_SNAP_DP.dp.toPx() }
    var dragColor by remember { mutableStateOf<Long?>(null) }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .padding(horizontal = 2.dp)
            .alpha(if (enabled) 1f else 0.3f)
            .semantics {
                contentDescription = "배경 색"
                stateDescription = when {
                    stopIndex >= 0 -> "기본색 ${stopIndex + 1}번째"
                    position != null -> "기본색 사이 색"
                    else -> "색 바에 없는 색, 그대로 유지 중"
                }
                progressBarRangeInfo = ProgressBarRangeInfo(position ?: 0f, 0f..1f)
                if (enabled) {
                    setProgress { value ->
                        val p = snapBackgroundPosition(value, 1f, 0f)
                        latestOnCommit(backgroundColorAt(p))
                        true
                    }
                    customActions = listOf(
                        CustomAccessibilityAction("다음 기본색") {
                            latestOnCommit(adjacentBackgroundStop(latestColor, +1)); true
                        },
                        CustomAccessibilityAction("이전 기본색") {
                            latestOnCommit(adjacentBackgroundStop(latestColor, -1)); true
                        }
                    )
                } else {
                    disabled()
                }
            }
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(Unit) {
                            val inset = ThumbRadius.toPx()
                            detectTapGestures { offset ->
                                val inner = size.width - 2f * inset
                                val p = snapBackgroundPosition((offset.x - inset) / inner, inner, snapPx)
                                latestOnCommit(backgroundColorAt(p))
                            }
                        }
                        .pointerInput(Unit) {
                            val inset = ThumbRadius.toPx()
                            fun colorFor(x: Float): Long {
                                val inner = size.width - 2f * inset
                                return backgroundColorAt(snapBackgroundPosition((x - inset) / inner, inner, snapPx))
                            }
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    val c = colorFor(offset.x)
                                    dragColor = c
                                    latestOnPreview(c)
                                },
                                onDragEnd = {
                                    val c = dragColor
                                    dragColor = null
                                    if (c != null) latestOnCommit(c)
                                },
                                onDragCancel = {
                                    dragColor = null
                                    latestOnCancel()
                                }
                            ) { change, _ ->
                                change.consume()
                                val c = colorFor(change.position.x)
                                dragColor = c
                                latestOnPreview(c)
                            }
                        }
                } else {
                    Modifier
                }
            )
    ) {
        val inset = ThumbRadius.toPx()
        val barH = BarHeight.toPx()
        val top = (size.height - barH) / 2f
        val barWidth = size.width - 2f * inset
        drawRoundRect(
            brush = Brush.horizontalGradient(brushColors, startX = inset, endX = inset + barWidth),
            topLeft = Offset(inset, top),
            size = Size(barWidth, barH),
            cornerRadius = CornerRadius(barH / 2f)
        )
        drawRoundRect(
            color = Color(0x33473A28),
            topLeft = Offset(inset, top),
            size = Size(barWidth, barH),
            cornerRadius = CornerRadius(barH / 2f),
            style = Stroke(width = 1.dp.toPx())
        )
        if (position != null) {
            val center = Offset(inset + barWidth * position, size.height / 2f)
            val r = ThumbRadius.toPx()
            drawCircle(Color(0x33473A28), radius = r + 1.dp.toPx(), center = center + Offset(0f, 1.dp.toPx()))
            drawCircle(Color(0xFFFBF7EF), radius = r, center = center)
            drawCircle(Color(colorArgb.toInt()), radius = r - 3.dp.toPx(), center = center)
            drawCircle(Color(0x55473A28), radius = r - 3.dp.toPx(), center = center, style = Stroke(width = 1.dp.toPx()))
        }
    }
}

/** 정지점 위치는 정지점 값 그대로, 그 밖은 보간. */
private fun backgroundColorAt(position: Float): Long {
    val n = BACKGROUND_GRADIENT_STOPS.size - 1
    val k = Math.round(position * n)
    return if (position == backgroundStopPosition(k)) BACKGROUND_GRADIENT_STOPS[k] else backgroundGradientColorAt(position)
}

/**
 * 무늬 견본 띠(P3). 실제 엽서 무늬 렌더러([PostcardRenderSpec.drawBackgroundPattern])로 지금 배경색 위에
 * 그린다. 고른 칸은 [BACKGROUND_PATTERN_SELECTED_LIFT_DP]만큼 올라오고 잉크 테두리를 두르며, 그만큼 위 자리를 미리 비워 둔다.
 */
@Composable
private fun BackgroundPatternSampleStrip(
    selectedPattern: PostcardBackgroundPattern,
    backgroundColorArgb: Long,
    density: Float,
    postcardPreviewWidthPx: Int,
    enabled: Boolean,
    onSelect: (PostcardBackgroundPattern) -> Unit
) {
    val scrollState = rememberScrollState()
    val tileWidthPx = with(LocalDensity.current) { BACKGROUND_PATTERN_SAMPLE_WIDTH_DP.dp.toPx() }
    val patterns = PostcardBackgroundPattern.entries
    // 고른 견본이 화면 밖에 있을 때만 보이도록 옮긴다(되돌리기로 바뀐 경우 포함). 이미 보이면 위치를 건드리지 않는다.
    LaunchedEffect(selectedPattern, scrollState.viewportSize) {
        val viewport = scrollState.viewportSize
        if (viewport <= 0) return@LaunchedEffect
        val start = patterns.indexOf(selectedPattern) * tileWidthPx
        val end = start + tileWidthPx
        val visibleStart = scrollState.value.toFloat()
        val visibleEnd = visibleStart + viewport
        if (start < visibleStart) {
            scrollState.animateScrollTo(start.toInt())
        } else if (end > visibleEnd) {
            scrollState.animateScrollTo((end - viewport).toInt())
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height((BACKGROUND_PATTERN_SAMPLE_HEIGHT_DP + BACKGROUND_PATTERN_SELECTED_LIFT_DP + 2).dp)
            .horizontalScroll(scrollState)
            .selectableGroup(),
        horizontalArrangement = Arrangement.Start
    ) {
        patterns.forEach { pattern ->
            val selected = pattern == selectedPattern
            // 쉬는 칸은 아래에 놓이고, 고른 칸만 비워 둔 위 자리로 올라온다.
            val restOffset by animateDpAsState(
                targetValue = if (selected) 0.dp else BACKGROUND_PATTERN_SELECTED_LIFT_DP.dp,
                animationSpec = tween(durationMillis = 160),
                label = "patternSampleLift"
            )
            Box(
                modifier = Modifier
                    .width(BACKGROUND_PATTERN_SAMPLE_WIDTH_DP.dp)
                    .height((BACKGROUND_PATTERN_SAMPLE_HEIGHT_DP + BACKGROUND_PATTERN_SELECTED_LIFT_DP).dp)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(pattern) }
                    )
                    .semantics { contentDescription = pattern.label }
            ) {
                Canvas(
                    modifier = Modifier
                        .offset(y = restOffset)
                        .width(BACKGROUND_PATTERN_SAMPLE_WIDTH_DP.dp)
                        .height(BACKGROUND_PATTERN_SAMPLE_HEIGHT_DP.dp)
                        .shadow(
                            elevation = if (selected) 2.dp else 1.dp,
                            shape = RectangleShape,
                            clip = false
                        )
                        .clipToBounds()
                        .then(
                            if (selected) {
                                Modifier.border(BACKGROUND_PATTERN_SELECTED_BORDER_DP.dp, InkPrimary, RectangleShape)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    drawRect(Color(backgroundColorArgb.toInt()))
                    if (postcardPreviewWidthPx > 0) {
                        val scale = postcardPreviewWidthPx / PostcardRenderSpec.LOGICAL_SIZE * BACKGROUND_PATTERN_SAMPLE_SCALE
                        drawIntoCanvas { canvas ->
                            val native = canvas.nativeCanvas
                            native.save()
                            native.scale(scale, scale)
                            native.translate(-SAMPLE_ORIGIN_LOGICAL, -SAMPLE_ORIGIN_LOGICAL)
                            PostcardRenderSpec.drawBackgroundPattern(
                                canvas = native,
                                backgroundPattern = pattern.name,
                                backgroundColorArgb = backgroundColorArgb,
                                patternDensity = density
                            )
                            native.restore()
                        }
                    }
                    // 견본 사이 경계(띠가 이어진 종이처럼 보이게 오른쪽에 아주 옅은 선).
                    drawLine(
                        color = Color(0x1A2E2218),
                        start = Offset(size.width - 0.5f, 0f),
                        end = Offset(size.width - 0.5f, size.height),
                        strokeWidth = 1f
                    )
                }
            }
        }
    }
}
