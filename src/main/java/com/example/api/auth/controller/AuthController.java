package com.example.api.auth.controller;

import com.example.api.auth.dto.AuthDto;
import com.example.api.auth.service.AuthService;
import com.example.api.common.response.BaseResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * 인증 REST 컨트롤러
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController implements AuthControllerDocs {

  private final AuthService authService;

  @Override
  @PostMapping("/register")
  public Mono<BaseResponse<AuthDto.TokenResponse>> register(
      @Valid @RequestBody AuthDto.RegisterRequest request) {
    return authService.register(request).map(BaseResponse::ok);
  }

  @Override
  @PostMapping("/login")
  public Mono<BaseResponse<AuthDto.TokenResponse>> login(
      @Valid @RequestBody AuthDto.LoginRequest request) {
    return authService.login(request).map(BaseResponse::ok);
  }

  @Override
  @PostMapping("/token/refresh")
  public Mono<BaseResponse<AuthDto.TokenResponse>> refresh(
      @Valid @RequestBody AuthDto.RefreshRequest request) {
    return authService.refresh(request).map(BaseResponse::ok);
  }

  @Override
  @PostMapping("/logout")
  public Mono<BaseResponse<Void>> logout() {
    return authService.logout().thenReturn(BaseResponse.ok());
  }
}
