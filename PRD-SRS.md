# 한눈 HANNUN — 통합 PRD · SRS (Android)

문서 버전: 1.0 · 갱신일: 2026-10-14 · 상태: **구현 기준선** · 대상 플랫폼: Android

## 0. 기준 문서와 우선순위

| 문서 | 역할 |
|---|---|
| [HTML 프로토타입](design/index.html) · 단독 실행본 [HANNUN.html](HANNUN.html) | **화면·동작의 정답 기준.** 앱은 이 HTML과 같은 화면 구성·문구·인터랙션으로 개발한다 |
| 이 문서 (PRD·SRS) | 제품 목적, 기능·비기능 요구사항, 데이터·시스템 명세, 검증 기준 |
| [화면설계서](SCREEN-SPEC.md) | 화면별 요소·상태·제스처·디자인 토큰 수치 |
| [Typecast 제작 도구](tools/typecast/README.md) | 발음 음성 사전 생성 절차 |
| [새 간판 프롬프트](design/assets/NEW-SIGNS.md) | 추가 10장 사진 제작 지시 |

문서와 HTML이 다르면 **HTML의 동작을 따른다**. 단, HTML이 브라우저 시연을 위해 단순화한 부분(1.2절)은 이 문서의 명세를 따른다. 이 문서의 제품 수치와 일정은 검증 전 목표 가정이며 시장 조사 결과가 아니다. 작업명은 **한눈 HANNUN**이며 최종 서비스명은 상표 검토 후 확정한다.

### 0.1 이전 버전(0.4) 대비 주요 변경

| 항목 | 0.4 | 1.0 (현재 HTML 기준) |
|---|---|---|
| 플랫폼 | iOS·Android 공통(React Native 제안) | **Android 네이티브** (Kotlin + Jetpack Compose) |
| 뜻 확인 | 카드를 탭해 뒷면으로 뒤집은 뒤 평가 | **뒤집기 없음.** 앞면에서 바로 스와이프 → 넘긴 카드의 답이 카드 아래 **답 띠(Answer strip)**로 4초간 표시 |
| 카드 탭 | 정답 공개 | 정답을 공개하지 않음. 카드가 살짝 흔들리고 스와이프 안내 토스트 |
| 카드 더미 | 없음 | 다음 카드 2장이 실제 사진과 함께 뒤에 쌓여 보이고, 드래그 중 다음 카드가 올라옴 |
| 하단 조작 | Again / Got it, 카드 아래 Listen·Show meaning·More | `⋯(신고) · Again · 🔊(듣기) · Got it` 한 줄 |
| 시각 언어 | Paper & forest, 세리프 | **Neo-Seoul Pastel Pop**: 크림 배경, 흰 카드, 피치·민트·라벤더 알약 버튼, Plus Jakarta Sans |
| 범주 | 4범주(food_cafe 등) | 5개 칩: Travel essentials(전체) · Everyday needs · Getting around · Shopping · Food & orders (+ Places to visit 예정) |
| 음성 | Typecast 2 + Windows 음성 8 | **Typecast 지선(Jiseon) 10개 전부** |

## 1. 제품 정의

한국을 방문했거나 방문할 외국인이 한국 거리 간판 사진을 보고 뜻을 익히는 Android 학습 앱이다. 한글을 대략 읽을 수 있는 사용자가 여행 중 마주칠 글자를 ‘읽기’에서 ‘이해하고 행동하기’로 연결한다.

핵심 경험: **간판 한 장을 보고 뜻을 떠올린다 → 안다면 오른쪽, 모르면 왼쪽으로 넘긴다 → 넘긴 순간 답이 짧게 보이고 다음 카드가 바로 올라온다 → 모르는 카드는 다음날 복습한다.**

| 구분 | 결정 |
|---|---|
| 대상 | 한국 방문 예정·방문 중 외국인, 한글을 대략 읽음 |
| 핵심 자료 | 한국 거리·시설의 간판 사진. 외국인이 주로 가는 곳·가고 싶어 하는 곳 우선 |
| 핵심 조작 | 좌우 카드 스와이프(틴더형). 왼쪽 `Again`, 오른쪽 `Got it` |
| 정답 확인 | 스와이프 후 자동 표시되는 답 띠. 별도 정답 버튼·뒤집기 없음 |
| 설명 언어 | UI·해설 영어. 한국어는 간판 원문·예문에만 사용 |
| 계정 | 가입 없음. 기기 내 진도 저장 |
| 플랫폼 | Android 스마트폰, 세로 화면 고정 |
| 수익 모델 | MVP 무료, 광고·결제 없음 |

### 1.1 프로토타입이 보여주는 범위

HTML 프로토타입은 다음을 실제로 동작시킨다: 온보딩 3단계, 홈(범주·이어하기·복습·진도), 학습 카드(스와이프·버튼·키보드), 답 띠, 실행 취소, 사진 확대, 신고 시트, 결과(놓친 카드 다시 연습), 설정, 개인정보 안내, 로컬 진도 저장, Typecast 음성 재생.

### 1.2 HTML 시연용 단순화 — 앱에서는 이 문서를 따른다

| HTML | Android 앱 |
|---|---|
| `localStorage`에 JSON 저장 | Room(SQLite) 트랜잭션 저장 (9장) |
| 데스크톱 좌·우 패널(테마 선택, 화면 미리보기, “다음날 복습 체험”, “사진 오류 체험”) | **앱에 포함하지 않음.** 디버그 빌드 개발자 메뉴로만 제공 가능 |
| 폰 프레임·상태바·홈 인디케이터 그림 | 실제 시스템 바(edge-to-edge, 시스템 인셋 적용) |
| 신고는 카드 정보 복사만 | 메일 작성 Intent(`ACTION_SENDTO`) + 복사 대체 (FR-14) |
| 사진 10장 + 대기 10장 | 출시 콘텐츠 100장 이상 (8장) |
| WAV 파일 | 배포 시 동일 음성을 Opus/AAC로 변환 가능(음질 검수 후) |
| Plus Jakarta Sans를 Google Fonts에서 로드 | 폰트 파일을 앱에 번들(`res/font`), 한글은 Pretendard 번들 |
| `Lavender & mint` 대체 테마 | MVP는 `Peach & mint` 단일 테마 |

## 2. 문제, 가치, 목표

한글을 소리 내 읽어도 간판의 업종명·음식명·축약어·안내 표현을 이해하기 어렵다. 길에서는 긴 수업보다 짧은 뜻과 행동 힌트가 필요하다. 앱은 실제 사진의 맥락, 짧은 해설, 원어민 발음, 넘기는 동작으로 반복 부담을 낮춘다. 목적은 종합 한국어 교육이 아니라 **여행에 필요한 간판 이해력**이다.

| 목표 | 측정 | MVP 목표 가정 |
|---|---|---|
| 빠른 시작 | 첫 실행 → 첫 유효 스와이프 | 사용성 테스트 중앙값 60초 이하 |
| 첫 학습 완료 | 최초 10장 세션 완료 비율 | 베타 60% 이상 |
| 이해 향상 | 학습 전후 별도 간판 10개 뜻·행동 질문 | 평균 정답률 20%p 상승 |
| 반복 사용 | D7 학습 사용자 비율 | 베타 20% 이상 |

자기평가 `Got it` 비율을 학습 효과의 증거로 쓰지 않는다.

## 3. 사용자와 대표 시나리오

| 사용자 | 상황 | 필요한 경험 |
|---|---|---|
| 방문 예정자 | 출국 전 하루 3분 | 자주 볼 간판을 짧게 |
| 방문 중 여행자 | 이동 중, 연결 불안정 | 오프라인 학습 |
| 초급 학습자 | 한글은 읽지만 단어를 모름 | 강조 영역, 쉬운 뜻, 발음 |

대표 흐름: 홈에서 `Start learning` → ‘화장실’ 카드를 보고 뜻을 떠올린다 → 확신이 없어 왼쪽으로 넘긴다 → 카드가 날아가며 다음 카드(출구)가 더미에서 올라오고, 아래에 `화장실 Restroom` 답 띠가 뜬다 → 띠의 🔊로 발음을 다시 듣는다 → 계속 넘긴다 → 결과 화면에서 `Practice missed signs`로 놓친 카드만 다시 연습하거나 다음날 복습한다.

## 4. MVP 범위

**포함**: 온보딩, 범주 선택, 카드 학습(스와이프·버튼), 답 띠, 발음 재생, 사진 확대, 직전 평가 취소, 복습 일정, 10장 세션, 이어하기, 세션 결과·놓친 카드 연습, 기기 내 진도, 오프라인, 콘텐츠 갱신, 오류 신고, 진도 초기화, 개인정보 안내, 분석 동의(서비스 준비 시).

**후속**: 다국어 해설, 사용자 촬영·OCR·AI 해설, 계정·동기화, 지도·위치 추천·AR, 발음 평가, 유료화, iOS 버전, 다크 테마.

## 5. 화면과 상호작용 요약

자세한 배치·수치는 [화면설계서](SCREEN-SPEC.md). 화면 ID는 HTML의 `screen-label`과 같다.

| ID | 화면 | 핵심 |
|---|---|---|
| S01~S03 | 온보딩 | `A little Korean for the road.` → `Know it? Swipe. Unsure? Tap.` → `Ready when you need it.` / Skip 가능 |
| S10 | 홈 | `Find your way.` 사진 표지 카드 + `Start learning`, 범주 칩, 복습 카드, 진도 바, 이어하기 카드 |
| S20 | 학습 카드 | 상단 닫기·`n / N`+범주·Undo, 분할 진행 바, 쌓인 카드, 스와이프 칩, 답 띠, 하단 조작 줄 |
| S22 | 사진 확대 | 1~4배 핀치·드래그·더블탭, 평가 불가 |
| S23 | 학습 나가기 | `Save and leave?` |
| S24 | 새 세션 확인 | `Start a new session?` |
| S25 | 신고 시트 | 유형 선택 후 메일·복사 |
| S26 | 예문 다이얼로그 | `Use it out there` — 예문 한국어 + 영어 |
| S30 | 세션 결과 | 큰 숫자, `Ready for the next street.`, Got it / Again 집계, 놓친 카드 연습 |
| S40 | 설정 · S41 초기화 · S42 개인정보 | |

### 5.1 학습 인터랙션 규칙 (HTML 기준)

1. 카드 앞면만 존재한다: 범주 태그, 확대 버튼, 사진(학습 영역 피치색 테두리), 큰 한국어, 안내 `What does it mean? Swipe to check`.
2. **카드 탭은 정답을 열지 않는다.** 카드가 좌우로 0.42초 흔들리고 토스트 `Swipe right if you know it, left if not — the meaning pops up either way.`
3. 가로 드래그 중: 카드가 손가락을 0.8배로 따라가며 회전(dx/30°), 방향 스탬프(`AGAIN` 피치 / `GOT IT` 민트) 불투명도 증가, 바로 뒤 카드가 `translateY 12→0, scale 0.94→1`로 올라온다.
4. 확정 거리(카드 폭의 20%, 56~96dp) 이상에서 손을 떼면 카드가 화면 밖으로 0.24초간 날아가고 평가를 저장한다. 미달이면 원위치.
5. 저장 성공 직후 다음 카드가 `card-rise`(0.28초)로 올라오고, 카드 아래 칩 자리에 **답 띠**가 나타난다: 넘긴 카드의 작은 원형 사진(테두리 민트=Got it, 피치=Again) · 한국어 · 영어 뜻 · 🔊.
6. 답 띠는 **화면을 막지 않는다.** 표시 중에도 다음 카드를 바로 넘길 수 있고, 새 평가가 오면 새 띠로 교체된다. 4초 후 0.25초 페이드아웃되고 `← Not sure / I know it →` 칩으로 돌아간다.
7. 답 띠의 글자를 누르면 S26 예문 다이얼로그, 🔊를 누르면 넘긴 카드의 발음을 재생한다.
8. 세션의 마지막 카드를 넘기면 바로 결과(S30)로 이동하고 토스트로 `화장실 · Restroom` 형식의 마지막 답을 보여준다.
9. 하단 `Again`/`Got it` 버튼과 키보드·D-pad ←/→는 같은 날아가기 → 저장 → 답 띠 흐름을 탄다.
10. 상단 Undo는 직전 평가 하나를 되돌리고 답 띠를 지운다.
11. 하단 🔊는 현재(앞면) 카드의 발음을 재생/정지한다. 발음은 정답 노출이 아니다(한국어 원문은 이미 보임).

## 6. 기능 요구사항과 인수 기준

P0 = MVP 필수, P1 = 출시 후.

| ID | P | 요구사항 | 인수 기준 |
|---|---|---|---|
| FR-01 | P0 | 가입 없이 시작 | 신규 설치에서 로그인 없이 홈·학습 진입 |
| FR-02 | P0 | 범주 선택 | 5개 칩 단일 선택·저장, 범위 밖 카드 미출현, 빈 범주 안내 |
| FR-03 | P0 | 간판 카드 | 사진·학습 영역·한국어·진행 수 표시, 다음 2장 더미 표시, 로딩 실패 시 Retry image / Skip sign |
| FR-04 | P0 | 앞면 비공개 | 평가 전 영어 뜻·설명이 화면·접근성 트리에 없음. 카드 탭은 진도·정답 상태를 바꾸지 않음 |
| FR-05 | P0 | 답 띠 | 평가 저장 성공 시 넘긴 카드의 한국어·뜻·발음 버튼을 4초 표시, 입력을 막지 않음, 연속 평가 시 최신 카드로 교체, Undo 시 제거 |
| FR-06 | P0 | 발음 | 로컬 파일만 재생, 동시 재생 1개, 평가·이동·백그라운드 진입 시 정지, 실패 시 `This audio couldn’t play. Please try again.` |
| FR-07 | P0 | 좌우 자기평가 | 제스처·버튼·키가 같은 결과 저장, 한 동작에 평가 1건, 날아가는 중 추가 입력 무시 |
| FR-08 | P0 | 실행 취소 | 직전 1건의 진도·복습일·세션 커서·집계를 정확히 복원. 결과 화면에서도 가능 |
| FR-09 | P0 | 복습 일정 | 7장 규칙대로 갱신 |
| FR-10 | P0 | 세션 | 기본 10장, 부족하면 있는 만큼, 세션 내 중복 없음, 순서 고정 저장 |
| FR-11 | P0 | 이어하기 | 강제 종료 후 마지막 저장 상태의 다음 카드에서 재개(홈 Resume 카드 경유), Undo 비활성 |
| FR-12 | P0 | 결과 | 유효 평가 수 = Got it + Again, 건너뛴 수 별도 표시, `Practice missed signs (N)`, `Next session`/`Practice again`, `Back to Home` |
| FR-13 | P0 | 오프라인 | 비행기 모드에서 사진·뜻·음성·저장 정상 |
| FR-14 | P0 | 오류 신고 | 유형 5종 선택 후 메일 앱 작성 화면(카드 ID·revision·팩·앱 버전 포함), 메일 앱 없으면 주소·내용 복사 |
| FR-15 | P0 | 진도 초기화 | 확인 후 평가·세션·복습 삭제, 콘텐츠·설정 유지 |
| FR-16 | P0 | 분석 동의 | 기본 OFF, 거부해도 학습 가능. 서비스 미준비 시 항목 숨김 |
| FR-17 | P0 | 콘텐츠 갱신 | 검증된 팩만 원자적 활성화, 실패 시 기존 팩 유지 |
| FR-18 | P0 | 사진 확대 | 1~4배 핀치·드래그·더블탭 2배, 학습 영역 표시 유지, 평가 제스처 비활성, 닫으면 카드 상태 유지 |
| FR-19 | P1 | 추가 설명 언어 | 언어별 대체값·누락 검증 |
| FR-20 | P1 | Places to visit 범주 | 대기 카드 10장 사진 확보 후 활성화 |

## 7. 학습·복습 규칙 (`design/domain.js`와 동일)

| 평가 | 상태 | 다음 복습 |
|---|---|---|
| 왼쪽 Again | 연속 알아요 0 | 다음 현지 날짜 |
| 오른쪽, 연속 1회 | 1 | +3일 |
| 연속 2회 | 2 | +7일 |
| 연속 3회 | 3 | +14일 |
| 연속 4회 이상 | 증가 | +30일 |

- 날짜는 기기 현지 시간대 `YYYY-MM-DD`(`java.time.LocalDate`)로 저장·비교한다.
- `today` 모드: 선택 범주에서 기한 지난 복습(오래된 순) → 새 카드(셔플) 최대 10장.
- `review` 모드: 기한 카드만. `practice` 모드: 범주 전체 또는 지정 카드(놓친 카드).
- 오늘 할 카드가 없으면 홈 표지가 `Keep the signs fresh in your mind.` / `Practice again`으로 바뀐다.
- 사진 확대·발음·답 띠·예문 열람은 진도를 바꾸지 않는다.
- 도메인 규칙은 `design/domain.test.cjs`의 테스트 사례를 Kotlin 단위 테스트로 그대로 옮겨 동일성을 보장한다.

## 8. 콘텐츠 명세와 운영

### 8.1 현재 콘텐츠

| 상태 | 카드 |
|---|---|
| 활성 10장 | 화장실 Restroom · 출구 Exit · 편의점 Convenience store · 약국 Pharmacy · 입구 Entrance · 지하철 Subway · 환승 Transfer · 계산대 Checkout · 포장 Takeout / to go · 버스정류장 Bus stop |
| 대기 10장 (사진 제작 중, `pending:true`) | 한복 대여 · 찜질방 · 노래방 · 치킨 · 시장 · 카페 · 매표소 · 관광안내소 · 환전 · 화장품 |

대기 카드는 [NEW-SIGNS.md](design/assets/NEW-SIGNS.md) 프롬프트로 사진을 만든 뒤 학습 영역 좌표를 맞추고 Typecast 음성을 생성하면 활성화한다. 출시 콘텐츠는 서로 다른 학습 문구 기준 **100장 이상**, 범주별 최소 15장. 외국인이 주로 방문하거나 방문을 희망하는 장소(관광지·쇼핑·음식·교통·숙박·생활) 간판을 우선한다.

### 8.2 카드 필드

| 필드 | 규칙 | HTML 대응 |
|---|---|---|
| card_id | 불변 문자열/UUID | `id` |
| revision | 수정 시 증가 | — |
| category | `daily` / `transport` / `shopping` / `food` / `sights` | `category` |
| korean_text | 사진 속 학습 문구 정확 전사 | `text` |
| meaning_en | 짧은 영어 뜻 | `meaning` |
| context_en | 여행 상황·행동, 1~2문장 | `context` |
| phrase_ko / phrase_en | 바로 쓸 수 있는 한국어 예문과 번역 | `cue` / `cueMeaning` |
| image_asset | 팩 내 경로, 4:3, 크기·체크섬 | `image` |
| focus_region | 0~1 정규화 [x, y, w, h] | `focus` |
| alt_en | 정답을 노출하지 않는 사진 설명 | `alt` |
| audio_asset | 검수된 한국어 발음 파일 | `audio-manifest.js` |
| audio_provider / voice_id | `Typecast` / `tc_6a4f2130d153a5cac8e19996`(지선) | manifest |
| rights_record | 확보 경로·허락 근거(배포 팩 제외) | `PROVENANCE.md` |
| review_status | draft / reviewed / published / withdrawn | `pending` |

### 8.3 사진

- 시안 사진은 AI 생성 가상 장면이다. 실제 사업장 사진으로 표시하지 않는다. 출시 전 실제 촬영·권리 확보 사진으로 교체하거나, 생성 이미지 사용 정책을 확정한다.
- 간판 글자가 정확해야 하며 다른 읽히는 글자·실제 상호·로고·전화번호·얼굴·차량 번호가 없어야 한다.
- 4:3 가로, 간판이 가운데 약 60% 폭. 카드에서는 `cover`로 채운다.

### 8.4 음성

- [Typecast 제작 도구](tools/typecast/README.md)로 **제작 단계에서** 생성한다: 음성 지선(Jiseon, `tc_6a4f2130d153a5cac8e19996`), 모델 `ssfm-v30`, 언어 `kor`, Smart Emotion, 속도 0.85, WAV.
- 현재 활성 10장 모두 Typecast 파일이다(`design/assets/audio/manifest.json`에 원문·설정·SHA-256 기록).
- 앱은 TTS API를 **실시간 호출하지 않는다.** API 키는 앱에 포함하지 않는다. 시스템 TTS로 대체하지 않는다.
- attribution `source=api-page`, `generated_by=codex`를 manifest에 유지한다. Typecast 이용약관상 상업 배포 조건을 출시 전 확인한다.

### 8.5 편집 흐름

사진 확보 → 전사·해설·예문 작성 → 학습 영역 지정 → Typecast 음성 생성 → 한국어·영어·권리 검수 → 스키마 검증 → 테스트 팩 → 발행. MVP는 저장소의 JSON·이미지·음성으로 운영하고 관리자 웹은 만들지 않는다.

## 9. 시스템 구조 (Android)

### 9.1 기술 결정

| 영역 | 결정 |
|---|---|
| 언어 / UI | Kotlin, Jetpack Compose, Material 3 위에 HANNUN 커스텀 테마 |
| 최소·대상 SDK | minSdk 26 (Android 8.0), targetSdk 최신 안정 버전 (착수 시 확정) |
| 구조 | 단일 Activity, Navigation Compose, MVVM(ViewModel + StateFlow), 단방향 데이터 흐름 |
| 모듈 | `:app`, `:core:domain`(순수 Kotlin, 복습·세션 규칙), `:core:data`(Room·콘텐츠 팩), `:core:audio`, `:feature:home`, `:feature:learn`, `:feature:result`, `:feature:settings` |
| 저장 | Room(진도·세션·평가 이벤트), DataStore Preferences(온보딩·범주·동의) |
| 이미지 | Coil, 팩 로컬 파일 |
| 음성 | Media3 ExoPlayer 단일 인스턴스, 오디오 포커스 처리 |
| 제스처 | Compose `pointerInput` + `Animatable` (드래그·날아가기·더미 상승), `graphicsLayer` 회전·스케일 |
| 확대 | `transformable` 1~4배 + 더블탭 |
| 갱신 | WorkManager(네트워크 연결 시), OkHttp, SHA-256 검증 |
| DI | Hilt |
| 테스트 | JUnit(도메인), Room in-memory, Compose UI Test, Macrobenchmark |

### 9.2 데이터 모델

| 엔터티 | 주요 필드 |
|---|---|
| ContentPack | pack_id, version, schema_version, manifest_hash, installed_at, status |
| Card | card_id, revision, pack_version, category, 텍스트·에셋·focus |
| CardProgress | card_id, consecutive_known, due_date, last_rating, last_reviewed_at |
| Session | session_id, pack_version, mode(today/review/practice), category, ordered_card_ids, cursor, skipped, status(active/result_pending/completed/abandoned), started_at, completed_at |
| RatingEvent | event_id, session_id, card_id, direction, previous_progress(JSON), created_at, undone_at |
| Settings | onboarding_step, onboarded, analytics_consent, selected_category |

평가 저장은 하나의 Room 트랜잭션에서 RatingEvent 추가 + CardProgress 갱신 + Session cursor 이동을 수행한다. **저장이 성공해야** 다음 카드와 답 띠를 확정한다. 실패하면 날아가던 카드를 원위치로 되돌리고 `Your progress wasn’t saved…` 안내를 지속 표시한다(HTML 동작과 동일). 미완료 세션은 하나만 유지하고, 새 세션 시작 확인 시 기존 세션을 abandoned로 바꾼다. 마지막 평가 후 result_pending, 결과에서 이동하거나 재시작하면 completed.

### 9.3 콘텐츠 전달

| 리소스 | 내용 |
|---|---|
| `GET /content/v1/manifest.json` | schema_version, pack_version, min_app_version, pack_url, byte_size, SHA-256, 철회 card_id |
| `GET /content/v1/packs/{version}.zip` | cards.json, 사진, 음성 |

기본 팩은 APK `assets/`에 포함한다. 갱신은 임시 경로 다운로드 → 체크섬·JSON·에셋 검증 → 원자적 활성화. Zip 경로 이탈·비정상 크기 거부. 진행 중 세션이 쓰는 팩은 세션 종료 전 삭제하지 않는다.

## 10. 디자인 시스템 (HTML `styles.css` 기준)

| 토큰 | 값 | 용도 |
|---|---|---|
| background | `#FAF7F5` | 크림 캔버스 |
| surface | `#FFFFFF` | 카드·시트 |
| surface-low | `#F4EDE9` | 칩·사진 바탕 |
| on-surface | `#2E2C38` | 본문 |
| muted | `#6B6470` | 보조 글자 |
| border | `#EFE5E0` | 옅은 테두리 |
| primary (text/brand) | `#A8452C` | 한국어 강조, 링크 |
| peach CTA | `#FF8E72` / 글자 `#3C0700` | 주 버튼 |
| again | `#F8BDA9` / 글자 `#632719` / 테두리 `#F1A78F` | Again 버튼·스탬프·답 띠 |
| got it | `#A3E2C9` / 글자 `#134E38` / 테두리 `#85D4B5` | Got it 버튼·스탬프·답 띠 |
| lavender | `#EEE9F8` / 글자 `#554A6E` | 듣기 버튼 |
| butter | `#FDF3DC` / 글자 `#7D5615` | 범주 태그 |
| 진행 바 | 완료 `#9CDBC3`, 현재 `#F8B89E`, 남음 `#EDE5E1` | 분할 진행 |
| 폰트 | Plus Jakarta Sans(라틴) + Pretendard(한글), 제목 800 / 본문 400~600 | |
| 반경 | 카드 28dp, 사진 20dp, 칩·버튼 pill(50%) | |
| 그림자 | `0 8 30 #B4A5A0 @18%` (카드) | Compose `shadow(elevation)` 근사 |

모든 텍스트 대비 4.5:1 이상(`design/contrast-check.cjs`로 검증된 조합). Android 다크 테마는 MVP 범위 밖이며, 시스템 다크 모드에서도 라이트 테마를 유지한다.

## 11. 비기능 요구사항

측정 기기: 출시 전 선정한 Android 중급 기기 1종 이상 + 저사양 1종. 릴리스 빌드 기준.

| ID | 영역 | 기준 |
|---|---|---|
| NFR-01 | 시작 | 콜드 스타트 → 첫 카드 조작 가능 P95 3초 이하(30회) |
| NFR-02 | 조작 반응 | 스와이프 확정 → 다음 카드 조작 가능 P95 500ms 이하(날아가기 애니메이션 포함), 드래그 중 60fps 유지(프레임 드롭 5% 미만) |
| NFR-03 | 음성 | 🔊 → 재생 시작 P95 500ms 이하 |
| NFR-04 | 안정성 | 강제 종료 테스트에서 저장 평가 손실 0, 중복 0 |
| NFR-05 | 접근성 | TalkBack으로 전 흐름 조작 가능. 카드 커스텀 액션 `Again`/`Got it`, 답 띠는 polite live region으로 낭독 |
| NFR-06 | 가독성 | 대비 4.5:1, 글꼴 크기 200%에서 버튼·답 띠가 겹치거나 잘리지 않음(답 띠는 말줄임 + 접근성 전체 낭독) |
| NFR-07 | 터치 | 모든 조작 영역 48×48dp 이상 |
| NFR-08 | 동작 줄이기 | 시스템 `애니메이션 제거` 시 날아가기·상승·흔들기 생략, 즉시 전환 |
| NFR-09 | 용량 | 기본 팩(사진·음성) 50MB 이하 목표, APK/AAB는 Play 권장 범위 내 |
| NFR-10 | 개인정보 | 위치·카메라·마이크·연락처 권한 없음. 인터넷 권한은 콘텐츠 갱신용만. 진도 서버 전송 없음 |
| NFR-11 | 보안 | HTTPS 전용(cleartext 금지), 다운로드 검증, 앱에 비밀키 없음 |
| NFR-12 | 호환성 | minSdk 26~최신, 360×640dp 소형 화면과 제스처 내비게이션·3버튼 내비게이션 모두 확인 |
| NFR-13 | 뒤로가기 | 예측형 뒤로가기(predictive back) 지원, 학습 중 뒤로 = S23 나가기 확인 |
| NFR-14 | 백업 | DB 진도·DataStore 설정·앱 언어 기록만 자동 백업 허용 목록에 포함하고 다운로드 팩·캐시는 제외한다. 누락 팩 복원에서도 평가·진도를 보존한다(ADR-31). 설정 안내와 일치 |

## 12. 분석·개인정보

학습 기록은 기기 로컬. 분석은 기본 OFF이며 처리 업체·보관 기간이 정해지기 전에는 기능을 숨긴다. 동의 시 설치 단위 무작위 ID와 아래 이벤트만 전송한다.

| 이벤트 | 필드 |
|---|---|
| onboarding_completed | elapsed_ms, app_version |
| session_started | session_id, mode, category, planned_count |
| card_rated | event_id, session_id, card_id, direction, input(swipe/button/key) |
| answer_strip_action | session_id, card_id, action(listen/phrase) |
| audio_played | session_id, card_id, source(card/strip) |
| card_tapped_hint | session_id, card_id |
| rating_undone | event_id, session_id |
| session_completed | session_id, valid_count, duration_ms |
| content_error | pack_version, error_code |

`card_tapped_hint` 비율은 “탭하면 답이 나올 것”이라는 기대가 얼마나 남는지 확인하는 사용성 지표다.

## 13. 오류와 경계 조건

| 상황 | 기대 동작 |
|---|---|
| 네트워크 없음 | 설치된 팩으로 학습, 갱신 보류 |
| 범주에 카드 없음 | `No signs are available in this category right now.` |
| 이미지 손상 | 카드 자리에 `This photo couldn’t load.` + Retry image / Skip sign, 평가 버튼 비활성 |
| 음성 손상·없음 | 학습 유지, 오류 문구, 재시도 가능 |
| 빠른 연속 스와이프 | 날아가는 0.24초 동안 입력 무시, 평가 중복 없음 |
| 답 띠 표시 중 새 평가 | 이전 띠 즉시 교체, 이전 타이머 취소 |
| 답 띠 표시 중 Undo | 띠 제거, 이전 카드 복원 |
| 저장 실패 | 카드 원위치, 답 띠 미표시, 지속 안내 |
| 마지막 카드 평가 | 결과로 이동 + 마지막 답 토스트 |
| 전화·화면 잠금·백그라운드 | 음성 정지, 복귀 시 카드·진도 유지 |
| 삭제·철회 카드 포함 세션 | 재개하지 않거나 평가 없이 건너뜀 |

## 14. 검증과 출시 기준

| 테스트 | 기준 |
|---|---|
| 도메인 단위 | `domain.test.cjs` 사례 전부 Kotlin으로 이식·통과, 날짜 경계·시간대 변경 포함 |
| 저장 통합 | 트랜잭션 실패·강제 종료·마이그레이션에서 손실·중복 0 |
| UI 테스트 | `design/browser-check.cjs`의 시나리오를 Compose UI Test로 이식: 앞면 직접 평가, 탭은 평가·정답 공개 없음, 세로 드래그 무시, 답 띠 표시·발음·예문, Undo, 확대, 놓친 카드 재연습, 복습, 이어하기, 오류, 360×640, 동작 줄이기, 신고 |
| 시각 비교 | 주요 화면(S10, S20, S20+답 띠, S30)을 HTML 스크린샷과 나란히 비교해 배치·색·문구 일치 |
| 콘텐츠 검증 | 필수 필드·ID 중복·좌표·에셋 해시 오류 0 |
| 기기 수동 | 제스처·버튼·음성·확대·오프라인·큰 글꼴·TalkBack |
| 사용성 | 대상 외국인 5~8명: 좌우 의미 이해, 답 띠를 인지하는지, 첫 평가 중앙값 60초 이하 |
| 학습 효과 파일럿 | 10명 이상 사전·사후 비교 |

출시 조건: P0 인수 기준 전부 통과, 진도 손실·실행 차단 버그 0, 100장 이상 언어·권리·음성 검수, 개인정보 안내·문의 경로, Play 정책(데이터 보안 섹션) 작성.

## 15. 작업 순서

| 단계 | 산출물 | 완료 조건 |
|---|---|---|
| 0. 프로토타입 확정 | 현재 HTML, 이 문서, 화면설계서 | 이해관계자 승인 |
| 1. 기반 | 프로젝트·테마 토큰·도메인 모듈·Room | 도메인 테스트 통과 |
| 2. 학습 핵심 | 카드 더미·스와이프·답 띠·음성·Undo·결과 | UI 테스트·60fps 확인 |
| 3. 주변 화면 | 온보딩·홈·설정·신고·확대·개인정보 | 화면 시각 비교 통과 |
| 4. 콘텐츠 | 20장 → 100장 팩, 갱신 | 콘텐츠 검증 통과 |
| 5. 베타 | 내부 테스트 트랙 → 비공개 테스트 | 출시 조건 충족 |

가정: Android 개발자 1명, 제품·디자인 1명, 한국어·영어 검수 각 1명. 준비부터 베타까지 6~8주(콘텐츠 병행). 확정 약속이 아니다.

## 16. 위험과 대응

| 위험 | 대응 |
|---|---|
| 카드를 탭하면 답이 나올 거라 기대 | 흔들림 + 토스트, 온보딩 2단계, `card_tapped_hint` 관측 |
| 답 띠를 못 보고 계속 넘김 | 띠 색·사진·🔊로 시선 유도, 사용성 테스트에서 확인, 필요 시 4초 → 조정 |
| 뜻을 모르고 Got it을 남발 | 자기평가임을 명시, 학습 효과는 별도 측정 |
| 생성 사진의 글자 오류·실재 상호 혼동 | 육안 검수, 가상 장면 고지, 출시 전 권리 정책 확정 |
| Typecast 생성 실패·약관 | 생성 결과·체크섬 보관, 실패 시 기존 파일 유지, 상업 이용 조건 확인 |
| 콘텐츠 확보가 개발보다 느림 | 20장으로 흐름 검증 먼저, 사진·음성 병행 제작 |
| 앱 삭제로 진도 손실 | 설정에 로컬 저장 한계 안내 |

## 17. 남은 결정

서비스명, minSdk/targetSdk 최종값, 사진 공급(실사 촬영 vs 생성 이미지 정책), 대기 10장 사진, 문의 주소, 분석 업체, 자동 백업 정책 승인(기술 범위는 ADR-31), 음성 파일 배포 포맷(WAV 유지 vs Opus 변환). 이 결정들은 구현 착수를 막지 않는다.

## 18. 여행 중 사용성 확장 (2026-10-20 사용자 요청)

2026-10-21 전체 디자인 개선(ADR-34): 홈과 사전은 Learn/Signs 공통 탐색으로 연결하고 검색 상태를 복원한다. 주요 행동은 하나로 강조하며 상세의 음성·복사를 고정하고 결과 피드백을 모달 안에 표시한다. 초안은 별도 배지로 안내한다. 화면별 외형·문구 기준은 design-system/android-field-guide.md를 따른다. 세션 규칙·실제 콘텐츠 발행 기준은 유지한다.

- F-45 오프라인 간판 사전: 홈의 Find a sign/Explore에서 현재 유효한 카탈로그의 사진·한국어·번역을 탐색한다. 한국어·번역·상황·예문·일본어 읽기를 검색하고 범주로 좁힌다. 복습 기한과 무관하며 세션/진도를 변경하지 않는다.
- F-46 간판 상세: 사진·한국어·뜻·상황·예문을 확인하고 간판의 기존 녹음을 듣거나 한국어/번역 예문을 복사한다. 일본어 읽기는 기존 설정을 따른다. 자동 재생하지 않으며 상세/화면 이탈과 백그라운드에서 정지한다.
- F-47 실전 도전 기반(2026-10-28): 해독 설명·두 문구 비교·행동 선택을 독립 활동으로 저장한다. 설명은 채점하지 않으며 문제의 첫 응답과 설명 확인 후 진행을 구분하고 기존 자기평가·복습일을 변경하지 않는다. 문제·선택지·해설은 활동 전체를 같은 언어로 해석하고 응답·순서·콘텐츠 버전은 언어와 독립적으로 복원한다. 첫 단계는 데이터·검증·저장 기반이며 화면 공개와 사람 콘텐츠 검수는 후속이다(ADR-35).
- 홈은 찾기와 학습을 구분하는 네이티브 디자인으로 개편한다(ADR-33). 발행/철회·검수·출시 콘텐츠 수 기준은 유지한다. 구현·오픈소스 근거는 docs/open-source-ui.md를 따른다.
