package com.postcardmemory.ui.gallery

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlin.math.max

/*
 * 180일차 게이트 A 확정 디자인: S3-A · 크림 법랑 창문 저울 (Balanced · Android 권장 후보).
 *
 * - 동심 아치 돔 크림 법랑 본체 + 새틴 샴페인 황동 2단 창틀 + 장수 중심 눈금(상단 텍스트 제거)
 *   + 비대칭 테이퍼 적동 지침 + 2겹 입체 코일 스프링 + 곡면 테이퍼 넥 + 밀착형 0점 썸스크류
 *   + 하단 좌우 2점 소형 나사 + 롤드 림 트레이 + 하단 황동 림·고무 발 + 우표·소인 엽서 더미.
 * - 추가 오프스크린/질감 비트맵 0개(기존 공용 [paperTile]만 재사용),
 *   정적 Path/Brush는 [drawWithCache]에서 1회 생성, 동적 코일·지침 Path는 reset() 재사용.
 */

// 새틴 샴페인 황동 팔레트 (플라스틱 노란빛을 뺀 차분한 선반 황동)
private val BrassSpec = Color(0xFFF8F0D8)
private val BrassLight = Color(0xFFE3D1A8)
private val BrassMid = Color(0xFFBCA06B)
private val BrassDark = Color(0xFF574425)

// 소성 크림 법랑 팔레트
private val CreamSpec = Color(0xFFFFFDF8)
private val CreamHi = Color(0xFFF7EFE0)
private val CreamMid = Color(0xFFE7D9C2)
private val CreamShade = Color(0xFFCBB89B)
private val CreamDeep = Color(0xFFA38F72)
private val CreamRim = Color(0xFF76634B)
private val CreamTurnLeft = Color(0xFFB9A486)
private val CreamTurnRight = Color(0xFF857056)

// 창문·눈금·지침·코일·엽서 팔레트
private val DialPaper = Color(0xFFFDF8EE)
private val DialBand = Color(0xFFEDE2CC)
private val ScaleInk = Color(0xFF292018)
private val ScaleSubInk = Color(0xFF73624F)
private val PointerRed = Color(0xFFA43A2F)
private val FootRubber = Color(0xFF382C22)
private val CoilBack = Color(0xFF53493E)
private val CoilFront = Color(0xFFB8AEA0)
private val CardTints = listOf(
    Color(0xFFFAF2E4),
    Color(0xFFEFE3CB),
    Color(0xFFF6ECDB),
    Color(0xFFE9DBC1)
)
private val StampFill = Color(0x33B03E32)
private val StampBorder = Color(0x9EA03E32)
private val PostmarkInk = Color(0x66413226)
private val CardLineInk = Color(0x575F4934)
private val CardEdgeShadow = Color(0x1C362412)
private val CardGapInk = Color(0x3B5E4830)
private val CardBorderInk = Color(0x3D745C40)

// 440×325 논리 좌표계 기하 상수 (확정 S3-A Balanced 목업과 1:1 일치)
private const val SCALE_W = 440f
private const val SCALE_H = 325f
private const val SCALE_CX = 220f
private const val WIN_X = 167f
private const val WIN_W = 106f
private const val ARCH_R = 53f
private const val WIN_TOP = 108f
private const val WIN_BOT = 266f
private const val ARCH_CENTER_Y = 161f
private const val DOME_R = 71f
private const val SLOT_CX = 232.5f
private const val SLOT_W = 14f
private const val SLOT_TOP = MEMORY_SCALE_TOP_TICK_Y - 6f
private const val SLOT_H = MEMORY_SCALE_TICK_SPAN + 16f
private const val COIL_COUNT = 9
private const val CARD_W = 142f
private const val CARD_HALF_W = CARD_W / 2f
private const val CARD_TRAY_TOP_Y = 54.5f
private const val CARD_FACE_DEPTH = 19f
private const val BODY_PAPER_TILE_ALPHA = 0.22f
private const val DIAL_PAPER_TILE_ALPHA = 0.24f

/** 이미지를 그림 좌표에서 [units] 크기로, 가로·세로 같은 배율로만 반복한다. */
private fun repeatedBrush(image: ImageBitmap, units: Float): ShaderBrush {
    val shader = ImageShader(image, TileMode.Repeated, TileMode.Repeated)
    shader.setLocalMatrix(android.graphics.Matrix().apply { setScale(units / image.width, units / image.width) })
    return ShaderBrush(shader)
}

private fun buildArchWindowPath(inset: Float): Path {
    val ix = WIN_X + inset
    val iy = WIN_TOP + inset
    val iw = WIN_W - inset * 2f
    val ir = iw / 2f
    val bot = WIN_BOT - inset
    val rCorner = 8f
    return Path().apply {
        arcTo(Rect(SCALE_CX - ir, iy, SCALE_CX + ir, iy + ir * 2f), 180f, 180f, false)
        lineTo(ix + iw, bot - rCorner)
        quadraticTo(ix + iw, bot, ix + iw - rCorner, bot)
        lineTo(ix + rCorner, bot)
        quadraticTo(ix, bot, ix, bot - rCorner)
        close()
    }
}

private class WindowTick(
    val y: Float,
    val leftStartX: Float,
    val leftEndX: Float,
    val rightStartX: Float,
    val rightEndX: Float,
    val strokeWidth: Float,
    val isMajor: Boolean,
    val label: String?,
    val labelSize: Float
)

private class PostcardFaceCache(
    val topX: Float,
    val topY: Float,
    val path: Path,
    val fillBrush: Brush
)

private fun postcardJitter(index: Int, layers: Int): Float =
    if (layers <= 1) 0f else (((index * 7 + 3) % 5) - 2) * 0.95f

/** 확정 S3-A Balanced 440×325 좌표계. 프레임 상태는 draw 단계에서만 읽는다. */
@Composable
internal fun MemoryScaleDrawing(
    count: Int,
    paperTile: ImageBitmap,
    elapsedMs: () -> Long,
    modifier: Modifier = Modifier
) {
    Box(modifier.aspectRatio(SCALE_W / SCALE_H).clipToBounds().clearAndSetSemantics { }.drawWithCache {
        val capacity = memoryScaleCapacity(count)
        val drawScale = size.width / SCALE_W
        val paperBrush = repeatedBrush(paperTile, GALLERY_PAPER_TILE_SIZE.toPx() / drawScale)

        // ── 정적 Path 1회 생성 ──
        val bodyPath = Path().apply {
            moveTo(134f, 292f)
            cubicTo(141f, 248f, 146f, 200f, 149f, ARCH_CENTER_Y)
            arcTo(
                Rect(SCALE_CX - DOME_R, ARCH_CENTER_Y - DOME_R, SCALE_CX + DOME_R, ARCH_CENTER_Y + DOME_R),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            cubicTo(294f, 200f, 299f, 248f, 306f, 292f)
            close()
        }
        val archOuterPath = buildArchWindowPath(-4.2f)
        val archInnerBevelPath = buildArchWindowPath(0f)
        val archClipPath = buildArchWindowPath(2.5f)
        val neckPath = Path().apply {
            moveTo(SCALE_CX - 46f, 60.5f)
            lineTo(SCALE_CX + 46f, 60.5f)
            quadraticTo(SCALE_CX + 19f, 63.5f, SCALE_CX + 10.5f, 70f)
            lineTo(SCALE_CX - 10.5f, 70f)
            quadraticTo(SCALE_CX - 19f, 63.5f, SCALE_CX - 46f, 60.5f)
            close()
        }
        val backLipPath = Path().apply {
            moveTo(SCALE_CX - 86f, 54f)
            quadraticTo(SCALE_CX - 84f, 46.5f, SCALE_CX - 76f, 46.5f)
            lineTo(SCALE_CX + 76f, 46.5f)
            quadraticTo(SCALE_CX + 84f, 46.5f, SCALE_CX + 86f, 54f)
            close()
        }
        val trayPath = Path().apply {
            moveTo(SCALE_CX - 98f, 53.5f)
            lineTo(SCALE_CX + 98f, 53.5f)
            quadraticTo(SCALE_CX + 101f, 57.2f, SCALE_CX + 93f, 61f)
            lineTo(SCALE_CX - 93f, 61f)
            quadraticTo(SCALE_CX - 101f, 57.2f, SCALE_CX - 98f, 53.5f)
            close()
        }

        // ── 동적 재사용 Path (프레임당 객체 할당 0) ──
        val coilBackPath = Path()
        val coilFrontPath = Path()
        val pointerPath = Path()
        val pointerShadowPath = Path()

        // ── 정적 Brush & Stroke 1회 생성 ──
        val groundShadowBrush = Brush.radialGradient(
            0.1f to Color(0x3D22160C),
            0.62f to Color(0x1A22160C),
            1f to Color.Transparent,
            center = Offset(SCALE_CX, 313f),
            radius = 126f
        )
        val footShadowLeft = Brush.radialGradient(
            0.1f to Color(0x4D22160C),
            0.62f to Color(0x2022160C),
            1f to Color.Transparent,
            center = Offset(146f, 312.5f),
            radius = 16f
        )
        val footShadowRight = Brush.radialGradient(
            0.1f to Color(0x4D22160C),
            0.62f to Color(0x2022160C),
            1f to Color.Transparent,
            center = Offset(294f, 312.5f),
            radius = 16f
        )
        val footBrushLeft = Brush.horizontalGradient(
            0f to BrassDark, 0.42f to BrassLight, 1f to BrassDark,
            startX = 133f, endX = 159f
        )
        val footBrushRight = Brush.horizontalGradient(
            0f to BrassDark, 0.42f to BrassLight, 1f to BrassDark,
            startX = 281f, endX = 307f
        )
        val bodyBrush = Brush.horizontalGradient(
            0f to CreamTurnLeft,
            0.08f to CreamShade,
            0.22f to CreamHi,
            0.36f to CreamSpec,
            0.58f to CreamMid,
            0.86f to CreamShade,
            0.96f to CreamDeep,
            1f to CreamTurnRight,
            startX = 134f,
            endX = 306f
        )
        val bodyVertBrush = Brush.verticalGradient(
            0f to Color(0x6BFFFFFA),
            0.24f to Color.Transparent,
            0.82f to Color.Transparent,
            1f to Color(0x38483622),
            startY = 90f,
            endY = 292f
        )
        val collarShadowBrush = Brush.radialGradient(
            0f to Color(0x57382716),
            1f to Color.Transparent,
            center = Offset(SCALE_CX, 92f),
            radius = 28f
        )
        val plinthBrush = Brush.verticalGradient(
            0f to CreamHi, 0.35f to CreamMid, 1f to CreamDeep,
            startY = 292f, endY = 302.5f
        )
        val bottomRimBrush = Brush.horizontalGradient(
            0f to BrassDark, 0.28f to BrassLight, 0.62f to BrassMid, 1f to BrassDark,
            startX = 118f, endX = 322f
        )
        val rodBrush = Brush.horizontalGradient(
            0f to BrassDark, 0.36f to BrassSpec, 0.70f to BrassMid, 1f to BrassDark,
            startX = SCALE_CX - 5.5f, endX = SCALE_CX + 5.5f
        )
        val knobBrush = Brush.verticalGradient(
            0f to BrassSpec, 0.5f to BrassMid, 1f to BrassDark,
            startY = 82.3f, endY = 90.7f
        )
        val collarBrush = Brush.horizontalGradient(
            0f to BrassDark, 0.34f to BrassSpec, 0.70f to BrassMid, 1f to BrassDark,
            startX = SCALE_CX - 18f, endX = SCALE_CX + 18f
        )
        val neckBrush = Brush.horizontalGradient(
            0f to BrassDark, 0.32f to BrassLight, 0.65f to BrassMid, 1f to BrassDark,
            startX = SCALE_CX - 46f, endX = SCALE_CX + 46f
        )
        val backLipBrush = Brush.verticalGradient(
            0f to CreamSpec, 0.65f to CreamMid, 1f to CreamShade,
            startY = 46.5f, endY = 54f
        )
        val trayBrush = Brush.verticalGradient(
            0f to BrassSpec, 0.30f to BrassLight, 0.66f to BrassMid, 1f to BrassDark,
            startY = 53.5f, endY = 61f
        )
        val frameBrush = Brush.linearGradient(
            0f to BrassSpec, 0.32f to BrassMid, 0.68f to BrassDark, 1f to BrassLight,
            start = Offset(WIN_X - 4f, WIN_TOP),
            end = Offset(WIN_X + WIN_W + 4f, WIN_BOT)
        )
        val innerBevelBrush = Brush.linearGradient(
            0f to BrassDark, 0.5f to BrassMid, 1f to BrassSpec,
            start = Offset(WIN_X, WIN_TOP),
            end = Offset(WIN_X + WIN_W, WIN_BOT)
        )
        val slotBrush = Brush.horizontalGradient(
            0f to Color(0xFF1B130D), 0.5f to Color(0xFF30241A), 1f to Color(0xFF16100B),
            startX = SLOT_CX - SLOT_W / 2f, endX = SLOT_CX + SLOT_W / 2f
        )
        val recessBrush = Brush.verticalGradient(
            0f to Color(0x3D1A1007), 1f to Color.Transparent,
            startY = WIN_TOP, endY = WIN_TOP + 26f
        )
        val glassBrush = Brush.linearGradient(
            0f to Color(0x2BFFFEF8),
            0.28f to Color(0x0AFFFEF8),
            0.34f to Color.Transparent,
            start = Offset(WIN_X, WIN_TOP),
            end = Offset(WIN_X + WIN_W * 0.85f, WIN_BOT * 0.72f)
        )
        val cardContactShadowBrush = Brush.radialGradient(
            0.1f to Color(0x4722160C),
            0.62f to Color(0x1E22160C),
            1f to Color.Transparent,
            center = Offset(SCALE_CX + 1f, CARD_TRAY_TOP_Y + 0.4f),
            radius = CARD_HALF_W * 1.02f
        )
        val screwLeftBrush = Brush.linearGradient(
            listOf(BrassLight, BrassDark),
            start = Offset(149.8f, 257.8f), end = Offset(154.2f, 262.2f)
        )
        val screwRightBrush = Brush.linearGradient(
            listOf(BrassLight, BrassDark),
            start = Offset(285.8f, 257.8f), end = Offset(290.2f, 262.2f)
        )
        val stampDashStroke = Stroke(
            width = 0.55f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5f, 1.1f), 0f)
        )
        val bodyRimStroke = Stroke(0.72f)
        val domeRimStroke = Stroke(1.25f)
        val frameRimStroke = Stroke(1.0f)
        val coilBackStroke = Stroke(1.55f, cap = StrokeCap.Round)
        val coilFrontStroke = Stroke(1.8f, cap = StrokeCap.Round)

        // ── 엽서 윗면 1~12장 사전 캐시 (프레임당 Path/Brush 할당 0) ──
        val postcardFaces = Array(13) { layers ->
            if (layers == 0) {
                PostcardFaceCache(0f, 0f, Path(), Brush.linearGradient(listOf(CreamSpec, CreamSpec)))
            } else {
                val thick = if (layers == 1) 2.7f else 2.5f
                val tx = SCALE_CX - CARD_HALF_W + postcardJitter(layers - 1, layers)
                val ty = CARD_TRAY_TOP_Y - layers * thick
                val p = Path().apply {
                    moveTo(tx, ty)
                    lineTo(tx + 9f, ty - CARD_FACE_DEPTH)
                    lineTo(tx + CARD_W - 9f, ty - CARD_FACE_DEPTH)
                    lineTo(tx + CARD_W, ty)
                    close()
                }
                val b = Brush.linearGradient(
                    0f to Color(0xFFFFFDF8),
                    0.65f to Color(0xFFF6ECD9),
                    1f to Color(0xFFE6D5B8),
                    start = Offset(tx, ty - CARD_FACE_DEPTH),
                    end = Offset(tx + CARD_W, ty)
                )
                PostcardFaceCache(tx, ty, p, b)
            }
        }

        // ── 장수 중심 눈금 21개 사전 계산 (상단 '엽서 · 장' 텍스트 없음!) ──
        val leftGuideX = SLOT_CX - SLOT_W / 2f - 2.5f
        val rightGuideX = SLOT_CX + SLOT_W / 2f + 2.5f
        val labelRightX = SLOT_CX - SLOT_W / 2f - 17f
        val ticks = (0..20).map { i ->
            val y = MEMORY_SCALE_TOP_TICK_Y + (i / 20f) * MEMORY_SCALE_TICK_SPAN
            val major = i % 4 == 0
            val mid = i % 2 == 0 && !major
            val lenL = if (major) 12f else if (mid) 7.5f else 4.5f
            val lenR = if (major) 8f else if (mid) 5f else 3f
            val label = if (major) formatMemoryScaleTickLabel((capacity * i) / 20L) else null
            val fontSize = when {
                label == null -> 11f
                label.length >= 5 -> 8.2f
                label.length >= 4 -> 9.6f
                else -> 11f
            }
            WindowTick(
                y = y,
                leftStartX = leftGuideX,
                leftEndX = leftGuideX - lenL,
                rightStartX = rightGuideX,
                rightEndX = rightGuideX + lenR,
                strokeWidth = if (major) 1.4f else if (mid) 0.85f else 0.6f,
                isMajor = major,
                label = label,
                labelSize = fontSize
            )
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(41, 32, 24)
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create("serif", Typeface.BOLD)
        }

        fun DrawScope.drawPostcardStack(layers: Int) {
            if (layers <= 0) return
            val thick = if (layers == 1) 2.7f else 2.5f
            scale(1f, 3.8f / (CARD_HALF_W * 1.02f), pivot = Offset(SCALE_CX + 1f, CARD_TRAY_TOP_Y + 0.4f)) {
                drawCircle(cardContactShadowBrush, CARD_HALF_W * 1.02f, Offset(SCALE_CX + 1f, CARD_TRAY_TOP_Y + 0.4f))
            }
            repeat(layers) { i ->
                val x = SCALE_CX - CARD_HALF_W + postcardJitter(i, layers)
                val y = CARD_TRAY_TOP_Y - (i + 1) * thick
                drawRect(CardEdgeShadow, Offset(x + 2f, y + 0.5f), Size(CARD_W, thick))
                drawRect(CardTints[i % CardTints.size], Offset(x, y), Size(CARD_W, thick))
                drawLine(CardGapInk, Offset(x, y + thick - 0.2f), Offset(x + CARD_W, y + thick - 0.2f), 0.55f)
            }
            val face = postcardFaces[layers]
            val tx = face.topX
            val ty = face.topY
            drawPath(face.path, face.fillBrush)
            clipPath(face.path) {
                drawRect(paperBrush, Offset(tx - 2f, ty - CARD_FACE_DEPTH - 2f), Size(CARD_W + 4f, CARD_FACE_DEPTH + 4f))
                drawLine(Color(0xD9FFFEFA), Offset(tx + 1f, ty - 0.5f), Offset(tx + CARD_W - 1f, ty - 0.5f), 0.75f)
            }
            drawPath(face.path, CardBorderInk, style = Stroke(0.55f))
            // 우편물 정체성: 구분선, 주소선, 톱니 우표, 원형 우편 소인
            drawLine(CardLineInk, Offset(tx + CARD_W * 0.50f, ty - CARD_FACE_DEPTH + 3.5f), Offset(tx + CARD_W * 0.50f, ty - 3.5f), 0.6f)
            drawLine(CardLineInk, Offset(tx + CARD_W * 0.57f, ty - 9.2f), Offset(tx + CARD_W * 0.84f, ty - 9.2f), 0.6f)
            drawLine(CardLineInk, Offset(tx + CARD_W * 0.57f, ty - 5.6f), Offset(tx + CARD_W * 0.78f, ty - 5.6f), 0.6f)
            val sx = tx + CARD_W - 25.5f
            val sy = ty - CARD_FACE_DEPTH + 2.5f
            drawRect(StampFill, Offset(sx, sy), Size(13f, 8f))
            drawRect(StampBorder, Offset(sx, sy), Size(13f, 8f), style = stampDashStroke)
            rotate(degrees = -5.7f, pivot = Offset(sx - 3.5f, sy + 5.0f)) {
                drawOval(PostmarkInk, Offset(sx - 8.4f, sy + 2.1f), Size(9.8f, 5.8f), style = Stroke(0.55f))
            }
            drawLine(PostmarkInk, Offset(sx - 12.2f, sy + 4.1f), Offset(sx - 8.3f, sy + 4.1f), 0.55f)
            drawLine(PostmarkInk, Offset(sx - 11.8f, sy + 6.0f), Offset(sx - 8.3f, sy + 6.0f), 0.55f)
        }

        fun DrawScope.drawSmallScrew(cx: Float, cy: Float, brush: Brush, angleDeg: Float) {
            drawCircle(Color(0x471A1007), 2.65f, Offset(cx + 0.35f, cy + 0.55f))
            drawCircle(brush, 2.2f, Offset(cx, cy))
            rotate(angleDeg, pivot = Offset(cx, cy)) {
                drawLine(Color(0xB822150A), Offset(cx - 1.54f, cy), Offset(cx + 1.54f, cy), 0.75f)
            }
        }

        onDrawBehind {
            val frame = memoryScaleFrame(count, elapsedMs())
            val trayY = frame.trayY
            val pointerY = frame.pointerY

            scale(size.width / SCALE_W, pivot = Offset.Zero) {
                // 1) 바닥 접촉 그림자 + 고무 패드 & 새틴 황동 발
                scale(1f, 9.5f / 126f, pivot = Offset(SCALE_CX, 313f)) {
                    drawCircle(groundShadowBrush, 126f, Offset(SCALE_CX, 313f))
                }
                scale(1f, 2.6f / 16f, pivot = Offset(146f, 312.5f)) {
                    drawCircle(footShadowLeft, 16f, Offset(146f, 312.5f))
                }
                scale(1f, 2.6f / 16f, pivot = Offset(294f, 312.5f)) {
                    drawCircle(footShadowRight, 16f, Offset(294f, 312.5f))
                }
                drawRoundRect(FootRubber, Offset(134f, 309f), Size(24f, 3.6f), CornerRadius(1.8f))
                drawRoundRect(FootRubber, Offset(282f, 309f), Size(24f, 3.6f), CornerRadius(1.8f))
                drawRoundRect(footBrushLeft, Offset(133.5f, 303.5f), Size(25f, 6.2f), CornerRadius(2.5f))
                drawRoundRect(footBrushRight, Offset(281.5f, 303.5f), Size(25f, 6.2f), CornerRadius(2.5f))

                // 2) 동심 아치 돔 크림 법랑 본체
                drawPath(bodyPath, bodyBrush)
                clipPath(bodyPath) {
                    drawRect(bodyVertBrush, Offset(130f, 88f), Size(180f, 208f))
                    drawRect(paperBrush, Offset(130f, 88f), Size(180f, 208f), alpha = BODY_PAPER_TILE_ALPHA)
                    drawArc(
                        color = Color(0xC7FFFEF9),
                        startAngle = 190.8f,
                        sweepAngle = 100.8f,
                        useCenter = false,
                        topLeft = Offset(SCALE_CX - 69.5f, ARCH_CENTER_Y - 69.5f),
                        size = Size(139f, 139f),
                        style = domeRimStroke
                    )
                    drawRect(collarShadowBrush, Offset(186f, 88f), Size(68f, 20f))
                    drawLine(Color(0x66947642), Offset(136f, 283f), Offset(304f, 283f), 0.75f)
                }
                drawPath(bodyPath, CreamRim.copy(alpha = 0.28f), style = bodyRimStroke)

                // 3) 하단 2단 베이스 + 새틴 황동 바닥 림
                drawRect(Color(0x57362616), Offset(132f, 290.5f), Size(176f, 2.2f))
                drawRoundRect(plinthBrush, Offset(122f, 292f), Size(196f, 10.5f), CornerRadius(5f))
                drawLine(Color(0xBFFFFDF7), Offset(128f, 293.3f), Offset(312f, 293.3f), 0.95f)
                drawRoundRect(CreamRim.copy(alpha = 0.26f), Offset(122f, 292f), Size(196f, 10.5f), CornerRadius(5f), style = Stroke(0.7f))
                drawRoundRect(bottomRimBrush, Offset(118f, 301.5f), Size(204f, 3.6f), CornerRadius(1.8f))

                // 4) 상단 피스톤 로드 + 밀착형 소형 0점 썸스크류 + 2단 황동 칼라
                val rodTop = 58f + trayY
                drawRect(rodBrush, Offset(SCALE_CX - 5.2f, rodTop + 4f), Size(10.4f, 38f - trayY))
                drawRect(BrassDark, Offset(SCALE_CX + 14f, 84.9f), Size(4.5f, 3.2f))
                drawRoundRect(knobBrush, Offset(SCALE_CX + 17.5f, 82.3f), Size(6.2f, 8.4f), CornerRadius(1.6f))
                drawRoundRect(collarBrush, Offset(SCALE_CX - 18f, 86.5f), Size(36f, 5.2f), CornerRadius(2f))
                drawRoundRect(collarBrush, Offset(SCALE_CX - 12.5f, 82.5f), Size(25f, 4.4f), CornerRadius(1.6f))
                drawLine(Color(0xA6FFFCED), Offset(SCALE_CX - 16f, 87.3f), Offset(SCALE_CX + 16f, 87.3f), 0.7f)

                // 5) 이동부: 곡면 테이퍼 넥 + 일체형 정지 턱 + 엽서 더미 + 롤드 림 트레이
                translate(top = trayY) {
                    drawRect(Color(0x4D1E1207), Offset(SCALE_CX - 5.2f, 69.5f), Size(10.4f, 2.8f))
                    drawPath(neckPath, neckBrush)
                    drawRect(Color(0x4D201307), Offset(SCALE_CX - 44f, 60.5f), Size(88f, 1.8f))
                    drawPath(backLipPath, backLipBrush)
                    drawPath(backLipPath, CreamRim.copy(alpha = 0.28f), style = Stroke(0.65f))
                    drawPostcardStack(frame.layers)
                    drawPath(trayPath, trayBrush)
                    drawLine(Color(0xD9FFFDF5), Offset(SCALE_CX - 95f, 54.5f), Offset(SCALE_CX + 95f, 54.5f), 0.95f)
                }

                // 6) 동심 아치 새틴 황동 2단 창틀 + 하단 2점 소형 나사
                translate(1.5f, 2.4f) {
                    drawPath(archOuterPath, Color(0x47201409))
                }
                drawPath(archOuterPath, frameBrush)
                drawArc(
                    color = Color(0xC7FFFDF2),
                    startAngle = 183.6f,
                    sweepAngle = 115.2f,
                    useCenter = false,
                    topLeft = Offset(SCALE_CX - (ARCH_R + 3.2f), ARCH_CENTER_Y - (ARCH_R + 3.2f)),
                    size = Size((ARCH_R + 3.2f) * 2f, (ARCH_R + 3.2f) * 2f),
                    style = frameRimStroke
                )
                drawPath(archInnerBevelPath, innerBevelBrush)
                drawSmallScrew(152f, 260f, screwLeftBrush, 25.8f)
                drawSmallScrew(288f, 260f, screwRightBrush, -31.5f)

                // 7) 아치 창문 내부: 공용 종이 결 + 장수 중심 눈금 + 2겹 입체 코일 + 테이퍼 지침 + 유리
                clipPath(archClipPath) {
                    drawRect(DialPaper, Offset(WIN_X, WIN_TOP), Size(WIN_W, WIN_BOT - WIN_TOP))
                    drawRect(paperBrush, Offset(WIN_X, WIN_TOP), Size(WIN_W, WIN_BOT - WIN_TOP), alpha = DIAL_PAPER_TILE_ALPHA)
                    drawRect(
                        color = DialBand.copy(alpha = 0.45f),
                        topLeft = Offset(WIN_X + 4f, MEMORY_SCALE_TOP_TICK_Y - 4f),
                        size = Size((SLOT_CX - SLOT_W / 2f - 4f) - (WIN_X + 4f), MEMORY_SCALE_TICK_SPAN + 8f)
                    )
                    // 우편심 기계 슬롯
                    drawRoundRect(slotBrush, Offset(SLOT_CX - SLOT_W / 2f, SLOT_TOP), Size(SLOT_W, SLOT_H), CornerRadius(3f))

                    // 2겹 입체 코일 스프링 (사전 할당 Path 2개 재사용 — 프레임당 할당 0)
                    val springTop = pointerY + 3f
                    val springBot = SLOT_TOP + SLOT_H - 3f
                    val step = max(14f, springBot - springTop) / COIL_COUNT
                    coilBackPath.reset()
                    coilFrontPath.reset()
                    for (k in 0 until COIL_COUNT) {
                        val backY0 = springTop + k * step + step * 0.46f
                        val backY1 = springTop + (k + 1) * step
                        if (backY1 <= springBot) {
                            coilBackPath.moveTo(SLOT_CX + 4.6f, backY0)
                            coilBackPath.lineTo(SLOT_CX - 4.6f, backY1)
                        }
                        val frontY0 = springTop + k * step
                        val frontY1 = frontY0 + step * 0.48f
                        if (frontY1 <= springBot) {
                            coilFrontPath.moveTo(SLOT_CX - 4.6f, frontY0)
                            coilFrontPath.lineTo(SLOT_CX + 4.6f, frontY1)
                        }
                    }
                    drawPath(coilBackPath, CoilBack, style = coilBackStroke)
                    drawPath(coilFrontPath, CoilFront, style = coilFrontStroke)

                    // 장수 중심 눈금 & 적동 세로 가이드선 (상단 '엽서 · 장' 문구 없음)
                    drawLine(
                        PointerRed.copy(alpha = 0.42f),
                        Offset(leftGuideX, MEMORY_SCALE_TOP_TICK_Y),
                        Offset(leftGuideX, MEMORY_SCALE_TOP_TICK_Y + MEMORY_SCALE_TICK_SPAN),
                        0.7f
                    )
                    ticks.forEach { tick ->
                        val color = if (tick.isMajor) ScaleInk else ScaleSubInk
                        drawLine(color, Offset(tick.leftStartX, tick.y), Offset(tick.leftEndX, tick.y), tick.strokeWidth)
                        drawLine(color, Offset(tick.rightStartX, tick.y), Offset(tick.rightEndX, tick.y), tick.strokeWidth)
                        tick.label?.let { lbl ->
                            textPaint.textSize = tick.labelSize
                            val baselineY = tick.y + tick.labelSize * 0.36f
                            drawIntoCanvas { it.nativeCanvas.drawText(lbl, labelRightX, baselineY, textPaint) }
                        }
                    }

                    // 비대칭 테이퍼 적동 지침 + 투영 그림자 + 중심 황동 리벳 (재사용 Path)
                    pointerShadowPath.reset()
                    pointerShadowPath.moveTo(SLOT_CX - 22.2f, pointerY + 2.0f)
                    pointerShadowPath.lineTo(SLOT_CX - 11.2f, pointerY - 1.2f)
                    pointerShadowPath.lineTo(SLOT_CX + 10.8f, pointerY - 0.5f)
                    pointerShadowPath.lineTo(SLOT_CX + 15.8f, pointerY + 2.0f)
                    pointerShadowPath.lineTo(SLOT_CX + 10.8f, pointerY + 4.5f)
                    pointerShadowPath.lineTo(SLOT_CX - 11.2f, pointerY + 5.2f)
                    pointerShadowPath.close()
                    drawPath(pointerShadowPath, Color(0x47180E06))

                    pointerPath.reset()
                    pointerPath.moveTo(SLOT_CX - 23f, pointerY)
                    pointerPath.lineTo(SLOT_CX - 12f, pointerY - 3.2f)
                    pointerPath.lineTo(SLOT_CX + 10f, pointerY - 2.5f)
                    pointerPath.lineTo(SLOT_CX + 15f, pointerY)
                    pointerPath.lineTo(SLOT_CX + 10f, pointerY + 2.5f)
                    pointerPath.lineTo(SLOT_CX - 12f, pointerY + 3.2f)
                    pointerPath.close()
                    drawPath(pointerPath, PointerRed)
                    drawCircle(BrassLight, 2.7f, Offset(SLOT_CX, pointerY))
                    drawCircle(BrassDark, 2.7f, Offset(SLOT_CX, pointerY), style = Stroke(0.55f))

                    // 창문 상단 오목 그림자 + 부드러운 대각 유리 반사
                    drawRect(recessBrush, Offset(WIN_X, WIN_TOP), Size(WIN_W, 26f))
                    drawRect(glassBrush, Offset(WIN_X, WIN_TOP), Size(WIN_W, WIN_BOT - WIN_TOP))
                }

                // 8) 낙하 중인 엽서 더미
                if (frame.falling) {
                    translate(top = trayY + frame.dropY) {
                        drawPostcardStack(count.coerceIn(0, 12))
                    }
                }
            }
        }
    })
}
