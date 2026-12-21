import http from 'k6/http';

export const BASE_URL = __ENV.BASE_URL || 'http://host.docker.internal:8091';

export function authHeaders(token) {
  return {
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
    },
  };
}

export function loginUser(email, password) {
  const res = http.post(
    `${BASE_URL}/api/v1/auth/login`,
    JSON.stringify({ username: email, password }),
    { headers: { 'Content-Type': 'application/json' } }
  );

  if (res.status !== 200) {
    return null;
  }

  try {
    const parsed = res.json();
    const token = parsed?.data?.accessToken || '';
    const userId = parsed?.data?.user?.id || null;
    if (token && userId) {
      return { token, userId, email };
    }
  } catch (e) {
    // ignore parse failure
  }
  return null;
}

export function loginOrRegisterUser(email, password, name = 'Perf Test User') {
  const existing = loginUser(email, password);
  if (existing) {
    return existing;
  }

  http.post(
    `${BASE_URL}/api/v1/auth/register`,
    JSON.stringify({
      name,
      email,
      password,
      phone: '0900000000',
      address: 'Ho Chi Minh City',
    }),
    { headers: { 'Content-Type': 'application/json' } }
  );

  return loginUser(email, password);
}

export function discoverSampleCatalog() {
  const res = http.get(`${BASE_URL}/api/v1/products?page=1&size=10`);
  const fallback = {
    productId: 1,
    productName: 'Nike',
    brandName: null,
    categoryName: null,
    inStockSize: 40,
    price: 1000000,
  };

  if (res.status !== 200) {
    return fallback;
  }

  try {
    const items = res.json()?.data?.content || [];
    if (items.length === 0) {
      return fallback;
    }

    const withStock =
      items.find(
        (p) =>
          Array.isArray(p.sizeDetails) &&
          p.sizeDetails.some((s) => (s.quantity || 0) >= 2)
      ) ||
      items.find(
        (p) =>
          Array.isArray(p.sizeDetails) &&
          p.sizeDetails.some((s) => (s.quantity || 0) > 0)
      ) ||
      items[0];

    const stockSizeObj = Array.isArray(withStock.sizeDetails)
      ? withStock.sizeDetails.find((s) => (s.quantity || 0) >= 2) ||
        withStock.sizeDetails.find((s) => (s.quantity || 0) > 0)
      : null;

    return {
      productId: withStock.id || 1,
      productName: (withStock.name || 'Nike').split(' ')[0],
      brandName: withStock.brand?.name || null,
      categoryName: withStock.category?.name || null,
      inStockSize: stockSizeObj?.size || (withStock.sizes && withStock.sizes[0]) || 40,
      price: withStock.price || 1000000,
    };
  } catch (e) {
    return fallback;
  }
}
