# HANDOFF — 2026-12-24 171일차 피코 · DetailScreen 1차 책임 분리 (자동 검증·사용자 실기기 QA 통과)

- **상태:** 수동 표준 모드, 브랜치 `refactor/day171-detailscreen-split`(기준이자 복구 기준 main `44d7edd`). commit·push·PR·CI는 1단계 승인 범위, main 병합은 미승인. 최종 SHA·PR·CI 결과는 완료보고에 남긴다.
- **기능·디자인·데이터:** 바꾸지 않았다. Room 20·Migration·편집 초안 v5·저장·공유·내보내기 형식 그대로다.
- **1차만 끝났다.** 전체 `DetailScreen` 정리가 끝난 것은 아니다.

## 이번에 나눈 것

| 새 파일 | 맡은 일 | 가장 큰 메서드 |
|---|---|---:|
| `EditorTopActionBar.kt` | 맨 위 기능바와 더보기 메뉴의 모양·순서·활성 여부 | 2,300B |
| `EditorSaveProgress.kt` | 레이아웃·배경·초안 저장 진행 표시 | 1,898B |
| `EditorSaveResultDialogs.kt` | 내보내기·배경·레이아웃 결과 창 4종 | 797B |
| `PostcardShareSheet.kt` | 공유 창과 다른 앱으로 보내기 실행 | 646B |
| `FutureMailSendDialogs.kt` | 미래 우체통 날짜 창과 마지막 확인 | 620B |
| `EditorConfirmDialogs.kt` | 엽서 삭제·무늬 빼기 확인 | 276B |

- 창을 여닫는 상태, 고른 날짜, 메뉴 열림, ViewModel 호출은 모두 `DetailScreen`에 그대로 있다. 새 파일은 ViewModel을 모른다.
- **크기:** `DetailScreen` 메서드 58,234 → **54,144B**(한도 65,535B의 88.9 → 82.6%), 여유 7,301 → 11,391B. 함수 소스 5,494 → 4,930줄, 파일 6,936 → 6,335줄.
- 80%까지 1.7KB가 남았다. 더 줄이려면 작업대나 붙이기 연출을 건드려야 해서 멈췄다.

## 검증

- **화면 전후 비교:** 실제 `DetailScreen`을 띄우는 `DetailScreenChromeIntegrationTest` 6건을 분리 전 코드에서 먼저 통과시키고 두 번 기록했다. 분리 뒤 기록(그림과 접근성 정보 62개)이 바이트까지 같다.
- **자동:** 전체 JVM 1,723건/202 suites, 실패·건너뜀 0(새 화면 시험 +6). 첫 전체 실행에서 1건이 실패했는데, 뒤집기 버튼이 옮겨 간 것을 테스트가 옛 파일에서 찾고 있었다. 위치를 바로잡고 전체를 다시 통과했다. Debug·Instrumentation APK 빌드 성공(instrumentation은 컴파일만).
- **Lint:** 142건 그대로, 새 경고 없음. 기존 오류 5건도 그대로라 `lintDebug`는 여전히 실패로 끝난다.
- **기존 렌더 326장:** 317장 동일. 나머지 9장은 실행마다 달라지는 도장 끌기 그림이다(분리 전 코드끼리 비교해도 달라진다).
- **줄 단위 대조:** 문구·색·크기·주석은 원문 그대로이고 상태·콜백 연결 이름만 바뀌었다. 저장·복원·Room·초안·캔버스 파일은 diff에 없다. 기존 미추적 320개 무변경.
- **테스트 7개 조정(건수 동일):** 옮긴 코드를 새 파일에서 보고, `DetailScreen`이 같은 값과 동작을 넘기는지도 함께 확인한다.
- **실기기 QA(사용자):** 통과 — 기존 엽서 화면과 탭 이동, 기능바·메뉴·각 창, 붙이기·낙서 조작감과 실행 취소, 저장 뒤 재진입.
- **CI에서만 실패했던 새 시험:** "저장됨" 표시가 사라지는 1.5초는 가상 시간이 아니라 실제 시계로 흐른다. 갱신 횟수로 세던 시험이 빠른 CI에서 먼저 검사해 버렸다. PC에서 재현한 뒤 실제로 사라질 때까지 기다리도록 고쳤다. 앱 코드는 바꾸지 않았다. 화면 시험에서 코루틴 `delay`를 횟수로 세지 말 것.

## 직전 작업 — 퇴역 코드와 이미지 클린업 (PR #77, main `44d7edd` 병합 완료)

### 지운 것

- **옛 화면 부품:** HSV 색 선택기(`PostcardCustomColorPicker`), 배경 색 바와 팔레트 단추, 낙서 잉크 바, 테이프 기본 디자인 제작 창, 스티커 통 고르기 패널, 사진 스티커 전용 핀셋 손, `EditorSecondaryButton`. 거기에만 쓰이던 계산 함수·상수도 함께 지웠다.
- **ViewModel 함수:** `importMaskingTapePhoto`, `updateBackgroundColor`, `beginBackgroundColorDialog`·`endBackgroundColorDialog`, 카메라의 `resetState`. 배경 저장 경로 `launchBackgroundSave`는 그대로이고, 옛 색 창만 쓰던 "되돌릴 지점 없음" 갈래만 없앴다.
- **미사용 import:** 감사에서 찾은 29개와 위 제거로 생긴 것.
- **이미지 11장:** 목록과 원본 보관 위치는 [이미지 지도](IMAGE-ASSET-MAP.md)의 171일차 첫 절.
- **테스트 25건:** 이유는 [테스트 보호지도](TEST-COVERAGE-MAP.md)의 "퇴역 코드 전용 테스트 정리" 절.

### 일부러 남긴 것

- `EditorSubcategoryNavBar`, `PaperLabelSubcategoryNav.kt`, `editor_label_peek.png`(빠끔이 얼굴): 앱에서 쓰지 않지만 **사용자 결정 전 삭제 금지**.
- `OrphanFileDiagnostics`, `StickerAssetDiagnostics`, debug 실험실: 의도한 진단·연구 도구.
- 테스트만 쓰는 작은 선언(`presetLabelTapeStyles`, `tapePalette`, `reflectAcrossCrease`, `okDeltaE`, `futureMailShipSlotIndex`, `introFilmTimelineMs`, `isGrainTextured`, 글귀·라벨 기록 상한 등)과 참조가 없는 `nearlyEquals`: 퇴역 화면과 무관해 범위 밖.
- `BACKGROUND_GRADIENT_STOPS`, `DOODLE_INK_GRADIENT_STOPS`: 이름은 색 바 시절 것이지만 색 견본집이 쓰는 현재 색 목록이다.

### 검증

- **자동 검증:** Gradle `testDebugUnitTest`·`assembleDebug`·`assembleDebugAndroidTest` `--offline` 성공. JVM **1717/1717**, 201 suites, 실패·skip 0. instrumentation 21건은 컴파일만 했고 실행하지 않았다.
- **화면 렌더 전후(PC):** 326장 중 317장 동일. 다른 9장은 도장 작업대 그림이고 차이는 찍힌 도장 무늬 안쪽뿐이다. 도장 id를 매번 새로 뽑아 번짐이 달라지기 때문이며, 같은 코드로 다시 돌려도 같은 9장이 달라졌다.
- **Lint(`lintDebug`):** 기준 커밋 155건 → 142건, 새 항목 0. 오류 5건은 기준부터 있던 것이라 Lint 작업 자체는 전과 같이 실패로 끝난다(debug 실험실 진동 API 3, androidTest 1, 카메라 manifest 1). 추적 이미지의 미사용 경고는 12 → 1(`ic_launcher_foreground.png`, 범위 밖).
- **크기:** 제품 Kotlin 189파일, 코드 52,405 → 51,221줄(공백·주석 제외). `drawable-nodpi` 추적 이미지 67 → 56장, 22,921,881 → 20,979,377 B(-1,942,504). `DetailScreen` 함수는 58,301 → 58,234 B로 한도의 88.9%, 사실상 그대로다.
- **디버그 APK:** 61,577,907(PR #76 기록) → 58,685,316 B, SHA-256 `6626f57b939a4aefcbd958c8a84b21731b58baae3e514a01ac3939411f45a5f7`. 줄어든 2.89MB 중 실제 내용물은 2.00MB(이미지 1.94, 코드 0.06)이고, 나머지 0.89MB는 이전 APK 안의 빈 패키징 공간이었다(폰에 있던 이전 APK와 항목별 비교).
- **보호 자료:** 미추적 파일 320개 해시가 작업 전후 동일. 옮긴 아이콘 7장은 153일차 기록 해시와 일치.
- **설치:** SM-S936N에 승인된 `adb install -r` 1회 성공. 서명 일치, 앱 데이터 파일 247개 설치 전후 해시 일치, 최초 설치 시각 유지.
- **실기기 QA(사용자):** 기존 엽서 "전과 똑같아", 색 고르기 다섯 곳과 배경 실행 취소 "모두 잘 돼", 스티커 작업대·통·큰 도장·작은 도장·인주통 "모두 전과 같아", 저장 뒤 다시 열기 "그대로 남아 있어".

## 계속 지킬 안전 사항

- 실기기는 schema 20이고 20→19 migration이 없다. schema 19 이하 APK(과거 main·브랜치·CI)는 설치 금지.
- 손그림 무늬가 들어오기 전 APK도 설치 금지. 배경의 `HAND:` 참조를 덮어쓸 수 있다. 연필·색연필을 모르는 옛 앱도 낙서 도구를 펜으로 바꿔 저장한다.
- 앱이 안 열려도 제거·데이터 삭제·재설치로 우회하지 않는다. 설치는 매번 사용자 승인을 받는다.
- 백업 복원(Auto Backup, PC 복사본)은 검증된 적이 없다.

## 이어받을 미해결·후보 (모두 미승인)

- **구조(다음 분리 후보, 권장 순서):** ① 꾸미기 탭 내용 — `DetailScreen` 밖의 별도 람다지만 17,691B(27.0%)로 두 번째로 크다. 탭별로 나누기 쉽다. ② 하단 작업대와 알림 자리(약 1.8KB) ③ 붙이기 손 연출 5종(약 3.2KB) ④ 캔버스와 제스처(약 20KB). ③·④는 저장·되돌리기·손 조작과 얽혀 있어 따로 설계와 실기기 QA가 필요하다.
- **확인된 문제:** 기본 모양 사진 스티커를 돌렸을 때 화면과 저장 이미지의 칸 회전이 다름. 배경·글귀·스티커·도장 탭에서 엽서를 끌면 사진이 밀릴 수 있음(실기기 미재현). 우표·테이프 필름·편지지가 크기 값을 같이 써 편지지에서 표시와 실제가 다를 수 있음. 편집 좌표가 미리보기 폭에 의존함. 사진 색 추출의 `CancellationException` 처리.
- **기능 후보:** 편집 화면 스티커 통에서 사진 조각 빼기(파일 삭제가 걸려 안전 조사 먼저), 알림 방식 통일, 봉인된 엽서 화면의 알약 상자와 이모지, 갤러리 메뉴 아이콘 의미.
- **디자인 연구:** 테이프의 유산지 질감, 보관 상자의 법랑 질감.
- **미확인:** `docs/ai/privacy-rewrite/PRIVACY-REWRITE-FINAL-PLAN.md`(로컬 미추적)가 145일차 보호 기준 해시와 다르다. 수정일은 2026-12-19이고 이유는 확인하지 못했다. 새 기준으로 등록하지 않는다.
- **늘 비어 있는 검증:** TalkBack, 큰 글꼴 실기기, 다른 기기, instrumentation 실행.

## 지난 기록

- [138일차~171일차 HANDOFF 원문](archive/HANDOFF-before-day171-cleanup-2026-12-24.md): 이관하며 문서 링크의 경로만 새 위치에 맞게 고쳤고 본문은 그대로다. 안의 승인·대기 문구는 당시 기록이며 현재 승인이 아니다.
- [137일차 이전](archive/HANDOFF-before-day138-2026-11-20.md)과 더 오래된 기록은 `archive/`에 있다.
