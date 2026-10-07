# 한눈 HANNUN — 모바일 화면설계서

버전 0.2 · 2026-10-07 · 대상: 디자이너·모바일 개발자·QA

기준 문서: [통합 PRD·SRS](PRD-SRS.md). 이 문서는 와이어프레임과 클릭 프로토타입을 만들기 위한 화면 단위 명세다. 설명은 한국어로 작성하고 **실제 앱 UI는 영어**로 제공한다. 한국어는 간판 원문과 학습 문구에 사용한다. 사진·문구 예시는 설계용이며 실제 배포 콘텐츠는 별도 검수한다.

시각 방향: [브랜드 문서](BRAND.md)의 Paper & forest. [조작 가능한 HTML](design/index.html)과 [디자인 시스템](design-system/index.html)을 함께 제공한다. 홈의 브랜드 표기는 `hannun.`이다. 기존 화면 구조에 이 브랜드와 실제 시안의 문구·토큰을 적용한다.

HTML에는 원본 요구사항의 100장 콘텐츠 대신 생성 사진 3장이 포함된다. 홈에서 바로 디자인을 확인할 수 있으며 온보딩은 미리보기·설정에서 진입한다. 실제 분석·메일 신고·콘텐츠 갱신은 연결하지 않는다. 음성은 Typecast로 미리 생성한 파일이 있으면 우선 재생하고, 준비 전에는 설치된 한국어 시스템 음성을 사용한다. 차이는 [프로토타입 안내](design/README.md)에 명시했다. 아래의 10장·검수 음성·갱신 요구는 실제 MVP 기준을 유지한다.

## 1. 화면 설계의 기준

- 한 번에 간판 한 장에 집중한다. 사진 → 뜻 확인 → 자기평가 순서로 시선을 유도한다.
- 왼쪽은 `Study again`, 오른쪽은 `I know this`로 정한다. 정오답 점수나 매칭 표현은 쓰지 않는다. 기존 질문 미응답에 따른 제품 기본값이다.
- 기본 세션은 최대 10장이다. 홈의 학습·복습 수는 선택한 범주 기준이다.
- 사진을 넘기는 영역과 해설을 스크롤하는 영역을 분리해 오작동을 줄인다.
- 하단 탭 바 없이 홈을 허브로 사용한다. 학습 중에는 설정·다른 범주로 직접 이동하지 않는다.
- 개인정보 분석 선택은 온보딩 마지막 화면에 포함한다. 기본 OFF이며 시작 버튼을 방해하지 않는다. 분석 서비스 준비 전에는 이 항목을 숨기고 수집하지 않는다.

### 1.1 공통 배치와 시각 요소

| 항목 | 설계 기준 |
|---|---|
| 기준 프레임 | 390×844 논리 단위, iOS safe area와 Android 시스템 영역은 OS 값 사용 |
| 추가 확인 프레임 | 360×640 작은 화면, 본문 글자 200% 환경 |
| 좌우 여백 | 20, 좁은 화면은 16 |
| 간격 | 4·8·12·16·24·32 배수 사용 |
| 헤더 | 기본 56 높이, 뒤로/닫기·제목·보조 동작 배치 |
| 버튼 | 높이 최소 52, 보조 아이콘 조작 영역 최소 48×48 |
| 텍스트 | 제목 24/32, 본문 16/24, 보조 14/20; OS 글자 확대 반영 |
| 학습 문구 | 한국어 원문 28/36 시작, 두 줄 이상은 줄바꿈 허용 |
| 카드 | 반경 20, 옅은 테두리, 사진 원본 비율 유지, 기본 crop 금지 |
| 색상 역할 | 밝은 중립 배경·짙은 본문, 왼쪽 따뜻한 강조색·오른쪽 차가운 강조색; 라벨·아이콘 병행 |
| 대비 | 본문 4.5:1 이상, 실제 디자인 색상 확정 후 측정 |
| 고정 영역 | 학습 헤더·하단 평가 버튼, 나머지는 가용 공간에 배치 |
| 작은 화면 | 사진 기본 높이를 줄이고 본문 영역 스크롤 허용; 평가 버튼은 가리지 않음 |

수치는 초기 와이어프레임 기준이다. 고정 높이로 텍스트를 자르지 않는다. 해설이 길거나 글자 확대를 사용하는 경우 사진 최소 높이 140을 유지하고 가운데 콘텐츠만 세로로 스크롤한다. 스크롤 중 사진은 좌우로 넘겨지지 않는다.

## 2. 화면 목록과 이동

| ID | 화면/상태 | 유형 | 진입 |
|---|---|---|---|
| S00 | 시작 로딩·복구 | 전체 화면 | 앱 실행 |
| S01 | 환영·대상 안내 | 전체 화면 | 최초 실행 |
| S02 | 학습 방법 | 전체 화면 | S01 Continue |
| S03 | 시작·분석 선택 | 전체 화면 | S02 Next |
| S10 | 홈 | 전체 화면 | 온보딩 종료, 세션 나가기 |
| S20 | 간판 학습 / 뜻 숨김 | 전체 화면 | 학습·복습·이어하기 |
| S21 | 간판 학습 / 뜻 펼침 | S20의 상태 | Show meaning |
| S22 | 사진 확대 | 전체 화면 모달 | 사진 탭 |
| S23 | 학습 나가기 | 확인 다이얼로그 | 닫기·시스템 뒤로 |
| S24 | 세션 바꾸기 | 확인 다이얼로그 | 진행 중 새 세션 요청 |
| S25 | 오류 신고 | 하단 시트 | 카드 메뉴 |
| S30 | 세션 결과 | 전체 화면 | 마지막 카드 평가 |
| S40 | 설정 | 전체 화면 | 홈 설정 |
| S41 | 진도 초기화 확인 | 확인 다이얼로그 | 설정 Reset progress |
| S42 | 개인정보 안내 | 전체 화면 | 온보딩·설정 Privacy |

```mermaid
flowchart TD
  S00[시작] -->|최초 실행| S01[환영]
  S01 --> S02[학습 방법]
  S02 --> S03[시작 선택]
  S03 --> S10[홈]
  S00 -->|기존 사용자| S10
  S10 -->|학습 / 복습 / 이어하기| S20[간판 카드]
  S20 -->|뜻 보기| S21[해설 펼침]
  S21 -->|뜻 숨기기| S20
  S20 --> S22[사진 확대]
  S21 --> S22
  S22 -->|닫기: 이전 상태 복원| S20
  S20 -->|평가: 다음 카드| S20
  S21 -->|평가: 뜻 숨긴 다음 카드| S20
  S20 -->|마지막 평가| S30[세션 결과]
  S21 -->|마지막 평가| S30
  S30 -->|마지막 평가 취소| S20
  S30 -->|홈 / 다음 세션| S10
  S20 --> S23[나가기 확인]
  S23 -->|저장 후 나가기| S10
  S10 --> S40[설정]
```

확대 모달 닫기는 실제로 S20 또는 S21 중 진입한 상태로 복원한다. 다이어그램의 S20 화살표는 학습 화면으로 돌아가는 대표 경로다. 오류 신고와 개인정보 안내는 진입 화면으로 복귀한다.

## 3. S00 — 시작

중앙에 워드마크 `hannun.`, 하단에 로컬 콘텐츠 준비 표시를 배치한다. 정상 진입에서는 별도 탭이 필요 없다. 온라인 갱신 완료를 기다리지 않는다.

| 상태 | 표시와 동작 |
|---|---|
| 정상 | 로컬 진도·팩 확인 후 최초 사용자는 S01, 기존 사용자는 S10 |
| 기본 팩 복구 가능 | `Preparing your signs…`, 기본 팩으로 복구 후 홈 |
| DB 열기 실패 | `We couldn’t open your progress.` / Retry / Contact support; 자동 초기화 금지 |
| 복구 불가 | 학습 시작 버튼 대신 Retry·문의 제공 |

강제 종료 뒤에는 홈의 Resume 카드로 이어한다. 사용자 의사 없이 곧바로 학습 화면에 진입하지 않는다.

## 4. S01~S03 — 온보딩

상단 1/3·2/3·3/3 진행 표시, 중앙 예시 또는 설명, 하단 주 버튼 순서다. S02·S03의 뒤로는 이전 단계로 돌아간다. 중간 종료 시 다음 실행에서 저장된 단계로 복귀한다.

| ID | 표시 문구 | 요소·동작 |
|---|---|---|
| S01 | `Read the signs. Explore Korea.` / `For learners who can already read a little Hangul.` | 예시 간판 사진, `Learn what everyday signs mean.` 설명, Continue → S02 |
| S02 | `Look. Reveal. Swipe.` | 예시 사진과 세 단계 설명: `Try reading the highlighted words.` → `Tap to see the meaning and hear Korean.` → `Swipe left to study again, right if you know it.`; Next → S03 |
| S03 | `Ready for your first 10 signs?` / `No account needed. Learn at your own pace.` | `Share anonymous usage data` 기본 OFF, `Optional. You can change this in Settings.`, Privacy 링크, `Let’s start` → S10 |

S02의 데모는 진도를 저장하지 않는다. 화살표와 좌우 문구를 모두 보여주고 성공·실패 피드백을 사용하지 않는다. S03에서 버튼을 누르면 온보딩 완료와 선택한 설정을 저장한다. 실제 카드는 홈에서 시작한다.

## 5. S10 — 홈

```text
┌──────────────────────────────────┐
│ hannun.                  Settings│
│ Understand everyday signs        │
│                                  │
│ [All] [Food & cafés] [Shopping]   │
│ [Transport] [Everyday signs]      │
│                                  │
│ Today’s signs                    │
│ 10 signs · About 3 minutes        │
│ 3 reviews + 7 new                 │
│ [        Start learning        ] │
│                                  │
│ Reviews due                  3   │
│ [         Review now           ] │
│                                  │
│ Your progress                    │
│ 24 of 100 signs explored          │
└──────────────────────────────────┘
```

| 요소 ID | 내용 | 동작·조건 |
|---|---|---|
| H01 | Settings 아이콘+접근성 이름 | S40 |
| H02 | 범주 칩 5개 | 단일 선택, 마지막 선택 저장, 홈 카드 수 갱신; 여러 줄 배치 |
| H03 | Today’s signs | `min(10, 기한 복습+미학습)`장, 예상 3분은 10장 기준이며 약 N×18초로 분 단위 올림 |
| H04 | Start learning | 범주와 today 모드로 세션 생성 → S20 |
| H05 | Reviews due N | 선택 범주에서 기한이 된 카드 수, 전체 복습 예정 수와 구분 |
| H06 | Review now | 최대 10장의 due-only 세션 → S20 |
| H07 | Your progress | 활성 팩 전체에서 평가 이력이 있는 고유 카드 수/활성 카드 수; 범주 선택과 무관 |
| H08 | Resume 카드 | 미완료 세션이 있을 때 H03 위 표시; `Food & cafés · 4 of 10 completed`와 Resume |

**상태별 홈**

| 상태 | 표시·버튼 |
|---|---|
| 첫 방문 | 진도 0, 복습 0, Start learning 강조 |
| 미완료 세션 있음 | Resume가 최우선 주 버튼, Start learning·Review now는 보조 스타일; 기존 세션 범주도 표시 |
| 기한 복습 0 | `No reviews due today.`; Review now 대신 `Start learning` 텍스트 링크, today도 0이면 링크 숨김 |
| today 0 | `You’re all caught up.` / `Review dates are based on your last ratings.` / `Practice again`으로 활성 범주 전체 카드 세션 생성 |
| 범주 카드 0 | `No signs in this category yet.` / Choose another category; 시작 비활성 |
| 오프라인 | 비차단 보조 문구 `Offline — downloaded signs are ready.` |

미완료 세션은 앱 전체에서 하나만 유지한다. 범주를 바꿔도 Resume 세션 자체는 바뀌지 않는다. 새 학습 요청 시 S24를 사용한다. 홈 복귀 시 수치를 다시 계산한다.

## 6. S20·S21 — 핵심 학습 화면

```text
┌──────────────────────────────────┐
│ Close        3 of 10       More   │
│ ━━━━━━━───────────────────────   │
│ Food & cafés                     │
│ ┌──────────────────────────────┐ │
│ │                              │ │
│ │       실제 간판 사진          │ │
│ │       [포장 가능] 강조        │ │
│ │                              │ │
│ └──────────────────────────────┘ │
│ Tap photo to zoom                │
│ [Show meaning]       [Listen]    │
│                                  │
│ (펼침) 포장 가능                 │
│ Takeout available                │
│ You can order food to take away. │
│                                  │
│ ← Study again      I know this → │
│ [ Study again ]   [ I know this ]│
│              Undo                │
└──────────────────────────────────┘
```

### 6.1 요소·레이아웃

| 요소 ID | 배치·표시 | 동작 |
|---|---|---|
| L01 | 헤더 왼쪽 Close | S23, 음성 정지 |
| L02 | `3 of 10`와 진행 바 | 숫자는 현재 카드 순번, 진행 바는 저장 완료 평가 수/유효 예정 수 |
| L03 | 헤더 오른쪽 More | `Report a problem` → S25 |
| L04 | 범주 라벨 | 읽기 전용, 실제 카드의 범주 표시 |
| L05 | 중앙 사진 카드 | 전체 사진 contain, 학습 영역 테두리, 탭 → S22, 가로 드래그 → 평가 |
| L06 | Show meaning / Hide meaning | S20↔S21, 다음 카드에서는 항상 S20 |
| L07 | Listen 아이콘+라벨 | 원문 음성, S20에서도 사용 가능; 재생 중 Stop으로 변경 |
| L08 | S21 해설 영역 | 원문·영어 뜻·상황 두 문장 이하, 세로 스크롤 가능 |
| L09 | 하단 왼쪽 Study again | 왼쪽 평가, 다음날 복습 예정 |
| L10 | 하단 오른쪽 I know this | 오른쪽 평가, PRD의 3·7·14·30일 규칙 |
| L11 | 하단 Undo | 마지막 유효 평가 하나 취소, 첫 카드·취소 직후·앱 재시작 직후 비활성 |

상단 헤더와 하단 평가 영역은 화면 안에 고정한다. 사진 아래 해설을 펼쳐도 사진을 완전히 없애지 않는다. 우측 카드 끝에 다음 사진을 살짝 노출하는 장식은 사용하지 않는다. 사용자는 현재 사진에 집중한다.

### 6.2 입력과 상태 전이

| 상태 | 가능한 조작 | 결과 |
|---|---|---|
| ready-hidden | 사진, 뜻, 음성, 평가, 취소, 닫기, 메뉴 | 해당 화면·상태 진입 |
| ready-revealed | 위와 같음 + 해설 스크롤 | 세로 스크롤은 평가하지 않음 |
| dragging-left/right | 가로 드래그·손 떼기 | 25% 이상이면 saving, 미만이면 원위치 |
| saving | 평가·취소·닫기·메뉴 비활성 | 저장 성공 후 다음 카드 또는 결과; 실패하면 같은 카드 |
| save-error | Retry, Stay here | Retry는 원래 평가 방향으로 재시도, Stay here는 ready로 복귀 |
| image-error | Retry image, Skip sign, 닫기, 신고 | 의미·평가 비활성; Skip은 학습 수 미포함 |
| undo-saving | 모든 상태 변경 조작 비활성 | 성공하면 직전 카드의 뜻 숨김 상태; 실패하면 현재 화면 유지 |

음성은 드래그 시작, 평가 버튼 탭, 확대, 닫기, 앱 백그라운드 진입 시 정지한다. 이미지 영역 안에서 가로 이동이 12 이상이고 `abs(dx) > 1.3 × abs(dy)`이면 카드 드래그로 잠근다. 기준 이전에는 탭 판별을 유지한다. 임계값은 사진 카드 너비의 25%이며 속도만으로 확정하지 않는다. 드래그가 시작되면 사진 탭 이벤트를 발생시키지 않는다.

해설 영역과 버튼·헤더에서 시작한 드래그는 평가 제스처가 아니다. 이동 중 왼쪽에는 `Study again`, 오른쪽에는 `I know this` 배지를 표시한다. 저장 완료 전에는 화면 밖으로 카드를 제거하지 않는다. 성공 후 180~240ms 전환을 기본값으로 하고 동작 줄이기 설정에서는 짧은 페이드로 바꾼다.

첫 실전 카드 위에 한 번만 `Swipe the photo or use the buttons below.` 힌트를 표시한다. 첫 유효 평가 후 사라진다. 강제 튜토리얼이나 자동 넘김은 없다. 오른쪽 버튼이 시각적으로 더 정답처럼 보이지 않도록 좌우 버튼 크기·강도를 동일하게 한다.

### 6.3 진행 수와 실행 취소

첫 카드 헤더는 `1 of 10`, 진행 바는 0/10이다. 2장을 평가하면 세 번째 카드 `3 of 10`, 진행 바 2/10이다. 손상 카드를 제외해 유효 예정 수가 줄면 분모도 줄이고 `1 sign skipped` 보조 안내를 보여준다.

실행 취소는 **연속 되감기 기능이 아니다**. 취소 성공 직후에는 Undo를 비활성화하며, 복원된 카드를 다시 평가하면 그 평가 하나를 취소할 수 있다. 복원된 카드는 뜻을 숨기고 음성을 자동 재생하지 않는다. 재시작 후에도 진도는 복원되지만 실행 취소 권한은 복원하지 않는다.

## 7. 보조 화면과 다이얼로그

### S22 — 사진 확대

검은 배경, 상단 Close, 중앙 전체 사진, 하단 `Pinch to zoom. Drag to move.`를 제공한다. 확대 1~4배, 두 번 탭으로 2배/원본 전환, 손가락으로 이동한다. 이 화면의 좌우 이동은 사진 이동이며 평가하지 않는다. 학습 영역 테두리를 유지하고 번역을 새로 보여주지 않는다. 닫기·시스템 뒤로는 확대값을 초기화하고 진입한 카드와 해설 펼침 상태를 복원한다.

### S23 — 학습 나가기

제목 `Save and leave?`, 본문 `Your completed signs are saved. You can resume this session from Home.`. 주 버튼 `Save & leave` → 홈, 보조 `Keep learning` → 현재 카드. 저장된 평가만 유지하고 현재 미평가 카드에는 평가를 생성하지 않는다. 밖 터치·시스템 뒤로는 Keep learning과 같다. 홈을 거쳐 재진입하면 Undo는 사용할 수 없다.

### S24 — 미완료 세션 바꾸기

제목 `Start a new session?`, 본문 `Your ratings will stay saved, but this unfinished session will be replaced.`. 주 버튼 `Resume previous` → 기존 세션, 보조 버튼 `Start new` → 요청한 새 세션. Start new를 누르면 기존 세션을 abandoned로 종료하고 저장된 평가·복습 일정은 유지한다. Cancel 또는 밖 터치는 홈에 남는다.

### S25 — 오류 신고 시트

제목 `Report a problem`. 단일 선택 목록: `Wrong meaning`, `Wrong Korean text`, `Audio issue`, `Photo issue`, `Other`. 초기값은 미선택이며 `Open email`은 선택 후 활성화한다. 하단 `Card reference: …`와 `Copy details`를 제공한다.

Open email은 문의 주소, 제목 `Hannun — Card issue`, 본문에 카드 ID·revision·팩 버전·선택 유형·앱 버전을 넣어 기기 메일 작성 화면을 연다. 사용자는 메일 앱에서 자유 내용을 입력하고 제출한다. 시트에는 별도 자유 입력칸을 만들지 않는다. 앱으로 돌아오면 원래 카드 상태를 유지하고 음성을 정지 상태로 둔다. 메일 전송 여부를 확인할 수 없으므로 `Report sent`를 표시하지 않는다.

메일 작성 화면을 열 수 없으면 `Email isn’t available on this device.`와 문의 주소·Copy details를 표시한다. 오프라인에서는 `You may need a connection to send your email.`을 보조 안내한다. 문의 주소는 출시 전 실제 값으로 교체한다.

## 8. S30 — 세션 결과

```text
┌──────────────────────────────────┐
│ Session complete                 │
│ You explored 10 signs.           │
│                                  │
│ I know this                 6    │
│ Study again                 4    │
│                                  │
│ 4 signs to revisit tomorrow.     │
│ Signs marked “I know this” will   │
│ return later for review.         │
│                                  │
│ [         Next session         ] │
│ [         Back to Home         ] │
│ Undo last swipe                  │
└──────────────────────────────────┘
```

| 요소 | 규칙 |
|---|---|
| 학습 수 | 유효 평가 수, 좌우 합계와 같음; 정답률·합격·숙련 완료 표현 없음 |
| 복습 안내 | 왼쪽 N>0일 때 `N signs to revisit tomorrow.`; 0이면 `Your next reviews are scheduled.` |
| 제외 수 | 있을 때 `N signs were skipped and weren’t counted.` |
| Next session | 같은 범주·같은 모드에 제공할 카드가 있을 때만 표시, 새로운 세션 ID로 시작 |
| Back to Home | 결과 확인을 마치고 홈 복귀, Undo 권한 종료 |
| Undo last swipe | 결과 화면에 머무르는 동안만 활성; 마지막 평가를 되돌리고 S20으로 이동 |

practice 모드는 다음 세션에서 이전 세션의 카드를 다시 포함할 수 있으므로 버튼을 `Practice again`으로 표시한다. today·review 모드는 변경된 기한에 따라 이미 평가한 카드가 당일 다시 나오지 않는다. 다음 카드가 없으면 `You’re done for now.`와 Back to Home을 주 버튼으로 표시한다.

마지막 평가 시 세션은 `result_pending`으로 저장하고 앱 실행 중 결과를 표시한다. 홈/다음 세션으로 이동하면 `completed`로 종료하고 완료 분석 이벤트를 한 번 기록한다. 결과에서 취소하면 `active`로 되돌린다. result_pending 상태에서 앱이 종료되면 다음 실행 시 완료 상태로 정리하고 홈에 들어간다. 이 경우 Undo는 제공하지 않는다. 완료 이벤트는 session_id로 중복 방지한다.

평가한 카드가 0장이고 모두 손상·철회되면 결과 화면 대신 `No signs available` 복구 상태를 표시한다. 성공 아이콘이나 학습 완료 이벤트는 만들지 않는다.

## 9. S40~S42 — 설정·개인정보

| 영역 | 표시 | 동작 |
|---|---|---|
| 헤더 | Settings / Back | 홈 복귀 |
| Learning | `Explanation language: English` / `More languages are planned.` | 읽기 전용, 선택 드롭다운 없음 |
| Privacy | `Share anonymous usage data` | 서비스가 준비된 경우만 토글; OFF가 기본 |
| Privacy | Privacy information | S42 |
| Your progress | `Progress is stored on this device. It may be lost if you uninstall the app or change devices.` | 안내 |
| Your progress | Reset progress | S41 |
| Content | 설치된 콘텐츠 버전 / Check for updates | 갱신 상태 표시·수동 확인 |
| Help | Contact support | 문의 메일 작성, 불가 시 주소 복사 |
| About | 앱 버전 | 읽기 전용 |

**S41:** 제목 `Reset your progress?`, 본문 `This removes your ratings, review schedule, and saved session from this device. Downloaded signs and privacy settings will stay.`. 빨간 파괴적 버튼 `Reset progress`, 보조 Cancel. 처리 중 중복 탭 차단. 성공 후 설정에 남아 `Progress reset.` 안내, 실패하면 기존 기록 유지와 Retry 제공.

**S42:** 제목 `Privacy information`. 로컬 진도, 선택적 분석의 필드·목적·보관 기간·처리 업체·철회와 삭제 문의 방법, 신고 메일의 처리 방식을 짧은 단락으로 제공한다. 가입 없이 학습 가능하다는 내용을 포함한다. 개인정보 본문은 오프라인에서도 열 수 있다. 업체와 기간이 정해지지 않은 상태에서 분석을 활성화하지 않는다.

**콘텐츠 갱신 상태:** Checking → Downloading(백분율, Cancel) → Preparing → Updated. 실패 시 `Couldn’t update signs. Your downloaded signs are still available.` / Retry. Preparing 단계의 Cancel은 비활성화한다. 학습 세션이 참조하는 팩은 유지하고 새 팩은 새 세션부터 사용한다. 저장 공간 부족은 `Not enough storage to update signs.`를 표시한다.

## 10. 공통 피드백·뒤로가기·접근성

| 상황 | 사용자 문구 | 처리 |
|---|---|---|
| 평가 저장 실패 | `Your rating wasn’t saved. Please try again.` | 같은 카드, Retry / Stay here |
| 취소 실패 | `Couldn’t undo your last rating.` | 현재 상태 유지, Retry |
| 사진 실패 | `This photo couldn’t load.` | Retry image / Skip sign |
| 음성 실패 | `Audio isn’t available for this sign.` | 카드 학습 유지, Listen 재시도 가능 |
| 복사 성공 | `Details copied.` | 짧은 상태 안내 |
| 철회·제외 | `This sign is no longer available. We skipped it.` | 평가 없이 다음 카드 |

성공을 뜻하는 초록 체크는 오른쪽 평가에 붙이지 않는다. 저장 실패는 사라지는 토스트만으로 알리지 않고 카드 안에 지속적으로 표시한다. 짧은 보조 알림은 약 3초 표시하고 중요한 정보는 화면에도 남긴다. 화면 읽기 도구에는 polite 상태 안내로 전달한다.

뒤로가기 우선순위는 현재 모달/시트 닫기 → 학습 나가기 확인 → 이전 전체 화면 순이다. saving 중에는 시스템 뒤로도 잠시 보류하며 저장 완료 후 재입력을 받는다. 홈의 시스템 뒤로는 OS 기본 동작을 따른다.

접근성 읽기 순서는 닫기 → 현재 순번 → 범주 → 사진 설명 → 뜻 보기 → 음성 → 펼친 해설 → Study again → I know this → Undo이다. 새 카드가 나오면 순번과 사진 설명에 초점을 이동한다. 숨긴 해설은 접근성 트리에도 넣지 않는다. 사진 설명에 정답 원문·번역을 포함하지 않는다. 확대 화면은 포커스를 가두고 닫기 후 원래 사진 요소로 돌려준다.

## 11. 와이어프레임·프로토타입 제작 목록

화면 이름은 `S20_Learn_Hidden_Default`처럼 ID·화면·상태로 작성한다. 각 프레임에는 요소 ID, 진입 조건, 탭 이동 대상, 표시 데이터, 예외 처리 주석을 붙인다. 공통 버튼·범주 칩·사진 카드·평가 바·진행 바·다이얼로그·알림은 재사용 컴포넌트로 만든다.

| 묶음 | 필요한 프레임 |
|---|---|
| 첫 실행 | S00 정상·실패, S01~03, 개인정보 안내 |
| 홈 | 첫 방문, 복습 있음, 이어하기 있음, today 없음, 범주 없음 |
| 학습 | 뜻 숨김, 뜻 펼침, 좌 드래그, 우 드래그, 저장 중, 저장 실패, 사진 실패, 음성 실패 |
| 모달 | 확대, 나가기, 새 세션 확인, 신고 선택·메일 불가 |
| 결과 | 정상, 복습 0, 다음 세션 없음, 제외 있음, 전부 제외 |
| 설정 | 기본, 분석 OFF·ON, 초기화 확인·실패, 콘텐츠 갱신 중·실패 |
| 반응형 | S10·S20·S21·S30의 360×640 및 큰 글자 버전 |

클릭 프로토타입에서 반드시 연결할 경로는 다음과 같다.

1. 최초 진입 → 영어 안내 → 홈 → 음식·카페 선택 → 뜻 확인 → 왼쪽 → 오른쪽 → 결과.
2. 뜻 확인 → 확대 → 닫기 → 원래 해설 상태 유지.
3. 평가 → Undo → 이전 카드 → 재평가 → 나가기 → Resume.
4. 마지막 평가 → 결과 → Undo last swipe → 다시 평가 → 홈.
5. 복습 0·today 0 → Practice again; 빈 범주 → 다른 범주.
6. 이미지 오류 → Skip → 분모 감소; 저장 실패 → Retry → 평가 한 번만 반영.
7. 진행 중 범주 변경·새 학습 → S24 → 기존 진도 유지.
8. 설정 → 초기화 확인 → Cancel / Reset; 신고 → 메일 불가 → 복사.

## 12. 화면 리뷰 인수 기준과 요구사항 연결

| 리뷰 기준 | 연결 요구사항 |
|---|---|
| 안내와 모든 실행 버튼은 영어, 학습 원문만 한국어 | 영어 MVP 결정 |
| 좌우 의미가 온보딩·학습·결과에서 일치 | FR-06, FR-11 |
| 1장도 동일한 화면으로 학습·결과 처리 가능 | FR-09 |
| 뜻 보기 없이 평가 가능하고 다음 카드 뜻은 숨김 | FR-04, FR-06 |
| 스와이프·버튼 결과가 같고 세로 스크롤은 평가하지 않음 | FR-06, NFR-05 |
| 확대에서 평가 불가, 닫기 후 카드·해설 상태 유지 | FR-03 |
| 미완료 세션·앱 재시작·결과 취소에 진도 모순 없음 | FR-07, FR-10 |
| 오프라인에서 사진·해설·발음·저장 가능 | FR-12 |
| 손상 카드는 학습 수에 포함되지 않음 | PRD 12절 |
| 작은 화면·큰 글자에서 평가 버튼과 해설 접근 가능 | NFR-05~08 |
| 분석 거부·메일 앱 없음·저장 실패의 대안이 명확 | FR-14~16 |

남은 디자인 결정은 최종 이름·로고·색상·실제 사진이다. 기능 흐름과 문구는 위 기본안으로 진행한다. 스와이프 의미를 사용자가 변경하면 온보딩·평가·복습·결과를 함께 수정한다. 화면설계서 완성은 실제 앱 구현이나 기기 테스트 완료를 의미하지 않는다.
