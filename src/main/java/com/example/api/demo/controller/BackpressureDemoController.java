package com.example.api.demo.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

/**
 * 백프레셔 전략 데모 컨트롤러
 *
 * <p>빠른 producer(emit interval 1ms)와 느린 downstream(처리 100ms)의 시나리오에서
 * Buffer / Drop / Latest / Error 전략별 차이를 직접 확인할 수 있다
 *
 * <p>구독 시 curl 옵션:
 * <pre>
 *   curl -N "http://localhost:9091/api/demo/backpressure?strategy=buffer&amp;count=50"
 *   curl -N "http://localhost:9091/api/demo/backpressure?strategy=drop&amp;count=50"
 *   curl -N "http://localhost:9091/api/demo/backpressure?strategy=latest&amp;count=50"
 * </pre>
 *
 * <h2>전략별 동작 요약</h2>
 * <ul>
 *   <li><b>BUFFER</b> — 모든 메시지를 메모리에 적재 (OOM 위험, 손실 없음)</li>
 *   <li><b>DROP</b> — 다운스트림이 처리 불가하면 새 메시지 폐기 (오래된 데이터 우선)</li>
 *   <li><b>LATEST</b> — 항상 최신값만 유지하고 이전 값 폐기 (실시간 상태 동기화에 적합)</li>
 *   <li><b>ERROR</b> — 처리 한계 초과 시 OverflowException 발생 (실패를 즉시 신호)</li>
 * </ul>
 */
@Slf4j
@Tag(name = "백프레셔 데모", description = "Reactor 백프레셔 전략 비교")
@RestController
@RequestMapping("/demo")
public class BackpressureDemoController {

  private static final Duration EMIT_INTERVAL = Duration.ofMillis(1);
  private static final Duration PROCESS_DELAY = Duration.ofMillis(100);

  /**
   * 백프레셔 전략별 스트림 발행
   *
   * @param strategy 전략 (buffer | drop | latest | error)
   * @param count    발행 개수
   * @return SSE 텍스트 스트림
   */
  @Operation(summary = "백프레셔 전략 비교",
      description = "빠른 producer + 느린 consumer 시나리오에서 전략별 결과를 확인합니다.")
  @GetMapping(value = "/backpressure", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public Flux<String> backpressure(
      @RequestParam(defaultValue = "buffer") String strategy,
      @RequestParam(defaultValue = "20") Long count) {

    Flux<Long> source = Flux.interval(EMIT_INTERVAL)
        .take(count)
        .doOnNext(i -> log.debug("emit  {}", i));

    Flux<Long> withStrategy = switch (strategy.toLowerCase(Locale.ROOT)) {
      case "drop"   -> source.onBackpressureDrop(dropped ->
          log.warn("backpressure DROP: {}", dropped));
      case "latest" -> source.onBackpressureLatest();
      case "error"  -> source.onBackpressureError();
      default       -> source.onBackpressureBuffer();
    };

    return withStrategy
        .publishOn(Schedulers.single(), 1)
        .delayElements(PROCESS_DELAY)
        .map(i -> String.format("processed=%d strategy=%s", i, strategy))
        .doOnNext(log::debug);
  }
}
