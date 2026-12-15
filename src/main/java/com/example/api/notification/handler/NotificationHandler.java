package com.example.api.notification.handler;

import com.example.api.common.response.BaseResponse;
import com.example.api.notification.dto.NotificationDto;
import com.example.api.notification.service.NotificationService;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 알림 함수형 핸들러
 *
 * <p>{@code @RestController} 어노테이션 방식과 달리,
 * {@link org.springframework.web.reactive.function.server.RouterFunction}와 함께
 * 명시적으로 요청·응답을 함수로 처리한다
 *
 * <p>함수형 라우팅의 장점:
 * <ul>
 *   <li>라우트와 핸들러를 코드로 명시 — 어노테이션 스캔 없음</li>
 *   <li>테스트 시 RouterFunction을 직접 인스턴스화 가능</li>
 *   <li>조건부 라우트 구성이 자유로움 (런타임 분기)</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationHandler {

  private static final Duration KEEP_ALIVE_INTERVAL = Duration.ofSeconds(15);

  private final NotificationService notificationService;

  /**
   * 알림 발행 핸들러 (POST /notifications)
   *
   * @param request 서버 요청
   * @return 발행 결과 응답
   */
  public Mono<ServerResponse> publish(ServerRequest request) {
    return request.bodyToMono(NotificationDto.PublishRequest.class)
        .flatMap(notificationService::publish)
        .map(BaseResponse::ok)
        .flatMap(body -> ServerResponse.ok()
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body));
  }

  /**
   * SSE 구독 핸들러 (GET /notifications/sse)
   *
   * <p>{@code text/event-stream} 미디어 타입으로 응답하면 WebFlux가 자동으로
   * Server-Sent Events 프로토콜에 맞춰 직렬화한다
   *
   * <p>15초마다 빈 keep-alive 이벤트를 전송하여 중간 프록시·로드밸런서의
   * 유휴 커넥션 끊김을 방지한다
   *
   * <p>WebFlux 는 스트림의 첫 항목이 나와야 응답 헤더를 보낸다. 연결하자마자 주석 이벤트({@code :connected})를
   * 하나 보내 연결을 바로 연다. 주석은 클라이언트의 이벤트로 잡히지 않는다
   *
   * @param request 서버 요청
   * @return SSE 스트림 응답
   */
  public Mono<ServerResponse> streamSse(ServerRequest request) {
    Flux<ServerSentEvent<NotificationDto.NotificationResponse>> stream = Flux.merge(
        notificationService.stream()
            .map(notification -> ServerSentEvent
                .<NotificationDto.NotificationResponse>builder()
                .id(String.valueOf(notification.getId()))
                .event("notification")
                .data(notification)
                .build()),
        Flux.interval(KEEP_ALIVE_INTERVAL)
            .map(tick -> ServerSentEvent
                .<NotificationDto.NotificationResponse>builder()
                .event("keep-alive")
                .comment("ping")
                .build()))
        .startWith(ServerSentEvent
            .<NotificationDto.NotificationResponse>builder()
            .comment("connected")
            .build());

    return ServerResponse.ok()
        .contentType(MediaType.TEXT_EVENT_STREAM)
        .body(stream, ServerSentEvent.class);
  }
}
