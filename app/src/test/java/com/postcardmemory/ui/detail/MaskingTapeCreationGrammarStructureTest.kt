package com.postcardmemory.ui.detail

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 54일차: 마스킹테이프의 세 생성 방식(기본 디자인/커스텀/사진)이 모두 같은
 * 자리의 `+ 추가` 하나로 시작하고, 실제 테이프는 각 생성창에서 `저장`을
 * 눌렀을 때만 만들어지는 구조를 고정한다.
 *
 * `src/test` JVM 환경에는 Robolectric이 없어 Composable을 직접 렌더링할 수
 * 없으므로([[EditorSubcategoryNavBarStructureTest]] 참고) 소스 텍스트 기준으로
 * 검사한다.
 */
class MaskingTapeCreationGrammarStructureTest {

    private val panelText: String by lazy {
        val candidates = listOf(
            "src/main/java/com/postcardmemory/ui/detail/MaskingTapeDetailScreen.kt",
            "app/src/main/java/com/postcardmemory/ui/detail/MaskingTapeDetailScreen.kt"
        )
        val file = candidates
            .map { File(it) }
            .firstOrNull { it.exists() }
            ?: error(
                "소스 파일을 찾을 수 없음(cwd=${File(".").absolutePath}). " +
                    "candidates=$candidates"
            )
        file.readText()
    }

    @Test fun unifiedEntryAndTwoBoxesReplaceCreationTabs() {
        assertFalse(panelText.contains("when (creationTabIndex)"))
        assertTrue(panelText.contains("InteractiveTapeBox(0,"))
        assertTrue(panelText.contains("InteractiveTapeBox(1,"))
        assertTrue(panelText.contains("직접 디자인"))
        assertTrue(panelText.contains("사진으로 제작"))
    }
    @Test fun presetSelectionDoesNotUsePlacedThumbnailRow() {
        val body=panelText.substringBefore("private fun MaskingTapePresetCreateDialog(")
        assertFalse(body.contains("DecorationPresetTile("))
        assertTrue(body.contains("presetMaskingTapeStyles.map"))
        assertTrue(body.contains("use(MaskingTapeItem(style=presetMaskingTapeStyles[i]))"))
    }
    @Test fun emptyBoxIsStillRenderedWithoutInventedAddTile() {
        assertTrue(panelText.contains("InteractiveTapeBox(1,mineDesigns"))
        assertFalse(panelText.contains("EditorEmptyHint("))
        assertFalse(panelText.substringBefore("private fun MaskingTapePresetCreateDialog(").contains("EditorFlatPresetTile("))
    }
    @Test fun customEditorStillHasAllPatternsAndBothColorTargets() {
        assertTrue(panelText.contains("private fun MaskingTapeCustomCreateDialog("))
        assertTrue(panelText.contains("MaskingTapePatternKind.entries"))
        assertTrue(panelText.contains("MaskingTapeCustomColorTarget.BASE"))
        assertTrue(panelText.contains("MaskingTapeCustomColorTarget.PATTERN"))
        assertTrue(panelText.contains("PostcardCustomColorPicker("))
        // 159일차: 두 색 바를 함께 보여 주고, 직접 고르기는 취소할 수 있는 별도 창이다.
        val custom=panelText.substringAfter("private fun MaskingTapeCustomCreateDialog(").substringBefore("private fun MaskingTapeColorSection(")
        assertEquals(2,Regex("""MaskingTapeColorSection\(""").findAll(custom).count())
        assertFalse(custom.contains("PostcardCustomColorPicker("))
        assertTrue("미리보기는 스크롤 밖",custom.indexOf("MaskingTapeContent(")<custom.indexOf("verticalScroll("))
        assertTrue(custom.contains("\"다음\""))
    }
    @Test fun completedDraftIsExplicitlyUsedOrStashedAndInitialCancelAbandonsAim() {
        assertTrue(panelText.contains("dialog=\"done\""))
        assertTrue(panelText.contains("이번에만 쓰기"))
        assertTrue(panelText.contains("상자에 담기"))
        assertTrue(panelText.contains("useTapeWithIndependentPhoto("))
        assertTrue(panelText.contains("if(initial)onCancelPlaceAim()"))
        assertTrue(panelText.contains("MaskingTapeStashStorage.stash("))
    }
    @Test fun selectedTapeActionsStayFlatTextActions() {
        listOf("편집","복제","삭제").forEach {assertTrue(panelText.contains("EditorTextAction(\""+it+"\""))}
    }

    /** 156일차 A3+나: 안내문이 실행취소 줄 왼쪽에 들어가고, 상자 위·사이 간격만 6dp가 된다. */
    @Test fun hintSharesUndoRow_andBoxGapsAreSix() {
        val row = panelText.substringAfter("Column(modifier.then(selectModifier)) {").substringBefore("if(error!=null)")
        assertTrue("안내문과 실행취소가 같은 Row", row.contains("Row(") && row.contains("EditorQuietHint(") && row.contains("EditorUndoRedoButtons("))
        assertTrue("안내문이 남은 폭을 차지", row.contains("modifier = Modifier.weight(1f)"))
        assertTrue("세 안내문 모두 같은 자리", listOf("좌우로 고르고, 아래로 당겨 써봐", "옮겨서 순서를 바꾸고 완료를 눌러줘", "엽서를 눌러 자리를 고르고").all { row.contains(it) })
        assertTrue(row.indexOf("EditorQuietHint(") < row.indexOf("EditorUndoRedoButtons("))
        val boxes = panelText.substringAfter("if(selectedTape!=null)Row {").substringBefore("InteractiveTapeBox(1,")
        assertEquals(2, Regex("""Spacer\(Modifier\.height\(6\.dp\)\)""").findAll(boxes).count())
        assertFalse(boxes.contains("Spacer(Modifier.height(10.dp))"))
        val aim = panelText.substringAfter("if(isPlaceAiming){").substringBefore("} else {")
        assertTrue("조준 중 동작 줄 위 간격 8dp", aim.contains("Spacer(Modifier.height(8.dp))"))
    }
}
