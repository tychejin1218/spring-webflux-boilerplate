package com.example.api.config;

import com.example.api.common.constants.Constants;
import io.micrometer.context.ContextRegistry;
import jakarta.annotation.PostConstruct;
import org.slf4j.MDC;
import org.springframework.context.annotation.Configuration;

/**
 * Reactor Context → MDC 전파 설정
 *
 * <p>{@code spring.reactor.context-propagation=auto} 로 Reactor 의 자동 컨텍스트 전파를 켜고,
 * 여기서 traceId 키를 MDC 와 연결한다. 연산자가 실행되는 스레드마다 Reactor Context 의 값이
 * MDC 에 복원되므로 스레드가 바뀌어도 로그에 traceId 가 찍힌다
 *
 * <p>코드에서 MDC 를 직접 쓰지는 않는다. 값은 {@code ContextHolder} 로 Reactor Context 에서 읽는다
 */
@Configuration
public class ContextPropagationConfig {

  /**
   * traceId 키의 MDC 접근자 등록
   */
  @PostConstruct
  public void registerMdcAccessor() {
    ContextRegistry.getInstance().registerThreadLocalAccessor(
        Constants.CTX_KEY_TRACE_ID,
        () -> MDC.get(Constants.CTX_KEY_TRACE_ID),
        value -> MDC.put(Constants.CTX_KEY_TRACE_ID, value),
        () -> MDC.remove(Constants.CTX_KEY_TRACE_ID));
  }
}
