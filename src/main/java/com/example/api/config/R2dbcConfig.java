package com.example.api.config;

import com.example.api.common.reactive.ContextHolder;
import io.r2dbc.spi.ConnectionFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.ReactiveAuditorAware;
import org.springframework.data.r2dbc.config.EnableR2dbcAuditing;
import org.springframework.data.r2dbc.repository.config.EnableR2dbcRepositories;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.transaction.ReactiveTransactionManager;

/**
 * R2DBC 설정
 *
 * <p>Spring Boot의 R2DBC AutoConfiguration이 ConnectionFactory와 R2dbcEntityTemplate은
 * 자동 등록하지만, ReactiveTransactionManager는 명시적으로 등록해야
 * {@code @Transactional}이 정상 동작한다
 *
 * <p>{@code @EnableR2dbcAuditing}으로 Entity의 생성/수정 일시와 생성자/수정자 자동 기록 활성화
 */
@Configuration
@EnableR2dbcAuditing
@EnableR2dbcRepositories(basePackages = "com.example.api.domain.repository")
public class R2dbcConfig {

  /**
   * 반응형 트랜잭션 매니저 등록
   *
   * <p>{@code @Transactional}이 적용된 메서드를 R2DBC 트랜잭션으로 묶는다
   * 조회 메서드에는 {@code @Transactional(readOnly = true)}를 사용해
   * Auto-commit으로 처리되도록 명시한다 (Read Replica 라우팅은 ConnectionFactory 분리 필요)
   *
   * @param connectionFactory R2DBC 커넥션 팩토리
   * @return 반응형 트랜잭션 매니저
   */
  @Bean
  public ReactiveTransactionManager transactionManager(ConnectionFactory connectionFactory) {
    return new R2dbcTransactionManager(connectionFactory);
  }

  /**
   * 생성자/수정자({@code @CreatedBy}, {@code @LastModifiedBy}) 공급자
   *
   * <p>Reactor Context 의 인증 사용자 ID 를 문자열로 돌려준다
   * 회원가입처럼 인증 전 요청은 값이 없어 컬럼이 NULL 로 남는다
   *
   * @return 현재 사용자 ID 공급자
   */
  @Bean
  public ReactiveAuditorAware<String> auditorAware() {
    return () -> ContextHolder.getUserId().map(String::valueOf);
  }
}
