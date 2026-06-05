# ADR 004 — 컨텍스트 전파 (Reactor Context vs ThreadLocal)

- **상태**: Accepted
- **결정 시점**: 2026-06
- **컨텍스트**: traceId, 인증된 사용자 식별자 등 요청 단위 정보를 서비스 계층까지 안전하게 전파해야 한다.

## 결정

**Reactor Context를 1차 도구로 사용**, MDC와의 다리는 명시적 헬퍼(`ContextHolder`)로 제공.
ThreadLocal·SecurityContextHolder(MVC용) 직접 사용은 **금지**.

## 왜 ThreadLocal이 안 되는가

WebFlux는 단일 요청을 처리하는 동안 스레드를 자유롭게 전환한다.
- `flatMap`은 다른 스케줄러로 옮길 수 있음
- `publishOn` / `subscribeOn`은 명시적으로 스레드를 바꿈
- WebClient 호출은 Netty Event Loop로 전환

ThreadLocal에 저장한 값은 스레드 전환 시 사라진다. 디버깅이 매우 어려워지고, 운영 환경에서 "어떤 요청은 traceId가 있고 어떤 요청은 없는" 비결정적 동작이 발생한다.

## Reactor Context

`Reactor Context`는 Publisher 체인을 따라 **아래에서 위로** 전파되는 불변 키-값 저장소다.
스레드 전환과 무관하게 같은 Publisher 체인 안에서는 일관되게 접근 가능하다.

### 본 보일러플레이트의 구조

```
HTTP 요청 → JwtAuthenticationWebFilter
              └─► contextWrite(userId, traceId)
                   ↓
                Controller → Service
                              └─► ContextHolder.requireUserId() / getTraceId()
```

상세: `common/reactive/ContextHolder.java`, `auth/jwt/JwtAuthenticationWebFilter.java`

### Context 키 관리

매직 스트링을 피하기 위해 `Constants.java`에 상수로 정의:

```java
public static final String CTX_KEY_TRACE_ID = "traceId";
public static final String CTX_KEY_USER_ID = "userId";
```

타입 안정성을 위해 `Class<T>`를 키로 사용하는 대안도 있지만, 본 보일러플레이트는 단순성을 우선해 String 키 사용.

## MDC 다리

Logback의 MDC는 ThreadLocal 기반이라 WebFlux 환경에서 그대로 쓸 수 없다.
필요 시 다음과 같이 명시적으로 다리를 놓는다 (Phase 4 이후 추가 예정):

```java
Mono<T> withMdc(Mono<T> source) {
  return source.contextWrite(ctx -> {
    MDC.put("traceId", ctx.getOrDefault("traceId", "-"));
    return ctx;
  }).doFinally(sig -> MDC.clear());
}
```

또는 Reactor의 [context-propagation 라이브러리](https://github.com/micrometer-metrics/context-propagation)를 도입.

## 인증 컨텍스트 — ReactiveSecurityContextHolder

Spring Security는 두 가지 컨텍스트 홀더를 제공한다:

| 홀더 | 환경 | 저장소 |
|------|------|--------|
| `SecurityContextHolder` | MVC | ThreadLocal |
| `ReactiveSecurityContextHolder` | WebFlux | Reactor Context |

본 보일러플레이트의 `JwtAuthenticationWebFilter`는 후자를 사용한다:

```java
return chain.filter(exchange)
    .contextWrite(ReactiveSecurityContextHolder.withSecurityContext(
        Mono.just(securityContext)));
```

## 트레이드오프

- **장점**: 스레드 전환에 안전, 함수형 합성과 자연스러움
- **단점**: ThreadLocal 기반 라이브러리(MDC, OpenTelemetry 일부, 일부 메트릭)와의 통합에 다리 코드 필요
- **함정**: `contextWrite`는 다운스트림이 아닌 **업스트림**으로 전파됨 — `contextWrite` 호출 위치가 source보다 아래에 있어야 함

## 관련 ADR

- [001 — WebFlux 채택 기준](001-when-to-use-webflux.md)
