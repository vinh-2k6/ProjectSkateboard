import api from './api';

export const paymentService = {
  // POST /payment/vnpay/create/{orderId}
  createVNPayPayment: async (orderId) => {
    const response = await api.post(`/payment/vnpay/create/${orderId}`);
    return response.data?.data || response.data;
  }
};
