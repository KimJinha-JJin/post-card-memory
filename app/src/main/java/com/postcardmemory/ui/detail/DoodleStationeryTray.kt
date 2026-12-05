package com.postcardmemory.ui.detail

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.postcardmemory.R
import com.postcardmemory.ui.gallery.rememberSystemReducedMotion
import com.postcardmemory.utils.DoodleStrokeWidth
import com.postcardmemory.utils.DoodleTool
import com.postcardmemory.utils.doodleStrokeColorFor

/*
 * 152일차: 낙서 도구 선택 = 문구류 작업대(151·152일차 연구 목업 storage-depth "수정 구조" +
 * B 제품 일러스트). 목업 px 값을 0.7배로 줄여 옮겼다(작업대 210→148, 펜 160→112, 상승 24→17).
 * 작업대 크기는 152일차 실기기 QA에서 확정했다. 153일차 연필 P2·색연필 C1도 같은
 * [DoodleStationeryArt.Image] 경로로 표시하며 작업대 수치와 선택 정책은 유지한다.
 */

/** 이미지형 필기구 자원. 마스크가 있으면 그 부분이 현재 잉크 색으로 칠해진다(명암층 곱하기). */
internal data class DoodleToolImageArt(
    @DrawableRes val base: Int,
    @DrawableRes val mask: Int? = null,
    @DrawableRes val shade: Int? = null
)

internal sealed interface DoodleStationeryArt {
    data class Image(val art: DoodleToolImageArt) : DoodleStationeryArt
}

internal data class DoodleStationeryTool(
    val tool: DoodleTool,
    val name: String,
    /** 목업 높이(px) × 0.7. 너비는 이미지 비율을 따른다. */
    val height: Dp,
    val art: DoodleStationeryArt
)

/** 작업대 왼쪽부터의 순서. 저장되는 도구 이름과는 무관하다. */
internal val DOODLE_STATIONERY_TOOLS: List<DoodleStationeryTool> = listOf(
    DoodleStationeryTool(
        DoodleTool.PEN, "펜", 112.dp,
        DoodleStationeryArt.Image(
            DoodleToolImageArt(R.drawable.doodle_tool_pen, R.drawable.doodle_tool_pen_mask, R.drawable.doodle_tool_pen_shade)
        )
    ),
    DoodleStationeryTool(
        DoodleTool.HIGHLIGHTER, "형광펜", 98.dp,
        DoodleStationeryArt.Image(
            DoodleToolImageArt(
                R.drawable.doodle_tool_highlighter,
                R.drawable.doodle_tool_highlighter_mask,
                R.drawable.doodle_tool_highlighter_shade
            )
        )
    ),
    DoodleStationeryTool(
        DoodleTool.DOTTED, "점선", 112.dp,
        DoodleStationeryArt.Image(
            DoodleToolImageArt(R.drawable.doodle_tool_dotted, R.drawable.doodle_tool_dotted_mask, R.drawable.doodle_tool_dotted_shade)
        )
    ),
    DoodleStationeryTool(
        DoodleTool.PENCIL, "연필", 112.dp,
        DoodleStationeryArt.Image(DoodleToolImageArt(R.drawable.doodle_tool_pencil))
    ),
    DoodleStationeryTool(
        DoodleTool.COLORED_PENCIL, "색연필", 112.dp,
        DoodleStationeryArt.Image(
            DoodleToolImageArt(
                R.drawable.doodle_tool_colored_pencil,
                R.drawable.doodle_tool_colored_pencil_mask,
                R.drawable.doodle_tool_colored_pencil_shade
            )
        )
    ),
    // 지우개는 마스크가 없어 고정색이다.
    DoodleStationeryTool(
        DoodleTool.ERASER, "지우개", 63.dp,
        DoodleStationeryArt.Image(DoodleToolImageArt(R.drawable.doodle_tool_eraser))
    )
)

internal val DOODLE_TRAY_HEIGHT = 148.dp
internal val DOODLE_TOOL_LIFT = 17.dp
internal const val DOODLE_TOOL_MOTION_MS = 240
internal val DoodleToolMotionEasing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)
private val TrayInteriorTop = 20.dp
private val TraySideInset = 2.dp
private val ToolBaseline = 17.dp
private val TrayFrontHeight = 30.dp
private val TrayFrontRim = 2.dp

/** 같은 도구를 다시 누르면 내려놓아 선택 없음, 다른 도구면 그 도구로 바꾼다. */
internal fun nextDoodleToolSelection(current: DoodleTool?, tapped: DoodleTool): DoodleTool? =
    if (current == tapped) null else tapped

/** 획 하나가 처음부터 끝까지 쓰는 도구·색·굵기. 획을 시작할 때 한 번 정한다. */
internal data class DoodleStrokeStyle(
    val tool: DoodleTool,
    val colorArgb: Long,
    val width: DoodleStrokeWidth
)

/** 선택한 도구가 없으면 null — 새 획을 시작하지 않는다. */
internal fun doodleStrokeStyleAtStart(
    tool: DoodleTool?,
    selectedColorArgb: Long,
    width: DoodleStrokeWidth
): DoodleStrokeStyle? = tool?.let {
    DoodleStrokeStyle(tool = it, colorArgb = doodleStrokeColorFor(it, selectedColorArgb), width = width)
}

/**
 * 목업의 잉크 영역 합성(`.ink-area`: 잉크 색 바탕 위 명암층 multiply, 그 묶음을 마스크 알파로
 * 잘라 기본 이미지 위에 얹음)을 픽셀 단위로 옮긴 순수 계산. 입력·출력은 비곱셈 ARGB.
 */
internal fun compositeDoodleToolInk(base: IntArray, mask: IntArray, shade: IntArray, inkArgb: Int): IntArray {
    require(base.size == mask.size && base.size == shade.size)
    val inkR = (inkArgb ushr 16 and 0xFF) / 255f
    val inkG = (inkArgb ushr 8 and 0xFF) / 255f
    val inkB = (inkArgb and 0xFF) / 255f
    return IntArray(base.size) { i ->
        val m = (mask[i] ushr 24) / 255f
        val b = base[i]
        if (m <= 0f) return@IntArray b
        val s = shade[i]
        val sa = (s ushr 24) / 255f
        fun shaded(ink: Float, shadeChannel: Int) = ink * (1f - sa * (1f - shadeChannel / 255f))
        val cr = shaded(inkR, s ushr 16 and 0xFF)
        val cg = shaded(inkG, s ushr 8 and 0xFF)
        val cb = shaded(inkB, s and 0xFF)
        val ba = (b ushr 24) / 255f
        val outA = m + ba * (1f - m)
        fun over(top: Float, bottom: Int) =
            ((top * m + (bottom / 255f) * ba * (1f - m)) / outA * 255f + 0.5f).toInt().coerceIn(0, 255)
        val a = (outA * 255f + 0.5f).toInt().coerceIn(0, 255)
        (a shl 24) or (over(cr, b ushr 16 and 0xFF) shl 16) or (over(cg, b ushr 8 and 0xFF) shl 8) or over(cb, b and 0xFF)
    }
}

private class DecodedToolArt(val width: Int, val height: Int, val base: IntArray, val mask: IntArray?, val shade: IntArray?)

private fun decodePixels(resources: Resources, @DrawableRes id: Int): Triple<Int, Int, IntArray> {
    val options = BitmapFactory.Options().apply {
        inScaled = false
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val bitmap = BitmapFactory.decodeResource(resources, id, options)
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val result = Triple(bitmap.width, bitmap.height, pixels)
    bitmap.recycle()
    return result
}

private fun decodeToolArt(resources: Resources, art: DoodleToolImageArt): DecodedToolArt {
    val (w, h, base) = decodePixels(resources, art.base)
    fun layer(id: Int?): IntArray? = id?.let { decodePixels(resources, it) }?.let { (lw, lh, px) ->
        check(lw == w && lh == h) { "필기구 마스크·명암층 크기가 기본 이미지와 달라" }
        px
    }
    return DecodedToolArt(w, h, base, layer(art.mask), layer(art.shade))
}

@Composable
internal fun DoodleStationeryTray(
    selectedTool: DoodleTool?,
    inkColorArgb: Long,
    onToolTapped: (DoodleTool) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val reduceMotion = rememberSystemReducedMotion()
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
                .height(DOODLE_TRAY_HEIGHT)
        ) {
            // 작업대 바닥판(목업 .well-interior, 수정 구조).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = TrayInteriorTop, start = TraySideInset, end = TraySideInset)
                    .background(Brush.linearGradient(listOf(Color(0xFFF3ECDF), Color(0xFFE6DAC4))))
                    .drawBehind {
                        // 153일차 QA: 뒷판 외곽선은 "선으로 둘러싼 상자"처럼 보여 제거했다.
                        val inner = 5.dp.toPx()
                        drawRect(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0x18756044)),
                                startY = size.height - inner,
                                endY = size.height
                            ),
                            topLeft = Offset(0f, size.height - inner),
                            size = Size(size.width, inner)
                        )
                    }
            )
            Row(modifier = Modifier.fillMaxSize().padding(horizontal = TraySideInset)) {
                DOODLE_STATIONERY_TOOLS.forEach { item ->
                    DoodleStationerySlot(
                        item = item,
                        selected = item.tool == selectedTool,
                        inkColorArgb = inkColorArgb,
                        reduceMotion = reduceMotion,
                        enabled = enabled,
                        onTap = { onToolTapped(item.tool) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
            // 앞판(목업 .well-front): 필기구 아랫부분을 가리는 받침 턱. 터치는 뒤 칸이 받는다.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = TraySideInset)
                    .height(TrayFrontHeight)
                    .drawBehind {
                        val lift = 4.dp.toPx()
                        drawRect(
                            Brush.verticalGradient(listOf(Color.Transparent, Color(0x33695034)), startY = -lift, endY = 0f),
                            topLeft = Offset(0f, -lift),
                            size = Size(size.width, lift)
                        )
                        drawRect(Brush.verticalGradient(listOf(Color(0xFFE6D9C0), Color(0xFFD6C5A5))))
                        val rim = TrayFrontRim.toPx()
                        drawRect(Color(0xFFF4E9D3), size = Size(size.width, rim))
                        drawRect(Color(0x66B8A27C), topLeft = Offset(0f, rim), size = Size(size.width, 1.4.dp.toPx()))
                    }
            )
        }
        // 153일차 QA: 작업대 아래 도구명 글자는 제거했다. 이름은 접근성 설명(contentDescription)으로만 남는다.
    }
}

@Composable
private fun DoodleStationerySlot(
    item: DoodleStationeryTool,
    selected: Boolean,
    inkColorArgb: Long,
    reduceMotion: Boolean,
    enabled: Boolean,
    onTap: () -> Unit,
    modifier: Modifier
) {
    val lift by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(DOODLE_TOOL_MOTION_MS, easing = DoodleToolMotionEasing),
        label = "doodleToolLift"
    )
    Box(
        modifier = modifier
            .semantics {
                contentDescription = item.name
                this.selected = selected
                stateDescription = if (selected) "집어 듦" else "내려놓음"
            }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = ToolBaseline)
                .graphicsLayer { translationY = -lift * DOODLE_TOOL_LIFT.toPx() }
        ) {
            DoodleStationeryArtView(item = item, inkColorArgb = inkColorArgb, lift = lift)
        }
    }
}

@Composable
private fun DoodleStationeryArtView(item: DoodleStationeryTool, inkColorArgb: Long, lift: Float) {
    // 목업 drop-shadow 2,2,1 #473a2820 → 선택 3,5,2 #473a282e 를 0.7배로(흐림은 생략).
    val shadowX = (1.4f + 0.7f * lift).dp
    val shadowY = (1.4f + 2.1f * lift).dp
    val shadowColor = Color(0x47, 0x3A, 0x28, (0x20 + (0x2E - 0x20) * lift).toInt())
    when (val art = item.art) {
        is DoodleStationeryArt.Image -> {
            val resources = LocalContext.current.resources
            val decoded = remember(art.art) { decodeToolArt(resources, art.art) }
            val bitmap: ImageBitmap = remember(decoded, if (decoded.mask != null) inkColorArgb else 0L) {
                val pixels = if (decoded.mask != null && decoded.shade != null) {
                    compositeDoodleToolInk(decoded.base, decoded.mask, decoded.shade, inkColorArgb.toInt())
                } else {
                    decoded.base
                }
                Bitmap.createBitmap(pixels, decoded.width, decoded.height, Bitmap.Config.ARGB_8888).asImageBitmap()
            }
            val width = item.height * (decoded.width.toFloat() / decoded.height)
            Box(modifier = Modifier.size(width, item.height)) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().offset(shadowX, shadowY),
                    contentScale = ContentScale.FillBounds,
                    colorFilter = ColorFilter.tint(shadowColor),
                    filterQuality = FilterQuality.High
                )
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds,
                    filterQuality = FilterQuality.High
                )
            }
        }
    }
}
