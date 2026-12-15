package com.example.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.api.domain.entity.Article;
import com.example.api.domain.repository.ArticleRepository;
import com.example.api.support.IntegrationTestSupport;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.client.ReactorNettyWebSocketClient;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;
import reactor.test.StepVerifier;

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

  @Autowired
  private ArticleRepository articleRepository;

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
  @DisplayName("게시글을 조회할 때마다 조회수가 오르고, 작성자 ID 가 생성자·수정자로 기록된다")
  void getArticle_increasesViewCount_and_auditorIsRecorded() {
    String email = "audit-" + UUID.randomUUID() + "@example.com";
    register(email);
    Map<?, ?> tokens = loginTokens(email);

    Map<?, ?> created = data(webTestClient.post().uri("/api/articles")
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.get("accessToken"))
        .bodyValue(Map.of("title", "조회수", "content", "본문입니다."))
        .exchange()
        .expectStatus().isOk());
    Long articleId = ((Number) created.get("id")).longValue();

    webTestClient.get().uri("/api/articles/{id}", articleId).exchange()
        .expectStatus().isOk()
        .expectBody().jsonPath("$.data.viewCount").isEqualTo(1);
    webTestClient.get().uri("/api/articles/{id}", articleId).exchange()
        .expectStatus().isOk()
        .expectBody().jsonPath("$.data.viewCount").isEqualTo(2);

    Article saved = articleRepository.findById(articleId).block();
    assertThat(saved.getCreatedBy()).isEqualTo(String.valueOf(saved.getAuthorId()));
    assertThat(saved.getModifiedBy()).isEqualTo(String.valueOf(saved.getAuthorId()));
  }

  @Test
  @DisplayName("남의 게시글은 수정·삭제할 수 없고(403), 작성자는 할 수 있다")
  void updateAndDeleteArticle_onlyByAuthor() {
    String authorEmail = "author-" + UUID.randomUUID() + "@example.com";
    String otherEmail = "other-" + UUID.randomUUID() + "@example.com";
    register(authorEmail);
    register(otherEmail);
    String authorToken = login(authorEmail);
    String otherToken = login(otherEmail);

    Map<?, ?> created = data(webTestClient.post().uri("/api/articles")
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + authorToken)
        .bodyValue(Map.of("title", "원래 제목", "content", "본문입니다."))
        .exchange()
        .expectStatus().isOk());
    Long articleId = ((Number) created.get("id")).longValue();
    Map<String, String> update = Map.of("title", "바뀐 제목", "content", "바뀐 본문입니다.");

    webTestClient.put().uri("/api/articles/{id}", articleId)
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
        .bodyValue(update)
        .exchange()
        .expectStatus().isForbidden()
        .expectBody().jsonPath("$.statusCode").isEqualTo("PERMISSION_FORBIDDEN");
    webTestClient.delete().uri("/api/articles/{id}", articleId)
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
        .exchange()
        .expectStatus().isForbidden();
    assertThat(articleRepository.findActiveById(articleId).block().getTitle()).isEqualTo("원래 제목");

    webTestClient.put().uri("/api/articles/{id}", articleId)
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + authorToken)
        .bodyValue(update)
        .exchange()
        .expectStatus().isOk()
        .expectBody().jsonPath("$.data.title").isEqualTo("바뀐 제목");
    webTestClient.delete().uri("/api/articles/{id}", articleId)
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + authorToken)
        .exchange()
        .expectStatus().isOk();
    assertThat(articleRepository.findActiveById(articleId).block()).isNull();
  }

  @Test
  @DisplayName("리프레시 토큰으로 재발급하면 이전 토큰은 못 쓰고, 로그아웃하면 새 토큰도 못 쓴다")
  void refresh_rotatesToken_and_logout_revokesIt() {
    String email = "refresh-" + UUID.randomUUID() + "@example.com";
    register(email);
    String firstRefresh = (String) loginTokens(email).get("refreshToken");

    Map<?, ?> rotated = data(refresh(firstRefresh).expectStatus().isOk());
    String secondRefresh = (String) rotated.get("refreshToken");
    assertThat(secondRefresh).isNotEqualTo(firstRefresh);

    refresh(firstRefresh).expectStatus().isUnauthorized();

    webTestClient.post().uri("/api/auth/logout")
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rotated.get("accessToken"))
        .exchange()
        .expectStatus().isOk();

    refresh(secondRefresh).expectStatus().isUnauthorized();
  }

  @Test
  @DisplayName("리프레시 토큰은 액세스 토큰으로 쓸 수 없고, 토큰 없이 로그아웃하면 401")
  void refreshToken_isNotAccepted_asAccessToken() {
    String email = "type-" + UUID.randomUUID() + "@example.com";
    register(email);
    String refreshToken = (String) loginTokens(email).get("refreshToken");

    webTestClient.post().uri("/api/articles")
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshToken)
        .bodyValue(Map.of("title", "제목", "content", "본문입니다."))
        .exchange()
        .expectStatus().isUnauthorized();

    webTestClient.post().uri("/api/auth/logout").exchange().expectStatus().isUnauthorized();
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
  @DisplayName("토큰 없이 게시글을 작성하면 401 AUTH_UNAUTHORIZED, 없는 게시글 조회는 404 ARTICLE_NOT_FOUND")
  void insertArticle_withoutToken_and_getArticle_notFound() {
    webTestClient.post().uri("/api/articles")
        .bodyValue(Map.of("title", "제목", "content", "본문입니다."))
        .exchange()
        .expectStatus().isUnauthorized()
        .expectHeader().doesNotExist(HttpHeaders.WWW_AUTHENTICATE)
        .expectBody()
        .jsonPath("$.statusCode").isEqualTo("AUTH_UNAUTHORIZED")
        .jsonPath("$.method").isEqualTo("POST")
        .jsonPath("$.path").isEqualTo("/articles");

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

  @Test
  @DisplayName("게시글 목록은 최신순으로 한 페이지씩 조회된다")
  void getArticleList_paged() {
    String email = "page-" + UUID.randomUUID() + "@example.com";
    register(email);
    String accessToken = login(email);
    Object authorId = null;
    for (int i = 1; i <= 3; i++) {
      authorId = data(webTestClient.post().uri("/api/articles")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
          .bodyValue(Map.of("title", "글 " + i, "content", "본문입니다."))
          .exchange()
          .expectStatus().isOk()).get("authorId");
    }

    webTestClient.get().uri("/api/articles?authorId={authorId}&page=0&size=2", authorId)
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.data.content.length()").isEqualTo(2)
        .jsonPath("$.data.content[0].title").isEqualTo("글 3")
        .jsonPath("$.data.totalElements").isEqualTo(3)
        .jsonPath("$.data.totalPages").isEqualTo(2)
        .jsonPath("$.data.last").isEqualTo(false);

    webTestClient.get().uri("/api/articles?authorId={authorId}&page=1&size=2", authorId)
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.data.content.length()").isEqualTo(1)
        .jsonPath("$.data.content[0].title").isEqualTo("글 1")
        .jsonPath("$.data.last").isEqualTo(true);
  }

  @Test
  @DisplayName("SSE 는 알림이 없어도 연결 직후 응답을 시작한다 (keep-alive 15초를 기다리지 않는다)")
  void sse_respondsImmediatelyAfterConnect() {
    // SSE 리더는 주석 줄을 건너뛰므로 원시 바이트로 첫 조각을 읽는다
    Flux<String> firstChunk = WebClient.create("http://localhost:" + port)
        .get().uri("/api/notifications/sse")
        .accept(MediaType.TEXT_EVENT_STREAM)
        .exchangeToFlux(response -> response.bodyToFlux(DataBuffer.class))
        .map(buffer -> {
          String text = buffer.toString(StandardCharsets.UTF_8);
          DataBufferUtils.release(buffer);
          return text;
        })
        .take(1)
        .timeout(Duration.ofSeconds(3));

    StepVerifier.create(firstChunk)
        .assertNext(text -> assertThat(text).startsWith(":connected"))
        .verifyComplete();
  }

  @Test
  @DisplayName("알림 발행은 인증이 필요하고, 발행한 알림은 SSE 구독자에게 전달된다")
  void notification_publish_requiresAuth_and_reachesSseSubscriber() {
    String message = "sse-" + UUID.randomUUID();

    webTestClient.post().uri("/api/notifications")
        .bodyValue(Map.of("message", message))
        .exchange()
        .expectStatus().isUnauthorized()
        .expectBody()
        .jsonPath("$.statusCode").isEqualTo("AUTH_UNAUTHORIZED");

    String accessToken = registerAndLogin("sse");
    Flux<String> received = WebClient.create("http://localhost:" + port)
        .get().uri("/api/notifications/sse")
        .accept(MediaType.TEXT_EVENT_STREAM)
        .retrieve()
        .bodyToFlux(String.class)
        .filter(data -> data.contains(message));

    // 구독이 연결된 뒤에 발행된 알림만 받으므로, 받을 때까지 주기적으로 발행한다
    Disposable publisher = publishRepeatedly(accessToken, message);
    try {
      StepVerifier.create(received.take(1))
          .expectNextCount(1)
          .verifyComplete();
    } finally {
      publisher.dispose();
    }
  }

  @Test
  @DisplayName("WebSocket 은 토큰이 있어야 연결되고, 발행한 알림을 받는다")
  void notification_webSocket_requiresAuth_and_receives() {
    String message = "ws-" + UUID.randomUUID();
    URI uri = URI.create("ws://localhost:" + port + "/api/ws/notifications");
    ReactorNettyWebSocketClient client = new ReactorNettyWebSocketClient();

    StepVerifier.create(client.execute(uri, session -> session.receive().then()))
        .expectError()
        .verify(Duration.ofSeconds(10));

    String accessToken = registerAndLogin("ws");
    HttpHeaders headers = new HttpHeaders();
    headers.setBearerAuth(accessToken);
    Sinks.One<String> received = Sinks.one();
    Disposable publisher = publishRepeatedly(accessToken, message);
    try {
      StepVerifier.create(client.execute(uri, headers, session -> session.receive()
                  .map(WebSocketMessage::getPayloadAsText)
                  .filter(text -> text.contains(message))
                  .take(1)
                  .doOnNext(received::tryEmitValue)
                  .then())
              .then(received.asMono()))
          .assertNext(text -> assertThat(text).contains(message))
          .expectComplete()
          .verify(Duration.ofSeconds(15));
    } finally {
      publisher.dispose();
    }
  }

  @Test
  @DisplayName("CORS 사전 요청은 설정에 있는 출처만 허용한다")
  void cors_preflight() {
    webTestClient.options().uri("/api/articles")
        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
        .exchange()
        .expectStatus().isOk()
        .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173");

    webTestClient.options().uri("/api/articles")
        .header(HttpHeaders.ORIGIN, "https://evil.example.com")
        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
        .exchange()
        .expectStatus().isForbidden();
  }

  private String registerAndLogin(String prefix) {
    String email = prefix + "-" + UUID.randomUUID() + "@example.com";
    register(email);
    return login(email);
  }

  /** 0.3초마다 알림을 발행한다. 호출한 쪽에서 dispose 해야 한다 */
  private Disposable publishRepeatedly(String accessToken, String message) {
    WebClient client = WebClient.create("http://localhost:" + port);
    return Flux.interval(Duration.ofMillis(300))
        .take(40)
        .concatMap(tick -> client.post().uri("/api/notifications")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .bodyValue(Map.of("message", message))
            .retrieve()
            .toBodilessEntity())
        .subscribe();
  }

  private void register(String email) {
    webTestClient.post().uri("/api/auth/register")
        .bodyValue(Map.of("email", email, "password", PASSWORD, "name", "flow"))
        .exchange().expectStatus().isOk();
  }

  private String login(String email) {
    return (String) loginTokens(email).get("accessToken");
  }

  private Map<?, ?> loginTokens(String email) {
    return data(webTestClient.post().uri("/api/auth/login")
        .bodyValue(Map.of("email", email, "password", PASSWORD))
        .exchange()
        .expectStatus().isOk());
  }

  private WebTestClient.ResponseSpec refresh(String refreshToken) {
    return webTestClient.post().uri("/api/auth/token/refresh")
        .bodyValue(Map.of("refreshToken", refreshToken))
        .exchange();
  }

  /** 응답 본문의 data 객체 */
  private Map<?, ?> data(WebTestClient.ResponseSpec response) {
    return (Map<?, ?>) response.expectBody(Map.class).returnResult().getResponseBody().get("data");
  }
}
