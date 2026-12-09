// 시나리오 02 — 외부 API 다중 호출 합성
//
// 목적: 외부 API 호출이 포함된 요청의 처리량, 지연, 스레드 수를 측정
// 가설(미검증): 외부 호출이 느릴수록 적은 스레드로 같은 처리량을 낸다
//
// 준비:
//   1. /external/** 는 인증이 필요하다. POST /auth/sign-in 으로 받은 액세스 토큰을 TOKEN 으로 넘긴다
//   2. 기본 외부 API 는 공개 서비스(jsonplaceholder)다. 공개 서비스에 부하를 걸지 않도록
//      로컬 스텁 서버를 띄우고 앱의 EXTERNAL_API_BASE_URL 을 그 주소로 바꾼 뒤 실행한다
//
// 실행:
//   k6 run docs/benchmarks/k6-scenarios/02-fanout-external.js \
//     --env BASE_URL=http://localhost:9091/api --env TOKEN=<액세스 토큰>

import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:9091/api';
const TOKEN = __ENV.TOKEN;

if (!TOKEN) {
  throw new Error('TOKEN 환경변수가 필요합니다 (POST /auth/sign-in 으로 발급)');
}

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
  const id = Math.floor(Math.random() * 100) + 1;
  const res = http.get(`${BASE_URL}/external/posts/${id}`, {
    headers: { Authorization: `Bearer ${TOKEN}` },
  });
  check(res, {
    'status is 200': (r) => r.status === 200,
  });
  sleep(0.05);
}
