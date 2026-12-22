# HANDOFF — 2026-11-16 134일차: 코드 클린·구조 점검 / PR CI·병합 승인 대기

2026-11-16, 담당 Claude Code(피코), 수동 표준 모드. 작업지시서 "코드 클린 및 프로젝트 구조 점검"의 1단계 승인 범위(조사·저위험 리팩터링·검증·commit·push·PR)로 수행했어. main 병합은 사용자 최종 승인 대기야.

## 작성 시점 상태

- 작업 폴더 `%USERPROFILE%/StudioProjects/post-card-memory-next`(별도 worktree, detached HEAD로 인계). 기준 `33d17c8` = origin/main 확인 후 `refactor/day134-code-cleanup` 생성. 이 기록은 commit 전 상태야.
- 원래 프로젝트 폴더(`docs/privacy-rewrite-final-plan` 브랜치, 미커밋 HANDOFF·개인정보 이력 정리 자료)·옛 Codex Clone·미추적 보호 파일은 읽기 외에 손대지 않았어. 개인정보 이력 정리 자료는 이 PR에 넣지 않아.
- 이 worktree도 `core.hooksPath=.githooks`가 공용 설정으로 이어져 훅 실제 실행 확인(`git-hooks-check.sh --fix` → 이미 활성, 설정 변경 없음). 로컬 Author 이메일은 noreply.

## 바꾼 것(A등급 3건, 동작 무변경)

1. **안 쓰는 코드 제거**: `PostcardImageExporter.decodeBitmap`(7월 `688dd5b`에서 사진 디코딩이 `PostcardRenderSpec.decodeSourceBitmap`으로 옮겨진 뒤 호출 0. API 28 미만에서 EXIF 회전을 하지 않는 옛 버전이라 다시 쓰면 회전 버그를 부를 수 있었음), `StickerAssetDiagnostics.DRAFT_FILE_SUFFIX`(119일차부터 미사용, 실제 초안 파일 이름 규칙은 `PostcardDraftStorage.draftFileNameFor` 한 곳).
2. **갤러리 톱니 테두리 계산 단일화**: `ui/components/StampPhoto.kt`의 Compose용 `createPinkingPath`(약 185줄 복사본)를 `PostcardRenderSpec.createPinkingPath(RectF(0,0,w,h), inset).asComposePath()` 위임으로 바꿨어. 저장·공유 이미지와 갤러리 카드·카메라 가이드·흔들기 카드가 같은 톱니 계산을 쓰게 됨(13절 공통 렌더러 원칙). 계산식·연산 순서가 같았어.
3. **EXIF 회전+원본 recycle 규칙 단일화**: `PostcardImageExporter`·`PostcardRenderSpec`에 똑같이 있던 private `rotateBitmapUsingExif`를 `ExifOrientation.kt`의 `rotateDecodedBitmapForExifOrientation` 하나로 모음. 촬영 사진 자르기(원본 recycle 안 함)는 기존 `rotateBitmapForExifOrientation` 그대로.

변경 5파일 production(+이 HANDOFF), 약 +36/−242줄. Room·저장 형식·문구·dependency·Gradle·CI 무변경.

## 검증

- 로컬 자동검증(Zulu 17 + Gradle 9.8.2 CLI): 수정 전 기준 `compileDebugKotlin testDebugUnitTest` 성공, JVM 1289/1289 통과. 수정 후 `compileDebugKotlin testDebugUnitTest assembleDebug assembleDebugAndroidTest` 성공, JVM **1289/1289 통과**(실패·skip 0), 변경 파일에서 새 경고 0.
- 실사용 기기 instrumentation: **불필요**(SAFE 대상 테스트 영역 무변경, connected* 미사용).
- 실기기 감각 QA: **완료**(사용자 요청). 승인된 실사용 기기(SM-S936N, 식별자 비공개)에서 설치 전 갤러리를 PC로만 캡처 → 앱 종료 확인(별도 단계) → 사용자 승인 `adb install -r` 성공(firstInstallTime 보존 = 데이터 유지 덮어쓰기) → 같은 화면 재캡처. 톱니 우표 카드 6장 영역 픽셀 비교 **차이 0픽셀**. 사용자 육안 확인: 갤러리 카드·카메라 톱니 가이드선·흔들기 랜덤 카드 모두 평소와 같음. 기기에 파일 쓰기 없음.
- 자동 테스트는 Android Path를 JVM에서 실행 못 해 톱니 동일성은 위 실기기 비교가 근거야. EXIF 회전 래퍼(API 28 미만 경로)는 기기가 API 28 이상이라 실행 경로를 직접 확인하지 못함 — 코드가 기존 복사본과 글자 그대로 같은 것이 근거.
- TEST-COVERAGE-MAP: **변경 없음**(테스트 추가·삭제·보호 범위 변화 없음).

## 조사 결과 — 보류·유지 후보

- B(후속): `PostcardImageExporter`의 private `drawCenterCroppedBitmap`(스티커용)과 `PostcardRenderSpec.drawCenterCroppedBitmap`(사진용, zoom/offset 포함)이 같은 중앙 자르기를 두 벌 갖고 있음. 정수 반올림이 달라 합치면 내보내기 픽셀이 바뀔 수 있어 픽셀 비교 검증이 필요. / `LocalLifecycleOwner` deprecated 경고 6곳은 `lifecycle-runtime-compose` dependency 추가가 필요해 이번 범위 밖. / `DetailScreen.kt`(7,231줄)·`DetailViewModel.kt`(5,020줄)·`GalleryScreen.kt`(2,637줄) 크기는 크지만 1~10차 감사로 안정화된 저장·초안·Undo 경로라 분리는 별도 계획과 실기기 QA가 필요.
- C(유지): `ConfirmedEditTransaction`·`PostcardDeletionManager`·`DraftDeletionGate`·초안 원자 저장·`OrphanFileDiagnostics`/`StickerAssetDiagnostics`의 보수적 판정 — 보호 목적이 문서화된 복잡성.
- D(제외): 두 화면의 `lumaRow` 4줄 색 필터 중복, 진단 2곳의 `directorySize` 3줄 중복, Migration 파라미터 이름 경고(Room 영역), import 정리.
- 기능 오류 의심 신규 발견 없음. 개인정보 신규 발견 없음.

## 재개·다음 행동

- 이 HANDOFF 포함 6파일만 명시 stage → 훅 통과 → commit·push → PR·필수 CI 확인 → 사용자 2단계 병합 승인.
- 다음 후보: 위 B의 중앙 자르기 단일화(픽셀 비교 테스트 먼저).

---

# HANDOFF — 2026-11-15 133일차 연장: 이메일 메타데이터 차단·Clone 조사 / Git 마감 재개

패코(Codex), 수동 표준 모드. 기존 PR #27은 실제로 병합됐고, 이번 시작 기준 local main·origin/main·GitHub main은 `fd2b4a4d8dca8764c29d6e1c8a9242ba48050659`였어. 아래 이전 HANDOFF의 병합 대기는 당시 기록이야. main CI run `43709744497`에서 JVM·APK·instrumentation APK compile 실제 실행 성공을 확인했어.

## 이번 승인과 작성 시점 상태

- 브랜치 `chore/day133-security-followup`, HEAD는 위 기준 SHA. 이 기록은 commit 전 상태야. 검사 스크립트 2개·[상세 보안 보고서](audits/DAY-133-SECURITY-FOLLOWUP.md)·이 HANDOFF 총 4파일만 Git 마감 대상이야.
- 사용자가 GitHub 이메일 비공개·개인 이메일 push 차단 두 설정을 모두 ON으로 바꿨다고 확인했고, 로컬 이메일 설정·commit·push·PR·CI 진행을 명시 승인했어. main 병합·과거 이력 재작성·force push·Ruleset 변경·옛 Clone 삭제는 승인하지 않았어.
- 기존 GitHub commit의 noreply를 읽어 현재 인증 계정 id·login·GitHub Author 연결과 대조한 뒤 프로젝트 로컬 `user.email`에만 설정했어. 기존 값과 같았어. 실제 Author·Committer 모두 그 주소와 같고 이메일 환경 변수 override는 없어. 전역 설정·계정 설정을 작업자가 변경하지 않았어. 웹 설정 ON은 사용자 확인이고 새 웹 병합을 만들어 시험하지 않았어.

## 완료·검증

- 기존 검사기에 Git Author·Committer 보호를 추가했어. staged는 실제 identity(`--author`·환경 변수 포함), push·PR 범위는 빈 commit·merge·중간 commit도 확인해. 기존 파일 검사는 유지하고 실제 값은 출력하지 않아.
- 가상 데이터·임시 로컬 원격 테스트 **50/50 통과(exit 0)**. 기존 41개+메타데이터 9개. 재개 후 로직이 같아 결과를 재사용했고 설명 주석만 정정했어. 앱 코드·Room·자산·Gradle·CI workflow는 변경하지 않았어.
- 공용 작업 폴더의 Git 훅 실제 실행 확인. 앱 로컬 재빌드·실사용 기기 instrumentation·감각 QA는 앱 무변경이라 불필요야. TEST-COVERAGE-MAP 앱 테스트 수·보호 범위 무변경.
- 기존 미추적 보호 항목·사용자 데이터·원본 Clone·이력 보존. 작업 루틴 원본·캐시 각각 19파일 상대경로·SHA-256 일치, 미수정.

## 조사 결과와 남은 위험

- 옛 Clone A는 독립 문서 commit `4a0f184` 1개가 있어 보존 필요(약 3.53 MiB). B는 고유 변경 미발견으로 조건부 정리 후보(약 1.79 MiB). 둘 다 훅 없음. 사용 의존성 완전 배제·삭제·이동·최신화·push는 하지 않았어. 정확한 위치·역할은 상세 보고서에 있어.
- 로컬 도달 이력 458개 중 Gmail commit 42개, 별도 공개 PR #1 commit 1개까지 **확인된 공개 합집합 최소 43개**. serial이 남은 commit 트리 136개. 개인 경로 추가 이력은 이번 집계 11곳(이전 10곳과 구분). 현재 main 추적 파일은 대상 값 검출 없음.
- 공개 PR #25·#26 patch에 serial이 남아 있어. PR 27개 본문·저장소 댓글에서는 대상 값 재인용 미발견. 일부 파일 patch·PR #1 전용 트리 전체·과거 Actions 산출물·GitHub 내부 캐시·외부 clone은 완전 조사하지 못했어.
- 격리 시뮬레이션: 개인정보를 메모리에서 치환한 뒤 새 TEMP bare에 기록. 458개 부모 연결·84,416개 파일 비교·73,369개 앱 파일 원본 일치·fsck 통과. 별도 익명화 mirror 복원도 refs 일치·fsck 통과. 원격 없음. 민감 원본 백업은 만들지 않았어.
- 최초 commit부터 이메일이 있어 이 범위를 실제 정리하면 SHA 458개·tag가 바뀌고 서명 28개를 유지할 수 없어. 이는 filter-repo 실제 배포 절차 검증이나 PR #1·Clone A 고유 이력까지 포함한 재작성 완료가 아니야.

## 재개·Git 종료 조건

- 4파일만 명시 stage → 훅 통과·staged diff 검토 → commit의 Author·Committer를 값 비출력으로 검증 → 일반 작업 브랜치 push → PR·필수 CI 확인. 최종 PR·head/base·CI는 대화 완료보고에 남겨. 이번 `.github` 변경은 전체 CI 대상이고 main 병합은 사용자 최종 승인 대기야.
- PR CI는 기준 main의 이전 검사기를 쓰므로 새 메타데이터 검사는 로컬 훅·가상 테스트로 먼저 검증해. 병합 뒤 후속 PR의 기준 검사기에서도 적용돼.
- 실제 이력 정리는 정확한 전체 refs·독립 작업 보존·사용자 승인 백업 위치와 보호 방법·별도 복원 시험·원격 갱신과 보호 복원·Clone 재유입 방지 계획을 확정하고 별도 승인받아야 해. 지원 요청 초안만 준비했고 외부 발송하지 않았어. 완전 삭제는 보장할 수 없어.

---

# HANDOFF — 2026-11-15 워크플로우 안전성: 민감정보 자동 차단(commit·push·PR CI) / PR CI·병합 승인 대기

2026-11-15, 담당 Claude Code(피코), 수동 표준 모드. 작업지시서 "공통 워크플로우 안전성 개선 — 개인정보 노출 방지"를 1단계 작업 범위 승인으로 수행. 앱 production 코드·Room 19·자산·Gradle·실기기는 건드리지 않았어.

## 현재 상태

- 시작: `main` = `origin/main` = `889997b`(PR #26 병합), 미추적 보호 파일(`.codex-config.candidate.toml`·`.kotlin/`·PNG 3개·`docs/mockups/` 목업들)만 있었어. 보존·미수정.
- 브랜치 `chore/sensitive-info-guard`(base `889997b`). 이 HANDOFF 작성 시점에는 commit 전. commit·push·PR·CI 결과와 PR 번호는 완료보고에 남겨.
- 저장소 로컬 설정 `core.hooksPath=.githooks`를 이 작업 폴더에 켰어(전역 Git 설정·환경 변수·설치 프로그램 변경 없음). 되돌리려면 `git config --unset core.hooksPath`. main에 병합되기 전에는 main 체크아웃에 `.githooks`가 없어 훅이 조용히 비활성이야.

## 환경별 훅 적용 실측(추가 점검)

| 환경 | 훅 파일 | core.hooksPath | Git이 실제 실행 |
|---|---|---|---|
| 피코·패코 공용 작업 폴더 `%USERPROFILE%/StudioProjects/post-card-memory`(Codex 프로젝트 등록 경로도 같음) | 있음(PR 브랜치) | local `.githooks` | **실행 확인**(`git hook run`, 실제 commit·push 때 검사 출력) |
| 등록된 worktree(이전 Claude 세션 임시 폴더, prunable — 폴더 없음) | — | — | 해당 없음(정리 안 함) |
| Codex 옛 clone 2개(`%USERPROFILE%/.codex/.chatgpt-projects/…/post-card-memory-workflow`, `%USERPROFILE%/Documents/Codex/2026-08-15/…/post-card-memory-source`, 7~8월 기준, push 가능한 origin) | 없음 | 없음 | **미실행** — 사용자 승인 없이 손대지 않음 |
| 그 밖의 clone | 홈 폴더 탐색에서 추가 발견 없음 | — | 접근 못 한 위치는 미확인 |

- 패코의 실제 push 경로: Codex 세션 기록상 PowerShell → `C:\Program Files\Git\cmd\git.exe`. 이 경로에서도 임시 저장소로 훅이 commit·push를 막는 걸 확인했어. PowerShell에는 `bash`가 PATH에 없어서, 점검·직접 검사 명령은 `& "$env:ProgramFiles\Git\bin\bash.exe" …`로 실행해야 해(AGENTS 3절 10번에 명시).
- worktree: `core.hooksPath`는 공용 `.git/config`라 새 worktree가 이어받고, 상대 경로라 각 worktree 체크아웃의 `.githooks`를 써. 그래서 검사 도입 전 commit 기준 worktree는 훅 파일이 없어 비활성 → 점검 스크립트가 원인을 보고해.
- 새 clone은 설정이 없어 훅이 꺼진 채 commit이 통과해(재현). 점검 스크립트 `--fix`가 그 clone 로컬에만 켜.
- 서버 쪽: 저장소의 GitHub secret scanning push protection이 이미 켜져 있어 알려진 토큰 형식은 push 단계에서 서버가 거부해(로컬 훅과 독립). serial·경로·이메일은 대상이 아니라 로컬 훅이 유일한 push 전 장치야.
- 추가 보호: `.github/scripts/git-hooks-check.sh` — origin이 이 프로젝트일 때만, 로컬 설정이 비어 있을 때만 켜고, Git이 훅을 실제로 실행하는지 `git hook run`으로 확인. 이미 활성이면 설정을 다시 쓰지 않음. AGENTS 3절(시작 절차 10번)·11절(비활성 폴더는 commit·push 직전 직접 검사, 활성 폴더는 중복 실행 안 함)에 연결. 패코 플러그인 규칙은 시작·Git 절차를 AGENTS.md에 위임하므로 플러그인 원본·캐시는 수정하지 않았어.

## 사고 원인(132일차 serial 재노출)

- 확인: 기록 금지 규칙은 `42eb6ce`(2026-10-24)에서 AGENTS.md 11절에 들어갔고, 같은 commit에서 그때까지의 노출을 마스킹했어. 132일차 commit `b023ca1`(Claude Code 세션 작성)이 HANDOFF 설치 기록 2줄에 serial을 다시 적었고, PR #25 본문에는 없었어. 당시 commit·push·PR·CI 어디에도 산출물 검사가 없었어(로컬 훅 0개, CI는 빌드만).
- 분류: 규칙 누락 아님 / 규칙 충돌 아님 / **최종 산출물 검사 부재**(stage·diff 검토가 사람·AI의 기억에 의존) / 자동 검사 부재. 작성 당시 AI가 왜 규칙을 적용하지 않았는지는 기록이 없어 **원인 미확인**(추정: 설치 절차 기록 시 adb 출력을 그대로 옮김).
- 노출 범위 재측정(값 출력 없이 개수만): 그 serial의 등장 수가 바뀐 commit 15개(132·133일차 포함; 이전 보고의 "14개"는 133일차 마스킹을 뺀 같은 기준), 값이 들어 있는 commit 트리는 136개, 최초 유입 `244009b`(2026-09-07). 검사기로 과거 이력을 훑으면 사용자 이름이 든 PC 경로 10곳도 과거 commit에 남아 있어. 현재 main 트리에는 serial·로컬 사용자명 0건.

## 피코·패코 규칙 차이

- 둘 다 `AGENTS.md`를 읽어 같은 11절 기록 금지를 적용받아. 패코는 추가로 Codex 플러그인 `post-card-memory-workflow`의 `non-developer-user-protection.md`(더 자세한 개인정보 절)를 읽고, 피코는 그 플러그인을 자동으로 읽지 않아. 보호 수준의 실질 차이는 없었고, 둘 다 자동 검사가 없었다는 점이 공통 원인이야.
- 워크플로우 원본(`%USERPROFILE%/plugins/post-card-memory-workflow`)과 Codex 설치 캐시(`%USERPROFILE%/.codex/plugins/cache/personal/post-card-memory-workflow/0.1.0+codex.20260927080957`)를 실측: 각 19개 파일, 경로·SHA-256 전부 일치. 이번 작업은 공통 규칙을 AGENTS.md에만 두었고 플러그인은 수정하지 않아 재동기화 불필요(수정 전후 동일).
- 양쪽 도구의 hook 설정(`~/.claude/settings.json`, `~/.codex/hooks.json`)은 데스크톱 펫 알림용뿐이고 보안 검사가 아니야. 수정하지 않았어.

## 구현(무엇을 어디서 막나)

- `.github/scripts/sensitive-info-scan.sh`: 새로 추가되는 줄(+)만, commit 단위로 검사. 기기 식별정보(serial·`adb -s`·ANDROID_SERIAL 문맥의 값, adb devices 목록 형식, IMEI), 사용자 이름이 든 경로(Windows·Git Bash·macOS·Linux), 이메일, 토큰 형식·개인키 헤더·비밀 값 대입. 모델명(`SM-S936N`)·마스킹 표기·`%USERPROFILE%`·`~`·noreply 메일·Kotlin `this@라벨`은 허용. 값은 출력하지 않고 "민감정보 감지: 종류 / 파일:줄 (위치)"만 표시. 종료 코드 0 통과·1 감지·2 검사 실패(fail-closed). 실제 식별값은 스크립트에 없음.
- `.githooks/pre-commit`(stage 검사) · `.githooks/pre-push`(원격 어디에도 없는 새 commit 검사 — PR 전에 브랜치 push만으로도 공개되기 때문).
- `android-ci.yml`: `build-and-test` 안에 PR 전용 두 단계(별도 폴더 `.scan-history`에 blob 없는 전체 이력 checkout → PR commit 범위 검사). 기준(main) 쪽 스크립트를 우선 사용. 범위 판정·빌드 단계·concurrency·권한·Ruleset 무변경. main push·수동 실행에는 검사 단계가 돌지 않아(병합은 PR로만 들어오므로).
- 규칙: AGENTS.md 8절 CI 설명 1문장, 11절 자동 검사 운영 1항목(우회·완화 금지, 감지 시 STOP, 재출력 금지). DECISIONS 2026-11-15 항목. CLAUDE.md·플러그인 무변경(공통 규칙이라 AGENTS.md 한 곳).

## 검증

- `.github/scripts/sensitive-info-scan-test.sh`(임시 저장소·로컬 bare 원격·가상 값만, GitHub push 없음, 끝나면 삭제): **41/41 통과**. 추가 12건: 새 clone 누락 재현·원인 보고·`--fix` 후 commit·push 차단(원격에 브랜치 미생성)·이미 활성이면 설정 불변·새 worktree 활성·worktree commit 차단·옛 base worktree 원인 보고·다른 저장소 설정 불변·점검/차단 로그에 가상 값 미노출. 기존 29건: — 가상 serial·adb -s·adb 목록·IMEI 탐지, 모델명·serial 절차 문장·해상도·serialization 허용, 마스킹 허용, 사용자 경로 3형식 탐지, `%USERPROFILE%`·`~`·`<user>`·`/home/runner` 허용, 토큰·비밀 대입·개인키·개인 메일 탐지, CI 토큰 참조·noreply·`@2x`·Kotlin 라벨·코드 대입 허용, 마스킹·삭제 변경 통과, 3파일 동시 stage 중 해당 파일만 탐지, **실제 pre-commit 훅이 commit 차단·pre-push 훅이 push 차단**, 두 훅을 `--no-verify`로 우회해도 CI 범위 검사가 탐지, 뒤 commit에서 고쳐도 중간 commit 노출 탐지, 잘못된 기준은 종료 코드 2. 모든 사례에서 출력에 가상 값 미노출 확인.
- 실제 이력 회귀(값 비출력): `42eb6ce..889997b` 범위에서 **PR #25의 serial 2줄만 정확히 탐지**, 앱 코드 오탐 0(조정 전 Kotlin `this@` 7곳·`token = ++…` 1곳 오탐을 규칙 보정으로 제거). `244009b^..889997b` 전체에서도 코드 오탐 0, 문서 탐지는 모두 실제 노출. blob 없는 GitHub clone에서 CI 방식 재현: PR #25 범위 차단(rc=1), PR #26 범위 통과(rc=0).
- 로컬 Android 빌드·JVM 테스트 **불필요**(앱·Gradle 무변경, CI가 이 PR에서 `.github` 변경으로 전체 빌드). 실사용 기기 instrumentation **불필요**, 실기기 QA **불필요**(앱 동작 무변경). TEST-COVERAGE-MAP **변경 없음**(앱 JVM·instrumentation 테스트 수·범위 무변경, 셸 검사 테스트는 여기 기록).

## 남은 위험·검출 한계

- 로컬 훅은 점검을 건너뛴 새 clone, `--no-verify`, GitHub 웹 편집, Codex 옛 clone 2개에서는 돌지 않아. 이때도 PR CI가 막지만, **브랜치 push 자체는 이미 공개**라 그런 환경의 push는 막지 못해(토큰 형식만 GitHub push protection이 서버에서 막음). 시작 점검은 규칙에 연결된 절차라서 작업자가 빠뜨리면 효과가 없어.
- 형식 기반이라 못 잡는 것: 문맥 단어 없이 홀로 적힌 serial, 이름이 없는 경로 외 개인 식별(실명·전화번호·주소), 새 형식의 토큰, 이미지·바이너리 속 정보, 병합 commit의 충돌 해결 중 추가된 줄. 오탐 가능: serial 문맥 근처의 영문2+숫자 8~20자 값, 16자 이상 영문+숫자 비밀 대입 형태.
- PR이 기준 스크립트를 쓰므로 검사 규칙 변경 PR은 병합 후부터 적용돼.
- 감지된 값이 이미 commit돼 있으면 force push 없이는 지울 수 없어서 STOP·사용자 결정이 필요해.

## 과거 serial 이력(별도 보안 과제, 이번 작업에서 하지 않음)

- 저장소가 PUBLIC이라 과거 commit 136개 트리와 PR #25·#26 diff 화면(삭제된 줄)에서 값과 개인 경로가 계속 보여. 이력 재작성(filter-repo + force push)은 main Ruleset 일시 해제·모든 SHA 변경·열린 PR·태그(`archive/day129-…`)·로컬 clone 재정렬이 필요하고, 이미 복제·캐시된 사본과 GitHub PR diff 캐시는 지워지지 않아(GitHub 지원 요청 필요). 선택지: ① 현 상태 유지(기기 serial은 원격 공격 수단이 아니어서 위험 낮음) ② 저장소 비공개 전환 ③ 이력 재작성+GitHub 지원 요청. 결정은 사용자 몫.

## 다음 행동

- PR CI 확인 → 사용자 2단계 병합 승인 → Merge commit·main CI·브랜치 정리.
- Codex 옛 clone 2개는 쓰지 않거나, 사용자 승인 후 점검 스크립트로 켜거나 정리(결정 대기).
- 병합 후 다른 clone·worktree·패코 작업 폴더에서 `git config core.hooksPath .githooks` 한 번 실행.

---

# HANDOFF — 133일차: 인트로 날짜 필름 구현·자동 검증·설치·실기기 QA 완료 / 병합 승인 대기

2026-11-15, 담당 Claude Code(피코), 수동 표준 모드. 사용자가 확정한 디자인(A 부드러운 이동 0.72s, 날짜는 왼쪽=과거→오른쪽=오늘·빈 미래 칸, 하루에 한 칸 왼쪽 이동, 여러 날 공백은 지나간 날을 모두 통과, 그날 첫 방문은 기존 손 도장, 같은 날 재실행은 이동 없이 약 0.86초)과 구현 승인 범위로 구현했어. 이어 슈슈 요청으로 지난 칸 소인을 실제 방문 기록으로만 정하게 고쳤어. **설치는 별도 승인, commit·push·PR은 실기기 QA 뒤, main 병합은 최종 승인 뒤**에 해.

## 현재 Git과 보호 상태

- 브랜치 `feat/day133-film-intro`, base/HEAD `380a683`(PR #25 병합 = 시작 시 origin/main). 아무것도 commit·stage하지 않았어.
- 작업 파일: 수정 production 5(`MainActivity.kt`, `ui/intro/AppIntroScreen.kt`, `utils/VisitRecord.kt`, `utils/VisitRecordStorage.kt`, `utils/VisitHistoryStorage.kt`), 신규 production 1(`ui/intro/IntroFilmPlan.kt`), 수정 test 1(`AppIntroVisitPostmarkStructureTest.kt`), 신규 test 3(`IntroFilmPlanTest.kt`, `utils/VisitPreviousDayTest.kt`, `utils/VisitHistoryLoadDaysTest.kt`), 문서 2(`HANDOFF.md`, `TEST-COVERAGE-MAP.md`).
- 목업 `docs/mockups/day133-film-intro/`는 디자인 확인용 untracked(commit 대상 아님). 미리보기 서버(포트 8767)는 이 세션에서 실행 중.
- 기존 보호 `.codex-config.candidate.toml`·`.kotlin/`, PNG 3개, 기존 목업들 보존. dependency·Gradle·CI·앱 자산 변경 없음. Android Studio·SDK·JDK·환경 변수 변경 없음.

## serial 마스킹

- 이 문서의 132일차 절에 있던 실사용 기기 serial 2곳을 `[승인된 실사용 기기 식별자 비공개]`와 `<serial>`로 바꿨어. 현재 추적 파일 전체에서 그 값의 노출 0건(값은 출력하지 않고 검색만 했어).
- 과거 commit 이력에는 그 값이 남아 있어. 지우려면 history 재작성이 필요하고 저장소가 PUBLIC이라 별도 승인 사항이야. 하지 않았어. `emulator-5554`는 개인 식별자가 아니라 그대로 뒀어.

## 구현

- 로딩바·퍼센트·작은 봉투를 날짜 종이 필름 + 출석 소인으로 교체. 필름은 `graphicsLayer` translation만 바꿔(레이아웃 재계산 없음), 칸 폭은 화면 40%를 112~170dp로 제한.
- 타임라인(기록 도착 후): 첫 방문 280 대기 + 720 이동 + 140 + 손 720 + 260 + crossfade 180 = **2300ms**, 같은 날 650 + 180 = **830ms**. 여러 칸 이동은 `720 × min(1 + 0.45(N−1), 2.6)`ms(상한 1872ms), 표시 칸은 최대 60칸(안전 상한). 기록은 최대 700ms 기다리고 못 오면 날짜·소인 없는 필름으로 넘어가. 동작 줄이기(animator 배율 0)는 이동 없이 소인 찍힌 상태 800ms. 기기 날짜가 과거로 가면 필름은 멈춘 채 소인 찍힌 상태.
- 보존: 상단 문구·33일차 회전·기념일 문구·방문 횟수·손 도장(`SealStampHandOverlay`)·진동(24ms/175)·소인 모양 상수·`Crossfade` 180ms.
- **지난 칸 소인 근거(읽기 전용):** ① 달력과 같은 `filesDir/visits/history/<epochDay>.visit` 표식을 신규 `VisitHistoryStorage.loadDays`로 필요한 날짜만 존재 확인(파일·폴더를 만들지 않음, 일반 파일만 인정), ② `visit_record.txt`의 직전 방문일(오늘 방문을 기록하기 전 값, `TodayVisit.previousVisitEpochDay` 메모리 전달). 둘 중 하나가 확인된 날만 VISITED, 확인됐지만 없는 날은 NOT_VISITED(빈 종이, 날짜 흐리게), 기록 미도착·읽기 실패(history 경로가 폴더가 아님·보안 예외)·오늘 이후는 UNKNOWN(소인 없음). 첫 실행은 지난 칸 소인이 없어. 목업 데이터는 쓰지 않아.
- 저장 형식(`visit_record.txt` 한 줄, history 표식 파일)·방문 판정 1회·Room schema 19 무변경. 새 기록 생성이나 기존 기록 수정 없음(오늘 방문 기록은 기존 경로 그대로).

## 검증

- 로컬 자동검증 **실행:** 최종 `testDebugUnitTest assembleDebug assembleDebugAndroidTest` 성공(Gradle 9.8.2/Zulu 17). JVM **1289/1289**, XML 137개, 실패·오류·skip 0. source @Test 1289/test 파일 136/helper 1. +35(행동 32, 구조 +3 → 268). `git diff --check` 통과. TEST-COVERAGE-MAP 갱신 완료.
- 요청 케이스 자동 확인: 연속 방문, 중간 건너뛴 날, 5·10·30일 공백(순서·이동 칸 수·시간), 첫 실행, 같은 날 재실행, 기록 지연·실패, 기기 날짜 과거 이동, 첫 방문 2300ms·같은 날 830ms 계산, 무작위 300경우 "실제 기록 없는 지난 칸 소인 0".
- 중간 실패: 30일 이동 시간 1871ms(float 버림, production) → `roundToInt()`로 수정 후 통과. 그 필터 실행이 1시간 27분 걸린 건 환경 지연으로 보이고 원인은 미확인.
- 실사용 기기 instrumentation **미실행**(21건/8파일 무변경). connected*·emulator 실행 없음. GitHub Actions CI **미실행**(push 전).
- 실기기 감각 QA **완료:** 사용자가 안내 항목을 확인하고 "QA 다 해봤는데 전부 정상이야"라고 보고하며 commit 진행을 승인했어. 확인 요청 항목: 실제 앱에서 첫 방문 약 2.33초·같은 날 약 0.86초 체감, 필름 이동·손 도장 접촉·진동, 지난 칸 소인이 달력 방문일과 일치하는지. 30일 공백은 실기기에서 자연 재현이 어려워 자동 검증으로만 확인했어(기기 날짜·데이터 조작은 하지 않아).

## 승인된 설치 결과

- 새 APK `app/build/outputs/apk/debug/app-debug.apk`, **52,763,627 bytes**, SHA-256 `9AF21D9FDA2910B8655BD17DB5E62C945121A0BD8878F64E6A65195DD1B0CD07`.
- package `com.postcardmemory`, versionCode 1/versionName 1.0, Android Debug 서명 SHA-256 `cec335…c875b9`(기존 설치본과 같은 인증서 기록).
- 사용자 "설치 승인, 진행해 줘" 뒤 SM-S936N 한 대만 연결된 것을 확인(serial 비공개). 설치 전 기존 설치본은 132일차 APK `CFA66E21…2565E87E`, 서명 인증서 동일, 앱 미실행을 읽기 전용으로 확인했어(설치와 분리된 명령).
- 설치 직전 로컬 APK 해시를 다시 대조하고 `adb -s <serial> install -r <APK>` **1회 Success**. 설치본 해시 = 새 APK `9AF21D9F…D1B0CD07`, lastUpdateTime 2026-11-15 19:15:49, firstInstallTime 2026-10-05 14:19:35 유지. 설치 뒤 앱 자동 실행 안 함. 사용자 DB/filesDir/엽서에 접근하지 않았고, 설치 성공을 사용자 데이터 무결성 검증으로 확대하지 않아.
- 재개 조건: QA 통과로 승인된 12파일만 명시 stage → commit·push·PR·필수 CI 확인. main 병합은 사용자의 별도 최종 승인 뒤 Merge commit으로만 해. 이 문서는 commit 전 기록이고 PR 번호·SHA·CI 결과는 대화 완료보고에 남겨.

---

# HANDOFF — 132일차: 랜덤 엽서 B안 구현·자동 검증·설치·사용자 QA 완료 / 승인된 Git 마감

2026-11-14, 패코(Codex), 수동 표준 모드. 사용자 132일차 4차 작업지시서 범위로 구현했어. 사용자의 “응! 허용” 설치 승인 후 지정 SM-S936N에 `adb install -r` 1회 성공, 설치본 해시 일치까지 확인했어. 사용자가 직접 앱을 확인하고 **“완전 만족스러워 기능 모두 정상적으로 작동해”**라고 QA 완료를 보고하며 이 상태의 commit·push·병합까지 명시 승인했어. 이 문서는 commit 전 기록이고, 최종 PR·SHA·CI·병합·동기화 결과는 대화 완료보고에 남겨.

## 현재 Git과 보호 상태

- 브랜치 `feat/day132-random-postcard-ui`, base/HEAD `a1e6be01a7521eb6d71952f0bf1e9a6d78abe896`. 시작 시 local main/origin/main 일치, GitHub connector로 실제 remote main도 같은 SHA 확인. 아래 131일차 승인 대기 제목은 당시 기록이고 PR #24는 이미 병합됐어.
- 작업 파일 8개(production 4·test 2·문서 2), 모두 미커밋, staged 없음. 새 Kotlin 2개는 untracked. main 직접 수정 없음.
- 기존 보호 `.claude/`·`.codex-config.candidate.toml`·`.kotlin/`, PNG 3개, 목업 6개와 132일차 목업 폴더 3개 보존. 기존 미추적 PNG는 기존 resource 입력으로 APK에 포함될 수 있으나 stage/삭제하지 않아. 앱 자산·dependency·Gradle·CI 변경 없음.

## 구현

- 신규 `ui/gallery/GalleryRandomRevealMotion.kt`: ID 기반 B안 계산, 실제 배치 registry, 단일 session/clock, generation 방어. 카드의 그리기만 변환하고 900ms 이후 정확한 identity로 복귀. LazyGrid 실제 visible key와 viewport 교차를 함께 확인해 지연 보관/precompose 좌표를 출발점으로 쓰지 않아.
- `GalleryScreen.kt`: 기존 센서 callback·검색 후보·균등 선택 유지. 변환 전 카드의 window 좌표 기록. 화면 안 선택은 실제 위치, 화면 밖/밀도 보기 선택은 아래에서 등장. 진행 중 월별 fling만 멈추고 최대 두 frame의 layout 정착 뒤 출발점 확정(강제 scroll 없음). ON_PAUSE/dispose/선택 엽서 소멸/닫기/상세 진입에서 임시 상태 해제. 결과 중 배경 Scaffold/바로가기 접근성 노출 차단.
- `GalleryRandomPostcardOverlay.kt`: 단일 2200ms 시계, 520ms 분리·1900ms 정착·2200ms 날짜 완료. 부분 노출 viewport clip을 520~700ms에 해제. 손 Canvas·손 배치 상수 제거, `gallery_pick_hand.png` 파일은 보존(현재 production 참조 없음). 기존 상세 사용. 연출 중 카드 탭은 열지 않으며 바깥 탭/Back은 즉시 종료, 정착 후 닫기는 220ms fade. 최종 크기로 이미지를 layout/load하고 scale로 출발 크기를 재현해 thumbnail 확대만으로 생기는 흐림을 피했어.
- `GalleryCardPressFeel.kt`: 평상시 눌림 수치 유지. 랜덤 연출 중만 enabled=false로 겹치는 변환과 pending 상세 진입 job을 취소하고 해제 후 기존 combinedClickable로 복귀.
- 감소 모드: Android animator 배율 0을 시작/resume 때 읽고 grid 변환 없이 결과 시점으로 이동. 실제 설정 변경 QA는 아직 안 했어.
- Room Entity/DAO/Migration/schema 19·Repository·ViewModel·센서 알고리즘·랜덤 알고리즘·정렬/검색·저장·export 무변경. 사용자 데이터 생성·수정·삭제·본문 조회 없음.

## 목업 차이와 남은 시각 확인

- HTML sample index 대신 stable ID 위상, CSS px 강도를 dp로 이식. 결과 .62W/.40H·중심 .46H와 핵심 시간 유지.
- CSS drop-shadow 대신 Compose 톱니 shape의 native elevation 0→10dp. 날짜는 실제 높이+14dp 간격, 큰 글꼴/짧은 화면은 카드 크기 추가 축소. 경계선·톱니 보간, cold image 로딩, 그림자·미세한 부상 차이는 실기기 비교 필요.
- HTML 닫기 복귀 모션 대신 기존 앱 성격의 짧은 fade, 연출 중 취소는 즉시 복구. 가상 상세·손·핀셋·상자·새 버튼은 앱에 넣지 않았어.

## 검증

- 로컬 자동검증 **실행:** 최종 `testDebugUnitTest assembleDebug assembleDebugAndroidTest` 성공. JVM **1254/1254**, XML 134개, 실패·오류·skip 0. source @Test 1254/test 파일 133/helper 1. 신규 17건은 계산·상태·registry 실행 검사, 구조 검사 신규 없음(265 유지). 기존 overlay 7·센서 11·눌림 7 회귀 통과. TEST-COVERAGE-MAP 갱신.
- 중간 실패: offline Foojay cache 미발견(환경), 빌드 도중 source 보완으로 app/test compile 입력 시점 불일치(진행 문제). 수정 종료 후 전체 검증으로 해소. 기존 AGP 옵션/LocalLifecycleOwner deprecation 경고는 버전 변경으로 숨기지 않았어.
- 실사용 기기 instrumentation **미실행**(21건/8파일 무변경, CONDITIONAL/FORBIDDEN은 격리 환경 없어 실행 불가). connected*·emulator 실행 없음. 승인된 APK 업데이트 설치만 1회 실행했어.
- GitHub Actions CI **미실행**(작성 시점 push/PR 전). 실기기 감각 QA **실행·사용자 확인 완료**: 안내한 흔들림·부상·날짜/상세·Back/바깥 닫기·재흔들기·기존 눌림 확인 요청에 사용자가 위와 같이 전체 정상·만족을 보고했어. 개별 화면 밖 선택의 확정 재현, 정량 프레임 성능·최대 카드 수·큰 글꼴·TalkBack·감소 설정은 별도 수행 근거가 없어 미검증으로 유지해.

## 승인된 설치 결과 / 재개 조건

- 새 APK `app/build/outputs/apk/debug/app-debug.apk`, **53,945,277 bytes**.
- APK SHA-256 `CFA66E21C60E660D4897190C9428C0B4793CFA810AACF53EEC83C7482565E87E`.
- package `com.postcardmemory`, versionCode 1/versionName 1.0. APK 검증 성공. Android Debug 서명 SHA-256 `cec335400357d8165cc91246adfaa38a9342db90c7ef3f0369da3b73c7c875b9`.
- 대상 SM-S936N, serial `[승인된 실사용 기기 식별자 비공개]` 한 대. 기존 설치 APK만 TEMP로 읽어 서명을 직접 비교했고 동일해. 기존 APK SHA-256 `E0CC8C51D7B745D167F27CD655F43626097967848F2BCAA3A27F9C66CFE34BEE`, lastUpdateTime 2026-11-13 20:14:59, firstInstallTime 2026-10-05 14:19:35.
- 이전 조회 때 연결이 없었지만 설치 승인 뒤 지정 serial/model 한 대의 정상 연결을 확인했어. 설치 직전 로컬 APK hash·기존 package/APK hash/서명을 다시 대조한 뒤 `adb -s <serial> install -r <APK>` **1회 Success**. 설치 후 기기 APK의 sha256sum이 승인 APK `CFA66E21…2565E87E`와 일치. lastUpdateTime **2026-11-14 19:57:50**, 기존 firstInstallTime **2026-10-05 14:19:35 유지**. 설치 뒤 process 조회에서 앱 PID는 없었고 자동 실행하지 않았어. 사용자 DB/filesDir/엽서에 접근하지 않았으며, 설치 성공·설치일 유지를 사용자 데이터 전체의 별도 무결성 검증으로 확대하지 않아. 백업/복원 검증은 하지 않았어.
- 사용자 QA와 Git·병합 승인을 받았으므로 승인된 8파일만 명시 stage→commit/push→PR/필수 CI를 이어가. 보호 규칙과 PR의 실제 head/base·필수 CI를 확인한 뒤 Merge commit 병합, main CI, 안전한 main 동기화와 조건부 해당 작업 브랜치 정리를 마감해. scope/head/base가 예상과 다르거나 CI가 실패하면 원인을 확인하고 현재 승인 범위 안에서 처리하되 검증을 우회하지 않아. 기존 미추적 파일과 다른 브랜치·과거 worktree는 그대로 보존해.

---

# HANDOFF — 131일차: 텍스트·라벨·테이프 손맛 구현·자동 검증·실기기 QA 완료 / PR·병합 승인 대기

2026-11-13, 담당 Claude Code(피코), 수동 표준 모드. 131일차 1단계 구조 조사는 패코(Codex)가 읽기 전용으로 했고, 피코가 실제 코드로 재확인한 뒤 사용자 작업지시서 범위(낮은 위험 UI 확장)에서 구현했어. 브랜치 `feat/day131-decoration-touch-feel`(base `73a4b41` = PR #23 병합, main CI success). **설치는 별도 승인, main 병합은 별도 최종 승인 전에 하지 않아.**

## 바뀐 것 (편집 화면 그리기만)

- 신규 `ui/detail/DecorationLiftFeel.kt`: 세 도구 공용의 작은 helper(상태·추적기·들림 변환·실루엣 그림자) + 재질별 수치 `TextStickerLiftSpec`·`LabelStickerLiftSpec`·`MaskingTapeLiftSpec`. 130일차 `PhotoStickerLiftFeel.kt`는 손대지 않았어(속도 평활화 함수만 재사용).
- `DetailScreen.kt` 연결(텍스트 스티커·라벨 스티커·붙은 마스킹테이프 각 Box): 들림·기울기는 회전 `graphicsLayer`보다 **바깥(앞)** 의 `drawWithContent` 변환 → 회전된 물체도 화면 기준 위로 들리고 터치 좌표·레이아웃 크기 불변. 그림자는 내용 자체를 기록해 물들인 실루엣(API 31+ 흐림)이라 글자 획·라벨 윤곽·테이프 가장자리와 반투명도를 따르고, 선택 테두리는 그림자에 안 들어가. 추적기는 기존 `pointerInput` 안에서 Initial pass로 지켜보기만(소비 없음), 취소돼도 `finally`에서 내려앉음.
- 수치(완전 들림): 텍스트 1.03배·3dp·±2°·그림자 1→6dp/흐림 6dp/0.20·밀착 −0.12(200ms) / 라벨 1.025배·3dp·±2°·그림자 1→4dp/흐림 3dp/0.28·밀착 −0.2(180ms, 110ms에 눌림) / 테이프 1.015배·1.5dp·±1.2°·그림자 0.5→2.5dp/흐림 2.5dp/0.14·밀착 −0.1(160ms). 애니메이션 감소 설정은 움직임 없이 그림자만.
- 무변경: Room·저장 모델·ViewModel·Undo 기록 시점·exporter·`LabelStickerRenderer`·`TextStickerContent`/`LabelStickerContent`/`MaskingTapeContent` 본체·신규 테이프 부착 연출(`MaskingTapePlaceInteraction.kt`)·테이프 사진 디코딩(`remember(uri)` 그대로라 이동 중 재디코딩 없음).

## 검증 상태

- 로컬 자동검증(Gradle 9.8.2 + Zulu 17): `testDebugUnitTest` **1237/1237, XML 133개, 실패·오류 0**(신규 14 = 계산 8 + 구조 6), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과. TEST-COVERAGE-MAP 갱신 완료(구조 검사 259→265). instrumentation 미실행(21개/8파일 그대로, 이번 변경과 무관).
- 첫 실행 구조 테스트 1건 실패 = 테스트 자체 문제(검사 구간에 주석 단어 포함), 정규식으로 좁혀 해결. production 결함 아님.
- 실기기 설치(SM-S936N·Android 17/API 37, 승인된 실사용 기기 1대): 설치 전 기존 설치본은 130일차 APK(`f64f9fbe…0f9233`, 기기 안 읽기 전용 해시), 새 debug APK `e0cc8c51…cfe34bee`, 서명 Android Debug `cec335…c875b9`(130일차와 같은 인증서), 앱 미실행. 사용자 "설치 승인" 뒤 `adb install -r` 1회 **Success**(설치본 해시 = 새 APK, lastUpdateTime 2026-11-13 20:14:59, firstInstallTime 2026-10-05 유지).
- **사용자 실기기 QA: 완료** — 요청한 항목(테스트용 엽서 사용 요청, 실제 사용 엽서는 미확인): 텍스트·라벨·테이프 잡기/끌기/놓기, 회전 상태 그림자, 두 손가락 조작, 빠른 반복·탭 전환, Undo/Redo, 재진입, 신규 테이프 부착 연출, 사진 스티커·갤러리 회귀를 보고 "전부 괜찮아". 이 확인은 main 병합 승인이 아니야. QA 뒤 데이터 해시는 재지 않았어.

## 남은 위험·재개 조건

- 미검증: 애니메이션 끄기 설정의 실기기 표시, Android 12 미만 기기(흐림 없는 옅은 실루엣), 큰 글꼴.
- 큰 텍스트·긴 라벨을 들고 있는 동안 매 프레임 내용 기록 1회가 추가돼(쉬는 상태는 비용 0). 끊김이 보이면 수치가 아니라 기록 방식 재검토 대상.
- 다음: 이 HANDOFF를 포함한 commit·push·PR·필수 CI 확인 → 사용자 최종 병합 승인 → Merge commit·main CI·동기화·조건부 브랜치 정리. 로컬 APK에는 미추적 PNG 3개(`round_head.png` 등, 이번 작업 무관)가 함께 빌드됐어.
- 아래 "다음 작업 후보 — 131일차" 기록은 130일차 마감 때 남긴 원문으로 보존해(그 기록의 "종이 라벨" 표현과 달리 실제 라벨은 플라스틱 엠보싱이라 외형은 유지했어).

---

# 다음 작업 후보 — 131일차 (기록만, 구현·조사 미승인)

130일차 B는 PR #23으로 main에 병합됐어(결과는 대화 완료보고 기준). 사용자가 사진 스티커 B안 손맛을 다른 꾸미기 도구로 넓히는 것을 **131일차 후보**로 남겼어. 별도 지시 전에는 조사·구현·목업·브랜치 생성을 하지 않아.

- 대상 후보: **텍스트 스티커**(들어 올림·내려놓음), **라벨 스티커**(종이 라벨을 집어 붙이는 반응), **테이프**(집어 옮기고 종이에 밀착되는 반응).
- 기준: 사진 스티커 B안 감각(`PhotoStickerLiftFeel.kt`)을 출발점으로 하되 각 도구의 물성·기존 조작 방식에 맞춰 검토.
- 지킬 것: 위치·크기·회전 계산, 저장, Undo/Redo, 공유·내보내기 결과 불변(그리기 전용·터치 비소비 원칙).
- 조사 질문: 오늘 만든 효과를 재사용할 수 있는지(공통화 리팩터링은 승인 후에만).
- 이 기록은 130일차 마감 뒤 로컬 main에 미커밋으로 남겼고, 131일차 작업 브랜치의 commit에 함께 포함할 예정이야.

---

# HANDOFF — 130일차 B: 종이 손맛(갤러리 엽서 누르기 · 사진 스티커 집기 B안) 구현·자동 검증·실기기 QA 완료 / PR·병합 승인 대기

2026-11-12, 담당 Claude Code(피코), 수동 표준 모드. 사용자가 목업 `docs/mockups/paper-touch-feel-day130.html`(미추적, 이 PR에 넣지 않음)을 폰에서 직접 만져 보고 **두 항목 모두 B안**을 골랐고, 구현 계획 1~7(브랜치·구현·검증·실기기 QA·HANDOFF·commit·push·PR·CI)을 승인했어. 설치는 따로 승인받았어. **main 병합은 별도 최종 승인 전에 하지 않아.**

## 바뀐 것 (UI 그리기만)

- **갤러리** 3열 그리드 엽서(`GalleryCardPressFeel.kt` 신규, `GalleryScreen.kt` 연결): 누르면 0.97배·2dp 눌림 + 누른 쪽으로 최대 2.5° 기울기. 탭하면 1.03배·4dp 들림·그림자 뒤 120ms 후 상세로 이동. 선택 모드에서는 집어 들지 않고 바로 선택 전환. 길게 누르기·연못 모드·Page Curl 그대로. 클릭은 기존과 같은 `combinedClickable`.
- **사진 스티커**(편집 탭, `PhotoStickerLiftFeel.kt` 신규, `DetailScreen.kt` 연결): 잡으면 1.05배·4dp 들림·그림자, 끄는 가로 속도만큼 최대 ±3° 기울기, 놓으면 한 번 눌리며 내려앉음. 누끼 스티커는 실루엣을 흐린 그림자(Android 12 미만은 그림자 생략, 들림만). 들림은 그리기 변환(`graphicsLayer` 아님)이라 제스처 좌표·저장되는 위치·크기·회전·Undo/Redo·공유/내보내기에 영향 없음. 추적기는 터치를 소비하지 않아.
- **애니메이션 감소 설정**: 움직임 없이 상태 표시(그림자·흐림)만 남겨.
- Room·저장 형식·ViewModel·exporter 무변경. 새 이미지 자산 없음.

## 검증 상태

- 로컬 자동검증(Gradle 9.8.2 + Zulu 17): `testDebugUnitTest` **1223/1223, XML 131개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공. 신규 20건(계산 15 + 구조 5). TEST-COVERAGE-MAP 갱신 완료(구조 검사 254→259). instrumentation 미실행(21개/8파일 그대로).
- 실기기 설치(SM-S936N·API 37, 승인된 실사용 기기 1대): 설치 전 기존 설치본은 129일차 APK(`bd1e1e…63d6c5`), 새 debug APK `f64f9fbe…0f9233`, 서명 인증서 같음(Android Debug `cec335…c875b9`). 사용자 "설치 승인" 뒤 `adb install -r` 1회 **Success**(lastUpdateTime 2026-11-12 22:29:46, firstInstallTime 유지).
- **전원 종료 복구**: 설치 Success 직후 노트북 배터리 방전으로 PC가 꺼졌어. 재시작 뒤 읽기 전용으로 확인: 기기 설치본 SHA-256 = 새 APK와 일치, 앱 미실행, `files`·`databases`·`shared_prefs` 136개 해시가 설치 전 기준선과 **차이 0건**, 소스 파일은 모두 마지막 성공 빌드 이전 시각. 재설치·재빌드·재테스트는 하지 않았어.
- **사용자 실기기 QA: 완료** — 갤러리(누르기·탭·길게 누르기·선택 모드·스크롤), 사진 스티커(사진·종이·누끼 잡기/끌기/놓기, 탭, 두 손가락 크기), 스티커 이동 뒤 Undo/Redo를 보고 "전부 괜찮아". 이 확인은 main 병합 승인이 아니야. QA 뒤 데이터 해시는 다시 재지 않았어(사용자가 직접 앱을 써서 방문 기록 등이 바뀔 수 있음).
- **미검증:** 애니메이션 끄기 설정의 실기기 표시(기기 설정 변경 필요), Android 12 미만 기기, 큰 글꼴.

## 남은 위험·재개 조건

- 목업 `paper-touch-feel-day130.html`과 기존 미추적 목업·PNG 3개(`postcard_paper_fiber_tile`·`round_head`·`sheep_ranch_sheep`)·`.codex-config.candidate.toml`은 보호 파일로 그대로 두고 stage하지 않아.
- Git(작성 시점): 브랜치 `feat/day130-paper-touch-feel`(base main `471c6e7`), 이 HANDOFF 포함 commit·push·PR·CI 진행 예정. PR 번호·SHA·CI 결과는 대화 완료보고에 남겨. main 병합과 브랜치 정리는 2단계 승인 후.

---

# HANDOFF — 130일차 A 마감: 출력 스티커 디코딩 최적화 후보 C(적용 보류) · 보관 태그 보존

2026-11-12, 마감 정리 Claude Code(피코), 수동 표준 모드. 129일차 패코(Codex)의 출력 스티커 디코딩 최적화 후보를 130일차 실기기 격리 검증 뒤 **C — 적용 보류**로 판정했어. **main은 기존 디코딩을 그대로 유지하고 후보 production 코드는 병합하지 않아.** 이 절은 그 결론과 보존 위치만 main에 남기는 문서 마감이야. 최적화 코드 추가 수정·재검증은 하지 않았어.

## 보존 위치

- 보관 태그 `archive/day129-export-sticker-decode-hold`(annotated) → commit `6c927e35c1bfa688b373df15ba44e8418c72e40d`. 원격 조회·새 저장소로 태그만 받아 파일 확인까지 했어.
- 태그 안에 있는 것: 후보 production `ExportStickerDecodeSizing.kt`(신규)·`PostcardImageExporter.kt`(수정), JVM 테스트 `ExportStickerDecodeSizingTest` 12건, 129일차 QA(`docs/qa/day129/` 16파일), 130일차 QA(`docs/qa/day130/` 16파일: README·CSV 3종·로그·비교 PNG 7장·격리 검증 앱 소스/빌드 스크립트), 후보 브랜치 기준 HANDOFF와 archive 2개(128·129일차 원문), 후보 기준 TEST-COVERAGE-MAP(JVM 1204건).
- 상세 근거: [130일차 A 결과 README](https://github.com/KimJinha-JJin/post-card-memory/blob/archive/day129-export-sticker-decode-hold/docs/qa/day130/README.md), [129일차 A README](https://github.com/KimJinha-JJin/post-card-memory/blob/archive/day129-export-sticker-decode-hold/docs/qa/day129/README.md). QA 이미지·검증 소스는 태그에만 두고 main에는 넣지 않았어(main에 없는 함수를 호출하는 검증 소스라서).
- **main의 TEST-COVERAGE-MAP은 변경 없음**: main 테스트는 그대로(129일차 B-2 기준 JVM 1203건)이고, 후보의 12건은 태그 쪽 지도에만 있어.

## 판정 근거 (130일차 실기기 격리 검증, SM-S936N·API 37 한 대)

- 사용자 승인받은 별도 package 검증 앱에서 실제 decoder·renderer 전후 사본을 호출해 34조건(합성 21 + 실제 사진 13)·반복 decode 98회(측정 표본 70회)를 비교했어. 사용자 앱은 실행·업데이트하지 않았고 사용자 DB·파일·갤러리 쓰기 경로도 실행하지 않았어.
- **메모리**: 실제 인물 사진 스티커 Bitmap 26.77→6.69MiB(일반 배치 .25), 26.77→1.67MiB(작은 배치 .10). 합성 2992²는 34.15→8.54MiB. 스티커 한 장의 Bitmap 실측이고 사용자 앱 전체 peak/PSS는 아니야.
- **속도**: 인물 decode 중앙값 일반 배치 20.78→28.64ms(**느려짐**), 작은 배치 21.05→11.52ms(빨라짐).
- **품질 저하**: 실제 인물 사진의 머리카락·옷 미세 질감이 후보 쪽에서 더 부드러워졌고, 촘촘한 합성 사선에서 출력 1:1로도 보이는 **모아레·선 표현 차이**를 확인했어('주의' 등급). 34쌍 중 13쌍만 PNG가 완전히 같았어.
- 판단: 메모리 절감은 분명하지만 질감 저하·모아레·일반 배치 속도 저하가 있고, 이 후보가 실제 앱의 OOM/peak 문제를 해결한다는 근거가 없어 적용 보류.

## 미검증과 재검토 조건

- 미검증: 실제 머리카락 누끼·반투명 외곽, 고해상도 풍경·털·반복 무늬, `content://` 입력, API 26~27, 원래 앱 공유·갤러리 내보내기 전체 경로와 실패 보존, 여러 스티커 동시 peak, 사람이 폰 화면 크기로 보는 감각 QA.
- 재검토는 **실제 메모리 문제(내보내기 OOM·peak 과다)가 확인됐을 때** 후보로 꺼내. 순서는 ① 실제 고해상도 누끼·질감 입력 확보 → ② sampling 여유 확대·배율 제한·필터 비교 같은 품질 보완안 검토 → ③ 최신 main에 후보 2파일을 얹은 격리 빌드(package·FileProvider·DB·출력 목적지까지 분리 확인) → ④ 사용자 승인 후 설치·QA. 태그에서 시작하되 main과의 조합·충돌은 미검증이야.
- 설치·공유 cache·갤러리 쓰기·기기 검증 자료 정리는 대상·효과를 보고하고 별도 승인 후에만 해. 기기에는 day129·day130 격리 검증 앱과 그 전용 자료가 남아 있어(삭제 안 함).

## 상태

- 구현: 앱 변경 없음(문서 마감만). 자동 검증: `git diff --check`·링크 확인, 문서 전용이라 JVM/assemble 불필요. 실기기 QA: 불필요(문서 전용). Room·저장 형식·미래 우체통 A안·보호 미추적 파일 무변경.
- Git(작성 시점): 문서 브랜치 `docs/day130-export-decode-hold-closeout`(base main `65839cc`). 후보 브랜치 `perf/day129-export-sticker-decode`는 태그와 같은 `6c927e3`이며, 병합 후 사용자 최종 승인 시에만 정리해. PR·CI·병합 결과는 대화 완료보고에 남겨.

---

# HANDOFF — 129일차 작업 B-2: 미래 우체통 내부 A안(우편 서류함) 구현·자동 검증·실기기 QA 완료 / PR·병합 승인 대기

2026-11-11, 담당 Claude Code(피코), 수동 표준 모드. 사용자가 A/B/C 목업 비교 뒤 **A안을 최종 선택**했고, A안 구현·자동 검증·안전한 실기기 QA를 지시했어. 혼합안(C)·B안 장식은 적용하지 않았어. 사용자 QA 완료 뒤 사용자가 진행을 승인해 작업 브랜치 commit·push·PR까지 진행해. **main 병합은 별도 최종 승인 전 하지 않아.** 아래 "미커밋 변경" 표현은 이 절을 처음 쓴 시점 기준이야.

## 현재 Git·작업 공간

- 같은 시간에 패코(Codex)의 129일차 작업 A가 `perf/day129-export-sticker-decode`(`5821e03`, 로컬 체크포인트, push·PR 없음)로 **원래 작업 폴더**에 체크아웃돼 있어. 그 브랜치·작업트리·미추적 파일은 건드리지 않았어.
- 이 작업은 `main`(`e5d865c` = `origin/main`, 작성 시점 확인)에서 만든 **별도 worktree**(`post-card-memory` 옆 폴더 `post-card-memory-day129b`)의 `feat/day129-future-mailbox-inside-a` 브랜치에 있어. 작성 시점 미커밋 변경: `FutureMailboxScreen.kt`, `GalleryFutureMailDiorama.kt`, 신규 `FutureMailboxPaperScreenTest.kt`, `TEST-COVERAGE-MAP.md`, 이 HANDOFF. worktree의 `local.properties`(SDK 경로, gitignore)는 원래 폴더에서 복사했어.
- 디자인 기준 목업 `docs/mockups/future-mailbox-inside-day129.html`(A/B/C 비교)은 원래 작업 폴더에 **미추적**으로만 있고 이 브랜치에는 없어. 커밋에 넣을지는 사용자 결정 대기야.

## 바뀐 것 (UI만)

- `FutureMailboxScreen.kt`: 제목 이모지 제거("미래 우체통"), 상단바 구조·높이는 기존 그대로. 요약 줄("도착 N통 · 여행 중 N통", 엽서 수 기준). 디오라마와 같은 달력 종이 장(가위 가장자리·옅은 그림자·테이프)을 "도착했어 / 여행 중"마다 한 장씩, 묶음 하나 = 장부 한 줄(점선 구분). 줄 = 봉투 그림(같은 날 묶음은 최대 3장 겹침, 도착은 엽서가 고개를 내밂, 여행 중은 민트 봉인) + 원형 소인(도착 진하게, 여행 중은 흐리게 시작해 진행률만큼 조금 진해짐) + 날짜(디오라마와 같은 "12월 24일" / 다른 해 "2027년 1월 1일") + 오른쪽 열(도착: 잉크 테두리 "열어보기" 48dp 이상, 여행 중: 민트 20sp D-day + N통). 여행 중 줄에는 점선 위 점 하나(기존 진행률 값, 92%에서 멈춤). **% 숫자·"건" 단위·금색 Material 버튼·이모지 없음.** 빈 화면은 종이 위 흐린 봉투·빈 소인 + "아직 떠난 엽서가 없어" + "엽서 편집 ⋮ › 미래 우체통에서 보낼 수 있어"(버튼 없음).
- 좁은 화면·큰 글꼴: 날짜 칸 118sp + 오른쪽 열 84sp가 안 들어가면 오른쪽 열을 아랫줄 오른쪽으로 내려(목업 A안 기준). 한국어 줄바꿈은 `LineBreak.Heading`(어절 단위).
- 종이 그림은 원본(1122×1402) 대신 `inSampleSize = 2`(약 1.6MB, 원본 decode 약 6.3MB)로 이 화면이 구성된 동안만 들고 있어. 새 이미지 자산 없음.
- `GalleryFutureMailDiorama.kt`: `calendarPaperSheet`에 seed 인자(기본값 = 기존 디오라마 seed)를 더해 internal로, `PeekingPostcard`를 internal로 연 것뿐이야. 디오라마 그림 결과는 같아야 해(기본값 동일).
- 유지: ViewModel·`buildFutureMailGroups`·D-day·진행률 계산·`openArrivedGroup`(묶음 단위·연타 가드)·토스트·뒤로가기·내용 비노출. Room 19, 발송·도착·개봉 로직, 저장 구조 변경 없음.

## 검증 상태

- 로컬 자동검증(worktree, Gradle 9.8.2 + Zulu 17): 관련 테스트(futuremail·디오라마) 63건 통과 → 전체 `testDebugUnitTest` **1203/1203, XML 128개, 실패·오류·skip 0**, `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과. 첫 실행에서 새 구조 검사 1건이 실패했는데 원인은 테스트 자체(`IconButton(`이 `Button(` 문자열을 포함)였고 정규식으로 고쳤어 — production 결함 아님.
- TEST-COVERAGE-MAP: 갱신 완료(신규 11건, 구조 검사 247→254).
- 6가지 UI 상태(여행 중만/도착만/섞임/없음/같은 날 여러 통/묶음 많음)와 320·360·384·412dp·130~150% 글꼴은 **목업(HTML)에서만 확인**했어. 이 프로젝트엔 JVM Compose 렌더링 테스트가 없어서 실제 Compose 결과는 자동 확인하지 못했어.
- GitHub Actions CI: 미실행(push 안 함).
- **실기기 설치·자동 탐색 QA: 실행(23:30~23:34 KST).** 사용자가 먼저 앱을 열어 오늘 방문 기록이 생긴 것(마지막 방문일 11-11)을 확인한 뒤, 사용자의 설치·QA 승인으로 진행했어.
  - 설치 전: 기존 설치본 SHA-256이 128일차 QA APK(`de6a40…6edc5f`)와 같고, 새 debug APK(`bd1e1e…63d6c5`)와 서명 인증서(Android Debug, `cec335…c875b9`)가 일치. `adb install -r` 1회 성공(lastUpdateTime 23:30:13, firstInstallTime 유지).
  - 데이터: 설치 전/직후 `files`·`databases`·`shared_prefs` 136개 해시 **차이 0건**. QA 종료 후에는 앱 실행 산물인 `files/profileInstalled`와 시스템 관리 `shared_prefs/android.app.ActivityThread.IDS.xml` 2개만 바뀌고 DB·엽서·꾸미기·방문 기록·초안 파일은 그대로였어. 개봉·발송·편집·삭제·공유·내보내기는 하지 않았어.
  - 화면(실제 데이터 = 여행 중 1통, 2027-08-01, D-263, 글꼴 배율 0.9, 1080×2340/450dpi): 제목 "미래 우체통"(이모지 없음), "여행 중 1통" 요약, "여행 중" 섹션 선, 종이 장·테이프·가장자리, 봉인 봉투·흐린 소인, "2027년 8월 1일 / 도착 예정", 점선 진행점, 민트 "D-263 / 1통"이 의도대로 그려졌어. 줄의 접근성 설명 "2027년 8월 1일 도착 예정, 도착까지 263일, 1통" 확인.
  - 동작: 디오라마 탭 진입 4회, 상단 뒤로가기 2회·시스템 뒤로 2회 모두 기억 밀도 페이지로 정상 복귀. 내용이 짧아 스크롤할 것이 없음(스와이프해도 화면 변화 없음).
  - 메모리(Total PSS / Graphics, KiB): 갤러리 274043 / 88832, 기억 밀도 291073 / 96992, 우체통 첫 진입 314063 / 121620, 4번째 진입 316575 → 8초 뒤 272623 / 111560, 복귀 직후 369875 / 171980 → 8초 뒤 295147 / 89944. 복귀 직후 Graphics가 잠깐 오르고 대기 뒤 내려오는 128일차와 같은 모양이며, 반복 진입으로 계속 커지는 모습은 관찰되지 않았어(장시간 누수 부재는 미검증).
  - 진행 중 실수: 반복 진입 2·3회째에 UI 구조 조회가 Git Bash 경로 변환 때문에 빈 값으로 나왔는데 조작을 이어갔어(화면 확인 없이 탭·뒤로 각 2회). 직후 캡처로 정상 화면(기억 밀도)과 3회째 우체통 화면을 확인했고, 경로 변환을 끄고 확인을 넣어 다시 한 바퀴 돌렸어. 직접 만든 `/data/local/tmp/pcm-day129b-ui.xml`은 삭제했어(9월의 다른 `pcm-*` 파일은 건드리지 않음).
- **사용자 실기기 QA: 완료.** 사용자가 설치본을 직접 보고 "좋아 만족~! 이대로 진행해도 될 거 같애"라고 답했어(종이 질감·봉투·글씨 확인 요청에 대한 답). 이 확인은 main 병합 승인이 아니야.
- **미검증:** 큰 글꼴(130~150%)·짧은 화면 — 기기 글꼴 설정 변경이 필요해 하지 않았어. 도착·같은 날 여러 통·많은 묶음 상태는 실제 데이터에 없어 실기기 미확인.

## 남은 위험·재개 조건

- 실기기에서 볼 것: 종이 질감(절반 해상도 선명도)·봉투·소인·엽서 겹침 배치, D-day·텍스트 크기, 큰 글꼴·짧은 화면 줄바꿈, 스크롤, 뒤로가기, 반복 진입, 메모리(우체통 진입 전후 meminfo). 실제 데이터에 없는 상태(도착/같은 날 여러 통/많은 묶음)는 테스트 데이터를 만들지 않는 한 실기기로 못 봐 — 데이터 생성은 별도 승인 대상.
- 실제 개봉(데이터 변경) 실기기 확인은 하지 않았어. 개봉 로직은 바뀌지 않았고 기존 테스트가 그대로 통과해.
- `futureMailShipSlotIndex`는 production에서 더 이상 안 쓰여(테스트만 사용). 삭제는 범위 밖이라 보류.
- 재개: ① 사용자 QA 완료 뒤 사용자가 진행을 승인해 이 HANDOFF를 포함해 작업 브랜치 commit·push·PR·CI를 진행(작성 시점 기준 결과는 대화 완료보고에서 확인) ② main 병합은 PR·SHA·CI 보고 뒤 2단계 승인 ③ 병합 뒤 별도 worktree 정리(`git worktree remove`)와 남은 임시 worktree 이름표 정리(`git worktree prune`)는 사용자 승인 후.
- 패코 작업 A와는 코드 파일 겹침이 없고 `HANDOFF.md`·`TEST-COVERAGE-MAP.md`만 겹쳐. 나중에 병합하는 쪽이 최신 main을 받아 두 기록을 모두 살리는 방향으로 문서 충돌을 정리해야 해(정리 내용 보고 후 진행, rebase·reset 없이).

---

# HANDOFF — 128일차 마감: 앱 메모리 후보 조사 완료 / 최적화 구현 보류 · B안 QA 완료 · Git 반영 준비

2026-11-10, 담당 Codex(패코), 수동 표준 모드. 아래 128일차 디오라마 QA 뒤 갤러리·달력·기억 밀도·편집·스티커·공유/내보내기 경로를 **읽기 전용**으로 추가 조사했어. 이후 사용자가 이 결과의 HANDOFF 기록과 commit·push·브랜치 통합 절차를 요청했어. **오늘 메모리 최적화 구현은 하지 않으며, 후속 후보도 별도 범위 승인 전 실행하지 않아.** 이 절은 최종 문서 commit 전 상태야. 아래 두 이력의 당시 Git 미승인·기록 전용 상태는 이 마감 요청 이전의 기록이야.

## 현재 Git·승인·검증 범위

- 작성 직전 브랜치 `feat/day127-future-mail-diorama`, HEAD `c73103416cd6cb2680b3d26e88315699ece88ea4`, 작업 브랜치 원격도 같은 SHA. 실제 원격 `main`과 로컬 `main`/`origin/main`은 `7fe28a3ddc8aa91860a2be834fc0cf72781c9c1e`로 같아.
- 시작 시 미커밋 tracked 변경은 앞선 128일차 기록을 추가한 이 HANDOFF(+88줄)뿐이었어. 이번에도 HANDOFF만 수정하며, 기존 untracked `.claude/`, `.codex-config.candidate.toml`, `.kotlin/`, 보호 PNG 3개와 목업들은 보존하고 stage하지 않아.
- 사용자 디자인·눌림·퀵셀렉트 QA는 완료. 이번 요청으로 문서 commit·작업 브랜치 push·PR/CI 준비를 진행해. **실제 main Merge commit은 최종 PR·head/base SHA·CI를 보고한 뒤 AGENTS 9절의 최종 승인에서 진행해.** merge·CI·동기화·조건부 브랜치 정리의 최종 결과는 대화 완료보고로 확인해.
- 이 PR은 문서만 main에 넣는 PR이 아니야. `main..c731034`의 127일차 B안 구현·테스트·기록 8파일과 이번 HANDOFF를 함께 반영해. 메모리 최적화 코드·이미지 변경은 0건이야.
- 로컬 자동검증: 같은 production/test revision의 앞선 128일차 JVM 재실행 1192/1192, Debug APK·androidTest assemble 성공 근거를 유지해. 추가 조사는 코드·테스트 무변경이므로 JVM·빌드를 반복하지 않아. 문서 diff·보호 범위 확인을 수행하고 TEST-COVERAGE-MAP은 추가 수정하지 않아. PR에는 production 변경이 포함되므로 CI의 전체 검증을 확인해야 해. 실제 CI 결과는 아직 미확인이야.

## 추가 조사 방법·데이터 보호

- SM-S936N의 foreground 앱에서 18:53~19:02 KST, 같은 프로세스로 총 45개 표본(15조건×3회, 약 3초 간격)을 측정했어. 앞선 18:33~18:40 디오라마 QA와는 다른 프로세스라 두 세션을 동일 조건의 전후 개선값으로 비교하지 않아. 프로세스 강제 재시작·GC·캐시 초기화·추가 설치·instrumentation은 하지 않았어.
- 기기 DB는 연속 두 번 읽은 파일 바이트가 같은 조사 사본만 사용했고, 로컬 SQLite read-only 연결의 quick_check가 ok였어. 원본 DB에는 SQL 쓰기나 복원을 하지 않았고 직접 만든 로컬 DB 사본은 조사 후 정리했어.
- 단순 편집 진입도 사진 스티커 offset 보정→초안 autosave를 부를 수 있어(`DetailScreen.kt:2310`, `DetailViewModel.kt:1122`). 기존 draft는 load 중 파싱 실패 시 파일·초안 누끼 폴더를 삭제하는 경로가 있어(`PostcardDraftStorage.kt:108`). 이는 이번에 재현한 결함이나 수정 승인이 아니라 **실기기 조사 대상 선택의 보호 경계**야. 사진 스티커와 draft가 모두 없는 기존 엽서 하나만 열어 편집·패널·Back을 측정했어.
- 스티커 통의 기존 조각 2개는 목록만 표시했어. 추가·선택해서 붙이기·이동·변형·삭제·누끼·저장·발송·개봉은 실행하지 않았어. **추가 조사 시작/종료의 `files`·`databases`·`shared_prefs` 135개 파일 해시가 모두 같았어(추가·삭제·변경 0건).** 이는 앞선 설치 QA 때 정상 방문 기록이 추가된 사실과 구분해.
- 공유는 미리보기 전에 PNG 생성·기존 공유 캐시 정리를 하고, 내보내기는 MediaStore 쓰기를 수행하므로 이번 범위에서 버튼을 누르지 않았어. 공유·내보내기 실행 peak는 미측정이야. 코드상 출력 해상도나 픽셀 산술을 실기기 peak로 보고하지 않아.

## 추가 메모리 관찰

모두 KiB. 아래는 각 조건 3개 표본 중 마지막 값이야. Native는 상세 표 Native Heap PSS, Graphics는 App Summary, Bitmap은 Native Allocations의 malloced Total이며 앱 전체 값이야. 서로 중복될 수 있어 합산하거나 특정 이미지 비용으로 귀속하지 않아.

| 조건 | Total PSS | Native Heap PSS | Graphics | Bitmap malloced |
|---|---:|---:|---:|---:|
| 시작 엽서 목록 | 260404 | 41516 | 88424 | 27770 |
| 방문 달력 | 301935 | 43660 | 127116 | 27770 |
| 달력 스티커 통 | 289001 | 37192 | 121112 | 21237 |
| 스티커 통 후 목록 | 326268 | 44748 | 150468 | 27770 |
| 기억 밀도 | 324129 | 51936 | 140664 | 34050 |
| 편집 진입 직전 목록 | 300197 | 53396 | 114940 | 35592 |
| 편집 첫 진입 | 322484 | 35856 | 164676 | 13776 |
| 편집 사진 스티커 패널(빈 목록) | 304623 | 36060 | 146440 | 13785 |
| 편집 스티커 통 목록(2조각) | 241443 | 36156 | 83156 | 13777 |
| 첫 목록 복귀 | 372592 | 47908 | 192412 | 30818 |
| 편집 두 번째 진입 | 303928 | 36340 | 145480 | 13776 |
| 두 번째 목록 복귀 | 372744 | 48036 | 192512 | 30818 |
| 편집 세 번째 진입 | 304031 | 36310 | 145520 | 13776 |
| 세 번째 목록 복귀 | 373059 | 48038 | 192552 | 30818 |
| 이후 목록 대기 | 284820 | 48071 | 104160 | 30818 |

- Bitmap nonmalloced는 시작 2904KiB, 달력 2992KiB, 이후 3120KiB 수준이었어. 편집 진입 중 표본 최고 PSS 362365KiB·Bitmap malloced 49368KiB를 관찰했지만 표본 사이의 순간 최대치를 보장하지 않아.
- 편집 마지막 Bitmap은 3회 모두 13776KiB, 복귀 뒤 3회 모두 30818KiB였어. 복귀 후 대기하면서 Graphics가 192552→104160KiB로 내려왔어. Skia Vulkan GPU cache 항목도 관찰했어. **일시 할당·캐시 유지/회수에 부합하며 지속 증가나 실제 누수는 확인하지 못했어.** 장시간 누수 부재, 개별 Bitmap identity와 할당 stack은 미검증이야.

## 코드 구조와 후속 후보 — 오늘 구현하지 않음

- 갤러리/스티커 화면은 원본 경로의 Coil 2.6.0 AsyncImage지만 표시 제약 기반 요청 경로야. 별도 썸네일 파일이 없다는 사실을 전체 원본 decode의 증거로 삼지 않아. 편집 본사진은 전체 software decode 후 composition dispose에서 recycle하고, 실제 저장 본사진 10개는 모두 1080×1080이야. 누끼 윤곽/사진 테이프는 sample decode·해제를 사용하며, 작은 편집 아이콘·라벨은 고정 개수 cache로 재사용해.
- export의 앞면 출력은 2048×2048 ARGB_8888. output·본사진·각 스티커·테이프는 정상 출력 경로의 finally로 해제하고 스티커는 한 개씩 그려. 공유 시트에는 Bitmap 대신 결과 File을 보관해. 뒷면은 GraphicsLayer capture를 ARGB Bitmap으로 copy하며 capture와 수신 측의 소유권·해제를 분리해. 이 비용 자체를 낭비나 누수로 단정하지 않아.

| 우선순위·판정 | 근거·측정 | 개선 방향·예상 효과와 불확실성 | 난이도·UI/데이터 영향 |
|---|---|---|---|
| **1 — 후속 수정 범위로 추천, 오늘 보류**: 공유·내보내기 스티커 목표 크기 decode | 현재 확정 엽서가 참조하는 사진 스티커 5개 중 3개가 2992×2992. `PostcardImageExporter.kt:1768`에서 target size 없이 읽고 `:543`에서 sizeRatio×2048 영역에 줄여 그려. 실제 export peak/절감량은 미측정 | 출력 크기·Crop/Fit·종횡비에 맞춰 읽어 일시 RAM 감소 기대. 정사각 ARGB_8888 가정 2992px 약34.15MiB와 2048px 16MiB의 차이 약18.15MiB는 **픽셀 산술 예시이지 실측 절감량이 아님**. 실제 config·버퍼·출력 크기에 따라 달라져 | 중간. EXIF·투명 경계·회전·반전·Crop/Fit·누끼 실패 fallback·preview/export 선명도 비교 필요. 원본 파일/Room/저장 형식 변경 불필요 |
| **2 — 현재 수정 비권장/보류**: 편집 본사진 축소 decode | `DetailScreen.kt:1225`→`PostcardRenderSpec.kt:484`는 전체 decode지만 실제 10개가 모두1080px이고 반복 증가 없음 | 표시 크기·최대 줌 기준 축소로 일부 절감 가능하나 효과 미측정. 고해상도 과거 파일이 현재는 확인되지 않음 | 중간. 확대/크롭 선명도 영향, 원본 변경 불필요 |
| **3 — 현재 수정 비권장/보류**: 가장자리 흐림 임시 Bitmap 재사용 | `PostcardRenderSpec.kt:613`은 blur>0에서 draw마다 crop·단계 축소·확대 Bitmap 생성. 실제 저장 엽서는 모두 blur=0이라 실행 비용 미측정 | 화면 크기 처리 또는 제한된 재사용으로 할당 감소 가능. cache를 추가하면 상주 RAM이 늘 수도 있어 | 중간~높음. 흐림 질감·preview/export 일치·무효화/소유권 검증 필요, 데이터 구조 변경 불필요 |

다음 작업은 이 후보를 자동 구현하는 것이 아니라 **사용자가 후보와 수정 범위를 선택하는 것**부터야. 특히 출력 실행 측정은 공유 cache 생성/정리 또는 MediaStore 쓰기 효과를 설명하고 별도 승인·대상을 확인해야 해. 메모리 최적화 전후 비교, 스티커가 많은 편집 화면, 누끼 생성과 흐림 적용 상태, 실제 내보내기 peak는 미검증으로 남겨.

---

# HANDOFF — 128일차: 미래 우체통 B안 실기기 QA·메모리 관찰 완료 / 최적화 생략 · PR·병합 미승인

2026-11-10, 담당 Codex(패코), 수동 표준 모드. 사용자 128일차 작업지시서로 조사·실측·필요한 소규모 최적화·자동 검증을 승인받았어. **실측 결과 production·이미지 변경은 하지 않았고 B안을 유지해.** 이번 QA·검증 상태를 이어받기 위한 이 절만 추가하며, 조사 기록만의 별도 문서 commit·CI는 만들지 않아.

## 현재 상태와 재개 경계

- 시작·종료 HEAD: `c73103416cd6cb2680b3d26e88315699ece88ea4`, 브랜치 `feat/day127-future-mail-diorama`. 작업 브랜치 원격 SHA도 동일해. `main = origin/main = 7fe28a3ddc8aa91860a2be834fc0cf72781c9c1e`; `git ls-remote`로 실제 원격까지 확인했어. 처음 네트워크 제한으로 실패했지만 허용된 읽기 전용 조회로 확인을 마쳤어.
- 시작 tracked 변경 0건. 기존 untracked `.claude/`, `.codex-config.candidate.toml`, `.kotlin/`, 보호 PNG 3개, 125일차 목업 3개와 `future-mailbox-diorama-day127.html`을 수정·삭제·stage하지 않았어. 종료 시 tracked 변경은 이 HANDOFF뿐이야. commit·push 미실행, PR 생성·main 병합 미승인·미실행, 이번 revision의 CI 미실행이야.
- 사용자 디자인·눌림·퀵셀렉트 QA: **완료**. 사용자가 “디자인, 눌림, 퀵셀렉트 확인 완료”라고 답했어. 이 확인은 PR 생성이나 병합 승인이 아니야. 다음에 Git 반영을 요청받으면 실제 diff와 보호 파일을 다시 확인하고 현재 승인 범위에 따라 진행해.

## 실기기와 데이터 보호

- 단일 연결 SM-S936N, Android 17/API 37, 1080×2340, 450dpi, 글꼴 배율 0.9를 실측했어. serial은 실행 시 확인했고 기록하지 않아.
- 기존 설치본은 126일차 QA APK(SHA-256 `a49e1a87f20d21386b3e495031e0c82fb5c4ffc7dbf4d3653df07c9e818261e7`)였어. 두 APK의 서명 일치를 확인하고 사용자가 이번 대화에서 **업데이트 설치를 명시 승인**한 뒤 `adb install -r` 1회 성공했어. 설치 APK는 53,883,893바이트, SHA-256 `de6a4068567f5638aef0739803c195eacf1843f7b235d9a1b44cf844b96edc5f`야. 최초 설치 시각은 유지됐어.
- 설치 직전/직후 `files`·`databases`·`shared_prefs` 파일 134개 해시 차이 0건. 10회 왕복 후에는 135개로, 기존 132개 해시 유지, `files/profileInstalled`·`files/visits/visit_record.txt` 변경, 오늘 방문 marker 1개 추가를 확인했어. DB·엽서·스티커 파일 변경은 없었어. 실행 프로필과 정상 방문 기록 변화까지 “전체 파일 무변경”으로 보고하지 않아.
- 삭제·초기화·임의 발송·개봉·DB 조작·schema 변경 없음. Room 19 유지. emulator·connected task·instrumentation 실행 없음. UI 관찰용 XML은 앱 저장소 밖의 직접 만든 `/data/local/tmp/postcard-day128-20261110-density.xml` 하나를 사용했어.

## UI QA와 한계

- **완료:** 실제 여행 중 상태 1통의 봉투·민트 봉인·흐린 소인·테이프·종이 가장자리·그림자·문구, 기존 월별 숫자·막대, 손잡이와 비간섭을 스크린샷으로 확인했어. 방문 달력 종이도 실제 표시를 확인했고 공용 원본은 바꾸지 않았어. 도착일·D-day는 기존 우체통 화면과 일치해.
- **완료:** 종이의 글자 없는 가장자리를 누르면 기존 우체통으로 이동하고 Back으로 기억 밀도에 복귀해. 같은 프로세스에서 우체통↔기억 밀도 10회 왕복 후에도 화면·그래프·문구가 유지됐어. 눌림 감각·B안 디자인 만족·퀵셀렉트 펼침/닫힘은 사용자 확인 완료야.
- **완료/한계:** UIAutomator 트리에서 종이 전체 bounds `[45,1454][1035,1713]`, `android.widget.Button`, `clickable=true`, 상태·도착일·남은 일수의 content-desc를 확인했어. 코드에는 클릭 설명 “미래 우체통 열기”가 있어. 실제 TalkBack 음성·탐색은 미검증이야.
- **미검증:** 도착/혼합/비어 있음은 기존 데이터에 없어 만들지 않았어. 해당 상태의 순수 로직·문구는 JVM 검증이며 실제 그림 QA가 아니야.
- **코드 계산만 완료:** 320dp 폭이면 본문 종이 288dp, 글 영역 136dp, 그림 영역 x=16..122dp, 글 시작 x=124dp. 기본 종이 92dp+위 틈 24dp+손잡이 여유 약 74.249dp, 남은 높이 약 190.249dp 미만이면 종이를 구성하지 않아. 큰 글꼴은 종이 높이를 늘린 뒤 같은 판정을 써. 작은 화면·큰 글꼴의 실제 줄바꿈/가독성과 짧은 화면 숨김은 실기기 미검증이야. 기기 해상도·배율을 강제로 바꾸지 않았어.

## 이미지 로딩 분석과 최적화 판단

| 자산 (`app/src/main/res/drawable-nodpi/`) | 파일 크기 | 해상도·알파 | SHA-256 |
|---|---:|---|---|
| `visit_calendar_paper.png` | 2,431,538바이트 | 1122×1402, RGB·알파 없음 | `98f42790e1a1664d9db0307f6d293669deef556ea3481a311b53abaaf01e81d0` |
| `visit_calendar_envelope_base.png` | 35,078바이트 | 252×144, RGBA·알파 있음 | `2e4f87aa899827039878e4adad2bdfe66758db23fcf5236e1309d547a852ae58` |

- 디오라마 종이는 화면 폭−32dp×기본 92dp, 봉투는 84×48dp야. 달력 서랍은 304dp, 안쪽 좌우 여백 각 24dp로 종이 폭 256dp이며 높이는 달력 내용에 따라 정해져. 두 화면 모두 같은 종이를 비율 유지 cover-crop해서 ImageShader로 그리고, 소인·민트 봉인·테이프·엿보는 엽서는 코드로 그려. 추가 디오라마 전용 이미지 파일은 없어.
- 실제 resolved `androidx.compose.ui:ui-android:1.11.0`을 dependencyInsight로 확인하고 로컬 공식 sources JAR의 `ImageResources.android.kt`, `PainterResources.android.kt`, `AndroidImageBitmap.android.kt`를 읽었어. 달력과 디오라마 종이는 각각 `ImageBitmap.imageResource`를 remember하며, 봉투는 달력의 imageResource와 디오라마의 painterResource를 사용해. 이 경로들은 Coil 캐시가 아니라 Android `Resources.getDrawable`→BitmapDrawable의 Bitmap을 감싼 것이고, `asImageBitmap` 자체는 픽셀을 복사하지 않아. 달력 내부 여러 장은 전달받은 같은 ImageBitmap을 사용해.
- Android 공식 문서는 같은 리소스에서 만든 BitmapDrawable이 ConstantState의 Bitmap을 공유한다고 설명해: https://developer.android.com/reference/android/graphics/drawable/Drawable.ConstantState . **호출 지점이 둘이라는 사실만으로 Bitmap 두 개 또는 추가 decode를 확정할 수 없어.** 실제 개별 Bitmap identity·할당 stack·캐시 hit/miss는 측정하지 않았으므로 중복이 없다고도 단정하지 않아.
- 1122×1402×4 = 6,292,176바이트(약 6.001MiB)는 ARGB_8888 한 장을 가정한 산술값이며 실측 추가 RAM이 아니야. PNG 파일 크기와 decoded RAM은 별개야. PNG 무손실 압축은 같은 크기의 Bitmap RAM 절감 근거가 되지 않아.
- **판단 완료 — 수정하지 않음:** 반복 왕복 뒤 Bitmap 값은 회수돼 같은 수준으로 돌아왔고, 전체 PSS·Graphics도 계속 증가하지 않았어. 같은 픽셀의 불필요한 동시 복사나 6MiB 순증을 입증하지 못했어. 캐시 유지·일시 할당에 부합하는 관찰이지만 개별 회수 원인은 추적하지 않았어. 질감 손상·공용 달력 영향과 구현 복잡도를 감수할 효과가 확인되지 않아 이미지 교체·해상도 축소·공용 캐시 개편을 생략했어. 장시간 누수 부재의 증명은 아니야.

## 메모리 실측

동일 APK·동일 foreground 프로세스(PID 동일)에서 화면별 3회, 약 3초 간격으로 `dumpsys meminfo com.postcardmemory`를 읽었어. 강제 GC·프로세스 재시작·캐시 초기화 없이 18:33~18:40 KST 관찰했어. 처음 앱이 마지막 기억 밀도 페이지를 복원했으므로 **첫 행은 목록이나 디오라마 표시 전 기준값이 아니야.** 기능 제거판과의 A/B 비교도 없어. 아래는 모두 기기 출력의 kB 표기값을 KiB(1024바이트) 단위로 기록한 앱 전체 값이며 특정 이미지에 귀속하지 않아. Native는 상세 표 Native Heap의 Pss Total, Graphics는 App Summary, Bitmap 두 열은 Native Allocations의 Total로 서로 중복될 수 있어 합산하지 않아.

| 화면/조건 | 표본 | Total PSS | Native Heap PSS | Graphics | Bitmap malloced | Bitmap nonmalloced |
|---|---:|---:|---:|---:|---:|---:|
| 초기 기억 밀도(디오라마 표시) | 1 | 307101 | 45253 | 107844 | 26228 | 2904 |
| 초기 기억 밀도 | 2 | 282112 | 45261 | 85280 | 26228 | 2904 |
| 초기 기억 밀도 | 3 | 279283 | 45233 | 82904 | 26228 | 2904 |
| 목록(밀도 방문 후) | 1 | 292343 | 47693 | 99648 | 27770 | 2904 |
| 목록 | 2 | 293831 | 47245 | 95060 | 27770 | 2904 |
| 목록 | 3 | 293957 | 47249 | 95308 | 27770 | 2904 |
| 방문 달력 표시 | 1 | 338263 | 48496 | 129552 | 27770 | 2992 |
| 방문 달력 표시 | 2 | 315022 | 47936 | 117124 | 27770 | 2992 |
| 방문 달력 표시 | 3 | 314429 | 47936 | 117124 | 27770 | 2992 |
| 달력 후 기억 밀도 | 1 | 324514 | 55132 | 109936 | 34050 | 2992 |
| 달력 후 기억 밀도 | 2 | 313846 | 54140 | 109936 | 34050 | 2992 |
| 달력 후 기억 밀도 | 3 | 313277 | 54140 | 109936 | 34050 | 2992 |
| 미래 우체통 표시 | 1 | 340046 | 54248 | 128360 | 16654 | 2992 |
| 미래 우체통 표시 | 2 | 292210 | 25160 | 128360 | 5 | 2992 |
| 미래 우체통 표시 | 3 | 292034 | 25160 | 128360 | 5 | 2992 |
| 기억 밀도 재진입 1회 | 1 | 378091 | 46848 | 183740 | 26232 | 2992 |
| 기억 밀도 재진입 1회 | 2 | 379595 | 46332 | 183740 | 26228 | 2992 |
| 기억 밀도 재진입 1회 | 3 | 379231 | 46476 | 183740 | 26228 | 2992 |
| 기억 밀도 재진입 2회 | 1 | 418843 | 68287 | 202980 | 31009 | 2992 |
| 기억 밀도 재진입 2회 | 2 | 397377 | 46735 | 202980 | 26228 | 2992 |
| 기억 밀도 재진입 2회 | 3 | 397046 | 46735 | 202980 | 26228 | 2992 |
| 기억 밀도 재진입 5회 | 1 | 424994 | 68323 | 197416 | 44282 | 2992 |
| 기억 밀도 재진입 5회 | 2 | 316713 | 46755 | 122364 | 26228 | 2992 |
| 기억 밀도 재진입 5회 | 3 | 315989 | 46755 | 122364 | 26228 | 2992 |
| 기억 밀도 재진입 10회 | 1 | 394064 | 70739 | 164868 | 31832 | 2992 |
| 기억 밀도 재진입 10회 | 2 | 322948 | 47543 | 127168 | 26232 | 2992 |
| 기억 밀도 재진입 10회 | 3 | 309476 | 47539 | 114428 | 26232 | 2992 |

- 재진입 1→2회에서는 Graphics·PSS 증가가 있었으나 5→10회 마지막 표본은 PSS 315989→309476, Graphics 122364→114428, Bitmap malloced 26228→26232KiB였어. 초반/전환 직후 값으로 누수라고 판정하지 않아. 한 번의 표본군 안에서도 5회차 PSS가 424994→315989KiB로 내려가 충분한 대기·반복 없이 성능 개선을 주장할 수 없어.
- `dumpsys gfxinfo`에서 Skia Vulkan·GPU texture/cache 항목도 관찰했지만 앱 전체 캐시와 개별 종이 비용을 분리하지 않았어.
- **최적화 전후 비교: 해당 없음.** 자산 바이트·해상도·APK 크기는 위 값 그대로, 변경 후 APK나 전후 RAM 개선 수치는 없어. 이번 것은 화면/재진입 조건 비교이며 최적화 효과 비교가 아니야.
- 원문 meminfo·스크린샷·설치 전후 해시 manifest는 로컬 `%TEMP%/postcard-day128-20261110/`에 있어. 원문은 개인정보를 포함할 수 있어 stage하지 않았고 영구 보관을 보장하지 않아. 핵심 수치는 이 절에 남겼어. 초기 스크린샷/로그의 `gallery-initial` 이름은 실제로 기억 밀도 화면이므로 이름만 보고 목록으로 오해하지 마.

## 검증과 남은 범위

- **로컬 자동검증 — 실행/통과:** Gradle 9.8.2로 JVM 전체 task를 `--rerun`해 1192/1192(XML 127, failure/error/skip 0) 확인. 디오라마 순수 로직 11건·구조 검사 6건 포함. Debug APK·androidTest APK assemble 성공(기존 산출물 UP-TO-DATE 확인). `git diff --check` 통과. 테스트·보호 범위 변경이 없어 TEST-COVERAGE-MAP 수정 불필요야.
- 최초 offline 검증은 settings의 Foojay plugin resolve에서 실패했고 테스트 본문에 진입하지 않았어(Gradle/cache 접근 환경 실패). 기존 캐시·의존성 접근을 허용한 같은 빌드에서 성공했고, production·dependency·빌드 설정은 고치지 않았어.
- **실사용 기기 instrumentation — 미실행:** 설치·컴파일과 구분해. SAFE 별도 실행 승인을 요청하거나 테스트 APK를 설치하지 않았어. CONDITIONAL/FORBIDDEN은 격리 환경이 없어 실행 불가야.
- **GitHub Actions CI — 미실행:** PR·main push·수동 CI 없음. 로컬 성공을 CI 성공으로 보고하지 않아.
- **실기기 감각 QA — 실행/사용자 확인 완료:** 위 실제 여행 중 상태·현재 화면 조건에 한해. 상태 조합·320dp/짧은 화면·큰 글꼴·TalkBack·장시간 메모리 추세·개별 Bitmap identity는 미검증으로 남겨.
- 다음 후보는 새 기능이 아니라 남은 조건의 QA 또는 사용자가 승인한 PR 절차야. 현재 기록은 다음 후보의 자동 실행 승인이 아니야.

---

# HANDOFF — 127일차: 기억 밀도 아래 미래 우체통 종이 B안 / 구현 및 자동 검증 완료 · 실기기 QA 대기 · 병합 보류

2026-11-09, 담당 Claude Code, 수동 표준 모드. 1단계 읽기 전용 조사 → 2단계 A/B 목업(`docs/mockups/future-mailbox-diorama-day127.html`, 미추적·커밋 제외) → 사용자가 B안 구현과 작업 브랜치 commit·push를 직접 승인. **PR 생성·main 병합·실기기 설치/QA는 오늘 금지**라 하지 않았어. 사용자 지시로 QA 전에 작업 브랜치에만 commit·push하며(AGENTS 9절 "QA 남으면 commit 안 함"보다 사용자 직접 지시 우선), 병합은 128일차 사용자 실기기 QA·최종 승인 뒤에만 해.

- **기준·Git:** 시작 `main = origin/main = 7fe28a3`(PR #19 병합). 작업 브랜치 `feat/day127-future-mail-diorama`. 이 문서는 최종 commit 전 작성이며 commit SHA·push 결과는 완료보고로 확인해. PR 없음 → 현행 CI 정책상 작업 브랜치 push에는 CI가 돌지 않아(미실행).
- **화면 변화:** 기억 밀도 페이지의 월 숫자 아래 남은 칸에 방문 달력 장과 같은 종이(cover-crop `visit_calendar_paper`, 가위 가장자리, 접촉 그림자, 아이보리 테이프; 전용 seed 127_000/127_200) 한 장. 왼쪽에 달력 연월 봉투(`visit_calendar_envelope_base`) + 원형 소인(`SealPreviewContent` CIRCLE_POSTMARK, 44dp, −12°), 오른쪽에 "미래 우체통" 라벨·본문·보조 문구, 끝에 ›. 숫자 현황판·A안 대형 디오라마는 없어.
- **상태(기존 데이터만):** 여행 중 = 민트 봉인·흐린 소인(α .5, 도착일)·"M월 d일에 도착해"·민트 D-N(+"외 N통"). 도착 = 진한 소인(α .9, 가장 최근 도착일)·봉투 뒤 엽서 한 장·"편지가 도착했어"·"눌러서 열어보기". 도착+여행 중 = 도착이 우선, 보조 줄에 "N통은 아직 여행 중". 비어 있음 = 흐린 봉투(α .45)·빈 소인(α .3, 날짜 없음)·"미래의 나에게 보내 볼까?"·"엽서 편집 ⋮ › 미래 우체통". 진행률(%)은 읽지도 보여주지도 않아.
- **데이터 흐름:** `GalleryViewModel.futureMailGroups`(읽기 전용) = 우체통 화면과 같은 `getFutureMailPostcards()` + `dayBoundaryTicks()` → `buildFutureMailGroups`. 첫 값 전 null이면 종이를 그리지 않아 빈 우체통이 잠깐 비치지 않게 했어. 발송·저장·도착·개봉 로직, Room 19, Entity/DAO/Repository 무변경.
- **조작:** 종이 전체가 하나의 버튼 → 기존 `onNavigateToFutureMailbox`(새 내비게이션 없음). 접근성: 상태별 설명 + Role.Button + "미래 우체통 열기". 눌림 시 1dp 내려가며 98.8%로 살짝 줄어듦. 퀵셀렉트 입구는 그대로.
- **짧은 화면:** 남은 칸 높이를 BoxWithConstraints로 재서 `틈 24dp + 종이(기본 92dp, 큰 글꼴이면 글 높이만큼 커짐) + 닫힌 손잡이 여유(실제 퀵셀렉트 배치 함수, 최대 펼침 간격 기준 ≈74dp)`가 안 되면 종이를 구성하지 않아(축소·스크롤·그래프 변경 없음). 목업 계산상 832/760dp 높이는 표시, 640dp는 숨김 예상 — 실기기 미확인.
- **변경 파일:** 신규 `GalleryFutureMailDiorama.kt`, `GalleryScreen.kt`(수집·전달·weight 칸, 손잡이 높이 internal), `GalleryViewModel.kt`(읽기 전용 Flow), `VisitCalendarDrawer.kt`(그림자 색·층·테이프 path/draw 4개 private→internal, 값 무변경), 신규 테스트 2개, 이 문서, `TEST-COVERAGE-MAP.md`.
- **자동 검증:** JVM 1192/1192(XML 127, 실패·오류·skip 0; 신규 순수 11 + 구조 6), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과. 기존 기억 밀도·종이 배경·달력 종이·우체통 진입 구조 검사 무수정 통과. instrumentation·emulator·실기기 실행 없음. 첫 컴파일 실패는 `SealType` 패키지 import 오타(ui.detail) 1건, 수정 후 성공.
- **위험·미검증:** ① 달력 종이 1122×1402가 서랍용과 별개로 한 번 더 decode돼 기억 밀도 페이지가 구성된 동안 약 6MiB 추가 가능(미측정, meminfo QA 후보). ② 실제 기기 높이별 표시/숨김, 큰 글꼴 줄바꿈. ③ 소인·봉투·엽서 겹침과 질감 조화. ④ 기존 진행률 기준(capturedAt) 결함은 범위 밖이라 그대로. ⑤ CI 미실행(PR 없음).
- **128일차 QA 항목:** 기억 밀도 페이지에서 종이 표시·그래프 무손상·손잡이와 겹침 없음 / 여행 중·도착·비어 있음(가능한 상태만, 테스트 편지 생성·삭제 금지) 그림·문구 / 탭 → 우체통 이동·복귀 / 눌림 느낌 / 큰 글꼴·짧은 화면 숨김 / 페이지 전환·자정 갱신 / 메모리 관찰. QA 통과 뒤 PR·필수 CI·병합 승인 순서.
- **보존:** 보호 미추적 파일(`.codex-config.candidate.toml`, `.kotlin/`, PNG 3개)·기존 목업 3개·127일차 목업은 stage하지 않아. 사용자 엽서·미래편지 데이터 접근·변경 없음.

---

# HANDOFF — 126일차 추가: 기억 밀도 종이 질감 C안 / 자동 검증·실기기 QA 통과 · Git 마감 준비

2026-11-08, 담당 Codex(패코), 수동 표준 모드. 사용자가 목업 C안(중간 종이 섬유 + 기존 펜 윤곽)을 확정하고 실제 앱 적용을 직접 승인했어. 새로운 디자인 선택이나 집계 변경은 없어. 이 절은 최종 commit 전 상태이며 Git 마감 결과는 완료보고로 확인해.

- **기준·Git:** `main = origin/main = 7c61a95fb9d2f5c15773a1f96945e5222ca072c2`; 원격도 확인. PR #18은 병합 완료이며 main CI `42472365854`는 verified-merge 성공이야. 아래 기본 126일차의 Git 마감 준비·질감 보류는 당시 기록이야. 현재 브랜치 `feat/day126-density-paper-c`, HEAD는 기준 main, 구현·테스트·이 문서는 미커밋. 사용자 QA는 완료됐고 승인된 stage·commit/push·PR·필수 CI를 이어가. main 병합은 최종 PR/SHA/CI 검토 후 별도 승인 대상이야.
- **화면 변화:** C안과 같은 명도→alpha(.06~.52, 강도 1.25) 계산으로 종이 내부를 채워. 내부 사선만 22%로 낮추고, 기존 외곽 3획과 초과 +는 같은 좌표·농도·seed를 유지해. 종이 결은 360dp 고정 크기로 반복하고 월별 위상도 목업과 맞췄어. 그림자·찢긴 가장자리·애니메이션·새 조작은 없어.
- **이미지·성능:** 기존 `gallery_paper_tile.png` 1254×1254(약 6MiB RGBA)의 디코딩 결과를 배경·12개월에 전달해. 코드상 추가 decode 경로와 별도 Bitmap 생성/복사는 없어. ImageShader·Paint·ColorMatrixColorFilter·Path는 drawWithCache에서 준비해. 공개 SDK 필터 2단 합성을 위해 양수 높이 막대 영역만 clip하고 작은 임시 canvas 레이어를 사용해. 따라서 GPU 임시 레이어 비용은 존재하며 ‘추가 메모리 0’이라고 하지 않아. SM-S936N 1080×2340/450dpi에서 12개 모두 최대 높이일 때 막대 영역의 RGBA 단순 환산은 약 0.67MiB이나 실제 GPU 할당·재사용 비용 측정은 아니야.
- **메모리 관찰 한계:** C안 화면의 앱 전체 dumpsys 스냅샷 PSS 283767KiB / Graphics 87204KiB. 변경 전 스냅샷은 앱 화면/foreground·swap 조건이 달라 증감값을 C안 비용으로 해석하지 않았어. 정밀 프레임 비교·GPU 할당 추적은 미실행이야.
- **보존:** Room 19·Entity/DAO/Repository/ViewModel·자산·목업·저장/공유/내보내기 무변경. 월별 집계와 높이·폭 상수 구간은 시작 HEAD와 동일 확인. 현재 연도·capturedAt·미래 우체통 필터·월 순서·20장 상한·실제 개수 접근성 유지. 기본 126일차 선택 잠금·명칭·날짜 배치도 그대로야.
- **자동 검증:** 최종 JVM 1175/1175(XML 125, 실패·오류·skip 0), Debug APK·androidTest 컴파일 성공, diff 검사 통과. 신규 순수 계산 2건과 기존 구조 검사 강화, TEST-COVERAGE-MAP 갱신 완료. 임시 소스 사본 구조 검사 12/12, Bitmap 생성/0장 질감/clip 제거/윤곽 흐리기 변형은 각각 실패. instrumentation·emulator 실행 없음. 첫 컴파일의 실제 오류는 공개 SDK에 없는 ComposeColorFilter 사용이었고, 공개 SDK의 작은 레이어 합성으로 수정한 뒤 성공했어.
- **실기기 설치·QA:** 작업지시서의 설치·QA 승인 범위에서 SM-S936N 한 대와 인증서 일치를 확인하고 `adb install -r` 1회 성공. 설치 직전/직후 앱 파일 134개 해시 차이 0, 최초 설치 시각 유지. QA APK SHA-256 `a49e1a87f20d21386b3e495031e0c82fb5c4ffc7dbf4d3653df07c9e818261e7`. 사용자가 제시한 C안 표시/배경 조화/낮은 막대/월 순서/페이지·선택 잠금/잔상·깜빡임/재실행 QA 요청에 “좋아 확인 완료~”라고 답했어. 사용자가 직접 띄운 C안 화면에서도 빈 달과 짧은 막대의 윤곽·질감을 확인했어. 실제 사용자 엽서 생성·삭제 없음. 정확한 20/21장 이상과 12개월 최대 높이 조합은 데이터가 확보되지 않아 실기기 미검증으로 남겨.
- **QA 빌드와 최종 빌드:** QA 후 주석 위치와 구조 검사 한 항목만 정리하고 전체 검증을 재실행했어. 최종 APK SHA-256 `fc8473831e324ecc5814f0c2cef92c0ab256a719df204aa4a0fe1fc031413632`. 설치본과 최종 APK에서 다른 항목은 classes4.dex 하나이며, 235634개 명령 비교에서 차이는 Compose 소스 위치 문자열뿐임을 확인했어. 화면 코드·렌더링 수식 변경은 없으므로 사용자 QA를 재요구하거나 중복 설치하지 않았어.
- **보호 경계:** 편집 화면에 Back 키를 보내는 관찰 준비 조작은 자동 승인 검토가 미저장 편집 손실 위험으로 거부해 실행하지 않았어. 우회하지 않고 사용자 직접 전환 후 화면만 읽었어. UI 조회용으로 직접 만든 고유 /data/local/tmp XML 한 개만 정리했으며 앱 데이터는 건드리지 않았어. 보호 미추적 파일·기존 목업·detached worktree 기록은 수정/삭제/stage하지 않았어.
- **남은 범위:** 정확한 초과/최대 밀도 실기기 QA와 GPU 정밀 비교는 미검증. 추가 데이터 생성이나 임의 조정으로 완료를 꾸미지 않아. 승인된 Git·CI 마감 뒤 최종 병합 승인 요청으로 종료해.

---

# HANDOFF — 126일차: 선택 모드 월별 잠금 · 표시 명칭 통일 · 종이 질감 목업 / 자동 검증·실기기 QA 통과 · Git 마감 준비

2026-11-08, 담당 Codex(패코), 수동 표준 모드. 사용자 통합 작업지시서로 B 선택 모드 UX와 C 표시 명칭 수정, D 독립 HTML 목업을 승인받았어. 날짜 위치 변경과 앱 그래프 질감 적용은 보류야. 이 절은 commit 전 상태야.

- **실제 시작 상태:** `main` = `origin/main` = 원격 main = `84c0faab60e6a2235354f5aa47f1af3ebfd8c8ff`. PR #17은 병합 완료이고 main CI run `42373516003`은 해당 SHA의 push 실행으로 success를 확인했어. 아래 125일차의 병합 대기는 작성 당시 기록이야.
- **작성 시점 Git:** `fix/day126-gallery-ux-copy`, HEAD는 시작 main과 같고 구현·테스트·문서는 미커밋이야. stage·commit·push·PR·새 CI·병합은 아직 하지 않았어. 필요한 사용자 QA 뒤 승인된 1단계 Git 마감을 이어가고, 실제 main 병합은 최종 PR/SHA/CI 검토 뒤 별도 승인 대상이야.
- **선택 UX:** 원인은 Pager가 연못만 잠그고 상위 선택 상태는 유지하던 구조야. 이제 `userScrollEnabled = !isPondModeOn && !selectionMode`; `LaunchedEffect(selectionMode, pagerState.currentPage)`가 선택 중 다른 페이지를 월별로 즉시 돌려. 선택 ID·개수·삭제 콜백은 그대로야. 잠긴 동안 점만 숨기고 28dp 예약 여백은 유지해. 연못 복귀 effect는 유지했어.
- **표시 문자열:** 세부 편집 케밥 `미래편지 → 미래 우체통`; 삭제창 `우표/사진 → 엽서`; 저장 접근성 `꾸미기 완료 저장`; 실패 문구 `꾸미기를 저장하지 못했어`; 검색 안내 `글귀`; 조준·스티커 툴바·오림 안내 `배경 제거/원본 복원/처리 중`; 빈 스티커 통 안내 두 곳에 실제 `스티커 › 사진` 경로를 명시했어. 일반 편지 명사, 내부 enum·변수·함수·저장 형식은 안 바꿨어. 패턴/무늬, 수정/편집, 단위, 테이프/마스킹테이프, 브랜드·PstMry, 말투는 보류야.
- **목업:** `docs/mockups/memory-density-paper-day126.html`, 약 3.57MB. 기존 `gallery_paper_tile.png`를 내장한 오프라인 단일 HTML이라 파일 하나로 열 수 있어. A 기존 중성펜 식 재현, B 약한 섬유+펜 윤곽, C 중간 섬유+펜 윤곽. 320/360/400dp와 경계값·전월 기록·상한 비교·올해 0장 데이터 선택. Kotlin XorWow·획 생성식을 JS로 옮겼지만 브라우저/Compose 픽셀 동등성을 주장하지 않아. 앱에는 미적용이며 사용자 디자인 선택 대기야.
- **자동 검증:** JVM 1173/1173(XML 125, 실패·오류·skip 0), `assembleDebug`, `assembleDebugAndroidTest` 성공. instrumentation 미실행. 최초 제한 실행은 foojay 플러그인 해석 전 네트워크 환경 실패였고 설정·버전 변경 없이 승인된 캐시/네트워크 접근 실행으로 통과했어. 기존 deprecation 경고는 범위 밖이야. 새 구조 검사 2건과 기존 잠금 구조 검사 강화. 임시 소스 사본의 guard 제거·페이지 감시 제거·선택 비우기 변형은 각각 1/2/2건 실패, 정상 사본 5/5 통과. production을 변형하지 않았어. TEST-COVERAGE-MAP 갱신 완료.
- **목업 검증:** 스크립트 문법 검사, 격리 headless Chrome 데스크톱·320dp 그래프 렌더와 DOM의 세 안 공통 데이터 확인. 기존 브라우저 연결 host가 비활성이고 창은 최소화되어 CUA 관찰이 불가능했어. 320dp 그래프 검증은 500px 브라우저 안에서 실제 320dp 프레임으로 확인한 것으로 320px 브라우저 viewport QA와 구분해. 기존 사용자 Chrome 프로필·창 내용은 수정하지 않았어.
- **실기기 설치:** 사용자 명시 승인 후 연결 SM-S936N 한 대 확인, 기존 APK와 SHA-256 인증서 일치 확인, `adb install -r` 1회 Success. 설치본 APK SHA-256 `7840b3d6d7ba5a25ab5b44c0ab17f07a194589d0cadb60be808760ae63923b7f`. 설치 직전/직후 files·databases·shared_prefs 파일 134개 해시 차이 0건, 최초 설치 시각 동일. 비교 자료는 PC 임시 폴더에만 두고 사용자 파일 내용을 문서에 복사하지 않았어. uninstall·초기화·instrumentation·실제 삭제 없음.
- **실기기 QA:** 사용자가 선택 모드 QA ①~⑥ 모두 정상이라고 확인했어: 일반 페이지 전환, 여러 장 선택·개수, 선택 중 잠금·ID 보존, 삭제창 취소, 선택 취소 뒤 전환 복원, 연못 잠금/해제. 표시 명칭·메뉴 잘림·검색 안내·스티커 경로·TalkBack을 포함한 문구 QA 요청에 사용자도 “좋아 확실히 확인했어!”라고 확인했어(별도 미확인 항목을 남기지 않음). 저장 실패 알림은 문자열 검사만 했고 실패를 유발하지 않았어.
- **보존:** Room 19·schema/DAO/Entity·저장/공유/내보내기 무변경. 기억 밀도 계산·렌더링 구간은 시작 HEAD와 문자열 동일 확인. 월별 날짜 위치 무변경. 보호 미추적 파일은 수동 수정·삭제·stage하지 않았고 기존 목업 3개 SHA-256 동일.
- **다음 단계:** 필요한 사용자 QA 확인 완료. 승인된 1단계 범위의 명시적 stage·commit/push·PR·필수 CI를 이어가고 최종 PR/SHA/CI로 병합 승인을 요청해. 종이 질감 선택만으로 앱 적용을 자동 진행하지 않아.

---

# HANDOFF — 125일차 추가: 상단바 56dp 통일 · 엽서 위치 동반 조정 / 자동 검증 통과 · 실기기 QA 통과 · PR #17 병합 대기

2026-11-07, 담당 Claude Code(피코), 수동 표준 모드. 높이 비교 목업(`docs/mockups/detail-topbar-height-day125.html`, 미추적)을 보고 사용자가 56dp를 고른 뒤, 추가 작업지시서로 같은 브랜치·같은 PR #17 반영을 승인받았어. main 병합은 별도 승인 대상이야. 이 절은 commit 전에 작성했어.

- **앱에 달라진 점:**
  - 세부 편집 상단바 64dp → **56dp**: Row 세로 패딩 8 → 4dp. 버튼 터치 칸 48dp·아이콘 24dp·좌우 8dp·버튼 순서·`enabled`·진행 표시·구분선 1dp는 그대로야.
  - 엽서 위치: 콘텐츠 Column 첫 `Spacer` 72 → **64dp**. 상단바(Column)와 콘텐츠(Column)는 같은 Box에 겹쳐 있어서 Spacer가 엽서의 절대 위치를 정해. 구분선 아래 7dp 간격은 그대로야. 엽서 폭(80%)·`postcardPreviewSize`는 높이와 무관하고 꾸미기 좌표는 `positionInRoot` 실측이라 계산식은 안 바꿨어.
  - 세부 편집 상단 스낵바 `padding(top)` 64 → 56dp(101일차 의도 "상단바 바로 아래" 유지).
  - 메인 갤러리 **선택 모드** 상단바: 원래 64dp(세로 패딩 8 + 버튼 48) → 56dp(패딩 4). 기본 상단바(패딩 10/16 + 시계 줄)·검색 바는 별도 Row라 그대로야. 선택 모드 진입 때 그리드가 위로 움직이는 건 기존에도 있던 동작(기본 바가 더 높음)이고, 이동량만 8dp 커졌어.
- **바꾸지 않은 것:** 저장 좌표·출력 엔진·Room 19·초안 구조·갤러리 선택/삭제 로직·B안 구성.
- **작성 시점 Git:** 브랜치 `feat/detail-topbar-b-day125`, 직전 HEAD `0e8d0da`(= PR #17 head), 기준 `main` = `74fff87`. 변경 파일: `DetailScreen.kt`, `GalleryScreen.kt`, 이 문서. 테스트 변화 없음이라 `TEST-COVERAGE-MAP.md` 변경 없음.
- **자동 검증:** `testDebugUnitTest` 1171/1171(XML 124, 실패·오류·skip 0), `assembleDebug`·`assembleDebugAndroidTest` 성공. 높이·Spacer 값을 검사하는 테스트는 없어. instrumentation 미실행.
- **실기기(승인된 `SM-S936N`, 1080×2340, 450dpi):** `adb install -r` 1회, `firstInstallTime`(2026-10-05) 유지, 설치 전후 앱 파일 해시 차이 0건. 설치본 APK SHA-256 `a29e07a4…`.
  - UI 계층 실측: 세부 편집 바 157px = 56dp, 버튼 칸 135px = 48dp, 아이콘 68px = 24dp, 아이콘 중심 = 바 중심, 엽서 윗변 64dp, 구분선↔엽서 7dp, 엽서 폭 275dp(변경 없음). 선택 모드 바 157px = 56dp, '개 선택' 글자 중심 = 바 중심.
  - 사용자 조작 **통과:** 터치감, 앞뒤 전환, 꾸미기 요소 선택·드래그, 뒤로가기, 선택 모드 진입·추가·해제·취소, 삭제 확인 창(취소), 기본 갤러리 바 그대로.
  - 기록 대조: 첫 답변 뒤 기록에 완료 저장·내보내기가 없어 재확인 → 재시도에서 확정 저장(34번 초안 제거, `sticker_states`·`text_sticker_states` 갱신), 내보내기 1장(21:31), 공유 파일 생성(내보내기와 같은 크기) 확인. 공유는 첫 시도(21:28)에도 공유 파일이 있었어. 이로써 앞 절의 '완료 저장 실제 실행 미검증'도 해소됐어.
- **데이터:** 엽서 10개, DB 무결성 ok, user_version 19, 삭제 없음. QA로 바뀐 것: 34번 스티커·글귀 확정 상태(사용자가 끌어 놓고 저장), 공유 캐시 파일 2개, `Pictures/PostcardMemory` 13장(+1). 보호 미추적 5묶음·기존 목업은 건드리지 않았어.
- **미검증·남은 위험:** 글꼴 크게(시스템 글꼴 배율)와 좁은 화면은 실측하지 않았어. 세부 편집 바는 아이콘만이라 글꼴 영향이 없고, 선택 모드 '개 선택'(18sp)은 아주 큰 글꼴에서 48dp를 넘으면 바가 그만큼 높아질 수 있어(잘리지는 않음). 화면 회전은 이번 변경 후 다시 보지 않았어(배치 계산식 무변경). TalkBack 미확인.
- **다음 후보(승인 아님):** PR #17 병합 승인.

---

# HANDOFF — 125일차: 세부 편집 상단바 B안 · 크게 보기 제거 · 내보내기 연타 방지 / 자동 검증 통과 · 실기기 QA 통과 · PR 병합 대기

2026-11-07, 담당 Claude Code(피코), 수동 표준 모드. 읽기 전용 조사 두 건(메뉴 구조, 상단바 치수·의존성) 뒤 UI 개편 작업지시서로 B안 구현·검증·실기기 QA·작업 브랜치 commit·push·PR·CI 확인을 승인받았어. QA 중 사용자 선택으로 내보내기 연타 방지 두 가지(완료 창 바깥 탭 막기, 대기 상태에서만 내보내기 시작)를 더했어. main 병합은 별도 승인 대상이야. 내장 Task 도구로 진행 단계를 표시했어. 이 절은 commit 전에 작성했어. commit SHA·PR 번호·CI 결과는 완료보고로 확인해.

- **앱에 달라진 점(세부 편집 화면):**
  - 상단바: `뒤로 / 빈칸 / 뒤집기 / 저장(디스켓) / 공유 / 파일 내보내기 / ⋮`. 버튼 칸 48dp·아이콘 24dp·바 높이·좌우 8dp 여백은 그대로야. 보이는 제목 '엽서 꾸미기'는 없앴고 접근성용 `paneTitle`로 남겼어.
  - 공유·파일 내보내기는 케밥 메뉴의 실행 블록을 그대로 상단 IconButton으로 옮겼어(뒷면 분기 → 크기 미측정 안내 → `createCurrentFrontOverlaysForExport`, `backExportRequest` true/false, `enabled = controlsEnabled`). 준비 중에는 아이콘 자리에 기존 18dp 진행 표시가 떠.
  - 케밥 메뉴는 `미래편지`(이름만 축약)와 `삭제` 두 개야. 미래편지 발송·삭제 로직은 그대로야.
  - 크게 보기(`isFocusPreviewMode`)를 기능째 지웠어: 상태, 진입·종료 버튼, 배치 분기(80%/96%), 꾸미기 7종 선택 표시·제스처 차단, 조준 취소 조건, 뒷면 읽기 전용, 상하단 숨김, 아이콘 import. 일반 시스템 뒤로가기 `BackHandler`는 조건만 빼고 남겨 항상 `navigateBackAfterPendingStyleSaves`로 가. 탭 이탈·뒷면 전환 때의 조준 취소는 그대로야.
  - 내보내기 연타 방지(QA에서 발견, 사용자 선택): ① 내보내기 '저장 완료' 창만 바깥 탭으로 닫히지 않아(`SaveResultAlertDialog`의 `dismissOnClickOutside`, 기본 true, 뒤로가기 dismiss는 그대로). ② `exportPostcardToGallery`·`exportBackPostcard`가 공유처럼 `ExportState.Idle`일 때만 시작해. 창이 그려지기 직전 틈에 들어온 탭이 새 내보내기를 만들던 경로를 막았어. 모든 결과 상태는 확인 창으로 Idle에 돌아가.
- **바꾸지 않은 것:** 이미지 렌더·꾸미기 조립·파일 저장(`PostcardImageExporter`), 완료 저장·초안·124일차 삭제 게이트, Room 19·schema·저장 형식, 메인 갤러리, 미래편지·삭제 처리.
- **작성 시점 Git:** 브랜치 `feat/detail-topbar-b-day125`, 기준 `main` = `origin/main` = `74fff87`. 변경 파일: `DetailScreen.kt`, `DetailViewModel.kt`, `SaveResultAlertDialog.kt`, 구조 테스트 2개, 이 문서, `TEST-COVERAGE-MAP.md`.
- **자동 검증:** 로컬 `testDebugUnitTest` 1171/1171(XML 124, 실패·오류·skip 0, 신규 3), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과. 공유 버튼 `enabled`를 일부러 망가뜨리면 새 검사가 실패하는 것을 확인하고 해시 일치로 원복했어. instrumentation 미실행. 구조 테스트는 소스 문자열만 검사해서 터치·배치·출력은 실기기 QA가 근거야.
- **실기기 설치(승인된 실사용 기기 `SM-S936N`):** `adb install -r`로 세 번 덮어 설치했어(B안, 바깥 탭 막기, Idle 조건). 서명 인증서가 같고 매번 `firstInstallTime`(2026-10-05) 유지, 설치 전후 앱 파일 해시 차이 0건. 최종 설치본 APK SHA-256 `f0469f08…`. uninstall·데이터 초기화·instrumentation 없음. 두 번째 QA 전에 기기 로그 버퍼를 한 번 비웠어(`logcat -c`, 앱 데이터 무관).
- **실기기 QA(사용자 터치, 답변을 기기 파일·로그와 대조):**
  - 상단바 모양·순서·디스켓 아이콘·케밥 2항목·크게 보기 없음·겹침/잘림 없음, 뒤로가기·뒤집기, 사진 스티커 조준 중 뒤로가기(조준만 취소), 화면 회전 **통과**(사용자 관찰).
  - 출력 동일성 **통과:** 34번 엽서의 앞면(`675663b1…`)·뒷면(`6c6decec…`) 갤러리 내보내기가 설치 전 124일차 빌드 결과와 바이트 단위로 같아. 공유 파일도 같은 바이트야.
  - 공유 **통과(재확인):** 첫 답변 "정상"은 기록상 앞면 공유 파일과 공유 앱 선택창 실행이 없어서 인정하지 않았고, 재확인에서 앞·뒷면 모두 선택창 실행(로그)과 공유 파일 생성을 확인했어.
  - 연타 **통과(3차):** 1차 빌드에서 3장, 바깥 탭 막기 뒤 2장이 생겨 위 두 수정을 했고, 최종 빌드에서 앞·뒤 연타가 정확히 1장씩만 만들었어.
  - 완료 저장(디스켓) 실제 저장은 QA에서 누르지 않았어 — 아이콘만 바뀌었고 호출은 같아. **미검증.**
- **데이터:** 엽서 10개(14·19·20·21·23·29·31·32·33·34번) 그대로, DB 무결성 ok, user_version 19. 초안 7개·확정 꾸미기 파일·스티커·사진 해시 동일. QA로 바뀐 것: 34번 `stampPhotoOffsetX/Y`(사용자가 사진을 끌었음, 그대로 두기로 함), DB 보조 파일, 실행 기록 파일, 공유 캐시(11월 5일 공유 파일 15개는 기존 24시간 정리로 삭제, 새 공유 파일 3개), `Pictures/PostcardMemory`에 QA 내보내기 12장. 보호 미추적 5묶음과 `docs/mockups/`는 건드리지 않았어.
- **124일차 최종 상태(정합성 보정):** PR #16은 2026-11-06 Merge commit `74fff87`로 병합됐고 main CI run `42200557116`은 `verified-merge`로 성공했어. 작업 브랜치는 원격에 없어. 아래 124일차 제목의 "병합 대기"는 작성 당시 상태야.
- **미검증·남은 위험:** 완료 저장 실제 실행(위). TalkBack으로 `paneTitle`·버튼 설명 낭독은 확인하지 않았어. 360dp 같은 좁은 화면은 실측하지 않았어(계산상 고정 폭 304dp, 버튼 겹침 없음). 진행 표시는 내보내기가 1초 안팎이라 눈으로 따로 확인하지 않았어.
- **다음 후보(승인 아님):** 이 PR의 병합 승인. 메인 갤러리의 마지막 완료 저장본 내보내기는 별도 과제.

---

# HANDOFF — 124일차: 삭제 후 초안 재생성 차단 · 슬라이더 옛 값 저장 수정 / 자동 검증 통과 · 실기기 QA 완료(C 미재현) · PR #16 병합 대기

2026-11-06, 담당 Claude Code(피코), 수동 표준 모드. 통합 작업지시서와 후속 작업지시서로 조사·제한적 수정·검증·작업 브랜치 commit·push·PR·CI 확인을, 최종 안전 감사 뒤 보완 지시로 삭제 취소 회귀 수정과 기존 PR #16 반영을, 실기기 QA 작업지시서로 ADB 점검·`adb install -r`·사용자 터치 QA를, 병합 전 문서 정합성 지시로 이 문서 정정을 승인받았어. main 병합은 아직 승인되지 않았어. 내장 Task 도구로 진행 단계를 표시했어. 이 절은 문서 정정 commit 전에 작성했어. 그 commit의 SHA와 CI, 병합 결과는 완료보고로 확인해.

- **구현 상태:** 삭제 후 자동저장으로 초안이 다시 생기는 위험과 슬라이더 옛 값 저장 오류를 고쳤어. 최종 감사에서 찾은 삭제 취소 시 편집 손실 회귀도 추가로 보완했어.
- **작성 시점 Git:** 브랜치 `fix/post-delete-draft-guard-day124`, 코드 마지막 commit `d706a9b`, 기준 `main` = `origin/main` = `39c4aff`. PR #16 OPEN, main 병합 대기. 문서 정정 commit은 코드와 테스트를 바꾸지 않아.
- **Gradle 중단과 재개:** 첫 실행은 `kspDebugKotlin` 단계에서 멈췄어. Claude Code의 메모리 정리 기능이 세션 유휴 중 백그라운드 명령을 종료했다는 시스템 알림이 있었고, 로그에는 JVM 메모리 오류·컴파일 오류가 없고 Windows 메모리 부족 이벤트(2004)도 없었어. 코드 실패가 아니야. 재실행은 설정 변경 없이 `--max-workers=1 --no-parallel`로 앞에서 실행해 한 번에 성공했어.
- **자동 검증:** 로컬 `testDebugUnitTest` 1168/1168(XML 124, 실패·오류·skip 0, 124일차 신규 32), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과, Room 19·schema 파일 무변경. 회귀 보완 뒤 코드를 일부러 망가뜨린 21가지 변형 모두 테스트 실패로 잡힌 뒤 해시 일치로 원복(보완 전 15가지 포함, TEST-COVERAGE-MAP 124일차 절). instrumentation 미실행. PR CI는 코드 commit `d706a9b` 기준 run `42193445303` 성공(JVM·Debug APK·androidTest 컴파일 단계 실행). 문서 정정 commit의 새 HEAD 결과는 완료보고로 확인해.
- **삭제 취소 회귀(최종 감사에서 발견, 해결):**
  - 원인: 첫 수정이 삭제 시작 때 자동저장 예약을 취소하고 삭제를 `viewModelScope`에서 실행했어. 삭제가 약 2.7초 넘게 늦어지는 중에 시스템 뒤로가기로 화면이 닫히면 DB 삭제 전에 취소돼 엽서는 남고 900ms 안의 마지막 편집은 사라졌어. 옛 코드에는 없던 이 PR의 회귀야. 처음에 "드물어서 수용"이라고 판단한 건 틀렸고 철회했어. 일어나기 어려운 조건이지만 편집이 사라지므로 고쳤어.
  - 수정: 삭제를 `exitSaveScope`에서 메인 스레드로 끝까지 실행해. `exitSaveScope`는 앱 수명 scope라 화면이 닫혀도 취소되지 않아. 메인 스레드로 두어 상태 접근은 예전 경로와 같고 `draftAutosaveJob`도 다른 스레드에서 건드리지 않아.
  - 결과별 동작: 행 삭제 성공이면 초안 없음·문 닫힘. DB 실패면 문을 연 뒤 예약 없이 그 자리에서 저장하므로 화면이 닫혔어도 편집이 남아. 예상 밖 예외·내부 취소면 행 삭제 여부를 알 수 없어 저장하지 않고 문을 닫아 둔 채 오류를 띄워. 재시도는 DB 삭제와 파일 정리를 다시 실행해도 안전해. 이 판단은 `DraftDeletionGate.deleteThenRecoverDraft`에 있어.
  - 경합 확인: 중복 삭제는 `Deleting` 검사와 상태 변경이 모두 메인 스레드에서 일어나고, 상태는 복구가 끝난 뒤에야 바뀌어 삭제 Job이 겹치지 않아. 재진입은 삭제 중 시스템 뒤로가기를 무시해 막았어(상단 뒤로 버튼은 이미 막혀 있었어). 이 변경으로 삭제 완료 복귀와 겹쳐 화면이 두 번 닫히던 기존 위험도 줄어. 자동저장 Job이 복구와 겹쳐도 같은 게이트와 리비전 검사를 지나.
- **123일차 최종 상태:** PR #15는 `39c4aff`로 병합됐어(Git 이력으로 확인). 아래 123일차 제목의 "병합 대기"는 작성 당시 상태야.
- **A. 삭제 후 초안 재생성(실행 가능한 위험, 실행 재현 미완료):**
  - 삭제가 자동저장을 취소하지 않았고, 초안 저장과 파일 정리가 같은 잠금을 쓰지 않았어. 900ms 자동저장, `ON_STOP` flush, 뒤로가기의 `exitSaveScope` flush 모두 삭제 뒤 초안·폴더를 다시 만들 수 있어. `exitSaveScope`는 ViewModel이 사라져도 취소되지 않아.
  - 대부분의 경로는 마지막 편집 뒤 900ms 안에 삭제를 확정해야 해서 드물어. 살아 있는 엽서를 손상시키는 경로는 찾지 못했어. 엽서 id는 `AUTOINCREMENT`라 재사용되지 않아 잔여 초안이 새 엽서에 복원되지도 않아. 15·16번의 원인은 여전히 미확정이야.
  - 수정: `DraftDeletionGate`(새 파일)가 초안 저장과 삭제를 기존 `draftSaveMutex`로 줄 세우고, 삭제 중·삭제 후 저장을 건너뛰어. DB 삭제 실패 시 문을 다시 열고 디스크에 없는 편집을 바로 저장해.
- **B. 스타일 저장 11쌍:** 함수 구조는 입력 범위·필드만 다르고 같아. 전체 공통화는 하지 않았어.
  - 높음(수정): 슬라이더 3곳(우표·폴라로이드 크기, 블러). `EditorPercentSlider`가 지난 드래그 값을 저장해서 "드래그 → 되돌리기 → 썸 근처 탭"이면 옛 값이 현재 값을 덮어써. Material3 1.4.0 소스로 콜백 동작을 확인했고, 실행 재현은 안 했어. 수정은 공용 슬라이더 판정 함수 하나야.
  - 중간(미수정): 11쌍 공통으로 미리보기가 먼저 값을 바꿔서, 슬라이더·제스처 경로의 실패 복원이 아무 일도 안 해. DB 쓰기가 실패하면 오류 안내는 뜨지만 화면은 새 값, Room은 옛 값으로 남고 재진입 때 옛 값이 돼. 되돌리기·다시하기 경로의 복원은 동작해. 고치려면 11쌍을 함께 바꿔야 해서 보고만 해.
  - 낮음(미수정): 저장 직후 재확인이 드래그 중인 값을 잠깐 되돌릴 수 있어(다음 입력·최종 저장으로 복구). 값 변화 없는 탭도 되돌리기 기록을 하나 남겨.
  - 테스트 공백: 11쌍의 실제 저장 함수를 실행하는 테스트는 없어. `StyleSaveRaceTest`·`DetailScreenExitSave*`는 가짜 모형이고, `StyleSaveRaceTest`의 복원 테스트는 미리보기 없이 저장해 실제 호출 순서와 달라. 이탈 시 기다림은 `PendingStyleSaveCoverageStructureTest`가 구조로만 보호해.
- **미검증·남은 위험:** 삭제 경합의 실제 기기 타이밍과 삭제 실패 시 복구 경로는 실기기에서 검증하지 않았어(DB 지연·손상을 일부러 만들지 않음). 이 부분의 근거는 자동 테스트와 코드 검토야. 실제 ViewModel 실행과 Android 생명주기 경합은 JVM에서도 검증할 수 없어. `exitSaveScope` 연결과 뒤로가기 무시는 구조 테스트로만 고정했고, 복구 순서는 분리한 범위 두 개로 실행했어. 슬라이더는 폴라로이드 크기만 터치로 확인했고, 블러와 우표형 크기는 만져 보지 않았어. 옛 빌드와의 비교도 하지 않았어. 남은 위험: (낮음) 삭제가 멈추면 삭제 중에는 뒤로 나갈 수 없어(홈으로는 나갈 수 있어). (낮음) 화면이 이미 닫힌 뒤 DB 삭제가 실패하면 안내 없이 엽서가 갤러리에 남아. (매우 낮음) 최근 앱에서 지우는 등 화면이 닫히고 프로세스가 살아 있는 채 같은 엽서로 들어오면 새 ViewModel은 게이트가 따로라 삭제와 겹칠 수 있어. (기존) 삭제 도중 프로세스가 죽으면 행 삭제 뒤 파일이 고아로 남을 수 있어. 삭제 위험과 슬라이더 결함은 실제 앱에서 재현하지 않았어. 게이트 밖 경로(갤러리 삭제와 2초를 넘긴 늦은 flush, 진행 중인 스티커 원본 복사)는 실행 재현 없이 낮음으로 판단했어.
- **실기기 설치(승인된 실사용 기기 `SM-S936N`):** `d706a9b` 빌드를 `adb install -r`로 설치했어. 기기와 로컬 APK의 SHA-256이 같아(`2a52f2c9…`). `firstInstallTime`은 그대로이고, 설치 전후 앱 파일 131개와 폴더의 차이는 0건이야. instrumentation은 실행하지 않았어.
- **실기기 QA(사용자 터치, 답변을 DB·파일과 대조):** 일반 동작 확인이고, 삭제 경합을 기기에서 직접 검증한 게 아니야.
  - A 슬라이더 **통과:** 폴라로이드 크기를 드래그하고 실행 취소한 뒤 손잡이를 탭해도, 재진입 뒤에도 처음 값이야. DB에서도 35번 `POLAROID`, 크기 1.0을 확인했어.
  - B 삭제·초안 정리 **통과:** 39번의 초안 파일과 폴더가 18:54:55에 생겼고 삭제 뒤 18:55:07에 사라졌어. 관찰을 끝낼 때까지 다시 생기지 않았고 최종 점검에도 없었어. 갤러리 복귀도 정상이야. 첫 재확인 답변은 새 엽서 흔적이 없어 근거에서 뺐고, 다시 실행한 결과만 썼어.
  - C 삭제 중 시스템 뒤로가기 **미재현:** 삭제 확정과 동시에 뒤로가기를 시도했고 갤러리 복귀가 정상이었어. 빈 화면과 멈춤도 없었고 파일도 남지 않았어. 삭제가 매우 빨라 입력이 삭제 중에 처리됐는지 확인하지 못해서 통과로 기록하지 않아.
  - D 저장 회귀 **통과:** 초안 복원, 재진입, 완료 저장, 다른 엽서 저장이 정상이야. 36번 도장 2개와 저장 뒤 초안 제거를 파일로 확인했어.
  - 앱 크래시 기록은 마지막 점검까지 없어. ANR은 중간 점검까지 기록이 없었고, 마지막 재확인 뒤에는 다시 보지 않았어.
- **데이터:** Room 19·Migration·저장 형식 무변경, DB 무결성 ok. 기존 엽서 10개(14·19·20·21·23·29·31·32·33·34번)의 행 값이 설치 전과 같아. 미저장 초안 7개, 초안 누끼, 스티커 통, 31번 확정 꾸미기 파일, 기존 사진의 해시도 같아. 설치 전과 달라진 파일은 DB 파일, 방문 기록 2개, `profileInstalled`뿐이야. 보호 미추적 5묶음과 기존 브랜치·worktree는 건드리지 않았어.
- **QA가 기기에 남긴 것:** 엽서 35~39번을 만들었고 모두 삭제됐어. 35·36번은 사용자가 직접 지웠어. 번호가 다시 쓰이지 않아 다음 엽서는 40번이야. 설치본은 `d706a9b` 빌드 그대로야.
- **다음 후보(승인 아님):** PR #16 새 HEAD의 병합 승인. 실패 복원 정리는 별도 판단.

---

# HANDOFF — 123일차: 공유·갤러리 앞면 오버레이 조립 통합 / 실기기 QA 통과 · 병합 대기

2026-11-05, 담당 Claude Code(피코), 수동 표준 모드. 1차 지시서로 조사·구현·자동 검증·commit·push·PR·PR CI 확인을, 2차 지시서로 실기기 QA(`adb install -r` 포함)를, 3차 지시서로 엽서 15·16번 원인 조사(읽기 전용, 기기 읽기는 별도 승인)를, 4차 지시서로 이 HANDOFF 정정 commit·push를 승인받았어. 병합·main 동기화·브랜치 정리는 승인되지 않았어. 내장 Task 도구로 진행 단계를 표시했어. 이 절은 정정 commit 전에 작성했어. 최종 SHA와 CI 결과는 완료보고로 확인해.

- **작성 시점 Git:** `refactor/export-overlay-assembly-day123`(기준 `main` = `origin/main` = `ac57558`). 지시서 기준 `99846a2`와의 차이는 `docs/ai/HANDOFF.md`뿐이야(PR #14). 122일차 HANDOFF는 PR #14로 이미 정정돼 있어 다시 고치지 않았어. 보호 미추적 5묶음·기존 브랜치 7개·`head-baseline-worktree`는 건드리지 않았어.
- **확인된 사실(코드 조사):**
  - 픽셀을 그리는 `createPostcardBitmap`은 원래 공유와 갤러리 저장이 함께 쓰는 하나였어. 지시서의 "꾸미기 이미지 합성 중복"은 픽셀 쪽이 아니라 그 앞단에 있었어.
  - A(같은 책임, 통합): 화면의 오버레이 5종 조립(두 메뉴 처리 코드의 차이는 호출 함수와 뒷면 플래그뿐), ViewModel의 목록 전달, Exporter의 이미지 생성·실패 처리·해제.
  - B(목적은 같고 구현이 다름, 유지): 파일 쓰기(`saveBitmapToGallery`는 MediaStore, `saveBitmapForSharing`은 캐시 파일). 포맷은 둘 다 PNG 100이지만 쓰는 곳과 실패 정리가 달라 합치지 않았어.
  - C(의도적으로 다름, 유지): 갤러리의 파일명·`Pictures/PostcardMemory`·`IS_PENDING`, 공유의 `cache/shared_postcards`·고유 파일명·보관 정책(24시간·20개), ViewModel의 `ExportState`/`ShareState`·중복 실행 조건·오류 문구, 뒷면 내보내기 경로.
  - 해상도(2048)와 레이어 순서(바탕 → 테이프 → 사진 스티커 → 도장 → 글 → 낙서 → 라벨)는 원래 두 경로가 같아.
  - 기존 파라미터의 `= emptyList()` 기본값 때문에 한쪽에서 한 종류를 빠뜨려도 컴파일이 됐어(실제 누락은 없었어, 코드상 위험).
- **구현:**
  - `PostcardImageExporter`: `FrontOverlays`(5종 묶음, 기본값 없음)와 `renderFrontThenOutput`·`renderThenOutput`을 추가했어. `exportToGallery`·`exportForSharing`은 각자 출력 함수만 고르고 나머지는 공통이야.
  - `DetailScreen.kt`: `createFrontOverlaysForExport`(순수 함수)와 현재 화면 값을 넘기는 람다 하나를 추가하고, 두 메뉴가 그걸 부르게 했어. 개별 조립 함수 5개와 종류별 규칙은 그대로야. 메뉴의 뒷면 분기·미측정 안내는 각 메뉴에 그대로 뒀어.
  - `DetailViewModel`: `sharePostcard`·`exportPostcardToGallery`의 이름은 유지하고 **파라미터만 5개 목록 → `overlays` 하나로 바꿨어**(호출부는 `DetailScreen` 두 곳뿐). `PostcardImageExporter.exportToGallery`·`exportForSharing`의 파라미터도 같은 방식으로 바꿨고 기본값은 없앴어. 낙서는 지금처럼 IO 블록 안에서 읽어.
  - `createPostcardBitmap`부터 파일 끝까지는 변경 전후 SHA-256이 같아(`draw*`·`saveBitmapToGallery` 포함). `saveBitmapForSharing`·`cleanupOldShareFiles`도 diff에 없어. Room 19·저장 형식·경로·이미지 자산·의존성·Gradle 무변경.
  - 줄 수: `DetailScreen` 7265→7236, `DetailViewModel` 4990→4974, `PostcardImageExporter` 1977→1992, 합계 −30. 크게 줄진 않았고, 달라진 건 조립 진입점이 하나가 되고 한 종류를 빠뜨리면 컴파일 오류가 난다는 점이야.
- **Bitmap·임시 파일:** 이미지 생성은 내보내기 1회당 1장으로 그대로이고 중간 복사를 추가하지 않았어. 해제 조건과 실패 시 공유 파일 삭제도 그대로야. 취소 예외를 `runCatching`이 실패로 돌려주는 기존 동작도 바꾸지 않았어.
- **검증:** 로컬 `testDebugUnitTest` 1136/1136(XML 122, 실패·오류·skip 0, 신규 30 — TEST-COVERAGE-MAP 123일차 절), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과. 코드를 일부러 망가뜨린 15가지 변형 모두 테스트 실패로 잡힌 뒤 해시 일치로 원복. 첫 변형 실행은 새 테스트 입력값 오류로 모든 회차가 실패해 무효 처리했고, 입력값을 고친 뒤 변형 없는 상태 통과를 확인하고 다시 돌렸어. instrumentation 미실행.
- **PR CI(HANDOFF 정정 전 head `2c8e630`):** run `42031235575`, `mode=full`, `build-and-test` 성공.
- **실기기 QA: 통과(승인된 실사용 기기 `SM-S936N`).** 공유·갤러리 출력이 변경 전후로 같아.
  - 절차: 변경 전 설치본에 새 코드가 없고 122일차 코드가 있는 걸 확인 → 새 QA 엽서로 기준 이미지 확보 → `adb install -r`로 `2c8e630` 빌드 설치(APK SHA-256 `25063d8b…` 일치, `firstInstallTime` 유지) → 같은 엽서를 다시 내보내 비교.
  - 대상: 32번(꾸미기 없음), 33번(7종 전부), 34번(도장이 가장자리 밖으로 나감). 2048×2048.
  - 결과: 3장 × 공유·갤러리 6쌍의 파일 바이트·디코딩 픽셀·PNG 메타데이터가 모두 같아. 달라진 건 파일명의 시간값과 UUID뿐이야. 변경 후 반복 내보내기(공유 12회, 갤러리 7회) 19장도 SHA-256이 기준과 같아. 크래시·ANR 0. 사용자도 앱 동작과 공유 화면이 정상이라고 확인했어.
  - 미추적 PNG 3개: 전후 APK에 같은 내용으로 들어 있고 소스 참조가 없어 영향 없어. 전후 APK에서 달라진 항목은 `classes4.dex`·`classes7.dex`뿐이야.
- **미검증·남은 위험:**
  - 이미지 생성 실패 처리는 기기에서 실행하지 않았어(사용자 엽서로 실험하지 않음, JVM 테스트만). 실제 `recycle` 실행도 기기에서 관찰하지 않았어.
  - 내보내기 메모리 사용량은 측정하지 않았어.
  - 사진 스티커의 조립 결과값은 JVM에서 Uri를 만들 수 없어 구조 테스트만 있어. QA 33번 출력으로만 간접 확인했어.
  - 글꼴을 바꾼 글 스티커, 사진 테이프는 이번 QA 엽서에서 따로 확인하지 않았어. 이번에 고친 코드 영역은 아니야.
  - 스티커를 엽서 밖으로 걸치는 건 앱에서 불가능해(사용자 확인). 가장자리 잘림은 도장으로 확인했어.
  - instrumentation은 미실행이야.
  - (낮음) 두 메뉴의 뒷면 분기·미측정 안내 코드는 여전히 두 벌이야. 역할을 합치지 말라는 지시에 따라 구조 테스트로만 고정했어.
  - (낮음) `createFrontOverlaysForExport`는 같은 타입 파라미터가 많아 이름 붙은 인자와 테스트로만 뒤바뀜을 막아.
  - 121일차 저장 무결성 잔여 위험, 테스트 엽서 31번 잔류는 그대로야(범위 밖).
- **사용자 데이터:**
  - 변화 없음(기기 파일 해시): 초안 7개(14·15·16·19·20·21·23), 초안 누끼, 31번 상태 파일, 스티커 통까지 보호 파일 24개와 기존 엽서 사진 9개. 앱 삭제·초기화·데이터 정리는 없었어. 보호 미추적 5묶음 미접촉·미stage.
  - 설치 전후: 설치 직전과 설치 직후의 앱 파일 131개 해시가 같아. 앱을 다시 실행한 뒤에는 DB 보조 파일과 앱 내부 기록 파일 4개만 바뀌었어.
  - DB: Room 19, 무결성 `ok`, 기존 행 7개 확인. QA 전 DB 사본이 없어 기존 행 내용을 행 단위로 비교하지는 못했어.
  - QA로 생겨 **기기에 남아 있는 것(지우지 않음):** 엽서 32·33·34번(DB 행, 사진 3개, 상태 파일, 스티커 파일), 갤러리 PNG 10장, 공유 캐시 PNG 15장(기존 보관 정책으로 앱이 나중에 정리할 수 있어). DB 파일과 방문 기록·앱 내부 기록 파일도 바뀌었어. 설치본은 `2c8e630` 빌드 그대로야.
- **엽서 15·16번 고립 초안 조사(읽기 전용, 복구·삭제·코드 수정 없음):**
  - 확인된 상태: 두 엽서는 DB 행, 기본 사진, 확정 상태 파일이 없고 초안 파일과 빈 초안 누끼 폴더만 있어. 현재 앱에는 이 초안으로 들어가는 화면이 없어. 사진이 QA 전 해시 목록에도 없어서 이번 QA가 지운 게 아니야. 다만 QA 전 DB 사본이 없어 행이 사라진 시점은 직접 입증하지 못했어.
  - 초안 내용: 둘 다 형식 버전 1이야. 15번은 2026-07-23 13:34:21(KST)에 마지막 저장됐고 꾸미기가 0개야. 16번은 같은 날 13:34:18에 마지막 저장됐고 도장 2개(`CIRCLE_POSTMARK`, `WAVE_CANCEL`)만 있어. 해시는 QA 전후 동일해.
  - 복구 범위: 16번에서 읽어낼 수 있는 건 도장 2개의 정보뿐이야. 사진·문구·날짜는 초안에 없어서 엽서 자체는 되살릴 수 없어.
  - 행 없는 다른 잔여물: 초안 누끼 빈 폴더 18·22번(22번 시각 2026-10-18), 옛 `sticker_states`·`seal_states` 등 4~10번대 상태 파일.
  - 원인 후보 **B(유력, 미확정):** 상세 화면 삭제 후 늦은 초안 쓰기. 삭제가 초안 자동저장을 취소하지 않고, `1db774e`(2026-10-30) 전에는 `ON_STOP` flush가 편집이 없어도 초안을 다시 썼어. 초안 쓰기는 폴더부터 만들기 때문에 빈 폴더 18·22번도 설명돼. 반대 근거: B라면 15·16번을 3초 간격으로 지운 셈이고, 24~28·30번에는 잔여 파일이 없어. 삭제 후 flush가 실제로 도는지는 재현하지 않았어.
  - 원인 후보 **A(약함, 배제 못 함):** `7df5a56`(2026-07-23 12:52) 전 갤러리 삭제는 사진과 행만 지웠어. 마지막 저장이 13:34라, A가 맞으려면 커밋 후 42분 넘게 기기에 옛 빌드가 남아 있었어야 해. 18·22번도 설명하지 못해.
  - 미확인: 실제 삭제 시점과 화면, 당시 설치 빌드. 이 기록은 기기에 없어서 추가 읽기로도 확정하기 어려워.
- **발견한 코드 위험(후속 개선 후보, 수정 안 함):** 지금 코드도 `DetailViewModel.deletePostcard()`가 `draftAutosaveJob`을 취소하지 않고, 삭제 후 초안 쓰기를 막는 장치가 없어. 삭제 직전에 저장 안 된 편집이 있으면 900ms 자동저장이나 `flushDraftNow()`가 지운 엽서의 초안·폴더를 다시 만들 수 있어. 코드를 읽어 판단한 것이고 실행으로 확인하지는 않았어. 삭제된 엽서의 잔여 파일 문제이고, 살아 있는 엽서를 손상시키는 경로는 찾지 못했어.
- **다음 후보(승인 아님):** PR #15 병합 승인, 상세 삭제 후 초안 쓰기 차단(실패하는 테스트로 확인 후 수정), 15·16번 잔여 파일 처리 결정, 미리보기 꾸미기 층 분리(라벨부터), 스타일 저장 11쌍 공통화.

---

# HANDOFF — 122일차: 꾸미기 5종 되돌리기 기록 통합 / 실기기 QA 통과 · PR #13 병합 · main CI 성공

2026-11-04, 담당 Claude Code(피코), 수동 표준 모드. 1차 지시서로 조사·구현·검증·commit·push·PR·CI 확인을, 2차 지시서로 실기기 QA(`adb install -r` 포함)·병합·main CI 확인·마감을 승인받았어. 내장 Task 도구로 진행 단계를 표시했어. 이 절은 병합 전에 작성한 뒤, 3차 지시로 최종 결과에 맞게 정정했어.

- **최종 Git:**
  - PR #13 MERGED. 작업 commit `56175636c3ac16ea603e91e6c0b71bc126657ccd`(기준 `0c54b14`, 변경 파일 7개), Merge SHA `99846a215fd81fdd2a7d0ed9bb850dfca8304b24`.
  - 정정 작성 시점 `main` = `origin/main` = `99846a2`, Ahead/Behind 0/0. 작업 브랜치 `refactor/decoration-edit-history-day122`는 정리 조건을 확인한 뒤 로컬·원격 모두 강제 없이 삭제했어.
  - 보호 미추적 5묶음·기존 브랜치 7개·`head-baseline-worktree`는 유지했어. 지시서 기준 `d8fb621`과 작업 기준 `0c54b14`의 차이는 `docs/ai/HANDOFF.md` 33줄뿐이야(PR #12).
  - 이 정정은 사용자 지시로 별도 문서 PR에 담아 반영했어. PR 번호·SHA는 완료보고로 확인해.
- **확인된 사실(코드 조사):**
  - 5종의 기록 규칙은 같아: 상한 50, 넘치면 가장 오래된 기록 버림, 새 기록은 다시하기를 비움, 빈 기록의 되돌리기·다시하기는 아무 일도 안 함(자동저장도 없음), 되돌리기·다시하기만 자동저장 예약, 기록·초기화는 예약 안 함, 다시하기 쪽은 상한 검사 없음.
  - 차이는 둘이야. 낙서 스냅샷은 선택 id가 없어. 마스킹테이프만 사진 파일 정리(sweep)를 부르고 참조 판정에 기록을 읽어(기록 넘침·되돌리기·다시하기·초기화 시점).
  - 되돌리기·다시하기 기록의 합은 상한을 넘지 않아서, 넘침 시점에 다시하기는 항상 비어 있어. 그래서 옛 코드의 "다시하기를 비우기 전 sweep"과 새 코드의 "비운 뒤 sweep"은 sweep이 보는 참조가 같아(무작위 비교 테스트로 전제 확인).
  - 항목 5종은 모두 val 필드이고, 소스 호출부는 목록을 새로 만들어 넣기만 해. 스냅샷이 참조를 공유해도 과거 기록이 바뀌지 않아서 복사를 추가하지 않았어.
- **구현:**
  - 새 `ui/detail/DecorationEditHistory.kt`(Android·Room·파일 의존 없음): `record`(밀려남 여부 반환)·`undo`·`redo`·`clear`·`canUndo`·`canRedo`·`retainedSnapshots`.
  - `DetailViewModel`: 5종의 스택 두 개를 이 클래스로 교체하고, 종류별 `currentXSnapshot`·`applyXSnapshot`만 추가했어. `record…SnapshotForUndo`·`undo…Change`·`redo…Change`·`canUndo…`·`canRedo…`·`clear…History`·`update…HistoryAvailability` 이름·호출 순서는 그대로야. 상한 상수 5개는 테스트가 읽도록 `private` → `internal`로만 바꿨어(값 불변).
  - `DetailScreen.kt`·사진 스티커 기록·사진 위치·크기 기록·저장·초안·파일 정리 정책·Room 19·저장 형식 무변경.
  - 줄 수는 크게 줄지 않았어(`DetailViewModel` 5064→4990, 새 클래스 77줄). 달라진 건 기록 규칙이 한 곳으로 모여 직접 실행해 테스트할 수 있게 된 거야. `DetailViewModel`의 스택 언급은 109→34곳(남은 건 범위 밖 2종)이야.
- **검증:** 로컬 `testDebugUnitTest` 1106/1106(XML 119, 실패·오류·skip 0, 신규 44 — TEST-COVERAGE-MAP 122일차 절), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과, `DetailViewModel`의 공개 `fun`·`val` 선언 변경 전후 차이 없음. 코드를 일부러 망가뜨린 11가지 변형 모두 테스트 실패로 잡힌 뒤 해시 일치로 원복. instrumentation 미실행.
- **CI:**
  - PR CI run 41815051500: 성공, `mode=full`로 JVM 테스트·APK·androidTest 컴파일 3단계 실제 실행.
  - 병합 후 main CI run 41817585489: 성공, `mode=verified-merge`. 체크아웃과 검증 범위 판정만 실행했고 **JVM 테스트·APK·androidTest 컴파일은 main CI에서 재실행하지 않았어.** 생략 근거는 병합 tree와 PR head tree의 일치(`f056e5e`)야.
- **실기기 QA(SM-S936N, 테스트 엽서 31번):** 자동 검증이 실제 ViewModel을 실행하지 않아서 사용자가 직접 터치로 확인했고, 파일 상태는 에이전트가 읽기 전용으로 대조했어.
  - 통과: 5종 되돌리기·다시하기(연속 실행, 되돌린 뒤 새 편집, 선택 복원), 앱 완전 종료 후 초안 복원·재진입 시 버튼 비활성, 완료 저장 후 기록 초기화·버튼 비활성·재진입 내용 유지, 사진 테이프 삭제·되돌리기·다시하기.
  - 파일 대조 통과: 사진 테이프를 지운 뒤 초안 참조는 사라지고 기록이 있는 동안 사진 파일은 유지, 완료 저장 후 그 사진 파일과 31번 초안 삭제.
  - 미검증: 실제 기기에서 기록 상한 50개를 넘기는 조작(JVM으로만 검증).
- **사용자 데이터:** 설치 전 앱 전용 파일 103개의 기준 해시와 대조했어.
  - 초안 7개(16·19 포함)와 초안 누끼 6개는 해시 동일, 31번 외 엽서 상태 파일과 저장 이미지(`files/postcards`) 변화 없음.
  - `firstInstallTime` 유지, 크래시 기록 없음.
  - 바뀐 것은 31번 상태 파일, DB 파일(해시 변경), 방문 기록, 앱 프로필 파일이야.
- **작업 중 있었던 일:**
  - 스크린샷을 받다가 기기 공용 저장소 `Download`에 임시 파일 `.__tmp`를 만들었어. 승인된 절차에 없던 쓰기였고, 방금 만든 PNG임을 확인한 뒤 PC로 옮기고 그 파일 하나만 지웠어(삭제 확인). 앱 데이터 영향은 없어.
  - 사진 테이프 QA에서 사용자 응답 뒤에도 초안에 지운 테이프가 남아 있어 멈추고 확인했어. 화면에도 테이프가 있어 초안과 일치했고 마지막 다시하기가 적용되지 않은 상태였어. 다시 누른 뒤 정상 확인했고, 앱 결함은 아니야.
  - GitHub 장애 중 push가 세 번 거부로 표시됐지만 세 번째 뒤 원격 브랜치가 작업 commit을 가리켰어. force push 없이 원격 SHA와 파일을 확인했어.
  - 테이프 전환 뒤 로컬 테스트 한 번이 52분 걸렸어(성공). 원인은 확인하지 못했어.
- **미검증·남은 위험(해결 아님):**
  - 121일차 저장 무결성 잔여 위험(교체 도중 일부 교체, fsync 미보장, 초안 누끼 제자리 복사)은 그대로야. '원래대로' 실기기 확인도 하지 않았어.
  - DB는 기기에 `sqlite3`가 없어 행 단위로 비교하지 않았어. 파일 해시 변경이 앱 실행·완료 저장 때문이라는 건 추정이야.
  - 테스트 엽서 31번에 QA 꾸미기(테이프·라벨·낙서)가 확정돼 남아 있어. 정리하려면 별도 승인이 필요해.
  - 기기에는 QA용 debug APK(작업 commit 코드, 19:44 설치)가 설치된 채야. 마지막 확인 뒤 기기 연결이 끊겨 현재 상태는 다시 실측해야 해.
  - 로컬 미추적 PNG 3개(`postcard_paper_fiber_tile`·`round_head`·`sheep_ranch_sheep`)가 QA 빌드 리소스에 포함됐어(APK에서 확인). 저장소와 CI 빌드에는 없는 파일이야.
  - (낮음) ViewModel 연결의 자동 보호는 구조 검사와 replica뿐이야. 낙서 자동저장·테이프 정리·도장 선택 복원 같은 연결 누락은 구조 테스트에만 잡혀.
  - (낮음) 항목에 var가 생기는 건 테스트가 잡지만, 목록을 제자리에서 고치는 코드가 새로 생기는 건 잡지 못해.
- **다음 후보(승인 아님, 구현 승인되지 않음):** 123일차 공유·갤러리 내보내기 오버레이 통합. 그 밖에 테스트 엽서 31번 정리, `fix/save-integrity-day121` 브랜치 정리 여부.

---

# HANDOFF — 121일차 후속: PR #11 병합 마감 · 전체 코드 구조 진단(읽기 전용) / 122일차 리팩터링 후보

2026-11-03, 담당 Claude Code(피코), 수동 표준 모드. 2차 작업 = PR #11 병합 승인, 3차 작업 = 읽기 전용 구조 진단(코드 변경 없음). 이 절은 사용자 요청으로 진단 결과를 저장소에 남기는 문서 전용 갱신이야.

- **Git(작성 시점):** `main` = `origin/main` = `d8fb621`(PR #11 Merge commit, 부모 `dccdff2`·`eb03102`). PR CI run 41634504852는 `mode=full`로 전체 빌드 성공, 병합 후 main CI run 41635590341은 **`mode=verified-merge`로 빌드 단계 생략 성공**이었어(정책 2.0의 첫 실제 생략 사례). 작업 브랜치 `fix/save-integrity-day121`은 지시대로 로컬·원격 모두 보존했고, 정리하려면 별도 승인이 필요해. 이 문서는 `docs/day-121-structure-diagnosis` 브랜치에서 작성했어.
- **121일차 저장 잔여 위험(변화 없음):** 교체 도중 rename 실패·강제 종료 시 일부 교체(중간·드묾, 복구 기록 없음), fsync 미보장(낮음), 초안 누끼 제자리 복사 손상 가능(낮음), 실기기 완료 저장·재진입·'원래대로' QA 대기.

### 구조 진단 결과(3차, `d8fb621` 기준, 정적 측정)

- **규모:** 앱 Kotlin 121개 파일·47,273줄(실질 38,539), JVM 테스트 116개·20,154줄, instrumentation 8개·1,033줄. `ui/detail`이 21,481줄로 앱 코드의 45%이고, `DetailScreen.kt`(7,265) + `DetailViewModel.kt`(5,064)가 26%야. 본문 있는 함수 753개 중 100줄 초과 51개, 300줄 초과 7개.
- **가장 큰 단위:** 함수 `DetailScreen`(DetailScreen.kt 1391–7232, 5,842줄), 클래스 `DetailViewModel`(4,770줄), `PostcardImageExporter`(1,918), `PostcardRenderSpec`(1,808), 함수 `GalleryScreen`(831), `GalleryPlayStageCard`(703), `StampCard`(551).
- **코드로 확인한 중복·책임 집중:**
  - `DetailScreen`: 화면 상태 준비 약 1,080줄(`remember` 48·`mutableStateOf` 41·`collectAsState` 38·`LaunchedEffect` 21), 미리보기에 꾸미기 층이 직접 들어 있어(테이프 2779–2939, 사진 스티커 2940–3733, 도장 3734–4016, 글 4017–4203, 낙서 4204–4514, 라벨 4515–4690), 편집 패널 약 1,240줄. `viewModel.` 호출 239회.
  - 손가락 조작 6벌(2571·2836·3087·3798·4073·4571): 첫 터치 표시 → 탭 선택 토글 → 이동·회전 시 되돌리기 기록 1회 → 위치 clamp → 목록 갱신이 같은 모양으로 반복.
  - 공유(6267–6325)와 갤러리 내보내기(6371–6430)가 꾸미기 오버레이 5종을 똑같이 두 번 조립(diff상 호출 함수·문구만 다름).
  - `DetailViewModel`: 공개 함수 99·상태 흐름 39·저장 Job 20·되돌리기 기록 7종. 도장·글·테이프·라벨·낙서의 되돌리기 기록(1585–2075)이 이름·상한 상수만 다른 5벌이고 행동 테스트가 없어. 스타일 미리보기/저장 11쌍(약 2862–3690)이 같은 "제한 → 반영 → 취소 → 잠금 → DB → 실패 시 되돌림" 순서를 반복.
- **의심 단계(미확인):** 패널 5종은 공용 부품을 이미 써서 중복이 작아 보임(상세 비교 안 함). 미사용 코드는 전수조사하지 않음.

### 리팩터링 후보와 위험 등급(승인 아님)

| 순위 | 후보 | 등급 | 메모 |
|---|---|---|---|
| 1 | 되돌리기 기록 5종(도장·글·테이프·라벨·낙서)을 순수 클래스 `DecorationEditHistory<S>`로 통합 | A | ViewModel 공개 함수 이름과 `private fun clearXHistory()` 선언 유지 → `DetailScreen`·구조 테스트 영향 최소. **사진 스티커 기록(밀려날 때 파일 정리, 120일차 보호)과 사진 위치·크기 기록(DB 값)은 제외** |
| 2 | 공유/내보내기 오버레이 조립을 순수 함수 하나로 | A | 한쪽만 고쳐 공유 이미지와 저장 이미지가 어긋나는 위험 제거 |
| 3 | 미리보기 꾸미기 층을 종류별 Composable로 그대로 옮기기(라벨 → 글 → 테이프 → 도장), 공통 조작 Modifier는 나중 판단 | B | `pointerInput` key·최신 값 읽기 변화로 조작감이 바뀔 수 있어 꾸미기별 실기기 QA 필요. `DetailScreen.kt` 원문을 읽는 구조 테스트 24개 |
| 4 | 스타일 저장 11쌍 공통 helper | B | Room 쓰기 경로, 기존 경합 테스트 있음 |

- **손대지 않을 영역:** 저장·초안·`ConfirmedEditTransaction`·누끼 정리(C), Room/Migration/DAO(C, schema 19), `PostcardImageExporter`·`PostcardRenderSpec`(화면=내보내기 계산 불변값, 모양 기준 테스트), 애니메이션 중심 Composable(`GalleryPlayStageCard`·`StampCard`·뒤집기·연못·경주 — 실기기로 다듬은 느낌), 읽기 전용 진단 클래스. 사진 스티커 층(790줄)은 B~C로 마지막 또는 보류.
- **122일차 추천 순서:** 1차는 1순위 하나만(테스트 먼저 → 클래스 추가 → 도장부터 한 종류씩 이전 → 전체 JVM·APK → 되돌리기 짧은 실기기 QA → PR). 2순위는 파일이 겹치지 않아 독립 진행 가능. 3순위는 1·2 병합 뒤 라벨 층 하나로 시험하고 확장 여부 판단. 모든 단계는 기능 동작·저장 데이터·Room 19·UI/애니메이션 무변경이 조건이야.
- **다음 후보(승인 아님):** 122일차 1순위 작업지시서, 실기기 저장 QA, `fix/save-integrity-day121` 브랜치 정리 승인 여부.

---

# HANDOFF — 121일차: 완료 저장 무결성(준비 → 한 번에 교체) · 예외 상황 복원 점검 / main 병합 미승인

2026-11-03, 담당 Claude Code(피코), 수동 표준 모드(장기 연속 작업 지시서 — 조사·재현·최소 수정·검증·commit·push·PR 승인, 병합·브랜치 삭제·실기기 접근 제외). 내장 Task 도구로 진행 단계를 표시했어. 작성 시점은 최종 commit 전이야. PR 번호·최종 SHA·CI 결과는 완료보고로 확인해.

- **작성 시점 Git:** `fix/save-integrity-day121`(기준 `main` = `origin/main` = `dccdff2`). 시작 때 브랜치와 미추적 `utils/ConfirmedEditTransaction.kt`(121일차 주석, 같은 날 앞선 세션이 만든 초안으로 보임)가 이미 있었어. 덮어쓰지 않고 내용을 검토해 그대로 채택했어(코드 변경 없음). 보호 미추적 5묶음·기존 브랜치 6개·`head-baseline-worktree`는 건드리지 않았어.
- **확인된 사실(코드 조사):**
  - 완료 저장 순서는 스티커(확정 누끼 복사 → 상태 파일) → 도장 → 낙서 → 텍스트 → 마스킹테이프 → 라벨이었고, 종류마다 `writeTextAtomically`로 곧바로 교체했어. 파일 하나는 원자적이지만 중간 종류가 실패하면 앞(과 &&로 묶지 않아 뒤) 종류는 이미 새 내용이었어. 초안·기준선은 유지돼 재진입 시 초안이 덮어 복원되지만, 그 상태에서 "원래대로"·초안 폐기를 하면 확정본이 서로 다른 시점이 섞인 상태로 남는 경로였어.
  - 확정 누끼는 상태 파일 저장 전에 `copyTo(overwrite = true)`로 제자리 덮였어(대상 먼저 삭제 → 복사). 뒤 단계가 실패해도 같은 id의 기존 확정 누끼가 이미 바뀌었고, 복사 도중 I/O 오류면 잘린 파일이 남을 수 있었어. 이 예외는 잡지 않아 저장 코루틴이 앱을 종료시키고 저장 상태가 Saving에 머물 수 있었어.
  - 캐시 누끼는 복사 직후(다른 종류 결과를 보기 전) 지워졌어. 같은 캐시 누끼를 공유하는 복제 스티커는 두 번째 복사에서 원본이 없어 저장 실패가 될 수 있었어(코드 경로, 실제 발생 미확인).
  - 실제 사용자 데이터 손상 사례는 확인하지 않았어(실기기 미접근). 위 내용은 코드상 위험이야.
- **구현:**
  - `ConfirmedEditTransaction`: 대상 옆 `<이름>.tmp`에 준비(`stageText`·`stageCopy`) → 전부 준비되면 `commit()`이 같은 폴더 안 rename으로 차례로 교체. 결과는 `COMMITTED` / `NOTHING_COMMITTED` / `PARTIALLY_COMMITTED`. 준비 실패는 `discard()`로 임시 파일만 지워.
  - `saveEditsAndClearDraft`: 여섯 종을 한 트랜잭션에 준비(앞이 실패하면 뒤는 준비하지 않음), 준비 중 예외는 버리고 실패로 셈, `COMMITTED`일 때만 성공. 성공 뒤 초안 삭제는 `NonCancellable`로 끝까지 해(화면이 닫혀도 확정본보다 오래된 초안이 남지 않게). 화면 스티커 목록 갱신과 캐시 누끼 정리(정리 후보 → 기존 참조 확인 sweep)는 교체 성공 분기로 옮겼어.
  - `persistStickerBackground`: 확정 저장은 트랜잭션에 준비만, 원본(캐시)을 지우지 않음. 초안 자동저장 쪽은 기존처럼 바로 복사하되 I/O 예외를 잡아 초안 저장 실패로 처리(기존 초안 유지).
  - 저장 형식·경로·임시 파일 이름(`.tmp`)·Room 스키마 19·Migration 무변경.
- **검증:** 로컬 `testDebugUnitTest` 1062/1062(XML 116, 실패·오류·skip 0, 신규 21 — TEST-COVERAGE-MAP 121일차 절), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과. instrumentation·실기기 미실행.
- **예외 상황 검증 범위:** 준비 실패(첫·중간·마지막), 재시도, 중단으로 남은 `.tmp`, 교체 단계 실패는 JVM 실제 파일로 검증. 자동저장 전 종료·초안 기록 중 종료(기존 원자 저장 + 손상 초안 격리), 초안 이미지 누락(복원 시 원본으로 복구)은 기존 테스트·코드 분석. 완료 저장 도중·직후 강제 종료는 **코드 분석만**(자동 재현 안 함).
- **미검증·남은 위험:**
  - (중간·드묾) 교체 도중 rename 실패나 프로세스 강제 종료 시 일부 종류만 교체될 수 있어. 초안은 남아 재진입 때 초안이 덮어 복원되므로 편집은 안 잃지만, 그 상태에서 "원래대로"를 누르면 메모리의 옛 기준선과 디스크의 섞인 확정본이 어긋나. 되돌리려면 영속 복구 기록(별도 설계·승인)이 필요해.
  - (낮음) `flush()`만 하고 `fsync`는 하지 않아(기존 방식과 같음). 전원 차단 수준의 내구성은 보장하지 않아.
  - (낮음) 초안 자동저장의 초안 누끼는 여전히 제자리 복사야. 실패 시 초안 저장은 실패로 처리되지만, 복사 도중 잘린 초안 누끼가 남으면 기존 초안 복원 때 깨진 이미지로 보일 수 있어(빈 파일·없는 파일만 원본으로 대체).
  - 실제 완료 버튼 경로·화면 반영은 실기기 QA 대기(테스트 전용 엽서, `adb install -r` 별도 승인 필요).
- **안전 상태:** 사용자 데이터·기기 접근 없음. 보호 미추적 5묶음 미접촉·미stage.
- **다음 후보(승인 아님):** 실기기 QA(완료 저장·재진입·원래대로), 일부 교체 복구 기록 설계 검토, 122일차 코드 구조 진단.

---

# HANDOFF — 120일차 후속: CI 정책 2.0(중복 빌드 생략·필수 체크 유지) / main 병합 미승인

2026-11-01, 담당 Claude Code(피코), 수동 표준 모드(읽기 전용 CI 조사 → 권장 변경안 구현 승인). 내장 Task 도구가 없어 진행 안내로 대신했어. 작성 시점은 최종 commit 전이야. PR 번호·최종 SHA·CI 결과는 완료보고로 확인해.

- **작성 시점 Git:** `chore/ci-verification-policy-v2`(기준 `main` = `origin/main` = `8b68ec8`). 1단계(브랜치·구현·검증·commit·push·PR·필수 CI)는 승인됐고, **main 병합·브랜치 정리는 미승인**이야.
- **120일차 PR #9 현황 보정:** 아래 120일차 절의 "실기기 QA 대기"는 이후 해소됐어. 테스트 전용 엽서 31로 실기기 QA를 통과했고(기록: PR #9 댓글), Merge commit `8b68ec8`로 병합됐어. main CI run 41306784679는 전체 빌드로 성공했고, 작업 브랜치는 로컬·원격 모두 삭제했어. 테스트 엽서 31은 남겨 둔 상태고, 정리하려면 별도 승인이 필요해.
- **확인된 문제(읽기 전용 조사):**
  - 최근 PR 3건(#7·#8·#9)에서 PR CI와 병합 후 main CI가 같은 파일 상태를 두 번 전체 빌드했어. PR #9은 head tree = 병합 tree = `f1b4e62…`로 확인했어.
  - 문서만 바꾼 병합(`e10d853`, `3d1829c`)도 전체 빌드를 했어.
  - PR CI는 캐시를 읽기만 하고(`cache-read-only: true`) main push만 Gradle 캐시를 저장해서, main CI를 없앨 수는 없어.
- **구현:**
  - `.github/scripts/ci-verification-scope.sh`(새 파일)가 첫 단계에서 검증 범위를 판정해. 결과는 `full`·`docs-only`·`verified-merge`·`manual` 중 하나고, 판정 실패·불확실은 전체 검증이야(fail-closed).
  - `docs-only`: 바뀐 파일이 `README.md`·`AGENTS.md`·`CLAUDE.md`·`docs/**/*.md`뿐일 때만이야. 이름 변경은 옛 경로까지 보고, docs의 HTML·PNG는 해당하지 않아.
  - `verified-merge`(main push만 해당): 아래가 모두 확인될 때만이야.
    - 부모가 2개인 병합 commit이고, 첫 부모가 `event.before`야.
    - 병합 tree가 PR head tree와 같아.
    - 빌드·CI 설정 파일(`*.gradle*`, `gradle.properties`, `gradle/`, `.github/`)이 바뀌지 않았어.
    - PR head가 병합 직전 main을 포함해(compare `behind_by=0`).
    - `merge_commit_sha`·head·base로 PR을 하나로 특정할 수 있어.
    - head의 최신 `build-and-test`(github-actions)가 하나뿐이고 success야.
    - 그 job에서 빌드 3단계가 모두 success야(건너뛴 단계는 통과로 보지 않아).
    - 그 run이 `pull_request` 이벤트이고, 같은 head·같은 워크플로 경로야.
    - main에 Gradle 캐시가 있어.
  - `android-ci.yml` 변경:
    - `workflow_dispatch`를 추가했어(항상 전체 검증).
    - `concurrency`는 PR 번호로 묶어 이전 실행만 취소해. main push와 수동 실행은 run마다 고유 그룹이라 취소되지 않아.
    - 읽기 전용 `permissions`(contents·pull-requests·checks·actions: read)를 명시했어. 쓰기 권한은 없어.
    - checkout을 `fetch-depth: 2`로 바꿨어.
    - 빌드를 생략할 때는 JDK·SDK·Gradle 설정·빌드 단계를 모두 건너뛰어 캐시를 건드리지 않아.
    - job 이름 `build-and-test`와 step 이름은 그대로야. `paths`/`paths-ignore`는 쓰지 않았어.
  - 문서: `AGENTS.md` 8절(CI 실행 조건, 문서 전용 행)과 9절(병합 후 main CI 보고 시 빌드 생략 판정 구분), `README.md` CI 행을 고쳤어.
- **검증:**
  - 로컬(scratchpad 임시 clone의 가상 병합) PR 판정 15사례가 모두 기대와 일치했어.
    - 전체 검증: Kotlin·테스트·혼합·Gradle kts·versions toml·CI YAML·`.gitattributes`·PNG·docs HTML·kt→md 이름 변경·빈 diff·병합 아님·잘못된 SHA
    - 생략: README만, docs/AGENTS/CLAUDE md만
  - 실제 이력과 GitHub API로 push 판정을 확인했어.
    - PR #9(`8b68ec8`)·PR #8(`a730159`) → `verified-merge`
    - PR #7(`fb0c6be`, YAML 변경)·`9e15ed7` → 설정 변경으로 전체 검증
    - PR #6(`32d8744`) → head의 `build-and-test`가 2개(브랜치 push+PR)라 불확실로 보고 전체 검증
    - `e10d853` → `docs-only`
    - 그 밖에 전체 검증으로 떨어진 경우: `before` 불일치, API 실패, 병합 아님, 기본 브랜치 아님, 워크플로 경로 불일치, tree 불일치(가상), 알 수 없는 이벤트
    - 수동 실행 → `manual`
  - jq step 필터는 필요한 단계가 하나라도 없으면 거부하는 것까지 확인했어.
  - `bash -n` 통과. 로컬 YAML 파서가 없어서 워크플로 문법은 PR CI로 확인해.
  - 앱 코드 변경이 없어 로컬 Gradle은 돌리지 않았어. Room 19·SAFE 등급·TEST-COVERAGE-MAP은 변경 없어.
- **미검증·위험:**
  - 실제 GitHub에서 문서 전용 PR의 빌드 생략, 같은 PR 재push 시 취소, main `verified-merge` 생략은 아직 실행되지 않았어. main 생략은 이 PR 병합 뒤에도 바로 확인할 수 없어. 이 PR은 `.github/`를 바꾸므로 병합 후 main도 전체 빌드가 정상이야.
  - main 캐시가 있는지는 키 접두어(`setup-java-Linux-x64-gradle-`)로만 봐. 빌드 파일이 안 바뀐 상태에서 현재 키만 만료되고 예전 키가 남으면 생략될 수 있어. 그때는 수동 실행으로 캐시를 다시 채우면 돼.
  - 판정이 GitHub API에 의존하므로, API 장애 때는 생략 없이 전체 빌드해(안전 쪽).
- **다음 후보(승인 아님):** 병합 승인 시 main CI가 전체 빌드인지 확인, 다음 일반 PR 병합 때 `verified-merge` 동작 실측, 121일차 데이터 보존·무결성 정책 점검.

---

# HANDOFF — 120일차: 확정 사진 스티커 파일 보호 · D 진단 정확도 개선 · PR 검증 / main 병합 미승인

2026-11-01, 담당 Claude Code(피코), 수동 표준 모드(1~4차 읽기 전용 조사 → 5차 구현 승인). 내장 Task 도구가 없어 진행 안내로 대신했어. 작성 시점은 최종 commit 전이야. PR 번호·최종 SHA·CI 결과는 완료보고로 확인해.

- **작성 시점 Git:** `fix/sticker-confirmed-asset-safety`(기준 `main` = `origin/main` = `a730159`). 1단계(브랜치·구현·검증·commit·push·PR·필수 CI)는 승인됐고, **main 병합·브랜치 정리·실기기 접근·기존 사용자 파일 정리는 미승인**이야.
- **확인된 원인(4차 조사):** 저장 전 정리 `sweepStickerCleanupCandidates`의 참조 판정 `isStickerFileStillReferenced`가 현재 화면 + undo/redo만 보고 확정 기준선은 안 봤어. 확정 엽서에서 스티커를 지우면 `onDeleteSticker`가 그 누끼(`sticker_bgs/<엽서>/<id>.png`)·원본 정리를 요청하고, undo 기록이 상한(30)을 넘어 밀려나면 완료 저장 전에도 지워질 수 있었어. 그 뒤 "원래대로"·초안 폐기 시 확정 스티커가 누끼를 잃거나 원본이 깨지는 경로(코드 확인, 실제 발생은 미확인). 119일차 B(`ConfirmedStickerBackgroundCleanup`)는 상태 파일 저장 뒤에만 돌아 이 경로와 무관해.
- **구현:**
  - A: 순수 판정 `isStickerFileReferenced`(현재·확정 기준선·이력)를 두고 `isStickerFileStillReferenced`가 쓰게 했어. 원본 정리(`deleteStickerOriginalIfUnreferenced`, `awaitStickerCleanupSweep`)도 기준선을 남는 쪽에 넣었어. 진입 시 스티커 기준선을 화면 상태보다 먼저 채워. 기준선은 기존대로 완료 저장 6종 성공 때만 옮겨 가므로 저장 성공 뒤 정리는 그대로 돼. `STICKER_HISTORY_LIMIT`는 테스트용으로 `internal`.
  - C(D 진단): 앱 복원 규칙대로 배경제거 켜진 줄의 누끼 URI가 `~`·없는 파일·`content://`이면 id 누끼를 참조로 침. 다른 실제 파일을 가리키는 경우, 배경제거를 끈 경우, 상태·초안을 읽지 못한 경우는 `pending`(판정 보류)으로 따로 보고. 새 범주 `unreferencedStickerOriginal`. 여전히 앱 화면·삭제와 연결하지 않았어.
- **검증:** 로컬 `testDebugUnitTest` 1041/1041(XML 114, 실패·오류·skip 0, 신규 17건 — TEST-COVERAGE-MAP 120일차 절), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과, Room schema 19 무변경. instrumentation·실기기 미실행.
- **실기기 조사 결과(2~3차, 읽기 전용, 승인된 실사용 기기 SM-S936N):** 잔여 후보 24개(초안 7·초안 누끼 6·캐시 11)는 그대로 있고 합계 약 28.5MB(119일차 기록의 20.9MB는 캐시 11개 합계와 일치). 확정 상태 9파일의 누끼 URI는 모두 실제 파일을 가리켜 D 오탐 실제 사례 0건. 초안 7개 중 **엽서 16·19는 미저장 도장 2개씩 — 보존 대상**, 나머지 5개는 확정과 같음. 미참조 원본 8개(14,431,284 B). 엽서 16·19가 갤러리 어디인지는 기기에 `sqlite3`가 없고 앱 실행 중·WAL 미반영이라 Room 조회를 STOP해 **미확인**.
- **미검증·위험:**
  - 새 보호의 실제 화면 경로(삭제·undo 버튼, 30회 초과, "원래대로")와 실제 파일 보존은 실기기 QA 대기. B 실행 여부 단독 입증 방법(초안 승격 뒤 삭제→완료, `sticker_bgs` 목록 비교)은 4차에서 제안만 했어.
  - 같은 세션에서 확정 스티커를 지우고 30회 넘게 편집한 뒤 저장하지 않고 나가면, 이제 그 원본은 지워지지 않고 남아(누끼는 다음 완료 저장 때 B가 정리, 원본은 B 대상 아님) — 손실 대신 잔여를 택한 의도적 보수 처리.
  - 6종 저장은 원자적이지 않아 부분 실패 후 재시도하면 빠진 스티커의 확정 누끼가 B 대상에서 빠져 잔여로 남을 수 있어(손실 아님).
- **안전 상태:** 저장 형식·경로·Room·Migration 무변경, 사용자 데이터 삭제·정리 없음. 보호 미추적 5묶음 미접촉·미stage, `docs/day-117-closeout` 보존.
- **다음 후보(승인 아님):** 실기기 QA(테스트 전용 엽서로 확정 누끼·원본 보존 확인, `adb install -r` 별도 승인), 엽서 16·19 식별, 잔여 파일 정리 계획.

---

# HANDOFF — 119일차: 사진 스티커 저장 생애주기 안정화(D·A·B·C) · 실기기 QA 통과 / main 병합 미승인

2026-10-30, 담당 Claude Code(피코), 수동 표준 모드(119일차 1차 읽기 전용 조사 → 2차 작업 계획 D→A→B→C 승인). 내장 Task 도구가 없어 진행 안내로 대신했어. 작성 시점은 최종 commit 전이야. PR 번호·최종 SHA·CI 결과는 완료보고로 확인해.

- **작성 시점 Git:** `fix/sticker-storage-lifecycle`(기준 `main` = `origin/main` = `fb0c6be`). 1단계(브랜치·구현·검증·commit·push·PR·필수 CI)는 승인됐고, **main 병합과 브랜치 정리는 미승인**이야. B의 실제 삭제 활성화는 사용자가 별도로 승인했어(삭제 켠 채 진행).
- **확인된 원인(1차 조사):** ① 화면 ON_STOP마다 `flushDraftNow()`가 편집 여부와 상관없이 초안을 썼어. 그래서 완료 저장 뒤 이탈하거나 엽서를 열고 홈만 눌러도 확정 상태와 같은 초안이 생겼어. ② 초안이 복원된 화면은 `draft_sticker_bgs/` 사본을 가리켜. 거기서 스티커를 지우고 완료 저장하면 `sticker_bgs/<엽서>/<스티커>.png`를 아무도 가리키지 않아 남았어(완료 저장은 빠진 스티커의 확정 누끼를 정리하지 않음). ③ 자동저장이 캐시 누끼를 초안 폴더로 옮겨 적은 뒤에는 완료 저장의 캐시 삭제 조건이 맞지 않아, 재사용 1회 = 원본 1 + 누끼 3(캐시·초안·확정)이 됐어.
- **구현:**
  - D: `utils/StickerAssetDiagnostics.kt`(읽기 전용, 삭제 없음) — 살아 있는 엽서 안에서 상태·초안이 안 가리키는 확정·초안·캐시 누끼를 보고하고, 초안을 확정과 비교해 같음/편집 있음/읽기 실패로 나눠. 앱 화면에 연결하지 않았어(기존 `OrphanFileDiagnostics`처럼 호출 경로 없음).
  - A: 편집 세대(`draftEditGeneration`)와 반영 세대(`draftPersistedGeneration`)를 두고, `flushDraftNow`는 `hasUnpersistedDraftEdits`가 참일 때만 써.
  - B: 완료 저장 전 확정 스티커 id를 읽고, 6종 저장 성공·초안 삭제·이력 정리 뒤 "이전 목록에 있었고 지금 상태·기준선·undo/redo에 없는 id"의 `<id>.png`만 `ConfirmedStickerBackgroundCleanup`으로 지워. 이전 목록을 못 읽으면 지우지 않고, 예전 잔여물은 소급 삭제하지 않아.
  - 부수 변경: 완료 저장 성공 시 "원래대로" 기준선 6종을 방금 저장한 상태로 옮겨.
  - C: 초안 승격으로 화면에서 빠진 캐시 누끼를 기억했다가 완료 저장 성공 시 기존 정리 후보로 넘겨. 기존 참조 확인(상태·undo/redo)을 거친 뒤 지워.
- **검증:**
  - 로컬 `testDebugUnitTest` 1024/1024(XML 113, 실패·오류·skip 0, 신규 21건 — TEST-COVERAGE-MAP 119일차 절), `assembleDebug`·`assembleDebugAndroidTest` 성공. 중간 실패 1건은 새 주석 문구가 기존 구조 테스트의 호출 수 세기에 걸린 것이라 테스트는 두고 주석만 고쳤어. instrumentation은 미실행(SAFE 정책 범위 밖).
  - 실기기(SM-S936N, Android Studio 덮어 설치, firstInstallTime 유지, 설치 전후 스티커 관련 파일 49개 동일, run-as find/ls 읽기 전용 스냅샷) 사용자 QA 통과: ① 완료 저장→뒤로→재진입 시 복원 알림 없음·초안 미생성 ② 저장 안 한 이동 후 홈 → 초안·초안 누끼가 즉시 써짐(편집 보호 유지)·화면 상태 유지, 완료 저장 뒤 초안 삭제 ③ 통 재사용→저장→삭제→저장 → 그 조각의 원본·확정 누끼·캐시·초안 잔여 0, 남은 스티커 정상 표시.
- **미검증·위험:**
  - ③의 삭제가 새 B 경로였는지 기존 sweep 경로였는지는 파일 결과로 구분하지 못했어.
  - 프로세스 종료 뒤 초안 복원, 화면 이탈 직후 정리 Job 취소 여부는 미실측이야.
  - 기존 초안 7개(엽서 14·15·16·19·20·21·23)·초안 누끼 6개·캐시 11개(약 20.9MB)는 그대로 둔 상태야. 정리하려면 D 진단을 기기에서 읽기 전용으로 돌려 본 뒤 별도 승인을 받아야 해.
  - 배경제거를 끈 확정 스티커의 옛 `sticker_bgs` 파일은 남겨 둬(의도적 보수 처리).
  - 누끼 해상도·압축은 미착수야.
- **안전 상태:** Room schema 19·DAO·Migration·저장 형식·경로 이름 무변경. 사용자 데이터 일괄 삭제나 소급 정리는 하지 않았어. 보호 미추적 5묶음은 미접촉·미stage, `docs/day-117-closeout`은 보존.
- **다음 후보(승인 아님):** 기기에서 D 진단을 읽기 전용으로 실행해 기존 잔여물 분류 → 별도 승인 시 정리, 누끼 여백 자르기·해상도 상한 검토.

---

# HANDOFF — 118일차: Git·CI·HANDOFF 정책 반영 · PR 검증 준비 / main 병합 미승인

2026-10-29, 담당 Work(Codex), 수동 표준 모드. 작성 시점은 최종 commit 전이며 이후 PR 번호·최종 SHA·CI 결과는 완료보고로 확인해. 정상 성공 결과만을 위한 추가 HANDOFF commit은 만들지 않아.

- **작성 시점 Git:** `chore/git-ci-workflow-policy`, 기준 `main` = `origin/main` = `32d8744c7765d2eafcbe85467d4c940d63dd91ad`. 승인 범위는 저장소 5파일(AGENTS·CLAUDE·CI YAML·README·이 HANDOFF), canonical 9파일과 대응 설치 캐시야. commit·작업 브랜치 push·PR·필수 CI는 승인, **main 병합과 브랜치 삭제는 미승인**이야. 실제 Git과 완료보고를 먼저 대조해.
- **정책 변경:** 1단계는 작업 범위 내 브랜치·수정·검증·명시적 stage·commit/push·PR·필수 CI 및 최소 실패 보정, 2단계는 최종 PR·head/base SHA 검토 후 Merge commit·main CI·안전한 동기화·조건부 브랜치 정리야. 명시적 제외·새 위험 STOP·실기기 별도 승인은 유지해. CI는 PR과 main push에만 실행하고 작업 브랜치 push에는 별도 실행하지 않아. HANDOFF는 최종 commit 전의 구현·검증·위험·재개 조건을, 완료보고는 최종 Git·CI 결과를 담당해.
- **검증 상태:** 문서·diff·규칙 일관성, 상대 참조 32개, AGENTS 5절·기존 HANDOFF 이력 무변경, YAML 변경이 main push 필터 2줄뿐이며 job/step은 동일함을 확인했어. canonical/cache는 전체 19파일 SHA-256 일치, 승인 대상 각 9파일 외 내용 무변경이야. `quick_validate.py`는 기존 Python의 PyYAML 부재로 실행 불가(추가 설치 없음), YAML 전용 파서도 미확보라 PR `build-and-test`로 실제 실행 조건을 검증해. 작성 시점 PR CI와 새 세션 로딩은 아직 미확인이며 결과는 완료보고 기준이야. 로컬 JVM·APK 빌드, 실기기 instrumentation·감각 QA는 앱 변경 없는 정책 작업에 불필요해. instrumentation 컴파일과 실제 실행은 구분하고, 테스트 변화가 없어 TEST-COVERAGE-MAP은 수정하지 않아.
- **117일차 선별 인수:** B(CRLF·테스트 문서)는 PR #6으로 `32d8744`에 Merge commit 병합 완료됐어. 아래 117일차의 push·PR·병합 대기와 다음 출발점은 **당시 기록이며 해소됨**이야. Windows 새 체크아웃 검증은 기존 격리 클론의 `autocrlf=true/false` 각각 JVM 1003/1003 결과가 근거이고, Linux main CI `40654382653` 성공은 별도 근거야. 이번에 재실행하지 않았어.
- **스티커 저장공간:** A는 읽기 전용 실측 완료, 최적화는 미구현이야. 스티커 삭제+완료 저장 후 확정 누끼(`sticker_bgs/<id>/`) 잔존과 완료 저장 뒤 초안 재생성이 관찰됐고 원인은 미확정이야. cache·중복 저장·해상도/압축은 후속 후보이며 조사·정리·삭제의 실행 승인이 아니야. 표본 기반 저장공간 추정은 전체 분포 실측이나 보장값으로 확대하지 않아.
- **안전 상태:** production·test·dependency·이미지·Room schema(version 19) 변경 없음, 사용자 데이터·실기기 접근 없음. 보호 미추적 5묶음(`.codex-config.candidate.toml`, `.kotlin/`, PNG 3개)과 ignored `.claude/` 및 다른 worktree는 미접촉·미stage. 과거 실측의 기존 31파일 해시 보존은 당시 확인 범위이며 이번 데이터 복구·백업을 뜻하지 않아.
- **보존·재개 조건:** `docs/day-117-closeout`(`10d32e2`)은 병합·삭제하지 않고 보존해. 해당 16줄 전체를 가져오지 않고 필요한 사실만 위에 선별했어. 현재 PR CI가 성공해도 최종 PR·head/base SHA에 대한 별도 승인 전에는 main에 병합하지 않아. 병합 후 main CI와 동기화·조건부 브랜치 정리는 4부 승인 후 진행하며, 캐시 해시 일치와 새 세션 실제 로딩은 구분해 보고해.

---

# HANDOFF — 117일차 최종 마감: PR #6 `main` 병합 완료 · main CI Success

2026-10-28, 담당 Claude Code(피코), 수동 표준 모드(117일차 4~6차 작업지시서). 이 절은 바로 아래 "117일차" 절(commit 시점 기록)의 "push 대기"·"push/PR/병합 승인 대기"를 해소한 결과야. 이번 변경은 **이 HANDOFF 1파일만**이고 앱 코드·이미지 자산·Room schema·테스트·CI 워크플로우·사용자 데이터 미변경, 기기 접근 없음.

- **push:** `fix/windows-crlf-tests`(`8db2772`) → origin. push CI run `40652963052` success.
- **PR #6:** `main` ← `fix/windows-crlf-tests`, commit `8db2772` 1개·파일 4개(`.gitattributes`, `AGENTS.md`, `docs/ai/HANDOFF.md`, `docs/ai/TEST-COVERAGE-MAP.md`). PR CI run `40653678186` success, 필수 검사 `build-and-test` 충족, MERGEABLE/CLEAN 확인 후 사용자 승인으로 병합.
- **병합 완료:** 2026-10-28T08:05:53Z, **merge commit 방식**(auto-merge 미사용, head `8db2772` 고정). Merge commit = `32d8744c7765d2eafcbe85467d4c940d63dd91ad`(`32d8744`), 부모 `e10d853`·`8db2772`. `32d8744` 트리 = `8db2772` 트리(차이 0), `e10d853` 대비 변경은 위 4파일뿐(`app/` 변경 0).
- **병합 후 main CI:** Android CI run `40654382653`(push, `32d8744`) **success** — `Run JVM unit tests`·`Assemble debug APK`·`Compile instrumentation tests (assembleDebugAndroidTest)` 모두 success. instrumentation은 컴파일만이고, CI는 Linux라 Windows(`autocrlf=true`) 해결 근거는 아래 절의 로컬 격리 클론 검증(1003/1003)이야.
- **로컬 Git:** 로컬 `main`을 `e10d853` → `32d8744`로 `--ff-only` 동기화(로컬 전용 commit 없음 확인). 작업 브랜치 `fix/windows-crlf-tests`는 로컬·원격 `8db2772`로 보존(삭제 안 함). 이 문서는 `32d8744`에서 만든 `docs/day-117-closeout` 브랜치에서 수정했어.
- **보호 상태:** 보호 미추적 5묶음(`.codex-config.candidate.toml`, `.kotlin/`, PNG 3개) 미접촉, `head-baseline-worktree`(prunable) 미접촉, 기존 브랜치(`feature/photo-sticker` 등) 변경 없음. Room `version = 19` 변경 없음.
- **117일차 과제 상태:** B(CRLF·문서) 구현·검증·병합 완료. A(스티커 통 저장공간)는 정적 조사·실기기 읽기 전용 실측 완료, 최적화는 미구현(승인 범위 밖) — 결과·추정·잔여물은 아래 절.
- **118일차 후보(실행 승인 아님):** ① 스티커 삭제+완료 저장 후 확정 누끼(`sticker_bgs/<id>/`)가 남는 원인 조사 ② 완료 저장 뒤 초안 재생성 원인 조사(기존 엽서 7장의 남은 초안 포함) ③ 저장공간 개선 방향 결정(누끼 해상도·압축, 중복 제거, cache·`sticker_stash` 잔여 진단) ④ `AGENTS.md`·`CLAUDE.md` 보고 형식에 PR 생성·PR CI·main 병합 상태 추가.
- **다음 출발점:** 이 문서 변경의 commit·push·PR·병합은 각각 사용자 승인 후. 이후 최신 `main`에서 118일차 목적별 브랜치.

---

# HANDOFF — 117일차: Windows CRLF 테스트 수정(`.gitattributes`) · 테스트 문서 정합화 · 스티커 통 저장공간 실측 · commit 완료 / push 대기

2026-10-28, 담당 Claude Code(피코), 수동 표준 모드(117일차 통합·2차 작업지시서). Task 도구가 없어 진행 안내로 대신했어. 두 과제(A 스티커 통 실측, B CRLF·문서)는 독립이고, 저장소 변경은 B뿐이야.

- **현재 Git:** 브랜치 `fix/windows-crlf-tests`(최신 `main` = `origin/main` = `e10d853`에서 생성), 117일차 3차 지시로 **commit만 승인**돼 아래 4개 파일만 명시 경로로 stage해 이 브랜치에 commit(SHA는 Git·완료보고 기준). **push·PR·병합은 미승인·미실행.** 변경: `.gitattributes`(신규), `AGENTS.md`, `docs/ai/TEST-COVERAGE-MAP.md`, 이 `HANDOFF.md`. 보호 미추적 5묶음(`.codex-config.candidate.toml`, `.kotlin/`, PNG 3개) 미접촉. 다른 세션의 `head-baseline-worktree`(prunable) 미접촉.
- **B 원인(재현 확인):** 시스템 Git `core.autocrlf=true` + `.gitattributes` 없음 → 새 체크아웃이 CRLF가 되고, 소스에서 `"\n"` 포함 문자열을 찾는 구조 테스트 11클래스 20건이 실패(test infrastructure, production 무관). `git -c core.autocrlf=true archive e10d853` 사본에서 1003 중 20 실패로 116일차 보고와 동일하게 재현. index는 원래부터 텍스트 전부 LF(CRLF 0).
- **B 수정:** `.gitattributes` = `* text=auto eol=lf` + 바이너리(`*.png` 등 이미지·jar·폰트) `binary`. helper·테스트·assertion·production·전역 Git 설정 변경 없음. 임시 index로 `git add --renormalize` 결과를 HEAD와 비교해 **내용 차이 0파일**, 추적 PNG 34개 해시 동일. 실제 index는 건드리지 않았고(`--renormalize --dry-run`은 tracked 전부를 나열하지만 내용 변화가 아님), 기존 작업트리의 CRLF 파일 21개는 그대로 둠(git status 변화 없음).
- **B 검증(scratchpad 격리 클론, 새 정책을 index에 넣고 `checkout-index`로 실제 체크아웃):** ① `core.autocrlf=true` 클론: 텍스트 295개 전부 LF로 체크아웃, `testDebugUnitTest` **1003/1003 통과**(XML 110, 실패·오류·skip 0 — 기존 실패 11클래스 20건 포함), `assembleDebug`·`assembleDebugAndroidTest` 성공. ② `core.autocrlf=false` 클론: 1003/1003 통과(XML 110). Zulu 17 + Gradle 9.8.2. `git diff --check` 통과. instrumentation은 **컴파일만**, 실기기·CI 실행 없음. GitHub Actions CI 미실행(push 전).
- **B 문서:** `AGENTS.md` 5절 "현재 20건" → 21건/8파일. `TEST-COVERAGE-MAP.md` 현재 상태 문장 5곳 정정(제목의 "102일차 기준", Compose 설명의 13건/911건, 현재 실측 992/107/XML108 → 1003/109/XML110·구조 196(180+16, 115일차 기록 합산이며 이번에 재집계하지 않음), CI 표 911개 행, 마지막 요약 875개). 날짜가 붙은 과거 기록(2026-10-01 20건/7파일, 111일차 992 등)은 보존. 실측: JVM `@Test` 1003 / 파일 109 / helper 1, instrumentation 21 / 8파일, SAFE 8·CONDITIONAL 6·FORBIDDEN 7. 테스트 추가·삭제 없음.
- **A 실측(승인된 실사용 기기 SM-S936N, `com.postcardmemory` DEBUGGABLE, `run-as` 읽기 전용 `find`/`stat`/`sha256sum`/`file`/`du`, 앱 조작은 사용자 직접, 테스트 엽서 3장 생성 후 사용자가 삭제):** 기존 파일 31개는 시작·종료 해시가 모두 동일(사용자 데이터 무변경). 측정 원본 기록은 세션 scratchpad에만 있음(저장소 미포함).
  - 담기 = 원본·누끼 **바이트 복사 1벌**(해시 동일, 재인코딩 없음). 통에서 빼기 = 조각 폴더 삭제, 목록 파일이 담기 전과 같은 해시로 복귀, 엽서 파일 무영향.
  - **재사용 1회 = 파일 4개**(원본 1 + 같은 누끼 3: `sticker_bgs`·`draft_sticker_bgs`·`cache/photo_stickers`), 2회 반복에서 동일. 테스트 스티커 하나가 기기에 누끼 10개·원본 4개까지 늘었음.
  - **관찰된 잔여물:** ① 완료 저장 **뒤에** 초안(`drafts/edit_state/<id>.draft.txt` + `draft_sticker_bgs/<id>/`)이 다시 생김(T2: 확정 16:37:32, 초안 누끼 16:37:35) — 화면 이탈 시 초안 flush 경로로 추정, 코드 재확인 필요. 기존 엽서 14·15·16·19·20·21·23에도 초안 파일이 있음. ② 스티커 삭제+완료 저장 뒤 원본·초안 누끼는 지워지지만 **확정 누끼(`sticker_bgs/<id>/`)는 남음**(원인 미확인). ③ cache 사본은 확정 저장 뒤에도 남음(OS 회수 영역). ④ 엽서 삭제는 그 엽서의 원본·확정 누끼·초안을 모두 정리 — 최종 잔여는 cache 3개(372KB)뿐.
  - 크기 표본: 테스트 사진은 736×492(원본 30KB, 누끼 126KB)로 작음. 기존 카메라 출처 데이터는 누끼 PNG가 **2992×2992 원본 해상도**, 0.22~3.68MB, 원본 JPEG 1.6~2.6MB, 기존 통 조각 2개는 각 약 5.4MB. **60개 보관 추정(가설): 조각당 약 1.8~6.3MB → 약 110~380MB, 카메라 사진 위주면 300MB 안팎.** 표본이 적어 분포는 미확정.
  - 시작 시점 기존 데이터에도 같은 해시 중복 5묶음, `cache/photo_stickers` 약 20MB, `draft_sticker_bgs` 약 7.4MB가 있었음(정리하지 않음).
- **사용자 QA:** 앱 동작 변경 0이라 불필요. A 조작은 측정 절차였고 QA가 아님.
- **남은 위험·후속 후보(실행 승인 아님):** (1) 이 브랜치 push/PR/병합 승인 대기 — push 후 CI 확인. (2) 스티커 저장공간 개선 후보: 스티커 삭제 시 확정 누끼 미삭제 원인 조사, 완료 저장 후 초안 재생성 원인 조사, 누끼 저장 해상도/압축, 해시 중복 제거·참조 공유, `sticker_stash`·cache 잔여 진단, 파일 없는 조각의 60개 상한 산입. (3) `AGENTS.md`·`CLAUDE.md` Git 보고 형식에 PR 생성·PR CI·main 병합 상태 추가(118일차 이후 후보). (4) `TEST-COVERAGE-MAP.md` "80일차부터 바뀐 사실"의 `feature/photo-sticker` push 표현 등 승인 범위 밖 문장은 손대지 않음.
- **다음 출발점:** 사용자 승인 시 push → PR(`main` ← `fix/windows-crlf-tests`) → `build-and-test` 확인 → 사용자 병합 승인.

---

# HANDOFF — 116일차 최종 마감: PR #4 `main` 병합 완료 · CI Success · main 보호 규칙 적용 · 문서 전용 PR

2026-10-27, 담당 Claude Code(피코), 수동 표준 모드(116일차 최종 마감 작업지시서). 이 세션엔 Task 도구가 없어 진행 안내로 대체했어. 이번 작업은 **이 HANDOFF 1파일만** 바꿨어. 앱 코드·이미지 자산·Room schema·테스트·CI 워크플로우·사용자 데이터 미변경, 기기 접근 없음. 아래 "116일차: 통합 준비" 절의 "사용자 최종 승인 대기"는 병합 전 기록이고, 그 대기는 이 절로 해소됐어.

- **병합 완료(GitHub에서 재확인):** PR #4(`main` ← `feature/photo-sticker`) `MERGED`, 2026-10-27T10:41:01Z, **merge commit 방식**. 최종 Merge commit = `9e15ed75564fc95061d8aa274fedb4014bbbd833`(`9e15ed7`), 부모는 이전 main `ac5cff5`와 개발 브랜치 `01621c3`. `9e15ed7` 트리는 `01621c3` 트리와 차이 0 — 병합으로 새로 바뀐 파일 없음.
- **병합 후 CI:** GitHub Actions `Android CI` run `40490392658`(main push, `9e15ed7`) **success**, 6m2s. job `build-and-test`의 `Run JVM unit tests`·`Assemble debug APK`·`Compile instrumentation tests (assembleDebugAndroidTest)` 모두 success. instrumentation은 **컴파일만**이고 실제 기기 실행은 아니야.
- **피코의 병합 준비 검증(아래 116일차 준비 절 요약):** README 충돌만 정합화(`1cd3930`), origin/main을 개발 브랜치로 `--no-ff` 병합(`da0fdd9`), LF 체크아웃에서 로컬 `testDebugUnitTest`(1003 tests, 실패·오류·skip 0)·`assembleDebug`·`assembleDebugAndroidTest` 성공, main 대비 새 삭제 0.
- **패코 독립 감사:** 결론은 **조건부 병합 권고**(사용자가 작업지시서로 전달). 감사 원문·세부 조건은 저장소에 기록돼 있지 않아 **미확인**이야. 이 기록은 감사 결론의 전달이지 감사 범위 전체가 검증됐다는 뜻이 아니고, 독립 감사도 실기기 instrumentation·감각 QA를 대신하지 않아.
- **main 보호 규칙:** Repository Ruleset `Protect main` **Active**(기본 브랜치 대상, bypass 없음). 규칙: 브랜치 삭제 금지, non-fast-forward(force push) 금지, PR 필수(허용 병합 방식 **merge만**, 필수 승인 리뷰 0), 필수 상태 검사 `build-and-test`(strict — PR 브랜치가 최신 main을 포함해야 함).
- **기존 개발 브랜치 보존:** `feature/photo-sticker`는 로컬·원격 모두 `01621c3`으로 삭제·변경 없음.
- **로컬 Git 동기화:** `git fetch origin` 후 로컬 `main`을 `4e3cc86` → `9e15ed7`로 **fast-forward**(조상 관계 확인 후, 강제 전환·초기화 없음). 이 문서는 `origin/main`에서 만든 `chore/day-116-closeout` 브랜치에서 수정했어.
- **사용자 데이터·Room:** Room `version = 19`·schema export 변경 없음. 이번 병합·마감에서 사용자 데이터·기기 접근·설치 없음, emulator 미사용.
- **보호 미추적 5묶음:** `.codex-config.candidate.toml`, `.kotlin/`, PNG 3개(`postcard_paper_fiber_tile.png`, `round_head.png`, `sheep_ranch_sheep.png`) 미접촉·미stage.
- **검증 영역(이번 문서 작업):** 로컬 자동검증 = 문서 전용이라 `git diff --check`만 실행. 실사용 기기 instrumentation 불필요(대상 없음). 실기기 감각 QA 불필요(앱 변경 0). TEST-COVERAGE-MAP 변경 없음(테스트 변화 없음). 이 문서 PR의 번호·CI 결과는 완료보고 기준(결과 기록만을 위한 추가 commit은 만들지 않음).
- **향후 브랜치 운영:** 새 작업은 **최신 `origin/main`에서 작업 브랜치를 만들어** 시작하고, PR(merge commit 방식) + `build-and-test` 통과 후 사용자 승인으로 병합해. `main` 직접 push 금지(규칙으로도 막힘). squash·rebase 병합은 규칙상 불가. `feature/photo-sticker`는 역사 보존용이며, 이어서 쓸 경우 먼저 최신 main을 받아야 해(새 브랜치 권장). 병합 후 작업 브랜치 자동 삭제는 하지 않아.
- **잔여 과제(오늘 수정 안 함, 별도 승인 필요):**
  1. **Windows CRLF 테스트 문제:** 시스템 Git `core.autocrlf=true` 환경에서 새로 체크아웃하면 소스 문자열에서 `\n`을 찾는 구조 테스트 11파일 20건이 깨져(test infrastructure, CI·기존 작업트리는 LF라 통과). 후보: `.gitattributes` 또는 테스트 쪽 줄바꿈 정규화.
  2. **테스트 수 문서 불일치:** 실측 JVM `@Test` 1003 / instrumentation `@Test` 21건·8파일. `AGENTS.md` 5절은 "현재 20건 분류"로 남아 있고, `TEST-COVERAGE-MAP.md`는 상단·등급 표(21건/8파일)는 최신이지만 본문 일부 요약(예: JVM 992개·911건, XML 108개 문단)은 옛 합계라 정리가 필요해.
- **다음 출발점:** 이 문서 PR 병합(사용자 승인) → 로컬 `main` fast-forward → 최신 main에서 다음 작업 브랜치. 위 잔여 과제는 후속 후보일 뿐 실행 승인이 아니야.

---

# HANDOFF — 116일차: `main` 통합 준비 · README 정합화 · main 병합 반영 · 사용자 최종 승인 대기

2026-10-27, 담당 Claude Code, 수동 표준 모드(116일차 작업지시서). 이 세션엔 Task 도구가 없어 진행 안내로 대체했어. **`main`은 변경·병합하지 않았어.** 앱 코드·이미지 자산·Room schema·CI 설정·사용자 데이터 미변경.

- **시작 Git:** `feature/photo-sticker` HEAD `485fb81`(115일차 커밋 완료 — 아래 115일차 후속 제목의 "미커밋"은 커밋 직전 기록), origin과 0/0, tracked clean. `git fetch origin` 후 `origin/main` = `ac5cff5`(로컬 `main`은 `4e3cc86`로 2 뒤, 건드리지 않음).
- **브랜치 차이:** 공통 조상 `4e3cc86`(2026-07-02). main 전용 2커밋(`27b1ed2`·`ac5cff5`, 2026-09-03 GitHub 웹 편집)은 **README.md만** 수정 — 개발 브랜치 상태를 설명하는 README 재작성 + feature 브랜치 last-commit 배지. 개발 브랜치 전용 389커밋. 앱 코드·자산·schema·CI 쪽 main 전용 변경 없음.
- **판정 C(충돌 해결 필요):** 양쪽이 README를 크게 고쳐 README 1파일만 내용 충돌. GitHub PR #4도 `CONFLICTING/DIRTY`였어.
- **README 정합화 `1cd3930`(README만):** 개발 브랜치 README를 기준으로 main 전용의 유효 정보(Room·last-commit 배지 — 배지는 기본 브랜치 기준으로 변경, 한 줄 소개, 미래 우체통 비공개 동작, 도장 최대 2개, Photo Picker 안내, 색상 토큰 표, 개발 원칙)를 코드 대조 후 흡수. 오래된 값 정정(Gradle 9.4.1→9.8.2, JVM 920→1003) + 107일차 이후 기능 추가(스티커 통 60개, 달력 650ms 접힘·연월 봉투, 앞뒤 800ms 종이 날개). main의 "개발 브랜치 안내" 박스와 화면 흐름 그림은 병합 후 의미가 없거나 기능 설명과 중복이라 넣지 않았어.
- **병합 `da0fdd9`(origin/main → feature, 이력 보존 `--no-ff`):** 격리 임시 worktree에서 병합, README 충돌은 그 파일만 1cd3930 버전으로 해결. 병합 결과 트리 = `1cd3930` 트리(차이 0). 이제 `origin/main`이 작업 브랜치의 조상이라 PR #4는 충돌 없이 병합 가능한 상태가 됨(fast-forward도 가능).
- **병합 결과 자동검증 — 실행:** Zulu 17 + Gradle 9.8.2, LF 체크아웃 임시 worktree에서 `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` 성공. XML 110개 / **1003 tests, 실패·오류·skip 0**. 소스 JVM `@Test` 1003 / instrumentation `@Test` 21. Room `version = 19`, schema export 변경 없음. `git diff --check` 통과.
  - 첫 실행 실패 20건 = **test infrastructure**: 시스템 Git `core.autocrlf=true`로 새 worktree가 CRLF로 체크아웃돼, 소스 문자열에 `\n`을 넣어 찾는 구조 테스트 11파일 20건이 깨짐. 원본 작업트리·CI(Linux)는 LF. 같은 커밋을 `-c core.autocrlf=false`로 다시 꺼내 통과 확인. production·병합 문제 아님. **CRLF 체크아웃 환경(Windows 새 clone 등)에서 구조 테스트가 깨지는 건 기존 잠재 위험**이고 이번 범위에서 고치지 않았어(후속 후보: `.gitattributes` 또는 테스트 줄바꿈 정규화 — 별도 승인 필요).
- **데이터·자산 보호:** main 대비 삭제 12파일은 모두 개발 브랜치의 과거 정리 커밋(예: `bd8d645`, `ed80d76`, `8d9bae5`) 결과이고 이번 병합에서 새로 지운 것 0. 삭제 리소스 참조 없음. 사용자 데이터·기기 접근 없음, 설치·instrumentation 실행 없음, emulator 미사용.
- **나머지 검증 영역:** 실사용 기기 instrumentation 미실행(이번 변경 대상 없음), 실기기 감각 QA 불필요(앱 코드·자산 변경 0, README·HANDOFF만 변경), TEST-COVERAGE-MAP 변경 없음(테스트 변화 없음). GitHub Actions CI는 push 후 확인 — 결과는 완료보고 기준.
- **임시 worktree 정리:** 이번 세션의 임시 worktree 2개는 Git 등록 해제 완료. 세션 scratchpad에 빌드 폴더 잔여물만 남음(긴 경로/잠금, 저장소 밖). 다른 세션이 남긴 `head-baseline-worktree`(prunable)는 건드리지 않음.
- **보호 상태:** 보호 미추적 5묶음(`.codex-config.candidate.toml`, `.kotlin/`, PNG 3개) 미접촉.
- **사용자 최종 승인 대기:** PR #4(base `main` ← `feature/photo-sticker`) 병합. 이력 보존을 위해 **merge commit 방식(또는 fast-forward)** 권장, squash·rebase 금지. 병합 후 작업 브랜치 삭제 안 함. 승인 전 `main` 변경·자동 병합 설정 금지.
- **알려진 문서 불일치(범위 밖, 미수정):** `AGENTS.md` 5절의 "현재 20건 분류"는 실제 instrumentation 21건(TEST-COVERAGE-MAP 기준)과 다름 — 규칙 문서라 사용자 승인 시 정정.

---

# HANDOFF — 115일차 후속: 사용자 실기기 QA 완료 · 정지 화면 dog-ear 힌트 제거 · 미커밋

2026-10-26, 담당 Claude Code. 사용자가 기기를 연결하고 "설치하고 QA 진행해줘"로 설치·QA를 승인했어.

- **설치(데이터 보존):** `adb devices -l`에 승인된 실사용 기기 SM-S936N 1대만 확인. 설치본과 새 debug APK의 서명 인증서 SHA-256이 같은 걸 `apksigner`로 확인한 뒤 `adb install -r -t`로 두 번 설치했어(첫 빌드, dog-ear 제거 빌드). 두 번 모두 Success, `firstInstallTime` 2026-10-05 그대로(재설치가 아닌 업데이트), DB `postcard_database` 크기·시각 그대로, `files` 용량 35510KB 그대로. 파일 수는 74→75였는데 첫 QA 중 앱 사용으로 생긴 것으로 보여(설치가 지우거나 덮은 흔적 없음, 정확한 파일은 미확인). uninstall·`pm clear`·instrumentation 없음.
- **실기기 감각 QA — 실행, 사용자 확인 완료:** 날개 전환은 "스무스하고 부드러워", 연타·재진입·잔상 문제 없음. 이어 사용자 요청으로 **정지 화면의 오른쪽 아래 삼각형 dog-ear 힌트(`drawIdleCornerFoldHint`)를 제거**했어(날개 전환이 생긴 뒤 불필요해졌다는 판단). 함수와 앞/뒤 두 호출부를 지웠고, `PostcardFlipFoldTest`에 힌트가 다시 생기지 않는지 단언 1개를 추가했어(테스트 수 그대로). 재설치 뒤 사용자가 앞·뒷면 모두 삼각형 사라짐 + 날개 전환 그대로를 확인했어.
- **자동검증(dog-ear 제거 뒤):** `:app:testDebugUnitTest :app:assembleDebug` 성공, XML 110개 / **1003 tests, 실패·오류·skip 0**, `git diff --check` 통과. `assembleDebugAndroidTest`는 제거 전 빌드에서만 성공 확인(이번 변경은 androidTest와 무관).
- **Git:** commit·push 미승인·미실행. 승인 시 명시 경로만 stage: `DetailScreen.kt`, `PostcardFlipFold.kt`(신규), `PostcardFlipFoldTest.kt`(신규), `docs/ai/TEST-COVERAGE-MAP.md`, `docs/ai/HANDOFF.md`. 보호 미추적 5묶음 제외.

---

# HANDOFF — 115일차: 엽서 앞↔뒤 전환 종이 날개 · 800ms · 로컬 검증 완료 / 실기기 QA 대기 · 미커밋

확인일 2026-10-26, 담당 Claude Code, 수동 표준 모드. 사용자 115일차 작업지시서로 조사→방식 선택→구현→자동 검증 연속 진행을 승인받았어. 이 세션엔 Task 도구가 없어 진행 안내로 대체했어. 앱 설치·실기기 QA·commit·push는 하지 않았어.

- **시작 Git 기준:** `feature/photo-sticker`, HEAD `59e386b`(114일차 Page Curl), origin과 0/0, tracked clean. **114일차는 이미 사용자 실기기 확인 → 승인된 commit·push까지 끝났고**, 그 push의 CI run `40127234106`(SHA `59e386b`)은 success야(이번에 조회만 함). 따라서 이번 변경과 114일차 미커밋 변경이 섞일 일은 없어.
- **기존 방식(조사 결과):** `DetailScreen.kt`의 앞/뒤 전환은 이미 rotationY가 아니라 오른쪽 아래→왼쪽 위 대각선 접힘선으로 두 면을 clip하는 2D 와이프였어(`cornerFoldClipPath`, 접힘선 양쪽 명암 띠, 1100ms 3구간 keyframes, `isFlipAnimating` 중 재입력 무시·버튼 비활성화, `isBackFace`는 remember만 해서 재진입 시 앞면). 접혀 올라간 종이 자체가 없어 "대각선 커튼"처럼 보일 수 있었어.
- **적용한 방식:** 114일차 달력의 원리 중 "접힘선 반사로 같은 인쇄면을 다시 그리고 종이 뒷면색(alpha 0.955)으로 덮는 날개"만 응용했어. 넘어가는 면 위에 신규 `drawCornerFoldFlap`이 들린 모서리를 반사해 그리고, 날개 종이색은 반대 면(앞→뒤: `PaperSurface`, 뒤→앞: 엽서 배경색)이야. 날개 접힘선 쪽 옅은 말림 음영(40dp)과 1dp 윤곽, 새로 드러난 면 쪽엔 기존 흰 하이라이트 대신 옅은 그림자(0.16). 날개는 엽서 사각형 밖으로 안 나가(후반엔 남은 면을 덮으며 줄어듦). 달력의 월 대기열·좌표계·클래스는 복사/공통화하지 않았어. bitmap 캡처 없음, live 콘텐츠 1회 추가 replay.
- **시간/입력:** 1100→**800ms**(집어듦 0~200ms 10% → 후루룩 200~560ms 88%까지 → 정착 560~800ms). 연속 입력은 기존 정책 그대로(진행 중 탭 무시, 버튼 비활성), 화면 이탈 시 `rememberCoroutineScope` 취소로 정리되는 기존 구조 유지.
- **변경 파일:** `DetailScreen.kt`(날개 helper·명암 띠·두 면 호출부·keyframes·주석, 옛 주석의 대각선 방향 오기 정정), 신규 `ui/detail/PostcardFlipFold.kt`(시간 상수·반사 계산), 신규 `PostcardFlipFoldTest.kt`(5건), `TEST-COVERAGE-MAP.md`, 이 HANDOFF. Room schema 19/DAO/Migration, 저장·내보내기(`PostcardBackExportCapture` 등), 꾸미기 요소, 달력, 스티커 통, Gradle/CI/보안 설정은 미변경. 사용자 데이터 영향 없음(화면 그리기만).
- **로컬 자동검증 — 실행:** Zulu 17 + Gradle 9.8.2로 `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` 성공. 결과 XML **110개 / 1003 tests, 실패·오류·skip 0**(998→+5). `git diff --check` 통과. 중간 실패 1회: 새 구조 테스트의 개수 정규식이 함수 정의까지 세서 3건이 됨(assertion/fixture) → 호출부만 세도록 보정, production 수정 아님. TEST-COVERAGE-MAP 갱신 완료.
- **나머지 검증 영역:** 실사용 기기 instrumentation 미실행(이번 변경 대상 테스트 없음), GitHub Actions CI 미실행(push 미승인), **실기기 감각 QA 대기** — 작업 시점 `adb devices -l`에 연결 기기 없음. Emulator 미사용.
- **실기기 QA 항목(SM-S936N, 데이터 보존 설치는 사용자 승인 필요):** 사진·텍스트·스티커·도장이 있는 엽서에서 앞→뒤/뒤→앞 전환, 날개가 한 장의 종이처럼 보이는지·반사된 흐릿한 비침이 거슬리지 않는지, 800ms 속도감, 빠른 연타, 전환 중 뒤로가기·재진입, 전환 후 크기·좌표·잔상, 끊김.
- **미검증/위험:** 실제 Compose 렌더링 모양(날개·윤곽·그림자), 큰 사진 엽서에서 프레임 비용(두 번 replay + 프레임마다 Path 생성은 기존 구조와 같은 수준), 흰 배경 엽서에서 날개 경계 가독성. JVM은 반사 기하와 연결 구조만 보호해.
- **보호 상태:** 보호 미추적 5묶음(`.codex-config.candidate.toml`, `.kotlin/`, PNG 3개) 미접촉. 새 Kotlin 파일 2개도 untracked라 승인 시 명시 경로로 stage해야 해.
- **Git:** commit·push 미승인·미실행. 다음은 사용자 실기기 QA → 결과에 따라 승인된 commit·push → CI 확인.

---

# HANDOFF — 114일차: 사용자 실기기 확인 완료 · commit/push 승인 · 실행 직전 기록

2026-10-25, 사용자가 이번 Page Curl 앱 적용에 대해 "좋아 실기기 확인 오나료"라고 직접 확인 완료를 알려 줬어. **A안 삼각형 접힘 + 650ms의 사용자 실기기 확인 완료**로 기록해. Codex가 기기를 조작하거나 설치·측정한 결과는 아니야. 세부 QA 항목별 결과·설치 방식·기기 설정은 이번 확인 메시지에 없으므로 추정하지 않아.

- 코드/테스트/APK는 아래 최종 로컬 검증 상태 그대로야. JVM 998건 통과와 Debug APK 빌드 근거를 재사용하며, 이번에는 문서만 갱신하고 `git diff --check`로 확인했어.
- 실기기 감각 QA는 **실행 — 사용자 확인 완료**야. instrumentation과 새 GitHub Actions CI는 여전히 미실행이고, 장시간 메모리/GPU·자정·재생성 등 항목별 실측 완료로 확대하지 않아.
- 커밋 직전 기준은 브랜치 `feature/photo-sticker`, HEAD `42eb6ced3b1241eb2e2c513eaf1616e326e72d2f`야. 로컬 origin ref와 GitHub 원격 브랜치도 같은 HEAD인 걸 다시 확인했어. 기존 구현 변경과 보호 미추적 파일은 그대로야.
- 사용자가 실기기 확인 뒤 **"커밋, 푸시 진행해줘"**라고 별도로 명시 승인했어. 이번 production 2개·test 3개·문서 2개만 명시 경로로 stage/commit/push하고, 보호 미추적 파일은 제외해. 실제 commit SHA·push·CI 결과는 Git/Actions와 최종 완료보고를 기준으로 확인해. push 후 현행 CI의 JVM·Debug APK·instrumentation 컴파일 결과를 확인하되 실제 기기 instrumentation 실행으로 확대하지 않아. 성공 기록만을 위한 추가 문서 commit/push는 만들지 않아.

---

# HANDOFF — 114일차 구현 직후: 방문 달력 A안 Page Curl · 650ms · 로컬 검증 완료 / 실기기 QA 대기

확인일 2026-10-25, 담당 Codex, 수동 표준 모드. 사용자가 독립 목업 페이지를 확인하고 **A안 삼각형 접힘 + 650ms**를 선택한 뒤 앱 적용을 직접 승인했어. 이후 최종 직접 지시로 연속 입력은 **현재 장의 650ms 완료 → 마지막 요청 월까지 한 번의 추가 전환**으로 확정했어. 이전 선택 답변보다 이 최종 지시가 우선이야. 앱 설치·실기기 QA·commit·push는 수행하지 않았어.

- **Git 기준:** `feature/photo-sticker`, HEAD `42eb6ced3b1241eb2e2c513eaf1616e326e72d2f`, 시작 tracked/staged clean, 로컬 origin 추적 ref 대비 0/0. 1부에서 GitHub 연결 도구로 같은 원격 HEAD와 기존 CI run `40099943240` success를 확인했어. 이번 구현 뒤 새 원격 조회·CI 실행은 하지 않았어. 아래 113일차 미커밋/HEAD 표기는 당시 이력이며 현재 기준과 구분해.
- **사용자 관점 변경:** 월 이동은 오른쪽 아래(다음)/왼쪽 아래(이전)에서 접혀 현재 장을 걷고 목적지 월을 드러내. 종이·제목·장식·요일·날짜·방문 표시는 같은 인쇄면으로 함께 clip/반사해. 월 전환에 기존 윗변 `rotationX`와 장 전체 alpha 전환은 남기지 않았어. 새로운 이미지나 bitmap 캡처는 없어.
- **입력/월 상태:** `VisitCalendarPagingState`가 마지막 요청 월 하나와 불변 `activeTurn(from,to)`을 분리해. 추가 화살표는 마지막 요청 월 기준으로 계산하고, 현재 장을 취소하거나 방향을 바꾸지 않아. 완료 시 마지막 요청과 도착 월이 다를 때만 다음 한 장을 시작해. 연월 봉투/오늘 복귀도 같은 요청 경로를 사용해. `displayedMonth`는 현재 진행 중 장의 목적지이고 각 인쇄면은 자기 월과 방문 집합을 사용해. 요청만 바뀔 때 방문 로딩 월은 바뀌지 않아.
- **수명/보존:** `displayedMonth` Saver, TODAY 판정, 월별 방문 IO/캐시, 봉투 navigation, 42칸 높이, 화살표 터치/접근성, 스티커 통 왕복의 SaveableStateHolder는 유지했어. 월 전환 coroutine은 요청 월을 key로 취소하지 않아. composable이 제거되면 진행 중 coroutine은 취소되고 일시적인 접힘/마지막 요청은 저장하지 않아. 재생성 시 저장된 표시 월을 평평한 장으로 시작하도록 구현했으며 실제 복원 QA는 대기야.
- **UI/UX 범위:** 사용자 행동은 기존 `이동`, 역할은 기존 월 탐색이야. 기존 진입·선택·고정 조작부·잉크/종이 토큰을 유지하고 모션만 승인된 A안으로 바꿨어. 새 toolbar/button/surface/저장 문법은 없어. 순수 반사로 종이 인쇄의 길이를 보존하며 B안 곡면은 구현하지 않았어. 작은 원근 차이·클리핑 가장자리·뒷면/그림자 감각은 실기기 확인이 필요해.
- **변경 파일:** `VisitCalendarDrawer.kt`(월 이동 orchestrator/장 연결), 신규 `VisitCalendarPageCurl.kt`(입력 상태·접힘 기하·cached clip/반사 렌더링), `VisitCalendarTest.kt`와 `VisitCalendarPaperPageStructureTest.kt`(새 계약으로 교체), 신규 `VisitCalendarPageCurlTest.kt`(6건), `TEST-COVERAGE-MAP.md`, 이 HANDOFF. Room/schema19/DAO/Migration, 방문 저장소, 이미지, 봉투 렌더링, 파우치, 보안·Gradle·CI·공통 규칙은 수정하지 않았어.
- **로컬 자동검증 — 실행:** Zulu `17.0.21+9`, 기존 Gradle `9.8.2`로 최종 `:app:testDebugUnitTest :app:assembleDebug` 성공. 결과 XML **109개 / 998 tests, 실패·오류·skip 0**. `git diff --check` 통과. 테스트 수 992→998, 파일107→108/helper1, instrumentation 소스21건/8파일 유지. TEST-COVERAGE-MAP 갱신 완료. APK는 `app/build/outputs/apk/debug/app-debug.apk`, 53,792,674 bytes, SHA-256 `A758188DD909EAE71657279D51124916177D04E5D6D98C4C14664A860554A81A`야.
- **실행 중 실패와 해결:** 제한 환경의 offline 실행은 foojay 플러그인 해석 단계에서 막혀 앱 검사에 도달하지 못했어(test infrastructure/권한·해석 환경). 설정을 고치지 않고 승인 검토를 거친 기존 사용자 환경으로 실행했어. 첫 compile은 nested DrawScope에서 `drawContent` 수신자가 모호해 실패했고 명시 수신자로 보정했어(production 컴파일 오류). 이어 관련 87건 중 1건은 예전 직접 월 변경 handler 문자열을 요구해 실패했어(assertion/구조 계약 갱신 누락). 새 요청 handler로 교체하고 터치·접근성·신문 오림 조건을 유지한 뒤 최종 전체 998건이 통과했어. 핵심 접힘/입력 설계의 되돌림은 없어. 최종 diff에서 뒷면 색도 원래 월별 종이 윤곽으로 clip하도록 보정하고 전체 998건/APK를 다시 확인했어. 이 재검증의 첫 자동 권한 검토는 시간 초과로 실행되지 않았고, 허용된 1회 재시도는 정상 실행돼 성공했어.
- **나머지 검증 영역:** 실사용 기기 instrumentation 미실행, GitHub Actions CI 새 실행 미실행, 실기기 감각 QA 미실행. 이번 `assembleDebugAndroidTest`도 미실행이야. Android Emulator는 사용하지 않았어. Android 앱 설치/기기 데이터 접근 없이 마감했어. AGP의 기존 deprecated/experimental 설정 경고는 관찰했지만 범위 밖이라 설정을 바꾸지 않았어.
- **미검증/남은 위험:** 실제 Compose의 두 clip 인쇄 replay, 반사된 뒷면·얇은 그림자·650ms 정착, 연타/반대 입력·봉투 진입·drawer 닫기·스티커 통 왕복·재생성의 실제 조작, 자정/연도 경계의 runtime, 프레임 시간/장시간 메모리/GPU는 미실측이야. drawWithCache 안의 Path/좌표 버퍼/Matrix를 재사용하지만 성능/메모리 안전 검증 완료를 뜻하지 않아. 처음 여는 과거 월의 방문 로딩 전 빈 표시는 기존 구조 그대로야. JVM은 순수 정책/기하와 연결 구조를 검사하며 실제 렌더링·감각을 보장하지 않아.
- **보호 상태/다음 출발점:** 기존 보호 미추적 5묶음(`.codex-config.candidate.toml`, `.kotlin/` 로그3개, 기존 PNG3개)과 별도 `.claude/settings.local.json`은 보존했어. 전역 Git ignore 접근 경고가 있어 `.claude/`도 untracked로 보이며 설정은 건드리지 않았어. 새 Kotlin 파일2개도 untracked이므로 이후 승인된 명시 stage 시 보호 파일과 구분해야 해. 현재 staged 변경·commit·push 없음. 다음은 사용자 승인 범위에서 기존 실사용 기기 데이터 보호·서명 확인·설치 승인 절차를 따르는 감각 QA야. 앱 실행 결과 확인 전 commit/push 금지를 유지해.

---

# HANDOFF — 113일차 후속: 로컬 Zulu 판정 정정 · 잔여 보안 감사 결과 · 문서-only · 미커밋

담당 Claude Code, 수동 표준 모드. 사용자가 이 HANDOFF 정정을 승인했어. 개인정보 노출(C1)은 조사와 수정안 제시까지만 승인됐고, 과거 Git 이력 재작성·force push·공개 범위 변경은 승인되지 않았어. **114일차 방문 달력 페이지 컬은 이월 상태 그대로야.**

- **현재 Git 기준:** `feature/photo-sticker`, HEAD `2c9a9cb`(Security: patch CI JDK and update GitHub Actions), origin과 동기. 바로 아래 113일차 항목의 "Git: commit·push 미승인·미실행"은 커밋 직전 기록이야. 실제로는 사용자 승인 후 워크플로 파일과 HANDOFF 두 파일만 commit·push했어. 보호 미추적 파일 5개는 그대로야.
- **CI 결과(run `40096838020`, SHA `2c9a9cb`, success):** setup-java가 `check-latest`로 원격에서 **Temurin 17.0.21+9**를 받았고 서명 검증도 통과했어(사전 지문 검사한 공식 tar.gz와 같은 URL. CI 로그에 SHA-256은 안 찍혀). `##[warning]` 0건이야. setup-java deprecated 경고와 Node 20 경고가 사라졌어. `Basic Caching` 메시지가 찍혔고 Enhanced 사용 메시지는 0건이야. `testDebugUnitTest`·`assembleDebug`·`assembleDebugAndroidTest` 모두 성공. CI 로그에 JVM 테스트 개수는 안 나와서 이번 run의 개수는 미확인이야.
- **정정(로컬 Zulu, CVE-2026-91403):**
  - *기존 판정:* 아래 113일차 항목 ①은 "cacerts에 eMudhra/Comodo 루트가 남아 있으니 미대응"이라고 했어.
  - *정정 이유:* 판정 방법이 틀렸어. Azul은 루트 인증서를 지우지 않고, 유출된 중간 인증서를 `lib/security/blocked.certs`에 차단 등록하는 방식으로 대응했어(Azul 10/21 Out-of-Cycle 릴리스 노트). cacerts만 보는 방법은 Temurin·OpenJDK식 루트 제거 대응에만 맞아.
  - *실측 근거:* 설치본은 `Zulu17.70+111-CA` / `17.0.21+9-LTS`로, 릴리스 노트가 수정판으로 명시한 17.70.111 (CA)와 같아. `blocked.certs`(10/21, SHA-256 해시 86개)의 파일 SHA-256 `101200f8…e5ae`가 Azul 공식 Windows 대응 파일 해시와 정확히 같아. 공개 목록 `impacted-intermediates.json`의 16개(중간 인증서 8개 + Sectigo 교차서명 8개) 지문을 기계 대조한 결과 누락 0이야. ECDSA s↔n−s 변형 지문 8개도 직접 계산해 보니 모두 들어 있어. Zulu 런타임에서 `UntrustedCertificates.isUntrusted`를 실행하니 **16/16 차단**이야(같은 검사에서 JBR 17.0.14와 Android Studio 내장 JBR 21.0.10은 0/16).
  - *결론:* 로컬 Zulu는 **대응 완료**야. **Zulu 재설치나 인증서 수동 삭제는 필요 없어.** 86개 = OpenJDK 기본 38 + eMudhra 16 + 변형 8 + 출처 미확인 24(Azul 공식 파일 그대로라 차단을 강하게 하는 쪽이야. 내용은 미확인).
  - *Gradle JDK:* 이 프로젝트의 Android Studio Gradle JDK는 `zulu-17`이야. JBR 17.0.14는 등록만 돼 있고 이 프로젝트에선 안 써. 보존해.
- **잔여 보안 감사 결과(읽기 전용, 분류):**
  - *확인된 취약점* V1: Kotlin Gradle plugin 2.3.10 CVE-2026-53914(GHSA-r937-wjx7-w2jp, 빌드 캐시 역직렬화, `AV:L/PR:H`). 수정은 2.4.20 이상이야. 원격 빌드 캐시를 안 쓰고 `org.gradle.caching`도 꺼져 있어서 앱 실행에는 영향 없어. **별도 과제로 분리**(Kotlin·KSP·AGP 임의 업데이트 금지 유지).
  - *조건부 위험* C1: **GitHub 저장소가 public**이야. 추적 문서에 실기기 serial 14회(3개 파일)와 사용자 이름이 들어간 PC 절대경로 10회(4개 파일)가 있고, 과거 커밋 16개의 작성자가 개인 이메일이야(현재 설정은 noreply). 비밀번호·토큰 패턴은 추적 파일과 전체 이력에서 0건. 이후 사용자 승인으로 아래 "C1 개인정보 마스킹" 내용을 적용했어. 이력 재작성은 승인되지 않았어. C2: Actions npm high 취약점(setup-gradle v6.4.0의 undici·brace-expansion이 dist 번들에 포함, setup-java·checkout에 undici 각 1건). 기록 유지. C3: Actions를 태그로 지정함(`sha_pinning_required: false`). 토큰 기본 권한 read, secret 0개, `pull_request` trigger. C4: `allowBackup="true"` 유지 결정. dataExtractionRules가 없어서 클라우드 백업·기기 간 이전 대상이야. **실제 백업 가능 여부, 용량(클라우드 한도 25MB 대비 앱 데이터 약 36MB), 복원·기기 간 이전은 미검증이고 별도 과제**야. Manifest와 사용자 데이터는 수정하지 않았어. C5: 일부 사진 디코드가 원본 해상도라 큰 이미지에서 메모리 부족 가능성(안정성). C6: Android Studio 내장 JBR 21.0.10은 2026-01 패치 수준이고 eMudhra 차단 0/16. **Android Studio 업데이트 검토 항목**으로 유지.
  - *추가 확인 필요* U1: 해석된 전이 의존성 목록과 CVE 대조는 별도 과제야(직접 의존성 16개와 플러그인은 OSV 기준 V1 외 0건). U2: ML Kit/datatransport가 `INTERNET` 권한을 병합하는데, 이용 통계 전송 범위는 확인 필요 상태 유지. U3: Zulu blocked.certs의 출처 미확인 24개.
  - *보안 문제 아님:* 외부 공개 컴포넌트는 런처 Activity와 DUMP 권한으로 보호된 ProfileInstallReceiver뿐이야. FileProvider는 `exported=false`이고 공유 시 해당 파일에만 권한을 줘. Photo Picker·SAF 입력은 앱 내부로 복사해. 삭제 경로는 canonical 경로로 filesDir 안쪽인지 확인한 뒤에만 지워. 로그에 사용자 본문 없음. keystore·local.properties는 저장소에 없어. Gradle 저장소 3개 + `FAIL_ON_PROJECT_REPOS`. `verification-metadata.xml` 도입은 보류 권장(관리 비용 큼, 자동 생성 안 함).
- **C1 개인정보 마스킹(사용자 승인, 적용):** 공개 저장소의 추적 문서 4개(`HANDOFF.md`, `DAY-111-CALENDAR-AUDIT.md`, `DAY-111-STICKER-POUCH-ASSET-PLAN.md`, `archive/HANDOFF-through-2026-09-12.md`)에서 식별정보 문자열만 바꿨어. 실기기 serial **14건**은 전부 `[승인된 실사용 기기 식별자 비공개]`로 완전 마스킹했어(끝자리도 남기지 않음, 모델명 SM-S936N은 유지). 사용자 이름이 들어간 PC 경로 **10건**은 `%USERPROFILE%`로 바꿨어. 수정 전후 추적 파일 전체를 검색한 결과 serial·부분 serial·사용자 경로·사용자명·개인 이메일 모두 0건이야. 판단·날짜·검증 결과·작업 흐름 문장은 그대로야. 실행 대상 기기는 AGENTS 5절대로 실행 시점의 `adb devices -l` 실측으로 확인해.
  - *archive 예외:* AGENTS 11절의 archive 원문 보존 규칙은 사고·실패 기록의 삭제·축약을 금지해. 이번 archive 수정은 사용자가 명시 승인한 **개인정보 보호 예외**이고, 식별자 문자열 2건(serial 1, 경로 1)만 바꿨어. 기록의 의미는 바뀌지 않았어.
  - *한계:* 과거 Git 커밋 이력에는 원래 값이 남아 있어. 이력 재작성·force push·공개 범위 변경은 승인되지 않아서 하지 않았어. 과거 커밋 16개의 작성자 이메일도 이력이라 그대로야. README·CI 감사 문서의 GitHub 저장소 URL에 들어 있는 계정명은 공개 저장소 주소 자체라서 이번 4개 파일 범위에서 제외했어.
  - *재발 방지:* `AGENTS.md` 11절에 추적 문서 개인정보 금지 규칙 1개를 추가했어.
- **변경:** `docs/ai/HANDOFF.md`(이 항목 추가, 아래 113일차 ① 정정 표시, 마스킹), C1 문서 3개(마스킹), `AGENTS.md`(규칙 1개). 앱 코드·리소스·Manifest·데이터·Gradle·워크플로는 미변경.
- **검증:** 문서-only라 `git diff --check`와 diff 검토만 했어. 테스트·빌드·CI 불필요·미실행. 실기기 QA 불필요. TEST-COVERAGE-MAP 변경 없음.
- **Git:** commit·push 미승인·미실행.

---

# HANDOFF — 113일차: CI JDK 보안 패치 · GitHub Actions 갱신 · CI 설정만 미커밋

담당 Claude Code, 수동 표준 모드. 113일차는 방문 달력 폴리싱 대신 보안 정비를 했고, **114일차 방문 달력 페이지 컬은 이월 상태 그대로야.** 이 세션엔 Task 도구가 없어서 진행 안내로 대체했어.

- **Git 기준:** `feature/photo-sticker`, HEAD `cbea6b9`(Security: upgrade Gradle to 9.8.2), origin과 동기. 기존 미추적 보호 파일 5개(`.codex-config.candidate.toml`, `.kotlin/`, `drawable-nodpi/` PNG 3개)는 건드리지 않았어. `cbea6b9`(사용자 수행: Node/npm 갱신, 로컬 JDK Zulu 17.0.21+9, Gradle 9.4.1→9.8.2)에 해당하는 HANDOFF 항목은 없었어. Git과 CI run `40094205123`(해당 SHA, success)만 확인했고, 그 밖의 로컬 결과(992건 통과 등)는 사용자 보고일 뿐 이 세션에서 다시 검증하지 않았어.
- **확인한 문제(실측):** CI run `40094205123`이 runner 이미지(ubuntu-26.04, 10/12 빌드)에 미리 깔린 **Temurin 17.0.20+1**을 썼어(`check-latest: false`). 10/20 정기 보안 패치와 8월 17.0.20.1 긴급 패치가 모두 빠진 상태야. 경고는 `setup-java v4 deprecated`와 `Node.js 20 deprecated`(checkout@v4, setup-java@v4, setup-gradle@v4가 Node 24로 강제 실행)였어.
- **eMudhra CVE-2026-91403(CVSS 9.1, javax.net.ssl):** OpenJDK 권고상 17.0.21도 영향권이야. 대응은 cacerts에서 `emsigneccrootcag3`, `comodoaaaca`를 제거하는 거야(openjdk.org/emudhra). **Temurin 17.0.21+9 Linux x64 사전 검사 통과:** 공식 SHA-256 `8b9b611d…8711`이 일치하고, Adoptium GPG 키 `3B04D753…65F8F04B`로 서명 Good이야. 압축본의 cacerts를 SHA-256 지문으로 대조한 결과 두 대상과 `emsignrootcag2`는 없고, `emsignrootcag1`(G1)만 남아 있어. G1은 공식 삭제 대상이 아니라서 사용자가 유지를 승인했어. 임의로 삭제하지 마.
- **변경(미커밋):** `.github/workflows/android-ci.yml` 한 파일만 바꿨어. `actions/checkout@v4→v7.0.1`, `actions/setup-java@v4→v6` + `check-latest: true`(Java 17, temurin 유지), `gradle/actions/setup-gradle@v4→v6.4.0` + `cache-provider: basic`. trigger(push/pull_request), step 구성, `gradle-version: "9.8.2"`는 그대로야. 앱 코드, Room 19, Gradle·Kotlin·KSP·AGP는 미변경.
- **setup-gradle 판단:** v6 기본값(enhanced)은 독점 `gradle-actions-caching`을 쓰고, 그 경우 Gradle 약관이 적용돼. v6.4.0 소스 `cache-service-loader.ts`를 확인해 보니 `basic`이면 vendored 모듈을 import하기 전에 `BasicCacheService`를 반환해(DISTRIBUTION.md: Basic = MIT). **enhanced 사용은 금지야.** v5.0.2는 lockfile 감사에서 critical 1 / high 7 / moderate 4가 나와서 채택하지 않았어(현재 v4는 critical 2).
- **남은 Actions 의존성 취약점(npm audit, lockfile 기준):** setup-gradle v6.4.0에 high 2건(`undici` 6.28.1/7.29.1, `brace-expansion` 1.1.18/2.1.4/5.0.9)이 있어. source map으로 확인해 보니 **둘 다 실제 dist 번들(main/post)에 포함**돼 있고, 독점 caching 소스는 번들에 0개야. setup-java v6.1.0은 high 1(undici), checkout v7.0.1은 high 1(undici)이야. 공격하려면 GitHub/Gradle 인프라 응답을 조작하거나 TLS를 가로채야 해서 실제 위험은 낮다고 판단했지만, **미해결 잔여 위험**이야. 이 수치는 lockfile 기준이라 실행 경로 도달 여부까지는 분석하지 않았어.
- **검증:** `git diff`(의도한 4줄 변경 + 2줄 추가), `git diff --check` 통과, 변경 tracked 파일 1개(+이 HANDOFF), 줄바꿈 LF 유지. 새 입력값(`check-latest`, `cache-provider`, `gradle-version`)이 각 버전 action.yml에 정의된 것도 확인했어. YAML 파서 검증은 로컬에 pyyaml이 없어서 **미실행**. CI 설정 변경이라 JVM·APK 로컬 재실행은 의미가 없어서 안 했어. **원격 CI 미실행(push 미승인).** 실기기 QA 불필요(앱 영향 없음). TEST-COVERAGE-MAP 변경 없음.
- **push 후 확인할 완료 조건:** CI 로그에 실제 Temurin `17.0.21+9`(또는 그 이후 respin), setup-java deprecated 경고와 Node 20 경고 해소, `Basic Caching` 사용 메시지(Enhanced 메시지 없음), `testDebugUnitTest`·`assembleDebug`·`assembleDebugAndroidTest` 성공. 이게 확인돼야 CI JDK 보안 수정 완료로 인정해.
- **별도 후속(미착수):** ① **[정정됨: 아래 ① 판정은 틀렸어. 바로 위 "113일차 후속" 항목 참고. 원문은 감사 기록으로 보존]** 로컬 Zulu 17.0.21+9의 cacerts에 `comodoaaaca`, `emsigneccrootcag3`, `emsignrootcag1`, `emsignrootcag2`가 남아 있어서 CVE-2026-91403 미대응이야(JBR 17.0.14도 같음). 자동 수정·삭제는 금지야. Azul 수정판을 기다리거나 안전한 정리 방법을 따로 제안할 것. JBR은 보존해. ② 남은 보안 감사 후보(읽기 전용): Kotlin 취약점 적용 조건, 직접·전이 의존성 CVE, Actions SHA 고정 등 공급망, Android 자동 백업 정책, 이미지 입력·파일 접근, 비밀정보 노출. 저장소에 `gradle/verification-metadata.xml`이 없다는 사실도 공급망 감사 입력이야.
- **Git:** commit·push 미승인·미실행.

---

# HANDOFF — 2026-10-23 후속: Claude Code Task 도구 부재 예외 규칙 정리 · 문서-only · 미커밋

담당 Claude Code, 수동 표준 모드. 사용자가 Claude Code 전용 규칙에 한정한 최소 수정을 직접 지시했어. 이 세션에도 `TaskCreate/TaskUpdate/TaskList/TaskGet`은 제공되지 않아 진행 안내로 대체했어.

- **Git 기준:** `feature/photo-sticker`, HEAD `375c97f`, origin과 동기. 기존 미추적 `.codex-config.candidate.toml`, `.kotlin/`, `drawable-nodpi/` PNG 3개는 건드리지 않았어.
- **확인한 문제:** ① Task 사용 의무가 무조건형이고 예외는 문서 끝에만 있어 "Task 생성 뒤에만 Git·조사 시작" 절차와 충돌해 보였어 ② "텍스트 목록은 Task를 대신할 수 없다"가 도구 부재 시의 진행 안내 대체와 충돌했어 ③ 반복 호출·재검색·설정 변경 같은 복구 금지가 없었어 ④ "읽기 전용 조사까지 막지 않는다"가 구현·검증 계속 여부를 모호하게 했어.
- **변경:** 저장소 `CLAUDE.md` 내장 Task 운영 절(도구 제공 시 사용 조건, 부재 시 1회 안내·복구 금지·진행 안내 대체·안전 작업 계속·기존 규칙 유지). 저장소 밖 canonical `%USERPROFILE%/plugins/post-card-memory-workflow/skills/post-card-memory-workflow/references/claude-code-execution-rules.md`의 같은 의미 4곳(Git 저장소 아님). `AGENTS.md`, Codex 규칙, SKILL.md, 작업지시서 템플릿, 앱 코드·리소스는 미변경.
- **설치 캐시:** 수정 전 canonical과 Codex 캐시 `0.1.0+codex.20260927080957` 15개 파일은 모두 같았어. 이제 `claude-code-execution-rules.md` 1개만 달라. 캐시는 승인 없이 덮어쓰지 않았어. 동기화는 별도 승인 후보야.
- **검증:** 문서-only라 테스트·빌드·CI 불필요·미실행. diff 검토와 `git diff --check`만 수행. 실기기 QA 불필요(앱 영향 없음). TEST-COVERAGE-MAP 변경 없음.
- **Git:** 사용자가 이 두 파일(`CLAUDE.md`, `docs/ai/HANDOFF.md`)의 commit·push와 해당 push CI 확인을 승인했어. 이 기록은 커밋 직전 상태이며 실제 SHA·원격 동기화·CI 결과는 Git/Actions와 완료보고가 기준이야. CI 성공 기록용 추가 문서 커밋은 만들지 않아. canonical 규칙 파일은 저장소 밖이라 Git 대상이 아니야.

---

# HANDOFF — 2026-10-23: 보관함 보관량 표시 · 구현/설치/사용자 QA 완료 · 승인된 Git 마감

담당 Codex, 수동 표준 모드의 새 구현 작업. 사용자의 "Codex 실행 규칙 2차 검증" 지시로 보관량 UI와 로컬 검증을 승인받았어. 이후 사용자가 **112일차 2차 결과의 SM-S936N 데이터 보존 설치(`adb install -r`)와 앱 실행·보존 확인을 명시 승인**해서 아래 사전 확인 후 설치했어. **자동 기기 테스트는 SAFE instrumentation까지 포함해 금지됐고 실행하지 않았어.** 사용자 실기기 QA 정상 확인 뒤 별도 지시 **"커밋 푸시합시다"**로 이번 UI 파일·HANDOFF의 commit·push와 해당 push CI 확인을 승인받았어. 아래 111일차의 QA·설치·Git 마감 승인은 이번 작업의 승인 근거가 아니야.

- **개발/QA Git 기준:** `feature/photo-sticker`, HEAD `5615e1fd6df1b7779cde11386661409ae5210079`. 개발 시작 시 로컬 `origin/feature/photo-sticker` 추적 ref와 일치했고 tracked/staged 변경 없음. 기존 미추적 `.claude/`, `.codex-config.candidate.toml`, `.kotlin/`, `drawable-nodpi/`의 `postcard_paper_fiber_tile.png`, `round_head.png`, `sheep_ranch_sheep.png`는 보존했어. Git 전역 ignore 접근 경고는 환경 제한이며 설정을 바꾸지 않았어. Git 마감의 실제 commit SHA·원격 HEAD·CI 결과는 마지막 Git/Actions 조회와 완료보고를 기준으로 확인해.
- **변경:** `StickerStashPouch.kt`의 `StickerStashPage` 제목 오른쪽 기존 개수 텍스트를 `현재 개수 / 최대 개수`로 바꿨어. 빈 통 `0 / 60`, 일반 상태 예시 `18 / 60`, 가득 찬 통 `60 / 60`을 같은 식으로 표시해. 화면 읽기 설명은 `최대 60개 중 18개 보관 중` 형태야. 실제 화면 읽기 발음은 미검증이야.
- **데이터 흐름:** 분자는 전달받은 `stickers.size`, 분모는 보관 제한에 이미 쓰는 `StickerStashStorage.MAX_STASHED_STICKERS`(현재 60)를 직접 참조해. 별도 count 상태·상수·저장 구조를 만들지 않았어. 기존 drawer 열기 시 목록 재조회, 삭제 후 목록 재조회와 Compose 갱신을 그대로 사용해. 추가 후 보관함을 열면 최신 목록으로 표시돼. 파일 누락 항목을 숨기는 기존 list 정책과 제한 판정 방식은 바꾸지 않았어.
- **UI/UX 문법:** 역할은 `Help / Hint`의 항상 필요한 quiet text야. 111일차 감사·사용자 QA에서 유지된 보관함 헤더의 보조 정보 자리에 기존 `InkSecondary`·10sp·배치를 재사용했어. 새 container·선택·action·색상·이미지·애니메이션·navigation은 없어. 최신 실기기 스크린샷은 저장소에서 찾지 못했지만 아래 이번 사용자 실기기 QA로 표시·잘림·정렬·가독성 정상을 확인받았어.
- **보호 범위:** Room/schema/Migration, 보관·삭제·재사용 함수, 사진/스티커 원본, dependency/Gradle, 기존 자산과 다른 에이전트 설정은 수정하지 않았어. 앱 production 변경은 UI 파일 한 개뿐이야.
- **로컬 자동검증: 실행·통과.** Gradle 9.4.1 / Android Studio JBR21, offline으로 `:app:testDebugUnitTest --tests com.postcardmemory.utils.StickerStashStorageTest --tests com.postcardmemory.ui.gallery.StickerStashWiringStructureTest :app:assembleDebug`를 실행했어. 새 결과 XML에서 저장소 테스트13건 + wiring 구조 검사11건 = **24건, 실패/오류/skip0** 확인. `assembleDebug` 성공, `git diff --check` 통과야. 저장소 테스트는 temporary directory에서 실행하며 실제 사용자 파일·기기에 접근하지 않아. 이 결과가 실제 Compose 렌더링·TalkBack 동작을 증명하지는 않아.
- **환경 실패 구분:** 최초 격리 실행은 settings의 기존 foojay 플러그인을 찾지 못해 앱 컴파일/테스트 전에 실패했어. 설정 변경 없이 기존 사용자 캐시를 쓸 수 있는 권한 실행에서 같은 offline 명령이 성공했어. 기존 Gradle 경고는 이번 범위에서 수정하지 않았어.
- **검증 범위:** 국소 표시 변경이라 전체 JVM·instrumentation APK 재컴파일은 로컬에서 반복하지 않았어. 실사용 기기 instrumentation **미실행**, 실기기 감각 QA **실행·사용자 정상 확인 완료**야. 테스트 소스·수·의미·보호 범위 변화가 없어 **TEST-COVERAGE-MAP: 변경 없음**. 단순 표시식을 복제하는 새 테스트는 추가하지 않았어. 기존 992건 전체 통과는 111일차 기록이며 이번 로컬 실행 결과가 아니야. QA 뒤 production 변경이 없고 XML24건·설치 APK 해시를 다시 대조했으므로 기존 로컬 검증을 재사용했어. 승인된 push로 발생하는 GitHub Actions의 JVM·debug APK·instrumentation APK 컴파일 결과를 확인해. 실제 instrumentation 실행은 아니며 수동 dispatch나 중복 재실행은 하지 않아.
- **설치한 QA APK:** `app/build/outputs/apk/debug/app-debug.apk`, 2026-10-23 19:51:05 KST 생성, 53,620,057B, SHA-256 `57cfe4ff229f367da13be0838b19fbb3df85d79f7843b3df78a69e603202fb72`. 위 HEAD + 미커밋 보관량 UI 변경의 빌드야. 설치 직전 원본과 설치 후 기기에서 다시 읽은 APK의 전체 SHA-256이 모두 일치해. 빌드를 다시 하거나 다른 APK로 바꾸지 않았어.
- **설치 사전 확인:** `adb devices -l`에서 연결 기기는 `SM_S936N`, serial `[승인된 실사용 기기 식별자 비공개]` 한 대였어. 실제 모델 SM-S936N / SDK37 / arm64-v8a / 현재 사용자0 확인. 기존 `com.postcardmemory`는 사용자0에 설치됨, versionCode1·minSdk26·targetSdk34로 신규 APK와 호환돼. 설치된 기존 APK와 신규 APK 모두 v2 서명 검증 성공, 인증서 SHA-256 `cec335400357d8165cc91246adfaa38a9342db90c7ef3f0369da3b73c7c875b9` 일치야. 설치 전 앱 프로세스 없음과 /data 약45.3GiB 여유를 확인했고 사용자 파일에 쓰지 않는 관찰만 수행했어.
- **데이터 보존 설치: 실행·성공.** `adb -s [승인된 실사용 기기 식별자 비공개] install -r <위 APK>`만 실행했고 결과 `Success`야. uninstall·초기화·재설치 우회·instrumentation·기존 엽서/조각 삭제는 없었어. `lastUpdateTime`은 2026-10-23 20:29:53 KST로 갱신, UID10525와 `firstInstallTime=2026-10-05 14:19:35`, 사용자0 데이터 inode는 유지됐어. 사용자150은 이전/이후 모두 미설치 상태야.
- **보존 비교 범위:** 설치 전 앱 프로세스가 없는 상태에서 `files`·`databases`·`shared_prefs`의 **77개 파일 / 36,139,777B** 경로·크기·mtime과 **77개 전체 내용 SHA-256**을 읽었어. 연속 메타데이터 관찰이 일치하고 앱이 계속 미실행인 것을 확인한 뒤 설치했어. 설치 직후 **앱을 열기 전** 경로·크기·mtime 및 전체 내용 해시 차이 모두0건이야. 비교 원본과 기존/신규 설치 APK readback은 PC Temp의 전용 `postcard-memory-112-qa-*` 폴더에만 있고 저장소에는 사용자 파일 목록·내용을 넣지 않았어. 이 기록은 위 세 디렉터리의 설치 전후 비교이며 앱 실행/수동 QA 뒤 정상적인 방문·저장 변경까지 불변이라고 주장하지 않아.
- **앱 실행·관찰:** 20:30:35 KST부터 `am start -W -n com.postcardmemory/.MainActivity`로 실행, `Status: ok`, cold start483ms, PID30490과 topResumedActivity 확인. 이 시작 관찰 구간의 앱 PID 로그에 FATAL/ANR/OOM/AndroidRuntime 패턴0건이야. 화면1080×2340 / 450dpi / font_scale0.9 실측. 실제 개수 표시와 편집/갱신 동작의 사용자 QA를 대신하는 결과는 아니야.
- **사용자 실기기 QA: 완료.** 위 설치 빌드의 SM-S936N에서 ① 제목 오른쪽 `현재 개수 / 60` ② 숫자 잘림·정렬·가독성 ③ 실제 기존 조각 수와 일치 ④ 새 QA용 조각 추가 후 재진입 시 증가 ⑤ 그 QA용 조각만 삭제할 때 감소 ⑥ 보관함 재진입 뒤 유지, 총6개 항목을 요청했고 사용자가 "좋아 승인 완료 실기기 확인 다 했어!"라고 정상 확인했어. 이는 사용자의 수동 확인 결과이며 자동 기기 테스트 결과가 아니야. 에이전트는 기존 엽서·조각을 삭제하거나 빈 통/60개 상태를 만들지 않았어. TalkBack·큰 글꼴·빈 통/60개 경계의 실제 렌더링은 여전히 미검증이야.
- **마감 상태:** 구현·영향 범위 로컬 검증·데이터 보존 설치·앱 실행 관찰·사용자 QA 완료, HANDOFF 최신화. 승인된 변경은 `StickerStashPouch.kt`와 이 HANDOFF 두 파일뿐이야. 두 경로만 명시적으로 stage해 commit·push하고 현재 workflow의 해당 SHA 결과를 확인해. 이 기록은 커밋 직전 상태이며 Git 성공 여부·CI run은 최종 완료보고와 실제 Git/Actions가 기준이야. CI 성공 기록만 추가하는 별도 문서 커밋은 만들지 않아. 실패나 새로운 위험이 생기면 마감 기록을 보정해.

---

# HANDOFF — 111일차 최종: 봉투형 달력 적용 · 스티커 통 A안 · 실기기 QA 완료

확인일: 2026-10-22. 담당 Codex, 수동 표준 모드. **구현·로컬 검증·SM-S936N 데이터 보존 설치·사용자 QA 완료.** 이번 최종 작업지시로 HANDOFF 추가 갱신, 승인 파일 commit·push·해당 GitHub Actions CI 확인까지 승인됐어. 이 절은 마감 직전 검증 기록이며 실제 commit hash·원격 동기화·CI run 결과는 Git/Actions와 최종 완료보고로 확정해. 성공 기록만 추가하는 별도 문서 커밋은 만들지 않아.

## 앱의 주요 변경

- 방문 달력 연도/월 선택에 **공통 봉투 PNG 한 장**을 재사용해. `drawable-nodpi/visit_calendar_envelope_base.png`, **252×144px RGBA / 35,078B**야. 승인 목업의 원본1659×948을 전체 비율·원점·투명 여백 그대로 줄이고 분리된 바깥 잔점8px만 제거했어. 숫자를 굽거나 새 그림을 생성하지 않았어.
- 기존 앱 글꼴·연도12sp/월13sp·상단 인장형 배치·청록 현재·진한 선택·선택 우선순위·4×4 배열·40dp 셀과 터치를 유지해. 선택창 현재 숫자 뒤 원만 제거했고 봉투 여닫기 애니메이션은 추가하지 않았어.
- 실제 날짜 달력의 오늘 펜 원·민트 출석·방문 기록·날짜 계산·장 넘김·기간 선택을 유지해. **Room schema19·Migration·저장 구조·dependency/Gradle 변경 없음.**
- 스티커 통은 **A안: 닫힌/열린 모두 기존 코드 파우치** 유지야. 신규 파우치 PNG는0장. 110일차 보관·선택·확인 후 삭제·다른 엽서 재사용 기능을 유지했고 관련 production은 수정하지 않았어. 기존 조각/엽서 삭제는 이번 기기 시험에서 제외했어.
- 봉투 decode 추정은 ARGB_8888 **145,152B,약0.138MiB 한 장**. 단계/월 전환 바깥에서 불러와 연도/월 모든 칸이 공유해. 칸별 decode·중간 bitmap 재생성 없음. GPU/실제 프로세스 증가는 미측정이야.

## 검증 결과

- **로컬 자동검증: 실행·통과.** 관련 JVM99건, 전체 **108 XML / 992 tests, 실패·오류·skip0**. `assembleDebug`와 `assembleDebugAndroidTest` 성공. instrumentation21건/8파일은 **컴파일만** 했고 실제 실행0회야. TEST-COVERAGE-MAP 갱신 완료. JVM 소스992개/107파일+helper1개, 구조 검사194개야.
- **검증 대상 보존:** 달력 코드1개·테스트2개·봉투PNG1개는 검증 뒤 변경하지 않았어. 이번 마감은 문서 추가·정합화라 전체 빌드를 반복하지 않아. diff/staged diff·자산 규격/중복·테스트 수·보호 파일을 마감 전에 확인해.
- **환경:** Gradle9.4.1/JBR21 사용자 환경에서 성공. Wrapper 실행 파일 부재와 격리 환경의 기존 foojay 해석 실패는 설정 변경 없이 권한 실행으로 해소했어. 전일990건과 오늘992건은 별도 기록이야.
- **설치 성공:** SM-S936N(serial [승인된 실사용 기기 식별자 비공개],1080×2340/450dpi,font_scale0.9,SDK37). 기존/신규 APK 인증서 일치 확인 후 `adb -s [승인된 실사용 기기 식별자 비공개] install -r`만 사용했어. lastUpdateTime은2026-10-22 20:26:36, firstInstallTime은2026-10-05 14:19:35 유지, UID10525 유지야. uninstall/pm clear/기기 APK·다운로드 정리 없음.
- **설치 직전/직후 보존:** 앱을 열기 전 `files/databases/shared_prefs`의 **74개 파일,30,771,932B** 경로·크기·mtime 일치, **DB폴더5개 파일 SHA-256 모두 일치**야. 모든 사진 내용의 전체 hash 검사는 아니야. 비교 원본은 PC Temp에만 두고 저장소에는 사용자 파일 목록을 넣지 않았어.
- **사용자 실기기 QA 정상 확인:** 연도/월 봉투·숫자·기존 글꼴·청록/선택·원 제거·4×4·이동·실제 날짜 표시가 모두 정상이야. 통 목록·원본/누끼·선택/해제·월/연도 선택 중 보관함 진입/복귀·이전 상태·반복 복귀·흔들림도 모두 정상 확인받았어.
- **새 QA 엽서 재사용:** 사용자가 새 QA용 엽서에서만 꺼내기·이동·크기·회전·저장 후 재진입을 정상 확인했어. 기존 조각/엽서를 삭제하지 않았고, 새 QA 엽서 저장은 사용자가 승인 범위에서 직접 한 정상 데이터 변경이야.
- **실행 로그:** PID13246와 MainActivity 실행 확인.20:25:18~20:33:39 관찰의 crash buffer/앱 PID 로그에서 FATAL·ANR·OOM·AndroidRuntime·Exception/Error 미발견. QA 중 추가 production 수정 없음.
- **GitHub CI:** 이번 승인 commit의 push로 발생하는 Android CI를 확인해. 현 workflow는 JVM·debug APK·instrumentation APK **컴파일**이며 실기기 계측 실행이 아니야. 최종 결과는 해당 SHA의 Actions run과 완료보고에 남겨. 별도 수동 dispatch/중복 재실행은 하지 않아.

## 마감 범위와 남은 과제

- 비교/시작 기준은 `feature/photo-sticker`, HEAD `4b865dfe55fb787e12625fdfb23ecee815fdc13c`. fetch 후 local/origin0/0 확인. 정상111일차 구현·테스트·자산·문서·목업을 명시 경로로 stage해. 보호 설정/로그/기존 PNG·기존 보호 파우치 목업은 제외해.
- 현재 근거: [달력 구현·실기기 QA](audits/DAY-111-CALENDAR-AUDIT.md#device-qa), [파우치 조사·A안 판단](audits/DAY-111-STICKER-POUCH-ASSET-PLAN.md), [자산 지도](IMAGE-ASSET-MAP.md), [테스트 지도](TEST-COVERAGE-MAP.md), [봉투 목업](mockups/visit-calendar-envelope-mockup.html), [111일차 파우치 비교](mockups/sticker-pouch-comparison-day111.html).
- **미검증:** 다른 기기 및 큰 글꼴, 장시간 메모리/GPU 캐시, 저장·복사 실패 및 취소 조건의 실제 기기 재현. 원본 사진 전체 복사와 다른 엽서 재사용 시 추가 복사의 저장공간 비용은 그대로야.
- **후속 과제(이번 마감 포함 아님): 스티커 통 60개 보관 시 실제 저장공간 실측, 원본 사진 복사 비용 확인 후 이미지 압축/축소 여부 결정.** 60개 파일 채우기·저장 방식·상한·Room 변경은 하지 않아. 파우치 PNG 교체도 승인되지 않았어.

아래 기존 HANDOFF 원문은 삭제·덮어쓰기 없이 보존했어. 아래111일차 조사 단계의 '미적용/승인 대기/QA 대기'는 당시 이력이야. 현재 상태는 위 최종 기록과 실제 Git/코드가 기준이야.

---

# HANDOFF — 111일차: 파우치 자산 계획 · 달력 구조 감사와 봉투 비교 목업

확인일: 2026-10-22. 담당 Codex, 수동 표준 모드. **앱은 바꾸지 않았고 조사·문서·독립 HTML 목업만 작성했어. 이미지 적용과 프로덕션 UI 수정은 사용자 승인 대기야. 111일차 전체 완료나 실기기 QA 완료는 아니야.**

- **시작 기준:** `feature/photo-sticker`, HEAD `4b865dfe55fb787e12625fdfb23ecee815fdc13c`, 로컬 origin 추적 ref 대비 0/0, tracked/staged clean. 전일 지시서의 `86b0b3f` 뒤에는 HANDOFF/기존 목업 보존 커밋만 있었고 사용자가 `4b865df`를 기준으로 인정했어. 최신 원격 직접 조회는 네트워크 실패라 미확인. Git 전역 ignore 접근 경고도 있었고 설정은 변경하지 않았어.
- **이번 직접 지시:** 단순 HEAD 차이·설명 가능한 문서 변경은 자동 STOP하지 않고 실제 데이터·보호 파일·미승인 수정 위험으로 판단해. 기존 승인 안의 읽기 전용 조사·계획과 독립 달력 HTML은 추가 진행 승인을 묻지 않아. 파우치 이미지 적용/프로덕션 달력 적용/Git 마감 승인은 각각 별도야. 이 기준으로 1차 이미지 적용 대기와 독립적인 2차 감사·목업을 진행했어.
- **규칙 확인:** AGENTS/CLAUDE, canonical workflow의 Codex 실행·UI/UX·이미지·공통 마감, IMAGE-ASSET-STANDARD/MAP, DECISIONS, 관련 test와 CI YAML을 읽었어. canonical `%USERPROFILE%/plugins/post-card-memory-workflow/skills/post-card-memory-workflow`와 현재 Codex 캐시의 전체 15개 파일은 해시 일치야. 아래 과거 '설치 차이' 기록과 구분해. 단계 추적 전용 도구는 없어서 대화·문서에 진행 상태를 기록했어.
- **1차 조사 결과:** [스티커 통 구조와 자산 계획](audits/DAY-111-STICKER-POUCH-ASSET-PLAN.md). 파우치는 132×88dp, 뒷판→30dp 조각 최대 3개→앞판→앱 글자 구조. 닫힌 파우치용 PNG 2장(각 594×396px RGBA nodpi)을 권장했어. 3x 밀도 가정×1.5 해상도 여유 산정이며 현재 기기 밀도를 잰 값이 아니야. 원점·전체 캔버스·입구/중앙 홈 좌표를 보존하고 개별 alpha trim 금지. 독립 제작 프롬프트 2개를 문서에 완성했어. 자산 생성·추가·리사이즈·적용은 하지 않았어.
  - 보관함 상단 90% 크기 파우치는 `open=true`라 외곽이 달라. 최소안은 닫힌 자산 2장만 바꾸고 보관함 상단 코드 그림은 유지하는 것이며 사용자 검토 대상이야. 열린 파우치 자산·큰 sheet 자산을 자동으로 추가하지 않아.
  - 원본 전체 decode 두 장은 약 1.79MiB, 현재 3x 크기 baking 두 장보다 약1MiB 증가 가능. 실제 RAM/APK·GPU 비용은 미측정. 통의 원본 사진 복사·재사용 추가 복사·60개 상한·실제 저장공간 미측정 위험은 그대로야.
  - outgoing 달력 파우치에는 `!showStickerStash`가 직접 전달되지 않아 보관함 전환 약170ms 동안 흔들림이 남을 가능성이 있어. 전환 종료 뒤 보관함 조각은 정적. 수정하지 않았고 실제 감각은 미검증이야.
- **2차 감사·목업:** [방문 달력 감사](audits/DAY-111-CALENDAR-AUDIT.md), [독립 HTML 비교](mockups/visit-calendar-envelope-mockup.html). 연도는 decade 앞2+10+뒤4년, 월은 해당 연도1~12+다음 해1~4월의 4×4 구조야. 왼쪽 현재 자투리/오른쪽 봉투를 연도·월 각각 같은304px 폭으로 비교해. 셀40px 높이·연도12px/월13px·기존 선택과 현재 표시를 유지하고 숫자 뒤 별도 라벨을 만들지 않았어. 선택/오늘이 같거나 다른 경우와 좁은 공간280px 가정 비교가 있어. 실제 navigation/date/방문 저장 로직은 연결·복제하지 않았고 애니메이션 없음. 기존 `visit_calendar_paper.png`를 상대 경로로 읽어 새 PNG는 없어.
  - `showStickerStash`와 `navLevel`은 별도 상태, `SaveableStateProvider`가 월·picker 연도를 보존해. 재열기 때만 CALENDAR/달력 장면으로 초기화하며 displayedMonth는 건드리지 않아. 직접 덮어쓰기 충돌은 발견 못 했지만 실제 runtime 복원 검증은 이번에 하지 않았어. 일반 remember인 방문 cache·보관함 선택 id의 재생성은 월 saveable 보존과 별개야.
- **로컬 정적 검증: 실행·통과.** Node로 HTML script 구문, id중복 없음(12개), 내부 SVG 참조5개, 기존 이미지 경로1개, 정적 연도16/월16 샘플과 인접 범위, 문서 링크9개, 새 파일 공백 검사와 `git diff --check`. 이는 실제 브라우저 동작 검증이 아니야.
- **브라우저 시각 검수: 실행 불가.** CUA inventory의 browser 목록은 비었고 iab 열기는 `Browser is not available: iab`로 실패했어. 실제 HTML 렌더링·키보드/탭 동작·좁은 화면 표시를 확인했다고 말하지 않아. HTML의 현재 모습은 코드 기반 근사이며 실기기 스크린샷이 아니야.
- **앱 검증 상태:** JVM·debug APK·instrumentation 컴파일은 조사/문서/독립 목업만이라 불필요·미실행. 실사용 기기 instrumentation·실기기 QA는 미실행. 신규 GitHub Actions CI는 불필요·미실행. 기존 990건·CI success·실기기 승인은 아래110일차 기록일 뿐 이번 실행 결과가 아니야. 현재 YAML은 JVM·debug APK·androidTest 컴파일이며 실제 instrumentation 실행은 없어.
- **테스트 영향:** production/test 무변경이라 TEST-COVERAGE-MAP은 갱신 불필요. 향후 적용 때 `StickerStashWiringStructureTest.pouchPaper_isBakedOnceInsteadOfRedrawnEveryFrame`와 `VisitCalendarPaperPageStructureTest.pickerCellsSitOnCalendarPaperScrapsWithoutBecomingCards`는 구현 문자열 고정 부분을 새 승인된 구조에 맞춰야 해. 매 프레임 재생성 방지·공유 종이·40dp·marker·터치 보호 의미는 유지해야 해. 지금은 테스트를 바꾸거나 실행하지 않았어.
- **변경 파일:** 신규 `DAY-111-STICKER-POUCH-ASSET-PLAN.md`, `DAY-111-CALENDAR-AUDIT.md`, `mockups/visit-calendar-envelope-mockup.html`; 이 HANDOFF 앞에 현황 추가. production/test/Room(schema19)/PNG/설정/기존 목업 무변경. 보호 파일6종은 그대로, 기존 파우치 목업은 working blob과 HEAD blob 해시 일치 확인. stage·commit·push 없음.
- **승인 대기·재개:** 사용자가 HTML을 브라우저로 검토하고 봉투 전면·숫자·상태 표시를 승인하면 달력 picker 배경 최소 변경을 진행할 수 있어. 별도로 파우치 2장 명세·적용 범위 승인과 실제 자산 제공이 필요해. 양쪽 승인 없이 production에 적용하지 않아. 기기 설치와 Git 마감도 별도 명시 승인 후 진행해.

---

# HANDOFF — 110일차: 스티커 통 1차 구현(사진 스티커 보관·재사용)

확인일: 2026-10-21. 수동 표준 모드(110일차 구조 감사·목업 → 후속 작업지시서 "스티커 통 1차 구현" 승인), 담당 Claude Code. 내장 Task 도구 없음. 시작 HEAD `255c3b2`(전일 기록의 `f0fb6b2` 뒤 문서 정비 커밋, 선행 문서 변경은 이미 그 커밋에 포함), origin 0/0, tracked clean. 보호 untracked 6종 유지. 사용자가 오전 목업 사본 `docs/ai/mockups/sticker-pouch-mockup.html`을 직접 추가함(untracked, 손대지 않음).

- **앱 변화(사진 스티커만):**
  - 편집 › 스티커 › 사진에서 스티커를 고르면 조작줄이 `복제 | 통에 넣기 | 삭제`야(실제 기존 줄은 `복제 | 삭제`였음). `통에 넣기`는 원본(배경제거가 켜져 있으면 누끼도)을 통 전용 폴더로 복사하고, 엽서의 스티커·파일·undo는 그대로 둬. 같은 그림·같은 모양은 한 번만 들어가고, 60개가 상한이야. 결과 알림(담았어·이미 있는 조각·가득 참·실패)은 엽서를 가리지 않게 하단 편집 메뉴 바로 위에 따로 띄워(사용자 QA 요청). 다른 편집 알림의 위쪽 자리(101일차)는 그대로야.
  - 스티커 하위 줄이 `사진 | 텍스트 | 라벨 | 스티커 통`이 됐어(4칸 선례: 낙서 탭). 통의 조각을 누르면 사진 칸으로 넘어가서, 이 엽서 몫으로 복사한 사진으로 기존 핀셋 조준을 시작해. 누끼는 다시 만들지 않아. 핀셋이 닿는 순간 오림 스타일·seed·뒤집기를 입혀. 붙인 뒤 이동·크기·회전·스타일·삭제는 일반 사진 스티커와 같아.
  - 갤러리 ☰ 사이드바 방문 횟수 줄 아래에 132×88dp 신문지 파우치가 생겼어. 최근 담은 조각 3개가 입구에서 3.1·3.7·4.3초 주기로 살짝 흔들리고, 비어 있으면 안내 문구가 붙어. 파우치를 누르면 사이드바 안에서 달력 대신 보관함 장(B-2)이 나와. 위에는 `← 달력`, 가운데 종이 위에 조각 3열, 고르면 펜 고리가 그려지고 `통에서 빼기`가 나와(확인 다이얼로그). 뒤로가기는 보관함 → 달력 → 닫기 순서야. 사이드바를 다시 열면 늘 달력부터 시작하고, 보관함을 보는 동안에도 보던 월은 유지돼.
- **저장 구조:** `filesDir/sticker_stash/index.txt`(탭 구분 한 줄 = 한 조각: id·시각·파일명·누끼 여부·오림 스타일·seed·뒤집기·내용 해시)와 `items/<uuid>/original.*`·`cutout.png`.
  - 담기 순서: 파일 복사·검증(빈 파일·그림 판독) → 목록 원자 교체(`ConfirmedEditStateStorage`). 목록 교체가 실패하면 조각 폴더를 지워.
  - 빼기 순서: 목록 교체가 성공한 뒤에만 폴더를 지워.
  - 목록을 읽지 못하면 쓰지 않아. 해석 못 한 줄은 보존하고, 파일이 사라진 항목은 숨기기만 해.
  - 꺼내기: 원본은 `PhotoStickerImageStorage.copyToStickerOriginalStorage`(sticker_originals/<엽서id>/, 이름은 `.jpg`), 누끼는 기존 복제와 같은 `copyStickerBackgroundToCache`(cache/photo_stickers/ → 저장할 때 승격)를 써. 누끼 복사가 실패하면 반쪽 스티커를 만들지 않고 복사한 원본도 정리해.
  - `sticker_stash`는 `DecorationStateFile`/`PostcardAssetDirectory`에 일부러 넣지 않았어. 그래서 엽서 삭제와 고아 진단이 통을 건드리지 않아.
  - Room schema 19, Migration, 기존 저장 형식은 변경 없어.
- **변경 파일:**
  - 신규 production: `utils/StickerStashStorage.kt`, `ui/gallery/StickerStashPouch.kt`, `ui/detail/StickerStashPickerPanel.kt`
  - 수정 production: `DetailViewModel.kt`(통 목록·담기·꺼내기), `DetailScreen.kt`(4번째 칸·꺼내기 조준·접촉 때 모양 입히기·통에 넣기 연결·통 알림 하단 표시), `PhotoStickerDetailScreen.kt`(`통에 넣기` 버튼), `PhotoStickerPlaceInteraction.kt`(`startAiming`에 미리 만든 누끼 선택 인자, 기본값이라 기존 호출 불변), `VisitCalendarDrawer.kt`(장면 상태·뒤로가기·파우치·보관함 장, 장면 전환 함수 별도 추가)
  - 신규 test: `StickerStashStorageTest`(13), `PhotoStickerPlaceSessionStashTest`(7), `StickerStashWiringStructureTest`(11)
  - 문서: TEST-COVERAGE-MAP, 이 HANDOFF
- **로컬 자동검증: 통과.** 최종 `testDebugUnitTest` XML 108개 / 990 tests, 실패·오류·skip 0(+31). `assembleDebug`, `assembleDebugAndroidTest`(최신 판정), `git diff --check`도 통과했어.
  - 변형 검증: 목록 실패 정리·빼기 순서를 지운 변형에서 2건, 누끼 전달을 지운 변형에서 4건이 실제로 실패하는 것을 확인했고, 해시 일치로 원복했어.
  - 중간에 기존 `VisitCalendarPaperPageStructureTest` 1건이 실패했어. 달력 단계 전환 함수를 제네릭으로 넓혀서 고정된 선언이 바뀐 탓이야. 원래 선언으로 되돌리고 장면 전환 함수를 따로 둬서 해결했어(테스트 무변경).
  - instrumentation 실행 0회. TEST-COVERAGE-MAP 갱신 완료.
- **실기기 QA: 완료(사용자 확인, 대화창 질문으로 수집).** SM-S936N([승인된 실사용 기기 식별자 비공개])에 사용자 승인으로 `adb install -r`를 2회 했어(`firstInstallTime 2026-10-05 14:19:35` 유지, 마지막 `lastUpdateTime 2026-10-21 16:43:53`).
  - 1차 피드백: 파우치 조각이 살짝 흔들리는 건 좋다고 했어. 사이드바를 열 때 버벅임이 있었고, 통 알림이 위쪽에서 엽서를 가렸어.
  - 버벅임: `dumpsys gfxinfo`(통계만 초기화, 사용자가 사이드바 5회 여닫기)로 쟀어. 늦은 프레임 170/2940(5.78%), 95%·99% 구간 46·85ms였고, 늦은 프레임은 모두 'Slow issue draw commands'였어. 원인은 임시 파우치 종이(망점 약 2,760점×2장과 오린 외곽 clip)를 사이드바가 움직이는 매 프레임 다시 그린 것으로 봤어. 크기가 정해질 때 한 번만 비트맵으로 굽도록 1회차에 수정했어. 같은 측정에서 19/3584(0.53%), 95%·99% 구간 12·17ms, 그리기 지연 12건으로 줄었고 사용자도 '부드러워졌어'라고 했어. 수정 전 빌드(110일차 이전)와의 기준 비교는 하지 않았어.
  - 최종: 알림 위치(하단 메뉴 위), 다른 엽서에서 꺼내 붙인 뒤 이동·크기·회전·저장 후 재진입, 통에서 빼기(확인 창) 뒤 엽서 스티커 유지, 뒤로가기, 다시 열면 달력부터 — 모두 '모두 정상 — 실기기 QA 승인'이었어. 원본·재사용 엽서 삭제 뒤 통 유지는 실제 엽서를 지우지 않고 JVM 실제 삭제 함수 테스트로만 확인했어.
- **미검증·위험:**
  - DetailViewModel의 실제 담기·꺼내기는 Uri·ContentResolver라 JVM으로 실행하지 못했어.
  - 조준 미리보기에는 오림 스타일·뒤집기가 안 보이고, 붙는 순간에 입혀져.
  - 통에서 빼기가 실패하면 별도 메시지 없이 목록이 그대로 남아.
  - 보관함에서 달력으로 돌아오면 달력 종이를 다시 decode해.
  - 비트맵으로 구운 파우치 종이가 장당 약 0.37MB(닫힘 2장, 보관함 장을 열면 작은 파우치 2장 추가)를 써(추정, meminfo는 재지 않았어).
  - 텍스트·라벨 스티커는 통에 넣을 수 없어(1차 범위 밖, 사용자 확인). 후속 후보야.
  - 통 원본은 원본 사진 그대로라 용량이 큰 사진이면 그만큼 늘어(축소 저장 없음).
  - 앱 백업 설정과의 관계는 미확인이야.
  - ModalNavigationDrawer는 닫힌 상태에서도 내용을 구성하기 때문에 파우치 애니메이션은 `drawerState.isOpen`으로 직접 막았어. 오전 목업 메모의 "닫히면 구성하지 않아"는 틀린 설명이야.
- **이미지 자산(승인 대기, 미적용):** 파우치·보관함 종이는 임시 코드 그림이야. 최종 자산(닫힌 파우치 뒷판·앞판, 필요하면 열린 파우치)은 별도 제작·승인 단계로 남겨 둬.
- **Git:** 사용자 승인으로 위 변경 13개 파일만 명시 경로로 stage해 `86b0b3f`로 commit·push했어. GitHub CI run `39564979477`은 success야(JVM·debug APK·instrumentation 컴파일 통과, instrumentation 실행은 없음). CI 로그에 `setup-java v4` 지원 종료 안내와 ubuntu-latest의 Ubuntu 26 전환 안내가 떴어. CI 설정은 바꾸지 않았고 후속 후보로 남겨 둬. 하루 마감 때 사용자 요청으로 이 Git 줄과 사용자가 추가한 목업 `docs/ai/mockups/sticker-pouch-mockup.html`(110일차 오전 목업 사본)을 함께 commit해. 목업의 "닫히면 내용을 구성하지 않아" 메모는 틀린 설명이니 위 미검증·위험 항목을 기준으로 봐. 보호 untracked 5종(+ ignored `.claude/settings.local.json`)은 계속 제외해.
- **다음 후보(승인 아님):** 파우치 최종 이미지 제작(뒷판·앞판 594×396px 투명 PNG, 같은 캔버스 정합; 열린 파우치는 선택), 텍스트·라벨 스티커 통 확장, CI 설정 안내 2건 정리.

---

# HANDOFF — 109일차 추가: 레이스 중 쉼터 전환 정리 · 우승 차 결승 처짐 수정

확인일: 2026-10-20. 수동 표준 모드(사용자 직접 요청), 담당 Claude Code. 시작 HEAD `15ada3c`(CI `39398834177` success), origin 0/0, 보호 untracked 6종 유지.

- **쉼터 전환(`GalleryPlayStage.kt`):** 레이스 진행 코루틴 key에 `raceEnabled`를 추가했고, `!raceEnabled`이면 바로 끝낸다. 레이스 도중 동글이 쉼터로 바꾸면 코루틴이 취소되고, 기존 `finally`가 레이스를 IDLE로 되돌린다. 그래서 오버레이가 사라지고 쉼터 카드가 바로 보인다. 쫑쫑컵으로 돌아오면 대기 상태에서 다시 시작한다. 바로 아래 109일차 섹션의 "쉼터 전환" 위험은 이걸로 해소됐다.
- **결승 처짐(`PostcardRaceOverlay.kt`):** 우승 컨페티(높이 = 카드 높이×1.7)가 출전 카드 Box의 높이를 키웠다. 그래서 축소 기준점(`racerPivotY`, Box 높이 비율)이 내려가 75%로 줄어든 우승 차가 FINISHING에 약 11dp 아래로 처졌다. 109일차 축소 도입으로 생긴 회귀다. 수정: 출전 Box 크기를 카드 상자(`cardWidth × cardHeight`)로 고정하고, 컨페티는 `wrapContentHeight(unbounded)`로 넘쳐 그리게 했다. 컨페티의 위치와 폭은 이전과 같다.
- **로컬 자동검증: 통과.** `compileDebugKotlin`, `GalleryPlayStageZoneTest` 10건·`GalleryPlayModeTest` 2건 실패 0, `assembleDebug`, `git diff --check`. 전환 순서를 재현하는 자동 테스트는 없다(Compose UI JVM 테스트 인프라 없음). 테스트 변화가 없어 TEST-COVERAGE-MAP은 그대로다. instrumentation 실행 0회.
- **실기기:** SM-S936N에 사용자 승인으로 `adb install -r`(`firstInstallTime 2026-10-05 14:19:35` 유지). 사용자가 확인한 뒤 마감을 승인했다. 원래 증상(전환 후 오버레이 잔존)은 수정 전에 재현해 보지 않았다.
- **남은 후보(승인 아님):** 전광판을 다음 레이스까지 유지할지 미결정. 대기 우표의 터치 영역은 카드 상자 크기 그대로다.
- **Git:** 위 2개 코드 파일과 이 섹션만 commit·push한다. Codex의 선행 미커밋 변경(`AGENTS.md`, HANDOFF의 "공통 검증·CI 종료 경계 정비" 섹션)은 working tree에 그대로 둔다.

---

# HANDOFF — 109일차: 쫑쫑컵 시각 폴리싱 (레이스카·관중석·F1 신호등·우승자 전광판)

확인일: 2026-10-20. 수동 표준 모드(109일차 후속 작업지시서 A+B+E 승인 → 실기기 확인 중 사용자 직접 요청으로 범위 조정), 담당 Claude Code. 내장 Task 도구 없음. 시작 HEAD `2fa5239`, origin 0/0, 보호 untracked 6종(`.claude/settings.local.json` 포함) 유지.

- **현재 동작(쫑쫑컵 전용):**
  - 엽서는 둥근 카드 상자·날짜·바닥 그림자 없이 사진만 보인다. 대기 우표와 레이스 오버레이가 같은 여백 `RaceCardPhotoInset`(7dp, 아래 정렬)을 써서 레이스 시작 때 위치가 튀지 않는다.
  - 출전 엽서는 옆에서 본 빈티지 오픈휠 레이스카(`PixelPostcardRaceCar` Canvas, 엽서 뒤에 그림)에 올라탄다. 레이스 중에는 차와 함께 75%(`RACE_RACER_SCALE`)로 사진 중심 기준 축소되고, 그림만 24dp(`RACE_RACER_LIFT_DP`) 위로 올려 차선 가운데를 달린다. 모이기·복귀 동안 크기·높이를 보간한다.
  - 관중석: 관중 배치와 같은 `raceSpectatorRowTop` 좌표로 2층 벤치·줄무늬 차양을 신문지 컷아웃(`raceNewsprintClipping`)으로 그린다.
  - 출발 신호: 무대 상단 가운데 5칸 × 3줄 빨간 신호등이 1초마다 한 칸씩 켜지고, 다섯 칸이 다 켜진 뒤 0.8초 후 모두 꺼지며 출발한다(`GalleryPlayStage` 카운트다운이 켜진 칸 수를 전달).
  - 우승 연출: 왕관과 우승 차 점프를 없앴다. 무대 상단 "오늘의 우승자" 전광판(우승 사진 + 전구 회전)이 결승~복귀 동안 걸린다(약 1.7초). 컨페티는 유지.
  - 제거: "쫑쫑컵" 팻말, 출발선 1·2·3 번호, 기존 세로 신호등, 종이 결과판 라벨.
- **유지:** 출전자 추첨·무작위 우승자·직선 3차선·출발/도착선 좌표·차선별 곡선·주행 4,200ms·결승 900ms·복귀 800ms·관중 배치와 응원·더블탭 시작. Room·저장 데이터 무변경. 동글이 쉼터는 원래 그림자 없고 상자 elevation도 0이라 외형이 같으며, 연못은 별도 경로라 영향이 없다.
- **의도적 동작 변경(사용자 요청):** 출발 대기 시간이 약 1.35초에서 약 5.8초(1초 × 5칸 + 0.8초)로 늘었다.
- **로컬 자동검증: 통과.** 매 수정 후 `compileDebugKotlin`, `GalleryPlayStageZoneTest` 10건·`GalleryPlayModeTest` 2건 실패 0, `assembleDebug`, `git diff --check`. 시각 변경만이라 전체 JVM 959건과 androidTest 컴파일은 생략했다(androidTest에서 레이스 코드 참조 0건). instrumentation 실행 0회. 테스트 추가·삭제 없음 → TEST-COVERAGE-MAP 변경 없음.
- **실기기 QA: 사용자 확인 후 마감 승인.** SM-S936N에 사용자 승인으로 `adb install -r`를 반복했다(`firstInstallTime 2026-10-05 14:19:35` 유지). 사용자 피드백을 차례로 반영해 현재 상태가 되었다.
- **남은 위험·후속 후보(승인 아님):**
  - 레이스 중 쉼터로 전환하면 진행 코루틴(key = `sessionId`)과 오버레이(`raceActive`)가 `raceEnabled`를 보지 않아, 최대 수 초간 쉼터 카드가 숨고 레이스 그림이 남을 수 있다. 코드상 위험이며 실기기 재현은 하지 않았다. 출발 대기가 길어져 노출 시간도 늘었다. 최소 수정 후보: 진행 코루틴 key에 `raceEnabled`를 추가.
  - 대기 우표의 터치·더블탭 차단 영역은 기존 카드 상자 크기(사진보다 큼) 그대로다.
  - 관중의 무작위 흔들림 때문에 일부 관중이 벤치에서 살짝 떠 보일 수 있다.
  - 명조 글꼴은 이제 쓰지 않는다(전광판은 기본 글꼴).
  - 전광판을 다음 레이스까지 유지하는 안은 미결정 후보다.
- **Git:** 위 코드 4파일(`GalleryPlayStage.kt`, `PixelPostcardRaceCar.kt`, `PostcardRaceOverlay.kt`, `PostcardRaceVenue.kt`)과 이 HANDOFF 섹션만 commit·push한다. Codex의 선행 미커밋 변경(`AGENTS.md`와 이 파일 아래의 "공통 검증·CI 종료 경계 정비" 섹션)은 working tree에만 그대로 남긴다.

---

# HANDOFF — 공통 검증·CI 종료 경계 정비

확인일: 2026-10-20. 수동 표준 모드, 담당 Codex. 이번 범위는 운영 문서 정비이며 109일차 쫑쫑컵 구현은 제외했다.

- 시작 Git: `feature/photo-sticker`, HEAD `2fa5239a4a8175ccac1b9dd89b684d65fb56504d`, origin 추적 ref 대비 0/0. tracked clean, staged 없음에서 시작했다.
- 변경: `AGENTS.md` 8절에 실제 영향별 검증·기존 결과 재사용·CI 성공 종료/실패 재검증 경계를 명시했다. 6절 STOP 보고와 9절 명시적 stage 금지를 보강했다. 기존 안전·QA·Git 승인 및 과거 기록은 유지했다.
- canonical: `%USERPROFILE%/plugins/post-card-memory-workflow/skills/post-card-memory-workflow/`의 SKILL, 공통 마감 규칙, 작업지시서, Claude/Codex 어댑터에 같은 기준 참조를 연결했다. 공통 강제 규칙의 기준은 기존 결정대로 AGENTS.md이며 새 규칙 파일은 만들지 않았다.
- CI 조사: 현행 `android-ci.yml`은 경로 제한 없는 push/pull_request에서 JVM·debug APK·instrumentation APK 컴파일을 실행한다. 현재 브랜치 protection API는 `Branch not protected`, 저장소 rulesets 조회는 빈 목록을 반환했다. CI 설정은 변경하지 않았다. 후속 후보는 문서-only 판별과 무거운 job 조건 분리이며, 적용 시 보호/required checks와 push·PR 중복 실행 조건을 다시 확인해야 한다.
- 검증 범위: 문서 검색·diff·참조 및 시나리오 A–F 정적 점검. 앱 코드·test·dependency·CI YAML 변경 없음. JVM·APK·instrumentation·실기기 QA·CI 새 실행은 일반 운영 문서 변경에 불필요해 수행하지 않는다. 과거 테스트 성공을 이번 실행 결과로 쓰지 않는다.
- 설치 상태: canonical 개정과 설치 캐시 반영은 별개다. 현재 세션의 `0.1.0+codex.20260927080957` 캐시에는 이전 emulator 지침 등 기존 차이가 남아 있다. 이번에는 cache·manifest/version·설치 설정을 변경하지 않았으며, 설치본 반영/새 세션 로딩은 미검증이다. 현재 작업은 최신 저장소 AGENTS.md를 따른다.
- Git 마감: commit/push 미승인·미실행. 최종 diff 검토 뒤 사용자의 명시적 마감 승인 필요. 완료보고 기록만을 이유로 추가 commit을 만들지 않는다.
- 보호 untracked: `.codex-config.candidate.toml`, `.kotlin/`, `app/src/main/res/drawable-nodpi/postcard_paper_fiber_tile.png`, `round_head.png`, `sheep_ranch_sheep.png`(뒤 두 파일도 같은 drawable-nodpi 경로). 수정·삭제·stage하지 않는다.

아래는 기존 작업 기록 원문이며 이번 문서 변경의 검증 결과나 새 실행 승인으로 해석하지 않는다.

# HANDOFF — 108일차 추가 3: 연잎 간 접촉 충돌 · 연쇄 반응 · 수면 연동

확인일: 2026-10-19. 수동 표준 모드("연잎 간 접촉 충돌 및 연쇄 반응 폴리싱" 작업지시서), 담당 Claude Code. 사용자 승인으로 먼저 하프톤 수면 작업을 `88a87ad`로 commit·push(CI run `39208530998` success)한 뒤 시작. 시작 origin 0/0, 보호 untracked 5종 유지.

- **조사 사실:** 연잎 위치·속도는 각 `StampCard` 안(`pondOffsetX/Y` Animatable, 비행 루프 지역 속도)에만 있고 서로의 위치를 몰랐다. 기존 이웃 밀림은 발사 순간 발사 지점 130dp 안 카드를 최대 14dp 미는 근접 효과(`lastImpulse`/`notifyLaunch`)로 실제 접촉과 무관했다. 재사용: 날아가는 카드의 비행 루프(매 프레임), 연잎별 기울기 프레임 루프, `runPondFlight`(벽 반사·물살·복귀), `addRipple`(수면 반응).
- **구현:** `PondController`에 연잎 몸체 등록부(`PondLeafBody` — 중심·반경·isFlying·isHeld, 연못일 때 `DisposableEffect`로 등록·해제)와 `resolveContacts`. 각 연잎은 기존 기울기 프레임 루프에서 화면에 보이는 중심(새총 오프셋+흔들기+기울기 이동)과 반경(칸 폭×0.45)을 갱신하고, 날아가는 연잎은 비행 루프에서 다른 연잎과 원 대 원 접촉을 판정한다(새 프레임 루프 없음). 실제로 닿아 다가갈 때만 같은 질량·반발 0.75로 충격을 나눠 쏜 쪽은 느려지고, 쉬던 연잎은 `hits`(SharedFlow)로 받아 기존 `runPondFlight`로 날아가며(비행 번호로 취소된 비행의 finally가 새 비행 상태를 끄지 않게 구분), 날고 있던 연잎은 추가 속도로 받는다. 붙잡힌 연잎은 그대로, 쏜 쪽만 벽처럼 반사. 연쇄 보호: 같은 쌍 350ms 재충돌 금지, 최대 3단계, 최소 전달 150dp/s, 전달 상한 최대 발사 속도×0.85. 충돌 지점에 세기 비례 24~48dp 물살(기존 수면 모델 그대로, 파문 상한 20개). 기존 근접 밀림은 접촉 충돌로 **대체**(충격 이중 적용 방지, `lastImpulse`/`notifyLaunch`/`PondImpulse` 제거 — 다른 사용처·테스트 없음 확인). 사용자 QA 요청으로 꾹 누를 때 그림자를 높이 10→6, 그림자색 검정 40%/20%로 옅게(API 28 미만은 높이만).
- **로컬 자동검증: 통과.** `testDebugUnitTest` 105 XML / 959 tests 실패·오류·skip 0(+11 `PondLeafContactTest`), `assembleDebug`·`assembleDebugAndroidTest`·`git diff --check` 통과. 재충돌 금지·단계 상한을 끈 변형에서 2건 실제 실패 확인 후 해시 일치 원복. instrumentation 실행 0회.
- **실기기 QA: 완료(사용자 확인).** SM-S936N `adb install -r`(`firstInstallTime 2026-10-05 14:19:35` 유지, 마지막 `lastUpdateTime 2026-10-19 15:27:58`). 접촉 시에만 충돌·충돌 방향·세기 차이·A→B→C 연쇄·충돌 물살·복귀 — "좋아, 이대로". 잡기·새총·벽 반사·흔들기·기울기·터치 물살·연못 켜고 끄기·버벅임 — 정상. 그림자 농도 — "좋아, 이대로".
- **미검증·위험:** 프레임 시간·메모리·배터리 미측정(체감만). 충돌 판정은 연잎을 원(칸 폭×0.45)으로 근사하고 확대(1.03)·부유(±3dp)는 무시한다. 쉬던 연잎의 기준 위치(`restCenterInWindow`)는 기존처럼 바깥 레이어 변형이 섞일 수 있는 기존 측정 방식 그대로다. 사용자가 끌고 있는 연잎 자체는 충돌 판정의 "쏜 쪽"이 되지 않는다(놓은 뒤 비행부터).
- **Git:** 이번 변경 — `PondController.kt`·`StampCard.kt`, 신규 `PondLeafContactTest.kt`, README·TEST-COVERAGE-MAP·이 HANDOFF. 사용자 마감 승인으로 이 파일만 명시 경로로 stage해 commit·push한다(SHA·CI는 완료보고에서 확인).

---

# HANDOFF — 108일차 추가 2 (2·3차): 연못 하프톤 수면 · 물살 · 기울기 · 수면을 타는 연잎

확인일: 2026-10-19. 시작 HEAD `26e8b74`(1차 commit, CI run `39204296715` success), origin 0/0, 보호 untracked 5종 유지. 사용자 승인: 2차 디자인 방향, 동심원은 수면 반응으로 대체. 정적 1단계를 실기기에 올렸을 때 사용자가 "배경 하프톤이 아니라 그래픽 애니메이션"을 원한다고 바로잡아, 차오름·출렁임·물살·기울기·연잎 반응을 한 흐름으로 구현하고 실기기 QA로 값을 맞췄다.

- **앱 변화:** 연못을 켜면 하늘색(`#8DB4C6` α0.55) 6dp 엇갈림 하프톤 물이 화면 바닥에서 900ms FastOutSlowIn으로 출렁이며 차오르고(수면은 상단 여백 +36dp), 2dp 푸른 윗선(`#5C8FA8` α0.9)이 수면 높이를 보여 준다. 다 차면 윗선 두 물결이 서로 반대로 흐르고 도트 면이 잔잔히 흐른다. 빈 곳 탭·자취·발사·비행·벽 충돌(`PondController.addRipple` 기존 이벤트 그대로)마다 도트 면이 원형 물살로 밀렸다 당겨지며 진해졌다 잦아든다(이벤트 수명 ×2). 청록 동심원(`PondRippleOverlay.kt`)은 삭제. 휴대폰을 기울이면 낮아진 쪽 물이 올라가고 도트가 쏠리며 멈추면 출렁이다 가라앉는다. 연잎은 자기 x 위치의 수면을 타고 오르내리고, 수면 기울기의 절반만큼 기울며, 낮아진 쪽으로 미끄러진다(카드마다 탄성·감쇠·거리 다른 스프링 → 제각각).
- **QA로 정한 값:** 물살 띠 18→24dp·감쇠 0.6→0.8s·세기 반경×0.15→0.35·진해짐 0.6→1.0("물살을 더 크게"). 기울기 감도 ×1.5(±0.6 묶음, 약 23°에서 최대), 윗선 높이 차 200dp·도트 쏠림 40dp·출렁임 1.6(최대 2.5)("더 크게" 3회 → "딱 적당"). 푸른 윗선 추가·수면 +4→+36dp("수면 높이가 눈에 안 들어온다" — 높아지는 쪽 물이 불투명 상단 바 뒤로 숨던 문제). 도트 판정을 쏠린 실제 x 윗선으로, 격자를 화면 맨 위·좌우 쏠림 여유까지 확장("하프톤이 선을 못 따라간다" → "딱 맞아"). 연잎: 같은 값 평행 이동("달걀판처럼 일렬") → 수면을 타는 높이·각도 + 카드별 스프링("자연스러워").
- **구조:** 새 `ui/gallery/PondWaterSurface.kt` — 순수 `PondWaterField`(기준 격자·인쇄 얼룩 1회 생성, 프레임마다 미리 할당한 FloatArray 3개에 크기별 좌표 채움, 객체 생성 없음) + `PondWaterSurface`(차오름 Animatable, `withFrameNanos` 루프에서 기울기 스프링·`waterTilt`·파문 정리, draw 단계만 매 프레임 무효화 — recomposition 없음, 네이티브 `drawPoints` 3번 + 재사용 Path 1개). 기울기 센서는 `rememberPondTiltInput`(TYPE_GRAVITY, 없으면 가속도계; 화면 RESUMED에서만 등록, ON_PAUSE·연못 끄기 때 해제 — 메인 갤러리 흔들기와 같은 규칙, 연못 흔들기 리스너와 별개). `PondController`에 `waterTilt`(reset에서 0)·`pruneRipples(now, lifeScale)`. `StampCard`는 위치 측정(onGloballyPositioned) **안쪽** 별도 graphicsLayer에 기울기 이동만 더해 새총·반사·복귀 계산의 기준 위치와 기존 물리 상수는 그대로. `GalleryScreen`은 오버레이 자리를 수면으로 교체. 이미지 자산 0, Room·데이터 무변경.
- **로컬 자동검증: 통과.** 최종 `testDebugUnitTest` 104 XML / 948 tests 실패·오류·skip 0(+17 `PondWaterSurfaceTest`), `assembleDebug`·`assembleDebugAndroidTest`·`git diff --check` 통과. 회귀 검출 변형(물살 끄기, 기울기 부호 뒤집기, 도트 판정·격자 되돌리기)에서 각각 실제 실패 확인 후 해시 일치 원복. 기울기 부호 변형 중 윗선 쪽 치환은 줄바꿈 때문에 적용되지 않았고 센서 변환 쪽만 검출 확인. instrumentation 실행 0회.
- **실기기 QA: 완료(사용자 확인).** SM-S936N에 사용자 승인으로 `adb install -r` 여러 차례(조정마다 같은 기기·방식 재설치, `firstInstallTime 2026-10-05 14:19:35` 유지, 마지막 `lastUpdateTime 2026-10-19 15:04:39`). 차오름·출렁임, 물살 크기, 새총·반사·흔들기 유지, 연못 켰다 끈 뒤 갤러리 정상, 버벅임 없음(체감), 기울기 크기·윗선, 도트-윗선 일치, 연잎이 수면을 타는 움직임 — 전부 정상.
- **미검증·위험:** 프레임 시간·메모리(meminfo)·배터리는 측정 안 함(체감 QA만). 연못 중 매 프레임 루프(수면 1 + 연잎 10)가 계속 돈다. 기울기 이동은 위치 측정 안쪽이라 새총 벽 반사 판정은 기울어 이동한 만큼(최대 약 30dp·연잎 높이 최대 약 80dp) 실제 그림과 어긋날 수 있다(QA에서 문제로 보이지 않음). 화면 회전 상태 기울기는 코드 변환만 하고 가로 화면 QA는 안 함.
- **Git:** 사용자 승인으로 아래 파일만 명시 경로로 stage해 commit·push한다(SHA·CI는 완료보고에서 확인). 이번 변경 — production `PondWaterSurface.kt`(신규)·`PondController.kt`·`StampCard.kt`·`GalleryScreen.kt`·`GalleryRetroClock.kt`(KDoc 링크만)·`PondRippleOverlay.kt`(삭제, `git rm`으로 index에 반영됨), test `PondWaterSurfaceTest.kt`(신규)·`GalleryMonthlyGridStructureTest.kt`, 문서 README·TEST-COVERAGE-MAP·이 HANDOFF.

---

# HANDOFF — 108일차 추가 2: 연못 전용 화면 보호(1차 완료) · 하프톤 수면(2·3차 승인 대기)

확인일: 2026-10-19. 수동 표준 모드("연못 전용 화면 보호 및 하프톤 수면 인터랙션 폴리싱" 작업지시서, 단계별 승인 게이트), 담당 Claude Code. 내장 Task 도구 없음. 시작 HEAD `234712d`(CI run `39203045468` success), origin 0/0, 보호 untracked 5종 유지.

- **1차 원인:** 갤러리 `HorizontalPager`(MONTHLY·DENSITY)가 연못 여부와 무관하게 스와이프를 허용했고, 연못은 월별 페이지 안에서만 그려져 넘기면 기억 밀도 그래프가 보였다. 그래프 페이지에서 퀵셀렉트로 연못을 켜면 연못이 안 보이는 페이지에 머물렀다.
- **1차 변경(`GalleryScreen.kt`):** `userScrollEnabled = !isPondModeOn`, 연못이 켜지면 MONTHLY로 `animateScrollToPage`, 연못 중 페이지 점만 숨김(28dp 예약 여백 유지 → grid 위치 불변). 기억 밀도 데이터·계산, 쉼터·쫑쫑컵(pager 밖 분기) 무변경. pager 기본값상 그래프 페이지는 보일 때만 구성된다.
- **1차 검증:** JVM 103 XML / 931 tests 통과(+3 `GalleryPondPageLockStructureTest`, 잠금·이동 제거 변형에서 2건 실패 확인 후 해시 일치 원복), `assembleDebug`·`assembleDebugAndroidTest`·`git diff --check` 통과. 실기기 QA 완료(사용자 확인): SM-S936N `adb install -r`(`firstInstallTime 2026-10-05 14:19:35` 유지, `lastUpdateTime 2026-10-19 14:20:11`) — 연못 중 스와이프 차단, 그래프 페이지에서 연못 켜면 월별로 이동, 끄면 스와이프·점·스크롤 복원, 세 놀이 전환 정상.
- **2·3차 조사(읽기 전용, 미구현):** 수면 자리는 `GalleryMonthlyGridPage` Box의 `PondRippleOverlay`(grid 뒤 Canvas)와 같은 층. `PondController.addRipple`이 이미 빈 곳 탭(34dp)·드래그 자취(22dp)·발사(38dp)·비행 경로(26dp)·벽 반사(34dp, 실제 충돌 지점) 이벤트를 윈도우 px로 받는다(빈 곳 터치는 Initial 패스 비소비). 이웃 밀림은 이벤트 없음. 흔들기는 `TYPE_ACCELEROMETER`를 연못 켜질 때만 `DisposableEffect`로 등록·해제. 화면 방향 고정 없음(기울기는 display rotation 변환 필요). 제안 — Canvas 도트 격자 6dp(약 8천 점, 미리 할당 FloatArray + `drawPoints`, 크기 3단계), 저채도 하늘색, 900ms FastOutSlowIn 차오름, 끌 때 즉시 사라짐, 기울기는 `TYPE_GRAVITY`+평활, 터치·충돌은 기존 `addRipple` 재사용 + 수면용 감쇠 목록. 이미지 자산 0.
- **사용자 결정:** 1차를 따로 commit·push, 2차는 제안 방향(정적 형태 먼저 실기기 확인), 3차에서 기존 청록 동심원은 수면 반응으로 대체.
- **Git:** 사용자 승인으로 1차 변경 4개(`GalleryScreen.kt`, `GalleryPondPageLockStructureTest.kt` 신규, 이 HANDOFF, TEST-COVERAGE-MAP)만 명시 경로로 stage해 commit·push한다. 이 HANDOFF는 그 commit 안에 들어가므로 SHA·CI 결과는 완료보고에서 확인한다.
- **다음:** 2차 정적 수면(도트·색·윗선) 구현 → 실기기 디자인 확인 → 차오름·출렁임. 3차(기울기·터치·충돌)는 2차 확정 후 별도 승인.

---

# HANDOFF — 108일차 추가: 놀이 모드 공통 상단 장면 퇴장 애니메이션

확인일: 2026-10-19. 수동 표준 모드(108일차 추가 작업 승인 — 108일차 범위 예외, 연못·쉼터·쫑쫑컵 공통), 담당 Claude Code. 내장 Task 도구 없음. 시작 HEAD `1970097`(연잎 작업 commit, CI run `39201899749` success — 전 step 성공), origin 0/0, 보호 untracked 5종 유지.

- **조사 사실:** 상단 장면은 갤러리 `Scaffold` topBar 기본 분기의 제목 줄 아래 `GalleryRetroClock` 한 곳이고, 시계 몸체·7세그 숫자·스누즈 손·커피 손·김이 그 함수 안의 한 덩어리다(약 134dp, 클릭 없음). 퀵셀렉트 조작용 손(`GalleryQuickSelectHands`)은 별도 레이어라 무관. 세 놀이 공통 상태는 `playMode` 하나이고, 놀이끼리 전환은 NONE을 거치지 않는다. `GalleryPlayStage`는 무대 높이(`stageHeightPx`)가 바뀌면 카드 위치를 시작 자리로 다시 잡는다(`LaunchedEffect` 키).
- **바뀐 것:** `GalleryScreen.kt`에서 `GalleryRetroClock`를 `AnimatedVisibility(visible = playMode == GalleryPlayMode.NONE)`로 감쌌다. 퇴장 = 위로 slide + 높이 shrink, 복귀 = 같은 길 slide + expand, `GALLERY_TOP_SCENE_ANIM_MS = 450`·`FastOutSlowInEasing`(`galleryTopSceneTween()`). 시계 위아래 6dp 여백도 함께 접히고 제목 줄·그 아래 구분선은 그대로. 시계 내부·퀵셀렉트·놀이 진입/종료·엽서·Room 무변경. 놀이 화면은 접힌 높이만큼 커진다.
- **로컬 자동검증: 통과.** `testDebugUnitTest` 102 XML / 928 tests 실패·오류·skip 0(+2 `GalleryTopSceneStructureTest`), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과. 첫 실행에서 새 테스트 1건이 실패 — `extractBalancedCall`이 괄호 인자까지만 잘라 trailing lambda를 못 본 테스트 fixture 문제(production 아님)로 분류해 테스트만 고쳤다. 조건을 `!isPondModeOn`으로 바꾼 변형에서 실제 실패 확인 후 백업으로 원복(해시 일치). instrumentation 실행 0회.
- **실기기 QA: 완료(사용자 확인).** SM-S936N에 사용자 승인으로 `adb install -r`(debug, `firstInstallTime 2026-10-05 14:19:35` 유지, `lastUpdateTime 2026-10-19 14:04:35`). 세 놀이 각각 켜고 끌 때 시계·양손이 함께 물러났다 복귀, 구분선·여백 어색함 없음, 놀이끼리 전환 시 복귀 없음, 복귀 첫 순간 끊김 없음, 쉼터·쫑쫑컵 진입 때 카드 떨림·튐·반복 초기화 없음, 월별 스크롤 위치 유지 — 전부 정상.
- **남은 위험:** 무대 높이 변화 중 카드 재초기화는 구조상 일어나지만(진입 순간 시작 자리라 QA에서 보이지 않음) 코드로 막지는 않았다. 시계가 숨겨지면 초 루프·김·이미지가 composition에서 빠지고 복귀 때 다시 불러온다(QA 끊김 없음, 메모리 실측 안 함).
- **Git:** 이번 변경은 `GalleryScreen.kt`·`GalleryTopSceneStructureTest.kt`(신규)·`TEST-COVERAGE-MAP.md`·이 HANDOFF 4개. 연잎 작업과 분리된 별도 commit. commit·push는 사용자 마감 승인 대기.

---

# HANDOFF — 108일차: 엽서의 연못 — 연잎 위 우표 · 최신 10장

확인일: 2026-10-19. 수동 표준 모드(108일차 작업지시서 + 추가 승인 "연못 표시 구조 변경"), 담당 Claude Code. 내장 Task 도구 없음. 시작 HEAD `a5bb5b8`(CI run `39120669199` success), origin 0/0, tracked clean, 보호 untracked 5종 유지. 시작 기준선 JVM 100 XML / 920 tests.

- **제1부 감사 사실(코드 기준):** 연못은 별도 화면이 아니라 월별 grid(`GalleryMonthlyGridPage`) 위에 켜지는 모드다. 물 그림은 없고(바닥은 갤러리 종이 타일) 청록 파문(`PondRippleOverlay`)과 ±3dp 부유만 있다. 우표는 grid 칸에 고정되고 부유·흔들기 흩어짐·새총·이웃 밀림 뒤 항상 칸으로 복귀한다. 모든 움직임은 `StampCard`의 `graphicsLayer` 하나에서 이동·회전·확대되며, 좌표는 윈도우 px, 경계는 페이지 Box 전체 + 회전 무시 축 정렬 반폭이다. `StampCard` 호출부는 `GalleryMonthlyGridItem` 연못 분기 하나뿐이고, 연못은 `GalleryPlayStage`(쉼터·쫑쫑컵 공용 무대)를 쓰지 않는다. 물리 상태는 전부 `remember`(비저장), `playMode`만 rememberSaveable.
- **바뀐 것(사용자 승인 범위):**
  - 연못을 켜면 월 헤더·장수를 숨기고, 검색·정렬과 무관하게 전체 엽서 중 `capturedAt` 최신 10장(같은 날짜는 id 큰 쪽 먼저)만 3열로 띄운다 — `PondController.kt`의 `pondPostcardsFor`/`POND_MAX_POSTCARDS`. 연못은 별도 `pondGridState`를 써서 끄면 월별 보기 스크롤 위치가 그대로 돌아온다.
  - 연못 우표의 날짜 줄 제거(월 헤더가 없어 "일"만으론 의미 없음, 사용자 선택).
  - 연못을 켤 때 검색창을 닫고 검색어를 비운다(사용자 선택).
  - 둥근 종이 받침을 연잎(`pond_lily_pad`)으로 대체. `StampCard`의 기존 `graphicsLayer` 안 `drawBehind`에서 그려 우표와 한 몸으로 움직인다(움직임·경계·터치 계산 무변경). 카드마다 `seed % 360`도 회전, 활성 그림자는 원형, 우표 여백 22dp(우표 ≈63dp ≈ 연잎 지름 59% — 첫 14dp/74%는 QA에서 "우표가 너무 커서 연잎이 잘 안 보여"로 조정).
  - 연못이 꺼진 일반 월별 보기·쉼터·쫑쫑컵 코드는 바뀌지 않았다. Room·저장 데이터 무변경.
- **자산:** `pond_lily_pad.png` 사용자 제공 원본 그대로(1254² RGBA, 2.59MB, decode 추정 6.29MB — 연못 켜진 동안만). 제안 규격 448²보다 크고 가장자리 일부에 노란 반투명 띠가 있다(IMAGE-ASSET-MAP 108일차 절). 사용자가 QA에서 현 상태로 확정 — 축소·halo 정리는 후보일 뿐 승인 아님.
- **로컬 자동검증: 통과.** 최종 상태에서 `testDebugUnitTest` 101 XML / 926 tests 실패·오류·skip 0(+6: `PondPostcardSelectionTest` 3, `GalleryMonthlyGridStructureTest` 구조 3), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과. 한 번 `processDebugResources`에서 `R.jar` 삭제 잠금(Android Studio 동시 사용 추정, 환경 실패)이 났고 1회 재시도로 성공. instrumentation 실행 0회, `connected*` 미실행. TEST-COVERAGE-MAP 갱신.
- **실기기 QA: 완료(사용자 확인).** SM-S936N(serial [승인된 실사용 기기 식별자 비공개], 1080×2340, 450dpi)에 사용자 승인으로 `adb install -r` 2회(debug, `firstInstallTime 2026-10-05 14:19:35` 유지 → 데이터 보존, 마지막 `lastUpdateTime 2026-10-19 13:44:46`). 확인: 최신 10장·월 헤더 없음, 연잎/우표 비율(22dp 여백으로 확정), 새총·벽 반사·복귀·흔들기·이웃 밀림에서 연잎과 우표 한 몸, 탭→상세→뒤로, 검색 열고 연못 켜면 검색 닫힘, 켜고 끄기 반복 시 월별 보기 정상. 메모리(meminfo) 실측 안 함.
- **남은 위험·후보(승인 아님):** 연잎 448² 축소·노란 halo 정리(MEM-OPT), 연못을 켠 채 기억밀도 페이지로 넘겨도 POND 상태·흔들기 센서가 켜져 있음, 연못 전용 BackHandler 없음, 쉼터와 연못의 "최신 10장" 선정 규칙이 두 곳에 따로 있음(쉼터 코드는 범위 밖이라 미변경).
- **Git:** 이번 변경은 production 3(`StampCard.kt`, `GalleryScreen.kt`, `PondController.kt`)·test 2(`GalleryMonthlyGridStructureTest.kt` 수정, `PondPostcardSelectionTest.kt` 신규)·자산 1(`pond_lily_pad.png` 신규)·문서 3(HANDOFF, IMAGE-ASSET-MAP, TEST-COVERAGE-MAP). commit·push는 사용자 마감 승인 대기. 승인 시 이 파일만 명시 경로로 stage하고, 이 HANDOFF는 그 commit 안에 들어가므로 commit SHA·CI 결과는 완료보고에서 확인한다.
- **다음 출발점:** 109일차 쫑쫑컵 폴리싱 — `GalleryPlayStage`, `PostcardRace*`, `GalleryPlayStageZoneTest` 기준. 오늘 시작하지 않았다.

---

# HANDOFF — 107일차 5차: 방문 달력 메모리 반복 실측 · 잔여 기술부채 감사

확인일: 2026-10-18. 수동 표준 모드(107일차 5차 작업지시서), 담당 Claude Code. 내장 Task 도구 없음. 시작 HEAD `cd75ef4`(4차 commit, CI run `39118609812` success), origin 0/0, tracked clean, `git diff --check` 통과, 보호 untracked 5종 유지. 기준선 JVM 100 suite / 920 tests.

- **달력 Graphics — A(정상 캐시) 판정, 근거는 5회 반복 중 누적 증가 없음:** SM-S936N, 설치된 4차 QA debug 빌드, 읽기 전용 `dumpsys meminfo` 3초 간격. 전체 기록 194개, 그중 marker 구간 135개, 구간 중앙값 계산에 111개(각 marker 뒤 6초 제외). 전 기록 PID 18272 유지. 열기·닫기 5회 동안 Bitmap은 194개 기록 모두 63개 / 33,332 KiB로 불변, Native Alloc 82.5~83.5MB. Graphics는 열기 113~119MB / 닫기 99~114MB에서 회차가 늘어도 커지지 않았고, 홈으로 나가면 40.5MB, 복귀 시 83.9MB(시작 83.0). GPU 쪽에서 무엇이 왜 유지되는지는 확인하지 않았다(관찰 결과만, 1세션 5회 범위). 상세 표는 `IMAGE-ASSET-MAP.md` 맨 위 "107일차 5차" 절.
- **닫힌 달력의 종이 decode — 원인 확인, 수정 안 함:** Material3 `ModalNavigationDrawer`가 닫힌 상태에서도 `drawerContent`를 구성해 `MonthlyVisitCalendar`의 `visit_calendar_paper`(1122×1402, 약 6.0MB)가 갤러리 진입 때 decode된다. 다른 화면 재사용 없음. "첫 열기까지 미루기"는 한 번도 안 연 프로세스에서만 약 6MB 이득이고, 첫 열기 프레임에 decode·첫 구성이 몰려 drawer가 끊길 위험이 있어(작업지시서의 깜빡임·지연 금지 조건) 적용하지 않았다. Graphics 잔존과도 무관.
- **코드·테스트 변경 0.** 자동 검증·빌드는 문서만 바뀌어 미실행(필요 없음). TEST-COVERAGE-MAP 변경 없음(테스트 수·범위 변화 없음). 설치·instrumentation·`connected*` 미실행. 사용자 데이터 무변경.
- **잔여 기술부채 감사(조사만):**
  - Room Migration 경고 17건: `PostcardDatabase.kt`의 `migrate` override 18개 중 17개가 매개변수 이름을 `database`로 써서 상위 `Migration.migrate(db)`와 이름이 다르다는 경고(마지막 하나는 이미 `db`). 호출은 Room 내부와 `PostcardFullMigrationChainTest`의 위치 인자뿐이라 동작 영향 0. 고치려면 이름만 `db`로 바꾸면 되지만 migration 파일이라 별도 승인 작업(SQL 무변경 diff 확인 + 구조 검증).
  - `LocalLifecycleOwner`(deprecated, `CameraScreen:89`·`DetailScreen:2359`·`GalleryScreen:276`): 새 위치는 `androidx.lifecycle.compose`라 lifecycle-runtime-compose 의존성 확인이 먼저. 동작 문제 없음.
  - `rememberTransformableState`(`CameraScreen:510`): centroid 인자 버전으로 바꾸면 핀치 확대 중심이 바뀔 수 있어 실기기 QA 필요. 동작 문제 없음.
  - AutoMirrored(`CameraScreen:346, 609` 뒤로가기 화살표): 한국어(LTR)에서는 같은 모양, RTL에서만 다르다. 우선순위 낮음.
  - Compose test v2(`PostcardBackRenderingTest`의 `createComposeRule`): v2는 dispatcher가 바뀌어 동기화가 달라질 수 있고, 이 테스트를 실기기에서 돌릴 수 없어 지금 바꾸면 검증 불가.
  - `GalleryPlayMode.SHEEP_RANCH`: Room·DataStore가 아니라 `PlayModeSaver`(rememberSaveable, 프로세스 재시작 복원용)만 이름을 저장. `GalleryPlayModeTest`가 이름 목록을 고정. 유지.
  - SAFE `ExifOrientationInstrumentedTest`: 메모리 안 3×2 Bitmap만 쓰는 테스트(파일·DB 접근 없음). 실행하려면 AGENTS.md 5절 절차(serial 확인 → 사용자 승인 → `am instrument -e class com.postcardmemory.ExifOrientationInstrumentedTest`)와 test APK 설치 승인이 필요. 실행 0회.
  - `AGENTS.md` 5절 "현재 20건 분류"는 실제 21건. 사용자 요청 전 미수정.
- **Git:** 이번 변경은 `docs/ai/IMAGE-ASSET-MAP.md`·`docs/ai/HANDOFF.md` 2개. 사용자 승인으로 이 2개만 명시 경로로 stage해 commit·push한다. 이 HANDOFF는 그 commit 안에 들어가므로 commit SHA·CI 결과는 완료보고에서 확인한다(성공 기록용 docs-only commit 없음).

---

# HANDOFF — 107일차 4차: 잔여 기술부채 — seed 극단값 · EXIF/확장자 중복 · 달력 Graphics 조사

확인일: 2026-10-18. 수동 표준 모드(107일차 4차 작업지시서), 담당 Claude Code. 내장 Task 도구 없음. 시작 HEAD `8c7a208`(3차 commit, CI run `39117114788` success), origin 0/0, tracked clean, 보호 untracked 5종 유지. 시작 기준선 JVM 98 suite / 911 tests.

- **해결 — seed 극단값:** `createPlayStageCardSpec`의 `abs(Int)`는 해시가 `Int.MIN_VALUE`일 때 음수를 남겨 `jumpEvery = 0`(걷기 루프 `walkCount % spec.jumpEvery` → ArithmeticException, 무대 화면 크래시)·`walkMillis = -48`·`pauseMillis` 음수가 됐다. 재현 입력: 엽서 id 108,841,867·index 9(자리별 최소 id ≈ 1억~38억이라 실사용 id로는 도달 불가). 수정: `playStageSeed(hash) = abs(hash.toLong())`, `PlayStageCardSpec.seed`를 Int→Long(저장 안 되는 화면 한정 값, 쓰는 곳은 걷기 위상 `currentTimeMillis() + seed` 하나). 그 밖의 모든 해시는 seed·파생값이 예전과 같다(테스트로 고정). `Int.MAX_VALUE` 해시는 id·index 조합으로 만들 수 없어 seed 함수에 직접 넣어 검사.
- **해결 — EXIF 회전 3벌:** `ImageUtils`(촬영 사진 자르기)·`PostcardImageExporter`(스티커 내보내기)·`PostcardRenderSpec`(API 28 미만 사진 렌더링)의 방향값→행렬 표는 같았고, 차이는 원본 recycle뿐(`ImageUtils`만 안 함). 새 `utils/ExifOrientation.kt`의 `exifOrientationTransform`(순수 표)·`rotateBitmapForExifOrientation`(행렬 적용, recycle 안 함)로 모으고, recycle은 호출부에 그대로 남겼다(내보내기·렌더링은 private wrapper가 기존처럼 recycle). 회전 없는 좌우 반전은 단위 행렬 `postScale(-1,1)`로 예전 `setScale(-1,1)`과 같은 행렬. `ImageUtils`의 가로세로 뒤바뀜 판정도 같은 표의 `swapsWidthAndHeight`로 바꿨다(같은 4종).
- **해결 — getFileExtension 2벌:** `MaskingTapePhotoStorage`·`PhotoStickerImageStorage`의 함수가 바이트 단위로 같았다(MIME 타입 기반, 파일 이름 무관). 순수 `imageFileExtensionForMimeType(mimeType)`(`utils/ImageFileExtension.kt`)로 모으고 호출부는 `contentResolver.getType(uri)`를 넘긴다. 확장자로 복원·정리하는 다른 경로 없음 확인. 기존 파일·이름 규칙 무변경.
- **유지/잠정 — 달력 Graphics:** 실기기 미연결이라 실측 없음. 정적 조사로는 닫혀 있어도 구성되는 달력 종이 Bitmap의 GPU 텍스처 + 월 넘김 오프스크린 레이어·drawer 그림자가 Skia 캐시에 남는 것으로 설명되어 **A(정상 캐시) 잠정**. 기존 측정이 2바퀴뿐이라 무제한 증가 없음은 미확정(IMAGE-ASSET-MAP 10절에 확정 측정 방법 기록). 코드 변경 없음.
- **테스트(+9 JVM, +1 instrumentation):** `GalleryPlayStageZoneTest` +3, `ExifOrientationTest` 3, `ImageFileExtensionTest` 3, `ExifOrientationInstrumentedTest` 1(SAFE — 메모리 안 Bitmap만, 실기기 실행 0회). seed 수정은 옛 계산으로 되돌린 변형에서 2건 실패 확인 후 원복.
- **로컬 자동검증: 통과.** `testDebugUnitTest assembleDebug assembleDebugAndroidTest` BUILD SUCCESSFUL, 100 suite / 920 tests 실패·오류·skip 0, `git diff --check` 통과. release build 미실행(로직 동등 리팩터링).
- **실기기 QA: 완료(사용자 확인).** SM-S936N에 사용자 승인으로 `adb install -r`(debug, `firstInstallTime 2026-10-05 14:19:35` 유지 → 데이터 보존, `lastUpdateTime 19:13:20`). 세로·가로 촬영 후 편집 화면 방향, 갤러리 사진으로 사진 스티커·사진 테이프 추가, 스티커가 있는 엽서 이미지 내보내기 — 셋 다 정상. SAFE `ExifOrientationInstrumentedTest`는 미실행(실행 0회). 무대 seed 수정은 실사용 id에서 값이 같아 QA 불필요.
- **문서 불일치(미수정):** `AGENTS.md` 5절 "현재 20건 분류"는 이제 21건이다. AGENTS.md는 사용자 요청 시에만 고치므로 보고만 한다.
- **보류 유지:** Room Migration 매개변수 경고 17건, `LocalLifecycleOwner`, `rememberTransformableState`, AutoMirrored, Compose test v2, `GalleryPlayMode.SHEEP_RANCH`, 달력 종이가 drawer 닫힌 동안 decode되는 구조.
- **테스트 실행 구분:** SAFE `ExifOrientationInstrumentedTest` 실기기 실행 0회(이번 승인 범위 밖), `connected*` 미실행. CI의 `assembleDebugAndroidTest`는 instrumentation **컴파일**일 뿐 실행이 아니다.
- **Git:** 사용자 승인으로 이 16개 파일(수정 11·신규 5 — 완료보고의 "17개·신규 6"은 셈 착오)만 명시 경로로 stage해 commit·push한다. 이 HANDOFF는 그 commit 안에 들어가므로 commit SHA·push·CI 결과는 여기 적지 않고 완료보고에서 확인한다(성공 기록용 docs-only commit 없음).

---

# HANDOFF — 107일차 3차: README 현행화 · 코드 클린 감사 · 놀이 무대 테스트 보강

확인일: 2026-10-18. 수동 표준 모드(107일차 3차 작업지시서), 담당 Claude Code. 내장 Task 도구 없음. 시작 HEAD `26a6fbb`(명칭 정리 commit, CI run `39114320761` success), origin 0/0, tracked clean, 보호 untracked 5종 유지. 시작 기준선 JVM 96 suite / 902 tests.

- **README:** 버전·SDK·schema 19·권한 2종·계측 20건은 실제와 일치 확인. 보강 — 문서 상태일 107일차, 놀이 갤러리 절(연못·쉼터·쫑쫑컵 동작과 비저장), 인트로 방문 소인·첫 방문 도장 손, 놀이 갤러리 코드 구조 표(`GalleryPlayStage*` 공용 / `PostcardRace*` 쫑쫑컵 / `Shelter*`는 `GalleryPlayStage.kt` 안 private 요소 / `SHEEP_RANCH` 호환 식별자), JVM 911건, 커맨드라인 빌드(Gradle 9.4.1·JDK 17, CI 동일), 실기기 `connected*` 금지 주의, 더 읽을 문서 표.
- **감사 방법:** `--rerun-tasks` 전체 컴파일 경고(28건) + 스크립트(미사용 import, 파일 안 1회만 등장하는 private 선언, production에서 선언뿐인 선언, private 함수 미사용 매개변수, 같은 이름 private 함수, 같은 값 색 상수, TODO/로그/주석 처리 코드/@Suppress) → 후보마다 실제 호출·문자열 템플릿·KDoc 링크·구조 테스트 문자열 참조를 직접 확인.
- **수정(A/B, 동작 변경 0):** 미사용 import 3(`DetailScreen` clickable, `GalleryScreen` LazyColumn — 주석에만 등장, `PostcardRaceVenue` getValue — `by` 없음), `GalleryRetroClock` deprecated `quadraticBezierTo`→`quadraticTo`(같은 API의 새 이름), 테스트의 중복 `!!` 2곳(`SealStampSessionTest`, `VisitRecordTest` — 스마트 캐스트 후), 구조 테스트 4개에 똑같이 복사된 `extractBalancedCall`(해시 동일 확인)을 `testsupport/StructureTestSource.kt`로 통합.
- **유지(D)/보류(C):** `AppIntroScreen`의 `SEAL_POSTMARK_DATE_TEXT_RATIO` import(KDoc 링크용, D) · `PondController.sequence`(구독 전달용, 주석으로 문서화, D) · `presetLabelTapeStyles`/`tapePalette`/`isOpening`/`isFullSuccess`/`OrphanFileDiagnostics`(테스트·진단 전용 공개 API, 기존 의도 문서화, D) · `Postcard.envelope*`(Room 컬럼, D) · 같은 값 색 상수 4쌍(역할이 다른 이름, D) · 기능 함수 `functionBody` 3벌(각 파일 `sourceText`에 묶여 서로 다름, D) · `ProvisionalFileTest`의 `thrown?.` 경고(`Nothing` 추론에 기댄 경고라 유지, D) · Room `Migration` 매개변수 이름 경고 17건(migration 코드라 별도 범위, C) · `LocalLifecycleOwner` 이동(lifecycle-runtime-compose 의존성 확인 필요, C) · `rememberTransformableState` centroid 버전·`Icons.AutoMirrored`·Compose test v2 rule(동작/RTL/디스패처가 바뀔 수 있음, C) · EXIF 회전 helper 3벌(`ImageUtils`/`PostcardImageExporter`/`PostcardRenderSpec`)과 `getFileExtension` 2벌(저장·내보내기 경로, JVM 검증 불가, C).
- **테스트 보강(+9):** `GalleryPlayStageZoneTest` 7건 + `GalleryPlayModeTest` 2건(보호 범위는 TEST-COVERAGE-MAP 갤러리 절). 이를 위해 `GalleryPlayStage.kt`의 `StageMovementZone`·`movementZoneFor`·`zoneBoundsX`·`stageFloorY`·`RACE_MAX_RACERS`만 private→internal(계산 무변경). 쉼터 분기 임시 변형으로 테스트 실패 확인 후 백업본으로 원복(diff로 확인).
- **로컬 자동검증: 통과.** `testDebugUnitTest assembleDebug assembleDebugAndroidTest` BUILD SUCCESSFUL, 98 suite / 911 tests 실패·오류·skip 0, `git diff --check` 통과. release build는 import·이름·가시성만 바뀌어 미실행.
- **실기기:** import 제거·같은 API 새 이름·가시성 변경·테스트/문서뿐이라 QA 불필요로 판단. 설치·instrumentation 미실행. 사용자 데이터·저장 형식 영향 없음.
- **남은 위험:** `createPlayStageCardSpec`의 `abs(hashCode())`는 해시가 `Int.MIN_VALUE`인 극단값에서 음수 seed가 될 수 있음(확률 2^-32, 동작 변경이라 미수정·기록만). 위 C 항목들은 별도 승인 작업 후보.
- **Git:** 사용자 승인으로 이번 17개 파일만 명시 경로로 stage해 commit·push. 보호 untracked 제외. CI 결과는 완료보고에서 확인(성공 기록용 docs-only commit 없음).
- **다음 출발점:** 108일차 쫑쫑컵·연못 폴리싱은 `GalleryPlayStageZoneTest`·`GalleryPlayModeTest`를 기준선으로 삼는다(구역 분기를 바꾸면 테스트와 함께 의도적으로 갱신). `GalleryPlayMode.SHEEP_RANCH`와 위 C 항목·`Int.MIN_VALUE` 극단값은 보류 유지.

---

# HANDOFF — 107일차 추가: 레거시 명칭(SheepRanch → 놀이 무대·동글이 쉼터·쫑쫑컵) 정합성 정리

확인일: 2026-10-18. 수동 표준 모드(107일차 추가 작업지시서), 담당 Claude Code. 내장 Task 도구 없음. 시작 HEAD `f8ab77f`(이미지 작업 commit, push·CI success 확인), origin 0/0, tracked clean.

- **사실관계:** 옛 `SheepRanchStage`는 동글이 쉼터(`raceEnabled=false`)와 엽서 쫑쫑컵(`raceEnabled=true`)의 **공용 무대**였다. 그래서 전부 "쉼터"로 바꾸지 않고 공용=`GalleryPlayStage*`, 쫑쫑컵 전용=`PostcardRace*`/`RaceGrass*`, 쉼터 전용=`Shelter*`/`DONGGEULI_SHELTER`로 나눴다.
- **파일 rename(git mv, 7):** `SheepRanchStage.kt`→`GalleryPlayStage.kt`, `SheepRanchCardState.kt`→`GalleryPlayStageCardState.kt`, `SheepRanchCloudLayer.kt`→`GalleryPlayStageCloudLayer.kt`, `SheepRanchRace{State,Venue,Overlay}.kt`→`PostcardRace{State,Venue,Overlay}.kt`, `quick_select_sheep_hand.png`→`quick_select_shelter_hand.png`(픽셀 무변경).
- **식별자:** `SheepRanchStage/Card`→`GalleryPlayStage/GalleryPlayStageCard`, `SheepRanchCardSpec`·`createSheepRanchCardSpec`→`PlayStageCardSpec`·`createPlayStageCardSpec`, `SheepRanchCloudLayer`→`PlayStageCloudLayer`, `SheepRanchRace{Phase,State,Venue,Overlay}`→`PostcardRace…`, `SheepRanchCardSnapshot`→`PostcardRaceCardSnapshot`, `RanchMovementZone/FULL_RANCH/ranchFloorY`→`StageMovementZone/FULL_STAGE/stageFloorY`, `RanchBackground/RanchGrass`(쫑쫑컵 전용)→`RaceGrassBackground/RaceGrass`, `RanchSage/RanchShadow/RanchStagePadding/RanchBottomReserved/RanchCardCorner/RANCH_*`→`StageFloorSage/StageCardShadow/StagePadding/StageBottomReserved/StageCardCorner/STAGE_*`, `isSheepRanchModeOn`→`isShelterModeOn`, `ranchPostcards`→`stagePostcards`, `GalleryQuickSelectItem.SHEEP_RANCH`→`DONGGEULI_SHELTER`, 애니메이션 label `ranchCardScale`→`stageCardScale`. 로직·값·순서 변경 0(diff 검토).
- **호환성 유지(C):** `GalleryPlayMode.SHEEP_RANCH` — `PlayModeSaver`가 `it.name`을 rememberSaveable에 저장하고 `valueOf`(예외 처리 없음)로 복원하므로 이름 유지 + 이유 주석. Room·DataStore·JSON·내비게이션에는 관련 식별자 없음. `PostcardRaceState`는 화면 한정(비저장).
- **주석:** 현재 동작 설명의 "양떼목장" 9곳을 동글이 쉼터/〈엽서 쫑쫑컵〉/무대 기본 바닥으로 갱신, `GalleryPlayStage` KDoc(공용 무대) 추가. 날짜가 붙은 역사 주석 `GalleryScreen.kt` "63일차 … 연못/양떼목장/쫑쫑컵"은 유지(D). "양 모서리"(=양쪽)·"양을 보여준다"(=분량)는 레거시 아님.
- **테스트:** `GalleryViewSelectionStructureTest` 기대 문자열 2곳만 새 식별자로. 96 suite / 902 tests 유지. 무대 파일을 직접 검사하는 JVM 테스트는 전후 모두 없음.
- **문서:** README(퀵셀렉트 메뉴명), DECISIONS(현 이름 병기), TEST-COVERAGE-MAP(107 식별자 정리 + 수동 확인 목록 명칭), IMAGE-ASSET-MAP 현재 절(파일·enum·컴포저블 이름). archive·과거 HANDOFF·LETTER는 역사 기록이라 무변경.
- **미사용 코드:** 새로 발견 없음(rename 대상 파일 import·호출 수 확인). 별도 정리 없음.
- **로컬 자동검증: 통과.** `testDebugUnitTest assembleDebug assembleDebugAndroidTest` BUILD SUCCESSFUL, 96 suite / 902 tests 실패·오류·skip 0, `git diff --check` 통과.
- **실기기:** 순수 이름 변경(리소스 픽셀·로직 동일)이라 실기기 QA 불필요로 판단. 설치·instrumentation 미실행.
- **작업 중 사고(복구 완료):** diff 확인용 `git add -N .`이 보호 untracked 5종을 intent-to-add로 index에 올림 → 즉시 `git rm --cached`로 해제. 디스크 파일 무변경(크기 확인), 다시 untracked.
- **Git:** 사용자 승인으로 이번 16개 파일만 명시 경로로 stage해 commit·push. 보호 untracked 제외. CI 결과는 완료보고에서 확인(성공 기록용 docs-only commit 없음). `GalleryPlayMode.SHEEP_RANCH` 변경·상태 복원 매핑은 별도 작업으로 보류.
- **후속 후보(승인 아님):** `GalleryPlayMode.SHEEP_RANCH`를 바꾸려면 `PlayModeSaver` 복원에 옛 이름 매핑/`runCatching` 추가가 먼저 필요. 108일차 쫑쫑컵 작업은 새 이름(`PostcardRace*`, `GalleryPlayStage`) 기준.

---

# HANDOFF — 107일차: 이미지 자산 재감사 · 실기기 메모리 기준선 · 월 라벨 띠 축소

확인일: 2026-10-18. 수동 표준 모드(107일차 작업지시서), 담당 Claude Code. 내장 Task 도구 없음. 시작 `feature/photo-sticker` HEAD `a3bf24d`, origin 0/0(fetch 후), tracked clean, `git diff --check` 통과. 보호 untracked(`.codex-config.candidate.toml`, `.kotlin/`, fiber·round_head·sheep PNG) 무변경.

- **상세 수치:** `IMAGE-ASSET-MAP.md` 맨 위 "107일차" 절.
- **1부 재감사(34장):** 표시 대비 과대이면서 갤러리 상주인 자산은 `gallery_date_paper_strip` 1장뿐. 나머지는 적정(A) 또는 APK-only(B: 앱 아이콘, 도장·핀셋 손 — 사용자가 이번 제외) 또는 결합 보류(D: editor_label_peek, 도장 실루엣). C2PA `caBX` 메타데이터는 aapt가 이미 제거해 APK 이득 0.
- **2부 기준선(실기기, 106일차 빌드):** 갤러리 Bitmap 31,516 KiB(104일차 값 유지), 편집 13,771, 갤러리 복귀 34,563, 동글이 쉼터 35,463 KiB(+0.9MB = 동글이 한 장 공유). PID 유지, 2바퀴 누수성 증가 없음.
- **3부 변경(사용자 승인 ①만):** `gallery_date_paper_strip.png` 2172×724 → **1086×362**(1,208,965 → 300,671 B). `GalleryScreen.kt` crop 상수를 새 자산 실측값 (44,86)/1006×189로, `PaperLabelSubcategoryNav.kt` sample 4→2 + 같은 기준 crop(편집 decode 543×181 동일). 다른 코드·테스트 무변경.
- **4부 재측정:** 갤러리·복귀·쉼터 Bitmap 모두 **−4,607 KiB(−4.50MB)**, 계산 예상과 정확히 일치. 편집 Bitmap 무변화. release APK 40,599,253 → **39,730,981 B(−868,272)**.
  - 한계: Graphics·TOTAL PSS는 After가 오히려 조금 높게 나왔으나(갤러리 시작 PSS 249.5→258.0, Graphics 86.5→93.1MB) GPU 캐시 변동이 커서 개선/악화 판단에 쓰지 않음. 샘플 수 Before 180 / After 142(After 체류가 약간 짧음). APK Before는 10-16 빌드(같은 HEAD 재빌드 아님, APK 안 띠 항목 차이 −868,271 B와 1B 차이).
- **로컬 자동검증: 통과.** `testDebugUnitTest assembleDebug assembleRelease` BUILD SUCCESSFUL, 96 suite / 902 tests 실패·오류·skip 0, `git diff --check` 통과. TEST-COVERAGE-MAP 변경 없음(테스트 수·의미 불변, 상수 고정 테스트 없음).
- **실사용 기기 instrumentation:** 불필요(미실행).
- **실기기 감각 QA: 완료.** 사용자 승인 후 `adb -s [승인된 실사용 기기 식별자 비공개] install -r` debug Success(firstInstallTime 2026-10-05 유지). 사용자가 갤러리 월 라벨·편집 선택줄 라벨 "전이랑 똑같다" 확인.
- **Git:** 사용자 승인으로 이번 범위(PNG 1, Kotlin 2, IMAGE-ASSET-MAP, 이 HANDOFF)만 명시 stage해 commit·push. 보호 untracked 제외. CI 결과는 완료보고에서 확인(성공 기록용 docs-only commit 없음).
- **후속(승인 아님):** 앱 아이콘 432² 축소(APK만), 도장·핀셋 손 소폭 축소(APK만), editor_label_peek 627² + crop 상수, 달력 GPU 잔존 원인. 108일차 예정: 쫑쫑컵·연못 폴리싱(107과 분리).

---

# HANDOFF — 106일차: 동글이 쉼터 외형 폴리싱(날짜·그림자 제거, 종이 질감 바닥)

확인일: 2026-10-17. 수동 표준 모드(106일차 작업지시서), 담당 Claude Code. 내장 Task 도구 없음. 시작 `feature/photo-sticker` HEAD `ae46b32`, origin 0/0(fetch 후), tracked clean, `git diff --check` 통과. 보호 untracked(`.codex-config.candidate.toml`, `.kotlin/`, fiber·round_head·sheep PNG) 무변경.

- **변경 파일: `SheepRanchStage.kt` 1개.** 공용 `StampCardContent`·`SheepRanchRace*`·`SheepRanchCloudLayer`·테스트 무변경.
  - **날짜 제거:** 쉼터 전용 private `DonggeuliCardContent`의 하단 날짜 `Text`만 삭제(엽서 레이어는 기존 `dateLabelOverride = ""` 유지). 다른 화면 날짜 영향 없음.
  - **그림자 제거:** 카드 바닥 타원 그림자 Box를 `!characterAppearance`(= 쫑쫑컵 모드)일 때만 그림. 쫑쫑컵 그림자·카드 elevation 계산 그대로.
  - **바닥 질감:** `raceEnabled`면 기존 `RanchBackground` 그대로, 쉼터면 새 `ShelterPaperBackground`(Canvas `drawWithCache`, 고정 시드 106): 화면 전체 옅은 종이 섬유, 물결형 불규칙 풀밭 경계 + 굵기·끊김 다른 펜 획, 바닥에 바랜 인쇄 망점(아래로 갈수록 촘촘), 연두·회녹 옅은 얼룩 7개, 2~3가닥 중성펜 풀 22포기. 새 이미지 자원 없음.
  - 이동·점프·낙하·들기·떨림·늘이기·복귀·탭 이동 로직 무변경.
- **로컬 자동검증: 통과.** `testDebugUnitTest assembleDebug` 성공, XML 96 suite / 902 tests 실패·오류·skip 0. TEST-COVERAGE-MAP 변경 없음(테스트 수·의미 불변, 해당 파일 참조 테스트 없음).
- **실사용 기기 instrumentation:** 불필요(미실행).
- **실기기 감각 QA: 완료.** 사용자 승인 후 `adb -s [승인된 실사용 기기 식별자 비공개] install -r` debug APK 설치 Success(firstInstallTime 2026-10-05 유지 = 재설치·데이터 삭제 없음). 사용자가 날짜·그림자·바닥 질감·놀이 동작·쫑쫑컵 확인 완료 후 commit/push 승인.
- **Git:** 이번 범위(`SheepRanchStage.kt`, 이 HANDOFF)만 명시 stage해 commit·push. 보호 untracked 제외. release build는 이번 변경이 Kotlin UI 1파일이라 생략. CI 결과는 완료보고에서 확인(성공 기록용 docs-only commit 없음).
- **후속(승인 아님, 107일차 이후 후보):** SheepRanch 리브랜딩/rename, Quick Select 양 이미지 의미 교체, 보호 PNG 정리 판단, 사용자 제안 「착지 햅틱 + 작은 파문」(사용자가 놓아 떨어질 때만·쉼터 한정·정적 형태 먼저 승인 권장, 미착수).

---

# HANDOFF — 105일차 최종 마감: 이미지 2장 다이어트 + IMAGE-ASSET-STANDARD 저장소 반영

확인일: 2026-10-16. 수동 표준 모드, 담당 Claude Code. 시작 `feature/photo-sticker` HEAD `e952184`, origin 0/0, tracked clean.

- **다이어트(2장만, 캔버스 전체 정비례 축소·crop/이동/코드 변경 없음):** `donggeuli_arms_up` 720²→**480²**, 427,339→**190,972 B**(decode 추정 2.07→0.92MB, 최대 10장 동시). `tape_press_hand` 1254²→**1024²**, 1,724,028→**1,125,904 B**(decode 추정 6.29→4.19MB). 2장 합 −834,491 B. 정규화 bbox·손가락 중심 비율 일치(오차 ≤0.002), alpha 유지, 고립 점 증가 없음, halo 없음(edge 확대 확인). editor_label_peek 등 나머지는 유지.
- **APK:** 로컬 release 41,392,553(22:59, 다이어트 전) → **40,599,253 B**(−793,300). 두 빌드 모두 보호 untracked PNG 3장(4,859,098 B, Stored)을 포함한 같은 조건. clean 기준 추정 ≈35.74MB(측정 아님). 104일차 값과 직접 비교 불가.
- **로컬 자동검증: 통과.** `testDebugUnitTest assembleDebug assembleRelease` BUILD SUCCESSFUL, 96 suite / 902 tests 실패·오류·skip 0. TEST-COVERAGE-MAP 변경 없음(테스트 수·의미 불변).
- **IMAGE-ASSET-STANDARD.md: 저장소 정식 추가.** 2절 프리셋(실사·캐릭터·활자, 공통 금지, 고정 블록), 6절 자산당 독립 프롬프트, 7절 좌표 의존 조사가 오늘 운영 기준과 충돌 없음을 확인. 크기 값은 104일차 기록이라는 기존 고지에 MAP 105일차 절 링크 1문장만 추가.
- **IMAGE-ASSET-MAP:** 105일차 절의 두 행·합계(21장 현재 9,822,008 B) 갱신.
- **실기기 감각 QA: 완료.** 사용자 승인 후 `adb -s [승인된 실사용 기기 식별자 비공개] install -r` debug APK 설치 Success(firstInstallTime 2026-10-05 유지 = 재설치·데이터 삭제 없음). 사용자가 동글이 쉼터·테이프 누르기 확인 완료 후 commit/push 승인.
- **Git:** 이번 범위(PNG 2장, IMAGE-ASSET-STANDARD.md 신규, IMAGE-ASSET-MAP, 이 HANDOFF)만 명시 stage. 보호 untracked(`.codex-config.candidate.toml`, `.kotlin/`, fiber·round_head·sheep PNG) 제외. CI 결과는 완료보고에서 확인(성공 기록용 docs-only commit 없음).
- **105일차 이미지 작업: 종료.** 남은 후보(승인 아님): 미사용 `ic_launcher_foreground.png`·보호 PNG 3장 정리 판단, editor_label_peek 627² 다이어트(코드 상수 변경 필요), workflow 설치본 반영 보류.

---

# HANDOFF — 105일차 마지막: 실사 인쇄물 오림 질감 자원 21장 적용 · 실기기 QA 완료

## 마감(현재 상태)

- **실기기 감각 QA: 완료.** 사용자가 5차 스누즈 손까지 실기기 확인 완료("완벽해") 후 MAP 갱신·commit·push 승인.
- **IMAGE-ASSET-MAP: 갱신 완료**(상단 "105일차 마지막" 절에 21장 현재 크기·정렬·코드 결합 사실). TEST-COVERAGE-MAP 변경 없음.
- **Git:** 이번 작업 파일(PNG 21, Kotlin 3, IMAGE-ASSET-MAP, 이 HANDOFF)만 명시 stage해 commit·push. HANDOFF의 기존 미커밋 기록(이미지 생성 프리셋 문서 보강, 104일차 3부)은 같은 파일 안에 있어 함께 포함됨. IMAGE-ASSET-STANDARD.md·`.codex-config.candidate.toml`·`.kotlin/`·보호 PNG 3장(fiber, round_head, sheep_ranch_sheep)은 제외. CI 결과는 완료보고에서 확인(성공 기록용 docs-only commit 없음).
- **실사용 기기 instrumentation:** 미실행(불필요).
- **다음 후보(승인 아님):** IMAGE-ASSET-STANDARD.md 커밋 여부와 workflow 설치 반영 보류 해소, 미사용 보호 자원 정리 판단.

## 4차(현재 상태) — 시계 몸체 재교체(숫자 윗부분 걸림)

- **사유:** 사용자 실기기 확인에서 3차 시계 창(42.6dp)에 시간 윗부분이 간당간당하게 걸림. 사용자가 창을 키운 몸체를 새로 제작(원본 사본 scratchpad `round4/`).
- **적용:** 1697×927→**720×394**(377,197 B). 밝은 창 원본 x 104~1595, y 267~730 → **147.6×46dp**(숫자 묶음 약 42dp 대비 위아래 약 2dp 여유). `GalleryRetroClock.kt` 숫자창 START **10.3** / TOP **26.5** / WIDTH **147.6** / HEIGHT **46**dp + 주석. 새 스누즈 버튼 윗면 y≈10%라 스누즈 손(3차 사용자 원본)을 접촉점 (0.960,0.534)로 재정렬, 480×360(96,759 B). PC 합성: 손끝-버튼, 창-숫자 묶음 여유 확인.
- **검증(4차):** `testDebugUnitTest assembleDebug assembleRelease` BUILD SUCCESSFUL, 96 suite / 902 tests 실패 0. 로컬 release APK 41,392,553 B.
- **실기기 감각 QA:** 시계·편지 손은 사용자 확인 완료. 아래 3차 이하는 역사 기록.
- **5차 — 스누즈 손 손목 잘림:** 원인은 이미지가 아니라 시계 장면 상자(높이 122dp, `clipToBounds`)의 윗변에서 왼쪽 위로 올라가는 팔이 가로로 잘리는 구도. 3차 사용자 원본을 손끝 (1397,925) 기준 **−15° 회전**해 팔이 화면 왼쪽 끝으로 빠지게 함(접촉점 0.960,0.534 유지), 480×360(97,809 B). 코드 변경 없음. 사용자 선택(1번) 적용. `testDebugUnitTest assembleDebug` 통과(902/0). **스누즈 손 실기기 재확인 대기.**

## 3차(역사) — 실기기 1차 QA 후 3장 재교체

- **사용자 실기기 QA(1차):** 21장 중 아래 3장 외 "나머지는 다 자연스럽다"고 확인. 문제 3장은 사용자가 새로 만들어 교체: 스누즈 손(좌상단 손목 잘림이 보임), 편지 손(흰 테두리 어색), 시계 몸체(창 비율이 좁음). 원본 사본 scratchpad `round3/`.
- **적용:** 시계 몸체 1697×927→**720×394**(364,772 B). 스누즈 손 1448×1086, 팔이 왼쪽 끝에서 잘린 구도라 ×1.0 이동만으로 손끝 (1397,925)을 접촉점(0.960,0.575)에 → **480×360**(101,175 B). 편지 손 카드 폭 537→×0.968 정규화 → **720²**(362,300 B).
- **코드:** `GalleryRetroClock.kt` 숫자창 상수를 새 밝은 창 실측(원본 x126~1571, y282~711)으로 START 14.5→**12.5**, TOP 28.6→**28**, WIDTH 141→**143**, HEIGHT 44→**42.6**dp + 관련 주석 2곳. `GalleryQuickSelectFan.kt` FUTURE_MAILBOX 블록 → **243/474/763/799**. PC 합성: 손끝-새 스누즈 버튼, 숫자창-밝은 창 일치, 편지 카드-테두리 일치.
- **검증(3차):** `testDebugUnitTest assembleDebug assembleRelease` BUILD SUCCESSFUL, 96 suite / 902 tests 실패 0, `git diff --check` 통과. 변경 PNG 21장 합 11,673,884→**10,648,490 B(−1,025,394)**. 로컬 release APK 41,398,849 B(로컬 untracked 포함 빌드).
- **코드 변경 총 3파일:** `GalleryQuickSelectFan.kt`, `GalleryRandomPostcardOverlay.kt`, `GalleryRetroClock.kt`.
- **실기기 감각 QA: 재교체 3장(시계 숫자·날짜 창 안 정렬, 스누즈 손, 편지 손) 재확인 대기.** 나머지 18장은 사용자 확인 완료. IMAGE-ASSET-MAP 갱신은 재확인 후. 아래 2차·1차는 역사 기록.

## 2차(역사) — STOP 3장 재제작본 적용

- **사용자 재제작 3장 적용:** `home_clock_collage_body` 1695×928→**720×394**(396,436 B), `donggeuli_arms_up` 1254²→**720²**(427,339 B), `gallery_pick_hand` **1254² 그대로**(1,357,720 B, 픽셀 무변경). 재제작본 원본 사본은 scratchpad `round2/`.
- **시계:** 새 밝은 창 x 8.0~91.9%, y 35.1~76.6% → 약 141×38dp(1차 32dp). 코드 숫자창(14.5,28.6/141×44dp)과 중심 차 약 0.8dp, 상수 미변경. 시·분·날짜 실제 잉크 높이 약 42dp 추정이라 위아래 약 2dp 창 테두리에 걸칠 수 있음 → **실기기 QA 판단 항목**. 새 스누즈 버튼 윗면 y≈14%라 스누즈 손을 다시 정렬(손 canvas 접촉점 0.960,0.575; 480×360, 118,531 B). PC 합성에서 손끝-버튼 접촉 확인.
- **동글이:** 주먹 중심 x 23.9%/76.2%, y 21% → 사진(0.50C, 아래변 0.20C) 아래 양 모서리를 주먹이 덮음(PC 합성 확인). 코드 미변경.
- **랜덤 엽서 손:** 아래에서 올라와 검지(위)·엄지(아래)로 집는 자세. 집는 점 (445,190)이라 캔버스 이동 시 팔이 오른쪽에서 잘림 → `GalleryRandomPostcardOverlay.kt` `RANDOM_OVERLAY_HAND_ANCHOR_X/Y` 0.670/0.223 → **0.355/0.152** 및 관련 주석 2곳만 수정. 손이 엽서 왼쪽 아래 귀퉁이를 집고 팔이 화면 아래로 이어짐(384×760dp 가정 합성 확인). 크기 계산식·clamp 미변경.
- **검증(2차):** `testDebugUnitTest assembleDebug assembleRelease` BUILD SUCCESSFUL, 96 suite / 902 tests 실패 0, `git diff --check` 통과. 변경 PNG 21장 합 11,673,884→**10,738,996 B(−934,888)**. 로컬 release APK 41,463,049 B(로컬 untracked round_head·sheep·fiber 포함 빌드라 104일차 40,557,565 B와 같은 조건 비교 아님).
- **코드 변경 총 2파일:** `GalleryQuickSelectFan.kt`(블록 5줄+주석), `GalleryRandomPostcardOverlay.kt`(앵커 2값+주석).
- **실기기 감각 QA: 대기.** 아래 1차 기록의 STOP 항목은 이 2차로 해소됨(역사 기록). IMAGE-ASSET-MAP 갱신은 QA 후.

## 1차 기록(역사) — 18/21 적용 · 3장 STOP

확인일: 2026-10-16. 수동 표준 모드(105일차 마지막 작업지시서), 담당 Claude Code. 내장 Task 도구 없음.

- **시작/현재 Git:** `feature/photo-sticker`, HEAD `b77c156`, origin 추적 ref 대비 0/0(fetch 미실행). 시작 시 사용자가 21개 PNG를 res에 같은 이름으로 덮어써 둔 상태였고, HANDOFF의 기존 미커밋 25줄(아래 두 기록)은 손대지 않았어. 사용자 원본 21장은 세션 scratchpad `new_original/`, HEAD 원본은 `old_head/`에 사본(임시 폴더라 영구 백업 아님). commit/push 미승인·미실행.
- **적용 18장(캔버스 정렬·리사이즈만, 질감/형태 리터칭 없음):** cutout 7장 → 긴 변 314(photo·sticker·stamp 314², background·tape·doodle 314×236, text 314×209; 로더 alpha bbox crop이 맞춤). 커피 손 1086×1448→450×600. 퀵메뉴 5장 1254²→720²(river ×0.958, checker ×0.871로 카드 폭 ≈520 논리px 정규화, 카드 중심 기준). 핀셋 손 이동(+51,−1.5)으로 집게 사이를 기존 ANCHOR(0.297,0.045)에. 테이프 손 이동(+141,−4)으로 손가락 띠 중심을 ANCHOR(0.399,0.259)에. 도장 손 ×1.4(손잡이가 주먹에 들어가는 점 (725,335)→ANCHOR(575.6,540.5), 기존 손 크기와 맞춤). 빠끔이 ×0.678로 그림 bbox를 기존 crop(376,352/720×656) 안 앞발 바닥 y1006에. 스누즈 손 ×1.12로 손끝을 기존 접촉점(손 canvas 0.960,0.515)에, 480×360. 모든 결과 실제 alpha, 고립 점 0~5px, 반투명 가장자리 채도 번짐 지표 0~6.
- **코드 변경 1곳:** `GalleryQuickSelectFan.kt` `GalleryQuickSelectItem` 블록 좌표 5줄(1254 논리). 새 카드가 기존 좌표와 위치·크기가 달라 활성 테두리·터치·부채 회전 중심을 맞추려면 필요. CAMERA 189/402/703/759, FUTURE_MAILBOX 244/415/769/742, POND 212/430/733/803, SHEEP_RANCH 240/454/763/810, RACE 232/432/752/801. 카드가 2~3.5° 기울고 원근이 있어 축 정렬 테두리와 모서리가 1~2dp 어긋날 수 있음(QA 항목). 다른 상수·Room·저장 변경 없음.
- **STOP 3장(파일은 사용자 원본 그대로 res에 남김, 미적용·미리사이즈):**
  - `home_clock_collage_body`(1695×928): 새 밝은 창이 x 9.97~90.4%, y 39.5~74.1% → 화면 약 135×32dp. 코드 숫자창 141×44dp(시·분·날짜)보다 낮아 날짜 줄이 어두운 테두리로 넘침. 캔버스 확대는 폭이 넘쳐 불가. 새 스누즈 버튼 y 14.5~22%라 기존 손끝(9%)과도 약 5dp 뜸. 재개: 창 높이 ≥ 몸체의 약 48%인 새 이미지, 또는 숫자 크기/몸체 크기 코드 변경(제품 판단).
  - `gallery_pick_hand`: 옆(오른쪽)에서 뻗어 아래로 집는 자세. 현재 연출은 화면 아래에서 올라와 엽서 아랫변 왼쪽 귀퉁이를 집는 구조(앵커 0.670,0.223 + 화면 하단 기준 크기). 그대로 두면 팔이 엽서를 가로질러 덮음. 재개: 아래에서 올라오는 새 이미지, 또는 회전 적용/연출 코드 변경(사용자 판단).
  - `donggeuli_arms_up`(1254²): 양 주먹 간격이 캔버스 73.5%로 기존 55.6%보다 넓어 사진(0.50C) 아래 모서리에 닿지 않음. 0.85 축소 시안은 더 떨어짐(scratchpad `mark/dong_*.png`). 재개: 주먹 간격 ≈55%인 새 이미지, 또는 사진 크기·위치 코드 변경(제품 판단).
- **로컬 자동검증: 통과.** Gradle 9.4.1 + Android Studio JBR. 관련 3클래스 선행 통과 후 `testDebugUnitTest assembleDebug assembleRelease` BUILD SUCCESSFUL, XML 96 suite / 902 tests, 실패·오류·skip 0. `git diff --check` 통과. PC 합성 확인: 스누즈 손끝-기존 시계 버튼 접촉, 커피 김 시작점-컵 입구, 퀵메뉴 카드-새 블록 사각형, 핀셋·도장·테이프 앵커, 빠끔이 crop.
- **용량:** 적용 18장 원본 합 HEAD 대비 −811,335 B. STOP 3장(원본 크기 유지)까지 포함한 변경 PNG 21장 합 11,673,884→14,466,011 B. 로컬 release APK 44,646,897 B(104일차 기록 40,557,565 B 대비 증가분은 STOP 3장과 로컬 untracked round_head/sheep 포함 효과, 같은 조건 비교 아님).
- **실사용 기기 instrumentation: 미실행(불필요). 실기기 감각 QA: 대기.** 조사 시 `adb devices` 연결 기기 없음 → 설치·기기 명령 미실행. **앱 삭제 후 재설치 금지.**
- **TEST-COVERAGE-MAP: 변경 없음.** 테스트 수·파일·의미 변화 없음(enum 값만 변경, 기존 경계·겹침 테스트가 새 값 통과). IMAGE-ASSET-MAP 사실 갱신은 QA·STOP 결정 후로 보류.
- **다음 행동:** ① 사용자 실기기 QA(갤러리·퀵메뉴 5종·편집 기능줄·빠끔이·핀셋 3기능·테이프·도장·앱 인트로·스누즈/커피) ② STOP 3장 결정 ③ MAP 갱신 ④ 승인 시 commit/push·CI.

---

# HANDOFF — 2026-10-16 이미지 생성 프리셋 문서 보강

- **범위/완료:** 사용자 제공 생성 테스트 결론으로 `IMAGE-ASSET-STANDARD.md` 2절에 「실사 인쇄물 오림 질감」과 캐릭터·활자 하위 프리셋을 명시했어. 사진 한 장→인쇄→한 조각 오림, 고정 영문 핵심/인쇄/금지 블록, 참조 해석·적용 제외를 추가하고 6·7절의 독립 프롬프트·정확한 배치 조사 규칙을 보강했어. 과거 기술 수치에는 조사 시점을 명시했어.
- **canonical 연결:** `%USERPROFILE%/plugins/post-card-memory-workflow/skills/post-card-memory-workflow/references/image-asset-workflow.md`만 수정. STANDARD의 프리셋 원문을 자산별로 재사용하고 실사/캐릭터/활자/적용 제외를 선택하게 했어. 기존 SKILL 진입 연결은 유지했어.
- **Git/보존:** 시작 HEAD `b77c156`, `feature/photo-sticker`, 로컬 origin 추적 ref 대비 0/0. 시작 때 PNG 21개와 HANDOFF가 이미 수정돼 있었고 STANDARD도 기존 untracked였어. 기존 PNG·보호/기타 untracked 및 이전 기록을 보존했어. 이번 작업의 앱 코드·이미지 변경은 0이며 commit/push 미승인·미실행이야.
- **검증:** 프리셋/예외/금지/독립 출력/좌표 조사 문구와 링크·공백 검사, 자원 전체 전후 hash 일치 확인. 공식 skill quick_validate는 `yaml` 모듈 부재로 실행 불가. 생성 품질 재시험·앱 build/test·실기기 명령·QA는 이번 문서 작업에서 실행하지 않았어. TEST-COVERAGE-MAP 변경 없음.
- **설치 상태:** 이번에는 cache·manifest·version·설치 장부를 변경하지 않았어. 앞선 canonical 설치 반영 보류를 해제하거나 새 세션 로딩을 검증한 작업이 아니야. 설치본에 새 프리셋 경로가 반영됐다고 간주하지 않아.

---

# HANDOFF — 105일차 동글이 쉼터: 구현·자동검증·사용자 실기기 확인 완료

확인일: 2026-10-16. 사용자 제공 `donggeuli_arms_up.png`로 재개. 좁은 중앙 슬롯 방식은 사용하지 않고, 양팔 위에 엽서를 드는 첫 시안으로 수정했어. 수동 표준 모드, 담당 Codex.

- **구현/Git:** 시작 `feature/photo-sticker`, `e8ab9c9`, origin 추적 ref 대비 0/0. 사용자 실기기 확인 및 Git 승인 후 **`db2278a`**로 구현 7개 파일 commit·push 완료. 104일차 3부 HANDOFF 미커밋 기록, IMAGE-ASSET-STANDARD.md, 설정·보호 및 이전 시안 PNG는 제외·보존했어. 문서 마감 commit은 Git log로 확인해.
- **구현 완료:** 기존 직사각 상자 W=92/84/76dp, H=W+36dp 유지. `characterAppearance = !raceEnabled` → `DonggeuliCardContent`. 캐릭터 C=0.90W, top=H−14dp−C. 사진 P=0.50C(41.4/37.8/34.2dp), 가로 중앙, top=캐릭터top+0.20C−P. 톱니 사진/편지 배지를 먼저 그리고 캐릭터 PNG를 앞에 겹쳐 손끝이 사진 하단 양 모서리를 덮게 배치. 사용자 실기기 확인 완료. 날짜는 하단 별도 8sp yyyy-MM-dd Text, 한 줄 말줄임.
- **이미지:** `drawable-nodpi/donggeuli_arms_up.png` 1254² RGBA → 720² RGBA, 477,088 B. PArgb + HighQualityBicubic, 비율/canvas 유지, crop/tint 없음. 최종 alpha 0~255, 투명 319,845px, alpha>16 bbox `(134,60)..(599,679)`. 재구도/새 이미지 생성 없음. 기존 sheep/round_head PNG는 미사용 연결 상태로 파일 보존.
- **기능 보존:** 기존 motion/바닥 그림자/gesture 원문 비교 PASS. 배회·점프·들기·떨림·늘이기·복귀·탭 callback·직사각 hit·z-order·ranchFloorY·하단 예약·최신10장·미래 우체통 제외·DB/저장/레이스 로직 미변경. 캐릭터/사진/날짜가 부모 transform을 함께 받음. 쫑쫑컵은 기존 카드 외형/10sp 날짜/7dp padding/elevation 분기 유지.
- **이름/메뉴:** 이전 차수에서 사용자 노출 명칭/접근성/문자열 테스트는 동글이 쉼터로 변경 완료. 내부 enum/파일명 유지. quick select는 새 전용 손 자원이 없어 기존 sheep hand 유지, 매핑은 GalleryScreen.kt의 handResId(). 이번에 메뉴 자원 생성/덮어쓰기 없음.
- **빌드 실패 원인 확인 및 해소:** 격리 Gradle은 `CodexSandboxOffline/.gradle` 사용, Google 저장소 요청에 `java.net.SocketException: Permission denied: getsockopt`. 그 결과 settings foojay plugin 해석에서 실패했어. 설정/dependency 변경 없이 승인된 권한 실행으로 사용자 환경에서 빌드·테스트 재실행, 성공. 이전 실패 기록은 당시 격리 실행 결과로 남기며 프로젝트 코드 오류로 보지 않아.
- **로컬 자동검증: 통과.** 설치 Gradle 9.4.1 + Android Studio JBR, `:app:assembleDebug :app:testDebugUnitTest` BUILD SUCCESSFUL(exit 0, 3m9s). 최신 XML 96 suite / 902 tests, 실패/오류/skip 0. GalleryViewSelectionStructureTest 11, GalleryQuickSelectFanTest 14 포함. APK `app/build/outputs/apk/debug/app-debug.apk`(2026-10-16 17:50 생성). git diff --check 통과. build/dependency 수정 없음.
- **TEST-COVERAGE-MAP: 갱신 완료.** 앞선 명칭 기대값 변경과 현재 합성 렌더 QA 공백 및 최신 실행 결과 반영. 테스트 수/파일/의미 추가 변경 없음. 실제 손끝 접촉·사진/배지/날짜 가독성·늘이기 인상은 자동 보호 밖.
- **실사용 기기 instrumentation: 미실행. 실기기 감각 QA: 사용자 확인 완료(2026-10-16).** 사용자가 "좋아 실기기 확인 완료했어 커밋, 푸시 진행하고 인수인계서 갱신해줘"라고 확인·승인했어. Codex 설치·기기 명령·emulator 사용 없음. 로컬 compiler/session 산출물 수동 편집/삭제/stage 없음.
- **GitHub Actions CI: 실행·통과.** `db2278a`의 [Android CI run 38877394320](https://github.com/KimJinha-JJin/post-card-memory/actions/runs/38877394320) success, build-and-test 4m36s. JVM 테스트/debug APK/instrumentation APK 컴파일 모두 성공. 실제 instrumentation 실행은 아니야. 이 결과만 기록하는 별도 문서 마감 commit/push 뒤의 CI 상태는 완료보고에서 구분하며, 문서-only 성공 기록 때문에 추가 문서 커밋을 반복하지 않아.
- **남는 작업트리:** 104일차 3부 HANDOFF 15줄은 기존 미커밋 기록 그대로 보존. IMAGE-ASSET-STANDARD.md, .codex-config.candidate.toml, .kotlin/errors 로그, postcard_paper_fiber_tile.png, round_head.png, sheep_ranch_sheep.png 및 .claude 로컬 설정은 이번 Git 마감에 포함하지 않음. .claude 설정은 사용자 global ignore와 격리 환경 차이에 따라 status 표시가 다를 수 있으나 파일은 존재 확인. 새 작업 시작 시 실제 상태 재확인.
- **남은 후속 후보(구현 승인 아님):** quick select 양 그림을 새 동글이 손 자원으로 교체. 신규 이미지 제공 후 기존 부채 논리 좌표/블록/터치 구도를 조사해야 해. 104일차 문서/workflow 설치 반영 보류는 별도 범위로 유지해.

---

# [대체된 시안 기록] HANDOFF — 105일차 동글이 쉼터 전환: 명칭만 반영, 외형 STOP

확인일: 2026-10-16. 사용자 지시로 양 콘셉트 폐기. 구현 목표는 엽서를 먼저 그리고 중앙 투명 슬롯이 있는 동글이 PNG를 앞에 겹치는 방식이야.

- **시작/종료 Git:** `feature/photo-sticker`, `e8ab9c9`, origin 추적 ref 대비 0/0(fetch 없음). 기존 Stage/HANDOFF/MAP 수정과 보호·이미지·문서 untracked 보존. 이번 변경은 GalleryScreen의 사용자 노출 label, 문자열 테스트, TEST-COVERAGE-MAP 및 이 HANDOFF 기록이야. commit/push 없음.
- **부분 구현:** `GalleryScreen.kt`의 SHEEP_RANCH label을 `동글이 쉼터`로 바꿨어. contentDescription은 item.label()을 사용해 같이 변경돼. 내부 enum·route·callback은 그대로. 문자열 테스트도 새 이름으로 변경(@Test 11 유지), 지도 갱신.
- **외형 STOP:** 작업 시작 때 없던 `drawable-nodpi/round_head.png`가 작업 중 제공됨. 직접 열어 1254×1254 RGBA, 1,479,053 B와 중앙 투명 슬롯 확인(alpha(620,800)=0, (620,990)=0; 좌우 경계는 불투명). 파일 미편집·미축소. 기존 폭 76/84/92dp에서 지정 슬롯 231/1254의 폭은 약 14.0/15.5/16.9dp(inset 전)이고, 날짜/사진 가독성이 지나치게 작아질 위험이 커. 사용자가 명시한 슬롯 크기 STOP 조건에 따라 임의 확대·movement/gesture 변경·이미지 생성 없이 멈춤. 슬롯 규격 판단 후 재개해야 해.
- **현재 실제 화면 주의:** 이름만 동글이 쉼터이고 이전 미커밋 양 몸체 시안은 Stage에 아직 남아 있어. 동글이 구현 완료가 아니야. 이번에 이전 외형을 임의로 다른 모습으로 대체하지 않았어. 정적 배경 양은 앞선 작업에서 이미 제거됨.
- **quick select:** 새 이미지 미제공이므로 기존 `quick_select_sheep_hand.png` 유지. 교체 지점은 GalleryScreen.kt의 `GalleryQuickSelectItem.SHEEP_RANCH -> R.drawable.quick_select_sheep_hand`(handResId 매핑). 새 자원도 부채의 논리 블록/터치 좌표·구도를 보존해야 하며 슬롯 캐릭터 PNG와 별개야.
- **검증:** git diff --check 통과. assembleDebug + GalleryViewSelectionStructureTest 실행 시도는 기존 settings 8행 foojay-resolver-convention:0.10.0 해석 실패로 compile/test 본문 미도달. 실제 화면 QA·instrumentation·CI 미실행. 새 성공 테스트 수를 주장하지 않아.
- **재개:** 자원은 `app/src/main/res/drawable-nodpi/round_head.png`로 제공 완료. 기존 객체 크기를 유지하면서 사진을 읽을 수 있는 넓은 슬롯 자원으로 조정할지, 또는 작은 슬롯의 한계를 수용하고 현재 자원으로 시안을 진행할지 사용자 판단 필요. 쫑쫑컵·DB·movement·gesture 수정 없음.

---

# [대체된 시안 기록] HANDOFF — 105일차 수정: 움직이는 카드 → 양 외형 (화면 QA 미완료)

확인일: 2026-10-16. 사용자 수정 작업지시서로 정적 배경 양 방향을 폐기하고, 움직이는 객체 외형을 수정했어. 수동 표준 모드, 담당 Codex.

- **시작/종료 Git:** `feature/photo-sticker`, HEAD `e8ab9c9`, origin 추적 ref 대비 0/0(fetch 미실행). 시작부터 Stage/HANDOFF/MAP 수정, 승인 양 PNG 및 기존 보호·문서·설정 untracked가 있었어. 이번 작업은 이전 Stage 시안과 105일차 자원 기록만 수정했고 104일차 기존 차이는 보존했어. stage·commit·push 없음.
- **구현:** Stage의 정적 양 블록 삭제. `SheepRanchCard`에 시각 분기 `sheepAppearance = !raceEnabled`, 목장만 `RanchSheepContent` 사용. 이동/gesture/state 로직 복제 없음. 쫑쫑컵 카드의 표면·border·7dp padding·10sp 날짜·elevation은 기존 분기에 유지.
- **외형:** 기존 W=92/84/76dp, H=W+36dp 직사각 조작 영역 유지. 양은 하단 중앙 W×2W/3, 사진은 폭 0.56W(51.52/47.04/42.56dp), x=0.12W, y=H−2W/3−0.56W×0.65. `StampCardContent`로 톱니 사진·8sp 날짜·편지 배지 유지. 목장만 사각 표면/border/padding/elevation을 제거하고 기존 타원 바닥 그림자는 그대로야.
- **이미지:** `sheep_ranch_sheep.png` 720×480 RGBA, 611,857 B 그대로 재사용, 이번에 재편집/재축소 없음. 자원 지도는 새 소비 구조로 최신화.
- **기능 보존:** 카드 크기·ranchFloorY·배회·점프·낙하·들기·떨림·늘이기·복귀·tap callback·입력 우선순위·카드 z-order·최신 10장·미래 우체통 제외·DB/저장·레이스 로직 유지. 사진과 몸체가 부모의 기존 scale/rotation을 함께 받으므로 늘이기 때 함께 변형돼. 머리/다리 왜곡의 실제 인상은 미검증, 문제가 있으면 gesture 재설계 없이 보고해야 해.
- **로컬 자동검증:** `git diff --check` 통과. 설치된 Gradle 9.4.1/JBR로 `:app:assembleDebug :app:testDebugUnitTest` 실행 시도했지만 settings 8행 foojay-resolver-convention:0.10.0 해석 실패(exit 1), compile/test 본문 미도달. 기존 XML 성공 기록 재사용 없음, build/dependency 변경 없음. motion·gesture 코드 원문 비교로 보존 확인.
- **TEST-COVERAGE-MAP: 변경 없음.** 테스트 수/의미/기존 보호 범위 변화 없음. 새로운 몸체/사진 합성·왜곡·실제 touch/render는 기존 자동 보호 밖.
- **실사용 기기 instrumentation: 미실행. CI: 미실행(push 없음). 실기기 감각 QA: 대기.** 설치·기기 명령·emulator 사용 없음. 실제 앱 화면을 확인했다고 주장하지 않아.
- **다음 필수 확인:** 사용자 Android Studio 실행/화면 확인. 1/여러/최대 10마리, 서로 다른 사진·겹침, 걷기/점프/들기/떨림/늘이기/복귀/탭 상세 이동, 쫑쫑컵 외형 유지. 큰 글꼴에서 8sp 날짜 말줄임·작은 사진과 배지 가독성도 미검증. QA 전 Git 반영 금지. 컴파일/테스트는 플러그인 해석이 되는 환경에서 다시 확인해야 해.

---

# [대체된 시안 기록] HANDOFF — 105일차 보너스: 목장 첫 정적 양

확인일: 2026-10-16. 수동 표준 모드, 담당 Codex. 사용자가 제공·승인한 PNG 한 장을 목장에만 추가했어. 기존 104일차 기록과 시작 시 미커밋 변경은 아래에 그대로 보존했어.

- **Git 시작/종료:** `feature/photo-sticker`, HEAD `e8ab9c9`, origin 추적 ref 대비 0/0(fetch 미실행). 시작부터 `HANDOFF.md` tracked 수정, `.claude/settings.local.json`, `.codex-config.candidate.toml`, `.kotlin/errors/` 로그 3개, 보호 `postcard_paper_fiber_tile.png`, `IMAGE-ASSET-STANDARD.md`, 사용자 제공 `sheep_ranch_sheep.png` untracked. stage·commit·push 없음.
- **구현 완료:** `SheepRanchStage.kt`에 `if (!raceEnabled)` 정적 `Image` 1개. 풀밭 뒤/카드 그림자 앞, 입력·별도 state·animation 없음. 폭 `min(96dp, 무대폭×0.28, 무대높이×0.30)`, 높이 폭×2/3, x=무대폭×0.08. 발굽 alpha 끝 462/480을 반영해 일반 상태는 풀밭 시작선(높이 58%), 빈 상태는 중앙 안내문 아래 풀밭 안쪽(높이 80%)에 접지. 쫑쫑컵에서는 이미지 호출·로딩 없음.
- **이미지:** 사용자 제공 1536×1024 → 720×480 RGBA, 611,857 B. PArgb + HighQualityBicubic 축소, 비율·전체 canvas 유지. 최종 alpha 0~255, alpha>16 bbox `(27,20)..(704,461)`. 소스 이미지 육안 확인 완료, 작은 앱 표시의 식별성은 미검증. IMAGE-ASSET-MAP에 자원·anchor·메모리 추정·미검증 기록 추가. STANDARD 자체는 미변경.
- **보존:** 카드 크기·ranchFloorY·이동 범위·하단 92dp·z-order·제스처·animation·최신 10장·미래 우체통 조건·DB/DAO/repository/ViewModel·레이스 로직 변경 없음. 사용자 데이터 저장/변환 없음.
- **로컬 자동검증: 실행 불가(Gradle 환경).** Wrapper 실행 파일 부재 확인 후 설치된 Gradle 9.4.1 + Android Studio JBR로 `:app:assembleDebug :app:testDebugUnitTest` 오프라인/일반 실행. 둘 다 settings 8행 `org.gradle.toolchains.foojay-resolver-convention:0.10.0` plugin 해석 실패로 compile/test 본문 미도달. 설정·dependency는 바꾸지 않았고 기존 테스트 XML은 이번 성공 근거로 사용하지 않았어. 이미지 audit용 Add-Type C# helper는 Temp DLL 권한 오류로 실패했지만, PowerShell/System.Drawing 읽기 검사로 alpha·bbox를 확인했어. `git diff --check` 통과.
- **TEST-COVERAGE-MAP: 변경 없음.** 기존 테스트의 수·의미·보호 범위 변화 없음. 신규 장식의 실제 렌더·터치·네 다리 식별은 기존 테스트 보호 밖이야.
- **실사용 기기 instrumentation: 미실행. GitHub Actions CI: 미실행(push 없음). 실기기 감각 QA: 사용자 확인 대기.** 기기 명령·설치·emulator 사용 없음.
- **QA 재개:** 현재 작업트리를 사용자가 Android Studio에서 실행한 뒤, 목장 한 마리/네 다리/96dp 존재감/발 접지, 엽서 탭·걷기·점프·길게 눌러 이동·늘이기, 손 메뉴 간섭, 쫑쫑컵 비표시, 빈 상태 배치를 확인해야 해. 빌드 플러그인 해석 문제도 해결된 환경에서 컴파일·기존 JVM 테스트 확인이 필요해. QA 전 commit/push 금지, QA 완료 후에도 별도 Git 승인 필요.

---

# HANDOFF — 104일차 3부: 이미지 제작 표준 v1 + canonical workflow 연결

확인일: 2026-10-15. 수동 표준 모드, 담당 Codex. 이번 작업은 문서·workflow만 변경했고 이미지 생성·교체·리사이즈와 앱 코드 변경은 없었어.

- **시작/종료 기준:** `feature/photo-sticker`, HEAD `e8ab9c9`, 로컬 origin 추적 ref 대비 0/0. 시작 tracked clean. 이번 작업은 commit/push 미승인·미실행이고 원격/CI 재조회는 하지 않았어.
- **완료:** [IMAGE-ASSET-STANDARD.md](IMAGE-ASSET-STANDARD.md) 신규. 실제 PNG 헤더·소비 코드·대표 이미지 육안 확인을 바탕으로 자산군 10개, 표시 크기 기반 산정, 좌표 결합 예외, 생성 프롬프트와 읽기 전용 명세 조사 템플릿을 정리했어. MAP은 현황, STANDARD는 제작 규칙으로 분리했고 MAP의 과거 기록은 수정하지 않았어.
- **workflow:** canonical `%USERPROFILE%/plugins/post-card-memory-workflow/skills/post-card-memory-workflow/SKILL.md`에 이미지 경로를 추가하고 `references/image-asset-workflow.md`를 만들었어. A=생성 프롬프트, B=명세 조사. 수치·템플릿은 저장소 STANDARD를 읽으며 복제하지 않아. 웹 등 접근 불가 환경은 최신 문서 제공이 필요해.
- **설치 반영은 보류:** 작업 시작 전부터 source/cache 7개 파일에 차이가 있었어. 현재 cache는 `0.1.0+codex.20260927080957`. 기존 차이는 main SKILL, Claude/Codex 실행 규칙, work-order/handoff 템플릿, write-project-handoff SKILL과 템플릿이야. canonical에는 현행 실기기 정책이 있지만 cache에는 예전 emulator 지침이 남아 있어. 다른 정책까지 섞어 설치하지 않도록 cache·manifest·version·설치 장부는 미변경. **새 이미지 경로가 설치본에 로딩됐다고 간주하지 않아.** 재개 조건은 기존 7개 차이와 이번 이미지 경로를 함께 배포할 범위 확인이야.
- **검증:** 문서 링크·공백 검사, 기존 workflow 본문 보존 비교, canonical 변경 파일 범위 확인. 공식 skill quick_validate는 Python `yaml` 모듈 부재로 실행 불가였고 의존성은 설치하지 않았어. 링크·frontmatter 필수 항목·description 길이는 별도 검사했어. 실제 새 세션 경로 실행과 이미지 출력 품질은 미검증이야.
- **불필요/미실행:** 앱 build/test·기기 명령·instrumentation·실기기 QA는 앱 변경 없는 문서 작업이라 불필요. JVM 902와 메모리/QA 값은 아래 기존 실행 기록이며 이번에 재실행하지 않았어. TEST-COVERAGE-MAP 변경 없음.
- **보존:** `.codex-config.candidate.toml`, `.kotlin/`, `app/src/main/res/drawable-nodpi/postcard_paper_fiber_tile.png` 보호 untracked. production/test/dependency/CI YAML·AGENTS·CLAUDE·DECISIONS·이미지 파일 변경 없음.
- **REVIEW:** 신규 자산의 최대 density/확대/export 규격, 새 손 역할·접촉점, 런처 mask 안전영역, 도장 decode 실측은 해당 작업에서 조사할 항목이야. 달력 GPU·추가 이미지 최적화는 실행하지 않았어. 다음 후보는 승인으로 읽지 않아.

---

# HANDOFF — 104일차 추가: quick select 손 5장 이미지 다이어트(D안) + 실기기 재측정

확인일: 2026-10-15. 수동 표준 모드(104일차 추가 작업지시서), 담당 Claude Code. 내장 Task 도구는 없어서 진행 안내로 대신했다.

- **시작:** `feature/photo-sticker`, HEAD `6576c16`, 0/0. 사전 조사 HANDOFF를 먼저 `57396c3`로 commit·push했고, CI run `38680045117` success.
- **한 일:**
  - `quick_select_{camera,letter,river,sheep,checker}_hand.png`: 1254² → 720², canvas 전체를 비례 축소(trim·위치·색 변경 없음).
  - `GalleryQuickSelectFan.kt`: 주석만 수정. `QUICK_SELECT_HAND_SOURCE_PX = 1254f`는 논리 좌표 단위로 유지.
  - 블록 좌표, 터치, 테두리, geometry, 애니메이션 코드는 변경 0.
- **결과(상세: `IMAGE-ASSET-MAP.md` 9-2절):**
  - 파일: 6.30MB → 2.10MB.
  - release APK: 44,610,113 → **40,557,565 B(−4.05MB)**. 103일차부터 누계 −18.99MB.
  - 갤러리 Bitmap: 72.0 → 50.9 → **30.8MB**(계산 예상과 KiB 단위로 일치).
  - Native Alloc: 90.4 → 69.3 → **50.5MB**.
  - 부채 닫힘/펼침 Bitmap 변화 0. 2바퀴 누수성 증가 없음. PID 3260 유지, 샘플 130개.
- **검증:**
  - 로컬 자동검증: JVM 96 suite / 902 tests 통과(`GalleryQuickSelectFanTest` 14, `GalleryViewSelectionStructureTest` 11 포함). `assembleDebug`·`assembleDebugAndroidTest`·`assembleRelease` 성공. `git diff --check` 통과.
  - 실사용 기기 instrumentation: 불필요.
  - 실기기 감각 QA: **통과**(닫힌 묶음, 펼침, 화질, 터치 5개, 금색 테두리 모두 이전과 같음).
  - CI: commit 후 확인.
- **TEST-COVERAGE-MAP:** 변경 없음(테스트 변화 없음). TEST GAP(블록 좌표↔그림 일치, 금색 테두리 렌더, 닫힌 묶음·애니메이션 렌더)은 그대로이며 육안 QA로 대신했다.
- **사용자 데이터:** 무관.
- **독립 상태:**
  - 구현 완료.
  - 자동 검증 통과.
  - 실기기 QA 완료.
  - repository HANDOFF 최신화.
  - commit·push: 사용자 승인 범위(QA·측정 성공 후)로 진행한다.
- **남은 이미지 후보(실행 승인 아님):**
  - 월 라벨 띠 `gallery_date_paper_strip`: 갤러리 원본 decode 약 6MB, 두 화면 crop 좌표 결합.
  - 도장 실루엣: 밀도 확대 decode, 미측정, exporter 공용.
  - 앱 아이콘(APK 1.9MB), `editor_label_peek`(crop·sample 결합).
  - 달력 GPU 잔존 원인 조사.

## 104일차: 이미지 자원 1차 다이어트 + 같은 조건 실기기 메모리 재측정

확인일: 2026-10-15. 수동 표준 모드(104일차 작업지시서 1·2부), 담당 Claude Code. 이 세션에는 내장 Task 도구가 없어 진행 안내로 대신함. 3부(이미지 제작 표준·프롬프트·workflow)는 ChatGPT Work 몫이라 손대지 않음.

- **시작 상태:** `feature/photo-sticker`, HEAD `a8603ca`, local/origin 0/0, tracked clean, `git diff --check` 통과. 보호 untracked 3종(`.codex-config.candidate.toml`, `.kotlin/`, `postcard_paper_fiber_tile.png`)은 미수정·미stage.
- **한 일:**
  - 그림 11장의 원본 해상도만 축소했다.
    - cutout 7장: 1254² → 314²
    - 시계 몸체: 1695×928 → 720×394
    - 왼손: 1448×1086 → 480×360
    - 커피잔 오른손: 1086×1448 → 450×600
    - 달력 리본: 1448×1086 → 192×144
  - 비율은 모두 유지했다. 축소는 premultiplied alpha와 HighQualityBicubic으로 했고, 알파 bbox 차이는 1px 미만이며 검은 테두리는 없다.
  - 코드는 `EditorBottomTabBar.kt`의 `EDITOR_CUTOUT_SAMPLE`을 4 → 1로 바꿨다(이중 축소 방지, 화면 decode 해상도 동일). 나머지는 주석만 고쳤다(`VisitCalendarDrawer.kt` 비율 상수 `1448f/1086f`는 같은 4:3이라 유지).
  - 제외 자산(quick select 손, 월 라벨 띠, 빠끔 얼굴, 도장 실루엣, 종이 texture)은 건드리지 않았다.
- **결과(상세는 `IMAGE-ASSET-MAP.md` 9절):**
  - **APK:** release 59,547,037 → 44,610,113 B(**−14.94MB, −25.1%**). debug 실제 항목 −16.02MB. debug 파일 크기는 증분 패키징 빈 공간 때문에 그대로다.
  - **갤러리 Bitmap:** 72.0 → **50.9MB(−21.1MB)**. Native Heap Alloc 90.4 → 69.3MB. Graphics 119.2 → 103.7MB.
  - **편집 Bitmap:** 13.8 → 13.9MB로 사실상 같다(의도대로).
  - **갤러리 복귀:** 75.4 → 54.3MB. 정적 캐시 +3.4MB는 그대로다.
  - **달력:** 열 때 Graphics +26.6 → +25.2MB. 닫은 뒤 잔존 +19 → +11.3MB.
  - **2바퀴:** Bitmap·Native Alloc이 같은 구간에서 같다. 누수성 반복 증가 없음. Graphics는 달력을 연 뒤 GPU 캐시가 남는 모양으로, Before와 같은 패턴이다.
- **측정 조건:**
  - SM-S936N 450dpi. 사용자가 Android Studio로 덮어쓰기 설치했다(`firstInstallTime 10-05` 유지).
  - 3초 간격 meminfo, 샘플 203개, 같은 경로 2바퀴. 측정 구간 PID 11268 유지(측정 시작 전 PID 6333 → 11268 변경 1회, marker 1 이전).
  - 승인된 읽기 전용 adb 명령만 사용했다. 로그는 scratchpad에만 있다.
- **검증:**
  - 로컬 자동검증: `testDebugUnitTest` 96 suite / 902 tests 통과(실패 0), `assembleDebug`·`assembleDebugAndroidTest`·`assembleRelease` 성공, `git diff --check` 통과.
  - 실사용 기기 instrumentation: 불필요(테스트 변화 없음).
  - CI: 미실행(push 전).
  - 실기기 감각 QA: **통과**(사용자, 편집 기능줄 7개·갤러리 시계·달력 리본 모두 이전과 같음).
- **TEST-COVERAGE-MAP:** 변경 없음(테스트 추가·삭제·의미 변화 없음).
- **사용자 데이터:** 무관(자산 해상도만 변경, 저장 형식·DB 영향 없음).
- **독립 상태:**
  - 구현 완료.
  - 자동 검증 통과.
  - 실기기 QA 완료.
  - repository HANDOFF 최신화.
  - commit·push 완료: `6576c16`(사용자 승인, 104일차 추가 작업지시서). CI run `38679238827` **success**(JVM tests, assembleDebug, assembleDebugAndroidTest).
- **다음 후보(실행 승인 아님):**
  - 갤러리 남은 상주 1순위는 바로가기 손 5장(약 30MB). `QUICK_SELECT_HAND_SOURCE_PX`·블록 좌표 결합 때문에 "자산 축소 vs decode 축소" 방식 결정이 먼저다.
  - 그다음 월 라벨 띠(약 6MB, 두 화면 crop 결합).
  - 달력 GPU 잔존·drawer 상주 원인 조사.

### 104일차 추가: quick select 손 5장 최적화 사전 조사 (읽기 전용, 구현 없음)

- **범위:** production·이미지·상수·테스트 변경 0. 이 기록만 문서에 추가했다.
- **자산:** `drawable-nodpi/quick_select_{camera,letter,river,sheep,checker}_hand.png` 5장.
  - 모두 1254×1254 RGBA, 5.30MB(1.13~1.37MB).
  - 투명 영역 71~77%. 그림 bbox는 모두 오른쪽 끝(x=1254)까지 닿는다(손목이 잘린 면).
  - 다른 화면에서 쓰지 않는다(`GalleryScreen.kt` `handResId()` 1곳).
- **로딩:**
  - `GalleryQuickSelectHand`의 `ImageBitmap.imageResource` → 원본 1254² decode(장당 6.0MiB, 5장 약 30MiB).
  - 손 5장은 부채가 닫혀 있어도 compose되고 실제로 그려진다. 닫힌 묶음(scale 0.8, 반지름 −72dp)이 화면 오른쪽 끝에 손잡이로 삐져나와 보이기 때문이다.
  - 그래서 닫힘 상태에서도 decode되는 것은 의도된 시각 요구이고, 지연 로딩으로 없앨 수 없다.
- **좌표 결합:**
  - 블록 좌표 20개와 `QUICK_SELECT_HAND_SOURCE_PX = 1254f`는 "1254 단위 논리 좌표"로만 쓰인다.
  - 모든 사용처가 `QUICK_SELECT_DP_PER_SOURCE_PX`(180dp/1254)나 분율(`blockCenter*Fraction`)로 dp·비율로 바뀐다. 해당 사용처는 회전축 `transformOrigin`, `translation`, 금색 테두리 offset/size, 터치 영역 offset/size, `quickSelectTouchHalfHeightDp`다.
  - Bitmap의 실제 px 크기(`hand.width/height`)를 읽는 곳은 없다. `Image(bitmap, fillMaxSize)`가 180dp 상자에 맞춰 늘이거나 줄인다.
  - 따라서 **정사각 canvas를 유지하면 PNG px를 줄여도 좌표 상수는 바꿀 필요가 없다.** 바꿀 것은 상수 주석뿐이다.
- **추천(D안, 실행 승인 아님):**
  - 5장을 같은 비율의 정사각 720×720으로 축소한다. 좌표 상수와 코드는 그대로 두고, `QUICK_SELECT_HAND_SOURCE_PX`의 의미를 "논리 좌표 단위"로 바꾸는 주석만 고친다.
  - 예상: Bitmap 약 −20.1MiB(갤러리 50.9 → 약 30.8MB), APK 약 −3.5~4MB(추정).
  - 표시는 180dp = 450dpi에서 506px이고, 720은 그 1.42배다(4x 기기에서 1.0배).
- **TEST GAP:**
  - 블록 좌표가 실제 PNG 그림의 종이 블록과 맞는지 검증하는 테스트가 없다.
  - 금색 선택 테두리 위치와 렌더링을 검증하는 테스트가 없다.
  - 닫힌 묶음의 실제 렌더링과 애니메이션 프레임을 검증하는 테스트가 없다.
  - 기존 `GalleryQuickSelectFanTest`(14개, 104일차 추가 작업 때 실행 결과로 정정)는 단계 전이, 탭 1회 실행, 부채 geometry, 이웃 터치 영역 비겹침을 논리 좌표로 보호한다. `GalleryViewSelectionStructureTest`는 자산 이름, 접근성 이름, dispatch를 보호한다.
- **다음 작업 후보(별도 승인 필요):**
  - 수정 대상: PNG 5장 + `GalleryQuickSelectFan.kt` 주석.
  - 검증: JVM 전체 + 빌드.
  - 실기기 QA: 닫힌 손잡이, 펼침, 선택 금색 테두리, 터치, 손 화질.
  - 같은 방식으로 메모리를 다시 측정한다.
- **Git:** 이 HANDOFF 추가분은 미커밋(commit 미승인).

## 103일차: 이미지 자원 전수 감사 + IMAGE-ASSET-MAP.md

확인일: 2026-10-14. 수동 표준 모드(103일차 작업지시서), 담당 Claude Code. 이 세션에는 내장 Task 도구가 없어 진행 안내로 대신함.

- **시작 상태:** `feature/photo-sticker`, HEAD `d9d7a0a`, local/origin 0/0, tracked clean, `git diff --check` 통과, 최근 CI 3회 success(`38375538961` 등). 보호 untracked 3종 미수정·미stage.
- **한 일:** 조사 + 신규 문서 `docs/ai/IMAGE-ASSET-MAP.md`만 작성. 이미지·production·test 코드 변경 0건(리사이즈·변환·삭제·이름 변경·decode 변경 없음).
- **핵심 사실(상세는 지도 문서):**
  - 앱 이미지 31장(PNG 31, `drawable` 5 + `drawable-nodpi` 26), 원본 42.94MB.
  - 로컬 release APK 59.55MB 중 앱 이미지 40.71MB(68.4%). 이 로컬 빌드에는 보호 untracked fiber 타일이 들어 있음.
  - 완전 중복 0건, 동적 lookup 0건. 미사용 의심 `ic_launcher_foreground.png`, 보호 `postcard_paper_fiber_tile.png`.
  - 큰 PNG는 원본 decode 시 장당 약 6.29MB. 갤러리 첫 화면에 바로가기 손 5장·시계 3장·종이 타일·월 라벨 띠가 동시에 원본 decode됨(계산 추정 약 63MB, 실측 아님).
  - 도장 실루엣 4장은 `drawable/`(mdpi)이라 밀도만큼 확대 decode되며, exporter와 같은 자산을 씀.
- **강한 결합:**
  - `gallery_date_paper_strip`: 갤러리 + 하단 선택줄, crop 좌표가 2파일에 있음.
  - `quick_select_*`: 원본 px 블록 좌표에 묶임.
  - `editor_label_peek`: crop 좌표에 묶임.
  - 도장 실루엣: 화면 + export.
  - `seal_stamp_hand`: 도장 + 첫 방문 인트로.
- **최적화 후보 등급:**
  - A: cutout 7장(sample 상수와 짝), 시계 3장, 달력 리본.
  - B: 바로가기 손 5장, 월 라벨 띠, 도장 실루엣, 앱 아이콘, 빠끔 얼굴.
  - C/D: 나머지(종이 타일·fiber는 D).
- **검증:** 문서-only이므로 테스트·빌드 재실행 안 함. `git diff --check`, 문서 검토, `git status` 확인. 실기기 연결 없음(밀도·meminfo 미실측). 오늘 APK 재빌드 안 함(10-13 로컬 빌드 기준).
- **TEST-COVERAGE-MAP:** 변경 없음(테스트 변화 없음).
- **독립 상태:**
  - 구현(문서) 완료.
  - 자동 검증은 문서-only라 diff/status 확인만 함.
  - 실기기 QA 불필요(앱 변경 없음).
  - repository HANDOFF 최신화.
  - commit·push 미승인·미실행.
- **사용자 데이터:** 무관.
- **다음 후보(실행 승인 아님):**
  - A등급 1순위: cutout 7장 축소 + `EDITOR_CUTOUT_SAMPLE` 조정.
  - 손 5장은 "자산 축소 vs decode 축소" 방식 결정 필요.
  - 메모리 후보는 실기기 meminfo 실측을 먼저 권장. → 아래 후속에서 실측 완료.
- **Git:** 감사 문서는 `063bb82`로 commit·push, CI run `38530190724` 성공.

### 103일차 후속: 실기기 메모리 실측 (2026-10-14 16:59~17:07)

- **방식:**
  - 실사용 기기 SM-S936N 1대(`adb devices -l`로 확인), 450dpi(2.8125x), 설치된 debug 빌드(10-13 18:00 설치, HEAD와 동일한지는 미확인, 이미지 자산은 동일).
  - PC에서 3초 간격으로 `dumpsys meminfo com.postcardmemory`를 연속 기록하고, 사용자가 알려 준 화면 전환 시각을 marker로 붙였다. 화면마다 약 20초 머물렀다.
  - 경로: 갤러리 → 부채 → 갤러리 → 편집 → 도장 패널 → 갤러리 → 달력 → 갤러리. **2바퀴, 샘플 139개, PID 13993 유지.**
- **안전 조건:**
  - 승인된 읽기 전용 명령만 실행(`devices -l`, `pidof`, `dumpsys meminfo`, `wm density`, `dumpsys package`).
  - install·uninstall·pm clear·force-stop·kill·trim-memory·dumpheap·run-as·설정 변경·Profiler·gfxinfo는 미사용.
  - 기기 쪽 쓰기는 편집 화면 이탈 시 앱의 정상 초안 저장뿐(사용자 허용). 측정용 데이터 생성·수정 0.
  - 원본 로그는 PC scratchpad에만 있고 커밋하지 않음.
- **해석 기준:** Bitmap(malloced) 총량, Native Heap Alloc, Graphics. TOTAL PSS는 swap이 돌아오는 영향(SWAP PSS 약 104→52MB)으로 보조값으로만 사용.
- **핵심 결과:**
  - 갤러리 Bitmap **72.0MB**(원본 decode 큰 그림 12장 합과 일치). 바로가기 손 5장 약 30MB, 시계 3장 약 18MB.
  - 편집 화면 Bitmap 13.8MB(갤러리 대비 약 58MB 감소). 갤러리로 돌아올 때마다 큰 PNG들을 다시 decode함(왕복 decode 비용 가능성, 체감 미측정).
  - 정적 캐시는 갤러리 복귀 후 +3.4MB가 남고, 2바퀴째 추가 증가 없음(누수성 징후 없음).
- **맞은 추정:**
  - 갤러리 그림 상주(약 63MB 추정 ≈ 실측 10장분).
  - 바로가기 손 항상 상주(부채 열기 전후 Bitmap 변화 0).
  - 편집 화면 약 10MB + 기타.
  - 정적 캐시 약 3.5MB.
- **정정된 추정:**
  - 달력 종이·리본은 달력을 열 때가 아니라 **갤러리에서 이미 상주**한다. 달력을 열 때 Bitmap 0, Graphics 약 +26.6MB, 닫은 뒤에도 약 +19MB 잔존.
  - 밀도는 3x가 아니라 2.8125x다(표시 px 약 6% 작음, 등급 불변).
- **미측정 유지:**
  - 도장 실루엣의 밀도 확대 decode(패널만 열기로는 발생 안 함 → MEM-OPT/REVIEW 유지).
  - 순간적인 손 연출, release 빌드, GPU 내역(gfxinfo는 후속 판단).
- **문서:** `IMAGE-ASSET-MAP.md`에 8절(실측)을 추가하고, 0·2·5·6절에 실측 주석과 달력 정정을 반영했다. 이미지·production·test 변경 0. TEST-COVERAGE-MAP 변경 없음.
- **독립 상태:**
  - 실기기 관찰(메모리 실측) 완료.
  - 자동 검증은 문서-only라 `git diff --check`만 함.
  - 실기기 QA 불필요.
  - repository HANDOFF 최신화.
  - **commit·push 미승인·미실행.**
- **다음 최적화 우선순위(실행 승인 아님):**
  - 메모리: 바로가기 손 5장(방식 결정 먼저) → 시계 3장 → 달력 리본.
  - APK: cutout 7장(A).
  - 달력이 갤러리에 상주하는 이유(drawer 구성 시점)는 구조 문제일 수 있어 별도 조사 대상.

## 102일차: 편집 상위 기능줄 잡지 오림 삽화 + 하단 라벨·갤러리 월 라벨 바랜 갈색 + 하단 메뉴 바닥 종이 질감

확인일: 2026-10-13. 수동 표준 모드(102일차 작업지시서 + 이어진 사용자 지시), 담당 Claude Code. 이 세션에는 내장 Task 도구가 없어 진행 안내로 대신함.

- **시작 상태:** `feature/photo-sticker`, HEAD `819d75e`, local/origin 0/0, tracked clean, `git diff --check` 통과, 최근 CI 3회 success(`38246874690` 등). 보호 untracked 3종(`.codex-config.candidate.toml`, `.kotlin/`, `postcard_paper_fiber_tile.png`) 미수정·미stage.
- **상위 기능줄(사진|배경|글귀|스티커|테이프|도장|낙서):** 구현은 `EditorBottomTabBar`(DetailScreen 단일 호출부, 다른 화면 공유 없음). Material 16dp 아이콘(tint) → 사용자 제작 잡지 오림 PNG 7종 `drawable-nodpi/editor_cutout_{photo,background,text,sticker,tape,stamp,doodle}.png`(각 1254×1254 ARGB, 투명 배경, 그림 알파≈253 — 빠끔 PNG와 같은 상태).
  - decode: `inSampleSize = 4`(장당 약 0.4MB, 원본 그대로면 7장 약 44MB), 파일 수준 캐시. 불러올 때 알파>16 영역으로 투명 여백을 자동으로 잘라내고, 공통 상자 32×24dp 안에 비율대로 맞춤(`editorCutoutDisplaySizeDp`) — 아이콘별 마법 숫자 없음. 자산을 다시 그려 넣어도 코드 좌표 갱신 불필요.
  - 테이프: 첫 자산(가로세로 2.2:1 → 32×14dp)이 어색해 사용자가 자산을 교체(1.33:1 → 32×24dp). 다른 6개는 첫 적용 크기 그대로 사용자 만족.
  - 선택 표시는 사용자 결정으로 기존 그대로(선택 기능명·밑줄 SunsetGold). 그림엔 선택 효과 없음. 애니메이션 추가 없음.
  - 기능명 Text 분리 유지(11sp SemiBold), 칸 전체 `weight(1f)` 탭 영역·`"$pageLabel 편집"` 접근성 설명·enabled 그대로, 그림은 `contentDescription = null`. 그림 16→24dp로 줄 높이 약 +8dp(실기기 QA에서 문제 없음).
  - `DetailScreen.kt`: 아이콘 목록을 drawable id로, 안 쓰게 된 Material icon import 7개 삭제.
- **바랜 갈색(사용자 요청 확대):** 하단 세부 선택줄 선택 띠와 메인 갤러리(월별 보기) 월 라벨 테이프가 함께 바랜 코랄 → 바랜 갈색(#B89A7A 근처). `GalleryScreen.kt`의 공유 필터를 `GALLERY_DATE_STRIP_CORAL_FILTER` → `GALLERY_DATE_STRIP_BROWN_FILTER`로 이름·톤 변경하고 `PaperLabelSubcategoryNav.kt`가 계속 같은 필터를 씀(두 곳은 항상 같이 바뀜). 미선택 연회색·종이·Bold·빠끔 위치/애니메이션 불변. 테마 `BrutalCoral` 등 다른 코랄은 무관·미변경.
- **하단 메뉴 바닥 종이 질감(사용자 요청):** 하단 고정 편집 메뉴 Box의 `background(ScreenBackgroundGray)`를 엽서 바깥과 같은 `editorPaperBackground(editorPaperTile)`로 교체(내비게이션 바 영역까지). `editorPaperBackground`에 `patternOrigin` 파라미터를 추가해 메뉴 영역 위치(`positionInParent`)만큼 무늬를 옮겨 위 종이와 섬유가 이어지게 함(그리기 단계에서만 읽음). 메뉴 바닥은 여전히 불투명. 엽서 캔버스·저장·공유 이미지 무관.
- **테스트:** `EditorBottomTabBarStructureTest` 4→5건(파라미터 검사 `List<ImageVector>`→`List<Int>`, 새 구조 1건: 기능명 순서·오림 삽화 같은 순서·Material 아이콘 부재·접근성 설명). `PaperLabelSubcategoryNavTest` 건수 그대로, 선택 필터 계약을 갈색 필터 이름으로 교체. dp·hex·픽셀 고정 없음.
- **검증:** 로컬 `testDebugUnitTest` **902/902**(XML 96, 실패·오류·skip 0), 구조 170→171, 테스트 파일 95 그대로. `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과. 실사용 기기 instrumentation 불필요(androidTest 변경 없음). 앱 설치는 사용자가 Android Studio Run으로 직접.
- **TEST-COVERAGE-MAP:** 갱신 완료(JVM 902·구조 171, 스티커/테이프/도장/낙서 절에 상위 기능줄 보호 범위, 하단 선택줄 필터 색 표기).
- **독립 상태:** 구현 완료 / 자동 검증 통과 / 실기기 QA 완료(상위 7개 1차·테이프 교체 후·갈색·갤러리 월 라벨·메뉴 바닥 종이 모두 사용자 "통과") / repository HANDOFF 최신화 / 사용자 승인으로 commit·push(CI 결과는 완료보고에서 확인).
- **사용자 데이터:** Room·Draft·저장·undo/redo·navigation·선택 state 무관(화면 그림·색만 변경).
- **남은 후속(실행 승인 아님):** 101일차 목록 그대로. 갤러리 월 라벨이 띠 원본(약 6MB)을 그대로 decode하는 점(별도 최적화 후보).


## 101일차: 하단 세부 선택줄 종이 라벨 + 빠끔 얼굴 + 건너가기 애니메이션 + 초안 복원 알림 상단 이동 + 테마 inverse 색

확인일: 2026-10-12. 수동 표준 모드(101일차 2부 이후 작업지시서 + 이어진 사용자 지시), 담당 Claude Code. 이 세션에는 내장 Task 도구가 없어 진행 안내로 대신함.

- **시작 상태:** `feature/photo-sticker`, HEAD `b00ac67`(100일차 코드 `c0cf2c7` 위 백일 기념 편지 docs commit 3개), local/origin 0/0, tracked clean. 보호 untracked 3종(`.codex-config.candidate.toml`, `.kotlin/`, `postcard_paper_fiber_tile.png`) 미수정·미stage.
- **대상:** 꾸미기 하단 세부 선택줄 `EditorSubcategoryNavBar` 5곳(사진 2·배경 2·스티커 3·테이프 3·낙서 4 = 14항목). 글귀·도장엔 선택줄 없음(추가 안 함). 패널 내부 swatch·프리셋·테이프 편집용 선택줄·체크박스·슬라이더 미변경.
- **거쳐 온 판단(테이프 줄 시범, 실기기 QA 3회):**
  1. 코드로 그린 사각 종이(모서리 컷 + 단면선) + 선택 시 금색 펜 고리 → 사용자 판정 "테두리 질감은 좋지만 결국 상자 안 글씨 문법". **폐기.** 질감을 얹어도 사각 실루엣이면 상자로 읽힌다.
  2. 기존 자산 재활용 조사: 투명·종이 결·비사각·중앙 빈 후보는 `gallery_date_paper_strip.png` 하나(리본은 매듭·글자, 나머지는 불투명 타일). 이 띠를 밝은 종이색(`#FDF7EB` 근처)으로 칠해 시범 → **가시성 부족**(배경 `#F4ECDE`에 묻힘).
  3. 사용자 제안으로 선택 = 월 라벨과 같은 바랜 코랄(`GALLERY_DATE_STRIP_CORAL_FILTER` 공유), 미선택 = 연회색(`#D9D5CF` 근처) 띠. 선택 시 굵은 글자는 **사용자 승인.** 펜 고리는 "혼란스러움"으로 **기능에서 제거**(코드 삭제).
  4. 사용자 제작 자산 `editor_label_peek.png`(1254×1254, 망점 종이 얼굴 + 아래가 평평하게 잘린 두 앞발) → 선택된 띠 위쪽 가장자리에 앞발을 걸친 정적 그림으로 붙임 → **사용자 확인 완료, 다섯 탭 확장 승인.**
- **최종 구현:**
  - 새 `ui/detail/PaperLabelSubcategoryNav.kt` — `PaperLabelSubcategoryNavRow`: 칸 배치(전체 92%, `weight(1f)` 균등, `heightIn(min = 44.dp)`, 위아래 10dp) 그대로, 칸 사이 세로선 제거. 칸마다 띠를 높이 25dp·좌우 6dp 안쪽으로 그림(`paperLabelBounds`), 칸 index에 따라 그대로/좌우/상하좌우 뒤집기(회전 없음). 선택 칸만 코랄 띠 + Bold + 빠끔 얼굴(띠 앞, 20dp 높이, 라벨 폭 68% 지점, 앞발 끝이 띠 위 가장자리 2.5dp 아래, 위는 선택줄 위 여백 10dp 안 — `paperLabelPeekBounds`). 사각 ripple 끔(`indication = null`), 탭·선택 의미 불변.
  - 메모리: 띠·얼굴 모두 `inSampleSize = 4`로 decode(각 약 0.4MB), 파일 수준 캐시로 탭 전환마다 재decode 안 함. 갤러리 월 라벨은 여전히 원본 크기로 따로 불러옴(기존, 미변경).
  - `EditorBottomTabBar.kt` — `EditorSubcategoryNavBar`는 시그니처 그대로 `PaperLabelSubcategoryNavRow`에 위임, 갈색 단색 채움 코드와 미사용 import 삭제. `DetailScreen.kt` 최종 diff 없음(시범용 `paperLabels` 플래그는 확장하며 제거).
  - `GalleryScreen.kt` — `GALLERY_DATE_STRIP_CORAL_FILTER`를 `private` → `internal`(값·갤러리 동작 불변, 주석 보탬).
  - 새 자산 `app/src/main/res/drawable-nodpi/editor_label_peek.png`(사용자 제작). 그림 위치를 바꿔 다시 저장하면 코드의 자르기 좌표(376,352 / 720×656)를 다시 재야 함.
- **테스트:** `EditorSubcategoryNavBarStructureTest` 4건 유지하되 "선택 칸 SunsetGold 단색 채움" 계약을 "종이 라벨 위임·단색 채움/둥근 상자/`.background(` 부재"로 교체, 44dp 검사는 새 파일 기준. 새 `PaperLabelSubcategoryNavTest` 3건(코랄/연회색 필터·`drawPath(` 부재 구조 1, 띠 배치 1, 얼굴 배치·선택 칸 한정 1). 좌표·seed·픽셀 고정 없음.
- **검증:** 로컬 `testDebugUnitTest` **898/898**(XML 95, 실패·오류·skip 0; 895 + 3). 시범 중 targeted 실행 모두 통과(첫 띠 시범 때 신규 펜 고리 검사가 좁은 칸에서 띠 모서리를 스쳐 1회 실패 → 지시서의 "가장자리 부근 허용"에 맞춰 글자 영역 기준으로 좁힘, 이후 펜 고리 자체 제거). `assembleDebug`·`assembleDebugAndroidTest` 이번 세션 미실행(JVM 컴파일로 main·R 리소스 참조 확인). 실사용 기기 instrumentation 불필요(androidTest 변경 없음). CI 미확인(push 전).
- **TEST-COVERAGE-MAP:** 갱신 완료(JVM 898·테스트 파일 94·XML 95·구조 168, 스티커/테이프/도장/낙서 절에 하단 선택줄 보호 범위).
- **독립 상태:** 구현 완료 / 자동 검증 통과(JVM) / **실기기 QA 완료 — 테이프 줄(시범) + 사진·배경(2칸)·스티커(3칸)·낙서(4칸) 모두 사용자 확인 "괜찮다", QA 후 코드 수정 없음** / repository HANDOFF 최신화 / 사용자 승인으로 이 기록과 코드를 한 commit으로 commit·push(CI 결과는 완료보고에서 확인).
- **QA에서 본 것(통과):** 2칸 줄은 띠가 가로로 약 25% 늘어나고, 4칸 낙서 줄은 칸이 좁아(약 80~90dp) 띠가 가로로 약 40% 눌림 — 찢긴 양끝이 촘촘해 보일 수 있음. 낙서 줄 `형광펜`·`지우개` 글자와 얼굴 간격, 다섯 줄 모두 얼굴이 위 패널과 겹치지 않는지. 문제 시 줄별 띠 높이/여백 조정이 1차 후보(새 자산은 그다음).
- **1차 commit:** `d57107d`(종이 라벨 + 정적 빠끔 얼굴), push, GitHub Actions run `38236877420` 성공(JVM·assembleDebug·assembleDebugAndroidTest).
- **2차: 빠끔 얼굴 건너가기 애니메이션(사용자 선택: "옆 칸으로 건너가기", "탭할 때만").** 얼굴을 칸마다 그리던 방식에서 줄(Row) 위에 하나만 그리는 `paperLabelPeek`(drawWithContent)로 옮김. `Animatable` 위치(칸 index, 처음엔 선택 칸 = 등장 시 무동작)가 탭으로 바뀐 `selectedIndex`를 향해 `tween(300ms + 칸당 90ms, FastOutSlowIn)`으로 이동, 진행도에 따라 포물선으로 최대 8dp 떠오르고(`paperLabelPeekHopLiftDp`) 가는 방향으로 최대 10° 기울었다 똑바로 섬(`paperLabelPeekHopTiltDeg`, 앞발 끝 중심 회전). 띠 색·굵은 글자는 즉시 바뀜. 건너가는 중 재탭은 현재 위치에서 새로 출발. 꾸미기 탭 전환으로 줄이 새로 나타날 때는 움직이지 않음. 위치는 그리기 단계에서만 읽어 건너가는 동안 recomposition 없음. 시스템 애니메이션 끄기 시 즉시 이동(Compose 기본). 가장 높이 뜰 때 얼굴 꼭대기가 선택줄 위 여백보다 약 6dp 더 올라가 위 패널에 잠깐 겹침(사용자 확인 후 수용).
  - 테스트: `PaperLabelSubcategoryNavTest` 3→5건(얼굴 배치 테스트의 "선택 칸 안 그리기" 구조 검사는 줄당 1개·선택 칸 시작 구조 테스트로 이동, 건너가기 높이·기울기 계산 테스트 추가). 로컬 `testDebugUnitTest` **900/900**(XML 95, 실패·오류·skip 0), 구조 168→169. TEST-COVERAGE-MAP 갱신 완료.
  - 실기기 QA: 사용자 확인 "괜찮다", QA 후 코드 수정 없음. commit `e5fd585`, push, GitHub Actions run `38238956502` 성공.
- **3차: 초안 복원 알림("이전에 꾸미던 상태를 불러왔어요" / "원래대로") 위치·색.** 사용자 지적: 하단에 떠서 편집 메뉴를 가림 → `DetailScreen`의 `SnackbarHost`를 `BottomCenter`(+navigationBarsPadding, bottom 64dp)에서 `TopCenter` + top 64dp(상단 바 바로 아래)로 이동. 같은 host를 쓰는 글자 크기 저장 실패 안내도 함께 상단으로. 실기기에서 알림이 보라 배경·흰 글자·보라 버튼으로 보인 원인은 테마(`Theme.kt`)에 `inverseSurface`/`inverseOnSurface`/`inversePrimary`가 없어 Material 기본값이 쓰인 것 → 앱에 Snackbar가 이 하나뿐이라 테마는 두고 이 host에서만 `Snackbar(containerColor = PaperSurface, contentColor = InkPrimary, actionColor = SunsetGold)`로 칠함. "원래대로" 동작·표시 시간·초안 복원 로직 불변. 테스트 변화 없음(TEST-COVERAGE-MAP 변경 없음), 로컬 `testDebugUnitTest` 900/900. 실기기 QA: 사용자 확인 "괜찮다". commit `a08d39c`, push, GitHub Actions run `38241161177` 성공.
- **4차: 테마 inverse 색 보강(사용자 요청).** `Theme.kt` `LightColorScheme`에 `inverseSurface = PaperSurface`, `inverseOnSurface = InkPrimary`, `inversePrimary = SunsetGold` 추가 — 앞으로 Snackbar 등 inverse 색을 쓰는 컴포넌트가 보라색으로 나오지 않음. 앱의 inverse 사용처는 상세 화면 알림창 하나뿐(Tooltip 등 없음)이라 3차에서 그 host에 따로 준 색 지정은 지우고 기본 `Snackbar`가 테마 색을 쓰게 함 — M3 Snackbar 기본값이 inverseSurface/inverseOnSurface/inversePrimary라 화면 결과는 3차 QA에서 확인한 색과 같음. 새 `ThemeInverseColorsStructureTest` 1건(세 색 슬롯 존재). 로컬 `testDebugUnitTest` **901/901**(XML 96, 실패·오류·skip 0), 구조 169→170, 테스트 파일 94→95. TEST-COVERAGE-MAP 갱신 완료.
  - 독립 상태: 구현 완료 / 자동 검증 통과 / 실기기 QA 완료(사용자 확인 "괜찮다", 3차와 같은 색) / repository HANDOFF 최신화 / 사용자 승인으로 commit·push(CI 결과는 완료보고에서 확인).
- **남은 후속(실행 승인 아님):** 100일차 목록 그대로(공백 A, 사진 스티커·테이프 Draft 왕복, 사진 테이프 `photoUri` 복원 검증, `StickerEditMode` dead branch, `presetLabelTapeStyles`, `tapePalette()`). 갤러리 월 라벨이 띠 원본(약 6MB)을 그대로 decode하는 점은 이번에 확인한 별도 최적화 후보.


## 100일차: 백일맞이 UI 디테일 정돈 + 최초 방문 손 도장 (commit·push·CI 성공, 실기기 QA 통과)

확인일: 2026-10-11. 수동 표준 모드(100일차 작업지시서), 담당 Claude Code. 이 세션에는 내장 Task 도구가 없어 보고 A~F 단위로 진행.

- **시작·종료 상태:** `feature/photo-sticker`, 시작 HEAD `5385dc3`(지시서 참고값 `74d6901` 위 99일차 HANDOFF docs-only commit 1개, 예상된 차이), 종료 코드 commit `c0cf2c7` + 이 HANDOFF commit. local/origin 0/0, tracked clean, `git diff --check` 통과. 보호 untracked 3종(`.codex-config.candidate.toml`, `.kotlin/`, `postcard_paper_fiber_tile.png`) 미수정·미stage.
- **1부 X 조사(production 기준):** 엽서 위 X는 **사진 스티커 하나뿐이었고 의미는 삭제**(빨간 원, "스티커 삭제", 확인 없이 즉시 삭제·undo 가능, 아래 패널 `삭제`와 코드상 동일). 도장·텍스트 스티커·일반/커스텀/사진 마스킹테이프·라벨은 X 없음 — 전부 같은 자원 재탭으로 해제, 패널 `편집|삭제`/`삭제`. 낙서는 선택 대상이 아닌 펜 도구(전체 지우기만). 공통: 바깥 탭·뒤로가기는 선택을 풀지 않음(뒤로가기는 조준 취소 또는 화면 나가기), 탭 전환 시 선택 표시만 숨김, 완료 버튼 없음.
  - **사용자 결정:** 사진 스티커 삭제 X 제거(권장안). 수정 자원은 사진 스티커 하나, 나머지는 원래 일관돼 미수정. 최종 UX = 모든 꾸미기가 "재탭 = 선택 해제, 삭제는 아래 패널".
- **2부 카메라:** 픽셀 그림 `ic_camera_button.png`는 촬영 화면 셔터(`CameraScreen`) 한 곳에서만 쓰여(공유 없음) 코드로 그린 `CameraShutterGlyph`(몸체·뷰파인더 턱·렌즈 이중 고리·플래시 점, 갤러리 손바닥 카메라 그림과 같은 실루엣, InkPrimary/PaperTray)로 교체하고 PNG 삭제. 버튼 72dp·클릭·contentDescription "촬영" 유지. 갤러리 퀵 셀렉트 카메라 손 그림·`PhotoSourceMenu`의 Material 아이콘은 무관·미변경.
- **3부 메인 테이프:** 민트는 코드 색이 아니라 `gallery_date_paper_strip.png` 그림 자체 색(갤러리 월 라벨 전용, 꾸미기 테이프 팔레트 무관). 자산은 그대로 두고 `GALLERY_DATE_STRIP_CORAL_FILTER`(밝기 보존 ColorMatrix, 실측 평균 밝기 ≈204 → 바랜 코랄 ≈`#E0B09E`)로 그릴 때만 칠함. 첫 후보 `#DEA492`는 미리보기에서 살구색이 강해 한 단계 바래게 조정 후 확정.
- **4부 방문 조건:** 방문 기록은 `MainActivity`의 `LaunchedEffect(Unit)`이 프로세스당 1회 IO에서 `VisitRecordStorage.recordTodayVisit`로 먼저 끝냄. `TodayVisit.isFirstVisitToday` = 이번 실행에서 오늘 기록이 실제로 새로 쓰였는지(같은 날 재실행 false, 읽기 실패 시 record null·false). "최초 방문" = 이 값(앱 설치 후 최초가 아니라 **그날 첫 실행**). 새 저장 상태·DB·schema·migration 불필요.
- **5부 손 도장:** 편집 화면 도장 찍기 손 `SealStampHandOverlay`(`seal_stamp_hand.png`, 화면 아래에서 올라와 0.72초)를 그대로 재사용. `shouldPlayIntroStampHand(record, isFirstVisitToday)`가 참이면 인트로 0.25초 뒤 손이 소인 중심을 향해 들어오고, 소인은 손이 닿을 때까지 비워 뒀다가 접촉 순간 `stampPress`를 접촉값에서 시작해 그 자리에 찍힘(기존 진동 호출 한 곳이 같은 접촉값에서 울림). 재방문·기록 없음은 기존 소인 낙하 그대로. 인트로 길이(1800+150ms) 불변. 방문 저장은 인트로 시작 전에 끝나 애니메이션 취소·끊김과 무관, 인트로는 저장소를 부르지 않음(구조 테스트로 고정). Activity 재생성 시 인트로 전체가 다시 그려지면 손도 다시 나올 수 있지만 방문 기록은 `AppIntroState`로 중복 생성 안 됨(기존 계약).
- **검증:** 로컬 `testDebugUnitTest` **895/895**(XML 94, 실패·오류·skip 0; 890 + `AppIntroStampHandLogicTest` 4 + 구조 1), 구조 166→167, 테스트 파일 92→93. mutation: 판정을 `visitRecord != null`로 바꾸면 신규 2건 실패(원상복구). `assembleDebug`·`assembleDebugAndroidTest` 성공. GitHub Actions CI run `38113444475`(`c0cf2c7`) 성공. 실사용 기기 instrumentation 미실행(불필요, androidTest 변경 없음).
- **실기기 통합 QA(사용자, 기기 `[승인된 실사용 기기 식별자 비공개]` SM-S936N 1대):** 사용자 승인 후 `adb install -r`(firstInstallTime 10-05 유지 = 데이터 보존). 그날 앱을 열기 전 설치해 첫 실행으로 최초 조건 확인 → 손 도장·재방문(손 없음·숫자 그대로)·코랄 테이프·카메라 아이콘·사진 스티커 X 제거 **모두 첫 시도 통과**, QA 후 코드 수정 없음(승인 코드 = 최종 테스트 코드).
- **독립 상태:** 구현 완료 / 자동 검증 통과 / 실기기 QA 완료 / TEST-COVERAGE-MAP 갱신 완료(JVM 895·파일 93·XML 94·구조 167, 100일차 항목·앱 시작 보호 범위) / repository HANDOFF 최신화 / commit `c0cf2c7` + 이 기록 commit, push 완료, 코드 CI 성공.
- **남은 후속(실행 승인 아님, 오늘 미착수):** 99일차 공백 A(사진 파일 정리가 확정본 참조를 보지 않음) 수정 여부 결정, 사진 스티커·사진 테이프 Draft 왕복, 사진 테이프 `photoUri` 복원 검증, `StickerEditMode` dead branch, `presetLabelTapeStyles`, `tapePalette()`. 오늘 새로 발견한 별도 위험 없음.


## 99일차: 편집 상태 ↔ 초안 연결부 읽기 전용 조사 (production·test 수정 0, 사진 파일 정리의 확정본 참조 누락 위험 발견)

확인일: 2026-10-10. 수동 표준 모드(99일차 작업지시서), 담당 Claude Code.

- **시작·종료 상태:** `feature/photo-sticker`, HEAD `74d6901`, local/origin 0/0, tracked clean, `git diff --check` 이상 없음. 보호 untracked 3종 그대로. 조사 중 production·test 수정 0건, 이 HANDOFF 기록만 docs-only commit.
- **1부(남은 production 화석, 읽기 전용):**
  - `StickerEditMode` — **dead.** `stickerEditMode`는 초기값 `Move` 외 대입 0, `stickerEditModeOwnerId`는 `null` 대입만 있어 `resolvedStickerEditMode`는 항상 `Move`. `DetailScreen.kt`의 Scale/Rotate 제스처 분기와 Rotate·Scale 핸들은 도달 불가. setter는 `8f75bdb`(08-20, 툴바 단순화)에서 제거되고 분기만 남음. `remember` 전용이라 저장 무관. 제거 시 Move 블록 보존·`StickerEditModeTest` 정리·실기기 제스처 확인 필요.
  - `presetLabelTapeStyles` — production 사용 0(`cd72eb9` 09-03 색상 선택기 교체 후), `LabelStickerItemTest` 3건만 참조. 직렬화는 `LabelTapeStyle.entries`를 name으로 찾으므로 무관. **`LabelTapeStyle` enum 값은 기존 라벨 해석에 필수 — 함께 지우면 안 됨.**
  - `LabelStickerItem.tapePalette()` — 도입(`0d5dd4c`) 이후 production 호출 0, 테스트 1곳만. 화면·exporter는 `labelTapePalette()` 직접 호출.
  - 세 항목 모두 오늘 미삭제(정리 후보, 실행 승인 아님).
- **2부(화면 ↔ 초안 연결부) 결론:** 초안 조립 지점은 production 전체에서 `DetailViewModel.persistDraftNow()` 하나(autosave 900ms·`flushDraftNow` ON_STOP·`awaitPendingStyleSaves` 이탈 모두 여기로 수렴). ViewModel 상태 11개(꾸미기 목록 6 + 선택 id 5) ↔ `PostcardEditDraft` 필드 11개 ↔ `loadStickerSealStateAndAutoRestoreDraft` 복원 11개가 1:1 대칭. `PhotoStickerItem`·`MaskingTapeItem`(사진 테이프 = `style == PHOTO` + `photoUri`) 각 13필드도 직렬화 1:1. undo/redo·`StickerEditMode`·조준 세션·탭·앞뒷면 보기는 의도적 transient, 배경·스타일·문구·뒷면은 Room 별도 저장.
  - 비대칭(위험 낮음): 사진 스티커는 복원 시 URI 검증·누끼 복구(`validateAndRepairRestoredStickers`)를 하지만 사진 테이프 `photoUri`는 검증 없이 복원(파일 없으면 사진 없는 빈 테이프로 표시, 크래시 없음). 복원에서 빠진 스티커의 `selectedStickerId`가 남아도 소비부가 전부 `==`/`find`라 "선택 없음"으로 동작.
  - 판단 보류: 진입 직후 확정 상태 표시 ~ 초안 덮어쓰기 사이 수 ms 창에서 한 편집은 초안 복원에 덮일 수 있음(실기기 없이는 판단 불가, 영속 데이터 손상 아님).
  - 실행 검증 없는 단계: `persistDraftNow` 조립, 초안 → 화면 적용, `validateAndRepairRestoredStickers`, `revertToConfirmedState`, `promoteDraftStickerBackgrounds`. 모두 private + Context라 JVM 불가 → 오늘 테스트 추가 0.

### ⚠️ 공백 A — 사진 파일 정리가 확정본 참조를 보지 않음 (현재 위험, 미수정)

- **위치:** `DetailViewModel.isStickerFileStillReferenced`(사진 스티커 원본·누끼)와 `isMaskingTapePhotoStillReferenced`(사진 테이프 사진)가 "현재 목록 + undo/redo 스택"만 참조로 본다. `confirmedStickersBaseline`·`confirmedMaskingTapesBaseline`과 디스크의 확정 상태 파일은 참조 판정에 들어가지 않는다. 최종 삭제 함수 `PhotoStickerImageStorage.deleteOriginalIfUnreferenced`·`MaskingTapePhotoStorage.deleteIfUnreferenced`도 넘겨받은 목록만 본다. 확정 저장은 사진 테이프 파일을 다른 위치로 옮기지 않으므로 확정 상태와 편집 중 상태가 같은 `masking_tape_photos/` 파일을 공유한다.
- **재현 경로(코드 추적, 실기기 미재현):** 확정 저장된 사진 스티커/사진 테이프를 편집 화면에서 삭제(삭제 직전 스냅샷이 undo 스택에 들어가 정리 후보로 보류) → 같은 세션에서 같은 종류를 스티커 30회(`STICKER_HISTORY_LIMIT`)/테이프 50회(`MASKING_TAPE_HISTORY_LIMIT`) 넘게 편집해 그 스냅샷이 스택에서 밀려남 → sweep이 원본 파일을 **실제 삭제**. 이후 "원래대로"(`revertToConfirmedState`)를 누르거나 완료 없이 확정본이 쓰이는 곳에서 그 사진이 깨진다. 파일 삭제라 되돌릴 수 없다.
- **기존 기록과의 관계:** 스티커 쪽은 `docs/ai/archive/audits/detail-structure-audit-2026-08-06.md` §12 위험 1에 "되돌리기 후 깨진 이미지 표시, 낮음(파일 자체 손상 아님)"으로 기록돼 있었다. 이번 조사로 ① 실제로는 확정본이 참조하는 **파일 삭제**이고 ② 이후 추가된 사진 마스킹테이프에도 같은 구조가 있음을 확인했다.
- **보호 현황:** JVM·structure·androidTest 모두 없음. `MaskingTapePhotoStorage`·`PhotoStickerImageStorage` 삭제 함수 직접 테스트도 없음.
- **수정 시 고려점(설계 미확정):** 참조 집합에 확정 baseline을 포함하는 것이 최소 후보지만 삭제 정책 변경이라 별도 승인 필요. 확정 저장 성공 후 baseline 갱신 시점, 다른 엽서·초안의 공유 여부, `OrphanFileDiagnostics`와의 관계를 함께 확인해야 한다. DB/schema 무관.
- **재개 조건:** 사용자가 공백 A 수정 작업을 별도로 승인할 것. 그전까지 production 무변경.

- **독립 상태:** 구현 없음(조사만) / 자동 검증 미실행(코드 변경 없음, 불필요) / 실기기 QA 불필요(문서-only) / TEST-COVERAGE-MAP 변경 없음(테스트 변화 없음) / repository HANDOFF 최신화 / commit·push는 이 기록 commit으로 수행.
- **다음 후보(실행 승인 아님):** ① 100일차 1부 — 사진 스티커·사진 테이프 포함 초안 왕복(SAFE androidTest 후보 검토) ② 공백 A 수정 여부 결정 ③ 사진 테이프 `photoUri` 복원 검증(공백 A와 묶어 검토) ④ 1부 정리 후보 3건.


## 98일차 1·2단계: 코드 클린 day 시작 (dead code 감사 → import 정리 + 삭제 gate 취소 전파, commit·push·CI 성공)

확인일: 2026-10-09. 수동 표준 모드(98일차 1·2단계 작업지시서), 담당 Claude Code. 98일차 전체 흐름: dead code 감사 → import 정리 + 삭제 gate 취소 전파 → 고아 Repository/DAO·옛 UI 제거 → 템플릿 subsystem 제거 → PostcardImageStorage 제거 → 테스트 유효성 감사·중복 11건 제거 → 보호 공백 2개 보강.

- **시작 상태:** `feature/photo-sticker`, HEAD `4225a04`, local/origin 0/0, tracked clean. 보호 untracked 3종(`.codex-config.candidate.toml`, `.kotlin/`, `postcard_paper_fiber_tile.png`) — 미수정·미stage.
- **1단계(읽기 전용 감사) 결론:** A등급(삭제 가치 높음) — `PostcardRepository`의 호출부 0 래퍼 7개(`deletePostcard`, `updatePostcardMessageFont/DateFormat/DateTextScale`, `updatePostcardEnvelopeStyle/EnvelopePostmarked`, `clearPostcardEnvelope`), `EditorEmptyHint`, `EditorSegmentedTabRow`, `GalleryViewMode`, `PostcardImageStorage`(+`PostcardImageStorageTest` 6건). B — `updatePostcardTemplateStyle`(휴면 템플릿 쓰기 경로), `presetLabelTapeStyles`/`tapePalette()`(test 전용), 중복 helper(`rotateBitmapUsingExif` 3벌, `createPinkingPath` 화면/exporter 2벌, `getFileExtension` 2벌, exporter 스티커용 `drawCenterCroppedBitmap`). C(유지) — legacy enum 항목, 봉투 컬럼, 템플릿 subsystem, `OrphanFileDiagnostics`, `PondController.sequence`, test seam, Hilt/framework 진입점. **1단계 보고의 "미사용 import production 22개"는 오집계 — 실제 21개.**
- **2단계 변경 (`480a5ef`):**
  - 미사용 import 27줄 삭제(main 7파일 21줄, test 5파일 6줄). 파일마다 이름이 주석까지 포함해 다른 곳에 0회임을 확인. KDoc 링크용 import 2개(`GalleryScreen` LazyColumn, `AppIntroScreen` SEAL_POSTMARK_DATE_TEXT_RATIO)는 유지.
  - `PostcardDeletionManager.kt` — DB-우선 gate를 `internal suspend fun deletePostcardDatabaseFirst`로 떼고 Manager는 그대로 위임. `runCatching`(취소까지 "DB 삭제 실패"로 흡수) → `try/catch`로 `CancellationException`은 재던지고 나머지 `Throwable`은 기존과 같은 실패 결과. DB 삭제 성공 → 파일 정리 순서, 실패 시 파일 0건, public API 불변.
  - 신규 `PostcardDeletionDatabaseFirstGateTest`(JVM 2건: 취소 전파·파일 정리 0건 / 일반 DB 오류 → 실패 결과·파일 0건). gate를 `runCatching`으로 되돌리는 일시 변형에서 취소 테스트 실패 확인 후 원복.
  - `TEST-COVERAGE-MAP.md` 갱신(JVM 930→932, 테스트 파일 94→95, XML 95→96, 파일 삭제 섹션에 gate JVM 보호 추가).
- **검증:** 로컬 `testDebugUnitTest` 932/932(XML 96, 실패·오류·skip 0), `assembleDebug`·`assembleDebugAndroidTest` 성공. 실사용 기기 instrumentation 미실행(불필요). GitHub Actions CI run `37897882044` 성공(JVM unit test·assembleDebug·assembleDebugAndroidTest). 실기기 QA 불필요 — 취소는 사실상 ViewModel 종료(`viewModelScope` 취소) 때만 일어나 사용자에게 보이는 결과가 없음. 기존 경고 `VisitRecordTest.kt:84` 불필요한 `!!`는 이번 변경과 무관(미수정).
- **봉투·템플릿 legacy 추가 조사(읽기 전용, 사용자 사실: 봉투 사용 엽서 0, 템플릿 적용 엽서 0):**
  - 봉투: 쓰기는 사용자가 봉투를 고를 때만(`65fe77b` 08-04 ~ `7fe0047` 08-05), 자동 기록 경로 없음 → 실제 행은 전부 NULL/0으로 봐도 됨. 컬럼 제거는 DB 19→20 + 새 `MIGRATION_19_20` 필요(minSdk 26이라 `DROP COLUMN` 불가 → 테이블 재생성·전체 행 복사), 기존 migration 수정은 불필요하지만 Entity 필드도 같이 지워야 함. 검증할 migration 계측(`PostcardFullMigrationChainTest`, CONDITIONAL)은 실사용 기기에서 실행 불가. 이득은 2컬럼뿐 → **컬럼 유지, Repository 래퍼 + DAO 쿼리 3개만 제거 추천**(schema 무영향).
  - 템플릿: `Postcard`에 템플릿 전용 컬럼 없음(DAO `updatePostcardTemplateStyle`은 기존 스타일 컬럼 갱신일 뿐). 파일(`filesDir/postcard_templates/`)은 사용자가 "내 템플릿 저장/이름 변경/덮어쓰기"를 직접 눌렀을 때만 생성(07-24~08-28). "적용 0"은 "저장 0"과 다름. `allowBackup=true`(규칙 없음) + 10-05 런처 삭제 후 7~8월 클라우드 백업 자동 복원 → 그 시기 템플릿 파일이 지금 기기에 있을 수 있음. subsystem을 지워도 파일은 안 지워짐(삭제 코드 없음, `PostcardDeletionManager`·`OrphanFileDiagnostics` 무관) — 읽는 코드만 사라짐. **파일 존재 실측 전까지 판단 보류.**(→ 아래 실측으로 해소)
- **템플릿 폴더 실기기 실측(읽기 전용, 사용자 승인):** 기기 `[승인된 실사용 기기 식별자 비공개]`(SM-S936N) 1대만 연결 확인. 설치 앱은 DEBUGGABLE, firstInstallTime 2026-10-05 14:19(그날 재설치·백업 복원과 일치). `adb shell run-as com.postcardmemory ls -la files/`, `ls -laR files/postcard_templates`만 실행 — `postcard_templates/`는 존재(백업 복원으로 생김)하지만 `templates/`·`previews/` 모두 **비어 있음(숨김 포함 0개)**. 수정·삭제·이동 0건. → 사용자 템플릿 파일 0개 확인, 템플릿 subsystem 제거의 파일 보존 전제는 해소(제거 자체는 미승인).
- **사용자 결정(2단계 후):** 봉투 DB 컬럼·migration·schema 유지. 다음 코드 클린 후보 확정 = schema와 무관한 Repository/DAO 고아 메서드 + `EditorEmptyHint`·`EditorSegmentedTabRow`·`GalleryViewMode`. `PostcardImageStorage`와 전용 테스트 제거는 별도 묶음으로 보류.
- **Git:** `480a5ef` commit·push, local/origin 0/0, CI 성공. 보호 untracked 3종 그대로.
- **다음 후보(실행 승인 아님):** ① ~~확정된 코드 클린 묶음~~ → 아래 3단계에서 완료(`0fd4c1f`) ② ~~템플릿 subsystem 제거~~ → 아래 4단계에서 완료(`f59796d`) ③ ~~보류 묶음: `PostcardImageStorage`+전용 테스트~~ → 아래 5단계에서 완료(`84bf188`) ④ `PostcardDeletionManagerTest` KDoc의 "순수 JUnit으로 순서 재현 불가" 문장은 이제 일부 낡음(gate는 JVM으로 재현됨).


## 98일차 3단계: 확정 dead code 제거 (commit·push·CI 성공)

98일차 3단계 작업지시서 범위. 시작 HEAD `d1bbe2a`, local/origin 0/0, tracked clean.

- **변경 (`0fd4c1f`, 4파일 +2/−227):**
  - `PostcardRepository.kt` — 호출부 0 래퍼 7개 삭제: `deletePostcard(postcard)`, `updatePostcardMessageFont`, `updatePostcardDateFormat`, `updatePostcardDateTextScale`, `updatePostcardEnvelopeStyle`, `updatePostcardEnvelopePostmarked`, `clearPostcardEnvelope`. 삭제 안내 주석은 `deletePostcardById` 하나를 가리키도록 단수로 수정.
  - `PostcardDao.kt` — 위 래퍼만 쓰던 쿼리 7개 삭제(`@Delete deletePostcard`, font/date 3개, 봉투 3개와 그 KDoc 2개) + `import androidx.room.Delete`.
  - `EditorSharedControls.kt` — `EditorEmptyHint`, `EditorSegmentedTabRow` 삭제, 이 둘만 쓰던 import 2개(`border`, `PaperField`) 삭제, `EditorQuietHint` KDoc의 `EditorEmptyHint` 언급 제거.
  - `ui/gallery/GalleryViewMode.kt` — 파일 삭제.
- **유지(미변경):** 봉투 Entity 컬럼·`MIGRATION_16_17`·schema JSON(ksp 재생성 후에도 diff 없음)·DB version 19, 템플릿 subsystem과 `updatePostcardTemplateStyle`, `PostcardImageStorage`·전용 테스트, 부재 단언 구조 테스트(`EditorSubcategoryNavBarStructureTest`, `MaskingTapeCreationGrammarStructureTest`, `GalleryViewSelectionStructureTest`).
- **검증:** 로컬 `testDebugUnitTest` 932/932(XML 96, 실패·오류·skip 0, 테스트 수 변화 없음 → TEST-COVERAGE-MAP 변경 없음), `assembleDebug`·`assembleDebugAndroidTest` 성공(androidTest의 `PostcardDao by dao` 위임 컴파일 포함), `git diff --check` 통과. GitHub Actions CI run `37899321199` 성공. 실기기 QA 불필요(호출부 0 코드 제거, UI·schema·저장 포맷 불변).
- **삭제 후 재스캔:** 새로 고아가 된 선언·import 없음. 남은 호출부 0 후보는 기존 별도 묶음(템플릿 subsystem, `PostcardImageStorage`)뿐.
- **Git:** `0fd4c1f` commit·push, local/origin 0/0. 보호 untracked 3종 그대로.


## 98일차 4단계: 템플릿 subsystem 전체 제거 (commit·push·CI 성공)

98일차 4단계 작업지시서 범위(사용자 승인: 템플릿 적용 엽서 0, 실기기 `postcard_templates/templates`·`previews` 0개, UI 진입 경로 없음, 템플릿 전용 컬럼 없음). 시작 HEAD `56cd147`, local/origin 0/0, tracked clean.

- **참조 재확인:** 템플릿 선언(`PostcardTemplate`·`PostcardTemplateStyle`·`PostcardTemplateSeal`·`TemplateSource`·`toTemplateStyle`·`applyTemplateStyle`·`resolveEffectiveSelectedTemplateId`·`parsePostcardTemplate`·`BuiltInTemplates`·`PostcardTemplateStorage`·`PostcardTemplateSection`·`PostcardTemplateCard`·`rememberTemplatePreviewBitmap`)은 템플릿 파일끼리만 서로 참조하고, 바깥 참조는 `updatePostcardTemplateStyle`(Repository↔DAO 자기들끼리)과 주석 4곳뿐. 템플릿 UI가 쓰던 string/drawable 리소스 없음.
- **변경 (`f59796d`, 15파일 +14/−1606):**
  - 삭제 production 파일 4개(1008줄): `ui/detail/BuiltInTemplates.kt`, `ui/detail/PostcardTemplate.kt`, `ui/detail/PostcardTemplateRow.kt`, `utils/PostcardTemplateStorage.kt`.
  - `PostcardRepository.kt`(−48)·`PostcardDao.kt`(−57) — `updatePostcardTemplateStyle`과 DAO 쿼리·KDoc 삭제.
  - 삭제 test 파일 3개(481줄, 27건): `PostcardTemplateTest` 15, `BuiltInTemplatesTest` 5, `PostcardTemplateStorageTest` 7. 모두 템플릿 직렬화·목록·템플릿 파일 저장소만 검증(일반 스타일·Room·다른 저장소 계약 없음, 구조 테스트·replica 아님) → 남길 부분 없음.
  - 주석만 수정: `PostcardSealItem.kt`(같은 정책 예시에서 `parseTemplateSeal` 제거), `VisitRecordStorage.kt`(KDoc 링크 `[PostcardTemplateStorage]` 제거), `PostcardSealItemTest.kt`(발견 기록은 유지하고 "당시의 템플릿 파서(98일차 제거)"로 표기), `VisitRecordStorageTest.kt`, `BackgroundColorSaveRaceTest.kt`(이미 없던 `TemplateStyleSaveRollbackTest` 언급 제거).
  - `TEST-COVERAGE-MAP.md` — JVM 932→905, 테스트 파일 95→92, XML 96→93, CI 행 갱신, 98일차 4단계 메모 추가.
- **유지(미변경):** Room schema JSON(ksp 재생성 후 diff 없음)·DB version 19·migration·`Postcard` 스타일 컬럼·스타일 enum/렌더러. 실기기 `filesDir/postcard_templates/` 빈 폴더는 그대로(삭제 명령·cleanup 코드 추가 없음). `PostcardImageStorage`·전용 테스트(5단계 예정, 별도 commit).
- **검증:** 로컬 `testDebugUnitTest` 905/905(XML 93, 실패·오류·skip 0), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과. 실사용 기기 instrumentation 불필요(`app/src/androidTest` 무변경). GitHub Actions CI run `37901299271` 성공(JVM unit test·assembleDebug·assembleDebugAndroidTest). 3단계 HANDOFF commit `56cd147`의 CI run `37899936549`도 성공. 실기기 QA 불필요(화면에 진입 경로가 없던 코드 제거, schema·저장 포맷 불변).
- **삭제 후 재스캔:** 지운 파일이 쓰던 프로젝트 선언 83개 중 새로 고아가 된 것 0개(한 파일에만 남은 이름은 지역 변수 동명이인뿐). 미사용 import 없음(지운 파일 외 import 변경 불필요).
- **Git:** `f59796d` commit·push, local/origin 0/0. 보호 untracked 3종 그대로.
- **다음 후보(실행 승인 아님):** ~~98일차 5단계 `PostcardImageStorage`+전용 테스트 제거~~ → 아래 5단계에서 완료(`84bf188`). 기타: `PostcardDeletionManagerTest` KDoc 일부 낡음, B등급 중복 helper.

## 98일차 5단계: PostcardImageStorage + 전용 테스트 제거 (commit·push·CI 성공)

98일차 5단계 작업지시서 범위. 시작 HEAD `4508d5f`, local/origin 0/0, tracked clean, 보호 untracked 3종 그대로.

- **참조 재확인:** `PostcardImageStorage`/`deleteIfOwnedByApp`는 production·androidTest·Manifest·XML 참조 0. 남은 언급은 전용 테스트와 `BackgroundColorSaveRaceTest` 주석 2곳뿐(reflection·구조 테스트 참조 없음). object가 쓰던 `isInsideDirectory`는 `AppFileOwnership.kt`의 공용 helper로 `PostcardDeletionManager`·`PhotoStickerImageStorage`·`MaskingTapePhotoStorage`·`DetailViewModel`이 계속 사용 → 유지.
- **변경 (`84bf188`, 4파일 +10/−127):**
  - 삭제 production `utils/PostcardImageStorage.kt`(36줄).
  - 삭제 test `utils/PostcardImageStorageTest.kt`(83줄, 6건: filesDir 안 삭제·밖 보존·null/빈 경로·없는 파일·같은 경로). object만 직접 검증 → 남길 부분 없음. 경계 판정은 `AppFileOwnershipTest`, 실제 엽서 파일 삭제는 `PostcardDeletionManagerTest`·`PostcardDeletionDatabaseFirstGateTest`·`DecorationDirectoryContractTest`가 계속 보호.
  - `BackgroundColorSaveRaceTest.kt` 주석 2곳만 "98일차에 제거된 옛 헬퍼"로 수정(KDoc 링크 → 일반 코드 표기, 테스트 동작 무변경).
  - `TEST-COVERAGE-MAP.md` — JVM 905→899, 테스트 파일 92→91, XML 93→92, CI 행 갱신, 98일차 5단계 메모 추가.
- **유지(미변경):** `PostcardDeletionManager`·삭제 순서·경로 안전 검사, 일반 이미지·사진 스티커 저장, exporter·공유 캐시 정리, Room schema JSON(diff 없음)·migration·DB version 19, 기존 엽서 파일·템플릿 빈 폴더.
- **검증:** 로컬 `testDebugUnitTest` 899/899(XML 92, 실패·오류·skip 0), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과. 실사용 기기 instrumentation 불필요(`app/src/androidTest` 무변경). GitHub Actions CI run `37902444635` 성공(JVM unit test·assembleDebug·assembleDebugAndroidTest). 실기기 QA 불필요(호출부 0 코드 제거, 저장 흐름·schema 무변경).
- **삭제 후 재스캔:** 새 고아 선언·미사용 import·전용 상수/fixture 없음(지운 파일은 `Context`·`File`만 import, 자체 상수 없음).
- **Git:** `84bf188` commit·push, local/origin 0/0. 보호 untracked 3종 그대로.
- **다음 후보(실행 승인 아님):** `PostcardDeletionManagerTest` KDoc의 "순수 JUnit으로 순서 재현 불가" 문장 일부 낡음, B등급 중복 helper. 98일차 작업지시서상 예정 단계는 모두 끝남.

## 98일차 추가: 테스트 유효성 감사 → 확실한 중복 테스트 11건 제거 (commit·push·CI 성공)

98일차 추가 작업지시서 2건(읽기 전용 감사 → 후속 정리) 범위. 시작 HEAD `46c232c`, local/origin 0/0, tracked clean, 보호 untracked 3종 그대로.

- **감사(읽기 전용) 결론:** JVM 899개/91파일 + androidTest 20개/7파일 전수. 대략 A(유지 필수) ~453, B(유지 가치) ~410, C(정리 후보) 22, D(판단 보류) 22 — A/B는 파일 단위 근사치. 본문 해시로 찾은 완전 중복은 `ConfirmSaveLogicTest` 4개뿐, assert 없는 테스트 4개는 모두 "예외 안 남" 검사라 유효, 미사용 test helper 없음, production 이름을 테스트만 쓰는 경우는 `presetLabelTapeStyles`·`tapePalette()`와 의도된 test seam(`VisitRecordStorage.load`, `FutureMailOpeningGuard.isOpening`)뿐. androidTest 정리 후보 없음.
- **변경 (`1215e7d`, 12파일 +56/−186):**
  - 삭제 11건: `ConfirmSaveLogicTest` 3(전부 저장 성공 — `whenStickersAndSealsBothSaved`와 본문 동일), `AppIntroMessageLogicTest` 4(33일차 2건 → `atEachDriverNumberMilestone`·`milestoneMessages_matchFixedSpec`, 32·34일차 2건 → `daysAdjacentToDriverNumberMilestones`; 77일차 회귀 방지 `atNonMilestoneVisitDays` 유지), `PostcardOverlayExportLogicTest` 3(`rectangularFallbackSize_*` → `fallbackSize_widthHeight_*` 2건), `VisitCalendarTest` 1(`todayVisitColorApplies…` → `visitDayFillColorIsDarkerOnlyForToday…`, 나머지 단언은 fixture Set 동어반복).
  - 살아 있는 테스트의 죽은 단언 1줄: `MaskingTapeCreationGrammarStructureTest.selectedTapeActionsStayFlatTextActions`의 `EditorOutlineButton`(78일차 삭제) 부재 단언 → 편집·복제·삭제 존재 검사는 그대로.
  - 설명 정정(테스트 동작 무변경): `ConfirmSaveHistoryClearStructureTest`(“최소 4회” → 실제 `>= 3`이 증명하는 범위), `StickerEditModeTest`(툴바는 배경제거·뒤로·앞으로만, enum 미사용 사실), `PostcardTest`(두 기본값의 migration 확인은 `PostcardFullMigrationChainTest` 담당·CONDITIONAL), `PostcardOverlayExportLogicTest` 헤더(현재 범위)와 가로세로 fallback 섹션 설명, `PostcardEditDraftTest`(스티커/도장 포함 초안 완전 왕복 테스트는 없음 — 보호 공백 명시), `StickerPositionCalculationsStructureTest`(“9개 호출부” 고정 숫자·검사하지 않는 시그니처 주장 제거).
  - production 주석만: `LabelStickerItem.kt`의 `presetLabelTapeStyles` KDoc(현재 화면은 프리셋 줄이 아니라 색상 선택기, 이 값은 테스트만 참조). 실행 코드 무변경.
  - `TEST-COVERAGE-MAP.md` — JVM 899→888, 파일 91·XML 92·구조 165 불변, CI 행 갱신, 98일차 6단계 메모.
- **유지(이번 승인 밖, 미변경):** C 나머지 11건(삭제된 이름 부재 단언 6 + DetailScreen 분리 흔적 `noLongerDeclares…` 5), D 22건 전부(`StickerEditModeTest`, `presetLabelTapeStyles_excludesCustomMarkerEntry`, `GalleryPagerTargetIndex` 방어 경로 3, `DetailScreenExitSaveLossTest` 3, `StyleSaveRaceTest` 3, 선언 개수 6, 호출부 개수 2, 순수성 토큰 2, `noLongerCallsToolbarDirectly` 1), androidTest 20건, Fake/replica 저장 경합 테스트.
- **검증:** 로컬 `testDebugUnitTest` 888/888(XML 92, 실패·오류·skip 0; 파일별 ConfirmSave 12·AppIntroMessage 14·OverlayExport 53·VisitCalendar 53), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과, `app/src/androidTest` 무변경. GitHub Actions CI run `37911387665` 성공(JVM unit test·assembleDebug·assembleDebugAndroidTest). 실기기 QA 불필요(테스트·주석만, 앱 동작 무변경).
- **삭제 후 재스캔:** 변경 테스트 파일 미사용 import 0, 빈 테스트 클래스 0, 삭제 테스트 이름을 가리키는 주석·문서 0(archive 제외), 새 helper 고아 없음. 새 삭제 후보 없음.
- **Git:** `1215e7d` commit·push, local/origin 0/0. 보호 untracked 3종 그대로.
- **다음 후보(실행 승인 아님):** ① 보호 공백 — 스티커/도장 포함 초안 완전 왕복 테스트 없음, `awaitPendingStyleSaves` 목록에서 새 저장 Job 누락을 잡는 테스트 없음(현재는 `draftAutosaveJob`(별도 처리) 외 전 Job 포함 확인) ② production 후보 — `DetailScreen`의 `stickerEditMode`가 재대입되지 않아 Scale/Rotate 제스처 분기 도달 불가, `presetLabelTapeStyles`·`tapePalette()` 화면 미사용, `LabelTapeStyle` KDoc의 "프리셋 그리드" 표현 낡음 ③ C 나머지 11건·D 22건 판단 ④ 구조 테스트 helper 중복(자체 파일 읽기 12파일, `extractBalancedCall` 4벌), `FutureMailOpeningGuardTest.kt`에 클래스 2개, `everyDecorationHistoryHasClearFunctionAndIsUsedInAllThreePaths` 이름이 실제 검사보다 강함.

## 98일차 추가: 테스트 보호 공백 2개 보강 (commit·push·CI 성공)

98일차 추가 작업지시서(보호 공백 보강) 범위. 시작 HEAD `5aa77b4`, local/origin 0/0, tracked clean, 보호 untracked 3종 그대로.

- **조사 결과 — 초안:** 실제 경로는 `PostcardDraftStorage.saveDraftAtomically(filesDir, draft)`(임시 파일 → `AtomicFileReplace`) / `loadDraft(filesDir, id)` → `PostcardEditDraft.serialize()`·`parsePostcardEditDraft()`. 두 함수 모두 Context 없는 internal 오버로드가 있어 JVM `TemporaryFolder`로 production 경로를 그대로 쓸 수 있음. JVM 불가: `PhotoStickerItem`(Uri 3개)과 `style == PHOTO` 마스킹테이프(`photoUri`) — Robolectric·`returnDefaultValues` 없음, `Uri.parse` 실패 시 항목이 조용히 버려짐. 도장(`PostcardSealItem`)은 Uri를 쓰지 않음(기존 `PostcardEditDraftTest` 머리 주석이 틀렸음). 초안이 담는 요소: 사진 스티커·도장·낙서·텍스트 스티커·마스킹테이프·라벨 스티커와 각 선택 id(사진·배경·문구 등은 Room 실시간 저장이라 초안 밖).
- **조사 결과 — 이탈 저장:** `awaitPendingStyleSaves()`의 `listOfNotNull` join 목록 19개 = `DetailViewModel`의 `Job?` 필드 20개 − `draftAutosaveJob`(debounce라 join 대신 cancel 후 `persistDraftNow()` 즉시 실행). 기존 보호선은 Fake/replica(`DetailScreenExitSaveGuaranteeTest`·`DetailScreenExitSaveLossTest`)뿐이라 실제 목록 누락은 못 잡았음. ViewModel은 JVM에서 생성 불가 → 구조 테스트 외 seam 없음, production 변경 불필요.
- **변경 (`0e0a274`, 4파일 +281/−15, production 코드 무변경):**
  - `PostcardDraftStorageTest.saveDraftAtomically_thenLoadDraft_draftWithEveryNonPhotoDecorationKeepsAllFields` — 도장 2(offset 없는 미니 도장 포함)·낙서 2(펜·형광펜)·텍스트 스티커 1(외곽선 색)·마스킹테이프 2(프리셋, 커스텀 색/무늬/가장자리/길이/굵기)·라벨 2(프리셋, 커스텀 색)·선택 id를 실제 저장→파일→읽기 후 객체 전체 equals. 정규화되지 않는 값만 사용. Fake·replica 없음.
  - 새 파일 `PendingStyleSaveCoverageStructureTest.everyDeclaredSaveJob_isJoinedOnExit_orExplicitlyHandledSeparately` — 소스에서 `Job?` 필드 전체 추출 → (선언 − 예외) ⊆ join 목록. 예외 맵은 이유 주석 + 대체 처리(`draftAutosaveJob?.cancel()`, `persistDraftNow()`) 존재와 "예외가 실제 선언돼 있는지"(추출 깨짐·낡은 예외 감지)까지 확인. 개수·이름 목록 고정 없음. 한계: Job 필드 없이 바로 launch하는 저장은 못 잡음.
  - `PostcardEditDraftTest` 머리 주석·낙서 섹션 주석 정정(도장은 Uri 미사용, 완전 왕복은 `PostcardDraftStorageTest`가 담당).
  - `TEST-COVERAGE-MAP.md` — JVM 888→890, 파일 91→92, XML 92→93, 구조 165→166, 초안·lifecycle 항목 보호 범위, CI 행, 98일차 7단계 메모.
- **mutation 확인(작업트리 임시 적용 → scratchpad 백업으로 원상복구, `git diff app/src/main` 0 확인, commit에 없음):** 초안 직렬화의 텍스트 스티커/마스킹테이프 줄 순서 교환 → 새 초안 테스트만 실패(기존 `PostcardEditDraftTest` 29건 전부 통과 — 실제로 비어 있던 공백). 텍스트 스티커 외곽선 색 역직렬화 누락 → 새 테스트 + 기존 `TextStickerItemTest` 2건 실패. join 목록에서 `confirmSaveJob` 제거 / 목록에 없는 새 `Job?` 필드 추가 → 새 구조 테스트가 해당 이름을 메시지에 담아 실패.
- **검증:** 신규 2건 단독 통과, 관련(`PostcardDraftStorageTest` 30·`PostcardEditDraftTest` 29) 통과, 전체 `testDebugUnitTest` 890/890(XML 93, 실패·오류·skip 0, 전부 이번 실행 생성), `assembleDebug`·`assembleDebugAndroidTest` 성공, `git diff --check` 통과, `app/src/androidTest` 무변경(20건/7파일). GitHub Actions CI run `37915260950` 성공(JVM unit test·assembleDebug·assembleDebugAndroidTest). 실기기 QA 불필요(테스트·주석·문서만, 앱 동작 무변경). DB/schema/migration 무변경.
- **Git:** `0e0a274` commit·push, local/origin 0/0. 보호 untracked 3종 그대로.
- **남은 공백(실행 승인 아님):** 사진 스티커·사진 테이프를 포함한 초안 완전 왕복(JVM 불가, androidTest로 만들면 SAFE 등급 검토·승인 실행 필요), Job 없이 launch하는 저장 경로 감지, ViewModel 상태 → 초안 객체 조립(`persistDraftNow`)과 초안 → 화면 복원 적용 단계는 여전히 실행 검증 없음. 이전 후보(StickerEditMode 죽은 분기, `presetLabelTapeStyles`·`tapePalette()`, C 11·D 22, helper 중복)는 이번에 손대지 않음.

---

# HANDOFF — 97일차: 주석 감사 + 낡은 주석·끊어진 지시서 참조 정리 (주석-only, commit·push·CI 성공)

확인일: 2026-10-08. 수동 표준 모드(97일차 1·2단계 작업지시서), 담당 Claude Code.

- **시작 상태:** `feature/photo-sticker`, HEAD `4ce281e`, local/origin 0/0, tracked clean. 보호 untracked 3종(`.codex-config.candidate.toml`, `.kotlin/`, `postcard_paper_fiber_tile.png`) 존재 — 미수정·미stage.
- **1단계(읽기 전용 감사) 결과:** 조사 221파일(main 116, test 95, androidTest 7, gradle `.kts` 3 별도), 주석 포함 204파일, 주석 줄 5,885(`//` 1,564줄, KDoc 839블록/4,098줄, `/* */` 46블록/223줄) — 문자열·template을 구분한 자체 lexer 기준 **근사치**. TODO/FIXME 0, STOP 1(`VisitCalendarDrawer` 대체공휴일, 현재 코드와 일치), 작업일차 주석 187개(78파일; `AppIntroScreen`의 "33일차"는 누적 방문일 도메인 용어라 작업일 아님), QA 42·실기기 41, 저장소 밖 "작업지시서 N절" 인용 20곳(13파일). 좋은 주석 예: `PostcardTemplate.kt` 휴면 사유, `PostcardDatabase` MIGRATION_14_15, `DetailViewModel` 배경 이미지 파일 비삭제 이유, `PhotoStickerEdgeStyle` 난수 순서 계약.
- **2단계 승인 범위:** 1순위(낡은 주석 갱신) + 2순위(작업지시서 참조 정리)만.
- **변경 (`32f871f`, 13파일 +47/−64, 주석만):**
  - `GalleryRetroClock.kt` — v2/v3 폭 변천사를 걷어내고 현재 구조(몸체 = 고정 크기 오림 이미지, 글자 폭에 맞춰 닫히는 것은 `GalleryRetroClockFace`뿐)로 갱신. Face 쪽 "(v3)"·"v2 배너 폭" 근거도 현재화.
  - `GalleryMemoryDensityStructureTest.kt` — KDoc이 제거된 얼굴·하트 구조를 "고정한다"던 모순을 현재 계약(비례형 중성펜 막대 + 전체 폭 구분선 하나 + 월 숫자, 걷어낸 요소 재유입 방지)으로 갱신. 테스트 본문·assertion·이름 불변.
  - `VisitCalendarDrawer.kt` — 자투리 주석의 낡은 "96일차 추가(실험)" 머리말 제거(새 날짜 태그로 대체하지 않음), 102줄 공휴일 중복 주석 삭제(133줄 KDoc·STOP 계약 유지).
  - 작업지시서 참조 19곳 정리(main: `DetailScreen`, `LabelStickerItem`, `MaskingTapeDetailScreen`, `MaskingTapeItem`, `GalleryRetroClock`, `GalleryScreen` / test: `LabelStickerLayerOrderStructureTest`, `MaskingTapeItemTest`, `GalleryMemoryDensityTest`, `GalleryMonthlyGridStructureTest`, `VisitCalendarTest`). 문서 좌표만 제거하고 설계 이유는 보존. `AGENTS.md 5절` 참조 2곳은 실존 문서라 유지.
- **코드 비변경 확인:** 13파일 각각 HEAD와 작업본의 주석 제거 코드가 동일(`ALL CODE IDENTICAL`), diff의 비주석 +/− 줄 0. `git diff --check` 통과.
- **검증:** 주석-only라 로컬 테스트 미실행(위 기계 대조로 대체). GitHub Actions CI run `37738657682` 성공(JVM unit test·assembleDebug·assembleDebugAndroidTest). 실기기 QA 불필요(실행 동작 변경 없음). TEST-COVERAGE-MAP 변경 없음(테스트 수·의미 불변).
- **Git:** `32f871f` commit·push, local/origin 0/0. 보호 untracked 3종 그대로.
- **보류(실행 승인 아님):** 연대기형 테스트 KDoc 축약(`StickerEditModeToolbarStructureTest`, `SaveErrorDialogStructureTest`, `EditorSubcategoryNavBarStructureTest`, `GalleryViewSelectionStructureTest`, `GalleryScreen` 63→88일차 클러스터 설명 등), 복제 설명 정본화(haptic 이유 4곳, 3단 보기→연못 이식 5곳), `Postcard.kt:23` layoutStyle SQL 기본값 `'STANDARD'` 계약 주석 추가, `DatabaseModule.kt` 주석 추가, `PostcardRepository.kt` 주석 추가.
- **새로 발견한 후속 후보:** `GalleryScreen.kt` 빈 상태 주석의 "앞으로 추가될 보기(월별/타임라인/캘린더/우표/기억 밀도)"는 76일차에 삭제된 보기를 미래형으로 나열하는 낡은 주석. "실기기 QA에서 보정한다"(도장·사진·테이프 손 좌표 3곳)는 보정 완료 여부 기록 미확인.
- **기존 미결정 유지:** `postcard_paper_fiber_tile.png` 사용·삭제 여부, 95일차 HANDOFF CI 성공 기록 보정 — 오늘 건드리지 않음.

## 97일차 추가 작업: 주석 감사 후속 정리 (주석-only, commit·push·CI 성공)

위 보류·후속 후보를 97일차 추가 작업지시서 범위에서 이어 처리했어. 시작 HEAD `f8aa232`, local/origin 0/0, tracked clean.

- **변경 (`0652fd7`, 10파일 +56/−80, 주석만):**
  - `GalleryScreen.kt` — 빈 상태 주석의 "앞으로 추가될 보기" 목록 제거(이유만 남김). pager 주석·`GalleryMonthlyGridPage`/`Item` KDoc에서 "76일차 3단 보기 삭제" 경위를 빼고 현재 구조만 남김.
  - `Postcard.kt` — `layoutStyle` SQL 기본값 `'STANDARD'`와 Kotlin `"STAMP"`가 일부러 다르다는 계약 주석 추가(맞추면 schema 검증·Migration 영향, 옛 값은 MIGRATION_14_15가 정규화).
  - `DatabaseModule.kt` — destructive fallback을 쓰지 않고 Migration 누락 시 실패해야 한다는 주석 추가. 등록 구조 테스트는 fallback 부재와 이유를 잠그지 않아 추가함(주석은 `.addMigrations(` 밖이라 테스트 파싱 무영향).
  - `PostcardRepository.kt` — 두 삭제 메서드는 Room 행만 지우며 사용자 삭제는 `PostcardDeletionManager`를 거친다는 주석 추가. 근거: `deletePostcardById` 호출부는 Manager 한 곳, 상세·갤러리 삭제 모두 Manager 경유.
  - 연대기형 테스트 KDoc 축약: `StickerEditModeToolbarStructureTest`, `SaveErrorDialogStructureTest`, `EditorSubcategoryNavBarStructureTest`, `GalleryViewSelectionStructureTest` — 현재 테스트가 막는 계약만 남김.
  - 복제 설명: haptic 이유는 production 3곳 유지, 테스트(`AppIntroVisitPostmarkStructureTest`) 1곳만 축약. 3단 보기→연못 설명은 main 3곳·test 2곳(`GalleryMonthlyGridStructureTest`)에서 경위 제거.
- **조사 후 수정하지 않음:** 손 좌표 "실기기 QA에서 보정한다" 3곳(`SealStampInteraction`, `PhotoStickerPlaceInteraction`, `MaskingTapePlaceInteraction`) — 값은 첫 commit(`0a19187`·`c8a2cf5`·`b9cd53b`) 이후 불변, 기능 QA는 통과했지만 anchor를 항목별로 확인·보정한 기록이 없어 **확인 불가로 유지**. 사용자가 확정으로 판단하면 현재형으로 바꿀 수 있음.
- **코드 비변경 확인:** 10파일 모두 주석 제거 코드가 HEAD와 동일(`ALL CODE IDENTICAL`), 새 주석에 구조 테스트 위험 토큰 없음, `git diff --check` 통과.
- **검증:** 로컬 테스트 미실행(주석-only, 기계 대조로 대체). CI run `37742063755` 성공(JVM unit test·assembleDebug·assembleDebugAndroidTest). 실기기 QA 불필요. TEST-COVERAGE-MAP 변경 없음.
- **남은 후속 후보(실행 승인 아님):** `PostcardRepository.deletePostcard(postcard)`는 production 호출부 0인 dead 메서드(정리는 코드 변경이라 별도 승인). `SaveErrorDialogStructureTest` KDoc의 저장소 밖 문서 참조("제2차 감사 보고서 부록") 남음. 손 좌표 QA 주석 3곳 확정 여부는 사용자 판단 대기.

---

# HANDOFF — 96일차 추가: 월/연도 고르기 칸 뒤 종이 자투리 (구현·자동검증·실기기 QA 완료)

확인일: 2026-10-07. 수동 표준 모드(96일차 추가 작업지시서), 담당 Claude Code. 사용자 선택으로 승인된 화살표를 먼저 `dfac9c6`로 commit·push한 뒤 시작(HEAD = origin). **실험 단계 — 다음 후보는 실행 승인이 아니다.**

- **조사 사실:** MONTH_PICKER(`VisitCalendarMonthPicker`)·YEAR_PICKER(`VisitCalendarYearPicker`) 모두 4열×4행, 칸 = weight(1f)×40dp 가운데 정렬 글자(월 13sp·연도 12sp). 선택은 글자색 InkPrimary+Medium, 현재 월/연도는 26dp 옅은 원. 카드·테두리·배경 없음. `visit_calendar_paper.png`(1122×1402)는 화면 위에서 이미 1회 로드돼 picker 호출부에서 그대로 전달 가능. 종이 자산은 전체가 고른 결이라 하단도 깨끗.
- **변경(미커밋):** `VisitCalendarDrawer.kt` — 두 picker에 `paper` 파라미터(이미 로드한 `calendarPaper` 전달), 칸마다 글자 뒤 `visitCalendarPickerPaperScrap`: 칸에서 4dp씩 안쪽(높이 32dp) 자투리를 손으로 자른 윤곽(`visitCalendarPaperEdgeOutline` 재사용)으로 채우고 달력 장과 같은 아주 옅은 접촉 그림자. 자투리 위치는 순수 함수 `visitCalendarPickerScrapCrop`이 종이 하단 55%~끝에서 칸 seed(월: 96_600+year×13+month, 연도: 146_600+year)로 골라 칸마다 결·가장자리가 다름. 종이결 배율은 종이 폭 = grid 한 줄 폭. 새 자산·테이프·리본·펜 없음. 칸 크기·글자·선택 표시·현재 원·클릭·swipe 그대로.
- **테스트:** `VisitCalendarTest` +2(자투리 위치 결정성·하단 영역·종이 안 / 한 화면 16칸 seed 모두 다르고 위치 14곳 이상·윤곽 다름), `VisitCalendarPaperPageStructureTest` +1(두 picker 칸 40dp·자투리→clickable 순서·현재 원 유지·카드/배경/테두리/그림자 modifier 금지·같은 종이 bitmap·새 자산 금지·호출부 `paper = calendarPaper`). 자동검증: gallery 187/187(16 suite), assembleDebug 성공, diff --check 통과.
- **실기기 감각 QA: 사용자 승인(2026-10-07, 첫 시도 값 그대로 "좋아, 이대로 승인")** — 자연스러움, 메인 달력과 같은 세계관, 카드 UI 아님, 복붙 느낌, 장식 없이 충분한지 기준.
- **최종 자동검증:** 전체 `testDebugUnitTest` 930/930(XML 95, 실패·오류·skip 0), `@Test` 930개. TEST-COVERAGE-MAP 갱신 완료(927→930, 구조 164→165).
- **Git:** 사용자 승인으로 `VisitCalendarDrawer.kt`, `VisitCalendarTest.kt`, `VisitCalendarPaperPageStructureTest.kt`, `docs/ai/TEST-COVERAGE-MAP.md`, 이 HANDOFF를 commit·push. CI 결과는 완료보고에서 확인(성공 기록만을 위한 docs-only commit은 만들지 않음). 제외 유지: `postcard_paper_fiber_tile.png`, `.codex-config.candidate.toml`, `.kotlin/`.
- 화살표 `dfac9c6` CI run `37574403863` 성공.
- 다음 후보(실행 승인 아님): 종이 질감 타일 PNG 사용 여부 결정, 95일차 HANDOFF CI 성공 기록 보정.

---

# HANDOFF — 96일차 추가: 방문 달력 월 이동 화살표 신문 오림 (구현·자동검증·실기기 QA 완료)

확인일: 2026-10-07. 수동 표준 모드(96일차 추가 작업지시서), 담당 Claude Code. 시작 HEAD `33a2ce9`(origin과 같음), tracked clean. **다음 후보는 실행 승인이 아니다.**

- **조사 사실:** ◀ ▶는 달력 장 위에 겹쳐 고정된 `IconButton`(기본 48dp 터치) 안의 Material `KeyboardArrowLeft/Right`(꺾쇠, 20dp, InkSecondary). disabled 상태 없음, 접근성 설명 "이전 달"/"다음 달", 넘김은 `displayedMonth` 변경으로만 시작.
- **변경(미커밋):** `VisitCalendarDrawer.kt` — Icon만 20dp `Box`(+`semantics { contentDescription }`)로 바꾸고 코드로 그린 신문 오림 삼각형(`visitCalendarNewsprintArrow`, 순수 함수, 고정 seed 96_500/96_501, ◀▶ 윤곽은 서로 거울상)을 그림. 폭 9·높이 11dp 삼각형, 변마다 1~2번 꺾인 가위 윤곽(±0.25dp), 잉크 InkPrimary α0.82 + 0.5dp 옅은 번짐(α0.18) + 45° 망점(간격 1.15dp, 반지름 0.1~0.38dp, 종이색 #E9E1D3, 가장자리 0.5dp 안쪽만). IconButton·onClick·위치·터치 영역 그대로, 배경·테두리·그림자 없음. 새 이미지 자산 없음. 쓰지 않게 된 auto-mirrored 화살표 import 삭제.
- **테스트:** `VisitCalendarTest` +3(결정성·seed별 다른 윤곽 / 300 seed×양방향: 윤곽 6~9점·상자 안·끝점 세로 가운데·폭 8~10·높이 10~12·망점 10개 이상·종이 비침 3~30% / 좌우 거울상), `VisitCalendarPaperPageStructureTest` +1(버튼·onClick·접근성 설명·크기 유지, `Icons.` 복귀 금지, 배경·테두리·그림자 금지). 자동검증: gallery 184/184(16 suite), assembleDebug 성공, diff --check 통과. 핵심 해결 시도 외: 함수 이름 충돌 컴파일 오류 1회(Modifier를 `visitCalendarNewsprintArrowMark`로 개명).
- **실기기 감각 QA: 사용자 승인(2026-10-07, 첫 시도 값 그대로 "좋아, 이대로 승인")** — 이전/다음 인식, 신문 세계관, 튀는 정도, 누르기 편의 기준.
- **최종 자동검증:** 전체 `testDebugUnitTest` 927/927(XML 95, 실패·오류·skip 0), `@Test` 927개. TEST-COVERAGE-MAP 갱신 완료(923→927, 구조 163→164).
- **Git:** 사용자 승인(다음 실험 전에 먼저 마감)으로 `dfac9c6` commit·push, CI run `37574403863` 성공. 대상: `VisitCalendarDrawer.kt`, `VisitCalendarTest.kt`, `VisitCalendarPaperPageStructureTest.kt`, `docs/ai/TEST-COVERAGE-MAP.md`, 이 HANDOFF. 제외 유지: `postcard_paper_fiber_tile.png`, `.codex-config.candidate.toml`, `.kotlin/`. 직전 `33a2ce9`(리본) CI run `37572520232` 성공.

---

# HANDOFF — 96일차 추가: 방문 달력 하단 신문 오림 리본 (구현·자동검증·실기기 QA 완료)

확인일: 2026-10-07. 수동 표준 모드(96일차 추가 작업지시서 + 사용자 방향 3번 선택), 담당 Claude Code. 시작 HEAD `63fddb3`(origin과 같음), tracked clean. **다음 후보는 실행 승인이 아니다.**

- **사실:** 기존 하단 장식 `VisitCalendarBottomOrnament`는 달력 장 **밖**(종이 아래, "다녀간 날들" 줄 위)의 21dp 줄 양끝 `୨୧` 2개(9sp, InkSecondary α0.39)였고, 장과 함께 넘어가지 않으며 MONTH/YEAR 고르기 화면에서도 보인다. 사용자가 이 구조 유지 + 양끝 기호만 교체(3번)를 선택.
- **변경(미커밋):** `VisitCalendarDrawer.kt` — 양끝 `୨୧` Text를 사용자 제공 자산 `drawable-nodpi/visit_calendar_newspaper_ribbon.png`(1448×1086 RGBA, 원본 무가공, untracked)의 `Image` 2개로 교체. 폭 24dp·원본 비율(높이 18dp, 21dp 줄 안). 자산 둘레 투명 여백 때문에 실제 리본은 약 16×8dp이고 양끝에서 약 4dp 안쪽에 보임. bitmap 1회 decode 후 공유, 알파 원본, 그림자·회전 없음, `clearAndSetSemantics { }` 유지. 쓰이지 않게 된 `VisitCalendarBottomOrnamentColor` 삭제. 장 높이·장 내부·넘김·가운데 장식 변경 없음.
- **자동검증:** `testDebugUnitTest --tests com.postcardmemory.ui.gallery.*` 180/180(16 suite), assembleDebug 성공, diff --check 통과. 테스트 변경 없음 → TEST-COVERAGE-MAP 변경 없음. instrumentation 불필요.
- **실기기 감각 QA: 사용자 승인(2026-10-07, 첫 시도 값 그대로 "좋아, 이대로 승인")** — 크기, 축소 후 형태, 검은 덩어리 여부, 튀는 정도, 손 자산과 같은 신문 하프톤 세계관, MONTH/YEAR 화면 확인 항목 기준.
- **Git:** 사용자 승인으로 `VisitCalendarDrawer.kt`, `visit_calendar_newspaper_ribbon.png`, 이 HANDOFF를 commit·push. CI 결과는 완료보고에서 확인(성공 기록만을 위한 docs-only commit은 만들지 않음). 제외 유지: `postcard_paper_fiber_tile.png`, `.codex-config.candidate.toml`, `.kotlin/`.
- 위험: 1448×1086 ARGB 원본 decode(약 6MiB, 기존 손 자산과 같은 방식).

---

# HANDOFF — 96일차 후속: 방문 달력 오늘 날짜 펜 동그라미 (구현·QA 완료)

확인일: 2026-10-07. 수동 표준 모드, 담당 Claude Code. 시작 HEAD `8d4f084`(origin과 같음). **아래 다음 후보는 실행 승인이 아니다.**

- **변경:** `VisitCalendarDrawer.kt` — 오늘 날짜 숫자 둘레에 기존 `SealInkRed`로 얇은 펜(0.6~0.7dp)을 떼지 않고 2.4~3.2바퀴 휘갈긴 동그라미(`visitTodayPenCircle`, 순수 함수, seed=`visitTodayCircleSeed(date)`). 숫자 Text의 drawBehind라 글자를 덮지 않고, 방문 여부와 무관. 접근성 설명에 ", 오늘" 추가. 새 색·자산·데이터 변경 없음. 실기기 QA 세 번(세로 타원→거의 원, 살짝 아래로, 휘갈긴 한 줄)으로 다듬음.
- **실기기 감각 QA:** 사용자 승인(2026-10-07, "동그라미 크기 딱 마음에 들어").
- **자동검증:** 전체 `testDebugUnitTest` 923/923(XML 95, 실패·오류·skip 0), `@Test` 923개/파일 94개(+helper 1), assembleDebug 성공, diff --check 통과. instrumentation 미실행(불필요). TEST-COVERAGE-MAP 갱신 완료(919→923, 구조 162→163).
- **Git:** 사용자 승인으로 위 코드 1개·테스트 2개·TEST-COVERAGE-MAP·이 HANDOFF를 commit·push. `63fddb3`으로 push, CI run `37570495418` 성공. 직전 `8d4f084`의 CI run `37566877002` 성공 확인. 제외 유지: `postcard_paper_fiber_tile.png`(사용자 결정 대기), `.codex-config.candidate.toml`, `.kotlin/`.
- 다음 후보(실행 승인 아님): 펜 자국·동그라미 위 날짜 글자 가독성 장기 관찰, 95일차 HANDOFF의 CI 성공 기록 보정.

---

# HANDOFF — 96일차: 방문 달력 질감 보강 (구현·QA 완료, `8d4f084`로 commit·push·CI 성공)

- **3단계·전체 실기기 QA: 사용자 승인(2026-10-07, 옅게 조정 후 "귀여워 너무 마음에 들어").** 첫 QA에서 "팔레트에 묻은 물감 느낌"이라 바탕 α0.75→0.5, 획 α0.42→0.4·0.3→0.28로 옅게 조정. 날짜 글자색 규칙은 바꾸지 않음.
- **최종 자동검증:** 전체 `testDebugUnitTest` 919/919(XML 95, 실패·오류·skip 0), `@Test` 919개/테스트 파일 94개(+helper 1), assembleDebug 성공, diff --check 통과. TEST-COVERAGE-MAP 갱신 완료(907→919, 구조 159→162, 96일차 항목 추가).
- **Git 마감 대상:** `VisitCalendarDrawer.kt`, `VisitCalendarTest.kt`, `VisitCalendarPaperPageStructureTest.kt`, `docs/ai/TEST-COVERAGE-MAP.md`, 이 HANDOFF. 제외: `postcard_paper_fiber_tile.png`(사용자 결정 대기), `.codex-config.candidate.toml`, `.kotlin/`. → 이후 `8d4f084`로 commit·push, CI run `37566877002` 성공.
- 다음 후보(실행 승인 아님): 펜 자국 위 날짜 글자 가독성은 장기 사용 중 관찰, 95일차 HANDOFF의 CI 성공 기록 보정(10-06 run 성공 확인됨).

- **2단계 실기기 QA: 사용자 승인(2026-10-07, "이 테이프 때문에 더 질감이 잘 살았어").**
- **3단계 구현(미커밋):** `VisitCalendarMonthGrid` 방문일 표시를 `.background(색, RoundedCornerShape(2.dp))` → `Modifier.visitDayGelPenMark(visitDayFillColor(date, today), visitDayPenSeed(date))`. 색 상수·오늘 진한 색·글자 자동 대비·카오모지·셀 크기 미변경. 자국 = 손떨림 외곽(±0.35dp)의 잉크 바탕 α0.5 + 약한 사선(-20°±3) 획 1.15dp·간격 1.3dp·α0.4 + 각도 바꾼 두 번째 듬성 패스(-12°±3, α0.28). 첫 QA("귀여운데 팔레트에 묻은 물감 같음")로 바탕 α0.75·획 0.42·0.3에서 옅게 조정, 가끔 한 줄을 두 번에 나눠 이음매가 겹침. seed=날짜라 같은 날은 항상 같은 자국. 순수 생성 함수 `visitDayGelPenMark`(기억밀도 코드와 공유 안 함 — 수치만 같은 문구류 느낌으로 맞춤).
- 테스트 추가: `VisitCalendarTest` +3(같은 날 같은 자국·다른 날 다른 자국 / 400일 동안 바탕이 칸 안 손떨림 띠·획 15개 이상·칸 밖 1dp 이내·굵기 0.9~1.4·α0.2~0.55·각도 -30~-5° / 측정 전 null), `VisitCalendarPaperPageStructureTest` +1(채움 색 그대로 중성펜 자국, `.background(` 복귀 금지). 자동검증: gallery 176/176(16 suite), assembleDebug 성공, diff --check 통과. **3단계·전체 실기기 QA 사용자 확인 대기.** 위험: 글자색은 단색 기준 자동 대비(크림 글자)라 칠한 농도가 옅어 보이면 날짜 가독성 확인 필요.
- **1단계 실기기 QA: 사용자 승인("좋아 적당해", 2026-10-07).**
- **2단계 구현(미커밋):** 장 윗변 가운데에 코드로 그린 마스킹테이프 한 조각(`visitCalendarTapePiece`, 순수 함수, seed=`visitCalendarTapeSeed(month)`). 아이보리 #F6EEDC α0.62, 높이 11dp, 길이 40~48dp, 중심 x ±3dp, 각도 ±1~2°, 긴 변은 곧고 양 끝만 서로 다른 톱니(최대 안쪽 2.5dp), 길이 방향 섬유 5~8가닥(#B8A27E α0.05~0.11, 0.35dp). 중심 y=+1.5dp라 위쪽은 장 위 6dp 틈에, 아래는 제목 위 여백에 걸침. 종이 위에 그려 장과 함께 넘어감. 갤러리 민트 테이프 자산은 쓰지 않음.
- 테스트 추가: `VisitCalendarTest` +2(같은 달 같은 조각·이웃 달 다른 조각 / 2020~2030 전 월 각도 1~2°·길이·테이프 안 섬유·좌우 끝 비대칭), `VisitCalendarPaperPageStructureTest` +1(이 달의 테이프를 종이 다음에 그림, 자산 미사용). 자동검증: gallery 172/172(16 suite), assembleDebug 성공, diff --check 통과. **2단계 실기기 QA 사용자 확인 대기.**

## 1단계 기록

확인일: 2026-10-07. 수동 표준 모드(96일차 작업지시서, 담당 Claude Code). 시작 HEAD `71ef5e3`, origin 0/0, tracked clean. **이 문서의 다음 후보는 실행 승인이 아니야.**

- 사용자 확정 방향: 새 종이를 얹지 않고 현재 달력 장(`VisitCalendarMonthPage`) 자체를 손으로 자른 종이처럼(가장자리 약 0.5dp, 달마다 다르고 같은 달은 고정, 그림자 거의 없음). 2단계 테이프는 아이보리~연베이지 반투명·각도 ±1~2°(민트 아님). 3단계 민트 중성펜 출첵. 단계마다 실기기 확인 후 다음 단계.
- **1단계 구현(미커밋):** `VisitCalendarDrawer.kt` — `visitCalendarPaperEdgeOutline`(순수 함수, dp 다각형, 장 안쪽 0~0.5dp 띠, seed=`visitCalendarPaperEdgeSeed(month)`) 모양으로 종이 bitmap을 `ImageShader`+`ShaderBrush`로 채운 path로 그림(clipPath는 경계 계단 현상 우려로 미사용). 기존 가운데 자르기 배율 계산은 shader matrix로 그대로 옮김. 밑에 접촉 그림자 2겹(0.3/0.8dp α0.06, 0.5/1.4dp α0.03, 색 #3B3226). 장 크기·배치·넘김 애니메이션·날짜 grid·방문 표시·색·월/연도 선택 화면 미변경. 테이프·중성펜 미착수.
- 테스트: `VisitCalendarTest` +4(같은 달 같은 모양, 이웃 달 다른 모양, 2020~2030 전 월 장 밖 이탈 없음·0.5dp 띠 안·반듯한 사각형 아님, 측정 전 빈 윤곽). `VisitCalendarPaperPageStructureTest`: 장 안 종이 그리기 확인 문자열을 `drawImage(` → `ImageShader(paper)`로 바꾸고(의미 동일: 종이가 장 안에서 그려짐), +1(이 장의 month seed로 오린 path로 그림, clipPath 없음). 윤곽선 금지(`Stroke(`/`.border(`)·늘리기 금지 검사는 그대로 통과.

| 구분 | 상태 |
|---|---|
| 구현 | 1·2·3단계 완료 (3단계 옅게 조정 포함) |
| 로컬 자동검증 | 실행: `testDebugUnitTest --tests com.postcardmemory.ui.gallery.*` 176/176(16 suite) → 최종 전체 919/919(XML 95), assembleDebug 성공, diff --check 통과 |
| 실사용 기기 instrumentation | 미실행(불필요·금지) |
| 실기기 감각 QA | 1·2·3단계·전체 사용자 승인 |
| TEST-COVERAGE-MAP | 갱신 완료(907→919, 구조 159→162) |
| commit / push / CI | 미승인·미실행 (사용자 승인 대기) |

- 미커밋 유지: `postcard_paper_fiber_tile.png`(사용자 결정 대기), 보호 untracked 2개.

---

# HANDOFF — 95일차: 메인 상단 시계·손·커피잔 배치 후속 수정

## 마감 승인

2026-10-06 사용자가 현재 배치의 실기기 확인 완료를 알리고 이 상태의 commit·push를 명시 요청함. 실기기 감각 QA는 사용자 확인 완료. 로컬 빌드는 기존 Gradle 플러그인 해석 오류로 실행 불가 상태를 유지. 이번 코드 2개·이미지 3개와 이 HANDOFF만 Git 마감 대상이며, 종이 질감 이미지·설정 후보·.claude/·.kotlin/는 제외. GitHub Actions는 push 후 JVM 테스트·debug APK 빌드·instrumentation APK 컴파일 결과를 확인할 예정이며 실제 instrumentation 실행은 아님.

## 최신 후속 변경 — 왼손의 화면 밖 진입

2026-10-06 사용자 직접 요청으로 왼손을 100×75dp → 112×84dp(12% 확대), 장면 기준 x=-8dp·y=-5dp로 이동. 손을 시계 묶음 밖의 장면 레이어로 옮기되 기존 장면 `clipToBounds` 안에서만 그림. 호출부의 왼쪽 16dp 여백을 제거하고 시계 묶음 내부에 같은 16dp 여백을 옮겨 시계·숫자창의 화면 위치를 유지. 오른손·컵·김 설정 유지. 손목 왼쪽 8dp와 상단 5dp는 화면/장면 경계에서 잘림. 검지 끝은 화면 약 (99.5,38.3)dp, 스누즈 버튼 영역 약 x90~124dp·y39~48dp에 맞춤. 숫자창 시작 x84.5dp·y58.6dp 및 메뉴가 있는 별도 상단 줄을 유지. 실제 접촉감·손가락과 숫자창 간격은 실기기 확인 대기.

검증: diff 공백 검사 통과. assembleDebug 오프라인 실행은 이전과 같은 foojay 0.10.0 플러그인 해석 실패로 컴파일 전 실행 불가. 기존 테스트의 입력·의미와 시계 로직 변경 없음; 테스트 재실행 없음. 실기기 감각 QA·instrumentation·CI·설치·commit·push 미실행. 아래 기록의 왼손 크기·배치는 이전 단계 기록이야.

## 최신 후속 변경 — 오른쪽 진입 장면과 옅은 김

2026-10-06 사용자 직접 요청으로 오른손+컵을 12% 확대(105.28×140.373dp). viewport 높이는 108dp로 유지해 손목 하단 약 32dp를 자름. Row 대신 높이 122dp의 clipped Box 안에서 시계는 BottomStart, 컵은 BottomEnd 고정. `GalleryScreen.kt`의 해당 호출부 오른쪽 16dp 여백만 제거해 컵·손목이 화면 오른쪽 끝에 닿음. 왼쪽·상하 여백 유지. 자산·시계 숫자·날짜·갱신 로직 미변경.

사용자가 재구현을 허용한 김만 `GalleryCoffeeSteam`으로 추가: 2줄, 두께 0.65dp, 최대 alpha 0.13, 4.8초 주기, 상승 8dp, 좌우 흔들림 최대 0.7dp, 선 길이 11dp. 두 줄의 위상을 반 주기 분리하고 시작·끝 opacity 0으로 반복 경계가 튀지 않게 함. 컵 이미지 상단 투명 영역 안에 그림. 애니메이션 상태는 Canvas draw에서 읽으며 손·컵 자체는 정적.

검증: `git diff --check` 통과. `assembleDebug` 및 `GalleryRetroClockTest`·`GalleryPaperBackgroundStructureTest` 실행 시도는 기존 foojay 0.10.0 플러그인 해석 실패로 컴파일·테스트 본문 진입 전 실행 불가. 실기기 감각 QA 미실행(오른쪽 진입 인상·손목 경계·김 강도·좁은 화면 겹침 확인 대기). instrumentation 미실행(불필요), CI 미실행, 설치·commit·push 미실행. 테스트 수·보호 범위 변경 없음. 아래 배치 수치는 이전 단계 기록이야.

확인일: 2026-10-06, 담당 Codex. 사용자 직접 구현 요청으로 기존 미커밋 작업을 이어받음. 브랜치 `feature/photo-sticker`, HEAD와 로컬 origin ref 모두 `cf009c41d90fb57c5f3a7e69e95712f78081fc42`(원격 서버 조회 미실행). 아래 이전 구현 보고의 자산 크기·배치·검증 결과는 현재 후속 수정의 검증 결과가 아님.

- 실제 교체 자산: 몸체 1695×928, 왼손 1448×1086, 오른손+컵 1086×1448. 자산 자체는 이번 작업에서 수정하지 않음.
- `GalleryRetroClock.kt` 배치만 후속 수정: 왼손 100×75dp, 몸체 앞 여백 54dp·위 여백 30dp. 검지 끝 약 (96,39)dp를 스누즈 버튼 영역에 맞춤. 오른손+컵 94×125.333dp를 94×108dp 영역에 위 정렬하고 하단 약 17dp를 clip. 선반선 앞 6dp 간격 제거로 손목이 선에서 잘리도록 배치. Row 간격 8dp, 장면 높이 122dp·가로 합계 324dp(외부 좌우 여백 제외). 좁은 폭에서 잘릴 가능성은 실기기 확인 필요.
- Row와 컵 영역에 `clipToBounds()` 적용. 큰 컵 이미지는 viewport 안에서만 그려 목록 위로 overflow하지 않음. 숫자·날짜 계산·7세그 렌더러·1초 갱신 루프는 이번 후속 수정에서 변경하지 않음. 기존 커피잔 코드·김 애니메이션 제거 상태 유지.
- 로컬 자동검증: `git diff --check` 실행·통과. `assembleDebug`와 `GalleryRetroClockTest` 실행 시도는 기존 settings 플러그인 `org.gradle.toolchains.foojay-resolver-convention:0.10.0` 해석 실패로 실행 불가(오프라인·일반 실행 동일). 컴파일·테스트 본문에 도달하지 못함. 기존 XML 결과는 이번 성공 근거로 사용하지 않음. Gradle·dependency 수정 없음.
- 실사용 기기 instrumentation 미실행(이번 배치 확인에 불필요), 실기기 감각 QA 미실행·사용자 확인 대기, GitHub Actions CI 미실행. APK 설치·기기 상태 변경 없음. 테스트 수·의미·보호 범위 변경 없어 TEST-COVERAGE-MAP 수정 없음.
- 기존 사용자 변경과 보호 untracked 유지. commit·push 미실행. 남은 확인: 빌드 환경에서 컴파일 확인, 실제 화면에서 손끝 접점·손목 절단선·숫자 가독성·좁은 화면 가로 배치 확인.

---

# HANDOFF — 95일차: 메인 상단 시계·커피잔을 잡지 오림 정적 장면으로 교체

확인일: 2026-10-06. 수동 표준 모드(95일차 작업지시서, 담당 Claude Code). 시작 HEAD `cf009c4`, origin 0/0, tracked clean. **이 문서의 다음 후보는 실행 승인이 아니야.**

## 현재 확인된 상태 (상단 시계)

- 대상: `ui/gallery/GalleryRetroClock.kt`의 `GalleryRetroClock`·`GalleryRetroClockFace`(호출부 `GalleryScreen.kt` topBar, 미변경).
- 자산(사용자 제작, `drawable-nodpi`, untracked → commit 대상): `home_clock_collage_body.png` 1695×928, `home_clock_left_snooze_hand.png` 1683×935, `home_right_hand_coffee_cup.png` 1165×1350. 모두 RGBA 실제 투명 배경, 비율이 사전 규격(168×92 / 72×40 / 76×88dp)과 일치.
- 변경: 크림 `PaperTray` 바디·LCD 패널 바탕/여백 제거 → 몸체 이미지 숫자창(원본 x145~1567, y290~730px = 14.5/28.6dp, 141×44dp) 가운데에 기존 7세그 숫자·AM/PM·구분선·날짜를 그대로 배치(`wrapContentSize(unbounded)`). 날짜 Text에 `lineHeight = 10.sp`만 추가(기본 24sp 줄칸이 숫자창을 넘침; 글자 크기·색·간격 유지). 왼손은 시계 묶음 Box 안 왼쪽 위(몸체를 26dp 오른쪽·10dp 아래로 둠) — 손끝이 스누즈 버튼 위, 손 아래 끝은 숫자창 테두리보다 위. 오른손+컵은 Row 옆, bottom 8dp 들어 시계 다리와 같은 높이.
- 삭제: 선 아이콘 커피잔(`RetroClockCoffeeCupIcon`), 김 애니메이션(`RetroClockCoffeeSteam`, infinite transition), 관련 상수·import, `RetroClockPanelColor`. 시간 갱신·접근성 설명·선반선·`clearAndSetSemantics` 유지. 클릭·애니메이션 없음.
- 모든 이미지는 Row 측정 범위 안(offset/graphicsLayer/zIndex 없음) → 아래 목록은 덮지 않고 헤더가 커져 밀려 내려감. 시계 묶음 높이 약 79.5dp → 102dp(약 +22.5dp, 사용자 사전 허용). 가로 합계 약 314dp(16+194+12+76+16).
- 위험: 이미지 3장 원본 해상도 decode(각 약 4~6MiB ARGB, 기존 손 자산과 같은 방식). 숫자창 상하 여백이 거의 0(내용 43.5dp / 창 43.6dp)이라 빡빡해 보일 수 있음 — 실기기 판단. 시스템 글꼴 크게 설정 시 날짜 줄이 창 테두리로 넘칠 수 있음(미확인).

| 구분 | 상태 |
|---|---|
| 구현 | 완료 |
| 로컬 자동검증 | 실행: assembleDebug 성공, testDebugUnitTest `com.postcardmemory.ui.gallery.*` 164/164(16 suite, 실패·skip 0, `GalleryRetroClockTest` 13·`GalleryPaperBackgroundStructureTest` 5 포함), diff --check 통과. 전체 suite는 미실행(변경이 이 파일 private UI에 한정) |
| 실사용 기기 instrumentation | 미실행(불필요·금지) |
| 실기기 감각 QA | **사용자 확인 대기** |
| TEST-COVERAGE-MAP | 변경 없음(테스트 변화 없음) |
| commit / push / CI | 미승인·미실행(QA 후 사용자 승인 필요) |

- 미커밋 유지: `postcard_paper_fiber_tile.png`(사용자 결정 대기), 보호 untracked 2개.

## 다음 후보 (실행 승인 아님)

- QA 결과에 따른 손·컵 위치/크기 미세조정, 헤더 높이 축소 여부, 이미지 해상도 축소(메모리).

---

# HANDOFF — 95일차: 갤러리 월 라벨 뒤 마스킹 테이프 띠

확인일: 2026-10-05. 수동 표준 모드(95일차 추가 작업지시서, 담당 Claude Code). 시작 HEAD `7547e2c`, origin 0/0. **이 문서의 다음 후보는 실행 승인이 아니야.**

## 현재 확인된 상태 (월 라벨)

- 대상: `GalleryScreen.kt`의 `GalleryMonthHeader()`(월별 3열 보기 `GalleryMonthlyGridPage` 안 full-span item). 날짜 그룹핑 `monthSectionsFor`, 정렬, `yyyy년 M월` 형식, 스크롤·클릭, 검색 날짜 문자열 미변경.
- 변경: 헤더의 화면 폭 `PaperField` 단색 배경 제거(뒤의 `GalleryPaperBackground`가 보임). "2026년 8월" Text만 Box로 감싸 `drawBehind`로 `gallery_date_paper_strip.png`를 깔고, 투명 여백을 뺀 영역(srcOffset 89,172 / srcSize 2011×379)만 상자 크기에 맞춰 그림. 안쪽 여백 좌우 18dp·위아래 5dp, 최소 폭 136dp, 글자 가운데. Row 여백 end 16dp·위아래 6dp(이전 가로 16·세로 10) — 띠 왼쪽 끝이 그리드 첫 칸과 맞음. "N장"(12sp, InkSecondary)과 하단 1dp `PaperDivider` 구분선 유지. 텍스트 내용·14sp·SemiBold·InkPrimary 유지.
- 자산: 사용자 제작 `drawable-nodpi/gallery_date_paper_strip.png`(2172×724 RGBA, 띠 밖 투명, 띠 안 alpha≈253). 같은 이름으로 3번 교체됨 — 크림 종이(배경과 같은 색이라 거의 안 보임) → 얼룩 갈색 종이 → **현재 민트 마스킹 테이프**(사용자 최종 선택). 잘라내기 상수는 자산을 바꿀 때마다 다시 재야 함(KDoc에 명시).
- 그림은 페이지에서 `ImageBitmap.imageResource`로 한 번만 decode(item별 decode 없음). 2172×724 ARGB라 갤러리 체류 중 약 6MiB — 자산 축소는 후속 후보(사용자 결정).
- 목업: `docs/ai/mockups/gallery-date-paper-strip-mockup.html`(1dp=1px, 실제 갤러리 타일·띠 자산 상대 경로, 새 모양/이전 모양/구분선 토글). 웹 근사라 실기기 인상과 다를 수 있음.

| 구분 | 상태 |
|---|---|
| 구현 | 완료 |
| 로컬 자동검증 | 실행: testDebugUnitTest 907/907(95 suite, 실패·skip 0), assembleDebug 성공, diff --check 통과. `GalleryMonthlyGridStructureTest`(헤더 재사용)·`GalleryPaperBackgroundStructureTest`(페이지가 종이 가리지 않음) 통과 |
| 실사용 기기 instrumentation | 미실행(불필요·금지) |
| 실기기 감각 QA | 실행: 사용자 Android Studio 설치(lastUpdateTime 17:10:12, firstInstallTime 14:19:35 유지, DB·엽서 파일 6개 확인) 후 승인. 구분선 유지(사용자가 제거 요청 안 함) |
| TEST-COVERAGE-MAP | 변경 없음(테스트 변화 없음) |
| commit / push / CI | 사용자 승인으로 진행 — 결과는 Git·CI와 완료보고로 확인 |

- **94일차 실기기 데이터 사고 — 복구 종료(2026-10-05 사용자 결정):** 사용자가 백업 복구를 더 진행하지 않기로 했어. 현재 기기 데이터(7·8월 클라우드 복원본 + 이후 사용분)를 기준 상태로 보존·관리해. 복구 시도·백업 확인 요청은 하지 않아. 실사용 기기 보호 규칙(uninstall·`pm clear`·데이터 초기화 금지, `install -r`은 승인 후, 설치 후 firstInstallTime 확인)은 그대로 적용해. 사고 경위 원문은 아래 94일차 절에 보존.
- 미커밋 유지: `postcard_paper_fiber_tile.png`(사용자 결정 대기), 보호 untracked 2개.

## 다음 후보 (실행 승인 아님)

- 구분선 제거 여부 재검토, 띠 자산 해상도 축소(메모리), 미사용 `ic_launcher_foreground.png`·`postcard_paper_fiber_tile.png` 정리.

---

# HANDOFF — 94일차 추가: 앱 아이콘 손그림(손바닥 + 봉투)으로 교체

확인일: 2026-10-05. 수동 표준 모드(94일차 추가 작업지시서, 담당 Claude Code). 시작 HEAD `ad75b68`, origin 0/0. **이 문서의 다음 후보는 실행 승인이 아니야.**

## 현재 확인된 상태 (아이콘)

- 원본: 사용자 제작 `app/src/main/res/drawable-nodpi/postcard_app_icon_hand_envelope.png`(1254×1254 PNG, RGB 불투명, 아이보리 종이 배경 전면, 약 2.0MB). 크롭·리사이즈·보정 없이 그대로 사용.
- 구조: minSdk 26이라 adaptive icon(`mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`, 내용 동일)만 사용, legacy mipmap PNG·monochrome 없음. 기존 구조·리소스 이름 유지.
- 변경: 두 adaptive XML의 foreground를 `@drawable/postcard_app_icon_hand_envelope`로 연결, `drawable/ic_launcher_background.xml` 배경 `#FFFFFF` → 그림 종이색 `#F9EEDF`(foreground가 전면을 덮어 평소엔 안 보이고, 런처 애니메이션 가장자리 흰 틈 방지용).
- 안전 영역: 그림 bbox x 262–982, y 428–890(1254 기준). 가장 먼 점은 손목 왼쪽 선 끝 33.7dp/108 — 66dp 보장 영역(33dp)보다 0.7dp 밖, 72dp 표시 원(36dp) 안. 손가락·봉투는 전부 안쪽.
- 기존 `drawable/ic_launcher_foreground.png`는 미참조가 됐지만 삭제하지 않음(정리 여부 후속 후보).

| 구분 | 상태 |
|---|---|
| 구현 | 완료 |
| 로컬 자동검증 | 실행: assembleDebug 성공(processDebugResources 포함, APK 안 icon/roundIcon 참조와 새 PNG 확인), testDebugUnitTest 907/907, diff --check 통과. lint 별도 미실행 |
| 실사용 기기 instrumentation | 미실행(불필요·금지) |
| 실기기 감각 QA | 실행: 사용자 Android Studio 설치(lastUpdateTime 15:21:28, firstInstallTime 14:19:35 유지 = 데이터 보존, DB·엽서 파일 6개 확인) 후 "내가 원하던 느낌 그대로" 승인 |
| TEST-COVERAGE-MAP | 변경 없음(테스트 변화 없음) |
| commit / push / CI | 사용자 요청으로 진행 — 결과는 Git·CI와 완료보고로 확인 |

- 아래 "94일차 후반부" 절의 **실기기 데이터 사고(9월 이후 데이터 소실, 사용자 백업 확인 대기)** 위험은 그대로 유효해.
- 미커밋 유지: `postcard_paper_fiber_tile.png`(사용자 결정 대기), 보호 untracked 2개.

---

# HANDOFF — 94일차 후반부: 엽서 꾸미기 화면 앱 배경 종이 (정전 복구 후 방향 정정) + 실기기 데이터 사고 기록

확인일: 2026-10-05. 수동 표준 모드(94일차 정전 복구 작업지시서, 담당 Claude Code). **이 문서의 다음 후보는 실행 승인이 아니야.**

## 현재 확인된 상태

- 브랜치 `feature/photo-sticker`, 시작 HEAD `2f7e667`(기억밀도), `git fetch` 후 origin 대비 `0/0`.
- **현재 코드 변경은 하나:** `ui/detail/DetailScreen.kt` 루트 Box 배경 `.background(ScreenBackgroundGray)` → `editorPaperBackground(gallery_paper_tile)`. 갤러리 `GalleryPaperBackground`와 같은 문법(같은 밑색 `PaperCanvas` → `ImageShader` Repeated, 360.dp, 가로·세로 같은 배율). 엽서 꾸미기 화면 **엽서 바깥 앱 배경**에만 보이고, 엽서 캔버스·저장·공유 이미지·뒷면·좌표·gesture·Room·OUTPUT_SIZE는 미변경. 하단 도구 dock은 불투명 단색 유지(갤러리 시계 header와 같은 역할).
- 엽서 캔버스에 넣었던 종이 결(`PostcardPaperTexture`, `drawBaseContent` 인자, exporter 반영)은 사용자 방향 정정 후 **전부 되돌렸어**(경과는 아래 이전 기록 절). 현재 코드에 흔적 0건.
- `drawable-nodpi/postcard_paper_fiber_tile.png`(사용자 제작 거친 종이)는 **미사용·untracked로 보존**하고 commit에 넣지 않았어. 쓸지·지울지는 사용자 결정.
- 보호 untracked `.codex-config.candidate.toml`, `.kotlin/` 수정·stage 없음.

## 독립 상태

| 구분 | 상태 | 근거 |
|---|---|---|
| 구현 | 완료(꾸미기 화면 앱 배경만) | 위 현재 상태 |
| 로컬 자동검증 | 실행: testDebugUnitTest 907/907(95 suite, 실패·skip 0), assembleDebug 성공, `git diff --check` 통과 | 2026-10-05 14:26 빌드 |
| 실사용 기기 instrumentation | 미실행 | 지시서 금지 |
| 실기기 감각 QA | 실행: 사용자 "종이 배경 일단 나는 만족" | Android Studio 14:30 overlay 설치본으로 사용자 확인. 항목별 관찰 상세는 미확인 |
| TEST-COVERAGE-MAP | 변경 없음 | 테스트 수·보호 범위 변화 없음. `GalleryPaperBackgroundStructureTest`는 GalleryScreen.kt 안 참조만 셈 |
| 사용자 데이터 | **사고 발생 — 아래 절** | 9월 이후 기기 엽서 데이터 소실, 7·8월 클라우드 백업으로 복원된 상태 |
| commit / push / CI | 사용자 승인(작업지시서 12절, 실기기 만족)으로 진행 — 결과는 Git·CI와 완료보고로 확인 | |

## 🚨 실기기 데이터 사고 (2026-10-05) — 현재 위험

- 경위·근거는 아래 이전 기록 절의 "실기기 데이터 사고" 항목 원문 참고. 요약: 14:16:40 기기 홈 런처에서 앱 제거(앱 데이터 삭제) → 14:19:35 Android Studio Run이 새 설치 → Google 자동 백업 복원으로 7·8월 시점 데이터가 들어옴. Claude의 adb 명령에는 제거가 없었고(`install -r` 2회 모두 Retain data), Gradle `connected*`·uninstall·`pm clear` 미실행.
- 9월 이후(사용자 말로 샘플 위주) 엽서 데이터의 복구 수단은 확인되지 않음. 갤러리 내보내기 이미지 0장. 사용자 측 후보: 구글 포토(완성 이미지), 삼성 클라우드·Smart Switch 백업 — **사용자 확인 대기.**
- 재개 조건: 복구 시도는 백업 존재 확인 → 계획 설명 → 별도 승인 후에만. 그 전엔 기기 쓰기·재설치·데이터 조작 금지.
- 교훈(운영): 설치가 꼬일 때는 사용자에게 "앱 삭제 금지"를 먼저 명시하고, 승인된 `adb install -r` 경로를 우선한다.

## 다음 후보 (실행 승인 아님)

- 사용자 백업 확인 결과에 따른 복구 계획 수립.
- 앱 내 "엽서 전체 백업 내보내기" 기능 검토(데이터 사고 재발 방지) — 별도 작업지시 필요.
- 종이 배경을 다른 편집 화면으로 넓힐지, 사용자 제작 거친 종이를 쓸지 — 제품 판단.

---

# 이전 기록 — 94일차 전반부·후반부 경과
# HANDOFF — 94일차 전반부: 기억밀도 실기기 만족 확인, Git 마감

확인일: 2026-10-05. 수동 표준 모드, 94일차 작업지시서에 따라 Codex가 93일차 미커밋 작업을 인수했어.

## 현재 확인된 상태

- 시작 브랜치 `feature/photo-sticker`, HEAD `efd5d133155b230a06d4b7cd60fa9fe60a2f64eb`. 원격 실조회 HEAD도 동일했어.
- 93일차 production 1개, 테스트 2개, 문서 2개, 목업 3개의 변경을 이어받았어. 기존 변경을 삭제하거나 재구현하지 않았어.
- 사용자 실기기 감각 QA: **2026-10-05 사용자가 “실기기 확인했어 아주 만족스러워!”라고 확인했어.** 현 디자인을 승인한 것으로 반영하고 수치 조정 없이 유지해.
- 중성펜 외곽선·사선 칠·미세한 손떨림, 비례형 1장당 6dp, 20장 최대 120dp, 초과는 작은 `+`, 얼굴·하트 없음, 월 숫자, 월별 고정 seed를 유지해.
- 낮은 값 1~2장·20장·21장 이상을 각각 관찰했는지와 전환 성능·획 안정성의 항목별 상세 소견은 사용자 메시지에 없어. 전체 만족 보고와 개별 항목의 증거를 구분해.
- 코드상 비례·상한·초과 조건과 획 결정성은 관련 자동 테스트가 보호해. 이 근거를 개별 실제 기기 관찰로 확대하지 않아.
- 94일차 production/test 수정 없음. 93일차 XML 95개를 재집계해 **907개, 실패·오류·skip 0**을 확인했어(10월 4일 실행 결과, 오늘 재실행 아님).
- `.codex-config.candidate.toml`, `.kotlin/`, `.claude/settings.local.json`은 수정·stage·commit하지 않아. 전역 Git ignore 접근 제한으로 `.claude/`도 untracked로 보였어.
- 93일차 HANDOFF에서 92일차 이력 표가 교체된 오류를 HEAD 원문으로 보존했어. 기억밀도 검증 결과는 이 현재 절과 93일차 내용으로 구분해.

## 독립 상태와 마감 조건

| 구분 | 상태 | 근거 |
|---|---|---|
| 기억밀도 구현 | 완료 | 93일차 변경 유지, 오늘 미세조정 없음 |
| 로컬 자동검증 | 실행(93일차): 907/907 | 기존 XML 재집계, 관련 클래스 14+7 |
| 로컬 build | 미실행(94일차) | production/test 추가 수정 없음, 최종 커밋 CI에서 확인 |
| 실기기 감각 QA | 실행: 사용자 전체 만족 확인 | 항목별 관찰 상세는 미확인 |
| 실사용 기기 instrumentation | 미실행 | 오늘 지시에서 금지 |
| 사용자 데이터 | Codex 설치·삭제·데이터 쓰기 없음 | 기기 확인 명령만 실행, 설치 없음 |
| commit / push / CI | 완료: `2f7e667`, push 성공, CI `37259538200` success | JVM 테스트·assembleDebug·assembleDebugAndroidTest 모두 success |
| 후반부 종이 질감 | (당시 기록) 엽서 캔버스 1차 구현 — 이후 방향 정정으로 되돌림, 현재 상태는 문서 맨 위 | 아래 "종이 질감 1차 구현" 절 |

## 후반부 조사와 멈춘 범위

- `DetailScreen.kt`의 정사각형 앞면 Box가 실제 엽서 영역이야. `postcardPreviewSize`와 root 위치를 측정하고 사진 pan/zoom 및 꾸미기 객체 좌표에 사용해. 종이 작업으로 이 측정·gesture·좌표는 바꾸지 않아.
- 앞면은 `PostcardPreviewContent` → `PostcardRenderSpec.drawBaseContent`로 사진·배경·패턴·글귀를 그려. 그 뒤 마스킹테이프 → 사진 스티커 → 도장 등 개별 객체 레이어가 같은 Box에 올라가. 도장은 `SealPreviewContent`를 사용해.
- `PostcardImageExporter.createPostcardBitmap`와 `PostcardTemplateRow`도 같은 `drawBaseContent`를 사용해. 배경은 `drawBackground`에서 `canvas.drawColor`로 불투명하게 칠해. 외부 Box 아래에 종이를 추가하면 가려지고, 최상단에 덮으면 사진까지 물들이므로 둘 다 적절하지 않아.
- 기존 asset 2개를 파일·크기·사용처·이미지로 확인했어. `gallery_paper_tile.png`: 1254×1254, 2,668,364 bytes, RGBA 약 6.0MiB. `visit_calendar_paper.png`: 1122×1402, 2,431,538 bytes, RGBA 약 6.0MiB. 갤러리는 ImageBitmap과 Repeated shader로 같은 배율의 타일을 사용하고, 달력은 월 애니메이션 밖에서 로드해 장들이 공유해.
- 갤러리 타일은 기존 seamless 근거가 있어 재사용 후보야. 현재 자산은 섬유와 누런 기운이 편집 목표보다 강하므로 원본 그대로 적용은 권장하지 않아. 달력 자산은 한 장용이고 seamless 근거가 없어서 반복 타일로 임의 사용하지 않아.
- 자산 파일 재사용은 새로운 bitmap 할당이 0이라는 뜻이 아니야. editor의 decode 수명·cache 소유와 기존 갤러리와의 공유 여부는 구현안 확정 후 검증해야 해. 현재 새 asset·bitmap·상태를 추가하지 않았어.
- **제품 판단 대기:** 화면 전용 종이인지 완성 이미지 포함인지 사용자에게 선택을 요청했어. 화면 전용이면 export는 기존 배경을 유지해. 공통 렌더러에 기본 종이를 적용하면 기존 엽서의 표시·재내보내기 인상도 달라져. 작업지시서 18·24절에 따라 이 의미를 임의로 결정하지 않고 production 수정을 멈췄어.
- 권장 출발점은 저장·export 계약을 유지하는 화면 전용 최소 정적 확인이야. 적용 위치는 사진·글귀 아래의 배경 단계, 범위는 실제 엽서 캔버스만이고 툴바·저장 버튼·navigation은 제외해. 아직 구현이나 실기기 QA는 하지 않았어.
- UI 역할은 Advanced / Custom Editor의 캔버스 물성 보강과 Canvas Object Selection의 기존 조작 유지야. 진입·선택·객체 행동·Global Save는 현행 유지, 신규 toolbar/container/state/schema 없음. 저장 포함 여부 확정 후 구현 전 문법 보고를 마쳐야 해.
- TEST-COVERAGE-MAP은 후반부 테스트 수·보호 범위 변화가 없어 추가 수정하지 않았어. CI에 나온 action/runner deprecation 안내는 범위 밖이고 workflow를 변경하지 않았어.

## 종이 질감 1차 구현 (94일차 후반, Claude Code, 미커밋)

- **사용자 결정(94일차 구현 지시):** 화면 전용이 아니라 저장·공유에도 포함(A안), 기존 엽서 전체 적용 허용, 엽서별 ON/OFF 없음, 새 asset 없이 `gallery_paper_tile.png` 재사용, 앞면만. 위 39행의 "화면 전용 권장"은 Codex 조사 시점 의견이고 이 결정으로 대체됐어.
- 새 파일 `utils/PostcardPaperTexture.kt`: 타일을 한 번 decode해 평균 휘도보다 어두운 곳/밝은 곳을 ALPHA_8 마스크 2장으로 만들고 원본 bitmap은 즉시 recycle. 검정(최대 alpha 18/255)·흰색(최대 8/255)을 SRC_OVER로 엽서 한 장(LOGICAL_SIZE)에 타일 한 장으로 그려. 색은 버려서 배경 hue를 유지해. `PorterDuff.Mode.MULTIPLY`는 alpha까지 곱하는 modulate라 쓰지 않았어.
- `PostcardRenderSpec.drawBackground`: `drawColor` → **종이** → 패턴 → 안쪽 테두리 → (drawBaseContent) 사진·글귀·날짜. `drawBaseContent`에 기본값 없는 `paperTexture` 인자 추가.
- 호출부: `DetailScreen`은 앞↔뒤 전환 밖(Column 안, `postcard?.let` 앞)에서 `remember`로 한 번 load, 실패 시 종이 없이 그림. `PostcardImageExporter.createPostcardBitmap`은 IO에서 load→사용→`release`, 실패 시 내보내기 실패(화면과 다른 결과를 조용히 내보내지 않음). 휴면 `PostcardTemplateRow`는 인자만 관통(현재 호출부 없음).
- 미변경: 뒷면·PaperSurface, `postcardPreviewSize`/좌표/gesture/hit/누끼, OUTPUT_SIZE, Room/schema/migration/metadata.
- 자동검증(2026-10-05 로컬): compileDebugKotlin, testDebugUnitTest **907/907, 95 suite, 실패·skip 0**, assembleDebug, assembleDebugAndroidTest 성공. 테스트 추가·변경 없음 → TEST-COVERAGE-MAP 변경 없음. `GalleryPaperBackgroundStructureTest`는 GalleryScreen.kt 안 참조만 세므로 영향 없음.
- **정전 후 재개(2026-10-05):** 작업트리 생존 확인 결과 위 구현 전부 그대로 남음(재작성 0줄). 1차 강도는 실측 평균 검정 약 2.4/255(0.9%)·흰색 1.3/255라 사용자 육안으로 보이지 않음 → 사용자 선택 "중간"으로 상수만 상향: SHADE 4.0/최대 64, LIFT 2.0/최대 24(타일 기준 평균 검정 약 9.7/255≈3.8%, 흰색 약 5.1/255). 구조·호출부 불변. 재검증 testDebugUnitTest 907/907(95 suite, 실패·skip 0), assembleDebug 성공. 첫 Android Studio 설치는 기기에 반영되지 않았음(lastUpdateTime 2026-09-30 그대로) — QA 전 기기 업데이트 시각 확인 필요.
- **실기기 결과(2026-10-05 14:0x):** `adb -s [승인된 실사용 기기 식별자 비공개] install -r` 사용자 승인 후 성공(lastUpdateTime 14:01:50, firstInstallTime 9/7 유지, DB·files 디렉터리 존재 확인). 꾸미기 화면 캡처를 3배 확대해야만 결이 보이고 **사용자 맨눈으로는 1·2차 강도 모두 보이지 않음.** 원인 분석: 타일 자체 휘도 편차가 작음(std 6.9/255), 엽서 전체에 늘린 뒤 화면 축소로 섬유가 평균화됨, 진한 배경에서 검정 overlay 효과 미미, 격자 패턴이 시선 점유. 같은 가설(강도 상향) 2회 실패 → 관련 production 수정 STOP.
- **재개 조건:** 사용자가 더 거친 질감의 새 이미지 자원을 직접 제작해 경로를 전달 예정(정사각형 약 1024², 색 무관, 잔결 위주, 비네팅·투명 없음 안내함). 도착하면 `drawable-nodpi`에 새 이름으로 추가(갤러리 타일은 GalleryScreen 전용 유지) → 휘도 편차 실측 → 강도 재산정 → 빌드·JVM → 승인 후 install -r → 사용자 맨눈 판정. 2026-10-05 당일 강도 상수 4.0/64·2.0/24는 미커밋 작업트리에 남아 있고 새 자원 기준으로 다시 정할 값.
- **새 자원 적용(2026-10-05 14:15):** 사용자 제작 `drawable-nodpi/postcard_paper_fiber_tile.png`(1254², RGB 회색, 2,997,641 bytes, 평균 휘도 197.9·std 11.73, 4분면 평균 차 0.4 이내=비네팅 없음). `PostcardPaperTexture`만 새 자원을 load하고 갤러리는 `gallery_paper_tile` 유지. PC 합성 비교(청록·분홍·크림 × 강도 4종) 후 사용자 선택 "3열": SHADE 6.0/최대 96, LIFT 3.0/최대 40. testDebugUnitTest 907/907(95 suite), assembleDebug 성공, 승인된 install -r 성공(lastUpdateTime 14:15:48, firstInstallTime 유지, DB 존재). 사용자 맨눈 판정 대기.
- **🚨 실기기 데이터 사고(2026-10-05, READ-ONLY 조사로 확인):** 사용자 보고 "9월 샘플 엽서가 사라지고 7·8월 엽서로 바뀜". 기기 logcat·Android Studio idea.log 근거 타임라인: 14:15:48 Claude `adb install -r` 성공(Retain data, firstInstallTime 9/7 유지 확인) → 14:16:40 **기기 홈 런처(uid 10161 com.sec.android.app.launcher)에서 ACTION_DELETE 제거 화면 실행, 14:16:41 `deletePackageX` result 1(앱·앱 데이터 삭제)** — adb 경로 아님 → 14:19:35 Android Studio Run이 패키지 없음(`DUMP_UNKNOWN_PACKAGE`)으로 새 설치 → `BackupManagerService restoreAtInstall`이 Google 클라우드 백업(restoreSet 3835d7b9334e27ea)을 복원해 7·8월 시점 DB·파일이 들어옴(새 uid u0_a525, firstInstallTime 14:19:35). `Pictures/PostcardMemory` 갤러리 내보내기 이미지는 MediaStore 조회 결과 0장. 세션 PC에는 앱 데이터 사본 없음(받아둔 건 설치 APK뿐). 9월 데이터의 기기 내 복구 수단은 현재 확인되지 않음. 사고 후 기기 쓰기·재시도·복구 시도 없음. 복구 후보(삼성 클라우드·Smart Switch 등 사용자 측 백업) 확인 전 앱 사용·추가 설치·백업 동작 보류 권고.
- **⚠ 방향 정정(2026-10-05 14:2x, 사용자):** 사용자가 원한 "종이 질감"은 엽서 캔버스 배경이 아니라 **엽서 꾸미기 화면의 앱 배경(엽서 바깥, `ScreenBackgroundGray`)**이었음. 작업지시서가 앞면·exporter 기준으로 적혀 있었고, 1차 "안 보인다" 때 위치를 되묻지 않고 강도만 올린 것이 원인. 엽서 배경에 결이 들어간 빌드(14:01·14:15 설치) 동안 갤러리 저장·공유 0장 확인(MediaStore 읽기 조회). Room·저장 데이터 영향 없음(렌더 시점 overlay).
- **사용자 승인으로 되돌림:** `DetailScreen`·`PostcardTemplateRow`·`PostcardImageExporter`·`PostcardRenderSpec` 4파일을 `git restore`(변경분 전부가 이 작업 것임을 diff로 확인, 백업 diff는 세션 scratchpad), `utils/PostcardPaperTexture.kt` 삭제. 위의 "종이 질감 1차 구현"·"새 자원 적용" 기록은 역사로만 남기며 **현재 코드 상태가 아님.** `drawable-nodpi/postcard_paper_fiber_tile.png`(사용자 제작)는 현재 미사용·untracked로 보존 — commit 포함 여부 사용자 결정 필요.
- **현재 구현(미커밋):** `DetailScreen` 루트 Box의 `.background(ScreenBackgroundGray)`를 `editorPaperBackground(gallery_paper_tile)`로 교체 — 갤러리 `GalleryPaperBackground`와 같은 문법(같은 밑색 `PaperCanvas` → `ImageShader` Repeated, 360.dp 같은 배율). 사용자 선택: 꾸미기 화면만, 갤러리와 같은 종이. 하단 도구 dock(`ScreenBackgroundGray` 불투명)은 갤러리 시계 header처럼 단색 유지. 엽서 캔버스·exporter·뒷면·좌표·Room 미변경. testDebugUnitTest 907/907(95 suite), assembleDebug 성공, `git diff --check` 깨끗. `GalleryPaperBackgroundStructureTest`는 GalleryScreen.kt 안 참조만 세므로 영향 없음. 테스트 수·보호 범위 변화 없음 → TEST-COVERAGE-MAP 변경 없음. 실기기 설치·맨눈 QA 대기.
- (이하 이전 엽서 배경 기준 QA 메모 — 현재 무효) 실기기 QA 대기: 밝은 파스텔·중간색·`0xFF2E2638`·커스텀 색에서 누렇게/탁해짐 여부, 결 강도, 사진·텍스트·도장·스티커·패턴과의 조화, 내보낸 이미지와 화면 일치. 진한 배경에서는 결이 거의 안 보일 수 있어(시뮬레이션 기준). QA 전 강도 상향·새 asset·뒷면 확대·commit 금지.

## 다음 출발점

기억밀도 Git 마감과 CI 성공을 확인한 뒤 편집화면·export 구조와 기존 종이 자산을 조사해. 저장 의미나 좌표·schema 변경이 필요하면 구현을 멈추고 보고해. 종이 적용은 별도 변경·별도 commit으로 유지해.

---

# 이전 기록 — 93일차
# HANDOFF — 93일차: 기억밀도 중성펜 막대(비례형) — 목업 비교 → production 적용, 실기기 QA 대기

확인일: 2026-10-04. 수동 표준 모드(93일차 작업지시서, 담당 Claude Code). 목업으로 재료와 높이 규칙을 정한 뒤, 사용자가 같은 날 production 적용까지 승인했어. **실기기 감각 QA는 사용자 결정으로 94일차로 미뤘어. 그래서 commit·push는 하지 않았어**(AGENTS 9절: 필요한 QA가 남으면 commit 금지). Room, 저장 구조, 월 집계는 변경 없음. **이 문서의 다음 후보는 실행 승인이 아니야.**

## 시작 상태

- 브랜치 `feature/photo-sticker`, HEAD `efd5d13`, `git fetch` 후 origin 대비 `0/0`, 추적 작업트리 clean, `git diff --check` 통과. 92일차 종료 참고값과 일치해.
- 보호 untracked `.codex-config.candidate.toml`, `.kotlin/` 보존(수정·stage 없음).

## 확정된 제품 판단 (사용자 선택, 2026-10-04)

- **방향:** 정보 구조는 반듯하게, 표면은 사람 손으로. 기억밀도에서 얼굴(•_•)·하트·별 같은 감정 장식을 빼고, 막대 아래에는 월 숫자만 남겨. 온기는 필압·선 겹침·작은 삐져나옴 같은 손의 흔적으로 만들어.
- **재료: 중성펜.** 연필·색연필·크레파스·볼펜·중성펜 5종을 같은 데이터·배치·종이 결로 비교한 뒤 사용자가 골랐어. 특징은 자 대고 그은 외곽선, 사선 반복선 메움, 일정한 잉크, 뭉침 없음, 미세한 손떨림.
- **높이 규칙: 비례형, 20장 = 꽉 찬 높이.** 5·7·10단계(1칸 = 4·3·2장)와 비교한 뒤 골랐어. 1장마다 조금씩 자라.
- **20장 초과:** 높이는 꽉 찬 그대로 두고, 막대 위에 같은 중성펜으로 그은 작은 "+"를 붙여.
- **진행:** 오늘 production 적용, 실기기 QA는 94일차.

## 목업 파일

- `docs/ai/mockups/memory-density-mockup.html`: 76일차 새싹형 목업을 1차 질감 비교판(데스크톱, 2배 확대 토글)으로 교체. 옛 새싹형은 git 기록(`06af4fe`)에 있어.
- `docs/ai/mockups/memory-density-mobile-mockup.html`(신규): 5개 재료를 휴대폰 세로 한 화면에서 비교.
- `docs/ai/mockups/memory-density-steps-mockup.html`(신규): 중성펜으로 높이 규칙 4종 비교, 10월 엽서 수 슬라이더.
- 세 파일 모두 외부 의존성 없는 canvas 렌더링이고, seed가 고정돼 있어서 매번 같은 그림이 나와. production 코드나 테스트와 공유하는 코드는 없어(검색 확인). 두 세로형은 claude.ai 비공개 artifact로도 게시했어(사용자 계정).

## production 변경

- `ui/gallery/GalleryScreen.kt` 기억밀도 부분만 바꿨어.
  - **지운 것:**
    - 계산 함수와 상수: `memoryDensityBarLevel`(1칸 = 2장, 6칸), `memoryDensityHeartAlpha`, 줄기 상수
    - 화면: 줄기·하트(`GalleryMemoryDensityStem`), 하단 `•_•` 얼굴
  - **새로 넣은 것:**
    - `memoryDensityHeightFraction(count)`: `count/20`을 0~1로 자른 비율
    - `memoryDensityHasOverflow`: 기준을 12장 초과에서 20장 초과로 변경
    - `memoryDensityGelPenBarStrokes`·`memoryDensityGelPenPlusStrokes`: 순수 함수, dp 좌표, seed 고정
    - `GalleryMemoryDensityBar`: `drawWithCache`로 획을 Path로 만들어 `InkPrimary` × 0.9 농도로 그려
    - `GalleryMemoryDensityFoot`: 월 숫자만 남김
  - **크기:**
    - 막대 영역 120dp(1장 = 6dp) + 위쪽 "+" 자리 14dp
    - 막대 폭은 월 칸의 55%
    - seed = 50500 + 월
  - **유지한 것:** 접근성 설명(`N월, 기억 M개`), 전체 폭 바닥선 1개, `memoryDensityMonthsForYear`
- 목업의 종이 결 반응은 중성펜에서 거의 0(strength 0.06)이라, production에서는 픽셀 합성 없이 획만 그려. 바탕은 갤러리의 기존 종이 배경이야.
- 테스트:
  - `GalleryMemoryDensityTest` 13→14건: 계단·하트 4건 삭제, 비례 높이·20장 초과·펜 획 결정성·실루엣 1.5dp 이내·빈 막대 5건 추가
  - `GalleryMemoryDensityStructureTest` 7건 유지: 얼굴 고정 검사 → "월 숫자만", 줄기·하트 검사 → "비례형 중성펜·장식 없음·접근성 유지"
- `TEST-COVERAGE-MAP.md`: JVM 906→907, 갤러리 보호 범위, 93일차 확인 메모를 갱신했어.

## 남은 위험과 후속 후보(승인된 작업 아님)

- **94일차 실기기 QA(필수, 재개 조건):** 사용자가 Android Studio로 debug 빌드를 실행해서 확인해. 기기 데이터를 지우는 설치 방식은 금지야. 확인할 것:
  - 갤러리 기억밀도 페이지에서 막대가 중성펜으로 그은 듯 보이는지(선 굵기·농도·손떨림)
  - 1~2장인 달의 낮은 막대가 읽히는지
  - 20장 이상인 달은 꽉 찬 높이인지, 21장 이상이면 "+"가 붙는지
  - 얼굴·하트가 없고 월 숫자만 남았는지
  - 페이지 전환과 스크롤이 버벅이지 않는지
- QA에서 조정이 나오면 같은 문법 안에서 값만 바꿔: 막대 영역 120dp, 막대 폭 55%, 선 굵기 0.75/0.95dp, 농도 0.9. QA 통과 뒤에 commit·push하고 CI를 확인해.
- 목업의 웹 canvas 질감과 Compose 실기기 화면의 인상이 같은지는 아직 미검증이야.
- 92일차 후보(SaveTest 격리 조사, 원격 CI instrumentation, Codex 캐시 동기화, 메모리 실측, `GalleryViewMode` dead code 판단)는 그대로 유지돼.

---

# 이전 기록 — 92일차: 검증 환경 안전체계 전환 + 주석·README 최신화

확인일: 2026-10-03. 수동 표준 모드(92일차 수정지시서 3건, 담당 Claude Code). **92일차는 원래 계획이던 "메모리 실측 DAY"가 아니야.** 메모리 실측은 하지 않고 보류했어. 앱 기능·production 로직·test 로직 변경 없이 ① 로컬 emulator 폐기와 실기기 instrumentation 안전 등급 도입(`f8b79e5`), ② AGENTS·workflow 정책 보강(`4c24a3a`), ③ 오래된 주석과 README를 현재 사실에 맞게 정리(이 HANDOFF를 포함한 커밋)했어. **이 문서의 다음 후보는 실행 승인이 아니야.**

## 시작 상태

- 브랜치 `feature/photo-sticker`, 92일차 시작 HEAD `4a60314eb596cdd918a65585f207a8c66eda435c`("Make a forgotten decoration save result or directory fail loudly"), `git fetch` 후 origin 대비 `0/0`.
- 기존 미커밋 변경 `app/src/main/java/com/postcardmemory/utils/PostcardDeletionManager.kt` 1건: 정리 단계 주석 번호 `5.`→`4.`, `6~8.`→`5~7.` 2줄. ①②에서는 범위 밖이라 보존했고, ③ 주석 클린업에서 실제 단계(1~4, 5~7)와 맞는 주석-only 변경임을 확인한 뒤 포함했어.
- 보호 untracked `.codex-config.candidate.toml`, `.kotlin/`와 ignore된 `.claude/settings.local.json` 보존.

## 현재 정책 (2026-10-03 사용자 결정)

- **로컬 Android Emulator 운영 폐기.** 사용자가 emulator SDK, hypervisor driver, `PostcardMemory_Test` AVD를 제거했고 Android SDK Platform-Tools(`adb`)는 유지했어. 저장소와 GitHub Actions 어디에도 emulator를 자동 생성·실행하는 스크립트는 없어(조사 확인). AVD 생성·부팅, `emulator -avd`, `avdmanager`, emulator 구성요소 재설치, emulator 기반 설치·instrumentation·메모리 측정·QA는 하지 않아. 사용자가 해당 작업에서 별도로 명시 승인할 때만 예외야.
- **로컬 검증 기본 환경 = 사용자가 연결한 실사용 기기.** 실제 엽서가 있는 보호 대상이라 읽기·관찰·비파괴 검증(`adb devices -l`, `dumpsys`, `meminfo`, log, 수동 QA)을 우선해.
- **instrumentation 20건 안전 등급**(현재 코드 기준 읽기 조사, 상세는 `TEST-COVERAGE-MAP.md`):
  - SAFE 7: `PhotoStickerEdgeStyleInstrumentedTest` 7
  - CONDITIONAL 6: `PostcardBackMigrationTest` 1, `PostcardFullMigrationChainTest` 2, `PostcardBackRenderingTest` 3
  - FORBIDDEN 7: `PostcardDeletionOrchestrationTest` 3, `PostcardBackSaveTest` 2, `PostcardBackgroundColorSaveRaceTest` 2
- SAFE 7건만 매번 serial 확인 → 클래스·데이터 영향 없음 명시 → 사용자 승인을 거쳐 `adb -s <serial> shell am instrument -w -r -e class ... com.postcardmemory.test/androidx.test.runner.AndroidJUnitRunner`로 실행할 수 있어. 나머지 13건은 실사용 기기에서 실행하지 않고 `실행 불가`로 기록해.
- Gradle `connected*` task(실행 후 uninstall 위험), `adb uninstall`, `pm clear`, 앱 데이터 초기화, 앱 삭제 후 재설치 우회는 금지야. `adb install -r`도 승인 후에만 하고 서명 충돌로 실패하면 STOP해.
- 원격 CI emulator는 현재 없고 후속 후보야.
- **이전 기록 읽는 법:** 아래 91일차 이전 섹션의 "검증 전용 emulator에서 실행" 같은 후속 지시와 emulator 실행 결과는 당시 기준 기록이야. 현재 실행 지시가 아니고, 위 정책이 우선해.

## 변경 내용

- 저장소 `AGENTS.md` 5절: 실기기 절대 금지 목록에 `connected*` 전체·갤러리·`filesDir` 삭제·재설치 우회를 명시, `adb install -r` 승인·서명 충돌 STOP 추가, emulator 우선·자동 실행·화면 깨우기·삭제 검증 emulator 우선 규칙을 제거하고 새 하위 절 "로컬 검증 환경과 instrumentation 등급"(emulator 폐기, 실기기 기본, SAFE/CONDITIONAL/FORBIDDEN, SAFE 실행 절차, 원격 CI 후보)을 추가. 8절: 검증 영역 `emulator instrumentation` → `실사용 기기 instrumentation(승인된 SAFE 테스트에 한함)`, 실패 분류 `emulator / OS environment` → `device / OS environment`.
- 저장소 `docs/ai/TEST-COVERAGE-MAP.md`: 안전 등급 절과 표 추가, migration·Compose 항목과 마지막 요약의 "다시 emulator에서 확인/실행 필요" 지시형 문구를 당시 기록 + 현재 정책으로 정리. 80~91일차 실행 기록은 그대로 보존. 테스트 수 변화 없음.
- 저장소 밖 workflow canonical source `~/plugins/post-card-memory-workflow`(Git 저장소 아님, 이번 commit에 포함되지 않음): `SKILL.md` #29~32, `references/work-order-template.md`, `references/claude-code-execution-rules.md`, `references/codex-execution-rules.md`, `references/handoff-template.md`, `write-project-handoff/SKILL.md`, `write-project-handoff/references/handoff-template.md`를 같은 정책으로 수정. 템플릿 검증 표의 `emulator instrumentation`/`AVD·API` 칸을 실사용 기기 SAFE 칸으로 바꿨어.
- Claude 메모리(저장소 밖): 91일차 메모리의 emulator 부팅~종료 절차를 지우고 폐기 사실만 남겼어. 새 정책 메모리를 추가하고 색인을 갱신했어.
- ② 정책 보강(`4c24a3a`): `AGENTS.md` 5절에 두 가지를 넣었어. 검증 미실행·실행 불가의 대안으로 emulator 생성·부팅·복구·재설치를 제안하지 않고, 과거 emulator 기록을 현재 실행 근거로 쓰지 않아. SAFE 판정은 helper·setup/teardown·runner·호출되는 앱 동작·실패/취소 후 cleanup까지 보고, 영향이 미확인이면 STOP해. workflow에서는 같은 의미가 빠져 있던 `SKILL.md` #30, `codex-execution-rules.md`, `work-order-template.md`만 최소로 보완했어.

## ③ 주석 클린업 + README 최신화

`app/src` 전체를 TODO/FIXME/임시/emulator/개수·구조 표현으로 검색하고, 걸린 항목을 실제 코드와 대조해 틀렸다고 확정된 것만 고쳤어. 로직·이름·포맷 변경은 없어.

- **현재 사실과 달라 수정:**
  - `ui/gallery/GalleryScreen.kt`의 pager 주석은 76일차에 삭제된 "3단 보기" 페이지가 아직 있는 것처럼 설명하고 있었어. 지금은 월별(MONTHLY)·기억 밀도(DENSITY) 두 페이지가 고정 순서로 있고, 연못 모드는 월별 grid 안에서 그려지고, 월별을 벗어나면 검색이 비워진다는 사실로 고쳤어. 바로 아래 보정 effect의 "(설정에서 보기를 켜거나 끔)"은 토글 UI가 없어진 지금 기준으로 고쳤어.
  - `data/PostcardDao.kt` `getAllPostcards` 주석: "3열 그리드/세부 기록 보기" → "월별 3열 그리드/기억 밀도 보기"(호출처 `GalleryViewModel` 확인).
- **단순 단계 번호 수정:** `utils/PostcardDeletionManager.kt` 정리 단계 `5.`→`4.`, `6~8.`→`5~7.`(기존 미커밋분 포함).
- **emulator 정책 때문에 수정:** `testsupport/StructureTestSource.kt` 주석을 바꿨어. "90일차부터 검증 전용 emulator에서 실행"이던 문장을, 로컬 emulator 폐기(과거 결과는 당시 기록)와 실사용 기기 SAFE만 승인 후 실행, `connected*` 금지, CI는 컴파일만 한다는 내용으로 고쳤어.
- **README:** 문서 상태 날짜를 92일차로 바꿨어. 레이아웃에 누락돼 있던 `편지지`(LETTER, `PostcardLayoutPicker`가 enum 전체를 노출함)를 추가했어. 퀵셀렉트는 옛 "특별한 갤러리" 묶음 표현 대신 실제 손 5장 이름(카메라·미래 우체통·엽서의 연못·양떼목장·엽서 쫑쫑컵)으로 바꿨어. 검증 절은 계측 20건 등급, 실기기 기본, 로컬 emulator 폐기, `connected*`·uninstall·`pm clear` 금지, 원격 CI 후보를 담도록 다시 썼어. 요구 사항의 "기기 또는 에뮬레이터"도 고쳤어. 기능·버전(`libs.versions.toml`)·schema 19·wrapper 없음·권한은 코드와 일치해서 유지했어.
- **애매해서 보존:** `GalleryScreen.kt`의 "특별한 갤러리 3종" 퀵셀렉트 이력 주석(88일차 변경을 함께 적은 이력), `StampCard.kt` 546행의 "기존 3단 그리드와 동일하게"(과거 비교 맥락), "76일차: 3단 보기가 삭제되며…" 계열 이력 주석. `GalleryViewMode`(`COMPACT_GRID`/`DETAIL_LIST`)는 선언 외 참조가 없어 보여도 저장 상태 호환을 확인하지 않아 손대지 않았어.

## 독립 상태

| 구분 | 상태 | 근거 |
|---|---|---|
| 구현(문서·규칙·주석·README) | 완료 | 위 ①②③ |
| production / test 로직 | 변경 없음 | diff는 주석 줄만 |
| 로컬 자동검증(JVM) | 대상 실행: 수정한 소스를 읽는 구조 테스트 포함 7개 suite 49/49 통과 | 구조 테스트가 소스 텍스트를 읽어서, 주석 변경이 문자열 assertion을 깨지 않는지 확인. 전체 JVM은 불필요 |
| 실사용 기기 instrumentation | 미실행 | 범위 밖 |
| 로컬 emulator | 미사용 | 폐기 |
| 메모리 실측 | 미실행(보류) | 이번 날은 안전체계 전환으로 성격이 바뀜 |
| 실기기 감각 QA | 불필요 | 앱 동작 변화 없음 |
| 정합성 감사 | 수정 후 검색 재감사로 확인 | 남은 emulator 언급은 금지 문장·과거 기록·원격 CI 후보 |
| TEST-COVERAGE-MAP | ①에서 갱신, ③은 변경 없음 | ③은 테스트 수·보호 범위 변화 없음 |
| 실사용 기기 | 미접촉 | ADB·설치·실행 없음 |
| repository HANDOFF | 최신화 | 이 섹션 |
| commit / push / CI | ①`f8b79e5` CI 성공, ②`4c24a3a` CI 성공, ③은 이 HANDOFF를 포함한 커밋으로 진행 | ③ 결과는 최종 완료보고에서 확인 |

## 남은 위험과 후속 후보(승인된 작업 아님)

- `PostcardBackSaveTest`·`PostcardBackgroundColorSaveRaceTest`가 실제 기기에서 같은 id의 실제 엽서 초안·확정 상태 파일을 건드리는지 읽기 전용 조사로 확정하고, 필요하면 테스트 데이터 격리(별도 승인 필요, test 코드 변경).
- 원격 CI에서 격리된 instrumentation 환경 도입 검토(CONDITIONAL·FORBIDDEN 13건의 Android 실제 실행 경로).
- Codex 플러그인 캐시 사본 `~/.codex/plugins/cache/personal/post-card-memory-workflow/...`는 canonical source가 아니라서 수정하지 않았어. Codex가 이 캐시를 쓰면 옛 emulator 규칙이 보일 수 있으니 플러그인 재설치·동기화 여부를 확인해야 해.
- 메모리 실측은 실제 증상(버벅임·메모리 부족 종료 등)이 확인될 때 다시 검토하는 후보야. 하게 되면 실사용 기기의 읽기 전용 `meminfo`/profiler 기준으로 설계해.
- `GalleryViewMode` enum은 선언 외 참조가 없어 보여. 저장된 화면 상태 복원 호환까지 확인한 뒤 dead code 여부를 판단할 후보야(91일차 후보 유지).

---

# 이전 기록 — 91일차: 꾸미기 저장 누락 방지 보강 + 주석·README 최신화

확인일: 2026-10-02. 수동 표준 모드(91일차 작업지시서, 담당 Claude Code). 새 기능·UI·미감 변경 없이, 꾸미기 저장 결과나 디렉터리 하나를 빠뜨려도 조용히 지나가지 않도록 작은 안전장치를 넣고 오래된 주석과 README를 현재 사실에 맞췄어. **이 문서의 다음 후보는 실행 승인이 아니야.**

## 91일차 시작 상태

- 브랜치 `feature/photo-sticker`, 시작 HEAD `3b01f18adde0e76d6c0421c91a6cec06396e2955`("Record the 90-day structure and tech-debt audit"), `git fetch` 후 origin 대비 `0/0`, 추적 작업트리 clean, `git diff --check` 통과.
- Codex 실패 시도 뒤 저장소 상태: 추적 파일 변경 없음. untracked는 기존 보호 대상 `.codex-config.candidate.toml`, `.kotlin/`(errors log 2개)뿐이었고, `.claude/settings.local.json`은 전역 ignore로 존재. Codex가 남긴 예상 밖 변경은 발견되지 않았어.
- 90일차 HANDOFF 게이트: 90일차 구조·기술부채 감사 기록은 이미 `3b01f18`로 커밋·푸시돼 있어 별도 docs-only commit을 하지 않았어.

## 변경 내용

- **저장 성공 확인 누락 방지:** `shouldConfirmSaveSucceed`(`ui/detail/DetailViewModel.kt`)의 `doodlesSaved`·`textStickersSaved`·`maskingTapesSaved`·`labelStickersSaved` 기본값 `= true` 4개를 제거했어. production 호출부는 여섯 결과를 이름 있는 인자로 넘기고, `ConfirmSaveLogicTest` 11개 호출도 여섯 값을 모두 명시해. 판정은 여전히 여섯 개 AND라 저장 성공 조건·실패 처리·초안 삭제/보존 조건은 그대로야. 이제 결과 하나를 빠뜨리면 컴파일이 실패해.
- **꾸미기 디렉터리 기준 단일화:** 새 `utils/PostcardOwnedFileLayout.kt`에 `DecorationStateFile`(상태 파일 6종: `sticker_states`, `seal_states`, `doodle_states`, `text_sticker_states`, `masking_tape_states`, `label_sticker_states`)과 `PostcardAssetDirectory`(엽서별 자산 3종: `sticker_bgs`, `sticker_originals`, `masking_tape_photos`)를 두었어.
  - 저장·복원: `DetailViewModel`의 상태 파일 쓰기/읽기 12곳과 `sticker_bgs` 3곳이 enum 경로를 써.
  - 삭제: `cleanupPostcardOwnedAssets`가 두 enum을 순회해(삭제 순서·결과 이름 `stickerState`·`confirmedStickerBackgrounds` 등 불변).
  - 고아 진단: `OrphanFileDiagnostics.scan`이 같은 enum을 순회하고, 초안 경로는 `PostcardDraftStorage`의 상수(`private` → `internal`, 값 불변)를 써. category 순서·type·reason 문자열 불변.
  - `PhotoStickerImageStorage`·`MaskingTapePhotoStorage`의 private 디렉터리 상수도 enum 값을 참조해.
  - **기존 경로 문자열은 한 글자도 바꾸지 않았어.** 경로 계산 결과(`File(filesDir, "<dir>/<id>.txt")`, `File(filesDir, "<dir>/<id>")`)도 기존과 같아. 파일 이동·rename·데이터 migration 없음.
- **새 보호 테스트:** `DecorationDirectoryContractTest` 3건 — 디렉터리 이름을 production 상수가 아닌 리터럴로 독립 고정, 저장 경로 함수로 만든 파일을 production 삭제가 전부 지우고 다른 엽서는 보존하는지, production 진단이 전부 찾고 엽서가 있으면 0건인지 실제 파일 I/O로 확인. 삭제 목록에서 마지막 종류를 빼는 일시 변형을 넣었을 때 이 테스트가 실패하는 것을 확인한 뒤 원복했어.
- **주석 건강검진:** `app/src` 전체에서 TODO/FIXME/HACK·emulator·schema/version 숫자·개수 표현을 검색해 현재 코드와 대조했어. TODO/FIXME는 0건. 고친 오래된 주석:
  - `testsupport/StructureTestSource.kt`: "emulator는 아직 준비돼 있지 않다" → 90일차부터 검증 전용 emulator 수동 실행이 가능하지만 CI는 계측 테스트를 컴파일만 한다는 현재 사실.
  - `ui/detail/SaveResultAlertDialog.kt`: "다이얼로그 7종" → 현재 DetailScreen 호출부 4곳(56·58일차에 줄어든 사실 반영).
  - `DetailViewModel.kt`: `ConfirmSaveState`·`saveEditsAndClearDraft` 설명의 "스티커·도장" 2종 표현 → 꾸미기 여섯 종. `shouldConfirmSaveSucceed`에는 기본값을 두지 않는 이유를 적었어.
  - `PostcardDeletionManager.kt`·`OrphanFileDiagnostics.kt`: "새 디렉터리 추가 시 여기도 넣어야" 경고 → 공용 목록을 순회하고 계약 테스트가 보호한다는 설명. 저장 실패·초안 보존·`ExitSaveScope`·`onCleared`·삭제 순서·파일 소유권 주석은 건드리지 않았어.
  - 갤러리 퀵셀렉트의 "특별한 갤러리 3종" 주석은 88일차 변경을 함께 적은 이력 주석이라 유지했어.
- **README:** "과거 설명 보존" 상태였던 앱 소개를 현재 코드 기준으로 다시 썼어 — 2열 그리드·5페이지 편집·Neo-Brutalism 색표 같은 옛 설명을 걷어내고, 앞면/뒷면 편지·작성 기록, 편집 탭 7개와 꾸미기 종류(사진 스티커 오림 5종 포함), 초안·확정 저장·공유·내보내기, 월별(3열)/기억 밀도 갤러리, 흔들어서 한 장, 퀵셀렉트, 방문 기록·달력, 미래 우체통, 기술 스택(Room schema 19, migration 1→19), 검증 표(CI는 `assembleDebugAndroidTest`로 계측 APK를 컴파일만 하고 실행하지 않음을 구분), 권한(CAMERA, VIBRATE)을 정리했어.

## 최종 검증과 독립 상태

| 구분 | 상태 | 근거 |
|---|---|---|
| 구현 | 완료 | 위 변경 내용 |
| 관련 JVM 우선 실행 | 86/86 통과 | `ConfirmSaveLogicTest` 15, `ConfirmSaveHistoryClearStructureTest` 3, `DecorationDirectoryContractTest` 3, `PostcardDeletionManagerTest` 12, `OrphanFileDiagnosticsTest` 9, `PostcardDraftStorageTest` 29, `ConfirmedEditStateStorageTest` 5, `AppFileOwnershipTest` 10 |
| 로컬 JVM 전체 | **906/906 통과** | XML 95개, 실패·오류·skip 0. `@Test` 906개, 테스트 파일 94 + helper 1 |
| assembleDebug | 성공 | 앱 APK 빌드 |
| assembleDebugAndroidTest | 성공 | 계측 테스트 APK **컴파일**일 뿐 실행 아님 |
| emulator instrumentation | `PostcardDeletionOrchestrationTest` 3/3, 전체 **20/20** 통과 | 검증 전용 `PostcardMemory_Test`(`emulator-5554`, sdk_gphone16k_x86_64)만 연결 확인 후 APK 설치·실행. boot 직후 첫 시도 2회는 emulator lowmemorykiller가 test process를 죽여 status 없이 종료 → 환경 문제로 분류, test emulator만 재부팅 후 같은 APK로 통과. 실행 후 emulator 종료 |
| 실기기 QA | 불필요 | UI·미감·사용자 동작 변화 없음, 저장 판정 논리·경로 문자열 불변, 경로 일치는 자동 테스트와 계측으로 확인 |
| TEST-COVERAGE-MAP | 갱신 완료 | 테스트 3건 추가, 디렉터리 계약 보호 범위·한계 기록 |
| Room schema / migration / serialization / 꾸미기 파일 형식 / 디렉터리 이름 / 사용자 데이터 | 변경 없음 | diff 확인 |
| 실사용 기기 | 미접촉 | 연결·ADB·설치·계측 없음 |
| repository HANDOFF | 최신화 | 이 섹션 |
| commit / push / CI | 이 HANDOFF를 포함한 91일차 커밋으로 진행 | 결과는 최종 완료보고에서 확인 |

## 남은 위험과 후속 후보(승인된 작업 아님)

- 디렉터리 계약 테스트는 DetailViewModel이 실제로 enum 경로로 저장한다는 사실까지는 증명하지 못해(Robolectric 없음). 새 꾸미기 종류가 enum을 거치지 않고 다른 경로에 저장되면 잡지 못해 — 7번째 종류 기획 시 공통 틀과 함께 검토.
- `DetailViewModel`의 초기 로드·"원래대로"·확정 저장 후 이력 초기화의 여섯 종 평행 목록은 여전히 기억 의존이야(구조 테스트 `ConfirmSaveHistoryClearStructureTest`만 존재).
- `ConfirmSaveLogicTest`의 "…AllSaved" 4건은 기본값 제거 후 모두 여섯 값 true로 같은 입력이 됐어. 이름은 여전히 사실이지만 중복 정리는 후속 후보.
- `GalleryViewMode.DETAIL_LIST`는 enum 선언 외 참조가 없어 보여(README에서 "자세히 보기" 설명을 뺀 근거). 저장된 화면 상태 복원(`valueOf`) 호환까지 확인한 뒤 dead code 여부를 판단할 후보.
- `PostcardDeletionManager.kt` 정리 단계 주석 번호가 3 → 5로 건너뛰는 오래된 표기는 의미 영향이 없어 그대로 뒀어.
- 90일차 후보(백업 정책, release 로그, FileProvider 여분 root, quick select 손 해상도, 실제 heap 측정)는 그대로 남아 있고, 92일차 메모리 실측과 섞지 않았어. 90일차 "코드 클린데이 후보" 1~3번은 이번에 처리했어.

---

# 이전 기록 — 90일차 건강검진: instrumentation 청산 + 첫 보안 감사 + bitmap 메모리 감사

확인일: 2026-10-01. 수동 표준 모드(90일차 장기 작업지시서). 신규 기능과 앱 동작 변경 없이, 미실행 instrumentation을 검증 전용 emulator에서 실제로 실행하고 release/debug 보안 표면과 bitmap 상주 구조를 감사했어. production·test·이미지 자산은 수정하지 않았고 이 HANDOFF와 TEST-COVERAGE-MAP만 실제 결과로 갱신했어. **이 문서의 다음 후보는 실행 승인이 아니야.**

## 90일차 시작 상태

- 브랜치 `feature/photo-sticker`, 시작 HEAD `5e1abc861b88fc5a365acb16a3b222b663a3f3bf`, origin 대비 `0/0`, 추적 작업트리 clean.
- 보호 untracked `.codex-config.candidate.toml`, `.kotlin/`을 수정·삭제·이동·stage하지 않았어. 기존 `.claude/settings.local.json`도 보존했어.
- JVM 903개/소스 테스트 파일 93개(+helper 1개), 기존 결과 903/903. instrumentation 20개/7파일. 최근 CI run `36713844171` 성공.
- Room schema 19, migration 1→19 연속 등록, custom text serialization과 `filesDir/visits/visit_record.txt` + `visits/history/<epochDay>.visit` 방문 기록 형식, dependency 구조를 확인했어.

## 1단계 — instrumentation 실제 실행

- 검증 전용 `PostcardMemory_Test` AVD만 연결했어: `emulator-5554`, API 37, x86_64, 16KB page system image, 1080×2400, 420dpi. 실사용 기기는 연결하거나 조작하지 않았어.
- `assembleDebug`와 `assembleDebugAndroidTest` 성공 후 main/test APK를 이 emulator에만 설치했어.
- `PhotoStickerEdgeStyleInstrumentedTest` 7건을 명시 실행해 **7/7 통과**, 이어 전체 instrumentation을 **20/20 통과**했어.
- boot 직후 첫 대상 실행은 test process가 test status 전 종료됐어. 같은 시각 emulator에서 Play Store install session 충돌과 UWB HAL 재시작이 반복돼 환경 문제로 분류했고, test emulator만 재부팅해 session을 비운 뒤 같은 APK·테스트를 재실행하자 전부 통과했어. production/test 수정은 없었어.

## 2~3단계 — 첫 보안 감사와 수정 판단

- 앱 소스·설정 126개와 생성된 release/debug manifest를 정적 감사했어. manifest component/exported/permission, 내부 저장소와 cache, FileProvider/URI, 경로 입력, backup, release log, secret, 네트워크, 외부 Intent와 존재하는 선택 기능을 추적했어.
- 결과: 높음 0, 중간 1, 낮음 2, 정보성 3.
- **중간 — 기본 백업 범위 미지정:** `allowBackup=true`이고 `dataExtractionRules`/`fullBackupContent`가 없어 내부 Room·사진·초안·방문 기록이 플랫폼 기본 백업/기기 이전 대상이 될 수 있어. 앱 샌드박스와 계정 보호는 있지만 백업 계정·복원 환경 노출 시 개인 데이터가 함께 노출될 가능성이 있어. 제외하면 복원·기기 이전에서 데이터가 사라질 수 있으므로 제품 정책 결정 전 수정 STOP.
- **낮음 — release 진단 로그:** `PostCardMemoryApp`, `DetailViewModel`, `GalleryViewModel`의 `Log.w` 9곳에 내부 경로·ID·예외 메시지가 일부 남을 수 있어. 일반 앱이 logcat을 읽을 수 있는 구조는 아니고 사용자 본문을 직접 기록하지 않아 즉시 수정하지 않았어.
- **낮음 — FileProvider 여분 root:** provider는 `exported=false`이고 개별 URI grant가 필요하지만, 현재 호출 경로가 쓰지 않는 `files-path/postcards/`가 URI 생성 범위에 포함돼 있어. 현재 외부 grant 호출은 없고 과거 URI 호환을 깨뜨릴 가능성이 있어 보류했어.
- release의 필수 외부 진입은 launcher `MainActivity`뿐이야. provider/service는 비공개이고, 외부 표시된 profile installer receiver는 시스템급 `DUMP` permission으로 보호돼. `root-path`·`external-path`·전체 저장소 권한·deep link·WebView·동적 코드·secret/credential은 없었어.
- CAMERA는 카메라 기능, VIBRATE는 햅틱에 사용해. INTERNET·ACCESS_NETWORK_STATE는 ML Kit 계열 전이 dependency가 병합하지만 앱 소스에는 endpoint/HTTP 호출이 없고 release cleartext HTTP는 플랫폼 기본값으로 차단돼.
- production/test 수정과 보안 테스트 추가는 없음. 근거 없는 수정이나 테스트 수 늘리기를 피했어.

## 4단계 — bitmap 메모리 건강검진

- quick select 손 5장은 각각 1254×1254 `drawable-nodpi`이고 ARGB_8888 예상 decode 합계가 31,450,320B(약 30.0MiB)야. 표시 크기는 180dp, 검증 emulator 420dpi에서는 약 473px인데 메뉴를 닫아도 손 묶음이 composition에 남아 5장 모두 상주할 수 있어.
- `gallery_paper_tile.png`는 1254×1254, 예상 6,290,064B(약 6.0MiB). 360dp 반복 타일로 갤러리 화면 수명 동안 한 장만 유지되고 빈 화면/일반 pager 분기는 서로 배타적이야.
- `visit_calendar_paper.png`는 1122×1402, 예상 6,292,176B(약 6.0MiB). 월 이동 장들이 하나를 공유하지만 drawer가 닫혀도 drawer content composition에 남을 수 있어.
- 세 자산군 동시 상주 예상은 44,032,560B(약 42.0MiB)야. 실제 heap profiler 측정이 아니라 픽셀×4 상한 추정이야.
- 가장 큰 후보는 quick select야. 640px 가정 시 약 22.2MiB(74%), 720px 가정 시 약 20.1MiB(67%)를 줄일 수 있지만 손 디테일·알파 경계 비교 QA가 필요해. 이미지 파일과 두 종이의 해상도·밝기·질감은 수정하지 않았고, 달력 조건부 composition도 첫 열림/넘김 감각을 바꿀 수 있어 보류했어.

## 최종 검증과 구조 상태

| 구분 | 현재 상태 | 근거 |
|---|---|---|
| production/test 구현 | 변경 없음 | 감사 결과상 즉시 수리보다 정책·호환 판단이 먼저 |
| 로컬 JVM | 903/903 통과(94 XML, 실패·오류·skip 0) | 최종 task 성공, 코드 불변으로 test task는 up-to-date |
| assembleDebug / assembleDebugAndroidTest | 성공 | 최종 task 성공, 산출물 up-to-date |
| emulator instrumentation | 대상 7/7, 전체 20/20, 최종 대상 7/7 통과 | 검증 전용 emulator만 사용 |
| 실기기 QA | 불필요 | 앱 코드·UI·이미지·동작 변경 없음 |
| TEST-COVERAGE-MAP | 갱신 완료 | 테스트 수 변화 없음, instrumentation 실제 실행 상태 변경 |
| Room / migration / serialization / visit history / draft / photo format / dependency | 변경 없음 | 읽기 전용 감사 |
| 실사용 기기 | 미조작 | 설치·실행·ADB·instrumentation 없음 |

## 남은 위험과 91일차 후보(승인된 작업 아님)

- 백업 보존 정책을 사용자와 먼저 결정한 뒤 민감 경로 제외/백업 유지/전체 비활성 중 하나를 별도 작업으로 설계.
- release 로그 최소화와 미사용 FileProvider root 제거는 과거 호환·진단 필요성을 먼저 확인한 뒤 방어 심화 작업으로 검토.
- quick select 손 640px/720px 후보를 별도 파일로 비교해 실기기 화질 승인을 받은 뒤에만 원본 교체 검토.
- Android Studio profiler로 갤러리 진입·drawer 열기/닫기 전후 실제 Java/native/graphics heap을 측정해 42.0MiB 추정을 검증.
- CI는 instrumentation을 실행하지 않으므로 원격 CI에서 격리된 instrumentation 환경 도입 검토(2026-10-03 갱신: 로컬 emulator는 폐기됐으니 로컬 emulator 재구성이 아니라 원격 CI 후보로 읽어).

---

# 이전 기록 — 90일차 추가 감사 — 구조·기술부채 / 장기 유지보수

확인일: 2026-10-01. 수동 표준 모드. 위 90일차 건강검진을 기록한 HEAD `7fe29bf874461c46a3313d3667c0c1132abcfc06` "Record the 90-day health and security audit" 상태를 대상으로 한 **읽기 전용 후속 감사**야. 보안·bitmap 메모리는 위 건강검진에서 이미 봤으므로 반복하지 않고 장기 유지보수 관점만 봤어. production·test·Gradle/dependency·이미지 자산·Room/migration/serialization은 수정하지 않았고, 이 HANDOFF 섹션만 추가했어. 아래 수치는 감사 시점 `wc -l`·`grep` 실측이며, 상태 개수 등은 근사값이야. **이 섹션의 모든 후보는 승인된 작업이 아니라 관찰·후속 후보야.**

## 전체 판단

- 현재 구조 상태: **관리 필요**. 다만 **구조적 한계 접근 중은 아니야.**
- 강한 영역: 저장 안전성, Room schema/migration(schema 19 JSON 보존, 1→19 연결 계측 테스트), 원자 저장(`AtomicFileReplace`), 삭제 흐름(DB 삭제 성공 → 앱 소유 파일 정리, `isInsideDirectory` guard), 초안 파일 기반 프로세스 종료 복구.
- 현재 구조 비용은 주로 **편집 화면(`DetailScreen`/`DetailViewModel`)과 꾸미기 종류 확장 경로**에 집중돼 있어. 데이터 손상 위험보다 변경 시 수고 형태의 비용이야.
- 지금은 대규모 리팩터링보다 관찰과 작은 예방 조치가 적절해.

## 주요 hotspot

### DetailScreen

- `ui/detail/DetailScreen.kt`: 약 7,173줄(2026-08-08 기준 5,666줄 → 제3~9차 UI 조각 분리 이후에도 약 1,500줄 증가).
- `DetailScreen()` 단일 composable(`:1407` ~ 파일 끝): 약 5,770줄.
- 함수 안 `remember` 상태 약 78개, Effect(`LaunchedEffect`/`DisposableEffect`/`SideEffect`) 약 21개, `viewModel.` 참조 약 234개, gesture/`pointerInput` 계열 약 44곳.
- 2026-09-01 이후 이 파일을 건드린 커밋 13개로 변경 빈도가 가장 높은 파일이야. 새 상호작용은 별도 파일(`*PlaceInteraction.kt`, `SealStampInteraction.kt`)로 빼고 있지만 연결 코드는 계속 이 함수에 쌓여.
- 지금 대규모 분리는 회귀 위험(제스처·저장 연결, 소스 텍스트 구조 테스트 동반 수정)이 더 크므로 즉시 리팩터링하지 않아.
- 새 편집 탭이나 새 꾸미기 기능을 추가할 때 그 탭 단위로 작은 분리를 검토해.

### DetailViewModel

- `ui/detail/DetailViewModel.kt`: 약 4,718줄.
- 꾸미기 6종(사진 스티커·도장·낙서·텍스트·마스킹테이프·라벨)마다 목록·선택 id·canUndo/canRedo·확정 baseline·`persist*EditState`·`clear*History`·`filesDir/<종류>_states/<id>.txt` 경로가 평행 구조로 존재해. 여기에 Room 필드 즉시 저장 Job 19개, 초안 자동저장, 배경 제거, export/share가 같은 클래스에 있어.
- 7번째 꾸미기 종류 추가 시 이 파일만 최소 8~10군데를 고쳐야 해 유지보수 비용이 크게 증가할 가능성이 있어. 확정 저장 코드 주석도 "여섯 개여야 한다 — 하나라도 빠지면 …"이라고 기억 의존 계약을 경고해.
- 현재는 공통화하지 않아. 7번째 종류가 실제로 기획될 때 공통 틀을 검토해.

### 화면 / exporter 이중 렌더러

- 마스킹테이프 무늬와 도장 모양 일부가 Compose 화면(`ui/components/MaskingTapeShapes.kt`, `SealShapes.kt`, DrawScope)과 Canvas exporter(`utils/PostcardImageExporter.kt`의 `drawTape*Overlay`, `drawCirclePostmarkOverlay` 등)에 별도 구현돼 있어. 상수만 공유하고, 예를 들어 하트 path cubic 수식은 두 파일에 복사돼 있어. 사진·라벨·도장 잉크처럼 `PostcardRenderSpec`/`LabelStickerRenderer`/`SealInkWearRenderer`로 이미 공통화된 부분도 있어.
- 한쪽만 고치면 화면과 저장·공유 결과가 달라질 잠재 위험이 있고(`AGENTS.md` 13절 불변값), 좌표 테스트는 있지만 그림 일치 테스트는 없어.
- 지금 전체 통합하지 않아. 해당 모양을 실제 수정하는 시점에 그 종류만 공통화를 검토해.

## 숨은 결합

1. **꾸미기 상태 파일 디렉터리 목록 3중 정의:** 같은 `<종류>_states`·`sticker_bgs`·`sticker_originals`·`masking_tape_photos` 등 디렉터리 목록이 `DetailViewModel`(쓰기), `PostcardDeletionManager`(삭제), `OrphanFileDiagnostics`(진단) 세 곳에 별도 문자열 목록으로 존재해. 세 곳 모두 "새 디렉터리 추가 시 여기도 넣어야" 주석이 있고 목록별 테스트는 있지만, 세 목록이 서로 같은지 확인하는 테스트는 없어. 삭제 쪽 누락은 컴파일·테스트를 통과한 채 삭제할 때마다 고아 파일을 남길 수 있어.
2. **`shouldConfirmSaveSucceed`(`DetailViewModel.kt:101`):** 6종 중 4종 인자의 기본값이 `= true`야. 새 꾸미기 종류 추가 시 이 판정에 넘기는 것을 잊어도 컴파일되고, 그 종류의 실제 저장 실패가 전체 성공으로 처리돼 초안이 삭제될 수 있어. 미래 데이터 손실 함정 후보야(현재 6종은 모두 명시적으로 전달돼 현재 결함은 아님).
3. **초안 형식(`PostcardEditDraft.kt`):** 위치 기반 meta index(`meta[14]` 등)와 "앞 종류 개수 합" offset 구조야. v1~v5 하위 호환 테스트는 강하지만 종류 추가마다 offset 계산이 길어지고, 순서 실수 시 `parsePostcardEditDraft`가 null을 반환해 초안이 통째로 버려질 수 있어.
4. **꾸미기 종류 간 겹침 순서:** 종류 사이의 layer 순서는 데이터에 저장되지 않고 화면 코드와 exporter 코드의 그리기 순서에 각각 암묵적으로 존재해. 한쪽만 바뀌면 미리보기와 저장 이미지의 layer 순서가 달라질 수 있어(코드 구조로 판단, 실제 불일치 재현은 미실행).

참고(기록용): 레이아웃 × 사진 배치 컬럼(`stamp/polaroid/tapedFilm × offset/zoom/scale`)도 새 레이아웃 추가 시 Entity·Migration·DAO·Repository·저장 Job·화면 분기(`DetailScreen` 약 9곳)를 함께 늘리는 곱셈 구조야. 경로 자체는 잘 보호돼 있어 아래 안정 영역으로 분류해.

## 안정적인 영역 — 현재 건드리지 않는 편이 좋음

- Room schema / migration chain
- 평면 `Postcard` Entity와 DAO/Repository 1:1 경로
- 기존 텍스트 serialization 형식(바꾸면 기존 사용자 파일 호환 위험이 이득보다 큼)
- 필드별 저장 Job 구조(장황하지만 경합 테스트가 붙어 있음)
- `ExitSaveScope` / 초안 승격 / `onCleared` 저장 흐름
- 삭제 순서와 앱 소유 파일 guard
- 갤러리 계열 기능 분리 구조(`GalleryScreen.kt` 1,545 → 3,267 → 2,182줄로 실제 분리된 이력)
- 방문 기록 저장 구조

## 테스트 관점

- JVM 903개 / instrumentation 20개라는 숫자보다 무엇을 보호하는지가 중요해.
- migration, 직렬화, 초안, 원자 저장, 삭제, 순수 계산(좌표·오림 모양·달력·상호작용 session)은 production 직접 검증으로 강해.
- 구조 테스트 159개는 실제 동작이 아니라 소스 형태를 보호하는 한계가 있고, `DetailScreen` 분리 시 테스트 동반 수정 비용을 만들어.
- replica 테스트(핵심 DetailViewModel replica 25개)는 실제 production ViewModel 직접 검증이 아닌 영역이 존재해(`TEST-COVERAGE-MAP.md`에 이미 명시).
- 화면과 exporter의 시각 결과 일치 검증은 현재 공백이야.
- `app/src/test/.../testsupport/StructureTestSource.kt`의 "emulator는 아직 준비돼 있지 않다" 취지 주석은 90일차 검증 전용 emulator 20/20 실제 실행 결과 기준으로 이제 오래된 설명이야.

## 다음 코드 클린데이 후보(승인된 작업 아님, 실행하지 않음)

1. 쓰기·삭제·진단의 꾸미기 디렉터리 목록이 서로 동일한지 확인하는 보호 테스트 1건.
2. `shouldConfirmSaveSucceed`의 위험한 `= true` 기본값 제거 검토.
3. `StructureTestSource`의 emulator 관련 오래된 주석 갱신.

## 장기 후보(승인된 작업 아님 — 100일 이후 또는 실제 기능 확장 시점의 관찰·후속 후보)

- `DetailScreen` 탭 단위 점진적 분리
- 꾸미기 공통 상태/저장 틀
- 화면/exporter renderer 공통화(그림 비교 검증 마련 선행)
- 초안 위치 기반 형식의 장기 확장 전략

## 최종 평가

> 90일 동안 기능이 지속적으로 추가된 것에 비해 프로젝트는 구조적으로 잘 버티고 있다. 현재 가장 큰 비용은 데이터 손상 위험보다는 편집 기능을 변경할 때 발생하는 유지보수 비용이다. 지금은 대규모 리팩터링보다 다음 기능 확장 시점에 작은 단위로 분리하는 편이 안전하다.

## 이 감사의 독립 상태

| 구분 | 상태 | 근거 |
|---|---|---|
| production/test/Gradle/자산/Room/serialization | 변경 없음 | 읽기 전용 감사 |
| 로컬 JVM / instrumentation / CI | 미실행 | 코드 불변, 위 건강검진 결과(903/903, 20/20) 유지 |
| 실기기 QA | 불필요 | 앱 동작 변경 없음 |
| TEST-COVERAGE-MAP | 변경 없음 | 테스트 수·범위 변화 없음 |
| repository HANDOFF | 이 섹션 추가 | 문서-only |
| commit / push | 미실행(사용자 승인 대기) | |

---

# 이전 기록 — 90일차(89일차 추가 작업): 방문 달력 종이 한 장 + 위로 넘기는 월 이동

확인일: 2026-09-30. 수동 표준 모드(89일차 추가 작업지시서: 구조 조사 → 자산 규격 → 자산 게이트 → 정적 형태 → 넘김 → QA 보정). 사이드바 방문 달력의 제목·장식·요일·날짜 grid·방문 표시·카오모지를 사용자 제공 종이 한 장 위에 묶고, 이전/다음 달 이동을 벽걸이 달력처럼 윗변을 축으로 위로 넘기는 넘김으로 바꿨어. 로컬 자동검증과 사용자 실기기 QA(정적 형태 → 넘김 → 다음 달 반투명 겹침 보정 → 하단 가로선 제거, 전부 통과)를 마쳤어. **commit·push는 사용자 승인 대기**야. **이 문서의 다음 후보는 실행 승인이 아니야.**

## 현재 상태 빠른 확인

- 브랜치: `feature/photo-sticker`, 시작·현재 HEAD `926b280` "Lay the main gallery on a cardboard paper sheet"(CI run `36698372064` 성공), origin `0/0`
- 미커밋 변경: `ui/gallery/VisitCalendarDrawer.kt` 수정, `VisitCalendarTest.kt` 수정 / 새 파일 `res/drawable-nodpi/visit_calendar_paper.png`, `VisitCalendarPaperPageStructureTest.kt` / 이 HANDOFF·TEST-COVERAGE-MAP
- 보호 untracked `.codex-config.candidate.toml`, `.kotlin/` 보존

## 자산

- `app/src/main/res/drawable-nodpi/visit_calendar_paper.png` — 사용자가 생성형 이미지로 만든 한 장 종이(타일 아님), 수정 없이 사용. 1122×1402(정확히 4:5) PNG 8bit RGB, 알파·ICC 없음(→ sRGB), 2,431,538 B, `caBX` 청크 포함. decode 약 6.3MB.
- 실측: 평균 #E9D4BA(L\* 85.9, b\* 15.7), 밝기 표준편차 5.06, 잔결 4.65, 가장 어두운 8×8 영역 201, 날짜색 #5B5046 대비 평균 약 5.4:1·최저 약 4.7:1, 5px 이상 섬유 점 81개, 3×4 구역 균일(±1), 비네팅·격자 성분 없음. 산출했던 규격(평균 #F4EDE1, L\* 92~95, 섬유 점 15개 이하)보다 어둡고 누렇지만 **사용자가 의도적으로 선택**했어.
- 경과: 1차(이 파일) 게이트 불통과 판정 → 2차(평균 #F6EFE6, 편차 2.03)는 폰에서 거의 무지로 보임 → 사용자가 "뒷배경이 너무 연하다"며 1차를 다시 채택. 2차는 저장소에 없음.

## 기존 구조(바꾸기 전)

- `VisitCalendarDrawer.kt` 한 파일: `ModalNavigationDrawer` → `ModalDrawerSheet`(304dp, `PaperSurface`) → `Column(verticalScroll, padding 24dp)` → `MonthlyVisitCalendar`. 월별↔선택판은 `AnimatedContent(navLevel)`(CALENDAR/MONTH_PICKER/YEAR_PICKER, fade+scale 170ms).
- 월 이동은 제목과 날짜 grid가 **각자 다른** `AnimatedContent(displayedMonth)`로 가로 슬라이드(200ms)했고, 요일·상단 장식·"다녀간 날들" 줄은 고정. 달력 자체 배경은 없었어(drawer 단색). 월 이동 gesture는 없음(◀ ▶·"오늘"·월 선택기만).

## 앱에 달라진 점과 구조

- `VisitCalendarMonthPage(month, …)`: 종이(`drawWithCache` + `drawImage`, 큰 쪽 배율 하나로 가운데 crop, 늘림·타일 없음) 위에 제목(48dp, 탭 → 월 선택)·상단 장식·요일·`VisitCalendarMonthGrid`. 안에서는 파라미터 `month`만 읽어 나가는 장이 다음 달로 바뀌지 않아. 윤곽선은 QA에서 "카드처럼 보임"으로 제거.
- 종이 bitmap은 `MonthlyVisitCalendar`에서 한 번만 로드해 모든 장이 공유(달이 바뀔 때마다 decode 없음).
- "다녀간 날들 / 오늘" 줄은 종이 위(밖)로 옮겨 고정, ◀ ▶는 종이 제목 줄 위에 겹쳐 고정(가운데 빈 곳 터치는 제목으로 내려감).
- 날짜 grid는 구분선이 없는 주 자리에도 같은 높이(4.5dp)를 비워 어느 달이든 장 높이가 같아(넘길 때 아래 장이 삐져나오지 않음). 4·5주 달의 빈 패딩 행 아래 위치가 최대 9dp 내려감.
- 월 이동: `updateTransition(displayedMonth)` + `Transition.AnimatedContent`, `visitCalendarPageTurnTransition`(Enter None, Exit `KeepUntilTransitionsFinished`, `targetContentZIndex = visitCalendarPageStackZIndex(month)` = 앞선 달이 항상 위, `SizeTransform(clip = false)`). 표현은 장 전체에 거는 `visitCalendarPageTurnModifier(forward)`(윗변 `TransformOrigin(0.5f, 0f)` + `rotationX`, cameraDistance 14, 380ms).
  - 다음 달: 위의 현재 장이 FastOutLinearIn으로 불투명한 채 들리다 빨라져 90°에서 사라지고(흐려짐은 마지막 10%), 들리는 장에만 옅은 그림자(최대 0.12). 아래 다음 장은 움직이지 않음. 처음엔 두 방향이 FastOutSlowIn·흐려짐 시작 0.45를 공유해 현재 장이 약 70% 시간 반투명하게 떠 있어 "두 달이 crossfade"처럼 보였고(QA), 다음 달 값만 분리해 해결.
  - 이전 달(QA에서 자연스럽다고 한 기준점, 보정 없이 유지): 이전 장이 80° 들린 채 FastOutSlowIn으로 내려와 덮고(흐려짐 시작 0.45), 덮이는 아래 장에 그림자.
- 하단 `VisitCalendarBottomOrnament`의 폭 전체 가로선 제거(종이 밑변과 이중 경계로 사이드바 구획선처럼 보임), 양끝 `୨୧`만 유지. 월/연도 선택판 하단도 같이 바뀜(사용자 승인).
- 월/연도 선택 단계 전환(fade+scale)·선택판 세로 슬라이드·방문 데이터 읽기(`visitedDaysForMonth`)·카오모지·오늘 표시·햅틱·drawer 폭/색/닫기·뒤로가기 변경 없음. Room·migration·serialization·dependency·방문 기록 형식 변경 없음.

## 검증과 남은 상태

| 구분 | 현재 상태 | 근거 |
|---|---|---|
| 구현 | 완료 | |
| 로컬 JVM | 통과 903/903 (94 XML) | 신규 `VisitCalendarPaperPageStructureTest` 7건, `VisitCalendarTest` +3건 |
| assembleDebug / assembleDebugAndroidTest | 성공 | 최종 코드로 재실행 |
| emulator instrumentation | 미실행 | androidTest 변경 없음, 기존 미실행 7건 유지 |
| 실기기 QA | 완료 | 정적 형태(윤곽선 제거 후) 통과, 다음 달 넘김 보정 후 "좋아졌어", 이전 달·연타·오늘 복귀·선택 단계 전환·방문 표시 정상, 하단 가로선 제거 "좋아" |
| TEST-COVERAGE-MAP | 갱신 완료 | 893→903, 파일 92→93, 구조 152→159 |
| git diff --check / LF | 깨끗 / LF 유지 | |
| commit / push / CI | 미실행(사용자 승인 대기) | |

## 남은 위험

- 종이가 산출 규격보다 어둡고 섬유 점이 많아(최저 대비 약 4.7:1) 밝기가 낮은 기기·야외에서 날짜 가독성이 떨어질 수 있음 — 사용자 선택이라 유지.
- 상주 메모리: 달력 종이 약 6.3MB 추가(drawer 내용은 닫혀 있어도 composition에 있음). 메인 종이 6.3MB + 퀵 셀렉트 약 31MB와 합산.
- 넘김 중 ◀ ▶ 아주 빠른 연타는 방향이 섞여 보일 수 있음(QA 연타는 정상). 들어오는 달 방문 기록을 아직 못 읽었으면 넘긴 뒤 민트가 늦게 찍힐 수 있음(기존과 같은 구조).
- 가로 화면·작은 화면·다른 밀도 기기의 넘김 원근·종이 crop 미확인.

## 다음 후보(승인된 작업 아님)

- 이 변경의 commit·push·CI 확인(사용자 승인 필요)
- `PhotoStickerEdgeStyleInstrumentedTest` 7건 검증 전용 emulator 실행, 종이·퀵 셀렉트 PNG 메모리 최적화

---

# 이전 기록 — 89일차: 메인 갤러리 카드보드 종이 배경 + 불투명 시계 header

확인일: 2026-09-30. 수동 표준 모드(89일차 작업지시서). 새 기능 없이, 메인 갤러리의 구분선 아래 본문에만 사용자가 만든 종이 질감 타일을 깔고 시계·커피 header를 불투명하게 만들었어. 로컬 자동검증과 사용자 실기기 QA(이미지 교체 1회 후 "대만족", 이음매 선 없음·기존 기능 전부 정상)를 마쳤고, 작업지시서 27절에 따라 commit·push·CI 확인까지 진행해(실제 commit hash·CI는 완료보고·`git log`·GitHub Actions로 확인). **이 문서의 다음 후보는 실행 승인이 아니야.**

## 현재 상태 빠른 확인

- 브랜치: `feature/photo-sticker`, 시작 HEAD `e4045ab` "Record the quick select long-press removal as a product decision"(CI run `36549115333` 성공), origin `0/0`, 추적 파일 clean
- 커밋 대상: `ui/gallery/GalleryScreen.kt` 수정 / 새 파일 `res/drawable-nodpi/gallery_paper_tile.png`, `GalleryPaperBackgroundStructureTest.kt` / `GalleryMonthlyGridStructureTest.kt` 수정 / 이 HANDOFF·TEST-COVERAGE-MAP
- 보호 untracked `.codex-config.candidate.toml`, `.kotlin/` 보존

## 자산

- `app/src/main/res/drawable-nodpi/gallery_paper_tile.png` — 사용자가 생성형 이미지로 만든 seamless 타일, 수정 없이 사용. 1254×1254 PNG 8bit RGB(알파 없음, ICC 없음 → sRGB), 2,668,364 B, `caBX`(C2PA 출처 메타데이터 추정) 청크 포함.
- 실측(최종본): 평균 #EFE1CD(Hue 35°, 채도 14%), 밝기 표준편차 6.9/255, 156px 블록 평균 차 2.4, 내부 반복 없음, 좌우 이음매 연속. 위아래 이음매는 맨 아래 줄(224.5)과 맨 위 줄(229.9)이 전체 줄 중 가장 어둡고/밝은 1px 밝기 단차가 있었지만 실기기에서 선이 보이지 않음(QA 확인).
- 1차 이미지(표준편차 4.5, 평균 #F1E7D5)는 폰에서 거의 안 보여 사용자가 같은 파일명으로 교체함(1차는 커밋되지 않음).

## 기존 구조(바꾸기 전)

- `GalleryScreen` = `VisitCalendarDrawer` → `Box` → `Scaffold(containerColor = GalleryPaperWhite)`. 상태바는 `MainNavHost`의 `safeDrawingPadding`이 처리해 화면 밖.
- 기본 topBar `Column`에는 배경이 없고 제목 `Row`만 `GalleryPaperWhite` → **시계·커피 줄은 실제로 투명**했어. M3 Scaffold는 본문 다음에 topBar를 그리고, 월별 `LazyVerticalGrid`가 화면 전체 크기(contentPadding으로 header만큼 비움)라 위로 스크롤한 엽서가 시계 줄 뒤로 비치는 구조였어. 같은 색이라 눈에 안 띄었던 것.
- 월별·기억 밀도·검색 빈 상태·엽서 0장 화면이 각자 전체 화면 `GalleryPaperWhite`를 칠했어. 검색·선택 topBar는 Row 배경과 1dp 구분선이 이미 불투명.

## 앱에 달라진 점과 구조

- 기본 topBar `Column(modifier = Modifier.background(GalleryPaperWhite))` — header 전체 불투명. 스크롤한 엽서·글씨·그림자는 header 뒤로 가려짐(z-order로 해결, 별도 clip 없음). 구분선·시계·커피·김 animation은 그대로.
- `GalleryPaperBackground`(private composable): `ImageBitmap.imageResource` 1회 → `drawWithCache`에서 `ImageShader(Repeated, Repeated)` + `setLocalMatrix(setScale(s, s))`로 타일 한 장을 `GALLERY_PAPER_TILE_SIZE = 360.dp`로 같은 배율 축소 반복. 먼저 `GalleryPaperWhite`를 칠하고 타일을 `GALLERY_PAPER_TILE_ALPHA = 1f`로 겹침(0.5에서는 안 보여 QA 뒤 1로 올림). 늘림·crop 없음.
- 배치: pager `Box` 첫 자식으로 `padding(top = paddingValues.calculateTopPadding())` → 구분선 바로 아래부터, pager 밖이라 스크롤·보기 전환에 고정. 엽서 0장 빈 상태는 `matchParentSize`로 같은 composable 사용(두 곳은 서로 배타 분기라 동시에 한 레이어).
- 월별·기억 밀도·검색 빈 상태 페이지의 전체 배경 제거(카드·칩·월 헤더 자체 색은 유지).
- 양떼목장·쫑쫑컵(`SheepRanchStage`)은 사용자 결정으로 종이 없이 그대로. 퀵 셀렉트·흔들어서 한 장·drawer·popup·callback·navigation 변경 없음.
- Room·migration·serialization·dependency 변경 없음.

## 검증과 남은 상태

| 구분 | 현재 상태 | 근거 |
|---|---|---|
| 구현 | 완료 | |
| 로컬 JVM | 통과 893/893 (93 XML) | 신규 `GalleryPaperBackgroundStructureTest` 5건, `GalleryMonthlyGridStructureTest` 배경 개수 1→0 |
| assembleDebug / assembleDebugAndroidTest | 성공 | 최종 alpha 1f 코드로 재실행 |
| emulator instrumentation | 미실행 | androidTest 변경 없음, 이 셸에 adb 명령 없음, 기존 미실행 7건 유지 |
| 실기기 QA | 완료 | 질감 보임·대만족, 가로 이음매 선 없음, header 가림·검색·다중 선택·퀵 셀렉트·흔들어서 한 장·연못 정상 |
| TEST-COVERAGE-MAP | 갱신 완료 | 888→893, 파일 91→92, 구조 147→152 |
| git diff --check / LF | 깨끗 / LF 유지 | |
| commit / push / CI | 작업지시서 27절에 따라 진행 | 결과는 완료보고·`git log`·GitHub Actions |

## 남은 위험

- 종이 타일 상주 메모리 약 6.3MB(1254²×4). 퀵 셀렉트 손 5장 약 31MB와 합쳐 저사양 기기 부담 가능 — 문제 시 축소 디코드가 후보.
- 위아래 이음매 1px 밝기 단차: 시험한 기기에서는 안 보였지만 다른 밀도·밝기 설정 기기에서는 미확인.
- 가로 화면·태블릿·아주 작은 화면의 종이 모습 미확인(타일 반복이라 늘림은 없음).
- 연못 파문이 종이 위에서 그려지는 모습은 QA에서 정상이라고 했지만 세부 미감은 따로 보지 않았어.

## 다음 후보(승인된 작업 아님)

- 90일차: 사이드바 방문 달력 종이 질감 + 이전/다음 달 이동 시 달력 한 장이 넘어가는 페이지 물성(월별↔연도별 전환 slide는 유지 예정)
- `PhotoStickerEdgeStyleInstrumentedTest` 7건 검증 전용 emulator 실행, 퀵 셀렉트 PNG 메모리 최적화

---

# 이전 기록 — 88일차: 갤러리 퀵 셀렉트 미감 정비(신문 오림 손 부채)

확인일: 2026-09-29. 수동 표준 모드(88일차 작업지시서). 기능은 더하거나 빼지 않고, 갤러리 우측 하단 + 클러스터의 표현만 사용자가 준비한 신문 오림 손 5장이 부채처럼 펼쳐지며 기능을 내미는 모습으로 바꿨어. 로컬 자동검증과 사용자 실기기 QA 2회(1차 보정 요청 → 2차 통과)를 마쳤고, 작업지시서 34절에 따라 commit·push·CI 확인까지 진행해(실제 commit hash·CI는 완료보고·`git log`·GitHub Actions로 확인). **이 문서의 다음 후보는 실행 승인이 아니야.**

## 현재 상태 빠른 확인

- 브랜치: `feature/photo-sticker`, 시작 HEAD `6621e12` "Let cutout stickers reach the postcard edge by their visible part"(CI run `36400626851` 성공), origin `0/0`
- 커밋 대상: `ui/gallery/GalleryScreen.kt` 수정 / 새 파일 `ui/gallery/GalleryQuickSelectFan.kt`, `GalleryQuickSelectFanTest.kt`, 손 PNG 5장 / `GalleryViewSelectionStructureTest.kt`, `AppIntroVisitPostmarkStructureTest.kt` 수정 / 이 HANDOFF·TEST-COVERAGE-MAP
- 보호 untracked `.codex-config.candidate.toml`, `.kotlin/` 보존

## 기존 퀵 셀렉트 구조(바꾸기 전)

- `GalleryScreen.kt`의 `GalleryFabCluster`: 오른쪽 아래 + 버튼 → 큰 원 3개(카메라·미래 우체통·"특별한 갤러리" 묶음 토글) + 작은 원 3개(연못·양떼목장·쫑쫑컵), 실행 버튼 5 + 묶음 토글 1 = 6개. 68일차 롱프레스 드래그 바로 실행, 탭/드래그 공용 `dispatchDragTarget`.
- 실행: 카메라 → `navigate("camera")`, 미래 우체통 → `navigate("futureMailbox")`, 놀이 3종 → `onPlayModeSelected`(같은 모드 재선택 시 NONE, 선택 해제·메뉴 닫힘).
- 노출: 다중 선택 중에만 숨김(`visible = !selectionMode`). 검색·놀이 모드 중에는 보임(놀이 모드 출구). 방문 달력 drawer 아래, 흔들어서 한 장 overlay 아래. 뒤로가기(`BackHandler(enabled = fabMenuExpanded)`)·20% 딤 바깥 탭으로 닫힘. 흔들기 인식 시 강제로 닫힘.

## 앱에 달라진 점

- 닫힌 상태: 오른쪽 아래 끝에 손끝·블록 일부만 삐져나온 작은 손 묶음(0.8배, 손끼리 1.2°씩 어긋남). 그 자리 60×64dp가 손잡이(탭 = 열기/닫기, 접근성 "바로가기 열기/닫기").
- 열기: 묶음째 쑤욱(130ms) → 아래로 5° 젖힘(60ms) → 촤라락 부채(170ms, 손별 약 14ms 어긋남). 닫기는 역방향(모임 120ms → 빠짐 110ms). 도중 반대 요청은 그 자리에서 방향만 바꿔.
- 손 매핑(아래→위): 카메라 손 = 카메라, 편지 손 = 미래 우체통, 강물 손 = 엽서의 연못, 양 손 = 양떼목장, 체커 손 = 엽서 쫑쫑컵. 기능 callback·navigation·노출 조건·뒤로가기·바깥 탭(딤)은 그대로.
- 켜져 있는 놀이 모드의 손은 블록 테두리에 옅은 금색(SunsetGold) 선. 누르면 0.96배 짧은 눌림 + 확정 진동(22ms/160), 손잡이 탭은 가벼운 진동(10ms/90).
- **사용자 승인으로 빠진 것:** "특별한 갤러리" 묶음 단계(다섯 손이 한 단계), 68일차 롱프레스 드래그 바로 실행과 그 진동, 옛 원형 버튼·선택 링·물방울 pulse. 닫힌 위치는 오른쪽 아래 유지(권장안 승인). 롱프레스 드래그는 사용자가 불필요하다고 봐서 애초에 지시하지 않은 것으로, 완료 뒤 사용자 요청으로 [DECISIONS](DECISIONS.md) 2026-09-29 항목에 제품 결정으로 기록함(복원 대상 아님).
- 저장 데이터·Room·migration·serialization·dependency 변경 없음.

## 자산

- `app/src/main/res/drawable-nodpi/quick_select_{camera,letter,sheep,checker,river}_hand.png` — 사용자 제공 원본 그대로(crop·보정 없음). 모두 1254×1254 32bpp ARGB 투명 PNG, 손목은 오른쪽 가장자리에서 들어옴(우측 가장자리 불투명 행: camera 631~909, letter 696~992, sheep 619~920, checker 617~933, river 670~929).
- 블록 경계(원본 px, 눈으로 실측): camera 243,405–692,718 / letter 113,432–590,750 / river 243,403–692,713 / sheep 280,377–723,722 / checker 162,413–653,725. `GalleryQuickSelectItem`에 상수로 둠.
- 기존 손 오버레이와 같은 `ImageBitmap.imageResource` + `FilterQuality.Medium`(원본 해상도).

## 구조와 결정

- `GalleryQuickSelectFan.kt`(순수): `GalleryQuickSelectPhase`(CLOSED/OPENING/OPEN/CLOSING, `onRequest`·`onAnimationFinished`·`onSelect`), `GalleryQuickSelectItem`(슬롯·블록 좌표), 부채 geometry.
- 부채: 화면 오른쪽 밖 가상 pivot 하나. 각 손은 블록 중심이 pivot에서 반지름 440dp 위에 오고 손 가로축이 반지름과 나란하게 같은 각도로 돈다(`graphicsLayer` translation + 블록 중심 transformOrigin + rotationZ). 이웃 각도 9°(작은 화면은 7.6°까지 clamp) → 슬롯 각도 −18°/−9°/0°/+9°/+18°, 이웃 블록 중심 간격 약 69dp. 가운데 손 블록 중심 = 오른쪽 끝에서 92dp, 맨 아래 블록 중심 = 바닥에서 64dp. 손 표시 크기 180dp.
- 닫힌 묶음: 전부 맨 아래 슬롯 각도 근처, 반지름 −72dp(오른쪽으로 물러남), 0.8배, 닫힌 자리만 24dp 더 아래(`quickSelectAnimatedBlockCenter`).
- 겹침 순서: 위 손부터 그려 아래 손이 위 손의 손바닥을 덮음(블록은 안 가림). 터치 영역은 블록 + 좌우 6dp, 높이 48dp(이웃 손과 겹치지 않는 한계 `r_in·tan(Δ/2)`로 제한). 회전된 layer 안이라 터치 판정도 회전을 따라감. 손잡이는 손들보다 먼저 둬 겹치는 곳은 손이 입력을 받음.
- 입력 보호: 기능은 OPEN에서만 실행, 탭 즉시 CLOSING으로 넘어가 연타해도 callback 1회. CLOSED에서는 손 터치 영역·접근성 노드 자체가 없음. 열기/닫기 연타는 같은 방향이면 재시작하지 않음.
- 연출 값(`Animatable` 3개: slide·tilt·spread)은 `graphicsLayer` 안에서만 읽음.

## 실기기 QA 결과

- 1차: 기능·닫기·연타·속도 정상. 요청 = "닫힌 손잡이 조금 더 아래", "손 사이 간격이 빡빡하고 겹치는 부분이 어색" → 반지름 400→440dp, 이웃 각도 8→9°(블록 간격 약 56→69dp, 기울기 ±16→±18°), 닫힌 자리만 24dp 하강.
- 2차: 손잡이 위치·간격·기능 전부 "좋아/전부 정상".

## 검증과 남은 상태

| 구분 | 현재 상태 | 근거 |
|---|---|---|
| 구현 | 완료 | |
| 로컬 JVM | 통과 888/888 (92 XML) | 신규 `GalleryQuickSelectFanTest` 14건, 구조 테스트 12→11 |
| assembleDebug / assembleDebugAndroidTest | 성공 | |
| emulator instrumentation | 미실행 | androidTest 변경 없음, 연결된 emulator 없음(`adb devices -l` 빈 목록), 기존 미실행 7건 유지 |
| 실기기 QA | 완료(2차 통과) | 위 결과 |
| TEST-COVERAGE-MAP | 갱신 완료 | 875→888, 파일 90→91, 구조 148→147 |
| Room / migration / serialization / dependency | 변경 없음 | |
| commit / push / CI | 작업지시서 34절에 따라 진행 | 결과는 완료보고·`git log`·GitHub Actions |

## 남은 위험

- 손 PNG 5장을 원본 해상도로 상주 로드(장당 약 6.3MB, 합 약 31MB). 저사양 기기 메모리 압박 가능성 — 문제 시 표시 크기에 맞춘 축소 디코드가 후보(질감 손실 확인 필요).
- 블록 좌표는 눈 실측이라 수 px 오차 가능(터치 영역·금색 테두리 위치). QA에서 문제는 없었어.
- 롱프레스 드래그 바로 실행을 쓰던 사용 습관은 사라짐(승인된 제거).
- 가로 화면·아주 작은 화면(높이 약 400dp 미만)에서는 각도가 7.6°까지만 줄어 맨 위 손이 잘릴 수 있어(실기기 미확인).

## 다음 후보(승인된 작업 아님)

- 퀵 셀렉트 미감 추가 보정(사용자 요청 시)
- `PhotoStickerEdgeStyleInstrumentedTest` 7건 검증 전용 emulator 실행
- 사진 복사 중 고아 파일, 기본 모양 사진 스티커 회전 문제(88일차 범위 밖으로 유지)

---

# 이전 기록 — 87일차 후속: 누끼 스티커 이동 경계 수정

확인일: 2026-09-28. 수동 표준 모드. 마스킹테이프 쓸어 붙이기(`b9cd53b`, CI run `36398477330` 성공)를 마감한 직후 사용자가 제보한 버그를 고쳤어: "스티커 배경 제거 후 크기를 조절하니 원본 사진 크기가 테두리처럼 작용해서 원하는 위치까지 이동 못 함". 사용자 선택은 "보이는 부분 기준". 로컬 자동검증과 사용자 실기기 QA를 마쳤고, 사용자 요청("커밋하고 푸시해줘")으로 commit·push해(실제 commit hash·CI는 `git log`·GitHub Actions로 확인). **이 문서의 다음 후보는 실행 승인이 아니야.**

## 현재 상태 빠른 확인

- 브랜치: `feature/photo-sticker`, 시작 HEAD `b9cd53b` "Place masking tapes with a pressing hand sweep", origin `0/0`
- 커밋 대상: `DetailScreen.kt`, `DetailViewModel.kt`, `PhotoStickerPlaceInteraction.kt`, `utils/PostcardImageExporter.kt` 수정 / 새 파일 `PhotoStickerCutoutBounds.kt`, `PhotoStickerCutoutBoundsTest.kt` / 이 HANDOFF·TEST-COVERAGE-MAP
- 보호 untracked `.codex-config.candidate.toml`, `.kotlin/` 보존

## 원인

사진 스티커는 늘 정사각형 칸(`STICKER_BASE_SIZE × scale`) 안에 그려지고, 누끼는 그 칸 안에 Fit으로 놓인 투명 PNG야. 끌기·크기·조준·저장된 자리 재보정·저장본(exporter)이 모두 `clampStickerOffset`(칸 전체가 엽서 안)을 써서, 투명 여백이 먼저 엽서 가장자리에 걸려 보이는 부분을 가장자리까지 옮길 수 없었어. 키울수록 칸이 커져 더 심해져.

## 앱에 달라진 점

- 누끼 스티커는 보이는 부분(사람·물건)의 테두리가 엽서 가장자리에 닿을 때까지 옮길 수 있어. 투명 여백은 엽서 밖으로 나가고(엽서 경계에서 잘려 안 보임), 보이는 부분은 잘리지 않아. 끌기·두 손가락 확대/회전·크기 핸들·회전 모드/핸들·조준 미리보기 모두 같은 규칙이야.
- 기본 모양(누끼 아닌) 스티커는 예전과 똑같이 칸 전체가 엽서 안.
- 저장·공유 이미지도 화면과 같은 자리에 그려(누끼 칸이 캔버스 밖으로 나가도 당기지 않음). 저장 형식·Room은 그대로 — offset이 음수이거나 엽서보다 클 수 있게 됐을 뿐 같은 필드야.

## 구조와 결정

- 새 파일 `PhotoStickerCutoutBounds.kt`: `cutoutStickerVisibleExtent`(불투명 표본점을 뒤집기→회전해 중심 기준 보이는 범위, 표본 칸 반 대각선만큼 여유), `clampPhotoStickerOffset`(기본 = `clampStickerOffset`, 누끼+표본점 = 보이는 부분만 엽서 안, 누끼+표본점 없음 = 느슨한 규칙: 칸 중심이 엽서에서 한 변의 0.75배 이상 벗어나지 않게).
- 두 규칙의 역할: **정확한 규칙은 사용자 제스처(끌기·크기·회전·조준)에서만**, **느슨한 규칙은 저장된 자리 재보정 LaunchedEffect와 exporter에서** 써. 보이는 부분은 늘 회전한 칸 안(중심에서 한 변의 약 0.72배 이내)이라 정확한 규칙으로 놓은 자리는 느슨한 규칙에서 절대 당겨지지 않아(테스트로 고정) → 표본점을 줄여 읽은 결과가 조금 달라도 다시 열 때 스티커가 움직이지 않고, 화면 = 저장본이야.
- 표본점: 조준 중 배경제거 결과는 이미 계산한 값을 붙일 때 `rememberStickerCutoutSilhouette`로 넘겨. 그 밖의 누끼(기존 `배경제거` 버튼, 다시 연 엽서)는 `loadStickerCutoutSilhouette`가 그림을 긴 변 512px 이하로 줄여 읽어 계산해(uri당 한 번, 읽기만, 실패 = 빈 목록 → 느슨한 규칙). 화면 전용 메모리 값이라 저장하지 않아.
- 조준: `clampPhotoStickerAimCenter`에 누끼 표본점·각도를 넘기면 같은 규칙. `원본복원` 토글 때 칸 기준으로 다시 가둬(`toggleAimBackground(postcardSize, base)`, 기본값이면 예전 동작).
- 두 손가락 확대·회전 중(`Move` 모드 멀티터치)에는 예전처럼 offset을 그대로 두되, 누끼만 새 크기·각도로 정확한 규칙을 적용해.
- exporter: `createStickerOverlayForExport`는 누끼일 때 느슨한 규칙과 정규화 범위 -1~2, `PostcardImageExporter.drawStickerOverlay`는 누끼일 때 칸을 캔버스 안으로 당기지 않아.

## 검증과 남은 상태

| 구분 | 현재 상태 | 근거 |
|---|---|---|
| 구현 | 완료 | |
| 로컬 JVM | 통과 875/875 (91 XML) | 신규 `PhotoStickerCutoutBoundsTest` 9건 |
| assembleDebug | 성공 | |
| emulator instrumentation | 미실행 | androidTest 변경 없음, 기존 미실행 7건 유지 |
| 실기기 QA | 완료 — 사용자가 "QA 완료" 보고, 보정 요청 없음(항목별 세부 결과는 받지 않음) | 아래 체크리스트 |
| TEST-COVERAGE-MAP | 갱신 완료 | 866→875, 파일 89→90 |
| Room / migration / serialization / dependency | 변경 없음 | |
| commit / push / CI | 사용자 요청으로 진행 | 결과는 완료보고·`git log`·GitHub Actions에서 확인 |

## 실기기 QA 체크리스트 (누끼 스티커 경계 — 사용자 QA 완료, 기록용)

1. 스티커를 붙이고 `배경제거` → 크게 키운 뒤 끌어서, 보이는 부분이 엽서 네 가장자리에 딱 닿을 때까지 가는지(투명 여백 때문에 멈추지 않는지), 보이는 부분이 잘리지 않는지
2. 누끼 스티커를 돌리거나(회전 모드·핸들·두 손가락) 뒤집은 뒤에도 가장자리까지 가고 잘리지 않는지
3. 조준 중 `배경제거` 후 가장자리로 조준 → 붙이기 → 조준한 자리 그대로인지, `원본복원`하면 칸이 엽서 안으로 들어오는지
4. 엽서를 나갔다 다시 열어도 가장자리에 붙인 누끼 스티커가 그 자리 그대로인지
5. 저장·공유 이미지에서 가장자리 누끼 스티커가 화면과 같은 자리에 있는지
6. 기본 모양 스티커(폴라로이드 등 포함)는 예전처럼 칸 전체가 엽서 안에서 멈추는지

## 남은 위험

- 누끼 스티커를 가장자리에 붙인 뒤 `원본복원`하면 칸 전체가 보이므로 재보정 규칙이 칸을 엽서 안으로 당겨(자리 이동). 의도된 동작이지만 QA에서 어색한지 확인 필요.
- 표본점은 48×48 격자라 보이는 테두리와 엽서 가장자리 사이에 최대 한 변의 약 1.5% 틈이 남을 수 있어(잘리지 않는 쪽을 택함).
- 표본점을 읽기 전 아주 짧은 순간 끌면 느슨한 규칙이 적용돼 보이는 부분이 엽서 밖으로 나갈 수 있어(읽기가 끝난 뒤 다시 끌면 맞음).
- exporter의 캔버스 밖 그리기는 JVM 테스트로 검사하지 못했어(`Uri` 필요) — QA 5번.

---

# 이전 기록 — 87일차 후속: 마스킹테이프 쓸어 붙이기

확인일: 2026-09-28. 수동 표준 모드. 87일차 작업지시서의 선택 목표였던 마스킹테이프 밀착 연출을 사용자 선택("조준 후 붙이기", "밀착 효과 살짝 넣기")으로 구현했어. 첫 QA 전 사용자 요청으로 "추가하면 세부 편집창이 바로 뜨고, 조준 중 `취소 | 편집 | 붙이기`" 흐름을 더했어(사용자 선택: 팝업 + 하단 편집 버튼). 로컬 자동검증과 사용자 실기기 QA를 마쳤고, 사용자 요청("커밋하고 푸시해줘")으로 commit·push해(실제 commit hash·CI는 `git log`·GitHub Actions로 확인). **이 문서의 다음 후보는 실행 승인이 아니야.**

## 현재 상태 빠른 확인

- 브랜치: `feature/photo-sticker`, HEAD `ec66fce` "Place label and text stickers with the tweezer hand"(CI run `36394271108` 성공), origin `0/0`
- 커밋 대상: `DetailScreen.kt`, `DetailViewModel.kt`, `MaskingTapeDetailScreen.kt` 수정 / 새 파일 `MaskingTapePlaceInteraction.kt`, `MaskingTapePlaceSessionTest.kt`, 이제 쓰는 자산 `tape_press_hand.png` / 이 HANDOFF·TEST-COVERAGE-MAP
- 보호 untracked `.codex-config.candidate.toml`, `.kotlin/` 보존

## 앱에 달라진 점

- 테이프 `+ 추가`(기본 디자인·커스텀·사진 세 방식 모두)에서 고르면 바로 붙지 않고, 붙인 테이프 `편집`과 같은 세부 편집창(가장자리·길이·굵기·회전, 창 안 미리보기가 즉시 바뀜)이 곧바로 떠. `저장`하면 엽서 위 +와 반투명 미리보기에 그 모양·길이·각도가 반영되고, `취소`는 값만 버려(추가는 계속). 탭·드래그로 자리, 두 손가락으로도 각도를 바꿀 수 있어. 패널은 안내 한 줄과 `취소 | 편집 | 붙이기`만 보여 — `편집`은 창을 다시 열고(현재 조준 각도에서 시작), `취소`는 추가 자체를 취소해.
- `붙이기` → 신문 오림 손이 화면 아래에서 올라와 테이프 한쪽 끝에 손가락을 대고(이 순간 실제 테이프 생성·"톡" 진동), 테이프 긴 축을 따라 반대쪽 끝까지 한 번 쓸고 빠져. 왕복·문지르기·흔들림·반동 없음.
- 밀착 연출: 손가락이 닿은 뒤 손 앞쪽(아직 안 눌린 부분)만 종이색 막(32%)으로 살짝 옅게 덮이고, 손이 지나간 자리부터 제 색이 돼. 쓸기가 끝나면 60ms에 걸쳐 사라져. 연출 overlay 안에서만 그리므로 저장·공유 이미지와 무관해.
- 추가 1번 = undo 1건, 붙인 뒤 선택 상태. 저장 형식·Room·serialization은 그대로(기존 offset·rotationDegrees만 채움). 복제·편집·삭제·끌기는 그대로.

## 구조와 결정

- 새 파일 `MaskingTapePlaceInteraction.kt`: `MaskingTapePlaceSession`(Idle→Aiming→Placing(placed)→Idle, 초안을 돌려주는 `startAiming`/`cancelAiming`/`abandon`, 편집창 값을 받는 `editAim` — 범위 제한 후 새 크기로 자리 재보정), 순수 계산 `maskingTapeSweep`·`maskingTapeUnpressedRange`·`maskingTapeSizePx`, `MaskingTapeAimLayer`, `MaskingTapePressHandOverlay`. 조준 +·진동은 스티커 것(`StickerPlaceCrosshair`·`vibratePhotoStickerContact`)을 그대로 써.
- 좌표: 조준 중심 = 엽서 미리보기 좌상단 기준 px, 붙인 테이프 끌기와 같은 `clampStickerOffset` 규칙(회전 전 사각형이 엽서 안)으로 가둬서 조준 = 착지. 크기는 붙인 테이프 Box와 같은 `132dp×scale×lengthScale`, `40dp×scale×thicknessScale`을 `roundToPx`. 이를 위해 `MASKING_TAPE_BASE_WIDTH/HEIGHT`를 private → internal로만 바꿨어(값 그대로).
- 쓸기 경로: 긴 축 방향 = 테이프 각도의 `(cos, sin)`(화면 가로 아님). 손이 뒤집히지 않도록 각도를 (-90°, 90°]로 접어서 늘 대체로 왼쪽→오른쪽(세로면 위→아래)으로 쓸고, 손 이미지도 그 각도만큼 돌려. 양 끝에서 테이프 굵기의 절반만큼 안쪽이 시작·끝점(짧으면 중심으로 모임).
- 손 anchor: `tape_press_hand.png`(1254×1254) 손가락 부분(y 90~500) 불투명 영역 가운데 약 (500, 325) → `MASKING_TAPE_HAND_ANCHOR_X/Y = 0.399/0.259`, 손 크기 260dp. 진입 320 → 누름 60 → 쓸기(길이 dp×2.6ms, 360~760ms, FastOutSlowIn) → 뗌 60 → 퇴장 220ms. 진입·퇴장 모양(아래에서 원근 +12%, 기울기 4°)은 핀셋 손과 같아.
- 사진 테이프: `addPhotoMaskingTape` → `importMaskingTapePhoto`(복사만, 콜백) + `addPlacedMaskingTape`. 예전에는 복사 전에 undo를 기록해 실패해도 빈 undo가 남았는데 이제 실제 추가 때만 생겨. 조준하다 버린 사진(취소·교체·화면 이탈)은 기존 `deleteMaskingTapePhotoIfUnreferenced`(현재 테이프·undo/redo가 참조하면 남김)로 정리해. 복사를 기다리는 사이 조준할 수 없게 되면(탭 이동·크게보기·뒷면·엽서 크기 미측정) 예전처럼 가운데에 바로 붙여.
- 조준 편집창: 기존 private `MaskingTapeEditDialog`를 그대로 재사용(패널 안에서 새 조준 id가 생기면 자동으로 열림). 새 dialog·새 slider는 만들지 않았어.
- 입력 잠금·취소: overlay가 모든 pointer 소비, 패널 `enabled && !isPlacing`, 조준 중 undo/redo 비활성. 테이프 탭 이탈·크게보기·뒷면이면 조준 취소, 뒤로가기는 조준만 취소하고 손 연출 중엔 흘려보냄.

## 검증과 남은 상태

| 구분 | 현재 상태 | 근거 |
|---|---|---|
| 구현 | 완료 | |
| 로컬 JVM | 통과 866/866 (90 XML) | 신규 `MaskingTapePlaceSessionTest` 16건 |
| assembleDebug / assembleDebugAndroidTest | 성공 | |
| emulator instrumentation | 미실행 | androidTest 변경 없음, `PhotoStickerEdgeStyleInstrumentedTest` 7건은 여전히 미실행 |
| 실기기 QA | 완료 — 사용자가 "QA 완료" 보고, 보정 요청 없음(항목별 세부 결과는 받지 않음) | 아래 체크리스트 |
| TEST-COVERAGE-MAP | 갱신 완료 | 850→866, 파일 88→89 |
| Room / migration / serialization / dependency | 변경 없음 | |
| commit / push / CI | 사용자 요청으로 진행 | 결과는 완료보고·`git log`·GitHub Actions에서 확인 |

## 실기기 QA 체크리스트 (마스킹테이프 — 사용자 QA 완료, 기록용)

1. 기본 디자인·커스텀·사진 테이프 각각 `+ 추가` → 세부 편집창이 바로 뜨는지, `저장` 후 엽서 위 미리보기에 길이·굵기·각도·가장자리가 반영되는지(`취소`면 기본값 그대로 조준), 탭·드래그·두 손가락 회전, 하단 `취소 | 편집 | 붙이기`와 `편집`으로 다시 열기(돌린 각도에서 시작)가 되는지
2. 붙이기: 손가락이 테이프 끝에 닿는 순간 테이프가 생기고 "톡" 진동, 손이 긴 축을 따라 한 번만 쓸고 빠지는지(돌린 테이프도 축을 따라가는지), 조준한 자리·각도에 어긋남 없이 붙는지
3. 밀착 막이 "살짝"으로 보이는지(너무 진하거나 안 보이지 않는지), 손 크기·손가락 닿는 위치·쓸기 속도가 어색하지 않은지
4. undo 한 번에 방금 테이프만 사라지고 redo로 돌아오는지, 조준 중 취소·뒤로가기·탭 이동 시 생성 안 되는지
5. 사진 테이프 조준을 취소한 뒤에도 다른 사진 테이프·복제·저장이 정상인지
6. 스티커 붙이기·도장 회귀 없음

## 남은 위험

- 밀착 막은 화면 최상단 overlay에 그려서, 테이프 위에 겹친 스티커·도장이 있으면 쓸기 동안(최대 약 0.8초) 그 부분도 살짝 옅게 덮여 보일 수 있어.
- 조준 미리보기는 스티커 조준처럼 맨 위에 보이지만, 붙은 테이프는 원래 순서대로 스티커 아래에 그려져.
- 사진 테이프 복사가 끝나기 전에 화면 자체를 떠나면, 늦게 온 콜백이 사라진 화면의 조준을 시작해 그 복사본이 고아 파일로 남을 수 있어(사진 스티커와 같은 위험, 읽기 전용 `OrphanFileDiagnostics` 대상).
- 손 anchor·크기·쓸기 속도는 이미지 측정값이라 실기기 QA로 보정할 수 있어.

---

# 이전 기록 — 87일차 후속: 라벨·텍스트 스티커 핀셋 붙이기

확인일: 2026-09-28. 수동 표준 모드. 사진 스티커 핀셋 붙이기(`c8a2cf5`, CI run `36392041882` 성공)에 이어, 사용자가 고른 순서대로 라벨 스티커와 텍스트 스티커에 같은 조준·핀셋 붙이기 문법을 옮겼어(텍스트는 처음에 조준만 넣었다가 사용자 요청으로 핀셋 손을 추가). 로컬 자동검증과 사용자 실기기 QA를 마쳤고, 사용자 요청으로 commit·push해(실제 commit hash·CI는 `git log`·GitHub Actions로 확인). **이 문서의 다음 후보는 실행 승인이 아니야.**

## 현재 상태 빠른 확인

- 브랜치: `feature/photo-sticker`, HEAD `c8a2cf5` "Place photo stickers with a tweezer hand interaction", origin `0/0`
- 작업트리(미커밋): `DetailScreen.kt`, `LabelStickerDetailScreen.kt`, `TextStickerDetailScreen.kt`, `PhotoStickerPlaceInteraction.kt` 수정 / 새 파일 `LabelStickerPlaceInteraction.kt`, `TextStickerPlaceInteraction.kt`, `LabelStickerPlaceSessionTest.kt`, `TextStickerPlaceSessionTest.kt` / 이 HANDOFF·TEST-COVERAGE-MAP
- 보호 untracked `.codex-config.candidate.toml`, `.kotlin/` 보존. `tape_press_hand.png`는 미사용이라 여전히 untracked

## 앱에 달라진 점

- **라벨 스티커**: 문구·테이프를 고르고 확인하면 바로 붙지 않고 엽서 위 +와 반투명 미리보기로 자리·각도를 정해(붙인 라벨 편집처럼 크기 조절은 없음). `취소 | 붙이기` → 사진 스티커와 같은 핀셋 손이 라벨을 집어 와 톡 놓아. 핀셋은 회전한 라벨에서 화면 아래를 향한 변의 가운데를 물어.
- **텍스트 스티커**: 같은 조준(자리·크기 0.5~3배·각도)과 `취소 | 붙이기` → 핀셋 손이 외곽선 있는 글자 스티커를 집어 와 톡 놓아. 핀셋은 회전한 글자 영역(측정한 사각형)에서 화면 아래를 향한 변의 가운데를 물어 — 글자 모양이 아니라 사각형 기준이라 글자 사이 빈 곳을 무는 것처럼 보일 수 있어(QA로 판단).
- 둘 다 추가 1번 = undo 1건, 붙인 뒤 선택 상태. 저장 형식·Room은 그대로(기존 offset·scale·rotationDegrees만 채움).

## 구조와 결정

- 공용화한 최소 조각(`PhotoStickerPlaceInteraction.kt`): `clampStickerAimCenter`(직사각형판 조준 가두기), `rectStickerGripOffset`, `StickerPlaceCrosshair`, `StickerTweezerHandOverlay`(들고 갈 그림과 집는 자리만 받는 핀셋 손). 사진 스티커는 기존 동작 그대로 이 조각을 쓰도록 나눴어(상수·타이밍 변경 없음).
- 라벨: `LabelStickerPlaceSession`(Idle→Aiming→Placing(placed)→Idle). 크기는 `LabelStickerContent`와 같은 `LabelStickerRenderer`로 계산(`labelStickerSizePx`)해 조준 = 착지. 파일이 없어 정리할 것도 없어.
- 텍스트: `TextStickerPlaceSession`(Idle→Aiming→Placing(placed)→Idle). 크기는 글자 모양 측정이라 미리보기가 `onSizeChanged`로 잰 실제 크기를 쓰고, `붙이기` 때 마지막 크기로 자리를 한 번 더 가둬 고정해서 손 목표 = 착지야. 핀셋 손·집는 자리 계산은 라벨과 같은 `StickerTweezerHandOverlay`·`rectStickerGripOffset`.
- 조준 자동 취소: 각 하위 탭 이탈·크게보기·뒷면. 뒤로가기는 조준 취소, 손 연출 중엔 흘려보냄. 손 연출 중 각 패널 비활성. 엽서 크기를 아직 모르면 예전처럼 가운데에 바로 붙여.

## 검증과 남은 상태

| 구분 | 현재 상태 | 근거 |
|---|---|---|
| 구현 | 라벨·텍스트 완료 | |
| 로컬 JVM | 통과 850/850 (89 XML) | 신규 라벨 10건·텍스트 7건 |
| assembleDebug / assembleDebugAndroidTest | 성공 | |
| emulator instrumentation | 미실행 | 연결 기기·emulator 없음(앞 확인 기준) |
| 실기기 QA | 완료 — 사용자가 "QA 완료" 보고, 보정 요청 없음(항목별 세부 결과는 받지 않음) | 아래 체크리스트 |
| TEST-COVERAGE-MAP | 갱신 완료 | 833→850, 파일 86→88 |
| Room / migration / serialization / dependency | 변경 없음 | |
| commit / push / CI | 사용자 요청("커밋하고 푸시해줘")으로 진행 | 결과는 완료보고·`git log`·GitHub Actions에서 확인 |

## 실기기 QA 체크리스트 (라벨·텍스트 — 사용자 QA 완료, 기록용)

1. 라벨 추가 → 조준 미리보기가 실제 라벨과 같은 모양·크기로 가운데에 뜨고, 탭·드래그·두 손가락 회전이 되는지(크기는 안 바뀜)
2. 라벨 붙이기: 핀셋이 라벨 아래 변(많이 돌리면 옆 변)을 문 것처럼 보이는지, 도착 순간 어긋남 없이 조준한 자리·각도에 놓이는지, "톡" 진동
3. 텍스트 추가 → 조준 미리보기에서 자리·크기·각도 조절, 붙이기 → 핀셋이 글자 스티커를 자연스럽게 무는지(글자 사이 빈 곳을 무는 것처럼 보이지 않는지), 조준한 자리에 놓이는지(엽서 가장자리에서 키운 뒤 붙여도 밖으로 안 나가는지)
4. 라벨·텍스트 각각 undo 한 번에 방금 것만 사라지고 redo로 돌아오는지, 조준 중 취소·뒤로가기·탭 이동 시 생성 안 되는지
5. 사진 스티커 붙이기·도장·흔들기 회귀 없음

## 남은 위험

- 텍스트 미리보기는 첫 프레임에 크기를 아직 몰라 아주 잠깐 가운데 기준이 어긋나 보일 수 있어(측정 직후 바로 맞음).
- 라벨 크기 계산은 화면 `LabelStickerContent`와 같은 렌더러 함수지만 px→dp→px 반올림으로 1px 차이가 날 수 있어.
- 마스킹 테이프 밀착 연출은 여전히 미착수(별도 승인 필요).

---

# 이전 기록 — 87일차 꾸미기 손 인터랙션(사진 스티커 핀셋 붙이기)

확인일: 2026-09-28. 수동 표준 모드(공용 작업판 비활성). 87일차 작업지시서의 필수 목표인 사진 스티커 핀셋 붙이기(조준 중 배경제거 포함)를 구현하고 로컬 자동검증과 사용자 실기기 QA까지 마쳤어. commit·push는 작업지시서 40·41절의 마감 절차로 수행해(실제 commit hash는 `git log`로 확인). 선택 목표인 마스킹 테이프 밀착 연출은 미착수 — 사용자가 다음 순서로 "사진 스티커 QA → 라벨 스티커 핀셋 붙이기 → 텍스트 스티커(조준만)"를 골랐어. **이 문서의 다음 후보는 실행 승인이 아니야.**

## 현재 상태 빠른 확인

- 브랜치: `feature/photo-sticker`
- 시작 HEAD: `dac9688` "Record final workflow closeout state", origin ahead·behind `0/0`, tracked clean
- 현재 작업트리: 아래 변경 파일이 **미커밋**. 보호 untracked `.codex-config.candidate.toml`, `.kotlin/` 보존
- 자산: 사용자가 넣은 `app/src/main/res/drawable-nodpi/sticker_tweezer_hand.png`, `tape_press_hand.png` (둘 다 1254×1254 RGBA PNG, 투명 배경). 첫 조사 때는 둘 다 없어서 자산 게이트 D로 조사만 하고, 사용자가 추가한 뒤 게이트 A로 진행했어.

## 앱에 달라진 점

- 사진 스티커를 갤러리·카메라·파일에서 고르면 바로 붙지 않고, 엽서 위 십자(+)와 반투명 미리보기로 자리·크기(0.5~2.5배)·각도를 먼저 정해. 패널은 안내 한 줄과 `취소 | 배경제거 | 붙이기`만 보여 줘(도장 찍기 조준과 같은 문법).
- 사용자 QA 첫 피드백("미리보기에 배경 제거가 안 돼서 불편")으로, 조준 중 `배경제거`/`원본복원` 토글을 추가했어(사용자가 선택지 중 "조준 중 누끼 토글"을 승인). 켜면 미리보기가 누끼 모양으로 바뀌고, 붙이면 처음부터 누끼 스티커로 생겨(undo 1건 그대로). 처리 중(`처리중...`)에는 토글·붙이기가 잠겨.
- `붙이기`를 누르면 신문 오림 핀셋 손이 스티커를 집은 채 화면 아래에서 올라와 조준한 자리에 놓고 빠져. 스티커는 손과 한 덩어리로 움직이고, 도착 순간 조준한 자리·크기·각도와 정확히 같아.
- 기존 엽서 데이터·저장 형식은 그대로야. 새 스티커는 기존 필드(offset·scale·rotationDegrees)만 채워 생성돼.

## 구조와 결정

- 새 파일 `ui/detail/PhotoStickerPlaceInteraction.kt`: `PhotoStickerPlaceSession`(Idle→Aiming→Placing(placed)→Idle), `PhotoStickerAimLayer`, `PhotoStickerTweezerHandOverlay`, `vibratePhotoStickerContact`. 도장(`SealStampInteraction.kt`)과 같은 모양이지만 코드는 공유하지 않아(공통 framework화 안 함).
- 좌표: 조준 중심 = 엽서 미리보기 좌상단 기준 px. 조준 중심을 붙인 스티커의 `clampStickerOffset`과 같은 규칙으로 가둬서 조준 = 착지. overlay 목표점은 도장과 같은 `postcardPositionInRoot - detailRootPositionInRoot + center`.
- 핀셋 anchor: 이미지에서 벌어진 집게 끝 약 (345,49)·(384,31) 바로 아래, 두 집게 사이 (372,56) → `PHOTO_STICKER_TWEEZER_ANCHOR_X/Y = 0.297/0.045`. 집는 점 = 스티커 중심에서 화면 아래로 `side/2 - 2dp`. 손·스티커는 이 점을 기준으로 함께 이동·기울기(4°)·원근 크기(+12%) 변환을 받아.
- 조준 중 배경제거: `DetailViewModel.removeAimStickerBackground` — 기존 `removeStickerBackground`와 같은 ML Kit·`saveStickerForegroundBitmap`(cache/photo_stickers/)을 쓰지만 undo·`stickerBackgroundRemovalState`는 건드리지 않아(아직 스티커가 아니라서). 결과는 기존 버튼이 만든 스티커와 같은 필드 모양(removedBgUri 보관, 켜졌을 때만 displayedUri)으로 채워. 조준이 취소·교체·출발한 뒤 늦게 온 결과는 세션이 돌려주고 바로 정리해.
- 누끼 핀셋 자리: 결과 그림을 48×48 격자로 훑어 alpha ≥128 표본점을 뽑고(Fit 배치 기준), 회전을 반영해 **화면에서 가장 아래 불투명 점**을 2dp 안쪽으로 물어. 기본 모양은 예전처럼 사각형 아래 변 가운데.
- 실제 스티커 생성 시점: 핀셋이 닿는 프레임 한 번(`takeContactPlacement` → `addPlacedPhotoSticker`). undo 1건 기록 + 추가 + 선택이 한 번에 일어나. 닿기 전·취소 후에는 생성 0건.
- 표현 중복 방지: 조준 미리보기는 닿는 순간 사라져. 들고 온 스티커는 실제 스티커가 확실히 그려지도록 같은 자리에 약 110ms(누름 40 + 멈춤 70) 겹친 뒤 손이 떼어질 때 사라져. 같은 자리·같은 그림이라 겹침은 보이지 않는 설계야(실기기 확인 필요).
- 타이밍: 진입 320 → 누름 40 → 멈춤 70 → 뗌 50 → 퇴장 220ms(도장 300/50/90/60/220 리듬). 안착 누름은 손만(1.2%), 스티커 크기는 변하지 않아(bounce 없음).
- 햅틱: 닿는 순간 한 번, 도장과 같은 Vibrator oneShot 방식에 14ms·세기 120("톡", 도장 28ms·200보다 약함).
- 입력 잠금: overlay가 모든 pointer를 소비, 스티커 패널 `enabled && !isPlacing`, 조준 중 undo/redo 비활성. 뒤로가기는 조준 중엔 조준만 취소, 손이 움직이는 동안은 흘려보냄(도장과 동일).
- 조준 자동 취소: 스티커 탭·사진 하위탭 이탈, 크게보기, 뒷면 전환.
- ViewModel: `addCameraPhotoSticker`/`addGalleryPhotoSticker` → `importCameraPhotoStickerOriginal`/`importGalleryPhotoStickerOriginal`(복사만 하고 콜백으로 원본 URI 전달) + `addPlacedPhotoSticker`. 예전에는 복사 전에 undo를 기록해서 복사가 실패해도 빈 undo가 남았는데, 이제 undo는 실제 추가 때만 생겨.
- 복사를 기다리는 사이 조준할 수 없는 상태(엽서 크기 미측정, 다른 탭, 크게보기·뒷면)가 되면 고른 사진을 잃지 않도록 예전처럼 가운데에 바로 붙여.
- 조준에 쓰다 버린 파일(원본·조준 중 배경제거 결과: 취소, 새 사진으로 교체, 화면 이탈, 늦은 결과)은 기존 `deleteStickerCacheUri` + `deleteStickerOriginalIfUnreferenced`로 정리해. 두 함수 모두 자기 폴더(`cache/photo_stickers/`·`sticker_bgs/` / `sticker_originals/`) 안의 `file://`이면서 현재 스티커·undo/redo 어디에서도 참조하지 않을 때만 지우고, 다른 폴더 파일과 SAF(파일에서 추가) URI는 건드리지 않아. 원본은 복사마다 새 UUID, 누끼 결과는 생성 시각 파일명이야.

## 검증과 남은 상태

| 구분 | 현재 상태 | 근거 |
|---|---|---|
| 구현 | 사진 스티커 완료 / 마스킹 테이프 미착수 | 테이프는 스티커 미감 QA 게이트 대기 |
| 로컬 JVM | 통과 833/833 (87 XML, 실패·오류·skip 0) | 신규 `PhotoStickerPlaceSessionTest` 20건 포함(조준 중 배경제거 8건 추가분 포함) |
| assembleDebug / assembleDebugAndroidTest | 성공 | androidTest 소스 변경 없음 |
| emulator instrumentation | 미실행 | `adb devices -l` 결과 연결 기기·emulator 0개 |
| `PhotoStickerEdgeStyleInstrumentedTest` 7건 | 미실행 유지 | 위와 같음. 검증 전용 emulator에서만 후속 실행 |
| 실기기 QA | 완료 — 1차 피드백(누끼 미리보기) 반영 후 사용자가 "QA완료" 보고, 추가 보정 요청 없음(항목별 세부 결과는 받지 않음) | 핀셋 위치·크기·속도 미감, 조준 중 배경제거, 누끼 스티커 집는 자리, 조준 gesture, 진동, undo/redo, 도장·흔들기 회귀 |
| TEST-COVERAGE-MAP | 갱신 완료 | 813→833, 파일 85→86, 87일차 보호 범위 추가 |
| Room / migration / serialization / dependency | 변경 없음 | Entity·DAO·Migration·`PhotoStickerItem.serialize`·Gradle 미수정 |
| commit / push / CI | 작업지시서 40·41절 승인 범위로 진행 | 결과는 완료보고·`git log`·GitHub Actions에서 확인 |

## 작업 중 사고와 처리

- Python으로 파일을 다시 쓰는 과정에서 `DetailScreen.kt`, `PhotoStickerPlaceInteraction.kt`의 줄바꿈이 LF→CRLF로 바뀌었어. 그 때문에 LF 빈 줄 두 개로 선언 끝을 찾는 기존 구조 테스트 `BackgroundColorPickerEnabledStructureTest` 1건이 실패했어(분류: test infrastructure / 작업자 실수, production 아님). 두 파일을 원래 LF로 되돌린 뒤 당시 전체 825/825 통과를 확인했어. 테스트 조건은 바꾸지 않았어.

## 범위 밖 발견(수정 안 함)

- 조준 중 배경제거 계산을 테스트하다 `photoStickerGripOffset`이 집는 점을 중심 아래로만 제한(`max(0, …)`)하던 문제를 찾아 제거했어 — 누끼 그림이 모두 중심 위에 있으면 허공을 집게 되기 때문이야(아직 커밋 전 코드라 사용자 영향 없음).
- 기본 모양 사진 스티커는 화면에서 `fillMaxSize → clip(16dp 둥근 사각) → graphicsLayer(rotationZ)` 순서로 그려져, 코드 순서상 회전해도 둥근 틀은 돌지 않고 안의 사진만 도는 것으로 보여. 실제로 그렇게 보이는지, exporter와 일치하는지는 **미확인**이야. 핀셋 미리보기·들고 온 스티커는 같은 순서로 그려서 실제 스티커와 같게 맞췄고, 집는 거리도 이 전제(틀은 회전하지 않음)로 계산했어. 이 순서를 나중에 바꾸면 `photoStickerGripDistance`도 다시 봐야 해.

## 남은 위험과 재개 조건

1. 다음 작업(사용자 선택): 라벨 스티커에 같은 조준·핀셋 붙이기를 옮기고, 텍스트 스티커는 조준만(손 연출 없음) 넣어. 다른 꾸미기 영역으로의 문법 이전이라 각 영역 실기기 QA가 필요해. 텍스트·라벨은 크기가 글자에 따라 달라 조준 미리보기가 자기 크기를 재야 해.
2. 화면 이탈 시 원본 정리는 `viewModelScope`에서 실행돼. ViewModel이 같은 순간 정리되면 원본 파일 1개가 남을 수 있어(고아 파일 — 사용자 데이터 손상 아님, 기존 `OrphanFileDiagnostics` 진단 대상).
3. 사진 복사가 끝나기 전에 화면을 떠나면 복사 완료 콜백이 사라진 화면의 세션에 도착해 원본 1개가 남을 수 있어(위와 같은 고아 파일 위험).
4. 마스킹 테이프 밀착 연출: 사용자가 라벨·텍스트를 먼저 골라 보류. 별도 승인으로 진행해. 손 asset `tape_press_hand.png`는 저장소 폴더에만 두고 아직 commit하지 않았어(미사용 resource). 설계 메모 — 테이프 rotation은 degree·y-down·시계방향이라 긴 축 방향 = `(cos θrad, sin θrad)`, 긴 축 길이 = `MASKING_TAPE_BASE_WIDTH(132dp) × scale × lengthScale`, 손 asset `tape_press_hand.png`.
5. `PhotoStickerEdgeStyleInstrumentedTest` 7건은 검증 전용 emulator에서만 실행해.

## 실기기 QA 체크리스트 (사용자 QA 완료 — 기록용)

1. 사진 스티커 → 추가 → 갤러리/카메라/파일 각각: 조준 미리보기가 엽서 가운데에 뜨고, 탭·드래그·두 손가락 확대·회전이 되는지
2. 조준 중 `배경제거` → `처리중...` 뒤 미리보기가 누끼로 바뀌는지, `원본복원`이 바로 되는지, 누끼로 붙인 스티커가 편집 줄에서 `원본복원`으로 보이는지
3. 붙이기: 핀셋 끝이 스티커 아래 변(누끼면 그림의 가장 아래 끝)을 문 것처럼 보이는지, 손 크기·속도가 과하지 않은지, 도착 순간 순간이동·어긋남이 없는지, "톡" 진동
4. 붙인 뒤 스티커가 조준한 자리·크기·각도 그대로인지, 바로 선택돼 편집(모양·누끼·복제)이 되는지
5. undo 한 번에 방금 스티커만 사라지고 redo로 돌아오는지
6. 붙이기 연타 → 1개만. 손이 움직이는 동안 다른 조작·뒤로가기 무반응
7. 조준 중 취소·뒤로가기·탭 이동 → 스티커 생성 안 됨
8. 도장 찍기·흔들어서 한 장 기존 동작 회귀 없음

---

# 이전 기록 — 86일차 workflow 마감 구조 정비

확인일: 2026-09-27. 수동 표준 모드에서도 저장소 상태가 바뀐 개발 작업은 최종 완료보고 전에 `docs/ai/HANDOFF.md`를 최신화하도록 workflow를 보강했어. 이번 작업은 운영 문서와 canonical workflow plugin만 다뤘고 앱 production·test·Room·Gradle·CI YAML은 수정하지 않았어. **이 문서의 다음 후보는 실행 승인이 아니야.**

## 현재 상태 빠른 확인

- 브랜치: `feature/photo-sticker`
- 시작 HEAD: `1941308` "Recover 82-84 day handoff records from git and CI"
- 시작 origin 관계: ahead·behind `0/0`
- 시작 작업트리: tracked 변경 없음. 보호 untracked `.codex-config.candidate.toml`, `.kotlin/` 보존
- 현재 repository 변경: `AGENTS.md`, `CLAUDE.md`, `docs/ai/HANDOFF.md` 문서-only
- canonical workflow source: `%USERPROFILE%/plugins/post-card-memory-workflow`
- 설치 캐시: `%USERPROFILE%/.codex/plugins/cache/personal/post-card-memory-workflow/0.1.0+codex.20260927080957`
- source/cache: 전체 18개 파일 SHA-256 일치, 차이 0건
- plugin 내부 Markdown 링크: 14개 파일, 깨진 링크 0건
- plugin 재설치 명령: 성공 메시지와 새 캐시 생성을 확인했어. 직후 첫 조회에서는 일시적으로 `installed: false`, `enabled: false`가 보였지만 최종 재조회에서 새 버전 `installed: true`, `enabled: true`를 확인했어. 현재 세션은 이전 설치본을 이미 로드한 상태라 새 세션 실제 로딩만 아직 미확인이야.

## 이번에 고친 마감 구조

- `완료보고`: 작업자가 사용자에게 보내는 이번 실행 결과
- `다음 작업용 인수인계서`: ChatGPT·사용자가 다음 작업을 설계하거나 새 대화에 전달하는 별도 문서
- `repository HANDOFF`: 저장소의 `docs/ai/HANDOFF.md`. 실제 Git 상태·미검증·위험·재개 조건을 남기는 공용 교대 장부

수동 모드의 `CURRENT_TASK.md`·`WORK_CONTEXT.md`·`STATUS.md` 면제는 유지하지만 repository HANDOFF 마감까지 면제하지 않도록 분리했어. 기본 마감 순서는 아래와 같아.

```text
구현
→ 자동 검증
→ 필요한 사용자 QA
→ 테스트 변화가 있을 때 TEST-COVERAGE-MAP 갱신
→ repository HANDOFF 갱신
→ 전체 diff 확인
→ 명시적으로 승인된 commit / push
→ push했다면 CI 확인
→ 최종 완료보고
```

- 다음 작업 제안, 자동 후속 제안, `/clear` 권장은 repository HANDOFF 최신화 뒤에만 가능해.
- 날짜형 기록에 공백이 보이면 Git·CI·기존 기록으로 확인되는 사실만 복구하고, 나머지는 `미확인` 또는 `복구 필요`로 남겨.
- TEST-COVERAGE-MAP은 테스트 수·파일·의미·보호 범위가 실제로 바뀐 작업에서만 같은 작업일에 갱신해. 이번 작업은 production/test 변화가 없어 변경하지 않았어.
- commit·push는 기존 명시 승인 규칙을 그대로 따라. 이번 86일차 지시서에는 문서 commit·push·CI 확인이 명시적으로 포함돼 있어 현재 마감 단계에서 수행해.

## 검증과 남은 상태

| 구분 | 현재 상태 | 근거 |
|---|---|---|
| workflow 정합성 | 확인 — 과거의 수동 모드 HANDOFF 면제 충돌 0건 | 저장소·canonical source 전체 검색 |
| source/cache | 확인 — 18/18 SHA-256 일치 | 새 설치 캐시와 canonical 비교 |
| plugin 설치 장부 | 확인 — installed / enabled 모두 true | `codex plugin list --available --json` 최종 재조회 |
| 내부 링크 | 확인 — 깨진 링크 0건 | Markdown 상대 링크 검사 |
| 공식 skill/plugin validator | 실행 불가 | 번들 Python에 `PyYAML`이 없어 import 단계에서 중단. 별도 dependency 설치는 범위 밖 |
| 앱 자동검증 | 불필요 | 운영 문서-only, 앱·테스트·Gradle 변경 없음 |
| 실기기 QA | 불필요 | 앱 동작 변경 없음 |
| TEST-COVERAGE-MAP | 변경 없음 | test 수·파일·의미·보호 범위 변화 없음 |
| 신규 instrumentation 7건 | 미실행 유지 | 85일차부터 compile만 확인. 이번 workflow 작업 범위 밖 |
| workflow commit / push / CI | 완료 — `257331e` push, CI 성공 | run `36305445591`: JVM unit tests·debug APK·instrumentation test compile 모두 success |

## 남은 항목과 재개 조건

1. 새 Codex 세션에서 `0.1.0+codex.20260927080957` 실제 로딩을 확인해. 현재 세션은 시작 시 이전 설치본을 로드했으므로 새 버전 로딩 근거가 될 수 없어.
2. `PhotoStickerEdgeStyleInstrumentedTest` 신규 7건은 검증 전용 emulator에서만 후속 실행해. 실사용 물리 기기에는 실행하지 않아.
3. 82~84일차 미확인 기록 3건은 아래 이전 기록의 상태를 유지해. 근거 없이 채우지 않아.

---

# 이전 기록 — 85일차 사진 스티커 오림 스타일 완료

확인일: 2026-09-26. 수동 표준 모드(공용 작업판 비활성). 85일차 작업지시서로 승인된 사진 스티커 오림 스타일 5종(기본·폴라로이드·가위 오림·찢은 종이·잡지 오림)은 구현·사용자 실기기 QA·commit·push·CI까지 끝났어. **이 문서의 다음 후보는 실행 승인이 아니야.**

이전 HANDOFF 원문(81일차 1~3단계 + 80일차 상세)은 [archive/HANDOFF-through-2026-09-22.md](archive/HANDOFF-through-2026-09-22.md)에 그대로 보존했어(git blob hash 일치 확인).

## 현재 상태 빠른 확인

- 브랜치: `feature/photo-sticker`
- 85일차 기능 commit: `c632887` "Add paper edge styles for photo stickers" (시작 HEAD `fdcabce`)
- origin: push 완료, 작업 종료 시 ahead·behind `0/0`
- 작업트리: tracked 변경 없음. 보호 untracked `.codex-config.candidate.toml`, `.kotlin/`만 존재하고 보존했어.
- 이 HANDOFF 갱신과 archive 추가는 별도 문서 commit으로 올라가. 실제 최신 HEAD는 `git log`로 확인해.

| 구분 | 현재 상태 | 근거 |
|---|---|---|
| 구현 | 완료 — 5개 스타일 | `c632887` |
| 로컬 자동검증 | 실행 — JVM 813/813 통과, `assembleDebug`·`assembleDebugAndroidTest` 통과 | 로컬 결과 XML 86개 합산 |
| emulator instrumentation | **미실행** — 신규 7건은 컴파일만 확인 | 작업 중 `adb devices -l`에 실사용 기기만 연결, 검증 전용 emulator 없음. 실기기 자동 계측 금지 규칙 |
| GitHub Actions CI | 실행 — 성공 | run `36229495520` (HEAD `c632887`): JVM unit tests·Assemble debug APK·Compile instrumentation tests 모두 success |
| 실기기 감각 QA | 완료 | 사용자가 스타일별 확인. 찢은 종이·잡지 오림은 피드백 반영 후 재확인 |
| commit | 완료 | `c632887`, 12개 파일 명시 stage |
| push | 완료 | `fdcabce..c632887` |

## 앱에 달라진 점

- 사진 스티커를 선택하면 오림 선택 줄 **기본 · 폴라로이드 · 가위 오림 · 찢은 종이 · 잡지 오림**이 생겨. 각 타일은 그 스티커 사진을 실제 렌더러로 작게 그려 보여줘.
- **기존 엽서·스티커는 모두 "기본"으로 읽혀서 모습이 그대로야.** 기본은 새 디자인이 아니라 기존 렌더링 경로 그 자체야.
- 누끼 상태에서는 선택 줄이 비활성화돼. 저장된 스타일은 지우지 않고 렌더링에서만 쉬게 해서, 원본복원하면 원래 스타일이 돌아와.
- 사진 필터(세피아·채도·밝기 등)는 만들지 않았어.

## 사용자 QA로 확정된 형태

- **폴라로이드:** 위·좌·우 4.5%, 아래 13%의 흰 여백. 옅은 가장자리 선만 있고 그림자·자동 문구는 없어.
- **가위 오림:** 흰 종이 여백에, 네 변을 각각 1~2번 꺾인 곧은 가위질로 자른 외곽. 지그재그는 없어.
- **찢은 종이:** **네 변 모두 찢김.** 종이 외곽은 완만하게 일렁이고, 사진 인쇄층은 그보다 안쪽에서 얕게 찢겨 흰 단면 띠가 드러나.
  - 처음 한두 변만 찢던 방식은 사용자가 "윗부분만 찢어진 느낌이라 어색하다"고 해서 폐기했어.
- **잡지 오림:** 사진 둘레가 흰 종이가 아니라 **인쇄색 띠**야. 옅은 인쇄색 바탕 위에 망점을 올리고, 잉크 4색 중 하나를 seed로 골라.
  - 칼 단면에만 얇은 흰 선이 있고, 외곽은 거의 곧아. 사진 위에는 6% 먹 망점만 얹었어.
  - 처음 "흰 여백 + 희미한 망점"은 사용자가 "가위 오림과 차이를 모르겠다"고 해서 폐기했어.

## 지켜야 할 구조 규칙

- **저장:** Room이 아니라 `filesDir/sticker_states/<id>.txt`(편집 중 draft 포함)에 저장돼. `PhotoStickerItem` 탭 구분 줄의 11·12번 자리가 `edgeStyle`, `edgeSeed`야.
  - Room·schema(19)·migration 변경은 0건이야.
  - 필드 없음·알 수 없는 style·깨진 seed는 예외 없이 DEFAULT / seed 0으로 읽혀. `valueOf()`를 쓰면 `runCatching` 전체가 실패해서 스티커가 사라지니까 쓰지 않았어.
- **seed:** 처음 스타일을 적용할 때 한 번만 정해(0 = 미지정).
  - 복제는 `copy()` 흐름이라 style·seed가 같이 복사돼.
  - 이동·회전·재구성·재실행 중에는 다시 만들지 않아.
- **모양 생성:** 고정 알고리즘 `StableEdgeRandom`(SplitMix64)을 써.
  - ⚠ **생성 코드를 바꾸면 이미 저장된 스티커 모양이 바뀌어.** 가위 오림·찢은 종이 출력은 golden 테스트로 고정돼 있어.
- **preview / export:** canonical source는 `PhotoStickerPaperSpec`이야.
  - Compose preview(`PhotoStickerPaperModifier`)와 Android Canvas export(`PostcardImageExporter.drawPaperStyledSticker`)가 각자 이 spec으로 도형을 만들어.
  - 망점은 공통 `PhotoStickerHalftoneRenderer` 하나를 둘 다 써.
  - 대칭 처리도 같아: 종이는 대칭을 되돌리고, 사진은 거울상 창 안에 그려.
- **undo/redo:** 기존 `recordStickerSnapshotForUndo()` 경로를 그대로 써. 전용 history는 없어.

## 변경 파일 (`c632887`)

- **신규 production:**
  - `ui/detail/PhotoStickerEdgeStyle.kt`
  - `ui/detail/PhotoStickerPaperModifier.kt`
  - `ui/detail/PhotoStickerEdgeStyleRow.kt`
  - `utils/PhotoStickerHalftoneRenderer.kt`
- **수정 production:**
  - `PhotoStickerItem.kt`
  - `DetailViewModel.kt`
  - `DetailScreen.kt`
  - `PhotoStickerDetailScreen.kt`
  - `PostcardImageExporter.kt`
- **테스트:**
  - `PhotoStickerEdgeStyleTest.kt` (JVM 29건)
  - `PhotoStickerEdgeStyleInstrumentedTest.kt` (7건, 미실행)
- **문서:** `docs/ai/TEST-COVERAGE-MAP.md` (85일차 숫자·보호 범위 갱신)
- **변경 없음:** asset, dependency, Gradle, workflow, CI YAML

## 검증 세부

- **JVM:** 784 → 813 (+29). 테스트 파일 85 + helper 1, 결과 XML 86.
- **instrumentation:** 13 → 20개 / 7파일. 기존 13건은 80~81일차 통과 기록 그대로고, **신규 7건은 미실행**이야.
  - 신규 7건이 다루는 것: `PhotoStickerItem` 직렬화 왕복, 옛 8·11필드 형식 fallback, 알 수 없는 style, 복제 seed 유지, 누끼 중 스타일 보존.
  - Uri 때문에 JVM에서는 만들 수 없어서 instrumentation으로 작성했어.
- **중간 실패 1건:** `StickerItemFlatBoxRemovalStructureTest`(타일 호출 수 2개 고정)와 충돌했어.
  - 테스트 조건은 바꾸지 않고, 선택 줄을 별도 파일로 분리해서 해결했어.
- **리팩터링 검증:** 잡지 오림 작업 중 가위 오림 생성 코드를 파라미터화했어. 그 전에 golden 값을 뽑아 두고, 리팩터링 후 출력이 동일한 걸 확인했어.
- **의도적 조건 변경:** 잡지 오림 재설계로 여백 망점 강도 상한 테스트를 0.3 → 0.6으로 바꿨어. 사진 위 망점 상한 0.08은 유지했어.

## 알려진 위험·미검증

1. **신규 instrumentation 7건 미실행.**
   - 재개 조건: 검증 전용 emulator만 연결된 상태(`adb devices -l`로 확인)에서 실행.
2. **기존 DEFAULT 스티커의 preview/export 차이**는 기록만 하고 범위 밖으로 뒀어. 고치면 기존 엽서 모습이 바뀌어서 손대지 않았어.
   - export에만 상시 검은 테두리가 있어.
   - preview는 clip이 회전보다 바깥이라 회전 시 자르는 틀이 안 돌 가능성이 있어.
3. **preview와 export의 그림 일치**는 공통 spec까지만 자동 검사해. 실제 그림 일치는 사용자 QA로만 확인했어.
4. **스타일 변경 undo/redo**는 전용 자동 테스트가 없어. 기존 경로 재사용과 사용자 QA로 확인했어.

## 기록 공백 (발견사항)

- 이 파일은 81일차 3단계(`000e7ce`) 이후 82~84일차 동안 갱신되지 않았어.
- 사용자 지시에 따라 그 기간 내용은 추정으로 역작성하지 않았어.
- 확인 가능한 사실은 git의 commit 목록뿐이야(`000e7ce..fdcabce`):
  - `3b7dfb3` Update test coverage map after emulator validation
  - `d833c2a` Make postcard stamps feel ink-pressed
  - `0a19187` Add newspaper-hand stamping interaction for seals
  - `af59a93` Update test coverage map after seal interaction tests
  - `a659f89` Keep test coverage map current with test changes
  - `d2a875f` Add shake-to-draw random postcard overlay
  - `fdcabce` Animate subtle steam above gallery clock
- 각 날짜의 QA·위험 상세가 필요하면 해당 일자의 완료보고·인수인계서를 근거로 따로 정리해야 해.
- 83~84일차 테스트 수 변화는 `docs/ai/TEST-COVERAGE-MAP.md`의 일자별 "추가 확인" 문단에 기록돼 있어.

## 범위 밖으로 남긴 항목 (85일차 지시서 기준, 수정 안 함)

- 랜덤 엽서 overlay의 왼쪽 끝 스와이프
- 삭제 중 랜덤 후보 포함 가능성
- 연못 모드 흔들기 판정
- 시스템 애니메이션 줄이기
- 도장·달력·흔들어서 한 장·커피 김 추가 수정
- 갤러리 구조 변경

## 다음 후보 (승인된 작업 아님)

1. 검증 전용 emulator에서 `PhotoStickerEdgeStyleInstrumentedTest` 7건 실행.
2. 82~84일차 기록 공백을 실제 완료보고 근거로 정리할지 결정.
3. 기존 DEFAULT 스티커의 preview/export 차이를 정리할지 제품 판단 (기존 엽서 모습이 바뀌므로 신중).

## 재개 시 확인

- `git status`, 최신 HEAD, origin 0/0
- 보호 untracked 2개가 그대로인지
- instrumentation을 실행한다면 먼저 `adb devices -l`로 실사용 기기가 없는지 확인

---

## 82~84일차 기록 복구 (2026-09-26 복구, 이력)

위 "기록 공백" 절의 82~84일차를 실제 근거로만 복구한 이력이야. 현재 상태나 실행 승인이 아니야. 근거 표기:
- **[git]** commit 메시지·변경 파일
- **[CI]** GitHub Actions run 조회 결과
- **[지도@커밋]** 그 커밋 시점의 `docs/ai/TEST-COVERAGE-MAP.md`
- **[세션 메모]** 당시 Claude Code 세션이 남긴 로컬 메모. 저장소 밖 기록이라 보조 근거로만 써

근거를 찾지 못한 항목은 **미확인**으로 남겼어.

### 82일차 — 2026-09-23 · TEST-COVERAGE-MAP 최신화 (docs-only)

- **commit:** `3b7dfb3` "Update test coverage map after emulator validation" [git]
  - 변경 파일: `docs/ai/TEST-COVERAGE-MAP.md` 1개(+37/−34)
  - 커밋 메시지에 "Docs-only, no production/test/dependency/CI changes"라고 명시돼 있어.
- **반영 내용** [git·지도@3b7dfb3]:
  - 80~81일차 emulator 결과를 지도에 반영했어. instrumentation 총수 10→13개/6파일(`PostcardDeletionOrchestrationTest` 3건 추가).
  - Espresso/API 37 수정 후 `PostcardBackRenderingTest` 3/3, 전체 13/13 통과.
  - emulator가 `mWakefulness=Asleep`이면 draw pass가 없어 저장 timeout이 날 수 있다는 환경 메모를 넣었어. 분류는 `emulator / OS environment`야.
  - 로컬 emulator 실제 실행과 CI의 Android test APK 컴파일(`assembleDebugAndroidTest`)을 구분해 기록했어.
- **JVM 750** [지도@3b7dfb3]: 지도에는 "81일차에 실제로 재실행해 750/750 통과를 확인했고, 82일차에는 재검증 없이 그 결과를 그대로 썼어"라고 적혀 있어. 82일차에 로컬 JVM을 다시 실행했다는 기록은 없어.
- **CI:** run `35805774124` success (head `3b7dfb3`) [CI]
  - JVM unit tests, Assemble debug APK, Compile instrumentation tests 모두 success.
- **당시 남은 항목** [지도@3b7dfb3]:
  - instrumentation은 여전히 CI에서 자동 실행되지 않아(emulator 없음). 실제 실행은 로컬 검증 전용 emulator에서만 확인됐어.
  - 그 밖의 경고·후속 항목은 기록에서 찾지 못했어 → 미확인.

### 83일차 — 2026-09-24 · 도장 잉크 질감 · 도장 찍기 · 지도 · 규칙

**1차 — 도장 잉크 질감** `d833c2a` "Make postcard stamps feel ink-pressed" [git]
- **기능:** 기존 seal id에서 결정론적 잉크 결손 지도를 만들어(FNV-1a seed, SplitMix64 value noise). 누름 성격은 세 가지야(WELL/MEDIUM/LIGHT).
- **렌더러:** 공용 `SealInkWearRenderer`를 화면(`SealPreviewContent`)과 `PostcardImageExporter`가 같이 써.
- **저장:** 새 저장 필드 없음, Room·직렬화 변경 없음.
- **예외:** UI 아이콘(패널 타일·다이얼로그·인트로 소인)은 질감 없이 유지해.
- **테스트:** `SealInkWearTest` 5건 + `PostcardOverlayExportLogicTest` seed 연결 1건 → JVM 750→756 [지도@af59a93].
- **CI:** run `35971142738` success — 세 단계 모두 success [CI].
- **QA** [세션 메모]:
  - 1차 실기기 QA에서 "너무 약함" 피드백 → 강도와 단계별 성격 차이를 반영했어.
  - 2차 QA에서 승인됐어.
  - "점 무리 + radial 얼룩" 접근은 먼지·빛 번짐처럼 보여서 폐기했어.

**2차 — 신문 오림 손 도장 찍기** `0a19187` "Add newspaper-hand stamping interaction for seals" [git]
- **흐름:** 도장 추가 → 조준 단계(같은 id라 잉크 결손이 같은 반투명 미리보기 + 작은 +, 탭·드래그·핀치·회전) → "도장 찍기" → 신문 오림 손이 아래에서 올라와 찍어.
- **생성:** 손이 닿는 프레임에 도장이 한 번 생성되고, undo 1건과 햅틱 1회가 함께 일어나.
- **범위:** 손은 일시 overlay라 저장·복원·export에 들어가지 않아.
- **asset:** `res/drawable-nodpi/seal_stamp_hand.png`(약 1.8MB) 추가.
- **테스트:** `SealStampSessionTest` 10건 → JVM 756→766 [git·지도@af59a93].
- **이 시점 검증** [지도@af59a93·CI]:
  - 로컬 JVM 766/766.
  - CI run `35977829337` success — JVM unit tests, Assemble debug APK, Compile instrumentation tests 모두 success.
- **QA** [세션 메모]: 손목 끝의 직선 잘림은 사용자가 "신문지 오린 것 같아 좋음"으로 승인했어.

**3차 — TEST-COVERAGE-MAP 갱신** `af59a93` "Update test coverage map after seal interaction tests" [git]
- **변경 파일:** 지도 1개(+26/−24). 지도 기준 HEAD는 `0a19187`.
- **수치:** JVM 766, 테스트 파일 82 + helper 1, XML 83. instrumentation 13개/6파일 그대로(83일차 androidTest 변경 없음) [지도@af59a93].
- **보호 범위 반영:**
  - 같은 id의 잉크 결정성
  - preview/export seed 연결
  - 조준→찍기 순수 상태 전이
- **구분해서 적은 것:** Compose pointer 입력, 신문지 손 animation, 진동(haptic), 실제 undo 연결은 실행 검증이 아니라고 따로 적었어.
- **CI:** run `35981166343` success — 세 단계 모두 success [CI].

**4차 — 공통 규칙 반영** `a659f89` "Keep test coverage map current with test changes" [git]
- **변경 파일:** `AGENTS.md` 1개(+9). 8절에 "TEST-COVERAGE-MAP 조건부 마감" 절을 추가했어(갱신 조건, 권장 마감 순서, 숫자 구분, 보호 범위 표기, 완료보고 기록).
- **성격:** docs/rules-only. production·test 변경 없음.
- **CI:** 생성됐어 — run `35984597452` success, 세 단계 모두 success [CI].
- **workflow source/cache 정합성: 미확인.**
  - 당시 SHA-256 일치 결과와 링크 검사 결과는 저장소, commit 메시지, 세션 메모 어디에서도 찾지 못했어.
  - 참고로 2026-09-26에 읽기 전용으로 관찰한 사실은 이것뿐이야: 저장소 밖 workflow source(`post-card-memory-workflow` plugin)의 version marker가 `0.1.0+codex.20260924094513`이고, `test-coverage-map-maintenance.md` 등에 TEST-COVERAGE-MAP 규칙이 들어 있어.
  - 이 관찰은 당시 검증 결과를 대신하지 않아.

**84일차로 넘긴 맥락** — "흔들어서 랜덤 엽서 + 커피잔 김 애니메이션"을 84일차로 넘겼다는 83일차 당시 기록은 저장소·commit·세션 메모에서 찾지 못했어 → **미확인**. 확인된 사실은 다음 날 두 작업이 실제로 수행됐다는 것(84일차 commit)뿐이야.

### 84일차 — 2026-09-25 · 흔들어서 한 장 · 커피잔 김

**1차 — 흔들어서 랜덤 엽서** `d2a875f` "Add shake-to-draw random postcard overlay" [git]
- **흔들기 감지:** 순수 `GalleryShakeDetector`(중력 제거, 창 안의 방향 전환 2회, cooldown). 센서 리스너는 갤러리 back stack entry lifecycle을 따라서, 상세 화면과 백그라운드에서는 멈춰.
- **흔들기가 꺼지는 경우:** play mode, 선택 모드, 삭제 확인, 방문 달력, overlay가 열려 있을 때.
- **랜덤 선택:** 균등 랜덤이고, 후보는 현재 검색 결과(`filterPostcardsForSearch(postcards, searchQuery)`) 범위 안이야 [git diff].
- **미래편지 제외:** 새 코드가 아니야. 갤러리 목록 자체가 `PostcardDao`의 `futureMailState = 'NONE'` 쿼리에서 오기 때문에 발송된 미래편지는 원래 후보에 없어 [현재 코드 대조].
- **overlay:** 흐려진 갤러리 위에 엽서를 띄우고, 신문 오림 손이 엽서 왼쪽 아래 모서리를 집어 올려.
  - 날짜 문구는 월·일 0 채움 없음, 자정 경계는 zone을 따라가(`storyLabel_*` 테스트).
  - 엽서를 탭하면 기존 상세 화면이 열리고, 바깥 탭이나 뒤로가기로 닫혀.
- **asset:** `res/drawable-nodpi/gallery_pick_hand.png`(약 1.4MB) 추가.
- **테스트:** `GalleryShakeDetectorTest` 11건 + `GalleryRandomPostcardOverlayTest` 7건 → JVM 766→784. 같은 commit에서 지도도 갱신했어 [git·지도@fdcabce].
- **QA** [세션 메모]:
  - 흔들면 상세로 바로 이동하던 방식은 "갑작스럽다"는 QA로 overlay 방식이 됐어.
  - 손 asset은 사용자가 직접 준비했어(지시서상 준비 전 STOP).
  - 손 위치는 사용자 요청으로 가운데가 아니라 왼쪽 아래 모서리를 집게 했어.
  - 연못 모드의 옛 흔들기 판정과 겹치지 않게, 새 판정은 playMode NONE에서만 켜.

**2차 — 커피잔 김 애니메이션** `fdcabce` "Animate subtle steam above gallery clock" [git]
- **동작:** 컵은 그대로 두고 김 두 줄만 좌우로 약 1dp 흔들려. 주기는 2.8초와 3.4초라 두 줄이 같이 움직이지 않아.
- **유지된 것:** 김의 모양·색·alpha는 기존 정적 아이콘과 같아.
- **변경 파일:** `GalleryRetroClock.kt` 1개. 테스트 변경은 없어(시각 전용) [git·지도@fdcabce].

**검증** [CI·지도@fdcabce]:
- `d2a875f`와 `fdcabce`는 커밋 시각이 같고(2026-09-25 21:16:13 +0900) 함께 push됐어. 그래서 CI run은 head `fdcabce` 하나야 — run `36133974480` success, 세 단계 모두 success. `d2a875f` 단독 CI run은 없어.
- 로컬 JVM 784/784.
- instrumentation은 13개/6파일 그대로(84일차 androidTest 변경 없음).
