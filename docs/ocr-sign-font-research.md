# 한국 간판 글꼴과 OCR 정확성 조사

조사일: 2026-11-01. 대상은 외국인이 간판을 촬영해 발음·단어 뜻·업종을 확인하는 기능이다. 우선순위는 잘못 읽은 글자에 그럴듯한 설명을 붙이지 않는 것이다.

이 문서는 실측 전 공식 문서·모델 배포 파일 목록·라이선스·연구·현재 앱 코드를 조사한 기록이다. 이후 같은 날짜에 공개 표본 64개로 S20/PC 추론을 진행했다. 실제 결과와 한계는 [소규모 실측 보고서](ocr-sign-font-pilot.md)를 따른다. 이전 S20 사진 한 장의 OCR 성공은 글꼴 강건성 검증이 아니다. 제품 OCR 코드는 변경하지 않았다.

## 1. 현재 판단

- ML Kit를 비교 기준으로 유지하고, 한국어 전용 `korean_PP-OCRv5_mobile_rec`를 첫 비교 후보로 삼는다. 정확도가 더 좋다고 확인된 것은 아니다.
- 사진 전체에서 글자 위치를 찾는 검출과, 잘라낸 글자를 읽는 인식을 분리해 평가해야 한다. 정답 위치로 잘라 준 이미지의 성적을 촬영 사진 전체의 성적으로 표시하지 않는다.
- 글꼴 변형, 촬영 품질, 이미지 축소, 다른 간판 혼입을 별도 원인으로 기록한다. 엔진을 바꿔도 입력 단계의 문제는 남을 수 있다.
- 불확실성을 감지하면 해당 문구의 발음·뜻·업종 생성은 보류한다. 일치하는 복수 결과나 높은 confidence만으로 정답을 보장하지 않는다. 모든 오독을 자동 감지할 수 있다는 주장도 하지 않는다.

## 2. 현재 앱에서 확인한 사실

조사 기준 구현: OCR 수정 `df15502`, 검증 기록 `758767d` 이후의 코드.

- `android/app/src/main/kotlin/app/hannun/app/MlKitSignTextReader.kt`: 앱 포함형 한국어 ML Kit를 요청 때 초기화하고, 블록별 줄의 `text`만 `List<String>`으로 반환한다. 위치·모서리·confidence를 보존하지 않는다.
- `android/core/data/src/main/kotlin/app/hannun/core/data/AndroidDiscoveryPhotos.kt`: 가져온 사진은 회전 보정 후 긴 변 최대 1600px, JPEG 품질 85로 재인코딩한다. EXIF를 제거하고 앱 전용 폴더에 보관한다.
- 갤러리는 이 안전한 사진의 사본을 읽는다. 현재 보관된 사진을 확대해도 축소 전에 없어진 문자 디테일은 복구되지 않는다.
- `android/gradle/libs.versions.toml`: `com.google.mlkit:text-recognition-korean:16.0.1` 사용.

축소가 현재 오독의 실제 원인이라고 실측한 것은 아니다. 다만 비교해야 할 변수다. 개선 실험은 원본에서 대상 영역을 먼저 잘라 OCR에 쓰는 경로와 현행 1600px 보관본을 비교한다. 원본을 계속 보관하는 정책 변경이나 단순한 최대 해상도 상향은 아직 결정하지 않는다. 메모리·EXIF 제거·파일 수명도 함께 검증해야 한다.

## 3. 글꼴 문제의 성격

장식 글꼴·곡선 배치·방향 혼합·가려짐은 장면 문자 인식 연구에서 별도 어려움으로 다룬다. 일반 문서/영수증의 성능이나 영문 WordArt의 성능을 한국 간판의 정확도로 대체할 수 없다. [장면 문자 연구](https://openaccess.thecvf.com/content/ICCV2023/html/Jiang_Revisiting_Scene_Text_Recognition_A_Data_Perspective_ICCV_2023_paper.html)

ML Kit는 충분한 문자 픽셀과 초점을 권장한다. 이는 입력 품질 조건이며, 조건을 충족하면 장식 글꼴을 정확히 읽는다는 보증은 아니다. [Android 가이드](https://developers.google.com/ml-kit/vision/text-recognition/v2/android)

OCR confidence의 과신을 다룬 연구도 있다. 이 연구가 현행 한국어 ML Kit의 오류율을 측정한 것은 아니지만, SDK 점수를 검증 없이 정답 확률로 보여주면 안 된다는 설계 근거가 된다. [confidence 보정 연구](https://www.amazon.science/publications/on-calibration-of-scene-text-recognition-models)

## 4. 비교할 엔진

| 후보 | 확인한 지원과 조건 | 판단 / 미검증 범위 |
|---|---|---|
| ML Kit Korean v2 | 한국어 공식 지원, Android 입력·줄/단어 위치·점수 API, 현재 S20에서 단일 사진 실행 성공 | 기준선. 장식 글꼴별 성적과 실제 confidence 분포 미측정 |
| PaddleOCR 한국어 전용 PP-OCRv5 인식기 | 배포처 Apache-2.0 표기, 모델 저장 크기 약 14MB, 한국어·영어·숫자 지원 | 첫 비교 후보. 검출기·사전·런타임·전후처리가 별도로 필요 |
| EasyOCR | 공식 코드의 한국어 `ko` 지원, Python/PyTorch 경로, Apache-2.0 | PC 비교 후보. 공식 Python 예제가 Android/Kotlin 즉시 통합을 의미하지 않음 |
| Tesseract + Tesseract4Android | 한국어 학습 파일과 Android 래퍼 존재, 학습 파일 Apache-2.0 | 자른 문자 비교용 후보. 한국 장식 간판에서 더 낫다는 근거는 확보하지 못함 |

ML Kit `Text.Line`은 bounding box·corner points·confidence를 제공한다. 구형 Play services의 비포함형 라이브러리는 점수가 없을 수 있으며 0을 반환한다는 공식 설명이 있다. 현행 앱은 포함형이다. 점수 유무와 실제 분포는 기기에서 확인한다. [API](https://developers.google.com/android/reference/com/google/mlkit/vision/text/Text.Line), [언어](https://developers.google.com/ml-kit/vision/text-recognition/v2/languages)

PaddleOCR의 한국어 모델 카드에 적힌 88.0%는 제공자의 한국어 평가셋에서 문장 내 한 글자라도 틀리면 오답으로 계산한 성적이다. 한국 간판·S20·ML Kit와 동일 조건의 비교가 아니므로 우열 판단에 사용하지 않는다. 약 14MB는 인식 모델의 저장 크기이며 추가 APK 용량·RAM·전체 처리 시간은 아니다. [모델 카드](https://huggingface.co/PaddlePaddle/korean_PP-OCRv5_mobile_rec), [파일](https://huggingface.co/PaddlePaddle/korean_PP-OCRv5_mobile_rec/tree/main)

Paddle의 일반 `PP-OCRv5_mobile_rec`와 한국어 전용 모델은 구분해야 한다. 일반 다국어 소개 문구만 보고 한국어 모델을 잘못 선택하지 않는다. [언어별 모델 표](https://github.com/PaddlePaddle/PaddleOCR/blob/main/docs/version3.x/algorithm/PP-OCRv5/PP-OCRv5_multi_languages.en.md)

공식 Android 배포 문서는 PP-OCRv3/v4/v5 mobile의 C++/Paddle Lite 경로를 제공하지만 검증한 모델 외에는 호환되지 않을 수 있다고 명시한다. 이 문서만으로 한국어 전용 모델의 현행 Android 프로젝트 호환성을 확정하지 않는다. [기기 배포](https://paddlepaddle.github.io/PaddleOCR/main/en/version3.x/deployment/on_device_deployment.html)

PaddleX에는 한국어 v5 모델의 ONNX 지원 항목도 있다. ONNX Runtime은 Android Java/C++ 실행 경로를 제공한다. CPU에서 원본 결과 일치를 먼저 검사하고, 가속·양자화는 정확도 회귀 후 선택한다. 변환 성공만으로 S20 실행이 검증되지는 않는다. [지원 모델](https://github.com/PaddlePaddle/PaddleX/blob/release/3.7/paddlex/inference/utils/official_models.py), [Android 실행](https://onnxruntime.ai/docs/tutorials/mobile/)

EasyOCR 참고: [프로젝트](https://github.com/JaidedAI/EasyOCR), [언어 설정](https://github.com/JaidedAI/EasyOCR/blob/master/easyocr/config.py). Tesseract 참고: [한국어 모델](https://github.com/tesseract-ocr/tessdata_fast/blob/main/kor.traineddata), [학습 파일 라이선스](https://github.com/tesseract-ocr/tessdata_fast/blob/main/LICENSE), [Android 래퍼](https://github.com/adaptech-cz/Tesseract4Android), [입력 품질 가이드](https://tesseract-ocr.github.io/tessdoc/ImproveQuality.html).

## 5. 평가 데이터 후보

### K-STR-Bench

한국어 장면 문자를 조건별로 평가하는 공개 벤치마크다. GIST_Signboard에는 장식·곡선·불완전·방향 혼합·낮은 가시성 등의 태그가 있다. GIST 자료는 제작자 CC BY 4.0, KAIST 부분은 CC BY-SA 3.0, 원본 AIHub 자료는 별도 이용 조건이다. 전체에 하나의 라이선스를 적용하지 않는다. 잘린 문자 인식 평가와 전체 장면 검출 평가를 구분한다. [제작자 저장소](https://github.com/hoonisone/K-STR-Bench)

### AI Hub

`야외 실제 촬영 한글 이미지`는 다양한 글꼴의 간판·책표지, 위치와 글자 라벨을 제공한다. 정면 인쇄 문서와 다른 거리 환경을 평가할 후보지만 원본 다운로드는 신청·승인과 이용 조건 확인이 필요하다. [데이터 105](https://aihub.or.kr/aihubdata/data/view.do?dataSetSn=105)

`한국어 글자체 이미지`는 다양한 인쇄체·손글씨와 실제 촬영 자료를 포함한다. 합성/글자체 자료는 글꼴 변수를 통제하는 데 쓰고, 실환경 성적은 별도로 낸다. [데이터 81](https://aihub.or.kr/aihubdata/data/view.do?dataSetSn=81)

공개 시험 자료가 기존 엔진의 학습에 포함됐는지는 모두 확인할 수 없다. 현대적인 로고와 실제 여행 촬영을 대표하려면 별도의 최근 직접 촬영 평가가 필요하다. 외국인의 사진·앱 내 보관 사진을 동의 없이 연구용 학습 자료로 모으지 않는다. 공개 자료도 원본을 앱에 포함하는 것과 평가에 사용하는 조건을 구분한다.

## 6. 재현 가능한 비교 절차 제안

아래 수량은 실측 결과가 아닌 초기 실험 설계다.

1. 작은 설치/입출력 검증용 자료와, 최종 평가 자료를 구분한다. 원본·라벨·버전·라이선스·SHA-256을 기록하고 검증한 파일만 사용한다.
2. 초기 진단 표본은 서로 다른 간판 약 300장으로 구성한다. 일반 인쇄체, 붓/손글씨, 로고/장식체, 곡선/세로, 야간/반사, 가림/여러 간판을 주 조건으로 나누고 중복 태그도 보존한다. 조건별 50장은 진단용 목표이며 출시 충분 표본이라는 뜻은 아니다.
3. 한국어 검수자가 원본을 보고 문구와 대상 영역을 작성한다. 두 검수자의 의견이 다르면 불확실 라벨로 남겨 정답을 지어내지 않는다. 로고만 있는 사진과 사람이 읽기 어려운 사진도 보류 동작 평가에 포함한다.
4. 같은 간판의 원본·축소본·보정본은 같은 그룹으로 유지한다. 다른 각도의 같은 매장 사진도 학습/기준 조정/최종 시험 사이에 나누지 않는다. 공통 체인 로고의 누출도 점검한다.
5. 인식만 비교할 때는 모든 엔진에 같은 정답 영역을 입력한다. 전체 촬영 비교는 각 엔진의 검출기까지 포함한다. 한쪽만 정답 crop을 받아 유리해지지 않게 한다.
6. 현행 전체 1600px/JPEG85와, 원본 영역 선추출 경로를 비교한다. 대비/회전 보정은 실험군으로 추가하며 무조건 개선된다고 가정하지 않는다. 생성형 복원이나 언어모델 자동 교정은 기본 비교에서 제외한다.
7. 검증용 자료에서 보류 기준을 정하고 잠근 뒤 최종 시험에 한 번 적용한다. 모델 confidence 0.9 같은 임의 기준을 정확도 90%로 해석하지 않는다. 여러 엔진 점수의 단순 평균도 금지한다.
8. S20에서 비행기 모드, 첫 실행/반복 실행, 짧은/긴 문구, 화면 회전·이탈·취소를 포함해 실행한다. 모델·런타임 버전, CPU/가속 설정, 처리 시간·peak 메모리·APK 증가를 기록한다. 다른 기기 벤치마크를 S20 수치로 옮겨 적지 않는다.

## 7. 필수 지표와 결과 보류

| 지표 | 정의 / 목적 |
|---|---|
| 문구 완전 일치율 | 선택한 대상 문구를 빠짐·추가 없이 정확히 읽은 비율 |
| 문자 오류율 CER | 치환·삽입·삭제 수 / 정답 문자 수. NFC 정규화 후 한글 음절 기준을 명시 |
| 검출 누락·다른 간판 혼입 | 글자 인식 모델 문제와 대상 선택 문제를 구분 |
| 답변 제공률 | 전체 대상 중 앱이 발음·뜻 등의 답을 제공한 비율 |
| 제공한 답의 오류율 | 제공한 답 중 잘못된 답의 비율. 모든 답을 보류해 좋아 보이는 지표를 막기 위해 제공률과 함께 표시 |
| 오독 통과율 | 틀린 OCR이 보류되지 않고 발음·뜻·업종으로 전달된 빈도. 전체 기준과 제공 답 기준을 각각 기록 |
| 언어 설명 오류 | OCR이 맞아도 단어 분리·다의어·상호 발음·업종이 틀린 경우를 별도 기록 |
| 지연·자원 | 첫 실행/반복의 p50/p95, 실패/시간초과, peak 메모리, 추가 설치 용량 |

공백·문장부호를 제외한 성적을 보조 지표로 낼 수 있지만 원래 완전 일치 성적을 대신하지 않는다. 실제로 읽어야 할 글자를 무시해 정확도가 올라가 보이게 하지 않는다.

표본 오답 0건은 오류율 0%의 증명이 아니다. 예를 들어 대표성 있는 독립 평가에서 제공 답 300건이 모두 맞더라도, 단순 이항 가정의 단측 95% 상한은 `1 - 0.05^(1/300)` 약 1%다. 실제 간판·조건 간 상관과 새로운 글꼴로의 분포 변화는 이 계산만으로 해결되지 않는다. 허용 오류율은 출시 기준으로 별도 합의해야 하며 여기서 임의 확정하지 않는다.

결과가 불안정한 문구는 읽기/뜻 생성을 보류한다. 상호가 불명확해도 별도로 확실히 읽은 보조 문구는 평가된 기준을 통과할 때만 처리한다. 두 엔진이 같은 오답을 낼 수 있고, 사전에 있는 단어로 오독할 수도 있으므로 일치/사전 수록 여부만으로 확정하지 않는다. 가게 종류는 실제 사진 속 업종 근거와 연결하며 상호 뜻에서 추측하지 않는다.

## 8. 다음 실행 범위

먼저 현재 엔진의 위치·점수를 보존하는 독립 평가 경로와 원본 crop/현행 보관본 비교를 준비하는 것이 합리적이다. 제품 결과 화면에 신뢰 등급을 먼저 노출하지 않는다. 다음으로 같은 자료에서 Paddle 한국어 모델의 PC 결과를 비교하고, 유의미한 개선 또는 서로 다른 오류가 확인될 때 S20 독립 실험을 진행한다. 제품 앱의 DB·갤러리·기존 사진을 평가용 변경으로 오염시키지 않는다.

모델 다운로드 전 정확한 파일·크기·체크섬·라이선스를 고정한다. Apache 표기만으로 모든 부속 런타임·데이터까지 같은 조건이라고 가정하지 않는다. AIHub 계정 신청·약관 동의는 대신 수행하지 않았다. 본 조사만으로 OCR 엔진 교체, 모델 정확도, 장식 간판 지원 완료를 선언하지 않는다.
