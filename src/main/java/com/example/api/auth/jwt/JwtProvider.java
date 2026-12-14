package com.example.api.auth.jwt;

import com.example.api.common.exception.ApiException;
import com.example.api.common.type.ApiStatus;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * JWT 토큰 발급/검증
 *
 * <p>HS256 알고리즘 사용. 비밀키는 {@link JwtProperties#getSecret()}에서 주입
 * 토큰의 subject에 사용자 ID를 문자열로 저장하고, type 클레임으로 액세스/리프레시를 구분한다
 */
@Slf4j
@Component
public class JwtProvider {

  private static final String CLAIM_EMAIL = "email";
  private static final String CLAIM_TYPE = "type";
  private static final String TYPE_ACCESS = "access";
  private static final String TYPE_REFRESH = "refresh";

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
    return buildToken(userId, email, accessTokenValidityMs, TYPE_ACCESS);
  }

  /**
   * 리프레시 토큰 생성
   *
   * @param userId 사용자 ID
   * @return JWT 리프레시 토큰
   */
  public String issueRefreshToken(Long userId) {
    return buildToken(userId, null, refreshTokenValidityMs, TYPE_REFRESH);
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
   * 리프레시 토큰에서 사용자 ID 추출
   *
   * @param token JWT 리프레시 토큰
   * @return 사용자 ID
   * @throws ApiException 토큰이 유효하지 않거나 리프레시 토큰이 아니면 (401)
   */
  public Long parseRefreshTokenUserId(String token) {
    Claims claims = parseClaims(token);
    if (!TYPE_REFRESH.equals(claims.get(CLAIM_TYPE, String.class))) {
      throw new ApiException(ApiStatus.AUTH_UNAUTHORIZED);
    }
    return Long.valueOf(claims.getSubject());
  }

  /**
   * 리프레시 토큰 유효 기간
   *
   * @return 유효 기간
   */
  public Duration getRefreshTokenValidity() {
    return Duration.ofMillis(refreshTokenValidityMs);
  }

  /**
   * 액세스 토큰 유효성 검증
   *
   * <p>서명·만료가 유효해도 리프레시 토큰이면 false. 리프레시 토큰으로 API 를 호출하지 못하게 한다
   *
   * @param token JWT 토큰
   * @return 유효한 액세스 토큰이면 true
   */
  public boolean isValid(String token) {
    try {
      return TYPE_ACCESS.equals(parseClaims(token).get(CLAIM_TYPE, String.class));
    } catch (ApiException e) {
      return false;
    }
  }

  /**
   * 내부 — 토큰 빌드
   */
  private String buildToken(Long userId, String email, long validityMs, String type) {
    Instant now = Instant.now();
    Instant expiry = now.plus(validityMs, ChronoUnit.MILLIS);
    var builder = Jwts.builder()
        .id(UUID.randomUUID().toString())
        .subject(userId.toString())
        .claim(CLAIM_TYPE, type)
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
      throw new ApiException(ApiStatus.AUTH_UNAUTHORIZED, e);
    }
  }
}
