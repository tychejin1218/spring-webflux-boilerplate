package com.example.api.common.reactive;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.api.common.exception.ApiException;
import com.example.api.common.type.ApiStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * {@link ContextHolder} 단위 테스트
 *
 * <p>Reactor Context에 값을 주입하고 조회하는 동작을 검증
 */
class ContextHolderTest {

  private static final String TEST_TRACE_ID = "trace-abc-123";
  private static final Long TEST_USER_ID = 42L;

  @Nested
  @DisplayName("getTraceId")
  class GetTraceId {

    @Test
    @DisplayName("Context에 traceId가 있으면 그 값을 반환한다")
    void returns_traceId_when_present() {
      Mono<String> result = ContextHolder.getTraceId()
          .contextWrite(ContextHolder.withTraceId(TEST_TRACE_ID));

      StepVerifier.create(result)
          .expectNext(TEST_TRACE_ID)
          .verifyComplete();
    }

    @Test
    @DisplayName("Context에 traceId가 없으면 빈 Mono를 반환한다")
    void returns_empty_when_absent() {
      StepVerifier.create(ContextHolder.getTraceId())
          .verifyComplete();
    }
  }

  @Nested
  @DisplayName("getUserId")
  class GetUserId {

    @Test
    @DisplayName("Context에 userId가 있으면 그 값을 반환한다")
    void returns_userId_when_present() {
      Mono<Long> result = ContextHolder.getUserId()
          .contextWrite(ContextHolder.withUserId(TEST_USER_ID));

      StepVerifier.create(result)
          .expectNext(TEST_USER_ID)
          .verifyComplete();
    }

    @Test
    @DisplayName("Context에 userId가 없으면 빈 Mono를 반환한다")
    void returns_empty_when_absent() {
      StepVerifier.create(ContextHolder.getUserId())
          .verifyComplete();
    }
  }

  @Nested
  @DisplayName("requireUserId")
  class RequireUserId {

    @Test
    @DisplayName("Context에 userId가 있으면 그 값을 반환한다")
    void returns_userId_when_present() {
      Mono<Long> result = ContextHolder.requireUserId()
          .contextWrite(ContextHolder.withUserId(TEST_USER_ID));

      StepVerifier.create(result)
          .expectNext(TEST_USER_ID)
          .verifyComplete();
    }

    @Test
    @DisplayName("Context에 userId가 없으면 UNAUTHORIZED 예외가 발생한다")
    void throws_unauthorized_when_absent() {
      StepVerifier.create(ContextHolder.requireUserId())
          .expectErrorSatisfies(error -> {
            ApiException ex = (ApiException) error;
            assertEquals(ApiStatus.AUTH_UNAUTHORIZED, ex.getApiStatus(), "UNAUTHORIZED 상태여야 한다");
          })
          .verify();
    }
  }
}
