# MVC vs WebFlux 벤치마크 가이드

`springboot-boilerplate`(MVC + JPA)와 `spring-webflux-boilerplate`(WebFlux + R2DBC)를 **동일 시나리오**로 비교한다.

## 목적

- WebFlux가 어떤 조건에서 더 좋고, 어떤 조건에서 차이가 없는지 **수치로 증명**
- 면접에서 *"WebFlux를 왜 썼는가"* 질문에 대한 데이터 기반 답변 자료

## 시나리오 설계 원칙

WebFlux의 장점이 **드러나는 조건**과 **드러나지 않는 조건**을 모두 측정한다.

| 시나리오 | 특성 | 예상 결과 |
|---------|------|----------|
| `01-simple-read.js` | 단순 DB 단건 조회 | 거의 동일 (또는 MVC가 약간 우위 — JPA 캐시) |
| `02-fanout-external.js` | 외부 API 다중 호출 합성 | **WebFlux 우위** — I/O 동시성 |
| `03-sustained-connections.js` | 장시간 유지되는 SSE 커넥션 1000개 | **WebFlux 압도** — 스레드당 1개 vs 이벤트 루프 |
| `04-mixed-write.js` | 50% 읽기 + 50% 쓰기 | 비슷 또는 MVC 약간 우위 (트랜잭션 단순성) |

## 측정 항목

| 지표 | 도구 | 비고 |
|------|------|------|
| RPS (초당 요청) | k6 | `http_reqs` |
| 지연 p50, p95, p99 | k6 | `http_req_duration` |
| 에러율 | k6 | `http_req_failed` |
| 메모리 사용량 | docker stats 또는 Actuator | 평균/피크 |
| 활성 스레드 수 | Actuator `/metrics/jvm.threads.live` | MVC가 훨씬 많을 것 |
| GC 발생 횟수/시간 | Actuator | |

## 실행 절차

### 1. 사전 준비

```bash
# k6 설치 (macOS)
brew install k6

# 두 보일러플레이트 모두 docker-compose 기동
cd ~/personal/claude-code/springboot-boilerplate
docker compose up -d
./gradlew bootRun     # 포트 9091

cd ~/personal/spring-webflux-boilerplate
docker compose up -d
./gradlew bootRun     # 포트 9092
```

### 2. 시나리오 실행

```bash
# 시나리오 01 — MVC 측정
k6 run docs/benchmarks/k6-scenarios/01-simple-read.js \
  --env BASE_URL=http://localhost:9091/api \
  --out json=docs/benchmarks/results/01-mvc.json

# 시나리오 01 — WebFlux 측정
k6 run docs/benchmarks/k6-scenarios/01-simple-read.js \
  --env BASE_URL=http://localhost:9092/api \
  --out json=docs/benchmarks/results/01-webflux.json
```

각 시나리오 사이에 **앱 재기동**으로 JIT 컴파일 상태를 초기화하는 것을 권장.

### 3. 결과 비교

```bash
# k6 summary가 콘솔에 출력되므로 표로 정리
# 또는 docs/benchmarks/results/ 의 json 파일을 jq로 가공
jq '.metrics.http_req_duration.values' docs/benchmarks/results/01-webflux.json
```

`docs/benchmarks/results/RESULTS.md`에 결과를 표 형식으로 기록.

## 측정 환경

벤치마크 결과는 환경에 매우 민감하다. 결과 보고 시 다음을 반드시 함께 기록:

- CPU 모델·코어 수
- 메모리 크기
- JVM 옵션 (`-Xmx`, `-Xms`)
- 동시 실행 중인 다른 프로세스
- 네트워크 구성 (모든 컴포넌트가 같은 머신인가?)

## 주의사항

**WebFlux가 "항상 더 빠르다"는 결론은 거의 나오지 않는다.**

- 단순 CRUD는 MVC가 더 단순하고 빠를 수 있음 (JPA 캐시)
- WebFlux의 진짜 강점은 **동시 커넥션 수 + I/O 동시성**

벤치마크의 목적은 *"우월성 증명"*이 아니라 *"트레이드오프의 정량화"* 다.
