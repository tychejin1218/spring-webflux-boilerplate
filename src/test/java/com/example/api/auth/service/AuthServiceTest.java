package com.example.api.auth.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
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

  @Test
  @DisplayName("signUp — 이메일 중복 시 DUPLICATED_REQUEST 예외")
  void signUp_throws_when_email_duplicated() {
    when(memberRepository.existsActiveByEmail(EMAIL)).thenReturn(Mono.just(true));

    StepVerifier.create(authService.signUp(buildSignUpRequest()))
        .expectErrorSatisfies(error -> {
          ApiException ex = (ApiException) error;
          if (ex.getApiStatus() != ApiStatus.DUPLICATED_REQUEST) {
            throw new AssertionError("DUPLICATED_REQUEST 예상");
          }
        })
        .verify();
  }

  @Test
  @DisplayName("signUp — 신규 이메일이면 BCrypt 해시 + 토큰 발급")
  void signUp_saves_with_hashed_password_and_issues_tokens() {
    when(memberRepository.existsActiveByEmail(EMAIL)).thenReturn(Mono.just(false));
    when(passwordEncoder.encode(PASSWORD)).thenReturn(HASHED);
    when(memberRepository.save(any(Member.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
    when(jwtProvider.issueAccessToken(any(), eq(EMAIL))).thenReturn("access");
    when(jwtProvider.issueRefreshToken(any())).thenReturn("refresh");

    StepVerifier.create(authService.signUp(buildSignUpRequest()))
        .expectNextMatches(response ->
            "access".equals(response.getAccessToken())
                && "refresh".equals(response.getRefreshToken())
                && "Bearer".equals(response.getTokenType()))
        .verifyComplete();
  }

  @Test
  @DisplayName("signIn — 미존재 이메일은 UNAUTHORIZED")
  void signIn_throws_when_email_not_found() {
    when(memberRepository.findActiveByEmail(EMAIL)).thenReturn(Mono.empty());

    StepVerifier.create(authService.signIn(buildSignInRequest()))
        .expectErrorSatisfies(error -> {
          ApiException ex = (ApiException) error;
          if (ex.getApiStatus() != ApiStatus.UNAUTHORIZED) {
            throw new AssertionError("UNAUTHORIZED 예상");
          }
        })
        .verify();
  }

  @Test
  @DisplayName("signIn — 비밀번호 불일치는 UNAUTHORIZED")
  void signIn_throws_when_password_mismatches() {
    when(memberRepository.findActiveByEmail(EMAIL)).thenReturn(Mono.just(sampleMember()));
    when(passwordEncoder.matches(PASSWORD, HASHED)).thenReturn(false);

    StepVerifier.create(authService.signIn(buildSignInRequest()))
        .expectError(ApiException.class)
        .verify();
  }

  @Test
  @DisplayName("signIn — 인증 성공 시 토큰을 발급한다")
  void signIn_issues_tokens_on_success() {
    when(memberRepository.findActiveByEmail(EMAIL)).thenReturn(Mono.just(sampleMember()));
    when(passwordEncoder.matches(PASSWORD, HASHED)).thenReturn(true);
    when(jwtProvider.issueAccessToken(any(), anyString())).thenReturn("access");
    when(jwtProvider.issueRefreshToken(anyLong())).thenReturn("refresh");

    StepVerifier.create(authService.signIn(buildSignInRequest()))
        .expectNextMatches(response -> "access".equals(response.getAccessToken()))
        .verifyComplete();
  }

  private AuthDto.SignUpRequest buildSignUpRequest() {
    return AuthDto.SignUpRequest.builder()
        .email(EMAIL).password(PASSWORD).name(NAME).build();
  }

  private AuthDto.SignInRequest buildSignInRequest() {
    return AuthDto.SignInRequest.builder()
        .email(EMAIL).password(PASSWORD).build();
  }
}
