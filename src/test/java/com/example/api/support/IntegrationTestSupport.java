package com.example.api.support;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL, Redis 컨테이너를 띄우는 통합 테스트 베이스 클래스
 *
 * <p>{@code @SpringBootTest} 테스트는 이 클래스를 상속한다. 컨테이너는 JVM 당 한 번만 띄워
 * 모든 하위 테스트가 공유하고, JVM 이 끝날 때 Testcontainers 가 정리한다. Docker 가 필요하다.
 *
 * <p>스키마는 운영과 같이 Flyway 마이그레이션({@code db/migration})으로 만든다.
 * 계정은 {@code datasource-local.yml} 과 같게 맞추고, 접속 주소만 컨테이너 주소로 덮어쓴다.
 */
@SuppressWarnings({"PMD.AbstractClassWithoutAbstractMethod", "resource"})
public abstract class IntegrationTestSupport {

  private static final int POSTGRES_PORT = 5432;
  private static final int REDIS_PORT = 6379;

  private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine")
      .withDatabaseName("app")
      .withUsername("app")
      .withPassword("app");

  private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.0")
      .withExposedPorts(REDIS_PORT);

  static {
    POSTGRES.start();
    REDIS.start();
  }

  @DynamicPropertySource
  static void registerProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.r2dbc.url", () -> url("r2dbc"));
    registry.add("spring.datasource.url", () -> url("jdbc"));
    registry.add("spring.flyway.url", () -> url("jdbc"));
    registry.add("spring.data.redis.host", REDIS::getHost);
    registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(REDIS_PORT));
  }

  private static String url(String scheme) {
    return String.format("%s:postgresql://%s:%d/app",
        scheme, POSTGRES.getHost(), POSTGRES.getMappedPort(POSTGRES_PORT));
  }
}
