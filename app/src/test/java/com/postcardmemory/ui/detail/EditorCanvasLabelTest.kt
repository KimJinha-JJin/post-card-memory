package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.readStructureTestSource
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

/** crop/자원 바이트/모션 연결 검증. 실제 Compose/TalkBack/실기기 미감은 별도 QA다. */
class EditorCanvasLabelTest {
    private fun file(path: String) = listOf(File(path), File("../$path"), File("app/$path"))
        .firstOrNull { it.exists() } ?: error("파일 없음: $path")

    @Test fun region_preservesAspectAndStaysInsideSourceAtPhoneAndWideSizes() {
        for ((w, h) in listOf(360f/7-1 to 44.3f, 390f/7-1 to 44.3f, 412f/7-1 to 58.6f, 280f to 110f)) {
            for(i in 0..6) {
                val r = editorCanvasRegion(w,h,i)
                assertTrue(r.offset.x >= 0 && r.offset.y >= 0)
                assertTrue(r.offset.x+r.size.width <= 768 && r.offset.y+r.size.height <= 768)
                assertTrue("동일배율의 픽셀 반올림만 허용", abs(r.size.width/w-r.size.height/h) < .04f)
            }
        }
    }
    @Test fun region_isStablePerTabWithoutSelectionOrAnimationInput() {
        val before=(0..6).map { editorCanvasRegion(54f,44f,it) }
        assertEquals(7,before.distinct().size)
        listOf(0,6,3,1,6,0).forEach { selected ->
            (0..6).forEach { editorCanvasDropDp(it==selected) }
            assertEquals(before,(0..6).map { editorCanvasRegion(54f,44f,it) })
        }
    }
    @Test fun selectedDrop_returnsToZeroWithoutOwningAnotherSelectionState() {
        assertEquals(4f,editorCanvasDropDp(true),0f)
        assertEquals(0f,editorCanvasDropDp(false),0f)
        assertEquals(160,EDITOR_CANVAS_MOTION_MS)
    }
    @Test fun resources_areExactApprovedBAndTransparentFold_notResearchOriginals() {
        // 확정 B 후처리 자원의 SHA-256(연구 폴더 material-assets.json 기록과 동일).
        // 연구 폴더는 미추적일 수 있어 CI에서 읽지 않고, 있으면 바이트까지 대조한다.
        val research="docs/ai/mockups/day153-toolbar-top-study/assets/material154"
        val app="src/main/res/drawable-nodpi"
        val approved=listOf(
            Triple("canvas-b.png","editor_canvas_surface.png","9dcc141e07b7dfa38a9891ba4805443b89d017aa4ba0d9358df9faaf5e7f42bd"),
            Triple("fold-light.png","editor_canvas_fold_light.png","26165999915516e28d6aa9a5d3708f7f20fe2b31e9074968dc062065bd142301"))
        approved.forEach { (a,b,sha) ->
            val bytes=file("$app/$b").readBytes()
            val actual=java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            assertEquals(b,sha,actual)
            listOf(File("$research/$a"),File("../$research/$a")).firstOrNull { it.exists() }?.let { assertArrayEquals(it.readBytes(),bytes) }
        }
        // 1254² 생성 원본은 앱에 들어가지 않는다.
        assertFalse(File("src/main/res/drawable-nodpi/canvas_b.png").exists() || File("app/src/main/res/drawable-nodpi/canvas_b.png").exists())
        val surface=ImageIO.read(file("$app/editor_canvas_surface.png"))
        val fold=ImageIO.read(file("$app/editor_canvas_fold_light.png"))
        assertEquals(768,surface.width);assertEquals(768,surface.height)
        assertEquals(64,fold.width);assertEquals(192,fold.height)
        assertTrue(fold.colorModel.hasAlpha())
    }
    private val art by lazy { readStructureTestSource(listOf("src/main/java/com/postcardmemory/ui/detail/EditorCanvasLabel.kt","app/src/main/java/com/postcardmemory/ui/detail/EditorCanvasLabel.kt")) }
    private val bar by lazy { readStructureTestSource(listOf("src/main/java/com/postcardmemory/ui/detail/EditorBottomTabBar.kt","app/src/main/java/com/postcardmemory/ui/detail/EditorBottomTabBar.kt")) }
    @Test fun surfaceAndFold_areSeparateCachedLayersWithNoBorderOrRepeat() {
        assertTrue(art.contains("drawWithCache"))
        assertTrue(art.contains("drawImage(fold, dstSize = dest"))
        assertTrue(art.contains(".93f"))
        assertFalse(art.contains("TileMode.Repeated") || art.contains("Stroke("))
        assertEquals(2,Regex("ImageBitmap.imageResource").findAll(bar).count())
    }
    @Test fun motion_keepsHitBoxFixedAndObservesSystemSettingWithCleanup() {
        assertTrue(bar.indexOf(".selectable(selected") < bar.indexOf(".graphicsLayer { translationY"))
        assertTrue(bar.contains("if (reducedMotion) snap() else tween"))
        assertTrue(bar.contains("if (reducedMotion) editorCanvasDropDp(pageSelected) else drop"))
        listOf("registerContentObserver", "unregisterContentObserver", "Lifecycle.Event.ON_RESUME", "lifecycle.removeObserver").forEach { assertTrue(it,art.contains(it)) }
    }
}
