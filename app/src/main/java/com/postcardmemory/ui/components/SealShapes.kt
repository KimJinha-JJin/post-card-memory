package com.postcardmemory.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.postcardmemory.R
import com.postcardmemory.ui.detail.SealType
import com.postcardmemory.utils.SealInkWearRenderer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 미니 스탬프(고양이 발바닥 등)는 벡터/Path 대신 res/drawable 이미지를 틴트해서 그린다. */
internal fun sealImageRes(type: SealType): Int? =
    when (type) {
        SealType.DOG_PAW -> R.drawable.seal_dog_paw
        SealType.PIGEON_TRACK -> R.drawable.seal_pigeon_track
        SealType.HEART -> R.drawable.seal_heart
        SealType.STAR_STAMP -> R.drawable.seal_star
        else -> null
    }

/**
 * 원형 소인 안 날짜 글자 크기(내부 원 반지름 대비). 엽서에 찍히는 도장의
 * 기존 비율이며 저장본 exporter(PostcardImageExporter)도 같은 값을 쓴다 —
 * 이 기본값을 바꾸면 이미 저장된 엽서의 소인 모양까지 달라지므로 바꾸지
 * 않는다. 엽서가 아닌 화면(인트로 방문 소인 등)에서 더 작은 글자가 필요하면
 * 기본값을 건드리지 말고 [SealPreviewContent]에 다른 비율을 넘긴다.
 */
internal const val SEAL_POSTMARK_DATE_TEXT_RATIO = 0.42f

/**
 * 도장 종류에 맞는 모양을 정사각형 영역 안에 그린다. 미리보기 전용(저장본은 PostcardImageExporter에서 별도로 그림).
 *
 * [inkEraseMask]를 주면 도형을 별도 레이어에 그린 뒤 [SealInkWearRenderer]로
 * 잉크 결손을 지워, 종이에 눌려 찍힌 흔적처럼 보이게 한다 — export도 같은
 * 렌더러·같은 결손 지도(도장 id 기반)를 쓴다. 엽서 위 도장만 넘기고, 패널 아이콘·
 * 다이얼로그·인트로 소인처럼 UI 아이콘으로 쓰는 곳은 null(기존 매끈한 모양)로 둔다.
 */
@Composable
fun SealPreviewContent(
    type: SealType,
    color: Color,
    capturedAtMillis: Long? = null,
    dateTextRatio: Float = SEAL_POSTMARK_DATE_TEXT_RATIO,
    modifier: Modifier = Modifier,
    inkEraseMask: Bitmap? = null
) {
    SealShapeContent(
        type = type,
        color = color,
        capturedAtMillis = capturedAtMillis,
        dateTextRatio = dateTextRatio,
        modifier =
            if (inkEraseMask == null) {
                modifier
            } else {
                modifier
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        val side = size.minDimension
                        drawIntoCanvas { canvas ->
                            SealInkWearRenderer.erase(
                                canvas = canvas.nativeCanvas,
                                eraseMask = inkEraseMask,
                                left = (size.width - side) / 2f,
                                top = (size.height - side) / 2f,
                                side = side
                            )
                        }
                    }
            }
    )
}

@Composable
private fun SealShapeContent(
    type: SealType,
    color: Color,
    capturedAtMillis: Long?,
    dateTextRatio: Float,
    modifier: Modifier
) {
    val imageRes = sealImageRes(type)

    if (imageRes != null) {
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(color),
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
        return
    }

    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.035f

        when (type) {
            SealType.CIRCLE_POSTMARK ->
                drawCirclePostmark(
                    color,
                    strokeWidth,
                    capturedAtMillis,
                    dateTextRatio
                )

            SealType.WAVE_CANCEL ->
                drawWaveCancel(color, strokeWidth)

            SealType.AIR_MAIL ->
                drawAirMail(color, strokeWidth)

            SealType.STAR ->
                drawSealStar(color, strokeWidth)

            else -> Unit
        }
    }
}

private fun DrawScope.drawCirclePostmark(
    color: Color,
    strokeWidth: Float,
    capturedAtMillis: Long?,
    dateTextRatio: Float = SEAL_POSTMARK_DATE_TEXT_RATIO
) {
    val outerRadius = size.minDimension / 2f - strokeWidth
    val innerRadius = outerRadius * 0.72f
    val center = Offset(size.width / 2f, size.height / 2f)

    drawCircle(
        color = color,
        radius = outerRadius,
        center = center,
        style = Stroke(width = strokeWidth)
    )

    drawCircle(
        color = color,
        radius = innerRadius,
        center = center,
        style = Stroke(width = strokeWidth * 0.7f)
    )

    val tickCount = 16
    for (i in 0 until tickCount) {
        val angle = (2 * PI * i / tickCount).toFloat()
        val fromRadius = outerRadius * 0.86f
        val toRadius = outerRadius * 0.96f

        drawLine(
            color = color,
            start = Offset(
                center.x + fromRadius * cos(angle),
                center.y + fromRadius * sin(angle)
            ),
            end = Offset(
                center.x + toRadius * cos(angle),
                center.y + toRadius * sin(angle)
            ),
            strokeWidth = strokeWidth * 0.6f
        )
    }

    if (capturedAtMillis != null) {
        drawIntoCanvas { canvas ->
            val paint = Paint().apply {
                isAntiAlias = true
                this.color = color.toArgbInt()
                typeface = Typeface.create(
                    Typeface.SANS_SERIF,
                    Typeface.BOLD
                )
                textSize = innerRadius * dateTextRatio
                textAlign = Paint.Align.CENTER
            }

            val dateText =
                PostcardDateFormat.formatIso(capturedAtMillis)

            val textY =
                center.y -
                        (paint.descent() + paint.ascent()) / 2f

            canvas.nativeCanvas.drawText(
                dateText,
                center.x,
                textY,
                paint
            )
        }
    }
}

private fun DrawScope.drawWaveCancel(
    color: Color,
    strokeWidth: Float
) {
    val lineCount = 4
    val waveHeight = size.height * 0.08f
    val waveWidth = size.width * 0.22f
    val spacing = size.height / (lineCount + 1)

    for (lineIndex in 1..lineCount) {
        val y = spacing * lineIndex
        val path = Path()
        path.moveTo(0f, y)

        var x = 0f
        var up = true
        while (x < size.width) {
            val nextX = (x + waveWidth).coerceAtMost(size.width)
            path.quadraticTo(
                x + waveWidth / 2f,
                y + if (up) -waveHeight else waveHeight,
                nextX,
                y
            )
            x = nextX
            up = !up
        }

        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth)
        )
    }
}

private fun DrawScope.drawAirMail(
    color: Color,
    strokeWidth: Float
) {
    val inset = strokeWidth
    val cornerRadius = size.minDimension * 0.12f

    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(
            size.width - inset * 2,
            size.height - inset * 2
        ),
        cornerRadius = CornerRadius(cornerRadius, cornerRadius),
        style = Stroke(width = strokeWidth)
    )

    drawIntoCanvas { canvas ->
        val paint = Paint().apply {
            isAntiAlias = true
            this.color = color.toArgbInt()
            typeface = Typeface.create(
                Typeface.SANS_SERIF,
                Typeface.BOLD
            )
            textSize = size.height * 0.24f
            textAlign = Paint.Align.CENTER
        }

        val textY =
            size.height / 2f -
                    (paint.descent() + paint.ascent()) / 2f

        canvas.nativeCanvas.drawText(
            "AIR MAIL",
            size.width / 2f,
            textY,
            paint
        )
    }
}

private fun DrawScope.drawSealStar(
    color: Color,
    strokeWidth: Float
) {
    val outerRadius = size.minDimension / 2f - strokeWidth
    val center = Offset(size.width / 2f, size.height / 2f)

    drawCircle(
        color = color,
        radius = outerRadius,
        center = center,
        style = Stroke(width = strokeWidth)
    )

    val starOuterRadius = outerRadius * 0.72f
    val starInnerRadius = starOuterRadius * 0.42f
    val points = 5
    val path = Path()

    for (i in 0 until points * 2) {
        val radius = if (i % 2 == 0) starOuterRadius else starInnerRadius
        val angle = (PI / points * i - PI / 2).toFloat()
        val x = center.x + radius * cos(angle)
        val y = center.y + radius * sin(angle)

        if (i == 0) {
            path.moveTo(x, y)
        } else {
            path.lineTo(x, y)
        }
    }
    path.close()

    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth * 0.8f)
    )
}

private fun Color.toArgbInt(): Int {
    return android.graphics.Color.argb(
        (alpha * 255f).toInt(),
        (red * 255f).toInt(),
        (green * 255f).toInt(),
        (blue * 255f).toInt()
    )
}
