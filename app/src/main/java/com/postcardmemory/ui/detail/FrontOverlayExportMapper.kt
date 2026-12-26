package com.postcardmemory.ui.detail

import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.postcardmemory.utils.PostcardImageExporter

internal fun createStickerOverlayForExport(
    stickerUri: Uri?,
    originalStickerUri: Uri?,
    isBackgroundRemoved: Boolean,
    rotationDegrees: Float,
    flipHorizontal: Boolean,
    flipVertical: Boolean,
    stickerOffset: Offset?,
    postcardSize: IntSize,
    stickerSize: IntSize,
    edgeStyle: PhotoStickerEdgeStyle = PhotoStickerEdgeStyle.DEFAULT,
    edgeSeed: Long = 0L
): PostcardImageExporter.StickerOverlay? {
    val selectedUri =
        stickerUri
            ?: return null

    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0 ||
        stickerSize.width <= 0 ||
        stickerSize.height <= 0
    ) {
        return null
    }

    // 일반 사진 스티커는 도장과 달리 가장자리 걸침을 허용하지 않는다 —
    // 항상 엽서 내부에 완전히 들어오도록 clampStickerOffset을 그대로 쓴다.
    // 누끼 스티커는 투명 여백이 엽서 밖으로 나갈 수 있어서, 화면에서 저장된 자리를
    // 다시 맞출 때와 같은 느슨한 규칙(clampPhotoStickerOffset, 표본점 없이)을 쓴다.
    val resolvedOffset =
        clampPhotoStickerOffset(
            offset =
                stickerOffset
                    ?: centeredStickerOffset(
                        postcardSize = postcardSize,
                        stickerSize = stickerSize
                    ),
            postcardSize = postcardSize,
            stickerSize = stickerSize,
            isBackgroundRemoved = isBackgroundRemoved,
            cutoutSilhouette = null,
            rotationDegrees = rotationDegrees,
            flipHorizontal = flipHorizontal,
            flipVertical = flipVertical
        )
    // 누끼는 엽서 밖으로 나간 투명 여백 때문에 좌상단이 0보다 작거나 1보다 클 수 있다.
    val normalizedRange = if (isBackgroundRemoved) -1f..2f else 0f..1f
    return PostcardImageExporter.StickerOverlay(
        uri = selectedUri,
        originalUri = originalStickerUri,
        isBackgroundRemoved = isBackgroundRemoved,
        rotationDegrees = rotationDegrees,
        flipHorizontal = flipHorizontal,
        flipVertical = flipVertical,
        edgeStyle = edgeStyle,
        edgeSeed = edgeSeed,
        normalizedX =
            (resolvedOffset.x /
                    postcardSize.width.toFloat())
                .coerceIn(normalizedRange),
        normalizedY =
            (resolvedOffset.y /
                    postcardSize.height.toFloat())
                .coerceIn(normalizedRange),
        sizeRatio =
            stickerSize.width.toFloat() /
                    postcardSize.width.toFloat()
    )
}

/**
 * stickerSizes[id] 측정값이 아직 없어도(방금 추가한 스티커 등) 조용히 건너뛰지
 * 않고 computeFallbackOverlaySize로 계산한 크기를 사용한다 — 미리보기와 같은
 * 공식(STICKER_BASE_SIZE * sticker.scale)이라 실질적으로 동일한 결과다.
 */
internal fun createStickerOverlaysForExport(
    photoStickers: List<PhotoStickerItem>,
    postcardSize: IntSize,
    stickerSizes: Map<String, IntSize>,
    baseStickerPx: Float
): List<PostcardImageExporter.StickerOverlay> {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0
    ) {
        return emptyList()
    }

    return photoStickers.mapNotNull { sticker ->
        val stickerSize =
            stickerSizes[sticker.id]
                ?: computeFallbackOverlaySize(
                    basePx = baseStickerPx,
                    scale = sticker.scale
                )

        createStickerOverlayForExport(
            stickerUri = sticker.displayedUri,
            originalStickerUri = sticker.originalUri,
            isBackgroundRemoved = sticker.isBackgroundRemoved,
            rotationDegrees = sticker.rotationDegrees,
            flipHorizontal = sticker.flipHorizontal,
            flipVertical = sticker.flipVertical,
            stickerOffset = sticker.offset,
            postcardSize = postcardSize,
            stickerSize = stickerSize,
            edgeStyle = sticker.renderedEdgeStyle(),
            edgeSeed = sticker.edgeSeed
        )
    }
}

internal fun createSealOverlayForExport(
    type: SealType,
    colorArgb: Long,
    rotationDegrees: Float,
    sealOffset: Offset?,
    postcardSize: IntSize,
    sealSize: IntSize,
    minimumVisibleEdgePx: Float,
    capturedAtMillis: Long?,
    inkSeed: Long
): PostcardImageExporter.SealOverlay? {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0 ||
        sealSize.width <= 0 ||
        sealSize.height <= 0
    ) {
        return null
    }

    // 도장은 미리보기 드래그 종료 시점과 같은 최소 가시 영역 정책을 쓴다 —
    // 화면에서 허용된 가장자리 걸침을 Export가 안쪽으로 다시 밀어넣지 않도록,
    // 스티커용 clampStickerOffset이 아니라 도장 전용 함수를 그대로 재사용한다.
    val resolvedOffset =
        correctSealOffsetForMinimumVisibility(
            offset =
                sealOffset
                    ?: centeredStickerOffset(
                        postcardSize = postcardSize,
                        stickerSize = sealSize
                    ),
            sealSize = sealSize,
            rotationDegrees = rotationDegrees,
            postcardSize = postcardSize,
            minimumVisibleEdgePx = minimumVisibleEdgePx
        )

    return PostcardImageExporter.SealOverlay(
        type = type.name,
        // 가장자리 걸침을 표현해야 하므로 [0,1]로 재클램프하지 않는다 —
        // correctSealOffsetForMinimumVisibility가 이미 안전한 범위로 보정했다.
        normalizedX =
            resolvedOffset.x / postcardSize.width.toFloat(),
        normalizedY =
            resolvedOffset.y / postcardSize.height.toFloat(),
        sizeRatio =
            sealSize.width.toFloat() /
                    postcardSize.width.toFloat(),
        rotationDegrees = rotationDegrees,
        colorArgb = colorArgb,
        capturedAtMillis = capturedAtMillis,
        inkSeed = inkSeed
    )
}

/**
 * sealSizes[id] 측정값이 아직 없어도(방금 추가한 도장 등) 조용히 건너뛰지
 * 않고 computeFallbackOverlaySize로 계산한 크기를 사용한다 — 미리보기와 같은
 * 공식(SEAL_BASE_SIZE * seal.scale)이라 실질적으로 동일한 결과다.
 */
internal fun createSealOverlaysForExport(
    photoSeals: List<PostcardSealItem>,
    postcardSize: IntSize,
    sealSizes: Map<String, IntSize>,
    baseSealPx: Float,
    minimumVisibleEdgePx: Float,
    capturedAtMillis: Long?
): List<PostcardImageExporter.SealOverlay> {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0
    ) {
        return emptyList()
    }

    return photoSeals.mapNotNull { seal ->
        val sealSize =
            sealSizes[seal.id]
                ?: computeFallbackOverlaySize(
                    basePx = baseSealPx,
                    scale = seal.scale
                )

        createSealOverlayForExport(
            type = seal.type,
            colorArgb = seal.colorArgb,
            minimumVisibleEdgePx = minimumVisibleEdgePx,
            rotationDegrees = seal.rotationDegrees,
            sealOffset = seal.offset,
            postcardSize = postcardSize,
            sealSize = sealSize,
            capturedAtMillis = capturedAtMillis,
            // 화면(SealPreviewContent)도 같은 seal.id로 결손 지도를 만든다.
            inkSeed = sealInkSeed(seal.id)
        )
    }
}

/**
 * fontSizeRatio는 다른 오버레이의 sizeRatio(박스 너비 비율)와 다르게
 * "글자 크기 자체"의 postcard 너비 대비 비율이다 — 문자열 길이마다 박스
 * 가로세로 비율이 제각각이라, 화면과 export 양쪽에서 동일한 fontSizePx로
 * 각자 다시 측정해 그려야(PostcardImageExporter.drawTextStickerOverlay와
 * TextStickerContent가 같은 절차) 두 렌더 결과가 어긋나지 않는다.
 */
internal fun createTextStickerOverlayForExport(
    text: String,
    colorArgb: Long,
    rotationDegrees: Float,
    textStickerOffset: Offset?,
    postcardSize: IntSize,
    textStickerSize: IntSize,
    fontSizePx: Float,
    outlineColorArgb: Long = DEFAULT_TEXT_STICKER_OUTLINE_COLOR_ARGB
): PostcardImageExporter.TextStickerOverlay? {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0 ||
        textStickerSize.width <= 0 ||
        textStickerSize.height <= 0 ||
        fontSizePx <= 0f
    ) {
        return null
    }

    val resolvedOffset =
        clampStickerOffset(
            offset =
                textStickerOffset
                    ?: centeredStickerOffset(
                        postcardSize = postcardSize,
                        stickerSize = textStickerSize
                    ),
            postcardSize = postcardSize,
            stickerSize = textStickerSize
        )

    return PostcardImageExporter.TextStickerOverlay(
        text = text,
        colorArgb = colorArgb,
        rotationDegrees = rotationDegrees,
        normalizedX =
            (resolvedOffset.x /
                    postcardSize.width.toFloat())
                .coerceIn(0f, 1f),
        normalizedY =
            (resolvedOffset.y /
                    postcardSize.height.toFloat())
                .coerceIn(0f, 1f),
        fontSizeRatio =
            fontSizePx / postcardSize.width.toFloat(),
        outlineColorArgb = outlineColorArgb
    )
}

/**
 * 아직 크기가 측정되지 않은 텍스트 스티커(방금 추가한 직후 등)는 이번
 * export에서 건너뛴다 — 사진/도장과 달리 문자열마다 폭이 전혀 달라 하나의
 * 고정 fallback 크기로 대체할 수 없고, export는 항상 사용자가 이미 화면에서
 * 한 번 이상 본 뒤에 실행하는 동작이라 이 경로에 도달할 일이 실질적으로 없다.
 */
internal fun createTextStickerOverlaysForExport(
    textStickers: List<TextStickerItem>,
    postcardSize: IntSize,
    textStickerSizes: Map<String, IntSize>,
    baseFontSizePx: Float
): List<PostcardImageExporter.TextStickerOverlay> {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0
    ) {
        return emptyList()
    }

    return textStickers.mapNotNull { textSticker ->
        val size =
            textStickerSizes[textSticker.id]
                ?: return@mapNotNull null

        createTextStickerOverlayForExport(
            text = textSticker.text,
            colorArgb = textSticker.colorArgb,
            rotationDegrees = textSticker.rotationDegrees,
            textStickerOffset = textSticker.offset,
            postcardSize = postcardSize,
            textStickerSize = size,
            fontSizePx = baseFontSizePx * textSticker.scale,
            outlineColorArgb = textSticker.outlineColorArgb
        )
    }
}

/**
 * 라벨은 텍스트 스티커와 같은 이유로 폭이 아니라 fontSizeRatio를 넘긴다 —
 * 화면과 export가 같은 LabelStickerRenderer로 폭을 각자 계산하므로, 미리
 * 잰 값을 실어 보내는 것보다 규칙 하나를 공유하는 편이 어긋날 여지가 없다.
 */
internal fun createLabelStickerOverlayForExport(
    text: String,
    style: LabelTapeStyle,
    rotationDegrees: Float,
    labelStickerOffset: Offset?,
    postcardSize: IntSize,
    labelStickerSize: IntSize,
    fontSizePx: Float,
    customTapeColorArgb: Long? = null
): PostcardImageExporter.LabelStickerOverlay? {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0 ||
        labelStickerSize.width <= 0 ||
        labelStickerSize.height <= 0 ||
        fontSizePx <= 0f
    ) {
        return null
    }

    val resolvedOffset =
        clampStickerOffset(
            offset =
                labelStickerOffset
                    ?: centeredStickerOffset(
                        postcardSize = postcardSize,
                        stickerSize = labelStickerSize
                    ),
            postcardSize = postcardSize,
            stickerSize = labelStickerSize
        )

    return PostcardImageExporter.LabelStickerOverlay(
        text = text,
        style = style,
        rotationDegrees = rotationDegrees,
        normalizedX =
            (resolvedOffset.x /
                    postcardSize.width.toFloat())
                .coerceIn(0f, 1f),
        normalizedY =
            (resolvedOffset.y /
                    postcardSize.height.toFloat())
                .coerceIn(0f, 1f),
        fontSizeRatio =
            fontSizePx / postcardSize.width.toFloat(),
        customTapeColorArgb = customTapeColorArgb
    )
}

/**
 * 아직 크기가 측정되지 않은 라벨(방금 뽑은 직후 등)은 이번 export에서
 * 건너뛴다 — 텍스트 스티커와 같은 이유이며, export는 항상 사용자가 이미 화면에서
 * 한 번 이상 본 뒤에 실행하는 동작이라 이 경로에 도달할 일이 실질적으로 없다.
 */
internal fun createLabelStickerOverlaysForExport(
    labelStickers: List<LabelStickerItem>,
    postcardSize: IntSize,
    labelStickerSizes: Map<String, IntSize>,
    baseFontSizePx: Float
): List<PostcardImageExporter.LabelStickerOverlay> {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0
    ) {
        return emptyList()
    }

    return labelStickers.mapNotNull { labelSticker ->
        val size =
            labelStickerSizes[labelSticker.id]
                ?: return@mapNotNull null

        createLabelStickerOverlayForExport(
            text = labelSticker.text,
            style = labelSticker.style,
            rotationDegrees = labelSticker.rotationDegrees,
            labelStickerOffset = labelSticker.offset,
            postcardSize = postcardSize,
            labelStickerSize = size,
            fontSizePx = baseFontSizePx * labelSticker.scale,
            customTapeColorArgb = labelSticker.customTapeColorArgb
        )
    }
}

/**
 * 마스킹테이프는 사진 스티커·텍스트 스티커와 같이 가장자리 걸침을 허용하지
 * 않는다(clampStickerOffset) — 도장과 달리 우편 소인처럼 걸쳐 보일 이유가
 * 없는 장식 재료라 항상 엽서 안쪽에 완전히 들어오게 한다.
 */
internal fun createMaskingTapeOverlayForExport(
    tape: MaskingTapeItem,
    postcardSize: IntSize,
    tapeSize: IntSize
): PostcardImageExporter.MaskingTapeOverlay? {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0 ||
        tapeSize.width <= 0 ||
        tapeSize.height <= 0
    ) {
        return null
    }

    val resolvedOffset =
        clampStickerOffset(
            offset =
                tape.offset
                    ?: centeredStickerOffset(
                        postcardSize = postcardSize,
                        stickerSize = tapeSize
                    ),
            postcardSize = postcardSize,
            stickerSize = tapeSize
        )

    return PostcardImageExporter.MaskingTapeOverlay(
        normalizedX =
            (resolvedOffset.x /
                    postcardSize.width.toFloat())
                .coerceIn(0f, 1f),
        normalizedY =
            (resolvedOffset.y /
                    postcardSize.height.toFloat())
                .coerceIn(0f, 1f),
        widthRatio =
            tapeSize.width.toFloat() /
                    postcardSize.width.toFloat(),
        heightRatio =
            tapeSize.height.toFloat() /
                    postcardSize.width.toFloat(),
        rotationDegrees = tape.rotationDegrees,
        edgeStyle = tape.edgeStyle,
        baseColorArgb = tape.effectiveBaseColorArgb(),
        patternColorArgb = tape.effectivePatternColorArgb(),
        patternKind = tape.effectivePatternKind(),
        alpha = tape.style.alpha,
        isPhoto = tape.style == MaskingTapeStyle.PHOTO,
        photoUri = tape.photoUri
    )
}

/**
 * maskingTapeSizes[id] 측정값이 아직 없어도(방금 추가한 테이프 등) 조용히
 * 건너뛰지 않고 computeFallbackOverlaySize로 계산한 크기를 사용한다 —
 * 미리보기와 같은 공식(MASKING_TAPE_BASE_WIDTH * tape.scale * tape.lengthScale,
 * MASKING_TAPE_BASE_HEIGHT * tape.scale * tape.thicknessScale)이라 실질적으로
 * 동일한 결과다.
 */
internal fun createMaskingTapeOverlaysForExport(
    maskingTapes: List<MaskingTapeItem>,
    postcardSize: IntSize,
    maskingTapeSizes: Map<String, IntSize>,
    baseMaskingTapeWidthPx: Float,
    baseMaskingTapeHeightPx: Float
): List<PostcardImageExporter.MaskingTapeOverlay> {
    if (
        postcardSize.width <= 0 ||
        postcardSize.height <= 0
    ) {
        return emptyList()
    }

    return maskingTapes.mapNotNull { tape ->
        val tapeSize =
            maskingTapeSizes[tape.id]
                ?: computeFallbackOverlaySize(
                    basePxWidth = baseMaskingTapeWidthPx * tape.lengthScale,
                    basePxHeight = baseMaskingTapeHeightPx * tape.thicknessScale,
                    scale = tape.scale
                )

        createMaskingTapeOverlayForExport(
            tape = tape,
            postcardSize = postcardSize,
            tapeSize = tapeSize
        )
    }
}

/**
 * 공유와 갤러리 저장이 같은 앞면 오버레이를 쓰도록 5종 조립을 한 곳에 모은다.
 * 종류별 규칙(도장 가장자리 걸침, 글·라벨의 미측정 건너뛰기 등)은 각 함수가 그대로 맡는다.
 */
internal fun createFrontOverlaysForExport(
    postcardSize: IntSize,
    photoStickers: List<PhotoStickerItem>,
    stickerSizes: Map<String, IntSize>,
    baseStickerPx: Float,
    photoSeals: List<PostcardSealItem>,
    sealSizes: Map<String, IntSize>,
    baseSealPx: Float,
    sealMinVisibleEdgePx: Float,
    capturedAtMillis: Long?,
    textStickers: List<TextStickerItem>,
    textStickerSizes: Map<String, IntSize>,
    baseTextStickerFontPx: Float,
    maskingTapes: List<MaskingTapeItem>,
    maskingTapeSizes: Map<String, IntSize>,
    baseMaskingTapeWidthPx: Float,
    baseMaskingTapeHeightPx: Float,
    labelStickers: List<LabelStickerItem>,
    labelStickerSizes: Map<String, IntSize>,
    baseLabelStickerFontPx: Float
): PostcardImageExporter.FrontOverlays =
    PostcardImageExporter.FrontOverlays(
        stickers =
            createStickerOverlaysForExport(
                photoStickers = photoStickers,
                postcardSize = postcardSize,
                stickerSizes = stickerSizes,
                baseStickerPx = baseStickerPx
            ),
        seals =
            createSealOverlaysForExport(
                photoSeals = photoSeals,
                postcardSize = postcardSize,
                sealSizes = sealSizes,
                baseSealPx = baseSealPx,
                minimumVisibleEdgePx = sealMinVisibleEdgePx,
                capturedAtMillis = capturedAtMillis
            ),
        textStickers =
            createTextStickerOverlaysForExport(
                textStickers = textStickers,
                postcardSize = postcardSize,
                textStickerSizes = textStickerSizes,
                baseFontSizePx = baseTextStickerFontPx
            ),
        maskingTapes =
            createMaskingTapeOverlaysForExport(
                maskingTapes = maskingTapes,
                postcardSize = postcardSize,
                maskingTapeSizes = maskingTapeSizes,
                baseMaskingTapeWidthPx = baseMaskingTapeWidthPx,
                baseMaskingTapeHeightPx = baseMaskingTapeHeightPx
            ),
        labelStickers =
            createLabelStickerOverlaysForExport(
                labelStickers = labelStickers,
                postcardSize = postcardSize,
                labelStickerSizes = labelStickerSizes,
                baseFontSizePx = baseLabelStickerFontPx
            )
    )
