package com.example.api.article.dto;

import com.example.api.domain.entity.Article;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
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
   * 게시글 목록 조회 요청
   */
  @Getter
  @Setter
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "게시글 목록 조회 요청")
  public static class ArticleListRequest {

    /** 기본 페이지 크기 */
    public static final int DEFAULT_SIZE = 20;

    /** 한 번에 조회할 수 있는 최대 건수 */
    public static final int MAX_SIZE = 100;

    @Schema(description = "작성자 ID (선택)", example = "1")
    private Long authorId;

    @Schema(description = "페이지 번호 (0부터)", example = "0")
    private int page;

    @Schema(description = "페이지 크기 (1~100)", example = "20")
    private int size;

    /**
     * 목록 조회 요청 생성
     *
     * <p>범위를 벗어난 값은 오류로 돌려주지 않고 허용 범위로 맞춘다.
     * page 가 없거나 음수면 0, size 가 없거나 1 미만이면 {@value #DEFAULT_SIZE}, 최대 {@value #MAX_SIZE}.
     *
     * @param authorId 작성자 ID (선택)
     * @param page     페이지 번호 (0부터)
     * @param size     페이지 크기
     * @return 목록 조회 요청
     */
    public static ArticleListRequest of(Long authorId, Integer page, Integer size) {
      return ArticleListRequest.builder()
          .authorId(authorId)
          .page(page == null || page < 0 ? 0 : page)
          .size(size == null || size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE))
          .build();
    }

    /**
     * 건너뛸 건수
     *
     * @return page * size
     */
    public long offset() {
      return (long) page * size;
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
