package com.example.api.auth.jwt;

import com.example.api.common.constants.Constants;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * JWT 인증 WebFilter
 *
 * <p>Authorization 헤더의 Bearer 토큰을 검증하여 Reactor Context에 인증 정보를 주입한다
 * 토큰이 없거나 유효하지 않으면 인증 정보 없이 다음 필터로 진행 (보호 경로는 SecurityConfig가 차단)
 *
 * <p>{@code ReactiveSecurityContextHolder}는 내부적으로 Reactor Context를 사용하므로
 * {@code SecurityContextHolder}(ThreadLocal)와 달리 스레드 전환에 안전하다
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationWebFilter implements WebFilter {

  private static final String BEARER_PREFIX = "Bearer ";

  private final JwtProvider jwtProvider;

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
    if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
      return chain.filter(exchange);
    }

    String token = authHeader.substring(BEARER_PREFIX.length());
    if (!jwtProvider.isValid(token)) {
      log.debug("Invalid JWT — passing through without authentication");
      return chain.filter(exchange);
    }

    Long userId = jwtProvider.parseUserId(token);
    Authentication authentication = new UsernamePasswordAuthenticationToken(
        userId,
        null,
        List.of(new SimpleGrantedAuthority("ROLE_USER")));
    SecurityContextImpl securityContext = new SecurityContextImpl(authentication);

    return chain.filter(exchange)
        .contextWrite(ctx -> ctx
            .put(Constants.CTX_KEY_USER_ID, userId)
            .put(Constants.CTX_KEY_TRACE_ID, exchange.getRequest().getId()))
        .contextWrite(ReactiveSecurityContextHolder.withSecurityContext(
            Mono.just(securityContext)));
  }
}
