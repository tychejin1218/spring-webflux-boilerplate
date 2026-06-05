// 시나리오 03 — 장시간 SSE 커넥션 유지
//
// 목적: 동시 커넥션 수가 많을 때의 자원 사용량 차이 측정
//      MVC는 스레드당 1개 커넥션, WebFlux는 이벤트 루프로 처리
// 예상: MVC는 1000+ 동시 SSE에서 스레드 풀 고갈, WebFlux는 적은 스레드로 처리
//
// 주의: MVC 보일러플레이트는 SSE 미구현 — 본 시나리오는 WebFlux 한정 측정
//      MVC 비교를 위해서는 MVC에 동등한 SSE 엔드포인트 추가 필요
//
// 실행:
//   k6 run docs/benchmarks/k6-scenarios/03-sustained-connections.js --env BASE_URL=http://localhost:9092/api

import http from 'k6/http';
import { check } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:9092/api';

export const options = {
  scenarios: {
    sustained: {
      executor: 'constant-vus',
      vus: 1000,           // 동시 1000 커넥션
      duration: '5m',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
  },
};

export default function () {
  // 5분간 SSE 커넥션 유지 (k6 측에서는 long-polling 형태로 시뮬레이션)
  // 실제 SSE 검증은 별도 스크립트(websocat 등) 권장
  const res = http.get(`${BASE_URL}/notifications/sse`, {
    timeout: '300s',
    headers: { Accept: 'text/event-stream' },
  });
  check(res, {
    'connection established': (r) => r.status === 200,
  });
}
