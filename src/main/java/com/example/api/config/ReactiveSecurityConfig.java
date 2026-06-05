package com.example.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * 반응형 Spring Security 설정
 *
 * <p>Phase 1에서는 인증 미적용 — 모든 요청을 허용한다
 * Phase 2에서 JWT 인증 필터를 추가하고 보호 경로를 분리한다
 */
@Configuration
@EnableWebFluxSecurity
public class ReactiveSecurityConfig {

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
        .authorizeExchange(exchange -> exchange.anyExchange().permitAll())
        .build();
  }
}
