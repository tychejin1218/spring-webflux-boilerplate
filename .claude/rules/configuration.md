---
paths:
  - "build.gradle"
  - "src/main/resources/**/*.yml"
  - "src/main/java/**/config/**/*.java"
---
# 설정 & 인프라

## 프로파일 구조

```
src/main/resources/
├── application.yml                    # 메인 설정 + multi-document YAML로 프로파일별 spring.config.import
├── config/
│   ├── datasource/
│   │   ├── datasource-local.yml       # R2DBC + JDBC(Flyway 부트스트랩) + Redis
│   │   ├── datasource-dev.yml
│   │   ├── datasource-stg.yml
│   │   └── datasource-prd.yml
│   └── environment/
│       ├── environment-local.yml      # SpringDoc + JWT + 로깅
│       ├── environment-dev.yml
│       ├── environment-stg.yml
│       └── environment-prd.yml
├── db/migration/                      # Flyway SQL 스크립트
└── logback-spring.xml                 # 로깅 설정
```

### 프로파일 그룹

`application.yml`의 `spring.profiles.group.local: profiles-local`로 그룹 정의 →
multi-document YAML의 `spring.config.activate.on-profile: "profiles-local"` 섹션에서
`spring.config.import`로 `config/datasource/*` + `config/environment/*` 로드.

| 프로파일 | 설정 파일 |
|----------|----------|
| local | datasource-local.yml + environment-local.yml |
| dev | datasource-dev.yml + environment-dev.yml |
| stg | datasource-stg.yml + environment-stg.yml |
| prd | datasource-prd.yml + environment-prd.yml |

기본 활성 프로파일: `local`

## R2DBC 설정

`R2dbcConfig.java`:
- `@EnableR2dbcAuditing` — Entity의 `@CreatedDate`, `@LastModifiedDate` 자동 처리
- `@EnableR2dbcRepositories(basePackages = "com.example.api.domain.repository")`
- `ReactiveTransactionManager` 빈 등록 (`R2dbcTransactionManager(connectionFactory)`)

### Connection Factory (R2DBC)

```yaml
spring:
  r2dbc:
    url: r2dbc:postgresql://localhost:5432/app
    username: app
    password: app
    pool:
      enabled: true
      initial-size: 5
      max-size: 20
      max-idle-time: 30m
```

### Flyway 부트스트랩 (JDBC)

R2DBC는 마이그레이션 미지원 → 기동 시 JDBC로 Flyway 실행 후 런타임은 R2DBC만 사용.

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/app
    username: app
    password: app
    driver-class-name: org.postgresql.Driver
    hikari:
      maximum-pool-size: 2          # Flyway 전용 — 최소
      minimum-idle: 1
      pool-name: FlywayBootstrapPool

  flyway:
    enabled: true
    url: jdbc:postgresql://localhost:5432/app   # 필수 — 아래 참고
    user: app
    password: ${DB_PASSWORD:app}
    baseline-on-migrate: true
    locations: classpath:db/migration
```

> R2DBC `ConnectionFactory` 빈이 있으면 Boot의 `DataSourceAutoConfiguration`이 비활성화된다.
> 따라서 Flyway는 `spring.flyway.url/user/password`로 전용 JDBC 연결을 직접 만들어야 하며,
> 의존성은 `spring-boot-starter-flyway`(Boot 4 모듈화 auto-config)가 필요하다.

## Reactive Redis 설정

`spring-boot-starter-data-redis-reactive` + Lettuce 클라이언트.

**필수 의존성**: `org.apache.commons:commons-pool2` (Lettuce 풀 활성화 시)

```yaml
spring:
  data:
    redis:
      host: localhost
      port: 6379
      timeout: 10s
      lettuce:
        pool:
          enabled: true
          max-active: 16
          max-idle: 8
          min-idle: 2
```

### Redis 키 관리

매직 스트링 금지. `RedisKeys` enum으로 키 패턴 + TTL 관리:

```java
public enum RedisKeys {
  ARTICLE_DETAIL("article:detail:%d", Duration.ofMinutes(10)),
  REFRESH_TOKEN("auth:refresh:%d", Duration.ofDays(14)),
  ;
}

// 사용
String key = RedisKeys.ARTICLE_DETAIL.format(articleId);
```

### 사용 컴포넌트

`ReactiveRedisComponent.getCacheOrDefault(key, typeRef, dataSupplier, ttl)` — Cache-Aside 패턴 + JSON 직렬화 + 장애 격리(`onErrorResume`).

## JWT 설정

`JwtProperties` (`@ConfigurationProperties("jwt")`)에 바인딩:

```yaml
jwt:
  secret: ${JWT_SECRET}              # HS256 → 32바이트 이상
  access-token-validity-ms: 3600000
  refresh-token-validity-ms: 1209600000
```

- local: `${JWT_SECRET:local-only-dummy-...}` 형태의 명백한 더미 기본값만 허용
- dev/stg/prd: 기본값 없는 `${JWT_SECRET}` — 환경변수 또는 시크릿 관리 시스템으로 주입 (`.env.example` 참조)

## Resilience4j 설정

외부 API 호출에 적용. 모든 프로파일 공통이므로 `application.yml`에 정의 (`external.api.base-url`도 동일, `EXTERNAL_API_BASE_URL`로 덮어쓰기 가능):

```yaml
resilience4j:
  circuitbreaker:
    instances:
      external-api:
        sliding-window-size: 10
        failure-rate-threshold: 50
        wait-duration-in-open-state: 10s
  retry:
    instances:
      external-api:
        max-attempts: 3
        wait-duration: 500ms
        exponential-backoff-multiplier: 2
  timelimiter:
    instances:
      external-api:
        timeout-duration: 3s
```

코드에서 합성:
```java
.transformDeferred(TimeLimiterOperator.of(timeLimiterRegistry.timeLimiter("external-api")))
.transformDeferred(RetryOperator.of(retryRegistry.retry("external-api")))
.transformDeferred(CircuitBreakerOperator.of(circuitBreakerRegistry.circuitBreaker("external-api")));
```

## WebClient 설정

`WebClientConfig.java`에서 외부 API 전용 WebClient 빈 등록:
- 커넥션 풀: `ConnectionProvider` (max-connections, max-idle-time)
- 타임아웃: connect(2s) + read(5s) + write(5s)

## Spring Security Reactive

`ReactiveSecurityConfig.java`:
- `@EnableWebFluxSecurity`
- `JwtAuthenticationWebFilter`를 `SecurityWebFiltersOrder.AUTHENTICATION` 위치에 등록
- `BCryptPasswordEncoder` 빈
- 경로별 인가:
  - 허용: `/auth/**` (POST), `/articles/**` (GET), `/notifications/sse` (GET), `/demo/**`, `/swagger-ui/**`, `/api-docs/**`, `/actuator/health`
  - 인증 필요: 알림 발행 `POST /notifications`, WebSocket `/ws/**` (연결 요청의 `Authorization` 헤더로 인증)
  - 그 외: `anyExchange().authenticated()`
- CORS: `cors.allowed-origins` 에 적힌 출처만 허용 (`CORS_ALLOWED_ORIGINS`. local 만 기본값, dev/stg/prd 는 필수)

## 정적 분석 도구

### Checkstyle

- 버전: 12.3.1
- 설정: `config/checkstyle/google-checkstyle.xml` (Google Style + 2칸 들여쓰기)
- 억제: `config/checkstyle/checkstyle-suppressions.xml`
- `ignoreFailures = false`, `maxWarnings = 0`

### PMD

- 버전: 7.21.0
- 설정: `config/pmd/custom-ruleset.xml`

### JaCoCo

- 버전: 0.8.14
- `-Pcoverage` 옵션 시에만 활성화
- 측정 제외: config, entity, dto, Application 클래스

```bash
./gradlew checkstyleMain pmdMain    # 정적 분석
./gradlew clean test -Pcoverage     # 테스트 + 커버리지
```

## 빌드 설정

- 테스트는 `-Pcoverage` 옵션 시에만 실행
- 컴파일러 옵션: `-Xlint:unchecked`, `-Xlint:deprecation`
- Maven Repository: `mavenCentral()`
- Testcontainers: Spring Boot BOM 관리 버전(2.x) 사용 — 별도 BOM import 금지

## Swagger (SpringDoc OpenAPI)

- 의존성: `springdoc-openapi-starter-webflux-ui:3.2.1`
- 활성화: local/dev/stg, 비활성화: prd
- Config 클래스: `config/OpenApiConfig.java`

상세: [openapi.md](openapi.md)

## 인프라 (Docker)

```bash
docker compose up -d    # PostgreSQL 5432 + Redis 6379 (네 보일러플레이트 공용 환경)
```

`docker-compose.yml`에서 PostgreSQL은 헬스체크(`pg_isready`)로 준비 상태 확인, Redis는 `redis-cli ping`.

## 주요 자동 설정 클래스 (Spring Boot 4 변경 사항)

Spring Boot 4에서 패키지 경로가 변경된 주요 클래스:

| 변경 전 (3.x) | 변경 후 (4.0) |
|---------------|---------------|
| `org.springframework.boot.autoconfigure.web.reactive.error.AbstractErrorWebExceptionHandler` | `org.springframework.boot.webflux.autoconfigure.error.AbstractErrorWebExceptionHandler` |
| `org.springframework.boot.web.reactive.error.ErrorAttributes` | `org.springframework.boot.webflux.error.ErrorAttributes` |
| `org.springframework.boot.autoconfigure.security.reactive.ReactiveSecurityAutoConfiguration` | `org.springframework.boot.security.autoconfigure.web.reactive.ReactiveWebSecurityAutoConfiguration` |
| `com.fasterxml.jackson.*` | `tools.jackson.*` (Jackson 3) |
| `com.fasterxml.jackson.core.JsonProcessingException` | `tools.jackson.core.JacksonException` |
| `@MockBean` | `@MockitoBean` (`org.springframework.test.context.bean.override.mockito`) |
