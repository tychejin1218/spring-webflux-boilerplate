package com.example.api.common.advice;

import com.example.api.common.constants.Constants;
import com.example.api.common.exception.ApiException;
import com.example.api.common.response.ErrorResponse;
import com.example.api.common.type.ApiStatus;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.boot.webflux.autoconfigure.error.AbstractErrorWebExceptionHandler;
import org.springframework.boot.webflux.error.ErrorAttributes;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.reactive.resource.NoResourceFoundException;
import org.springframework.web.server.MethodNotAllowedException;
import org.springframework.web.server.ServerWebInputException;
import org.springframework.web.server.UnsupportedMediaTypeStatusException;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * 반응형 전역 예외 처리기
 *
 * <p>WebFlux에서는 {@code @RestControllerAdvice} 대신
 * {@link AbstractErrorWebExceptionHandler}를 상속하여 처리한다
 *
 * <p>처리 순서는 {@code @Order}로 기본 Spring 핸들러보다 우선되도록 지정
 *
 * @see com.example.api.common.exception.ApiException
 */
@Slf4j
@Order(-2)
@Component
public class GlobalErrorWebExceptionHandler extends AbstractErrorWebExceptionHandler {

  private final ObjectMapper objectMapper;

  /**
   * 반응형 예외 처리기 생성자
   *
   * @param errorAttributes    Spring 기본 에러 속성
   * @param webProperties      web 설정
   * @param applicationContext 애플리케이션 컨텍스트
   * @param codecConfigurer    서버 코덱 설정
   * @param objectMapper       JSON 직렬화 매퍼
   */
  public GlobalErrorWebExceptionHandler(
      ErrorAttributes errorAttributes,
      WebProperties webProperties,
      ApplicationContext applicationContext,
      ServerCodecConfigurer codecConfigurer,
      ObjectMapper objectMapper) {
    super(errorAttributes, webProperties.getResources(), applicationContext);
    super.setMessageWriters(codecConfigurer.getWriters());
    super.setMessageReaders(codecConfigurer.getReaders());
    this.objectMapper = objectMapper;
  }

  /**
   * 라우터 함수 등록 — 모든 요청을 단일 핸들러로 라우팅
   *
   * @param errorAttributes Spring 기본 에러 속성
   * @return 라우터 함수
   */
  @Override
  protected RouterFunction<ServerResponse> getRoutingFunction(ErrorAttributes errorAttributes) {
    return RouterFunctions.route(RequestPredicates.all(), this::renderErrorResponse);
  }

  /**
   * 예외 종류별 ErrorResponse 변환
   *
   * @param request 서버 요청
   * @return 변환된 오류 응답
   */
  private Mono<ServerResponse> renderErrorResponse(ServerRequest request) {
    // 오류 처리기는 WebFilter 바깥에서 실행되어 Reactor Context 가 없으므로 로그용 traceId 를 직접 넣는다
    try (MDC.MDCCloseable ignored = MDC.putCloseable(
        Constants.CTX_KEY_TRACE_ID, request.exchange().getRequest().getId())) {
      return resolveErrorResponse(request);
    }
  }

  private Mono<ServerResponse> resolveErrorResponse(ServerRequest request) {
    Throwable throwable = getError(request);
    String method = request.method().name();
    String path = request.path();

    if (throwable instanceof ApiException ex) {
      return handleApiException(ex, method, path);
    }

    if (throwable instanceof WebExchangeBindException ex) {
      return handleValidationException(ex, method, path);
    }

    if (throwable instanceof ServerWebInputException ex) {
      return handleInputException(ex, method, path);
    }

    if (throwable instanceof MethodNotAllowedException ex) {
      return handleMethodNotAllowedException(ex, method, path);
    }

    if (throwable instanceof UnsupportedMediaTypeStatusException ex) {
      return handleMediaTypeException(ex, method, path);
    }

    if (throwable instanceof NoResourceFoundException) {
      return handleNoResourceFoundException(method, path);
    }

    return handleUnknownException(throwable, method, path);
  }

  /**
   * 요청 URL 미존재 처리 (매핑된 핸들러도 정적 자원도 없을 때)
   */
  private Mono<ServerResponse> handleNoResourceFoundException(String method, String path) {
    log.warn("handleNoResourceFoundException: {} {}", method, path);
    return writeResponse(
        ApiStatus.SYSTEM_NO_HANDLER_FOUND.getHttpStatus(),
        ErrorResponse.of(ApiStatus.SYSTEM_NO_HANDLER_FOUND, method, path));
  }

  /**
   * 비즈니스 예외 처리
   */
  private Mono<ServerResponse> handleApiException(ApiException ex, String method, String path) {
    if (ex.getHttpStatus().is5xxServerError()) {
      log.error("handleApiException: {} {}", method, path, ex);
    } else {
      log.warn("handleApiException: {} {} - {}", method, path, ex.getMessage());
    }
    return writeResponse(
        ex.getHttpStatus(),
        ErrorResponse.of(
            ex.getApiStatus().getCode(),
            ex.getMessage(),
            method,
            path));
  }

  /**
   * 요청 바디 유효성 검증 실패 처리 (@Valid 위반)
   */
  private Mono<ServerResponse> handleValidationException(
      WebExchangeBindException ex, String method, String path) {
    log.warn("handleValidationException: {} {} - {}", method, path, ex.getMessage());
    return writeResponse(
        HttpStatus.BAD_REQUEST,
        ErrorResponse.of(ApiStatus.VALIDATION_METHOD_ARGUMENT_INVALID, method, path));
  }

  /**
   * 요청 입력 처리 실패 (필수 파라미터 누락·타입 불일치)
   */
  private Mono<ServerResponse> handleInputException(
      ServerWebInputException ex, String method, String path) {
    log.warn("handleInputException: {} {} - {}", method, path, ex.getMessage());
    return writeResponse(
        HttpStatus.BAD_REQUEST,
        ErrorResponse.of(ApiStatus.VALIDATION_PARAMETER_MISSING, method, path));
  }

  /**
   * 지원하지 않는 HTTP 메서드 처리
   */
  private Mono<ServerResponse> handleMethodNotAllowedException(
      MethodNotAllowedException ex, String method, String path) {
    log.warn("handleMethodNotAllowedException: {} {} - {}", method, path, ex.getMessage());
    return writeResponse(
        HttpStatus.METHOD_NOT_ALLOWED,
        ErrorResponse.of(ApiStatus.SYSTEM_METHOD_NOT_SUPPORTED, method, path));
  }

  /**
   * 지원하지 않는 미디어 타입 처리
   */
  private Mono<ServerResponse> handleMediaTypeException(
      UnsupportedMediaTypeStatusException ex, String method, String path) {
    log.warn("handleMediaTypeException: {} {} - {}", method, path, ex.getMessage());
    return writeResponse(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        ErrorResponse.of(ApiStatus.SYSTEM_MEDIA_TYPE_NOT_SUPPORTED, method, path));
  }

  /**
   * 분류되지 않은 예외 처리
   */
  private Mono<ServerResponse> handleUnknownException(
      Throwable throwable, String method, String path) {
    log.error("handleUnknownException: {} {}", method, path, throwable);
    return writeResponse(
        HttpStatus.INTERNAL_SERVER_ERROR,
        ErrorResponse.of(ApiStatus.SYSTEM_INTERNAL_ERROR, method, path));
  }

  /**
   * ErrorResponse를 JSON으로 직렬화하여 응답 전송
   *
   * <p>ObjectMapper를 직접 사용해 BodyInserter로 작성
   * 직렬화 실패 시 빈 응답 반환 (장애 전파 차단)
   *
   * @param status HTTP 상태
   * @param body   오류 응답 바디
   * @return 서버 응답
   */
  private Mono<ServerResponse> writeResponse(HttpStatus status, ErrorResponse body) {
    String json;
    try {
      json = objectMapper.writeValueAsString(body);
    } catch (JacksonException e) {
      log.error("writeResponse: ErrorResponse 직렬화 실패", e);
      json = "{}";
    }
    return ServerResponse
        .status(status)
        .contentType(MediaType.APPLICATION_JSON)
        .body(BodyInserters.fromValue(json.getBytes(StandardCharsets.UTF_8)));
  }

}
