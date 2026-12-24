package com.postcardmemory.ui.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize

/**
 * 테이프 탭 내용: 테이프 상자와 붙인 테이프의 고치기·복제·삭제·실행 취소. 새 테이프는 여기서 바로 붙이지
 * 않고 조준을 시작해 달라고 알린다.
 * (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun TapeTabContent(
    viewModel: DetailViewModel,
    postcardId: Long,
    photoMaskingTapes: List<MaskingTapeItem>,
    selectedMaskingTapeId: String?,
    workspace: TapeWorkspaceInteraction,
    placeSession: MaskingTapePlaceSession,
    active: Boolean,
    postcardSize: () -> IntSize,
    density: Density,
    enabled: Boolean,
    onStartAim: (MaskingTapeItem) -> Unit,
    onDiscardAimDraft: (MaskingTapeItem) -> Unit,
    onTapeRemoved: (id: String) -> Unit
) {
    val canUndoMaskingTape by viewModel.canUndoMaskingTape.collectAsState()
    val canRedoMaskingTape by viewModel.canRedoMaskingTape.collectAsState()

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        MaskingTapePickerPanel(
            photoMaskingTapes = photoMaskingTapes,
            selectedMaskingTapeId = selectedMaskingTapeId,
            workspace = workspace,
            active = active,
            onSelectMaskingTape = { id ->
                viewModel.setSelectedMaskingTapeId(
                    if (selectedMaskingTapeId == id) {
                        null
                    } else {
                        id
                    }
                )
            },
            // 세 생성 방식 모두 바로 붙이지 않고 조준부터 — 실제 테이프는
            // 손가락이 종이에 닿는 순간 undo 한 건으로 만들어진다.
            postcardId = postcardId,
            onUseDraft = { draft -> onStartAim(draft) },
            onDeleteMaskingTape = { id ->
                val tape =
                    photoMaskingTapes.find {
                        it.id == id
                    }
                val photoUriToDelete =
                    tape?.photoUri

                viewModel.recordMaskingTapeSnapshotForUndo()
                val remaining =
                    photoMaskingTapes.filter {
                        it.id != id
                    }
                viewModel.setPhotoMaskingTapes(remaining)

                photoUriToDelete?.let { uri ->
                    viewModel.deleteMaskingTapePhotoIfUnreferenced(
                        uri,
                        remaining
                    )
                }

                onTapeRemoved(id)
                if (selectedMaskingTapeId == id) {
                    viewModel.setSelectedMaskingTapeId(
                        remaining.lastOrNull()?.id
                    )
                }
            },
            onDuplicateMaskingTape = { id ->
                viewModel.duplicateMaskingTape(id)
            },
            onEditMaskingTapeProperties = {
                id, edgeStyle, lengthScale, thicknessScale, rotationDegrees ->
                viewModel.recordMaskingTapeSnapshotForUndo()
                viewModel.setPhotoMaskingTapes(
                    photoMaskingTapes.map {
                        if (it.id == id) {
                            it.copy(
                                edgeStyle = edgeStyle,
                                lengthScale = lengthScale,
                                thicknessScale = thicknessScale,
                                rotationDegrees = rotationDegrees
                            )
                        } else {
                            it
                        }
                    }
                )
            },
            onUndoMaskingTape = {
                viewModel.undoMaskingTapeChange()
            },
            onRedoMaskingTape = {
                viewModel.redoMaskingTapeChange()
            },
            canUndoMaskingTape = canUndoMaskingTape,
            canRedoMaskingTape = canRedoMaskingTape,
            enabled = enabled && !placeSession.isPlacing,
            modifier = Modifier.fillMaxWidth(0.92f),
            isPlaceAiming = placeSession.isAiming,
            placeAimTape =
                (placeSession.phase as? MaskingTapePlacePhase.Aiming)
                    ?.let { it.draft.copy(rotationDegrees = it.rotationDegrees) },
            onEditPlaceAim = { edgeStyle, lengthScale, thicknessScale, rotationDegrees ->
                placeSession.editAim(
                    edgeStyle = edgeStyle,
                    lengthScale = lengthScale,
                    thicknessScale = thicknessScale,
                    rotationDegrees = rotationDegrees,
                    postcardSize = postcardSize()
                ) { tape -> maskingTapeSizePx(tape, density) }
            },
            onPlaceMaskingTape = {
                placeSession.beginPlace()
            },
            onCancelPlaceAim = {
                placeSession.cancelAiming()
                    .forEach(onDiscardAimDraft)
            }
        )
    }
}
