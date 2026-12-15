package com.postcardmemory.ui.detail.inkpad

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import com.postcardmemory.ui.theme.GraphiteAccent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import com.postcardmemory.R
import com.postcardmemory.ui.components.sealImageRes
import com.postcardmemory.ui.detail.SealType
import com.postcardmemory.ui.gallery.rememberSystemReducedMotion
import kotlin.math.roundToInt

/** 작업대에 놓이는 미니 도장 순서(도장 종류 목록 순서 그대로). */
val MINI_STAMP_BENCH_TYPES: List<SealType> = SealType.entries.filter { it.isMiniStamp }

/*
 * 163일차 확정 배치(B안): 위 칸에 도장 4개를 나란히 세우고 아래 칸 가운데서 인주를 묻힌다.
 * 값은 첫 도장 발에서 화면 오른쪽·아래로 잰 mm이고, 정사영 바닥 좌표로 바꿔 쓴다.
 */
private const val STAMP_PITCH_MM = 35.2f
private const val PAD_RIGHT_MM = 48.2f
private const val PAD_DOWN_MM = 50f
private const val SHELF_BOTTOM_MM = 10f
private const val BENCH_MARGIN_DP = 6f
/** 들어 올린 도장이 작업대 위쪽으로 잠깐 넘어가도 잘리지 않게 그리는 여유. */
internal const val BENCH_LIFT_OVERFLOW_DP = 32f
/** 도장이 지나치게 커지지 않게 막는 최대 배율(dp/mm). 넓은 창에서는 가운데에 둔다. */
internal const val MAX_DP_PER_MM = 2.2f

/** 화면에서 (오른쪽, 아래)로 [rightMm], [downMm]인 바닥 지점의 세계 (x, z). */
private fun floorAt(rightMm: Float, downMm: Float): FloatArray {
    val r = InkpadGeo.camR
    val u = InkpadGeo.camU
    val det = -r[0] * u[2] + r[2] * u[0]
    return floatArrayOf((-u[2] * rightMm - r[2] * downMm) / det, (r[0] * downMm + u[0] * rightMm) / det)
}

internal val MINI_BENCH_POSITIONS = List(4) { floorAt(it * STAMP_PITCH_MM, 0f) }
internal val MINI_BENCH_PAD_POS = floorAt(PAD_RIGHT_MM, PAD_DOWN_MM)

/**
 * 쉬는 도장과 인주통이 [widthPx] 안에 들어가게 맞춘 화면 투영. 한 화면에 도장이 다 보이도록 높이를 아끼고,
 * 들어 올리는 동안만 위쪽 [BENCH_LIFT_OVERFLOW_DP] 안에서 넘어간다.
 */
internal fun fitMiniBenchStage(widthPx: Float, density: Float): InkpadStage {
    val probe = InkpadStage(1000f, 1000f, 1f, floatArrayOf(0f, 0f, 0f), MINI_BENCH_PAD_POS)
    val b = miniBenchBounds(probe)
    val margin = BENCH_MARGIN_DP * density
    val pxPerMm = minOf((widthPx - 2f * margin) / b.width, MAX_DP_PER_MM * density)
    val heightPx = b.height * pxPerMm + 2f * margin
    // InkpadStage는 중심점을 화면 (50%, 55%)에 둔다. 그 자리에 올 바닥 지점을 거꾸로 구한다
    val origin = probe.project(0f, 0f, 0f)
    val down = (b.center.y - origin.y) + (heightPx * 0.55f - heightPx / 2f) / pxPerMm
    val center = floorAt(b.center.x - origin.x, down)
    return InkpadStage(widthPx, heightPx, pxPerMm, floatArrayOf(center[0], 0f, center[1]), MINI_BENCH_PAD_POS)
}

private fun union(a: Rect, b: Rect) = Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))

/** 도장 몸체 이미지(344×371)가 [w]에 있을 때의 화면 사각형. */
internal fun stampImageBounds(stage: InkpadStage, w: FloatArray): Rect {
    val tl = stage.project(w[0], w[1], w[2]) - InkpadGeo.fFoot * stage.imageScale
    return Rect(tl.x, tl.y, tl.x + 344f * stage.imageScale, tl.y + 371f * stage.imageScale)
}

internal fun miniBenchBounds(stage: InkpadStage): Rect {
    val padFoot = stage.project(MINI_BENCH_PAD_POS[0], 0f, MINI_BENCH_PAD_POS[1])
    val ptl = padFoot - InkpadGeo.p1Foot * stage.imageScale
    val pad = Rect(ptl.x, ptl.y, ptl.x + 602f * stage.imageScale, ptl.y + 344f * stage.imageScale)
    return MINI_BENCH_POSITIONS.map { p -> stampImageBounds(stage, floatArrayOf(p[0], 0f, p[1])) }.fold(pad, ::union)
}

/** 위 수납 칸(옅은 바닥면). */
private fun miniBenchShelf(stage: InkpadStage): Rect {
    val first = stampImageBounds(stage, floatArrayOf(MINI_BENCH_POSITIONS.first()[0], 0f, MINI_BENCH_POSITIONS.first()[1]))
    val last = stampImageBounds(stage, floatArrayOf(MINI_BENCH_POSITIONS.last()[0], 0f, MINI_BENCH_POSITIONS.last()[1]))
    val foot = stage.project(MINI_BENCH_POSITIONS.first()[0], 0f, MINI_BENCH_POSITIONS.first()[1])
    return Rect(first.left, miniBenchBounds(stage).top, last.right, foot.y + SHELF_BOTTOM_MM * stage.pxPerMm)
}

/** [index]번째 도장을 누르는 칸. 이웃 칸과 맞닿을 뿐 겹치지 않고, 도장을 옮긴 뒤에도 원래 자리에 있다. */
internal fun miniStampTouchRect(stage: InkpadStage, index: Int): IntRect {
    val foot = stage.project(MINI_BENCH_POSITIONS[index][0], 0f, MINI_BENCH_POSITIONS[index][1])
    val first = stage.project(MINI_BENCH_POSITIONS[0][0], 0f, MINI_BENCH_POSITIONS[0][1])
    fun edge(i: Int) = (first.x + (i - 0.5f) * STAMP_PITCH_MM * stage.pxPerMm).roundToInt()
    val image = stampImageBounds(stage, floatArrayOf(MINI_BENCH_POSITIONS[index][0], 0f, MINI_BENCH_POSITIONS[index][1]))
    return IntRect(edge(index), image.top.roundToInt(), edge(index + 1), (foot.y + SHELF_BOTTOM_MM * stage.pxPerMm).roundToInt())
}

private fun decodeUnscaled(res: Resources, id: Int, sample: Int = 1): ImageBitmap =
    BitmapFactory.decodeResource(
        res,
        id,
        BitmapFactory.Options().apply {
            inScaled = false
            inSampleSize = sample
        }
    ).asImageBitmap()

/** 엽서에 찍는 장면에서 쓰는 몸체와 라벨 문양. 작업대와 같은 이미지 파일을 읽는다. */
internal class HeldMiniStampImages(val body: ImageBitmap, val pattern: ImageBitmap)

/** 미니 도장이 아니면 null(전용 몸체가 없는 큰 소인은 기존 손 연출). */
@Composable
internal fun rememberHeldMiniStampImages(type: SealType?): HeldMiniStampImages? {
    val res = LocalContext.current.resources
    return remember(res, type) {
        type?.takeIf { it.isMiniStamp }?.let {
            HeldMiniStampImages(decodeUnscaled(res, R.drawable.inkpad_bench_mini_stamp_body), decodeUnscaled(res, sealImageRes(it)!!, sample = 2))
        }
    }
}

private class MiniBenchImages(val stampBody: ImageBitmap, val padBody: ImageBitmap, val ink: InkLayerCache, val patterns: List<ImageBitmap>)

@Composable
private fun rememberMiniBenchImages(): MiniBenchImages {
    val res = LocalContext.current.resources
    return remember(res) {
        fun decode(id: Int, sample: Int = 1) = decodeUnscaled(res, id, sample)
        MiniBenchImages(
            stampBody = decode(R.drawable.inkpad_bench_mini_stamp_body),
            padBody = decode(R.drawable.inkpad_bench_pad_body),
            ink = InkLayerCache(decode(R.drawable.inkpad_bench_ink_shade), decode(R.drawable.inkpad_bench_ink_gloss)),
            // 엽서에 찍히는 것과 같은 문양 이미지. 라벨 칸은 작아서 반으로 줄여 읽는다(밀도 확대 없이).
            patterns = MINI_STAMP_BENCH_TYPES.map { decode(sealImageRes(it)!!, sample = 2) }
        )
    }
}

/**
 * 고른 도장이 자리를 잡을 때까지 프레임마다 상태를 진행하고 그 프레임의 햅틱 신호만 바로 울린다.
 * 이 코루틴이 취소되면(화면 닫힘) 그 뒤로는 어떤 신호도 울리지 않는다 — 미리 예약해 두는 진동이 없다.
 * [clockBase]는 첫 프레임 시각(없으면 음수)으로, 도장을 바꿔 다시 시작해도 같은 시간축을 쓴다.
 */
internal suspend fun driveInkBench(
    state: MiniStampInkBenchState,
    clockBase: LongArray,
    selectedIndex: Int?,
    immediate: Boolean,
    playCue: (InkBenchCue) -> Unit,
    onFrame: (nowMs: Float) -> Unit
) {
    val t0 = withFrameNanos { it }
    if (clockBase[0] < 0L) clockBase[0] = t0
    fun ms(n: Long) = (n - clockBase[0]) / 1_000_000f
    if (immediate) {
        state.showReady(selectedIndex, ms(t0))
    } else {
        // 고르는 순간과 접촉·분리가 같은 프레임에 겹쳐도 신호를 버리지 않는다
        state.select(selectedIndex, ms(t0)).forEach(playCue)
    }
    onFrame(ms(t0))
    while (state.needsFrames()) {
        val n = withFrameNanos { it }
        state.update(ms(n)).forEach(playCue)
        onFrame(ms(n))
    }
}

private val NOT_SHOWN = Any()

@Composable
private fun rememberInkpadCuePlayer(): (InkBenchCue) -> Unit {
    val context = LocalContext.current
    return remember(context) { MiniStampInkHaptics(context)::play }
}

/**
 * 162~163일차 미니 도장 작업대. 위 칸에 미니 도장 4개, 아래 칸에 열린 인주통이 있고, [selectedType]이 미니 도장이면
 * 그 도장이 들려 인주에 한 번 꾹 눌린 뒤 "찍을 준비"로 인주 위에 떠 있다.
 *
 * - 저장하지 않는다. 화면 상태일 뿐이며 엽서의 도장 데이터·색은 호출부의 초안 그대로다.
 * - [startReady]가 true면 처음 보여 줄 때와 [showKey]가 바뀔 때 눌리는 움직임·햅틱 없이 바로 그 상태로 둔다
 *   (이미 고른 도장, 찍은 도장 편집 시작·끝).
 * - 시스템 애니메이션이 꺼져 있으면 항상 움직임·햅틱 없이 바로 "찍을 준비"로 둔다.
 * - [onStampClick]을 주면 도장 몸체를 눌러 고를 수 있다(접근성: 버튼·선택 상태).
 * - 화면에서 사라지면 프레임 루프가 끝나 남은 햅틱이 없다(진동은 그 프레임에서만 바로 호출).
 * - 인주를 묻혀 집을 수 있게 되면 [onReadyChange]로 알리고, [dragListener]를 주면 그 도장을 끌어 옮길 수 있다.
 * - [playCue]는 햅틱 실행부다. 기본값이 확정 햅틱이고, 테스트에서만 기록용으로 바꾼다.
 */
@Composable
internal fun MiniStampInkBench(
    selectedType: SealType?,
    inkArgb: Long,
    modifier: Modifier = Modifier,
    startReady: Boolean = false,
    showKey: Any? = null,
    enabled: Boolean = true,
    onStampClick: ((SealType) -> Unit)? = null,
    onReadyChange: (SealType?) -> Unit = {},
    /** 도장이 작업대를 떠나 있으면(끄는 중·엽서에 찍는 중) 같은 도장이 두 개로 보이지 않게 숨긴다. */
    isStampAway: Boolean = false,
    dragListener: MiniStampDragListener? = null,
    playCue: (InkBenchCue) -> Unit = rememberInkpadCuePlayer()
) {
    val density = LocalDensity.current
    val images = rememberMiniBenchImages()
    val currentPlayCue by rememberUpdatedState(playCue)
    val reduceMotion = rememberSystemReducedMotion()
    val state = remember { MiniStampInkBenchState(MINI_STAMP_BENCH_TYPES.size) }
    val nowState = remember { mutableFloatStateOf(0f) }
    val redraw = remember { mutableIntStateOf(0) }
    val clockBase = remember { longArrayOf(-1L) }
    val ready = remember { mutableStateOf<Int?>(null) }
    val currentOnReady by rememberUpdatedState(onReadyChange)
    val shownKey = remember { arrayOf<Any?>(NOT_SHOWN) }
    val selectedIndex = selectedType?.let { MINI_STAMP_BENCH_TYPES.indexOf(it) }?.takeIf { it >= 0 }

    LaunchedEffect(selectedIndex, reduceMotion, showKey) {
        val immediate = reduceMotion || (startReady && shownKey[0] != showKey)
        shownKey[0] = showKey
        driveInkBench(state, clockBase, selectedIndex, immediate, { currentPlayCue(it) }) {
            nowState.floatValue = it
            ready.value = state.readyIndex
        }
        redraw.intValue++
    }

    LaunchedEffect(ready.value) { currentOnReady(ready.value?.let { MINI_STAMP_BENCH_TYPES[it] }) }

    val inkLayer = remember(inkArgb) { images.ink.get(inkArgb, InkLook.CONFIRMED) }
    val inkColor = Color(inkArgb)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val stage = remember(widthPx, density.density) { fitMiniBenchStage(widthPx, density.density) }
        val shelf = remember(stage) { miniBenchShelf(stage) }
        val heightDp: Dp = with(density) { stage.height.toDp() }
        Box(modifier = Modifier.fillMaxWidth().height(heightDp)) {
            Canvas(modifier = Modifier.fillMaxSize().clearAndSetSemantics { }) {
                redraw.intValue
                val now = nowState.floatValue
                drawRect(Brush.verticalGradient(listOf(Color(0xFFF3ECDF), Color(0xFFE6DAC4))))
                drawRect(Color(0x17785A32), shelf.topLeft, shelf.size)
                clipRect(top = -BENCH_LIFT_OVERFLOW_DP * this.density) {
                    drawInkpadBench(
                        stage,
                        MINI_BENCH_POSITIONS,
                        state.activeIndex,
                        if (isStampAway) null else state.activeWorld(MINI_BENCH_POSITIONS, MINI_BENCH_PAD_POS, now),
                        state.pose(now),
                        images.stampBody,
                        images.padBody,
                        inkLayer,
                        images.patterns,
                        inkColor,
                        background = false
                    )
                }
            }
            if (onStampClick != null) {
                MINI_STAMP_BENCH_TYPES.forEachIndexed { i, type ->
                    val r = miniStampTouchRect(stage, i)
                    Box(
                        modifier =
                            Modifier
                                .offset { IntOffset(r.left, r.top) }
                                .size(with(density) { r.width.toDp() }, with(density) { r.height.toDp() })
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "${type.label} 미니 도장"
                                    selected = type == selectedType
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    enabled = enabled
                                ) { onStampClick(type) }
                    )
                }
            }
            val readyIndex = ready.value
            if (dragListener != null && readyIndex != null) {
                MiniStampDragHandle(stage, readyIndex, enabled, dragListener)
                if (!isStampAway) {
                    Text(
                        text = "엽서로 끌어서 찍어봐.",
                        color = GraphiteAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                    )
                }
            }
        }
    }
}

/** 인주를 묻힌 도장을 끄는 동안의 알림. 좌표는 모두 화면(root) 기준 px. */
internal interface MiniStampDragListener {
    /** [finger] = 손가락, [foot] = 집는 순간 작업대에 떠 있던 도장 발바닥 중심. */
    fun onStart(finger: Offset, foot: Offset)
    fun onMove(finger: Offset)
    fun onDrop()
    fun onCancel()
}

@Composable
private fun MiniStampDragHandle(stage: InkpadStage, index: Int, enabled: Boolean, listener: MiniStampDragListener) {
    val density = LocalDensity.current
    val current by rememberUpdatedState(listener)
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val world = inkpadPressPos(MINI_BENCH_PAD_POS, null)
    val r = stampImageBounds(stage, world)
    val footInHandle = stage.project(world[0], world[1], world[2]) - r.topLeft
    Box(
        modifier =
            Modifier
                .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
                .size(with(density) { r.width.toDp() }, with(density) { r.height.toDp() })
                .onGloballyPositioned { coordinates[0] = it }
                .pointerInput(index, enabled, footInHandle) {
                    if (!enabled) return@pointerInput
                    fun root(p: Offset) = coordinates[0]?.takeIf { it.isAttached }?.localToRoot(p)
                    detectDragGestures(
                        onDragStart = { p ->
                            val finger = root(p)
                            val foot = root(footInHandle)
                            if (finger != null && foot != null) current.onStart(finger, foot)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            root(change.position)?.let { current.onMove(it) }
                        },
                        onDragEnd = { current.onDrop() },
                        onDragCancel = { current.onCancel() }
                    )
                }
    )
}
