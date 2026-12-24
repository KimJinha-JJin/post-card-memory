package com.postcardmemory.ui.detail

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.postcardmemory.ui.detail.stickerpaper.PhotoStickerLook

/**
 * 엽서 밖, 화면 전체 위에 그리는 붙이는 손 다섯 가지. 단계(세션)에 맞춰 손을 띄우고, 종이에 닿는 순간
 * 붙일 조각을 딱 한 번 꺼내 알리고, 끝나면 단계를 접는다. 진동·실행 취소 기록·엽서에 더하는 일은 알림을
 * 받은 DetailScreen이 한다. [postcardOrigin]은 화면 기준 엽서의 왼쪽 위 자리다.
 * (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun SealStampHand(
    session: SealStampSession,
    postcardOrigin: () -> Offset,
    sealBaseSize: Dp,
    baseSealPx: Float,
    onContact: (PostcardSealItem) -> Unit,
    onFinished: (stampedId: String) -> Unit
) {
    // 신문지 손은 엽서 밖(화면 아래)에서 올라와야 하므로 엽서 clip 바깥,
    // 화면 전체 위에 그린다. 엽서 콘텐츠가 아니라 저장·export와 무관하다.
    val draggedContact = session.dragContact
    val draggedAim = session.phase as? SealStampPhase.Aiming
    if (draggedContact != null && draggedAim != null) {
        SealStampDragOverlay(
            contact = postcardOrigin() + draggedContact,
            grab = session.dragGrab,
            stampType = draggedAim.type,
            stampColorArgb = draggedAim.colorArgb,
            sealSide = sealBaseSize * draggedAim.scale,
            benchPxPerMm = session.dragBenchPxPerMm,
            approach = session.dragApproach
        )
    }
    val stamping = session.phase as? SealStampPhase.Stamping
    if (stamping != null) {
        SealStampHandOverlay(
            target = postcardOrigin() + stamping.aim.center,
            stampType = stamping.aim.type,
            stampColorArgb = stamping.aim.colorArgb,
            sealSide = sealBaseSize * stamping.aim.scale,
            fromDrag = stamping.fromDrag,
            onReleased = session::release,
            onContact = {
                val newSeal =
                    session.takeContactSeal(
                        baseSealSidePx = baseSealPx
                    )
                if (newSeal != null) onContact(newSeal)
            },
            onFinished = {
                val stampedId = session.finish()
                if (stampedId != null) onFinished(stampedId)
            }
        )
    }
}

@Composable
internal fun PhotoStickerAttachHand(
    session: PhotoStickerPlaceSession<Uri>,
    postcardOrigin: () -> Offset,
    baseStickerPx: Float,
    postcardSize: () -> IntSize,
    onSweepReadyChange: (Boolean) -> Unit,
    onAttached: (PhotoStickerItem, cutoutSilhouette: List<Offset>?) -> Unit
) {
    // 쓸어 붙이는 스티커도 도장 손과 같이 엽서 clip 바깥, 화면 전체 위에 그린다.
    val placingSticker = session.phase as? PhotoStickerPlacePhase.Placing
    if (placingSticker != null) {
        PhotoStickerSweepAttachOverlay(
            look =
                PhotoStickerLook(
                    uri = placingSticker.aim.displayedSource,
                    isBackgroundRemoved = placingSticker.aim.isBackgroundRemoved,
                    rotationDegrees = placingSticker.aim.rotationDegrees,
                    flipHorizontal = placingSticker.aim.flipHorizontal,
                    flipVertical = placingSticker.aim.flipVertical,
                    edgeStyle = placingSticker.aim.edgeStyle,
                    edgeSeed = placingSticker.aim.edgeSeed
                ),
            stickerCenter =
                postcardOrigin() + placingSticker.aim.center,
            stickerSide =
                with(LocalDensity.current) {
                    photoStickerSidePx(baseStickerPx, placingSticker.aim.scale, postcardSize()).toDp()
                },
            onReady = { onSweepReadyChange(true) },
            onBackToAim = session::returnToAiming,
            onAttached = {
                val newSticker =
                    session.takeContactPlacement(
                        baseStickerSidePx = baseStickerPx,
                        postcardSize = postcardSize()
                    )?.toPhotoStickerItem()
                if (newSticker != null) {
                    onAttached(newSticker, placingSticker.aim.activeCutoutSilhouette)
                }
            },
            onFinished = {
                session.finish()
            }
        )
    }

    LaunchedEffect(placingSticker == null) {
        if (placingSticker == null) onSweepReadyChange(false)
    }
}

@Composable
internal fun TextStickerAttachHand(
    session: TextStickerPlaceSession,
    postcardOrigin: () -> Offset,
    textSize: () -> IntSize,
    onContact: (TextStickerItem) -> Unit
) {
    val placingText = session.phase as? TextStickerPlacePhase.Placing
    if (placingText != null) {
        TextStickerTweezerHandOverlay(
            aim = placingText.aim,
            textSize = textSize(),
            textCenter =
                postcardOrigin() + placingText.aim.center,
            onContact = {
                val newText =
                    session.takeContactText(textSize())
                if (newText != null) onContact(newText)
            },
            onFinished = {
                session.finish()
            }
        )
    }
}

@Composable
internal fun LabelStickerAttachHand(
    session: LabelStickerPlaceSession,
    postcardOrigin: () -> Offset,
    onContact: (LabelStickerItem) -> Unit
) {
    val placingLabel = session.phase as? LabelStickerPlacePhase.Placing
    if (placingLabel != null) {
        val placingLabelSize = rememberLabelStickerSizePx(placingLabel.aim.draft)
        LabelStickerTweezerHandOverlay(
            label = placingLabel.aim.draft,
            labelSize = placingLabelSize,
            labelCenter =
                postcardOrigin() + placingLabel.aim.center,
            labelRotationDegrees = placingLabel.aim.rotationDegrees,
            onContact = {
                val newLabel =
                    session.takeContactLabel(placingLabelSize)
                if (newLabel != null) onContact(newLabel)
            },
            onFinished = {
                session.finish()
            }
        )
    }
}

@Composable
internal fun MaskingTapeAttachHand(
    session: MaskingTapePlaceSession,
    postcardOrigin: () -> Offset,
    density: Density,
    onContact: (MaskingTapeItem) -> Unit
) {
    val placingTape = session.phase as? MaskingTapePlacePhase.Placing
    if (placingTape != null) {
        MaskingTapePressHandOverlay(
            tape = placingTape.aim.draft,
            tapeCenter =
                postcardOrigin() + placingTape.aim.center,
            rotationDegrees = placingTape.aim.rotationDegrees,
            onContact = {
                val newTape =
                    session.takeContactTape(
                        maskingTapeSizePx(placingTape.aim.draft, density)
                    )
                if (newTape != null) onContact(newTape)
            },
            onFinished = {
                session.finish()
            }
        )
    }
}
