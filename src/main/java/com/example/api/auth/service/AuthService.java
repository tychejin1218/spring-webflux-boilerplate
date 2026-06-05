package com.example.api.auth.service;

import com.example.api.auth.dto.AuthDto;
import com.example.api.auth.jwt.JwtProvider;
import com.example.api.common.exception.ApiException;
import com.example.api.common.type.ApiStatus;
import com.example.api.domain.entity.Member;
import com.example.api.domain.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

/**
 * 인증 서비스
 *
 * <p>회원가입과 로그인 처리. BCrypt로 비밀번호 해시 + JWT 토큰 발급
 *
 * <p>BCrypt 인코딩은 CPU 집약적이지만 단일 호출 비용이 짧으므로
 * 별도 스케줄러 분리 없이 동일 스레드에서 처리한다
 * 대량 일괄 처리 시에는 {@code subscribeOn(SchedulerProvider.parallel())} 권장
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

  private final MemberRepository memberRepository;
  private final PasswordEncoder passwordEncoder;
  private final JwtProvider jwtProvider;

  /**
   * 회원가입
   *
   * @param request 회원가입 요청
   * @return 토큰 응답
   */
  @Transactional
  public Mono<AuthDto.TokenResponse> signUp(AuthDto.SignUpRequest request) {
    return memberRepository.existsActiveByEmail(request.getEmail())
        .flatMap(exists -> {
          if (Boolean.TRUE.equals(exists)) {
            return Mono.error(
                new ApiException(HttpStatus.CONFLICT, ApiStatus.DUPLICATED_REQUEST));
          }
          Member member = Member.of(
              request.getEmail(),
              passwordEncoder.encode(request.getPassword()),
              request.getName());
          return memberRepository.save(member);
        })
        .doOnNext(saved -> log.debug("signUp: id={}, email={}", saved.getId(), saved.getEmail()))
        .map(this::issueTokens);
  }

  /**
   * 로그인
   *
   * @param request 로그인 요청
   * @return 토큰 응답
   */
  @Transactional(readOnly = true)
  public Mono<AuthDto.TokenResponse> signIn(AuthDto.SignInRequest request) {
    return memberRepository.findActiveByEmail(request.getEmail())
        .switchIfEmpty(Mono.error(
            new ApiException(HttpStatus.UNAUTHORIZED, ApiStatus.UNAUTHORIZED)))
        .flatMap(member -> {
          if (!passwordEncoder.matches(request.getPassword(), member.getPassword())) {
            return Mono.error(
                new ApiException(HttpStatus.UNAUTHORIZED, ApiStatus.UNAUTHORIZED));
          }
          return Mono.just(member);
        })
        .map(this::issueTokens);
  }

  /**
   * 토큰 발급
   */
  private AuthDto.TokenResponse issueTokens(Member member) {
    String accessToken = jwtProvider.issueAccessToken(member.getId(), member.getEmail());
    String refreshToken = jwtProvider.issueRefreshToken(member.getId());
    return AuthDto.TokenResponse.of(accessToken, refreshToken);
  }
}
