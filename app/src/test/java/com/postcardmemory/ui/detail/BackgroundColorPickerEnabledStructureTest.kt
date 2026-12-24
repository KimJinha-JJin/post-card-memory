package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.readEditorScreenSource
import com.postcardmemory.testsupport.readStructureTestSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 57일차 저장·데이터 안전성 챕터 제3차 실기기 회귀 수정: `updateBackgroundColor()`는
 * HSV 드래그 프레임마다 즉시 호출돼 `backgroundUpdateState`를 Saving→Success로
 * 매우 빠르게 반복 전환한다. `PostcardCustomColorPicker`의 `enabled`에
 * `controlsEnabled`(= backgroundUpdateState 포함)를 그대로 넘기면, 피커
 * 자신의 저장 상태가 자신의 입력을 계속 막았다 풀었다 하는 자기참조
 * 피드백 루프가 생겨 드래그 중 화면이 빠르게 깜빡였다. `backgroundColorPickerEnabled`는
 * 이 루프를 끊기 위해 `backgroundUpdateState` 조건만 뺀 별도 값이어야 한다.
 * 소스 텍스트 기준으로 이 분리가 유지되는지 고정한다.
 */
class BackgroundColorPickerEnabledStructureTest {

    private val detailScreenText: String by lazy {
        readEditorScreenSource()
    }

    @Test
    fun backgroundColorPickerEnabled_excludesBackgroundUpdateState() {
        val declStart =
            detailScreenText.indexOf("val backgroundColorPickerEnabled =")
        assertTrue(
            "backgroundColorPickerEnabled 선언을 찾지 못함",
            declStart >= 0
        )
        val declEnd =
            detailScreenText.indexOf("\n\n", declStart)
        assertTrue(
            "backgroundColorPickerEnabled 선언 끝을 찾지 못함",
            declEnd > declStart
        )
        val declBody =
            detailScreenText.substring(declStart, declEnd)

        assertFalse(
            "backgroundColorPickerEnabled는 backgroundUpdateState를 조건에 포함하면 안 됨" +
                "(포함하면 HSV 드래그 중 자기참조 피드백 루프로 화면이 깜빡이는 회귀가 재발함)",
            declBody.contains("backgroundUpdateState")
        )
        assertTrue(
            "다른 진짜 차단 상태(export)는 여전히 막아야 함",
            declBody.contains("exportState")
        )
        assertTrue(
            "다른 진짜 차단 상태(확정 저장)는 여전히 막아야 함",
            declBody.contains("confirmSaveState")
        )
    }

    // 160일차: 배경색 선택은 배경 패널 안 색 견본집(팬덱)으로 바뀌었다. 견본을 연달아 눌러 비교할 때도
    // 같은 자기참조 루프(저장 중 → 견본집 잠김)가 생기지 않게, 패널 호출부가 전용 값을 넘기고
    // 패널은 그 값을 견본집에 넘겨야 한다.
    @Test
    fun backgroundColorPicker_callSiteUsesDedicatedEnabledValue() {
        val callIndex = detailScreenText.indexOf("BackgroundWorkspacePanel(")
        assertTrue("BackgroundWorkspacePanel 호출부를 찾지 못함", callIndex >= 0)
        val callArgsEnd = detailScreenText.indexOf("onPreviewColor", callIndex)
        assertTrue("호출부의 onPreviewColor를 찾지 못함", callArgsEnd > callIndex)
        val callArgs = detailScreenText.substring(callIndex, callArgsEnd)
        assertTrue(
            "배경 색 견본집은 backgroundColorPickerEnabled를 써야 함",
            callArgs.contains("colorPickerEnabled = colorPickerEnabled")
        )
        val tabCall = detailScreenText.substring(detailScreenText.indexOf("BackgroundTabContent("), detailScreenText.indexOf("onOpenHandDrawnPattern"))
        assertTrue(
            "배경 탭에는 전용 활성값을 넘겨야 함",
            tabCall.contains("colorPickerEnabled = backgroundColorPickerEnabled")
        )

        val panelText = readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/BackgroundWorkspacePanel.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/BackgroundWorkspacePanel.kt"
            )
        )
        val deckIndex = panelText.indexOf("ColorFanDeckButton(")
        assertTrue("배경 패널의 색 견본집을 찾지 못함", deckIndex >= 0)
        val deckArgs = panelText.substring(deckIndex, panelText.indexOf(")", panelText.indexOf("onFreePreviewEnd", deckIndex)))
        assertTrue(
            "색 견본집은 colorPickerEnabled로 잠겨야 함",
            deckArgs.contains("enabled = colorPickerEnabled")
        )
        assertFalse(
            "controlsEnabled(backgroundUpdateState 포함)를 견본집에 직접 넘기면 안 됨",
            Regex("""enabled\s*=\s*(controlsEnabled|enabled)\s*,""").containsMatchIn(deckArgs)
        )
    }
}
