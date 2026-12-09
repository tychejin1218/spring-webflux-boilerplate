# 부하 테스트 시나리오 (k6)

WebFlux 의 특성이 드러나는 조건과 드러나지 않는 조건을 직접 확인해 보기 위한 k6 시나리오 모음이다.

> **측정 결과는 아직 없다.** 이 디렉토리에는 시나리오와 측정 방법만 있고, 수치는 싣지 않았다.
> 아래 표의 "확인하려는 가설" 은 측정으로 검증한 내용이 아니다.

## 시나리오

| 시나리오 | 대상 엔드포인트 | 확인하려는 가설 |
|---------|---------------|----------------|
| `01-simple-read.js` | `GET /articles/{id}` | 단순 DB 단건 조회에서는 MVC 와 차이가 작다 |
| `02-fanout-external.js` | `GET /external/posts/{id}` | 외부 호출이 느릴수록 적은 스레드로 같은 처리량을 낸다 |
| `03-sustained-connections.js` | `GET /notifications/sse` | 장시간 유지되는 커넥션 1000개를 적은 스레드로 유지한다 |

## 실행 전 준비

```bash
# k6 설치 (macOS)
brew install k6

# 인프라와 앱 실행 (포트 9091)
docker compose up -d
./gradlew bootRun
```

- **시나리오 01**: `article` 테이블에 id 1~100 데이터가 있어야 한다. 없으면 대부분 404 로 응답해 조회 성능을 재지 못한다.
- **시나리오 02**: 두 가지를 먼저 준비한다.
  - `/external/**` 는 인증이 필요하다. `POST /auth/sign-in` 으로 받은 액세스 토큰을 `--env TOKEN=...` 으로 넘긴다.
  - 기본 외부 API 주소는 공개 서비스(`jsonplaceholder.typicode.com`)다. **공개 서비스에 부하를 걸지 않도록** 로컬에 지연을 흉내 내는 스텁 서버를 띄우고 `EXTERNAL_API_BASE_URL` 로 바꾼 뒤 실행한다.
- **시나리오 03**: k6 의 HTTP 요청으로 SSE 를 흉내 내므로 커넥션 유지 여부만 확인할 수 있다. 이벤트 수신까지 검증하려면 별도 도구가 필요하다.

## 실행

```bash
k6 run docs/benchmarks/k6-scenarios/01-simple-read.js \
  --env BASE_URL=http://localhost:9091/api

k6 run docs/benchmarks/k6-scenarios/02-fanout-external.js \
  --env BASE_URL=http://localhost:9091/api --env TOKEN=<액세스 토큰>

k6 run docs/benchmarks/k6-scenarios/03-sustained-connections.js \
  --env BASE_URL=http://localhost:9091/api
```

k6 가 출력하는 요약에서 RPS(`http_reqs`), 지연(`http_req_duration` 의 p50, p95, p99), 에러율(`http_req_failed`)을 본다.
스레드 수와 메모리는 Actuator(`/actuator/metrics/jvm.threads.live`, `jvm.memory.used`)나 `docker stats` 로 함께 본다.

## MVC 와 비교하려면

이 저장소만으로는 MVC 와 비교할 수 없다. 공정하게 비교하려면 아래 조건을 맞춘 MVC 앱이 따로 필요하다.

- 같은 엔드포인트(`/articles/{id}`, `/external/posts/{id}`, SSE)를 같은 응답 형식으로 구현
- 같은 DB(PostgreSQL)와 같은 데이터, 같은 커넥션 풀 크기
- 같은 JVM 옵션(`-Xmx`, `-Xms`)과 같은 머신

조건이 다르면 프레임워크 차이가 아니라 DB 나 구현 차이를 재게 된다.

## 결과를 기록할 때

수치는 환경에 따라 크게 달라지므로, 결과를 공개할 때는 다음을 함께 적는다.

- CPU 모델과 코어 수, 메모리 크기, OS
- JVM 버전과 옵션
- 측정 일자와 커밋
- 앱, DB, k6 가 같은 머신에서 돌았는지 여부
- 시나리오별 실행 횟수 (한 번 측정한 값은 편차를 알 수 없다)

측정하지 않은 항목은 표에 넣지 않는다.
