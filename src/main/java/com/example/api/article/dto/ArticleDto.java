package com.example.api.article.dto;

import com.example.api.domain.entity.Article;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 게시글 DTO 모음
 *
 * <p>패키지별 outer class 내 static inner class로 정의
 * Request DTO는 Jackson 역직렬화를 위해 {@code @Setter} 사용
 */
public class ArticleDto {

  /**
   * 게시글 단건 조회 요청
   */
  @Getter
  @Setter
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "게시글 단건 조회 요청")
  public static class ArticleRequest {

    @Schema(description = "게시글 ID", example = "1")
    @NotNull
    private Long id;

    public static ArticleRequest of(Long id) {
      return ArticleRequest.builder().id(id).build();
    }
  }

  /**
   * 게시글 목록 조회 요청
   */
  @Getter
  @Setter
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "게시글 목록 조회 요청")
  public static class ArticleListRequest {

    @Schema(description = "작성자 ID (선택)", example = "1")
    private Long authorId;

    public static ArticleListRequest of(Long authorId) {
      return ArticleListRequest.builder().authorId(authorId).build();
    }
  }

  /**
   * 게시글 생성 요청
   */
  @Getter
  @Setter
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "게시글 생성 요청")
  public static class InsertArticleRequest {

    @Schema(description = "제목", example = "안녕하세요")
    @NotBlank
    @Size(max = 200)
    private String title;

    @Schema(description = "본문", example = "WebFlux 보일러플레이트 첫 글입니다.")
    @NotBlank
    private String content;
  }

  /**
   * 게시글 수정 요청
   */
  @Getter
  @Setter
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "게시글 수정 요청")
  public static class UpdateArticleRequest {

    @Schema(description = "제목", example = "수정된 제목")
    @NotBlank
    @Size(max = 200)
    private String title;

    @Schema(description = "본문", example = "수정된 본문")
    @NotBlank
    private String content;
  }

  /**
   * 게시글 응답
   */
  @Getter
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "게시글 응답")
  public static class ArticleResponse {

    @Schema(description = "게시글 ID", example = "1")
    private Long id;

    @Schema(description = "제목", example = "안녕하세요")
    private String title;

    @Schema(description = "본문")
    private String content;

    @Schema(description = "작성자 ID", example = "1")
    private Long authorId;

    @Schema(description = "조회수", example = "0")
    private Long viewCount;

    @Schema(description = "생성일시")
    private LocalDateTime createdTs;

    @Schema(description = "수정일시")
    private LocalDateTime modifiedTs;

    /**
     * Entity → Response 변환
     *
     * @param article 게시글 엔티티
     * @return 응답 DTO
     */
    public static ArticleResponse from(Article article) {
      return ArticleResponse.builder()
          .id(article.getId())
          .title(article.getTitle())
          .content(article.getContent())
          .authorId(article.getAuthorId())
          .viewCount(article.getViewCount())
          .createdTs(article.getCreatedTs())
          .modifiedTs(article.getModifiedTs())
          .build();
    }
  }
}
