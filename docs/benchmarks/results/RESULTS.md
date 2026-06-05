# 벤치마크 결과 (실측 미수행)

> 본 파일은 실제 측정 후 채워질 자리표시자입니다.
> 측정 환경에 따라 결과가 크게 달라지므로, 결과를 기록할 때는 환경 정보를 함께 남기세요.

## 측정 환경 템플릿

```
- CPU: 
- Memory: 
- JVM: OpenJDK 17, -Xmx 512MB -Xms 512MB
- OS: 
- 측정 일자: 
- 두 앱·DB·k6 모두 동일 머신
```

## 시나리오 01 — 단순 DB 단건 조회

| 지표 | MVC (springboot-boilerplate) | WebFlux (spring-webflux-boilerplate) |
|------|-----------------------------|--------------------------------------|
| RPS (평균) | TBD | TBD |
| p50 지연 | TBD | TBD |
| p95 지연 | TBD | TBD |
| p99 지연 | TBD | TBD |
| 에러율 | TBD | TBD |
| 활성 스레드 (피크) | TBD | TBD |
| RSS 메모리 (피크) | TBD | TBD |

**결론**: TBD

## 시나리오 02 — 외부 API 다중 호출 합성

| 지표 | MVC | WebFlux |
|------|-----|---------|
| RPS (평균) | TBD | TBD |
| p95 지연 | TBD | TBD |
| 활성 스레드 (피크) | TBD | TBD |

**결론**: TBD (이 시나리오가 WebFlux의 강점이 드러나는 지점)

## 시나리오 03 — 장시간 SSE 커넥션 1000개

WebFlux 한정 측정 (MVC는 SSE 미구현).

| 지표 | WebFlux |
|------|---------|
| 동시 커넥션 | 1000 유지 |
| 활성 스레드 | TBD (수십 개 예상) |
| RSS 메모리 | TBD |
| GC 발생 | TBD |

**결론**: TBD
