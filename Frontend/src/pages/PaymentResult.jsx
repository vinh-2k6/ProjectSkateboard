import React, { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  FaCheckCircle,
  FaExclamationTriangle,
  FaSpinner,
  FaTimesCircle
} from 'react-icons/fa';
import { orderService } from '../services/orderService';
import { paymentService } from '../services/paymentService';

export default function PaymentResult() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();

  const initialStatus = (searchParams.get('status') || 'INVALID').toUpperCase();
  const orderId = searchParams.get('orderId');
  const transactionRef = searchParams.get('transactionRef');

  const [displayStatus, setDisplayStatus] = useState(initialStatus);
  const [retrying, setRetrying] = useState(false);
  const [checkingOrder, setCheckingOrder] = useState(initialStatus === 'PROCESSING');

  useEffect(() => {
    setDisplayStatus(initialStatus);
    setCheckingOrder(initialStatus === 'PROCESSING');

    if (initialStatus !== 'PROCESSING' || !orderId) {
      return;
    }

    const token = localStorage.getItem('accessToken');
    if (!token) {
      setCheckingOrder(false);
      return;
    }

    let cancelled = false;
    let attempts = 0;
    const maxAttempts = 5;

    const pollOrderStatus = async () => {
      while (!cancelled && attempts < maxAttempts) {
        attempts += 1;
        try {
          const order = await orderService.getOrderById(orderId);
          if (cancelled) return;

          if (order?.status && ['CONFIRMED', 'SHIPPING', 'COMPLETED'].includes(order.status)) {
            setDisplayStatus('SUCCESS');
            setCheckingOrder(false);
            return;
          }

          if (order?.status === 'CANCELLED') {
            setDisplayStatus('FAILED');
            setCheckingOrder(false);
            return;
          }
        } catch (err) {
          console.error('Lỗi kiểm tra trạng thái đơn hàng:', err);
        }

        if (attempts < maxAttempts) {
          await new Promise((resolve) => setTimeout(resolve, 2000));
        }
      }

      if (!cancelled) {
        setCheckingOrder(false);
      }
    };

    pollOrderStatus();

    return () => {
      cancelled = true;
    };
  }, [initialStatus, orderId]);

  const handleRetryPayment = async () => {
    if (!orderId) return;
    try {
      setRetrying(true);
      const data = await paymentService.createVNPayPayment(orderId);
      if (data?.paymentUrl) {
        window.location.href = data.paymentUrl;
      } else {
        alert('Không tạo được liên kết thanh toán VNPay.');
      }
    } catch (error) {
      console.error('Lỗi tạo lại thanh toán VNPay:', error);
      alert(error?.response?.data?.message || 'Không thể thanh toán lại đơn hàng này.');
    } finally {
      setRetrying(false);
    }
  };

  const renderContent = () => {
    switch (displayStatus) {
      case 'SUCCESS':
        return {
          icon: <FaCheckCircle className="w-16 h-16 text-green-500 mx-auto" />,
          badgeClass: 'bg-green-100 text-green-700',
          badgeText: 'Thành công',
          title: 'Thanh toán VNPay thành công!',
          description:
            'Giao dịch của bạn đã được xác nhận. Đơn hàng đang được chuẩn bị để giao tới bạn.'
        };
      case 'PROCESSING':
        return {
          icon: (
            <FaSpinner
              className={`w-16 h-16 text-blue-500 mx-auto ${
                checkingOrder ? 'animate-spin' : ''
              }`}
            />
          ),
          badgeClass: 'bg-blue-100 text-blue-700',
          badgeText: 'Đang xác nhận',
          title: 'Đang chờ xác nhận từ VNPay',
          description: checkingOrder
            ? 'Hệ thống đang đồng bộ kết quả thanh toán từ VNPay, vui lòng chờ trong giây lát...'
            : 'VNPay đã ghi nhận thanh toán nhưng hệ thống đang hoàn tất đồng bộ IPN. Bạn có thể kiểm tra lại trong mục Đơn hàng.'
        };
      case 'FAILED':
        return {
          icon: <FaTimesCircle className="w-16 h-16 text-red-500 mx-auto" />,
          badgeClass: 'bg-red-100 text-red-700',
          badgeText: 'Thất bại',
          title: 'Thanh toán chưa hoàn tất',
          description:
            'Giao dịch VNPay đã bị hủy hoặc không thành công. Đơn hàng của bạn vẫn được lưu ở trạng thái chờ thanh toán.'
        };
      default:
        return {
          icon: <FaExclamationTriangle className="w-16 h-16 text-amber-500 mx-auto" />,
          badgeClass: 'bg-amber-100 text-amber-700',
          badgeText: 'Không hợp lệ',
          title: 'Dữ liệu giao dịch không hợp lệ',
          description:
            'Không thể xác thực chữ ký hoặc thông tin giao dịch trả về từ cổng thanh toán.'
        };
    }
  };

  const content = renderContent();

  return (
    <div className="max-w-xl mx-auto px-4 py-14">
      <div className="bg-white border rounded-xl shadow-sm p-8 text-center">
        <div className="mb-4">{content.icon}</div>

        <span
          className={`inline-block px-3 py-1 rounded-full text-xs font-bold mb-3 ${content.badgeClass}`}
        >
          {content.badgeText}
        </span>

        <h1 className="text-2xl font-bold text-gray-900 mb-2">{content.title}</h1>
        <p className="text-sm text-gray-600 mb-6">{content.description}</p>

        {(orderId || transactionRef) && (
          <div className="bg-gray-50 border rounded-lg p-4 mb-6 text-left text-sm space-y-2">
            {orderId && (
              <div className="flex justify-between">
                <span className="text-gray-500">Mã đơn hàng:</span>
                <span className="font-semibold text-gray-900">#{orderId}</span>
              </div>
            )}
            {transactionRef && (
              <div className="flex justify-between gap-4">
                <span className="text-gray-500 shrink-0">Mã giao dịch:</span>
                <span className="font-mono text-xs text-gray-800 break-all text-right">
                  {transactionRef}
                </span>
              </div>
            )}
          </div>
        )}

        <div className="flex flex-col sm:flex-row gap-3 justify-center">
          {displayStatus === 'FAILED' && orderId && (
            <button
              onClick={handleRetryPayment}
              disabled={retrying}
              className="px-5 py-2.5 bg-blue-600 text-white rounded-lg text-sm font-semibold hover:bg-blue-700 transition disabled:opacity-50"
            >
              {retrying ? 'Đang chuyển hướng...' : 'Thanh toán lại với VNPay'}
            </button>
          )}

          <button
            onClick={() => navigate('/orders')}
            className="px-5 py-2.5 bg-black text-white rounded-lg text-sm font-semibold hover:bg-gray-800 transition"
          >
            Xem đơn hàng của tôi
          </button>

          <button
            onClick={() => navigate('/products')}
            className="px-5 py-2.5 border border-gray-300 text-gray-700 rounded-lg text-sm font-semibold hover:bg-gray-50 transition"
          >
            Tiếp tục mua sắm
          </button>
        </div>
      </div>
    </div>
  );
}
