package com.example.api.common.constants;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * 애플리케이션 공통 상수 정의
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class Constants {

  // Reactor Context 키 — traceId 전파
  public static final String CTX_KEY_TRACE_ID = "traceId";

  // Reactor Context 키 — 인증된 사용자 식별자 전파
  public static final String CTX_KEY_USER_ID = "userId";
}
