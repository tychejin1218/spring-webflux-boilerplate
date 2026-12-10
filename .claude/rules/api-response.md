---
paths:
  - "src/main/java/**/controller/**/*.java"
  - "src/main/java/**/service/**/*.java"
---
# API 응답 & 예외 처리

## 서버 설정

- **포트**: 9091
- **Base Path**: `/api`
- **Base URL**: `http://localhost:9091/api`

## 성공 응답

`BaseResponse<T>` 래퍼로 감싸 `Mono` 로 반환한다.

```java
@GetMapping("/{id}")
public Mono<BaseResponse<ArticleDto.ArticleResponse>> getArticle(@PathVariable Long id) {
  return articleService.getArticle(id).map(BaseResponse::ok);
}
```

```json
{
  "statusCode": "OK",
  "message": "성공",
  "data": { "id": 1, "title": "hello" }
}
```

## 에러 응답

`GlobalErrorWebExceptionHandler` 가 예외를 `ErrorResponse` 로 바꿔 반환한다.

```json
{
  "statusCode": "ARTICLE_NOT_FOUND",
  "message": "존재하지 않는 게시글입니다.",
  "method": "GET",
  "path": "/api/articles/4",
  "timestamp": "20250415145457"
}
```

## 예외 발생 방법

HTTP 상태는 `ApiStatus` 에 묶여 있으므로 던지는 곳에서 지정하지 않는다.

```java
// 리액티브 체인 안
.switchIfEmpty(Mono.error(new ApiException(ApiStatus.ARTICLE_NOT_FOUND)))

// 응답 메시지를 바꿀 때
throw new ApiException(ApiStatus.SYSTEM_CUSTOM_EXCEPTION, "상세 오류 메시지");

// 원인 예외를 남길 때
throw new ApiException(ApiStatus.AUTH_UNAUTHORIZED, e);
```

## 상태 코드 (ApiStatus enum)

응답의 `statusCode` 에는 enum 이름이 그대로 들어간다. 코드 하나는 항상 같은 HTTP 상태로 나간다.

| 코드 | HTTP | 메시지 |
|------|------|--------|
| `OK` | 200 | 성공 |
| `SYSTEM_CUSTOM_EXCEPTION` | 400 | 오류가 발생했습니다. 확인 후 다시 시도해주세요. |
| `VALIDATION_INVALID_REQUEST` | 400 | 유효하지 않은 요청입니다. |
| `PERMISSION_FORBIDDEN` | 403 | 허용되지 않은 요청입니다. |
| `RESOURCE_DUPLICATED` | 409 | 중복된 요청입니다. |
| `RESOURCE_NOT_FOUND` | 404 | 존재하지 않는 정보입니다. |
| `SYSTEM_RATE_LIMIT_EXCEEDED` | 429 | 요청 횟수가 초과됐습니다. 잠시 후 다시 시도해주세요. |
| `AUTH_UNAUTHORIZED` | 401 | 인증 정보가 유효하지 않습니다. 다시 로그인해주세요. |
| `AUTH_LOGIN_FAILED` | 401 | 이메일 또는 비밀번호가 올바르지 않습니다. |
| `MEMBER_EMAIL_DUPLICATED` | 409 | 이미 가입된 이메일입니다. |
| `ARTICLE_NOT_FOUND` | 404 | 존재하지 않는 게시글입니다. |
| `SYSTEM_INTERNAL_ERROR` | 500 | 내부 오류가 발생했습니다. |
| `VALIDATION_METHOD_ARGUMENT_INVALID` | 400 | 파라미터가 유효하지 않습니다. |
| `VALIDATION_PARAMETER_MISSING` | 400 | 필수 파라미터가 누락되었습니다. |
| `VALIDATION_CONSTRAINT_VIOLATED` | 400 | 파라미터 유효성 검사에 실패했습니다. |
| `VALIDATION_PARAMETER_TYPE_MISMATCH` | 400 | 파라미터 타입이 올바르지 않습니다. |
| `VALIDATION_MESSAGE_NOT_READABLE` | 400 | 읽을 수 있는 요청 정보가 없습니다. |
| `SYSTEM_NO_HANDLER_FOUND` | 404 | 요청한 URL을 찾을 수 없습니다. |
| `SYSTEM_METHOD_NOT_SUPPORTED` | 405 | 지원하지 않는 메서드입니다. |
| `SYSTEM_MEDIA_TYPE_NOT_SUPPORTED` | 415 | 지원되지 않는 미디어 타입입니다. |
| `SYSTEM_REACTIVE_PIPELINE_ERROR` | 500 | 반응형 파이프라인 처리 중 오류가 발생했습니다. |

## 새 에러 코드 추가 시

1. `ApiStatus` enum 에 HTTP 상태와 함께 추가한다.
2. 이름은 도메인 접두(`AUTH_`, `MEMBER_`, `ARTICLE_`) 또는 공통 접두(`VALIDATION_`, `PERMISSION_`, `RESOURCE_`, `SYSTEM_`)로 시작한다.
3. 프레임워크 예외를 새로 매핑해야 하면 `GlobalErrorWebExceptionHandler` 에 처리 메서드를 추가한다.
