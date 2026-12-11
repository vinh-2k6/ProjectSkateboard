import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { orderService } from '../services/orderService';
import { paymentService } from '../services/paymentService';
import { Client } from "@stomp/stompjs";

export default function Orders() {
  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [payingOrderId, setPayingOrderId] = useState(null);
  const [nowMs, setNowMs] = useState(() => Date.now());
  const navigate = useNavigate();

  useEffect(() => {
    const timer = setInterval(() => {
      setNowMs(Date.now());
    }, 1000);
    return () => clearInterval(timer);
  }, []);

  const fetchOrders = async () => {
    try {
      setLoading(true);
      const data = await orderService.getOrders();
      setOrders(data || []);
    } catch (error) {
      console.error("Lỗi khi tải danh sách đơn hàng:", error);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {

    // 1. Lấy danh sách Order ban đầu
      fetchOrders();

      // 2. Tạo WebSocket client
      const client = new Client({
          brokerURL: "ws://localhost:8090/ws",

          onConnect: () => {

              console.log("WebSocket connected");

              // 3. Lấy user hiện tại
              const user = JSON.parse(
                  localStorage.getItem("user")
              );

              const userId = user?.id;

              console.log("Subscribe user:", userId);

              // 4. Subscribe topic riêng của user
              
            client.subscribe(
                `/topic/orders/user/${userId}`,
                (message) => {
                    const event = JSON.parse(message.body);

                    console.log("Order event:", event);

                    // Lấy đơn hàng từ trường data của event
                    const updatedOrder = event.data;

                    if (event.type === "UPDATE" && updatedOrder) {
                        setOrders(prevOrders =>
                            prevOrders.map(order =>
                                order.id === updatedOrder.id
                                    ? updatedOrder
                                    : order
                            )
                        );
                    }
                }
            );
          },

          onStompError: (frame) => {
              console.error(
                  "STOMP error:",
                  frame
              );
          },

          onWebSocketError: (error) => {
              console.error(
                  "WebSocket error:",
                  error
              );
          }
      });

      // 6. Kết nối
      client.activate();

      // 7. Cleanup khi rời trang
      return () => {
          client.deactivate();
      };

  }, []);

  const handleCancelOrder = async (orderId) => {
    if (!window.confirm("Bạn có chắc muốn hủy đơn hàng này?")) return;
    try {
      await orderService.cancelOrder(orderId);
      fetchOrders(); // Tải lại danh sách sau khi hủy thành công
    } catch (error) {
      console.error("Hủy đơn hàng thất bại:", error);
      alert("Không thể hủy đơn hàng này.");
    }
  };

  const handlePayWithVNPay = async (orderId) => {
    try {
      setPayingOrderId(orderId);
      const paymentData = await paymentService.createVNPayPayment(orderId);
      if (paymentData?.paymentUrl) {
        window.location.href = paymentData.paymentUrl;
      } else {
        alert("Không tạo được đường dẫn thanh toán VNPay.");
      }
    } catch (error) {
      console.error("Thanh toán VNPay thất bại:", error);
      alert(error?.response?.data?.message || "Không thể tạo thanh toán VNPay cho đơn hàng này.");
    } finally {
      setPayingOrderId(null);
    }
  };

  const renderStatusBadge = (status) => {
    switch (status) {
      case 'CANCELLED':
        return <span className="px-3 py-1 bg-red-100 text-red-700 rounded-full text-xs font-bold">Đã hủy</span>;
      case 'PENDING':
        return <span className="px-3 py-1 bg-amber-100 text-amber-700 rounded-full text-xs font-bold">Đang chờ xử lý</span>;
      case 'CONFIRMED':
        return <span className="px-3 py-1 bg-indigo-100 text-indigo-700 rounded-full text-xs font-bold">Đã xác nhận</span>;
      case 'SHIPPING':
        return <span className="px-3 py-1 bg-blue-100 text-blue-700 rounded-full text-xs font-bold">Đang giao hàng</span>;
      case 'COMPLETED':
        return <span className="px-3 py-1 bg-green-100 text-green-700 rounded-full text-xs font-bold">Hoàn thành</span>;
      default:
        return <span className="px-3 py-1 bg-blue-100 text-blue-700 rounded-full text-xs font-bold">{status}</span>;
    }
  };

  if (loading) {
    return <div className="text-center py-20 font-medium">Đang tải lịch sử đơn hàng...</div>;
  }

  return (
    <div className="max-w-5xl mx-auto px-4 py-8">
      <h1 className="text-2xl font-bold mb-6">Đơn Hàng Của Tôi</h1>

      {orders.length === 0 ? (
        <div className="text-center py-16 bg-gray-50 rounded-lg border">
          <p className="text-gray-500 mb-4">Bạn chưa mua đơn hàng nào.</p>
          <button
            onClick={() => navigate('/products')}
            className="bg-black text-white px-6 py-2.5 rounded-md text-sm font-medium hover:bg-gray-800 transition"
          >
            Khám phá sản phẩm
          </button>
        </div>
      ) : (
        <div className="space-y-6">
          {orders.map((order) => (
            <div key={order.id} className="border rounded-lg bg-white overflow-hidden shadow-sm">
              {/* Header của Đơn hàng */}
              <div className="bg-gray-50 p-4 border-b flex flex-wrap justify-between items-center gap-2">
                <div className="flex items-center gap-4">
                  <span className="font-bold text-gray-900">Mã đơn: #{order.id}</span>
                  {order.paymentMethod && (
                    <span className="px-2 py-0.5 rounded text-xs font-semibold bg-gray-200 text-gray-700">
                      {order.paymentMethod}
                    </span>
                  )}
                  <span className="text-xs text-gray-500">
                    {order.createdAt ? new Date(order.createdAt).toLocaleString('vi-VN') : ''}
                  </span>
                </div>
                <div>{renderStatusBadge(order.status)}</div>
              </div>

              {/* Danh sách items trong Đơn hàng */}
              <div className="p-4 divide-y">
                {order.orderItems?.map((item) => (
                  <div key={item.id} className="py-3 flex justify-between items-center text-sm">
                    <div>
                      <p className="font-bold text-gray-800">{item.product_Name}</p>
                      <div className="flex items-center gap-2 mt-1 text-xs text-gray-500">
                        <span className="inline-flex items-center px-2 py-0.5 rounded font-semibold bg-blue-50 text-blue-700 border border-blue-200">
                          Size {item.size || 39}
                        </span>
                        <span>Số lượng: {item.quantity}</span>
                      </div>
                    </div>
                    <div className="text-right">
                      <p className="font-semibold text-gray-900">
                        {item.price?.toLocaleString('vi-VN')} ₫
                      </p>
                    </div>
                  </div>
                ))}
              </div>

              {/* Footer của Đơn hàng */}
              <div className="p-4 bg-gray-50 border-t flex flex-wrap justify-between items-center gap-3">
                <div className="text-sm">
                  Tổng tiền thanh toán:{' '}
                  <span className="font-bold text-blue-600 text-base ml-1">
                    {order.totalPrice?.toLocaleString('vi-VN')} ₫
                  </span>
                  {order.status === 'PENDING' && order.paymentMethod === 'VNPAY' && order.expiresAt && (() => {
                    const remainingMs = new Date(order.expiresAt).getTime() - nowMs;
                    if (remainingMs <= 0) {
                      return (
                        <p className="text-xs text-red-600 mt-1">
                          Đã hết hạn thanh toán VNPay — đơn sẽ tự động hủy
                        </p>
                      );
                    }
                    const totalSec = Math.floor(remainingMs / 1000);
                    const mins = String(Math.floor(totalSec / 60)).padStart(2, '0');
                    const secs = String(totalSec % 60).padStart(2, '0');
                    return (
                      <p className="text-xs text-amber-700 mt-1">
                        Thời gian thanh toán còn lại: <span className="font-semibold">{mins}:{secs}</span>
                      </p>
                    );
                  })()}
                </div>

                {(order.status === 'PENGDING' || order.status === 'PENDING') && (() => {
                  const isVNPayExpired =
                    order.paymentMethod === 'VNPAY' &&
                    order.expiresAt &&
                    new Date(order.expiresAt).getTime() <= nowMs;
                  const canPayVNPay = order.paymentMethod !== 'COD' && !isVNPayExpired;

                  return (
                    <div className="flex items-center gap-2">
                      {canPayVNPay && (
                        <button
                          onClick={() => handlePayWithVNPay(order.id)}
                          disabled={payingOrderId === order.id}
                          className="px-4 py-1.5 bg-blue-600 text-white hover:bg-blue-700 rounded text-xs font-semibold transition disabled:opacity-50"
                        >
                          {payingOrderId === order.id ? 'Đang chuyển hướng...' : 'Thanh toán VNPay'}
                        </button>
                      )}
                      <button
                        onClick={() => handleCancelOrder(order.id)}
                        className="px-4 py-1.5 border border-red-500 text-red-600 hover:bg-red-50 rounded text-xs font-semibold transition"
                      >
                        Hủy đơn hàng
                      </button>
                    </div>
                  );
                })()}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}