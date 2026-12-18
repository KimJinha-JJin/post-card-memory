package com.postcardmemory.ui.lab

import android.content.Intent
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.postcardmemory.ui.detail.stickerpaper.StickerAttachBend
import com.postcardmemory.ui.detail.stickerpaper.StickerAttachGeometry
import com.postcardmemory.ui.detail.stickerpaper.StickerAttachSession
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelGeometry
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelSession
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelSurface
import com.postcardmemory.ui.detail.stickerpaper.stickerSurface
import com.postcardmemory.ui.gallery.rememberSystemReducedMotion
import java.nio.ByteBuffer
import kotlin.math.hypot
import kotlinx.coroutines.channels.Channel

/**
 * 166일차 스티커 부착 실험실. 디버그 빌드에만 있고(src/debug) 런처 아이콘이 없다.
 * 실행: adb shell am start -n com.postcardmemory/.ui.lab.StickerAttachLabActivity
 *
 * 떼기 실험과 같은 딸기 인쇄면을 엽서에 붙인다. 두 동작은 아직 이어져 있지 않다.
 * Room·엽서 파일·스티커 통·설정을 읽거나 쓰지 않는다. 화면을 나가면 상태는 사라진다.
 */
class StickerAttachLabActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                StickerAttachLabScreen(onOpenPeel = { startActivity(Intent(this, StickerPeelLabActivity::class.java)) })
            }
        }
    }
}

/** 엽서, 붙은 부분(원래 인쇄면 그대로), 들린 부분(매 프레임 계산)을 한 장면으로 그린다. */
internal class StickerAttachArt(
    paper: Bitmap,
    private val print: Bitmap,
    scale: Int = print.width / StickerPeelGeometry.SPAN
) {
    val surface = stickerSurface(print, scale)
    private val card = postcard(paper)
    private val face = Bitmap.createBitmap(surface.size, surface.size, Bitmap.Config.ARGB_8888)
    private val shade = Bitmap.createBitmap(StickerPeelSurface.SHADE_SIZE, StickerPeelSurface.SHADE_SIZE, Bitmap.Config.ALPHA_8)
    private val shadeBuffer = ByteBuffer.wrap(surface.shade)
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val shadePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { color = SHADOW }
    private val edgePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { color = SHADOW; alpha = 110 }
    private val attached = Path()

    /** 붙은 종이의 얇은 두께 — 다 붙은 뒤에도 남는다. */
    private val edge = Bitmap.createBitmap(print.width, print.height, Bitmap.Config.ALPHA_8).also { target ->
        val offset = IntArray(2)
        val blurred = print.extractAlpha(
            Paint().apply { maskFilter = BlurMaskFilter(.7f * scale, BlurMaskFilter.Blur.NORMAL) }, offset
        )
        NativeCanvas(target).drawBitmap(blurred, offset[0].toFloat(), offset[1].toFloat(), null)
        blurred.recycle()
    }
    private var foldedContact = Double.NaN
    private var foldedHover = Double.NaN

    init {
        check(shade.rowBytes == StickerPeelSurface.SHADE_SIZE) { "그림자 비트맵 줄 너비" }
    }

    private fun fold(contact: Double, hover: Double) {
        if (contact == foldedContact && hover == foldedHover) return
        foldedContact = contact
        foldedHover = hover
        surface.fold(StickerAttachBend(contact, hover))
        val from = surface.firstRow
        face.setPixels(surface.face, from * surface.size, surface.size, 0, from, surface.size, surface.lastRow - from + 1)
        shadeBuffer.rewind()
        shade.copyPixelsFromBuffer(shadeBuffer)
        attached.rewind()
        attached.moveTo(-HALF, -HALF)
        for (v in -StickerPeelGeometry.HALF..StickerPeelGeometry.HALF step 2) {
            attached.lineTo((StickerAttachGeometry.root(contact, v.toDouble()) + OVERLAP).toFloat(), v.toFloat())
        }
        attached.lineTo(-HALF, HALF)
        attached.close()
    }

    fun draw(canvas: NativeCanvas, width: Float, contact: Double, hover: Double) {
        canvas.save()
        canvas.scale(width / StickerPeelGeometry.SCENE_W, width / StickerPeelGeometry.SCENE_W)
        canvas.drawBitmap(card, null, SCENE, smooth)
        canvas.translate(CENTER_X, CENTER_Y)
        if (contact == 1.0) {
            drawAttached(canvas)
        } else {
            fold(contact, hover)
            canvas.rotate(ANGLE_DEG)
            if (hover == 0.0) {
                canvas.save()
                canvas.clipPath(attached)
                canvas.rotate(-ANGLE_DEG)
                drawEdge(canvas)
                canvas.restore()
            }
            canvas.drawBitmap(shade, null, SHADE, shadePaint)
            if (hover == 0.0) {
                canvas.save()
                canvas.clipPath(attached)
                canvas.rotate(-ANGLE_DEG)
                canvas.drawBitmap(print, null, STICKER, smooth)
                canvas.restore()
            }
            canvas.drawBitmap(face, null, STICKER, smooth)
        }
        canvas.restore()
    }

    private fun drawAttached(canvas: NativeCanvas) {
        drawEdge(canvas)
        canvas.drawBitmap(print, null, STICKER, smooth)
    }

    private fun drawEdge(canvas: NativeCanvas) {
        canvas.save()
        canvas.translate(.35f, .6f)
        canvas.drawBitmap(edge, null, STICKER, edgePaint)
        canvas.restore()
    }

    companion object {
        const val CENTER_X = 128f
        const val CENTER_Y = 132f
        private val ANGLE_DEG = Math.toDegrees(StickerPeelGeometry.ANGLE).toFloat()
        private const val HALF = StickerPeelGeometry.HALF.toFloat()
        private val SHADOW = NativeColor.rgb(55, 35, 18)

        /** 붙은 쪽을 접촉선 너머로 이만큼 더 깔아 들린 종이와의 이음매가 비치지 않게 한다(그 폭에선 둘이 같은 자리다). */
        private const val OVERLAP = .6
        private val SCENE = RectF(0f, 0f, StickerPeelGeometry.SCENE_W, StickerPeelGeometry.SCENE_H)
        private val STICKER = RectF(-HALF, -HALF, HALF, HALF)
        private val SHADE = (HALF + StickerPeelSurface.SHADE_PAD.toFloat() / StickerPeelSurface.SHADE_SCALE).let { RectF(-it, -it, it, it) }

        /** 앱이 쓰는 종이 타일로 만든 엽서 한 장과 책상. 한 번만 그려 둔다. */
        private fun postcard(paper: Bitmap): Bitmap {
            val s = 4
            val bitmap = Bitmap.createBitmap(StickerPeelGeometry.SCENE_W.toInt() * s, StickerPeelGeometry.SCENE_H.toInt() * s, Bitmap.Config.ARGB_8888)
            val canvas = NativeCanvas(bitmap)
            canvas.scale(s.toFloat(), s.toFloat())
            canvas.drawColor(NativeColor.rgb(104, 128, 110))
            val card = RectF(14f, 30f, 266f, 252f)
            canvas.drawRect(RectF(card).apply { offset(1f, 2f) }, Paint().apply {
                color = NativeColor.argb(120, 28, 36, 28)
                maskFilter = BlurMaskFilter(3f, BlurMaskFilter.Blur.NORMAL)
            })
            canvas.save()
            canvas.clipRect(card)
            canvas.drawBitmap(paper, null, RectF(card.left, card.top, card.right, card.top + card.width()), Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            return bitmap
        }

        fun load(resources: Resources): StickerAttachArt {
            fun image(@DrawableRes id: Int) =
                BitmapFactory.decodeResource(resources, id, BitmapFactory.Options().apply { inScaled = false })
            return StickerAttachArt(image(R.drawable.gallery_paper_tile), image(R.drawable.sticker_lab_print))
        }
    }
}

/** 누를 수 있는 자리. 떠 있는 종이는 모양이 바뀌므로 윤곽 대신 손가락이 들어갈 둥근 범위로 본다. */
internal fun onAttachSticker(x: Double, y: Double) = hypot(x, y) <= 64

@Composable
internal fun StickerAttachLabScreen(
    session: StickerAttachSession = remember { StickerAttachSession() },
    onOpenPeel: () -> Unit = {}
) {
    val resources = LocalResources.current
    val art = remember(resources) { StickerAttachArt.load(resources) }
    val reducedMotion = rememberSystemReducedMotion()
    var zoomed by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(IDLE) }
    // 프레임마다 그리기 단계만 다시 돈다(화면 재구성 없음)
    val redraw = remember { mutableIntStateOf(0) }
    val wake = remember { Channel<Unit>(Channel.CONFLATED) }

    fun changed() {
        status = when {
            session.complete -> "다 붙었어"
            session.held -> "붙이고 있어"
            session.target > 0 -> "여기까지 붙었어. 이어서 쓸어 봐"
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
    // 홈으로 나가거나 화면이 꺼지면 누르던 손을 놓은 것으로 본다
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
            Text("산딸기 스티커 붙이기", color = INK, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
            Text("잎을 누르고, 붉은 끝 쪽으로 쓸어내려 봐.", Modifier.padding(vertical = 10.dp), color = INK, fontSize = 15.sp)
        }
        Canvas(
            Modifier
                .widthIn(max = if (zoomed) 536.dp else 320.dp)
                .fillMaxWidth()
                .aspectRatio(StickerPeelGeometry.SCENE_W / StickerPeelGeometry.SCENE_H)
                .clipToBounds()
                .semantics { contentDescription = "엽서에 딸기 스티커 붙이기 실험" }
                .pointerInput(session) {
                    awaitPointerEventScope {
                        while (true) {
                            for (change in awaitPointerEvent().changes) {
                                val unit = StickerPeelGeometry.SCENE_W.toDouble() / size.width
                                val x = change.position.x * unit - StickerAttachArt.CENTER_X
                                val y = change.position.y * unit - StickerAttachArt.CENTER_Y
                                val id = change.id.value
                                when {
                                    change.pressed && !change.previousPressed ->
                                        session.press(id, x, y, onAttachSticker(x, y))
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
            drawIntoCanvas { art.draw(it.nativeCanvas, size.width, session.contact, session.hover) }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            PeelLabButton("초기화") {
                session.reset()
                redraw.intValue++
                changed()
            }
            PeelLabButton(if (zoomed) "기본 크기" else "확대") { zoomed = !zoomed }
            PeelLabButton("떼기 화면", onOpenPeel)
            Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = INK, fontSize = 15.sp)
        }
        Text(
            "중간에 손을 놓으면 거기까지 붙은 채로 있어. 다시 눌러서 이어 붙이면 돼.",
            Modifier.padding(top = 14.dp), color = INK, fontSize = 15.sp, lineHeight = 25.sp
        )
    }
}

private const val IDLE = "스티커가 떠 있어"
