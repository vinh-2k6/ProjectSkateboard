import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend } from 'k6/metrics';
import {
  BASE_URL,
  authHeaders,
  discoverSampleCatalog,
  loginOrRegisterUser,
} from './common.js';

const productsTrend = new Trend('endpoint_products_list_ms', true);
const filterTrend = new Trend('endpoint_products_filter_ms', true);
const searchTrend = new Trend('endpoint_products_search_ms', true);
const detailTrend = new Trend('endpoint_product_detail_ms', true);
const brandsTrend = new Trend('endpoint_brands_ms', true);
const categoriesTrend = new Trend('endpoint_categories_ms', true);
const commentsTrend = new Trend('endpoint_comments_ms', true);
const accountTrend = new Trend('endpoint_auth_account_ms', true);
const ordersTrend = new Trend('endpoint_my_orders_ms', true);
const cartTrend = new Trend('endpoint_cart_ms', true);

export const options = {
  stages: [
    { duration: '15s', target: 20 },
    { duration: '30s', target: 50 },
    { duration: '15s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<500'],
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
  productsTrend.add(r1.timings.duration);
  check(r1, { 'GET /products 200': (r) => r.status === 200 });

  const r2 = http.get(
    `${BASE_URL}/api/v1/products?minPrice=500000&maxPrice=5000000&page=1&size=8`
  );
  filterTrend.add(r2.timings.duration);
  check(r2, { 'GET /products filter 200': (r) => r.status === 200 });

  const r3 = http.get(
    `${BASE_URL}/api/v1/products/name?name=${encodeURIComponent(catalog.productName)}`
  );
  searchTrend.add(r3.timings.duration);
  check(r3, { 'GET /products/name 200': (r) => r.status === 200 });

  const r4 = http.get(`${BASE_URL}/api/v1/products/${catalog.productId}`);
  detailTrend.add(r4.timings.duration);
  check(r4, { 'GET /products/{id} 200': (r) => r.status === 200 });

  const r5 = http.get(`${BASE_URL}/api/v1/brands`);
  brandsTrend.add(r5.timings.duration);
  check(r5, { 'GET /brands 200': (r) => r.status === 200 });

  const r6 = http.get(`${BASE_URL}/api/v1/categories`);
  categoriesTrend.add(r6.timings.duration);
  check(r6, { 'GET /categories 200': (r) => r.status === 200 });

  const r7 = http.get(`${BASE_URL}/api/v1/products/${catalog.productId}/comments`);
  commentsTrend.add(r7.timings.duration);
  check(r7, { 'GET /comments 200': (r) => r.status === 200 });

  if (auth?.token) {
    const params = authHeaders(auth.token);

    const r8 = http.get(`${BASE_URL}/api/v1/auth/account`, params);
    accountTrend.add(r8.timings.duration);
    check(r8, { 'GET /auth/account 200': (r) => r.status === 200 });

    const r9 = http.get(`${BASE_URL}/api/v1/my-orders`, params);
    ordersTrend.add(r9.timings.duration);
    check(r9, { 'GET /my-orders 200': (r) => r.status === 200 });

    const r10 = http.get(`${BASE_URL}/api/v1/users/${auth.userId}/cart`, params);
    cartTrend.add(r10.timings.duration);
    check(r10, { 'GET /cart 200': (r) => r.status === 200 });
  }

  sleep(0.5);
}
