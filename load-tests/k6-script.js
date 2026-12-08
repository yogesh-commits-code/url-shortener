import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  vus: 20,
  duration: '15s',
  thresholds: {
    http_req_duration: ['p(95)<50'], // 95% of requests under 50ms
  },
};

export function setup() {
  const payload = JSON.stringify({
    longUrl: 'https://www.amazon.com',
    customAlias: 'k6-bench',
  });
  const params = { headers: { 'Content-Type': 'application/json' } };
  http.post('http://localhost:8080/api/v1/urls', payload, params);
}

export default function () {
  const res = http.get('http://localhost:8080/k6-bench', { redirects: 0 });
  check(res, {
    'status is 302': (r) => r.status === 302,
  });
  sleep(0.1);
}
