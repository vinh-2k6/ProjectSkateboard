import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend } from 'k6/metrics';
import {
  BASE_URL,
  authHeaders,
  discoverSampleCatalog,
  loginOrRegisterUser,
} from './common.js';

const addCartTrend = new Trend('endpoint_cart_add_ms', true);
const updateCartTrend = new Trend('endpoint_cart_update_ms', true);
const deleteCartTrend = new Trend('endpoint_cart_delete_ms', true);

export const options = {
  stages: [
    { duration: '10s', target: 10 },
    { duration: '30s', target: 20 },
    { duration: '10s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.02'],
    http_req_duration: ['p(95)<800'],
  },
};

let vuAuth = null;

export function setup() {
  return discoverSampleCatalog();
}

export default function (catalog) {
  if (!vuAuth) {
    vuAuth = loginOrRegisterUser(
      `perf.vu.${__VU}@gmail.com`,
      'PerfTest@123',
      `Perf VU ${__VU}`
    );
  }

  if (!vuAuth?.token) {
    sleep(0.5);
    return;
  }

  const params = authHeaders(vuAuth.token);

  const addRes = http.post(
    `${BASE_URL}/api/v1/users/${vuAuth.userId}/cart/items`,
    JSON.stringify({
      productId: catalog.productId,
      size: catalog.inStockSize,
      price: catalog.price,
      quantity: 1,
    }),
    params
  );
  addCartTrend.add(addRes.timings.duration);
  check(addRes, { 'POST /cart/items 200': (r) => r.status === 200 });

  let createdItemId = null;
  try {
    const items = addRes.json()?.data?.items || [];
    const matched = items.find(
      (i) => i.productResponseDTO?.id === catalog.productId && i.size === catalog.inStockSize
    );
    createdItemId = matched?.id || items[0]?.id || null;
  } catch (e) {
    // ignore parse failure
  }

  if (createdItemId) {
    const updRes = http.put(
      `${BASE_URL}/api/v1/users/${vuAuth.userId}/cart/items/${createdItemId}?newQuantity=2`,
      null,
      params
    );
    updateCartTrend.add(updRes.timings.duration);
    check(updRes, { 'PUT /cart/items 200': (r) => r.status === 200 });

    const delRes = http.del(
      `${BASE_URL}/api/v1/users/${vuAuth.userId}/cart/items/${createdItemId}`,
      null,
      params
    );
    deleteCartTrend.add(delRes.timings.duration);
    check(delRes, { 'DELETE /cart/items 200': (r) => r.status === 200 });
  }

  sleep(0.5);
}
