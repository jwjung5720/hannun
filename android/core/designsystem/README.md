# HANNUN Compose 디자인 시스템

기준은 `design/styles.css`의 최종 역할 값과 Android 구현 설계서다. 새 테마를 만드는 대신 기존 Peach & mint를 기본으로 옮겼다. Ink는 디버그 빌드에서만 `'-Phannun.inkTheme=true'`로 선택할 수 있으며 release는 항상 기본 테마다.

## 토큰

| 역할 | 기본 | Ink | 검증 |
|---|---|---|---|
| 채운 주 버튼 / 글자 | `#FF8E72` / `#3C0700` | `#9BAAF1` / `#001354` | 대비 ≥ 4.5:1 |
| 링크·강조 글자 | `#A8452C` | `#4B5A9C` | 밝은 바탕에 사용 |
| 배경 / 본문 | `#FAF7F5` / `#2E2C38` | `#F9F8FC` / 동일 본문 | 대비 ≥ 4.5:1 |
| 보조 본문 | `#6B6470` | 동일 | 대비 ≥ 4.5:1 |
| 보조 동작 / 글자 | `#006C4F` / 흰색 | 동일 | 대비 ≥ 4.5:1 |
| 큰 단계 번호 | `#E0694C` | 동일 | 22sp·굵게, 큰 글자 대비 ≥ 3:1 |
| Again 평가 / 글자 | `#F8BDA9` / `#632719` | 동일 | 대비 ≥4.5:1, 물리 왼쪽 |
| Got it 평가 / 글자 | `#A3E2C9` / `#134E38` | 동일 | 대비 ≥4.5:1, 물리 오른쪽 |
| 듣기 / 글자 | `#EEE9F8` / `#554A6E` | 동일 | 대비 ≥4.5:1 |
| 학습 범주 태그 / 글자 | `#FFF5E0` / `#8A5D1E` | 동일 | 대비 ≥4.5:1, 비대화형 |

`HannunSpacing`은 8dp 단위, 화면 여백 24dp, 터치 최소 48dp, 기본 버튼 52dp, 헤더 60dp, 콘텐츠 최대 폭 480dp를 제공한다. Shape 기본 단계는 8·16·24·32dp이고 알약은 CircleShape, 모달 시트 위쪽은 HTML에 맞게 28dp를 쓴다. Motion 토큰은 짧은 전환 160ms·일반 전환 220ms다. 카드의 평가·복귀 애니메이션은 후속 Phase에서 별도 상태 기계와 함께 구현한다.

라틴은 검증한 Plus Jakarta Sans 가변 폰트(400~800), 한국어는 Pretendard의 한글·자모·기본 라틴·문장부호 서브셋인 **Hannun Korean**을 명시적으로 사용한다. 일본어는 시스템 SansSerif/CJK 폴백이고 음수 자간을 적용하지 않으며 행 높이를 1.6 이상 유지한다. 원본 Git blob과 SHA-256, 서브셋 결과 해시는 `FONT-PROVENANCE.json`, OFL 원문은 APK에 들어가는 `src/main/assets/licenses/`에 있다. 수정된 Pretendard의 family/PostScript 이름은 라이선스의 예약 이름을 사용하지 않는다.

## 컴포넌트

| 컴포넌트 | API·상태 | 접근성·동작 |
|---|---|---|
| `HannunButton` | label, onClick, enabled, trailingArrow | 알약, 최소 52dp, disabled는 클릭 차단. 레이블은 호출 화면의 문자열 리소스 |
| `HannunTextButton` | label, onClick, enabled | 최소 48dp, 링크 역할 색, 키보드/스크린 리더 동작은 Material 버튼 사용 |
| `HannunChip` | label, selected, onClick, enabled | 시각 높이 최소 40dp·터치 최소 48dp. 선택·비활성 semantics, 피치 선택색·중립 기본색 |
| `HannunTag` | label | 비대화형 상태 태그. 클릭 의미를 추가하지 않음 |
| `HannunProgress` | known, again, total, label | 단일 진행 semantics, 완료·다시 학습·남은 구간을 함께 표시 |
| `HannunWordmark` | modifier | 앱 헤더용 한글 마크와 Latin wordmark. 브랜드 식별자는 번역하지 않음 |
| `HannunArrow`·`HannunBackButton` | 방향·색 / label, onClick | 자체 벡터. 장식 화살표는 별도 낭독하지 않고 뒤로 버튼은 지역화된 설명 필수 |
| `HannunToastHost` | SnackbarHostState | Material 호스트, 알약 형태, 화면의 입력을 막지 않음 |
| `HannunDialog` | title, message, confirm, cancel, callbacks | Material AlertDialog의 포커스·닫기·버튼 semantics 사용 |
| `HannunSheet` | onDismiss, content | Material ModalBottomSheet. 화면이 닫힐 때 부수 효과 정리는 호출 화면 책임 |

공통 컴포넌트는 사용자 문구를 하드코딩하지 않는다. 라벨·설명·오류는 각 기능의 `strings.xml`에서 전달한다. 시간·저장·분석·탐색 부수 효과를 컴포넌트에 넣지 않는다. 카드 평가의 물리적 좌우 의미는 테마나 RTL에 따라 바꾸지 않는다.

## 온보딩·시각 검증

S01~03은 상단 헤더, 스크롤 가능한 설명, 고정된 하단 주 동작으로 나눈다. 작은 화면·큰 글자에서 설명은 스크롤되며 버튼은 계속 노출된다. 단계 저장이 실패하면 다음 단계로 진행하지 않고 재시도를 허용한다. 분석 서비스가 없으므로 동의 스위치는 보이지 않고 수집하지 않는다.

`android/design-reference/`는 기존 HTML을 360×800에서 캡처한 기준 화면과 요소 위치다. 캡처는 분리된 Chrome 프로필에서 동일한 번들 폰트를 주입하며 제품 소스·사용자 브라우저 데이터를 바꾸지 않는다. Android의 저장 안내는 브라우저 대신 기기 저장으로 현지화한다. 한국어/라틴의 플랫폼 글꼴 렌더링과 줄바꿈 차이는 허용하되 주 동작 위치·색상·레이아웃을 대조한다.

`OnboardingSnapshotTest`는 네이티브 기준 대비 채널 오차 8을 넘는 픽셀이 1% 이내인지 확인한다. HTML 비교는 Android/Chrome의 글꼴 메트릭·래스터화·줄바꿈 차이를 포함해 평균 RGB 오차 5% 이내로 보정했고, 하단 버튼 위치·높이 2dp 이내, 사진의 시작 위치 8dp·크기 1dp 이내를 별도로 검사한다. 기준 갱신은 아래 명령으로 명시적으로 수행하고 3장을 눈으로 확인한 뒤 커밋한다. 테스트가 자동으로 기준을 승인하지 않는다.

```powershell
node android/tools/capture_html_reference.cjs
cd android
.\gradlew.bat :app:testDebugUnitTest --tests '*OnboardingSnapshotTest*' '-Phannun.updateSnapshots=true'
.\gradlew.bat :app:testDebugUnitTest --tests '*OnboardingSnapshotTest*'
```

폰트 재현 도구는 `android/tools/prepare_fonts.py`다. 공식 Git blob과 고정된 fontTools wheel의 체크섬을 검증한 뒤에만 사용한다. 폰트 라이선스·문자 범위를 변경하면 출처 문서와 검증 이미지도 다시 확인한다.
