# SNEAKER STORE (`ProjectSkateBoard`)

> **Nền tảng thương mại điện tử bán giày thể thao tích hợp Trợ lý AI**  
> Website chuyên kinh doanh giày thể thao (Running, Basketball, Lifestyle của Nike, Adidas, Puma), tích hợp **AI Tư vấn sản phẩm**, **AI Outfit Stylist đa phương thức (văn bản & hình ảnh)** và **So sánh giá / thông số đa sàn TMĐT & shop bán lẻ Việt Nam**.

[![Status](https://img.shields.io/badge/Status-Ho%C3%A0n%20Th%C3%A0nh%20(Tu%E1%BA%A7n%2015)-success.svg)](#)
[![Java](https://img.shields.io/badge/Java-25-orange.svg)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.1-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-19.2-blue.svg)](https://react.dev/)
[![Vite](https://img.shields.io/badge/Vite-8.3-purple.svg)](https://vite.dev/)
[![MySQL](https://img.shields.io/badge/MySQL-8.4-00758F.svg)](https://www.mysql.com/)
[![Redis](https://img.shields.io/badge/Redis-7--alpine-DC382D.svg)](https://redis.io/)
[![OpenAPI 3.0](https://img.shields.io/badge/OpenAPI-3.0.3-85EA2D.svg)](./openapi.yaml)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED.svg)](./docker-compose.yml)

> **Ghi chú tên kỹ thuật:** Kho lưu trữ giữ nguyên tên định danh ban đầu (`ProjectSkateBoard`) từ lúc khởi tạo; toàn bộ nghiệp vụ, dữ liệu sản phẩm, tồn kho theo size và hệ thống AI đều phục vụ website bán giày thể thao **Sneaker Store** (không kinh doanh ván trượt).

---

## 📑 Mục Lục

1. [Tổng Quan Dự Án & Trạng Thái Hoàn Thành](#-1-tổng-quan-dự-án--trạng-thái-hoàn-thành)
2. [Kiến Trúc & Công Nghệ Sử Dụng](#-2-kiến-trúc--công-nghệ-sử-dụng)
3. [Phân Chia Công Việc (Team of 2)](#-3-phân-chia-công-việc-team-of-2)
4. [Cấu Trúc Dự Án](#-4-cấu-trúc-dự-án)
5. [Kiểm Thử, Hiệu Năng & Giám Sát](#-5-kiểm-thử-hiệu-năng--giám-sát)
6. [Hướng Dẫn Cài Đặt & Khởi Chạy](#-6-hướng-dẫn-cài-đặt--khởi-chạy)
7. [Tài Liệu Kèm Theo](#-7-tài-liệu-kèm-theo)

---

## 📌 1. Tổng Quan Dự Án & Trạng Thái Hoàn Thành

Dự án đã **hoàn thành toàn bộ phạm vi MVP** và các hạng mục mở rộng nâng cao, sẵn sàng nghiệm thu và bảo vệ cuối kỳ (Tuần 15).

| Phân hệ / Tính năng | Trạng thái | Kết quả hoàn thiện |
| :--- | :---: | :--- |
| **Xác thực & Phân quyền** | ✅ Hoàn thành | Đăng ký/đăng nhập Email (BCrypt), Google OAuth2, JWT Access Token & Refresh Token (`HttpOnly` cookie), quên/đặt lại mật khẩu qua SMTP, chính sách mật khẩu mạnh (`PasswordPolicy`) và kiểm tra real-time trên UI, phân quyền `ROLE_USER` / `ROLE_ADMIN`. |
| **Danh mục giày & Tồn kho theo size** | ✅ Hoàn thành | Quản lý thương hiệu, danh mục, sản phẩm (lọc đa tiêu chí, tìm kiếm, phân trang), tồn kho chi tiết từng size (`ProductSize`), bảng quy đổi size giày, API `/api/v1/*` và `/api/v2/products`. |
| **Giỏ hàng, Đặt hàng & Thanh toán** | ✅ Hoàn thành | Giỏ hàng lưu server, luồng Checkout trừ/hoàn kho chính xác theo size, thanh toán COD & **VNPay Sandbox v2.1.0** (ký HMAC-SHA512, callback Return & IPN), 2 tác vụ chạy ngầm tự động hủy đơn quá hạn 15 phút và tự động hoàn tất đơn. |
| **Giao tiếp thời gian thực (WebSocket)** | ✅ Hoàn thành | Spring WebSocket STOMP tại điểm cuối `/ws`, đẩy sự kiện đơn hàng theo tài khoản (`/topic/orders/user/{userId}`) và đồng bộ thay đổi sản phẩm (`/topic/products`). |
| **Trợ lý AI Tư vấn & Phối đồ** | ✅ Hoàn thành | Gemini API (chuỗi fallback 3 model) hỗ trợ tư vấn tìm kiếm ngôn ngữ tự nhiên, **AI Outfit Stylist** thuần văn bản & đa phương thức (nhận ảnh trang phục người dùng, chấm điểm độ hợp, gợi ý set phối kèm), kèm hệ thống đánh giá phản hồi AI & Dashboard thống kê cho Admin. |
| **So sánh sản phẩm đa sàn** | ✅ Hoàn thành | Chuẩn hóa dữ liệu đối chiếu cho **16 mẫu giày** trên **3 sàn TMĐT** (`Shopee`, `Lazada`, `TikTok Shop`) và **8 hệ thống bán lẻ Việt Nam** (`adidas Việt Nam`, `Nike Việt Nam`, `Supersports VN`, `Mixsport`, `Authentic Shoes`, `Jordan Việt Nam`, `Myshoes.vn`, `KingShoes`); cache Redis TTL 10 phút và bảng đối chiếu trực quan trong Chatbot. |
| **Kiểm thử, Docker, CI/CD & Giám sát** | ✅ Hoàn thành | Đóng gói Docker (dev & prod), pipeline GitHub Actions tự động build/test/deploy lên GHCR & VPS, bộ kiểm thử đa tầng (55 lớp test Backend + `oxlint` Frontend + JaCoCo), stack Observability đầy đủ (Prometheus, Grafana, Loki, Promtail, Jaeger, Dozzle, Blackbox, Docker Stats Exporter) và Grafana k6. |

---

## 🏗️ 2. Kiến Trúc & Công Nghệ Sử Dụng

| Thành phần | Công nghệ & Phiên bản | Vai trò |
| :--- | :--- | :--- |
| **Backend** | Java `25`, Spring Boot `4.1.1` (Web, Data JPA, Security, Validation, WebSocket STOMP, Mail, OAuth2 Resource Server & Client, Actuator) | Xử lý nghiệp vụ, REST API, bảo mật JWT, tác vụ định kỳ, WebSocket thời gian thực |
| **Frontend** | React `19.2.8`, Vite `8.3.0`, React Router `7.18.4`, Tailwind CSS `3.4.19`, Axios `1.20.0`, `@stomp/stompjs`, `@react-oauth/google`, `oxlint` | Giao diện SPA mua sắm giày, bảng size, Chatbot AI đa phương thức, bảng so sánh sàn & trang Admin |
| **CSDL & Cache** | MySQL `8.4`, H2 in-memory (kiểm thử), Redis `7-alpine` | Lưu trữ bền vững (16 thực thể) và đệm kết quả so sánh đa sàn (TTL 10 phút) |
| **Trí tuệ nhân tạo** | Google GenAI SDK `1.67.0` (Gemini API, fallback 3 model) | Tư vấn sản phẩm, trích xuất bộ lọc tìm kiếm, phân tích ảnh phối đồ & đối chiếu đa sàn |
| **Thanh toán & Tích hợp** | VNPay Sandbox v2.1.0 (HMAC-SHA512), Google Identity Platform, SMTP | Thanh toán trực tuyến, đăng nhập một chạm Google và gửi email khôi phục mật khẩu |
| **API Docs & DevOps** | OpenAPI `3.0.3`, SpringDoc Swagger UI `3.1.0`, Docker Multi-stage, Nginx, GitHub Actions, GHCR | Chuẩn hóa hợp đồng API, đóng gói container và triển khai tự động |
| **Observability & Load Test** | OpenTelemetry + Jaeger, Prometheus + Alerting, Grafana, Loki + Promtail, Dozzle, Blackbox Exporter, Docker Stats Exporter, Grafana k6, JaCoCo `0.8.16` | Truy vết phân tán, thu thập metrics/logs, cảnh báo tự động, kiểm thử tải và đo độ phủ mã nguồn |

```mermaid
flowchart LR
    FE["Frontend (React 19 / Vite 8)"] -->|"REST API (/api/v1, /api/v2)"| BE["Spring Boot 4.1.1 Backend"]
    FE <-->|"WebSocket STOMP (/ws)"| BE
    BE <-->|"Auth Verify"| GG["Google Identity Platform"]
    BE <-->|"JPA / Hibernate"| DB[("MySQL 8.4")]
    BE <-->|"Cache TTL 10m"| RD[("Redis 7")]
    BE <-->|"Prompt / Vision"| AI["Gemini AI API"]
    BE <-->|"HMAC-SHA512"| VNP["VNPay Sandbox v2.1.0"]
    BE -->|"OTLP Traces / Metrics"| OBS["Jaeger · Prometheus · Grafana · Loki"]
```

---

## 👥 3. Phân Chia Công Việc (Team of 2)

Dự án được thực hiện bởi nhóm 2 thành viên với phạm vi trách nhiệm rõ ràng, đảm bảo tiến độ và tính độc lập trong kiểm thử và tích hợp:

| Thành viên | Git Author | Số commit | Phạm vi phụ trách chính |
| :--- | :--- | :---: | :--- |
| **Nguyễn Đức Mạnh** *(Thành viên 1)* | `Nguyễn Đức Mạnh` / `Aquaneee` | **10** | 1. Tính năng so sánh sản phẩm giữa các sàn TMĐT & shop bán lẻ<br>2. Hệ thống CI/CD tự động (GitHub Actions, GHCR, CD) |
| **Đào Trọng Vinh** *(Thành viên 2)* | `vinh-2k6` | **66** | Toàn bộ các phân hệ lõi còn lại (Kiến trúc, CSDL, Bảo mật, Nghiệp vụ bán giày, VNPay, WebSocket, AI Tư vấn/Phối đồ, Frontend & Admin, Docker, Monitoring, Kiểm thử đa tầng) |

### Chi tiết đóng góp của từng thành viên

#### 1. Nguyễn Đức Mạnh — Tính năng So sánh sản phẩm đa sàn & Hệ thống CI/CD
* **Dữ liệu đối chiếu đa sàn:** Nghiên cứu, thu thập và chuẩn hóa dữ liệu đối chiếu cho **16 mẫu giày thể thao** trên **3 sàn TMĐT** (`Shopee`, `Lazada`, `TikTok Shop`) và **8 hệ thống bán lẻ Việt Nam** (`adidas Việt Nam`, `Nike Việt Nam`, `Supersports VN`, `Mixsport`, `Authentic Shoes`, `Jordan Việt Nam`, `Myshoes.vn`, `KingShoes`).
* **Thiết kế Backend so sánh sàn:** Thiết kế thực thể `MarketplaceListing`, enum `MarketplacePlatform` và dịch vụ `MarketComparisonService` tích hợp bộ nhớ đệm **Redis (TTL 10 phút)** cùng **Gemini AI** để phân tích độ khớp công nghệ đệm, chất liệu và giá bán.
* **API & Giao diện so sánh:** Xây dựng API đối chiếu sản phẩm theo mã giày, tích hợp luồng hỏi so sánh trong Chatbot và phát triển thẻ giao diện bảng đối chiếu đa sàn (`MarketComparisonCard.jsx`) hiển thị giá shop, giá các sàn, chênh lệch giá, badge khớp/gần khớp/khác thông số, link tham khảo và ghi chú nguồn dữ liệu.
* **Kiểm thử phân hệ so sánh & đánh giá AI cục bộ:** Viết unit test kiểm chứng logic tách từ khóa, đọc/ghi cache, đối chiếu dữ liệu lưu trữ và fallback khi AI gặp sự cố; đóng góp service/endpoint đánh giá phản hồi AI cục bộ.
* **Pipeline CI/CD tự động (`.github/workflows/ci-cd.yml`):** Tự động kiểm thử Backend với MySQL 8.4 và Redis 7, chạy linter (`oxlint`) và build Frontend, đóng gói Docker image đẩy lên **GitHub Container Registry (GHCR)** và cấu hình luồng CD triển khai lên VPS qua SSH/SCP.

#### 2. Đào Trọng Vinh — Toàn bộ hệ thống lõi, AI Tư vấn/Phối đồ, Frontend & Admin, Docker, Monitoring & Kiểm thử
* **Kiến trúc lõi & CSDL:** Thiết kế kiến trúc tổng thể Backend & Frontend, mô hình CSDL MySQL gồm **16 thực thể**, chuẩn hóa cấu trúc phản hồi (`ApiResponse`, `PageResponse`), xử lý ngoại lệ tập trung (`GlobalExceptionHandler`), đặc tả API `openapi.yaml` (OpenAPI 3.0.3 / Swagger UI) và endpoint `/api/v2/products`.
* **Xác thực & Bảo mật:** Cài đặt đăng ký/đăng nhập Email/mật khẩu (BCrypt), JWT Access Token & Refresh Token qua `HttpOnly` cookie, đăng nhập Google OAuth2, quên/đặt lại mật khẩu qua Email SMTP, chính sách mật khẩu mạnh (`PasswordPolicy`) và phân quyền chi tiết `ROLE_USER` / `ROLE_ADMIN`.
* **Nghiệp vụ thương mại điện tử giày:** Phát triển quản lý thương hiệu (`Brand`), danh mục (`Category`), tìm kiếm/lọc/phân trang sản phẩm (`Product`), tồn kho chi tiết theo size (`ProductSize`), giỏ hàng (`Cart`), đặt hàng (`Order` — trừ kho khi đặt, hoàn kho theo size khi hủy), bình luận/đánh giá (`Comment`), quản lý người dùng và vai trò (`User`, `Role`).
* **Thanh toán VNPay & Real-time WebSocket:** Tích hợp cổng thanh toán **VNPay v2.1.0** (chữ ký HMAC-SHA512, xử lý Return & IPN), 2 tác vụ chạy ngầm (`OrderExpirationScheduler` tự động hủy đơn quá hạn 15 phút và `OrderCompletionScheduler` tự động hoàn tất đơn); cấu hình WebSocket STOMP (`/ws`) cập nhật đơn hàng và sản phẩm real-time.
* **Trợ lý AI Tư vấn, Phối đồ & Đánh giá chất lượng:** Xây dựng hạ tầng `GeminiService` với chuỗi fallback 3 model; phát triển `ChatService`, `ProductSearchParser`, `ProductMessageMatcher`, **AI Outfit Stylist** thuần văn bản và đa phương thức (nhận ảnh trang phục người dùng tải/dán để chấm điểm độ hợp và gợi ý set phối kèm); xây dựng hệ thống đánh giá chất lượng câu trả lời AI (`ChatFeedbackService`) và Dashboard thống kê cho Admin.
* **Toàn bộ giao diện Frontend & Admin:** Phát triển đầy đủ các trang người dùng (`Home`, `Products`, `ProductDetail` kèm bảng quy đổi size giày, `Cart`, `Checkout`, `Orders`, `PaymentResult`, `Profile`, `Login`, `Register`, `ForgotPassword`, `ResetPassword`), trang quản trị (`Admin`), `Chatbot` widget, thẻ gợi ý phối đồ (`OutfitRecommendationCard`) và toàn bộ tầng `services/`.
* **Docker, Giám sát & Kiểm thử đa tầng:** Đóng gói Docker (`Dockerfile`, `Dockerfile.dev`, `docker-compose.yml`, `docker-compose.prod.yml`), thiết lập toàn bộ stack Observability & k6 (`monitoring/`), tích hợp JaCoCo `0.8.16` và hoàn thiện bộ kiểm thử tự động đa tầng (**55 lớp test** Backend gồm Unit, Boundary/Decision Table, Controller, Security, Integration và E2E).

> **Thống kê lịch sử Git:** Tại thời điểm chốt Báo cáo cuối kỳ (15/12/2026) ghi nhận **72 commits** (Đào Trọng Vinh: 62, Nguyễn Đức Mạnh: 10). Sau đợt bổ sung giám sát (Observability), JaCoCo, k6 và API v2, kho mã nguồn hiện có **76 commits** (Đào Trọng Vinh: 66, Nguyễn Đức Mạnh: 10).

---

## 📁 4. Cấu Trúc Dự Án

```text
ProjectSkateBoard/
├── .github/
│   └── workflows/
│       └── ci-cd.yml                       # Pipeline CI/CD (Build, Test MySQL/Redis, GHCR, CD VPS)
│
├── demo/                                   # Backend — Spring Boot 4.1.1 / Java 25
│   ├── Dockerfile                          # Multi-stage Dockerfile (Production)
│   ├── Dockerfile.dev                      # Dockerfile môi trường phát triển
│   ├── pom.xml                             # Maven dependencies, Spring Boot 4.1.1, JaCoCo 0.8.16
│   └── src/
│       ├── main/
│       │   ├── java/Project/
│       │   │   ├── ProjectApplication.java
│       │   │   ├── Config/                 # 10 lớp: Security, JWT, WebSocket, VNPay, Gemini,
│       │   │   │                           # GoogleIdentity, OpenApi, Scheduling, RequestLoggingFilter...
│       │   │   ├── Controller/             # 13 REST Controller: Auth, Brand, Cart, Category, Chat,
│       │   │   │                           # Comment, Home, Order, Payment, Product, ProductV2, Role, User
│       │   │   ├── Exception/              # 5 ngoại lệ & handler bảo mật (401/403/404/409...)
│       │   │   ├── Helper/                 # ApiResponse, PageResponse, GlobalExceptionHandler, PasswordPolicy
│       │   │   ├── Model/
│       │   │   │   ├── Entity/             # 16 thực thể JPA: User, Role, RefreshToken, PasswordResetToken,
│       │   │   │   │                       # Brand, Category, Product, ProductSize, Comment,
│       │   │   │   │                       # MarketplaceListing, Cart, CartItem, Order, OrderItem,
│       │   │   │   │                       # Payment, ChatFeedback
│       │   │   │   ├── Enum/               # MarketplacePlatform (3 sàn + 8 shop VN), MessageType
│       │   │   │   └── DTO/                # WebSocket events, Request/ (14 DTO), Response/ (24 DTO)
│       │   │   ├── Repository/             # 15 Spring Data JPA Repository
│       │   │   └── Service/                # 25 Service (Auth, Product, Cart, Order, VNPay, Schedulers,
│       │   │                               # Gemini, Chat, OutfitStylist, MarketComparison, ChatFeedback...)
│       │   └── resources/
│       │       └── application.properties  # Cấu hình ứng dụng (mặc định port 8090, đọc từ biến môi trường)
│       └── test/
│           └── java/Project/               # 55 lớp kiểm thử tự động:
│               ├── Config/ (4)             # JWT, Security, WebSocket...
│               ├── Controller/ (12)        # MockMvc kiểm thử API & validation
│               ├── E2E/ (1)                # Luồng mua sắm khép kín
│               ├── Helper/ (1)             # GlobalExceptionHandler
│               ├── Integration/ (3)        # Tích hợp Spring Context, Auth, Cart/Order
│               ├── Model/                  # Entity (6) & Validation (4)
│               ├── Service/ (23)           # Unit test nghiệp vụ, AI, so sánh sàn, BVA/Decision Table
│               └── ProjectApplicationTests.java
│
├── Frontend/                               # Frontend — React 19 / Vite 8 / Tailwind CSS 3
│   ├── Dockerfile                          # Multi-stage Dockerfile (Build Vite -> Nginx)
│   ├── package.json                        # Dependencies & scripts (dev, build, lint, preview)
│   ├── vite.config.js
│   ├── tailwind.config.js
│   ├── public/
│   │   └── images/                         # 16 ảnh sản phẩm giày Nike/Adidas + shoe-size-chart.jpg
│   └── src/
│       ├── main.jsx / App.jsx / App.css / index.css
│       ├── components/                     # 10 component:
│       │   ├── Chatbot.jsx                 # Widget Chatbot tư vấn, so sánh sàn & phối đồ đa phương thức
│       │   ├── MarketComparisonCard.jsx    # Bảng đối chiếu giá & thông số đa sàn TMĐT/shop VN
│       │   ├── OutfitStylist/
│       │   │   └── OutfitRecommendationCard.jsx
│       │   ├── Navbar.jsx, Footer.jsx, UserMenu.jsx
│       │   ├── ProductCard.jsx, ProductList.jsx, ProductReviews.jsx
│       │   └── PasswordChecklist.jsx
│       ├── pages/                          # 13 trang (+ AuthPage.css):
│       │   ├── Home.jsx, Products.jsx, ProductDetail.jsx
│       │   ├── Cart.jsx, Checkout.jsx, PaymentResult.jsx, Orders.jsx
│       │   ├── Profile.jsx, Admin.jsx
│       │   └── Login.jsx, Register.jsx, ForgotPassword.jsx, ResetPassword.jsx
│       ├── services/                       # 9 module gọi API (Axios + interceptor refresh token):
│       │                                   # api, auth, product, cart, order, payment, chat, comment, admin
│       └── utils/
│           └── passwordValidation.js       # Kiểm tra chính sách mật khẩu mạnh phía client
│
├── monitoring/                             # Stack Observability & Kiểm thử chịu tải
│   ├── blackbox/blackbox.yml               # Health probe HTTP/TCP cho các dịch vụ
│   ├── grafana/                            # Provisioning datasources & dashboards Spring Boot
│   ├── loki/loki-config.yml                # Lưu trữ & truy vấn log tập trung
│   ├── promtail/promtail-config.yml        # Thu thập log Docker container gửi về Loki
│   ├── prometheus/                         # prometheus.dev.yml, prometheus.prod.yml, alerts.yml (6 rule)
│   └── k6/                                 # load-test, stress-test, spike-test, write-flow-test, common.js
│
├── docker-compose.yml                      # Môi trường Dev (Backend :8091, Frontend :5000, Redis, Monitoring)
├── docker-compose.prod.yml                 # Môi trường Production (DB, Redis, Backend :8090, Nginx :80, Monitoring)
├── openapi.yaml                            # Đặc tả API Contract chuẩn OpenAPI 3.0.3
├── insert_marketplace_listings.sql         # Dữ liệu seed đối chiếu 3 sàn TMĐT (Shopee, Lazada, TikTok Shop)
├── insert_retail_vn_listings.sql           # Dữ liệu seed đối chiếu 8 hệ thống bán lẻ Việt Nam
├── BAO_CAO_KIEM_THU_VA_GIAM_SAT.md         # Báo cáo chi tiết Grafana k6, JaCoCo & Monitoring
├── Slide_Bao_Ve_Tuan_15_ProjectSkateBoard.pptx
└── README.md
```

---

## 🧪 5. Kiểm Thử, Hiệu Năng & Giám Sát

* **Kiểm thử tự động Backend:**
  * Mốc Báo cáo cuối kỳ (13/12/2026): **51 bộ test / 293 ca kiểm thử đạt 100% Pass** (0 fail, 0 error, 0 skipped).
  * Cập nhật JaCoCo `0.8.16` (21/12/2026, xem chi tiết tại [`BAO_CAO_KIEM_THU_VA_GIAM_SAT.md`](./BAO_CAO_KIEM_THU_VA_GIAM_SAT.md)): bổ sung kiểm thử biên & bảng quyết định (`OrderAndCartBoundaryDecisionTest`), tổng **313/313 unit test Pass**, **Instruction Coverage `82.99%`**, **Line Coverage `81.64%`**, **Method Coverage `85.32%`**.
* **Kiểm thử chịu tải thực tế (Grafana k6):**
  * **Load Test (50 VUs):** `p95 = 109.6 ms` (`< 500ms`), `245.6 req/s`, tỉ lệ lỗi `0.01%` (3/17,492). *(Đợt đo trước đó trên docker cục bộ đạt `p95 = 50.52 ms`, `258.89 req/s`, lỗi `0.00%` trên 15,613 requests).*
  * **Stress Test (200 VUs):** `47,754 req`, `366.7 req/s`, `p95 = 575.14 ms`, lỗi `0.00%`.
  * **Spike Test (150 VUs):** `15,262 req`, `p95 = 673.93 ms`, lỗi `0.00%`.
  * **Write Flow (20 VUs):** `3,219 req`, `p95 = 26.19 ms`, lỗi `0.00%`.
* **Phân tích tĩnh & Build Frontend:** Kiểm tra bằng `oxlint` (0 lỗi) và đóng gói production bundle thành công bằng `vite build`.

---

## 🚀 6. Hướng Dẫn Cài Đặt & Khởi Chạy

### Cách 1: Khởi chạy bằng Docker Compose (Khuyên dùng)

1. Chuẩn bị file `.env` ở thư mục gốc với các biến môi trường cần thiết: `MYSQL_ROOT_PASSWORD`, `MYSQL_DATABASE`, `MYSQL_USER`, `MYSQL_PASSWORD`, `JWT_SECRET`, `GEMINI_API_KEY`, `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`.
2. Khởi chạy hệ thống:
   ```bash
   # Dùng MySQL trên máy host (profile mặc định)
   docker compose up --build

   # Hoặc bật luôn container MySQL 8.4 kèm theo
   docker compose --profile docker-db up --build
   ```

| Dịch vụ (Dev Compose) | Địa chỉ truy cập |
| :--- | :--- |
| **Frontend (React + Vite)** | `http://localhost:5000` |
| **Backend REST API** | `http://localhost:8091` |
| **Swagger UI** | `http://localhost:8091/swagger-ui.html` |
| **WebSocket STOMP** | `ws://localhost:8091/ws` |
| **Grafana Dashboard** | `http://localhost:3000` |
| **Prometheus / Alerts** | `http://localhost:9090` |
| **Jaeger Tracing** | `http://localhost:16686` |
| **Dozzle (Container Logs)** | `http://localhost:8888` |

### Cách 2: Khởi chạy thủ công (Local Development)

* **Backend (Spring Boot):**
  ```bash
  cd demo
  # Windows
  ./mvnw.cmd spring-boot:run
  # Linux / macOS
  ./mvnw spring-boot:run
  ```
  * Backend API mặc định: `http://localhost:8090` | Swagger UI: `http://localhost:8090/swagger-ui.html` | WebSocket: `ws://localhost:8090/ws`

* **Frontend (React + Vite):**
  ```bash
  cd Frontend
  npm install
  npm run dev
  ```
  * Giao diện người dùng: `http://localhost:5173`

* **Seed dữ liệu đối chiếu đa sàn (tùy chọn):** Import [`insert_marketplace_listings.sql`](./insert_marketplace_listings.sql) và [`insert_retail_vn_listings.sql`](./insert_retail_vn_listings.sql) vào cơ sở dữ liệu MySQL sau khi Backend đã khởi tạo bảng.

---

## 📑 7. Tài Liệu Kèm Theo

* **API Specification (OpenAPI 3.0.3):** [`openapi.yaml`](./openapi.yaml)
* **Báo cáo Kiểm thử, Hiệu năng & Giám sát:** [`BAO_CAO_KIEM_THU_VA_GIAM_SAT.md`](./BAO_CAO_KIEM_THU_VA_GIAM_SAT.md)
* **Tài liệu kịch bản k6:** [`monitoring/k6/README.md`](./monitoring/k6/README.md)
* **Slide bảo vệ cuối kỳ (Tuần 15):** [`Slide_Bao_Ve_Tuan_15_ProjectSkateBoard.pptx`](./Slide_Bao_Ve_Tuan_15_ProjectSkateBoard.pptx)
