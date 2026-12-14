package com.example.api.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.api.auth.dto.AuthDto;
import com.example.api.auth.jwt.JwtProvider;
import com.example.api.common.component.ReactiveRedisComponent;
import com.example.api.common.exception.ApiException;
import com.example.api.common.reactive.ContextHolder;
import com.example.api.common.type.ApiStatus;
import com.example.api.domain.entity.Member;
import com.example.api.domain.repository.MemberRepository;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * {@link AuthService} 단위 테스트
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  private static final String EMAIL = "user@example.com";
  private static final String PASSWORD = "P@ssw0rd!";
  private static final String NAME = "홍길동";
  private static final String HASHED = "$2a$10$hashed";
  private static final Long MEMBER_ID = 1L;
  private static final String REFRESH_KEY = "auth:refresh:1";
  private static final Duration REFRESH_VALIDITY = Duration.ofDays(14);

  @Mock
  private MemberRepository memberRepository;

  @Mock
  private PasswordEncoder passwordEncoder;

  @Mock
  private JwtProvider jwtProvider;

  @Mock
  private ReactiveRedisComponent redisComponent;

  @InjectMocks
  private AuthService authService;

  private Member sampleMember() {
    return Member.of(EMAIL, HASHED, NAME);
  }

  /** DB 에서 조회된 회원처럼 id 가 채워진 회원 */
  private Member persistedMember() {
    return Member.builder()
        .id(MEMBER_ID)
        .email(EMAIL)
        .password(HASHED)
        .name(NAME)
        .isDeleted(Boolean.FALSE)
        .build();
  }

  @Test
  @DisplayName("register — 이메일 중복 시 MEMBER_EMAIL_DUPLICATED 예외")
  void register_throws_when_email_duplicated() {
    when(memberRepository.existsActiveByEmail(EMAIL)).thenReturn(Mono.just(true));

    StepVerifier.create(authService.register(buildRegisterRequest()))
        .expectErrorSatisfies(error -> {
          ApiException ex = (ApiException) error;
          if (ex.getApiStatus() != ApiStatus.MEMBER_EMAIL_DUPLICATED) {
            throw new AssertionError("DUPLICATED_REQUEST 예상");
          }
        })
        .verify();
  }

  @Test
  @DisplayName("register — 신규 이메일이면 BCrypt 해시 + 토큰 발급")
  void register_saves_with_hashed_password_and_issues_tokens() {
    when(memberRepository.existsActiveByEmail(EMAIL)).thenReturn(Mono.just(false));
    when(passwordEncoder.encode(PASSWORD)).thenReturn(HASHED);
    when(memberRepository.save(any(Member.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
    when(jwtProvider.issueAccessToken(any(), eq(EMAIL))).thenReturn("access");
    when(jwtProvider.issueRefreshToken(any())).thenReturn("refresh");
    when(jwtProvider.getRefreshTokenValidity()).thenReturn(REFRESH_VALIDITY);
    when(redisComponent.set(any(), any(), any())).thenReturn(Mono.just(Boolean.TRUE));

    StepVerifier.create(authService.register(buildRegisterRequest()))
        .expectNextMatches(response ->
            "access".equals(response.getAccessToken())
                && "refresh".equals(response.getRefreshToken())
                && "Bearer".equals(response.getTokenType()))
        .verifyComplete();
  }

  @Test
  @DisplayName("login — 미존재 이메일은 AUTH_LOGIN_FAILED")
  void login_throws_when_email_not_found() {
    when(memberRepository.findActiveByEmail(EMAIL)).thenReturn(Mono.empty());

    StepVerifier.create(authService.login(buildLoginRequest()))
        .expectErrorSatisfies(error -> {
          ApiException ex = (ApiException) error;
          if (ex.getApiStatus() != ApiStatus.AUTH_LOGIN_FAILED) {
            throw new AssertionError("UNAUTHORIZED 예상");
          }
        })
        .verify();
  }

  @Test
  @DisplayName("login — 비밀번호 불일치는 AUTH_LOGIN_FAILED")
  void login_throws_when_password_mismatches() {
    when(memberRepository.findActiveByEmail(EMAIL)).thenReturn(Mono.just(sampleMember()));
    when(passwordEncoder.matches(PASSWORD, HASHED)).thenReturn(false);

    StepVerifier.create(authService.login(buildLoginRequest()))
        .expectError(ApiException.class)
        .verify();
  }

  @Test
  @DisplayName("login — 인증 성공 시 토큰을 발급한다")
  void login_issues_tokens_on_success() {
    when(memberRepository.findActiveByEmail(EMAIL)).thenReturn(Mono.just(persistedMember()));
    when(passwordEncoder.matches(PASSWORD, HASHED)).thenReturn(true);
    when(jwtProvider.issueAccessToken(MEMBER_ID, EMAIL)).thenReturn("access");
    when(jwtProvider.issueRefreshToken(MEMBER_ID)).thenReturn("refresh");
    when(jwtProvider.getRefreshTokenValidity()).thenReturn(REFRESH_VALIDITY);
    when(redisComponent.set(any(), any(), any())).thenReturn(Mono.just(Boolean.TRUE));

    StepVerifier.create(authService.login(buildLoginRequest()))
        .expectNextMatches(response -> "access".equals(response.getAccessToken()))
        .verifyComplete();

    verify(redisComponent).set(REFRESH_KEY, "refresh", REFRESH_VALIDITY);
  }

  @Test
  @DisplayName("refresh — 저장된 리프레시 토큰과 같으면 새 토큰을 발급하고 저장 값을 교체한다")
  void refresh_issues_new_tokens_when_stored_token_matches() {
    when(jwtProvider.parseRefreshTokenUserId("refresh")).thenReturn(MEMBER_ID);
    when(redisComponent.<String>get(eq(REFRESH_KEY), any())).thenReturn(Mono.just("refresh"));
    when(memberRepository.findById(MEMBER_ID)).thenReturn(Mono.just(persistedMember()));
    when(jwtProvider.issueAccessToken(MEMBER_ID, EMAIL)).thenReturn("new-access");
    when(jwtProvider.issueRefreshToken(MEMBER_ID)).thenReturn("new-refresh");
    when(jwtProvider.getRefreshTokenValidity()).thenReturn(REFRESH_VALIDITY);
    when(redisComponent.set(any(), any(), any())).thenReturn(Mono.just(Boolean.TRUE));

    StepVerifier.create(authService.refresh(buildRefreshRequest("refresh")))
        .expectNextMatches(response ->
            "new-access".equals(response.getAccessToken())
                && "new-refresh".equals(response.getRefreshToken()))
        .verifyComplete();

    verify(redisComponent).set(REFRESH_KEY, "new-refresh", REFRESH_VALIDITY);
  }

  @Test
  @DisplayName("refresh — 저장된 토큰과 다르면(이미 교체됐거나 로그아웃) AUTH_UNAUTHORIZED")
  void refresh_throws_when_stored_token_differs() {
    when(jwtProvider.parseRefreshTokenUserId("old-refresh")).thenReturn(MEMBER_ID);
    when(redisComponent.<String>get(eq(REFRESH_KEY), any())).thenReturn(Mono.just("refresh"));

    StepVerifier.create(authService.refresh(buildRefreshRequest("old-refresh")))
        .expectErrorSatisfies(error ->
            assertThat(((ApiException) error).getApiStatus())
                .isEqualTo(ApiStatus.AUTH_UNAUTHORIZED))
        .verify();

    verify(memberRepository, never()).findById(any(Long.class));
  }

  @Test
  @DisplayName("refresh — 리프레시 토큰이 아니면 AUTH_UNAUTHORIZED")
  void refresh_throws_when_token_is_invalid() {
    when(jwtProvider.parseRefreshTokenUserId("access"))
        .thenThrow(new ApiException(ApiStatus.AUTH_UNAUTHORIZED));

    StepVerifier.create(authService.refresh(buildRefreshRequest("access")))
        .expectErrorSatisfies(error ->
            assertThat(((ApiException) error).getApiStatus())
                .isEqualTo(ApiStatus.AUTH_UNAUTHORIZED))
        .verify();
  }

  @Test
  @DisplayName("logout — 현재 사용자의 리프레시 토큰을 삭제한다")
  void logout_deletes_refresh_token() {
    when(redisComponent.delete(REFRESH_KEY)).thenReturn(Mono.just(1L));

    StepVerifier.create(authService.logout().contextWrite(ContextHolder.withUserId(MEMBER_ID)))
        .verifyComplete();

    verify(redisComponent).delete(REFRESH_KEY);
  }

  @Test
  @DisplayName("logout — 인증 정보가 없으면 AUTH_UNAUTHORIZED")
  void logout_throws_without_user() {
    StepVerifier.create(authService.logout())
        .expectErrorSatisfies(error ->
            assertThat(((ApiException) error).getApiStatus())
                .isEqualTo(ApiStatus.AUTH_UNAUTHORIZED))
        .verify();
  }

  private AuthDto.RegisterRequest buildRegisterRequest() {
    return AuthDto.RegisterRequest.builder()
        .email(EMAIL).password(PASSWORD).name(NAME).build();
  }

  private AuthDto.RefreshRequest buildRefreshRequest(String refreshToken) {
    return AuthDto.RefreshRequest.builder().refreshToken(refreshToken).build();
  }

  private AuthDto.LoginRequest buildLoginRequest() {
    return AuthDto.LoginRequest.builder()
        .email(EMAIL).password(PASSWORD).build();
  }
}
