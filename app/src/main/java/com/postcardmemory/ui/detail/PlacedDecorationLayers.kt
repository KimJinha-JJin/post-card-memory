package com.postcardmemory.ui.detail

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.postcardmemory.ui.components.LABEL_STICKER_BASE_FONT_SIZE_SP
import com.postcardmemory.ui.components.LabelStickerContent
import com.postcardmemory.ui.components.MaskingTapeContent
import com.postcardmemory.ui.components.SealPreviewContent
import com.postcardmemory.ui.components.TEXT_STICKER_BASE_FONT_SIZE_SP
import com.postcardmemory.ui.components.TextStickerContent
import com.postcardmemory.ui.theme.BrutalBlack
import com.postcardmemory.ui.theme.BrutalWhite
import com.postcardmemory.ui.theme.GraphiteAccent
import com.postcardmemory.utils.SealInkWearRenderer
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * 앞면 엽서 위에 이미 붙은 장식 5종(마스킹테이프·사진 스티커·도장·텍스트 스티커·라벨 스티커)의
 * 렌더링과 직접 제스처를 담당하는 레이어들.
 *
 * 상태 소유권은 DetailScreen과 DetailViewModel에 그대로 두고, 이 파일의 Composable들은
 * 첫 터치 반응([CoroutineStart.UNDISPATCHED]), 들림 변환 순서(decorationLiftTransform < graphicsLayer),
 * 레이어 순서 및 기존 제스처 규칙을 그대로 보존한다.
 */

@Composable
internal fun BoxScope.PlacedMaskingTapesLayer(
    photoMaskingTapes: List<MaskingTapeItem>,
    selectedMaskingTapeId: String?,
    isMaskingTapeTab: Boolean,
    maskingTapeLiftStates: MutableMap<String, DecorationLiftState>,
    dieLineCache: DieLineCache,
    onTapeSizeChanged: (String, IntSize) -> Unit
) {
    // 마스킹테이프는 "사진 위에 붙이는 얇은 다꾸 재료"라는 제품
    // 의미상 사진 바로 위, 스티커·도장·텍스트 스티커보다는 아래에
    // 그린다 — Export(PostcardImageExporter.createPostcardBitmap)도
    // 같은 순서로 그려 화면과 저장 결과의 z-order를 맞춘다.
    photoMaskingTapes.forEach { tape ->
        val isMaskingTapeSelected =
            tape.id == selectedMaskingTapeId
        val isMaskingTapeVisuallySelected =
            isMaskingTapeSelected && isMaskingTapeTab
        val currentMaskingTapeOffset =
            tape.offset

        val maskingTapePositionModifier =
            if (currentMaskingTapeOffset == null) {
                Modifier.align(
                    Alignment.Center
                )
            } else {
                Modifier
                    .align(
                        Alignment.TopStart
                    )
                    .offset {
                        IntOffset(
                            x = currentMaskingTapeOffset.x
                                .roundToInt(),
                            y = currentMaskingTapeOffset.y
                                .roundToInt()
                        )
                    }
            }

        // 131일차: 붙은 테이프를 잡으면 낮게 들리고 놓으면 밀착(그리기 전용).
        val tapeLift =
            rememberDecorationLiftState(tape.id, MaskingTapeLiftSpec)
        // 155일차: 붙인 테이프 입력은 TapePlacedSelectionLayer가 모두 받으므로
        // 들림 상태를 그 층에 넘긴다(닿음·이동·뗌 시점은 131일차와 같다).
        DisposableEffect(tape.id, tapeLift) {
            maskingTapeLiftStates[tape.id] = tapeLift
            onDispose {
                if (maskingTapeLiftStates[tape.id] === tapeLift) {
                    maskingTapeLiftStates.remove(tape.id)
                }
            }
        }

        Box(
            modifier = maskingTapePositionModifier
                .size(
                    width = MASKING_TAPE_BASE_WIDTH * tape.scale * tape.lengthScale,
                    height = MASKING_TAPE_BASE_HEIGHT * tape.scale * tape.thicknessScale
                )
                .decorationLiftTransform(tapeLift)
                .graphicsLayer {
                    rotationZ = tape.rotationDegrees
                }
                .onSizeChanged { size ->
                    onTapeSizeChanged(tape.id, size)
                },
            contentAlignment = Alignment.Center
        ) {
            MaskingTapeContent(
                tape = tape,
                modifier = Modifier
                    .fillMaxSize()
                    .decorationLiftShadow(
                        tapeLift,
                        tape.rotationDegrees
                    )
            )
            if (isMaskingTapeVisuallySelected) {
                DecorationDieLine(maskingTapeDieLine(tape), dieLineCache)
            }
        }
    }
}

@Composable
internal fun BoxScope.PlacedPhotoStickersLayer(
    photoStickers: List<PhotoStickerItem>,
    selectedStickerId: String?,
    resolvedStickerEditMode: StickerEditMode,
    stickerSizes: Map<String, IntSize>,
    postcardPreviewSize: IntSize,
    baseStickerPx: Float,
    isStickerTab: Boolean,
    stickerSubTabIndex: Int,
    stickerWorkspaceBusy: Boolean,
    focusedPlacedStickerId: String?,
    controlsEnabled: Boolean,
    stickerScaleHandleTouchSize: Dp,
    stickerScaleHandleVisibleSize: Dp,
    stickerScaleHandleTouchPx: Float,
    dieLineCache: DieLineCache,
    clampPlacedStickerOffset: (PhotoStickerItem, Offset, IntSize, Float) -> Offset,
    rotatedStickerOffset: (PhotoStickerItem, Float) -> Offset?,
    onStickerSizeChanged: (String, IntSize) -> Unit,
    onClearEditModeOwner: () -> Unit,
    onSelectSticker: (String?) -> Unit,
    onRecordUndo: () -> Unit,
    onUpdateStickers: (List<PhotoStickerItem>) -> Unit
) {
    val latestPhotoStickers by rememberUpdatedState(photoStickers)
    val latestSelectedStickerId by rememberUpdatedState(selectedStickerId)
    val latestStickerSizes by rememberUpdatedState(stickerSizes)
    val latestControlsEnabled by rememberUpdatedState(controlsEnabled)
    val latestClampPlacedStickerOffset by rememberUpdatedState(clampPlacedStickerOffset)
    val latestRotatedStickerOffset by rememberUpdatedState(rotatedStickerOffset)

    photoStickers.forEach { sticker ->
        val isSelected =
            sticker.id == selectedStickerId
        val isVisuallySelected =
            isSelected &&
                isStickerTab &&
                stickerSubTabIndex == 0
        val perStickerEditMode =
            if (isSelected) {
                resolvedStickerEditMode
            } else {
                StickerEditMode.Move
            }
        val currentOffset =
            sticker.offset

        val stickerPositionModifier =
            if (currentOffset == null) {
                Modifier.align(
                    Alignment.Center
                )
            } else {
                Modifier
                    .align(
                        Alignment.TopStart
                    )
                    .offset {
                        IntOffset(
                            x = currentOffset.x
                                .roundToInt(),
                            y = currentOffset.y
                                .roundToInt()
                        )
                    }
            }

        val renderedEdgeStyle =
            sticker.renderedEdgeStyle()
        // 오림 외곽은 style·seed로만 정해지므로 제스처 중 매 프레임
        // 다시 계산하지 않고 재사용한다.
        val paperSpec =
            remember(renderedEdgeStyle, sticker.edgeSeed) {
                photoStickerPaperSpec(
                    style = renderedEdgeStyle,
                    edgeSeed = sticker.edgeSeed
                )
            }

        // 같은 modifier 인스턴스를 재사용해야 제스처로 재구성될 때
        // 종이 path·망점 shader 캐시(drawWithCache)가 유지된다.
        val paperModifier =
            remember(
                paperSpec,
                sticker.flipHorizontal,
                sticker.flipVertical
            ) {
                if (paperSpec != null) {
                    Modifier.photoStickerPaper(
                        spec = paperSpec,
                        flipHorizontal = sticker.flipHorizontal,
                        flipVertical = sticker.flipVertical
                    )
                } else {
                    Modifier
                }
            }

        val imageModifier =
            when {
                paperSpec != null ->
                    Modifier.fillMaxSize()
                sticker.isBackgroundRemoved ->
                    Modifier.fillMaxSize()
                else ->
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
            }

        // 130일차 B: 잡으면 들리고 놓으면 내려앉는 그리기 전용 효과.
        val stickerLift =
            rememberPhotoStickerLiftState(sticker.id)

        Box(
            modifier = stickerPositionModifier
                .size(STICKER_BASE_SIZE * sticker.scale)
                .onSizeChanged { size ->
                    onStickerSizeChanged(sticker.id, size)
                }
                .photoStickerLiftTransform(stickerLift)
        ) {
            PhotoStickerLiftShadow(
                state = stickerLift,
                model = sticker.displayedUri,
                isCutout =
                    paperSpec == null &&
                        sticker.isBackgroundRemoved,
                cornerRadius =
                    if (paperSpec == null) {
                        16.dp
                    } else {
                        STICKER_BASE_SIZE * sticker.scale *
                            paperSpec.paperCornerRadius
                    },
                rotationDegrees = sticker.rotationDegrees,
                flipHorizontal = sticker.flipHorizontal,
                flipVertical = sticker.flipVertical
            )

            AsyncImage(
                model = sticker.displayedUri,
                contentDescription =
                    "포스트카드 스티커 사진",
                contentScale =
                    if (sticker.isBackgroundRemoved) {
                        ContentScale.Fit
                    } else {
                        ContentScale.Crop
                    },
                modifier = imageModifier
                    .graphicsLayer {
                        rotationZ =
                            sticker.rotationDegrees
                        scaleX =
                            if (sticker.flipHorizontal) -1f else 1f
                        scaleY =
                            if (sticker.flipVertical) -1f else 1f
                    }
                    .then(
                        if (
                            controlsEnabled &&
                            isStickerTab &&
                            !stickerWorkspaceBusy &&
                            (focusedPlacedStickerId == null || focusedPlacedStickerId == sticker.id)
                        ) {
                            Modifier.pointerInput(
                                sticker.id,
                                postcardPreviewSize,
                                perStickerEditMode,
                                stickerLift
                            ) {
                                var stickerGestureSnapshotPending = true
                                var activeStickerPointerCount = 0

                                coroutineScope {
                                    launch(start = CoroutineStart.UNDISPATCHED) {
                                        // 130일차 B: 닿음·이동·뗌만 지켜본다(소비 없음).
                                        trackPhotoStickerLift(stickerLift) { localDelta ->
                                            val current =
                                                latestPhotoStickers.find {
                                                    it.id == sticker.id
                                                } ?: sticker
                                            localStickerDeltaToParent(
                                                localDelta = localDelta,
                                                rotationDegrees = current.rotationDegrees,
                                                flipHorizontal = current.flipHorizontal,
                                                flipVertical = current.flipVertical
                                            ).x
                                        }
                                    }
                                    launch(start = CoroutineStart.UNDISPATCHED) {
                                        awaitEachGesture {
                                            awaitFirstDown(
                                                requireUnconsumed = false
                                            )
                                            stickerGestureSnapshotPending = true
                                        }
                                    }
                                    launch(start = CoroutineStart.UNDISPATCHED) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event =
                                                    awaitPointerEvent(
                                                        PointerEventPass.Initial
                                                    )
                                                activeStickerPointerCount =
                                                    event.changes.count {
                                                        it.pressed
                                                    }
                                            }
                                        }
                                    }
                                    launch(start = CoroutineStart.UNDISPATCHED) {
                                        detectTapGestures(
                                            onTap = {
                                                if (latestSelectedStickerId == sticker.id) {
                                                    onClearEditModeOwner()
                                                    onSelectSticker(null)
                                                } else {
                                                    onSelectSticker(sticker.id)
                                                }
                                            }
                                        )
                                    }
                                    launch(start = CoroutineStart.UNDISPATCHED) {
                                        when (perStickerEditMode) {
                                            StickerEditMode.Move -> {
                                                detectTransformGestures { _, pan, zoom, rotationChange ->
                                                    if (postcardPreviewSize == IntSize.Zero) {
                                                        return@detectTransformGestures
                                                    }

                                                    val currentSticker =
                                                        latestPhotoStickers.find {
                                                            it.id == sticker.id
                                                        } ?: return@detectTransformGestures

                                                    onSelectSticker(sticker.id)

                                                    if (stickerGestureSnapshotPending) {
                                                        onRecordUndo()
                                                        stickerGestureSnapshotPending = false
                                                    }

                                                    val currentStickerSize =
                                                        latestStickerSizes[sticker.id]
                                                            ?: IntSize.Zero

                                                    // 두 손가락 이상일 때는 pan(위치 이동)을
                                                    // 적용하지 않는다 — 확대·축소·회전만 적용한다
                                                    // (도장 gesture와 동일 패턴).
                                                    val isMultiTouch =
                                                        activeStickerPointerCount >= 2

                                                    val newScale =
                                                        (currentSticker.scale * zoom)
                                                            .coerceIn(0.5f, 2.5f)

                                                    val newRotation =
                                                        normalizeStickerRotation(
                                                            currentSticker.rotationDegrees +
                                                                rotationChange
                                                        )

                                                    val newOffset =
                                                        if (isMultiTouch) {
                                                            // 누끼는 키우거나 돌린 뒤에도 보이는 부분이 엽서 안에 남게.
                                                            val multiTouchOffset = currentSticker.offset
                                                            if (
                                                                currentSticker.isBackgroundRemoved &&
                                                                multiTouchOffset != null
                                                            ) {
                                                                val newSidePx =
                                                                    (baseStickerPx * newScale).roundToInt()
                                                                latestClampPlacedStickerOffset(
                                                                    currentSticker,
                                                                    multiTouchOffset,
                                                                    IntSize(newSidePx, newSidePx),
                                                                    newRotation
                                                                )
                                                            } else {
                                                                multiTouchOffset
                                                            }
                                                        } else {
                                                            val oldOffset =
                                                                currentSticker.offset
                                                                    ?: centeredStickerOffset(
                                                                        postcardSize = postcardPreviewSize,
                                                                        stickerSize = currentStickerSize
                                                                    )

                                                            val parentSpaceDrag =
                                                                localStickerDeltaToParent(
                                                                    localDelta = pan,
                                                                    rotationDegrees =
                                                                        currentSticker.rotationDegrees,
                                                                    flipHorizontal =
                                                                        currentSticker.flipHorizontal,
                                                                    flipVertical =
                                                                        currentSticker.flipVertical
                                                                )

                                                            latestClampPlacedStickerOffset(
                                                                currentSticker,
                                                                oldOffset + parentSpaceDrag,
                                                                currentStickerSize,
                                                                currentSticker.rotationDegrees
                                                            )
                                                        }

                                                    onUpdateStickers(
                                                        latestPhotoStickers.map {
                                                            if (it.id == sticker.id) {
                                                                it.copy(
                                                                    offset = newOffset,
                                                                    scale = newScale,
                                                                    rotationDegrees = newRotation
                                                                )
                                                            } else {
                                                                it
                                                            }
                                                        }
                                                    )
                                                }
                                            }

                                            StickerEditMode.Scale -> {
                                                detectTransformGestures { centroid, _, zoom, _ ->
                                                    onSelectSticker(sticker.id)

                                                    val currentSticker =
                                                        latestPhotoStickers.find {
                                                            it.id == sticker.id
                                                        } ?: return@detectTransformGestures

                                                    if (stickerGestureSnapshotPending) {
                                                        onRecordUndo()
                                                        stickerGestureSnapshotPending = false
                                                    }

                                                    val oldScale = currentSticker.scale
                                                    val newScale =
                                                        (oldScale * zoom).coerceIn(0.5f, 2.5f)
                                                    val actualZoom =
                                                        newScale / oldScale

                                                    if (postcardPreviewSize == IntSize.Zero) {
                                                        onUpdateStickers(
                                                            latestPhotoStickers.map {
                                                                if (it.id == sticker.id) {
                                                                    it.copy(scale = newScale)
                                                                } else {
                                                                    it
                                                                }
                                                            }
                                                        )
                                                        return@detectTransformGestures
                                                    }

                                                    val currentStickerSize =
                                                        latestStickerSizes[sticker.id]
                                                            ?: IntSize.Zero

                                                    val oldOffset =
                                                        currentSticker.offset
                                                            ?: centeredStickerOffset(
                                                                postcardSize = postcardPreviewSize,
                                                                stickerSize = currentStickerSize
                                                            )

                                                    val correctedOffset =
                                                        oldOffset +
                                                            localStickerDeltaToParent(
                                                                localDelta =
                                                                    centroid * (1f - actualZoom),
                                                                rotationDegrees =
                                                                    currentSticker.rotationDegrees,
                                                                flipHorizontal =
                                                                    currentSticker.flipHorizontal,
                                                                flipVertical =
                                                                    currentSticker.flipVertical
                                                            )

                                                    val newSizePx =
                                                        (baseStickerPx * newScale).roundToInt()
                                                    val newEffectiveSize =
                                                        IntSize(newSizePx, newSizePx)

                                                    onUpdateStickers(
                                                        latestPhotoStickers.map {
                                                            if (it.id == sticker.id) {
                                                                it.copy(
                                                                    scale = newScale,
                                                                    offset = latestClampPlacedStickerOffset(
                                                                        currentSticker,
                                                                        correctedOffset,
                                                                        newEffectiveSize,
                                                                        currentSticker.rotationDegrees
                                                                    )
                                                                )
                                                            } else {
                                                                it
                                                            }
                                                        }
                                                    )
                                                }
                                            }

                                            StickerEditMode.Rotate -> {
                                                detectTransformGestures { _, _, _, rotationChange ->
                                                    onSelectSticker(sticker.id)

                                                    val currentSticker =
                                                        latestPhotoStickers.find {
                                                            it.id == sticker.id
                                                        } ?: return@detectTransformGestures

                                                    if (stickerGestureSnapshotPending) {
                                                        onRecordUndo()
                                                        stickerGestureSnapshotPending = false
                                                    }

                                                    val newRotation =
                                                        normalizeStickerRotation(
                                                            currentSticker.rotationDegrees +
                                                                rotationChange
                                                        )

                                                    onUpdateStickers(
                                                        latestPhotoStickers.map {
                                                            if (it.id == sticker.id) {
                                                                it.copy(
                                                                    rotationDegrees = newRotation,
                                                                    offset = latestRotatedStickerOffset(it, newRotation)
                                                                )
                                                            } else {
                                                                it
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
                    .then(paperModifier)
            )

            if (isVisuallySelected) {
                DecorationDieLine(
                    source = photoStickerDieLine(sticker),
                    cache = dieLineCache,
                    // 기본 모양은 칸이 돌지 않고 안의 사진만 돌므로 선도 돌지 않는다.
                    modifier = Modifier.graphicsLayer {
                        if (paperSpec != null || sticker.isBackgroundRemoved) {
                            rotationZ = sticker.rotationDegrees
                        }
                        if (sticker.isBackgroundRemoved) {
                            scaleX = if (sticker.flipHorizontal) -1f else 1f
                            scaleY = if (sticker.flipVertical) -1f else 1f
                        }
                    }
                )
            }

            if (isVisuallySelected && perStickerEditMode == StickerEditMode.Rotate) {
                PhotoStickerRotateHandle(
                    stickerId = sticker.id,
                    postcardPreviewSize = postcardPreviewSize,
                    baseStickerPx = baseStickerPx,
                    isStickerTab = isStickerTab,
                    stickerScaleHandleTouchSize = stickerScaleHandleTouchSize,
                    stickerScaleHandleVisibleSize = stickerScaleHandleVisibleSize,
                    stickerScaleHandleTouchPx = stickerScaleHandleTouchPx,
                    latestControlsEnabled = { latestControlsEnabled },
                    latestPhotoStickers = { latestPhotoStickers },
                    rotatedStickerOffset = { item, rot -> latestRotatedStickerOffset(item, rot) },
                    onSelectSticker = onSelectSticker,
                    onRecordUndo = onRecordUndo,
                    onUpdateStickers = onUpdateStickers
                )
            }

            if (isVisuallySelected && perStickerEditMode == StickerEditMode.Scale) {
                PhotoStickerScaleHandle(
                    stickerId = sticker.id,
                    postcardPreviewSize = postcardPreviewSize,
                    baseStickerPx = baseStickerPx,
                    isStickerTab = isStickerTab,
                    stickerScaleHandleTouchSize = stickerScaleHandleTouchSize,
                    stickerScaleHandleVisibleSize = stickerScaleHandleVisibleSize,
                    stickerScaleHandleTouchPx = stickerScaleHandleTouchPx,
                    latestControlsEnabled = { latestControlsEnabled },
                    latestPhotoStickers = { latestPhotoStickers },
                    clampPlacedStickerOffset = { item, offset, size, rot ->
                        latestClampPlacedStickerOffset(item, offset, size, rot)
                    },
                    onSelectSticker = onSelectSticker,
                    onRecordUndo = onRecordUndo,
                    onUpdateStickers = onUpdateStickers
                )
            }
        }
    }
}

@Composable
private fun BoxScope.PhotoStickerRotateHandle(
    stickerId: String,
    postcardPreviewSize: IntSize,
    baseStickerPx: Float,
    isStickerTab: Boolean,
    stickerScaleHandleTouchSize: Dp,
    stickerScaleHandleVisibleSize: Dp,
    stickerScaleHandleTouchPx: Float,
    latestControlsEnabled: () -> Boolean,
    latestPhotoStickers: () -> List<PhotoStickerItem>,
    rotatedStickerOffset: (PhotoStickerItem, Float) -> Offset?,
    onSelectSticker: (String?) -> Unit,
    onRecordUndo: () -> Unit,
    onUpdateStickers: (List<PhotoStickerItem>) -> Unit
) {
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(y = (-22).dp)
            .size(stickerScaleHandleTouchSize)
            .then(
                if (latestControlsEnabled() && isStickerTab) {
                    Modifier.pointerInput(
                        stickerId,
                        postcardPreviewSize,
                        stickerScaleHandleTouchPx
                    ) {
                        var rotationGestureActive = false
                        var gestureStartRotation = 0f
                        var gestureStartCenter = Offset.Zero
                        var gestureStartTouch = Offset.Zero
                        var gestureStartAngle = 0f
                        var accumulatedDrag = Offset.Zero

                        detectDragGestures(
                            onDragStart = { startTouch ->
                                rotationGestureActive = latestControlsEnabled()
                                val currentSticker =
                                    if (rotationGestureActive) {
                                        latestPhotoStickers().find {
                                            it.id == stickerId
                                        }
                                    } else {
                                        null
                                    }

                                if (
                                    currentSticker == null ||
                                    postcardPreviewSize == IntSize.Zero
                                ) {
                                    rotationGestureActive = false
                                } else {
                                    onSelectSticker(stickerId)
                                    onRecordUndo()

                                    gestureStartRotation =
                                        currentSticker.rotationDegrees
                                    val startSidePx =
                                        baseStickerPx *
                                            currentSticker.scale
                                    val startSize =
                                        IntSize(
                                            startSidePx.roundToInt(),
                                            startSidePx.roundToInt()
                                        )
                                    val startOffset =
                                        currentSticker.offset
                                            ?: centeredStickerOffset(
                                                postcardSize = postcardPreviewSize,
                                                stickerSize = startSize
                                            )
                                    gestureStartCenter =
                                        startOffset +
                                            Offset(
                                                x = startSidePx / 2f,
                                                y = startSidePx / 2f
                                            )

                                    val handleTopLeft =
                                        Offset(
                                            x = (
                                                startSidePx -
                                                    stickerScaleHandleTouchPx
                                                ) / 2f,
                                            y = -stickerScaleHandleTouchPx / 2f
                                        )
                                    gestureStartTouch =
                                        startOffset +
                                            handleTopLeft +
                                            startTouch
                                    gestureStartAngle =
                                        atan2(
                                            gestureStartTouch.y - gestureStartCenter.y,
                                            gestureStartTouch.x - gestureStartCenter.x
                                        )
                                    accumulatedDrag = Offset.Zero
                                }
                            },
                            onDrag = { change, dragAmount ->
                                if (rotationGestureActive) {
                                    change.consume()
                                    accumulatedDrag += dragAmount

                                    val currentTouch =
                                        gestureStartTouch + accumulatedDrag
                                    val currentAngle =
                                        atan2(
                                            currentTouch.y - gestureStartCenter.y,
                                            currentTouch.x - gestureStartCenter.x
                                        )
                                    val angleDeltaDegrees =
                                        (currentAngle - gestureStartAngle) * 180f /
                                            kotlin.math.PI.toFloat()
                                    val newRotation =
                                        normalizeStickerRotation(
                                            gestureStartRotation + angleDeltaDegrees
                                        )

                                    onUpdateStickers(
                                        latestPhotoStickers().map {
                                            if (it.id == stickerId) {
                                                it.copy(
                                                    rotationDegrees = newRotation,
                                                    offset = rotatedStickerOffset(it, newRotation)
                                                )
                                            } else {
                                                it
                                            }
                                        }
                                    )
                                }
                            },
                            onDragEnd = { rotationGestureActive = false },
                            onDragCancel = { rotationGestureActive = false }
                        )
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(stickerScaleHandleVisibleSize)
                .background(
                    color = BrutalWhite,
                    shape = CircleShape
                )
                .border(
                    width = 2.dp,
                    color = BrutalBlack,
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun BoxScope.PhotoStickerScaleHandle(
    stickerId: String,
    postcardPreviewSize: IntSize,
    baseStickerPx: Float,
    isStickerTab: Boolean,
    stickerScaleHandleTouchSize: Dp,
    stickerScaleHandleVisibleSize: Dp,
    stickerScaleHandleTouchPx: Float,
    latestControlsEnabled: () -> Boolean,
    latestPhotoStickers: () -> List<PhotoStickerItem>,
    clampPlacedStickerOffset: (PhotoStickerItem, Offset, IntSize, Float) -> Offset,
    onSelectSticker: (String?) -> Unit,
    onRecordUndo: () -> Unit,
    onUpdateStickers: (List<PhotoStickerItem>) -> Unit
) {
    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .size(stickerScaleHandleTouchSize)
            .then(
                if (isStickerTab) {
                    Modifier.pointerInput(
                        stickerId,
                        postcardPreviewSize,
                        stickerScaleHandleTouchPx
                    ) {
                        var scaleGestureActive = false
                        var gestureStartScale = 1f
                        var gestureStartCenter = Offset.Zero
                        var gestureStartTouch = Offset.Zero
                        var gestureStartDistance = 1f
                        var accumulatedDrag = Offset.Zero

                        detectDragGestures(
                            onDragStart = { startTouch ->
                                scaleGestureActive = latestControlsEnabled()
                                val currentSticker =
                                    if (scaleGestureActive) {
                                        latestPhotoStickers().find {
                                            it.id == stickerId
                                        }
                                    } else {
                                        null
                                    }

                                if (currentSticker == null) {
                                    scaleGestureActive = false
                                } else {
                                    onSelectSticker(stickerId)
                                    onRecordUndo()

                                    gestureStartScale =
                                        currentSticker.scale
                                    val startSidePx =
                                        baseStickerPx *
                                            gestureStartScale
                                    val startSize =
                                        IntSize(
                                            startSidePx.roundToInt(),
                                            startSidePx.roundToInt()
                                        )
                                    val startOffset =
                                        currentSticker.offset
                                            ?: centeredStickerOffset(
                                                postcardSize = postcardPreviewSize,
                                                stickerSize = startSize
                                            )
                                    gestureStartCenter =
                                        startOffset +
                                            Offset(
                                                x = startSidePx / 2f,
                                                y = startSidePx / 2f
                                            )

                                    val handleTopLeft =
                                        Offset(
                                            x = (
                                                startSidePx -
                                                    stickerScaleHandleTouchPx
                                                ).coerceAtLeast(0f),
                                            y = (
                                                startSidePx -
                                                    stickerScaleHandleTouchPx
                                                ).coerceAtLeast(0f)
                                        )
                                    gestureStartTouch =
                                        handleTopLeft + startTouch
                                    gestureStartDistance =
                                        (gestureStartTouch - gestureStartCenter)
                                            .getDistance()
                                            .coerceAtLeast(1f)
                                    accumulatedDrag = Offset.Zero
                                }
                            },
                            onDrag = { change, dragAmount ->
                                if (scaleGestureActive) {
                                    change.consume()
                                    accumulatedDrag += dragAmount

                                    val currentTouch =
                                        gestureStartTouch + accumulatedDrag
                                    val currentDistance =
                                        (currentTouch - gestureStartCenter)
                                            .getDistance()
                                            .coerceAtLeast(1f)
                                    val newScale =
                                        (
                                            gestureStartScale *
                                                currentDistance /
                                                gestureStartDistance
                                            ).coerceIn(0.5f, 2.5f)
                                    val newSidePx =
                                        baseStickerPx * newScale
                                    val newSize =
                                        IntSize(
                                            newSidePx.roundToInt(),
                                            newSidePx.roundToInt()
                                        )
                                    val newOffset =
                                        gestureStartCenter -
                                            Offset(
                                                x = newSidePx / 2f,
                                                y = newSidePx / 2f
                                            )

                                    onUpdateStickers(
                                        latestPhotoStickers().map {
                                            if (it.id == stickerId) {
                                                it.copy(
                                                    scale = newScale,
                                                    offset = clampPlacedStickerOffset(
                                                        it,
                                                        newOffset,
                                                        newSize,
                                                        it.rotationDegrees
                                                    )
                                                )
                                            } else {
                                                it
                                            }
                                        }
                                    )
                                }
                            },
                            onDragEnd = { scaleGestureActive = false },
                            onDragCancel = { scaleGestureActive = false }
                        )
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.BottomEnd
    ) {
        Box(
            modifier = Modifier
                .size(stickerScaleHandleVisibleSize)
                .background(
                    color = BrutalWhite,
                    shape = CircleShape
                )
                .border(
                    width = 2.dp,
                    color = GraphiteAccent,
                    shape = CircleShape
                )
        )
    }
}

@Composable
internal fun BoxScope.PlacedSealsLayer(
    photoSeals: List<PostcardSealItem>,
    selectedSealId: String?,
    sealSizes: Map<String, IntSize>,
    postcardPreviewSize: IntSize,
    capturedAtMillis: Long,
    isSealTab: Boolean,
    controlsEnabled: Boolean,
    sealStampSession: SealStampSession,
    dieLineCache: DieLineCache,
    onSealSizeChanged: (String, IntSize) -> Unit,
    onSelectSeal: (String?) -> Unit,
    onRecordUndo: () -> Unit,
    onUpdateSeals: (List<PostcardSealItem>) -> Unit
) {
    val latestPhotoSeals by rememberUpdatedState(photoSeals)
    val latestSelectedSealId by rememberUpdatedState(selectedSealId)
    val latestSealSizes by rememberUpdatedState(sealSizes)
    val latestOnUpdateSeals by rememberUpdatedState(onUpdateSeals)

    photoSeals.forEach { seal ->
        val isSealSelected =
            seal.id == selectedSealId
        val isSealVisuallySelected =
            isSealSelected && isSealTab
        val currentSealOffset =
            seal.offset

        // 큰 소인이 종이를 누르는 동안 화면에서만 가렸다가 떼면서 드러낸다.
        val sealMarkAlpha by animateFloatAsState(
            targetValue = if (sealStampSession.isMarkHidden(seal.id)) 0f else 1f,
            animationSpec = tween(SEAL_MARK_REVEAL_MS, easing = LinearEasing),
            label = "sealMarkAlpha"
        )

        val sealVisualSize = SEAL_BASE_SIZE * seal.scale
        val sealHitAreaSize =
            if (isSealSelected) {
                maxOf(sealVisualSize, SEAL_SELECTED_MIN_GESTURE_SIZE)
            } else {
                maxOf(sealVisualSize, SEAL_MIN_HIT_TARGET_SIZE)
            }
        val sealHitAreaPadding =
            (sealHitAreaSize - sealVisualSize) / 2f

        val sealPositionModifier =
            if (currentSealOffset == null) {
                Modifier.align(
                    Alignment.Center
                )
            } else {
                Modifier
                    .align(
                        Alignment.TopStart
                    )
                    .offset {
                        val paddingPx =
                            sealHitAreaPadding.toPx()
                        IntOffset(
                            x = (currentSealOffset.x - paddingPx)
                                .roundToInt(),
                            y = (currentSealOffset.y - paddingPx)
                                .roundToInt()
                        )
                    }
            }

        Box(
            modifier = sealPositionModifier
                .size(sealHitAreaSize)
                .graphicsLayer {
                    rotationZ =
                        seal.rotationDegrees
                    alpha = sealMarkAlpha
                }
                .then(
                    if (
                        controlsEnabled &&
                        isSealTab &&
                        !sealStampSession.isAiming &&
                        !sealStampSession.isStamping
                    ) {
                        Modifier.pointerInput(
                            seal.id,
                            postcardPreviewSize
                        ) {
                            var sealGestureSnapshotPending = true
                            var activeSealPointerCount = 0

                            fun correctSealVisibilityIfNeeded() {
                                val currentSeal =
                                    latestPhotoSeals.find {
                                        it.id == seal.id
                                    }
                                val currentSealSize =
                                    latestSealSizes[seal.id]

                                if (
                                    currentSeal?.offset != null &&
                                    currentSealSize != null &&
                                    postcardPreviewSize != IntSize.Zero
                                ) {
                                    val correctedOffset =
                                        correctSealOffsetForMinimumVisibility(
                                            offset = currentSeal.offset,
                                            sealSize = currentSealSize,
                                            rotationDegrees = currentSeal.rotationDegrees,
                                            postcardSize = postcardPreviewSize,
                                            minimumVisibleEdgePx =
                                                SEAL_MIN_VISIBLE_EDGE.toPx()
                                        )

                                    if (correctedOffset != currentSeal.offset) {
                                        latestOnUpdateSeals(
                                            latestPhotoSeals.map {
                                                if (it.id == seal.id) {
                                                    it.copy(offset = correctedOffset)
                                                } else {
                                                    it
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            coroutineScope {
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    awaitEachGesture {
                                        awaitFirstDown(
                                            requireUnconsumed = false
                                        )
                                        sealGestureSnapshotPending = true
                                    }
                                }
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    try {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event =
                                                    awaitPointerEvent(
                                                        PointerEventPass.Initial
                                                    )
                                                val pressedCount =
                                                    event.changes.count {
                                                        it.pressed
                                                    }

                                                // 마지막 손가락이 방금 떨어진 순간(제스처 종료) —
                                                // 최소 가시 영역을 벗어났다면 가장 가까운 안전
                                                // 위치로만 즉시 보정한다(새 Undo 스냅샷 없음).
                                                if (
                                                    activeSealPointerCount > 0 &&
                                                    pressedCount == 0
                                                ) {
                                                    correctSealVisibilityIfNeeded()
                                                }

                                                activeSealPointerCount = pressedCount
                                            }
                                        }
                                    } finally {
                                        // 드래그 중 저장·탭 전환·뒤집기·조준 시작 등으로 제스처가
                                        // 강제 취소돼도 최소 가시 영역 바깥에 남지 않도록 보정한다.
                                        if (activeSealPointerCount > 0) {
                                            activeSealPointerCount = 0
                                            correctSealVisibilityIfNeeded()
                                        }
                                    }
                                }
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    detectTapGestures(
                                        onTap = {
                                            onSelectSeal(
                                                if (latestSelectedSealId == seal.id) {
                                                    null
                                                } else {
                                                    seal.id
                                                }
                                            )
                                        }
                                    )
                                }
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    detectTransformGestures { _, pan, zoom, rotationChange ->
                                        if (postcardPreviewSize == IntSize.Zero) {
                                            return@detectTransformGestures
                                        }

                                        val currentSeal =
                                            latestPhotoSeals.find {
                                                it.id == seal.id
                                            } ?: return@detectTransformGestures

                                        if (sealGestureSnapshotPending) {
                                            onRecordUndo()
                                            sealGestureSnapshotPending = false
                                        }

                                        // 두 손가락 이상일 때는 중심점 이동(pan)으로
                                        // 위치를 바꾸지 않는다 — 확대·축소·회전만 적용.
                                        val isMultiTouch =
                                            activeSealPointerCount >= 2

                                        val newOffset =
                                            if (isMultiTouch) {
                                                currentSeal.offset
                                            } else {
                                                val currentSealSize =
                                                    latestSealSizes[seal.id]
                                                        ?: IntSize.Zero

                                                val oldOffset =
                                                    currentSeal.offset
                                                        ?: centeredStickerOffset(
                                                            postcardSize = postcardPreviewSize,
                                                            stickerSize = currentSealSize
                                                        )

                                                val parentDelta =
                                                    localStickerDeltaToParent(
                                                        localDelta = pan,
                                                        rotationDegrees = currentSeal.rotationDegrees,
                                                        flipHorizontal = false,
                                                        flipVertical = false
                                                    )

                                                // 제스처 도중에는 벽에 막힌 느낌을 주지 않도록
                                                // 손가락을 그대로 따라간다 — 경계 보정은 제스처
                                                // 종료 시점(위 포인터 카운트 감시부)에서 한다.
                                                oldOffset + parentDelta
                                            }

                                        val newScale =
                                            (currentSeal.scale * zoom)
                                                .coerceIn(0.5f, 3f)

                                        val newRotation =
                                            normalizeStickerRotation(
                                                currentSeal.rotationDegrees +
                                                    rotationChange
                                            )

                                        onSelectSeal(seal.id)
                                        onUpdateSeals(
                                            latestPhotoSeals.map {
                                                if (it.id == seal.id) {
                                                    it.copy(
                                                        offset = newOffset,
                                                        scale = newScale,
                                                        rotationDegrees = newRotation
                                                    )
                                                } else {
                                                    it
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(sealVisualSize)
                    .onSizeChanged { size ->
                        onSealSizeChanged(seal.id, size)
                    },
                contentAlignment = Alignment.Center
            ) {
                // 도장 id에서 결정론적으로 만든 잉크 결손 지도 —
                // export(createSealOverlaysForExport)도 같은 id를 seed로 쓴다.
                val inkEraseMask =
                    remember(seal.id) {
                        SealInkWearRenderer.createEraseMask(
                            sealInkWear(sealInkSeed(seal.id))
                        )
                    }
                SealPreviewContent(
                    type = seal.type,
                    color = Color(seal.colorArgb),
                    capturedAtMillis = capturedAtMillis,
                    modifier = Modifier.fillMaxSize(),
                    inkEraseMask = inkEraseMask
                )
                if (isSealVisuallySelected) {
                    DecorationDieLine(sealDieLine(seal.type), dieLineCache)
                }
            }
        }
    }
}

@Composable
internal fun BoxScope.PlacedTextStickersLayer(
    textStickers: List<TextStickerItem>,
    selectedTextStickerId: String?,
    textStickerSizes: Map<String, IntSize>,
    postcardPreviewSize: IntSize,
    textStickerBaseFontDp: Float,
    isStickerTab: Boolean,
    stickerSubTabIndex: Int,
    stickerWorkspaceBusy: Boolean,
    focusedPlacedStickerId: String?,
    controlsEnabled: Boolean,
    dieLineCache: DieLineCache,
    onTextStickerSizeChanged: (String, IntSize) -> Unit,
    onSelectTextSticker: (String?) -> Unit,
    onRecordUndo: () -> Unit,
    onUpdateTextStickers: (List<TextStickerItem>) -> Unit
) {
    val latestTextStickers by rememberUpdatedState(textStickers)
    val latestSelectedTextStickerId by rememberUpdatedState(selectedTextStickerId)
    val latestTextStickerSizes by rememberUpdatedState(textStickerSizes)

    textStickers.forEach { textSticker ->
        val isTextStickerSelected =
            textSticker.id == selectedTextStickerId
        val isTextStickerVisuallySelected =
            isTextStickerSelected &&
                isStickerTab &&
                stickerSubTabIndex == 1
        val currentTextStickerOffset =
            textSticker.offset

        val textStickerPositionModifier =
            if (currentTextStickerOffset == null) {
                Modifier.align(
                    Alignment.Center
                )
            } else {
                Modifier
                    .align(
                        Alignment.TopStart
                    )
                    .offset {
                        IntOffset(
                            x = currentTextStickerOffset.x
                                .roundToInt(),
                            y = currentTextStickerOffset.y
                                .roundToInt()
                        )
                    }
            }

        // 131일차: 잡으면 가볍게 들리고 놓으면 복귀(그리기 전용).
        val textStickerLift =
            rememberDecorationLiftState(textSticker.id, TextStickerLiftSpec)

        Box(
            modifier = textStickerPositionModifier
                .decorationLiftTransform(textStickerLift)
                .graphicsLayer {
                    rotationZ =
                        textSticker.rotationDegrees
                }
                .onSizeChanged { size ->
                    onTextStickerSizeChanged(textSticker.id, size)
                }
                .then(
                    if (
                        controlsEnabled &&
                        isStickerTab &&
                        !stickerWorkspaceBusy &&
                        (focusedPlacedStickerId == null || focusedPlacedStickerId == textSticker.id)
                    ) {
                        Modifier.pointerInput(
                            textSticker.id,
                            postcardPreviewSize,
                            textStickerLift
                        ) {
                            var textStickerGestureSnapshotPending = true
                            var activeTextPointerCount = 0

                            coroutineScope {
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    // 131일차: 닿음·이동·뗌만 지켜본다(소비 없음).
                                    trackDecorationLift(textStickerLift) { localDelta ->
                                        val current =
                                            latestTextStickers.find {
                                                it.id == textSticker.id
                                            } ?: textSticker
                                        localStickerDeltaToParent(
                                            localDelta = localDelta,
                                            rotationDegrees = current.rotationDegrees,
                                            flipHorizontal = false,
                                            flipVertical = false
                                        ).x
                                    }
                                }
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    awaitEachGesture {
                                        awaitFirstDown(
                                            requireUnconsumed = false
                                        )
                                        textStickerGestureSnapshotPending = true
                                    }
                                }
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event =
                                                awaitPointerEvent(
                                                    PointerEventPass.Initial
                                                )
                                            activeTextPointerCount =
                                                event.changes.count {
                                                    it.pressed
                                                }
                                        }
                                    }
                                }
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    detectTapGestures(
                                        onTap = {
                                            onSelectTextSticker(
                                                if (latestSelectedTextStickerId == textSticker.id) {
                                                    null
                                                } else {
                                                    textSticker.id
                                                }
                                            )
                                        }
                                    )
                                }
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    detectTransformGestures { _, pan, zoom, rotationChange ->
                                        if (postcardPreviewSize == IntSize.Zero) {
                                            return@detectTransformGestures
                                        }

                                        val currentTextSticker =
                                            latestTextStickers.find {
                                                it.id == textSticker.id
                                            } ?: return@detectTransformGestures

                                        if (textStickerGestureSnapshotPending) {
                                            onRecordUndo()
                                            textStickerGestureSnapshotPending = false
                                        }

                                        // 두 손가락 이상일 때는 중심점 이동(pan)을 적용하지 않는다
                                        // (사진 스티커·도장 제스처와 동일 패턴).
                                        val isMultiTouch =
                                            activeTextPointerCount >= 2

                                        val newScale =
                                            (currentTextSticker.scale * zoom)
                                                .coerceIn(0.5f, 3f)

                                        val newRotation =
                                            normalizeStickerRotation(
                                                currentTextSticker.rotationDegrees +
                                                    rotationChange
                                            )

                                        val newOffset =
                                            if (isMultiTouch) {
                                                currentTextSticker.offset
                                            } else {
                                                val currentSize =
                                                    latestTextStickerSizes[textSticker.id]
                                                        ?: IntSize.Zero

                                                val oldOffset =
                                                    currentTextSticker.offset
                                                        ?: centeredStickerOffset(
                                                            postcardSize = postcardPreviewSize,
                                                            stickerSize = currentSize
                                                        )

                                                val parentDelta =
                                                    localStickerDeltaToParent(
                                                        localDelta = pan,
                                                        rotationDegrees = currentTextSticker.rotationDegrees,
                                                        flipHorizontal = false,
                                                        flipVertical = false
                                                    )

                                                clampStickerOffset(
                                                    offset = oldOffset + parentDelta,
                                                    postcardSize = postcardPreviewSize,
                                                    stickerSize = currentSize
                                                )
                                            }

                                        onSelectTextSticker(textSticker.id)
                                        onUpdateTextStickers(
                                            latestTextStickers.map {
                                                if (it.id == textSticker.id) {
                                                    it.copy(
                                                        offset = newOffset,
                                                        scale = newScale,
                                                        rotationDegrees = newRotation
                                                    )
                                                } else {
                                                    it
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            TextStickerContent(
                text = textSticker.text,
                colorArgb = textSticker.colorArgb,
                fontSizeSp =
                    TEXT_STICKER_BASE_FONT_SIZE_SP *
                        textSticker.scale,
                outlineColorArgb = textSticker.outlineColorArgb,
                modifier = Modifier.decorationLiftShadow(
                    textStickerLift,
                    textSticker.rotationDegrees
                )
            )
            if (isTextStickerVisuallySelected) {
                DecorationDieLine(
                    DieLineSource.Text(textSticker.text, textStickerBaseFontDp),
                    dieLineCache
                )
            }
        }
    }
}

@Composable
internal fun BoxScope.PlacedLabelStickersLayer(
    labelStickers: List<LabelStickerItem>,
    selectedLabelStickerId: String?,
    labelStickerSizes: Map<String, IntSize>,
    postcardPreviewSize: IntSize,
    isStickerTab: Boolean,
    stickerSubTabIndex: Int,
    stickerWorkspaceBusy: Boolean,
    focusedPlacedStickerId: String?,
    controlsEnabled: Boolean,
    dieLineCache: DieLineCache,
    onLabelStickerSizeChanged: (String, IntSize) -> Unit,
    onSelectLabelSticker: (String?) -> Unit,
    onRecordUndo: () -> Unit,
    onUpdateLabelStickers: (List<LabelStickerItem>) -> Unit
) {
    val latestLabelStickers by rememberUpdatedState(labelStickers)
    val latestSelectedLabelStickerId by rememberUpdatedState(selectedLabelStickerId)
    val latestLabelStickerSizes by rememberUpdatedState(labelStickerSizes)

    // 라벨은 "이미 꾸며놓은 종이 위에 나중에 붙이는 물리적인
    // 스티커"라, 낙서 Canvas까지 전부 그린 뒤 이 Box의 마지막
    // 자식으로 맨 위에 올린다 — exporter도 drawDoodleStrokes
    // 다음에 labelStickerOverlays를 돌려 같은 순서를 지킨다.
    labelStickers.forEach { labelSticker ->
        val isLabelStickerSelected =
            labelSticker.id == selectedLabelStickerId
        val isLabelStickerVisuallySelected =
            isLabelStickerSelected &&
                isStickerTab &&
                stickerSubTabIndex == 2
        val currentLabelStickerOffset =
            labelSticker.offset

        val labelStickerPositionModifier =
            if (currentLabelStickerOffset == null) {
                Modifier.align(
                    Alignment.Center
                )
            } else {
                Modifier
                    .align(
                        Alignment.TopStart
                    )
                    .offset {
                        IntOffset(
                            x = currentLabelStickerOffset.x
                                .roundToInt(),
                            y = currentLabelStickerOffset.y
                                .roundToInt()
                        )
                    }
            }

        // 131일차: 라벨 한 덩어리로 들리고 놓으면 짧게 밀착(그리기 전용).
        val labelStickerLift =
            rememberDecorationLiftState(labelSticker.id, LabelStickerLiftSpec)

        Box(
            modifier = labelStickerPositionModifier
                .decorationLiftTransform(labelStickerLift)
                .graphicsLayer {
                    rotationZ =
                        labelSticker.rotationDegrees
                }
                .onSizeChanged { size ->
                    onLabelStickerSizeChanged(labelSticker.id, size)
                }
                .then(
                    if (
                        controlsEnabled &&
                        isStickerTab &&
                        !stickerWorkspaceBusy &&
                        (focusedPlacedStickerId == null || focusedPlacedStickerId == labelSticker.id)
                    ) {
                        Modifier.pointerInput(
                            labelSticker.id,
                            postcardPreviewSize,
                            labelStickerLift
                        ) {
                            var labelStickerGestureSnapshotPending = true
                            var activeLabelPointerCount = 0

                            coroutineScope {
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    // 131일차: 닿음·이동·뗌만 지켜본다(소비 없음).
                                    trackDecorationLift(labelStickerLift) { localDelta ->
                                        val current =
                                            latestLabelStickers.find {
                                                it.id == labelSticker.id
                                            } ?: labelSticker
                                        localStickerDeltaToParent(
                                            localDelta = localDelta,
                                            rotationDegrees = current.rotationDegrees,
                                            flipHorizontal = false,
                                            flipVertical = false
                                        ).x
                                    }
                                }
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    awaitEachGesture {
                                        awaitFirstDown(
                                            requireUnconsumed = false
                                        )
                                        labelStickerGestureSnapshotPending = true
                                    }
                                }
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event =
                                                awaitPointerEvent(
                                                    PointerEventPass.Initial
                                                )
                                            activeLabelPointerCount =
                                                event.changes.count {
                                                    it.pressed
                                                }
                                        }
                                    }
                                }
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    detectTapGestures(
                                        onTap = {
                                            onSelectLabelSticker(
                                                if (latestSelectedLabelStickerId == labelSticker.id) {
                                                    null
                                                } else {
                                                    labelSticker.id
                                                }
                                            )
                                        }
                                    )
                                }
                                launch(start = CoroutineStart.UNDISPATCHED) {
                                    // zoom은 의도적으로 무시한다 — 라벨은 문구에
                                    // 맞춰 기계가 뽑아 주는 고정 크기의 물건이라
                                    // 사용자가 크기를 바꾸는 조작 자체를 두지 않는다.
                                    detectTransformGestures { _, pan, _, rotationChange ->
                                        if (postcardPreviewSize == IntSize.Zero) {
                                            return@detectTransformGestures
                                        }

                                        val currentLabelSticker =
                                            latestLabelStickers.find {
                                                it.id == labelSticker.id
                                            } ?: return@detectTransformGestures

                                        if (labelStickerGestureSnapshotPending) {
                                            onRecordUndo()
                                            labelStickerGestureSnapshotPending = false
                                        }

                                        // 두 손가락 이상일 때는 중심점 이동(pan)을 적용하지 않고
                                        // 제자리 회전만 적용한다.
                                        val isMultiTouch =
                                            activeLabelPointerCount >= 2

                                        val newRotation =
                                            normalizeStickerRotation(
                                                currentLabelSticker.rotationDegrees +
                                                    rotationChange
                                            )

                                        val newOffset =
                                            if (isMultiTouch) {
                                                currentLabelSticker.offset
                                            } else {
                                                val currentSize =
                                                    latestLabelStickerSizes[labelSticker.id]
                                                        ?: IntSize.Zero

                                                val oldOffset =
                                                    currentLabelSticker.offset
                                                        ?: centeredStickerOffset(
                                                            postcardSize = postcardPreviewSize,
                                                            stickerSize = currentSize
                                                        )

                                                val parentDelta =
                                                    localStickerDeltaToParent(
                                                        localDelta = pan,
                                                        rotationDegrees = currentLabelSticker.rotationDegrees,
                                                        flipHorizontal = false,
                                                        flipVertical = false
                                                    )

                                                clampStickerOffset(
                                                    offset = oldOffset + parentDelta,
                                                    postcardSize = postcardPreviewSize,
                                                    stickerSize = currentSize
                                                )
                                            }

                                        onSelectLabelSticker(labelSticker.id)
                                        onUpdateLabelStickers(
                                            latestLabelStickers.map {
                                                if (it.id == labelSticker.id) {
                                                    it.copy(
                                                        offset = newOffset,
                                                        rotationDegrees = newRotation
                                                    )
                                                } else {
                                                    it
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            LabelStickerContent(
                text = labelSticker.text,
                style = labelSticker.style,
                fontSizeSp =
                    LABEL_STICKER_BASE_FONT_SIZE_SP *
                        labelSticker.scale,
                customTapeColorArgb =
                    labelSticker.customTapeColorArgb,
                modifier = Modifier.decorationLiftShadow(
                    labelStickerLift,
                    labelSticker.rotationDegrees
                )
            )
            if (isLabelStickerVisuallySelected) {
                DecorationDieLine(LabelDieLine, dieLineCache)
            }
        }
    }
}
