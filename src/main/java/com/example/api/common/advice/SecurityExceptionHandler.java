package com.example.api.common.advice;

import com.example.api.common.response.ErrorResponse;
import com.example.api.common.type.ApiStatus;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Spring Security 인증·인가 실패 응답 처리
 *
 * <p>Security 필터에서 막힌 요청은 {@link GlobalErrorWebExceptionHandler} 를 거치지 않는다
 * 기본 처리기는 본문 없이 {@code WWW-Authenticate: Basic} 헤더를 붙여 브라우저가 로그인 창을 띄우므로,
 * 다른 오류와 같은 {@link ErrorResponse} JSON 을 직접 내려준다
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SecurityExceptionHandler
    implements ServerAuthenticationEntryPoint, ServerAccessDeniedHandler {

  private final ObjectMapper objectMapper;

  /**
   * 인증 실패 (토큰 없음·만료·위조) — 401 AUTH_UNAUTHORIZED
   *
   * @param exchange 요청/응답
   * @param ex       인증 예외
   * @return 응답 완료 신호
   */
  @Override
  public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException ex) {
    return writeResponse(exchange, ApiStatus.AUTH_UNAUTHORIZED);
  }

  /**
   * 인가 실패 (권한 부족) — 403 PERMISSION_FORBIDDEN
   *
   * @param exchange 요청/응답
   * @param ex       인가 예외
   * @return 응답 완료 신호
   */
  @Override
  public Mono<Void> handle(ServerWebExchange exchange, AccessDeniedException ex) {
    return writeResponse(exchange, ApiStatus.PERMISSION_FORBIDDEN);
  }

  private Mono<Void> writeResponse(ServerWebExchange exchange, ApiStatus apiStatus) {
    return Mono.defer(() -> {
      String method = exchange.getRequest().getMethod().name();
      String path = exchange.getRequest().getPath().pathWithinApplication().value();
      log.warn("{}: {} {}", apiStatus.getCode(), method, path);

      ServerHttpResponse response = exchange.getResponse();
      response.setStatusCode(apiStatus.getHttpStatus());
      response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
      DataBuffer buffer = response.bufferFactory()
          .wrap(serialize(ErrorResponse.of(apiStatus, method, path)));
      return response.writeWith(Mono.just(buffer));
    });
  }

  private byte[] serialize(ErrorResponse body) {
    try {
      return objectMapper.writeValueAsBytes(body);
    } catch (JacksonException e) {
      log.error("serialize: ErrorResponse 직렬화 실패", e);
      return "{}".getBytes(StandardCharsets.UTF_8);
    }
  }
}
