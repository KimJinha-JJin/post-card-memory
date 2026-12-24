package com.postcardmemory.ui.detail

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * 스티커 탭에서 지금 고른 종류의 도구 줄(사진·텍스트·라벨). 만들기·고치기·삭제·순서·실행 취소를
 * ViewModel에 잇는다. 어느 종류를 보여 줄지와 조준을 시작하는 일은 DetailScreen이 맡는다.
 * (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun PhotoStickerTools(
    viewModel: DetailViewModel,
    postcardId: Long,
    photoStickers: List<PhotoStickerItem>,
    selectedStickerId: String?,
    placeSession: PhotoStickerPlaceSession<Uri>,
    createRequested: Boolean,
    onCreateOpened: () -> Unit,
    workspacePicker: @Composable () -> Unit,
    backgroundRemovalError: String?,
    onClearBackgroundRemovalError: () -> Unit,
    aimBackgroundError: String?,
    isRemovingBackground: Boolean,
    enabled: Boolean,
    onStartAim: (Uri) -> Unit,
    onToggleAimBackground: () -> Unit,
    onDiscardAimOriginal: (Uri) -> Unit,
    onStickerRemoved: (id: String) -> Unit
) {
    val canUndoSticker by viewModel.canUndoSticker.collectAsState()
    val canRedoSticker by viewModel.canRedoSticker.collectAsState()
    val selectedSticker =
        photoStickers.find {
            it.id == selectedStickerId
        }
    val selectedStickerIndex =
        photoStickers.indexOfFirst {
            it.id == selectedStickerId
        }
    val canMoveSelectedStickerForward =
        selectedStickerIndex != -1 &&
                selectedStickerIndex < photoStickers.lastIndex
    val canMoveSelectedStickerBackward =
        selectedStickerIndex > 0

    PhotoStickerPickerPanel(
        workspaceMode = true,
        openCreateRequest = createRequested,
        onCreateOpened = onCreateOpened,
        workspacePicker = workspacePicker,
        photoStickers = photoStickers,
        selectedStickerId = selectedStickerId,
        backgroundRemovalError = backgroundRemovalError,
        onSelectSticker = { id ->
            viewModel.setSelectedStickerId(id)
        },
        onAddFromGallery = { uri ->
            onClearBackgroundRemovalError()
            viewModel.resetStickerBackgroundRemovalState()
            viewModel.importGalleryPhotoStickerOriginal(
                postcardId,
                uri,
                onImported = onStartAim
            )
        },
        onAddFromFile = { uri ->
            onClearBackgroundRemovalError()
            viewModel.resetStickerBackgroundRemovalState()
            onStartAim(uri)
        },
        onAddFromCamera = { captureFile ->
            onClearBackgroundRemovalError()
            viewModel.resetStickerBackgroundRemovalState()
            viewModel.importCameraPhotoStickerOriginal(
                postcardId,
                captureFile,
                onImported = onStartAim
            )
        },
        isPlaceAiming = placeSession.isAiming,
        onPlaceSticker = {
            placeSession.beginPlace()
        },
        onCancelPlaceAim = {
            placeSession.cancelAiming()
                .forEach(onDiscardAimOriginal)
        },
        placeAimBackgroundState =
            (placeSession.phase as? PhotoStickerPlacePhase.Aiming)
                ?.let { aim ->
                    PhotoStickerAimBackgroundState(
                        isRemoved = aim.isBackgroundRemoved,
                        isRemoving = aim.isRemovingBackground,
                        needsPeel = aim.needsPeel,
                        error = aimBackgroundError
                    )
                },
        onTogglePlaceAimBackground = {
            onToggleAimBackground()
        },
        onStashSticker = { id ->
            viewModel.stashPhotoSticker(id)
        },
        onDeleteSticker = { id ->
            val sticker = photoStickers.find { it.id == id }
            val removedBgUriToDelete = sticker?.removedBgUri

            viewModel.recordStickerSnapshotForUndo()

            val remaining = photoStickers.filter { it.id != id }
            viewModel.setPhotoStickers(remaining)

            removedBgUriToDelete?.let { uri ->
                viewModel.deleteStickerCacheUri(uri)
            }
            sticker?.originalUri?.let { uri ->
                viewModel.deleteStickerOriginalIfUnreferenced(
                    uri,
                    remaining
                )
            }
            onStickerRemoved(id)
            if (selectedStickerId == id) {
                viewModel.setSelectedStickerId(
                    remaining.lastOrNull()?.id
                )
            }
        },
        onDuplicateSticker = { id ->
            viewModel.duplicateSticker(id)
        },
        onUndoSticker = {
            viewModel.undoStickerChange()
        },
        onRedoSticker = {
            viewModel.redoStickerChange()
        },
        canUndoSticker = canUndoSticker,
        canRedoSticker = canRedoSticker,
        isRemovingBackground = isRemovingBackground,
        onSelectEdgeStyle = { style ->
            selectedStickerId?.let { id ->
                viewModel.setPhotoStickerEdgeStyle(
                    stickerId = id,
                    style = style
                )
            }
        },
        onToggleBackgroundRemoval = {
            selectedSticker?.let { sticker ->
                if (sticker.isBackgroundRemoved) {
                    viewModel.recordStickerSnapshotForUndo()
                    viewModel.setPhotoStickers(
                        photoStickers.map {
                            if (it.id == sticker.id) {
                                it.copy(
                                    displayedUri = it.originalUri,
                                    isBackgroundRemoved = false
                                )
                            } else {
                                it
                            }
                        }
                    )
                    onClearBackgroundRemovalError()
                } else {
                    onClearBackgroundRemovalError()
                    @Suppress("SpellCheckingInspection")
                    val removedBgUri =
                        sticker.removedBgUri
                    if (removedBgUri != null) {
                        viewModel.recordStickerSnapshotForUndo()
                        viewModel.setPhotoStickers(
                            photoStickers.map {
                                if (it.id == sticker.id) {
                                    it.copy(
                                        displayedUri = removedBgUri,
                                        isBackgroundRemoved = true
                                    )
                                } else {
                                    it
                                }
                            }
                        )
                    } else {
                        viewModel.removeStickerBackground(
                            stickerId = sticker.id,
                            sourceUri = sticker.originalUri
                        )
                    }
                }
            }
        },
        canMoveForward = canMoveSelectedStickerForward,
        canMoveBackward = canMoveSelectedStickerBackward,
        onMoveForward = {
            selectedSticker?.let {
                viewModel.moveStickerForward(it.id)
            }
        },
        onMoveBackward = {
            selectedSticker?.let {
                viewModel.moveStickerBackward(it.id)
            }
        },
        enabled = enabled && !placeSession.isPlacing,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
    )
}

@Composable
internal fun TextStickerTools(
    viewModel: DetailViewModel,
    textStickers: List<TextStickerItem>,
    selectedTextStickerId: String?,
    placeSession: TextStickerPlaceSession,
    aimTextSize: () -> IntSize,
    postcardSize: () -> IntSize,
    createRequested: Boolean,
    onCreateOpened: () -> Unit,
    workspacePicker: @Composable () -> Unit,
    enabled: Boolean,
    onStartAim: (TextStickerItem) -> Unit,
    onStickerRemoved: (id: String) -> Unit
) {
    val canUndoTextSticker by viewModel.canUndoTextSticker.collectAsState()
    val canRedoTextSticker by viewModel.canRedoTextSticker.collectAsState()

    TextStickerPickerPanel(
        workspaceMode = true,
        openCreateRequest = createRequested,
        onCreateOpened = onCreateOpened,
        workspacePicker = workspacePicker,
        onStashSticker = viewModel::stashTextSticker,
        textStickers = textStickers,
        selectedTextStickerId = selectedTextStickerId,
        onSelectTextSticker = { id ->
            viewModel.setSelectedTextStickerId(
                if (selectedTextStickerId == id) {
                    null
                } else {
                    id
                }
            )
        },
        onAddTextSticker = { text, colorArgb, outlineColorArgb ->
            val newTextSticker = TextStickerItem(
                text = text,
                colorArgb = colorArgb,
                outlineColorArgb = outlineColorArgb
            )
            onStartAim(newTextSticker)
        },
        isPlaceAiming = placeSession.isAiming,
        onPlaceTextSticker = {
            placeSession.beginPlace(
                textSize = aimTextSize(),
                postcardSize = postcardSize()
            )
        },
        onCancelPlaceAim = {
            placeSession.cancelAiming()
        },
        onEditTextSticker = { id, text, colorArgb, outlineColorArgb ->
            viewModel.recordTextStickerSnapshotForUndo()
            viewModel.setTextStickers(
                textStickers.map {
                    if (it.id == id) {
                        it.copy(
                            text = text,
                            colorArgb = colorArgb,
                            outlineColorArgb = outlineColorArgb
                        )
                    } else {
                        it
                    }
                }
            )
        },
        onDeleteTextSticker = { id ->
            viewModel.recordTextStickerSnapshotForUndo()
            val remaining = textStickers.filter { it.id != id }
            viewModel.setTextStickers(remaining)
            onStickerRemoved(id)
            if (selectedTextStickerId == id) {
                viewModel.setSelectedTextStickerId(null)
            }
        },
        onUndoTextSticker = {
            viewModel.undoTextStickerChange()
        },
        onRedoTextSticker = {
            viewModel.redoTextStickerChange()
        },
        canUndoTextSticker = canUndoTextSticker,
        canRedoTextSticker = canRedoTextSticker,
        enabled = enabled && !placeSession.isPlacing,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
    )
}

@Composable
internal fun LabelStickerTools(
    viewModel: DetailViewModel,
    labelStickers: List<LabelStickerItem>,
    selectedLabelStickerId: String?,
    placeSession: LabelStickerPlaceSession,
    createRequested: Boolean,
    onCreateOpened: () -> Unit,
    workspacePicker: @Composable () -> Unit,
    enabled: Boolean,
    onStartAim: (LabelStickerItem) -> Unit,
    onStickerRemoved: (id: String) -> Unit
) {
    val canUndoLabelSticker by viewModel.canUndoLabelSticker.collectAsState()
    val canRedoLabelSticker by viewModel.canRedoLabelSticker.collectAsState()

    LabelStickerPickerPanel(
        workspaceMode = true,
        openCreateRequest = createRequested,
        onCreateOpened = onCreateOpened,
        workspacePicker = workspacePicker,
        onStashSticker = viewModel::stashLabelSticker,
        labelStickers = labelStickers,
        selectedLabelStickerId = selectedLabelStickerId,
        onSelectLabelSticker = { id ->
            viewModel.setSelectedLabelStickerId(
                if (selectedLabelStickerId == id) {
                    null
                } else {
                    id
                }
            )
        },
        onAddLabelSticker = { text, style, customTapeColorArgb ->
            val newLabelSticker = LabelStickerItem(
                text = text,
                style = style,
                customTapeColorArgb = customTapeColorArgb
            )
            onStartAim(newLabelSticker)
        },
        onEditLabelSticker = { id, text, style, customTapeColorArgb ->
            viewModel.recordLabelStickerSnapshotForUndo()
            viewModel.setLabelStickers(
                labelStickers.map {
                    if (it.id == id) {
                        it.copy(
                            text = text,
                            style = style,
                            customTapeColorArgb = customTapeColorArgb
                        )
                    } else {
                        it
                    }
                }
            )
        },
        onDeleteLabelSticker = { id ->
            viewModel.recordLabelStickerSnapshotForUndo()
            val remaining = labelStickers.filter { it.id != id }
            viewModel.setLabelStickers(remaining)
            onStickerRemoved(id)
            if (selectedLabelStickerId == id) {
                viewModel.setSelectedLabelStickerId(null)
            }
        },
        onUndoLabelSticker = {
            viewModel.undoLabelStickerChange()
        },
        onRedoLabelSticker = {
            viewModel.redoLabelStickerChange()
        },
        canUndoLabelSticker = canUndoLabelSticker,
        canRedoLabelSticker = canRedoLabelSticker,
        enabled = enabled && !placeSession.isPlacing,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        isPlaceAiming = placeSession.isAiming,
        onPlaceLabelSticker = {
            placeSession.beginPlace()
        },
        onCancelPlaceAim = {
            placeSession.cancelAiming()
        }
    )
}
