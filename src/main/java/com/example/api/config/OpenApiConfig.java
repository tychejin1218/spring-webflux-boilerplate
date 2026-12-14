package com.example.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI(Swagger) 설정
 *
 * <p>WebFlux 환경에서도 동일한 GroupedOpenApi 패턴을 유지한다
 * 신규 패키지 추가 시 본 클래스에 GroupedOpenApi 빈을 등록한다
 *
 * <p>알림(/notifications) 은 함수형 라우터라 문서화 대상이 없어 그룹을 두지 않는다
 */
@Configuration
public class OpenApiConfig {

  private static final String SECURITY_SCHEME_NAME = "JWTAuth";

  /**
   * OpenAPI 기본 정보와 JWT Bearer 보안 스키마
   *
   * @return OpenAPI 정보
   */
  @Bean
  public OpenAPI openApi() {
    return new OpenAPI()
        .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))
        .components(new Components()
            .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                .name(SECURITY_SCHEME_NAME)
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")))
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
