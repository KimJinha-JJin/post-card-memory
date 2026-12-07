package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.readStructureTestSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 편집 탭의 subcategory 선택은 스크롤 콘텐츠 안 pill형 EditorSegmentedTabRow가
 * 아니라, 스크롤 밖 고정 영역의 평평한 EditorSubcategoryNavBar
 * (EditorBottomTabBar.kt)가 맡는다. 사진(레이아웃/사진 편집), 배경(색상/패턴),
 * 스티커(사진/텍스트/라벨), 마스킹테이프(기본 디자인/커스텀/사진) 선택이 같은
 * 역할이라 같은 컴포저블을 재사용한다 — 네 호출부 모두 각자의 페이지 조건
 * 안에서만 렌더돼야 한다. 낙서 도구 선택은 152일차부터 같은 고정 자리에 낙서
 * 전용 문구류 작업대(DoodleStationeryTray)가 맡는다.
 * `src/test` JVM 환경에는 Robolectric이 없어 Composable을 직접 렌더링할 수
 * 없으므로([[StickerEditModeToolbarStructureTest]] 참고) 소스 텍스트 기준으로
 * 다음을 고정한다.
 */
class EditorSubcategoryNavBarStructureTest {

    private val detailScreenText: String by lazy {
        readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt"
            )
        )
    }

    private val bottomTabBarText: String by lazy {
        readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/EditorBottomTabBar.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/EditorBottomTabBar.kt"
            )
        )
    }

    @Test
    fun detailScreen_noLongerUsesInlineSegmentedTabRowForSubcategorySelection() {
        assertFalse(
            "subcategory 선택은 더 이상 스크롤 콘텐츠 안 EditorSegmentedTabRow를 쓰면 안 됨",
            detailScreenText.contains("EditorSegmentedTabRow")
        )
    }

    @Test
    fun detailScreen_callsEditorSubcategoryNavBarForFourTabs_andDoodleUsesStationeryTray() {
        assertEquals(
            "EditorSubcategoryNavBar 호출은 DetailScreen.kt에 정확히 3곳(사진, 배경, 스티커)이어야 함 — 마스킹테이프는 155일차부터 TapeWorkspaceDock",
            3,
            Regex("""EditorSubcategoryNavBar\(""")
                .findAll(detailScreenText)
                .count()
        )

        val photoCallIndex = detailScreenText.indexOf("EditorSubcategoryNavBar(")
        val beforePhoto = detailScreenText.substring(0, photoCallIndex)
        assertTrue(
            "첫 번째 EditorSubcategoryNavBar 호출은 PHOTO_TAB_PAGE_INDEX 조건 안에 있어야 함",
            beforePhoto.trimEnd().endsWith(
                "if (customizationPagerState.currentPage == PHOTO_TAB_PAGE_INDEX) {"
            )
        )

        val backgroundCallIndex =
            detailScreenText.indexOf("EditorSubcategoryNavBar(", photoCallIndex + 1)
        assertTrue(
            "두 번째 EditorSubcategoryNavBar 호출을 찾지 못함",
            backgroundCallIndex > photoCallIndex
        )
        val beforeBackground = detailScreenText.substring(0, backgroundCallIndex)
        assertTrue(
            "두 번째 EditorSubcategoryNavBar 호출은 BACKGROUND_TAB_PAGE_INDEX 조건 안에 있어야 함",
            beforeBackground.trimEnd().endsWith(
                "} else if (customizationPagerState.currentPage == BACKGROUND_TAB_PAGE_INDEX) {"
            )
        )

        val stickerCallIndex =
            detailScreenText.indexOf("EditorSubcategoryNavBar(", backgroundCallIndex + 1)
        assertTrue(
            "세 번째 EditorSubcategoryNavBar 호출을 찾지 못함",
            stickerCallIndex > backgroundCallIndex
        )
        val beforeSticker = detailScreenText.substring(0, stickerCallIndex)
        assertTrue(
            "세 번째 EditorSubcategoryNavBar 호출은 STICKER_TAB_PAGE_INDEX 조건 안에 있어야 함",
            beforeSticker.trimEnd().endsWith(
                "} else if (customizationPagerState.currentPage == STICKER_TAB_PAGE_INDEX) {"
            )
        )

        val maskingTapeCallIndex =
            detailScreenText.indexOf("TapeWorkspaceDock(", stickerCallIndex + 1)
        assertTrue(
            "스티커 다음 TapeWorkspaceDock 호출을 찾지 못함",
            maskingTapeCallIndex > stickerCallIndex
        )
        val beforeMaskingTape = detailScreenText.substring(0, maskingTapeCallIndex)
        assertTrue(
            "네 번째 EditorSubcategoryNavBar 호출은 MASKING_TAPE_TAB_PAGE_INDEX 조건 안에 있어야 함",
            beforeMaskingTape.trimEnd().endsWith(
                "} else if (customizationPagerState.currentPage == MASKING_TAPE_TAB_PAGE_INDEX) {"
            )
        )

        assertEquals(
            "낙서 전용 작업대 호출은 정확히 1곳이어야 함",
            1,
            Regex("""DoodleStationeryTray\(""").findAll(detailScreenText).count()
        )
        val doodleCallIndex =
            detailScreenText.indexOf("DoodleStationeryTray(", maskingTapeCallIndex + 1)
        assertTrue(
            "낙서 작업대 호출은 마스킹테이프 선택줄 뒤에 있어야 함",
            doodleCallIndex > maskingTapeCallIndex
        )
        val beforeDoodle = detailScreenText.substring(0, doodleCallIndex)
        assertTrue(
            "낙서 작업대 호출은 DOODLE_TAB_PAGE_INDEX 조건 안에 있어야 함",
            beforeDoodle.trimEnd().endsWith(
                "} else if (customizationPagerState.currentPage == DOODLE_TAB_PAGE_INDEX) {"
            )
        )

        val topCallIndex = detailScreenText.indexOf("EditorTopTabBar(")
        val dockIndex = detailScreenText.indexOf("var editorDockOffsetInRoot")
        assertTrue(
            "상단 기능바와 하단 도구는 분리되고 작업대는 하단 도크에 남아야 함",
            topCallIndex in 0 until dockIndex && dockIndex < photoCallIndex && maskingTapeCallIndex < doodleCallIndex
        )
        assertFalse("하단 도크에 메인 기능바를 중복 표시하지 않음", detailScreenText.substring(dockIndex).contains("EditorTopTabBar("))
    }

    private val paperLabelText: String by lazy {
        readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/PaperLabelSubcategoryNav.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/PaperLabelSubcategoryNav.kt"
            )
        )
    }

    @Test
    fun editorSubcategoryNavBar_drawsPaperLabelsWithoutSolidFillOrRoundedShape() {
        val declarationStart =
            bottomTabBarText.indexOf("internal fun EditorSubcategoryNavBar(")
        assertTrue(
            "EditorSubcategoryNavBar 선언을 찾지 못함",
            declarationStart >= 0
        )
        val body = bottomTabBarText.substring(declarationStart)

        assertTrue(
            "다섯 탭 공통 선택줄은 종이 라벨 표현(PaperLabelSubcategoryNavRow)으로 그려야 함",
            body.contains("PaperLabelSubcategoryNavRow(")
        )
        assertFalse(
            "101일차: 선택된 칸을 SunsetGold 단색으로 채우던 표현은 종이 라벨로 대체됨",
            body.contains("if (selected) SunsetGold else PaperTray")
        )
        assertFalse(
            "항목별 RoundedCornerShape(둥근 선택 Box)는 쓰지 않음",
            body.contains("RoundedCornerShape") || paperLabelText.contains("RoundedCornerShape")
        )
        assertFalse(
            "종이 라벨 칸에 단색 background 채움을 두지 않음",
            paperLabelText.contains(".background(")
        )
    }

    @Test
    fun editorSubcategoryNavBar_keepsMinimumTouchTarget() {
        assertTrue(
            "각 항목은 최소 44dp 터치 영역을 유지해야 함",
            paperLabelText.contains("heightIn(min = 44.dp)")
        )
    }
}
