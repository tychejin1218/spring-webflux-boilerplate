package com.example.api.domain.repository;

import com.example.api.config.R2dbcConfig;
import com.example.api.domain.entity.Article;
import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.r2dbc.connection.init.ConnectionFactoryInitializer;
import org.springframework.r2dbc.connection.init.ResourceDatabasePopulator;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import reactor.test.StepVerifier;

/**
 * {@link ArticleRepository} 통합 테스트
 *
 * <p>{@code @DataR2dbcTest} 슬라이스로 R2DBC 와 Repository 만 로드한다. 웹, Redis, Security 등
 * 나머지 빈은 띄우지 않으므로 외부 의존성 없이 빠르게 시작된다.
 *
 * <p>Testcontainers PostgreSQL 에 {@code @ServiceConnection} 으로 접속 정보를 연결하고,
 * 스키마는 Flyway 대신 R2DBC ConnectionFactoryInitializer 로 마이그레이션 스크립트를 적용한다.
 * {@link R2dbcConfig} 를 가져와 감사(auditing)와 트랜잭션 매니저를 운영 설정과 맞춘다.
 */
@Testcontainers
@DataR2dbcTest
@Import({R2dbcConfig.class, ArticleRepositoryTest.SchemaConfig.class})
class ArticleRepositoryTest {

  @Container
  @ServiceConnection
  private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

  @Autowired
  private ArticleRepository articleRepository;

  @TestConfiguration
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
  @DisplayName("findAllActiveByAuthorId는 다른 작성자 글을 제외하고, 건수도 작성자 기준이다")
  void findAllActiveByAuthorId_filters_by_author() {
    StepVerifier.create(
            articleRepository.save(Article.of("a", "1", 1L))
                .then(articleRepository.save(Article.of("b", "2", 1L)))
                .then(articleRepository.save(Article.of("c", "3", 2L)))
                .thenMany(articleRepository.findAllActiveByAuthorId(1L, 10, 0L)))
        .expectNextCount(2)
        .verifyComplete();

    StepVerifier.create(articleRepository.countActiveByAuthorId(1L))
        .expectNext(2L)
        .verifyComplete();
    StepVerifier.create(articleRepository.countActive())
        .expectNext(3L)
        .verifyComplete();
  }

  @Test
  @DisplayName("findAllActive는 최신순으로 limit, offset 만큼만 조회하고 삭제된 글은 제외한다")
  void findAllActive_pages_in_latest_order() {
    articleRepository.save(Article.of("1번", "본문", 1L)).block();
    articleRepository.save(Article.of("2번", "본문", 1L)).block();
    articleRepository.save(Article.of("3번", "본문", 1L)).block();
    articleRepository.save(Article.of("삭제", "본문", 1L))
        .map(Article::softDelete)
        .flatMap(articleRepository::save)
        .block();

    StepVerifier.create(articleRepository.findAllActive(2, 0L).map(Article::getTitle))
        .expectNext("3번", "2번")
        .verifyComplete();
    StepVerifier.create(articleRepository.findAllActive(2, 2L).map(Article::getTitle))
        .expectNext("1번")
        .verifyComplete();
    StepVerifier.create(articleRepository.countActive())
        .expectNext(3L)
        .verifyComplete();
  }
}
