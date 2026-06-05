# ADR 003 — SSE vs WebSocket vs Long Polling

- **상태**: Accepted
- **결정 시점**: 2026-06
- **컨텍스트**: 알림(notification) 도메인의 클라이언트 푸시 채널 선택. 단일 인스턴스/다중 인스턴스 환경 모두 고려.

## 결정

**SSE를 1차 채택**, WebSocket은 양방향 통신이 필요한 경우에만.
**Long Polling은 사용하지 않는다** — 모던 환경에서 이점이 거의 없음.

## 비교

| 항목 | SSE | WebSocket | Long Polling |
|------|-----|-----------|--------------|
| 방향 | 서버 → 클라이언트 단방향 | 양방향 | 양방향 (HTTP) |
| 프로토콜 | HTTP/1.1 (text/event-stream) | ws:// (HTTP 업그레이드) | HTTP |
| 재연결 | 브라우저가 자동 재시도 | 직접 구현 | 매번 새 요청 |
| 메시지 ID | Last-Event-ID 헤더 자동 | 직접 구현 | 직접 구현 |
| 프록시·LB 호환성 | 일반적으로 양호 (keep-alive 필요) | 일부 환경 WS 차단 | 가장 호환 |
| 헤더 오버헤드 | 매 이벤트 거의 없음 | 매우 적음 | 매 요청마다 큼 |
| 백프레셔 | Reactor가 자동 처리 | 수동 처리 필요 | N/A |
| 인증 | Authorization 헤더 (또는 쿠키) | 업그레이드 시점만 검증 | 매 요청 검증 |
| 바이너리 지원 | 텍스트만 (Base64로 우회) | 네이티브 | 텍스트만 |

## SSE를 1차로 선택한 이유

1. **서버 → 클라이언트 푸시만으로 충분** — 알림, 진행률, 가격 변동 등 대부분의 시나리오에 적합
2. **HTTP/1.1 위에 동작** — 기존 인증·로깅·모니터링 인프라 그대로 사용
3. **재연결·메시지 ID가 표준** — `Last-Event-ID` 헤더로 끊긴 지점부터 재개 가능
4. **WebFlux 친화적** — `Flux<ServerSentEvent>` 반환만으로 완성

## WebSocket을 함께 두는 이유

- **양방향이 진짜 필요한 경우**: 채팅, 협업 편집, 실시간 게임
- **연결 유지 비용을 양방향으로 amortize 가능**할 때

본 보일러플레이트는 두 가지를 모두 시연(`/notifications/sse` + `/ws/notifications`)하여 비교 학습 가능하도록 구성했다.

## Long Polling을 쓰지 않는 이유

- 매 요청마다 헤더 오버헤드 + 인증 비용 발생
- 끊김 감지가 모호 — 클라이언트가 의도적 종료인지 끊김인지 구분 어려움
- 모던 브라우저는 모두 SSE/WebSocket 지원 → 호환성 이슈 부재

## 구현상 주의

### SSE keep-alive

중간 프록시·로드밸런서가 유휴 커넥션을 끊는 경우가 있다. 15초 주기로 빈 comment 이벤트를 전송한다.

```java
Flux.merge(
    sourceStream,
    Flux.interval(Duration.ofSeconds(15))
        .map(t -> ServerSentEvent.builder().comment("ping").build())
);
```

### WebSocket 인증

업그레이드 핸드셰이크 시점에만 인증되고 이후 메시지는 검증 안 됨. **세션이 길어지면 토큰 만료 처리**를 직접 설계해야 한다 (refresh token으로 주기적 재인증 또는 만료 시 disconnect).

## 관련 ADR

- [005 — Sinks vs Redis Pub/Sub vs Kafka](005-sinks-vs-redis-pubsub-vs-kafka.md)
