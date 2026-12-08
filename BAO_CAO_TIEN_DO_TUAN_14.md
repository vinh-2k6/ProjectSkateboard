# BÁO CÁO TIẾN ĐỘ TUẦN 14 — TECHNICAL EVALUATION (GIAI ĐOẠN 1)

**Dự án:** ProjectSkateBoard — Nền tảng TMĐT Giày & Trang phục Tích hợp Trợ lý AI  
**Mốc đánh giá:** Tuần 14 — Hoàn thiện chức năng MVP, đánh giá chất lượng triển khai, tài liệu API và bằng chứng kiểm thử  
**Nhóm thực hiện:** 2 thành viên (Thành viên 1 & Thành viên 2)

---

## 1. Bảng phân công và các công việc đã hoàn thành

Trong Tuần 14, nhóm đã hoàn thiện toàn bộ phạm vi MVP đã cam kết. Người dùng hiện có thể thực hiện trọn vẹn các luồng nghiệp vụ chính từ đăng ký/đăng nhập, chọn size sản phẩm, đặt hàng và mua hàng, đến tương tác với trợ lý AI để so sánh sản phẩm giữa các sàn và gửi ảnh trang phục để AI đánh giá độ phù hợp cũng như lên ý tưởng phối đồ.

| Thành viên | Nhiệm vụ chính | Chi tiết công việc đã hoàn thành |
| :--- | :--- | :--- |
| **Thành viên 1** | **AI so sánh sản phẩm giữa các sàn TMĐT** | • Nghiên cứu, thu thập và chuẩn hóa dữ liệu đối chiếu sản phẩm trên các sàn thương mại điện tử (Shopee, Lazada, TikTok Shop) với các sản phẩm của cửa hàng.<br>• Xây dựng và hoàn thiện tính năng AI so sánh sản phẩm giữa các sàn: cho phép người dùng hỏi trực tiếp qua khung chat hoặc bấm xem đối chiếu ngay trên trang sản phẩm.<br>• Triển khai cơ chế phân tích mức độ trùng khớp về giá bán, chất liệu, thông số kỹ thuật, lượt bán, đánh giá sao và cung cấp đường dẫn tham khảo sang từng sàn kèm ghi chú minh bạch về nguồn dữ liệu.<br>• Hỗ trợ cập nhật mã trạng thái phản hồi trong tài liệu đặc tả API. |
| **Thành viên 2** | **AI gợi ý phối đồ & Hệ thống lõi mua sắm, xác thực** | • **AI gợi ý phối đồ (Outfit Stylist):** Hoàn thiện tính năng tư vấn phối đồ theo phong cách/dịp sử dụng và nâng cấp tính năng đa phương thức cho phép người dùng gửi hoặc dán ảnh trang phục đang mặc để AI nhận diện, chấm điểm độ phù hợp khi kết hợp với sản phẩm giày, giải thích ưu/nhược điểm và đề xuất thêm set đồ phối kèm (áo, quần, phụ kiện).<br>• **Đăng ký & Đăng nhập:** Hoàn thành toàn bộ luồng đăng ký tài khoản, đăng nhập bằng email/mật khẩu, đăng nhập nhanh qua Google, làm mới phiên đăng nhập bằng JWT/Refresh Token, luồng quên và đặt lại mật khẩu qua email, cùng cơ chế phân quyền người dùng và quản trị viên.<br>• **Chọn size, đặt hàng & mua hàng:** Hoàn thiện quản lý tồn kho chi tiết theo từng size sản phẩm, cho phép người dùng chọn size khi thêm vào giỏ hàng, cập nhật giỏ hàng, đặt hàng/mua hàng, trừ tồn kho và hoàn kho đúng theo size khi hủy đơn, kèm thông báo trạng thái đơn hàng theo thời gian thực.<br>• **Tài liệu & Kiểm thử:** Cập nhật đặc tả API OpenAPI, chuẩn hóa cấu trúc phản hồi và xây dựng bộ kiểm thử tự động (Unit, Integration, End-to-End). |

---

## 2. Báo cáo kết quả kiểm thử

Nhóm đã xây dựng và tổng hợp bộ kiểm thử tự động phía Backend bao phủ nhiều tầng từ thực thể dữ liệu, kiểm tra đầu vào, tầng nghiệp vụ, tầng điều khiển API, kiểm thử phân quyền/bảo mật đến kiểm thử tích hợp và luồng End-to-End (happy path, lỗi validation đầu vào, truy cập chưa xác thực 401, truy cập sai quyền 403 và các lỗi nghiệp vụ như hết tồn kho theo size).

- **Tổng số bộ kiểm thử đã chạy:** 45 bộ kiểm thử
- **Tổng số test cases:** 236 test cases
  - **Đạt (Passed):** 228 / 236 (96,6%)
  - **Thất bại (Failed):** 2 / 236
  - **Lỗi thực thi (Errors):** 6 / 236
  - **Bỏ qua (Skipped):** 0
- **Chi tiết kết quả theo nhóm:**
  - Toàn bộ **21 bộ kiểm thử mới và vừa cập nhật** cho bảo mật phân quyền, các API chính, xử lý ngoại lệ toàn cục, kiểm thử tích hợp (luồng xác thực & phân quyền, luồng giỏ hàng & đặt hàng) và kiểm thử End-to-End (luồng mua sắm của người dùng & quản trị) đều **đạt 100%**.
  - Các trường hợp fail/error còn lại nằm tập trung ở 3 bộ kiểm thử đơn vị cũ chưa kịp đồng bộ sau khi cập nhật logic AI model và logic quản lý tồn kho theo từng size (nêu rõ tại Mục 3).

---

## 3. Các công việc chưa xong

1. **Chưa sửa xong kiểm thử ở 3 file cũ:**
   - `GeminiServiceTest`: 1 fail, 4 error (do kịch bản mock trong test đang sử dụng tên model Gemini cũ, chưa khớp với cấu hình model hiện tại).
   - `OrderServiceTest`: 2 error (`Size không tồn tại` ở các case tạo và cập nhật đơn hàng do chưa bổ sung dữ liệu size sau khi chuyển sang kiểm tra tồn kho theo từng size).
   - `ProductValidationTest`: 1 fail (do kiểm tra ràng buộc số lượng cũ chưa đồng bộ với thay đổi của sản phẩm theo size).
2. **Chưa build Docker hoàn chỉnh:** Chưa thực hiện build image và kiểm thử chạy toàn bộ hệ thống khép kín qua Docker trên môi trường sạch.
3. **Chưa thiết lập CI/CD:** Chưa cấu hình pipeline tự động chạy kiểm thử và build kiểm tra mỗi khi đẩy code hoặc tạo Pull Request.

---

## 4. Vấn đề cần hỗ trợ

- Cần xin góp ý của giảng viên về phạm vi kiểm thử tích hợp/E2E khi tách khỏi dịch vụ ngoài (như Gemini API và SMTP Email) và mức độ yêu cầu đối với cấu hình CI/CD trong giai đoạn nước rút Tuần 15.

---

## 5. Kế hoạch tuần tới (Tuần 15)

| Công việc | Thành viên chịu trách nhiệm | Mục tiêu đầu ra |
| :--- | :--- | :--- |
| Mở rộng & rà soát độ chính xác dữ liệu đối chiếu đa sàn; hoàn thiện kịch bản kiểm tra chức năng AI so sánh sàn và kịch bản demo | Thành viên 1 | Dữ liệu đối chiếu đầy đủ, không sai lệch thông số |
| Sửa dứt điểm 3 file kiểm thử (`GeminiServiceTest`, `OrderServiceTest`, `ProductValidationTest`) để đạt 236/236 pass; bổ sung rule mật khẩu mạnh (≥ 1 chữ hoa, ≥ 1 ký tự đặc biệt) | Thành viên 2 | Bộ kiểm thử đạt 100% pass, luồng đăng ký bảo mật hơn |
| Thực hiện build và chạy thử nghiệm toàn bộ hệ thống bằng Docker; thiết lập pipeline CI/CD cơ bản chạy kiểm thử tự động | Thành viên 1 & Thành viên 2 | Môi trường demo Docker ổn định, CI chạy test tự động |
