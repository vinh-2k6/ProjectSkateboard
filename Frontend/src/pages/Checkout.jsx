import React, { useState, useEffect, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import api from '../services/api';
import { cartService } from '../services/cartService';
import { orderService } from '../services/orderService';
import { paymentService } from '../services/paymentService';

export default function Checkout() {
  const [cart, setCart] = useState(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [paymentMethod, setPaymentMethod] = useState('VNPAY');

  const [receiverName, setReceiverName] = useState('');
  const [receiverPhone, setReceiverPhone] = useState('');
  const [shippingAddress, setShippingAddress] = useState('');

  const navigate = useNavigate();
  const userId = localStorage.getItem('userId');

  useEffect(() => {
    if (!userId) {
      navigate('/auth/login');
      return;
    }

    const loadInitialData = async () => {
      try {
        setLoading(true);
        const [cartData, userRes] = await Promise.all([
          cartService.getCart(userId),
          api.get(`/users/${userId}`).catch(() => null)
        ]);

        setCart(cartData);
        const profile = userRes?.data?.data || userRes?.data;
        if (profile) {
          if (profile.name) setReceiverName(profile.name);
          if (profile.phone) setReceiverPhone(profile.phone);
          if (profile.address) setShippingAddress(profile.address);
        }
      } catch (err) {
        console.error('Lỗi khi tải thông tin thanh toán:', err);
      } finally {
        setLoading(false);
      }
    };

    loadInitialData();
  }, [userId, navigate]);

  const totalAmount = useMemo(() => {
    if (!cart?.items) return 0;
    return cart.items.reduce((sum, item) => sum + (item.price || 0), 0);
  }, [cart]);

  const handlePlaceOrder = async (e) => {
    e.preventDefault();
    if (!cart?.items || cart.items.length === 0) return;

    if (!receiverName.trim() || !receiverPhone.trim() || !shippingAddress.trim()) {
      alert('Vui lòng nhập đầy đủ tên người nhận, số điện thoại và địa chỉ giao hàng.');
      return;
    }

    try {
      setSubmitting(true);

      const itemsPayload = cart.items.map((item) => {
        const productId = item.productResponseDTO?.id || item.productId;

        return {
          product_Id: Number(productId),
          size: Number(item.size || 39),
          quantity: Number(item.quantity)
        };
      });

      const orderResponse = await orderService.createOrder({
        userId: Number(userId),
        paymentMethod,
        receiverName: receiverName.trim(),
        receiverPhone: receiverPhone.trim(),
        shippingAddress: shippingAddress.trim(),
        items: itemsPayload
      });

      for (const item of cart.items) {
        await cartService.deleteCartItem(userId, item.id);
      }

      const createdOrderId = orderResponse?.data?.id || orderResponse?.id;

      if (paymentMethod === 'VNPAY' && createdOrderId) {
        try {
          const paymentData = await paymentService.createVNPayPayment(createdOrderId);
          if (paymentData?.paymentUrl) {
            window.location.href = paymentData.paymentUrl;
            return;
          }
        } catch (paymentError) {
          console.error('Không thể tạo thanh toán VNPay:', paymentError);
          alert('Đơn hàng đã được tạo nhưng chưa thể chuyển sang VNPay. Bạn có thể thanh toán lại trong mục Đơn hàng.');
        }
      }

      navigate('/orders');
    } catch (error) {
      console.error('Đặt hàng thất bại:', error);
      alert(error?.response?.data?.message || 'Đặt hàng không thành công. Vui lòng thử lại!');
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) return <div className="text-center py-20">Đang tải thông tin thanh toán...</div>;

  return (
    <div className="max-w-5xl mx-auto px-4 py-8">
      <h1 className="text-2xl font-bold mb-6">Thanh Toán Đơn Hàng</h1>

      <form onSubmit={handlePlaceOrder} className="grid grid-cols-1 lg:grid-cols-12 gap-8">
        {/* Cột trái: Thông tin nhận hàng + sản phẩm */}
        <div className="lg:col-span-7 space-y-6">
          <div className="bg-white p-6 border rounded-lg shadow-sm">
            <h2 className="text-lg font-bold mb-4 border-b pb-2">Thông tin giao hàng</h2>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 mb-4">
              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1">
                  Họ và tên người nhận *
                </label>
                <input
                  type="text"
                  value={receiverName}
                  onChange={(e) => setReceiverName(e.target.value)}
                  placeholder="Nguyễn Văn A"
                  required
                  className="w-full border rounded-md px-3 py-2 text-sm focus:outline-none focus:ring-1 focus:ring-black"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1">
                  Số điện thoại *
                </label>
                <input
                  type="tel"
                  value={receiverPhone}
                  onChange={(e) => setReceiverPhone(e.target.value)}
                  placeholder="0912345678"
                  required
                  className="w-full border rounded-md px-3 py-2 text-sm focus:outline-none focus:ring-1 focus:ring-black"
                />
              </div>
            </div>

            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">
                Địa chỉ nhận hàng *
              </label>
              <input
                type="text"
                value={shippingAddress}
                onChange={(e) => setShippingAddress(e.target.value)}
                placeholder="Số nhà, đường, phường/xã, quận/huyện, tỉnh/thành phố"
                required
                className="w-full border rounded-md px-3 py-2 text-sm focus:outline-none focus:ring-1 focus:ring-black"
              />
            </div>
          </div>

          <div className="bg-white p-6 border rounded-lg shadow-sm">
            <h2 className="text-lg font-bold mb-4 border-b pb-2">Sản phẩm trong đơn</h2>
            <div className="space-y-4 max-h-80 overflow-y-auto pr-2">
              {cart?.items?.map((item) => {
                const product = item.productResponseDTO || {};
                return (
                  <div key={item.id} className="flex justify-between items-center text-sm border-b pb-2">
                    <div>
                      <p className="font-semibold">{product.name || 'Sản phẩm'}</p>
                      <div className="flex items-center gap-2 mt-0.5 text-xs text-gray-500">
                        <span className="bg-blue-50 text-blue-700 border border-blue-200 px-1.5 py-0.5 rounded font-semibold">
                          Size {item.size || 39}
                        </span>
                        <span>SL: {item.quantity}</span>
                      </div>
                    </div>
                    <p className="font-medium">{item.price?.toLocaleString('vi-VN')} ₫</p>
                  </div>
                );
              })}
            </div>
          </div>
        </div>

        {/* Cột phải: Phương thức thanh toán & Tổng tiền */}
        <div className="lg:col-span-5">
          <div className="bg-gray-50 p-6 border rounded-lg flex flex-col justify-between sticky top-6">
            <div>
              <h2 className="text-lg font-bold mb-4">Phương thức thanh toán</h2>
              <div className="space-y-3 mb-6">
                <label
                  className={`flex items-start gap-3 p-3.5 border rounded-lg cursor-pointer transition ${
                    paymentMethod === 'VNPAY'
                      ? 'border-blue-600 bg-blue-50/60 ring-1 ring-blue-600'
                      : 'bg-white border-gray-200 hover:border-gray-300'
                  }`}
                >
                  <input
                    type="radio"
                    name="paymentMethod"
                    value="VNPAY"
                    checked={paymentMethod === 'VNPAY'}
                    onChange={() => setPaymentMethod('VNPAY')}
                    className="mt-1"
                  />
                  <div>
                    <p className="font-semibold text-sm text-gray-900">
                      Thanh toán trực tuyến VNPay
                    </p>
                    <p className="text-xs text-gray-500 mt-0.5">
                      Thẻ ATM nội địa, QR Pay, Visa / Mastercard qua cổng VNPay
                    </p>
                  </div>
                </label>

                <label
                  className={`flex items-start gap-3 p-3.5 border rounded-lg cursor-pointer transition ${
                    paymentMethod === 'COD'
                      ? 'border-black bg-white ring-1 ring-black'
                      : 'bg-white border-gray-200 hover:border-gray-300'
                  }`}
                >
                  <input
                    type="radio"
                    name="paymentMethod"
                    value="COD"
                    checked={paymentMethod === 'COD'}
                    onChange={() => setPaymentMethod('COD')}
                    className="mt-1"
                  />
                  <div>
                    <p className="font-semibold text-sm text-gray-900">
                      Thanh toán khi nhận hàng (COD)
                    </p>
                    <p className="text-xs text-gray-500 mt-0.5">
                      Trả tiền mặt trực tiếp cho nhân viên giao hàng
                    </p>
                  </div>
                </label>
              </div>

              <div className="border-t pt-4 space-y-2 text-sm mb-6">
                <div className="flex justify-between font-bold text-lg">
                  <span>Tổng thanh toán:</span>
                  <span className="text-blue-600">{totalAmount.toLocaleString('vi-VN')} ₫</span>
                </div>
              </div>
            </div>

            <button
              type="submit"
              disabled={submitting || !cart?.items?.length}
              className="w-full bg-black text-white py-3.5 rounded-lg font-bold hover:bg-gray-800 transition disabled:opacity-50"
            >
              {submitting
                ? 'Đang xử lý...'
                : paymentMethod === 'VNPAY'
                  ? 'Đặt Hàng & Thanh Toán VNPay'
                  : 'Xác Nhận Đặt Hàng'}
            </button>
          </div>
        </div>
      </form>
    </div>
  );
}
