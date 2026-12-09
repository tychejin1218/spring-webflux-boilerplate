// 시나리오 01 — 단순 DB 단건 조회
//
// 목적: 단순 DB 단건 조회의 처리량과 지연을 측정
// 가설(미검증): 단순 CRUD 에서는 MVC 와 차이가 작다
//
// 준비: article 테이블에 id 1~100 데이터가 있어야 한다 (없으면 대부분 404)
//
// 실행:
//   k6 run docs/benchmarks/k6-scenarios/01-simple-read.js --env BASE_URL=http://localhost:9091/api

import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:9091/api';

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
