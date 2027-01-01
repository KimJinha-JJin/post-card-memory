package com.postcardmemory.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.utils.DEFAULT_BORDER_INTENSITY
import com.postcardmemory.utils.DEFAULT_BORDER_STYLE
import com.postcardmemory.utils.DEFAULT_BORDER_TONE
import com.postcardmemory.utils.HandDrawnPatternLayerCache
import com.postcardmemory.utils.PostcardBorderLayerCache
import com.postcardmemory.utils.PostcardRenderSpec
import com.postcardmemory.utils.ResolvedHandDrawnPattern
import java.io.File
import kotlin.math.max
import kotlin.math.sqrt

@Composable
internal fun PostcardPreviewContent(
    imagePath: String,
    message: String,
    backgroundColorArgb: Long,
    backgroundPattern: String,
    messageFont: String,
    layoutStyle: String,
    capturedAt: Long,
    dateFormat: String,
    messageTextScale: Float = 1f,
    dateTextScale: Float = 1f,
    backgroundPatternDensity: Float = 1f,
    stampPhotoScale: Float = 1f,
    polaroidPhotoScale: Float = 1f,
    photoEdgeBlur: Float = 0f,
    stampPhotoOffsetX: Float = 0f,
    stampPhotoOffsetY: Float = 0f,
    polaroidPhotoOffsetX: Float = 0f,
    polaroidPhotoOffsetY: Float = 0f,
    tapedFilmPhotoOffsetX: Float = 0f,
    tapedFilmPhotoOffsetY: Float = 0f,
    stampPhotoZoom: Float = 1f,
    polaroidPhotoZoom: Float = 1f,
    tapedFilmPhotoZoom: Float = 1f,
    // 157일차 I: 확정 무늬가 HAND:<해시>일 때 그 무늬 내용(해시가 다르면 렌더러가 쓰지 않는다).
    handDrawnPattern: ResolvedHandDrawnPattern? = null,
    // 178일차: 앞면 보더 6종 및 4단계 세공 강도.
    borderStyle: String = DEFAULT_BORDER_STYLE,
    borderTone: String = DEFAULT_BORDER_TONE,
    borderIntensity: String = DEFAULT_BORDER_INTENSITY
) {
    // 엽서 미리보기 전용 무늬·보더 층 캐시(견본 캐시와 분리). 엽서 전환·화면 종료 시 참조를 해제한다.
    val handDrawnLayerCache = remember { HandDrawnPatternLayerCache(2) }
    val borderLayerCache = remember(imagePath) { PostcardBorderLayerCache(maxEntries = 4) }
    DisposableEffect(borderLayerCache) {
        onDispose { borderLayerCache.clear() }
    }
    val sourceBitmap =
        remember(imagePath) {
            runCatching {
                PostcardRenderSpec.decodeSourceBitmap(
                    File(imagePath)
                )
            }.getOrNull()
        }

    DisposableEffect(sourceBitmap) {
        onDispose {
            if (
                sourceBitmap != null &&
                !sourceBitmap.isRecycled
            ) {
                sourceBitmap.recycle()
            }
        }
    }

    Canvas(
        modifier = Modifier.fillMaxSize()
    ) {
        val bitmap =
            sourceBitmap ?: return@Canvas

        drawIntoCanvas { composeCanvas ->
            PostcardRenderSpec.drawBaseContent(
                canvas = composeCanvas.nativeCanvas,
                sourceBitmap = bitmap,
                backgroundColorArgb = backgroundColorArgb,
                backgroundPattern = backgroundPattern,
                message = message,
                messageFont = messageFont,
                layoutStyle = layoutStyle,
                capturedAt = capturedAt,
                dateFormat = dateFormat,
                targetSize = size.width,
                messageTextScale = messageTextScale,
                dateTextScale = dateTextScale,
                backgroundPatternDensity = backgroundPatternDensity,
                stampPhotoScale = stampPhotoScale,
                polaroidPhotoScale = polaroidPhotoScale,
                photoEdgeBlur = photoEdgeBlur,
                stampPhotoOffsetX = stampPhotoOffsetX,
                stampPhotoOffsetY = stampPhotoOffsetY,
                polaroidPhotoOffsetX = polaroidPhotoOffsetX,
                polaroidPhotoOffsetY = polaroidPhotoOffsetY,
                tapedFilmPhotoOffsetX = tapedFilmPhotoOffsetX,
                tapedFilmPhotoOffsetY = tapedFilmPhotoOffsetY,
                stampPhotoZoom = stampPhotoZoom,
                polaroidPhotoZoom = polaroidPhotoZoom,
                tapedFilmPhotoZoom = tapedFilmPhotoZoom,
                handDrawnPattern = handDrawnPattern,
                handDrawnLayerCache = handDrawnLayerCache,
                borderStyle = borderStyle,
                borderTone = borderTone,
                borderIntensity = borderIntensity,
                borderLayerCache = borderLayerCache
            )
        }
    }
}

/**
 * 앞↔뒤 page-turn: 카드를 회전시키는 대신 오른쪽 아래 모서리에서 왼쪽 위로 이어지는
 * 대각선을 따라 이미 넘어간 삼각형이 커지는 clip으로 두 면을 합성하고, 넘어가는 면 위에
 * 접힘선에 반사한 종이 날개([drawCornerFoldFlap])를 얹는다.
 */
@Composable
internal fun PostcardFlipCanvasFrame(
    widthFraction: Float,
    isBackFace: Boolean,
    flipRotationDegrees: Float,
    isFlipAnimating: Boolean,
    frontBackgroundColorArgb: Long,
    frontContent: @Composable BoxScope.() -> Unit,
    backContent: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = Modifier.fillMaxWidth(widthFraction)
    ) {
        if (!isBackFace || isFlipAnimating) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .drawWithContent {
                        val legProgress = if (isBackFace) {
                            (flipRotationDegrees / 180f).coerceIn(0f, 1f)
                        } else {
                            1f - (flipRotationDegrees / 180f).coerceIn(0f, 1f)
                        }
                        val foldPath = cornerFoldClipPath(
                            size = size,
                            revealProgress = legProgress,
                            revealed = !isBackFace
                        )
                        clipPath(foldPath) {
                            this@drawWithContent.drawContent()
                        }
                        if (isFlipAnimating) {
                            drawCornerFoldCreaseShade(
                                revealProgress = legProgress,
                                revealed = !isBackFace,
                                bandWidthPx = 24f * density
                            )
                            if (isBackFace) {
                                // 앞면이 넘어가는 중: 날개에 보이는 건 뒷면 종이.
                                drawCornerFoldFlap(
                                    revealProgress = legProgress,
                                    flapPaperColor = PaperSurface,
                                    curlShadePx = 40f * density
                                )
                            }
                        }
                    }
                    .clip(RectangleShape)
                    .then(modifier),
                content = frontContent
            )
        }
        if (isBackFace || isFlipAnimating) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .drawWithContent {
                        val legProgress = if (isBackFace) {
                            (flipRotationDegrees / 180f).coerceIn(0f, 1f)
                        } else {
                            1f - (flipRotationDegrees / 180f).coerceIn(0f, 1f)
                        }
                        val foldPath = cornerFoldClipPath(
                            size = size,
                            revealProgress = legProgress,
                            revealed = isBackFace
                        )
                        clipPath(foldPath) {
                            this@drawWithContent.drawContent()
                        }
                        if (isFlipAnimating) {
                            drawCornerFoldCreaseShade(
                                revealProgress = legProgress,
                                revealed = isBackFace,
                                bandWidthPx = 24f * density
                            )
                            if (!isBackFace) {
                                // 뒷면이 넘어가는 중: 날개에 보이는 건 앞면 종이색.
                                drawCornerFoldFlap(
                                    revealProgress = legProgress,
                                    flapPaperColor = Color(frontBackgroundColorArgb),
                                    curlShadePx = 40f * density
                                )
                            }
                        }
                    }
                    .clip(RectangleShape),
                content = backContent
            )
        }
    }
}

/**
 * 앞↔뒤 page-turn 접힘선의 위치와 방향. 오른쪽 아래 모서리(anchor, 종이
 * dog-ear 관용구가 흔히 쓰이는 자리)에서 왼쪽 위 모서리(opposite)로 이어지는
 * 대각선 위를 진행률만큼 이동하는 한 점(point)과, 그 대각선 방향
 * (alongDiagonal) · 대각선에 수직인 접힘선 방향(perpendicular).
 */
private data class CornerFoldCrease(
    val point: Offset,
    val alongDiagonal: Offset,
    val perpendicular: Offset
)

private fun cornerFoldCrease(size: Size, revealProgress: Float): CornerFoldCrease? {
    val anchor = Offset(size.width, size.height)
    val opposite = Offset(0f, 0f)
    val diagonal = opposite - anchor
    val diagonalLength = sqrt(diagonal.x * diagonal.x + diagonal.y * diagonal.y)
    if (diagonalLength <= 0f) {
        return null
    }
    val diagonalDir = Offset(diagonal.x / diagonalLength, diagonal.y / diagonalLength)
    val perpDir = Offset(-diagonalDir.y, diagonalDir.x)
    val progress = revealProgress.coerceIn(0f, 1f)
    return CornerFoldCrease(
        point = anchor + diagonal * progress,
        alongDiagonal = diagonalDir,
        perpendicular = perpDir
    )
}

private fun halfPlaneQuad(crease: CornerFoldCrease, size: Size, towardAnchor: Boolean): Path {
    val big = 4f * max(size.width, size.height) + 1f
    val sign = if (towardAnchor) -1f else 1f
    val q1 = crease.point + crease.perpendicular * big
    val q2 = crease.point - crease.perpendicular * big
    val q3 = q2 + crease.alongDiagonal * (sign * big)
    val q4 = q1 + crease.alongDiagonal * (sign * big)
    return Path().apply {
        moveTo(q1.x, q1.y)
        lineTo(q2.x, q2.y)
        lineTo(q3.x, q3.y)
        lineTo(q4.x, q4.y)
        close()
    }
}

/**
 * 접힘선 기준으로 정사각형을 "이미 넘어간 쪽"(revealed)과 "아직 안 넘어간
 * 쪽"(remaining=!revealed)으로 나눈다. 손가락으로 모서리를 잡고 대각선으로
 * 넘기면 생기는 삼각형이 점점 커지는 모양을 흉내내기 위함 — 단순 반투명
 * crossfade나 중앙축 3D 회전과는 다른, Path 기반 2D 클리핑이다.
 */
private fun cornerFoldClipPath(
    size: Size,
    revealProgress: Float,
    revealed: Boolean
): Path {
    val square = Path().apply {
        addRect(Rect(0f, 0f, size.width, size.height))
    }
    val progress = revealProgress.coerceIn(0f, 1f)
    if (progress <= 0f) {
        return if (revealed) Path() else square
    }
    if (progress >= 1f) {
        return if (revealed) square else Path()
    }
    val crease = cornerFoldCrease(size, progress) ?: return if (revealed) Path() else square
    val halfPlaneFromAnchor = halfPlaneQuad(crease, size, towardAnchor = true)
    val result = Path()
    result.op(
        square,
        halfPlaneFromAnchor,
        if (revealed) PathOperation.Intersect else PathOperation.Difference
    )
    return result
}

/**
 * 접힘선 바로 옆, 방금 드러난 면(revealed) 쪽에 접혀 올라간 종이가 드리우는
 * 옅은 그림자를 얹는다. remaining 쪽 접힘선 옆은 [drawCornerFoldFlap]의 종이
 * 날개가 덮으므로 따로 그리지 않는다. 이게 없으면 단순 대각선 wipe처럼 보인다.
 */
private fun DrawScope.drawCornerFoldCreaseShade(
    revealProgress: Float,
    revealed: Boolean,
    bandWidthPx: Float
) {
    val progress = revealProgress.coerceIn(0f, 1f)
    if (!revealed || progress <= 0f || progress >= 1f || bandWidthPx <= 0f) {
        return
    }
    val crease = cornerFoldCrease(size, progress) ?: return
    val square = Path().apply {
        addRect(Rect(0f, 0f, size.width, size.height))
    }
    val sign = if (revealed) -1f else 1f
    val farPoint = crease.point + crease.alongDiagonal * (sign * bandWidthPx)
    val nearEdgeQuad = Path().apply {
        val q1 = crease.point + crease.perpendicular * (2f * max(size.width, size.height))
        val q2 = crease.point - crease.perpendicular * (2f * max(size.width, size.height))
        val q3 = farPoint - crease.perpendicular * (2f * max(size.width, size.height))
        val q4 = farPoint + crease.perpendicular * (2f * max(size.width, size.height))
        moveTo(q1.x, q1.y)
        lineTo(q2.x, q2.y)
        lineTo(q3.x, q3.y)
        lineTo(q4.x, q4.y)
        close()
    }
    val bandPath = Path().apply {
        op(square, nearEdgeQuad, PathOperation.Intersect)
    }
    drawPath(
        path = bandPath,
        brush = Brush.linearGradient(
            colors = listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent),
            start = crease.point,
            end = farPoint
        )
    )
}

/**
 * 넘어가는 면(remaining)의 모서리 부분이 접힘선을 따라 접혀 올라간 종이 날개.
 * 방문 달력 Page Curl처럼 같은 인쇄면을 접힘선에 반사해 다시 그리고 그 위를
 * 반대쪽 면의 종이색으로 덮어, 앞뒤가 한 장의 종이로 이어져 보이게 한다.
 * 비트맵 캡처 없이 live 콘텐츠를 한 번 더 replay할 뿐이고, 날개는 엽서
 * 사각형 밖으로 나가지 않는다(후반부엔 남은 면 전체를 덮으며 줄어든다).
 */
private fun ContentDrawScope.drawCornerFoldFlap(
    revealProgress: Float,
    flapPaperColor: Color,
    curlShadePx: Float
) {
    val progress = revealProgress.coerceIn(0f, 1f)
    if (progress <= 0f || progress >= 1f) {
        return
    }
    val crease = cornerFoldCrease(size, progress) ?: return
    val lifted = cornerFoldClipPath(size, progress, revealed = true)
    val reflection = Matrix().apply {
        setCreaseReflection(crease.point, crease.alongDiagonal)
    }
    val flap = Path().apply {
        addPath(lifted)
        transform(reflection)
    }
    clipRect(0f, 0f, size.width, size.height) {
        withTransform({ transform(reflection) }) {
            clipPath(lifted) {
                this@drawCornerFoldFlap.drawContent()
                drawRect(flapPaperColor.copy(alpha = 0.955f))
            }
        }
        clipPath(flap) {
            // 접힘선 쪽은 종이가 둥글게 말려 빛을 덜 받고, 날개 끝으로 갈수록 평평해진다.
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.10f), Color.Transparent),
                    start = crease.point,
                    end = crease.point + crease.alongDiagonal * curlShadePx
                )
            )
        }
        drawPath(
            path = flap,
            color = Color.Black.copy(alpha = 0.10f),
            style = Stroke(width = density)
        )
    }
}
