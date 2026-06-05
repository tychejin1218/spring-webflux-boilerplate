package com.example.api.notification.handler;

import com.example.api.notification.dto.NotificationDto;
import com.example.api.notification.service.NotificationService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Mono;

/**
 * 알림 WebSocket 핸들러
 *
 * <p>양방향 통신 시연:
 * <ul>
 *   <li>서버 → 클라이언트: NotificationService.stream()을 그대로 send</li>
 *   <li>클라이언트 → 서버: 받은 텍스트를 PublishRequest로 파싱해 발행</li>
 * </ul>
 *
 * <p>Mono.zip으로 inbound·outbound를 동시에 합성한다
 * inbound가 종료되거나 outbound가 종료되면 세션이 닫힌다
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationWebSocketHandler implements WebSocketHandler {

  private final NotificationService notificationService;
  private final ObjectMapper objectMapper;

  @Override
  public Mono<Void> handle(WebSocketSession session) {
    Mono<Void> inbound = session.receive()
        .map(WebSocketMessage::getPayloadAsText)
        .flatMap(this::toPublishRequest)
        .flatMap(notificationService::publish)
        .then();

    Mono<Void> outbound = session.send(
        notificationService.stream()
            .map(this::serialize)
            .filter(json -> json != null)
            .map(session::textMessage));

    return Mono.zip(inbound, outbound).then();
  }

  private Mono<NotificationDto.PublishRequest> toPublishRequest(String text) {
    try {
      return Mono.just(objectMapper.readValue(text, NotificationDto.PublishRequest.class));
    } catch (JsonProcessingException e) {
      log.warn("WebSocket 메시지 파싱 실패 — 무시: {}", text);
      return Mono.empty();
    }
  }

  private String serialize(NotificationDto.NotificationResponse notification) {
    try {
      return objectMapper.writeValueAsString(notification);
    } catch (JsonProcessingException e) {
      log.error("WebSocket 응답 직렬화 실패", e);
      return null;
    }
  }
}
