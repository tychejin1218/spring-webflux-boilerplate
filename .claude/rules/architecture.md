---
paths:
  - "src/main/java/**/*.java"
---
# 아키텍처 & 패키지 구조

## 계층 구조 (4-tier Reactive Layered Architecture)

```
Controller (Mono/Flux) → Service (@Transactional) → Repository (ReactiveCrudRepository) → R2DBC → PostgreSQL
(Presentation)            (Business)                (Persistence)                          (Data)
```

모든 계층은 `Mono` 또는 `Flux`를 반환한다. **블로킹 호출은 금지**이며, 불가피한 경우 `subscribeOn(SchedulerProvider.boundedElastic())`로 격리한다.

## 패키지 구조

```
com.example.api/
├── ApiApplication.java         # Spring Boot 진입점 (@ConfigurationPropertiesScan)
│
├── common/                          # 공통 패키지
│   ├── advice/
│   │   ├── GlobalErrorWebExceptionHandler.java   # AbstractErrorWebExceptionHandler 기반 반응형 전역 예외 처리
│   │   └── SecurityExceptionHandler.java         # Security 인증(401)·인가(403) 실패를 ErrorResponse JSON 으로 응답
│   ├── component/
│   │   └── ReactiveRedisComponent.java           # Reactive Redis 조회·저장·삭제 (Cache-Aside + 장애 격리)
│   ├── constants/Constants.java                  # CTX_KEY_TRACE_ID, CTX_KEY_USER_ID
│   ├── exception/ApiException.java               # HttpStatus + ApiStatus 보유
│   ├── filter/TraceIdWebFilter.java              # 모든 요청의 Reactor Context 에 traceId 주입
│   ├── reactive/
│   │   ├── ContextHolder.java                    # Reactor Context 유틸 (traceId/userId 주입·조회)
│   │   └── SchedulerProvider.java                # boundedElastic/parallel 스케줄러 가이드
│   ├── response/
│   │   ├── BaseResponse.java                     # 성공 응답 래퍼 (statusCode, message, data)
│   │   └── ErrorResponse.java                    # 에러 응답 래퍼
│   └── type/
│       ├── ApiStatus.java                        # 응답 코드 enum
│       └── RedisKeys.java                        # Redis 키 패턴 + TTL
│
├── config/                          # 설정 (config 파일은 환경 종속, 코드는 가능한 한 환경 독립)
│   ├── R2dbcConfig.java                          # ReactiveTransactionManager + R2dbcAuditing + ReactiveAuditorAware
│   ├── ReactiveSecurityConfig.java               # SecurityWebFilterChain + JWT 필터 주입 + BCryptPasswordEncoder
│   ├── OpenApiConfig.java                        # GroupedOpenApi 빈 등록
│   ├── WebClientConfig.java                      # 외부 API용 WebClient (커넥션 풀 + 타임아웃)
│   └── WebSocketConfig.java                      # SimpleUrlHandlerMapping에 WebSocketHandler 매핑
│
├── auth/                            # 인증 패키지
│   ├── controller/{AuthController, AuthControllerDocs}.java
│   ├── service/AuthService.java                  # 회원가입·로그인 → 토큰 발급
│   ├── dto/AuthDto.java                          # RegisterRequest, LoginRequest, TokenResponse
│   └── jwt/
│       ├── JwtProperties.java                    # @ConfigurationProperties("jwt")
│       ├── JwtProvider.java                      # jjwt 0.13.0 기반 토큰 발급·검증
│       └── JwtAuthenticationWebFilter.java       # Bearer 토큰 → ReactiveSecurityContext 주입
│
├── domain/                          # 도메인 (Entity + Reactive Repository)
│   ├── entity/
│   │   ├── Article.java                          # @Table (Spring Data R2DBC)
│   │   └── Member.java
│   └── repository/                               # ReactiveCrudRepository 인터페이스
│       ├── ArticleRepository.java
│       └── MemberRepository.java
│
├── article/                         # 어노테이션 라우팅 예제
│   ├── controller/{ArticleController, ArticleControllerDocs}.java
│   ├── service/ArticleService.java               # @Transactional + ContextHolder 사용
│   └── dto/ArticleDto.java                       # inner static class 패턴
│
├── notification/                    # 함수형 라우팅 + SSE/WebSocket 예제
│   ├── router/NotificationRouter.java            # RouterFunction 등록
│   ├── handler/
│   │   ├── NotificationHandler.java              # POST + SSE
│   │   └── NotificationWebSocketHandler.java     # 양방향 (Mono.zip)
│   ├── service/NotificationService.java          # Sinks.Many + Redis Pub/Sub 통합
│   └── dto/NotificationDto.java
│
├── external/                        # WebClient + Resilience4j 예제
│   ├── client/ExternalApiClient.java             # 합성: CircuitBreaker + Retry + TimeLimiter
│   ├── controller/ExternalController.java
│   └── dto/ExternalPostDto.java
│
└── demo/                            # 학습용 데모
    └── controller/BackpressureDemoController.java  # Buffer/Drop/Latest/Error 전략 비교
```

## 새 기능 패키지 추가 시

`article` (어노테이션) 또는 `notification` (함수형) 패키지를 참조하여 아래 구조로 생성:

```
com.example.api.{패키지명}/
├── controller/{패키지명}Controller.java + {패키지명}ControllerDocs.java
├── service/{패키지명}Service.java
└── dto/{패키지명}Dto.java
```

Entity와 Repository는 도메인 공통이므로 위치가 다르다:
- Entity: `domain/entity/{Entity}.java`
- Reactive Repository: `domain/repository/{Entity}Repository.java`

## 주요 디자인 패턴

| 패턴 | 적용 위치 |
|------|----------|
| 반응형 트랜잭션 | `R2dbcConfig` + `@Transactional` |
| DTO 패턴 | API 계약과 도메인 모델 분리 (inner static class) |
| Repository 패턴 | ReactiveCrudRepository + `@Query` |
| 전역 예외 처리 | `AbstractErrorWebExceptionHandler` 상속 |
| Enum 기반 상태 코드 | `ApiStatus` 타입 안전 상태 관리 |
| Cache-Aside (Reactive) | `ReactiveRedisComponent.getCacheOrDefault()` |
| Sinks.Many + Redis Pub/Sub | `NotificationService` 단일/다중 인스턴스 통합 브로드캐스트 |
| 정적 팩토리 | `Article.of(...)`, `ArticleResponse.from(entity)` |
| Reactor Context 전파 | `ContextHolder.withUserId() / requireUserId()` |
| 회복탄력성 합성 | `CircuitBreakerOperator → RetryOperator → TimeLimiterOperator` 명시적 순서 |

## MVC 보일러플레이트와의 차이점

| 항목 | springboot-boilerplate (MVC) | spring-webflux-boilerplate (WebFlux) |
|------|-----------------------------|--------------------------------------|
| 웹 스택 | Spring MVC + Tomcat | Spring WebFlux + Netty |
| DB 접근 | JPA + QueryDSL + MyBatis | Spring Data R2DBC |
| 변경 감지 | Dirty Checking 자동 | 미지원 — `save()` 명시 |
| 반환 타입 | DTO 직접 | `Mono<DTO>` / `Flux<DTO>` |
| 예외 처리 | `@RestControllerAdvice` | `AbstractErrorWebExceptionHandler` |
| 트랜잭션 | `JpaTransactionManager` | `R2dbcTransactionManager` |
| 인증 컨텍스트 | `SecurityContextHolder` (ThreadLocal) | `ReactiveSecurityContextHolder` (Reactor Context) |
| 컨텍스트 전파 | MDC (ThreadLocal) | `Reactor Context` + `ContextHolder` (로그의 traceId 만 MDC 로 자동 전파) |
| Redis | `RedisTemplate` | `ReactiveRedisTemplate` |
| 외부 API | `RestTemplate` | `WebClient` + `Resilience4j` Reactor 데코레이터 |
| 테스트 | `@WebMvcTest` + `MockMvc` | `WebTestClient.bindToController` + `StepVerifier` |

## 클래스 Javadoc

모든 주요 클래스에 Javadoc 작성 필수. 스타일은 [주석 가이드](commenting.md) 참조.
