package com.postcardmemory.ui.detail

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.theme.InkPrimary
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * 158일차 글귀 탭: 가볍게 겹친 편지지(B안). 편지지 자체가 글귀를 쓰고 고치는 유일한 진입점이다.
 * 글귀는 엽서당 하나 — 뒤의 두 장은 종이 느낌만 내는 빈 종이라 눌리지 않는다.
 */

internal val LetterPaperSize = DpSize(272.dp, 192.dp)
internal val LetterPaperCompactSize = DpSize(221.dp, 156.dp)

/** 편집 공간이 좁은 작은 폰에서는 같은 비율로 줄여 한눈에 들어오게 한다. */
internal fun letterPaperSize(screenHeightDp: Int): DpSize =
    if (screenHeightDp < 700) LetterPaperCompactSize else LetterPaperSize

private const val LETTER_PULL_MS = 180
private const val LETTER_RETURN_MS = 220
private const val LETTER_TAP_HAPTIC_MS = 10L
private const val LETTER_TAP_HAPTIC_AMPLITUDE = 90

private val LetterFrontColor = Color(0xFFFFFCF5)
private val LetterBackColor = Color(0xFFF7EFDF)
private val LetterMiddleColor = Color(0xFFFAF4E7)
private val LetterWritingInk = Color(0xFF2F252B)
private val LetterFiberInk = Color(0xFF6B4E2A)

@Composable
internal fun LetterPaperStack(
    message: String,
    enabled: Boolean,
    isOpen: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paperSize = letterPaperSize(LocalConfiguration.current.screenHeightDp)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberEditorToolbarReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 160),
        label = "letterLift"
    )
    val pull = remember { Animatable(if (isOpen) 1f else 0f) }
    var opening by remember { mutableStateOf(false) }

    // 창이 닫히면 꺼냈던 종이가 제자리로 돌아온다.
    LaunchedEffect(isOpen) {
        if (isOpen) {
            opening = false
        } else if (pull.value > 0f) {
            pull.animateTo(0f, tween(if (reducedMotion) 0 else LETTER_RETURN_MS, easing = FastOutSlowInEasing))
        }
    }

    val written = message.isNotBlank()
    Box(
        modifier = modifier
            .padding(top = 28.dp, bottom = 24.dp, start = 16.dp, end = 16.dp)
            .size(paperSize)
            .semantics {
                contentDescription = if (written) "글귀 고치기: $message" else "글귀 쓰기"
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button
            ) {
                // 연달아 눌러도 창은 하나만 연다.
                if (!opening && !isOpen) {
                    opening = true
                    vibrateLetterTap(context)
                    scope.launch {
                        if (!reducedMotion) pull.animateTo(1f, tween(LETTER_PULL_MS, easing = FastOutSlowInEasing))
                        onOpen()
                        // 열기가 받아들여지지 않았더라도 다시 누를 수 있게 한다.
                        opening = false
                    }
                }
            }
    ) {
        LetterSheet(LetterMiddleColor, seed = 77, modifier = Modifier.graphicsLayer {
            translationX = -6.dp.toPx(); translationY = 4.dp.toPx(); rotationZ = -3f
        })
        LetterSheet(LetterBackColor, seed = 191, modifier = Modifier.graphicsLayer {
            translationX = 7.dp.toPx(); translationY = 5.dp.toPx(); rotationZ = 2.3f
        })
        LetterSheet(
            color = LetterFrontColor,
            seed = 42,
            lift = { lift },
            modifier = Modifier.graphicsLayer {
                translationY = -(4.dp.toPx() * lift + 44.dp.toPx() * pull.value)
                rotationZ = -0.8f * (1f - maxOf(lift, pull.value))
                alpha = 1f - pull.value
            }
        ) {
            if (written) {
                val fontSize = 15.sp
                val lineHeight = 24.sp
                val lines = with(LocalDensity.current) {
                    ((paperSize.height - 30.dp).toPx() / lineHeight.toPx()).toInt().coerceAtLeast(1)
                }
                Text(
                    text = message.trim(),
                    color = LetterWritingInk,
                    fontFamily = FontFamily.Serif,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    textAlign = TextAlign.Center,
                    maxLines = lines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 30.dp)
                        .clearAndSetSemantics {}
                )
            } else {
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .size(16.dp)
                        .drawWithCache {
                            val stroke = 1.5.dp.toPx()
                            onDrawBehind {
                                val ink = InkPrimary.copy(alpha = 0.6f)
                                drawLine(ink, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), stroke)
                                drawLine(ink, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), stroke)
                            }
                        }
                )
            }
        }
    }
}

/** 손으로 자른 듯 가장자리가 아주 살짝 흔들리고 결이 보이는 종이 한 장. 같은 씨앗이면 늘 같은 모양이다. */
@Composable
private fun LetterSheet(
    color: Color,
    seed: Int,
    modifier: Modifier = Modifier,
    lift: () -> Float = { 0f },
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val outline = letterOutline(size, seed, step = 11.dp.toPx(), wobble = 0.9.dp.toPx())
                val fibers = letterFibers(size, seed)
                val shade = Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.35f),
                    0.45f to Color.Transparent,
                    1f to Color(0x12785830),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                val contact = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                onDrawBehind {
                    val up = lift()
                    // 종이 자체를 그리면서 그림자를 함께 드리운다: 들릴수록 멀고 부드럽게.
                    contact.color = android.graphics.Color.argb(255, 255, 252, 245)
                    contact.setShadowLayer(
                        (4f + 8f * up).dp.toPx(),
                        0f,
                        (2f + 6f * up).dp.toPx(),
                        android.graphics.Color.argb(62, 60, 42, 24)
                    )
                    drawIntoCanvas { it.nativeCanvas.drawPath(outline.asAndroidPath(), contact) }
                    drawPath(outline, color)
                    clipPath(outline) {
                        fibers.forEach { (start, end, alpha) ->
                            drawLine(LetterFiberInk.copy(alpha = alpha), start, end, strokeWidth = 1.dp.toPx())
                        }
                        drawRect(shade)
                    }
                }
            },
        content = content
    )
}

internal fun letterOutline(size: Size, seed: Int, step: Float, wobble: Float): Path {
    val random = Random(seed)
    fun jitter() = (random.nextFloat() - 0.5f) * wobble
    val path = Path()
    path.moveTo(jitter(), jitter())
    var x = step
    while (x < size.width) { path.lineTo(x, jitter()); x += step }
    path.lineTo(size.width + jitter(), jitter())
    var y = step
    while (y < size.height) { path.lineTo(size.width + jitter(), y); y += step }
    path.lineTo(size.width + jitter(), size.height + jitter())
    x = size.width - step
    while (x > 0f) { path.lineTo(x, size.height + jitter()); x -= step }
    path.lineTo(jitter(), size.height + jitter())
    y = size.height - step
    while (y > 0f) { path.lineTo(jitter(), y); y -= step }
    path.close()
    return path
}

/** 가로로 흐르는 옅은 종이결. */
private fun letterFibers(size: Size, seed: Int): List<Triple<Offset, Offset, Float>> {
    val random = Random(seed * 31)
    return List(110) {
        val x = random.nextFloat() * size.width
        val y = random.nextFloat() * size.height
        val length = size.width * (0.06f + random.nextFloat() * 0.22f)
        Triple(
            Offset(x - length / 2, y),
            Offset(x + length / 2, y + (random.nextFloat() - 0.5f) * size.height * 0.01f),
            0.012f + random.nextFloat() * 0.028f
        )
    }
}

private fun vibrateLetterTap(context: Context) {
    val vibrator = context.getSystemService(Vibrator::class.java) ?: return
    if (!vibrator.hasVibrator()) return
    vibrator.vibrate(VibrationEffect.createOneShot(LETTER_TAP_HAPTIC_MS, LETTER_TAP_HAPTIC_AMPLITUDE))
}
