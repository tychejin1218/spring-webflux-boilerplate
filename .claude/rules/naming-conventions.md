---
paths:
  - "src/main/java/**/*.java"
---
# 네이밍 컨벤션

## 파일명 Suffix

| Suffix | 용도 | 예시 |
|--------|------|------|
| `XXXController` | REST 요청/응답 처리 (어노테이션 라우팅) | `ArticleController` |
| `XXXControllerDocs` | Swagger 어노테이션 분리용 인터페이스 | `ArticleControllerDocs` |
| `XXXHandler` | 함수형 라우팅 핸들러 | `NotificationHandler` |
| `XXXRouter` | RouterFunction 등록 | `NotificationRouter` |
| `XXXService` | 비즈니스 로직 | `ArticleService` |
| `XXXDto` | 데이터 전송 객체 (inner static class 포함) | `ArticleDto` |
| `XXXRepository` | Reactive Repository | `ArticleRepository` |
| `XXXClient` | 외부 API 호출 클라이언트 | `ExternalApiClient` |

## Controller / Service 메서드 Prefix

| Prefix | 용도 | 예시 |
|--------|------|------|
| `getXXX` | 단건 조회 | `getArticle()` |
| `getXXXList` | 목록 조회 | `getArticleList()` |
| `insertXXX` | 저장 | `insertArticle()` |
| `updateXXX` | 수정 | `updateArticle()` |
| `deleteXXX` | 삭제 | `deleteArticle()` |
| `register` / `login` | 인증 액션 (auth 패키지 전용) | `register()` |
| `publish` / `subscribe` | 메시지 발행/구독 (notification 등) | `publish()` |

> **목록 조회 시 `getXXXs` 형태 사용 금지** — 반드시 `getXXXList`

## Repository 메서드 Prefix (Spring Data Reactive)

| Prefix | 용도 | 예시 |
|--------|------|------|
| `findActiveById` | 삭제되지 않은 단건 조회 | `findActiveById(Long id)` |
| `findAllActive` | 삭제되지 않은 전체 조회 | `findAllActive()` |
| `findAllActiveByXxx` | 조건별 다중 조회 | `findAllActiveByAuthorId(Long)` |
| `existsActiveByXxx` | 존재 여부 | `existsActiveByEmail(String)` |
| `save` | Spring Data 기본 (insert + update 통합) | — |
| `deleteById` | Spring Data 기본 (물리 삭제 — 사용 시 주의) | — |

> 본 보일러플레이트는 **논리 삭제**(`is_deleted = TRUE`)를 기본으로 한다.
> Entity의 `softDelete()` + `repository.save()` 조합 사용.

## DTO 네이밍

outer class 내 **static inner class**로 정의:

```java
public class ArticleDto {
    public static class ArticleRequest { ... }        // 단건 조회 요청 (id 필드만)
    public static class ArticleListRequest { ... }    // 목록 조회 요청 (검색/필터 조건)
    public static class ArticleResponse { ... }       // 조회 응답
    public static class InsertArticleRequest { ... }  // 생성 요청
    public static class UpdateArticleRequest { ... }  // 수정 요청
}
```

**단건 / 목록 Request 분리 원칙**:
- `XxxRequest` — id 필드만 포함 (단건 조회 전용)
- `XxxListRequest` — 검색·필터 조건 포함 (목록 조회 전용)

요청 DTO에는 `@Valid` 관련 어노테이션 (`@NotBlank`, `@NotNull`, `@Email`, `@Size` 등) 사용.

## DTO Lombok 사용 규칙

| 클래스 유형 | 어노테이션 |
|-----------|-----------|
| Request DTO (`@RequestBody`) | `@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor` |
| 외부 JSON 파싱 DTO (Redis·외부 API) | `@Getter @Setter @NoArgsConstructor` |
| Response DTO (코드에서 직접 생성) | `@Getter @Builder @NoArgsConstructor @AllArgsConstructor` |
| 불변 Request (정적 팩토리 전용) | `@Getter` (생성자는 `private`, setter 없음) |

`@Setter`는 **지양**하며, Jackson이 역직렬화해야 하는 경우에만 사용.

## 정적 팩토리 메서드 네이밍

| 메서드명 | 용도 | 예시 |
|---------|------|------|
| `from(XxxEntity)` | 타입 변환 (Entity → DTO) | `ArticleResponse.from(article)` |
| `of(field1, field2, ...)` | 값으로 직접 생성 | `ArticleListRequest.of(authorId)` |

### 빌더 직접 사용 금지 (Controller / Service)

> **Controller·Service 내부에서 DTO를 `.builder()...build()` 패턴으로 직접 생성하지 않는다.**
> 반드시 DTO 내부에 정적 팩토리 메서드를 정의하고 호출한다.

```java
// [금지]
ArticleDto.ArticleListRequest request = ArticleDto.ArticleListRequest.builder()
    .authorId(authorId).build();

// [권장]
return articleService.getArticleList(ArticleDto.ArticleListRequest.of(authorId));
```

테스트 코드는 가독성을 위해 `.builder()` 사용 허용.

## API URL 설계 규칙

### 기본 원칙

- 리소스는 **명사** 사용 (동사 금지)
- 단수: 개별 리소스 / 복수: 컬렉션
- 동작(action) 엔드포인트에만 예외적으로 동사 사용 (`/auth/login`)

### URL 규칙

| 규칙 | 올바른 예 | 잘못된 예 |
|------|-----------|-----------|
| **하이픈(`-`) 사용** | `/notification-channels` | `/notification_channels` |
| **소문자만 사용** | `/articles/1` | `/Articles/1` |
| **마지막 슬래시 금지** | `/articles` | `/articles/` |
| **파일 확장자 금지** | `/articles` | `/articles.json` |

### HTTP Method

| Method | 동작 | 예시 |
|--------|------|------|
| `GET` | 조회 | `GET /articles` |
| `POST` | 생성 | `POST /articles` |
| `PUT` | 전체 수정 | `PUT /articles/{id}` |
| `PATCH` | 부분 수정 | `PATCH /articles/{id}` |
| `DELETE` | 삭제 | `DELETE /articles/{id}` |

### Query Parameters vs Request Body

- `GET` → Query Parameters (camelCase)
  ```
  GET /articles?authorId=1
  ```
- `POST` / `PUT` / `PATCH` → Request Body (JSON, camelCase)

## Entity 네이밍

- `@Table("snake_case")` 테이블 매핑 (`app_article`, `app_member`)
- `@Column("snake_case")` 컬럼 매핑
- PK: `@Id` (auto-increment는 BIGSERIAL)

상세: [db-conventions.md](db-conventions.md)

## 코드 스타일

- **Google Java Style Guide** 준수 (Checkstyle 적용, 2-space 들여쓰기)
- 의존성 주입: `@RequiredArgsConstructor` + `private final` 필드 (생성자 주입)
- 로깅: `@Slf4j` (Lombok)
- 접근 제어: Entity의 `@NoArgsConstructor(access = AccessLevel.PROTECTED)`, `@AllArgsConstructor(access = AccessLevel.PRIVATE)`
- Jackson: **`tools.jackson` 패키지** 사용 (Jackson 3.x — Spring Boot 4)

## 반응형 메서드 반환 타입

| 상황 | 반환 타입 |
|------|----------|
| 0~1개 결과 | `Mono<T>` |
| 0~N개 결과 | `Flux<T>` |
| 완료 신호만 (void) | `Mono<Void>` |
| Controller 응답 래퍼 | `Mono<BaseResponse<T>>` |
| Controller 스트림 응답 | `Flux<T>` |
| SSE | `Flux<ServerSentEvent<T>>` |

## Javadoc 스타일

클래스/메서드 Javadoc은 [주석 가이드](commenting.md) 참조.
