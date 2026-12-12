package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.readStructureTestSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 56일차 배경 UI 2차 정돈: 배경 패턴 선택 타일을 감싸던 둥근 Box
 * (DecorationPresetTile — 배경색+패턴 조합 미리보기 카드)를 없애고, 스티커
 * 목록과 같은 평면 버전(EditorFlatPresetTile)으로 옮겼다. 같은 차수에서
 * "직접 고르기"의 인라인 펼침(AnimatedVisibility + 색상 탭 하단 삽입)도
 * 제거하고 별도 Dialog로 옮겼다([[StickerItemFlatBoxRemovalStructureTest]]
 * 참고 — 그 시점엔 배경 패턴이 계속 DecorationPresetTile을 쓴다고
 * 전제했었다). `src/test` JVM 환경에는 Robolectric이 없어 Composable을
 * 직접 렌더링할 수 없으므로 소스 텍스트 기준으로 다음을 고정한다.
 */
class BackgroundPatternFlatBoxRemovalStructureTest {

    private val backgroundPickerText: String by lazy {
        readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/components/PostcardBackgroundPicker.kt",
                "app/src/main/java/com/postcardmemory/ui/components/PostcardBackgroundPicker.kt"
            )
        )
    }

    private val detailScreenText: String by lazy {
        readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt"
            )
        )
    }

    private val panelText: String by lazy {
        readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/BackgroundWorkspacePanel.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/BackgroundWorkspacePanel.kt"
            )
        )
    }

    // 156일차 배경 리뉴얼: 기호·이름 타일(EditorFlatPresetTile)은 실제 무늬 견본 띠로 바뀌었다.
    // 둥근 상자(DecorationPresetTile)로 되돌아가지 않는다는 56일차 보호는 유지한다.
    @Test
    fun backgroundPatternSamples_doNotUseRoundedPresetTiles() {
        assertFalse(
            "배경 무늬 선택이 둥근 DecorationPresetTile로 되돌아가면 안 됨",
            backgroundPickerText.contains("DecorationPresetTile(") || panelText.contains("DecorationPresetTile(")
        )
        assertTrue(
            "무늬 견본은 실제 엽서 무늬 렌더러로 그려야 함",
            panelText.contains("PostcardRenderSpec.drawBackgroundPattern(")
        )
    }

    @Test
    fun backgroundPatternSamples_showAllNinePatternsWithAccessibleName() {
        assertTrue(
            "패턴 9종(없음 포함) enum이 그대로 있어야 함",
            Regex("""NONE\([^)]*\),\s*DOTS\([^)]*\),\s*CHECKER\([^)]*\)""")
                .containsMatchIn(backgroundPickerText)
        )
        val stripStart = panelText.indexOf("private fun BackgroundPatternSampleStrip(")
        assertTrue("무늬 견본 띠를 찾지 못함", stripStart >= 0)
        val body = panelText.substring(stripStart)
        assertTrue("9종 전체를 순회해야 함", body.contains("PostcardBackgroundPattern.entries"))
        assertTrue(
            "글자 대신 접근성 이름(label)을 붙여야 함",
            body.contains("contentDescription = pattern.label")
        )
        assertFalse("견본에 기호 글자를 다시 그리면 안 됨", body.contains("pattern.symbol"))
    }

    @Test
    fun backgroundPage_noLongerInlinesCustomColorPickerOrSubTabs() {
        val pageStart = detailScreenText.indexOf("BackgroundWorkspacePanel(")
        assertTrue("배경 작업 영역 호출부를 찾지 못함", pageStart >= 0)
        val pageEnd = detailScreenText.indexOf("modifier = Modifier.fillMaxWidth()", pageStart)
        val pageText = detailScreenText.substring(pageStart, pageEnd)
        assertFalse(
            "배경 탭 본문에서 PostcardCustomColorPicker를 직접 펼치면 안 됨(Dialog로 이동)",
            pageText.contains("PostcardCustomColorPicker(") || panelText.contains("PostcardCustomColorPicker(")
        )
        assertFalse(
            "색상/패턴 세부 탭과 그 하단 도크는 없어야 함",
            detailScreenText.contains("backgroundSubTabIndex") ||
                detailScreenText.contains("listOf(\"색상\", \"패턴\")")
        )
    }

    // 160일차: 배경 "직접 고르기" HSV 창은 색 견본집(팬덱)으로 바뀌었다. 패널 안에 색 선택기를 펼치지 않고
    // (견본집은 화면 위 별도 층에 펼쳐진다) 예전 HSV 창도 남지 않는다는 56일차 보호 의도를 새 구조로 유지한다.
    @Test
    fun backgroundColor_usesFanDeckOverlayInsteadOfInlinePicker() {
        assertTrue(
            "배경 패널은 공통 색 견본집(ColorFanDeckButton)으로 색을 골라야 함",
            panelText.contains("ColorFanDeckButton(")
        )
        assertFalse(
            "예전 배경 HSV 창 게이트가 남아 있으면 안 됨",
            detailScreenText.contains("showCustomColorDialog")
        )
        assertFalse(
            "배경 패널에 연속 색 바를 다시 펼치면 안 됨",
            Regex("""(?<!fun )BackgroundColorGradientBar\(""").containsMatchIn(
                panelText.substring(0, panelText.indexOf("internal fun BackgroundColorGradientBar("))
            )
        )
    }
}
