package com.example.api.config;

import com.example.api.auth.jwt.JwtAuthenticationWebFilter;
import com.example.api.common.advice.SecurityExceptionHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * 반응형 Spring Security 설정
 *
 * <p>JWT 인증 필터를 인증 단계 이전에 주입하고, 경로별로 인가 정책을 분리한다
 *
 * <p>허용 경로 — 인증 불필요:
 * <ul>
 *   <li>POST /auth/**            — 회원가입/로그인</li>
 *   <li>GET  /articles, /articles/** — 게시글 조회 (공개)</li>
 *   <li>/swagger-ui/**, /api-docs/** — API 문서</li>
 *   <li>/actuator/health, /actuator/info — 헬스체크</li>
 * </ul>
 *
 * <p>그 외 모든 요청은 인증 필요. 인증·인가 실패는 {@link SecurityExceptionHandler} 가
 * ErrorResponse JSON(401 AUTH_UNAUTHORIZED, 403 PERMISSION_FORBIDDEN)으로 응답한다
 */
@Configuration
@EnableWebFluxSecurity
@RequiredArgsConstructor
public class ReactiveSecurityConfig {

  private final JwtAuthenticationWebFilter jwtAuthenticationWebFilter;
  private final SecurityExceptionHandler securityExceptionHandler;

  /**
   * BCrypt 비밀번호 인코더
   *
   * @return PasswordEncoder
   */
  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  /**
   * 반응형 보안 필터 체인
   *
   * @param http ServerHttpSecurity
   * @return SecurityWebFilterChain
   */
  @Bean
  public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
    return http
        .csrf(ServerHttpSecurity.CsrfSpec::disable)
        .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
        .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
        .addFilterAt(jwtAuthenticationWebFilter, SecurityWebFiltersOrder.AUTHENTICATION)
        .exceptionHandling(handling -> handling
            .authenticationEntryPoint(securityExceptionHandler)
            .accessDeniedHandler(securityExceptionHandler))
        .authorizeExchange(exchange -> exchange
            .pathMatchers(HttpMethod.POST, "/auth/**").permitAll()
            .pathMatchers(HttpMethod.GET, "/articles", "/articles/**").permitAll()
            .pathMatchers("/notifications/**", "/ws/**", "/demo/**").permitAll()
            .pathMatchers(
                "/swagger-ui.html",
                "/swagger-ui/**",
                "/webjars/**",
                "/api-docs/**",
                "/actuator/health",
                "/actuator/info",
                "/actuator/prometheus")
            .permitAll()
            .anyExchange().authenticated())
        .build();
  }
}
