package Project.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.TreeMap;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Service;

import Project.Config.VNPayConfig;
import Project.Model.Entity.Payment;

@Service
public class VNPayService {

    private final VNPayConfig vnPayConfig;

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final ZoneId VIETNAM_ZONE =
            ZoneId.of("Asia/Ho_Chi_Minh");

    public VNPayService(VNPayConfig vnPayConfig) {
        this.vnPayConfig = vnPayConfig;
    }

    public String createPaymentUrl(Payment payment, String ipAddress) {

        Map<String, String> params = new TreeMap<>();

        Instant createdInstant = payment.getCreatedAt() != null
                ? payment.getCreatedAt()
                : Instant.now();
        LocalDateTime now = LocalDateTime.ofInstant(createdInstant, VIETNAM_ZONE);

        Instant defaultExpireInstant = createdInstant.plus(15, ChronoUnit.MINUTES);
        Instant orderExpiresAt = payment.getOrder() != null ? payment.getOrder().getExpiresAt() : null;
        Instant effectiveExpireInstant = (orderExpiresAt != null && orderExpiresAt.isBefore(defaultExpireInstant))
                ? orderExpiresAt
                : defaultExpireInstant;
        if (!effectiveExpireInstant.isAfter(createdInstant)) {
            effectiveExpireInstant = defaultExpireInstant;
        }
        LocalDateTime expireDateTime = LocalDateTime.ofInstant(effectiveExpireInstant, VIETNAM_ZONE);

        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", vnPayConfig.getTmnCode());

        // VNPay yêu cầu số tiền nhân 100
        long vnpAmount = Math.multiplyExact(payment.getAmount(), 100L);
        params.put("vnp_Amount", String.valueOf(vnpAmount));

        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", payment.getTransactionRef());

        params.put("vnp_OrderInfo",
                "Thanh toan don hang " + payment.getOrder().getId());

        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", vnPayConfig.getReturnUrl());
        params.put("vnp_IpAddr", ipAddress);

        params.put("vnp_CreateDate", now.format(DATE_FORMAT));

        params.put("vnp_ExpireDate",
                expireDateTime.format(DATE_FORMAT));

        // Tạo chuỗi dữ liệu đã encode để ký
        String hashData = buildQueryString(params);

        // Tạo chữ ký HMAC SHA512
        String secureHash = hmacSHA512(
                vnPayConfig.getHashSecret(),
                hashData
        );

        // Tạo URL thanh toán
        return vnPayConfig.getPaymentUrl()
                + "?"
                + hashData
                + "&vnp_SecureHash="
                + secureHash;
    }

    private String buildQueryString(Map<String, String> params) {

        StringBuilder result = new StringBuilder();

        for (Map.Entry<String, String> entry : params.entrySet()) {

            String key = entry.getKey();
            String value = entry.getValue();

            if (value == null || value.isEmpty()) {
                continue;
            }

            if (result.length() > 0) {
                result.append("&");
            }

            result.append(URLEncoder.encode(key, StandardCharsets.UTF_8));
            result.append("=");
            result.append(URLEncoder.encode(value, StandardCharsets.UTF_8));
        }

        return result.toString();
    }

    public boolean verifySignature(Map<String, String> params) {

        // Copy parameters để không làm thay đổi Map ban đầu
        Map<String, String> filteredParams = new TreeMap<>(params);

        // Không đưa chữ ký vào dữ liệu cần ký lại
        filteredParams.remove("vnp_SecureHash");
        filteredParams.remove("vnp_SecureHashType");

        String receivedHash = params.get("vnp_SecureHash");

        if (receivedHash == null || receivedHash.isBlank()) {
            return false;
        }

        // Tạo lại chuỗi dữ liệu theo đúng quy tắc VNPay
        String hashData = buildQueryString(filteredParams);

        // Tự tính chữ ký
        String calculatedHash = hmacSHA512(
                vnPayConfig.getHashSecret(),
                hashData
        );

        // So sánh chữ ký, tránh so sánh chuỗi thông thường
        return MessageDigest.isEqual(
                calculatedHash.toLowerCase().getBytes(StandardCharsets.UTF_8),
                receivedHash.toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
    }

    private String hmacSHA512(String key, String data) {

        try {
            Mac hmac512 = Mac.getInstance("HmacSHA512");

            SecretKeySpec secretKey = new SecretKeySpec(
                    key.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA512"
            );

            hmac512.init(secretKey);

            byte[] hash = hmac512.doFinal(
                    data.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Không thể tạo chữ ký VNPay", e
            );
        }
    }
}
