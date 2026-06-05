package com.example.api.domain.repository;

import com.example.api.domain.entity.Article;
import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.r2dbc.connection.init.ConnectionFactoryInitializer;
import org.springframework.r2dbc.connection.init.ResourceDatabasePopulator;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import reactor.test.StepVerifier;

/**
 * {@link ArticleRepository} 통합 테스트
 *
 * <p>Testcontainers로 PostgreSQL 컨테이너를 부트스트랩하고, R2DBC만으로 스키마를 적용한다
 * (Flyway는 JDBC 기반이라 테스트 부담을 줄이기 위해 R2DBC ConnectionFactoryInitializer 사용)
 *
 * <p>전체 Spring Boot 컨텍스트가 로드되지만, properties로 외부 의존성(JWT secret 등)을
 * 최소화하여 테스트가 빠르게 시작되도록 한다
 */
@Testcontainers
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
        "spring.flyway.enabled=false",
        "spring.autoconfigure.exclude="
            + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
            + "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration,"
            + "org.springframework.boot.autoconfigure.data.redis.RedisReactiveAutoConfiguration",
        "jwt.secret=test-secret-key-must-be-at-least-32-bytes-long-for-hs256",
        "jwt.access-token-validity-ms=60000",
        "jwt.refresh-token-validity-ms=600000",
        "external.api.base-url=http://localhost:0"
    })
class ArticleRepositoryTest {

  @Container
  static PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
      .withDatabaseName("app")
      .withUsername("app")
      .withPassword("app");

  @DynamicPropertySource
  static void registerProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.r2dbc.url", () -> String.format(
        "r2dbc:postgresql://%s:%d/%s",
        POSTGRES.getHost(),
        POSTGRES.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT),
        POSTGRES.getDatabaseName()));
    registry.add("spring.r2dbc.username", POSTGRES::getUsername);
    registry.add("spring.r2dbc.password", POSTGRES::getPassword);
  }

  @Configuration
  static class SchemaConfig {
    @Bean
    ConnectionFactoryInitializer initializer(ConnectionFactory connectionFactory) {
      ConnectionFactoryInitializer initializer = new ConnectionFactoryInitializer();
      initializer.setConnectionFactory(connectionFactory);
      ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
      populator.addScript(new ClassPathResource("db/migration/V1__create_article.sql"));
      initializer.setDatabasePopulator(populator);
      return initializer;
    }
  }

  @Autowired
  private ArticleRepository articleRepository;

  @BeforeEach
  void cleanUp() {
    articleRepository.deleteAll().block();
  }

  @Test
  @DisplayName("save 후 findActiveById로 조회 가능하다")
  void save_then_findActiveById() {
    Article article = Article.of("제목", "본문", 1L);

    StepVerifier.create(articleRepository.save(article)
            .flatMap(saved -> articleRepository.findActiveById(saved.getId())))
        .expectNextMatches(found -> "제목".equals(found.getTitle()))
        .verifyComplete();
  }

  @Test
  @DisplayName("softDelete 후에는 findActiveById가 빈 결과를 반환한다")
  void findActiveById_excludes_soft_deleted() {
    Article article = Article.of("제목", "본문", 1L);

    StepVerifier.create(articleRepository.save(article)
            .map(Article::softDelete)
            .flatMap(articleRepository::save)
            .flatMap(saved -> articleRepository.findActiveById(saved.getId())))
        .verifyComplete();
  }

  @Test
  @DisplayName("findAllActiveByAuthorId는 다른 작성자 글을 제외한다")
  void findAllActiveByAuthorId_filters_by_author() {
    StepVerifier.create(
            articleRepository.save(Article.of("a", "1", 1L))
                .then(articleRepository.save(Article.of("b", "2", 1L)))
                .then(articleRepository.save(Article.of("c", "3", 2L)))
                .thenMany(articleRepository.findAllActiveByAuthorId(1L)))
        .expectNextCount(2)
        .verifyComplete();
  }
}
