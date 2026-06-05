package com.example.api.common.reactive;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/**
 * Reactor Scheduler 제공자
 *
 * <p>WebFlux의 기본 워커 스레드(Netty Event Loop)에서 블로킹 작업을 수행하면
 * 전체 처리량이 급격히 떨어진다. 블로킹 호출은 반드시 별도 스케줄러로 격리해야 한다
 *
 * <h2>스케줄러 선택 가이드</h2>
 * <table>
 *   <caption>스케줄러 종류와 용도</caption>
 *   <tr><th>스케줄러</th><th>스레드</th><th>용도</th></tr>
 *   <tr><td>parallel()</td><td>CPU 코어 수</td><td>CPU 바운드 (계산)</td></tr>
 *   <tr><td>boundedElastic()</td><td>최대 CPU x 10 (기본)</td><td>I/O 블로킹 (JDBC, 파일)</td></tr>
 *   <tr><td>single()</td><td>1개</td><td>순차 처리 보장 필요 시</td></tr>
 *   <tr><td>immediate()</td><td>현재</td><td>스레드 전환 없음 (테스트 등)</td></tr>
 * </table>
 *
 * <p>사용 예 — JDBC 호출을 격리:
 * <pre>
 * return Mono.fromCallable(() -&gt; jdbcTemplate.queryForList("..."))
 *     .subscribeOn(SchedulerProvider.boundedElastic());
 * </pre>
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class SchedulerProvider {

  /**
   * I/O 블로킹 작업용 스케줄러
   *
   * <p>JDBC, 파일 I/O, 동기 HTTP 클라이언트 등 블로킹 호출을 격리한다
   * 기본 스레드 풀 크기는 CPU 코어 수 x 10
   *
   * @return Reactor boundedElastic 스케줄러
   */
  public static Scheduler boundedElastic() {
    return Schedulers.boundedElastic();
  }

  /**
   * CPU 바운드 작업용 스케줄러
   *
   * <p>해시 계산, 인코딩/디코딩 등 CPU 집약적 작업에 사용
   * 기본 스레드 풀 크기는 CPU 코어 수
   *
   * @return Reactor parallel 스케줄러
   */
  public static Scheduler parallel() {
    return Schedulers.parallel();
  }
}
