# 간판 OCR 원문의 뜻 확인 — 2026-11-10

사용자 요청: OCR로 글자를 읽은 뒤 앱에 등록되지 않은 단어도 뜻을 확인하는 기능까지 추가한다. 번역을 검수된 사전 정의와 구분한다.

## 제공 범위

- 사진 상세에서 OCR 실행 후 `Automatic translation` / `自動翻訳` 영역을 연다. 한국어 입력을 고쳐 `Translate with Google` / `Google で翻訳`를 누르면 앱 화면 언어(en/ja)로 번역한다.
- 기존 콘텐츠 카탈로그의 수량과 무관하게 `SignTranslator` 포트와 `TranslateSignText` 유스케이스로 처리한다. 어댑터는 Google ML Kit on-device translation 17.0.3이다. 번역 입력의 최대 길이는 공백 제거 후 2,000자다.
- 기기 내 번역 모델이 없으면 자동으로 내려받지 않는다. 사용자가 용량 안내를 보고 다운로드를 확인한 뒤 Wi-Fi로 필요한 모델을 받는다. 모델은 언어당 약 30 MB이며 실제 다운로드·저장 크기는 언어와 SDK에 따라 다르다. 준비된 모델은 다시 내려받지 않는다.
- 한국어→영어, 한국어→일본어를 지원한다. 일본어는 영어를 경유하는 모델이므로 추가적인 품질 손실이 있을 수 있다. 상호명·고유명사·오독·짧은 문맥에서 오류가 가능하다.
- 사진·원문을 번역 서버에 전송하지 않는다. 모델 다운로드와 SDK의 익명 진단 통신 가능성은 안내한다. 첫 요청 전에는 번역 클라이언트를 생성하지 않고, 요청 종료·실패·취소 후 닫는다.
- 번역 결과와 사용자가 수정한 입력은 일시적인 화면 상태다. 기존 OCR 저장 원문, Room v7, 콘텐츠 팩, 사전 정의, 음성, 학습 진도는 변경하지 않는다. 재진입 후 필요하면 다시 번역한다.
- 결과는 `Automatic translation`으로 표시하며 Google 공식 attribution 배지를 함께 제공한다. `About translation`에는 처리 범위와 개인정보·면책 안내가 있다. 모델 다운로드 실패 후 재시도할 수 있고 사진은 유지한다.

## 상태 안전성

요청은 사진 ID·입력 문자열·언어로 식별한다. 새 요청은 이전 요청을 취소하고 시도 번호를 갱신한다. 완료가 늦더라도 이전 결과가 새 결과를 덮지 않는다. 입력·사진·언어가 현재 화면과 일치하는 결과만 표시한다. OCR 재실행·사진 삭제 시 번역 상태를 비운다. 같은 요청의 중복 실행을 막는다.

## 검증

도메인: 미등록 단어·공백·길이 제한·빈 결과·모델 다운로드 동의·실패·코루틴 취소.
ViewModel: 수정된 입력 번역과 원문 보존·늦은 응답·언어 변경·중복 요청·실패 후 재시도·삭제와 경쟁.
어댑터: 미동의 시 다운로드 없음·다운로드 완료 후 번역·기존 모델 재사용·실패/취소 후 자원 해제.
UI: 원문 수정 후 이전 결과 숨김·다운로드 확인·일본어 200% 글꼴과 언어 불일치 결과 숨김.

실제 실행 결과와 기기 확인 범위는 IMPLEMENTATION-PLAN.md에 기록한다. 자동 테스트는 실제 모델 번역 품질이나 대상 사용자 검수를 대신하지 않는다.

## 공식 근거와 자산

- https://developers.google.com/ml-kit/language/translation/android
- https://developers.google.com/ml-kit/language/translation
- https://developers.google.com/ml-kit/language/translation/translation-guidelines
- https://cloud.google.com/translate/attribution
- 배지 원본: https://docs.cloud.google.com/static/translate/images/google-translate-attribution.zip 의 `png/contact@example.test`. 변형 없이 `android/feature/gallery/src/main/res/drawable-nodpi/google_translate_attribution.png`에 사용한다. Google 상표 자산이며 공식 번역 출처 표시 지침에 따른다.

API 키·유료 서버·웹 스크래핑·자동 학습 카드 생성·자동 발음 생성은 추가하지 않는다. 공개 출시 검수 게이트를 통과한 것으로 표시하지 않는다.
