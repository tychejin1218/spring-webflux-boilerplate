# 테스트 가이드

## 테스트 전략

본 보일러플레이트의 테스트는 **속도 우선**으로 계층마다 적절한 도구를 사용한다.

| 계층 | 도구 | 특징 |
|------|------|------|
| 서비스·유틸 | Mockito + StepVerifier | Spring 컨텍스트 없음 → 가장 빠름 |
| 컨트롤러 | `WebTestClient.bindToController` | Spring 컨텍스트 없음 → 빠름 |
| Repository | `@SpringBootTest` + Testcontainers | 실제 PostgreSQL 사용 → 느리지만 진실 |

> **`@WebFluxTest`·`@DataR2dbcTest` 슬라이스 어노테이션은 Spring Boot 4에서 사용하지 않는다** (별도 모듈로 분리됨). 대신 위 패턴 사용.

## 의존성

```gradle
testImplementation 'org.springframework.boot:spring-boot-starter-test'
testImplementation 'io.projectreactor:reactor-test'              // StepVerifier
testImplementation 'org.springframework.security:spring-security-test'
testImplementation 'org.testcontainers:junit-jupiter'
testImplementation 'org.testcontainers:postgresql'
testImplementation 'org.testcontainers:r2dbc'
```

Testcontainers BOM: `org.testcontainers:testcontainers-bom:1.21.3`

## 1. 서비스 단위 테스트 (Mockito + StepVerifier)

**위치**: `src/test/java/com/example/api/{패키지}/service/{Xxx}ServiceTest.java`

```java
@ExtendWith(MockitoExtension.class)
class ArticleServiceTest {

  @Mock
  private ArticleRepository articleRepository;

  @InjectMocks
  private ArticleService articleService;

  @Test
  @DisplayName("getArticle — 존재하는 ID는 ArticleResponse를 반환한다")
  void getArticle_returns_response_when_found() {
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.just(sampleArticle()));

    StepVerifier.create(articleService.getArticle(1L))
        .expectNextMatches(response -> "제목".equals(response.getTitle()))
        .verifyComplete();
  }

  @Test
  @DisplayName("getArticle — 미존재 ID는 NOT_FOUND 예외를 던진다")
  void getArticle_throws_not_found() {
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.empty());

    StepVerifier.create(articleService.getArticle(1L))
        .expectErrorSatisfies(error -> {
          ApiException ex = (ApiException) error;
          assertEquals(ApiStatus.NOT_FOUND, ex.getApiStatus());
        })
        .verify();
  }
}
```

### Reactor Context를 사용하는 서비스 테스트

```java
@Test
@DisplayName("insertArticle — Context의 userId를 작성자로 기록한다")
void insertArticle_uses_userId_from_context() {
  when(articleRepository.save(any(Article.class)))
      .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

  Mono<ArticleDto.ArticleResponse> mono = articleService
      .insertArticle(insertRequest())
      .contextWrite(ContextHolder.withUserId(99L));  // ← Context 주입

  StepVerifier.create(mono)
      .expectNextMatches(response -> response.getAuthorId() == 99L)
      .verifyComplete();
}
```

## 2. 컨트롤러 테스트 (WebTestClient.bindToController)

**위치**: `src/test/java/com/example/api/{패키지}/controller/{Xxx}ControllerTest.java`

```java
class ArticleControllerTest {

  private ArticleService articleService;
  private WebTestClient webTestClient;

  @BeforeEach
  void setUp() {
    articleService = mock(ArticleService.class);
    webTestClient = WebTestClient
        .bindToController(new ArticleController(articleService))
        .build();
  }

  @Test
  @DisplayName("GET /articles/{id} — 정상 조회")
  void getArticle_returns_ok() {
    when(articleService.getArticle(anyLong())).thenReturn(Mono.just(sampleResponse()));

    webTestClient.get().uri("/articles/1")
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.statusCode").isEqualTo("200")
        .jsonPath("$.data.title").isEqualTo("제목");
  }

  @Test
  @DisplayName("POST /articles — 본문 누락 시 400")
  void insertArticle_returns_400_when_validation_fails() {
    webTestClient.post().uri("/articles")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue("{\"title\":\"제목\"}")  // content 누락
        .exchange()
        .expectStatus().isBadRequest();
  }
}
```

### Spring 컨텍스트 기반 컨트롤러 테스트 (필요 시만)

JWT 인증 통과까지 검증해야 한다면:

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class ArticleControllerIntegrationTest {

  @Autowired
  private WebTestClient webTestClient;
}
```

## 3. Repository 통합 테스트 (Testcontainers)

**위치**: `src/test/java/com/example/api/domain/repository/{Xxx}RepositoryTest.java`

```java
@Testcontainers
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
        "spring.flyway.enabled=false",
        "spring.autoconfigure.exclude="
            + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
            + "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration",
        "jwt.secret=test-secret-key-must-be-at-least-32-bytes-long-for-hs256",
        "jwt.access-token-validity-ms=60000",
        "jwt.refresh-token-validity-ms=600000",
        "external.api.base-url=http://localhost:0"
    })
class ArticleRepositoryTest {

  @Container
  static PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15-alpine")
      .withDatabaseName("app").withUsername("app").withPassword("app");

  @DynamicPropertySource
  static void registerProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.r2dbc.url", () -> String.format(
        "r2dbc:postgresql://%s:%d/%s",
        POSTGRES.getHost(),
        POSTGRES.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT),
        POSTGRES.getDatabaseName()));
    registry.add("spring.r2dbc.username", POSTGRES::getUsername);
    registry.add("spring.r2dbc.password", POSTGRES::getPassword);
  }

  @Configuration
  static class SchemaConfig {
    @Bean
    ConnectionFactoryInitializer initializer(ConnectionFactory connectionFactory) {
      ConnectionFactoryInitializer initializer = new ConnectionFactoryInitializer();
      initializer.setConnectionFactory(connectionFactory);
      ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
      populator.addScript(new ClassPathResource("db/migration/V1__create_article.sql"));
      initializer.setDatabasePopulator(populator);
      return initializer;
    }
  }

  @Autowired
  private ArticleRepository articleRepository;

  @Test
  @DisplayName("save 후 findActiveById로 조회 가능하다")
  void save_then_findActiveById() {
    StepVerifier.create(articleRepository.save(Article.of("제목", "본문", 1L))
            .flatMap(saved -> articleRepository.findActiveById(saved.getId())))
        .expectNextMatches(found -> "제목".equals(found.getTitle()))
        .verifyComplete();
  }
}
```

### Testcontainers 사용 시 주의

- Docker가 로컬에서 동작 중이어야 함
- 첫 실행 시 PostgreSQL 이미지 다운로드 (수 분 소요 가능)
- 이미지 태그는 docker-compose.yml과 일치시킬 것 (`postgres:15-alpine`)
- `spring.flyway.enabled=false`로 Flyway 비활성화 후 `ConnectionFactoryInitializer`로 스키마 직접 적용

## StepVerifier 주요 메서드

| 메서드 | 용도 |
|--------|------|
| `expectNext(value)` | 다음 emit 값 정확히 일치 |
| `expectNextMatches(predicate)` | 다음 값이 조건 만족 |
| `expectNextCount(n)` | n개의 값 emit 확인 |
| `expectError(class)` | 특정 예외 타입 발생 |
| `expectErrorSatisfies(consumer)` | 예외 객체 상세 검증 |
| `verifyComplete()` | 정상 완료 확인 |
| `verify()` | 검증 시작 (verifyComplete 없이) |
| `expectSubscription()` | 구독 신호 확인 |
| `thenAwait(duration)` | 가상 시간 진행 (VirtualTimeScheduler 사용 시) |

## 가상 시간 (VirtualTimeScheduler)

`Flux.interval`, `delay` 등 시간 의존 코드 테스트:

```java
StepVerifier.withVirtualTime(() ->
    Flux.interval(Duration.ofSeconds(1)).take(3))
    .thenAwait(Duration.ofSeconds(3))
    .expectNextCount(3)
    .verifyComplete();
```

## 테스트 공통 규칙

- 테스트 메서드명: 영문 (Java 식별자)
- `@DisplayName`: 한국어로 상세 설명
- import 경로: `com.example.api.*`
- assertion: AssertJ(`assertThat`) + StepVerifier 조합
- 한 테스트 = 한 검증 포인트 (가능하면)

## 실행

```bash
./gradlew clean test -Pcoverage       # 전체 테스트 + JaCoCo 리포트
./gradlew test --tests ArticleServiceTest -Pcoverage   # 특정 클래스만
```

기본은 `-Pcoverage` 옵션 시에만 실행되도록 설정되어 있다 (build.gradle 참조).

## 관련 문서

- [반응형 패턴](reactive-patterns.md)
- [데이터 접근](data-access.md)
