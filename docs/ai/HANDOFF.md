# HANDOFF — 2026-12-24 171일차 피코 · 퇴역 코드와 이미지 클린업 (자동 검증·사용자 실기기 QA 통과)

- **상태:** 수동 표준 모드, 브랜치 `chore/day171-retired-code-cleanup`(기준이자 복구 기준 main `1d4b031`). commit·push·PR·CI는 1단계 승인 범위, main 병합은 미승인. 최종 SHA·PR·CI 결과는 완료보고에 남긴다.
- **직전 작업:** 171일차 UI 일관성 정비 PR #76은 main에 병합 완료됐다(`1d4b031`). 아래 보관본의 "main 병합은 미승인" 문구는 작성 당시 기록이다.
- **기능·디자인·데이터:** 바꾸지 않았다. Room 20·Migration·편집 초안 v5·저장·공유·내보내기 형식 그대로다.

## 이번에 지운 것

- **옛 화면 부품:** HSV 색 선택기(`PostcardCustomColorPicker`), 배경 색 바와 팔레트 단추, 낙서 잉크 바, 테이프 기본 디자인 제작 창, 스티커 통 고르기 패널, 사진 스티커 전용 핀셋 손, `EditorSecondaryButton`. 거기에만 쓰이던 계산 함수·상수도 함께 지웠다.
- **ViewModel 함수:** `importMaskingTapePhoto`, `updateBackgroundColor`, `beginBackgroundColorDialog`·`endBackgroundColorDialog`, 카메라의 `resetState`. 배경 저장 경로 `launchBackgroundSave`는 그대로이고, 옛 색 창만 쓰던 "되돌릴 지점 없음" 갈래만 없앴다.
- **미사용 import:** 감사에서 찾은 29개와 위 제거로 생긴 것.
- **이미지 11장:** 목록과 원본 보관 위치는 [이미지 지도](IMAGE-ASSET-MAP.md)의 171일차 첫 절.
- **테스트 25건:** 이유는 [테스트 보호지도](TEST-COVERAGE-MAP.md) 맨 위 절.

## 일부러 남긴 것

- `EditorSubcategoryNavBar`, `PaperLabelSubcategoryNav.kt`, `editor_label_peek.png`(빠끔이 얼굴): 앱에서 쓰지 않지만 **사용자 결정 전 삭제 금지**.
- `OrphanFileDiagnostics`, `StickerAssetDiagnostics`, debug 실험실: 의도한 진단·연구 도구.
- 테스트만 쓰는 작은 선언(`presetLabelTapeStyles`, `tapePalette`, `reflectAcrossCrease`, `okDeltaE`, `futureMailShipSlotIndex`, `introFilmTimelineMs`, `isGrainTextured`, 글귀·라벨 기록 상한 등)과 참조가 없는 `nearlyEquals`: 퇴역 화면과 무관해 범위 밖.
- `BACKGROUND_GRADIENT_STOPS`, `DOODLE_INK_GRADIENT_STOPS`: 이름은 색 바 시절 것이지만 색 견본집이 쓰는 현재 색 목록이다.

## 검증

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

- **구조:** `DetailScreen` 함수가 JVM 메서드 한도 64KB에 가깝다(수치는 위 검증). 기능을 더 넣기 전에 분리를 검토한다. 분리는 별도 승인.
- **확인된 문제:** 기본 모양 사진 스티커를 돌렸을 때 화면과 저장 이미지의 칸 회전이 다름. 배경·글귀·스티커·도장 탭에서 엽서를 끌면 사진이 밀릴 수 있음(실기기 미재현). 우표·테이프 필름·편지지가 크기 값을 같이 써 편지지에서 표시와 실제가 다를 수 있음. 편집 좌표가 미리보기 폭에 의존함. 사진 색 추출의 `CancellationException` 처리.
- **기능 후보:** 편집 화면 스티커 통에서 사진 조각 빼기(파일 삭제가 걸려 안전 조사 먼저), 알림 방식 통일, 봉인된 엽서 화면의 알약 상자와 이모지, 갤러리 메뉴 아이콘 의미.
- **디자인 연구:** 테이프의 유산지 질감, 보관 상자의 법랑 질감.
- **미확인:** `docs/ai/privacy-rewrite/PRIVACY-REWRITE-FINAL-PLAN.md`(로컬 미추적)가 145일차 보호 기준 해시와 다르다. 수정일은 2026-12-19이고 이유는 확인하지 못했다. 새 기준으로 등록하지 않는다.
- **늘 비어 있는 검증:** TalkBack, 큰 글꼴 실기기, 다른 기기, instrumentation 실행.

## 지난 기록

- [138일차~171일차 HANDOFF 원문](archive/HANDOFF-before-day171-cleanup-2026-12-24.md): 이관하며 문서 링크의 경로만 새 위치에 맞게 고쳤고 본문은 그대로다. 안의 승인·대기 문구는 당시 기록이며 현재 승인이 아니다.
- [137일차 이전](archive/HANDOFF-before-day138-2026-11-20.md)과 더 오래된 기록은 `archive/`에 있다.
