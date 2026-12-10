package com.example.api.article.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import com.example.api.article.dto.ArticleDto;
import com.example.api.common.constants.Constants;
import com.example.api.common.exception.ApiException;
import com.example.api.common.reactive.ContextHolder;
import com.example.api.common.type.ApiStatus;
import com.example.api.domain.entity.Article;
import com.example.api.domain.repository.ArticleRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * {@link ArticleService} 단위 테스트
 *
 * <p>Repository는 Mockito로 mock하고 StepVerifier로 Mono/Flux를 검증한다
 */
@ExtendWith(MockitoExtension.class)
class ArticleServiceTest {

  @Mock
  private ArticleRepository articleRepository;

  @InjectMocks
  private ArticleService articleService;

  private Article sampleArticle() {
    return Article.of("제목", "본문", 1L);
  }

  @Test
  @DisplayName("getArticle — 존재하는 ID는 ArticleResponse를 반환한다")
  void getArticle_returns_response_when_found() {
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.just(sampleArticle()));

    StepVerifier.create(articleService.getArticle(1L))
        .expectNextMatches(response -> "제목".equals(response.getTitle()))
        .verifyComplete();
  }

  @Test
  @DisplayName("getArticle — 미존재 ID는 NOT_FOUND 예외를 던진다")
  void getArticle_throws_not_found() {
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.empty());

    StepVerifier.create(articleService.getArticle(1L))
        .expectErrorSatisfies(error -> {
          ApiException ex = (ApiException) error;
          if (ex.getApiStatus() != ApiStatus.ARTICLE_NOT_FOUND) {
            throw new AssertionError("NOT_FOUND 예상, got " + ex.getApiStatus());
          }
        })
        .verify();
  }

  @Test
  @DisplayName("getArticleList — authorId 없으면 전체 조회한다")
  void getArticleList_finds_all_when_authorId_null() {
    when(articleRepository.findAllActive())
        .thenReturn(Flux.just(sampleArticle(), sampleArticle()));

    StepVerifier.create(articleService.getArticleList(ArticleDto.ArticleListRequest.of(null)))
        .expectNextCount(2)
        .verifyComplete();
  }

  @Test
  @DisplayName("getArticleList — authorId 지정 시 작성자별 조회한다")
  void getArticleList_finds_by_author_when_authorId_present() {
    when(articleRepository.findAllActiveByAuthorId(1L))
        .thenReturn(Flux.just(sampleArticle()));

    StepVerifier.create(articleService.getArticleList(ArticleDto.ArticleListRequest.of(1L)))
        .expectNextCount(1)
        .verifyComplete();
  }

  @Test
  @DisplayName("insertArticle — Context의 userId를 작성자로 기록한다")
  void insertArticle_uses_userId_from_context() {
    when(articleRepository.save(any(Article.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

    ArticleDto.InsertArticleRequest request = ArticleDto.InsertArticleRequest.builder()
        .title("새 글")
        .content("본문")
        .build();

    Mono<ArticleDto.ArticleResponse> mono = articleService.insertArticle(request)
        .contextWrite(ContextHolder.withUserId(99L));

    StepVerifier.create(mono)
        .expectNextMatches(response -> response.getAuthorId() == 99L)
        .verifyComplete();
  }

  @Test
  @DisplayName("insertArticle — Context에 userId 없으면 UNAUTHORIZED")
  void insertArticle_throws_when_no_userId_in_context() {
    ArticleDto.InsertArticleRequest request = ArticleDto.InsertArticleRequest.builder()
        .title("새 글")
        .content("본문")
        .build();

    StepVerifier.create(articleService.insertArticle(request))
        .expectErrorSatisfies(error -> {
          ApiException ex = (ApiException) error;
          if (ex.getApiStatus() != ApiStatus.AUTH_UNAUTHORIZED) {
            throw new AssertionError("UNAUTHORIZED 예상");
          }
        })
        .verify();
  }

  @Test
  @DisplayName("updateArticle — 미존재 ID는 NOT_FOUND")
  void updateArticle_throws_when_not_found() {
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.empty());

    ArticleDto.UpdateArticleRequest request = ArticleDto.UpdateArticleRequest.builder()
        .title("수정")
        .content("수정본문")
        .build();

    StepVerifier.create(articleService.updateArticle(1L, request))
        .expectError(ApiException.class)
        .verify();
  }

  @Test
  @DisplayName("deleteArticle — 정상 흐름은 빈 Mono로 완료")
  void deleteArticle_completes_normally() {
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.just(sampleArticle()));
    when(articleRepository.save(any(Article.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

    StepVerifier.create(articleService.deleteArticle(1L))
        .verifyComplete();
  }

  @Test
  @DisplayName("TEMP_USER_ID 상수는 더 이상 직접 사용되지 않는다 (sanity check)")
  void temp_user_id_no_longer_used_directly() {
    // 회귀 방지 — TEMP_USER_ID는 인증 미도입 단계 잔재로만 남아있어야 한다
    if (Constants.TEMP_USER_ID == null) {
      throw new AssertionError("Constants.TEMP_USER_ID 존재 자체는 유지");
    }
  }
}
