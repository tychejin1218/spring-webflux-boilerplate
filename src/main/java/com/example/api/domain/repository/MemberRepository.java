package com.example.api.domain.repository;

import com.example.api.domain.entity.Member;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

/**
 * 회원 R2DBC Repository
 */
public interface MemberRepository extends ReactiveCrudRepository<Member, Long> {

  /**
   * 이메일로 회원 조회 (삭제되지 않은 회원만)
   *
   * @param email 이메일
   * @return 회원 (미존재 시 빈 Mono)
   */
  @Query("SELECT * FROM app_member WHERE email = :email AND is_deleted = FALSE")
  Mono<Member> findActiveByEmail(String email);

  /**
   * 이메일 존재 여부 확인
   *
   * @param email 이메일
   * @return 존재하면 true
   */
  @Query("SELECT COUNT(*) > 0 FROM app_member WHERE email = :email AND is_deleted = FALSE")
  Mono<Boolean> existsActiveByEmail(String email);
}
