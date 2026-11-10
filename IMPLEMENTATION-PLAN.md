# 한눈 HANNUN — Android 구현 계획서

문서 버전: 1.0 · 작성일: 2026-10-14 · 상태: 실행 계획

기준 문서: [구현 설계서](IMPLEMENTATION-DESIGN.md)(원칙·테스트 ID) · [PRD-SRS 1.0](PRD-SRS.md) · [화면설계서](SCREEN-SPEC.md) · **기준 HTML [`design/index.html`](design/index.html)** (= 단독본 [`HANNUN.html`](HANNUN.html), 이하 *CP-002 HTML*)

## 0. 계획의 전제

| 항목 | 값 |
|---|---|
| 인력 | 개발자 1명 (모바일·도메인·테스트 겸임) |
| 단위 | 1 Phase = **≤ 3 man-day(MD)**. 1 MD = 집중 개발 약 6시간 |
| 총량 | **20 Phase, 59 MD** + 버퍼 6 MD(10%) = 65 MD ≈ 13주(주 5 MD) |
| 우선순위 | **① CP-002 HTML의 동작 ② SRS ③ 설계서.** HTML과 SRS가 다르면 HTML을 따른다 |
| 원칙 | 설계서의 **아키텍처·인터랙션·TDD**를 모든 Phase에 적용: 테스트를 먼저 쓰고(Red), 구현하고(Green), 정리한다(Refactor). 새 동작은 대응 테스트 ID가 있어야 한다 |
| 병행 작업(개발 MD에 미포함) | 새 간판 사진 10장 제작, 일본어 원어민 검수, 100장 콘텐츠 제작·권리 확보, Typecast 음성 생성. 일정은 [10장](#10-병행-작업-콘텐츠번역검수)에 별도 관리 |

MD 산정 가정: 도메인·데이터 계층은 HTML에 동작 기준(`domain.js`, `domain.test.cjs`)이 이미 있어 이식 비용이 낮다. 제스처·애니메이션과 다국어 품질 확보에 큰 비중을 둔다. 한 Phase가 3 MD를 넘기면 **쪼개고 이후 Phase를 밀어서** 기록한다(규모를 몰래 늘리지 않는다).

---

## 1. 전체 로드맵

```mermaid
gantt
  title HANNUN Android (1명, MD 누적)
  dateFormat X
  axisFormat %s
  section 기반
  P1 기반·CI           :p1, 0, 3
  P2 복습·세션 규칙    :p2, 3, 6
  P3 세션 로직·Fake    :p3, 6, 9
  P4 Room·설정         :p4, 9, 12
  P5 콘텐츠 팩·로케일  :p5, 12, 15
  section 화면 골격
  P6 디자인시스템·온보딩:p6, 15, 18
  P7 홈               :p7, 18, 21
  section 학습 코어
  P8 학습 상태·제스처  :p8, 21, 24
  P9 카드 더미·애니메이션:p9, 24, 27
  P10 답 띠·음성       :p10, 27, 30
  P11 학습 완성        :p11, 30, 33
  P12 결과·세션 수명   :p12, 33, 36
  section 주변·다국어
  P13 설정·개인정보    :p13, 36, 39
  P14 UI 문자열·영어   :p14, 39, 42
  P15 일본어·글꼴      :p15, 42, 45
  section 마무리
  P16 콘텐츠 갱신      :p16, 45, 48
  P17 접근성·복원력    :p17, 48, 51
  P18 성능·보안        :p18, 51, 54
  P19 콘텐츠 파이프라인:p19, 54, 57
  P20 출시 준비        :p20, 57, 59
```

| 마일스톤 | 시점(MD) | 의미 | 판정 |
|---|---|---|---|
| **M1 규칙·저장 완성** | 15 | 도메인·저장·콘텐츠가 UI 없이 테스트로 보증됨 | DOM·SES·RAT·REP·MIG·CNT 일부 통과 |
| **M2 HTML 학습 루프 동등** | 36 | 홈 → 학습(스와이프·답 띠·음성·취소) → 결과가 CP-002 HTML과 동일 동작 | E2E-01~06 + 시각 비교 |
| **M3 전 기능 완성(영어)** | 42 | HTML의 모든 화면·기능이 영어로 동작, 설정·개인정보·진도 초기화 포함 | HTML 기능 인벤토리 100% |
| **M4 다국어 완성** | 45 | 영어·일본어 전환, 문화 적합 표현 게이트 통과 | L10N 자동 게이트 + 검수 서명 |
| **M5 출시 후보** | 59 | 갱신·접근성·성능·보안·20장 콘텐츠 | 출시 게이트 14장 충족 |

---

## 2. 기능 범위 — CP-002 HTML의 모든 기능 (인벤토리)

HTML 기능을 빠짐없이 번호화하고 구현 Phase에 연결한다. **F-xx는 이 계획의 완료 판정 기준이다.**

### 2.1 화면과 흐름

| ID | HTML 기능 | Phase |
|---|---|---|
| F-01 | 온보딩 3단계: Welcome → One sign at a time → Ready when you need it, Skip, Back, 진행 점, 단계 저장 | P6 |
| F-02 | 온보딩 마지막에서 `Let’s start`, 개인정보 링크 | P6, P13 |
| F-03 | 홈: 워드마크·설정 아이콘·인사(`Find your way.`) | P7 |
| F-04 | 홈 표지 카드: 사진(`exit`), 범주명, 개수, 헤드라인 변형(오늘 있음/없음), `Start learning` / `Practice again` | P7 |
| F-05 | 홈 범주 칩 5개(Travel essentials·Everyday needs·Getting around·Shopping·Food & orders), 선택 저장, 개수 갱신 | P7 |
| F-06 | 홈 복습 카드: `N reviews waiting`/`No reviews due today`, 복습 시작 | P7 |
| F-07 | 홈 진도 바: `Signs reviewed n / N` (범주 무관) | P7 |
| F-08 | 홈 `Photos and audio saved on this device` 오프라인 표시 | P7 |
| F-09 | 홈 이어하기 카드: `Pick up where you left off.` n of N, `Continue` | P7, P12 |
| F-10 | 새 세션 확인 다이얼로그(`Start a new session?`: Resume previous / Start new / Cancel) | P7 |

### 2.2 학습 카드 (최우선)

| ID | HTML 기능 | Phase |
|---|---|---|
| F-11 | 상단 바: 닫기, `n / N` + 범주명, 되돌리기(Undo) | P9, P11 |
| F-12 | 분할 진행 바(완료·현재·남음 색) | P9 |
| F-13 | 카드 더미: 뒤 2장에 **실제 다음 카드 사진**, 드래그 중 뒤 카드 상승 | P9 |
| F-14 | 앞 카드: 범주 태그, 확대 버튼, 사진(cover), 학습 영역 테두리, 한국어 큰 글자, `What does it mean? Swipe to check` | P9 |
| F-15 | 가로 드래그: 추종·회전, `AGAIN`/`GOT IT` 스탬프, 임계값 확정, 날아가기, 미달 시 원위치 | P8, P9 |
| F-16 | 카드 탭: 정답 미공개, 흔들림 + 토스트 안내 | P9 |
| F-17 | 세로 드래그·확대 중 가로 이동은 평가하지 않음 | P8, P11 |
| F-18 | 스와이프 칩 `← Not sure` / `I know it →` | P9 |
| F-19 | **답 띠**: 넘긴 카드 사진(테두리 색)·한국어·뜻·🔊, 4초, 입력 비차단, 교체·취소 시 제거 | P10 |
| F-20 | 답 띠 글자 → 쓸만한 예문 다이얼로그(`Use it out there`) | P10 |
| F-21 | 하단 줄: `⋯`(신고) · Again · 🔊(듣기/정지) · Got it, 버튼 평가는 스와이프와 동일 | P9, P10 |
| F-22 | 키보드 ←/→(Enter/Space는 탭 안내) | P9 |
| F-23 | 발음: 저장된 Typecast 음성만 재생, 동시 재생 금지, 평가·이동 시 정지, 오류 문구 | P10 |
| F-24 | 사진 확대: 1~4배 슬라이더·핀치·휠·더블탭, 이동, Reset, 닫기·Esc | P11 |
| F-25 | 되돌리기(Undo): 마지막 평가 취소(진도·커서·답 띠) | P11, P12 |
| F-26 | 이미지 오류: `Retry image` / `Skip sign`(분모 감소·평가 수 불변) | P11 |
| F-27 | 나가기 확인(`Save and leave?`): Save & leave / Keep learning | P11 |
| F-28 | 신고 시트: 유형 5개 선택 후 활성, 카드 참조 복사, 클립보드 실패 시 대체 표시 | P11 |
| F-29 | 저장 실패 안내: 카드 유지, 지속 안내 | P11 |
| F-30 | 마지막 카드 평가 → 결과 이동 | P12 |

### 2.3 결과·설정·기타

| ID | HTML 기능 | Phase |
|---|---|---|
| F-31 | 결과: 큰 숫자, `Ready for the next street.`, Got it/Again 집계, 복습 안내 문구, 건너뜀 안내 | P12 |
| F-32 | `Practice missed signs (N)`: Again 카드만 새 세션 | P12 |
| F-33 | `Next session` / `Practice again`(다음 카드 있을 때만), `Back to Home`, 결과에서 Undo | P12 |
| F-34 | 설정: 설명 언어(English), **발음 음성 선택**(Q4 확정 시), View introduction | P13, P15 |
| F-35 | 설정: 사용 통계 Off 표시, Privacy information | P13 |
| F-36 | 설정: Reset progress(확인 다이얼로그, 테마·설정 유지) | P13 |
| F-37 | 설정: 콘텐츠(샘플 수·버전·오프라인), Contact support(다이얼로그), 버전 | P13 |
| F-38 | 개인정보 화면(7개 섹션) | P13 |
| F-39 | 토스트(4초), 모달 포커스 가두기, Esc 닫기 | P6, P11 |
| F-40 | 진도 로컬 영속(앱 재시작 후 복원, 저장 실패 안내) | P4, P12 |
| F-41 | 두 번째 테마(Lavender & mint) — **디버그 메뉴 전용** | P6 |
| F-42 | 검토 도구: 다음날 복습 체험, 사진 오류 체험, 화면 미리보기 — **디버그 메뉴 전용** | P13 |
| F-43 | 동작 줄이기(`prefers-reduced-motion`) 대응 | P9 |
| F-44 | 작은 화면(360×640)·글꼴 확대 대응 | P9, P17 |

### 2.4 SRS에만 있고 HTML에는 없는 기능 (모두 포함)

| ID | SRS 기능 | Phase |
|---|---|---|
| S-01 | S00 시작 화면: 로딩·복구·DB 오류 화면(자동 초기화 금지) | P6, P17 |
| S-02 | 콘텐츠 갱신: manifest·팩 다운로드·검증·원자적 활성화·철회 목록 | P16 |
| S-03 | 설정의 `Check for updates`·상태 표시(Checking/Downloading/Preparing/Updated/실패) | P16 |
| S-04 | 오류 신고의 **메일 작성 화면**(`mailto:`), 메일 앱 없음 대체 | P11 |
| S-05 | 분석 동의 토글(서비스 준비 시)·이벤트 큐·철회 | P13, P18 |
| S-06 | TalkBack(커스텀 액션·라이브 영역), 예측형 뒤로가기 | P17 |
| S-07 | 다국어: 영어·일본어 UI + 카드 해설, 앱 내 언어 전환 | P14, P15 |
| S-08 | 철회 카드 건너뜀·지원 안 하는 스키마·최소 앱 버전 | P16 |
| S-09 | 앱 백업 정책·네트워크 보안 설정 | P18 |
| S-10 | 활성 카드 20장 → 100장 콘텐츠 파이프라인 | P19 |

---

## 3. Phase 계획 (한눈에)

| Phase | MD | 누적 MD | 주제 | 주요 산출물 | 마일스톤 |
|---|---|---|---|---|---|
| 1 | 3 | 3 | 프로젝트 기반·CI·아키텍처 가드 | 모듈 골격, 빌드·린트·Konsist, Fake·테스트 기반 | |
| 2 | 3 | 6 | 복습·세션 계획 규칙 | `ReviewScheduler`, `SessionPlanner`, property 테스트 | |
| 3 | 3 | 9 | 세션 상태·평가·취소 로직 | `SessionReducer`, 유스케이스, Fake 저장소, 계약 테스트 | |
| 4 | 3 | 12 | Room·DataStore·진도 초기화 | DB·트랜잭션·마이그레이션, 리포지토리 | |
| 5 | 3 | 15 | 콘텐츠 팩·로케일 해석 | 팩 검증·로드, `CardLocalizer`, 기본 팩(10장) | **M1** |
| 6 | 3 | 18 | 디자인 시스템·내비·시작·온보딩 | 토큰·컴포넌트·S00·S01~S03 | |
| 7 | 3 | 21 | 홈 | 요약 계산·표지·범주·복습·이어하기·새 세션 확인 | |
| 8 | 3 | 24 | 학습 상태·제스처 상태 기계 | `LearnReducer`, `CardGestureStateMachine`, ViewModel | |
| 9 | 3 | 27 | 카드 더미·애니메이션 | 학습 화면 UI(스와이프·스탬프·비행·더미·넛지) | |
| 10 | 3 | 30 | 답 띠·음성 | ExoPlayer 컨트롤러, 답 띠, 예문 다이얼로그 | |
| 11 | 3 | 33 | 학습 화면 완성 | Undo·스킵·확대·나가기·신고(메일)·실패 처리 | |
| 12 | 3 | 36 | 결과·세션 수명 | 결과 화면·놓친 카드·이어하기·정리 | **M2** |
| 13 | 3 | 39 | 설정·개인정보·디버그 도구 | S40~S42, 분석 동의 게이트, 디버그 메뉴 | |
| 14 | 3 | 42 | UI 문자열 리소스화·영어 확정 | strings.xml, 린트·번역 게이트, 의사 로케일 | **M3** |
| 15 | 3 | 45 | 일본어·글꼴·언어 전환 | ja 문구·카드, 글꼴·줄바꿈, 전환 흐름 | **M4** |
| 16 | 3 | 48 | 콘텐츠 갱신 | WorkManager·다운로드·원자적 설치·갱신 UI | |
| 17 | 3 | 51 | 접근성·복원력 | TalkBack·큰 글꼴·복구 화면·프로세스 복원 | |
| 18 | 3 | 54 | 성능·보안·분석 이벤트 | Baseline Profile·벤치·R8·네트워크 보안 | |
| 19 | 3 | 57 | 콘텐츠 파이프라인·20장 활성화 | 제작 스크립트, 대기 10장 활성화, 검증 CI | |
| 20 | 2 | 59 | 출시 준비·회귀 | 내부 테스트 트랙, 최종 동등성 검사 | **M5** |
| — | 6 | 65 | 버퍼 | Phase 초과분 흡수 | |

Phase 20만 2 MD(총 59 MD). 버퍼는 Phase 단위 초과를 **다음 Phase로 밀지 않고** 흡수하는 데 쓰되, 소진 시 일정 재산정을 기록한다.

---

## 4. Phase 상세

각 Phase는 동일한 형식이다: **목표 · 선행 · Red 테스트(먼저 작성) · 작업(MD) · 산출물 · 완료 조건(DoD) · 시연 · 위험**. 테스트 ID는 [설계서 14장](IMPLEMENTATION-DESIGN.md#14-테스트-케이스-카탈로그)이다.

### Phase 1 — 프로젝트 기반·CI·아키텍처 가드 (3 MD) — ✅ JVM 범위 완료 / Android 셸은 Phase 1b로 이월

| 항목 | 내용 |
|---|---|
| 목표 | 이후 모든 작업이 테스트 우선·경계 준수로 진행될 수 있는 빈 앱과 파이프라인 |
| 선행 | 없음 |
| Red 테스트 | Konsist: `:core:domain`의 `android.*` import 0건, `feature`→`data` 참조 금지, 금지 API(`LocalDate.now()` 등) 0건 |
| 작업 | ① Gradle 멀티모듈·Version Catalog·Convention Plugin (1.0) ② `:core:domain`(순수 JVM)·`:core:testing`(FakeClock·FakeIdGenerator·TestDispatchers·빌더) (0.5) ③ ktlint·detekt·커스텀 Lint(하드코딩 문자열) (0.5) ④ CI(PR 단계: 빌드·린트·단위·Konsist) (0.5) ⑤ Hilt 골격, `Clock`·`IdGenerator`·`AppDispatchers` 주입, 디버그 `pseudoLocalesEnabled` (0.5) |
| 산출물 | 빌드되는 빈 앱, CI 녹색, 아키텍처 규칙 테스트 |
| DoD | 위반 코드를 의도적으로 넣으면 CI가 실패한다(규칙 검증). 설계서 2장 모듈 표와 폴더 구조 일치 |
| 시연 | CI 로그, 빈 앱 실행 |
| 위험 | 모듈 과분할 → 설계서 모듈 목록 외 추가 금지 |

**실행 결과 (2026-10-14)**

| 항목 | 상태 |
|---|---|
| 멀티모듈(`:core:domain`, `:core:testing`, `:architecture-tests`)·Version Catalog·`buildSrc` 컨벤션 플러그인 | ✅ |
| 포트: `IdGenerator`, `AppDispatchers`, `Logger`(+`NoopLogger`), `CurrentTime`(시계 주입) | ✅ |
| 테스트용 어댑터: `FakeClock`, `SequentialIdGenerator`, `TestAppDispatchers`, `RecordingLogger` | ✅ |
| 구조 규칙(Konsist) 6종 + **위반 픽스처로 규칙 자체를 검증** | ✅ |
| ktlint(실패 시 빌드 차단), `allWarningsAsErrors` | ✅ |
| CI 워크플로(`.github/workflows/android-ci.yml`, JVM 모듈) | ✅ 작성 (GitHub에서 미실행) |
| 테스트 | **36개 통과** (`./gradlew build`) — 코드 리뷰 수정 포함 |
| detekt, 하드코딩 문자열 Android Lint | ⏳ **이월**: detekt는 Kotlin 2.4 호환 버전을 Phase 1b에서 확인 후 도입(미검증), Lint는 Android SDK 필요 |
| Android `:app` 셸(AGP 9.4.1·Compose), 수동 조립 루트 `AppContainer`, 의사 로케일(debug) | ✅ **Phase 1b 완료**(아래) |

**Phase 1b 실행 결과 (2026-10-14)**

| 항목 | 상태 |
|---|---|
| Android SDK 설치(cmdline-tools, platform-tools, platform 36·37.0, build-tools 36.0.0) | ✅ 공식 저장소, SHA-1 검증 |
| `:app`: AGP 9.4.1 + Kotlin 2.4.21 + Compose(BOM 2026.09), minSdk 26, compileSdk 37 | ✅ `./gradlew clean build` 성공, debug APK 생성 |
| 조립 루트 `AppContainer` + 어댑터 `UuidIdGenerator`, `DefaultAppDispatchers`, `DeviceClock` | ✅ 테스트 우선 |
| 하드코딩 UI 문자열 금지 규칙(Konsist, 위반 픽스처로 검증) | ✅ (Android Lint 커스텀 규칙 대신) |
| Hilt | ❌ **채택 안 함** — ADR-17 |
| 테스트 | **51개 통과** |
| 알려진 제약 | 프로젝트 경로에 한글이 있어 `android.overridePathCheck=true` 사용(현재까지 문제 없음). CI의 Linux 경로에서는 불필요 |

### Phase 2 — 복습·세션 계획 규칙 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | `domain.js`의 학습 규칙을 Kotlin으로 이식해 동일 결과를 보장 |
| 선행 | P1 |
| Red 테스트 | DOM-01~14, SES-01~14, PROP-03, PROP-04, `domain.test.cjs`의 모든 단언을 Kotlin으로 옮긴 호환 테스트 |
| 작업 | ① 모델(`CardId`·`Progress`·`Session`·`Rating`·`Category`…) (0.5) ② `ReviewScheduler` + DOM 케이스(경계·시간대·시계 되돌림) (1.0) ③ `SessionPlanner`(복습 정렬·신규 시드 셔플·요청 ID 정규화·필터) + SES 케이스 (1.0) ④ Kotest property 설정, PROP-03·04 (0.5) |
| 산출물 | 순수 도메인 규칙 + 테스트 |
| DoD | 도메인 줄 커버리지 ≥ 95%, HTML 호환 테스트 100% 통과, 시계·`Locale.getDefault()` 직접 호출 0 |
| 위험 | HTML은 신규 카드를 셔플하지 않음(PRD는 셔플) → 설계서 ADR-14에 따라 시드 셔플로 구현, 차이를 테스트 이름에 명시 |

**Phase 2 실행 결과 (2026-10-14) — ✅ 완료**

| 항목 | 상태 |
|---|---|
| 모델(`CardId`·`Progress`·`Card`·`Rating`·`Category`·`CategoryFilter`·`SessionMode`), `ReviewScheduler`, `SessionPlanner` | ✅ |
| DOM-01~14, SES-01~15, HTML 호환(`domain.test.cjs`), property 3종(I3·I5·I6, 계획 불변식) | ✅ 테스트 우선 |
| 테스트 | **88개 통과**(`./gradlew build`) |
| 리뷰 수정 R8 | 진도 레코드의 `cardId`가 키와 다르면 세션에 외부 ID가 섞이던 결함 → 카탈로그 카드 ID만 사용 |
| **Phase 4로 이월** | 저장소 매퍼는 DB의 잘못된 값(음수 `consecutiveKnown`, 알 수 없는 enum, 깨진 날짜)을 **예외 없이** 처리해야 한다(`Progress`는 음수를 거부함). 손상 행은 건너뛰고 로그만 남기는 방침 + 테스트(REP) |

### Phase 3 — 세션 상태·평가·취소 로직 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | 저장소 없이 메모리에서 평가·취소·스킵·결과 상태가 모두 올바르다 |
| 선행 | P2 |
| Red 테스트 | RAT-01~05, RAT-07~15(저장소 비의존 부분), PROP-01·02, 계약 테스트 스위트 `LearningRepositoryContract` 작성 |
| 작업 | ① `SessionReducer`/파생 값(커서·집계) 및 불변식 I1~I9 (1.0) ② 유스케이스: `StartSession`, `RateCard`(expectedCardId·멱등), `UndoRating`, `SkipCard`, `FinalizeSession`, `AbandonSession` (1.0) ③ `InMemoryLearningRepository`(Fake) + 계약 테스트 (0.5) ④ 오류 타입(`RateError` 등)·`Result` (0.5) |
| 산출물 | 도메인 유스케이스·Fake·계약 테스트 |
| DoD | PROP-01·02(수천 시퀀스) 통과, 변이 테스트(PIT) 초기 점수 ≥ 70% |
| 위험 | 취소 로직 복잡 → 이벤트에 `previous` 진도를 저장하는 설계를 변경하지 않는다 |

**Phase 3 실행 결과 (2026-10-14) — ✅ 완료**

| 항목 | 상태 |
|---|---|
| `Session`·`RatingEvent`·`SessionView`, 파생 규칙 `SessionRules`(커서·집계·상태), `DomainResult` | ✅ |
| 포트 `LearningStore`(트랜잭션 저장) — 로직은 도메인, 어댑터는 저장만(ADR-19) | ✅ |
| 유스케이스: `StartSession`, `RateCard`(기대 카드·멱등), `UndoRating`(단일 단계, ADR-20), `SkipCard`, `FinalizeSession`, `AbandonSession`, `ResumeSession`, `RecoverSessions`, `LoadSession` | ✅ |
| `InMemoryLearningStore`, `FaultInjectingLearningStore`, **`LearningStoreContract`**(Room 어댑터가 Phase 4에서 재사용) | ✅ |
| RAT-01~18, SES-15, PROP-01·02(불변식 I1·I2·I7·I8·I9, 평가→취소 항등) | ✅ |
| 테스트 | **151개 통과** |
| 리뷰 수정 | R9 `StartOutcome`(암묵 완료·중단 세션 보고 → 완료 이벤트 중복/누락 방지), R10 취소 포인터의 소속 세션 검증, R11 `LoadSession.open()` 예외 방어 |
| **중대 발견** | 값을 반환하는 `@Test`(`fun x() = runBlocking {…}`)를 JUnit이 **조용히 건너뜀** → Phase 2 property 테스트가 한 번도 실행되지 않았음. 전부 `: Unit`으로 수정하고 `:architecture-tests`에 방지 규칙 추가. 수정 후 전부 실제 실행·통과 확인 |
| **Phase 4로 이월** | Room 어댑터는 `LearningStoreContract`를 상속해 통과해야 함. 매퍼는 `Session`의 빈 카드 목록·`Progress`의 음수 등 도메인 생성자가 거부하는 DB 값을 예외 없이 처리(해당 행 건너뜀 + 로그) |

### Phase 4 — Room·DataStore·진도 초기화 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | NFR-04: 강제 종료·실패에서 손실·중복 0 |
| 선행 | P3 |
| Red 테스트 | REP-01~04, RAT-06(트랜잭션 롤백), RAT-15(동시 평가), SES-15, MIG-01~03, `LearningRepositoryContract`를 Room 구현에 실행 |
| 작업 | ① 엔티티·DAO·변환기·스키마 내보내기 (0.75) ② 평가·취소·스킵 단일 트랜잭션 + `Mutex` 직렬화 (1.0) ③ 부분 유니크 인덱스(Callback), 마이그레이션 테스트 기반 (0.5) ④ DataStore 설정(온보딩·범주·언어·동의), 진도 초기화 (0.5) ⑤ `fallbackToDestructiveMigration` 금지 검사 (0.25) |
| 산출물 | `:core:data`의 리포지토리 구현 |
| DoD | Fake와 Room이 **같은 계약 스위트**를 통과, 예외 주입 시 부분 쓰기 0 |
| 위험 | Room이 부분 인덱스 미지원 → `Callback.onCreate/onOpen` SQL로 생성(설계서 4.1) |

**Phase 4 실행 결과 (2026-10-17) — ✅ 완료**

| 항목 | 상태 |
|---|---|
| `:core:data`, Room `LearningDatabase`·DAO·매퍼·`RoomLearningStore` | ✅ 도메인 변경 없이 포트 구현, DB 단위 Mutex + `withTransaction` |
| REP-01~04, RAT-06·15, SES-15 | ✅ 공통 `LearningStoreContract` 14개를 Robolectric에서 실제 상속 실행. 재열기·Undo 스냅샷·동시 평가·초기화 롤백·SQL 부분 인덱스 검증 |
| MIG-01~03·마이그레이션 누락 시 원본 보존 | ✅ 컴파일러가 생성한 v1·v2·v3 JSON 커밋, `MigrationTestHelper` 및 실제 production builder 경로 검증. ADR-21 |
| 손상 행·설정 | ✅ 음수·깨진 날짜·알 수 없는 enum·빈 세션·부분 prev 값은 건너뛰고 로그. DataStore 5개 키·재열기·초기화 후 설정/콘텐츠 유지 |
| 앱 연결·구조 검사 | ✅ `AppContainer`에서 Room·DataStore 조립. 파괴적 마이그레이션 금지 및 data 테스트 반환값 검사 추가 |
| TDD | ✅ 구현 부재로 테스트 컴파일 실패(Red) 확인 후 구현. 계약이 검출한 `@Upsert`의 중복 거부 실패는 명시적 Insert/Update로 해결 |
| 커밋 → 리뷰 → 보강 → 커밋 | ✅ `52ee772` → 자체 코드 리뷰 → 초기화 실패 원자성·실제 마이그레이션 인덱스 복원 회귀 검증 보강 → `94a172a`. 추가 명백한 동작 결함 없음 |
| 최종 검증 | ✅ 별도 `ktlintFormat` 후 `./gradlew build` 성공. **182개 테스트 통과**, debug/release APK 생성, 의존성 SHA-256 검증 |
| 환경 확인 | 실제 SDK는 `[redacted]`. 로컬 `sdk.dir` 설정, 기존 수락된 라이선스로 platform 37.0·build-tools 36.0.0 설치. `local.properties`는 미커밋 |

### Phase 5 — 콘텐츠 팩·로케일 해석 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | 검증된 카드(영·일 필드 포함)를 로케일에 맞게 제공 |
| 선행 | P4 |
| Red 테스트 | CNT-01~14, CNT-22, L10N-01~05, L10N-12·13 |
| 작업 | ① 카드 JSON 스키마·`PackValidator`(경로 정규화·체크섬·focus 범위) (1.0) ② `PackLoader`·`ContentRepository`(기본 팩 assets) (0.5) ③ 이미지 WebP·음성 Ogg 변환 스크립트, 현 10장 기본 팩 생성 (0.5) ④ `LocaleResolver`·`CardLocalizer`(카드 단위 폴백·이벤트) (0.75) ⑤ Gradle `verifyContent` 태스크 (0.25) |
| 산출물 | 기본 팩 10장(en 해설 + ja 초안 필드 구조), 검증 태스크 |
| DoD | 잘못된 팩 12종 전부 거부, `verifyContent`가 CI에서 실행됨 |
| 마일스톤 | **M1** — UI 없이 규칙·저장·콘텐츠가 테스트로 보증됨 |

**Phase 5 실행 결과 (2026-10-17) — ✅ 구현 완료 / 콘텐츠 발행 검수 대기**

| 항목 | 상태 |
|---|---|
| 카드 모델·스키마·`PackValidator`·파일 소스·`PackLoader`·`ContentRepository` | ✅ 앱과 빌드가 같은 검증기 사용. UTF-8/엄격 JSON·중복 키·깊이·필수 필드·ID·revision·focus·경로/심볼릭·체크섬·크기·WebP/Ogg·검수 메타데이터·로케일 범위 검증 |
| CNT-01~14·22, L10N-01~05·12·13 | ✅ 잘못된 팩·사용자 언어 우선·지원 언어 순서·카드 전체 폴백·초안 비노출·폴백 이벤트·철회 카드 제외 |
| 기본 10장 팩·변환 도구 | ✅ 1440×1080 WebP + Typecast 지선 24 kHz 모노 Vorbis/Ogg, **2,503,728 bytes**(manifest 제외). 원본 체크섬·도구 해시 보존. 재생성 결과 동일 확인 |
| 사람 검수 게이트(ADR-22) | **영·일 모두 `draft` 유지.** 검수자·검수일은 만들지 않음. 학습용 카탈로그는 현재 0장. 편집용 한국어 브리프는 배포 팩에서 제거. Phase 15 전에 실제 검수 서명을 받아 발행해야 함 |
| Gradle `verifyContent`·구조 검사 | ✅ `:core:data:check`에 연결. 구조 검사가 새 소스를 놓치던 `UP-TO-DATE` 문제를 임시 위반으로 재현 후 Gradle 소스 입력 추적 수정, 위반 검출 확인 후 임시 파일 제거 |
| TDD·커밋 → 리뷰 → 수정 → 커밋 | ✅ 미구현 Red → 구현 `b797478` → 리뷰에서 Windows CRLF/Git LF에 따른 커밋 팩 체크섬 불일치 발견 → 재현 테스트 Red → LF 고정·자산 binary 지정 → `e9ce832` |
| 최종 검증 | ✅ `ktlintFormat` 후 `./gradlew build` 성공. **Android 207개 + Python 1개 테스트 통과**. 스테이징된 Git blob 21개를 manifest의 크기·SHA-256과 직접 대조해 전부 일치 확인 |
| 다음 범위 | Phase 6 UI·온보딩은 계속 진행. 실제 콘텐츠 발행은 Phase 15 사람 검수 게이트, 팩 압축 해제·원자적 설치/교체는 Phase 16 |

### Phase 6 — 디자인 시스템·내비게이션·시작·온보딩 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | HTML의 시각 언어를 Compose로 옮기고 첫 실행 흐름(F-01·F-02)을 완성 |
| 선행 | P5 |
| Red 테스트 | UI-29(온보딩 중단 후 재실행), A11Y-04(터치 48dp)·A11Y-05(대비) 기초, 토큰 단위 테스트, 스냅샷 기준 확립 |
| 작업 | ① 토큰(색·형태·타이포·그림자), 폰트 번들(Plus Jakarta Sans·Pretendard), 두 번째 테마(디버그 전용 플래그) (0.75) ② 컴포넌트: 알약 버튼·칩·태그·분할 진행 바·토스트 호스트·다이얼로그·시트·아이콘 (1.0) ③ 내비게이션·`StartupViewModel`(S00 로딩·복구 골격) (0.5) ④ 온보딩 3단계·Skip·Back·단계 저장 (0.5) ⑤ **HTML 기준 스크린샷 수집**(`browser-check.cjs`로 360×800 골든 이미지) (0.25) |
| 산출물 | 디자인 시스템, 온보딩 동작 |
| DoD | 온보딩 화면이 HTML과 시각 비교에서 허용 오차 내, 대비 4.5:1 |
| 위험 | HTML 시각 값(예: `-0.03em` 자간)은 일본어에서 달라짐 → 토큰에 로케일별 재정의 자리를 둔다 |

**Phase 6 실행 결과 (2026-10-17) — ✅ 완료**

| 항목 | 결과 |
|---|---|
| 구현 | `:core:designsystem`·`:feature:onboarding`, Peach/Ink 토큰·공통 컴포넌트, 수동 조립한 Startup/Onboarding ViewModel과 내비게이션, en/ja 온보딩 3단계·단계 저장·재소개·개인정보 |
| TDD | 중단 후 복구·저장 실패·중복 입력·재소개·큰 글씨 스크롤·대비·터치 영역·시작 실패 재시도, HTML/네이티브 스냅샷 기준 검증 |
| 시각 검증 | HTML 360×800 3장·위치 지표와 네이티브 3장 커밋. 네이티브 픽셀 차이 ≤1%, HTML 평균 RGB 오차 ≤5%, 버튼 위치/높이 ≤2dp, 사진 위치 ≤8dp·크기 ≤1dp. 플랫폼 글꼴 메트릭 차이는 디자인 시스템 README에 명시 |
| 폰트 | 공식 Git blob·도구 wheel 체크섬 검증, OFL 동봉. 수정한 Pretendard는 예약 이름을 피한 Hannun Korean으로 변경하고 출처·재현 도구 기록 |
| 1차 커밋 | `8c5bf54` Build Compose design system and persistent onboarding flow |
| 코드 리뷰·수정 | 초기 설정 읽기 실패 후 단계 덮어쓰기, 복수 시스템 로케일 해석, 수정 폰트의 잔존 PostScript 이름, 큰 글씨 개인정보 Back 접근을 재현 테스트 후 수정. 런타임 콘텐츠 검증은 영어 발행 카드의 일본어 fallback을 허용하고 CI 검수는 엄격하게 유지 |
| 수정 커밋 | `2c2bb11` Harden onboarding recovery and locale handling |
| 최종 검증 | `ktlintFormat` 별도 실행 후 `./gradlew build` 성공, Android 227개·Python 2개 테스트 통과. 스냅샷은 자동 갱신 없이 통과 |
| 다음 범위 | Phase 7 홈으로 진행. 실제 콘텐츠·일본어 문구 사람 검수 게이트는 Phase 15에 유지 |

### Phase 7 — 홈 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | F-03~F-10 |
| 선행 | P6 |
| Red 테스트 | UI-28(오늘 0장 → Practice again), E2E-04·05 일부, `GetHomeSummary` 단위(`min(10,…)`, 범주 기준, 진도는 범주 무관), 새 세션 확인 흐름 |
| 작업 | ① `GetHomeSummary`·HomeViewModel(MVI) (0.75) ② 표지 카드(사진·헤드라인 변형)·범주 칩·복습 카드·진도 바·오프라인 표시 (1.0) ③ 이어하기 카드·새 세션 확인 다이얼로그(`Resume previous`/`Start new`/`Cancel`) (0.75) ④ 시작 모드별 세션 생성 → 학습 라우트 연결(자리표시 화면) (0.5) |
| 산출물 | 동작하는 홈 |
| DoD | 홈 시각 비교 통과, 범주 선택이 재시작 후 유지됨, 활성 세션 시 새 학습은 반드시 확인 다이얼로그 |

**Phase 7 실행 결과 (2026-10-18) — ✅ 완료**

| 항목 | 결과 |
|---|---|
| 구현 | `GetHomeSummary`·`:feature:home` MVI, 사진 표지·학습/연습 변형·HTML 기준 5개 범주·복습·전체 진도·로컬 자산 안내·이어하기·새 세션 확인, 실제 저장된 세션의 학습 라우트 연결 |
| TDD | 범주별 today 최대 10장·전체 due 수·범주 무관 전체 진도·철회 ID 제외, 선택 저장·재생성·실패, 확인/취소/교체/재개·중복 입력, 콘텐츠 실패 재시도·날짜 갱신, 빈 발행 목록·큰 글씨·비활성 semantics |
| 통합·시각 | Room·DataStore·검증 팩 로더로 홈→학습→홈→교체 취소→이어하기 통과. HTML 홈 기준 1장과 네이티브 첫 방문/연습/빈 목록/이어하기 4장 커밋. 네이티브 픽셀 차이 ≤1%, 첫 방문 HTML 평균 RGB 오차 ≤5%, 사진·주 버튼 세로 위치 ≤8dp |
| 1차 커밋 | `6dee901` Implement home summary and guarded session navigation |
| 코드 리뷰·수정 | 외부 세션 생성 뒤 갱신 실패 시 동작하지 않는 확인창, 외부 종료 뒤 남는 이어하기 카드의 재현 테스트를 먼저 작성해 수정. 철회 카드 재개 거부 규칙을 `ResumeSession` 도메인 유스케이스로 이동하고 저장 상태 불변 검증 |
| 수정 커밋 | `e0c4cbf` Recover home safely when active sessions change |
| 최종 검증 | `ktlintFormat` 별도 실행 후 `./gradlew build` 성공. Android 247개·기존 Python 2개 테스트 통과. 기존 온보딩 통합 테스트는 새 홈의 설정→소개 동선으로 갱신. 네이티브 기준 자동 갱신 없이 전체 검사 통과 |
| 남은 범위 | 학습 라우트는 계획대로 자리표시 화면이며 Phase 8~10에서 카드 조작을 구현. 실제 콘텐츠는 사람 검수 전 0장이므로 빈 상태가 기본. 사람 검수자 정보는 테스트 메모리 외에 생성하지 않음 |

### Phase 8 — 학습 상태·제스처 상태 기계 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | UI 없이 학습 화면의 **전이표와 제스처 규칙**이 전부 증명됨 |
| 선행 | P7 |
| Red 테스트 | GES-01~15, `LearnReducer` 전이표 전 항목(설계서 7.2) 100% 분기, 배리어(`saved`×`flightDone`) 4조합, 토큰 무효화 |
| 작업 | ① `CardGestureStateMachine`(탭 8dp·잠금 12dp·1.3비·확정 20%[56,96]·세로 취소·다중 포인터 무시) (1.0) ② `LearnState/Intent/Effect`·`LearnReducer`(Committing 배리어·Returning·답 띠 토큰) (1.0) ③ `LearnViewModel`: 유스케이스 연결, Effect 채널, 답 띠 타이머(주입 스코프) (0.75) ④ 시간·진행 가상 시간 테스트 하네스 (0.25) |
| 산출물 | 순수 로직 + ViewModel 테스트 |
| DoD | Reducer 전이표 분기 커버리지 100%, 가상 시간으로 4초 타이머 결정론 검증 |
| 위험 | 상태 폭증 → 드래그 `dx`를 상태에 넣지 않는다(설계서 7.1) |

**Phase 8 실행 결과 (2026-10-18) — ✅ 완료**

| 항목 | 결과 |
|---|---|
| 구현 | `:feature:learn`의 순수 `CardGestureStateMachine`·`LearnReducer`·`LearnState/Intent/Effect`, UI 스코프 주입 ViewModel과 기존 평가·Undo·스킵 유스케이스 연결 |
| TDD | GES 거리·1.3배 방향 잠금·물리 방향·다중 포인터·소비/비활성 입력·확정 후 잠금, 저장×비행 배리어·중복/오래된 콜백·실패 복귀·Undo·스킵·부가 동작·전이 조합 불변식. 실제 저장 롤백/재시도, 가상 시간 4초·새 띠 교체·백그라운드·라우트 정리 |
| 커버리지 | JaCoCo 0.8.14로 최종 **LearnReducer 분기 170/170 = 100%** 측정. `verifyLearnCoverage`를 전체 `check`에 연결하고 클래스가 없는 빈 보고서 차단. 전체 모듈 커버리지와 구분 |
| 의존성 검증 | 공식 릴리스에서 JDK 25 지원 확인, 실행 전 SHA-256 고정, Maven Central 게시 체크섬과 JaCoCo 9개 아티팩트 대조. 도구는 테스트 전용 |
| 1차 커밋 | `35e2d04` Implement deterministic learning gestures and state transitions |
| 코드 리뷰·수정 | 초기 로딩 중 시스템 동작 줄이기 유실과 이동 요청 직후 새 평가/중복 이동 허용을 재현 테스트 후 수정. 종료 세션 카드 노출도 선행 테스트로 차단 |
| 수정 커밋 | `97a2151` Preserve motion settings and lock pending learning exits |
| 최종 검증 | `ktlintFormat` 별도 실행 후 `./gradlew build` 성공. Android 279개·기존 Python 2개 테스트 통과. 분기 기준도 전체 빌드에서 통과 |
| 다음 범위 | Phase 9의 실제 Compose 카드 더미·포인터 소비·애니메이션·키보드·하단 버튼. GES-15 실제 자식 버튼 소비는 네이티브 UI에서 추가 검증. 현재 학습 라우트는 자리표시 화면 |

### Phase 9 — 카드 더미·애니메이션 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | F-11~F-18, F-21(버튼), F-22, F-43 — **CP-002 HTML과 같은 손맛** |
| 선행 | P8 |
| Red 테스트 | UI-01~10, UI-26(동작 줄이기), UI-27(360×640), UI-30(한국어 폰트), 드래그 중 리컴포지션 0 검사 |
| 작업 | ① `CardStack`: 앞 카드+뒤 2장, `graphicsLayer` 람다로 추종·회전·스탬프·더미 상승 (1.0) ② 카드 내용: 태그·확대 버튼·사진 cover·학습 영역 테두리·한국어·힌트·스와이프 칩 (0.75) ③ 날아가기 240ms·다음 카드 상승 280ms·넛지 420ms·복귀 스프링, 배리어 연동 (0.75) ④ 하단 줄(⋯·Again·🔊·Got it)·키보드·분할 진행 바·동작 줄이기 (0.5) |
| 산출물 | 평가가 저장되는 학습 화면(음성·답 띠 제외) |
| DoD | 설계서 부록 A 수치와 일치, 프레임 드롭 < 5%(수동 측정 1차), HTML 대비 스냅샷 승인 |
| 위험 | 드래그 중 리컴포지션 → `Modifier.offset` 금지, 프로파일로 확인 |

**Phase 9 실행 결과 (2026-10-18) — 구현·자동 검증 완료, 실기기 프레임 측정 대기**

| 항목 | 결과 |
|---|---|
| 구현 | 실제 Compose 학습 라우트, 앞 카드+다음 사진 2장, GPU 레이어 추종·회전·스탬프·상승, 240/280/420ms·복귀 스프링, 물리 방향 버튼·키보드, 진행 바, 시스템 동작 줄이기 실시간 반영 |
| TDD | 모션 수치·자식 확대 버튼의 입력 소비·취소 후 원상 복귀·RTL 물리 방향·드래그 중 카드 리컴포지션 0·실제 뒷 카드 노출·동작 줄이기의 프레임 대기 없는 완료·360×640/글꼴 200%·한국어 폰트와 ko locale을 선행 테스트로 검증 |
| 시각 검증 | 격리 Chrome의 HTML 360×800 기준과 네이티브 스냅샷 비교. 사진 x35/y151/290×422, 한국어 y587, 하단 버튼 y738; 주요 위치 허용 2dp. 전체 RGB 평균 오차 2.035%(허용 5%). 네이티브 기준 이미지 직접 확인 후 고정, 전체 빌드에서는 자동 갱신하지 않음 |
| 의존성 | Coil 3.6.3 공식 릴리스 확인, 새 Coil 아티팩트 12개를 Maven Central 게시 체크섬과 대조. 네트워크 이미지 모듈 없이 공용 로더·요청 크기 제한·메모리 캐시 사용 |
| 1차 커밋 | `507ff7a` Build the native learning card stack and animations |
| 코드 리뷰·수정 | 초기 로딩 실패 후 나가기 무시, 스킵 저장 중 복구 버튼 활성, 결과 이동 시 마지막 답 토스트 소실을 각각 Red로 재현. 중복 나가기 잠금과 로딩 취소, 복구 버튼 비활성, 라우트 밖 토스트 수명으로 수정 |
| 수정 커밋 | `a2bbb84` Keep learning recovery and final answer feedback reliable |
| 최종 검증 | `ktlintFormat` 별도 실행 후 `./gradlew build` 성공. Android 296개·기존 Python 2개 회귀 기준 유지. LearnReducer 170/170 분기 검사와 스냅샷 회귀 통과 |
| 실기기 게이트 | adb 연결 기기 0대여서 프레임 드롭 <5% 수동 측정은 미실시. 리컴포지션 0 검사는 실기기 GPU 측정의 대체가 아님. Phase 18 실기기 성능 검증에 잔여 항목으로 유지 |
| 다음 범위 | Phase 10 답 띠·음성. 확대·신고·완전한 나가기 우선순위는 Phase 11, 결과 화면은 Phase 12 예정. 사람 검수 없는 콘텐츠는 계속 draft |

### Phase 10 — 답 띠·음성 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | F-19·F-20·F-23 |
| 선행 | P9 |
| Red 테스트 | AUD-01~05, UI-11~13, UI-17(토큰 교체), UI-18(이탈 정리) |
| 작업 | ① `:core:audio`: ExoPlayer 1개·오디오 포커스·상태 Flow·다음 카드 프리페치 (1.0) ② 하단 🔊 듣기/정지, 평가·이동·백그라운드 시 정지, 오류 문구(TTS 대체 금지) (0.5) ③ `AnswerStrip` UI: 등장 300ms·4초·퇴장 250ms·교체·취소, 비차단 (1.0) ④ 답 띠 🔊·예문 다이얼로그(`Use it out there`) (0.5) |
| 산출물 | 음성·답 띠 포함 학습 화면 |
| DoD | 동시 재생 0, 평가 직후 재생 정지, 답 띠가 새 평가를 지우지 않음 |
| 위험 | WAV 용량 → 빌드 파이프라인에서 Ogg 변환(P5) 확인, 지연 P95 ≤ 500ms는 P18에서 측정 |

**Phase 10 실행 결과 (2026-10-18) — ✅ 구현·자동 검증 완료**

| 항목 | 결과 |
|---|---|
| 구현 | `AudioPlayer` 포트·상태 Flow, `:core:audio` 단일 ExoPlayer·MEDIA/SPEECH·자동 포커스, 재생 교체 세대 토큰, 준비/재생/정지/오류, 다음 파일 헤더 4096바이트 I/O 프리페치. 답 띠 썸네일·색/형태·한국어/뜻·독립 발음·예문 다이얼로그, 300ms 등장·250ms 퇴장·기존 4초 토큰 타이머 연결 |
| TDD | AUD-01~05의 교체·오래된 콜백·명시 정지·파일 오류·포커스 상실·이어폰 분리, 실제 라우트 평가 직후 정지·백그라운드 정지·자동 재개 없음·이탈 시 해제. UI-11~13/17/18의 기존 가상 시간 계약을 유지하고 실제 답 띠 액션·예문·오류 중 평가 지속을 검증 |
| 시각·동작 줄이기 | 360×640·글꼴 200%에서 답 띠·음성·두 평가 버튼을 검증하고 렌더 이미지를 직접 확인. 중복 상단 카테고리 잘림을 재현 후 카드 태그로 정보 유지. 동결 애니메이션 시계에서 0ms AnimatedContent의 잔류를 재현해 동작 줄이기는 직접 합성/제거하도록 수정. 기존 HTML/네이티브 카드 기준은 갱신 없이 통과 |
| 의존성 | 공식 Media3 1.11.1 확인. Media3 14개·추가 전이 의존성 10개 아티팩트의 고정 SHA-256을 Google Maven/Maven Central 게시 체크섬과 대조. 시스템 TTS·두 번째 플레이어·원격 음성 생성 없음 |
| 1차 커밋 | `c1b997b` Add single-player audio and accessible answer feedback |
| 코드 리뷰·수정 | HTML의 전역 음성 토글과 달리 다른 카드로 재생을 교체하던 동작, 답 띠 만료 후 정지 버튼 소실, 예문 창을 열어도 음성이 계속되는 동작을 실제 라우트/네이티브 테스트로 Red 재현. 모든 음성 버튼의 정지 동작을 통일하고 Reducer에서 예문 전에 StopAudio 발행 |
| 수정 커밋 | `c8d3114` Keep audio controls and example dialogs consistent |
| 최종 검증 | `ktlintFormat` 별도 실행 후 `./gradlew build` 성공. Android 313개·기존 Python 2개 회귀 기준 유지. LearnReducer 170/170 분기 검사 통과. Windows 캐시 이동 충돌은 해당 스타일 실행만 `--no-build-cache`로 해결했으며 최종 전체 빌드는 일반 설정으로 통과 |
| 실기기 게이트 | 실제 통화 중 오디오 포커스 상실과 시작 지연 P95≤500ms는 연결 기기가 없어 미측정. 자동 테스트의 Player 이벤트 검증과 구분하여 Phase 18 검증으로 유지 |
| 다음 범위 | Phase 11 확대·신고·오류 복구·뒤로가기 우선순위. 결과 화면과 세션 확정은 Phase 12 |

### Phase 11 — 학습 화면 완성 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | F-17·F-24~F-29, S-04 |
| 선행 | P10 |
| Red 테스트 | UI-14~16, UI-19, UI-20, UI-22, UI-23, UI-25, GES-16, E2E-06 |
| 작업 | ① Undo(답 띠 제거·이전 카드 복원)·스킵·이미지 오류(Retry/Skip) (0.75) ② 사진 확대 오버레이(1~4배·더블탭·클램프·Reset·평가 비활성) (0.75) ③ 나가기 확인(S23)·뒤로가기 우선순위·Committing 중 뒤로 무시 (0.5) ④ 신고 시트: 유형 선택·`mailto:` Intent·메일 앱 없음 대체·카드 참조 복사·`<queries>` (0.75) ⑤ 저장 실패 배너·재시도 (0.25) |
| 산출물 | CP-002 HTML의 학습 화면 기능 전체 |
| DoD | 확대 닫은 뒤 카드·답 띠 상태 유지, 구성 변경 중 중복 평가 0 |

**Phase 11 실행 결과 (2026-10-18) — ✅ 구현·자동 검증 완료**

| 항목 | 결과 |
|---|---|
| 구현 | 전체 화면 확대 1~4배·더블탭·팬 클램프·Reset·저장 가능한 상태, 배경 입력 잠금·열린 창 우선 뒤로 가기·확대 버튼 초점 복원. 평가/Undo/Skip 저장 실패의 명시적 재시도·새 토큰, 카드 불일치 시 저장 상태 재조회 |
| 신고 | 유형 선택 전 비활성, 실제 카드 리비전·팩·앱·언어 참조 복사, 선택적 지원 주소의 SENDTO 초안·메일 앱 부재 대체·클립보드 어댑터·좁은 mailto queries. 주소가 없는 현재 HTML의 복사 기본값 유지(ADR-23), 외부 발송 없음 |
| TDD | 확대 미구현·재시도 미구현·카드 불일치·신고 미구현을 실제 Red 확인 후 구현. UI-14/19/20/22/23/25·GES-16·E2E-06 회귀: 확대 상태 복원, 입력 잠금, Undo 후 답 제거와 유효 이벤트 0, 저장 중 뒤로 무시, 이미지 Skip 분모 감소·평가 불변. 기존 중복 입력·구성 수명·저장/비행 배리어 검사 유지 |
| 1차 커밋 | `9cf63f8` Complete learning zoom reports and explicit storage recovery |
| 코드 리뷰·수정 | 드래그 도중 확대를 열면 카드가 이동한 채 남는 문제와 뒤로 가기로 확대 종료 시 초점 복원 누락을 Red 재현 후 수정. 신고용 팩 조회 실패를 학습과 분리하고 취소는 전파. 읽기·평가·음성의 기존 회귀와 네이티브 스냅샷 유지 |
| 수정 커밋 | `4275f92` Restore interrupted gestures and isolate optional report failures |
| 최종 검증 | 별도 `ktlintFormat` 후 `./gradlew build` 성공. Android 337개 실패 0, 기존 Python 2개 기준 유지. LearnReducer 184/184 분기 통과. 네이티브/HTML 카드 기준 갱신 없음 |
| 다음 범위 | Phase 12 결과 화면·세션 확정·다음 연습·결과 Undo·전체 학습 루프. 사람 검수 없는 콘텐츠는 계속 draft |

### Phase 12 — 결과·세션 수명 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | F-30~F-33, F-09 완성, F-40 |
| 선행 | P11 |
| Red 테스트 | RAT-16~18, UI-21, UI-24, E2E-01·02·03·05 |
| 작업 | ① 결과 화면(큰 숫자·집계·복습 안내·건너뜀 안내) (0.75) ② 놓친 카드 연습·`Next session`/`Practice again` 조건·`Back to Home` (0.75) ③ 결과 Undo→학습 복귀, `RESULT_PENDING`→`COMPLETED` 정리·재시작 정리 (0.75) ④ 이어하기(홈 경유)·삭제된 카드 세션 처리·E2E 시나리오 이식 (0.75) |
| 산출물 | **CP-002 HTML의 학습 루프 전체와 동등** |
| DoD | `browser-check.cjs`의 학습 시나리오 전부가 계측 테스트로 이식·통과, HTML 대비 시각 비교 승인 |
| 마일스톤 | **M2** |

**Phase 12 실행 결과 (2026-10-18) — ✅ 구현·자동 검증 완료**

| 항목 | 결과 |
|---|---|
| 구현 | `:feature:result` 집계·큰 숫자·복습/스킵 안내·놓친 카드 연습·조건부 Next session/Practice again·홈·Undo. 도메인 GetSessionResult가 원자적으로 유효 평가와 기존 SessionPlanner의 다음 가능 여부를 계산하며 철회 카드는 재연습에서 제외 |
| 세션 수명 | 결과를 읽을 때는 확정하지 않는다. 홈/뒤로 가기는 FinalizeSession, 다음 세션은 StartSession에서 이전 결과를 원자적으로 확정. 실패는 Undo 권한과 기존 결과를 보존. 결과↔학습 이동에서 종료된 ViewModel을 제거하고 저장 상태 재조회 |
| TDD·학습 루프 | 집계·미완료 거부·연습 반복 조건, 종료 중복 입력·Undo·다음 연습 원자성·저장 롤백을 검증. 네이티브 E2E-01 10장 혼합 집계, E2E-02 평가→Undo→재평가→이탈→이어하기, E2E-03 결과 Undo→재완료→홈, UI-24 뒤로 확정·Practice again, 놓친 카드 연습→다음 날 복습. 기존 온보딩·음성·확대·오류·작은 화면 시나리오 유지 |
| 시각 | 격리된 HTML 결과 미리보기를 같은 실제 3장 결과 상태로 정규화하여 캡처(원본 소스 수정 없음). 네이티브 기준 이미지 직접 확인, HTML 평균 RGB 오차 3.614%·제목 위치 차 0.188dp. 기본 빌드는 기준을 갱신하지 않음 |
| 1차 커밋 | `9ae7876` Build session results and complete the native learning loop |
| 코드 리뷰·수정 | 실패한 종료 액션의 재시도가 조회만 수행하는 문제, 외부 Undo 후 오래된 집계 잔류, 만료된 Undo를 저장 오류로 표시하는 문제를 3개 Red 테스트로 재현·수정. 추가로 Undo/새 연습 실패 후 재시도·중복 입력 방지 검증 |
| 수정 커밋 | `83f80b0` Retry failed result actions and discard stale result state |
| 최종 검증 | 별도 ktlintFormat 후 ./gradlew build 성공. Android 357개 실패 0, 기존 Python 2개 기준 유지, LearnReducer 184/184 분기 통과. debug/release APK·구조·린트·기존/결과 시각 기준 통과 |
| 실기기 게이트 | 위 E2E는 Robolectric 네이티브 렌더링과 실제 Room으로 실행했다. 연결 기기가 없어 GMD/실기기 계측·프로세스 강제 종료·GPU/음성 성능은 완료로 표시하지 않으며 Phase 17~18·출시 게이트에서 유지. 완료 분석 이벤트 실제 배선은 계획대로 Phase 18에서 연결 |
| 다음 범위 | Phase 13 설정·개인정보·진도 초기화·분석 동의 게이트·디버그 도구 |

### Phase 13 — 설정·개인정보·디버그 도구 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | F-34~F-38, F-42, S-05 일부 |
| 선행 | P12 |
| Red 테스트 | REP-03 UI 연결, E2E-10(시계 +1일), 분석 동의 게이트(동의 전 이벤트 큐 없음), L10N-29 |
| 작업 | ① 설정 화면: 언어(영어 표시)·소개 보기·사용 통계 Off·콘텐츠 정보·버전·Contact (0.75) ② Reset progress 확인(진행 중 중복 탭 차단·성공/실패 안내) (0.5) ③ 개인정보 화면(S42) 오프라인 표시 (0.5) ④ `AnalyticsTracker` 인터페이스·동의 게이트·철회 시 큐 삭제(전송 서비스는 미확정이라 No-op 전송) (0.75) ⑤ 디버그 메뉴: 날짜 이동·사진 오류 시뮬레이션·화면 미리보기·테마 선택(릴리스 빌드 제외) (0.5) |
| 산출물 | 설정·개인정보·디버그 도구 |
| DoD | 릴리스 빌드에 디버그 메뉴 클래스 0(`R8`/빌드 변형 검사), Reset이 설정·팩을 유지 |

**Phase 13 실행 결과 (2026-10-18) — ✅ 구현·자동 검증 완료**

| 항목 | 결과 |
|---|---|
| 구현 | :feature:settings 설정 구독·언어 표시·소개·통계 선택·콘텐츠/앱 버전·문의·초기화 확인/잠금/성공/실패 재시도. PrivacyScreen 오프라인 안내·백업 설정·로컬 음성·초기화 범위·가상 사진 설명. 지원 주소 없는 문의는 정보 복사, 주소 설정 시 선택적 메일 초안(ADR-23) |
| 초기화 | ProgressResetter 포트를 기존 Room 트랜잭션에 연결. 실제 UI→Room 테스트(REP-03)에서 진도·세션·이벤트 삭제와 설정·팩 버전 유지 확인 |
| 분석 동의 | AnalyticsTracker·AnalyticsQueue 포트와 도메인 ConsentAnalyticsTracker. 동의 전 큐 0·철회 시 차단/삭제·쓰기 실패 시 비활성·동시성·선택적 오류/취소 분리. 실제 서비스 미정으로 NoopAnalyticsQueue 사용, 실제 이벤트 저장·전송 없음 |
| 개발 도구 | src/debug 전용 주입 시계 +1일/복귀·사진 오류·테마·비저장 화면 미리보기. E2E-10에서 기기 시계를 바꾸지 않는 날짜 이동과 비저장 확인. :app:verifyReleaseTools가 실제 릴리스 컴파일 클래스/리소스에서 도구 제외를 검사하며 양성 대조군과 경로 유효성도 검증 |
| 1차 커밋 | `c85168f` Add settings privacy consent gates and debug-only tools |
| 코드 리뷰·수정 | 늦은 메타데이터 오류가 초기화 실패의 오류/재시도 의미를 덮는 문제, 글꼴 200% 개인정보 제목 잘림, 철회 큐 삭제 실패 후 재동의가 삭제를 건너뛰는 문제를 Red 재현 후 수정. 문의 복사 실패의 수동 선택·선택적 큐 오류/취소 전파 회귀 추가 |
| 수정 커밋 | `7513caa` Preserve settings retry context and fail closed after withdrawal |
| 최종 검증 | 별도 ktlintFormat 후 ./gradlew build 성공. Android 377개 실패 0, 기존 Python 2개 기준 유지, LearnReducer 184/184 분기 유지. debug/release APK·구조·린트·기존 스냅샷·릴리스 도구 제외 검사 통과. 글꼴 200% 개인정보 렌더 이미지 직접 확인 |
| 다음 범위 | Phase 14 영어 문구·번역 검증 게이트·의사 로케일. 지원 주소 확정·실제 원어민 검수·실기기 게이트는 유지 |

### Phase 14 — UI 문자열 리소스화·영어 확정 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | 모든 사용자 노출 문구를 리소스로 옮기고 영어 문구를 확정, 다국어 게이트 가동 |
| 선행 | P13 |
| Red 테스트 | L10N-06~11, L10N-23, L10N-31, 하드코딩 Lint |
| 작업 | ① 문자열 전수 추출(HTML 문구 기준)·키 규칙·번역 주석·길이 예산 (1.0) ② plurals·위치 인수·문장 단위 정리 (0.5) ③ `verifyLocalization`(키·플레이스홀더·복수형·용어집·금지 패턴) (1.0) ④ 의사 로케일(`en-XA`) 스냅샷, 접근성 라벨 리소스화(정답 비노출) (0.5) |
| 산출물 | 영어 완결 앱, 번역 게이트 CI |
| DoD | 코드·Compose 내 리터럴 문자열 0, 영어 문구가 HTML과 의미 동일 |
| 마일스톤 | **M3** — CP-002 HTML의 모든 기능이 영어로 동작 |

**Phase 14 실행 결과 (2026-10-18) — ✅ 구현·자동 검증 완료**

| 항목 | 결과 |
|---|---|
| 구현 | :core:l10n JVM 검증기·루트 verifyLocalization·check/assembleRelease 게이트. 전체 소스 카탈로그의 키·종류·중복·위치 인수 종류/횟수·복수형·미번역·고정 용어·금지 패턴·XML 외부 엔티티 거부. l10n/ 용어집·en/ja 문체 지침·명시적 예외·길이 예산/경고 보고서 |
| 문구·구조 | 사용하지 않는 앱 셸 문자열 제거, 브랜드/언어 자칭/한국어 원문은 translatable=false, 예문 제목을 고정 용어에 맞춤. 새 모듈·main/debug/release의 UI 리터럴과 testDebug 포함 테스트 반환형을 자동 탐색으로 검사 |
| TDD·접근성 | L10N-06~11 부정/정상/중복/리소스 종류/실제 저장소 검사. L10N-31에서 확대 alt의 영·일 정답 노출을 Red 재현 후 중립 한국어 원문 설명으로 수정. 용어집 리뷰/프리뷰 부분 단어 오탐 회귀 추가 |
| 의사 로케일 | 실제 en-XA 확장 로딩을 확인한 360×640 홈·학습·결과·설정·개인정보·온보딩 3단계 PNG 8장 생성·직접 확인. 기본 빌드에서 기준 갱신 없이 통과. 실제 줄 경계/말줄임/높이와 스크롤 접근 검사, 잘린 대조군도 거부해 검사가 공허하지 않음을 확인 |
| 1차 커밋 | `d78220e` Enforce localization policy and verify expanded native screens |
| 코드 리뷰·수정 | 두 언어가 같은 잘못된 서식을 쓰면 통과하는 문제와 테스트 리소스가 출시 번역 검사에 섞이는 문제를 Red 재현. 유효한 날짜/숫자/리터럴 퍼센트는 유지하면서 JVM 포매터·폭 제한으로 잘못된 형식/불완전 % 거부. test/androidTest 제외와 제품 변형 검사·다른 XML 배치/중복 회귀 추가 |
| 수정 커밋 | `d425eed` Reject invalid format contracts and ignore test resource fixtures |
| 최종 검증 | 별도 ktlintFormat 후 ./gradlew build 성공. Android/JVM 405개 실패 0, 기존 Python 2개 기준 유지. 번역 오류 0·길이 경고 0, LearnReducer 184/184 분기 유지. 기존 영어 HTML/네이티브 및 의사 로케일 기준 통과 |
| 다음 범위·게이트 | Phase 15 일본어 조판·언어 전환·확장 화면 행렬. 영어 UI 학습 루프는 자동 검증했으나 실제 카드 사람 검수·지원 주소·실기기·출시 게이트는 완료로 표시하지 않음 |

### Phase 15 — 일본어·글꼴·언어 전환 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | S-07, 일본어 사용자가 자연스럽게 이해하는 표현 |
| 선행 | P14, 일본어 검수자 확보(병행 작업) |
| Red 테스트 | L10N-14~22, L10N-24~27, E2E-09 |
| 작업 | ① ja UI 문구(스타일 가이드·용어집 적용, 직역 금지 항목 점검) (1.0) ② ja 카드 해설·예문·`note`·`reading`(활성 카드) (0.5) ③ 글꼴·로케일 힌트·줄바꿈·자간 재정의·가타카나 읽기 표시 (0.75) ④ 앱 내 언어 전환(Android 13+ 앱별 언어·12 이하 호환)·진행 유지 (0.5) ⑤ 스냅샷 매트릭스(en/ja × 글꼴 1.0/1.3/2.0 × RTL 의사) (0.25) |
| 산출물 | 영어·일본어 완결 앱 |
| DoD | 한 화면에 두 언어 혼재 0, `L10N` 자동 게이트 통과, **검수자 서명이 있는 카드만 `published`** |
| 마일스톤 | **M4** |
| 위험 | 검수자 부재 → `status=draft`로 두고 영어 폴백 + 릴리스 게이트로 차단(설계서 5.9) |

#### Phase 15 실행 결과 (2026-10-18)

| 항목 | 결과 |
|---|---|
| 언어 저장·선택 | AppLanguageController 포트와 Android 어댑터, 설정 선택·취소·재시도. API 33+ LocaleManager, 이전 버전 AppCompat 자동 저장, en/ja locale_config 선언. 플랫폼 선택을 원본으로 삼고 DataStore는 직렬화해 동기화하는 사본(ADR-24). AppCompat 1.8.0 공식 버전과 새 아티팩트 28개의 게시자 체크섬·고정 SHA-256 확인 |
| 일본어 UI | ja 시스템 CJK·로케일·줄바꿈·0 자간·1.6 행간, 한국어 원문은 번들 글꼴/ko 유지. 가타카나 읽기 기본 ON-ja·OFF-en와 설정 저장/재열기/초기화 보존. note·예문·영어 폴백 표시와 실제 콘텐츠 글꼴/로케일. 큰 글자의 평가 버튼·단계 숫자 임의 분리를 Red 재현 후 가변 배치/자연 폭으로 수정 |
| 학습 유지 | 언어 변경은 카탈로그만 교체한다. 저장·비행 장벽·평가 토큰·답 띠·되돌리기를 유지하고, 이전 해설은 시각·접근성 트리에서 가리면서 애니메이션은 계속한다. 시스템 동기화와 앱 선택의 경쟁 조건도 Red 재현 후 직렬화 |
| 화면 행렬 | 360×640, en/ja × 1.0/1.3/2.0 및 ar-XB × 2.0, 홈·학습·결과·설정·개인정보·온보딩 3단계 56개 네이티브 PNG 생성·직접 확인. 기존 en-XA 8개도 유지. 기본 빌드에서 기준 갱신 없이 비교, 주요 행동의 줄 경계/말줄임/높이·스크롤·단일 줄 검사. RTL 정렬 오탐은 실제 잘림 대조군을 유지하며 보완 |
| 범위별 검증 | E2E-09 실제 Room·네이티브 내비게이션 구성 변경과 Undo, L10N-14/15 언어 API·리소스, 16 실제 복수 리소스, 18 en-GB 기본 폴백, 19~22 한국어/일본어 글꼴·읽기·자간, 24~27 큰 글자/RTL. 날짜 표시 기능이 없어 L10N-17은 적용 대상 없음. 시스템 설정 목록 노출과 OS 재시작의 실제 기기 검증은 별도 게이트 |
| 1차 커밋 | `5eece98` Support Japanese typography and persistent app language switching — 전체 build·484개 테스트 통과 후 커밋 |
| 코드 리뷰·수정 | ① 언어 로딩 실패를 늦은 비행 콜백이 지워 이전 해설을 노출 ② 언어 실패가 평가 저장 오류·재시도 문맥을 덮어씀 ③ 이전 언어의 마지막 답 토스트 ④ 홈 이동·결과 확정·초기화 중 언어별 새 ViewModel이 이벤트/알림을 잃음 ⑤ 갱신 효과 전 첫 구성의 이전 답 띠. 7개 회귀를 Red 확인 후 localeReady·첫 구성 언어 검사·토스트 폐기·화면/세션 기준 ViewModel 키로 수정(ADR-25) |
| 수정 커밋 | `27f7f4d` Preserve pending operations and language errors across locale changes |
| 최종 검증 | 별도 ktlintFormat 후 ./gradlew build --max-workers=2 성공. Android/JVM 491개 실패·건너뜀 0, 기존 Python 2개 기준 유지. 번역 오류 0·길이 경고 0, LearnReducer 184/184 분기 100%, debug/release APK·구조/릴리스 도구/기준 이미지 게이트 통과 |
| 빌드·테스트 보완 | 무제한 병렬 실행의 Windows 프로세스 자원 오류는 동시 작업 수 제한으로 해소. 기존 E2E-03의 이전 결과 화면 비활성 버튼 선택도 수정. Room 동시성 검증은 메인 큐를 막는 runBlocking 대기를 피하고 실제 UI/비동기 완료 플래그로 기다림 |
| 미완료 게이트·다음 범위 | M4 기술 구현·자동 검증 완료, **실제 영어·일본어 카드 10장은 draft·카탈로그 0장**, 일본어 원어민 검수·검수 서명·실기기 확인은 미완료(l10n/review-status.md). 검수자를 꾸미지 않는다. 사용자 위임에 따라 Phase 16 갱신 구현을 계속 진행 |

### Phase 16 — 콘텐츠 갱신 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | S-02·S-03·S-08, FR-17 |
| 선행 | P15 |
| Red 테스트 | CNT-15~21, E2E-07 일부, 철회 건너뜀(CNT-19), 진행 세션이 쓰는 팩 보호(CNT-20) |
| 작업 | ① manifest 조회(10초 제한)·버전·`min_app_version`·스키마 지원 판정 (0.5) ② 다운로드→임시 경로→검증(P5 코드 재사용)→원자적 활성화·실패 시 정리 (1.0) ③ WorkManager(Wi‑Fi 제약·일 1회), 저장 공간 부족 처리 (0.5) ④ 철회 카드 처리·세션 로드 시 활성 카드 검증 (0.5) ⑤ 설정 `Check for updates` 상태 UI(Checking/Downloading%/Preparing/Updated/실패 Retry) (0.5) |
| 산출물 | 오프라인 우선·안전한 갱신 |
| DoD | 설치 중 프로세스 종료에도 기존 팩 유지, 손상 팩 활성화 0 |

#### Phase 16 실행 결과 (2026-10-19)

| 항목 | 결과 |
|---|---|
| 구현 | 불변 버전 디렉터리·검증 후 active 원자 교체·콜드 시작 정리, ZIP 경로/중복/Unix 심볼릭/크기 제한, SHA-256·공간 검사. 진행 세션 팩·미디어 보존, 최신 철회 카드만 도메인 공통 규칙으로 스킵. 원자 ContentCatalog 조회(ADR-26~28) |
| 갱신·UI | HTTPS 조회 10초·다운로드 5분/크기 제한, 실패 정리·기존 팩 유지, 충전·비종량제 네트워크·24시간 고유 WorkManager 작업과 수동 확인 서비스 공유. en/ja 상태·재시도·개인정보 안내, 수동 DI·지연 초기화(ADR-29). Commons Compress 1.28.0·OkHttp 5.5.0·WorkManager 2.12.0 공식 버전 및 새 아티팩트 47개 게시자 체크섬/고정 SHA-256 대조 |
| TDD·검증 | 설치/보존/철회/버전 고정·세션 장벽·갱신 서비스·전송·작업 팩터리 Red→Green. 실제 Room·네이티브 설정 경로, 설치 성공/실패 후 재열기, en/ja 안내 화면 확인. 별도 ktlintFormat 후 전체 build 성공, Android/JVM **535개 실패·건너뜀 0**, Python 기존 2개 기준 유지, LearnReducer 184/184·번역/구조/릴리스/스냅샷 게이트 통과 |
| 커밋·리뷰 | 1차 `29109a9`. 리뷰에서 ① 누락/잘못된 JSON 필드의 예외 누출 ② 잘못된 활성 포인터 검증 전 이전 팩 삭제 ③ 철회된 Undo의 실패 재시도·오류 잔존을 재현 후 수정. 수정 커밋 `852594c` |
| 남은 실제 게이트 | 배포 주소 미제공으로 기본 미설정·예약/요청 없음. 실제 프로세스 강제 종료·기기 네트워크/공간 검증은 미실시(설치 중단 주입과 재열기로 자동 검증). 연결 기기 없음. 실제 콘텐츠는 draft·원어민 서명 대기 유지. Phase 17로 계속 진행 |

### Phase 17 — 접근성·복원력 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | S-06, S-01 완성, NFR-05~08·13 |
| 선행 | P16 |
| Red 테스트 | A11Y-01~08, UI-25 확장, MIG-04·05, E2E-08(프로세스 강제 종료), L10N-30(수동) |
| 작업 | ① TalkBack: 읽기 순서·카드 커스텀 액션(Again/Got it)·답 띠 라이브 영역·한국어 `LocaleSpan` (1.0) ② 글꼴 200%·작은 화면 정리(답 띠 말줄임·하단 줄) (0.5) ③ S00 오류 화면(DB 열기 실패: Retry·문의, 자동 초기화 금지) (0.5) ④ 예측형 뒤로가기·프로세스 종료 복원·구성 변경 (0.5) ⑤ 오류 매트릭스(설계서 8장) 전수 점검 (0.5) |
| 산출물 | 접근 가능하고 복원력 있는 앱 |
| DoD | TalkBack으로 전체 흐름 조작 가능, 손상 DB에서 진도를 지우지 않음 |

#### Phase 17 실행 결과 (2026-10-19)

| 항목 | 결과 |
|---|---|
| 접근성 | 카드 Again/Got it 커스텀 액션·저장 중 비활성, 헤더→카드→답 띠→하단 순서 그룹, 한국어 AnnotatedString ko 로케일. 기존 대비·48dp 공통 버튼·키보드·확대 포커스 복귀·200%/RTL/구성 복원 검증 재사용. docs/accessibility-review.md에 자동/수동 범위 구분 |
| 복원력 | 손상 DB가 기본 SQLite 처리기에 의해 자동 삭제·재생성되는 현상을 Red 재현. PreservingOpenHelperFactory가 파일을 보존하고 오류로 중단(ADR-30). 실제 손상 바이트·미지원 버전 행 보존 테스트, S00 재시도·문의 UI 추가. 기존 세션 복원·중복 평가 방지·사진 확대 복원 회귀 유지 |
| 커밋·리뷰 | 1차 `b122c17`. 리뷰에서 답 띠 고정 4초 제한을 확인해 접근성 권장 시간 주입 테스트 Red→Green, 시스템 calculateRecommendedTimeoutMillis 적용. 수정 `fed8bc3`. 이미지 비동기 콜백에 의존하던 기존 재시도 테스트도 사용자 행동 기준으로 보완 |
| 최종 검증 | 별도 ktlintFormat 후 전체 build 성공, Android/JVM **541개 실패·건너뜀 0**, Python 기존 2개 기준 유지, LearnReducer 184/184·다국어/스냅샷/릴리스 게이트 통과 |
| 실제 게이트 | 연결 기기 없음. 실제 TalkBack 전체 흐름·한국어 발음·시스템 큰 글꼴·OS 강제 종료는 미실시이며 출시 게이트로 유지. Phase 18로 계속 진행 |

### Phase 18 — 성능·보안·분석 이벤트 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | NFR-01~03·09~11, S-05·S-09 |
| 선행 | P17 |
| Red 테스트 | PERF-01~05, AUD-06, 보안 설정 검사(cleartext 금지·권한 목록), 이벤트 스키마(동의 후 전송·`ui_locale`·개인정보 없음) |
| 작업 | ① Baseline Profile·Macrobenchmark(시작·평가 지연·프레임) (1.0) ② 이미지 디코드 크기·프리페치·메모리 점검, StrictMode (0.5) ③ R8·네트워크 보안 설정·백업 규칙(DB 포함·팩 제외)·권한 최소화 (0.75) ④ 분석 이벤트 배선 전수(`card_rated`·`answer_strip_action` 등), 동의 철회 시 삭제 (0.5) ⑤ 몽키 10k 이벤트 (0.25) |
| 산출물 | 성능·보안 보고서 |
| DoD | PERF 기준 충족, 크래시·ANR 0, 릴리스 빌드에 비밀·디버그 코드 없음 |

#### Phase 18 실행 결과 (2026-10-19)

| 항목 | 결과 |
|---|---|
| 성능 준비 | 비디버그·난독화·프로파일 가능한 benchmark 앱 변형과 별도 측정 APK, 콜드 시작/프레임 5회 Macrobenchmark·시작 Baseline Profile 수집 경로. 기존 카드 크기 디코드·다음 카드 프리페치 유지, StrictMode는 debug만. Benchmark 1.5.0 등 새 아티팩트 189개 게시자 체크섬·고정 SHA-256 대조 |
| 보안·분석 | 명시적 cleartext 금지·시스템 CA, 사용하지 않는 WorkManager 전경 서비스/권한 제거, DB/DataStore/언어 기록 백업 허용 목록. 허용 이벤트 9종·필드/형식 제한·큐 입력 방어 복사, 평가 성공 후에만 이벤트·재시도 입력/현재 언어 보존. 온보딩·세션 시작/완료·Undo·답 띠·실제 음성 PLAYING·탭 힌트·콘텐츠 오류 배선. 동의 게이트·운영 Noop 큐 유지, 외부 분석 전송 없음 |
| 커밋·리뷰 | 1차 `c9f4e8a`. 리뷰에서 ① DB 복원 후 다운로드 팩 누락으로 영구 재개 실패 ② 버전 active가 포인터를 디렉터리로 대체하는 충돌을 Red 재현. 기존 평가·진도·계획 보존 복구와 예약 이름 거부로 수정(ADR-31), 수정 `2eafb37` |
| 최종 검증 | 별도 ktlintFormat 후 전체 build 성공, Android/JVM **550개 실패·건너뜀 0**, Python 기존 2개 기준 유지, LearnReducer 184/184·보안/번역/스냅샷/릴리스 검사 및 benchmark APK 컴파일/조립 통과 |
| 실제 성능 게이트 | 기기 없음. PERF-01~05·AUD-06 수치·학습 경로 프로파일·프로파일 편입·몽키 10k는 미측정/미실행. docs/performance-validation.md에 명령과 필요한 증거 기록. 성능 DoD 충족으로 꾸미지 않고 Phase 19 파이프라인 작업을 계속 진행 |

### Phase 19 — 콘텐츠 파이프라인·20장 활성화 (3 MD)

| 항목 | 내용 |
|---|---|
| 목표 | S-10: 대기 카드 10장을 활성화하고 100장까지 같은 절차로 확장 가능하게 함 |
| 선행 | P18, 새 사진 10장(병행 작업) |
| Red 테스트 | `verifyContent` 확장(사진 비율·focus·음성 존재·로케일 커버리지), CNT-22, 빌더 단위 테스트 |
| 작업 | ① 카드 작성→팩 빌드 스크립트(변환·체크섬·manifest) (1.0) ② 대기 10장: 사진 편입·`focus` 조정·Typecast 음성 생성(기존 도구)·en/ja 해설 입력 (1.0) ③ `Places to visit` 범주 활성화·홈 칩 반영 (0.5) ④ 콘텐츠 검수 체크리스트·`published` 전환 절차 문서화 (0.5) |
| 산출물 | **활성 카드 20장**, 100장 확장 절차 |
| DoD | 20장이 en/ja 모두 `published`, 모든 카드 음성 Typecast, `verifyContent` 통과 |
| 위험 | 사진 제작 지연 → 10장 먼저 출시 후보로 두고 20장은 후속 팩 업데이트로 배포(P16 경로 활용) |

#### Phase 19 실행 결과 (2026-10-19)

| 항목 | 결과 |
|---|---|
| 제작 도구 | tools/content의 표준 Python 결정적 ZIP 빌더·복수 원본 병합·파일 크기/SHA-256/manifest·원자 출력·발행 검수 메타데이터/활성 수 제한. 기존 기본 팩 WebP/Ogg 변환 도구는 유지. Android :core:data:verifyExternalPack이 같은 PackValidator·원자 설치기로 후보 ZIP을 실제 검증 |
| 콘텐츠·범주 | 추가 10장 en/ja 의미·상황·예문·읽기를 content/pending에 draft로 준비. 기본 10장과 합치는 20장 경로. HomeSummary가 전체 발행 카탈로그의 범주를 제공하고 SIGHTS 발행 카드가 있을 때 Places to visit 칩 노출(CNT-22 Red→Green), 기존 4개 범주 유지 |
| 커밋·리뷰 | 1차 `4919858`. 리뷰에서 ① null/비문자 검수자 ② 대소문자 경로 충돌 ③ 철회 카드의 활성 수 오집계 ④ 추가 원본의 철회 누락을 4개 실패 테스트로 재현 후 수정. 수정 `d615307` |
| 최종 검증 | 전체 build 성공, Android/JVM **552개 + 외부 ZIP 검증 1개**, 실패·건너뜀 0. Python 신규 9개·기존 2개 통과. 정상 ZIP 실제 설치 성공·손상 ZIP 거부, 리뷰 후 동일 바이트 재생성 확인. 20장 실제 발행 시도는 검수 없는 draft를 이유로 의도대로 거부 |
| 발행 DoD 대기 | **실제 발행 0장, 기본 10장·추가 10장 모두 검수 대기**. 추가 사진 10장·사진별 focus·Typecast Ogg 10개·실제 en/ja/한국어/권리 검수가 필요하다. 검수자·음성·사진을 꾸며 20장 활성화로 기록하지 않는다. PRD 출시 조건은 별도로 100장·범주별 15장. 사용자 위임에 따라 Phase 20 출시 준비 진행 |

### Phase 20 — 출시 준비·회귀 (2 MD)

| 항목 | 내용 |
|---|---|
| 목표 | 출시 후보 확정 |
| 선행 | P19 |
| Red 테스트 | 전체 E2E-01~10, HTML 동등성 최종 비교, 출시 게이트 체크 |
| 작업 | ① 내부 테스트 트랙 배포·서명·Play 데이터 보안 양식 (0.5) ② HTML과 앱 화면 **나란히 비교** 최종 점검(F-01~F-44 체크) (0.75) ③ 회귀 전수·남은 결함 정리 (0.5) ④ 문서 갱신(PRD-SRS·화면설계서·설계서 차이 반영) (0.25) |
| 산출물 | 출시 후보 빌드, 결함 목록 |
| DoD | 14장 출시 게이트 충족 |
| 마일스톤 | **M5** |

#### Phase 20 실행 결과 (2026-10-19)

| 항목 | 결과 |
|---|---|
| 최종 회귀·산출물 | 전체 build 성공, Android/JVM 552개·외부 후보 팩 검증 1개·Python 19개 **총 572개 실패·건너뜀 0**. LearnReducer 184/184, 다국어/스냅샷/구조/보안/릴리스 검사 통과. debug·unsigned release·측정 전용 benchmark APK 생성, release/build-info.json에 경로·크기·SHA-256·검증 코드 커밋 기록 |
| 시각 비교 | HTML과 실제 네이티브 테스트 출력의 홈·학습 앞면·결과를 같은 360×800으로 나란히 생성·직접 확인. release/visual-comparison.png·sources.json·visual-review.md에 출처/해시와 플랫폼 그림자·조작 영역·미리보기 상태 차이 기록. 답 띠/Undo/오류/언어/확대 동작은 기존 회귀. 실제 발행 데이터/기기 F-01~44 최종 인수는 보류 |
| 출시 점검 자동화 | tools/release의 검사기는 PRD 100장·범주별 15장, 정상 JUnit/전체 빌드, Android 콘텐츠 검증, APK, 생성 프로파일과 실제 검수자/날짜/로컬 증거를 검사한다. 20장 개발 이정표를 출시 승인으로 바꾸지 않는다. release/evidence.json은 실제 증거가 없으므로 pending 유지 |
| 커밋·리뷰 | 1차 `74a138b`. 리뷰에서 null/비문자 콘텐츠 검수자 승인, 철회 카드 집계, 손상된 테스트 숫자·증거 구조의 예외를 4개 추가 테스트로 재현 후 수정. 수정 `6b235e6` |
| 문서 | AGENTS·PRD-SRS의 백업 범위·SCREEN-SPEC 적용 사항·l10n 검수 상태·실행 계획·접근성/성능/콘텐츠/출시 안내를 현재 코드와 맞춤. 기존 Gemini 관련 미커밋 작업은 수정·스테이징하지 않음 |
| 실제 출시 상태 | **보류: 14개 중 3개 자동 게이트 통과, 11개 미충족**. 실제 발행 0장, 추가 자산/원어민·권리 검수·100장·기기/TalkBack/E2E·성능/프로파일/몽키·사용성/파일럿·실제 문의/배포 주소·소유자 서명/Play가 필요. 연결 기기 없음. 내부 트랙 배포·실제 M5 DoD 완료를 주장하지 않음 |

---

## 5. 의존 관계

```mermaid
flowchart LR
  P1 --> P2 --> P3 --> P4 --> P5
  P5 --> P6 --> P7 --> P8 --> P9 --> P10 --> P11 --> P12
  P12 --> P13 --> P14 --> P15
  P15 --> P16 --> P17 --> P18 --> P19 --> P20
  C1[새 사진 10장] -.-> P19
  C2[일본어 검수자] -.-> P15
  C3[Typecast 음성] -.-> P19
```

크리티컬 패스는 P1→P12(HTML 학습 루프 동등)다. P13 이후는 순서를 바꿔도 되지만 P14(문자열 리소스화)는 **새 화면이 더 생기기 전에** 수행하는 것이 비용이 낮다(되돌림 비용 방지).

**병렬 가능 구간**(1인 개발이므로 실제로는 직렬이지만, 막힘 시 우회 가능): P16(갱신)은 P12 이후 어디든, P19의 스크립트 부분은 P5 이후 언제든 앞당길 수 있다.

---

## 6. 요구사항 → Phase 추적

| 요구 | Phase | 검증 |
|---|---|---|
| FR-01 가입 없이 시작 | P6 | E2E-01 |
| FR-02 범주 선택 | P7 | SES-04, UI-28 |
| FR-03 간판 카드 | P9, P11 | UI-01·08·15 |
| FR-04 앞면 비공개 | P9 | UI-01·02 |
| FR-05 답 띠 | P10 | UI-11~13·17 |
| FR-06 발음 | P10 | AUD-01~05 |
| FR-07 좌우 평가 | P3, P8, P9 | RAT-01, GES-* |
| FR-08 실행 취소 | P3, P11, P12 | RAT-07~12, PROP-02 |
| FR-09 복습 일정 | P2 | DOM-* |
| FR-10 세션 | P2, P3 | SES-* |
| FR-11 이어하기 | P7, P12 | UI-21, E2E-08 |
| FR-12 결과 | P12 | RAT-16~18, UI-24 |
| FR-13 오프라인 | P5, P16 | E2E-07 |
| FR-14 오류 신고 | P11 | UI-22·23 |
| FR-15 진도 초기화 | P4, P13 | REP-03 |
| FR-16 분석 동의 | P13, P18 | 이벤트 스키마 테스트 |
| FR-17 콘텐츠 갱신 | P16 | CNT-15~21 |
| FR-18 사진 확대 | P11 | GES-16, A11Y-08 |
| FR-20 Places to visit | P19 | CNT-22 |
| NFR-01~03 성능 | P18 | PERF-01~03, AUD-06 |
| NFR-04 안정성 | P4, P17 | REP-02, E2E-08 |
| NFR-05~08 접근성·가독성 | P6, P17 | A11Y-* |
| NFR-09 용량 | P5, P18 | 팩 크기 검사 |
| NFR-10~11 개인정보·보안 | P18 | 권한·cleartext 검사 |
| NFR-12~13 호환·뒤로가기 | P11, P17 | UI-20, 계측 매트릭스 |
| 다국어(en·ja) | P5, P14, P15 | L10N-* |

---

## 7. 품질 게이트 (모든 Phase 공통)

| 게이트 | 기준 |
|---|---|
| 테스트 우선 | PR에 Red→Green 기록. 테스트 없는 동작 변경 금지 |
| CI | ktlint·detekt·Lint·Konsist·단위·`verifyContent`·`verifyLocalization`·스냅샷 모두 통과 |
| 커버리지 | `:core:domain` 줄 ≥ 95%, `:core:data` ≥ 85%, Reducer 분기 100% |
| HTML 동등성 | 해당 Phase의 F-xx를 HTML과 나란히 확인(스크린샷·동작) |
| 문서 | 설계서·SRS와 달라지면 문서 먼저 수정 |
| 데모 | Phase 종료 시 실행 가능한 빌드 1개 |

**Phase 종료 의식**(30분): 완료 조건 체크 → 남은 결함 기록 → 다음 Phase Red 테스트 목록 확정 → 실제 소요 MD 기록(추정 보정).

---

## 8. 위험과 대응

| 위험 | 가능성 | 영향 | 대응 |
|---|---|---|---|
| 제스처·애니메이션이 HTML만큼 부드럽지 않음 | 중 | 상 | P8에서 로직을 UI와 분리해 먼저 증명, P9에서 프로파일 기반 조정, 2 MD 예비를 P9·P10에 우선 투입 |
| 일본어 표현 품질 | 중 | 상 | 검수자 병행 확보(P15 선행 조건), 미검수 카드는 노출 금지(폴백) |
| 사진 제작 지연 | 높음 | 중 | 활성 10장으로 출시 후보 가능, 20장은 팩 업데이트로 |
| 한 Phase 3 MD 초과 | 높음 | 중 | 쪼개서 기록, 버퍼 6 MD 사용, 소진 시 재산정 |
| 1인 개발 병목(리뷰 부재) | 높음 | 중 | 자동 게이트(Konsist·Lint·변이 테스트)로 보완, Phase 종료 의식 |
| Typecast 이용 조건·API 접근 | 중 | 중 | 생성 파일·체크섬 보관, 상업 이용 조건 출시 전 확인 |
| Gemini 음성 변경 여부(Q4) | 낮음 | 낮음 | 콘텐츠 팩 교체로 흡수, 앱 코드 영향 없음 |
| Room 부분 인덱스·마이그레이션 | 낮음 | 중 | P4에서 조기 검증 |
| 글꼴 용량·일본어 글리프 | 낮음 | 낮음 | 한글만 번들, 일본어는 시스템 폴백 |

---

## 9. 일정 요약

| 구간 | MD | 기간(주 5 MD) | 결과 |
|---|---|---|---|
| P1~P5 기반 | 15 | 3주 | 규칙·저장·콘텐츠 |
| P6~P12 HTML 학습 루프 | 21 | 4.2주 | **CP-002 HTML과 동등한 핵심 앱** |
| P13~P15 전 기능·다국어 | 9 | 1.8주 | 모든 HTML 기능 + 영·일 |
| P16~P20 마무리 | 14 | 2.8주 | 출시 후보 |
| 버퍼 | 6 | 1.2주 | |
| **합계** | **65** | **13주** | |

PRD-SRS의 “준비부터 베타까지 6~8주”는 다국어(ja)·콘텐츠 갱신·접근성·성능 게이트를 포함하지 않은 추정이었다. 이 계획은 SRS와 HTML의 **모든 기능**을 범위로 하므로 13주로 재산정했다. 범위를 줄여야 한다면 아래 순서로 후속 이관한다.

1. P16 콘텐츠 갱신(기본 팩 고정 출시, 후속 업데이트)
2. P19의 100장 확장(20장 출시)
3. P15의 ja(영어 우선 출시, 일본어 후속) — 단, 다국어 구조(P5·P14)는 유지한다

---

## 10. 병행 작업 (콘텐츠·번역·검수)

개발 MD에 포함하지 않는 외부 의존 작업이다. **언제까지 필요한지**가 개발 일정의 입력이다.

| 작업 | 필요 시점 | 담당 | 비고 |
|---|---|---|---|
| 새 간판 사진 10장 | P19 시작 전(≈ MD 53) | 사용자(이미지 도구) | [NEW-SIGNS.md](design/assets/NEW-SIGNS.md) 프롬프트 사용 |
| 일본어 원어민 검수(한국어 이해자) | P15 시작 전(≈ MD 41) | 사용자·외주 | UI 문구 + 카드 해설 |
| 영어 검수 | P14 종료 전 | 사용자·외주 | UI + 카드 |
| Typecast 음성 생성(신규 10장) | P19 | 개발자(도구 사용) | API 키 필요 |
| 100장 사진·해설·권리 확보 | 출시 후보 이후 | 콘텐츠 담당 | P19 절차 사용 |
| 문의 메일 주소·개인정보 처리방침 URL | P13 | 사용자 | 출시 필수 |

---

## 11. 열린 결정 (계획에 미치는 영향)

### 2026-10-20 — S20 개발용 카드 학습

- 요청: 연결한 S20 Ultra에 설치 후 카드가 0장인 상태를 개선한다.
- Red: DebugDraftContentRepositoryTest를 먼저 추가하고 실제 compileDebugUnitTestKotlin의 미구현 어댑터 오류를 확인(draft-red.log).
- Green: debug 조립 루트에만 기본 10장 초안 어댑터를 연결했다. en/ja 검수 전 표시, 사진·음성 URI, 원래 팩 버전과 DRAFT를 유지한다. 원본/제품 발행 필터/검수 서명은 바꾸지 않는다(ADR-32).
- 첫 전체 build 성공(draft-build.log), 구현 커밋 `cf3375a` 후 코드 리뷰. 발행 필터 우회가 release/benchmark에 연결되지 않는지, 팩 고정·철회·언어 폴백·진도 저장을 확인했다. 명백한 구현 버그는 발견하지 않았고 철회된 카드 제외 회귀 테스트를 보강했다.
- 추가 10장 초안은 여전히 사진·Typecast 음성·사람 검수가 필요하다. 기본 10장 활성화를 신규 20장/100장 발행으로 기록하지 않는다.

[설계서 18장](IMPLEMENTATION-DESIGN.md#18-열린-결정과-가정)의 Q1~Q12 중 일정에 영향을 주는 항목만 다시 적는다.

| # | 항목 | 기본값 | 바뀔 때 영향 |
|---|---|---|---|
| Q1 | 가타카나 읽기 표시 | ja에서 표시 | 꺼지면 P15 −0.25 MD |
| Q3 | 일본어 검수자 | P15 선행 필수 | 미확보 시 M4 지연 → ja 후속 이관 |
| Q4 | Gemini 음성 | 미채택(HTML 설정 항목은 구현 제외) | 채택 시 F-34 음성 선택 UI +0.5 MD (P13) |
| Q5 | 자동 백업 | DB 포함 | P18 정책만 변경 |
| Q7 | en-GB 지역 변형 | MVP 제외 | 포함 시 P15 +0.5 MD |
| Q10 | 카드 탭 동작 | HTML과 동일(흔들림+토스트) | 사용성 테스트 후 변경 시 P9 소규모 수정 |

> F-34의 “발음 음성 선택”은 HTML(작업 폴더의 미커밋 변경)에 있으나 최종 채택이 확정되지 않았다. 확정 전에는 구현하지 않고, 확정되면 위 표대로 P13에 편입한다.

## 12. 후속 제품 개선 — 홈·오프라인 간판 사전 (2026-10-20)

후속 전체 외형 개편은 13장의 ADR-34 기록과 design-system/android-field-guide.md가 현재 기준이다.

사용자 요청: 현재 앱의 구매 가치가 부족하므로 Codex 스킬·GitHub 오픈소스로 디자인/기능을 개선한다. design-critique·design-system을 적용하고 Now in Android/AnkiDroid의 탐색 구성을 검토했다. Lucide 아이콘 8개는 공식 저장소에서 Git blob 체크섬 대조 후 Android 벡터로 도입하고 라이선스를 APK에 넣었다. 출처와 개선 근거는 docs/open-source-ui.md에 기록했다.

| 단계 | 실제 결과 |
|---|---|
| Red | SearchSignsTest 미구현 오류(product-search-red.log), SignLibraryScreenTest 미구현 오류(product-library-red.log)를 실제 확인 |
| Green | 도메인 오프라인 검색(한국어/번역/상황/예문/읽기, NFKC, 모든 단어+범주), 사진 그리드·상세·예문 복사·간판 발음·오류/재시도·검색/선택 복원. 세션/진도는 변경하지 않음 |
| 시각 변경 | 민트색 Find a sign, 작은 평면 사진 표지, Learn/Explore 탐색과 Lucide 획 통일. 홈 12 PNG만 명시적 갱신. 영어·일본어·확대·가상 로케일 실제 이미지를 확인. ADR-33으로 예전 홈 HTML 좌표/픽셀 일치 기준만 대체 |
| 전체 검사→커밋 | 구조 규칙을 유지하도록 JDK 정규화를 도메인 보조 함수로 분리하고, 일본어 제목은 새 크기의 1.6 행간을 검사. 전체 build 성공(product-build.log) 후 `ff16e7b` |
| 코드 리뷰→Red | 일본어 테마의 영어 대체 번역이 ja로 낭독되는 문제와 간판/예문 음성의 모호한 안내를 재현(product-review-red.log: 실제 en 대신 ja, 명시적 간판 재생 버튼 없음) |
| 수정→전체 검사→커밋 | 의미/상황/참고/예문의 실제 로케일 SpanStyle, 영어 폴백 표시, Hear the sign으로 명확화. product-review-build.log 전체 성공 후 `2056651`. Android/JVM 561개+외부 팩 1개, 실패/건너뜀 0. 기존 Python 검증은 변경하지 않음 |
| S20 | `adb install -r` Success. 사용자 잠금 해제 후 실제 홈→사전→restroom 검색→화장실 상세→홈 복귀 확인. 사진/뜻/예문/행동 버튼을 캡처·검토했다(docs/field-guide-device-check.md). 전체 기기 E2E/성능 완료와 구분 |

원본 10장은 검수 전 debug 초안이고 제품 발행은 0장이다. 새로운 사진/음성·검수·실사용 검증 없이 유료 출시 가능/구매 의향 검증 완료로 기록하지 않는다. 기존 보호된 HTML/Gemini 작업은 수정하거나 커밋하지 않았다.

## 13. 전체 네이티브 디자인 개선 (2026-10-20~21)

후속 실기기 점검: 2026-10-21 S26 Ultra(Android 17/API 37)에 설치한 `f8832c1`을 USB로 QA했다. 검색·상세·음성 상태·평가/Undo·재실행/재개·설정/언어/큰 글꼴·초기화 취소·결과 미리보기를 확인하고 원래 7/10장 진도를 유지했다. 시스템 상태바와 제목 겹침은 미수정 P2로 기록했다. 상세 범위·증거·미검증 항목은 docs/s26-device-qa.md를 따른다. 실제 세션 완료·성능·TalkBack·출시 게이트 완료로 간주하지 않는다.

사용자 요청: 디자인 전체 개선. design-system·ux-copy 스킬을 적용했다. ADR-34와 design-system/android-field-guide.md를 새 외형 기준으로 삼으며 보호된 HTML/Gemini 작업과 학습 규칙은 유지한다.

- Red: 이어하기 주 행동·Learn/Signs 공통 탐색 테스트에서 기존 UI의 누락을 확인(redesign-red.log). 검색 상태 복원을 실제 앱/Room으로 검사했다.
- 구현: FieldGuide 색·글꼴·반경·버튼, 온보딩·홈·사전 목록/상세·학습·결과·설정·개인정보를 정리했다. 사전 상세는 내용 우선과 고정 행동, 홈은 이어하기 우선과 검색 보조 진입점을 제공한다. DRAFT는 의미 변조 없이 별도 배지로 표시한다.
- 추가 Red: 실제와 다른 온보딩 안내와 모달 뒤 복사 완료 알림의 실패를 확인(redesign-copy-red.log: 3개 중 2개 실패). 평가 후 의미 표시 순서로 en/ja 안내를 수정하고 상세 내부 live region으로 성공/실패를 표시했다. 검색 상태 복원 포함 Green 통과(redesign-copy-green.log).
- 외형: 73개 네이티브 PNG를 명시적 갱신. 영어·일본어 확대·가상 로케일 이미지를 확인했고 정상 build는 기준을 갱신하지 않는다. 이전 HTML 외형 비교만 대체하며 동작·언어·답 숨김·최소 크기 검증은 보존한다.
- 검증 중 기존 UI-01/02 테스트에서 이미지 로딩 콜백이 마지막 탭 이벤트를 덮는 타이밍 문제를 확인했다. 실제 입력 이벤트 목록에서 탭 1회·평가 0회를 검사하도록 수정했다. 앱의 탭 동작은 바꾸지 않았다.
- 기기: 2026-10-21 ADB 목록에 연결 기기 없음. 이전 S20 캡처는 이전 디자인의 증거이며 새 디자인의 설치/기기 검증으로 간주하지 않는다. 진도는 초기화하지 않았다.

정상 전체 `build --max-workers=2` 통과(redesign-build.log, 5분 15초). Android/JVM 566개와 외부 팩 1개, 실패/건너뜀 0. LearnReducer 분기 184/184 게이트 유지. 구현 커밋 후 코드 리뷰·후속 검증을 이어간다.

첫 커밋 `14b5859` 후 리뷰에서 공통 글꼴 확대에 맞지 않는 결과 화면의 이전 행간 override를 발견했다. L10N-22에 실제 일본어 결과 라벨·본문·보조 설명의 행간 검사를 추가하여 17.6sp 대신 16sp가 나오는 실패를 재현(redesign-review-red.log)했다. 개별 고정 값을 제거하고 공통 타이포그래피를 재사용하도록 수정했다. 검색/상세의 짧은 화면 네이티브 미리보기도 기존 행동 테스트에서 출력해 별도 육안 확인했다. 결과 9 PNG를 명시적 갱신 후 확인했으며, 정상 최종 전체 build가 4분 7초에 통과했다(redesign-review-build.log). Android/JVM 566개+외부 팩 1개 실패/건너뜀 0, Reducer 184/184 유지. 리뷰와 미리보기는 docs/native-redesign-review.md, APK는 android/app/build/outputs/apk/debug/app-debug.apk다. 마지막 ADB 재확인도 연결 기기 0대로 새 S20 설치는 미완료다. 이 수정과 문서를 후속 커밋으로 마무리한다.

## 14. 영어·일본어 문구 개선 (2026-10-21)

사용자 요청: S26 Ultra의 Continue 이후 영어·일본어 화면을 캡처·검토한 뒤, 지적된 문구를 실제로 다듬는다. `ux-copy` 기준으로 검수 배지·평가 안내·예문 닫기·결과·문제 기록·범주 명칭과 기본 초안의 설명·예문을 정리했다. 변경 전후는 docs/localization-copy-refinement.md에 기록했다.

- Red: LearnReportTest·LearnScreenTest 27개 중 2개 실패를 실제 확인했다(copy-red.log). 기존 복사 전용 화면의 제목과 예문 닫기 레이블이 의도와 맞지 않았다.
- Green: 지원 주소가 없으면 Problem details / 問題の情報와 자동 전송 없음 안내를 보여 주며, 주소가 있으면 신고·메일 초안 기능을 유지한다. 영어 예문 닫기는 Close로 구분했다. 집중 UI 회귀와 verifyLocalization·verifyContent가 통과했다(copy-green.log). 번역 정책 오류·길이 경고 0개다.
- 시각 검증: 지정한 네이티브 스냅샷 테스트에서 22 PNG를 명시적으로 갱신했다. 영어·일본어 100/130/200%, RTL·확장 가상 언어와 홈/학습/결과를 육안 확인했다. 평가 문구 통일로 가상 언어 테스트가 장식 칩과 버튼을 중복 선택하는 실패를 확인하여, 실제 클릭 가능한 버튼을 검사하도록 수정했다. 잘림·가시성·행동 검증은 유지한다.
- 콘텐츠: 개발용 미발행 기본 초안 5장의 revision을 2로 올리고 편집 원본·번들·LF 크기/체크섬을 함께 갱신했다. 기본 10장 모두 draft이며 원어민 검수·발행 서명은 추가하지 않았다. 사진·음성·학습 규칙은 유지했다.
- 기기: 수정 중 ADB 연결 0대. 새 APK 재설치·수정 후 실기기 검증은 미완료이며, 수정 전 S26 캡처로 대신하지 않는다.

전체 `build --max-workers=2`가 기준 이미지 갱신 없이 7분 10초에 통과했다(copy-build.log). 테스트 XML 기준 Android 378개 + 순수 JVM 188개 = 566개, 실패/오류/건너뜀 0개이며 LearnReducer 분기 184/184를 유지했다. 이전 외부 팩 검사 1개 결과는 남아 있지만 이번 build에서 재실행한 것으로 합산하지 않았다.

구현 커밋 `56266d6` 후 제목의 지원 주소 분기·기존 메일/복사 행동·접근성의 좌우 평가 의미·용어집·초안 상태·JSON 원본/번들 일치를 리뷰했다. 커밋된 Git blob의 cards.json 크기/SHA-256이 manifest와 일치하고 LF인 것도 확인했다. 새로 수정할 명백한 코드 버그는 발견하지 않았다. 보호된 HTML/Gemini 작업은 커밋하지 않았으며 새 APK는 android/app/build/outputs/apk/debug/app-debug.apk다. 최종 ADB 재확인도 연결 0대로 S26 재설치는 하지 못했다. 검증·리뷰 기록은 후속 문서 커밋으로 마무리한다.

리뷰·문서 정리 후 전체 build도 26초에 통과했다(copy-review-build.log). 제품 코드 추가 변경 없이 기존 회귀와 검증 게이트를 유지했다.

## 15. 실기기 상태바·제목 겹침 수정 (2026-10-21)

사용자 요청으로 S26 QA의 P2 전체 화면 문제를 수정한다. 별도 현지화 작업은 유지하고 문구를 변경하지 않는다. 자체 시트 창·본창 포커스 복귀의 실제 Red 2개를 확인 후 공통 창 정책으로 Green을 만들었다. 본창 생성/재개/포커스 복귀, 상세/신고/공통 시트와 확인·언어·예문·문의 Dialog에 적용한다. 포커스 리스너는 해제하며 가장자리 스와이프의 시스템 바 일시 표시를 허용한다. 시트 포커스 재진입과 확인창 회귀도 추가했다. 상세 검증과 후속 리뷰는 docs/immersive-window-fix.md를 따른다.

첫 전체 build 통과 후 `6d8cec3` 커밋. 실기기 리뷰에서 글꼴 변경 후 OS가 바를 표시하는 추가 경로를 확인해 `HannunWindowFrame`으로 시스템 바/컷아웃의 안전 영역을 적용하고 밝은 앱에 맞춘 바 아이콘을 지정했다. 안전 영역 추가는 먼저 미구현 Red 후 Green을 확인했으며 최종 창 회귀는 5개다. S26의 상세·언어 선택과 영어/일본어 200% 화면에서 겹침 해소를 실제 확인했다. 영어·font_scale 1.0·충전 중 화면 유지 0으로 원복했고 이 검증에서는 평가·초기화를 실행하지 않았다.

Gradle 캐시 포장과 홈 Lint 생성물 누락 오류 후 해당 모듈 생성물만 재생성했다. 같은 전체 범위를 `build --max-workers=1 --no-build-cache`로 통과(5분 19초). Android/JVM 571개 실패/건너뜀 0, 외부 팩의 기존 1개 결과는 별도다. Reducer 184/184와 네이티브 PNG 회귀를 유지했으며 보호된 HTML/Gemini 변경은 수정·스테이징하지 않았다. 후속 수정·실기기 증거·문서를 두 번째 커밋으로 마무리한다.

## 16. 실전 도전 구현 전 문제 해결 (2026-10-28)

사용자가 선택한 행동 고르기·차이 비교·해독 조각의 구현 가능성을 조사한 뒤, ‘문제 먼저 해결하자’ 요청으로 콘텐츠·판정·영속화 기반을 구현했다(ADR-35·F-47). 새 화면 공개 전 단계이며 사진·OCR·온라인 사전·권한·서비스 전송은 추가하지 않았다. 자세한 설계·한계는 docs/sign-challenge-foundation.md와 docs/sign-challenge-foundation-review.md를 따른다.

### Red → Green

- 잘못된 참조·정답·강조 구간·로케일 선택지·검수 상태가 거부되지 않는 도메인 Red 3개와 독립 번들 누락 Red 1개를 실제 확인했다.
- 설명/응답 복원·첫 답 중복 방지·정확한 콘텐츠 버전 고정의 엔진 Red 3개, Room 응답 보존·DB v4 전환 Red 2개를 확인했다. JUnit 4/5 혼합 계약 실행기는 실제 실행 수를 확인하며 연결했다.
- `ChallengeCatalogRules`·활동 전체 로케일 폴백·독립 저장 포트/계약·`ChallengeEngine`·Room v4를 구현했다. 답과 다음 이동을 따로 원자 저장하며 기존 RatingEvent·Progress·SRS는 갱신하지 않는다. v1/v2/v3→v4 마이그레이션과 두 학습 모드의 초기화를 검증했다.
- 가능/불가/금지·전용·선불/후불의 9개 활동(설명 3·채점 6)을 영/일 편집 초안으로 준비했다. 독립 번들 제작기는 LF 바이트·크기·SHA-256을 만들며 버전을 덮어쓰지 않는다. 런타임 파서와 `verifyChallenges`를 전체 check·직접 assembleRelease에 연결했다. 기존 카드 팩 v1은 변경하지 않았다.

### 첫 커밋 → 리뷰 → 수정

스타일 정리 후 첫 전체 `build --max-workers=2`가 5분 32초에 통과했고 `e667d88`로 커밋했다. 첫 결과는 Android/JVM 598개 실패/오류/건너뜀 0이다. 전체 XML을 처음 합산한 599에는 별도 외부 팩의 과거 결과 1개가 포함되어 있어 분리했다.

커밋 후 리뷰에서 ID 전달 전 종료 복구·영어 발행본 없는 일본어 노출·응답 없는 커서의 묵인에 대해 도메인 Red 4개를 재현했다. 제작기의 manifest 예약 파일명 충돌·중복 JSON 키 묵인도 Python Red 2개를 재현했다. 최근 세션 조회, 영어 폴백 게이트, 진행/응답 일관성 검사, 예약 이름·중복 키 거부로 수정했다. 모든 유지 버전의 원본/번들/해시 검사와 실제 Room 유스케이스가 일반 학습 세션·복습일·평가 이벤트를 변경하지 않는 회귀도 추가했다.

후속 전체 `build --max-workers=2`는 5분 43초에 통과했다. 최종 Android/JVM **606개 실패/오류/건너뜀 0**(외부 팩의 과거 1개 제외), 콘텐츠 도구 Python **14개 통과**다. Android 검사는 첫 상태 대비 35개 늘었다. Reducer 분기·기존 네이티브 PNG·현지화·release 도구 배제·Lint·debug/release APK를 포함한다. 변경 없는 다른 Python 검사나 외부 팩 결과를 새 실행으로 집계하지 않았다. 실행 로그는 로컬 android/challenge-build.log·challenge-review-build.log다.

후속 코드는 전체 build 후 `6963e15`로 커밋했다. 마지막 실행 기록은 별도 문서 커밋으로 남긴다. 보호된 HTML/Gemini 미커밋 작업은 수정·스테이징·커밋하지 않았다.

### 남은 범위

기반 코드와 자동 검증을 완료했다. 새 문제 화면·사진 확보·실제 표기 수집·영/일 사람 검수·실기기/TalkBack·200% 신규 화면 회귀·온라인 사전/카메라는 후속이다. 새 활동은 모두 draft이며 release/benchmark에서 시작할 수 없다. 기존 출시 콘텐츠 수·사람 검수·서명/Play 게이트를 충족했다고 표시하지 않는다.

## 17. 실전 도전 화면 (2026-10-31)

16장 기반 위에 `:feature:challenge`(ViewModel·표시 모델·Compose 화면·en/ja 문자열)와 홈 진입·`challenge` 경로를 추가했다(ADR-35·F-47). 새 데이터 모델·DB·콘텐츠는 만들지 않았다. 상세 계약 대응은 docs/sign-challenge-screen.md를 따른다.

### Red → Green

- 빈 동작의 ViewModel로 13개 테스트가 실제 실패함을 확인한 뒤 구현했다: 초안 게이트, 설명 미채점 확인, 응답 전 정답·피드백·해설·강조 비노출, 연타 첫 답 고정, 저장 실패 잠금과 동일 attemptId 재시도, 이동 실패 후 정확히 한 단계 이동, 언어 변경 시 같은 활동 재현지화, 재생성 후 이어하기, 완료 결과, 버전 소실 시 기록 보존, 세션 소실 시 목록 복귀.
- 빈 화면으로 Robolectric 8개가 실제 실패함을 확인한 뒤 화면을 구현했다. 한국어 표지·선택지는 번들 글꼴+ko, 판정은 Polite 알림, 360×640·200%에서 선택지·다음 버튼 도달.
- 실제 Room·번들 초안·debug 게이트 E2E(홈→단원→설명→비교 정답→저장 확인→뒤로→이어하기)와 일본어·홈 진입 숨김·홈 게이트 테스트를 추가했다.

### 첫 커밋 → 리뷰 → 수정

스타일 정리 후 첫 전체 `build --max-workers=2`가 6분 3초에 통과해 `dd37785`로 커밋했다. Android/JVM 631개 실패/오류/건너뜀 0(외부 팩의 과거 1개 제외).

커밋 후 리뷰에서 2건을 재현 테스트로 먼저 확인했다. ① 저장이 Room에서 대기 중일 때 언어를 바꾸면 결과가 이전 언어로 남고 다시 현지화되지 않았다(표시 언어를 요청 언어가 아닌 현재 언어로 기록). ② 단원 목록의 저장 실패 잠금 중에도 시작/이어하기 버튼이 활성으로 보이며 입력이 무시됐다. 요청 언어를 결과에 기록하고 저장 후 언어 확인을 반복하도록, 목록 버튼은 잠금 상태를 따르도록 수정했다. E2E의 응답 순서 의존(Room 반환 순서 미보장)도 제거했다.

후속 전체 `build --max-workers=2`는 5분 5초에 통과했다. 최종 Android/JVM **633개 실패/오류/건너뜀 0**(16장 606개 대비 +27). 기존 네이티브 PNG는 갱신하지 않았다. `f201992`로 커밋했다. 로컬 로그는 android/challenge-screen-build.log·challenge-screen-review-build.log다. 보호된 HTML/Gemini 미커밋 작업은 수정·스테이징·커밋하지 않았다.

### 화면 검토 후 수정 (2026-10-31)

기기가 연결되지 않아 실제 앱 구성(Room·번들 초안)을 Robolectric으로 렌더링해 영어 100%/200%·일본어의 홈→결과 27장을 검토했다(임시 캡처 테스트는 삭제). 2건을 재현 테스트 3개로 먼저 확인했다. ① 한국어 로케일을 문단 스타일에만 넣어 낭독 텍스트에 `ko` 구간이 없었다(TalkBack이 영어 음성으로 읽음). ② 200%에서 상단의 단계 표시가 폭을 차지해 제목이 단어 중간에서 끊겼다. 한국어 텍스트 전체에 `ko` 구간을 추가하고, 단계 표시를 활동 태그 줄로 옮겼다. 전체 `build --max-workers=2` 5분 41초 통과, Android/JVM **636개 실패/오류/건너뜀 0**. `a9f9d11`로 커밋했다. 로컬 로그 android/challenge-a11y-build.log.

### 남은 범위

9개 활동은 모두 draft라 release/benchmark에는 진입이 없다. 사진·현장 수집·영/일 사람 검수·발행, 실기기 TalkBack/성능, 새 화면 PNG 기준, 콘텐츠의 단원 제목 필드는 후속이다.

## 18. 간판 여권·미션·실전 도전 v2 (2026-10-31)

사용자 요청("기능 전부 구현, 질문 없이 추천대로, 보고서 기록")에 따라 조사 문서의 1순위 '간판 여권'과 목적별 미션, 교통·화장실 도전 단원을 구현했다(ADR-36). OCR·온라인 사전·위젯은 약관·키·의존성 결정이 필요해 보류했다. 범위 결정·검증·남은 결정은 docs/feature-implementation-report-2026-10-31.md에 있다.

- 첫 전체 build 후 `24c0566` 커밋. 커밋 후 리뷰에서 카메라 복귀 중 프로세스 종료 시 사진 유실, 답을 본 뒤 추측이 '먼저 맞힘'으로 저장되는 문제를 재현 테스트 3개로 확인하고 수정해 `11c72ce`로 커밋했다.
- 최종 전체 `build --max-workers=2` 5분 37초 통과. Android/JVM **681개 실패/오류/건너뜀 0**. 콘텐츠 도구 Python 14개 통과. 로컬 로그 android/features-build.log·features-review-build.log.
- 모든 새 콘텐츠는 편집 초안이며 release 진입은 숨겨진다. 실기기·TalkBack·사용자 검증은 후속이다.

## 19. ML Kit 한국어 OCR (2026-10-31)

사용자가 ML Kit 약관에 동의해 간판 여권에 요청 시에만 동작하는 기기 내 한국어 OCR 후보 제안을 추가했다(`com.google.mlkit:text-recognition-korean:16.0.1`, 앱 포함형). 도메인 규칙·ViewModel·화면 Red를 확인한 뒤 구현해 `5a2ac97`로 커밋했다. 커밋 후 리뷰에서 ML Kit 시작 Provider가 모든 실행에서 초기화되는 문제를 매니페스트 재현 테스트로 확인하고, Provider 제거와 첫 요청 시 초기화로 수정했다(`d2be7ac`). ML Kit 진단 전송을 반영해 개인정보 안내를 고치고 개인정보 화면 PNG 5장을 명시적으로 갱신·확인했다. release 범용 APK는 9.4MB → 52.8MB(ABI 4종 네이티브 라이브러리)이며, 최종 전체 build Android/JVM 689개 실패/건너뜀 0. 실기기 인식률·전송 시점은 확인하지 않았다. 상세는 docs/feature-implementation-report-2026-10-31.md 8장.

## 20. 한눈 속도 훈련 인수인계 완료 (2026-11-01)

Claude가 미커밋으로 남긴 `:feature:glance`·도메인·Room v6·홈 진입·E2E를 이어받았다. 구조 테스트의 `Text("+")` 하드코딩 실패를 실제 재현한 뒤 준비 십자를 Canvas로 바꾸고, 사진 요청에 `crossfade(false)`를 명시했다. ADR-37과 docs/glance-training.md에 별도 저장·계단법·진도 초기화·측정 해석을 기록했다.

### 첫 전체 build → 커밋 → 리뷰

`ktlintFormat`을 별도로 실행한 뒤 전체 `build --max-workers=2`가 4분 33초에 통과했다. Android/JVM **718개 실패·오류·건너뜀 0**(외부 팩의 과거 결과 1개 제외), 기존 PNG 갱신 없음. `56aec3d`로 커밋했다. 로컬 로그 android/glance-red.log·glance-build.log.

커밋 후 리뷰에서 콘텐츠 오류 잔류·백그라운드 노출 진행·늦은 언어 읽기·동일 시각 기록 순서·사진 실패의 글자 대체·사진 무응답을 **실패하는 테스트 6개**로 먼저 확인했다. 성공 시 오류 해제와 시작 게이트, PAUSED/Resumed 상태, 현재 언어 확인, 밀리초 시각/ID 순 재계산, 사진 전용 재시도와 10초 시간 초과로 수정했다. 사진 재시도가 실제 새 요청을 만들고 준비 후 진행하는 것과 일본어 360×640·200%의 선택지 도달도 회귀로 확인했다. 관련 도메인·ViewModel·화면 검사는 모두 통과했다. 로컬 로그 android/glance-review-red.log·glance-image-red.log·glance-review-green.log.

후속 전체 build는 5분 58초에 통과했다. 추가로 영어 200% 오류 화면의 실제 재시도 클릭이 실패하는 Red 1개를 확인해, 오류 안내·버튼을 고정 사진 영역 밖으로 옮겼다. 총 리뷰 재현은 7건이다. 로컬 로그 android/glance-large-error-red.log·glance-large-error-green.log.

큰 글꼴 수정 후 화면 10개를 별도 통과하고, 스타일 정리 뒤 최종 전체 `build --max-workers=2`가 **6분 48초에 통과**했다. Android/JVM **726개 실패·오류·건너뜀 0**(기능 도입 전 689개 대비 +37, 외부 팩의 과거 결과 1개 제외)이며, 기존 PNG·현지화·구조·Reducer 분기·Lint·debug/release APK 검사를 포함한다. 홈→훈련→실제 Room 저장 E2E와 일본어 200% 선택지·영어 200% 재시도 클릭도 통과했다. 리뷰 수정은 `88d28a8`로 커밋했고, 최종 실행 기록은 별도 문서 커밋으로 남긴다. 최종 로그 android/glance-final-build.log. 변경 없는 별도 Python 검사·외부 팩 결과를 새 실행으로 집계하지 않았다.

### 남은 범위

새 외부 API 호출 없이 설치 카드 사진을 사용하며 카드 평가·SRS·여권 기록과 분리한다. 시간 지표는 목표 설정과 프레임 기반 추정치를 구분한다. 회차별 그래프는 목표 노출 평균이고 중도 종료 회차도 포함하므로 실력 향상·최소 인식 시간으로 단정하지 않는다. 실제 프레임·TalkBack·사용자 효과·영/일 검수·콘텐츠 발행·출시 게이트는 별도다. 보호된 HTML/Gemini와 루트 CLAUDE-HANDOFF.md·CODEX-HANDOFF.md는 수정·커밋하지 않는다.

## 21. 개인 간판 사진 갤러리 (2026-11-01)

사용자의 "본인이 찍거나 OCR에 썼던 간판을 다시 볼 갤러리" 요청으로 `:feature:gallery`·`SignGallery`·`GalleryStore`·Room v7을 추가했다(ADR-38). 홈과 하단 Photos에서 열고 촬영/선택 직후 저장한다. 날짜순 목록·상세·1~4배 확대/이동·OCR 원문·명시적 읽기 재시도·삭제 확인을 제공한다. 카드 수·카드 매칭·여권 저장 성공과 독립적이며 기존 단어 검수·발행 게이트는 유지한다.

### Red → Green

- 빈 갤러리 유스케이스로 저장·원본 정리·OCR 실패/삭제·누락 파일·텍스트 제한 등 도메인 7개 Red를 실제 확인한 뒤 구현했다.
- Room 구현과 v6→v7 이관 Red를 확인했다. 사진별 기존 여권 기록을 한 번만 이관하고 원본 파일은 지연 복사한다. 메모리/Room 계약·손상 행·진도 초기화 보존·독립 사본·안전한 경로를 검사했다.
- 여권/OCR 경로에서 취소 후 사진/원문 보존과 이관 중 복사 실패의 원본 보호 Red 2개, ViewModel Red 5개, Compose 화면 Red 4개, 조립 루트의 여권→갤러리 연결 Red 1개를 확인한 뒤 연결했다.
- 실제 Room·발행 카드 0장인 앱에서 촬영 사진 취소→Photos→상세→확대→삭제를 검증한다. 일본어 360×640·200%의 상세 버튼 도달도 포함한다. 새 외부 API·의존성·권한은 추가하지 않았다.

### 전체 build → 커밋 → 리뷰

별도 `ktlintFormat` 후 첫 전체 `build --max-workers=2`는 9분 29초에 통과했다. Android/JVM **754개 실패·오류·건너뜀 0**(외부 팩의 과거 결과 1개 제외)이며 `e3f6c08`로 커밋했다. 로컬 로그 android/gallery-build.log.

커밋 후 리뷰에서 초기 촬영 결과 유실·목록보다 빠른 선택 발행·재진입 시 목록 정체·손상 메타데이터 사진의 오삭제·저장 직후 오류 복구·Windows/Robolectric 파일 디코딩의 **Red 6개**를 확인했다. 지연 입력·선택/목록 동시 발행·재조회·원시 파일 참조 보호·저장 결과 복구·전용 JPEG 디코더로 수정했다. 실제 이미지 로드 성공을 기다린 뒤 grid/detail/zoom PNG를 출력해 확인했다. 원본/썸네일 디코딩과 기존 여권 촬영·실제 Room E2E도 통과했다. 로컬 로그 android/gallery-review-red.log·gallery-review-green.log.

후속 전체 build도 9분 29초에 통과했다. 추가 화면 복원 검사에서 현재 선택한 사진이 마지막 촬영 사진으로 덮이는 Red 1개를 재현해, 자동 선택의 소비 상태를 저장·복원하도록 고쳤다. 화면 테스트 5개가 통과했으며 리뷰 재현은 총 7건이다. 로컬 로그 android/gallery-restore-red.log·gallery-restore-green.log.

최종 전체 `build --max-workers=2`는 **5분 52초에 통과**, Android/JVM **761개 실패·오류·건너뜀 0**이다(기능 도입 전 726개 대비 +35, 외부 팩의 과거 1개 제외). 기존 PNG 기준 비교·현지화·구조·Reducer 분기 100%·release 도구 제외·Lint·debug/release APK를 포함한다. 실제 JPEG/썸네일 디코딩, 갤러리 재진입과 촬영 취소 후 보존·확대·삭제의 실제 Room E2E 2개, 화면 복원·일본어 200%가 통과했다. 리뷰 수정은 `0fb4952`로 커밋했고 최종 기록은 별도 문서 커밋으로 남긴다. 로그 android/gallery-final-build.log. 변경 없는 별도 Python·외부 팩 검사를 새 실행으로 집계하지 않았다. 보호된 HTML/Gemini 및 루트 인수인계 파일은 수정·커밋하지 않았다.

### 남은 범위

실기기 카메라/사진 선택기·실제 한국어 인식률·TalkBack·사진 용량 측정·문구 원어민 검수는 후속이다. 실제 사진은 백업하지 않고, DB의 시각·OCR 글자는 시스템 백업 정책을 따른다. 진도 초기화는 갤러리를 보존하며, 여권과 갤러리는 서로 독립 사본을 삭제한다. 기존 콘텐츠 발행·서명/Play·출시 게이트를 완료했다고 표시하지 않는다. 세부는 docs/sign-gallery.md를 따른다.

## 22. S20 첫 OCR 요청 오류 수정 (2026-11-01)

S20 Ultra(SM-G988N) 설치 후 사용자가 `Text could not be read` 오류를 보고했다. 초기화 공급자를 제거한 환경에서 실제 `InputImage.fromFilePath`가 `MlKitContext has not been initialized`로 실패하는 Red 1개를 재현했다. 이미지 입력 생성 자체가 ML Kit 서비스를 사용하는데 기존 초기화는 그 다음에 평가하는 지연 인식기 생성에 있었다. 초기화를 입력 생성 앞으로 옮겨 갤러리와 여권의 공통 읽기 어댑터를 수정했다. 시작 시 초기화하지 않는 정책과 사진·DB는 유지한다.

회귀 테스트는 공급자 없는 첫 입력 생성·요청 전 초기화 없음·두 번째 읽기 인스턴스의 초기화 재사용을 검사한다. JVM의 이미지 내용/치수 모의 동작은 인식률 검사로 사용하지 않는다. Red/Green 로그는 android/ocr-red.log·ocr-green.log다.

별도 `ktlintFormat` 후 전체 `build --max-workers=2`가 **6분 34초**, Android/JVM **762개 실패·오류·건너뜀 0**으로 통과했다(과거 외부 팩 1개 제외). 로그 android/ocr-build.log. debug APK를 S20에 데이터 보존 업데이트 설치했고, 기존 갤러리 사진의 읽기 버튼을 눌러 한국어 결과가 표시되고 오류 문구가 사라진 것을 실제 UI 트리에서 확인했다. 사용자 사진·인식 원문은 저장소에 복사하지 않았고 임시 기기 UI 진단 파일도 제거했다.

수정·회귀·검증 문서를 `df15502`로 커밋한 뒤 초기화 호출 순서·동기화·두 읽기 어댑터의 공유·IO 실행·시작 시 비활성·파일/DB 보존을 리뷰했다. 추가 명백한 버그 후보는 발견하지 않아 코드 재수정은 없었다. 실제 확인은 저장된 사진 한 장이며 다양한 촬영 조건의 OCR 인식률·카메라/선택기·TalkBack·기존 출시 게이트 전체 완료를 뜻하지 않는다. 상세는 docs/sign-gallery.md를 따른다.

## 23. 간판 글꼴 OCR 조사·독립 실험 (2026-11-01)

외국인이 사진에서 발음·단어 뜻·업종을 확인할 때 오독을 알아차리지 못한다는 요청에 따라 공식 문서·모델·라이선스 조사와 공개 표본 실측을 진행했다. 제품 OCR/DB/사진을 변경하지 않고 `-Phannun.ocrLab=true`에서만 포함하는 독립 debug 패키지 `app.hannun.ocrlab`과 Python 도구를 추가했다. 실제 제품 사진 저장 소스를 공유하고 인터넷 권한을 제거했다. 공개 GIST_Signboard의 고정 revision·CSV Git blob 해시·범위 다운로드 일관성·표본 SHA256, 한국어 모델과 runtime 배포 SHA256을 확인했다. 전체 아카이브 LFS 해시 검증은 하지 않았다.

24장면의 한국어 글자 조각 64개에서 S20 ML Kit 완전 일치는 원본 22·제품 저장 22·경계 추가 26개다. 한국어 전용 PP-OCRv5의 PC recognition-only 실행은 49개이며 기기·검출 유무가 달라 전체 앱 성능 비교가 아니다. artistic 9개는 각각 0·0·0·4개다. 같은 상호 반복·편의 표집·학습 중복 미확인 때문에 일반 정확도로 발표하지 않는다. 높은 confidence의 오독과 다른 모델의 상호 오독을 확인했으며 확정 설명 연결/엔진 교체를 보류한다. 다음은 독립 촬영 장면과 S20 전체 검출+인식 검증이다.

Kotlin 입력 Red 3개·경계 처리 Red 1개와 Python 채점·표본 선택·다운로드 검증·CTC·전처리 Red→Green을 확인했다. 별도 ktlintFormat 후 실험 assembleDebug와 전체 build가 43초에 통과했고 Android/JVM 766개 실패·오류·건너뜀 0이다(과거 외부 팩 1개 제외). Python 11개도 통과했다. 원시 결과 재채점과 두 차례 기기 결과의 동일성을 확인했다. 첫 커밋 `3d186de` 후 입력 검증·출력 집계·모델 해독·저장 파이프라인 공유·실험 격리를 리뷰했고 추가 코드 수정이 필요한 명백한 문제는 발견하지 않았다. 원시 결과가 남는 실패 특성은 README에 성공 메시지 확인 절차로 기록했다. 실험 패키지와 공개 표본은 S20에서 제거했고 기존 제품 앱/사용자 사진은 보존했다. 보호된 HTML/Gemini 작업은 커밋하지 않았다. 상세와 재현 자료는 docs/ocr-sign-font-pilot.md·docs/ocr-sign-font-research.md·android/tools/ocr_lab/README.md다. 실제 콘텐츠/기기/출시 게이트 완료로 표시하지 않는다.

## 24. S20 한국어 모델·전체 사진 검증 (2026-11-01)

사용자의 다음 검증 요청으로 별도 실험 패키지에 ONNX Runtime Android1.31.1 CPU와 SHA256 고정 한국어 모델 실행을 추가했다. 런타임은 공식 Maven SHA1과 교차 확인하고 Gradle의 AAR/POM SHA2568줄만 추가했다. 제품 앱에 의존성을 추가하지 않았다. 실제 모델은 공개 사진과 함께 외부 실험 폴더에 두고 APK/저장소에 포함하지 않았다. 요청 바이트 SHA256을 출력 파일명에 넣고 덮어쓰기를 거절한다. 기기에는 정답/정답 위치를 보내지 않는다.

Kotlin CTC/전처리 테스트2개는 미구현 컴파일 Red 후 구현·실행을 확인했다. Python 전체 사진 누락/오독 분모·1:1매칭 Red2개, 원본 경로 참조 Red1개, 정답/위치 매칭의 사례별 모순 Red1개를 확인하고 수정했다. 별도 ktlintFormat, targeted 검사/assembleDebug 후 전체 build가34초에 통과했다. Android/JVM768개 실패·오류·건너뜀0(과거 외부 팩1개 제외), Python15개 통과다. 로그는 android/ocr-stage2-red.log·ocr-stage2-green.log·ocr-stage2-build.log다.

S20 Ultra API33/arm64에서 이전 crop64개 중49개(artistic9개 중5개)를 맞혔다. 전체 사진8장·한국어 정답23개는 원본 ML Kit의 줄 제안8개/위치+글자3개, 같은 영역을 한국어 모델로 읽으면6개다. 실제 제품 max1600/JPEG85 저장 조건에서는 영역7개, ML Kit2개·한국어3개 일치다. 한국어 경로의 사진당 처리 중앙값은 원본1.17초·저장0.80초이며 UI/최초 모델 로드·발열을 제외한 1회 관측이다. PSS는 순간값이고 debug 범용 실험 APK는199,806,196bytes(모델 별도)이므로 모델 크기만을 최종 앱 용량 증가로 주장하지 않는다. 정답 다각형의 AABB IoU≥0.5/1:1·NFC완전일치 기준이며 편의 표본·기존 장면 중복·학습 중복 미확인·합쳐진 줄 감점의 한계를 기록했다. 독립 검출기를 검증한 것이 아니며 모델 교체/확정 설명 연결은 보류한다.

첫 커밋 `04e82f2` 뒤 해시/형상·CTC·전처리·원근/좌표 환산·실패 분모·요청 바인딩·제품 격리를 리뷰했다. 실제 요청 bytes의 base64/SHA256,96개 결과 행, 원시 결과 재채점과 보관 집계 일치를 확인했고 추가 명백한 코드 오류는 발견하지 않았다. 별도 실험 패키지를 S20에서 제거했고 `app.hannun` 설치 유지를 확인했다. 개인 사진·DB·보호된 HTML/Gemini 작업은 보존했다. 다음 비교는 독립 문자 검출기 또는 영역 분할·확대 검출, 별도 장면으로의 정확도 검증이다. 상세는 docs/ocr-s20-full-photo-validation.md·android/tools/ocr_lab/README.md·results/device-02다. 출시 게이트 완료를 뜻하지 않는다.

## 25. S20 사진 분할·확대 비교 (2026-11-02)

사용자가 선택한 사진 분할·확대 경로를 별도 `:ocr-lab`에서 구현·측정했다. 전체 사진1회와 각 축60% 크기의4구역(20% 겹침)을 최대1.5배/긴 변3072px로 읽는다. 타일 좌표를 사진 좌표로 환산하고 고정 NMS IoU≥0.5로 중복을 병합한 뒤 기존 한국어 모델을 실행한다. 경계 잘림·입력 글자 높이·pass·결정적 동률 순서만 사용하고 정답/사전/confidence 임계값으로 선택하지 않는다. 전체 사진 대조군에는 병합을 적용하지 않았다. 중복 억제 기록과 선택 pass를 원시 결과에 보존했다.

Kotlin의 홀수 크기 전체 커버·확대/오프셋 좌표 환산·상충 중복 억제·인접 영역 보존/순서 안정성4개 Red를 실제 실패로 확인한 뒤 구현했다. 재채점에서 정답과 다른 답이 같은 정답 영역에 함께 있는 문제를 숨기지 않도록 Python 상충 후보 진단 Red1개→Green을 추가했다. 별도 ktlintFormat, targeted 테스트/assembleDebug 후 전체 build18초 통과. Android/JVM772개 실패·오류·건너뜀0(과거 외부 팩1개 제외), Python16개 통과다. 로그는 android/ocr-tiles-red.log·ocr-tiles-green.log·ocr-tiles-build.log다.

같은 공개 사진8장/한국어 정답23개를 S20에서 대조군→분할군으로 각각1회 측정했다. 원본 위치는8→10개지만 ML Kit 완전일치는3→3, 한국어 모델은6→6으로 그대로이며 각각 새 정답1개/기존 정답 손실1개가 있었다. 저장본 위치는7→8개, ML Kit2→3개, 한국어3→5개다. 다만 ‘은하수’와 ‘노래를은하’가 함께 남아 저장본 한국어 분할의 상충 후보 없는 완전일치는4개다. 이 사후 진단도 실제 앱의 안전한 응답률은 아니다. 한국어 처리 중앙값은 원본1.20→2.90초, 저장0.83→2.18초다. 기존 장면의 편의 표본·정답 AABB IoU기준·후보 합침/나눔·전체언어 precision 미측정·순서/발열 미통제의 범위를 기록했다. 제품 기본 경로/확정 설명 연결은 보류하고 독립 문자 검출기를 다음 비교로 남긴다.

첫 커밋 `39ea053` 후 경계/좌표·확대 상한·비트맵 해제·중복/회귀·상충 진단·분모·요청 바인딩·대조군 보존을 리뷰했다. 원시64행·재채점/집계·측정 APK해시, Git blob의 LF 요청 SHA256 일치를 확인했고 추가 명백한 코드 오류는 발견하지 않았다. 실험 앱과 공개 자료를 S20에서 제거했고 기존 `app.hannun` 설치 유지를 확인했다. 개인 사진/DB·보호된 HTML/Gemini 작업은 보존했다. 상세·재현 자료는 docs/ocr-s20-tile-validation.md·android/tools/ocr_lab/README.md·results/tiles-03다. 출시 게이트 완료를 뜻하지 않는다.

## 26. S20 독립 문자 검출기 검증 (2026-11-02)

사용자의 다음 검증 요청으로 선택형 실험 모듈에 PP-OCRv5_mobile_det(RapidAI ONNX,4,819,576bytes,고정 SHA256)와 OpenCV Android4.12.0을 추가했다. 모델 자체 YAML의 긴 변960/32배수·BGR 정규화·DB .3/.6/max1000/unclip1.5를 고정하고 기존 한국어 인식 모델로 읽는다. 새 경로는 ML Kit 클라이언트를 만들거나 호출하지 않으며 제품 앱에 연결하지 않았다. Gradle 검증은 OpenCV AAR/module8줄만 추가했고 공식 Maven SHA1도 교차 확인했다. 참조 Clipper 소스의 고정 태그 Git blob/SHA256·Boost 원문/출처도 보존했다.

전처리/크기/정렬/확장 Kotlin4개 Red를 실제 실패로 확인했다. 첫 기기 실행의 OpenCV desktop식 라이브러리명 불일치를 실제 arm64 APK 검증 Red로 재현하고 안정적인 Android 이름으로 고쳤다. 연속 사각형 확장과 PC Clipper의 차이는 회전/분수/음수 좌표5종의 방향 support 골든 Red로 재현해 정수 원호 확장으로 수정했다. 별도 ktlintFormat 후 최종 전체 build33초, Android/JVM778개 실패·오류·건너뜀0(과거 외부 팩1개 제외), 기존 Python16개 통과다. 로컬 로그는 android/ocr-detector-red.log·ocr-detector-native-red.log·ocr-detector-offset-red.log·ocr-detector-final-build.log다.

최종 동일 APK에서 대조군/진단/기록 없는 속도 측정을 순서대로 실행했다. 같은 공개8장/한국어 정답23개에서 원본의 기존 영역+한국어 인식은 위치8/완전일치6개, 전용 검출+한국어는13/10개다. 저장본은 각각7/3개와12/7개다. 원본은 새 정답6개/기존 손실2개, 저장본은 새 정답4개/기존 손실0개다. 완전일치에 동반된 상충 후보는0이나 전체 출력 오답률/precision 검증은 아니다. 새 경로의 중앙값은 원본1.23초·저장1.23초, 최대1.82/1.60초이며 UI/초기 모델/맵 기록을 제외한1회 관측이다. PSS는 원본303~333MiB·저장282~303MiB 순간값이며 최고 메모리/제품 증가량은 아니다. 범용 debug APK331,349,225bytes는 여러 ABI/OpenCV/ORT/ML Kit를 포함하고 모델은 별도다.

기기 확률 맵16개/33,423,360bytes를 SHA256 확인해 PC OpenCV4.12.0/NumPy2.2.6/pyclipper1.3.0.post6의 격리 환경에서 대조했다. 기기 영역130개 중129개가 IoU0.95 이상 일치했고 이129개는 AABB가 같았다. PC131개/잔여 경계 차이가 있어 완전 수치 동등성으로 표시하지 않는다. 두 후처리의 이번 정답 위치 매칭은 원본13·저장12개로 대상별 일치 여부까지 같았다. 맵을 저장한 진단과 저장 없는 측정의 문자/좌표/상태도 같았다. 초기 크래시/이전 확장 결과를 최종96행 성적으로 집계하지 않았다.

첫 커밋 `1d93fc5` 후 해시/형상·정수화·원근/좌표·네이티브 로더·실패 분모·검출 독립성·진단/속도 분리·라이선스를 리뷰했다. Git LF 요청 바이트·96행·원시 재채점/집계·입력/맵/APK 해시·참조 위치 일치를 확인했다. 잔여 수치 차이·반복 편의 표본/학습 중복 미확인·낮은 성적/자원 비용은 미해결이다. 후보는 전용 검출기로 좁히되 제품 교체·자동 발음/뜻/업종 확정은 보류하고 별도 장면/전체 오답·거절 기준 평가를 다음으로 남긴다. 실험 앱을 S20에서 제거했고 제품 앱 설치/개인 자료·보호된 HTML/Gemini 작업은 보존했다. docs/ocr-s20-detector-validation.md·android/tools/ocr_lab/README.md·results/detector-04를 따른다. 출시 게이트 완료를 뜻하지 않는다.

## 27. 공개 간판100장·여행 시점 확대 검증 (2026-11-02)

사용자의 직접100장 촬영 대신 검색한 사진으로 정면 외 시점을 검증하라는 요청을 수행했다. 공개 자료를 조사해 무료 CC BY4.0 GIST_Signboard의 고정 revision을 재사용하되 이전 crop/full-scene에 등장한24개 장면 ID를 모두 제외했다. 다음100개 적격 장면을 모델 성적과 무관한 아카이브 순서로 선정했고 사진 해시도100개 모두 다르다. 정답357개는 주석의 한국어/판독 가능 대상을 보존했다. metadata Git blob을 검사하고 제한 range 스트림에서 선택 이미지92,470,959byte를 별도 range 재수신해 개별 해시를 대조했다. 전체13.9GB 아카이브 LFS 검증은 아니다.

OCR 결과를 열기 전 contact sheet5개를 Codex가 육안으로 훑어 정면에 가까움30장·올려다봄34장·옆시점36장으로 대략 분류했다. 실제 촬영 각도 계측이나 사람 이중 검수가 아니다. 주석 도형 기반 기하 분류는 별도로 남기고 사각형이 아닌105개 주석을 정면으로 간주하지 않았다. 서로 다른 가게100곳/지역 분리/완전 야간/학습 중복 검증은 아니며 같은 가게/인접 사진이 반복될 수 있다. 모델 요청에는 ID/경로/해시만 전달하고 정답/좌표/각도 라벨을 전달하지 않았다. 임계값·모델·원근 보정은 이번 정답을 보고 바꾸지 않았다.

중복 제외·기하 분류2개 Red를 실제 실패로 확인해 구현했다. 공백 진단의 누락 분모 테스트1개 Red도 확인하고 공백만 제거한 보조 지표를 구현했다. Python19개 통과, 최종 전체 build11초·Android/JVM778개 실패/오류/건너뜀0(과거 외부 팩 결과 제외)다. 실험 APK는 이전과 동일 SHA256 `6db2e2ba1704e7b03078f892557e69017eb323b6c4de4a3214cae4e88fb0c0c4`이며 제품 코드는 변경하지 않았다.

S20에서 전용 검출+한국어 원본100→저장100→기존 방식 저장100 순서로 실행해600행을 회수했고 사진/줄 실행 오류는0이다. 저장본 전용 검출은 위치174/완전일치95개(26.6%), 공백 무시107개(30.0%)다. 원본은 위치167/완전일치88개(24.6%), 공백 무시98개다. 저장본 시점별 엄격 완전일치는 정면35/85·올려다봄34/141·옆26/131이고 장식 글꼴5/47이다. 기존 ML Kit 저장본은37/357, ML Kit 영역+한국어는57/357이다. 새 방식이 낫지만 자동 발음/뜻/업종 확정은 보류한다. 위 비율은 주석된 대상의 위치+문자 재현율이며 전체 출력 precision/안전 응답률이 아니다. 같은 사진에서 조건을 통제한 실험이 아니므로 시점 하나의 인과 효과라고 주장하지 않는다.

새 경로 중앙값은 원본/저장 약1초, 최대3.59/3.24초다. UI/초기 모델 제외·가져오기/검출/인식 포함이며 순서/열 통제 벤치마크는 아니다. PSS 순간값과 APK 다중 ABI 용량을 최고 메모리/제품 증가량으로 설명하지 않는다. 완료 후 실험 앱만 제거하고 제품 `app.hannun` 설치 유지·개인 사진/DB 보존을 확인했다.

첫 커밋 `3496f6b` 후 수집 경계·입력 해시/라벨 비전달·장면 제외·시점/도형 구분·누락 분모·일대일 매칭/공백 진단·태그 중복·precision 한계·제품 격리를 리뷰했다. 추가 명백한 코드 버그는 발견하지 않았다. Git blob의 LF 요청/모든 JSON 해시·원시600행·새 사진100개·각도/기하 분모 합계357·재채점 일치·APK 해시를 실제 대조했다. 보호된 HTML/Gemini 변경은 스테이징하지 않았다. 상세는 docs/ocr-public-angle-validation.md·android/tools/ocr_lab/README.md·results/angles-05다. 실제 야간/흔들림·전체 출력 오독/거절 기준·여행 카메라 흐름/발열 게이트는 남아 있으며 출시 검증 완료가 아니다.

## 28. 무료 OCR 심층 조사·검출/인식 원인 분리 (2026-11-02)

사용자의 강도 높은 조사 요청으로 공식 모델/SDK·원 논문·구현을 조사했다. ML Kit/Korean v5/v6 검출/Qota/EasyOCR/CRAFT/Tesseract/PARSeq/TPS++/대형 문서 모델을 한국어 지원·온디바이스 이식·비용/공개 조건·실측 여부로 구분했다. 공식 v6 인식 언어 목록에 한국어가 없는 점과 v6 검출기 교체 가능성은 분리했다. 문서 벤치마크 점수를 간판 정확도로 옮기거나 공개 모델을 무조건 무료 운영 가능으로 설명하지 않았다. 후보별 근거/한계/다음 단계는 docs/ocr-deep-investigation.md에 출처와 함께 남겼다.

실제 v5 ONNX 문자 목록과 앞100장/357개 정답의 지원 범위를 대조했고 미지원 문자는0개다. 주석의 꼭짓점 시작/순회 방향이 일정하지 않은데 이전 보조 도형 분류가 이를 가정한 오류를 발견했다. 실제 gist_222 가로 문구가 세로로 분류되는 모든 시작/양쪽 순회 회귀 Red를 확인해 수정했다. 수평 변 길이 동률에서도 결과가 변하는 별도 Red도 재현해 결정적으로 고쳤다.75개 보조 라벨이 변경돼 수평209·기울기/비율20·세로로 긴 사각형23·비사각형105개다. 이전 angles-05 JSON/해시는 보존하고 research-06의 v2 집계/수정 목록을 추가했다. 전체/육안 시점/글꼴 성적 불변을 재계산 assert로 확인하고 이전 보고서에 정정했다.

새 Qota-OCR FP32는 작성자 카드에서 Apache2.0/문서용으로 소개된 후보이며 간판/사진 성능을 보장하지 않는다. HF 고정 revision b3e644a61b307b55d82839016576cbee03670d58·ONNX26,743,431byte LFS SHA256과 문자 목록/config Git blob·해시를 확인했다. 원격 custom Python은 실행하지 않았다. 공식 PyPI의 ONNX Runtime1.31.1 cp312 wheel도 해시 확인 후 실험 폴더에 격리했고 앞 NumPy2.2.6/OpenCV4.12.0을 재사용했다. 가중치/사진/wheel은 ignored에만 두고 JSON 결과/출처만 커밋했다. 새 모델을 S20/제품에 연결하지 않았다.

crop 점 순서 Red도 확인한 후 원본357개를 주석 AABB/4점 보정으로 읽는2모델 진단1428행을 실행했다. 현재 v5는 AABB224/보정238개, Qota는254/259개 완전일치다. 공백 무시는 현재243/263·Qota266/269개다. Qota 보정은 새 정답51개/기존 손실30개이고 장식 글꼴은21→20/47로 해결되지 않았다. 정답 좌표를 준 PC 진단이지 앱 성적이나 엄밀한 상한이 아니다. 실제 기기 검출 원본 AABB를 고정한 추가200개 장면 행의 동일 PC crop 비교는 현재85→Qota101/357·위치167개 불변이다. Android4점 warp/저장 조건·기기 속도와 섞지 않았다. 모든 추론 행/줄 실행 오류0이다.

고정 긴 변960에서 정답 AABB의 짧은 변 대용 지표16px 미만91개 중 위치24/완전일치16,16~32px106개 중37/18,32px 이상160개 중106/54다. 실제 문자 크기/인과 효과가 아니라 고해상도 관심 영역 검출 비교의 단서다. minAreaRect의 회전 사각형을4점 warp한다고 진짜 간판 평면 사다리꼴/곡면 왜곡이 복원되는 것은 아닌 점도 코드/공식 구현으로 확인했다. 현재 우선 순위는 원본 관심 영역 확보→검출 비교→인식 후보의 Android 비교이며 검증 전 개선을 약속하지 않는다.

보관 저장본의 confidence≥0.99 주석 대응 출력60개 중 공백 무시56개 일치/4개 불일치다. 합침/기호 차이를 실제 철자 오독과 구분했으며 ‘러블리베베→리블리베베’0.9921 등 실제 오독이 남는다. ML Kit와 한국어 모델의 위치/문자 합의39개도 ‘공인중개사사무소→공인증개사사무소’에 함께 틀렸다. 전역 precision/독립 보정 세트/제품 수락 기준은 아니다. 정답 포함을 허용하는 느슨한 진단도120/357이며 자동 의미/발음 확정 근거로 쓰지 않는다. 이번100장은 이미 후보 선택에 쓰여 최종 독립 시험이 아니며 새 가게/지역·야간·전체 출력/거절 정책 검증은 남긴다.

Python22개 실패/오류0, 첫 커밋 전 전체 build7초·Android/JVM778개 실패/오류/건너뜀0다. 첫 커밋 `724abac` 뒤 입력/모델/config 해시·사전 순서·정답 좌표 제공 여부·동일 crop 공정성·실패 분모·회전/범위·역사 자료 보존·글꼴/경계/오독 구분·조건부 confidence/합의 분모·라이선스/제품 격리를 자체 리뷰했다. Git blob 해시 대조에서 파생 pixel-proxy.json의 Windows CRLF→Git LF로 인한 manifest 불일치를 실제 재현했고, 감사 도구에서 LF를 강제 생성하고 manifest를 재결합해 고쳤다. 수치는 같으며 원시 추론/역사 입력은 변경하지 않았다. 최종 Git 해시·1428행 집계·고정200행 재채점·75개 수정·새 표의 합계/분모를 확인한다. 제품 앱·사진/DB·보호된 HTML/Gemini 변경은 보존했다.

## 29. 관심 영역·검출 해상도·공식 v6 tiny 검증 (2026-11-02)

사용자의 다음 검증 진행 요청으로 같은100장/357개를 사용한 PC 여섯 조건을 정답 없는 요청으로 미리 고정했다. v5/공식 v6 tiny 각각 전체960·전체1536·원본 중앙60%960이며 모두 같은 Korean v5 인식기다. 중앙 좌표는 사진 크기로만 정하고 추론 도구는 정답 corpus를 받지 않는다. 모델/입력 해시·문자 목록 차원·확률 맵 크기를 검사했다. 요청·원시600행·재채점/시점/글꼴·시간/회귀 집계와 귀속·공식 v6 YAML을 results/roi-07에 보관했다. 새 사진/독립 시험이 아니고 PC와 Android 보간/후처리/시간은 구분했다.

ROI 크기·원본 좌표 복원·경계/누락 분모4개 Python Red를 실제 확인해 구현했다. 전체357개는 화면 밖/경계 걸침/실패도 포함하고, 공통 중앙 내부203개/79장을 별도 집계한다. v5 전체960은위치166/완전일치89개, 전체1536은187/122개(새40/손실7), 중앙960은147/71개다. 같은 중앙203개만 보면전체960 40→전체1536 61→중앙960 62개다. 자동 중앙 crop은전체에서새24/손실42개라 채택하지 않는다. 옆시점131개는전체960 24→전체1536 44개지만 장식 글꼴47개는3→5개로 미해결이다. 전체1536도 정확성/안전 응답률 확보가 아니다.

공식 PP-OCRv6_tiny_det_onnx의 고정 HF revision2ba1506c0380b8f0b03dd142459aac66d4421f6c·모델1,780,590byte LFS SHA256·YAML Git blob을 확인했다. 모델 자체 BGR mean/std·DB .2/.4/max3000/unclip1.4를 읽고 명시적 resize_long960/1536·dilation끄기로 비교했다. 다른 변환본 설정을 혼합하지 않았다. 전체960 81/357·전체1536 97/357·중앙58/357개로 v5보다 덜 맞혔다. 공식 기본 pipeline 전체 실행이나 모든 v6 모델에 대한 판단은 아니다. 모델·사진·wheel은 ignored에만 두었다.

PC에서 나은 전체1536을 실기기에서 검증하기 위해 선택형 :ocr-lab만 수정했다. DetectorInput 크기960/1536 옵션·주입과 instrumentation 요청/결과 메타데이터를 추가하고 기본값960을 보존했다. 실제 expected1536x864/actual960x544 실패를 먼저 확인한 후 구현했고 미측정 크기2048 거절도 검사한다. 별도 ktlintFormat 후 전체 build51초 및 최종16초, Android/JVM780개 실패/오류/건너뜀0·Python26개 통과다. 로그는 android/ocr-roi-device-red.log·ocr-roi-build.log·ocr-roi-final-build.log다. 제품 모듈의 OCR/저장/UI/DB는 변경하지 않았다.

동일 APK에서 고정 순서 매5번째20장/정답86개 원본만960→1536 각1회 처리했다. 출력40+40행의 성공 표시/요청 SHA·실제옵션·실패0을 확인해 회수했다.960은위치40/완전일치17/공백무시21개,1536은38/22/25개다. 새 정답6/기존 손실1이며 위치 총수는2개 줄었다. 중앙값1.16→1.77초, 최대2.29→4.13초다. PSS 순간값은960에서244277~355631KiB,1536에서365602~618874KiB(최대약604MiB)이며 최고 메모리/제품 증가량이 아니다. UI/초기 모델은 시간 제외, 순서/발열 통제 벤치마크·배터리 검증은 아니다. 정확성 개선 대비 시간/자원 부담으로 기본 적용을 보류했다. 측정 APK SHA256 a7aca4d362a61030356be9b74a83eddd38cacd030c469c93697b29267bda9246을 보관했다.

첫 커밋 `aa692cb` 뒤 정답 비전달·고정 조건·crop 오프셋/치수·누락 분모·공통203개·같은 인식기·모델별 설정·새 정답/손실·PC/기기 구분·메모리/시간 범위·네이티브 기본값/자원 해제·제품 격리를 리뷰했다. 추가 명백한 버그는 발견하지 않았다. Git LF manifest의모든JSON/YAML·고정요청·PC600/기기80행·357/203/86분모·전체보고서 재채점(시점/회귀/시간 포함)·실제APK해시를 대조했다. 기기960 문자/좌표/상태가 과거 angles-05의같은사진과모두같음을 재확인했다. 회수 후 실험 패키지만 제거하고 제품 설치/개인 사진/DB·보호된 HTML/Gemini 변경을 보존했다.

상세는 docs/ocr-roi-resolution-validation.md·android/tools/ocr_lab/README.md·results/roi-07이다. 다음 후보는 저장 축소 전에 원본 URI에서 사용자가 지정한 영역에 처리를 집중하는 흐름이며 실제 영역 선택 UI/외국인 사용성·새 독립 장면/야간·전체 오독/거절·장식 글꼴 게이트는 남는다. 자동 의미/발음/업종 연결·출시 검증 완료로 표시하지 않는다.

## 30. 출시 후보 자동 점검·런타임 호환성 수정·에뮬레이터 E2E 검증 (2026-11-07)

개발 마무리 지침에 따라 새 기능 추가 및 OCR 연구를 중단하고, 기존 코드베이스의 출시 준비 점검, 런타임 호환성 결함 수정, 에뮬레이터 Baseline Profile 수집 및 한계 분석, 에뮬레이터 E2E 검증 및 소유자 요청서 정밀 수정을 완료했다. 보호 대상인 HTML 프로토타입 및 Gemini 음성 비교 작업물은 일체 변경·커밋하지 않고 온전히 보존했다.

1. **런타임 호환성 중대 결함 수정 및 회귀 검증 (API 26+ 호환성 보장)**:
   - Android 12(API 32) 가상 환경에서 학습 세션 시작 시 `java.lang.NoSuchMethodError: No static method ofInstant(Ljava/time/Instant;Ljava/time/ZoneId;)Ljava/time/LocalDate;` 크래시를 발견했다.
   - `LocalDate.ofInstant`는 Java 9 / Android API 34+에 추가된 API로, `minSdk = 26` 환경의 Android 8~13 기기에서 런타임 크래시를 유발한다.
   - `android/core/domain/src/main/kotlin/app/hannun/core/domain/CurrentTime.kt`의 `stamp()`를 `instant.atZone(clock.zone).toLocalDate()`로 수정하여 Java 8 / API 26+ 호환성을 확보했다.
   - 회귀 검증으로 Robolectric 다중 API 테스트(`CurrentTimeApiCompatibilityTest.kt`)를 추가하여 **API 26(Android 8.0 Oreo, minSdk), API 28(Android 9), API 32(Android 12L), API 35(Android 15)**에서 모두 크래시 없이 정상 동작함을 확인했다. (물리 API 26~31 및 33~35 기기는 미검증 상태로 명시).
2. **벤치마크 모듈 서명 누락 수정**:
   - `android/benchmark/build.gradle.kts`의 `benchmark` buildType에 `signingConfig = signingConfigs.getByName("debug")`를 추가하여 기기 설치 실패(`INSTALL_PARSE_FAILED_NO_CERTIFICATES`)를 해결했다.
3. **에뮬레이터 Baseline Profile 수집 및 한계 분석**:
   - MuMu 앱플레이어 에뮬레이터(`emulator-5554`, Android 12, adb root)에서 `:benchmark:connectedBenchmarkAndroidTest`의 `StartupProfile`을 실행하여 73.5초 만에 6,825줄의 시작 경로 규칙을 수집했다.
   - 수집된 프로파일을 `android/app/src/main/baseline-prof.txt`에 편입했으며, 릴리스 APK 빌드 시 R8 아트 프로파일 컴파일 및 최적화가 적용됨을 확인했다.
   - **한계 및 보류 사유**: 수집된 규칙이 난독화된 벤치마크 빌드에서 추출되어 `La0;` 등의 이름을 포함하고 있어 분리 빌드되는 릴리스 APK DEX 매핑과의 일치가 보증되지 않으며, 실제 기동 시간 단축(ms) 효과가 실측되지 않았으므로 '성능 개선 완료'로 판정하지 않고 `baseline_profile` 게이트를 보류 상태로 기록했다.
4. **에뮬레이터 E2E 및 로컬라이제이션 검증 (과거 물리 S20 검증과 분리)**:
   - **테스트 환경**: MuMu 앱플레이어 에뮬레이터 (`emulator-5554`, x86_64, Android 12, API 32, 가상 모델 SM-G9980). 과거 물리 Galaxy S20 Ultra(Android 13)에서 수행된 OCR/갤러리 검증과 명확히 분리했다.
   - 온보딩 1~3단계 진행 및 상태 영구 저장(재진입 시 온보딩 생략), 홈 화면 렌더링, 학습 세션 진입, "편의점" 간판 및 한국어 텍스트 표시, Typecast Vorbis OGG 음성 디코딩 파이프라인 확인(logcat `c2.android.vorbis.decoder`; 단, 실제 물리 스피커를 통한 인간 귀 청취는 미검수), Got it 평가 저장 및 다음 카드("약국") 전환, Undo 취소 및 이전 카드 복귀, Save & leave 세션 저장 후 홈 복귀 및 "이어하기(Pick up where you left off)" 카드 노출, 설정 화면 진입 및 언어 전환(영어 -> 일본어, 가타카나 읽기 스위치 활성화), 홈 화면 일본어 복귀를 실측 검증하고 증거 스크린샷(`release/closeout/screen*.png`)을 확보했다.
5. **전체 빌드 및 테스트 집계**:
   - 별도 `ktlintFormat` 후 전체 `build --max-workers=2`를 통과했다.
   - Android/JVM: 133개 스위트, 785개 테스트 통과 (실패 0, 오류 0, 건너뜀 0).
   - Python 테스트: 총 50개 통과 (`tools/content` 14개, `tools/release` 8개, `android/tools` 2개, `android/tools/ocr_lab` 26개).
   - 생성된 unsigned 릴리스 APK: `android/app/build/outputs/apk/release/app-release-unsigned.apk` (SHA-256: `0dffd8ddcca8e98a8df971a54ec072e4c53a8e267c66da6d951d2209764569de`).
6. **출시 게이트 점검 및 소유자 요청서 정밀 수정**:
   - `tools/release/compare_visuals.py` 도구 실행은 비교 이미지 생성일 뿐이므로 `html_parity` 승인으로 간주하지 않고 사람 검수 대기로 유지했다.
   - `tools/release/check_release.py` 및 현황 점검 결과: 14개 게이트 중 3개 통과(`unit_tests`, `runtime_content`, `release_apk`), 11개 보류/미충족(`published_content`, `baseline_profile`, `device_e2e`, `talkback`, `performance_audio_monkey`, `human_language_rights_audio`, `usability`, `learning_pilot`, `html_parity`, `signing_and_play`, `owner_contact`).
   - `release/closeout/`에 STATUS.md, CONTENT-REVIEW.md, DEVICE-CHECKLIST.md, OWNER-ACTIONS.md, report.json을 정정 보관했다.
   - OWNER-ACTIONS.md에서 "데이터 수집/공유 없음" 및 "앱 암호화" 초안을 철회하고, Linux UID OS 샌드박스 평문 격리(앱 레벨 암호화 아님), DB/DataStore 백업 포함 vs 사진 파일 백업 제외, Google ML Kit SDK의 공식 텔레메트리/진단 데이터 전송 가능성 고지를 정확히 반영했으며, Gradle에 존재하지 않는 `hannun.signing.*` 프로퍼티 안내를 실제 빌드 상태(미서명 APK 출력 및 `apksigner` 서명 권장)로 수정했다.
   - 현재 가능한 배포 수준은 비공개 내부 테스트(Internal Alpha / Dogfooding)이며, 정식 출시 승인은 보류 상태다.

## 31. 물리 S20 전체 기능·회귀 점검 (2026-11-08)

사용자의 전체 테스트 요청으로 실제 S20 Ultra SM-G988N/API 33에서 기존 앱과 별도 QA 앱을 구분해 점검했다. 제품 코드는 변경하지 않았다. 기존 HTML/Gemini 변경은 수정·스테이징하지 않았다.

- 전체 `build --rerun-tasks --max-workers=2`는 11분 21초, 1,383 tasks 모두 executed로 성공했다. 기본 JUnit 766개와 별도 `:ocr-lab:testDebugUnitTest -Phannun.ocrLab=true --rerun-tasks` 18개를 합해 **784개/133 suites, 실패·오류·건너뜀 0**이다. 과거 외부 팩 결과 1개는 제외했다. Python도 14+8+2+26=50개 통과했다.
- 원래 `app.hannun`의 5/10 진도를 보존하며 사전 검색·상세, 설정·언어, 음성 시작, 오프라인, 큰 글꼴, 복원을 확인했다. 데이터 변경 검사는 applicationId만 바꾼 `app.hannun.qa`에서 실행했다.
- QA에서 온보딩 단계 복원, 10장 학습·좌우 스와이프·Undo·결과·놓친 카드 재학습, 범주 교체의 Resume previous/Start new, Practice again, Again 카드 +1일 복습, 일본어 원문 보존, 사진 선택·첫 OCR·확대·독립 삭제, 여권·도전·속도 훈련·진도 초기화를 확인했다. 초기화 후 여권 2건/사진 2건 유지, 갤러리 1건 삭제 후 여권 사진 파일 존재도 QA DB/파일로 확인했다.
- 물리 QA 10k 몽키의 최종 실행은 seed 20261108/throttle 25ms, 종료 코드 0·dropped/injection failure/crash/ANR 0이다. 첫 시도의 지원하지 않는 flip 이벤트 오류는 별도 보관하고 제외 재실행했다. debug·제한 이벤트 결과를 release 성능 게이트 완료로 쓰지 않는다.
- 백업 안내와 실제 DB 백업 규칙 불일치, 한국어 시스템의 영어 폴백 단수 문구(`1 signs`), 단어 선택 전 여권 사진 alt의 `Your photo of `를 재현했다. 이번 작업은 테스트이므로 수정 완료로 표시하지 않는다. 기존 프로파일/자동 보고서 판정 한계도 남아 있다.
- 사용자가 촬영을 나중에 하겠다고 했고 실제 청취를 확인하지 못했으므로 실촬영·청취는 미검수다. TalkBack 전 과정·통화·정식 PERF·원어민/권리/사용자 조사/Play 게이트도 미완료다.
- 테스트 앱과 지정 임시 이미지를 제거하고 일반 debug 산출물을 복구해 원래 앱에 데이터 보존 업데이트했다. 원래 앱의 5/10 상태와 시스템 글꼴/접근성 설정 복구를 확인했다. 상세 결과와 증거 해시는 `release/closeout/S20-VALIDATION-2026-11-08.md` 및 같은 이름 JSON을 따른다.


## 32. S20 표시 문제 수정 및 6분 발표 자료 (2026-11-08)

사용자 요청으로 백업 안내·영어 폴백 단수·여권 사진 설명을 수정했다. 최초 대상 22개 검사 중 6개 Red를 실제 확인하고 최소 수정 후 통과했다. 전체 build 후 `189c2a8`로 커밋했으며 리뷰에서 철회 카드 사진 설명에 내부 파일명을 넣는 추가 문제를 찾아 Red 1개 후 수정했다. 최종 build는 9분 40초, Android/JVM 797개·실패/오류/건너뜀 0이며 `5e6d3ae`로 후속 커밋했다. 변경 없는 별도 OCR 18개를 포함하며 과거 외부 팩 결과 1개는 제외한다. 상세 집계 범위와 로그는 docs/closeout-fixes-2026-11-08.md를 따른다.

실제 S20 SM-G988N/API 33의 QA 앱에서 앱 언어 별도 선택 없이 영어 단수 `1 sign`, en/ja 백업 안내, 미선택 사진의 중립 설명을 확인했다. 일반 앱을 동일 서명으로 업데이트하고 기존 5/10 및 여섯 번째 화장실을 보존했다. QA 앱과 지정 테스트 이미지 제거·화면 유지 설정 복구를 완료했다. 실촬영·실제 청취·TalkBack 전 과정·출시 게이트를 새로 완료 처리하지 않았다.

발표는 실제 화면을 사용한 본문 10장(영상 약 70초 포함 총 360초)과 숨김 부록 3장이다. 실제 S20 무음 녹화를 PPTX에 내장하고 별도 MP4와 대본도 제공한다. 신규 기능은 속도 훈련·실전 도전·갤러리/여권을 중심으로 설명하며 세계 최초·학습 효과 검증·정식 출시 완료를 주장하지 않는다. 산출물은 presentation/hannun/output에 있다. PPTX 패키지·레이아웃·글꼴 정책·1차 도구 재임포트 검증을 통과했으며 데스크톱 PowerPoint의 실제 영상 재생은 발표 전 사용자 확인 항목이다.


## 33. 갤러리 OCR 원문의 기기 내 번역 (2026-11-10)

사용자 요청으로 OCR로 읽은 글자 중 앱 카탈로그에 없는 단어도 뜻을 확인하도록 Google ML Kit on-device translation 17.0.3을 연결했다(ADR-39, docs/sign-translation.md). Codex 세션이 사용 한도로 중단된 작업을 이어받아, 컴파일되지 않던 화면 테스트의 잘못된 import 한 줄을 고치고 마무리했다.

- 도메인 `SignTranslator` 포트·`TranslateSignText`(공백·2,000자 제한·빈 결과·모델 필요·취소 전파), 갤러리 ViewModel의 시도 번호 기반 늦은 결과 차단, 수정 가능한 입력·다운로드 확인 대화상자·Google 출처 배지·안내 대화상자를 추가했다. 번역 결과는 화면 상태에만 두며 OCR 원문·Room·카드·진도를 변경하지 않는다.
- 번역 테스트 16개(도메인 5·ViewModel 4·어댑터 4·화면 3) 통과. 전체 `build --max-workers=2`는 25분 18초, JUnit 결과 814개 실패/오류/건너뜀 0이다. `ab42bfc`로 커밋했다.
- 실제 S20 SM-G988N/API 33 일반 앱에 데이터 보존 업데이트 후 확인: 모델이 없으면 다운로드 없이 "Download and translate"로 바뀌고, 확인 대화상자 승인 후 Wi-Fi로 받은 뒤 번역했다(영어 첫 실행 약 80초, 일본어 모델 추가 약 93초). 다시 요청하면 3초 이내에 재다운로드 없이 번역했다. 앱 언어 전환 시 이전 언어 결과는 숨겨졌다.
- 기본 팩의 버스정류장 사진(시연용으로 잠시 넣었다가 갤러리·기기에서 삭제)은 OCR `버스정류장` → en `Bus stop`, ja `バス停`로 번역됐다. 실제 케이크 매장 사진처럼 OCR 오독이 섞이면 번역도 엉망이며, 일본어는 영어를 경유해 일부가 영어로 남았다. 이 한계는 화면 경고와 문서에 안내되어 있다.
- 한국어 입력 수정 후 번역은 adb로 한글을 입력할 수 없어 기기에서는 확인하지 않았고 화면 테스트로만 검증했다. TalkBack·모바일 데이터 환경·번역 품질의 대상 사용자 검수는 미완료다.


## 34. 도전·여권 숨김과 간판 글자만 골라내기 (2026-11-10)

사용자 요청으로 콘텐츠가 부족하고 갤러리와 겹치는 실전 도전·간판 여권의 홈 진입점을 숨겼다(`8f998e5`). 코드와 저장 기록은 유지하고 테스트만 `showPausedFeatures`로 연다. 갤러리·개인정보 문구의 여권 언급을 en/ja에서 지웠고 개인정보 화면 스냅샷 4장을 비교 후 갱신했다. S20 홈에서 두 버튼이 없는 것을 확인했다.

이어서 OCR이 작은 영어·전화번호까지 결과로 내는 문제를 개선했다(ADR-40, docs/sign-text-focus.md, `afa3115`). ML Kit 줄 박스를 Room v8 `gallery_photo.text_lines`로 보존하고, 공개 간판 100장 측정으로 고른 규칙(한글 + 글자 크기 ≥ 사진 짧은 변 2%)으로 간판 글자를 미리 선택한다. 측정에서 간판 글씨 90.8%를 남기고 그 외 줄 64.9%를 뺐다. 사진 위 박스와 줄 목록으로 선택을 바꾸고 번역은 선택한 글자를 쓴다. 규칙·저장 계약·손상 JSON·MIG-10·어댑터·ViewModel·화면 테스트를 먼저 작성해 실패를 확인했다. 전체 build 13분 4초, JUnit 836개 실패/오류/건너뜀 0.

S20 SM-G988N/API 33 일반 앱(데이터 보존 업데이트) 확인:
- 실제 간판 사진("The 철판 RESTAURANT"): "The"·"RESTAURANT"는 제외, "철판"과 아래 작은 오독 줄은 선택. 박스가 사진 글자 위에 정확히 겹쳤다. 작은 줄 박스를 눌러 빼자 결과와 번역 입력이 "철판"만 남았고 번역은 "Iron plate". 앱 강제 종료 후 다시 열어도 선택이 유지됐다.
- 다른 앱 화면을 캡처한 이미지(케이크 매장)는 앱 버튼 글자(공유·저장·방문)도 크게 찍혀 함께 선택됐다. 캡처 이미지에서는 규칙의 전제가 맞지 않는다.
- 장식 글꼴 간판("마녀네일")은 ML Kit이 글자를 찾지 못했다. 이번 변경과 무관한 인식 한계다.
- v8 이전에 읽은 사진은 박스 없이 기존 글자를 보여주고, 다시 읽으면 박스가 생긴다. 다시 읽으면 사용자가 바꾼 선택은 자동 선택으로 돌아간다.
- TalkBack 전 과정, 다양한 실제 간판 표본, 사용성 검증은 미완료다.

후속(같은 날): 외국인은 한국어를 고칠 수 없으므로 확신 점수 0.3 미만 줄은 점선 표시·자동 선택 제외, 간판 크기 한글이 불확실하면 다시 찍기 안내, 번역 경고를 추가했다(`db854f0`, 전체 build 11분 46초 통과). 인식용 사진 크기를 S20에서 100장으로 측정했다(정답 정확 판독: 원본 54·3200px 54·2400px 52·1600px 47, 엉터리 선택 줄은 크기와 무관). 용량 대비 효과가 작아 사용자 결정으로 1600px를 유지했다. 실험 앱은 측정 후 기기에서 제거했다. docs/sign-text-focus.md 참조.

S20 확인(같은 날, `db854f0` 설치): "철판" 사진을 다시 읽자 잘못 읽힌 작은 줄("4골정 &그기")이 점선 박스로 표시되고 자동 선택되지 않았다. 결과는 "철판"만 남았고 "점선 박스는 잘못 읽었을 수 있음" 안내와 "Take a closer photo" 버튼이 나왔다. 버튼은 삼성 카메라를 열고, 취소하면 같은 사진 화면으로 돌아오며 사진은 늘지 않았다. 점선 줄을 직접 고르면 번역 입력 아래에 오독 경고가 나왔고, 실제 번역은 "Iron 4 Tokyo & Jing"이었다. 줄 목록에는 "May be misread"가 표시됐다. 확인 후 선택을 자동 상태로 되돌렸다. TalkBack 전 과정은 미검증이다.
