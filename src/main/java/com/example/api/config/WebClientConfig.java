package com.example.api.config;

import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

/**
 * WebClient 설정
 *
 * <p>외부 API 호출 전용 WebClient를 생성한다
 * 커넥션 풀, 타임아웃, 헤더 등을 명시적으로 구성하여 운영 환경에서 예측 가능한 동작 보장
 *
 * <p>Resilience4j 데코레이션({@code @CircuitBreaker}, {@code @Retry} 등)은
 * 호출하는 클라이언트 메서드에 적용한다
 */
@Slf4j
@Configuration
public class WebClientConfig {

  private static final int CONNECT_TIMEOUT_MS = 2000;
  private static final int READ_TIMEOUT_SEC = 5;
  private static final int WRITE_TIMEOUT_SEC = 5;
  private static final int MAX_CONNECTIONS = 100;
  private static final Duration MAX_IDLE_TIME = Duration.ofSeconds(20);

  /**
   * 외부 API 전용 WebClient
   *
   * @param baseUrl external.api.base-url 프로퍼티
   * @return WebClient
   */
  @Bean
  public WebClient externalApiWebClient(@Value("${external.api.base-url}") String baseUrl) {
    ConnectionProvider connectionProvider = ConnectionProvider.builder("external-api")
        .maxConnections(MAX_CONNECTIONS)
        .maxIdleTime(MAX_IDLE_TIME)
        .pendingAcquireTimeout(Duration.ofSeconds(5))
        .build();

    HttpClient httpClient = HttpClient.create(connectionProvider)
        .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MS)
        .doOnConnected(conn -> conn
            .addHandlerLast(new ReadTimeoutHandler(READ_TIMEOUT_SEC, TimeUnit.SECONDS))
            .addHandlerLast(new WriteTimeoutHandler(WRITE_TIMEOUT_SEC, TimeUnit.SECONDS)));

    return WebClient.builder()
        .baseUrl(baseUrl)
        .clientConnector(new ReactorClientHttpConnector(httpClient))
        .build();
  }
}
