# 프로젝트 개요

Spring Boot 4 + WebFlux + R2DBC 기반 반응형 백엔드 보일러플레이트.
`springboot-boilerplate`(MVC 버전)와 짝을 이루며, 동일한 코드 컨벤션·정적 분석을 유지하면서 논블로킹 I/O로 재구성한다.

- **Java 17** / **Spring Boot 4.0.2** / **Gradle 9.3**
- **Spring WebFlux** + **R2DBC (PostgreSQL)** + **Reactive Redis**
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

- `config/datasource/datasource-{profile}.yml`: R2DBC + JDBC(Flyway 부트스트랩) + Redis
- `config/environment/environment-{profile}.yml`: SpringDoc + JWT + 로깅

## 아키텍처

### 4계층 구조 (반응형)

```
Controller (Mono/Flux) → Service (@Transactional) → Repository (ReactiveCrudRepository) → R2DBC → PostgreSQL
```

### 패키지 구조

```
com.example.api/
├── ApiApplication.java
├── common/
│   ├── advice/GlobalErrorWebExceptionHandler.java   # AbstractErrorWebExceptionHandler 기반
│   ├── constants/Constants.java                     # CTX_KEY_* (Reactor Context 키)
│   ├── exception/ApiException.java
│   ├── response/{BaseResponse, ErrorResponse}.java
│   └── type/ApiStatus.java
├── config/
│   ├── R2dbcConfig.java                             # ReactiveTransactionManager 등록
│   ├── ReactiveSecurityConfig.java                  # SecurityWebFilterChain
│   └── OpenApiConfig.java                           # GroupedOpenApi
├── domain/
│   ├── entity/                                      # @Table (Spring Data R2DBC)
│   └── repository/                                  # ReactiveCrudRepository 인터페이스
└── {패키지}/                                          # 기능 패키지 (article 참조)
    ├── controller/                                  # @RestController 또는 RouterFunction
    ├── service/                                     # Mono/Flux 반환
    └── dto/                                         # inner static class 패턴
```

### MVC 버전과의 차이점

| 항목 | springboot-boilerplate (MVC) | spring-webflux-boilerplate (WebFlux) |
|------|-----------------------------|--------------------------------------|
| 웹 스택 | Spring MVC + Tomcat | Spring WebFlux + Netty |
| DB 접근 | JPA + QueryDSL + MyBatis | Spring Data R2DBC |
| 반환 타입 | DTO 직접 | Mono\<DTO\> / Flux\<DTO\> |
| 예외 처리 | @RestControllerAdvice | AbstractErrorWebExceptionHandler |
| 트랜잭션 | @Transactional (JPA) | @Transactional (R2dbcTransactionManager) |
| 비동기 | @Async | Reactor 합성 연산자 |
| 인증 컨텍스트 | SecurityContextHolder (ThreadLocal) | ReactiveSecurityContextHolder (Reactor Context) |

## 코드 작성 규칙

### 필수 준수 사항

1. **Google Checkstyle** (2칸 들여쓰기) 준수
2. **PMD 규칙** 준수
3. 조회 메서드: `@Transactional(readOnly = true)`
4. 변경 메서드: `@Transactional` (R2DBC 트랜잭션)
5. 컨트롤러 응답: `Mono<BaseResponse<T>>` 또는 `Flux<T>`
6. 예외: `throw new ApiException(HttpStatus.NOT_FOUND, ApiStatus.NOT_FOUND)` 패턴 그대로
7. Entity는 `domain/entity/`에, R2DBC Repository는 `domain/repository/`에 배치
8. `System.out.println` 금지 — `@Slf4j` + `log.*` 사용

### 반응형 패턴 핵심 규칙

1. **블로킹 호출 금지** — `Thread.sleep`, JDBC, 동기 HTTP 클라이언트 등 금지
2. **불가피한 블로킹은 격리** — `publishOn(Schedulers.boundedElastic())`로 워커 스레드 분리
3. **Mono.fromCallable + subscribeOn** — 블로킹 라이브러리 호출 시 패턴
4. **flatMap vs map** — 다른 Publisher를 합성할 때만 flatMap
5. **subscribeOn vs publishOn** — subscribeOn은 source 쪽, publishOn은 downstream 쪽 스케줄러 변경
6. **컨텍스트 전파** — ThreadLocal 대신 `contextWrite` / `Reactor Context`
7. **에러 처리** — `onErrorResume`, `onErrorReturn`, `onErrorMap` 사용 (try-catch 미적용)
8. **부수효과** — `doOnNext`, `doOnError`, `doOnSuccess`로 명시적 표현

### DTO 패턴

기존과 동일하게 outer class 내 static inner class로 정의.

- 단건 조회: `XxxRequest` (id 필드만)
- 목록 조회: `XxxListRequest` (검색·필터)
- 생성: `InsertXxxRequest`
- 수정: `UpdateXxxRequest`
- 응답: `XxxResponse` + `from(Entity)` 정적 팩토리

Controller·Service 내부에서 `.builder()...build()` 직접 사용 금지. `of(...)` / `from(...)` 정적 팩토리 메서드 사용.

### 네이밍 규칙

기존 springboot-boilerplate와 동일:
- Controller/Service: `getXXX`(단건), `getXXXList`(목록), `insertXXX`, `updateXXX`, `deleteXXX`
- Repository: `findActiveById`, `findAllActive`, `findAllActiveByXxx` 등 Spring Data 컨벤션

## 새 패키지 추가 순서

1. `domain/entity/{Entity}.java` — `@Table`, `@Id`, `@Column`, `@CreatedDate`, `@LastModifiedDate`
2. `domain/repository/{Entity}Repository.java` — `extends ReactiveCrudRepository<Entity, Long>` + `@Query`
3. `{패키지}/dto/{패키지}Dto.java` — inner static class 패턴
4. `{패키지}/service/{패키지}Service.java` — `Mono`/`Flux` 반환, `@Transactional`
5. `{패키지}/controller/{패키지}ControllerDocs.java` — Swagger 어노테이션
6. `{패키지}/controller/{패키지}Controller.java` — `@RestController`, `implements XxxControllerDocs`
7. `config/OpenApiConfig.java` — `GroupedOpenApi` 빈 추가
8. `db/migration/V{n}__{name}.sql` — Flyway 마이그레이션

## 정적 분석

빌드 전 / PR 전 반드시 통과:

```bash
./gradlew checkstyleMain pmdMain
```

- Checkstyle: Google Style + 2칸 들여쓰기 + Javadoc 필수
- PMD: 커스텀 규칙셋 + `ClassWithOnlyPrivateConstructorsShouldBeFinal` 등

## 자동화 도구

추후 다음 항목을 추가:
- `/check` 스킬 (Checkstyle + PMD)
- `/crud` 커맨드 (반응형 CRUD 패키지 자동 생성)
- `/review` 커맨드 (코드 리뷰)

## 참고

상세 ADR은 Phase 4에서 작성 예정 (`docs/adr/`):
- 001: 언제 WebFlux를 쓰고 언제 쓰지 않는가
- 002: R2DBC vs JPA — 트레이드오프
- 003: SSE vs WebSocket — 선택 근거
- 004: Reactor Context vs ThreadLocal
- 005: Sinks.Many vs Redis Pub/Sub vs Kafka
