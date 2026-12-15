package com.example.api.article.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.api.article.dto.ArticleDto;
import com.example.api.article.service.ArticleService;
import com.example.api.common.response.PageResponse;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/**
 * {@link ArticleController} WebTestClient 단위 테스트
 *
 * <p>{@code WebTestClient.bindToController()}로 Spring 컨텍스트 없이 컨트롤러를 직접 바인딩한다
 * 슬라이스 어노테이션({@code @WebFluxTest}) 대신 사용 — 빠르고 의존성이 명시적이다
 */
class ArticleControllerTest {

  private ArticleService articleService;
  private WebTestClient webTestClient;

  @BeforeEach
  void setUp() {
    articleService = mock(ArticleService.class);
    webTestClient = WebTestClient
        .bindToController(new ArticleController(articleService))
        .build();
  }

  @Test
  @DisplayName("GET /articles/{id} — 정상 조회 시 statusCode=OK + 데이터 반환")
  void getArticle_returns_ok() {
    ArticleDto.ArticleResponse response = ArticleDto.ArticleResponse.builder()
        .id(1L).title("제목").content("본문").authorId(1L).viewCount(0L).build();
    when(articleService.getArticle(anyLong())).thenReturn(Mono.just(response));

    webTestClient.get().uri("/articles/1")
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.statusCode").isEqualTo("OK")
        .jsonPath("$.data.title").isEqualTo("제목");
  }

  @Test
  @DisplayName("GET /articles — 페이징 응답을 돌려주고, page·size 를 서비스에 전달한다")
  void getArticleList_returns_page() {
    ArticleDto.ArticleResponse r1 = ArticleDto.ArticleResponse.builder()
        .id(1L).title("a").content("b").authorId(1L).viewCount(0L).build();
    ArticleDto.ArticleResponse r2 = ArticleDto.ArticleResponse.builder()
        .id(2L).title("c").content("d").authorId(1L).viewCount(0L).build();
    when(articleService.getArticleList(any()))
        .thenReturn(Mono.just(PageResponse.of(List.of(r1, r2), 5L, 1, 2)));

    webTestClient.get().uri("/articles?authorId=1&page=1&size=2")
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.statusCode").isEqualTo("OK")
        .jsonPath("$.data.content.length()").isEqualTo(2)
        .jsonPath("$.data.page").isEqualTo(1)
        .jsonPath("$.data.totalElements").isEqualTo(5)
        .jsonPath("$.data.totalPages").isEqualTo(3)
        .jsonPath("$.data.last").isEqualTo(false);

    ArgumentCaptor<ArticleDto.ArticleListRequest> captor =
        ArgumentCaptor.forClass(ArticleDto.ArticleListRequest.class);
    verify(articleService).getArticleList(captor.capture());
    assertThat(captor.getValue().getAuthorId()).isEqualTo(1L);
    assertThat(captor.getValue().getPage()).isEqualTo(1);
    assertThat(captor.getValue().getSize()).isEqualTo(2);
  }

  @Test
  @DisplayName("POST /articles — 본문 누락 시 400 (Validation)")
  void insertArticle_returns_400_when_validation_fails() {
    webTestClient.post().uri("/articles")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue("{\"title\":\"제목\"}")
        .exchange()
        .expectStatus().isBadRequest();
  }
}
