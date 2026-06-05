package com.example.api.external.client;

import com.example.api.external.dto.ExternalPostDto;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import io.github.resilience4j.reactor.retry.RetryOperator;
import io.github.resilience4j.reactor.timelimiter.TimeLimiterOperator;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 외부 API 클라이언트 (JSONPlaceholder 데모)
 *
 * <p>Resilience4j Reactor 데코레이터를 명시적으로 합성하여 회복탄력성 패턴을 적용한다
 * 어노테이션 방식(@CircuitBreaker 등)도 가능하지만, 합성 방식이 반응형 파이프라인에 더 자연스럽고
 * 합성 순서를 명확히 제어할 수 있다
 *
 * <p>합성 순서 (Mono 기준 안쪽 → 바깥쪽):
 * <ol>
 *   <li>WebClient 호출</li>
 *   <li>TimeLimiter — 개별 호출 타임아웃</li>
 *   <li>Retry — 지수 백오프로 재시도</li>
 *   <li>CircuitBreaker — 누적 실패율 임계 초과 시 차단</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalApiClient {

  private static final String INSTANCE_NAME = "external-api";

  private final WebClient externalApiWebClient;
  private final CircuitBreakerRegistry circuitBreakerRegistry;
  private final RetryRegistry retryRegistry;
  private final TimeLimiterRegistry timeLimiterRegistry;

  /**
   * 외부 게시글 단건 조회
   *
   * @param id 외부 게시글 ID
   * @return 게시글 응답
   */
  public Mono<ExternalPostDto> getPost(Long id) {
    return externalApiWebClient.get()
        .uri("/posts/{id}", id)
        .retrieve()
        .bodyToMono(ExternalPostDto.class)
        .transformDeferred(TimeLimiterOperator.of(timeLimiterRegistry.timeLimiter(INSTANCE_NAME)))
        .transformDeferred(RetryOperator.of(retryRegistry.retry(INSTANCE_NAME)))
        .transformDeferred(CircuitBreakerOperator.of(
            circuitBreakerRegistry.circuitBreaker(INSTANCE_NAME)))
        .doOnError(e -> log.warn("getPost failed: id={}, cause={}", id, e.toString()));
  }

  /**
   * 외부 게시글 목록 조회
   *
   * @return 게시글 스트림
   */
  public Flux<ExternalPostDto> getPostList() {
    return externalApiWebClient.get()
        .uri("/posts")
        .retrieve()
        .bodyToFlux(ExternalPostDto.class)
        .transformDeferred(CircuitBreakerOperator.of(
            circuitBreakerRegistry.circuitBreaker(INSTANCE_NAME)))
        .doOnError(e -> log.warn("getPostList failed: cause={}", e.toString()));
  }
}
