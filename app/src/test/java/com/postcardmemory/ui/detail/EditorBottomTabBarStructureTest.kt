package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.readEditorScreenSource
import com.postcardmemory.testsupport.readStructureTestSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 154일차: 상단 D2 표현으로 전환. 순수 UI·단일 Pager 연결과 하단 도구 분리를 보호한다. */
class EditorBottomTabBarStructureTest {
    private val componentText by lazy { readStructureTestSource(listOf(
        "src/main/java/com/postcardmemory/ui/detail/EditorBottomTabBar.kt",
        "app/src/main/java/com/postcardmemory/ui/detail/EditorBottomTabBar.kt")) }
    private val detailScreenText by lazy { readEditorScreenSource() }

    @Test
    fun componentFile_declaresOneTopBarWithPlainStateAndCallback() {
        assertEquals(1, Regex("""(?m)^internal fun EditorTopTabBar\(""").findAll(componentText).count())
        listOf("selectedPage: Int", "labels: List<String>", "enabled: Boolean",
            "onTabSelected: (Int) -> Unit").forEach { assertTrue(it, componentText.contains(it)) }
        assertFalse(componentText.contains("icons: List<Int>"))
    }

    @Test
    fun customizationTabs_keepSevenLabelsAndUseTextInsideCloth() {
        assertTrue(detailScreenText.contains("""listOf("사진", "배경", "글귀", "스티커", "테이프", "도장", "낙서")"""))
        assertTrue(componentText.contains("text = pageLabel"))
        assertTrue(componentText.contains(".editorCanvasLabel(surface, foldLight, pageIndex, pageSelected)"))
        assertTrue(componentText.contains("R.drawable.editor_canvas_surface"))
        assertTrue(componentText.contains("R.drawable.editor_canvas_fold_light"))
        assertFalse(componentText.contains("ImageVector") || componentText.contains("Icon("))
        assertFalse(componentText.contains("BitmapFactory"))
    }

    @Test
    fun componentFile_isPureUiAndExposesTabSemanticsWithoutDuplicateText() {
        assertFalse(componentText.contains("ViewModel") || componentText.contains("viewModel") || componentText.contains("Repository"))
        assertTrue(componentText.contains(".selectableGroup()"))
        assertTrue(componentText.contains(".selectable(selected = pageSelected, enabled = enabled, role = Role.Tab)"))
        assertTrue(componentText.contains("contentDescription = \"\$pageLabel 편집\""))
        assertTrue(componentText.contains(".clearAndSetSemantics { }"))
        assertFalse(componentText.contains("fontScale.coerce") || componentText.contains("minOf(fontScale"))
    }

    @Test
    fun detailScreen_hasOneTopCallWithExistingPagerAndEnabledCallback() {
        val start = detailScreenText.indexOf("EditorTopTabBar(")
        assertTrue(start > 0)
        assertEquals(1, Regex("""(?m)^\s*EditorTopTabBar\(""").findAll(detailScreenText).count())
        val end = detailScreenText.indexOf("LaunchedEffect(bookmarkViewModel)", start)
        assertTrue(end > start)
        val block = detailScreenText.substring(start, end)
        listOf("selectedPage = customizationPagerState.currentPage", "labels = customizationPageLabels",
            "enabled = controlsEnabled", "customizationPagerState.animateScrollToPage(pageIndex)").forEach {
            assertTrue(it, block.contains(it))
        }
        assertFalse(detailScreenText.contains("EditorBottomTabBar("))
        assertTrue(start > detailScreenText.indexOf("HorizontalDivider(color = SurfaceGray"))
        val dock = detailScreenText.indexOf("EditorBottomDock(", start)
        assertTrue("상단 기능줄 뒤에 하단 작업대를 그린다", start < dock)
        assertTrue(detailScreenText.substring(detailScreenText.indexOf("fun BoxScope.EditorBottomDock(")).contains(".align(Alignment.BottomCenter)"))
    }

    @Test
    fun layout_usesMeasuredChromeAndKeepsPostcardSizeAndSystemInsets() {
        assertTrue(detailScreenText.contains("editorTopHeightPx = it.size.height"))
        assertTrue(detailScreenText.contains("onHeightChanged(it.size.height)") && detailScreenText.contains("onHeightChanged = { editorDockHeightPx = it }"))
        // 156일차: 기능바 아래 간격 7→4dp(선택 라벨 하강 4dp + 그림자 약 2.1dp를 피하는 최소값).
        assertTrue(detailScreenText.contains("editorTopHeightPx.toDp() } + 4.dp"))
        assertFalse(detailScreenText.contains("editorTopHeightPx.toDp() } + 7.dp"))
        assertTrue(detailScreenText.contains(".padding(top = with(LocalDensity.current) { topHeightPx.toDp() })") && detailScreenText.contains("topHeightPx = editorTopHeightPx"))
        assertTrue(detailScreenText.contains("val postcardPreviewWidthFraction = 0.8f"))
        assertTrue(detailScreenText.contains("horizontal = 20.dp"))
        assertTrue(detailScreenText.contains(".navigationBarsPadding()"))
        assertFalse(detailScreenText.contains("Modifier.height(64.dp)"))
        assertFalse(detailScreenText.contains("152.dp") || detailScreenText.contains("96.dp"))
    }
}
