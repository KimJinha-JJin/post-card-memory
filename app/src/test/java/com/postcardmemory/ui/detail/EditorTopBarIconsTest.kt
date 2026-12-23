package com.postcardmemory.ui.detail

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.unit.dp
import com.postcardmemory.testsupport.readStructureTestSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 170일차: 승인된 목업의 선 굵기·크기·무게와 상단바 연결을 지킨다. 실제 화면 미감은 보호하지 않는다. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class EditorTopBarIconsTest {
    private class Ink(val left: Float, val top: Float, val right: Float, val bottom: Float, val area: Float)

    private fun singlePath(icon: ImageVector) = icon.root.single() as VectorPath

    private fun ink(icon: ImageVector): Ink {
        val scale = 20
        val side = 24 * scale
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val vector = singlePath(icon)
        Canvas(bitmap.asImageBitmap()).apply {
            scale(scale.toFloat(), scale.toFloat())
            drawPath(vector.pathData.toPath(), Paint().apply {
                style = PaintingStyle.Stroke
                strokeWidth = vector.strokeLineWidth
                strokeCap = vector.strokeLineCap
                strokeJoin = vector.strokeLineJoin
                strokeMiterLimit = vector.strokeLineMiter
            })
        }
        val pixels = IntArray(side * side).also { bitmap.getPixels(it, 0, side, 0, 0, side, side) }
        val filled = pixels.indices.filter { pixels[it] ushr 24 > 127 }
        fun dp(px: Int) = px.toFloat() / scale
        return Ink(
            left = dp(filled.minOf { it % side }), top = dp(filled.minOf { it / side }),
            right = dp(filled.maxOf { it % side } + 1), bottom = dp(filled.maxOf { it / side } + 1),
            area = filled.size.toFloat() / (scale * scale)
        )
    }

    @Test
    fun iconsKeepApprovedLineStyle() {
        listOf(
            EditorTopBarIcons.Flip, EditorTopBarIcons.Save, EditorTopBarIcons.Share, EditorTopBarIcons.Export,
            EditorTopBarIcons.Bookmark, EditorTopBarIcons.FutureMail, EditorTopBarIcons.Delete
        ).forEach {
            assertEquals(it.name, 24.dp, it.defaultWidth)
            assertEquals(it.name, 24.dp, it.defaultHeight)
            assertEquals(it.name, 24f, it.viewportWidth)
            assertEquals("${it.name} 선 굵기", 2f, singlePath(it).strokeLineWidth)
            assertEquals("${it.name} 채움 없음", null, singlePath(it).fill)
        }
    }

    @Test
    fun iconsKeepApprovedSizeCenterAndWeight() {
        // 승인 목업에서 잰 값: 가로, 세로, 칠해진 면적(dp²).
        mapOf(
            EditorTopBarIcons.Flip to Triple(18f, 19f, 147f),
            EditorTopBarIcons.Save to Triple(18f, 18f, 169f),
            EditorTopBarIcons.Share to Triple(18.5f, 20.5f, 115f),
            EditorTopBarIcons.Export to Triple(18f, 18f, 99f),
            EditorTopBarIcons.Bookmark to Triple(14f, 18.1f, 114f),
            EditorTopBarIcons.FutureMail to Triple(18f, 14f, 147f),
            EditorTopBarIcons.Delete to Triple(16f, 18f, 144f)
        ).forEach { (icon, expected) ->
            val ink = ink(icon)
            assertEquals("${icon.name} 가로", expected.first, ink.right - ink.left, 0.15f)
            assertEquals("${icon.name} 세로", expected.second, ink.bottom - ink.top, 0.15f)
            assertEquals("${icon.name} 면적", expected.third, ink.area, 2f)
            assertEquals("${icon.name} 가로 중심", 12f, (ink.left + ink.right) / 2, 0.1f)
            assertEquals("${icon.name} 세로 중심", 12f, (ink.top + ink.bottom) / 2, 0.1f)
        }
    }

    @Test
    fun topBarKeepsButtonOrderLabelsAndTints() {
        val source = readStructureTestSource(listOf(
            "src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt",
            "app/src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt"))
        val start = source.indexOf("paneTitle = \"엽서 꾸미기\"")
        val bar = source.substring(start, source.indexOf("DropdownMenu(", start))
        val expected = listOf(
            Triple("Icons.AutoMirrored.Filled.ArrowBack", "\"뒤로\"", "BrutalBlack"),
            Triple("EditorTopBarIcons.Flip", "\"뒷면으로 뒤집기\"", "BrutalBlack"),
            Triple("EditorTopBarIcons.Save", "\"꾸미기 완료 저장\"", "SunsetGold"),
            Triple("EditorTopBarIcons.Share", "\"공유\"", "BrutalBlack"),
            Triple("EditorTopBarIcons.Export", "\"파일 내보내기\"", "BrutalBlack"),
            Triple("Icons.Default.MoreVert", "\"더보기\"", "BrutalBlack")
        )
        val positions = expected.map { bar.indexOf(it.first) }
        assertTrue("아이콘 6개가 모두 있어야 한다", positions.all { it >= 0 })
        assertEquals("버튼 순서", positions.sorted(), positions)
        expected.forEachIndexed { i, (_, label, tint) ->
            val block = bar.substring(positions[i], positions.getOrElse(i + 1) { bar.length })
            assertTrue("$label 설명", block.contains(label))
            assertTrue("$label 색", block.contains("tint = $tint"))
        }
        assertTrue(bar.contains("\"앞면으로 뒤집기\""))
        assertEquals("버튼 6개", 6, Regex("""\bIconButton\(""").findAll(bar).count())
        assertFalse("기본 48dp 터치 칸을 줄이지 않는다", bar.contains("Modifier.size(24.dp)"))
    }

    @Test
    fun moreMenuKeepsItemOrderLabelsAndTints() {
        val source = readStructureTestSource(listOf(
            "src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt",
            "app/src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt"))
        val start = source.indexOf("DropdownMenu(", source.indexOf("paneTitle = \"엽서 꾸미기\""))
        val menu = source.substring(start, source.indexOf("HorizontalDivider(", start))
        val items = menu.split("DropdownMenuItem(").drop(1)
        assertEquals("메뉴 3개", 3, items.size)
        listOf(
            Triple("EditorTopBarIcons.Bookmark", "\"기억 책갈피 만들기\"", "BrutalBlack"),
            Triple("EditorTopBarIcons.FutureMail", "\"미래 우체통\"", "BrutalBlack"),
            Triple("EditorTopBarIcons.Delete", "\"삭제\"", "GalleryDangerRed")
        ).forEachIndexed { i, (icon, label, tint) ->
            assertTrue("$label 그림", items[i].contains(icon))
            assertTrue("$label 문구", items[i].contains(label))
            assertTrue("$label 색", items[i].contains("tint = $tint"))
        }
    }
}
