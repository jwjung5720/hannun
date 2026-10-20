# 여행용 간판 가이드 개선 (2026-10-20)

사용자는 현재 앱을 유료로 살 이유가 부족하다고 지적하고 스킬·오픈소스를 활용한 디자인/기능 개선을 요청했다. design-critique와 design-system 스킬로 기존 홈과 동작을 검토했다. 매출이나 유료 구매 의향을 검증한 결과는 아니다.

| 발견한 문제 | 영향 | 반영한 변경 |
|---|---|---|
| 급히 간판을 찾아볼 진입점이 없다 | 여행 중에도 학습 세션을 시작해야 한다 | 홈의 Find a sign과 Explore, 독립적인 오프라인 사전 |
| 표지가 화면 대부분을 차지한다 | 즉시 할 수 있는 행동이 한 가지뿐이다 | 표지 축소·평평한 표면·검색 진입점·고정 하단 탐색 |
| 카드 정보를 학습 중에만 볼 수 있다 | 이미 본 간판/예문을 다시 찾기 어렵다 | 한국어·번역·읽기·예문 검색, 범주 필터, 사진/설명 상세 |
| 뜻 확인이 여행 중 행동으로 이어지지 않는다 | 뜻만 확인하고 앱을 나간다 | 간판 발음 재생과 유용한 예문 복사 |
| 자체 아이콘의 획과 형태가 제각각이다 | 탐색 화면의 일관성이 낮다 | Lucide 24px·2px 획 아이콘을 Android 벡터로 사용 |

## 실제 사용한 오픈소스

- [Now in Android](https://github.com/android/nowinandroid), Apache-2.0: 콘텐츠 탐색·명시적 탐색 목적지·디자인 시스템 패턴을 참고했다. 코드 복사나 Hilt 도입 없이 수동 DI와 MVI를 유지한다.
- [Lucide](https://github.com/lucide-icons/lucide), ISC (Feather 유래 아이콘의 MIT 고지 포함): search, compass, arrow-left, volume-2, book-open, settings-2, x, arrow-up-right의 **실제 벡터 자산**을 사용한다. 원본 revision과 파일별 Git blob SHA-1/SHA-256은 [third-party/lucide-assets.json](third-party/lucide-assets.json)에 있다. GitHub content API의 blob SHA-1과 내려받은 바이트를 대조한 뒤 변환했다. 전체 고지는 Android assets/licenses/lucide.txt에 포함한다.
- [AnkiDroid](https://github.com/ankidroid/Anki-Android): 복습과 카드 탐색을 별도 용도로 제공하는 제품 구성을 검토했다. GPL 코드는 가져오지 않았다.
- 기존 AndroidX Compose Material 3·Coil을 재사용한다. 무관한 웹 UI 키트·실행 의존성·외부 서비스·새로운 계정/유료 API는 추가하지 않는다.

## 화면과 동작

Home → Learn은 기존 세션·진도·복습 규칙을 따른다. Home → Explore는 같은 저장소의 현재 유효한 카탈로그를 읽지만 학습 세션·평가·복습 일정을 변경하지 않는다. 검색은 모든 공백 구분 단어와 선택 범주를 함께 적용하며 NFKC/대소문자 정규화로 전각 영어·반각 가타카나도 처리한다. 검색어·범주·선택 카드 ID는 저장 가능한 UI 상태다.

상세는 한국어/번역/상황/참고/예문을 보여 주고 일본어 읽기는 기존 설정을 따른다. 발음은 **간판 원문**의 녹음이며 예문 음성을 합성하지 않는다. 상세 닫기·화면 이탈·백그라운드·언어 변경·팩 갱신 때 음성을 정지한다. 로딩/오류/검색 결과 없음/빈 발행 목록/사진 오류를 구분한다.

debug 10장 초안의 검수 전 표시(ADR-32)를 유지한다. 실제 발행 0장, 사진/음성/원어민 검수/출시 게이트도 그대로다. 유료 가치의 다음 검증에는 충분한 실제 콘텐츠와 외국인 여행자의 현장 사용 테스트가 필요하다.

홈의 기존 HTML 위치/픽셀 기준은 사용자 요청에 따른 ADR-33으로 대체한다. 학습 제스처·세션·답 띠·진도는 변경하지 않는다. 홈 PNG는 명시적으로 갱신하고 영어/일본어/확대/가상 로케일 이미지를 확인한다. 과거 release/visual-comparison.png는 Phase 20의 역사적 비교이며 이번 디자인의 화면 증거가 아니다.
