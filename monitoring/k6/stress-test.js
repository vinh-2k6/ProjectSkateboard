import http from 'k6/http';
import { check, sleep } from 'k6';
import { BASE_URL, authHeaders, discoverSampleCatalog, loginOrRegisterUser } from './common.js';

export const options = {
  stages: [
    { duration: '20s', target: 50 },
    { duration: '30s', target: 100 },
    { duration: '30s', target: 150 },
    { duration: '30s', target: 200 },
    { duration: '20s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<1500'],
  },
};

export function setup() {
  const auth = loginOrRegisterUser('perf.test.user@gmail.com', 'PerfTest@123');
  const catalog = discoverSampleCatalog();
  return { auth, catalog };
}

export default function (data) {
  const { auth, catalog } = data;

  const r1 = http.get(`${BASE_URL}/api/v1/products?page=1&size=8`);
  check(r1, { 'GET /products 200': (r) => r.status === 200 });

  const r2 = http.get(`${BASE_URL}/api/v1/products/${catalog.productId}`);
  check(r2, { 'GET /products/{id} 200': (r) => r.status === 200 });

  const r3 = http.get(`${BASE_URL}/api/v1/brands`);
  check(r3, { 'GET /brands 200': (r) => r.status === 200 });

  if (auth?.token) {
    const r4 = http.get(`${BASE_URL}/api/v1/my-orders`, authHeaders(auth.token));
    check(r4, { 'GET /my-orders 200': (r) => r.status === 200 });
  }

  sleep(0.2);
}
