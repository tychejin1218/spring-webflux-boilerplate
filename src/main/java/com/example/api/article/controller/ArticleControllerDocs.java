package com.example.api.article.controller;

import com.example.api.article.dto.ArticleDto;
import com.example.api.common.response.BaseResponse;
import com.example.api.common.response.ErrorResponse;
import com.example.api.common.response.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import reactor.core.publisher.Mono;

/**
 * 게시글 컨트롤러 문서화 인터페이스
 *
 * <p>Swagger 어노테이션은 본 인터페이스에 작성하고 Controller는 implements한다
 * 반환 타입은 {@code Mono}/{@code Flux}로 명시
 */
@Tag(name = "게시글", description = "게시글 CRUD API")
public interface ArticleControllerDocs {

  /**
   * 게시글 단건 조회
   *
   * @param id 게시글 ID
   * @return 게시글 응답
   */
  @Operation(summary = "게시글 단건 조회", description = "ID로 게시글을 조회합니다.")
  @ApiResponses({
      @ApiResponse(
          responseCode = "200",
          description = "조회 성공",
          content = @Content(schema = @Schema(implementation = ArticleDto.ArticleResponse.class))),
      @ApiResponse(
          responseCode = "404",
          description = "게시글 없음",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  Mono<BaseResponse<ArticleDto.ArticleResponse>> getArticle(Long id);

  /**
   * 게시글 목록 페이징 조회
   *
   * @param authorId 작성자 ID (선택)
   * @param page     페이지 번호 (0부터, 기본 0)
   * @param size     페이지 크기 (기본 20, 최대 100)
   * @return 게시글 페이징 응답
   */
  @Operation(
      summary = "게시글 목록 조회",
      description = "전체 또는 작성자별 게시글을 최신순으로 한 페이지씩 조회합니다. "
          + "page 는 0부터, size 는 기본 20·최대 100 이며 범위를 벗어나면 허용 범위로 맞춥니다.")
  @ApiResponse(responseCode = "200", description = "조회 성공")
  Mono<BaseResponse<PageResponse<ArticleDto.ArticleResponse>>> getArticleList(
      @Parameter(description = "작성자 ID (선택)", example = "1") Long authorId,
      @Parameter(description = "페이지 번호 (0부터)", example = "0") Integer page,
      @Parameter(description = "페이지 크기 (1~100)", example = "20") Integer size);

  /**
   * 게시글 생성
   *
   * @param request 생성 요청
   * @return 생성된 게시글 응답
   */
  @Operation(summary = "게시글 생성", description = "새 게시글을 등록합니다.")
  @ApiResponse(responseCode = "200", description = "생성 성공")
  Mono<BaseResponse<ArticleDto.ArticleResponse>> insertArticle(
      ArticleDto.InsertArticleRequest request);

  /**
   * 게시글 수정
   *
   * @param id      게시글 ID
   * @param request 수정 요청
   * @return 수정된 게시글 응답
   */
  @Operation(summary = "게시글 수정", description = "기존 게시글의 제목과 본문을 수정합니다. 작성자만 수정할 수 있습니다.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "수정 성공"),
      @ApiResponse(responseCode = "404", description = "게시글 없음",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  Mono<BaseResponse<ArticleDto.ArticleResponse>> updateArticle(
      Long id, ArticleDto.UpdateArticleRequest request);

  /**
   * 게시글 삭제 (논리 삭제)
   *
   * @param id 게시글 ID
   * @return 완료 신호
   */
  @Operation(summary = "게시글 삭제", description = "게시글을 논리적으로 삭제합니다. 작성자만 삭제할 수 있습니다.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "삭제 성공"),
      @ApiResponse(responseCode = "404", description = "게시글 없음",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  Mono<BaseResponse<Void>> deleteArticle(Long id);
}
