package com.example.api.auth.service;

import com.example.api.auth.dto.AuthDto;
import com.example.api.auth.jwt.JwtProvider;
import com.example.api.common.component.ReactiveRedisComponent;
import com.example.api.common.exception.ApiException;
import com.example.api.common.reactive.ContextHolder;
import com.example.api.common.type.ApiStatus;
import com.example.api.common.type.RedisKeys;
import com.example.api.domain.entity.Member;
import com.example.api.domain.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import tools.jackson.core.type.TypeReference;

/**
 * 인증 서비스
 *
 * <p>회원가입, 로그인, 토큰 재발급, 로그아웃 처리. BCrypt로 비밀번호 해시 + JWT 토큰 발급
 *
 * <p>리프레시 토큰은 회원별로 Redis 에 하나만 저장한다. 재발급하면 새 토큰으로 교체되어
 * 이전 토큰은 쓸 수 없고, 로그아웃하면 삭제된다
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
  private final ReactiveRedisComponent redisComponent;

  /**
   * 회원가입
   *
   * @param request 회원가입 요청
   * @return 토큰 응답
   */
  @Transactional
  public Mono<AuthDto.TokenResponse> register(AuthDto.RegisterRequest request) {
    return memberRepository.existsActiveByEmail(request.getEmail())
        .flatMap(exists -> {
          if (Boolean.TRUE.equals(exists)) {
            return Mono.error(
                new ApiException(ApiStatus.MEMBER_EMAIL_DUPLICATED));
          }
          Member member = Member.of(
              request.getEmail(),
              passwordEncoder.encode(request.getPassword()),
              request.getName());
          return memberRepository.save(member);
        })
        .doOnNext(saved -> log.debug("register: id={}, email={}", saved.getId(), saved.getEmail()))
        .flatMap(this::issueTokens);
  }

  /**
   * 로그인
   *
   * @param request 로그인 요청
   * @return 토큰 응답
   */
  @Transactional(readOnly = true)
  public Mono<AuthDto.TokenResponse> login(AuthDto.LoginRequest request) {
    return memberRepository.findActiveByEmail(request.getEmail())
        .switchIfEmpty(Mono.error(
            new ApiException(ApiStatus.AUTH_LOGIN_FAILED)))
        .flatMap(member -> {
          if (!passwordEncoder.matches(request.getPassword(), member.getPassword())) {
            return Mono.error(
                new ApiException(ApiStatus.AUTH_LOGIN_FAILED));
          }
          return Mono.just(member);
        })
        .flatMap(this::issueTokens);
  }

  /**
   * 토큰 재발급
   *
   * <p>Redis 에 저장된 리프레시 토큰과 일치할 때만 새 토큰 쌍을 발급하고 저장 값을 교체한다
   *
   * @param request 재발급 요청
   * @return 토큰 응답
   */
  @Transactional(readOnly = true)
  public Mono<AuthDto.TokenResponse> refresh(AuthDto.RefreshRequest request) {
    String refreshToken = request.getRefreshToken();
    return Mono.fromCallable(() -> jwtProvider.parseRefreshTokenUserId(refreshToken))
        .flatMap(userId -> redisComponent
            .get(RedisKeys.REFRESH_TOKEN.format(userId), new TypeReference<String>() {})
            .filter(refreshToken::equals)
            .flatMap(stored -> memberRepository.findById(userId)))
        .filter(member -> !Boolean.TRUE.equals(member.getIsDeleted()))
        .switchIfEmpty(Mono.error(new ApiException(ApiStatus.AUTH_UNAUTHORIZED)))
        .flatMap(this::issueTokens);
  }

  /**
   * 로그아웃
   *
   * <p>현재 사용자의 리프레시 토큰을 삭제한다. 이미 발급된 액세스 토큰은 만료될 때까지 유효하다
   *
   * @return 완료 신호
   */
  public Mono<Void> logout() {
    return ContextHolder.requireUserId()
        .flatMap(userId -> redisComponent.delete(RedisKeys.REFRESH_TOKEN.format(userId)))
        .then();
  }

  /**
   * 토큰 발급 후 리프레시 토큰을 Redis 에 저장
   */
  private Mono<AuthDto.TokenResponse> issueTokens(Member member) {
    String accessToken = jwtProvider.issueAccessToken(member.getId(), member.getEmail());
    String refreshToken = jwtProvider.issueRefreshToken(member.getId());
    return redisComponent
        .set(
            RedisKeys.REFRESH_TOKEN.format(member.getId()),
            refreshToken,
            jwtProvider.getRefreshTokenValidity())
        .thenReturn(AuthDto.TokenResponse.of(accessToken, refreshToken));
  }
}
