package com.example.api.auth.controller;

import com.example.api.auth.dto.AuthDto;
import com.example.api.common.response.BaseResponse;
import com.example.api.common.response.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import reactor.core.publisher.Mono;

/**
 * 인증 컨트롤러 문서화 인터페이스
 */
@Tag(name = "인증", description = "회원가입/로그인/토큰 재발급/로그아웃 API")
public interface AuthControllerDocs {

  /**
   * 회원가입
   *
   * @param request 회원가입 요청
   * @return 토큰 응답
   */
  @Operation(summary = "회원가입", description = "이메일·비밀번호·이름으로 회원가입 후 토큰을 발급합니다.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "가입 성공",
          content = @Content(schema = @Schema(implementation = AuthDto.TokenResponse.class))),
      @ApiResponse(responseCode = "409", description = "이메일 중복",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  Mono<BaseResponse<AuthDto.TokenResponse>> register(AuthDto.RegisterRequest request);

  /**
   * 로그인
   *
   * @param request 로그인 요청
   * @return 토큰 응답
   */
  @Operation(summary = "로그인", description = "이메일·비밀번호로 인증 후 토큰을 발급합니다.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "로그인 성공"),
      @ApiResponse(responseCode = "401", description = "인증 실패",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  Mono<BaseResponse<AuthDto.TokenResponse>> login(AuthDto.LoginRequest request);

  /**
   * 토큰 재발급
   *
   * @param request 재발급 요청
   * @return 토큰 응답
   */
  @Operation(summary = "토큰 재발급",
      description = "리프레시 토큰으로 새 액세스·리프레시 토큰을 발급합니다. 이전 리프레시 토큰은 쓸 수 없게 됩니다.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "재발급 성공"),
      @ApiResponse(responseCode = "401", description = "리프레시 토큰이 유효하지 않음",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  Mono<BaseResponse<AuthDto.TokenResponse>> refresh(AuthDto.RefreshRequest request);

  /**
   * 로그아웃
   *
   * @return 빈 응답
   */
  @Operation(summary = "로그아웃", description = "현재 사용자의 리프레시 토큰을 삭제합니다. 액세스 토큰이 필요합니다.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "로그아웃 성공"),
      @ApiResponse(responseCode = "401", description = "인증 정보 없음",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  Mono<BaseResponse<Void>> logout();
}
