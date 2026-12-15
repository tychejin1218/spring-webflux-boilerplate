package com.example.api.external.client;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import io.netty.handler.codec.http.HttpResponseStatus;
import java.time.Duration;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;
import reactor.test.StepVerifier;

/**
 * {@link ExternalApiClient} 테스트
 *
 * <p>실제 외부 API 대신 Reactor Netty 로 띄운 로컬 스텁 서버를 호출해
 * 재시도, 타임아웃, 서킷 브레이커가 실제 HTTP 호출에서 동작하는지 확인한다. Spring 컨텍스트는 띄우지 않는다
 */
class ExternalApiClientTest {

  private static final String INSTANCE_NAME = "external-api";
  private static final String POST_JSON = "{\"userId\":1,\"id\":1,\"title\":\"제목\",\"body\":\"본문\"}";
  private static final String POST_LIST_JSON = "[" + POST_JSON + "," + POST_JSON + "]";
  private static final int MAX_ATTEMPTS = 3;

  /** 스텁 서버가 /posts/{id} 요청을 받은 횟수 */
  private final AtomicInteger requestCount = new AtomicInteger();

  /** 처음 몇 번의 요청을 500 으로 응답할지 */
  private final AtomicInteger failuresBeforeSuccess = new AtomicInteger();

  /** 응답을 늦출 시간 */
  private final AtomicReference<Duration> responseDelay = new AtomicReference<>(Duration.ZERO);

  private DisposableServer server;
  private CircuitBreakerRegistry circuitBreakerRegistry;
  private ExternalApiClient externalApiClient;

  @BeforeEach
  void setUp() {
    server = HttpServer.create()
        .port(0)
        .route(routes -> routes
            .get("/posts/{id}", (request, response) -> {
              boolean fail = requestCount.incrementAndGet() <= failuresBeforeSuccess.get();
              return Mono.delay(responseDelay.get()).then(fail
                  ? response.status(HttpResponseStatus.INTERNAL_SERVER_ERROR).send().then()
                  : response.header("Content-Type", "application/json")
                      .sendString(Mono.just(POST_JSON)).then());
            })
            .get("/posts", (request, response) -> response
                .header("Content-Type", "application/json")
                .sendString(Mono.just(POST_LIST_JSON))))
        .bindNow();

    circuitBreakerRegistry = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
        .slidingWindowSize(2)
        .minimumNumberOfCalls(2)
        .failureRateThreshold(50)
        .build());

    externalApiClient = new ExternalApiClient(
        WebClient.builder().baseUrl("http://localhost:" + server.port()).build(),
        circuitBreakerRegistry,
        RetryRegistry.of(RetryConfig.custom()
            .maxAttempts(MAX_ATTEMPTS)
            .waitDuration(Duration.ofMillis(10))
            .build()),
        TimeLimiterRegistry.of(TimeLimiterConfig.custom()
            .timeoutDuration(Duration.ofMillis(300))
            .build()));
  }

  @AfterEach
  void tearDown() {
    server.disposeNow();
  }

  @Test
  @DisplayName("getPost — 정상 응답을 DTO 로 변환한다")
  void getPost_returns_post() {
    StepVerifier.create(externalApiClient.getPost(1L))
        .assertNext(post -> {
          assertThat(post.getId()).isEqualTo(1L);
          assertThat(post.getTitle()).isEqualTo("제목");
        })
        .verifyComplete();

    assertThat(requestCount.get()).isEqualTo(1);
  }

  @Test
  @DisplayName("getPost — 5xx 응답은 재시도하고, 그 안에 성공하면 결과를 돌려준다")
  void getPost_retries_on_server_error() {
    failuresBeforeSuccess.set(MAX_ATTEMPTS - 1);

    StepVerifier.create(externalApiClient.getPost(1L))
        .expectNextCount(1)
        .verifyComplete();

    assertThat(requestCount.get()).isEqualTo(MAX_ATTEMPTS);
  }

  @Test
  @DisplayName("getPost — 재시도 횟수를 넘으면 오류를 그대로 전달한다")
  void getPost_fails_after_max_attempts() {
    failuresBeforeSuccess.set(Integer.MAX_VALUE);

    StepVerifier.create(externalApiClient.getPost(1L))
        .expectError(WebClientResponseException.InternalServerError.class)
        .verify();

    assertThat(requestCount.get()).isEqualTo(MAX_ATTEMPTS);
  }

  @Test
  @DisplayName("getPost — 응답이 제한 시간을 넘으면 TimeoutException")
  void getPost_times_out() {
    responseDelay.set(Duration.ofSeconds(2));

    StepVerifier.create(externalApiClient.getPost(1L))
        .expectError(TimeoutException.class)
        .verify(Duration.ofSeconds(5));

    assertThat(requestCount.get()).isEqualTo(MAX_ATTEMPTS);
  }

  @Test
  @DisplayName("getPost — 실패가 쌓여 서킷이 열리면 외부를 호출하지 않고 바로 실패한다")
  void getPost_fails_fast_when_circuit_open() {
    failuresBeforeSuccess.set(Integer.MAX_VALUE);

    // 서킷 브레이커는 재시도를 감싸므로, 재시도까지 모두 실패한 호출 1번이 실패 1건으로 기록된다
    StepVerifier.create(externalApiClient.getPost(1L)).expectError().verify();
    StepVerifier.create(externalApiClient.getPost(1L)).expectError().verify();
    assertThat(circuitBreakerRegistry.circuitBreaker(INSTANCE_NAME).getState())
        .isEqualTo(CircuitBreaker.State.OPEN);
    int requestsBeforeOpen = requestCount.get();

    StepVerifier.create(externalApiClient.getPost(1L))
        .expectError(CallNotPermittedException.class)
        .verify();

    assertThat(requestCount.get()).isEqualTo(requestsBeforeOpen);
  }

  @Test
  @DisplayName("getPostList — 목록을 Flux 로 받는다")
  void getPostList_returns_flux() {
    StepVerifier.create(externalApiClient.getPostList())
        .expectNextCount(2)
        .verifyComplete();
  }
}
