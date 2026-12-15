package com.example.api.article.controller;

import com.example.api.article.dto.ArticleDto;
import com.example.api.article.service.ArticleService;
import com.example.api.common.response.BaseResponse;
import com.example.api.common.response.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * 게시글 REST 컨트롤러 (어노테이션 라우팅 방식)
 *
 * <p>함수형 라우팅 예제는 Phase 3의 notification 패키지에서 시연
 */
@RestController
@RequestMapping("/articles")
@RequiredArgsConstructor
public class ArticleController implements ArticleControllerDocs {

  private final ArticleService articleService;

  @Override
  @GetMapping("/{id}")
  public Mono<BaseResponse<ArticleDto.ArticleResponse>> getArticle(@PathVariable Long id) {
    return articleService.getArticle(id).map(BaseResponse::ok);
  }

  @Override
  @GetMapping
  public Mono<BaseResponse<PageResponse<ArticleDto.ArticleResponse>>> getArticleList(
      @RequestParam(required = false) Long authorId,
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size) {
    return articleService.getArticleList(ArticleDto.ArticleListRequest.of(authorId, page, size))
        .map(BaseResponse::ok);
  }

  @Override
  @PostMapping
  public Mono<BaseResponse<ArticleDto.ArticleResponse>> insertArticle(
      @Valid @RequestBody ArticleDto.InsertArticleRequest request) {
    return articleService.insertArticle(request).map(BaseResponse::ok);
  }

  @Override
  @PutMapping("/{id}")
  public Mono<BaseResponse<ArticleDto.ArticleResponse>> updateArticle(
      @PathVariable Long id,
      @Valid @RequestBody ArticleDto.UpdateArticleRequest request) {
    return articleService.updateArticle(id, request).map(BaseResponse::ok);
  }

  @Override
  @DeleteMapping("/{id}")
  public Mono<BaseResponse<Void>> deleteArticle(@PathVariable Long id) {
    return articleService.deleteArticle(id).then(Mono.fromSupplier(BaseResponse::ok));
  }
}
