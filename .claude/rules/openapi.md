---
paths:
  - "src/main/java/**/controller/**/*.java"
  - "src/main/java/**/dto/**/*.java"
  - "src/main/java/**/config/OpenApiConfig.java"
---
# OpenAPI (SpringDoc) 가이드

## 의존성

```gradle
implementation 'org.springdoc:springdoc-openapi-starter-webflux-ui:3.2.1'
```

Spring Boot 4.2.x → springdoc-openapi 3.2.x 사용. **WebFlux 전용 starter**(`-webflux-ui`) 채택.

---

## 프로파일별 활성화

Swagger는 `environment-{profile}.yml`에서 프로파일별로 제어.

| 프로파일 | Swagger UI | API Docs |
|----------|-----------|---------|
| local | 활성화 | 활성화 |
| dev | 활성화 | 활성화 |
| stg | 활성화 | 활성화 |
| prd | **비활성화** | **비활성화** |

```yaml
# environment-local.yml / environment-dev.yml / environment-stg.yml
springdoc:
  api-docs:
    path: /api-docs
    groups:
      enabled: true
  swagger-ui:
    path: /swagger-ui.html
    enabled: true
    groups-order: asc
    tags-sorter: alpha
    operations-sorter: alpha
    filter: true
    display-request-duration: true
    doc-expansion: none
  cache:
    disabled: true
  default-consumes-media-type: application/json;charset=UTF-8
  default-produces-media-type: application/json;charset=UTF-8

# environment-prd.yml
springdoc:
  api-docs:
    enabled: false
  swagger-ui:
    enabled: false
```

활성화 여부는 yml 프로퍼티로만 제어. `@Profile`은 사용하지 않는다.

`ReactiveSecurityConfig`에서 Swagger 경로는 인증 면제:
- `/swagger-ui.html`, `/swagger-ui/**`, `/webjars/**`
- `/api-docs/**`, `/v3/api-docs/**`

---

## OpenApiConfig 구조

**위치**: `config/OpenApiConfig.java`

```java
@Configuration
public class OpenApiConfig {

  @Bean
  public OpenAPI openApi() {
    return new OpenAPI()
        .info(new Info()
            .title("Spring WebFlux Boilerplate API")
            .version("v1.0.0")
            .description("반응형 백엔드 보일러플레이트 API"));
  }

  @Bean
  public GroupedOpenApi articleApi() {
    return GroupedOpenApi.builder()
        .group("게시글 API")
        .pathsToMatch("/articles/**")
        .build();
  }

  // 새 패키지 추가 시 GroupedOpenApi 빈 추가
}
```

새 패키지 추가 시 `GroupedOpenApi` 빈을 추가하며, 그룹명은 `"한글명 API"` 형식.

---

## ControllerDocs 인터페이스 패턴

Swagger 어노테이션은 Controller에 직접 작성하지 않는다.
`XxxControllerDocs` 인터페이스에 모든 Swagger 어노테이션을 정의하고, Controller가 `implements`한다.

```
XxxControllerDocs (interface)  ← @Tag, @Operation, @ApiResponse + Javadoc
XxxController (class)          ← implements XxxControllerDocs, @Override, Spring 어노테이션, 비즈니스 로직
```

**위치**: `{패키지}/controller/{패키지명}ControllerDocs.java`

### 규칙

- `@Tag`: 인터페이스 클래스에 1개
- `@Operation`: 모든 메서드에 `summary`(간결) + `description`(상세)
- 단일 응답 코드: `@ApiResponse` 직접 사용
- 복수 응답 코드: `@ApiResponses({...})` 사용
- 메서드 반환 타입은 **`Mono<BaseResponse<T>>` 또는 `Flux<T>`** 형태
- Javadoc은 `ControllerDocs`에만 작성
- Spring 어노테이션(`@GetMapping`, `@PathVariable` 등)은 Controller에만 작성

### Controller 구현

```java
@RestController
@RequestMapping("/articles")
@RequiredArgsConstructor
public class ArticleController implements ArticleControllerDocs {

  private final ArticleService articleService;

  @Override   // PMD 필수
  @GetMapping("/{id}")
  public Mono<BaseResponse<ArticleDto.ArticleResponse>> getArticle(@PathVariable Long id) {
    return articleService.getArticle(id).map(BaseResponse::ok);
  }
}
```

---

## 응답 예시 작성 패턴

### DTO에 @Schema 추가

```java
@Schema(description = "게시글 응답")
public static class ArticleResponse {

  @Schema(description = "게시글 ID", example = "1")
  private Long id;

  @Schema(description = "제목", example = "안녕하세요")
  private String title;
}
```

### 단일 응답 코드

```java
@Operation(summary = "게시글 목록 조회", description = "...")
@ApiResponse(
    responseCode = "200",
    description = "조회 성공",
    content = @Content(
        mediaType = MediaType.APPLICATION_JSON_VALUE,
        schema = @Schema(implementation = ArticleDto.ArticleResponse.class)
    )
)
Flux<ArticleDto.ArticleResponse> getArticleList(Long authorId);
```

### 복수 응답 코드

```java
@Operation(summary = "게시글 단건 조회", description = "...")
@ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "조회 성공",
        content = @Content(schema = @Schema(implementation = ArticleDto.ArticleResponse.class))),
    @ApiResponse(
        responseCode = "404",
        description = "게시글 없음",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
})
Mono<BaseResponse<ArticleDto.ArticleResponse>> getArticle(Long id);
```

### 주의

- 멀티라인 텍스트 블록(`"""..."""`)으로 작성 (각 줄 120자 이내 — Checkstyle LineLength)
- 에러 응답 스키마는 `ErrorResponse.class` 참조
- SSE 응답은 `produces = MediaType.TEXT_EVENT_STREAM_VALUE` 명시

---

## 함수형 라우팅 + OpenAPI

`RouterFunction` 기반 엔드포인트는 자동 인식이 제한적이다.
함수형 라우팅이 필요한 경우, 추가 빈으로 `RouterOperations`를 정의:

```java
@RouterOperations({
    @RouterOperation(path = "/notifications/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE,
        beanClass = NotificationHandler.class, beanMethod = "streamSse")
})
@Bean
public RouterFunction<ServerResponse> notificationRoutes(NotificationHandler handler) { ... }
```

본 보일러플레이트는 시연이 주 목적이라 함수형 라우팅 일부는 OpenAPI 등록을 생략했다.

---

## 접근 URL (local 기준)

| 항목 | URL |
|------|-----|
| Swagger UI | `http://localhost:9091/api/swagger-ui.html` |
| API Docs JSON | `http://localhost:9091/api/api-docs` |

> WebFlux의 base-path는 `spring.webflux.base-path: /api`로 설정되어 있다.
> SpringDoc은 자동으로 base-path를 반영한다.
