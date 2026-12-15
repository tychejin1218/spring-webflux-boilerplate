package com.example.api.notification.service;

import com.example.api.notification.dto.NotificationDto;
import jakarta.annotation.PostConstruct;
import java.util.concurrent.atomic.AtomicLong;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.stereotype.Service;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * 알림 브로드캐스트 서비스
 *
 * <p>단일 인스턴스 내에서는 {@link Sinks.Many#multicast()}로 브로드캐스트하고,
 * 다중 인스턴스 환경에서는 Redis Pub/Sub으로 각 인스턴스의 Sinks에 메시지를 전파한다
 *
 * <h2>아키텍처</h2>
 * <pre>
 *   publish 요청 ─┐
 *                 ├─► Redis PUBLISH ─► 모든 인스턴스 SUBSCRIBE ─► Sinks.Many ─► 구독자(SSE/WebSocket)
 *                 │   (수평 확장)
 *                 └─► 자신의 Sinks.Many는 SUBSCRIBE 콜백을 통해 채워짐
 *                     (자기 자신의 publish도 Redis를 거쳐 일관성 유지)
 * </pre>
 *
 * <h2>왜 Sinks.Many.multicast()인가</h2>
 * <ul>
 *   <li>{@code unicast} — 구독자 1명만 허용 (브로드캐스트 불가)</li>
 *   <li>{@code multicast} — 다중 구독자 + 새 구독 시점부터 수신 (현 케이스에 적합)</li>
 *   <li>{@code replay} — 다중 구독자 + 과거 메시지 일부 재전송 (이력 보존 필요 시)</li>
 * </ul>
 *
 * <h2>OverflowStrategy.BUFFER</h2>
 * 느린 구독자가 있을 때 메시지를 무한 버퍼링하면 OOM 위험이 있다
 * 프로덕션에서는 {@code Sinks.many().multicast().onBackpressureBuffer(maxSize)}로
 * 명시적 한도를 두거나 LATEST/DROP 전략을 사용한다
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

  /** Redis Pub/Sub 채널명 */
  public static final String CHANNEL = "notifications";

  private final ReactiveStringRedisTemplate redisTemplate;
  private final ObjectMapper objectMapper;
  private final AtomicLong idGenerator = new AtomicLong(1L);

  /** 인스턴스 로컬 브로드캐스터 — Redis 구독 콜백으로 채워진다 */
  private final Sinks.Many<NotificationDto.NotificationResponse> sink =
      Sinks.many().multicast().onBackpressureBuffer(1024, false);

  private Disposable subscription;

  /**
   * Redis 구독 시작 — 기동 시 자동
   */
  @PostConstruct
  public void subscribe() {
    subscription = redisTemplate
        .listenTo(ChannelTopic.of(CHANNEL))
        .map(message -> deserialize(message.getMessage()))
        .filter(payload -> payload != null)
        .doOnNext(this::emitToLocalSink)
        .doOnError(e -> log.error("Notification subscription error", e))
        .subscribe();
    log.info("NotificationService — Redis 채널 '{}' 구독 시작", CHANNEL);
  }

  /**
   * Redis 구독 해제
   *
   * <p>{@code @PreDestroy} 가 아니라 컨텍스트 종료 이벤트에서 해제한다. Redis 연결 팩토리는 종료 초반의
   * 생명주기 정지 단계에서 연결 풀을 닫는데, {@code @PreDestroy} 는 그보다 늦게 불린다. 그러면 이미 닫힌 풀에
   * Pub/Sub 연결을 돌려주려다 {@code PoolException} 이 난다. {@link ContextClosedEvent} 는 생명주기 정지보다
   * 먼저 발행된다
   */
  @EventListener(ContextClosedEvent.class)
  public void unsubscribe() {
    if (subscription != null) {
      subscription.dispose();
      log.info("NotificationService — Redis 채널 구독 해제");
    }
  }

  /**
   * 알림 발행 — Redis 채널로 publish (모든 인스턴스가 수신)
   *
   * @param request 발행 요청
   * @return 발행된 알림
   */
  public Mono<NotificationDto.NotificationResponse> publish(
      NotificationDto.PublishRequest request) {
    NotificationDto.NotificationResponse notification =
        NotificationDto.NotificationResponse.of(idGenerator.getAndIncrement(), request.getMessage());
    String payload = serialize(notification);
    if (payload == null) {
      return Mono.just(notification);
    }
    return redisTemplate.convertAndSend(CHANNEL, payload)
        .doOnError(e -> log.warn("Redis publish 실패 — 로컬 Sink로만 전파: {}", e.toString()))
        .onErrorResume(e -> {
          // Redis 장애 시에도 자기 인스턴스 구독자에게는 전달
          emitToLocalSink(notification);
          return Mono.just(0L);
        })
        .thenReturn(notification);
  }

  /**
   * 알림 구독 스트림 — SSE/WebSocket 핸들러가 사용
   *
   * @return 알림 Flux
   */
  public Flux<NotificationDto.NotificationResponse> stream() {
    return sink.asFlux();
  }

  /**
   * 로컬 Sinks.Many에 메시지 emit
   *
   * <p>tryEmitNext가 실패할 수 있는 경우:
   * <ul>
   *   <li>버퍼 가득 참 → 가장 느린 구독자 강제 종료 (multicast 기본 동작)</li>
   *   <li>이미 종료된 sink → 무시</li>
   * </ul>
   */
  private void emitToLocalSink(NotificationDto.NotificationResponse notification) {
    Sinks.EmitResult result = sink.tryEmitNext(notification);
    if (result.isFailure()) {
      log.warn("Sink emit 실패: result={}, id={}", result, notification.getId());
    }
  }

  private String serialize(NotificationDto.NotificationResponse value) {
    try {
      return objectMapper.writeValueAsString(value);
    } catch (JacksonException e) {
      log.error("Notification 직렬화 실패", e);
      return null;
    }
  }

  private NotificationDto.NotificationResponse deserialize(String raw) {
    try {
      return objectMapper.readValue(raw, NotificationDto.NotificationResponse.class);
    } catch (JacksonException e) {
      log.error("Notification 역직렬화 실패: {}", raw, e);
      return null;
    }
  }
}
