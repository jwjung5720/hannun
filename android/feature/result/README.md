# 결과·세션 수명

`GetSessionResult`가 하나의 저장소 트랜잭션에서 유효 평가 집계와 다음 세션 가능 여부를 조회한다. 다음 학습은 기존 `SessionPlanner`를 사용하며 스킵한 카드는 평가 집계에서 제외한다. 철회된 카드는 놓친 카드 연습 대상에서도 제외한다.

`ResultViewModel`은 결과를 읽을 때 세션을 확정하지 않는다. 홈 이동 시 `FinalizeSession`, 다음 연습 시 원자적으로 이전 결과를 확정하는 `StartSession`을 호출한다. 실패하면 화면과 Undo 권한이 남는다. 결과 Undo는 `UndoRating` 후 학습 화면으로 돌아가며, 완료한 세션은 다시 수정할 수 없다. 빠른 연속 입력은 작업 시작 전에 잠근다.

학습→결과와 결과→학습 이동은 이전 화면의 내비게이션 항목을 제거한다. 결과 Undo로 복귀할 때 이미 종료된 학습 ViewModel을 재사용하지 않고 저장소를 다시 읽는다. 백그라운드 이동·단순 구성 변경은 결과 이탈로 취급하지 않는다. 앱 재시작 때는 기존 `RecoverSessions`가 열린 결과를 확정한다.

시각 기준은 `node android/tools/capture_html_reference.cjs --result`로 격리된 Chrome에서 수집한다. 원본 HTML은 수정하지 않는다. HTML의 결과 미리보기에서 미리보기 전용 안내만 제거하고 같은 3장(알겠음 2·다시 1)의 실제 결과 버튼을 배치해 네이티브와 비교한다. 네이티브 기준 갱신은 명시적 `'-Phannun.updateSnapshots=true'` 실행과 렌더 이미지 확인으로 수행한다.
