-- 회원 테이블 생성

DROP TABLE IF EXISTS app_member;

CREATE TABLE app_member (
    id              BIGSERIAL       PRIMARY KEY,
    email           VARCHAR(100)    NOT NULL,
    password        VARCHAR(100)    NOT NULL,
    name            VARCHAR(50)     NOT NULL,
    is_deleted      BOOLEAN         NOT NULL DEFAULT FALSE,
    created_by      VARCHAR(50)     NULL,
    created_ts      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by     VARCHAR(50)     NULL,
    modified_ts     TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE  app_member             IS '회원 정보';
COMMENT ON COLUMN app_member.id          IS '회원 ID';
COMMENT ON COLUMN app_member.email       IS '이메일 (로그인 ID)';
COMMENT ON COLUMN app_member.password    IS 'BCrypt 해시 비밀번호';
COMMENT ON COLUMN app_member.name        IS '이름';
COMMENT ON COLUMN app_member.is_deleted  IS '삭제 여부(TRUE:삭제, FALSE:미삭제)';
COMMENT ON COLUMN app_member.created_by  IS '생성자';
COMMENT ON COLUMN app_member.created_ts  IS '생성일시';
COMMENT ON COLUMN app_member.modified_by IS '수정자';
COMMENT ON COLUMN app_member.modified_ts IS '수정일시';

CREATE UNIQUE INDEX ux_app_member_01 ON app_member (email);
