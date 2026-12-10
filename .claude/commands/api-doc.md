---
description: Controller에 대한 ControllerDocs 인터페이스를 생성하고 Swagger 어노테이션을 추가합니다. (WebFlux — Mono/Flux 반환)
argument-hint: "<Controller 파일명>"
allowed-tools: ["Read", "Glob", "Grep", "Write", "Edit", "Bash"]
---

# API 문서 어노테이션 추가 (WebFlux)

지정된 Controller에 대한 `XxxControllerDocs` 인터페이스를 생성하고, Controller가 이를 implements하도록 수정해주세요.

## 사전 준비

대상 Controller와 연관 DTO 파일을 함께 읽어 요청/응답 구조 + 반응형 반환 타입을 파악하세요.

## 구조

Swagger 어노테이션은 Controller에 직접 작성하지 않는다.
`XxxControllerDocs` 인터페이스에 모든 Swagger 어노테이션을 정의하고,
Controller는 이를 implements하여 비즈니스 로직만 작성한다.

```
XxxControllerDocs (interface)  — @Tag, @Operation, @ApiResponse 등 Swagger 어노테이션
XxxController (class)          — implements XxxControllerDocs, Spring 어노테이션 + 비즈니스 로직
```

## WebFlux 반환 타입 규칙

| 시나리오 | 반환 타입 |
|---------|----------|
| 단건 응답 + BaseResponse 래퍼 | `Mono<BaseResponse<XxxResponse>>` |
| 다건 스트림 | `Flux<XxxResponse>` |
| 응답 본문 없음 | `Mono<BaseResponse<Void>>` |
| SSE | `Flux<ServerSentEvent<T>>` (별도 `produces = TEXT_EVENT_STREAM_VALUE`) |

## 1. DTO에 @Schema 추가

응답 DTO 클래스와 필드에 `@Schema`를 추가한다.

```java
@Schema(description = "게시글 응답")
public static class ArticleResponse {

  @Schema(description = "게시글 ID", example = "1")
  private Long id;

  @Schema(description = "제목", example = "안녕하세요")
  private String title;
}
```

## 2. XxxControllerDocs 인터페이스 생성

**위치**: `{패키지}/controller/{패키지명}ControllerDocs.java`

```java
@Tag(name = "게시글", description = "게시글 CRUD API")
public interface ArticleControllerDocs {

  // 단일 응답 코드
  @Operation(summary = "게시글 단건 조회", description = "ID로 게시글을 조회합니다.")
  @ApiResponse(
      responseCode = "200",
      description = "조회 성공",
      content = @Content(
          mediaType = MediaType.APPLICATION_JSON_VALUE,
          schema = @Schema(implementation = ArticleDto.ArticleResponse.class),
          examples = @ExampleObject(value = """
              {
                "statusCode": "OK",
                "message": "성공",
                "data": {"id": 1, "title": "안녕하세요"}
              }
              """)
      )
  )
  Mono<BaseResponse<ArticleDto.ArticleResponse>> getArticle(Long id);

  // 복수 응답 코드
  @Operation(summary = "게시글 단건 조회", description = "ID로 게시글을 조회합니다.")
  @ApiResponses({
      @ApiResponse(
          responseCode = "200",
          description = "조회 성공",
          content = @Content(
              schema = @Schema(implementation = ArticleDto.ArticleResponse.class))),
      @ApiResponse(
          responseCode = "404",
          description = "게시글 없음",
          content = @Content(
              schema = @Schema(implementation = ErrorResponse.class),
              examples = @ExampleObject(value = """
                  {
                    "statusCode": "RESOURCE_NOT_FOUND",
                    "message": "존재하지 않는 정보입니다.",
                    "method": "GET",
                    "path": "/articles/1",
                    "timestamp": "20260604120000"
                  }
                  """)))
  })
  Mono<BaseResponse<ArticleDto.ArticleResponse>> getArticleWithError(Long id);

  // 스트림 응답 (Flux)
  @Operation(summary = "게시글 목록 조회", description = "전체 또는 작성자별 게시글을 조회합니다.")
  @ApiResponse(responseCode = "200", description = "조회 성공")
  Flux<ArticleDto.ArticleResponse> getArticleList(Long authorId);
}
```

**작성 규칙**:
- `@Tag`: 인터페이스에 1개
- `@Operation`: 모든 메서드에 `summary`(간결) + `description`(상세)
- 반환 타입: **`Mono<BaseResponse<T>>` 또는 `Flux<T>`** (WebFlux 필수)
- 단일 응답 코드: `@ApiResponse` 직접 사용
- 복수 응답 코드: `@ApiResponses({...})` 사용
- `examples`: `@ExampleObject(value = """...""")` 텍스트 블록 (각 줄 120자 이내)
- 에러 응답 스키마: `ErrorResponse.class` 참조
- Spring 어노테이션(`@GetMapping`, `@RequestParam` 등)은 작성하지 않음
- Javadoc은 Controller의 것과 동일하게 작성, Controller에서는 Javadoc 제거

## 3. XxxController 수정

```java
@RestController
@RequestMapping("/articles")
@RequiredArgsConstructor
public class ArticleController implements ArticleControllerDocs {

  private final ArticleService articleService;

  @Override
  @GetMapping("/{id}")
  public Mono<BaseResponse<ArticleDto.ArticleResponse>> getArticle(@PathVariable Long id) {
    return articleService.getArticle(id).map(BaseResponse::ok);
  }

  @Override
  @GetMapping
  public Flux<ArticleDto.ArticleResponse> getArticleList(@RequestParam(required = false) Long authorId) {
    return articleService.getArticleList(ArticleDto.ArticleListRequest.of(authorId));
  }
}
```

- `implements XxxControllerDocs` 추가
- 기존 Swagger 어노테이션 제거
- 인터페이스 구현 메서드에 `@Override` 필수 (PMD 규칙)
- 메서드 Javadoc 제거 (ControllerDocs에서 상속)

## 4. OpenApiConfig에 GroupedOpenApi 등록

**위치**: `config/OpenApiConfig.java`

```java
@Bean
public GroupedOpenApi articleApi() {
  return GroupedOpenApi.builder()
      .group("게시글 API")
      .pathsToMatch("/articles/**")
      .build();
}
```

## 5. 후처리

- JSON 예시 값의 각 줄이 120자를 넘지 않도록 멀티라인으로 작성
- 완료 후 `/check $ARGUMENTS` 스킬을 실행하세요 (포맷 정렬 + 정적 분석)

## 접근 URL (local/dev/stg)

- Swagger UI: `http://localhost:9091/api/swagger-ui.html`
- API Docs JSON: `http://localhost:9091/api/api-docs`

---

대상: $ARGUMENTS
