# HANNUN Android (구현)

[구현 설계서](../IMPLEMENTATION-DESIGN.md) · [구현 계획서](../IMPLEMENTATION-PLAN.md)를 따른다.

## 구조 — 경량 헥사고날

| 모듈 | 역할 | 의존 |
|---|---|---|
| `:core:domain` | **안쪽 헥사곤**: 모델·규칙·유스케이스와 **포트(인터페이스)**. 순수 Kotlin | kotlinx-coroutines만 |
| `:core:testing` | 포트의 **테스트용 어댑터**(Fake): `FakeClock`, `SequentialIdGenerator`, `TestAppDispatchers`, `RecordingLogger` | domain |
| `:architecture-tests` | 구조 규칙을 실행 가능한 테스트(Konsist)로 강제 | — |
| `:app` | Android 셸 + **조립 루트**(`AppContainer`): 포트에 어댑터를 연결 | domain |

이후 Phase에서 `:core:data`(Room 어댑터), `:core:audio`, `:core:l10n`, `:core:designsystem`, `:feature:*`, `:app`이 추가된다. 어댑터는 항상 도메인 포트를 **구현**하고, 도메인은 어댑터를 모른다.

## 의존성 주입 규칙

- 생성자 주입만 사용한다. 시간(`Clock`)·ID(`IdGenerator`)·스레드(`AppDispatchers`)·로그(`Logger`)는 포트로 받는다.
- 도메인에서 `LocalDate.now()`, `UUID.randomUUID()`, `Dispatchers.*`, `Locale.getDefault()` 등을 직접 호출하면 `:architecture-tests`가 실패한다.
- DI 프레임워크는 쓰지 않는다(ADR-17). `:app`의 `AppContainer`가 어댑터를 선택·주입하며, 도메인은 프레임워크를 import하지 않는다.

## 빌드·테스트

```bash
./gradlew build          # 컴파일 + ktlint + 단위 테스트 + 구조 규칙
./gradlew ktlintFormat   # 스타일 자동 정리
```

JDK 17 이상(검증: JDK 25 + Gradle 9.8.1) 과 Android SDK(`ANDROID_HOME`, platform 37.0, build-tools 36.0.0)가 필요하다.
경로에 비ASCII 문자가 있어 `android.overridePathCheck=true`를 켜 두었다.
