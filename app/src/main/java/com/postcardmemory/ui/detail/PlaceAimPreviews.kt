package com.postcardmemory.ui.detail

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize

/**
 * 붙이기 전, 엽서 위에서 자리를 잡는 조준 미리보기 다섯 가지. 붙이는 단계(세션)를 읽어 무엇을 보여 줄지만
 * 정한다: 조준 중에는 움직일 수 있고, 손이 오는 동안에는 표시만 남으며, 종이에 닿으면 사라진다.
 * 엽서 데이터는 바꾸지 않는다. 그려지는 순서는 DetailScreen의 엽서 캔버스가 정한다.
 * (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun SealAimPreview(
    session: SealStampSession,
    capturedAtMillis: Long,
    sealBaseSize: Dp,
    postcardSize: IntSize
) {
    val stampAim =
        session.phase as? SealStampPhase.Aiming
    if (stampAim != null) {
        SealStampAimLayer(
            aim = stampAim,
            capturedAtMillis = capturedAtMillis,
            sealBaseSize = sealBaseSize,
            postcardSize = postcardSize,
            onMoveAim = session::moveAim,
            onTransformAim = session::transformAim
        )
    }
}

@Composable
internal fun PhotoStickerAimPreview(
    session: PhotoStickerPlaceSession<Uri>,
    stickerBaseSize: Dp,
    baseStickerPx: Float,
    postcardSize: () -> IntSize,
    sweepReady: Boolean
) {
    // 사진 스티커 조준: 조준 중에는 조작 가능한 미리보기 + 십자.
    // 방금 배경을 지웠으면 먼저 이형지에서 떼고, 쓸어 붙이는 동안에는 걷는다.
    val stickerPlacePhase = session.phase
    val stickerAim =
        when (stickerPlacePhase) {
            is PhotoStickerPlacePhase.Aiming -> stickerPlacePhase
            is PhotoStickerPlacePhase.Placing ->
                stickerPlacePhase.aim.takeIf {
                    !stickerPlacePhase.placed && !sweepReady
                }
            PhotoStickerPlacePhase.Idle -> null
        }
    if (stickerAim != null && stickerAim.needsPeel) {
        PhotoStickerPeelLayer(
            aim = stickerAim,
            stickerBaseSize = stickerBaseSize,
            postcardSize = postcardSize(),
            onPeeled = {
                session.finishPeel(stickerAim.stickerId)
            }
        )
    } else if (stickerAim != null) {
        PhotoStickerAimLayer(
            aim = stickerAim,
            stickerBaseSize = stickerBaseSize,
            postcardSize = postcardSize(),
            interactive = stickerPlacePhase is PhotoStickerPlacePhase.Aiming,
            onMoveAim = { center ->
                session.moveAim(
                    center = center,
                    postcardSize = postcardSize(),
                    baseStickerSidePx = baseStickerPx
                )
            },
            onTransformAim = { zoom, rotationChange ->
                session.transformAim(
                    zoom = zoom,
                    rotationChange = rotationChange,
                    postcardSize = postcardSize(),
                    baseStickerSidePx = baseStickerPx
                )
            }
        )
    }
}

@Composable
internal fun TextStickerAimPreview(
    session: TextStickerPlaceSession,
    textSize: () -> IntSize,
    onMeasured: (IntSize) -> Unit,
    postcardSize: () -> IntSize
) {
    val textPlacePhase = session.phase
    val textAim =
        when (textPlacePhase) {
            is TextStickerPlacePhase.Aiming -> textPlacePhase
            is TextStickerPlacePhase.Placing ->
                textPlacePhase.aim.takeIf { !textPlacePhase.placed }
            TextStickerPlacePhase.Idle -> null
        }
    if (textAim != null) {
        TextStickerAimLayer(
            aim = textAim,
            textSize = textSize(),
            interactive = textPlacePhase is TextStickerPlacePhase.Aiming,
            onMeasured = onMeasured,
            onMoveAim = { center ->
                session.moveAim(
                    center = center,
                    postcardSize = postcardSize(),
                    textSize = textSize()
                )
            },
            onTransformAim = { zoom, rotationChange ->
                session.transformAim(
                    zoom = zoom,
                    rotationChange = rotationChange,
                    postcardSize = postcardSize(),
                    textSize = textSize()
                )
            }
        )
    }
}

@Composable
internal fun LabelStickerAimPreview(
    session: LabelStickerPlaceSession,
    postcardSize: () -> IntSize
) {
    // 라벨 조준: 사진 스티커 조준과 같은 규칙(조준 중 조작, 손이 오는 동안 표시만).
    val labelPlacePhase = session.phase
    val labelAim =
        when (labelPlacePhase) {
            is LabelStickerPlacePhase.Aiming -> labelPlacePhase
            is LabelStickerPlacePhase.Placing ->
                labelPlacePhase.aim.takeIf { !labelPlacePhase.placed }
            LabelStickerPlacePhase.Idle -> null
        }
    if (labelAim != null) {
        val labelAimSize = rememberLabelStickerSizePx(labelAim.draft)
        LabelStickerAimLayer(
            aim = labelAim,
            labelSize = labelAimSize,
            interactive = labelPlacePhase is LabelStickerPlacePhase.Aiming,
            onMoveAim = { center ->
                session.moveAim(
                    center = center,
                    postcardSize = postcardSize(),
                    labelSize = labelAimSize
                )
            },
            onRotateAim = session::rotateAim
        )
    }
}

@Composable
internal fun MaskingTapeAimPreview(
    session: MaskingTapePlaceSession,
    postcardSize: () -> IntSize,
    density: Density
) {
    // 테이프 조준: 스티커 조준과 같은 규칙(조준 중 조작, 손이 오는 동안 표시만).
    val tapePlacePhase = session.phase
    val tapeAim =
        when (tapePlacePhase) {
            is MaskingTapePlacePhase.Aiming -> tapePlacePhase
            is MaskingTapePlacePhase.Placing ->
                tapePlacePhase.aim.takeIf { !tapePlacePhase.placed }
            MaskingTapePlacePhase.Idle -> null
        }
    if (tapeAim != null) {
        MaskingTapeAimLayer(
            aim = tapeAim,
            interactive = tapePlacePhase is MaskingTapePlacePhase.Aiming,
            onMoveAim = { center ->
                session.moveAim(
                    center = center,
                    postcardSize = postcardSize(),
                    tapeSize = maskingTapeSizePx(
                        tapeAim.draft,
                        density
                    )
                )
            },
            onRotateAim = session::rotateAim
        )
    }
}
