package com.postcardmemory.ui.detail

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** 뒤에 겹친 쪽이 오른쪽으로 보이는 폭. */
internal const val PHOTO_ALBUM_STACK_DP = 6
internal const val PHOTO_ALBUM_INDEX_GAP_DP = 4

private const val PAPER_TILE_PX = 640
private const val PAPER_PX_PER_DP = 3f
private val PAPER_BASE = Color(0xFFFAF3E5)

/** 뒤쪽 종이는 같은 무늬를 어둡게 물들여 쓴다. 타일을 하나만 들고 있기 위해서다. */
private val PAPER_BACK_TINT = Color(0xFFEBE5DB)

/**
 * 오돌토돌한 면 종이 타일. 이미지 파일 없이 한 번만 만들어 앱이 떠 있는 동안 쓴다.
 * 격자 끝을 처음과 잇고 섬유를 가장자리 너머로도 찍어, 반복해도 이음매가 없다.
 */
internal object PhotoAlbumPaper {
    @Volatile
    var cached: ImageBitmap? = null
        private set

    fun obtain(): ImageBitmap = cached ?: synchronized(this) {
        cached ?: create().asImageBitmap().also { cached = it }
    }

    internal fun create(size: Int = PAPER_TILE_PX): Bitmap {
        val height = FloatArray(size * size)
        listOf(size / 11 to 1f, size / 6 to .7f, size / 3 to .35f)
            .forEachIndexed { index, (cells, weight) ->
                addTileNoise(height, size, cells, weight, 17 * (index + 1))
            }
        val random = Random(5)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val above = ((y - 2 + size) % size) * size
            for (x in 0 until size) {
                val light = height[y * size + x] - height[above + (x - 2 + size) % size]
                val shade = light * 17f + (random.nextFloat() - .5f) * 5f
                pixels[y * size + x] = (0xFF shl 24) or
                    (channel(250f + shade) shl 16) or
                    (channel(243f + shade) shl 8) or
                    channel(229f + shade * .92f)
            }
        }
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        drawFibers(bitmap, random)
        return bitmap
    }

    private fun channel(value: Float) = value.roundToInt().coerceIn(0, 255)

    private fun addTileNoise(target: FloatArray, size: Int, cells: Int, weight: Float, seed: Int) {
        val random = Random(seed)
        val grid = FloatArray(cells * cells) { random.nextFloat() }
        val step = cells / size.toFloat()
        for (y in 0 until size) {
            val gridY = y * step
            val row = gridY.toInt().coerceAtMost(cells - 1)
            val v = smooth(gridY - row)
            val top = row * cells
            val bottom = (row + 1) % cells * cells
            for (x in 0 until size) {
                val gridX = x * step
                val column = gridX.toInt().coerceAtMost(cells - 1)
                val next = (column + 1) % cells
                val u = smooth(gridX - column)
                val upper = grid[top + column] + (grid[top + next] - grid[top + column]) * u
                val lower = grid[bottom + column] + (grid[bottom + next] - grid[bottom + column]) * u
                target[y * size + x] += (upper + (lower - upper) * v) * weight
            }
        }
    }

    private fun smooth(value: Float) = value * value * (3f - 2f * value)

    private fun drawFibers(bitmap: Bitmap, random: Random) {
        val size = bitmap.width
        val canvas = AndroidCanvas(bitmap)
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
        }
        repeat(120) {
            val x = random.nextFloat() * size
            val y = random.nextFloat() * size
            val angle = random.nextFloat() * 6.28f
            val length = 8f + random.nextFloat() * 20f
            val bendX = (random.nextFloat() - .5f) * 9f
            val bendY = (random.nextFloat() - .5f) * 9f
            paint.color = if (random.nextFloat() < .55f) 0xFFA08A68.toInt() else 0xFFFFFFFF.toInt()
            paint.alpha = (255 * .2f * (.4f + random.nextFloat())).roundToInt()
            paint.strokeWidth = .7f + random.nextFloat() * 1.1f
            val path = AndroidPath().apply {
                moveTo(x, y)
                quadTo(
                    x + cos(angle) * length / 2 + bendX,
                    y + sin(angle) * length / 2 + bendY,
                    x + cos(angle) * length,
                    y + sin(angle) * length
                )
            }
            for (dx in intArrayOf(-size, 0, size)) for (dy in intArrayOf(-size, 0, size)) {
                canvas.save()
                canvas.translate(dx.toFloat(), dy.toFloat())
                canvas.drawPath(path, paint)
                canvas.restore()
            }
        }
    }
}

/** 손으로 자른 듯 [jitter] 안에서만 흔들리는 윤곽. 같은 씨앗이면 항상 같은 모양이다. */
internal fun photoAlbumCutPath(corners: List<Offset>, seed: Int, density: Float): Path {
    val random = Random(seed)
    val jitter = .5f * density
    val path = Path()
    var started = false
    corners.forEachIndexed { index, from ->
        val to = corners[(index + 1) % corners.size]
        val steps = max(1, (hypot(to.x - from.x, to.y - from.y) / (9f * density)).roundToInt())
        for (step in 0 until steps) {
            val x = from.x + (to.x - from.x) * step / steps + (random.nextFloat() - .5f) * jitter
            val y = from.y + (to.y - from.y) * step / steps + (random.nextFloat() - .5f) * jitter
            if (started) path.lineTo(x, y) else path.moveTo(x, y)
            started = true
        }
    }
    path.close()
    return path
}

private fun rectCorners(left: Float, top: Float, right: Float, bottom: Float) =
    listOf(Offset(left, top), Offset(right, top), Offset(right, bottom), Offset(left, bottom))

/** 쪽과 고른 색인을 한 장으로 잇는 꼭짓점. 맨 앞·맨 뒤 색인에서는 겹치는 점을 뺀다. */
internal fun photoAlbumPageCorners(
    pageWidth: Float,
    pageHeight: Float,
    totalHeight: Float,
    indexLeft: Float,
    indexRight: Float
): List<Offset> {
    val corners = listOf(
        Offset(0f, 0f), Offset(pageWidth, 0f), Offset(pageWidth, pageHeight),
        Offset(indexRight, pageHeight), Offset(indexRight, totalHeight),
        Offset(indexLeft, totalHeight), Offset(indexLeft, pageHeight), Offset(0f, pageHeight)
    )
    return corners.filterIndexed { index, corner ->
        index == 0 || abs(corner.x - corners[index - 1].x) > .5f || abs(corner.y - corners[index - 1].y) > .5f
    }
}

internal fun Modifier.photoAlbumSheet(
    paper: ImageBitmap?,
    cloth: ImageBitmap,
    selectedIndex: Int,
    indexHeight: Dp
): Modifier = drawWithCache {
    val drawing = PhotoAlbumSheetDrawing(size, density, indexHeight.toPx(), selectedIndex, paper)
    onDrawBehind { with(drawing) { draw(cloth) } }
}

/** 실제 앱과 JVM 렌더 테스트가 같은 코드로 그리도록 DrawScope 그리기만 모아 둔다. */
internal class PhotoAlbumSheetDrawing(
    size: Size,
    private val density: Float,
    indexHeight: Float,
    selectedIndex: Int,
    paper: ImageBitmap?
) {
    private val pageWidth = size.width - PHOTO_ALBUM_STACK_DP * density
    private val pageHeight = size.height - indexHeight
    private val gap = PHOTO_ALBUM_INDEX_GAP_DP * density
    private val indexWidth = (pageWidth - gap * 3) / 4
    private val paperBrush: Brush? = paper?.let {
        val shader = ImageShader(it, TileMode.Repeated, TileMode.Repeated)
        val scale = density / PAPER_PX_PER_DP
        shader.setLocalMatrix(android.graphics.Matrix().apply { setScale(scale, scale) })
        ShaderBrush(shader)
    }
    private val stack = listOf(6f, 3f).map { offset ->
        val shift = offset * density
        photoAlbumCutPath(
            rectCorners(shift, shift * .6f, pageWidth + shift, pageHeight + density),
            offset.toInt(), density
        )
    }
    private val backIndexes = (0 until 4).filter { it != selectedIndex }.map { index ->
        val left = index * (indexWidth + gap)
        photoAlbumCutPath(
            rectCorners(left, pageHeight - 14 * density, left + indexWidth, size.height - 5 * density),
            index + 20, density
        )
    }
    private val page = (selectedIndex * (indexWidth + gap)).let { left ->
        photoAlbumCutPath(
            photoAlbumPageCorners(pageWidth, pageHeight, size.height - density, left, left + indexWidth),
            selectedIndex + 40, density
        )
    }
    private val spine = photoAlbumCutPath(
        rectCorners(-2 * density, -density, 20 * density, pageHeight + density), 77, density
    )
    private val spineRegion = editorCanvasRegion(22f, (pageHeight / density + 2f), 3)
    private val spineShade = Brush.horizontalGradient(
        0f to Color(0x383C2A18), .3f to Color(0x33FFFFFF), 1f to Color(0x1A3C2A18),
        startX = -2 * density, endX = 20 * density
    )

    fun DrawScope.draw(cloth: ImageBitmap) {
        stack.forEach { sheet(it, back = true, lift = 1.6f) }
        backIndexes.forEach { sheet(it, back = true, lift = 1.8f) }
        sheet(page, back = false, lift = 3.4f)
        drawSpine(cloth)
    }

    private fun DrawScope.contactShadow(path: Path, lift: Float) {
        for (step in 4 downTo 1) translate(top = lift * .4f * density) {
            drawPath(
                path = path,
                color = Color(0xFF49341E),
                alpha = .055f,
                style = Stroke(width = lift * .5f * step * density, join = StrokeJoin.Round)
            )
        }
    }

    private fun DrawScope.sheet(path: Path, back: Boolean, lift: Float) {
        contactShadow(path, lift)
        val tint = if (back) ColorFilter.tint(PAPER_BACK_TINT, BlendMode.Modulate) else null
        if (paperBrush != null) {
            drawPath(path, paperBrush, colorFilter = tint)
        } else {
            drawPath(path, PAPER_BASE, colorFilter = tint)
        }
        // 종이 두께: 왼쪽 위는 밝고 오른쪽 아래는 살짝 어둡다.
        clipPath(path) {
            translate(-.5f * density, -.6f * density) {
                drawPath(path, Color(0x614A341C), style = Stroke(1.4f * density))
            }
            translate(.7f * density, .8f * density) {
                drawPath(path, Color(0x8CFFFFFF), style = Stroke(density))
            }
        }
    }

    private fun DrawScope.drawSpine(cloth: ImageBitmap) {
        translate(left = .8f * density) { contactShadow(spine, 1.6f) }
        clipPath(spine) {
            drawImage(
                image = cloth,
                srcOffset = spineRegion.offset,
                srcSize = spineRegion.size,
                dstOffset = IntOffset((-2 * density).roundToInt(), -density.roundToInt()),
                dstSize = IntSize((22 * density).roundToInt() + 1, (pageHeight + 3 * density).roundToInt()),
                filterQuality = FilterQuality.High
            )
            drawRect(
                color = Color(0x29786242),
                topLeft = Offset(-2 * density, -density),
                size = Size(22 * density, pageHeight + 3 * density)
            )
            drawRect(
                brush = spineShade,
                topLeft = Offset(-2 * density, -density),
                size = Size(22 * density, pageHeight + 3 * density)
            )
        }
        val stitchX = 15.5f * density
        var y = 4 * density
        while (y < pageHeight - 3 * density) {
            drawLine(
                color = Color(0xB36B583E),
                start = Offset(stitchX, y),
                end = Offset(stitchX, minOf(y + 3.2f * density, pageHeight - 3 * density)),
                strokeWidth = density
            )
            y += 6.2f * density
        }
    }
}

/** 견본이 종이에 살짝 눌려 들어간 자리. */
internal fun DrawScope.drawPhotoAlbumRecess() {
    val inset = 2.dp.toPx()
    val dark = Color(0x475A4226)
    val light = Color(0xD9FFFFFF)
    val left = -inset
    val top = -inset
    val right = size.width + inset
    val bottom = size.height + inset
    val width = 1.dp.toPx()
    drawLine(dark, Offset(left, bottom), Offset(left, top), width)
    drawLine(dark, Offset(left, top), Offset(right, top), width)
    drawLine(light, Offset(right, top), Offset(right, bottom), width)
    drawLine(light, Offset(right, bottom), Offset(left, bottom), width)
}
