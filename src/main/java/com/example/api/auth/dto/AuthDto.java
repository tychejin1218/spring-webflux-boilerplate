package com.example.api.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 인증 DTO 모음
 */
public class AuthDto {

  /** 회원가입 요청 */
  @Getter
  @Setter
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "회원가입 요청")
  public static class RegisterRequest {

    @Schema(description = "이메일", example = "user@example.com")
    @NotBlank
    @Email
    @Size(max = 100)
    private String email;

    @Schema(description = "비밀번호 (8자 이상)", example = "P@ssw0rd!")
    @NotBlank
    @Size(min = 8, max = 50)
    private String password;

    @Schema(description = "이름", example = "홍길동")
    @NotBlank
    @Size(max = 50)
    private String name;
  }

  /** 로그인 요청 */
  @Getter
  @Setter
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "로그인 요청")
  public static class LoginRequest {

    @Schema(description = "이메일", example = "user@example.com")
    @NotBlank
    @Email
    private String email;

    @Schema(description = "비밀번호", example = "P@ssw0rd!")
    @NotBlank
    private String password;
  }

  /** 토큰 재발급 요청 */
  @Getter
  @Setter
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "토큰 재발급 요청")
  public static class RefreshRequest {

    @Schema(description = "리프레시 토큰")
    @NotBlank
    private String refreshToken;
  }

  /** 인증 토큰 응답 */
  @Getter
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "인증 토큰 응답")
  public static class TokenResponse {

    @Schema(description = "액세스 토큰")
    private String accessToken;

    @Schema(description = "리프레시 토큰")
    private String refreshToken;

    @Schema(description = "토큰 타입", example = "Bearer")
    private String tokenType;

    /**
     * 토큰 쌍으로부터 응답 생성
     *
     * @param accessToken  액세스 토큰
     * @param refreshToken 리프레시 토큰
     * @return 토큰 응답
     */
    public static TokenResponse of(String accessToken, String refreshToken) {
      return TokenResponse.builder()
          .accessToken(accessToken)
          .refreshToken(refreshToken)
          .tokenType("Bearer")
          .build();
    }
  }
}
