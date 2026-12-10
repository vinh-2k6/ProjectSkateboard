package Project.Controller;

import java.net.URI;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import Project.Helper.ApiResponse;
import Project.Model.DTO.Response.PaymentResponseDTO;
import Project.Service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/payment/vnpay")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/create/{orderId}")
    public ResponseEntity<ApiResponse<PaymentResponseDTO>> createPayment(
            @PathVariable Integer orderId,
            HttpServletRequest request) {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Jwt jwt = (Jwt) auth.getPrincipal();
        Integer userId = Integer.valueOf(jwt.getClaimAsString("id"));

        String ipAddress = extractClientIp(request);
        PaymentResponseDTO response = paymentService.createPayment(orderId, userId, ipAddress);

        return ApiResponse.success(response);
    }

    @GetMapping("/return")
    public ResponseEntity<Void> handleVNPayReturn(
            @RequestParam Map<String, String> params) {

        log.info("VNPay Return received: txnRef={}, responseCode={}, transactionStatus={}",
                params.get("vnp_TxnRef"),
                params.get("vnp_ResponseCode"),
                params.get("vnp_TransactionStatus"));

        String redirectUrl = paymentService.processPaymentReturn(params);

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(redirectUrl))
                .build();
    }

    @GetMapping("/ipn")
    public ResponseEntity<Map<String, String>> handleVNPayIPN(
            @RequestParam Map<String, String> params) {

        log.info("VNPay IPN received: tmnCode={}, txnRef={}, responseCode={}, transactionStatus={}",
                params.get("vnp_TmnCode"),
                params.get("vnp_TxnRef"),
                params.get("vnp_ResponseCode"),
                params.get("vnp_TransactionStatus"));

        Map<String, String> response = paymentService.processPaymentIPN(params);
        log.info("VNPay IPN response: {}", response);

        return ResponseEntity.ok(response);
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank() && !"unknown".equalsIgnoreCase(forwardedFor)) {
            String firstIp = forwardedFor.split(",")[0].trim();
            return normalizeLocalhostIp(firstIp);
        }

        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank() && !"unknown".equalsIgnoreCase(realIp)) {
            return normalizeLocalhostIp(realIp.trim());
        }

        return normalizeLocalhostIp(request.getRemoteAddr());
    }

    private String normalizeLocalhostIp(String ip) {
        if ("0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip) || ip == null || ip.isBlank()) {
            return "127.0.0.1";
        }
        return ip;
    }
}
