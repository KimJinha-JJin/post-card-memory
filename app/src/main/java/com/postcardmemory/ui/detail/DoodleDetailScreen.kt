package com.postcardmemory.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.components.EditorQuietHint
import com.postcardmemory.ui.components.EditorTextAction
import com.postcardmemory.ui.components.EditorUndoRedoButtons
import com.postcardmemory.ui.fandeck.ColorFanDeckButton
import com.postcardmemory.ui.theme.GalleryDangerRed
import com.postcardmemory.ui.theme.GraphiteAccent
import com.postcardmemory.ui.theme.SunsetGold
import com.postcardmemory.utils.DoodlePoint
import com.postcardmemory.utils.DoodleStroke
import com.postcardmemory.utils.DoodleStrokeWidth
import com.postcardmemory.utils.DoodleTool
import com.postcardmemory.utils.PostcardRenderSpec
import com.postcardmemory.utils.doodleStrokeColorFor

/**
 * 낙서는 스티커·마스킹테이프·도장 같은 객체 추가형 기능이 아니라 "펜을 꺼내
 * 캔버스에 바로 그리는" 도구형 기능이다. 도구 선택은 이 패널이 아니라 화면
 * 하단 고정 영역의 낙서 전용 문구류 작업대(DoodleStationeryTray, 152일차)가
 * 맡는다 — 속성 영역을 스크롤해도 작업대는 항상 같은 자리에 남는다. 이 패널은
 * 색상·굵기 같은 속성과 전체 지우기만 다룬다.
 */
@Composable
fun DoodlePanel(
    doodleColorArgb: Long,
    onColorSelected: (Long) -> Unit,
    doodleWidth: DoodleStrokeWidth,
    // 연필은 흑연색 고정이라 견본을 흐리게 막는다. 고른 색 상태는 그대로 두어
    // 다른 도구로 돌아가면 원래 색이 다시 쓰인다.
    colorSelectionEnabled: Boolean = true,
    // 작업대에서 아무 필기구도 집지 않았을 때 한 줄 안내. 색·굵기는 이때도 미리 고를 수 있다.
    pickToolHintVisible: Boolean = false,
    // 굵기 견본을 그릴 필기구(null = 아직 안 집음 → 펜으로 보여 줌)와 화면 속 엽서 폭(px, 0 = 아직 모름).
    previewTool: DoodleTool? = null,
    postcardWidthPx: Int = 0,
    onWidthSelected: (DoodleStrokeWidth) -> Unit,
    strokeCount: Int,
    onClearAll: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy((-4).dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 160일차: 잉크 바 대신 접힌 색 견본집(팬덱). 펜·점선펜·색연필·형광펜이 같은 잉크색 하나를
            // 같이 쓰고(기존 그대로), 연필은 흑연색 고정이라 견본집이 잠긴다. 고를 때마다 기존 경로로 확정한다.
            ColorFanDeckButton(
                colorArgb = doodleColorArgb,
                label = "잉크",
                enabled = enabled && colorSelectionEnabled,
                onColorSelected = onColorSelected
            )
            if (!pickToolHintVisible) Spacer(modifier = Modifier.weight(1f))
            if (pickToolHintVisible) {
                EditorQuietHint(
                    text = "필기구를 하나 집어 봐",
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
            }
            EditorUndoRedoButtons(
                canUndo = canUndo,
                canRedo = canRedo,
                onUndo = onUndo,
                onRedo = onRedo,
                enabled = enabled,
                undoContentDescription = "실행 취소",
                redoContentDescription = "다시 실행"
            )

            Text(
                text = "${strokeCount}개",
                color = GraphiteAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // 153일차 QA 이후 색 선택 줄은 160일차에 위 줄의 색 견본집으로 합쳤다(그 줄 자리를 남기지 않는다).
        val shownInkArgb = doodleColorArgb

        Spacer(modifier = Modifier.height(10.dp))

        // 153일차: 굵기 3단계를 슬라이더 대신 "그어 본 획" 견본 3칸으로 고른다. 견본은 엽서와
        // 같은 렌더러(PostcardRenderSpec.drawDoodleStrokes)로, 지금 집은 필기구·잉크로, 화면 속
        // 엽서에 실제로 그어질 굵기 그대로 그린다. 값(THIN/MEDIUM/THICK)과 저장 형식은 그대로다.
        val density = LocalDensity.current
        val fallbackPostcardWidthPx = with(density) { 280.dp.toPx() }
        val postcardWidth = if (postcardWidthPx > 0) postcardWidthPx.toFloat() else fallbackPostcardWidthPx
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DoodleStrokeWidth.entries.forEach { width ->
                val isWidthSelected = doodleWidth == width
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = doodleWidthDescription(width)
                            selected = isWidthSelected
                        }
                        .clickable(enabled = enabled) { onWidthSelected(width) }
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(DoodleWidthPreviewHeight)
                            .background(DoodleWidthPreviewPaper)
                    ) {
                        val sample = doodleWidthPreviewStroke(
                            tool = previewTool,
                            selectedColorArgb = shownInkArgb,
                            width = width,
                            tileWidthPx = size.width,
                            tileHeightPx = size.height,
                            postcardWidthPx = postcardWidth
                        )
                        drawIntoCanvas { canvas ->
                            PostcardRenderSpec.drawDoodleStrokes(
                                canvas = canvas.nativeCanvas,
                                strokes = listOf(sample),
                                targetSize = postcardWidth
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .size(width = 24.dp, height = 2.dp)
                            .background(
                                color = if (isWidthSelected) SunsetGold else Color.Transparent,
                                shape = RoundedCornerShape(1.dp)
                            )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        EditorTextAction(
            text = "전체 지우기",
            onClick = onClearAll,
            enabled = enabled && strokeCount > 0,
            contentColor = GalleryDangerRed
        )
    }
}

private val DoodleWidthPreviewHeight = 40.dp
private val DoodleWidthPreviewPaper = Color(0xFFEDE5D6)

/** 지우개 견본은 "지워지는 폭"을 보여 주는 옅은 회색 띠로 그린다. */
private const val DOODLE_ERASER_PREVIEW_ARGB: Long = 0xFFC4B9A6L

private fun doodleWidthDescription(width: DoodleStrokeWidth): String =
    when (width) {
        DoodleStrokeWidth.THIN -> "가늘게"
        DoodleStrokeWidth.MEDIUM -> "보통"
        DoodleStrokeWidth.THICK -> "굵게"
    }

/**
 * 굵기 견본 한 칸에 그릴 가로 직선 한 획. 좌표는 엽서 정규화 좌표지만 견본 칸 크기(px)를
 * 화면 속 엽서 폭(px)으로 나눈 범위 안에만 놓아, targetSize = 엽서 폭으로 그리면
 * 칸 안에 엽서와 같은 비율(같은 굵기)로 그려진다. 도구를 안 집었으면 펜으로 보여 준다.
 */
internal fun doodleWidthPreviewStroke(
    tool: DoodleTool?,
    selectedColorArgb: Long,
    width: DoodleStrokeWidth,
    tileWidthPx: Float,
    tileHeightPx: Float,
    postcardWidthPx: Float
): DoodleStroke {
    val shownTool = tool ?: DoodleTool.PEN
    val strokeTool = if (shownTool == DoodleTool.ERASER) DoodleTool.PEN else shownTool
    val color =
        if (shownTool == DoodleTool.ERASER) DOODLE_ERASER_PREVIEW_ARGB
        else doodleStrokeColorFor(shownTool, selectedColorArgb)
    val w = tileWidthPx / postcardWidthPx
    val h = tileHeightPx / postcardWidthPx
    val padX = w * 0.18f
    val pointCount = 24
    // 153일차 QA: 곡선 대신 가로 직선 한 획으로 굵기만 비교한다.
    val points = (0 until pointCount).map { i ->
        val t = i / (pointCount - 1f)
        DoodlePoint(x = padX + (w - 2f * padX) * t, y = h / 2f)
    }
    return DoodleStroke(
        id = "width-preview-${width.name}",
        points = points,
        colorArgb = color,
        width = width,
        tool = strokeTool
    )
}
