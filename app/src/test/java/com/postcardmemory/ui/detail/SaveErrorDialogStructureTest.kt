package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.extractBalancedCall
import com.postcardmemory.testsupport.readStructureTestSource
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 저장 에러(및 내보내기 성공) 안내 다이얼로그 4종의 현재 구조를 소스 텍스트 기준으로
 * 고정한다.
 *
 * 이 JVM unit test 소스 세트에서는 다이얼로그를 실제로 렌더링해 클릭 이벤트를
 * 검증할 수 없다 — Robolectric이 없어 DetailScreen/DetailViewModel을 직접
 * 인스턴스화할 수 없기 때문이다(다른 *LogicTest.kt 상단 주석 참고).
 * `androidx.compose.ui:ui-test-junit4`는 프로젝트에 들어와 있지만 androidTest
 * 전용이라 instrumented 실행이 필요하고, 그 실행 조건은
 * [com.postcardmemory.testsupport.readStructureTestSource]에 정리해 뒀다.
 * 그래서 여기서는 소스를 텍스트로 읽어 구조적 불변식을 고정한다.
 *
 * 4개 다이얼로그는 모두 공통 Composable `SaveResultAlertDialog`
 * (SaveResultAlertDialog.kt)로 그린다. 이 테스트가 고정하는 지점은 두 층으로
 * 나뉜다:
 *  - EditorSaveResultDialogs.kt(171일차 DetailScreen.kt에서 분리): 4개 호출부가 여전히 올바른 상태 조건에서, 올바른 제목·
 *    제목색·본문·reset 콜백으로 SaveResultAlertDialog를 호출하는지
 *  - SaveResultAlertDialog.kt: 공통 Composable 자체가 dismiss와 confirm 모두
 *    같은 onAcknowledge를 부르고, dismissButton이 없고, ViewModel을 직접
 *    참조하지 않는지
 *
 * 문구(제목/본문) 전체 텍스트는 이 테스트로 고정하지 않는다 — 정확한 한글
 * 문구는 제2차 감사 보고서 부록에 스냅샷으로 기록했다. 여기서는 각 다이얼로그를
 * 구분 짓는 최소 표식(고정 안내문, .message 참조 등)만 검증해 사소한 줄바꿈
 * 변경에 테스트가 깨지지 않도록 한다.
 */
class SaveErrorDialogStructureTest {

    private object CallSiteSource {
        private val ANCHORS_IN_ORDER = listOf(
            "exportSuccess" to "if (exportState is ExportState.Success)",
            "exportError" to "(exportState as? ExportState.Error)?.let",
            "backgroundError" to "as? BackgroundUpdateState.Error",
            "layoutError" to "as? LayoutUpdateState.Error"
        )
        // 마지막 다이얼로그 뒤의 함수 끝.
        private const val TERMINAL_ANCHOR = "\n}\n"

        val blocks: Map<String, String> by lazy { sliceBlocks() }

        private fun readSource(): String {
            val candidates = listOf(
                File("src/main/java/com/postcardmemory/ui/detail/EditorSaveResultDialogs.kt"),
                File("app/src/main/java/com/postcardmemory/ui/detail/EditorSaveResultDialogs.kt")
            )
            val file = candidates.firstOrNull { it.exists() }
                ?: error(
                    "EditorSaveResultDialogs.kt를 찾을 수 없음(cwd=${File(".").absolutePath}). " +
                        "정적 구조 테스트가 소스 파일 위치를 못 찾음 - candidates 경로를 갱신해야 함."
                )
            return file.readText().replace("\r\n", "\n")
        }

        // 4개 앵커 + 종료 앵커를 코드에 실제로 등장하는 순서대로 찾아 각 구간을
        // "이 앵커부터 다음 앵커 직전까지"로 잘라낸다. 앵커 하나라도 예상 순서로
        // 발견되지 않으면(다이얼로그가 삭제/이동/재배치됨) 여기서 즉시 실패한다.
        private fun sliceBlocks(): Map<String, String> {
            val source = readSource()
            var searchFrom = 0
            val starts = mutableListOf<Int>()
            for ((name, anchor) in ANCHORS_IN_ORDER) {
                val idx = source.indexOf(anchor, startIndex = searchFrom)
                check(idx >= 0) {
                    "앵커를 찾지 못함(다이얼로그가 삭제·이동·변형됐을 가능성): [$name] $anchor"
                }
                starts += idx
                searchFrom = idx + anchor.length
            }
            val terminalIdx = source.indexOf(TERMINAL_ANCHOR, startIndex = searchFrom)
            check(terminalIdx >= 0) { "종료 앵커를 찾지 못함: $TERMINAL_ANCHOR" }

            val ends = starts.drop(1) + terminalIdx
            return ANCHORS_IN_ORDER.map { it.first }
                .zip(starts.zip(ends).map { (s, e) -> source.substring(s, e) })
                .toMap()
        }
    }

    private object ComponentSource {
        val text: String by lazy { read() }

        private fun read(): String {
            val candidates = listOf(
                File("src/main/java/com/postcardmemory/ui/detail/SaveResultAlertDialog.kt"),
                File("app/src/main/java/com/postcardmemory/ui/detail/SaveResultAlertDialog.kt")
            )
            val file = candidates.firstOrNull { it.exists() }
                ?: error(
                    "SaveResultAlertDialog.kt를 찾을 수 없음(cwd=${File(".").absolutePath}). " +
                        "제3차에서 분리한 공통 Composable 파일 경로가 바뀌었을 수 있음."
                )
            return file.readText()
        }
    }

    private val detailScreenCall: String by lazy {
        val text = readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/DetailScreen.kt"
            )
        )
        assertEquals("결과 창 묶음 호출은 한 곳", 1, Regex("""\bEditorSaveResultDialogs\(""").findAll(text).count())
        extractBalancedCall(text, text.indexOf("EditorSaveResultDialogs("))
    }

    private fun assertSingleCallSite(label: String, block: String) {
        assertEquals(
            "[$label] SaveResultAlertDialog 호출 수",
            1,
            Regex("SaveResultAlertDialog\\(").findAll(block).count()
        )
    }

    /** 창의 onAcknowledge가 받은 콜백 이름을 찾고, DetailScreen이 그 자리에 넘긴 reset 함수까지 따라간다. */
    private fun assertOnAcknowledgeCallsReset(label: String, block: String, expected: String) {
        val callback = Regex("onAcknowledge\\s*=\\s*(\\w+)").find(block)?.groupValues?.get(1)
        val called = Regex("$callback\\s*=\\s*\\{\\s*viewModel\\s*\\.\\s*(\\w+)\\(\\)")
            .find(detailScreenCall)?.groupValues?.get(1)
        assertEquals("[$label] onAcknowledge가 호출하는 reset 함수", expected, called)
    }

    private fun assertTitle(label: String, block: String, expectedTitle: String) {
        assertTrue(
            "[$label] title이 예상(\"$expectedTitle\")과 다름",
            block.contains("title = \"$expectedTitle\"")
        )
    }

    private fun assertTitleColor(label: String, block: String, expectedColor: String) {
        assertTrue(
            "[$label] titleColor가 예상($expectedColor)과 다름",
            block.contains("titleColor = $expectedColor")
        )
    }

    @Test
    fun exactlyFourDialogCallSitesExistInThisSectionInExpectedOrder() {
        // CallSiteSource.blocks 초기화 자체가 4개 앵커 + 종료 앵커를 정확히 이
        // 순서로 찾아야 성공한다(하나라도 순서가 어긋나거나 사라지면 위
        // sliceBlocks에서 즉시 예외 발생). 이 테스트는 그 결과를 명시적으로
        // 재확인한다.
        assertEquals(4, CallSiteSource.blocks.size)
    }

    @Test
    fun exportSuccessDialog_confirmAndDismissBothResetExportState() {
        val block = CallSiteSource.blocks.getValue("exportSuccess")
        assertSingleCallSite("exportSuccess", block)
        assertOnAcknowledgeCallsReset("exportSuccess", block, "resetExportState")
        assertTitle("exportSuccess", block, "저장 완료!")
        assertTitleColor("exportSuccess", block, "BrutalBlack")
        assertTrue(
            "[exportSuccess] 성공 안내 문구(고정 문자열)가 있어야 함",
            block.contains("Pictures/PostcardMemory")
        )
    }

    @Test
    fun exportErrorDialog_confirmAndDismissBothResetExportState() {
        val block = CallSiteSource.blocks.getValue("exportError")
        assertSingleCallSite("exportError", block)
        assertOnAcknowledgeCallsReset("exportError", block, "resetExportState")
        assertTitle("exportError", block, "저장하지 못했어")
        assertTitleColor("exportError", block, "GalleryDangerRed")
        assertTrue(
            "[exportError] 본문이 exportError.message를 그대로 노출해야 함",
            block.contains("body = exportError.message")
        )
    }

    @Test
    fun backgroundErrorDialog_confirmAndDismissBothResetBackgroundUpdateState() {
        val block = CallSiteSource.blocks.getValue("backgroundError")
        assertSingleCallSite("backgroundError", block)
        assertOnAcknowledgeCallsReset("backgroundError", block, "resetBackgroundUpdateState")
        assertTitle("backgroundError", block, "배경을 저장하지 못했어")
        assertTitleColor("backgroundError", block, "GalleryDangerRed")
        assertTrue(
            "[backgroundError] 본문이 backgroundError.message를 그대로 노출해야 함",
            block.contains("body = backgroundError.message")
        )
    }

    @Test
    fun layoutErrorDialog_confirmAndDismissBothResetLayoutUpdateState() {
        val block = CallSiteSource.blocks.getValue("layoutError")
        assertSingleCallSite("layoutError", block)
        assertOnAcknowledgeCallsReset("layoutError", block, "resetLayoutUpdateState")
        assertTitle("layoutError", block, "레이아웃을 저장하지 못했어")
        assertTitleColor("layoutError", block, "GalleryDangerRed")
        assertTrue(
            "[layoutError] 본문이 layoutError.message를 그대로 노출해야 함",
            block.contains("body = layoutError.message")
        )
    }

    @Test
    fun commonComposable_rendersExactlyOneAlertDialogWithoutDismissButton() {
        val text = ComponentSource.text
        assertEquals(
            "SaveResultAlertDialog가 렌더링하는 Material3 AlertDialog 수",
            1,
            // "AlertDialog\(" 단순 검색은 함수 선언 자체(`internal fun
            // SaveResultAlertDialog(`)의 "AlertDialog(" 부분 문자열까지
            // 걸려 2로 오탐한다. 앞에 식별자 문자가 없는(= 더 긴 이름의
            // 일부가 아닌) "AlertDialog(" 호출만 세도록 lookbehind로 제외한다.
            Regex("""(?<![A-Za-z])AlertDialog\(""").findAll(text).count()
        )
        assertFalse(
            "SaveResultAlertDialog에 dismissButton(취소 버튼)이 없어야 함",
            text.contains("dismissButton")
        )
        // 125일차: 바깥 탭 dismiss만 호출부가 끌 수 있다. 기본값은 기존과 같고 뒤로가기는 건드리지 않는다.
        assertTrue(
            "바깥 탭 dismiss 기본값은 기존처럼 켜져 있어야 함",
            text.contains("dismissOnClickOutside: Boolean = true")
        )
        assertTrue(
            "DialogProperties는 바깥 탭 설정만 넘겨야 함",
            text.contains("properties = DialogProperties(dismissOnClickOutside = dismissOnClickOutside)")
        )
        assertFalse(
            "뒤로가기 dismiss는 바꾸지 않아야 함",
            text.contains("dismissOnBackPress")
        )
    }

    /** 125일차: 상단 내보내기 버튼 연타 방지. 내보내기 완료 창만 바깥 탭으로 닫히지 않는다. */
    @Test
    fun onlyExportSuccessDialogIgnoresOutsideTap() {
        assertTrue(
            "내보내기 완료 창은 바깥 탭 dismiss를 꺼야 함",
            CallSiteSource.blocks.getValue("exportSuccess").contains("dismissOnClickOutside = false")
        )
        listOf("exportError", "backgroundError", "layoutError").forEach { label ->
            assertFalse(
                "[$label] 오류 창은 기존처럼 바깥 탭으로 닫혀야 함",
                CallSiteSource.blocks.getValue(label).contains("dismissOnClickOutside")
            )
        }
    }

    @Test
    fun commonComposable_dismissAndConfirmBothUseOnAcknowledge() {
        val text = ComponentSource.text
        assertTrue(
            "onDismissRequest가 onAcknowledge를 그대로 사용해야 함",
            text.contains("onDismissRequest = onAcknowledge")
        )
        val confirmBlock = text.substringAfter("confirmButton = {")
        assertTrue(
            "confirmButton의 TextButton도 onAcknowledge를 그대로 사용해야 함",
            confirmBlock.substringBefore("}").contains("onClick = onAcknowledge")
        )
    }

    @Test
    fun commonComposable_doesNotReferenceViewModelOrRepository() {
        val text = ComponentSource.text
        assertFalse(
            "SaveResultAlertDialog는 ViewModel을 직접 참조하지 않아야 함",
            text.contains("ViewModel") || text.contains("viewModel")
        )
        assertFalse(
            "SaveResultAlertDialog는 Repository를 직접 참조하지 않아야 함",
            text.contains("Repository")
        )
    }
}
