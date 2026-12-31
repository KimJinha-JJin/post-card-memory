package com.postcardmemory.ui.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.postcardmemory.data.Postcard
import com.postcardmemory.ui.components.PostcardBackgroundPattern
import com.postcardmemory.utils.ResolvedHandDrawnPattern

/**
 * 배경 탭 내용: 색·무늬·무늬 세기를 고르고 되돌린다. 끄는 동안의 임시 값과 확정 값을 구분해 ViewModel에
 * 전하며, 손그림 창과 보관함에서 빼기 확인 창은 여는 요청만 보낸다.
 * (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun BackgroundTabContent(
    viewModel: DetailViewModel,
    postcard: Postcard,
    backgroundPreview: BackgroundPreview?,
    handDrawnPatterns: Map<String, ResolvedHandDrawnPattern>,
    postcardPreviewWidthPx: Int,
    enabled: Boolean,
    colorPickerEnabled: Boolean,
    onOpenHandDrawnPattern: () -> Unit,
    onAskRemoveStashedPattern: (hash: String) -> Unit
) {
    val photoColorExtractionState by viewModel.photoColorExtractionState.collectAsState()
    val canUndoBackground by viewModel.canUndoBackground.collectAsState()
    val canRedoBackground by viewModel.canRedoBackground.collectAsState()
    val handDrawnStash by viewModel.handDrawnStash.collectAsState()
    val handDrawnNotice by viewModel.handDrawnNotice.collectAsState()

    val selectedPattern =
        remember(postcard.backgroundPattern) {
            PostcardBackgroundPattern.entries
                .firstOrNull { pattern ->
                    pattern.name ==
                            postcard.backgroundPattern
                }
                ?: PostcardBackgroundPattern.NONE
        }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment =
            Alignment.CenterHorizontally
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth(0.92f)
        ) {
            BackgroundWorkspacePanel(
                displayColorArgb =
                    backgroundPreview?.colorArgb ?: postcard.backgroundColorArgb,
                confirmedColorArgb = postcard.backgroundColorArgb,
                selectedPattern = selectedPattern,
                displayDensity =
                    backgroundPreview?.density ?: postcard.backgroundPatternDensity,
                postcardPreviewWidthPx = postcardPreviewWidthPx,
                photoColorExtractionState = photoColorExtractionState,
                canUndo = canUndoBackground,
                canRedo = canRedoBackground,
                enabled = enabled,
                // 160일차: 견본을 연달아 눌러 비교할 때 자기 저장 상태로 견본집이 잠기지 않게(57일차 같은 이유).
                colorPickerEnabled = colorPickerEnabled,
                onPreviewColor = viewModel::previewBackgroundColor,
                onCommitColor = viewModel::commitBackgroundColor,
                onCancelPreview = viewModel::cancelBackgroundPreview,
                onExtractPhotoColors = viewModel::extractBackgroundColorsFromPhoto,
                onUndo = viewModel::undoBackgroundChange,
                onRedo = viewModel::redoBackgroundChange,
                onSelectPattern = { pattern ->
                    viewModel.updateBackgroundPattern(pattern.name)
                },
                onPreviewDensityPercent = { percent ->
                    viewModel.previewBackgroundPatternDensity(percent / 100f)
                },
                onCommitDensityPercent = { percent ->
                    viewModel.commitBackgroundPatternDensity(percent / 100f)
                },
                modifier = Modifier.fillMaxWidth(),
                selectedPatternKey = postcard.backgroundPattern,
                handDrawnPatterns = handDrawnPatterns,
                stashedHandDrawnHashes = handDrawnStash.newestFirst.map { it.hash },
                handDrawnNotice = handDrawnNotice,
                onOpenHandDrawnPattern = onOpenHandDrawnPattern,
                onUseStashedHandDrawn = viewModel::useStashedHandDrawnPattern,
                onRemoveStashedHandDrawn = onAskRemoveStashedPattern,
                onRetryStashHandDrawn = viewModel::retryStashHandDrawnPattern,
                onDismissHandDrawnNotice = viewModel::dismissHandDrawnNotice,
                selectedBorderStyleKey = postcard.borderStyle,
                selectedBorderToneKey = postcard.borderTone,
                selectedBorderIntensityKey = postcard.borderIntensity,
                onSelectBorderStyle = { style -> viewModel.updateBorderStyle(style.name) },
                onSelectBorderTone = viewModel::updateBorderTone,
                onSelectBorderIntensity = { intensity -> viewModel.updateBorderIntensity(intensity.name) }
            )
        }
    }
}
