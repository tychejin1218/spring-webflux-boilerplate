---
paths:
  - "src/main/java/**/entity/**/*.java"
  - "src/main/java/**/repository/**/*.java"
  - "src/main/java/**/service/**/*.java"
---
# 데이터 접근 (R2DBC)

## 기본 원칙

본 보일러플레이트는 **Spring Data R2DBC만 사용**한다. JPA·QueryDSL·MyBatis는 모두 블로킹이므로 채택하지 않는다.

## R2DBC의 주의점 (JPA와 가장 다른 부분)

| 항목 | JPA | R2DBC |
|------|-----|-------|
| 변경 감지 (Dirty Checking) | 자동 | **미지원 — `save()` 명시 필수** |
| 영속성 컨텍스트 (1차 캐시) | 있음 | **없음** |
| 지연 로딩 (LAZY) | `@OneToMany(fetch = LAZY)` | **없음 — 별도 쿼리/Join 필요** |
| 트랜잭션 매니저 | `JpaTransactionManager` | `R2dbcTransactionManager` |
| 마이그레이션 | Flyway·Liquibase 직접 | Flyway는 JDBC 필요 → 부트스트랩 풀 분리 |

## Entity 패턴

**위치**: `domain/entity/{EntityName}.java`

```java
@Getter
@ToString
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table("app_article")
public class Article {

  @Id
  private Long id;

  @Column("title")
  private String title;

  @Column("content")
  private String content;

  @CreatedDate
  @Column("created_ts")
  private LocalDateTime createdTs;

  @LastModifiedDate
  @Column("modified_ts")
  private LocalDateTime modifiedTs;

  // 정적 팩토리 — 신규 생성 전용
  public static Article of(String title, String content, Long authorId) {
    return Article.builder()
        .title(title).content(content).authorId(authorId)
        .viewCount(0L).isDeleted(Boolean.FALSE).build();
  }

  // 도메인 메서드 — 상태 변경
  public Article update(String title, String content) {
    this.title = title;
    this.content = content;
    return this;
  }

  public Article softDelete() {
    this.isDeleted = Boolean.TRUE;
    return this;
  }
}
```

### 주요 규칙
- `@Table("snake_case")` 테이블 매핑
- `@Column("snake_case")` 컬럼 매핑
- PK: `@Id` (auto-increment는 DB 시퀀스 사용 — Spring Data R2DBC가 isNew 판단)
- 감사 컬럼: `@CreatedDate`, `@LastModifiedDate`, `@CreatedBy`, `@LastModifiedBy` ← `R2dbcConfig`에서 `@EnableR2dbcAuditing` 활성화 필수
- 생성자·수정자는 `R2dbcConfig.auditorAware()` 가 Reactor Context 의 사용자 ID 로 채운다 (인증 전 요청은 NULL)
- 신규 생성: `Article.of(...)` 정적 팩토리
- 상태 변경: 도메인 메서드(`update`, `softDelete`) — `this` 반환으로 체이닝

## Reactive Repository 패턴

**위치**: `domain/repository/{Entity}Repository.java`

```java
public interface ArticleRepository extends ReactiveCrudRepository<Article, Long> {

  @Query("SELECT * FROM app_article WHERE id = :id AND is_deleted = FALSE")
  Mono<Article> findActiveById(Long id);

  @Query("SELECT * FROM app_article WHERE is_deleted = FALSE ORDER BY created_ts DESC")
  Flux<Article> findAllActive();

  @Query("SELECT * FROM app_article WHERE author_id = :authorId AND is_deleted = FALSE "
      + "ORDER BY created_ts DESC")
  Flux<Article> findAllActiveByAuthorId(Long authorId);
}
```

### 주요 규칙
- `ReactiveCrudRepository<Entity, ID>` 상속 — 기본 CRUD 자동 생성
- 복잡한 쿼리는 `@Query` 어노테이션 사용
- 반환 타입은 **반드시 `Mono` 또는 `Flux`**
- 메서드 네이밍: `findActiveById`, `findAllActive`, `findAllActiveByXxx` (Spring Data 컨벤션)

## Service 계층에서의 R2DBC 사용

```java
@Slf4j
@Service
@RequiredArgsConstructor
public class ArticleService {

  private final ArticleRepository articleRepository;

  // 조회 — readOnly 트랜잭션
  @Transactional(readOnly = true)
  public Mono<ArticleDto.ArticleResponse> getArticle(Long id) {
    return articleRepository.findActiveById(id)
        .switchIfEmpty(Mono.error(
            new ApiException(ApiStatus.RESOURCE_NOT_FOUND)))
        .map(ArticleDto.ArticleResponse::from);
  }

  // 변경 — 트랜잭션 + 명시적 save
  @Transactional
  public Mono<ArticleDto.ArticleResponse> updateArticle(
      Long id, ArticleDto.UpdateArticleRequest request) {
    return articleRepository.findActiveById(id)
        .switchIfEmpty(Mono.error(
            new ApiException(ApiStatus.RESOURCE_NOT_FOUND)))
        .map(article -> article.update(request.getTitle(), request.getContent()))
        .flatMap(articleRepository::save)        // ← 변경 후 명시적 save
        .map(ArticleDto.ArticleResponse::from);
  }

  // 신규 — 인증된 사용자 ID는 ContextHolder에서 추출
  @Transactional
  public Mono<ArticleDto.ArticleResponse> insertArticle(ArticleDto.InsertArticleRequest request) {
    return ContextHolder.requireUserId()
        .map(userId -> Article.of(request.getTitle(), request.getContent(), userId))
        .flatMap(articleRepository::save)
        .map(ArticleDto.ArticleResponse::from);
  }
}
```

## Flyway 마이그레이션

R2DBC는 마이그레이션을 지원하지 않으므로 **JDBC 기반 Flyway**를 부트스트랩 시점에만 사용한다.

**구성**:
- `datasource-local.yml`에서 `spring.datasource.*` (JDBC) 별도 설정 + HikariCP `maximum-pool-size: 2`
- `spring.flyway.locations: classpath:db/migration`
- 런타임은 `spring.r2dbc.*` (R2DBC) 사용

**위치**: `src/main/resources/db/migration/V{n}__{name}.sql`

## 트랜잭션 경계 함정 (반응형 특유)

```java
// ❌ 트랜잭션이 끊김 — flatMap에서 다른 스레드로 전환되며 트랜잭션 컨텍스트 손실 가능
@Transactional
public Mono<X> badExample() {
  return repository.findOne()
      .flatMap(this::callBlockingService);  // ← 블로킹 호출이면 트랜잭션 의미 없음
}

// ✓ 모두 반응형으로 통일
@Transactional
public Mono<X> goodExample() {
  return repository.findOne()
      .flatMap(reactiveExternalService::call);
}
```

## 동적 쿼리 (필요 시)

QueryDSL R2DBC 모듈이 아직 성숙하지 않다. 본 보일러플레이트는 다음 우선순위로 처리:

1. `@Query`에 조건 분기 (간단한 케이스)
2. `DatabaseClient`로 동적 SQL 빌드 (복잡한 케이스)
3. `R2dbcEntityTemplate` 사용 (Criteria API)

```java
@Repository
@RequiredArgsConstructor
public class ArticleQueryRepository {

  private final R2dbcEntityTemplate template;

  public Flux<Article> search(String keyword, Long authorId) {
    Criteria criteria = Criteria.where("is_deleted").is(false);
    if (keyword != null) {
      criteria = criteria.and("title").like("%" + keyword + "%");
    }
    if (authorId != null) {
      criteria = criteria.and("author_id").is(authorId);
    }
    return template.select(Article.class).matching(Query.query(criteria)).all();
  }
}
```

## 관련 문서

- [반응형 패턴](reactive-patterns.md)
- [DB 컨벤션](db-conventions.md)
