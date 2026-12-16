package com.postcardmemory.ui.detail

import android.app.Application
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.postcardmemory.R
import com.postcardmemory.ui.detail.inkpad.InkLayerCache
import com.postcardmemory.ui.detail.inkpad.InkLook
import com.postcardmemory.ui.detail.inkpad.InkPadArt
import com.postcardmemory.ui.detail.inkpad.InkPadSpec
import com.postcardmemory.ui.detail.inkpad.InkStampArt
import com.postcardmemory.ui.detail.inkpad.MiniStampDragListener
import com.postcardmemory.ui.detail.inkpad.MiniStampInkBenchState
import com.postcardmemory.ui.detail.inkpad.STAMP_BENCH_PAD_POS
import com.postcardmemory.ui.detail.inkpad.STAMP_BENCH_POSITIONS
import com.postcardmemory.ui.detail.inkpad.STAMP_BENCH_TYPES
import com.postcardmemory.ui.detail.inkpad.drawHeldStamp
import com.postcardmemory.ui.detail.inkpad.drawInkpadBench
import com.postcardmemory.ui.detail.inkpad.fitStampBenchStage
import com.postcardmemory.ui.detail.inkpad.inkStampLabelRes
import com.postcardmemory.ui.detail.inkpad.inkStampSpec
import java.io.File
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import org.robolectric.shadows.ShadowDialog

/**
 * 도장 탭에 펼친 작업대: 팝업 없이 도장 8종 모두 몸체를 눌러 고르고, `추가`/`저장` 전에는 아무것도 바뀌지 않는다.
 * 검토용 그림은 build/reports/stamp-bench-day164/에 남긴다. 실제 손맛·진동은 확인하지 못한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class SealPanelIntegrationTest {
    private lateinit var root: View
    private lateinit var activity: ComponentActivity
    private var width = 384
    private var session = SealStampSession()
    private val edited = mutableListOf<Triple<String, SealType, Long>>()
    private val build = File(if (File("src/main").exists()) "build" else "app/build")
    private val out = File(build, "reports/stamp-bench-day164").apply { mkdirs() }

    private fun nodes(view: View): List<SemanticsNode> {
        val found = mutableListOf<SemanticsNode>()
        fun visit(v: View) {
            val getter = v.javaClass.methods.firstOrNull { it.name == "getSemanticsOwner" && it.parameterCount == 0 }
            if (getter != null) {
                fun walk(n: SemanticsNode) { found += n; n.children.forEach(::walk) }
                walk((getter.invoke(v) as SemanticsOwner).unmergedRootSemanticsNode)
            } else if (v is ViewGroup) {
                (0 until v.childCount).forEach { visit(v.getChildAt(it)) }
            }
        }
        visit(view)
        return found
    }

    private fun tick(times: Int = 4) = repeat(times) {
        Snapshot.sendApplyNotifications()
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(844, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, width, 844)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
    }

    private fun label(n: SemanticsNode) =
        n.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }.orEmpty() +
            n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()

    private fun click(name: String, view: View) {
        val n = nodes(view).firstOrNull { label(it) == name } ?: error("없음: $name / ${nodes(view).map(::label).filter(String::isNotEmpty)}")
        // 기존 선택 타일은 이름이 누르는 칸 바로 아래 형제로 붙어 있다
        val own = generateSequence(n) { it.parent }.mapNotNull { it.config.getOrNull(SemanticsActions.OnClick)?.action }.firstOrNull()
        val sibling = {
            val all = nodes(view)
            all.take(all.indexOfFirst { it.id == n.id }).last { it.config.getOrNull(SemanticsActions.OnClick) != null }.config[SemanticsActions.OnClick].action
        }
        assertTrue((own ?: sibling())!!())
        tick()
    }

    private fun names() = nodes(root).map(::label)
    private fun stamp(type: SealType) = "${type.label} ${if (type.isMiniStamp) "미니 도장" else "큰 소인"}"
    private fun selectedStamps() =
        nodes(root).filter { (label(it).endsWith(" 미니 도장") || label(it).endsWith(" 큰 소인")) && it.config.getOrNull(SemanticsProperties.Selected) == true }.map(::label)

    private fun shot(name: String, v: View) {
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun screen(seals: List<PostcardSealItem> = emptyList(), w: Int = 384, body: () -> Unit) {
        width = w
        session = SealStampSession()
        RuntimeEnvironment.setQualifiers("w${w}dp-h844dp-mdpi")
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        try {
            activity = controller.get()
            val linked = File(build, "intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_")
            assertTrue("현재 빌드의 리소스 패키지 필요", linked.isFile)
            AssetManager::class.java.getDeclaredMethod("addAssetPath", String::class.java).invoke(activity.assets, linked.absolutePath)
            activity.setContent {
                var selected by remember { mutableStateOf(seals.firstOrNull()?.id) }
                SealPickerPanel(
                    photoSeals = seals,
                    selectedSealId = selected,
                    onSelectSeal = { selected = if (selected == it) null else it },
                    onHoldSeal = { t, c -> if ((session.phase as? SealStampPhase.Aiming)?.type == t) session.updateInk(c) else session.startAiming(t, c, Offset(50f, 50f)) },
                    onDeleteSeal = {},
                    onEditSeal = { id, t, c -> edited += Triple(id, t, c) },
                    isSelectedSealOutOfBounds = false,
                    onRestoreSealPosition = {},
                    onUndoSeal = {},
                    onRedoSeal = {},
                    canUndoSeal = false,
                    canRedoSeal = false,
                    enabled = true,
                    isStampAiming = session.isAiming,
                    isStamping = session.isStamping,
                    stampDragListener = object : MiniStampDragListener {
                        override fun onStart(finger: Offset, foot: Offset, benchPxPerMm: Float) = Unit
                        override fun onMove(finger: Offset) = Unit
                        override fun onDrop() = Unit
                        override fun onCancel() = Unit
                    },
                    onStampSeal = { session.beginStamp() },
                    onCancelStampAim = { session.cancelAiming() },
                    modifier = Modifier.fillMaxWidth(0.92f)
                )
            }
            root = activity.findViewById(android.R.id.content)
            tick()
            body()
        } finally {
            controller.pause().stop().destroy()
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
        }
    }

    private fun held() = (session.phase as? SealStampPhase.Aiming)?.let { it.type to it.colorArgb }

    @Test
    fun pickingAStampInksItAndHoldsItWithoutDialogOrAddButton() = screen {
        STAMP_BENCH_TYPES.forEach { assertEquals(1, names().count { n -> n == stamp(it) }) }
        assertEquals("선택 줄은 없다", 0, names().count { n -> SealType.entries.any { it.label == n } })
        assertEquals(1, names().count { it == "잉크 색상" })
        assertTrue("처음에는 아무것도 안 들려 있다", selectedStamps().isEmpty())
        click(stamp(SealType.HEART), root)
        assertEquals(listOf(stamp(SealType.HEART)), selectedStamps())
        tick(200)
        assertEquals(SealType.HEART to 0xFF252525L, held())
        assertTrue(names().containsAll(listOf("도장 찍기", "내려놓기", "엽서로 끌어서 찍어봐.")))
        assertFalse(names().contains("추가"))

        click(stamp(SealType.PIGEON_TRACK), root)
        assertFalse("바꿔 들면 앞 도장의 조준은 끝난다", held()?.first == SealType.HEART)
        tick(260)
        assertEquals(SealType.PIGEON_TRACK to 0xFF252525L, held())
        click(stamp(SealType.PIGEON_TRACK), root)
        assertEquals("다시 누르면 내려놓는다", null, held())
        assertTrue(selectedStamps().isEmpty())

        for (type in SealType.entries.filterNot { it.isMiniStamp }) {
            click(stamp(type), root)
            tick(260)
            assertEquals(type to 0xFF252525L, held())
        }
        click("도장 찍기", root)
        assertTrue(session.isStamping)
        session.finish()
        tick()
        assertEquals("한 번 찍으면 내려놓는다", null, held())
        assertTrue("팝업을 열지 않는다", ShadowDialog.getLatestDialog()?.isShowing != true)
    }

    @Test
    fun editingIsADraftUntilSavedAndBackOrReselectCancelsIt() {
        val seal = PostcardSealItem(id = "s1", type = SealType.HEART, colorArgb = 0xFF3A7BC8L)
        screen(listOf(seal)) {
            click("편집", root)
            assertEquals(listOf(stamp(SealType.HEART)), selectedStamps())
            assertFalse("편집 중에는 찍기·삭제를 숨긴다", names().any { it == "도장 찍기" || it == "삭제" })
            click(stamp(SealType.STAR_STAMP), root)
            click("취소", root)
            assertTrue(edited.isEmpty())
            assertTrue(selectedStamps().isEmpty())
            tick(200)
            assertEquals("편집에서 고른 도장은 조준되지 않는다", null, held())

            click("편집", root)
            assertEquals("취소 뒤에는 원래 도장", listOf(stamp(SealType.HEART)), selectedStamps())
            click(stamp(SealType.STAR_STAMP), root)
            activity.onBackPressedDispatcher.onBackPressed()
            tick()
            assertFalse("뒤로가기는 편집만 끝낸다", activity.isFinishing)
            assertTrue(edited.isEmpty())
            assertTrue(names().contains("편집"))

            click("편집", root)
            click(stamp(SealType.STAR_STAMP), root)
            click("저장", root)
            assertEquals("색은 정확히 그대로", listOf(Triple("s1", SealType.STAR_STAMP, 0xFF3A7BC8L)), edited)
            assertTrue(names().contains("편집"))
            assertEquals("편집은 새 도장을 들지 않는다", null, held())
        }
    }

    @Test
    fun realTouchesOnNarrowScreensHitTheRightStamp() {
        for (w in listOf(320, 384)) screen(w = w) {
            val cells = STAMP_BENCH_TYPES.map { t -> t to nodes(root).first { label(it) == stamp(t) } }
            for (a in cells.indices) for (b in a + 1 until cells.size) {
                val o = cells[a].second.boundsInRoot.deflate(1f).intersect(cells[b].second.boundsInRoot.deflate(1f))
                assertTrue("칸이 겹침 ${cells[a].first} ${cells[b].first}", o.width <= 0f || o.height <= 0f)
            }
            cells.forEach { (type, node) ->
                assertTrue("$w: ${node.boundsInRoot}", node.boundsInRoot.width >= 48f && node.boundsInRoot.height >= 48f)
                val c = node.boundsInRoot.center
                val t = SystemClock.uptimeMillis()
                listOf(MotionEvent.ACTION_DOWN to 0L, MotionEvent.ACTION_UP to 40L).forEach { (action, dt) ->
                    MotionEvent.obtain(t, t + dt, action, c.x, c.y, 0).also { root.dispatchTouchEvent(it); it.recycle() }
                    tick(1)
                }
                tick()
                assertEquals("화면 폭 $w", listOf(stamp(type)), selectedStamps())
            }
            shot("panel-$w", root)
        }
    }

    @Test
    fun renderReviewSheets() = screen {
        fun img(id: Int) =
            BitmapFactory.decodeResource(activity.resources, id, BitmapFactory.Options().apply { inScaled = false }).asImageBitmap()
        val stamps = STAMP_BENCH_TYPES.map { InkStampArt(it.inkStampSpec, img(it.inkStampSpec.bodyRes), img(it.inkStampLabelRes)) }
        stamps.forEach {
            assertEquals("이미지 크기와 치수표가 같다", IntSize(it.spec.imageWidth, it.spec.imageHeight), IntSize(it.body.width, it.body.height))
        }
        val padBody = img(R.drawable.inkpad_bench_wide_pad_body)
        val cache = InkLayerCache(img(R.drawable.inkpad_bench_wide_ink_shade), img(R.drawable.inkpad_bench_wide_ink_gloss))
        val patterns = stamps.take(4).map { it.pattern }
        fun sheet(name: String, index: Int, ink: Long, atMs: Float?): Bitmap {
            val stage = fitStampBenchStage(316f * 3f, 3f)
            val state = MiniStampInkBenchState(STAMP_BENCH_TYPES.size)
            if (atMs != null) {
                state.select(index, 0f)
                state.update(MiniStampInkBenchState.TRAVEL_MS.coerceAtMost(atMs))
                state.update(atMs)
            }
            val bmp = ImageBitmap(stage.width.toInt(), stage.height.toInt())
            CanvasDrawScope().draw(Density(3f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(bmp), Size(stage.width, stage.height)) {
                drawInkpadBench(
                    stage, stamps, STAMP_BENCH_POSITIONS, state.activeIndex,
                    state.activeWorld(STAMP_BENCH_POSITIONS, STAMP_BENCH_PAD_POS, atMs ?: 0f) { stamps[it].spec.liftMm }, state.pose(atMs ?: 0f),
                    InkPadArt(InkPadSpec.WIDE, padBody, cache.get(ink, InkLook.CONFIRMED)), Color(ink)
                )
            }
            File(out, "$name.png").outputStream().use { bmp.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
            return bmp.asAndroidBitmap()
        }
        val red = 0xFFB33A32L
        val rest = sheet("0-rest", 0, red, null)
        listOf("1-lift" to 190f, "2-move" to 320f, "3-over" to 480f, "4-contact" to 750f, "5-hold" to 1300f, "6-ready" to 2200f)
            .forEach { (n, t) -> STAMP_BENCH_TYPES.forEachIndexed { i, type -> if (i == 0 || i >= 3) sheet("${type.name}-$n", i, red, t) } }
        listOf("pink" to 0xFFF2B8C3L, "black" to 0xFF252525L, "navy" to 0xFF30415FL, "white" to 0xFFFFFFFFL).forEach { (n, c) -> sheet("c-$n", 0, c, null) }
        // 엽서에 찍는 장면: 찍힌 문양(정사각형 한 변 90dp×배율) 위에 같은 도장을 올려 크기·접촉 위치·그림자를 본다
        val d = 3f
        for ((name, scale, gap) in listOf(Triple("held-0-mark", 0.55f, -1f), Triple("held-1-contact", 0.55f, 0f), Triple("held-2-near", 0.55f, 6f), Triple("held-3-big", 1.5f, 0f))) {
            val side = 90f * scale * d
            val bmp = ImageBitmap(640, 560)
            CanvasDrawScope().draw(Density(d), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(bmp), Size(640f, 560f)) {
                drawRect(Color(0xFFFFFDF8))
                translate(320f, 340f) {
                    drawImage(
                        patterns[2],
                        dstOffset = IntOffset((-side / 2f).toInt(), (-side / 2f).toInt()),
                        dstSize = IntSize(side.toInt(), side.toInt()),
                        colorFilter = ColorFilter.tint(Color(red))
                    )
                    if (gap >= 0f) drawHeldStamp(stamps[2], Color(red), heldStampPxPerMm(stamps[2].spec, side, d), gap)
                }
            }
            File(out, "$name.png").outputStream().use { bmp.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        // 눌린 동안 미니 문양 넷은 모두 도장 몸체에 완전히 가려진다(문양을 그리든 안 그리든 화면이 같다)
        for (scale in listOf(0.55f, 1.5f)) for (i in patterns.indices) {
            fun contact(withMark: Boolean): Bitmap {
                val side = 90f * scale * d
                val bmp = ImageBitmap(900, 900)
                CanvasDrawScope().draw(Density(d), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(bmp), Size(900f, 900f)) {
                    drawRect(Color.White)
                    translate(450f, 500f) {
                        if (withMark) {
                            drawImage(
                                patterns[i],
                                dstOffset = IntOffset((-side / 2f).toInt(), (-side / 2f).toInt()),
                                dstSize = IntSize(side.toInt(), side.toInt()),
                                colorFilter = ColorFilter.tint(Color(red))
                            )
                        }
                        drawHeldStamp(stamps[i], Color(red), heldStampPxPerMm(stamps[i].spec, side, d), 0f)
                    }
                }
                return bmp.asAndroidBitmap()
            }
            val with = contact(true)
            val without = contact(false)
            var exposed = 0
            for (y in 0 until 900) for (x in 0 until 900) if (with.getPixel(x, y) != without.getPixel(x, y)) exposed++
            assertTrue("${STAMP_BENCH_TYPES[i]} 배율 $scale: 삐져나온 픽셀 $exposed", exposed <= 4)
        }
        assertTrue("인주색은 그림일 뿐 원본 값은 그대로", sheet("c-red", 0, red, null).sameAs(rest))
    }
}
