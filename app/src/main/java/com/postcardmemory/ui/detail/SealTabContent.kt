package com.postcardmemory.ui.detail

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import com.postcardmemory.ui.detail.inkpad.MiniStampDragListener

/**
 * 도장 탭 내용: 찍을 도장을 들고 내려놓기, 찍은 도장의 고치기·위치 되돌리기·삭제·실행 취소. 들기만
 * 해서는 엽서가 바뀌지 않고, 실제 도장은 손이 종이에 닿을 때 DetailScreen이 만든다.
 * (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun SealTabContent(
    viewModel: DetailViewModel,
    photoSeals: List<PostcardSealItem>,
    selectedSealId: String?,
    sealSizes: Map<String, IntSize>,
    stampSession: SealStampSession,
    stampDragListener: MiniStampDragListener,
    postcardSize: () -> IntSize,
    minimumVisibleEdgePx: Float,
    enabled: Boolean,
    onSealRemoved: (id: String) -> Unit
) {
    val context = LocalContext.current
    val canUndoSeal by viewModel.canUndoSeal.collectAsState()
    val canRedoSeal by viewModel.canRedoSeal.collectAsState()

    val selectedSealForBoundsCheck =
        photoSeals.find { it.id == selectedSealId }
    val selectedSealOutOfBounds =
        selectedSealForBoundsCheck?.offset != null &&
                postcardSize() != IntSize.Zero &&
                sealSizes[selectedSealForBoundsCheck.id]?.let { sealSize ->
                    correctSealOffsetForMinimumVisibility(
                        offset = selectedSealForBoundsCheck.offset,
                        sealSize = sealSize,
                        rotationDegrees = selectedSealForBoundsCheck.rotationDegrees,
                        postcardSize = postcardSize(),
                        minimumVisibleEdgePx = minimumVisibleEdgePx
                    ) != selectedSealForBoundsCheck.offset
                } == true

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        SealPickerPanel(
            photoSeals = photoSeals,
            selectedSealId = selectedSealId,
            isSelectedSealOutOfBounds = selectedSealOutOfBounds,
            onRestoreSealPosition = {
                val target = selectedSealForBoundsCheck
                val targetSize =
                    target?.let { sealSizes[it.id] }

                if (target != null && targetSize != null) {
                    viewModel.recordSealSnapshotForUndo()
                    val restoredOffset =
                        centeredStickerOffset(
                            postcardSize = postcardSize(),
                            stickerSize = targetSize
                        )
                    viewModel.setPhotoSeals(
                        photoSeals.map {
                            if (it.id == target.id) {
                                it.copy(offset = restoredOffset)
                            } else {
                                it
                            }
                        }
                    )
                }
            },
            onSelectSeal = { id ->
                viewModel.setSelectedSealId(
                    if (selectedSealId == id) {
                        null
                    } else {
                        id
                    }
                )
            },
            onHoldSeal = { type, colorArgb ->
                val held = stampSession.phase as? SealStampPhase.Aiming
                if (held?.type == type) {
                    // 든 채로 잉크색만 바꿈: 잡아 둔 자리·크기·각도는 그대로
                    stampSession.updateInk(colorArgb)
                } else if (photoSeals.size >= MAX_SEAL_COUNT) {
                    Toast.makeText(
                        context,
                        "도장은 엽서 한 장에 최대 ${MAX_SEAL_COUNT}개까지만 붙일 수 있어.",
                        Toast.LENGTH_SHORT
                    ).show()
                } else if (postcardSize() != IntSize.Zero) {
                    // 바로 붙이지 않고 조준부터 — 실제 도장은 손이
                    // 종이에 닿는 순간(SealStampHandOverlay onContact)에
                    // 기존과 같은 undo 한 건으로 만들어진다.
                    viewModel.setSelectedSealId(null)
                    stampSession.startAiming(
                        type = type,
                        colorArgb = colorArgb,
                        center = Offset(
                            postcardSize().width / 2f,
                            postcardSize().height / 2f
                        )
                    )
                }
            },
            isStampAiming = stampSession.isAiming,
            isStamping = stampSession.isStamping,
            isStampDragging = stampSession.dragContact != null,
            stampDragListener = stampDragListener,
            onStampSeal = {
                stampSession.beginStamp()
            },
            onCancelStampAim = {
                stampSession.cancelAiming()
            },
            onDeleteSeal = { id ->
                viewModel.recordSealSnapshotForUndo()
                val remaining =
                    photoSeals.filter {
                        it.id != id
                    }
                viewModel.setPhotoSeals(remaining)
                onSealRemoved(id)
                if (selectedSealId == id) {
                    viewModel.setSelectedSealId(
                        remaining.lastOrNull()?.id
                    )
                }
            },
            onEditSeal = { id, type, colorArgb ->
                viewModel.recordSealSnapshotForUndo()
                viewModel.setPhotoSeals(
                    photoSeals.map {
                        if (it.id == id) {
                            it.copy(
                                type = type,
                                colorArgb = colorArgb
                            )
                        } else {
                            it
                        }
                    }
                )
            },
            onUndoSeal = {
                viewModel.undoSealChange()
            },
            onRedoSeal = {
                viewModel.redoSealChange()
            },
            canUndoSeal = canUndoSeal,
            canRedoSeal = canRedoSeal,
            enabled = enabled && !stampSession.isStamping,
            modifier = Modifier.fillMaxWidth(0.92f)
        )
    }
}
