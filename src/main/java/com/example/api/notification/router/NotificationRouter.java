package com.example.api.notification.router;

import static org.springframework.web.reactive.function.server.RequestPredicates.accept;
import static org.springframework.web.reactive.function.server.RouterFunctions.route;

import com.example.api.notification.handler.NotificationHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * 알림 함수형 라우터
 *
 * <p>{@code @RestController} 방식과의 비교를 위해 의도적으로 함수형 라우팅으로 구성한다
 * 같은 패키지 내에서 두 가지 패턴을 모두 시연할 수 있다 (article은 어노테이션, notification은 함수형)
 */
@Configuration
public class NotificationRouter {

  /**
   * 알림 라우트 등록
   *
   * @param handler 알림 핸들러
   * @return 라우터 함수
   */
  @Bean
  public RouterFunction<ServerResponse> notificationRoutes(NotificationHandler handler) {
    return route()
        .POST("/notifications", accept(MediaType.APPLICATION_JSON), handler::publish)
        .GET("/notifications/sse", accept(MediaType.TEXT_EVENT_STREAM), handler::streamSse)
        .build();
  }
}
