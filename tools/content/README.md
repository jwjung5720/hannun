# 콘텐츠 팩 제작

표준 Python만 사용한다. 원본 카드·검수 상태를 바꾸지 않고 결정적인 ZIP·크기·SHA-256을 만든다. 파일 누락·경로 이탈·심볼릭 링크·중복 ID·서로 다른 동명 파일·출력으로 원본 덮어쓰기는 거부한다. 빌드 도구는 사람 검수나 Android 런타임 검증을 대신하지 않는다.

```powershell
python -m unittest discover -s tools/content -p test_build_pack.py
python tools/content/build_pack.py android/app/src/main/assets/content/base .tmp/candidate.zip --version candidate-1
```

완성된 후보는 Android의 **같은 PackValidator·설치기**로 검증한다.

```powershell
cd android
.\gradlew.bat :core:data:verifyExternalPack '-Phannun.packArchive=C:/absolute/path/candidate.zip' --max-workers=2
```

추가 원본 디렉터리마다 `cards.json`·`images/`·`audio/`를 준비하면 동일한 도구로 20장·100장까지 합친다. 출판 후보는 카드 수와 en/ja의 실제 검수 메타데이터도 강제한다.

```powershell
python tools/content/build_pack.py android/app/src/main/assets/content/base .tmp/next.zip --version candidate-20 --additional-source content/pending --release-count 20
```

검수자가 실제 검수한 번역에만 `status=published`, `reviewed_by`, ISO 날짜 `reviewed_at`을 기록한다. 도구가 이름·서명·발행 상태를 생성하지 않는다. `--release-count`를 생략한 ZIP은 초안도 포함할 수 있으므로 배포 승인이 아니다. 위 명령도 현재 초안·미완성 자산 때문에 실패하는 것이 정상이다.

사진은 4:3 WebP·장변 1440px 이하로 준비하고 실제 사진을 보며 `focus=[x,y,w,h]`를 조정한다. 변환기는 로컬에 검증·설치한 ffmpeg 등을 사용한다. 음성은 기존 `tools/typecast/README.md` 절차로 생성해 Ogg 파일을 준비한다. Typecast 비밀 키는 기존 환경 파일에만 두고 아카이브·로그·Git에 넣지 않는다. 이미지 형식·초점·음성·카드 스키마·로케일 필드는 최종 Android 검증기가 검사한다.

기존 `android/tools/build_content_pack.py`는 초기 기본 팩의 WebP/Ogg 자산 변환용이다. 이 도구는 완성된 원본을 배포 ZIP으로 묶고 합치는 역할을 한다. 출판 카드 수에서는 모든 원본의 철회 목록을 합쳐 제외하며, null·숫자 검수자와 대소문자 충돌 경로를 거부한다. PRD의 실제 출시 기준은 100장·범주별 15장이며 `--release-count 20`은 개발 후보 확인용이다.

검증 후 ZIP과 출력 설명자를 같은 배포에서 제공한다. 조회 JSON에는 `pack_version`, `schema_version=1`, `min_app_version`, 공개 HTTPS `archive_url`, `size`, `sha256`을 넣는다. 운영 주소·출시 서명·실제 검수 승인 전에는 업로드하거나 활성화하지 않는다.
