# HANDOFF — 2027-01-01 179일차 추가 피코 · 저장 안정성 후속 (삭제 경합·초안 누끼·뒤로 연타)

- **상태** — 구현·로컬 자동검증·실기기 QA 완료. PR #97(`fix/day179-save-safety`) → PR #98(`fix/day179-save-race`) 순서의 main 병합, main CI 확인, 두 작업 브랜치 정리까지 승인받았어. 병합 이후 결과는 완료보고에 남겨. 수동 표준 모드.
- **고친 것(모두 가짜 엽서로 재현한 뒤)**
  - 갤러리 삭제: 막 닫은 편집 화면의 저장이 늦게 끝나면 지운 엽서의 정식 파일·초안이 다시 생겼어. 행을 지운 뒤 그 엽서의 저장이 끝나기를 최대 10초 기다렸다가 파일을 정리해(`PendingPostcardFileWrites`). DB 먼저, 파일 나중 순서는 그대로야.
  - 상세 화면 삭제: 진행 중인 완료 저장이 끝난 뒤에 지워.
  - 초안 누끼: 제자리 덮어쓰기라 복사가 끊기면 잘린 그림이 남았어. 모두 임시 파일로 준비한 뒤 교체해(정식 누끼와 같은 방식).
  - 뒤로 연타: 저장을 기다리는 동안 누른 만큼 화면이 닫혔어(갤러리까지 닫힐 수 있음). 한 번만 닫아(`ExitOnce`).
  - 삭제 실패 시험의 드문 실패: 시험의 기다리는 방식 문제였고 앱 문제가 아니야.
- **해결하지 않은 위험 3가지** — 사용자 결정으로 이번 마감에서 추가 수정하지 않아. 아래 어느 것도 구현 승인이 아니야.
  1. **저장이 중간에 끊긴 뒤 "원래대로"** — 여섯 정식 파일 중 일부만 바뀐 채 꺼진 뒤 "원래대로"를 누르면 옛 꾸미기와 새 꾸미기가 섞여 보여(재현: 도장만 최신, 글자·라벨은 옛것). 누르지 않고 불러온 초안을 완료하면 모두 최신이 돼. 이전 상태나 새 상태로 맞추려면 교체 시작을 알리는 복구 기록 파일과 시작할 때의 복구 규칙이 필요해. 데이터 복구 정책이라 **복구 방식은 사용자와 별도로 논의**해.
  2. **전원 차단** — 임시 파일에 쓴 뒤 이름을 바꾸지만 디스크에 내려갔는지 확인하는 `fd.sync()`가 없어. 전원이 바로 끊기면 빈 파일이나 옛 내용이 남을 수 있어. PC로는 검증할 수 없고, 넣으면 저장이 느려질 수 있어 실기기 측정과 함께 결정해야 해.
  3. **10초 넘게 멈춘 저장** — 갤러리 삭제는 진행 중인 저장을 최대 10초만 기다려. 그보다 오래 멈춘 저장이 나중에 끝나면 지운 엽서의 파일이 다시 생겨 주인 없는 파일로 남을 수 있어. 폰에서 본 적은 없어.
- **성능(PC 측정, 실기기 수치로 쓰지 말 것)** — 1.5MB 누끼 기준 중앙값. 초안 저장이 한 번 더 드는 비용은 0장 10ms, 5장 57ms, 10장 94ms, 20장 166ms. 자동저장(0.9초)이 이미 끝났으면 완료 때 초안을 다시 쓰지 않아. 자동저장 전에 바로 완료하면 누끼를 초안 폴더와 정식 폴더에 두 번 복사해. 완료 연타는 저장 중이면 무시돼.
- **자동검증** — JVM 1,918건(세 묶음 978+914+26) 재실행 없이 통과, Debug·AndroidTest APK 빌드 성공, Lint 오류 0·경고 136·힌트 19(전과 같음). 새 시험 7건은 각 10~30회 반복해 실패 0. [세부 보호 범위](TEST-COVERAGE-MAP.md).
- **데이터·보호** — Room schema 21, 초안 v5, 백업 형식, 의존성, UI 무변경.
- **실기기 QA 통과(#97·#98 함께, 앱 코드 `8cf5d82`)** — SM-S936N에 `adb install -r` 1회 성공, 최초 설치 시각 유지. 사용자 요청으로 피코가 ADB로 새 시험 엽서 1장만 조작했어.
  - 저장: 약 3.6MB 누끼 5~10장에서 완료를 누른 뒤 초안 정리까지 약 50~70ms(6회, 파일 시각 기준). 자동저장 전에 바로 눌러도 비슷했어. 이전 빌드는 같은 조건으로 재지 않아 전후 비교는 아니야.
  - 뒤로 연타: 편집 0.25초 뒤 상단 버튼 4번, 폰 뒤로 3번을 각각 눌러도 갤러리에서 멈췄고 마지막 편집이 초안에 남았어. 다시 열어 11장이 그대로인 것도 확인했어.
  - 삭제: 편집 직후 나가 갤러리에서 지운 뒤 시험 엽서의 파일·초안·임시 파일이 남지 않았어.
  - 데이터: 같은 날 `day179b` 백업과 비교해 엽서 21장·책갈피 3개의 모든 값과 사진·초안·장식 파일이 같아. DB 보조 파일 2개와 설치 프로필만 바뀌었어. 앱 오류 0건.
  - 한계: 저장이 끝나기 전에 삭제가 겹치는 순간은 폰에서 만들지 못했어(저장이 너무 빨라 삭제 전에 끝남). 그 경합은 자동시험이 근거야.
- **재개** — 이 작업의 남은 승인 항목은 없어. 다음 후보는 위험 1의 복구 방식 논의이고, 시작은 사용자가 정해.

---

# 앞선 작업 — 2027-01-01 179일차 추가 피코 · 저장 안정성 (EFF-12·ARCH-03)

- **상태** — 구현·로컬 자동검증 완료. 병합 승인은 위 작업과 함께 받았어(PR #97). 작업 브랜치 `fix/day179-save-safety`(기준 main `aa79245`), 수동 표준 모드. 아래 "남은 후보"는 이 PR 위의 별도 브랜치에서 다뤄.
- **EFF-12 (시험만 수정)** — 뒤로 버튼 시험이 누른 뒤 화면을 9번 그리는 데 실제로 약 2.5초가 걸려 2초 이탈 상한을 넘기던 거였어. 앱 문제가 아니야. 그리지 않고 예약된 일만 돌리게 바꿨고 2초 정책과 검증 조건은 그대로야. 새 프로세스 20/20 통과. 저장 대기를 임시로 빼면 20/20 실패하고, 원상 복구는 해시로 확인했어.
- **ARCH-03 (제품 코드 수정)** — 완료 저장 중 꺼지면 다시 열 때 옛 초안이나 옛 정식본이 뜨는 것을 가짜 엽서로 재현한 뒤 고쳤어.
  - 완료를 누른 순간의 상태를 파일 준비보다 먼저 초안에 남기고, 실패하면 정식 파일 교체를 시작하지 않아. 초안은 정식 저장이 성공한 뒤에만 지워.
  - 자동저장·이탈 저장·완료 직전 저장이 `DetailViewModel.writeDraft` 한 곳을 지나. 편집 번호·저장 순서·삭제 중 차단은 그대로야.
  - 누끼 임시 파일이 사라졌지만 확정 사본이 있으면 초안도 그 사본을 써(`ConfirmedDecorationFiles.withConfirmedCutoutFallback`). 이게 없으면 전에는 성공하던 완료가 실패해.
- **한계** — 여섯 정식 파일이 한꺼번에 바뀌는 것을 보장하지 않아. 도중에 꺼지면 정식 파일은 섞일 수 있고, 다시 열어 완료해야 모두 최신이 돼. 그 전에 "원래대로"를 누르면 섞인 정식본이 보일 수 있어. 전원 차단 때 디스크에 안 내려간 내용도 보호하지 못해.
- **자동검증** — JVM 1,911건(세 묶음 978+908+25) 통과, Debug·AndroidTest APK 빌드 성공, Lint 오류 0·경고 136·힌트 19. 908건 묶음의 첫 실행에서는 원래 있던 불안정 시험 1건이 실패해 다시 돌렸어. [세부 보호 범위](TEST-COVERAGE-MAP.md).
- **데이터·보호** — Room schema 21, 초안 v5, 백업 형식, 의존성, UI 무변경. 실기기·사용자 데이터에 접근하지 않았어.
- **실기기 QA** — 이 변경을 포함한 위 작업의 빌드로 함께 통과했어.
- **남은 후보(이번 범위 밖)** — B 느린 저장 중 갤러리 삭제 시 주인 없는 파일, C 초안용 누끼 제자리 덮어쓰기, D 전원 차단 대비 디스크 기록 확인(`fd.sync()` 없음), E 저장 대기 중 뒤로 두 번, `DetailViewModelDeletionRaceTest`의 드문 실패.
- **재개** — 위 작업의 기록을 따라.

---

# 앞선 작업 — 2027-01-01 179일차 추가 피코 · 쓰지 않는 코드와 중복 정리 (EFF-01·02·08·09·10a)

- **상태** — 구현·로컬 자동검증·실기기 QA 완료. PR #96의 앱 코드 커밋 `d3e2c4d`는 필수 CI 전체 검증을 통과했고, CI 재확인 뒤 main 병합까지 승인받았어. 이후 병합 결과는 완료보고에 남겨. 수동 표준 모드, 작업 브랜치 `refactor/day179-eff-cleanup`(기준 main `22b9a99`).
- **묶음 A — 화면에 나오지 않던 코드 제거**
  - EFF-01: 사진·텍스트·라벨 패널의 작업대 이전 스티커 목록, 장수 글자, `+ 추가` 타일, 선택 안내와 `workspaceMode` 분기를 지웠어. 엽서 위 선택과 작업대는 별도 경로라 그대로야.
  - EFF-10a: 미래 우체통의 숨김 계산과 `keepVisible` 분기를 지웠어. 우체통은 기억 저울의 스크롤 안에서 늘 제 높이로 보여.
  - 검증: 관련 시험 89건 통과. 스티커·편집 화면 기록 53개 중 51개가 바이트까지 같았어. 다른 2개는 찍을 때마다 새로 정해지는 도장 잉크 무늬(도장 코드가 같은 실행끼리도 다름)와, 그림은 같고 빈 접근성 항목 2줄만 다른 기록이야. 빈 항목의 원인은 따로 밝히지 않았어.
- **묶음 B — 옛 배경 저장 함수 제거**
  - EFF-02: 아무 화면도 부르지 않던 배경 저장 함수 3쌍을 DAO와 Repository에서 지웠어. 저장은 지금처럼 `updatePostcardBackgroundState` 한 문장으로 해.
  - 검증: DB·배경·보더·대기 저장을 포함한 81건 통과. `21.json` SHA-256 무변경.
- **묶음 C — 달력 종이 공용화**
  - EFF-09: 방문 달력이 따로 갖고 있던 종이 그리기 코드를 지우고 미래 우체통과 같은 `calendarPaperSheet`를 써. 달마다 다른 가장자리와 테이프 값은 그대로 넘겨.
  - 검증: 관련 시험 103건 통과. 달력·달력 넘김·기억 저울 그림 66장이 수정 전과 바이트까지 같아.
- **묶음 D — 진동 공용화**
  - EFF-08: 편지지·사진 스티커·도장·갤러리·방문 달력·인트로의 같은 진동 코드를 `ui/components/ContactHaptics.kt`의 `vibrateOnce`로 모았어. 시간·세기 값과 울리는 위치는 각 화면에 그대로 있어. 시스템 터치 진동 설정을 따르는 `MiniStampInkHaptics`는 제외했어.
  - 검증: 진동 8종의 시간·세기가 수정 전후로 같고 관련 시험 92건 통과.
- **전체 로컬 자동검증** — JVM 1,902/1,902(224 suites, 세 묶음으로 나눠 실행), Debug APK·AndroidTest APK 빌드 성공, Lint 오류 0·경고 136·힌트 19. [세부 보호 범위](TEST-COVERAGE-MAP.md).
- **데이터·보호** — Room schema 21, 초안 v5, 의존성 무변경. 기존 미추적 330개 SHA-256 일치, 보호 브랜치 `c1c4fce` 유지.
- **설치 전 백업** — 기존 백업 `postcard-device-backup-day179.20270101-103226` 무결성 확인(312/312). 설치 직전 상태는 `%USERPROFILE%\postcard-device-backups\postcard-device-backup-day179b.20270101-130341`에 새로 백업했어(312개, DB 21, tar SHA-256 `0af3d36c3ecb7b18c8f64244857f89ac699ce2561619b365c259e4b18d297ecc`).
- **설치·데이터 보존** — 서명 일치 확인 뒤 SM-S936N에 `adb install -r` 1회 성공(APK SHA-256 `4c9cedf1…9d9f3`, 58,800,557 B). 최초 설치 시각 유지, 첫 실행 전 312개 파일 동일. QA와 시험 엽서 삭제 뒤에도 엽서 21장·책갈피 3개의 모든 값과 사진·초안·장식 파일이 설치 전과 같고, 시험 엽서의 파일은 남지 않았어.
- **실기기 QA 통과** — 사용자가 사진·텍스트·라벨 스티커 편집, 달력 넘김과 우체통, 진동을 확인했어. 폰의 진동 기록에서도 10·14·18·22·28ms가 정해진 세기로 나갔고 앱 오류는 없었어. 스티커 탭의 실기기 읽기 목록에는 PC 기록에서 늘었던 빈 항목이 보이지 않았어(PC는 빈 엽서, 폰은 스티커가 붙은 엽서라 조건이 다르고 원인은 미확인).
- **미검증·위험** — 인트로 소인 진동(24ms)은 그날 첫 실행에만 울려 실기기에서 확인하지 못했어. TalkBack을 켠 실제 사용, 실기기 작은 화면·큰 글꼴, instrumentation 21건은 미실행이야. `DetailScreenExitSaveTest.backButton_closesOnlyAfterThePendingSave`의 간헐 실패 원인(EFF-12)은 그대로 남아 있어.
- **범위 밖** — EFF-03·04·05·06·10b·12(조건부), EFF-07·11(보류), ARCH-03(별도 안정성 과제). 이번에 손대지 않았어.
- **재개** — 이 작업의 남은 승인 항목은 없어. 다음 작업은 사용자가 정해.

---

# 앞선 작업 — 2027-01-01 179일차 제코 · 보더 실기기 QA·PR #94 정식 반영 및 차기 백로그 정비

- **최종 판정** — **제1부(보더 실기기 QA 및 PR #94 정식 반영) 완료 / 제2부(기존 UI 디자인 재해석 연구, STOP 8~15) 전면 보류·백로그 이관**. 승인된 후보 코드(`d3e344d5`)와 후보 APK(`app-debug.apk`, SHA-256 `D36ED09CEB4D2E60E99B15790944C1D40FCF2A88FC3220ABD82B97A2B609215C`)는 변경하지 않고 그대로 정식 반영했어.
- **실기기 설치·마이그레이션 (`SM-S936N`)**
  - **설치 전 스냅샷 PC 백업:** `%USERPROFILE%\postcard-device-backups\postcard-device-backup-day179.20270101-103226` 생성(읽기 전용). 총 **312개 파일**(`files`, `databases`, `shared_prefs`, `cache/photo_stickers`), `appdata.tar` 148,168,704 B, SHA-256 `1A59B4BB509AAF55A0BF4148EC84CFD6ED3A82579BDE55F82CD8FA0083380F55`. 백업 전후 기기 일치, PC 추출본 312/312 SHA-256 일치, 사본 DB 무결성 `ok`·schema 20·엽서 21장·책갈피 2개 확인. 기존 12/28 PC 백업(`postcard-device-backup-day175b.20261228-221347`, SHA-256 `0056B64F...`) 유지. 외장하드 럭시는 미연결 상태로 실물 미확인.
  - **업데이트 설치:** 서명 일치(`[afe08f30]`, `CN=Android Debug`, SHA-256 `cec33540...75b9`) 확인 및 게이트 A 승인 후 `adb install -r` 1회 성공. 최초 설치 시각(`2026-10-05 14:19:35`)·서명 유지, 설치본 `base.apk` SHA-256이 후보 APK와 100% 일치, 첫 실행 전 312/312 파일 무변경(`PRE_LAUNCH_DIFF=0`).
  - **Room 20 → 21 마이그레이션:** 앱 `COLD 500ms` 정상 실행, 크래시·SQLite·Room 오류 **0건**. `PRAGMA integrity_check = ok`, `user_version` **20 → 21**, 추가 컬럼 3종(`borderStyle`, `borderTone`, `borderIntensity`) 확인. 기존 엽서 **21장** 기존 컬럼 전체 100% 일치 및 전원 `CURRENT_WHITE`/`DEFAULT`/`REGULAR` 보존, 책갈피 **2개** 일치. 실행 후 변경 파일은 DB 3파일(`postcard_database`, `-shm`, `-wal`)·`profileInstalled`·`ActivityThread.IDS.xml`뿐이며 기존 엽서 사진(23)·초안(16)·확정 장식(64) 변경 0건.
- **검증 결과 (독립 상태 구분)**
  - **실기기 감각 QA (`SM-S936N`, 실행·통과):** 사용자 직접 확인 완료("실기기 검증 완료야~ 일단 전부 다 잘돼"), 게이트 B 승인. 전체 QA 세션 누적 `dumpsys gfxinfo`: **24,728 프레임** 중 지연 프레임 **236건(0.95%)**, 50/90/95/99th percentile **18/18/18/20ms**, `Missed Vsync` 30건(0.12%). `dumpsys meminfo`: `TOTAL PSS` **304.3 MB**(`Native Heap 98.0 MB`, `Dalvik Heap 23.7 MB`, `Graphics 58.5 MB`). `logcat *:E` 앱 오류 **0건**.
  - **로컬 JVM 실패 1건 조사 (STOP 5-3):** `DetailScreenExitSaveTest.backButton_closesOnlyAfterThePendingSave` 단독 `--rerun` 3회 반복 → **2회 PASS / 1회 FAIL**(1차 PASS, 2차 FAIL `DetailScreenExitSaveTest.kt:44`, 3차 PASS; `systemBack`·`goingToBackground` 3/3 PASS). 보더·저장 회귀가 아닌 `timing / race` 환경성으로 확정(`DetailScreenIntegrationHarness.click("뒤로")`의 6회 `tick()` + 본문 3회 `tick(10)` = 총 9프레임 풀스크린 Robolectric Skia 소프트웨어 렌더가 Windows CPU 부하 시 `PENDING_STYLE_SAVE_TIMEOUT_MS = 2_000L` 벽시계 상한을 간헐 초과). PR CI Linux 러너에서는 **1,898/1,898 전체 통과**. 타임아웃·단언 완화 없이 원상 유지.
  - **GitHub Actions CI (실행·통과):** PR #94 `build-and-test` **SUCCESS**(run `52973895865`, 전체 JVM 1,898/1,898·APK 2종·Lint 오류 0). 병합 후 `main` CI **SUCCESS**(run `53071280086`, **`verified-merge` 판정으로 빌드 생략 성공**).
  - **실사용 기기 instrumentation:** **실행 불가**(21건/8파일 컴파일만 확인, 실사용 기기 보호 정책).
  - **미검증·잔여 위험(통과로 처리하지 않음):** ① JVM 간헐적 실패 및 저장 대기 타임아웃 후속 조사 ② 들꽃 L4·색연필 L4 단독 A/B 성능 분리 미측정(전체 QA 세션 누적 실측만 확보) ③ 장시간 사용 메모리 누수 미실행 ④ TalkBack·큰 글꼴 실기기 미실행 ⑤ Instrumentation 21건 미실행 ⑥ 실기기 백업 복원 시험 미실행 ⑦ QA 종료 후 추가 DB 스냅샷 미확보(USB `unauthorized` 전환으로 생략; 설치·마이그레이션 직후 DB·파일 100% 보존은 확인 완료).
- **연구 산출물·보호 자료 보존:** 177·178일차 연구 목업(`docs/ai/mockups/day177-border-study/` 4파일, `day178-border-intensity-study/` 5파일), 미추적 파일 330개, 보호 브랜치 `backup/current-working-app-2026-07-02`(`c1c4fce`) 전부 무변경 보존.
- **Git 상태:** 게이트 C 승인 후 PR #94(`d3e344d5` ← base `ec0757c7`)를 Merge commit(`b7d3f55af6b87153bebf5d4e3d78a74ced6c8f75`)으로 `main` 병합 완료, `main` CI 통과, 로컬 `main` fast-forward 동기화 및 `feat/day178-border-craft-workspace` 로컬·원격 브랜치 정리 완료. 이번 HANDOFF·백로그 기록은 문서 전용 브랜치 `docs/day179-qa-handoff-backlog`(기준 `b7d3f55`)에서 마감하며, 앱·테스트·스키마 코드 변경은 0건이다.

---

# 앞선 작업 — 2026-12-31 178일차 제코 · 보더 6종·4단계 세공 강도·A-2 종이 견본집 정식 구현 (PR #94 병합 완료, main `b7d3f55`)

- **최종 판정** — **구현 및 자동 검증 완료 / 실기기 QA 대기(179일차 이월)**. 사용자 지시에 따라 ADB 연결·실기기 설치·실기기 QA·main 병합은 수행하지 않았어.
- **달라진 앱 기능** — 기존 `배경` 탭 안에 A-2 종이 견본집(`바탕 무늬` | `엽서 테두리`)을 통합해 새 상위 탭 없이 앞면 보더 6종(형압 코튼 프레임·에어메일 리듬·활판 이중 괘선·들꽃 모서리·색연필 네 변·리소 2도 어긋남)과 기준 2종(`보더 없음`·`현행 흰선`), 승인 배색 19종, 그리고 C안 물성 견본 조각 4단계(`담백한`/`단정한`/`섬세한`/`정교한`, 기본 `단정한`)를 고를 수 있어. `보더 없음`과 `현행 흰선`에서는 강도 영역이 접히지만 마지막 선택 강도 저장값은 유지되고, 신규 보더로 돌아오면 그대로 복원돼.
- **데이터·호환성** — Room schema **20 → 21**(`MIGRATION_20_21`: `borderStyle='CURRENT_WHITE'`, `borderTone='DEFAULT'`, `borderIntensity='REGULAR'`). 기존 엽서 외관(현행 흰선)과 데이터 100% 보존, 신규 엽서 기본값도 현행 흰선 유지. `PostcardEditDraft` **v5** 무변경. 배경·보더 7컬럼 단일 SQL UPDATE 원자 저장 및 기존 배경 Undo/Redo 스택 통합.
- **렌더링·성능** — `PostcardRenderSpec.drawBaseContent` → `PostcardBorderRenderer` 단일 파이프라인으로 화면 미리보기(`PostcardFlipCanvasFrame`), 사진첩 썸네일(`PhotoAlbumPanel`), 공유/PNG 출력(`PostcardImageExporter`)을 통합했어. 화면 미리보기(`maxEntries=4, 16MB`)와 견본 조각(`maxEntries=24, 8MB`)은 배경 무늬를 키에서 제외한 `PostcardBorderLayerCache`를 분리 사용하고, 리소 2도 오버프린트는 `minSdk 26` HW/SW 일관성을 위해 1판 기하 클립 기반 사전 혼색 경로를 써. 모든 24종 세공은 결정적 PRNG(`Mulberry32`)를 쓰고 편지지 96px 안전 영역을 침범하지 않아.
- **연구 산출물(STOP 1)** — 177일차 원본(`docs/ai/mockups/day177-border-study/`, 미추적)은 무변경 보존. 178일차 연구 목업(`docs/ai/mockups/day178-border-intensity-study/index.html`, `pc-review-day178-4levels.html`, 미추적)의 3단계 잔존 문구·식별자 6종(`Level 2 · 섬세한`→`2단계 · 단정한`, `3단계`→`4단계`, `Level 1~3`→`Level 1~4`, `MEDIUM`→`REGULAR`, `들꽃 L3·색연필 L3`→`L4`)을 정리했고, 결정 기록과 모바일 목업 QR 코드 표준 후보를 [DECISIONS.md](DECISIONS.md)에 남겼어.
- **검증 결과 (독립 상태 구분)**
  - **로컬 자동검증:** 신규 4파일 20건 및 관련 회귀(`PostcardBorderMigrationTest` 2, `PostcardBorderRendererTest` 9, `BorderEditViewModelTest` 5, `BorderWorkspaceUiTest` 4, `MemoryBookmarkDatabaseTest` 10, `Background*`, `HandDrawnPatternRendererTest`, `PostcardMigrationRegistrationStructureTest`) 전부 통과. 전체 JVM 단일 실행 **1,897/1,898 통과(222 suites)** — 실패 1건은 기존 `DetailScreenExitSaveTest.backButton_closesOnlyAfterThePendingSave`(직전 전체 실행 통과, `systemBack`/`goingToBackground` 통과; 로컬 CPU 부하 중 `click("뒤로")` 6프레임 Skia 렌더가 벽시계 2초 `PENDING_STYLE_SAVE_TIMEOUT_MS`를 넘긴 타이밍 경합). Debug APK(`app-debug.apk`, **58,819,916 B**, SHA-256 `D36ED09CEB4D2E60E99B15790944C1D40FCF2A88FC3220ABD82B97A2B609215C`), AndroidTest APK(`1,160,059 B`) 빌드 성공. Android Lint **오류 0건**·경고 144건·힌트 19건. `git diff --check` 통과. [세부 보호 범위](TEST-COVERAGE-MAP.md).
  - **실사용 기기 instrumentation:** **미실행**(21건/8파일 컴파일만 확인).
  - **실기기 감각 QA:** **미실행 — 사용자 지시에 따라 179일차 이월**(`SM-S936N`).
  - **GitHub Actions CI:** 이 문서 작성 시점에는 미실행. PR 생성 후 필수 `build-and-test` 결과를 최종 완료보고에 기록한다.
- **환경·미검증·위험** — `git-hooks-check.sh`로 `core.hooksPath=.githooks` 활성 및 `pre-commit`·`pre-push` 민감정보 훅 실행 확인 완료. 실기기 L4 프레임 시간(들꽃·색연필), 실제 화면 색감·촉감, 백업·복원 실기기 호환성은 179일차 QA에서 검증 필요.
- **Git·재개(179일차 QA-01~QA-12)** — 기준 main `ec0757c`, 작업 브랜치 `feat/day178-border-craft-workspace`. 179일차 착수 시 ① 최신 백업 확인 및 사용자 승인 후 `SM-S936N`에 `adb install -r` ② QA-01~QA-12(기존 엽서 보존·6종 표현·4단계 조작감·C안 UI·19배색·4레이아웃/96px·저장/재실행/Undo/복제·엽서 격리·들꽃/색연필 L4 성능·스티커/낙서/사진 회귀·앨범/공유/PNG 일관성·마이그레이션/백업 호환) 수행 ③ PR CI와 실기기 QA 모두 통과 뒤 별도 2단계 승인을 받아 `main` 병합.

---

# 앞선 작업 — 2026-12-29 176일차 추가 패코 → 피코 · 최초 독립 백업

- **결과** — PC와 별개인 외장 드라이브 "럭시"에 최초 독립 백업을 만들었고, 사용자가 파일 보관·무결성 기준으로 완료 승인했어. 기준 main `cb41d7a`. 앱 코드·데이터 형식·휴대폰은 건드리지 않았고, 럭시에는 사용자가 직접 복사했어.
- **내용** — 기기 백업 1,011개, Git bundle 1개(main·보호 브랜치·보관 태그), 보호 자료 303개, 복구 정보 7개로 1,322개·1,844,160,195바이트. 여기에 `최종검증기록.txt` 1개를 더해 최종 1,323개·1,844,165,903바이트야.
- **위치** — 기기 백업은 사용자 결정으로 럭시 최상위 `postcard-device-backups`에 그대로 뒀어. 나머지는 `PostcardMemory` 아래 `02_Repository`·`03_Protected_Assets`·`04_Recovery`의 `2026-12-29_cb41d7a`에 있어. 럭시의 `복구안내.txt`에는 옮기기 전 예정 위치가 적혀 있으니, 위치와 복구 절차는 `04_Recovery`의 `최종검증기록.txt`를 따라.
- **검증 구분** — 패코(완료보고 기준): 1,322개 SHA-256 전수 일치, bundle 독립 복구와 `git fsck --full --strict` 통과. 피코(직접 확인): 기기 백업과 보호 자료의 경로·크기, bundle 크기, 복구 정보 7개와 최종 기록의 SHA-256 일치. 피코는 전수 해시와 Git 복구를 다시 실행하지 않았어. 앱 변경이 없어 JVM·APK·실기기 QA는 불필요했어.
- **미검증·미해결** — 앱 단위 복원 시험, 럭시의 실제 잠금·해제, 정기 백업 주기, 보호 자료 V1(320개) 결합 해시 불일치의 원인. 백업한 303개는 V1의 복원본이 아니라 현시점 선별 사본이야.
- **보존·재개** — PC 준비 자료 `%TEMP%\PCM-176-cb41d7a-prepare`(약 500MB)와 PC 기기 백업 원본 `%USERPROFILE%\postcard-device-backups`는 지우지 않아. 다음에 럭시를 연결하면 잠금·해제와 파일 접근을 먼저 확인하고, 준비 자료 삭제 여부는 그 뒤 사용자가 따로 결정해. 기기 백업 원본은 삭제 대상이 아니야.
- **Git** — 작업 브랜치 `docs/day176-backup-handoff`, 변경은 이 장부 한 파일이야. 커밋·푸시·PR·CI 확인까지 승인받았고, main 병합은 별도 승인이 필요해. 이후 결과는 완료보고에 남겨.

## 2026-12-29 176일차 패코 · 워크플로우 감사

- **게이트 A 결정** — 공통 규칙을 참조하는 작업지시서, 연속 단계와 승인 게이트 구분, 관련 기록 중심의 세션 재개, 짧은 중간보고를 [AGENTS.md](../../AGENTS.md) 2·3·6·8절에 적용했어. 플러그인·스킬·MCP, 모델·에이전트, 접근권한·보안, 테스트·CI는 현행 유지로 확정했어.
- **검증** — 기준 커밋과 문구를 비교했어. 승인된 조사는 연속 진행하고, 새 위험은 해당 실행을 멈춰 보고하며, 압축 후에는 누락·상충 정보를 원문에서 복구하고, 병합은 필수 CI 확인 뒤 별도 승인을 기다려. 네 가지 모두 문구 기반 검증이야. 실제 세션 압축, 토큰·시간 절감, 장기 재작업률은 미측정이야. 문서 변경이라 JVM·APK·기기 검증은 불필요했어.
- **Git·재개** — 기준 `82d6352`, 작업 브랜치 `docs/day176-workflow-audit`. 변경 대상은 공통 규칙과 이 장부 두 파일이야. 이후 PR #92로 main에 병합됐어(`cb41d7a`). 정기 감사 주기는 미정이야.
- **이월** — 보더 디자인과 편집 작업 공간 연구는 사용자가 재개일을 정하면 기존 인수인계서의 역할·디자인 정체성 조사, 편집 화면 배치 비교, 디자인·인터랙션 목업 계획부터 이어가. 기존 저장·복원·접근성·제코 ADB 권한 백로그도 이월해.

## 2026-12-28 175일차 추가 피코 · 저장 경합 독립 감사

- **기록 시점** — 수동 표준 모드. PR #90 병합본 `b769176`에서 시작한 `fix/day175-save-race-audit`. 앱 2파일, 시험 5파일, 기존 기록 2파일. 실기기 QA와 조건부 병합까지 승인받았어. 이후 PR·필수 CI·병합·main CI·동기화 결과는 완료보고에 남겨.
- **PR #90 재검토** — 즉시 저장(사진 조정·배경·레이아웃·글귀·뒷면)의 순서 공유, 이탈 뒤 완료, 재조회에서 새 결함은 찾지 못했어. 다만 같은 종류의 보호가 꾸미기 초안·완료 저장에는 없었어.
- **재현하고 고친 결함**
  1. 완료 저장 중 도착한 편집(붙이기 연출, 스티커 복제 완료 등)이 초안과 함께 지워지거나 화면에서 사라졌고, "원래대로" 기준에 저장되지 않은 값이 섞였어. 누른 순간의 상태만 확정하고, 그 뒤의 편집은 화면과 초안에 남겨.
  2. 완료 저장이나 자동저장이 실패한 뒤 나가면 마지막 편집을 다시 저장하지 않았어. 예약 여부가 아니라 디스크에 없는 편집이 있는지로 판단해.
  3. 이탈 저장이 2초를 넘긴 채 같은 엽서를 다시 열면 옛 상태로 시작했어. 새 화면은 그 엽서의 진행 중인 꾸미기 저장이 끝난 뒤에 읽어.
  4. "원래대로" 직후 나가면 버린 초안이 되살아났고, 직후의 새 편집은 폐기에 휩쓸릴 수 있었어. 폐기는 화면이 닫혀도 끝내고, 누른 순간까지만 지워.
  5. 불러오기가 끝나기 전의 자동저장·완료가 디스크의 초안을 덮을 수 있었어. 불러온 뒤에만 저장해.
  6. 카메라에서 DB 등록이 끝난 직후 화면이 종료되면 엽서는 남고 사진 파일이 지워졌어. 등록은 취소로 끊지 않아.
- **데이터·형식** — Room 20, 초안 v5, 확정 파일 형식, UI, 의존성 무변경. 기존 파일을 변환하거나 일괄 삭제하지 않아.
- **로컬 자동검증** — 신규 11건 수정 전 실패 → 수정 후 통과. 최종 JVM 1,878/1,878(218 suites). Debug APK·AndroidTest APK 빌드 성공, Lint 오류 0·경고 121·힌트 19. [세부 보호 범위](TEST-COVERAGE-MAP.md).
- **백업·설치** — 12월 28일 22시 13분 47초 신규 PC 백업. 파일 310개, 폰 전후와 tar 내부 해시 일치, DB 무결성 정상, 스키마 20. tar SHA-256 `0056b64f56cd9507f0e10453ebce54d58f97189b0a4607039fa45c47c86f8461`. 기존 백업 12개 해시 유지. 서명 확인 후 SM-S936N에 `adb install -r` 1회 성공, 최초 설치 시각 유지, 첫 실행 전 310개 파일 동일. 실제 폰 복원 시험은 하지 않았어.
- **실기기 QA 통과** — ADB로 새 시험 엽서 1장에서 네 가지를 확인했어. 촬영 저장(사진 1개만 추가), 스티커 복제 → 즉시 완료 → 시스템 뒤로가기 후 재진입(2장·누끼 2개 유지), 스티커 삭제 직후 이탈(초안 저장, 확정본 유지), "원래대로" 직후 이탈(초안 삭제, 재진입 때 되살아나지 않음). 61번에는 확정 스티커가 있어 조작하지 않았어. 시험 엽서 삭제 뒤 엽서 21개 행 전체·책갈피·초안 16개가 백업과 같고 남은 시험 파일은 없어. DB 관련 파일과 설치 프로필만 변경됐어. 저장 지연·실패는 폰에서 만들지 않아 자동시험이 근거야. 사람이 평가하는 조작감과 실기기 instrumentation은 미실행이야.
- **후속 백로그** — 느린 이탈 저장이 도는 중에 갤러리에서 그 엽서를 지우면 주인 없는 초안 파일이 남을 수 있어(엽서 번호는 재사용되지 않아 다른 엽서에 섞이지 않음). 사진을 자른 직후 취소되면 등록되지 않은 사진 파일이 남을 수 있어. 확정 파일 교체 도중의 실패·강제 종료, 사진 미리보기 저장 실패와 Undo 실패 복원 정책은 그대로 별도 과제야.

## 2026-12-28 175일차 패코 · 저장 경합 수정과 실기기 검증

- **기록 시점** — 수동 표준 모드. PR #89 병합본 `05e1abb`에서 시작한 `fix/day175-save-integrity`의 앱 1파일, 시험 2파일, 기존 기록 2파일이 커밋 대상이야. 게이트 B와 조건부 연속 작업 승인에 따라 실기기 검증까지 마쳤어. 이후 PR·필수 CI·병합·main CI·동기화 결과는 완료보고에 남겨.
- **고친 문제** — 잠금 대기 중 다른 엽서의 조정값을 쓰던 오류를 실제 ViewModel과 가짜 DAO로 재현했어. 사진 조정 9종은 엽서·편집 세션별로 구분하고, 같은 세션의 최신 미리보기만 반영해. 다른 세션이 됐으면 원래 엽서의 요청값을 써. 늦은 실패가 새 화면을 되돌리지 않아.
- **추가 재현과 수정** — 두 ViewModel의 같은 엽서 쓰기 순서 역전, 이탈 대기 2초 경과 후 화면 종료로 인한 대기 저장 유실, 조회 중 다른 화면에서 저장했을 때 옛 값 표시를 확인했어. 같은 저장소·엽서의 즉시 저장 순서를 공유하고 상한을 넘긴 DB 쓰기는 화면 종료 후에도 끝내. 조회 중 새 요청이 들어오면 다시 읽어. 레이아웃의 늦은 성공 되쓰기와 레이아웃·수식언 연속 실패 시 잘못된 복원도 고쳤어. Room 20·초안 v5·UI·의존성은 그대로야.
- **로컬 자동검증 실행** — 수정 전 실패 확인 후 관련 87건, 최종 JVM 1,867/1,867(218 suites) 통과. Debug APK·AndroidTest APK 빌드 성공, Lint 오류 0·경고 121·힌트 19. [세부 보호 범위](TEST-COVERAGE-MAP.md). 보호 자료 320개 V1과 로컬·원격 보호 브랜치 `c1c4fce` 일치. 별도 미추적 로컬 설정 1개는 건드리지 않았어.
- **백업·설치** — 12월 28일 20시 42분 40초 신규 PC 백업. 앱 파일·DB(WAL·SHM 포함)·설정·사진 스티커 캐시 309개, 147,906,645 B. 폰 전후와 tar 내부 모든 파일 해시 일치. tar SHA-256 `5ea65587804277dbd88f11ab6ded7fc020d6ede07f7b903c1958efad1d635d81`. 별도 PC 사본 DB 무결성 정상, 스키마 20. 12월 27일 백업 해시 유지. 실제 폰 복원 시험은 하지 않았어. 서명 확인 후 SM-S936N에 `adb install -r` 1회 성공, 최초 설치 시각 유지. 검증 APK와 설치본 일치, 첫 실행 전 309개 파일 동일.
- **실기기 QA 실행** — ADB로 61번만 조작했어. 크기 100→110%와 실행 취소·다시 실행·원복, 블러 연속 조정 직후 나가기와 재진입(35%) 및 0% 원복, 우표→폴라로이드 재진입과 우표 원복을 화면과 DB 사본으로 대조했어. 최종 21개 행 전체와 초안 16개(16번 포함)·원본·사본이 백업과 같고 파일 누락은 없어. DB 관련 파일·설치 프로필·방문 기록만 변경 또는 추가됐어. 사람이 직접 평가하는 조작감과 실기기 instrumentation은 미실행이야.
- **남은 한계** — 프로세스가 살아 있는 동안의 같은 저장소 안에서 검증했어. 실제 Room·디스크 장애, 프로세스 종료, 꾸미기 확정 파일 부분 교체, 확정 후 초안 정리 사이 종료, 사진 미리보기 저장 실패와 Undo 실패 복원 정책은 별도 과제야. 업무지시서 008 원문은 찾지 못해 확인된 기록과 당일 직접 지시를 따랐어.

## 2026-12-27 174일차 피코 · 건전성 감사, 퇴역 코드 정리, 스티커 파일 누수 수정

- **상태:** 수동 표준 모드, 브랜치 `chore/day174-health-cleanup`(기준 main `904cc56`, PR #88 병합 완료). 게이트 A(B1~B4·C1~C4)·추가 게이트 A-D(D1~D3)·게이트 B(백업·설치·실기기 QA)·게이트 C(문서·커밋·push·PR·CI 확인) 승인 완료. PR 번호·SHA·CI·캐시 결과는 완료보고에 남긴다. **게이트 D 승인 전에는 main 병합과 브랜치 삭제를 하지 않는다.**
- **앱에서 달라진 점:** 붙인 스티커를 지우거나 되돌리거나 "원래대로"를 누른 뒤 편집을 나가면, 아무도 쓰지 않게 된 원본·누끼 파일을 정리한다. 전에는 폰에 계속 남았다.
- **데이터·형식:** Room schema **20**, 편집 초안 **v5**, 확정 파일·공유·내보내기 형식 무변경. 기존 사용자 파일 일괄 삭제·변환 없음.
- **보호 자료:** 미추적 보호 자료 **320개**, V1 결합 해시 `97e53710f843d007c99e598dc189d7f11b6721655dc51b47e04d57a5728adec9` 일치. 산식은 이번 신규 테스트 1개와 Kotlin 실행 중 표시(`.kotlin/sessions/*.salive`)를 빼고, 경로 순으로 `<소문자 sha256>  <슬래시 경로>\n`을 이어 다시 SHA-256. 백업 브랜치 `backup/current-working-app-2026-07-02`(`c1c4fce`)는 로컬·원격 모두 그대로다.

## A. 고아 파일 실태조사 (SM-S936N, 읽기 전용)

- **고아 후보 60개, 약 33.2MB:** 없는 엽서의 파일과 DB에 연결되지 않은 사진 22개(약 8.9MB), 살아 있는 엽서 폴더 속 미참조 파일 38개(약 24.4MB). 12월 12일 백업의 41개(약 23.9MB)에서 19개 늘었고, 그중 18개는 엽서 58·59의 스티커, 1개는 엽서 57의 무늬다.
- **별도:** 확정 상태와 초안이 쓰지 않는 스티커 캐시 28개, 약 35.7MB.
- **삭제하지 않았다.** 이 수치는 삭제 승인이 아니다. 초안 16에는 저장하지 않은 도장 2개의 기록이 있다.
- **진단 도구의 한계:** `OrphanFileDiagnostics`와 `StickerAssetDiagnostics`는 앱에 연결하지 않은 읽기 전용 도구다. 살아 있는 엽서의 테이프 사진·배경 무늬 폴더 내부, 보관함 3종의 미등록 항목, 촬영·테이프 제작·공유 캐시, 실행 중 되돌리기 기록은 보지 못한다. 이번에 범위를 넓히지 않았다.
- 파일이 없는 참조는 엽서 52의 1건뿐이다. 배경 제거를 끈 스티커의 옛 누끼 주소라 표시에 영향이 없다.

## B. 퇴역 코드 정리

| 번호 | 제거 | 판단 근거 |
|---|---|---|
| B1 | `futureMailShipSlotIndex`와 전용 테스트 2건 | 129일차에 화면에서 빠져 테스트만 쓰던 계산 |
| B2 | `TapeBoxGeometry.REST` | 쓰는 곳과 테스트 모두 0 |
| B3 | 미사용 import 18개(실험실 15, 테스트 3) | 컴파일로 확인 |
| B4 | `drawCentered`의 `maxHeight` 인자 | 본문에서 쓰지 않음. 폰에서 "담기" 글자 표시 확인 |

- **잃은 보호 범위:** 없음. 제거한 테스트 2건은 함께 제거한 함수만 검사했고, 화면이 쓰는 `futureMailProgressPercent` 검사는 그대로다.
- **보존:** 종이 라벨 선택줄과 빠끔 얼굴 그림(사용자 결정 전 삭제 금지), 사진 스티커 크기·회전 핸들과 테스트, 고아 진단 도구 2개, 실험실 3종, 옛 데이터 호환 코드.
- **보류:** `PostcardBackgroundPattern.symbol`, 본문이 같은 중복 구현 4쌍, 다른 테스트의 비슷한 낡은 설명.

## C. 테스트 품질 감사

- **범위:** 1,839건을 자동 정적 검사로 전수 선별하고, 의심되는 것 중 일부만 본문을 읽었다. **전부 정독한 것은 아니다.** 항상 참인 단언, 예외 삼킴, 비활성 테스트는 검출 0.
- **C1** 초안 삭제 테스트 2건: 사실상 같던 시험을 "지울 초안이 없음"과 "초안은 있고 누끼 폴더만 없음"으로 나누고 반환값과 파일 상태를 확인한다.
- **C2** 공유 캐시 정리 테스트 2건: 예외가 없는지만 보던 것에 폴더 상태 확인을 추가했다.
- **C3** "취소" 글자색 테스트: 검사할 글자를 하나도 못 찾아도 통과하던 빈틈을 막았다.
- **C4** `StructureTestSource.kt`: "Robolectric이 없다"는 낡은 설명을 현재 기준으로 고쳤다.
- **결함 주입:** 저장소 밖 사본에서 C1~C3 모두 의도한 이유로 실패했고, 정상 코드에서 다시 통과했다. C3은 첫 주입에서 "취소" 6곳을 빠뜨려 다시 했다.

## D. 스티커 파일 누수 수정 (`DetailViewModel.kt`)

- **재현(실제 ViewModel과 임시 폴더):** 실패 7건과 정상 대조 2건.

| 상황 | 원본 | 초안 누끼 |
|---|---|---|
| 붙임 → 삭제 → 나가기 | 남음 | 남음 |
| 붙임 → 되돌리기 → 나가기 | 남음 | 남음 |
| 붙임 → 삭제 → 나가기 → 다시 열어 완료 | 남음 | 정리됨 |
| 붙임 → 되돌리기 → 완료 | 남음 | 정리됨 |
| 붙임 → 되돌리기 → 새 편집 → 완료 | 남음 | 정리됨 |
| 붙임 → "원래대로" | 남음 | 정리됨 |
| 삭제 뒤 되돌리기 기록이 한도를 넘김 | 정리됨 | 남음 |
| 대조: 붙임 → 삭제 → 바로 완료 | 정리됨 | 정리됨 |
| 대조: 스티커를 둔 채 나가기 | 보존 | 보존 |

- **확인된 원인:** ① 나갈 때 곧 사라질 되돌리기 기록을 아직 쓰는 것으로 보고 건너뛰었고, 정리 목록도 화면과 함께 사라졌다. ② 되돌리기·"원래대로"로 빠진 스티커는 정리 목록에 오르지 않았다. ③ 초안 누끼 폴더는 개별 정리 대상이 아니었다. 이미 쌓인 엽서 58·59의 파일은 모양이 같지만 당시 조작은 확인할 수 없다.
- **D1** 버려지는 되돌리기 기록과 "원래대로"로 빠지는 스티커 파일을 정리 목록에 올린다.
- **D2** 나갈 때 마지막 편집까지 초안에 저장된 것이 확인되고, 완료 저장·배경 제거·복제·통에 담기·공유·내보내기가 진행 중이 아닐 때만 정리한다. 저장 확인부터 기록 비우기까지 중단점이 없어 그 사이에 새 편집이 끼지 못한다.
- **D3** 초안 누끼는 나갈 때만, 그 엽서의 초안 누끼 폴더 안 파일로 한정해 정리한다.
- **보호:** 현재 화면·확정 기준선·디스크에 저장된 초안·유효한 되돌리기 기록이 쓰는 파일은 지우지 않는다. 완료 저장이 일부만 끝나면 양쪽 상태를 모두 보호한다. 복제 스티커가 같이 쓰는 원본, 스티커 통, 다른 엽서의 파일도 보호한다. 저장 실패·시간 초과면 하나도 지우지 않는다.
- **개발 중 잡은 회귀 1건:** 첫 구현은 지울 파일이 없어도 글자·라벨과 함께 쓰는 되돌리기 기록을 비웠다. 전체 테스트(1,857건 중 1건 실패, `PhotoAdjustmentViewModelTest`)가 잡았고, 지울 파일이 있을 때만 비우도록 고친 뒤 전용 테스트를 추가했다. 폰에 설치하기 전이었다.
- **알려진 한계:** 편집 중 앱이 강제 종료되면 파일이 남을 수 있다. 폴더를 훑는 자동 청소는 없어서 기존 후보 60개와 캐시 28개는 이 수정의 대상이 아니다. 단, 엽서를 "완료"하면 그 엽서의 초안 누끼 폴더가 통째로 정리되는 기존 동작은 그대로다.

## E. 검증 결과 (독립 상태 구분)

- **JVM 테스트:** **1,858/1,858 통과, 218 suites**, 실패·오류·건너뜀 0. 173일차 1,839건 → B1 테스트 2건 제거로 1,837건 → D 신규 21건으로 1,858건. 상세는 [테스트 보호지도](TEST-COVERAGE-MAP.md) 맨 위 절.
- **결함 주입(D):** 저장소 밖 사본에서 안전장치 6종을 하나씩 빼자 모두 실패로 잡았고, 정상 코드는 21건 통과했다.
- **APK 2종:** `app-debug.apk` 58,762,101 B, SHA-256 `c1b01b65e5771e5ae23d4ad66beb7a5467c7a1570b264547d79ce2e4e9032e21`. instrumentation APK는 **컴파일만** 했고 21건/8파일은 실기기에서 실행하지 않았다.
- **Lint:** 오류 0, 경고 121, 힌트 19(173일차 경고 123).
- **정전 구분:** 전체 검증 중 Lint 단계에서 전원이 나갔다. JVM과 APK 2종은 정전 전 결과이고, 재개 뒤 입력이 같아 Gradle이 다시 돌릴 필요가 없다고(UP-TO-DATE) 판정했다. Lint 분석과 결함 주입은 정전 뒤 새로 돌렸다. 정전 뒤 추적 파일 손상 0, `git fsck` 이상 없음, B·C diff는 정전 전에 보관한 것과 같았다.
- **설치 전 백업:** 2026-12-27 12:39:52 생성. 대상은 앱 내부 파일, DB(본체·WAL·SHM), 앱 설정, 스티커 캐시. 나머지 캐시와 폰 갤러리 원본은 제외. **297개, 142,141,513 B**(tar 142,393,344 B, SHA-256 `e3ce178f661a46705848d84d879ccabb317c1f7784f5f8d60624634828f6a112`). 백업 전후 폰이 같았고, PC 복원 사본의 경로·크기·해시 297개가 폰과 일치했다. 사본 DB는 integrity ok, schema 20, 엽서 20장, 초안 16개. 게이트 C에서 tar 해시와 파일 수를 다시 확인했다. **실제 폰에 되돌리는 시험은 하지 않았다.**
- **설치:** `adb install -r` 1회 성공. 서명과 최초 설치 시각 유지, 설치본 해시는 검증한 APK와 같고, 첫 실행 전 앱 파일 297개가 완전히 같았다.
- **실기기 QA 9/9 통과(SM-S936N):** 사용자가 먼저 직접 조작했고 이상을 말하지 않았다. 이어 사용자 요청으로 피코가 ADB로 시험 엽서 61에서 다시 조작했다.
  - 화면과 파일로 함께 확인: 붙이고 재진입, 삭제 → 실행 취소 → 다시 실행, 삭제 후 나가기, 복제본 하나만 삭제, 완료 저장과 "원래대로", 붙이고 실행 취소 후 나가기.
  - 화면으로만 확인: 갤러리 첫 화면(12월 9장), 글자·라벨 실행 취소와 다시 실행, 색 견본집 "담기" 글자.
  - 기존 엽서 20장의 DB 행·사진·초안·꾸미기 파일은 설치 직후와 같고 사라진 파일은 0이다. 엽서 61에 남은 스티커 파일 4개는 모두 쓰는 파일이다. 앱 크래시 기록 0.
- **확인하지 못한 것:** 손맛은 ADB로 볼 수 없다. 강제 종료, 저장 실패, 저장 공간 부족은 폰에서 시험하지 않았다(저장 실패와 시간 초과는 자동 테스트로만 확인).

## 다음 후보 (모두 미승인)

1. 고아 진단 범위 확장: 살아 있는 엽서의 테이프 사진·무늬, 보관함 미등록 항목.
2. 이미 쌓인 파일(후보 60개·캐시 28개)의 안전한 정리 방안. 백업과 별도 승인이 필요하다.
3. 인트로 손 도장 시간 테스트: 실제 도장 시간이 바뀌어도 잡지 못한다.
4. 시험 엽서 61은 사용자 지시로 보존 중이다. 임의로 지우지 않는다.

---

# 앞선 작업 — 2026-12-26 173일차 추가 작업 제코 · 잠재적 결함 4종 정밀 조사 및 안정성 개선 (PR #88 병합 완료, main `904cc56`)

- **상태:** 수동 표준 모드, 브랜치 `fix/day173-editor-stability`(기준 main `c1357a4`, PR #85·#86·#87 병합 완료). 게이트 A(A-확장 + Redo 소멸 정리, B-표준 + 6단계 취소 정리, C-권장, D-수정)·게이트 B(실기기 설치·선행 검증·사용자 감각 QA 4/4 통과)·게이트 C(문서 갱신·4개 독립 커밋·push·PR·CI 캐시 재사용 검증) 승인 완료. 최종 PR 번호·SHA·CI 결과·신규 캐시 적중 여부는 완료보고에 남기며, 게이트 D 승인 전 main 병합과 브랜치 정리는 실행하지 않는다.
- **데이터·형식·보호 자료:** Room schema **20**, 편집 초안 **v5**, 확정 파일·공유·내보내기 형식 무변경. 기존 사용자 데이터 삭제·초기화·일괄 변환 없음. 미추적 보호 자료 **320개** 무변경(최종 수정 시각 2026-12-22 21:56:19 이전, `.kotlin/errors` 3건 포함 변경 0건; 표준 V1 Ordinal/소문자 해시 `97e53710f843d007c99e598dc189d7f11b6721655dc51b47e04d57a5728adec9`, STOP 0 PowerShell/대문자 해시 `223f950afc4e82f48991fcde2c34a1ae95d72225b47d754038693087087dc376`로 산출 방식 차이 해소). 백업 브랜치 `backup/current-working-app-2026-07-02`(`c1c4fce`) 보존.

## 이번에 수정한 내용 (작업 A~D 독립 4커밋)

- **작업 A — 마스킹테이프 사진 참조 보호 및 고아 파일 방지 (`DetailViewModel.kt`):**
  - `loadStickerSealStateAndAutoRestoreDraft`에서 `confirmedMaskingTapesBaseline` 대입을 Main 상태 노출 전으로 이동.
  - `isMaskingTapePhotoStillReferenced`, `awaitMaskingTapePhotoCleanupSweep`, `deleteMaskingTapePhotoIfUnreferenced` 3곳에 `confirmedMaskingTapesBaseline` 참조 보호 추가(`isStickerFileReferenced` 재사용, `.distinctBy { it.id to it.photoUri }`).
  - `saveEditsAndClearDraft` 성공 시 기준선 교체 직전 탈락한 이전 확정 URI 정리, `revertToConfirmedState`에서 `draftSaveMutex` 초안 삭제 완료 후 폐기된 미확정 URI 정리, `recordMaskingTapeSnapshotForUndo`에서 Redo 소멸 시 미참조 미확정 URI 정리(기존 `DecorationEditHistory` 구조 유지).
- **작업 B — `CancellationException` 처리 및 6단계 취소 자원 정리 (`DetailViewModel.kt`, `PhotoStickerAssetOperations.kt`, `StickerStashOperations.kt`, `PhotoStickerDetailScreen.kt`):**
  - `extractBackgroundColorsFromPhoto`에 `CancellationException` 재전파 추가(취소 시 `Error("Job was cancelled")` 오염 제거).
  - `copyCameraOriginal`, `copyGalleryOriginal`, `importStashedPhoto` 3곳 방어적 `CancellationException` 재전파 추가.
  - 호출자 3곳(`importCameraPhotoStickerOriginal`, `importGalleryPhotoStickerOriginal`, `importStashedPhotoSticker`)에 `isActive` 선검사·`CoroutineStart.UNDISPATCHED`·소유권 이전 플래그(`handedOff`)·`ensureActive()`·`finally` 안전 정리(`cleanupUnattachedStickerImport`, `NonCancellable + Dispatchers.IO`, `deleteOriginalIfUnreferenced`·`deleteStickerCacheFile` 경유) 적용으로 IO 시작 전~반영 직전 취소 시 미부착 사본·캐시·임시 캡처 파일 정리 및 반영 후·참조 중 파일 보호.
  - `PhotoStickerDetailScreen.launchStickerCameraCapture` `onFailure` 시 임시 `captureFile` 정리 추가.
- **작업 C — 장식 5종 및 낙서 입력 보호 (`PlacedDecorationLayers.kt`, `DetailScreen.kt`):**
  - 붙인 장식 5종(사진·글자·라벨 스티커, 마스킹테이프 `TapePlacedSelectionLayer`, 도장)과 `DoodleCanvasLayer` 입력 가드에 `controlsEnabled` 연결(저장·공유·내보내기·삭제·배경제거·800ms 앞뒤 뒤집기 중 입력 차단 및 진행 중 제스처 즉시 취소).
  - 글자·라벨 스티커 2손가락 팬(`pan`) 억제 및 글자·라벨·테이프 `postcardPreviewSize == IntSize.Zero` 가드 추가.
  - `PlacedSealsLayer`에 `!sealStampSession.isAiming && !sealStampSession.isStamping` 자체 가드 및 `awaitPointerEventScope` `try/finally` 최소 가시 영역 보정 추가.
  - 의도적 UX 차이 6종(라벨 고정 크기, 테이프 분리 입력층·1손가락·순환 선택, 스티커 3종 통합 탭·집중, 라벨의 낙서 위 z-order, 도장 확장 히트·자유 이동 후 보정·들림 없음, 스티커 탭 이탈 시 선택 해제) 모두 보존.
- **작업 D — 사진 스티커 크기 조절 핸들 좌표계 수정 (`CanvasGeometry.kt`, `PlacedDecorationLayers.kt`):**
  - `beginPhotoStickerScaleHandleGesture`·`computePhotoStickerScaleHandleDrag` 순수 계산 함수로 분리해 `startOffset +` 누락과 `IntSize.Zero` 가드 누락 해결.
  - 실제 Composable 드래그 검증 중 발견한 2차 원인(핸들 이동으로 인한 로컬 `dragAmount` 상쇄)도 `onGloballyPositioned` + `LayoutCoordinates.localToRoot` 기준 변위로 함께 보정. 비활성 `StickerEditMode.Scale`/`Rotate` UI는 활성화하지 않음.

## 검증 결과 (독립 상태 구분)

- **로컬 자동 검증 (실행 · 통과):**
  - 전체 JVM 단위 테스트(`:app:testDebugUnitTest --offline`): **1,839/1,839 통과, 217 suites**, 실패·오류·건너뜀 0(기준 1,816 대비 **+23건 추가, 삭제 0건, 구조 단언 1건 갱신**; 작업 A~D 신규 회귀 테스트 모두 수정 전 실패 Red → 수정 후 통과 Green 입증). 상세는 [테스트 보호지도](TEST-COVERAGE-MAP.md) 맨 위 절 참고.
  - Debug APK 빌드(`:app:assembleDebug --offline`): `app-debug.apk` **58,759,918 B**, SHA-256 `DAA892AF087B1EDAB88BC26876E59E25A702D781E1BE8D691509A0226D5380AF`.
  - Instrumentation APK 컴파일(`:app:assembleDebugAndroidTest --offline`): `src/androidTest` **21건/8파일** 컴파일 성공(**실기기 미실행**).
  - Android Lint(`:app:lintDebug --offline`): 오류 **0건** · 경고 **123건** · 힌트 **19건**(합계 142건, 신규 경고·힌트 0건).
  - 민감정보 검사 통과, `git diff --check` 종료 0, 보호 자료 320개 전후 해시 일치.
- **실기기 설치 및 데이터 무결성 (`SM-S936N`, 실행 · 통과):**
  - 승인된 `adb install -r` 1회 성공(`Performing Streamed Install / Success`).
  - 설치 전후 서명 `[afe08f30]`, `versionCode=1`/`versionName=1.0`, `firstInstallTime=2026-10-05 14:19:35` 유지(`lastUpdateTime=2026-12-26 15:40:32`).
  - 설치 전후 `postcard_database`(`87fb3edb...`), `-shm`(`0c6fa92b...`), `-wal`(`4f33ef63...`) 3파일 해시 및 `files/` 262파일 결합 SHA-256(`062a3350...`) 바이트 일치.
  - ADB 선행 검증 전후 시험용 엽서 ID 60 외 기존 사용자 엽서 파일 결합 SHA-256(`2de85bcb...`) 일치.
- **ADB 실기기 선행 검증 (`SM-S936N`, 시험용 엽서 `2026-12-25` ID 60 전용, 실행 · 통과):**
  - 갤러리 기존 엽서 목록(2026년 12월 8장 등) 정상 표시, 스티커·테이프·도장·낙서 탭 전환 정상.
  - 작업 B: 배경 `사진에서 색 추출` 실행 80ms 뒤 뒤로가기·재진입 시 취소 오류 문구 미발생.
  - 작업 C: 낙서 `형광펜` 선택 후 `뒷면으로 뒤집기` 100ms 시점 앞면 드래그 차단(`0개` 유지) → 앞면 복귀 후 정상 드래그 `1개` 입력.
  - 저장·재실행: `꾸미기 완료 저장`(`doodle_states/60.txt` `327 B`) → `am force-stop` 강제 종료·재실행·재진입 시 `1개` 보존 → `전체 지우기` + 저장으로 `0개(0 B)` 원복.
  - `logcat` 앱 크래시·`DetailViewModel` 오류 0건.
- **사용자 감각 QA (`SM-S936N`, 실행 · 4/4 통과):** 기존 엽서 사진·장식 표시 / 글자·라벨 2손가락 조작 / 마스킹테이프 및 기존 장식 손맛 / 뒤집기·저장 중 입력 차단 및 조작 재개 모두 정상, 특이사항 없음.
- **GitHub Actions CI & 신규 캐시 검증:** 이 문서 작성 시점에는 미실행. PR 생성 후 필수 `build-and-test` 결과와 패코 PR #87 신규 캐시 실제 재사용 내역을 완료보고에 별도 기록한다.

## 상태별 분류 및 후속 후보

- **수정 완료:** 마스킹테이프 확정 기준선 보호·로드 순서·완료 저장/원래대로/Redo 소멸 고아 방지, 배경 색 추출 `CancellationException` 삼킴, 스티커 가져오기 3곳 방어적 재전파·6단계 취소 자원 정리·카메라 실행 실패 임시 파일 정리, 장식 5종·낙서 `controlsEnabled` 차단, 글자·라벨 2손가락 팬 억제, 글자·라벨·테이프 `IntSize.Zero` 가드, 도장 조준/찍기 중 차단·취소 시 최소 가시 보정, 사진 스티커 크기 핸들 `startOffset`·`IntSize.Zero`·`LayoutCoordinates.localToRoot` 보정.
- **정상 동작으로 확인:** 장식 5종 간 의도적 UX 차이 6종(라벨 고정 크기, 테이프 분리 입력층·1손가락·순환 선택, 스티커 3종 통합 탭, 라벨 z-order, 도장 확장 히트·자유 이동 후 보정·들림 없음, 스티커 탭 이탈 시 선택 해제).
- **제품 정책 판단 필요 (미변경):** C-4 스티커·도장 탭에서 빈 공간 드래그 시 배경 사진 이동/확대 허용 여부(`PostcardPhotoGesture.kt`), 비활성 `StickerEditMode.Scale`/`Rotate` 및 핸들 2종의 향후 제거 또는 재연결 여부.
- **추가 연구 필요:** 기존 엽서에 이미 누적됐을 수 있는 폴더 내부 고아 파일의 읽기 전용 진단 범위 확장(`OrphanFileDiagnostics`), 업무지시서 008(사진 조정 저장 데이터 무결성 시나리오 A~E).
- **실제 환경 미검증:** 실기기 instrumentation 21건 실행(컴파일만 확인), TalkBack, 큰 글꼴 실기기, 실제 카메라 앱 촬영 중단·취소, 비활성 `StickerEditMode.Scale`/`Rotate` UI 실기기 조작.

---

# 앞선 작업 — 2026-12-26 173일차 추가 작업 패코 · CI 캐시 정비

- **현재 기록 시점** — #85와 #86이 병합된 main `7f9e05b`에서 `fix/day173-ci-cache` 작업. 게이트 A~D 일괄 승인, 실기기 설치 생략. 아래 피코의 병합 대기 문구는 당시 기록이야. 이번 PR 번호와 병합 SHA, 실제 캐시 저장 여부는 최종 보고와 Actions에서 확인해.
- **#86 마감** — [PR 1차](https://github.com/KimJinha-JJin/post-card-memory/actions/runs/51892905550/attempts/1)는 Maven Central에서 Robolectric `nativeruntime-dist-compat-1.0.20.jar`를 받던 중 HTTP 429로 실패했어. [2차](https://github.com/KimJinha-JJin/post-card-memory/actions/runs/51892905550/attempts/2)는 10분 30초, [main](https://github.com/KimJinha-JJin/post-card-memory/actions/runs/51895221642)은 9분 45초에 전체 검증을 통과했어. 두 XML 모두 오류 0·경고 133·힌트 19건이야. 로컬 0·123·19건과 경고 10건 차이의 원인은 미확인이야.
- **원인** — PR의 `.scan-history`에 루트 빌드·설정 스크립트가 중복돼 라이브러리 키가 main `1b60544e…`에서 PR `61b0372e…`로 달라졌어. 두 시도 모두 라이브러리 복원에 실패했어. main은 12월 20일의 동일 키를 복원하고 저장을 건너뛰어 새 Lint 다운로드를 추가할 수 없었어. 기존 캐시의 개별 Lint 파일은 미확인이야.
- **변경** — 검사 사본을 제외한 빌드 입력과 환경으로 `pcm-v1` 키를 한 번 계산해. PR은 복원만 하고 main은 전체 검증과 Lint 보고서 검사·업로드 성공 뒤 새 키를 저장해. verified-merge는 main의 동일 키를 확인해야 해. 조회 실패 시 전체 검증하고 docs-only 조건은 유지해. 복원 액션이 실패해도 검사 순서를 이어가며 실패 상태를 보존해.
- **로컬 검증** — YAML·Bash 구문, 모의 범위 판정 18건(기존 13건에 해당하는 시나리오 재구성 포함), 실행 조건 8건, Lint 상태 5종, 입력 6개 변경과 PR 사본 제외, 민감정보 회귀 50건, diff 검사 통과. 보호 자료 320개 해시 일치, 백업 `c1c4fce`. 앱·테스트 코드 변경 없음. 실기기 QA·instrumentation 불필요. GitHub 검증은 이 기록 이후 진행해.
- **다음 정상 제품 PR** — main 저장 로그와 PR 요청·복원 키 전체가 정확히 일치하는지, 라이브러리가 실제 복원됐는지 확인해. Lint 도구 재사용, 외부 다운로드 감소, 단계별·전체 시간 변화도 비교해. 로그로 확인할 수 없는 항목은 미검증으로 남겨. 확인용 PR이나 성공한 CI 재실행은 하지 않아.

## 173일차 선행 기록 피코 · Android Lint 오류 정상화와 CI 편입

- **상태:** 수동 표준 모드, 브랜치 `fix/day173-lint-quality`(기준 main `0b06a57`). 게이트 A(오류 5건, A안), 게이트 B(실기기 설치 생략), CI 편입 설계, 게이트 C(Git 1단계)까지 승인받았다. PR 번호·SHA·실제 CI 결과는 완료보고에 남긴다. 게이트 D 승인 전에는 main 병합과 브랜치 정리를 하지 않는다.
- **앱 동작:** 바뀐 것이 없다. Room schema **20**, 편집 초안 **v5**, 저장·공유·내보내기 형식 무변경.
- **폰(SM-S936N)에 있는 앱:** 173일차 책임 분리 빌드 그대로다. 이번 변경은 설치하지 않았다.

## 이번에 한 일

- **Lint 오류 5건 해결(예외 처리·baseline·규칙 비활성화 없음):**
  - `StampFeelHaptics.kt` `NewApi` 3건: 오탐. API 30 확인이 다른 줄에 있어 Lint가 못 알아봤다. 확인을 진동 호출 바로 앞에도 두었다. 디버그 실험실 전용이고 세기·길이·순서 계산은 그대로다.
  - `PostcardBackRenderingTest.kt` `RememberReturnType` 1건: 오탐(실제로는 `true` 반환). 필요 없는 `remember`를 뺐다. 검사 조건·기대값은 그대로다.
  - `AndroidManifest.xml` `PermissionImpliesUnsupportedChromeOsHardware` 1건: 실제 선언 누락. `android.hardware.camera`를 `required="false"`로 선언했다. 권한·보안 설정은 그대로이고, 카메라 없는 기기도 설치 대상이 된다.
- **Lint CI 편입:** 필수 `build-and-test` 안에서 APK 단계 뒤에 `:app:lintDebug`를 실행한다. 오류는 필수 체크를 실패시키고 경고·힌트는 막지 않는다. HTML·XML 보고서는 민감정보 검사를 통과해야만 14일 보관한다. `verified-merge`는 PR에서 Lint 단계가 실제로 성공했을 때만 인정한다. 필수 체크 이름·브랜치 보호·JDK·`docs-only` 조건은 그대로다.

## 검증 결과 (독립 상태 구분)

| Lint | 작업 전(main `0b06a57`) | 작업 후 |
|---|---:|---:|
| 오류 | 5 | **0** |
| 경고 | 123 | 123 |
| 힌트 | 19 | 19 |
| 전체 | 147 | **142** |
| 종료 코드 | 1 | **0** |

- **로컬 자동 검증(실행·통과):** 위 Lint(강제 재실행), 전체 JVM **1,816/1,816**(215 suites, 실패·건너뜀 0), Debug APK 빌드, instrumentation APK 컴파일, `git diff --check`, 민감정보 검사. 미추적 보호 자료 320개 해시 무변경.
- **로컬 판정 시험(실행·통과):** 가짜 GitHub 응답으로 실제 판정 스크립트를 돌려 13/13 확인. Lint 누락·실패·건너뜀·취소는 모두 전체 검증으로 떨어지고, 수정 전 스크립트는 Lint 누락을 통과시켰다. 실제 GitHub CI 결과와는 별개다.
- **실제 GitHub Actions CI:** 이 문서 작성 시점에는 미실행. 결과는 완료보고에 남긴다.
- **실기기:** 사용자가 **이번 작업에 한해** 설치 생략을 승인했다.
- **미검증:** 엽서 뒷면 instrumentation test 실제 실행(컴파일만 함), 카메라 없는 기기의 실제 동작, 디버그 실험실의 실제 햅틱 감각.

## 남은 Lint 지적 142건 = 경고 123 + 힌트 19 (수정 미승인)

- **유지보수성 76:** `UseKtx` 67, `ModifierParameter` 6, `ModifierFactoryExtensionFunction` 2, `ObsoleteSdkInt` 1. `UseKtx` 중 17건은 `PostcardRenderSpec`·`PostcardImageExporter`라 저장 결과 비교 없이 고치지 않는다.
- **성능 26:** `AutoboxingStateCreation` 19(힌트 전부), `IconLocation` 4, `UseOfNonLambdaOffsetOverload` 3. 체감 문제는 확인된 것이 없다. 도장 이미지 폴더를 옮기면 읽는 크기가 달라져 저장 결과가 변할 수 있다.
- **호환성 22:** `LocalContextResourcesRead` 7, `ConfigurationScreenWidthHeight` 6, 실험실 화면 방향 6(`LockedOrientationActivity`·`DiscouragedApi` 각 3), `DefaultLocale`·`InlinedApi`·`OldTargetApi` 각 1.
- **버전 알림 12:** `NewerVersionAvailable` 7, `GradleDependency` 4, `AndroidGradlePluginVersion` 1.
- **미사용 자원 3:** 전부 로컬 미추적 보호 이미지라 삭제 대상이 아니다. 저장소에 없으므로 CI에서는 나오지 않는다.
- **오탐 3:** `TextConcatSpace` 2, `WrongCommentType` 1.
- **후속 후보(미승인):** ① `CameraScreen.kt` 배율 숫자의 언어별 표기, ② `StampFeelHaptics.kt`의 API 31 진동을 API 30에서도 조회, ③ 출시 전 `targetSdk` 34 상향 검토.

## 남은 위험

- Lint 도구나 규칙이 바뀌면 코드가 그대로여도 새 오류로 CI가 막힐 수 있다. 숨기지 말고 원인을 조사한다.
- 로컬 Lint XML에는 개인 PC 경로가 들어간다. 로컬 보고서를 공개 장소에 올리지 않는다.
- 아래 "기존 보류 작업"과 "잠재 결함 후보"는 이번에 건드리지 않았고 그대로 남아 있다.

# 앞선 작업 — 2026-12-26 173일차 제코 · DetailScreen·DetailViewModel 추가 책임 분리 및 테스트 보호 체계 개선 (PR #85 병합 완료, main `0b06a57`)

- **상태:** 병합까지 완료했다. 아래는 당시 마감 기록이다. 수동 표준 모드, 브랜치 `refactor/day173-detail-responsibilities`(기준 main `ea00173`). 게이트 A(옵션 A 통합 승인), STOP 4~5 구현·자동 검증·자체 diff 검토, 게이트 B(실기기 설치·ADB 선행 검증), 사용자 감각 QA 9/9 통과, 게이트 C(Git 1단계 승인)까지 마쳤고, 문서 갱신·명시적 commit·push·PR 생성·필수 CI 확인을 진행한다. 최종 PR 번호·SHA·CI 결과는 완료보고에 남기며, 게이트 D 승인 전 main 병합과 브랜치 정리는 실행하지 않는다.
- **제품 코드 변경 요약 (기능·디자인·조작감·저장 형식 무변경):**
  - **`DetailScreen` 추가 분리 (S1~S5, 신규 6파일):** `DetailScreen.kt` 5,289 → **1,994줄**(코드 4,540 → 1,714줄). `DetailScreen(...)` JVM 메서드 크기(최신 빌드 실측) **44,116 B(한도 65,535 B의 67.3%) → 26,119 B(39.9%, 여유 39,416 B)**. 편집 화면 관련 23파일 총합은 7,795 → 8,098줄(+303줄, 파일 경계·인자 시그니처 비용).
    - `CanvasGeometry.kt`(393줄): 캔버스 좌표계 변환·배치 경계·히트 계산 순수 함수
    - `FrontOverlayExportMapper.kt`(563줄): 앞면 장식 내보내기/공유 오버레이 매핑
    - `PostcardFlipCanvasFrame.kt`(401줄): 앞뒤 뒤집기·모서리 접힘 프레임과 `PostcardPreviewContent`
    - `DoodleCanvasLayer.kt`(379줄): 고빈도 진행 중 낙서 상태 4종 격리 및 낙서·지우개 캔버스 층
    - `PostcardPhotoGesture.kt`(175줄): 사진 이동·확대 제스처(`CoroutineStart.UNDISPATCHED` 및 가드 유지)
    - `PlacedDecorationLayers.kt`(1,687줄, 최대 메서드 `PlacedPhotoStickersLayer` 4,580 B / 7.0%): 붙인 장식 5종(사진·글자·라벨 스티커, 마스킹테이프, 도장) 레이어(`UNDISPATCHED`, `decorationLiftTransform < graphicsLayer`, z-order·핸들 유지)
  - **`DetailViewModel` 추가 분리 (V1~V3, 신규 3파일):** `DetailViewModel.kt` 3,763 → **3,548줄**(코드 2,860 → 2,656줄, 미사용 상수 `TEXT_STICKER_HISTORY_LIMIT`·`LABEL_STICKER_HISTORY_LIMIT` 2개 정리). 관련 7파일 총합은 4,571 → 4,787줄(+216줄). 모든 `StateFlow`, `styleWriteMutex`, 코루틴 스코프·`Job`, 초안/확정 저장 순서, 파일 삭제 판단과 기존 `public` 인터페이스는 `DetailViewModel` 단일 소유권을 그대로 유지했다.
    - `HandDrawnPatternStore.kt`(124줄): 손그림 무늬 보관함·엽서 사본 무상태 파일 IO
    - `StickerStashOperations.kt`(155줄): 사진·글자·라벨 스티커 통 무상태 파일 IO·자산 준비
    - `PhotoStickerAssetOperations.kt`(152줄): 사진 스티커 원본 가져오기·사본·배경 제거 파일 보조 IO
- **테스트 보호 체계 개선:**
  - 업무지시서 기준 구 4파일/25건 복제 테스트는 이미 PR #83(`f09ff15`)에서 교체 완료됨을 확인했고, 잔존 복제·데모 테스트 4파일을 추가 조사했다.
  - **신규 실제 제품 코드 회귀 테스트 5파일, 27건(`src/testDebug`)**을 리팩터링 전 원본(`ea00173`)에서 먼저 통과시킨 뒤 분리를 진행했다: `DecorationUndoRedoViewModelTest`(7), `ConfirmedStickerAssetViewModelTest`(6), `DetailViewModelDeletionRaceTest`(4), `DetailViewModelAssetOperationsTest`(6), `DetailScreenCanvasGestureRegressionTest`(4).
  - 대체 보호 유효성 확인 후 잔존 복제·데모 테스트 4파일에서 **24건**을 정리했다: `DecorationKindHistoryBehaviorTest`(15→3), `ConfirmedStickerAssetProtectionTest`(11→5), `DraftDeletionGateTest`(28→24), `ConfirmedEditTransactionTest`(16→14).
  - 구조 테스트 5파일(`StructureTestSource`, `PostcardFlipFoldTest`, `LabelStickerLayerOrderStructureTest`, `HandDrawnPatternPreviewWiringStructureTest`, `StickerStashWiringStructureTest`)의 탐색 경계를 새 분리 파일까지 확장해 보호 의도를 유지했다. 상세 내역은 [테스트 보호지도](TEST-COVERAGE-MAP.md) 맨 위 절에 기록한다.
- **데이터 및 보호 자료:** Room schema **20**, 편집 초안 **v5**, 확정 파일·공유·내보내기 형식 무변경. 미추적 보호 자료 **320개** 무변경, 백업 브랜치 `backup/current-working-app-2026-07-02`(`c1c4fce`) 보존.
- **폰(SM-S936N)에 있는 앱:** 이번 173일차 리팩터링 빌드 `app-debug.apk`(58,751,553 B, SHA-256 `ECA19AD3...221EF5253`, Room 20)를 승인된 `adb install -r`로 덮어 설치 완료. 설치 전후 서명(`[afe08f30]`), 최초 설치 시각(`2026-10-05 14:19:35`), `postcard_database`(WAL 포함) 해시 및 기존 사용자 엽서·자산 파일 100% 보존 확인.

## 검증 결과 (독립 상태 구분)

- **로컬 자동 검증 (실행·통과):**
  - 전체 JVM 단위 테스트(`:app:testDebugUnitTest --offline`): **1,816/1,816 통과, 215 suites**, 실패·오류·건너뜀 0(`src/test` 1,549건/177파일+도우미 1, `src/testDebug` 267건/37파일+도우미 2).
  - `:app:lintDebug --offline`: 기존 오류 5건(`StampFeelHaptics` 3, `PostcardBackRenderingTest` 1, `AndroidManifest` 1) 유지(전체 지적 160→148건). 새 분리 파일에서 확인된 경고 1건(`PostcardFlipCanvasFrame.kt`의 `ModifierParameter`)을 `frontBoxModifier` → `modifier: Modifier = Modifier`로 즉시 보정한 뒤 영향받는 4개 테스트 스위트(23/23 통과)와 `:app:assembleDebug --offline`·`:app:assembleDebugAndroidTest --offline`을 재검증했다. **보정 후 전체 `lintDebug` 재실행은 미실시**(최종 보고에 명시).
  - 민감정보 검사 및 자체 diff 검토 통과(`git diff --check` 종료 0, 신규 파일 9개 내 `StateFlow`·`Mutex`·코루틴 스코프 누수 0, `DetailViewModel` 공개 API 변경 0).
- **실기기 instrumentation (미실행 — 컴파일만):** `src/androidTest` 21건/8파일은 `:app:assembleDebugAndroidTest --offline`으로 컴파일만 확인했고, 실사용 기기 보호 규칙에 따라 실행하지 않았다.
- **ADB 실기기 선행 검증 (실행·통과, SM-S936N, 시험용 엽서 `2026-12-25` ID 60 전용):**
  - 갤러리 3열 그리드·바로가기, 앞뒤 뒤집기 전환, 사진 드래그·크기(`100%→95%→Undo 100%`)·블러(`65%→25%→Undo 65%→Redo 25%`), 배경 `무늬 직접 그리기` 다이얼로그, 스티커 통(`사진 3 / 텍스트 1 / 라벨 1`) 로드 및 붙인 사진 스티커 선택·드래그 이동·Undo 원복, 마스킹테이프·도장 탭 로드, 낙서 펜 추가(`4개→5개`)·Undo·Redo·지우개(`5개→4개`), 공유 앞면 PNG 생성(`2.4MB`) 및 공유 시트 표시·닫기, 화면 이탈 저장 대기·재진입·앱 강제 종료 후 재시작 보존(`블러 25%` 유지 확인 후 `65%` 복구), `logcat` 앱 크래시·저장 오류 0건, 기존 사용자 엽서 파일 무변경 확인.
- **사용자 감각 QA (실행·9/9 통과, SM-S936N):** 앞뒤 뒤집기, 사진 조작, 사진 스티커, 텍스트·라벨 스티커, 마스킹테이프, 도장, 낙서·지우개, 확정 저장, 파일 내보내기 **9/9 정상, 특이사항 없음**.
- **GitHub Actions CI:** 커밋·push·PR 생성 직후 필수 `build-and-test` 결과를 확인해 완료보고에 별도 기록한다.

## 173일차 조사에서 확인한 잠재 결함 후보 (이번 범위 외, 미수정)

1. **`PlacedDecorationLayers` 사진 스티커 크기 핸들 `startOffset` 누락:** 회전 핸들과 달리 크기 핸들 `onDragStart`의 `gestureStartTouch`에 `startOffset`을 더하지 않는 기존 비대칭.
2. **`PlacedDecorationLayers` 가드 비대칭:** `controlsEnabled` 및 두 손가락 팬 억제 조건이 장식 5종 중 일부에만 적용된 기존 구조.
3. **`CancellationException` 삼킴 경로 4곳:** `DetailViewModel.extractBackgroundColorsFromPhoto` 및 `PhotoStickerAssetOperations`·`StickerStashOperations` 내 스티커 가져오기 IO `catch (e: Exception)` 3곳(리팩터링 전 기존 동작 보존).
4. **`DetailViewModel.isMaskingTapePhotoStillReferenced` 기준선 누락:** `confirmedMaskingTapesBaseline`이 참조 검사 목록에 포함되지 않은 기존 동작.

## 기존 보류 작업 및 미검증 항목

- **업무지시서 008(사진 조정 저장 데이터 무결성 시나리오 A~E):** 이번 리팩터링 범위 외로 계속 보류 중(별도 승인 시 재개).
- **기존 `knownBehavior` 4건:** 이번 범위 외로 유지. 기존 lint 오류 5건은 맨 위 추가 작업에서 해결했다.
- **미검증:** 실기기 instrumentation(21건/8파일), TalkBack, 큰 글꼴 실기기.

## 직전 작업 — 2026-12-25 172일차 제코 · 사진 조정 저장 경합 재현·수정 및 회귀 방지 (PR #84 병합 완료, main `ea00173`)

- **상태:** 수동 표준 모드, 브랜치 `fix/photo-adjustment-preview-overwrite`(기준 main `20bb714`). 제품 수정, 자동 검증, Debug APK 빌드, ADB 실기기 QA 및 사용자 QA 통과 판정까지 마쳤고 1단계 Git 반영(commit·push·PR·필수 CI 확인)을 진행한다. 최종 PR 번호·SHA·CI·병합 결과는 완료보고에 남긴다.
- **제품 코드:** `DetailViewModel.kt` 1곳 최소 수정(`+9/-19`줄, 순감 10줄). `savePhotoAdjustment`는 저장 시작 시 이미 `_postcard.value`를 최신 값으로 갱신하므로, IO 완료 뒤 과거 `written` 값을 화면에 무조건 되쓰던 처리와 불필요해진 `written` 반환값을 제거했다. `previewPhotoAdjustment`에서 이전 확정 저장을 임의 취소하는 방식은 쓰지 않았다.
- **데이터:** Room 20, 초안 v5, 확정 파일 형식·Undo/Redo·`styleWriteMutex` 직렬화·화면 이탈 대기 그대로 유지.
- **폰(SM-S936N)에 있는 앱:** 이번 007 수정이 들어간 `app-debug.apk`(58,722,563 B, Room 20)를 승인된 `adb install -r`로 덮어 설치했다. 설치 전후 최초 설치 시각(`2026-10-05 14:19:35`), 서명, `files/` 266파일 및 `postcard_database`(WAL/SHM 포함) 해시가 일치했다.

## 이번에 한 일 (업무지시서 006~007)

- **결함 재현(006) 및 수정 전 실패 증거(007):** 실제 `DetailViewModel`·`PostcardRepository`를 실행하는 회귀 테스트 8건(`PhotoAdjustmentViewModelTest` 18→26건)을 추가했다. 수정 전 코드에서 정상 기대값 3건(첫 저장 IO 진행 중 두 번째 미리보기 덮어쓰기, 첫 저장 IO 완료 후 메인 복귀 직전 미리보기 덮어쓰기, 다른 엽서 전환 뒤 첫 저장 완료가 새 엽서 화면을 덮어쓰는 현상)이 모두 예상한 상태 불일치로 실패함을 확인했다.
- **수정 후 통과 및 9종 반복 검증:** `savePhotoAdjustment` 사후 되쓰기 제거 후 위 3건 포함 26건 전체가 통과했고, 캐시 생략 없이(`--rerun --offline`) 10회 연속 반복 실행(시나리오당 사진 조정 9종 × 10회 = 독립 90회)에서 10/10 통과, 실패·오류·건너뜀 0을 확인했다. 초기 1차 반복 중 기존 `settle()`의 5배속 가상 시계 진행으로 인한 1건 실패를 발견해 신규 8건에 가상 시계 비진행 대기(`settleWithoutClockSkew`)를 적용한 뒤 10/10 안정 통과를 확인했다.
- **자동 검증:** 전체 JVM **1813건/210 suites**, 실패·오류·건너뜀 0(기준 1805/210 대비 +8, `@Test` 1813건). `PhotoAdjustmentViewModelTest` 26건, `PendingSaveViewModelTest` 16건, `ConfirmedDecorationPersistenceTest` 11건, `PendingStyleSaveCoverageStructureTest` 2건, `DraftDeletionGateTest` 28건 모두 통과. `:app:assembleDebug --offline` 성공(58,722,563 B, 컴파일·패키징 성공).
- **ADB 실기기 QA(SM-S936N, 시험용 엽서 `2026-12-25`, 사용자 QA 통과 승인):** 우표 크기(`120% → 115%`)·블러(`15% → 45%`)·폴라로이드 크기(`85% → 100%`) 초고속 연속 슬라이더 조작 후 되튐 없음, 사진 이동 제스처 2회, Undo 3회·Redo 2회, 블러(`65%`) 변경 직후 대기 없는 즉시 뒤로가기 후 재진입 시 저장값 유지, 다른 엽서(`2026-12-20`) 읽기 전용 전환 시 값 비간섭, `logcat` 충돌·저장 실패 0건을 확인했다. 기존 `files/` 266파일 중 앱 업데이트 직후 AndroidX가 기록한 `files/profileInstalled`(24 B) 1건만 갱신되었고 사용자 엽서·장식·초안 파일은 무변경이었다.
- **실기기 미검증 및 이번 작업 미실행 항목:** **두 손가락 핀치 확대(ADB 단일 터치 한계), 사용자의 직접적인 손끝 감각**, 실기기 instrumentation(21건/8파일, 이번 작업 미실행), `lintDebug`(이번 작업 미실행).

## 007 안전성 점검에서 확인한 후속 결함 후보 (이번 범위 외, 미수정)

1. **`styleWriteMutex` 진입 전 다른 엽서 전환 시 엽서 ID 미검사:** `savePhotoAdjustment`가 락을 기다리는 사이 다른 엽서로 전환되면 `_postcard.value`에서 새 엽서의 조정값을 읽어 이전 엽서 ID로 저장할 가능성.
2. **저장 실패 복원 경로의 엽서 ID 미검사 및 `preview` 뒤 `previous` 캡처:** 실패 `catch` 블록이 현재 열린 엽서 ID를 확인하지 않으며, 미리보기가 화면을 먼저 바꿔 저장 실패 시 원래 저장값으로 돌아가지 않는 기존 문제(`knownBehavior_failureAfterPreview_leavesScreenOnTheUnsavedValue`).
3. **락 대기 중 미확정 미리보기 값의 DB 기록 및 취소 Job 추적 범위:** `save_writesTheLatestScreenValueAtWriteTime`가 보장하는 현행 최신값 기록 정책과 사용자 확정 의도의 관계, 연속 저장으로 취소된 이전 Job의 종료·추적 범위.

## 다음 작업 (보류 중 — 재개 조건 명시)

- **업무지시서 008 (사진 조정 저장의 데이터 무결성 검증, 시나리오 A~E):** 현재 **일시 보류** 상태다. **재개 조건:** 이번 007의 정식 `main` 병합, 로컬 `main` 동기화, 작업 브랜치 정리가 모두 완료된 뒤 기존 008 조사 범위와 검증 요구사항 그대로 재개한다.

## 같은 날 앞선 작업 — 복제 테스트를 실제 ViewModel 시험으로 교체 (PR #83 병합 완료)

- **상태:** PR #83(브랜치 `test/day172-real-save-tests`, main `20bb714`) 병합 완료. 아래는 당시 마감 기록 원문이다.
- **제품 코드:** 바꾸지 않았다. 앱 빌드 결과에 영향이 없어 실기기 설치와 QA는 필요 없다. 폰에는 main `e2167c1`과 앱 코드가 같은 빌드가 있다.
- **데이터:** Room 20, 초안 v5, 확정 파일 형식 그대로다.

## 이번에 한 일

- 가짜 ViewModel에 규칙을 옮겨 적어 검사하던 시험 25건(4파일)을 확인했고, 조사 중 같은 유형 4건을 더 찾았다. 29건을 지우고 실제 `DetailViewModel`·`DetailScreen`을 돌리는 시험 22건으로 바꿨다. 대응표는 [테스트 보호지도](TEST-COVERAGE-MAP.md) 맨 위에 있다.
- 제품 코드를 10곳 일부러 고장 내서 비교했다. 옛 시험은 하나도 잡지 못했고, 새 시험은 열 곳을 모두 잡았다. 고장 낸 코드는 되돌리고 해시로 확인했다.
- 시험이 가끔 실패하는 틈(뒤쪽 스레드의 도착 순서, Windows에서 읽는 중인 파일 교체)을 찾아 고쳤고, CPU 부하를 건 채 `PendingSaveViewModelTest`를 40회 반복해 실패 0이었다.
- **자동:** 전체 JVM **1805건/210 suites**, 실패·건너뜀 0. Debug·Instrumentation APK 빌드 성공(instrumentation은 컴파일만). Lint 160건, 이번 작업으로 생긴 새 지적 0. 기존 오류 5건은 그대로라 `lintDebug`는 여전히 실패로 끝난다.

## 이번에 새로 확인한 제품 문제 (고치지 않음)

1. **레이아웃 저장이 겹치면 새로 고른 레이아웃이 옛 값으로 밀려난다.** 저장이 끝난 뒤 자기가 쓴 값을 화면에 다시 적기 때문이다(`updateLayoutStyle`). 화면이 저장 중에는 레이아웃 단추를 꺼서 평소에는 만나기 어렵다.
2. **받는 사람 수식언 저장이 연달아 실패하면 저장된 적 없는 값이 화면에 남는다.** 뒷면 편지와 추신은 DB를 다시 읽어 되돌리는데 수식언만 직전 화면 값으로 되돌린다. DB 저장이 실패하는 드문 경우다.

둘 다 `PendingSaveViewModelTest.knownBehavior_…`가 현재 동작을 기록한다. 고치면 기대값을 바꾼다.

## 다음 리팩터링 후보 (모두 미승인)

- **II단계 추천:** 위 두 문제와 앞선 작업에서 찾은 "사진 조정 저장 실패 뒤 화면 값"을 함께 고친다. 셋 다 "실패하거나 늦게 끝난 저장 뒤 화면에 무엇을 보일까"라는 같은 문제이고 시험이 이미 있다.
- **남은 복제 시험:** `DecorationKindHistoryBehaviorTest` 12건(꾸미기 5종 되돌리기 연결)과 `ConfirmedStickerAssetProtectionTest`의 스티커 이력 모형. 같은 방법으로 바꿀 수 있다.

## 같은 날 앞선 작업 — DetailViewModel 책임 분리, 첫 터치·글자 저장 수정, CI JDK 교체 (PR #80·#81·#82 병합 완료)

- **상태:** PR #82(CI의 JDK, main `cb1ae70`)와 PR #80(DetailViewModel 분리, main `6adaf43`)은 병합 완료다. PR #81(첫 터치·글자 저장, main `e2167c1`)도 병합 완료다. 이 아래 "나눈 것"부터 "미검증 및 제한사항"까지는 PR #80의 내용이다.
- **기능·디자인·데이터:** 바꾸지 않았다. Room 20·Migration·편집 초안 v5·확정 파일 형식과 폴더 이름·공개 함수 이름이 그대로다.
- **폰(SM-S936N)에 있는 앱:** PR #80과 #81을 합친 빌드다. 두 PR을 합친 main과 문서·`.github`를 뺀 추적 파일 536개가 모두 같아 다시 설치하지 않는다. 합친 상태의 JVM 시험은 1812건/213 suites다.

### 나눈 것

| 차수 | 새 파일 | 맡은 일 |
|---|---|---|
| 1차 | `PhotoAdjustment.kt` | 사진 조정 9종의 다른 점(엽서 칸·범위·Room 저장·실패 문구)만 담은 표. 저장·미리보기 함수 18개가 경로 하나씩을 함께 쓴다 |
| 2차 | `ConfirmedDecorationFiles.kt` | 장식 6종 확정 파일의 읽기와 저장 준비, 누끼 파일 승격·복원 |
| 3차 | `StickerCutoutMaker.kt` | ML Kit 배경 제거, 결과 PNG 저장, 윤곽 표본점, 누끼 사본 |

- **`DetailViewModel`에 남긴 것:** 화면 상태 전부, `styleWriteMutex`와 저장 순서, 코루틴·취소, "모두 준비 → 한 번에 교체 → 초안 삭제 → 화면 반영" 순서, 실행 취소 기록, 파일을 지워도 되는지의 판단. 새 파일 셋은 화면 상태를 모르고 코루틴을 시작하지 않는다.
- **122일차 규칙 변경(사용자 승인):** 사진 위치·크기·확대·블러의 실행 취소도 `DecorationEditHistory`를 쓴다. 자기 기록 하나이고 장식 기록과 섞이지 않는다. 사진 스티커 기록은 파일 참조 판정 때문에 계속 따로 둔다.
- **크기:** `DetailViewModel.kt` 5,153 → 3,773줄(코드 4,083 → 2,868줄). 줄 수는 목표가 아니었다.
- **합치지 않은 것:** 글귀·뒷면·배경·레이아웃 저장. 저장 성공 뒤 화면을 바꾸거나 편집 번호를 쓰는 등 순서가 서로 달라 합치면 동작이 바뀐다.

### 검증

- **전후 동등성:** 실제 `DetailViewModel`을 돌리는 새 시험을 나누기 전 코드에서 먼저 통과시키고, 나눈 뒤 다시 통과시켰다. 3차 시험은 가짜 분리기를 꽂는 자리 한 곳만 새 위치로 바꿨다.
- **자동:** 전체 JVM **1772건/206 suites**, 실패·건너뜀 0(기준 1,731/203). Debug·Instrumentation APK 빌드 성공(instrumentation은 컴파일만).
- **Lint:** 163 → **162건**, 새 지적 0. 기존 오류 5건은 그대로라 `lintDebug`는 여전히 실패로 끝난다. 171일차의 142건과의 차이는 라이브러리 새 버전 알림이 늘어난 것이다(작업 시작 전 기준에도 있음).
- **화면 렌더:** 작업 시작 때 뜬 그림 381장 중 370장이 바이트까지 같다. 다른 11장(도장·사진 조준)은 같은 코드로 다시 돌려도 똑같이 달라지는 그림이다.
- **실기기(SM-S936N, adb로 직접 조작, 시험용 새 엽서 1장):** 사진 크기·위치·확대·블러와 실행 취소·다시 실행, 장식 6종 완료 저장과 앱 재시작 뒤 재진입, 초안 복구, 실제 ML Kit 배경 제거(붙이기 전·붙인 뒤·처리 중 취소·처리 중 화면 이탈), 누끼 복제·통 보관·재사용이 화면과 저장 파일에서 맞았다. 앱 충돌 0.
- **기존 데이터:** 엽서 19장·책갈피 2행이 행 단위로 동일하고 사라진 파일 0. 기존 엽서의 사진·장식·초안 파일도 동일하다. 폰에는 시험용 엽서 1장(2026-12-25, 책 표지)과 스티커 통의 시험 조각 1개(주황 캐릭터)가 남아 있다. 지울지는 사용자가 정한다.

### 이번에 확인한 기존 결함 후보 (고치지 않음)

1. **저장된 누끼의 윤곽이 늘 비어 있다.** 크기만 먼저 읽는 `decodeStream`은 정상일 때도 null인데 실패로 여긴다(2026-09-28부터). 다시 연 누끼 스티커는 보이는 부분이 아니라 느슨한 경계로 움직인다. `StickerCutoutViewModelTest.knownBehavior_…`가 현재 동작을 기록한다.
2. **사진 조정 저장이 실패하면 끌던 값이 화면에 남는다.** 미리보기가 먼저 값을 바꿔서 "저장 직전 값"이 이미 새 값이다. `PhotoAdjustmentViewModelTest.knownBehavior_…`가 기록한다.
3. **글자 스티커에 탭 문자를 붙여 넣을 수 있다.** 저장 형식이 탭으로 칸을 나눠서 다시 열 때 그 글자가 깨질 수 있다. 라벨은 입력에서 막는다. 코드와 시험 입력으로만 확인했다.
4. **화면이 바뀐 직후 엽서의 첫 터치 한 번이 무시된다.** 레이아웃을 바꾸거나 스티커 조준을 시작한 뒤 첫 끌기·누르기가 빠지고 두 번째부터 된다(실기기에서 adb 입력으로 반복 재현, 5초 기다려도 같음). 해당 제스처 코드는 이번 diff에 없다. `pointerInput` 안의 `coroutineScope { launch { … } }`가 첫 누름보다 늦게 시작하는 것으로 추정하며 확정하지 않았다.
5. **배경 제거 중 화면을 나가면 임시 파일이 남는다.** 결과 PNG 1개가 `cache/photo_stickers/`에 남는다. 저장 구조가 나누기 전과 같고 엽서 데이터에는 영향이 없다.

### 추가 재현이 필요한 사항 (기존 결함인지 신규 회귀인지 미확정)

- **조준 중 화면 회전:** 붙이기 전 사진의 자리를 잡는 중에 폰이 가로로 돌아가자 그 사진이 사라졌다. 실기기에서 한 번 봤고, 나누기 전 버전과 비교하지 못했다. `DetailScreen.kt`와 조준 코드는 이번 diff에 없다.

### 미검증 및 제한사항

- 사용자가 손으로 만지는 조작감.
- 실기기 instrumentation(컴파일만 했다).
- 배경 제거 모델이 없을 때, 사진을 읽지 못하거나 저장이 실패할 때의 실기기 처리.
- 커밋을 차수별로 따로 되돌릴 수 없다. 3차만 단독으로 되돌릴 수 있고, 1·2차는 `DetailViewModel.kt`가 충돌하므로 3 → 2 → 1 순서로 되돌린다.

## 직전 작업 — DetailScreen 2차 책임 분리 (PR #79, 171일차)

- **상태:** 실기기 QA 통과, PR #79 병합 완료(main `59fd334`).
- **기능·디자인·데이터:** 바꾸지 않았다. Room 20·Migration·편집 초안 v5·저장·공유·내보내기 형식 그대로다.

### 2차에서 나눈 것

| 새 파일 | 맡은 일 | 가장 큰 메서드 |
|---|---|---:|
| `PhotoTabContent.kt` | 사진 탭: 레이아웃·크기·블러 | 1,177B |
| `BackgroundTabContent.kt` | 배경 탭: 색·무늬·세기 | 3,641B |
| `StickerTabTools.kt` | 스티커 탭의 사진·텍스트·라벨 도구 | 4,408B |
| `TapeTabContent.kt` | 테이프 탭 | 3,089B |
| `SealTabContent.kt` | 도장 탭 | 3,022B |
| `DoodleTabContent.kt` | 낙서 탭 | 1,574B |
| `EditorBottomDock.kt` | 하단 작업대와 알림 두 자리 | 2,019B |
| `EditorResultEffects.kt` | 삭제·발송·저장·공유 결과를 한 번만 처리 | 1,810B |
| `PlaceAimPreviews.kt` | 붙이기 전 조준 미리보기 5종 | 1,020B |
| `PlaceHandOverlays.kt` | 붙이는 손 연출 5종 | 1,329B |

- **`DetailScreen` 메서드:** 54,144 → **45,976B**(한도 65,535B의 82.6 → 70.2%), 여유 19,559B. 파일 6,335 → 5,288줄.
- **탭 내용 함수(별도 함수, 위 수치와 무관):** 17,691 → **6,474B**(27.0 → 9.9%).
- **`DetailScreen`에 남긴 것:** 조준·붙이기 세션, 선택·크기 상태, 화면이 다시 만들어져도 유지할 값, 진동 → 실행 취소 기록 → 엽서에 추가하는 순서. 탭만 쓰던 실행 취소 가능 여부 같은 구독은 탭으로 옮겼다. 살아 있는 엽서 크기는 함수로 넘겨 옛 값을 붙잡지 않는다.
- **뺀 것:** 놓인 장식의 손조작·캔버스·제스처(좌표와 저장이 얽혀 재설계가 필요), 조준 시작·취소 조립, 봉인 엽서 화면(이득 약 450B뿐), 배경 제거 결과 처리, 앞뒤 넘김.
- **감수한 것:** `PhotoStickerTools`는 인자가 17개다. 상태 묶음 객체를 새로 만들면 책임이 더 흐려져 그대로 두었다.

### 2차 검증

- **자동:** 전체 JVM **1,731건/203 suites**, 실패·건너뜀 0(새 화면 시험 +8). Debug·Instrumentation APK 빌드 성공(instrumentation은 컴파일만). 전체 실행 뒤 두 파일의 들여쓰기만 고쳤고, 화면 시험·구조 시험·APK·Lint를 다시 확인했다.
- **화면 전후 비교:** 실제 `DetailScreen` 장면 기록 99개를 분리 전 코드에서 두 번 뜨고, 분리 뒤 같은 조건으로 다시 떴다. 98개가 바이트까지 같다. 다른 1장(도장 조준)은 분리 전 코드끼리도 다르다.
- **비교할 때 주의:** 다른 시험과 함께 전체로 돌리면 "스티커 통에 담았어." 안내나 "임시 저장" 문구가 남은 순간이 찍혀 8개가 더 달라진다. 이 문구들은 실제 시계로 사라지므로, 전후 비교는 같은 실행 조건에서 해야 한다.
- **기존 렌더 326장:** 316장 동일. 9장은 매번 달라지는 도장 그림이고, `panel-font-1.3.png` 1장은 예전 기준 그림이 종이 결을 다 불러오기 전에 찍힌 것이다(그 부품은 이번 diff에 없다).
- **Lint:** 142건 그대로, 새 항목 0. 기존 오류 5건도 그대로라 `lintDebug`는 여전히 실패로 끝난다.
- **줄 단위 대조:** 효과·뒤로가기·구독·진동·실행 취소 기록·ViewModel 호출 수가 전후 같다. 저장·복원·Room·초안·ViewModel·캔버스 파일은 diff에 없다. 기존 미추적 320개 무변경.
- **구조 시험:** `DetailScreen.kt` 하나만 읽던 시험들이 나뉜 파일까지 함께 읽게 했다(`readEditorScreenSource`). "없어야 한다"는 검사가 코드가 옮겨졌다는 이유로 저절로 통과하지 않는다. 앞으로 편집 화면을 더 나누면 그 목록에 파일을 더해야 한다.
- **미검증:** instrumentation, TalkBack, 큰 글꼴 실기기.

## 그 전 작업 — DetailScreen 1차 책임 분리 (PR #78, main `55a25d9` 병합 완료)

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

### 1차 검증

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

## 172일차 추가 — 독립 결함 수정·실제 ViewModel 시험·미사용 정리 (2026-12-25)

- **상태:** PR #81(브랜치 `fix/day172-independent-maintenance`). PR #80과 합친 빌드로 **실기기 QA를 통과**했고, PR #80이 들어간 main을 반영했다. 최종 SHA와 CI 결과는 완료보고에 남긴다.
- **첫 터치 무시 수정:** 화면·도구가 바뀐 직후 첫 손짓이 버려지던 11곳(엽서 사진, 붙은 사진·글자·라벨 스티커와 도장, 조준층 5종, 연못 엽서, 놀이 무대 카드)에서 감지기 34개를 `CoroutineStart.UNDISPATCHED`로 띄운다. 감지기의 순서·내용·소비 규칙은 그대로다. `pointerInput` 안에서 `launch`로 감지기를 띄우면 첫 닿음을 놓친다.
- **글자 저장 수정:** 글자·라벨 입력에서 탭은 공백으로 받고, 줄바꿈은 `\r`까지 예전처럼 받지 않는다. 저장 직전에도 탭·`\r`를 공백으로 바꿔 스티커가 통째로 빠지지 않게 한다. 파일 형식·읽기·Room은 그대로이고 이미 깨진 옛 줄은 고치지 않는다.
- **지운 것:** `ic_launcher_foreground.png`, `Float.nearlyEquals`, `BackgroundEditHistory.redoSize`(참조 0).
- **자동:** 전체 JVM **1771건/210 suites**, 실패·건너뜀 0(기준 1,731/203). Debug·Instrumentation APK 빌드 성공(instrumentation은 컴파일만). Lint 163 → 161건, 새 지적 0.
- **결합 확인:** 저장소 밖 사본에서 PR #80과 합쳐 충돌 0, 전체 JVM 1812건/213 suites 통과, APK 빌드 성공.
- **실기기(SM-S936N, 합친 빌드, 사용자 확인):** 첫 터치, 끌기·확대·쓸어 붙이기·도장·테이프의 손맛과 진동, 연못·쉼터, 글자·라벨 저장 뒤 다시 열기 모두 통과. 설치 전후 엽서 20장·책갈피 2행·파일 297개가 같았다.
- **미검증:** 탭·`\r`가 섞인 글자의 실기기 입력(자동 시험만 했다). 첫 끌기가 이제 먹히므로 아래 "엽서를 끌면 사진이 밀릴 수 있음" 후보는 첫 손짓에도 해당한다.
- **설치 주의:** PR #80이나 #81 한쪽만 들어간 APK를 폰에 덮어 설치하면 다른 쪽 변경이 빠진다.

## 계속 지킬 안전 사항

- 실기기는 **schema 21**이고 21→20(및 그 이하) migration이 없다. **schema 20 이하 APK(과거 main·브랜치·CI)는 설치 금지.**
- 손그림 무늬·앞면 보더가 들어오기 전 APK도 설치 금지. 배경의 `HAND:` 참조나 보더 컬럼 호환에 영향이 있다. 연필·색연필을 모르는 옛 앱도 낙서 도구를 펜으로 바꿔 저장한다.
- 앱이 안 열려도 제거·데이터 삭제·재설치로 우회하지 않는다. 설치는 매번 사용자 승인을 받는다.
- 백업 복원(Auto Backup, PC 복사본, 외장하드 럭시 사본)은 실기기 복원 시험이 검증된 적이 없다.

## 이어받을 미해결·후보 (모두 미승인)

- **아키텍처 안정화 과제 (ARCH-01~08, 179일차 범위 변경 지시서 등록):**
  - 내부 구조 안정화를 선행 과제로 등록(별도 승인 후 순차 착수). 기존 구조·안정화 후보(캔버스·제스처 약 20KB 책임 분리, `MaskingTapePickerPanel` 10,673B 등 대형 함수 정리, 고아 파일 진단 범위 확장 및 누적 고아 정리, 저장·좌표계 정합성)를 통합 관리.
- **검증·성능·안정성 후속 (179일차 미검증 이관 및 기존 통합):**
  - JVM 간헐적 실패 및 저장 대기 타임아웃 후속 조사(`DetailScreenExitSaveTest.backButton_closesOnlyAfterThePendingSave` / `PENDING_STYLE_SAVE_TIMEOUT_MS` 2초 벽시계 vs Robolectric Skia 렌더 경합).
  - 들꽃 모서리 L4·색연필 네 변 L4 단독 A/B 프레임 시간 분리 실측.
  - 장시간 사용에 따른 메모리 누수 검증.
  - QA 종료 후 추가 DB 스냅샷 검증(필요 시 다음 실기기 세션에서 확인).
  - 늘 비어 있는 검증(통합): TalkBack, 큰 글꼴 실기기, 다른 기기, Instrumentation 21건 실행(격리 환경 도입 전 `BLOCKED`), 실기기 백업 복원 시험.
- **디자인·인터랙션 연구 보류 (179일차 제2부 보류·백로그 이관 및 기존 디자인 후보 통합):**
  - 기존 UI 디자인 재해석 연구 (테이프 유산지 질감, 보관 상자 법랑 질감, 봉인된 엽서 화면 알약 상자·이모지, 갤러리 메뉴 아이콘 의미 후보 통합).
  - NEON LAB 인터랙션 연구.
  - 메인 갤러리 디자인 연구.
- **확인된 기존 문제 후보:** 기본 모양 사진 스티커를 돌렸을 때 화면과 저장 이미지의 칸 회전이 다름. 배경·글귀·스티커·도장 탭에서 엽서를 끌면 사진이 밀릴 수 있음(실기기 미재현). 우표·테이프 필름·편지지가 크기 값을 같이 써 편지지에서 표시와 실제가 다를 수 있음. 편집 좌표가 미리보기 폭에 의존함. (참고: 사진 색 추출의 `CancellationException` 처리는 173일차 PR #88에서 해결 완료.)
- **기능 후보:** 편집 화면 스티커 통에서 사진 조각 빼기(파일 삭제가 걸려 안전 조사 먼저), 알림 방식 통일, 제코 ADB 권한 백로그.
- **미확인:** `docs/ai/privacy-rewrite/PRIVACY-REWRITE-FINAL-PLAN.md`(로컬 미추적)가 145일차 보호 기준 해시와 다르다. 수정일은 2026-12-19이고 이유는 확인하지 못했다. 새 기준으로 등록하지 않는다. 시험 엽서 61은 사용자 지시로 보존 중이다.

## 172일차 추가 — CI의 JDK 공급처를 Azul Zulu로 변경 (2026-12-25)

- **상태:** PR #82, main `cb1ae70` 병합 완료. Azul JDK로 전체 시험과 APK 빌드가 통과했다.
- **이유:** Adoptium이 보안 사고 조사로 `api.adoptium.net`을 내려 `Set up JDK 17` 단계가 HTTP 403으로 실패했다. PR #80·#81의 필수 체크가 코드와 무관하게 막혔다.
- **바꾼 것:** `android-ci.yml`의 `distribution: temurin` → `zulu` 한 줄. Java 17·x64·`check-latest`, Gradle 9.9.1과 basic 캐시, 검증 단계와 필수 체크 이름은 그대로다. 앱·테스트·의존성은 바꾸지 않았다.
- **버전:** 마지막으로 성공한 CI의 Temurin과 같은 `17.0.21.1+2`다(Zulu 17.70.201).
- **공급망 확인:** Linux x64 배포 파일을 한 번 받아 Azul API의 SHA-256과 Azul 서명 키(`B1998361219BD9C9`)의 전자서명을 대조했다. CI에서는 `setup-java`가 SHA-256을 자동 대조하고, Zulu 전자서명 검증은 지원하지 않는다.
- **남은 결정:** Temurin으로 되돌릴지는 따로 결정하며 자동으로 원복하지 않는다. Adoptium 서버에 자동 재시도를 하지 않는다.

## 지난 기록

- [138일차~171일차 HANDOFF 원문](archive/HANDOFF-before-day171-cleanup-2026-12-24.md): 이관하며 문서 링크의 경로만 새 위치에 맞게 고쳤고 본문은 그대로다. 안의 승인·대기 문구는 당시 기록이며 현재 승인이 아니다.
- [137일차 이전](archive/HANDOFF-before-day138-2026-11-20.md)과 더 오래된 기록은 `archive/`에 있다.
