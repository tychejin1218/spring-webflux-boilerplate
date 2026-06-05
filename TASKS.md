# Phase별 작업 체크리스트

## Phase 1 — Foundation

- [x] git init + .gitignore
- [x] build.gradle (WebFlux + R2DBC + Reactive Redis + Resilience4j + SpringDoc)
- [x] Gradle Wrapper 복사
- [x] Checkstyle + PMD 설정 복사
- [x] docker-compose.yml (PostgreSQL 15432, Redis 16380)
- [x] Dockerfile
- [x] application.yml + 프로파일 4종 (local/dev/stg/prd)
- [x] ApiApplication + logback-spring.xml
- [x] common 패키지 (BaseResponse, ApiException, ApiStatus, ErrorResponse, Constants)
- [x] GlobalErrorWebExceptionHandler (반응형 전역 예외 처리)
- [x] R2dbcConfig (ReactiveTransactionManager + R2dbcAuditing + Repositories)
- [x] ReactiveSecurityConfig (Phase 1: permitAll)
- [x] OpenApiConfig
- [x] Flyway 마이그레이션 (V1__create_article.sql)
- [x] article 도메인 (Entity, Repository, DTO, Service, ControllerDocs, Controller)
- [x] 빌드 + Checkstyle + PMD 통과

## Phase 2 — Reactive Essentials

- [x] ContextHolder (Reactor Context 유틸 — traceId/userId 전파)
- [x] SchedulerProvider (boundedElastic·parallel 스케줄러 가이드)
- [x] JwtProperties + JwtProvider (jjwt 0.12.6 기반 토큰 발급/검증)
- [x] Member 도메인 (Entity, Repository) + Flyway V2 마이그레이션
- [x] Auth 패키지 (회원가입 + 로그인 + TokenResponse)
- [x] JwtAuthenticationWebFilter + ReactiveSecurityConfig 갱신 (보호 경로 분리, BCryptPasswordEncoder 빈)
- [x] ReactiveRedisComponent (Cache-Aside 패턴, JSON 직렬화, 장애 격리)
- [x] RedisKeys enum (패턴 + TTL)
- [x] WebClientConfig (커넥션 풀 + 타임아웃 명시)
- [x] ExternalApiClient (Resilience4j Reactor 데코레이션 합성)
- [x] ArticleService — ContextHolder.requireUserId()로 인증 사용자 ID 연동
- [x] Validation — WebExchangeBindException 처리 (Phase 1에서 이미 적용됨)
- [x] OpenAPI 그룹 확장 (auth, external)
- [x] 빌드 + Checkstyle + PMD 통과

## Phase 3 — Streaming

- [x] NotificationDto (PublishRequest, NotificationResponse)
- [x] NotificationService — Sinks.Many.multicast() + Redis Pub/Sub 통합 브로드캐스터
- [x] NotificationHandler (함수형) — POST /notifications + GET /notifications/sse
- [x] NotificationRouter — RouterFunction 등록 (article의 어노테이션 방식과 비교 시연)
- [x] NotificationWebSocketHandler — 양방향 통신 (Mono.zip로 inbound·outbound 합성)
- [x] WebSocketConfig — SimpleUrlHandlerMapping에 /ws/notifications 매핑
- [x] BackpressureDemoController — Buffer/Drop/Latest/Error 전략 비교 엔드포인트
- [x] SecurityConfig — /notifications/**, /ws/**, /demo/** 허용 경로 추가
- [x] OpenAPI 그룹 확장 (notification, demo)
- [x] 빌드 + Checkstyle + PMD 통과

## Phase 4 — Verification & Showcase

- [x] ContextHolderTest — StepVerifier
- [x] JwtProviderTest — JUnit5 + AssertJ
- [x] ArticleServiceTest — Mockito + StepVerifier
- [x] AuthServiceTest — Mockito + StepVerifier
- [x] ArticleControllerTest — WebTestClient.bindToController (슬라이스 어노테이션 미사용)
- [x] ArticleRepositoryTest — @SpringBootTest + Testcontainers PostgreSQL
- [x] Testcontainers BOM 추가 (testcontainersVersion = 1.21.3)
- [x] ADR 5건 (`docs/adr/`)
  - 001 — 언제 WebFlux를 쓰고 언제 쓰지 않는가
  - 002 — R2DBC vs JPA 선택
  - 003 — SSE vs WebSocket vs Long Polling
  - 004 — 컨텍스트 전파 (Reactor Context vs ThreadLocal)
  - 005 — Sinks vs Redis Pub/Sub vs Kafka
- [x] k6 부하 테스트 시나리오 3종 (`docs/benchmarks/k6-scenarios/`)
- [x] 벤치마크 가이드 + 결과 자리표시자 (`docs/benchmarks/`)
- [x] 빌드 + Checkstyle + PMD 통과

> 실측 벤치마크 결과는 `docs/benchmarks/results/RESULTS.md`에 환경 정보와 함께 채워넣을 것
