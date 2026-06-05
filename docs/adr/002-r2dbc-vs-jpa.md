# ADR 002 — R2DBC vs JPA 선택

- **상태**: Accepted
- **결정 시점**: 2026-06
- **컨텍스트**: WebFlux 보일러플레이트의 DB 접근 계층 선택. 짝 보일러플레이트(MVC)는 JPA + QueryDSL + MyBatis 3중 스택을 사용한다.

## 결정

**R2DBC를 채택**한다. WebFlux의 논블로킹 이점을 끝까지 유지하기 위해.

## 비교 요약

| 항목 | JPA + Hibernate | Spring Data R2DBC |
|------|-----------------|-------------------|
| I/O 모델 | 블로킹 (JDBC) | 논블로킹 |
| 변경 감지 (Dirty Checking) | 자동 | 미지원 — `save()` 명시 필요 |
| 영속성 컨텍스트 (1차 캐시) | 있음 | 없음 |
| 지연 로딩 (LAZY) | 있음 | 없음 — 명시적 join 또는 별도 쿼리 |
| 연관관계 매핑 | @OneToMany 등 풍부 | 단순 (수동 매핑 권장) |
| 트랜잭션 매니저 | JpaTransactionManager | R2dbcTransactionManager |
| 마이그레이션 도구 | Flyway·Liquibase 직접 사용 | Flyway는 JDBC 필요 → 부트스트랩 전용 별도 풀 분리 |
| 학습 곡선 | 높음 (JPA의 함정 다수) | 낮음 (SQL 가까움) |
| 동적 쿼리 | QueryDSL · Specifications | DatabaseClient + 직접 작성 |
| 생태계 성숙도 | 매우 성숙 | 비교적 새로움 |

## 핵심 결정 요인

1. **JPA를 쓰는 순간 블로킹** — `Schedulers.boundedElastic()`로 격리는 가능하지만 그러면 WebFlux를 쓸 이유가 줄어든다
2. **R2DBC는 SQL에 가깝다** — JPA의 마법(자동 flush, 영속성 컨텍스트, LAZY)이 없어 동작이 예측 가능하다
3. **이 보일러플레이트는 학습용** — JPA의 함정을 피하고 반응형 사고에 집중하기 위해

## 채택으로 인한 부담

- **변경 감지 없음** → 엔티티 수정 후 명시적 `repository.save(entity)` 호출 필수
- **연관관계 자동 매핑 없음** → 별도 쿼리 또는 join 직접 작성
- **Flyway는 JDBC** → 기동 시 부트스트랩 전용 HikariCP(max=2)로 마이그레이션만 수행, 런타임은 R2DBC ConnectionPool

자세한 마이그레이션 구성은 `src/main/resources/config/datasource/datasource-local.yml` 참조.

## 대안 비교

### 대안 1 — JPA를 WebFlux와 함께 사용

```java
@Service
public class ArticleService {
  Mono<Article> getArticle(Long id) {
    return Mono.fromCallable(() -> articleRepository.findById(id))
        .subscribeOn(Schedulers.boundedElastic());
  }
}
```

- 가능은 하지만 워커 스레드 풀 크기가 처리량 상한이 됨
- 트랜잭션이 스레드 전환과 얽혀 디버깅 어려움

### 대안 2 — R2DBC + jOOQ

- R2DBC ConnectionFactory로 jOOQ DSL 사용 가능
- 학습 곡선 추가, 본 보일러플레이트 범위 초과

## 관련 ADR

- [001 — WebFlux 채택 기준](001-when-to-use-webflux.md)
