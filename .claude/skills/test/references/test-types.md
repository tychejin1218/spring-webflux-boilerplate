# 테스트 유형별 상세 규칙 (WebFlux)

## Service Mock 단위 테스트

```java
@ExtendWith(MockitoExtension.class)
class ArticleServiceTest {
  @Mock private ArticleRepository articleRepository;
  @InjectMocks private ArticleService articleService;
}
```

- `@InjectMocks`로 실제 Service 인스턴스 생성, `@Mock`으로 Repository를 가짜 대체
- `when(...).thenReturn(Mono.just(...))` 형태로 Mono/Flux 반환값 설정
- StepVerifier로 결과 검증 (`verifyComplete` 또는 `verify` 호출 필수)
- 예외 Mock: `Mono.error(new ApiException(...))` 반환 설정

## Controller 단위 테스트 (WebTestClient)

```java
class ArticleControllerTest {
  private WebTestClient webTestClient;
  private ArticleService articleService;

  @BeforeEach
  void setUp() {
    articleService = mock(ArticleService.class);
    webTestClient = WebTestClient
        .bindToController(new ArticleController(articleService))
        .build();
  }
}
```

- `WebTestClient.bindToController(...)`로 Spring 컨텍스트 없이 컨트롤러 바인딩 — 빠름
- 요청 검증: `webTestClient.get/post/put/delete().uri(...).exchange()`
- 응답 검증: `expectStatus()`, `expectBody().jsonPath(...)`
- BaseResponse 구조: `jsonPath("$.statusCode").isEqualTo("200")`, `jsonPath("$.data.field").isEqualTo(value)`

## Repository 통합 테스트 (Testcontainers)

```java
@Testcontainers
@DataR2dbcTest
@Import({R2dbcConfig.class, ArticleRepositoryTest.SchemaConfig.class})
class ArticleRepositoryTest {

  @Container
  @ServiceConnection
  private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

  // SchemaConfig(@TestConfiguration)에서 ConnectionFactoryInitializer 로 스키마 적용
}
```

- 실제 PostgreSQL 컨테이너 사용 — 첫 실행 시 이미지 다운로드 필요
- `@DataR2dbcTest` 는 Flyway 를 띄우지 않으므로 `ConnectionFactoryInitializer`로 스키마 직접 적용
- `@BeforeEach`에서 `repository.deleteAll().block()`으로 테스트 간 데이터 격리

## 순수 Reactor 유틸 테스트 (Spring 없음)

```java
class ContextHolderTest {

  @Test
  void getUserId_returns_present_value() {
    Mono<Long> result = ContextHolder.getUserId()
        .contextWrite(ContextHolder.withUserId(42L));

    StepVerifier.create(result)
        .expectNext(42L)
        .verifyComplete();
  }
}
```

- Spring 컨텍스트 전혀 없이 순수 단위 테스트
- 가장 빠르고 명확
- StepVerifier로 비동기 결과 검증

## 가상 시간 (시간 의존 코드)

`Flux.interval`, `delay` 등 시간 의존 코드는 `withVirtualTime`으로 즉시 검증:

```java
StepVerifier.withVirtualTime(() ->
    Flux.interval(Duration.ofSeconds(1)).take(3))
    .thenAwait(Duration.ofSeconds(3))
    .expectNextCount(3)
    .verifyComplete();
```

실제 3초 대기 없이 즉시 검증된다.
