package com.example.api.config;

import com.example.api.notification.handler.NotificationWebSocketHandler;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.reactive.handler.SimpleUrlHandlerMapping;
import org.springframework.web.reactive.socket.WebSocketHandler;

/**
 * WebSocket 라우팅 설정
 *
 * <p>WebFlux는 SimpleUrlHandlerMapping에 WebSocketHandler를 매핑하여 라우팅한다
 * STOMP를 쓰지 않는 순수 WebFlux WebSocket 구성
 */
@Configuration
public class WebSocketConfig {

  /**
   * WebSocket 경로 매핑
   *
   * @param notificationWebSocketHandler 알림 WS 핸들러
   * @return HandlerMapping
   */
  @Bean
  public HandlerMapping webSocketHandlerMapping(
      NotificationWebSocketHandler notificationWebSocketHandler) {
    Map<String, WebSocketHandler> map = Map.of(
        "/ws/notifications", notificationWebSocketHandler);
    SimpleUrlHandlerMapping mapping = new SimpleUrlHandlerMapping();
    mapping.setOrder(Ordered.HIGHEST_PRECEDENCE);
    mapping.setUrlMap(map);
    return mapping;
  }
}
