package com.example.api.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI(Swagger) 설정
 *
 * <p>WebFlux 환경에서도 동일한 GroupedOpenApi 패턴을 유지한다
 * 신규 패키지 추가 시 본 클래스에 GroupedOpenApi 빈을 등록한다
 */
@Configuration
public class OpenApiConfig {

  /**
   * OpenAPI 기본 정보
   *
   * @return OpenAPI 정보
   */
  @Bean
  public OpenAPI openApi() {
    return new OpenAPI()
        .info(new Info()
            .title("Spring WebFlux Boilerplate API")
            .version("v1.0.0")
            .description("반응형(WebFlux + R2DBC) 기반 백엔드 보일러플레이트 API"));
  }

  /**
   * 게시글 API 그룹
   *
   * @return 게시글 그룹
   */
  @Bean
  public GroupedOpenApi articleApi() {
    return GroupedOpenApi.builder()
        .group("게시글 API")
        .pathsToMatch("/articles/**")
        .build();
  }

  /**
   * 인증 API 그룹
   *
   * @return 인증 그룹
   */
  @Bean
  public GroupedOpenApi authApi() {
    return GroupedOpenApi.builder()
        .group("인증 API")
        .pathsToMatch("/auth/**")
        .build();
  }

  /**
   * 외부 API 그룹
   *
   * @return 외부 그룹
   */
  @Bean
  public GroupedOpenApi externalApi() {
    return GroupedOpenApi.builder()
        .group("외부 API")
        .pathsToMatch("/external/**")
        .build();
  }

  /**
   * 알림 API 그룹 (SSE + WebSocket)
   *
   * @return 알림 그룹
   */
  @Bean
  public GroupedOpenApi notificationApi() {
    return GroupedOpenApi.builder()
        .group("알림 API")
        .pathsToMatch("/notifications/**")
        .build();
  }

  /**
   * 데모 API 그룹 (백프레셔 등)
   *
   * @return 데모 그룹
   */
  @Bean
  public GroupedOpenApi demoApi() {
    return GroupedOpenApi.builder()
        .group("데모 API")
        .pathsToMatch("/demo/**")
        .build();
  }
}
