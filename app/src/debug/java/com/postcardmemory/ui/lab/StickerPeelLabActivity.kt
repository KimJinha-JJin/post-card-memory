package com.postcardmemory.ui.lab

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as NativeCanvas
import android.graphics.Color as NativeColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.postcardmemory.R
import com.postcardmemory.ui.gallery.rememberSystemReducedMotion
import java.nio.ByteBuffer
import kotlinx.coroutines.channels.Channel

/**
 * 165일차 스티커 박리 실험실. 디버그 빌드에만 있고(src/debug) 런처 아이콘이 없다.
 * 실행: adb shell am start -n com.postcardmemory/.ui.lab.StickerPeelLabActivity
 *
 * 승인된 HTML 목업(docs/ai/mockups/day165-sticker-peel-motion)의 물성과 조작을 Android로 옮긴 것이다.
 * Room·엽서 파일·스티커 통·설정을 읽거나 쓰지 않는다. 화면을 나가면 상태는 사라진다.
 */
class StickerPeelLabActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { StickerPeelLabScreen() } }
    }
}

/**
 * 목업의 그리기 코드로 미리 인쇄한 세 장(배경 용지, 딸기 한 장, 떼어낸 자리의 이형지)과
 * 매 프레임 계산하는 들린 종이를 한 장면으로 그린다. 비트맵은 만들 때 한 번만 잡는다.
 */
internal class StickerPeelArt(
    private val sheet: Bitmap,
    private val print: Bitmap,
    private val liner: Bitmap,
    scale: Int = print.width / StickerPeelGeometry.SPAN
) {
    val surface: StickerPeelSurface
    private val face: Bitmap
    private val shade = Bitmap.createBitmap(StickerPeelSurface.SHADE_SIZE, StickerPeelSurface.SHADE_SIZE, Bitmap.Config.ALPHA_8)
    private val shadeBuffer: ByteBuffer
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val shadePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { color = NativeColor.rgb(55, 35, 18) }
    private val fixed = Path()
    private var foldedProgress = Double.NaN
    private var foldedLean = Double.NaN

    init {
        val size = StickerPeelGeometry.SPAN * scale
        val turned = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        NativeCanvas(turned).apply {
            translate(size / 2f, size / 2f)
            rotate(-ANGLE_DEG)
            drawBitmap(print, null, RectF(-size / 2f, -size / 2f, size / 2f, size / 2f), smooth)
        }
        surface = StickerPeelSurface(scale, IntArray(size * size).also { turned.getPixels(it, 0, size, 0, 0, size, size) })
        turned.recycle()
        face = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        shadeBuffer = ByteBuffer.wrap(surface.shade)
        check(shade.rowBytes == StickerPeelSurface.SHADE_SIZE) { "그림자 비트맵 줄 너비" }
    }

    private fun fold(progress: Double, lean: Double) {
        if (progress == foldedProgress && lean == foldedLean) return
        foldedProgress = progress
        foldedLean = lean
        surface.fold(progress, lean)
        val from = surface.firstRow
        face.setPixels(surface.face, from * surface.size, surface.size, 0, from, surface.size, surface.lastRow - from + 1)
        shadeBuffer.rewind()
        shade.copyPixelsFromBuffer(shadeBuffer)
        // 붙어 있는 쪽 윤곽. boundary가 ±45 밖에서 일정하므로 네 점이면 곡면 계산의 박리선과 정확히 겹친다
        fixed.rewind()
        fixed.moveTo(-HALF, -HALF)
        for (v in doubleArrayOf(-80.0, -StickerPeelGeometry.SKEW_LIMIT, StickerPeelGeometry.SKEW_LIMIT, 80.0)) {
            fixed.lineTo(StickerPeelGeometry.boundary(progress, v, lean).toFloat(), v.toFloat())
        }
        fixed.lineTo(-HALF, HALF)
        fixed.close()
    }

    fun draw(canvas: NativeCanvas, width: Float, progress: Double, lean: Double) {
        canvas.save()
        canvas.scale(width / StickerPeelGeometry.SCENE_W, width / StickerPeelGeometry.SCENE_W)
        canvas.drawBitmap(sheet, null, SCENE, smooth)
        canvas.translate(StickerPeelGeometry.CENTER_X, StickerPeelGeometry.CENTER_Y)
        if (progress == 0.0) {
            canvas.drawBitmap(print, null, STICKER, smooth)
        } else {
            fold(progress, lean)
            canvas.drawBitmap(liner, null, LINER, smooth)
            canvas.rotate(ANGLE_DEG)
            canvas.drawBitmap(shade, null, SHADE, shadePaint)
            canvas.save()
            canvas.clipPath(fixed)
            canvas.rotate(-ANGLE_DEG)
            canvas.drawBitmap(print, null, STICKER, smooth)
            canvas.restore()
            canvas.drawBitmap(face, null, STICKER, smooth)
        }
        canvas.restore()
    }

    companion object {
        private val ANGLE_DEG = Math.toDegrees(StickerPeelGeometry.ANGLE).toFloat()
        private const val HALF = StickerPeelGeometry.HALF.toFloat()
        private val SCENE = RectF(0f, 0f, StickerPeelGeometry.SCENE_W, StickerPeelGeometry.SCENE_H)
        private val STICKER = RectF(-HALF, -HALF, HALF, HALF)
        private val LINER = RectF(-58f, -58f, 58f, 58f)
        private val SHADE = (HALF + StickerPeelSurface.SHADE_PAD.toFloat() / StickerPeelSurface.SHADE_SCALE).let { RectF(-it, -it, it, it) }

        fun load(resources: Resources): StickerPeelArt {
            fun image(@DrawableRes id: Int) =
                BitmapFactory.decodeResource(resources, id, BitmapFactory.Options().apply { inScaled = false })
            return StickerPeelArt(
                image(R.drawable.sticker_lab_sheet),
                image(R.drawable.sticker_lab_print),
                image(R.drawable.sticker_lab_liner)
            )
        }
    }
}

private val INK = Color(0xFF263F34)

@Composable
internal fun StickerPeelLabScreen(session: StickerPeelSession = remember { StickerPeelSession() }) {
    val resources = LocalResources.current
    val art = remember(resources) { StickerPeelArt.load(resources) }
    val reducedMotion = rememberSystemReducedMotion()
    var zoomed by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(IDLE) }
    // 프레임마다 그리기 단계만 다시 돈다(화면 재구성 없음)
    val redraw = remember { mutableIntStateOf(0) }
    val wake = remember { Channel<Unit>(Channel.CONFLATED) }

    fun changed() {
        status = when {
            session.complete -> "한 장을 다 떼었어"
            session.held -> "당기고 있어"
            else -> IDLE
        }
        wake.trySend(Unit)
    }

    LaunchedEffect(session, reducedMotion) {
        while (true) {
            var last = 0L
            while (session.moving) {
                withFrameNanos { now ->
                    val dt = if (last == 0L) StickerPeelSession.FIRST_FRAME_MS else (now - last) / 1_000_000.0
                    last = now
                    session.advance(dt, reducedMotion)
                    redraw.intValue++
                }
                if (session.complete) changed()
            }
            wake.receive()
        }
    }
    // 홈으로 나가거나 화면이 꺼지면 잡은 손을 놓은 것으로 본다
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        session.cancel()
        changed()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF6F2E8))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text("산딸기 스티커 떼기", color = INK, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
            Text("오른쪽 위 딸기의 붉은 끝을 누르고 왼쪽 위로 당겨 봐.", Modifier.padding(vertical = 10.dp), color = INK, fontSize = 15.sp)
        }
        Canvas(
            Modifier
                .widthIn(max = if (zoomed) 536.dp else 320.dp)
                .fillMaxWidth()
                .aspectRatio(StickerPeelGeometry.SCENE_W / StickerPeelGeometry.SCENE_H)
                .clipToBounds()
                .semantics { contentDescription = "오른쪽 위 딸기 스티커 박리 실험" }
                .pointerInput(session, art) {
                    awaitPointerEventScope {
                        while (true) {
                            for (change in awaitPointerEvent().changes) {
                                val unit = StickerPeelGeometry.SCENE_W.toDouble() / size.width
                                val x = change.position.x * unit - StickerPeelGeometry.CENTER_X
                                val y = change.position.y * unit - StickerPeelGeometry.CENTER_Y
                                val id = change.id.value
                                when {
                                    change.pressed && !change.previousPressed ->
                                        session.press(id, x, y, art.surface.contains(x, y))
                                    change.pressed -> session.drag(id, x, y)
                                    // 시스템이 터치를 거두면 Compose는 이미 소비된 '뗌'으로 알려 준다
                                    change.previousPressed && change.isConsumed -> session.cancel()
                                    change.previousPressed -> session.lift(id)
                                }
                                change.consume()
                            }
                            changed()
                        }
                    }
                }
        ) {
            redraw.intValue
            drawIntoCanvas { art.draw(it.nativeCanvas, size.width, session.progress, session.lean) }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            PeelLabButton("초기화") {
                session.reset()
                redraw.intValue++
                changed()
            }
            PeelLabButton(if (zoomed) "기본 크기" else "확대") { zoomed = !zoomed }
            Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = INK, fontSize = 15.sp)
        }
        Box(Modifier.fillMaxWidth().heightIn(max = 1.dp).background(Color(0xFFBDC0AC)).padding(top = 1.dp))
        Text(
            "중간에 멈추거나 반대로 밀어 볼 수 있어. 끝까지 떼기 전에 손을 놓으면 처음으로 돌아가.",
            Modifier.padding(top = 14.dp), color = INK, fontSize = 15.sp, lineHeight = 25.sp
        )
    }
}

private const val IDLE = "가장자리를 잡아 봐"

@Composable
private fun PeelLabButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .border(1.dp, Color(0xFFA1AB9A))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = INK, fontSize = 15.sp) }
}
