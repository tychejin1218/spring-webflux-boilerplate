# Spring WebFlux 보일러플레이트

[![CI](https://github.com/tychejin1218/spring-webflux-boilerplate/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/tychejin1218/spring-webflux-boilerplate/actions/workflows/ci.yml)

반응형 백엔드 API 서비스 개발을 위한 Spring WebFlux 보일러플레이트 프로젝트입니다.
MVC + JPA 기반 [springboot-boilerplate](https://github.com/tychejin1218/springboot-boilerplate) 의 반응형 버전으로, WebFlux 와 R2DBC 로 논블로킹 I/O 를 구성합니다.
JWT 인증, WebClient + Resilience4j, Redis Pub/Sub, SSE, WebSocket 예제가 들어 있습니다.

---

## 기술 스택

| 분류 | 기술 |
|------|------|
| 언어 / 프레임워크 | Java 25, Spring Boot 4.2.0, Spring WebFlux (Reactor) |
| 빌드 | Gradle 9.9.3 |
| 데이터베이스 | PostgreSQL 15 (Spring Data R2DBC, 마이그레이션은 Flyway) |
| 캐시 / 메시지 | Reactive Redis 7.0 (Lettuce, Pub/Sub) |
| 인증 | JWT (JJWT 0.13.0) + Spring Security Reactive |
| 외부 호출 | WebClient + Resilience4j 2.4.0 (Circuit Breaker, Retry, Timeout) |
| API 문서 | SpringDoc OpenAPI WebFlux 3.2.1 (Swagger UI) |
| 코드 품질 | Checkstyle 12.3.1 (Google Style) + PMD 7.21.0 + JaCoCo 0.8.14 |
| 테스트 | JUnit 5 + AssertJ + StepVerifier + WebTestClient + Testcontainers (PostgreSQL, Redis) |

---

## 프로젝트 구조

```
src/main/java/com/example/api/
├── ApiApplication.java
├── common/                  # 공통 모듈
│   ├── advice/              # GlobalErrorWebExceptionHandler (반응형 전역 예외 처리), SecurityExceptionHandler
│   ├── component/           # ReactiveRedisComponent
│   ├── constants/           # Constants
│   ├── exception/           # ApiException
│   ├── filter/              # TraceIdWebFilter (요청 추적 ID)
│   ├── reactive/            # ContextHolder, SchedulerProvider
│   ├── response/            # BaseResponse<T>, ErrorResponse
│   └── type/                # ApiStatus enum, RedisKeys enum
├── config/                  # R2dbcConfig, ReactiveSecurityConfig, ContextPropagationConfig, WebClientConfig, WebSocketConfig, OpenApiConfig
├── domain/                  # 도메인 공통
│   ├── entity/              # Article, Member (@Table, Spring Data R2DBC)
│   └── repository/          # ArticleRepository, MemberRepository (ReactiveCrudRepository)
├── auth/                    # 인증 모듈
│   ├── controller/          # AuthController, AuthControllerDocs
│   ├── dto/                 # AuthDto
│   ├── jwt/                 # JwtProvider, JwtAuthenticationWebFilter, JwtProperties
│   └── service/             # AuthService
├── article/                 # 게시글 모듈
│   ├── controller/          # ArticleController, ArticleControllerDocs
│   ├── dto/                 # ArticleDto
│   └── service/             # ArticleService
├── external/                # 외부 API 호출 (WebClient + Resilience4j)
├── notification/            # 알림 (함수형 라우팅, SSE, WebSocket, Redis Pub/Sub)
└── demo/                    # 백프레셔 전략 비교 데모
```

**아키텍처 흐름**

```
Controller / RouterFunction → Service → Repository (R2DBC) → Database
```

**WebFlux 패턴이 들어 있는 곳**

| 항목 | 위치 |
|------|------|
| 반응형 전역 예외 처리 | `common/advice/GlobalErrorWebExceptionHandler.java` |
| Security 인증·인가 실패 JSON 응답 | `common/advice/SecurityExceptionHandler.java` |
| R2DBC 반응형 트랜잭션 | `config/R2dbcConfig.java` + `@Transactional` |
| Reactor Context 전파 | `common/reactive/ContextHolder.java` |
| 로그 traceId (Reactor Context → MDC 자동 전파) | `common/filter/TraceIdWebFilter.java` + `config/ContextPropagationConfig.java` |
| 생성자·수정자 자동 기록 (ReactiveAuditorAware) | `config/R2dbcConfig.java` |
| 블로킹 호출 격리 가이드 | `common/reactive/SchedulerProvider.java` |
| JWT WebFilter + ReactiveSecurityContext | `auth/jwt/JwtAuthenticationWebFilter.java` |
| WebClient + Resilience4j 합성 | `external/client/ExternalApiClient.java` |
| Reactive Redis (리프레시 토큰 저장, Cache-Aside 도우미) | `common/component/ReactiveRedisComponent.java` |
| Sinks.Many + Redis Pub/Sub 브로드캐스트 | `notification/service/NotificationService.java` |
| 함수형 라우팅 (RouterFunction) | `notification/router/NotificationRouter.java` |
| SSE (Flux<ServerSentEvent>) | `notification/handler/NotificationHandler.java` |
| WebSocket 양방향 | `notification/handler/NotificationWebSocketHandler.java` |
| 백프레셔 전략 비교 데모 | `demo/controller/BackpressureDemoController.java` |
| StepVerifier + WebTestClient | `src/test/java` |

---

## 로컬 개발 환경 설정

### 1. 사전 요구사항

- Java 25
- Docker / Docker Compose

### 2. Docker 실행 (공용 인프라)

```bash
docker compose up -d
```

`docker-compose.yml` 과 `docker/init.sql`, `docker/init-sample.sql` 은 네 보일러플레이트(springboot, spring-webflux, kotlin-springboot, spring-react)가 같은 내용으로 함께 씁니다.
어느 저장소에서 띄워도 같은 컨테이너를 쓰므로, 이미 떠 있으면 이 단계는 건너뛰어도 됩니다. 앱 포트는 모두 9091 이라 한 번에 하나만 실행합니다.
이 프로젝트는 그중 PostgreSQL 과 Redis 만 사용합니다.

| 컨테이너 | 포트 | 접속 정보 |
|---------|------|---------|
| PostgreSQL | 5432 | DB: `app`, User: `app`, PW: `app` (스키마는 앱 기동 시 Flyway 가 생성) |
| Redis 7.0 | 6379 | 인증 없음 |

### 3. 애플리케이션 실행

```bash
./gradlew bootRun
```

- 기본 프로파일: `local`
- 서버 포트: `9091`
- Base path: `/api`
- 전체 base URL: `http://localhost:9091/api`

---

## 환경 변수 / 프로파일

애플리케이션은 4개의 프로파일을 지원합니다 (`local`, `dev`, `stg`, `prd`).

각 프로파일별 설정 파일 위치:

```
src/main/resources/
├── application.yml                         # 공통 설정 (포트, base-path 등)
├── logback-spring.xml                      # 로그 설정
├── db/migration/                           # Flyway 마이그레이션 SQL
└── config/
    ├── datasource/
    │   ├── datasource-local.yml            # 로컬 DB, Redis 설정 (Docker)
    │   ├── datasource-dev.yml
    │   ├── datasource-stg.yml
    │   └── datasource-prd.yml
    └── environment/
        ├── environment-local.yml           # JWT, Swagger, 외부 API 설정
        ├── environment-dev.yml
        ├── environment-stg.yml
        └── environment-prd.yml
```

**필수 환경변수**

`local` 프로파일은 로컬 전용 더미 기본값으로 바로 기동됩니다. `dev` / `stg` / `prd` 는 아래 값이 없으면 기동에 실패합니다 (기본값 없음).
변수 목록은 [`.env.example`](./.env.example) 에 있습니다 (`.env` 는 커밋하지 않습니다).

| 환경 변수 | 설명 |
|---------|------|
| `SPRING_PROFILES_ACTIVE` | `local` / `dev` / `stg` / `prd`. Docker 이미지에는 기본값이 없습니다 |
| `JWT_SECRET` | JWT 서명 키. 32바이트 이상 랜덤 (예: `openssl rand -base64 48`) |
| `DB_HOST`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL 접속 정보 (`DB_PORT` 는 선택, 기본 5432) |
| `REDIS_HOST` | Redis 호스트 (`REDIS_PORT` 는 선택, 기본 6379) |
| `CORS_ALLOWED_ORIGINS` | CORS 허용 출처 (쉼표 구분). `local` 은 기본값 `http://localhost:5173,http://localhost:3000`, 그 외 프로파일은 필수 |
| `EXTERNAL_API_BASE_URL` | 선택. 외부 API 주소 (기본 JSONPlaceholder) |

> 과거 커밋에 포함된 JWT 키와 DB 비밀번호는 git 히스토리에 그대로 남아 있습니다.
> 이 저장소를 실제 서비스에 쓴다면 그 값을 재사용하지 말고 새로 생성한 값을 환경변수로 주입하세요.

---

## API 목록

### 인증 API (`/api/auth`)

| 메서드 | 경로 | 설명 | 인증 필요 |
|-------|------|------|---------|
| POST | `/api/auth/register` | 회원가입 (토큰 발급) | X |
| POST | `/api/auth/login` | 로그인 (토큰 발급) | X |
| POST | `/api/auth/token/refresh` | 토큰 재발급 (리프레시 토큰 교체) | X |
| POST | `/api/auth/logout` | 로그아웃 (리프레시 토큰 삭제) | O |

### 게시글 API (`/api/articles`)

| 메서드 | 경로 | 설명 | 인증 필요 |
|-------|------|------|---------|
| GET | `/api/articles?authorId=&page=0&size=20` | 게시글 목록 페이징 조회 (최신순. `size` 기본 20, 최대 100) | X |
| GET | `/api/articles/{id}` | 게시글 단건 조회 (조회수 1 증가) | X |
| POST | `/api/articles` | 게시글 작성 | O |
| PUT | `/api/articles/{id}` | 게시글 수정 (작성자만, 아니면 403) | O |
| DELETE | `/api/articles/{id}` | 게시글 삭제 (논리 삭제, 작성자만) | O |

### 외부 API 호출 (`/api/external`)

| 메서드 | 경로 | 설명 | 인증 필요 |
|-------|------|------|---------|
| GET | `/api/external/posts` | 외부 게시글 목록 (Resilience4j 적용) | O |
| GET | `/api/external/posts/{id}` | 외부 게시글 단건 | O |

### 알림 · 데모 API

| 메서드 | 경로 | 설명 | 인증 필요 |
|-------|------|------|---------|
| POST | `/api/notifications` | 알림 발행 (Redis Pub/Sub 로 모든 인스턴스에 전파) | O |
| GET | `/api/notifications/sse` | 알림 구독 (SSE) | X |
| WebSocket | `/api/ws/notifications` | 알림 양방향 통신 (연결할 때 `Authorization` 헤더 필요) | O |
| GET | `/api/demo/backpressure?strategy=buffer\|drop\|latest&count=50` | 백프레셔 전략 비교 (SSE) | X |

**인증 방식**: JWT Bearer Token (`Authorization: Bearer {accessToken}`)

WebSocket 은 연결 요청의 `Authorization` 헤더로 인증합니다. 브라우저의 `WebSocket` 은 헤더를 붙일 수 없으므로, 브라우저에서 쓰려면 구독은 SSE 로 하거나 연결용 일회성 티켓 같은 별도 인증을 추가해야 합니다.

리프레시 토큰은 회원별로 Redis 에 하나만 저장합니다. 재발급하면 이전 리프레시 토큰은 쓸 수 없고, 리프레시 토큰으로는 API 를 호출할 수 없습니다.

**호출 예시**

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

# 터미널 A — SSE 구독
curl -N http://localhost:9091/api/notifications/sse

# 터미널 B — 알림 발행 (인증 필요)
curl -X POST http://localhost:9091/api/notifications \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"message":"실시간 알림 테스트"}'

# WebSocket (websocat 필요)
websocat -H "Authorization: Bearer $TOKEN" ws://localhost:9091/api/ws/notifications
```

---

## 응답 형식

- 성공 응답은 `BaseResponse` 로 감싸 `Mono` 로 반환합니다.
- `GlobalErrorWebExceptionHandler` 가 예외를 `ErrorResponse` 로 바꿔 반환합니다.
- 예외는 `Mono.error(new ApiException(ApiStatus.ARTICLE_NOT_FOUND))` 처럼 던집니다. HTTP 상태는 `ApiStatus` 에 묶여 있어 던지는 곳에서 지정하지 않습니다.

```json
{"statusCode": "OK", "message": "성공", "data": {"id": 1, "title": "..."}}
```

```json
{"statusCode": "ARTICLE_NOT_FOUND", "message": "존재하지 않는 게시글입니다.", "method": "GET", "path": "/articles/0", "timestamp": "20260101000000"}
```

목록 조회는 `data` 에 페이징 응답(`PageResponse`)을 담습니다. `page` 는 0부터 시작합니다.

```json
{"statusCode": "OK", "message": "성공", "data": {"content": [{"id": 3, "title": "..."}], "page": 0, "size": 20, "totalElements": 42, "totalPages": 3, "last": false}}
```

`statusCode` 에는 `ApiStatus` enum 이름이 그대로 들어갑니다. 코드 목록은 [`ApiStatus.java`](src/main/java/com/example/api/common/type/ApiStatus.java) 와 [`.claude/rules/api-response.md`](.claude/rules/api-response.md) 에 있습니다.

---

## Swagger UI

| 항목 | URL |
|------|-----|
| Swagger UI | http://localhost:9091/api/swagger-ui.html |
| API Docs (JSON) | http://localhost:9091/api/api-docs |

> Swagger 화면 우상단 **Authorize** 버튼에 `/api/auth/login` 으로 받은 액세스 토큰을 입력하면 인증이 필요한 API 를 테스트할 수 있습니다.

---

## 코드 품질 검사

```bash
# Checkstyle 검사 (Google Style 기준, 한 줄 최대 120자)
./gradlew checkstyleMain

# PMD 정적 분석
./gradlew pmdMain

# 전체 정적 분석 (Checkstyle + PMD)
./gradlew checkstyleMain pmdMain
```

검사 결과 리포트 위치:
- Checkstyle: `build/checkstyle-output/checkstyle-report.xml`
- PMD: `build/pmd-output/pmd-report.xml`

설정 파일(`config/checkstyle/`, `config/pmd/`)은 spring-react-boilerplate, springboot-boilerplate 와 같은 것을 씁니다.

---

## 테스트 실행

`@SpringBootTest` 통합 테스트는 `support/IntegrationTestSupport` 를 상속하며, Testcontainers 로 PostgreSQL, Redis 컨테이너를 띄워 실행합니다.
`docker compose up` 없이 Docker 만 실행 중이면 되고, 스키마는 Flyway 마이그레이션으로 만듭니다.

```bash
# 테스트 실행 + JaCoCo 커버리지 리포트 생성
./gradlew clean test -Pcoverage
```

테스트 태스크는 `-Pcoverage` 옵션을 줄 때만 실행됩니다. 옵션 없이 `./gradlew build` 를 하면 테스트를 건너뜁니다.

커버리지 리포트 위치:
- HTML: `build/jacoco/html/index.html`
- XML: `build/jacoco/report.xml`

| 계층 | 도구 | 예 |
|------|------|-----|
| 서비스·유틸 | Mockito + StepVerifier | `ArticleServiceTest`, `AuthServiceTest`, `JwtProviderTest`, `ContextHolderTest` |
| 컨트롤러 | `WebTestClient.bindToController` | `ArticleControllerTest` |
| Repository | `@DataR2dbcTest` + Testcontainers | `ArticleRepositoryTest` |
| 전체 흐름 | `@SpringBootTest` + `IntegrationTestSupport` | `ApiFlowIntegrationTest` (가입 → 로그인 → 게시글 작성 → 조회) |

---

## 빌드

```bash
# 전체 빌드 (컴파일 + Checkstyle + PMD + 테스트, CI 와 같음)
./gradlew build -Pcoverage

# 빌드 산출물
# build/libs/app.jar
```

GitHub Actions(`.github/workflows/ci.yml`)가 push 와 PR 마다 `./gradlew build -Pcoverage` 를 실행합니다.

---

## Docker 볼륨 초기화

DB 를 초기화해야 할 때:

```bash
# 컨테이너 + 볼륨 삭제
docker compose down -v

# 재시작 (PostgreSQL 은 앱을 다시 띄우면 Flyway 가 스키마를 다시 만듭니다)
docker compose up -d
```
