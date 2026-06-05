# Reactive 패턴 가이드

WebFlux 환경에서만 적용되는 핵심 패턴과 함정.

## 1. 블로킹 호출 금지

다음 호출은 절대 직접 사용 금지:

- `Thread.sleep()` → `Mono.delay()` / `Flux.delayElements()`
- JDBC API → R2DBC 사용
- `RestTemplate` → `WebClient` 사용
- 동기 파일 I/O (`Files.readAllBytes`) → 비동기 NIO 또는 `subscribeOn(boundedElastic())`
- `CountDownLatch.await()`, `BlockingQueue.take()` → `Sinks` 또는 반응형 스트림

## 2. 불가피한 블로킹 호출의 격리

레거시 라이브러리 호출이 필요할 때:

```java
Mono.fromCallable(() -> legacyBlockingClient.call())
    .subscribeOn(SchedulerProvider.boundedElastic());
```

- `Mono.fromCallable` — 람다 안의 코드를 지연 실행 (구독 시점)
- `subscribeOn(boundedElastic())` — 별도 워커 스레드 풀에서 실행 → Netty Event Loop 차단 방지
- `boundedElastic`은 CPU 코어 수 × 10이 기본 — 풀이 가득 차면 Pending Queue에 쌓임

## 3. Schedulers 선택 가이드

`SchedulerProvider`에 헬퍼 정의됨. 직접 `Schedulers.X()` 호출은 지양.

| Scheduler | 스레드 | 용도 |
|-----------|--------|------|
| `parallel()` | CPU 코어 수 | CPU 바운드 (해시·인코딩·계산) |
| `boundedElastic()` | CPU × 10 (기본) | I/O 블로킹 (JDBC·파일·동기 HTTP) |
| `single()` | 1개 | 순차 처리 보장 필요 시 |
| `immediate()` | 현재 | 테스트·스레드 전환 회피 |

## 4. subscribeOn vs publishOn

| 메서드 | 영향 범위 |
|--------|----------|
| `subscribeOn(scheduler)` | 체인 **전체** 의 source 쪽 (가장 가까운 source부터 스케줄러 변경) |
| `publishOn(scheduler)` | 호출 시점 **이후** downstream의 스케줄러 변경 |

```java
Flux.range(1, 5)
    .map(this::cpuHeavy)            // ← publishOn(parallel)의 영향
    .publishOn(Schedulers.parallel())
    .map(this::lightTransform)      // ← 여전히 parallel
    .subscribeOn(Schedulers.boundedElastic());  // ← 전체 source 쪽
```

## 5. Reactor Context 전파

WebFlux는 스레드를 자유롭게 전환하므로 **ThreadLocal·MDC는 신뢰 불가**. 모든 요청 단위 정보는 Reactor Context로 전파한다.

상세: [ADR 004 — 컨텍스트 전파](../../docs/adr/004-context-propagation.md)

### 주입 (보통 WebFilter에서)

```java
return chain.filter(exchange)
    .contextWrite(ctx -> ctx
        .put(Constants.CTX_KEY_USER_ID, userId)
        .put(Constants.CTX_KEY_TRACE_ID, traceId));
```

### 조회 (Service에서)

```java
ContextHolder.getUserId();      // Mono<Long> (없으면 빈 Mono)
ContextHolder.requireUserId();  // 401 예외 발생
ContextHolder.getTraceId();
```

### 함정

- `contextWrite`는 **upstream 방향**으로 전파됨 — 호출 위치가 source보다 **아래에 와야** 함
- 한 번 `Context`에 들어가면 **불변** — 동일 키 재설정 시 새로운 Context 생성

## 6. 에러 처리 — try-catch 대신 onErrorXxx

```java
mono
    .onErrorReturn(IOException.class, fallbackValue)   // 특정 예외 → 기본값
    .onErrorResume(e -> recoverFlow(e))                // 다른 Mono로 복구
    .onErrorMap(IOException.class, e -> new ApiException(...))  // 예외 변환
    .doOnError(e -> log.error("logging only", e))       // 부수효과만 (예외는 그대로 전파)
```

## 7. 부수효과 — doOnXxx

비즈니스 로직과 부수효과(로깅·메트릭·이벤트 발행)를 명시적으로 분리:

```java
mono
    .doOnSubscribe(sub -> log.debug("subscribed"))
    .doOnNext(value -> log.debug("emitted: {}", value))
    .doOnError(e -> log.error("error", e))
    .doOnSuccess(value -> metric.increment())
    .doFinally(signal -> cleanUp());   // 완료·에러·취소 모두
```

## 8. 백프레셔 (Backpressure)

다운스트림이 처리할 수 있는 양만 producer가 emit하도록 하는 메커니즘.

### 전략 비교

| 메서드 | 동작 | 적합 사례 |
|--------|------|----------|
| `onBackpressureBuffer(size)` | 버퍼링 후 그래도 넘치면 에러/콜백 | 손실 불허, 버스트 흡수 |
| `onBackpressureDrop()` | 새 메시지 폐기 (오래된 우선) | 정기 폴링, 오래된 데이터 신뢰 |
| `onBackpressureLatest()` | 최신값만 유지 | 실시간 상태 동기화 |
| `onBackpressureError()` | 한계 초과 시 OverflowException | 실패 즉시 신호 필요 |

실제 비교: `demo/controller/BackpressureDemoController.java` + 엔드포인트로 직접 시연 가능.

## 9. 반응형 트랜잭션 함정

```java
// ❌ 트랜잭션이 끊김 — 블로킹 호출 + 다른 스케줄러
@Transactional
public Mono<X> bad() {
  return reactiveRepo.findOne()
      .flatMap(x -> Mono.fromCallable(() -> blockingService.call())
          .subscribeOn(Schedulers.boundedElastic()));  // 트랜잭션 컨텍스트 손실
}

// ✓ 모두 반응형으로 통일
@Transactional
public Mono<X> good() {
  return reactiveRepo.findOne()
      .flatMap(reactiveExternalService::call);
}
```

## 10. Sinks (브로드캐스트)

### 종류

| Sink | 구독자 | 용도 |
|------|--------|------|
| `Sinks.many().unicast()` | 1명 | 단일 구독자만 허용 (보통 backpressure buffer로) |
| `Sinks.many().multicast()` | 여러 명 | 다중 구독자, 새 구독 시점부터 수신 |
| `Sinks.many().replay()` | 여러 명 | 과거 메시지 일부 재전송 |
| `Sinks.one()` | N/A | 단일 값만 emit |

### 사용 예 (`NotificationService`)

```java
private final Sinks.Many<NotificationDto.NotificationResponse> sink =
    Sinks.many().multicast().onBackpressureBuffer(1024, false);

public void emit(X value) {
  Sinks.EmitResult result = sink.tryEmitNext(value);
  if (result.isFailure()) {
    log.warn("emit failed: {}", result);
  }
}

public Flux<X> stream() {
  return sink.asFlux();
}
```

상세 트레이드오프: [ADR 005 — Sinks vs Redis Pub/Sub vs Kafka](../../docs/adr/005-sinks-vs-redis-pubsub-vs-kafka.md)

## 11. WebClient + Resilience4j 합성 순서

```java
externalApiWebClient.get().uri("/posts/{id}", id).retrieve().bodyToMono(...)
    .transformDeferred(TimeLimiterOperator.of(...))     // 1. 개별 호출 타임아웃
    .transformDeferred(RetryOperator.of(...))           // 2. 지수 백오프 재시도
    .transformDeferred(CircuitBreakerOperator.of(...)); // 3. 누적 실패율 임계 시 차단
```

순서가 중요하다:
- 안쪽: 가장 짧은 단위(개별 호출)에 적용되는 정책 (TimeLimiter)
- 바깥쪽: 누적 통계 기반 정책 (CircuitBreaker)

## 12. 디버깅 — Reactor Hooks

운영 환경에서는 비활성, 개발·테스트에서는 활성화:

```java
Hooks.onOperatorDebug();   // 스택 트레이스 풍부화 (성능 비용 큼)
```

또는 더 가벼운 옵션:

```java
mono.checkpoint("ArticleService#getArticle")  // 특정 지점 표시
```

## 관련 문서

- [데이터 접근 (R2DBC)](data-access.md)
- [ADR 001 — WebFlux 채택 기준](../../docs/adr/001-when-to-use-webflux.md)
- [ADR 004 — 컨텍스트 전파](../../docs/adr/004-context-propagation.md)
