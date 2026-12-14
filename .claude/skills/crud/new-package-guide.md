# 새 패키지 생성 가이드

새 기능 패키지 추가 시 `article` (어노테이션 라우팅) 패키지를 참조하여 아래 순서대로 진행한다.

## 1. Entity 생성

**위치**: `domain/entity/{EntityName}.java`

```java
@Getter
@ToString
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table("snake_case_table")
public class {EntityName} {

  @Id
  private Long id;

  @Column("snake_case")
  private String field;

  @CreatedDate
  @Column("created_ts")
  private LocalDateTime createdTs;

  @LastModifiedDate
  @Column("modified_ts")
  private LocalDateTime modifiedTs;

  public static {EntityName} of(/* params */) { ... }
}
```

참조: `domain/entity/Article.java`, `domain/entity/Member.java`

상세 규칙: [data-access.md](../../rules/data-access.md)

## 2. Flyway 마이그레이션 추가

**위치**: `resources/db/migration/V{n}__{name}.sql`

PostgreSQL 컨벤션 + 공통 감사 컬럼 6종 필수:

```sql
CREATE TABLE app_{name} (
    id              BIGSERIAL       PRIMARY KEY,
    -- ... 도메인 필드 ...
    is_deleted      BOOLEAN         NOT NULL DEFAULT FALSE,
    created_by      VARCHAR(50)     NULL,
    created_ts      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by     VARCHAR(50)     NULL,
    modified_ts     TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE app_{name} IS '...';
-- 컬럼별 COMMENT 필수
CREATE INDEX idx_app_{name}_01 ON app_{name} (...);
```

상세 규칙: [db-conventions.md](../../rules/db-conventions.md)

## 3. Reactive Repository 생성

**위치**: `domain/repository/{Entity}Repository.java`

```java
public interface {Entity}Repository extends ReactiveCrudRepository<{Entity}, Long> {

  @Query("SELECT * FROM app_xxx WHERE ... ")
  Mono<{Entity}> findActiveById(Long id);

  Flux<{Entity}> findAllActive();
}
```

- 메서드 네이밍: `findActiveById`, `findAllActive`, `findAllActiveByXxx` 등 Spring Data 컨벤션
- 반환 타입은 **반드시 `Mono` 또는 `Flux`**
- `is_deleted = FALSE` 조건은 명시적으로 작성 (논리 삭제 일관 처리)

## 4. DTO 생성

**위치**: `{패키지}/dto/{패키지명}Dto.java`

outer class 내 static inner class로 정의:

```java
public class {패키지명}Dto {

  @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
  public static class XxxRequest {
    @NotNull
    private Long id;     // 단건 조회 — id 필드만
  }

  @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
  public static class XxxListRequest {
    // 검색·필터 필드 + @Valid
  }

  @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
  public static class InsertXxxRequest {
    @NotBlank @Size(max = 200)
    private String title;
  }

  @Getter @Builder @NoArgsConstructor @AllArgsConstructor
  public static class XxxResponse {
    // 응답 필드
    public static XxxResponse from({Entity} entity) { ... }
  }
}
```

**DTO 네이밍**:
- `XxxRequest` (id만) / `XxxListRequest` (검색 조건)
- `InsertXxxRequest`, `UpdateXxxRequest`, `DeleteXxxRequest`
- `XxxResponse` + `from(entity)` 정적 팩토리

**Lombok 사용 규칙**:
- Request DTO (`@RequestBody`): `@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor`
- Response DTO: `@Getter @Builder @NoArgsConstructor @AllArgsConstructor` (Setter 미사용 — `from()` / builder로만 생성)
- 외부 JSON 파싱 DTO (Redis·외부 API): `@Getter @Setter @NoArgsConstructor`

상세: [naming-conventions.md](../../rules/naming-conventions.md)

## 5. Service 생성

**위치**: `{패키지}/service/{패키지명}Service.java`

```java
@Slf4j
@Service
@RequiredArgsConstructor
public class {패키지명}Service {

  private final {Entity}Repository {entityName}Repository;

  @Transactional(readOnly = true)
  public Mono<XxxResponse> getXxx(Long id) {
    return repository.findActiveById(id)
        .switchIfEmpty(Mono.error(
            new ApiException(ApiStatus.RESOURCE_NOT_FOUND)))
        .map(XxxResponse::from);
  }

  @Transactional
  public Mono<XxxResponse> insertXxx(InsertXxxRequest request) {
    return ContextHolder.requireUserId()
        .map(userId -> {Entity}.of(/* with userId */))
        .flatMap(repository::save)
        .map(XxxResponse::from);
  }

  @Transactional
  public Mono<XxxResponse> updateXxx(Long id, UpdateXxxRequest request) {
    return repository.findActiveById(id)
        .switchIfEmpty(Mono.error(
            new ApiException(ApiStatus.RESOURCE_NOT_FOUND)))
        .map(entity -> entity.update(/* fields */))
        .flatMap(repository::save)   // ← 명시적 save
        .map(XxxResponse::from);
  }
}
```

**트랜잭션 규칙**:
- 조회: `@Transactional(readOnly = true)`
- 변경: `@Transactional`

**메서드 네이밍**: `getXXX`(단건) / `getXXXList`(목록) / `insertXXX` / `updateXXX` / `deleteXXX`

**예외 처리**:
```java
throw new ApiException(ApiStatus.RESOURCE_NOT_FOUND);
throw new ApiException(ApiStatus.SYSTEM_CUSTOM_EXCEPTION, "상세 메시지");
```

또는 반응형 체인 내:
```java
.switchIfEmpty(Mono.error(new ApiException(...)));
```

## 6. ControllerDocs 인터페이스 생성

**위치**: `{패키지}/controller/{패키지명}ControllerDocs.java`

Swagger 어노테이션은 Controller에 직접 작성하지 않는다.

```java
@Tag(name = "{기능명}", description = "기능 설명")
public interface {패키지명}ControllerDocs {

  @Operation(summary = "단건 조회", description = "...")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "조회 성공",
          content = @Content(schema = @Schema(implementation = XxxDto.XxxResponse.class))),
      @ApiResponse(responseCode = "404", description = "미존재",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  Mono<BaseResponse<XxxDto.XxxResponse>> getXxx(Long id);
}
```

상세: [openapi.md](../../rules/openapi.md)

## 7. Controller 생성

**위치**: `{패키지}/controller/{패키지명}Controller.java`

```java
@RestController
@RequestMapping("/{prefix}")
@RequiredArgsConstructor
public class {패키지명}Controller implements {패키지명}ControllerDocs {

  private final {패키지명}Service {패키지명}Service;

  @Override
  @GetMapping("/{id}")
  public Mono<BaseResponse<XxxDto.XxxResponse>> getXxx(@PathVariable Long id) {
    return {패키지명}Service.getXxx(id).map(BaseResponse::ok);
  }

  @Override
  @PostMapping
  public Mono<BaseResponse<XxxDto.XxxResponse>> insertXxx(
      @Valid @RequestBody XxxDto.InsertXxxRequest request) {
    return {패키지명}Service.insertXxx(request).map(BaseResponse::ok);
  }
}
```

- 반환 타입: `Mono<BaseResponse<T>>` 또는 `Flux<T>` (단순 스트림)
- Validation: `@Valid` + DTO 필드에 `@NotBlank`, `@NotNull` 등
- 인터페이스 구현 메서드에 `@Override` 필수 (PMD 규칙)

## 8. OpenAPI 그룹 등록

`config/OpenApiConfig.java`에 빈 추가:

```java
@Bean
public GroupedOpenApi xxxApi() {
  return GroupedOpenApi.builder()
      .group("{기능명} API")
      .pathsToMatch("/{prefix}/**")
      .build();
}
```

## 9. SecurityConfig 허용 경로 (필요 시)

인증 없이 접근 가능한 엔드포인트라면 `ReactiveSecurityConfig`에 추가:

```java
.pathMatchers(HttpMethod.GET, "/{prefix}", "/{prefix}/**").permitAll()
```

기본은 `anyExchange().authenticated()`로 인증 필수.

## 10. 코드 포맷 & 정적 분석 검증

```bash
./gradlew checkstyleMain pmdMain
```

- Google Java Style: 2칸 들여쓰기, Javadoc 필수
- PMD: 커스텀 규칙셋

## 11. 테스트 작성

상세: [testing.md](../../rules/testing.md)

- 서비스: Mockito + StepVerifier
- 컨트롤러: `WebTestClient.bindToController`
- Repository: `@DataR2dbcTest` + Testcontainers

## 체크리스트

| # | 항목 | 확인 |
|---|------|------|
| 1 | Entity → `domain/entity/`에 위치 + `@Table`/`@Column` |  |
| 2 | Flyway V{n} 마이그레이션 (공통 감사 컬럼 + COMMENT) |  |
| 3 | Reactive Repository → `domain/repository/`에 `ReactiveCrudRepository` 상속 |  |
| 4 | DTO → inner static class + Lombok 규칙 + 정적 팩토리 |  |
| 5 | Service 조회 → `@Transactional(readOnly = true)` |  |
| 6 | Service 변경 → `@Transactional` + 명시적 `save` |  |
| 7 | ControllerDocs 인터페이스 (Swagger 어노테이션 분리) |  |
| 8 | Controller `implements ControllerDocs` + `@Override` |  |
| 9 | OpenApiConfig에 `GroupedOpenApi` 빈 등록 |  |
| 10 | Controller 응답 → `Mono<BaseResponse<T>>` / `Flux<T>` |  |
| 11 | 예외 → `ApiException(...)` (반응형 체인에서는 `Mono.error(...)`) |  |
| 12 | 인증 사용자 ID → `ContextHolder.requireUserId()` |  |
| 13 | Javadoc 작성 (한글, 명사형 종결) |  |
| 14 | Checkstyle + PMD 통과 |  |
| 15 | 테스트 작성 (서비스·컨트롤러·Repository) |  |
