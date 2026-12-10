package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.readStructureTestSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 158일차 실기기 QA 결함: 엽서 미리보기에 기본 무늬 enum 이름(selectedPattern.name)을 넘겨
 * HAND:<해시>가 NONE으로 바뀌었고, 저장된 손그림 무늬가 견본에만 보이고 엽서에는 안 보였다.
 * 화면도 exporter처럼 저장된 무늬 값을 그대로 렌더러에 넘기는지 호출부 소스로 고정한다.
 */
class HandDrawnPatternPreviewWiringStructureTest {

    @Test
    fun postcardPreviewReceivesTheStoredPatternValue() {
        val source = readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt"
            )
        )
        val call = Regex("""(?<!fun )PostcardPreviewContent\(\s*imagePath = pc\.imagePath""").find(source)
        assertTrue("엽서 미리보기 호출부를 찾지 못함", call != null)
        val arguments = source.substring(call!!.range.first).substringBefore("photoMaskingTapes.forEach")

        assertTrue(
            "엽서 미리보기는 저장된 무늬 값(HAND: 참조 포함)을 그대로 받아야 한다",
            Regex("""backgroundPattern =\s*pc\.backgroundPattern,""").containsMatchIn(arguments)
        )
        assertFalse(
            "enum 이름으로 바꾸면 손그림 무늬가 NONE이 되어 사라진다",
            arguments.contains("selectedPattern.name")
        )
        assertTrue(
            "같은 저장값의 해시로 찾은 무늬 내용도 함께 넘겨야 한다",
            Regex("""handDrawnPattern =\s*HandDrawnPatternCodec\.hashOf\(pc\.backgroundPattern\)""")
                .containsMatchIn(arguments)
        )
    }
}
