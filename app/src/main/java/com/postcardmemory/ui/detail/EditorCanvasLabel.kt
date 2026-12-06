package com.postcardmemory.ui.detail

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.roundToInt

internal const val EDITOR_CANVAS_DROP_DP = 4f // 라벨 높이 대비 약7.4%, 실기기 QA에서 최종 확정.
internal const val EDITOR_CANVAS_MOTION_MS = 160
internal fun editorCanvasDropDp(selected: Boolean): Float = if (selected) EDITOR_CANVAS_DROP_DP else 0f
// 작은 Android 글자의 대비를 위해 목업의 비선택 .72 대신 같은 갈색 계열 불투명 잉크를 쓴다.
// 154일차 측정: 7개 탭 글자 띠 픽셀 기준 하위5% 4.96:1(이전 E65D4B38은 3.58:1).
internal fun editorCanvasInkArgb(selected: Boolean): Int = if (selected) 0xF52E2218.toInt() else 0xFF524130.toInt()

internal data class EditorCanvasRegion(val offset: IntOffset, val size: IntSize)

/** 동일 배율 crop. 라벨이 커져도 원본 경계 밖 반복/찌그러짐은 만들지 않는다. */
internal fun editorCanvasRegion(widthDp: Float, heightDp: Float, index: Int): EditorCanvasRegion {
    val w = widthDp.coerceAtLeast(1f)
    val h = heightDp.coerceAtLeast(1f)
    val pixelsPerDp = minOf(4f, 768f / maxOf(w, h))
    val sw = (w * pixelsPerDp).roundToInt().coerceIn(1, 768)
    val sh = (h * pixelsPerDp).roundToInt().coerceIn(1, 768)
    val x = ((index * 19 % 132) * 4).coerceIn(0, 768 - sw)
    val y = ((index * 31 % 120) * 4).coerceIn(0, 768 - sh)
    return EditorCanvasRegion(IntOffset(x, y), IntSize(sw, sh))
}

private fun clothBrightness(value: Float) = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    value, 0f, 0f, 0f, 0f, 0f, value, 0f, 0f, 0f,
    0f, 0f, value, 0f, 0f, 0f, 0f, 0f, 1f, 0f
)))

internal fun Modifier.editorCanvasLabel(surface: ImageBitmap, fold: ImageBitmap, index: Int, selected: Boolean) = drawWithCache {
    val drawing = EditorCanvasDrawing(size, density, index, selected)
    onDrawBehind { with(drawing) { draw(surface, fold) } }
}

/** 실제 DrawScope 경로를 JVM NATIVE Canvas에서도 같은 코드로 검증한다. */
internal class EditorCanvasDrawing(private val size: Size, density: Float, index: Int, private val selected: Boolean) {
    val region = editorCanvasRegion(size.width / density, size.height / density, index)
    val dest = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
    val radius = 1.5f * density
    val outline = Path().apply {
        moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height - radius)
        quadraticTo(size.width, size.height, size.width - radius, size.height)
        lineTo(radius, size.height); quadraticTo(0f, size.height, 0f, size.height - radius); close()
    }
    val shade = clothBrightness(if (selected) 1f else .93f)
    val foldHeight = minOf(5f * density, size.height)
    // 아래에서만 세로 결을 압축한다. alpha가 증가하는 band로 위 경계를 부드럽게 잇는다.
    val bands = (0 until 12).map { i ->
        val srcH = (foldHeight / size.height * region.size.height * 2.667f).roundToInt().coerceIn(12, region.size.height)
        val y0 = region.offset.y + region.size.height - srcH + i * srcH / 12
        val y1 = region.offset.y + region.size.height - srcH + (i + 1) * srcH / 12
        Triple(IntOffset(region.offset.x, y0), IntSize(region.size.width, (y1 - y0).coerceAtLeast(1)),
            IntOffset(0, (size.height - foldHeight + i * foldHeight / 12).roundToInt()))
    }
    fun DrawScope.draw(surface: ImageBitmap, fold: ImageBitmap) {
        // 접촉 그림자는 외곽 아래 얕은 층으로만 표현한다. 테두리 stroke 없음.
        for (i in 4 downTo 1) translate(top = (.35f * i + if (selected) .7f else .3f).dp.toPx()) {
            drawPath(outline, Color(0xFF493B29), alpha = .025f + if (selected) .008f else 0f)
        }
        clipPath(outline) {
            drawImage(surface, region.offset, region.size, dstSize = dest, colorFilter = shade, filterQuality = FilterQuality.High)
            bands.forEachIndexed { i, (offset, sourceSize, position) ->
                val nextY = (size.height - foldHeight + (i + 1) * foldHeight / 12).roundToInt()
                drawImage(surface, offset, sourceSize, dstOffset = position,
                    dstSize = IntSize(dest.width, (nextY - position.y).coerceAtLeast(1)),
                    alpha = (i / 5f).coerceAtMost(1f), colorFilter = shade, filterQuality = FilterQuality.High)
            }
            drawImage(fold, dstSize = dest, filterQuality = FilterQuality.High)
        }
    }
}

internal fun Modifier.editorCanvasHem(surface: ImageBitmap, count: Int) = drawWithCache {
    val filter = clothBrightness(.86f)
    val cells = (0 until count).map { i ->
        val left = (i * size.width / count).roundToInt()
        val right = ((i + 1) * size.width / count).roundToInt()
        Triple(left, right - left, editorCanvasRegion((right - left) / density, size.height / density, i))
    }
    onDrawBehind {
        cells.forEach { (left, width, region) ->
            drawImage(surface, region.offset, region.size, dstOffset = IntOffset(left, 0),
                dstSize = IntSize(width, size.height.roundToInt()), colorFilter = filter, filterQuality = FilterQuality.High)
        }
        drawRect(Color(0x22776348))
        var x = 0f
        while (x < size.width) {
            drawLine(Color(0x736B583E), Offset(x, 7.dp.toPx()), Offset(minOf(x + 3.dp.toPx(), size.width), 7.dp.toPx()), 1.dp.toPx())
            x += 6.dp.toPx()
        }
        drawRect(Color(0x18493B29), Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
    }
}

/** 기능바 범위의 설정 관찰. 다른 도구의 공용 helper는 수정하지 않는다. */
@Composable
internal fun rememberEditorToolbarReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    fun read() = runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    var reduced by remember(resolver) { mutableStateOf(read()) }
    DisposableEffect(resolver, lifecycle) {
        val setting = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { reduced = read() }
        }
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) reduced = read() }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, setting)
        lifecycle.addObserver(observer)
        onDispose { resolver.unregisterContentObserver(setting); lifecycle.removeObserver(observer) }
    }
    return reduced
}
