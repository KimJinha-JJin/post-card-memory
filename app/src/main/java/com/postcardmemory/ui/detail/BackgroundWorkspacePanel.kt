package com.postcardmemory.ui.detail

import com.postcardmemory.ui.fandeck.ColorFanDeckButton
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.components.EditorUndoRedoButtons
import com.postcardmemory.ui.components.PostcardBackgroundPattern
import com.postcardmemory.ui.theme.BrutalBlack
import com.postcardmemory.ui.theme.GalleryDangerRed
import com.postcardmemory.ui.theme.PaperDivider
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.ui.theme.PaperTray
import com.postcardmemory.utils.DEFAULT_BORDER_INTENSITY
import com.postcardmemory.utils.DEFAULT_BORDER_STYLE
import com.postcardmemory.utils.DEFAULT_BORDER_TONE
import com.postcardmemory.utils.PhotoColorExtractor
import com.postcardmemory.utils.PostcardBorderIntensity
import com.postcardmemory.utils.PostcardBorderSpec
import com.postcardmemory.utils.PostcardBorderStyle
import com.postcardmemory.utils.PostcardRenderSpec

/*
 * 156일차 배경 리뉴얼: 색상·패턴 세부 탭과 하단 도크를 없애고 한 화면에 모은 배경 작업 영역.
 * 위에서부터 색 바 + 직접 고르기 / 사진에서 색 가져오기 + 되돌리기 / 사진 색 / 무늬 견본 띠 / 무늬 세기.
 */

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

/** A-2 종이 견본집의 두 인덱스 면. 상위 탭을 늘리지 않고 배경 작업 공간 안에서 무늬와 테두리를 넘긴다. */
internal enum class BackgroundSwatchBookPage {
    PATTERN,
    BORDER
}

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
    onExtractPhotoColors: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSelectPattern: (PostcardBackgroundPattern) -> Unit,
    onPreviewDensityPercent: (Int) -> Unit,
    onCommitDensityPercent: (Int) -> Unit,
    modifier: Modifier = Modifier,
    colorPickerEnabled: Boolean = enabled,
    // 157일차 I: 손그림 무늬. selectedPatternKey는 확정 무늬 저장값 그대로(기본 무늬 이름 또는 HAND:<해시>).
    selectedPatternKey: String = selectedPattern.name,
    handDrawnPatterns: Map<String, ResolvedHandDrawnPattern> = emptyMap(),
    stashedHandDrawnHashes: List<String> = emptyList(),
    handDrawnNotice: HandDrawnPatternNotice? = null,
    onOpenHandDrawnPattern: (() -> Unit)? = null,
    onUseStashedHandDrawn: (String) -> Unit = {},
    onRemoveStashedHandDrawn: (String) -> Unit = {},
    onRetryStashHandDrawn: () -> Unit = {},
    onDismissHandDrawnNotice: () -> Unit = {},
    // 178일차: A-2 종이 견본집(바탕 무늬 | 엽서 테두리) + C안 4단계 물성 견본 조각.
    selectedBorderStyleKey: String = DEFAULT_BORDER_STYLE,
    selectedBorderToneKey: String = DEFAULT_BORDER_TONE,
    selectedBorderIntensityKey: String = DEFAULT_BORDER_INTENSITY,
    onSelectBorderStyle: (PostcardBorderStyle) -> Unit = {},
    onSelectBorderTone: (String) -> Unit = {},
    onSelectBorderIntensity: (PostcardBorderIntensity) -> Unit = {},
    initialSwatchBookPage: BackgroundSwatchBookPage = BackgroundSwatchBookPage.PATTERN
) {
    var activeBookPage by rememberSaveable { mutableStateOf(initialSwatchBookPage) }
    val resolvedBorderStyle = remember(selectedBorderStyleKey) {
        PostcardBorderSpec.resolveStyle(selectedBorderStyleKey)
    }
    val resolvedBorderIntensity = remember(selectedBorderIntensityKey) {
        PostcardBorderSpec.resolveIntensity(selectedBorderIntensityKey)
    }
    val patternShortSummary = remember(selectedPatternKey, selectedPattern) {
        if (HandDrawnPatternCodec.isReference(selectedPatternKey)) "손그림" else selectedPattern.label
    }
    Column(modifier = modifier.fillMaxWidth()) {
        val extracting = photoColorExtractionState is PhotoColorExtractionState.Extracting
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 160일차: 색 바·직접 고르기 자리를 접힌 색 견본집(팬덱) 하나로 바꿨다. 견본을 누를 때마다
            // 기존과 같은 확정 경로(commitBackgroundColor = 저장 + 되돌리기 한 칸), 자유색 창 조절 중에는
            // 저장하지 않는 미리보기 경로만 쓴다.
            ColorFanDeckButton(
                colorArgb = displayColorArgb,
                label = "배경색",
                enabled = colorPickerEnabled,
                onColorSelected = onCommitColor,
                onFreePreview = onPreviewColor,
                onFreePreviewEnd = onCancelPreview
            )
            Spacer(modifier = Modifier.width(8.dp))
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

        Spacer(modifier = Modifier.height(6.dp))
        // 178일차 A-2 종이 견본집: 배경 탭 안에서 "바탕 무늬"와 "엽서 테두리"를 색인 탭으로 전환한다.
        SwatchBookIndexTabs(
            activePage = activeBookPage,
            patternSummary = patternShortSummary,
            borderSummary = resolvedBorderStyle.shortLabel,
            onSelectPage = { activeBookPage = it }
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PaperSurface, RectangleShape)
                .border(1.dp, InkPrimary.copy(alpha = 0.35f), RectangleShape)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            if (activeBookPage == BackgroundSwatchBookPage.PATTERN) {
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
                    label = "무늬 세기",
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
            } else {
                BorderSwatchBookPage(
                    displayColorArgb = displayColorArgb,
                    selectedBorderStyle = resolvedBorderStyle,
                    selectedBorderTone = selectedBorderToneKey,
                    selectedBorderIntensity = resolvedBorderIntensity,
                    enabled = colorPickerEnabled,
                    onSelectBorderStyle = onSelectBorderStyle,
                    onSelectBorderTone = onSelectBorderTone,
                    onSelectBorderIntensity = onSelectBorderIntensity
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun SwatchBookIndexTabs(
    activePage: BackgroundSwatchBookPage,
    patternSummary: String,
    borderSummary: String,
    onSelectPage: (BackgroundSwatchBookPage) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SwatchBookIndexTab(
            title = "바탕 무늬",
            summary = patternSummary,
            selected = activePage == BackgroundSwatchBookPage.PATTERN,
            onClick = { onSelectPage(BackgroundSwatchBookPage.PATTERN) },
            modifier = Modifier.weight(1f)
        )
        SwatchBookIndexTab(
            title = "엽서 테두리",
            summary = borderSummary,
            selected = activePage == BackgroundSwatchBookPage.BORDER,
            onClick = { onSelectPage(BackgroundSwatchBookPage.BORDER) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SwatchBookIndexTab(
    title: String,
    summary: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .background(if (selected) PaperSurface else PaperTray, RectangleShape)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) InkPrimary else PaperDivider,
                shape = RectangleShape
            )
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics { contentDescription = "$title, 현재 $summary" },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = if (selected) InkPrimary else InkSecondary,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1
        )
        Text(
            text = summary,
            color = if (selected) InkPrimary else InkSecondary.copy(alpha = 0.85f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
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
 * 157일차 I: 손그림 무늬 동작 줄. 보관 무늬를 고른 동안 "보관함에서 빼기"(확인창은 화면이 띄운다),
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
            HandDrawnTextAction("보관함에서 빼기", enabled, GalleryDangerRed) { onRemove(selectedStashedHash) }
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
