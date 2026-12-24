package com.postcardmemory.ui.fandeck

import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.postcardmemory.ui.gallery.rememberSystemReducedMotion
import com.postcardmemory.ui.theme.InkDisabled
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.ui.theme.InkSecondary
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.ui.theme.SunsetGold
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * 160일차 공통 색 선택: 팬덱(색 견본집).
 *
 * 접힌 상태는 기존 색 선택 UI 자리에 놓이는 작은 견본집 아이콘([ColorFanDeckButton])이고, 누르면
 * 같은 회전축에서 견본지들이 아래 장부터 순서대로 회전하며 펼쳐진다. 펼친 견본집은 화면 전체를 덮는
 * 투명한 층(어둡게 하지 않음)에 그려서 엽서·편집 미리보기가 그대로 보이고 바로 갱신된다.
 *
 * 이 부품의 책임은 "색을 고르는 방법"까지다. 고른 정확한 ARGB를 [onColorSelected]로 넘길 뿐,
 * 저장·되돌리기 기록·Room·편집 파일은 각 기능이 기존 방식 그대로 맡는다. 견본집을 열고 닫고 굴리기만
 * 해서는 아무 콜백도 부르지 않는다.
 */

private val PaperStrip = Color(0xFFFBF8F2)
private val StripEdge = Color(0x381A1324)
private val StripShadow = Color(0x1A1A1324)
private val StripHole = Color(0xFFE4DCCB)
private val StripText = Color(0xFF5B5046)
private val RivetFill = Color(0xFF8E897F)
private val RivetRing = Color(0xFF6E695F)

/** 접힌 아이콘: 보이는 장 폭·높이(dp). 누르는 영역은 48dp 정사각형으로 따로 둔다. */
private const val ICON_STRIP_WIDTH_DP = 15f
private const val ICON_HEIGHT_DP = 40f
private val IconTouchSize = 48.dp
/** 아이콘 상자 안 회전축 위치(dp). */
private const val ICON_PIVOT_X_DP = 14f
private const val ICON_PIVOT_Y_DP = 44f
/** 아이콘을 그릴 때 쓰는 기준 장 길이(접힌 모양만 필요해 실제 길이와 달라도 된다). */
private const val ICON_REFERENCE_LENGTH_DP = 320f
/** 펼친 견본지 길이 상한·하한(dp). */
private const val STRIP_LENGTH_MAX_DP = 400f
private const val STRIP_LENGTH_MIN_DP = 120f
/** 장 경계 햅틱의 최소 간격(ms). */
private const val BOUNDARY_HAPTIC_MIN_GAP_MS = 60f
private const val LONG_PRESS_MS = 450L

private fun stripWidthFor(screenWidthDp: Int): Float = (screenWidthDp * 0.125f).coerceIn(40f, 50f)

/**
 * 색 선택 자리에 놓는 접힌 견본집 아이콘(+ 지금 색 HEX). 누르면 견본집이 펼쳐진다.
 *
 * @param colorArgb 지금 색(표지에 그대로 보인다).
 * @param label 무엇의 색인지(접근성 안내용, 예: "배경색").
 * @param onColorSelected 견본·처음 색·자유색 `적용`으로 고른 정확한 ARGB. 선택 후에도 견본집은 열린 채다.
 * @param initialColorArgb "처음 색". 없으면 이 아이콘이 처음 그려질 때의 색.
 * @param onFreePreview 자유색 창에서 조절하는 동안의 임시 미리보기(저장하지 않는 경로만 넘긴다).
 * @param onFreePreviewEnd 자유색 창을 취소했거나 닫혀서 임시 미리보기를 버릴 때.
 */
@Composable
fun ColorFanDeckButton(
    colorArgb: Long,
    label: String,
    enabled: Boolean,
    onColorSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
    initialColorArgb: Long? = null,
    showHex: Boolean = true,
    onFreePreview: ((Long) -> Unit)? = null,
    onFreePreviewEnd: (() -> Unit)? = null
) {
    val firstColor = remember { colorArgb }
    val initial = initialColorArgb ?: firstColor
    val density = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val stripWidth = stripWidthFor(screenWidthDp)
    val mine = MySwatchBook.colors.toList()
    val strips = remember(mine) { buildFanDeckStrips(mine) }
    var overlayOpen by remember { mutableStateOf(false) }
    var pivotOnScreen by remember { mutableStateOf(Offset.Zero) }
    val name = fanDeckColorName(colorArgb, mine)
    val hex = argbToHexText(colorArgb)

    val iconMotion = remember(strips.size, stripWidth) {
        FanDeckMotion(
            FanDeckLayout(
                stripWidth = stripWidth,
                stripLength = ICON_REFERENCE_LENGTH_DP,
                count = strips.size,
                closedScaleX = ICON_STRIP_WIDTH_DP / stripWidth,
                closedScaleY = ICON_HEIGHT_DP / ICON_REFERENCE_LENGTH_DP
            )
        )
    }

    Row(
        modifier = modifier
            .heightIn(min = IconTouchSize)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "$label 색 견본집 펼치기. 지금 색 $name $hex"
                if (!enabled) disabled()
            }
            .clickable(enabled = enabled && !overlayOpen) { overlayOpen = true },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(IconTouchSize)
                .onGloballyPositioned { c ->
                    val p = c.positionOnScreen()
                    pivotOnScreen = Offset(
                        p.x + with(density) { ICON_PIVOT_X_DP.dp.toPx() },
                        p.y + with(density) { ICON_PIVOT_Y_DP.dp.toPx() }
                    )
                }
                .alpha(if (overlayOpen) 0f else if (enabled) 1f else 0.35f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawFanDeck(
                    motion = iconMotion,
                    strips = strips,
                    pivot = Offset(ICON_PIVOT_X_DP.dp.toPx(), ICON_PIVOT_Y_DP.dp.toPx()),
                    currentArgb = colorArgb,
                    initialArgb = initial,
                    editMode = false,
                    text = null,
                    rivetRadiusDp = 2.5f
                )
            }
        }
        if (showHex) {
            Text(
                text = hex,
                color = InkPrimary.copy(alpha = if (enabled) 0.75f else 0.35f),
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }

    if (overlayOpen) {
        FanDeckOverlay(
            pivotOnScreen = pivotOnScreen,
            stripWidth = stripWidth,
            strips = strips,
            mine = mine,
            currentArgb = colorArgb,
            initialArgb = initial,
            label = label,
            enabled = enabled,
            onColorSelected = onColorSelected,
            onFreePreview = onFreePreview,
            onFreePreviewEnd = onFreePreviewEnd,
            onClosed = { overlayOpen = false }
        )
    }
}

/** 제목 + 아이콘 한 줄(다이얼로그 안의 색 선택 자리용). */
@Composable
fun ColorFanDeckRow(
    title: String,
    colorArgb: Long,
    enabled: Boolean,
    onColorSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
    initialColorArgb: Long? = null,
    onFreePreview: ((Long) -> Unit)? = null,
    onFreePreviewEnd: (() -> Unit)? = null,
    /**
     * 창 안의 초안 색만 바꾸는 기능(도장·라벨·글씨 테두리)용: 자유색 창 조절 중 미리보기를 초안에 바로 넣고,
     * 취소·닫힘 때 자유색 창을 열기 직전 값으로 정확히 되돌린다. 저장 경로가 있는 기능에는 쓰지 않는다.
     */
    previewThroughSelection: Boolean = false,
    /** 다른 선택지와 한 줄에 놓을 때: 아이콘 아래 작은 제목만 두고 색값 글자는 뺀다(색값은 낭독에 남는다). */
    compact: Boolean = false
) {
    val latestColor by rememberUpdatedState(colorArgb)
    val latestSelect by rememberUpdatedState(onColorSelected)
    val beforeFree = remember { longArrayOf(0L, 0L) } // [0] = 값, [1] = 1이면 미리보기 중
    val select: (Long) -> Unit = { argb -> beforeFree[1] = 0L; latestSelect(argb) }
    val preview: ((Long) -> Unit)? = onFreePreview ?: if (previewThroughSelection) {
        { argb ->
            if (beforeFree[1] == 0L) { beforeFree[0] = latestColor; beforeFree[1] = 1L }
            latestSelect(argb)
        }
    } else null
    val previewEnd: (() -> Unit)? = onFreePreviewEnd ?: if (previewThroughSelection) {
        { if (beforeFree[1] == 1L) { beforeFree[1] = 0L; latestSelect(beforeFree[0]) } }
    } else null
    if (compact) {
        Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            ColorFanDeckButton(
                colorArgb = colorArgb,
                label = title,
                enabled = enabled,
                onColorSelected = select,
                initialColorArgb = initialColorArgb,
                onFreePreview = preview,
                onFreePreviewEnd = previewEnd,
                showHex = false
            )
            Text(text = title, color = InkPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        return
    }
    // 견본집은 회전축(아이콘)에서 오른쪽 위로 부채꼴로 펼쳐지므로 아이콘을 줄 왼쪽 끝에 둔다(목업 D1: 왼쪽 아래 회전축).
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ColorFanDeckButton(
            colorArgb = colorArgb,
            label = title,
            enabled = enabled,
            onColorSelected = select,
            initialColorArgb = initialColorArgb,
            onFreePreview = preview,
            onFreePreviewEnd = previewEnd,
            showHex = false
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            color = InkPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = argbToHexText(colorArgb),
            color = InkPrimary.copy(alpha = if (enabled) 0.75f else 0.35f),
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}

private class OverlayAnim {
    var running by mutableStateOf(false)
    var frame by mutableIntStateOf(0)
}

@Composable
private fun FanDeckOverlay(
    pivotOnScreen: Offset,
    stripWidth: Float,
    strips: List<FanDeckStripModel>,
    mine: List<Long>,
    currentArgb: Long,
    initialArgb: Long,
    label: String,
    enabled: Boolean,
    onColorSelected: (Long) -> Unit,
    onFreePreview: ((Long) -> Unit)?,
    onFreePreviewEnd: (() -> Unit)?,
    onClosed: () -> Unit
) {
    val latestCurrent by rememberUpdatedState(currentArgb)
    val latestStrips by rememberUpdatedState(strips)
    val latestOnSelected by rememberUpdatedState(onColorSelected)
    // 펼친 사이 기능이 잠기면(내보내기 중 등) 견본집은 그대로 두고 고르기만 막는다 — 잠깐의 잠김에 펼침이 접히지 않게.
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnClosed by rememberUpdatedState(onClosed)
    val reduceMotion = rememberSystemReducedMotion()
    val haptic = LocalHapticFeedback.current

    var freeSheetOpen by remember { mutableStateOf(false) }
    var freePreviewSent by remember { mutableStateOf(false) }
    var editMode by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var settledVersion by remember { mutableIntStateOf(0) }
    val anim = remember { OverlayAnim() }
    // 견본집 움직임 상태는 그리기 단계에서만 읽는다(굴리는 동안 다시 구성하지 않게 상태 객체로 두지 않는다).
    val motionHolder = remember { arrayOfNulls<FanDeckMotion>(1) }

    fun endFreePreview() {
        if (freePreviewSent) {
            freePreviewSent = false
            onFreePreviewEnd?.invoke()
        }
    }

    fun requestClose() {
        val m = motionHolder[0] ?: run { latestOnClosed(); return }
        editMode = false
        m.toggle(false)
        anim.running = true
    }

    // 견본집이 어떤 이유로든 사라지면(기능 전환·창 닫힘) 자유색 임시 미리보기를 남기지 않는다.
    DisposableEffect(Unit) { onDispose { if (freePreviewSent) onFreePreviewEnd?.invoke() } }

    Dialog(
        onDismissRequest = {
            when {
                freeSheetOpen -> {
                    freeSheetOpen = false
                    endFreePreview()
                }
                editMode -> editMode = false
                else -> requestClose()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false
        )
    ) {
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { w ->
                w.setDimAmount(0f)
                w.setWindowAnimations(0)
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            }
        }
        val density = LocalDensity.current
        val textMeasurer = rememberTextMeasurer(cacheSize = 96)
        val fontScale = density.fontScale
        // 견본지 안 글자는 장 폭이 정해져 있어 큰 글꼴에서 1.3배까지만 키운다(그 이상은 줄여 맞춘다).
        val labelSp = 8.5f * min(fontScale, 1.3f) / fontScale
        val deckText = remember(fontScale, textMeasurer) { DeckText(textMeasurer, HashMap(), labelSp) }
        val statusTopDp = with(density) { WindowInsets.statusBars.getTop(this).toDp().value }
        var rootOnScreen by remember { mutableStateOf<Offset?>(null) }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { rootOnScreen = it.positionOnScreen() }
        ) {
            val root = rootOnScreen
            val widthDp = maxWidth.value
            if (root != null) {
                val pivotPx = pivotOnScreen - root
                val pxDp = pivotPx.x / density.density
                val pyDp = pivotPx.y / density.density
                val lengthDp = min(min(STRIP_LENGTH_MAX_DP, pyDp - statusTopDp - 16f), widthDp - pxDp - 20f)
                    .coerceAtLeast(STRIP_LENGTH_MIN_DP)
                val layout = FanDeckLayout(
                    stripWidth = stripWidth,
                    stripLength = lengthDp,
                    count = strips.size,
                    closedScaleX = ICON_STRIP_WIDTH_DP / stripWidth,
                    closedScaleY = ICON_HEIGHT_DP / lengthDp
                )
                val m = motionHolder[0] ?: FanDeckMotion(layout).also { created ->
                    created.reduceMotion = reduceMotion
                    motionHolder[0] = created
                }
                SideEffect {
                    m.reduceMotion = reduceMotion
                    if (m.layout != layout) {
                        m.updateLayout(layout)
                        anim.frame++
                        settledVersion++
                    }
                }
                LaunchedEffect(m) {
                    m.toggle(true, focusStripFor(latestStrips, latestCurrent))
                    anim.running = true
                }
                var lastBoundary by remember { mutableIntStateOf(Int.MIN_VALUE) }
                var lastBoundaryHapticAt by remember { mutableStateOf(-1e9f) }
                var openSettledOnce by remember { mutableStateOf(false) }
                LaunchedEffect(anim.running) {
                    if (!anim.running) return@LaunchedEffect
                    var last = -1L
                    while (true) {
                        val now = withFrameNanos { it }
                        val dt = if (last < 0) 16f else (now - last) / 1_000_000f
                        last = now
                        val moving = m.step(dt)
                        if (m.isOpen && (m.isDragging || m.phiVelocity != 0f) && m.layout.delta > 0f) {
                            val b = floor(m.phi / m.layout.delta).toInt()
                            if (b != lastBoundary) {
                                if (lastBoundary != Int.MIN_VALUE && m.clockMs - lastBoundaryHapticAt >= BOUNDARY_HAPTIC_MIN_GAP_MS) {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    lastBoundaryHapticAt = m.clockMs
                                }
                                lastBoundary = b
                            }
                        }
                        anim.frame++
                        if (!moving && !m.isDragging) break
                    }
                    anim.running = false
                    if (!m.isOpen) {
                        latestOnClosed()
                    } else {
                        if (!openSettledOnce) {
                            openSettledOnce = true
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        }
                        settledVersion++
                    }
                }

                fun select(argb: Long) {
                    if (!latestEnabled) return
                    latestOnSelected(argb)
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                }

                fun handleTap(hit: FanDeckHit?) {
                    if (editMode) {
                        if (hit is FanDeckHit.Swatch && hit.mine) {
                            MySwatchBook.remove(hit.argb)
                            haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
                            if (MySwatchBook.colors.isEmpty()) editMode = false
                        } else {
                            editMode = false
                        }
                        anim.frame++
                        return
                    }
                    when (hit) {
                        null -> requestClose()
                        is FanDeckHit.Swatch -> select(hit.argb)
                        FanDeckHit.Initial -> select(initialArgb)
                        FanDeckHit.Free -> freeSheetOpen = true
                        FanDeckHit.Add -> {
                            notice = when (MySwatchBook.add(latestCurrent)) {
                                MySwatchAddResult.ADDED -> "나만의 견본지에 담았어"
                                MySwatchAddResult.DUPLICATE -> "이미 담겨 있어"
                                MySwatchAddResult.FULL -> "나만의 견본지가 가득 찼어"
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        }
                        FanDeckHit.Current, is FanDeckHit.Paper -> Unit
                    }
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(m, pivotPx) {
                            val slop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (freeSheetOpen) return@awaitEachGesture
                                fun rel(p: Offset) = (p - pivotPx) / density.density
                                val d0 = rel(down.position)
                                if (!m.isOpen) {
                                    // 접히는 도중: 견본집을 다시 누르면 그 자리에서 다시 펼친다(빈 곳은 무시).
                                    val up = waitForUpOrCancellation()
                                    if (up != null && topStripAt(m, d0.x, d0.y) != null) {
                                        m.toggle(true)
                                        anim.running = true
                                    }
                                    return@awaitEachGesture
                                }
                                val wasRolling = abs(m.phiVelocity) > 0.02f
                                if (wasRolling) m.stopInertia()
                                val grab = topStripAt(m, d0.x, d0.y)
                                val downHit = fanDeckHitAt(m, latestStrips, d0.x, d0.y, editMode)
                                val longPressable = !editMode && downHit is FanDeckHit.Swatch && downHit.mine
                                var dragging = false
                                var longFired = false
                                var prevAngle = fingerAngleDeg(d0.x, d0.y)
                                val samples = ArrayDeque<Pair<Long, Float>>()
                                var upChange: PointerInputChange? = null
                                var lastUptime = down.uptimeMillis
                                while (true) {
                                    val waitLong = longPressable && !dragging && !longFired
                                    val event = if (waitLong) {
                                        val left = LONG_PRESS_MS - (lastUptime - down.uptimeMillis)
                                        withTimeoutOrNull(left.coerceAtLeast(1L)) { awaitPointerEvent() }
                                    } else {
                                        awaitPointerEvent()
                                    }
                                    if (event == null) {
                                        longFired = true
                                        editMode = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        anim.frame++
                                        continue
                                    }
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    lastUptime = change.uptimeMillis
                                    if (!change.pressed) {
                                        upChange = change
                                        break
                                    }
                                    if (!dragging && !longFired && (change.position - down.position).getDistance() > slop) {
                                        dragging = true
                                        m.beginDrag(grab)
                                        val r = rel(change.previousPosition)
                                        prevAngle = fingerAngleDeg(r.x, r.y)
                                        samples.addLast(change.uptimeMillis to m.phi)
                                    }
                                    if (dragging) {
                                        val r = rel(change.position)
                                        val a = fingerAngleDeg(r.x, r.y)
                                        m.dragBy(wrapAngleDelta(a - prevAngle))
                                        prevAngle = a
                                        samples.addLast(change.uptimeMillis to m.phi)
                                        while (samples.size > 2 && change.uptimeMillis - samples.first().first > 90) samples.removeFirst()
                                        change.consume()
                                        anim.running = true
                                        anim.frame++
                                    }
                                }
                                when {
                                    dragging -> {
                                        val a = samples.first()
                                        val b = samples.last()
                                        val v = if (b.first > a.first) (b.second - a.second) / (b.first - a.first) else 0f
                                        m.endDrag(v)
                                        anim.running = true
                                    }
                                    longFired || wasRolling -> Unit
                                    upChange != null -> {
                                        val r = rel(upChange.position)
                                        handleTap(fanDeckHitAt(m, latestStrips, r.x, r.y, editMode))
                                    }
                                }
                            }
                        }
                ) {
                    @Suppress("UNUSED_VARIABLE") val f = anim.frame
                    drawFanDeck(
                        motion = m,
                        strips = strips,
                        pivot = pivotPx,
                        currentArgb = currentArgb,
                        initialArgb = initialArgb,
                        editMode = editMode,
                        text = deckText,
                        rivetRadiusDp = 6f
                    )
                }

                // 접근성: 견본집 전체 안내·장 넘기기 + 지금 보이는 칸마다 누를 수 있는 항목(정착했을 때만 갱신).
                val currentName = fanDeckColorName(currentArgb, mine)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics {
                            contentDescription = "$label 색 견본집. 지금 색 $currentName ${argbToHexText(currentArgb)}. " +
                                "장 넘기기는 동작 메뉴에서 할 수 있어."
                            customActions = listOf(
                                CustomAccessibilityAction("다음 장") {
                                    m.rollTo(m.phi + m.layout.delta); anim.running = true; true
                                },
                                CustomAccessibilityAction("이전 장") {
                                    m.rollTo(m.phi - m.layout.delta); anim.running = true; true
                                },
                                CustomAccessibilityAction("견본집 접기") { requestClose(); true }
                            )
                        }
                )
                if (!anim.running && m.isOpen && !freeSheetOpen) {
                    val nodes = remember(settledVersion, strips, editMode) { accessibleSlots(m, strips, editMode) }
                    nodes.forEach { node ->
                        val (ox, oy) = fromStripLocal(node.localX, node.localY, m.angles[node.strip], 1f, 1f)
                        val cx = pivotPx.x + ox * density.density
                        val cy = pivotPx.y + oy * density.density
                        val half = with(density) { 12.dp.toPx() }
                        Box(
                            modifier = Modifier
                                .offset { IntOffset((cx - half).roundToInt(), (cy - half).roundToInt()) }
                                .size(24.dp)
                                .semantics {
                                    role = Role.Button
                                    val hit = node.hit
                                    contentDescription = node.description(currentArgb, initialArgb, editMode)
                                    if (hit is FanDeckHit.Swatch) selected = hit.argb == currentArgb
                                    onClick { handleTap(hit); true }
                                    if (hit is FanDeckHit.Swatch && hit.mine && !editMode) {
                                        customActions = listOf(
                                            CustomAccessibilityAction("나만의 견본지에서 빼기") {
                                                MySwatchBook.remove(hit.argb); true
                                            }
                                        )
                                    }
                                }
                        )
                    }
                }

                // 지금 색 이름·HEX(이름이 겹쳐도 HEX로 정확히 구분). 담기 결과 안내도 여기 잠깐 보인다.
                LaunchedEffect(notice) {
                    if (notice != null) {
                        kotlinx.coroutines.delay(1600)
                        notice = null
                    }
                }
                val captionY = if (pyDp + 40f < maxHeight.value) pyDp + 8f else pyDp - 40f
                Text(
                    text = notice ?: "$currentName ${argbToHexText(currentArgb)}",
                    color = InkPrimary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .offset((pxDp + 22f).dp, captionY.dp)
                        .widthIn(max = (widthDp - pxDp - 30f).coerceAtLeast(80f).dp)
                        .background(PaperSurface.copy(alpha = 0.92f))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )

                if (freeSheetOpen) {
                    FanDeckFreeColorSheet(
                        originalArgb = currentArgb,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        onPreview = { argb ->
                            if (onFreePreview != null) {
                                freePreviewSent = true
                                onFreePreview(argb)
                            }
                        },
                        onCancel = {
                            freeSheetOpen = false
                            endFreePreview()
                        },
                        onApply = { argb ->
                            if (!latestEnabled) return@FanDeckFreeColorSheet
                            freeSheetOpen = false
                            freePreviewSent = false
                            select(argb)
                        }
                    )
                }
            }
        }
    }
}

/** 접근성 항목 하나: 장 좌표의 칸 가운데와 그 칸이 무엇인지. */
private class AccessibleSlot(val strip: Int, val localX: Float, val localY: Float, val hit: FanDeckHit, val name: String) {
    fun description(current: Long, initial: Long, editMode: Boolean): String = when (hit) {
        is FanDeckHit.Swatch ->
            if (editMode && hit.mine) "$name ${argbToHexText(hit.argb)} 빼기"
            else "$name ${argbToHexText(hit.argb)}" + if (hit.mine) ", 나만의 견본지" else ""
        FanDeckHit.Initial -> "처음 색 ${argbToHexText(initial)}로 되돌리기"
        FanDeckHit.Free -> "직접 색 고르기"
        FanDeckHit.Add -> "지금 색 ${argbToHexText(current)}을 나만의 견본지에 담기"
        else -> name
    }
}

private fun accessibleSlots(m: FanDeckMotion, strips: List<FanDeckStripModel>, editMode: Boolean): List<AccessibleSlot> {
    val l = m.layout
    val out = ArrayList<AccessibleSlot>()
    for ((i, s) in strips.withIndex()) {
        fun add(slot: Int, hit: FanDeckHit, name: String) {
            if (fanDeckSlotVisibility(m, i, slot) >= 0.5f) {
                out += AccessibleSlot(i, 0f, l.slotTop(slot) + l.chipHeight / 2, hit, name)
            }
        }
        when (s.kind) {
            FanDeckStripKind.COMMON, FanDeckStripKind.MINE -> {
                s.colors.forEachIndexed { k, argb ->
                    add(k, FanDeckHit.Swatch(i, k, argb, s.kind == FanDeckStripKind.MINE), "${s.name} ${s.colorNames[k]}")
                }
                if (s.hasAddSlot && !editMode) add(s.colors.size, FanDeckHit.Add, "담기")
            }
            FanDeckStripKind.COVER -> {
                add(FanDeckCoverSlots.INITIAL, FanDeckHit.Initial, "처음 색")
                add(FanDeckCoverSlots.FREE, FanDeckHit.Free, "직접 고르기")
            }
        }
    }
    return out
}

/** 견본지 글자 측정기·캐시. null이면(접힌 아이콘) 글자를 그리지 않는다. */
private class DeckText(
    val measurer: TextMeasurer,
    val cache: HashMap<String, TextLayoutResult>,
    val labelSp: Float
) {
    fun layout(text: String, sp: Float, maxWidthPx: Int, maxLines: Int, bold: Boolean = false): TextLayoutResult =
        cache.getOrPut("$text|$sp|$maxWidthPx|$maxLines|$bold") {
            measurer.measure(
                text = text,
                style = TextStyle(
                    color = StripText,
                    fontSize = sp.sp,
                    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                    lineHeight = (sp * 1.15f).sp
                ),
                overflow = TextOverflow.Ellipsis,
                maxLines = maxLines,
                constraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(1))
            )
        }
}

/**
 * 견본집 전체를 그린다(접힌 아이콘·펼친 견본집 공통). 좌표는 장마다 회전축을 원점으로 한 dp 좌표로 그리고,
 * 장 순서대로(아래 장 → 위 장) 겹쳐 실제 종이처럼 위 장이 아래 장을 가린다. 색 칸은 HEX 단색 그대로
 * (질감·광택·그러데이션 없음)라 색값이 왜곡되지 않는다.
 */
private fun DrawScope.drawFanDeck(
    motion: FanDeckMotion,
    strips: List<FanDeckStripModel>,
    pivot: Offset,
    currentArgb: Long,
    initialArgb: Long,
    editMode: Boolean,
    text: DeckText?,
    rivetRadiusDp: Float
) {
    val l = motion.layout
    val dp = density
    val sx = motion.scaleX()
    val sy = motion.scaleY()
    val detail = text != null && motion.sizeProgress > 0.85f
    val sw = l.stripWidth
    val top = -l.pivotDistance
    val stripH = l.stripLength
    val n = min(strips.size, l.count)
    for (i in 0 until n) {
        val s = strips[i]
        withTransform({
            translate(pivot.x, pivot.y)
            rotate(motion.angles[i], pivot = Offset.Zero)
            scale(dp * sx, dp * sy, pivot = Offset.Zero)
        }) {
            drawRect(StripShadow, topLeft = Offset(-sw / 2 + 0.8f, top + 0.8f), size = Size(sw, stripH))
            drawRect(PaperStrip, topLeft = Offset(-sw / 2, top), size = Size(sw, stripH))
            drawRect(StripEdge, topLeft = Offset(-sw / 2, top), size = Size(sw, stripH), style = Stroke(width = 0.5f))
            drawCircle(StripHole, radius = 4f, center = Offset.Zero)
            drawCircle(StripEdge, radius = 4f, center = Offset.Zero, style = Stroke(width = 0.8f))
            val cx = -l.chipWidth / 2
            when (s.kind) {
                FanDeckStripKind.COMMON, FanDeckStripKind.MINE -> {
                    s.colors.forEachIndexed { k, argb ->
                        val y = l.slotTop(k)
                        drawChip(argb, Offset(cx, y), Size(l.chipWidth, l.chipHeight), argb == currentArgb)
                        if (editMode && s.kind == FanDeckStripKind.MINE) drawRemoveMark(Offset(cx + l.chipWidth - 11f, y + 1f))
                    }
                    if (s.hasAddSlot && !editMode) {
                        val y = l.slotTop(s.colors.size)
                        drawRect(
                            StripText,
                            topLeft = Offset(cx, y),
                            size = Size(l.chipWidth, l.chipHeight),
                            style = Stroke(width = 0.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 2.5f)))
                        )
                        drawPlus(Offset(0f, y + l.chipHeight * 0.38f), 4f)
                        if (detail) drawCentered(text, "담기", Offset(0f, y + l.chipHeight * 0.74f), l.chipWidth, l.chipHeight * 0.4f)
                    }
                }
                FanDeckStripKind.COVER -> {
                    val curH = l.slotHeight * 2 - 2f
                    drawRect(Color(currentArgb.toInt()), topLeft = Offset(cx, l.slotTop(0)), size = Size(l.chipWidth, curH))
                    drawRect(StripEdge, topLeft = Offset(cx, l.slotTop(0)), size = Size(l.chipWidth, curH), style = Stroke(0.5f))
                    drawChip(initialArgb, Offset(cx, l.slotTop(FanDeckCoverSlots.INITIAL)), Size(l.chipWidth, l.chipHeight), false)
                    val fy = l.slotTop(FanDeckCoverSlots.FREE)
                    drawRect(InkPrimary, topLeft = Offset(cx, fy), size = Size(l.chipWidth, l.chipHeight), style = Stroke(1f))
                    drawPlus(Offset(0f, fy + l.chipHeight / 2), 6f, InkPrimary, 1.4f)
                    if (detail) {
                        drawVertical(
                            text, "지금\n${argbToHexText(currentArgb)}",
                            Offset(cx, l.slotTop(FanDeckCoverSlots.CURRENT_TEXT) + l.slotHeight * 2 - 3f),
                            l.slotHeight * 2 - 4f, l.chipWidth, maxLines = 2, fit = true
                        )
                        drawVertical(
                            text, "처음",
                            Offset(cx, l.slotTop(FanDeckCoverSlots.INITIAL_TEXT) + l.slotHeight - 3f),
                            l.slotHeight - 4f, l.chipWidth, maxLines = 1, fit = true
                        )
                    }
                }
            }
            if (detail) {
                val nameTop = l.slotTop(FAN_DECK_SLOTS) + 3f
                val nameBottom = -16f
                drawVertical(text, s.name, Offset(cx, nameBottom), nameBottom - nameTop, l.chipWidth, maxLines = 2, fit = false)
                if (s.kind == FanDeckStripKind.COMMON) {
                    val num = text.layout((i + 1).toString().padStart(2, '0'), text.labelSp * 0.88f, (l.chipWidth * dp).toInt(), 1)
                    withTransform({ translate(cx, -13f); scale(1f / dp, 1f / dp, pivot = Offset.Zero) }) {
                        drawText(num, color = StripText.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }
    drawCircle(RivetFill, radius = rivetRadiusDp * dp, center = pivot)
    drawCircle(RivetRing, radius = rivetRadiusDp * dp, center = pivot, style = Stroke(width = rivetRadiusDp * 0.25f * dp))
}

private fun DrawScope.drawChip(argb: Long, topLeft: Offset, size: Size, selected: Boolean) {
    drawRect(Color(argb.toInt()), topLeft = topLeft, size = size)
    if (selected) {
        drawRect(InkPrimary, topLeft = topLeft + Offset(1f, 1f), size = Size(size.width - 2f, size.height - 2f), style = Stroke(2f))
        drawRect(Color.White.copy(alpha = 0.85f), topLeft = topLeft + Offset(2.5f, 2.5f), size = Size(size.width - 5f, size.height - 5f), style = Stroke(1f))
    }
}

private fun DrawScope.drawPlus(center: Offset, half: Float, color: Color = StripText, width: Float = 1f) {
    drawLine(color, center + Offset(-half, 0f), center + Offset(half, 0f), strokeWidth = width)
    drawLine(color, center + Offset(0f, -half), center + Offset(0f, half), strokeWidth = width)
}

private fun DrawScope.drawRemoveMark(topLeft: Offset) {
    drawRect(InkPrimary, topLeft = topLeft, size = Size(10f, 10f))
    drawLine(Color.White, topLeft + Offset(2.5f, 2.5f), topLeft + Offset(7.5f, 7.5f), strokeWidth = 1.2f)
    drawLine(Color.White, topLeft + Offset(7.5f, 2.5f), topLeft + Offset(2.5f, 7.5f), strokeWidth = 1.2f)
}

/** 장 좌표(dp)의 가로 글자 한 줄을 [center] 가운데에 맞춰 그린다. */
private fun DrawScope.drawCentered(text: DeckText, s: String, center: Offset, maxWidth: Float, maxHeight: Float) {
    val dp = density
    var sp = text.labelSp
    var t = text.layout(s, sp, Constraints.Infinity, 1)
    if (t.size.width > maxWidth * dp) {
        sp *= maxWidth * dp / t.size.width
        t = text.layout(s, sp, Constraints.Infinity, 1)
    }
    withTransform({
        translate(center.x - t.size.width / dp / 2, center.y - t.size.height / dp / 2)
        scale(1f / dp, 1f / dp, pivot = Offset.Zero)
    }) { drawText(t) }
}

/**
 * 장을 따라 세로로(아래에서 위로) 글자를 쓴다. [bottomLeft]는 글자 줄의 시작(장 좌표 dp), [length]는 쓸 수 있는
 * 세로 길이, [thickness]는 장 폭 방향 여유. [fit]이면 한 줄이 넘칠 때 글자를 줄여 잘리지 않게 한다(HEX용).
 */
private fun DrawScope.drawVertical(
    text: DeckText,
    s: String,
    bottomLeft: Offset,
    length: Float,
    thickness: Float,
    maxLines: Int,
    fit: Boolean
) {
    val dp = density
    var sp = text.labelSp
    val maxPx = (length * dp).toInt()
    var t = text.layout(s, sp, if (fit) Constraints.Infinity else maxPx, maxLines)
    if (fit) {
        val widest = (0 until t.lineCount).maxOf { t.getLineRight(it) - t.getLineLeft(it) }
        val scaleW = if (widest > maxPx) maxPx / widest else 1f
        val scaleH = if (t.size.height > thickness * dp) thickness * dp / t.size.height else 1f
        val k = min(scaleW, scaleH)
        if (k < 1f) {
            sp *= k
            t = text.layout(s, sp, Constraints.Infinity, maxLines)
        }
    } else if (t.size.height > thickness * dp) {
        t = text.layout(s, sp, maxPx, 1)
    }
    withTransform({
        translate(bottomLeft.x + 1f, bottomLeft.y)
        rotate(-90f, pivot = Offset.Zero)
        scale(1f / dp, 1f / dp, pivot = Offset.Zero)
    }) {
        drawText(t)
    }
}

/* ---------------------------- 자유색 창 ---------------------------- */

/**
 * 표지 `+`로 여는 자유색 창. 창이 들고 있는 [cur]가 늘 정확한 ARGB이고, 조절기는 사용자가 직접 움직일 때만
 * 새 색을 만든다 — 열기만 하거나 그대로 `적용`하면 원래 값 그대로다. HEX가 틀리면 `적용`이 막힌다.
 * 저장은 하지 않는다: 조절 중에는 [onPreview]로 임시 미리보기만, `적용`·`취소`는 호출한 쪽이 처리한다.
 */
@Composable
internal fun FanDeckFreeColorSheet(
    originalArgb: Long,
    onPreview: (Long) -> Unit,
    onCancel: () -> Unit,
    onApply: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var cur by remember { mutableLongStateOf(originalArgb) }
    var work by remember { mutableStateOf(argbToWorkColor(originalArgb)) }
    var hexText by remember { mutableStateOf(argbToHexText(originalArgb)) }
    var hexValid by remember { mutableStateOf(true) }

    fun setWork(w: FanDeckWorkColor) {
        work = w
        cur = workColorToArgb(w)
        hexText = argbToHexText(cur)
        hexValid = true
        onPreview(cur)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .background(PaperSurface)
            .border(width = 1.dp, color = StripEdge)
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } }
            .imePadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).border(1.dp, StripEdge)) {
            CompareCell("이전 ${argbToHexText(originalArgb)}", originalArgb, Modifier.weight(1f))
            CompareCell("새 색 ${argbToHexText(cur)}", cur, Modifier.weight(1f))
        }
        SheetLabel("색 계열")
        OkBar(
            label = "색 계열",
            value = work.hueDegrees / 360f,
            paintKey = Unit,
            colorAt = { q -> okLchToArgb(0.72, 0.9 * okMaxChroma(0.72, q * 360.0), q * 360.0) },
            onValue = { q -> setWork(work.copy(hueDegrees = q * 360f)) }
        )
        SheetLabel("밝기")
        OkBar(
            label = "밝기",
            value = ((work.lightness - 0.15f) / 0.85f).coerceIn(0f, 1f),
            paintKey = work.hueDegrees to work.relativeChroma,
            colorAt = { q -> workColorToArgb(work.copy(lightness = 0.15f + q * 0.85f)) },
            onValue = { q -> setWork(work.copy(lightness = 0.15f + q * 0.85f)) }
        )
        SheetLabel("선명함")
        OkBar(
            label = "선명함",
            value = work.relativeChroma,
            paintKey = work.hueDegrees to work.lightness,
            colorAt = { q -> workColorToArgb(work.copy(relativeChroma = q)) },
            onValue = { q -> setWork(work.copy(relativeChroma = q)) }
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("HEX", color = InkPrimary, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = hexText,
                onValueChange = { t ->
                    val trimmed = t.take(7)
                    hexText = trimmed
                    val v = parseFanDeckHex(trimmed)
                    hexValid = v != null
                    if (v != null) {
                        cur = v
                        work = argbToWorkColor(v, work.hueDegrees)
                        onPreview(v)
                    }
                },
                singleLine = true,
                textStyle = TextStyle(color = InkPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(InkPrimary),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier
                    .width(120.dp)
                    .background(Color.White)
                    .border(1.dp, if (hexValid) StripEdge else Color(0xFFB33A32))
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .semantics { contentDescription = "HEX 색값" }
            )
            if (!hexValid) {
                Spacer(Modifier.width(8.dp))
                Text("#RRGGBB 형식", color = Color(0xFFB33A32), fontSize = 12.sp)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) {
                Text("취소", color = InkSecondary, fontWeight = FontWeight.Medium)
            }
            TextButton(onClick = { onApply(cur) }, enabled = hexValid) {
                Text("적용", color = if (hexValid) SunsetGold else InkDisabled, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(text, color = InkPrimary.copy(alpha = 0.7f), fontSize = 11.sp)
}

@Composable
private fun CompareCell(text: String, argb: Long, modifier: Modifier) {
    Box(
        modifier = modifier.heightIn(min = 40.dp).background(Color(argb.toInt())).padding(horizontal = 6.dp, vertical = 3.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            text = text,
            color = if (fanDeckLuminance(argb) < 0.5f) Color.White else InkPrimary,
            fontSize = 11.sp,
            maxLines = 2
        )
    }
}

/** 가로 조절기. 띠는 색 칸을 이어 칠한 기능용 그러데이션이고, 손잡이는 직각 흰 칸 + 잉크 테두리. */
@Composable
private fun OkBar(
    label: String,
    value: Float,
    paintKey: Any,
    colorAt: (Float) -> Long,
    onValue: (Float) -> Unit
) {
    val latestOnValue by rememberUpdatedState(onValue)
    val colors = remember(paintKey) { List(96) { Color(colorAt((it + 0.5f) / 96f).toInt()) } }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress { v -> latestOnValue(v.coerceIn(0f, 1f)); true }
            }
            .pointerInput(Unit) {
                val inset = 6.dp.toPx()
                fun q(x: Float) = ((x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    latestOnValue(q(down.position.x))
                    down.consume()
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        if (c.positionChange() != Offset.Zero) {
                            latestOnValue(q(c.position.x))
                            c.consume()
                        }
                    }
                }
            }
    ) {
        val inset = 6.dp.toPx()
        val w = size.width - 2 * inset
        val bandTop = 9.dp.toPx()
        val bandH = 22.dp.toPx()
        val seg = w / colors.size
        colors.forEachIndexed { i, c ->
            drawRect(c, topLeft = Offset(inset + i * seg, bandTop), size = Size(seg + 0.6f, bandH))
        }
        val x = inset + value * w
        val tw = 10.dp.toPx()
        drawRect(Color.White, topLeft = Offset(x - tw / 2, 2.dp.toPx()), size = Size(tw, size.height - 4.dp.toPx()))
        drawRect(InkPrimary, topLeft = Offset(x - tw / 2, 2.dp.toPx()), size = Size(tw, size.height - 4.dp.toPx()), style = Stroke(2.dp.toPx()))
    }
}
