package com.postcardmemory.ui.detail

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 148일차: 초기 디자인의 둥근 대화창·입력칸을 직각(RectangleShape)으로 정비한 범위를 구조로 지킨다.
 *
 * - 꾸미기 대화창과 그 안의 입력칸 5개, 글귀 작성 창(158일차 교체), 도장 미리보기 판, 색 견본집(160일차 교체)
 * - 스티커 통 빼기 확인창(Material 기본 28dp였음)
 * - 엽서 삭제·미래로 보내기 확인창: 직각 + 종이색 바탕 + 잉크 글자, 삭제 버튼 위험색 유지
 *
 * 의도적으로 남긴 둥근 요소(테이프 사각 체크 4dp, 라벨 선택 밑줄 1dp, 원형 스와치,
 * 미래 우편 날짜 선택창 등)는 이 테스트 범위가 아니다.
 */
class RectangularDialogDay148StructureTest {

    private fun read(path: String): String =
        File(listOf("src/main", "app/src/main").first { File(it).exists() }, "java/com/postcardmemory/$path").readText()

    /** [start] 표식부터 다음 최상위 선언(또는 [end] 표식) 직전까지. */
    private fun slice(text: String, start: String, end: String? = null): String {
        val from = text.indexOf(start)
        assertTrue("표식을 찾지 못함: $start", from >= 0)
        val to = if (end != null) {
            text.indexOf(end, from + start.length).also { assertTrue("끝 표식을 찾지 못함: $end", it > from) }
        } else {
            Regex("""\n(@Composable|private fun |internal fun |fun |private const |internal const )""")
                .find(text, from + start.length)?.range?.first ?: text.length
        }
        return text.substring(from, to)
    }

    private fun assertSquare(label: String, body: String, expectedRectangles: Int) {
        assertFalse("$label: 둥근 모서리가 남아 있으면 안 됨", body.contains("RoundedCornerShape"))
        assertEquals("$label: RectangleShape 개수", expectedRectangles, Regex("RectangleShape").findAll(body).count())
    }

    @Test
    fun decorationDialogs_andInputFields_areSquare() {
        val text = read("ui/detail/TextStickerDetailScreen.kt")
        assertSquare("텍스트 스티커 추가 창", slice(text, "private fun TextStickerAddDialog("), 2)
        assertSquare("텍스트 스티커 편집 창", slice(text, "private fun TextStickerEditDialog("), 2)

        val label = read("ui/detail/LabelStickerDetailScreen.kt")
        assertSquare("라벨 만들기 창", slice(label, "private fun LabelStickerCreateDialog("), 2)
        assertSquare("라벨 편집 창", slice(label, "private fun LabelStickerEditDialog("), 2)

        val tape = read("ui/detail/MaskingTapeDetailScreen.kt")
        assertSquare("테이프 기본 디자인 생성 창", slice(tape, "private fun MaskingTapePresetCreateDialog("), 1)
        assertSquare("테이프 커스텀 생성 창", slice(tape, "private fun MaskingTapeCustomCreateDialog("), 1)
        assertSquare("테이프 편집 창", slice(tape, "private fun MaskingTapeEditDialog("), 1)
        // 160일차: 테이프 색 줄·직접 고르기 창은 공통 색 견본집(팬덱)으로 바뀌었다(아래에서 견본집 전체를 확인).

        val seal = read("ui/detail/PostcardSealDetailScreen.kt")
        // 163일차: 도장 창은 없어지고 도장 탭에 바로 펼친다.
        assertFalse("도장 팝업이 다시 생기면 안 됨", seal.contains("Dialog("))
        assertFalse(seal.contains("RoundedCornerShape"))

        val detail = read("ui/detail/DetailScreen.kt")
        assertSquare(
            "글귀 작성 창 종이·입력칸·버튼 2개",
            slice(read("ui/detail/LetterWriteDialog.kt"), "internal fun LetterWriteFrame("),
            4
        )
        // 160일차: 배경 직접 고르기 창은 색 견본집으로 바뀌었다. 견본집(견본지·자유색 창)에는 둥근 모서리가 없다.
        assertFalse("배경 HSV 창이 남아 있으면 안 됨", detail.contains("if (showCustomColorDialog) {"))
        val fanDeck = read("ui/fandeck/ColorFanDeck.kt")
        assertFalse("색 견본집: 둥근 모서리 없음", fanDeck.contains("RoundedCornerShape") || fanDeck.contains("CircleShape"))
    }

    @Test
    fun confirmDialogs_areSquarePaper_andDeleteKeepsDangerColor() {
        val detail = read("ui/detail/DetailScreen.kt")

        val delete = slice(detail, "if (showDeleteDialog) {", "if (showFutureMailDatePicker) {")
        val future = slice(detail, "if (showFutureMailConfirmDialog) {", "if (exportState is ExportState.Success) {")
        for ((label, body) in listOf("엽서 삭제 확인창" to delete, "미래로 보내기 확인창" to future)) {
            assertSquare(label, body, 1)
            assertTrue("$label: 종이색 바탕", body.contains("containerColor = PaperSurface"))
            assertTrue("$label: 잉크 제목", body.contains("titleContentColor = InkPrimary"))
            assertTrue("$label: 잉크 본문", body.contains("textContentColor = InkPrimary"))
        }
        assertTrue("삭제 버튼 위험색 유지", delete.contains("color = GalleryDangerRed"))
        assertTrue("미래 보내기 버튼 강조색 유지", future.contains("color = SunsetGold"))

        val stash = slice(read("ui/gallery/StickerStashPouch.kt"), "confirmRemove?.let { target ->")
        assertTrue("스티커 통 빼기 확인창 직각", stash.contains("shape = RectangleShape"))
        assertTrue("스티커 통 빼기 확인창 종이색 유지", stash.contains("containerColor = PaperSurface"))
    }

    /** 170일차: 검색창·갤러리 엽서 카드·카메라·시트·조각 창·날짜 창을 직각으로 맞췄다. */
    @Test
    fun day170_remainingSurfaces_areSquare() {
        assertSquare("카메라 화면", read("ui/camera/CameraScreen.kt").substringAfter("@Composable"), 4)
        assertSquare("사진 가져오기 시트", read("ui/components/PhotoSourceMenu.kt").substringAfter("@Composable"), 2)
        assertSquare("공유 미리보기 시트", read("ui/detail/SharePreviewBottomSheet.kt").substringAfter("@Composable"), 4)
        assertSquare("조각 고르기·빼기 창", read("ui/detail/StickerWorkspace.kt").substringAfter("@Composable"), 2)

        val card = read("ui/components/StampCard.kt")
        assertSquare("갤러리 엽서 카드", card.substringAfter("fun StampCard("), 3)
        assertTrue("연잎 위 엽서는 원형 유지", card.contains("if (pondLeaf != null) CircleShape else RectangleShape"))

        val search = slice(read("ui/gallery/GalleryScreen.kt"), "OutlinedTextField(\n", "검색 종료")
        assertSquare("갤러리 검색창", search, 1)
        assertSquare("놀이 화면 안내", slice(read("ui/gallery/GalleryPlayStage.kt"), "if (showNotEnoughHint)", "엽서가 3장 모이면"), 2)
        assertTrue(
            "미래 우체통 날짜 창",
            slice(read("ui/detail/DetailScreen.kt"), "DatePickerDialog(\n", "confirmButton").contains("shape = RectangleShape")
        )
    }

    /** 엽서에 붙는 기본 사진 스티커는 저장·내보내기 모양과 같아야 하므로 둥근 모서리를 유지한다. */
    @Test
    fun day170_attachedPhotoStickerKeepsRoundedCorner() {
        assertTrue(read("ui/detail/DetailScreen.kt").contains(".clip(RoundedCornerShape(16.dp))"))
        assertTrue(read("ui/detail/PhotoStickerPlaceInteraction.kt").contains("Modifier.clip(RoundedCornerShape(16.dp))"))
    }
}
