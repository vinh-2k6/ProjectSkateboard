# Báo Cáo Kiểm Thử, Hiệu Năng & Giám Sát — ProjectSkateBoard

- **Ngày chốt số liệu:** `2026-12-21`
- **Commit mốc trước khi nâng cấp monitoring/JaCoCo:** `3efe5a1` *(nhắc nhớ: gắn Git tag cố định như `v1.0-baseline` sau khi commit để làm mốc so sánh cho các lần tối ưu sau)*
- **Kiến trúc:** Monolith (`Spring Boot 4.1.1 / Java 25`, `React + Vite 8`, `MySQL 8.4`, `Redis 7`)

---

## 1. Hệ thống Giám sát (3 trụ cột Observability + Alerting)

| Trụ cột | Công cụ triển khai | Cổng (Dev) | Chức năng chính |
|---|---|---:|---|
| **Traces** | OpenTelemetry Java Agent v2.26.0 + Jaeger | `:16686` | Truy vết phân tán `project-skateboard-backend` (OTLP `:4318`) |
| **Logs** | `RequestLoggingFilter` + Dozzle + Loki/Promtail | `:8888` | Log `[HTTP] METHOD URI -> STATUS (ms)` (bỏ qua `/actuator/*`), gom log container real-time |
| **Metrics** | Actuator + Micrometer + Prometheus + Grafana | `:9090` / `:3000` | `p50 / p90 / p95 / p99`, RPS, 5xx %, JVM Heap, HikariCP, Tomcat busy threads (Avg/Med/Max), Network RX/TX |
| **Health Probes** | Blackbox Exporter `v0.30.0` | `:9115` | Probe HTTP/TCP cho 9 thành phần: `backend`, `frontend`, `mysql`, `redis`, `prometheus`, `grafana`, `jaeger`, `loki`, `dozzle` |
| **Container Stats** | `gregmika/docker_stats_exporter` | `:9273` | RAM, CPU %, Network I/O (RX/TX) của từng container `skateboard-*` |
| **Alerting** | Prometheus Rule Files (`monitoring/prometheus/alerts.yml`) | `:9090/alerts` | 6 rule tự động: `BackendDown`, `ServiceProbeDown`, `High5xxErrorRate (>5%)`, `HighApiP95Latency (>500ms)`, `HighContainerCpu (>85%)`, `HighJvmHeapUsage (>85%)` |

*(Ghi chú kỹ thuật: `docker_container_cpu_usage_seconds_total` từ `gregmika/docker_stats_exporter` trả theo nanosecond nên PromQL chia `1e9` để ra đúng % CPU thực tế.)*

---

## 2. Kết quả Kiểm thử chịu tải thực tế (Grafana k6)

Tất cả số liệu dưới đây được trích xuất **trực tiếp từ output chạy thật** bằng `grafana/k6` ngày `2026-12-21` trên môi trường Docker dev (`http://host.docker.internal:8091`):

| Kịch bản | VUs (max) | Tổng req (RPS) | Lỗi thực tế | avg | p50 (med) | p90 | p95 (Ngưỡng) | p99 | max | Băng thông (RX / TX) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| **Load Test** (`load-test.js`) | 50 | 17,492 (`245.6/s`) | **0.01%** (3/17,492)* | 37.54 ms | 25.07 ms | 84.76 ms | **109.6 ms** (`<500ms` ✓) | 185.89 ms | 446.68 ms | 862 kB/s / 49 kB/s |
| **Stress Test** (`stress-test.js`) | 200 | 47,754 (`366.7/s`) | 0.00% (0/47,754) | 238.92 ms | 217.06 ms | 476.7 ms | **575.14 ms** (`<1500ms` ✓) | 861.07 ms | 1.73 s | 1.6 MB/s / 65 kB/s |
| **Spike Test** (`spike-test.js`) | 150 | 15,262 (`253.3/s`) | 0.00% (0/15,262) | 334.62 ms | 350.02 ms | 582.71 ms | **673.93 ms** (`<1500ms` ✓) | 953.15 ms | 2.01 s | 1.4 MB/s / 26 kB/s |
| **Write Flow** (`write-flow-test.js`) | 20 | 3,219 (`63.8/s`) | 0.00% (0/3,219) | 18.92 ms | 18.21 ms | 23.97 ms | **26.19 ms** (`<800ms` ✓) | 44.35 ms | 145.08 ms | 107 kB/s / 28 kB/s |

*\*Chi tiết 3 lỗi thực tế ở `load-test.js`: 3 request `GET /api/v1/products?page=1&size=8` gặp `dial: i/o timeout` ở cuối phiên chạy (giây `1m07s–1m10s`, tỉ lệ 3/17,492 = 0.01%). Ghi nhận nguyên trạng để theo dõi khả năng mở kết nối đồng thời.*

**Điểm chậm nhất ở Load Test (50 VUs):**
- `GET /products` filter: `p95 = 182.04 ms`, `p99 = 263.48 ms`
- `GET /products` list: `p95 = 167.97 ms`, `p99 = 268.90 ms`
- `GET /products/{id}`: `p95 = 117.36 ms`, `p99 = 167.46 ms`
- Nhanh nhất: `GET /auth/account` (`p95 = 12.11 ms`)

---

## 3. Kết quả Unit Test & Độ phủ JaCoCo 0.8.16

Lệnh đã chạy:
```powershell
cd demo
.\mvnw.cmd test -o "-Dtest=!*IntegrationTest,!*E2E*,!ProjectApplicationTests,!ActuatorMonitoringTest"
```
- **Kết quả:** `313` tests run, `0` failures, `0` errors, `0` skipped *(chưa tính các test Integration/E2E cần Spring context/MySQL/Redis)*
- **Báo cáo HTML đầy đủ:** `demo/target/site/jacoco/index.html`

| Chỉ số JaCoCo (65 classes) | Covered / Total | Tỷ lệ |
|---|---:|---:|
| **Instruction** | 11,975 / 14,429 | **82.99%** |
| **Line** | 2,445 / 2,995 | **81.64%** |
| **Method** | 337 / 395 | **85.32%** |
| **Branch** | 829 / 1,473 | **56.28%** |
| **Complexity** | 543 / 1,133 | **47.93%** |

**Phân tích các class có Branch Coverage thấp (< 60%) — ưu tiên bổ sung test hoặc tỉa code thừa:**
- `GeminiService` (10.0%, 2/20) — phụ thuộc SDK bên ngoài
- `ProductService` (20.6%, 7/34) — còn nhiều nhánh filter/tìm kiếm chưa cover
- `OutfitStylistService` (39.3%, 55/140) — nhiều nhánh xử lý phản hồi AI
- `ChatFeedbackService` (45.1%, 32/71)
- `OrderController` (46.7%, 14/30), `PaymentController` (50.0%, 10/20)
- `ProductMessageMatcher` (48.3%, 115/238)
- `ChatService` (53.6%, 104/194), `PaymentService` (56.6%, 43/76), `VNPayService` (59.1%, 13/22)

### Test mới bổ sung theo kỹ thuật chuẩn
File: `demo/src/test/java/Project/Service/OrderAndCartBoundaryDecisionTest.java` (**21 test case mới**):
- **Boundary Value Analysis (BVA):**
  - Số lượng thêm giỏ hàng (tồn kho size 40 = 5): `-1`, `0` (`min-1`), `1` (`min`), `5` (`max`), `6` (`max+1`).
  - Cộng dồn giỏ hàng (đang có 2): `+3` (đúng biên `5`), `+4` (tràn biên `6`).
  - Cập nhật số lượng: `-1`, `0`.
  - Mốc hết hạn đơn VNPay 15 phút: `cutoff - 1s` (hết hạn), `cutoff` (đúng biên → hết hạn), `cutoff + 1s` (chưa hết hạn).
- **Equivalence Partitioning & Decision Table:**
  - Tổ hợp `(status × paymentMethod × expiresAt)` cho `expirePendingVNPayOrder` (6 rule).
  - Bảng chuyển trạng thái bị chặn cho `updateOrderStatus` (`SHIPPING/COMPLETED -> CANCELLED`, `CANCELLED/COMPLETED -> SHIPPING`).

---

## 4. Lịch sử Lỗi thực tế đã phát hiện & xử lý (từ `git log` + rà soát)

| Commit / Ngày | Vấn đề / Bug phát hiện | Cách xử lý | Trạng thái |
|---|---|---|---|
| `76ca57d` (2026-10-28) | Lỗi cập nhật realtime WebSocket đơn hàng (`OrderWebSocketEvent` / `OrderController`) | Đồng bộ event DTO và luồng frontend `Orders.jsx` | Đã fix |
| `5af5716` (2026-11-15) | Lỗi đăng nhập & xử lý ngoại lệ xác thực/đơn hàng | Sửa `SecurityConfig`, `GoogleIdentityConfig`, `GlobalExceptionHandler` | Đã fix |
| `8664a68` (2026-11-23) | Lỗi endpoint chatbot (`ChatController`) | Sửa mapping/tham số xử lý | Đã fix |
| `c64bcb5` (2026-12-08) | Sai sót logic thêm sản phẩm vào giỏ hàng và đặt hàng | Sửa kiểm tra tồn kho size/sản phẩm trong `CartService`, `OrderService` | Đã fix |
| `83e80d2` (2026-12-10) | **Race condition:** sản phẩm còn số lượng 1, user gửi request hủy đơn 2 lần đồng thời làm hoàn kho sai | Dùng update atomic có điều kiện `cancelOrderIfNotCancelled` + bổ sung test E2E/Integration | Đã fix |
| `78592c5` (2026-12-11) | **Race condition:** hủy đơn hết hạn VNPay và webhook IPN thanh toán đến cùng lúc | Row lock `findByIdForUpdate`, tách `OrderExpirationService`/`Scheduler`, đánh dấu `REFUND_REQUIRED` khi IPN tới muộn | Đã fix |
| `79b67ef` (2026-12-12) | Lỗi biên dịch do ký tự UTF-8 BOM trong 7 file Java | Loại bỏ BOM ở 7 file nguồn | Đã fix |
| `fc6752c` (2026-12-12) | Lỗi constructor injection `ChatController` và thiếu test properties trên CI | Sửa constructor injection, thêm `demo/src/test/resources/application.properties` | Đã fix |
| `2026-12-21` (CI/CD) | Docker build backend fail với `curl exit code: 23` khi tải OTel agent | Đưa `WORKDIR /app` lên trước lệnh `curl` trong `demo/Dockerfile` | Đã fix |
| `2026-12-21` (Monitoring) | Blackbox báo `frontend` DOWN (HTTP 403) do Vite 8 chặn header `Host: frontend` | Thêm `server.allowedHosts: ['frontend', 'localhost']` trong `Frontend/vite.config.js` | Đã fix |
| `2026-12-21` (Monitoring) | `docker-stats-exporter` pull lỗi `unauthorized` từ `ghcr.io` & CPU % vọt `1e9` lần | Đổi sang image public `gregmika/docker_stats_exporter:latest` và chia `1e9` trong PromQL | Đã fix |
| **`2026-12-21` (BVA review)** | **`Product.java` dòng 48:** `@Min(value = 0, message = "Quantity phải lớn hơn hoặc bằng 1")` — quy tắc (`>= 0`) mâu thuẫn với thông báo lỗi (`>= 1`) | Ghi nhận lại để nhóm thống nhất nghiệp vụ (cho phép hết hàng = `0` hay bắt buộc `>= 1`) | **Còn mở (chưa sửa)** |

---

## 5. Chính sách API Versioning & Deprecation (định hướng)

- Hiện tại toàn bộ 11 controller sử dụng tiền tố **`/api/v1`** (chưa phát hành `v2`).
- **Quy ước khi cần lên `/api/v2` có breaking change:**
  1. Giữ `/api/v1` chạy song song tối thiểu 1 chu kỳ release (không đổi cấu trúc JSON trực tiếp trên `v1`).
  2. Gắn header chuẩn HTTP: `Deprecation: true`, `Sunset: <ngày ngưng hỗ trợ>` và `Link: </api/v2/...>; rel="successor-version"` cho các endpoint `v1` cũ.
  3. Cập nhật tài liệu Swagger/OpenAPI riêng cho cả `v1` và `v2` (và nâng `info.version` trong `openapi.yaml` từ `"v0"` lên `"1.0.0"` để khớp với `/api/v1`).
