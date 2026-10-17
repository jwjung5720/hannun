# 기본 콘텐츠 팩

`source/cards.json`은 편집·검수 원본이며 한국어 브리프를 포함한다. 앱에 들어가는 `app/src/main/assets/content/base/cards.json`에서는 브리프를 제거한다. 이미지 원본은 기존 HTML 프로토타입의 가상 사진, 음성은 Typecast 지선이며 Gemini 비교 자산은 사용하지 않는다.

현재 영어·일본어 모두 **사람 검수 기록이 확인되지 않은 초안**이다. 기존 영어 문구와 일본어 초안 구조는 보존하지만 검수자·검수일을 만들어 넣지 않는다. `ContentRepository`는 `published`만 반환하므로 검수 전 학습 목록은 비어 있다. 이는 콘텐츠 발행 게이트이며 Phase 15 전에 실제 검수 서명을 받아야 한다. 일본어 초안은 한국어 표지와 상황에서 작성하고, 자동 생성된 브리프도 함께 검수한다.

검수 후 해당 로케일에 `reviewed_by`, ISO 날짜 `reviewed_at`를 기록하고 `status`를 `published`로 변경한다. 영어는 항상 발행된 폴백이어야 한다. 일본어 전체를 발행하면 manifest의 `locales`를 `en`, `ja`로 확장하고 `development_only`를 해제한다. 현재 도구의 manifest 발행 설정은 이 전환 시 검토·수정한다. 사람 검수는 자동 검사로 대체하지 않는다.

로컬 재생성에는 Pillow와 기존에 설치된 ffmpeg가 필요하다. 네트워크 요청·TTS 생성·새 약관 동의는 하지 않는다.

```powershell
python android/tools/build_content_pack.py --ffmpeg <local-ffmpeg.exe>
cd android
.\gradlew.bat verifyContent
```

최초 원본 가져오기에만 `--import-prototype`를 추가한다. 기존 원본이 있으면 덮어쓰기를 거부한다. 변환 전 Typecast manifest의 SHA-256을 확인하고, 출력은 1440×1080 WebP와 24 kHz 모노 Vorbis/Ogg로 저장한다. 각 파일의 크기와 SHA-256은 manifest에 포함하며 변환 도구와 원본의 해시는 `source/provenance.json`에 기록한다.

`verifyContent`는 Android 런타임과 같은 `PackValidator`를 Robolectric에서 실행한다. 필수 필드, 중복 ID, 스키마/앱 버전, revision 감소, 경로 탈출, 파일/전체 크기 상한, 체크섬, 이미지 비율·크기, Ogg 형식, 발행 메타데이터, 선언 로케일의 발행 범위를 검사한다. `:core:data:check`에 연결되어 전체 빌드에서도 실행된다. 팩 갱신·압축 해제·활성 포인터 교체는 Phase 16 범위다.
