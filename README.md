# 한눈 HANNUN

한글을 대략 읽을 수 있는 한국 방문 외국인을 위한 간판 학습 모바일 앱. 간판 사진을 보고 뜻을 떠올린 뒤 좌우로 스와이프하면 답이 바로 나타나는 Android 학습 앱. 첫 출시 설명 언어는 영어다.

## 바로 보기

**[HANNUN.html](HANNUN.html)**을 브라우저에서 연다. 사진·CSS·JavaScript가 모두 들어 있어 파일 하나만 전달해도 학습 시안이 작동한다. 설치나 빌드 없이 사진·스와이프·해설·복습·실행 취소를 체험한다. 별도 디자인 시스템 링크를 사용할 때는 저장소 폴더 구조를 유지한다.

수정용 원본은 [design/index.html](design/index.html)이다. 원본 수정 후 `node design/build-standalone.cjs`로 단일 HTML을 갱신한다. 사진 데이터가 포함된 생성 파일의 Git diff는 생략하고 수정용 원본·사진·출처를 검토한다.

## 문서와 디자인

| 파일 | 내용 |
|---|---|
| [RESEARCH-UX-CONTENT.md](RESEARCH-UX-CONTENT.md) | 앱 평판 비교·조작 근거·여행 간판 선정 |
| [PRD-SRS.md](PRD-SRS.md) | 제품 목적·MVP·기능·시스템·출시 검증 |
| [IMPLEMENTATION-DESIGN.md](IMPLEMENTATION-DESIGN.md) | **Android(Kotlin) 구현 설계서**: 아키텍처·인터랙션·TDD·다국어(en/ja)·테스트 케이스 카탈로그 |
| [IMPLEMENTATION-PLAN.md](IMPLEMENTATION-PLAN.md) | **구현 계획서**: 1인 개발, Phase 20개(각 ≤3 man-day), HTML 기능 인벤토리·마일스톤·위험 |
| [SCREEN-SPEC.md](SCREEN-SPEC.md) | 화면 배치·영어 문구·이동·상태·예외 |
| [BRAND.md](BRAND.md) | 가칭 한눈·브랜드 표현·시각 토큰·사진 방향 |
| [design/index.html](design/index.html) | 작동하는 모바일 디자인 |
| [design/README.md](design/README.md) | 체험 방법·시안과 MVP의 차이·검증 |
| [design-system/index.html](design-system/index.html) | 디자인 토큰·시작 컴포넌트·Dev Mode |
| [design-system/concept.html](design-system/concept.html) | 홈·학습 해설 화면의 정적 콘셉트 |
| [tools/typecast/README.md](tools/typecast/README.md) | Typecast API 키 설정·음성 추천·한국어 파일 생성 |

현재는 기획·디자인 프로토타입 단계다. [PRD-SRS 1.0](PRD-SRS.md)은 이 HTML을 기준으로 Android(Kotlin·Compose) 개발을 정의한다. 포함된 생성 사진은 디자인용 가상 예시이며 배포용 실제 간판 콘텐츠는 후속 제작 범위다.

## Git 관리

변경 목적에 맞는 작업 브랜치에서 수정하고, 관련 문서·디자인을 함께 검토한 뒤 작업 단위로 커밋한다. 사용자 로컬 도구 설정과 기존 미추적 파일은 결과물 커밋에 섞지 않는다. 테스트 프로필·스크린샷은 `.tmp/`에 생성하고 추적하지 않는다. 사진 원본과 출처 기록은 함께 추적한다.

학습 흐름: 간판 앞면 → 좌우 스와이프 또는 Again/Got it → 넘긴 카드의 답 띠(4초) → 놓친 카드만 재연습. 음성 10개는 Typecast로 미리 만든 WAV이며 앱에서는 API를 호출하지 않는다. 새 간판 10장 제작은 [NEW-SIGNS.md](design/assets/NEW-SIGNS.md) 참조.
