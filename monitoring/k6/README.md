# Bộ kịch bản Load / Stress / Spike Test (Grafana k6)

Tất cả script nằm trong `monitoring/k6/` và mount trực tiếp vào container `grafana/k6` (không cần cài k6 trên máy).
Trong lúc chạy, mở Grafana tại `http://localhost:3000` để theo dõi **p50 / p95 / p99**, **RPS**, **JVM Heap** và **HikariCP DB Pool** theo thời gian thực.

## 1. Load Test toàn diện (50 VUs — kiểm tra hiệu năng chuẩn)
Bao gồm: `/products`, lọc giá `/products?minPrice=...`, tìm theo tên `/products/name`, chi tiết `/products/{id}`, `/brands`, `/categories`, `/comments`, `/auth/account`, `/my-orders`, `/cart`:

```powershell
docker run --rm -v "${PWD}\monitoring\k6:/scripts" grafana/k6 run --summary-trend-stats="avg,min,med,p(90),p(95),p(99),max" /scripts/load-test.js
```

## 2. Stress Test (tăng dần lên 200 VUs — tìm điểm nghẽn / bão hòa DB Pool)
```powershell
docker run --rm -v "${PWD}\monitoring\k6:/scripts" grafana/k6 run --summary-trend-stats="avg,min,med,p(90),p(95),p(99),max" /scripts/stress-test.js
```

## 3. Spike Test (bùng nổ đột ngột từ 5 lên 150 VUs — giả lập Flash Sale)
```powershell
docker run --rm -v "${PWD}\monitoring\k6:/scripts" grafana/k6 run --summary-trend-stats="avg,min,med,p(90),p(95),p(99),max" /scripts/spike-test.js
```

## 4. Write Flow Test (20 VUs — ghi DB thật: Thêm / Sửa / Xóa giỏ hàng)
Mỗi Virtual User tự đăng nhập/đăng ký tài khoản riêng và dọn sạch item vừa thêm sau mỗi vòng:
```powershell
docker run --rm -v "${PWD}\monitoring\k6:/scripts" grafana/k6 run --summary-trend-stats="avg,min,med,p(90),p(95),p(99),max" /scripts/write-flow-test.js
```

## Chạy vào server khác (ví dụ Prod cổng 8090 hoặc VPS)
Thêm `-e BASE_URL=http://host.docker.internal:8090` (hoặc domain/IP VPS) trước `/scripts/...`.
