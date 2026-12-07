# 테스트 공통 컨벤션 (WebFlux)

## 메서드 네이밍

- 형식: `{대상메서드}_{시나리오}` (영문)
- 예시:
  - `getArticle_returns_response_when_found`
  - `getArticle_throws_not_found`
  - `insertArticle_uses_userId_from_context`
  - `insertArticle_throws_when_no_userId_in_context`

## DisplayName (한국어)

- Service: `"기능 — 시나리오"` (예: `"getArticle — 존재하는 ID는 응답을 반환한다"`)
- Controller: `"HTTP메서드 URI — 시나리오"` (예: `"GET /articles/{id} — 정상 조회"`)
- Repository: `"메서드 — 검증 내용"` (예: `"findActiveById — 삭제된 행은 제외한다"`)

## 비동기 결과 검증 — StepVerifier

```java
StepVerifier.create(mono)
    .expectNext(expectedValue)         // 또는 expectNextMatches(predicate)
    .verifyComplete();                 // 정상 완료
```

- `verify()` / `verifyComplete()` 호출 누락 시 검증되지 않음 — 항상 확인
- 에러 검증: `expectError(Class)` 또는 `expectErrorSatisfies(consumer)`
- 다중 emit: `expectNextCount(n)` 또는 `expectNext(v1).expectNext(v2)...`

## AssertJ + StepVerifier 조합

```java
StepVerifier.create(mono)
    .assertNext(response -> {
      assertThat(response.getId()).isEqualTo(1L);
      assertThat(response.getTitle()).isEqualTo("제목");
    })
    .verifyComplete();
```

`expectNextMatches` 대신 `assertNext`를 쓰면 실패 시 AssertJ의 풍부한 에러 메시지를 활용 가능.

## Mockito 사용 패턴

| 시나리오 | 작성 |
|---------|------|
| 단순 반환 | `when(repo.findById(1L)).thenReturn(Mono.just(entity));` |
| 빈 결과 | `when(repo.findById(anyLong())).thenReturn(Mono.empty());` |
| 예외 발생 | `when(repo.save(any())).thenReturn(Mono.error(new ApiException(...)));` |
| 동적 응답 | `when(repo.save(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));` |
| 호출 검증 | `verify(repo, times(1)).save(any());` |

## Reactor Context 주입

```java
Mono<X> mono = service.someMethod()
    .contextWrite(ContextHolder.withUserId(99L));   // 호출 위치는 source보다 아래
```

## 임포트 경로

- `com.example.api.*` (프로젝트 패키지)
- `reactor.test.StepVerifier`
- `org.springframework.test.web.reactive.server.WebTestClient`
- `org.testcontainers.postgresql.PostgreSQLContainer` (Testcontainers 2.x, 비제네릭)
- `org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest`
- `org.springframework.boot.testcontainers.service.connection.ServiceConnection`
- `org.junit.jupiter.api.*`
- `org.mockito.*` (`Mockito.*`, `MockitoExtension`)
- `org.assertj.core.api.Assertions.*` (assertThat 등)

## 금지

- `@MockBean` 사용 금지 → **`@MockitoBean`** 사용 (Spring 7+)
- `@WebFluxTest` 사용 금지 → `WebTestClient.bindToController` 사용 (Repository 는 `@DataR2dbcTest` 사용)
- `.block()` 명시적 호출 지양 (테스트 내 fixture 정리 등 불가피한 경우에만)
- `Thread.sleep()` 금지 → `StepVerifier.withVirtualTime` 또는 `Duration` 기반 검증
