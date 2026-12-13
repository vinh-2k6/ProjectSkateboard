import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import api from "../services/api";
import "./AuthPage.css";

function ForgotPassword() {
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [submitted, setSubmitted] = useState(false);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setLoading(true);

    try {
      await api.post("/auth/forgot-password", {
        email: email.trim(),
      });
      setSubmitted(true);
    } catch (err) {
      console.error("Forgot password error:", err);
      const data = err.response?.data;
      setError(
        (typeof data === "string" ? data : data?.message) ||
          "Không thể gửi yêu cầu đặt lại mật khẩu. Vui lòng thử lại."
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
              Khám phá bộ sưu tập giày thể thao cá tính và phong cách dành riêng cho bạn.
            </p>
          </div>
          <div></div>
        </div>

        {/* Form bên phải */}
        <div className="auth-form-side">
          <div className="form-header">
            <p className="form-category">SNEAKER STORE ACCOUNT</p>
            <h2 className="form-title">Quên mật khẩu</h2>
            <p className="form-subtext">
              Nhập địa chỉ email đã đăng ký để nhận liên kết đặt lại mật khẩu.
            </p>
          </div>

          {error && <div className="error-banner">{error}</div>}

          {submitted ? (
            <div className="success-banner">
              <p>
                Nếu email <strong>{email.trim()}</strong> tồn tại trong hệ thống,
                liên kết đặt lại mật khẩu đã được gửi. Vui lòng kiểm tra hộp thư
                (kể cả mục Spam).
              </p>
              <button
                type="button"
                className="submit-btn"
                onClick={() => navigate("/auth/login")}
              >
                Quay lại đăng nhập
              </button>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="styled-form">
              <div className="input-block">
                <label>Email</label>
                <input
                  type="email"
                  name="email"
                  placeholder="researcher@example.com"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  required
                  className="styled-input"
                />
              </div>

              <button type="submit" className="submit-btn" disabled={loading}>
                {loading ? "Đang gửi liên kết..." : "Gửi liên kết đặt lại"}
              </button>
            </form>
          )}

          <p className="switch-auth-text">
            Đã nhớ mật khẩu?
            <Link to="/auth/login" className="switch-btn">
              Đăng nhập ngay
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}

export default ForgotPassword;