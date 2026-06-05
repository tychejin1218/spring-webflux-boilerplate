package com.example.api.external.controller;

import com.example.api.common.response.BaseResponse;
import com.example.api.external.client.ExternalApiClient;
import com.example.api.external.dto.ExternalPostDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 외부 API 호출 데모 컨트롤러
 *
 * <p>Resilience4j 데코레이션이 적용된 WebClient 호출을 시연한다
 */
@Tag(name = "외부 API", description = "WebClient + Resilience4j 데모")
@RestController
@RequestMapping("/external")
@RequiredArgsConstructor
public class ExternalController {

  private final ExternalApiClient externalApiClient;

  /**
   * 외부 게시글 단건 조회
   *
   * @param id 외부 게시글 ID
   * @return 게시글 응답
   */
  @Operation(summary = "외부 게시글 단건 조회",
      description = "JSONPlaceholder의 게시글을 회복탄력성 패턴으로 조회합니다.")
  @GetMapping("/posts/{id}")
  public Mono<BaseResponse<ExternalPostDto>> getPost(@PathVariable Long id) {
    return externalApiClient.getPost(id).map(BaseResponse::ok);
  }

  /**
   * 외부 게시글 목록 조회
   *
   * @return 게시글 스트림
   */
  @Operation(summary = "외부 게시글 목록 조회",
      description = "JSONPlaceholder의 게시글 목록을 회복탄력성 패턴으로 조회합니다.")
  @GetMapping("/posts")
  public Flux<ExternalPostDto> getPostList() {
    return externalApiClient.getPostList();
  }
}
