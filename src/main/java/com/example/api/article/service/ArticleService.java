package com.example.api.article.service;

import com.example.api.article.dto.ArticleDto;
import com.example.api.common.constants.Constants;
import com.example.api.common.exception.ApiException;
import com.example.api.common.type.ApiStatus;
import com.example.api.domain.entity.Article;
import com.example.api.domain.repository.ArticleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 게시글 서비스
 *
 * <p>반응형 트랜잭션 사용 — {@code @Transactional}이 적용된 메서드는
 * 구독 시점부터 트랜잭션이 시작되며, Reactor Context로 트랜잭션 컨텍스트가 전파된다
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArticleService {

  private final ArticleRepository articleRepository;

  /**
   * 게시글 단건 조회
   *
   * @param id 게시글 ID
   * @return 게시글 응답
   */
  @Transactional(readOnly = true)
  public Mono<ArticleDto.ArticleResponse> getArticle(Long id) {
    return articleRepository.findActiveById(id)
        .switchIfEmpty(Mono.error(
            new ApiException(HttpStatus.NOT_FOUND, ApiStatus.NOT_FOUND)))
        .map(ArticleDto.ArticleResponse::from);
  }

  /**
   * 게시글 목록 조회
   *
   * <p>authorId가 지정되면 작성자별 조회, 미지정 시 전체 조회
   *
   * @param request 목록 조회 요청
   * @return 게시글 응답 스트림
   */
  @Transactional(readOnly = true)
  public Flux<ArticleDto.ArticleResponse> getArticleList(ArticleDto.ArticleListRequest request) {
    Flux<Article> source = request.getAuthorId() == null
        ? articleRepository.findAllActive()
        : articleRepository.findAllActiveByAuthorId(request.getAuthorId());
    return source.map(ArticleDto.ArticleResponse::from);
  }

  /**
   * 게시글 생성
   *
   * <p>현 단계에서는 인증 미연동 — 임시 사용자 ID 사용
   * Phase 2에서 Reactor Context로부터 인증된 사용자 ID 추출하도록 교체
   *
   * @param request 생성 요청
   * @return 생성된 게시글 응답
   */
  @Transactional
  public Mono<ArticleDto.ArticleResponse> insertArticle(ArticleDto.InsertArticleRequest request) {
    Article article = Article.of(
        request.getTitle(),
        request.getContent(),
        Constants.TEMP_USER_ID);
    return articleRepository.save(article)
        .doOnNext(saved -> log.debug("insertArticle: id={}", saved.getId()))
        .map(ArticleDto.ArticleResponse::from);
  }

  /**
   * 게시글 수정
   *
   * @param id      게시글 ID
   * @param request 수정 요청
   * @return 수정된 게시글 응답
   */
  @Transactional
  public Mono<ArticleDto.ArticleResponse> updateArticle(
      Long id, ArticleDto.UpdateArticleRequest request) {
    return articleRepository.findActiveById(id)
        .switchIfEmpty(Mono.error(
            new ApiException(HttpStatus.NOT_FOUND, ApiStatus.NOT_FOUND)))
        .map(article -> article.update(request.getTitle(), request.getContent()))
        .flatMap(articleRepository::save)
        .map(ArticleDto.ArticleResponse::from);
  }

  /**
   * 게시글 논리 삭제
   *
   * @param id 게시글 ID
   * @return 완료 신호
   */
  @Transactional
  public Mono<Void> deleteArticle(Long id) {
    return articleRepository.findActiveById(id)
        .switchIfEmpty(Mono.error(
            new ApiException(HttpStatus.NOT_FOUND, ApiStatus.NOT_FOUND)))
        .map(Article::softDelete)
        .flatMap(articleRepository::save)
        .then();
  }
}
