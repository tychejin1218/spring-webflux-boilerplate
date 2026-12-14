---
paths:
  - "src/main/java/**/entity/**/*.java"
  - "src/main/resources/**/*.sql"
  - "**/*.sql"
---
# DB 네이밍 컨벤션 (PostgreSQL)

PostgreSQL 기준 규칙. MySQL 보일러플레이트와 대부분 동일하나 일부 자료형·구문이 다르다.

---

## 1. Database Schema Name

- 소문자, 단순한 이름
- 기본은 `app` (보일러플레이트 데모 기준)

---

## 2. Table Name

- 소문자 + 언더스코어
- 형식: `<시스템 구분>_<테이블명>`

```
예시: app_article, app_member
```

---

## 3. Column Name

- 소문자 + 언더스코어
- 한 단어 8자 이하, 컬럼명 전체 최대 12자 (DB 특성에 따라 예외 가능)

### 컬럼 배치 순서

1. Primary Key
2. NOT NULL 컬럼
3. 외래키(FK) 컬럼
4. 일반 속성 컬럼
5. 이력 컬럼 (항상 마지막): `is_deleted`, `created_by`, `created_ts`, `modified_by`, `modified_ts`

### 공통 감사 컬럼 (모든 테이블 필수)

```sql
is_deleted    BOOLEAN     NOT NULL DEFAULT FALSE,
created_by    VARCHAR(50) NULL,
created_ts    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
modified_by   VARCHAR(50) NULL,
modified_ts   TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
```

> PostgreSQL은 MySQL의 `ON UPDATE CURRENT_TIMESTAMP`가 없다.
> `modified_ts`는 애플리케이션 코드(`@LastModifiedDate`) 또는 트리거로 갱신한다.

---

## 4. PK / FK / Index Name

| 종류 | 형식 | 예시 |
|------|------|------|
| PK | `BIGSERIAL PRIMARY KEY` 인라인 | (제약명 생략) |
| Index | `idx_<테이블명>_<일련번호>` | `idx_app_article_01` |
| Unique Index | `ux_<테이블명>_<일련번호>` | `ux_app_member_01` |
| FK | `fk_<테이블명>_<일련번호>` | `fk_app_article_01` |

---

## 5. 자료형 매핑 (PostgreSQL ↔ Java)

| Java 타입 | PostgreSQL 컬럼 |
|----------|-----------------|
| `Long` (auto-inc PK) | `BIGSERIAL PRIMARY KEY` |
| `Long` | `BIGINT` |
| `Integer` | `INTEGER` |
| `String` (제한) | `VARCHAR(N)` |
| `String` (장문) | `TEXT` |
| `Boolean` | `BOOLEAN` |
| `LocalDateTime` | `TIMESTAMP` |
| `LocalDate` | `DATE` |
| `BigDecimal` | `NUMERIC(p, s)` |

---

## 6. 사용 금지

- Stored Procedure: 사용 금지
- Trigger: 사용 지양 (감사 컬럼 갱신은 애플리케이션 측에서)
- Function: 단순 공통 코드 조회 외 금지

---

## 7. DDL 작성 형식 (Flyway 스크립트)

`src/main/resources/db/migration/V{n}__{name}.sql`

```sql
-- 게시글 테이블 생성

DROP TABLE IF EXISTS app_article;

CREATE TABLE app_article (
    id              BIGSERIAL       PRIMARY KEY,
    title           VARCHAR(200)    NOT NULL,
    content         TEXT            NOT NULL,
    author_id       BIGINT          NOT NULL,
    view_count      BIGINT          NOT NULL DEFAULT 0,
    is_deleted      BOOLEAN         NOT NULL DEFAULT FALSE,
    created_by      VARCHAR(50)     NULL,
    created_ts      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by     VARCHAR(50)     NULL,
    modified_ts     TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE  app_article             IS '게시글 정보';
COMMENT ON COLUMN app_article.id          IS '게시글 ID';
COMMENT ON COLUMN app_article.title       IS '제목';
COMMENT ON COLUMN app_article.content     IS '본문';
COMMENT ON COLUMN app_article.author_id   IS '작성자 ID';
COMMENT ON COLUMN app_article.view_count  IS '조회수';
COMMENT ON COLUMN app_article.is_deleted  IS '삭제 여부(TRUE:삭제, FALSE:미삭제)';
COMMENT ON COLUMN app_article.created_by  IS '생성자';
COMMENT ON COLUMN app_article.created_ts  IS '생성일시';
COMMENT ON COLUMN app_article.modified_by IS '수정자';
COMMENT ON COLUMN app_article.modified_ts IS '수정일시';

CREATE INDEX idx_app_article_01 ON app_article (author_id);
CREATE INDEX idx_app_article_02 ON app_article (created_ts DESC);
CREATE INDEX idx_app_article_03 ON app_article (is_deleted, created_ts DESC);
```

### 작성 규칙 요약

| 항목 | 규칙 |
|------|------|
| DROP | `DROP TABLE IF EXISTS` 항상 선행 |
| PK | `BIGSERIAL PRIMARY KEY` 인라인 |
| 컬럼 정렬 | 컬럼명 기준 탭 정렬 (가독성 우선) |
| 코멘트 | `COMMENT ON COLUMN ...` 한국어 작성 |
| 인덱스 | CREATE TABLE 이후 `CREATE INDEX`로 분리 |
| Unique Index | `CREATE UNIQUE INDEX ux_...` |

---

## 8. PostgreSQL ↔ MySQL 차이 요약

| 항목 | PostgreSQL | MySQL |
|------|-----------|-------|
| auto-increment PK | `BIGSERIAL` | `BIGINT AUTO_INCREMENT` |
| Boolean | `BOOLEAN` | `TINYINT(1)` 또는 `BOOLEAN` |
| 타임스탬프 자동 갱신 | 없음 (앱·트리거) | `ON UPDATE CURRENT_TIMESTAMP` |
| 컬럼 코멘트 | `COMMENT ON COLUMN ...` | `COMMENT '...'` 인라인 |
| 인덱스 정렬 | `ORDER BY` 인덱스 가능 (`DESC`) | 8.0+ 지원 |
| 인용 식별자 | `"col"` (대소문자 구분) | `` `col` `` |

---

## 9. 공통 코드 컬럼 패턴 (사용 시)

```sql
status_cd       VARCHAR(50)  NULL,
COMMENT ON COLUMN app_xxx.status_cd IS '상태 코드(공통코드: XXX_STATUS 코드 참조)';
```

공통 코드 테이블이 필요한 경우 별도 마이그레이션으로 추가.
