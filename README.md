# Spring WebFlux Boilerplate

[![CI](https://github.com/tychejin1218/spring-webflux-boilerplate/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/tychejin1218/spring-webflux-boilerplate/actions/workflows/ci.yml)

Spring Boot 4 + WebFlux + R2DBC 기반 반응형 백엔드 보일러플레이트.

MVC + JPA 기반 `springboot-boilerplate` 의 반응형 버전으로, WebFlux 와 R2DBC 로 논블로킹 I/O 를 구성한다.

## 핵심 스택

- **Java 25** / **Spring Boot 4.2.0** / **Gradle 9.3**
- **Spring WebFlux** (Reactor 기반 반응형 웹)
- **Spring Data R2DBC** + **PostgreSQL 15**
- **Reactive Redis** (Lettuce)
- **Spring Security Reactive**
- **Resilience4j** (Circuit Breaker, Retry, Timeout)
- **SpringDoc OpenAPI WebFlux** 3.2.1
- **Checkstyle 12.3.1** (Google Style) + **PMD 7.21.0** + **JaCoCo 0.8.14**

## 빠른 시작

```bash
# 1) 인프라 기동 (PostgreSQL 5432, Redis 6379)
#    docker-compose.yml 과 docker/init.sql, docker/init-sample.sql 은 네 보일러플레이트가 같은 내용으로 함께 쓴다.
#    어느 저장소에서 띄워도 같은 컨테이너를 쓰고, 이 프로젝트는 그중 PostgreSQL 과 Redis 만 사용한다.
docker compose up -d

# 2) 앱 실행 (포트 9091, context-path /api)
./gradlew bootRun

# 3) CRUD 동작 확인
curl -X POST http://localhost:9091/api/articles \
  -H 'Content-Type: application/json' \
  -d '{"title":"hello","content":"WebFlux 첫 글입니다."}'

curl http://localhost:9091/api/articles
curl http://localhost:9091/api/articles/1

# 4) Swagger UI
open http://localhost:9091/api/swagger-ui.html
```

## 필수 환경변수

`local` 프로파일은 로컬 전용 더미 기본값으로 바로 기동된다. `dev` / `stg` / `prd` 는 아래 값이 없으면 기동에 실패한다 (기본값 없음). 목록은 [`.env.example`](.env.example) 참조.

| 변수 | 설명 |
|------|------|
| `SPRING_PROFILES_ACTIVE` | `local` \| `dev` \| `stg` \| `prd` — Docker 이미지에는 기본값 없음 |
| `JWT_SECRET` | HS256 서명 키, 32바이트 이상 랜덤 (`openssl rand -base64 48`) |
| `DB_HOST` / `DB_NAME` / `DB_USERNAME` / `DB_PASSWORD` | PostgreSQL 접속 정보 (`DB_PORT` 선택, 기본 5432) |
| `REDIS_HOST` | Redis 호스트 (`REDIS_PORT` 선택, 기본 6379) |
| `EXTERNAL_API_BASE_URL` | 선택 — 외부 API 엔드포인트 (기본 JSONPlaceholder) |

> **주의**: 과거 커밋에 포함된 JWT 키·DB 비밀번호는 git 히스토리에 그대로 남아 있다. 이 저장소를 클론해 사용한다면 해당 값을 절대 재사용하지 말고 반드시 직접 새 키를 생성할 것.

## 빌드 & 검증

```bash
./gradlew build -x test          # 빌드 (테스트 미실행)
./gradlew checkstyleMain pmdMain # 정적 분석
./gradlew clean test -Pcoverage  # 테스트 + 커버리지
```

GitHub Actions(`.github/workflows/ci.yml`)가 push 와 PR 마다 `./gradlew build -Pcoverage` 로 정적 분석과 테스트를 실행한다.

## 디렉토리 구조

```
src/main/java/com/example/api/
├── ApiApplication.java
├── common/
│   ├── advice/GlobalErrorWebExceptionHandler.java  # 반응형 전역 예외 처리
│   ├── constants/Constants.java
│   ├── exception/ApiException.java
│   ├── response/{BaseResponse, ErrorResponse}.java
│   └── type/ApiStatus.java
├── config/
│   ├── R2dbcConfig.java
│   ├── ReactiveSecurityConfig.java
│   └── OpenApiConfig.java
├── domain/
│   ├── entity/Article.java                          # @Table (Spring Data R2DBC)
│   └── repository/ArticleRepository.java            # ReactiveCrudRepository
└── article/
    ├── controller/{ArticleController, ArticleControllerDocs}.java
    ├── service/ArticleService.java
    └── dto/ArticleDto.java
```

## WebFlux 특유 패턴 (이 보일러플레이트의 학습 포인트)

| 항목 | 위치 |
|------|------|
| 반응형 전역 예외 처리 | `common/advice/GlobalErrorWebExceptionHandler.java` |
| R2DBC 반응형 트랜잭션 | `config/R2dbcConfig.java` + `@Transactional` |
| Reactor Context 전파 | `common/reactive/ContextHolder.java` |
| 블로킹 호출 격리 가이드 | `common/reactive/SchedulerProvider.java` |
| JWT WebFilter + ReactiveSecurityContext | `auth/jwt/JwtAuthenticationWebFilter.java` |
| WebClient + Resilience4j 합성 | `external/client/ExternalApiClient.java` |
| Reactive Redis Cache-Aside | `common/component/ReactiveRedisComponent.java` |
| Sinks.Many + Redis Pub/Sub 브로드캐스트 | `notification/service/NotificationService.java` |
| 함수형 라우팅 (RouterFunction) | `notification/router/NotificationRouter.java` |
| SSE (Flux<ServerSentEvent>) | `notification/handler/NotificationHandler.java` |
| WebSocket 양방향 | `notification/handler/NotificationWebSocketHandler.java` |
| 백프레셔 전략 비교 데모 | `demo/controller/BackpressureDemoController.java` |
| StepVerifier + WebTestClient | Phase 4 |

## Phase 진행 상태

- [x] Phase 1 — Foundation (R2DBC CRUD)
- [x] Phase 2 — Security (JWT) · WebClient · Resilience4j · Context Propagation · Redis Cache
- [x] Phase 3 — SSE · WebSocket · Redis Pub/Sub · Backpressure
- [x] Phase 4 — Tests · 부하 테스트 시나리오 · ADR

## 의사결정 기록 (ADR)

- [001 — 언제 WebFlux를 쓰고 언제 쓰지 않는가](docs/adr/001-when-to-use-webflux.md)
- [002 — R2DBC vs JPA 선택](docs/adr/002-r2dbc-vs-jpa.md)
- [003 — SSE vs WebSocket vs Long Polling](docs/adr/003-sse-vs-websocket.md)
- [004 — 컨텍스트 전파 (Reactor Context vs ThreadLocal)](docs/adr/004-context-propagation.md)
- [005 — Sinks vs Redis Pub/Sub vs Kafka](docs/adr/005-sinks-vs-redis-pubsub-vs-kafka.md)

## 부하 테스트 시나리오

k6 시나리오 3종과 측정 방법을 [`docs/benchmarks/`](docs/benchmarks/README.md) 에 둔다. 측정 결과는 아직 싣지 않았다.

```bash
k6 run docs/benchmarks/k6-scenarios/01-simple-read.js --env BASE_URL=http://localhost:9091/api
```

시나리오 02 는 액세스 토큰과 외부 API 스텁이 필요하다. 준비 사항은 가이드를 참고한다.

## 테스트

```bash
./gradlew clean test -Pcoverage   # 전체 테스트 + JaCoCo 리포트
```

- `ContextHolderTest`, `JwtProviderTest`, `ArticleServiceTest`, `AuthServiceTest` — Mockito + StepVerifier
- `ArticleControllerTest` — `WebTestClient.bindToController`
- `ArticleRepositoryTest` — `@DataR2dbcTest` + Testcontainers PostgreSQL
- `ApiFlowIntegrationTest` — `@SpringBootTest` + `IntegrationTestSupport`(Testcontainers PostgreSQL, Redis)로 가입 → 로그인 → 게시글 작성 → 조회 흐름 확인

## Phase 3 주요 엔드포인트

```bash
# 터미널 A — SSE 구독
curl -N http://localhost:9091/api/notifications/sse

# 터미널 B — 알림 발행 (단일/다중 인스턴스 모두 전파)
curl -X POST http://localhost:9091/api/notifications \
  -H 'Content-Type: application/json' \
  -d '{"message":"실시간 알림 테스트"}'

# 백프레셔 전략별 비교
curl -N "http://localhost:9091/api/demo/backpressure?strategy=buffer&count=50"
curl -N "http://localhost:9091/api/demo/backpressure?strategy=drop&count=50"
curl -N "http://localhost:9091/api/demo/backpressure?strategy=latest&count=50"

# WebSocket (wscat 또는 websocat 필요)
websocat ws://localhost:9091/api/ws/notifications
> {"message":"WS로 발행"}
```

## Phase 2 주요 엔드포인트

```bash
# 회원가입
curl -X POST http://localhost:9091/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"user@example.com","password":"P@ssw0rd!","name":"홍길동"}'

# 로그인 → accessToken 저장
TOKEN=$(curl -sX POST http://localhost:9091/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"user@example.com","password":"P@ssw0rd!"}' \
  | jq -r '.data.accessToken')

# 인증된 사용자로 게시글 작성
curl -X POST http://localhost:9091/api/articles \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"title":"hello","content":"인증된 사용자의 첫 글"}'

# 외부 API 호출 (Resilience4j 데코레이션 적용)
curl http://localhost:9091/api/external/posts/1
```

## 관련 자산

- 짝 프로젝트: `springboot-boilerplate` (MVC + JPA + QueryDSL + MyBatis)
- Checkstyle(Google 스타일), PMD 규칙 파일은 `spring-react-boilerplate` 의 백엔드와 같은 것을 쓴다
