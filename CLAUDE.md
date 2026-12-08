# 프로젝트 개요

Spring Boot 4 + WebFlux + R2DBC 기반 반응형 백엔드 보일러플레이트.
MVC + JPA 기반 `springboot-boilerplate` 의 반응형 버전으로, WebFlux 와 R2DBC 로 논블로킹 I/O 를 구성한다.

- **Java 25** / **Spring Boot 4.2.0** / **Gradle 9.3**
- **Spring WebFlux** + **Spring Data R2DBC (PostgreSQL 15)** + **Reactive Redis**
- **Spring Security Reactive** + **Resilience4j** + **SpringDoc OpenAPI WebFlux**
- **Checkstyle 12.3.1** + **PMD 7.21.0** + **JaCoCo 0.8.14**

## 빌드 & 실행

```bash
docker compose up -d                # 인프라 기동 (PostgreSQL 15432, Redis 16380)
./gradlew bootRun                   # 앱 실행 (포트 9092, context-path /api)
./gradlew build -x test             # 빌드
./gradlew checkstyleMain pmdMain    # 정적 분석
./gradlew clean test -Pcoverage     # 테스트 + 커버리지
```

## 프로파일

`local` (기본) | `dev` | `stg` | `prd`

- `config/datasource/datasource-{profile}.yml` — R2DBC + Flyway 부트스트랩 JDBC + Redis
- `config/environment/environment-{profile}.yml` — SpringDoc + JWT + 로깅 (Resilience4j·외부 API URL은 `application.yml` 공통)

상세: [configuration.md](.claude/rules/configuration.md)

## 4계층 반응형 아키텍처

```
Controller (Mono/Flux) → Service (@Transactional) → Repository (ReactiveCrudRepository) → R2DBC → PostgreSQL
```

상세 패키지 구조: [architecture.md](.claude/rules/architecture.md)

## MVC 보일러플레이트와의 차이점

| 항목 | springboot-boilerplate (MVC) | spring-webflux-boilerplate (WebFlux) |
|------|-----------------------------|--------------------------------------|
| 웹 스택 | Spring MVC + Tomcat | Spring WebFlux + Netty |
| DB 접근 | JPA + QueryDSL + MyBatis | Spring Data R2DBC |
| 반환 타입 | DTO 직접 | `Mono<DTO>` / `Flux<DTO>` |
| 예외 처리 | `@RestControllerAdvice` | `AbstractErrorWebExceptionHandler` |
| 트랜잭션 | `JpaTransactionManager` | `R2dbcTransactionManager` |
| 인증 컨텍스트 | `SecurityContextHolder` (ThreadLocal) | `ReactiveSecurityContextHolder` (Reactor Context) |
| 컨텍스트 전파 | MDC (ThreadLocal) | `Reactor Context` + `ContextHolder` |
| Redis | `RedisTemplate` | `ReactiveRedisTemplate` |
| 외부 API | `RestTemplate` | `WebClient` + `Resilience4j` Reactor 데코레이터 |
| 테스트 | `@WebMvcTest` + `MockMvc` | `WebTestClient.bindToController` + `StepVerifier` |

## 코드 작성 규칙

### 필수 준수 사항

1. **Google Checkstyle** (2칸 들여쓰기) 준수
2. **PMD 규칙** 준수
3. 조회 메서드: `@Transactional(readOnly = true)`
4. 변경 메서드: `@Transactional` (R2DBC 트랜잭션)
5. 컨트롤러 응답: `Mono<BaseResponse<T>>` 또는 `Flux<T>`
6. 예외: `throw new ApiException(HttpStatus.NOT_FOUND, ApiStatus.NOT_FOUND)` 패턴
7. Entity는 `domain/entity/`에, R2DBC Repository는 `domain/repository/`에 배치
8. `System.out.println` 금지 — `@Slf4j` + `log.*` 사용
9. **Jackson 3.x** — `tools.jackson.*` 패키지 사용 (Spring Boot 4)

### 반응형 패턴 핵심 규칙

1. **블로킹 호출 금지** — `Thread.sleep`, JDBC, 동기 HTTP 클라이언트 등
2. **불가피한 블로킹은 격리** — `publishOn(SchedulerProvider.boundedElastic())`
3. **flatMap vs map** — 다른 Publisher 합성에만 flatMap
4. **subscribeOn vs publishOn** — source 쪽 vs downstream
5. **컨텍스트 전파** — ThreadLocal 금지, `ContextHolder` 사용
6. **에러 처리** — try-catch 대신 `onErrorResume`, `onErrorReturn`, `onErrorMap`
7. **부수효과** — `doOnNext`, `doOnError`, `doOnSuccess`, `doFinally`
8. **변경 감지 없음** — R2DBC는 수정 후 명시적 `repository.save(entity)` 호출

상세: [reactive-patterns.md](.claude/rules/reactive-patterns.md), [data-access.md](.claude/rules/data-access.md)

## 새 패키지 추가 순서

요약:
1. `domain/entity/{Entity}.java`
2. `db/migration/V{n}__{name}.sql` (Flyway)
3. `domain/repository/{Entity}Repository.java`
4. `{패키지}/dto/{패키지}Dto.java`
5. `{패키지}/service/{패키지}Service.java`
6. `{패키지}/controller/{패키지}ControllerDocs.java`
7. `{패키지}/controller/{패키지}Controller.java`
8. `config/OpenApiConfig.java`에 GroupedOpenApi 빈 추가
9. (필요 시) `ReactiveSecurityConfig`에 허용 경로 추가
10. 테스트 작성

상세 가이드 + 체크리스트: [package.md](.claude/rules/package.md)

## Claude Code 자동화 도구

### 커맨드 (`/xxx`) — 명시적 호출

| 커맨드 | 에이전트 | 역할 |
|--------|---------|------|
| `/crud <Entity 파일>` | `crud-generator` | Repository·DTO·Service·Controller·Test 일괄 생성 (R2DBC) |
| `/review <파일명>` | `code-reviewer` | 버그·성능·보안·반응형 함정·컨벤션 리뷰 |
| `/perf <파일명>` | `performance-inspector` | 블로킹 호출·R2DBC 비효율·캐시·회복탄력성·백프레셔 검사 |
| `/refactor <파일명>` | — | 리팩토링 (분석 → 계획 승인 → 실행) |
| `/api-doc <파일명>` | — | Swagger ControllerDocs 인터페이스 자동 생성 (Mono/Flux 반환) |
| `/explain <파일명>` | — | 코드 흐름·로직 설명 |
| `/commit` | — | 변경사항 정리 후 컨벤션에 맞춘 커밋 메시지 작성 |

### 스킬 (`/xxx`) — 명시적 호출

| 스킬 | 역할 |
|------|------|
| `/check [파일명]` | Google Style 포맷 정렬 + Checkstyle/PMD 정적 분석 |
| `/test <파일명>` | 테스트 코드 생성 (StepVerifier·WebTestClient·Testcontainers) |
| `/cleanup <파일명>` | import 정리 + 임시 코드 제거 |

### 에이전트 — 대화 맥락에 따라 자동 호출

| 에이전트 | 자동 호출 트리거 |
|---------|---------------|
| `debugger` | 에러 메시지·스택 트레이스 공유 시 |
| `reactive-specialist` | 복잡한 Mono/Flux 합성·Sinks·백프레셔 설계 요청 시 |
| `schema-designer` | 새 테이블 설계·Entity 생성 요청 시 |

상세는 `.claude/agents/`, `.claude/skills/`, `.claude/commands/` 디렉토리 참조.

## 상세 규칙 (`.claude/rules/`)

| 룰 | 내용 |
|------|------|
| [architecture.md](.claude/rules/architecture.md) | 4계층 구조 + 패키지 구성 + 디자인 패턴 |
| [package.md](.claude/rules/package.md) | 새 패키지 추가 단계별 가이드 + 체크리스트 |
| [naming-conventions.md](.claude/rules/naming-conventions.md) | 파일·메서드·DTO·API URL 네이밍 |
| [data-access.md](.claude/rules/data-access.md) | R2DBC Entity·Repository·트랜잭션 패턴 |
| [reactive-patterns.md](.claude/rules/reactive-patterns.md) | 블로킹 격리·Schedulers·Context·백프레셔·Sinks |
| [configuration.md](.claude/rules/configuration.md) | 프로파일·설정 파일 구조·Spring Boot 4 패키지 변경 |
| [api-response.md](.claude/rules/api-response.md) | BaseResponse·ApiException·ApiStatus 사용 |
| [openapi.md](.claude/rules/openapi.md) | SpringDoc WebFlux 설정·ControllerDocs 패턴 |
| [db-conventions.md](.claude/rules/db-conventions.md) | PostgreSQL 컨벤션·DDL 작성·MySQL과의 차이 |
| [datetime.md](.claude/rules/datetime.md) | UTC/KST 변환·ZonedDateTime 패턴 |
| [commenting.md](.claude/rules/commenting.md) | Javadoc·인라인 주석 작성 가이드 |
| [testing.md](.claude/rules/testing.md) | StepVerifier·WebTestClient·Testcontainers |

## 의사결정 기록 (ADR)

상세 트레이드오프와 배경:

- [001 — 언제 WebFlux를 쓰고 언제 쓰지 않는가](docs/adr/001-when-to-use-webflux.md)
- [002 — R2DBC vs JPA 선택](docs/adr/002-r2dbc-vs-jpa.md)
- [003 — SSE vs WebSocket vs Long Polling](docs/adr/003-sse-vs-websocket.md)
- [004 — 컨텍스트 전파 (Reactor Context vs ThreadLocal)](docs/adr/004-context-propagation.md)
- [005 — Sinks vs Redis Pub/Sub vs Kafka](docs/adr/005-sinks-vs-redis-pubsub-vs-kafka.md)

## 부하 테스트

k6 시나리오와 측정 방법: [docs/benchmarks/](docs/benchmarks/README.md) (측정 결과는 아직 없음. 측정하지 않은 수치나 표를 문서에 넣지 않는다)

## 정적 분석

빌드 전 / PR 전 반드시 통과:

```bash
./gradlew checkstyleMain pmdMain
```

- Checkstyle: Google Style + 2칸 들여쓰기 + Javadoc 필수
- PMD: 커스텀 규칙셋 (`config/pmd/custom-ruleset.xml`)

## 트러블슈팅

- **`Failed to determine a suitable R2DBC Connection URL`** → 프로파일 그룹의 `spring.config.import` 누락. application.yml의 multi-document YAML 구조 확인
- **`ClassNotFoundException: org.apache.commons.pool2.impl.GenericObjectPoolConfig`** → `lettuce.pool.enabled: true` 사용 시 `commons-pool2` 의존성 필요
- **`ObjectMapper bean not found`** → Spring Boot 4는 Jackson 3.x 사용 → `tools.jackson.*` 패키지로 import 변경
- **`Could not find org.testcontainers:*`** → Testcontainers 2.x는 아티팩트명이 `testcontainers-*`로 변경됨(예: `testcontainers-postgresql`). 버전은 Spring Boot BOM이 관리하므로 별도 BOM import 금지
- **Flyway 마이그레이션이 실행되지 않음** → Boot 4는 auto-config 모듈화 → `flyway-core` 대신 `spring-boot-starter-flyway` 필요
- **Postgres 이미지 풀 멈춤** → `mirror.gcr.io` 등 Docker Hub 미러 등록 또는 핫스팟 전환
