package com.example.api.domain.repository;

import com.example.api.domain.entity.Article;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 게시글 R2DBC Repository
 *
 * <p>{@link ReactiveCrudRepository}는 모든 메서드가 {@code Mono}/{@code Flux}를 반환한다
 * 쿼리 메서드도 비차단으로 실행되며, 구독되기 전까지는 실제 DB I/O가 발생하지 않는다
 */
public interface ArticleRepository extends ReactiveCrudRepository<Article, Long> {

  /**
   * 삭제되지 않은 게시글 단건 조회
   *
   * @param id 게시글 ID
   * @return 게시글 (미존재 시 빈 Mono)
   */
  @Query("SELECT * FROM app_article WHERE id = :id AND is_deleted = FALSE")
  Mono<Article> findActiveById(Long id);

  /**
   * 삭제되지 않은 게시글 전체 조회 (최신순)
   *
   * @return 게시글 스트림
   */
  @Query("SELECT * FROM app_article WHERE is_deleted = FALSE ORDER BY created_ts DESC")
  Flux<Article> findAllActive();

  /**
   * 작성자별 게시글 조회 (최신순)
   *
   * @param authorId 작성자 ID
   * @return 게시글 스트림
   */
  @Query("SELECT * FROM app_article WHERE author_id = :authorId AND is_deleted = FALSE "
      + "ORDER BY created_ts DESC")
  Flux<Article> findAllActiveByAuthorId(Long authorId);

  /**
   * 조회수 1 증가
   *
   * <p>엔티티를 읽어 저장하지 않고 UPDATE 한 번으로 올려 동시 요청에서도 값이 유실되지 않는다
   * 수정일시·수정자는 바꾸지 않는다
   *
   * @param id 게시글 ID
   * @return 변경된 행 수 (게시글이 없거나 삭제됐으면 0)
   */
  @Modifying
  @Query("UPDATE app_article SET view_count = view_count + 1 "
      + "WHERE id = :id AND is_deleted = FALSE")
  Mono<Integer> increaseViewCount(Long id);
}
