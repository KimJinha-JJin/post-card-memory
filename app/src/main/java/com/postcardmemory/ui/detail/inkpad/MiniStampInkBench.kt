package com.postcardmemory.ui.detail.inkpad

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.postcardmemory.ui.detail.SealType
import com.postcardmemory.ui.gallery.rememberSystemReducedMotion
import kotlin.math.roundToInt

/** 작업대에 놓이는 도장 순서: 윗줄 미니 도장 4종, 이어서 인주통 양옆의 큰 소인 4종. */
internal val STAMP_BENCH_TYPES: List<SealType> = SealType.entries.sortedByDescending { it.isMiniStamp }

/*
 * 164일차 확정 배치(가안): 윗줄에 미니 도장 4개, 가운데에 공용 인주통, 그 양옆에 큰 소인 4개.
 * 값은 첫 미니 도장 발에서 화면 오른쪽·아래로 잰 mm이고, 정사영 바닥 좌표로 바꿔 쓴다.
 */
private const val STAMP_PITCH_MM = 35.2f
private const val PAD_RIGHT_MM = 52.8f
private const val PAD_DOWN_MM = 51f
private const val MINI_CELL_BOTTOM_MM = 10f
/** 큰 소인을 누르는 칸(발에서 양옆·위·아래). */
private const val LARGE_CELL_HALF_MM = 24f
private const val LARGE_CELL_TOP_MM = 28f
private const val LARGE_CELL_BOTTOM_MM = 11f
/** 인주통 아래, 물결 취소선과 AIR MAIL 사이에 잉크색 자리로 비워 둔 폭의 절반. */
private const val INK_SLOT_HALF_MM = 25f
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

/** [STAMP_BENCH_TYPES] 순서의 발 위치(세계 x, z). */
internal val STAMP_BENCH_POSITIONS: List<FloatArray> =
    STAMP_BENCH_TYPES.mapIndexed { i, type ->
        when (type) {
            SealType.CIRCLE_POSTMARK -> floorAt(2.2f, 42f)
            SealType.WAVE_CANCEL -> floorAt(1.6f, 83f)
            SealType.AIR_MAIL -> floorAt(102f, 83f)
            SealType.STAR -> floorAt(103.2f, 41f)
            SealType.DOG_PAW, SealType.PIGEON_TRACK, SealType.HEART, SealType.STAR_STAMP -> floorAt(i * STAMP_PITCH_MM, 0f)
        }
    }
internal val STAMP_BENCH_PAD_POS = floorAt(PAD_RIGHT_MM, PAD_DOWN_MM)

/**
 * 쉬는 도장과 인주통이 [widthPx] 안에 들어가게 맞춘 화면 투영. 한 화면에 도장이 다 보이도록 높이를 아끼고,
 * 들어 올리는 동안만 위쪽 [BENCH_LIFT_OVERFLOW_DP] 안에서 넘어간다.
 */
internal fun fitStampBenchStage(widthPx: Float, density: Float): InkpadStage {
    val probe = InkpadStage(1000f, 1000f, 1f, floatArrayOf(0f, 0f, 0f), STAMP_BENCH_PAD_POS)
    val b = stampBenchBounds(probe)
    val margin = BENCH_MARGIN_DP * density
    val pxPerMm = minOf((widthPx - 2f * margin) / b.width, MAX_DP_PER_MM * density)
    val heightPx = b.height * pxPerMm + 2f * margin
    // InkpadStage는 중심점을 화면 (50%, 55%)에 둔다. 그 자리에 올 바닥 지점을 거꾸로 구한다
    val origin = probe.project(0f, 0f, 0f)
    val down = (b.center.y - origin.y) + (heightPx * 0.55f - heightPx / 2f) / pxPerMm
    val center = floorAt(b.center.x - origin.x, down)
    return InkpadStage(widthPx, heightPx, pxPerMm, floatArrayOf(center[0], 0f, center[1]), STAMP_BENCH_PAD_POS)
}

private fun union(a: Rect, b: Rect) = Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))

/** 도장 몸체 이미지가 [w]에 있을 때의 화면 사각형. */
internal fun stampImageBounds(stage: InkpadStage, spec: InkStampSpec, w: FloatArray): Rect {
    val tl = stage.project(w[0], w[1], w[2]) - spec.imageFoot * stage.imageScale
    return Rect(tl.x, tl.y, tl.x + spec.imageWidth * stage.imageScale, tl.y + spec.imageHeight * stage.imageScale)
}

private fun restingBounds(stage: InkpadStage, index: Int): Rect =
    STAMP_BENCH_POSITIONS[index].let { p -> stampImageBounds(stage, STAMP_BENCH_TYPES[index].inkStampSpec, floatArrayOf(p[0], 0f, p[1])) }

/** 쉬는 도장 8개를 모두 담는 사각형(인주통은 그 안에 들어온다). */
internal fun stampBenchBounds(stage: InkpadStage): Rect = STAMP_BENCH_TYPES.indices.map { restingBounds(stage, it) }.reduce(::union)

/** [index]번째 도장을 누르는 칸. 이웃 칸과 맞닿을 뿐 겹치지 않고, 도장을 옮긴 뒤에도 원래 자리에 있다. */
internal fun stampTouchRect(stage: InkpadStage, index: Int): IntRect {
    fun mm(v: Float) = v * stage.pxPerMm
    val foot = STAMP_BENCH_POSITIONS[index].let { stage.project(it[0], 0f, it[1]) }
    if (!STAMP_BENCH_TYPES[index].isMiniStamp) {
        return IntRect(
            (foot.x - mm(LARGE_CELL_HALF_MM)).roundToInt(),
            (foot.y - mm(LARGE_CELL_TOP_MM)).roundToInt(),
            (foot.x + mm(LARGE_CELL_HALF_MM)).roundToInt(),
            (foot.y + mm(LARGE_CELL_BOTTOM_MM)).roundToInt()
        )
    }
    val first = STAMP_BENCH_POSITIONS[0].let { stage.project(it[0], 0f, it[1]) }
    fun edge(i: Int) = (first.x + mm((i - 0.5f) * STAMP_PITCH_MM)).roundToInt()
    return IntRect(edge(index), restingBounds(stage, index).top.roundToInt(), edge(index + 1), (foot.y + mm(MINI_CELL_BOTTOM_MM)).roundToInt())
}

/** 잉크색 고르기를 놓는 빈자리의 왼쪽..오른쪽(px). 양옆 도장의 누르는 칸과 겹치지 않는다. */
internal fun inkSlotRange(stage: InkpadStage): IntRange {
    val x = stage.project(STAMP_BENCH_PAD_POS[0], 0f, STAMP_BENCH_PAD_POS[1]).x
    val half = INK_SLOT_HALF_MM * stage.pxPerMm
    return (x - half).roundToInt()..(x + half).roundToInt()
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

private fun decodeStampArt(res: Resources, type: SealType, body: ImageBitmap = decodeUnscaled(res, type.inkStampSpec.bodyRes)) =
    InkStampArt(
        spec = type.inkStampSpec,
        body = body,
        // 미니 도장 문양은 엽서용 큰 이미지라 작은 라벨 칸에 맞춰 반으로 줄여 읽는다(밀도 확대 없이)
        pattern = decodeUnscaled(res, type.inkStampLabelRes, sample = if (type.isMiniStamp) 2 else 1)
    )

/** 엽서에 찍는 장면에서 쓰는 도장 그림. 작업대와 같은 이미지 파일을 읽는다. [type]이 null(앱 첫 화면의 손 연출)이면 null. */
@Composable
internal fun rememberHeldStampArt(type: SealType?): InkStampArt? {
    val res = LocalContext.current.resources
    return remember(res, type) { type?.let { decodeStampArt(res, it) } }
}

private class StampBenchImages(val stamps: List<InkStampArt>, val padBody: ImageBitmap, val ink: InkLayerCache)

@Composable
private fun rememberStampBenchImages(): StampBenchImages {
    val res = LocalContext.current.resources
    return remember(res) {
        // 미니 도장 4개는 같은 몸체 이미지를 한 장만 읽어 함께 쓴다
        val bodies = STAMP_BENCH_TYPES.map { it.inkStampSpec.bodyRes }.distinct().associateWith { decodeUnscaled(res, it) }
        StampBenchImages(
            stamps = STAMP_BENCH_TYPES.map { decodeStampArt(res, it, bodies.getValue(it.inkStampSpec.bodyRes)) },
            padBody = decodeUnscaled(res, R.drawable.inkpad_bench_wide_pad_body),
            ink =
                InkLayerCache(
                    decodeUnscaled(res, R.drawable.inkpad_bench_wide_ink_shade),
                    decodeUnscaled(res, R.drawable.inkpad_bench_wide_ink_gloss)
                )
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
 * 162~164일차 도장 작업대. 윗줄에 미니 도장 4개, 열린 공용 인주통 양옆에 큰 소인 4개가 있고, [selectedType]을 주면
 * 그 도장이 들려 인주에 한 번 꾹 눌린 뒤 "찍을 준비"로 인주 위에 떠 있다.
 *
 * - 저장하지 않는다. 화면 상태일 뿐이며 엽서의 도장 데이터·색은 호출부의 초안 그대로다.
 * - [startReady]가 true면 처음 보여 줄 때와 [showKey]가 바뀔 때 눌리는 움직임·햅틱 없이 바로 그 상태로 둔다
 *   (이미 고른 도장, 찍은 도장 편집 시작·끝).
 * - 시스템 애니메이션이 꺼져 있으면 항상 움직임·햅틱 없이 바로 "찍을 준비"로 둔다.
 * - [onStampClick]을 주면 도장 몸체를 눌러 고를 수 있다(접근성: 버튼·선택 상태).
 * - 화면에서 사라지면 프레임 루프가 끝나 남은 햅틱이 없다(진동은 그 프레임에서만 바로 호출).
 * - 인주를 묻혀 집을 수 있게 되면 [onReadyChange]로 알리고, [dragListener]를 주면 그 도장을 끌어 옮길 수 있다.
 * - [inkColorPicker]는 인주통 아래 빈자리에 놓는다.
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
    inkColorPicker: @Composable () -> Unit = {},
    playCue: (InkBenchCue) -> Unit = rememberInkpadCuePlayer()
) {
    val density = LocalDensity.current
    val images = rememberStampBenchImages()
    val currentPlayCue by rememberUpdatedState(playCue)
    val reduceMotion = rememberSystemReducedMotion()
    val state = remember { MiniStampInkBenchState(STAMP_BENCH_TYPES.size) }
    val nowState = remember { mutableFloatStateOf(0f) }
    val redraw = remember { mutableIntStateOf(0) }
    val clockBase = remember { longArrayOf(-1L) }
    val ready = remember { mutableStateOf<Int?>(null) }
    val currentOnReady by rememberUpdatedState(onReadyChange)
    val shownKey = remember { arrayOf<Any?>(NOT_SHOWN) }
    val selectedIndex = selectedType?.let { STAMP_BENCH_TYPES.indexOf(it) }?.takeIf { it >= 0 }

    LaunchedEffect(selectedIndex, reduceMotion, showKey) {
        val immediate = reduceMotion || (startReady && shownKey[0] != showKey)
        shownKey[0] = showKey
        driveInkBench(state, clockBase, selectedIndex, immediate, { currentPlayCue(it) }) {
            nowState.floatValue = it
            ready.value = state.readyIndex
        }
        redraw.intValue++
    }

    LaunchedEffect(ready.value) { currentOnReady(ready.value?.let { STAMP_BENCH_TYPES[it] }) }

    val pad = remember(images, inkArgb) { InkPadArt(InkPadSpec.WIDE, images.padBody, images.ink.get(inkArgb, InkLook.CONFIRMED)) }
    val inkColor = Color(inkArgb)

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val widthPx = with(density) { maxWidth.toPx() }
            val stage = remember(widthPx, density.density) { fitStampBenchStage(widthPx, density.density) }
            val heightDp: Dp = with(density) { stage.height.toDp() }
            Box(modifier = Modifier.fillMaxWidth().height(heightDp)) {
                Canvas(modifier = Modifier.fillMaxSize().clearAndSetSemantics { }) {
                    redraw.intValue
                    val now = nowState.floatValue
                    drawRect(Brush.verticalGradient(listOf(Color(0xFFF3ECDF), Color(0xFFE6DAC4))))
                    clipRect(top = -BENCH_LIFT_OVERFLOW_DP * this.density) {
                        drawInkpadBench(
                            stage,
                            images.stamps,
                            STAMP_BENCH_POSITIONS,
                            state.activeIndex,
                            if (isStampAway) {
                                null
                            } else {
                                state.activeWorld(STAMP_BENCH_POSITIONS, STAMP_BENCH_PAD_POS, now) { images.stamps[it].spec.liftMm }
                            },
                            state.pose(now),
                            pad,
                            inkColor,
                            background = false
                        )
                    }
                }
                if (onStampClick != null) {
                    STAMP_BENCH_TYPES.forEachIndexed { i, type ->
                        val r = stampTouchRect(stage, i)
                        Box(
                            modifier =
                                Modifier
                                    .offset { IntOffset(r.left, r.top) }
                                    .size(with(density) { r.width.toDp() }, with(density) { r.height.toDp() })
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = "${type.label} ${if (type.isMiniStamp) "미니 도장" else "큰 소인"}"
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
                val slot = remember(stage) { inkSlotRange(stage) }
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .offset { IntOffset(slot.first, 0) }
                            .width(with(density) { (slot.last - slot.first).toDp() })
                            .padding(bottom = 4.dp),
                    contentAlignment = Alignment.BottomCenter
                ) { inkColorPicker() }
                val readyIndex = ready.value
                if (dragListener != null && readyIndex != null) {
                    MiniStampDragHandle(stage, readyIndex, enabled, dragListener)
                }
            }
        }
        // 작업대에는 빈자리가 없어 안내는 바로 아래 줄에 둔다. 자리를 늘 비워 두어 아래 내용이 밀리지 않는다.
        Box(modifier = Modifier.fillMaxWidth().heightIn(min = 18.dp), contentAlignment = Alignment.CenterEnd) {
            if (dragListener != null && ready.value != null && !isStampAway) {
                Text(text = "엽서로 끌어서 찍어봐.", color = GraphiteAccent, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/** 인주를 묻힌 도장을 끄는 동안의 알림. 좌표는 모두 화면(root) 기준 px. */
internal interface MiniStampDragListener {
    /** [finger] = 손가락, [foot] = 집는 순간 작업대에 떠 있던 도장 발바닥 중심, [benchPxPerMm] = 그때 작업대의 배율. */
    fun onStart(finger: Offset, foot: Offset, benchPxPerMm: Float)
    fun onMove(finger: Offset)
    fun onDrop()
    fun onCancel()
}

@Composable
private fun MiniStampDragHandle(stage: InkpadStage, index: Int, enabled: Boolean, listener: MiniStampDragListener) {
    val density = LocalDensity.current
    val current by rememberUpdatedState(listener)
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val world = inkpadPressPos(STAMP_BENCH_PAD_POS, null)
    val r = stampImageBounds(stage, STAMP_BENCH_TYPES[index].inkStampSpec, world)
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
                            if (finger != null && foot != null) current.onStart(finger, foot, stage.pxPerMm)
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
