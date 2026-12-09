# 한눈 HANNUN

한국을 여행하는 영어·일본어 사용자가 한국 간판을 익히고 직접 만난 간판을 기록하는 Android 앱입니다. Kotlin, Jetpack Compose, Room을 사용합니다.

- 간판 사진을 보고 뜻을 떠올린 뒤 평가하고 복습합니다.
- 간판 사전에서 수록된 단어를 찾아볼 수 있습니다.
- 사진 갤러리에서 한국어 글자를 읽고 영어 또는 일본어로 자동 번역할 수 있습니다. 첫 번역에 필요한 모델은 Wi-Fi에서 다운로드합니다.

## 실행

Android Studio에서 `android/`를 열고 JDK 25와 Android SDK 37을 설정합니다. `app`의 debug 변형을 실행하면 예시 학습 카드를 사용할 수 있습니다. 테스트와 빌드는 `android/`에서 `./gradlew build --max-workers=2`로 실행합니다. Windows에서는 `gradlew.bat`를 사용합니다.

이 저장소는 개발 소스 공개본입니다. 학습 사진은 [가상 예시](design/assets/PROVENANCE.md)입니다. 자동 번역 및 인식에는 오류가 있을 수 있습니다.

## 공개본의 발음 음성

프로젝트에서 사용한 Typecast 발음 파일을 누구나 내려받을 수 있는 공개 저장소에서 재배포할 권한은 확인되지 않았습니다. Typecast는 생성 음성에 양도할 수 없는 이용권을 부여하며, API 이용에는 별도 계약이 적용됩니다. [Typecast 이용정책](https://typecast.ai/kr/policy/)

이 공개본은 콘텐츠 검증을 위해 발음 파일 자리에 **무음 Ogg**를 포함합니다. 공개본을 빌드하면 발음 버튼은 표시되지만 소리는 나지 않습니다.

## 출처

- [앱에 포함한 폰트와 아이콘의 라이선스](android/core/designsystem/src/main/assets/licenses)
- [Lucide 아이콘 출처](docs/third-party/lucide-assets.json)
- OCR 및 자동 번역에 [Google ML Kit](https://developers.google.com/ml-kit)를 사용합니다. 번역 결과에 Google 출처가 표시됩니다.
