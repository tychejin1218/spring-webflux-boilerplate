package com.example.api.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 알림 DTO 모음
 */
public class NotificationDto {

  /** 알림 발행 요청 */
  @Getter
  @Setter
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "알림 발행 요청")
  public static class PublishRequest {

    @Schema(description = "알림 메시지", example = "새 댓글이 달렸습니다.")
    @NotBlank
    @Size(max = 500)
    private String message;
  }

  /** 알림 응답 (SSE/WebSocket으로 브로드캐스트) */
  @Getter
  @Setter
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "알림 응답")
  public static class NotificationResponse {

    @Schema(description = "알림 ID")
    private Long id;

    @Schema(description = "메시지")
    private String message;

    @Schema(description = "발행 시각")
    private LocalDateTime publishedAt;

    /**
     * 메시지 + 발행 시각으로 NotificationResponse 생성
     *
     * @param id      알림 ID (시퀀스)
     * @param message 메시지
     * @return 알림 응답
     */
    public static NotificationResponse of(Long id, String message) {
      return NotificationResponse.builder()
          .id(id)
          .message(message)
          .publishedAt(LocalDateTime.now())
          .build();
    }
  }
}
