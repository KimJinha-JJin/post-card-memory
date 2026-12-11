# HANDOFF — 2026-12-11 159일차 피코: 테이프 색상 선택 UI·디자인 고치기·무늬 중앙 배치 — 실기기 QA 통과, PR 검토 대기

- **상태(커밋 작성 시점):** 브랜치 `feature/day159-tape-color-center`(main `ca16682` 기준). 구현 완료, JVM 1581/1581, `assembleDebug`·`assembleDebugAndroidTest` 성공. Debug APK SHA-256 앞 16자리 `7a8f925ed9de4156`을 실사용 기기(SM-S936N)에 `adb install -r`로 설치(설치 전후 앱 데이터 196개 해시 동일). **사용자 QA A~H 전부 통과.** Git 1단계(commit·push·PR·CI) 승인됨, main 병합은 2단계 별도 승인. 158일차 작업 B는 PR #56(`ca16682`)으로 마감(아래 절의 "승인 대기"는 커밋 당시 기록).
- **색상 UI:** 직접 디자인 창은 미리보기 상단 고정 + 바탕색(배경 12색)·무늬색(낙서 9색) 연속 색 바. 배경 색 바 `BackgroundColorGradientBar`를 정지점·이름 매개변수로 열어 재사용(기본값은 배경 그대로, 낙서 바 무변경). 직접 고르기 창은 `적용`해야 바뀐다. 기존 기본색 2개는 바에 없어 손잡이 없이 칩만 보이는 것이 정상.
- **흐름:** `저장`→`다음`, 완성 창에 `디자인 고치기`(직접 디자인 초안만, 사진 테이프는 숨김). 확정 전 영구 저장 0회.
- **무늬 중앙 배치(사용자 결정 "나안"):** 격자·도트·별·하트를 기존·신규 구분 없이 가운데 기준으로 그린다. **이미 붙인 테이프·보관 테이프의 무늬 위치가 바뀌는 것은 승인된 변경이며 저장값은 그대로**다. 배치 표시를 저장하는 "가안"은 철회. 위치 계산은 `MaskingTapeItem.kt`의 `forEachMaskingTapeRow`·`maskingTapeColumns`·`forEachMaskingTapePatternPoint` 한 곳. 상자 롤은 폭 방향만 옮기고 길이 방향은 이음매 때문에 기존 시작점 유지. 사선·무늬 없음·사진은 무변경(수정 전후 PNG 252가지 비교로 확인한 일회성 검사).
- **데이터:** Room 20·편집 파일 형식·보관함 형식 무변경, 새 저장 항목 없음, 변환 없음.
- **미검증·위험:** instrumentation 미실행(컴파일만), 작은 기기·큰 시스템 글꼴 실기기 미확인, SAFE 보호 자료 38개는 기준 자료가 없어 미확인(현재 해시를 새 기준으로 등록 금지). 보호 자료 48/48 일치. 이전 APK 설치 금지 유지(손그림 무늬 `HAND:` 참조 손실 위험). 목업 `docs/ai/mockups/day159-tape-color/`는 로컬 미추적.
- **재개 조건·다음:** 사용자 2단계 병합 승인(PR·head SHA·base SHA·CI 확인 후).

# HANDOFF — 2026-12-10 158일차 작업 B 피코: 글귀 편지지(B안) 구현·실기기 QA 통과 — Git 1단계 승인 대기

- **상태:** 브랜치 `feature/day158-letter-paper`(main `85f6510` 기준), 전부 미커밋. JVM 1573/1573, `assembleDebug`·`assembleDebugAndroidTest` 성공. Debug APK SHA-256 앞 16자리 `9a16049b926ff45b`. 실사용 기기(SM-S936N)에 `install -r` 설치(직전 백업 214개 해시 일치, 설치 전후 앱 데이터 동일). **사용자 QA 4항목 모두 정상**(손맛 / 키보드·크기 / 저장·예전 크기 유지 / 바깥 누름·회전·취소). commit·push 미실행. 작업 A는 PR #55(`85f6510`)로 마감(아래 작업 A 절의 "승인 대기"는 커밋 당시 기록).
- **바뀐 동작:** 글귀 탭은 겹친 편지지 하나(빈 종이 +, 쓴 종이 글귀). 누르면 종이가 빠지고 작성 창이 열림. 작성 창 = 글귀 판 확대 미리보기 + 크기 80·100·125%(예전 배율이면 '지금 크기') + 입력 + 고정 버튼. 크기를 고르지 않으면 저장된 배율을 그대로 다시 쓴다. 고친 글이 있으면 바깥을 눌러도 안 닫힌다.
- **저장:** `saveMessage` → `updatePostcardMessageAndScale`(UPDATE 한 문장, 공유 mutex). 성공 뒤에만 화면 갱신, 실패 시 창·글 유지. 옛 `updateMessage`·`saveMessageTextScale` 경로 제거. Room 20·파일 형식 무변경, 기존 데이터 변환 없음.
- **파일:** `LetterPaperStack.kt`·`LetterWriteDialog.kt` 신설, `DetailScreen`·`DetailViewModel`·`PostcardDao`·`PostcardRepository` 수정, `PostcardRenderSpec`은 공개 함수 2개만 추가(`drawMessage` 본문 무변경).
- **미검증·위험:** 실제 저장 실패 안내는 자동 테스트로만 확인. 텍스트 스티커는 범위 밖(무변경). 목업 `docs/ai/mockups/day158-letter-paper/index.html`은 로컬 미추적.
- **재개 조건·다음:** 사용자 Git 1단계 승인(commit·push·PR·CI) → 2단계 병합 승인.

# HANDOFF — 2026-12-10 158일차 작업 A 피코: 손그림 무늬 실기기 QA 통과(결함 1건 수정) — Git 1단계 승인 대기

- **상태:** 구현 완료(결함 수정 포함), 자동 검증 통과, 사용자 QA 완료(A~H 모두 정상), commit·push 미승인·미실행. 브랜치 `experiment/day157-handdrawn-pattern`, HEAD = main `d11e8a6`, 전부 미커밋. 구현 상세·저장 구조·위험은 바로 아래 157일차 절.
- **설치:** 사용자 승인 후 SM-S936N에 157일차 최종 APK(`7d5cd762…`)를 `adb install -r`로 설치 성공. 앱 내부 파일 203개 설치 전후 해시 동일. 설치 직전 백업 `~/postcard-device-backup-day158.vIMS`(tar 203/203 해시 일치, 복원 검증은 안 함).
- **발견·수정한 결함:** 손그림을 깔아도 엽서 미리보기에 안 보임(저장·파일·견본은 정상). 원인 = `DetailScreen`의 엽서 미리보기 호출이 기본 무늬 enum 이름(`selectedPattern.name`)을 넘겨 `HAND:<해시>`가 `NONE`이 됨. 수정 = exporter와 같이 `pc.backgroundPattern`을 그대로 넘김. 재발 방지 `HandDrawnPatternPreviewWiringStructureTest` 1건(수정 전 실패 → 수정 후 통과).
- **자동 검증:** JVM **1557/1557**, 175 suites, 실패·오류·skip 0(54조합 픽셀 회귀 포함). `assembleDebug`·`assembleDebugAndroidTest` 성공(실제 instrumentation 미실행). 수정 APK SHA-256 앞자리 `5ca7d462`. Room 20·편집 파일 v5 무변경.
- **재설치·QA(수정 APK `5ca7d462…`):** 승인 후 `adb install -r` 성공, 내부 파일 208개 전후 해시 동일, 백업 `~/postcard-device-backup-day158b.lvD5`(208/208). 사용자가 SM-S936N에서 QA A(견본 띠·엽서 표시)·B(작성창)·C(이번 엽서에만·재실행·PNG·공유)·D(보관·재사용)·E(보관함 삭제 후 엽서 독립)·F(세기)·G(되돌리기)·H(기존 기능·기존 엽서) 모두 정상 확인. F의 부드러움은 체감 확인이며 FPS·GPU·메모리 실측은 하지 않음.
- **미검증·위험:** instrumentation 미실행, 성능 실측·Auto Backup 복원 미검증. 이전 APK에서 기본 무늬를 누르면 `HAND:` 참조가 덮어써지는 위험은 그대로 — 이전 APK 설치 금지.
- **재개 조건·다음:** Git 1단계 승인 → 선별 stage·commit·push·PR·CI. 병합은 별도 승인. 작업 B(글귀)는 작업 A 마감 뒤 별도 승인.

# HANDOFF — 2026-12-09 157일차 추가 작업 I 피코: 나만의 손그림 무늬 본구현(이번 엽서에만·보관하고 쓰기) — STOP 4 (실기기 설치·Git 미승인)

- **승인·범위:** 수동 표준 모드. 사용자 "최종 구현 승인" 작업지시서(A 통합형, 정규화 획, 엽서별 불변 사본 + `HAND:<해시>` 포인터, 보관 20개)에 따라 본구현·자동 검증까지. **APK 설치·이전 APK 설치·instrumentation 실행·Git(stage·commit·push·PR·병합)은 미승인·미실행.** Room schema 20·편집 파일 v5 무변경.
- **Git:** 브랜치 `experiment/day157-handdrawn-pattern`, HEAD = main = origin/main `d11e8a6`, 전부 미커밋. 수정: `PostcardDao.kt`·`PostcardRepository.kt`·`BackgroundEditing.kt`·`BackgroundWorkspacePanel.kt`·`DetailScreen.kt`·`DetailViewModel.kt`·`PostcardImageExporter.kt`·`PostcardOwnedFileLayout.kt`·`PostcardRenderSpec.kt`, 테스트 `DecorationDirectoryContractTest.kt`·`BackgroundEditViewModelTest.kt`·androidTest `PostcardBackgroundColorSaveRaceTest.kt`(컴파일 맞춤), 이 HANDOFF·`TEST-COVERAGE-MAP.md`. 신규: `utils/HandDrawnPattern.kt`·`utils/HandDrawnPatternStorage.kt`·`ui/detail/HandDrawnPatternDialog.kt`·`HandDrawnPatternRendererTest.kt`, 목업 폴더 `docs/ai/mockups/day157-handdrawn-pattern/`(로컬 보존). 작업 H의 화면 전용 실험 API(`HandDrawnPatternExperiment`·전용 세기)는 이 본구현으로 대체됨.
- **구현:** 견본 띠 = [+] | 기본 9종 | (이 엽서에만 쓴 손그림) | 나만의 무늬 최신순, 60×52dp·0.8배·고른 칸 6dp 상승+2dp 검정 테두리, 고른 칸 자동 스크롤. 그리기 창: 정사각형 판·실시간 반복 미리보기·한 획 취소·전부 지우기·닫기·이번 엽서에만·보관하고 쓰기(빈 그림 비활성), 입력 한도 획 64·점 2,000(한도에서 새 입력만 멈춤, 기존 획 불변), 점 간격 0.004. 작성 중 그림은 ViewModel에 엽서 단위로 유지(창 닫아도 유지, 엽서 이동·화면 종료 때 폐기, 적용 성공 시 비움). 보관 무늬를 골랐을 때만 동작 줄에 "보관함에서 지우기"(확인창 "이 무늬를 보관함에서 지울까?"/"엽서에 이미 깐 무늬는 그대로 남아."), 안내·"다시 보관"도 같은 줄 — 없으면 줄 자체가 없음. 세기는 손그림도 기존 미리보기·확정·되돌리기 경로.
- **저장:** 파일 `filesDir/background_motifs/<엽서id>/<SHA-256>.txt`(헤더 `POSTCARD_HAND_MOTIF`·버전 1·획/점 수, 0~1000 정수 좌표) 원자적 쓰기 + 다시 읽어 해시 검증 → 성공 뒤에만 Room `backgroundPattern = HAND:<해시>`. 배경 저장은 DAO 3회 → **UPDATE 한 문장(`updatePostcardBackgroundState`)**으로 색·이미지 경로·무늬·세기를 함께 씀(스키마 무변경). 순서 = 엽서 적용 먼저, 보관 나중. 적용 실패 → 보관 안 함·그림 유지·안내. 보관 실패 → 엽서 무늬 유지·"다시 보관". 보관함 = `filesDir/background_motif_stash/index.txt`+`items/`(최대 20, 중복 방지, 꽉 차면 엽서엔 적용하고 안내, 기존 항목 삭제·교체 없음, 목록 손상 시 읽기 전용). 보관 무늬를 엽서에 쓸 때 엽서 소유 사본을 새로 씀 → 보관함 삭제가 엽서에 영향 없음. 파일 없음/손상(64KB 초과 포함) → 그리지 않고 안내, Room 참조 자동 덮어쓰기 없음. 개별 사본은 되돌리기용으로 지우지 않고 엽서 삭제(DB 삭제 성공 뒤) 때 폴더째 정리, 고아 진단 자동 포함.
- **이전 APK 호환(코드+자동 테스트, 설치 없음):** main `d11e8a6`을 임시 폴더로 풀어 임시 테스트 4/4 통과 후 삭제 — 이전 앱은 `HAND:` 엽서를 열어도 값 유지, 색·세기·되돌리기도 참조 유지, 렌더러는 아무것도 안 그림(무늬 "표시 안 됨", 파일·참조는 남음), 엽서 삭제 시 `background_motifs`는 남음(무해한 고아). **위험:** 이전 앱에서 기본 무늬 칸(화면상 "없음" 선택처럼 보임)을 누르면 `NONE`/기본 무늬로 덮어써 참조가 사라짐(같은 화면에서 되돌리기 전까지) — 파일은 남지만 엽서와의 연결은 "영구 손실"에 해당.
- **자동 검증:** testDebugUnitTest·assembleDebug·assembleDebugAndroidTest 성공. JVM XML **1556/1556**, 174 suites, 실패·오류·skip 0(직전 1532 → +24, main 1524 대비 +32). 기본 9종 54조합 픽셀 동일(손그림·캐시를 넘겨도). 칸 수 계산값 70% 81·100% 138·150% 256(측정 아님). 정규화 전후 렌더 차이 1585/20502 잉크 픽셀(약 7.7%, 상한 10%). `git diff --check` 통과. SAFE 38/38·day145 48/48. 중간 실패 2건은 테스트 쪽(직각 창 구조 테스트 구간에 새 확인창이 들어감 → 블록 위치 이동, 메인 루퍼를 안 돌리고 대기 → 대기 방식 수정).
- **미검증·위험:** 실기기 QA 대기(설치 미승인). instrumentation 미실행(컴파일만). 손그림 150% 실제 그리기 시간·메모리 미측정(화면은 층 캐시, PNG는 2048px 직접). 백업·복원(Auto Backup)에서 사본 파일 복원 미검증. 이전 버전 다운그레이드 시 위 덮어쓰기 위험. 옛 배경 DAO 3개(`updatePostcardBackground` 등)는 production 호출 0이지만 남겨 둠(정리 미승인).
- **재개 조건·다음:** 사용자 — (1) 실기기 설치(`adb install -r`) 승인 → QA, (2) QA 통과 뒤 Git 1단계 승인. 승인 전 진행 금지.

# HANDOFF — 2026-12-09 157일차 추가 작업 I 피코: 나만의 손그림 무늬 영구 저장·보관 연구 + 인터랙션 목업 (STOP, 본구현·Git 미승인)

- **승인·범위:** 수동 표준 모드. 조사·설계 비교·HTML 목업·본구현 계획까지만. 앱 코드 추가 수정·Room/편집 파일 변경·migration·영구 저장 구현·APK 설치·instrumentation·Git은 **미승인·미실행**. 작업 H 미커밋 구현(아래 섹션)은 손대지 않고 보존.
- **Git:** 브랜치 `experiment/day157-handdrawn-pattern`, HEAD = main = origin/main `d11e8a6`. 작업 H 미커밋 상태 그대로 + 이번 신규 목업 `docs/ai/mockups/day157-handdrawn-pattern/storage-ui.html` + 이 HANDOFF.
- **코드로 확인한 사실:** 배경(색·무늬 이름·세기)은 편집 파일이 아니라 Room 실시간 저장(`PostcardEditDraft.kt` 주석·필드에 배경 없음, `launchBackgroundSave`가 DAO 3회 갱신). 무늬는 문자열 `backgroundPattern`이고 모르는 값은 화면 견본 NONE·렌더러 무동작·`normalizeBackgroundPattern`이 NONE으로 정규화. 엽서 소유 자산 폴더는 `PostcardAssetDirectory` 목록 하나로 삭제(`PostcardDeletionManager`)·고아 진단(`OrphanFileDiagnostics`)에 자동 포함. 테이프 보관함은 Room 없이 `masking_tape_stash/index.txt` 원자적 쓰기·최대 10·손상 시 읽기 전용, 엽서에 쓸 때 사진을 엽서 소유 폴더로 **독립 복사**(`useTapeWithIndependentPhoto`). 배경 렌더 지점은 화면(`DetailScreen.kt` `drawBaseContent`)과 exporter 두 곳, 내보내기 호출은 `DetailViewModel` 두 곳뿐. `allowBackup=true`·백업 규칙 파일 없음(Auto Backup 기본) — 복원 동작은 미검증.
- **추천 설계(미확정, 사용자 승인 대기):** Room schema·편집 파일 v5 **변경 불필요**. 엽서 적용 = 불변 무늬 파일 `filesDir/<새 엽서 소유 폴더>/<postcardId>/<내용 해시>.txt`를 먼저 원자적으로 쓰고, 그다음 Room `backgroundPattern`을 `HAND:<해시>`로 바꾸는 포인터 방식(실패 시 남는 건 참조 없는 파일뿐, 불일치 없음). 보관함 = 테이프 선례식 독립 파일 목록(엽서와 수명 분리), 엽서에 쓸 때마다 내용 사본을 엽서 폴더에 복사 → 보관함 삭제·향후 수정이 과거 엽서에 영향 없음. 표현 = 정규화 획(H 방식, 소수 셋째 자리·점 간격 0.004 이상·상한 획 64/점 2,000 후보).
- **목업:** `storage-ui.html` — A 통합형/B 분리형/C 보관함 호출형 전환, 엽서 A/B 전환, 그리기→"이번 엽서에만"/"보관하고 쓰기", 중복 재보관 방지, 보관 20개 상한, 삭제 확인창. 헤드리스 Chrome `#selftest` 6/6 PASS(빈 무늬 비활성·보관·중복 방지·삭제·엽서 A·B 유지·배치 결정성), A/B/C 스크린샷 확인. 패널 높이·남는 높이는 156일차 테이프 탭 계산(+45dp)을 기준으로 한 **계산 근사**(실측 아님): A·C +0dp, B 약 +68dp → 사용자 폰에서 약 −23dp.
- **재개 조건·다음:** 사용자가 UI안(A/B/C)과 저장 구조(포인터+복사)를 승인해야 본구현 시작. 그 전 코드 변경 금지.

# HANDOFF — 2026-12-09 157일차(후속) 피코: 나만의 손그림 배경 무늬 실험 — 화면 전용 프로토타입·추가 작업 H·실기기 QA 통과 (STOP, Git 미승인)

- **승인·범위:** 수동 표준 모드. 사용자가 이 실험을 "157일차"로 부르기로 함(작업지시서 원문 표기는 158일차). 조사·UX 목업·화면 전용 최소 프로토타입·테스트·로컬 검증까지 승인. Room schema·편집 파일 v5·영구 저장·여러 무늬 저장·이름·엽서 간 재사용·갤러리·가져오기/내보내기·신규 이미지 자원·글귀/도장/테이프·commit/push/PR/병합은 **금지·미실행**.
- **Git:** 로컬 브랜치 `experiment/day157-handdrawn-pattern`(main `d11e8a6`에서 분기, 원격 없음). 전부 **미커밋**: 수정 4개(`PostcardRenderSpec.kt`·`DetailViewModel.kt`·`DetailScreen.kt`·`BackgroundWorkspacePanel.kt`) + 신규 3개(`utils/HandDrawnPattern.kt`·`ui/detail/HandDrawnPatternDialog.kt`·`HandDrawnPatternRendererTest.kt`) + 목업 `docs/ai/mockups/day157-handdrawn-pattern/index.html` + 이 HANDOFF.
- **판정:** "임시 프로토타입만 가능". 무늬 필드는 문자열(`backgroundPattern`)이라 자유 획을 담을 자리가 없어, 저장·공유까지 가려면 획 데이터 저장 구조(편집 파일 또는 Room) 설계가 필요 = 이번 금지 범위.
- **구현(화면 전용):** 견본 띠 맨 끝에 "직접 그리기" 칸(+) → 정사각형 종이 창(펜 1종, 한 획 취소·전부 지우기, 아래 반복 미리보기) → "깔기"로 현재 엽서 화면에만 반복. 획은 0~1 정규화 점 목록(낙서 `DoodlePoint` 재사용), 엇갈림 격자 + 칸마다 고정 시드 ±10° 기울기, 잉크색은 기존 무늬 규칙(`getPatternColor`, private→internal), 세기 = 촘촘함(칸 220/세기, 선 굵기 7 고정). 상태는 ViewModel `MutableStateFlow`(엽서 로드 시 초기화)로, Room·편집 파일·배경 되돌리기 기록·내보내기에 안 들어감. 기존 칸을 누르면 손그림이 꺼지고 기존 무늬로 저장. 패널에 "실험 중: 저장·공유 이미지에 아직 안 들어가" 안내.
- **검증(로컬):** testDebugUnitTest·assembleDebug·assembleDebugAndroidTest 성공. JVM XML **1530/1530**, 174 suites, 실패·오류 0(+6 신규: 빈 무늬, 전체 반복·결정성, 세기=촘촘함, 잉크 규칙, 손그림 없을 때 9종×3색×2세기 54조합 픽셀이 157일차 이전 배경 본문과 동일, exporter가 손그림을 안 넘김 구조 확인). 54조합 테스트 첫 실행 실패는 기대 이미지에 안쪽 흰 테두리를 빠뜨린 fixture 오류였고 기대값만 원래 코드대로 보정. `git diff --check` 통과. SAFE 38/38·day145 48/48 해시 일치. Room 20·v5·exporter 무변경.
- **추가 작업 H(세기 격리, 사용자 지시):** 처음 프로토타입은 손그림이 켜진 동안에도 세기 슬라이더가 기존 확정 경로(`commitBackgroundPatternDensity`)로 가서 손을 떼면 Room 저장·배경 되돌리기 기록이 생겼어(발견한 결함). 무늬와 전용 세기를 한 화면 상태 `HandDrawnPatternExperiment(motif, density)`로 묶고, 손그림 중에는 슬라이더 움직임·손 뗌 모두 `setHandDrawnPatternDensity`(화면 상태만 변경, 꺼져 있으면 무동작)로만 보냄 — 기존 값을 임시 보관했다 복원하는 방식이 아니라 처음부터 저장 경로에 안 들어감. 처음 켤 때 100%, 다시 그리면 실험 세기 유지. 화면 미리보기 세기 = 손그림 전용 세기 → preview → 확정 순. 그리기 창에 "손그림 끄기" 추가(끄면 확정 무늬·세기 화면으로 그대로). 엽서 이동(`loadPostcard`)·편집 화면 종료(ViewModel 폐기) 때 폐기. 회귀: 실제 ViewModel + Fake DAO + 실제 공유 PNG 경로로 지시 10단계 시나리오 1개(땡땡이 100% → 손그림 150% → 확정·Room·쓰기 0·기록 무변화 → PNG 바이트·픽셀 동일 → 끄면 100% 그대로 → 되돌리기 2개 그대로 → 엽서 이동 시 폐기), 슬라이더 연결 구조 테스트 1개. 최종 JVM **1532/1532**, 174 suites, 실패 0. assembleDebug·assembleDebugAndroidTest 성공, `git diff --check` 통과, SAFE 38/38·day145 48/48.
- **설치·실기기 QA(사용자 승인):** 승인된 실사용 기기(SM-S936N) 1대 확인. 앱 실행 중이라 멈추고 사용자가 닫은 뒤 진행. 패키지·versionCode 1·서명 인증서 SHA-256 동일 확인 후 `adb install -r` 단독 1회 Success. firstInstallTime 2026-10-05 유지, 설치 전후 내부 파일 185개 해시 변화 0, 설치 APK = 로컬 빌드 바이트 동일. 사용자 QA(테스트 엽서, 땡땡이 100% → 그리기·깔기 → 세기 150% → 손그림 끄기 복귀·되돌리기 상태 → 공유 이미지 손그림 미포함): **"전부 괜찮아"**. QA 뒤 crash 버퍼 앱 기록 0. 삭제·데이터 초기화 없음.
- **미검증·위험:** instrumentation 미실행. QA는 사용자 폰 한 조건. 성능(칸 수 × 경로 그리기) 미측정. 칸 수는 실제 반복 규칙으로 계산 시 70% 81칸·100% 138칸·150% **256칸**(작업 H 보고의 "약 100칸"은 오계산, 작업 I에서 정정). 앱을 껐다 켜거나 엽서를 다시 열면 무늬가 사라짐(설계상). TEST-COVERAGE-MAP은 실험이 미확정이라 갱신 보류.
- **재개 조건·다음:** 사용자 결정 — (1) 화면 전용 실험 그대로 Git 1단계(commit·push·PR) 승인, (2) 영구 저장 설계(편집 파일 v6 vs Room 컬럼) 별도 승인, (3) 실험 폐기. 어느 것도 승인 전 진행 금지.

# HANDOFF — 2026-12-09 157일차 피코: 배경 기능 리뉴얼(156일차 STOP 4) 후속 검증·실기기 QA 통과 · Git 1단계 (main 병합 승인 대기)

- **승인·범위:** 수동 표준 모드. 157일차 작업지시서(작업 A~E 후속 검증 → STOP 5) 승인, 이어서 STOP 5 실기기 설치·사용자 QA 승인, Git 1단계(선별 stage·commit·push·PR·필수 CI) 승인. 156일차 계획의 "패코 후속"은 사용자 결정으로 피코가 수행. 작업 A(여백 정비)는 PR #53(`afa5edb`)으로 이미 main 병합 — 이번 PR과 무관. main 병합·브랜치 정리(Git 2단계), 글귀·마스킹테이프 후속 연구(F·G), instrumentation 실행은 **미승인·미실행**.
- **Git(커밋 직전 기록):** 브랜치 `feature/day156-background-renewal`, 기준 main `afa5edb`(origin과 동일). 이 PR에는 앱 6개(`BackgroundEditing.kt`·`BackgroundWorkspacePanel.kt` 신규, `PostcardBackgroundPicker.kt`·`DetailScreen.kt`·`DetailViewModel.kt`·`PostcardRenderSpec.kt` 수정), 테스트 6개(`BackgroundEditingTest`·`BackgroundEditViewModelTest` 신규, 구조 테스트 4개 수정), 이 HANDOFF·`TEST-COVERAGE-MAP.md`만 명시 stage. `docs/ai/mockups/day156-background-renewal/` 등 목업·연구·보호 미추적 자료는 stage하지 않음.
- **구현(최종 디자인):** 배경 탭 한 화면 통합(색상/패턴 세부 탭과 하단 선택줄 제거 = K1). 색은 기존 12색을 정지점으로 한 S2 연속 그라데이션 바(정지점 자석 ±6dp, 눈금 없음, 바 밖 색이면 손잡이 숨기고 16dp 색 칩/22dp 자리, 팔레트+ 48dp로 기존 HSV 창). 무늬는 P3 견본 띠(60×52dp, 실제 엽서 무늬 렌더러 `PostcardRenderSpec.drawBackgroundPattern` 사용 — 접근 범위만 private→internal, 계산·시드 무변경), 세기 70~150%, "없음"이면 세기 비활성화·값 보존. **157일차 실기기 QA 중 사용자 변경:** 견본 축척 0.55→**0.8배**(0.55는 선이 약 1px로 흐렸고 1.0은 땡땡이·잔꽃이 칸에 하나만 남음 — 축척 비교 이미지로 사용자 선택), 고른 칸 6dp 하강→**6dp 상승 + 2dp `InkPrimary` 직각 테두리**. 0.55배·6dp 하강은 대체된 디자인이야.
- **저장 정책(D1)·되돌리기:** 색 바·세기 슬라이더를 움직이는 동안은 화면 전용 임시 값(`backgroundPreview`)만 바뀌고 Room·되돌리기 기록·내보내기에 안 섞임. 손을 떼면 한 번 확정·저장. 색·무늬·세기는 하나의 배경 되돌리기 기록(상한 50, 새 변경은 다시하기 비움)으로 묶이고, 다른 꾸미기 기록과 분리. HSV 창은 실시간 저장을 유지하되 창 한 번 = 기록 하나. 저장은 `launchBackgroundSave` 한 경로가 세 값을 공유 `styleWriteMutex` 안에서 최신 확정 상태로 씀. 실패하면 Room에 실제로 있는 값으로 화면을 되돌리고 그 확정의 기록도 되돌림. 탭 이동·화면 이탈·제스처 취소 때 임시 값 폐기.
- **157일차 결함 수정:** 저장 도중 엽서가 바뀌면 이전 엽서의 늦은 저장이 "Room에 있는 값" 기록(`persistedBackground`)을 이전 엽서 값으로 덮어써, 새 엽서 저장 실패 시 화면이 이전 엽서 배경으로 돌아갔어(테스트로 재현: 기대 (밝은 색,DOTS,1.2) → 실제 (이전 엽서 색,NONE,1.0)). 기록에 엽서 id를 붙이고 같은 엽서일 때만 갱신하도록 수정(1회차 통과). 실제 앱은 엽서마다 ViewModel이 새로 생겨 현재 이 경로로 도달하지 않음 — 저장 경로의 계약으로 막아 둔 것.
- **검증 — 패턴 픽셀 회귀:** main(`afa5edb`)을 저장소 밖 임시 폴더로 풀어 같은 임시 테스트를 main·브랜치에서 실행(Robolectric NATIVE, 같은 JDK·Gradle, `drawBaseContent` 2048px, 고정 시드). 9종×밝은/어두운×70/100/150% = **54/54 픽셀 해시 일치**, PNG 바이트도 54/54 동일. 0.55배 견본을 그린 뒤 엽서 재렌더 16/16 일치(축척 유입 없음). 0.8배 변경 뒤 엽서 렌더 경로는 다시 비교하지 않았어(견본 축척은 패널 Canvas의 save/scale/restore 안에서만 쓰이고 엽서 렌더 코드는 그 뒤 무변경). 임시 테스트·main 사본은 삭제.
- **검증 — 내보내기:** 실제 출력 형식은 JPG가 아니라 **PNG**(갤러리·공유 둘 다). 실제 `sharePostcard → exportForSharing → 렌더 → PNG` 경로 테스트로: 미확정 색/세기 중 출력 = 확정값 출력과 파일 바이트·디코딩 픽셀 동일, 취소 뒤 동일, 확정 시 반영(모서리 픽셀 = 새 색), 되돌린 뒤 처음 출력과 바이트 동일. 갤러리 MediaStore 쓰기는 자동 테스트에서 미실행(렌더 함수는 공유와 같음, 실기기에서 사용자 확인).
- **검증 — 로컬:** 최종 소스 testDebugUnitTest·assembleDebug·assembleDebugAndroidTest 성공. JVM XML **1524/1524**, 173 suites, 실패·오류·skip 0(main 대비 +22: 156일차 16 + 157일차 6). instrumentation 컴파일은 실행됐고 dex·패키징은 컴파일 결과 동일로 UP-TO-DATE(테스트 APK는 테스트 코드만 포함). `git diff --check` 통과. GitHub CI는 이 기록 작성 시점 미실행.
- **설치·실기기 QA(사용자 승인):** 승인된 실사용 기기(SM-S936N) 1대 확인, 패키지·versionCode 1·targetSdk 34·서명 인증서 SHA-256 동일 확인 후 `adb install -r` 단독 2회 Success. 매번 앱 미실행 확인(2차는 실행 중이라 멈추고 사용자가 닫은 뒤 설치), firstInstallTime 2026-10-05 유지, 설치 전후 내부 파일 해시 변화 0(184개·185개), 설치 APK = 로컬 빌드 바이트 동일. 사용자 QA(테스트 엽서): 1차에 "견본 무늬가 잘 안 보임 / 하강 효과 약함" → 위 변경 → 2차에 통합 화면·색 바·제스처·사진 색·Undo/Redo·견본·세기·다른 7개 탭·테이프·낙서·저장/공유 전부 "괜찮아". QA 뒤 crash 버퍼 앱 기록 0. 삭제·데이터 초기화 없음.
- **데이터 보호:** SAFE 38/38·day145 기존 48/48 해시 일치. Room schema 20·DAO·편집 파일 형식 v5·exporter 렌더 공식·좌표 체계·미리보기 폭 0.8 무변경. 신규 이미지 자원 0. 155·156일차 목업 폴더 오늘 수정 0건(과거 기준 해시 없음 → 해시 대조는 확인 불가).
- **미검증·위험:** 실제 instrumentation 미실행. QA는 사용자 폰(384dp·글꼴 0.9·3버튼) 한 조건. 큰 글꼴·360dp, 색 바와 Pager 충돌의 다양한 손 습관, FPS·메모리는 미측정. 하단 도크는 배경 탭에서 내용 없이 공통 종이 바닥(위4+아래8dp+내비 여백)만 남는데, 내용 없는 다른 탭(2·5번)과 같은 공통 바닥이라 유지(탭 전체 정리는 별도 후보).
- **보존된 기술 과제(별도 승인 전 수정 금지):** 엽서 편집 좌표의 미리보기 폭 의존성, 사진 색 추출의 CancellationException 처리.
- **재개 조건·다음:** PR 필수 CI(`build-and-test`) 성공 확인 → 최종 검토 보고 → 사용자 Git 2단계 승인 시에만 Merge commit·main CI·동기화·조건부 브랜치 정리. 그 뒤 후속 F(글귀 편지지·3단 크기 연구)·G(마스킹테이프 색 바 연구)는 사용자 결정에 따라 별도 승인.

# HANDOFF — 2026-12-08 156일차 피코: 꾸미기 작업 공간 A3+나 여백 정비 구현·실기기 QA 통과 (작업 A: STOP 3 + 추가 실기기 QA 완료 · Git 1단계, main 병합 승인 대기)

- **승인·범위:** 수동 표준 모드. STOP 1(읽기 전용 조사)·STOP 2(실기기 읽기 전용 측정·A안 비교 목업)·STOP 3(A3+나 Android 구현·자동 검증) 승인. 이어서 추가 실기기 설치·QA, 사용자 디자인·구현 최종 채택, 작업 A의 Git 1단계(선별 stage·commit·push·PR·필수 CI) 승인. 156일차 계획의 STOP 4는 배경 리뉴얼이고 아직 시작하지 않았어. 이번 Git 마감은 156일차 전체가 아니라 작업 A(여백 정비)만의 독립 마감이야. APK 설치·instrumentation 실행·배경 기능 수정·좌표 체계 개선·commit/push/PR/병합은 **미승인·미실행**.
- **Git(커밋 직전 기록):** 브랜치 `feature/day156-workspace-spacing`, 기준 main `498676e`(origin과 동일, 155일차 PR #52 병합 commit). 이 PR에는 `DetailScreen.kt`·`MaskingTapeDetailScreen.kt`·`EditorBottomTabBarStructureTest.kt`·`MaskingTapeCreationGrammarStructureTest.kt`·이 HANDOFF·`TEST-COVERAGE-MAP.md` 6개만 명시 stage. 목업 폴더 `docs/ai/mockups/day156-workspace-spacing/`(index.html + 155일차 JVM 상자 페인터 출력 PNG 사본)는 PR에서 제외하고 로컬 미추적으로 보존. **main 병합은 미승인**(2단계 승인 대기).
- **구현(A3+나):** `DetailScreen.kt` 기능바 아래 간격 7→4dp(선택 라벨 4dp 하강 + 그림자 약 2.1dp를 피하는 최소값), 엽서 아래 첫 줄 14→6dp(7개 탭 공통). `MaskingTapeDetailScreen.kt` 안내문 3종(평소·순서 바꾸기·조준)을 실행취소 줄 왼쪽 `weight(1f)`로 통합(낙서 `DoodlePanel`과 같은 문법, 실행취소 터치 칸 48dp 유지), 상자 위·사이 10→6dp(두 곳만), 조준 중 동작 줄 위 10→8dp. 엽서 미리보기 0.8·비율·좌표·exporter·편집 파일 v5·Room 20·D2·문구 작업대·상자/롤 외형·60dp 당김·복귀·조준·들림·재정렬·햅틱 코드는 수정하지 않았어.
- **실기기 측정(읽기 전용, 사용자 폰 SM-S936N):** 1080×2340·450dpi = 384×832dp, font_scale 0.9, navigation_mode 0 = **3버튼(하단 135px = 48dp)**, 상태바 95px = 33.8dp, 실제 사용 가능 높이 약 750.2dp. 이전 가정(제스처 24·상태바 24)보다 34dp 좁아. 조회 뒤 adb 서버를 종료했어.
- **기대 수치(계산·목업 값, dp 수치 자체는 실측 안 함 · 사용자 폰에서 두 상자 노출은 아래 QA로 확인):** 사용자 폰 조건에서 아래 테이프 상자 바닥과 도크 위 경계 사이 여유가 선택 없음 −5.6→**+45.0dp**, 붙인 테이프 선택 시 −49.6→**+1.0dp**. 확보량 = 상단 3 + 엽서 아래 8 + 안내문 줄 21.6(글꼴 0.9 × 상속 줄높이 24sp) + 안내문 앞뒤 간격 10+10 → 상자 위 6 + 상자 사이 10→6 = 50.6dp. STOP 2 보고의 "57dp"는 공통 8dp를 테이프 46dp 안에서 한 번 더 센 오기였고, 글꼴 1.0 기준 A3 합계는 49dp가 맞아(글꼴 0.9면 46.6dp, 상자 간격 6 반영 시 50.6dp).
- **검증 — 로컬:** testDebugUnitTest·assembleDebug·assembleDebugAndroidTest 성공(compileDebugAndroidTestKotlin 실제 실행). JVM XML **1502/1502**, 171 suites, 실패·오류·skip 0. `git diff --check` 통과. Debug APK 55,453,557B. 목업은 헤드리스 Chrome에서 콘솔·자원 오류 0, 판정값이 계산식과 일치. 실사용 기기 instrumentation·실기기 감각 QA·GitHub Actions CI는 미실행.
- **데이터 보호:** SAFE 38/38·day145 기존 48/48 해시 일치. 사용자 기기 앱 데이터 접근 없음. 신규 앱 이미지 0. TCP 5037/8150/8151 LISTEN 없음.
- **장기 구조 과제(별도 승인 전 수정 금지):** 엽서 편집 좌표의 미리보기 폭 의존성. 코드로 확인한 사실은 다음과 같아. 사진 스티커·글귀·라벨·테이프·도장의 `offset`은 미리보기 px로 편집 파일에 저장돼(예: `PhotoStickerItem.serialize`). 크기는 dp/sp 고정(120·90·132×40dp 등)이고, 과거 저장 당시의 미리보기 폭은 기록이 없어. JPG는 내보낼 때의 `postcardPreviewSize`로 비율을 계산해(`DetailScreen.kt` 수출 함수들). 사진 스티커는 엽서를 열 때 현재 미리보기 크기로 clamp한 값을 `setPhotoStickers`→자동저장으로 다시 써. 낙서·사진 레이아웃·배경은 비율·논리 좌표라 영향이 없어. 그래서 미리보기를 단순 축소하거나 기기·화면 크기 설정을 바꾸면 상대 위치·크기가 달라지고 가장자리 사진 스티커가 재저장될 **가능성**이 있어(재현·검증한 결함은 아님). 후보: 기술안 2(편집 기준 크기 고정 + 표시 축소, 손 연출 오버레이 5곳 보정 필요), 기술안 3(비율·논리 좌표 + 형식 버전, 과거 기준 폭 부재로 완전 무손실 변환은 불가).
- **배경 기능 결정(미구현):** 색 선택은 가안 = 기존 12색을 정지점으로 한 연속 그라데이션 바(`DoodleInkGradientBar` 외형·조작 재사용, 낙서 바 자체는 무변경) + 오른쪽 팔레트+더하기(기존 HSV 창), '배경 색상' 제목 제거, '사진에서 색 가져오기'는 아이콘·컨테이너 없는 텍스트. 나안(원형 견본)은 철회. 보존할 것: 프리셋 정확값, 사진 색 추출(현재 엽서 사진·최대 5색), HSV 실시간 저장, 패턴 9종, 패턴 세기 70~150%, 배경 밝기에 따른 패턴 색 자동 결정. 방향 후보로 색상·패턴 탭 통합, 패턴 견본 외형 개선(패턴 세기 조절은 유지)도 함께 보존. 정지점 순서·기존 색 복원·저장 시점은 후속 목업에서 정해.
- **설치(STOP 3 추가 실기기 QA, 사용자 승인):** 승인된 실사용 기기(SM-S936N) 1대만 연결된 것을 확인. 설치본과 새 APK의 패키지·versionCode 1·서명 인증서 SHA-256이 같은 것을 확인한 뒤 `adb install -r` 단독 실행 → Success. firstInstallTime 2026-10-05 유지(업데이트 설치), 앱 실행 안 된 상태에서 찍은 내부 파일 202개 SHA-256이 설치 전후 변화 0, 설치된 APK와 로컬 Debug APK 바이트 동일. 삭제·데이터 초기화·uninstall 없음.
- **실기기 감각 QA(사용자, 테스트 엽서):** 테이프 탭 선택 없음 = 스크롤 없이 두 상자 다 보임 / 붙인 테이프 선택 상태도 두 상자 다 보임 / 안내문 한 줄 가독성·실행취소·다시 실행 터치·아래 상자 당기기(3버튼 내비와 충돌 없음)·복귀·조준·붙이기 손맛 예전과 같음 / 사진·배경·글귀·스티커·도장·낙서 탭 모두 간격 자연스러움. 모두 통과.
- **미검증·위험:** QA는 사용자 폰(384dp·글꼴 0.9·3버튼) 한 조건만 확인. 큰 글꼴·360dp 소형 기기에서 안내문 줄바꿈과 상자 노출 여유는 미확인(줄이 늘면 스크롤로 접근 가능). 선택 상태 여유는 계산상 +1dp라 다른 기기에서는 바닥 테두리가 살짝 덮일 수 있어. 실제 instrumentation 미실행, FPS·GPU·메모리 미측정.
- **재개 조건·다음:** PR 필수 CI 성공 확인 → 최종 검토 보고 → 사용자 Git 2단계 승인 시에만 Merge commit·main CI·동기화·조건부 브랜치 정리. 그다음 156일차 STOP 4 배경 리뉴얼(목업부터, 별도 승인). 미검증 유지: 360dp 소형·큰 시스템 글꼴 실기기 QA, 다른 화면 규격의 상자 전체 노출, 실제 instrumentation, FPS·GPU·메모리 실측.

# HANDOFF — 2026-12-08 155일차 피코: 마스킹테이프 상자 STOP 5 실기기 QA 완료 · STOP 6 Git 1단계 (main 병합 승인 대기)

- **승인·범위:** 수동 표준 모드. STOP 5 승인 범위: 승인된 실사용 기기(SM-S936N)에 `adb install -r` 데이터 보존 설치와 사용자 대화형 QA. 사용자가 QA 중 요청한 "길게 눌러 띄워 끄는 재정렬"을 구현·조정. stage·commit·push·PR·병합(STOP 6), instrumentation 실행, 이미지 생성, 서버는 **미승인·미실행**.
- **Git(STOP 6 1단계 승인, 커밋 직전 기록):** 브랜치 `feature/day155-masking-tape-box`, 기준 main `19f4dd3`. 사용자 STOP 6 1단계 승인으로 155일차 코드·테스트·debug Preview·HANDOFF·TEST-COVERAGE-MAP만 명시 stage → commit → 브랜치 push → PR → 필수 CI 확인까지 진행. **main 병합은 미승인**(2단계 승인 대기). 목업 폴더 `docs/ai/mockups/day155-masking-tape-box/`(33파일·30,763,811B)와 기존 미추적 보호 자료(리소스 3종·privacy-rewrite·다른 목업 등)는 stage하지 않음 — 목업 Git 포함 범위는 별도 사용자 결정. PR 번호·커밋 SHA·CI 결과는 대화 완료보고에 남김.
- **최종 채택 정렬 방식:** 나만의 테이프 순서는 **평소 상자에서 길게 눌러 띄워 끌고, 손을 떼면 즉시 저장**이 최종 사용자 결정이야. STOP 4에 만든 도크 '순서 바꾸기'(취소·완료) 모드는 연구 과정의 첫 방식이었고, 지금은 TalkBack 앞으로/뒤로 이동용 대체 경로로만 남아 있어(주 조작 아님).
- **설치:** 3회 모두 `adb install -r` Success(STOP 4 빌드 → 재정렬 빌드 → 떨림 수정 빌드). 매번 firstInstallTime 2026-10-05 유지·서명 동일 = 데이터 보존 업데이트. 삭제·데이터 초기화·uninstall 없음. 기존 사용자 엽서는 QA 대상으로 쓰지 않음(사용자가 만든 테스트 엽서로만 확인).
- **사용자 QA 결과(실기기 감각 QA):** 두 상자 가로 탐색·탭 미전환, 짧게/길게/되돌려 놓기, 복귀 모션 뒤 편집창, 최초 취소·Back=상자 / 재진입 취소=조준 유지, 붙이기·손 연출·Undo/Redo, **131일차 들림 손맛 "예전과 같음"**, 겹친 테이프 반복 터치 순환·회전/가는 테이프 선택·편집/복제/삭제/이동, 직접 디자인·사진 제작 이번에만·취소 무부착, 상자에 담기·12자 한도·한글 조합·이름표·이름 바꾸기·다른 엽서 재사용, 삭제(엽서 부착분 유지)·10개 한도, 큰 글꼴·TalkBack 읽기/선택/쓰기 — **모두 기대대로**.
- **QA 중 변경(사용자 요청):** 나만의 테이프 순서 바꾸기를 평소 상자에서 **움직이지 않고 길게 누르기(시스템 long-press 시간) → 햅틱 → 롤이 떠오름(6dp 상승·1.06배·그림자) → 손가락 따라 이동, 다른 롤이 비켜줌, 가장자리 자동 스크롤 → 손 떼면 즉시 원자 저장**(실패 시 원래 순서 + 안내). 다중 터치·취소면 원래 순서. 길게 누르기 전에 움직이면 기존 당기기·탐색 그대로, 기본 프리셋 상자는 미적용, 띄운 동안 도크 잠금. 도크 '순서 바꾸기' 모드는 TalkBack 대체 경로로 유지. 첫 버전에서 사용자 지적 "부들부들 튕김·겹침" → 원인 ① 비켜주는 애니메이션이 순서 변경마다 LaunchedEffect 재시작으로 중간에 끊겨 롤이 엉뚱한 위치에 멈춤 ② 칸 경계에서 손 떨림으로 순서 왕복 ③ tween 재시작으로 속도 끊김 → 롤별 칸 위치 Animatable을 화면 scope에서 감쇠 1 spring으로 이어 움직이고, 칸 경계 +0.2칸 여유(hysteresis) 추가. 재확인 "자연스러워짐". 사용자 결정: 진입=평소 상자에서 바로, 저장=놓는 즉시.
- **검증 — 로컬:** 최종 testDebugUnitTest·assembleDebug·assembleDebugAndroidTest 성공. JVM XML **1501/1501**, 171 suites, 실패·오류 0. source @Test 1501(src/test 1498/168파일 + src/testDebug 3/2파일). androidTest 21/8 무변경·컴파일만·미실행. `git diff --check` 통과. Debug APK 55,452,786B. GitHub Actions CI 미실행.
- **데이터 보호:** 보호 해시 SAFE 38/38·day145 기존 48/48 일치(종료 시 재확인). Room schema 20·엽서 저장 형식·exporter·부착 renderer 무변경. 보관함 순서 저장은 기존 `MaskingTapeStashStorage.reorder`(원자 교체·낡은 기준 거부) 재사용. 신규 이미지 0. TCP 8150/8151 LISTEN 없음. 연구 126파일은 과거 기준 없음 → 확인 불가 유지.
- **PR CI 1차 실패(병합 전, test infrastructure/timing):** 길게 누르기 통합 테스트가 CI에서만 실패. Compose 포인터의 길게 누르기 타이머는 Robolectric 가짜 시계가 아닌 실제 시간으로 흐르는데 테스트가 tick 횟수만큼만 기다려, 빠른 CI에서는 롤이 뜨기 전 이동이 들어간 것으로 판단(실패 메시지는 CI 로그에 미노출 — 추정). 테스트만 실제 시간 기준으로 대기하도록 보정, 앱 코드 무변경.
- **미검증·위험:** 기기 GPU/FPS/메모리 미측정. 10개 꽉 찬 상자에서 길게 눌러 끌기·가장자리 자동 스크롤의 체감은 사용자 "자연스러워짐" 응답 범위만큼 확인. 3버튼 내비·360dp 소형 기기 미확인(큰 글꼴은 확인). 사진 테이프 정사각 타일 비율·D2 큰 글꼴 말줄임은 범위 밖 유지.
- **재개 조건·다음:** 필수 CI 성공 확인 → 최종 검토 보고 → 사용자 2단계 병합 승인 시에만 Merge commit·main CI·동기화·조건부 브랜치 정리. 미검증으로 남길 것: 실제 instrumentation 미실행, FPS·GPU·메모리 실측 없음, 3버튼 내비 실기기·360dp 소형 기기 미검증, 연구 126파일 기준 해시 없음. 기존 미추적 보호 자료(목업·privacy-rewrite·리소스 3종 등)는 stage 대상 아님. 아래 기록은 원문 보존.

# HANDOFF — 2026-12-07 155일차 피코: 작업자 전환 · 마스킹테이프 상자 A2·C·B+C 통합 (STOP 4-FINAL · 실기기 설치·QA 승인 대기)

- **승인·범위:** 수동 표준 모드. 패코(Codex) 세션 중단 뒤 피코가 인계해 A2·C·B+C 남은 구현과 전체 자동 검증까지 수행. 실기기 설치·사용자 QA(STOP 5), stage·commit·push·PR·병합(STOP 6), 모바일 서버, 이미지 생성, instrumentation 실행은 **미승인·미실행**. 새 dependency·Gradle·Room 변경 없음.
- **Git:** 브랜치 `feature/day155-masking-tape-box`, HEAD `19f4dd3` = 로컬 main = origin/main. staging 없음, 커밋 없음. 추적 수정 8개(DetailScreen·MaskingTapeDetailScreen·구조테스트4·HANDOFF·TEST-COVERAGE-MAP), 신규 미추적 Kotlin: main 10·debug 1·test 5·testDebug 2. 기존 미추적 자료(목업·privacy-rewrite·리소스 3종 등)는 그대로 보존.
- **인계 조사:** 패코 마지막 파일 수정 22:49, 통합 테스트 22:52 통과 기록, 이후 쓰기 활동 없음(해시 재확인). 패코 Codex 실행기가 남긴 부모 없는 Gradle 9.9.1 데몬 2개가 `classes.jar`를 잠가 Zulu17 빌드가 실패 → 종료 대신 같은 JBR로 그 데몬을 재사용해 해결(프로세스 종료 없음). 작업 루틴 스킬 2종은 이번 세션 목록에 없음. TCP 8150/8151 LISTEN 없음.
- **패코 구현(보존):** 두 상자(기본 프리셋 7 / 나만의 테이프 최대 10)로 세부 탭 통합, `TapeWorkspaceDock`(테이프 만들기·쓰기·이름 바꾸기·삭제·순서 바꾸기 / 재정렬 중 취소·완료), `InteractiveTapeBox`(touch slop 방향 고정, 상자 내부 가로 탐색·fling, Pager 미전달, 다중 터치 취소, 재료 좌표 롤·띠), 60dp 놓기 실행, C 복귀(min(260+0.65×추가,420)ms + 140ms 정착, Reduced Motion 생략), `TapePullOverlay`(패널 clip 밖·내비 영역 안, 비입력, 롤 불투명/띠 반투명), 최초 편집창 취소·Back=상자 복귀 / 재진입 편집창=조준 유지, 기존 관리 줄 제거+엽서 직접 터치 선택·겹침 순환(12dp)·최소 48dp 판정, `MaskingTapeStashStorage`(filesDir/masking_tape_stash/index.txt `TAPE_STASH_V1` + items/<UUID>/original.*, 직렬화·10개·원자 교체·손상 시 읽기전용·UUID 충돌 거부·경로 검증), 사진 독립 사본(제작 cache 사본 → 보관 사본 → 엽서별 사본), `startMaskingTapeAim` 조준 불가 즉시 부착 fallback 제거 + 세대/엽서/활성 검사, 이름 12자(grapheme)·공백 trim·빈 값 유지·중복 허용.
- **피코 보완:** ① 범위 밖이던 사진 스티커 삭제 후 선택 규칙 변경을 원래대로 복원 ② 직접 선택층이 위에 깔려 붙인 테이프별 입력(131일차 들림 손맛)이 가려지던 구조 → 가려진 테이프별 제스처 블록 제거, 들림 상태를 `liftFor`로 선택층에 연결(닿음 들림·이동 기울기·뗌/취소 내려앉음) ③ TalkBack 대체 선택이 이미 선택된 테이프를 고르면 선택이 풀리던 토글 결함 수정 ④ 재정렬 드래그마다 모든 롤 이미지를 다시 만들던 비용 → 밀도별 롤 이미지 풀 재사용 ⑤ 60dp 판정·재정렬 이동을 순수 함수(`tapePullShouldUse`·`movedTapeOrder`)로 분리 ⑥ 구조테스트 2건 도크 교체 반영(공용 선택줄 4→3 + 도크 1) ⑦ Robolectric 화면 테스트가 같은 JVM에서 두 번째로 돌 때 실패하던 fixture 문제(화면 종료 뒤 메인 루퍼 미비움) 보강.
- **검증 — 로컬:** 최종 `--rerun-tasks`로 testDebugUnitTest·assembleDebug·assembleDebugAndroidTest 성공. JVM XML **1498/1498**, 171 suites, 실패·오류·skip 0. source @Test 1498(src/test 1495/168파일 + src/testDebug 3/2파일). androidTest 21건/8파일 무변경·컴파일만. `git diff --check` 통과, 신규 미추적 Kotlin 공백·CRLF·개인정보 문자열 0. GitHub Actions CI·실기기 QA 미실행. 실패 이력: 전체 실행 중 낙서 구조테스트 1건(도크 교체로 숫자 변화, assertion 의미 유지하며 갱신), 화면 테스트 순서 의존 실패(test infrastructure, 위 ⑦로 해결 — 이전 실패 조건인 화면 2회 연속 실행 통과 확인).
- **데이터 보호:** Room schema 20·DAO·엽서 저장 형식(masking_tape_states)·exporter·기존 부착 renderer 무변경. 보관함은 엽서 폴더와 독립. 보호 해시 SAFE 38/38·day145 기존 48/48 일치. 목업·연구 폴더와 앱 res는 패코 A1 뒤 수정 0건(필기구·D2 원본은 기존 테스트의 SHA 고정으로 통과). 신규 이미지 자원 0B. 사용자 기기·DB·엽서 접근 없음. Debug APK 53,721,224B(이전 로컬 값과 조건 달라 증감 판단 안 함).
- **미검증·위험(사실/추정 구분):** 실기기 조작감(당김 저항·복귀 체감·60dp 적정성), 실제 TalkBack 읽기·제스처 내비 충돌, 실기기 GPU/FPS/메모리 미측정. 직접 터치 선택의 실제 포인터 경로는 JVM 순수 함수(회전·겹침 순환·최소 판정)+구조 검사로만 보호하고 화면 터치 통합 검사는 없음. 들림 손맛을 선택층으로 옮긴 것은 Compose 형제 hit-test가 위층에만 입력을 주는 동작에 근거한 판단(실기기 체감 확인 필요). 사진 테이프 정사각 타일 비율 문제는 범위 밖 유지. 기존 D2 큰 글꼴 말줄임은 범위 밖.
- **재개 조건·다음:** STOP 5 승인 시 승인된 실사용 기기에 `adb install -r`(데이터 보존 설치)만, 실패하면 STOP. QA 항목: 두 상자 가로 탐색/끝에서 탭 미전환, 60dp 전후 놓기, 복귀·정착 후 편집창, 최초 취소·Back=상자 / 재진입 취소=조준 유지, 붙이기·손 연출·Undo/Redo, 엽서 직접 터치(겹침 반복 터치·작은 테이프·들림 손맛), 커스텀/사진 제작 → 이번에만/상자에 담기·이름·10개 초과·삭제·재정렬·앱 재시작 후 순서, 360dp·큰 글꼴. 그 뒤 STOP 6 Git 마감. 아래 패코·피코 기록은 원문 그대로 보존해.

# HANDOFF — 2026-12-07 155일차 패코: 마스킹테이프 상자 A1 정적 UI (사용자 확인 대기)

- **승인·범위:** 수동 표준 모드. STOP 4-A1 정적 나무 상자·롤·이름표·debug Preview·자동 검증만 구현. A2 제스처/조준, C 보관, 제작·재정렬 통합, 이미지 생성, 설치·실기기 instrumentation, 서버, stage·commit·push·PR·병합은 미승인·미실행. 기존 세부 탭·제작·관리 줄·붙이기 진입점은 그대로야.
- **Git·인수:** main 19f4dd37d53fac495140008f5fe9dd860689f484에서 승인된 feature/day155-masking-tape-box 생성, HEAD 동일. GitHub 원격 main 일치 확인. 피코의 미커밋 HANDOFF 16줄과 목업 미추적33파일(30,763,811B) 보존. stage 없음. 추적 수정 HANDOFF·TEST-COVERAGE-MAP, 신규 Kotlin5개. 전역 ignore 접근 경고는 환경 제한이며 설정 변경 없음. 두 작업 루틴 스킬과 참조 자료 실제 읽기·민감정보 훅 실행 확인 완료.
- **구현·UI 문법:** main MaskingTapeBoxDrawing.kt=고정 seed B 나뭇결·합판·접촉 그림자·공통 곡면/겹/심/구멍·찢긴 꼬리·종이 이름표, MaskingTapeBox.kt=정적 캐시 Canvas 어댑터. debug MaskingTapeBoxPreviews.kt에만 견본·7개 Preview. 기존 색·비율·alpha 상수 공유, 임의 색/무늬와 caller 사진 Bitmap 합성. 확정 신규 물체 표현의 정적 부분만 도입, Warm Paper·InkPrimary·직각·기존 D2 유지. 동작 버튼 없음. 기존 부착 renderer/exporter/저장 형식·Room20·낙서 작업대 무변경, 앱 진입점 연결 없음. 마지막 안전 코드 기준은 위 HEAD이며 사용자 데이터 백업은 아니야. 철회 시 신규 분리 컴포넌트만 선별 검토하고 사용자 변경은 보존해.
- **검증 — 로컬 실행:** 최종 전체 JVM XML1467/1467·166 suites·실패/오류/skip0. source @Test1467/165파일(src/test1466/164 + src/testDebug1/1). 신규9건(NATIVE painter8 + 실제 Compose debug 견본1). assembleDebug 성공, compileDebugAndroidTestKotlin 실제 실행·성공(컴파일만), git diff --check 통과. TEST-COVERAGE-MAP155일차 갱신. instrumentation21건/8파일 무변경·미실행, CONDITIONAL/FORBIDDEN은 격리 환경 부재로 실행 불가. GitHub Actions CI·실기기 감각 QA 미실행.
- **검사 내용·증거:** 기존 JPG 5무늬 픽셀 대조, 프리셋7종·투영/립 좌표·가림·심·찢김·투명도·사진 원본 보존·결정성·빈/10개·이름표·200% 글꼴. PLAIN 롤 결은 목업처럼 길이 전체이며 기존 부착 결은 무변경. 실제 Compose 3폭×내비 여백24/48dp + 360·3버튼·200% 검사. app/build/reports/masking-tape-a1/에만 native-boxes-390-font1.png, compose-preview-*-font*.png, full-validation-final.log, validation-summary.json 생성. HTML 재실행·연구 자료 덮어쓰기 없음. 화면은 실제 painter·기존 D2를 쓰는 debug 견본이고 엽서는 placeholder, 내비는 여백 모사야. 실제 DetailScreen·사용자 엽서·기기 GPU 검증으로 확대하지 마.
- **화면 실측(JVM mdpi):** 엽서 폭360/390/412에서256/280/298px, 스크롤 전후 동일. 일반 글꼴 상자2 bottom622/646/664, 도크 top(제스처/3버튼)668/644·772/748·843/819. 360·3버튼·200%에서 scroll57/125, 상자2 top484 bottom580(높이96), 도크 top592. 전체 상자·도크 비가림·OS 여백 전60dp 확보. 두 상자 동시 전체 노출 보장은 아니야. 기존 DetailScreen의 도크 Spacer는 수정/중복 추가하지 않았어.
- **실패·수정:** 오프라인 foojay 플러그인 해석 실패는 승인된 캐시/네트워크 접근으로 해결(Gradle/dependency 변경 없음). Compose 첫 실행 앱 리소스 누락은 현재 Gradle 링크 리소스를 테스트에서 로드해 해결. 강화 배치 검사 실패는 Snapshot 전달 전 좌표 및 맨 끝 여백으로 밀어 상단이 잘리는 검사 위치 문제였어. apply notification+실제 draw 뒤 접근 가능한 위치를 검사하도록 수정했고 전체96dp/비가림/60dp 조건 유지. production 해결책 교체 없음. debug 의존 검사는 src/testDebug로 제한. 문서 기록 중 PowerShell→Node 인코딩 문제는 추가 머리말만 UTF-8로 정정했고 피코 원문 suffix 해시 일치를 확인해.
- **보호:** 과거 기준 SAFE38/38·day145기존48/48, 필기구 생성 원본8/8·4/4, D2 A/B 원본·표면 기록 해시 일치. A1 시작/종료 연구·원본126/126 일치(목업33·필기구12·D2연구81); 기존 HANDOFF 원문도 suffix 해시 일치. fold-light 과거 독립 기준 부재 한계 유지. 사용자 DB·엽서·사진 접근/변경 없음. TCP8150/8151 LISTEN0.
- **비용:** 새 배포 이미지0B. 상자별 가시 롤을 rasterize한 캐시 Bitmap, 임시 strip은 합성 뒤 해제, caller 사진은 해제하지 않아. 밀도2·390dp 견본의 상자718×192 ARGB 캐시 계산551,424B(기기 실측 아님). Debug APK56,710,174B. 이전 로컬55,081,591B 대비 관측 차1,628,583B는 깨끗한 동일 조건 기준이 없어 A1 고유 증가량으로 확정하지 않아. 로컬 APK에는 기존 무관 미추적 이미지도 포함돼. 이번 APK를 설치 승인으로 취급하지 마. FPS/GPU/실기기 메모리 미측정.
- **후속 정책:** 60dp 시작, 10개 초과 거부·일회용 가능, 선택 도크 삭제+확인, 교체 제외, 중복 디자인/이름 허용, 나만의 테이프 수동 순서 영구 보존, 보이는 문자12자, 디자인 수정 제외, 재진입 편집 Back=조준 유지, 작은 화면 스크롤 허용. 재정렬 UI/신규 삽입 위치 미확정. 제안=선택 도크의 '순서 바꾸기'→전용 모드 취소/완료, 가장자리 자동 가로 탐색·TalkBack 앞뒤 이동, 저장 성공 후 반영/실패 시 이전 순서 유지. 새 항목은 맨뒤/맨앞 후보를 사용자 승인 뒤 결정해. 재정렬 구현0.
- **재개·한계:** A1 외형 사용자 확인 대기. debug 안내 제목은200%에서 고정 action-bar 견본 높이로 일부 잘리고 기존 D2 말줄임도 보여(실제 앱 변경 없음). 실제 DetailScreen 통합·시스템 내비·TalkBack 액션·GPU·물성 체감 미검증. A2는 별도 승인 뒤, 늦은 사진 fallback·최초/재진입 편집 취소·단일 실행 보호를 포함해야 해. 설치도 별도 승인 필요. 아래 피코 기록은 원문 그대로 보존해.

# HANDOFF — 2026-12-07 155일차 피코: 마스킹테이프 상자·당겨 쓰기 인터랙티브 목업 (STOP 2 완료 · 사용자 시안 선택 대기)

- **승인·경계:** 수동 표준 모드. STOP 1 읽기 전용 조사 → STOP 2 목업 제작·Headless Chrome 검증까지만 승인. Android 코드·자원·Room(schema 20)·영구 보관 구현, 모바일 서버, 이미지 생성, 다른 에이전트 위임, commit·push는 **미승인·미실행**. 스킬 `post-card-memory-workflow`·`write-project-handoff`는 이 세션 목록에 없어 호출하지 않고 AGENTS/CLAUDE 규칙을 직접 따름.
- **Git:** `main` `19f4dd3` = origin/main, 추적 변경은 이 HANDOFF뿐. 신규 미추적 폴더 `docs/ai/mockups/day155-masking-tape-box/`(약 28MB, 캡처 22장 24MB·자원 복사 3.1MB). 작업 브랜치 없음.
- **STOP 1 조사 요지(코드 근거):** 프리셋 7종(`MaskingTapeItem.kt`), 세부 탭 3개는 `+추가` 목적지만 바꿈(`MaskingTapeDetailScreen.kt`), 세 방식 모두 `startMaskingTapeAim()`(`DetailScreen.kt`)→조준 시작 시 `MaskingTapeEditDialog` 자동 표시→`붙이기`. 테이프는 Room이 아닌 `masking_tape_states/<id>.txt`, 사진은 `masking_tape_photos/<id>/`(엽서 삭제 시 함께 삭제). 엽서와 독립된 보관 선례 = `StickerStashStorage`(독립 복사·최대 개수·중복 방지·원자적 목록). 패널은 `HorizontalPager`(스와이프 활성) 안 세로 스크롤 → 상자 끝 가로 잔여 스크롤이 Pager로 넘어갈 위험. 하단 도크는 바닥 고정이라 그 안 상자는 당길 공간 없음.
- **목업:** `index.html`·`study.css`·`study.js`·`tape-render.js`(앱 무늬 공식·상수 이식). 상자 2개(기본 프리셋 7 / 나만의 테이프 0·4·10), 재질 A 판지·종이 / B 나무 / C 직물(D2 캔버스 표면 사용), 롤 = 세로로 세운 무늬 텍스처를 재료 좌표 u로 한 줄씩 떼어 원통 곡면·풀린 띠에 그림(립에서 u 연속, 띠 1px=1px), 찢긴 끝 = 앱 `한쪽 찢김` 고정 좌표. 복귀 A/B/C, 실행 거리 도달/놓으면, 팝업 복귀 도중/후, 기준 48/60/72dp, 붙인 테이프 관리 직접 터치/관리 줄/혼합, 엽서 상황 4종, 동작 줄이기, 드래그 대체(롤 탭→도크 `쓰기`, 키보드 Enter). 설정은 화면 위 `연구 설정` 또는 URL 쿼리.
- **자동 검증(로컬 · Chrome headless · file URL · 서버 없음):** `verify.cjs` **183/183 통과**(사용자 요청 후속 3건·선택 기본값 반영 뒤 재실행), 페이지 오류 0, 외부 요청 0. 앱 원문(`MaskingTapeItem.kt`·`DetailScreen.kt`) 상수·프리셋 대조, 360×740/390×844/412×915 × 재질 3 × 내비 2종 배치, 가로 끝 Pager 미전환, 방향 고정, 패널 비이동, 취소 5종(다중 터치·뒤로·기능 전환·blur·pointercancel), 빠른 반복 1회, 모션 실측, 레이어, 제작·보관·한도 초과, 관리 3안. 결과 `verification.json`. **HTML 동작 = Compose 동작 아님**(nested scroll·포인터 소유·시스템 제스처는 Compose/실기기에서 별도 검증 필요).
- **실측 메모:** 360×740 3버튼 내비에서 상자2 아래 7px가 도크에 가려짐(패널 25px 스크롤). 상자2 꼬리 끝→내비 위 여유 71~228px(기준 60dp 충족). 관리 줄 방식은 상자를 46px 아래로 밀어냄. 사진 테이프 정사각 칸 비율 문제는 앱 그대로 재현, 별도 개선 후보.
- **보호:** SAFE 38/38, 기존 미추적 48/48 해시 일치. 앱 추적 파일 변경 0. 자원은 앱 `editor_canvas_surface.png`·`editor_canvas_fold_light.png`·`gallery_paper_tile.png`를 목업 폴더로 **복사만**(원본 해시 동일). TCP 8150/8151 LISTEN 없음.
- **후속(사용자 폰 확인 중 요청):** 당긴 뒤 바로 붙이기로 넘어가 한 테이프를 강제하는 느낌 → 편집창·조준 중 **폰 시스템 뒤로가기(브라우저 기록)·Esc 한 번에 상자 목록 복귀**. 목업이 대화창·조준을 열 때 기록 한 칸을 넣고 버튼으로 끝나면 되돌림. 현재 앱은 편집창 뒤로=창만 닫고 조준 유지, 다음 뒤로=조준 취소라서 실제 적용 여부는 STOP 3 결정 대상. 이어서 **당긴 직후 자동으로 열린 편집창의 `취소`(바깥 누르기 포함)도 상자 목록 복귀**로 변경. 조준 줄 `편집`으로 다시 연 창의 `취소`는 기존 앱대로 값만 버리고 조준 유지.
- **후속 3(나만의 테이프 이름):** `상자에 담기` → 이름 짓기 창(기본값 = 지금 이름, 최대 12자, 비우면 기존 이름). 롤을 누르면 그 롤 아래 **자기 상자 앞판에 종이 이름표**(상자 스크롤을 따라감, 당기기 시작하면 사라짐) + 도크 `이 테이프 쓰기`, 나만의 테이프는 `이름 바꾸기` 추가. 기본 프리셋은 이름 변경 불가. 실제 앱에서는 보관 목록 항목에 이름 필드가 필요(STOP 3 보관 데이터 설계 대상).
- **모바일 목업 서버(사용자 승인):** 저장소 밖 임시 Node 서버, 내부 Wi-Fi IPv4 TCP 8150, 이 목업 폴더의 html/css/js/png/json만 GET, 그 외 404·쓰기 405, 상위 경로 차단 확인. 방화벽·터널 변경 없음. 사용자 요청으로 **종료 완료** — 서버 프로세스 종료, 8150/8151 LISTEN 없음, 접속 불가 확인.
- **사용자 확정(2026-12-07, 폰 목업 확인 후):** 상자 재질 **B 나무** · 복귀 모션 **C 끝 미세 탄성**(260ms+0.65ms/px 최대 420, 3px 더 감긴 뒤 140ms 정착) · 실행 **넘기고 손 떼면** · 팝업 **복귀 완료 후** · 상자에 담은 직후 **상자에만** · 붙인 테이프 관리 **엽서 직접 터치**(관리 줄 없음, 겹침은 같은 자리 다시 눌러 순환). 목업 기본값도 이 조합으로 바꿈. 당김 기준 거리는 따로 고르지 않아 목업 기본 60dp. 뒤로가기·자동 편집창 취소 → 상자 목록 복귀, 나만의 테이프 이름 짓기·이름표도 목업에서 수용. 보관 정책(교체·삭제·중복·정렬)과 목업 폴더 Git 포함 여부는 미정.
- **미검증:** 실기기 조작감·실제 Compose 제스처·TalkBack·큰 글꼴·실제 성능(롤 줄 단위 그리기 비용).
- **다음:** 시안 선택 완료 → STOP 3(디자인 확정·구현 계획 A UI / B 제작 연결 / C 보관 데이터 분리). 목업 폴더 Git 포함 여부는 별도 승인.

# HANDOFF — 2026-12-06 154일차 피코 마무리: D2 캔버스 상단 기능바 구현·자동 검증 완료 (STOP 4 · 실기기 설치 승인 대기)

- **승인·경계:** 수동 표준 모드, 피코가 패코 구현을 이어받아 마무리·자동 검증까지 수행. 추가 승인으로 테스트의 연구 폴더 의존 제거·산출물 경로 분리까지 포함. 모바일 서버·실기기 설치·commit·push·PR·병합은 **미승인·미실행**. 새 dependency/Gradle 변경 없음.
- **Git:** `feature/day153-toolbar-top-study`, HEAD `94b37c1`, staged 없음. 추적 수정 = `DetailScreen.kt`·`EditorBottomTabBar.kt`·관련 구조 테스트 2개·이 HANDOFF·`TEST-COVERAGE-MAP.md`. 신규(미추적) = `EditorCanvasLabel.kt`, `drawable-nodpi/editor_canvas_surface.png`·`editor_canvas_fold_light.png`, `EditorCanvasLabelTest.kt`·`EditorCanvasRenderTest.kt`. 같은 폴더의 `postcard_paper_fiber_tile.png`·`round_head.png`·`sheep_ranch_sheep.png`는 이번 작업과 무관한 기존 미추적 보호 자료라 stage 대상이 아니야(로컬 APK에는 포함됨).
- **피코 수정:** ① 비선택 잉크 `0xE65D4B38` → **`0xFF524130`**(같은 갈색 계열 불투명, 선택 `0xF52E2218` 유지). 직물 질감·자원·외곽선·배경 추가 없음. ② 대비 검사를 평균색 1회에서 **7개 탭 실제 글자 띠 픽셀별 합성 대비의 하위 5% ≥4.5**로 강화: 비선택 3.58 → 4.96(중앙 6.10), 선택 8.45. ③ `EditorCanvasLabelTest`의 연구 폴더 바이트 비교를 **고정 SHA-256(확정 B 후처리 자원 기록값)** 비교로 바꾸고 연구 폴더가 있으면 바이트까지 추가 대조(없어도 실행). ④ `EditorCanvasRenderTest`의 견본 PNG 출력을 연구 폴더에서 `app/build/reports/editor-canvas/`(`.gitignore`의 `**/build/`)로 이동.
- **덮어쓴 연구 PNG:** 피코 첫 대상 테스트 실행(경로 수정 전)이 `day153-toolbar-top-study/material154-results/android-native-labels.png`를 한 번 덮어씀. 이전 해시는 535 기준·json·HANDOFF 어디에도 없어 **변경 전 상태 확인·복구 불가**. 현재 파일은 같은 painter의 결정적 출력(이후 build 출력과 같은 해시)이지만 패코 원본과 같다고 보장하지 않아. 535 기준·캡처 43개 밖의 파일이고 삭제·재생성하지 않았어. 이후 실행에서는 연구 폴더 81개 파일 해시 변화 0.
- **자동 검증(로컬):** 전체 JVM **1458/1458**(164 suites, 실패·오류·skip 0), `assembleDebug` 성공, `compileDebugAndroidTestKotlin` 실제 재실행 성공(컴파일만). 연구 폴더 없는 `git archive HEAD` 사본(저장소 밖 임시 폴더, 이번 작업 파일만 얹음)에서 기능바 관련 4개 클래스 19/19 통과. `git diff --check` 통과. TEST-COVERAGE-MAP 154일차 절 갱신. instrumentation 실행·TalkBack·새 CI·실기기 QA **미실행**.
- **비용:** APK 안 신규 PNG 2개 476,139B(무압축 저장, 실측). 로컬 Debug APK 55,081,591B(이전 기록 54,238,226B는 깨끗한 HEAD 빌드 보장이 없어 차이 843,365B를 증가량으로 단정하지 않음). decode 메모리 실측(Robolectric ARGB_8888) 표면 2,359,296B + 명암 49,152B, GPU 업로드는 별도·미측정. 두 비트맵은 기능바 하나에서 한 번 읽어 7칸·안단이 공유하고, 하강 값은 graphicsLayer에서만 읽어 프레임마다 재구성 없음. 탭 전환 때 7칸 그리기 캐시(경로·작은 객체)만 다시 만들어. `editor_cutout_*` 7장(약 548KB)은 코드 참조가 없어졌지만 보존 지시대로 남아 APK에 그대로 포함돼.
- **보호:** 535 기준 531 일치 + 승인된 4개만 변경, SAFE 38/38, day145 미추적 기준 48/48(로컬 보호 폴더의 기준 파일로 대조), 기존 필기구 원본 8/8·신규 4/4, 개선 B 원본·후처리 기록 해시 일치(fold-light는 기록 해시가 없어 앱 자원과 바이트 동일만 확인). Room schema 20·저장 형식·낙서 renderer·작업대·그라데이션·굵기·대시 무변경.
- **남은 위험·실기기 QA:** 엽서 열 때 상단 높이 실측 전 한 프레임 위치 변화 가능성, 스크롤 끝 여백(=도크 실측 높이), 하강 4dp·명암 체감, 직물 결/무아레, 실제 글자 대비, 먼 탭 이동 시 중간 탭이 잠깐 선택돼 보이는지(Pager currentPage 원천 유지), 기기 동작 줄이기, TalkBack 낭독, 336dp 미만·큰 글꼴(200%에서 스티커·테이프 한 줄 초과 측정, 구조 변경은 사용자 판단 대상), 조준 취소·세부 상태·낙서 도구·저장/공유 회귀.
- **실기기 설치(STOP 4 승인 후):** 저장소 밖 `git archive HEAD` 사본(+이번 작업 파일만, 작업 폴더와 바이트 동일 확인)에서 만든 Debug APK 48,500,668B를 승인된 실사용 기기(SM-S936N)에 `install -r`로 설치·성공. 무관 미추적 이미지 미포함, 패키지 `com.postcardmemory`, 서명 인증서 기존 로컬 debug 빌드와 동일. 처음 설치 시각 그대로(삭제·초기화 없음), 마지막 업데이트 2026-12-06 15:36. 엽서 데이터·이미지 조작 없음.
- **실기기 QA — 완료(사용자 확인):** 엽서 진입 시 위치 튐 **없음**, 개선 B 직물 질감 **괜찮음**, 선택 동작(명암·하강·모션) **자연스러움**, 기존 기능 회귀 **"다 잘 됨"**(종합 답변, 항목별 개별 확인 아님), 배치(상단 알림·하단 가림·스크롤 끝 여백) **괜찮음**, 접근성 **"의도한 대로"**(큰 글꼴 200% 한 줄 초과는 알려진 상태 그대로 수용, 구조 변경 없음).
- **Git(작성 시점):** 사용자가 commit·push·PR을 승인해 이 HANDOFF를 포함한 단일 commit으로 작업 브랜치에 반영 예정. stage 대상은 앱 코드 3·자원 2·테스트 4·HANDOFF·TEST-COVERAGE-MAP만이고, 무관 미추적 이미지·연구 폴더·캡처 43개는 제외(연구 폴더 Git 포함은 별도 승인 대상). main 병합·기존 이미지 정리는 미승인.
- **다음:** PR 필수 CI(`build-and-test`) 확인 → 최종 검토 보고 → 사용자 2단계 병합 승인 대기. 연구 폴더·캡처 Git 포함은 별도 승인 대상. 유지 기록: 48/48, 연구 폴더 없는 사본 19/19, 연구 81개 해시 변화 0, `android-native-labels.png` 이전 해시 미확보·복구 불가, GitHub CI 미검증, 전체 APK 증가량 미확정.

# HANDOFF — 2026-12-06 154일차 긴급 교대: 패코 중단 → 피코 인계 (미완성·최신 코드 검증 대기)

- **현재 권한·중단:** 사용자가 개선 B 상단 D2 Android 구현·직접 관련 테스트·전체 JVM/Debug APK/instrumentation 컴파일까지 승인한 뒤, Codex 사용량 때문에 **새 코드/이미지/빌드/전체 테스트를 즉시 중단하고 피코에게 인계**하라고 지시했어. 패코는 추가 구현을 하지 않아. 피코는 이 인계와 실제 상태를 먼저 확인하고 기존 승인 범위에서 이어가되 새 디자인 연구·이미지 재생성은 반복하지 마. 설치·실기기 QA·모바일 서버·commit·push·PR·병합은 계속 미승인. 새 dependency/Gradle 변경도 승인하지 않았어.
- **Git·프로세스:** 브랜치 `feature/day153-toolbar-top-study`, HEAD `94b37c1`, staged 없음. 실행 중이던 `testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin` 세션에 Ctrl+C를 보내 종료코드1로 중단했어(성공 아님). 마지막 수집 로그는 `processDebugResources UP-TO-DATE`까지이며 이 실행의 완료 결과는 없어. 도구 실행 세션은 남아 있지 않아. 추가 빌드/테스트는 시작하지 않았어. 기존 APK는54,238,226B로 남아 있으며 **현재 변경본 APK라고 판단하거나 설치하지 마**.
- **수정/신규 파일:** 수정은 `ui/detail/DetailScreen.kt`, `EditorBottomTabBar.kt`, 관련 `EditorBottomTabBarStructureTest.kt`·`EditorSubcategoryNavBarStructureTest.kt`, 이 HANDOFF. 신규는 `ui/detail/EditorCanvasLabel.kt`, `drawable-nodpi/editor_canvas_surface.png`·`editor_canvas_fold_light.png`, `EditorCanvasLabelTest.kt`·`EditorCanvasRenderTest.kt`. 연구 폴더에는 `android-apk-before.json`과 `material154-results/android-native-labels.png`가 추가돼 있어. 기존 연구 폴더/캡처/로컬 보호 자료는 모두 미추적 상태 그대로 보존하고 무관한 파일은 정리하지 마.
- **완료한 코드 범위(제품 완료 아님):** `EditorTopTabBar`로 함수 역할을 정비(파일은 기존 EditorBottomTabBar.kt 유지). 유일한 메인 기능바 호출을 상단 행동바/구분선 아래로 이동, Pager currentPage/labels/controlsEnabled/animateScrollToPage 연결 유지. 하단 세부 선택줄4곳·낙서 작업대는 기존 동작 그대로. 상단/도크 실측 높이로 엽서 앞7dp·스크롤 끝 여백·Snackbar 위치 계산, 기존 엽서 .8f/부모20dp 유지, 상위 safeDrawingPadding 추가 안 함. 제거된 하단 탭과 도구 사이에 있던6dp Spacer5곳은 뒤에 불필요해져 제거했으나 이 마지막 수정은 최종 전체 검증 전이야.
- **재질/선택 실제 코드:** B 후처리768²→`editor_canvas_surface.png`, fold64×192→`editor_canvas_fold_light.png` 바이트 복사. 원본1254²는 연구 보존만 하고 APK에 넣지 않음. `EditorCanvasDrawing`은 등방 crop·탭별 고정 offset·하단5dp에서만 결 압축/alpha 연결·분리 fold-light·얕은 접촉 그림자로 그려. `drawWithCache`에서 준비하고 두 ImageBitmap은 줄에서 공유해. 선택 .93/1 밝기, 시각층만4dp/160ms 하강, 터치 칸 고정, 별도 선택 state 없음. 기능바 전용 Reduced Motion observer+ON_RESUME+dispose 구현(다른 공용 helper 무변경), 0배율이면 snap/최종 위치 즉시. selectableGroup/Role.Tab/selected/enabled/기능명 한 번·Text 중복 semantics 제거 구현.
- **HTML과 차이/미완성:** 기본 글자11sp(HTML12 CSS px와 동등 판정 아님), fontScale 상한 없음·한 줄 ellipsis 유지. 라벨 높이는 최소44dp/글자 높이에 따라 증가하고 하강 공간11dp를 포함한 줄 높이라 HTML 치수와 완전 동일하지 않아. 마지막에 비선택 잉크를 HTML .72보다 진한 `0xE65D4B38`로 바꾸고 작은 글자 평균대비4.5 검사1건을 추가했지만 **아직 실행하지 않았어**. 특히 일반 바탕 RGB(212,203,184) 계산에서는 이 잉크의 예상 대비가 약4.26으로4.5 미만이므로 **피코는 이 대비 가설/검사를 먼저 확인하고 필요한 최소 잉크 조정을 검토해야 해**(실제 테스트 실패 결과로 확정한 것은 아님). 패코는 중단 지시에 따라 더 수정하지 않았어.
- **실행 검증:** 초기 Kotlin 컴파일 성공. 그 뒤 renderer 분리 포함 대상4클래스 **18건(5+4+6+3)·실패/오류0** 통과, NATIVE Canvas 공용 painter 픽셀 재현성·선택 명암·자원 바이트/crop/구조 검증. 이후 도크6dp 제거·잉크 조정·대비 검사/bitmap 로그 추가 등 마지막 변경은 이18건 결과로 보장하지 않아. 새 전체 JVM/APK/instrumentation 컴파일은 사용자 중단으로 **미완료**. 초기 sandbox offline 캐시 조회는 foojay 플러그인 해석 실패였고 동일 Gradle9.9.1/Zulu17을 캐시 접근 가능한 실행에서 사용해 컴파일/대상검사를 통과했어(버전/설정 변경 없음). 명령 경로는 기존 설치 `%USERPROFILE%/.gradle/wrapper/dists/gradle-9.9.1-bin/dol8b552jwt4yhd7ihm3iahwb/gradle-9.9.1/bin/gradle.bat`, JAVA_HOME `C:/Program Files/Zulu/zulu-17`, --offline --no-daemon --max-workers=1. 권한 실패를 코드 오류로 오인하지 마.
- **남은 작업/검증:** ① 현재 diff와 잉크 대비 검사부터 확인 ② 필요 최소 수정/관련 검사 ③ 전체 JVM·Debug APK·instrumentation 컴파일 및 실제 결과 집계 ④ APK 전후 크기/신규PNG zip항목·이미지 allocation 확인(아직 측정 못함) ⑤ TEST-COVERAGE-MAP을 실제 최종 결과로 갱신(아직153일차 기록, 이번 변경 미반영) ⑥ 보호 자료/diff/HANDOFF 마감 후 STOP4 보고. 큰 글꼴 native Paint 참고 측정은320dp/150%,360·390·412dp/200%에서 스티커·테이프 한 줄 폭 초과였어. 이는 실제 Compose 전체 화면/실기기 검사가 아니며 2행/가로스크롤/130% 제한은 임의 도입 금지, 구조 변경은 사용자 판단 대상. `android-native-labels.png`도 실제 painter만 그린 배경 견본이며 앱 전체 화면 캡처가 아니야. TalkBack·기기 GPU·설치·감각 QA·새CI는 미실행.
- **보호:** 가장 최근535개 재대조에서 달라진 것은 승인된 앱 파일2개+기존 테스트2개뿐, 나머지531개 일치였어. 새 코드/자원은 원래535개 목록 밖이야. SAFE38/38·필기구 원본8/8+4/4·연구43캡처 보존은 앞 단계 검증 결과이고 코드 단계 최종 재대조는 아직이야. 과거 보호48개 기준 미확보 한계 유지. DB/Room schema20/저장 형식/필기구/낙서 renderer·작업대·그라데이션·굵기·대시는 수정하지 않았어. 기준안/A/B 원본·후처리·HTML은 보존. 캡처43개 Git 포함은 별도 승인 대상.

## STOP 3까지의 확정 자원·계획 기록 (아래 승인 대기 표현은 당시 기록)

- **최신 사용자 결정:** STOP 2 비교에서 **개선 B 최종 선택**. 기준/A는 연구 보존, 실제 구현 기준은 B뿐이야. 이번 추가 승인은 자원 적용 계획·현재 코드 조사·이 HANDOFF 최소 갱신까지야. Android 코드/리소스 수정·서버·설치·실기기 QA·commit·push·PR·병합은 여전히 미승인. Git은 `feature/day153-toolbar-top-study` / `94b37c16c406bd3da1df7d68f43c6a108a8e64ad`, staged 없음.
- **확정 자원:** 아래 연구 폴더 기준 `originals/material154/canvas-b.png` 1254²/3,007,786B(원본 보존 전용), `assets/material154/canvas-b.png` 768²/475,442B(불투명 표면), `assets/material154/fold-light.png` 64×192/697B(투명 명암층). 앱 패키지는 선택 표면+명암 **2장만** 후보이며 원본·A·비교 캡처는 앱에 넣지 않아. 별도 마스크 이미지는 없고 코드의 D2 외곽 clip으로 처리해. 승인 후 예상 앱 경로는 `drawable-nodpi/editor_canvas_surface.png`, `editor_canvas_fold_light.png`(아직 생성/복사하지 않음).
- **표시 계획:** 768px 표면을 라벨 종횡비로 늘이지 않고 같은 가로/세로 배율로 잘라 쓰며, 목업의 가상 표면 192px를 출발점으로 Compose의 논리 크기·density를 분리해 맞춰. 탭별 source offset은 고정해 선택 때 무늬가 미끄러지지 않게 해. 원본은 seamless 보장이 없어 단순 반복 금지, 큰 화면에서 crop 범위를 넘으면 등방 확대 등 표시 정책과 결 크기를 재검증해야 해. 아래 접힘에서만 결을 압축하고 별도 fold-light와 코드 접촉 그림자로 곡면을 표현해. 글자는 Compose Text로 얹고 표면·명암·문자 렌더링을 분리해. `drawWithCache`/공유 decode를 활용하되 선택마다 비트맵을 다시 만들지 않아. 768² ARGB 약2.25MiB + 명암 약48KiB(합계 약2.30MiB, GPU/중간 버퍼 제외), encoded 두 PNG 합476,139B. 최종 APK 증가량/실기기 비용은 미측정.
- **현재 코드·변경 경계:** `EditorBottomTabBar.kt:139`의 기존 기능줄 표현을 D2 텍스트형으로 바꾸고, 필요하면 `EditorCanvasLabel.kt` 하나에 재질 그리기/기능바 전용 동작 줄이기 처리를 분리해. `DetailScreen.kt:7038`의 유일한 호출을 `:6301` 상단 행동바·구분선 아래로 옮겨. labels 7개 순서·Pager currentPage·controlsEnabled·탭 콜백은 그대로 연결해. 아이콘 표시/decode 경로만 이번 텍스트형에서 제외하고 기존 오림 이미지 파일은 보존해. 하단의 `EditorSubcategoryNavBar`/`DoodleStationeryTray`는 위치·상태·내용을 유지해. `DoodleDetailScreen.kt`, `DoodleStationeryTray.kt`, 낙서 렌더러·데이터 경로는 수정 대상이 아니야.
- **실측 배치 계획:** 현재 `DetailScreen.kt:2581` 위 Spacer **64dp**, `:6288/6290` 스크롤 하단 Spacer **152/96dp**, `:7060` 상단 Snackbar **56dp**를 재확인했어. 상단은 행동바+구분선+기능줄(하강 여유 포함)의 실측 높이+기존7dp 간격, 하단은 남은 도크 실측 높이에 맞춰 계산하고 위 Snackbar는 상단 전체 높이 아래로 배치해. 하단 Snackbar의 editorDockHeightPx 연동은 유지해. 엽서 기존 `fillMaxWidth(.8f)`·부모 좌우20dp를 그대로 두므로 390dp 논리폭에서는280dp가 되지만 브라우저390px/실기기390px를 그 dp와 같다고 주장하지 않아. `MainActivity.kt:170` NavHost가 이미 safeDrawingPadding을 적용해 top 시스템 인셋 중복 추가 금지, 하단 navigationBarsPadding/IME 중복 여부도 구현 때 확인해. 작은 화면의 편집 패널 감소는 재검증 대상, 엽서 축소로 해결하지 않아.
- **선택·접근성 계획:** 선택 원천은 기존 Pager 상태 하나. 비선택은 목업의 약.93 밝기, 선택은 기본 밝기+접촉 그림자+시각 라벨 하강으로 구분해(전체 alpha만 낮춰 비치게 만들지 않음). 클릭 영역은 고정하고 그림만 움직여. 4 CSS px는 라벨 높이 약54.3px의7.4%를 출발점으로 실제 라벨 높이에서 환산해 약4dp를 검토할 뿐, 기계적으로4dp 확정하지 않아. 애니메이션은 목업160ms를 출발점으로, 시스템 동작 줄이기는 보간 없이 최종 위치/명암 즉시 적용해. 기존 `rememberSystemReducedMotion`은 remember 최초 값만 읽으므로 기능바에는 `GalleryMemoryScalePage`의 resume/설정 관찰 선례를 참고해 0배율 변경도 반영하고 다른 도구의 helper는 수정하지 않아. Row selectableGroup + 각 칸 selectable(selected, enabled, Role.Tab), 기능명/선택/비활성 전달·장식 중복 낭독 방지·논리순서/키보드 확인. hit 영역은48×48dp 목표, 전체 안전폭을7등분하고 기존 .92 축소폭을 그대로 적용하지 않아. 가용폭336dp 미만이면7칸×48dp를 한 줄에 둘 수 없으므로 겹치는 hit영역이나 미승인 스크롤/2행으로 숨기지 않고 별도 제품 판단을 받아.
- **큰 글꼴·검증 경계:** 현재 앱11sp·한 줄 ellipsis, 목업은12 CSS px 기본/15.3px 확대 상한이라는 차이를 확인했어. CSS px를 sp로 자동 치환하지 않고 기존 앱 타이포그래피를 기준으로 비교해. 목업130% 상한은 해결 완료가 아니며 Android에 새 상한으로 이식하지 않아. 무제한 fontScale에서 세 글자/48dp 조건이 충돌할 수 있어 줄바꿈·높이 증가·다른 배치의 최종 정책은 별도 검토/승인 대상으로 남겨. 현재 150/200% 성공은 목업 상한 안의 결과일 뿐이야. 승인 후 테스트는 `EditorBottomTabBarStructureTest`의 오림 전제와 `EditorSubcategoryNavBarStructureTest`의 작업대 직후 같은 도크 전제를 새 상단/하단 분리 의미로 갱신하되 labels/Pager/상태 보존을 유지해. 신규 재질 crop·선택·semantics 검증과 전체 JVM/Debug APK/instrumentation 컴파일을 계획하고 실제 instrumentation/설치는 별도 승인 경계야. 테스트 의미/범위가 바뀌면 최종 검증 후 TEST-COVERAGE-MAP 최소 갱신. 이번 계획 단계에서는 앱 빌드/테스트 불필요·실행 안 함, 실사용 instrumentation/새CI/실기기 QA 미실행. 실제 결·무아레·글자 대비·저장/공유/예전 점선 QA는 미검증 유지.

## STOP 2 제작·검증 기록 (보존)

- **승인·범위:** 수동 표준 모드, 패코(Codex). 사용자가 STOP 1 뒤 B·C(내장 이미지 생성·표면/명암 분리·기존 연구 폴더 비교 목업·자동 검증)를 승인했어. 서버·Android 구현·설치·commit·push·PR은 미승인·미실행. 다른 작업자 위임 없음.
- **Git:** `feature/day153-toolbar-top-study`, HEAD `94b37c16c406bd3da1df7d68f43c6a108a8e64ad`. 시작부터 있던 HANDOFF 19줄 추가와 미추적 연구를 보존했어. 연구 폴더는 계속 미추적, staged 없음. 무관한 worktree·미추적 자료 정리 없음.
- **실제 생성:** 내장 `image_gen.imagegen` 2회 호출·2회 성공. 글자·접힘·봉제 없는 캔버스 표면 A(촘촘한 가는 실)·B(굵기/교차가 더 선명한 실). `docs/ai/mockups/day153-toolbar-top-study/originals/material154/canvas-{a,b}.png` 각 1254×1254, 생성 원본 그대로 보존. 전체 프롬프트·호출 결과는 `material-generation.json`, 원본/후처리 SHA·치수는 `material-assets.json`.
- **후처리·표시:** `build-materials.cjs`가 sharp로 저주파 조명 편차를 줄이고 두 표면을 같은 평균색(#E4DAC6)·명암 폭으로 맞춰 `assets/material154/canvas-{a,b}.png` 768×768 생성. `fold-light.png` 64×192 투명 명암층 별도(697B). `material154.css`에서 하단 5px 결의 세로 압축·완만한 접힘 명암·라벨 뒤 접촉 그림자 조합. 기존 단단한 안쪽 테두리는 개선 후보에서 제거. 생성 글자 없음. 종이 파우치/다른 종이 자원 재사용 없음. C안은 제작하지 않았어.
- **비교 목업:** 기존 `study.css`·`study.js`·기준 D2 캔버스는 바이트 그대로야. `index.html`에 독립 재질 선택과 3배 확대 영역 추가, `material154.js`가 기존 D2 텍스트형을 선택해 재질만 전환해. 일곱 기능/명암+4px 하강/기존 글꼴·하단 도구 유지, 390×844 엽서 폭 280px 확인. `index.html?material=a` 또는 `?material=b`로 해당 비교 시작 가능. 확대는 비교 보조이고 판정은 전체 화면 우선.
- **검증 — 로컬 자동검증 실행:** 재질 구현 후 기존 `verify.cjs` **422/422**, 신규 `verify-materials.cjs` **290/290** 통과. 설치된 Chrome headless·file URL·서버 없음. 360/390/412px × 기준/A/B × DPR 1/2/3, 일곱 기능, 구조·글꼴·엽서·하단 치수 동일, 자원 로드, 선택 4px/명암, Reduced Motion, 기존 글꼴 확대 제한 유지 확인. 런타임/리소스 오류·외부 HTTP 요청 0. 초기 신규 검사 12건은 텍스트형의 기존 +1px 규칙을 빼고 기대한 fixture 오류였어(14.3 → 실제 15.3px로 바로잡음, 제품 글꼴 수정 없음). 기존 검사 본문/assertion은 유지하고 출력 경로만 `RESEARCH_RESULTS`로 분리해 기존 캡처/결과 덮어쓰기를 피했어. 결과 `material-regression.json`·`material-verification.json`, 비교 이미지는 `material154-results/`. 그 뒤 확대 영역만 현재 폭·글꼴과 동기화했고 360/390/412 × 기본/200%의 6조건에서 실제 화면과 확대의 폭·글꼴 일치와 오류 0을 별도 확인했어(전체 화면에는 영향 없음). 최종 JS 구문 검사·`git diff --check` 통과.
- **시각 확인·제안:** 전체 화면·3배·폭별·DPR별 합성 비교를 직접 확인했어. A는 조용하지만 저밀도에서 잔결이 거칠어지고 고밀도에서 부드러워지는 차이가 있어. B는 작은 라벨에서도 실 교차가 더 남아 직물 식별성 기준 추천이야. 큰 줄무늬 무아레는 비교 이미지에서 두드러지지 않았지만 모든 실제 화면/브라우저에서 없음은 보장하지 않아. 하단 접힘은 이전의 단단한 테두리보다 부드럽게 읽히나 사용자의 감각 승인은 아직이야.
- **보호:** SAFE 과거 기준 38/38, 기존 필기구 생성 원본 8/8·신규 4/4 일치. 이번 수정 전 관찰한 앱 추적 파일·기존 관련 연구/원본·상단 기존 캡처 등의 스냅샷 **535/535** 유지(`material-preservation.json`). 이는 과거 48개 기준을 복원한 것이 아니며 **기존 보호 48/48은 과거 기준 파일 미확보로 재검증 불가**야. 기존 상단 캡처 43개·43,470,339B 보존, Git 포함은 별도 사용자 승인 대상. 앱 코드·리소스·낙서·Room·저장 형식 변경 없음.
- **독립 검증 상태:** 앱 JVM/APK 빌드 불필요(앱 무변경), 실사용 instrumentation 미실행(CONDITIONAL/FORBIDDEN은 격리 환경 없어 실행 불가), 새 GitHub Actions CI 미실행, 실기기 감각 QA 미실행. 서버 미실행·TCP 8150/8151 LISTEN 없음. 큰 글꼴 130% 상한은 기존 미해결 상태 유지. 실제 모바일 질감/무아레/터치감, Android 표시·메모리/성능은 미검증.
- **다음 경계:** 사용자에게 기준/A/B 최종 재질 선택을 받아. 선택 후 자원 확정·Android 구현 계획(STOP 3)까지만 다음 승인 범위에 맞춰 진행해. 현재는 Android 수정 금지. 후보 한 장을 ARGB로 decode하면 약 2.25MiB(768²×4)이며 연구 PNG는 A 500,644B/B 475,442B야. 최종 Android 적용 시 선택 표면 한 장+별도 명암층을 검토하되 앱 크기·실기기 비용은 아직 측정하지 않았어. 신규 Markdown 생성 없음.

---

# HANDOFF — 2026-12-05 153일차 추가: 메인 기능바 상단 이동 장기 연구 목업 (사용자 디자인 선택 대기 · STOP)

- **승인·범위:** 수동 표준 모드, 피코. 기존 연구 확인·연구 브랜치·HTML/CSS/JS 목업·연구 자원·브라우저 검증만 승인. 실제 Android 기능바 구현, 낙서·다른 기능 색 선택 UI 수정, 글리터 펜, 앱 설치, 모바일 서버, commit·push·PR·병합은 **미승인·미실행**. 앱 코드·테스트·리소스 무변경(Room schema 20 그대로).
- **시작 상태:** main `94b37c1` = origin/main, 작업트리 추적 변경 없음, 훅 활성. 아래 기존 항목의 "모바일 목업 서버 8150 실행 중"은 시작 시 실측으로 **LISTEN 없음**(이미 꺼져 있었음, 이번에 켜지 않음).
- **산출물(신규 폴더, 기존 `day153-toolbar-layout/`은 한 바이트도 안 건드림):** `docs/ai/mockups/day153-toolbar-top-study/` — `index.html`·`study.css`·`study.js`, `prepare-assets.cjs`(앱 원본에서 종이 띠 2장·빠끔 얼굴 1장을 앱과 같은 영역·색 행렬로 가공, 필기구 base/mask/shade를 `tool-art.js` data URI로 원본 그대로 묶음 — file:// 에서 canvas 잉크 합성을 하려고), `asset-sources.json`(원본 sha256), `verify.cjs`, `verification.json`, `measurements.json`, `captures/`(검증 캡처 35장 약 30MB — 이전 관례대로 커밋 대상에서 빼는 것을 권장). 오림 아이콘·종이는 기존 폴더 자산을 상대경로로 재사용.
- **기존 목업 대비 바로잡은 것:** 기준안을 실제 코드대로 다시 맞춤 — 상단 행동바 6버튼(더보기 포함), 엽서는 고정·패널만 스크롤, 하단 도크는 오버레이, 세부 선택줄 = 종이 띠 + 빠끔 얼굴(건너가기 300+90ms/칸), 사진 패널 = 레이아웃 4종 세로 목록(우표·폴라로이드·테이프 필름·편지지, 기존 목업의 "한 장/두 장/네 장"은 추측이었음), 배경 12색·패턴 9종, 스티커·테이프·도장 = 미리보기 56 + 추가 → 조준(취소/붙이기 등), 도장 최대 2개. 낙서는 153일차 최종: 외곽선·도구명 없는 작업대, 색 라벨 없음, 9색 잉크 그라데이션 바(끄는 동안 미리보기·놓을 때 작업대 재칠), 굵기 견본 3칸(렌더러 굵기·형광펜 18° 펜촉·점선 대시·연필 결 타일 계산 이식), P2·C1 앱 원본 이미지 + `compositeDoodleToolInk` 이식.
- **시안:** D1 컷 직조 라벨(낱장, 안단 박음질, 열 절단 끝), D2 접힘 고리 라벨(맞붙은 한 줄 띠, 가장 낮음), E1 레일 + 불독 집게, E2 철사 줄 + 소형 스프링 집게(감열지 톱니). 각각 아이콘형/텍스트형 × 선택 표현(명암+내려옴 / 명암만 / 내려옴만, D 4px·E 5px·160ms, Reduced Motion 시 즉시). 큰 글꼴에서 상단 이름은 130%로 상한(제안 사항). 크게 보기(Esc), 영역 표시, 5시안 실측 비교표·막대.
- **실측 요지(390×844, 브라우저 px):** 기준안 하단 141(사진)/245(낙서), 상단안은 하단 80/184로 61 줄지만 상단 기능줄이 아이콘형 68~78·텍스트형 54~64 → 엽서 위치 88 → 142~166(54~78 아래로), 엽서 크기 그대로, 엽서 아래 보이는 패널 높이는 기준 대비 −17~+7(D2 텍스트형만 +7). 즉 **상단 이동은 편집 공간을 늘리지 않고 시선 순서를 바꾸는 선택**. 기준안은 360 150%·모든 폭 200%에서 "스티커·테이프"가 한 줄 말줄임(브라우저 모델, 실기기 미확인).
- **검증:** `verify.cjs`(설치된 Chrome headless·file URL·서버 없음) **341/341 통과·오류 0·외부 요청 0**. 360/390/412 × 5시안 × 표현 × 7기능, 선택 표현 12종, 키보드(화살표·Home/End·roving tabindex), 낙서 정책(재터치 내려놓기·드래그 중 작업대 미재칠·키보드 슬라이더·연필 시 바 비활성·탭 왕복 유지), 조준 취소·세부 선택 유지, Reduced Motion(시스템·수동), 큰 글꼴 150/200%, 크게 보기 축척. 실제 TalkBack·Android dp·실기기는 미검증.
- **추천(사용자 결정 대기):** D2 텍스트형 + 명암+내려옴. 이유는 대화 완료보고에 상세. 아이콘을 꼭 유지하려면 D2 아이콘형(패널 −7).
- **실제 구현 시 예상 범위(미승인):** `EditorBottomTabBar`를 상단용으로 바꾸거나 새 컴포저블(선택 semantics 현재 없음 → Role.Tab/selected 추가 필요), `DetailScreen`에서 도크 Box → 상단바 아래로 이동, 엽서 Spacer 64dp에 기능줄 높이 반영, 스크롤 하단 여백 96/152dp 재계산, 위쪽 SnackbarHost `padding(top = 56.dp)` 조정, 큰 글꼴 상한 방식 결정, 직조/집게 질감은 drawBehind 또는 작은 타일 자원. Pager·currentPage·조준 취소·세부 선택 상태·낙서 상태·저장·Room은 변경 불필요로 봄(구현 시 재확인).
- **Git:** 브랜치 `feature/day153-toolbar-top-study`(main `94b37c1`에서 생성), 이 HANDOFF 수정 + 신규 폴더 미추적, stage·commit·push 미승인·미실행. 기존 미추적 보호 자료 무변경.
- **후속(같은 날): D2 우선 후보 → 재질 보강 연구.** 사용자가 D2 접힘 고리 구조를 우선 후보로 보고 재질만 우편가방 무광 캔버스 천으로 보강 요청. 기존 D2는 비교용으로 그대로 두고 시안 **"D2 캔버스"(`d2c`)**를 추가했어(구조·치수 = D2 클래스 그대로 재사용, 재질 CSS만 `.canvas`로 덮음). 재질 = 3px 평직 결(아주 옅게) + SVG fractalNoise 가로 씨실 결(짧고 곧게) + 넓은 바램 얼룩, 새틴 광택 없음, 양옆 짜인 띠 2px, 아래 접힘 그늘 얕게, 이름은 곱하기 합성 잉크 인쇄(600, 선택 700). 안단 박음질은 한 줄로 옅게 줄임. 과정에서 바램 얼룩이 그라데이션 2개라 `background-size` 목록이 밀려 세로 띠가 생긴 것을 찾아 고쳤어. 사용자가 함께 요청한 "태그 밖 작은 기능명 제거"는 이 목업에 해당 요소가 원래 없었음(폰 환경으로 띄워 확인) — 대신 "모든 상단 시안에서 이름은 태그 안에만, 접근성 이름 '○○ 편집' 유지" 검사를 추가했어. 검증 **422/422 통과·오류 0**(D2 캔버스가 D2와 기능줄 높이·태그 높이 같음 포함). 비교 자료: `captures/comparison-d2-material.png`(기존 D2 vs 캔버스, 텍스트·아이콘, 3배), `captures/d2c-text-photo-390@3x.png`·`d2c-icons-photo-390@3x.png`. 앱 구현·다른 시안 수정·Git 작업 없음.
- **모바일 목업 서버:** 사용자 승인으로 켰다가(저장소 밖 임시 Node 서버, Wi-Fi 내부 IPv4 TCP 8150, 목업 폴더 html/css/js/json/png + 기존 아이콘 png만, 쓰기 405) 사용자 지시로 **종료**. 끄기 전 PID·명령줄·8150 소유를 확인했고, 종료 뒤 프로세스 없음·8150 LISTEN 없음 확인. 방화벽 변경 없음.
- **디자인 결정(사용자 "좋아 이대로"):** 상단 메인 기능바 = **D2 캔버스(접힘 고리 라벨 + 우편가방 무광 캔버스 천)**, 직전 보고의 권장대로 **텍스트형**, 선택 = **명암 + 4px 내려옴**. 아이콘형은 비교용으로만 목업에 남김.
- **다음:** 사용자 지시로 이번 작업은 "목업·디자인 확정"까지만으로 종료. 실제 Compose 구현은 미착수. 구현 범위(상단 기능줄 컴포저블·DetailScreen 배치 이동·여백 재계산·선택 semantics·질감 타일 자원 1장·큰 글꼴 처리)에 대한 착수 승인과 Git 범위 확인 후 진행.

---

# HANDOFF — 2026-12-05 153일차 실기기 QA 후속: 작업대 정리 · 굵기 견본 · 점선 대시 · 잉크 그라데이션 바 (사용자 만족 · PR 진행)

- **승인·진행:** 수동 표준 모드, 피코. 사용자가 P2·C1 Debug APK 실기기 설치(데이터 보존 `install -r`)와 모바일 목업 서버를 승인했고, 실기기 확인 중 아래 수정을 직접 요청했어. 각 수정마다 전체 JVM·Debug APK 확인 뒤 같은 기기(SM-S936N, 승인된 실사용 기기)에 `install -r`로 다시 설치했고, 매번 처음 설치 시각이 그대로라 앱 삭제·데이터 초기화 없이 업데이트됐어. 사용자가 최종 결과에 "완전 만족"이라고 했고 commit·push와 이후 절차(PR·CI)를 승인했어. **main 병합은 별도 승인 대기.**
- **QA 후속 수정(사용자 요청 순서):**
  1. 작업대 뒷판 1dp 외곽선 제거("선으로 둘러싼 상자" 느낌). 앞판(펜 상자)은 유지. 작업대 아래 도구명 글자 줄 제거(이름은 접근성 설명으로만 남음). — `DoodleStationeryTray.kt`
  2. 낙서 패널 "색상" 라벨 제거·색 선택을 위로 올려 스크롤 없이 굵기까지 보이게 함(위 여백 14+8 → 2dp, 색↔굵기 16 → 10dp). "연필은 흑연색" 라벨 문구도 함께 없어지고, 연필 선택 시 색 선택이 흐려지는 것으로 알림. — `DoodleDetailScreen.kt`
  3. 굵기 슬라이더 → **획 견본 3칸**(가늘게·보통·굵게, 글자 없음, 선택은 아래 금색 점). 견본은 가로 직선 한 획을 엽서와 같은 `PostcardRenderSpec.drawDoodleStrokes`로, 집은 필기구·잉크로, `targetSize = 화면 속 엽서 폭`으로 그려 실제 굵기와 같음(지우개는 회색 띠, 안 집으면 펜). 처음엔 S자 물결이었는데 사용자 요청으로 직선으로 바꿈. — `DoodleDetailScreen.kt`, `DetailScreen.kt`(`previewTool`·`postcardWidthPx` 전달 2줄)
  4. **점선 = 펜으로 끊어 그은 짧은 대시**: 이전엔 길이 0.1 + Cap.ROUND로 굵기만 한 동그란 점(간격 2.2배)이었어. 이제 굵기 = 펜의 0.6배(`DOTTED_WIDTH_FACTOR`, `renderWidth`에 들어가 지우개 판정도 같이 따라감), 보이는 조각 = 굵기×3·간격 = 굵기×1.5(`dottedDashIntervals`가 둥근 끝 보정). 사용자 선택으로 **기존 엽서의 점선도 새 모양으로 보임**(렌더 상수, 저장값·Room 무변경). 화면·저장/공유 exporter·굵기 견본이 같은 렌더러. — `PostcardRenderSpec.kt`, `DoodleStroke.kt`
  5. 색 동그라미 6개 → **가로 잉크 그라데이션 바(연속 선택)**: 검·흰·빨(#B33A32)·주·노·초·파·남(#30415F)·보 잉크톤 9개 정지점을 같은 간격 sRGB 선형 보간. 높이 12dp 띠·터치 40dp, 손잡이 = 아이보리 테두리+현재 색. 끄는 동안 손잡이·굵기 견본만 바뀌고 손을 뗄 때(또는 탭) `onColorSelected`로 확정해 작업대 필기구를 그때 한 번만 다시 칠함. 연필 선택 시 비활성. 접근성: "잉크 색" 진행값·setProgress. — 신규 `DoodleInkGradientBar.kt`
- **이미지 자원:** 늘지 않음. 앱은 원래 필기구마다 기본 이미지 1장(+마스크·명암층)에 고른 잉크를 실행 중 합성하는 구조라 연속 색도 자원 추가가 필요 없어. 색별 PNG는 연구 목업 폴더에만 있어.
- **데이터·호환:** Room schema 20·저장 형식 무변경. 획 색은 원래 ARGB 하나로 저장돼 임의 색도 그대로 저장·복원됨. 예전 세피아(#704E38)·초록(#365C4A) 획은 원래 색 그대로 보이지만 새 바에 같은 색 정지점은 없어(가장 가까운 지점으로 손잡이 위치만 잡음). 도장과 공유하는 `sealInkColors`는 손대지 않아 도장 색은 그대로야.
- **검증(로컬 실행):** 최종 전체 JVM XML **1448/1448·162 suites·실패/오류/skip 0**(152일차 1437 + C1 2 + 굵기 견본 3 + 점선 1 + 그라데이션 바 5; 점선 굵기 기존 테스트 1건은 의도한 규칙 변경으로 수정). 최종 Debug APK 빌드·`compileDebugAndroidTestKotlin` 실제 실행 성공. instrumentation 21건/8파일 무변경·미실행(CONDITIONAL/FORBIDDEN은 격리 환경 없음). TEST-COVERAGE-MAP 153일차 절 갱신.
- **실기기 QA(사용자 확인):** P2·C1 외형, 작업대 정리, 스크롤 없이 굵기 보임, 견본 직선, 점선 펜 느낌, 그라데이션 바 모두 사용자 확인·만족. 저장·공유 결과의 별도 점검과 예전 점선 엽서의 새 모양 확인은 사용자 보고에 따로 언급되지 않아 **미확인**으로 둬. 성능(첫 로딩·메모리·프레임), 큰 시스템 글꼴, TalkBack 발화는 미측정이야.
- **모바일 목업 서버:** 저장소 밖 임시 폴더의 Node 서버 1개가 Wi-Fi 내부 IPv4 **TCP 8150**에서 실행 중(8151 미사용). 제공 범위는 `day153-pencil-appearance/`·`day153-toolbar-layout/`의 html/css/js/json/png/webp와 두 목업이 참조하는 `day151-doodle-stationery/assets/b_eraser.webp` 1개뿐, 루트 302, 그 밖·상위 경로 404, 쓰기 405, `no-store`. 방화벽·외부 터널 변경 없음. 기능바 D/E 검토가 끝나 종료 지시를 받으면 PID·명령·포트 소유를 다시 확인한 뒤 그 서버만 끄고 8150 LISTEN 해제를 확인해.
- **아직 결정 안 된 것:** 상단 기능바 기준안·D·E와 아이콘형·텍스트형 선택(목업 C1 통일 완료, 실제 Android 구현 없음).
- **후속 후보(기록만, 승인 아님):**
  - **다른 기능의 색 선택도 이번 잉크 그라데이션 바 방식으로 바꾸는 것을 검토할 수 있어**(사용자 요청 기록). 색 선택 UI가 있는 곳: 텍스트 스티커(`TextStickerDetailScreen.kt`), 라벨(`LabelStickerDetailScreen.kt`), 마스킹테이프(`MaskingTapeDetailScreen.kt`), 도장(`PostcardSealDetailScreen.kt`), 배경(`PostcardBackgroundPicker.kt`, 정사각 색 선택판은 그대로 둘지 따로 판단). 기능마다 정지점(잉크톤/종이톤)·흰색 허용 여부(도장은 흰 잉크를 신규 선택에서 뺀 이유가 있음)·저장값 호환·작업대/미리보기 재합성 비용을 먼저 조사해. 다른 꾸미기 영역으로 옮기는 건 새 문법 확정이라 영역별 정적 형태 승인부터 진행해.
  - 젤리롤 같은 글리터 펜(반짝이 잉크·펜 일러스트·저장 질감).
  - 기능바 D/E 선택 뒤 실제 구현.
- **Git:** 브랜치 `feature/day153-pencil-art-toolbar-study`(main `cf0d343`에서 생성). 이 HANDOFF는 commit 전 작성이야. 포함: 앱 코드 6(`DoodleStationeryTray.kt`·`DoodleDetailScreen.kt`·신규 `DoodleInkGradientBar.kt`·`DetailScreen.kt`·`PostcardRenderSpec.kt`·`DoodleStroke.kt`), 테스트 4(`DoodleStationeryTrayTest`·신규 `DoodleWidthPreviewTest`·신규 `DoodleInkGradientBarTest`·`DoodleStrokeTest`), drawable 4, 연구 폴더 2(`day153-pencil-appearance/` 57파일 — 테스트가 C1·P2 원본을 읽음, `day153-toolbar-layout/` 16파일; 검증 캡처 PNG 36개(약 19MB)는 사용자 지시로 커밋에서 빼고 로컬에만 보존 — 목업 페이지는 캡처를 불러오지 않음), HANDOFF·TEST-COVERAGE-MAP. 기존 미추적 보호 자료는 stage하지 않아. PR 번호·최종 SHA·CI 결과는 대화 완료보고에 남겨.

---

# HANDOFF — 2026-12-05 153일차 마감 정정: 최종 P2·C1 앱 반영 · 기능바 목업 통일 (사용자 디자인 검토·실기기 설치 승인 대기)

- **최종 외형:** 연필 **P2 천연 목재**, 색연필 **C1 전체 도장형**. 선택 경위: P2·C2 선택(STOP 3 비교) → C1 변경 → 다시 C2 지정(패코가 이 시점에 앱에 C2 반영) → 사용자 최종 정정으로 **C1 확정**. P1·P2·C1·C2 원본과 후처리·6색 합성 자료는 모두 보존했고, C2 연구 자원 해시도 변경 전과 같아.
- **작업 분담·중단 경위:** 패코(Codex)가 앱 C2 반영·D/E 목업까지 마친 뒤 사용량 한도로 멈췄어. 피코(Claude Code)가 읽기 전용 조사로 상태를 확인한 뒤 사용자 승인으로 이어받았어. 이 조사에서 확인한 불일치: 패코 기록은 C2를 최종이라고 했지만 작업대 비교 목업(`tray-comparison.*`)은 C1 변경 때 바뀐 그대로 C1이었고, 기능바 목업은 C2를 참조했어.
- **Android 실제 반영(미커밋):** `drawable-nodpi/doodle_tool_colored_pencil.webp`·`_mask.png`·`_shade.png` 3개를 `day153-pencil-appearance/assets/c1.webp`·`c1-mask.png`·`c1-shade.png` 복사본으로 교체(바이트 동일). 파일 이름과 `DoodleStationeryArt.Image(DoodleToolImageArt(base, mask, shade))` 연결은 그대로야. 연필 P2(`doodle_tool_pencil.webp`)와 펜·형광펜·점선·지우개 4종은 무변경. `DoodleStationeryTray.kt` 주석의 C2 → C1 1줄 정정. C1 표시 폭은 112×49/640 = 8.575dp(계산값). 작업대 148·기준선 17·앞판 30·상승 17·240ms·선택 정책·획 렌더러·Room schema 20·저장 형식은 diff 없음. 디버그 APK 안의 색연필 3개 자원도 C1 파일 크기(25,532/3,511/21,752 B)와 일치해.
- **테스트(기존 신규 2건을 C1 기준으로 수정):** `pencilResources_matchApprovedP2C1_andUseExistingImagePath`(4자원 바이트·연결), `realC1Mask_sixColorsTintCoreAndWholeBody_preservingShavedWoodAndShade`(6색에서 심과 몸통 4개 높이 중앙이 모두 바뀌고 6색 구분, 깎인 목재 = 마스크 밖 픽셀 불변, 흰 심 밝음·검정 심 어두움, 몸통 가장자리·중앙 명암 차이 유지). C2의 "색 띠" 검사는 C1의 "몸통 전체 도장" 검사로 바꿨어.
- **기능바 목업 외형 통일:** `day153-toolbar-layout/study.js`의 색연필 이미지 참조 2곳(c2 → c1)과 비율(50/640 → 49/640), `verify.cjs`의 C2 확인 2곳만 C1으로 바꿨어. 기준안·D 직조 라벨·E 주문서 집게 레이아웃·아이콘/텍스트형·기능 전환·선택 상태는 손대지 않았어. 재검증 뒤 색연필이 보이는 캡처 11장(기준·D·E 각각 390 낙서 아이콘/텍스트 2장과 360 큰 글꼴 1장, 아이콘/텍스트 비교 2장)이 갱신됐고 사진 화면 캡처 6장은 바이트 그대로야. `measurements.json`은 이전과 완전히 같아(높이·엽서 위치 판단 그대로). 작업대 비교 목업은 이미 C1이라 수정하지 않았어. D/E 최종 선택은 아직이고 실제 Android 기능바 구현은 안 했어.
- **이번 검증(피코, 로컬 실행):**
  - Gradle 9.9.1/Zulu 17 `--offline`: 대상 클래스 9/9 통과 뒤 전체 `testDebugUnitTest assembleDebug :app:compileDebugAndroidTestKotlin --rerun assembleDebugAndroidTest` **BUILD SUCCESSFUL**. 전체 JVM XML **1439/1439·160 suites·실패/오류/skip 0**(이번 실행, 이전 패코 1439는 C2 기준이었어). `testDebugUnitTest`·`packageDebug`·`assembleDebug` 실제 실행, `compileDebugAndroidTestKotlin` `--rerun`으로 실제 실행(컴파일만), `packageDebugAndroidTest`·`assembleDebugAndroidTest`는 입력이 같아 UP-TO-DATE. 리소스 병합은 직전 대상 클래스 실행에서 처리돼 전체 실행에선 UP-TO-DATE였어.
  - 기능바 목업 `verify.cjs`(headless Chrome·file URL·서버 없음) **198/198 통과·오류 0·외부 요청 0**(이번 실행, 이전 198은 C2 기준).
  - 보호 해시: SAFE 38/38, 기존 보호 48/48, 151일차 생성 원본 8/8, 153일차 생성 원본 4/4 일치. 151/152일차 추적 연구 71개 변경 0. `git diff --check` 통과. TCP 8150/8151 항목 없음. 설치·instrumentation 실행·새 CI·모바일 서버 없음.
- **사용자 검토 자료:** `docs/ai/mockups/day153-pencil-appearance/tray-states.png`·`tray-six-colors.png`·`tray-mobile-390.png`(C1 작업대), `docs/ai/mockups/day153-toolbar-layout/index.html`(기준·D·E), `comparison-icons.png`·`comparison-text.png`, Debug APK `app/build/outputs/apk/debug/app-debug.apk`(빌드 산출물, 미설치).
- **실기기 QA 필요(미실행):** C1 6색(특히 흰색) 식별성, P2·C1 가는 몸통 체감, 수납 시 앞판 가림·선택 17 상승·재터치 해제·빠른 교체, 큰 시스템 글꼴, 실제 그리기 색이 선택 잉크와 일치, 저장·공유 결과와 기존 엽서 회귀. 설치(`adb install -r`)는 별도 승인 뒤에만.
- **미검증·위험:** C1·C2 가공 파일(WebP·마스크·6색 합성)은 파일 단위 기준 해시가 없어(보고서에는 픽셀 해시만) 원본 해시만 확인했어. 과거 연구 53개 해시, 첫 로딩·메모리·프레임 성능, 구버전 앱 재저장 시 신규 도구 유실, CONDITIONAL/FORBIDDEN instrumentation(격리 환경 없음)은 그대로 미검증이야.
- **후속 연구 후보(기록만):** 젤리롤 같은 글리터 펜(반짝이 잉크·펜 일러스트·저장 질감). 오늘은 조사·이미지 제작·렌더러 구현을 하지 않았어.
- **Git:** 브랜치 `feature/day153-pencil-art-toolbar-study`, HEAD `cf0d343`(= main = origin/main). 작업트리 미커밋(추적 변경: `DoodleStationeryTray.kt`·`DoodleStationeryTrayTest.kt`·`HANDOFF.md`·`TEST-COVERAGE-MAP.md`, 미추적: drawable 4개·`day153-pencil-appearance/`·`day153-toolbar-layout/`). stage·commit·push·PR·병합은 미승인·미실행.
- **다음:** 사용자 디자인 검토(D/E 선택 포함)와 실기기 설치 승인 → 실기기 QA → 1단계 Git 승인. 기존 미추적 보호 자료는 stage 대상이 아니야.

---

# HANDOFF — 2026-12-05 153일차 후속: D/E 디자인 비교 완료 · Android 작업 피코 인계

> **정정(같은 날 피코, 이후 기록):** 이 항목의 "C2 최종 지정"은 뒤이은 사용자 정정으로 **C1 전체 도장형이 최종**이 됐어. 앱·기능바 목업의 실제 반영 상태는 맨 위 항목을 기준으로 봐. 이 항목은 당시 패코 기록으로 보존해.

- **현재 지시·STOP:** 사용자가 후속 지시에서 P2 천연 목재 연필·C2 부분 도장 색연필을 다시 최종 지정했어(앞선 P2·C1 선택보다 최신). 앱 반영과 디자인 목업을 승인한 뒤 사용량을 고려해 Android 작업은 피코로 이관, 패코는 디자인 연구만 마감하도록 변경했어. 분담 변경 뒤 앱 추가 수정 없음. **최종 상태: 디자인 비교 목업 완료 및 사용자 선택 대기 — STOP.** 설치·기능바 실제 Compose·커밋/푸시/PR/병합·모바일 서버는 미승인·미실행이야.
- **Git·보존된 앱 작업:** `feature/day153-pencil-art-toolbar-study`, HEAD `cf0d3430f70af48fd014afb9bba73dc3292a2ab0`(시작 시 GitHub main과 일치). 브랜치는 승인 뒤 생성. 기존 미커밋 HANDOFF·연구 자료와 미추적 자료를 보존했어. 분담 변경 전에 이미 `DoodleStationeryTray.kt`의 P2/C2 연결·임시 Canvas/TemporaryPencil/TemporaryColoredPencil·그리기 helper 제거, drawable 4개 복사, `DoodleStationeryTrayTest.kt`에 2검사 추가까지 완료했어. 이 6개 앱/테스트/자원 파일은 **미커밋 상태로 그대로 인계**해. 피코는 새로 덮어쓰기보다 현재 diff를 먼저 검토해야 해. 선택/모션/renderer/저장/Room/Pager/DetailScreen/EditorBottomTabBar는 수정하지 않았어.
- **피코용 확정 자원:** `docs/ai/mockups/day153-pencil-appearance/assets/`의 `p2.webp`(35×640, 고정 목재·흑연), `c2.webp`(50×640, 기본 이미지), `c2-mask.png`(50×640, 색 띠+심 alpha), `c2-shade.png`(50×640, 재질 명암). `originals/p2.png`·`originals/c2.png`는 보존 원본이며 앱에 원본 대형 이미지를 직접 넣지 않아. 실제 프롬프트는 generation.json, 처리/6색 근거는 asset-report.json·asset-verification.json. 기본 PNG는 동일 폴더 p2.png/c2.png이고 lossless WebP와 보이는 RGB/alpha 동등 검증 완료야.
- **현재 앱 복사 경로:** `app/src/main/res/drawable-nodpi/doodle_tool_pencil.webp`, `doodle_tool_colored_pencil.webp`, `doodle_tool_colored_pencil_mask.png`, `doodle_tool_colored_pencil_shade.png`. 위 4개는 연구 자원과 바이트 동일(신규 JVM 검사로 확인). P2는 `DoodleToolImageArt(base)`만, C2는 `DoodleToolImageArt(base, mask, shade)`를 `DoodleStationeryArt.Image`로 연결했어. 마스크/명암 크기 일치·inScaled=false·기존 compositeDoodleToolInk 경로 유지. C2 흰색을 더 진하게 하거나 띠를 수정하지 않았어.
- **표시 수치·보호값:** 두 도구 높이 112dp, 이미지 비율 유지로 P2 폭 6.125dp/C2 폭 8.75dp. 본체 148dp·하단기준 17dp·앞판 30dp·상승 17dp·240ms·선택없음 초기/재터치 해제·기존 순서 유지. 0.7배는 기존 수치에 반영돼 있으므로 다시 곱하지 않아. 연필 C/농도 0.90/#3B3F45, 색연필 C/0.74, 질감 0.85·512 A8, 형광펜+18°/82%, schema 20·저장 형식·획 시작 속성 고정 무변경.
- **이미 실행한 앱 검증(로컬 실행·성공):** 분담 변경 전에 시작한 Gradle 9.9.1/Zulu17의 `testDebugUnitTest assembleDebug assembleDebugAndroidTest --no-daemon --max-workers=1 --offline --console=plain`이 변경 후 정상 종료했어(BUILD SUCCESSFUL,80 tasks/22 executed). 전체 JVM XML **1439/1439·160 suites, 실패/오류/skip0**. Debug APK 빌드 성공, `compileDebugAndroidTestKotlin` 실제 실행·instrumentation 컴파일 성공. 기기 테스트 실행 아님. 신규 2검사는 4자원 바이트·리소스 연결, 실제 C2 마스크로 6색 심/띠 차이·마스크 밖 목재/아이보리 불변을 보호해. wrapper bat가 저장소에 없어 첫 호출은 도구환경 실패였고 설치돼 있던 같은 Gradle 9.9.1로 검증했어. 새 의존성·버전·빌드설정 변경 없음.
- **피코가 이어 확인할 부분:** Android 추가 수정은 분담 변경 뒤 중단했으므로 `TEST-COVERAGE-MAP.md`의 153일차 갱신은 **아직 안 했어**(JVM 1437→1439·기존 테스트 파일 1개에 2검사 추가; 피코 마감 항목). 소스 @Test 1439/159파일, instrumentation 21/8파일. 설치는 별도 승인 뒤에만. C2 흰색 식별성·P2 가는 몸통·앞판 가림/선택/빠른교체·6색·실제 하드웨어 필터링/큰시스템글꼴·저장/공유 일치·기존엽서 회귀는 실기기 QA 미실행이야. 최초 로딩/메모리/프레임 성능, 구버전 재저장 도구 유실, 과거 연구 53개 해시 미확인 유지. CONDITIONAL/FORBIDDEN instrumentation은 격리 환경이 없어 실행 불가, emulator 미사용.
- **디자인 산출물:** `docs/ai/mockups/day153-toolbar-layout/index.html`·study.css·study.js에 현재 하단 기준안/D 상단 직조/E 상단 주문서집게를 한 시안씩 크게 비교하도록 만들었어. 아이콘 유지/텍스트 중심 전환(D/E),7기능과 순서,7개 편집 패널·하위 선택·상태 유지·조준취소, 하단 P2/C2 6종 작업대·6색·17상승/재터치·240ms를 재현해. 기존 행동바 아래 상단 기능줄, 기존 행동바는 위치 유지·오작동 방지 비활성 표시야. 목업에는 저장·실제 낙서 renderer가 없으며 앱과 연결되지 않아. A/B/C와 글리터 연구는 제작하지 않았어.
- **재사용·표현:** 기존 editor_cutout 7개를 앱과 같은 alpha>16 bbox로 crop하고 기존 종이 texture를 복사했어(asset-sources.json·prepare-assets.cjs). 필기구는 기존 153일차 P2/C2와 151일차 B 자원/색 합성 미리보기를 참조해. 신규 이미지 생성·중복 재질 조사 없음. D는 상단 봉제 띠/박음질/직조/천 끝·선택 4하강, E는 금속레일/소형집게/접힌 종이표·선택 5하강 구조, 흔들림 없음. 메인 선택 140ms·Reduced Motion/키보드 즉시, 작업대 240ms는 보호. 신규 Markdown 없음.
- **디자인 검증(로컬 실행):** `verify.cjs`로 headless Chrome/file URL/서버 없이 **198검사 통과·런타임/리소스 오류 0·외부HTTP요청 0**, verification.json·measurements.json 저장. 360/390/412 폭×기준/D/E×아이콘/텍스트의 7탭,150/200% 글꼴, 키보드 좌우·Home·End 키, 선택정보·조준취소·탭왕복 도구/잉크 유지,6색·P2/C2 자원·17상승·Reduced Motion을 확인했어. 390폭 사진/낙서 화면 12장과 360폭 큰글꼴 3장, 아이콘/텍스트 비교 2장을 직접 시각 확인했어. Android dp·TalkBack 발화·실기기 QA로 확대하지 않아. fontconfig 캐시 권한 경고는 설정 변경 없이 보존했고 한국어 표시 확인했어.
- **측정·판단:** 390×844/낙서/기본글꼴 모델에서 엽서는 모두 280×280. 기준안 상단 0+하단 238=238px(28.2%), D아이콘 72+176=248(29.4%), D텍스트 60+176=236(28.0%), E아이콘 84+176=260(30.8%), E텍스트 72+176=248(29.4%). 공통 행동바 56·상태줄 24·하단시스템 24는 합계에서 제외했고 화면전체 844를 분모로 썼어. 엽서 top은 기준 88→D아이콘 160/D텍스트 148/E아이콘 172/E텍스트 160. **상단 이동은 엽서를 60~84 아래로 밀며 공간 절약을 보장하지 않아.** D텍스트가 현재 가장 조용하고 부담이 적다는 제안, 사용자 선택 아님. E는 집게구조가 선명하나 더 무거워. 큰글꼴/740높이에서는 이름 줄바꿈과 편집영역 세로스크롤이 필요하며 고정엽서와 패널 접근성의 균형은 후속 판단이야(목업은 엽서를 줄이지 않고 스크롤 허용).
- **종료 보호·범위:** SAFE 38/38·기존 보호 48/48·기존 생성원본 8/8·신규 생성원본 4/4 SHA256 일치, 기존 151/152연구 71개와 renderer/data/schema/DetailScreen/EditorBottomTabBar diff 없음. 기존 미추적 자료 보존,`git diff --check` 통과. 현재 새로 추가된 것은 앱 4리소스·연구폴더이며 추적 변경은 작업대/테스트/HANDOFF뿐이야. 설치·instrumentation 실행·새 CI·서버 없음, TCP 8150/8151 항목 없음. 자동 검증 성공은 사용자 QA·설치/Git 승인 아님.
- **후속 메모만:** 젤리롤/글리터 펜·반짝이 잉크·제품 일러스트·저장 질감은 후보로만 남겨. 조사·생성·구현하지 않았어. 다음은 사용자 디자인 선택과 피코의 보존된 Android diff 인수야.

---

# HANDOFF — 2026-12-05 153일차 선택 변경: P2·C1 (STOP 3 앱 교체 승인 대기)

- 사용자가 색연필을 C2에서 **C1 전체 도장형**으로 변경했어. 연필은 P2 유지. 아래 P2·C2 비교는 변경 전 이력이야.
- 기존 `mockups/day153-pencil-appearance/tray-comparison.html`·JS와 검증 스크립트의 이미지 연결·표기·비율을 C1로 바꿨어. 높이112·기준선17·작업대148·앞판30·상승17·240ms·도구 순서와 선택 정책은 그대로야. C1 비율49/640으로 표시 폭은8.575(브라우저px, Android실측 아님). 기존 C1 6색 자원을 재사용하고 생성 원본은 변경하지 않았어.
- 비교 PNG·검증 JSON을 최신 P2·C1로 갱신했고 브라우저35검사 통과·오류0을 확인했어. C1은 몸통 전체와 심이6색으로 연동돼 C2보다 색 식별 면적이 넓어. 실제 앱 교체 예상4자원은 이제 P2기본WebP+C1기본WebP/마스크PNG/명암PNG야. 앱·기능바·서버·Git 변경은 여전히 미승인.

---

# HANDOFF — 2026-12-05 153일차 추가: P2·C2 6종 작업대 비교 (STOP 3 앱 교체 승인 대기)

- **승인·범위:** 사용자가 연필 P2·색연필 C2를 선택하고 STOP 3 비교 목업을 승인했어. 현재 확정 작업대·도구 순서·본체148/기준선17/앞판30/상승17/240ms는 유지, 표시 크기·기준선도 조정하지 않았어. 실제 앱 리소스 교체·기능바·모바일 서버·Git 변경은 미승인이고 수행하지 않았어.
- **산출물:** 기존 `mockups/day153-pencil-appearance/`에 `tray-comparison.html`·CSS·JS, B 제품 3종×6색의 연구용 합성 자원18개와 준비 스크립트, 브라우저 검증 스크립트·JSON, 상태·6색·390폭 비교 PNG를 추가했어. 임시 외형은 현재 Compose의 도형·색·폭8 수치를 Canvas로 재현했고 P2/C2는 STOP 2 자원을 그대로 참조해. 새 Markdown·새 이미지 생성·기존 연구 원본 수정 없음.
- **비교 동작:** 처음 선택 없음, 도구 한 개 선택·재터치 해제·교체, 외형 전환 시 선택/잉크/엽서 위치 유지. 기존 순서(펜/형광펜/점선/연필/색연필/지우개). 연필 선택 시 팔레트 비활성·흑연 고정, 색연필은 기존6색. 키보드 버튼 조작·선택 semantics·Reduced Motion 지원. 전체 앱·그리기·저장·메인 기능바를 구현한 목업이 아니라 작업대 발췌야.
- **조사·판단:** 높이112·기준선17·앞판30이면 수납 상태에서 아래13이 가려져99가 보이고, 선택 시17 상승하여 몸체 전체와 앞판 사이4가 드러나. P2 표시 폭은112×35/640=6.125, C2는112×50/640=8.75(브라우저 px 재현 값이며 Android 실측 아님). P2는 임시8보다 가늘지만 천연 목재색과 심으로 구분돼. C2 색 띠·목재·심은 수납 상태에서도 노출되고 선택 시 아래 아이보리 몸통이 더 드러나. B4종의 정면·상단 조명·재질 표현과 함께 비교했으며 현재 크기·기준선 유지 권장. 흰색은 아이보리와 가까워 다른5색보다 색 구분이 약하지만 심·색 띠 경계·명암은 남아. 실기기 가독성은 미확인.
- **로컬 자동검증(실행):** headless desktop Chrome에서 file URL로 열어35개 검사 통과, 런타임/리소스 오류0·HTTP 요청0. 360/390/412 브라우저 폭에서 본체148·앞판30·동일 엽서 위치·6칸48 이상·240ms·가로 넘침 없음, 두 외형의 연필/색연필17상승·재터치 해제·한 개 선택,6색 자원 전환, 모드 변경 상태 유지,40회 빠른 전환, 키보드,150/200% 도구 이름·Reduced Motion 확인. 최초 좌표 검사는 브라우저 자동 스크롤을 상승량에 섞어 실패했고 작업대 상대좌표로 고쳤어(test infrastructure). 초기 캡처의 페이지/뷰포트 좌표 혼동은 요소 캡처로 수정했고 최종 PNG를 직접 확인했어. Fontconfig 캐시 권한 경고는 설정 변경 없이 보존, 최종 한국어 표시 확인.
- **보호·검증 구분:** SAFE38/38·기존 보호48/48·기존 생성 원본8/8·신규 생성 원본4/4 해시 일치, 앱·151/152일차 연구 경로 diff 없음. Room20·렌더러·저장형식·실제 도구 선택 정책 무변경. Android JVM/APK/instrumentation 컴파일은 앱 무변경이라 불필요·미실행, 실사용기기 instrumentation·감각QA 미실행, CONDITIONAL/FORBIDDEN은 격리환경 부재로 실행 불가. 신규CI 실행 없음. TCP8150/8151 항목 없음. 브라우저 px·글꼴확대·접근성 속성 검사를 Android dp·시스템 글꼴·TalkBack 실기기 통과로 확대하지 않아. 과거53해시·최초로딩/메모리/성능·구버전 호환성 미검증 유지.
- **실제 교체 예상 범위(미승인):** drawable-nodpi에 P2 기본WebP, C2 기본WebP+마스크PNG+명암PNG 총4자원 복사, DoodleStationeryTray.kt의 두 도구를 기존 DoodleStationeryArt.Image/DoodleToolImageArt 경로에 연결. 높이112·비율유지·기준선17과 기존 합성기를 그대로 사용 가능할 것으로 판단해. renderer/Room/직렬화/Pager/선택정책 변경 불필요. 구현 승인 후 전체JVM·Debug APK·instrumentation 컴파일·보호자료 확인, 설치와 실기기QA는 별도승인. 현재 main cf0d343 유지, branch/stage/commit/push/PR/병합 없음.
- **다음:** STOP 3 — 사용자가 수납·선택·6색 비교를 검토하고 실제 이미지 교체 여부를 승인하기 전 앱 변경하지 않아. 기능바 D/E는 기존 연구계획 상태 그대로야.

---

# HANDOFF — 2026-12-05 153일차: 연필·색연필 외형 4안 제작 (STOP 2 사용자 선택 대기)

- **승인·범위:** 수동 표준 모드, 패코(Codex). STOP 1 조사 뒤 사용자가 P1·P2·C1·C2 생성·후처리 비교를 승인했어. 실제 작업대 적용 목업(STOP 3), 앱 구현·설치·서버·Git 변경은 미승인. 상단 기능바 D·E는 연구 계획만 추가하며 A·B·C를 폐기하지 않아.
- **Git 기준:** `main` HEAD·로컬 origin/main·GitHub main `cf0d3430f70af48fd014afb9bba73dc3292a2ab0`. STOP 1 GitHub 읽기 조회에서 PR #47·#48·#49 병합, 열린 PR 없음, main Android CI #209 성공 확인(이 실행의 JVM·APK·instrumentation 컴파일 단계는 생략). 아래 152일차 PR 대기 표현은 당시 기록이야. 이번 브랜치·stage·commit·push·PR·병합 없음, 기존 미추적 보존.
- **산출물:** `docs/ai/mockups/day153-pencil-appearance/`에 원본 PNG 4개, 실제 프롬프트·도구·원본 파일명을 담은 `generation.json`, 640px 높이 표시용 PNG·Lossless WebP, C1/C2 마스크·명암층·6색 합성 12개, 비교 PNG 4개, 재현 스크립트 2개·검증 JSON 2개를 보존했어. 신규 Markdown 없음. 원본·가공·검증은 재현 비용이 높은 승인된 연구 산출물이야.
- **제작:** 내장 image_gen 실제 생성 4회 성공. P1 아이보리 육각+은색 띠+크림 지우개, P2 천연 나무 육각, C1 원형 전체 도장, C2 아이보리 육각+넓은 상단 색 띠. 모두 위쪽 촉·정투영·B 제품 일러스트·투명 배경. 원본은 무변경 복사 보존. 원본 주변 반투명 번짐은 기존 alpha 96..240 정리·최대 연결 실루엣+1px 가장자리 방식으로 제거했어. 비율 유지·하단 기준 정렬. 표시용 폭×높이는 P1 34×640, P2 35×640, C1 49×640, C2 50×640. 앱 높이·작업대 크기를 바꾸지 않았어.
- **색상:** C1 몸통+심, C2 색 띠+심만 기존 6색(#252525/#B33A32/#30415F/#704E38/#365C4A/#FFFFFF)으로 합성. 기존 multiply/mask 합성 경로 재사용, 명암층은 신규 회색 재질의 밝기를 95백분위 기준으로 정규화하고 diffuse 0.55+0.45×비율로 완화해 재질의 면을 보존했어. 목재·고정 아이보리는 마스크 밖. 흑연 연필은 고정색. 실제 앱 합성기·renderer 변경 없음.
- **검증:** 연구 스크립트 실행 통과 — 원본 보고 해시 4/4, 높이 640, PNG/WebP 보이는 RGB·alpha 차이 0(완전 투명 픽셀의 숨은 RGB 정규화 차이는 구분), 마스크 alpha 넘침 0, C1/C2 각각 6색 구분, 12색 합성 모두 마스크 밖 픽셀 변경 0. 아이보리·어두운 배경 6색, 확대·112px 축소, 기존 B 4종과 같은 기준선 비교 PNG를 직접 확인했어. 112px 브라우저 비교는 Android dp·실기기 검증이 아니야. Fontconfig 쓰기 불가 캐시 경고는 있었지만 비교 이미지 생성·한국어 표시를 확인했고 설정을 변경하지 않았어.
- **제안·미확정:** P1+C2는 아이보리 계열 조화, P2+C1은 목재·전체 색상 식별성에 강점. 사용자 선택 전 최종 외형 확정 아님. P1 하단 금속·지우개가 앞판에 가려지는 정도, P1/P2가 임시 8dp보다 가늘게 보이는 점, C1 색 면적과 C2 흰색 띠 식별성은 STOP 3 작업대에서 재검토해야 해. 6종 작업대 적용 목업은 아직 제작하지 않았어.
- **상단 기능바 연구 계획:** D 직조 라벨(직각 천·절제된 직조·봉제선·기능 이름), E 주문서 집게(얇은 레일/줄·작은 집게·개별 종이표)를 후보에 추가. 기존 상단 행동바를 보호하고 그 아래 별도 7기능 줄을 두는 구성을 우선 비교 제안하되 위치·형태 미확정. 아이콘 유지형/텍스트 중심형, 하단 기준안 대비 상단·하단 합계 높이와 엽서 크기·위치, 큰 글꼴·48dp 터치·TalkBack·Reduced Motion을 비교할 계획이야. 낙서 작업대·개별 편집 도구는 하단 유지, Pager/currentPage·기존 조준 취소·하위 상태 유지 정책 보호. 단순 상단 이동은 총 사용 가능 공간 증가를 보장하지 않아. 실제 수정 예상은 EditorBottomTabBar 시각·semantics, DetailScreen 배치·인셋·미리보기 상단 여백·하단 여백·알림 위치 검토이며 현재 수정 없음. 147일차 거부된 작업대 창은 재도입하지 않아.
- **검증 구분·남은 위험:** 로컬 연구 자원 자동검증 실행, Android JVM·APK·instrumentation 컴파일은 앱 무변경이라 불필요·미실행. 실사용 기기 instrumentation·감각 QA 미실행, CONDITIONAL/FORBIDDEN은 격리 환경 부재로 실행 불가. 신규 GitHub Actions CI 실행 없음. 과거 연구 해시 53개, 이미지 첫 로딩·메모리·렌더 성능, 이전 버전 재저장 신규 도구 유실 문제는 미검증 그대로야. Room20·낙서 렌더러·저장 형식·기존 앱 리소스·사용자 데이터 변경 없음. 모바일 서버 실행 없음.
- **종료 보호 확인:** SAFE38/38·기존 미추적 보호48/48·151일차 생성 원본8/8 기존 SHA-256 일치, 이전 연구 71개와 앱 경로 diff 없음. `git diff --check` 통과. 변경 범위는 신규 연구 폴더 37파일과 기존 HANDOFF 기록뿐이고 TCP8150/8151 항목 없음. 과거 해시53개 기준을 새로 만들지 않았어.
- **다음:** STOP 2 — 사용자가 연필 P1/P2와 색연필 C1/C2를 선택하면 승인 범위의 다음 단계를 정해. D/E는 계획 제안 상태이며 상단 구조·모든 후보 제작·실제 Compose 변경 승인이 아니야. 패코 단독으로 진행 가능, 피코 분담 필수 아님.

---

# HANDOFF — 2026-12-04 152일차 추가: 낙서 문구류 작업대 UI 이식 (STOP 12 실기기 QA 통과 · PR 진행)

- **진행:** 수동 표준 모드, 피코. 브랜치 `feature/day152-doodle-stationery-tray`(main `5b020fc`에서 생성). 실기기 QA 통과 뒤 사용자 승인으로 커밋·푸시·PR 진행.
- **구현:** 낙서 탭 하단 고정 영역의 임시 종이 라벨 6칸을 낙서 전용 `ui/detail/DoodleStationeryTray.kt`로 바꿨어(다른 탭 공용 선택줄 4곳은 그대로). 151·152일차 목업 storage-depth "수정 구조" + B 제품 일러스트를 0.7배로 옮긴 값: 작업대 148dp, 펜·점선 112, 형광펜 98, 지우개 63, 연필·색연필 112, 바닥 기준선 17, 상승 17dp, 240ms `cubic-bezier(.22,.61,.36,1)`, 시스템 애니메이션 배율 0이면 즉시 이동. 앞판(높이 30, 밝은 윗테 #F4E9D3·위로 지는 그림자)이 필기구 아랫부분을 가리고 타원 구멍·선택 밑줄은 없어. 칸 폭은 화면 폭/6(48dp 이상), 칸 전체가 터치 영역이고 접근성 이름·선택 상태가 있어. 아래 10sp 도구 이름 줄(목업 `.tool-names`).
- **자원:** B 재질 펜·형광펜·점선(표시 WebP + 마스크 + 명암)과 지우개 WebP를 `res/drawable-nodpi/doodle_tool_*`로 **복사**(연구 원본과 바이트 동일, 원본 무변경). 잉크 색 영역은 목업 `.ink-area`(잉크 위 명암 multiply → 마스크 알파)를 `compositeDoodleToolInk` 픽셀 계산으로 옮겨 현재 잉크 색과 연동. 지우개는 고정색. 목업 drop-shadow는 흐림 없이 같은 실루엣을 오프셋해 그렸어.
- **임시 외형:** 연필(나무 육각 3면 + 흑연 심)·색연필(아이보리 몸통 + 잉크 색 띠·심)은 Compose 벡터, 8dp 폭. `DoodleStationeryArt.TemporaryPencil/ColoredPencil`만 `Image(...)`로 바꾸면 패코 최종 이미지로 교체돼.
- **동작:** 처음엔 선택 없음(`doodleTool: DoodleTool?` = null), 같은 편집 화면에서는 탭을 오가도 유지. 누르면 집기, 같은 도구 재터치 → 내려놓음, 다른 도구 → 교체. 선택 없음이면 터치를 소비만 하고 획·지우개를 시작하지 않아(사진 이동·확대로 넘기지 않음). 획 시작 때 도구·색·굵기를 `DoodleStrokeStyle`로 고정(id는 기존처럼 고정)해 확정·미리보기·지우개 판정이 모두 그 값을 써 — 획 도중 작업대 변경은 다음 획부터. 속성 패널은 색·굵기·되돌리기·다시 실행·전체 지우기 그대로, 선택 없음일 때 "필기구를 하나 집어 봐" 한 줄.
- **보호:** 렌더러·확정값(연필 0.90·#3B3F45, 색연필 0.74, 강도 0.85, 타일 512 A8, 형광펜 +18°·82%)·저장 형식·Room 20 무변경(`utils` 변경은 KDoc 1줄). SAFE 38/38, 기존 보호 48/48, 생성 원본 8/8, 연구 목업 폴더 변경 0.
- **자동 검증(실행):** JVM XML 1437/1437·160 suites·실패 0(신규 12, 구조 테스트 1건 갱신 — `TEST-COVERAGE-MAP.md` 152일차 추가), `assembleDebug` 성공, `assembleDebugAndroidTest` 성공(컴파일만).
- **실기기 QA(통과):** 승인된 실사용 기기(Galaxy SM-S936N)에 `adb install -r` 덮어쓰기 설치(처음 설치 날짜 유지), 테스트 엽서로 11개 항목(첫 화면 선택 없음·입력 차단, 가림·윗테·그림자, 집기/내려놓기/교체·빠른 전환, 잉크 색 연동, 도구별 그리기, 획 도중 전환, 되돌리기·지우개·전체 지우기, 속성 패널 공간, 임시 연필·색연필, 다른 탭 선택줄, 큰 글꼴) 사용자 확인 "다 괜찮았어". 작업대 0.7배 크기 그대로 확정. 숫자 성능(첫 디코드 시간·메모리)은 측정하지 않았어.
- **다음:** PR·CI 확인 → main 병합은 별도 승인. 연필·색연필 최종 이미지(패코), 하단 속성 UI 개선·필통은 후속 후보.

---

# HANDOFF — 2026-12-04 152일차 추가: 연필·색연필 실제 앱 구현 (STOP 8 실기기 QA 통과 · 커밋 승인 대기)

- **진행:** 수동 표준 모드, 피코. 브랜치 `feature/day152-pencil-colored-pencil`(main `7970dc0`에서 생성). 연구 PR #47(병합 `7970dc0`)과 분리된 실제 기능 구현이야. 아래 내용은 **미커밋** 작업트리 기준이고 커밋·푸시·PR은 사용자 QA 뒤 승인 대기야.
- **구현:** `DoodleTool`에 `PENCIL`·`COLORED_PENCIL` 추가(저장은 이름이라 선언 순서 무관). 연필은 흑연색 `PENCIL_GRAPHITE_ARGB`(0xFF3B3F45 — 실기기 QA 요청으로 0xFF4E535A에서 진하게, 이미 그은 연필 획은 저장된 옛 색 유지)를 획 colorArgb에 그대로 저장하고, 고른 잉크 색 상태는 바꾸지 않아 다른 도구로 돌아가면 원래 색이 쓰여. 색연필은 흰색 포함 공용 6색. 굵기는 기존 3단계·`renderWidth`가 펜과 같아 지우개 판정도 그대로야.
- **렌더러(목업 C안의 Android 근사):** 새 `utils/DoodleGrainTexture.kt`가 목업 C 공식(잔결·큰 결 노이즈 → 문턱 → 솟은 곳 가중, 색연필은 발색 얼룩)을 이음매 없는 512×512 A8 타일로 앱 실행 중 한 번 계산해 캐시해(이미지 파일 아님, 필기구 이미지와 결합 없음). `PostcardRenderSpec.drawDoodleStrokes`에 분기를 추가해 펜과 같은 `smoothDoodlePath`를 한 번 칠하되 Paint에 타일 BitmapShader를 얹어(A8이라 Paint 색으로 물듦). 1차는 엽서 고정 결(농도×0.82), 2차는 획 id로 민 결(농도×0.30). 레이어·BlendMode 없이 minSdk 26. 화면과 저장 이미지가 같은 함수를 공유하고, 타일 1칸 = 엽서 논리 좌표 1단위라 해상도와 무관하게 결 위치·크기가 같아. 목업과 달리 가장자리 끊김을 따로 계산하지 않고(타일의 빈 곳이 대신), 색연필 발색은 밝기가 아니라 농도만 흔들어. 그리는 중인 획 id를 손 뗄 때까지 고정해 미리보기와 확정 획의 질감이 같아.
- **질감 값(실기기 QA 확정):** 질감 강도 0.85, 연필 농도 0.90(실기기 QA 요청으로 0.62→0.80→0.90), 색연필 0.74, 타일 512. 512 타일 반복은 Robolectric 1024·2048 렌더 캡처에서 눈에 띄지 않았지만 실기기에서 다시 봐야 해. 1024로 바꾸는 건 보고 후 결정.
- **임시 UI(최종 디자인 아님):** 하단 종이 라벨 선택줄을 펜·형광펜·점선·연필·색연필·지우개 6칸으로 늘리고, 라벨-도구를 `DOODLE_TOOL_OPTIONS` 명시 목록으로 짝지었어(최종 작업대·제품 일러스트 UI로 바꿀 때 이 목록만 교체). 연필 선택 시 색 견본을 흐리게 막고 제목을 "색상 · 연필은 흑연색"으로만 바꿨어. 선택줄 칸 높이는 공용 컴포넌트의 최소 44dp 그대로(48dp 미확보, 공용이라 이번에 안 바꿈).
- **저장 호환성:** 낙서는 Room이 아니라 편집 초안·확정 상태 텍스트(`doodle_states`)의 5번째 도구 칸에 저장돼 **schema 20 유지, 저장 형식 변경 없음**. 기존 4필드 구버전·기존 4종 도구는 그대로 열려. **위험(보류 결정):** 이전 버전 앱은 `PENCIL`·`COLORED_PENCIL`을 PEN으로 읽어 좌표·색·굵기는 유지하지만, 그 상태로 다시 저장하면 **도구 종류·질감 정보는 영구히 사라져**(연필은 흑연 회색 펜 선이 됨). 모르는 도구 이름 보존 필드는 이번에 보류했어. 이전 APK 설치·다운그레이드는 승인되지 않았고 실사용 엽서로 검증하지 않아.
- **자동 검증(실행):** JVM XML 1425/1425·158 suites·실패 0(신규 22건 — 상세는 `TEST-COVERAGE-MAP.md` 152일차), `assembleDebug` 성공, `assembleDebugAndroidTest` 성공(instrumentation 컴파일만, 실행 안 함). Robolectric NATIVE 실제 Canvas로 색 물듦·흰색·자기 겹침 무증가·덧그리기 증가·재현성·해상도별 결 일치를 확인했어.
- **보호:** SAFE 38/38, 기존 보호 48/48, 생성 원본 8/8, Room schema 20, 형광펜 +18°·82%, 펜·형광펜·점선 렌더 분기 무변경.
- **실기기 QA(통과):** 승인된 실사용 기기(Galaxy SM-S936N)에 `adb install -r`로 덮어쓰기 설치(처음 설치 날짜 유지·데이터 보존), 테스트 엽서로 확인. 연필은 사용자 요청으로 두 번 진하게 조정한 뒤 "이제 좋아". 색연필 6색·흰색·넓게 칠하기(타일 반복)·실행 취소/다시 실행·지우개·전체 지우기·저장/공유 이미지·반응 속도·선택줄 모두 사용자 확인 "괜찮았어". 숫자 성능 측정(프레임·메모리)은 하지 않았고, 이전 버전 재저장 유실은 이전 APK 미승인이라 실기기 미검증.
- **다음:** 사용자 승인 후 커밋·푸시·PR·CI(STOP 9) → 병합은 별도 승인. 외형 이미지·작업대 UI·모르는 도구 이름 보존 필드는 후속 후보.

---

# HANDOFF — 2026-12-04 152일차 추가: 연필·색연필 물성 연구 (후보 C·C 선택 · 연구 자료 보존)

- **진행:** 수동 표준 모드, 피코(Claude Code). 위 수납 구조 확정의 다음 후보 D(연필·색연필 연구)를 같은 브랜치에서 이어 진행했어. 이미지 생성은 패코 사용량 한도로 보류했고, 획 물성 연구(STOP 3)를 먼저 했어.
- **산출물:** `docs/ai/mockups/day152-pencil-research/` 10개 — `index.html`·`pencil.css`·`pencil.js`(직접 그려 보는 연구 목업), `verify-pencil.cjs`·`pencil-verification.json`(헤드리스 검증), `compare-*.png` 4장·`mobile-390.png`. 기존 연구 자료 61개는 읽기만 했어.
- **사용자 결정:** 연필 **C**, 색연필 **C**(종이 결 반응형 — 엽서 좌표에 고정된 종이 요철의 솟은 곳에만 묻고 골은 비는 방식, 입자 없음). 연필은 잔결, 색연필은 큰 결에 반응하고 색연필만 발색 얼룩이 있어 서로 구분돼. 흰색 포함 공용 잉크 **6색 유지**. 연필은 흑연색 고정.
- **미정:** 앱 적용 질감 강도(목업 기본 0.85는 비교용으로 강하게 둔 값), 외형 이미지(연필 P1 아이보리 도장+지우개 / P2 맨 나무, 색연필 C1 둥근 전체 도장 / C2 육각+위쪽 색 띠 — 4안 승인, 생성 보류), 6종 작업대 배치.
- **렌더링 원리(목업 기준):** 앱과 같은 2048 논리 좌표·굵기 16/30/50·중점 곡선. 한 획은 덮개 하나로 한 번에 칠해 자기 겹침은 진해지지 않고 다른 획끼리만 쌓여. 질감 시드는 획 id에서 와서 순서·다른 획과 무관해. B·D의 입자는 이동 거리 도장 방식이 느려 좌표 격자 방식을 기본으로 바꿨고 두 방식 모두 남겨 뒀어(C는 입자를 쓰지 않음). 흰색은 일반 덧칠로 합성하고, 곱하기는 연구용 옵션(흰색 제외)이야.
- **검증(실행, 헤드리스 Chromium):** 다시 그리기·후보 전환·4× 확대 후 복귀·견본 재로드 픽셀 해시 일치, 다른 획 추가 시 기존 획 픽셀 불변, 되돌리기·다시 하기·전체 지우기 정상, 빠른/느린 획 평균 농도 차 C 1.3~2.2%, 1~4번 덧긋기 단계적으로 진해짐, 360·390·412px 가로 넘침·콘솔 오류 0. 긴 나선 한 획(논리 길이 약 21,600) 렌더는 C 연필 147ms·색연필 154ms(B·D 310~973ms) — PC 브라우저 수치라 Android 성능 근거 아님. 연구 폴더만 제공하는 8150 서버로 스마트폰 접속을 사용자가 확인했고, 검토 뒤 서버를 종료해 8150 LISTEN 없음을 확인했어. 방화벽·백신 설정은 바꾸지 않았어.
- **Android 관련 조사(읽기 전용, 코드 변경 없음):** 낙서는 Room 컬럼이 아니라 편집 초안 텍스트의 5번째 `tool` 칸에 저장돼 schema 20 변경이 필요 없을 것으로 봐. 이전 앱은 모르는 도구 이름을 PEN으로 복원(획 손실 없음)하지만, 읽고 다시 저장할 때 새 도구 정보가 보존되는지는 **미검증**이야. minSdk 26이라 `BlendMode` 대신 `PorterDuffXfermode`가 필요하고, 화면과 2048 내보내기에서 종이 결 밀도가 같게 보이는지 확인해야 해. 화면·내보내기는 `PostcardRenderSpec.drawDoodleStrokes` 하나를 공유해.
- **보호:** SAFE 38/38, 기존 미추적 보호 48/48, 필기구 생성 원본 8/8 일치. Room schema 20, 형광펜 +18°·82% 유지. 연구 자료 53개 과거 해시는 여전히 미검증.
- **미검증:** 실기기에서 그리는 감각·반응 속도(브라우저 목업으로 접속만 확인), 두 손가락 입력, Android 렌더 일치·성능, 이전 버전 재저장 시 도구 보존, 앱 적용 강도.
- **다음 후보(미승인):** 패코 사용량 회복 시 P1·P2·C1·C2 외형 이미지 생성 → 외형 선택 → 6종 작업대 배치 비교. 앱 강도 결정. Android 구현·PR·main 병합은 미승인이야.

---

# HANDOFF — 2026-12-04 152일차: 낙서 도구 수납 구조 최종 디자인 확정 · 연구 자료 보존 (STOP 5-A)

- **진행:** 수동 표준 모드. 패코(Codex)가 STOP 1~3-1(조사, 기존 목업 재검토, 수납 구조 비교 목업 `storage-depth.html`·`storage-depth.css` 추가, 타원형 삽입구 제거)을 진행했고, 사용량 한도 때문에 피코(Claude Code)가 STOP 3-1에서 이어받았어. 피코는 HTML·CSS·JS·이미지를 수정하지 않았어.
- **사용자 최종 디자인 확정:** 구조는 타원형 삽입구를 뺀 수정 수납 구조(앞판 뒤로 몸체 일부 가림), 배치는 **작업대**, 재질은 **B 제품 일러스트**, 인터랙션은 기존 선택·24px 상승·재터치 해제·하강 유지야. 재질 A(실사 인쇄물)와 보관함·서랍 배치는 최종 채택에서 빠졌지만 연구 자료로 보존해.
- **147일차와 구분:** 147일차에 실기기 QA 후 거부돼 되돌린 것은 꾸미기 하단의 "작업대 창"이야. 이번 작업대는 낙서 필기구를 받침 턱 뒤에 세워 두는 수납 형태로, 다른 결정이야. Android 이식 때 화면 점유는 다시 확인해야 해.
- **검증(실행):** 연구 폴더만 제공하는 내부망 서버(8150)를 다시 켜서 PC·스마트폰 접속을 확인했어(스마트폰 접속은 사용자 확인). 상위 경로 요청 3종은 모두 404였어. 헤드리스 Chromium으로 390·1280px에서 기존/수정 구조 전환, 세 배치의 선택(24px 상승)·재터치 해제(원위치 0px)를 확인했고, 콘솔·리소스 오류는 0건이야. 검토 후 이번에 띄운 서버만 종료했고 8150·8151 LISTENING이 없음을 확인했어. 방화벽·백신 설정은 바꾸지 않았어.
- **보호:** SAFE 38/38(`docs/ai/privacy-rewrite/protected-baseline.json`), 기존 미추적 보호 48/48(145일차 기준), 필기구 생성 원본 8/8(151일차 `asset-report.json` 기록) 모두 일치해. 기준을 다시 만들지 않았어. 나머지 연구 자료 53개(151일차 51 + 비교 목업 2)는 패코의 60/60 대조 기준 파일을 찾지 못해 **과거 기준 해시 미검증**이야. Room schema 20, 형광펜 +18°·82%, Android 코드는 변경 없어.
- **Git:** 브랜치 `docs/day152-doodle-stationery-research`(main `9184b6a`에서 생성). 커밋 1은 151일차 연구 자료 59개와 기존 HANDOFF 변경, 커밋 2는 비교 목업 2개와 이 기록이야. 무관한 미추적 48개는 포함하지 않았어. PR 생성·main 병합은 미승인이야.
- **미검증:** 실기기 터치감, 360·412px 폭, 무아레, Android 성능, TalkBack, instrumentation(앱 변경 없음), 연구 자료 53개 과거 해시.
- **다음 후보(미승인):** B 확정된 작업대 + 제품 일러스트 기준 낙서 하단 UI 개선, C 돌돌 말린 필통 UI 연구, D 연필·색연필 고유 재질·기능 연구. Android 구현은 미승인이야.

---

# HANDOFF — 2026-12-03 151일차 B: 문구류 이미지·선택 목업 (사용자 시안 검토 완료 · STOP 유지)

- **현재 승인·상태:** 사용자의 STOP 3 승인 및 B 제작 지시서에 따라 수동 표준 모드로 이미지 8종·후처리·색상 마스크·독립 HTML·자체 검증을 수행했어. 이후 사용자가 모바일 비교 목업을 확인했고 오늘 작업을 마감하라고 지시했어. **STOP 유지 — 152일차 추가 디자인 수정 지시 대기.** 신규 이미지·디자인 수정은 중단하고 Android 구현과 연구 산출물의 commit·push·PR은 별도 승인 전 보류야. 신규 Markdown 없음, 이 기존 HANDOFF에만 마감 기록을 추가했어.
- **사용자 시안 검토 결과(최신 결정):** 제품 일러스트풍(재질 B)과 실사 인쇄물(재질 A) 모두 시각적으로 만족스러워 후속 연구 후보로 유지하기로 했어. 하나의 최종 재질로 확정하지 않았고, 배치 채택 지시도 없어. 남은 세부 수정은 152일차에 진행해. 아래 제작자의 A+작업대 추천은 당시 제안이며 사용자 채택 결정이 아니야. 오늘은 디자인 방향을 발견한 것으로 충분하다고 판단했어.
- **Git 기준:** 시작과 종료 확인 시 `main`, HEAD 및 로컬 origin/main 추적값 `9184b6a5d0907aa889d8e5713acc102169a03f97`. 작업 A의 PR #46 병합과 main CI 성공(`mode=verified-merge`)은 앞선 읽기 전용 인수에서 GitHub 조회로 확인했어. 아래 작업 A의 병합 승인 대기 표현은 작성 당시 기록으로 보존해. 이번 B의 브랜치 생성·stage·commit·push·PR·CI 실행 없음. 변경은 이 HANDOFF와 신규 연구 폴더뿐이야.
- **산출물:** [비교 목업](mockups/day151-doodle-stationery/index.html), [8종 축소 비교](mockups/day151-doodle-stationery/asset-contact.png), [6색 비교](mockups/day151-doodle-stationery/ink-colors.png), [마스크 위치](mockups/day151-doodle-stationery/mask-contact.png), [PC 배치](mockups/day151-doodle-stationery/desktop-layouts.png), [모바일 조작 예시](mockups/day151-doodle-stationery/mobile-interaction.png). 원본 8개와 표시용 PNG·lossless WebP, 마스크·명암층은 같은 폴더의 originals/·assets/에 있어. generation.json에 내장 image_gen 도구와 자산별 실제 프롬프트를 보존했어. 재현 비용이 높은 자원·비교 이미지와 검증 JSON·스크립트를 독립 연구 증거로 함께 보존했어.
- **이미지 처리:** 실제 생성 8회, 재질 A(실사 인쇄물)·B(제품 일러스트) 각각 펜·형광펜·점선 펜·지우개 4종. 생성 원본은 변경 없이 보존했어. 새 표시 사본에만 낮은 알파 잔여 제거·최대 연결 실루엣 정리·crop·축소를 적용하고 하단 기준선을 맞췄어. 최초 생성 가장자리의 저알파 유색 잔여와 분리된 흰 잡티가 있어 정리했어. 재질별 몸통 폭·펜촉 길이·고무/슬리브 색 차이는 남아 있고 같은 기하를 보장하는 비교는 아니야. A의 슬리브는 중성 회색, B는 갈색이야.
- **배치·선택:** 작업대는 도구 전체를 보여주고, 보관함은 앞턱 뒤 몸통을 가리고, 서랍은 깊은 칸막이·앞판 안으로 더 내려놓는 구조야. 짧은 지우개는 따로 깊이를 조정해 내려놓은 상태에서도 고무가 보여. 24 CSS px 상승, 기본 240ms(200~300 조절), 12~32px 상승 조절. 동일 도구 재터치 해제·교차 전환·연속 전환·선택 없음 지원. 시각 선택과 입력 상태를 공유해. 획 도중 도구·색·굵기는 고정하고 변경 요청은 종료 후 함께 적용하며 취소 시 임시 획/지우기 결과를 복원해. 이 정책은 목업 연구안이며 앱 구현 정책으로 확정하지 않았어.
- **색상·접근성:** 기존 6색 값 유지, 펜류의 표시 띠·형광펜 촉/하단 표시만 바꿔. 지우개 고정색. 기본 이미지+영역 마스크+정규화된 명암층을 분리했어. 흰색은 본체 경계와 다른 명도로 보이며 짙은 배경/종이 전환으로 관찰 가능해. CSS 마스크는 로컬 파일 CORS 차단을 피하도록 작은 알파 데이터만 asset-data.js에 포함했어. 도구별 48px 이상 비중첩 입력 칸, 이름·aria-pressed·텍스트 상태·키보드 Enter·OS reduced motion 및 수동 줄이기를 제공해. TalkBack 실기기 낭독은 미검증이야.
- **자원 크기:** 표시 사본은 펜/점선 높이640, 형광펜560, 지우개360px(목업 표시160/140/90 CSS px의 4배). 폭은39~138px. PNG8개 합526,377B, lossless WebP8개 합289,820B, 보존 원본 합11,448,011B. 표시 기본 RGBA 합1,338,080B, 마스크/명암층 각각942,080B(합 약3.07MiB). 한 재질만 쓰면 기본+마스크+명암층 A 약1.60MiB / B 약1.47MiB. GPU·추가 버퍼·Android 메모리 실측이 아니야. 비교용 1000² Canvas 최대3개는 별도 픽셀 버퍼 약11.44MiB이며 앱에 그대로 이식할 구조가 아니야.
- **로컬 자동검증 — 실행:** 자원39/39 통과(원본 해시·실제 알파·8종 PNG/WebP의 보이는 RGBA 일치·마스크 실루엣 포함). 브라우저50/50 통과(360/390/412px 한 시안·가로 넘침 없음, PC2/3/1개 비교, 선택/해제, 40연속 전환, 색6/굵기3, 획 중 설정 보류, 취소/undo, 실제 CDP touch 그리기, 키보드, reduced motion, 확대창, 이미지경로). 형광펜 A/B의 실제 브라우저 색 변화가 브라우저가 그린 마스크 범위 밖에서 0픽셀임을 추가2/2 확인했어. 마스크6종·6색·모바일/PC 스크린샷을 직접 열어 시각 검토했어. [자원 검사](mockups/day151-doodle-stationery/asset-verification.json), [브라우저 검사](mockups/day151-doodle-stationery/browser-verification.json), [색 영역 검사](mockups/day151-doodle-stationery/color-verification.json).
- **검증 중 보정·한계:** 첫 로컬 file URL 실행에서 외부 CSS 마스크 CORS 차단이 있었고 작은 마스크 내장으로 보정 후 콘솔/리소스 오류0이야. 마스크 축소 보간이 본체 밖으로 번진 3종은 최종 알파로 clip해 재검증했어. 색 영역 검사의 첫 비교는 sharp와 CSS의 보간 차이를 오판한 test infrastructure 문제였고, 실제 브라우저 마스크 coverage를 별도로 캡처해 범위를 대조했어. assertion 통과 기준(마스크 밖 변경0)은 유지했어. 그림 자체의 새 재생성/재질 선택은 하지 않았어.
- **보호·미실행:** 종료 SHA-256 SAFE38/38·기존 보호48/48 일치, 기준 재생성 없음. 앱 코드·리소스·낙서 저장 형식·Room20·형광펜 +18°/82%·기존 JPG/PNG·사용자 데이터·worktree·hook·CI 무변경. Android 빌드/JVM은 불필요(앱 변경 없음), 실사용 기기 instrumentation 미실행, CONDITIONAL/FORBIDDEN은 격리 환경 부재로 실행 불가, 신규 GitHub Actions CI 미실행, 실기기 감각 QA 미실행. TEST-COVERAGE-MAP 변경 없음(앱 테스트 보호 범위 불변). 전역 Git ignore 접근 권한 경고는 설정 변경 없이 보존했어.
- **서버·재개:** 제작자는 서버를 실행하지 않았고, 사용자 마감 지시 후 netstat에서도8150/8151 TCP LISTENING이 없어 종료할 해당 포트 서버는 확인되지 않았어. 프로세스 명령줄 조회는 OS 접근 권한으로 거부돼 다른 포트의 관련 프로세스 부재까지 단정하지 않았고 임의 프로세스를 종료하지 않았어. 제작자 검증은 로컬 file URL의 headless Chromium이야. 사용자의 모바일 시안 검토는 완료됐지만 터치감/가독성/무아레 전체 항목 통과나 성능 측정을 뜻하지 않아. 브라우저 호환성·프레임 성능·Android 이식·TalkBack은 미검증이야. 8종 원본과 비교 목업 등 현재 연구 산출물은 작업트리에 보존하고, 후속 디자인은 152일차 지시를 받은 뒤 진행해. Android·Git 반영·서버 재실행은 해당 범위의 별도 승인 전 진행하지 마.

---

# HANDOFF — 2026-12-03 151일차 A: 형광펜 펜촉 +18°·82% 앱 적용 (사용자 최종 승인 · PR #46 · main 병합 승인 대기)

- **승인·결정:** 수동 표준 모드. STOP 1에서 사용자가 펜촉 +18°(`/`)·크기 82%(1.9×0.82), 기본 질감 없음, 경계 거칠기 보류, 기존 획 정책 1(예전 형광펜 획도 새 모양), 낙서 저장 형식·Room 20 유지를 확정했어. 승인 범위는 작업 브랜치 생성·상수/주석·테스트 수정·JVM·Debug 빌드까지야. 실기기 설치는 QA 단계에서 승인·완료, 이후 commit·push·PR·CI 승인, main 병합은 별도 승인 대기.
- **변경:** `PostcardRenderSpec.HIGHLIGHTER_NIB_ANGLE_DEGREES` -30 → 18(+주석). `DoodleStroke.kt`에 `HIGHLIGHTER_NIB_SIZE_FACTOR = 0.82` 추가, `renderWidth`의 형광펜 = 굵기×1.9×0.82. 렌더러·지우개 판정이 같은 `renderWidth`를 써서 같이 따라가. 화면·저장/공유 공용 `drawDoodleStrokes` 구조, 6색(`sealInkColors`), α96, source-over, 한 획 한 경로 칠하기, 획 ID·저장 형식·지우개 구조 무변경. 거칠기 렌더러 없음.
- **방향별 두께(보통 굵기, 논리 px, 현행→신규):** 가로 58.5→49.1, 세로 44.3→28.7, `/` 59.8→34.5, `\` 32.4→48.4. 각도 기준축은 앱·150일차 목업이 같은 식(세로 긴 축 회전, y 아래)이라 수치를 그대로 옮겼어.
- **기존 데이터 영향:** 각도·배율이 렌더 상수라 기존 엽서의 형광펜 획도 다시 열면 `/` 방향·82%로 보이고, 지우개 반경도 18% 줄어든 렌더 굵기에 맞춰져. 저장된 JPG/PNG·낙서 파일은 바뀌지 않아.
- **자동 검증:** 로컬 `testDebugUnitTest` XML 1403/1403(156 suites, 실패·오류·skip 0, source `@Test` 1403 = 1400 + 신규 3), `assembleDebug` 성공. 신규·수정 테스트와 TEST-COVERAGE-MAP 151일차 절 갱신. instrumentation 미실행(21건/8파일 무변경), CI 미실행(push 전).
- **실기기 QA(통과):** 사용자 승인으로 승인된 실사용 기기(SM-S936N) 1대에 Debug APK를 `adb install -r`로 업데이트 설치(첫 설치 시각 유지·DB/엽서 파일 존재 확인, uninstall 없음). 사용자가 굵기 3단계 인상, 가로·세로·`/`·`\` 실루엣, 탭·자유선·길게 눌러 직선, 되짚기·별도 획 겹침, undo·지우개, 예전 형광펜 엽서 다시 열기(정책 1), 저장·공유 결과와 화면 일치를 확인해 7항목 모두 문제없다고 답했어. QA 뒤 crash 로그 0건(읽기 전용 확인).
- **보호·Git:** SAFE 38/38·기존 보호 48/48 해시 일치(기준 재생성 없음). 브랜치 `feature/day151-highlighter-nib-angle`(main `666ec4d`에서 생성), 사용자 승인(1단계)으로 한 PR에 커밋 2개: ① 앱 코드·테스트·TEST-COVERAGE-MAP(`1cc0cfe`) ② 이 HANDOFF(150·151일차 기록)와 150일차 r3 목업 보존. 작성 시점 기준 push·PR·CI는 이후 단계, main 병합은 별도 승인 대기. 최종 PR 번호·CI 결과는 완료보고에 남겨. 8150·8151 서버 없음.
- **작업 A 마감:** 사용자가 +18°·82% 구현과 실기기 QA를 최종 승인했어. 추가 시각 수정 없음. 경계 거칠기·지우개 판정 구조 개선은 보류. PR #46(`feature/day151-highlighter-nib-angle`, 커밋 `1cc0cfe` 앱·테스트·TEST-COVERAGE-MAP / `15e59c8` 150·151일차 HANDOFF·r3 목업). PR CI `build-and-test`는 `15e59c8`에서 전체 검증(`mode=full`: 민감정보·JVM·assembleDebug·assembleDebugAndroidTest) 성공. 이 HANDOFF 문서 커밋은 그 뒤에 추가돼. main 병합은 별도 승인 전까지 보류.
- **담당 변경:** 작업 B(낙서 도구 문구류화)부터는 패코(Codex)가 맡아. 피코는 B의 이미지·HTML 목업·Android 수정을 하지 않았고, 벤치마킹도 중간에 멈췄어.
- **작업 B 인수 정보(읽기 전용 조사 결과, 코드 무변경):**
  - 도구 선택줄: `DetailScreen.kt` 고정 하단 영역의 `EditorSubcategoryNavBar(["펜","형광펜","점선","지우개"])` → `PaperLabelSubcategoryNavRow`(PaperLabelSubcategoryNav.kt). 스티커·테이프·배경 탭과 공용이라 낙서 전용 UI는 별도 컴포넌트로 분리해야 다른 탭에 영향이 없어. 칸은 최소 44dp, `clickable(indication=null)`에 Role·selected semantics가 없어 TalkBack이 선택 상태를 알리지 않아.
  - 상태: `doodleTool`은 `remember { mutableStateOf(DoodleTool.PEN) }`(rememberSaveable 아님 → 회전 등 구성 변경 시 PEN으로 초기화), 선택 없음 상태 없음, `DoodleTool.entries.indexOf`로 순서 연결. 색·굵기(`doodleColorArgb`·`doodleWidth`)는 도구 간 공유, 지우개도 `doodleWidth`를 지우개 굵기로 써. 패널은 `DoodlePanel`(DoodleDetailScreen.kt: undo/redo·개수·색 6종 `sealInkColors`·굵기 3단계 슬라이더·전체 지우기) — 지우개 선택 시에도 색 줄이 그대로 보여.
  - 입력: `isDoodleInputActive` = 현재 페이지가 `DOODLE_TAB_PAGE_INDEX`(6)일 때만. 이때 엽서 Canvas가 모든 down을 consume하고 사진 pan/zoom도 꺼져. 선택 없음을 넣으려면 nullable 도구 + 이 조건에 "도구 선택됨"을 추가해야 의도치 않은 획이 안 생겨. `pointerInput(Unit)`은 down 시점에 `latestDoodleTool`로 지우개/그리기를 나누지만, 획 확정은 손을 뗄 때의 `latestDoodleTool`, 진행 중 미리보기는 현재 `doodleTool`을 써서, 그리는 도중 다른 손가락으로 도구가 바뀌면 획 도구가 바뀔 수 있어(선택 해제 설계 시 같이 검토). 낙서 탭의 하단 스크롤 여백 152dp는 선택줄 높이를 전제로 해.
  - 삼성 노트: 공식 지원 페이지(samsung.com ANS10003634, samsungsvc.co.kr 22059)에서 확인한 사실은 펜 모드에서 펜 종류·굵기·색 선택, 지우개(획 단위·영역·형광펜만 지우기), 형광펜 모드에선 손글씨 보조 미지원 정도야. 펜 외형 표현·선택 펜 재터치 동작·획 견본은 공식 문서에 없어 미확인 — 사용자 실기기(S25+)의 삼성 노트에서 직접 관찰하는 것을 권장.
  - 보호: 승인된 형광펜 수치·렌더러 유지, 낙서 저장 형식·Room 20 유지. B 코드는 PR #46에 섞지 말고 별도 브랜치로.
- **남은 범위:** 작업 B(문구류화 연구·목업·이식)와 C는 패코 담당. 경계 거칠기는 보류(필요 시 획 ID 유지·획별 값 저장 승인 필요).

---

> **150일차 사용자 검토·서버 종료 확인:** 사용자가 목업 확인을 마쳤고, 다음 방향은 “기존 질감 그대로 + 현재 각도 옵션 유지”라고 정했어. 오늘은 느낌 확인용 목업 작업만이며 추가 기능·경계 거칠기·Android 구현을 미리 진행하지 말라는 명시 지시가 있어. STOP 2 유지. 사용자 종료 요청에 따라 현재 명령·포트 소유자를 확인한 8150 전용 목업 서버만 종료했고, 종료 후 8150 LISTEN 없음까지 확인했어. 아래 서버 실행 중·사용자 검토 대기 문장은 종료 전 기록이야. 목업·앱 코드 무변경, 커밋·푸시 없음.

# HANDOFF — 2026-12-02 150일차 B 추가: 깔끔한 기본 + 선택형 경계 거칠기 r3 (STOP 2)

- **현재 판단·승인:** 사용자가 실제 모바일 검토 후 질감 없는 깔끔한 형광펜을 기본으로 선호한다고 결정했어. 이번 범위는 기존 단일 HTML의 비교 구조·선택형 경계 거칠기만이며 Android 적용·최종 각도/굵기/수치 확정은 아니야. 수동 표준 모드, STOP 2 유지. 새 옵션의 스마트폰 감각 QA는 사용자 대기야.
- **기본·비교 구조:** 예시/직접 그리기/확대의 초기 선택을 모두 기본0으로 변경. 같은 각도·굵기·색·알파에서 기본0 / 약0.40 / 중0.90 / 강1.60을 비교해. 슬라이더 이름은 경계 거칠기, 범위0~2·step0.05·초기0. 직접 움직이면 마지막 칸이 직접 조절값으로 바뀌고 약/중은 고정 기준으로 남아. 0으로 되돌리면 불변인 기본 칸을 선택하고, 강1.60 프리셋을 누르면 마지막 칸을 복원해. 예시·그리기·확대의 선택과 현재 값을 동기화해 원인이 다른 시안을 잘못 비교하지 않게 했어.
- **새 경계 계산:** 원래 깔끔한 swept 사각 펜촉·기본 알파96/255·합성은 유지. 값0과 점 하나의 탭은 기존 질감 없는 drawStroke 경로를 그대로 호출해. 양수는 별도 drawEdgeStroke에서 같은 합집합 마스크의 좁은 경계에만 연속 변위를 주고, 가까운 경로 선분의 진행 방향과 경계 법선을 비교해 긴 양쪽 경계 위주로 적용해. 짧은 끝면 영향은 줄여. 변위 상한은 펜촉 굵기×0.006×값(최댓값2에서 굵기의1.2% 이내), 두 경계는 독립 결정적 채널·기존 ID/시드/논리 좌표 정책 유지. 내부 농도 변화·시작/끝 농도·외부 halo를 새 경로에 넣지 않아. 수치는 연구용이고 최종 앱 수치가 아니야.
- **이전 연구 분리:** 기존 A/B/C 렌더 함수와 기하·시드·노이즈·내장 사진 원문은 수정 전과 바이트 동일. 접힌 이전 A·B·C 잉크 물성 실험에서 명시적으로 켰을 때만 예전 경계 변위·외부 잉크·내부·시작/끝을 볼 수 있어. 이 모드에서는 새 거칠기 조절을 비활성화하고 라벨도 A/B/C로 바꿔. 실험을 끄면 깔끔한 기본0으로 복귀해. 두 계산은 서로 섞이지 않음을 검증했어.
- **직접 입력·확대:** 실제 HTTP headless Chrome의 touch 자유선(거칠기2)에서 진행/완료 ID·시드·점좌표·픽셀 digest 동일. 중0.90의 touch 길게누름 line/h 스냅도 종료 전후 digest 동일. 네 시안 전환 후 획 모델 동일, undo/clear 확인. 확대의 중심·192 논리 영역·6×/12× 해상도 유지. 12×/화면3배 상태의 시안 전환에서도 중심/배율/내부 pan(200,250)/시드 유지. 기존 저해상도 픽셀 확대·물리1:1·앱 크기 대응 유지. 초기 관찰할 획 select가 빈 값으로 남던 기존 초기 선택 문제도 기본 첫 획을 선택하도록 보완했어.
- **모바일·시각 확인:** 360/390/412 CSS px 모사에서 단일 캔버스342/372/394px, 가로 넘침0. 768/1440은 grid. 각도·크기·실루엣 비교와 하단 접이 조절부 유지, 하단 경계 거칠기 그룹에0/약/중/강 바로 선택 버튼 추가. 412px의 시안 전환에서 엽서 rect와 scrollY 동일, 거칠기0.65 직접입력·0복귀·강프리셋 복원 확인. 낮음은 확대에서 매우 작은 차이, 중·높음은 긴 경계의 미세한 불규칙성을 더하며 일반 크기에서는 깔끔한 면을 유지하는 쪽으로 제한했어. 자연스러운 정도·글자 가독성·최댓값의 미감은 실제 스마트폰 사용자 판단으로 확정해야 해.
- **자동 검증:** 실제8150 HTTP 페이지에서 기존 A/B/C22항목+새 경계 전용22항목=44 PASS, FAIL/ERROR0·JS/Promise오류0. 새 검사는 0값의3각도×3굵기 기존 렌더 바이트 일치,0.4/0.9/1.6/2 결정성·내부알파96·번짐없음, 각 값의 경계 차이, 지나간 구간·종료 전후·되짚기 유지, 예전 실험값과 분리, 최대알파·별도획 누적·양쪽 독립 채널을 확인해. Worker/직접 렌더의 네 시안 픽셀 일치도 별도 확인. 30연속 거칠기 변경에서 마지막1.25 반영·조절부1.25·타이머 진행 확인. 검증 러너의 초기 페이지 대기 누락1회는 test infrastructure로 분리했고 준비 후 정상 실행했어.
- **서버:** 기존 내부 Wi-Fi8150·동일HTML 경로 유지, 현재 전용 Node PID22360. 명령·포트 소유자를 확인한 뒤 해당 서버만 재시작했어. 원본207435바이트와 HTTP SHA256 일치, Cache-Control no-store, 루트302/다른 파일·상위경로404/쓰기405 유지. 방화벽·외부 터널 변경 없음. r3 페이지의 실제 HTTP Worker 실행 확인. 검토 전 임의 종료하지 마. 종료 시 현재 명령·포트 소유를 다시 확인해야 해.
- **보호·변경·Git:** SAFE38/38·기존 보호48/48 SHA256 일치, 기준 재생성 없음. 기존 day150 HTML 직접 보완과 기존 HANDOFF 상단 기록만 변경, 기존 미커밋 내용 보존. 중복 HTML·새 Markdown·저장소 QA 자료 없음. 검증 스크립트·스크린샷은 기존 저장소 밖 임시 QA 폴더에 있어. main HEAD=origin/main 추적ref=666ec4df18da986b2f97a9942d72286a44f24610, 원격 실시간 조회 미실행. 미추적49개 유지, stage/commit/push/PR/브랜치 생성 없음. 전역 ignore 접근 경고는 설정 변경 없이 보존. 민감정보 훅 활성 확인. Android·Room20·저장형식·C4·JPG/PNG·사용자 데이터·기기 백업 무변경, TEST-COVERAGE-MAP 변경 없음(앱 테스트 범위 불변).
- **검증 영역·남은 범위:** 로컬 자동검증 실행(브라우저 모사·실제HTTP·터치 이벤트·구문/해시). Android 빌드/JVM·실기기 instrumentation·신규 CI 미실행(목업 범위 밖), Android Emulator 미사용. 새 거칠기 옵션의 실제 스마트폰 가독성·터치감·취향·긴 획/다른 브라우저/저사양 성능·기기 peak메모리·216전체 스트레스 미검증. 12×의RGBA20.3MiB·작업배열 상한약101.3MiB와 Worker미지원 브라우저의 동기 대체 경로 입력 지연 가능성은 남아 있어. 자동 Android 구현이나 최종 디자인 확정으로 넘어가지 마.

---

# HANDOFF — 2026-12-02 150일차 B 추가: 모바일 관찰 환경 r2 (STOP 2 · 사용자 스마트폰 QA 대기)

- **현재 승인·종료:** 수동 표준 모드로 기존 단일 HTML의 모바일 조작·확대 관찰 환경과 기존 전용 서버만 보완했어. 형광펜 디자인 확정·Android 구현 승인으로 확대하지 않아. STOP 2 유지. 사용자의 실제 스마트폰 검토를 기다려.
- **모바일 기본 배치:** 700 CSS px 이하에서는 실루엣·재질·직접 그리기 모두 한 시안씩 화면 폭으로 표시하고 영역별 전환 탭을 제공해. 실루엣은 기존 네 기하 비교의 의미를 유지해. 배치 선택으로 기존 나란히 보기도 가능하고 PC 기본 나란히 배치를 유지해. 모사 너비 360/390/412/700에서 단일 캔버스 실제 표시 폭은 각각 342/372/394/682 CSS px, 768/1440은 기존 grid였어. 페이지 가로 넘침 없음. 412/DPR2.625에서 재질·그리기 내부 788px, 표시 394px 확인. 이는 실기기 엽서 실측이 아니야.
- **조작:** 모바일 화면 하단에 접을 수 있는 조절부를 두고 각도·크기 / 경계·바깥 잉크 / 앱 굵기·색·배경 / 기존 프리셋을 전환해. 현재 수치를 동기화해 보여주고 집중 관찰창 옆에도 잉크 조절부를 제공해. 기존 범위·초기값·프리셋 유지. 예시·직접 그리기에서 집중 보기로 바로 이동하는 버튼 추가.
- **직접 그리기:** 동일 획 배열·ID·시드를 모든 시안이 공유해. 브라우저 touch 자유선·길게 누른 직선/수평 스냅, undo·clear 확인. 최종 HTTP 검증에서 손가락을 댄 상태의 Worker 계산 완료와 종료 전후 ID·시드·픽셀 digest 일치 확인. 내부 touch-action none / 예시 pan-y / 외부 auto, 화면 안내로 그리기와 페이지 이동을 구분해. 진행 중 획의 캔버스 참조를 Worker에 보내던 전송 오류를 찾아 좌표·색·굵기·ID·시드만 보내도록 보완했고 Promise 오류도 검사에 수집해. 마지막 검사 오류 0.
- **집중 관찰:** 현재 예시 또는 직접 그린 획을 선택하고 위·아래 긴 가장자리, 시작, 끝, 내부, 실제 선분 교차점으로 이동할 수 있어. 교차점이 없는 획은 없다고 안내해. 선택 영역 192 논리 좌표를 화면 폭에 맞춰 6×/12× 고해상도 재렌더하며 화면 확대 1/1.5/2/3배 제공. 기존 앱 크기 대응·물리 1:1·저해상도 픽셀6배·6×/12× 물리1:1 재렌더도 유지. 화면에 단순 이미지 확대인지 고해상도 재렌더인지 구분해 표시해.
- **위치·배율 유지 검증:** 실제 8150 HTTP 페이지의 412px 모사에서 기준/A/B/C의 엽서 rect(394px)·페이지 scrollY 동일. 집중 보기 시안 전환에서 중심(962.50,413.46), 논리192 영역, 내부1152px, 표시394px·scrollY 동일. 화면3배(1182 CSS px)에서 내부 scroll(200,250)도 유지. 직접 그린 입력의 시안 전환 후 좌표·시드 데이터 동일. 관찰 대상/각도·크기/앱 굵기를 직접 바꿀 때는 선택한 부분을 다시 찾고, 시안만 바꿀 때는 재중심잡기하지 않아.
- **성능:** 잉크 함수를 그대로 복사한 Blob Worker/OffscreenCanvas에서 계산해. 보이는 영역·선택 시안만 계산, 16ms 입력 묶음과 진행 중 획의 후속 갱신 병합, 설정 변경 시 이전 Worker 취소·세대 확인, 시안 전환/영역 이탈 시 숨은 Canvas 1×1 및 Bitmap close로 버퍼 해제. 고해상도 시안별 캐시 없음. 최종 PC HTTP 관측에서 재질6× 약120~200ms, 12× 마지막 설정 약807ms. 30연속 설정 변경의 최종 edge1.8 반영·조절부1.80·타이머 진행 확인. 이 수치는 PC 관측이고 모바일 처리 시간 보장이 아니야. Worker/OffscreenCanvas 미지원 브라우저는 같은 품질의 동기 대체 경로라 입력 지연 가능. 12× RGBA20.3MiB·작업배열 상한 약101.3MiB 위험은 남아 있어. 브라우저/GPU 전체·실기기 peak 미측정. 기존216조합 연속 스트레스 검사는 전체 재실행하지 않았어.
- **회귀·보호:** 최종 HTTP 브라우저 자체 검사22/22 PASS·JS/Promise 오류0. Worker와 원래 Canvas 경로의 네 시안 선택 영역 픽셀 digest 일치 확인. 기존 기하/노이즈/시드/재질/합성/내장 사진을 포함한 렌더 핵심 소스152,553바이트가 수정 전과 완전히 동일해. SAFE38/38·기존 보호48/48 SHA256 재검증 일치, 기준 재생성 없음. 앱 코드·Room20·저장 형식·C4·기존 JPG/PNG·사용자 데이터·기기 백업 무변경. TEST-COVERAGE-MAP 변경 없음(앱 테스트·보호 범위 불변).
- **서버 현재 상태:** 기존 Wi-Fi IPv4의8150과 동일 HTML 경로 유지. 최종 전용 Node 서버 PID4680, 단일 파일만 제공·루트302·다른 파일/상위 경로404·쓰기405·Cache-Control no-store 유지. Worker 실행에 필요한 worker-src blob:만 CSP에 추가. 재시작마다 명령·포트 소유자 확인 후 해당 서버만 교체했어. 최종 HTTP 본문 SHA256과 로컬 원본 일치, 실제 HTTP에서 Worker 실행·r2 표시 확인. 방화벽·외부 터널·인터넷 공개 없음. 사용자 검토 전 임의 종료 금지. 서버 명령·기동 로그는 기존 저장소 밖 임시 QA 폴더에 있고, 종료 시 현재 PID/명령/포트 소유를 다시 확인해야 해.
- **검증 영역·미확인:** 로컬 자동검증 실행(독립 임시 headless Chrome·모바일 크기 모사·터치 이벤트·구문/보호/HTTP 검사). Android 빌드/JVM·실기기 instrumentation·새 CI 미실행(목업 범위 밖). Android Emulator 사용 없음. 실제 스마트폰 브라우저의 터치감·미세 질감 가독성·저사양/긴 획/타 브라우저·기기 메모리 QA는 미실행/사용자 확인 대기이며 모사 성공으로 대체하지 않아.
- **변경·Git:** 기존 미추적 day150 HTML 직접 보완과 기존 HANDOFF 상단 마감 기록만 변경. 중복 HTML·새 Markdown·저장소 QA 파일 없음. QA 스크립트/스크린샷은 저장소 밖 임시 폴더에 보관. main=origin/main 추적 ref=666ec4df18da986b2f97a9942d72286a44f24610, 원격 실시간 조회 미실행. 시작 미추적49개 유지, 기존 HANDOFF 미커밋 내용 보존. stage·commit·push·PR·브랜치 생성 없음. 전역 Git ignore 접근 경고는 설정 변경 없이 보존. 민감정보 훅 활성 확인.

---

# HANDOFF — 2026-12-02 150일차 B: 형광펜 비교 목업 (STOP 2 · 사용자 비교 대기)

- **승인·범위:** 작업 A의 읽기 전용 조사를 마치고 B의 단일 HTML 비교 목업·자체 검증만 진행했어. 추가 정정에 따라 각도와 굵기 결합 비교를 재질 비교와 분리했어. 디자인·기존 획 적용 정책·Android 구현은 미확정, STOP 2 이후 중단해.
- **산출물:** [day150-highlighter-ink-study.html](mockups/day150-highlighter-ink-study.html). 현행 −30°·100% 고정 실루엣, 각도만 변경, 각도+선택 굵기, 추가 감량 비교. 자유 조절 −45~+45°·45~115%, 연구 초기 +18°·82%. 같은 실루엣의 질감 없음/A/B/C, 3굵기·앱 6색, 방향·곡선·탭·되짚기·자체/별도 교차, 공개 풍경 사진의 밝기 조정, 마우스·터치·길게 누른 직선·스냅, 동일 위치 전환·물리 1:1·픽셀 확대·6×/12× 선택 영역 재렌더를 포함해. 별도 Markdown 보고서나 중복 HTML은 만들지 않았어.
- **재질:** 사각 펜촉 swept convex hull/nonzero·α96/255 유지. A/B/C는 같은 합집합 마스크의 경계 거리장·논리 좌표 연속 노이즈·방향성 옅은 번짐을 공유해. B는 안쪽 농도·접촉 변화, C는 안쪽 시작/이동 끝의 접촉 분포를 더해. 한 획 최종 알파를 만든 뒤 한 번 source-over 합성해. 획 ID의 명시 해시를 진행/완료까지 유지하고 시간·전체 점 목록·전체 길이 정규화는 쓰지 않아. 이 정책은 목업 전용이며 Android 모델은 그대로야.
- **검증 — 로컬 목업 실행:** 임시 프로필 headless Chrome, HTTP 서버·실사용 기기·Android Emulator 미사용. 결정성·지나간 구간·종료 전후·되짚기·별도 획 누적·A/B/C 외곽 동일성 검사 통과. 실제 브라우저 touch 자유선과 mouse 길게 누른 수평 스냅에서 ID/시드 보존, 네 시안 종료 전후 픽셀 해시 일치. 모바일 브라우저 모사 412 CSS px/DPR2.625에서 페이지 가로 넘침 없음. 이는 Android 성능·실기기 감각 QA 근거가 아니야.
- **추가 확인·실행 한계:** 3굵기·6색을 포함한 작은 묶음 36렌더 오류0, 서로 다른 crop에서 같은 논리 위치의 노이즈 일치·좌우 채널 차이 확인. 픽셀 확대192px/6×재렌더1152px/12×재렌더2304px/앱 대응360px 확인. 216조합 연속 스트레스 검사는 CDP Runtime.evaluate 60초 제한으로 종료돼 전체 통과로 기록하지 않아. 동기 재질 계산의 대량 실행·입력 지연 위험은 남아 있고 Android 성능으로 해석하지 마.
- **차이·위험:** 기준안은 Canvas2D의 중복 경계 AA 10픽셀에서 최대 알파4/255 차이(코어·최대 알파96 유지). 재질 거리장은 8방향 근사라 해상도별 AA 차이가 있어. long-press/slop은 웹 연구 상수500ms/8 CSS px이며 Android 시스템값과 다를 수 있어. 공개 발색 사진은 관찰 자료이며 번짐 거리 실측 근거는 아니야. 12×는 논리192 영역의 2304² 픽셀 한 장, RGBA20.3MiB·작업 버퍼 보수 추산101.3MiB(브라우저/GPU 전체·실기기 peak 메모리 미측정). 긴 획·저사양 모바일·다른 브라우저 성능과 사용자 감각 QA는 미검증.
- **보호·Git:** 시작/종료 SAFE38/38·기존 보호48/48 해시 일치, 기준 재생성 없음. `main` HEAD `666ec4d` 유지. 추가 파일은 목업1개, 기존 HANDOFF만 운영 기록으로 갱신. stage·commit·push·PR·브랜치 생성·앱 빌드/설치 없음. 미추적49개=기존 보호48개+새 목업1개(전역 ignore 접근 제한으로 예전 ignored1개도 보임), 사용자 Git 설정은 바꾸지 않았어. Room20·Android 코드·저장 형식·라벨C4·기존 JPG·사용자 데이터·백업·scratchpad 무변경.
- **검증 영역·재개:** Android 로컬 빌드/테스트 미실행(범위 밖), instrumentation 미실행, 신규 CI 미실행, 실기기 감각 QA 미실행/사용자 대기. 다음은 사용자의 목업 비교와 각도·굵기·재질 선택이야. 자동 Android 구현으로 넘어가지 마.
- **추가 승인 — 모바일 검토 서버 유지 중:** 사용자 승인으로 Wi-Fi 내부 IPv4에 TCP8150 서버(PID15320)를 열었어. `/day150-highlighter-ink-study.html` 한 파일만 제공, 루트는 이 경로로302, 다른 파일·목업·디렉터리·상위 경로는404, 쓰기 요청405. PC에서 내부 IP로 GET200·응답181541바이트·원본 SHA256 일치 확인. HTML/각도/시안은 그대로이며 방화벽·전역 설정·외부 터널 변경 없음. 실제 스마트폰 접속은 사용자 확인 대기야. STOP2 유지, 검토 동안 서버를 유지하고 종료 지시를 받으면 해당 PID의 현재 명령·대상 확인 후 그 서버만 종료하고8150 LISTEN 해제를 확인해. 프로세스 재사용 여부를 확인하지 않고 PID만 믿고 종료하지 마.
- **이전 기록과 현재 사실:** 아래 149일차 절의 PR/병합 대기는 당시 기록이야. 현재 로컬·원격 main은 PR #45 merge `666ec4d`, 이전 main CI는 verified-merge 성공이고 전체 재빌드가 아니야. 149일차 백업 현재 무결성·복원은 이번 범위에서 재확인하지 않았어.

---

# HANDOFF — 2026-12-01 149일차: 압착 플라스틱 라벨 C4 재질 구현 (실기기 QA 통과 · PR 대기)

- **현재 승인:** 사용자가 [비교 목업](mockups/day149-label-embossing-study.html)(모바일 검토판 포함)에서 **C4 압착·표면 물성 혼합형**을 최종 확정했어. 구현 방식 B(목업 픽셀 계산 이식 + 라벨별 비트맵 재사용), 기존 엽서 정책 1(모든 라벨에 C4 공통 적용), 신규 Kotlin 파일, Debug 빌드, 실기기 설치(STOP 4 승인), QA 통과 뒤 작업 브랜치 commit·push·PR·필수 CI(STOP 6)까지 승인. **main 병합은 별도 승인 대기.** 저장 형식·Room schema(20) 변경 금지. C1~C3는 연구 자료로 목업에만 남아.
- **구현 — 완료(코드):**
  - 신규 `utils/LabelMaterialShading.kt`(Android 비의존 순수 Kotlin): C4 기준값 상수(`LabelMaterialC4`, 숨은 값 포함 — 가장자리 번짐 0.008em, 밝은 테이프 백화 기운 0.14, 빛 (-0.55,-0.55,0.63) 정규화, 시드 149/+7/+21), 목업과 같은 `hash2`(JS `Math.imul`·`>>>` 재현)·값 노이즈·요철·상자 블러 3회·중앙차분 법선·응력 백화(굵은 격자)·경사면 명암·Blinn 반사·글자 위 요철 40%·캔버스 반올림 규칙. 행마다 checkpoint로 취소 확인.
  - `utils/LabelStickerRenderer.kt`: `renderBitmap()`이 직각 테이프 면(기존 그라데이션·단면 음영·얇은 반사선 + 유광띠 6~52%·정점 38%·α0.17, 절단면 반사선 α0.20/0.028em·0.012em 안쪽, 안쪽 어두운 선 α0.26/0.022em) 위에 글자 마스크를 만들어 재질 엔진을 돌린 비트맵을 돌려줘. `draw()`(저장 경로)는 그 해상도로 새로 그려 보간 Paint로 붙이고 바로 해제. `drawProvisional()`은 첫 표시용(같은 직각 테이프 면 + 평평한 문자색 글자). 크기 함수(`labelWidthPx`/`labelHeightPx`)·글자 배치·자간은 그대로. 옛 "흰색↖·검정↘ 밀어 찍기"와 둥근 모서리(0.10em)는 제거.
  - `ui/components/LabelStickerContent.kt`: 라벨마다 `remember`한 `LatestLabelMaterial`이 `LaunchedEffect(문구·팔레트·글자px)`로 `Dispatchers.Default`에서 비트맵을 만들고 화면은 붙이기만 해. 위치·회전·들림·선택은 키에 없어 재계산 없음. 새 입력이 오면 이전 계산은 checkpoint에서 실제로 멈추고, 늦게 끝난 옛 결과는 반영 안 됨. 전역 캐시 없음, 화면에 쓰던 옛 비트맵은 그리기 스레드 참조 가능성 때문에 recycle하지 않고 GC에 맡김.
  - **첫 표시 방식(임시, QA에서 결정):** 처음 붙는 라벨은 비트맵이 오기 전 몇 프레임 동안 직각 테이프 면 + 평평한 글자로 보여(로딩 표시·애니메이션 없음). 문구·색 수정 중에는 같은 글자 크기의 이전 비트맵을 가운데 맞춰 잠깐 유지.
  - `ui/detail/LabelStickerItem.kt`: 쓰지 않게 된 모서리·밀어 찍기 상수 4개 제거(설명 주석으로 대체). 직렬화·파싱 무변경.
  - `PostcardImageExporter`·`DetailScreen`·`LabelStickerDetailScreen`·`LabelStickerPlaceInteraction` 무변경(공용 렌더러 경유). 들림 그림자(`decorationLiftShadow`)는 그린 내용 실루엣을 쓰므로 자동으로 직각을 따라가(코드 확인, 실기기 미확인).
- **기존 엽서(정책 1):** 이미 저장된 JPG·사진·상태 파일은 그대로. 기존 엽서를 다시 열면 라벨이 C4로 보이고, 사용자가 직접 다시 저장할 때만 새 JPG에 반영. 위치·회전·크기·색·문구 보존(크기 함수 불변). 일괄 변환·자동 재저장 없음.
- **목업과 남는 차이:** 글꼴(브라우저 vs 기기 MONOSPACE BOLD·한글 CJK), 테이프 면 알파는 8비트 정수로 반올림(예 0.17→43/255), 회전은 비트맵 양선형 보간(목업도 동일 방식). 잔 요철 0.026em은 화면에서 약 1px·저장에서 약 2px라 화면이 더 곱게 보일 수 있어.
- **자동 검증 — 실행/통과:** `testDebugUnitTest assembleDebug`(Gradle 9.9.1/Zulu17) 성공. XML **1400/1400·156 suites·실패/오류/skip 0**(148일차 1366 + 신규 34: `LabelMaterialShadingTest` 17·`LabelStickerRendererC4Test` 9·`LatestLabelMaterialTest` 8). 목업 대조는 승인 HTML의 함수 소스를 Node로 직접 실행한 기준값(합성 마스크, 4가지 테이프)과 채널 차이 ≤1. 첫 실행 1건 실패는 테스트 자체(runBlocking 한 스레드 블로킹 대기) — production 아님. 기존 `LabelStickerItemTest` 23·`DecorationLiftStructureTest` 6·`DecorationRenderDay147Test` 4 통과. TEST-COVERAGE-MAP 149일차 절 갱신. instrumentation 21건 무변경, `assembleDebugAndroidTest`는 이번에 실행 안 함. emulator 미사용.
- **실기기 — 실행(SM-S936N, 사용자 승인 `adb install -r`):** 설치 전 앱 미실행 2회 확인, 앱 데이터 169개 파일을 저장소 밖 홈 폴더 `postcard-device-backup-day149.*`에 tar로 복사하고 압축 해제 해시 169/169 일치(복원은 미검증). 설치 APK SHA-256 = 로컬 빌드(`7d44374c…`), firstInstallTime 10/05 유지, 설치 전후 169개 해시 변화 0. 백업 중 Git Bash 경로 변환으로 첫 목록 전송이 실패했고 기기에 잔여 파일 없음을 확인, 두 번째 임시 목록은 삭제.
- **사용자 QA(테스트 엽서만 저장):** C4 재질(요철·유광띠·압착 백화·직각·절단면) "목업과 비슷", 기존 엽서 라벨 위치·각도·크기·문구 그대로, 첫 표시 평면→C4 전환과 수정 중 이전 비트맵 유지 "거의 안 보여" → **현재 방식 확정**, 끌기·회전·들기·빠른 입력·색 변경·저장 "부드럽고 선명", 테스트 엽서 저장 JPG "화면과 같아". QA 뒤 기기 데이터: 기존 파일 중 엽서·라벨·사진 변화 0, 새 파일은 테스트 엽서(53) 사진·초안 2개, 바뀐 것은 DB wal/shm·앱 시스템 파일. crash 버퍼 앱 크래시 0.
- **실측(읽기 전용, QA 세션 전체 기준이라 라벨만의 값 아님):** `meminfo` TOTAL PSS 231MB·Native 53MB·Graphics 36.7MB. `gfxinfo` 1968프레임, janky 4.27%, 50/90/95/99th 9/14/20/57ms, Slow UI thread 69. 렌더 1회 ms는 로그가 없어 직접 측정 못 함(체감 QA로 대신).
- **미검증·위험:** 라벨 렌더 1회 시간과 라벨 전용 메모리는 분리 측정 못 함(세션 전체 수치만 있음, 비교 기준값 없음). 저장(`Dispatchers.IO`)에서 라벨 수만큼 순차 계산이라 라벨이 많으면 저장 시간이 늘 수 있어. Robolectric 글꼴은 기기와 달라 실제 글자 모양은 자동 보호 밖.
- **데이터/보호:** 사용자 DB·엽서·사진 접근 없음. SAFE 38/38 일치. 기존 미추적 보호 자료 48/48 일치 — 기준 48 = 미추적 47 + ignored 1개(148일차 절과 같음)이고, 현재 미추적 목록 48 = 그 47 + 이번 목업 1개야.
- **Git:** 브랜치 `feature/day149-label-embossing-study`(`2e4f03e` = `origin/main`에서 생성). 이 절은 commit 전 작성이야. PR 번호·CI 결과는 대화 완료보고에서 확인해. 포함 범위: 수정 4(`LabelStickerRenderer.kt`·`LabelStickerContent.kt`·`LabelStickerItem.kt`·TEST-COVERAGE-MAP) + HANDOFF, 신규 4(`LabelMaterialShading.kt`·테스트 3) + 목업 HTML 1(미추적). 모바일 검토용 서버는 종료 상태.
- **재개 조건·다음:** main 병합은 사용자 명시 승인 대기 → 승인 시 Merge commit·main CI·동기화·브랜치 정리. 백업 `postcard-device-backup-day149.*`은 지우지 마.
- **기록 정정:** 아래 148일차 절의 "PR 대기"는 작성 당시 상태야. 실제로는 PR #44가 main에 Merge commit `2e4f03e`로 병합됐어.

---

# HANDOFF — 2026-11-30 148일차: 편집·안내 대화창 직각 정비 (실기기 QA 통과 · PR 대기)

- **현재 승인:** STOP 1 조사 30항목 중 사용자가 1~17번·20번을 승인했어. 꾸미기 대화창 10곳(글귀·배경 직접 고르기·텍스트 스티커 추가/편집·라벨 만들기/편집·테이프 기본/커스텀/편집·도장)과 입력칸 5개, 글귀 안내 띠, 테이프 색 대상 토글·색칩, 도장 미리보기 판, 스티커 통 빼기 확인창을 직각(`RectangleShape`)으로 바꿨어. 엽서 삭제·미래로 보내기 확인창은 Material 기본(28dp·기본 바탕)에서 직각 + `PaperSurface` 바탕 + `InkPrimary` 제목·본문(삭제 버튼 `GalleryDangerRed`, 보내기 버튼 `SunsetGold`, 취소 버튼 그대로). 저장 결과 창 4곳 공용 모서리 4 → 0dp(종이색·DangerRed 제목 그대로). 작업 브랜치 commit·push·PR·필수 CI까지 승인, **main 병합은 별도 승인 대기**.
- **바꾸지 않음:** 18 미래 우편 날짜 선택창, 19 `DecorationPresetTile` 공용 부품, 21~26 의도 채택 요소(갤러리·책갈피 4dp 창, 테이프 사각 체크, 원형 스와치·슬라이더, 편집 화면 선택 테두리, Snackbar), 전역 테마 shape. 대화창 위치·크기·여백·입력·버튼·뒤로가기·바깥 터치·스크롤 그대로. 렌더러·exporter·데이터 코드 변경 없음.
- **후속 후보(미착수, 기록만):** 27 "사진에서 색 가져오기" 버튼 12dp, 28 사진 가져오기 하단 시트(위 28dp·항목 14dp)·공유 미리보기 시트 16dp, 29 카메라 화면 버튼·안내(12~20dp)·갤러리 검색칸 14dp·미래 우체통 버튼, 30 대화창 확인·취소 버튼의 알약형 누름 효과(버튼 인터랙션 별도 검토 때).
- **자동 검증 — 실행/통과:** `testDebugUnitTest assembleDebug assembleDebugAndroidTest --no-daemon --max-workers=1`(Gradle 9.9.1/Zulu17) 성공. XML **1366/1366·153 suites·실패/오류/skip 0**(147일차 1364 + 신규 `RectangularDialogDay148StructureTest` 2). `DecorationControlsDay147StructureTest` 저장 결과 창 기대 모서리 4 → 0(검사 강도 그대로). `git diff --check` 통과, Room schema 20 그대로. TEST-COVERAGE-MAP 148일차 절 갱신. instrumentation 21건은 컴파일만, 실행 안 함. emulator 미사용.
- **실기기 — 실행(SM-S936N, 사용자 승인 `adb install -r`):** 설치 전 앱 미실행 확인, 앱 데이터 167개 파일을 저장소 밖 홈 폴더 `postcard-device-backup-day148.*`에 tar로 복사하고 해시 일치 확인(복원은 미검증). 설치 APK SHA-256 = 로컬 빌드(`a339cf6b…ff88b`), firstInstallTime 10/05 유지, 설치 전후 167개 해시 변화 0. 사용자 QA: "다 확인했어, 직각 괜찮고 문제 없어". QA 뒤 crash 버퍼에 앱 크래시 0. 작업자는 화면을 직접 조작·캡처하지 않았어.
- **미검증:** 저장 결과·실패 창의 실제 직각 모습(고의 실패 유도 금지라 실패 창은 못 띄움), 큰 글자 환경, 백업 복원.
- **데이터/보호:** 사용자 DB·엽서·사진 접근 없음, 실제 삭제·스티커 제거·미래 발송 실행 없음. SAFE 38/38(`docs/ai/privacy-rewrite/protected-baseline.json`) 일치. 기존 미추적 보호 자료 48개(미추적 47 + ignored `.claude/settings.local.json`) 48/48 해시 일치.
- **보호 자료 기준 파일:** 기존 미추적 48개의 기준 해시는 145일차 원본을 그대로 복사한 `~/postcard-memory-local-protection/untracked-baseline-day145.json`(저장소 밖, Git 비추적)을 써. 다시 만들거나 덮어쓰지 마. SAFE 38개는 기존대로 `docs/ai/privacy-rewrite/protected-baseline.json`.
- **Git:** 브랜치 `feature/day148-rectangular-ui-refinement`(`origin/main` `47ce43f`에서 생성). 이 절은 commit 전 작성이야. PR 번호·CI 결과는 대화 완료보고에서 확인해. main 병합은 사용자 명시 승인 대기.
- **기록 정정:** 아래 147일차 D 절의 "PR 대기"는 작성 당시 상태야. 실제로는 PR #43이 사용자 승인으로 main에 Merge commit `47ce43f`로 병합됐고 브랜치도 정리됐어.

---

# HANDOFF — 2026-11-29 147일차 추가 D: 승인된 꾸미기 디자인 구현 (실기기 QA 통과 · PR 대기)

- **현재 승인(작업지시 D):** 테이프 칩 C(사각 체크 목록형)·테이프 개선 표기·저장 실패 창 종이색+4dp·글귀 A(절제된 종이 패널)·날짜 B(인쇄 날짜형)·낙서/점선 A(곡선 보간)·형광펜 B(비스듬한 사각 펜촉)를 구현했어. 마스킹테이프 재질·배경 안쪽 흰 테두리는 **기준 유지**라 손대지 않았어. 신규 디자인은 기존 엽서에도 적용(렌더러 공용), 저장된 JPG·원본 사진·입력 데이터·Room schema·저장 형식은 그대로. 대화창 C(하단 편집 작업대형)는 구현해서 실기기로 봤는데, 사용자가 "기존처럼 돌리는 게 좋겠어, 이상해"라고 해서 **되돌렸어**. 꾸미기 창 10곳은 기존 둥근 AlertDialog·상자형 입력칸 그대로이고 공용 부품 파일도 삭제했어. 다른 대화창 안은 사용자 결정 전까지 미착수. **main 병합은 별도 승인 전 보류.** commit·push는 이번 지시에 없어서 미실행.
- **구현 — 완료(코드):**
  - 엽서 렌더러(`PostcardRenderSpec`, 화면 미리보기·저장 exporter 공용): 글귀 판 반경 34→8, 그림자 (+12,+14)·알파55 → (+4,+8)·알파18, 글자·배치·▼ 그대로(어두운 오버레이 판도 반경 8). 날짜 흰 판 제거, 잉크는 배경 밝기 0.48 기준 `#46392E`/`#EFE4D2`, 자간 0.08em, 위치·크기·형식 그대로. 펜·점선은 저장된 점을 지나는 중점 2차 곡선(`smoothDoodlePath`, 새 점 없음, 첫·끝 점 정확). 형광펜은 길이=굵기·두께 0.32·-30° 사각 펜촉이 지난 자리를 한 번에 칠해(`highlighterNibPath`). 한 획 안 겹침은 한 번 칠한 농도 그대로이고 다른 획끼리는 알파가 쌓여 진해져. 목업 B의 multiply 합성은 **적용 안 함**(편집 화면 낙서 Canvas가 투명 레이어면 화면·저장 결과가 갈라질 위험이 있어서). 지우개 판정 그대로.
  - 테이프 무늬·가장자리 선택: 상자 칩 → 레이아웃 선택과 같은 왼쪽 사각 체크 + 글자 2열(`MaskingTapeCheckGrid`). 표기 `무늬 없음/모서리 자름/한쪽 찢김/양쪽 찢김`(저장 enum 이름 그대로, 표기는 화면 전용).
  - 저장 결과 창(`SaveResultAlertDialog`, 실패 3곳·완료 1곳 공용): 바탕 PaperSurface, 모서리 4dp, 본문 InkPrimary.
- **자동 검증 — 실행/통과(되돌린 뒤 최종):** `testDebugUnitTest assembleDebug --no-daemon --max-workers=1`(Gradle 9.9.1/Zulu17) 성공. XML **1364/1364·152 suites·실패/오류/skip 0**(`@Test` 1364 일치). 신규 `DecorationRenderDay147Test` 4(실제 픽셀)·`DecorationControlsDay147StructureTest` 2(구조). `git diff --check` 통과. TEST-COVERAGE-MAP 147일차 절 갱신. instrumentation 21건 무변경·미실행, emulator 미사용.
- **실기기 — 1차 설치·QA(작업대 포함 빌드, 18:36):** 사용자 승인 후 SM-S936N에 `adb install -r`(같은 package/서명, 제거 없음, firstInstallTime 10/05 유지). 설치 전 앱 데이터 167개 파일을 저장소 밖 홈 폴더 `postcard-device-backup-day147.*`에 tar로 복사하고 해시 일치를 확인했어(복원은 미검증). 설치 전후 167개 해시 변화 0, 설치 APK 해시 = 로컬 빌드. 사용자 QA: 테이프 사각 체크·표기 "괜찮아", 기존 엽서 글귀·날짜(무늬/어두운 배경 포함)·낙서·형광펜 "잘 읽히고 좋아", 저장 이미지 "화면과 같아", 작업대 창 "이상해 → 기존처럼"(→ 되돌림). 저장 실패 창 실제 바탕은 띄우지 못해 미확인.
- **실기기 — 2차 설치·QA(되돌린 최종 빌드, 18:47):** 사용자가 앱을 닫은 뒤(첫 확인 때 실행 중이라 설치를 멈췄어) 새 백업 `postcard-device-backup-day147b.*`(167개 해시 일치)을 만들고 `adb install -r`로 설치했어. firstInstallTime 10/05 유지, 전후 167개 해시 변화 0, 설치 APK = 로컬 빌드. 사용자 확인: 꾸미기 창이 예전 둥근 창·상자형 입력칸으로 돌아왔고 테이프 사각 체크 목록은 유지돼. 저장 실패 창 실제 바탕은 여전히 미확인.
- **재개 조건·다음:** 사용자 승인 범위로 commit·push·새 PR·필수 CI까지 진행해(이 절은 commit 전 작성). PR 번호·CI 결과는 대화 완료보고에서 확인해. main 병합은 별도 승인 대기. 테이프 위치·사진 스티커 모서리 불일치는 별도 작업(미착수).
- **데이터/보호:** 앱 코드는 사용자 DB·엽서·사진에 접근하지 않음. Room schema 20·저장 형식 무변경. 새 미추적은 테스트 2개뿐이고 기존 미추적 자료는 건드리지 않았어.
- **Git:** 브랜치 `feature/day146-decoration-refinement`, commit 전 HEAD `65ad2ad`(origin과 같음). 146일차 B(`0f73a9a`·`8244f80`)와 147일차 D 변경을 한 PR로 올려.

---

# HANDOFF — 2026-11-28 146일차 추가 B: 근본 꾸미기 기능 정비 (STOP 1 — 디자인 선택 대기)

- **현재 승인:** 꾸미기 개선 작업 진행 승인. 이번 단계 승인 범위는 ① 기본 사진 스티커 저장 불일치 수정 ② 저장 실패 제목 색 정비 ③~⑨ 비교 목업까지. **신규 디자인 선택, 과거 엽서 외형 변경 허용, 저장 형식·Room 변경은 미승인.** 로컬 체크포인트 commit만 승인(push·PR 미승인).
- **브랜치 분리:** `feature/day146-decoration-refinement`를 `origin/main` `68260cf`에서 생성(새 worktree 없음, upstream 추적 해제해 main 오push 방지). 인트로 PR #42(`feature/day146-intro-film-texture`, head `ee9530b`)는 그대로 두었고, 이 브랜치에는 PR #42 변경(인트로 재질·146일차 인트로 HANDOFF 절)이 **없음**. 로컬 체크포인트 commit `0f73a9a`(push 안 함).
- **선행 조사(읽기 전용):** 꾸미기 탭 7개(사진·배경·글귀·스티커·테이프·도장·낙서). 사진 레이아웃·오림 4종·라벨 엠보싱·도장 잉크 닳음·하단 탭·종이 라벨 막대·`EditorSlider`·`EditorTextAction`은 유지 대상. 엽서는 완성 이미지가 아니라 저장값으로 열 때마다 다시 그려져서 **렌더러를 바꾸면 과거 엽서 모습도 바뀜**(이미 갤러리에 저장된 JPG는 별개).
- **① 기본 사진 스티커 — 수정 완료:** 7/4 `7f7e647`이 화면의 검은 3dp 테두리만 지우고 저장(`PostcardImageExporter`)엔 남겨 화면과 저장 이미지가 달랐어. Robolectric native graphics로 재현(가장자리 픽셀 `#000000`) 후 저장 쪽 테두리와 `STICKER_BORDER_WIDTH_RATIO` 제거, 그리기를 `drawDefaultPhotoSticker`로 분리. 모서리 비율·크롭·회전·대칭, 다른 오림 4종·배경 제거 경로, 화면 쪽은 그대로. 저장된 스티커 데이터·JPG 변경 없음.
- **① 관련 미수정 발견:** 기본 스티커 모서리가 화면은 고정 16dp, 저장은 크기 비례(16/120)라 스티커 크기를 바꾸면 둥글기가 조금 다름. 범위 밖이라 기록만.
- **② 저장 실패 제목 — 수정 완료:** 편집 화면 저장 실패 창 3곳(갤러리 저장·배경·레이아웃) 제목 코랄 `#FF7F8E` → `GalleryDangerRed`(`#C0392B`). 문구·동작 그대로. 테마 `error`·카메라 화면 코랄 안내는 범위 밖이라 그대로. `SaveResultAlertDialog`는 바탕·모서리를 지정하지 않아 Material 기본값(바탕 `#ECE6F0` 추정, 28dp)일 가능성 — 코드 추정, 실기기 미확인, 대화창 결정과 함께 판단.
- **③~⑨ 비교 목업(HTML 재현, 실제 캡처 아님, 가상 사진·글귀):**
  - [decoration-controls-day146.html](mockups/decoration-controls-day146.html): 대화창 기준/A 4dp/B 종이 편집 도구/C 편집 작업대(키보드·큰 글자 전환), 테이프 칩 기준/A 종이 라벨/B 실제 견본/C 사각 체크 목록, 테이프 표기 비교(무늬 없음·모서리 자름·한쪽 찢김·양쪽 찢김 — 저장 enum 그대로), 저장 실패 창 전후.
  - [decoration-materials-day146.html](mockups/decoration-materials-day146.html): 글귀 패널(기준: 반경 34·번짐 없는 (+12,+14) 그림자·▼) A/B/C, 날짜 패널(기준 잉크 `#463A44`) A/B/C, 한 엽서 조합, 마스킹테이프 A 화지/B 반투명 접착/C 손으로 찢은(가장자리 4종 확대), 낙서 A 곡선 보간/B 획 끝·사각 펜촉, 배경 안쪽 흰 테두리 현재/옅게/없음, 기존 엽서 영향표.
- **과거 엽서 영향(결정 필요):** 글귀·날짜·안쪽 테두리·낙서·테이프는 렌더러만 바꾸면 과거 엽서도 바뀜. 새 엽서에만 적용하려면 글귀·날짜·테두리는 Room 컬럼(schema 21 + migration), 테이프·낙서는 꾸미기 줄 필드 추가(저장 형식 변경) — 모두 별도 승인. 대화창·칩·문구는 엽서 외형 영향 없음. 글귀 흰 판·그림자·▼와 안쪽 테두리는 7/3 `688dd5b`부터 있던 초창기 디자인(의도 기록 없음).
- **로컬 자동검증 — 실행/통과:** `testDebugUnitTest assembleDebug --no-daemon --max-workers=1` 성공. XML **1351/1351·149 suites·실패/오류/skip 0**(main 1347 + 신규 4; PR #42의 1354와 다른 브랜치). 신규 `PhotoStickerDefaultExportTest` 3건(실제 픽셀)·`SaveResultDialogColorStructureTest` 1건. 기존 `SaveErrorDialogStructureTest`의 고정 기대색 3곳을 승인된 새 색으로 갱신(검사 방식 그대로). `git diff --check` 통과, Room schema 20 그대로. TEST-COVERAGE-MAP은 디자인 구현 마감 때 함께 갱신 예정(미갱신).
- **실기기 — 미실행(보호):** 147일차 인트로 동적 QA 전까지 설치·Run·Apply Changes·adb install·instrumentation·앱 실행 자동화 금지. 현재 `app/build/outputs/apk/debug/app-debug.apk`는 이 꾸미기 브랜치 빌드라 **설치 금지**. 폰의 인트로 최종 APK·방문 기록 그대로.
- **데이터/보호:** 사용자 DB·엽서·사진 접근 없음. SAFE 38/38(`docs/ai/privacy-rewrite/protected-baseline.json`) 일치, 기존 미추적 48/48은 145일차 로컬 기준과 일치(그 이후 변화는 이 기준으로 알 수 없음).
- **병합 시 주의:** PR #42 병합 후 최신 main을 이 브랜치에 반영하면 이 HANDOFF 맨 위(146일차 인트로 절과 이 절)가 같은 자리라 충돌이 예상돼. 해결은 두 절을 모두 남기는 것(이 절을 위로)이고, 실제 충돌이므로 반영 전에 사용자에게 보고 후 진행.
- **147일차(2026-11-29) main 반영 — 완료:** PR #42가 사용자 승인으로 main에 Merge commit `6c93ec7`로 병합됐고(main CI `verified-merge` 성공, 인트로 브랜치 로컬·원격 삭제), 이 브랜치에 최신 main을 Merge commit `b4c22b7`로 반영했어(rebase·force push 없음). 충돌은 이 HANDOFF 맨 위 한 곳뿐이라 예고대로 두 절을 모두 남겼어(이 절 위, 146일차 인트로 절 아래). 반영 뒤 인트로 파일·TEST-COVERAGE-MAP은 main과 동일, 꾸미기 코드·테스트·목업 2개는 `8244f80`과 동일, `0f73a9a`·`8244f80` 둘 다 이력에 포함. Room schema 20 그대로.
- **147일차 회귀 검증 — 실행/통과:** 통합 후 `testDebugUnitTest assembleDebug --no-daemon --max-workers=1`(Gradle 9.9.1/Zulu17) 성공. XML **1358/1358·150 suites·실패/오류/skip 0**(= main 1354 + 꾸미기 4, `@Test` 1358과 일치). `IntroFilmMaterialTest` 7·`PhotoStickerDefaultExportTest` 3·`SaveResultDialogColorStructureTest` 1·`SaveErrorDialogStructureTest` 9 모두 통과. Debug APK 성공. SAFE 38/38·기존 미추적 48/48 해시 일치, 새 미추적 0. 이 APK(인트로+꾸미기 통합 빌드)도 **설치는 별도 승인 전 보류**. 실기기·instrumentation 미실행. TEST-COVERAGE-MAP의 꾸미기 4건 반영은 위 계획대로 디자인 구현 마감 때.
- **재개 조건·다음:** ① ~~11/29 인트로 동적 QA → PR #42 병합 승인 → main 동기화 → 이 브랜치에 main 반영·회귀 검증~~ 147일차 완료(인트로 동적 성능·접근성·저사양 기기는 미검증 유지). ② 사용자가 목업에서 항목별 안 선택 + 과거 엽서 변경 허용 여부 결정. ③ 승인된 디자인만 단위별 구현 → 실기기 QA(기본 스티커 저장 이미지·저장 실패 창 실제 바탕 포함) → HANDOFF·TEST-COVERAGE-MAP 마감 → 새 PR → 병합 승인 대기.

---

# HANDOFF — 2026-11-28 146일차: 인트로 필름 B안(아날로그 사진 필름) 재질

- **현재 승인:** 사용자가 [비교 목업](mockups/intro-film-texture-day146.html)에서 B안을 고르고, 실기기 정지 화면과 날짜 잉크 `#46392E`를 승인했어. 작업 브랜치 commit·push·PR·필수 CI까지 승인, **main 병합은 147일차 동적 모션 QA와 별도 병합 승인 전 금지**.
- **시작 Git:** `main` = `origin/main` = `68260cfc78661ba418e6a4c72bf885b761a50539`(PR #41 병합), 추적 변경 0. `feature/day146-intro-film-texture` 생성. 새 worktree 없음, 과거 `7b4c2bf` 보조 worktree는 건드리지 않음. 민감정보 훅 활성 확인.
- **조사(앱 실제 구조):** 인트로 필름은 사진 필름이 아니라 아이보리 종이 기록지였어(칸 `PaperSurface`, 기록 칸 `PaperField`+1dp `PaperDivider`, 천공은 `PaperTray` 원을 그린 점). Row drawBehind의 위아래 1dp 선은 칸 배경에 가려 실제로 보이지 않았어. 모션·시간표는 `IntroFilmPlan.kt`(280ms 대기·한 칸 720ms·+45%/칸·최대 2.6배·cubic(.40,0,.12,1)·140ms·손 720ms·260ms·Crossfade 180ms), 같은 날 650ms·모션0 800ms 정지. 시스템 SplashScreen API 없음(창 배경색만). 실제 준비 뒤 인트로가 불필요하게 기다리는 구조는 찾지 못했어(인트로는 고정 시간표로만 끝남).
- **구현:** 신규 `ui/intro/IntroFilmMaterial.kt`가 칸 한 개의 B안 재질만 그려(목업 색·투명도·두께 그대로): 반투명 호박색 세로 농도, 짝홀 Path로 실제로 뚫은 천공과 위 그늘/아래 밝은 단면, 얇은 가장자리 짙은선·밝은선, 칸 노출 면, 칸 번호 고정 시드(목업 mulberry32 이식) 노출 흔적·비네트·먼지, 그레인 타일 2장. `AppIntroScreen.kt`는 칸의 종이 배경·그려진 천공·회색 테두리·가려진 선을 이 재질로 바꾸고, 필름 날짜 잉크만 `#5B5046`→`#46392E`(사용자 선택). 소인·문구·손 도장·모션·배치·전환 코드는 그대로야. 새 이미지·dependency·Gradle·Room 변경 없음.
- **목업과의 차이(사용자 확인):** 칸 가장자리 blur(0.6px)는 반투명 1.2dp 테로 대체. 그레인은 타일 1픽셀=1dp(목업 PC 실제 크기 보기와 비슷하게; 기기 픽셀 그대로면 거의 안 보임). 정지 화면으로 승인받았어.
- **가독성:** 기기 캡처 날짜 주변 실측과 칸 16개 노출 계산 기준, 기존 잉크 대비 3.43~3.88:1 → `#46392E` 4.88~5.52:1. 승인 후 폰에서 진해진 날짜를 확인했어.
- **로컬 자동검증 — 실행/통과:** `testDebugUnitTest assembleDebug --no-daemon --max-workers=1`(Gradle 9.9.1/Zulu17) 성공. XML **1354/1354·148 suites·실패/오류/skip 0**, Debug APK 성공. 신규 `IntroFilmMaterialTest` 7건(TEST-COVERAGE-MAP 146일차 절).
- **실기기 — 실행(SM-S936N, 사용자 승인 `install -r --no-streaming` 2회, 같은 package·서명·schema20):** 두 번 모두 직전/직후 내부 166개 파일 해시 변화 0, 설치 APK와 로컬 빌드 SHA-256 일치. 정지 인트로(같은 날 재실행)·천공 투과·가장자리·갤러리 진입·홈 복귀 정상, 크래시 로그 0. 기기 설정(animator 1.0·font 0.9)은 바꾸지 않았어.
- **성능(같은 기기, 백그라운드 `am kill` 후 `am start -W`, 각 5회):** Cold 중앙 484ms(465~498)→486ms(483~512), Hot 48→41ms. 시작 후 2.5초(인트로+갤러리 첫 화면) 끊긴 프레임 평균 3.3%→3.9%, p99 93~113→105~150ms. PSS 1회 355→368MB. 인트로만 분리한 프레임과 인트로 실제 표시 시간은 미측정. 지시대로 추가 최적화는 안 했어.
- **데이터/보호:** 앱 데이터 삭제·초기화·force-stop·uninstall 없음. QA 뒤 바뀐 내부 파일은 실행 표식(`profileInstalled`·ActivityThread prefs)뿐, DB 해시 동일. 날짜 조작·방문 기록 수정 없음. SAFE 38/38은 `docs/ai/privacy-rewrite/protected-baseline.json` 기준 일치, 기존 미추적 48/48은 145일차 세션 시작 때 저장한 로컬 기준 JSON과 일치(그 이후 145일차 안의 변화는 이 기준으로 알 수 없음). 새 미추적은 이번 작업 파일뿐이고 함께 commit해.
- **147일차로 이월(미검증):** 11/28은 이미 방문 기록이 있어 손 도장 이송을 못 봤어. 11/29 첫 실행에서 실제 필름 이송, 필름·질감 이동 일체감, 손 도장 진입·접촉, 소인 정착, 갤러리 전환, 시스템 애니메이션 끄기, 큰 글자, 가능한 범위의 인트로 구간 성능을 확인해. 날짜 조작·방문 기록 삭제·DB 수정 금지. TalkBack 음성·저사양 기기 미검증. instrumentation 미실행(해당 없음), CONDITIONAL/FORBIDDEN 실행 불가, emulator 미사용.
- **147일차(2026-11-29) 동적 인트로 QA — 사용자 직접 관찰:** 사용자가 11/29 당일 첫 실행에서 손 도장이 찍히는 동적 인트로를 직접 봤어. 이 기억 기준 답변(재현 없음): 필름 이송 중 호박색 질감·천공이 칸과 자연스럽게 함께 움직임, 소인 접촉·정착 괜찮음, 움직이는 동안 날짜 읽힘, 갤러리 전환 괜찮음. 화면 녹화 없음. 당일 첫 방문 기회는 소진됐고, 같은 날 재실행의 정지 인트로는 설계대로라 오류가 아니야. 작업자는 동적 장면을 직접 보거나 측정하지 않았어.
- **147일차 기준 여전히 미검증:** 동적 인트로 구간 성능(프레임·표시 시간), 시스템 애니메이션 끄기, 큰 글자, TalkBack 음성, 저사양 기기, 녹화 기반 프레임 단위 확인. 다시 보려고 방문 기록 삭제·수정, 기기 날짜 변경, 앱 데이터 초기화, 제거·재설치, DB 조작, 인트로 강제 실행 임시 코드는 금지. 추가 동적 검증이 필요하면 사용자 데이터가 없는 격리 환경을 따로 검토해.
- **Git 마감:** 이 절은 commit 전 작성이야. PR #42(head `ee9530b`, base `68260cf`, 필수 `build-and-test` 전체 검증 성공)에 147일차 QA 기록 commit을 더해. 새 head·CI는 대화 완료보고에서 확인해. main 병합은 사용자 명시 승인 대기.

---

# HANDOFF — 2026-11-27 145일차: 기억 저울 B안 질감(오래된 우체국) 적용

- **현재 승인:** 사용자가 질감 비교 [목업](mockups/memory-scale-texture-day145.html)의 B안을 고르고, 실기기 확인 뒤 하단 영어 문구 `MEMORY POST OFFICE` 제거를 조건으로 최종 승인했어. 추가 디자인 탐색은 하지 않아. 작업 브랜치 commit·push·PR #41 갱신까지 승인, **main 병합은 별도 승인 전 금지**.
- **시작 Git:** `feature/day144-memory-scale` = origin = `b227ec9514ae4ae7078303778ef219c0f3069bc1`, origin/main `6c2aa0d`. 추적 변경 0, PR #41 OPEN·CI 성공·CLEAN. 새 worktree 없음.
- **조사 결과(투박함 원인):** ① 모든 부품이 단색이라 빛 방향이 없었어. ② 2~3px 진갈색 외곽선이 만화 같은 인상을 주고, 엽서 층마다 테두리가 있어 줄무늬 막대처럼 보였어. ③ 종이 타일이 그림 좌표 배율 탓에 약 2.6배 확대된 채 6~8%로 깔려 사실상 보이지 않았어.
- **구현(`MemoryScaleDrawing.kt`만, 기하·모션 동일):**
  - 본체: 세로 명암·좌우 빛·윗곡선 반사, 무광 도장 알갱이, 외곽선 1px/70%.
  - 받침대·받침판: 윗면/앞면 경계, 반사선, 피스톤에 지는 그림자(받침대와 같이 이동).
  - 피스톤: 가로 원통 명암만 써서 길이가 바뀌어도 무늬가 늘어나지 않아. 본체 입구에 고정 칼라.
  - 눈금판: 종이 타일을 갤러리 배경과 같은 360dp 결로 보정해 42%, 금속 링·안쪽 그늘. 눈금 굵기(큰 눈금 1.4·작은 눈금 0.8)만 정리하고 위치는 그대로.
  - 바늘: 같은 각도로 도는 화면 기준 오프셋 그림자, 반사선, 볼록한 축 머리.
  - 엽서 더미: 층별 미세 색 차이, 아래 가장자리만 옅은 선, 윗면 종이 결, 접촉 그림자.
  - 하단 영어 문구와 그 전용 테두리 Paint를 제거하고 대체 장식은 넣지 않았어.
  - 그림자는 흐림 없이 오프셋 도형·그라디언트로만 그려. Brush·Path는 drawWithCache에서 한 번 만들고, 64×64 알갱이 타일은 `remember`로 composition당 한 번만 만들어.
- **유지:** `MemoryScaleModel.kt`(400ms 접촉·2400ms 정착·감쇠·눈금 확장)와 화면 배치, 기간 선택, 미래 우체통은 그대로야. `GalleryScreen.kt`는 종이 타일 크기 상수를 `private`→`internal`로 바꾼 한 줄뿐이야. 새 이미지·dependency·Gradle·Room 변경 없음. 보호 자료 `postcard_paper_fiber_tile.png`는 사용하지 않았어.
- **로컬 자동검증 — 실행/통과:** 최종 `testDebugUnitTest assembleDebug --no-daemon --max-workers=1`(Gradle9.9.1/Zulu17) 성공. XML **1347/1347·147 suites·실패/오류/skip0**, Debug APK 성공. `MemoryScaleWiringStructureTest` 1건의 assertion을 새 이름·알갱이 1회 생성·영어 문구 없음으로 갱신했어(TEST-COVERAGE-MAP 145일차 절).
- **실기기 — 실행(SM-S936N, 사용자 승인 `install -r`, schema20·같은 서명):**
  - 첫 질감판 설치는 기기가 스트리밍 전송본을 파싱하지 못해 세션이 버려졌어. 서명 문제가 아니었고 기존 앱은 그대로였어. 같은 설치를 `--no-streaming`으로 한 번 다시 해서 성공했어.
  - 두 번 설치 모두 직전/직후 내부 149개 파일 해시 변화 0, 설치 APK와 로컬 빌드 SHA-256 일치.
  - 질감판 QA: 기존 화면과 같은 10장 자리에서 정착. 11월 5장·9월 0장·연간 10장·측정 중 연속 기간 전환·페이지 이탈/재진입·우체통 진입/Back·갤러리/책갈피 정상, 앱 종료 오류 0건.
  - 애니메이션 끄기(0으로 바꿨다 1.0 복구)는 즉시 정착. 큰 글자(1.3으로 바꿨다 0.9 복구)에서도 스크롤 없이 우체통까지 표시. 접근성 정보는 "기억 저울, 엽서 N장, 최대 눈금 60장" 유지.
  - gfxinfo는 위쪽 시계 포함 99% 11ms 이내, 지연 0.19%.
  - 문구 제거판: 문구가 사라졌고 외형·전체 10장·월간 5장 모션·semantics가 유지됐어. 오류 0건.
- **데이터/보호:** QA 중 내부 파일 변화는 실행 표식(`profileInstalled`·ActivityThread prefs)과 앱 실행 시 생기는 당일 방문 기록뿐이었고, DB 파일 해시는 설치·QA 전후 같았어. 마지막 읽기 전용 DB 사본에서 schema20·integrity ok·전체 11장/일반 보관 10장을 확인했어. 사본·화면은 저장소 밖 로컬 임시 경로에만 있어. schema19/20 사용자 백업 폴더는 열거나 바꾸지 않았어. SAFE 38/38·시작 미추적 48/48 해시 유지(새 미추적은 이번 목업 1개뿐이고 이번 commit에 함께 넣어).
- **미검증/경계:** TalkBack을 실제로 켜서 듣지는 않았어(접근성 트리만 확인). 기존 버전과 나란히 잰 프레임 비교값이 없어. 저사양 기기 성능은 미검증이야. 실사용 instrumentation 미실행(해당 없음), CONDITIONAL/FORBIDDEN은 실행 불가, emulator 미사용.
- **Git 마감:** 이 절은 commit 전 작성이야. 최종 PR #41 head SHA·CI 결과는 대화 완료보고에서 확인해. 다음은 사용자 main 병합 승인 대기야.

---

# HANDOFF — 2026-11-26 144일차 추가: 기억 저울 B안 실제 앱 적용·화면 간소화

- **현재 승인:** 사용자가 HTML의 B안(2.4초)을 채택하고 실제 Android 적용을 승인했어. 이후 실기기 B안 형태·접촉·반동·정착을 확인하고 남은 QA/Git 마감 진행을 승인했어. 마지막 추가 지시로 **12개월 그래프 완전 제거와 세로 간소화**를 승인했으므로, 아래 조사 당시의 그래프 보존·앱 적용 미승인 상태는 역사 기록이야. main 병합은 여전히 별도 승인 전 금지야.
- **시작/작업 Git:** 기존 `feature/day144-memory-scale`, 시작 HEAD와 origin 작업 브랜치 `df2956d4f980b8e7a075e8a29a125b0454306700`. 새 worktree/프로젝트 없음. 이번 절은 구현 commit 전 작업트리 상태야. commit/push/PR/CI의 최종 결과는 대화 완료보고에서 확인해.
- **앱 구성:** 제목 → 전체/연간/월간 기간 선택 → B안 Canvas 저울 → 실제 장수/최대 눈금 → 기존 미래 우체통. `GalleryMemoryScalePage`·`MemoryScaleDrawing`·`MemoryScaleModel`로 화면/그리기/집계를 분리했어. 새 이미지·dependency·Gradle·Room 변경 없음.
- **B안:** HTML과 같은 400ms 접촉·2400ms 종료, 받침대 w21/d20·바늘 w16/d15, 이동량16·각도−120~120·최대12겹. 같은 하중 시각으로 받침대/피스톤/정착 더미/바늘을 계산하고 종료값을 정확히 맞춰. 최대 눈금 이탈 방지를 위해 응답을 clamp하는 점은 HTML과 달라. 프레임 상태를 draw 단계에서 읽고 Path/눈금/문자 Paint를 캐시해. 대상 id 집합·기간이 바뀌거나 화면 재진입할 때 재생하고, 일반 재구성/정렬/꾸미기 변경은 재생 키를 바꾸지 않아. page/lifecycle 비활성·composition 제거 시 effect가 취소돼. 시스템 animator scale 변경을 관찰해 0이면 즉시 최종 자세야.
- **간소화:** 그래프/펜/20장 막대/초과표시/질감 행렬과 전용 상수를 제거했어. `GalleryPostcardMonth`·`postcardMonthsForYear`는 역할 중심 이름으로 보존하고 실제 연간/월간 집계에서 재사용해. 이미지 참조 조사 결과 기존 gallery 종이 타일은 배경·편집·저울에서 공용이라 제거하지 않았어. 저울은 같은 440 단위 기하를 유지하며 y65~390(440×325)만 표시해 위/아래 빈 공간을 줄였어. 낙하 더미는 화면 위 경계에서 들어오고 접촉 좌표·하중식은 같아. 제목은 페이지 점과 같은 상단 높이를 쓰고, 결과·우체통 간격을 줄였어. 큰 글자/작은 화면은 세로 스크롤로 보호해.
- **실제 집계:** DAO→Repository→GalleryViewModel 기존 흐름 유지. NONE 엽서만 읽고 기본 기간 ALL, 연간/월간은 capturedAt·기기 시간대·선택 연월 기준이야. 60/100/200/500/1000 이후 2·5·10 계열 Long 눈금으로 확장하므로 HTML 10000 입력 제한을 가져오지 않았어. DB/파일에 통계를 쓰지 않아.
- **명칭/호환:** 사용자 기능명과 진입 Composable은 기억 저울/`GalleryMemoryScalePage`. 구 그래프 식별자는 production에서 제거했고 월별 집계는 위 역할 이름으로 정비했어. `GalleryPageFormat.DENSITY`와 `.name` Saver는 그대로 유지해 기존 복원 문자열을 깨지 않아. 픽셀/배경 패턴 Density와 과거 archive는 변경하지 않았어.
- **우체통:** 기존 봉투·종이·도착/D-day·semantics·`onOpenFutureMailbox`/`futureMailbox` 경로를 재사용해. Slot의 `keepVisible` 경로로 글자 크기에 맞는 높이를 확보하며 topGap만8dp로 조정했어. 기존 날짜 포매터 `monthlyGridDayLabelFormatter`와 일반 갤러리/책갈피/방문 달력의 공용 동작을 보존했어.
- **로컬 자동검증 — 실행/통과:** 간소화 전 전체 JVM1362/1362·148 suites·Debug 빌드 성공. 간소화 후 첫 컴파일에서 그래프 사이에 있던 공용 날짜 포매터 누락을 발견해 원문 복원했어. 다음 전체 JVM1347 중 자정 소비자 구조 검사1건이 옛 파일 위치를 가리켜 실패했고, 실제 저울 화면과 GalleryViewModel을 검사하도록 목록을 갱신했어(방문 기록 생성 금지 assertion 유지). 최종 `testDebugUnitTest assembleDebug --no-daemon --max-workers=1` 성공(Gradle9.9.1/Zulu17), XML **1347/1347·147 suites·실패/오류/skip0**, Debug APK 성공이야. 초기 기존 플러그인 접근 실패는 네트워크/캐시 환경 문제였고 설정 변경 없이 해결했어.
- **테스트 범위:** 신규 모션/집계 순수11건·연결 구조5건. 기존 월별 집계8건은 `GalleryPostcardMonthTest`로 유지하고 제거된 그래프 전용 계산8건·구조7건은 제거했어. 전체 source @Test1347/test파일146/helper1, instrumentation21건/8파일 무변경. 새 UI의 실제 프레임·TalkBack·lifecycle 동작은 순수/구조 검사 성공으로 확대하지 않아.
- **실기기 — 실행:** 사용자 설치 승인 후 SM-S936N에 같은 package/서명·schema20 APK를 `adb install -r`로 설치했어. 최초 설치 직전/직후 내부147개 파일 해시 변화0. 첫 B안 화면의 0장·11월5장 표시와 사용자 모션 만족을 확인했어. 같은 승인 범위의 간소화판도 같은 package/서명·schema20으로 `install -r` 설치했고 직전/직후 내부148개 파일 해시 변화0, 설치 APK와 로컬 빌드 SHA-256 일치를 확인했어. 간소화판은 제목/기간/저울/결과/우체통을 스크롤 없이 함께 표시했어. 실제 전체10장·2026년 연간10장·11월5장·9월0장·다시5/10장 전환이 읽기 전용 DB 집계와 같았어. 우체통 진입/Back 복귀와 갤러리 페이지 왕복 후 저울·선택 기간·수량을 확인했고 AndroidRuntime fatal 표식0이야. 사용자가 간소화 화면을 확인한 뒤 기간 선택창을 갤러리 정렬 메뉴와 통일하도록 추가 요청했어. 기간/연도/월 모두 RectangleShape·PaperSurface·InkPrimary·선택 SunsetGold16% 배경/Bold로 맞췄고 기기에서 종이색 직각 메뉴와 선택 강조를 확인했어. 메뉴 수정본도 전체 JVM1347/1347·147 suites·실패/오류/skip0 및 Debug 빌드를 통과했고 같은 서명/schema20 재설치 직전/직후 내부148개 파일 해시 변화0이야. 현재 기기1080×2340/450dpi/fontScale0.9/animator1.0을 읽었고 전역 설정은 바꾸지 않았어.
- **데이터/보호:** 기기 DB의 로컬 읽기 전용 사본에서 schema20·integrity ok·전체11장/일반보관10장(미래발송 제외)/11월5장을 확인했어. 기존 schema19/20 백업은 열거나 덮어쓰거나 복원하지 않았어. QA 명령으로 원본 기기 DB·엽서·사진을 직접 생성/수정/삭제하지 않았어. 메뉴 최종 수정본 QA 뒤에도 기기 DB schema20·integrity ok와 엽서 id/capturedAt/futureMailState가 읽기 전용 기준과 같았어. SAFE38/38·시작 미추적48/48 해시 유지. DB 확인 사본·설치 APK 비교본·화면/XML 증거는 저장소 밖 로컬 임시 경로에만 있어.
- **미검증/경계:** 실사용 instrumentation 미실행(이번 UI 확인 수단 아님), CONDITIONAL/FORBIDDEN은 격리 환경 없어 실행 불가. 큰 글자·TalkBack 음성·실제 시스템 모션0 전환·저사양 성능은 별도 감각 QA 미검증. 로컬 emulator 사용 없음. 신규 Markdown 없음. TEST-COVERAGE-MAP을 최종 실행 수·제거/유지 보호 범위로 갱신했어.
- **Git 마감:** 사용자에게 승인된 작업 브랜치 commit/push/PR/CI는 최종 검증·필요 QA 후 수행해. main 병합 금지. 최종 PR head/base SHA와 CI 결과를 보고하고 별도 병합 승인 대기에서 멈춰.

---

# HANDOFF — 2026-11-26 144일차: 기억 저울 구조 조사·HTML 비교 목업

- **사용자 관점:** 앱은 바뀌지 않았어. 기존 기억 밀도·미래 우체통·엽서·책갈피는 그대로야. [단일 HTML 비교 목업](mockups/memory-scale-day144.html)을 브라우저에서 열어 A/B/C 모션·수량·눈금·기본 도형/색상/질감을 비교할 수 있어. 디자인과 실제 Android 적용은 사용자 승인 대기야.
- **승인 범위/운영:** 수동 표준 모드. 144일차 지시서의 조사·HTML 제작·검증·HANDOFF·작업 브랜치 Git 마감만 수행해. production/test/리소스/Gradle/Room 수정과 이미지 생성 없음. 신규 Markdown 없음. 마지막 안전 기준은 아래 시작 SHA이며, 목업 변경은 앱 동작과 분리돼 있어.
- **시작 Git:** `main` = `origin/main` = `6c2aa0d2441c6f7b37634079fa4ab7ea68d150ed`, 추적 파일 변경 없음·기존 미추적 파일 48개. 원격 main도 실제 조회로 같았어. `feature/day144-memory-scale` 생성, 오래된 잔여 브랜치와 worktree는 정리하지 않았어. 민감정보 pre-commit/pre-push 훅 활성 확인. 아래 143일차의 오래된 main 병합 전·schema 19 설명만 현재 사실로 최소 정정했어.

## 실제 구현 조사

- **진입:** `MainActivity.kt`의 갤러리 → `GalleryScreen.kt`의 `HorizontalPager`. `GalleryPageFormat.MONTHLY` 다음 `DENSITY` 페이지가 고정돼 있어. 기억 밀도 전용 nav route·Screen 파일·ViewModel은 없어.
- **원천:** `PostcardDao.getAllPostcards()`는 `futureMailState='NONE'`만 `capturedAt DESC`로 조회해. `PostcardRepository.getAllPostcards()` → `GalleryViewModel.postcards` StateFlow → `displayedPostcards` → `GalleryDensityPage`. 검색은 월별 페이지 이탈 때 비워지고, 정렬은 개수에 영향 없어. 책갈피 필터도 월별 전용이야.
- **실제 계산:** `memoryDensityMonthsForYear`가 `capturedAt`을 시스템 시간대의 `YearMonth`로 묶고 올해 1~12월을 0 포함해서 반환해. `GalleryMemoryDensityMonth.count=postcards.size`. 방문 일수·기억 점수·책갈피 가중치가 아니야. `rememberTodayDate()`로 연도 경계를 갱신해. 현재 기간 선택 UI는 없어.
- **현재 표현:** `GalleryMemoryDensityBar`는 `count/20`(0~1), 20장 초과는 `+`, `GalleryMemoryDensityFoot`는 월 숫자만 표시해. `MemoryDensityPenStroke` 계열의 중성펜 획과 갤러리 공용 종이 타일을 Canvas에 그려. 별도 저울용 이미지·하중 모션은 없어. semantics는 월과 기억 개수를 막대에 설명하고 하단 중복 발화를 지워.
- **미래 우체통:** `GalleryViewModel.futureMailGroups`는 `getFutureMailPostcards()`(SENT) + `dayBoundaryTicks()` → `buildFutureMailGroups`. `GalleryFutureMailDiorama.kt`의 도착 우선 상태·봉투·D-day·종이 전체 클릭을 유지할 수 있어. `onOpenFutureMailbox` → `onNavigateToFutureMailbox` → 기존 `futureMailbox` route. 퀵셀렉트의 별도 진입도 유지해야 해. 현재 디오라마는 남는 높이가 부족하면 숨겨지는 구조라 실제 교체 시 짧은 화면 배치를 다시 검증해야 해. 목업 봉투/D−7은 가상 배치이며 실제 우체통 화면은 구현하지 않았어.
- **테스트:** `GalleryMemoryDensityTest`는 월별 계산·20장 비율·초과·펜/질감, `GalleryMemoryDensityStructureTest`는 현재 12개월 그래프 구조·접근성·상호작용 제한을 보호해. `GalleryPagerTargetIndexTest`, `GalleryViewSelectionStructureTest`, `GalleryPondPageLockStructureTest`, `GalleryPaperBackgroundStructureTest`, `GalleryFutureMailDioramaTest/StructureTest`에도 연결돼 있어. 승인된 UI 전환 때 새 의미에 맞게 관련 검증을 바꾸되 기존 보호를 단순 삭제하면 안 돼.

## 명칭 전수 조사와 후속 변경 후보 (이번에는 변경 안 함)

| 실제 명칭 | 위치 | 역할 | 변경 필요성 | 호환성 영향 |
|---|---|---|---|---|
| `기억 밀도` / `기억밀도` | gallery Kotlin 주석, DAO 주석, 관련 테스트, HANDOFF·TEST-COVERAGE-MAP | 기능 설명 | 향후 현행 설명 정비. 현재 main에서 이 문자열을 렌더링하는 사용자 제목은 없고 밀도 페이지 제목은 연도야 | 사용자 새 표시명은 기억 저울. archive·과거 기록은 소급 변경 안 함 |
| `GalleryDensityPage` | `GalleryScreen.kt` | private Composable | `GalleryMemoryScalePage` 후보 | 내부 호출·구조 테스트 함께 수정 |
| `GalleryMemoryDensityMonth`, `memoryDensityMonthsForYear` | 같은 파일 | 월별 집계 모델·함수 | 재사용하면 `GalleryPostcardMonth`, `postcardMonthsForYear`처럼 역할 이름 권장 | 기존 날짜/시간대·0월 보장 테스트 유지 |
| `memoryDensityHeightFraction`, `memoryDensityHasOverflow` | 같은 파일 | 20장 막대 계산 | 저울 눈금·각도 계산으로 교체 검토 | 종전 함수명만 치환하면 의미가 틀려져 |
| `MEMORY_DENSITY_FULL_POSTCARDS`, `PLOT_HEIGHT`, `OVERFLOW_MARK_HEIGHT`, `BAR_WIDTH_RATIO`, `PEN_OPACITY`, `PEN_SEED` (뒤 5개도 `MEMORY_DENSITY_` 접두) | 같은 파일 | 기존 막대/펜 상수 | 막대 제거 확정 뒤 reference 조사하고 제거/대체 | 20장 기준을 저울 기준으로 자동 전파 금지 |
| `MemoryDensityPenStroke`, `memoryDensityRulerStroke`, `memoryDensityGelPenBarStrokes`, `memoryDensityGelPenPlusStrokes`, `memoryDensityPaperColorMatrices` | 같은 파일 | 기존 그림 전용 획·색 행렬 | 새 저울에 필요하지 않으면 사용처 검증 후 제거. 재사용이면 역할 기반 명명 | Canvas·구조 테스트와 연결 |
| `GalleryMemoryDensityBar`, `GalleryMemoryDensityFoot` | 같은 파일 | 막대·월 숫자 | 승인 시 저울 component로 교체 | 12개월 비교 기능이 사라지는 제품 판단 필요 |
| `GalleryPageFormat.DENSITY` | `GalleryPageFormat.kt`, pager·복원·관련 테스트 | 페이지 enum | `SCALE` 후보이나 기존 이름 유지도 가능 | **`PageFormatSaver`가 `.name` 문자열 저장·valueOf 복원. `DENSITY`→새 값 alias 복원 필요**. Room 영구 키가 아니라 saveable 상태야 |
| `GalleryMemoryDensityTest`, `GalleryMemoryDensityStructureTest` | `app/src/test/.../ui/gallery` | 현재 기능 검증·파일명 | 기능 전환 시 새 역할로 명명·검증 재설계 | 다른 구조 테스트 내 문자열/reference 동시 점검 |
| `GalleryViewModel`, `PostcardRepository`, `PostcardDao`, gallery 패키지·파일 | 공용 코드 | 월별·우체통과 공유 | 기억 저울 이름으로 바꾸지 않아 | 전용 `MemoryDensityViewModel/Screen`은 실제로 없어 |
| `futureMailbox` | `MainActivity.kt` | 우체통 nav route | 유지 | 밀도 전용 route는 없어. Room/설정/직렬화에서 별도 밀도 영구 식별자는 발견되지 않았어 |
| `LocalDensity`, DrawScope `density`, `backgroundPatternDensity`, `randomDensity` | 화면·꾸미기/저장 | 픽셀 배율·무늬 밀도 | 변경 대상 아님 | 단순 Density 치환 금지 |

## 설계·목업 결과

- **UI 문법 사전 판단:** 조회형 콘텐츠의 신규 인터랙션 실험이며 144일차 지시서가 HTML A/B/C·기간/눈금/표현 비교를 명시 승인했어. 기존 종이·봉투 역할을 참고하되 새 저울과 기간 선택은 기존 앱에서 확정된 문법으로 주장하지 않아. 실제 Compose 교체는 STOP/승인 대기야.
- **추천 후보:** 일반 보관 엽서(NONE) 개수·단위 `장`, 단계 확장 눈금 + 상시 범위 표시, B 손맛 모션. 전체/연간/월간 중 기본 기간, 미래 발송분 포함 여부, 기존 12개월 비교를 대체할지 사용자가 결정해야 해. 월간이면 기존 월별 함수 재사용, 전체면 기존 목록 size로 충분해. 새 저장 통계/DB 변경 불필요, schema 20 유지 가능해.
- **눈금:** 고정 60·100·200·500·1000 비교 가능. 초과는 바늘을 끝에 두고 정확한 실제 장수+범위 초과를 별도 표시해. 확장은 60→100→200→500→1000→2000→5000→10000. 60→61 때 바늘이 뒤로 가는 단점이 있어. 재생 중 눈금 범위는 고정해. 기간 선택은 A/B와 독립이며 목업에서는 동일 시험값을 사용해(기간별 실제 집계 아님).
- **구조:** 고정 본체/눈금판, 길이가 변하는 지지 피스톤, 같은 좌표계의 받침대+정착 엽서, 별도 낙하 엽서, 고정 축 바늘. 접촉 전 하중 0, 접촉 후 같은 step history가 받침대·바늘 spring에 전달돼. 최종 각도 `-120 + 240 * min(개수/범위,1)`, 받침대 `16 * min(개수/범위,1)`. 마지막 프레임을 목표에 정확히 맞춰. 더미는 최대 12겹 대표 표현이라 두께가 장수의 선형 그래프는 아니야.
- **A:** 1.2초·임계 감쇠·신속 측정. **B:** 2.4초·작은 감쇠 반동·손맛. **C:** 400ms 첫 접촉 이후 230ms 간격 적재, 180ms 낙하, 최대 4.2초·대표 더미. A/B/C 모두 같은 구조·입력·눈금·크기야. 모션/수량 변경은 이전 RAF를 취소하고 빈 저울에서 다시 시작해.
- **색·질감:** 기본 무채색→아이보리/브라운→절차적 섬유·금속 결·눈금 인쇄/접촉·받침대 그림자 순서. 모두 같은 기하 구조야. 실제 앱 종이 타일과 픽셀 동일성은 주장하지 않아.
- **이미지 판단:** 본체·피스톤·받침대·엽서·눈금·바늘은 Compose Canvas/Path와 graphicsLayer로 충분해. 새 이미지 필수 아님. 기존 종이 tile 재사용이 유리할 수 있고 새 금속 bitmap은 사용자 승인 후 성능/미감 이점이 있을 때만 검토해. 사용하더라도 본체·받침대·엽서·눈금판·바늘은 독립 레이어, 바늘/눈금 일체 이미지는 금지해.

## 검증·현재 마감 상태

- **로컬 자동검증 — 실행:** JS syntax, Edge headless 실제 브라우저에서 162개 수량/모션/범위 계산 조합(지정 0/1/11/30/60/100/500/1000 + 10000, 고정 5범위+확장)의 정확한 정착 확인. 각 조합의 17ms 표본에서 유한 값·음수 하강 없음·더미 상한 확인. 기본/색상/질감 × A/B/C 9회 실제 RAF 종료(3장)와 결과/각도 일치, 각 모드 질감 표시 여부 확인. 모션 중 전환·빠른 재생/초기화·30회 연속 수량/모션/초기화·감소·입력 clamp·범위 초과·체크박스와 OS prefers-reduced-motion 즉시 정착 확인. 최종 목업 런타임 예외 0. 외부 라이브러리·네트워크 자원·앱 데이터 접근 없음.
- **브라우저 시각 검증 — 실행:** 기본 도형 검사 뒤 접촉 좌표의 3단위 틈과 C안 겹친 낙하 구간을 보정하고 재검증. 색상/질감 적용 뒤 1280px·390px 캡처를 직접 확인, 320/360/390/740px 가로 overflow 0. 작은 눈금은 작으므로 정확한 결과 텍스트가 판독 기준이야. 임시 브라우저 profile·검증 script·화면 캡처는 저장소 밖 임시 경로에만 두고 공개 Git에는 넣지 않아.
- **보호:** SAFE 기준 **38/38**, 시작 미추적 **48/48** SHA-256이 시작과 최종 검사에서 모두 일치했어. schema 19/20 사용자 백업은 열거나 변경하거나 외부 전송하지 않았고 복원도 실행하지 않았어. 기기·DB·갤러리·설치 접근 없음. 백업의 현시점 복구 가능성을 재검증한 것은 아니야.
- **Android JVM/Debug 빌드 — 불필요:** 앱/test/빌드 코드 변경 없음. 1346개 통과는 143일차 이력이지 이번 실행 결과가 아니야. TEST-COVERAGE-MAP 변경 없음.
- **실사용 기기 instrumentation·실기기 감각 QA — 불필요:** 앱 무변경. Android 적용 후 실제 저울·작은 화면·큰 글자·TalkBack·OS 모션 설정은 미검증이야. 로컬 emulator 사용 없음.
- **GitHub Actions CI:** 143일차 main push success는 실제 조회했어. 144일차 새 CI는 아직 미실행이야. 작업 브랜치 push만으로 CI가 실행된다고 가정하지 않아.
- **사용자 QA/디자인 — 대기:** HTML A/B/C와 눈금/기본 기간 선택을 검토해야 해. 이는 실제 Android 구현의 승인 관문이야. 앱 실행 QA는 이번 산출물에 불필요하고 목업을 검토 가능한 작업물로 commit/push하는 범위는 144일차 9절에 명시돼 있어.
- **Git 작성 시점:** 아직 commit 전이야. 변경은 이 HANDOFF와 HTML 1개뿐이며, 작업 지시대로 명시적 stage·작업 브랜치 commit/push 후 SHA·동기화 여부를 최종 보고에 남겨. PR은 디자인 검토 후 생성할 후보로 보류해. main 병합은 별도 승인 전 금지야.
- **다음 출발점:** 사용자 모션·눈금·측정 기간 선택 → 실제 앱 교체 범위와 기존 연간 비교 보존 여부 확정 → 최소 Compose 정적 구조·우체통 배치 검토. 이번 목업을 최종 디자인 확정이나 Android 적용 승인으로 해석하지 않아.

---

# HANDOFF — 2026-11-25 143일차: 기억 책갈피 구현·실기기 QA 완료, main 병합 완료

- **구현:** 승인 A로 색 6개 추가(9색·81조합, schema 20 그대로)와 가는 가장자리 선. 편집 화면 더보기에서 여는 제작 화면(종이·색·작은 흔적, 저장하지 않는 미리보기, 저장 성공 뒤에만 나오는 930ms 끼우기 모션, 다시 꾸미기, 책갈피만 빼기), 월별 갤러리 표시, 정렬 메뉴의 책갈피 있는 엽서만 보기. DetailViewModel·초안·확정 저장·공유 exporter 무변경. 연못·쉼터·쫑쫑컵·흔들어서 한 장·기억 밀도에는 책갈피를 그리지 않아.
- **자동 검증:** 최종 코드 전체 JVM **1346/1346**(146 suites, 실패·오류·skip 0), `assembleDebug`·`assembleDebugAndroidTest` 성공. 계측 테스트는 컴파일만 했어.
- **실기기 QA(사용자):** 만들기·모션, 재시작 유지·다시 꾸미기·빼기, 접근성(애니메이션 끄기·TalkBack·큰 글자) 정상 보고. 갤러리 노출은 "조금 더 잘 보이게" 요청으로 5.5%→9.5%로 늘려 재설치했고 "딱 좋아" 확정(작업지시서의 5~6%보다 사용자 확정값이 우선).
- **미검증:** 실제 Android 자동 백업·복원, 복사본 복원, 실제 APK 교체 다운그레이드. 프로세스 강제 종료 뒤 제작 화면 복원은 JVM 세션 테스트까지만 했어. 원격 CI 결과와 PR은 대화상 최종 보고에서 확인해.
- **Git(144일차 현재 상태 정정):** PR #40은 Merge commit `6c2aa0d2441c6f7b37634079fa4ab7ea68d150ed`으로 병합됐고 local main=origin/main이야. 해당 push의 main CI [45609619884](https://github.com/KimJinha-JJin/post-card-memory/actions/runs/45609619884)는 success로 확인했어. 아래 설치 실험의 main schema 19는 당시 기준이며 현재 main은 schema 20이야.

## schema 20 설치 이후 주의사항

- **현재 사실:** 사용자 B-1 승인으로 SM-S936N에 `feature/day142-memory-bookmark` schema 20 APK를 `adb install -r`로 설치·실행했어. 이후 받은 다운그레이드 확인 지시(설치 전 조건)보다 설치가 먼저였어. 실기기 DB는 19→20이고, 첫 실행 직후 엽서 11장·37컬럼이 설치 전과 같았어. 이후 사용자 추가 승인으로 길이 수정본을 같은 방식으로 한 번 더 설치했고, 설치 직후 DB·files·shared_prefs 해시 변화는 0이었어. 그 밖의 APK 설치는 매번 새 승인이 필요해.
- **현재 설치 보호(144일차 정정):** 현재 main은 schema 20이야. schema 19인 과거 main·다른 브랜치·CI APK의 설치는 금지해. Android Studio Run도 설치 효과를 먼저 확인하고, schema 20 이상이어도 실기기 설치에는 별도 승인이 필요해. 20→19 migration은 없어.
- **브랜치 전환:** 코드 조회·PC 테스트를 위한 전환은 괜찮지만 기기 설치는 schema 20 이상인 이 브랜치 APK로만 해. 이후 파생 브랜치도 schema 20을 포함해야 해.
- **앱이 안 열리면:** 앱 제거·데이터 삭제·초기화·재설치 우회 금지. 그대로 멈추고 사용자에게 알린 뒤 schema 20용 수정판을 검토해. 역방향 migration이나 DB 초기화·destructive fallback을 임의로 추가하지 않아(main·이 브랜치 소스 모두 해당 설정 없음).
- **백업 한계:** 설치 전 앱을 닫고 DB·files·shared_prefs 146개를 PC 저장소 밖으로 복사해 해시 일치·DB 무결성·사진 11개를 확인했어. 두 번째 설치 전에도 schema 20 상태 147개를 따로 복사했어. 복원은 검증하지 않았어. Android 자동 백업도 미검증이야.
- **격리 시험(PC Robolectric/API 34, 가상 엽서 11장, origin/main `0e30c10`과 이 브랜치의 실제 `DatabaseModule`):** main으로 schema 20을 5회 열면 매번 `A migration from 20 to 19 was required`로 실패하고, 엽서·책갈피·version 20·integrity는 그대로였어(정상 종료본은 파일 바이트까지 동일, WAL이 남은 본은 WAL이 본 파일에 합쳐져 바이트만 달라짐). 이어 브랜치로 다시 열면 전부 동일하고 저장·추가·삭제도 정상이야. DB 계층만의 확인이고 실제 앱 화면의 종료 모습·사진/꾸미기 파일·실기기 다운그레이드는 미검증(실기기 실험 금지).

---

# HANDOFF — 2026-11-24 142일차 사용량 한도에 따른 안전 중단

- 사용자 긴급 지시로 새 구현을 중단했어. 책갈피의 전체 기능 완료가 아니라 **데이터 기반 작업과 미완성 종이 렌더러를 보존하는 체크포인트**야. 아래 조사 당시의 승인 대기·Git 상태는 역사 기록이고 이 절이 현재 상태야.
- **PR #39 완료:** 접근성 보정 head `6fa514d882f02e9a70f8d96696b3061cbe62da7e`의 JVM·APK·instrumentation 컴파일 CI 성공, 사용자 TalkBack 선택 상태 구분 확인과 갱신된 병합 승인 후 Merge commit `0e30c10be8828e1ac31c52ba687fb211bf1f5b2b`으로 병합. main CI [45390163795](https://github.com/KimJinha-JJin/post-card-memory/actions/runs/45390163795)는 `verified-merge` 빌드 생략 성공이야. local main=origin/main도 같은 SHA야.
- 현재 브랜치 `feature/day142-memory-bookmark`, 체크포인트 commit 전 HEAD는 위 main SHA야. 기존 갤러리 브랜치와 책갈피 production을 분리했어. 최종 commit·push SHA는 대화상 마감 보고에서 확인해. 신규 책갈피 main 병합은 금지야.
- **작성한 데이터 기반:** `MemoryBookmark` Entity·형태/색/작은 흔적 27조합·DAO/Repository, 엽서 id PK+FK로 0..1 관계, CASCADE 정리, 미래 형식 덮어쓰기 transaction 방어. `PostcardDao.insertPostcard` 한 메서드만 REPLACE→Room Upsert로 바꿔 같은 id 재저장 시 자식 삭제를 피하게 했어. DAO 전체 재작성 없음.
- **Room:** schema 20 export JSON 생성, `MIGRATION_19_20`은 빈 책갈피 테이블만 만들고 기존 엽서 행을 쓰지 않아. DatabaseModule 등록 완료. 기존 두 migration 계측 테스트도 새 현재 버전까지 연결했지만 계측 실행은 하지 않았어.
- **로컬 자동검증 — 실행:** 관련 신규 JVM **10/10**, XML 2 suites, failures/errors/skipped 0. `assembleDebug`도 성공(50 tasks: 24 executed·26 up-to-date). `testDebugUnitTest --tests com.postcardmemory.data.MemoryBookmarkDesignTest --tests com.postcardmemory.data.MemoryBookmarkDatabaseTest assembleDebug --no-daemon --max-workers=1`로 실행했어. 전체 JVM 1317건은 재실행하지 않았어. schema 20 APK는 실제 사용자 기기에 설치하지 않았고 중단 마감에서도 설치하지 않아.
- 사용자 별도 승인으로 테스트 전용 Robolectric 4.18.1을 추가했어. API 34·기존 JDK 17, PC 임시 Application/DB만 사용하며 실제 앱 DB·실기기·emulator는 사용하지 않아. DB 사본 검사는 **닫힌 PC 테스트 DB snapshot**의 id/관계 복원 검사이지 Android 시스템 백업·사진/꾸미기 파일·기기 간 복원 검증이 아니야.
- **미완성 별도 보존:** `ui/components/MemoryBookmarkPaper.kt`는 A/B/C Path·섬유·작은 흔적·뒤쪽 그리기 초안이야. 컴파일은 통과했지만 아직 호출부가 없고 실제 화면/27조합 렌더링 검증은 안 했어. 데이터 체크포인트와 별도 WIP commit으로 구분해. 사용자 검토한 HTML 목업과 앞선 조사 기록도 보존해. 책갈피 PR·CI·실기기 QA는 미실행이며 사용량 중단 지시에 따라 이번 마감에서 확대하지 않아.
- **미착수:** 제작 overlay/ViewModel, 더보기 진입, 미리보기/삽입 모션, 갤러리 표시·필터, 편집/제거/취소 UI, 책갈피 실기기 QA. 앱에서 책갈피를 사용할 수 있는 상태가 아니야.
- 환경 이력: `classes.jar` 잠금으로 테스트 도달 전 실패가 반복됐어. 점유 주체를 읽기 전용 조회하고 이번 작업의 유휴 Gradle daemon을 정상 종료했어(강제 종료·산출물/캐시 삭제 없음). 단일 실행 daemon·작업자 1개(`--no-daemon --max-workers=1`)에서는 JAR 단계를 통과했어. 이후 신규 테스트의 API 사용 오류 두 가지를 최소 보정했어. 환경 실패와 실제 테스트 실패를 구분해.
- 보호 확인: 기존 보호 JSON **38/38**, 시작 미추적·`.claude` 자료 **48/48** 해시 유지. 보호 이미지·목업·보안 자료·설정·기존 worktree 정리 없음. 실사용 엽서 삭제 없음.
- **정확한 재개점:** 이 브랜치의 최신 Git·이 절·마감 보고와 테스트 결과부터 확인해. migration/Room 테스트 미통과면 그 첫 오류부터 해결하고 실기기 설치는 보류해. 통과했다면 기존 상세 화면 composition/VM을 유지하는 제작 overlay부터 구현해. `draftSaveStatus=Saved/Idle`을 확정 저장 완료로 오인하지 말고, 진입에서 기존 꾸미기 저장·초안 삭제·되돌리기를 자동 호출하지 않아. 일반 갤러리의 기존 NONE 상태 엽서 목록에 책갈피 Map/필터를 결합하고 선택·삭제 원천은 유지해. 전체 회귀·실기기·OS 백업 검증은 후속 범위야.

---

# HANDOFF — 2026-11-24 142일차 추가: PR #39 카드 선택 접근성 보정

- 추가 지시의 선행 검증에서 일반 월별 갤러리 카드가 선택 상태를 Compose semantics로 전달하지 않는 것을 확인했어. `GalleryScreen.kt`의 일반 카드 modifier에 `selected = isSelected`만 연결했어. 시각 디자인·선택/삭제 로직·Room schema 19·다른 화면은 무변경이야.
- **로컬 자동검증 — 실행:** `testDebugUnitTest assembleDebug` 성공, XML 1,307 tests / 140 suites, failures/errors/skipped 0. JVM source `@Test` 1,307·테스트 파일 139로 수·테스트 구현은 무변경이야. 이 JVM 검사가 실제 TalkBack 발화를 보호하는 것은 아니야.
- **실기기 감각 QA — 실행:** 같은 승인 기기 SM-S936N·package·서명·schema에서 기존 승인 범위의 `adb install -r`로 보정 APK 설치 성공. 최초 설치 시각 유지, 설치 APK와 로컬 APK hash 일치. 설치 직후 내부 files 139개 경로·hash가 설치 전과 전부 같았어.
- 시스템 animator scale 1.0→0에서 앱에 새로 진입해 단일 선택·도장 최종 표시를 확인하고 1.0으로 복구했어. 140ms 정밀 프레임 측정은 사용자 추가 지시로 병합 필수 조건에서 제외됐어.
- 사용자가 TalkBack을 직접 켜서 선택한 첫 엽서와 선택하지 않은 옆 엽서를 확인한 뒤 **“선택됨/선택 안 됨이 구분돼”**라고 보고했어. 실제 음성은 사용자 확인 근거야. 기존 비파괴 QA의 1~5장 선택·해제·삭제 확인창 취소 결과와 함께 사용해. 최종 삭제·편집 저장·실기기 instrumentation은 실행하지 않았어.
- UIAutomator XML의 selected=false만으로 보정 실패를 판정하지 않아. 일반 Compose 선택 항목은 stateDescription으로 전달될 수 있고 XML dump는 그 속성을 충분히 보여주지 않아. 초기 코드의 semantics 누락과 XML 관찰의 한계를 구분해. [AndroidX 접근성 구현](https://android.googlesource.com/platform/frameworks/support/+/b8f12c706099a47e1e44d9772d03e14a4ae37146/compose/ui/ui/src/androidMain/kotlin/androidx/compose/ui/platform/AndroidComposeViewAccessibilityDelegateCompat.android.kt)도 대조했어.
- TEST-COVERAGE-MAP에 자동 보호 범위와 실제 기기 확인을 구분해 기록했어. `Protect main` 활성·Merge commit만 허용·strict 최신 base·필수 `build-and-test`를 원격 조회로 확인했어.
- 작성 시점 PR #39 원격 head는 `08b2f03a491b6d41380ea3d7d3db9118480553b2`, base는 `7609a67f59ce7e16f804b4ea90a61f41ba9dd5b1`. 보정 commit/push 후 새 head와 CI를 보고하고 AGENTS.md 9절에 따라 최종 병합 승인을 갱신해야 해. **기존 head에서 접근성 누락이 확인됐으므로 자동 병합하지 않아.**
- 사용자 추가 지시로 기억 책갈피 A/B/C·27조합·별도 Entity·schema 20 구현은 승인됐지만, PR #39 선행 마감 전 구현 기준 브랜치를 임의로 바꾸지 않아. 책갈피 production 미착수. 목업·앞선 조사 기록은 별도 보존하고 갤러리 보정 commit에 혼합하지 않아.

---

# HANDOFF — 2026-11-24 142일차: 갤러리 B안 비파괴 QA · 기억 책갈피 조사와 비교 목업

패코(Codex), 수동 표준 모드. 앱 production·test·리소스·Room·Gradle 설정은 수정하지 않았어. 사용자 승인으로 PR #39 Debug APK를 실사용 기기에 데이터 유지 설치하고 선택·삭제 확인창 취소를 검증했어. 기억 책갈피는 **조사·설계 제안·독립 HTML 목업까지만** 진행했고 디자인·정책·migration·구현 승인은 아직 없어. 아래 141일차 기록은 당시 상태로 보존해.

## 현재 상태와 검증

- 로컬 브랜치 `feature/day141-gallery-selection-ui`, HEAD `08b2f03a491b6d41380ea3d7d3db9118480553b2`, local main/origin/main `7609a67f59ce7e16f804b4ea90a61f41ba9dd5b1`. 시작 tracked/staged 변경 0개. 기존 보조 worktree(detached HEAD `7b4c2bf`, prunable 표시)를 정리하지 않았어. Git CLI 원격 조회는 네트워크 제한으로 실패했지만 GitHub connector로 PR #39 open·merged=false·head/base 일치를 확인했어.
- [PR #39](https://github.com/KimJinha-JJin/post-card-memory/pull/39) [Android CI run 184](https://github.com/KimJinha-JJin/post-card-memory/actions/runs/45178052479): `build-and-test` 성공. JVM·Debug APK·instrumentation 컴파일 단계 실제 실행 성공(빌드 생략 성공이 아님). CI 재실행이나 PR 수정은 하지 않았어.
- **로컬 자동검증 — 실행:** 현재 head에서 Gradle 9.9.1·Zulu 17 `assembleDebug` 성공(41 tasks, 1 executed·40 up-to-date). 첫 offline 시도는 foojay 플러그인 해석 실패로 코드 검사 전에 중단됐고, 정상 저장소 접근으로 재시도해 성공했어. JVM은 오늘 재실행하지 않았어(앱 코드 무변경, 위 CI와 141일차 로컬 1,307건 기록을 구분해 사용).
- **실사용 기기 instrumentation — 미실행:** 이번 QA는 ADB 관찰·안전한 입력만 사용했어. `connected*`, instrumentation, emulator 사용 없음.
- **설치 — 사용자 명시 승인 후 실행:** SM-S936N, 실측 1080×2340·450dpi. 기존 설치본과 새 APK 서명 일치 확인 후 `adb install -r` 성공. 최초 설치 시각 유지, 설치된 APK 해시와 로컬 APK 해시 일치. 설치 직후 `files` 내부 139개 경로·SHA-256가 설치 전과 모두 같았어.
- **실기기 감각 QA — 실행·일부 미검증:** 아래 표. 중간에 사용자의 기기 조작으로 다른 화면에 진입해 입력을 멈췄고, 사용자가 직접 조작했다고 확인했어. 이후 폰을 잠시 비워두겠다는 응답 후 재개했어. 최종 삭제·편집 저장·공유·내보내기는 누르지 않았어.
- QA 후 `files`는 139개 유지. 실행 프로필 표식 `files/profileInstalled` 1개만 해시 변경, 나머지 138개는 같았어. 현재 앱 프로세스 AndroidRuntime 로그의 FATAL 표시 0개. **DB·SharedPreferences 전체 동일성이나 과거 모든 로그의 무오류를 보장하는 근거는 아니야.** 화면·로그 원본은 공개 저장소에 추가하지 않았어.
- 기존 보호 JSON 기준선은 **38개 모두 일치**, 이번 시작 시 따로 확보한 기존 미추적·`.claude` 파일 **48개 모두 해시 유지**. 지시서의 과거 SAFE 43개와 집계 기준이 달라 43개 검증으로 바꿔 쓰지 않았어. 기존 미추적 목업·보안 자료·이미지·설정·로컬 산출물 이동/정리 없음. 민감정보 훅 활성 확인, 설정 변경 없음.
- `TEST-COVERAGE-MAP` 변경 없음: production/test 및 보호 범위 변경 없음. 신규 Markdown 파일 없음. 신규 파일은 `docs/ai/mockups/memory-bookmark-day142.html` 하나야. Git stage·commit·push·main 병합 없음. 이 HANDOFF와 목업은 미커밋 상태로 검토 대기야.

| 갤러리 QA 항목 | 결과와 한계 |
|---|---|
| 길게 누르기·단일 선택 | 실행: 선택 바·종이 덧댐·체크 도장 표시 |
| 복수 선택·밝은/어두운 사진 | 실행: 1~5장 선택 수와 도장 수 일치, 이웃 카드 겹침·잘림 미발견 |
| 140ms 모션·눌림 충돌 | 자동 프레임·시간 측정 미실행. 사용자는 깜빡임·충돌 문제 없다고 확인 |
| 개별 해제·전체 선택 종료 | 실행: 5→4장, 선택 종료 후 기존 사진·날짜 표시로 복귀 |
| 삭제 확인창 | 실행: 제목·경고 문구·적갈색 버튼·썸네일 4개·5장 선택의 `+1`, 잘림 미발견 |
| 삭제 취소 | 실행: 확인창 닫힌 뒤 5장 선택 그대로 유지 |
| 임시 종이와 엽서 자체 구분 | 사용자 확인: “선택 표시로 잘 구분되고 문제 없었어” |
| 접근성·애니메이션 비활성화 | 미실행: 현재 animator scale 1.0·accessibility_enabled 0, 설정 변경 없음. 화면 낭독·배율 0·스크롤 재진입 모션은 미검증 |

일반 사용 조건에서 수정할 결함을 발견하지 못했고 사용자 시각 확인도 받았어. **접근성·움직임 끄기 미검증을 남긴 조건부 병합 후보**이며 최종 병합 승인은 아직 없어. 전체 QA 통과로 표현하지 않아.

## 기억 책갈피 — 실제 구조와 반례

- `app/src/main/java/com/postcardmemory/data/Postcard.kt:7`: `postcards`, 자동 생성 `Long id` PK. 책갈피 속성·범용 metadata 컬럼은 없어. `PostcardDatabase.kt:8`은 Postcard 단일 Entity·schema 19. `DatabaseModule.kt:26`에서 1→19 migration을 전부 등록하며 destructive fallback 없음.
- `PostcardDao.kt` → `PostcardRepository.kt` → `GalleryViewModel.kt:49`의 Flow로 갤러리 공급. 일반 목록은 `futureMailState='NONE'`; 책갈피 필터도 이 조건 안에서 적용해야 봉인된 편지가 노출되지 않아. 검색·정렬·월별 개수는 같은 필터 결과를 보도록 설계해야 해.
- `CameraViewModel.kt:264`는 이미지 임시 생성 → `insertPostcard` 성공 → 파일 소유권 확정 흐름이야. 실패·취소는 임시 파일만 정리해. 현재 production insert 호출은 카메라 신규 생성(id=0)이야. `PostcardDao.kt:83`은 `OnConflictStrategy.REPLACE`이므로 **향후 같은 id 재삽입과 CASCADE 외래키가 만나는 반례**를 보호해야 해. 지금 책갈피가 지워진다는 현재 결함은 아니야. SQLite는 PK 충돌 REPLACE에서 기존 행을 먼저 삭제한다고 명시해([공식 REPLACE 문서](https://www.sqlite.org/lang_conflict.html), [외래키 동작](https://www.sqlite.org/foreignkeys.html)).
- 엽서 컬럼 수정은 개별 DAO UPDATE와 `DetailViewModel.kt:467`의 `styleWriteMutex`로 직렬화돼. 꾸미기 6종은 `PostcardOwnedFileLayout.kt`의 엽서 id별 확정 파일, `PostcardEditDraft.kt`·`PostcardDraftStorage.kt`의 별도 초안, `DecorationEditHistory.kt`와 종류별 이력으로 관리돼.
- `DetailViewModel.kt:945` 완료 저장은 `ConfirmedEditTransaction`으로 6종+이미지를 준비 후 교체해. DB transaction과 같은 것이 아니며 rename 중 부분 실패·프로세스 종료 한계도 명시돼 있어. 책갈피를 여기에 단순 일곱 번째 파일로 붙이면 저장·초안·확정 기준선·Undo·삭제·진단 전체를 확장해야 해.
- `PostcardDeletionManager.kt`는 DB 삭제 성공 후에만 소유 파일 정리, 취소는 재전파해. B안 Entity는 DB 안에서 엽서와 관계 정리 후 기존 파일 정리 순서를 유지할 수 있어. 삭제 중 책갈피 재저장 경합도 별도 검증이 필요해.
- `AndroidManifest.xml:9`의 `allowBackup=true`를 확인했어. 앱 자체 데이터 백업·가져오기/복원 workflow는 production 검색에서 찾지 못했어. 꾸미기 초안 복원은 시스템 백업과 다르고, 이미지 내보내기도 데이터 백업이 아니야. OS 백업·기기 간 복원 성공은 미검증이며 allowBackup만으로 보장하지 않아.
- 앞면 공유·이미지 저장은 `DetailViewModel.kt:4649/4698` → `PostcardImageExporter.kt`, 뒷면은 `exportBackPostcard`와 `PostcardBackExportCapture.kt`의 캡처 경로야. 책갈피 포함을 고르면 두 출력과 화면의 여백·겹침·최종 범위를 함께 설계해야 해.

## 저장 방식 비교 — 전부 승인 전 제안

| 방식 | 무결성·수정·삭제 | 난이도·확장 | 백업/복원·schema |
|---|---|---|---|
| A Postcard 컬럼 추가 | 엽서와 같은 행에서 관리·삭제. 전용 UPDATE로 다른 속성 보존 가능 | 초기 단순, 선택 속성과 null 조합·모델 확장 부담 | 같은 DB에 포함, migration 필요 → 20 |
| B 별도 Bookmark Entity **권장** | `postcardId` PK+FK로 0..1 관계, 설정 한 번 저장·조회·필터, 엽서 삭제와 관계 정리를 DB에서 처리 | 중간, DAO/Flow/경합·REPLACE 반례 테스트 필요. 확장과 책임 분리 유리 | 같은 DB에 포함, 빈 새 테이블 19→20 추가 후보. 실제 복원 검증은 별도 |
| C 엽서별 확정 파일 | 기존 파일 저장 선례 있음. DB와 분리돼 고아·삭제 경합·원자성 직접 관리 | schema는 유지하나 필터 인덱스·Flow 갱신·초안·진단·소유권 처리 비용 큼 | schema 19 유지 가능. 파일·DB를 함께 복원하는 일관성 위험 |

권장 데이터 초안은 `postcardId`, 안정된 `shapeId/colorId/decorationId`, 설정 format version이야. 자산 파일 없는 작은 종이 설정으로 시작하고, schema 19 유지를 위해 기존 스티커·도장 필드에 숨기거나 SharedPreferences에 흩어 저장하는 우회는 권장하지 않아. schema 20은 **필요성 제안일 뿐 변경·실행하지 않았어**. 승인 후 migration 계획은 기존 엽서 무변경·기존 엽서 책갈피 없음·새 빈 테이블·외래키/인덱스·19→20 스키마 검증·삭제/재저장/실패/재시작/복원 테스트를 포함해야 해. 실제 migration instrumentation은 격리 환경 부재와 실기기 보호 경계를 따라 실행 가능성을 따로 보고해야 해.

## 진입 위치와 UI/UX 문법 사전 보고

| 후보 | 발견·흐름·복잡도 | 제안 |
|---|---|---|
| 엽서 상세 | 한 장에 집중, 의미 명확 | 현재 독립 읽기 상세와 편집은 별도 화면이 아님. `MainActivity.kt:213`의 `detail/{postcardId}`가 `DetailScreen` 편집으로 이어져 |
| 편집 화면 더보기 | `DetailScreen.kt:6420` 기존 메뉴 활용 가능. 도구 7종에 새 탭을 늘리지 않음 | **주 진입 권장:** 더보기 → 기억 책갈피 만들기/다시 꾸미기. 미저장 꾸미기/진행 중 저장이 있으면 선행 완료 저장 또는 취소를 사용자에게 선택하게 하고 몰래 저장하지 않는 안 |
| 갤러리 엽서별 메뉴 | 찾아가기 빠르지만 현행 메뉴 없는 카드에 새 조작 필요 | 초기 보류. 길게 누르기의 선택·삭제 의미를 바꾸지 않음 |
| 검색·필터 | 완성품 다시 찾기에 적합, 제작 대상은 아직 불명확 | 제작 진입 없이 ‘책갈피 있는 엽서’ 필터만 후보. 다중 선택 제작·복제 없음 |

- 사용자 행동: 한 엽서에 독립 종이 소품 제작·끼우기. UI 역할: Preset Selection(종이 끝·무늬), Color Selection, Property Row, Completion/Save, 제거는 Destructive Action. 자유 이동하는 Canvas Object·기존 Sticker Add Action과 다른 역할이야.
- 토큰/속성 행/기본 견본은 기존 Warm Paper 문법 보존 후보야. 전용 제작대와 끼우기 완료 흐름은 기존 variant가 아니라 **신규 문법 제안**으로 판단했어. 기존 꾸미기 고급 편집기 전체를 승인된 패밀리로 간주해 복사하지 않았어. 최신 전체 실기기 UX 감사·책갈피 선례는 없어 미확인 부분을 최종 승인으로 쓰지 않아.
- 새 문법 이유: 스티커처럼 표면에 붙이고 이동하는 문법으로는 ‘뒤에 끼운 별도 종이’의 제작 과정과 겹침이 흐려져. 한 장을 제작하는 작업대와 전후 깊이 미리보기로 해결하는 제안이야. 다른 종이 소품으로의 전파·공용화는 현재 범위에 없어.
- 진입·완료·제거·미저장 꾸미기 처리·연민트 콘텐츠 색 등은 목업 제안이며 앱 구현 STOP. 사용자 지시가 승인한 독립 HTML 비교에만 적용했어. 외부 앱 레퍼런스 복제 없음.

## 디자인 자산과 신규 범위

- 종이 질감: 추적 자산 `app/src/main/res/drawable-nodpi/gallery_paper_tile.png`, `GalleryScreen.kt:1685`·`DetailScreen.kt:2542` 재사용 후보. **미추적 보호 자료 `postcard_paper_fiber_tile.png`는 사용·변경하지 않았어.** HTML은 외부 파일 없이 CSS 결을 근사해.
- 색: `ui/theme/Color.kt`의 PaperCanvas/Surface/Field/Tray/Divider, InkPrimary/Secondary, SealInkSepia. 연민트는 기존 공식 토큰으로 주장하지 않는 새 콘텐츠 색 후보야.
- 종이 윤곽/C2: `utils/PostcardRenderSpec.kt:776`의 공용 `createPinkingPath`, `ui/components/StampCard.kt` 표시. 책갈피는 작은 별도 윤곽을 새로 설계하되 엽서의 C2 경계는 바꾸지 않아. HTML 천공은 근사야.
- 잉크: `ui/components/SealShapes.kt`, `utils/SealInkWearRenderer.kt`; 테이프: `ui/components/MaskingTapeShapes.kt`의 섬유·끝선. 종이 질감·잉크 표현의 계산 선례만 참고하고 사용자의 도장/테이프 객체나 저장 생애주기를 책갈피로 재사용하지 않아.
- 그림자: `PostcardRenderSpec.kt` 접촉 그림자와 `ui/detail/DecorationLiftFeel.kt` 참고 후보. 새 책갈피/엽서의 앞뒤 레이어와 가림·작은 그리드 노출 범위는 신규 구현 필요.
- 움직임 줄이기: `ui/gallery/StickerStashPouch.kt:123`의 `rememberSystemReducedMotion`, `GalleryCardPressFeel.kt`, `StampCard.kt:844` 선례. 현재 helper는 remember 시 설정을 읽어, 화면 살아 있는 중 설정 변경 반영은 별도 확인 필요야. 이번에 수정하지 않았어.

## HTML 목업과 기능 정책 제안

파일: [memory-bookmark-day142.html](mockups/memory-bookmark-day142.html). 파일을 Chrome/Edge로 열면 돼. 외부 라이브러리·네트워크·실제 사진·앱 데이터·localStorage 없이 탭 메모리만 사용해. A 클래식 V자 / B 손오림 / C 미니 태그를 동일 가상 풍경·색·장식으로 비교해. 일반 엽서 → 제작 → 종이 끝/색/장식 → 미리보기 → 뒤에 끼우기 → 갤러리 → 책갈피 필터를 조작할 수 있어. 엽서마다 별도 설정이고 복제 없음. 미리보기·취소는 저장하지 않고, 끼우기 모션 중 재진입은 막아. 시스템 모션 감소와 목업 체크박스는 즉시 완료 상태로 처리해.

- 추천은 **B의 작은 비대칭**: 기존 손오림 종이와 조화하며 선택 배경의 사방 덧댐/체크와 구분돼. A는 의미가 명확하지만 긴 노출, C는 작은 카드에 안정적이나 개성이 약해질 가능성이 있어. 이 추천은 목업 실화면 승인 전 제안이야.
- 초기 범위 후보: 엽서당 1개·A/B/C 종이 끝·아이보리/브라운/연민트·장식 없음/작은 소인/세 줄. 길이 조절·사용자 글귀·위치 이동·복수 책갈피·완성품 복제는 후속 후보. 길이는 형태에 고정해.
- 편집: 기존 것을 다시 꾸미고 명시 완료 때만 교체. 취소는 이전 것 유지. 제거: 책갈피만 제거하고 엽서는 유지, 확인 절차 후보. 기존 6종 꾸미기 Undo/Redo와 분리하고 제작 세션의 취소/원래대로를 우선 제안해. 책갈피가 기존 꾸미기 완료 저장을 대신하지 않아.
- 필터: 일반 갤러리 내 책갈피 있는 엽서만, 검색/정렬과 함께 적용. 저장 성공 후 표시·재시작 유지. 엽서 삭제 시 관계 정리, 미래 편지 발송 시 데이터 유지하되 기존 비노출 정책 준수.
- 공유/이미지 내보내기: 초기 제외 권장(앱 안 보관 소품), 제외 안내 필요. 포함을 원하면 앞뒤 공통 renderer·출력 크기·클리핑까지 별도 범위로 승인받아. OS 백업·복원 호환 목표는 유지하되 실제 검증되지 않은 복원 보장은 하지 않아.
- 접근성: ‘책갈피 있음’ 설명·옵션 이름/선택 상태·색 외 표시·충분한 터치 범위·모션 감소 시 최종 모습. 갤러리 카드 크기·3열·간격 유지, 작은 노출이 이웃 행/선택 도장과 충돌하지 않는지 Compose·실기기 검증 필요.
- **목업 검증:** Node VM의 DOM 대역으로 JS 구문·A/B/C 갱신·미리보기 비저장·엽서별 독립 적용·취소 보존·필터 토글·모션 재진입 방지·외부 요청 없음 통과. 첫 대역 검사는 PowerShell pipe 인코딩으로 한글 기대값이 깨져 실패했고 ASCII escape 기대값으로 바로잡았어. 앱/목업 결함으로 처리하지 않아.
- **목업 실제 브라우저 표시·포인터 조작·모바일 반응형 시각 검증은 미실행:** browser access host unavailable, native Chrome 접근도 coordinate geometry unavailable / foreground process id 오류로 중단. 코드 대역 검증을 실제 브라우저 QA로 표현하지 않아. 사용자 화면 검토 또는 도구 복구 후 시각 검증이 필요해.

## 승인 대기와 재개 조건

1. PR #39: 위 head/base·CI와 일반 조건 QA 결과, 접근성/모션 끄기 미검증을 검토하고 병합 여부를 별도로 결정해야 해. 사용자 시각 OK는 병합 승인이 아니야.
2. 책갈피: A/B/C 디자인, 초기 옵션·진입/미저장 처리·독립 완료·수정/제거·필터·공유 제외/포함 정책을 승인받아야 해. 목업 표시 확인도 남아 있어.
3. 저장: B Entity와 schema 20/migration은 별도 명시 승인 필요. 승인 전 앱 코드·schema·DB 수정 없음. 새 dependency/빌드 변경도 하지 않아.
4. PR #39 미병합 상태이므로 책갈피 Compose를 현재 브랜치에 섞지 않아. 병합 승인 후 최신 main·별도 `feature/day142-memory-bookmark`에서 시작하거나, 미병합이면 구현 기준 브랜치를 먼저 확인해야 해.

---

# HANDOFF — 2026-11-23 141일차 후속: 갤러리 선택·삭제 B안(종이 도장형) 구현

피코(Claude Code), 수동 표준 모드. 반말 통일 PR #38은 main에 Merge commit `7609a67`로 병합됐고(main CI verified-merge 성공, 작업 브랜치 로컬·원격 정리 완료), 그 위에서 기존 빈 브랜치 `feature/day141-gallery-selection-ui`를 최신 main으로 맞춰 사용자가 확정한 B안을 Compose로 구현했어. 브랜치 commit/push·PR·CI까지 승인, **main 병합은 사용자 최종 승인 전 금지**.

## 현재 상태와 변경 범위

- **선택 카드(`ui/components/StampCard.kt` `StampCardContent`):** 선택되면 카드 뒤에 `PaperTray` 종이를 사방 4dp 덧대 그려(2dp 모서리, `drawBehind`라 그리드 배치·카드 크기 불변). 그리드 간격 가로 8·세로 10dp라 이웃 선택 카드와 겹치지 않아(가로는 맞닿음, 세로 2dp 틈). 사진은 가위 윤곽 안쪽만 `PaperTray` 22%로 바래고, 날짜는 `InkPrimary`·SemiBold로 강조. 기존 핑크(`BrutalCoral`) 오버레이와 14dp 점은 없앴어. 오른쪽 위 24dp 잉크 체크 도장(`InkSecondary` 원, 종이색 테두리·안쪽 얇은 링, 흰 체크, 1dp 그림자)은 선택 순간에만 140ms 0.86배·투명→1로 찍히고 회전·번짐·튕김 없음. 이미 선택된 채 스크롤로 들어온 카드와 시스템 "애니메이션 끄기"는 바로 최종 모습. 130일차 눌림·기울기, 가위 윤곽, 흰 테두리, 편지 배지는 무변경. 연못·경주 화면은 `isSelected=false`만 넘겨 영향 없음.
- **상단 선택 바(`GalleryScreen.kt`):** `N장 선택` 글자색 핑크→`InkPrimary`. 휴지통 아이콘만 있던 버튼을 아이콘+`삭제` 글자의 적갈색(`GalleryDangerRed`) 테두리·종이색 바탕·2dp 모서리 상자로(보이는 높이 36dp, 터치 48dp, 알약형 아님).
- **삭제 확인창:** 4dp 모서리 종이 창, 제목 `엽서 N장을 삭제할까?`, 지울 엽서 썸네일 44dp(갤러리 순서 앞 4장, 초과는 `+N`), 안내 `삭제하면 되돌릴 수 없어. 엽서에 담긴 사진과 꾸미기도 함께 지워져.`(실제 삭제 범위 = 앱 안 사진·꾸미기 상태·초안 파일과 DB 기록, 되돌리기 없음과 일치), 테두리 `취소` + 적갈색 채움 `N장 삭제`(2dp 모서리). 썸네일은 Coil `AsyncImage`가 44dp 표시 크기로 decode하고 4장까지만 만들어 대량 선택에도 원본 decode가 없어. 사진을 못 읽으면 종이색 빈 자리로 남아.
- 선택 상태 구조, ViewModel 선택·삭제 로직, Repository, Room schema 19, 저장 무결성, 미래 우체통, C2 천공, 140일차 펀칭, 갤러리 전체 배치는 무변경. 삭제 확인을 생략하는 경로 없음.
- 변경: `StampCard.kt`, `GalleryScreen.kt`, 신규 `GalleryDeleteDialogThumbnailsTest.kt`, `TEST-COVERAGE-MAP.md`, 이 HANDOFF. 목업 HTML은 미추적 그대로.

## 검증

- **로컬 자동검증 — 실행:** 전체 `testDebugUnitTest` 1,307건·140 suite 실패 0(신규 4건), `assembleDebug` 성공(Gradle 9.9.1, Zulu 17). 선택 개수 문구 구조 검사 통과.
- **TEST-COVERAGE-MAP — 갱신 완료:** 141일차 절 추가.
- **실사용 기기 instrumentation — 불필요**(변경 없음).
- **실기기 감각 QA — 필요·대기(기기 미연결, `adb devices` 0대):** 길게 누르기 직후, 1장·여러 장 선택, 해제, 도장 찍힘, 종이 덧댐(밝은·어두운 사진, 이웃 카드), 삭제 버튼, 확인창 썸네일·긴 문구, 취소 후 복귀. PR #38에서 미검증으로 남은 삭제 문구 표시도 함께. 실제 삭제 QA는 사용자 사전 승인 없이 하지 않아.

## 남은 위험·재개 조건

1. 실기기 QA 전에는 병합하지 않는 게 안전해(시각 결과는 자동 검사로 보호 안 됨).
2. 화면 낭독기: 카드의 선택 상태 전달은 이번에 바꾸지 않았어(별도 범위). 상단 삭제 버튼은 `Role.Button`+보이는 `삭제` 글자로 읽혀.
3. 위 141일차 반말 절의 용어·알약형 후보는 그대로 대기.

---

# HANDOFF — 2026-11-23 141일차: 안내 문구 반말 통일

피코(Claude Code), 수동 표준 모드. 사용자 작업지시서로 앱 공식 문체를 반말(해체)로 확정하고, 화면 표시 문장 중 해요체·합니다체만 반말로 바꿨어. 작업 브랜치 commit/push·PR·필수 CI까지 승인됐고 **main 병합은 사용자 최종 승인 전 금지**야. 140일차 PR #36·#37은 이미 병합돼 있어(시작 main = `bde0420`).

## 현재 상태와 변경 범위

- 브랜치 `feature/day141-voice-banmal`(origin/main `bde0420`에서 분기, 원본 폴더). 갤러리 B안(종이 도장형) 구현은 별도 후속 작업이고, 그 비교 목업 `docs/ai/mockups/gallery-selection-delete-day141.html`은 미추적으로 보존(이번 커밋 제외). B안 탐색용 빈 브랜치 `feature/day141-gallery-selection-ui`(커밋 0, 로컬 전용)가 남아 있어.
- 조사 기준(화면 표시 458곳 중 해요체 34 + 합니다체 41 = 75곳)을 다시 확인하고 74곳을 반말로 바꿨어. 문자열만 바꿨고 기능·저장·삭제·Undo·Room schema 19·UI 색/크기/배치·알약형 모양은 무변경.
  - 실패창 제목은 반말인데 본문(`exception.message`)이 합니다체로 뜨던 문제: 카메라·사진 저장·스티커/테이프 사진·이미지 내보내기 예외 문구 41곳을 `~하지 못했어.`/`~할 수 없어.`로 맞췄어.
  - 삭제: 엽서 편집 `이 엽서를 삭제할까?` / `삭제하면 되돌릴 수 없어.`, 갤러리 `엽서 N장을 삭제할까?` / `삭제하면 되돌릴 수 없어.`. 갤러리 선택·삭제 흐름은 승인된 B안 방향대로 단위를 `장`으로 바꿨어(`N장 선택`, `엽서 N장을 삭제했어.`, 부분 실패 `N장 삭제했고, N장은 삭제하지 못했어.`). 갤러리 밖 단위는 무변경.
  - 미래 우체통 보내기 창·봉인 화면, 스티커 통 빼기 창, 카메라 안내, 빈 화면, 공유 시트, 쫑쫑컵 안내도 반말로.
  - 감성 문구는 말끝만 바꾸고 유지: `수정구가 추억의 좌표를 맞추고 있어`, `M월 d일의 이야기야!`, `오늘까지 N번 만났어!`(물결표만 뺌), `N에 다시 만나자.`
- **의도적으로 남긴 존댓말 1곳:** 인트로 비밀 문구 `비개발자가 만들었어요`(`AppIntroScreen.kt`, 테스트로 고정된 제작자 서명). 사용자 판단 대기.
- 접근성 전용 문구, 명사형 버튼·라벨, 기존 반말 문구는 손대지 않았어.

## 검증

- **로컬 자동검증 — 실행:** 전체 `testDebugUnitTest` 1,303건·139 suite 실패 0, `assembleDebug` 성공(Gradle 9.9.1, Zulu 17). 테스트 기대값만 갱신(6파일: 삭제 결과 문구, 선택 개수 문구 구조 검사, 내보내기 실패 문구, 랜덤 엽서·방문 횟수 라벨, 정사각형 저장 실패 메시지).
- 문구 재스캔: 화면 표시 문장 중 존댓말은 위 1곳만 남음.
- **TEST-COVERAGE-MAP — 변경 없음:** 테스트 수·보호 범위는 같고 기대 문구만 바뀜.
- **실사용 기기 instrumentation — 불필요**(변경 없음).
- **실기기 감각 QA — 미실행(기기 미연결, `adb devices` 0대):** 바뀐 문구는 대부분 같거나 짧아. 길어진 것은 `이 엽서를 삭제할까?`(창 제목), `엽서 N장을 삭제할까?`, `엽서 N장을 삭제했어.`(토스트) 정도인데, 잘림 여부는 코드상 줄바꿈 가능한 자리라 문제없을 것으로 보지만 기기에서 확인하지 않았어.

## 남은 위험·재개 조건

1. 사용자 판단 대기 용어: 패턴/무늬, 편집/수정, 개/장(갤러리 밖), 글귀/텍스트/문구, 색/색상, 잠시 뒤/잠시 후, 엽서/포스트카드, 엽서/편지, 꾸미기/편집 내용. 이번에 바꾸지 않았어.
2. `수정구가 추억의 좌표를 맞추고 있어`(저장 중 문구)는 의미가 흐려 대안 검토 후보.
3. 알약형 UI 5곳(공유하기 버튼, 갤러리 빈 화면, 검색 결과 없음, 카메라 촬영 안내, 쫑쫑컵 안내)은 후속 디자인 후보로 유지, 이번 변경 0건.
4. 갤러리 B안 Compose 구현은 별도 승인 단계.

---

# HANDOFF — 2026-11-22 140일차 마지막: 펀칭 책상 공간감 · 펀칭 뒤 편집 화면 진입

피코(Claude Code), 수동 표준 모드. PR #36(아래 절)은 main에 Merge commit `3d56253`으로 병합됐고 main CI는 verified-merge로 성공, 작업 브랜치는 정리됐어. 사용자 추가 지시로 최신 main에서 `feature/day140-punch-desk-and-editor`를 만들어 두 가지만 바꿨어. **main 병합은 사용자 승인 전 보류.**

- **공간감(`StampPunchScreen.kt`):** 배경을 기존 종이색 중심에서 가장자리로 아주 조금 어두워지는 책상 면(radial gradient)으로 바꿨어. 매트는 평면 안쪽으로 들여 그려(둥근 모서리 1.6) 책상 위에 놓인 판으로 표현했어. 책상 높이에 앞쪽 두께 면(MAT_THICK 2.2)과 넓은·짧은 접지 그림자 두 겹을 두고, 종이가 매트에 얹힌 짧은 접촉 그림자를 더했어. 장면 전체에는 먼 쪽 가장자리가 한쪽당 3.5% 좁아지는 원근(`setPolyToPoly`)을 걸었어. 펀칭기 그림자는 가까울수록 짙고 또렷해지게 조정했고, 날이 닿을 때 C2 윤곽을 따라 눌린 그늘이 생기게 했어. 예전 무대 색 띠와 둥근 잘림은 없앴어(펀칭기가 무대 밖 책상 위로 빠져나감). C2 천공선·2.8초 시간표·장면 구성·사진 표시는 무변경.
- **펀칭 뒤 편집 화면:** 기존 `insertPostcard`가 돌려주는 Room 자동 id를 `CaptureState.Success.postcardId`로 넘겨, 펀칭이 끝나면 기존 `detail/{id}` 경로로 바로 들어가. `popUpTo("camera") { inclusive = true }`라 갤러리를 거치는 이중 전환이 없고, 편집에서 뒤로 가면 갤러리야. id가 0 이하(비정상)면 예전처럼 갤러리 복귀(`editablePostcardIdOrNull`). 복귀 게이트(저장당 1회), 저장 중·실패·취소 분기, 움직임 줄이기 600ms는 그대로라 실패·취소 때 편집 화면으로 가지 않아. 엽서는 저장 때 한 번만 insert되고 편집 화면은 그 행을 열기만 해. DetailScreen·Undo/Redo·저장 로직·Room schema 19 무변경.
- 변경: `StampPunchScreen.kt`, `StampPunchTimeline.kt`(id 판정 함수), `CameraScreen.kt`(`onOpenSavedPostcard`), `CameraViewModel.kt`(insert id 보존), `MainActivity.kt`(카메라 → 편집 이동), `StampPunchTimelineTest.kt`(+1건), 이 HANDOFF, `TEST-COVERAGE-MAP.md`.
- **로컬 자동검증 — 실행:** `StampPunchTimelineTest` 8/8, 전체 `testDebugUnitTest` 1,303건·139 suite 실패 0, `assembleDebug` 성공.
- **실기기 QA — 실행(승인된 실사용 기기, 사용자 승인 `adb install -r`, firstInstallTime 유지, 설치 전후 사진 15개 동일):** 저장 1회 → 펀칭(책상·매트 두께·접지 그림자·원근 프레임 확인) → 갤러리 없이 방금 저장한 엽서 편집 화면(같은 사진·날짜) → 뒤로가기로 갤러리, 사진 파일 +1(중복 없음), 임시 0, FATAL 없음. 사용자 육안 "둘 다 좋아".
- 미검증: 움직임 줄이기 상태에서 편집 화면 진입은 기기에서 다시 확인하지 않았어(코드상 같은 `onFinished` 경로). 회전·저장 실패 실기기 재현은 이전과 같이 미검증.

---

# HANDOFF — 2026-11-22 140일차: C안 우표 펀칭 모션 앱 구현

피코(Claude Code), 수동 표준 모드. 사용자 140일차 작업지시서로 138일차 채택 C안을 앱에 구현하고, 작업 브랜치 commit/push·PR·필수 CI 확인까지 승인됐어. **main 병합은 사용자 최종 승인 전 금지**야. 아래 139일차 이하 원문은 당시 상태로 보존했어.

## 현재 상태와 변경 범위

- 시작 local main = origin/main = `3d8fc55`(PR #35 병합). 작업 브랜치 `feature/day140-stamp-punch-motion`(원본 폴더, 새 worktree 없음). 시작 tracked/staged 변경 0개, SAFE 38개 일치, 기존 미추적 47개(무시되는 `.claude/settings.local.json` 포함) 해시 기준선 기록.
- 저장 성공(`CaptureState.Success` = 자르기 + DB insert 완료) 화면을 수정구 대기(1,100ms)에서 **C안 펀칭 → 갤러리 복귀**로 바꿨어. 첫 구현은 목업 그대로 1,900ms였고, 실기기 확인 뒤 사용자 후속 요청으로 **2,800ms**로 늘렸어(아래 속도 조정). 저장 중(`Saving`) 화면, 실패(`Error`) 문구, 취소(coroutine 취소 → 임시 파일 정리) 경로는 그대로야. 펀칭은 성공 상태에서만 그려져.
- 새 파일: `ui/camera/StampPunchTimeline.kt`(목업 `CANDS` C안·`stateAt` 직역 순수 함수 + `SuccessExitGate`), `ui/camera/StampPunchScreen.kt`(Canvas 한 장). 수정: `CameraScreen.kt`(Success 분기 교체, 1,100ms `LaunchedEffect` 제거), `CameraViewModel.kt`(`claimSuccessExit()` 추가). 테스트: `test/.../ui/camera/StampPunchTimelineTest.kt` 7건. 문서: 이 HANDOFF, `TEST-COVERAGE-MAP.md`.
- 장면: 커팅 매트 위 고정된 종이에 방금 저장한 사진이 C2 우표로 인쇄 → 펀칭기(C2 날 + C2 창 판) 하강·누름 → 1,050ms에 종이가 `시트 − C2`(Path Difference) 구멍 + 같은 C2 조각으로 바뀜 → 펀칭기 상승 → 조각만 높이 5로 들려 그림자 생김 → 정착 후 종료 정지 → 복귀. 윤곽은 `PostcardRenderSpec.createPinkingPath` 재사용(C2 재구현 없음).
- 목업과의 차이: CSS 3D(rotateX 40°·perspective)를 정사영 2D 근사(평면 y×cos40°, 높이 z는 위로 sin40°, 높이에 비례한 작은 확대)로 그렸어. SVG 흐림 대신 겹친 반투명 층 그림자(minSdk 26 하드웨어 캔버스 호환), 종이 노이즈 결 생략, 우표 그림은 실제 저장 사진(우표 크기로만 decode, 사진 로딩은 최대 400ms 대기 후 진행).
- 중복·생명주기: 복귀는 `SuccessExitGate`로 같은 저장에 한 번만 `popBackStack`. 진행 시각은 `rememberSaveable`이라 재생성 시 이어서 재생. 뒤로가기는 기존 BackHandler(Saving/Success 차단) 유지. 저장 연타는 기존 `CropReady` 검사로 무시. 복귀 직전 `resetState()`는 더 부르지 않아(카메라 미리보기가 나가는 화면에 잠깐 보이지 않게). VM은 pop 시 정리돼.
- 움직임 줄이기(`rememberSystemReducedMotion`, 애니메이터 배율 0): 보간 없이 잘려 들린 끝 장면만 600ms 보여 주고 복귀. 배율 0.5 등은 Compose 기본 배율을 따라.
- Room schema 19·Entity·DAO·저장 순서·파일 소유권 로직 무변경.

## 검증

- **속도 조정(사용자 후속 지시, 같은 브랜치·PR #36):** 장면·높이·그림자·디자인은 그대로 두고 `StampPunchTimeline`의 시간과 곡선만 바꿨어. 하강 120–950(종이에 가까울수록 감속하는 inOutCubic, 기존 inQuad), 누름 950–1,180·절단 1,050(누름 100ms 뒤 즉시 전환), 상승 1,180–1,800(천천히 떨어져 빠져나가는 inOutCubic, 기존 outQuart), 분리 확인 1,800–1,900, 들림 1,900–2,350(높이 5, outCubic 유지), 정착·종료 2,350–2,800 후 복귀. 움직임 줄이기 600ms·복귀 게이트·저장 분기 무변경.
- **속도 조정 실기기 재검증 — 실행:** 사용자 승인 `adb install -r`(firstInstallTime 유지, 설치 전후 사진 14개 동일). 저장 1회에서 PC 연속 스크린샷으로 하강(펀칭기 위), 접촉·누름(펀칭기가 종이 위), 절단 후 분리(절단선·펀칭기 빠짐), 들림(조각 그림자·구멍 속 매트)을 약 2.8초 동안 확인. 사용자 육안 "이 속도 좋아". 앱 FATAL 없음, 임시 파일 0. 확인 중 사용자가 엽서 1장을 직접 삭제했어(파일 수 변화 원인).
- **로컬 자동검증 — 실행:** 속도 조정 후 새 테스트 7/7(시간표 순서, 하강 감속·상승 출발 완만 검사 추가), 전체 `testDebugUnitTest` 1,302건·139 suite 실패 0, `assembleDebug` 성공(Gradle 9.9.1, Zulu 17).
- **실사용 기기 instrumentation — 불필요:** 추가·변경 없음.
- **실기기 감각 QA — 실행(승인된 실사용 기기 SM-S936N, 사용자 승인 `adb install -r`, firstInstallTime 유지·기존 사진 14개 보존 확인):** 정상 저장 → 펀칭 1회 → 갤러리 복귀·새 엽서 표시(사용자 "잘 됐어"). PC로 받은 연속 스크린샷에서 펀칭기 하강, 절단 후 구멍 속 매트·조각 그림자·들림 확인. 연타 + 재생 중 뒤로가기: 엽서 1장만 생성, 복귀 1회, 앱 종료 없음. 애니메이션 끔: 끝 장면 후 바로 복귀(사용자 확인), 배율 1.0 복원 확인. 5회 저장 동안 이 앱 FATAL 없음, `postcards_temp` 0개.
- **미검증·한계:** 저장 실패 화면은 안전한 재현 수단이 없어 코드 경로 확인만(기존 Error 분기 무변경). 회전 중 재생성 이어 재생은 실기기 미확인. 반복 저장 메모리는 측정 화면 상태가 달라 PSS 265MB(3회 후)·324MB(5회 후, Graphics 44→121MB)를 엄밀히 비교하지 못했어 — 누수 단정도 배제도 하지 않아. 녹화 영상(h264)은 PC 디코더가 없어 프레임 분석 미실행(세션 scratchpad, 저장소 밖).
- 테스트 중 생긴 사용자 확인 사항: 19:16 저장 엽서는 사용자가 앱에서 직접 삭제했어(파일 소실 아님). 오늘 테스트 엽서는 기기에 남아 있고 에이전트는 지우지 않았어.
- **TEST-COVERAGE-MAP — 갱신 완료:** 기존 문서 맨 위에 140일차 절 추가(JVM 테스트 파일 +1·@Test +6, 보호·공백 범위). 새 Markdown 파일은 만들지 않았어.

## 남은 위험·재개 조건

1. 사용자가 실제 모션을 다시 보고 2D 근사(우표가 가로로 눌려 보이는 원근, 매트 위아래 띠, 펀칭기 크기·그림자 진하기)를 승인해야 최종 확정이야. 조정 요청은 같은 브랜치에서 수치만 바꿔.
2. main 병합은 PR head/base·CI를 사용자가 검토·승인한 뒤에만.

---

# HANDOFF — 2026-11-21 139일차 후속: Markdown 운영 규칙 최소 정비

패코(Codex), 수동 표준 모드. 사용자 후속 작업지시서로 기존 규칙 최소 수정·기존 HANDOFF 갱신·작업 브랜치 commit/push·PR·필수 CI 확인까지 승인됐어. **main 병합은 별도 최종 승인 전 금지**야. 아래 선행 작업 원문은 당시 상태로 그대로 보존했어.

## 현재 상태와 변경 범위

- 시작 local main = origin/main = GitHub 실제 main = `ceea1b488a84d02b64f659c04f21f809524b0ffe`. PR #34는 이미 병합됐고, 그때 작업 브랜치 정리도 끝났어. 아래 원문의 미병합·commit 전 상태는 현재 상태가 아니야.
- 작업 브랜치 `docs/day139-markdown-rules`, 작성 시점 HEAD는 위 시작 SHA야. 시작 tracked/staged 변경 0개, 기존 미추적 47개와 SAFE 38개 해시 일치. 새 worktree 없음.
- 저장소 수정은 `AGENTS.md` 문서·목업 저장 위치 절의 기존 두 항목과 이 HANDOFF뿐이야. 채팅 인수인계·기존 HANDOFF 갱신·명시적 독립 파일 생성을 구분하고, 기존 문서 우선·승인된 독립 증거 보존·재승인 방지 원칙을 유지했어. 과거 문서의 사실관계는 코드·설정·Git·CI와 대조하되 확정된 사용자 결정·안전 규칙은 임의로 무효화하지 않아.
- `CLAUDE.md`와 에이전트별 실행 지침은 기존 공통 규칙 참조로 충분해 무변경. README의 CI 버전 오기는 사용자 지시대로 별도 정정 사항으로 남겼어. 37개 Markdown 재감사·새 보고서/관리 대장·파일 이동/삭제 없음.

## 외부 사용자 플러그인 — 저장소 commit 밖의 변경

- 원본 `%USERPROFILE%/plugins/post-card-memory-workflow/skills/`의 `post-card-memory-workflow/SKILL.md`, `write-project-handoff/SKILL.md`만 수정했어. 작업 루틴은 공통 구분을 참조하고 과거 사실 대조를 명확히 했어. 인수인계 스킬은 일반 요청의 채팅 제공을 기본으로 하고 별도 파일 생성은 명시적 요청/승인 범위로 한정했어.
- 설치본은 `%USERPROFILE%/.codex/plugins/cache/personal/post-card-memory-workflow/0.1.0+codex.20260927080957/skills/`야. 시작 시 위 원본과 같았고 실제 스킬 목록은 이 캐시를 가리켜. 공식 재배포·재로딩 방식은 이번 확인 범위에서 확정하지 못했으므로 **캐시·플러그인 설정·버전은 임의 수정하지 않았어. 원본 수정 완료, 설치본 적용 대기**야. 현재 세션/새 세션에 자동 반영됐다고 주장하지 않아.

## 검증·한계·재개 조건

- 여섯 요청을 문구로 대조했어: 채팅 인수인계 → 채팅, HANDOFF 갱신 → 기존 문서, 명시적 독립 보고서 → 승인 범위 내 파일, 단순 조사 → 자동 파일 없음, 과거 보고서 → 최신 사실과 구분하되 확정 결정 존중, Codex/Claude → AGENTS 공통 기준. 실제 새 세션의 자동 선택·응답 동작을 실행 검증한 것은 아니야.
- **로컬 자동검증 — 실행:** 저장소 diff/공백 검사, 외부 원본의 의도한 치환 외 변경 없음·frontmatter 보존 확인, 스킬 기본 형식·상대 참조 파일 검사. 공식 `quick_validate.py`는 Python의 PyYAML 미설치로 import 단계에서 중단됐어(test infrastructure). 검증 성공으로 표시하지 않으며 패키지 설치·환경 변경은 하지 않았어.
- **Android 빌드·실사용 기기 instrumentation·실기기 감각 QA — 불필요:** 앱·테스트·Gradle·DB·자산 무변경, 기기 조작 없음. **GitHub Actions CI — 이 문서 작성 시점 미실행:** PR 생성 뒤 실제 범위와 필수 체크 결과를 최종 완료보고에서 확인해.
- 기존 HANDOFF/archive 원문·SAFE 38개·미추적 47개를 보존해. commit 전 최종 diff·민감정보·보호 해시를 재확인하고 승인된 두 저장소 파일만 명시 stage해. 최종 SHA·PR·CI 결과는 대화 완료보고에 남기며, 정상 Git 성공만의 추가 HANDOFF commit은 만들지 않아.
- 외부 설치본 적용은 원본 수정과 구분해 보고하고, 공식 적용 방법 확인 전 캐시 직접 수정으로 우회하지 않아. main 병합은 최종 PR head/base와 CI를 사용자가 검토·승인한 뒤에만 가능해. 우표 펀칭 Compose 구현은 별도 작업이며 이번 범위가 아니야.

---

# HANDOFF — 2026-11-21 139일차 선행: 저장소 구조 점검·목업 통합

패코(Codex), 수동 표준 모드. 이번 사용자 작업지시서에 따라 추적 목업만 통합하고 문서 구조를 조사했어. 우표 펀칭 Compose 구현은 보류 상태야. **사용자가 139일차 구조 정리의 stage·commit·push·PR·필수 CI 확인을 1단계 승인했어. main 병합은 미승인**이야. 이 문서는 최종 commit 전 기록이며 실제 SHA·PR·CI 결과는 최종 완료보고에서 확인해.

## 현재 결과와 Git 출발점

- 추적 목업 17개를 `docs/ai/mockups/`로 모았어. 기존 미추적 목업 30개는 `docs/mockups/`에 그대로 있어. 로컬의 두 폴더가 모두 없어졌다는 뜻은 아니야.
- 앱 Kotlin·Compose·리소스·Room·DB·Gradle 무변경. 실기기와 사용자 엽서를 조작하지 않았어. 기존 Markdown 37개는 전부 위치를 유지했어.
- 시작 local main = origin/main = GitHub 실제 main = `53edc4fbc6a5e2e29ae339d59912755ffcd6b066`. [PR #33](https://github.com/KimJinha-JJin/post-card-memory/pull/33)은 API 재조회에서도 merged=true, merge SHA도 같았어. 아래 138일차 병합 미승인 표기는 당시 기록이야.
- 현재 브랜치 `chore/day139-repository-structure-cleanup`, HEAD는 위 SHA 그대로야. 새 worktree 없음. 추적 파일 변경은 모두 이번 작업의 unstaged 변경이야.
- 시작 tracked 393개, tracked/staged 변경 0개, 미추적 47개. 미추적 구성은 루트 설정 후보 1·.claude/ 1·.kotlin/ 3·app/ 이미지 4·docs/ai/ 보안 준비 자료 8·docs/mockups/ 30개야. 보호 기준 JSON의 38개와 기존 미추적 47개 전체의 시작/종료 SHA를 대조해 보존을 확인했어.
- ignore 열거 결과 9,589개(.gradle 26·.idea 20·app 빌드 9,540·루트 build 1·heap dump 1·local.properties 1)를 정리하지 않았어. 전역 ignore 파일은 읽기 권한 경고가 있어 이 집계를 전역 규칙까지 완전한 판정으로 확대하지 않아. 저장소 .gitignore는 확인했어.
- `git-hooks-check.sh --fix` 결과 기존 pre-commit·pre-push 활성, 설정 무변경. Git ref 쓰기 sandbox 제한으로 브랜치 생성이 한 번 실패한 뒤 승인된 권한 실행으로 생성했어. 실제 파일 이동은 브랜치 전환 뒤에 했어.

## 폴더 집계와 역할

시작 시점 추적/미추적 수이며 하위 폴더를 포함해 상위 행과 중복돼. 날짜는 해당 영역의 마지막 Git 변경일이야. 로컬 파일 복사 시각을 이력으로 취급하지 않아.

| 경로 | 역할·종류 | 추적 / 미추적 | 마지막 Git 변경 | 문제점·권고 |
|---|---|---:|---|---|
| 루트 직접 파일 | MD 3·설정 등 6 | 9 / 1 | 파일별 상이 | 운영 진입점 유지, 설정 후보 보호 |
| .githooks/ | 검사 연결 훅 2 | 2 / 0 | 2026-11-15 | 유지 |
| .github/ | workflow 1·검사 SH 4 | 5 / 0 | 2026-11-19 | 목업 실행 참조 없음, 변경 없음 |
| app/ | KT 276·PNG 33·XML 7 등 | 320 / 4 | 2026-11-18 | 구조·참조만 조사, 변경 없음 |
| gradle/ | catalog·wrapper 설정 | 2 / 0 | 2026-11-19 | 변경 없음 |
| docs/ 전체 | MD 34·HTML 14·PNG 6·Java 1 | 55 / 38 | 2026-11-20 | 역할별 안내가 유용해 |
| docs/ 직접 파일 | 8월 6일 기술 보고서 MD 4 | 4 / 0 | 2026-08-06 | 보고서 이동 후보, 현재 유지 |
| docs/ai/ 전체 | 운영·관리·역사·목업 | 42 / 8 | 2026-11-20 | 현행과 날짜별 조사 혼재 |
| docs/ai/ 직접 파일 | MD 18 | 18 / 1 | 2026-11-20 | 아래 전체 분류 참조 |
| docs/ai/archive/ | 과거 HANDOFF MD 11 | 11 / 0 | 2026-11-20 | 원문 보존, 기존 상대 링크 문제 있음 |
| docs/ai/mockups/ | HTML 12·PNG 1 → HTML 14·PNG 3 | 13 / 0 → 17 / 0 | 2026-11-20 | 신규 목업 단일 경로 |
| docs/mockups/ | 추적 시안과 로컬 실험 | 4 / 30 → 0 / 30 | 2026-11-17 | 기존 로컬 자료 보호·폴더 유지 |
| docs/qa/day136/ | QA 설명·Java2D 도구·증거 PNG 3 | 5 / 0 | 2026-11-18 | 디자인 목업과 검증 증거 구분 적절 |
| docs/ai/privacy-rewrite/ | 보안 준비 JSON·CJS 7 | 0 / 7 | 미추적 | SAFE 보호, 실행·이동·수정 없음 |
| .claude/·.kotlin/·IDE/빌드 산출물 | 로컬 설정·로그·캐시 | 별도 보호/ignore | Git 이력 해당 없음 | 수동 정리 대상 아님 |

## 목업 경로 선택과 이동

`docs/ai/mockups/`는 2026-09-15 `49654c2`부터 축적됐고 최신 138일차 `89503c4`까지 이어졌어. `docs/mockups/` 추적 자료는 126일차 `5dff634`(2026-11-08)와 135일차 `860bc72`(2026-11-17)에 추가됐어. 기능별 시안 작성 과정에서 경로 선택이 갈라진 것으로 보이며, 기존 AGENTS에는 목업 단일 저장 규칙이 없었어. 작성자 의도까지 이력만으로 단정하지 않아.

경로 전체 문자열을 포함하는 추적 파일은 AI 경로 쪽 6개(문서 4·앱 주석 2), 다른 경로 쪽 6개(문서 1·앱 주석 4·QA 도구 1)였고 상대 링크도 별도로 조사했어. **13개와 최신 펀칭 목업을 유지하고 4개만 이동**하는 AI 경로가 변경 범위와 운영 문서의 기존 `mockups/` 상대 링크 측면에서 유리해. 반대 방향은 13개와 더 많은 기존 참조를 옮겨야 해. 목업은 앱 리소스·QA 증거와 계속 구분해.

아래 파일의 접두 경로를 `docs/mockups/` → `docs/ai/mockups/`로 바꿨어. 파일명 충돌은 없었어. 이동 직후 4개 모두 SHA-256이 원본과 같았어.

| 파일 | 최종 SHA-256 | 원본 대비 |
|---|---|---|
| memory-density-paper-day126.html | `8348f242101c015c7be4ae150cbe48f6d7d73debbb4df7a355f479a7bc6b00e8` | 바이트 동일 |
| day135-stamp-edge-study/c-edge-corners.png | `55011def9b4900a646dd8269b7c088da21253d499518e2d1b6d6affd70cc3178` | 바이트 동일 |
| day135-stamp-edge-study/c-small-cards.png | `20ecfeda96a6cf18bf348c5748de399043964b70f611fd16c8934c1fc31b4f7a` | 바이트 동일 |
| day135-stamp-edge-study/index.html | `3bdc16537a8c3d5bd169ebfb422b4b26d288fd2c19e249bbfa73e3f6dc029b34` | 보고서 href 1곳만 변경 |

index.html 원본 SHA는 `db9a4386b76569426bc33c18f5107be8d795d16750f2265b0134dbb212eb3ced`야. 이동 후 보고서 링크 `../../ai/DAY-135-STAMP-EDGE-STUDY.md` → `../../DAY-135-STAMP-EDGE-STUDY.md`만 바꿨어. 역치환한 바이트 전체가 원본과 일치하는지 확인해 내용·동작 변경과 구분했어.

연결 수정: DAY-135-STAMP-EDGE-STUDY.md의 링크 3개, docs/qa/day136/README.md의 링크 1개, StampPerforationPreview.java의 입력 경로 1개, 이동 HTML의 보고서 href 1개야. Java는 PC QA 재현 도구이며 앱 코드가 아니야. 기존 QA PNG는 재생성하거나 덮어쓰지 않았어.

미추적 목업 30개는 이동하지 않았어: 단독 HTML 6개(detail-topbar-height-day125, detail-topbar-variants-day125, menu-structure-day125, future-mailbox-diorama-day127, future-mailbox-inside-day129, paper-touch-feel-day130)와 day132-gallery-shake/ 10·day132-memory-box/ 5·day132-tweezer-box/ 4·day133-film-intro/ 5개야. 앱 주석의 옛 경로 4곳은 이 미추적 자료를 가리키므로 유지했어. 빈 원래 day135 디렉터리도 강제 삭제하지 않았어.

archive의 당시 경로 문자열은 원문 그대로 남겼어. 옛 126일차 경로는 [현재 HTML](mockups/memory-density-paper-day126.html), 135일차는 [현재 HTML](mockups/day135-stamp-edge-study/index.html)·[작은 카드](mockups/day135-stamp-edge-study/c-small-cards.png)·[모서리](mockups/day135-stamp-edge-study/c-edge-corners.png)로 찾아가면 돼.

## Markdown 37개 전체 진단

**유지 28개·이동 후보 8개·추가 검토 1개**야. 이동 후보도 이번에는 위치를 유지했어. 새 문서나 docs/README.md는 만들지 않았어. 문서 수를 줄이는 것이 목적이 아니야.

| 문서 또는 그룹(개수) | 현재 위치 | 역할 | 판단 | 제안 |
|---|---|---|---|---|
| AGENTS.md, CLAUDE.md (2) | 루트 | 공통·에이전트 운영 규칙 | 유지 | 진입점 유지, AGENTS 저장 규칙만 추가 |
| README.md (1) | 루트 | 프로젝트 소개·운영 문서 진입 | 유지 | 소개 기준일과 현행 상태 구분이 이미 있어 |
| HANDOFF.md (1) | docs/ai/ | 현행 교대 장부 | 유지 | 이번 결과와 이전 원문을 분리해 보존 |
| CURRENT_TASK.md, WORK_CONTEXT.md, STATUS.md (3) | docs/ai/ | 비활성 작업판·역사 맥락 | 유지 | 비활성 표기가 명확해, 수동 모드에서 재활성화하지 않아 |
| DECISIONS.md (1) | docs/ai/ | 유효·대체된 결정 근거 | 유지 | 현행 결정 기준 역할 유지 |
| IMAGE-ASSET-STANDARD.md (1) | docs/ai/ | 이미지 제작 기술 기준 | 유지 | 적용 지침과 과거 조사 기준일이 구분돼 있어 |
| IMAGE-ASSET-MAP.md, TEST-COVERAGE-MAP.md (2) | docs/ai/ | 지속 갱신 관리 목록 | 유지 | 자산·테스트 보호 범위 무변경이라 수정 불필요 |
| CI-AUDIT-79.md, CI-AUDIT-80.md (2) | docs/ai/ | CI 도입 전후 조사·실패·성공 근거 | 이동 후보 | docs/reports/ 후보. 현재 CI 규칙으로 읽지 않아 |
| DAY-111-CALENDAR-AUDIT.md, DAY-111-STICKER-POUCH-ASSET-PLAN.md (2) | docs/ai/ | 구조 감사·디자인·QA·조건부 계획 | 유지 | 지도·목업의 직접 참조가 있어 이동 이점이 작아 |
| DAY-133-SECURITY-FOLLOWUP.md, DAY-137-SECURITY-AUDIT.md (2) | docs/ai/ | 날짜별 보안 후속·의존성 조사 | 이동 후보 | docs/reports/ 후보. 잔여 위험의 현행 HANDOFF 연결은 유지해야 해 |
| DAY-135-STAMP-EDGE-STUDY.md (1) | docs/ai/ | 테두리 구조·C1/C2/C3 설계 근거 | 유지 | 펀칭 후속 직접 근거, 이번엔 링크만 수정 |
| LETTER-DAY-100.md, LETTER-DAY-100-GABI.md, LETTER-DAY-100-PACO.md (3) | docs/ai/ | 작성자별 기념 편지 | 유지 | 기술 문서 중복이 아니며 3개만 위한 새 폴더 실익은 작아 |
| atomic-storage-overwrite-stabilization-2026-08-06.md, detail-structure-audit-2026-08-06.md, detail-structure-audit-phase2-2026-08-06.md, storage-overwrite-test-failure-investigation-2026-08-06.md (4) | docs/ | 구조 감사·분리 준비·실패 원인·안정화 연속 기록 | 이동 후보 | docs/reports/에 함께 두면 찾기 쉬워져. 상호 경로 문자열도 함께 검증해야 해 |
| HANDOFF-2026-09-13-harness.md, HANDOFF-2026-09-14-history-investigation.md, HANDOFF-2026-09-14-visit-calendar-final.md (3) | docs/ai/archive/ | 하네스·방문 정책 STOP·최종 구현 | 유지 | 당시 사고·판단·승인 증거 보존 |
| HANDOFF-through-2026-09-12.md, HANDOFF-through-2026-09-20-before-close.md, HANDOFF-through-2026-09-20.md, HANDOFF-through-2026-09-22.md (4) | docs/ai/archive/ | 누적 역사와 마감 시점 | 유지 | 날짜가 겹쳐도 기록 범위가 달라, 원문 보존 |
| HANDOFF-before-day135-2026-11-17.md (1) | docs/ai/archive/ | 84~134일차 중심 누적 기록 | 추가 검토 | 큰 파일 탐색·기존 링크 문제만 후속 검토. 축약·삭제 금지 |
| HANDOFF-before-day136-2026-11-18.md, HANDOFF-before-day137-2026-11-19.md, HANDOFF-before-day138-2026-11-20.md (3) | docs/ai/archive/ | 135~137일차 원문 | 유지 | 짧은 개별 기록과 당시 승인·미검증 보존 |
| README.md (1) | docs/qa/day136/ | C2·그림자·실기기 QA 근거 | 유지 | 시안과 실제 QA 구분 적절 |

미추적 PRIVACY-REWRITE-FINAL-PLAN.md는 추적 37개 밖의 별도 보안 준비 문서야. 관리·승인 상태 추가 검토 대상으로 식별만 했고 이동·수정하지 않았어.

### archive 크기와 중복

11개 합계 1,269,359 bytes야. 개행을 정규화한 30줄 이상 연속 동일 구간을 모든 파일 쌍에서 비교했지만 없었어. 30자 이상 비어 있지 않은 동일한 줄이 3개 이상 겹치는 쌍도 없었어. 전체 파일 해시 중복도 없어. 짧은 재서술이나 같은 사건을 참조하는 의미상 중복까지 없다는 주장은 아니야.

| archive 파일명 | bytes | 범위·보존 가치 |
|---|---:|---|
| HANDOFF-2026-09-13-harness.md | 5,469 | 하네스·사고 원문 안내 |
| HANDOFF-2026-09-14-history-investigation.md | 9,254 | 방문 이력 조사·정책 STOP |
| HANDOFF-2026-09-14-visit-calendar-final.md | 28,755 | 방문 달력 최종 구현·후속 |
| HANDOFF-through-2026-09-12.md | 421,229 | 71일차까지, 앱 제거 사고·복구 범위 포함 |
| HANDOFF-through-2026-09-20-before-close.md | 187,305 | 73~79일차 중심, 마감 전 이력 |
| HANDOFF-through-2026-09-20.md | 4,074 | 79일차 보호지도·CI 조사 마감 |
| HANDOFF-through-2026-09-22.md | 15,925 | 80~81일차 CI·실패·migration·규칙 후속 |
| HANDOFF-before-day135-2026-11-17.md | 576,415 | 84~134일차 중심 누적 원문 |
| HANDOFF-before-day136-2026-11-18.md | 5,001 | 135일차 시안·미검증·승인 경계 |
| HANDOFF-before-day137-2026-11-19.md | 11,555 | 136일차 구현·시행착오·병합 후속 |
| HANDOFF-before-day138-2026-11-20.md | 4,377 | 137일차 보안·잔여 위험 |

정리안은 원문 그대로 유지야. 큰 파일만을 이유로 삭제·요약 대체·병합·재작성할 근거가 없어. archive의 상대 링크는 당시 HANDOFF 위치 기준인 곳이 있어 현재 위치에서 깨져 있어. 이동 전 파일 링크 누락 51건 → 이동 후 50건(모두 archive), 신규 누락은 없었어. 135일차 보존본 목업 링크 1건은 이동으로 자연스럽게 정상화됐어. 나머지는 원문을 바꾸기보다 별도 길잡이에서 실제 목적지를 안내하는 후속안이 적절해.

## 검증·diff·남은 한계

- Git index 추적 수는 stage 전이라 원래 경로 393개 그대로야. 이동 대응을 적용한 작업트리도 393개로 1:1 대응해. 삭제 4개+목적지 미추적 4개는 unstaged 이동 상태이며 기존 미추적 47개와 구분해야 해.
- 기존 파일 수정 5개: AGENTS.md, DAY-135-STAMP-EDGE-STUDY.md, docs/qa/day136/README.md, docs/qa/day136/StampPerforationPreview.java, 이 HANDOFF.md. 이동 4개 중 index.html의 href 1곳만 의도적으로 변경했어.
- AGENTS에는 신규 HTML·PNG 저장 경로, 복수 파일 하위 폴더, 목업/앱 자원/QA 구분, 현행/과거 기록 구분, 새 문서 전 기존 문서 재사용 확인만 추가했어.
- **로컬 자동검증 — 실행:** 이동 직후 4개 SHA 일치, 최종 3개 동일·HTML 링크만 변경, 목업 HTML 14개 inline JavaScript 구문 검사, docs PNG 6개 헤더·청크 경계·IDAT 압축 해제, Markdown 상대 파일 링크 전후 비교, 내부 경로 검색, 보호 자료 해시, diff·민감정보 검사. 브라우저 동작·시각 재생은 미실행이라 기존 렌더링 QA와 이번 정적 검사를 구분해야 해.
- **Gradle/JVM/APK 전체 빌드 — 불필요:** 앱·빌드 입력 무변경. Java2D 도구는 입력 경로만 검증했고 재실행하지 않아 QA PNG를 보존했어.
- **실사용 기기 instrumentation — 불필요.** CONDITIONAL/FORBIDDEN은 격리 환경이 없어 실행 불가이며 이번 대상이 아니야. 기기 연결·설치·DB·파일 조작 없음.
- **GitHub Actions CI — 미실행:** 아직 commit·push·PR 없음. HTML·PNG·Java도 포함하므로 향후 docs-only 생략을 가정하지 말고 실제 CI 범위 판정과 결과를 확인해야 해.
- **실기기 감각 QA — 불필요:** 앱 결과 무변경. TEST-COVERAGE-MAP 변경 없음(앱 테스트·보호 범위 무변경).

## 후속 제안과 펀칭 재개 조건

1. 현재 위치를 유지하는 것이 기본 권고야. 실제 이동 이점이 있는 후보는 docs/ 기술 보고 4개 + CI-AUDIT 2개 + 보안 보고 2개, 총 8개를 `docs/reports/`로 모으는 안이야. 사용자 승인 전 이동하지 않아. 상호 링크·원문 경로·현행 기록 연결을 먼저 검증해야 해.
2. `docs/README.md`는 운영·보고서·목업·QA·archive 역할과 큰 파일의 날짜 범위를 안내하면 유용해. 새 목차 자체를 늘리지 않도록 보고서 이동과 함께 승인받을 후속 후보로만 남겼어. 현행 상태·규칙 본문을 복제하지 않는 방향을 권장해.
3. 미추적 목업 통합·Git 추적 추가는 별도 사용자 판단 대상이야. 새 저장 규칙이 기존 보호 자료 이동 승인을 뜻하지 않아.
4. 다음 행동은 승인된 이 구조 정리만 명시적으로 stage·commit·push하고 main 대상 별도 PR·필수 CI를 확인하는 것이야. PR·head/base SHA·실제 CI 검증 범위를 보고한 뒤 main 병합 승인 대기에서 멈춰. main 병합은 별도 2단계 승인이고 펀칭 작업과 섞지 않아.
5. 펀칭은 별도 구현 작업지시서로 재개해. 기준은 [138일차 C안](mockups/stamp-punch-motion-mockup.html), [C2 설계](DAY-135-STAMP-EDGE-STUDY.md), [136일차 QA](../qa/day136/README.md)야. C안 1,900ms·저장 성공 뒤 대기 화면 대체·갤러리 복귀 결정을 유지하고 저장 중/실패/취소, 성공 시점 동기화, 뒤로가기·연타, reduced motion, 사진 decode·메모리를 검토해. 이번에는 구현하지 않았어.

아래 138일차 원문은 그대로 보존한 역사 기록이야. 현재 Git·승인·미검증 상태는 위 139일차 절을 먼저 읽어.

---

# HANDOFF — 2026-11-20 138일차: 우표 펀칭 모션 목업 · C안 채택

피코(Claude Code), 수동 표준 모드. 사용자 138일차 작업지시서(C2 구조 조사 → 독립 HTML 비교 목업 → 브라우저 검증 → 사용자 채택)와 최종 승인(C안·(가) 적용 결정 기록, 목업 종료 표현 정리, 목업·HANDOFF·archive 한정 commit/push/PR, **main 병합 미승인**)을 수행했어. 직전 137일차 HANDOFF 원문은 [archive/HANDOFF-before-day138-2026-11-20.md](archive/HANDOFF-before-day138-2026-11-20.md)에 바이트 그대로 보존했어.

## 현재 상태

- 시작 실측: 원본 폴더 `main` = `origin/main` = `10afcf7`(PR #32 병합). 137일차 HANDOFF의 "main 병합 미승인"은 작성 시점 기록이고, 실제로는 이후 병합됐어. 미추적 파일은 기존 보호 자료 목록 그대로였어.
- 작업 브랜치 `feature/day138-stamp-punch-mockup`(원본 폴더, `10afcf7`에서 생성). 새 worktree는 만들지 않았어. 이전 세션 scratchpad의 `head-baseline-worktree`(prunable 표시)는 건드리지 않았어.
- 산출물: [stamp-punch-motion-mockup.html](mockups/stamp-punch-motion-mockup.html) 한 파일(외부 자원·CDN 없음). 판정 **138일차 완료 / C안 채택 / 실제 앱 구현 대기**.
- 앱 소스·리소스·Room·Gradle·C2 테두리는 **무변경**.

## 확정된 제품 결정(2026-11-20, 사용자)

- **C안(경쾌한 손맛형) 채택.** 전체 1,900ms 유지: 접촉 540, 절단 560, 펀칭기 상승 600–860, 분리 확인 860–1060, 우표 들림 1,060–1,360(높이 5), 정착 1,360–1,660 후 종료 정지.
- **적용 위치 (가):** 저장 후 기존 대기 화면(`TeleportWaitingScreen`, `CaptureState.Success` 뒤 1,100ms)을 펀칭 애니메이션으로 대체하고, 끝나면 **지금처럼 갤러리로 복귀**. 꾸미기 화면 진입 흐름은 바꾸지 않아.
- **길이 차이:** 기존 성공 대기 1,100ms → C안 1,900ms(+800ms). 실제 저장 완료 시점·화면 이동과의 동기화는 139일차 구현 단계에서 검토해.
- 목업 정리: 종료의 어두워짐(조명 변화)과 "꾸미기로 넘어가는 암시" 문구를 제거했어. 종료는 우표가 들린 채 멈추는 장면이고 특정 화면 이동을 암시하지 않아. 펀칭·절단·상승·들림 타이밍과 움직임은 그대로야. A/B는 비교 기록으로 남겼어.

## C2 구조 조사 요약(읽기 전용)

- 윤곽 원본: `utils/StampPerforation.kt traceStampPerforation`(단위 정사각형, 16구간·입구 48%·깊이 15%). Android 어댑터는 `utils/PostcardRenderSpec.kt createPinkingPath`(RectF 스케일 + `Path.arcTo`), Compose는 `ui/components/StampPhoto.kt PinkingPhotoShape/StampPhoto`가 같은 Path를 감싸. 흰 테두리는 같은 윤곽 2배 굵기 선을 윤곽 안으로 clip(exporter `STAMP_BORDER_WIDTH`=18 / 우표 1000).
- 목업은 `traceStampPerforation`을 같은 연산 순서로 JS로 옮긴 경로 문자열 하나(`STAMP_D`)로 구멍(시트+STAMP_D, evenodd)·조각·펀칭날·펀칭기 창·그림자·절단선을 모두 그려. 윤곽 닫힘 오차 5.5e-17.
- 진입 흐름: 갤러리 → `camera` → `CropEditorScreen`(`PinkingPhotoGuide`) → `saveCroppedPhoto` → `TeleportWaitingScreen`("우표를 정리하는 중") → `CaptureState.Success` 1100ms → `popBackStack()`으로 **갤러리 복귀**. 꾸미기(`detail/{id}`)로 바로 가는 경로는 없어. NavHost에 커스텀 전환 없음(기본값).
- 움직임 줄이기: `ui/gallery/StickerStashPouch.kt rememberSystemReducedMotion()`(ANIMATOR_DURATION_SCALE==0), `DecorationLiftFeel.kt` 등이 사용.

## A/B/C 시간표(ms, HTML `CANDS` 값과 동일)

| 시안 | 전체 | 하강 | 접촉 | 절단 | 펀칭기 상승 | 분리 확인 | 우표 들림 | 들림 높이 |
|---|---:|---|---:|---:|---|---|---|---:|
| A 정석형 | 2600 | 300–900 | 900 | 900 | 980–1480 | 1480–1780 | 1780–2280 | 8 |
| B 분리 강조형 | 3000 | 300–1000 | 1000 | 1220 | 1260–1860 | 1860–2200 | 2200–2700 | 14 |
| C 경쾌한 손맛형 | 1900 | 250–540 | 540 | 560 | 600–860 | 860–1060 | 1060–1360 | 5 |

## 검증

- **브라우저 시각 검증 — 실행:** Chrome 확장 미연결이라 로컬 Edge headless + DevTools 프로토콜로 조작·캡처(임시 프로필·캡처는 세션 scratchpad, 저장소 밖). 5개 장면 정지, 재생 중 시간 진행, 일시정지 후 정지 유지·이어서 재생, 반복/반복 해제 시 종료 정지, 후보별 단독 재생, 움직임 줄이기 3상태 전환, 390px(가로 스크롤 없음)·1280·1700px, 스크립트 오류 0건 확인.
- **구멍·조각 일치 픽셀 비교 — 실행:** 펀칭기를 숨긴 같은 조건에서 "절단 전 한 장" vs "절단 후 조각 제자리(절단선 숨김)"를 DPR2로 비교. 차이는 우표 윤곽·그림 경계선의 안티에일리어싱 띠뿐이고 면 영역 차이는 없었어(변경 픽셀 1.6%, 모두 선 위).
- **미검증:** 실제 사람 눈의 60fps 체감, 저사양 기기 성능, `prefers-reduced-motion` OS 설정 자체(체크박스 시뮬레이션만 확인), Android Compose 픽셀 일치.
- 로컬 Gradle/JVM — 불필요(앱 무변경). 실사용 기기 instrumentation — 불필요. 실기기 감각 QA — 불필요(HTML 목업). TEST-COVERAGE-MAP — 변경 없음.
- **종료 표현 수정 후 재검증 — 실행:** 같은 방식으로 윤곽 자기 점검(STAMP_D 81곳 일치·닫힘 오차 5.5e-17), C안 시간표·단계 표시, 종료 장면(어두워짐 없음), 일시정지 유지·이어서 재생·반복, 움직임 줄이기 3상태, 390px 가로 스크롤 없음, 구멍·조각 픽셀 비교(면 영역 차이 없음), 스크립트 오류 0건을 다시 확인했어.
- SAFE 보호 기준 `protected-baseline.json` 38개 SHA-256 시작·수정 후 모두 일치.

## 남은 위험·후속 후보(승인 전 미실행)

1. 139일차 실제 구현은 별도 작업지시서 대기. 검토할 것: 저장 중(`CaptureState.Saving`) 화면과 펀칭 시작 시점, 저장 실패·취소 때 펀칭을 보여주지 않기, 1,900ms 동안 뒤로가기·연타 처리, 움직임 줄이기에서의 짧은 대체 표시, 실제 촬영 사진을 우표 면으로 쓸 때의 decode·메모리.
2. Compose 구현 예상: 기존 `createPinkingPath` 재사용(구멍은 `Path.op(DIFFERENCE)` 또는 evenodd), `graphicsLayer` 기반 들림, 움직임 줄이기 시 즉시 종료 상태. 3D 원근은 목업 연출이라 앱에서는 2D 근사가 필요할 수 있어.

## Git 출발점

- 변경 파일: `docs/ai/mockups/stamp-punch-motion-mockup.html`(신규), `docs/ai/HANDOFF.md`, `docs/ai/archive/HANDOFF-before-day138-2026-11-20.md`(신규, 137일차 원문 — 사용자 승인으로 포함).
- 1단계 승인 범위: 위 세 파일 명시적 stage → commit → push → PR → 필수 CI 확인. 이 HANDOFF는 commit 전 작성이라 SHA·PR 번호·CI 결과는 대화 완료보고와 PR 기준으로 확인해.
- **main 병합은 미승인.** 성공 기록만을 위한 추가 HANDOFF commit은 만들지 않아.
