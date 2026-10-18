# 학습 상태·제스처

Phase 8은 화면 렌더링 없이 입력 규칙·학습 전이·저장 연결을 구현한다. 실제 카드 더미와 Compose 포인터 소비·애니메이션 연결은 Phase 9, 이미지·발음 구현은 Phase 10, 부가 다이얼로그는 후속 Phase에서 연결한다. 현재 앱의 학습 라우트는 여전히 자리표시 화면이다.

## 제스처

`CardGestureStateMachine`은 dp 좌표만 받고 Compose·RTL·시스템 시간을 모른다. 탭은 최대 이동 8dp 이내, 가로 잠금은 12dp 이상이면서 가로가 세로의 1.3배를 초과할 때다. 세로 우세는 취소한다. 확정 거리는 `clamp(width × 0.2, 56, 96)`이며 속도는 사용하지 않는다. 물리 왼쪽은 AGAIN, 오른쪽은 GOT_IT다.

처음 포인터만 추적하고 다른 포인터의 이동·해제·취소는 무시한다. 자식이 소비한 입력과 비활성 입력은 추적을 시작하지 않는다. 확정 후에는 호스트가 비행/복귀 완료 또는 카드 교체에 맞춰 `reset()`할 때까지 새 포인터를 차단한다. 실제 확대 버튼의 이벤트 소비 여부는 Phase 9 Compose 통합 테스트로 추가 검증한다.

## Reducer와 효과

`LearnReducer`는 도메인 `SessionView`를 화면의 앞 카드·다음 두 장으로 변환한다. 카드 목록은 방어적으로 복사한 `CardQueue`로 공개한다. 평가·복습 일정·Undo 규칙은 도메인 유스케이스에만 있다.

평가는 `Idle → Committing → Idle`, 저장 실패는 `Committing → Returning → Idle`이다. 저장과 비행이 모두 끝나야 카드·진도·답 띠를 갱신한다. `saved`는 성공 결과의 존재로 계산하여 모순되는 상태를 만들지 않는다. 비동기 저장·비행·복귀·Undo·스킵에는 증가하는 시도 토큰이 있어 이전 콜백이 새 작업을 완료할 수 없다. Undo·스킵 저장 중에도 평가 입력을 잠근다.

탭은 안내·흔들기만 요청하며 평가나 뜻 공개를 하지 않는다. 평가가 완료되면 이전 카드의 답 띠를 4초 표시하고 새 띠가 이전 타이머를 무효화한다. 마지막 카드는 답 토스트와 결과 이동 효과로 대체한다. Undo와 나가기는 띠·타이머를 정리한다. 백그라운드에서는 음성 정지만 요청하며 만료 시점은 유지한다. 동작 줄이기는 비행·복귀 효과에 즉시 완료 모드를 전달하고 저장 배리어는 유지한다.

## ViewModel과 검증

`LearnViewModel`의 스코프는 라우트가 소유하고 UI 디스패처를 주입한다. `accept`는 메인 스레드에 한정하며 상태 잠금을 먼저 게시한 뒤 저장 효과를 시작한다. 실제 `RateCard`·`UndoRating`·`SkipCard`와 원자적 저장소를 사용하고, UI는 저장·타이머 효과를 실행하지 않는다. ViewModel이 정리되면 소유 스코프와 답 띠 타이머가 취소된다.

테스트는 GES 거리·방향·포인터 규칙, 배리어 순서·중복 콜백·전이 조합 불변식, 실제 도메인 저장 롤백·재시도, 가상 시간 4초·이전 띠 교체·백그라운드·라우트 정리를 검사한다. `verifyLearnCoverage`는 **LearnReducer 클래스의 실제 분기 100%**를 강제하며 전체 `check`에 연결되어 있다. 클래스가 누락된 빈 보고서는 허용하지 않는다. 제스처·ViewModel까지 전체 모듈 100%라고 주장하지 않는다.

```powershell
cd android
.\gradlew.bat :feature:learn:verifyLearnCoverage
```

보고서는 `feature/learn/build/reports/jacoco/learnCoverageReport/`에 생성된다. JaCoCo 0.8.14는 [공식 릴리스](https://github.com/jacoco/jacoco/releases/tag/v0.8.14)에서 JDK 25 지원을 확인했고, 실행 전 Gradle SHA-256을 고정했으며 Maven Central 게시 체크섬과 JaCoCo 9개 아티팩트를 대조했다. 검증 메타데이터는 저장소에 포함하고 다운로드·중간 보고서는 커밋하지 않는다.
