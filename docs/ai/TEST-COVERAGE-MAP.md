# 테스트 보호지도 — 최신 실행 결과는 맨 위 절

## 180일차 — 기억밀도 S3-A 크림 법랑 창문 저울 (Balanced · M-Direct) 정식 구현 (2027-01-02, 제코)

- JVM `@Test` 총 **1,921건**(1,918 → 1,921, +3). `src/test` 1,562 → **1,563건**(180 테스트 파일 + 도우미 1 = 181파일), `src/testDebug` 356 → **358건**(44 테스트 파일 + 도우미 2 = 46파일). `src/androidTest` **21건/8파일**은 `:app:assembleDebugAndroidTest` 컴파일만 확인했고 실기기에서 실행하지 않았어.
- 로컬 자동검증: 단일 전체 실행(`:app:testDebugUnitTest`) **1,921/1,921 통과(225 suites)**, 실패·오류·건너뜀 0. Debug APK·AndroidTest APK 빌드 성공, Lint 오류 0(변경 5파일 신규 오류·경고·힌트 0).
- `ui/gallery/MemoryScaleModelTest` 10 → **11건**(`src/test`): 기존 집계·기간·용량 확장·축소 모션·0/음수·이력 무의존성 회귀 유지 + `formatMemoryScaleTickLabel`(0~2만·1억), S3-A 0/1/11/21/30/60/125/12,500장 눈금·지침 좌표 일치, M-Direct 1.7초 직결 동시 하강 및 물리 한계 클램프, 대조용 `LEGACY_M0` 2.4초 동일 종착 검증.
- `ui/gallery/MemoryScaleWiringStructureTest` 5건(`src/test`): `drawWithCache` 정적 캐시, 추가 `ImageBitmap(` 0개, 프레임(`onDrawBehind`) 내 `Path()`/`Brush.` 할당 0개(`coilBackPath`/`coilFrontPath`/`pointerPath` `.reset()` 재사용), 무진동(`vibrateOnce` 미호출), 직접 터치(`clickable`/`pointerInput` 미추가), 영문 문구 및 창문 상단 세리프 `"엽서 · 장"` 부재, 접근성·축소 모션·미래 우체통 구조 검증.
- 신규 `ui/gallery/MemoryScaleRenderRegressionTest` **2건**(`src/testDebug`, Robolectric NATIVE Compose Canvas): 0/1/21/60/125/12,500장 실제 렌더링 텍스트·접근성 `contentDescription` 일치 및 0↔21↔60장 픽셀 변화 확인, 페이지 비가시화→재진입 및 축소 모션 즉시 안착 검증.
- 보호 밖: TalkBack 실기기 음성 읽기, 큰 글꼴·초소형 실기기, 장시간 반복 사용 메모리 누수, instrumentation 21건 실행.

## 179일차 추가 — 삭제 경합·초안 누끼·뒤로 연타 (2027-01-01, 피코)

- JVM `@Test` 총 1,918건(1,911 → 1,918, +7). `src/test` 1,562건 그대로, `src/testDebug` 349 → 356건. `src/androidTest` 21건/8파일은 APK 빌드만 확인했어. 새 시험은 모두 수정 전 코드에서 실패하거나(5건) 보호를 뺐을 때 실패하는 것(1건)을 확인했고, 나머지 1건(다른 엽서 삭제는 기다리지 않음)은 지나친 대기를 막는 시험이야.
- `PendingSaveViewModelTest` 36 → 42건: 느린 완료 저장·초안 저장이 끝나기 전에 갤러리에서 지워도 파일이 다시 생기지 않는지, 다른 엽서의 저장은 기다리지 않는지, 기다리는 사이 갤러리를 떠나도 정리가 끝나는지, 상세 화면에서 완료 저장 중 지우는 경우, 누끼 하나가 실패하면 저장돼 있던 초안 누끼가 모두 그대로인지.
- `DetailScreenExitSaveTest` 3 → 4건: 저장을 기다리는 동안과 닫힌 직후 뒤로를 더 눌러도 한 번만 닫는지(수정 전 5번).
- `DetailViewModelDeletionRaceTest`의 드문 실패를 고쳤어. 초안 파일을 반복해 읽으며 기다려 Windows가 파일 교체를 거부했고 저장 상태가 `Failed`가 된 것이 원인이야(실패한 7번 모두 같은 상태). 저장 상태로 기다린 뒤 한 번만 읽어. 같은 조건 800번 중 7번 실패 → 1,000번 중 0번. 앱 코드 문제가 아니야.
- 보호 밖: 전원 차단, 여섯 정식 파일 중 일부만 바뀐 뒤 "원래대로", 10초 넘게 멈춘 저장, 실제 `NavController` 전환, 실기기 저장 속도.

## 179일차 추가 — 저장 안정성 EFF-12·ARCH-03 (2027-01-01, 피코)

- JVM `@Test` 총 1,911건(1,902 → 1,911, +9). `src/test` 1,562건 그대로, `src/testDebug` 340 → 349건. `src/androidTest` 21건/8파일은 APK 빌드만 확인했어.
- 최종 코드로 세 묶음(978 + 908 + 25, 224 suites) 통과. 908건 묶음은 첫 실행에서 아래 "알려진 불안정" 1건이 실패해 다시 돌려 통과했어.
- `DetailScreenExitSaveTest` 안정화: 뒤로를 누른 뒤 화면을 그리지 않고 예약된 일만 돌려. 그리는 시간(Windows 실측 약 2.5초)이 실제 시계로 흐르는 2초 이탈 상한을 넘던 것이 원인이었어. 검증 조건과 2초 정책은 그대로고, 실패 문구에 누른 뒤 지난 시간을 적어. 새 프로세스 20회 모두 통과, `awaitPendingStyleSaves()` 호출을 빼면 20회 모두 실패.
- `PendingSaveViewModelTest` 27 → 36건:
  - 완료 저장 중 앱이 꺼진 시점별로(파일 준비 중, 여섯 파일 중 1~5개만 바뀐 때, 옛 초안을 지우기 전) 그 순간의 폴더를 되살려 새 화면으로 열고 최신 편집이 보이는지 검사해. 초안이 있던 경우와 없던 경우, 누끼 사진도 포함해. 수정 전 코드에서는 옛 초안이나 옛 정식본이 떴어.
  - 최신 초안을 남기지 못하면 정식 파일이 하나도 안 바뀌는지, 교체가 중간에 실패해도 최신 초안이 남는지, 완료 전후의 연속 편집 순서가 지켜지는지.
- 구조 시험 3개(`ConfirmSaveTransactionStructureTest`, `DraftDeletionGateTest`, `StickerStorageLifecycleStructureTest`)는 초안 쓰기가 모인 `writeDraft`를 같은 조건으로 검사해. `ConfirmedDecorationPersistenceTest`는 시험 준비에서 폴더를 직접 만들게만 바꿨어.
- **알려진 불안정(위 후속 절에서 해결):** `DetailViewModelDeletionRaceTest.deletePostcard_whenDatabaseDeleteFails_recoversUnsavedDraftAndAllowsSubsequentEdits`가 드물게 마지막 대기(199줄)에서 실패해. 수정 전 코드 9/800, 수정 후 2/300으로 이번 변경 때문이 아니야. 초안 파일을 반복해 읽으며 기다려 Windows에서 파일 교체를 막는 것으로 추정해.
- 보호 밖: 실제 프로세스 강제 종료, 전원 차단(디스크에 아직 안 내려간 내용), 실기기 저장 속도, instrumentation 21건.

## 179일차 추가 — EFF-01·02·08·09·10a 정리 (2027-01-01, 피코)

- JVM `@Test` 총 1,902건(1,898 → 1,902, +5·-1). `src/test` 1,563 → 1,562건/180파일, `src/testDebug` 335 → 340건/43파일(도우미 제외). `src/androidTest` 21건/8파일은 APK 빌드만 확인했어.
- 로컬 1,902건 전부 통과(224 suites). PC 메모리 부족으로 한 번에 돌리던 실행이 중단돼, 겹치지 않는 세 묶음(978 + 899 + 25)으로 나눠 돌리고 합계를 소스의 시험 수와 맞췄어. Debug APK·AndroidTest APK 빌드 성공, Lint 오류 0·경고 136·힌트 19.
- 신규 `ui/components/ContactHapticsTest` 2건(Robolectric 가짜 진동기): 여섯 화면 진동 8종이 내보내는 시간·세기, 용도 속성 없음, 진동기 없는 기기에서 아무것도 보내지 않음. 공용 함수로 바꾸기 전 코드에서도 같은 값으로 통과했어.
- 신규 `ui/gallery/GalleryFutureMailDioramaLayoutTest` 3건(실제 Compose 화면): 높이 320·480·844dp에서 우체통이 제 높이로 보이고 눌림, 글꼴 2배에서 숨지 않고 커짐, 우편 정보를 아직 모를 때만 없음.
- 삭제 1건: `GalleryFutureMailDioramaTest.fits_onlyWhenGapSheetAndHandleReserveAllFit`. 퇴역한 숨김 규칙 계산만 검사하던 시험이라 사용자 승인으로 지웠어.
- 강화: `MemoryBookmarkDatabaseTest`는 현재 쓰는 `updatePostcardBackgroundState`로 배경·보더 일곱 칸만 바뀌고 나머지 칸과 책갈피가 그대로인지 확인해.
- 기준 변경: `StickerItemFlatBoxRemovalStructureTest`는 옛 목록 타일 개수 대신 그 목록이 되살아나지 않는지를, `VisitCalendarPaperPageStructureTest`는 달이 넘기는 값과 공용 종이 함수를 함께 검사해. `GalleryFutureMailDioramaStructureTest`·`GalleryViewSelectionStructureTest`·`AppIntroVisitPostmarkStructureTest`도 새 위치에 맞췄어.
- 보호 밖: 진동의 손끝 느낌, 실제 폰의 화면, instrumentation 21건.

## 178일차 — 앞면 보더 6종·4단계 세공 강도·A-2 종이 견본집 정식 구현 (2026-12-31, 제코)

- 최종 `@Test` 집계: 총 JVM **1,898건**(기준 1,878 → **+20건 추가, 삭제 0건**).
  - `src/test`: 1,552 → **1,563건**(+11건, 180개 테스트 파일 + 도우미 1개 = 181파일).
  - `src/testDebug`: 326 → **335건**(+9건, 41개 테스트 파일 + 도우미 2개 = 43파일).
  - `src/androidTest`: **21건/8파일** 무변경·**미실행**(`:app:assembleDebugAndroidTest --offline` 컴파일만 확인; `PostcardBackMigrationTest`·`PostcardFullMigrationChainTest`에 `MIGRATION_20_21`, `PostcardBackgroundColorSaveRaceTest`에 7컬럼 `updatePostcardBackgroundState` 시그니처 동기화).
- 로컬 자동검증 실행 결과:
  - 신규 4파일 20건 및 관련 회귀(`Background*`, `HandDrawnPatternRendererTest`, `PostcardMigrationRegistrationStructureTest`, `MemoryBookmarkDatabaseTest` 10건): **전부 통과**.
  - 전체 JVM 단일 실행(`:app:testDebugUnitTest --offline`): **1,897/1,898 통과(222 suites)**. 유일한 실패 1건은 기존 `DetailScreenExitSaveTest.backButton_closesOnlyAfterThePendingSave`(직전 전체 실행 `task-186`에서는 통과, `systemBack`·`goingToBackground`는 통과; Windows 로컬 부하 중 `click("뒤로")`의 6프레임 Skia 렌더가 실제 벽시계 2초 `PENDING_STYLE_SAVE_TIMEOUT_MS`를 넘긴 타이밍 실패). GitHub Actions CI(`build-and-test`)에서 Linux 러너 기준 전체 1,898/1,898 통과 여부를 추가 확인한다.
  - `:app:assembleDebug --offline` 성공(`58,819,916 B`), `:app:assembleDebugAndroidTest --offline` 성공(`1,160,059 B`), `:app:lintDebug --offline` **오류 0건**·경고 144건·힌트 19건.
- 신규 4파일(+20건):
  - `data/PostcardBorderMigrationTest` **2건**(`src/test`, 실제 `20.json` SQLite → Room `MIGRATION_20_21`): 기존 엽서 `CURRENT_WHITE`/`DEFAULT`/`REGULAR` 보존, 신규 엽서 기본값, 4단계 강도 저장·복원, 엽서 복제 상속, 엽서별 격리, `PostcardEditDraft` v5 왕복 호환.
  - `utils/PostcardBorderRendererTest` **9건**(`src/test`, Robolectric NATIVE Skia Canvas): 사양 상수(6종·4단계·19배색·방어적 별칭), `NONE` 0픽셀 및 `CURRENT_WHITE` 기존 픽셀 일치, **6종 × 4단계 × 밝은/어두운 배경(48조합)** 단계별 구별, **19종 승인 배색** 구별, **24조합 전체 편지지 96px 안전 영역 침범 0픽셀**, L4 결정적 렌더링, `PostcardBorderLayerCache` 생성·히트·무효화·LRU 방출·배경 무늬 무시, **4종 레이아웃 × 대표 보더(16조합)** 미리보기 캐시 vs 출력 직렌더 일치(`<= 8/255`), 견본 타일 렌더링.
  - `ui/detail/BorderEditViewModelTest` **5건**(`src/testDebug`, 실제 `DetailViewModel` + Fake DAO): 배경·보더 7컬럼 단일 원자 저장 및 강도 1회 변경=Undo 1칸·Redo 복원, `NONE`·`CURRENT_WHITE` 전환 시 강도 보존·비활성 무시·복원 정책, 엽서별 격리, 빠른 연속 선택 경합 수렴, 저장 실패 롤백.
  - `ui/detail/BorderWorkspaceUiTest` **4건**(`src/testDebug`, Robolectric 실제 Compose `BackgroundWorkspacePanel`): 360dp 폭 `NONE`/`CURRENT_WHITE` 강도 영역 완전 접힘, 360dp 폭 C안 물성 견본 4장 표시·48dp 이상 터치 영역·즉시 선택 및 배색 선택, 390dp 폭 A-2 견본집 탭 전환(`바탕 무늬`↔`엽서 테두리`).
- 기존 테스트 동기화: `MemoryBookmarkDatabaseTest`(19→21 마이그레이션 체인 반영), `BackgroundEditViewModelTest`(7컬럼 `updatePostcardBackgroundState` 목업 동기화).
- 보호 밖(179일차 실기기 QA 이월): SM-S936N 실기기 6종 보더·4단계 시각 완성도 및 손맛, 들꽃·색연필 L4 실제 프레임 시간, TalkBack, 실기기 instrumentation 21건 실행.

## 175일차 추가 — 꾸미기 저장 경합 독립 감사 (2026-12-28, 피코)

- JVM `@Test` 총 1,878건(1,867 → 1,878). `src/test` 1,552건, `src/testDebug` 315 → 326건, 파일 수 변화 없음. `src/androidTest` 21건/8파일은 APK 빌드만 확인했어. 로컬 218개 스위트 1,878건 전부 통과, 실패·오류·건너뜀 0.
- 신규 11건은 모두 수정 전 앱 코드에서 의도한 이유로 실패하고 수정 후 통과했어. 실제 ViewModel과 임시 폴더의 실제 파일, 메모리 DAO를 쓰고 파일 작업 하나를 래치로 붙잡아 순서를 고정해.
- `PendingSaveViewModelTest` 17 → 27건:
  - 완료 저장 중 도착한 편집: 자동저장된 편집이 초안 삭제에 휩쓸리지 않음, 추가된 스티커가 화면과 재진입에 남고 기존 누끼도 유지, "원래대로"는 실제 확정본으로 돌아감.
  - 실패 뒤 이탈: 완료 저장이나 자동저장이 실패한 뒤 나가도 마지막 편집을 다시 저장함.
  - 느린 저장과 재진입: 이탈 초안·완료 저장이 2초를 넘겨도 새 화면은 그 결과에서 시작함.
  - "원래대로" 직후: 바로 나가도 버린 초안이 되살아나지 않고, 새로 한 편집은 폐기되지 않음.
  - 불러오기 완료 전 자동저장·완료가 디스크 초안을 덮지 않음.
- `CameraViewModelTest` 9 → 10건. DB 등록이 끝난 직후 취소돼도 등록된 엽서의 사진 파일을 지우지 않음.
- 소스 구조 시험 3파일(`ConfirmSaveTransactionStructureTest`, `ConfirmedStickerAssetProtectionTest`, `StickerStorageLifecycleStructureTest`)은 바뀐 문구에 맞췄어. 순서 검사는 줄이지 않았고, 누른 순간의 여섯 종 고정과 초안 폐기 규칙 검사를 더했어.
- 보호 밖: 프로세스 강제 종료, 실제 Room·디스크 장애, 확정 파일 교체 도중 실패의 복구, 느린 이탈 저장 중 갤러리에서 그 엽서를 삭제하는 경우. 실기기에서는 새 시험 엽서로 촬영 저장, 복제 직후 완료와 이탈, 편집 직후 이탈, "원래대로" 직후 이탈을 확인했어.

## 175일차 — 엽서별 사진 조정과 화면 이탈 저장 경합 (2026-12-28, 패코)

- JVM `@Test` 총 1,867건(1,858 → 1,867). `src/test` 1,552건, `src/testDebug` 306 → 315건, 파일 수 변화 없음. `src/androidTest` 21건/8파일은 APK 빌드만 확인했어.
- 로컬 218개 스위트 1,867건 전부 통과. 실패·오류·건너뜀 0. Debug APK와 테스트 APK 빌드 성공. Lint 오류 0·경고 121·힌트 19.
- `PhotoAdjustmentViewModelTest` 26 → 34건. 잠금 대기 중 엽서 전환, 같은 종류의 저장 간 취소, 다른 화면으로의 실패 복원, 같은 엽서 재진입, 늦은 로드 무시, 두 ViewModel 사이의 쓰기 순서, 조회 중 저장, 대기 상한 후 취소를 검사해. 조정 9종을 순회하는 시험과 대표값으로 로드·종료 경계를 검사하는 시험을 구분했어.
- `PendingSaveViewModelTest` 16 → 17건. 겹친 레이아웃의 옛 값 되쓰기를 최신 값 유지 시험에 합쳤어. 수식언과 레이아웃이 연속 실패하면 DB 값으로 돌아가는지, 이탈 상한 뒤 화면을 닫아도 6개 즉시 저장 경로가 끝나는지 검사해. 첫 DAO 진입도 래치로 막아 빠른 응답이 메인 복귀 시점 검증을 건너뛰지 않게 했어.
- 수정 전 실패를 확인하고 관련 87건을 다시 통과했어. 실제 ViewModel·Repository와 메모리 DAO를 사용해. 실제 단말의 Room 장애, 프로세스 강제 종료, 별도 프로세스 사이의 순서는 검증하지 않았어. 174일차 스티커 파일 보호 21건도 통과했어.
- 실기기에서는 시험 엽서 61번의 크기 변경·실행 취소·다시 실행, 블러 연속 저장 직후 이탈과 재진입, 레이아웃 전환과 재진입을 ADB로 확인했어. 각 값 원복 후 엽서 21개 행과 초안 16개를 설치 전 백업과 대조했어. 실제 저장 장애 주입은 하지 않았어.

## 174일차 — 스티커 파일 누수 수정과 테스트 보강 (2026-12-27, 피코)

- 최종 `@Test` 집계: 총 JVM **1,858건**(173일차 1,839 → 퇴역 함수 테스트 2건 제거 1,837 → 신규 21건 추가 1,858).
  - `src/test`: 1,554→**1,552건**, 178개 테스트 파일 + 도우미 1개 = 179파일.
  - `src/testDebug`: 285→**306건**, 39개 테스트 파일 + 도우미 2개 = 41파일.
  - `src/androidTest`: **21건/8파일** 무변경·**미실행**(컴파일만 확인).
- 실행 결과(로컬): **1,858/1,858 통과, 218 suites**, 실패·오류·건너뜀 0. Lint 오류 0·경고 121·힌트 19. APK 2종 빌드 성공.
- **신규 `ui/detail/StickerFileLeakViewModelTest` 21건(`src/testDebug`, 실제 `DetailViewModel` + 임시 폴더의 실제 파일):**
  - 버려진 파일 정리: 삭제·되돌리기·기록 한도 초과 후 나가기, 되돌리기 후 완료, 되돌리기 → 새 편집 → 완료, 나갔다 다시 열어 완료, "원래대로", 삭제 후 바로 완료(대조).
  - 아직 쓰는 파일 보존: 스티커를 둔 채 나가기와 초안 복원(대조), 화면 안의 되돌리기·다시하기, 디스크 초안이 쓰는 파일, 확정 엽서와 "원래대로", 복제본이 같이 쓰는 원본, 스티커 통과 다른 엽서의 파일.
  - 실패 시 보존: 초안 저장 실패, 시간 초과, 배경 제거 등 진행 중 작업, 완료 저장 실패, 완료 저장 일부 성공.
  - 되돌리기 기록: 나갈 때 파일과 함께 닫힘, 지울 파일이 없으면 글자·라벨과 함께 쓰는 기록을 유지(개발 중 잡은 회귀의 재발 방지).
- **Red → Green:** 재현한 실패 7건이 수정 전 코드에서 실패하고 수정 후 통과했다. 당시 작성돼 있던 19건 중 수정 전 실패는 11건이고, 나머지 2건은 그 뒤에 추가했다. "스티커를 둔 채 나가기" 대조는 재현 시험에서 수정 전에도 정상이었다. 회귀 테스트에서는 옆 스티커를 지우는 누수 확인까지 묶어서 수정 전 11건에 들어간다. 안전장치 6종(저장 확인, 디스크 초안 보호, 일부 성공 보호, 소유 폴더 확인, 기록 먼저 비우기, 지울 것이 있을 때만 비우기)을 저장소 밖 사본에서 하나씩 빼자 모두 실패로 잡았다.
- **보강(건수 무변경, 결함 주입 확인):**
  - `utils/PostcardDraftStorageTest` 2건: 지울 초안이 없을 때의 반환값, 누끼 폴더만 없는 초안의 삭제와 폴더 미생성.
  - `utils/PostcardImageExporterShareCacheCleanupTest` 2건: 빈 공유 폴더 유지, 없는 폴더 미생성.
  - `ui/detail/UiConsistencyDay171StructureTest` 1건: "취소" 글자를 하나도 못 찾으면 실패.
- **제거:** `FutureMailLogicTest`의 `shipSlotIndex_*` 2건. 함께 제거한 `futureMailShipSlotIndex`만 검사했으므로 살아 있는 동작의 보호는 줄지 않았다.
- **감사 범위:** 1,839건은 자동 정적 검사로 전수 선별했고 의심되는 일부만 본문을 읽었다. 전부 정독한 것은 아니다.
- **보호 밖:** 편집 중 강제 종료 뒤 남는 파일, 이미 쌓인 고아 파일, 스티커 손맛, instrumentation 21건 실행. 인트로 손 도장 시간 테스트는 실제 도장 시간이 바뀌어도 잡지 못한다.

## 173일차 추가 — 잠재적 결함 4종 안정성 개선 (2026-12-26, 제코)

- 최종 `@Test` 집계: 총 JVM **1,839건**(기준 1,816건 대비 **+23건 추가, 삭제 0건, 구조 단언 1건 갱신**).
  - `src/test`: 1,549→**1,554건**, 178개 테스트 파일 + 1개 도우미(`StructureTestSource.kt`) = 179파일.
  - `src/testDebug`: 267→**285건**, 38개 테스트 파일 + 2개 도우미 = 40파일.
  - `src/androidTest`: **21건/8파일** 무변경·**미실행**(`:app:assembleDebugAndroidTest --offline` 컴파일만 확인).
  - Room schema **20**, 편집 초안 **v5** 유지.
- 실행 결과(로컬):
  - 전체 JVM XML: **1,839/1,839 통과, 217 suites**, 실패·오류·건너뜀 0.
  - `:app:lintDebug --offline`: 오류 **0건** · 경고 **123건** · 힌트 **19건**(합계 142건, 신규 지적 0건).
  - `:app:assembleDebug --offline` 및 `:app:assembleDebugAndroidTest --offline` 성공.
- **작업 A 회귀·구조 보호 (+6건, 수정 전 ViewModel 5/5 실패 Red → 수정 후 통과 Green):**
  - `ui/detail/ConfirmedStickerAssetViewModelTest` (6→**11건**, `src/testDebug`, 실제 `DetailViewModel` + 임시 폴더): 확정 마스킹테이프 사진의 51회 이력 오버플로 보호 및 다음 완료 저장 정리, 저장 실패·원래대로 복원 시 보호, 초안 재진입 이탈 sweep 보호 및 재진입 완료 저장 시 탈락 파일 정리, 원래대로 복원 시 미확정 파일 정리 및 확정 파일 보호, Undo→새 편집 Redo 소멸 시 미확정 파일 정리 및 확정·공유 파일 보호.
  - `ui/detail/ConfirmedStickerAssetProtectionTest` (5→**6건**, `src/test`): `isMaskingTapePhotoStillReferenced`·`deleteMaskingTapePhotoIfUnreferenced`·`awaitMaskingTapePhotoCleanupSweep` 기준선 포함 및 로드·저장 순서 구조 가드 추가.
  - `ui/detail/DecorationEditHistoryWiringStructureTest` (건수 동일, `src/test`): `recordMaskingTapeSnapshotForUndo`가 상한 밀려남 또는 Redo 소멸일 때만 sweep하도록 구조 단언 갱신.
- **작업 B 회귀 보호 (+5건, 수정 전 5/5 실패 Red → 수정 후 통과 Green):**
  - `ui/detail/DetailViewModelAssetOperationsTest` (6→**11건**, `src/testDebug`, 실제 `DetailViewModel` + Robolectric PAUSED Looper + 임시 폴더): `extractBackgroundColorsFromPhoto` 취소 시 `Error` 비오염, 카메라 가져오기 IO 전·복사 완료 후 Main 복귀 직전·반영 이후 취소 6단계 소유권 경계 및 임시 캡처 파일 정리, 갤러리·스티커 통 가져오기 Main 복귀 직전 취소 시 미부착 사본·캐시 누끼 회수 및 사용자·통·기존 참조 파일 보존, `copyCameraOriginal`·`copyGalleryOriginal`·`importStashedPhoto` 직접 `CancellationException` 재전파.
- **작업 C 회귀 보호 (+4건, 수정 전 핵심 3건 실패 Red → 수정 후 4/4 통과 Green):**
  - `ui/detail/DetailScreenCanvasGestureRegressionTest` (4→**8건**, `src/testDebug`, Robolectric 실제 `DetailScreen`): `controlsEnabled=false`(저장 중)에서 장식 5종·낙서 입력 차단 및 종료 후 재개, 앞↔뒤 뒤집기 애니메이션 중 앞면 스티커 조작 차단, 글자·라벨 스티커 2손가락 회전/확대 시 위치(`offset`) 팬 억제 및 라벨 고정 크기 유지, 도장 가장자리 밖 드래그 강제 취소 시 최소 가시 영역 보정.
- **작업 D 회귀·단위 보호 (+8건, 수정 전 Composable 드래그 3/4 실패 Red → 수정 후 8/8 통과 Green):**
  - 신규 `ui/detail/PhotoStickerScaleHandleRegressionTest` (**4건**, `src/testDebug`, Robolectric 실제 `PlacedPhotoStickersLayer`): 중앙 배치 바깥 드래그 이론 배율(`88/68`) 일치 및 중심 유지, 특이점 좌표 비폭발, 회전 45°·좌우 반전 스티커 연속 확대·축소 중심 무드리프트, `IntSize.Zero` 무시.
  - 신규 `ui/detail/PhotoStickerScaleHandleMathTest` (**4건**, `src/test`): `beginPhotoStickerScaleHandleGesture`·`computePhotoStickerScaleHandleDrag` 순수 계산 검증(중앙 배치, 특이점, 0.5..2.5 클램프·연속 조절, 0 크기 가드).
- **보호 밖(자동 검증 한계):** 실기기 감각 QA 4/4 통과(`SM-S936N`)로 손끝 조작감을 별도 확인했고, 실기기 instrumentation 21건 실행, TalkBack, 큰 글꼴 실기기, 실제 카메라 앱 촬영 중단·취소, 비활성 `StickerEditMode.Scale`/`Rotate` UI 실기기 조작은 미검증 상태로 유지한다.

## 173일차 추가 — Android Lint 오류 정상화와 CI 편입 (2026-12-26, 피코)

- 테스트 수·파일 수·보호 범위 무변경: JVM **1,816건/215 suites** 전부 통과(로컬), instrumentation 21건/8파일 미실행(컴파일만).
- `PostcardBackRenderingTest`는 필요 없는 `remember`만 뺐고 검사 조건·기대값은 그대로다. 실제 실행은 하지 않았다.
- `lintDebug`: 오류 5→**0**, 경고 123·힌트 19 그대로, 종료 코드 0. CI 필수 `build-and-test`에 편입해 Lint 오류가 있는 PR은 막힌다. 경고·힌트는 막지 않는다.
- Lint는 정적 분석이다. 화면·저장·진동이 실제로 맞는지는 보호하지 않는다.

## 173일차 — DetailScreen·DetailViewModel 추가 책임 분리 및 테스트 보호 체계 개선 (2026-12-26, 제코)

- 최종 `@Test` 집계: 총 JVM **1,816건**(직전 1,813건 대비 순증 **+3건** = 신규 +27건, 복제·데모 정리 -24건).
  - `src/test`: 1,573→**1,549건**, 177개 테스트 파일 + 1개 도우미(`StructureTestSource.kt`) = 178파일.
  - `src/testDebug`: 240→**267건**, 37개 테스트 파일 + 2개 도우미 = 39파일.
  - `src/androidTest`: **21건/8파일** 무변경·**미실행**(컴파일 `:app:assembleDebugAndroidTest --offline`만 확인).
  - Room schema **20**, 편집 초안 **v5** 유지.
- 실행 결과(로컬):
  - 전체 JVM XML(리팩터링 직후): **1,816/1,816 통과, 215 suites**, 실패·오류·건너뜀 0.
  - `lintDebug` 신규 경고 1건 보정(`PostcardFlipCanvasFrame.kt`의 `frontBoxModifier` → `modifier: Modifier = Modifier`) 뒤 영향받는 4개 스위트(23/23 통과)와 Debug·AndroidTest APK 컴파일을 재확인했다. 전체 `lintDebug` 재실행은 미실시이며, 최종 PR head 전체 JVM·빌드 검증은 GitHub Actions CI(`build-and-test`)에서 재확인한다.
- **신규 실제 제품 코드 기반 회귀 테스트 5파일, +27건(`src/testDebug`, 리팩터링 전 원본 `ea00173`에서 선통과 확인 후 분리 진행):**
  - `ui/detail/DecorationUndoRedoViewModelTest` 7건(실제 `DetailViewModel` + Fake DAO): 사진·글자·라벨 스티커, 마스킹테이프, 도장, 낙서 Undo/Redo, 종류별 독립 이력·상한·재진입 및 확정 저장 후 초기화.
  - `ui/detail/ConfirmedStickerAssetViewModelTest` 6건(실제 `DetailViewModel` + 임시 디렉터리): 확정 사진 스티커 원본/누끼 보호, 삭제·복원·재사용 시 참조 자산 보존, 초안 전환 시 미참조 파일 안전 경계.
  - `ui/detail/DetailViewModelDeletionRaceTest` 4건(실제 `DetailViewModel` + Fake DAO): 엽서 삭제 시 `DB 삭제 성공 → 파일 정리` 순서, DB 삭제 실패 시 사용자 파일 0건 삭제, 초안·저장 진행 중 삭제 경합 보호.
  - `ui/detail/DetailViewModelAssetOperationsTest` 6건(실제 `DetailViewModel` + `HandDrawnPatternStore`·`StickerStashOperations`·`PhotoStickerAssetOperations`): 손그림 무늬 저장·보관함 추가/제거, 사진·글자·라벨 스티커 통 담기/꺼내기/제거, 사진 스티커 사본·자산 준비 실패 시 상태 보존.
  - `ui/detail/DetailScreenCanvasGestureRegressionTest` 4건(Robolectric 실제 `DetailScreen`·`CanvasGeometry`·`PlacedDecorationLayers`·`DoodleCanvasLayer`): 캔버스 좌표 변환 왕복·경계 클램프, 붙인 장식 첫 터치 선택·이동·Undo, 낙서 획 추가·지우개·Undo/Redo, 앞뒤 뒤집기 전환.
- **잔존 복제·데모 테스트 4파일 정리(-24건, 대체 테스트 유효성 확인 후 정리):**
  - 참고: 173일차 업무지시서에 언급된 옛 4파일/25건은 이미 172일차 PR #83(`f09ff15`)에서 교체 완료되어 있었고, 이번에는 남아 있던 복제·데모 테스트 4파일을 정비했다.
  - `ui/detail/DecorationKindHistoryBehaviorTest`: 15→**3건**(-12, 가짜 ViewModel 복제 이력 모델 제거, 순수 계약 3건 유지; 실제 ViewModel 경로는 `DecorationUndoRedoViewModelTest`로 대체).
  - `ui/detail/ConfirmedStickerAssetProtectionTest`: 11→**5건**(-6, 로컬 스티커 이력 시뮬레이션 제거, 파일 참조 규칙 5건 유지; 실제 경로는 `ConfirmedStickerAssetViewModelTest`로 대체).
  - `ui/detail/DraftDeletionGateTest`: 28→**24건**(-4, 구 스코프 복제 데모 4건 제거, 게이트·계약 24건 유지; 실제 삭제 경합은 `DetailViewModelDeletionRaceTest`로 대체).
  - `utils/ConfirmedEditTransactionTest`: 16→**14건**(-2, 미호출 로컬 트랜잭션 시뮬레이션 2건 제거, 실제 트랜잭션·롤백 14건 유지).
- **구조 테스트 경계 동기화 5파일(건수·보호 의도 유지):**
  - `StructureTestSource.kt`(`EDITOR_SCREEN_PARTS`에 신규 6파일 추가), `PostcardFlipFoldTest.kt`, `LabelStickerLayerOrderStructureTest.kt`, `HandDrawnPatternPreviewWiringStructureTest.kt`, `StickerStashWiringStructureTest.kt`.
- **보호 밖(자동 검증 한계):** 두 손가락 핀치·회전·햅틱·모서리 접힘 애니메이션·들림 손맛(173일차 실기기 `SM-S936N` 사용자 감각 QA 9/9 통과로 별도 확인), 실기기 instrumentation 21건/8파일(미실행), TalkBack, 큰 글꼴 실기기, `PostcardFlipCanvasFrame` 2줄 보정 뒤 전체 `lintDebug` 재실행.

## 172일차 추가 — 사진 조정 저장 경합 수정과 회귀 시험 (2026-12-25, 제코 · 업무지시서 006~007)

- 최종 JVM XML **1813/1813**, **210 suites**, 실패·오류·skip 0(직전 1805/210 대비 +8). `src/test` 1573건/177파일(도우미 포함 178파일) 무변경, `src/testDebug` 232→240건, 32파일(도우미 포함 34파일) 유지. instrumentation 21건/8파일 무변경·미실행. Room 20·초안 v5 유지.
- `PhotoAdjustmentViewModelTest` 18→26건(+8건, Robolectric 실제 `DetailViewModel`·`PostcardRepository`, DAO만 메모리 Fake):
  - 정상 미리보기 후 단일 저장 대조군, 첫 저장 IO 진행 중 두 번째 미리보기 유지, 첫 저장 IO 완료 후 메인 복귀 직전 두 번째 미리보기 유지, 경합 후 두 번째 저장 확정 시 화면·DB 수렴, 첫 저장 완료 뒤 순차 조작 대조군, 미리보기 직후 즉시 저장(`detectTransformGestures` 경로) 취소 반례, 서로 다른 사진 조정 항목 동시 변경(9쌍), 다른 엽서 전환 뒤 이전 엽서 저장 완료가 새 엽서 화면 상태를 덮지 않는지 확인.
  - 수정 전 코드에서 정상 기대값 3건(IO 중 미리보기·메인 복귀 직전 미리보기·다른 엽서 전환 뒤 첫 저장 완료)이 실패함을 먼저 확인했고, `DetailViewModel.savePhotoAdjustment`의 사후 화면 되쓰기 제거 후 26건 전체를 캐시 생략 없이 10회 연속 반복(시나리오당 9종 × 10회 = 90회)해 실패 0을 확인했다.
  - 신규 8건은 가상 시계를 앞당기지 않는 대기(`settleWithoutClockSkew`)를 사용해 CPU 부하로 인한 2초 상한 조기 만료를 막았다.
- 보호 밖: 실기기의 두 손가락 핀치 확대, 사용자의 직접적인 손끝 조작감, 실제 Room·디스크 I/O 오류, `savePhotoAdjustment`의 락 대기 중 다른 엽서 전환·실패 롤백 기준값(후속 업무지시서 008 조사 대상).

## 172일차 추가 — 복제 테스트를 실제 ViewModel 시험으로 교체 (2026-12-25)

- 최종 JVM XML **1805/1805**, **210 suites**, 실패·오류·skip 0(직전 1812/213). src/test 1602→1573건, 182→177파일, src/testDebug 210→232건, 30→32파일. instrumentation 21건/8파일 유지·미실행(컴파일만). Room 20 유지. 제품 코드 변경 없음.
- **지운 29건은 제품 코드를 부르지 않았다.** 가짜 ViewModel이나 가짜 저장소에 규칙을 옮겨 적어 검사해서, 제품이 고장 나도 통과한다. 이번에 제품 코드를 10곳 고장 냈을 때 아래 다섯 파일의 28건이 모두 통과하는 것을 확인했다.

| 지운 시험 | 건수 | 지금 지키는 시험 |
|---|---|---|
| `StyleSaveRaceTest` | 3 | `PhotoAdjustmentViewModelTest`, `PendingSaveViewModelTest` |
| `BackgroundColorSaveRaceTest` | 11 | `BackgroundEditViewModelTest`(+3). 배경 이미지 교체 뒤 파일 정리 2건은 앱에 없는 기능이라 대체하지 않았다 |
| `DetailScreenExitSaveGuaranteeTest` | 8 | `PendingSaveViewModelTest`, `DetailScreenExitSaveTest` |
| `DetailScreenExitSaveLossTest` | 3 | `PendingSaveViewModelTest.queuedSave_…`, `closingWithoutTheWait_…`. Job을 보관하지 않던 옛 저장 1건은 지금 없는 구조다 |
| `StickerBackgroundRemovalCancellationTest` | 3 | `StickerCutoutViewModelTest`(172일차) |
| `ExitSaveTimeoutTest.oldShape_…` | 1 | `PendingSaveViewModelTest.slowDraftSave_…`. 나머지 3건은 실제 함수를 불러 남겼다 |

- 신규 `PendingSaveViewModelTest` 16건(Robolectric 실제 `DetailViewModel`, DAO만 Fake): 레이아웃·수식언·뒷면 편지·추신의 연속 편집, 늦게 돌아온 저장, 실패와 재시도, 나가기 전 대기, 상한 시간, 초안과 완료 저장.
- 신규 `DetailScreenExitSaveTest` 3건: 실제 화면의 뒤로가기 두 길과 백그라운드 전환.
- 고장 감지: 저장 대기 목록 누락 2곳, 나가기 순서, 초안을 상한 시간 안에서 저장, 이탈 시 초안 생략, 백그라운드 초안 생략, 배경 이미지 경로 지움, 배경 취소·세대 확인 제거, 뒷면 편지 편집 번호 무시를 모두 잡았다.
- `knownBehavior_…` 2건 추가(현재 동작의 기록): 수식언 저장이 연달아 실패하면 저장된 적 없는 값이 화면에 남는다. 레이아웃 저장이 겹치면 새로 고른 레이아웃이 옛 값으로 밀려난다.
- 보호 밖: 실제 Room·디스크 오류, 프로세스 강제 종료, 화면 회전, 손끝 조작감.

## 172일차 추가 — DetailViewModel 책임 분리 1~3차 (2026-12-25)

- 최종 JVM XML **1772/1772**, **206 suites**, 실패·오류·skip 0(직전 1731/203). src/test 1595→1598건, src/testDebug 136→174건, 21→24파일. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 3파일은 모두 Robolectric에서 실제 `DetailViewModel`을 돌린다(DAO만 Fake, 파일은 임시 폴더).
  - `PhotoAdjustmentViewModelTest`: 사진 조정 9종 각각의 Room 저장 요청과 값, 범위, 같은 값, 연속 입력과 취소, 저장 순간의 최신 값, 실패 복원과 재시도, 실행 취소·다시 실행과 한도, 다른 기록과의 독립, 나가기 전 대기.
  - `ConfirmedDecorationPersistenceTest`: 장식 6종 저장 → 다시 열기, 손상된 줄, 어느 종류의 준비가 실패해도 기존 확정 파일과 누끼 보존, 누끼 승격·복원·원본 없음, 초안 승격과 캐시 정리, 원래대로.
  - `StickerCutoutViewModelTest`: ML Kit 분리기만 가짜. 진행·성공·실패·재시도, 화면을 나갈 때의 취소와 분리기 닫기, 결과 PNG와 윤곽, 스티커 복제의 누끼 사본.
- `knownBehavior_…` 2건은 옳은 동작이 아니라 **현재 동작의 기록**이다(저장 실패 뒤 화면 값, 파일에서 읽은 누끼 윤곽). 결함을 고칠 때 기대값을 바꾼다.
- 수정(보호 의도 유지): `DecorationEditHistoryWiring`(사진 조정도 공용 기록을 쓰도록 바뀐 규칙 +1), `PendingStyleSaveCoverage`(저장 Job 표도 통째로 기다리는지 +1), `ConfirmSaveTransaction`(파일 담당이 교체·삭제·화면 상태를 모르는지 +1), `StickerStorageLifecycle`·`DraftDeletionGate`·`StickerStashWiring`(새 위치).
- 보호 밖: 실제 ML Kit이 피사체를 떼는 결과, 사진 읽기 실패(Robolectric이 사진 읽기를 가짜로 바꾼다), 실제 폰의 조작감.


## 171일차 추가 — DetailScreen 2차 책임 분리 (2026-12-24)

- 최종 JVM XML **1731/1731**, **203 suites**, 실패·오류·skip 0(직전 대비 +8). src/test 1595건/181파일 유지, src/testDebug 128→136건, 20→21파일(공통 틀 `DetailScreenIntegrationHarness`는 시험이 없는 도우미). instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `ui/detail/DetailScreenWorkspaceIntegrationTest` 8건(Robolectric 실제 `DetailScreen`·ViewModel, DAO만 Fake): 텍스트·라벨·사진 스티커의 통에 담기 → 꺼내기 → 조준 → 붙이기 → 실행 취소·다시 실행, 도장 선택·위치 되돌리기·편집·삭제·개수 한도, 낙서·테이프 작업대가 자기 탭에서만 뜨는지, 사진·배경 탭의 변경과 실행 취소, 한 번만 알리는 결과가 상태를 비우는지, 봉인 엽서에 편집 화면이 뜨지 않는지. 장면 기록은 1차와 같은 곳에 남고 기준 그림과 자동 대조하지는 않는다.
- 수정(건수·보호 의도 동일): `DetailScreen.kt`를 읽던 구조 시험들이 `readEditorScreenSource()`로 나뉜 파일까지 함께 읽는다. 부정 검사와 호출 횟수 검사가 코드 이동으로 헐거워지지 않게 하려는 것이다. `DoodleStationeryWiring`·`EditorBottomTabBar`·`EditorSubcategoryNavBar`·`StickerStashWiring`·`BackgroundColorPickerEnabled` 구조 시험은 새 연결값도 함께 확인한다.
- 보호 밖: 실제 폰의 손끝 조작감·진동·애니메이션 매끄러움, 큰 글꼴, TalkBack.

## 172일차 추가 — 첫 터치·글자 저장·실제 ViewModel 시험 (2026-12-25, `fix/day172-independent-maintenance`)

- 최종 JVM XML **1771/1771**, **210 suites**, 실패·오류·skip 0(기준 main 1731/203). src/test 1595→1599건, 181→182파일. src/testDebug 136→172건, 21→27파일(공통 틀 `ScreenViewModelHarness`는 시험이 없는 도우미라 따로 센다). instrumentation 21건/8파일 무변경·미실행(컴파일만).
- 신규 `FirstTouchIntegrationTest` 8건·`FirstTouchLayerTest` 7건: 실제 화면에 터치를 보내 엽서 사진·붙은 장식 4종·조준층 5종·연못 엽서·놀이 무대 카드의 **첫** 누르기와 끌기, 이어진 터치, 취소 뒤 터치, 뒤쪽 사진이 함께 움직이지 않는지, 끌기 하나가 실행 취소 하나인지 본다. 수정 전 코드에서 11곳 모두 실패하는 것을 확인했다.
- 신규 `StickerTextSeparatorTest` 4건·`StickerTextSaveViewModelTest` 2건: 탭·`\r`가 섞인 글자·라벨의 완료 저장·임시 저장 뒤 다시 열기, 보통 문구의 저장 내용이 바이트까지 예전과 같은지, 옛 파일 읽기.
- 신규 `GalleryViewModelTest` 6건·`CameraViewModelTest` 9건·`FutureMailboxViewModelTest` 4건: 실제 ViewModel에 DB 대역만 끼운다. 목록 갱신·책갈피·여러 장 삭제의 부분 실패, 자르기·저장·취소·실패와 임시 파일 정리, 도착 묶음 개봉·거절·연타. 제품 코드를 일부러 고장 낸 변이에서 실패하는 것을 확인했다.
- 보호 밖: 실제 카메라 장치와 셔터, Room 자체, 갤러리 검색·정렬 화면(순수 함수는 기존 시험), 손끝 느낌과 진동.

## 171일차 추가 — DetailScreen 1차 책임 분리 (2026-12-24)

- 최종 JVM XML **1723/1723**, **202 suites**, 실패·오류·skip 0(직전 대비 +6). src/test 1595건/181파일 유지, src/testDebug 122→128건, 19→20파일. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `ui/detail/DetailScreenChromeIntegrationTest` 6건(Robolectric 실제 `DetailScreen`·ViewModel, DAO만 Fake): 일곱 탭과 앞뒤 뒤집기, 저장 진행 표시, 더보기 메뉴, 미래 우체통 창의 취소·확인, 삭제 확인, 저장 결과 창이 자기 상태만 되돌리는지, 보관 무늬 빼기 확인, 공유 창과 파일 없음 처리. 장면별 그림과 접근성 정보는 `app/build/reports/detail-chrome/`에 남아 전후 비교에 쓴다. 기준 그림과 자동으로 대조하지는 않는다.
- 수정(건수·보호 의도 동일): `EditorTopBarIconsTest`·`PostcardFlipFoldTest`·`PostcardFrontExportRoutingStructureTest`·`RectangularDialogDay148StructureTest`·`SaveErrorDialogStructureTest`·`SaveResultDialogColorStructureTest`·`SharePreviewBottomSheetStructureTest`. 옮긴 UI는 새 파일에서, 상태와 실행 연결은 `DetailScreen` 호출부에서 본다.
- 보호 밖: 실제 폰의 조작감, 다른 앱으로 실제 보내기, 미래 우체통 실제 저장, 큰 글꼴, TalkBack.

## 171일차 추가 — 퇴역 코드 전용 테스트 정리 (2026-12-24)

- 최종 JVM XML **1717/1717**, **201 suites**, 실패·오류·skip 0(직전 대비 -25). src/test 1617→1595건, 183→181파일. src/testDebug 125→122건, 19파일 유지. instrumentation 21건/8파일 유지·미실행(컴파일만). Room 20 유지.
- 지운 25건은 모두 앱이 더는 부르지 않는 코드만 검사했다.
  - `PostcardCustomColorPickerTest` 7건, `PostcardCustomColorPickerEnabledStructureTest` 3건: 160일차에 색 견본집으로 바뀐 HSV 색 선택기. 두 파일을 지웠다.
  - `BackgroundEditingTest` 6건: 배경 색 바의 위치·보간·자석·이웃 색 계산. 기존 12색 값과 순서, 되돌리기 기록 검사는 남겼고 12색을 테스트 안에 직접 적어 옛 목록 없이도 지킨다.
  - `DoodleInkGradientBarTest` 3건: 낙서 잉크 바의 위치와 색 계산. 잉크톤 값·순서와 견본집 연결 검사는 남겼다.
  - `PhotoStickerPlaceSessionTest` 3건: 166일차에 손으로 쓸어 붙이기로 바뀐 사진 스티커 전용 핀셋이 집는 자리.
  - `BackgroundEditViewModelTest` 3건: 옛 색 창을 여닫는 동안의 기록 묶기. 저장 실패 복원, 되돌리기·다시하기 실패, 빠른 연속 저장 검사는 남아 있다.
- 고친 테스트(보호 의도 동일): `BackgroundColorSaveJobStructureTest`는 실제 저장 경로 `launchBackgroundSave`를 직접 본다. `MaskingTapeCreationGrammarStructureTest`·`DialogPreviewFlatContainerStructureTest`·`RectangularDialogDay148StructureTest`·`BackgroundPatternFlatBoxRemovalStructureTest`는 지운 함수를 기준점이나 대상에서 뺐다. instrumentation `PostcardBackgroundColorSaveRaceTest`는 현재 경로 `commitBackgroundColor`를 부른다(컴파일만).
- 보호 밖: 없어진 화면 말고는 달라진 보호 범위가 없다. 실제 화면은 사용자 실기기 QA로 확인했다.

## 171일차 추가 — UI 디자인 일관성 정비 (2026-12-24)

- 최종 JVM XML **1742/1742**, **203 suites**, 실패·오류·skip 0(직전 대비 +3). src/test 1614→1617건, 182→183파일. src/testDebug 125건 유지. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `ui/detail/UiConsistencyDay171StructureTest` 3건(소스 구조): 모든 `AlertDialog`·`ModalBottomSheet`·날짜 창이 종이색 바탕을 지정하는지, 글자형 `취소`가 `InkSecondary`인지(갤러리 여러 장 삭제 창의 테두리 버튼은 제외), 옛 이름(패턴·커스텀·고치기·수정·보관함에서 지우기)이 화면 문구에 돌아오지 않는지.
- 수정(건수 동일): `TextLabelStickerPropertyEditStructureTest`(새 라벨은 `추가`, 붙인 라벨 편집만 `저장`, 동작 이름 `편집`), `LetterWriteComposeTest`·`TapeDetailIntegrationTest`(바뀐 문구).
- 보호 밖: 제목 크기와 금색·빨강 버튼, 스티커 동작 줄의 자리와 `삭제`가 가려지지 않는 것, 휴지통 모양(171일차 사용자 실기기 QA 통과), 빈 갤러리(PC 렌더만 확인), 실기기 큰 글꼴, TalkBack.

## 171일차 추가 — 사진 탭 사진첩 (2026-12-24)

- 최종 JVM XML **1739/1739**, **202 suites**, 실패·오류·skip 0(직전 대비 +7). src/test 1614건/182파일 유지, src/testDebug 118→125건. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `ui/detail/PhotoAlbumPanelComposeTest` 7건(Robolectric 실제 그리기): 384×750·360×640dp에서 도구가 엽서 아래 자리에 들어가고 누르는 칸이 44dp 이상, 색인 선택과 비활성, 글자 1.3·2배에서 이름이 칸 안에 있음(2배는 말줄임), 견본이 엽서 값을 따르고 블러는 무시, 끄는 동안 견본 유지, 종이의 결정성과 이음매, 쪽 윤곽. 검토용 그림은 `app/build/reports/photo-album-day171/`.
- 수정(건수 동일): `EditorSubcategoryNavBarStructureTest`·`DoodleStationeryWiringStructureTest`(사진 탭이 공용 선택줄 대신 사진첩을 씀), `DecorationDieLineRenderTest`(라벨의 최종 재질을 기다린 뒤 비교, 기준 유지).
- 보호 밖: 실제 폰의 질감과 손맛, 엽서 끌기·확대와의 실제 연결, 첫 진입 시간, TalkBack.

## 171일차 — 스티커 작업대 그림 교체와 자동 선택 수정 (2026-12-24)

- 최종 JVM XML **1732/1732**, **201 suites**, 실패·오류·skip 0(170일차 대비 +4). src/test 1614건/182파일 무변경, src/testDebug 114→118건. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `ui/detail/StickerWorkspaceDeskTest` 3건(Robolectric 실제 화면): 384×780·360×640dp에서 작업대의 3분의 1마다 가운데와 가장자리를 눌러 제 도구가 시작되는지, 꺼진 상태에서는 아무것도 시작되지 않는지, 도구 그림 3장의 가장자리가 비어 그림자가 잘리지 않는지. 단위 테스트에 앱 리소스가 실리지 않아 그림 파일을 직접 읽는다.
- `ui/detail/TapeDetailIntegrationTest` +1건(실제 `DetailScreen`): 스티커 탭 안에서는 선택이 유지되고, 탭을 떠나거나 다른 탭에서 선택이 들어오면 풀리며, 스티커는 남는지. 텍스트 스티커로만 확인하고 초안 파일에서 되살리는 전체 경로는 거치지 않는다.
- 보호 밖: 색과 재질의 느낌, 코르크와의 조화, 실제 폰 터치, 통 탐색과 탭 넘김의 충돌(실기기에서 문제없음 확인), 큰 글꼴, TalkBack.

## 170일차 — 편집 화면 아이콘 7종과 직각 모서리 (2026-12-23)

- 최종 JVM XML **1728/1728**, **200 suites**, 실패·오류·skip 0(169일차 대비 +6). src/test 1614건/182파일 + src/testDebug 114건. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `ui/detail/EditorTopBarIconsTest` 4건(Robolectric 실제 그리기 + 구조): 상단 4종과 메뉴 3종의 2dp 선과 채움 없음, 승인 목업의 가로·세로·면적·중심, 상단바 버튼 6개의 순서·접근성 설명·색, 메뉴 3개의 순서·문구·색.
- `ui/detail/RectangularDialogDay148StructureTest` 2→4건(구조): 갤러리 검색창·엽서 카드, 카메라 화면, 사진 가져오기·공유 시트, 조각 고르기·빼기 창, 놀이 안내, 미래 우체통 날짜 창의 직각과, 엽서에 붙는 기본 사진 스티커의 16dp 둥근 모서리 유지.
- 보호 밖: 실제 폰에서의 균형과 의미 인식, 실제 터치, 큰 글꼴, TalkBack.

## 169일차 — 통합 스티커 작업 공간·보관·Undo/Redo 실제 앱 구현 (2026-12-22)

- 최종 JVM XML **1722/1722**, **199 suites**, 실패·오류·skip 0. `:app:testDebugUnitTest :app:assembleDebug --offline` 성공. 167일차 대비 5건 증가. Room 20·편집 초안 v5 유지. instrumentation 21건/8파일 무변경·미실행.
- 신규 `utils/TextLabelStickerStashStorageTest` 3건(임시 디렉터리 실제 파일): 텍스트·라벨 외형 보존 및 새 ID·위치/회전 초기화, 기존 사진 통 파일 무변경, 중복·정원·유효하지 않은 문자·손상/미지원 버전 덮어쓰기 방지, 통 조각 제거.
- `ui/detail/PhotoStickerLandingPersistenceTest` 1→2건(Robolectric 실제 ViewModel, DAO만 Fake): 서로 다른 스티커 종류의 시간순 Undo/Redo, 완료 순서가 겹치는 편집의 독립 복원, 새 편집 시 redo 제거, 저장 성공 후 기록 초기화, 저장 후 재진입과 독립 보관함 재읽기.
- `DecorationEditHistoryWiringStructureTest` 1건 추가 및 기존 연결 검사 갱신: 사진·텍스트·라벨 공통 진입과 종류별 상태 복원, 별도 텍스트·라벨 이력 제거를 고정한다. `ConfirmSaveHistoryClearStructureTest`, `StickerStashWiringStructureTest`, `EditorSubcategoryNavBarStructureTest`, `DoodleStationeryWiringStructureTest`는 통합 구조에 맞게 기존 검증을 갱신했다. 사진 파일 참조 보호 검사 및 기존 독립 도장·테이프·낙서 기록은 유지.
- 보호 밖: 실제 앱 UI의 가림·선택·도구 터치, 칸 넓히기·개별 가로 탐색과 pager 충돌, 작은 화면 스크롤, 양철통 긴 누르기와 확인 대화상자, 사진 조준·떼기·쓸어 붙이기 손맛, SAF·TalkBack·큰 글꼴. 실사용 기기 업데이트 설치 성공 및 파일 242개 해시 일치 확인, 사용자 제품 확정 승인(개별 QA 결과 미보고). 새 자원 메모리 실측 미실행.

## 167일차 — 점선 칼선 선택 표시와 사진 스티커 부착 위치 (2026-12-20)

- 최종 JVM XML **1717/1717**, **198 suites**, 실패·오류·skip 0(166일차 대비 +9). src/test 1604건/180파일 + src/testDebug 113건/17파일. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `ui/detail/DieLineContourTest` 5건(순수 계산): 원 둘레의 간격, 구멍과 부스러기 제외, 떨어진 글자 묶기, 빈 모양.
- 신규 `ui/detail/DecorationDieLineRenderTest` 2건(Robolectric 실제 그리기): 기본 사진·누끼·종이 오림·텍스트·라벨·테이프·도장 전 종류에서 선이 나오고, 객체 위 화소를 바꾸지 않고, 떨어져 감싼다. 텍스트·종이·테이프·도장의 패인 곳은 일부러 메우므로 네모꼴과 누끼만 중앙값 5dp를 본다. 누끼 파일 읽기는 보호하지 않는다. 검토용 그림은 `app/build/reports/die-line-day167/`.
- 신규 `ui/detail/PhotoStickerLandingRenderTest` 1건(실제 그리기): 사진·누끼 × 가운데·모서리·축소·확대·엽서보다 크게·회전·뒤집기와 오림 전 종류에서 십자 = 조준 그림 = 쓸어 붙인 그림 = 붙은 그림, 뒤로 갔다 와도 같은 조준, 다시 열 때의 경계 맞춤도 자리 유지. 붙은 화면은 `DetailScreen`의 배치를 테스트에 옮긴 것이다. 돌린 오림 종이의 조준 그림은 소프트웨어 캔버스 한계로 비교하지 않는다.
- 신규 `ui/detail/PhotoStickerLandingPersistenceTest` 1건(실제 ViewModel, DAO만 Fake): 조준한 중심이 실행 취소·다시 실행과 저장 후 재진입을 거쳐도 그대로.
- 보호 밖(167일차 사용자 실기기 QA 통과): 편집 화면에서의 실제 선택·손가락 조작, 돌린 오림 종이의 조준 모습, 실제 뒤로가기 버튼, 저장 이미지에 선이 없는 것의 실기기 결과. 실제 프레임은 재지 않았다.

## 166일차 — 사진 스티커 떼기·쓸어 붙이기 정식 적용 (2026-12-19)

- 최종 JVM XML **1708/1708**, **194 suites**, 실패·오류·skip 0(165일차 대비 +26). src/test 1599건/179파일 + src/testDebug 109건/14파일. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `ui/lab/StickerAttachModelTest` 15건(순수 계산): 접촉선이 앞으로만 가고 손을 놓거나 취소해도 유지, 이어 붙이기, 다른 손가락·범위 밖 무시, 끝까지 쓸면 완료 한 번, 프레임 간격과 무관, 떠 있는 동안과 닿은 뒤의 그림자 변화.
- 신규 `ui/lab/StickerAttachLabScreenTest` 4건(Robolectric 실제 그리기): 실험 화면의 쓸기·취소·일시정지·초기화와 검토용 장면.
- 신규 `ui/detail/StickerPaperArtTest` 4건(Robolectric 실제 그리기, 정식 사진 스티커): 누끼·기본·회전·폴라로이드·찢은 종이가 다 붙으면 붙은 스티커의 평평한 그림과 같음(평균 차 1 미만), 이미 붙은 쪽 화소는 마지막 자리 그대로, 떼고 난 자리는 이형지 색, 작은 누끼도 끝에서 끝까지 떼고 붙음. 검토용 그림은 `app/build/reports/sticker-paper-day166/`.
- `PhotoStickerPlaceSessionTest` 20→23건: 방금 만든 누끼만 한 번 떼기를 기다림, 원본 복원·스티커 통 누끼는 떼기 없음, 쓸어 붙이다 뒤로가면 같은 조준으로 돌아가고 스티커는 하나만 생김.
- 수정(건수 동일): `StickerPeelModelTest`·`StickerPeelLabScreenTest`(계산 위치가 본체로 옮겨져 import만), `StickerStashWiringStructureTest`(통에서 꺼낸 모양 적용 자리를 새 붙이기 층에서 확인).
- 보호 밖(손맛·배치는 166일차 사용자 실기기 QA 통과): 정식 편집 화면에서의 실제 손가락 입력 연결, 맨 윗줄로 옮긴 `복제·통에 넣기·삭제`의 실제 배치, 실제 프레임, TalkBack 낭독, 큰 글꼴, 동작 줄이기.

## 165일차 — 디버그 전용 스티커 박리 실험 (2026-12-18, 미커밋)

- 최종 JVM XML **1682/1682**, **191 suites**, 실패·오류·skip 0(164일차 대비 +22). src/test 1596건/179파일 무변경 + src/testDebug 86건/11파일. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `ui/lab/StickerPeelModelTest` 18건(순수 계산): 승인 목업 `motion.js`를 Chrome에서 실행해 뽑은 기준 자료(`src/testDebug/resources/sticker_peel_day165/`)와 박리선·기울기·놓이는 자리, 반쯤 뗀·다 뗀 들린 종이 화소(불투명 화소 색 차 2 이하), 그림자의 양·자리 대조. 붉은 끝만 잡힘, 왕복·정지·기울기 한계, 중간에 놓기·취소·다른 손가락·반복 초기화, 완전 박리 한 번, 프레임 간격과 무관한 안정화, 이전 프레임 잔상 없음.
- 신규 `ui/lab/StickerPeelLabScreenTest` 4건(Robolectric 실제 그리기): 진행률 40단계 × 기울기 3에서 붙어 있는 안쪽 화소가 박리 전과 완전히 같음, 이형지 조각 이음매 없음, 실제 MotionEvent로 떼기·되밀기·취소·일시정지·화면 밖 완료·재터치·연속 초기화·확대, 목업 비교용 장면 저장(`app/build/reports/sticker-peel-day165/`, 이 건은 단언 없이 산출물만 만든다).
- 보호 밖(손맛·폰 화면의 재질은 165일차 사용자 실기기 QA 통과): 손맛, 실제 프레임, 폰 GPU 그리기 결과, 실제 시스템 제스처, TalkBack, 큰 글꼴.

## 164일차 — 큰 소인 4종 전용 몸체와 공용 인주통 (2026-12-16)

- 최종 JVM XML **1660/1660**, **189 suites**, 실패·오류·skip 0(163일차 대비 +4). src/test 1596건/179파일 + src/testDebug 64건/9파일. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- `ui/detail/inkpad/MiniStampBenchLayoutTest` 5→6건(8종 새 배치로 교체): 폭 252·280·316·480dp에서 옮기는 동안까지 옆·아래 잘림 없음, 누르는 칸 8개 비겹침·48dp 이상·라벨 문양이 자기 칸 안, 잉크색 자리가 양옆 칸과 안 겹침, 먼저 들어 올린 뒤 이동, 실제 윤곽(원·팔각·네모)으로 옆 도장·인주통 비관통, 바닥이 넓힌 인주 안에 들어옴과 앞 가장자리 가림선, 그림자 방향. 큰 소인은 집는 순간 작업대 크기 → 엽서에서 약 1.35배이고 미니 도장은 끄는 동안 크기 그대로.
- `SealStampSessionTest` 13→15건: 큰 소인 문양은 누르는 동안만 가려지고 떼면(또는 장면이 끝나면) 반드시 보임, 미니 문양은 가리지 않음, 도장 데이터는 접촉 순간에 생김, 다가간 정도가 튀지 않게 0→1.
- 신규 `SealStampContactTimingTest` 1건(testDebug, 실제 날인 장면): 8종 × 끌어 놓기·버튼에서 접촉·떼기·끝이 한 번씩, 접촉 시각(큰 소인 끌어 놓기 약 180ms, 버튼 약 315ms, 미니 끌어 놓기는 163일차 확정 박자 그대로 약 495ms). 가상 시계 기준이라 실제 폰의 진동 모터 지연은 보호하지 않는다.
- `SealPanelIntegrationTest` 4건·`TapeDetailIntegrationTest` 4건(건수 동일): 큰 소인도 몸체로 고르고 인주를 묻힌 뒤 조준, 큰 소인을 실제 MotionEvent로 끌어 하나만 찍힘, 새 이미지 크기와 치수표 일치, 8종과 잉크색이 384×750dp에 스크롤 없이 보임. 검토용 그림은 `build/reports/stamp-bench-day164/`.
- 수정(건수 동일): `DialogPreviewFlatContainerStructureTest`(고르는 줄이 없어져 흰 잉크 대비 배경은 찍은 도장 목록에서만 확인).
- 보호 밖(손맛·연출은 164일차 사용자 실기기 QA 통과, TalkBack·큰 글꼴은 미확인): 손맛·진동 감각, 실제 프레임, 커지는 느낌과 문양이 드러나는 느낌, TalkBack 실제 낭독, 큰 글꼴.

## 162~163일차 — 미니 도장 인주 작업대와 도장 탭 연결 (2026-12-15)

- 최종 JVM XML **1656/1656**, **188 suites**, 실패·오류·skip 0(160일차 대비 +46). src/test 1593건/179파일 + src/testDebug 63건/8파일. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `ui/detail/inkpad/MiniStampInkBenchStateTest` 14건: 인주를 다 묻힌 뒤에만 집을 수 있음, 고르기 → 이동 → 압착 1회 → 준비 → 복귀 상태 흐름, 이동 중 다른 도장을 고르면 누르지 않고 그 자리에서 되돌아감, 16ms 간격의 모든 전환·닫기 시점에서 햅틱 누락·중복·지연 없음.
- 신규 `ui/detail/inkpad/MiniStampBenchLayoutTest` 5건: 폭 232·280·312·480dp에서 옮기는 동안까지 옆·아래 잘림 없음(위로는 그리기 여유 32dp 안)·가운데 정렬, 누르는 칸 비겹침·48dp 이상, 먼저 들어 올린 뒤 이동·옆 도장 비관통·압착 시작 자리와 연속, 그림자 방향과 받는 면 계산, 찍는 장면 도장 크기 = 작업대 크기(문양이 더 넓을 때만 커짐).
- 신규 `ui/detail/SealPanelIntegrationTest` 4건(testDebug, 실제 `SealPickerPanel`): 팝업 없이 미니 4종은 몸체로·큰 소인 4종은 선택 줄에서 고름, 고르면 조준·다시 누르면 내려놓기·바꿔 들기·한 번 찍으면 내려놓기, 편집 초안의 취소·뒤로가기·저장과 잉크 ARGB 그대로 전달, 폭 320·384dp 실제 MotionEvent 선택, 찍는 장면에서 눌린 동안 네 문양이 도장 몸체에 가려짐(배율 0.55·1.5, 회전 0°). 검토용 그림은 `build/reports/inkpad-bench-day163/`.
- `TapeDetailIntegrationTest` 3→4건(실제 DetailScreen): 384×750dp에서 큰 소인·잉크색까지 스크롤 없이 보임, 실제 MotionEvent로 인주 묻힌 도장을 끌어 엽서 밖에서 놓으면 무변경·안에서 놓으면 하나만 찍힘, 큰 소인은 `도장 찍기`로 찍힘, 종류·색은 고른 그대로.
- `SealStampSessionTest` 10→13건: 끌어 놓은 자리에 한 번만 찍힘과 크기·각도 유지, 엽서 밖·취소·내려놓기는 찍지 않음, 든 채로 잉크색만 바꾸기.
- 수정(건수 동일): `DialogPreviewFlatContainerStructureTest`(흰 잉크 대비 배경을 선택 줄·찍은 도장 목록에서 확인), `RectangularDialogDay148StructureTest`(도장 팝업이 다시 생기지 않음).
- 디버그 실험실 `ui/lab/StampFeelModelTest` 18건·`StampFeelLabScreenTest` 1건(testDebug): 확정 H4 시간표·햅틱 계획·인주 화소 합성 계산과 실험 화면 표시. 실험실도 함께 커밋한다(사용자 결정).
- 보호 밖(실기기 QA 필요): 실제 프레임 부드러움·진동 감각, 그림자 인상, 큰 글꼴에서의 창 높이, TalkBack 실제 낭독.

## 160일차 — 공통 색 견본집(팬덱) 본구현 (2026-12-12, 미커밋)

- 최종 JVM XML **1610/1610**, **183 suites**, 실패·오류·skip 0(159일차 대비 +29). src/test 1571건/177파일 + src/testDebug 39건/5파일. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `ui/fandeck/FanDeckPaletteTest` 6건: 확정 목업에서 뽑은 기준 파일(`src/test/resources/fandeck_palette_day160.tsv`)과 35장·200색의 장 이름·순서·HEX·색 이름을 한 칸씩 대조, 장당 7칸 이하·HEX 중복 없음·불투명, 보라 27·자주·분홍 32 분포, 기존 도장 6색·글씨 테두리 6색 포함, 장 순서(공통 → 나만의 견본지 → 표지)와 나만의 견본지가 공통 견본을 바꾸지 않음, 펼칠 때 지금 색이 있는 장 찾기.
- 신규 `FanDeckColorMathTest` 6건: HEX 해석(형식 오류는 null = 적용 막힘), 200색 HEX 왕복 정확, OKLCH 조절기 왕복 오차 2/255 이내·색역 안, 회색 입력 시 계열 유지, ΔE.
- 신규 `MySwatchBookTest` 4건: 정확한 값 담기(견본 밖 색 포함)·중복 없음·담은 순서, 21색·3장×7칸 한도, 빈 담기 칸 규칙, 고른 색만 빼기·공통 견본 불변.
- 신규 `FanDeckPhysicsTest` 13건: 확정 수치(75°·28ms·0.72·0.75배), 아래 장부터 펼침·겹친 순서 유지, 지금 색 장 가운데, 위 장부터 접힘·다 포개진 뒤 줄어듦, 접히는 중 다시 펼침·반복 누름, 동작 줄이기(즉시·관성 없음), 양방향 굴림·끝 저항, 관성 감쇠·범위 복귀, ±180° 경계 무도약, 맨 위 장만 누름 판정(가려진 칸 미선택)·빈 곳 판정, 표지 칸(지금·처음·직접 고르기), 나만의 견본지 담기 칸·빼기 모드, 장 수 변경 유지.
- `TapeDetailIntegrationTest`(실제 DetailScreen·실제 견본집 창, 건수 동일): 색 바 조작 → 견본집 열기·닫기만으로는 무변화, 견본 연속 선택(열린 채)·정확한 HEX, 표지 `처음 색` 복귀, 자유색 잘못된 HEX 적용 막힘·조절 중 미리보기·취소 원래 값·열기만으로 무변화·적용은 입력 HEX 그대로, 저장값 바탕 #2E2638·무늬 #3A7BC8 근사 없음, 완성 창 3회 왕복·확정 전 저장 0회는 유지. 이 테스트가 견본지 글자 측정의 실제 크래시를 잡아 고쳤다.
- 수정(건수 동일, 같은 보호 의도를 새 구조로): `BackgroundColorPickerEnabledStructureTest`(배경 견본집도 저장 상태를 뺀 전용 활성값), `BackgroundPatternFlatBoxRemovalStructureTest`(패널 안 색 선택기·HSV 창 없음 → 견본집), `DoodleInkGradientBarTest` 패널 1건(잉크 바 → 견본집, 연필 잠김·기존 확정 경로), `MaskingTapeCreationGrammarStructureTest`(두 색 줄 = 견본집 2개), `RectangularDialogDay148StructureTest`(테이프 색 줄·배경 HSV 창 슬라이스 → 견본집 파일 둥근 모서리 없음).
- 보호 밖(실기기 QA 필요): 실제 손가락 굴림의 묵직함·관성·튕김·장 사이 지연, 햅틱, 450ms 길게 누르기, 320dp·글꼴 1.5배 화면, TalkBack 실제 낭독, 배경·낙서·도장·라벨·글씨 테두리 각 진입점의 실제 화면, 화면·저장 이미지 일치.

## 159일차 — 테이프 색상 선택 UI·디자인 고치기·무늬 중앙 배치 (2026-12-11)

- 최종 JVM XML **1581/1581**, **179 suites**, 실패·오류·skip 0(158일차 대비 +8). src/test 1542건/173파일 + src/testDebug 39건/5파일. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `MaskingTapePatternCenteringTest` 6건(Robolectric NATIVE): 9가지 크기에서 반복 위치의 좌우 대칭·간격 유지·경계, 두 줄 중앙(하트 보정), 실제 그림의 세로 중심(±0.4%)과 좌우 대칭(진하기 차이 40/255·옆 1픽셀 허용, 넘는 픽셀 0.05% 미만), 화면과 PNG 일치(차이 3/255 초과 0픽셀), 쏠림을 실제로 잡는지 자체 확인, 저장 줄 13칸 왕복 동일.
- `TapeDetailIntegrationTest` 2→3건(실제 DetailScreen): 색 바 누르기·끌기·자석·끌기 취소, 두 색 독립, 무늬 없음의 무늬색, 직접 고르기 취소·뒤로가기·적용, 완성 창과 3회 왕복해도 초안 유지, 확정 전 저장 0회, 다시 만들기는 기본값. 기존 흐름의 버튼은 `다음`으로 갱신.
- `BackgroundEditingTest` 7→8건: 다른 정지점(낙서 9색)에도 같은 계산, 테이프 기본색은 보정하지 않음.
- 수정(건수 동일): `MaskingTapeBoxDrawingTest` 롤·PNG 비교는 롤의 길이 방향 시작점이 달라져 시작점을 맞춘 폭에서 양 끝 한 칸(42px)을 빼고 진하기 차이 2/255 초과 0픽셀로 비교. `MaskingTapeCreationGrammarStructureTest`(두 색 바·고정 미리보기·`다음`), `RectangularDialogDay148StructureTest`(색 대상 토글 → 색 줄·직접 고르기 창).
- 보호 밖: 색 바 손맛·팔레트+ 터치·실제 조준과 저장·공유 전체 과정·사진 테이프에서 `디자인 고치기` 숨김은 사용자 실기기 QA(A~H 통과)로 확인. 작은 기기·큰 시스템 글꼴은 미확인.

## 158일차 작업 B — 글귀 편지지·작성 창 (2026-12-10, 미커밋)

- 최종 JVM XML **1573/1573**, **178 suites**, 실패·오류·skip 0(작업 A 대비 +16). src/test 1535건/172파일 + src/testDebug 38건/5파일. instrumentation 21건/8파일 무변경·미실행(컴파일만). Room 20 유지.
- 신규 `LetterSaveViewModelTest` 6건(testDebug, 실제 ViewModel·Repository + Fake DAO): 글귀·크기 쓰기 1회, 성공 전 화면 불변, 실패 시 화면·Room 불변과 재시도, 저장 중 두 번째 누름 무시, 저장 중 다른 편집 보존, 비우고 저장.
- 신규 `LetterWriteComposeTest` 5건(testDebug, 실제 Compose): 빈/쓴 편지지, 연타해도 한 번만 열림, 잠금, 키보드가 뜬 높이 3종×글꼴 2×레이아웃 2에서 미리보기·버튼 보임, 지금 크기 조건부 표시, 삭제 안내·실패 안내·저장 중 잠금.
- 신규 `LetterWriteRulesTest` 6건: 크기 유지 규칙, 작성 창과 엽서의 글자 위치 일치(레이아웃 4×글 3×크기 4), 종이 모양 고정.
- 갱신: `UpdateMessageSaveMutexStructureTest`(낙관적 갱신 → 성공 뒤 갱신, 4→3건), `RectangularDialogDay148StructureTest`(새 작성 창), `EditorPercentSliderStructureTest`(글귀 슬라이더 제거로 4→3곳).
- 보호 밖: 종이를 꺼내는 움직임·진동·실제 키보드·화면 회전 뒤 초안 유지·바깥 눌러 닫기·폰 글꼴 모양은 실기기 확인(158일차 사용자 QA 통과).

## 158일차 작업 A — 손그림 무늬 미리보기 결함 수정 (2026-12-10, 미커밋)

- 최종 JVM XML **1557/1557**, **175 suites**, 실패·오류·skip 0(157일차 대비 +1, src/test +1건/+1파일). instrumentation 21건/8파일 변화 없음, 미실행.
- 신규 `ui/detail/HandDrawnPatternPreviewWiringStructureTest` 1건(구조 테스트): 엽서 미리보기 호출이 저장된 무늬 값(`pc.backgroundPattern`)과 그 해시의 무늬 내용을 넘기는지 소스로 고정. 실제 화면 픽셀은 보호하지 않아 실기기 확인이 필요.

## 157일차 추가 작업 I — 나만의 손그림 무늬 영구 저장·보관 (2026-12-09, 미커밋)

- 최종 JVM XML **1556/1556**, **174 suites**, 실패·오류·skip 0. source @Test **1556** = src/test **1529/170파일** + src/testDebug **27/3파일**. 157일차 main(1524) 대비 +32. instrumentation **21건/8파일**(`PostcardBackgroundColorSaveRaceTest`의 Fake 대상만 새 DAO 메서드로 바꿈, 건수·의미 동일) **미실행(컴파일만)**, Room **20 유지**.
- 신규 `utils/HandDrawnPatternRendererTest` 23건(Robolectric NATIVE·임시 폴더): 빈 무늬, 전체 반복·결정성, 세기=촘촘함, 잉크 규칙, 칸 위치만으로 정해지는 기울기, 칸 수 계산(150% ≤ 256), **기본 9종×3색×2세기 54조합이 손그림·캐시를 넘겨도 이전과 픽셀 동일**, HAND 참조는 해시가 맞는 무늬만 그리고 없으면 아무것도 안 그림, 화면 층 캐시 = 직접 그리기(허용오차)·상한 유지, 정규화(범위·소수 셋째 자리·최소 간격·멱등)와 렌더 유지, 인코딩 왕복·해시, 잘못된 참조·손상 글 거부, 한도 초과·빈 무늬 미저장, 엽서 사본 쓰기·읽기·불변·없음/손상/해시 불일치/과대 파일, 보관함 저장·중복·20 상한 무삭제·목록 쓰기 실패 롤백·손상 목록 읽기 전용·보관함 삭제 뒤 엽서 사본 유지, 세기 슬라이더가 기존 확정 경로를 쓰는지(구조).
- `ui/detail/BackgroundEditViewModelTest` 16→24건(실제 ViewModel + Fake DAO + 실제 공유 PNG): 이번 엽서에만 적용(Room HAND·세기 유지·UPDATE 1회·PNG 반영·다시 열어도 PNG 바이트 동일·세기 확정/되돌리기·다른 무늬↔되돌리기에도 사본 유지), 보관 후 엽서 A·B 사용 → A 삭제(DB 실패 시 파일 0건 삭제, 성공 시 A 폴더만 정리) → 보관함 삭제 뒤 B Room·PNG 동일·되돌리기가 보관함을 안 건드림, 파일 실패·Room 실패 시 보관 안 함·그림 유지, 보관만 실패 시 다시 보관, 꽉 찬 보관함 무삭제, 작성 중 그림의 엽서 단위 폐기, 파일 없음·손상 안내와 Room 참조 유지, HAND 참조 정규화, 저장 중 엽서 이동. 작업 H의 화면 전용 실험 테스트 1건은 본구현으로 대체.
- `DecorationDirectoryContractTest`(건수 동일): 엽서별 자산 디렉터리 고정 목록에 `background_motifs` 추가 → 삭제·고아 진단이 새 폴더를 포함하는지 실제 파일 I/O로 확인.
- 보호 범위 한계: 그리기 손맛·견본 자동 스크롤·확인창 흐름·150% 실제 성능·갤러리 MediaStore 쓰기·Auto Backup 복원·이전 APK 실제 설치 동작은 자동 보호 밖. 이전 앱 호환은 main 사본 임시 테스트 4건으로 한 번 확인(상시 테스트 아님).

## 157일차 — 배경 기능 리뉴얼(156일차 STOP 4) 후속 검증 (2026-12-09)

- 최종 JVM XML **1524/1524**, **173 suites**, 실패·오류·skip 0. source @Test **1524** = src/test **1506/169파일**(+ helper 1) + src/testDebug **18/3파일**. 직전(main 1502) 대비 +22. instrumentation **21건/8파일 무변경·미실행(컴파일만)**, Room **20 유지**.
- 신규 `ui/detail/BackgroundEditingTest` 7건(JVM 순수): S2 정지점이 기존 12색 ARGB 그대로(순서만 다름), 정지점 정확 도달·위치 역산, 보간 색은 바 위·바 밖 색은 보정하지 않음, 자석 ±6dp 경계 포함, 좁은 바에서도 자석 구역 비겹침, 다음/이전 기본색, 기록 상한 50·새 기록이 다시하기 비움·checkpoint 복원.
- 신규 `ui/detail/BackgroundEditViewModelTest` 15건(src/testDebug, 실제 DetailViewModel + 실제 Repository, DAO만 메모리 Fake, Robolectric): 색·무늬·세기 역순 Undo/Redo, 미리보기의 Room·엽서 상태 미유입과 취소 복원, 같은 값 확정 무시, "없음"에서 세기 보존, HSV 창 한 번 = 기록 하나·제자리면 기록 없음, 저장·되돌리기·다시하기 실패 시 화면=Room·기록 복원, HSV 도중 일부 실패, 쓰기를 붙잡아 재현한 빠른 연속 확정(오래된 저장이 최신값을 못 덮음), 엽서 전환 시 기록·미리보기 정리와 진행 중 이전 엽서 저장의 격리(157일차 결함 재현·보호), 다른 꾸미기 6종 기록과 격리, **실제 공유 경로 PNG**(NATIVE 그래픽)에서 미확정 색·세기 미유입·확정 반영·되돌린 뒤 바이트 동일.
- 수정 4건(건수 동일): `BackgroundPatternFlatBoxRemovalStructureTest`(무늬 견본이 둥근 상자가 아니라 실제 무늬 렌더러로 9종 전체를 그리고 기호 글자 대신 접근성 이름, 배경 탭에 HSV 인라인·색상/패턴 세부 탭 없음), `EditorSubcategoryNavBarStructureTest`·`DoodleStationeryWiringStructureTest`(공용 선택줄 3→2곳: 사진·스티커), `EditorPercentSliderStructureTest`(DetailScreen 슬라이더 5→4곳, 세기 슬라이더는 패널로 이동).
- 보호 범위 한계: 패턴 픽셀 동일성(54/54)과 0.55배 견본 유입 없음은 157일차 임시 테스트로 한 번 확인했고 상시 테스트로 남기지 않음. 색 바 드래그·Pager 충돌·자석 손맛·견본 상승/테두리의 시각 품질, 갤러리 MediaStore 쓰기는 자동 보호 밖(실기기 QA로 확인).

## 156일차 STOP 3 — 꾸미기 작업 공간 A3+나 여백 정비 (2026-12-08)

- 최종 JVM XML **1502/1502**, **171 suites**, 실패·오류·skip 0. source @Test **1502** = src/test **1499/168파일**(+ helper 1) + src/testDebug **3/2파일**. 직전 대비 +1. instrumentation **21건/8파일 무변경·미실행(컴파일만)**, Room **20 유지**.
- `MaskingTapeCreationGrammarStructureTest` 6→7(소스 구조): 안내문 3종이 실행취소와 같은 Row 왼쪽 `weight(1f)`에 있는지, 상자 위·사이 간격이 6dp 두 곳이고 10dp가 남지 않았는지, 조준 중 동작 줄 위 8dp인지.
- `EditorBottomTabBarStructureTest`(건수 동일): 기능바 아래 간격 고정값을 7dp→4dp로 바꾸고 7dp가 없음을 확인. 엽서 0.8·20dp·실측 상단/도크 높이 검사는 그대로야.
- 보호 범위 한계: 실제 화면 높이에서 두 상자가 보이는지, 안내문 줄바꿈, 당김·재정렬 손맛은 자동 보호 밖(목업 계산 + 실기기 QA 대상).

## 155일차 STOP 5 — 길게 눌러 띄우는 테이프 재정렬 (2026-12-08)

- 최종 JVM XML **1501/1501**, **171 suites**, 실패·오류 0. source @Test **1501** = src/test **1498/168파일** + src/testDebug **3/2파일**. 직전 대비 +3. instrumentation **21건/8파일 무변경·미실행(컴파일만)**, Room **20 유지**.
- `TapeWorkspaceInteractionTest` 10→13(JVM 순수): 띄운 롤 위치→칸 계산(칸 간격·스크롤·범위 고정), 칸 경계 hysteresis(반 칸 살짝 넘으면 유지·여유 넘으면 이동·되돌아갈 때 같은 여유·여러 칸 한 번에), 띄운 동안 다른 동작 잠금·세션 무효화 시 해제.
- `TapeDetailIntegrationTest`(src/testDebug, 건수 동일·내용 확장): 실제 MotionEvent로 나만의 테이프 롤 길게 누름→오른쪽으로 끌기→손 떼기 전 미저장·뗀 뒤 보관 순서 즉시 저장·편집창/부착 미발생, 길게 누르기 전 아래로 움직이면 재정렬 안 됨(기존 당기기 유지).
- 보호 범위 한계: 햅틱·떠오름·비켜주기 spring의 체감과 떨림 없음은 자동 보호 밖(실기기 감각 QA로 확인).

## 155일차 후속 — 마스킹테이프 상자 A2·C·B+C 통합 (2026-12-07, 패코 구현 + 피코 인계·보완)

- 최종 JVM XML **1498/1498**, **171 suites**, 실패·오류·skip 0(`--rerun-tasks`). source @Test **1498** = src/test **1495/168파일** + src/testDebug **3/2파일**. A1 대비 +31. instrumentation **21건/8파일 무변경·미실행(컴파일만)**, Room **20 유지**.
- 신규 `utils/MaskingTapeStashStorageTest` 11건(JVM 순수): 중복 디자인·이름 독립 보관과 맨 뒤 추가, 재정렬·이름 변경·삭제 뒤 상대 순서, 쓰기 실패 시 목록·순서 바이트 보존, 손상/미지원 목록 읽기전용(빈 목록으로 덮지 않음), 동시 14건 보관에도 10개 한도, 재정렬 ID 중복·누락·낡은 기준 거부, 사진 독립 소유권(원본·다른 엽서 사본 보존), 사진 복사/검증 실패 무흔적, 취소 예외 전달, UUID 충돌·경로 ID 차단, 사진 누락 자료 보존.
- 신규 `ui/detail/TapeWorkspaceInteractionTest` 10건(JVM): 60dp 놓기 판정(미만·동일·초과·취소 우선·되돌려 놓기), 재정렬 한 칸 이동(ID 보존·범위 고정·없는 ID 무시), 복귀 시간 299/420ms·정착 140ms·상한 560ms, 정착식 양끝 연속, touch slop 방향 판정(롤 위 아래만 당김), 렌더 역순·회전 반영 선택 후보, 같은 자리 반복 터치 순환·내용 변화 초기화, 세션 무효화, Reduced Motion 1회 실행, 취소·애니메이션 도중 무효화 시 미실행.
- 신규 `ui/detail/TapeWorkspacePhotosTest` 4건(Robolectric NATIVE): 사용 시 엽서 전용 새 사본·원본 보존, 세션 무효화 뒤 늦은 복사 완료는 사용 안 함+새 사본만 정리, 복사 후 취소 예외 전달·원본 보존, 제작 세션 cache 정리 범위. 신규 `TapeNamePolicyTest` 2건: 한글·결합 문자·이모지·국기 1자 계산, trim·빈 값 유지·12자 경계.
- `MaskingTapeBoxDrawingTest` 8→10: 롤 이미지 풀 재사용(재정렬 시 재생성 없음·제거 디자인 정리·재사용 결과 픽셀 동일) 등.
- src/testDebug `TapeDetailIntegrationTest` 2건(실제 DetailScreen + 실제 DetailViewModel, DAO만 메모리 Fake, temp filesDir): ① 실제 MotionEvent 당기기 → 복귀 뒤 편집창, 최초 취소=상자 복귀·엽서 데이터 무변경, ACTION_CANCEL은 기준 초과여도 미실행, TalkBack 롤 선택+도크 쓰기, 재진입 편집 Back=조준 유지, 조준 Back=상자, 직접 디자인 2회 보관·TalkBack 앞으로 이동·완료 순서 저장 ② 조준→붙이기→손 부착 완료·Undo/Redo 1건, 관리 줄 부재, TalkBack 대체 선택(이미 선택돼도 해제 안 됨)·복제·삭제. 산출물은 app/build/reports/masking-tape-final/만.
- 구조테스트 갱신: `MaskingTapeCreationGrammarStructureTest` 6건(세부 탭→두 상자·통합 제작 진입, 썸네일 관리 줄 부재, 커스텀 무늬 6종·두 색 대상 유지, 완성 뒤 이번에만/상자에 담기·최초 취소 조준 해제, 편집·복제·삭제 평면 액션), `EditorSubcategoryNavBarStructureTest`·`DoodleStationeryWiringStructureTest`(공용 선택줄 3곳+테이프 도크 1곳), `DecorationLiftStructureTest`(테이프 들림은 직접 선택층의 닿음/이동/뗌·취소 finally 연결로 검사).
- 보호 범위 한계: 엽서 직접 터치의 실제 포인터 경로·들림 체감, 가로 fling·Pager 미전환의 실제 Compose 터치, 큰 글꼴·3버튼 내비의 실제 DetailScreen 배치, TalkBack 실제 읽기, 기기 GPU/성능은 자동 보호 밖(실기기 QA 대상). 화면 테스트 fixture는 종료 뒤 메인 루퍼를 비워 같은 JVM의 다음 Compose 화면과 독립.

## 155일차 — 마스킹테이프 상자 A1 정적 UI (2026-12-07)

- 신규 ui/detail/MaskingTapeBoxDrawingTest 8건(Robolectric NATIVE): 프리셋7종 값, 투영/립 좌표, 기존 JPG 5무늬 픽셀 대조(PLAIN 롤 결만 길이 전체), 고정 seed·합판·앞판/꼬리 가림·심/구멍·찢김, 감긴/풀린 alpha·caller 사진 보존, 3폭·100/200% 글꼴·빈/10개·스크롤끝·이름표, Compose DrawScope raster 동일성.
- 신규 src/testDebug의 MaskingTapeBoxComposeTest 1건: 실제 debug Compose 견본을360×740/390×844/412×915 × 내비 여백24/48dp 및360·3버튼·200%에서 렌더. 엽서 크기 유지, 스크롤로 상자96dp 전체 접근·도크 비가림·60dp 여유 검사. 현재 Gradle 링크 리소스 사용, 연구 폴더·PC 절대경로·기존 APK 의존 없음. 산출물은 app/build/reports/masking-tape-a1/만 사용.
- 최종 JVM XML **1467/1467**, **166 suites**, 실패·오류·skip0. source @Test **1467** / test파일 **165**(src/test1466/164 + src/testDebug1/1). 기존1458 + 신규9. assembleDebug 성공, compileDebugAndroidTestKotlin 실제 실행·성공(컴파일만). instrumentation **21건/8파일 무변경·미실행**, Room **20 유지**. 기존 CreationGrammarStructureTest6건은 UI가 유지되므로 수정하지 않았어.
- 최초 전체 실행은 새 배치 검사1건 실패(나머지1466통과). Snapshot 전달/실제 draw 및 접근 가능한 스크롤 위치로 fixture를 보완했고96dp 전체노출·비가림·60dp 조건 유지. 리소스 미로딩·오프라인 플러그인 실패는 production 실패와 구분해 HANDOFF에 기록했어.
- 한계: 사용자 엽서는 placeholder, 내비는 여백 모사. 앱 전체 DetailScreen·당기기·복귀·보관·재정렬·실제 TalkBack/시스템 제스처·기기 GPU/성능·저장 공유 실기기 QA는 이번 검사 밖이야. 기존 앱 진입점/부착 renderer/저장 형식 무변경.

확인일: 2026-10-02 (원본 79일차 확인일 2026-09-20) / 기준 브랜치: `feature/photo-sticker` / 기준: `3b01f18` 위 91일차 작업트리. 2026-10-03(92일차 선행 안전정비): 테스트 수 변화 없이 로컬 emulator 폐기와 instrumentation 실사용 기기 안전 등급만 추가했어.

기존 78~82일차 감사와 실제 실행 결과를 기능 중심으로 유지하면서, 83일차에는 도장 잉크 질감과 신문지 손 찍기 상호작용, 84일차에는 갤러리 "흔들어서 한 장"(흔들림 판정·랜덤 선택·overlay 배치), 85일차에는 사진 스티커 오림 스타일(기본·폴라로이드·가위 오림·찢은 종이·잡지 오림), 87일차에는 사진 스티커 핀셋 붙이기(조준·핀셋 손) 상태 흐름, 88일차에는 갤러리 퀵 셀렉트(신문 오림 손 부채)의 열기/닫기 단계·중복 탭 방지·부채 배치, 89일차에는 메인 갤러리 종이 배경 구조, 90일차에는 방문 달력의 종이 한 장 구조와 위로 넘기는 월 이동, 91일차에는 꾸미기 디렉터리 계약(저장·삭제·고아 진단 일치), 96일차에는 방문 달력 질감(손으로 자른 장 가장자리·테이프·중성펜 출첵)에 추가된 보호 범위와 현재 테스트 총계를 실제 코드·결과 기준으로 최신화했어. 이번 문서 작업으로 앱 동작이나 기존 엽서 데이터가 달라지지는 않아.

## 154일차 — D2 캔버스 상단 메인 기능바 (2026-12-06, `feature/day153-toolbar-top-study`, 미커밋)

- 신규 `ui/detail/EditorCanvasLabelTest` **6건**(순수 계산·파일·구조): 탭별 crop이 등방 배율로 768² 안에 머묾(360/390/412dp·큰 라벨), 탭별 crop 고정·선택/하강 입력과 무관, 하강 4dp↔0·160ms, 앱 자원 2개가 확정 B 후처리 자원의 **고정 SHA-256**과 일치(연구 폴더가 있으면 바이트까지 대조, 없어도 실행)·1254² 원본 미포함·768²/64×192 투명, 표면·명암 분리 `drawWithCache`·테두리/반복 없음·자원 2회만 읽음, 터치 칸 고정(선택 판정이 그림 이동보다 바깥)·Reduced Motion snap·설정 관찰 등록/해제.
- 신규 `ui/detail/EditorCanvasRenderTest` **4건**(Robolectric NATIVE Canvas, 실제 공용 직물 painter): 픽셀 결정성·불투명 표면, 선택이 비선택보다 밝고 탭마다 다른 고정 영역, 200% 글꼴에서 한 줄 폭 초과를 숨기지 않음(측정 출력), **글자 대비** — 7개 탭의 실제 글자 띠 픽셀마다 잉크를 합성해 하위 5% 대비 ≥4.5(최종 비선택 4.96·선택 8.45). 견본 PNG는 `app/build/reports/editor-canvas/`에만 씀(연구 폴더 쓰기 제거).
- 기존 `EditorBottomTabBarStructureTest` 5건은 오림 아이콘 하단 기능줄 계약(102일차)을 상단 D2 텍스트형 계약으로 교체(수 유지): 단일 `EditorTopTabBar` 선언·순수 UI, 기능명 7개 순서·텍스트형·직물 자원, `selectableGroup`/`Role.Tab`/selected/enabled·"기능명 편집" 한 번·Text 중복 semantics 제거·글꼴 상한 없음, 행동바 구분선 아래 단일 호출과 Pager 상태·콜백·`controlsEnabled` 전달, 실측 상단/도크 높이·엽서 0.8·20dp·`navigationBarsPadding` 유지. `EditorSubcategoryNavBarStructureTest` 1건은 "작업대 직후 하단 탭바" 전제를 "상단 기능바와 하단 도구 분리·도크에 기능바 중복 없음"으로 교체(수 유지).
- 최종 JVM XML **1458/1458**, **164 suites**, 실패·오류·skip **0**. source `@Test` **1458** / test 파일 **163**. 153일차 1448 + 신규 10. `assembleDebug` 실제 실행·성공, `compileDebugAndroidTestKotlin` 실제 실행(컴파일만)·성공. instrumentation **21건/8파일 무변경·미실행**. Room schema **20 유지**. 연구 폴더가 없는 `git archive HEAD` 사본(+이번 작업 파일만)에서 위 4개 클래스 19/19 통과.
- 보호 범위의 한계: JVM은 Composable 전체 화면을 그리지 않아 실제 배치(엽서 위치·첫 프레임 위치 변화·스크롤 끝 여백), 하강 손맛, 무아레·기기 GPU 필터링, 실제 Text 안티앨리어싱의 대비, TalkBack 낭독, 336dp 미만·큰 글꼴 화면은 자동 보호하지 않아. 실기기 QA 대상이야.

## 153일차 — 연필 P2·색연필 C1 · 실기기 QA 후속(굵기 견본·점선 대시·잉크 그라데이션 바) (2026-12-05, `feature/day153-pencil-art-toolbar-study`)

- 기존 `ui/detail/DoodleStationeryTrayTest`에 **2건** 추가(파일·합성). 중간에 C2 기준으로 작성됐다가 최종 선택 정정(C2 → C1)에 맞춰 C1 기준으로 고쳤어.
  - `pencilResources_matchApprovedP2C1_andUseExistingImagePath`: 앱 리소스 4개(연필 기본 WebP, 색연필 기본 WebP·마스크·명암)가 `day153-pencil-appearance/assets`의 `p2.webp`·`c1.webp`·`c1-mask.png`·`c1-shade.png`와 바이트 동일, 연필은 마스크 없는 이미지·색연필은 마스크+명암 이미지로 기존 `DoodleStationeryArt.Image` 경로에 연결.
  - `realC1Mask_sixColorsTintCoreAndWholeBody_preservingShavedWoodAndShade`: 실제 C1 마스크·명암으로 기존 6색 합성 시 색소 심과 몸통 4개 높이(1/3·1/2·3/4·끝) 중앙이 모두 바뀌고 각각 6색이 구분됨, 마스크 밖(깎인 목재) 픽셀은 6색 모두 원본 그대로, 깎인 목재가 실제로 존재, 흰 심 밝음·검정 심 어두움, 같은 잉크에서 몸통 가장자리·중앙 밝기가 달라 명암층이 남음.
- 실기기 QA 후속 신규·변경(같은 날):
  - 신규 `ui/detail/DoodleWidthPreviewTest` **3건**: 굵기 견본 획이 칸 안(엽서 비율·굵은 형광펜 반폭 여유)에 가로 직선 한 획으로 놓임, 집은 필기구·잉크·굵기를 따름(연필 흑연색, 안 집으면 펜, 지우개는 회색 펜 띠, 칸별 고정 id), 패널이 엽서와 같은 `PostcardRenderSpec.drawDoodleStrokes`·`targetSize = postcardWidth`로 그리고 슬라이더가 없음·접근성 이름/선택(구조).
  - 신규 `ui/detail/DoodleInkGradientBarTest` **5건**: 9개 잉크톤 정지점 순서(기존 빨강·남색 유지), 위치→색(정지점 정확·불투명·범위 밖/NaN 처리), 이웃 보간(검·흰 사이 회색), 색→위치 왕복, 끄는 동안이 아니라 손을 뗄 때만 `onColorSelected`로 확정·굵기 견본은 끄는 중 색을 따름(구조).
  - `utils/DoodleStrokeTest`: 기존 `renderWidth_penAndDottedUseStoredWidthUnchanged`를 바뀐 규칙에 맞춰 `renderWidth_penUsesStoredWidth_dottedIsThinnerPenDash`(펜은 저장 굵기, 점선은 0.6배)로 고침(의도한 규칙 변경), 신규 `dottedDash_isShortPenDash_notRoundDot` **1건**(Cap.ROUND 보정 후 보이는 조각 = 굵기×3, 간격 = 굵기×1.5).
- 최종 JVM XML **1448/1448**, **162 suites**, 실패·오류·skip **0**. source `@Test` **1448** / test 파일 **161** / helper **1**. 152일차 1437 + C1 2 + 굵기 견본 3 + 점선 1 + 그라데이션 바 5. `assembleDebug` 실제 실행·성공, `compileDebugAndroidTestKotlin` 실제 실행(컴파일만)·성공. instrumentation **21건/8파일 무변경·미실행**. Room schema **20 유지**.
- 보호 범위의 한계: 작업대에 실제로 보이는 모습(가는 몸통 폭, 흰색 식별성, 앞판 가림), 견본 칸·바의 크기·터치감, 끄는 손맛, 점선의 펜 느낌, 하드웨어 필터링, 큰 글꼴은 JVM이 그리지 않아 실기기 QA 대상이야(이번 QA에서 사용자 확인). 점선 렌더 변경은 기존 점선 획에도 적용되는데, 실제 픽셀 결과는 자동 비교하지 않았어.

## 152일차 추가 — 낙서 문구류 작업대 UI (2026-12-04, `feature/day152-doodle-stationery-tray`)

- 신규 `ui/detail/DoodleStationeryTrayTest` **7건**(행동·파일): 작업대 6종 순서·이름·모든 도구 1회, 목업×0.7 크기(작업대 148·펜/점선 112·형광펜 98·지우개 63·상승 17·240ms)와 상승 후에도 작업대 안, 집기/내려놓기/교체·빠른 연속 전환 규칙, 선택 없음 → 획 스타일 없음·연필 흑연색·색연필 잉크(흰색) 고정, 잉크 합성 공식(마스크 밖 원본·명암 곱하기·반 마스크·투명 바탕), 앱 리소스 10개가 B 재질 연구 자원과 바이트 동일·지우개 마스크 없음, 실제 펜 마스크로 색 띠만 물듦(빨강·남색).
- 신규 `ui/detail/DoodleStationeryWiringStructureTest` **5건**(구조): 선택 없음 시작, 도구 없으면 지우개·그리기 전에 제스처 종료, 확정·미리보기·지우개가 획 시작 때 고정한 도구·색·굵기 사용(손 뗄 때 최신 선택 미사용), 작업대 연결(재터치 토글·잉크 연동·안내 문구)과 공용 선택줄 4곳 유지, 목업 곡선·모션 감소·접근성 이름/선택 상태.
- 기존 `EditorSubcategoryNavBarStructureTest.detailScreen_callsEditorSubcategoryNavBarFor…` 1건을 바뀐 구조로 갱신(이름 `…ForFourTabs_andDoodleUsesStationeryTray`): 공용 선택줄 5곳 → 4곳, 낙서는 `DoodleStationeryTray` 1곳이 낙서 조건 안·하단 탭바 직전(600자)에 있어야 함. 검사 항목 수·방식은 그대로야.
- 최종 JVM XML **1437/1437**, **160 suites**, 실패·오류·skip **0**. source `@Test` **1437** / test 파일 **159** / helper **1**. 152일차 1425 + 신규 12. `assembleDebug` 성공, `compileDebugAndroidTestKotlin` 실행·`assembleDebugAndroidTest` 성공(컴파일만). instrumentation **21건/8파일 무변경·미실행**. Room schema **20 유지**.
- 보호 범위의 한계: JVM에서 Composable을 그리지 않아 작업대의 실제 모습(가림·그림자·윗테), 상승 모션의 손맛, 터치 영역 체감, 하단 속성 패널 공간, 큰 글꼴, 획 도중 도구 전환의 실제 제스처는 자동 보호하지 않아. 실기기 QA 대상이야.

## 152일차 — 연필·색연필 종이 결(C안) 낙서 도구 (2026-12-04, `feature/day152-pencil-colored-pencil`)

- 신규 `utils/DoodleGrainTextureTest` **6건**(순수 계산): 512 A8 타일 생성 결정성, 상하좌우 이음매가 내부 이웃 칸 변화 수준(반복 경계 선 없음), 두 도구 모두 빈 종이 골·묻은 결 비율, 색연필이 연필보다 큰 결에 반응(4칸 자기상관 차), 2차 패스 획 id 오프셋 안정·범위, 질감 도구만 타일 종류로 연결.
- 신규 `utils/DoodleGrainRenderTest` **9건**(Robolectric NATIVE 실제 Canvas, 화면·저장 공용 `drawDoodleStrokes`): 색연필이 저장 색으로 물들고 다른 색조가 섞이지 않으며 종이 골이 빔, 흰색 색연필이 어두운 종이에서 보이고 아이보리에서는 옅으며 바탕을 어둡게 하지 않음, 연필 한 획 농도(완전 흑연 대비 0.25~0.75)와 두 패스 합의 상한, 한 획 자기 겹침 무증가, 별도 획 1→4번 단계적 증가, 같은 획 픽셀 동일·다른 획과 무관, 1024/2048 출력에서 결 위치·크기 일치(블록 상관), 타일 종류당 1회 생성·재사용, 펜 단색 회귀.
- `utils/DoodleStrokeTest` 신규 **6건**: 연필·색연필 저장 왕복(도구 이름·흑연색·흰색), 공용 6색 왕복, 확정 상태 파일 형식(줄마다 serialize) 혼합 도구 왕복, 연필만 흑연색·다른 도구는 고른 색, 질감 도구 굵기 = 펜과 같은 `renderWidth`(지우개 판정 공유), 모르는 도구 이름 → PEN 복원(좌표·색·굵기 보존)·재저장 시 PEN으로 바뀜(도구 정보 유실 위험 고정). `ui/detail/PostcardEditDraftTest` 신규 **1건**: 편집 초안에서 연필·흰색 색연필 왕복.
- 기존 테스트 수정 없음. 첫 전체 실행에서 `EditorSubcategoryNavBarStructureTest` 1건이 실패했는데 원인은 낙서 선택줄 호출에 붙인 주석 2줄로 하단 탭바까지 거리가 600자를 넘은 것이라, 테스트가 아니라 그 주석을 지웠어(같은 설명은 `DOODLE_TOOL_OPTIONS`에 있음).
- 최종 JVM XML **1425/1425**, **158 suites**, 실패·오류·skip **0**. source `@Test` **1425** / test 파일 **157** / helper **1**. 151일차 1403 + 신규 22. `assembleDebug` 성공, `compileDebugAndroidTestKotlin` 강제 재실행 포함 `assembleDebugAndroidTest` 성공(컴파일만). instrumentation **21건/8파일 무변경·미실행**. Room schema **20 유지**.
- 보호 범위의 한계: Robolectric은 소프트웨어 Canvas라 기기 하드웨어 화면의 비트맵 필터링·mipmap 결과, 화면과 저장 이미지의 실제 체감 일치, 그리기 반응 속도·메모리, 6종 선택줄 가독성·글자 크기 확대 줄바꿈, 질감의 손맛은 자동 보호하지 않아. 실기기 QA 대상이야.

## 151일차 — 형광펜 펜촉 +18°·82% (2026-12-03, `feature/day151-highlighter-nib-angle`)

- 기존 `utils/DecorationRenderDay147Test.highlighter_slantedNib_andNoSelfDarkeningWithinStroke`의 한 점 펜촉 크기 기대값을 -30°·1.9배에서 +18°·실제 `renderWidth`(30×1.9×0.82)로 갱신(검사 방식 그대로). 기존 `DoodleStrokeTest.renderWidth_highlighterIsWiderThanSameWidthPen` 기대값에 0.82 배율 반영.
- 신규 `DecorationRenderDay147Test` **2건**(Robolectric NATIVE): `highlighter_day151NibLeansForwardSlash` — 실제 픽셀로 펜촉이 `/` 방향(오른쪽 위 칠함·왼쪽 위 비어 있음)임을 확인. 바운딩 박스는 좌우 대칭이라 각도 부호가 뒤집히는 회귀를 못 잡아서 추가했어. `highlighter_day151DirectionalThickness` — 가로·세로·`\`·`/` 진행 방향별 두께 공식값(±0.5)과 순서(가로 > `\` > `/` > 세로).
- 신규 `DoodleStrokeTest.renderWidth_highlighterUsesDay151NibSizeForAllWidths` **1건**(순수 계산): 0.82 배율 고정, 3단계 모두 굵기×1.9×0.82 — 지우개 판정이 쓰는 같은 값이야.
- 최종 JVM XML **1403/1403**, **156 suites**, 실패·오류·skip **0**. source `@Test` **1403** / test 파일 **155** / helper **1**. 149일차 1400 + 신규 3. `assembleDebug` 성공. instrumentation **21건/8파일 무변경·미실행**. Room schema **20 유지**.
- 보호 범위의 한계: 실제 화면에서의 형광펜 인상·오른손 손맛, 기존 엽서에서 반대로 기운 형광펜의 체감, 지우개가 사각 펜촉 모양과 어긋나는 정도(원 판정은 기존 구조 그대로)는 자동 보호하지 않아. 실기기 QA 대상이야.

## 149일차 — 압착 플라스틱 라벨 C4 재질 (2026-12-01, `feature/day149-label-embossing-study`)

- 신규 `utils/LabelMaterialShadingTest` **17건**(계산·목업 대조): C4 기준값 전체, `hash2`(JS `Math.imul`·`>>>` 재현)·값 노이즈·요철·상자 블러 크기·블러 결과를 승인 HTML 목업 소스를 Node로 직접 실행한 기준값과 대조, 합성 글자 마스크 위 4가지 테이프(어두움 2해상도·밝음·유채)에서 `drawPhysicalText`와 채널 차이 ≤1, 결정성, 투명 픽셀 건너뜀, 밝은 테이프 어두운 글자 유지, 글자 밖 백화 없음, em 좌표 고정 질감, 잘못된 입력 거부·1px/1행 경계, checkpoint 취소로 계산 중단, 캔버스 반올림 규칙.
- 신규 `utils/LabelStickerRendererC4Test` **9건**(Robolectric NATIVE 실제 Canvas): 비트맵 크기 = 기존 폭·높이 함수 올림, 크기 함수 결과 불변, 8색 네 모서리 직각(반경 0), 8색×4문구 밝은/어두운 글자 규칙, 같은 입력 픽셀 동일, 저장 경로 `draw()`가 같은 `renderBitmap` 결과(차이 ≤1), 14자·고해상도, 잘못된 글자 크기, 취소 전달.
- 신규 `ui/components/LatestLabelMaterialTest` **8건**(순서 규칙·구조): 같은 키 1회 계산(위치·회전·선택은 키에 없음), 문구·색·해상도 변경 시 재계산, 키 필드 고정, 취소된 계산이 checkpoint에서 실제로 멈추고 미반영, 계산 완료 뒤 취소된 옛 결과 미반영, 연속 입력 시 최신만 반영, 여러 라벨 독립, `Dispatchers.Default`·라벨별 `remember`(전역 캐시 없음) 구조.
- 기존 테스트 수정 없음. 첫 실행에서 `LatestLabelMaterialTest` 1건이 실패했는데 원인은 테스트 자체(`runBlocking` 한 스레드에서 블로킹 latch 대기 → 실행할 차례가 안 옴)였고 suspend 대기로 고쳤어 — production 결함 아님.
- 최종 JVM XML **1400/1400**, **156 suites**, 실패·오류·skip **0**. source `@Test` **1400** / test 파일 **155** / helper **1**. 148일차 1366 + 신규 34. `assembleDebug` 성공. instrumentation **21건/8파일 무변경·미실행**(`assembleDebugAndroidTest`는 이번에 실행 안 함). Room schema **20 유지**.
- 보호 범위의 한계: 실제 기기 시스템 글꼴(MONOSPACE BOLD·한글 CJK)로 그린 글자 모양, 화면 회전 보간 선명도, Compose 실제 재구성·그리기 횟수, 첫 표시(임시 평면 글자) 체감, 렌더 시간·메모리·프레임은 자동 보호하지 않아(이번 근거는 실기기 QA — HANDOFF 149일차 절). Robolectric 글꼴은 기기 글꼴과 다르고, 목업 대조는 합성 마스크라 브라우저 글꼴 차이를 포함하지 않아. 실기기 QA 대상이야.

## 148일차 — 편집·안내 대화창 직각 정비 (2026-11-30, `feature/day148-rectangular-ui-refinement`)

- 신규 `ui/detail/RectangularDialogDay148StructureTest` **2건**(구조): 꾸미기 대화창 10곳·입력칸 5개·글귀 안내 띠·테이프 색 대상 토글·도장 미리보기 판이 `RectangleShape`이고 둥근 모서리가 남지 않음, 엽서 삭제·미래로 보내기 확인창이 직각 + `PaperSurface` 바탕 + `InkPrimary` 제목·본문이며 삭제 버튼 `GalleryDangerRed`·보내기 버튼 `SunsetGold` 유지, 스티커 통 빼기 확인창 직각.
- 기존 `DecorationControlsDay147StructureTest.saveResultDialog_*` 기대 모서리를 승인된 4 → 0dp로 갱신(이름만 `…AndSquareCorner`, 검사 항목 수·방식 그대로).
- 최종 JVM XML **1366/1366**, **153 suites**, 실패·오류·skip **0**. source `@Test` **1366** / test 파일 **152** / helper **1**. 147일차 1364 + 신규 2. instrumentation **21건/8파일 무변경**, 컴파일(`assembleDebugAndroidTest`)만 성공·실행 안 함. Room schema **20 유지**.
- 보호 범위의 한계: 구조 테스트라 실제 화면 모서리·그림자·포커스 테두리 모양은 자동 보호하지 않아(실기기 감각 QA로 확인). 날짜 선택창·`DecorationPresetTile`·버튼 누름 효과는 범위 밖이라 검사하지 않아.

## 147일차 — 꾸미기 정비(146일차 B 수정 + 147일차 D 승인 디자인) (2026-11-29, `feature/day146-decoration-refinement`)

- 146일차 B 신규 `utils/PhotoStickerDefaultExportTest` **3건**(Robolectric native 실제 픽셀): 기본 사진 스티커 저장 이미지 가장자리에 검은 테두리가 없고 둥근 모서리 자르기·칸 경계는 유지. `ui/detail/SaveResultDialogColorStructureTest` **1건**(구조): 저장 실패 제목 3곳 DangerRed, 완료 제목 잉크색. 기존 `SaveErrorDialogStructureTest`의 고정 기대색 3곳을 새 색으로 갱신(검사 방식 그대로).
- 147일차 D 신규 `utils/DecorationRenderDay147Test` **4건**(실제 픽셀, 화면·저장 공용 `PostcardRenderSpec`): 글귀 판 반경 8과 옅은 접촉 그림자(옛 +12,+14 그림자 자리 비어 있음), 날짜 흰 판 없음·밝은/어두운 배경 잉크(`#46392E`/`#EFE4D2`), 펜이 첫·끝 점을 지나고 꺾인 모서리를 곡선으로 지남, 형광펜 펜촉 크기(길이=굵기·두께 0.32·-30°)와 한 획 안 겹침이 진해지지 않음.
- 147일차 D 신규 `ui/detail/DecorationControlsDay147StructureTest` **2건**(구조): 테이프 무늬·가장자리 사각 체크 목록 2곳과 개선 표기, 저장 enum 이름 4개 그대로, 저장 결과 창 PaperSurface + 4dp. 대화창 C(하단 작업대)는 실기기 QA 뒤 사용자 결정으로 되돌려 그 구조 검사 2건도 뺐고, 꾸미기 창 10곳은 기존 AlertDialog 그대로야(기존 `BackgroundPatternFlatBoxRemovalStructureTest`도 원래대로).
- 최종 JVM XML **1364/1364**, **152 suites**, 실패·오류·skip **0**. source `@Test` **1364** / test 파일 **151** / helper **1**. main 1354 + 146일차 B 4 + 147일차 D 6. instrumentation **21건/8파일 무변경·미실행**. Room schema **20 유지**.
- 자동 보호 공백: 사각 체크 터치감, 날짜 판 제거 뒤 무늬 배경 위 가독성, 형광펜·곡선의 손맛, 기존 엽서에서의 실제 모습은 실기기 QA로만 확인해. 결과는 최신 HANDOFF를 봐.

## 146일차 — 인트로 필름 B안(아날로그 사진 필름) 재질 (2026-11-28)

- 신규 `ui/intro/IntroFilmMaterialTest` **7건**: 고정 시드 난수가 승인 HTML 목업(mulberry32)과 같은 값을 내는지, 같은 칸은 같고 이웃 칸은 다른 노출 흔적인지(순수 로직), `drawWithCache` 밖에서 Path·난수·그레인 타일을 만들지 않고 타일은 `remember`로 composition당 한 번인지, 천공을 `PathFillType.EvenOdd`로 실제로 빼고 종이색 점으로 그리지 않는지, 이미지 자원·사진·contentResolver에 기대지 않는지, 재질이 이송되는 Row의 칸에 붙고 그레인이 칸 번호만큼 밀려 필름 좌표로 이어지는지, 날짜 잉크만 승인색 `#46392E`이고 글자 크기 9.5sp·소인 색은 그대로인지(구조 검사).
- 기존 `AppIntroVisitPostmarkStructureTest`·`IntroFilmPlanTest` 등 인트로 모션·시간표·전환 보호는 수정 없이 통과(이동 곡선·graphicsLayer 이송·종료 한 곳·Crossfade 180ms).
- 최종 JVM XML **1354/1354**, **148 suites**, 실패·오류·skip **0**. source `@Test` **1354** / test 파일 **147** / helper **1**. 145일차1347 대비 +7. instrumentation **21건/8파일 무변경·미실행**. Room schema **20 유지**.
- 자동 보호 공백: 필름 색·투명도·그레인 크기의 실제 픽셀, 날짜 대비 실측(앱 캡처 기준), 이송 중 질감 일체감·손 도장 접촉·프레임 성능은 순수/구조 검사로 보호하지 않아. 실기기 결과와 남은 동적 QA는 최신 HANDOFF를 봐.

## 145일차 — 기억 저울 B안 질감 (2026-11-27)

- 테스트 수 변화 없음. 기존 `MemoryScaleWiringStructureTest`의 draw 구조 검사 1건(`drawingReadsFramesOnlyInDrawAndSharesTrayTransformWithPile`)의 의미를 갱신했어: 받침대는 `trayBrush`로 그리고 엽서 더미와 같은 transform을 유지, 도장 알갱이 타일은 `remember`로 composition당 한 번만 만들고 `onDrawBehind` 안에서는 비트맵을 만들지 않음, 사용자 결정으로 하단 영어 문구(`MEMORY POST OFFICE`)를 그리지 않음. 사진 decode·`Bitmap.createBitmap` 금지는 그대로야.
- 최종 JVM XML **1347/1347**, **147 suites**, 실패·오류·skip **0**. source `@Test` **1347** / test 파일 **146** / helper **1**. instrumentation **21건/8파일 무변경·미실행**. Room schema **20 유지**.
- 자동 보호 공백: 재질의 실제 픽셀(명암·알갱이 농도·종이 결 배율), 바늘 그림자와 바늘의 시각적 일치, 프레임 성능은 순수/구조 검사로 보호하지 않아. 실기기 확인 결과는 최신 HANDOFF를 봐.

## 144일차 — 기억 저울 B안·실제 기간 집계·그래프 제거 (2026-11-26)

- 신규 `ui/gallery/MemoryScaleModelTest` **11건**: NONE 집계·전체/연간/월간/빈 기간·시간대 연월 경계, 60/61·100/101·10000 초과·Int.MAX_VALUE의 확장 눈금, 접촉 전 무하중·400ms 접촉, HTML B안 독립 수치 표본, 2400ms 정확한 정착·최대12겹·작은 반동/눈금 제한·감소·0장·모션 비활성화. production 순수 함수 표본 검사야.
- 신규 `ui/gallery/MemoryScaleWiringStructureTest` **5건**: 기존 목록/기간 연결·실험 조작부 없음, 대상 id/기간 key·page/lifecycle 활성·observer 정리, draw 단계 프레임 읽기·받침대/더미 공통 transform·고정 축·사진 decode 없음, 실제 장수 semantics·시스템 모션 설정 관찰, 그래프 제거·월별 집계 재사용·DENSITY Saver 호환·간소화 viewport. 실제 lifecycle나 음성 발화 검증은 아니야.
- 사용자 추가 승인으로 기존 12개월 그래프의 전용 계산8건·구조7건을 제거했어. 기존 월별 집계8건은 `GalleryPostcardMonthTest`로 옮겨 빈 달·월 순서·capturedAt/시간대 의미를 유지해. `GalleryFutureMailDioramaStructureTest`와 `GalleryPaperBackgroundStructureTest`는 기존 봉투/소인/접근성·콜백·공유 종이·배경 중복 금지를 유지하며 새 저울 연결/높이 확보를 검사해. `VisitDayBoundaryDefinitionTest`의 실제 소비자 목록을 새 저울 화면과 GalleryViewModel로 갱신하고 자정만으로 방문을 만들지 않는 assertion을 유지했어.
- 최종 JVM XML **1347/1347**, **147 suites**, 실패·오류·skip **0**. source `@Test` **1347** / test 파일 **146** / helper **1**. 143일차1346 대비 새 저울16건 추가·제거 기능 전용15건 정리로 순증1건. instrumentation **21건/8파일 무변경·미실행**. Room schema **20 유지**.
- 기간/연도/월 선택창의 색·형태·선택 강조는 갤러리 정렬 메뉴 문법으로 통일하고 실기기에서 확인했어. 색상 변경만을 복제하는 새 테스트는 추가하지 않았으며 최종 메뉴 수정본에서도 위 전체 JVM과 Debug 빌드가 통과했어.
- 자동 보호 공백: Android 실제 픽셀·B안 손맛·프레임 성능, 큰 글자 메뉴/우체통 배치, 실제 lifecycle·재진입 재생 횟수, TalkBack 발화. 승인된 실기기 설치/QA와 Debug 빌드·CI의 실제 상태는 최신 HANDOFF 및 대화 완료보고를 확인해. 테스트 개수의 감소를 다른 기존 기능의 검사 삭제로 해석하지 않아.

## 143일차 — 기억 책갈피 제작·갤러리·모션 (2026-11-25)

- `data/MemoryBookmarkDesignTest` 4→**6건**: 전 조합 왕복을 색 수에 맞춰 계산하고(현재 81조합), 저장 이름·승인 HEX 고정과 142일차 세 색 행의 해석 유지 확인을 더했어.
- `data/MemoryBookmarkDatabaseTest` 6→**10건**: 9색 저장·반복 저장·재열기, 갤러리 Flow의 저장·제거·부모 삭제 반영, 저장·제거·삭제 동시 실행 20회에서 고아 행 없음, schema 19 파일 사본의 1회 migration. PC 격리 DB이고 전체 동시성 탐색이나 OS 백업 검증은 아니야.
- 신규 `ui/bookmark/MemoryBookmarkSessionTest` **12건**(행동): 고르는 중 쓰기 0회, 저장 성공 뒤에만 끼우기, 실패 시 선택 유지·연출 없음, 연타·저장 중 닫기 무시, 취소 시 기존 유지, 제거 격리·실패, 미래 형식 거부, 재생성 복원, 취소 구분.
- 신규 `ui/bookmark/BookmarkInsertionMotionTest` **4건**(순수 함수·기하): 시작·끝 자세, 들림→이동→내려앉음 순서, 되돌아 나오지 않음, 노출 9~10%와 카드 안쪽 범위.
- 신규 `ui/bookmark/MemoryBookmarkWiringStructureTest` **4건**(소스 구조): 공유·초안·확정 저장 경로가 책갈피를 모르고, 제작 화면이 편집 화면을 부르지 않으며, 월별 보기만 책갈피를 넘기고, 사진 뒤 불투명 종이가 있는지 확인해. 화면 동작 검증은 아니야.
- 신규 `ui/gallery/GalleryBookmarkFilterTest` **3건**(순수 함수). 기존 `GalleryMonthlyGridStructureTest`는 월별 목록 이름 변경을 따르면서 검색·정렬 결과에서만 나온다는 확인을 추가했어(건수 무변경).
- 최종 로컬 `testDebugUnitTest assembleDebug assembleDebugAndroidTest` 성공, **1346/1346**, XML **146 suites**, 실패·오류·skip 0. JVM source `@Test` 1346 / test 파일 145 / helper 1. instrumentation 21건/8파일 무변경·미실행.
- 자동 보호 공백: 실제 픽셀·터치·모션 느낌·TalkBack 발화·큰 글자 배치·Dialog 뒤로가기(사용자 실기기 QA로만 확인), 실제 백업 복원. main 소스로 schema 20을 여는 격리 시험은 저장소 밖 일회성 확인이라 반복 자동 보호가 아니야.

## 142일차 중단 체크포인트 — 책갈피 데이터 기반 (2026-11-24)

- 신규 `data/MemoryBookmarkDesignTest` 4건: 27개 설정 조합의 값 왕복·엽서 id 독립성, 잘못된 현재 값의 방어적 해석, 미래 형식 보존, 잘못된 id 저장 거부. 실제 27조합 화면 렌더링 검사가 아니야.
- 신규 `data/MemoryBookmarkDatabaseTest` 6건: 사용자 승인 Robolectric 4.18.1/API 34의 PC 격리 DB에서 실제 19→20 Room migration과 모든 기존 컬럼 보존, 반복 부모 Upsert/개별 UPDATE 후 자식 보존, 책갈피 편집/제거의 엽서 보존·격리, 부모 삭제 후 늦은 저장의 FK 거부, 미래 형식 덮어쓰기 transaction 거부, 닫힌 DB 사본 재열기의 id·관계 복원. 삭제 경합 검사는 제어된 순서의 검사이며 전체 동시성 탐색은 아니야. OS 백업/사진/꾸미기 파일 복원 검증도 아니야.
- 관련 신규 테스트만 **10/10**, XML **2 suites**, failures/errors/skipped 0. JVM source `@Test` **1317**, test 파일 **141**, helper **1**. 전체 1317건을 실행한 결과로 표현하지 않아. 이전 갤러리 보정 단계의 1307건 전체 통과와 구분해.
- 같은 실행의 `assembleDebug` 성공. 파일 잠금 회피를 위해 `--no-daemon --max-workers=1`로 실행했어. renderer는 컴파일만 확인했으며 화면 검증은 안 했어.
- 기존 migration 계측 2파일은 현재 schema 20까지 migration 등록을 연결했어. instrumentation **21건/8파일** 수는 그대로이며 실행하지 않았어. 기존 `CONDITIONAL` 등급을 SAFE로 바꾸지 않아.
- UI 제작/표시/필터/편집·제거/모션은 미구현, 종이 renderer는 호출부 없는 WIP야. 이 체크포인트는 실제 앱의 책갈피 기능 완료나 실기기 QA 완료가 아니야. schema 20 APK를 사용자 기기에 설치하지 않았어.

## 142일차 — 갤러리 카드 선택 접근성 보정 (2026-11-24)

- 일반 월별 카드에 Compose `selected = isSelected` semantics 연결. 선택 상태·삭제 로직·시각 디자인은 무변경이야.
- 로컬 `testDebugUnitTest assembleDebug` 성공. XML **1307 tests / 140 suites**, failures/errors/skipped 0. JVM source `@Test` 1307 / test 파일 139 / helper 1, instrumentation 21건/8파일은 무변경·미실행이야.
- 신규 구조 검사를 덧붙여 실제 접근성 동작이 자동 보호된다고 주장하지 않아. JVM은 기존 회귀 검사이고 semantics의 Android 매핑·음성·초점 순서는 자동 보호 공백이야.
- 실기기: 사용자 승인 데이터 유지 설치, animator scale 0에서 단일 선택 표시 확인·원래 1.0 복구. 사용자가 TalkBack에서 선택됨/선택 안 됨이 구분된다고 확인했어. 전체 화면 낭독 순서·모든 제스처까지 검증한 것은 아니야. XML selected 플래그만으로 일반 Compose 선택 항목의 stateDescription을 판정하지 않아.

## 141일차 — 갤러리 선택·삭제 B안(종이 도장형) (2026-11-23)

- 신규 `ui/gallery/GalleryDeleteDialogThumbnailsTest` **4건**(행동, production 순수 함수 `galleryDeleteDialogThumbnails` 직접): 삭제 확인창 썸네일이 선택한 엽서만 갤러리 순서로 고르는지, 4장 상한과 나머지 `+N` 수, 정확히 4장이면 나머지 0, 갤러리에 없는 id는 무시.
- 최종 로컬 `testDebugUnitTest assembleDebug` 성공. **1307/1307**, XML 140개, 실패·오류·skip 0. JVM source `@Test` 1307 / test 파일 139 / helper 1. 기존 선택 개수 문구 구조 검사(`GallerySelectionPageLockStructureTest`)는 그대로 통과. instrumentation 21건/8파일 무변경·미실행.
- 자동 보호 공백: 선택 카드 뒤 종이 덧댐·사진 종이색·24dp 잉크 도장의 실제 픽셀, 140ms 찍힘 모션과 움직임 줄이기 분기, 삭제 버튼·확인창 배치, 썸네일 실제 decode는 JVM에서 실행하지 않아. 실기기 QA 대상이야.

## 140일차 마지막 — 펀칭 뒤 편집 화면 진입 (2026-11-22)

- `StampPunchTimelineTest` 7→**8건**: 신규 1건이 펀칭 뒤 편집 대상 id 판정(`editablePostcardIdOrNull`: 1 이상만 편집 화면, 0·음수는 갤러리 복귀)을 확인하고, 복귀 게이트 테스트는 `Success`에 엽서 id를 담는 형태로 갱신(의미 불변).
- 최종 로컬 `testDebugUnitTest assembleDebug` 성공. **1303/1303**, XML 139개, 실패·오류·skip 0. JVM source `@Test` 1303 / test 파일 138 / helper 1. instrumentation 21건/8파일 무변경·미실행.
- 자동 보호 공백: 실제 `navigate("detail/$id") { popUpTo("camera") }` 전환, 편집 화면이 그 엽서를 여는 동작, 책상·매트 공간감 픽셀은 JVM에서 실행하지 않아. 근거는 실기기 QA(HANDOFF 140일차 마지막 절)야.

## 140일차 — 저장 성공 뒤 C안 우표 펀칭 (2026-11-22)

- 신규 `ui/camera/StampPunchTimelineTest` **7건**(행동, production 순수 함수 직접): 140일차 속도 조정 시간표 값(2,800·접촉 950·절단 1,050·상승 끝 1,800·들림 1,900–2,350·정착 2,800·높이 5)과 단계 순서, 하강이 접촉 직전에 감속하고 상승이 천천히 출발하는 곡선, 절단 전 종이 한 장·조각 정지, 절단 후 들림 전까지 조각 제자리·절단선 표시, 펀칭기 접촉·누름·화면 밖 상승 높이, 들림 구간과 종료 높이 유지, `SuccessExitGate`가 저장 성공에서만·같은 저장에 한 번만 복귀를 허락.
- 최종 로컬 `testDebugUnitTest assembleDebug` 성공(Gradle 9.9.1/Zulu 17). **1302/1302**, XML 139개, 실패·오류·skip 0. JVM source `@Test` 1302 / test 파일 138 / helper 1. 구조 검사 수 변화 없음. instrumentation 21건/8파일 무변경·미실행.
- 자동 보호 공백: Canvas 장면의 실제 픽셀(구멍·조각 일치, 2D 근사, 그림자), Compose 재생·`rememberSaveable` 이어 재생, 실제 `popBackStack` 1회, BackHandler, 움직임 줄이기 분기는 JVM에서 실행하지 않아. 이번 근거는 실기기 QA(HANDOFF 140일차 절)야.

## 136일차 — C2 얕은 천공 공통 윤곽 (2026-11-18)

- 신규 `StampPerforationTest` **6건**은 실제 production `traceStampPerforation`을 기록 sink로 실행해. HTML C2의 독립 수치 fixture, 다섯 크기의 깊이, 변당 15홈·동일 반지름 모서리, 원호 시작/끝 연결과 폐합, 네 변 회전 대칭, 38/60dp와 여러 밀도의 입구48%·연결부52%, 원호 샘플의 유한 좌표·종이 범위 안쪽을 확인해.
- 최종 로컬 `testDebugUnitTest assembleDebug assembleDebugAndroidTest` 성공(Gradle 9.8.2/Zulu 17). **1295/1295**, XML 138개, 실패·오류·skip 0. JVM source `@Test` 1295 / test 파일 137 / helper 1. 기존 1289에서 행동 검사 +6, 구조 검사 수는 변화 없어.
- instrumentation **21건/8파일 무변경**. 컴파일만 확인했고 실행하지 않았어. Android Path의 실제 rasterization, Compose clip/흰 여백, 실제 갤러리·카메라 halo·공유 결과와 작은 우표의 미감은 이 JVM 검사로 보호하지 않아. PC Java2D 비교도 Android golden이나 실기기 실행을 대신하지 않아.

## 133일차 — 인트로 날짜 필름과 실제 방문 기록 소인 (2026-11-15)

- 신규 `IntroFilmPlanTest` **22건**은 production 순수 함수(`planIntroFilm`·`introFilmPastVisit`·`introFilmLookupEpochDays`·`introFilmTimelineMs`)를 실행하는 행동 검사야.
  - 다음 날 한 칸 왼쪽 이동 + 손 도장, 첫 방문 타임라인 2300ms(+기록 도착), 같은 날 재실행 830ms·이동 없음.
  - 30일 공백은 30칸을 날짜 순서대로 모두 지나가고 이동 시간은 1872ms 상한, 400일 공백은 60칸 안전 상한 안에서 순서 유지.
  - 첫 실행(빈 칸에서 출발), 기기 날짜를 과거로 돌림(필름 역주행 없음·소인 찍힌 상태), 동작 줄이기(이동 없이 소인 찍힌 상태), 기록을 못 읽음(오늘 외 날짜·소인 없음).
  - 지난 칸 소인: 연속 방문, 중간 건너뛴 날은 빈 종이, 5·10·30일 공백에서 빠진 날은 절대 소인 없음, `visit_record` 직전 방문일은 표식이 없어도 소인, 첫 실행은 표식이 있어도 소인 없음, 같은 날은 표식만 따름, 표식 판별 불가(null)·기록 미도착은 소인 0, 날짜 역행 시 미래 직전 방문일은 방문으로 보지 않음, 무작위 300경우 "실제 기록 없는 지난 칸 소인 0", 조회 날짜가 날짜 있는 모든 지난 칸을 덮음, 손 타이밍 상수가 편집 화면 도장 손과 일치.
- 신규 `VisitPreviousDayTest` **5건**: 실제 `VisitRecordStorage`로 직전 방문일 전달(첫 실행 null, 다음 날, 30일 공백 뒤 실제 마지막 방문일, 같은 날 재실행)과 저장 파일에 직전 방문일을 쓰지 않음(형식 불변).
- 신규 `VisitHistoryLoadDaysTest` **5건**: 표식이 있는 날만 반환, history 폴더가 없으면 빈 집합이며 폴더를 만들지 않음, 경로가 폴더가 아니면 판별 불가(null), 조회가 표식을 만들거나 바꾸지 않음, 표식 이름의 폴더는 방문으로 세지 않음.
- `AppIntroVisitPostmarkStructureTest` **20→23건**(구조): 옛 로딩바 보존 검사 1건을 지우고 4건 추가 — 로딩바·퍼센트를 날짜 필름으로 교체, 필름 이동은 `graphicsLayer` 안 읽기 전용, 인트로는 자기 타임라인과 같은 180ms crossfade로만 끝남, 손은 이동하는 첫 방문 필름에서만 찍음. 기존 문구·33일차 회전·기념일 문구·방문 횟수·손 도장·진동 검사는 그대로 통과.
- 최종 로컬 `testDebugUnitTest assembleDebug assembleDebugAndroidTest` 성공(Gradle 9.8.2/Zulu 17). **1289/1289**, XML 137개, 실패·오류·skip 0. JVM source `@Test` 1289 / test 파일 136 / helper 1. 기존 1254에서 +35(행동 +32, 구조 +3), 구조 검사 265→268. instrumentation 21건/8파일 무변경이며 컴파일만 확인, 실행 안 했어.
- 중간 실패: 30일 이동 시간이 1871ms로 나온 float 버림은 production(`roundToInt()`로 수정)이야. 필름의 실제 화면 이동·손 접촉·진동·전환 체감 시간은 자동 검사 밖이라 실기기 감각 QA 영역이야.

## 132일차 — 랜덤 엽서 B안: 갤러리 흔들림과 기억의 부상 (2026-11-14)

- 신규 `GalleryRandomRevealMotionTest` **17건**은 production 함수를 실행하는 계산·상태·registry 검사야. 신규 문자열/구조 검사는 없어.
  - B안 이동·회전·크기 상한, 양 끝의 정확한 identity, 안정된 ID별 위상 차이.
  - 분리 시점의 실제 중심·회전·크기 일치, 분리/정착 경계 연속성, 화면 밖 출발·동일 결과, density 비례 변환.
  - 320/360/384/412 너비 × 380/460/640/760 높이와 90px 날짜 높이의 배치 계산.
  - 실제 visible key와 viewport 교차를 함께 보는 registry(지연 보관/precompose 카드 제외), 부분 노출 좌표 유지, dispose 후 제거.
  - 중복 시작 거부·시계 보존, 취소 후 초기화·동일 ID 재선택, 이전 session의 늦은 frame/source 갱신/cleanup 차단, 감소 모드의 중간 frame 없는 결과, 잘못된 시간 방어.
- 기존 `GalleryRandomPostcardOverlayTest` **7건 유지**: 날짜·시간대·선택 유지·빈 후보·랜덤 후보 검사 유지. 폐기된 손 크기/접촉점 검사 1건은 결과 크기·중앙 비율 검사로 대체했어. `GalleryShakeDetectorTest` 11건과 `GalleryCardPressFeelTest` 7건도 이번 실행에서 통과했어.
- 최종 로컬 `testDebugUnitTest assembleDebug assembleDebugAndroidTest` 성공(Gradle 9.8.2/Zulu 17). **1254/1254**, XML 134개, 실패·오류·skip 0. JVM source `@Test` 1254 / test 파일 133 / helper 1. 기존 1237에서 +17, 구조 검사 265 유지. instrumentation 21건/8파일 무변경이며 컴파일만 확인, 실행 안 했어.
- 중간 실패: offline Foojay plugin 캐시 미발견은 build infrastructure. 빌드 도중 source 보완으로 test compile이 새 메서드를 찾지 못한 실패는 입력 시점 불일치야. source 수정을 마친 뒤 전체 검증을 다시 실행해 해결했고 최종 production 상태로 APK를 다시 만들었어.
- **실기기 QA 완료 / 자동 검증 한계:** 사용자 승인 뒤 SM-S936N 업데이트 설치·설치 APK hash 일치를 확인했고, 사용자가 직접 확인한 뒤 “완전 만족스러워 기능 모두 정상적으로 작동해”라고 기본 흐름·감각 QA 완료를 보고했어. JVM 테스트가 실제 센서/Compose 입력/lifecycle 이벤트를 구동한 것은 아니야. 화면 밖 선택의 확정 재현·cold image 최악 조건·감소 설정·큰 글꼴·TalkBack·동시 입력의 모든 경합·대량 카드 정량 프레임 성능은 별도 근거가 없어 미검증으로 유지해. GitHub CI는 작성 시점 push/PR 전이야.

## 131일차 — 텍스트·라벨·테이프 손맛 (2026-11-13)

- 편집 화면의 텍스트 스티커·라벨 스티커·붙은 마스킹테이프에 재질별 들림·기울기·밀착을 더했어(`DecorationLiftFeel.kt` 신규, `DetailScreen.kt` 연결). 그리기 전용이고 제스처·저장·Undo·내보내기 코드는 그대로야. 130일차 사진 스티커 손맛(`PhotoStickerLiftFeel.kt`)은 손대지 않았어.
- 신규 2파일 14건 = 순수 계산 8 + 구조(소스 검사) 6.
  - `DecorationLiftFeelTest` 8건(계산): 세 재질 모두 쉬는 상태가 기존 그림과 같음, 재질별 완전 들림 수치(텍스트 1.03배·3dp / 라벨 1.025배·3dp / 테이프 1.015배·1.5dp와 그림자 거리·흐림·진하기), 재질 간 상대 성격(테이프 가장 낮고 옅음·라벨 그림자 가장 또렷·사진 스티커보다 모두 가벼움), 밀착 한 번 눌림과 하한, 애니메이션 감소 시 움직임 없이 그림자만, 잘못된 값은 쉬는 상태로, 속도 기울기 재질별 상한(±2°/±2°/±1.2°), 회전된 내용에서도 그림자가 화면 아래로 떨어지는 좌표 변환(역회전 검산).
  - `DecorationLiftStructureTest` 6건(구조): 들림 변환·그림자가 그리기 전용(레이아웃·터치 좌표 불변, 쉬는 상태는 그대로 그림), 추적기가 Initial pass에서 터치를 소비하지 않고 취소돼도 내려앉음, 손맛 파일이 ViewModel·저장·Undo·exporter·테이프 디코더를 건드리지 않음, 사진 스티커 손맛 연결 유지, exporter·렌더러·모델·테이프 부착 연출·ViewModel이 손맛을 모름, 세 도구 각각 들림 변환이 회전 `graphicsLayer`보다 바깥에 1회 연결되고 그림자가 내용에 연결.
- 기존 테스트 수정 없음. 최종 로컬 **1237/1237, XML 133개, 실패·오류 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. JVM `@Test` 1237개 / 테스트 파일 132개. 구조 검사 259→265개, instrumentation 21개/8파일 그대로이며 미실행. 첫 실행에서 구조 검사 1건이 실패했는데 원인은 테스트 자체(검사 구간에 다음 함수 설명 주석의 "graphicsLayer" 단어가 포함)였고 호출 형태 정규식으로 좁혔어 — production 결함 아님. 구조 검사 변형(일부러 깨뜨려 실패 확인)은 하지 않았어.
- **보호하지 않는 것:** 실제 손맛(시간·곡선), 실루엣 그림자의 실제 모양·흐림(Android 12 미만은 흐림 없이 더 옅은 실루엣), 터치 위치가 실제로 어긋나지 않는지, 빠른 재입력·탭 전환 중 취소, 두 손가락 회전·확대와의 공존, Undo 기록 시점의 실제 동작, 신규 테이프 부착 연출과의 공존 — 실기기 QA 대상이야.

## 130일차 B — 종이 손맛: 갤러리 엽서 누르기 · 사진 스티커 집기 B안 (2026-11-12)

- 갤러리 3열 그리드 엽서(`GalleryCardPressFeel.kt`)와 편집 화면 사진 스티커(`PhotoStickerLiftFeel.kt`)에 B안 눌림·들림을 더했어. 둘 다 그리기 전용이고 클릭·제스처 처리는 기존 코드 그대로야.
- 신규 3파일 20건 = 순수 계산 15 + 구조(소스 검사) 5.
  - `GalleryCardPressFeelTest` 7건(계산): 쉬는 상태가 기존 그림과 같음(크기 1·이동/기울기/그림자 0), 완전 눌림 0.97배·2dp, 누른 쪽 기울기 최대 2.5°, 집어 듦 1.03배·4dp·그림자, 범위 밖 입력 clamp, 카드 중심 기준 방향 정규화, 위치를 모르거나 크기가 0이면 기울기 없음.
  - `PhotoStickerLiftFeelTest` 8건(계산): 쉬는 상태가 기존과 같음, 들림 1.05배·4dp·그림자, 내려앉을 때 한 번 눌림(그림자·들림 없음), 애니메이션 감소 시 움직임 없이 그림자 표시만, 잘못된 값은 쉬는 상태로, 끄는 가로 속도 기울기 최대 ±3°, 속도 평활화와 시간 0 무시, 내려앉는 시점이 놓는 구간 안.
  - `PhotoStickerLiftStructureTest` 5건(구조): 들림 변환이 그리기 전용(`graphicsLayer` 아님 → 제스처 좌표 불변), 들림 추적기가 터치를 소비하지 않음, 손맛 파일이 편집·저장 상태를 쓰지 않음, exporter·저장 모델이 들림을 모름, DetailScreen이 기존 스티커 Box 둘레에 연결.
- 기존 테스트 수정 없음. 최종 로컬 **1223/1223, XML 131개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. JVM `@Test` 1223개 / 테스트 파일 130개 / helper 1개. 구조 검사 254→259개, instrumentation 21개/8파일 그대로이며 미실행. 첫 실행에서 구조 검사 1건이 실패했는데 원인은 테스트 자체(`awaitFirstDown(requireUnconsumed = false)`의 매개변수 이름이 "consume" 문자열 검사에 걸림)였고 `.consume…(` 호출 패턴 정규식으로 고쳤어 — production 결함 아님. 구조 검사 변형(일부러 깨뜨려 실패 확인)은 하지 않았어.
- **보호하지 않는 것:** 실제 손맛(시간·곡선), 그림자 모양(누끼 실루엣 그림자, Android 12 미만 생략), 터치 위치가 실제로 어긋나지 않는지, 120ms 뒤 상세 이동, 선택 모드 즉시 토글, 연못 모드·길게 누르기 공존, 애니메이션 끄기 설정의 실제 표시 — 130일차 실기기 QA(사용자 확인 "전부 괜찮아")가 근거야. 애니메이션 끄기 설정 실기기 확인은 하지 않았어.

## 129일차 — 미래 우체통 내부 A안 · 우편 서류함 (2026-11-11)

- `FutureMailboxScreen.kt`를 A안으로 바꿨어: 둥근 흰 카드·금색 Material 버튼·이모지 대신, 디오라마와 같은 달력 종이(가위 가장자리·옅은 그림자·테이프) 위 "도착했어 / 여행 중" 장, 묶음 하나 = 장부 한 줄(봉투 그림 · 날짜 · 오른쪽 민트 D-day 또는 잉크 테두리 "열어보기"). 진행률 숫자(%)는 없애고 점선 위 점·소인 진하기로만 둬. 데이터·ViewModel·개봉 로직은 그대로야. `GalleryFutureMailDiorama.kt`는 `calendarPaperSheet`(seed 인자 추가, 기본값 = 기존 seed)와 `PeekingPostcard`를 internal로 열기만 했어.
- 신규 `FutureMailboxPaperScreenTest` 11건 = 순수 로직 4 + 구조(소스 검사) 7.
  - 로직: `futureMailboxDateText`가 디오라마 문구 규칙을 따름 — 같은 해 "12월 24일", 다른 해 "2027년 1월 1일", 작년에 도착한 묶음(D-day 음수)도 연도 표시, 12월 31일 밤 기준 다음 날 새해 도착은 연도 표시. 올해 판정은 시계를 다시 읽지 않고 그룹의 D-day로 역산해.
  - 구조: 이모지·Material `Button(`·SunsetGold 없음, 진행률 숫자·"퍼센트"·"건" 없음과 "통" 사용, 개봉은 도착 장에서만 기존 `openArrivedGroup(group)` 1회·토스트 수집·뒤로가기 유지, 달력 종이는 이 파일에서 한 번만 inSampleSize로 줄여 decode하고 `imageResource` 미사용·봉투·원형 소인·엽서 그림 재사용, 버튼 48dp 최소 터치·민트 D-day, 빈 화면 안내 문구와 클릭 없음, B/C안 장식(그라디언트·투입구·선반) 없음.
- 기존 `FutureMailTimeBoundaryTest`(화면이 `group.daysLeft`만 읽음)·`GalleryFutureMailDioramaStructureTest`·`GalleryFutureMailDioramaTest`는 수정 없이 통과.
- 최종 로컬 **1203/1203, XML 128개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. JVM `@Test` 1203개 / 테스트 파일 127개 / helper 1개. 구조 검사 247→254개, instrumentation 21개/8파일 그대로이며 미실행. 구조 검사 변형(일부러 깨뜨려 실패 확인)은 하지 않았어.
- `futureMailShipSlotIndex`는 이제 production에서 쓰지 않고 `FutureMailLogicTest`만 검사해(삭제는 범위 밖이라 보류).
- **보호하지 않는 것:** 실제 종이·봉투·소인·엽서 겹침 배치, 큰 글꼴·좁은 화면에서 오른쪽 열이 아랫줄로 내려가는 실제 결과, 한국어 어절 줄바꿈(`LineBreak.Heading`) 실제 표시, 절반 해상도 종이의 선명도, 스크롤·뒤로가기·반복 진입, 실제 개봉 후 갤러리 복귀 — 실기기 QA 대기(129일차 HANDOFF).

## 127일차 — 기억 밀도 아래 미래 우체통 종이 B안 (2026-11-09)

- `GalleryFutureMailDiorama.kt`(신규)가 기억 밀도 그래프 아래 남은 칸에 미래 우체통 종이 한 장을 그려. 상태는 기존 `buildFutureMailGroups` 결과만으로 고르고(도착 우선 → 가장 가까운 여행 중 → 빈 우체통), 진행률은 읽지 않아. 남은 높이가 틈 24dp + 종이 + 닫힌 퀵셀렉트 손잡이 여유보다 작으면 종이를 아예 구성하지 않아.
- 신규 `GalleryFutureMailDioramaTest` 11건(순수 로직): 빈 목록=Empty, 여행 중은 가장 가까운 도착일·D-day를 그대로 쓰고 나머지 엽서 수를 셈, 1통이면 "외 N통" 없음, 도착이 여행 중보다 우선이며 가장 최근 도착일·여행 중 엽서 수, 진행률 값이 달라도 상태 동일, 날짜 문구(같은 해 "M월 d일"/다른 해 연도 포함), 상태별 본문·D-day·보조 문구·접근성 설명, 닫힌 손잡이 높이가 실제 퀵셀렉트 배치 함수에서 나옴(최대 간격이 가장 보수적), 표시 경계(필요 높이 정확히 일치 시 표시·0.5dp 부족 시 숨김·큰 글꼴 종이는 같은 칸에서 숨김).
- 신규 `GalleryFutureMailDioramaStructureTest` 6건(소스 검사): 진행률 미사용, 달력 종이·가장자리·그림자·테이프·봉투·원형 소인 재사용, 하나의 접근성 버튼(설명·Role.Button·"미래 우체통 열기"), BoxWithConstraints로 높이를 재 숨김(스크롤 없음), 그래프 월 숫자 뒤 weight 칸에 배치·기존 `onNavigateToFutureMailbox`만 사용, ViewModel이 우체통과 같은 Flow+자정 신호로 묶고 첫 값 전 null.
- 기존 `GalleryMemoryDensityStructureTest`·`GalleryPaperBackgroundStructureTest`·`VisitCalendarPaperPageStructureTest`·`GalleryViewSelectionStructureTest`는 수정 없이 통과.
- 최종 로컬 **1192/1192, XML 127개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. JVM `@Test` 1192개 / 테스트 파일 126개 / helper 1개. 구조 검사 241→247개, instrumentation 21개/8파일 그대로이며 미실행.
- **보호하지 않는 것:** 실제 그림 배치(봉투·소인·엽서 겹침), 눌림 느낌, 실제 기기 높이에서 표시/숨김 결과, 탭 후 실제 화면 이동, 큰 글꼴 줄바꿈, 달력 종이 중복 decode 메모리 — 실기기 QA(128일차 대기).

## 126일차 추가 — 기억 밀도 종이 질감 C안 (2026-11-08)

- `GalleryScreen.kt`에서 기존 종이 한 장을 배경과 기억 밀도에 전달해. 막대 안의 반복 ImageShader를 명도→잉크 alpha 필터와 작은 범위의 임시 레이어로 합성하고, 내부 사선만 22%로 낮추며 기존 윤곽·초과 +는 유지해. 별도 Bitmap 생성·복사, 자산 수정, 집계·높이·폭 변경은 없어.
- `GalleryMemoryDensityTest` 14→16건: 목업 C의 명도 표본(0/200/220/235/255)에서 alpha 상·하한과 잉크 RGB가 일치하는 순수 행렬 계산 1건, 높이 6/12/30/60/120dp의 획 경계와 외곽 3획·+ 2획이 내부 사선과 구분되는지 1건을 더했어. 실제 Android 필터 픽셀 출력 검사는 아니야.
- `GalleryMemoryDensityStructureTest` 7건 유지: 종이를 먼저 그리고 펜을 위에 그림, 0장 질감 없음, 고정 타일 배율, 내부 사선 22%, 종이 영역 clip과 canvas 복원, Bitmap 생성 금지, 이미지 전달을 기존 데이터·접근성 검사와 함께 검사해. `GalleryPaperBackgroundStructureTest` 5건 유지: 단일 로더에서 배경·밀도로 공유하는 구조로 기존 로딩 위치 검사를 바꿨어. 두 파일 모두 소스 검사야.
- 최종 로컬 **1175/1175, XML 125개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. JVM `@Test` 1175개 / 테스트 파일 124개 / helper 1개. 구조 검사 241개 그대로, instrumentation 21개/8파일 그대로이며 미실행.
- 임시 소스 사본으로 구조 검사 12건 정상 통과. 막대별 Bitmap 생성·0장 질감 생성·clip 제거·윤곽 흐리기 변형 4종은 각각 1건 실패했어. production을 변형하지 않았어.
- 사용자 SM-S936N QA 완료 답변과 실제 C안 화면을 확인했어. 보이는 빈 달·짧은 막대와 배경 조화, 정상 진입·페이지 전환·선택 잠금·잔상/깜빡임·재실행은 사용자 QA 근거야. 정확한 20/21장 이상 및 12개월 최대 높이 조합은 실제 데이터가 확보되지 않아 실기기 미검증이며 테스트 데이터 생성·삭제를 하지 않았어. 좁은 화면 320dp의 실제 기기 QA와 GPU 전용 성능 비교도 미검증이야.

## 126일차 — 선택 모드 월별 페이지 잠금 (2026-11-08)

- `HorizontalPager` 사용자 이동 조건을 `!isPondModeOn && !selectionMode`로 좁혔어. 선택 중에는 현재 페이지 변화도 감시해 월별로 즉시 복귀하며 선택 ID를 변경하지 않아. 페이지 점은 연못·선택 중 숨기고 예약 여백은 유지해.
- 기존 `GalleryPondPageLockStructureTest` 3건 중 사용자 스와이프·점 표시 검사를 연못 또는 선택 잠금으로 강화했어. 연못의 프로그램 이동 검사는 유지했어.
- 신규 `GallerySelectionPageLockStructureTest` 2건: 선택/현재 페이지를 함께 감시, 선택 중에만 월별 index로 즉시 이동, 이미 월별인 경우 불필요 이동 없음, 복귀 effect 안에서 선택 ID를 비우거나 변경하지 않음, 기존 선택 개수 표시 연결을 소스 문자열로 검사해. 모두 구조 검사이며 Compose 제스처 실행이 아니야.
- 최종 로컬 `testDebugUnitTest`: **1173 tests / XML 125개, 실패·오류·skip 0**. `assembleDebug`·`assembleDebugAndroidTest` 성공. JVM 소스 `@Test` 1173개 / 테스트 파일 124개 / helper 1개. 구조 검사 239→241개. instrumentation 소스 21개/8파일 그대로이며 미실행.
- 안전한 회귀 확인: production 원본은 그대로 두고 임시 폴더의 소스 사본으로 구조 검사 5건을 직접 실행했어. 정상 사본 5/5, 선택 스와이프 guard 제거·현재 페이지 감시 제거·월별 복귀를 선택 비우기로 교체한 사본은 각각 실패했어. 실제 제스처·진행 중 스와이프 경합·접근성 낭독·문구 잘림은 자동 보장하지 않아. 실기기 QA 상태는 HANDOFF 126일차 절을 확인해.

## 125일차 — 세부 편집 상단바 B안 · 크게 보기 제거 · 내보내기 연타 방지 (2026-11-07)

- 공유·파일 내보내기를 케밥 메뉴에서 상단바 IconButton으로 옮기고, 크게 보기(`isFocusPreviewMode`)를 지우고, 내보내기 완료 창 바깥 탭 dismiss를 끄고, 앞·뒷면 내보내기를 `ExportState.Idle`에서만 시작하게 했어. 새 파일 없이 기존 구조 테스트 2개를 고치고 3건을 더했어(모두 구조 검사).
- `PostcardFrontExportRoutingStructureTest` 11→13건: 메뉴 항목을 찾던 helper가 이제 `contentDescription = "공유"`·`"파일 내보내기"` 바로 앞 `IconButton(`부터 잘라 같은 순서 검사(뒷면 분기 → 미측정 안내 → 공통 조립 진입점, 뒷면 플래그)를 그대로 해. 설명은 파일에 한 곳만 있어야 해. 신규 `topBarButtonsKeepTheMenuGuardAndProgressState`(두 버튼의 `enabled = controlsEnabled`, 기존 진행 상태 읽기, 18dp 진행 표시), 신규 `exportsStartOnlyFromIdle`(앞·뒷면 내보내기의 Idle 조건, 공유의 기존 Idle 조건).
- `SaveErrorDialogStructureTest` 8→9건: 종료 앵커를 크게 보기 조건이 빠진 `if (postcard != null) {`로 바꿨어(같은 위치, 하단 도크 시작점). 공통 컴포넌트 검사는 "DialogProperties 오버라이드 없음"에서 "바깥 탭 설정만 넘기고 기본값 true, 뒤로가기 dismiss 미변경"으로 바뀌었어(사용자가 승인한 동작 변경). 신규 `onlyExportSuccessDialogIgnoresOutsideTap`(내보내기 완료 창만 끄고 오류 창 3개는 기존 유지).
- 변형 확인: 공유 버튼의 `enabled = controlsEnabled`를 `true`로 바꾸면 새 검사가 실패하는 것을 확인하고 해시 일치로 원복했어. 나머지 새 검사는 단순 문자열 포함 검사라 변형 실행은 하지 않았어.
- 최종 로컬 `testDebugUnitTest` 결과는 **1171 tests / XML 124개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. 소스는 JVM `@Test` 1171개 / 테스트 파일 123개 / helper 1개, 구조 검사 236→239개. instrumentation 소스는 21건/8파일 그대로이고 실행하지 않았어.
- 자동 보호 공백: 상단바 배치·아이콘 모양·터치 영역, 진행 표시의 실제 표시, 완료 창이 실제로 바깥 탭에 닫히지 않는지, 창이 그려지기 전 틈의 연타, 크게 보기 제거 뒤 뒤로가기·조준 취소의 실제 동작은 JVM에서 실행하지 않아. 이번엔 실기기 QA(HANDOFF 125일차 절)가 근거야. `paneTitle` 낭독은 자동·수동 모두 미확인이야.

## 124일차 — 삭제 후 초안 재생성 차단 · 슬라이더 옛 값 저장 수정 (2026-11-06)

- 엽서 삭제 중·삭제 후의 늦은 초안 저장을 막는 `DraftDeletionGate`를 추가하고, `EditorPercentSlider`가 값 변화 없는 탭에서 지난 드래그 값을 저장하던 문제를 고쳤어. 최종 안전 감사에서 찾은 삭제 취소 회귀도 같은 작업에서 고쳤어. 새 파일 2개 32건을 추가했고 기존 다른 테스트는 고치지 않았어.
- `DraftDeletionGateTest` 28건(혼합: 행동 24 + 구조 4). 행동 24건은 production 게이트·`saveDraftAtomically`·`deletePostcardDatabaseFirst`·`cleanupPostcardOwnedAssets`를 TemporaryFolder 실제 파일로 실행하고, DB 행 삭제만 람다로 대신해. 이 중 2건은 위험 재현이라 통과가 정상이야(게이트 없이 늦게 쓰면 초안이 되살아남, 삭제를 화면 범위에서 실행하면 화면이 닫힐 때 엽서는 남고 마지막 편집은 사라짐). 나머지는 편집 없는 삭제, 자동저장 직후 삭제, 닫힌 뒤 도착한 저장, 실행 중 저장이 끝난 뒤 삭제, 삭제 중 도착한 저장, 삭제 완료 뒤 flush, DB 실패 시 초안 유지·재저장, 실패한 삭제를 기다린 저장, 취소, 예상 밖 오류, 정상 연속 저장, 다른 엽서 저장·복원이야. 삭제 취소 회귀 쪽은 화면 범위를 취소해도 앱 범위 삭제가 끝나 초안이 남지 않음, 화면이 닫힌 뒤 DB가 실패하면 마지막 편집 복구, 행 삭제 성공 시 복구 안 함, 행 삭제 뒤 예외면 재저장 없이 닫아 둠, 불확실 뒤 재시도, 살아 있는 coroutine의 내부 취소(삭제·복구 단계), 호출자 취소 전파, 복구 실패 보고와 재시도, 복구가 잠금 밖에서 문이 열린 뒤 실행됨을 실행으로 확인해. 구조 4건은 같은 잠금 공유, 파일 접근 전 게이트 검사, 삭제 전 닫기·`exitSaveScope`의 메인 스레드 실행·조건부 즉시 복구, 삭제 중 시스템 뒤로가기 무시를 고정해(`DetailViewModel.kt`·`DetailScreen.kt` 소스).
- 삭제 취소 회귀의 실제 연결(`exitSaveScope`)은 ViewModel을 만들 수 없어 구조 테스트만 고정해. 행동 테스트는 분리한 범위 두 개로 같은 순서를 실행한 것이고 실제 ViewModel·Android 생명주기가 아니야.
- `EditorPercentSliderConfirmTest` 4건(혼합: production 판정 함수 3 + 구조 1): 되돌리기 뒤 값 변화 없는 탭, 값이 바뀐 드래그, 시작 값으로 돌아온 드래그, 완료 콜백 연결. 값 변화 없을 때 완료 콜백만 불린다는 전제는 Material3 1.4.0 소스를 읽어 확인했고 실행으로 검증하지 않았어.
- `PendingStyleSaveCoverageStructureTest`는 코드 수정 없이 새 `postcardDeleteJob`도 검사 대상으로 삼아.
- 코드를 일부러 망가뜨린 변형은 두 차례 확인했어. 회귀 보완 뒤 21가지(ViewModel·화면 8: 옛 `viewModelScope`, 메인 스레드 제거, 복구를 예약으로 되돌림, 복구 조건 제거, 닫기 제거, 예약 취소 제거, 삭제 Job 대기 제거, 삭제 중 뒤로가기 허용 / 게이트 13: 복구 제거, 행 삭제 후 복구, 불확실 복구, 불확실 재개방, 삭제 단계 내부 취소 재던짐, 복구 단계 내부 취소 재던짐, 호출자 취소 삼킴, 복구 실패 재던짐, 복구 전 문 안 열림, 닫힘 무시, 삭제 잠금 제거, 성공 뒤 열림, 모든 엽서 차단)가 변형 없는 상태 통과 뒤 모두 실패로 잡혔고 해시 일치로 원복했어. ViewModel·화면 8건은 구조 테스트만 잡아내. 보완 전 15가지(게이트 6: 닫힘 무시, 저장 잠금 제거, 삭제 잠금 제거, 다시 안 열림, 성공 뒤 열림, 모든 엽서 차단 / ViewModel 5: 닫기 제거, 예약 취소 제거, 다시 예약 제거, 삭제 Job 대기 제거, 게이트 우회 / 슬라이더 4: 항상 드래그 값, 항상 현재 값, 콜백의 옛 값 직접 저장, 판정 전 플래그 해제)도 모두 잡혔어. 이 가운데 슬라이더 4건과 저장 잠금 제거·다시 안 열림은 해당 코드가 바뀌지 않아 다시 돌리지 않았고, 슬라이더 콜백 2건은 구조 테스트만 잡아내.
- 최종 로컬 `testDebugUnitTest` 결과는 **1168 tests / XML 124개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. 소스는 JVM `@Test` 1168개 / 테스트 파일 123개 / helper 1개, 구조 검사 231→236개. instrumentation 소스는 21건/8파일 그대로이고 실행하지 않았어.
- 자동 보호 공백: JVM에서 실제 `DetailViewModel`을 만들 수 없어 900ms 예약, `ON_STOP`, 실제 `exitSaveScope`와 메인 스레드 실행, ViewModel 정리 타이밍, 실제 시스템 뒤로가기는 실행하지 않았고 게이트 동작과 구조 검사의 조합으로만 보호돼. Compose 터치도 실행하지 않아. 스타일 저장 11쌍의 실제 저장 함수를 실행하는 테스트는 여전히 없고, `StyleSaveRaceTest`의 복원 테스트는 미리보기 없이 저장해 실제 슬라이더·제스처 호출 순서와 달라.

## 123일차 — 공유·갤러리 앞면 오버레이 조립 통합 (2026-11-05)

- 공유와 파일 내보내기가 각자 조립하던 앞면 오버레이 5종을 `createFrontOverlaysForExport`와 `PostcardImageExporter.FrontOverlays`로 모으고, 이미지 생성·출력·해제 순서를 `renderThenOutput`으로 모았어. 픽셀을 그리는 `createPostcardBitmap`과 `draw*`는 바꾸지 않았어. 새 파일 3개 30건을 추가했고 기존 테스트는 고치지 않았어.
- `PostcardFrontOverlaysAssemblyTest` 13건(production 직접): 꾸미기 없음, 회전·크기·색·투명도가 든 도장·글·테이프·라벨, 겹친 요소의 목록 순서, 가장자리 배치(도장만 걸침), 미측정 시 도장·테이프 대체 크기와 글·라벨 건너뛰기, 위치 없음의 가운데 배치, 엽서 미측정, 글·라벨 기준 글자 크기 구분, 도장 최소 노출 값, 촬영 시각 전달. 이 중 11건은 리팩터링 전 개별 함수 호출로 같은 기대값을 먼저 통과시켰어(뒤에 추가한 2건은 새 함수 기준).
- `PostcardFrontRenderLifecycleTest` 6건(production 직접, Bitmap 대신 문자열): 출력 뒤 해제 1회, 출력 실패·OOM·취소에도 해제하고 원래 오류 유지, 생성 실패면 출력·해제 없음, 해제 실패 전달. 실제 `Bitmap.recycle` 호출은 실행하지 않아.
- `PostcardFrontExportRoutingStructureTest` 11건(구조, `DetailScreen.kt`·`DetailViewModel.kt`·`PostcardImageExporter.kt` 소스): 종류별 조립 호출이 공통 함수 안 한 곳, 사진 스티커 인자 연결(Uri 때문에 행동 테스트 불가), 화면 값 19개 연결, 두 메뉴의 뒷면 분기·미측정 안내 순서와 공통 진입점, 뒷면 플래그, ViewModel의 상태·오류 문구 분리와 낙서 읽는 시점, 렌더 호출 1곳과 경로별 출력 함수, 렌더 인자 연결, recycle 연결, 2048·PNG 100·파일 위치, 레이어 순서.
- 코드를 일부러 망가뜨린 15가지 변형(글·라벨 기준 크기 바꿈, 라벨 누락, 촬영 시각 누락, 테이프 가로세로 바꿈, 도장 최소 노출 무시, 스티커 기준 크기 바꿈, 스티커 크기 누락, 공유 메뉴 촬영 시각 누락, 뒷면 플래그 뒤집기, 공유 낙서 누락, 라벨 렌더 전달 누락, 실패 시 해제 누락, recycle 제거, 도장·글 레이어 교체, PNG 품질 변경)이 변형 없는 상태 통과 뒤 모두 해당 테스트 실패로 잡힌 것을 확인하고 해시 일치로 원복했어. 첫 실행은 새 테스트 입력값 오류로 무효 처리하고 고친 뒤 다시 돌렸어.
- 최종 로컬 `testDebugUnitTest` 결과는 **1136 tests / XML 122개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. 소스는 JVM `@Test` 1136개 / 테스트 파일 121개 / helper 1개, 구조 검사 220→231개. instrumentation 소스는 21건/8파일 그대로이고 실행하지 않았어.
- 자동 보호 공백: JVM에는 Robolectric이 없어 실제 픽셀을 비교하지 못했어. 사진 스티커의 조립 결과값, 실제 메뉴 터치, 저장·공유 파일 결과, Bitmap 해제 실행은 실기기 QA 대상이야. 구조 검사는 소스 연결만 고정해.

## 122일차 — 꾸미기 5종 되돌리기 기록 통합 (2026-11-04)

- 도장·텍스트 스티커·마스킹테이프·라벨 스티커·낙서가 각자 들고 있던 되돌리기·다시하기 기록을 순수 클래스 `DecorationEditHistory<S>`로 옮겼어. 행동을 바꾸지 않는 리팩터링이고, 새 파일 3개 44건을 추가했어. 기존 테스트는 고치지 않았어.
- `DecorationEditHistoryTest` 19건(production 직접): 빈 기록, 연속 되돌리기·다시하기, 되돌린 뒤 새 편집, 상한 경계와 가장 오래된 기록 버림, 상한 1, 초기화와 재사용, 참조 판정 순서, 복사본 독립성, 잘못된 상한. 옛 구현을 옮긴 비교 기준과 무작위 편집 2만 단계×상한 4종을 한 단계씩 비교하고, 기록이 밀려날 때 다시하기가 비어 있다는 전제와 합계가 상한을 넘지 않는 것도 함께 확인해.
- `DecorationKindHistoryBehaviorTest` 15건(혼합: replica 12 + production 직접 3): 실제 항목 타입과 실제 상한 상수를 쓰는 ViewModel 연결 replica로 5종의 복원 순서, 빈 기록에서 자동저장 없음, 버튼 상태, 상한 초과, 선택 복원(낙서는 선택 없음), 종류별 독립성, 완료 저장 뒤 기록 초기화를 검사해. 직접 검사 3건은 상한 50, 항목 타입에 setter 없음, 테이프 참조 판정 순서야.
- `DecorationEditHistoryWiringStructureTest` 10건(구조, `DetailViewModel.kt` 소스): 5종의 옛 스택 제거와 각자 상한으로 생성, 공개 함수·버튼 흐름 이름 유지, 복원 필드, 되돌리기·다시하기·기록·초기화의 호출 순서, 테이프 사진 정리 호출 자리(다른 4종에는 없음), 사진 스티커·사진 위치 기록이 범위 밖으로 남아 있음. 실제 터치·버튼 동작은 검증하지 않아.
- 코드를 일부러 망가뜨린 11가지 변형(다시하기 미정리, 상한 미적용, 최근 기록 삭제, 밀려남 미통지, 되돌리기 시 현재 상태 누락, 초기화 누락, 참조 순서 뒤집기, 낙서 자동저장 누락, 테이프 정리 누락, 상한 변경, 도장 선택 복원 누락)이 모두 테스트 실패로 잡힌 것을 확인한 뒤 해시 일치로 원복했어. 낙서 자동저장·테이프 정리·도장 선택 복원 누락은 구조 테스트만 잡아내.
- 최종 로컬 `testDebugUnitTest` 결과는 **1106 tests / XML 119개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. 소스는 JVM `@Test` 1106개 / 테스트 파일 118개 / helper 1개, 구조 검사 210→220개, 명시적 Fake/replica 최소 29→41개, 핵심 DetailViewModel replica 26→38개. instrumentation 소스는 21건/8파일 그대로이고 실행하지 않았어.
- 자동 보호 공백: ViewModel은 순수 JUnit에서 만들 수 없어 실제 ViewModel의 되돌리기 실행은 replica와 구조 검사의 조합으로만 보호돼. 실제 버튼·제스처, 초안 자동저장 실행, 테이프 사진 실제 삭제는 실기기 QA 대상이야. 사진 스티커 기록과 사진 위치·크기 기록은 이번 테스트 대상이 아니야.

## 121일차 — 완료 저장 무결성(준비 → 한 번에 교체) (2026-11-03)

- 완료 저장이 꾸미기 여섯 종을 종류마다 곧바로 교체해, 중간 종류가 실패하면 앞 종류만 새 내용이 되던 부분 저장 위험과, 확정 누끼(`sticker_bgs/<엽서>/<id>.png`)를 상태 파일 저장 전에 제자리 덮어쓰던 위험을 `ConfirmedEditTransaction`(모두 임시 파일로 준비 → 전부 준비되면 rename으로 교체)으로 막았어. 새 파일 2개 21건 추가, 기존 `StickerStorageLifecycleStructureTest` 1건은 호출 문자열만 새 시그니처로 바꿨어(수·의미 불변).
- `ConfirmedEditTransactionTest` 16건(production 직접, TemporaryFolder, 파일 내용·SHA-256 비교): 재현 2건(예전 방식 그대로 실제 `writeTextAtomically`를 여섯 번 부르면 세 번째 실패 때 앞·뒤 종류가 새 내용이 됨, `copyTo(overwrite)`가 확정 누끼를 바로 바꿈 — 위험 기록용으로 통과가 정상), 첫/중간/마지막 준비 실패 시 여섯 파일 모두 기존 해시 유지·임시 파일 0, 전부 준비 후 교체·새 엽서 생성, 실패 후 재시도 최종 일치, 중단으로 남은 `.tmp` 덮어쓰기, 누끼 준비가 교체 전까지 기존 확정 누끼를 바꾸지 않음·교체 후 원본 바이트·원본(캐시) 보존·원본 없음 실패, 교체 단계 실패 결과 구분(첫 교체 실패 = 아무것도 안 바뀜, 비어 있지 않은 폴더로 실제 rename 실패 = 일부 교체 `PARTIALLY_COMMITTED`, 교체 함수 예외), 같은 대상 두 번 준비.
- `ConfirmSaveTransactionStructureTest` 5건(구조, `DetailViewModel.kt` 소스): 여섯 종이 한 트랜잭션에 순서대로 준비되고 교체는 한 번, 교체 성공 뒤에만 `NonCancellable` 초안 삭제, 준비 중 예외는 버리고 실패로 셈(취소는 버리고 다시 던짐), 화면 스티커 목록·캐시 누끼 정리는 교체 성공 분기 안, `writeTextAtomically` 직접 호출 없음, 누끼 준비 함수가 원본을 지우지 않음.
- 최종 로컬 `testDebugUnitTest` 결과는 **1062 tests / XML 116개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. 소스는 JVM `@Test` 1062개 / 테스트 파일 115개 / helper 1개, 구조 검사 205→210개. instrumentation 소스는 21건/8파일 그대로이고 실행하지 않았어.
- 자동 보호 공백: ViewModel은 순수 JUnit에서 만들 수 없어 실제 완료 버튼 경로(여섯 종 준비→교체→초안 삭제→기준선 이동)는 구조 검사와 트랜잭션 단위 테스트의 조합으로만 보호돼. 프로세스 강제 종료(교체 도중·교체 직후)는 자동 재현하지 않았고 코드 분석 범위야. 실제 기기 저장은 실기기 QA 대상이야.

## 120일차 — 확정 사진 스티커 파일 보호 · D 진단 정확도 (2026-11-01)

- 저장 전 정리(sweep)가 확정 기준선을 참조로 보지 않아, 확정 스티커를 지우고 undo 기록(상한 30)이 밀려나면 완료 저장 전에도 그 누끼·원본이 지워질 수 있던 경로를 막았어. D 진단은 앱 복원 규칙(id로 대신 찾는 확정 누끼)과 판정 보류, 살아 있는 엽서의 원본 진단을 더했어. 새 파일 1개 11건 + 기존 파일 6건, 총 17건 추가.
- `ConfirmedStickerAssetProtectionTest` 11건(혼합 파일: 행동 8 + 구조 3): production 순수 판정 `isStickerFileReferenced`와 실제 `STICKER_HISTORY_LIMIT`를 쓰는 DetailViewModel 이력 replica로 삭제→undo, 삭제→undo 상한 초과, 이력 없이 기준선만 남은 재진입, 삭제→완료 저장 성공(정리됨), 삭제→저장 실패(보존), 삭제·undo·redo 반복, 원본 공유를 검사해. 기준선을 빼면 같은 조작에서 확정 파일이 지워지는 것도 1건으로 고정해(위험 재현). 구조 3건(`DetailViewModel.kt` 소스): sweep 판정이 기준선을 넘김, 원본 정리 두 경로가 기준선을 남는 쪽에 넣음, 진입 시 기준선이 화면 상태보다 먼저 채워지고 완료 저장 성공 안에서만 옮겨 감.
- `StickerAssetDiagnosticsTest` +6건(9→15, production 직접, TemporaryFolder): 배경제거가 켜진 줄의 누끼 URI가 `~`·없는 파일·`content://`이면 id 누끼를 참조로 침, 다른 실제 파일을 가리키면 id 누끼는 판정 보류, 배경제거를 끈 줄의 옛 누끼는 판정 보류, 읽지 못하거나 앱이 못 읽는 상태 줄이 있으면 그 엽서 누끼와 전역 캐시·원본을 판정 보류, 읽지 못한 초안의 초안 누끼는 판정 보류, 새 범주 `unreferencedStickerOriginal`(공유·초안 원본 보존, `content://` 원본 무시, Room에 없는 엽서 폴더는 `OrphanFileDiagnostics` 몫). 모든 경우 파일을 지우지 않음.
- 최종 로컬 `testDebugUnitTest` 결과는 **1041 tests / XML 114개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. 소스는 JVM `@Test` 1041개 / 테스트 파일 113개 / helper 1개, 구조 검사 202→205개, 핵심 DetailViewModel replica 25→26개. instrumentation 소스는 21건/8파일 그대로이고 실행하지 않았어.
- 자동 보호 공백: replica는 ViewModel 이력 규칙을 옮긴 모형이라 실제 Compose 삭제 버튼·undo 버튼 경로와 실제 파일 삭제는 실기기 QA 대상이야. D는 앱 화면에 연결되지 않아 실제 기기 데이터에서는 실행하지 않았어.

## 119일차 — 사진 스티커 저장 생애주기 안정화 (2026-10-30)

- 스티커 단위 잔여 파일 진단, 완료 저장 뒤 무변경 초안 재생성 방지, 빠진 스티커의 확정 누끼 정리, 초안으로 옮겨 적은 캐시 누끼 정리를 넣고 새 파일 3개 21건을 추가했어.
- `StickerAssetDiagnosticsTest` 9건(production 직접, TemporaryFolder): 살아 있는 엽서 안에서 확정 상태·초안이 가리키지 않는 `sticker_bgs`·`draft_sticker_bgs`·`cache/photo_stickers` 파일만 후보로 보고, Room에 없는 엽서 폴더는 기존 `OrphanFileDiagnostics` 몫으로 남김. 초안을 확정 상태와 비교해 같음(누끼는 경로 대신 파일 내용)·편집 있음(위치·다시 딴 누끼·새 도장)·읽기 실패로 구분. 모든 경우 파일을 지우지 않음.
- `ConfirmedStickerBackgroundCleanupTest` 5건(production 직접): 이전 확정 목록에 있었고 남길 id가 아닌 스티커의 `<id>.png`만 지움. 남길 id(undo 포함)·이전 목록에 없던 예전 잔여물·다른 파일·다른 엽서 폴더·UUID가 아닌 id·`../` 경로는 건드리지 않음. 상태 파일을 못 읽으면 null(아무것도 안 지움).
- `StickerStorageLifecycleStructureTest` 7건(혼합 파일: 행동 1 + 구조 6, `DetailViewModel.kt` 소스): `hasUnpersistedDraftEdits` 판정, 자동저장 예약마다 편집 세대 증가, `flushDraftNow`가 편집 없으면 쓰지 않음, 초안을 실제로 쓴 경우에만 반영 세대 갱신·승격한 캐시 기억, 진입·"원래대로"의 세대 초기화, 완료 저장 성공 경로 순서(이전 확정 id 읽기 → 저장 → 초안 삭제 → 기준선 이동 → 캐시를 정리 후보로 → 이력 정리 → 남길 id 계산 → 확정 누끼 정리), 정리 호출은 완료 저장 한 곳뿐.
- 최종 로컬 `testDebugUnitTest` 결과는 **1024 tests / XML 113개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. 소스는 JVM `@Test` 1024개 / 테스트 파일 112개 / helper 1개, 구조 검사 196→202개. instrumentation 소스는 21건/8파일 그대로이고 실행하지 않았어.
- 자동 보호 공백: 실제 ON_STOP·navigation 순서, 화면 이탈 직후 정리 Job 취소 여부, 실제 기기의 파일 수 변화, 초안 복원 알림 표시 여부는 JVM으로 확인할 수 없어 실기기 QA 대상이야.

## 115일차 — 엽서 앞↔뒤 전환 종이 날개 · 800ms (2026-10-26)

- 기존 대각선 clip 전환에 접힘선 반사 종이 날개를 더하고 시간을 1100→800ms로 줄였어. 새 파일 `PostcardFlipFoldTest` 5건을 추가했어(혼합 파일: 행동 3 + 구조 2).
- 행동 3건: 실제 production `reflectAcrossCrease`가 접힘선 위 점을 고정하고 두 번 반사하면 원점으로 돌아옴, `Matrix.setCreaseReflection`이 같은 반사를 만듦, 전반부엔 들린 모서리 끝이 엽서 안·남은 면 쪽에 놓임.
- 구조 2건(`DetailScreen.kt` 소스): 앞/뒤 두 면이 각자 넘어갈 때만 날개를 그리고 날개 종이색이 반대 면(뒷면 `PaperSurface` / 앞면 배경색)임, 날개가 live 콘텐츠 반사 replay + 엽서 사각형 clip임, keyframes가 `POSTCARD_FLIP_DURATION_MS`를 쓰고 `isFlipAnimating` 중 재입력 무시·버튼 비활성화가 유지됨.
- 최종 로컬 `testDebugUnitTest` 결과는 **1003 tests / XML 110개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. 소스는 JVM `@Test` 1003개 / 테스트 파일 109개 / helper 1개, 구조 검사 194→196개. instrumentation 소스는 21건/8파일 그대로이고 실행하지 않았어. CI 미실행.
- 자동 보호 공백: 실제 Compose에서 날개 반사·종이색 덮개·그림자의 모양과 800ms 감각, 사진·텍스트가 있는 엽서의 replay 비용/끊김, 화면 이탈·재진입 중 실제 동작 — 실기기 QA 대상이고, 사용자가 SM-S936N에서 부드러움·연타·재진입·잔상 문제없음을 확인했어(프레임 시간은 미측정).
- 같은 날 QA 후속으로 정지 화면 dog-ear 힌트(`drawIdleCornerFoldHint`)를 제거했고, 구조 테스트 `flipUsesTheSharedDuration…`에 힌트 부재 단언을 더했어(테스트 수 1003 그대로, 재실행 통과).

## 114일차 — 방문 달력 A안 Page Curl · 650ms (2026-10-25)

- 사용자 목업 확인 뒤 A안 삼각형 접힘과 650ms 앱 적용을 승인받았어. 최종 연속 입력 정책은 **현재 장 완료 → 마지막 요청 월로 한 번 더 이동**이야. 무제한 대기열과 진행 중 방향 변경은 없어.
- `VisitCalendarPageCurlTest` 6건을 추가했어. 실제 production `VisitCalendarPagingState`로 연타 100회 합치기, 진행 중 방향/목적지 고정, 목적지와 최종 요청이 같을 때 추가 전환 생략, 절대 월 선택·오늘 요청·연도 경계를 검사해. 실제 `VisitCalendarPageFold`로 0~100% 양방향 앞/뒤 영역의 합·유한 좌표·밀도 배율·미측정 크기도 검사해.
- `VisitCalendarTest` 55건은 개수 그대로야. 폐기한 윗변 회전의 월별 z-order/alpha 검사 3건을, 시작 아랫모서리·시작/완료 시 장 잔존 방지·반사 전후 인쇄 거리 보존/역변환 검사 3건으로 교체했어. 날짜·TODAY·방문·봉투 관련 계산 검사는 유지해.
- `VisitCalendarPaperPageStructureTest` 13건도 개수 그대로야. 종이 decode 1회, 한 장 전체 렌더링, 고정 화살표/터치/접근성, 오늘 펜 원, 봉투 UI 보호는 유지하고, 이전 `rotationX` 강제 조건을 새 앞면/뒷면 clip·전체 인쇄 replay·진행 중 장 고정·진행률의 draw 단계 읽기로 교체했어. 구조 검사는 실제 Compose 렌더링이나 프레임 성능 검사가 아니야.
- 최종 로컬 `testDebugUnitTest` 결과는 **998 tests / XML 109개, 실패·오류·skip 0**이고 `assembleDebug`도 성공했어. 소스는 JVM `@Test` 998개 / 테스트 파일 108개 / helper 1개야(111일차 대비 +6건/+1파일, 구조 검사 수 194개는 그대로). instrumentation 소스는 **21건/8파일 그대로**이고 이번에는 컴파일·실행 모두 미실행이야. 새 GitHub Actions CI도 미실행이야. 이후 사용자가 **실기기 확인 완료**를 직접 알려 줬어. 감각 QA의 사용자 확인 근거로 기록하며 Codex의 설치·기기 측정이나 세부 시나리오 전수 완료를 뜻하지 않아.
- 자동 보호 공백: 실제 글자·질감의 clip/반사 결과, 최종 그림자·속도 감각, 화면 이탈/복원 중 실제 Compose 동작, 빠른 조작의 터치 반응, 자정의 실제 TODAY 갱신, 장시간 메모리/GPU 비용. 기존 과거 월 비동기 로딩 전 빈 방문 표시는 유지되며 잘못된 월의 방문 집합으로 대체하지 않아.

## 111일차 — 봉투 picker 반영, 파우치 A안 유지 (2026-10-22)

- 사용자 승인 범위에서 연도·월 선택의 자투리 배경을 공통 봉투 PNG로 교체하고, 숫자를 기존 글꼴로 상단 배치했어. picker의 현재 원만 제거했으며 청록 현재/진한 선택 우선순위는 유지해. 실제 날짜 달력의 오늘 펜 원·민트 출석·날짜/방문 계산은 변경하지 않았어.
- `VisitCalendarTest`는 53→55건이야. 폐기된 picker 원 판정 1건과 자투리 crop/seed 2건 대신, 전체 이미지 Fit·좁은/미측정 크기 3건과 실제 PNG alpha/여백/해상도·decode 예산 2건을 검사해. 기존 날짜·범위·선택 우선순위·오늘 원·출석 함수 검사는 유지해.
- `VisitCalendarPaperPageStructureTest` 13건 중 기존 자투리 검사를, 단일 봉투 decode·연도/월 공유·셀 높이/터치·상단 정렬·기본 글꼴·현재 원 제거·잉크 우선순위·추가 bitmap 생성 방지로 바꿨어. 카드/별도 판/테두리 금지와 실제 날짜 원 보호 의미는 유지해.
- 파우치 production은 무변경. 통 저장 13 + 조준 재사용 7 + 통 wiring 11건과 위 달력 68건, **관련 JVM 99건 통과**. 이어 **전체 JVM XML108개 / 992 tests, 실패·오류·skip0**, `assembleDebug`, `assembleDebugAndroidTest` 성공. 로컬 Gradle9.4.1/JBR21에서 실행했고, 격리 환경의 foojay 해석 실패는 사용자 환경 권한 실행으로 해소했어. 빌드/dependency 설정은 바꾸지 않았어.
- 현재 소스 실측은 JVM `@Test`992개 / 테스트 파일107개 / helper1개, instrumentation `@Test`21개 / 8파일이야. 구조 검사 수194개는 그대로야. instrumentation은 **컴파일만** 했고 실제 실행0회, CONDITIONAL/FORBIDDEN은 기존대로 실행 불가야.
- 자동검증과 별도로 111일차 SM-S936N(450dpi,font_scale0.9)에 서명 확인 뒤 데이터 보존 설치했어. 앱 실행·관찰 구간 오류 없음과 설치 전후74개 파일 메타데이터/DB5개 해시·UID/최초 설치 시각 유지를 확인했어. 사용자는 달력 외형/이동/기존 날짜 표시,통 목록·원본/누끼·선택/해제·월/연도 선택창 복귀·흔들림,새 QA 엽서 재사용·저장·재진입을 각각 모두 정상으로 확인했어. 이는 사용자 수동 QA이며 자동 보호 범위 확대가 아니야. 삭제·60개 파일 채우기는 제외했고 다른 기기/큰 글꼴·장시간 메모리는 미검증이야. QA 중 production 변경이 없어 테스트/빌드는 재실행하지 않았어. 신규 CI·commit·push 없음.

## 먼저 읽는 지도

**계산·문자 저장·개별 파일 저장은 꽤 믿을 만해. 실제 화면 조작, 화면을 나가는 순간, Android 사진 처리는 자동검증 공백이 커.** 아래 등급은 테스트가 다루는 범위에 대한 평가야. 오류가 없다는 보장이나 코드 커버리지 측정값은 아니야.

| 기능 | 보호 수준 | 수동 확인 | 핵심 경계 |
|---|---|---|---|
| 엽서 편집 데이터 / 초안 | 강함 | 아니오: 데이터·파일 단위 | 화면 이탈·재진입은 별도 항목 |
| 상세 화면 저장 | 중간 | 예 | 실제 완료 버튼부터 저장·복원까지 공백 |
| 배경색 / 스타일 저장 경합 | 강함 | 예 | 172일차부터 실제 ViewModel로 JVM에서 매번 확인. 계측 2건은 80~81일차 실행 통과 |
| 파일 저장 / 삭제 | 중간 | 예: 전체 삭제 흐름 | 개별 파일 helper·DB 삭제 gate는 강함(81일차 instrumentation), 꾸미기 디렉터리 저장·삭제·진단 일치(91일차), 고아 파일 정리는 진단 전용 |
| Room database / migration | 중간 | 아니오: 별도 Android 자동검증 필요 | emulator 실제 실행 확인(80일차), CI 자동 실행은 아직 없음 |
| 뒷면 작성 / 저장 / 렌더링 | 중간 | 예 | 가장 구체적인 UI 계측이 있지만 최신 실행 부족 |
| 앞면 preview / exporter | 중간 | 예 | 좌표·도장 잉크 seed 전달·사진 스티커 오림 geometry는 직접 검사, 실제 그림 비교 부족 |
| 방문 기록 / 달력 / 자정 처리 | 중간 | 예 | 계산·파일은 강함, 화면 갱신은 간접 검사 |
| 미래 우체통 | 중간 | 예 | 도착 계산은 직접 검사, 실제 묶음 개봉은 공백 |
| 갤러리 | 중간 | 예 | 검색·달력 계산과 실제 조작은 별개 |
| 스티커 / 테이프 / 도장 / 낙서 | 중간 | 예 | 데이터·수치·도장 순수 상태 전이·사진 스티커 오림 모양 고정은 강함, 실제 터치·손 연출은 공백 |
| 카메라 / 사진 처리 | 약함 | 예 | Android 실제 처리 연결 부족 |
| 앱 시작 | 약함 | 예 | 시작 흐름은 주로 구조 검사 |
| navigation: 화면 이동 | 약함 | 예 | 실제 화면 이동 자동검증 없음 |
| ViewModel / lifecycle: 화면 상태 수명 | 중간 | 예 | 나가기 대기·초안·완료 저장은 실제 ViewModel로 확인(172일차). 회전·프로세스 종료는 미검증 |
| 실제 Compose interaction: 버튼·터치 | 약함 | 예 | 뒷면 표시 3건(81일차 실제 실행 통과), 도장 조준·찍기는 순수 상태 전이만 보호 |

미확인 등급을 붙인 기능은 없어. **instrumentation 20건/7파일 전부를 2026-10-01 검증 전용 `PostcardMemory_Test` emulator(API 37, 16KB page image)에서 실제 실행해 20/20 통과를 확인했어. 기존 미실행이던 `PhotoStickerEdgeStyleInstrumentedTest` 7건도 명시 실행과 전체 실행에서 통과했어. 이 실행은 로컬이고 GitHub Actions CI에는 포함되지 않아.** 80일차부터 push/PR 시 JVM 테스트·빌드는 GitHub Actions로 자동 실행돼 — 아래 "자동 실행 여부" 참고. 수동 확인 표시는 향후 해당 기능 변경 시 참고하는 지도이며, 오늘 전부 다시 확인하라는 요청은 아니야.

## instrumentation 실사용 기기 안전 등급 (2026-10-03, 92일차 선행 안전정비)

**로컬 Android Emulator는 2026-10-03에 폐기됐어**(emulator SDK·hypervisor driver·`PostcardMemory_Test` AVD 제거, Platform-Tools 유지). 이 문서의 80~91일차 emulator 실행 결과는 당시 기록으로 보존하지만, emulator를 다시 만들거나 띄우라는 지시가 아니야. 로컬 검증 기본 환경은 사용자가 연결한 실사용 기기이고, instrumentation은 실제 앱과 같은 package·저장공간(`targetContext`의 `filesDir`, DB 폴더, 갤러리 권한)에서 돌기 때문에 아래 등급으로 관리해. 규칙 원문은 `AGENTS.md` 5절 "로컬 검증 환경과 instrumentation 등급"이야.

| 등급 | 테스트 클래스 | 건수 | 실사용 기기 | 근거(현재 코드 기준) |
|---|---|---|---|---|
| SAFE | `PhotoStickerEdgeStyleInstrumentedTest` | 7 | 실행 후보 — 매번 serial·클래스·데이터 영향 없음 명시 후 사용자 승인, `am instrument -e class`로 그 클래스만 | 직렬화 검사만 하고 파일·DB·갤러리 접근 없음 |
| SAFE | `ExifOrientationInstrumentedTest` (107일차 4차 추가) | 1 | 위와 같음(아직 실기기 실행 0회 — CI 컴파일만) | 메모리 안 3×2 Bitmap만 만들어 공용 EXIF 회전과 예전 행렬을 픽셀 비교. 파일·DB·갤러리·`targetContext` 접근 없음 |
| CONDITIONAL | `PostcardBackMigrationTest` | 1 | 기본 실행 안 함 | 실제 앱 DB 폴더에 UUID 이름 별도 DB 생성·삭제, 실패·중단 시 잔여 가능 |
| CONDITIONAL | `PostcardFullMigrationChainTest` | 2 | 기본 실행 안 함 | 위와 같음 |
| CONDITIONAL | `PostcardBackRenderingTest` | 3 | 기본 실행 안 함 | 1건이 실제 사용자 갤러리에 PNG 저장 후 삭제, 중간 실패 시 잔여 가능 |
| FORBIDDEN | `PostcardDeletionOrchestrationTest` | 3 | 실행 금지 | 실제 `filesDir`에 쓰고 `deleteRecursively` |
| FORBIDDEN | `PostcardBackSaveTest` | 2 | 실행 금지 | in-memory DB id + 실제 `targetContext` + `DetailViewModel.loadPostcard(id)` + `PostcardDraftStorage` 결합 — 같은 id의 실제 엽서 초안·확정 상태 파일을 읽기·쓰기·삭제할 가능성을 아직 배제 못 함 |
| FORBIDDEN | `PostcardBackgroundColorSaveRaceTest` | 2 | 실행 금지 | 위와 같음 |

합계 SAFE 8 + CONDITIONAL 6 + FORBIDDEN 7 = **21건/8파일**(107일차 4차에 SAFE 1건/1파일 추가 — 그 클래스는 추가 시점 코드 읽기로 분류). 나머지 등급은 2026-10-03 테스트 코드 읽기 조사 결과이며 실행으로 확인한 값이 아니야. 테스트 코드가 바뀌면 다시 분류해. `CONDITIONAL`은 구조 개선이나 데이터 격리가 따로 검증되기 전까지 `SAFE`로 올리지 않아. 격리된 실행 환경(원격 CI emulator 등)은 아직 없고 후속 후보라서, 그 전까지 `CONDITIONAL`·`FORBIDDEN` 13건의 Android 실제 실행 상태는 `실행 불가`로 기록해. Gradle `connected*` task는 실행 후 uninstall로 사용자 데이터를 잃을 수 있어 어떤 등급에도 쓰지 않아.

## 테스트를 읽는 기준

- **강함**: 실제 production 코드(앱이 사용하는 코드)를 직접 검사하고 주요 실패 상황도 어느 정도 다뤄.
- **중간**: 일부 직접 검증은 있지만 중요한 실제 Android·화면 경로가 비어 있어.
- **약함**: 구조 검사나 Fake 중심이거나 실제 사용 상황 검증이 거의 없어.
- **미확인**: 현재 자료로는 판단 근거가 부족해.

| 테스트 방식 | 무엇을 증명하나 | 무엇을 증명하지 못하나 |
|---|---|---|
| production 직접 테스트 | 앱과 같은 함수의 입력·출력 또는 저장 결과 | 그 함수를 실제 화면이 올바르게 사용하는지 전부 |
| Fake / replica | 가짜 저장소·복제 모델에서 설계한 경합 규칙 | 실제 DetailViewModel 동작 |
| 구조 테스트 | 소스의 선언·등록·호출 형태와 순서 | 실제 버튼 클릭·화면 표시 결과 |
| Compose UI | 실제 Compose 화면의 표시·측정 등 검사한 시나리오 | 검사하지 않은 화면·터치·navigation |
| instrumentation | Android 환경의 Room·Bitmap·ViewModel 등 | 존재·컴파일만으로 실제 실행 성공 |

JVM은 일반 컴퓨터에서 실행하는 테스트이고, instrumentation은 Android 환경에서 실행하는 테스트야. Compose UI 3건은 instrumentation 21건 안에 포함돼. 구조·replica 역시 JVM 1106건 안에 포함되므로 서로 더해서 총수로 쓰면 안 돼.

현재 실측(126일차 추가 작업)은 JVM `@Test` 1175개, 테스트를 담은 파일 124개와 공용 helper 파일 1개야(helper `StructureTestSource.kt`에는 107일차부터 구조 테스트 4개가 각자 복사해 쓰던 `extractBalancedCall`도 함께 있어). 최신 로컬 결과의 테스트 클래스 XML은 125개여서 XML 수와 소스 테스트 파일 수를 혼동하면 안 돼. 구조 테스트는 241개(구조 전용 파일에 있는 211개 — 123일차 `PostcardFrontExportRoutingStructureTest` 11건(125일차 13건), 125일차 `SaveErrorDialogStructureTest` 9건, 122일차 `DecorationEditHistoryWiringStructureTest` 10건, 121일차 `ConfirmSaveTransactionStructureTest` 5건, 110일차 `StickerStashWiringStructureTest` 11건 포함 — + 혼합 파일에 있는 30개 — 124일차 `DraftDeletionGateTest`의 소스 검사 4건·`EditorPercentSliderConfirmTest`의 소스 검사 1건, 120일차 `ConfirmedStickerAssetProtectionTest`의 소스 검사 3건, 119일차 `StickerStorageLifecycleStructureTest`의 소스 검사 6건, 108일차 `PondWaterSurfaceTest`의 소스 검사 3건·`PondLeafContactTest`의 소스 검사 1건, 115일차 `PostcardFlipFoldTest`의 소스 검사 2건 포함, 기울기 전달·reset 1건은 행동 검사로 셈), 명시적 Fake/replica는 최소 41개이며 핵심 DetailViewModel replica는 38개야(120일차 스티커 이력 replica, 122일차 꾸미기 5종 기록 연결 replica 12건 포함). instrumentation은 21개/8파일(107일차 `ExifOrientationInstrumentedTest` 1건/1파일 포함), Compose UI는 3개, Robolectric은 없어.

JVM 990개는 110일차(2026-10-21) 스티커 통 1차 구현에서 31건을 더한 결과야(`StickerStashStorageTest` 13건·`PhotoStickerPlaceSessionStashTest` 7건·`StickerStashWiringStructureTest` 구조 11건, 모두 신규 파일 — 상세는 아래 스티커 절). 최종 로컬 결과 XML 108개에서 990/990 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 959개는 108일차(2026-10-19) 연잎 접촉 충돌에서 `PondLeafContactTest` 11건(신규 파일)을 더한 결과야(상세는 아래 갤러리 절). 최종 로컬 결과 XML 105개에서 959/959 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 948개는 같은 108일차 연못 하프톤 수면·기울기에서 `PondWaterSurfaceTest` 17건(신규 파일)을 더한 결과야(상세는 아래 갤러리 절; `GalleryMonthlyGridStructureTest`는 동심원 대체로 테스트 1건 이름·단언만 바뀌고 수 불변). 최종 로컬 결과 XML 104개에서 948/948 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 931개는 같은 108일차 연못 중 기억 밀도 페이지 진입 차단에서 구조 3건을 더한 결과야(`GalleryPondPageLockStructureTest` 신규 파일 — 상세는 아래 갤러리 절). 최종 로컬 결과 XML 103개에서 931/931 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 928개는 같은 108일차 놀이 모드 상단 장면 퇴장 애니메이션에서 구조 2건을 더한 결과야(`GalleryTopSceneStructureTest` 신규 파일 — 상세는 아래 갤러리 절). 최종 로컬 결과 XML 102개에서 928/928 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 926개는 같은 108일차 연못 연잎·최신 10장 작업에서 6건을 더한 결과야(`PondPostcardSelectionTest` 행동 3건 신규 파일, `GalleryMonthlyGridStructureTest` 구조 3건 — 상세는 아래 갤러리 절). 최종 로컬 결과 XML 101개에서 926/926 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 920개는 107일차(2026-10-18) 4차 기술부채 상환에서 9건을 더한 결과야(`GalleryPlayStageZoneTest` +3 — seed 경계값·`Int.MIN_VALUE` 해시 재현·정상 해시 결과가 예전 계산과 필드까지 같음, `ExifOrientationTest` 3건, `ImageFileExtensionTest` 3건). 최종 로컬 결과 XML 100개에서 920/920 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 911개는 107일차(2026-10-18) 3차 코드 정리에서 행동 테스트 9건을 추가한 결과야(`GalleryPlayStageZoneTest` 7건 — 쉼터/쫑쫑컵 구역 분기·좌우 배회 범위·세로 바닥선·카드 움직임 사양의 결정성과 범위, `GalleryPlayModeTest` 2건 — 저장 상태 호환 enum 이름 고정). 최종 로컬 결과 XML 98개에서 911/911 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 902개는 102일차(2026-10-13) 편집 상위 기능줄 잡지 오림 삽화 전환(`EditorBottomTabBarStructureTest` 구조 1건 추가 — 기능명 7개 순서, 오림 삽화 7개가 같은 순서로 쓰임, Material 아이콘 복귀 금지, 칸 전체 "기능명 편집" 접근성 설명 유지. 기존 파라미터 검사는 `icons: List<ImageVector>`에서 `icons: List<Int>`로 의미 그대로 교체) 뒤 최종 로컬 결과 XML 96개에서 902/902 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 901개는 같은 101일차 테마 inverse 색 보강(`ThemeInverseColorsStructureTest` 구조 1건 — 테마에 `inverseSurface`·`inverseOnSurface`·`inversePrimary`가 있어 알림창이 Material 기본 보라색으로 돌아가지 않음) 뒤 최종 로컬 결과 XML 96개에서 901/901 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 900개는 같은 101일차 빠끔 얼굴 건너가기 애니메이션(`PaperLabelSubcategoryNavTest` 2건 추가 — 줄당 얼굴 1개·선택 칸에서 시작 구조 1건 + 건너가기 높이·기울기 계산 1건) 뒤 최종 로컬 결과 XML 95개에서 900/900 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 898개는 101일차(2026-10-12) 하단 세부 선택줄 종이 라벨 전환(`PaperLabelSubcategoryNavTest` 3건 추가 — 구조 1건 + 띠·빠끔 얼굴 배치 계산 2건, `EditorSubcategoryNavBarStructureTest`는 갈색 채움 계약을 종이 라벨 계약으로 교체해 4건 유지) 뒤 최종 로컬 결과 XML 95개에서 898/898 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 895개는 100일차(2026-10-11) 인트로 손 도장 추가(행동 4건 + 구조 1건) 뒤 최종 로컬 결과 XML 94개에서 895/895 통과(실패·오류·skip 0)를 확인했어. 그 전 JVM 890개는 98일차(2026-10-09) 테스트 보호 공백 보강(초안 완전 왕복 1건 + 이탈 저장 Job 누락 방지 구조 1건 추가) 뒤 최종 로컬 결과 XML 93개에서 890/890 통과(실패·오류·skip 0)를 확인했어. 그 전 888개는 같은 날 테스트 유효성 감사 후속으로 완전·실질 중복 테스트 11건을 지운 뒤 최종 로컬 결과 XML 92개에서 888/888 통과(실패·오류·skip 0), CI run `37911387665`(`1215e7d`)에서 통과했어. 그 전 899개는 98일차 5단계 `PostcardImageStorage` 제거(전용 테스트 1파일 6건 삭제) 후 최종 로컬 결과 XML 92개에서 899/899 통과(실패·오류·skip 0), CI run `37902444635`(`84bf188`)에서 통과했어. 그 전 905개(4단계 템플릿 기능 제거, 템플릿 전용 테스트 3파일 27건 삭제)는 XML 93개에서 905/905, CI run `37901299271`(`f59796d`)에서 통과했어. 직전 932개(삭제 gate 취소 전파 수정 + `PostcardDeletionDatabaseFirstGateTest` 2건 추가)는 XML 96개에서 932/932 통과했어. instrumentation은 2026-10-02 같은 검증 전용 emulator에서 `PostcardDeletionOrchestrationTest` 3/3, 이어 전체 20/20을 다시 실제 실행해 통과했어(boot 직후 첫 시도는 emulator lowmemorykiller가 test process를 죽여 status 없이 끝났고, 환경 문제로 분류해 test emulator만 재부팅 후 같은 APK로 통과). 그 전 2026-10-01 검증 전용 emulator에서 대상 7건을 먼저 7/7로, 이어 전체 20건을 20/20으로 실제 실행했어. 설치 직후 첫 대상 실행은 test process가 시작 전에 종료됐지만, boot 직후 UWB HAL 재시작과 설치 session 충돌이 있던 환경을 안정화하고 같은 APK·같은 테스트를 다시 실행해 모두 통과했어. production 실패로 재현되지 않았고 환경 문제로 분류했어. 실제 실행은 GitHub Actions CI가 아니라 로컬 emulator에서 이뤄졌고, CI는 여전히 instrumentation을 자동 실행하지 않아(아래 "자동 실행 여부" 참고).

근거: [Gradle 테스트 설정](../../app/build.gradle.kts), [구조 테스트의 도입 이유](../../app/src/test/java/com/postcardmemory/testsupport/StructureTestSource.kt), [79일차까지 원문 기록](archive/HANDOFF-through-2026-09-20-before-close.md), [과거 계측 실행과 사고 기록](archive/HANDOFF-through-2026-09-12.md).

## 기능별 상세 지도

### 기능: 엽서 편집 데이터 / 초안

- **보호 수준:** 강함 — 데이터 변환과 개별 초안 파일 저장 범위.
- **현재 보호하는 테스트:** `PostcardEditDraftTest`, `PostcardDraftStorageTest`, `ConfirmedEditStateStorageTest`, `DraftRestoreLogicTest`.
- **실제 production 직접 검증:** 초안 저장 형식 변환, 옛 형식 읽기, 손상된 항목 처리, revision(저장 순서 번호), 실제 임시 파일 저장·덮어쓰기·읽기 실패 시 보존. 98일차부터 도장·낙서(펜·형광펜)·텍스트 스티커·마스킹테이프(프리셋·커스텀)·라벨(프리셋·커스텀)과 선택 id를 함께 가진 초안 하나를 실제 `saveDraftAtomically` → 파일 → `loadDraft`로 왕복해 객체 전체가 같은지 확인해(`PostcardDraftStorageTest`, Fake·replica 없음) — 요소 하나의 줄 순서·필드가 어긋나 뒤 요소가 밀리는 회귀를 잡아(직렬화 순서를 바꾸는 mutation에서 기존 요소별 테스트는 통과하고 이 테스트만 실패함을 확인).
- **화면 이탈 초안 저장(172일차):** 대기 중 저장을 즉시 수행하는지, 상한 시간과 화면 닫힘 뒤에도 끝나는지를 `PendingSaveViewModelTest`가 실제 ViewModel로 확인해.
- **현재 믿어도 되는 것:** 검증한 데이터 형식과 파일 실패 조건에서는 기존 초안을 보존하고 다시 읽는 방어가 있어.
- **아직 믿으면 안 되는 것:** 화면에서 편집한 모든 상태가 초안에 빠짐없이 전달되는지, 화면 종료·재생성 시 전체 복원이 되는지. 사진 스티커와 사진 마스킹테이프는 JVM에서 `android.net.Uri`를 만들 수 없어 완전 왕복에 넣지 못했어(사진 스티커 한 줄 왕복만 `PhotoStickerEdgeStyleInstrumentedTest`, SAFE·자동 실행 아님).
- **수동 확인 필요:** 아니오 — 직렬화·파일 실패를 사용자가 재현할 필요는 없어. 화면 재진입 확인은 상세 저장·lifecycle 항목에 포함해.

근거: [초안 테스트](../../app/src/test/java/com/postcardmemory/utils/PostcardDraftStorageTest.kt), [production 초안 저장](../../app/src/main/java/com/postcardmemory/utils/PostcardDraftStorage.kt).

### 기능: 상세 화면 저장

- **보호 수준:** 중간.
- **현재 보호하는 테스트:** `ConfirmSaveLogicTest`, `ConfirmSaveHistoryClearStructureTest`, `ConfirmedEditTransactionTest`·`ConfirmSaveTransactionStructureTest`(121일차), `UpdateMessageSaveMutexStructureTest`, `ExitSaveTimeoutTest`, `PostcardBackSaveTest`.
- **실제 production 직접 검증:** 완료 판정 함수(91일차부터 `shouldConfirmSaveSucceed`는 기본값 없이 여섯 종 결과를 모두 받아, 결과 하나를 빠뜨리면 컴파일 단계에서 실패해. `ConfirmSaveLogicTest` 12건도 여섯 값을 모두 명시), 저장 대기 시간과 저장 수명을 분리하는 helper. 뒷면 일부는 실제 ViewModel·Repository·Room을 쓰는 계측이 있어.
- **간접 검증:** 완료 뒤 편집 이력 초기화·글귀 저장 Mutex(저장 순서를 한 줄로 세우는 장치)·오류 안내는 구조 검사. 이탈 때 완료 저장을 기다리는지는 `PendingSaveViewModelTest`가 실제로 확인해(172일차).
- **현재 믿어도 되는 것:** 개별 저장 성공 여부를 합쳐 완료를 판정하는 규칙과 저장 helper의 일부 실패 방어. 121일차부터 여섯 종·확정 누끼는 모두 준비된 뒤 한 번에 교체되고, 준비 실패 시 기존 확정 파일이 하나도 바뀌지 않는 것은 실제 파일로 검증돼(드문 교체 단계 실패·강제 종료 시 일부 교체는 남는 한계). 179일차부터 교체 전에 최신 초안을 먼저 남겨, 그때 꺼져도 다시 열면 최신 편집이 보여(`PendingSaveViewModelTest`).
- **아직 믿으면 안 되는 것:** 실제 완료 버튼에서 모든 꾸미기 파일 저장과 초안 정리까지 끝나는 전체 과정, 모든 저장 필드의 복원.
- **수동 확인 필요:** 예 — 향후 변경 빌드에서 대표 꾸미기 저장 후 재진입, 완료/원래대로, 오류 안내 확인. 의도적인 저장 실패는 별도 테스트 환경의 자동검증 대상이야.

근거: [완료 판정 테스트](../../app/src/test/java/com/postcardmemory/ui/detail/ConfirmSaveLogicTest.kt), [실제 상세 저장](../../app/src/main/java/com/postcardmemory/ui/detail/DetailViewModel.kt).

### 기능: 배경색 / 스타일 저장 경합

- **보호 수준:** 강함 (172일차부터 실제 ViewModel이 JVM에서 매번 실행됨. Room 자체는 계측 2건, 80~81일차 emulator 실행 통과).
- **현재 보호하는 테스트:** `BackgroundEditViewModelTest`(배경), `PhotoAdjustmentViewModelTest`(사진 조정 9종), `PendingSaveViewModelTest`(레이아웃·받는 사람 수식언·뒷면 편지·추신), `LetterSaveViewModelTest`(글귀), `BackgroundColorSaveJobStructureTest`, `PostcardBackgroundColorSaveRaceTest` 계측 2개.
- **현재 믿어도 되는 것:** 연속 편집에서 마지막 값이 화면과 DB에 남는 것, 늦게 끝나거나 실패한 앞 저장이 새 값을 덮지 않는 것, 실패 뒤 저장된 값 복원과 다음 저장, 옛 배경 이미지 경로 보존.
- **아직 믿으면 안 되는 것:** 사진 미리보기 후 저장 실패 시 화면에 미저장 값이 남는 동작과 Undo 실패 시 이력 불일치는 남아 있어. 실제 Room의 디스크 오류도 재현하지 않아. 수식언 연속 실패와 겹친 레이아웃 저장은 175일차에 수정하고 정상 기대값으로 검증했어.
- **수동 확인 필요:** 저장 코드를 바꿨을 때만 — 색을 연속 변경하거나 슬라이더를 조절한 뒤 재진입해 마지막 값 확인.

근거: [실제 배경 저장](../../app/src/testDebug/java/com/postcardmemory/ui/detail/BackgroundEditViewModelTest.kt), [실제 저장 경합과 이탈](../../app/src/testDebug/java/com/postcardmemory/ui/detail/PendingSaveViewModelTest.kt), [실제 연결 계측](../../app/src/androidTest/java/com/postcardmemory/PostcardBackgroundColorSaveRaceTest.kt).

### 기능: 파일 저장 / 삭제

- **보호 수준:** 중간 — 개별 파일 저장·소유권 판정과 DB 삭제 gate(81일차부터)는 강함, 고아 파일 정리는 진단 전용으로 약함.
- **현재 보호하는 테스트:** `AtomicFileReplaceTest`, `AppFileOwnershipTest`, `ProvisionalFileTest`, `PostcardDeletionManagerTest`, `PostcardDeletionDatabaseFirstGateTest`(98일차 신규 2건), `OrphanFileDiagnosticsTest`, `StickerAssetDiagnosticsTest`·`ConfirmedStickerBackgroundCleanupTest`(119일차 신규 9·5건, 120일차 진단 +6건 → 15건), `ConfirmedStickerAssetProtectionTest`(120일차 신규 11건), `DecorationDirectoryContractTest`(91일차 신규 3건), `PostcardTempCleanupTest`, 공유 캐시 정리 테스트, `PostcardDeletionOrchestrationTest`(instrumentation, 81일차 신규).
- **실제 production 직접 검증:** 실제 임시 파일로 교체·쓰기 실패·취소·소유 범위·엽서별 파일 정리·오래된 캐시 정리를 검사해. **81일차부터는 실제 Room + 실제 filesDir로 `DB 삭제 실패 → 파일 삭제 0건·DB 행 유지`, `DB 삭제 성공 → 소유 파일 실제 삭제`, `동일 삭제 재호출 → 멱등성 안전`까지 3건을 검증 전용 emulator에서 실제 실행해 3/3 통과를 확인했어.**
- **91일차 디렉터리 계약:** 꾸미기 상태 파일 6종과 엽서별 자산 디렉터리 3종(`sticker_bgs`·`sticker_originals`·`masking_tape_photos`)의 위치를 `DecorationStateFile`/`PostcardAssetDirectory`(`utils/PostcardOwnedFileLayout.kt`) 한 곳에 두고, 저장(DetailViewModel)·삭제·고아 진단이 모두 그 정의를 써. `DecorationDirectoryContractTest`는 저장 경로 함수로 실제 파일을 만든 뒤 production 삭제가 전부 지우고(다른 엽서는 보존) production 진단이 전부 찾는지(엽서가 있으면 0건) 실제 파일 I/O로 확인해. 디렉터리 문자열은 production 상수를 참조하지 않는 리터럴로 독립 고정해. 삭제 목록에서 한 종류를 빼는 일시 변형으로 실패하는 것을 확인했어.
- **110일차 스티커 통 폴더:** `sticker_stash/`는 엽서 소유 폴더가 아니라서 `DecorationStateFile`·`PostcardAssetDirectory`에 일부러 넣지 않았어(엽서 삭제가 통을 지우지 않게). 그래서 고아 진단 대상도 아니야. 독립성은 `StickerStashStorageTest`가 실제 삭제 함수로 검사하고, 세 파일이 통을 모른다는 사실은 `StickerStashWiringStructureTest`가 고정해(위 스티커 절).
- **디렉터리 계약이 증명하지 못하는 것:** DetailViewModel이 실제로 enum 경로로 저장한다는 사실 자체(Robolectric 없이 ViewModel을 만들 수 없어 실제 저장 호출은 미검증 — 코드 리뷰와 기존 계측으로만 확인), 새 꾸미기 종류가 enum에 등록되지 않고 다른 경로로 저장되는 경우, 초안 전용 `draft_sticker_bgs`·`drafts/edit_state`(PostcardDraftStorage 관할, 진단만 같은 상수 사용).
- **98일차 DB-우선 gate JVM 검증:** `PostcardDeletionDatabaseFirstGateTest`가 Manager가 그대로 위임하는 `deletePostcardDatabaseFirst`를 실제 `cleanupPostcardOwnedAssets` + TemporaryFolder로 불러, `DB 삭제 중 CancellationException → 실패 결과로 삼키지 않고 호출자에게 전파·파일 정리 0건`과 `일반 DB 오류 → databaseDeleted=false·파일 정리 0건`을 검사해. gate를 예전 `runCatching`으로 되돌리는 일시 변형에서 취소 테스트가 실패하는 것을 확인했어. 실제 Room DAO와 Manager의 Hilt/Context 연결 자체는 검사하지 않아(그 부분은 FORBIDDEN 등급 `PostcardDeletionOrchestrationTest`가 맡고 실사용 기기에서는 실행 불가).
- **간접 검증:** `PostcardDeletionManagerTest`는 이름과 달리 파일 정리 helper만 호출해(JVM, 실제 Room 없이 파일 helper만 검사).
- **현재 믿어도 되는 것:** 검증한 파일 경계와 실패 조건에서 다른 엽서 파일·앱 외부 경로를 보호하는 안전망, 그리고 DB 삭제가 실패하면 사용자 파일이 절대 지워지지 않는다는 것.
- **아직 믿으면 안 되는 것:** DB 삭제 성공 직후 파일 정리 전에 프로세스가 종료돼 생기는 고아 파일(DB 행 없음 + 파일 잔존)의 자동 방지 — 이건 설계상 수용한 약한 위험이고 `OrphanFileDiagnostics`는 읽기 전용 진단이지 자동 삭제가 아니야. Android URI 권한·기기 파일시스템 모든 조건도 아직 공백이야.
- **수동 확인 필요:** 예 — 향후 삭제 변경 시 별도 테스트용 엽서의 삭제·나머지 엽서 표시 확인. DB 성공/실패 gate 자체는 이제 자동 재현되므로 그 부분을 사용자 수동 QA로 떠넘기지 않아.

근거: [파일 정리 테스트 범위](../../app/src/test/java/com/postcardmemory/utils/PostcardDeletionManagerTest.kt), [실제 삭제 순서](../../app/src/main/java/com/postcardmemory/utils/PostcardDeletionManager.kt), [DB-우선 삭제 gate 계측](../../app/src/androidTest/java/com/postcardmemory/PostcardDeletionOrchestrationTest.kt).

### 기능: Room database / migration

- **보호 수준:** 중간 (80일차부터 실제 emulator 실행으로 한 단계 더 검증됨).
- **현재 보호하는 테스트:** `PostcardMigrationRegistrationStructureTest`, `PostcardBackMigrationTest`, `PostcardFullMigrationChainTest`.
- **실제 production 직접 검증:** Android 계측 3건에 실제 migration SQL, 기존 행 보존, 최신 DAO 읽기·쓰기, 재개방 검사가 작성돼 있어. **80일차에 emulator(`PostcardMemory_Test`, API 37)에서 3건 전부 실제 실행해 통과 확인함.**
- **간접 검증:** migration 선언·등록 연속성과 schema 파일 존재는 구조 검사. 형태 자체가 계약이라 유효한 안전망이야.
- **현재 믿어도 되는 것:** migration 등록 누락 감시와 실제 SQL을 검사할 테스트 기반이 있고, 최신 코드 기준 1→19 전체 chain 실행이 실제로 통과함을 확인했어.
- **아직 믿으면 안 되는 것:** v1은 과거 코드에서 복원한 수동 schema이고 중간 버전 모든 실제 사용자 데이터 조합을 대표하지 않아. 이 실행은 CI 자동 실행이 아니라 로컬 emulator에서의 1회성 수동 실행이라 push마다 자동 보호되지는 않아.
- **80일차에 실제로 발견·수정한 버그:** `message`/`futureMailDeliverAt`/`envelopeStyle` 3개 컬럼의 migration SQL DEFAULT 선언이 entity/schema export와 어긋나 있었어. 버전 증가·새 migration 없이 기존 migration SQL 3줄만 최소 수정했고, 재실행으로 통과를 확인했어. 상세는 [CI-AUDIT-80.md](archive/audits/CI-AUDIT-80.md).
- **수동 확인 필요:** 아니오 — SQL 보존 검증은 80일차 당시 로컬 emulator 실행으로 확인됐어. 그 emulator는 2026-10-03 폐기됐고 두 migration 계측 테스트는 `CONDITIONAL` 등급이라 실사용 기기에서 실행하지 않아. 다음에 migration을 건드리면 JVM 구조 검사·schema export 대조로 확인하고, Android 실제 실행은 격리 환경(원격 CI 후보)이 생기기 전까지 `실행 불가`인 남은 위험으로 기록해.

근거: [전체 migration 계측](../../app/src/androidTest/java/com/postcardmemory/PostcardFullMigrationChainTest.kt), [18→19 계측](../../app/src/androidTest/java/com/postcardmemory/PostcardBackMigrationTest.kt), [migration 수정](../../app/src/main/java/com/postcardmemory/data/PostcardDatabase.kt).

### 기능: 뒷면 작성 / 저장 / 렌더링

- **보호 수준:** 중간 (81일차 emulator 실행으로 계측 4건 전부 통과 확인됨).
- **현재 보호하는 테스트:** `PostcardBackFaceTest`, `PostcardWritingRecordTest`, `PostcardBackSaveTest`, `PostcardBackRenderingTest`.
- **실제 production 직접 검증:** 문구·최초 작성 시각 규칙, 실제 ViewModel·Room 저장 실패/복원, Compose 뒷면 캡처, 공유 PNG·갤러리 출력의 Bitmap 동일성, 장문 fitting(글자가 들어가도록 크기 맞춤). **`PostcardBackSaveTest`(2/2)와 `PostcardBackRenderingTest`(3/3)는 81일차 검증 전용 emulator(API 37)에서 실제로 통과했어.**
- **간접 검증:** 계측의 DAO 대역은 특정 쓰기만 지연·실패시키며 핵심 저장 처리는 production이 수행해.
- **현재 믿어도 되는 것:** 순수 작성 규칙은 직접 검사돼. Android 검증용 테스트 4건도 최신 코드 기준으로 실제 통과했어.
- **아직 믿으면 안 되는 것:** 실제 키보드 입력·커서·모든 글꼴 크기·모든 본문 형태 — 계측은 대표 시나리오만 검사해.
- **수동 확인 필요:** 예 — 본문·추신 입력, 재진입, 장문 읽기, 현재 뒷면 공유 결과의 가독성 확인.

근거: [뒷면 렌더링 계측](../../app/src/androidTest/java/com/postcardmemory/PostcardBackRenderingTest.kt), [뒷면 저장 계측](../../app/src/androidTest/java/com/postcardmemory/PostcardBackSaveTest.kt).

### 기능: 앞면 preview / exporter

- **보호 수준:** 중간.
- **현재 보호하는 테스트:** `PostcardOverlayExportLogicTest`, `SealInkWearTest`, `StickerPositionCalculationsTest`, `PostcardRenderSpecLayoutStyleTest`, `LabelStickerLayerOrderStructureTest`, `PhotoStickerEdgeStyleTest`(85일차).
- **실제 production 직접 검증:** overlay(꾸미기 요소) 좌표·크기·정규화와 출력용 데이터 조립. 83일차에는 도장 id에서 만든 결정론적 잉크 seed가 화면 미리보기와 exporter에 동일하게 전달되는지, 저장·복원 뒤에도 같은 id와 질감 seed가 유지되는지 추가로 검사해.
- **간접 검증:** 앞면 레이어 순서는 구조 검사. **실제 앞면 레이어 순서의 화면 검증은 구조 검사가 사실상 유일한 방어선**이야.
- **현재 믿어도 되는 것:** 테스트한 수치 계산과 측정값이 없을 때 기본 크기 처리, 같은 도장 id에서 같은 잉크 결손 지도를 재현하고 preview/export 데이터가 같은 seed를 쓰는 연결. 85일차 사진 스티커 오림은 preview(`PhotoStickerPaperModifier`)와 exporter가 같은 `PhotoStickerPaperSpec`·망점 helper(`PhotoStickerHalftoneRenderer`)를 쓰고, 그 spec의 geometry(여백·외곽·사진 창·망점 강도)는 JVM에서 직접 검사해.
- **아직 믿으면 안 되는 것:** preview와 exporter의 최종 Bitmap이 픽셀 단위로 같은지, 실제 기기에서 잉크 결손의 확대·합성이 같은지, 글자·EXIF·사진 decoding·잘림·MediaStore 전체 과정. 화면과 exporter가 공용 `SealInkWearRenderer`를 쓰는 것은 코드로 확인했지만 실제 그림 비교 테스트는 아니야. 사진 스티커 오림의 두 렌더러가 같은 모양·대칭 처리를 그리는지도 공통 spec까지만 자동 검사이고, 실제 그림 일치는 85일차 사용자 실기기 QA로만 확인했어. 기본(DEFAULT) 스타일의 기존 preview/export 차이(export만 검은 테두리, 회전 clip 순서)는 알려진 기존 차이로 남아 있어.
- **수동 확인 필요:** 예 — 대표 앞면을 preview와 공유/저장 이미지로 비교해 위치·크기·순서·잘림을 확인해.

근거: [출력 계산 테스트](../../app/src/test/java/com/postcardmemory/ui/detail/PostcardOverlayExportLogicTest.kt), [도장 잉크 결정성 테스트](../../app/src/test/java/com/postcardmemory/ui/detail/SealInkWearTest.kt), [production exporter](../../app/src/main/java/com/postcardmemory/utils/PostcardImageExporter.kt).

### 기능: 방문 기록 / 달력 / 자정 처리

- **보호 수준:** 중간 — 계산과 파일은 강함, 실제 화면 연결은 간접 보호.
- **현재 보호하는 테스트:** `VisitRecordTest`, `VisitRecordStorageTest`, `VisitHistoryStorageTest`, `VisitCalendarTest`, `VisitCalendarMonthLoadingTest`, `DayBoundaryTest`, `VisitDayBoundaryDefinitionTest`, `VisitCalendarPaperPageStructureTest`(90일차 달력 한 장 구조, 96일차 장 가장자리·테이프·중성펜 자국 연결).
- **실제 production 직접 검증:** 같은 날 중복 방문 억제, 날짜·월 경계, 읽기 실패 시 기존 기록 보존, 실제 방문 표식 파일, 월별 읽기, 자정 신호 helper, 달력 묶음 겹침 순서(앞선 달이 항상 위, 해 경계·먼 점프 포함), 넘어가는 장 불투명도(펼치면 불투명·다 넘어가면 0·단조 감소, 다음 달 장은 절반 넘게 넘어가도 불투명하고 이전 달 장보다 먼저 흐려지지 않음), 96일차 순수 생성 함수 — 장 가장자리 윤곽(같은 달 같은 모양·이웃 달 다름·장 밖 이탈 없음·0.5dp 띠 안·반듯한 사각형 아님), 테이프 조각(같은 달 같은 조각·각도 1~2°·길이 범위·섬유가 테이프 안·양 끝 비대칭), 방문일 중성펜 자국(같은 날 같은 자국·바탕 외곽이 칸 안 손떨림 띠·획 15개 이상·칸 밖 1dp 이내·굵기/농도 범위·약한 사선 각도), 96일차 후속 오늘 날짜 펜 동그라미(같은 날 같은 모양·다른 날 다름·3~4바퀴 끊김 없는 한 줄·바퀴별 농도 다름·닫히지 않음·얇은 굵기/농도 범위·숫자 위를 지나지 않음·크기 상한·거의 동그란 비율·미측정 시 없음), 96일차 추가 월 이동 신문 오림 화살표(같은 seed 같은 모양·seed별 다른 윤곽·끊어 자른 윤곽 6~9점·상자 안·끝점 세로 가운데·폭/높이 범위·망점 10개 이상·종이 비침 3~30%·◀▶ 거울상), 96일차 추가 월/연도 고르기 종이 자투리 위치(같은 seed 같은 위치·종이 하단 55%~끝·종이 안·한 화면 16칸 seed 모두 다름·위치 14곳 이상·윤곽 다름).
- **간접 검증:** 화면의 자정 신호 연결·방문 생성 분리는 구조 검사. 새 소비자가 모두 감시된다는 전역 보장으로 해석하면 안 돼. 달력 종이 한 장(종이·제목·장식·요일·날짜 grid가 한 composable, 그 안에서 `displayedMonth`를 읽지 않음, 월 이동 transition 1개가 장 전체를 감쌈, 종이 drawable 1회·월 이동 밖에서 로드, 늘림·타일·윤곽선 없음, "다녀간 날들"·◀ ▶는 종이 밖, 윗변 축 `rotationX`·달력 묶음 zIndex·끝까지 유지·clip 없음, 월/연도 선택 단계 전환은 fade+scale 그대로, drawer 배경은 `PaperSurface` 그대로, 96일차: 종이를 이 달 seed의 오린 path로 채움·`clipPath` 미사용, 이 달의 테이프를 종이 다음에 코드로 그림·갤러리 테이프 자산 미사용, 방문일은 기존 채움 색 그대로 그 날짜의 중성펜 자국·`.background(` 복귀 금지, 오늘 동그라미는 오늘 날짜 숫자 Text의 modifier이고 방문 여부에 묶이지 않음, ◀ ▶는 IconButton·onClick·접근성 설명·20dp 그대로이고 신문 오림 화살표만 그림·`Icons.` 복귀와 배경·테두리·그림자 금지, 월/연도 고르기 칸 40dp 그대로·글자 뒤 같은 달력 종이 bitmap의 손으로 자른 자투리·현재 원 유지·카드/배경/테두리/그림자 modifier와 새 자산 금지)도 구조 검사가 유일한 자동 방어선이야.
- **현재 믿어도 되는 것:** 검증한 날짜와 파일 조건에서 방문 수·월별 기록 계산.
- **아직 믿으면 안 되는 것:** 앱을 켜 둔 실제 자정 전환·절전 복귀·화면 재구성에서 모든 표시가 갱신되는지. 넘김의 실제 렌더링(각도·원근·그림자·잘림·연타 중단)과 종이 질감·가독성, 96일차 가장자리·그림자·테이프·펜 자국·오늘 동그라미·신문 오림 화살표·고르기 화면 종이 자투리의 실제 인상과 펜 자국 위 날짜 글자 가독성은 자동 테스트가 없고 실기기 QA로만 확인했어.
- **수동 확인 필요:** 예 — 다른 달 탐색과 정상 재실행 표시 확인. 자정은 자연적으로 넘길 기회에 관찰하며 기기 시간을 강제로 바꾸지 않아.

근거: [방문 파일 테스트](../../app/src/test/java/com/postcardmemory/utils/VisitRecordStorageTest.kt), [월별 연결 검사](../../app/src/test/java/com/postcardmemory/ui/gallery/VisitCalendarMonthLoadingTest.kt).

### 기능: 미래 우체통

- **보호 수준:** 중간.
- **현재 보호하는 테스트:** `FutureMailLogicTest`, `FutureMailOpeningGuardTest`, `FutureMailTimeBoundaryTest`.
- **129일차 우체통 내부 A안:** `FutureMailboxPaperScreenTest` 11건 — 디오라마와 같은 날짜 문구(연도 경계 포함), 이모지·% 숫자 제거, 도착 장에서만 기존 묶음 개봉, 종이 절반 decode·그림 재사용, 48dp 버튼. 실제 렌더링은 실기기 QA 대상.
- **127일차 갤러리 입구:** `GalleryFutureMailDioramaTest` 11건·`GalleryFutureMailDioramaStructureTest` 6건 — 기억 밀도 아래 종이의 상태 선택(도착 우선·엽서 수·진행률 미사용)·문구·짧은 화면 숨김 판정과 기존 이동 콜백 연결. 실제 그림·이동은 실기기 QA 대상.
- **실제 production 직접 검증:** 도착·D-day·진행률·그룹화, 실패·취소 뒤 개봉 중 표시를 풀어 재시도하게 하는 가드.
- **간접 검증:** **묶음 전체를 한 번에 개봉하는 DB 호출과 화면 자정 연결은 구조 검사가 유일한 자동 방어선**이야.
- **현재 믿어도 되는 것:** 지정 날짜에 대한 계산과 개봉 재시도 가드 규칙.
- **아직 믿으면 안 되는 것:** 실제 ViewModel+Room 묶음 개봉의 원자성(전부 성공하거나 전부 유지), 실제 화면 표시·이동.
- **수동 확인 필요:** 예 — 테스트용 우편의 발송·도착·개봉·갤러리 복귀. 중간 DB 실패의 원자성은 별도 자동검증이 필요해.

근거: [가드와 구조 검사](../../app/src/test/java/com/postcardmemory/ui/futuremail/FutureMailOpeningGuardTest.kt), [production 우체통](../../app/src/main/java/com/postcardmemory/ui/futuremail/FutureMailboxViewModel.kt).

### 기능: 갤러리

- **108일차 연잎 접촉 충돌:** `PondLeafContactTest` 11건. `pondLeafContact` — 실제로 맞닿고 다가갈 때만 충돌(닿지 않음·멀어지는 중은 없음), 법선·접근 속도. `PondController.resolveContacts` — 쉬던 연잎은 충돌 법선 방향으로 `approach×(1+0.75)/2` 속도·다음 단계로 `hits`에 실림, 쏜 연잎도 그만큼 느려짐, 충돌 지점에 수면 물살, 닿지 않으면 아무 변화 없음, 빠를수록 세게·물살도 크게·상한에서 묶임, 같은 쌍(양방향)은 350ms 재충돌 금지, 최대 단계(3) 초과·최소 전달 속도 미만이면 넘기지 않음(물살은 생김), A→B→C 연쇄에서 단계마다 약해짐, 붙잡힌 연잎은 그대로·쏜 쪽만 반사, 날고 있는 연잎은 새 비행 대신 추가 속도(`takePendingVelocity`, 한 번 꺼내면 비워짐), `reset`·등록 해제가 충돌 상태를 비움. 소스 — 비행 루프가 접촉 판정·추가 속도를 쓰고 `finally`로 비행 표시를 끔, 연못일 때 몸체 등록·해제, 맞으면 기존 `runPondFlight`로 날아감, 발사 지점 근접 밀림(`lastImpulse`/`notifyLaunch`) 없음. 재충돌 금지·단계 상한을 끈 변형에서 2건 실제 실패 확인. **보호하지 않는 것:** 실제 튕김·연쇄의 느낌, 화면 위치와 충돌 원의 일치, 활성 그림자 농도, 프레임 성능 — 실기기 QA로만 확인(성능 미측정).
- **108일차 연못 하프톤 수면·기울기:** `PondWaterSurfaceTest` 17건. 순수 계산(`PondWaterField`) — 수위가 오를수록 망점이 늘고(차오름), 다 차면 수면 아래·화면 안에만 있으며, 같은 시각엔 같은 그림이고 시간이 흐르면 움직임, 물살은 중심 근처 망점만 흔듦, 망점 수가 격자 상한 이내, **최대 기울기에서도 도트가 푸른 윗선 위로 삐져나오지 않고 선 바로 밑(16dp)이 비지 않음**, 연잎이 타는 높이(`pondWaterTiltRiseDp`)가 윗선 변화와 같고 기울기 각도 부호가 맞음. 기울기 — 중력→화면 기울기 변환(4개 화면 회전, 감도 ×1.5, ±0.6 묶음), 수면 스프링이 3초 안에 가라앉고 과출렁임 없음·긴 프레임 끊김에도 튀지 않음, 센서 입력 저역 통과, 연잎 스프링이 카드마다 다르게 움직이고 모두 가라앉음, `PondController.waterTilt`가 `reset()`에서 0, 파문 2배 수명 정리. 소스 — 중력 센서(없으면 가속도계)를 ON_RESUME 등록·ON_PAUSE·onDispose 해제·중복 등록 방지, 연잎 기울기 레이어가 위치 측정 안쪽·연잎 그리기 바깥, 수면이 연못 분기에서만 grid 뒤에 그려지고 파문 이벤트를 받으며 `PondRippleOverlay`(청록 동심원) 없음. 회귀 검출 확인 — 물살 계산 끄기, 기울기 부호 뒤집기, 도트 판정을 쏠리기 전 x·옛 격자 시작으로 되돌리기 변형에서 각각 실제 실패. **보호하지 않는 것:** 색감·인쇄 질감·움직임의 느낌, 실제 센서 방향 감각, 프레임 성능·메모리 — SM-S936N 실기기 QA로만 확인(성능 미측정).
- **108일차 연못 중 페이지 잠금:** `GalleryPondPageLockStructureTest` 3건이 `GalleryScreen.kt` 소스로 고정해 — `HorizontalPager`가 `userScrollEnabled = !isPondModeOn`(연못 중 기억 밀도로 스와이프 불가, 끄면 복원), 연못이 켜지면 `LaunchedEffect(isPondModeOn)`이 MONTHLY index로 `animateScrollToPage`, 연못 중엔 페이지 점만 감추고(`showPageIndicator && !isPondModeOn`) 상단 예약 여백은 `showPageIndicator`만 따름. 잠금과 월별 이동을 지운 변형에서 2건 실제 실패 확인. **보호하지 않는 것:** 실제 스와이프 차단 감각·페이지 이동 애니메이션·스크롤 위치 유지 — SM-S936N 실기기 QA로만 확인했어.
- **108일차 놀이 모드 상단 장면 퇴장:** `GalleryTopSceneStructureTest` 2건이 `GalleryScreen.kt` 소스로 고정해 — `GalleryRetroClock`(시계·양손·커피 장면 전체)은 한 곳에서만 그리고, `playMode == GalleryPlayMode.NONE` 조건 하나의 `AnimatedVisibility` trailing lambda 안에 있으며, 퇴장은 위로 slide(`-fullHeight`) + `shrinkVertically`, 복귀는 같은 길의 slide + `expandVertically`, 네 전환이 모두 공용 `galleryTopSceneTween()`(450ms `FastOutSlowInEasing`)을 씀. 조건을 `!isPondModeOn`으로 바꾼 변형에서 실제 실패를 확인했어. **보호하지 않는 것:** 실제 움직임·끊김, 쉼터·쫑쫑컵 무대 높이가 바뀌는 450ms 동안의 카드 동작, 스크롤 위치 유지 — SM-S936N 실기기 QA로만 확인했어.
- **108일차 연못(연잎 위 우표·최신 10장):** `PondPostcardSelectionTest` 3건이 `pondPostcardsFor`를 직접 호출해 고정해 — 여러 달에 걸친 15장에서 달별이 아니라 전체 `capturedAt` 최신 10장, 10장 미만·0장이면 있는 만큼, 같은 날짜는 id 큰 쪽 먼저이고 입력(갤러리 정렬) 순서와 무관. `GalleryMonthlyGridStructureTest`에 구조 3건 추가 — pager가 연못일 때만 `pondPostcardsFor(postcards)` 목록을 넘기고 연못이면 월 섹션(헤더·장수)을 만들지 않으며 별도 `pondGridState`를 씀 / 연잎은 페이지에서 연못이 켜진 동안만 한 번 decode해 넘기고, `StampCard`의 `graphicsLayer` 안쪽·`pointerInput` 앞에서 그림 / 연못을 켜면 검색을 닫음. 기존 `monthlyGridItem_…` 테스트에 연못 분기 날짜 줄 없음(`dateLabelOverride = ""`) 단언을 더했어. **보호하지 않는 것:** 연잎·우표의 실제 모양과 비율, 회전·움직임 동기화, 월별 스크롤 위치 복원, 메모리 — 이들은 SM-S936N 실기기 QA로만 확인했어.
- **107일차 4차 극단값 수정:** `createPlayStageCardSpec`의 seed가 `abs(Int)`라 해시가 `Int.MIN_VALUE`일 때 음수로 남아 `jumpEvery = 0`(걷기 루프 `% jumpEvery`에서 ArithmeticException)·`walkMillis` 음수가 되던 결함을 `playStageSeed`(Long으로 넓혀 abs)로 고쳤어. 재현 입력은 엽서 id 108,841,867·index 9(실사용 id로는 도달 불가 수준). `GalleryPlayStageZoneTest`가 seed 경계값(0, ±, `Int.MAX_VALUE`, `Int.MIN_VALUE`), 재현 입력의 범위, 그리고 수정 전 계산 복사본과 id 1~2000×모든 자리×장수 1~10 + 고정 시드 큰 id 2만 개에서 **필드 하나까지 같은지**를 고정해. 옛 Int abs로 되돌린 변형에서 2건이 실제로 실패하는 것도 확인했어.
- **107일차 3차 무대 보호 보강:** `GalleryPlayStageZoneTest` 7건이 공용 무대의 두 모드 분기를 직접 호출해 고정해 — 쉼터(`raceEnabled = false`)는 모든 카드가 `FULL_STAGE`, 쫑쫑컵은 앞 `RACE_MAX_RACERS`(3)장이 `RACE_PADDOCK`·나머지가 `RACE_SPECTATOR`, 패독만 좌우 범위가 출발선 쪽 절반, 쉼터 바닥은 높이 60%부터, 쫑쫑컵은 관중이 위·패독이 아래 절반, `createPlayStageCardSpec`은 같은 입력에 같은 값이고 조정 범위 안(빈 무대 `count = 0` 포함). 이를 위해 `StageMovementZone`·`movementZoneFor`·`zoneBoundsX`·`stageFloorY`·`RACE_MAX_RACERS`만 private → internal로 바꿨고 계산은 그대로야. 쉼터 분기를 일부러 깨뜨린 변형에서 `shelter_everyCardWandersTheFullStage`가 실제로 실패하는 것도 확인했어. `GalleryPlayModeTest` 2건은 `GalleryPlayMode` 이름 목록(`NONE`/`POND`/`SHEEP_RANCH`/`RACE`)과 `valueOf("SHEEP_RANCH")` 복원을 고정해. **보호하지 않는 것:** 실제 카드 애니메이션·제스처·레이스 진행 연출·쉼터 바닥 그림·`PlayModeSaver` 자체(private, 화면 안에서만 쓰임 — enum 이름 계약으로 간접 보호).
- **107일차 식별자 정리:** `GalleryViewSelectionStructureTest`의 기대 문자열 2곳만 새 식별자로 갱신(`GalleryQuickSelectItem.DONGGEULI_SHELTER`, `R.drawable.quick_select_shelter_hand`). `GalleryPlayMode.SHEEP_RANCH`는 저장 상태 호환 때문에 그대로라 기대 문자열에도 남아. @Test 수·검사 방식·보호 범위 변화 없음(96 suite / 902 tests). 이름이 바뀐 놀이 무대 파일(`GalleryPlayStage*.kt`, `PostcardRace*.kt`)을 직접 검사하는 JVM 테스트는 전후 모두 없어 — 동작 동등성은 컴파일과 순수 이름 변경 diff로만 확인했어.
- **105일차 명칭 전환:** `GalleryViewSelectionStructureTest`의 접근성 기대 문자열을 `양떼목장` → `동글이 쉼터`로 변경. 해당 파일 @Test 11개 유지, 검사 방식은 소스 문자열 구조 검사 그대로야. 양팔 든 동글이와 엽서 합성은 첫 시안 구현이며, 손끝 정렬·실제 렌더·사진 가독성·변형 결과는 이 구조 테스트가 보호하지 않아. 좁은 중앙 슬롯 방식은 사용하지 않아.
- **105일차 최종 로컬 실행:** 격리 환경의 저장소 접근 차단을 확인한 뒤 권한 실행으로 `assembleDebug`/`testDebugUnitTest` 성공. 최신 XML 96 suite / 902 tests, failure/error/skip 0. 위 명칭 테스트 11개와 GalleryQuickSelectFanTest 14개 포함. 실제 기기 QA/instrumentation/CI 성공을 의미하지 않아.
- **보호 수준:** 중간.
- **현재 보호하는 테스트:** `GallerySearchFilterTest`, `GalleryCalendarCellsTest`, `GalleryMemoryDensityTest`, `GalleryPagerTargetIndexTest`, `GalleryRetroClockTest`, `GalleryShakeDetectorTest`(84일차), `GalleryRandomPostcardOverlayTest`(84일차), `GalleryQuickSelectFanTest`(88일차), 보기 선택·월 grid·퀵 셀렉트 연결 구조 테스트, `GalleryPaperBackgroundStructureTest`(89일차 종이 배경 구조).
- **실제 production 직접 검증:** 검색 결과·순서 유지, 달력 칸, 월별 엽서 수, 기억밀도 막대 높이 비율(93일차 비례형: 1장마다 증가, 20장 = 꽉 참, 초과는 그대로)·20장 초과 표시 조건·중성펜 획(같은 seed면 같은 획, 막대 사각형에서 1.5dp 이내), 페이지 목표 index, 시계 표시 계산, 흔들림 판정(합성 가속도 sample로 정지·약한 흔들림·한쪽 충격·화면 회전 미발동, 명확한 흔들기 1회 인정, cooldown 중 무시·종료 후 재인정), 균등 랜덤 선택(후보 0/1/범위), overlay 날짜 문구(`capturedAt` 월·일), overlay 중 재흔들기 시 엽서 유지, overlay 배치(엽서가 화면 안·문구 자리·손이 화면 아래까지 닿고 왼쪽 귀퉁이를 집음), 퀵 셀렉트 단계 전이(닫힘→펼치는 중→펼침→닫히는 중, 같은 방향 연타는 재시작 없음, 도중 반대 요청은 방향만 전환, 펼침 완료 전·닫히는 중 탭 무효, 연타해도 기능 실행 1회)와 부채 배치(손 5개·슬롯 중복 없음, 아래→위 순서·가운데 0°·회전 ±20° 이내, 맨 아래 블록 높이, 닫힌 묶음이 오른쪽 끝에 숨고 닫힌 자리만 더 내려앉음, 젖힘은 아래 방향, stagger 짧음, 작은 화면 각도 clamp, 이웃 손 터치 영역 비겹침·높이 46dp 이상, 이웃 블록 간격 64dp 이상).
- **간접 검증:** **보기 선택·drawer·월 grid·퀵 셀렉트(기존 callback 5종·노출 조건·뒤로가기·바깥 탭·손 자산·접근성 이름)·종이 배경(타일 drawable 1회 참조, 가로·세로 Repeated와 같은 배율, pager 밖·header 아래 한 레이어, 페이지 자체 배경 없음, 시계 header 불투명)의 UI 배선은 구조 검사 중심의 유일한 자동 방어선**이야.
- **현재 믿어도 되는 것:** 테스트 입력에 대한 검색·집계·달력·표시 계산.
- **아직 믿으면 안 되는 것:** 실제 선택·drag·스크롤·보기 전환·카드 animation·동글이 쉼터/쫑쫑컵/연못 놀이 동작. 실제 센서 감도·센서 등록/해제 lifecycle·흔들기 비활성 조건 배선·overlay 등장 animation·손 이미지 위치·커피 김 움직임, 퀵 셀렉트 손의 실제 렌더링·회전된 터치 판정·연출 리듬·PNG 안 블록 좌표의 정확도, 종이 질감의 농도·이음매 가시성·header 가림, 기억밀도 중성펜 선의 실제 화면 인상(굵기·농도·손떨림·"+" 표시)은 자동 테스트가 없고 실기기 QA로만 확인했어.
- **수동 확인 필요:** 예 — 3열 목록, 검색, 보기 전환, 카드 진입, 해당 작업에서 바뀐 놀이 동작 확인.

근거: [검색 테스트](../../app/src/test/java/com/postcardmemory/ui/gallery/GallerySearchFilterTest.kt), [production 갤러리](../../app/src/main/java/com/postcardmemory/ui/gallery/GalleryScreen.kt).

### 기능: 스티커 / 테이프 / 도장 / 낙서

- **보호 수준:** 중간 — 데이터·수치 범위는 강함.
- **현재 보호하는 테스트:** `LabelStickerItemTest`, `MaskingTapeItemTest`, `TextStickerItemTest`, `PostcardSealItemTest`, `SealInkWearTest` 5건, `SealStampSessionTest` 10건, `PhotoStickerPlaceSessionTest` 20건·`LabelStickerPlaceSessionTest` 10건·`TextStickerPlaceSessionTest` 7건·`MaskingTapePlaceSessionTest` 16건·`PhotoStickerCutoutBoundsTest` 9건(87일차), `PhotoStickerEdgeStyleTest` 29건(85일차), `DoodleStrokeTest`, `DoodleLineSnapTest`, 위치·export 계산 테스트. instrumentation `PhotoStickerEdgeStyleInstrumentedTest` 7건(85일차, 미실행).
- **실제 production 직접 검증:** 저장 형식·옛 값 호환, 위치/크기, 선 스냅, 지우개 충돌 계산, 테이프 윤곽점 등. 도장은 같은 id의 잉크 결손 결정성·서로 다른 id의 차이·결손값 범위·압력별 결손량과, 조준→찍기 상태 전이·중복 생성 방지·취소·상태 정리·위치/크기/회전 보존·크기 제한·preview/final id 일치·직렬화 round-trip·조준점 clamp를 직접 검사해.
- **간접 검증:** **생성·편집 toolbar·다이얼로그 배선은 구조 검사 중심**. `SealStampSessionTest`·`PhotoStickerPlaceSessionTest`는 순수 상태 객체를 직접 검사하지만 Compose pointer 입력, 신문지 손·핀셋 손 animation, 진동, 실제 undo 연결, 조준 취소 시 원본 파일 정리까지 실행하지는 않아. 배경제거의 성공·실패·취소는 172일차 `StickerCutoutViewModelTest`가 실제 ViewModel로 확인해.
- **현재 믿어도 되는 것:** 검사한 꾸미기 데이터와 기하 계산의 경계 조건, 한 번의 도장 찍기 상태에서 최종 도장이 중복 생성되지 않고 조준 속성이 저장 가능한 `PostcardSealItem`으로 이어지는 규칙. 85일차 사진 스티커 오림: 스타일 필드가 없거나 알 수 없는 값·깨진 seed는 예외 없이 DEFAULT/미지정으로 읽힘, 같은 seed는 같은 모양, 가위 오림·찢은 종이의 실제 출력은 golden 값으로 고정(바뀌면 기존 스티커 모양 변경), 외곽이 스티커 박스 안에 머물고 사진을 침범하지 않음, 폴라로이드 하단 여백, 찢김의 돌기 억제와 흰 단면 띠 최소 폭, 잡지 망점 강도 상한과 가위 오림과의 구분.
- **아직 믿으면 안 되는 것:** 실제 터치·pinch·회전, 신문지 손이 목표점에 닿는 화면 결과·animation timing·haptic, 실제 undo 한 건 연결, 사진 URI 영속성, 실제 배경제거 결과. 사진 스티커 오림의 `PhotoStickerItem` 직렬화 왕복·복제 시 style/seed 유지·누끼 중 스타일 보존은 Uri 때문에 JVM에서 만들 수 없어 instrumentation 7건으로 작성했지만 아직 실행하지 않았어. 스타일 변경의 undo/redo는 기존 스냅샷 경로(`recordStickerSnapshotForUndo`)를 그대로 쓰며 전용 자동 테스트는 없고 사용자 실기기 QA로 확인했어.
- **하단 세부 선택줄(101일차):** 사진·배경·스티커·테이프·낙서 다섯 탭의 `EditorSubcategoryNavBar`는 종이 띠 라벨(`PaperLabelSubcategoryNavRow`)로 그려. 구조 테스트가 다섯 호출부 위치, 단색 채움·둥근 선택 상자 부재, 최소 44dp 터치 영역, 선택 시 월 라벨과 같은 바랜 갈색 필터(102일차, 이전 코랄)·미선택 연회색 필터, 펜 고리 부재를 고정하고, 순수 계산 테스트가 띠가 칸 안·터치 영역보다 낮게 놓이는지와 빠끔 얼굴이 띠 폭 안·선택줄 위 여백 안에서 앞발만 띠 가장자리에 걸치는지, 얼굴이 줄당 하나이고 선택 칸에서 시작하는지, 건너가기 높이가 출발·도착에서 0이고 가운데가 가장 높으며 가는 방향으로 기울었다 똑바로 서는지를 검사해. 실제 그림(색감·찌그러짐·얼굴 크기)과 애니메이션 속도·느낌, 탭 반응은 자동 검증하지 않아 실기기 QA로 확인해.
- **상위 기능줄(102일차):** `EditorBottomTabBar`의 7개 기능 그림은 잡지 오림 PNG(`drawable-nodpi/editor_cutout_*.png`)야. (154일차에 글자를 적은 천 라벨로 바뀌었고 171일차에 PNG를 앱에서 뺐어. 이 항목은 당시 기록이야.) 구조 테스트가 기능명 순서·오림 삽화 순서 일치·Material 아이콘 부재·칸 전체 접근성 설명·단일 호출부의 pager 상태·콜백 전달을 고정해. 그림 크기(투명 여백 자동 제거 후 공통 상자에 비율 맞춤)·색감·세트감·선택 표시와 하단 메뉴 바닥 종이 질감 이음새는 자동 검증하지 않고 실기기 QA로 확인했어.
- **스티커 통(110일차):** 엽서와 독립된 사진 스티커 보관함(`utils/StickerStashStorage.kt`, `filesDir/sticker_stash/`). `StickerStashStorageTest` 13건이 TemporaryFolder 실제 파일 입출력으로 검사해: 담은 조각이 목록을 새로 읽어도 원본·누끼·오림 스타일·seed·뒤집기와 함께 돌아옴, 최근 순 정렬, **원본 엽서를 production `cleanupPostcardOwnedAssets`로 지워도 통의 복사본 유지**, **통에서 빼도 엽서 원본 파일 유지**, 목록 쓰기 실패·원본 읽기 실패(권한 소실 예외 포함)·빈 파일·그림 판독 실패·누끼 복사 실패 때 목록 변화와 남는 조각 파일이 0, 같은 그림·같은 모양 중복 거절, 60개 상한, 빼기의 목록 쓰기 실패 시 항목·파일 유지, 경로 모양 id 거절, 파일이 사라진 항목은 숨기되 해석 못 한 줄은 보존, 위험한 확장자는 `.jpg`로 대체. 목록 쓰기 실패 정리와 빼기 순서를 지운 변형에서 2건 실제 실패 확인 후 해시 일치 원복. `PhotoStickerPlaceSessionStashTest` 7건은 미리 만든 누끼로 조준을 시작하면 배경제거 요청 없이 켜고 끄기만 되고, 붙이면 누끼가 그대로 들어가며, 취소·교체·손 연출 중 거절 때 원본과 누끼 복사본을 둘 다 정리 대상으로 돌려주는지 검사해(누끼 전달을 지운 변형에서 4건 실패 확인 후 원복). `StickerStashWiringStructureTest` 11건은 소스 구조로 사이드바 뒤로가기 순서(보관함 → 달력 → 닫기), 다시 열면 달력부터·목록 재읽기, 보관함 동안 보던 월 보존(`SaveableStateProvider`), 사이드바가 열려 있고 움직임 끄기가 아닐 때만 파우치 애니메이션·graphicsLayer 안에서만 읽기, 파우치 종이를 크기가 정해질 때 한 번만 비트맵으로 굽기(실기기 QA의 사이드바 버벅임 수정), 통 알림이 엽서 위가 아니라 하단 메뉴 위에 뜨기, 빼기 확인 다이얼로그, 에디터 4번째 칸과 사진 칸 전환 뒤 꺼내기, 핀셋 접촉 때 오림 모양 입히기, 꺼내기가 엽서 소유 경로로만 복사하고 통 파일을 지우지 않음, 엽서 삭제·고아 진단·디렉터리 계약이 통 폴더를 모름을 고정해. **보호하지 않는 것:** DetailViewModel의 실제 담기·꺼내기 실행(Uri·ContentResolver라 JVM 불가), 실제 SAF 권한, 파우치·보관함 화면 모습·흔들림 느낌·작은 화면 스크롤, 실제 핀셋 붙이기 뒤 이동·회전·크기 조절, 재사용 엽서 삭제 — 실기기 QA 대상이야. 파우치·보관함 종이는 임시 코드 그림이라 최종 자산 교체 때 다시 확인해야 해.
- **공유·파일 내보내기 앞면 조립(123일차):** `PostcardFrontOverlaysAssemblyTest`(입력값)·`PostcardFrontRenderLifecycleTest`(생성·출력·해제 순서)·`PostcardFrontExportRoutingStructureTest`(연결 구조)가 보호해. 실제 픽셀과 파일 결과는 자동 검증하지 않아.
- **되돌리기 기록(122일차):** 도장·텍스트 스티커·마스킹테이프·라벨 스티커·낙서의 기록 규칙은 `DecorationEditHistoryTest`가 직접 실행해 검사하고, `DecorationKindHistoryBehaviorTest`(replica 중심)와 `DecorationEditHistoryWiringStructureTest`(구조)가 ViewModel 연결을 간접 보호해. 실제 버튼·제스처와 연결된 실행은 자동 검증하지 않아. 사진 스티커 기록과 사진 위치·크기 기록은 이 클래스를 쓰지 않아.
- **수동 확인 필요:** 예 — 추가·이동·회전·크기·삭제·되돌리기와 재진입/공유 결과.

근거: [되돌리기 기록 테스트](../../app/src/test/java/com/postcardmemory/ui/detail/DecorationEditHistoryTest.kt), [스티커 통 저장 테스트](../../app/src/test/java/com/postcardmemory/utils/StickerStashStorageTest.kt), [스티커 통 화면 연결 구조 테스트](../../app/src/test/java/com/postcardmemory/ui/gallery/StickerStashWiringStructureTest.kt), [상위 기능줄 구조 테스트](../../app/src/test/java/com/postcardmemory/ui/detail/EditorBottomTabBarStructureTest.kt), [하단 세부 선택줄 종이 라벨 테스트](../../app/src/test/java/com/postcardmemory/ui/detail/PaperLabelSubcategoryNavTest.kt), [사진 스티커 오림 테스트](../../app/src/test/java/com/postcardmemory/ui/detail/PhotoStickerEdgeStyleTest.kt), [사진 스티커 오림 instrumentation](../../app/src/androidTest/java/com/postcardmemory/PhotoStickerEdgeStyleInstrumentedTest.kt), [도장 찍기 상태 테스트](../../app/src/test/java/com/postcardmemory/ui/detail/SealStampSessionTest.kt), [스티커 핀셋 붙이기 상태 테스트](../../app/src/test/java/com/postcardmemory/ui/detail/PhotoStickerPlaceSessionTest.kt), [도장 잉크 결정성 테스트](../../app/src/test/java/com/postcardmemory/ui/detail/SealInkWearTest.kt), [낙서 테스트](../../app/src/test/java/com/postcardmemory/utils/DoodleStrokeTest.kt), [배경제거 테스트](../../app/src/testDebug/java/com/postcardmemory/ui/detail/StickerCutoutViewModelTest.kt).

### 기능: 카메라 / 사진 처리

- **보호 수준:** 약함.
- **현재 보호하는 테스트:** `ProvisionalFileTest`가 임시 파일 실패 정리의 일부 공통 규칙을 보호해. 107일차 4차부터 촬영 사진 자르기·스티커 내보내기·API 28 미만 렌더링이 함께 쓰는 EXIF 방향표를 `ExifOrientationTest`(JVM 3건 — 회전·반전 7종, NORMAL·UNDEFINED·잘못된 값은 무변환, 가로세로 뒤바뀜 4종)가, 실제 Bitmap 회전 결과를 `ExifOrientationInstrumentedTest`(SAFE 1건 — 예전 행렬과 픽셀 비교, 실기기 실행 0회)가 고정하고, 사진 스티커·테이프 원본 복사 확장자를 `ImageFileExtensionTest`(JVM 3건)가 고정해. 172일차부터 `CameraViewModelTest`가 촬영 파일을 받은 뒤의 자르기·저장·취소·실패를 실제 ViewModel로 검사해. 셔터와 색 추출의 실제 경로 테스트는 여전히 없어.
- **실제 production 직접 검증:** 공통 임시 파일 helper 수준.
- **간접 검증:** 배경제거 취소는 분리기만 가짜로 바꾼 실제 ViewModel로 확인해. 카메라나 ML Kit 자체 실행은 없어.
- **현재 믿어도 되는 것:** helper가 검사한 실패 정리 규칙만.
- **아직 믿으면 안 되는 것:** 촬영부터 crop·Bitmap 압축·DB 등록·URI 복사·EXIF 회전까지 전체 과정.
- **수동 확인 필요:** 예 — 테스트용 촬영, 회전 사진 crop, 취소, 결과 재진입과 사진 표시 확인.

근거: [임시 파일 테스트](../../app/src/test/java/com/postcardmemory/utils/ProvisionalFileTest.kt), [카메라 production](../../app/src/main/java/com/postcardmemory/ui/camera/CameraViewModel.kt).

### 기능: 앱 시작

- **보호 수준:** 약함.
- **현재 보호하는 테스트:** `AppIntroMessageLogicTest`, `AppIntroVisitPostmarkStructureTest`, `AppIntroStampHandLogicTest`(100일차), `IntroFilmPlanTest`·`VisitPreviousDayTest`·`VisitHistoryLoadDaysTest`(133일차), 방문 파일·임시 파일 정리 helper 테스트.
- **실제 production 직접 검증:** 인트로 문구 선택, 손 도장 재생 판정(`shouldPlayIntroStampHand` — 실제 방문 저장소로 같은 날 첫 실행만 재생), 방문/정리 helper, 133일차 날짜 필름 계획(칸 순서·이동 칸 수·이동 시간·타임라인)과 지난 칸 소인 판정(달력 방문 표식 + `visit_record` 직전 방문일만 방문, 판별 불가는 소인 없음), 읽기 전용 표식 조회. 손이 들어오는 모양·접촉 시점·진동, 필름의 실제 화면 이동과 전환 체감 시간은 실기기 감각 QA 영역이야.
- **간접 검증:** **앱 시작 시 방문 호출·인트로 표시 연결은 구조 검사가 주된 자동 방어선**이야.
- **현재 믿어도 되는 것:** 문구 선택과 개별 helper 규칙.
- **아직 믿으면 안 되는 것:** Application부터 Activity·인트로·갤러리로 이어지는 실제 시작과 DI(필요한 객체를 연결하는 설정).
- **수동 확인 필요:** 예 — 정상 시작·재실행·백그라운드 복귀와 인트로 중복 표시 확인.

근거: [인트로 구조 검사](../../app/src/test/java/com/postcardmemory/ui/intro/AppIntroVisitPostmarkStructureTest.kt), [앱 시작](../../app/src/main/java/com/postcardmemory/MainActivity.kt).

### 기능: navigation — 화면 이동

- **보호 수준:** 약함.
- **현재 보호하는 테스트:** `DetailScreenExitSaveTest`(실제 화면의 시스템 뒤로가기·상단 뒤로 버튼이 저장이 끝난 뒤에만 화면을 닫는지)와 달력 내부 탐색 단계의 순수 함수 검사. 실제 NavHost 이동 테스트는 없어.
- **실제 production 직접 검증:** 내부 탐색 상태 계산 일부만.
- **간접 검증:** `PendingSaveViewModelTest`가 `ViewModelStore`를 비워 화면이 사라진 상황을 만들어.
- **현재 믿어도 되는 것:** 검사한 내부 단계 계산.
- **아직 믿으면 안 되는 것:** 실제 뒤로가기·이동 경로·화면 제거·빠른 연속 입력에서의 저장 순서.
- **수동 확인 필요:** 예 — 아이콘/시스템 뒤로가기, 갤러리↔상세↔카메라/우체통 이동 확인.

근거: [실제 화면 이탈](../../app/src/testDebug/java/com/postcardmemory/ui/detail/DetailScreenExitSaveTest.kt), [navigation production](../../app/src/main/java/com/postcardmemory/MainActivity.kt).

### 기능: ViewModel / lifecycle — 화면 상태가 살아 있는 시간

- **보호 수준:** 중간.
- **현재 보호하는 테스트:** `PendingSaveViewModelTest`, `DetailScreenExitSaveTest`, `ExitSaveTimeoutTest`, `PendingStyleSaveCoverageStructureTest`, 실제 ViewModel 계측 4개.
- **실제 production 직접 검증:** 저장 timeout helper, 배경색·뒷면 일부 ViewModel 저장 시나리오가 계측으로 작성돼 있어. 98일차부터 `DetailViewModel`에 선언된 `Job?` 필드 전체를 소스에서 뽑아 `awaitPendingStyleSaves()`의 join 목록과 대조하는 구조 테스트가 있어 — 새 저장 Job을 목록에 넣지 않으면 실패하고, 의도적 예외(`draftAutosaveJob`: join 대신 cancel + `persistDraftNow()` 즉시 저장)는 이유와 대체 처리 존재까지 함께 확인해. 숫자·이름 목록을 고정하지 않아. Job 필드 없이 바로 launch하는 저장은 잡지 못해.
- **172일차 실제 검증:** 저장 6종·완료 저장·초안을 기다린 뒤 나가는지, 기다리지 않으면 무엇이 사라지는지, 2초 상한 뒤에도 느린 저장이 끝나는지, 백그라운드로 갈 때 초안을 바로 쓰는지. 프로세스 종료는 검사하지 않아.
- **현재 믿어도 되는 것:** 위에 적은 이탈 순서와 저장 결과.
- **아직 믿으면 안 되는 것:** 강제 종료, 화면 회전 중 상태, 실제 기기의 느린 저장소.
- **수동 확인 필요:** 예 — 편집 후 뒤로가기·회전·백그라운드 복귀·재진입. 강제 종료/저장 실패는 별도 안전한 테스트 환경의 후속 후보야.

근거: [실제 helper 테스트](../../app/src/test/java/com/postcardmemory/ui/detail/ExitSaveTimeoutTest.kt), [현재 이탈 저장](../../app/src/main/java/com/postcardmemory/ui/detail/DetailViewModel.kt).

### 기능: 실제 Compose interaction — 버튼·터치 조작

- **보호 수준:** 약함 (뒷면 표시 3건은 81일차부터 실제 통과, 나머지 편집 상호작용은 여전히 공백).
- **현재 보호하는 테스트:** 뒷면 Compose UI 3개(`PostcardBackRenderingTest`)와 여러 UI 구조 검사.
- **실제 production 직접 검증:** 뒷면 표시·캡처·글자 측정용 Compose를 실행하는 테스트가 있어. 80일차 emulator(API 37) 첫 실행에서는 3건 전부 `NoSuchMethodException: android.hardware.input.InputManager.getInstance`로 실패했어(Espresso가 `onIdle` 처리 중 쓰는 hidden API가 이 API 레벨과 안 맞는 test infrastructure 문제, production 문제 아님). **81일차에 `espresso-core`를 3.5.1→3.7.0, `androidx.test.ext:junit`을 1.1.5→1.3.0으로 두 테스트 dependency만 올려 이 hidden API 호출을 제거했고, 검증 전용 emulator(API 37)에서 3/3 통과를 확인했어.**
- **간접 검증:** **대부분의 편집 버튼·toolbar·picker·dialog는 구조 검사가 유일한 자동 방어선**이야. 83일차 도장 조준·찍기 10건과 87일차 사진·라벨·텍스트 스티커·마스킹테이프 조준·붙이기 53건은 실제 Compose gesture가 아니라 UI가 사용하는 순수 `SealStampSession`·`PhotoStickerPlaceSession`·`LabelStickerPlaceSession`·`TextStickerPlaceSession`·`MaskingTapePlaceSession` 상태 전이와 테이프 쓸기 경로 계산을 검사해.
- **현재 믿어도 되는 것:** 선언·호출 형태가 유지되는지, 그리고 뒷면 Compose 표시·캡처·글자 측정 3건은 API 37 emulator에서 실제로 통과한다는 것.
- **아직 믿으면 안 되는 것:** 구조 검사 통과가 실제 클릭·drag·포커스·키보드·접근성·화면 크기별 정상 조작을 증명한다는 해석. 뒷면 3건 외 나머지 편집 버튼·제스처는 여전히 자동 실행 검증이 없어.
- **수동 확인 필요:** 예 — 해당 변경의 실제 버튼과 gesture, 비활성 상태, 작은 화면·키보드 겹침 확인.
- **과거 emulator 환경 메모(당시 기록, 현재 실행 절차 아님):** 81일차 무렵 draw/capture 계열 instrumentation은 emulator가 `mWakefulness=Asleep`이면 실제 draw pass가 없어 저장 timeout이 날 수 있었어(production 문제 아님). 로컬 emulator는 2026-10-03 폐기됐고 `PostcardBackRenderingTest`는 `CONDITIONAL`이라 실사용 기기에서 실행하지 않아.

근거: [Compose 계측](../../app/src/androidTest/java/com/postcardmemory/PostcardBackRenderingTest.kt), [구조 검사의 한계와 이유](../../app/src/test/java/com/postcardmemory/testsupport/StructureTestSource.kt).

## replica와 구조 테스트를 유지해서 읽는 법

핵심 DetailViewModel replica 25건은 172일차에 실제 ViewModel 시험으로 바꾸고 지웠어(맨 위 절). 남은 복제 모형은 `DecorationKindHistoryBehaviorTest`(12건)와 `ConfirmedStickerAssetProtectionTest`의 이력 모형이야. **설계 의도를 설명하지만 실제 production 동작의 직접 증거는 아니야.**

구조 테스트 167건도 역할을 나눠 읽어야 해. migration 등록, 공용 component 사용, 의존 관계처럼 형태가 계약이면 유효한 안전망이야. 버튼 반응·화면 갱신·레이어 결과를 대신 검사하면 간접 보호에 머물러. 직접 테스트와 구조 테스트를 묶어 볼 수는 있지만, 테스트 개수를 합쳐 보호가 강해졌다고 판단하지 않아.

## 자동 실행 여부

**80일차부터 바뀐 사실:** `feature/photo-sticker`에 push하거나 pull request를 열면 GitHub Actions(`.github/workflows/android-ci.yml`)가 다음을 자동 실행하고, 실제로 통과를 확인했어(2026-09-21, run 35563162247).

| 항목 | 자동 실행 | 근거 |
|---|---|---|
| JVM unit test 전체 (`testDebugUnitTest`, 현재 1003개) | 예 — GitHub Actions에서 실제 자동 실행 확인됨 | 현재 1003개는 116일차 PR #4 병합 후 main CI run `40490392658`(`9e15ed7`) 성공. 이전 기록: 888개 기준 CI run `37911387665`(`1215e7d`) 성공, 895개는 CI run `38113444475`(`c0cf2c7`) 성공, 898개는 CI run `38236877420`(`d57107d`) 성공, 900개는 CI run `38238956502`(`e5fd585`)·`38241161177`(`a08d39c`) 성공, 901개는 CI run `38246874690`(`819d75e`) 성공, 902개는 CI run `39114320761`(`26a6fbb`) 성공, 911개는 로컬 911/911 통과(CI는 push 후 확인) |
| `assembleDebug` (앱 빌드) | 예 — 자동 실행 확인됨 | CI 성공 로그 |
| `assembleDebugAndroidTest` (Android 테스트 코드 컴파일) | 예 — 자동 실행 확인됨 | CI 성공 로그. **테스트 코드가 최신 소스 기준으로 컴파일된다는 뜻이지, 실제 Android 환경에서 실행됐다는 뜻이 아니야.** |
| instrumentation 21개가 CI(GitHub Actions)에서 자동 실행 | 아니오 | CI에는 emulator가 없어 `connectedDebugAndroidTest`를 넣지 않았어. 과거 실제 실행은 로컬 검증 전용 emulator에서만 확인됐어(아래 참고, 그 emulator는 2026-10-03 폐기). 원격 CI의 격리된 instrumentation 환경은 후속 후보야. |
| Android Lint (`:app:lintDebug`) | 예 — 173일차에 편입 | 오류만 필수 체크를 실패시킨다. 실제 CI 결과는 해당 PR의 `build-and-test` 실행에서 확인한다. |

79일차에는 이 표의 모든 항목이 "아니오"였어. 79일차 조사와 80일차 도입 과정은 [CI-AUDIT-79.md](archive/audits/CI-AUDIT-79.md), [CI-AUDIT-80.md](archive/audits/CI-AUDIT-80.md)를 확인해. **instrumentation의 "컴파일 자동검증됨"과 "CI에서 자동 실행됨"은 서로 다른 사실이니 혼동하면 안 돼.**

**같은 날 추가로 확인된 사실 — instrumentation 10건 최초 실제 실행(CI 아님, 로컬 emulator):** 80일차에 사용자가 Android Studio에서 테스트 전용 AVD `PostcardMemory_Test`(API 37)를 직접 부팅했고, `adb devices -l`로 실사용 기기가 없고 `emulator-5554` 하나만 연결된 것을 실행 전마다 재확인한 뒤 로컬 Gradle(`connectedDebugAndroidTest`)로 10건을 처음 실제 실행했어.

- **1차 결과: 5/10 성공.** `PostcardBackMigrationTest`(1/1), `PostcardBackSaveTest`(2/2), `PostcardBackgroundColorSaveRaceTest`(2/2)는 성공. `PostcardBackRenderingTest`(0/3)와 `PostcardFullMigrationChainTest`(0/2)는 실패.
- `PostcardFullMigrationChainTest` 실패는 **재현 가능한 실제 production Room migration 버그**였어(`message`/`futureMailDeliverAt`/`envelopeStyle` 세 컬럼의 migration SQL DEFAULT 선언이 entity/schema export와 어긋남). `PostcardDatabase.kt`의 관련 3개 migration SQL을 최소 수정(버전 증가·새 migration 없음, 기존 데이터 영향 없음)한 뒤 재실행해 **2/2 통과**로 확인했어. 상세 원인·diff는 [CI-AUDIT-80.md](archive/audits/CI-AUDIT-80.md)에 있어.
- `PostcardBackRenderingTest` 3건은 수정 전후 동일하게 실패해. 원인은 `NoSuchMethodException: android.hardware.input.InputManager.getInstance` — API 37이 최신 SDK라 현재 Espresso/androidx.test 버전과의 test infrastructure 호환 문제로 분류했고, production 문제가 아니라서 손대지 않았어.
- **최종(수정 후) 재실행: 7/10 성공, 3/10 실패(test infrastructure), 0 skipped.** 이 3건은 위 "실제 Compose interaction" 항목과 "Room database / migration" 항목의 등급·근거에 반영해야 할 최신 사실이었고(81일차에 해결, 아래 문단 참고), 각 항목에도 반영했어.
- 이 실행은 GitHub Actions CI가 아니라 **로컬**에서 사용자가 준비한 emulator 위에서 이뤄졌어 — 위 표의 "instrumentation이 CI에서 자동 실행"은 여전히 "아니오"인 게 맞아.

**81일차 추가 확인 — Espresso/API 37 수정 후 전량 재실행(CI 아님, 검증 전용 로컬 emulator):** `da78619`에서 `espresso-core`를 3.7.0으로, `androidx.test.ext:junit`을 1.3.0으로 올려 위 `PostcardBackRenderingTest` 3건 실패 원인이던 hidden API 호출을 제거했고, 같은 커밋에서 `PostcardDeletionOrchestrationTest` 3건(DB 삭제 실패 시 파일 미삭제·DB 행 유지, DB 삭제 성공 시 소유 파일 정리, 재호출 멱등성)을 추가했어. instrumentation 실행 전 `adb devices -l`로 검증 전용 `emulator-5554`만 연결된 걸 재확인했고, **13/13 전부 통과**했어 — `PostcardBackMigrationTest`(1/1), `PostcardFullMigrationChainTest`(2/2), `PostcardBackSaveTest`(2/2), `PostcardBackgroundColorSaveRaceTest`(2/2), `PostcardBackRenderingTest`(3/3), `PostcardDeletionOrchestrationTest`(3/3). 이 실행도 GitHub Actions CI가 아니라 로컬 검증 전용 emulator에서 이뤄졌고, `da78619`·`000e7ce` push 각각의 GitHub Actions run(`35701039918`, `35704566020`)은 JVM unit test·`assembleDebug`·`assembleDebugAndroidTest`(컴파일)만 성공을 확인했을 뿐 emulator instrumentation은 여전히 CI에 포함되지 않아.

**83일차 추가 확인 — 도장 잉크 질감·찍기 상호작용 보호 확대:** `d833c2a`에서 `SealInkWearTest` 5건과 `PostcardOverlayExportLogicTest`의 preview/export seed 연결 1건이 추가돼 JVM 750→756개가 됐고, `0a19187`에서 `SealStampSessionTest` 10건이 추가돼 756→766개가 됐어. 현재 소스 실측과 로컬 결과 XML 모두 766개이며 766/766 통과(실패·오류·skip 0), GitHub Actions run `35977829337`에서 `testDebugUnitTest`·`assembleDebug`·`assembleDebugAndroidTest`가 전부 성공했어. 두 commit 모두 `app/src/androidTest` 변경은 없어 instrumentation은 13개/6파일 그대로고, 83일차 CI의 `assembleDebugAndroidTest` 성공은 실행이 아니라 컴파일 확인이야.

**84일차 추가 확인 — 흔들어서 한 장:** 갤러리 흔들림 판정을 센서 callback에서 분리한 `GalleryShakeDetector`와 균등 랜덤 선택에 `GalleryShakeDetectorTest` 11건, 랜덤 엽서 overlay의 날짜 문구·재흔들기 처리·화면 배치에 `GalleryRandomPostcardOverlayTest` 7건이 추가돼 JVM 766→784개가 됐어. 로컬 결과 XML 784/784 통과(실패·오류·skip 0), `assembleDebug`·`assembleDebugAndroidTest`(컴파일) 성공. `app/src/androidTest` 변경은 없어 instrumentation은 13개/6파일 그대로야. 커피 김 애니메이션은 시각 전용이라 테스트를 추가하지 않았어.

**85일차 추가 확인 — 사진 스티커 오림 스타일:** 사진 스티커에 오림 스타일(기본·폴라로이드·가위 오림·찢은 종이·잡지 오림)과 고정 seed가 추가돼, 순수 geometry·저장값 해석·golden 모양 고정을 검사하는 `PhotoStickerEdgeStyleTest` 29건으로 JVM 784→813개가 됐어. 로컬 결과 XML 813/813 통과(실패·오류·skip 0), `assembleDebug`·`assembleDebugAndroidTest`(컴파일) 성공. `PhotoStickerItem` 자체(Uri 포함)의 직렬화 왕복·옛 형식 fallback·복제·누끼 보존은 `PhotoStickerEdgeStyleInstrumentedTest` 7건으로 추가해 instrumentation이 13→20개/7파일이 됐지만, 작업 중 `adb devices -l`에 실사용 기기만 연결돼 있고 검증 전용 emulator가 없어 **실행하지 않았어(미실행, 컴파일만 확인)**. 중간에 기존 구조 테스트 `StickerItemFlatBoxRemovalStructureTest`가 `PhotoStickerDetailScreen.kt` 안의 타일 호출 수 2개를 고정하고 있어 스타일 선택 줄을 별도 파일(`PhotoStickerEdgeStyleRow.kt`)로 분리했고, 그 테스트의 조건은 바꾸지 않았어. 모양·망점 미감, preview/export 그림 일치, 이동·회전 중 외곽 안정성, 저장·재실행 복원, 복제·undo/redo·누끼 ON/OFF는 사용자 실기기 QA 영역이야.

**87일차 추가 확인 — 사진 스티커 핀셋 붙이기:** 사진 스티커 추가가 "고르면 즉시 생성"에서 "조준 → 붙이기 → 핀셋이 닿는 순간 생성"으로 바뀌어, 조준·붙이기 상태 흐름을 검사하는 `PhotoStickerPlaceSessionTest` 20건으로 JVM 813→833개, 테스트 파일 85→86개가 됐어. 보호 범위: 연타·중복 닿기에도 스티커 1개, 닿기 전·취소 후 생성 0개, 손 연출 중 취소·새 조준·조작 차단, 조준한 중심·크기·각도가 그대로 실제 스티커 offset·scale·rotation이 됨, 조준 중심이 붙인 스티커와 같은 `clampStickerOffset` 규칙으로 엽서 안에 갇힘(키울 때 재보정 포함), 크기 0.5~2.5배·회전 정규화, 새 사진으로 조준 교체 시 이전 파일 반환, 화면 이탈 시 아직 스티커가 되지 못한 파일만 반환, 조준 중 배경제거(처리 중 재요청·붙이기 차단, 결과 적용 후 누끼 스티커로 생성, 원본복원 후 결과 재사용, 조준 취소·교체 뒤 늦게 온 결과와 남은 결과 파일 반환, 실패 후 재시도), 누끼 불투명 표본점의 Fit 배치 계산, 회전까지 반영한 핀셋 집는 자리(누끼 = 가장 아래 불투명 점, 기본 = 아래 변 가운데). `android.net.Uri`는 순수 JUnit에서 만들 수 없어 세션을 원본 타입 제네릭으로 두고 테스트는 문자열로 검사해 — `Uri` → `PhotoStickerItem` 변환 자체는 자동 테스트 밖이야. 로컬 결과 XML 833/833 통과(실패·오류·skip 0), `assembleDebug`·`assembleDebugAndroidTest` 성공. `app/src/androidTest` 변경은 없어 instrumentation은 20개/7파일 그대로이고 `PhotoStickerEdgeStyleInstrumentedTest` 7건은 여전히 **미실행**(연결 기기·emulator 없음). ML Kit 배경제거 실제 실행·표본점 추출(Bitmap), 핀셋 손 위치·크기·타이밍 미감, 실제 gesture, 진동, undo/redo 연결, 취소 시 파일 정리는 사용자 실기기 QA 영역이야.

**87일차 후속 — 라벨·텍스트 스티커 조준:** 사용자 선택으로 같은 조준 문법을 라벨 스티커(핀셋 손 포함, 자리·각도만 — 붙인 라벨도 크기 조절이 없음)와 텍스트 스티커(사용자 요청으로 핀셋 손 포함)에 옮겼어. `LabelStickerPlaceSessionTest` 10건(연타·중복 닿기에도 1개, 취소·닿기 전 생성 0, 손 연출 중 차단, 조준 중심 = 라벨 중심·각도 보존·문구/종류/id 보존, 라벨 전체가 엽서 안, 회전 정규화, 회전한 직사각형에서 화면 아래를 향한 변 가운데를 집는 `rectStickerGripOffset` 3건)과 `TextStickerPlaceSessionTest` 7건(연타·중복 닿기에도 1개, 손 연출 중 차단, 조준 중심·배율·각도 보존, 취소·닿기 전 생성 0, 키워도 엽서 안, 붙이기 때 마지막 측정 크기로 재보정해 손 목표 = 착지, 배율 0.5~3배)으로 JVM 833→850개, 테스트 파일 86→88개가 됐어. 로컬 결과 XML 850/850 통과, `assembleDebug`·`assembleDebugAndroidTest` 성공, instrumentation은 20개/7파일 그대로(미실행 7건 유지). 라벨 크기 계산(`LabelStickerRenderer`·Paint)과 텍스트 미리보기 측정(onSizeChanged), 실제 gesture·핀셋 미감은 사용자 실기기 QA 영역이야.

**87일차 후속 — 마스킹테이프 쓸어 붙이기:** 사용자 선택으로 같은 조준 문법을 마스킹테이프에 옮기고(추가하면 세부 편집창이 바로 뜨고, 조준 중 `취소 | 편집 | 붙이기`), 손은 테이프 긴 축을 따라 한 번만 쓸게 했어. `MaskingTapePlaceSessionTest` 16건(연타·중복 닿기에도 1개, 손 연출 중 취소·새 조준·조작 차단, 취소·닿기 전 생성 0과 초안 반환, 조준 교체 시 이전 초안 반환, 화면 이탈 시 아직 닿지 않은 초안만 반환, 조준 중심 = 테이프 중심·각도·디자인/길이/굵기 보존, 테이프 전체가 엽서 안, 회전 정규화, 쓸기 경로가 화면 가로가 아니라 테이프 각도의 긴 축을 따름·0°는 왼쪽→오른쪽·90°를 넘으면 같은 축에서 손이 뒤집히지 않음·아주 짧은 테이프에서 뒤로 가지 않음, 손 앞쪽 "아직 안 눌린" 구간 계산, 편집창 값(가장자리·길이·굵기·각도)이 미리보기와 붙은 테이프에 반영·범위 제한·길어지면 엽서 안으로 재보정·손 연출 중 무시)으로 JVM 850→866개, 테스트 파일 88→89개가 됐어. 로컬 결과 XML 866/866 통과, `assembleDebug`·`assembleDebugAndroidTest` 성공, instrumentation은 20개/7파일 그대로(미실행 7건 유지). 사진 테이프 복사·조준 취소 시 파일 정리(`deleteMaskingTapePhotoIfUnreferenced`), 실제 gesture, 손 위치·쓸기 속도·밀착 막의 미감, 진동은 사용자 실기기 QA 영역이야.

**87일차 후속 — 누끼 스티커 이동 경계 수정:** 사용자 QA 제보("배경 제거 후 크기를 키우면 원본 사진 크기가 테두리처럼 작용해 원하는 위치까지 못 옮김")로, 누끼 스티커는 원본 칸 전체가 아니라 보이는 부분(불투명 표본점, 회전·뒤집기 반영)이 엽서 안에 있으면 되도록 바꿨어. `PhotoStickerCutoutBoundsTest` 9건(기본 모양은 예전 칸 전체 규칙 그대로, 누끼는 보이는 부분이 가장자리에 닿을 때까지 투명 여백이 밖으로 나감, 범위 안이면 안 움직임, 회전·치우친 피사체에서도 보이는 점이 엽서 밖으로 안 나감, 좌우 뒤집기 반영, 느슨한 규칙(저장된 자리 재보정·저장본)이 정확한 규칙으로 놓은 자리를 절대 당기지 않음, 표본점 없으면 느슨한 규칙, 조준 중 누끼도 같은 규칙·원본복원 시 칸 기준 재보정)으로 JVM 866→875개, 테스트 파일 89→90개가 됐어. 로컬 결과 XML 875/875 통과, `assembleDebug` 성공. 수정 전 코드에서는 누끼가 칸 밖으로 나가는 기대값 테스트가 실패하는 구조야. `createStickerOverlayForExport`는 `android.net.Uri`를 받아 순수 JUnit에서 누끼 경로를 직접 검사하지 못하고(규칙 함수만 검사), exporter의 캔버스 밖 그리기, 그림을 줄여 읽는 표본점 계산(BitmapFactory), 실제 제스처는 사용자 실기기 QA 영역이야.

**88일차 추가 확인 — 갤러리 퀵 셀렉트 손 부채:** 우측 하단 + 클러스터가 신문 오림 손 5장의 부채로 바뀌어, 순수 단계·geometry를 검사하는 `GalleryQuickSelectFanTest` 14건이 추가되고(파일 90→91), `GalleryViewSelectionStructureTest`는 옛 클러스터 구조 7건(+ anchor·롱프레스 드래그·선택 링·punch)이 퀵 셀렉트 구조 6건으로 바뀌어 12→11건이 돼 JVM 875→888개가 됐어. 사용자 승인으로 롱프레스 드래그 바로 실행과 "특별한 갤러리" 묶음 단계가 빠져 그 보호는 더 이상 없고(구조 테스트가 제거 상태를 고정), 기존 callback·노출 조건·뒤로가기·바깥 탭은 구조 테스트로 계속 보호해. `AppIntroVisitPostmarkStructureTest`의 "인트로 진동은 갤러리 롱프레스보다 짧고 약하다"는 롱프레스 상수가 사라져 옛 값(35ms/190)을 테스트 안 고정값으로 옮겼어(보호 의미 유지). 로컬 결과 XML 888/888 통과, `assembleDebug`·`assembleDebugAndroidTest` 성공, `app/src/androidTest` 변경 없음(instrumentation 20개/7파일, 미실행 7건 유지). 손 부채의 실제 렌더링·회전된 터치 판정·연출 리듬·간격 미감은 사용자 실기기 QA(2회, 간격·손잡이 높이 보정 후 통과)로 확인했어.

**89일차 추가 확인 — 메인 갤러리 종이 배경:** 구분선 아래 본문에 사용자 제공 seamless 종이 타일을 한 레이어로 깔고 시계·커피 header를 불투명하게 만들어, 구조만 고정하는 `GalleryPaperBackgroundStructureTest` 5건이 추가돼(파일 91→92, 구조 147→152) JVM 888→893개가 됐어. `GalleryMonthlyGridStructureTest`의 "월별 페이지 배경 개수"는 grid 컨테이너 배경이 pager 밖 종이 레이어로 옮겨져 1→0으로 바꿨어(월 섹션마다 배경을 씌우지 않는다는 보호 의미는 유지, 조건은 더 엄격). 농도·색·타일 크기 같은 미감 값은 테스트로 고정하지 않았어. 로컬 결과 XML 893/893 통과, `assembleDebug`·`assembleDebugAndroidTest` 성공, `app/src/androidTest` 변경 없음(instrumentation 20개/7파일, 미실행 7건 유지). 질감 농도·가로 이음매 가시성·header 가림·기존 기능은 사용자 실기기 QA(이미지 교체 1회 후 통과)로 확인했어.

**90일차 추가 확인 — 방문 달력 종이 한 장 + 위로 넘기는 월 이동:** 달력의 제목·장식·요일·날짜 grid를 사용자 제공 종이(`visit_calendar_paper.png`, 한 장 crop) 위 한 장(`VisitCalendarMonthPage`)으로 묶고, 월 이동을 가로 슬라이드에서 벽걸이 달력처럼 윗변을 축으로 위로 넘기는 넘김으로 바꿨어. 구조만 고정하는 `VisitCalendarPaperPageStructureTest` 7건(파일 92→93, 구조 152→159)과 `VisitCalendarTest`의 순수 계산 3건(달력 묶음 겹침 순서, 넘어가는 장 불투명도 경계·단조성, 다음 달 장이 반투명하게 겹치지 않음)으로 JVM 893→903개가 됐어. 각도·시간·그림자 농도 같은 미감 값은 테스트로 고정하지 않았어. 로컬 결과 XML 903/903 통과, `assembleDebug`·`assembleDebugAndroidTest` 성공, `app/src/androidTest` 변경 없음(instrumentation 20개/7파일, 미실행 7건 유지). 종이 질감·윤곽선 제거·다음 달 넘김(반투명 겹침 보정 후)·이전 달 넘김·연타·오늘 복귀·선택 단계 전환·하단 가로선 제거는 사용자 실기기 QA로 확인했어.

**91일차 추가 확인 — 꾸미기 저장 누락 방지:** `shouldConfirmSaveSucceed`의 `= true` 기본값 4개를 없애고 production 호출부를 이름 있는 인자로 바꿨어(판정 논리 불변). 꾸미기 디렉터리 목록을 `PostcardOwnedFileLayout.kt`로 모으고 삭제·진단이 그 목록을 순회하게 했어(문자열·순서·결과 이름 불변). 행동 테스트 `DecorationDirectoryContractTest` 3건(테스트 파일 93→94, helper 포함 소스 파일 94→95, 구조 테스트 159 변화 없음)으로 JVM 903→906개가 됐어. 로컬 XML 906/906, `assembleDebug`·`assembleDebugAndroidTest` 성공, 검증 전용 emulator instrumentation 대상 3/3·전체 20/20 통과(`app/src/androidTest` 변경 없음). 구조 테스트의 한계 자체는 변하지 않았어 — `StructureTestSource`의 오래된 "emulator 미준비" 설명만 현재 사실(수동 emulator 실행 가능, CI는 컴파일만)로 고쳤어.

**93일차 추가 확인 — 기억밀도 중성펜 막대(비례형):** 줄기·하트·고정 얼굴을 걷어내고 엽서 수에 비례한 중성펜 막대(20장 = 꽉 참, 초과는 위에 펜으로 그은 작은 "+")와 월 숫자만 남겼어. `GalleryMemoryDensityTest`는 계단 칸·하트 진하기 4건을 지우고 비례 높이·20장 초과·펜 획(결정성, 실루엣 이탈 1.5dp 이내, 빈 막대) 5건을 넣어 13→14건이 됐어. `GalleryMemoryDensityStructureTest`는 7건 그대로야. 얼굴 고정 검사는 "월 숫자만 남음" 검사로, 줄기·하트 검사는 "비례형 중성펜 막대·장식 없음·접근성 설명 유지" 검사로 바꿨어(파일 수·구조 159 변화 없음). 그래서 JVM 906→907개가 됐어. 로컬 XML 907/907 통과, `app/src/androidTest` 변경 없음(instrumentation 20개/7파일). 선 굵기·농도·손떨림 같은 미감 값은 테스트로 고정하지 않았어. 실기기 감각 QA는 94일차로 미뤘어(사용자 결정).

**96일차 추가 확인 — 방문 달력 질감(장 가장자리·테이프·중성펜 출첵):** 달력 장을 손으로 자른 종이처럼 0.5dp 안쪽 띠에서만 흔들린 윤곽으로 오려 그리고(아주 옅은 접촉 그림자), 윗변 가운데에 아이보리 반투명 테이프 한 조각을 코드로 그리고, 방문일 민트 단색 상자를 같은 색의 중성펜 자국(옅은 잉크 바탕 + 약한 사선 획)으로 바꿨어. 색 상수·글자 자동 대비·날짜 계산·방문 데이터는 그대로야. `VisitCalendarTest` 37→46(순수 생성 함수 9건), `VisitCalendarPaperPageStructureTest` 7→10(구조 3건; 종이 그리기 확인 문자열은 `drawImage(`→`ImageShader(paper)`로 바꿨고 의미는 같음, 윤곽선·늘림 금지 검사 유지)이라 JVM 907→919개, 구조 159→162개가 됐어(파일 수 변화 없음). 로컬 XML 919/919 통과, `assembleDebug` 성공, `app/src/androidTest` 변경 없음(instrumentation 20개/7파일). 진하기·크기·각도 같은 미감 값은 범위만 고정하고 정확한 값은 고정하지 않았어. 세 단계 모두 사용자 실기기 감각 QA로 승인받았어(펜 바탕은 첫 QA 후 α0.75→0.5로 옅게 조정).

**96일차 후속 — 오늘 날짜 펜 동그라미:** 오늘 날짜 숫자 둘레에 기존 일요일 빨강(`SealInkRed`)으로 얇은 펜을 떼지 않고 2.4~3.2바퀴 휘갈긴 동그라미를 숫자 뒤에 그려. 방문 여부와 상관없고, 접근성 설명에 ", 오늘"이 붙어. `VisitCalendarTest` 46→49(순수 생성 함수 3건), `VisitCalendarPaperPageStructureTest` 10→11(구조 1건)이라 JVM 919→923개, 구조 162→163개(파일 수 변화 없음). 로컬 XML 923/923 통과, `assembleDebug` 성공, `app/src/androidTest` 변경 없음. 미감 값은 범위만 고정했어. 크기·위치는 실기기 QA 세 번으로 다듬고 사용자 승인("동그라미 크기 딱 마음에 들어")을 받았어.

**96일차 추가 — 월 이동 신문 오림 화살표:** ◀ ▶의 Material 꺾쇠 아이콘을 코드로 그린 신문 오림 삼각형(가위로 끊어 자른 윤곽, InkPrimary 잉크, 옅은 번짐, 45° 망점)으로 바꿨어. IconButton 터치 영역·클릭·접근성 설명·크기는 그대로야. 하단 리본 교체(`33a2ce9`)는 테스트 변화가 없었어. `VisitCalendarTest` 49→52(순수 생성 함수 3건), `VisitCalendarPaperPageStructureTest` 11→12(구조 1건)라 JVM 923→927개, 구조 163→164개(파일 수 변화 없음). 로컬 XML 927/927 통과, `assembleDebug` 성공, `app/src/androidTest` 변경 없음. 미감 값은 범위만 고정했어. 사용자 실기기 감각 QA 승인(첫 시도 값 그대로).

**96일차 추가 — 월/연도 고르기 종이 자투리:** 두 고르기 화면의 칸마다 글자 뒤에, 이미 불러온 달력 종이의 하단을 칸마다 다른 위치에서 잘라 손으로 자른 윤곽(달력 장과 같은 함수)·같은 옅은 접촉 그림자로 깔았어. 새 자산 없음, 칸 크기·글자·선택 표시·현재 원·터치 그대로. `VisitCalendarTest` 52→54(순수 함수 2건), `VisitCalendarPaperPageStructureTest` 12→13(구조 1건)이라 JVM 927→930개, 구조 164→165개(파일 수 변화 없음). 로컬 XML 930/930 통과, `assembleDebug` 성공, `app/src/androidTest` 변경 없음. 사용자 실기기 감각 QA 승인(첫 시도 값 그대로).

**98일차 4단계 — 템플릿 기능 제거:** 화면에서 템플릿을 만들거나 불러올 경로가 이미 없고, 템플릿을 적용한 엽서·실기기 템플릿 파일이 모두 0개로 확인돼 템플릿 기능 코드 전체를 지웠어. 템플릿만 검증하던 `PostcardTemplateTest` 15건(직렬화·스타일 추출/적용·선택 유지 판정), `BuiltInTemplatesTest` 5건(기본 템플릿 목록), `PostcardTemplateStorageTest` 7건(템플릿 파일 저장·읽기·삭제)을 함께 지워 JVM 932→905개, 테스트 파일 95→92개, 결과 XML 96→93개가 됐어. 세 파일 모두 일반 엽서 스타일 저장·Room·다른 파일 저장소 계약은 잠그지 않아 남길 부분이 없었어(구조 테스트·Fake/replica 아님, 구조 165개 변화 없음). 템플릿은 Room 컬럼이 따로 없어서 schema·migration·DB version은 그대로이고, `app/src/androidTest` 변경 없음(instrumentation 20개/7파일). 로컬 XML 905/905 통과, `assembleDebug`·`assembleDebugAndroidTest` 성공.

**98일차 5단계 — `PostcardImageStorage` 제거:** 옛 중심 사진 교체 뒤 이전 파일을 지우던 `PostcardImageStorage.deleteIfOwnedByApp`는 사진 교체 기능이 사라진 뒤 production 호출부가 0이어서 object째 지웠어. 그 object만 직접 부르던 `PostcardImageStorageTest` 6건(filesDir 안 파일 삭제·밖 파일 보존·null/빈 경로·없는 파일·같은 경로)을 함께 지워 JVM 905→899개, 테스트 파일 92→91개, 결과 XML 93→92개가 됐어. 소유 범위 경계(`isInsideDirectory`)는 production 공용 helper로 그대로 남았고 `AppFileOwnershipTest`가 계속 직접 검증하며, 실제 엽서 파일 삭제는 `PostcardDeletionManagerTest`·`PostcardDeletionDatabaseFirstGateTest`·`DecorationDirectoryContractTest`가 계속 맡아 보호 범위가 줄지 않았어. `BackgroundColorSaveRaceTest`의 대역 주석 2곳은 테스트 동작 변경 없이 "98일차에 제거된 옛 헬퍼"로 고쳤어. schema·migration·DB version·`app/src/androidTest` 변경 없음(instrumentation 20개/7파일). 로컬 XML 899/899 통과, `assembleDebug`·`assembleDebugAndroidTest` 성공.

**98일차 6단계 — 중복 테스트 11건 정리:** 읽기 전용 테스트 유효성 감사에서 같은 계약·같은 실패 모드를 반복한다고 확인된 테스트만 지웠어. `ConfirmSaveLogicTest` 15→12(본문이 `whenStickersAndSealsBothSaved`와 완전히 같은 "전부 저장 성공" 3건; 요소별 실패 6건은 유지), `AppIntroMessageLogicTest` 18→14(33일차 확정 문구 2건은 `atEachDriverNumberMilestone`·`milestoneMessages_matchFixedSpec`이, 32·34일차 2건은 `daysAdjacentToDriverNumberMilestones`가 같은 방식으로 이미 검사; 77일차 회귀를 막는 `atNonMilestoneVisitDays`는 유지), `PostcardOverlayExportLogicTest` 56→53(가로·세로 fallback 오버로드를 `fallbackSize_widthHeight_*` 2건이 같은 실패 모드로 이미 검사), `VisitCalendarTest` 54→53(오늘 방문 색은 `visitDayFillColorIsDarkerOnlyForToday…`가 그대로 검사하고, 지운 테스트의 나머지 단언은 테스트가 직접 만든 Set 포함 여부뿐이었어). 보호하는 동작은 줄지 않았어. JVM 899→888개, 테스트 파일 91개·결과 XML 92개·구조 165개·replica 수 변화 없음(지운 11건은 모두 행동 테스트). 같은 작업에서 `MaskingTapeCreationGrammarStructureTest`의 78일차에 삭제된 `EditorOutlineButton` 부재 단언 한 줄을 걷어냈어(테스트 수 불변, 편집·복제·삭제 평면 액션 존재 검사는 그대로). 테스트 설명 주석 몇 곳도 실제 검증 범위에 맞게 고쳤어. `app/src/androidTest` 변경 없음(instrumentation 20개/7파일). 로컬 XML 888/888 통과, `assembleDebug`·`assembleDebugAndroidTest` 성공.

**98일차 7단계 — 테스트 보호 공백 보강:** 감사에서 확인한 공백 2개를 production 경로에 직접 연결된 테스트로 메웠어. ① `PostcardDraftStorageTest.saveDraftAtomically_thenLoadDraft_draftWithEveryNonPhotoDecorationKeepsAllFields` — 도장 2(offset 없는 미니 도장 포함)·낙서 2(펜·형광펜)·텍스트 스티커 1·마스킹테이프 2(프리셋·커스텀 색/무늬/가장자리/길이/굵기)·라벨 2(프리셋·커스텀 색)와 선택 id를 가진 초안을 실제 저장소 함수로 임시 폴더에 저장·읽어 객체 전체를 비교해. 사진 스티커·사진 테이프는 JVM Uri 제약으로 제외. ② `PendingStyleSaveCoverageStructureTest.everyDeclaredSaveJob_isJoinedOnExit_orExplicitlyHandledSeparately` — 선언된 `Job?` 필드 − 이유가 적힌 예외(`draftAutosaveJob`) ⊆ `awaitPendingStyleSaves()` join 목록. mutation 확인(작업트리에만 임시 적용 후 원상복구, 최종 diff 없음): 초안 직렬화의 텍스트 스티커/마스킹테이프 순서 교환·텍스트 스티커 외곽선 색 역직렬화 누락에서 ①이 실패(순서 교환은 기존 테스트 전부 통과), join 목록에서 `confirmSaveJob` 제거·목록에 없는 새 `Job?` 필드 추가에서 ②가 실패했어. production 코드 변경 없음. `PostcardEditDraftTest` 머리 주석(도장도 Uri를 쓴다는 틀린 설명, 완전 왕복 테스트가 없다는 설명)을 실제에 맞게 고쳤어. JVM 888→890개, 테스트 파일 91→92개, 결과 XML 92→93개, 구조 165→166개, replica 수 변화 없음. `app/src/androidTest` 변경 없음(instrumentation 20개/7파일). 로컬 XML 890/890 통과, `assembleDebug`·`assembleDebugAndroidTest` 성공.

**100일차 — 인트로 손 도장:** 그날 첫 실행(`TodayVisit.isFirstVisitToday`)에서만 편집 화면 도장 손(`SealStampHandOverlay`)이 인트로 소인을 찍어 주게 됐어. 신규 `AppIntroStampHandLogicTest` 4건(첫 방문 재생·재방문 미재생·기록 모름 미재생, 실제 `VisitRecordStorage`로 같은 날 첫 실행만 재생하고 방문은 1회 유지)과 `AppIntroVisitPostmarkStructureTest` 1건(손 재사용·재생 판정·손이 닿기 전 소인 대기·인트로가 방문 저장소를 부르지 않음)을 더하고, 같은 파일의 기존 단언 하나는 LaunchedEffect key에 `stampHandContacted`가 더해져 그 문자열로 바꿨어(보호 의미 유지). mutation 확인: 판정을 `visitRecord != null`로 바꾸면 신규 행동 테스트 2건이 실패(원상복구). JVM 890→895개, 테스트 파일 92→93개, 결과 XML 93→94개, 구조 166→167개. 같은 날 사진 스티커 삭제 X 제거·카메라 셔터 아이콘·갤러리 월 테이프 코랄 필터는 테스트 변화 없음(미감 값 미고정). `app/src/androidTest` 변경 없음(instrumentation 20개/7파일). 로컬 XML 895/895 통과, `assembleDebug`·`assembleDebugAndroidTest` 성공, 사용자 실기기 감각 QA 통과.

## 마지막 요약

### 지금 테스트를 꽤 믿어도 되는 영역

- 초안·꾸미기 데이터의 저장 형식과 옛 데이터 읽기.
- 개별 파일의 덮어쓰기·실패 시 보존·소유 경계, DB 삭제 성공/실패에 따른 파일 정리 gate(81일차 instrumentation).
- 방문일·날짜·검색·달력·꾸미기 위치 같은 순수 계산.

이 신뢰는 해당 테스트를 실행해 통과했을 때의 검사 범위에 한정돼. push 자체가 자동 검사를 해 주지는 않아.

### 테스트 통과 후에도 수동 확인이 필요한 영역

- 상세 편집 저장 후 재진입과 실제 뒤로가기.
- 앞면·뒷면 preview와 저장/공유 이미지.
- 달력·우체통의 화면 갱신과 개봉.
- 스티커·테이프·낙서의 터치, 카메라 촬영·crop.
- 사진 스티커 오림 스타일의 미감과 preview/export 그림 일치.

이는 오늘 재QA 요청이 아니라 향후 변경 시 확인할 지도야. 자동으로 재현 가능한 DB/파일 실패는 사용자 수동 QA로 떠넘기지 않아.

### 현재 자동검증 공백이 큰 영역

- 카메라·Android 사진/URI 처리 전체 과정.
- navigation·ViewModel 제거·프로세스 lifecycle.
- 실제 Compose 버튼·drag·키보드 상호작용.
- 앞면 최종 렌더링 비교, DB 실패와 파일 삭제가 연결된 전체 과정.
- instrumentation이 **CI에서 자동으로** 실행되는 것(여전히 없음). 실제 emulator 실행 자체는 80일차에 처음 확인했고(7/10 성공, 3/10은 API 37/Espresso 환경 문제), 81일차에 그 3건의 원인(Espresso hidden API)을 test dependency 갱신으로 해결하고 신규 삭제 테스트 3건을 더해 **13/13 통과**로 확정했어 — 위 "자동 실행 여부" 참고. 85일차 신규 사진 스티커 오림 instrumentation 7건은 90일차에 당시 로컬 emulator에서 7/7 통과했어(당시 기록). 로컬 emulator는 2026-10-03 폐기됐어. 이제 Android 실제 실행은 위 "instrumentation 실사용 기기 안전 등급"의 `SAFE` 7건만 사용자 승인 후 가능하고, 나머지 13건은 격리 환경(원격 CI 후보)이 생기기 전까지 실행 불가야. push 시 JVM 테스트·빌드 자동 실행은 80일차에 해결됐어.

테스트 수와 실제 안전성은 부분적으로 일치해. **계산·직렬화·파일 helper와 도장 순수 상태 전이에는 근거가 두껍지만, Android 화면으로 조립된 전체 앱과 자동 실행 보호까지 1003개(117일차 기준)라는 숫자로 보장할 수는 없어.**
