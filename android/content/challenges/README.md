# 실전 도전 텍스트 콘텐츠

ADR-35 · 카드 팩 v1과 독립적인 번들 활동 카탈로그. 현재 challenge-1은 직접 작성한 영·일 **편집 초안**이며 실제 현장 수집·사람 검수·발행 완료 자료가 아니다.

- 3개 단원, 해독 설명 3개·비교 3개·행동 3개. 설명은 채점하지 않아 채점 문제는 6개다.
- terms: 반복해 읽을 한국어 표현. prompts: 표지 문구와 표현의 UTF-16 시작/끝 구간. 사진 좌표가 아니다.
- activities: 유형·문구 참조·정답 ID·언어별 질문/선택지/해설. 언어 사이 선택지 ID와 순서를 같게 유지한다.
- lessons: 활동의 고정 순서. 진행 중 순서를 바꾸지 않도록 카탈로그 버전을 세션에 저장한다.
- provenance는 자료의 작성 방식·출처·권리 확인 상태다. 검수 전 초안은 editorial_draft/pending_review를 유지한다.
- 발행 번역에는 실제 검수자·검수일이 필요하다. 사전 복사·사진·음성을 추가할 때는 자료별 출처·이용 조건을 먼저 기록한다.

저장소 루트에서 다음 명령으로 정규화된 LF JSON과 크기/SHA-256 manifest를 만든다. 검수 상태를 올리거나 API를 호출하지 않는다.

```powershell
python tools/content/build_challenges.py
python -m unittest discover -s tools/content -p 'test_build*.py'
cd android
.\gradlew.bat verifyChallenges --max-workers=2
```

카탈로그 버전은 불변이다. 이미 출력된 버전의 바이트를 바꾸면 제작기가 거부한다. 변경할 때는 새 버전을 만들고 과거 버전의 원본과 자산을 유지해야 진행 기록을 복원할 수 있다. `--source <새 원본 JSON>`으로 다음 버전을 지정하고 필요하면 `--output <출력 폴더>`를 지정한다. `manifest`는 대소문자와 무관하게 예약 이름이다. 중복 JSON 키도 거부한다. 앱 원격 갱신은 아직 지원하지 않는다.

런타임 `ChallengeCatalogParser`와 `ChallengeCatalogRules`가 중복·참조·선택지·정답·강조 구간·번역·검수 정보를 검사한다. 발행 일본어에는 발행 영어 폴백도 필요하다. `verifyChallenges`는 모든 유지 버전의 원본·번들·manifest 일치와 런타임 파싱, 기본 9개 활동·초안 차단도 검증한다. 전체 build 및 직접 assembleRelease에도 연결되어 있다. 기존 카드 발행 수·출시 기준을 이 활동 수로 대체하지 않는다.

AppContainer는 debug에서만 초안을 허용하고 release/benchmark는 발행된 활동만 시작할 수 있다. 현재 release에서 시작 가능한 단원은 없다. 실제 문제 화면과 접근성·기기 검증은 후속 작업이다.
