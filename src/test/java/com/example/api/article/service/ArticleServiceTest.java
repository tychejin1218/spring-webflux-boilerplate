package com.example.api.article.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.api.article.dto.ArticleDto;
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

  private static final Long AUTHOR_ID = 1L;
  private static final Long OTHER_ID = 2L;

  private Article sampleArticle() {
    return Article.of("제목", "본문", AUTHOR_ID);
  }

  @Test
  @DisplayName("getArticle — 존재하는 ID는 ArticleResponse를 반환한다")
  void getArticle_returns_response_when_found() {
    when(articleRepository.increaseViewCount(anyLong())).thenReturn(Mono.just(1));
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.just(sampleArticle()));

    StepVerifier.create(articleService.getArticle(1L))
        .expectNextMatches(response -> "제목".equals(response.getTitle()))
        .verifyComplete();
  }

  @Test
  @DisplayName("getArticle — 미존재 ID는 NOT_FOUND 예외를 던진다")
  void getArticle_throws_not_found() {
    when(articleRepository.increaseViewCount(anyLong())).thenReturn(Mono.just(0));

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
  @DisplayName("getArticleList — authorId 없으면 전체에서 한 페이지를 조회한다")
  void getArticleList_finds_all_when_authorId_null() {
    when(articleRepository.findAllActive(2, 2L))
        .thenReturn(Flux.just(sampleArticle(), sampleArticle()));
    when(articleRepository.countActive()).thenReturn(Mono.just(5L));

    StepVerifier.create(articleService.getArticleList(ArticleDto.ArticleListRequest.of(null, 1, 2)))
        .assertNext(page -> {
          assertThat(page.getContent()).hasSize(2);
          assertThat(page.getPage()).isEqualTo(1);
          assertThat(page.getSize()).isEqualTo(2);
          assertThat(page.getTotalElements()).isEqualTo(5L);
          assertThat(page.getTotalPages()).isEqualTo(3);
          assertThat(page.isLast()).isFalse();
        })
        .verifyComplete();
  }

  @Test
  @DisplayName("getArticleList — authorId 지정 시 작성자별로 조회하고 건수도 작성자 기준이다")
  void getArticleList_finds_by_author_when_authorId_present() {
    when(articleRepository.findAllActiveByAuthorId(1L, 20, 0L))
        .thenReturn(Flux.just(sampleArticle()));
    when(articleRepository.countActiveByAuthorId(1L)).thenReturn(Mono.just(1L));

    StepVerifier.create(
            articleService.getArticleList(ArticleDto.ArticleListRequest.of(1L, null, null)))
        .assertNext(page -> {
          assertThat(page.getContent()).hasSize(1);
          assertThat(page.getTotalElements()).isEqualTo(1L);
          assertThat(page.isLast()).isTrue();
        })
        .verifyComplete();

    verify(articleRepository, never()).countActive();
  }

  @Test
  @DisplayName("ArticleListRequest — 범위를 벗어난 page, size 는 허용 범위로 맞춘다")
  void articleListRequest_clamps_page_and_size() {
    ArticleDto.ArticleListRequest request = ArticleDto.ArticleListRequest.of(null, -1, 1000);

    assertThat(request.getPage()).isZero();
    assertThat(request.getSize()).isEqualTo(ArticleDto.ArticleListRequest.MAX_SIZE);
    assertThat(ArticleDto.ArticleListRequest.of(null, null, 0).getSize())
        .isEqualTo(ArticleDto.ArticleListRequest.DEFAULT_SIZE);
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
  @DisplayName("updateArticle — 작성자는 수정할 수 있다")
  void updateArticle_updates_when_owner() {
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.just(sampleArticle()));
    when(articleRepository.save(any(Article.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

    StepVerifier.create(articleService.updateArticle(1L, updateRequest())
            .contextWrite(ContextHolder.withUserId(AUTHOR_ID)))
        .expectNextMatches(response -> "수정".equals(response.getTitle()))
        .verifyComplete();
  }

  @Test
  @DisplayName("updateArticle — 작성자가 아니면 PERMISSION_FORBIDDEN, 저장하지 않는다")
  void updateArticle_throws_when_not_owner() {
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.just(sampleArticle()));

    StepVerifier.create(articleService.updateArticle(1L, updateRequest())
            .contextWrite(ContextHolder.withUserId(OTHER_ID)))
        .expectErrorSatisfies(error -> assertStatus(error, ApiStatus.PERMISSION_FORBIDDEN))
        .verify();

    verify(articleRepository, never()).save(any(Article.class));
  }

  @Test
  @DisplayName("updateArticle — 미존재 ID는 ARTICLE_NOT_FOUND")
  void updateArticle_throws_when_not_found() {
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.empty());

    StepVerifier.create(articleService.updateArticle(1L, updateRequest())
            .contextWrite(ContextHolder.withUserId(AUTHOR_ID)))
        .expectErrorSatisfies(error -> assertStatus(error, ApiStatus.ARTICLE_NOT_FOUND))
        .verify();
  }

  @Test
  @DisplayName("deleteArticle — 작성자는 삭제할 수 있다")
  void deleteArticle_completes_when_owner() {
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.just(sampleArticle()));
    when(articleRepository.save(any(Article.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

    StepVerifier.create(articleService.deleteArticle(1L)
            .contextWrite(ContextHolder.withUserId(AUTHOR_ID)))
        .verifyComplete();
  }

  @Test
  @DisplayName("deleteArticle — 작성자가 아니면 PERMISSION_FORBIDDEN, 저장하지 않는다")
  void deleteArticle_throws_when_not_owner() {
    when(articleRepository.findActiveById(anyLong())).thenReturn(Mono.just(sampleArticle()));

    StepVerifier.create(articleService.deleteArticle(1L)
            .contextWrite(ContextHolder.withUserId(OTHER_ID)))
        .expectErrorSatisfies(error -> assertStatus(error, ApiStatus.PERMISSION_FORBIDDEN))
        .verify();

    verify(articleRepository, never()).save(any(Article.class));
  }

  @Test
  @DisplayName("deleteArticle — Context에 userId 없으면 AUTH_UNAUTHORIZED")
  void deleteArticle_throws_when_no_userId_in_context() {
    StepVerifier.create(articleService.deleteArticle(1L))
        .expectErrorSatisfies(error -> assertStatus(error, ApiStatus.AUTH_UNAUTHORIZED))
        .verify();
  }

  private ArticleDto.UpdateArticleRequest updateRequest() {
    return ArticleDto.UpdateArticleRequest.builder().title("수정").content("수정본문").build();
  }

  private void assertStatus(Throwable error, ApiStatus expected) {
    if (((ApiException) error).getApiStatus() != expected) {
      throw new AssertionError(expected + " 예상, 실제 " + ((ApiException) error).getApiStatus());
    }
  }
}
