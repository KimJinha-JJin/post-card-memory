package com.postcardmemory.ui.detail

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.net.Uri
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File
import java.time.Duration
import kotlin.math.roundToInt
import com.postcardmemory.ui.detail.stickerpaper.PhotoStickerLook
import com.postcardmemory.ui.detail.stickerpaper.StickerPaperArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/** 167일차: 조준 화면에서 보이던 그림과 엽서에 붙은 그림이 같은 자리에 오는지 화소로 본다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class PhotoStickerLandingRenderTest {
    private val board = 264
    private val baseSide = 120.dp

    /** 그림이 칸 왼쪽 위에 치우친 누끼. */
    private fun cutoutFile(): Uri {
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawCircle(120f, 140f, 70f, Paint().apply { color = AndroidColor.RED })
        return save(bitmap)
    }

    private fun photoFile(): Uri =
        save(Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(AndroidColor.RED) })

    private fun save(bitmap: Bitmap): Uri {
        val file = File.createTempFile("landing", ".png").apply { deleteOnExit() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }

    /** DetailScreen이 엽서 위 사진 스티커를 놓는 방식 그대로. */
    @Composable
    private fun Placed(sticker: PhotoStickerItem) {
        val spec = photoStickerPaperSpec(sticker.renderedEdgeStyle(), sticker.edgeSeed)
        Box(
            Modifier
                .offset { IntOffset(sticker.offset!!.x.roundToInt(), sticker.offset.y.roundToInt()) }
                .size(baseSide * sticker.scale)
        ) {
            AsyncImage(
                model = sticker.displayedUri,
                contentDescription = null,
                contentScale = if (sticker.isBackgroundRemoved) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (spec != null || sticker.isBackgroundRemoved) Modifier
                        else Modifier.clip(RoundedCornerShape(16.dp))
                    )
                    .graphicsLayer {
                        rotationZ = sticker.rotationDegrees
                        scaleX = if (sticker.flipHorizontal) -1f else 1f
                        scaleY = if (sticker.flipVertical) -1f else 1f
                    }
                    .then(
                        spec?.let { Modifier.photoStickerPaper(it, sticker.flipHorizontal, sticker.flipVertical) }
                            ?: Modifier
                    )
            )
        }
    }

    private fun onBoard(block: (show: (@Composable () -> Unit) -> Offset, px: Int, density: Float) -> Unit) {
        RuntimeEnvironment.setQualifiers("w${board}dp-h${board}dp-xhdpi")
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        try {
            val activity = controller.get()
            val density = activity.resources.displayMetrics.density
            val px = (board * density).toInt()
            val root = activity.findViewById<View>(android.R.id.content)
            var content by mutableStateOf<@Composable () -> Unit>({})
            activity.setContent {
                Box(Modifier.fillMaxSize().background(Color.White)) { content() }
            }
            val show = { next: @Composable () -> Unit ->
                content = next
                repeat(25) {
                    Snapshot.sendApplyNotifications()
                    root.measure(
                        View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY)
                    )
                    root.layout(0, 0, px, px)
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40))
                    Thread.sleep(20)
                }
                redCenter(Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) })
            }
            block(show, px, density)
        } finally {
            controller.pause().stop().destroy()
            // 다음 테스트의 화면 갱신을 막지 않게 남은 프레임을 비운다.
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
        }
    }

    /** 붉게 보이는 부분을 감싸는 상자의 중심. */
    private fun redCenter(bitmap: Bitmap): Offset {
        var left = Int.MAX_VALUE
        var top = Int.MAX_VALUE
        var right = -1
        var bottom = -1
        for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
            val c = bitmap.getPixel(x, y)
            if (AndroidColor.red(c) - AndroidColor.green(c) > 40) {
                left = minOf(left, x); right = maxOf(right, x); top = minOf(top, y); bottom = maxOf(bottom, y)
            }
        }
        assertTrue("그림이 보여야 함", right >= 0)
        return Offset((left + right + 1) / 2f, (top + bottom + 1) / 2f)
    }

    private class Case(
        val label: String,
        val cutout: Boolean,
        val scale: Float = 1f,
        val rotation: Float = 0f,
        /** 사용자가 톡 누른 자리(dp). null이면 처음 자리 그대로. */
        val tap: Offset? = null,
        val flipHorizontal: Boolean = false,
        val flipVertical: Boolean = false,
        val edgeStyle: PhotoStickerEdgeStyle = PhotoStickerEdgeStyle.DEFAULT
    )

    private fun near(label: String, expected: Offset, actual: Offset, tolerancePx: Float = 2f) =
        assertTrue("$label: $expected != $actual", (expected - actual).getDistance() <= tolerancePx)

    @Test
    fun aimedPicture_sweptPicture_andPlacedPicture_shareOneCenter() = onBoard { show, px, density ->
        val size = IntSize(px, px)
        val base = 120 * density
        val photo = photoFile()
        val cutout = cutoutFile()
        val silhouette =
            photoStickerCutoutSilhouette(400, 400) { x, y -> (x - 120) * (x - 120) + (y - 140) * (y - 140) < 4900 }
        val cases =
            listOf(false, true).flatMap { cut ->
                listOf(
                    Case("가운데", cut),
                    Case("왼쪽 위 모서리", cut, tap = Offset.Zero),
                    Case("오른쪽 아래 모서리", cut, tap = Offset(264f, 264f)),
                    Case("축소", cut, scale = 0.5f, tap = Offset(90f, 170f)),
                    Case("확대", cut, scale = 1.6f),
                    Case("엽서보다 크게", cut, scale = 2.5f),
                    Case("회전", cut, rotation = 40f, tap = Offset(150f, 110f)),
                    Case("확대+회전+모서리", cut, scale = 1.4f, rotation = -65f, tap = Offset(264f, 0f)),
                    Case("보관함 좌우 뒤집기", cut, flipHorizontal = true),
                    Case("보관함 상하 뒤집기+회전+모서리", cut, rotation = 30f, tap = Offset.Zero, flipVertical = true)
                )
            } + PhotoStickerEdgeStyle.entries.flatMap {
                listOf(
                    Case("보관함 $it", false, edgeStyle = it),
                    Case("보관함 $it 회전", false, rotation = 25f, edgeStyle = it)
                )
            }

        for (case in cases) {
            val label = "${if (case.cutout) "누끼" else "사진"} ${case.label}"
            val uri = if (case.cutout) cutout else photo
            val session = PhotoStickerPlaceSession<Uri>()
            fun aim() = session.phase as PhotoStickerPlacePhase.Aiming<Uri>
            fun side() = photoStickerSidePx(base, aim().scale, size)
            session.startAiming(
                uri, size, base, uri.takeIf { case.cutout }, case.cutout, silhouette.takeIf { case.cutout },
                case.flipHorizontal, case.flipVertical, case.edgeStyle, 77L
            )
            session.transformAim(case.scale, case.rotation, size, base)
            case.tap?.let { session.moveAim(it * density - aim().visibleCenterShift(side()), size, base) }

            val aim = aim()
            val side = side()
            val crosshair = aim.center + aim.visibleCenterShift(side)
            val aimed = show { PhotoStickerAimLayer(aim, baseSide, size, false, {}, { _, _ -> }) }
            // 폴라로이드는 종이 안에서 사진 칸이 위로 치우쳐, 붉은 사진만으로는 십자와 견줄 수 없다.
            if (case.edgeStyle == PhotoStickerEdgeStyle.DEFAULT) near("$label 십자 = 조준 그림", crosshair, aimed, 5f)

            session.beginPlace()
            // 뒤로 갔다가 다시 붙여도 조준은 그대로다.
            session.returnToAiming()
            assertEquals(label, aim, session.phase)
            session.beginPlace()

            val item =
                session.takeContactPlacement(base, size)!!.toPhotoStickerItem().copy(
                    flipHorizontal = case.flipHorizontal, flipVertical = case.flipVertical,
                    edgeStyle = case.edgeStyle, edgeSeed = 77L
                )
            near("$label 좌표", aim.center, item.offset!! + Offset(side / 2f, side / 2f), 0.01f)
            val landed = show { Placed(item) }
            // 소프트웨어 캔버스는 반투명 layer를 회전 전 칸으로 잘라, 돌린 오림 종이의 조준 그림은 여기서 잴 수 없다.
            if (case.edgeStyle == PhotoStickerEdgeStyle.DEFAULT || case.rotation == 0f) {
                near("$label 조준 그림 = 붙은 그림", aimed, landed)
            }

            // 쓸어 붙이기의 마지막 그림
            val bitmap = android.graphics.BitmapFactory.decodeFile(uri.path)
            val art =
                StickerPaperArt.forAttach(
                    bitmap,
                    PhotoStickerLook(
                        uri, case.cutout, case.rotation, case.flipHorizontal, case.flipVertical, case.edgeStyle, 77L
                    ),
                    side, 16 * density
                )
            val swept = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            swept.eraseColor(AndroidColor.WHITE)
            Canvas(swept).apply {
                translate(aim.center.x, aim.center.y)
                scale(side / StickerPaperArt.CELL, side / StickerPaperArt.CELL)
                art.drawAttach(this, 1.0, 0.0)
            }
            near("$label 쓸어 붙인 그림 = 붙은 그림", redCenter(swept), landed, 3f)

            // 저장한 자리를 다시 열 때의 경계 맞춤도 자리를 옮기지 않는다.
            val cell = IntSize(side.roundToInt(), side.roundToInt())
            near(
                "$label 재진입", item.offset,
                clampPhotoStickerOffset(item.offset, size, cell, case.cutout, null, case.rotation), 1f
            )
        }
    }
}
