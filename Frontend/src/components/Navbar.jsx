import React, { useState, useEffect } from "react";
import { Link, useNavigate } from "react-router-dom";
import { jwtDecode } from "jwt-decode";
import UserMenu from "./UserMenu";

function Navbar() {
    const navigate = useNavigate();
    const [, setSyncTick] = useState(0);

    useEffect(() => {
        const handleSync = () => setSyncTick((prev) => prev + 1);
        window.addEventListener("storage", handleSync);
        window.addEventListener("userUpdated", handleSync);
        return () => {
            window.removeEventListener("storage", handleSync);
            window.removeEventListener("userUpdated", handleSync);
        };
    }, []);

    const accessToken = localStorage.getItem("accessToken");
    let savedUser = null;
    try {
        const raw = localStorage.getItem("user");
        savedUser = raw ? JSON.parse(raw) : null;
    } catch {
        savedUser = null;
    }

    let user = null;
    let isAdmin = false;

    if (accessToken) {
        try {
            const decoded = jwtDecode(accessToken);
            const scope = String(decoded?.scope || "").toUpperCase();
            isAdmin = scope.includes("ROLE_ADMIN") || scope.split(/\s+/).includes("ADMIN");
            user = {
                id: decoded.id ?? savedUser?.id,
                email: decoded.sub || savedUser?.email || savedUser?.username,
                fullname: savedUser?.fullname || savedUser?.name || decoded.fullname
            };
        } catch (error) {
            console.error("Token không hợp lệ:", error);
            user = null;
        }
    }

    const handleLogout = () => {
        localStorage.removeItem("accessToken");
        localStorage.removeItem("user");
        localStorage.removeItem("userId");
        navigate("/auth/login");
    };

    return (
        <nav className="navbar">
            <div className="navbar-container">
                <Link to="/" className="logo">
                    SNEAKER STORE
                </Link>

                <div className="nav-links">
                    <Link to="/">Home</Link>
                    <Link to="/products">Products</Link>
                    {/* Thêm link Orders ở đây nếu người dùng đã đăng nhập */}
                    {accessToken && <Link to="/orders">My Orders</Link>}
                    {isAdmin && <Link to="/admin">Admin</Link>}
                </div>

                <div className="nav-right">
                    <Link to="/cart" className="cart-btn">
                        🛒 Cart
                    </Link>

                    {accessToken ? (
                        <UserMenu user={user} onLogout={handleLogout} />
                    ) : (
                        <div className="auth-buttons">
                            <Link to="/auth/login" className="login-btn">
                                Login
                            </Link>
                            <Link to="/auth/register" className="register-btn">
                                Register
                            </Link>
                        </div>
                    )}
                </div>
            </div>
        </nav>
    );
}

export default Navbar;