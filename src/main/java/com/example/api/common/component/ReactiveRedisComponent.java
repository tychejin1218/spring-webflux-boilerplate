package com.example.api.common.component;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * 반응형 Redis 캐시 컴포넌트
 *
 * <p>Cache-Aside 패턴 + JSON 직렬화 + TTL 자동 설정
 * 모든 Redis 연산은 내부적으로 예외를 처리하여 장애 전파를 차단한다
 * (Redis 장애가 비즈니스 로직 실패로 번지지 않도록 graceful degradation)
 *
 * @see com.example.api.common.type.RedisKeys
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReactiveRedisComponent {

  private final ReactiveStringRedisTemplate redisTemplate;
  private final ObjectMapper objectMapper;

  /**
   * 캐시 조회 또는 공급자를 통한 조회 후 캐시 저장
   *
   * <p>공급자 반환값이 빈 Mono면 캐시에 저장하지 않음
   * Redis 장애 시에는 공급자 호출로 폴백 (장애 전파 차단)
   *
   * @param key           Redis 키
   * @param typeReference 반환 타입 정보
   * @param dataSupplier  캐시 미스 시 실행할 공급자
   * @param ttl           캐시 만료 기간
   * @param <T>           데이터 타입
   * @return 캐시된 데이터 또는 공급자 조회 데이터
   */
  public <T> Mono<T> getCacheOrDefault(
      String key,
      TypeReference<T> typeReference,
      Mono<T> dataSupplier,
      Duration ttl) {
    return redisTemplate.opsForValue().get(key)
        .flatMap(cached -> deserialize(cached, typeReference))
        .switchIfEmpty(Mono.defer(() ->
            dataSupplier.flatMap(value -> set(key, value, ttl).thenReturn(value))))
        .onErrorResume(this::recoverFromRedisError);
  }

  /**
   * 값 조회
   *
   * <p>Redis 장애나 역직렬화 실패 시에는 빈 Mono 를 돌려준다
   *
   * @param key           Redis 키
   * @param typeReference 반환 타입 정보
   * @param <T>           데이터 타입
   * @return 저장된 값 (없으면 빈 Mono)
   */
  public <T> Mono<T> get(String key, TypeReference<T> typeReference) {
    return redisTemplate.opsForValue().get(key)
        .flatMap(cached -> deserialize(cached, typeReference))
        .onErrorResume(this::recoverFromRedisError);
  }

  /**
   * 캐시 저장
   *
   * @param key   Redis 키
   * @param value 저장할 값
   * @param ttl   만료 기간
   * @param <T>   데이터 타입
   * @return 저장 완료 신호
   */
  public <T> Mono<Boolean> set(String key, T value, Duration ttl) {
    try {
      String serialized = objectMapper.writeValueAsString(value);
      return redisTemplate.opsForValue().set(key, serialized, ttl)
          .onErrorResume(this::recoverFromRedisError);
    } catch (JacksonException e) {
      log.warn("Redis serialize failed: key={}", key, e);
      return Mono.just(Boolean.FALSE);
    }
  }

  /**
   * 캐시 삭제
   *
   * @param key Redis 키
   * @return 삭제 완료 신호
   */
  public Mono<Long> delete(String key) {
    return redisTemplate.delete(key)
        .onErrorResume(this::recoverFromRedisError);
  }

  private <T> Mono<T> deserialize(String raw, TypeReference<T> typeReference) {
    try {
      return Mono.justOrEmpty(objectMapper.readValue(raw, typeReference));
    } catch (JacksonException e) {
      log.warn("Redis deserialize failed", e);
      return Mono.empty();
    }
  }

  private <T> Mono<T> recoverFromRedisError(Throwable e) {
    log.warn("Redis operation failed — falling back: {}", e.getMessage());
    return Mono.empty();
  }
}
