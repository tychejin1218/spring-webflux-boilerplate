package com.example.api.common.filter;

import com.example.api.common.reactive.ContextHolder;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * 요청 추적 ID(traceId) WebFilter
 *
 * <p>모든 요청의 Reactor Context 에 traceId 를 넣는다. 인증 여부와 무관하게 동작하도록
 * 가장 먼저 실행한다. 로그의 {@code %X{traceId}} 는
 * {@link com.example.api.config.ContextPropagationConfig} 가 Context 값을 MDC 로 옮겨 채운다
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdWebFilter implements WebFilter {

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    return chain.filter(exchange)
        .contextWrite(ContextHolder.withTraceId(exchange.getRequest().getId()));
  }
}
