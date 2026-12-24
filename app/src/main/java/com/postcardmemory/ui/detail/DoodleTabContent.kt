package com.postcardmemory.ui.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.postcardmemory.utils.DoodleStroke
import com.postcardmemory.utils.DoodleStrokeWidth
import com.postcardmemory.utils.DoodleTool

/**
 * 낙서 탭 내용: 색·굵기 고르기, 전체 지우기, 실행 취소. 필기구는 하단 작업대에서 집고, 그리는 손조작은
 * 엽서 캔버스에 남아 있다.
 * (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun DoodleTabContent(
    viewModel: DetailViewModel,
    doodleStrokes: List<DoodleStroke>,
    doodleTool: DoodleTool?,
    doodleColorArgb: Long,
    onColorSelected: (Long) -> Unit,
    doodleWidth: DoodleStrokeWidth,
    onWidthSelected: (DoodleStrokeWidth) -> Unit,
    postcardWidthPx: Int,
    enabled: Boolean
) {
    val canUndoDoodle by viewModel.canUndoDoodle.collectAsState()
    val canRedoDoodle by viewModel.canRedoDoodle.collectAsState()

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        DoodlePanel(
            doodleColorArgb = doodleColorArgb,
            onColorSelected = onColorSelected,
            colorSelectionEnabled = doodleTool != DoodleTool.PENCIL,
            pickToolHintVisible = doodleTool == null,
            previewTool = doodleTool,
            postcardWidthPx = postcardWidthPx,
            doodleWidth = doodleWidth,
            onWidthSelected = onWidthSelected,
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
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(0.92f)
        )
    }
}
