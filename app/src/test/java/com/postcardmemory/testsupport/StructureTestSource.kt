package com.postcardmemory.testsupport

import java.io.File

/**
 * 화면 구조에 대한 요구사항 상당수를 production 소스 텍스트를 직접 읽어 고정하는
 * "구조 테스트"로 지킨다. 그 테스트들이 공통으로 필요로 하는 파일 읽기와 괄호 짝 추출만 여기 모아 둔다.
 *
 * **왜 행동 테스트가 아니라 구조 테스트인가** (78일차 호적 조사에서 실제 상태를 다시 확인함):
 * Compose UI 테스트 라이브러리(`androidx.compose.ui:ui-test-junit4`)는 이미 프로젝트에
 * 들어와 있고 `app/src/androidTest`에서 실제로 쓰인다(`PostcardBackRenderingTest`). 없는
 * 것은 **JVM unit test 쪽 하네스**다 — Robolectric이 없어서 `src/test`에서는 Composable을
 * 렌더링하거나 ViewModel을 만들 수 없다. androidTest로 옮기면 검증할 수 있지만 그건
 * instrumented 실행이 필요하다. 로컬 emulator는 2026-10-03에 폐기됐고(80~91일차 emulator
 * 실행 결과는 당시 기록), 지금 로컬 계측 실행은 실사용 기기에서 `AGENTS.md` 5절의 `SAFE`
 * 등급 테스트만 사용자 승인 후 클래스 단위로 할 수 있다(`connected*` task 금지,
 * `CONDITIONAL`·`FORBIDDEN`은 실행하지 않음). GitHub Actions CI는 계측 테스트를
 * 컴파일(`assembleDebugAndroidTest`)만 할 뿐 실행하지 않는다. 그래서 매 변경마다 JVM에서
 * 자동으로 확인할 수 있는 수단은 여전히 소스 텍스트다.
 *
 * 따라서 구조 테스트는 **대체 수단이 없을 때만** 쓴다. 순수 함수·저장소·enum처럼 직접
 * 호출할 수 있는 대상은 구조 테스트가 아니라 행동 테스트로 검증한다(78일차에 그런 4건을
 * 실제 호출 테스트로 교체했다).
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
