package Project.Service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import Project.Config.VNPayConfig;
import Project.Model.Entity.Order;
import Project.Model.Entity.Payment;

@ExtendWith(MockitoExtension.class)
class VNPayServiceTest {

    @Mock
    private VNPayConfig vnPayConfig;

    private VNPayService vnPayService;

    @BeforeEach
    void setUp() {
        vnPayService = new VNPayService(vnPayConfig);
        when(vnPayConfig.getTmnCode()).thenReturn("SO45KXPO");
        when(vnPayConfig.getHashSecret()).thenReturn("SECRETKEY1234567890");
        when(vnPayConfig.getPaymentUrl()).thenReturn("https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html");
        when(vnPayConfig.getReturnUrl()).thenReturn("http://localhost:8090/api/v1/payment/vnpay/return");
    }

    @Test
    void createPaymentUrl_shouldCapExpireDateAtOrderExpiresAtOnRetry() {
        Instant orderCreatedAt = Instant.parse("2026-12-10T10:00:00Z");
        Instant orderExpiresAt = orderCreatedAt.plus(15, ChronoUnit.MINUTES);
        Instant retryCreatedAt = orderCreatedAt.plus(10, ChronoUnit.MINUTES);

        Order order = new Order();
        order.setId(55);
        order.setExpiresAt(orderExpiresAt);

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setAmount(100000L);
        payment.setTransactionRef("PSBRETRY1");
        payment.setCreatedAt(retryCreatedAt);

        String url = vnPayService.createPaymentUrl(payment, "127.0.0.1");
        Map<String, String> queryParams = parseQueryParams(url);

        String expectedExpire = LocalDateTime.ofInstant(orderExpiresAt, ZoneId.of("Asia/Ho_Chi_Minh"))
                .format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        assertEquals(expectedExpire, queryParams.get("vnp_ExpireDate"));
        assertTrue(vnPayService.verifySignature(queryParams));
    }

    private Map<String, String> parseQueryParams(String url) {
        String query = url.substring(url.indexOf('?') + 1);
        Map<String, String> params = new HashMap<>();
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            String key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
            String val = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
            params.put(key, val);
        }
        return params;
    }
}
