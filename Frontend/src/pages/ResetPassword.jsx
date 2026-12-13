import { useEffect, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import PasswordChecklist from "../components/PasswordChecklist";
import api from "../services/api";
import { validateStrongPassword } from "../utils/passwordValidation";
import "./AuthPage.css";

function ResetPassword() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();

  // Lưu token từ URL vào state ngay lần render đầu tiên
  const [token] = useState(() => searchParams.get("token") || "");

  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState(false);
  const [loading, setLoading] = useState(false);

  // Xóa ?token=... khỏi thanh địa chỉ trình duyệt ngay sau khi đã đọc xong
  useEffect(() => {
    if (searchParams.has("token")) {
      navigate("/reset-password", { replace: true });
    }
  }, [searchParams, navigate]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");

    if (!token) {
      setError("Thiếu mã xác thực đặt lại mật khẩu. Vui lòng mở lại liên kết từ email.");
      return;
    }

    const passwordError = validateStrongPassword(newPassword);
    if (passwordError) {
      setError(passwordError);
      return;
    }

    if (newPassword !== confirmPassword) {
      setError("Mật khẩu xác nhận không khớp với mật khẩu mới.");
      return;
    }

    setLoading(true);
    try {
      await api.post("/auth/reset-password", {
        token,
        newPassword,
      });
      setSuccess(true);
      setTimeout(() => {
        navigate("/auth/login");
      }, 2000);
    } catch (err) {
      console.error("Reset password error:", err);
      const data = err.response?.data;
      setError(
        (typeof data === "string" ? data : data?.message) ||
          "Liên kết đặt lại mật khẩu không hợp lệ, đã hết hạn hoặc đã được sử dụng."
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-wrapper">
      <div className="auth-card-container">
        {/* Banner bên trái */}
        <div className="auth-banner-side">
          <div className="brand-logo">
            <div className="brand-icon">S</div>
            <span className="brand-title">SNEAKER STORE</span>
          </div>
          <div className="banner-content">
            <p className="banner-subtitle">STEP INTO YOUR STYLE</p>
            <h1 className="banner-heading">
              Find your <br />
              perfect shoes.
            </h1>
            <p className="banner-description">
              Tạo mật khẩu mới an toàn để tiếp tục trải nghiệm mua sắm tại Sneaker Store.
            </p>
          </div>
          <div></div>
        </div>

        {/* Form bên phải */}
        <div className="auth-form-side">
          <div className="form-header">
            <p className="form-category">SNEAKER STORE ACCOUNT</p>
            <h2 className="form-title">Đặt lại mật khẩu</h2>
            <p className="form-subtext">
              Nhập mật khẩu mới (8–100 ký tự, gồm chữ hoa, số và ký tự đặc biệt) cho tài khoản của bạn.
            </p>
          </div>

          {error && <div className="error-banner">{error}</div>}

          {!token ? (
            <div className="success-banner-actions">
              <button
                type="button"
                className="submit-btn"
                onClick={() => navigate("/forgot-password")}
              >
                Yêu cầu liên kết mới
              </button>
            </div>
          ) : success ? (
            <div className="success-banner">
              <p>
                Đặt lại mật khẩu thành công! Đang chuyển hướng về trang đăng nhập...
              </p>
              <button
                type="button"
                className="submit-btn"
                onClick={() => navigate("/auth/login")}
              >
                Đăng nhập ngay
              </button>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="styled-form">
              <div className="input-block">
                <label>Mật khẩu mới</label>
                <div className="input-wrapper">
                  <input
                    type={showPassword ? "text" : "password"}
                    name="newPassword"
                    placeholder="Nhập mật khẩu mới (tối thiểu 8 ký tự)"
                    value={newPassword}
                    onChange={(e) => setNewPassword(e.target.value)}
                    minLength={8}
                    maxLength={100}
                    required
                    className="styled-input"
                  />
                  <button
                    type="button"
                    className="toggle-password-btn"
                    onClick={() => setShowPassword(!showPassword)}
                  >
                    {showPassword ? "👁️‍🗨️" : "👁️"}
                  </button>
                </div>
                <PasswordChecklist password={newPassword} />
              </div>

              <div className="input-block">
                <label>Xác nhận mật khẩu mới</label>
                <div className="input-wrapper">
                  <input
                    type={showPassword ? "text" : "password"}
                    name="confirmPassword"
                    placeholder="Nhập lại mật khẩu mới"
                    value={confirmPassword}
                    onChange={(e) => setConfirmPassword(e.target.value)}
                    minLength={8}
                    maxLength={100}
                    required
                    className="styled-input"
                  />
                </div>
              </div>

              <button type="submit" className="submit-btn" disabled={loading}>
                {loading ? "Đang cập nhật..." : "Đặt lại mật khẩu"}
              </button>
            </form>
          )}

          <p className="switch-auth-text">
            Cần liên kết khác?
            <Link to="/forgot-password" className="switch-btn">
              Gửi lại yêu cầu
            </Link>
            <span>·</span>
            <Link to="/auth/login" className="switch-btn">
              Đăng nhập
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}

export default ResetPassword;