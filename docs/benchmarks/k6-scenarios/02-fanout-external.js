// 시나리오 02 — 외부 API 다중 호출 합성
//
// 목적: WebFlux의 진짜 강점인 I/O 동시성 효과를 측정
// 예상: WebFlux가 동일 RPS에서 훨씬 적은 스레드로 처리, 또는 동일 스레드에서 훨씬 높은 RPS
//
// 실행:
//   k6 run docs/benchmarks/k6-scenarios/02-fanout-external.js --env BASE_URL=http://localhost:9092/api

import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:9092/api';

export const options = {
  stages: [
    { duration: '30s', target: 50 },
    { duration: '2m',  target: 300 },
    { duration: '3m',  target: 300 },
    { duration: '30s', target: 0 },
  ],
  thresholds: {
    http_req_duration: ['p(95)<2000', 'p(99)<5000'],
    http_req_failed:   ['rate<0.05'],
  },
};

export default function () {
  // 외부 API 호출이 포함된 엔드포인트 — WebFlux는 논블로킹으로 처리
  const id = Math.floor(Math.random() * 100) + 1;
  const res = http.get(`${BASE_URL}/external/posts/${id}`);
  check(res, {
    'status is 200': (r) => r.status === 200,
  });
  sleep(0.05);
}
