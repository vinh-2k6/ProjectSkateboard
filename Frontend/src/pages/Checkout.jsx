import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { cartService } from '../services/cartService';
import { orderService } from '../services/orderService';
import { paymentService } from '../services/paymentService';

export default function Checkout() {
  const [cart, setCart] = useState(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [paymentMethod, setPaymentMethod] = useState('VNPAY');
  const navigate = useNavigate();

  const userId = localStorage.getItem('userId');

  useEffect(() => {
    if (!userId) {
      navigate('/login');
      return;
    }
    const loadCart = async () => {
      try {
        const data = await cartService.getCart(userId);
        setCart(data);
      } catch (err) {
        console.error("Lỗi khi tải giỏ hàng:", err);
      } finally {
        setLoading(false);
      }
    };
    loadCart();
  }, [userId, navigate]);

  const calculateTotal = () => {
    if (!cart?.items) return 0;
    return cart.items.reduce((sum, item) => sum + (item.price || 0), 0);
  };

  const handlePlaceOrder = async (e) => {
    e.preventDefault();
    if (!cart?.items || cart.items.length === 0) return;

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
          console.error("Không thể tạo thanh toán VNPay:", paymentError);
          alert("Đơn hàng đã được tạo nhưng chưa thể chuyển sang VNPay. Bạn có thể thanh toán lại trong mục Đơn hàng.");
        }
      }

      navigate('/orders');

    } catch (error) {
      console.error("Đặt hàng thất bại:", error);
      alert("Đặt hàng không thành công. Vui lòng thử lại!");
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) return <div className="text-center py-20">Đang tải thông tin thanh toán...</div>;

  return (
    <div className="max-w-4xl mx-auto px-4 py-8">
      <h1 className="text-2xl font-bold mb-6">Thanh Toán Đơn Hàng</h1>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-8">
        {/* Thông tin đơn hàng */}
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

          <div className="border-t mt-4 pt-4 space-y-2">
            <div className="flex justify-between font-bold text-lg">
              <span>Tổng thanh toán:</span>
              <span className="text-blue-600">{calculateTotal().toLocaleString('vi-VN')} ₫</span>
            </div>
          </div>
        </div>

        {/* Nút xác nhận */}
        <div className="bg-gray-50 p-6 border rounded-lg flex flex-col justify-between">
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
          </div>

          <button
            onClick={handlePlaceOrder}
            disabled={submitting}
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
    </div>
  );
}