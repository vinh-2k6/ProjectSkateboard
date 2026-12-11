import React, { useState, useEffect } from "react";
import { FiUser, FiMail, FiPhone, FiMapPin, FiEdit2, FiCheck, FiX, FiShield } from "react-icons/fi";
import api from "../services/api";

const getUserIdFromToken = () => {
  const token = localStorage.getItem("accessToken");
  if (!token) return null;
  try {
    const base64Url = token.split(".")[1];
    const base64 = base64Url.replace(/-/g, "+").replace(/_/g, "/");
    const jsonPayload = decodeURIComponent(
      atob(base64)
        .split("")
        .map((c) => "%" + ("00" + c.charCodeAt(0).toString(16)).slice(-2))
        .join("")
    );
    const parsed = JSON.parse(jsonPayload);
    return parsed.id || parsed.userId || null;
  } catch {
    return null;
  }
};

const getSavedUser = () => {
  try {
    const raw = localStorage.getItem("user");
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
};

function Profile({ currentUser, onUpdateUser }) {
  const [userInfo, setUserInfo] = useState({
    id: null,
    name: "",
    email: "",
    phone: "",
    address: "",
    role: ""
  });

  const [formData, setFormData] = useState({
    name: "",
    email: "",
    phone: "",
    address: ""
  });

  const [isEditing, setIsEditing] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState({ type: "", text: "" });

  const savedUser = getSavedUser();
  const initialUserId =
    currentUser?.id || localStorage.getItem("userId") || savedUser?.id || getUserIdFromToken();
  const token = localStorage.getItem("accessToken");

  useEffect(() => {
    if (!token) {
      setMessage({ type: "error", text: "Bạn chưa đăng nhập. Vui lòng đăng nhập lại." });
      setLoading(false);
      return;
    }

    const fetchUserData = async () => {
      try {
        let resolvedUserId = initialUserId;
        if (!resolvedUserId) {
          const accountRes = await api.get("/auth/account");
          resolvedUserId = accountRes.data?.data?.id;
        }

        if (!resolvedUserId) {
          setMessage({
            type: "error",
            text: "Không tìm thấy thông tin đăng nhập. Vui lòng đăng nhập lại."
          });
          return;
        }

        const response = await api.get(`/users/${resolvedUserId}`);
        const userData = response.data?.data || response.data;

        const loadedInfo = {
          id: userData.id ?? resolvedUserId,
          name: userData.name || userData.fullname || "",
          email: userData.email || "",
          phone: userData.phone || "",
          address: userData.address || "",
          role: userData.roleResponseDTO?.name || ""
        };

        setUserInfo(loadedInfo);
        setFormData({
          name: loadedInfo.name,
          email: loadedInfo.email,
          phone: loadedInfo.phone,
          address: loadedInfo.address
        });
      } catch (error) {
        console.error("Lỗi khi gọi API /api/v1/users/{id}:", error);
        setMessage({
          type: "error",
          text: error.response?.data?.message || "Lỗi tải thông tin người dùng từ máy chủ."
        });
      } finally {
        setLoading(false);
      }
    };

    fetchUserData();
  }, [initialUserId, token]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({
      ...prev,
      [name]: value
    }));
  };

  const handleOpenEdit = () => {
    setMessage({ type: "", text: "" });
    setFormData({
      name: userInfo.name,
      email: userInfo.email,
      phone: userInfo.phone,
      address: userInfo.address
    });
    setIsEditing(true);
  };

  const handleCancelEdit = () => {
    setFormData({
      name: userInfo.name,
      email: userInfo.email,
      phone: userInfo.phone,
      address: userInfo.address
    });
    setIsEditing(false);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setMessage({ type: "", text: "" });

    const targetId = userInfo.id || initialUserId;
    if (!targetId) {
      setMessage({ type: "error", text: "Không xác định được tài khoản để cập nhật." });
      return;
    }

    const updatePayload = {
      name: formData.name.trim(),
      email: formData.email,
      phone: formData.phone.trim(),
      address: formData.address.trim()
    };

    if (!updatePayload.name) {
      setMessage({ type: "error", text: "Họ và tên không được để trống." });
      return;
    }

    try {
      setSaving(true);
      const response = await api.put(`/users/${targetId}`, updatePayload);

      if (response.status >= 200 && response.status < 300) {
        const updatedData = response.data?.data || response.data;
        const nextInfo = {
          id: updatedData?.id ?? targetId,
          name: updatedData?.name ?? updatePayload.name,
          email: updatedData?.email ?? updatePayload.email,
          phone: updatedData?.phone ?? updatePayload.phone,
          address: updatedData?.address ?? updatePayload.address,
          role: updatedData?.roleResponseDTO?.name ?? userInfo.role
        };

        setUserInfo(nextInfo);
        setFormData({
          name: nextInfo.name,
          email: nextInfo.email,
          phone: nextInfo.phone,
          address: nextInfo.address
        });
        setIsEditing(false);
        setMessage({ type: "success", text: "Cập nhật thông tin cá nhân thành công!" });

        const currentUserObj = getSavedUser() || {};
        const updatedUser = {
          ...currentUserObj,
          id: nextInfo.id,
          name: nextInfo.name,
          fullname: nextInfo.name,
          email: nextInfo.email,
          phone: nextInfo.phone,
          address: nextInfo.address
        };

        localStorage.setItem("user", JSON.stringify(updatedUser));
        localStorage.setItem("userId", String(nextInfo.id));
        window.dispatchEvent(new Event("userUpdated"));
        window.dispatchEvent(new Event("storage"));

        if (typeof onUpdateUser === "function") {
          onUpdateUser(updatedUser);
        }
      }
    } catch (error) {
      console.error("Lỗi cập nhật người dùng:", error);
      const errorMsg =
        error.response?.data?.message || "Cập nhật thất bại, vui lòng kiểm tra lại dữ liệu.";
      setMessage({ type: "error", text: errorMsg });
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return (
      <div className="max-w-2xl mx-auto my-12 px-4 text-center text-slate-600 text-base">
        Đang tải thông tin cá nhân...
      </div>
    );
  }

  const avatarLetter = (userInfo.name || userInfo.email || "U").charAt(0).toUpperCase();

  return (
    <div className="max-w-2xl mx-auto my-10 px-4">
      <div className="bg-white border border-slate-200 rounded-2xl shadow-sm overflow-hidden">
        {/* Header hiển thị tổng quan tài khoản */}
        <div className="px-6 py-6 border-b border-slate-100 flex items-center gap-4 bg-slate-50/60">
          <div className="w-14 h-14 rounded-full bg-black text-white flex items-center justify-center text-xl font-bold shrink-0">
            {avatarLetter}
          </div>
          <div className="min-w-0 flex-1">
            <h1 className="text-xl font-bold text-slate-900 truncate">
              {userInfo.name || "Thông Tin Cá Nhân"}
            </h1>
            <p className="text-sm text-slate-500 truncate">{userInfo.email}</p>
          </div>
          {userInfo.role && (
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-slate-200/80 text-slate-700">
              <FiShield className="text-xs" />
              {userInfo.role}
            </span>
          )}
        </div>

        <div className="p-6">
          <h2 className="text-lg font-bold text-slate-900 mb-4">Thông Tin Cá Nhân</h2>

          {message.text && (
            <div
              className={`px-4 py-3 rounded-lg mb-5 text-sm font-medium ${
                message.type === "success"
                  ? "bg-emerald-50 text-emerald-800 border border-emerald-200"
                  : "bg-red-50 text-red-700 border border-red-200"
              }`}
            >
              {message.text}
            </div>
          )}

          {/* Hiển thị thông tin cá nhân */}
          <div className="divide-y divide-slate-100 border border-slate-200 rounded-xl overflow-hidden bg-white">
            <div className="flex items-start gap-3 px-4 py-3.5">
              <FiUser className="text-slate-400 mt-0.5 shrink-0" />
              <div className="flex-1 min-w-0">
                <p className="text-xs font-medium text-slate-500 uppercase tracking-wide">
                  Họ và tên
                </p>
                <p className="text-sm font-semibold text-slate-900 mt-0.5 break-words">
                  {userInfo.name || "Chưa cập nhật"}
                </p>
              </div>
            </div>

            <div className="flex items-start gap-3 px-4 py-3.5">
              <FiMail className="text-slate-400 mt-0.5 shrink-0" />
              <div className="flex-1 min-w-0">
                <p className="text-xs font-medium text-slate-500 uppercase tracking-wide">
                  Email
                </p>
                <p className="text-sm font-semibold text-slate-900 mt-0.5 break-all">
                  {userInfo.email || "Chưa cập nhật"}
                </p>
              </div>
            </div>

            <div className="flex items-start gap-3 px-4 py-3.5">
              <FiPhone className="text-slate-400 mt-0.5 shrink-0" />
              <div className="flex-1 min-w-0">
                <p className="text-xs font-medium text-slate-500 uppercase tracking-wide">
                  Số điện thoại
                </p>
                <p className="text-sm font-semibold text-slate-900 mt-0.5">
                  {userInfo.phone || "Chưa cập nhật"}
                </p>
              </div>
            </div>

            <div className="flex items-start gap-3 px-4 py-3.5">
              <FiMapPin className="text-slate-400 mt-0.5 shrink-0" />
              <div className="flex-1 min-w-0">
                <p className="text-xs font-medium text-slate-500 uppercase tracking-wide">
                  Địa chỉ
                </p>
                <p className="text-sm font-semibold text-slate-900 mt-0.5 break-words">
                  {userInfo.address || "Chưa cập nhật"}
                </p>
              </div>
            </div>
          </div>

          {/* Nút mở form chỉnh sửa ở phía dưới thông tin cá nhân */}
          {!isEditing && userInfo.id != null && (
            <div className="mt-6">
              <button
                type="button"
                onClick={handleOpenEdit}
                className="inline-flex items-center gap-2 px-5 py-2.5 bg-black text-white text-sm font-semibold rounded-lg hover:bg-slate-800 transition-colors cursor-pointer"
              >
                <FiEdit2 />
                <span>Thay đổi thông tin cá nhân</span>
              </button>
            </div>
          )}

          {/* Form thay đổi thông tin cá nhân ở phía dưới */}
          {isEditing && (
            <form
              onSubmit={handleSubmit}
              className="mt-6 pt-6 border-t border-slate-200 space-y-4"
            >
              <h3 className="text-base font-bold text-slate-900">
                Thay đổi thông tin cá nhân
              </h3>

              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1.5">
                  Họ và tên
                </label>
                <input
                  type="text"
                  name="name"
                  value={formData.name}
                  onChange={handleChange}
                  required
                  className="w-full px-3.5 py-2.5 text-sm rounded-lg border border-slate-300 focus:outline-none focus:ring-2 focus:ring-black/10 focus:border-black"
                />
              </div>

              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1.5">
                  Email (Không thể thay đổi)
                </label>
                <input
                  type="email"
                  name="email"
                  value={formData.email}
                  disabled
                  className="w-full px-3.5 py-2.5 text-sm rounded-lg border border-slate-200 bg-slate-100 text-slate-500 cursor-not-allowed"
                />
              </div>

              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1.5">
                  Số điện thoại
                </label>
                <input
                  type="text"
                  name="phone"
                  value={formData.phone}
                  onChange={handleChange}
                  placeholder="Nhập số điện thoại"
                  className="w-full px-3.5 py-2.5 text-sm rounded-lg border border-slate-300 focus:outline-none focus:ring-2 focus:ring-black/10 focus:border-black"
                />
              </div>

              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1.5">
                  Địa chỉ
                </label>
                <textarea
                  name="address"
                  rows="3"
                  value={formData.address}
                  onChange={handleChange}
                  placeholder="Nhập địa chỉ"
                  className="w-full px-3.5 py-2.5 text-sm rounded-lg border border-slate-300 focus:outline-none focus:ring-2 focus:ring-black/10 focus:border-black"
                />
              </div>

              <div className="flex items-center gap-3 pt-2">
                <button
                  type="submit"
                  disabled={saving}
                  className="inline-flex items-center gap-2 px-5 py-2.5 bg-black text-white text-sm font-semibold rounded-lg hover:bg-slate-800 disabled:opacity-60 transition-colors cursor-pointer"
                >
                  <FiCheck />
                  <span>{saving ? "Đang lưu..." : "Lưu thay đổi"}</span>
                </button>
                <button
                  type="button"
                  onClick={handleCancelEdit}
                  disabled={saving}
                  className="inline-flex items-center gap-2 px-5 py-2.5 bg-slate-100 text-slate-700 text-sm font-semibold rounded-lg hover:bg-slate-200 transition-colors cursor-pointer"
                >
                  <FiX />
                  <span>Hủy</span>
                </button>
              </div>
            </form>
          )}
        </div>
      </div>
    </div>
  );
}

export default Profile;
