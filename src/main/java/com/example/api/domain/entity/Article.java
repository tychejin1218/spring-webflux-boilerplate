package com.example.api.domain.entity;

import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * 게시글 엔티티
 *
 * <p>Spring Data R2DBC는 JPA와 달리 변경 감지(Dirty Checking)를 지원하지 않으므로
 * 수정 시 Repository.save()를 명시적으로 호출해야 한다
 */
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

  @Column("author_id")
  private Long authorId;

  @Column("view_count")
  private Long viewCount;

  @Column("is_deleted")
  private Boolean isDeleted;

  @Column("created_by")
  private String createdBy;

  @CreatedDate
  @Column("created_ts")
  private LocalDateTime createdTs;

  @Column("modified_by")
  private String modifiedBy;

  @LastModifiedDate
  @Column("modified_ts")
  private LocalDateTime modifiedTs;

  /**
   * 신규 게시글 생성용 정적 팩토리
   *
   * @param title    제목
   * @param content  본문
   * @param authorId 작성자 ID
   * @return 게시글 엔티티 (저장 전)
   */
  public static Article of(String title, String content, Long authorId) {
    return Article.builder()
        .title(title)
        .content(content)
        .authorId(authorId)
        .viewCount(0L)
        .isDeleted(Boolean.FALSE)
        .build();
  }

  /**
   * 제목·본문 수정
   *
   * @param title   제목
   * @param content 본문
   * @return 수정된 엔티티 (저장 후 반환용)
   */
  public Article update(String title, String content) {
    this.title = title;
    this.content = content;
    return this;
  }

  /**
   * 논리 삭제 처리
   *
   * @return 삭제 처리된 엔티티
   */
  public Article softDelete() {
    this.isDeleted = Boolean.TRUE;
    return this;
  }

  /**
   * 조회수 증가
   *
   * @return 증가된 엔티티
   */
  public Article increaseViewCount() {
    this.viewCount = this.viewCount == null ? 1L : this.viewCount + 1L;
    return this;
  }
}
