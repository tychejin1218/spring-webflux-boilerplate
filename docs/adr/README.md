# Architecture Decision Records (ADR)

본 보일러플레이트의 주요 기술적 결정을 기록한다.
각 ADR은 결정 시점에서의 트레이드오프를 명시하며, 향후 상황 변화에 따라 변경될 수 있다.

| 번호 | 제목 |
|------|------|
| [001](001-when-to-use-webflux.md) | 언제 WebFlux를 쓰고 언제 쓰지 않는가 |
| [002](002-r2dbc-vs-jpa.md) | R2DBC vs JPA — 트레이드오프 |
| [003](003-sse-vs-websocket.md) | SSE vs WebSocket vs Long Polling 선택 근거 |
| [004](004-context-propagation.md) | 컨텍스트 전파 전략 (Reactor Context vs ThreadLocal) |
| [005](005-sinks-vs-redis-pubsub-vs-kafka.md) | 인스턴스 간 메시지 전파 — Sinks vs Redis Pub/Sub vs Kafka |
