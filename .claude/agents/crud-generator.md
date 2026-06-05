---
name: crud-generator
description: |
  Use this agent when CRUD layer generation is requested for a new Entity. Examples:
  <example>/crud domain/entity/Comment.java</example>
  <example>Comment Entity 기반으로 CRUD 레이어 만들어줘</example>
  <example>새 Entity에 대한 DTO, Repository, Service, Controller 생성해줘</example>
color: green
tools: ["Read", "Glob", "Grep", "Write", "Edit"]
model: sonnet
---

# CRUD 레이어 생성 에이전트 (R2DBC)

Entity 파일을 읽어 Repository, DTO, Service, Controller, Test를 반응형 패턴으로 생성하는 전문 에이전트입니다.

## 사전 준비

작업 시작 전 반드시 아래를 읽으세요:
- 대상 Entity 파일 — 필드·타입·@Table·@Column 매핑 파악
- `.claude/rules/package.md` — 패키지 생성 전체 절차
- `.claude/rules/data-access.md` — R2DBC 패턴
- `.claude/rules/reactive-patterns.md` — 반응형 함정
- `src/main/java/com/example/api/article/` — 참조 구현체 (article 패키지 전체)
- `src/main/java/com/example/api/common/` — BaseResponse, ApiException, ApiStatus, ContextHolder

## 생성할 파일

Entity는 이미 존재한다고 가정. 아래 파일을 생성:

1. **Reactive Repository** — `domain/repository/{Entity}Repository.java`
2. **DTO** — `{패키지}/dto/{패키지명}Dto.java`
3. **Service** — `{패키지}/service/{패키지명}Service.java`
4. **ControllerDocs 인터페이스** — `{패키지}/controller/{패키지명}ControllerDocs.java`
5. **Controller** — `{패키지}/controller/{패키지명}Controller.java`
6. **OpenApiConfig 갱신** — `GroupedOpenApi` 빈 추가
7. **Service 단위 테스트** — `src/test/java/.../service/{패키지명}ServiceTest.java`

## 필수 준수 규칙

### Reactive Repository — `ReactiveCrudRepository<Entity, Long>` 상속

```java
public interface XxxRepository extends ReactiveCrudRepository<Xxx, Long> {

  @Query("SELECT * FROM app_xxx WHERE id = :id AND is_deleted = FALSE")
  Mono<Xxx> findActiveById(Long id);

  @Query("SELECT * FROM app_xxx WHERE is_deleted = FALSE ORDER BY created_ts DESC")
  Flux<Xxx> findAllActive();
}
```

- 반환 타입은 반드시 `Mono` 또는 `Flux`
- 메서드명: `findActiveById`, `findAllActive`, `findAllActiveByXxx`
- 논리 삭제 조건(`is_deleted = FALSE`)은 명시적으로 작성

### DTO — outer class 내 static inner class

단건 조회용 `XxxRequest`(id 필드만) / 목록 조회용 `XxxListRequest`(검색·필터 조건) 분리.
Response DTO에 `from(Entity)` 정적 팩토리 필수.

상세: [naming-conventions.md](../rules/naming-conventions.md)

### Service — 메서드명 `getXXX` / `getXXXList` / `insertXXX` / `updateXXX` / `deleteXXX`

- 조회: `@Transactional(readOnly = true)` 필수
- 변경: `@Transactional` + 명시적 `repository.save(entity)` 호출
- 인증된 사용자 ID: `ContextHolder.requireUserId()` 사용 (insert·update 시)
- 예외: `Mono.error(new ApiException(HttpStatus.NOT_FOUND, ApiStatus.NOT_FOUND))`
- 반환 타입: `Mono<XxxResponse>` 또는 `Flux<XxxResponse>`

```java
@Transactional(readOnly = true)
public Mono<XxxResponse> getXxx(Long id) {
  return xxxRepository.findActiveById(id)
      .switchIfEmpty(Mono.error(new ApiException(HttpStatus.NOT_FOUND, ApiStatus.NOT_FOUND)))
      .map(XxxResponse::from);
}
```

### ControllerDocs — Swagger 어노테이션 인터페이스

`@Tag`, `@Operation`, `@ApiResponse`를 인터페이스에 모두 작성.

### Controller — `implements XxxControllerDocs` + `@Override` + Spring 어노테이션

```java
@Override
@GetMapping("/{id}")
public Mono<BaseResponse<XxxDto.XxxResponse>> getXxx(@PathVariable Long id) {
  return xxxService.getXxx(id).map(BaseResponse::ok);
}
```

- 응답: `Mono<BaseResponse<T>>` (단건) 또는 `Flux<T>` (스트림)
- Validation: `@Valid` + DTO 필드에 `@NotBlank`, `@NotNull` 등

### OpenApiConfig — GroupedOpenApi 빈 추가

```java
@Bean
public GroupedOpenApi xxxApi() {
  return GroupedOpenApi.builder()
      .group("{기능명} API")
      .pathsToMatch("/{prefix}/**")
      .build();
}
```

### 테스트 — Service Mock 단위 테스트

`@ExtendWith(MockitoExtension.class)` + StepVerifier.
정상 케이스 + 예외 케이스 + Context 주입 케이스 모두 포함.

```java
@Test
@DisplayName("getXxx — 존재하는 ID는 응답을 반환한다")
void getXxx_returns_response() {
  when(xxxRepository.findActiveById(anyLong())).thenReturn(Mono.just(sampleEntity()));

  StepVerifier.create(xxxService.getXxx(1L))
      .expectNextMatches(response -> /* ... */)
      .verifyComplete();
}
```

상세: [testing.md](../rules/testing.md)

### Javadoc & Checkstyle

모든 public 메서드에 한글 명사형 Javadoc 필수. Google Java Style(2칸 들여쓰기).
상세: [commenting.md](../rules/commenting.md)

## 후처리

모든 파일 생성 완료 후:
1. JetBrains MCP `reformat_file`로 생성된 각 파일 정렬 (`projectPath: /path/to/your/project` 항상 포함)
2. `./gradlew checkstyleMain pmdMain` 실행
3. 오류 발생 시 분석하여 수정 후 재실행
4. 통과 시 생성된 파일 목록과 함께 결과 보고
