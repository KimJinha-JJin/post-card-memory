package com.postcardmemory.testsupport

import java.io.File

/**
 * 화면 구조에 대한 요구사항 상당수를 production 소스 텍스트를 직접 읽어 고정하는
 * "구조 테스트"로 지킨다. 그 테스트들이 공통으로 필요로 하는 파일 읽기와 괄호 짝 추출만 여기 모아 둔다.
 *
 * **언제 구조 테스트를 쓰는가:** 대체 수단이 없을 때만 쓴다. 순수 함수·저장소·enum처럼 직접 호출할 수
 * 있는 대상은 `src/test`의 행동 테스트로, ViewModel과 Compose 화면은 Robolectric을 쓰는
 * `src/testDebug`의 행동 테스트로 먼저 검증할 수 있는지 본다. 계층 경계("이 파일은 저장소를 모른다")나
 * 없앤 표현의 재도입 방지처럼 실행 결과로 드러나지 않는 요구사항이 구조 테스트의 몫이다.
 *
 * 계측 테스트(`src/androidTest`)는 대안이 되기 어렵다. CI는 컴파일만 하고, 로컬 실행은 실사용
 * 기기에서 `AGENTS.md` 5절의 등급과 승인 절차를 따라야 한다.
 *
 * [candidates]를 여러 개 받는 이유는 test runner의 작업 디렉터리가 모듈 루트(`app/`)일
 * 때와 저장소 루트일 때 모두 있었기 때문이다 — 먼저 실제로 존재하는 경로를 쓴다. 못 찾으면
 * 조용히 통과시키지 않고 현재 cwd와 후보 목록을 붙여 바로 실패시킨다(경로가 바뀐 것을
 * "검증할 게 없어서 통과"로 오인하지 않기 위해서다).
 */
fun readStructureTestSource(candidates: List<String>): String {
    val file = candidates
        .map { File(it) }
        .firstOrNull { it.exists() }
        ?: error(
            "소스 파일을 찾을 수 없음(cwd=${File(".").absolutePath}). " +
                "candidates=$candidates"
        )
    return file.readText()
}

/** 171일차 2차 분리 및 173일차 캔버스 책임 분리로 DetailScreen에서 나온 파일들. 편집 화면의 배선이 여기로 나뉘어 있다. */
private val EDITOR_SCREEN_PARTS = listOf(
    "CanvasGeometry.kt",
    "FrontOverlayExportMapper.kt",
    "PostcardFlipCanvasFrame.kt",
    "PostcardPhotoGesture.kt",
    "DoodleCanvasLayer.kt",
    "PlacedDecorationLayers.kt",
    "PhotoTabContent.kt",
    "BackgroundTabContent.kt",
    "StickerTabTools.kt",
    "TapeTabContent.kt",
    "SealTabContent.kt",
    "DoodleTabContent.kt",
    "EditorBottomDock.kt",
    "EditorResultEffects.kt",
    "PlaceAimPreviews.kt",
    "PlaceHandOverlays.kt"
)

/**
 * 편집 화면 배선 전체: DetailScreen.kt 뒤에 [EDITOR_SCREEN_PARTS]를 차례로 이어 붙인다. "편집 화면 어디에도
 * 없어야 한다"·"딱 몇 곳이어야 한다"는 확인이, 코드가 나뉜 파일로 옮겨 갔다는 이유로 헐거워지지 않게 한다.
 */
fun readEditorScreenSource(): String =
    (listOf("DetailScreen.kt") + EDITOR_SCREEN_PARTS).joinToString("\n") { name ->
        val path = "src/main/java/com/postcardmemory/ui/detail/$name"
        readStructureTestSource(listOf(path, "app/$path"))
    }

/**
 * 호출 시작 위치(식별자 첫 글자)부터 여는 괄호와 짝이 맞는 닫는 괄호까지 잘라낸다.
 * 여러 구조 테스트가 같은 구현을 각자 복사해 두던 것을 107일차에 여기로 모았다.
 */
fun extractBalancedCall(source: String, callStart: Int): String {
    val openParenIndex = source.indexOf('(', callStart)
    check(openParenIndex >= 0) { "여는 괄호를 찾지 못함: index=$callStart" }

    var depth = 0
    var i = openParenIndex
    while (i < source.length) {
        when (source[i]) {
            '(' -> depth++
            ')' -> {
                depth--
                if (depth == 0) return source.substring(callStart, i + 1)
            }
        }
        i++
    }
    error("괄호 짝이 맞지 않음: index=$callStart")
}
