# ADR 005 — 인스턴스 간 메시지 전파: Sinks vs Redis Pub/Sub vs Kafka

- **상태**: Accepted
- **결정 시점**: 2026-06
- **컨텍스트**: 알림(SSE/WebSocket) 메시지를 여러 애플리케이션 인스턴스에 일관되게 전파해야 한다.

## 결정

확장성 단계별로 다음과 같이 선택한다.

| 단계 | 시나리오 | 선택 |
|------|----------|------|
| 1 | 단일 인스턴스, 메시지 유실 허용 | **Sinks.Many 단독** |
| 2 | 다중 인스턴스, 메시지 유실 허용 | **Sinks.Many + Redis Pub/Sub** ← 본 보일러플레이트 |
| 3 | 다중 인스턴스, 유실 불허·재처리 필요 | **Kafka** (별도 컨슈머) |

## 비교

| 항목 | Sinks.Many | Redis Pub/Sub | Kafka |
|------|-----------|---------------|-------|
| 인스턴스 간 전파 | 불가 (JVM 로컬) | 가능 | 가능 |
| 메시지 보존 | 없음 (실시간만) | 없음 (실시간만) | 디스크 보존 + 재처리 |
| 처리량 | 매우 높음 (메모리) | 높음 | 매우 높음 |
| 지연 | 매우 낮음 | 낮음 (수 ms) | 낮음 (수 ms~10ms) |
| 순서 보장 | 단일 소스만 | 채널 내 순서 보장 (Redis 단일 노드 기준) | 파티션 내 보장 |
| 운영 비용 | 0 | 낮음 (대부분 이미 사용 중) | 높음 (전용 클러스터) |
| 컨슈머 그룹 | 없음 | 없음 (모든 구독자 동일 메시지 수신) | 그룹별 오프셋 관리 |

## 본 보일러플레이트의 선택: Sinks.Many + Redis Pub/Sub

### 아키텍처

```
publish 요청
   │
   ├─► Redis PUBLISH (channel: notifications)
   │       │
   │       └─► 모든 인스턴스가 SUBSCRIBE 콜백 수신
   │              │
   │              └─► 각 인스턴스의 Sinks.Many.tryEmitNext()
   │                     │
   │                     └─► 인스턴스 내 모든 구독자(SSE/WebSocket) 수신
   │
   └─► 자기 인스턴스도 Redis 콜백을 통해 수신 (자기 publish ≠ 직접 emit)
```

상세 구현: `notification/service/NotificationService.java`

### 왜 자기 인스턴스도 Redis를 거치는가

`publish` → `Sinks` 직접 emit + Redis publish 형태로 짜면, 자기 인스턴스 구독자는 `Sinks` 경로로, 다른 인스턴스 구독자는 Redis 경로로 메시지를 받는다. 이 두 경로에 지연 차이가 있으면 **순서가 어긋날** 수 있다.

본 보일러플레이트는 모든 메시지를 Redis 경로로 통일해 일관성을 우선한다. (대신 자기 메시지에도 Redis 왕복 비용 발생 — 보통 수 ms로 허용 가능)

### Redis 장애 시

`onErrorResume`으로 graceful degradation:
- Redis publish 실패 시 자기 인스턴스 Sinks에만 emit
- 다른 인스턴스 구독자는 메시지를 못 받지만, 자기 인스턴스는 동작 유지

장애 격리는 비즈니스 요구사항에 따라 다를 수 있으므로 운영 환경에서는 **모니터링 + 알림** 필수.

## Kafka로 가야 할 때

- 메시지 유실 불허 (결제, 정산, 감사 로그)
- 컨슈머 그룹별 독립 진행 (분석 파이프라인, 인덱싱)
- 재처리·리플레이 필요
- 백프레셔를 큐 보존으로 흡수해야 함

이 시점에서는 SSE/WebSocket 푸시 채널은 Redis Pub/Sub을 유지하고, 본 처리 파이프라인만 Kafka로 분리하는 하이브리드 구성이 일반적이다.

## 본 보일러플레이트 범위 외

- **메시지 영속화** — Kafka 또는 Redis Streams 도입 필요
- **컨슈머 그룹** — 동일 메시지를 그룹당 1번만 처리하고 싶을 때
- **순서 보장 강화** — 파티셔닝 키 설계 필요

## 관련 ADR

- [003 — SSE vs WebSocket](003-sse-vs-websocket.md)
