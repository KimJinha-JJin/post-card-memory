package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.readStructureTestSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 53일차 제9단계: 사진/텍스트/라벨 스티커의 `+ 추가` 타일과 목록 항목을
 * 감싸던 둥근 Box(DecorationPresetTile — 배경·clip·shape)를 없애고, 같은
 * 클릭 영역·선택 밑줄만 유지하는 평면 버전(EditorFlatPresetTile)으로
 * 옮겼다. 그 시점엔 DecorationPresetTile을 배경 패턴·마스킹테이프·도장이
 * 계속 써서 건드리지 않았지만, 56일차 배경 패턴 카드 제거로 배경도
 * EditorFlatPresetTile로 옮겨졌다([[BackgroundPatternFlatBoxRemovalStructureTest]]
 * 참고) — 이번 파일럿 3개 파일에서만 새 컴포저블을 쓰는지 소스 텍스트
 * 기준으로 고정한다. 라벨 목록 항목은 애초에 DecorationPresetTile을 쓴
 * 적이 없어(이미 평면) 이번 단계에서 `+ 추가` 타일만 바뀌었다.
 *
 * 179일차: 스티커 작업대로 바뀐 뒤 화면에 나오지 않던 그 목록과 `+ 추가` 타일을 세 파일에서
 * 지웠다. 이제는 둥근 Box 금지와 함께, 옛 목록이 되살아나지 않는지를 본다.
 */
class StickerItemFlatBoxRemovalStructureTest {

    private fun readDetailSource(fileName: String): String =
        readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/$fileName",
                "app/src/main/java/com/postcardmemory/ui/detail/$fileName"
            )
        )

    private val photoStickerText: String by lazy {
        readDetailSource("PhotoStickerDetailScreen.kt")
    }

    private val textStickerText: String by lazy {
        readDetailSource("TextStickerDetailScreen.kt")
    }

    private val labelStickerText: String by lazy {
        readDetailSource("LabelStickerDetailScreen.kt")
    }

    private val sharedControlsText: String by lazy {
        readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/components/EditorSharedControls.kt",
                "app/src/main/java/com/postcardmemory/ui/components/EditorSharedControls.kt"
            )
        )
    }

    @Test
    fun editorFlatPresetTile_isDeclaredAndKeepsSelectionUnderline() {
        assertTrue(
            "EditorSharedControls.kt에 EditorFlatPresetTile 선언이 있어야 함",
            sharedControlsText.contains("fun EditorFlatPresetTile(")
        )
        val declarationStart =
            sharedControlsText.indexOf("fun EditorFlatPresetTile(")
        val body = sharedControlsText.substring(declarationStart)

        assertFalse(
            "EditorFlatPresetTile은 배경색을 칠하면 안 됨(Box 철거가 핵심)",
            body.substringBefore("preview: @Composable BoxScope.() -> Unit")
                .contains("backgroundColor")
        )
        assertTrue(
            "EditorFlatPresetTile도 DecorationPresetTile과 동일한 선택 밑줄(SunsetGold)을 유지해야 함",
            body.contains("if (selected) SunsetGold else Color.Transparent")
        )
    }

    @Test
    fun photoStickerScreen_noLongerUsesDecorationPresetTile() {
        assertFalse(
            "PhotoStickerDetailScreen.kt는 더 이상 DecorationPresetTile을 쓰면 안 됨(EditorFlatPresetTile로 대체)",
            photoStickerText.contains("DecorationPresetTile")
        )
        assertFalse(
            "PhotoStickerDetailScreen.kt에 작업대 이전의 스티커 목록·+ 추가 타일이 되살아나면 안 됨",
            photoStickerText.contains("EditorFlatPresetTile(")
        )
    }

    @Test
    fun textStickerScreen_noLongerUsesDecorationPresetTile() {
        assertFalse(
            "TextStickerDetailScreen.kt는 더 이상 DecorationPresetTile을 쓰면 안 됨(EditorFlatPresetTile로 대체)",
            textStickerText.contains("DecorationPresetTile")
        )
        assertFalse(
            "TextStickerDetailScreen.kt에 작업대 이전의 스티커 목록·+ 추가 타일이 되살아나면 안 됨",
            textStickerText.contains("EditorFlatPresetTile(")
        )
    }

    @Test
    fun labelStickerScreen_addTileNoLongerHasRoundedBackground() {
        assertFalse(
            "LabelStickerDetailScreen.kt에 작업대 이전의 라벨 목록·+ 추가 타일이 되살아나면 안 됨",
            labelStickerText.contains("EditorFlatPresetTile(")
        )
        assertFalse(
            "라벨 + 추가 타일에 더 이상 둥근 배경(RoundedCornerShape)이 남아 있으면 안 됨",
            labelStickerText.contains("RoundedCornerShape(10.dp)")
        )
    }
}
