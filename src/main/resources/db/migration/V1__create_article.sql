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
