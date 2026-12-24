package com.postcardmemory.ui.detail

import android.app.Application
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.postcardmemory.ui.components.LabelStickerContent
import com.postcardmemory.ui.components.MaskingTapeContent
import com.postcardmemory.ui.components.SealPreviewContent
import com.postcardmemory.ui.components.TextStickerContent
import java.io.File
import java.time.Duration
import kotlin.math.hypot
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

/**
 * 167일차 선택 칼선을 앱의 실제 꾸미기 그리기 위에 얹어, 객체를 덮지 않고 5dp 떨어져 감싸는지 화소로 본다.
 * 눈으로 볼 그림은 build/reports/die-line-day167/에 남긴다(커밋 대상 아님).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class DecorationDieLineRenderTest {
    private val out =
        File(if (File("src/main").exists()) "." else "app", "build/reports/die-line-day167").apply { mkdirs() }

    private class Case(
        val name: String,
        val source: DieLineSource,
        val rotation: Float = 0f,
        val cutout: Bitmap? = null,
        val content: @Composable BoxScope.() -> Unit
    )

    /** 가로로 긴 사진 속 한쪽에 치우친 누끼 — 칸의 대부분이 투명하다. */
    private val cutout =
        Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888).also {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(176, 60, 52) }
            Canvas(it).apply {
                drawCircle(260f, 300f, 130f, paint)
                drawRect(RectF(240f, 60f, 290f, 200f), paint)
                drawRect(RectF(360f, 280f, 520f, 330f), paint)
            }
        }

    private fun tape(style: MaskingTapeEdgeStyle) =
        MaskingTapeItem(style = MaskingTapeStyle.entries.first(), edgeStyle = style)

    private fun cases(): List<Case> =
        listOf(
            Case("photo", BasicPhotoDieLine) {
                Box(Modifier.size(120.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF5F8A6B)))
            },
            Case("cutout", DieLineSource.Cutout(Uri.parse("file:///none")), 25f, cutout) {
                Image(cutout.asImageBitmap(), null, Modifier.size(150.dp), contentScale = ContentScale.Fit)
            },
            Case("text", DieLineSource.Text("바다 여행", 32f), -6f) {
                // 흰 외곽선은 흰 바탕에 묻혀 잴 수 없어 같은 짙은 색으로 둔다.
                TextStickerContent("바다 여행", 0xFF1A1324, 44f, outlineColorArgb = 0xFF1A1324)
            },
            Case("label", LabelDieLine, 12f) {
                LabelStickerContent("JEJU 2026", LabelTapeStyle.entries.first(), 15f)
            }
        ) +
            PhotoStickerEdgeStyle.entries.filter { it != PhotoStickerEdgeStyle.DEFAULT }.map { style ->
                val sticker =
                    PhotoStickerItem(
                        originalUri = Uri.EMPTY, displayedUri = Uri.EMPTY, edgeStyle = style, edgeSeed = 77L
                    )
                Case("paper-$style", photoStickerDieLine(sticker), 9f) {
                    Box(
                        Modifier.size(120.dp)
                            .then(Modifier.photoStickerPaper(photoStickerPaperSpec(style, 77L)!!, false, false))
                            .background(Color(0xFF5F8A6B))
                    )
                }
            } +
            MaskingTapeEdgeStyle.entries.map { style ->
                Case("tape-$style", maskingTapeDieLine(tape(style)), -8f) {
                    MaskingTapeContent(tape(style), Modifier.size(132.dp, 40.dp))
                }
            } +
            SealType.entries.map { type ->
                Case("seal-$type", sealDieLine(type), 10f) {
                    SealPreviewContent(type, Color(0xFFB33A32), 0L, modifier = Modifier.size(90.dp))
                }
            }

    @Test
    fun everyDecoration_isOutlinedOutsideItsOwnShape() {
        val side = 260
        RuntimeEnvironment.setQualifiers("w${side}dp-h${side}dp-xhdpi")
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        try {
            val activity = controller.get()
            val linked =
                File(
                    if (File("src/main").exists()) "build" else "app/build",
                    "intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_"
                )
            AssetManager::class.java.getDeclaredMethod("addAssetPath", String::class.java)
                .invoke(activity.assets, linked.absolutePath)
            val density = activity.resources.displayMetrics.density
            val px = (side * density).toInt()
            val root = activity.findViewById<View>(android.R.id.content)

            var case by mutableStateOf<Case?>(null)
            var selected by mutableStateOf(false)
            val cache = DieLineCache()
            activity.setContent {
                Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                    case?.let {
                        Box(Modifier.graphicsLayer { rotationZ = it.rotation }) {
                            it.content(this)
                            if (selected) DecorationDieLine(it.source, cache)
                        }
                    }
                }
            }

            fun shot(): Bitmap {
                repeat(12) {
                    Snapshot.sendApplyNotifications()
                    root.measure(
                        View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY)
                    )
                    root.layout(0, 0, px, px)
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(60))
                    Thread.sleep(15)
                }
                return Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
            }

            fun Bitmap.all() = IntArray(px * px).also { getPixels(it, 0, px, 0, 0, px, px) }

            for (next in cases()) {
                // 누끼 파일 읽기(Coil)는 여기서 확인하지 않고, 같은 그림으로 잰 윤곽을 미리 넣는다.
                if (next.source !is DieLineSource.Plate) {
                    cache.put(next.source, dieLineArt(activity.resources, next.source, next.cutout)!!)
                }
                selected = false
                case = next
                var plain = shot().all()
                if (next.source === LabelDieLine) {
                    // 라벨은 임시 그림으로 시작해 백그라운드에서 만든 재질로 바뀐다. 느린 컴퓨터에서
                    // 임시 그림을 기준으로 삼지 않도록 바뀔 때까지(이미 바뀌었으면 3초) 기다린다.
                    val first = plain
                    val deadline = System.nanoTime() + 3_000_000_000L
                    while (plain.contentEquals(first) && System.nanoTime() < deadline) plain = shot().all()
                }
                selected = true
                val marked = shot()
                File(out, "${next.name}.png").outputStream().use { marked.compress(Bitmap.CompressFormat.PNG, 100, it) }
                val withLine = marked.all()

                val shape = BooleanArray(px * px) { luma(plain[it]) < 250 }
                val line = (0 until px * px).filter { luma(withLine[it]) < 170 && luma(plain[it]) >= 250 }
                assertTrue("${next.name}: 선이 보여야 함", line.size > 200)
                val changedInside =
                    (0 until px * px).count { shape[it] && withLine[it] != plain[it] }
                assertEquals("${next.name}: 객체 위 화소는 그대로", 0, changedInside)

                val reach = (12 * density).toInt()
                val nearest =
                    line.filterIndexed { i, _ -> i % 7 == 0 }.map { p ->
                        var best = Float.MAX_VALUE
                        for (dy in -reach..reach) for (dx in -reach..reach) {
                            val x = p % px + dx
                            val y = p / px + dy
                            if (x in 0 until px && y in 0 until px && shape[y * px + x]) {
                                best = minOf(best, hypot(dx.toFloat(), dy.toFloat()))
                            }
                        }
                        best / density
                    }
                println("DIE_LINE ${next.name} gap min=${nearest.min()} median=${nearest.sorted()[nearest.size / 2]}")
                // 선의 안쪽 가장자리는 5dp - 선 절반이다. 글자·도장·찢긴 종이는 패인 곳을 메우므로
                // 전체 간격이 아니라 가장 가까운 자리로 본다.
                // AIR MAIL은 원래 글자가 틀 밖으로 조금 나와 있고, 선은 틀에 맞춘다.
                // 별 도장은 바늘처럼 뾰족한 끝이 계산 칸보다 가늘어 그만큼 깎여 재진다.
                val least = if (next.name in setOf("seal-AIR_MAIL", "seal-STAR_STAMP")) 2f else 2.9f
                // 모서리에서는 0.75dp 칸 계산과 종이 테두리 선 때문에 1dp 남짓 더 가까울 수 있다.
                assertTrue("${next.name}: 가장 가까운 간격 ${nearest.min()}", nearest.min() in least..5.3f)
                if (next.source is DieLineSource.Plate || next.source is DieLineSource.Cutout) {
                    assertEquals("${next.name}: 간격 5dp", 5f, nearest.sorted()[nearest.size / 2], 1f)
                }
            }
        } finally {
            controller.pause().stop().destroy()
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
        }
    }

    @Test
    fun lineIsReextractedQuickly_fromMeasuredShape() {
        val source = DieLineSource.Text("아주 긴 글자도 선택할 수 있어야 하니까 길게 써 본 글", 32f)
        val art = dieLineArt(RuntimeEnvironment.getApplication().resources, source)!!
        repeat(50) { art.field.contours(5f) }
        val measured = System.nanoTime()
        repeat(50) { assertTrue(art.field.contours(5f / (0.5f + it * 0.05f)).isNotEmpty()) }
        println(
            "DIE_LINE_TIME " +
                "extract=${(System.nanoTime() - measured) / 50 / 1e6}ms"
        )
    }

    private fun luma(color: Int) =
        (AndroidColor.red(color) * 3 + AndroidColor.green(color) * 6 + AndroidColor.blue(color)) / 10
}
