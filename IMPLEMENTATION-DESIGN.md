# 한눈 HANNUN — Android 구현 설계서

문서 버전: 1.0 · 작성일: 2026-10-14 · 상태: **구현 시 준수해야 하는 규범 문서**

기준: [PRD-SRS 1.0](PRD-SRS.md) · [화면설계서 1.0](SCREEN-SPEC.md) · [HTML 프로토타입](design/index.html) (`design/domain.js`, `app.js`, `styles.css`, `browser-check.cjs`)

언어·플랫폼: **Kotlin 100%, Android (minSdk 26)**, UI 언어 영어·일본어(확장 가능)

---

## 0. 이 문서의 사용법

### 0.1 규범 수준

| 표현 | 의미 |
|---|---|
| **MUST / 해야 한다** | 위반 시 PR 반려. 자동 검사 대상은 CI가 차단 |
| **SHOULD / 권장** | 예외는 PR 설명에 근거 기록 |
| **MAY / 가능** | 구현자 재량 |

### 0.2 충돌 시 우선순위

1. HTML 프로토타입의 **관찰 가능한 동작**(타이밍·임계값·문구 구조)
2. PRD-SRS 1.0
3. 이 문서의 구현 선택

이 문서가 위 둘과 다르면 이 문서가 틀린 것이다. 구현 중 불일치를 발견하면 코드가 아니라 **문서를 먼저 수정**한다(ADR 추가).

### 0.3 개발 방식 — 세 가지 원칙은 항상 적용한다

| 원칙 | 구현 규칙 | 근거 장 |
|---|---|---|
| **아키텍처** | 모듈 경계·의존 방향·단방향 상태 흐름을 자동 검사로 강제한다 | 2, 3 |
| **인터랙션 구현** | 제스처·애니메이션을 상태 기계로 정의하고, 상수는 한 곳에서 관리하며, 시간을 주입해 테스트한다 | 7 |
| **TDD** | 모든 동작은 실패하는 테스트를 먼저 작성한다(Red → Green → Refactor). 테스트 없는 동작 변경은 병합하지 않는다 | 12, 14, 15 |

---

## 1. 결정 기록 (ADR)

합리적 판단으로 확정한 항목이다. 변경하려면 새 ADR을 추가한다. 사용자 확인이 필요한 항목은 [18장](#18-열린-결정과-가정)에 따로 둔다.

| ID | 결정 | 이유 | 대안·기각 사유 |
|---|---|---|---|
| ADR-01 | Kotlin 2.x · Jetpack Compose · 단일 Activity · Navigation Compose | 제스처·레이어 변환 제어가 쉬움, 선언형 상태 | XML View: 카드 더미 애니메이션 구현 비용 큼 |
| ADR-02 | 멀티모듈. 규칙(`:core:domain`)은 **Android 의존 없는 순수 Kotlin/JVM** | 복습·세션 규칙을 JVM 단위 테스트로 수 ms 안에 검증 | 단일 모듈: 경계 강제 불가 |
| ADR-03 | 화면 상태는 **MVI**: `Intent → Reducer(순수 함수) → State`, 부수 효과는 `Effect` | 상태 전이 표를 그대로 테스트로 옮길 수 있음 | MVVM 자유 형식: 상태 중복·경합 위험 |
| ADR-04 | 시간은 `java.time.Clock` 주입. `LocalDate.now()`·`System.currentTimeMillis()` 직접 호출 **금지** | 날짜 경계·시간대 테스트 결정론 | — |
| ADR-05 | 진도·세션·평가 이벤트는 Room, 설정은 DataStore. 진도 변경은 **단일 트랜잭션** | NFR-04 손실·중복 0 | SharedPreferences: 원자성 부족 |
| ADR-06 | **설명 언어 = 앱 UI 언어**를 하나의 설정 `AppLanguage`로 둔다. 기본은 시스템 로케일 매칭, 미지원이면 `en` | UI는 일본어, 해설은 영어인 혼합 상태를 없앰 | UI·해설 분리: 설정 복잡, 혼합 품질 위험 |
| ADR-07 | 발음 음성은 **로케일 무관**(한국어 1세트). 해설·예문 번역·접근성 라벨만 로케일별 | 학습 대상은 한국어 | — |
| ADR-08 | 번역은 **직역 금지, 트랜스크리에이션**. 일본어는 한국어 원문과 카드 브리프에서 직접 작성하고 영어를 원문으로 중역하지 않는다 | 이중 번역 오류 방지, 문화 적합성 | 영→일 기계 번역: 요구사항 위반 |
| ADR-09 | 좌·우는 **물리적 방향 고정**. 레이아웃이 RTL이어도 왼쪽=Again, 오른쪽=Got it | 제스처는 물리적 동작, 향후 RTL 언어 추가 대비 | 논리적 start/end 방향: 학습 중 의미 반전 위험 |
| ADR-10 | 카드 이동·회전·더미 상승은 `graphicsLayer` 람다와 `Animatable`로 처리해 **드래그 중 리컴포지션 0** | 60fps(NFR-02) | `offset` 상태 읽기: 프레임마다 리컴포지션 |
| ADR-11 | 평가 저장과 날아가기 애니메이션은 **동시 시작**, 둘 다 끝나야 다음 카드 확정(배리어). 저장 실패 시 카드는 스프링으로 복귀 | HTML은 순차 실행(230ms 후 저장). 동시 실행이 체감 속도 우수하면서 PRD 규칙 유지 | 순차: 반응 지연 |
| ADR-12 | 답 띠 4초 타이머는 ViewModel의 코루틴 + 주입 가능한 `CoroutineScope`. 테스트는 가상 시간 | 결정론 | `Handler.postDelayed`: 테스트 불가 |
| ADR-13 | 앱은 `portrait` 고정을 선언하되 화면 크기 변경·분할 화면에서도 깨지지 않게 최대 폭 480dp 중앙 정렬 | Android 16+ 대화면에서 방향 고정이 무시될 수 있음 | — |
| ADR-14 | 신규 카드 세션 순서는 `sessionId` 시드의 결정적 셔플. HTML의 비셔플 동작과 다르며 PRD 7장을 따른다 | PRD가 셔플 명시. 재현 가능해야 함 | 비셔플: 항상 같은 순서 |
| ADR-15 | 테스트 더블은 **Fake 우선**, Mock은 외부 경계(네트워크)에만 | 상태 기반 테스트가 리팩터링에 강함 | MockK 중심: 구현 결합 |
| ADR-17 | **DI 프레임워크(Hilt)를 쓰지 않고 `:app`의 수동 조립 루트(`AppContainer`)에서 생성자 주입을 한다.** Hilt는 후속에 필요해지면 `:app`에만 도입 | 어노테이션 프로세싱·AGP 9 호환 위험 제거, 포트-어댑터 구조에서는 조립 지점이 하나라 충분, 도메인은 어차피 프레임워크 무관 | Hilt: 도입 비용·빌드 시간, 현 규모에 이득 작음 |
| ADR-18 | 시계 어댑터는 `Clock.systemDefaultZone()`이 아니라 호출마다 시간대를 조회하는 `DeviceClock` | `systemDefaultZone()`은 생성 시점 존을 고정해 여행 중 복습 날짜가 틀어짐 | — |
| ADR-19 | **비즈니스 로직은 도메인 유스케이스가 한 번만 구현하고, 저장소 포트(`LearningStore`)는 원자적 트랜잭션 저장만 제공한다.** 어댑터(Room·InMemory)는 `LearningStoreContract` 스위트를 통과해야 한다 | 평가·취소·스킵 규칙을 어댑터마다 복제하면 Fake와 Room이 어긋남. 규칙 테스트가 JVM에서 빠르게 돈다 | 설계서 초안의 `LearningRepository.applyRating(...)`처럼 어댑터에 규칙을 두는 방식: 중복·불일치 위험 |
| ADR-20 | 단일 단계 취소: `Session.undoableEventId`(최근 평가 1건)로 표현하고, 이어하기·재시작 시 지운다. 시각 비교를 쓰지 않는다 | 같은 밀리초에 평가·취소가 일어나도 모호하지 않음 | `undoneAt` 시각 비교: 동률 오판 |
| ADR-21 | Room 스키마 v1은 4.1의 기본 구조, v2는 `session.undoable_event_id`, v3는 `rating_event.saved_order`와 열린 세션 부분 유니크 인덱스를 추가한다. 이벤트 갱신은 최초 저장 순서를 유지한다 | ADR-20과 `LearningStore` 계약을 영속화한다. v1→v2→v3의 실제 마이그레이션을 검증하고, 기존 이벤트 순서는 rowid로 복원한다 | 시각 정렬: 같은 시각·기기 시계 변경 시 순서가 모호함. REPLACE: 세션 FK cascade 및 이벤트 순서 손실 위험 |
| ADR-22 | 사람 검수 기록이 확인되지 않은 기존 영어 10장과 일본어 초안은 `draft` 그대로 개발 팩에 보존한다. 구조·자산 검증은 진행하되 `ContentRepository`는 발행된 영어 폴백을 가진 카드만 노출한다. 실제 검수 서명과 일본어 발행은 Phase 15 출시 게이트로 남긴다 | 검수자·검수일을 꾸며 `published`로 올리지 않으면서 구현을 계속한다. 2026-10-17 사용자에게 기록을 확인했고 기본 진행을 위임받음 | 초안을 임의 발행하거나 임시 가짜 서명을 넣는 방식: 5.9의 사람 검수 규칙 위반 |
| ADR-23 | 신고는 현재 HTML처럼 유형 선택 후 정보 복사를 기본으로 제공한다. 소유자가 제공한 지원 주소가 설정된 경우에만 `ACTION_SENDTO` 메일 초안을 열고, 메일 앱이 없으면 주소와 내용을 복사하도록 안내한다 | 실제 지원 주소가 아직 없으므로 주소를 만들어 넣지 않는다. 카드·리비전·팩·앱·언어 정보를 포함하며 자동 발송하지 않는다. 출시 전 지원 주소 확정은 Phase 20 게이트로 남긴다 | 임의 주소를 지원 주소로 표시하거나 사용자 동작 없이 외부 전송하는 방식 |
| ADR-24 | 앱 언어의 원본은 플랫폼 저장소로 둔다. API 33 이상은 `LocaleManager.applicationLocales`, 이전 버전은 `AppCompatDelegate`와 자동 로케일 저장을 사용한다. `MainActivity`는 `AppCompatActivity`이며 명시적 `locale_config.xml`에는 en/ja만 선언한다. DataStore의 `app_language`는 재개 시 동기화하는 사본이다 | OS 설정에서 바꾼 앱 언어를 오래된 DataStore 값으로 덮어쓰지 않는다. 언어 적용과 사본 동기화를 직렬화한다. 언어 변경은 학습 ViewModel의 표시 카탈로그만 교체하고 평가·애니메이션·되돌리기 상태를 유지한다. [Android 앱별 언어 지침](https://developer.android.com/guide/topics/resources/app-languages?hl=en)을 따른다 | DataStore를 우선해 OS 선택을 덮어쓰거나, 언어마다 학습 ViewModel을 새로 만들어 저장 중인 평가와 화면의 상태가 어긋나는 방식 |
| ADR-25 | 홈·결과·설정 ViewModel도 언어가 아닌 내비게이션 항목·세션을 키로 유지한다. UI 문구는 현재 리소스로 바꾸고, 학습 해설만 ADR-24의 카탈로그 교체를 수행한다. 언어 준비 상태는 평가 저장 오류와 독립적으로 유지한다 | Room 쓰기 중 언어가 바뀌어도 이동 이벤트·초기화 완료 알림·재시도가 유실되지 않는다. 홈·결과·설정이 사용하는 카드 ID·개수는 발행된 영어 기준 카탈로그로 언어 간 동일하다. 늦은 저장/애니메이션 콜백은 이전 언어를 다시 노출할 수 없고, 이전 언어의 마지막 답 토스트는 버린다 | 언어를 모든 화면 키에 넣으면 기존 ViewModel이 끝낸 작업의 이벤트를 새 ViewModel을 관찰하는 화면이 받지 못함. 하나의 오류 필드만으로 언어 준비를 나타내면 저장 결과가 이를 지워 혼재를 유발함 |
| ADR-26 | 설치된 팩 버전 디렉터리는 불변이며 전체 검증 후 같은 파일 시스템에서 active 포인터만 원자적으로 교체한다. ZIP Unix 속성은 Commons Compress로 검사하고 압축 해제는 플랫폼의 STORED/DEFLATED만 허용한다. 정리는 콜드 시작에서만 활성·열린 세션 버전을 보존하며 수행한다 | 설치 중 실패·강제 종료에서 이전 팩을 유지한다. 살아 있는 화면이 아직 DB에 기록하지 않은 이전 카탈로그로 세션을 시작할 수 있어, 실행 중 버전 삭제를 피한다. 실제 파일·URI는 버전에 묶인다 | 설치 직후 미참조 버전을 삭제하면 세션 시작과의 경쟁에서 이전 사진·음성이 사라질 수 있음. 자체 ZIP 바이너리 파서나 임의 심볼릭 링크 추출은 사용하지 않음 |
| ADR-27 | 런타임 콘텐츠는 ContentCatalog(version, cards) 한 번의 스냅샷으로 조회한다. 진행 세션은 저장된 packVersion의 카탈로그·미디어를 사용하며, 철회 여부는 최신 카탈로그와 대조한다 | version()과 cards() 사이에 활성 팩이 바뀌어 다른 버전의 카드로 세션을 기록하는 경쟁을 막는다. 기본 팩/기존 고정 테스트 어댑터는 유지하되 교체 가능한 어댑터는 catalog를 원자적으로 구현한다 | 버전과 카드를 따로 읽거나, 현재 활성 경로로 세션 미디어를 해석하면 진행 중 카드의 의미·파일이 바뀜 |
| ADR-28 | Phase 16의 최신 활성 카드 검증은 LoadSession·ResumeSession이 공유하는 SessionRules.reconcileAvailability 한 곳에서 수행한다. 사용 불가한 미평가 카드만 스킵하고, 과거 평가·진도·원래 계획은 보존한다. 철회된 마지막 평가의 Undo 권한은 해제한다 | 일부 철회 때문에 진행 전체를 거절하던 Phase 3의 재개 동작을 CNT-19의 자동 스킵으로 확장한다. 남은 카드가 모두 사라져도 평가가 있으면 결과로, 평가가 없으면 UNAVAILABLE로 닫는다. 이미 닫힌 기록은 수정하지 않는다 | 어댑터나 화면별로 철회 규칙을 중복하거나, 과거 평가를 지워 집계를 바꾸는 방식. 철회 카드를 Undo로 다시 학습에 노출하는 방식 |
| ADR-29 | 콘텐츠 갱신은 같은 서비스 인스턴스를 수동 확인·WorkManager가 공유한다. 공개 HTTPS GET만 허용하고 리다이렉트는 거절한다. 서버 최신 버전은 불투명 식별자이며 문자열 정렬로 비교하지 않는다. 배포 주소 미설정이면 예약·네트워크 요청 없이 기존 학습을 유지한다 | 정상적인 주기 실행·부팅 후 복구를 위해 WorkManager의 일반 권한 ACCESS_NETWORK_STATE·WAKE_LOCK·RECEIVE_BOOT_COMPLETED를 허용한다. 사용자 승인 권한은 추가하지 않는다. 충전·비종량제 네트워크·24시간·고유 KEEP 작업, 명시적 팩터리·지연 초기화로 수동 DI 유지 | 가상 배포 URL 생성, 학습 기록 전송, 위험 권한 요청, 시스템 초기화와 수동 DI의 이중 WorkManager 초기화 |
| ADR-30 | Room의 SupportSQLiteOpenHelper 손상 콜백을 비파괴 처리기로 감싼다. 손상 시 파일 삭제/빈 DB 재생성을 거부하고 S00 오류·재시도·문의로 연결한다 | fallbackToDestructiveMigration을 쓰지 않는 것만으로는 Android 기본 손상 처리기의 자동 파일 삭제를 막지 못한다. 손상 바이트와 미지원 버전의 기존 행 보존을 실제 SQLite 테스트로 검증한다 | 자동 초기화로 손상을 숨기거나, 오류 안내에서 진도 삭제를 유도하는 방식 |
| ADR-31 | 백업은 DB·DataStore·앱 언어 기록만 포함하고 다운로드 팩은 허용 목록 밖에 둔다. 복원 후 세션 팩 디렉터리가 없으면 RecoverSessions가 기존 카드 불가 규칙으로 미평가 카드만 스킵하고 평가가 있으면 완료, 없으면 UNAVAILABLE로 닫는다. 존재하지만 손상된 팩은 자동 정리하지 않고 오류로 중단한다 | 원래 계획·유효 평가·진도는 보존하며 다른 버전의 사진·의미로 진행 세션을 바꾸지 않는다. 재다운로드 없는 초기 복원에서도 새 기본 팩으로 새 세션을 시작할 수 있다 | 누락 팩을 영구 재시도하거나, DB와 함께 대용량 팩을 백업하거나, 이전 평가/진도를 초기화하는 방식 |
| ADR-32 | 사용자 요청에 따라 debug 앱에만 기본 팩 초안 10장의 학습 어댑터를 연결한다. 의미에 en/ja 검수 전 표시를 붙이며 원본 DRAFT·검수 기록·체크섬·팩 버전·철회 목록을 보존한다. release/benchmark는 기존 발행 필터를 유지한다 | S20에서 사진·음성이 있는 카드를 실제 학습·복습하되 사람 검수 없이 발행한 것으로 표시하지 않는다. 설치된 다른 버전이나 발행된 카탈로그는 초안으로 대체하지 않는다 | 검수자/검수일 조작, 제품 발행 필터 완화, 같은 카드를 복제해 카드 수 늘리기 |
| ADR-33 | 유료 가치가 부족하다는 사용자의 개선 요청에 따라 홈을 재구성하고 오프라인 간판 사전을 추가한다. 홈 HTML 위치/픽셀 기준은 새 네이티브 회귀 이미지와 즉시 찾기·학습 진입점 검사로 대체한다. 학습 상호작용·세션 규칙은 유지한다 | 여행 중 검색·뜻 확인·간판 발음·예문 복사를 복습 일정과 독립적으로 쓴다. 수동 DI·기존 콘텐츠 검증·발행/철회 정책을 재사용하며 Lucide 실물 자산의 라이선스/체크섬을 보존한다 | 참고용 웹 UI만 만들기, HTML 복제를 이유로 개선 중단, GPL 코드 복사, 가짜 OCR·콘텐츠·성과 표시 |
| ADR-34 | 전체 디자인 개선 요청에 따라 전 화면에 FieldGuide 토큰·정보 순서·공통 탐색을 적용한다. 이전 HTML 외형 좌표/픽셀 검사는 네이티브 PNG 회귀와 실제 행동·최소 크기·언어 검사로 대체한다. 세션·제스처 동작은 유지한다 | design-system/android-field-guide.md에 화면 기준을 문서화한다. 초안은 별도 배지, 상세 행동은 고정, 복사 결과는 모달 내부에 표시한다. 온보딩은 실제 평가 후 정답 표시 순서를 설명한다 | 보호된 HTML 변경, 상태 복원 누락, 모달 뒤 피드백, 학습 규칙 변경, 검수/출시 기준 완화 |
| ADR-35 | 실전 도전은 카드 자기평가와 별도 도메인·저장 포트·Room v4 테이블로 구현한다. 고정 버전의 독립 텍스트 활동 카탈로그를 번들하고 전용 검증기를 build에 연결한다. 첫 응답·해설 확인 후 다음 이동은 원자 저장하며 기존 SRS를 변경하지 않는다. 언어는 표시만 바꾸고 활동 전체를 폴백한다 | 행동·비교 문제와 해독 설명의 의미를 분리하고, 저장 실패·언어 변경·재시작에서 응답과 정답의 불일치를 방지한다. 세부 범위는 docs/sign-challenge-foundation.md | 퀴즈 정답을 GOT_IT로 변환, 미검수 자동 발행, 실시간 API 문제 생성, 카드 v1 팩에 임의 속성 추가 |
| ADR-36 | 간판 여권은 별도 `DiscoveryStore`·Room v5 `discovery` 테이블·`DiscoveryBook` 유스케이스로 구현한다. 발견은 사용자가 고른 카드와 연결하고 HELPED/GUESSED를 구분하며, 카드 복습·도전·진도 초기화와 분리한다. 사진은 앱 전용 폴더에 재인코딩(EXIF 제거)하고 백업하지 않는다. 미션은 설치 카드만 쓰는 고정 목적별 묶음이다 | 실제 여행 중 발견과 학습을 잇되 위치·방문 인증·개인 사진 유출 없이 시작하고, 재시도 중복·답을 본 뒤의 추측·카메라 복귀 중 프로세스 종료를 막는다. 세부는 docs/feature-implementation-report-2026-10-31.md | OCR 결과 자동 확정(후속: 사용자 약관 동의로 ML Kit 앱 포함형 한국어 OCR을 요청 시에만 후보 제안용으로 추가, 시작 시 초기화 제거), 온라인 사전(API 키), 위치 수집·지도, 사진 백업, 발견으로 SRS 갱신 |
| ADR-37 | 한눈 속도 훈련은 별도 `GlanceStore`·Room v6 `glance_trial`과 `GlanceTraining`으로 구현한다. 사진 노출·차폐·4지선다를 사용하고 카드별 2회 연속 정답은 노출 ×0.8, 오답은 ×1.25(100~2000ms)로 조절한다. 계획 시간과 프레임 기반 추정 시간을 함께 저장하고 진도 초기화에 포함한다 | 설치된 콘텐츠와 기존 발행 필터를 재사용하면서 자기평가·SRS·여권과 분리한다. 측정 시간은 디스플레이 실측값이나 학습 효과를 뜻하지 않는다. 상세는 docs/glance-training.md | 훈련 정답을 카드 평가로 변환, 검수 없는 발행, 최소 인식 시간·독해 향상 효과로 단정, 프레임 시각을 실제 광학 노출 시간으로 표시 |
| ADR-38 | 촬영·사진 선택 직후 개인 간판 갤러리에 저장한다. `SignGallery`·`GalleryStore`·Room v7 `gallery_photo`와 별도 앱 전용 JPEG 사본을 사용하며 여권 기록·카드/SRS·진도 초기화와 분리한다. 기존 여권의 사진 메타데이터는 한 번만 이관하고 파일은 지연 복사한다. OCR 원문은 선택적으로 보관하고 번역·카드 일치를 요구하지 않는다 | OCR 후 취소하거나 단어가 없어도 사진을 다시 본다. 홈과 하단 탐색에서 카탈로그가 비어 있어도 접근하며, 사진/글자 삭제는 확인 후 실행한다. 상세는 docs/sign-gallery.md | 여권 취소 시 갤러리 삭제, 두 화면에서 파일 소유권 공유, 미검수 카드 발행 필터 완화, 자동 OCR·추가 유료 API·대화 생성·위치 수집 |
| ADR-39 | 사용자 요청으로 갤러리 OCR 원문에 기기 내 Google ML Kit 번역을 연결한다. 한국어 입력을 수정한 뒤 en/ja로 명시적으로 번역한다. 모델은 필요할 때 용량 안내와 확인 후 Wi-Fi 다운로드한다. `SignTranslator` 포트·`TranslateSignText` 유스케이스, 요청별 클라이언트 해제·시도 번호로 늦은 결과를 격리한다 | 카탈로그에 없는 글자의 의미를 확인하되 자동 번역과 검수된 사전 정의를 구분한다. 사진/원문 비전송, 공식 출처 배지·한계·진단 안내, 일시적 번역 결과를 사용한다. 상세는 docs/sign-translation.md | 유료 API 키, 웹 스크래핑, 자동 모델 다운로드, 번역을 검수 완료 의미로 저장, OCR 연구 모델 교체, 자동 발음·카드 생성 |
| ADR-40 | 갤러리 OCR은 줄 박스를 보존하고(Room v8 `gallery_photo.text_lines`), `SignTextFocus`가 한글이면서 글자 크기가 사진 짧은 변의 2% 이상인 줄을 간판 글자로 미리 선택한다. 사용자는 사진 위 박스나 줄 목록으로 선택을 바꾸며 번역 입력은 선택한 글자를 쓴다 | 전화번호·주소·작은 영어 문구가 간판 결과와 번역에 섞이는 문제를 줄인다. 공개 간판 100장 측정에서 간판 글씨 90.8%를 남기고 그 외 64.9%를 뺐다. 상세는 docs/sign-text-focus.md | 가장 큰 글씨 대비 비율(간판 글씨 45% 손실), 2음절 이상 조건(한 글자 간판 손실), 자동 영역 자르기 후 재인식, 선택 결과를 검수된 의미로 취급 |
| ADR-16 | 스킵(`Skip sign`)은 세션의 카드 목록을 변경하지 않고 `skippedCardIds`로 기록한다. HTML은 배열에서 제거 | 감사 가능, 불변 목록, 취소 불변식 단순화 | 배열 제거: 인덱스 보정 버그 위험 |

---

## 2. 아키텍처

### 2.1 계층과 모듈

```mermaid
flowchart TB
  app[":app<br/>Application, MainActivity, NavHost, Hilt 루트, 테마"]
  subgraph feature["기능 모듈 (Compose UI + ViewModel)"]
    home[":feature:home"]
    learn[":feature:learn"]
    result[":feature:result"]
    onboarding[":feature:onboarding"]
    settings[":feature:settings"]
    zoom[":feature:zoom"]
  end
  subgraph core["코어"]
    ui[":core:designsystem<br/>토큰·공통 컴포넌트"]
    l10n[":core:l10n<br/>로케일 해석, 폴백, 포매터"]
    audio[":core:audio<br/>ExoPlayer 래퍼"]
    data[":core:data<br/>Room, DataStore, 팩 로더, 리포지토리 구현"]
    domain[":core:domain<br/>순수 Kotlin: 모델·규칙·유스케이스·리포지토리 인터페이스"]
    testing[":core:testing<br/>Fake, 빌더, 규칙 모음"]
  end
  app --> feature
  feature --> ui
  feature --> domain
  feature --> l10n
  feature --> audio
  app --> data
  data --> domain
  audio --> domain
  l10n --> domain
  testing --> domain
```

| 모듈 | 책임 | 허용 의존 | 금지 |
|---|---|---|---|
| `:core:domain` | 엔티티, 복습 규칙, 세션 계획, 유스케이스, 리포지토리 **인터페이스**, 오류 타입 | Kotlin stdlib, coroutines, `java.time` | `android.*`, Room, Compose, Hilt 애노테이션 |
| `:core:data` | Room DB·DAO, DataStore, 콘텐츠 팩 로드·검증·갱신, 리포지토리 구현 | domain, Android, Room, kotlinx.serialization, OkHttp | 기능 모듈, Compose |
| `:core:l10n` | `AppLanguage`, 로케일 해석·폴백 체인, 숫자·날짜 포매터, 카드 현지화 선택 | domain | UI, 문자열 리소스 직접 조작 외의 Android UI |
| `:core:audio` | 단일 ExoPlayer, 오디오 포커스, 재생 상태 Flow | domain, Media3 | 기능 모듈 |
| `:core:designsystem` | 색·타이포·형태 토큰, `HannunTheme`, 버튼·칩·카드·진행 바 | Compose | domain 규칙, data |
| `:feature:*` | 화면·ViewModel·Reducer | domain, designsystem, l10n, audio | `:core:data` 직접 참조, 다른 feature |
| `:app` | 조립(Hilt), 내비게이션, 앱 수준 설정 | 전부 | 비즈니스 로직 |

**검사**: Konsist(또는 ArchUnit) 규칙을 `:app` 단위 테스트로 상시 실행한다.

- `:core:domain`에서 `android.`·`androidx.` import 0건.
- `:feature:*`가 `:core:data`·다른 feature를 참조하면 실패.
- `ViewModel`은 `Dao`·`Context`를 생성자로 받지 않는다.
- 금지 API 문자열 검색(`System.currentTimeMillis`, `LocalDate.now()`, `Locale.getDefault()`, `Thread.sleep`, `GlobalScope`)은 `domain`·`feature`에서 0건.

### 2.2 패키지 구조 (경량 헥사고날)

안쪽 헥사곤은 `:core:domain`이다. **포트**(`..port`, 인터페이스만)를 통해서만 바깥과 통신하고, 어댑터(`:core:data` 등)가 포트를 구현한다. 의존 방향은 항상 안쪽을 향한다. 규칙은 `:architecture-tests`가 자동으로 강제한다.

```text
app.hannun
├─ core.domain
│  ├─ model        CardId, Card, Category, Progress, Session, RatingEvent, Rating…
│  ├─ rules        ReviewScheduler, SessionPlanner, SessionReducer(순수 상태 전이)
│  ├─ usecase      StartSession, RateCard, UndoRating, SkipCard, ResumeSession, ResetProgress… (인바운드)
│  ├─ port         LearningStore(트랜잭션 저장), ContentRepository, SettingsRepository, IdGenerator, AppDispatchers, Logger (아웃바운드 포트, interface만)
│  └─ error        DomainError sealed hierarchy
├─ core.data
│  ├─ db           HannunDatabase, entities, DAOs, migrations, converters
│  ├─ content      PackLoader, PackValidator, PackInstaller, ContentRepositoryImpl
│  ├─ settings     DataStore
│  └─ di
├─ feature.learn   LearnScreen, LearnViewModel, LearnState/Intent/Effect, gesture/, animation/, strip/
└─ …
```

### 2.3 단방향 데이터 흐름

```mermaid
sequenceDiagram
  participant UI as Compose UI
  participant VM as LearnViewModel
  participant RD as Reducer (순수)
  participant UC as UseCase
  participant DB as Repository / Room
  UI->>VM: Intent.Commit(direction)
  VM->>RD: reduce(state, intent)
  RD-->>VM: newState(Committing), effects
  VM->>UC: RateCard(sessionId, expectedCardId, rating)
  UC->>DB: 트랜잭션
  DB-->>UC: Outcome
  UC-->>VM: Result
  VM->>RD: reduce(state, Intent.RatingSaved(outcome))
  RD-->>VM: newState, effects
  VM-->>UI: StateFlow<LearnState>
```

- UI는 상태를 **읽기만** 한다. 상태 변경은 Intent를 통해서만 일어난다.
- Reducer는 `(State, Intent) -> Pair<State, List<Effect>>` 순수 함수다. 시간·I/O·난수를 직접 쓰지 않는다.
- 일회성 이벤트(토스트, 햅틱, 내비게이션)는 `Effect`로 `Channel(BUFFERED)`를 통해 전달하고, 상태에 넣지 않는다.

### 2.4 횡단 관심사

| 관심사 | 설계 |
|---|---|
| DI | **수동 조립 루트** `AppContainer`(ADR-17). `domain`은 생성자 주입만(애노테이션 없는 클래스), 어댑터 선택은 `:app`에서만 |
| 시간 | `Clock`(시스템 `ZoneId`), `Instant`는 이벤트 시각, `LocalDate`는 복습일 |
| ID | `IdGenerator { fun newId(): String }` — 운영은 UUIDv4, 테스트는 순차 Fake |
| 디스패처 | `AppDispatchers(io, default, main)` 주입. 테스트는 `StandardTestDispatcher` |
| 오류 | 예외를 UI까지 올리지 않는다. 경계에서 `DomainError`(sealed)로 변환 후 `Result` 반환 |
| 로깅 | `Logger` 인터페이스. 릴리스에서 카드 텍스트·사진 경로·세션 순서 로그 금지 |
| 쓰기 직렬화 | 진도·세션 쓰기는 리포지토리 내부 `Mutex` 하나로 직렬화. 테스트 DOM-/RAT- 동시성 케이스 대상 |

---

## 3. 도메인 설계

### 3.1 모델 (`:core:domain`)

```kotlin
@JvmInline value class CardId(val value: String)
@JvmInline value class SessionId(val value: String)
@JvmInline value class EventId(val value: String)

enum class Rating { AGAIN, GOT_IT }                 // 물리적 왼쪽 / 오른쪽
enum class Category { DAILY, TRANSPORT, SHOPPING, FOOD, SIGHTS }
sealed interface CategoryFilter {
    data object All : CategoryFilter
    data class Only(val category: Category) : CategoryFilter
}
enum class SessionMode { TODAY, REVIEW, PRACTICE }
enum class SessionStatus { ACTIVE, RESULT_PENDING, COMPLETED, ABANDONED, UNAVAILABLE }

data class Progress(
    val cardId: CardId,
    val consecutiveKnown: Int,     // >= 0
    val dueDate: LocalDate,
    val lastRating: Rating,
    val lastReviewedAt: Instant,
)

data class Session(
    val id: SessionId,
    val packVersion: String,
    val mode: SessionMode,
    val filter: CategoryFilter,
    val orderedCardIds: List<CardId>,      // 불변
    val skippedCardIds: Set<CardId>,
    val status: SessionStatus,
    val startedAt: Instant,
    val completedAt: Instant?,
)

data class RatingEvent(
    val id: EventId,
    val sessionId: SessionId,
    val cardId: CardId,
    val rating: Rating,
    val previous: Progress?,               // 평가 직전 진도(없으면 null = 첫 평가)
    val createdAt: Instant,
    val undoneAt: Instant?,
)
```

파생 값(저장하지 않고 계산한다 — 상태 중복이 버그의 주된 원인이다):

| 값 | 정의 |
|---|---|
| `validEvents` | `undoneAt == null`인 이벤트 |
| `ratedIds` | `validEvents.map { cardId }` |
| `cursorCard` | `orderedCardIds` 중 `ratedIds`와 `skippedCardIds`에 모두 없는 첫 카드 |
| `plannedCount` | `orderedCardIds.size − skippedCardIds.size` |
| `completedCount` | `validEvents.size` |
| `gotItCount` / `againCount` | `validEvents`의 평가별 개수 |

### 3.2 복습 규칙 — `ReviewScheduler` (순수)

```kotlin
object ReviewScheduler {
    private val GOT_IT_DAYS = intArrayOf(3, 7, 14, 30)

    fun next(previous: Progress?, rating: Rating, today: LocalDate, now: Instant, cardId: CardId): Progress {
        val known = if (rating == Rating.GOT_IT) (previous?.consecutiveKnown ?: 0) + 1 else 0
        val days = if (rating == Rating.AGAIN) 1 else GOT_IT_DAYS[minOf(known - 1, GOT_IT_DAYS.lastIndex)]
        return Progress(cardId, known, today.plusDays(days.toLong()), rating, now)
    }
}
```

| 평가 | 직전 연속 | 새 연속 | 다음 복습 |
|---|---|---|---|
| AGAIN | 임의 | 0 | +1일 |
| GOT_IT | 0 | 1 | +3일 |
| GOT_IT | 1 | 2 | +7일 |
| GOT_IT | 2 | 3 | +14일 |
| GOT_IT | ≥3 | +1 | +30일 (이후 계속 +30, 연속 횟수는 계속 증가) |

HTML(`domain.js`)과 동일 동작이다. `today`는 호출자가 `LocalDate.now(clock)`으로 만든다.

### 3.3 세션 계획 — `SessionPlanner` (순수)

```kotlin
class SessionPlanner(private val shuffler: Shuffler) {
    fun plan(
        mode: SessionMode,
        filter: CategoryFilter,
        today: LocalDate,
        cards: List<Card>,                 // 발행·활성 카드만 (철회·pending 제외는 호출자가 보장하되 여기서도 방어)
        progress: Map<CardId, Progress>,
        seed: Long,
        requestedIds: List<CardId>? = null,
        limit: Int = 10,
    ): List<CardId>
}
```

| 모드 | 후보 | 순서 |
|---|---|---|
| TODAY | 기한 도래(`dueDate <= today`) 복습 + 미학습 신규 | 복습: `dueDate` 오름차순, 동률은 `cardId` 사전순. 신규: `seed` 셔플. 복습 → 신규 순으로 이어 붙임 |
| REVIEW | 기한 도래 복습만 | 위 복습 순서 |
| PRACTICE | 필터 범위 전체 | `requestedIds`가 있으면 그 순서에서 중복 제거·필터·존재 검증 후 사용, 없으면 필터 내 정의 순서 |

규칙: 필터 범위 밖 카드 제외 · 중복 없음 · 최대 `limit` · 결과 0장이면 **빈 리스트**(호출자가 세션 생성을 거부).

### 3.4 세션 상태 기계

```mermaid
stateDiagram-v2
  [*] --> ACTIVE: StartSession(계획 ≥ 1장)
  ACTIVE --> ACTIVE: Rate(마지막 아님) / Undo / Skip(남은 카드 있음)
  ACTIVE --> RESULT_PENDING: Rate(마지막) / Skip(마지막이고 평가 ≥ 1)
  ACTIVE --> UNAVAILABLE: Skip(마지막이고 평가 = 0)
  RESULT_PENDING --> ACTIVE: Undo
  RESULT_PENDING --> COMPLETED: 홈·다음 세션 이동 / 앱 재시작 정리
  ACTIVE --> ABANDONED: 새 세션 시작(Start new)
  COMPLETED --> [*]
  ABANDONED --> [*]
  UNAVAILABLE --> [*]
```

- 동시에 `ACTIVE` 또는 `RESULT_PENDING`인 세션은 **최대 1개**.
- `COMPLETED`·`ABANDONED`·`UNAVAILABLE`에서 Undo는 항상 거부된다.
- `RESULT_PENDING`에서 앱이 종료되면 다음 실행 시 `COMPLETED`로 정리하며 Undo를 제공하지 않는다.

### 3.5 불변식 (property-based 테스트 대상)

| ID | 불변식 |
|---|---|
| I1 | `completedCount == validEvents.size`, 결과 화면의 Got it + Again 합과 같다 |
| I2 | 한 세션에서 한 카드의 `validEvent`는 최대 1개 |
| I3 | `rate` 직후 `dueDate >= today + 1` |
| I4 | `undo(rate(s))`는 진도·커서·집계를 `s`와 **동일하게** 복원한다(최초 평가였다면 진도 행도 없음) |
| I5 | AGAIN 이후 `consecutiveKnown == 0` |
| I6 | 같은 카드에 GOT_IT을 연속으로 평가하면 `dueDate`는 단조 비감소 |
| I7 | `status == ACTIVE`이면 `cursorCard != null` |
| I8 | 활성(ACTIVE∪RESULT_PENDING) 세션 수 ≤ 1 |
| I9 | `skippedCardIds ⊆ orderedCardIds`이고 평가된 카드와 겹치지 않는다 |

### 3.6 유스케이스 시그니처

```kotlin
interface LearningRepository {
    suspend fun activeSession(): Session?
    suspend fun createSession(plan: NewSession): Session                  // 기존 활성 세션이 있으면 호출자가 abandon 후 호출
    suspend fun applyRating(cmd: ApplyRating): Result<RatingOutcome, RateError>   // 단일 트랜잭션
    suspend fun undoLastRating(sessionId: SessionId, now: Instant): Result<UndoOutcome, UndoError>
    suspend fun skip(sessionId: SessionId, cardId: CardId): Result<SkipOutcome, SkipError>
    suspend fun finalizeSession(sessionId: SessionId, now: Instant)
    suspend fun abandonSession(sessionId: SessionId)
    suspend fun resetProgress(): Result<Unit, StorageError>
    fun observeProgress(): Flow<Map<CardId, Progress>>
}

data class ApplyRating(
    val sessionId: SessionId,
    val expectedCardId: CardId,   // UI가 보고 있던 카드. 불일치 시 쓰기 거부(경합·화면 불일치 방어)
    val rating: Rating,
    val eventId: EventId,         // 멱등성 키
    val today: LocalDate,
    val now: Instant,
)

sealed interface RateError {
    data object SessionNotActive : RateError
    data class CardMismatch(val actual: CardId?) : RateError
    data object StorageFailure : RateError
}
```

---

## 4. 데이터 설계

### 4.1 Room 스키마

```sql
CREATE TABLE card_progress (
  card_id TEXT PRIMARY KEY NOT NULL,
  consecutive_known INTEGER NOT NULL,
  due_date TEXT NOT NULL,                 -- ISO yyyy-MM-dd
  last_rating TEXT NOT NULL,              -- AGAIN | GOT_IT
  last_reviewed_at INTEGER NOT NULL       -- epoch millis
);

CREATE TABLE session (
  session_id TEXT PRIMARY KEY NOT NULL,
  pack_version TEXT NOT NULL,
  mode TEXT NOT NULL,
  category_filter TEXT NOT NULL,          -- ALL | DAILY | …
  ordered_card_ids TEXT NOT NULL,         -- JSON 배열
  skipped_card_ids TEXT NOT NULL,         -- JSON 배열
  status TEXT NOT NULL,
  started_at INTEGER NOT NULL,
  completed_at INTEGER
);

CREATE TABLE rating_event (
  event_id TEXT PRIMARY KEY NOT NULL,
  session_id TEXT NOT NULL REFERENCES session(session_id) ON DELETE CASCADE,
  card_id TEXT NOT NULL,
  rating TEXT NOT NULL,
  prev_consecutive_known INTEGER,         -- 첫 평가면 4개 prev_* 모두 NULL
  prev_due_date TEXT,
  prev_last_rating TEXT,
  prev_last_reviewed_at INTEGER,
  created_at INTEGER NOT NULL,
  undone_at INTEGER
);
-- 한 세션·한 카드의 유효 평가는 1개 (Room @Index는 WHERE 미지원 → RoomDatabase.Callback.onCreate/onOpen에서 생성)
CREATE UNIQUE INDEX ux_rating_active ON rating_event(session_id, card_id) WHERE undone_at IS NULL;
CREATE INDEX ix_rating_session ON rating_event(session_id, created_at);
```

- 날짜는 **TEXT ISO-8601**로 저장한다(시간대 변환 오류 방지). 이벤트 시각만 epoch millis.
- 스키마는 `exportSchema = true`로 `schemas/`에 JSON 보관, 모든 버전 간 마이그레이션 테스트(`MigrationTestHelper`)를 둔다.
- 마이그레이션 실패 시 **진도를 조용히 지우지 않는다**. 오류 화면(S00 DB 실패)에서 Retry·문의만 제공한다(`fallbackToDestructiveMigration` **금지**).

### 4.2 평가 트랜잭션 (의사코드)

```kotlin
@Transaction
suspend fun applyRating(cmd: ApplyRating): Result<RatingOutcome, RateError> {
    eventDao.find(cmd.eventId)?.let { return Ok(outcomeFrom(it)) }          // 멱등: 이미 처리됨
    val session = sessionDao.get(cmd.sessionId) ?: return Err(SessionNotActive)
    if (session.status != ACTIVE) return Err(SessionNotActive)
    val cursor = cursorOf(session)                                           // 파생 값 계산
    if (cursor != cmd.expectedCardId) return Err(CardMismatch(cursor))
    val previous = progressDao.get(cursor)
    val next = ReviewScheduler.next(previous, cmd.rating, cmd.today, cmd.now, cursor)
    eventDao.insert(RatingEventEntity(cmd.eventId, …, previous))
    progressDao.upsert(next)
    val remaining = remainingAfter(session, cursor)
    sessionDao.updateStatus(session.id, if (remaining == 0) RESULT_PENDING else ACTIVE)
    return Ok(RatingOutcome(next, cursorAfter, remaining, counts))
}
```

- 어느 단계에서든 예외가 발생하면 전체 롤백된다. 진도·이벤트·세션 상태는 **함께** 바뀌거나 함께 안 바뀐다.
- 성공 응답 전에는 어떤 UI 확정(다음 카드, 답 띠, 진행 바 증가)도 하지 않는다.

### 4.3 설정 (DataStore)

| 키 | 타입 | 기본 |
|---|---|---|
| `onboarding_step` | Int | 0 |
| `onboarded` | Boolean | false |
| `selected_category` | String | `ALL` |
| `app_language` | String? | null → 시스템 매칭 |
| `analytics_consent` | Boolean | false |

### 4.4 콘텐츠 팩

```text
content/{packVersion}/
├─ manifest.json        schema_version, pack_version, locales[], min_app_version, files{path→sha256,size}, withdrawn[]
├─ cards.json           카드 배열(8장 스키마, 부록 B)
├─ images/{cardId}.webp 4:3, 장변 1440px 이하
└─ audio/{cardId}.ogg   한국어 발음(로케일 무관)
```

위치: 기본 팩 `assets/content/base/`, 갱신 팩 `filesDir/packs/{version}/`. 활성 팩 포인터는 `filesDir/packs/active`(원자적 교체).

**갱신 조회 프로토콜(Phase 16)**: 배포자가 설정한 HTTPS 주소에서 최대 64 KiB의 UTF-8 JSON을 GET한다. 필수 필드는 `pack_version`(불투명 문자열), `schema_version`(정수), `min_app_version`(정수), `archive_url`(인증 정보·fragment 없는 HTTPS 주소), `size`(ZIP 바이트 수), `sha256`(소문자 64자리)이다. 조회는 10초, 다운로드는 5분 제한이며 HTTP 리다이렉트는 거절한다. ZIP의 실제 manifest 버전·스키마·앱 호환성도 별도로 다시 검증한다. API 키·쿠키·학습 기록은 사용하지 않는다. 현재 실제 배포 주소는 미설정이며 수동 확인은 이용 불가 안내, 정기 작업은 예약하지 않는다. 배포자는 주소·파일을 준비한 뒤 `AppContainer.contentUpdateEndpoint`에 연결한다.

**로드·검증 파이프라인** (`PackValidator`, 빌드 시 Gradle 태스크 `verifyContent`와 런타임이 **같은 코드**를 사용한다):

| 단계 | 검사 | 실패 시 |
|---|---|---|
| 1 | `manifest.json` 파싱, `schema_version` 지원, `min_app_version <= 앱` | 팩 거부, 기존 유지 |
| 2 | `files`의 모든 항목 존재·크기·SHA-256 | 거부 |
| 3 | zip 항목 경로 정규화, 상위 경로(`..`)·절대경로·심볼릭 거부, 항목당·전체 크기 상한 | 거부 |
| 4 | `cards.json` 스키마·필수 필드·ID 중복·`focus` 범위(0..1, w·h > 0, x+w ≤ 1, y+h ≤ 1) | 거부 |
| 5 | 카드별 `image`·`audio` 파일 존재 | 해당 팩 거부 |
| 6 | 로케일 커버리지: `manifest.locales`의 각 로케일에 대해 발행 카드의 `l10n` 필수 필드 존재 | 개발·CI: 실패, 런타임: 영어 폴백 + 이벤트 |
| 7 | 임시 디렉터리에 완성 후 `active` 포인터 원자적 교체 | 교체 전 실패하면 임시 삭제 |

---

## 5. 다국어(i18n·l10n) 설계

> 목표: **영어·일본어 동시 출시, 코드 변경 없이 언어 추가**, 그리고 **그 언어 사용자가 자연스럽게 이해하는 표현**.

### 5.1 세 층의 현지화

| 층 | 대상 | 저장 위치 | 담당 |
|---|---|---|---|
| UI 문구 | 버튼·안내·오류·토스트·다이얼로그 | `res/values*/strings.xml` | 번역가 |
| 카드 콘텐츠 | 뜻·상황 설명·예문 번역·사진 설명·문화 메모 | `cards.json`의 `l10n.{locale}` | 콘텐츠 편집자 + 원어민 검수 |
| 서식 | 숫자·날짜·복수형·단위 | 플랫폼 ICU (`Locale` 기반) | 코드 |

**변하지 않는 것**: 간판 원문(한국어), 사진, 발음 음성, 학습 규칙, 제스처 방향.

### 5.2 로케일 해석

```kotlin
enum class AppLanguage(val tag: String) { EN("en"), JA("ja") }   // 추가 시 항목만 늘린다

object LocaleResolver {
    // 입력: 사용자 설정(없을 수 있음), 시스템 로케일 목록. 출력: 지원 언어 1개.
    fun resolve(userChoice: AppLanguage?, systemLocales: List<Locale>): AppLanguage
}
```

| 입력 | 결과 |
|---|---|
| 사용자 선택 있음 | 선택값 |
| 시스템 `ja-JP`, `ja` | `JA` |
| 시스템 `en-US`, `en-GB`, `en-AU` | `EN` (지역 변형 오버라이드는 5.5) |
| 시스템 `ko-KR` | `EN` (MVP에서 한국어 UI 없음) |
| 시스템 `fr`, `zh-Hans`, `ar` | `EN` |
| 시스템 `[fr, ja]` | `JA` (우선순위 목록 중 첫 지원 언어) |
| 빈 목록 | `EN` |

- **Android 13+**: 시스템 앱별 언어 설정과 연동한다(`locales_config.xml`, `android:localeConfig`). **Android 12 이하**: `AppCompatDelegate.setApplicationLocales`와 `AppLocalesMetadataHolderService`로 호환 저장한다.
- 앱 내 언어 변경은 즉시 반영한다. Activity 재생성 후에도 **세션·카드·진행 위치가 유지**되어야 한다(상태는 DB가 원본, `SavedStateHandle`에는 `sessionId`만 보관).

### 5.3 UI 문구 규칙 (strings.xml)

| 규칙 | 내용 |
|---|---|
| 문장 단위 | 문장을 조각으로 나누어 코드에서 이어 붙이지 **않는다**. 어순이 다르다 |
| 위치 인수 | `%1$d`, `%2$s`만 사용(순서 변경 가능). `%d` 단독 금지 |
| 복수형 | 개수가 들어가는 문구는 `<plurals>`. 영어는 `one/other`, 일본어는 `other`만 필요 — 로케일별 필요한 CLDR 범주를 검사한다 |
| 약어 금지 | 번역가가 문맥을 잃는 약어·은어 금지 |
| 번역 주석 | 모든 키에 `<!-- 위치 / 의도 / 글자 수 예산 / 제약 -->` |
| 길이 예산 | 버튼 라벨 영어 기준 ≤ 14자(`Practice missed signs`는 두 줄 허용), 일본어는 ≤ 12자 목표. 초과는 검토 대상 |
| 키 이름 | `screen_element_purpose` — 예: `learn_swipe_hint_unsure` |
| 하드코딩 금지 | Compose `Text("…")`·`contentDescription = "…"` 리터럴은 Lint 에러 |
| 접근성 문구 | UI 문구와 같은 규칙으로 리소스화하며 정답을 노출하지 않는다 |
| 이모지·기호 | 의미를 전달하는 아이콘은 `contentDescription`/라벨을 별도 제공 |

**디버그 빌드**에서는 `pseudoLocalesEnabled = true`로 `en-XA`(악센트·길이 확장), `ar-XB`(RTL)를 켜서 잘림·미번역·방향 문제를 시각적으로 확인한다.

### 5.4 카드 콘텐츠 현지화 스키마

```json
{
  "id": "restroom",
  "revision": 3,
  "category": "DAILY",
  "korean_text": "화장실",
  "image": "images/restroom.webp",
  "audio": "audio/restroom.ogg",
  "focus": [0.12, 0.34, 0.76, 0.30],
  "brief": {
    "intent": "공공장소의 화장실 안내 표지",
    "situation": "역·백화점·식당에서 화장실을 찾을 때",
    "action": "표지 방향을 따라 이동하거나 길을 묻는다",
    "pitfalls": ["‘화장’을 ‘메이크업’으로만 오해하기 쉬움"]
  },
  "l10n": {
    "en": {
      "meaning": "Restroom",
      "context": "Follow this sign when you need a toilet.",
      "phrase": { "ko": "화장실 어디예요?", "text": "Where is the restroom?" },
      "alt": "Korean lettering on a directional sign in a public corridor.",
      "note": null,
      "status": "published", "reviewed_by": "reviewer-en-01", "reviewed_at": "2026-10-10"
    },
    "ja": {
      "meaning": "トイレ",
      "context": "トイレの案内です。駅やデパート、飲食店など、どこでもこの表示が使われます。漢字では「化粧室」と書きます。",
      "phrase": { "ko": "화장실 어디예요?", "text": "トイレはどこですか？" },
      "alt": "公共の通路にある、方向を示す案内板。ハングルの文字が書かれている。",
      "note": "日本のデパートで見かける「化粧室」と同じ言葉です。",
      "reading": "ファジャンシル",
      "status": "published", "reviewed_by": "reviewer-ja-01", "reviewed_at": "2026-10-10"
    }
  }
}
```

| 필드 | 규칙 |
|---|---|
| `brief` | 번역 입력의 **원본**. 로케일별 번역은 `korean_text`와 `brief`에서 직접 작성한다(영어에서 중역 금지). 앱 배포 파일에는 포함하지 않는다(빌드 시 제거) |
| `l10n.{locale}.meaning` | 짧은 뜻. 그 언어에서 **가장 흔히 쓰는 말**(예: 일본어 `コンビニ`) |
| `context` | 최대 2문장. 여행자가 취할 행동 중심 |
| `phrase.ko` | 한국어 예문(로케일 무관), `phrase.text`는 그 언어의 자연스러운 의미(직역 아님) |
| `alt` | 정답(뜻)을 노출하지 않는 사진 설명 |
| `note` | 문화·언어 메모(선택). 예: 일본어 사용자에게 도움이 되는 한자 동원어 |
| `reading` | 발음 보조 표기(선택). 일본어 가타카나. 기능 플래그 `show_reading`(기본: ja ON, en OFF) |
| `status` | `draft` → `reviewed` → `published`. **`published`만 사용자에게 노출** |

**선택 규칙** (`CardLocalizer`): `l10n[locale]`이 `published`면 사용. 아니면 폴백 체인(`ja → en`)의 다음 로케일을 필드 단위가 아니라 **카드 단위**로 선택한다(일본어 뜻에 영어 설명이 섞이는 상태를 피한다). 폴백이 발생하면 `l10n_fallback(card_id, locale)` 이벤트를 남기고 릴리스 게이트에서 0건이어야 한다.

### 5.5 번역 정책 — “직역 금지”의 구체화

**공통 원칙**

1. 원문 문장을 단어 대응으로 옮기지 않는다. **그 상황에서 그 나라 사람이 실제로 쓰는 말**로 다시 쓴다.
2. 한국어 원문 + 카드 `brief`에서 직접 작성한다. 영어 문구를 일본어로 옮기지 않는다.
3. 사용자의 **행동**(어디로 가서 무엇을 말하는지)이 먼저 전달되어야 한다.
4. 생활 개념이 다르면 설명을 보탠다(예: 교통카드 충전, 지하철 출구 번호).
5. 번역 불가한 고유 개념은 한국어를 유지하고 짧게 풀어 쓴다(예: `치맥`).
6. 문장 길이는 한 화면에서 두 줄 안팎. 장문은 `note`로 분리.

**일본어 스타일 가이드**

| 항목 | 규칙 |
|---|---|
| 문체 | 「です・ます」체. 안내는 부드럽게(`〜してみましょう`), 버튼은 간결한 체언·동사 원형(`もう一度`, `わかった`) |
| 2인칭 | 「あなた」를 쓰지 않는다. 주어 생략이 자연스럽다 |
| 표기 | 한자·가나 균형은 N4 학습자와 일반 독자 기준. 외래어는 가타카나(`スワイプ`, `オフライン`). 한국어 고유명사는 원문 병기 가능 |
| 수 세기 | 카드·간판의 개수는 `枚`로 통일 |
| 한자 동원어 | 한국어 한자어가 일본어와 같은 한자로 쓰이는 경우 `note`로 안내(`出口`↔`출구`, `入口`↔`입구`, `薬局`↔`약국`, `化粧室`↔`화장실`, `地下鉄`↔`지하철`) — 일본어 학습자의 강점을 활용한다 |
| 읽기 보조 | 한글 간판 아래 가타카나 읽기(`reading`)를 제공할 수 있다(일본의 한국어 학습서 관례). 정확한 한국어 발음의 대용이 아니라 **보조**임을 설정 설명에 밝힌다 |
| 장음·표기 | `ー` 사용 일관, 반각 카타카나 금지 |
| 글자 간격 | 일본어 텍스트에는 영어용 음수 자간(HTML의 `-0.03em`)을 적용하지 않는다 |
| 금지 | 영어 어순 그대로의 문장, 「〜することができます」의 남발, 「あなたの」, 한자어 직역(예: `回想カード`) |

**영어 지역 변형**: 기본 `en`은 미국식 중립. `en-GB` 오버라이드 파일(`values-en-rGB`, 카드 `l10n.en-GB`)을 허용한다. 예: `Restroom`→`Toilet`, `Takeout`→`Takeaway`, `Subway`→`Underground/Metro`(서울은 `Subway` 공식 영문). 오버라이드는 **차이 나는 키만** 정의하고 나머지는 `en`으로 폴백한다.

**직역 vs 현지화 예시**

| 원문(영어 UI) | 직역(금지) | 현지화(채택) | 이유 |
|---|---|---|---|
| Got it | 得た / 了解 | **わかった** | 학습 자기평가에서 자연스러운 구어 |
| Again | もう一度（可）/ 再び | **もう一度** | Anki 등 일본 학습 앱에서 통용 |
| Swipe right if you know it, left if not — the meaning pops up either way. | 知っていれば右にスワイプ、そうでなければ左に。意味はどちらでもポップアップします。 | **知っていたら右へ、自信がなければ左へ。どちらでも意味が出ます。** | 「ポップアップ」·「そうでなければ」 제거, 말하듯 |
| Save and leave? | 保存して去りますか？ | **ここまでを保存して終了しますか？** | 「去る」는 부자연 |
| Progress is stored on this device… | 進行状況はこのデバイスに保存されます… | **学習記録はこの端末に保存されます。アプリを削除したり機種変更したりすると消えることがあります。** | 「端末」「機種変更」는 일본 사용자의 일상어 |
| Takeout / to go | テイクアウト（가능하나 단독 부족） | **持ち帰り（テイクアウト）** | 두 표현을 병기해 일상어와 외래어를 모두 연결 |
| Convenience store | 便利店 | **コンビニ** | 일본어에서 `便利店`은 부자연 |
| Checkout | チェックアウト | **レジ（会計）** | 슈퍼·편의점의 계산대는 `レジ`. `チェックアウト`는 호텔 용어 |

### 5.6 용어집 (Glossary) — 코드 검사 대상

`l10n/glossary.yaml`에 언어별 고정 용어를 정의하고, UI 문구·카드 콘텐츠에서 **일관 사용**을 CI가 검사한다.

| 개념 | en | ja |
|---|---|---|
| Sign (간판) | sign | 看板 |
| Card | card | カード |
| Again (평가) | Again | もう一度 |
| Got it (평가) | Got it | わかった |
| Review | review | 復習 |
| Session | session | 学習（セッション表記は避ける） |
| Practice | practice | 練習 |
| Progress | progress | 学習記録 |
| Offline | offline | オフライン |
| Pronunciation | pronunciation | 発音 |
| Report a problem | Report a problem | 内容の誤りを報告 |
| Useful phrase | Use it out there | 現地で使える一言 |

### 5.7 UI 문구 대조 (일부) — 번역 입력 샘플

| 키(예) | en | ja |
|---|---|---|
| `onboarding_welcome_title` | A little Korean for the road. | 旅先で使える、ちょっとした韓国語。 |
| `home_tagline` | Find your way. | 読めれば、迷わない。 |
| `home_start` | Start learning | はじめる |
| `learn_question_hint` | What does it mean? Swipe to check | どんな意味？スワイプで確認 |
| `learn_not_sure` | Again | もう一度 |
| `learn_know` | Got it | わかった |
| `learn_nudge` | Unsure? Swipe left for Again. Know it? Swipe right for Got it. The meaning appears either way. | 迷ったら左の「もう一度」、わかれば右の「わかった」へ。どちらでも意味が表示されます。 |
| `rating_again` / `rating_got_it` | Again / Got it | もう一度 / わかった |
| `result_title` | Look out for these signs. | 学んだ看板を、街で探してみよう。 |
| `result_revisit` (plural) | %1$d sign to revisit tomorrow. / %1$d signs to revisit tomorrow. | 明日もう一度見る看板：%1$d枚 |
| `leave_title` | Save and leave? | ここまでを保存して終了しますか？ |
| `report_title` | Report a problem | 内容の誤りを報告 |
| `report_copy_title` (지원 주소 미설정 시) | Problem details | 問題の情報 |
| `offline_label` | Photos and audio saved on this device | 写真と音声は端末に保存済み。オフラインでも使えます。 |

### 5.8 활성 10장 일본어 초안 (검수 전)

| 간판 | en | ja 뜻 | ja 상황 설명 | 예문 번역(ja) |
|---|---|---|---|---|
| 화장실 | Restroom | トイレ | 駅・デパート・飲食店など、どこでもこの表示。漢字では「化粧室」。 | トイレはどこですか？ |
| 출구 | Exit | 出口 | 駅や建物から出るときは、この矢印の方向へ。地下鉄の出口は番号（例：2番出口）で呼ばれます。 | 出口はどこですか？ |
| 편의점 | Convenience store | コンビニ | 飲み物やお菓子のほか、交通カードのチャージもできます。24時間営業が多いです。 | コンビニはどこですか？ |
| 약국 | Pharmacy | 薬局 | 薬を買えるお店。緑の十字が目印です。 | 薬局はどこですか？ |
| 입구 | Entrance | 入口 | 建物や施設の入口。「出口（출구）」の反対です。 | 入口はどこですか？ |
| 지하철 | Subway | 地下鉄 | ソウルの電車（地下鉄）の駅に出ている表示です。 | 地下鉄の駅はどこですか？ |
| 환승 | Transfer | 乗り換え | 別の路線に乗り換えるときの案内。矢印に従って進みます。 | ここで乗り換えますか？ |
| 계산대 | Checkout | レジ（会計） | お金を払う場所です。 | ここでお会計ですか？ |
| 포장 | Takeout / to go | 持ち帰り（テイクアウト） | 飲食店での「持ち帰り」。店内で食べるときは「매장」と言います。 | 持ち帰りでお願いします。 |
| 버스정류장 | Bus stop | バス停 | バスを待つ場所です。 | バス停はどこですか？ |

### 5.9 번역 워크플로와 품질 게이트

```mermaid
flowchart LR
  A[카드 브리프 작성] --> B[로케일별 트랜스크리에이션]
  B --> C[원어민 검수<br/>한국어 이해자 포함]
  C --> D[CI 검증]
  D -->|통과| E[published]
  D -->|실패| B
```

| 게이트 | 자동 검사(CI `verifyLocalization`) |
|---|---|
| 키 동등성 | 모든 로케일이 동일한 문자열 키 집합을 가진다(`translatable=false` 제외) |
| 플레이스홀더 | 키별 `%1$d`·`%2$s`의 종류·개수가 로케일 간 동일 |
| 복수형 | 로케일별 필요한 CLDR 범주가 모두 존재(en: one·other, ja: other) |
| 미번역 | 영어 문자열과 **완전히 동일한** 일본어 문자열은 허용 목록에 있어야 한다(`hannun.` 등) |
| 용어집 | 용어집의 고정 용어를 다른 표기로 쓰면 경고→에러 |
| 금지 패턴 | 로케일별 정규식 목록(예: ja의 `あなた`, 반각 가타카나, 전각·반각 문장부호 혼용) |
| 길이 | 영어 대비 ja 문자열 길이비·버튼 예산 초과 경고 |
| 카드 | `published` 카드는 `manifest.locales` 모든 로케일에 `published` 존재, `reviewed_by`·`reviewed_at` 존재 |
| 스크린샷 | Roborazzi로 `en`·`ja`·`en-XA`·`ar-XB`·글꼴 배율 1.0/1.3/2.0 조합 주요 화면 스냅샷, 텍스트 잘림 검사 |

사람이 하는 검수는 자동화로 대체하지 않는다. `published` 전환은 검수자 서명(메타데이터) 없이 불가하다.

### 5.10 서식과 텍스트 렌더링

| 항목 | 규칙 |
|---|---|
| 숫자·날짜 | `NumberFormat`/`DateTimeFormatter.ofLocalizedDate(...)`에 **현재 앱 로케일**을 명시. 문자열 연결로 서식 만들지 않는다 |
| 텍스트 로케일 힌트 | 일본어 UI 텍스트에는 `TextStyle(localeList = LocaleList("ja"))`를 적용해 CJK 통합 한자의 일본식 자형을 선택한다. 한국어 간판 텍스트는 `ko`를 지정한다 |
| 글꼴 | 라틴: Plus Jakarta Sans(번들). 한글: Pretendard(번들, 서브셋). 일본어: 시스템 CJK 폴백(Noto Sans CJK JP) — 번들하지 않는다(용량). 한국어 카드 텍스트는 번들 폰트를 명시해 기기별 자형 차이를 막는다 |
| 행 높이 | 일본어 본문 `lineHeight ≥ 1.6`. 영어용 음수 `letterSpacing`은 `ja`에서 0으로 재정의 |
| 줄바꿈 | 일본어는 단어 경계가 없다. `LineBreak.Paragraph`/`Heading` 전략을 지정하고 `wordBreak=Phrase`를 사용한다. 버튼 라벨의 임의 줄바꿈 금지 |
| 접근성 낭독 | 한국어 텍스트는 `LocaleSpan(ko)`/`SpanStyle(localeList)`로 감싸 TalkBack이 한국어 음성으로 읽게 한다. UI 문구는 앱 로케일로 읽는다. 실기기 검증(L10N-30) |
| 물리적 방향 | 스와이프·스탬프·칩 위치는 `LayoutDirection`과 무관하게 물리적 왼쪽=Again/오른쪽=Got it. 화살표 아이콘은 `autoMirrored=false` |

### 5.11 언어 추가 절차 (코드 변경 최소화)

1. `AppLanguage`에 항목 추가, `locales_config.xml`·`res/values-xx` 생성.
2. 용어집·스타일 가이드(`l10n/style/xx.md`) 작성.
3. 모든 활성 카드의 `l10n.xx` 작성·검수(`brief` 기반).
4. 스크립트·폰트: 새 문자 체계라면 글꼴 폴백과 줄바꿈 전략 확인(태국어, 아랍어 등).
5. RTL이면 `ar-XB` 스냅샷과 ADR-09(물리적 방향 고정) 재확인.
6. CI의 `verifyLocalization`이 통과하면 출시 후보.

**원칙**: 새 언어 추가 PR에 **Kotlin 로직 변경이 없어야 한다**(Enum 항목·리소스·콘텐츠만). 로직 변경이 필요하면 설계 결함으로 간주하고 ADR을 작성한다.

---

## 6. 화면·내비게이션·상태 모델

### 6.1 내비게이션

| 라우트 | 화면 | 인자 | ViewModel 범위 |
|---|---|---|---|
| `onboarding` | S01~S03 | — | 라우트 |
| `home` | S10 | — | 라우트 |
| `learn/{sessionId}` | S20 (+ S22 확대 오버레이, S23·S24·S25·S26 다이얼로그) | sessionId | **라우트** — 확대·다이얼로그를 열어도 상태 유지 |
| `result/{sessionId}` | S30 | sessionId | 라우트 |
| `settings` / `privacy` | S40 / S42 | — | 라우트 |

- 시작 목적지는 `StartupViewModel`이 DB·설정을 확인해 `onboarding` 또는 `home`을 결정한다(S00). **미완료 세션이 있어도 학습으로 곧바로 진입하지 않는다**(홈 Resume 카드 경유).
- 뒤로가기 우선순위: **열린 다이얼로그/시트 → 확대 오버레이 → (학습) 나가기 확인 → 이전 화면**. `Committing` 단계에서는 뒤로를 소비하고 무시한다(저장 중 중단 방지).
- 예측형 뒤로가기: `android:enableOnBackInvokedCallback="true"`. 학습 화면은 `BackHandler`로 직접 처리한다.

### 6.2 화면별 상태·의도 요약

| 화면 | State 핵심 필드 | 주요 Intent | 규칙 출처 |
|---|---|---|---|
| Home | `category`, `todayCount=min(10,…)`, `reviewDue`, `explored/total`, `resume?`, `cover(kind)` | SelectCategory, Start(mode), Resume, OpenSettings | SCREEN-SPEC 5 |
| Onboarding | `step(0..2)` | Next, Back, Skip, Finish | SCREEN-SPEC 4 |
| Learn | `LearnState`(7.1) | `LearnIntent`(7.1) | 7.2 전이표 |
| Result | `gotIt`, `again`, `skipped`, `canNext`, `mode`, `undoAllowed` | PracticeMissed, NextSession, Home, Undo | PRD 5·SCREEN-SPEC 8 |
| Settings | `language`, `packVersion`, `updateState`, `analytics?` | SetLanguage, Reset(confirm), CheckUpdate | PRD 6 FR-15~17 |

### 6.3 홈 요약 계산 (`GetHomeSummary`)

| 값 | 계산 |
|---|---|
| `todayCount` | `min(10, planner.plan(TODAY, filter…).size)` — 범주 기준 |
| `reviewDue` | 선택 범주의 기한 도래 카드 수 |
| `explored / total` | 활성 팩 전체에서 진도가 있는 카드 수 / 활성 카드 수 (**범주 무관**) |
| `cover` | `todayCount>0 → START(today)`, 아니면 `PRACTICE`(전체 연습) |
| `resume` | 활성 세션이 있으면 `(index, total, category)` |

---

## 7. 인터랙션 구현 설계 (학습 화면)

### 7.1 상태·의도·효과

```kotlin
data class LearnState(
    val sessionId: SessionId,
    val position: Position,                 // index(0-based), total(skipped 제외), gotIt, again
    val front: CardUi?,                     // 맨 앞 카드 (null = 결과 이동 직전)
    val stack: List<CardUi>,                // 뒤 카드 0..2장 (깊이 1, 2)
    val phase: Phase,
    val strip: AnswerStrip?,
    val audio: AudioUi,
    val imageError: Boolean,
    val error: LearnError?,                 // 지속 표시 오류(저장 실패 등)
    val undoAvailable: Boolean,             // 마지막 평가가 이번 화면 진입 후 발생
    val motion: MotionMode,                 // FULL | REDUCED
) {
    sealed interface Phase {
        data object Idle : Phase
        data class Committing(val direction: Rating, val saved: Boolean, val flightDone: Boolean, val outcome: RatingOutcome?) : Phase
        data object Returning : Phase        // 저장 실패 후 카드 복귀 중
    }
}
data class AnswerStrip(val cardId: CardId, val rating: Rating, val token: Long)    // token: 교체·만료 식별
```

> 드래그 중 `dx`는 **상태에 넣지 않는다**(UI 로컬 `Animatable`). 상태는 의미 있는 전이(Idle/Committing/Returning)만 안다.

| Intent | 설명 |
|---|---|
| `CardTapped` | 탭(평가 없음) |
| `Commit(direction, source)` | 드래그 확정 / 버튼 / 키. `source ∈ {SWIPE, BUTTON, KEY}` |
| `SaveSucceeded(outcome)` · `SaveFailed(error)` | 저장 결과 |
| `FlightFinished` · `ReturnFinished` | 애니메이션 종료 통보 |
| `StripExpired(token)` | 답 띠 4초 타이머 |
| `StripPhraseClicked` · `StripListenClicked` · `ListenClicked` | 예문·발음 |
| `UndoClicked` · `UndoResult(…)` | 취소 |
| `ZoomClicked` · `ReportClicked` · `LeaveClicked` | 부가 화면 |
| `ImageFailed` · `RetryImage` · `SkipCard` | 이미지 오류 |
| `AudioEvent(…)` | 플레이어 상태 |
| `Backgrounded` · `MotionChanged(mode)` | 수명주기·시스템 설정 |

| Effect | 설명 |
|---|---|
| `Nudge` | 카드 흔들기(UI 애니메이션) |
| `ShowToast(res)` | 안내 토스트 |
| `Haptic(kind)` | 햅틱 |
| `NavigateToResult` | 결과 이동 |
| `OpenPhraseDialog(cardId)` | 예문 다이얼로그 |
| `StopAudio` | 음성 정지 |

### 7.2 Reducer 전이표 (구현·테스트의 단일 기준)

| 현재 Phase | Intent | 조건 | 다음 상태 / 효과 |
|---|---|---|---|
| Idle | `CardTapped` | — | 상태 불변 / `Nudge`, `ShowToast(learn_nudge)` — **평가·정답 공개 없음** |
| Idle | `Commit(d, s)` | `front != null`, `!imageError` | `Committing(d, saved=false, flightDone=false)` / 저장 시작, 비행 시작, 오디오 정지, `Haptic(commit)` |
| Idle | `Commit` | `imageError` | 무시(버튼은 비활성) |
| Committing | `Commit` | — | **무시**(중복 방지) |
| Committing | `CardTapped` | — | 무시 |
| Committing | `SaveSucceeded(o)` | `flightDone` | → `advance(o)` |
| Committing | `SaveSucceeded(o)` | `!flightDone` | `saved=true`, `outcome=o` (배리어 대기) |
| Committing | `FlightFinished` | `saved` | → `advance(outcome)` |
| Committing | `FlightFinished` | `!saved` | `flightDone=true` |
| Committing | `SaveFailed(e)` | — | `Returning`, `error=e` / 카드 복귀 애니메이션 |
| Returning | `ReturnFinished` | — | `Idle` (에러 배너 유지) |
| Idle | `UndoClicked` | `undoAvailable` | 저장 호출 / 성공 시 `strip=null`, 카드 복원 |
| any | `StripExpired(t)` | `strip.token == t` | `strip=null` |
| any | `StripExpired(t)` | 토큰 불일치 | 무시 |
| any | `Backgrounded` | — | 오디오 정지 / 타이머는 유지(복귀 시 만료되었으면 즉시 제거) |
| any | `ImageFailed` | — | `imageError=true` |

`advance(outcome)`:
1. `position` 갱신(`gotIt`/`again`/`index+1`)
2. `strip = AnswerStrip(previousFront.id, direction, token = newToken())`
3. 남은 카드가 있으면 `front = stack[0]`, `stack`을 한 칸 당기고 다음 카드 프리로드 요청 / 없으면 `NavigateToResult`(마지막 답은 토스트 `"{korean} · {meaning}"`)
4. `Phase = Idle`, `error = null`, `undoAvailable = true`
5. 타이머 시작(`StripExpired(token)` 4000ms 후)

### 7.3 제스처 상태 기계 (UI 레이어, 순수 로직 클래스로 분리)

`CardGestureStateMachine`은 Compose를 모르고 **포인터 샘플 → 출력 이벤트**만 계산한다. 단위 테스트가 입력 시퀀스를 직접 주입한다.

```mermaid
stateDiagram-v2
  [*] --> Idle
  Idle --> Pressed: down (카드 영역, 자식 버튼 아님)
  Pressed --> Tap: up, |d| < 8dp
  Pressed --> Dragging: |dx| ≥ 12dp ∧ |dx| > 1.3·|dy|
  Pressed --> Cancelled: |dy| 우세 (세로 이동) / cancel
  Dragging --> Commit: up, |dx| ≥ clamp(width·0.2, 56dp, 96dp)
  Dragging --> SnapBack: up, 기준 미달 / cancel
  Tap --> [*]
  Commit --> [*]
  SnapBack --> [*]
  Cancelled --> [*]
```

| 항목 | 규칙 |
|---|---|
| 포인터 | 첫 포인터만 추적. 두 번째 손가락은 무시(드래그 중 두 번째 down 발생 시 첫 포인터 계속) |
| 방향 잠금 | 한 번 `Dragging`이 되면 세로 이동은 무시하고 `dx`만 사용 |
| 세로 우세 | `Pressed`에서 `|dy| ≥ 12dp` 이고 가로 조건 불충족이면 `Cancelled`(탭도 아님: 이동 8dp 초과) |
| 탭 판정 | up 시 총 이동 8dp 이내 |
| 자식 버튼 | 확대 버튼·답 띠 등 자식 컴포저블이 입력을 소비하면 카드 제스처가 시작되지 않는다(`pointerInput` 순서/`consume`) |
| 확정 방향 | `dx<0 → AGAIN`, `dx>0 → GOT_IT` (ADR-09) |
| 속도 | 속도 기반 확정은 **사용하지 않는다**(HTML과 동일: 거리 기준만) |

### 7.4 애니메이션 사양 (HTML 값 → Compose)

| 요소 | 값 | Compose |
|---|---|---|
| 드래그 추종 | `translationX = dx × 0.8`, `rotationZ = dx / 30` (deg) | `graphicsLayer { translationX; rotationZ }` |
| 방향 스탬프 | 불투명도 `min(1, |dx|/65)`, 반대 스탬프 0 | `Modifier.graphicsLayer { alpha }` |
| 뒤 카드 상승 | `p = min(1, |dx|/120)`; 깊이1: `translateY 12dp→0`, `scale 0.94→1`; 깊이2: `24→12dp`, `0.88→0.94` | 부모에서 `p` 하나만 읽어 두 카드에 적용 |
| 날아가기 | `translationX = ±width×1.3`, `rotationZ = ±18°`, `alpha 1→0.4`, **240ms**, easing `cubic-bezier(.4,0,.6,1)` | `Animatable.animateTo(..., tween(240, CubicBezierEasing(.4f,0f,.6f,1f)))` |
| 다음 카드 확정 | `translateY 12dp + scale .94 → 0 + 1`, **280ms**, `cubic-bezier(.2,.8,.2,1)` | `tween(280, CubicBezierEasing(.2f,.8f,.2f,1f))` |
| 복귀(미달) | 원위치 | `spring(dampingRatio = 0.7, stiffness = 400)` |
| 복귀(저장 실패) | 원위치 + 오류 배너 | 동일 spring |
| 탭 안내 흔들기 | `0 → -10dp/-1.5° → +10dp/+1.5° → 0`, **420ms** | `keyframes { … }` |
| 답 띠 등장 | `translateY -10dp, scale .96, alpha 0 → 0, 1, 1`, **300ms** `cubic-bezier(.2,.9,.25,1.1)` | `AnimatedVisibility(enter = …)` |
| 답 띠 퇴장 | `alpha 1→0`, `translateY +6dp`, **250ms** | exit transition |
| 답 띠 유지 | **4000ms** | `delay(4_000)` |
| 진행 바 | 분할 칸 색 전환 200ms | `animateColorAsState` |

**MotionMode.REDUCED**(시스템 `ANIMATOR_DURATION_SCALE == 0` 또는 접근성 설정): 날아가기·상승·흔들기·페이드를 **0ms**로 대체한다. 손가락 추종은 유지한다(직접 조작). 답 띠는 즉시 표시·즉시 제거.

### 7.5 Compose 구조와 성능 규칙

```text
LearnScreen
├─ LearnTopBar (Close · n/N + 범주 · Undo)
├─ SegmentedProgress
├─ CardStack                      ← 제스처 소유, Animatable<Float> offsetX
│  ├─ StackCard(depth = 2)        graphicsLayer { f(p) }
│  ├─ StackCard(depth = 1)        graphicsLayer { f(p) }
│  └─ FrontCard                   graphicsLayer { translationX; rotationZ; alpha }
│     ├─ CategoryTag · ZoomButton
│     ├─ SignPhoto + FocusRegion
│     ├─ KoreanText · Hint
│     └─ SwipeStamps (AGAIN/GOT IT)
├─ SwipeChipsOrAnswerStrip        ← AnimatedContent
└─ ActionBar (⋯ · Again · 🔊 · Got it)
```

| 규칙 | 내용 |
|---|---|
| 리컴포지션 | 드래그 중 `Animatable.value`는 **`graphicsLayer {}` 람다 안에서만** 읽는다. `Modifier.offset(x = state.value)` 금지 |
| 안정성 | UI 모델은 `@Immutable`, 리스트는 `ImmutableList` 또는 `@Stable` 래퍼 |
| 키 | 카드 컴포저블 `key(card.id)`로 카드 교체 시 제스처·애니메이션 상태 초기화 |
| 제스처 | `Modifier.pointerInput(card.id)` — 카드 ID가 바뀌면 재시작 |
| 이미지 | Coil `ImageRequest.size(카드 폭 px)`; 뒤 2장 프리페치; 메모리 캐시 3장 이상 |
| 레이어 | 앞 카드는 `CompositingStrategy.Offscreen` 불필요(그림자 제외) — 필요 시 프로파일로 판단 |
| 입력 잠금 | `Committing` 동안 버튼 `enabled=false`, 카드 `pointerInput` 비활성 |

### 7.6 답 띠

| 규칙 | 내용 |
|---|---|
| 내용 | 넘긴 카드의 원형 썸네일(테두리: GOT_IT 민트, AGAIN 피치) · 한국어 · 현재 앱 언어 뜻 · 🔊 |
| 비차단 | 모달이 아니다. 아래 카드는 계속 입력을 받는다 |
| 교체 | 새 평가 시 `token`이 바뀌어 이전 타이머는 무효(`StripExpired(oldToken)` 무시) |
| 제거 | 4초 만료, Undo, 화면 이탈(ViewModel 취소 → 타이머 코루틴 `Job.cancel()`) |
| 접근성 | `liveRegion = Polite`, 낭독문: `"{한국어}, {뜻}"`. 방향 정보(Got it/Again)는 포함하지 않는다(소음 방지) — 색상만이 아닌 형태(아이콘 ✓/↩)도 함께 표시 |
| 터치 | 글자 → 예문 다이얼로그, 🔊 → 발음. 둘 다 48dp 이상 |
| 오래 걸리는 화면 | 마지막 카드에서 결과로 이동하면 토스트로 대체(7.2 advance 3단계) |
| 글자 확대 200% | 뜻은 한 줄 말줄임, 전체 텍스트는 접근성 노드에 유지 |

### 7.7 음성

```mermaid
stateDiagram-v2
  [*] --> Idle
  Idle --> Loading: play(cardId)
  Loading --> Playing: onPlaybackStateChanged(READY ∧ playWhenReady)
  Playing --> Idle: ended / stop() / 평가 / 이동 / Backgrounded
  Loading --> Error: onPlayerError
  Playing --> Error: onPlayerError
  Error --> Loading: retry
```

- ExoPlayer **1개**, `AudioAttributes(CONTENT_TYPE_SPEECH, USAGE_MEDIA)`, `handleAudioFocus = true`.
- 새 재생 요청은 이전 재생을 정지한다(동시 재생 금지).
- 파일 없음·디코드 실패는 `Error`로 전이하고 UI에 `learn_audio_error`를 표시한다. **시스템 TTS로 대체하지 않는다**.
- 다음 카드 음성 파일은 프리페치(헤더만)해서 NFR-03(500ms)을 만족시킨다.

### 7.8 사진 확대

- 오버레이 상태는 `rememberSaveable`. 평가 제스처 완전 비활성.
- 배율 `1..4`, 두 번 탭 `1↔2`, 이동은 `maxX = viewportW×(scale−1)/2`, `maxY = viewportH×(scale−1)/2`로 클램프.
- 닫기·뒤로: 배율 초기화, 카드 상태(`phase`, `strip`) 유지, 포커스를 확대 버튼으로 복귀.

### 7.9 생명주기·프로세스 복원

| 상황 | 동작 |
|---|---|
| 회전·분할 화면·글꼴 변경(Configuration change) | ViewModel 유지, 제스처 중이면 드래그를 `SnapBack`으로 종료 |
| 프로세스 종료 후 복원 | `SavedStateHandle`의 `sessionId`로 DB에서 상태 재구성. `Committing` 중 종료면 저장되지 않은 평가는 없고 **같은 카드에서 재개** |
| 앱 백그라운드 | 음성 정지. 답 띠는 시간 경과에 따라 복귀 시 제거 |
| 언어 변경(앱 내) | Activity 재생성, 세션·카드 유지, 답 띠는 즉시 제거(문구 불일치 방지) |
| 시계·시간대 변경 | 다음 평가부터 새 `today` 적용. 이미 저장된 `dueDate`는 변경하지 않음 |

### 7.10 햅틱

`MAY`. 확정 임계값 통과 시 1회 짧은 피드백, 평가 확정 시 없음(중복 방지). 시스템 터치 피드백 설정을 따른다. 탭·흔들기에는 사용하지 않는다.

---

## 8. 오류 처리 매트릭스

| 오류 | 감지 | 사용자 표시 | 상태 처리 | 테스트 |
|---|---|---|---|---|
| 평가 저장 실패 | `applyRating` → `StorageFailure` | 카드 아래 지속 배너 `learn_error_save` + Retry | `Returning`, 진도 불변 | RAT-06, UI-14 |
| 카드 불일치 | `CardMismatch` | (사용자에게 안 보임) 상태 재동기화 | 세션 재조회 후 현재 카드 갱신 | RAT-04 |
| 취소 실패 | `UndoError` | `learn_error_undo` | 현재 상태 유지 | RAT-09~11 |
| 이미지 로드 실패 | Coil `onError` | 카드 영역 `Retry image / Skip sign` | 평가·음성 비활성 | UI-15 |
| 음성 실패 | ExoPlayer 오류 | `learn_audio_error` 인라인 | 학습 계속 | AUD-04 |
| 콘텐츠 팩 손상 | 검증 실패 | 설정에서 `Couldn’t update signs…` | 기존 팩 유지 | CNT-* |
| 저장 공간 부족 | `IOException` ENOSPC | `Not enough storage…` / 진도 저장 실패 시 평가 저장 실패와 동일 처리 | 갱신 중단 | CNT-21 |
| DB 열기 실패 | 앱 시작 | S00 오류 화면 | 자동 초기화 금지 | MIG-05 |
| 메일 앱 없음 | `queryIntentActivities` 비어 있음 | 주소 복사 안내 | — | UI-22 |
| 네트워크 오류 | OkHttp | 갱신 상태 `Retry` | 학습 무영향 | CNT-18 |
| 로케일 폴백 | `CardLocalizer` | 없음(개발자 로그·이벤트) | 영어 카드 | L10N-12 |

원칙: **사용자에게 스택 트레이스·내부 ID·원인 문자열을 보여주지 않는다.** 모든 오류 문구는 번역 리소스다.

---

## 9. 성능·메모리 설계

| 항목 | 목표 | 설계 |
|---|---|---|
| 콜드 스타트 → 첫 카드 | P95 ≤ 3s | SplashScreen API, Baseline Profile, DB·DataStore 비동기 초기화, 홈 요약은 Flow로 점진 표시 |
| 평가 → 다음 카드 조작 가능 | P95 ≤ 500ms | 7.2 배리어: 비행(240ms)과 저장 병행, 다음 카드 사전 디코드 |
| 드래그 프레임 | 60fps, 프레임 드롭 < 5% | 7.5 규칙, Macrobenchmark `FrameTimingMetric` |
| 사진 메모리 | 카드 폭 기준 디코드, 최대 동시 비트맵 ≤ 5 | Coil size 지정, `RGB_565` 금지(품질), 하드웨어 비트맵 허용 |
| 앱 용량 | 기본 팩 ≤ 50MB(100장) | WebP 1440px ≈ 120KB × 100 ≈ 12MB, Opus ≈ 15KB × 100 ≈ 1.5MB |
| 배터리 | 백그라운드 작업 없음 | 갱신 WorkManager는 Wi-Fi/충전 제약, 일 1회 이하 |

StrictMode(디버그): 메인 스레드 디스크·네트워크 접근 `penaltyDeath`.

---

## 10. 보안·개인정보

| 항목 | 규칙 |
|---|---|
| 권한 | `INTERNET`(콘텐츠 갱신)과 WorkManager의 일반 권한 `ACCESS_NETWORK_STATE`·`WAKE_LOCK`·`RECEIVE_BOOT_COMPLETED`(ADR-29). 위치·카메라·마이크·연락처·공유 저장소·알림의 사용자 승인 권한 없음 |
| 통신 | `network_security_config`에서 cleartext 금지. 팩 URL은 HTTPS |
| 팩 무결성 | SHA-256 + 크기 + 경로 정규화(Zip Slip) + 항목 수·총 크기 상한 |
| 비밀 | 앱 패키지에 Typecast·분석 키 없음 |
| 백업 | `dataExtractionRules`로 DB는 포함, 다운로드 팩은 제외(기본안, 18장) |
| 로그 | 릴리스 로그에 카드 텍스트·세션 순서 금지 |
| 메일 신고 | `ACTION_SENDTO(mailto:)`, 사용자가 메일 앱에서 직접 전송. 패키지 가시성 `<queries>` 선언 |
| 분석 | 기본 OFF, 동의 전 이벤트 큐 없음, 이벤트에 `ui_locale` 포함·개인 식별 정보 없음 |

---

## 11. 빌드·CI·품질 게이트

| 도구 | 용도 |
|---|---|
| Gradle Version Catalog + Convention Plugins | 모듈 설정 단일화 |
| ktlint · detekt | 스타일·복잡도(함수 순환복잡도 ≤ 12, 파일 ≤ 400줄) |
| Android Lint(커스텀 규칙 포함) | 하드코딩 문자열, `Locale.getDefault()`, `LocalDate.now()` 금지 |
| Konsist | 모듈 경계·네이밍·금지 API |
| `verifyContent` / `verifyLocalization` | 4.4·5.9 검증 (빌드 태스크, 릴리스 빌드에 의존) |
| Roborazzi | 스크린샷 회귀(언어·글꼴 배율 매트릭스) |
| Compose UI Test + Gradle Managed Devices | 계측 테스트 (API 26 소형, API 34 표준) |
| Macrobenchmark + Baseline Profile | 시작·프레임 |
| PIT(arcmutate) | `:core:domain` 변이 테스트(야간) |

| CI 단계 | 실행 | 차단 |
|---|---|---|
| PR | ktlint·detekt·lint·Konsist·단위 테스트·`verifyContent`·`verifyLocalization`·Roborazzi verify | **전부 필수** |
| PR(스모크) | GMD 계측 스모크(E2E-01~03) | 필수 |
| 일일 | 전체 계측·UI·접근성·마이그레이션·몽키 10k 이벤트 | 실패 시 이슈 자동 생성 |
| 야간 | Macrobenchmark, PIT, 실기기 클라우드 | 회귀 시 알림 |

---

## 12. TDD 운영 규칙

### 12.1 작업 흐름 (모든 변경 공통)

1. 요구(FR/NFR)에서 **인수 시나리오**를 한 줄로 쓴다.
2. 가장 낮은 계층에서 **실패하는 테스트**를 먼저 작성하고 실패 이유를 확인한다(Red).
3. 테스트를 통과시키는 **최소 구현**(Green).
4. 중복 제거·이름 정리(Refactor) — 테스트는 그대로 통과해야 한다.
5. 상위 계층 시나리오(UI·E2E)를 같은 방식으로 추가한다.
6. 버그 수정은 **재현 테스트 먼저**, 그 테스트를 수정과 함께 커밋한다.

PR에는 변경된 동작마다 대응 테스트 ID를 적는다(14장 카탈로그).

### 12.2 테스트 피라미드

| 계층 | 비율(목표) | 환경 | 대상 |
|---|---|---|---|
| 단위 | ~70% | JVM(JUnit5, Kotest, Turbine) | 규칙, Reducer, 제스처 상태 기계, 로케일 해석, 검증기 |
| 통합 | ~20% | Robolectric/계측(Room in-memory, 실제 파일) | 리포지토리, 마이그레이션, 팩 설치, DataStore |
| UI | ~8% | Compose UI Test, Roborazzi | 화면 상태·접근성·로케일·글꼴 |
| E2E | ~2% | 계측(실제 앱) | 핵심 사용자 경로 |

### 12.3 규칙

| 규칙 | 내용 |
|---|---|
| 이름 | ``fun `GOT_IT after two consecutive GOT_IT schedules review in 14 days`()`` — 동작을 문장으로 |
| 구조 | Given–When–Then. 테스트당 의미 있는 단언 1개 중심 |
| 결정론 | 시간·난수·ID 모두 주입. 실제 `delay`·`Thread.sleep` 금지(`runTest` 가상 시간) |
| 더블 | Fake 우선(`FakeClock`, `FakeIdGenerator`, `InMemoryLearningRepository`, `FakeAudioPlayer`, `FakePackSource`). 외부 경계에만 Mock |
| 계약 테스트 | `LearningRepositoryContract` 추상 스위트를 **Fake와 Room 구현 양쪽**에 실행해 Fake가 현실과 어긋나지 않게 한다 |
| 데이터 빌더 | `aCard()`, `aProgress()`, `aSession()`, `anEvent()` — 테스트에서 불필요한 필드 은닉 |
| 불안정 테스트 | 재시도로 숨기지 않는다. 격리 → 원인 수정. 3일 내 해결 못 하면 삭제하고 이슈 등록 |
| 커버리지 | `:core:domain` 줄 95%·분기 90%, `:core:data` 85%, Reducer 전이표 **100% 분기**, 변이 점수 ≥ 80% |
| 수동 테스트 | 자동화가 어려운 항목(실기기 TalkBack·햅틱·실제 터치 감도)만. 체크리스트로 관리 |

---

## 13. 버그 예방 체크리스트 (이 앱의 취약 지점)

| # | 위험 | 설계상 방어 | 테스트 |
|---|---|---|---|
| 1 | 빠른 연속 스와이프로 중복 평가 | `Committing` 무시 + `eventId` 멱등 + `(session,card)` 유효 평가 유니크 | RAT-05, GES-14, UI-09 |
| 2 | 화면의 카드와 DB 커서 불일치 | `expectedCardId` 검증 | RAT-04 |
| 3 | 저장 실패인데 다음 카드로 넘어감 | 배리어: 저장 성공 전 `advance` 금지 | RAT-06, UI-14 |
| 4 | 이전 답 띠 타이머가 새 띠를 지움 | `token` 비교 | UI-17 |
| 5 | 화면 이탈 후 타이머·코루틴 누수 | ViewModel `Job` 취소 | UI-18 |
| 6 | 음성 중첩·평가 후 계속 재생 | 단일 플레이어 + 평가 시 `StopAudio` | AUD-01~03 |
| 7 | 취소(Undo)가 카운트·진도·커서를 어긋나게 함 | 파생 값 계산 + property 테스트(I4) | RAT-07, PROP-02 |
| 8 | 날짜 경계·시간대·시계 조작 | `Clock` 주입 + `LocalDate` | DOM-08~12 |
| 9 | 비행 중 구성 변경·프로세스 종료 | 상태는 DB가 원본, 비행은 UI 일시 상태 | UI-25, E2E-08 |
| 10 | 언어 변경 중 일본어에 영어 섞임 | 카드 단위 로케일 선택, 변경 시 재구성 | L10N-14, L10N-15 |
| 11 | 글꼴 200%에서 버튼·답 띠 겹침 | 말줄임 + 접근성 전체 낭독 + 스냅샷 | A11Y-06, L10N-24 |
| 12 | RTL 언어 추가 시 스와이프 의미 반전 | 물리적 방향 고정 | L10N-26, L10N-27, GES-12 |
| 13 | 저장 중 뒤로가기로 상태 깨짐 | `Committing`에서 뒤로 무시 | UI-20 |
| 14 | 잘못된 팩이 활성화되어 학습 불가 | 검증 후 원자적 교체 | CNT-14~17 |
| 15 | 마이그레이션이 진도를 조용히 삭제 | `fallbackToDestructiveMigration` 금지 + 마이그레이션 테스트 | MIG-01~05 |
| 16 | 한국어 원문이 기기 폰트에 따라 다르게 보임 | 번들 폰트 + `ko` 로케일 | UI-30 |
| 17 | 스킵 후 커서·분모 오류 | `skippedCardIds` 분리, 파생 값 | SES-13, RAT-13 |
| 18 | 철회된 카드가 진행 세션에 남음 | 세션 로드 시 활성 카드 검증, 건너뜀 | CNT-19 |

---

## 14. 테스트 케이스 카탈로그

유형: **U**=단위(JVM) · **I**=통합 · **UI**=Compose/스냅샷 · **E**=E2E 계측 · **P**=property-based · **M**=수동.

### 14.1 복습 규칙 (`DOM`)

| ID | 시나리오 | 기대 | 유형 |
|---|---|---|---|
| DOM-01 | 신규 카드 AGAIN | 연속 0, 기한 +1일 | U |
| DOM-02 | 신규 카드 GOT_IT | 연속 1, +3일 | U |
| DOM-03 | 연속 1 → GOT_IT | 연속 2, +7일 | U |
| DOM-04 | 연속 2 → GOT_IT | 연속 3, +14일 | U |
| DOM-05 | 연속 3 → GOT_IT | 연속 4, +30일 | U |
| DOM-06 | 연속 4 → GOT_IT | 연속 5, +30일(상한 유지) | U |
| DOM-07 | 연속 5 → AGAIN | 연속 0, +1일 | U |
| DOM-08 | 2026-12-31 평가 | 기한 연도 넘김 정확 | U |
| DOM-09 | 2028-02-28 AGAIN | 2028-02-29 | U |
| DOM-10 | 2027-02-28 +30일 | 2027-03-30 | U |
| DOM-11 | 같은 순간, 서울 23:30 vs 로스앤젤레스 | `today`가 시간대별로 다르고 저장 문자열 일관 | U |
| DOM-12 | 사용자가 날짜를 과거로 되돌림 | 미래 기한 카드는 복습 대상 아님, 예외 없음 | U |
| DOM-13 | 같은 날 다른 세션에서 같은 카드 재평가(practice) | 갱신된 진도 기준으로 계산 | U |
| DOM-14 | `lastReviewedAt`은 `now` 주입값 | 일치 | U |

### 14.2 세션 계획 (`SES`)

| ID | 시나리오 | 기대 | 유형 |
|---|---|---|---|
| SES-01 | 복습 3 + 신규 12 | 10장, 복습 3장이 앞 | U |
| SES-02 | 복습 기한 오래된 순 | 정렬 일치 | U |
| SES-03 | 복습 기한 동률 | `cardId` 사전순 | U |
| SES-04 | 범주 필터 | 범위 밖 카드 0장 | U |
| SES-05 | 카드 4장뿐 | 4장 | U |
| SES-06 | 대상 0장 | 빈 리스트 → 세션 미생성 | U |
| SES-07 | REVIEW 모드 | 기한 카드만 | U |
| SES-08 | PRACTICE 모드 | 범주 전체 | U |
| SES-09 | 요청 ID 중복·미존재·범주 밖 | 제거, 순서 유지, 10장 상한 | U |
| SES-10 | 같은 시드 | 동일 순서 | U |
| SES-11 | 다른 시드 | 신규 구간 순서가 달라질 수 있음(복습은 고정) | U |
| SES-12 | 세션 내 중복 | 없음 | P |
| SES-13 | 스킵 후 `plannedCount`·커서 | 스킵 제외, 목록 불변 | U |
| SES-14 | `pending`·철회 카드 | 계획에서 제외 | U |
| SES-15 | 활성 세션 존재 시 새 세션 | 기존을 `ABANDONED`로 바꾼 뒤 생성(평가·진도 유지) | I |

### 14.3 평가·취소·세션 상태 (`RAT`)

| ID | 시나리오 | 기대 | 유형 |
|---|---|---|---|
| RAT-01 | 평가 | 진도 갱신, 커서 전진, 집계 +1 | I |
| RAT-02 | 마지막 카드 평가 | `RESULT_PENDING` | I |
| RAT-03 | `RESULT_PENDING`에서 평가 | `SessionNotActive`, 쓰기 없음 | I |
| RAT-04 | 잘못된 `expectedCardId` | `CardMismatch`, 쓰기 없음 | I |
| RAT-05 | 같은 `eventId` 두 번 | 한 번만 반영, 동일 결과 | I |
| RAT-06 | 트랜잭션 중 예외 주입 | 진도·이벤트·세션 상태 전부 불변 | I |
| RAT-07 | 평가 후 Undo | 진도·커서·집계 직전 상태, 최초 평가면 진도 행 삭제 | I |
| RAT-08 | `RESULT_PENDING`에서 Undo | `ACTIVE` 복귀 | I |
| RAT-09 | Undo 두 번 연속 | 두 번째 `NothingToUndo` | I |
| RAT-10 | `COMPLETED`에서 Undo | 거부 | I |
| RAT-11 | 앱 재시작 후 Undo | 비활성(토큰 없음) | I |
| RAT-12 | Undo 후 반대 방향 재평가 | 새 이벤트 1개, 유효 평가 유니크 | I |
| RAT-13 | 스킵 | 평가 수에 미포함, 취소 불가 | I |
| RAT-14 | 전부 스킵 | `UNAVAILABLE`, 완료 이벤트 없음 | I |
| RAT-15 | 동시 평가 2개 | 정확히 1개 성공 | I |
| RAT-16 | 결과 화면 이탈 | `COMPLETED`, `completedAt` 설정, 완료 이벤트 1회 | I |
| RAT-17 | 결과 화면 Undo 후 재완료 | 완료 이벤트 중복 없음 | I |
| RAT-18 | 재시작 시 `RESULT_PENDING` 세션 | `COMPLETED`로 정리 | I |

### 14.4 속성 기반 (`PROP`)

| ID | 속성 | 유형 |
|---|---|---|
| PROP-01 | 임의 평가·취소 시퀀스에서 I1~I9 유지 | P |
| PROP-02 | `undo(rate(s)) == s` (진도·커서·집계) | P |
| PROP-03 | 연속 GOT_IT의 `dueDate` 단조 비감소 | P |
| PROP-04 | 임의 카드·진도·시드에서 계획 결과 중복 없음·≤ 10 | P |

### 14.5 저장소·마이그레이션 (`REP`, `MIG`)

| ID | 시나리오 | 기대 | 유형 |
|---|---|---|---|
| REP-01 | 계약 테스트 스위트 | Fake와 Room이 모두 통과 | I |
| REP-02 | 앱 프로세스 종료 시뮬레이션(DB 재열기) | 마지막 커밋 상태 | I |
| REP-03 | 진도 초기화 | 진도·세션·이벤트 삭제, 설정·팩 유지 | I |
| REP-04 | 부분 유니크 인덱스 | 유효 평가 중복 삽입 거부 | I |
| MIG-01 | v1 → v2 | 데이터 보존 | I |
| MIG-02 | 연속 마이그레이션 v1 → vN | 데이터 보존 | I |
| MIG-03 | 스키마 JSON 일치 | 내보낸 스키마와 일치 | I |
| MIG-04 | 손상된 DB | 앱이 진도를 지우지 않고 오류 화면 | I |
| MIG-05 | 마이그레이션 실패 | `fallbackToDestructive` 미사용, 오류 화면 | I |

### 14.6 콘텐츠 팩 (`CNT`)

| ID | 시나리오 | 기대 | 유형 |
|---|---|---|---|
| CNT-01 | 정상 팩 | 로드 성공 | U |
| CNT-02 | 필수 필드 누락 | 거부 + 필드 경로 보고 | U |
| CNT-03 | ID 중복 | 거부 | U |
| CNT-04 | `focus` 범위 초과·w=0 | 거부 | U |
| CNT-05 | 이미지 파일 없음 | 거부 | U |
| CNT-06 | 음성 파일 없음 | 거부 | U |
| CNT-07 | 체크섬 불일치 | 거부 | U |
| CNT-08 | `schema_version` 미지원 | 거부 + 업데이트 안내 | U |
| CNT-09 | `min_app_version` 초과 | 기존 팩 유지 | U |
| CNT-10 | 카테고리 알 수 없음 | 거부 | U |
| CNT-11 | `revision` 감소 | 경고/거부 | U |
| CNT-12 | JSON 깨짐 | 거부 | U |
| CNT-13 | Zip Slip(`../`) | 거부 | U |
| CNT-14 | 총 크기 상한 초과 | 거부 | U |
| CNT-15 | 설치 중 프로세스 종료 | 기존 팩 활성 유지, 임시 정리 | I |
| CNT-16 | 활성 포인터 원자적 교체 | 중간 상태 없음 | I |
| CNT-17 | 검증 실패 팩 | 활성화 안 됨 | I |
| CNT-18 | 네트워크 오류·타임아웃 | 학습 무영향, Retry | I |
| CNT-19 | 철회 카드가 진행 세션에 포함 | 평가 없이 건너뜀 | I |
| CNT-20 | 진행 세션이 참조하는 팩 | 세션 종료 전 삭제 안 함 | I |
| CNT-21 | 저장 공간 부족 | 갱신 중단, 기존 학습 유지 | I |
| CNT-22 | 복수 원본 팩 제작·추가 관광 범주 | 결정적 ZIP·검수/철회/경로 검사, 같은 런타임 검증기로 설치, 발행 SIGHTS 카드가 있을 때만 범주 노출 | U/I/UI |
| CNT-22 | 지원 로케일 누락 카드(개발·CI) | `verifyContent` 실패 | U |

### 14.7 다국어 (`L10N`)

| ID | 시나리오 | 기대 | 유형 |
|---|---|---|---|
| L10N-01 | `ja-JP` → | `JA` | U |
| L10N-02 | `en-GB` → | `EN` | U |
| L10N-03 | `ko-KR`, `fr`, `zh-Hans`, 빈 목록 → | `EN` | U |
| L10N-04 | `[fr, ja]` → | `JA` | U |
| L10N-05 | 사용자 선택이 시스템보다 우선 | 선택값 | U |
| L10N-06 | 문자열 키 동등성 en/ja | 일치 | U |
| L10N-07 | 플레이스홀더 종류·개수 일치 | 일치 | U |
| L10N-08 | 복수형 범주 완전성 | en: one·other, ja: other | U |
| L10N-09 | 영어와 동일한 일본어 문자열 | 허용 목록 외 실패 | U |
| L10N-10 | 용어집 위반 | 실패 | U |
| L10N-11 | 금지 패턴(`あなた`, 반각 가타카나) | 실패 | U |
| L10N-12 | 카드 `ja` 없음 | 영어 카드 전체로 폴백 + 이벤트 1건 | U |
| L10N-13 | 카드 `ja.status=draft` | 노출 안 됨(폴백) | U |
| L10N-14 | 학습 중 언어 변경 | 세션·카드·진행 유지 | E |
| L10N-15 | 변경 직후 | 한 화면에 영어·일본어 혼재 없음 | UI |
| L10N-16 | 숫자·복수 문구 | `1枚` / `10枚`, `1 sign` / `10 signs` | U |
| L10N-17 | 날짜 포맷 | 로케일별 형식 | U |
| L10N-18 | `en-GB` 오버라이드 | 정의된 키만 다르고 나머지는 `en` | U |
| L10N-19 | 한국어 간판 텍스트 | 항상 `ko` 로케일·번들 폰트 | UI |
| L10N-20 | 일본어 한자 자형 | `localeList=ja` 적용 확인(스냅샷) | UI |
| L10N-21 | 가타카나 읽기 표시 | `ja`만, `en`은 숨김 | UI |
| L10N-22 | 일본어 자간 | 음수 자간 미적용 | U |
| L10N-23 | `en-XA` 의사 로케일 | 주요 화면 잘림 없음 | UI |
| L10N-24 | 글꼴 1.3× / 2.0× × en/ja | 버튼·답 띠 겹침 없음 | UI |
| L10N-25 | 일본어 긴 문구 줄바꿈 | 버튼 라벨 임의 분리 없음 | UI |
| L10N-26 | `ar-XB`(RTL) | 레이아웃 미러, 스와이프 물리 방향 유지 | UI |
| L10N-27 | RTL에서 Again=왼쪽 | 드래그 방향 매핑 동일 | U |
| L10N-28 | Android 13+ 시스템 앱별 언어 변경 | 앱 반영 | M |
| L10N-29 | Android 12 이하 앱 내 언어 저장·복원 | 재실행 후 유지 | I |
| L10N-30 | TalkBack 일본어 환경에서 한국어 텍스트 낭독 | 한국어 음성으로 읽음 | M |
| L10N-31 | 접근성 라벨이 정답 노출 안 함 | 모든 로케일 | U |
| L10N-32 | 새 언어 추가 시 Kotlin 로직 변경 0 | 리소스·Enum·콘텐츠만 | M(리뷰) |

### 14.8 제스처 (`GES`)

| ID | 시나리오 | 기대 | 유형 |
|---|---|---|---|
| GES-01 | 이동 7dp 후 up | 탭 | U |
| GES-02 | 이동 9dp, 방향 불명확(dx/dy=1.0) 후 up | 탭도 평가도 아님, 상태 불변 | U |
| GES-03 | 가로 13dp, dx/dy=1.4 | 드래그 잠금 | U |
| GES-04 | 가로 13dp, dx/dy=1.2 | 잠금 안 됨 | U |
| GES-05 | 확정 거리: 카드폭 360dp → 72dp | 72dp 미만 SnapBack, 이상 Commit | U |
| GES-06 | 카드폭 200dp → 최소 56dp 적용 | 56dp 기준 | U |
| GES-07 | 카드폭 600dp → 최대 96dp 적용 | 96dp 기준 | U |
| GES-08 | 왼쪽 확정 | AGAIN | U |
| GES-09 | 오른쪽 확정 | GOT_IT | U |
| GES-10 | 세로 우세 이동 후 up | 평가 없음, 상태 불변 | U |
| GES-11 | 드래그 중 cancel | SnapBack | U |
| GES-12 | RTL 레이아웃에서 왼쪽 드래그 | AGAIN | U |
| GES-13 | 두 번째 포인터 down | 무시 | U |
| GES-14 | 확정 후 비행 중 새 down | 무시 | U |
| GES-15 | 버튼 위에서 시작한 드래그 | 카드 제스처 시작 안 됨 | UI |
| GES-16 | 확대 오버레이 중 가로 드래그 | 평가 없음(사진 이동만) | UI |

### 14.9 Reducer·화면 (`UI`)

| ID | 시나리오 | 기대 | 유형 |
|---|---|---|---|
| UI-01 | 초기 상태 | 앞면만, 뜻 텍스트 접근성 트리에 없음 | UI |
| UI-02 | 카드 탭 | 정답 미공개, 토스트, 흔들림, 진도 불변 | UI |
| UI-03 | 오른쪽 스와이프 | 저장, 다음 카드, 답 띠(민트 테두리) | UI |
| UI-04 | 왼쪽 스와이프 | 저장, 다음 카드, 답 띠(피치 테두리) | UI |
| UI-05 | 하단 Got it·Again 버튼 | 스와이프와 동일 결과 | UI |
| UI-06 | 키보드 ← → | 동일 결과 | UI |
| UI-07 | 마지막 카드 | 결과 이동 + 마지막 답 토스트 | UI |
| UI-08 | 뒤 카드 2장 사진 | 다음 카드 실제 사진 표시 | UI |
| UI-09 | 연속 평가 1초 내 3회 | 각 카드 1회씩만 반영 | E |
| UI-10 | 드래그 중 뒤 카드 상승 | p에 비례해 변환 | UI |
| UI-11 | 답 띠 4초 후 | 페이드 후 칩 복귀(가상 시간) | UI |
| UI-12 | 답 띠 🔊 | 넘긴 카드 음성 재생 | UI |
| UI-13 | 답 띠 글자 | 예문 다이얼로그 | UI |
| UI-14 | 저장 실패 주입 | 카드 복귀, 배너, 답 띠 없음 | UI |
| UI-15 | 이미지 실패 | Retry/Skip, 평가 버튼 비활성 | UI |
| UI-16 | Skip | 분모 감소, 평가 수 불변 | UI |
| UI-17 | 평가 2회 연속 | 두 번째 띠가 첫 번째 타이머에 의해 지워지지 않음 | UI |
| UI-18 | 화면 이탈 | 타이머·재생·코루틴 정리 | U |
| UI-19 | Undo | 띠 제거, 이전 카드 복원 | UI |
| UI-20 | 저장 중 뒤로가기 | 무시 | UI |
| UI-21 | 나가기 → Save & leave → Resume | 같은 위치에서 재개, Undo 비활성 | E |
| UI-22 | 메일 앱 없음 | 주소·내용 복사 안내 | UI |
| UI-23 | 신고 유형 미선택 | 전송 버튼 비활성 | UI |
| UI-24 | 결과 Practice missed | AGAIN 카드만 새 세션 | E |
| UI-25 | 비행 중 회전/구성 변경 | 중복 평가 없음 | UI |
| UI-26 | 동작 줄이기 | 비행·상승·흔들기 0ms | UI |
| UI-27 | 360×640 | 카드·띠·하단 줄 모두 가시 | UI |
| UI-28 | 홈 표지 상태 | 오늘 0장이면 Practice again | UI |
| UI-29 | 온보딩 중단 후 재실행 | 저장된 단계로 복귀 | E |
| UI-30 | 한국어 텍스트 폰트 | 번들 폰트 사용 | UI |

### 14.10 접근성 (`A11Y`)

| ID | 시나리오 | 기대 | 유형 |
|---|---|---|---|
| A11Y-01 | TalkBack 읽기 순서 | 닫기 → 순번 → Undo → 카드 → 띠 → 하단 조작 | M |
| A11Y-02 | 카드 커스텀 액션 | `Again`, `Got it`이 TalkBack 액션 메뉴에 노출 | UI |
| A11Y-03 | 답 띠 | `liveRegion=Polite`, 정답 낭독 | UI |
| A11Y-04 | 터치 영역 | 모든 조작 ≥ 48dp | UI |
| A11Y-05 | 대비 | 모든 텍스트 4.5:1 이상 | U |
| A11Y-06 | 글꼴 200% | 잘림·겹침 없음 | UI |
| A11Y-07 | 색상만으로 의미 전달 금지 | 아이콘/라벨 병행 | UI |
| A11Y-08 | 확대 화면 포커스 | 가두고 닫으면 복귀 | UI |

### 14.11 오디오 (`AUD`)

| ID | 시나리오 | 기대 | 유형 |
|---|---|---|---|
| AUD-01 | 재생 중 다른 재생 | 이전 정지 | U |
| AUD-02 | 평가 | 재생 정지 | U |
| AUD-03 | 백그라운드 | 정지 | U |
| AUD-04 | 파일 없음·손상 | 오류 문구, 학습 계속, 시스템 TTS 호출 없음 | U |
| AUD-05 | 오디오 포커스 상실(전화) | 정지, 복귀 시 자동 재생 안 함 | I |
| AUD-06 | 시작 지연 | P95 ≤ 500ms | M/벤치 |

### 14.12 성능 (`PERF`)

| ID | 시나리오 | 기준 |
|---|---|---|
| PERF-01 | 콜드 스타트 → 첫 카드 | P95 ≤ 3s (30회) |
| PERF-02 | 평가 → 다음 카드 조작 가능 | P95 ≤ 500ms (100회) |
| PERF-03 | 드래그 프레임 | 드롭 < 5%, 최악 프레임 < 32ms |
| PERF-04 | 메모리 | 100장 세션 후 Java 힙 증가 < 40MB |
| PERF-05 | 몽키 10k 이벤트 | 크래시·ANR 0 |

### 14.13 E2E (`E2E`) — `browser-check.cjs` 시나리오 이식

| ID | 경로 | 기대 |
|---|---|---|
| E2E-01 | 최초 실행 → 온보딩 → 홈 → 시작 → 오른쪽 → 왼쪽 → … → 결과 | 집계 일치 |
| E2E-02 | 평가 → Undo → 재평가 → 나가기 → Resume | 진도 모순 없음 |
| E2E-03 | 마지막 평가 → 결과 → Undo → 재평가 → 홈 | 완료 1회 |
| E2E-04 | 복습 0·오늘 0 → Practice again | 세션 생성 |
| E2E-05 | 진행 중 범주 변경 → 새 세션 → Resume previous / Start new | 평가 유지 |
| E2E-06 | 이미지 오류 → Skip → 분모 감소 | 평가 수 불변 |
| E2E-07 | 비행기 모드 전체 학습 | 사진·음성·저장 정상 |
| E2E-08 | 학습 중 프로세스 강제 종료 → 재실행 | 마지막 저장 상태 |
| E2E-09 | 설정 → 언어 일본어 → 학습 | 모든 문구 일본어, 한국어 간판 불변 |
| E2E-10 | 다음날 복습(시계 +1일) | 기한 카드 우선 |

---

## 15. 구현 순서 — 수직 슬라이스 (모두 테스트 우선)

| 슬라이스 | 먼저 작성할 Red 테스트 | 산출물 | 완료 조건 |
|---|---|---|---|
| S0 | Konsist 경계, 금지 API 검사 | 모듈 골격, CI, 테마 토큰, 의사 로케일 | 빈 앱이 CI 통과 |
| S1 | DOM-*, SES-*, PROP-* | `ReviewScheduler`, `SessionPlanner`, `SessionReducer` | 도메인 커버리지·변이 점수 기준 충족 |
| S2 | REP-*, RAT-*, MIG-* | Room, 리포지토리, 계약 테스트 | Fake·Room 동일 통과 |
| S3 | CNT-*, L10N-01~13 | 팩 검증·설치, `LocaleResolver`, `CardLocalizer` | `verifyContent` 가동 |
| S4 | GES-*, Reducer 전이표 | 제스처 상태 기계, `LearnReducer` | 전이표 100% 분기 |
| S5 | UI-01~13, UI-17, UI-26 | 카드 더미·애니메이션·답 띠·음성 | 60fps 확인, 스냅샷 승인 |
| S6 | RAT-07~18, UI-14~16, UI-19 | Undo·스킵·결과·이어하기 | E2E-01~03 통과 |
| S7 | UI-22~29, A11Y-* | 홈·온보딩·설정·신고·확대 | 화면 설계서 시각 비교 통과 |
| S8 | L10N-14~32 | 일본어 전량, 폰트·줄바꿈, 스냅샷 매트릭스 | 번역 게이트 통과·검수 서명 |
| S9 | CNT-15~21, PERF-*, E2E-07~10 | 갱신 WorkManager, 베이스라인 프로파일, 하드닝 | 출시 게이트 충족 |

각 슬라이스 종료 시 **동작하는 앱 빌드**가 있어야 한다(수평 계층 먼저 완성 금지).

---

## 16. 요구사항 추적

| 요구 | 모듈 | 핵심 테스트 |
|---|---|---|
| FR-01 가입 없이 시작 | app, onboarding | E2E-01 |
| FR-02 범주 선택 | domain, home | SES-04, UI-28 |
| FR-03 카드 | feature:learn | UI-01, UI-08, UI-15 |
| FR-04 앞면 비공개 | feature:learn | UI-01, UI-02, L10N-31 |
| FR-05 답 띠 | feature:learn | UI-03~04, UI-11~13, UI-17 |
| FR-06 발음 | audio | AUD-* |
| FR-07 좌우 평가 | domain, learn | RAT-01, GES-*, UI-05~06 |
| FR-08 실행 취소 | domain, data | RAT-07~12, PROP-02 |
| FR-09 복습 일정 | domain | DOM-* |
| FR-10 세션 | domain | SES-* |
| FR-11 이어하기 | data, home | UI-21, E2E-08 |
| FR-12 결과 | result | RAT-16~18, UI-24 |
| FR-13 오프라인 | data, audio | E2E-07 |
| FR-14 오류 신고 | feature:learn | UI-22~23 |
| FR-15 진도 초기화 | data | REP-03 |
| FR-16 분석 동의 | settings | L10N 이벤트 속성, 단위 |
| FR-17 콘텐츠 갱신 | data | CNT-* |
| FR-18 사진 확대 | zoom | GES-16, A11Y-08 |
| 다국어(신규) | l10n, designsystem | L10N-* |

---

## 17. 완료 정의 (Definition of Done)

변경 하나가 병합되려면 다음을 모두 만족해야 한다.

1. 대응 테스트가 먼저 작성되어 Red였음을 PR에 기록했다.
2. 모든 CI 단계 통과(11장). 게이트를 우회하는 `@Suppress`·`@Ignore`에는 이슈 링크가 있다.
3. 문자열을 추가했다면 `en`·`ja` 모두 있으며 번역 주석·글자 수 예산이 있다.
4. 새 사용자 노출 문구는 문화 적합성 검수 상태가 `reviewed` 이상이다(릴리스 후보 기준).
5. 접근성 라벨·터치 영역·대비를 확인했다.
6. 성능 민감 경로를 수정했다면 벤치마크 결과를 첨부했다.
7. 이 문서 또는 PRD-SRS와 달라지는 부분이 있다면 문서를 먼저 갱신했다.

---

## 18. 열린 결정과 가정

제가 합리적으로 정한 기본값이 있으며, 아래 항목은 **사용자 확인이 필요**하다. 확인 전에도 구현은 기본값으로 진행할 수 있다.

| # | 결정 필요 | 기본값(가정) | 영향 |
|---|---|---|---|
| Q1 | 일본어에서 가타카나 읽기(`reading`)를 카드에 표시할지 | 표시(ja ON, en OFF), 설정에서 끌 수 있음 | 콘텐츠 작성량·화면 높이 |
| Q2 | 일본어 앱 이름·스토어 표기(예: ハンヌン) | 라틴 `hannun.` 유지 + 일본어 스토어 부제 별도 | 브랜드·스토어 등록 |
| Q3 | **일본어 원어민 검수자**(한국어 이해 가능) 확보 | 출시 게이트로 필수 | 일정 |
| Q4 | Gemini 음성 채택 여부 | 미채택(Typecast 지선 단일 음성). 변경은 콘텐츠 팩 교체로 흡수 가능하며 앱 코드는 영향 없음 | 음성 제작 |
| Q5 | OS 자동 백업에 진도 DB 포함 여부 | 포함(팩 제외). 설정 문구와 일치시킴 | 개인정보 안내 |
| Q6 | 패키지명 | `app.hannun` (가칭) | 스토어 등록 |
| Q7 | `en-GB` 등 영어 지역 변형 | MVP 제외, 메커니즘만 설계 | 콘텐츠 |
| Q8 | 한국어 UI 제공(한국인 사용자) | MVP 제외 | 범위 |
| Q9 | minSdk | 26 | 지원 기기 |
| Q10 | 카드 탭 시 아무 반응 없음 vs 안내 | HTML과 동일: 흔들림 + 토스트 | 사용성 테스트로 검증 |
| Q11 | 속도 기반 확정(플링) 허용 | 미허용(HTML과 동일: 거리 기준만) | 제스처 감도 |
| Q12 | 일본어 카드 `note`(한자 동원어) 사용 범위 | 해당되는 카드에만 | 콘텐츠 작성량 |

---

## 부록 A. HTML 상수 → Kotlin 상수

```kotlin
object CardGesture {
    val TapSlop = 8.dp
    val AxisLock = 12.dp
    const val AxisRatio = 1.3f
    const val CommitFraction = 0.20f
    val CommitMin = 56.dp
    val CommitMax = 96.dp
    const val FollowFactor = 0.8f           // translateX = dx * 0.8
    const val RotationDivisor = 30f         // rotateZ = dx / 30
    const val StampFullAt = 65f             // alpha = min(1, |dx| / 65)
    const val RiseFullAt = 120f             // p = min(1, |dx| / 120)
    val StackOffset1 = 12.dp;  const val StackScale1 = 0.94f
    val StackOffset2 = 24.dp;  const val StackScale2 = 0.88f
    const val FlightMillis = 240;   val FlightEasing = CubicBezierEasing(.4f, 0f, .6f, 1f)
    const val FlightRotation = 18f; const val FlightTravel = 1.3f; const val FlightAlpha = 0.4f
    const val RiseMillis = 280;     val RiseEasing = CubicBezierEasing(.2f, .8f, .2f, 1f)
    const val NudgeMillis = 420
    const val StripVisibleMillis = 4_000L
    const val StripFadeMillis = 250
    const val MaxSessionSize = 10
}
```

| HTML 위치 | Kotlin |
|---|---|
| `app.js` `bindSwipe` | `CardGestureStateMachine` + `CardStack` |
| `app.js` `fling` | `CardStackState.flyOut(direction)` |
| `app.js` `answerFlash` | `AnswerStrip` 컴포저블 + `StripController` |
| `domain.js` `rate/undo/skip/plan/start` | `ReviewScheduler`, `SessionPlanner`, `SessionReducer`, 유스케이스 |
| `styles.css` 토큰 | `HannunColors`, `HannunShapes`, `HannunTypography` |
| `browser-check.cjs` | E2E-01~10, UI-*, GES-* |

## 부록 B. 카드 JSON 스키마(요약)

```json
{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "type": "object",
  "required": ["id", "revision", "category", "korean_text", "image", "audio", "focus", "l10n"],
  "properties": {
    "id": { "type": "string", "pattern": "^[a-z0-9_]{2,40}$" },
    "revision": { "type": "integer", "minimum": 1 },
    "category": { "enum": ["DAILY", "TRANSPORT", "SHOPPING", "FOOD", "SIGHTS"] },
    "korean_text": { "type": "string", "minLength": 1, "maxLength": 20 },
    "image": { "type": "string" },
    "audio": { "type": "string" },
    "focus": { "type": "array", "items": { "type": "number", "minimum": 0, "maximum": 1 }, "minItems": 4, "maxItems": 4 },
    "l10n": {
      "type": "object",
      "minProperties": 1,
      "additionalProperties": {
        "type": "object",
        "required": ["meaning", "context", "phrase", "alt", "status"],
        "properties": {
          "meaning": { "type": "string", "maxLength": 40 },
          "context": { "type": "string", "maxLength": 160 },
          "phrase": { "type": "object", "required": ["ko", "text"] },
          "alt": { "type": "string", "maxLength": 160 },
          "note": { "type": ["string", "null"], "maxLength": 120 },
          "reading": { "type": ["string", "null"], "maxLength": 40 },
          "status": { "enum": ["draft", "reviewed", "published"] },
          "reviewed_by": { "type": "string" },
          "reviewed_at": { "type": "string", "format": "date" }
        }
      }
    }
  }
}
```
추가 검증(스키마로 표현 불가): `focus`의 `x+w ≤ 1`, `y+h ≤ 1`, `w,h > 0`; 이미지 4:3 비율 허용 오차; 로케일 커버리지.
