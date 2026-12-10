package Project.Service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import Project.Config.VNPayConfig;
import Project.Model.Entity.Order;
import Project.Model.Entity.Payment;
import Project.Repository.OrderRepository;
import Project.Repository.PaymentRepository;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private VNPayService vnPayService;

    @Mock
    private VNPayConfig vnPayConfig;

    @InjectMocks
    private PaymentService paymentService;

    private Order order;
    private Payment payment;

    @BeforeEach
    void setUp() {
        order = new Order();
        order.setId(22);
        order.setTotalPrice(3800000);
        order.setStatus("PENDING");

        payment = new Payment();
        payment.setId(1);
        payment.setOrder(order);
        payment.setTransactionRef("PSBTEST123");
        payment.setAmount(3800000L);
        payment.setPaymentMethod("VNPAY");
        payment.setStatus("PENDING");
        payment.setCreatedAt(Instant.now());

        lenient().when(vnPayConfig.getTmnCode()).thenReturn("SO45KXPO");
        lenient().when(vnPayConfig.getFrontendUrl()).thenReturn("http://localhost:5173");
    }

    @Test
    void processPaymentReturn_shouldReturnProcessingWhenIpnNotYetProcessed() {
        Map<String, String> returnParams = Map.of(
                "vnp_TmnCode", "SO45KXPO",
                "vnp_TxnRef", "PSBTEST123",
                "vnp_Amount", "380000000",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_SecureHash", "valid"
        );

        when(vnPayService.verifySignature(returnParams)).thenReturn(true);
        when(paymentRepository.findByTransactionRef("PSBTEST123")).thenReturn(Optional.of(payment));

        String redirectUrl = paymentService.processPaymentReturn(returnParams);

        assertEquals(
                "http://localhost:5173/payment/result?status=PROCESSING&orderId=22&transactionRef=PSBTEST123",
                redirectUrl
        );
        assertEquals("PENDING", payment.getStatus());
        assertEquals("PENDING", order.getStatus());
    }

    @Test
    void processPaymentReturn_shouldReturnSuccessWhenPaymentAlreadyConfirmedByIpn() {
        payment.setStatus("SUCCESS");
        Map<String, String> returnParams = Map.of(
                "vnp_TmnCode", "SO45KXPO",
                "vnp_TxnRef", "PSBTEST123",
                "vnp_Amount", "380000000",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_SecureHash", "valid"
        );

        when(vnPayService.verifySignature(returnParams)).thenReturn(true);
        when(paymentRepository.findByTransactionRef("PSBTEST123")).thenReturn(Optional.of(payment));

        String redirectUrl = paymentService.processPaymentReturn(returnParams);

        assertEquals(
                "http://localhost:5173/payment/result?status=SUCCESS&orderId=22&transactionRef=PSBTEST123",
                redirectUrl
        );
    }

    @Test
    void processPaymentReturn_shouldReturnInvalidWhenSignatureInvalid() {
        Map<String, String> returnParams = Map.of("vnp_SecureHash", "bad");
        when(vnPayService.verifySignature(returnParams)).thenReturn(false);

        String redirectUrl = paymentService.processPaymentReturn(returnParams);

        assertEquals("http://localhost:5173/payment/result?status=INVALID", redirectUrl);
    }

    @Test
    void processPaymentIPN_shouldConfirmPaymentAndOrder() {
        Map<String, String> ipnParams = Map.of(
                "vnp_TmnCode", "SO45KXPO",
                "vnp_TxnRef", "PSBTEST123",
                "vnp_Amount", "380000000",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_TransactionNo", "15765605",
                "vnp_SecureHash", "valid"
        );

        when(vnPayService.verifySignature(ipnParams)).thenReturn(true);
        when(paymentRepository.findByTransactionRefForUpdate("PSBTEST123")).thenReturn(Optional.of(payment));

        Map<String, String> result = paymentService.processPaymentIPN(ipnParams);

        assertEquals("00", result.get("RspCode"));
        assertEquals("SUCCESS", payment.getStatus());
        assertEquals("15765605", payment.getVnpTransactionNo());
        assertEquals("CONFIRMED", order.getStatus());
        verify(orderRepository).save(order);
        verify(paymentRepository).save(payment);
    }

    @Test
    void processPaymentIPN_shouldReturn02WhenAlreadyProcessed() {
        payment.setStatus("SUCCESS");
        Map<String, String> ipnParams = Map.of(
                "vnp_TmnCode", "SO45KXPO",
                "vnp_TxnRef", "PSBTEST123",
                "vnp_Amount", "380000000",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_SecureHash", "valid"
        );

        when(vnPayService.verifySignature(ipnParams)).thenReturn(true);
        when(paymentRepository.findByTransactionRefForUpdate("PSBTEST123")).thenReturn(Optional.of(payment));

        Map<String, String> result = paymentService.processPaymentIPN(ipnParams);

        assertEquals("02", result.get("RspCode"));
        assertEquals("Payment already processed", result.get("Message"));
    }
}
