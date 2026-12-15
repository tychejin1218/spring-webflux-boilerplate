package com.example.api.common.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 페이징 응답
 *
 * @param <T> 목록 항목 타입
 */
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Schema(description = "페이징 응답")
public class PageResponse<T> {

  @Schema(description = "현재 페이지의 항목")
  private List<T> content;

  @Schema(description = "페이지 번호 (0부터)", example = "0")
  private int page;

  @Schema(description = "페이지 크기", example = "20")
  private int size;

  @Schema(description = "전체 항목 수", example = "42")
  private long totalElements;

  @Schema(description = "전체 페이지 수", example = "3")
  private int totalPages;

  @Schema(description = "마지막 페이지 여부")
  private boolean last;

  /**
   * 페이징 응답 생성
   *
   * @param content       현재 페이지의 항목
   * @param totalElements 전체 항목 수
   * @param page          페이지 번호 (0부터)
   * @param size          페이지 크기
   * @param <T>           항목 타입
   * @return 페이징 응답
   */
  public static <T> PageResponse<T> of(List<T> content, long totalElements, int page, int size) {
    int totalPages = size > 0 ? (int) Math.ceil((double) totalElements / size) : 1;
    return PageResponse.<T>builder()
        .content(content)
        .page(page)
        .size(size)
        .totalElements(totalElements)
        .totalPages(totalPages)
        .last(page >= totalPages - 1)
        .build();
  }
}
