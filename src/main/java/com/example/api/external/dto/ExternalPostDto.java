package com.example.api.external.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 외부 API(JSONPlaceholder) 게시글 응답 DTO
 *
 * <p>외부 JSON을 역직렬화하기 위해 {@code @Setter} + {@code @NoArgsConstructor} 사용
 */
@Getter
@Setter
@NoArgsConstructor
@Schema(description = "외부 API 게시글 응답")
public class ExternalPostDto {

  @Schema(description = "사용자 ID")
  private Long userId;

  @Schema(description = "게시글 ID")
  private Long id;

  @Schema(description = "제목")
  private String title;

  @Schema(description = "본문")
  private String body;
}
