// 시나리오 01 — 단순 DB 단건 조회
//
// 목적: 단순 CRUD 시나리오에서 MVC vs WebFlux 차이가 작거나 없음을 확인
// 예상: 평균 지연·RPS 모두 비슷, 메모리는 WebFlux가 낮음
//
// 실행:
//   k6 run docs/benchmarks/k6-scenarios/01-simple-read.js --env BASE_URL=http://localhost:9092/api

import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:9092/api';

export const options = {
  stages: [
    { duration: '30s', target: 50 },   // 워밍업
    { duration: '1m',  target: 200 },  // 부하 증가
    { duration: '2m',  target: 200 },  // 부하 유지
    { duration: '30s', target: 0 },    // 종료
  ],
  thresholds: {
    http_req_duration: ['p(95)<500', 'p(99)<1000'],
    http_req_failed:   ['rate<0.01'],
  },
};

export default function () {
  const id = Math.floor(Math.random() * 100) + 1;
  const res = http.get(`${BASE_URL}/articles/${id}`);
  check(res, {
    'status is 200 or 404': (r) => r.status === 200 || r.status === 404,
  });
  sleep(0.1);
}
