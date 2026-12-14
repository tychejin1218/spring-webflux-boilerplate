package com.example.api.common.type;

import java.time.Duration;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Redis 키 정의 + TTL
 *
 * <p>키 이름과 TTL을 enum으로 묶어 매직 스트링·매직 넘버를 제거한다
 */
@Getter
@RequiredArgsConstructor
public enum RedisKeys {

  ARTICLE_DETAIL("article:detail:%d", Duration.ofMinutes(10)),
  ARTICLE_VIEW_COUNT("article:view:%d", Duration.ofHours(1)),
  MEMBER_PROFILE("member:profile:%d", Duration.ofMinutes(30)),
  // 회원별 리프레시 토큰. 실제 TTL 은 jwt.refresh-token-validity-ms 를 따른다
  REFRESH_TOKEN("auth:refresh:%d", Duration.ofDays(14));

  private final String pattern;
  private final Duration ttl;

  /**
   * 키 패턴에 인자를 결합하여 실제 Redis 키 생성
   *
   * @param args 키 인자
   * @return 완성된 Redis 키
   */
  public String format(Object... args) {
    return String.format(pattern, args);
  }
}
