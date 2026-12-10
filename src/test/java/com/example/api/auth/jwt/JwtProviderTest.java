package com.example.api.auth.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.api.common.exception.ApiException;
import com.example.api.common.type.ApiStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@link JwtProvider} 단위 테스트
 */
class JwtProviderTest {

  private static final String TEST_SECRET =
      "test-secret-key-must-be-at-least-32-bytes-long-for-hs256";
  private static final long ACCESS_TOKEN_VALIDITY_MS = 60_000L;
  private static final long REFRESH_TOKEN_VALIDITY_MS = 600_000L;
  private static final Long TEST_USER_ID = 123L;
  private static final String TEST_EMAIL = "user@example.com";

  private JwtProvider jwtProvider;

  @BeforeEach
  void setUp() {
    JwtProperties properties = new JwtProperties();
    properties.setSecret(TEST_SECRET);
    properties.setAccessTokenValidityMs(ACCESS_TOKEN_VALIDITY_MS);
    properties.setRefreshTokenValidityMs(REFRESH_TOKEN_VALIDITY_MS);
    jwtProvider = new JwtProvider(properties);
  }

  @Test
  @DisplayName("액세스 토큰을 발급하고 사용자 ID와 이메일을 파싱할 수 있다")
  void issueAccessToken_and_parse() {
    String token = jwtProvider.issueAccessToken(TEST_USER_ID, TEST_EMAIL);

    assertThat(token).isNotBlank();
    assertThat(jwtProvider.parseUserId(token)).isEqualTo(TEST_USER_ID);
    assertThat(jwtProvider.parseEmail(token)).isEqualTo(TEST_EMAIL);
    assertThat(jwtProvider.isValid(token)).isTrue();
  }

  @Test
  @DisplayName("리프레시 토큰은 이메일 클레임이 없다")
  void issueRefreshToken_has_no_email() {
    String token = jwtProvider.issueRefreshToken(TEST_USER_ID);

    assertThat(jwtProvider.parseUserId(token)).isEqualTo(TEST_USER_ID);
    assertThat(jwtProvider.parseEmail(token)).isNull();
  }

  @Test
  @DisplayName("잘못된 토큰은 isValid가 false를 반환한다")
  void isValid_returns_false_for_invalid_token() {
    assertThat(jwtProvider.isValid("not.a.valid.jwt")).isFalse();
    assertThat(jwtProvider.isValid("")).isFalse();
  }

  @Test
  @DisplayName("잘못된 토큰 파싱은 UNAUTHORIZED 예외를 던진다")
  void parseUserId_throws_unauthorized_for_invalid_token() {
    try {
      jwtProvider.parseUserId("not.a.valid.jwt");
    } catch (ApiException e) {
      assertThat(e.getApiStatus()).isEqualTo(ApiStatus.AUTH_UNAUTHORIZED);
      return;
    }
    throw new AssertionError("ApiException 발생 예상");
  }

  @Test
  @DisplayName("다른 비밀키로 발급된 토큰은 검증에 실패한다")
  void isValid_returns_false_for_token_signed_with_different_secret() {
    JwtProperties otherProps = new JwtProperties();
    otherProps.setSecret("other-secret-key-completely-different-from-original");
    otherProps.setAccessTokenValidityMs(ACCESS_TOKEN_VALIDITY_MS);
    otherProps.setRefreshTokenValidityMs(REFRESH_TOKEN_VALIDITY_MS);
    JwtProvider otherProvider = new JwtProvider(otherProps);
    String foreignToken = otherProvider.issueAccessToken(TEST_USER_ID, TEST_EMAIL);

    assertThat(jwtProvider.isValid(foreignToken)).isFalse();
  }
}
