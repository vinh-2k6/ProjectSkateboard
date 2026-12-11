package Project.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import Project.Config.VNPayConfig;
import Project.Model.DTO.OrderWebSocketEvent;
import Project.Model.DTO.Response.OrderResponseDTO;
import Project.Model.DTO.Response.PaymentResponseDTO;
import Project.Model.Entity.Order;
import Project.Model.Entity.Payment;
import Project.Repository.OrderRepository;
import Project.Repository.PaymentRepository;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class PaymentService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final VNPayService vnPayService;
    private final VNPayConfig vnPayConfig;
    private final OrderService orderService;
    private final SimpMessagingTemplate messagingTemplate;

    private Map<String, String> ipnResponse(String rspCode, String message) {
        return Map.of("RspCode", rspCode, 
                      "Message", message);
    }

    @Autowired
    public PaymentService(OrderRepository orderRepository, PaymentRepository paymentRepository,
            VNPayService vnPayService,
            VNPayConfig vnPayConfig,
            OrderService orderService,
            SimpMessagingTemplate messagingTemplate) {

        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.vnPayService = vnPayService;
        this.vnPayConfig = vnPayConfig;
        this.orderService = orderService;
        this.messagingTemplate = messagingTemplate;
    }

    public PaymentService(OrderRepository orderRepository, PaymentRepository paymentRepository,
            VNPayService vnPayService,
            VNPayConfig vnPayConfig) {
        this(orderRepository, paymentRepository, vnPayService, vnPayConfig, null, null);
    }


    @Transactional
    public PaymentResponseDTO createPayment(
            Integer orderId,
            Integer userId,
            String ipAddress) {

        // 1. Tìm và khóa Order trong database để tránh race condition với job hủy đơn quá hạn
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new RuntimeException("Không tìm thấy đơn hàng"));

        // 2. Kiểm tra đơn hàng có thuộc user đang đăng nhập không
        if (!order.getUser().getId().equals(userId)) {
            throw new RuntimeException(
                    "Bạn không có quyền thanh toán đơn hàng này");
        }

        // 3. Chỉ cho phép thanh toán đơn hàng đang PENDING
        if (!"PENDING".equals(order.getStatus())) {
            throw new RuntimeException(
                    "Đơn hàng không ở trạng thái có thể thanh toán");
        }

        if ("COD".equalsIgnoreCase(order.getPaymentMethod())) {
            throw new RuntimeException(
                    "Đơn hàng thanh toán khi nhận hàng (COD) không hỗ trợ thanh toán VNPay");
        }

        Instant now = Instant.now();
        if (order.getExpiresAt() != null && !now.isBefore(order.getExpiresAt())) {
            throw new RuntimeException(
                    "Đơn hàng đã hết thời gian thanh toán VNPay");
        }

        // Hỗ trợ đơn cũ chưa có paymentMethod / expiresAt
        if (order.getPaymentMethod() == null) {
            order.setPaymentMethod("VNPAY");
            order.setExpiresAt(now.plus(OrderService.VNPAY_PAYMENT_TIMEOUT_MINUTES, ChronoUnit.MINUTES));
            orderRepository.save(order);
        }

        if (paymentRepository.existsByOrder_IdAndStatus(orderId, "SUCCESS")) {
            throw new RuntimeException(
                    "Đơn hàng này đã được thanh toán");
        }

        // 4. Lấy số tiền từ database
        Long amount = (long) order.getTotalPrice();

        if (amount <= 0) {
            throw new RuntimeException(
                    "Số tiền thanh toán không hợp lệ");
        }

        // 5. Tạo mã giao dịch riêng cho lần thanh toán này
        String transactionRef = "PSB" +
                UUID.randomUUID().toString().replace("-", "");

        // 6. Tạo Payment
        Payment payment = new Payment();

        payment.setOrder(order);
        payment.setTransactionRef(transactionRef);
        payment.setAmount(amount);
        payment.setPaymentMethod("VNPAY");
        payment.setStatus("PENDING");

        // 7. Lưu Payment xuống database
        Payment savedPayment = paymentRepository.save(payment);

        // 8. Tạo URL thanh toán VNPay
        String paymentUrl = vnPayService.createPaymentUrl(
                savedPayment,
                ipAddress
        );

        // 9. Trả URL cho Frontend
        return new PaymentResponseDTO(
                paymentUrl,
                transactionRef
        );
    }


    @Transactional
    public Map<String, String> processPaymentIPN(
            Map<String, String> params) {

        // 1. Xác minh chữ ký
        if (!vnPayService.verifySignature(params)) {
            return ipnResponse("97", "Invalid signature");
        }

        // 2. Kiểm tra mã website
        if (!vnPayConfig.getTmnCode().equals(
                params.get("vnp_TmnCode"))) {

            return ipnResponse("97", "Invalid merchant");
        }

        // 3. Lấy transactionRef
        String transactionRef = params.get("vnp_TxnRef");

        if (transactionRef == null || transactionRef.isBlank()) {
            return ipnResponse("01", "Order not found");
        }

        // 4. Đọc non-locking để lấy orderId, sau đó khóa theo thứ tự cố định Order -> Payment tránh deadlock với job hết hạn
        Payment lookup = paymentRepository
                .findByTransactionRef(transactionRef)
                .orElse(null);

        if (lookup == null) {
            return ipnResponse("01", "Order not found");
        }

        Order lockedOrder = orderRepository
                .findByIdForUpdate(lookup.getOrder().getId())
                .orElse(null);

        if (lockedOrder == null) {
            return ipnResponse("01", "Order not found");
        }

        Payment payment = paymentRepository
                .findByTransactionRefForUpdate(transactionRef)
                .orElse(null);

        if (payment == null) {
            return ipnResponse("01", "Order not found");
        }

        // 5. Kiểm tra số tiền
        String amountParam = params.get("vnp_Amount");

        long receivedAmount;

        try {
            receivedAmount = Long.parseLong(amountParam);
        } catch (Exception e) {
            return ipnResponse("04", "Invalid amount");
        }

        long expectedAmount = Math.multiplyExact(
                payment.getAmount(),
                100L
        );

        if (receivedAmount != expectedAmount) {
            return ipnResponse("04", "Invalid amount");
        }

        // 6. Kiểm tra trạng thái đã xử lý trước đó
        if (!"PENDING".equals(payment.getStatus())) {

            return ipnResponse(
                    "02",
                    "Payment already processed"
            );
        }

        // 7. Lấy kết quả VNPay và cập nhật Payment + Order dưới khóa Order
        applyPaymentResult(
                lockedOrder,
                payment,
                params.get("vnp_ResponseCode"),
                params.get("vnp_TransactionStatus"),
                params.get("vnp_TransactionNo")
        );

        // 8. Thông báo VNPay đã nhận và xử lý IPN
        return ipnResponse("00", "Confirm Success");
    }


    @Transactional(readOnly = true)
    public String processPaymentReturn(Map<String, String> params) {

        // 1. Xác minh chữ ký
        if (!vnPayService.verifySignature(params)) {
            return buildFrontendUrl("INVALID", null, null);
        }

        // 2. Kiểm tra mã website
        if (!vnPayConfig.getTmnCode().equals(
                params.get("vnp_TmnCode"))) {

            return buildFrontendUrl("INVALID", null, null);
        }

        // 3. Lấy transactionRef
        String transactionRef = params.get("vnp_TxnRef");

        if (transactionRef == null || transactionRef.isBlank()) {
            return buildFrontendUrl("INVALID", null, null);
        }

        // 4. Tìm Payment
        Payment payment = paymentRepository
                .findByTransactionRef(transactionRef)
                .orElse(null);

        if (payment == null) {
            return buildFrontendUrl("INVALID", null, null);
        }

        // 5. Kiểm tra số tiền
        try {
            long receivedAmount = Long.parseLong(
                    params.get("vnp_Amount")
            );

            long expectedAmount = Math.multiplyExact(
                    payment.getAmount(),
                    100L
            );

            if (receivedAmount != expectedAmount) {
                return buildFrontendUrl("INVALID", null, null);
            }

        } catch (Exception e) {
            return buildFrontendUrl("INVALID", null, null);
        }

        // 6. Lấy kết quả từ VNPay
        String responseCode = params.get("vnp_ResponseCode");

        String transactionStatus =
                params.get("vnp_TransactionStatus");

        // 7. Xác định trạng thái hiển thị
        String resultStatus;

        if ("SUCCESS".equals(payment.getStatus())) {

            // IPN đã cập nhật thành công
            resultStatus = "SUCCESS";

        } else if ("FAILED".equals(payment.getStatus())
                || "EXPIRED".equals(payment.getStatus())
                || "REFUND_REQUIRED".equals(payment.getStatus())) {

            resultStatus = "FAILED";

        } else if ("00".equals(responseCode) &&
                "00".equals(transactionStatus)) {

            // VNPay báo thành công nhưng IPN
            // có thể chưa cập nhật database
            resultStatus = "PROCESSING";

        } else {

            resultStatus = "FAILED";
        }

        // 8. Redirect về Frontend
        return buildFrontendUrl(
                resultStatus,
                payment.getOrder().getId(),
                transactionRef
        );
    }


    private String buildFrontendUrl(
            String status,
            Integer orderId,
            String transactionRef) {

        StringBuilder url = new StringBuilder(
                vnPayConfig.getFrontendUrl()
        );

        // Xử lý trường hợp URL có dấu / ở cuối
        if (url.charAt(url.length() - 1) == '/') {
            url.deleteCharAt(url.length() - 1);
        }

        url.append("/payment/result?status=");
        url.append(URLEncoder.encode(
                status,
                StandardCharsets.UTF_8
        ));

        if (orderId != null) {
            url.append("&orderId=");
            url.append(orderId);
        }

        if (transactionRef != null) {
            url.append("&transactionRef=");
            url.append(URLEncoder.encode(
                    transactionRef,
                    StandardCharsets.UTF_8
            ));
        }

        return url.toString();
    }

    private void applyPaymentResult(
            Order lockedOrder,
            Payment payment,
            String responseCode,
            String transactionStatus,
            String transactionNo) {

        payment.setVnpResponseCode(responseCode);
        payment.setVnpTransactionNo(transactionNo);

        if("00".equals(responseCode) && "00".equals(transactionStatus)) {
            if("PENDING".equals(lockedOrder.getStatus())) {
                payment.setStatus("SUCCESS");
                lockedOrder.setStatus("CONFIRMED");
                Order savedOrder = orderRepository.save(lockedOrder);
                notifyOrderUpdate(savedOrder);
            } else {
                // Đơn đã bị hủy/hết hạn hoặc đã xác nhận trước đó -> không xác nhận lại, đánh dấu cần hoàn tiền
                payment.setStatus("REFUND_REQUIRED");
                log.warn("VNPay IPN success received for order {} in status {} (txnRef={}, vnpTxnNo={}); marked REFUND_REQUIRED",
                        lockedOrder.getId(), lockedOrder.getStatus(), payment.getTransactionRef(), transactionNo);
            }
        } else {
            payment.setStatus("FAILED");
        }

        paymentRepository.save(payment);
    }

    private void notifyOrderUpdate(Order order) {
        if (orderService == null || messagingTemplate == null || order.getUser() == null) {
            return;
        }
        try {
            OrderResponseDTO dto = orderService.convertOrderToDTO(order);
            messagingTemplate.convertAndSend(
                    "/topic/orders/user/" + order.getUser().getId(),
                    new OrderWebSocketEvent("UPDATE", dto)
            );
        } catch (Exception ex) {
            log.warn("Failed to send WebSocket update for order {}", order.getId(), ex);
        }
    }

}