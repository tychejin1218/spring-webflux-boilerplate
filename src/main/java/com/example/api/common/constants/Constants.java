package com.example.api.common.constants;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * 애플리케이션 공통 상수 정의
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class Constants {

  // 기본 패키지 경로
  public static final String BASE_PACKAGE = "com.example.api";

  // 임시 사용자 ID (인증 연동 전 사용)
  public static final Long TEMP_USER_ID = 1L;

  // Reactor Context 키 — traceId 전파
  public static final String CTX_KEY_TRACE_ID = "traceId";

  // Reactor Context 키 — 인증된 사용자 식별자 전파
  public static final String CTX_KEY_USER_ID = "userId";
}
