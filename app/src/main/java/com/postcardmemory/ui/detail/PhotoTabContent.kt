package com.postcardmemory.ui.detail

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.postcardmemory.data.Postcard
import com.postcardmemory.ui.components.EditorUndoRedoButtons
import com.postcardmemory.ui.components.PostcardLayoutStyle
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.utils.HandDrawnPatternCodec
import com.postcardmemory.utils.ResolvedHandDrawnPattern
import kotlin.math.roundToInt

/** 크기·블러를 한 번 끄는 동안 실행 취소 기록을 이미 남겼는지. 탭을 오가도 화면이 살아 있는 동안 유지된다. */
internal class PhotoScaleDragSnapshots {
    var stampTaken by mutableStateOf(false)
    var polaroidTaken by mutableStateOf(false)
    var edgeBlurTaken by mutableStateOf(false)
}

/**
 * 사진 탭 내용: 사진첩에서 레이아웃을 고르고 사진 크기·가장자리 블러를 맞춘다. 한 번 끄는 동안의 변화는
 * 실행 취소 한 건으로 남긴다.
 * (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun PhotoTabContent(
    viewModel: DetailViewModel,
    postcard: Postcard,
    selectedLayout: PostcardLayoutStyle,
    handDrawnPatterns: Map<String, ResolvedHandDrawnPattern>,
    scaleDrag: PhotoScaleDragSnapshots,
    enabled: Boolean
) {
    val canUndoPhotoTransform by viewModel.canUndoPhotoTransform.collectAsState()
    val canRedoPhotoTransform by viewModel.canRedoPhotoTransform.collectAsState()

    val stampPhotoScalePercent =
        (postcard.stampPhotoScale * 100f)
            .roundToInt()

    val polaroidPhotoScalePercent =
        (postcard.polaroidPhotoScale * 100f)
            .roundToInt()

    val photoEdgeBlurPercent =
        (postcard.photoEdgeBlur * 100f)
            .roundToInt()

    // 171일차: 레이아웃과 크기·블러를 사진첩 한 장으로 합쳤다. 저장·실행 취소 연결은 그대로다.
    PhotoAlbumPanel(
        selectedLayout = selectedLayout,
        onLayoutSelected = { layout ->
            viewModel.updateLayoutStyle(layout.name)
        },
        thumbnails = rememberPhotoAlbumThumbnails(
            postcard = postcard,
            handDrawnPattern = HandDrawnPatternCodec
                .hashOf(postcard.backgroundPattern)
                ?.let(handDrawnPatterns::get)
        ),
        enabled = enabled,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
        history = {
            EditorUndoRedoButtons(
                canUndo = canUndoPhotoTransform,
                canRedo = canRedoPhotoTransform,
                onUndo = {
                    viewModel.undoPhotoTransformChange()
                },
                onRedo = {
                    viewModel.redoPhotoTransformChange()
                },
                enabled = enabled,
                undoContentDescription = "실행 취소",
                redoContentDescription = "다시 실행"
            )
        }
    ) {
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
                enabled = enabled,
                onPreviewPercentChanged = { percent ->
                    if (!scaleDrag.polaroidTaken) {
                        viewModel.recordPhotoTransformSnapshotForUndo()
                        scaleDrag.polaroidTaken = true
                    }
                    viewModel
                        .setPolaroidPhotoScalePreview(
                            percent / 100f
                        )
                },
                onPercentConfirmed = { percent ->
                    if (!scaleDrag.polaroidTaken) {
                        viewModel.recordPhotoTransformSnapshotForUndo()
                    }
                    scaleDrag.polaroidTaken = false
                    viewModel
                        .savePolaroidPhotoScale(
                            percent / 100f
                        )
                },
                inactiveTrackColor = InkPrimary.copy(alpha = .2f),
                compact = true,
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
                note = "세 레이아웃에 함께 적용",
                percent =
                    stampPhotoScalePercent,
                minPercent = if (isNarrowScaleRange) 85 else 70,
                maxPercent = if (isNarrowScaleRange) 115 else 130,
                enabled = enabled,
                onPreviewPercentChanged = { percent ->
                    if (!scaleDrag.stampTaken) {
                        viewModel.recordPhotoTransformSnapshotForUndo()
                        scaleDrag.stampTaken = true
                    }
                    viewModel
                        .setStampPhotoScalePreview(
                            percent / 100f
                        )
                },
                onPercentConfirmed = { percent ->
                    if (!scaleDrag.stampTaken) {
                        viewModel.recordPhotoTransformSnapshotForUndo()
                    }
                    scaleDrag.stampTaken = false
                    viewModel
                        .saveStampPhotoScale(
                            percent / 100f
                        )
                },
                inactiveTrackColor = InkPrimary.copy(alpha = .2f),
                compact = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        EditorPercentSlider(
            label = "블러",
            percent =
                photoEdgeBlurPercent,
            minPercent = 0,
            maxPercent = 100,
            enabled = enabled,
            onPreviewPercentChanged = { percent ->
                if (!scaleDrag.edgeBlurTaken) {
                    viewModel.recordPhotoTransformSnapshotForUndo()
                    scaleDrag.edgeBlurTaken = true
                }
                viewModel
                    .setPhotoEdgeBlurPreview(
                        percent / 100f
                    )
            },
            onPercentConfirmed = { percent ->
                if (!scaleDrag.edgeBlurTaken) {
                    viewModel.recordPhotoTransformSnapshotForUndo()
                }
                scaleDrag.edgeBlurTaken = false
                viewModel
                    .savePhotoEdgeBlur(
                        percent / 100f
                    )
            },
            inactiveTrackColor = InkPrimary.copy(alpha = .2f),
            compact = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
