package com.example.api;

import com.example.api.support.IntegrationTestSupport;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * 전체 컨텍스트를 띄워 가입 → 로그인 → 게시글 작성 → 조회 흐름을 확인하는 통합 테스트
 *
 * <p>Security 필터, 전역 오류 처리기, R2DBC, Flyway 마이그레이션까지 실제 구성으로 동작한다.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class ApiFlowIntegrationTest extends IntegrationTestSupport {

  private static final String PASSWORD = "Password1234!";

  @Value("${local.server.port}")
  private int port;

  private WebTestClient webTestClient;

  @BeforeEach
  void setUp() {
    webTestClient = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
  }

  @Test
  @DisplayName("가입 → 로그인 → 게시글 작성 → 조회")
  void register_login_insertArticle_getArticle() {
    String email = "flow-" + UUID.randomUUID() + "@example.com";

    webTestClient.post().uri("/api/auth/register")
        .bodyValue(Map.of("email", email, "password", PASSWORD, "name", "flow"))
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.statusCode").isEqualTo("OK")
        .jsonPath("$.data.accessToken").isNotEmpty();

    String accessToken = login(email);

    webTestClient.post().uri("/api/articles")
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
        .bodyValue(Map.of("title", "통합 테스트", "content", "본문입니다."))
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.data.title").isEqualTo("통합 테스트")
        .jsonPath("$.data.id").value(id -> webTestClient.get().uri("/api/articles/{id}", id)
            .exchange()
            .expectStatus().isOk()
            .expectBody()
            .jsonPath("$.data.content").isEqualTo("본문입니다."));
  }

  @Test
  @DisplayName("같은 이메일로 다시 가입하면 409 MEMBER_EMAIL_DUPLICATED")
  void register_emailDuplicated() {
    String email = "dup-" + UUID.randomUUID() + "@example.com";
    Map<String, String> body = Map.of("email", email, "password", PASSWORD, "name", "dup");

    webTestClient.post().uri("/api/auth/register").bodyValue(body).exchange().expectStatus().isOk();

    webTestClient.post().uri("/api/auth/register").bodyValue(body)
        .exchange()
        .expectStatus().isEqualTo(409)
        .expectBody()
        .jsonPath("$.statusCode").isEqualTo("MEMBER_EMAIL_DUPLICATED");
  }

  @Test
  @DisplayName("비밀번호가 틀리면 401 AUTH_LOGIN_FAILED")
  void login_wrongPassword() {
    String email = "wrong-" + UUID.randomUUID() + "@example.com";
    webTestClient.post().uri("/api/auth/register")
        .bodyValue(Map.of("email", email, "password", PASSWORD, "name", "wrong"))
        .exchange().expectStatus().isOk();

    webTestClient.post().uri("/api/auth/login")
        .bodyValue(Map.of("email", email, "password", "not-the-password"))
        .exchange()
        .expectStatus().isUnauthorized()
        .expectBody()
        .jsonPath("$.statusCode").isEqualTo("AUTH_LOGIN_FAILED");
  }

  @Test
  @DisplayName("토큰 없이 게시글을 작성하면 401, 없는 게시글 조회는 404 ARTICLE_NOT_FOUND")
  void insertArticle_withoutToken_and_getArticle_notFound() {
    webTestClient.post().uri("/api/articles")
        .bodyValue(Map.of("title", "제목", "content", "본문입니다."))
        .exchange()
        .expectStatus().isUnauthorized();

    webTestClient.get().uri("/api/articles/{id}", Long.MAX_VALUE)
        .exchange()
        .expectStatus().isNotFound()
        .expectBody()
        .jsonPath("$.statusCode").isEqualTo("ARTICLE_NOT_FOUND");
  }

  @Test
  @DisplayName("인증된 요청이 없는 경로를 부르면 404 SYSTEM_NO_HANDLER_FOUND")
  void unknownPath_notFound() {
    String email = "path-" + UUID.randomUUID() + "@example.com";
    webTestClient.post().uri("/api/auth/register")
        .bodyValue(Map.of("email", email, "password", PASSWORD, "name", "path"))
        .exchange().expectStatus().isOk();

    webTestClient.get().uri("/api/no-such-path")
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + login(email))
        .exchange()
        .expectStatus().isNotFound()
        .expectBody()
        .jsonPath("$.statusCode").isEqualTo("SYSTEM_NO_HANDLER_FOUND");
  }

  private String login(String email) {
    return (String) ((Map<?, ?>) webTestClient.post().uri("/api/auth/login")
        .bodyValue(Map.of("email", email, "password", PASSWORD))
        .exchange()
        .expectStatus().isOk()
        .expectBody(Map.class)
        .returnResult()
        .getResponseBody()
        .get("data")).get("accessToken");
  }
}
