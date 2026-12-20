package com.postcardmemory.ui.detail

import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.postcardmemory.ui.components.EditorQuietHint
import com.postcardmemory.ui.components.EditorTextAction
import com.postcardmemory.ui.detail.stickerpaper.PhotoStickerLook
import com.postcardmemory.ui.detail.stickerpaper.StickerAttachSession
import com.postcardmemory.ui.detail.stickerpaper.StickerPaperArt
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelSession
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelSurface
import com.postcardmemory.ui.gallery.rememberSystemReducedMotion
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay

/*
 * 166일차: 사진 스티커를 종이처럼 다룬다.
 *  1) 배경제거가 끝나면 사진의 배경이 이형지가 되고, 칼선을 따라 누끼를 떼어 낸다.
 *  2) `붙이기`를 누르면 조준한 자리에 스티커가 떠 있고, 손으로 쓸어 붙인다.
 * 화면에만 잠깐 있는 연출이라 저장·복원·내보내기에는 들어가지 않는다. 스티커와 실행 취소 기록은
 * 예전처럼 다 붙은 순간 한 번만 만들어진다. 그림을 준비하지 못하면 연출 없이 다음 단계로 넘어간다.
 */

private fun DrawScope.paperCanvas(center: Offset, sidePx: Float, draw: (android.graphics.Canvas) -> Unit) {
    drawIntoCanvas {
        val canvas = it.nativeCanvas
        canvas.save()
        canvas.translate(center.x, center.y)
        canvas.scale(sidePx / StickerPaperArt.CELL, sidePx / StickerPaperArt.CELL)
        draw(canvas)
        canvas.restore()
    }
}

/** 손가락 움직임을 스티커 중심 기준 종이 좌표로 바꿔 넘긴다. 모든 입력을 소비한다. */
private suspend fun PointerInputScope.trackPaperTouch(
    center: () -> Offset,
    sidePx: () -> Float,
    onPress: (id: Long, x: Double, y: Double) -> Unit,
    onDrag: (id: Long, x: Double, y: Double) -> Unit,
    onLift: (id: Long) -> Unit,
    onCancel: () -> Unit,
    onChanged: () -> Unit
) {
    awaitPointerEventScope {
        while (true) {
            for (change in awaitPointerEvent().changes) {
                val unit = StickerPaperArt.CELL.toDouble() / sidePx()
                val x = (change.position.x - center().x) * unit
                val y = (change.position.y - center().y) * unit
                val id = change.id.value
                when {
                    change.pressed && !change.previousPressed -> onPress(id, x, y)
                    change.pressed -> onDrag(id, x, y)
                    // 시스템이 터치를 거두면 Compose는 이미 소비된 '뗌'으로 알려 준다
                    change.previousPressed && change.isConsumed -> onCancel()
                    change.previousPressed -> onLift(id)
                }
                change.consume()
            }
            onChanged()
        }
    }
}

/**
 * 방금 만든 누끼를 이형지에서 떼는 층. 엽서 위 조준 층 자리에 놓인다.
 * 쉬고 있을 때도 끝이 조금 들려 있어 어디를 잡을지 보인다.
 */
@Composable
internal fun PhotoStickerPeelLayer(
    aim: PhotoStickerPlacePhase.Aiming<Uri>,
    stickerBaseSize: Dp,
    postcardSize: IntSize,
    onPeeled: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reducedMotion = rememberSystemReducedMotion()
    val currentOnPeeled by rememberUpdatedState(onPeeled)
    val sidePx = photoStickerSidePx(with(LocalDensity.current) { stickerBaseSize.toPx() }, aim.scale, postcardSize)
    var art by remember(aim.stickerId) { mutableStateOf<StickerPaperArt?>(null) }
    val fade = remember(aim.stickerId) { Animatable(0f) }

    LaunchedEffect(aim.stickerId) {
        val loaded =
            StickerPaperArt.loadForPeel(
                context = context,
                original = aim.source,
                look = PhotoStickerLook(
                    aim.displayedSource, true, aim.rotationDegrees, aim.flipHorizontal, aim.flipVertical
                ),
                sidePx = sidePx
            )
        if (loaded == null) currentOnPeeled() else art = loaded
    }

    val ready = art
    if (ready == null) {
        // 준비하는 짧은 동안은 배경제거 전 모습을 그대로 둔다
        PhotoStickerAimLayer(
            aim = aim.copy(isBackgroundRemoved = false),
            stickerBaseSize = stickerBaseSize,
            postcardSize = postcardSize,
            interactive = false,
            onMoveAim = {},
            onTransformAim = { _, _ -> },
            modifier = modifier
        )
        return
    }

    val session = remember(ready) { StickerPeelSession(ready.peelSpan) }
    val redraw = remember { mutableIntStateOf(0) }
    val wake = remember { Channel<Unit>(Channel.CONFLATED) }

    LaunchedEffect(ready) { fade.animateTo(1f, tween(if (reducedMotion) 0 else PEEL_FADE_IN_MS)) }
    LaunchedEffect(ready, reducedMotion) {
        while (!session.complete) {
            var last = 0L
            while (session.moving) {
                withFrameNanos { now ->
                    val dt = if (last == 0L) StickerPeelSession.FIRST_FRAME_MS else (now - last) / 1_000_000.0
                    last = now
                    session.advance(dt, reducedMotion)
                    redraw.intValue++
                }
            }
            if (!session.complete) wake.receive()
        }
        fade.animateTo(0f, tween(if (reducedMotion) 0 else PEEL_FADE_OUT_MS))
        currentOnPeeled()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        session.cancel()
        wake.trySend(Unit)
    }

    Canvas(
        modifier
            .fillMaxSize()
            .semantics {
                contentDescription = "이형지에 붙은 누끼 스티커"
                onClick("떼어내기") { currentOnPeeled(); true }
            }
            .pointerInput(ready) {
                trackPaperTouch(
                    center = { aim.center },
                    sidePx = { sidePx },
                    onPress = { id, x, y -> session.press(id, x, y, ready.surface.isNear(x, y)) },
                    onDrag = session::drag,
                    onLift = session::lift,
                    onCancel = session::cancel,
                    onChanged = { wake.trySend(Unit) }
                )
            }
            .graphicsLayer { alpha = fade.value }
    ) {
        redraw.intValue
        paperCanvas(aim.center, sidePx) {
            ready.drawPeel(it, maxOf(session.progress, StickerPeelSession.GRIP_LIFT), session.lean)
        }
    }
}

/** 얇은 누끼도 잡히게 손가락 폭만큼 둘레까지 본다. */
private fun StickerPeelSurface.isNear(x: Double, y: Double): Boolean =
    contains(x, y) || TOUCH_REACH.any { r ->
        (0 until 8).any { i ->
            val angle = Math.PI / 4 * i
            contains(x + r * cos(angle), y + r * sin(angle))
        }
    }

/**
 * `붙이기` 뒤 화면 전체를 덮는 층. 조준한 자리에 떠 있는 스티커를 손으로 쓸어 붙인다.
 * 좌표는 이 층 좌상단 기준 px. 다 붙는 순간 [onAttached] 한 번, 실제 스티커가 그려질 틈을 둔 뒤 [onFinished] 한 번.
 */
@Composable
internal fun PhotoStickerSweepAttachOverlay(
    look: PhotoStickerLook,
    stickerCenter: Offset,
    stickerSide: Dp,
    onReady: () -> Unit,
    onAttached: () -> Unit,
    onFinished: () -> Unit,
    onBackToAim: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reducedMotion = rememberSystemReducedMotion()
    val currentOnReady by rememberUpdatedState(onReady)
    val currentOnAttached by rememberUpdatedState(onAttached)
    val currentOnFinished by rememberUpdatedState(onFinished)
    val currentCenter by rememberUpdatedState(stickerCenter)
    val density = LocalDensity.current
    val sidePx = with(density) { stickerSide.toPx() }
    val cornerPx = with(density) { 16.dp.toPx() }
    val minReachPx = with(density) { 44.dp.toPx() }
    var art by remember(look) { mutableStateOf<StickerPaperArt?>(null) }
    val redraw = remember { mutableIntStateOf(0) }
    val wake = remember { Channel<Unit>(Channel.CONFLATED) }
    val session = remember(art) { art?.let { StickerAttachSession(it.attachSpan) } }
    var done by remember { mutableStateOf(false) }

    LaunchedEffect(look) {
        val loaded = StickerPaperArt.loadForAttach(context, look, sidePx, cornerPx)
        if (loaded == null) {
            currentOnAttached()
            currentOnFinished()
        } else {
            art = loaded
            currentOnReady()
        }
    }
    LaunchedEffect(session, reducedMotion) {
        val active = session ?: return@LaunchedEffect
        while (!active.complete) {
            var last = 0L
            while (active.moving) {
                withFrameNanos { now ->
                    val dt = if (last == 0L) StickerPeelSession.FIRST_FRAME_MS else (now - last) / 1_000_000.0
                    last = now
                    active.advance(dt, reducedMotion)
                    redraw.intValue++
                }
            }
            if (!active.complete) wake.receive()
        }
        done = true
        currentOnAttached()
        // 실제 스티커 그림이 같은 자리에 그려질 때까지 겹쳐 둔다
        delay(ATTACH_HANDOVER_MS)
        currentOnFinished()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        session?.cancel()
        wake.trySend(Unit)
    }

    Box(modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = "엽서에 붙일 사진 스티커"
                    onClick("한 번에 붙이기") {
                        session?.attachAll()
                        wake.trySend(Unit)
                        true
                    }
                }
                .pointerInput(session) {
                    trackPaperTouch(
                        center = { currentCenter },
                        sidePx = { sidePx },
                        onPress = { id, x, y ->
                            val reach = maxOf(64.0, minReachPx * StickerPaperArt.CELL.toDouble() / sidePx)
                            session?.press(id, x, y, hypot(x, y) <= reach)
                        },
                        onDrag = { id, x, y -> session?.drag(id, x, y) },
                        onLift = { id -> session?.lift(id) },
                        onCancel = { session?.cancel() },
                        onChanged = { wake.trySend(Unit) }
                    )
                }
        ) {
            redraw.intValue
            val ready = art ?: return@Canvas
            val active = session ?: return@Canvas
            paperCanvas(currentCenter, sidePx) { ready.drawAttach(it, active.contact, active.hover) }
        }
        if (!done) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0xFFF6F2E8))
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                EditorQuietHint("왼쪽 위를 누르고 오른쪽 아래로 쓸어 붙여 봐. 중간에 놓아도 이어서 붙일 수 있어.")
                EditorTextAction(text = "자리 다시 잡기", onClick = onBackToAim, enabled = true)
            }
        }
    }
}

private const val PEEL_FADE_IN_MS = 180
private const val PEEL_FADE_OUT_MS = 220
private const val ATTACH_HANDOVER_MS = 140L
private val TOUCH_REACH = doubleArrayOf(6.0, 12.0)
