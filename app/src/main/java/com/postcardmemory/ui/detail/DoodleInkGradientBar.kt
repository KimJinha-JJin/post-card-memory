package com.postcardmemory.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/*
 * 153일차: 낙서 잉크 색 = 문구점 펜 진열 같은 가로 그라데이션 바(연속 선택).
 * 검·흰·빨·주·노·초·파·남·보 잉크톤을 같은 간격으로 이어 붙이고, 사이는 sRGB 선형 보간.
 * 저장은 기존처럼 고른 ARGB 하나라 저장 형식·Room은 그대로다.
 */

/** 그라데이션 정지점(잉크톤). 순서 = 바 왼쪽→오른쪽. */
internal val DOODLE_INK_GRADIENT_STOPS: List<Long> = listOf(
    0xFF252525L, // 검정
    0xFFFFFFFFL, // 흰색
    0xFFB33A32L, // 빨강
    0xFFC8692DL, // 주황
    0xFFE0B43AL, // 노랑
    0xFF3E7A4EL, // 초록
    0xFF3C6FA8L, // 파랑
    0xFF30415FL, // 남색
    0xFF6A4A8CL  // 보라
)

/** 바 위치(0..1) → 불투명 잉크 ARGB(Long, 0xAARRGGBB). */
internal fun doodleInkColorAt(position: Float): Long {
    val stops = DOODLE_INK_GRADIENT_STOPS
    val p = (if (position.isNaN()) 0f else position).coerceIn(0f, 1f) * (stops.size - 1)
    val i = p.toInt().coerceAtMost(stops.size - 2)
    val t = p - i
    fun ch(c: Long, shift: Int) = (c shr shift and 0xFF).toFloat()
    fun mix(shift: Int) = (ch(stops[i], shift) + (ch(stops[i + 1], shift) - ch(stops[i], shift)) * t).roundToInt().toLong()
    return 0xFF000000L or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
}

/**
 * 색 → 바 위치. 바 위에서 가장 가까운 색의 위치를 찾는다(예전 6색 중 바에 없는 세피아 등은
 * 가장 비슷한 지점). 처음 열었을 때 손잡이 위치를 정하는 데만 쓰고 색 자체는 바꾸지 않는다.
 */
internal fun doodleInkPositionFor(colorArgb: Long): Float {
    fun d(a: Long, b: Long): Long {
        val dr = (a shr 16 and 0xFF) - (b shr 16 and 0xFF)
        val dg = (a shr 8 and 0xFF) - (b shr 8 and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return dr * dr + dg * dg + db * db
    }
    val samples = 800
    return (0..samples).minBy { d(doodleInkColorAt(it / samples.toFloat()), colorArgb) } / samples.toFloat()
}

private val BarHeight = 12.dp
private val ThumbRadius = 11.dp

/**
 * 가로로 긴 작은 잉크 그라데이션 바. 끄는 동안은 [onPositionChange]만 부르고, 손을 떼거나
 * 탭하면 [onPositionCommitted]를 부른다(작업대 필기구 다시 칠하기는 이때 한 번만).
 */
@Composable
internal fun DoodleInkGradientBar(
    position: Float,
    enabled: Boolean,
    onPositionChange: (Float) -> Unit,
    onPositionCommitted: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestPosition by rememberUpdatedState(position)
    val brushColors = DOODLE_INK_GRADIENT_STOPS.map { Color(it.toInt()) }
    val thumbColor = Color(doodleInkColorAt(position).toInt())
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .padding(horizontal = 2.dp)
            .alpha(if (enabled) 1f else 0.3f)
            .semantics {
                contentDescription = "잉크 색"
                progressBarRangeInfo = ProgressBarRangeInfo(position, 0f..1f)
                if (enabled) {
                    setProgress { value ->
                        val v = value.coerceIn(0f, 1f)
                        onPositionChange(v)
                        onPositionCommitted(v)
                        true
                    }
                } else {
                    disabled()
                }
            }
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(Unit) {
                            val inset = ThumbRadius.toPx()
                            fun toPosition(x: Float) = ((x - inset) / (size.width - 2f * inset)).coerceIn(0f, 1f)
                            detectTapGestures { offset ->
                                val p = toPosition(offset.x)
                                onPositionChange(p)
                                onPositionCommitted(p)
                            }
                        }
                        .pointerInput(Unit) {
                            val inset = ThumbRadius.toPx()
                            fun toPosition(x: Float) = ((x - inset) / (size.width - 2f * inset)).coerceIn(0f, 1f)
                            detectHorizontalDragGestures(
                                onDragStart = { offset -> onPositionChange(toPosition(offset.x)) },
                                onDragEnd = { onPositionCommitted(latestPosition) },
                                onDragCancel = { onPositionCommitted(latestPosition) }
                            ) { change, _ ->
                                change.consume()
                                onPositionChange(toPosition(change.position.x))
                            }
                        }
                } else {
                    Modifier
                }
            )
    ) {
        val inset = ThumbRadius.toPx()
        val barH = BarHeight.toPx()
        val top = (size.height - barH) / 2f
        val barWidth = size.width - 2f * inset
        drawRoundRect(
            brush = Brush.horizontalGradient(brushColors, startX = inset, endX = inset + barWidth),
            topLeft = Offset(inset, top),
            size = Size(barWidth, barH),
            cornerRadius = CornerRadius(barH / 2f)
        )
        drawRoundRect(
            color = Color(0x33473A28),
            topLeft = Offset(inset, top),
            size = Size(barWidth, barH),
            cornerRadius = CornerRadius(barH / 2f),
            style = Stroke(width = 1.dp.toPx())
        )
        val center = Offset(inset + barWidth * position.coerceIn(0f, 1f), size.height / 2f)
        val r = ThumbRadius.toPx()
        drawCircle(Color(0x33473A28), radius = r + 1.dp.toPx(), center = center + Offset(0f, 1.dp.toPx()))
        drawCircle(Color(0xFFFBF7EF), radius = r, center = center)
        drawCircle(thumbColor, radius = r - 3.dp.toPx(), center = center)
        drawCircle(Color(0x55473A28), radius = r - 3.dp.toPx(), center = center, style = Stroke(width = 1.dp.toPx()))
    }
}
