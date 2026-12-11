package com.postcardmemory.ui.detail

import com.postcardmemory.ui.theme.InkSecondary
import com.postcardmemory.utils.HandDrawnPatternCodec
import com.postcardmemory.utils.HandDrawnPatternLayerCache
import com.postcardmemory.utils.ResolvedHandDrawnPattern
import androidx.compose.ui.graphics.asImageBitmap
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
    modifier: Modifier = Modifier,
    // 157일차 I: 손그림 무늬. selectedPatternKey는 확정 무늬 저장값 그대로(기본 무늬 이름 또는 HAND:<해시>).
    selectedPatternKey: String = selectedPattern.name,
    handDrawnPatterns: Map<String, ResolvedHandDrawnPattern> = emptyMap(),
    stashedHandDrawnHashes: List<String> = emptyList(),
    handDrawnNotice: HandDrawnPatternNotice? = null,
    onOpenHandDrawnPattern: (() -> Unit)? = null,
    onUseStashedHandDrawn: (String) -> Unit = {},
    onRemoveStashedHandDrawn: (String) -> Unit = {},
    onRetryStashHandDrawn: () -> Unit = {},
    onDismissHandDrawnNotice: () -> Unit = {}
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
            PalettePlusButton(
                contentDescription = "직접 색상 고르기",
                enabled = enabled,
                onClick = onOpenColorDialog
            )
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
            selectedPatternKey = selectedPatternKey,
            backgroundColorArgb = displayColorArgb,
            density = displayDensity,
            postcardPreviewWidthPx = postcardPreviewWidthPx,
            enabled = enabled,
            onSelect = onSelectPattern,
            handDrawnPatterns = handDrawnPatterns,
            stashedHashes = stashedHandDrawnHashes,
            onOpenHandDrawn = onOpenHandDrawnPattern,
            onUseStashed = onUseStashedHandDrawn
        )
        // 157일차 I: 동작 줄은 필요할 때만 나타난다(보관 무늬를 골랐을 때의 "보관함에서 지우기", 안내·다시 보관).
        // 빈 줄을 남기지 않아 평소에는 세기 슬라이더 위치가 그대로다.
        val selectedStashedHash = HandDrawnPatternCodec.hashOf(selectedPatternKey)
            ?.takeIf { it in stashedHandDrawnHashes }
        if (handDrawnNotice != null || selectedStashedHash != null) {
            HandDrawnPatternActionRow(
                notice = handDrawnNotice,
                selectedStashedHash = selectedStashedHash,
                enabled = enabled,
                onRemove = onRemoveStashedHandDrawn,
                onRetryStash = onRetryStashHandDrawn,
                onDismissNotice = onDismissHandDrawnNotice
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        EditorPercentSlider(
            label = "패턴 세기",
            percent = Math.round(displayDensity * 100f),
            minPercent = 70,
            maxPercent = 150,
            // 무늬가 없으면 세기를 바꿔도 보이는 게 없어 비활성. 값은 그대로 남아 다시 무늬를 고르면 이어진다.
            // 손그림 무늬(HAND:)도 확정 무늬라 같은 세기 확정·되돌리기 경로를 쓴다.
            enabled = enabled && selectedPatternKey != PostcardBackgroundPattern.NONE.name,
            onPreviewPercentChanged = onPreviewDensityPercent,
            onPercentConfirmed = onCommitDensityPercent,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

/** 팔레트+ 아이콘 칸(48dp). 배경 탭과 테이프 디자인 창(159일차)이 같이 쓴다. */
@Composable
internal fun PalettePlusButton(
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription }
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
 * - 159일차: 테이프 디자인 창은 [stops]·[label]만 바꿔 같은 바를 쓴다. 기본값은 배경 그대로다.
 */
@Composable
internal fun BackgroundColorGradientBar(
    colorArgb: Long,
    enabled: Boolean,
    onPreview: (Long) -> Unit,
    onCommit: (Long) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    stops: List<Long> = BACKGROUND_GRADIENT_STOPS,
    label: String = "배경 색"
) {
    val latestColor by rememberUpdatedState(colorArgb)
    val latestOnPreview by rememberUpdatedState(onPreview)
    val latestOnCommit by rememberUpdatedState(onCommit)
    val latestOnCancel by rememberUpdatedState(onCancel)
    val brushColors = remember(stops) { stops.map { Color(it.toInt()) } }
    val position = backgroundGradientPositionFor(colorArgb, stops)
    val stopIndex = stops.indexOf(colorArgb)
    val snapPx = with(LocalDensity.current) { BACKGROUND_STOP_SNAP_DP.dp.toPx() }
    var dragColor by remember { mutableStateOf<Long?>(null) }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .padding(horizontal = 2.dp)
            .alpha(if (enabled) 1f else 0.3f)
            .semantics {
                contentDescription = label
                stateDescription = when {
                    stopIndex >= 0 -> "기본색 ${stopIndex + 1}번째"
                    position != null -> "기본색 사이 색"
                    else -> "색 바에 없는 색, 그대로 유지 중"
                }
                progressBarRangeInfo = ProgressBarRangeInfo(position ?: 0f, 0f..1f)
                if (enabled) {
                    setProgress { value ->
                        val p = snapBackgroundPosition(value, 1f, 0f, stops)
                        latestOnCommit(backgroundColorAt(p, stops))
                        true
                    }
                    customActions = listOf(
                        CustomAccessibilityAction("다음 기본색") {
                            latestOnCommit(adjacentBackgroundStop(latestColor, +1, stops)); true
                        },
                        CustomAccessibilityAction("이전 기본색") {
                            latestOnCommit(adjacentBackgroundStop(latestColor, -1, stops)); true
                        }
                    )
                } else {
                    disabled()
                }
            }
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(stops) {
                            val inset = ThumbRadius.toPx()
                            detectTapGestures { offset ->
                                val inner = size.width - 2f * inset
                                val p = snapBackgroundPosition((offset.x - inset) / inner, inner, snapPx, stops)
                                latestOnCommit(backgroundColorAt(p, stops))
                            }
                        }
                        .pointerInput(stops) {
                            val inset = ThumbRadius.toPx()
                            fun colorFor(x: Float): Long {
                                val inner = size.width - 2f * inset
                                return backgroundColorAt(snapBackgroundPosition((x - inset) / inner, inner, snapPx, stops), stops)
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
private fun backgroundColorAt(position: Float, stops: List<Long>): Long {
    val n = stops.size - 1
    val k = Math.round(position * n)
    return if (position == backgroundStopPosition(k, stops)) stops[k] else backgroundGradientColorAt(position, stops)
}

/** 견본 띠 사이의 얇은 구분선 칸 폭. */
private const val SAMPLE_SEPARATOR_DP = 9

/** 견본용 손그림 무늬 층 캐시 개수(보관 20 + 이 엽서에만 쓴 무늬 + 여유). 엽서 미리보기 캐시와 따로 둔다. */
private const val HAND_DRAWN_SAMPLE_CACHE_ENTRIES = 24

/**
 * 157일차 I 견본 띠: [+ 직접 그리기] | 구분선 | 기본 무늬 9종 | 구분선 | (이 엽서에만 쓴 손그림) | 나만의 무늬(최신순).
 * 고른 견본은 6dp 올라오고 2dp 검정 테두리. 고른 견본이 화면 밖이면 그 칸이 보이도록 옮긴다.
 */
@Composable
private fun BackgroundPatternSampleStrip(
    selectedPatternKey: String,
    backgroundColorArgb: Long,
    density: Float,
    postcardPreviewWidthPx: Int,
    enabled: Boolean,
    onSelect: (PostcardBackgroundPattern) -> Unit,
    handDrawnPatterns: Map<String, ResolvedHandDrawnPattern> = emptyMap(),
    stashedHashes: List<String> = emptyList(),
    onOpenHandDrawn: (() -> Unit)? = null,
    onUseStashed: (String) -> Unit = {}
) {
    val scrollState = rememberScrollState()
    val tileWidthPx = with(LocalDensity.current) { BACKGROUND_PATTERN_SAMPLE_WIDTH_DP.dp.toPx() }
    val separatorPx = with(LocalDensity.current) { SAMPLE_SEPARATOR_DP.dp.toPx() }
    val patterns = PostcardBackgroundPattern.entries
    val currentHash = HandDrawnPatternCodec.hashOf(selectedPatternKey)
    // 보관하지 않고 이 엽서에만 쓴 무늬도 고른 견본으로 보여 준다(보관함 칸들 앞).
    val handHashes = listOfNotNull(currentHash?.takeIf { it !in stashedHashes }) + stashedHashes
    val sampleCache = remember { HandDrawnPatternLayerCache(HAND_DRAWN_SAMPLE_CACHE_ENTRIES) }
    val leading = if (onOpenHandDrawn != null) tileWidthPx + separatorPx else 0f
    val selectedStart: Float? =
        if (currentHash != null) {
            handHashes.indexOf(currentHash).takeIf { it >= 0 }
                ?.let { leading + patterns.size * tileWidthPx + separatorPx + it * tileWidthPx }
        } else {
            patterns.indexOfFirst { it.name == selectedPatternKey }.takeIf { it >= 0 }
                ?.let { leading + it * tileWidthPx }
        }
    // 고른 견본이 화면 밖에 있을 때만 보이도록 옮긴다(되돌리기·새 무늬 적용·엽서 다시 열기 포함).
    LaunchedEffect(selectedPatternKey, scrollState.viewportSize, handHashes.size) {
        val viewport = scrollState.viewportSize
        val start = selectedStart ?: return@LaunchedEffect
        if (viewport <= 0) return@LaunchedEffect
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
        if (onOpenHandDrawn != null) {
            PatternSampleTile(
                selected = false,
                enabled = enabled,
                role = Role.Button,
                description = "무늬 직접 그리기",
                onClick = onOpenHandDrawn
            ) {
                drawRect(Color(0xFFFBF7EF))
                val arm = 7.dp.toPx()
                val c = Offset(size.width / 2f, size.height / 2f)
                val ink = Color(0x992E2218)
                drawLine(ink, Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), 1.5.dp.toPx())
                drawLine(ink, Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), 1.5.dp.toPx())
            }
            SampleSeparator()
        }
        patterns.forEach { pattern ->
            val selected = pattern.name == selectedPatternKey ||
                (pattern == PostcardBackgroundPattern.NONE && currentHash == null && patterns.none { it.name == selectedPatternKey })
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
        if (handHashes.isNotEmpty()) SampleSeparator()
        handHashes.forEach { hash ->
            val pattern = handDrawnPatterns[hash]
            val selected = hash == currentHash
            val stashed = hash in stashedHashes
            PatternSampleTile(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                description = if (stashed) "나만의 무늬" else "이 엽서에만 쓴 손그림 무늬",
                onClick = { if (!selected && stashed) onUseStashed(hash) }
            ) {
                drawRect(Color(backgroundColorArgb.toInt()))
                if (pattern != null && postcardPreviewWidthPx > 0) {
                    val scale = postcardPreviewWidthPx / PostcardRenderSpec.LOGICAL_SIZE * BACKGROUND_PATTERN_SAMPLE_SCALE
                    // 견본 전용 캐시(엽서 미리보기 캐시와 분리). 같은 축척·시작점이라 기본 견본과 같은 모습이다.
                    sampleCache.layer(
                        pattern = pattern,
                        backgroundColorArgb = backgroundColorArgb,
                        density = density,
                        widthPx = size.width.toInt(),
                        heightPx = size.height.toInt(),
                        scale = scale,
                        originLogical = SAMPLE_ORIGIN_LOGICAL
                    )?.let { drawImage(it.asImageBitmap()) }
                }
            }
        }
    }
}

@Composable
private fun SampleSeparator() {
    Box(
        modifier = Modifier
            .width(SAMPLE_SEPARATOR_DP.dp)
            .height((BACKGROUND_PATTERN_SAMPLE_HEIGHT_DP + BACKGROUND_PATTERN_SELECTED_LIFT_DP).dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .padding(top = BACKGROUND_PATTERN_SELECTED_LIFT_DP.dp)
                .width(1.dp)
                .height(40.dp)
                .background(Color(0x402E2218))
        )
    }
}

/** 기본 견본과 같은 물성(60×52dp, 6dp 상승, 2dp 검정 테두리)의 손그림·직접 그리기 칸. */
@Composable
private fun PatternSampleTile(
    selected: Boolean,
    enabled: Boolean,
    role: Role,
    description: String,
    onClick: () -> Unit,
    draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit
) {
    val restOffset by animateDpAsState(
        targetValue = if (selected) 0.dp else BACKGROUND_PATTERN_SELECTED_LIFT_DP.dp,
        animationSpec = tween(durationMillis = 160),
        label = "handDrawnSampleLift"
    )
    Box(
        modifier = Modifier
            .width(BACKGROUND_PATTERN_SAMPLE_WIDTH_DP.dp)
            .height((BACKGROUND_PATTERN_SAMPLE_HEIGHT_DP + BACKGROUND_PATTERN_SELECTED_LIFT_DP).dp)
            .selectable(selected = selected, enabled = enabled, role = role, onClick = onClick)
            .semantics { contentDescription = description }
    ) {
        Canvas(
            modifier = Modifier
                .offset(y = restOffset)
                .width(BACKGROUND_PATTERN_SAMPLE_WIDTH_DP.dp)
                .height(BACKGROUND_PATTERN_SAMPLE_HEIGHT_DP.dp)
                .shadow(elevation = if (selected) 2.dp else 1.dp, shape = RectangleShape, clip = false)
                .clipToBounds()
                .then(
                    if (selected) {
                        Modifier.border(BACKGROUND_PATTERN_SELECTED_BORDER_DP.dp, InkPrimary, RectangleShape)
                    } else {
                        Modifier
                    }
                )
        ) {
            draw()
            drawLine(
                color = Color(0x1A2E2218),
                start = Offset(size.width - 0.5f, 0f),
                end = Offset(size.width - 0.5f, size.height),
                strokeWidth = 1f
            )
        }
    }
}

/**
 * 157일차 I: 손그림 무늬 동작 줄. 보관 무늬를 고른 동안 "보관함에서 지우기"(확인창은 화면이 띄운다),
 * 저장·보관 안내와 "다시 보관"을 한 줄에 둔다. 아무것도 없으면 이 줄 자체를 만들지 않는다.
 */
@Composable
private fun HandDrawnPatternActionRow(
    notice: HandDrawnPatternNotice?,
    selectedStashedHash: String?,
    enabled: Boolean,
    onRemove: (String) -> Unit,
    onRetryStash: () -> Unit,
    onDismissNotice: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = notice?.message.orEmpty(),
            fontSize = 12.sp,
            color = InkSecondary,
            modifier = Modifier.weight(1f)
        )
        if (notice?.retryStash != null) {
            HandDrawnTextAction("다시 보관", enabled, InkPrimary, onRetryStash)
        } else if (notice != null) {
            HandDrawnTextAction("닫기", true, InkPrimary, onDismissNotice)
        }
        if (selectedStashedHash != null) {
            HandDrawnTextAction("보관함에서 지우기", enabled, GalleryDangerRed) { onRemove(selectedStashedHash) }
        }
    }
}

@Composable
private fun HandDrawnTextAction(text: String, enabled: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, fontSize = 13.sp, color = if (enabled) color else color.copy(alpha = 0.38f))
    }
}
