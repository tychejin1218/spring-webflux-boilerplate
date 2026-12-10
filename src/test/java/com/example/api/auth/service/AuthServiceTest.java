package com.example.api.auth.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.example.api.auth.dto.AuthDto;
import com.example.api.auth.jwt.JwtProvider;
import com.example.api.common.exception.ApiException;
import com.example.api.common.type.ApiStatus;
import com.example.api.domain.entity.Member;
import com.example.api.domain.repository.MemberRepository;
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

  @Mock
  private MemberRepository memberRepository;

  @Mock
  private PasswordEncoder passwordEncoder;

  @Mock
  private JwtProvider jwtProvider;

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

    StepVerifier.create(authService.login(buildLoginRequest()))
        .expectNextMatches(response -> "access".equals(response.getAccessToken()))
        .verifyComplete();
  }

  private AuthDto.RegisterRequest buildRegisterRequest() {
    return AuthDto.RegisterRequest.builder()
        .email(EMAIL).password(PASSWORD).name(NAME).build();
  }

  private AuthDto.LoginRequest buildLoginRequest() {
    return AuthDto.LoginRequest.builder()
        .email(EMAIL).password(PASSWORD).build();
  }
}
