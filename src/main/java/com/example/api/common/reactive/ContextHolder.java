package com.example.api.common.reactive;

import com.example.api.common.constants.Constants;
import com.example.api.common.exception.ApiException;
import com.example.api.common.type.ApiStatus;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;
import reactor.core.publisher.Mono;
import reactor.util.context.Context;

/**
 * Reactor Context 접근 유틸리티
 *
 * <p>WebFlux는 스레드를 자유롭게 전환하므로 ThreadLocal/MDC는 신뢰할 수 없다
 * 대신 Reactor의 {@link Context}로 traceId, 인증된 사용자 ID 등 요청 단위 정보를 전파한다
 *
 * <p>사용 예 — Service 계층에서 현재 사용자 ID 조회:
 * <pre>
 * return ContextHolder.requireUserId()
 *     .flatMap(userId -&gt; articleRepository.save(Article.of(title, content, userId)));
 * </pre>
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ContextHolder {

  /**
   * Reactor Context에 traceId 주입
   *
   * @param traceId 요청 추적 ID
   * @return Context 변환 함수
   */
  public static java.util.function.Function<Context, Context> withTraceId(String traceId) {
    return ctx -> ctx.put(Constants.CTX_KEY_TRACE_ID, traceId);
  }

  /**
   * Reactor Context에 인증 사용자 ID 주입
   *
   * @param userId 인증된 사용자 식별자
   * @return Context 변환 함수
   */
  public static java.util.function.Function<Context, Context> withUserId(Long userId) {
    return ctx -> ctx.put(Constants.CTX_KEY_USER_ID, userId);
  }

  /**
   * Reactor Context에서 traceId 조회
   *
   * @return traceId (없으면 빈 Mono)
   */
  public static Mono<String> getTraceId() {
    return Mono.deferContextual(ctx ->
        ctx.hasKey(Constants.CTX_KEY_TRACE_ID)
            ? Mono.just(ctx.get(Constants.CTX_KEY_TRACE_ID))
            : Mono.empty());
  }

  /**
   * Reactor Context에서 인증 사용자 ID 조회
   *
   * @return userId (없으면 빈 Mono)
   */
  public static Mono<Long> getUserId() {
    return Mono.deferContextual(ctx ->
        ctx.hasKey(Constants.CTX_KEY_USER_ID)
            ? Mono.just(ctx.get(Constants.CTX_KEY_USER_ID))
            : Mono.empty());
  }

  /**
   * Reactor Context에서 인증 사용자 ID 조회 (필수)
   *
   * <p>사용자 ID가 Context에 없으면 401 UNAUTHORIZED 예외 발생
   *
   * @return userId
   */
  public static Mono<Long> requireUserId() {
    return getUserId()
        .switchIfEmpty(Mono.error(
            new ApiException(HttpStatus.UNAUTHORIZED, ApiStatus.UNAUTHORIZED)));
  }
}
