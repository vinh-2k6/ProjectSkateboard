import api from './api';

export const adminService = {
  // Orders
  getAllOrders: async (status = 'ALL') => {
    const params = status && status !== 'ALL' ? { status } : {};
    const response = await api.get('/orders', { params });
    return response.data?.data || [];
  },

  updateOrderStatus: async (id, status) => {
    const response = await api.patch(`/orders/${id}`, null, {
      params: { status }
    });
    return response.data?.data || response.data;
  },

  // Products
  getProducts: async (page = 1, size = 10) => {
    const response = await api.get('/products', { params: { page, size } });
    return response.data?.data;
  },

  createProduct: async (payload) => {
    const response = await api.post('/products', payload);
    return response.data?.data || response.data;
  },

  updateProduct: async (id, payload) => {
    const response = await api.put(`/products/${id}`, payload);
    return response.data?.data || response.data;
  },

  deleteProduct: async (id) => {
    const response = await api.delete(`/products/${id}`);
    return response.data;
  },

  // Brands
  getBrands: async () => {
    const response = await api.get('/brands');
    return response.data?.data || [];
  },

  createBrand: async (payload) => {
    const response = await api.post('/brands', payload);
    return response.data?.data || response.data;
  },

  updateBrand: async (id, payload) => {
    const response = await api.put(`/brands/${id}`, payload);
    return response.data?.data || response.data;
  },

  deleteBrand: async (id) => {
    const response = await api.delete(`/brands/${id}`);
    return response.data;
  },

  // Categories
  getCategories: async () => {
    const response = await api.get('/categories');
    return response.data?.data || [];
  },

  createCategory: async (payload) => {
    const response = await api.post('/categories', payload);
    return response.data?.data || response.data;
  },

  updateCategory: async (id, payload) => {
    const response = await api.put(`/categories/${id}`, payload);
    return response.data?.data || response.data;
  },

  deleteCategory: async (id) => {
    const response = await api.delete(`/categories/${id}`);
    return response.data;
  },

  // Users
  getUsers: async (page = 1, size = 10) => {
    const response = await api.get('/users', { params: { page, size } });
    return response.data?.data;
  },

  deleteUser: async (id) => {
    const response = await api.delete(`/users/${id}`);
    return response.data;
  },

  // AI Chatbot Feedback
  getChatFeedbackDashboard: async (helpful = 'ALL') => {
    const params = helpful === 'HELPFUL'
      ? { helpful: true }
      : helpful === 'NOT_HELPFUL'
        ? { helpful: false }
        : {};
    const response = await api.get('/chat/feedback', { params });
    return response.data?.data;
  }
};
