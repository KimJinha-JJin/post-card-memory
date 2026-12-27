package com.postcardmemory.ui.detail

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 171일차 UI 일관성 정비: 새 창이 Material 기본 연보라로 돌아가거나 같은 기능의 이름·버튼 색이 다시
 * 갈라지는 것을 소스 기준으로 막는다. 실제 보이는 느낌은 실기기 QA 몫이다.
 */
class UiConsistencyDay171StructureTest {

    private val uiRoot: File = listOf("src/main", "app/src/main").map { File(it, "java/com/postcardmemory/ui") }.first(File::exists)

    private val sources: Map<String, String> =
        uiRoot.walkTopDown().filter { it.extension == "kt" }.associate { file ->
            file.name to file.readLines().filterNot { it.trimStart().startsWith("//") || it.trimStart().startsWith("*") }.joinToString("\n")
        }

    /** [start]의 여는 괄호부터 짝이 맞는 닫는 괄호까지. */
    private fun callAt(text: String, start: Int): String {
        var depth = 0
        for (i in text.indexOf('(', start) until text.length) {
            if (text[i] == '(') depth++
            if (text[i] == ')' && --depth == 0) return text.substring(start, i + 1)
        }
        error("닫는 괄호 없음")
    }

    private fun calls(name: String): List<Pair<String, String>> = sources.flatMap { (file, text) ->
        Regex("""(?<![A-Za-z])$name\(""").findAll(text).map { file to callAt(text, it.range.first) }.toList()
    }

    @Test
    fun everyMaterialDialogAndSheet_namesItsPaperColor() {
        val dialogs = calls("AlertDialog") + calls("ModalBottomSheet")
        assertTrue("창을 찾지 못함", dialogs.size >= 15)
        for ((file, call) in dialogs) {
            assertTrue("$file: 바탕을 지정하지 않으면 연보라가 나옴\n${call.take(200)}", Regex("""containerColor\s*=\s*PaperSurface""").containsMatchIn(call))
        }
        val dates = calls("DatePickerDialog") + calls("DatePicker")
        assertEquals(2, dates.size)
        for ((file, call) in dates) assertTrue("$file: 날짜 창도 종이색", call.contains("colors = datePickerColors"))
    }

    @Test
    fun plainCancelText_isAlwaysTheQuietInk() {
        var checked = 0
        for ((file, text) in sources) {
            for (match in Regex("""(?<![A-Za-z])Text\(\s*(text\s*=\s*)?"취소"""").findAll(text)) {
                val call = callAt(text, match.range.first)
                // 갤러리 여러 장 삭제 창의 테두리 버튼은 버튼 자체가 색을 정한다(141일차 확정 디자인).
                if (file == "GalleryScreen.kt") continue
                assertTrue("$file: $call", Regex("""color\s*=\s*InkSecondary""").containsMatchIn(call))
                checked++
            }
        }
        assertTrue("취소 글자를 하나도 찾지 못함", checked > 0)
    }

    @Test
    fun sameFeatures_keepOneName() {
        val quoted = sources.mapValues { (_, text) ->
            text.lines().flatMap { line -> Regex(""""([^"]*)"""").findAll(line).map { it.groupValues[1] } }
        }
        for ((file, strings) in quoted) for (old in listOf("패턴", "커스텀", "고치기", "보관함에서 지우")) {
            assertFalse("$file: 옛 이름 '$old'", strings.any { it.contains(old) })
        }
        assertFalse("편집 동작을 '수정'으로 부르지 않음", quoted.values.any { "수정" in it })
    }
}
