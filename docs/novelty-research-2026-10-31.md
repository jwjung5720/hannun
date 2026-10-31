# 차별화 아이디어 참신성·근거 조사 — 2026-10-31

과제 발표용으로 "번역 앱이 못 하는 것"을 찾기 위해 세 아이디어의 유사 앱과 학습 연구 근거를 웹에서 조사했다. 앱스토어·웹 검색은 "없음"을 증명하지 못한다. 아래 '찾지 못함'은 이번 검색 범위에서의 결과다. 논문은 초록·2차 요약으로 확인했고 원문 효과 크기는 검증하지 않았다.

## 요약

| 아이디어 | 비슷한 앱 | 학습 근거 | 참신성 판단 |
|---|---|---|---|
| 1. 한눈 속도 훈련(짧게 보여 주고 맞히기, 노출 시간 자동 조절) | 시간제한 테스트(Write It! Korean), 속독용 플래시(Speedreading.com)는 있음. 한글·간판을 ms 단위로 적응 노출하는 앱은 찾지 못함 | L2 단어 인식 훈련이 속도·정확도를 높이고 '자동화'를 만든다는 연구 다수. 독해로의 전이는 불확실 | **높음** |
| 2. 처음 보는 간판 읽기(조각 조합) | 한자 형태소 기반 어휘 앱 다수(Siko Dict, Kantango, 우리말 속뜻사전). 배운 조각으로 '처음 보는 조합'을 만들어 시험하는 앱은 찾지 못함 | 형태소 교육의 어휘 효과는 중간(d≈0.34). 형태소로 처음 보는 단어 뜻을 추론하는 직접 근거는 약함 | **중간** — 한자 학습이 아니라 '간판 문법(명사+가능/불가/금지/전용)'으로 차별화해야 함 |
| 3. 내 거리 읽기 지수(내 사진 속 간판의 아는 단어 %) | LingQ·Migaku는 글·웹페이지의 아는 단어 %를 보여 줌. 카메라 단어장 앱(CapWords, Snapwords, WordSnap)은 배운 단어 수를 셈. 사진 속 글자에 대해 아는 비율을 계산하는 앱은 찾지 못함 | 별도 근거 없음(동기 부여 장치) | **중간** — 개념은 기존(아는 단어 %), 적용 대상(내가 찍은 거리 간판)이 새로움 |

**추천: 1번을 핵심 기능으로, 2번을 보조로.** 1번은 비슷한 앱을 찾지 못했고, 연구 근거도 가장 탄탄하며, 앱 이름 '한눈'과 바로 연결된다.

## 1. 한눈 속도 훈련

- 유사 앱: Write It! Korean은 시계와 경쟁하는 테스트 모드가 있지만 손글씨 앱이고 짧게 보여 주기가 아니다. TOPIK Locker는 단어 목록을 조절할 뿐 노출 시간은 조절하지 않는다. Speedreading.com의 Flash 모드는 모국어 속독용이다.
- 연구:
  - Akamatsu(2008): 일본 대학생 대상 7주 단어 인식 훈련으로 속도·정확도가 개선됐고, 일부 조건에서 단순 가속이 아닌 자동화의 증거가 나왔다.
  - Segalowitz 등(1998): 장기 학습으로 단어 인식이 재구성(자동화)된다.
  - Fukkink·Hulstijn·Simis(2005): 컴퓨터 기반 L2 어휘 접근 훈련. 독해 전이 결과는 원문 확인이 필요하다.
- 현장 근거: 운전자 간판 연구는 짧은 간판을 이해하는 데 약 4초(단어당 약 0.5초)가 걸린다고 본다. 보행자 수치는 찾지 못했다. "간판은 오래 보지 못한다"는 설계 동기로 쓸 수 있다.
- 발표 지표: 카드별 인식에 필요한 최소 노출 시간(ms)의 변화, 처음 보는 사진에서의 정답률.

## 2. 처음 보는 간판 읽기

- 유사 앱: Siko Dict와 Kantango는 한자어를 소리·뜻으로 분해하고, 우리말 속뜻사전은 한자 뜻으로 어휘를 넓힌다. 모두 한자 학습 중심이다.
- 연구: Goodwin & Ahn(2013, 2차 인용)에서 형태소 교육의 어휘 효과는 중간(d=0.34)이고, Zhang 등(2023)은 형태소 인식이 독해에 직간접적으로 영향을 준다고 보고했다. 그림 주석이 형태소 교육보다 추론에 나았다는 소규모 반례도 있다.
- 차별화 방향: 여행자에게 한자는 부담이다. 기존 '해독 조각(terms)' 구조를 그대로 써서 '앞말 + 가능/불가/금지/전용/선불/후불'의 간판 문법으로 가르치고, 학습에 쓰지 않은 조합만으로 평가한다.

## 3. 내 거리 읽기 지수

- 유사 앱: LingQ는 레슨별 모르는 단어 비율, Migaku는 콘텐츠별 이해도 점수를 보여 준다. CapWords와 Snapwords는 사진으로 단어를 모으고 배운 수를 센다.
- 차별화: 이미 구현한 기기 내 OCR과 간판 여권 사진을 사용해 "내가 찍은 거리 간판 중 지금 읽을 수 있는 비율"을 보여 준다. 근거는 동기 부여 수준이며 OCR 오류가 비율을 왜곡할 수 있다.

## 출처

- [Write It! Korean](https://apps.apple.com/py/app/write-it-korean/id1268225657?l=en-GB), [TOPIK Locker](https://chrome.google.com/webstore/detail/topik-locker/ccckoncejajddigoomndclpemjbockeg), [Speedreading.com Flash mode](https://speedreading.com/mode-flash.php), [Batchim](https://apps.apple.com/app/id6751538200)
- [Akamatsu(2008), Applied Psycholinguistics](https://resolve-he.cambridge.org/core/journals/applied-psycholinguistics/article/abs/effects-of-training-on-automatization-of-word-recognition-in-english-as-a-foreign-language/444F17D0B0C4C8F2800DAC0A97DE323B), [Fukkink 등(2005)](https://dare.uva.nl/id/f1b882e9-0170-475e-ae42-1e112abfef57), [Automaticity in L2 word recognition](https://cambridge.org/core/journals/applied-psycholinguistics/article/assessing-the-development-of-automaticity-in-second-language-word-recognition/58465581E3C8C24144D881FD8F1ACD52), [Burrows(2016)](https://mail.readingmatrix.com/files/15-53i723q2.pdf)
- [USSC 간판 기준](https://usscfoundation.org/wp-content/uploads/2018/03/USSC-Guideline-Standards-for-On-Premise-Signs-2018.pdf), [Schieber 발표(RPI)](https://www.lrc.rpi.edu/programs/transportation/pdf/NITSA/schieberNHTSAworkshop.pdf)
- [Siko Dict](https://apps.apple.com/us/app/-/id1587552872), [우리말 속뜻사전](https://appshunter.io/ios/app/id1466747898), [Sino-Korean 형태소 연구(EMNLP 2025)](https://preview.aclanthology.org/dashboard/2025.findings-emnlp.569)
- [형태소 교육 효과(ASHA 2024, Goodwin & Ahn 인용)](https://pubs.asha.org/doi/full/10.1044/2024_AJSLP-24-00319), [W&M Literacy Lab 요약](https://education.wm.edu/centers/literacy-lab/translating-research-into-practice/documents/vocab/word-study-impacts-comprehension-for-all-students.pdf)
- [LingQ 통계](https://lingq-support.groovehq.com/help/understanding-lingq-statistics), [Migaku 시작 가이드](https://migaku.com/starter-guide), [CapWords](https://apps.apple.com/us/app/capwords-ai-learn-languages/id6738896465?uo=4), [Snapwords](https://apps.apple.com/vc/app/language-learning-ai-snapword/id6752134354), [WordSnap](https://hunted.space/product/wordsnap-ai-flashcards-maker)
