# AGENTS.md — 한눈 HANNUN (Codex 등 코딩 에이전트용 인수인계)

외국인(영어·일본어 사용자)이 한국 간판 사진을 보고 뜻을 익히는 **Android 학습 앱**. 현재는 HTML 프로토타입(완성)을 기준으로 Android(Kotlin) 구현을 Phase 단위로 진행 중이다.
사용자와의 대화·문서는 **한국어**, 코드·커밋 메시지·식별자는 영어.

## 1. 지금 어디까지 왔나

| Phase | 내용 | 상태 |
|---|---|---|
| 1, 1b | 멀티모듈 골격, 포트·가짜 어댑터, 구조 규칙(Konsist), Android 셸(`:app`), 수동 조립 루트 | ✅ |
| 2 | 복습 규칙 `ReviewScheduler`, 세션 계획 `SessionPlanner` | ✅ |
| 3 | 세션 유스케이스(시작·평가·취소·스킵·종료·복구), `LearningStore` 포트, `InMemoryLearningStore`, `LearningStoreContract` | ✅ |
| 4 | Room·DataStore·진도 초기화 (`:core:data`) | ✅ |
| 5 | 콘텐츠 팩·로케일 해석 | ✅ 구현 완료(영·일 사람 검수·발행 대기) |
| 6 | 디자인 시스템·내비게이션·시작·온보딩 | ✅ |
| 7 | 홈 | ✅ |
| 8 | 학습 상태·제스처 상태 기계 | ✅ |
| 9 | 카드 더미·애니메이션·학습 화면 | ✅ 구현·자동 검증(실기기 프레임 측정 대기) |
| 10 | 답 띠·음성 | ✅ 구현·자동 검증(실기기 지연·통화 검증 대기) |
| 11 | 학습 화면 완성 | ✅ |
| 12 | 결과·세션 수명 | ✅ 구현·자동 검증(실기기 계측 대기) |
| 13 | 설정·개인정보·디버그 도구 | ✅ |
| 14 | 문자열 검증·영어 확정 | ✅ |
| 15 | 일본어·글꼴·언어 전환 | ✅ 구현·자동 검증(원어민·콘텐츠 서명·기기 게이트 대기) |
| 16 | 콘텐츠 갱신 | ✅ 구현·자동 검증(실제 배포 주소·기기 게이트 대기) |
| 17 | 접근성·복원력 | ✅ 구현·자동 검증(TalkBack·실기기 게이트 대기) |
| 18 | 성능·보안·분석 이벤트 | ✅ 보안·분석·측정 도구 구현(성능 수치·프로파일·몽키 기기 게이트 대기) |
| 19 | 콘텐츠 파이프라인·20장 초안 | ✅ 도구·범주·초안 검증(실제 20장 자산·발행/검수 게이트 대기) |
| 20 | 출시 준비·회귀 | 준비 자동화·회귀·리뷰 완료, 실제 출시 보류(게이트 3/14) |

- 최근 구현: 전체 네이티브 디자인 개편(첫 커밋 `14b5859`, 브랜치 `design/fullscreen-immersive-ui`). 2026-10-21 전체 build에서 **Android/JVM 566개 + 외부 팩 검증 1개 실패·건너뜀 0**. 변경 없는 기존 Python 19개는 별도다. LearnReducer 실제 분기 184/184(전체 build에서 100% 강제). 현재 디자인은 design-system/android-field-guide.md·ADR-34, 오픈소스 출처는 docs/open-source-ui.md, 커밋 후 리뷰/수정 결과는 IMPLEMENTATION-PLAN.md 13장 참조. release/report.json·build-info.json은 Phase 20 당시의 기록이며 최신 APK의 해시가 아니다. 실제 검수·성능·서명/Play 게이트와 PRD의 검수 100장·범주별 15장 기준은 남아 있다.
- 세부 계획: [IMPLEMENTATION-PLAN.md](IMPLEMENTATION-PLAN.md) (Phase별 Red 테스트·작업·완료 조건, Phase 1~3 실행 결과 포함).

## 2. 기준 문서와 우선순위

2026-10-21 후속: S26 상태바·제목 겹침은 본창/모달의 전체 화면 정책과 시스템 바·컷아웃 안전 영역으로 수정했다. docs/immersive-window-fix.md와 IMPLEMENTATION-PLAN.md 15장에 TDD·첫 커밋 `6d8cec3` 뒤 리뷰·후속 수정·실기기 200% 검증을 기록했다. 최종 전체 build는 캐시/홈 Lint 생성물 복구 후 `--max-workers=1 --no-build-cache`로 통과했으며 Android/JVM 571개 실패/건너뜀 0이다. 별도 현지화 작업의 문구와 콘텐츠는 유지했다.

충돌하면 위가 이긴다.
1. **HTML 프로토타입의 동작** — `design/index.html`(단독본 `HANNUN.html`). 사용자가 "CP-002 HTML"이라 부르는 것이 이것.
2. [PRD-SRS.md](PRD-SRS.md) (v1.0, Android 기준)
3. [IMPLEMENTATION-DESIGN.md](IMPLEMENTATION-DESIGN.md) — **구현 시 준수해야 하는 규범 문서**(아키텍처·인터랙션·TDD·다국어·테스트 케이스 ID). 설계를 바꾸면 ADR을 추가한다(현재 ADR-01~38). 사용자 요청 홈 개편·사전·전체 디자인은 ADR-33~34와 PRD 18장/F-45~46이 이전 HTML 외형 기준보다 우선한다. 실전 도전 기반은 ADR-35·F-47, 여권은 ADR-36, 한눈 속도 훈련은 ADR-37, 개인 사진 갤러리는 ADR-38을 따른다.
4. [SCREEN-SPEC.md](SCREEN-SPEC.md), [IMPLEMENTATION-PLAN.md](IMPLEMENTATION-PLAN.md)

전체 디자인 개선 요청(2026-10-21)은 ADR-34와 [Android 디자인 기준](design-system/android-field-guide.md)을 따른다. 이전 HTML의 외형 좌표/픽셀 기준을 새 네이티브 회귀로 대체하며 학습 동작·세션 규칙은 유지한다. 현재 ADR은 01~38이다.

## 3. 저장소 구조

```text
android/                     ← 모든 Android 작업은 여기서 (Gradle 루트)
  core/domain/               순수 Kotlin(안쪽 헥사곤): model, rules, usecase, port(인터페이스만), result
  core/testing/              포트의 테스트용 어댑터·빌더·LearningStoreContract (다른 모듈이 재사용)
  core/data/                 Room·DataStore·매퍼·스키마 v1~7·실제 저장소 계약 테스트
  core/designsystem/         Compose 토큰·공통 컴포넌트·검증한 번들 폰트·라이선스
  feature/onboarding/        저장 가능한 3단계 온보딩·재소개
  feature/home/              홈 MVI·범주 저장·세션 확인·이어하기
  feature/learn/             순수 제스처·Reducer·학습 ViewModel·가상 시간 테스트·분기 100% 게이트
  feature/glance/            사진 노출·차폐·4지선다·카드별 적응 시간·별도 응답 기록
  feature/gallery/           촬영·OCR 사진 보관·상세·확대·인식 원문·독립 삭제
  design-reference/          HTML 기준 캡처·위치 지표(네이티브 스냅샷은 app/src/test/snapshots)
  content/                   카드 스키마·편집 원본·검수 대기 문구·자산 출처
  app/src/main/assets/content/base/  WebP/Ogg 기본 10장 팩(초안은 학습 목록에서 제외)
  architecture-tests/        Konsist 구조 규칙 + 위반 픽스처(src/test/fixtures)
  app/                       Android 셸 + AppContainer(수동 DI 조립 루트) + 어댑터(UuidIdGenerator, DeviceClock, …)
  buildSrc/                  컨벤션 플러그인 hannun.kotlin-jvm (+ AGP/KGP를 같은 클래스패스에 둠)
design/, HANNUN.html         HTML 프로토타입 (동작 기준)
design-system/, tools/       디자인 시스템 문서, Typecast 음성 생성 도구
```

## 4. 빌드·테스트 (Windows)

```bash
cd android
./gradlew ktlintFormat --max-workers=2 # 스타일 정리 (build 전에 따로 실행)
./gradlew build --max-workers=2        # 전체 검사 + debug/release APK
./gradlew :core:domain:test # 특정 모듈만
```

- 환경(이 PC 기준): JDK 25, **Gradle 9.8.1 wrapper**(JDK 25는 Gradle 8.x 불가), 실제 Android SDK `[redacted]`(platform 36·37.0, build-tools 36.0.0, **라이선스 수락 완료**). `ANDROID_HOME`은 이전 경로이므로 로컬 `local.properties`의 `sdk.dir`을 사용한다.
- 경로에 한글이 있어 `android/gradle.properties`에 `android.overridePathCheck=true`가 있다(지우지 말 것).
- Kotlin 2.4.21, AGP 9.4.1, `compileSdk=37`, `minSdk=26`, `-Werror`(경고도 빌드 실패).
- 이 PC에서는 동시 작업 수를 제한한다. 의존성이 크게 바뀐 뒤 무제한 병렬 R8·Robolectric·lint가 Windows 프로세스 초기화 실패(0xc0000142)를 유발했다. `--max-workers=2`로 전체 검사가 통과하며 검사 범위는 동일하다(1도 가능하나 느림).
- Git Bash에서 **큰 heredoc에 한글·백틱·따옴표가 섞이면 셸 파싱이 깨진다**. 파일은 편집기/Write 도구로 쓰고, 셸은 짧은 명령에만 쓴다.

## 5. 반드시 지킬 개발 원칙

**TDD**: 실패하는 테스트를 먼저 쓰고(Red → 실제로 실패하는지 확인), 최소 구현(Green), 정리(Refactor). 버그는 재현 테스트 먼저.
**Phase 종료 의식**: ① 구현·테스트 → ② `./gradlew build` 통과 → ③ **커밋** → ④ **코드 리뷰**(명백한 버그/버그 유발 가능성 탐색) → ⑤ 수정(재현 테스트 먼저) → ⑥ **커밋** → ⑦ IMPLEMENTATION-PLAN.md에 Phase 실행 결과 기록.

**경량 헥사고날 + 의존성 주입** (구조 테스트가 강제):
- `:core:domain`은 `android.*`, DI·네트워크 라이브러리, `kotlinx.serialization`을 import하지 못한다. 어댑터가 포트를 **구현**하고 도메인은 어댑터를 모른다.
- 시간·ID·스레드·로케일은 주입: `LocalDate.now()`, `Instant.now()`, `Clock.system*()`, `UUID.randomUUID()`, `Dispatchers.*`, `Locale.getDefault()`, `Thread.sleep`, `GlobalScope`, 시드 없는 `shuffled()`/`Random` 금지(도메인).
- DI 프레임워크(Hilt) 미사용(ADR-17). 조립은 `:app`의 `AppContainer`에서 생성자 주입.
- 비즈니스 규칙은 **도메인 유스케이스 한 곳**에만(ADR-19). 저장소 어댑터는 원자적 저장만 구현하고 `LearningStoreContract`를 통과해야 한다.
- UI 문자열 하드코딩 금지(`Text("…")`, `contentDescription = "…"`): 구조 테스트가 잡는다. 모든 문구는 `strings.xml`(en/ja).
- 사용자 표시 텍스트는 직역 금지·현지화(설계서 5장).

## 6. 이미 겪은 함정 (다시 밟지 말 것)

1. **JUnit 5는 값을 반환하는 `@Test`를 조용히 건너뛴다.** `fun x() = runBlocking { … }`는 반드시 `fun x(): Unit = runBlocking { … }` 또는 블록 본문으로. 구조 규칙이 저장소 전체를 검사한다(Phase 2 property 테스트가 한동안 실행되지 않았던 원인).
2. 테스트 수 확인은 `**/build/test-results/**/*.xml`로 클래스별로 본다(`UP-TO-DATE`는 이전 결과).
3. AGP와 KGP는 **같은 클래스로더**에 있어야 한다 → 둘 다 `buildSrc` 의존성. 앱 모듈은 버전 없이 `id("com.android.application")`.
4. 최신 Compose BOM이 `compileSdk 37`을 요구한다.
5. `Clock.systemDefaultZone()`은 생성 시점 시간대를 고정한다 → `DeviceClock`(호출마다 조회)을 쓴다.
6. Konsist `scopeFromDirectory(path)`는 **Gradle 프로젝트 루트(`android/`) 기준 상대경로**.
7. `ktlint`는 엄격하고 `ktlintFormat`을 `build`와 같은 호출에 섞으면 순서가 보장되지 않는다 → 따로 실행.
8. 도메인 모델 생성자가 잘못된 값을 거부한다(`Progress`의 음수, 빈 `CardId`, 빈 카드 목록의 `Session` 등). **DB 매퍼는 예외로 앱이 죽지 않게 해당 행을 건너뛰고 로그만 남겨야 한다.**
9. Compose/Robolectric에서 화면 제목만 보고 즉시 `runBlocking`으로 DB를 읽으면 진행 중인 메인 코루틴이 저장소 잠금을 놓지 못해 교착될 수 있다. 데이터 로딩이 끝난 행동·상태를 기다리거나 비동기 결과의 완료 플래그를 `waitUntil`로 확인한다. 전환 중에는 이전 화면도 남으므로 행동 레이블뿐 아니라 클릭 가능·활성 상태까지 선택한다.

## 7. 현재 인수인계: Phase 20 준비까지 진행, 실제 출시 게이트 대기

2026-11-07 후속 6: 출시 후보 마무리·호환성 결함 수정·Baseline Profile 수집·에뮬레이터 E2E 검증·출시 문서 정밀 수정을 완료했다. Android 12 환경에서 `LocalDate.ofInstant` 부재로 인한 런타임 크래시를 발견하고 `instant.atZone(clock.zone).toLocalDate()`로 수정했으며, Robolectric API 26(minSdk)·28·32·35 호환성 테스트(`CurrentTimeApiCompatibilityTest`)를 통과했다(물리 API 26~31/33~35 기기는 미검증). `:benchmark` 모듈 서명 누락을 수정하고 MuMu 에뮬레이터(`emulator-5554`, Android 12, 가상 SM-G9980)에서 `StartupProfile`을 실행하여 6,825줄 규칙 수집 후 `app/src/main/baseline-prof.txt` 편입 및 R8 릴리스 컴파일을 통과했다(단, 난독화 식별자 포함 및 기동 지연시간 개선 미측정으로 프로파일 게이트는 보류). 에뮬레이터에서 온보딩 1~3단계, 홈 화면, 학습 세션 진입, Vorbis OGG 디코더 로그(물리 스피커 청취 미검수), Got it 평가, Undo 취소, Save & leave 세션 보존 후 홈 복귀, 설정 언어 전환(en->ja), 일본어 홈 복귀를 실측 검증했다(과거 물리 S20 Ultra의 OCR/갤러리 검증과 분리). `compare_visuals.py` 도구 실행은 이미지 생성일 뿐이므로 `html_parity`는 사람 검수 대기로 유지했다. 소유자 요청서에서 "수집/공유 없음" 및 "앱 암호화" 표현을 철회하고 평문 OS 샌드박스 격리·DB 백업 vs 사진 제외·ML Kit SDK 공식 텔레메트리 고지를 명시했으며 동작하지 않는 `hannun.signing.*` 프로퍼티 안내를 수정했다. 전체 build Android/JVM 785개 테스트(실패/오류/건너뜀 0), Python 50개 테스트 통과. unsigned 릴리스 APK SHA-256 `0dffd8ddcca8e98a8df971a54ec072e4c53a8e267c66da6d951d2209764569de`. 게이트 14개 중 3개 통과(`unit_tests`, `runtime_content`, `release_apk`), 11개 보류/대기. `release/closeout/`에 STATUS.md, CONTENT-REVIEW.md, DEVICE-CHECKLIST.md, OWNER-ACTIONS.md, report.json을 정정 보관했다. 현재 가능한 배포 수준은 비공개 내부 테스트(Internal Alpha / Dogfooding)이며, 정식 출시 승인은 보류다. IMPLEMENTATION-PLAN.md 30장 참조.

2026-11-02 후속 5: 관심 영역/입력 해상도/공식 v6 tiny를 검증했다(`aa692cb`). 같은100장·Korean v5 고정 PC 여섯 조건에서 기존 전체960 완전일치89/357→전체1536은122/357(새40/손실7)이다. 중앙60%는 같은 내부203개에서40→62개지만 전체는89→71개라 자동 crop을 채택하지 않는다. 공식 v6 tiny는전체960 81개/1536 97개로 이번에는 덜 맞혔고 다른 v6 모델까지 일반화하지 않는다. 별도 실험 모듈의1536 옵션을 Red→Green으로 추가하되 기본960/제품 경로는 보존했다. S20 같은20장/86개에서960→1536 완전일치17→22(새6/손실1), 중앙값1.16→1.77초·PSS 순간 최대약604MiB여서 기본 적용을 보류한다. PC600/기기80행 실행 오류0, Python26개·전체 build780개 통과. 기기960 출력은 과거 같은 사진과 문자/좌표/상태가 같았다. 실험 앱만 제거했고 제품 사진/DB는 보존했다. docs/ocr-roi-resolution-validation.md·results/roi-07·IMPLEMENTATION-PLAN.md 29장을 따른다. 다음 후보는 원본 저장 축소 전에 사용자가 지정한 영역에 처리를 집중하는 흐름이며 UI/사용성·전체 오독 거절/독립 장면 검증은 남았다. 자동 발음/뜻/업종 확정은 계속 보류한다.

2026-11-02 후속 4: 무료 한국어 간판 OCR 심층 조사·PC 원인 분리를 추가했다(`724abac`). 현재 v5 문자 목록에 없는 이번 정답 문자는0개다. 정답 영역을 준 진단에서 현재238/357→Qota259/357이지만 장식 글꼴은21/47→20/47이며 앱 성적이 아니다. 실제 기기 검출 원본 AABB를 고정한 동일 PC 비교는85→101/357, 위치167개 그대로다. Qota26.7MB FP32·고정 HF revision/LFS 해시를 확인했으며 Android 미검증/제품 미연결이다. 공식 v6 인식기는 한국어 미지원이므로 v6 검출기와 구분한다. confidence0.99 이상 오독 및 두 엔진이 합의한 철자 오독도 확인해 임계값/합의만으로 확정하지 않는다. 이전 보조 도형 분류가 주석 점 순서를 가정해75개 잘못 분류한 것을 Red→Green으로 수정했다(v2 수평209/기울기·비율20/세로로 긴23/비사각형105). 전체/육안 시점/글꼴 성적은 불변이며 역사 JSON은 보존했다. 후보·원근/minAreaRect 한계·다음 ROI/검출 우선 순서는 docs/ocr-deep-investigation.md·results/research-06·IMPLEMENTATION-PLAN.md 28장을 따른다. Python22개·전체 build778개 통과. 다음은 ROI/검출 조건 비교이며 자동 발음/뜻/업종 확정과 출시 게이트는 보류한다.

2026-11-02 후속 3: 사용자 요청으로 검색한 공개 GIST 간판 사진100장(이전24개 장면 ID 제외, 정답357개)을 S20에서 추가 검증했다(`3496f6b`). 실제 사진의 대표 시점은 contact sheet를 OCR 결과 열람 전 Codex가 대략 분류한 정면30/올려다봄34/옆시점36장이며 촬영 각도 계측/사람 검수가 아니다. 전용 검출+한국어 저장본의 위치 대응174·완전일치95/357(26.6%), 공백 무시107/357(30.0%)다. 시점별 엄격 완전일치는35/85·34/141·26/131, 장식 글꼴은5/47이다. 같은100장 저장본 ML Kit37개/한국어 재인식57개보다 낫지만 자동 설명은 보류한다. 새 경로 중앙값 약1초, 원시600행 실행 오류0이다. 같은 가게/지역 반복·낮/해질 무렵 중심·학습 중복/전체 출력 precision 미확인 한계가 있으며 새 가게100곳/일반 앱 정확도로 부르지 않는다. 사진별 독립 range 반복 해시·메타데이터 Git blob을 확인했으나 전체 아카이브 LFS 해시 검증은 아니다. 전체 build778개·Python19개 통과. 제품은 변경하지 않았고 실험 앱만 제거했다. docs/ocr-public-angle-validation.md·results/angles-05·IMPLEMENTATION-PLAN.md 27장 참조.

2026-11-02 후속 2: 독립 PP-OCRv5_mobile_det+한국어 인식을 S20에서 검증했다(`1d93fc5`). ML Kit 제안에 의존하지 않는 경로이며 기존 같은8장/정답23개에서 원본 위치8→13·완전일치6→10개, 저장본 위치7→12·완전일치3→7개다. 중앙값은 둘 다 약1.23초다. 원본 새 정답6개/기존 손실2개가 있고 여전히 절반 이상 틀려 제품 교체/확정 발음·뜻·업종 연결은 보류한다. OpenCV Android 로더 불일치와 정수 offset을 실제 Red→Green으로 수정했고 동일 맵16개의 PC 참조와 영역130개 중129개가 IoU0.95 이상 일치했다(PC는131개; 완전 수치 동등성 아님). 대상별 위치 매칭은 같았다. 전체 build778개 실패/오류/건너뜀0·Python16개 통과. debug 범용 실험 APK331MB/모델 별도·PSS 순간값300MB대이며 최종 제품 크기/최고 메모리가 아니다. 실험 패키지·공개 사진/모델/맵은 기기에서 정리했고 제품 자료는 보존했다. 다음은 별도 장면 평가와 거절 기준/자원 검증이다. docs/ocr-s20-detector-validation.md·results/detector-04·IMPLEMENTATION-PLAN.md 26장 참조.

2026-11-02 후속: 분할·확대 OCR을 별도 실험 모듈에서 S20 비교했다(`39ea053`). 전체1회+겹치는60% 구역4회, 최대1.5배/긴 변3072px, 고정 IoU0.5 NMS다. 같은 공개 사진8장/한국어 정답23개에서 한국어 모델 원본은 전체6개→분할6개(새 정답1·손실1), 저장본은3개→5개이나 상충 출력1개를 빼면4개다. 중앙값은 원본1.20→2.90초·저장0.83→2.18초다. 기존 장면 반복의 진단 실험이며 일반 정확도/안전한 응답률로 표시하지 않는다. 분할 기본 적용과 자동 발음/뜻/업종 확정은 보류하고 독립 문자 검출기가 다음 비교다. 전체 build Android/JVM772개 실패/오류/건너뜀0, Python16개 통과. 실험 앱/공개 사진/모델은 기기에서 제거했고 제품 앱·개인 자료는 보존했다. docs/ocr-s20-tile-validation.md·tools 결과 tiles-03·IMPLEMENTATION-PLAN.md 25장 참조.

2026-11-01 후속 4: 별도 `:ocr-lab`(`-Phannun.ocrLab=true`일 때만 포함)에서 공개 간판 OCR을 측정했다(`3d186de`→`04e82f2`). 한국어 PP-OCRv5 모델을 S20/ONNX Runtime Android CPU로 실행했고 이전 정답 crop64개 중49개 일치, artistic9개 중5개였다. 원본 사진8장·한국어 정답23개에서는 ML Kit 줄 제안+한국어 인식이 위치/글자6개 일치(현재 ML Kit3개), 제품 max1600/JPEG85 저장 시3개(현재2개)다. 편의 표본·장면 중복·AABB IoU 기준이므로 일반 앱 정확도로 표시하지 않는다. ML Kit가 놓친 영역을 복구하지 못해 제품 교체/발음·뜻·업종 확정 연결은 보류한다. 독립 검출기나 영역 분할 검출이 다음 비교다. 전체 build Android/JVM768개 실패/오류/건너뜀0, Python15개 통과. 실험 패키지/공개 자료는 기기에서 제거했고 제품 앱/개인 사진은 보존했다. docs/ocr-s20-full-photo-validation.md·android/tools/ocr_lab/README.md·IMPLEMENTATION-PLAN.md 24장을 따른다.

2026-11-01 후속 3: S20의 첫 OCR 요청 실패를 수정했다(`df15502`). `InputImage.fromFilePath`도 ML Kit 서비스가 필요하므로 초기화를 지연 인식기 생성에서 이미지 입력 생성 앞으로 옮겼다. 공급자 없는 첫 요청의 `MlKitContext has not been initialized` Red를 재현·수정했고 앱 시작 시 비활성 정책은 유지한다. 전체 build **6분 34초, Android/JVM 762개 실패·오류·건너뜀 0**. S20 Ultra에 데이터 보존 업데이트 설치 후 기존 갤러리 사진 한 장의 한국어 OCR 결과 표시·오류 해소를 실제 확인했다. 다양한 조건의 인식률·카메라/선택기·TalkBack 전체 검증은 별도다. docs/sign-gallery.md·IMPLEMENTATION-PLAN.md 22장 참조.

2026-11-01 후속 2: 개인 간판 사진 갤러리(`:feature:gallery`, `SignGallery`, Room v7 `gallery_photo`, ADR-38)를 추가했다(`e3f6c08`→리뷰 수정 `0fb4952`). 홈/하단 Photos에서 설치 카드가 없어도 열 수 있고, 촬영/선택 직후 사진을 보관해 여권 기록 취소·매칭 실패에도 유지한다. 기존 여권 사진은 중복 없이 이관하고 독립 JPEG 사본을 지연 복사한다. 사진 목록·상세·1~4배 확대/이동·OCR 원문·읽기 재시도·개별 삭제 확인을 제공한다. 여권과 갤러리의 파일은 서로 독립이며 진도 초기화는 갤러리를 지우지 않는다. OCR은 요청 시에만 기존 ML Kit를 사용한다. 원시 DB 사진 참조는 손상된 표시 행과 별도로 보호한다. 초기 촬영 복귀·선택/목록 동기화·재진입 갱신·손상 참조·저장 복구·JPEG 디코딩·화면 복원의 Red 7개를 재현·수정했다. 최종 전체 build Android/JVM **761개 실패·오류·건너뜀 0**. 상세는 docs/sign-gallery.md·IMPLEMENTATION-PLAN.md 21장을 따른다. 실기기 카메라/사진 선택기·실제 OCR·TalkBack 검증은 별도다.

2026-11-01 후속: 인수인계된 한눈 속도 훈련(`:feature:glance`, Room v6 `glance_trial`, ADR-37)을 완료했다(`56aec3d`→리뷰 수정 `88d28a8`). 구조 테스트 실패를 재현·수정하고 이미지 페이드를 명시적으로 껐다. 리뷰에서 오류 잔류·백그라운드 진행·언어 경쟁·기록 순서·사진 실패/무응답·200% 재시도 잘림을 Red 7개로 재현해 수정했다. 최종 전체 build는 Android/JVM **726개 실패·오류·건너뜀 0**이며 상세는 docs/glance-training.md·IMPLEMENTATION-PLAN.md 20장이다. 준비·노출·차폐·4지선다·적응 시간·회차 그래프이며 기존 SRS를 바꾸지 않는다. 노출 시간은 목표 설정과 프레임 기반 추정치를 구분한다. 실기기 노출 정확도·TalkBack·효과 검증·검수·발행은 별도 게이트다. 루트 CODEX-HANDOFF.md는 작업 시작 당시의 기록이다.

2026-10-31 후속 2: 간판 여권(`:feature:passport`, Room v5 `discovery`, ADR-36)·목적별 미션·실전 도전 `challenge-2`(교통·화장실 단원)를 추가했다(`24c0566`→리뷰 수정 `11c72ce`). 여권 사진은 앱 전용 폴더에 재인코딩해 EXIF를 제거하고 백업하지 않는다. 진도 초기화와 분리한다. OCR은 사용자 약관 동의 후 ML Kit 앱 포함형 한국어 모델로 추가했다(요청 시에만 초기화·실행, 익명 진단 전송 가능, 개인정보 안내 반영, release APK 52.8MB, 최종 build Android/JVM 689개 실패/건너뜀 0). 온라인 사전·위젯은 사용자 결정 대기다. 전체 build Android/JVM 681개 실패/건너뜀 0. 상세는 docs/feature-implementation-report-2026-10-31.md와 IMPLEMENTATION-PLAN.md 18장.

2026-10-31 후속: 도전 기반 위에 `:feature:challenge` 화면과 홈 진입·`challenge` 경로를 추가했다(`dd37785`→리뷰 수정 `f201992`→화면 검토 수정 `a9f9d11`). 표시 모델은 응답 저장 전 정답·피드백·해설·강조를 갖지 않고, 저장 실패 시 같은 요청만 재시도하며, 언어는 표시만 바꾼다. 홈 진입은 `hasStartableLessons`(엔진과 같은 초안 게이트)일 때만 보여 현재 debug 전용이다. 한국어 원문은 낭독 텍스트에도 `ko` 구간을 둔다. 전체 build Android/JVM 636개 실패/건너뜀 0. 상세는 docs/sign-challenge-screen.md와 IMPLEMENTATION-PLAN.md 17장. 사람 검수·사진·실기기 TalkBack·새 화면 PNG는 후속이다.

2026-10-28 후속: 행동 선택·간판 차이 비교·해독 조각의 구현 전 문제를 해결하는 실전 도전 기반을 추가했다(ADR-35·F-47). `ChallengeEngine`은 별도 응답·진행·최근 세션 복원·언어 전체 폴백을 제공하고 기존 SRS를 갱신하지 않는다. Room v4로 v1~3을 보존 이관하며 진도 초기화는 도전 테이블도 원자 삭제한다. `android/content/challenges`의 9개 활동(설명 3·채점 6)은 모두 편집 초안이며 실제 표지 수집·사람 검수 완료가 아니다. 독립 번들 제작기와 `verifyChallenges`가 원본/모든 버전/해시·참조·발행 조건을 검사하고 전체 build·assembleRelease에 연결된다. debug만 초안을 허용한다. 새 문제 화면·사진·OCR·온라인 사전은 후속이며 공개하지 않았다. 상세는 docs/sign-challenge-foundation.md·sign-challenge-foundation-review.md와 IMPLEMENTATION-PLAN.md 16장을 따른다.

2026-10-20 후속: S20 Ultra(SM-G988N)가 연결되어 debug 앱을 설치했다. 사용자 요청으로 기본 팩 10장을 debug 전용 학습 어댑터에 연결했다(`cf3375a`, ADR-32). en/ja 의미에 검수 전 표시가 있고 사진·음성·일반 학습/복습을 사용한다. 원본 DRAFT·발행 카탈로그 0장은 그대로이며 release/benchmark에는 이 어댑터가 없다. 실제 기기 출시 검증 게이트는 여전히 별도다. Phase 20의 아래 기기 미연결 기록은 당시 상태다.

이어진 제품 개선 요청으로 홈 찾기/학습·하단 탐색과 `library` 사전을 추가했다(`ff16e7b`→리뷰 수정 `2056651`, ADR-33). 같은 콘텐츠 카탈로그를 읽는 한국어/번역/읽기/예문 검색·범주 필터·사진 상세·간판 발음·예문 복사이며 세션/진도를 변경하지 않는다. 검색/선택 ID는 저장 복원하고 실제 번역 로케일과 영어 폴백 표시를 유지한다. Lucide 아이콘 8개의 원본 revision/체크섬/라이선스를 보존한다. 홈 PNG 12장만 명시적으로 갱신했다. 전체 build 후 S20에 `adb install -r` 성공. 이후 사용자가 잠금을 해제해 홈→사전→restroom 검색→화장실 상세→홈을 실제 터치/캡처로 확인했다. docs/field-guide-device-check.md에 화면과 범위를 기록했으며 전체 기기 출시 검증 완료로 표시하지 않는다.

Phase 4~20의 가능한 기술 구현·자동 검증·커밋→리뷰→수정→커밋과 문서를 정리했다. 실제 20장 발행·기기 성능·출시 DoD 충족으로 표시하지 않는다. `python tools/release/check_release.py --output release/report.json`은 현재 14개 중 3개 통과·11개 보류다. 실제 기기는 연결되지 않았으며 콘텐츠 100장/범주별 15장·원어민/권리 검수·기기/성능/사용성/파일럿·문의/배포 주소·소유자 서명/Play가 필요하다.

팩 빌더/병합은 tools/content, 추가 10장 en/ja 초안은 content/pending, 실제 Android 후보 검증은 :core:data:verifyExternalPack이다. 기본 10장도 draft여서 실제 발행 카탈로그는 0장이다(ADR-22). SIGHTS 발행 시 Places to visit 칩이 나타난다. 갱신 주소 미설정 시 요청·정기 예약은 하지 않는다. 팩 버전은 불변·active는 예약 이름, 콜드 시작 정리는 활성/진행 팩을 보존한다(ADR-26~28). DB 손상은 비파괴 오류로 중단하고(ADR-30), 백업 복원으로 팩이 없으면 평가·진도·원래 계획을 보존하며 미평가 카드만 스킵해 세션을 닫는다(ADR-31). docs/accessibility-review.md·performance-validation.md와 release/README.md를 따른다.

언어 원본은 API 33+ LocaleManager와 이전 버전 AppCompat 저장소이며 DataStore는 사본이다(ADR-24). MainActivity는 AppCompatActivity/Theme.AppCompat, locale_config.xml은 en/ja만 선언한다. 홈·결과·설정·학습 ViewModel 키에 언어를 넣지 않는다. 앞의 세 화면은 동일한 카드 ID·개수만 계산하며, 학습은 표시 카탈로그만 바꾼다(ADR-25). localeReady는 저장 오류와 독립적으로 유지하고 첫 구성의 답 띠 언어까지 확인한다. 애니메이션은 취소하지 않고 이전 해설·접근성 트리만 가린다. 실패 후 늦은 콜백·저장 재시도·이전 언어 토스트·Room 쓰기 중 이동/초기화 알림의 회귀가 있다.

가타카나 읽기는 일본어 기본 ON, 설정에서 저장해 끌 수 있고 영어에서는 숨긴다. note·예문·카드 전체 영어 폴백 표시·실제 텍스트 로케일을 유지한다. 일본어는 시스템 CJK/ja·0 자간·1.6 행간, 한국어 원문은 번들 글꼴/ko다. en/ja × 1.0/1.3/2.0 및 ar-XB × 2.0의 360×640 주요 8개 화면 PNG 56장이 기본 빌드에서 비교된다. 실제 일본어 검수·발행 상태는 l10n/review-status.md를 참조한다.

`:core:l10n`의 verifyLocalization은 키·종류·중복·번호/형식/횟수·복수형·미번역·용어집·금지 패턴을 검사한다. 정책은 루트 l10n/에 있고 길이는 별도 경고다. test/androidTest 리소스는 제외하되 제품 변형은 검사한다. 실제 JVM 포매터 검증에 앞서 폭/정밀도를 제한한다. 전체 check 및 직접 assembleRelease에 연결되어 있다.

en-XA 360×640 주요 8개 화면의 실제 확장 리소스·행동 레이블·PNG 비교가 있다. textFitsLayout은 실제 줄 경계/말줄임/높이를 검사하며 문단 폭 때문에 발생하는 hasVisualOverflow 오탐을 피한다. 일부러 잘린 대조군도 검사한다. 확대 사진은 콘텐츠 alt 대신 한국어 원문 기반 중립 설명만 사용한다(L10N-31 en/ja). 구조 검사 소스/테스트 루트는 새 모듈과 debug/release/testDebug까지 자동 탐색한다.

`:feature:settings`는 진도 초기화를 확인 후 ProgressResetter로 요청한다. Room은 진도·세션·이벤트만 원자 삭제하며 설정·팩을 보존한다. 통계는 ConsentAnalyticsTracker의 직렬화된 동의 게이트를 거친다. 실제 서비스가 없어 NoopAnalyticsQueue로 동의한 이벤트도 보관·전송하지 않는다. 철회 큐 삭제 실패 후 재동의는 삭제 재시도가 먼저 성공해야 한다. 늦은 메타데이터 오류는 초기화 오류/재시도를 덮지 않는다. 실제 지원 주소는 아직 없다(ADR-23).

개발 도구·리소스는 app/src/debug 전용이다. 날짜 이동·사진 오류·테마·미리보기를 제공하며 릴리스 훅은 빈 구현이다. :app:verifyReleaseTools는 실제 디버그 양성 대조군/릴리스 클래스와 R.txt에서 제외를 검사하고 전체 check에 연결되어 있다. 개인정보 제목은 글꼴 200%에서 헤더가 확장된다.

`:feature:result`는 도메인 `GetSessionResult`로 집계·다음 가능 여부를 읽는다. 조회는 확정하지 않고 홈 이동의 FinalizeSession 또는 다음 학습의 StartSession이 원자적으로 확정한다. 결과 Undo는 기존 내비게이션 항목을 제거하고 학습 상태를 새로 읽는다. 저장 실패 재시도는 실패한 액션을 반복하며, 외부에서 취소된 결과는 새로 읽을 때 제거한다. E2E-01~03·UI-24와 놓친 카드→다음 날 복습을 Robolectric 네이티브/실제 Room으로 검증했다. 실제 연결 기기 계측은 별도 게이트다.

Phase 11은 확대 1~4배·구성 변경 보존·뒤로가기 우선순위·명시적 저장 재시도·카드 불일치 재조회·신고를 구현했다. 신고 기본값은 지원 주소가 없는 HTML의 정보 복사이며 실제 주소가 설정될 때만 메일 초안을 연다(ADR-23). 출시 전 지원 주소 확정은 Phase 20 게이트다. 포인터 취소 후 복귀 애니메이션은 포인터 코루틴 밖 합성 스코프에서 마친다. 선택적 신고 메타데이터 실패는 학습에 전파하지 않는다.

`:core:audio`는 라우트별 단일 플레이어를 소유하고 이탈 때 해제한다. 어느 카드든 재생/준비 중이면 모든 음성 버튼은 먼저 정지하며, 답 띠 만료 뒤에도 하단 정지 버튼이 남는다. 예문을 열 때는 Reducer가 StopAudio를 먼저 발행한다. 자동 재생 복귀·시스템 TTS 대체를 하지 않는다. 드래그 값은 계속 `graphicsLayer`에서만 읽는다.

학습 상태의 저장·비행·복귀 콜백에는 시도 토큰이 있고, `saved`는 성공 결과에서 계산한다. `exitRequested` 이후 입력을 차단한다. `LearnViewModel`은 UI 디스패처 스코프를 주입하고 초기 로딩 중 MotionChanged를 보존한다. `verifyLearnCoverage`는 Reducer 분기 100%를 전체 빌드에서 강제하므로 상태 전이 변경 시 갱신된 분기까지 검증한다.

홈은 실제 세션을 저장하고 `learn/{sessionId}`의 실제 카드 화면으로 이동한다. 마지막 답 토스트는 내비게이션 밖 호스트가 소유해 결과 이동 후에도 남는다. `ResumeSession`·`LoadSession`의 `availableCardIds`는 철회된 미평가 카드만 공통 도메인 규칙으로 스킵한다. 진행 세션의 해설·미디어는 원래 packVersion에 고정한다.

실제 영·일 콘텐츠는 사람 검수 기록이 없어 `draft`이며 학습 카드가 0장이다(ADR-22). 실제 검수자·날짜를 꾸며 발행하지 않고 후속 기술 구현을 계속 진행한다. 테스트용 검수 정보는 테스트 메모리에만 둔다.

Compose UI 테스트는 경고가 없는 `androidx.compose.ui.test.junit4.v2` API를 사용한다. 스냅샷은 기본 빌드에서 갱신하지 않는다. PowerShell 속성은 `'-Phannun.updateSnapshots=true'`처럼 인용하고, 명시적 갱신 후 이미지를 확인한다. HTML 기준과 허용 오차는 디자인 시스템·홈 README를 따른다.

### 완료한 Phase 4 유지보수 참고

목표: NFR-04(강제 종료·실패에서 평가 손실·중복 0). 새 모듈 `:core:data`(Android library, Room·DataStore). 도메인은 건드리지 않는다(포트는 이미 있음).

먼저 쓸 Red 테스트(설계서 ID): `LearningStoreContract`를 상속한 **Room 구현 테스트**(REP-01), REP-02(DB 재열기 후 마지막 커밋 상태), REP-03(진도 초기화: 진도·세션·이벤트 삭제, 설정 유지), REP-04(부분 유니크 인덱스), RAT-06/15(롤백·동시성), MIG-01~03, 매퍼의 손상 값 처리.

구현 요점:
- `LearningStore`/`LearningTransaction`(`core/domain/.../port/LearningStore.kt`)의 Room 어댑터. 트랜잭션은 `withTransaction`, 쓰기는 직렬화.
- 스키마는 [IMPLEMENTATION-DESIGN.md 4.1](IMPLEMENTATION-DESIGN.md) — 날짜는 TEXT ISO-8601, `rating_event`의 `prev_*` 컬럼, `UNIQUE(session_id, card_id) WHERE undone_at IS NULL`(Room `@Index`는 WHERE 미지원 → `RoomDatabase.Callback`으로 SQL 생성), `exportSchema = true`(`schemas/` 커밋).
- `fallbackToDestructiveMigration` **금지**. 마이그레이션 실패 시 진도를 지우지 않는다.
- 같은 세션·카드의 유효 평가 2개와 열린 세션 2개는 어댑터가 `IllegalStateException`으로 거부해야 한다(계약 테스트 항목).
- DataStore: `onboarding_step`, `onboarded`, `selected_category`, `app_language`, `analytics_consent`. 진도 초기화는 설정·콘텐츠를 지우지 않는다.
- Room 테스트는 JVM(Robolectric) 또는 계측 중 하나로 `LearningStoreContract`를 실제 실행해야 한다. 가능하면 JVM 우선(빠름). 도입 시 새 의존성 버전을 확인할 것.
- 완료 후 IMPLEMENTATION-PLAN.md의 "Phase 4" 항목에 실행 결과를 적는다.

## 8. 건드리면 안 되는 것

- 아래 **미커밋 변경은 이전 세션의 다른 작업(Gemini 음성 비교)**이라 사용자 결정 전까지 커밋·수정·삭제하지 않는다: `HANNUN.html`, `design/app.js`, `design/build-standalone.cjs`, `design/index.html`, `design/styles.css`, `design/audio-manifest-gemini.js`, `design/assets/audio/gemini-*`, `tools/gemini/`, `.claude/`, `skills-lock.json`, `stitch_swipe_hangul_learning_app.zip`. `git add -A`를 쓰지 말고 **경로를 지정해 스테이징**한다(`git add android …`).
- `tools/typecast/.env` 등 비밀 파일은 `.gitignore` 대상. 커밋 금지, 내용 출력 금지.
- 외부에서 내려받은 파일은 검증(체크섬) 후 사용하고, 사용자 동의 없이 라이선스·약관에 동의하지 않는다.

## 9. 열린 결정 (사용자 확인 필요, 기본값으로 진행 가능)

[IMPLEMENTATION-DESIGN.md 18장](IMPLEMENTATION-DESIGN.md) Q1~Q12. 가타카나 읽기 기본 ON-ja·설정 저장과 DB/설정 포함·팩 제외 백업 범위는 구현했다(ADR-31). 일본어 앱 이름·실제 원어민 검수자·Gemini 채택(기본 미채택, Typecast 단일)·백업 정책 승인·패키지명(`app.hannun` 가칭)은 실제 출시 전에 확인한다.

## 10. 커밋 규칙

- 작업 단위로 커밋, 메시지는 영어 한 줄 요약 + 필요 시 본문. 에이전트 표기는 해당 도구의 관례를 따른다(기존 커밋의 `Co-Authored-By: Claude …` 줄은 이전 세션의 흔적이며 복사하지 않아도 된다).
- 커밋 전 반드시 `./gradlew build` 통과.

## 11. Phase 5에서 확인한 추가 함정

- `Path.write_text()`는 Windows에서 CRLF를 만들 수 있다. 팩 JSON은 **`newline="\n"`로 생성한 바이트를 해시**한다. Git의 `*.json eol=lf` 정규화 후에도 manifest 체크섬이 같아야 한다. 도구 회귀 테스트와 Git blob 대조를 유지한다.
- 구조 테스트는 Kotlin 소스를 동적으로 읽는다. `:architecture-tests:test`의 `architectureSources` 입력을 지우면 새 위반이 있어도 `UP-TO-DATE`로 건너뛸 수 있다.
- `verifyContent`는 전체 `build`에서 실행된다. 콘텐츠 원본은 `android/content/source/cards.json`; 변환은 `android/tools/build_content_pack.py`. 사람 검수 기록이 없는 문구에 검수자·검수일을 꾸며 넣지 않는다.
