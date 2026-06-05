package com.example.api.auth.jwt;

import com.example.api.common.exception.ApiException;
import com.example.api.common.type.ApiStatus;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import javax.crypto.SecretKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * JWT 토큰 발급/검증
 *
 * <p>HS256 알고리즘 사용. 비밀키는 {@link JwtProperties#getSecret()}에서 주입
 * 액세스 토큰의 subject에 사용자 ID를 문자열로 저장한다
 */
@Slf4j
@Component
public class JwtProvider {

  private static final String CLAIM_EMAIL = "email";

  private final SecretKey secretKey;
  private final long accessTokenValidityMs;
  private final long refreshTokenValidityMs;

  /**
   * JWT 프로바이더 생성자
   *
   * @param properties JWT 설정 프로퍼티
   */
  public JwtProvider(JwtProperties properties) {
    this.secretKey = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
    this.accessTokenValidityMs = properties.getAccessTokenValidityMs();
    this.refreshTokenValidityMs = properties.getRefreshTokenValidityMs();
  }

  /**
   * 액세스 토큰 생성
   *
   * @param userId 사용자 ID
   * @param email  사용자 이메일 (클레임에 포함)
   * @return JWT 액세스 토큰
   */
  public String issueAccessToken(Long userId, String email) {
    return buildToken(userId, email, accessTokenValidityMs);
  }

  /**
   * 리프레시 토큰 생성
   *
   * @param userId 사용자 ID
   * @return JWT 리프레시 토큰
   */
  public String issueRefreshToken(Long userId) {
    return buildToken(userId, null, refreshTokenValidityMs);
  }

  /**
   * 토큰에서 사용자 ID 추출
   *
   * @param token JWT 토큰
   * @return 사용자 ID
   * @throws ApiException 토큰이 유효하지 않으면 (401)
   */
  public Long parseUserId(String token) {
    return Long.valueOf(parseClaims(token).getSubject());
  }

  /**
   * 토큰에서 이메일 클레임 추출
   *
   * @param token JWT 토큰
   * @return 이메일 (없으면 null)
   */
  public String parseEmail(String token) {
    return parseClaims(token).get(CLAIM_EMAIL, String.class);
  }

  /**
   * 토큰 유효성 검증
   *
   * @param token JWT 토큰
   * @return 유효하면 true
   */
  public boolean isValid(String token) {
    try {
      parseClaims(token);
      return true;
    } catch (ApiException e) {
      return false;
    }
  }

  /**
   * 내부 — 토큰 빌드
   */
  private String buildToken(Long userId, String email, long validityMs) {
    Instant now = Instant.now();
    Instant expiry = now.plus(validityMs, ChronoUnit.MILLIS);
    var builder = Jwts.builder()
        .subject(userId.toString())
        .issuedAt(Date.from(now))
        .expiration(Date.from(expiry))
        .signWith(secretKey);
    if (email != null) {
      builder.claim(CLAIM_EMAIL, email);
    }
    return builder.compact();
  }

  /**
   * 내부 — 클레임 파싱 및 검증
   */
  private Claims parseClaims(String token) {
    try {
      return Jwts.parser()
          .verifyWith(secretKey)
          .build()
          .parseSignedClaims(token)
          .getPayload();
    } catch (JwtException | IllegalArgumentException e) {
      log.debug("JWT parse failed: {}", e.getMessage());
      throw new ApiException(HttpStatus.UNAUTHORIZED, ApiStatus.UNAUTHORIZED, e);
    }
  }
}
