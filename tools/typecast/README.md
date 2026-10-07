# Typecast 한국어 발음 제작 도구

현재 앱의 간판 원문을 **미리 WAV로 생성**한 뒤 HTML에 포함하는 Node.js 제작 도구다. 앱은 Typecast API를 직접 호출하지 않는다. API 키는 제작 도구에만 있고, 생성된 음성 파일만 브라우저에 배포한다. 공식 SDK `@neosapience/typecast-js` 0.4.15를 별도 도구 폴더에 고정해 기존 브라우저 스크립트 방식을 유지한다.

현재 덱에서는 기존 **지선(Jiseon)** Typecast 음성 중 약국·출구 WAV를 재사용한다. 새 단어 생성은 403 접근 오류로 실패해 나머지 여덟 단어는 Windows 한국어 음성으로 WAV를 미리 저장했다. 각 파일의 provider를 구분한다. 모델 지원·WAV 반환·브라우저 디코딩을 확인했다. 실제 발음의 교육 적합성은 들어보고 검수한다. voice_id와 원문·설정·출처는 `design/assets/audio/manifest.json`에 기록하며 키는 기록하지 않는다.

## 1. 키를 넣을 위치

이 폴더의 **`.env`**를 텍스트 편집기로 열고 다음 값만 채운다. 이미 빈 파일을 만들어 두었다. `.env`는 Git에서 제외되고 HTML 빌드는 읽지 않는다. 키를 채팅이나 문서에 붙여넣지 않는다.

```dotenv
TYPECAST_API_KEY=발급받은_실제_API_키
TYPECAST_VOICE_ID=
```

[Typecast API 콘솔](https://studio.typecast.ai/developers/api)에서 API 키를 발급한다. 소비자 웹 서비스 구독과 API 자격 증명은 구분된다. 선택할 voice_id를 아직 모르므로 처음에는 빈칸으로 둔다.

## 2. 차분하고 또렷한 음성 찾기

저장소 루트에서 실행한다.

```powershell
node --env-file=tools/typecast/.env tools/typecast/cli.mjs recommend
```

한국어 초급 외국인 학습자를 위한 차분한 교육 안내 음성을 기본 설명으로 요청한다. 성별은 지정하지 않는다. 최대 세 후보의 상세 메타데이터를 확인하고 ssfm-v30 지원 후보만 출력한다. 언어 지원은 API 메타데이터로 보장할 수 없으므로 [API 음성 라이브러리](https://studio.typecast.ai/developers/api/voices) 또는 제공된 미리듣기로 실제 한국어 발음을 확인한다.

선택한 `tc_…` 또는 본인 소유 `uc_…` ID를 `.env`의 TYPECAST_VOICE_ID에 넣는다. 요청 설명을 바꾸려면 recommend 뒤에 따옴표로 문장을 전달한다.

## 3. 간판 음성 생성

```powershell
node --env-file=tools/typecast/.env tools/typecast/cli.mjs generate
```

또는 `generate --voice tc_선택한ID`로 지정한다. API 요청은 계정 크레딧을 사용한다. 현재 domain.js의 활성 카드 원문만 합성한다. 모델 `ssfm-v30`, 언어 `kor`, Smart Emotion, 속도 0.85, WAV를 사용한다. 발음·속도는 생성 후 검수해야 한다.

- `design/assets/audio/`: 파일과 원문·voice_id·요청 설정·체크섬 manifest.
- `design/audio-manifest.js`: 브라우저에 공개 가능한 카드 → 로컬 음성 경로.
- `HANNUN.html`: 생성 완료 시 자동 재빌드; 음성까지 base64로 포함.

모든 카드가 성공한 뒤 새 음성 맵을 활성화한다. 중간에 실패하면 기존 맵을 유지한다. 같은 원문·음성·설정의 검증된 기존 파일은 재사용한다. 자동 재시도는 하지 않는다. 실패해도 API 크레딧이 이미 사용됐을 수 있으므로 문제를 확인한 뒤 재실행한다. 다른 음성으로 생성한 기존 파일은 자동 삭제하지 않는다.

API 키가 아직 없으면 실제 합성은 실행하지 않는다. 앱은 미리 저장한 음성 파일만 재생하고 파일이 없으면 오류를 표시한다. 실시간 시스템 TTS로 대체하지 않는다. 생성 파일 재생 실패는 오류 안내와 재시도로 처리하며 다른 목소리로 자동 전환하지 않는다.

## Attribution

`config.json`에 `source: "api-page"`, `generatedBy: "codex"`를 영속 저장했다. 공식 SDK가 자신의 User-Agent에 `typecast-integration/1 (source=api-page; generated_by=codex)`를 추가한다. 직접 User-Agent를 덮어쓰지 않는다. 생성 manifest에도 attribution을 보관한다. 값은 실행 사용자나 기기별로 바꾸지 않는다.

## 설치·검증

도구만 설치할 때:

```powershell
npm ci --prefix tools/typecast --ignore-scripts
node --test tools/typecast/integration.test.mjs
```

현재 환경의 npm 래퍼 경로 오류는 시스템 npm CLI를 직접 실행해 해결했으며 전역 설정을 변경하지 않았다. 테스트는 실제 API를 호출하지 않고 공식 SDK의 요청 URL, 한국어 본문, attribution 헤더, WAV 반환, 인증·모델·잘못된 음성·손상된 파일 검증과 오류 상태를 확인한다. 실제 음성 품질·크레딧·계정 인증은 실제 키를 설정한 뒤 검증한다.

참조: [Typecast llms.txt](https://typecast.ai/docs/llms.txt), [공식 JavaScript SDK](https://github.com/neosapience/typecast-sdk/tree/main/typecast-js).

앱 실행 중 Typecast 호출·실시간 시스템 TTS는 없다. Windows 오프라인 파일 재생성은 `./tools/prepare-offline-audio.ps1`이며 설치된 Microsoft Heami Desktop이 필요하다. Typecast manifest는 기존 생성 기록이고 현재 재생 목록은 design/audio-manifest.js, 추가 파일 기록은 offline-fallback-manifest.json이다. 기존 김밥 파일은 기록으로 보존하지만 현재 덱과 HTML에 포함하지 않는다.
