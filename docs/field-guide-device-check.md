# S20 간판 사전 확인 — 2026-10-20

이 문서의 사진은 ADR-33 시점의 이전 디자인이다. 2026-10-21 ADR-34 전체 디자인은 별도 네이티브 PNG로 검증했으며, 현재 ADB 연결 기기가 없어 새 디자인의 S20 업데이트/캡처는 아직 수행하지 못했다.

- 기기: Samsung Galaxy S20 Ultra, SM-G988N, 캡처 1080×2400.
- 구현: `2056651`, 기존 설치를 `adb install -r`로 업데이트. 사용자가 잠금을 해제한 뒤 확인했다.
- 확인 흐름: 홈 → Field guide → `restroom` 검색 → 화장실 상세 → 상세 닫기 → 홈 복귀. 앱 패키지를 확인한 화면에서만 터치와 캡처를 수행했다.
- 실제 확인: 간판 사진·한국어·검수 전 번역·상황·유용한 한국어/영어 예문·Hear the sign/Copy useful phrase 버튼 표시. 사용자 진도를 초기화하거나 새 학습 세션을 만들지 않았다.
- 범위: 이번 확인은 탐색/검색/상세의 기기 스모크 테스트다. 발음 지연·음질·실제 클립보드 복사·비행기 모드·TalkBack·출시 E2E 전체를 완료한 증거는 아니다. 발음/복사 콜백과 오류/복원/실제 번역 로케일은 별도 Robolectric 회귀가 검사한다.

## 실제 화면

![S20 간판 사전](screenshots/field-guide-s20.png)

![S20 간판 상세](screenshots/field-guide-detail-s20.png)

원본 PNG SHA-256:

```text
field-guide-s20.png         f87958041beb5082f7e6eed5b61e4112e7619b542f4b20c59b697017c538d195
field-guide-detail-s20.png  0ebdaf5458c82f00802362e37910305ad0248a6dc2fa689bc15a32a137cef920
```
