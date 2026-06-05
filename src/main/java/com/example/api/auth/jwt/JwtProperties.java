package com.example.api.auth.jwt;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 설정 프로퍼티
 *
 * <p>{@code jwt.*} 프로퍼티를 environment yml에서 바인딩
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {

  /** 서명 비밀키 (HS256 기준 32바이트 이상 권장) */
  private String secret;

  /** 액세스 토큰 만료 시간 (밀리초) */
  private long accessTokenValidityMs;

  /** 리프레시 토큰 만료 시간 (밀리초) */
  private long refreshTokenValidityMs;
}
