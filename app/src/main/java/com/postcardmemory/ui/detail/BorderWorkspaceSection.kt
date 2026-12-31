package com.postcardmemory.ui.detail

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.ui.theme.InkSecondary
import com.postcardmemory.ui.theme.PaperDivider
import com.postcardmemory.ui.theme.PaperField
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.ui.theme.PaperTray
import com.postcardmemory.utils.BorderToneUiKind
import com.postcardmemory.utils.DEFAULT_BORDER_TONE
import com.postcardmemory.utils.PostcardBorderIntensity
import com.postcardmemory.utils.PostcardBorderLayerCache
import com.postcardmemory.utils.PostcardBorderRenderer
import com.postcardmemory.utils.PostcardBorderSpec
import com.postcardmemory.utils.PostcardBorderStyle
import com.postcardmemory.utils.PostcardBorderTone

/** 견본 조각 전용 보더 층 캐시 상한(보더 8종 + 4단계 견본 조각 + 여유). 엽서 미리보기 캐시와 분리. */
private const val BORDER_SAMPLE_CACHE_ENTRIES = 24
private const val BORDER_SAMPLE_CACHE_BYTES = 8 * 1024 * 1024

/** 보더 견본 띠 한 칸 크기(dp). 바탕 무늬 견본과 동일한 종이 띠 문법. */
internal const val BORDER_STYLE_SAMPLE_WIDTH_DP = 62
internal const val BORDER_STYLE_SAMPLE_CANVAS_HEIGHT_DP = 44
internal const val BORDER_STYLE_SAMPLE_LABEL_HEIGHT_DP = 18

/**
 * 178일차 게이트 C 확정 UI: A-2 종이 견본집의 "엽서 테두리" 면과 C안 물성 견본 조각 4단계 선택.
 *
 * - 직각 모서리 문법(`RectangleShape`)과 웜 페이퍼 토큰 유지.
 * - `NONE` 및 `CURRENT_WHITE` 선택 시 강도 조절 영역을 완전히 접어 불필요한 세로 공간을 차지하지 않는다.
 * - 360dp / 390dp 폭 모두에서 4개 세공 견본 조각이 한 줄에 안정적으로 배치된다.
 */
@Composable
internal fun BorderSwatchBookPage(
    displayColorArgb: Long,
    selectedBorderStyle: PostcardBorderStyle,
    selectedBorderTone: String,
    selectedBorderIntensity: PostcardBorderIntensity,
    enabled: Boolean,
    onSelectBorderStyle: (PostcardBorderStyle) -> Unit,
    onSelectBorderTone: (String) -> Unit,
    onSelectBorderIntensity: (PostcardBorderIntensity) -> Unit,
    modifier: Modifier = Modifier
) {
    val sampleCache = remember {
        PostcardBorderLayerCache(
            maxEntries = BORDER_SAMPLE_CACHE_ENTRIES,
            maxBytes = BORDER_SAMPLE_CACHE_BYTES
        )
    }
    DisposableEffect(sampleCache) {
        onDispose { sampleCache.clear() }
    }

    val activeTone = remember(selectedBorderStyle, selectedBorderTone) {
        PostcardBorderSpec.resolveTone(selectedBorderStyle, selectedBorderTone)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // 1) 보더 8종 견본 띠 (없음·현행 + 신규 6종)
        BorderStyleSampleStrip(
            displayColorArgb = displayColorArgb,
            selectedBorderStyle = selectedBorderStyle,
            selectedBorderTone = selectedBorderTone,
            selectedBorderIntensity = selectedBorderIntensity,
            sampleCache = sampleCache,
            enabled = enabled,
            onSelect = onSelectBorderStyle
        )

        // 2) C안 · 물성 견본 조각 (보더 없음·현행 흰선에서는 완전히 접는다)
        if (selectedBorderStyle.supportsIntensity) {
            Spacer(modifier = Modifier.height(8.dp))
            BorderIntensitySwatchRow(
                displayColorArgb = displayColorArgb,
                borderStyle = selectedBorderStyle,
                borderTone = activeTone?.id ?: DEFAULT_BORDER_TONE,
                selectedIntensity = selectedBorderIntensity,
                sampleCache = sampleCache,
                enabled = enabled,
                onSelectIntensity = onSelectBorderIntensity
            )
        }

        // 3) 재료별 전용 배색 트레이 (승인 19종 유지) 또는 무잉크 안내
        if (selectedBorderStyle.tones.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            BorderMaterialToneTray(
                style = selectedBorderStyle,
                selectedToneId = activeTone?.id,
                enabled = enabled,
                onSelectTone = onSelectBorderTone
            )
        } else if (selectedBorderStyle == PostcardBorderStyle.BLIND_DEBOSS) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = selectedBorderStyle.tactileNote,
                color = InkSecondary,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
private fun BorderStyleSampleStrip(
    displayColorArgb: Long,
    selectedBorderStyle: PostcardBorderStyle,
    selectedBorderTone: String,
    selectedBorderIntensity: PostcardBorderIntensity,
    sampleCache: PostcardBorderLayerCache,
    enabled: Boolean,
    onSelect: (PostcardBorderStyle) -> Unit
) {
    val scrollState = rememberScrollState()
    val styles = PostcardBorderStyle.entries
    val tileWidthPx = with(LocalDensity.current) { (BORDER_STYLE_SAMPLE_WIDTH_DP + 4).dp.toPx() }
    val selectedIndex = styles.indexOf(selectedBorderStyle).coerceAtLeast(0)

    LaunchedEffect(selectedBorderStyle, scrollState.viewportSize) {
        val viewport = scrollState.viewportSize
        if (viewport <= 0) return@LaunchedEffect
        val start = selectedIndex * tileWidthPx
        val end = start + tileWidthPx
        val visibleStart = scrollState.value.toFloat()
        val visibleEnd = visibleStart + viewport
        if (start < visibleStart) {
            scrollState.animateScrollTo(start.toInt())
        } else if (end > visibleEnd) {
            scrollState.animateScrollTo((end - viewport).toInt())
        }
    }

    val tileTotalHeight = BORDER_STYLE_SAMPLE_CANVAS_HEIGHT_DP + BORDER_STYLE_SAMPLE_LABEL_HEIGHT_DP
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height((tileTotalHeight + BACKGROUND_PATTERN_SELECTED_LIFT_DP + 2).dp)
            .horizontalScroll(scrollState)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        styles.forEach { style ->
            val selected = style == selectedBorderStyle
            val restOffset by animateDpAsState(
                targetValue = if (selected) 0.dp else BACKGROUND_PATTERN_SELECTED_LIFT_DP.dp,
                animationSpec = tween(durationMillis = 160),
                label = "borderStyleSampleLift"
            )
            val previewTone = if (selected) {
                PostcardBorderSpec.resolveTone(style, selectedBorderTone)?.id ?: DEFAULT_BORDER_TONE
            } else {
                DEFAULT_BORDER_TONE
            }
            val previewIntensity = if (style.supportsIntensity) {
                selectedBorderIntensity
            } else {
                PostcardBorderIntensity.REGULAR
            }

            Box(
                modifier = Modifier
                    .width(BORDER_STYLE_SAMPLE_WIDTH_DP.dp)
                    .height((tileTotalHeight + BACKGROUND_PATTERN_SELECTED_LIFT_DP).dp)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(style) }
                    )
                    .semantics { contentDescription = "보더 ${style.label}" }
            ) {
                Column(
                    modifier = Modifier
                        .offset(y = restOffset)
                        .width(BORDER_STYLE_SAMPLE_WIDTH_DP.dp)
                        .height(tileTotalHeight.dp)
                        .shadow(
                            elevation = if (selected) 2.dp else 1.dp,
                            shape = RectangleShape,
                            clip = false
                        )
                        .background(if (selected) PaperSurface else PaperField, RectangleShape)
                        .border(
                            width = if (selected) BACKGROUND_PATTERN_SELECTED_BORDER_DP.dp else 1.dp,
                            color = if (selected) InkPrimary else PaperDivider,
                            shape = RectangleShape
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(BORDER_STYLE_SAMPLE_CANVAS_HEIGHT_DP.dp)
                            .clipToBounds()
                    ) {
                        drawIntoCanvas { canvas ->
                            PostcardBorderRenderer.drawBorderSampleTile(
                                canvas = canvas.nativeCanvas,
                                widthPx = size.width.toInt(),
                                heightPx = size.height.toInt(),
                                borderStyle = style,
                                borderTone = previewTone,
                                borderIntensity = previewIntensity,
                                backgroundColorArgb = displayColorArgb,
                                cache = sampleCache
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(BORDER_STYLE_SAMPLE_LABEL_HEIGHT_DP.dp)
                            .background(if (selected) InkPrimary else PaperField),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = style.shortLabel,
                            color = if (selected) PaperSurface else InkPrimary,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * C안 · 물성 견본 조각 (4단계 이산 선택).
 * 현재 선택된 보더 종류·배색·배경색을 반영한 실제 모서리 세공 조각 4장을 한 줄로 제시한다.
 */
@Composable
private fun BorderIntensitySwatchRow(
    displayColorArgb: Long,
    borderStyle: PostcardBorderStyle,
    borderTone: String,
    selectedIntensity: PostcardBorderIntensity,
    sampleCache: PostcardBorderLayerCache,
    enabled: Boolean,
    onSelectIntensity: (PostcardBorderIntensity) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "세공 강도",
                color = InkSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${selectedIntensity.stepNumber}단계 · ${selectedIntensity.label}",
                color = InkPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .alpha(if (enabled) 1f else 0.5f),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            PostcardBorderIntensity.entries.forEach { intensity ->
                val selected = intensity == selectedIntensity
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 60.dp)
                        .background(if (selected) PaperSurface else PaperField, RectangleShape)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) InkPrimary else PaperDivider,
                            shape = RectangleShape
                        )
                        .selectable(
                            selected = selected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onSelectIntensity(intensity) }
                        )
                        .semantics {
                            contentDescription = "${borderStyle.label} 세공 강도 ${intensity.label}"
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clipToBounds()
                    ) {
                        drawIntoCanvas { canvas ->
                            PostcardBorderRenderer.drawBorderSampleTile(
                                canvas = canvas.nativeCanvas,
                                widthPx = size.width.toInt(),
                                heightPx = size.height.toInt(),
                                borderStyle = borderStyle,
                                borderTone = borderTone,
                                borderIntensity = intensity,
                                backgroundColorArgb = displayColorArgb,
                                cache = sampleCache
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .background(if (selected) InkPrimary else PaperField),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = intensity.label,
                            color = if (selected) PaperSurface else InkPrimary,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/** 재료별 승인 배색 트레이(19종). 에어메일·활판·들꽃·색연필·리소 각각의 물성 아이콘을 유지한다. */
@Composable
private fun BorderMaterialToneTray(
    style: PostcardBorderStyle,
    selectedToneId: String?,
    enabled: Boolean,
    onSelectTone: (String) -> Unit
) {
    val scrollState = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .selectableGroup()
            .alpha(if (enabled) 1f else 0.5f),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        style.tones.forEach { tone ->
            val selected = tone.id == selectedToneId
            Row(
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .background(if (selected) PaperTray else PaperSurface, RectangleShape)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) InkPrimary else PaperDivider,
                        shape = RectangleShape
                    )
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelectTone(tone.id) }
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .semantics { contentDescription = "${style.label} 배색 ${tone.label}" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ToneMaterialSwatchIcon(kind = style.toneUiKind, tone = tone)
                Text(
                    text = tone.label,
                    color = InkPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ToneMaterialSwatchIcon(
    kind: BorderToneUiKind,
    tone: PostcardBorderTone
) {
    when (kind) {
        BorderToneUiKind.PENCIL_TIPS -> {
            val leadColor = Color((tone.primaryArgb ?: 0xFFB5573EL).toInt())
            Canvas(modifier = Modifier.size(width = 10.dp, height = 16.dp)) {
                val w = size.width
                val h = size.height
                val tip = Path().apply {
                    moveTo(w * 0.5f, 0f)
                    lineTo(w * 0.30f, h * 0.28f)
                    lineTo(w * 0.70f, h * 0.28f)
                    close()
                }
                drawPath(tip, leadColor)
                val wood = Path().apply {
                    moveTo(w * 0.30f, h * 0.28f)
                    lineTo(w * 0.08f, h * 0.58f)
                    lineTo(w * 0.92f, h * 0.58f)
                    lineTo(w * 0.70f, h * 0.28f)
                    close()
                }
                drawPath(wood, Color(0xFFE8D2B0))
                drawRect(
                    color = leadColor,
                    topLeft = Offset(w * 0.08f, h * 0.58f),
                    size = Size(w * 0.84f, h * 0.42f)
                )
            }
        }
        BorderToneUiKind.INK_WELLS -> {
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .border(1.dp, InkPrimary.copy(alpha = 0.25f), RectangleShape)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (tone.primaryArgb == null) {
                        val darkHalf = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(size.width, 0f)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawRect(Color(0xFFE3D3B3))
                        drawPath(darkHalf, Color(0xFF2F2621))
                    } else {
                        drawRect(Color(tone.primaryArgb.toInt()))
                    }
                }
            }
        }
        BorderToneUiKind.RISO_PLATES -> {
            val c1 = Color((tone.primaryArgb ?: 0xFF3C9B8FL).toInt())
            val c2 = Color((tone.secondaryArgb ?: 0xFFD44D44L).toInt())
            val over = Color((tone.overprintArgb ?: 0xFF2D3A3EL).toInt())
            Canvas(modifier = Modifier.size(width = 18.dp, height = 14.dp)) {
                val pSize = size.height * 0.76f
                val dx = size.width - pSize
                val dy = size.height - pSize
                drawRect(c1.copy(alpha = 0.85f), Offset.Zero, Size(pSize, pSize))
                drawRect(c2.copy(alpha = 0.90f), Offset(dx, dy), Size(pSize, pSize))
                if (pSize > dx && pSize > dy) {
                    drawRect(over, Offset(dx, dy), Size(pSize - dx, pSize - dy))
                }
            }
        }
        BorderToneUiKind.AIRMAIL_PAIR,
        BorderToneUiKind.BOTANICAL_DUET -> {
            val c1 = Color((tone.primaryArgb ?: 0xFF4E654BL).toInt())
            val c2 = Color((tone.secondaryArgb ?: 0xFFC98752L).toInt())
            Row(
                modifier = Modifier
                    .size(width = 18.dp, height = 12.dp)
                    .border(1.dp, InkPrimary.copy(alpha = 0.22f), RectangleShape)
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxSize().background(c1))
                Box(modifier = Modifier.weight(1f).fillMaxSize().background(c2))
            }
        }
        BorderToneUiKind.NONE -> Unit
    }
}
