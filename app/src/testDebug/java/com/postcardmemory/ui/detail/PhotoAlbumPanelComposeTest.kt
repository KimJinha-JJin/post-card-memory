package com.postcardmemory.ui.detail

import android.app.Application
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import com.postcardmemory.data.Postcard
import com.postcardmemory.ui.components.EditorUndoRedoButtons
import com.postcardmemory.ui.components.PostcardLayoutStyle
import com.postcardmemory.ui.theme.InkPrimary
import java.io.File
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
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

/** 171일차 사진첩을 실제 Compose로 그린다. 기기 GPU·손맛 검사는 아니다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class PhotoAlbumPanelComposeTest {

    private val postcard = Postcard(
        imagePath = "", title = "", message = "겨울 언덕을 걸은 날", capturedAt = 1_798_000_000_000L
    )

    private fun photo(size: Int = 300): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            val paint = Paint()
            listOf(0xFF8FB4C8, 0xFFF3D9B4, 0xFF9AA06F, 0xFF6F7A4E).forEachIndexed { index, color ->
                paint.color = color.toInt()
                canvas.drawRect(0f, size * index / 4f, size.toFloat(), size * (index + 1) / 4f, paint)
            }
            paint.color = 0xFFC2574A.toInt()
            canvas.drawCircle(size * .7f, size * .6f, size * .12f, paint)
        }

    private fun thumbnails(card: Postcard = postcard): Map<PostcardLayoutStyle, ImageBitmap> {
        val source = photo()
        return PostcardLayoutStyle.entries.associateWith {
            renderPhotoAlbumThumbnail(source, photoAlbumThumbnailKey(card), it, 162).asImageBitmap()
        }
    }

    private fun pixels(bitmap: Bitmap) =
        IntArray(bitmap.width * bitmap.height).also {
            bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        }

    private class Screen(val root: View, val settle: () -> Unit) {
        private fun owner(view: View): RootForTest? =
            view as? RootForTest ?: (view as? ViewGroup)?.let { group ->
                (0 until group.childCount).firstNotNullOfOrNull { owner(group.getChildAt(it)) }
            }

        fun nodes(): List<SemanticsNode> {
            fun all(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::all)
            return all(owner(root)!!.semanticsOwner.unmergedRootSemanticsNode)
        }

        fun indexes() = nodes().filter { it.config.getOrNull(SemanticsProperties.Selected) != null }
        fun hasText(value: String) =
            nodes().any { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == value } == true }

        fun capture(): Bitmap =
            Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
    }

    private fun show(w: Int, h: Int, fontScale: Float = 1f, content: @Composable () -> Unit, check: (Screen) -> Unit) {
        RuntimeEnvironment.setQualifiers("w${w}dp-h${h}dp-xxhdpi")
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        try {
            val activity = controller.get()
            @Suppress("DEPRECATION")
            activity.resources.updateConfiguration(
                activity.resources.configuration.apply { this.fontScale = fontScale }, activity.resources.displayMetrics
            )
            val linked = File(
                if (File("src/main").exists()) "build" else "app/build",
                "intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_"
            )
            assertTrue("현재 빌드의 리소스 패키지 필요", linked.isFile)
            AssetManager::class.java.getDeclaredMethod("addAssetPath", String::class.java)
                .invoke(activity.assets, linked.absolutePath)
            activity.setContent { Box(Modifier.fillMaxSize().background(Color(0xFFF1E5D1))) { content() } }
            val root = activity.findViewById<View>(android.R.id.content)
            fun settle() = repeat(8) {
                Snapshot.sendApplyNotifications()
                root.measure(
                    View.MeasureSpec.makeMeasureSpec(w * 3, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h * 3, View.MeasureSpec.EXACTLY)
                )
                root.layout(0, 0, w * 3, h * 3)
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            }
            settle()
            check(Screen(root, ::settle))
        } finally {
            controller.pause().stop().destroy()
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
        }
    }

    private fun save(bitmap: Bitmap, name: String) {
        val out = File(if (File("src/main").exists()) "build" else "app/build", "reports/photo-album-day171")
            .apply { mkdirs() }
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun Panel(
        layout: PostcardLayoutStyle,
        images: Map<PostcardLayoutStyle, ImageBitmap>,
        enabled: Boolean = true,
        onHeight: (Int) -> Unit = {},
        onSelect: (PostcardLayoutStyle) -> Unit = {}
    ) {
        Box(Modifier.onSizeChanged { onHeight(it.height) }) {
            PhotoAlbumPanel(
                selectedLayout = layout,
                onLayoutSelected = onSelect,
                thumbnails = images,
                enabled = enabled,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                history = {
                    EditorUndoRedoButtons(true, false, {}, {}, enabled, "실행 취소", "다시 실행")
                }
            ) {
                listOf("크기" to 100, "블러" to 30).forEach { (label, value) ->
                    EditorPercentSlider(
                        label = label, percent = value, minPercent = 0, maxPercent = 130, enabled = enabled,
                        onPreviewPercentChanged = {}, onPercentConfirmed = {},
                        inactiveTrackColor = InkPrimary.copy(alpha = .2f),
                        note = if (label == "크기") "세 레이아웃에 함께 적용" else null,
                        compact = true, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    @Test
    fun panel_fitsBelowThePostcardAndKeepsTouchTargets() {
        PhotoAlbumPaper.obtain()
        val images = thumbnails()
        // 엽서 아래에서 도크 여백 12dp를 뺀 자리: 384×750은 339dp, 360×640은 248dp.
        for ((w, h, room) in listOf(Triple(384, 750, 339), Triple(360, 640, 248))) {
            for (layout in PostcardLayoutStyle.entries) {
                var height = 0
                show(w, h, content = { Panel(layout, images, onHeight = { height = it }) }) { screen ->
                    println("ALBUM ${w}x$h $layout heightDp=${height / 3f} room=$room")
                    assertTrue("$w×$h 도구 높이 ${height / 3f}dp가 $room 안", height / 3f <= room)
                    val indexes = screen.indexes()
                    assertEquals(4, indexes.size)
                    assertEquals(
                        "고른 레이아웃 하나만 선택",
                        listOf(layout.ordinal),
                        indexes.indices.filter { indexes[it].config[SemanticsProperties.Selected] }
                    )
                    indexes.forEach { assertTrue("44dp 이상", it.size.width >= 132 && it.size.height >= 132) }
                    PostcardLayoutStyle.entries.forEach { assertTrue(it.label, screen.hasText(it.label)) }
                    assertTrue(screen.hasText("${layout.ordinal + 1} / 4"))
                    save(screen.capture(), "panel-${w}x$h-${layout.name.lowercase()}")
                }
            }
        }
    }

    @Test
    fun indexTap_reportsLayoutAndDisabledBlocksIt() {
        val images = thumbnails()
        val picked = mutableListOf<PostcardLayoutStyle>()
        var layout by mutableStateOf(PostcardLayoutStyle.STAMP)
        show(384, 750, content = { Panel(layout, images) { picked += it; layout = it } }) { screen ->
            screen.indexes()[3].config[SemanticsActions.OnClick].action!!.invoke()
            screen.settle()
            assertEquals(listOf(PostcardLayoutStyle.LETTER), picked)
            assertTrue(screen.hasText("4 / 4"))
        }
        show(384, 750, content = { Panel(layout, images, enabled = false) }) { screen ->
            assertTrue(screen.indexes().all { it.config.getOrNull(SemanticsProperties.Disabled) != null })
        }
    }

    @Test
    fun largeFont_keepsEveryIndexLabelInsideItsTab() {
        val images = thumbnails()
        for (scale in listOf(1.3f, 2f)) {
            show(360, 640, scale, content = { Panel(PostcardLayoutStyle.TAPED_FILM, images) }) { screen ->
                screen.indexes().forEach { index ->
                    val text = index.children.first { it.config.getOrNull(SemanticsProperties.Text) != null }
                    assertTrue(
                        "글자 배율 $scale 에서 이름이 색인 아래로 넘치지 않음",
                        text.boundsInRoot.bottom <= index.boundsInRoot.bottom + 1f
                    )
                }
                save(screen.capture(), "panel-font-$scale")
            }
        }
    }

    @Test
    fun thumbnails_followPostcardValuesButIgnoreBlur() {
        val source = photo()
        fun render(card: Postcard, layout: PostcardLayoutStyle) =
            pixels(renderPhotoAlbumThumbnail(source, photoAlbumThumbnailKey(card), layout, 162))
        val stamp = render(postcard, PostcardLayoutStyle.STAMP)
        assertFalse(stamp.contentEquals(render(postcard, PostcardLayoutStyle.POLAROID)))
        assertFalse(
            "확대가 견본에 반영",
            stamp.contentEquals(render(postcard.copy(stampPhotoZoom = 2f), PostcardLayoutStyle.STAMP))
        )
        assertEquals(
            "블러만 바뀌면 다시 그리지 않음",
            photoAlbumThumbnailKey(postcard), photoAlbumThumbnailKey(postcard.copy(photoEdgeBlur = .7f))
        )
        assertNotEquals(photoAlbumThumbnailKey(postcard), photoAlbumThumbnailKey(postcard.copy(polaroidPhotoZoom = 2f)))
    }

    @Test
    fun thumbnails_waitUntilDraggingStops() {
        val file = File.createTempFile("album", ".png")
        try {
            file.outputStream().use { photo(1080).compress(Bitmap.CompressFormat.PNG, 100, it) }
            var card by mutableStateOf(postcard.copy(imagePath = file.path, stampPhotoZoom = 2f))
            var seen = emptyMap<PostcardLayoutStyle, ImageBitmap>()
            show(384, 750, content = { seen = rememberPhotoAlbumThumbnails(card, null) }) { screen ->
                fun waitFor(done: () -> Boolean) {
                    val end = System.nanoTime() + 20_000_000_000L
                    while (!done() && System.nanoTime() < end) { Thread.sleep(20); screen.settle() }
                    assertTrue("견본이 준비돼야 함", done())
                }
                waitFor { seen.size == 4 }
                val before = seen
                repeat(5) { step ->
                    card = card.copy(stampPhotoOffsetX = .1f * (step + 1))
                    Snapshot.sendApplyNotifications()
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
                    assertSame("움직이는 동안 앞의 견본 유지", before, seen)
                }
                waitFor { seen !== before }
                assertFalse(
                    pixels(before.getValue(PostcardLayoutStyle.STAMP).asAndroidBitmap())
                        .contentEquals(pixels(seen.getValue(PostcardLayoutStyle.STAMP).asAndroidBitmap()))
                )
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun paper_isDeterministicCreamAndTilesWithoutSeam() {
        val started = System.nanoTime()
        val paper = PhotoAlbumPaper.create()
        println("ALBUM paper ${paper.width}px ${(System.nanoTime() - started) / 1_000_000}ms bytes=${paper.allocationByteCount}")
        val again = System.nanoTime()
        assertTrue(pixels(paper).contentEquals(pixels(PhotoAlbumPaper.create())))
        println("ALBUM paper again ${(System.nanoTime() - again) / 1_000_000}ms")
        fun green(x: Int, y: Int) = paper.getPixel(x, y) shr 8 and 255
        val last = paper.width - 1
        val seam = (0..last).map { kotlin.math.abs(green(last, it) - green(0, it)) }.average()
        val inside = (0..last).map { kotlin.math.abs(green(300, it) - green(301, it)) }.average()
        println("ALBUM seam=$seam inside=$inside")
        assertTrue("이음매가 안쪽 결보다 튀지 않음", seam <= inside * 1.5 + 1)
        assertTrue("밝은 크림색 유지", (0..last).map { green(it, it) }.average() in 238.0..247.0)
    }

    @Test
    fun pageOutline_joinsTheSelectedIndexForEveryPosition() {
        assertEquals(7, photoAlbumPageCorners(100f, 50f, 80f, 0f, 22f).size)
        assertEquals(8, photoAlbumPageCorners(100f, 50f, 80f, 26f, 48f).size)
        val last = photoAlbumPageCorners(100f, 50f, 80f, 78f, 100f)
        assertTrue(last.contains(Offset(100f, 80f)) && last.contains(Offset(78f, 50f)))
    }
}
