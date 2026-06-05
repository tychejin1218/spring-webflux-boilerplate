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

- [ ] Spring Security Reactive + JWT 인증 필터
- [ ] Member 도메인 (로그인 / 회원가입)
- [ ] WebClient + Resilience4j 적용 (external 패키지)
- [ ] Reactor Context로 traceId / userId 전파 (ContextHolder)
- [ ] Blocking 호출 격리 가이드 (SchedulerProvider)
- [ ] Reactive Redis 캐시 컴포넌트
- [ ] Validation + WebExchangeBindException 처리 확인

## Phase 3 — Streaming

- [ ] SSE 엔드포인트 (Flux<ServerSentEvent>)
- [ ] WebSocket 핸들러
- [ ] 함수형 라우팅 (RouterFunction)
- [ ] Sinks.Many 기반 브로드캐스트
- [ ] Redis Pub/Sub 확장 (다중 인스턴스)
- [ ] 백프레셔 데모

## Phase 4 — Verification & Showcase

- [ ] StepVerifier 기반 서비스 테스트
- [ ] WebTestClient 기반 컨트롤러 테스트
- [ ] Testcontainers 기반 Repository 테스트
- [ ] k6 부하 테스트 시나리오
- [ ] MVC vs WebFlux 벤치마크 차트
- [ ] ADR 5건 (`docs/adr/`)
- [ ] README 보완 (벤치마크 + 학습 포인트)
