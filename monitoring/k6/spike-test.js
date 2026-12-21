import http from 'k6/http';
import { check, sleep } from 'k6';
import { BASE_URL, discoverSampleCatalog } from './common.js';

export const options = {
  stages: [
    { duration: '10s', target: 5 },
    { duration: '10s', target: 150 },
    { duration: '30s', target: 150 },
    { duration: '10s', target: 5 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<1500'],
  },
};

export function setup() {
  return discoverSampleCatalog();
}

export default function (catalog) {
  const r1 = http.get(`${BASE_URL}/api/v1/products?page=1&size=8`);
  check(r1, { 'GET /products 200': (r) => r.status === 200 });

  const r2 = http.get(`${BASE_URL}/api/v1/products/${catalog.productId}`);
  check(r2, { 'GET /products/{id} 200': (r) => r.status === 200 });

  const r3 = http.get(`${BASE_URL}/api/v1/categories`);
  check(r3, { 'GET /categories 200': (r) => r.status === 200 });

  sleep(0.2);
}
