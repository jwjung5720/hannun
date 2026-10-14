# HANNUN 인터랙티브 디자인

루트 `HANNUN.html`은 사진·CSS·JavaScript·음성까지 포함한 단일 파일이다. 서버나 설치 없이 브라우저에서 열 수 있다. 수정 원본은 `design/index.html`; 수정 후 `node design/build-standalone.cjs`로 재생성한다. 디자인 시스템 링크는 저장소 폴더가 있어야 연결된다.

## 체험

1. Start learning → 간판을 보고 뜻을 떠올린다. 카드 뒤에 다음 카드 2장이 쌓여 있다.
2. 왼쪽(Again) 또는 오른쪽(Got it)으로 스와이프. 카드가 날아가고 다음 카드가 올라오며, 아래 **답 띠**에 한국어·뜻·🔊가 4초 표시된다. 하단 Again/Got it 버튼도 같다.
3. 카드를 탭해도 정답은 열리지 않는다(카드가 흔들리며 안내). 세로 드래그는 아무 동작도 없다.
4. 답 띠의 글자를 누르면 쓸만한 예문, 🔊는 발음 재생. 띠는 입력을 막지 않는다.
5. 상단 Undo로 마지막 평가 취소. 완료 후 Practice missed signs로 놓친 카드만 연습.
6. 하단 🔊와 답 띠 🔊는 저장된 WAV(Typecast 지선)만 재생한다.
7. Save & leave → 홈 Resume. 우측 패널의 ‘다음날 복습 체험’으로 기한 복습 확인.
8. Settings → Reset progress; ⋯ → 신고 유형 선택·카드 참조 복사. 실제 전송은 없다.

키보드: 카드 초점에서 ←/→ 평가. 모달은 Escape로 닫는다. 저장이 막히면 현재 카드에 머무르며 실패 안내를 표시한다.

## 콘텐츠와 음성

화장실·출구·편의점·약국·입구·지하철·환승·계산대·포장·버스정류장 10장. 김밥·세금환급은 기본 덱에 없다. 출처와 제한은 [조사 문서](../RESEARCH-UX-CONTENT.md), 생성 사진 프롬프트는 [PROVENANCE](assets/PROVENANCE.md)에 기록한다.

활성 10장의 음성은 모두 Typecast 지선(`tc_6a4f2130d153a5cac8e19996`, ssfm-v30, 속도 0.85)으로 제작 단계에서 만든 WAV다. provider·체크섬은 `assets/audio/manifest.json`에 기록한다. **브라우저에서 Typecast API·실시간 시스템 TTS·인증키를 사용하지 않는다.** 파일이 없으면 오류 안내를 표시한다. 새 10장(한복 대여~화장품)은 `pending` 상태이며 사진과 음성이 준비되면 활성화한다.

## 실제 MVP와 차이

| 항목 | HTML 시안 | MVP |
|---|---|---|
| 콘텐츠 | 가상 생성 사진 10장 | 실제 간판 100장 이상, 언어·권리 검수 |
| 저장 | 브라우저 localStorage | Android Room(SQLite) |
| 음성 | 내장 WAV, 제공자별 기록 | 발음·배포 권리 검수된 파일 |
| 시작 | 홈; 설정에서 온보딩 체험 | 첫 실행 온보딩 |
| 갱신 | 정적 파일 | 검증된 콘텐츠 팩 갱신 |
| 신고 | 카드 참조 복사 | 메일 작성 Intent + 복사 대체 |
| 분석 | 없음 | 정책·서비스 준비 후 선택 동의 |

기존 시안에서 제거된 카드가 포함된 미완료 세션은 재개하지 않는다. 활성 카드의 진도는 보존한다. 날짜 이동은 검토 패널의 임시 값이다. 실제 기기 사용성·발음·화면 읽기 검수는 후속 작업이다.

## 확인 명령

```powershell
node design/domain.test.cjs
node design/contrast-check.cjs
node --test tools/typecast/integration.test.mjs
node design/browser-check.cjs
$env:HANNUN_HTML='HANNUN.html'
node design/browser-check.cjs
```

Chrome 검사: 실제 카드 탭·전체 스와이프, 앞면 즉시 평가, 세로 입력, 확대, 저장 음성 10개 디코딩, Undo, 어려운 카드만 재연습, 복습 날짜, 재실행·이어하기, 오류, 360×640, 동작 줄이기, 신고와 디자인 시스템. 사용자 브라우저를 건드리지 않고 `.tmp/browser/`에 별도 프로필과 스크린샷을 만든다. 기본 Chrome 경로는 `HANNUN_CHROME`으로 변경 가능하다.
