import {
    BrowserRouter,
    Routes,
    Route
} from "react-router-dom";

import Navbar from "./components/Navbar";

import Home from "./pages/Home";
import Products from "./pages/Products";
import ProductDetail from "./pages/ProductDetail";

import Register from "./pages/Register";
import Login from "./pages/Login";
import Profile from './pages/Profile';
import Cart from './pages/Cart';
import Checkout from './pages/Checkout';
import Orders from './pages/Orders';
import PaymentResult from './pages/PaymentResult';
import Admin from './pages/Admin';
import Chatbot from "./components/Chatbot";
import ForgotPassword from "./pages/ForgotPassword";
import ResetPassword from "./pages/ResetPassword";

function App() {

    return (

        <BrowserRouter>

            <Navbar />

            <Routes>

                <Route
                    path="/"
                    element={<Home />}
                />

                <Route
                    path="/products"
                    element={<Products />}
                />

                <Route 
                    path="/auth/register" 
                    element={<Register />} 
                />

                <Route 
                    path="/auth/login" 
                    element={<Login />} 
                />

                <Route
                    path="/products/:id"
                    element={<ProductDetail />}
                />

                <Route 
                    path="/profile" 
                    element={<Profile />} 
                />

                <Route  
                    path="/cart" 
                    element={<Cart />} 
                />

                <Route 
                    path="/checkout" 
                    element={<Checkout />} 
                />
                <Route 
                    path="/orders" 
                    element={<Orders />} 
                />
                <Route 
                    path="/payment/result" 
                    element={<PaymentResult />} 
                />

                <Route
                    path="/admin"
                    element={<Admin />}
                />

                <Route
                    path="/forgot-password"
                    element={<ForgotPassword />}
                />

                <Route
                    path="/reset-password"
                    element={<ResetPassword />}
                />

            </Routes>

            <Chatbot />
        </BrowserRouter>

    );
}

export default App;

