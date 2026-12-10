---
name: test
description: 지정된 클래스의 JUnit 5 + StepVerifier/WebTestClient 테스트 코드를 생성합니다. Service(Mock), Controller, Repository(Testcontainers) 중 적합한 유형을 선택합니다.
argument-hint: "<클래스명>"
disable-model-invocation: true
---

# 테스트 코드 생성 (WebFlux)

지정된 클래스에 대한 반응형 테스트 코드를 작성해주세요.

## 사전 준비

시작 전 반드시 아래를 읽으세요:
- `.claude/rules/testing.md` — 테스트 전체 가이드
- `.claude/rules/reactive-patterns.md` — Reactor 패턴
- `src/test/java/com/example/api/article/` — 기존 article 패키지 테스트 참조
- 대상 클래스 소스 코드 전체 + 직접 의존하는 클래스 읽기

## 테스트 유형 선택

대상 클래스 성격에 따라 적합한 유형을 선택하세요:

| 대상 | 테스트 유형 | 주요 도구 |
|------|-----------|----------|
| Service (비즈니스 로직) | **Mock 단위 테스트** | `@ExtendWith(MockitoExtension.class)` + StepVerifier |
| Controller | **WebTestClient 단위 테스트** | `WebTestClient.bindToController(...)` (Spring 컨텍스트 없음) |
| Repository | **Testcontainers 통합 테스트** | `@DataR2dbcTest` + `@ServiceConnection PostgreSQLContainer` + StepVerifier |
| 반응형 유틸 (ContextHolder 등) | **순수 단위 테스트** | StepVerifier 단독 |

> 컨트롤러는 `@WebFluxTest` 대신 `WebTestClient.bindToController` 를 쓴다. Repository 는 `@DataR2dbcTest` 슬라이스(`spring-boot-starter-data-r2dbc-test`)를 쓴다.

## 필수 준수 규칙

### 공통
- 메서드명: `{대상메서드}_{시나리오}` (영문, 예: `getArticle_returns_response`, `getArticle_throws_not_found`)
- `@DisplayName`: 한국어로 상세 설명
- 정상 + 예외 + 엣지 케이스 모두 포함
- StepVerifier로 비동기 검증 — `verify()` 또는 `verifyComplete()` 호출 누락 금지

### Service Mock 단위 테스트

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
        .expectNextMatches(response -> /* 조건 */)
        .verifyComplete();
  }

  @Test
  @DisplayName("getArticle — 미존재 ID는 NOT_FOUND 예외를 던진다")
  void getArticle_throws_not_found() {
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.empty());

    StepVerifier.create(articleService.getArticle(1L))
        .expectErrorSatisfies(error -> {
          ApiException ex = (ApiException) error;
          assertEquals(ApiStatus.RESOURCE_NOT_FOUND, ex.getApiStatus());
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
      .insertArticle(request)
      .contextWrite(ContextHolder.withUserId(99L));  // Context 주입

  StepVerifier.create(mono)
      .expectNextMatches(r -> r.getAuthorId() == 99L)
      .verifyComplete();
}
```

### Controller 테스트 (WebTestClient.bindToController)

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
    when(articleService.getArticle(anyLong())).thenReturn(Mono.just(response));

    webTestClient.get().uri("/articles/1")
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.statusCode").isEqualTo("OK")
        .jsonPath("$.data.title").isEqualTo("제목");
  }
}
```

### Repository 통합 테스트 (Testcontainers)

```java
@Testcontainers
@DataR2dbcTest
@Import({R2dbcConfig.class, ArticleRepositoryTest.SchemaConfig.class})
class ArticleRepositoryTest {

  @Container
  @ServiceConnection
  private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

  @Autowired
  private ArticleRepository articleRepository;

  @TestConfiguration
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

### StepVerifier 주요 메서드

| 메서드 | 용도 |
|--------|------|
| `expectNext(value)` | 다음 emit 값 정확히 일치 |
| `expectNextMatches(predicate)` | 다음 값이 조건 만족 |
| `expectNextCount(n)` | n개의 값 emit 확인 |
| `expectError(class)` | 특정 예외 타입 발생 |
| `expectErrorSatisfies(consumer)` | 예외 객체 상세 검증 |
| `verifyComplete()` | 정상 완료 확인 |
| `verify()` | 검증 시작 |

### 가상 시간 (시간 의존 코드)

```java
StepVerifier.withVirtualTime(() ->
    Flux.interval(Duration.ofSeconds(1)).take(3))
    .thenAwait(Duration.ofSeconds(3))
    .expectNextCount(3)
    .verifyComplete();
```

## 파일 위치

```
src/test/java/com/example/api/{패키지}/service/{클래스명}Test.java
src/test/java/com/example/api/{패키지}/controller/{클래스명}Test.java
src/test/java/com/example/api/domain/repository/{클래스명}Test.java
```

## 후처리

파일 생성 후:
1. JetBrains MCP `reformat_file`로 생성된 각 파일 정렬 (`projectPath: /path/to/your/project` 항상 포함)
2. `./gradlew checkstyleMain pmdMain` 실행
3. 오류 발생 시 분석하여 수정 후 재실행
4. (선택) `./gradlew clean test -Pcoverage`로 실제 테스트 실행 확인

---

대상 클래스: $ARGUMENTS
