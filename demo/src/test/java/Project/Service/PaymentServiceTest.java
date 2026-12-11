package Project.Service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import Project.Config.VNPayConfig;
import Project.Model.DTO.OrderWebSocketEvent;
import Project.Model.DTO.Response.OrderResponseDTO;
import Project.Model.Entity.Order;
import Project.Model.Entity.Payment;
import Project.Model.Entity.User;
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

    @Mock
    private OrderService orderService;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private PaymentService paymentService;

    private User user;
    private Order order;
    private Payment payment;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(5);
        user.setEmail("user@gmail.com");

        order = new Order();
        order.setId(22);
        order.setUser(user);
        order.setTotalPrice(3800000);
        order.setStatus("PENDING");
        order.setPaymentMethod("VNPAY");
        order.setCreatedAt(Instant.now());
        order.setExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));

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
        when(paymentRepository.findByTransactionRef("PSBTEST123")).thenReturn(Optional.of(payment));
        when(orderRepository.findByIdForUpdate(22)).thenReturn(Optional.of(order));
        when(paymentRepository.findByTransactionRefForUpdate("PSBTEST123")).thenReturn(Optional.of(payment));
        when(orderRepository.save(order)).thenReturn(order);
        when(orderService.convertOrderToDTO(order)).thenReturn(
                OrderResponseDTO.builder().id(22).status("CONFIRMED").build()
        );

        Map<String, String> result = paymentService.processPaymentIPN(ipnParams);

        assertEquals("00", result.get("RspCode"));
        assertEquals("SUCCESS", payment.getStatus());
        assertEquals("15765605", payment.getVnpTransactionNo());
        assertEquals("CONFIRMED", order.getStatus());
        verify(orderRepository).save(order);
        verify(paymentRepository).save(payment);
        verify(messagingTemplate).convertAndSend(eq("/topic/orders/user/5"), any(OrderWebSocketEvent.class));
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
        when(paymentRepository.findByTransactionRef("PSBTEST123")).thenReturn(Optional.of(payment));
        when(orderRepository.findByIdForUpdate(22)).thenReturn(Optional.of(order));
        when(paymentRepository.findByTransactionRefForUpdate("PSBTEST123")).thenReturn(Optional.of(payment));

        Map<String, String> result = paymentService.processPaymentIPN(ipnParams);

        assertEquals("02", result.get("RspCode"));
        assertEquals("Payment already processed", result.get("Message"));
    }

    @Test
    void processPaymentIPN_shouldMarkRefundRequiredWhenOrderAlreadyCancelled() {
        order.setStatus("CANCELLED");
        Map<String, String> ipnParams = Map.of(
                "vnp_TmnCode", "SO45KXPO",
                "vnp_TxnRef", "PSBTEST123",
                "vnp_Amount", "380000000",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_TransactionNo", "15765699",
                "vnp_SecureHash", "valid"
        );

        when(vnPayService.verifySignature(ipnParams)).thenReturn(true);
        when(paymentRepository.findByTransactionRef("PSBTEST123")).thenReturn(Optional.of(payment));
        when(orderRepository.findByIdForUpdate(22)).thenReturn(Optional.of(order));
        when(paymentRepository.findByTransactionRefForUpdate("PSBTEST123")).thenReturn(Optional.of(payment));

        Map<String, String> result = paymentService.processPaymentIPN(ipnParams);

        assertEquals("00", result.get("RspCode"));
        assertEquals("REFUND_REQUIRED", payment.getStatus());
        assertEquals("CANCELLED", order.getStatus());
        verify(orderRepository, never()).save(any(Order.class));
        verify(paymentRepository).save(payment);
    }

    @Test
    void createPayment_shouldThrowWhenOrderExpired() {
        order.setExpiresAt(Instant.now().minusSeconds(10));
        when(orderRepository.findByIdForUpdate(22)).thenReturn(Optional.of(order));

        RuntimeException ex = assertThrows(
                RuntimeException.class,
                () -> paymentService.createPayment(22, 5, "127.0.0.1")
        );

        assertTrue(ex.getMessage().contains("hết thời gian"));
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void createPayment_shouldThrowWhenOrderIsCod() {
        order.setPaymentMethod("COD");
        order.setExpiresAt(null);
        when(orderRepository.findByIdForUpdate(22)).thenReturn(Optional.of(order));

        RuntimeException ex = assertThrows(
                RuntimeException.class,
                () -> paymentService.createPayment(22, 5, "127.0.0.1")
        );

        assertTrue(ex.getMessage().contains("COD"));
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void processPaymentReturn_shouldReturnFailedWhenPaymentExpired() {
        payment.setStatus("EXPIRED");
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
                "http://localhost:5173/payment/result?status=FAILED&orderId=22&transactionRef=PSBTEST123",
                redirectUrl
        );
    }
}
