# HANNUN 인터랙티브 디자인

루트 `HANNUN.html`은 사진·CSS·JavaScript·음성까지 포함한 단일 파일이다. 서버나 설치 없이 브라우저에서 열 수 있다. 수정 원본은 `design/index.html`; 수정 후 `node design/build-standalone.cjs`로 재생성한다. 디자인 시스템 링크는 저장소 폴더가 있어야 연결된다.

## 체험

1. Start learning → 간판을 보고 영어 뜻 떠올리기.
2. 카드 아무 곳이나 탭하거나 Reveal meaning으로 정답 확인. 사진 확대는 별도 Zoom 아이콘.
3. 앞·뒷면 카드 전체를 왼쪽 Again 또는 오른쪽 Got it으로 스와이프. 같은 이름의 버튼도 가능하다.
4. 아는 간판은 탭 없이 바로 오른쪽으로 넘긴다. 모르는 간판만 탭해 뜻을 확인한다. 세로 드래그도 뒤집거나 평가하지 않는다.
5. 헤더 Undo로 마지막 평가 취소. 완료 후 Practice missed signs로 어려웠던 카드만 즉시 연습.
6. Listen은 저장된 WAV만 재생한다. 반복 재생에 API 비용이 발생하지 않는다.
7. Save & leave → 홈 Resume session으로 이어하기. 데스크톱 ‘다음날 복습 체험’으로 기한 복습 확인.
8. Settings → Reset progress; More → 신고 유형 선택·카드 참조 복사. 실제 전송은 없다.

카드 초점에서 Enter/Space로 뒤집고, 앞·뒷면에서 방향키로 평가한다. 모달은 Escape로 닫고 초점을 가둔다. 저장 차단 시 현재 카드에 머무르며 실패 안내를 표시한다.

## 콘텐츠와 음성

화장실·출구·편의점·약국·입구·지하철·환승·계산대·포장·버스정류장 10장. 김밥·세금환급은 기본 덱에 없다. 출처와 제한은 [조사 문서](../RESEARCH-UX-CONTENT.md), 생성 사진 프롬프트는 [PROVENANCE](assets/PROVENANCE.md)에 기록한다.

Typecast 생성 기존 약국·출구 파일은 재사용하고 새 여덟 단어는 설치된 한국어 Microsoft Heami Desktop으로 WAV를 미리 만들었다. 새 Typecast 요청은 403으로 실패했으며 자동 재시도하지 않았다. provider와 체크섬은 manifest에 구분한다. **브라우저에서 Typecast API·실시간 시스템 TTS·인증키를 사용하지 않는다.** 파일이 없으면 오류 안내를 표시한다.

## 실제 MVP와 차이

| 항목 | HTML 시안 | MVP |
|---|---|---|
| 콘텐츠 | 가상 생성 사진 10장 | 실제 간판 100장 이상, 언어·권리 검수 |
| 저장 | 브라우저 localStorage | 기기 로컬 SQLite |
| 음성 | 내장 WAV, 제공자별 기록 | 발음·배포 권리 검수된 파일 |
| 시작 | 홈; 설정에서 온보딩 체험 | 첫 실행 온보딩 |
| 갱신 | 정적 파일 | 검증된 콘텐츠 팩 갱신 |
| 신고 | 카드 참조 복사 | 사용자가 메일 작성·제출 |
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
