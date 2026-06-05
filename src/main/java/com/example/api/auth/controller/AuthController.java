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
  @PostMapping("/sign-up")
  public Mono<BaseResponse<AuthDto.TokenResponse>> signUp(
      @Valid @RequestBody AuthDto.SignUpRequest request) {
    return authService.signUp(request).map(BaseResponse::ok);
  }

  @Override
  @PostMapping("/sign-in")
  public Mono<BaseResponse<AuthDto.TokenResponse>> signIn(
      @Valid @RequestBody AuthDto.SignInRequest request) {
    return authService.signIn(request).map(BaseResponse::ok);
  }
}
