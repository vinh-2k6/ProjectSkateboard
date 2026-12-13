import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { jwtDecode } from 'jwt-decode';
import { adminService } from '../services/adminService';

const ORDER_STATUS_TABS = ['ALL', 'PENDING', 'CONFIRMED', 'SHIPPING', 'COMPLETED', 'CANCELLED'];

const ORDER_STATUS_META = {
  PENDING: { label: 'Chờ xử lý', cls: 'bg-amber-100 text-amber-700' },
  CONFIRMED: { label: 'Đã xác nhận', cls: 'bg-indigo-100 text-indigo-700' },
  SHIPPING: { label: 'Đang giao hàng', cls: 'bg-blue-100 text-blue-700' },
  COMPLETED: { label: 'Hoàn thành', cls: 'bg-green-100 text-green-700' },
  CANCELLED: { label: 'Đã hủy', cls: 'bg-red-100 text-red-700' }
};

function checkIsAdmin() {
  const token = localStorage.getItem('accessToken');
  if (!token) return false;
  try {
    const decoded = jwtDecode(token);
    const scope = String(decoded?.scope || '').toUpperCase();
    if (scope.includes('ROLE_ADMIN') || scope.split(/\s+/).includes('ADMIN')) {
      return true;
    }
  } catch {
    return false;
  }
  try {
    const saved = JSON.parse(localStorage.getItem('user') || '{}');
    const role = String(saved?.role || '').toUpperCase();
    return role === 'ADMIN' || role === 'ROLE_ADMIN';
  } catch {
    return false;
  }
}

export default function Admin() {
  const isAdmin = checkIsAdmin();
  const currentUserId = Number(localStorage.getItem('userId') || 0);

  const [activeTab, setActiveTab] = useState('orders');
  const [banner, setBanner] = useState({ type: '', text: '' });

  // Orders state
  const [orders, setOrders] = useState([]);
  const [orderFilter, setOrderFilter] = useState('ALL');
  const [ordersLoading, setOrdersLoading] = useState(false);
  const [busyOrderId, setBusyOrderId] = useState(null);

  // Products state
  const [products, setProducts] = useState([]);
  const [productPage, setProductPage] = useState(1);
  const [productTotalPages, setProductTotalPages] = useState(1);
  const [productsLoading, setProductsLoading] = useState(false);
  const [editingProductId, setEditingProductId] = useState(null);
  const [productForm, setProductForm] = useState({
    name: '',
    description: '',
    price: '',
    quantity: '',
    image: '',
    brandId: '',
    categoryId: '',
    sizeDetails: [{ size: 39, quantity: 10 }]
  });

  // Brands state
  const [brands, setBrands] = useState([]);
  const [brandForm, setBrandForm] = useState({ name: '', description: '' });
  const [editingBrandId, setEditingBrandId] = useState(null);

  // Categories state
  const [categories, setCategories] = useState([]);
  const [categoryForm, setCategoryForm] = useState({ name: '', description: '' });
  const [editingCategoryId, setEditingCategoryId] = useState(null);

  // Users state
  const [users, setUsers] = useState([]);
  const [userPage, setUserPage] = useState(1);
  const [userTotalPages, setUserTotalPages] = useState(1);
  const [usersLoading, setUsersLoading] = useState(false);

  // AI Feedback state
  const [feedbackDashboard, setFeedbackDashboard] = useState({
    totalFeedback: 0,
    helpfulCount: 0,
    notHelpfulCount: 0,
    helpfulRate: 0,
    reasonCounts: {},
    feedbacks: []
  });
  const [feedbackFilter, setFeedbackFilter] = useState('ALL');
  const [feedbackLoading, setFeedbackLoading] = useState(false);

  const showMessage = (type, text) => {
    setBanner({ type, text });
  };

  const loadOrders = useCallback(async (status = orderFilter) => {
    try {
      setOrdersLoading(true);
      const data = await adminService.getAllOrders(status);
      setOrders(Array.isArray(data) ? data : []);
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Không tải được danh sách đơn hàng.');
    } finally {
      setOrdersLoading(false);
    }
  }, [orderFilter]);

  const loadBrandsAndCategories = useCallback(async () => {
    try {
      const [brandList, categoryList] = await Promise.all([
        adminService.getBrands(),
        adminService.getCategories()
      ]);
      setBrands(Array.isArray(brandList) ? brandList : []);
      setCategories(Array.isArray(categoryList) ? categoryList : []);
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Không tải được thương hiệu/loại hàng.');
    }
  }, []);

  const loadProducts = useCallback(async (page = productPage) => {
    try {
      setProductsLoading(true);
      const pageData = await adminService.getProducts(page, 8);
      setProducts(pageData?.content || []);
      setProductTotalPages(Math.max(1, pageData?.totalPages || 1));
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Không tải được danh sách sản phẩm.');
    } finally {
      setProductsLoading(false);
    }
  }, [productPage]);

  const loadUsers = useCallback(async (page = userPage) => {
    try {
      setUsersLoading(true);
      const pageData = await adminService.getUsers(page, 10);
      setUsers(pageData?.content || []);
      setUserTotalPages(Math.max(1, pageData?.totalPages || 1));
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Không tải được danh sách người dùng.');
    } finally {
      setUsersLoading(false);
    }
  }, [userPage]);

  const loadChatFeedback = useCallback(async (filter = feedbackFilter) => {
    try {
      setFeedbackLoading(true);
      const data = await adminService.getChatFeedbackDashboard(filter);
      if (data) {
        setFeedbackDashboard(data);
      }
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Không tải được thống kê đánh giá AI.');
    } finally {
      setFeedbackLoading(false);
    }
  }, [feedbackFilter]);

  useEffect(() => {
    if (!isAdmin) return;
    loadBrandsAndCategories();
  }, [isAdmin, loadBrandsAndCategories]);

  useEffect(() => {
    if (!isAdmin) return;
    if (activeTab === 'orders') loadOrders(orderFilter);
    if (activeTab === 'products') loadProducts(productPage);
    if (activeTab === 'brands' || activeTab === 'categories') loadBrandsAndCategories();
    if (activeTab === 'users') loadUsers(userPage);
    if (activeTab === 'ai-feedback') loadChatFeedback(feedbackFilter);
  }, [isAdmin, activeTab, orderFilter, productPage, userPage, feedbackFilter, loadOrders, loadProducts, loadBrandsAndCategories, loadUsers, loadChatFeedback]);

  if (!isAdmin) {
    return (
      <div className="max-w-xl mx-auto px-4 py-16 text-center">
        <div className="bg-white border rounded-xl p-8 shadow-sm">
          <h1 className="text-2xl font-bold text-gray-900 mb-2">Không có quyền truy cập</h1>
          <p className="text-sm text-gray-600 mb-6">
            Trang quản trị chỉ dành cho tài khoản có quyền ADMIN.
          </p>
          <div className="flex justify-center gap-3">
            <Link
              to="/"
              className="px-5 py-2.5 bg-black text-white rounded-lg text-sm font-semibold hover:bg-gray-800"
            >
              Về trang chủ
            </Link>
            <Link
              to="/auth/login"
              className="px-5 py-2.5 border border-gray-300 rounded-lg text-sm font-semibold hover:bg-gray-50"
            >
              Đăng nhập lại
            </Link>
          </div>
        </div>
      </div>
    );
  }

  // ---- Order Handlers ----
  const handleOrderStatusChange = async (orderId, status) => {
    try {
      setBusyOrderId(orderId);
      await adminService.updateOrderStatus(orderId, status);
      showMessage('success', `Đã cập nhật đơn #${orderId} sang trạng thái ${status}.`);
      await loadOrders(orderFilter);
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Cập nhật trạng thái đơn thất bại.');
    } finally {
      setBusyOrderId(null);
    }
  };

  // ---- Product Handlers ----
  const resetProductForm = () => {
    setEditingProductId(null);
    setProductForm({
      name: '',
      description: '',
      price: '',
      quantity: '',
      image: '',
      brandId: brands[0]?.id ? String(brands[0].id) : '',
      categoryId: categories[0]?.id ? String(categories[0].id) : '',
      sizeDetails: [{ size: 39, quantity: 10 }]
    });
  };

  const startEditProduct = (product) => {
    setEditingProductId(product.id);
    setProductForm({
      name: product.name || '',
      description: product.description || '',
      price: product.price != null ? String(product.price) : '',
      quantity: product.quantity != null ? String(product.quantity) : '',
      image: product.image || '',
      brandId: product.brand?.id ? String(product.brand.id) : '',
      categoryId: product.category?.id ? String(product.category.id) : '',
      sizeDetails:
        product.sizeDetails && product.sizeDetails.length > 0
          ? product.sizeDetails.map((s) => ({ size: s.size, quantity: s.quantity }))
          : [{ size: 39, quantity: Number(product.quantity || 1) }]
    });
  };

  const handleSizeDetailChange = (idx, field, val) => {
    setProductForm((prev) => {
      const next = [...prev.sizeDetails];
      next[idx] = { ...next[idx], [field]: Number(val) };
      const sumQty = next.reduce((acc, s) => acc + (Number(s.quantity) || 0), 0);
      return { ...prev, sizeDetails: next, quantity: sumQty > 0 ? String(sumQty) : prev.quantity };
    });
  };

  const addSizeRow = () => {
    setProductForm((prev) => ({
      ...prev,
      sizeDetails: [...prev.sizeDetails, { size: 40, quantity: 5 }]
    }));
  };

  const removeSizeRow = (idx) => {
    setProductForm((prev) => {
      const next = prev.sizeDetails.filter((_, i) => i !== idx);
      const sumQty = next.reduce((acc, s) => acc + (Number(s.quantity) || 0), 0);
      return { ...prev, sizeDetails: next, quantity: sumQty > 0 ? String(sumQty) : prev.quantity };
    });
  };

  const handleProductSubmit = async (e) => {
    e.preventDefault();
    const cleanedSizes = productForm.sizeDetails
      .filter((s) => Number(s.size) > 0)
      .map((s) => ({ size: Number(s.size), quantity: Math.max(0, Number(s.quantity) || 0) }));

    const computedQty =
      Number(productForm.quantity) ||
      cleanedSizes.reduce((acc, s) => acc + s.quantity, 0);

    const payload = {
      name: productForm.name.trim(),
      description: productForm.description.trim(),
      price: Number(productForm.price),
      quantity: Math.max(1, computedQty),
      image: productForm.image.trim(),
      brandId: Number(productForm.brandId),
      categoryId: Number(productForm.categoryId),
      sizeDetails: cleanedSizes
    };

    try {
      if (editingProductId) {
        await adminService.updateProduct(editingProductId, payload);
        showMessage('success', `Đã cập nhật sản phẩm #${editingProductId}.`);
      } else {
        await adminService.createProduct(payload);
        showMessage('success', 'Đã thêm sản phẩm mới thành công.');
      }
      resetProductForm();
      await loadProducts(productPage);
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Lưu sản phẩm thất bại.');
    }
  };

  const handleDeleteProduct = async (id) => {
    if (!window.confirm(`Bạn có chắc muốn xóa sản phẩm #${id}?`)) return;
    try {
      await adminService.deleteProduct(id);
      showMessage('success', `Đã xóa sản phẩm #${id}.`);
      await loadProducts(productPage);
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Không thể xóa sản phẩm (có thể đang nằm trong đơn hàng).');
    }
  };

  // ---- Brand Handlers ----
  const handleBrandSubmit = async (e) => {
    e.preventDefault();
    try {
      if (editingBrandId) {
        await adminService.updateBrand(editingBrandId, brandForm);
        showMessage('success', `Đã cập nhật thương hiệu #${editingBrandId}.`);
      } else {
        await adminService.createBrand(brandForm);
        showMessage('success', 'Đã thêm thương hiệu mới.');
      }
      setEditingBrandId(null);
      setBrandForm({ name: '', description: '' });
      await loadBrandsAndCategories();
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Lưu thương hiệu thất bại.');
    }
  };

  const handleDeleteBrand = async (id) => {
    if (!window.confirm(`Xóa thương hiệu #${id}?`)) return;
    try {
      await adminService.deleteBrand(id);
      showMessage('success', `Đã xóa thương hiệu #${id}.`);
      await loadBrandsAndCategories();
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Không thể xóa thương hiệu (đang được sản phẩm sử dụng).');
    }
  };

  // ---- Category Handlers ----
  const handleCategorySubmit = async (e) => {
    e.preventDefault();
    try {
      if (editingCategoryId) {
        await adminService.updateCategory(editingCategoryId, categoryForm);
        showMessage('success', `Đã cập nhật loại hàng #${editingCategoryId}.`);
      } else {
        await adminService.createCategory(categoryForm);
        showMessage('success', 'Đã thêm loại hàng mới.');
      }
      setEditingCategoryId(null);
      setCategoryForm({ name: '', description: '' });
      await loadBrandsAndCategories();
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Lưu loại hàng thất bại.');
    }
  };

  const handleDeleteCategory = async (id) => {
    if (!window.confirm(`Xóa loại hàng #${id}?`)) return;
    try {
      await adminService.deleteCategory(id);
      showMessage('success', `Đã xóa loại hàng #${id}.`);
      await loadBrandsAndCategories();
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Không thể xóa loại hàng (đang được sản phẩm sử dụng).');
    }
  };

  // ---- User Handlers ----
  const handleDeleteUser = async (id) => {
    if (id === currentUserId) {
      alert('Không thể tự xóa tài khoản admin đang đăng nhập.');
      return;
    }
    if (!window.confirm(`Xóa người dùng #${id}?`)) return;
    try {
      await adminService.deleteUser(id);
      showMessage('success', `Đã xóa người dùng #${id}.`);
      await loadUsers(userPage);
    } catch (err) {
      showMessage('error', err?.response?.data?.message || 'Không thể xóa người dùng này.');
    }
  };

  return (
    <div className="max-w-7xl mx-auto px-4 py-8">
      <div className="flex flex-wrap justify-between items-center gap-4 mb-6">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Trang Quản Trị (Admin)</h1>
          <p className="text-sm text-gray-500">
            Quản lý đơn hàng, sản phẩm, thương hiệu, loại hàng và người dùng.
          </p>
        </div>
      </div>

      {/* Main Navigation Tabs */}
      <div className="flex flex-wrap gap-2 border-b mb-6 pb-3">
        {[
          { key: 'orders', label: 'Đơn hàng' },
          { key: 'products', label: 'Sản phẩm' },
          { key: 'brands', label: 'Thương hiệu' },
          { key: 'categories', label: 'Loại hàng' },
          { key: 'users', label: 'Người dùng' },
          { key: 'ai-feedback', label: 'Đánh giá AI' }
        ].map((tab) => (
          <button
            key={tab.key}
            onClick={() => {
              setBanner({ type: '', text: '' });
              setActiveTab(tab.key);
            }}
            className={`px-4 py-2 rounded-lg text-sm font-semibold transition ${
              activeTab === tab.key
                ? 'bg-black text-white'
                : 'bg-gray-100 text-gray-700 hover:bg-gray-200'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {banner.text && (
        <div
          className={`mb-6 px-4 py-3 rounded-lg text-sm border flex justify-between items-center ${
            banner.type === 'error'
              ? 'bg-red-50 border-red-200 text-red-700'
              : 'bg-green-50 border-green-200 text-green-700'
          }`}
        >
          <span>{banner.text}</span>
          <button onClick={() => setBanner({ type: '', text: '' })} className="font-bold ml-4">
            ×
          </button>
        </div>
      )}

      {/* TAB 1: ORDERS */}
      {activeTab === 'orders' && (
        <div>
          <div className="flex flex-wrap justify-between items-center gap-3 mb-4">
            <div className="flex flex-wrap gap-2">
              {ORDER_STATUS_TABS.map((status) => (
                <button
                  key={status}
                  onClick={() => setOrderFilter(status)}
                  className={`px-3 py-1.5 rounded-full text-xs font-semibold border transition ${
                    orderFilter === status
                      ? 'bg-blue-600 text-white border-blue-600'
                      : 'bg-white text-gray-700 border-gray-300 hover:bg-gray-50'
                  }`}
                >
                  {status}
                </button>
              ))}
            </div>
            <button
              onClick={() => loadOrders(orderFilter)}
              className="px-3 py-1.5 border rounded-lg text-xs font-semibold hover:bg-gray-50"
            >
              Làm mới
            </button>
          </div>

          {ordersLoading ? (
            <div className="py-12 text-center text-gray-500">Đang tải đơn hàng...</div>
          ) : orders.length === 0 ? (
            <div className="py-12 text-center bg-gray-50 border rounded-lg text-gray-500">
              Không có đơn hàng nào.
            </div>
          ) : (
            <div className="space-y-4">
              {orders.map((order) => {
                const statusMeta = ORDER_STATUS_META[order.status] || {
                  label: order.status,
                  cls: 'bg-gray-100 text-gray-700'
                };
                const isBusy = busyOrderId === order.id;

                return (
                  <div key={order.id} className="border rounded-lg bg-white shadow-sm overflow-hidden">
                    <div className="bg-gray-50 p-4 border-b flex flex-wrap justify-between items-center gap-2">
                      <div className="flex flex-wrap items-center gap-3">
                        <span className="font-bold text-gray-900">Đơn #{order.id}</span>
                        <span className="px-2 py-0.5 rounded text-xs font-semibold bg-gray-200 text-gray-800">
                          {order.paymentMethod || 'COD'}
                        </span>
                        <span className="text-xs text-gray-500">
                          {order.createdAt ? new Date(order.createdAt).toLocaleString('vi-VN') : ''}
                        </span>
                      </div>
                      <span className={`px-3 py-1 rounded-full text-xs font-bold ${statusMeta.cls}`}>
                        {statusMeta.label} ({order.status})
                      </span>
                    </div>

                    <div className="p-4 grid grid-cols-1 md:grid-cols-2 gap-4 text-sm border-b">
                      <div>
                        <p className="text-xs font-semibold uppercase text-gray-400 mb-1">
                          Thông tin nhận hàng
                        </p>
                        {order.receiverName ? (
                          <div className="text-gray-700 space-y-0.5 text-xs">
                            <p className="font-semibold text-gray-900">
                              {order.receiverName} — {order.receiverPhone}
                            </p>
                            <p>{order.shippingAddress}</p>
                          </div>
                        ) : (
                          <p className="text-xs text-gray-400">
                            Chưa có thông tin người nhận.
                          </p>
                        )}
                      </div>

                      <div>
                        <p className="text-xs font-semibold uppercase text-gray-400 mb-1">
                          Sản phẩm ({order.orderItems?.length || 0})
                        </p>
                        <ul className="space-y-1 text-xs text-gray-700">
                          {order.orderItems?.map((item) => (
                            <li key={item.id} className="flex justify-between">
                              <span>
                                {item.product_Name} (Size {item.size}) × {item.quantity}
                              </span>
                              <span className="font-semibold">
                                {item.price?.toLocaleString('vi-VN')} ₫
                              </span>
                            </li>
                          ))}
                        </ul>
                      </div>
                    </div>

                    <div className="p-4 bg-gray-50 flex flex-wrap justify-between items-center gap-3">
                      <div className="text-sm">
                        Tổng cộng:{' '}
                        <span className="font-bold text-blue-600">
                          {order.totalPrice?.toLocaleString('vi-VN')} ₫
                        </span>
                      </div>

                      <div className="flex flex-wrap gap-2">
                        {order.status === 'PENDING' && (
                          <>
                            <button
                              onClick={() => handleOrderStatusChange(order.id, 'CONFIRMED')}
                              disabled={isBusy}
                              className="px-3 py-1.5 bg-indigo-600 text-white rounded text-xs font-semibold hover:bg-indigo-700 disabled:opacity-50"
                            >
                              Xác nhận đơn
                            </button>
                            <button
                              onClick={() => handleOrderStatusChange(order.id, 'CANCELLED')}
                              disabled={isBusy}
                              className="px-3 py-1.5 border border-red-500 text-red-600 rounded text-xs font-semibold hover:bg-red-50 disabled:opacity-50"
                            >
                              Hủy đơn
                            </button>
                          </>
                        )}

                        {order.status === 'CONFIRMED' && (
                          <>
                            <button
                              onClick={() => handleOrderStatusChange(order.id, 'SHIPPING')}
                              disabled={isBusy}
                              className="px-3 py-1.5 bg-blue-600 text-white rounded text-xs font-semibold hover:bg-blue-700 disabled:opacity-50"
                            >
                              Giao hàng
                            </button>
                            <button
                              onClick={() => handleOrderStatusChange(order.id, 'CANCELLED')}
                              disabled={isBusy}
                              className="px-3 py-1.5 border border-red-500 text-red-600 rounded text-xs font-semibold hover:bg-red-50 disabled:opacity-50"
                            >
                              Hủy đơn
                            </button>
                          </>
                        )}

                        {order.status === 'SHIPPING' && (
                          <button
                            onClick={() => handleOrderStatusChange(order.id, 'COMPLETED')}
                            disabled={isBusy}
                            className="px-3 py-1.5 bg-green-600 text-white rounded text-xs font-semibold hover:bg-green-700 disabled:opacity-50"
                          >
                            Hoàn thành
                          </button>
                        )}
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* TAB 2: PRODUCTS */}
      {activeTab === 'products' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-5 bg-white border rounded-lg p-5 shadow-sm h-fit">
            <h2 className="text-lg font-bold mb-4">
              {editingProductId ? `Sửa sản phẩm #${editingProductId}` : 'Thêm sản phẩm mới'}
            </h2>
            <form onSubmit={handleProductSubmit} className="space-y-3 text-sm">
              <div>
                <label className="block text-xs font-semibold mb-1">Tên sản phẩm *</label>
                <input
                  type="text"
                  required
                  value={productForm.name}
                  onChange={(e) => setProductForm({ ...productForm, name: e.target.value })}
                  className="w-full border rounded px-3 py-2"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold mb-1">Mô tả *</label>
                <textarea
                  rows={2}
                  required
                  value={productForm.description}
                  onChange={(e) => setProductForm({ ...productForm, description: e.target.value })}
                  className="w-full border rounded px-3 py-2"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold mb-1">Giá (VNĐ) *</label>
                  <input
                    type="number"
                    min="0"
                    required
                    value={productForm.price}
                    onChange={(e) => setProductForm({ ...productForm, price: e.target.value })}
                    className="w-full border rounded px-3 py-2"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold mb-1">Tổng tồn kho *</label>
                  <input
                    type="number"
                    min="1"
                    required
                    value={productForm.quantity}
                    onChange={(e) => setProductForm({ ...productForm, quantity: e.target.value })}
                    className="w-full border rounded px-3 py-2"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold mb-1">Thương hiệu *</label>
                  <select
                    required
                    value={productForm.brandId}
                    onChange={(e) => setProductForm({ ...productForm, brandId: e.target.value })}
                    className="w-full border rounded px-2 py-2 bg-white"
                  >
                    <option value="">-- Chọn Brand --</option>
                    {brands.map((b) => (
                      <option key={b.id} value={b.id}>
                        {b.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-semibold mb-1">Loại hàng *</label>
                  <select
                    required
                    value={productForm.categoryId}
                    onChange={(e) => setProductForm({ ...productForm, categoryId: e.target.value })}
                    className="w-full border rounded px-2 py-2 bg-white"
                  >
                    <option value="">-- Chọn Category --</option>
                    {categories.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name}
                      </option>
                    ))}
                  </select>
                </div>
              </div>

              <div>
                <label className="block text-xs font-semibold mb-1">Link hình ảnh *</label>
                <input
                  type="text"
                  required
                  value={productForm.image}
                  onChange={(e) => setProductForm({ ...productForm, image: e.target.value })}
                  placeholder="https://..."
                  className="w-full border rounded px-3 py-2"
                />
              </div>

              <div>
                <div className="flex justify-between items-center mb-1">
                  <label className="text-xs font-semibold">Chi tiết Size & Số lượng</label>
                  <button
                    type="button"
                    onClick={addSizeRow}
                    className="text-xs text-blue-600 font-semibold hover:underline"
                  >
                    + Thêm size
                  </button>
                </div>
                <div className="space-y-2">
                  {productForm.sizeDetails.map((row, idx) => (
                    <div key={idx} className="flex gap-2 items-center">
                      <input
                        type="number"
                        placeholder="Size"
                        value={row.size}
                        onChange={(e) => handleSizeDetailChange(idx, 'size', e.target.value)}
                        className="w-24 border rounded px-2 py-1 text-xs"
                      />
                      <input
                        type="number"
                        min="0"
                        placeholder="SL"
                        value={row.quantity}
                        onChange={(e) => handleSizeDetailChange(idx, 'quantity', e.target.value)}
                        className="w-24 border rounded px-2 py-1 text-xs"
                      />
                      {productForm.sizeDetails.length > 1 && (
                        <button
                          type="button"
                          onClick={() => removeSizeRow(idx)}
                          className="text-xs text-red-600 hover:underline"
                        >
                          Xóa
                        </button>
                      )}
                    </div>
                  ))}
                </div>
              </div>

              <div className="flex gap-2 pt-2">
                <button
                  type="submit"
                  className="flex-1 bg-black text-white py-2 rounded font-semibold hover:bg-gray-800"
                >
                  {editingProductId ? 'Cập nhật sản phẩm' : 'Thêm sản phẩm'}
                </button>
                {editingProductId && (
                  <button
                    type="button"
                    onClick={resetProductForm}
                    className="px-4 py-2 border rounded font-semibold hover:bg-gray-50"
                  >
                    Hủy
                  </button>
                )}
              </div>
            </form>
          </div>

          <div className="lg:col-span-7 bg-white border rounded-lg p-5 shadow-sm">
            <h2 className="text-lg font-bold mb-4">Danh sách sản phẩm</h2>
            {productsLoading ? (
              <div className="py-10 text-center text-gray-500">Đang tải...</div>
            ) : (
              <div className="space-y-3">
                {products.map((p) => (
                  <div
                    key={p.id}
                    className="border rounded-lg p-3 flex flex-wrap justify-between items-center gap-3 text-sm"
                  >
                    <div className="flex items-center gap-3">
                      <img
                        src={p.image}
                        alt={p.name}
                        className="w-14 h-14 object-cover rounded border bg-gray-100"
                      />
                      <div>
                        <p className="font-bold text-gray-900">
                          #{p.id} — {p.name}
                        </p>
                        <p className="text-xs text-gray-500">
                          {p.brand?.name} | {p.category?.name} | Kho: {p.quantity}
                        </p>
                        <p className="text-xs font-semibold text-blue-600">
                          {p.price?.toLocaleString('vi-VN')} ₫
                        </p>
                      </div>
                    </div>
                    <div className="flex gap-2">
                      <button
                        onClick={() => startEditProduct(p)}
                        className="px-3 py-1 border rounded text-xs font-semibold hover:bg-gray-50"
                      >
                        Sửa
                      </button>
                      <button
                        onClick={() => handleDeleteProduct(p.id)}
                        className="px-3 py-1 border border-red-400 text-red-600 rounded text-xs font-semibold hover:bg-red-50"
                      >
                        Xóa
                      </button>
                    </div>
                  </div>
                ))}

                <div className="flex justify-center items-center gap-3 pt-4">
                  <button
                    disabled={productPage <= 1}
                    onClick={() => setProductPage((p) => Math.max(1, p - 1))}
                    className="px-3 py-1 border rounded text-xs disabled:opacity-40"
                  >
                    Trước
                  </button>
                  <span className="text-xs text-gray-600">
                    Trang {productPage} / {productTotalPages}
                  </span>
                  <button
                    disabled={productPage >= productTotalPages}
                    onClick={() => setProductPage((p) => p + 1)}
                    className="px-3 py-1 border rounded text-xs disabled:opacity-40"
                  >
                    Sau
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>
      )}

      {/* TAB 3: BRANDS */}
      {activeTab === 'brands' && (
        <div className="grid grid-cols-1 md:grid-cols-12 gap-6">
          <div className="md:col-span-4 bg-white border rounded-lg p-5 shadow-sm h-fit">
            <h2 className="text-lg font-bold mb-4">
              {editingBrandId ? `Sửa thương hiệu #${editingBrandId}` : 'Thêm thương hiệu'}
            </h2>
            <form onSubmit={handleBrandSubmit} className="space-y-3 text-sm">
              <div>
                <label className="block text-xs font-semibold mb-1">Tên thương hiệu *</label>
                <input
                  type="text"
                  required
                  value={brandForm.name}
                  onChange={(e) => setBrandForm({ ...brandForm, name: e.target.value })}
                  className="w-full border rounded px-3 py-2"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold mb-1">Mô tả *</label>
                <textarea
                  rows={3}
                  required
                  value={brandForm.description}
                  onChange={(e) => setBrandForm({ ...brandForm, description: e.target.value })}
                  className="w-full border rounded px-3 py-2"
                />
              </div>
              <div className="flex gap-2">
                <button
                  type="submit"
                  className="flex-1 bg-black text-white py-2 rounded font-semibold hover:bg-gray-800"
                >
                  {editingBrandId ? 'Cập nhật' : 'Thêm mới'}
                </button>
                {editingBrandId && (
                  <button
                    type="button"
                    onClick={() => {
                      setEditingBrandId(null);
                      setBrandForm({ name: '', description: '' });
                    }}
                    className="px-4 py-2 border rounded font-semibold"
                  >
                    Hủy
                  </button>
                )}
              </div>
            </form>
          </div>

          <div className="md:col-span-8 bg-white border rounded-lg p-5 shadow-sm space-y-3">
            <h2 className="text-lg font-bold mb-2">Danh sách thương hiệu ({brands.length})</h2>
            {brands.map((b) => (
              <div key={b.id} className="border rounded p-3 flex justify-between items-center gap-3 text-sm">
                <div>
                  <p className="font-bold">
                    #{b.id} — {b.name}
                  </p>
                  <p className="text-xs text-gray-500">{b.description}</p>
                </div>
                <div className="flex gap-2">
                  <button
                    onClick={() => {
                      setEditingBrandId(b.id);
                      setBrandForm({ name: b.name, description: b.description || '' });
                    }}
                    className="px-3 py-1 border rounded text-xs font-semibold hover:bg-gray-50"
                  >
                    Sửa
                  </button>
                  <button
                    onClick={() => handleDeleteBrand(b.id)}
                    className="px-3 py-1 border border-red-400 text-red-600 rounded text-xs font-semibold hover:bg-red-50"
                  >
                    Xóa
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* TAB 4: CATEGORIES */}
      {activeTab === 'categories' && (
        <div className="grid grid-cols-1 md:grid-cols-12 gap-6">
          <div className="md:col-span-4 bg-white border rounded-lg p-5 shadow-sm h-fit">
            <h2 className="text-lg font-bold mb-4">
              {editingCategoryId ? `Sửa loại hàng #${editingCategoryId}` : 'Thêm loại hàng'}
            </h2>
            <form onSubmit={handleCategorySubmit} className="space-y-3 text-sm">
              <div>
                <label className="block text-xs font-semibold mb-1">Tên loại hàng *</label>
                <input
                  type="text"
                  required
                  value={categoryForm.name}
                  onChange={(e) => setCategoryForm({ ...categoryForm, name: e.target.value })}
                  className="w-full border rounded px-3 py-2"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold mb-1">Mô tả *</label>
                <textarea
                  rows={3}
                  required
                  value={categoryForm.description}
                  onChange={(e) => setCategoryForm({ ...categoryForm, description: e.target.value })}
                  className="w-full border rounded px-3 py-2"
                />
              </div>
              <div className="flex gap-2">
                <button
                  type="submit"
                  className="flex-1 bg-black text-white py-2 rounded font-semibold hover:bg-gray-800"
                >
                  {editingCategoryId ? 'Cập nhật' : 'Thêm mới'}
                </button>
                {editingCategoryId && (
                  <button
                    type="button"
                    onClick={() => {
                      setEditingCategoryId(null);
                      setCategoryForm({ name: '', description: '' });
                    }}
                    className="px-4 py-2 border rounded font-semibold"
                  >
                    Hủy
                  </button>
                )}
              </div>
            </form>
          </div>

          <div className="md:col-span-8 bg-white border rounded-lg p-5 shadow-sm space-y-3">
            <h2 className="text-lg font-bold mb-2">Danh sách loại hàng ({categories.length})</h2>
            {categories.map((c) => (
              <div key={c.id} className="border rounded p-3 flex justify-between items-center gap-3 text-sm">
                <div>
                  <p className="font-bold">
                    #{c.id} — {c.name}
                  </p>
                  <p className="text-xs text-gray-500">{c.description}</p>
                </div>
                <div className="flex gap-2">
                  <button
                    onClick={() => {
                      setEditingCategoryId(c.id);
                      setCategoryForm({ name: c.name, description: c.description || '' });
                    }}
                    className="px-3 py-1 border rounded text-xs font-semibold hover:bg-gray-50"
                  >
                    Sửa
                  </button>
                  <button
                    onClick={() => handleDeleteCategory(c.id)}
                    className="px-3 py-1 border border-red-400 text-red-600 rounded text-xs font-semibold hover:bg-red-50"
                  >
                    Xóa
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* TAB 5: USERS */}
      {activeTab === 'users' && (
        <div className="bg-white border rounded-lg p-5 shadow-sm">
          <h2 className="text-lg font-bold mb-4">Quản lý người dùng</h2>
          {usersLoading ? (
            <div className="py-10 text-center text-gray-500">Đang tải...</div>
          ) : (
            <>
              <div className="overflow-x-auto">
                <table className="w-full text-sm text-left border-collapse">
                  <thead>
                    <tr className="border-b bg-gray-50 text-xs uppercase text-gray-500">
                      <th className="py-2.5 px-3">ID</th>
                      <th className="py-2.5 px-3">Tên</th>
                      <th className="py-2.5 px-3">Email</th>
                      <th className="py-2.5 px-3">SĐT</th>
                      <th className="py-2.5 px-3">Địa chỉ</th>
                      <th className="py-2.5 px-3">Vai trò</th>
                      <th className="py-2.5 px-3 text-right">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y">
                    {users.map((u) => (
                      <tr key={u.id} className="hover:bg-gray-50">
                        <td className="py-2.5 px-3 font-medium">#{u.id}</td>
                        <td className="py-2.5 px-3 font-semibold">{u.name}</td>
                        <td className="py-2.5 px-3">{u.email}</td>
                        <td className="py-2.5 px-3">{u.phone || '—'}</td>
                        <td className="py-2.5 px-3 max-w-xs truncate">{u.address || '—'}</td>
                        <td className="py-2.5 px-3">
                          <span className="px-2 py-0.5 rounded text-xs font-semibold bg-gray-100 text-gray-800">
                            {u.roleResponseDTO?.name || 'USER'}
                          </span>
                        </td>
                        <td className="py-2.5 px-3 text-right">
                          <button
                            disabled={u.id === currentUserId}
                            onClick={() => handleDeleteUser(u.id)}
                            className="px-3 py-1 border border-red-400 text-red-600 rounded text-xs font-semibold hover:bg-red-50 disabled:opacity-40"
                          >
                            Xóa
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div className="flex justify-center items-center gap-3 pt-4">
                <button
                  disabled={userPage <= 1}
                  onClick={() => setUserPage((p) => Math.max(1, p - 1))}
                  className="px-3 py-1 border rounded text-xs disabled:opacity-40"
                >
                  Trước
                </button>
                <span className="text-xs text-gray-600">
                  Trang {userPage} / {userTotalPages}
                </span>
                <button
                  disabled={userPage >= userTotalPages}
                  onClick={() => setUserPage((p) => p + 1)}
                  className="px-3 py-1 border rounded text-xs disabled:opacity-40"
                >
                  Sau
                </button>
              </div>
            </>
          )}
        </div>
      )}

      {/* TAB 6: AI FEEDBACK */}
      {activeTab === 'ai-feedback' && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
            <div className="bg-white border rounded-lg p-4 shadow-sm">
              <p className="text-xs text-gray-500 uppercase font-semibold">Tổng lượt đánh giá</p>
              <p className="text-2xl font-bold text-gray-900 mt-1">{feedbackDashboard.totalFeedback || 0}</p>
            </div>
            <div className="bg-white border rounded-lg p-4 shadow-sm">
              <p className="text-xs text-emerald-600 uppercase font-semibold">Hữu ích (👍)</p>
              <p className="text-2xl font-bold text-emerald-700 mt-1">{feedbackDashboard.helpfulCount || 0}</p>
            </div>
            <div className="bg-white border rounded-lg p-4 shadow-sm">
              <p className="text-xs text-rose-600 uppercase font-semibold">Chưa hữu ích (👎)</p>
              <p className="text-2xl font-bold text-rose-700 mt-1">{feedbackDashboard.notHelpfulCount || 0}</p>
            </div>
            <div className="bg-white border rounded-lg p-4 shadow-sm">
              <p className="text-xs text-gray-500 uppercase font-semibold">Tỷ lệ hài lòng</p>
              <p className="text-2xl font-bold text-gray-900 mt-1">{feedbackDashboard.helpfulRate ?? 0}%</p>
            </div>
          </div>

          {feedbackDashboard.reasonCounts && Object.keys(feedbackDashboard.reasonCounts).length > 0 && (
            <div className="bg-white border rounded-lg p-4 shadow-sm">
              <h3 className="text-sm font-bold text-gray-800 mb-2">Thống kê lý do chưa hài lòng</h3>
              <div className="flex flex-wrap gap-2">
                {Object.entries(feedbackDashboard.reasonCounts).map(([reason, count]) => (
                  <span
                    key={reason}
                    className="px-3 py-1 rounded-full text-xs bg-rose-50 text-rose-700 border border-rose-200 font-medium"
                  >
                    {reason}: <strong>{count}</strong>
                  </span>
                ))}
              </div>
            </div>
          )}

          <div className="bg-white border rounded-lg p-5 shadow-sm">
            <div className="flex flex-wrap justify-between items-center gap-3 mb-4">
              <h2 className="text-lg font-bold">Danh sách đánh giá từ người dùng</h2>
              <div className="flex gap-2">
                {[
                  { key: 'ALL', label: 'Tất cả' },
                  { key: 'HELPFUL', label: 'Hữu ích (👍)' },
                  { key: 'NOT_HELPFUL', label: 'Chưa hữu ích (👎)' }
                ].map((f) => (
                  <button
                    key={f.key}
                    onClick={() => setFeedbackFilter(f.key)}
                    className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition ${
                      feedbackFilter === f.key
                        ? 'bg-black text-white'
                        : 'bg-gray-100 text-gray-700 hover:bg-gray-200'
                    }`}
                  >
                    {f.label}
                  </button>
                ))}
              </div>
            </div>

            {feedbackLoading ? (
              <div className="py-10 text-center text-gray-500">Đang tải...</div>
            ) : !feedbackDashboard.feedbacks || feedbackDashboard.feedbacks.length === 0 ? (
              <div className="py-10 text-center text-gray-400 text-sm">
                Chưa có đánh giá nào từ người dùng.
              </div>
            ) : (
              <div className="space-y-3">
                {feedbackDashboard.feedbacks.map((item) => (
                  <div key={item.id} className="border rounded-lg p-4 text-sm space-y-2 hover:bg-gray-50/50">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex items-center gap-2 flex-wrap">
                        <span
                          className={`px-2.5 py-0.5 rounded-full text-xs font-semibold border ${
                            item.helpful
                              ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                              : 'bg-rose-50 text-rose-700 border-rose-200'
                          }`}
                        >
                          {item.helpful ? '👍 Hữu ích' : '👎 Chưa hữu ích'}
                        </span>
                        {item.intentType && (
                          <span className="px-2 py-0.5 rounded bg-gray-100 text-gray-700 text-xs font-medium">
                            {item.intentType}
                          </span>
                        )}
                        {item.reason && (
                          <span className="px-2 py-0.5 rounded bg-amber-50 text-amber-800 border border-amber-200 text-xs font-medium">
                            {item.reason}
                          </span>
                        )}
                      </div>
                      <span className="text-xs text-gray-500">
                        {item.userEmail || 'Ẩn danh'} ·{' '}
                        {item.createdAt ? new Date(item.createdAt).toLocaleString('vi-VN') : ''}
                      </span>
                    </div>

                    {item.userPrompt && (
                      <p className="text-xs text-gray-600">
                        <strong className="text-gray-800">Khách hỏi:</strong> {item.userPrompt}
                      </p>
                    )}

                    <p className="text-xs text-gray-800 bg-gray-50 border rounded p-2.5 whitespace-pre-line">
                      <strong>AI trả lời:</strong> {item.aiResponse}
                    </p>

                    {item.comment && (
                      <p className="text-xs text-rose-700 bg-rose-50/70 border border-rose-100 rounded p-2.5">
                        <strong>Mô tả thêm của khách:</strong> {item.comment}
                      </p>
                    )}

                    {item.followUpReply && (
                      <p className="text-xs text-indigo-800 bg-indigo-50/70 border border-indigo-100 rounded p-2.5 whitespace-pre-line">
                        <strong>AI đã giải thích lại:</strong> {item.followUpReply}
                      </p>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
