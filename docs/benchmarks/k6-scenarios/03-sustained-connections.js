// 시나리오 03 — 장시간 SSE 커넥션 유지
//
// 목적: 동시 커넥션 1000개를 유지할 때의 스레드 수와 메모리 사용량을 측정
// 가설(미검증): 커넥션 수가 늘어도 스레드 수는 거의 늘지 않는다
//
// 주의: 이 저장소만으로는 MVC 와 비교할 수 없다 (같은 SSE 엔드포인트를 가진 MVC 앱이 필요)
//
// 실행:
//   k6 run docs/benchmarks/k6-scenarios/03-sustained-connections.js --env BASE_URL=http://localhost:9091/api

import http from 'k6/http';
import { check } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:9091/api';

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
