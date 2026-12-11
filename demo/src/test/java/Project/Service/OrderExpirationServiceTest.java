package Project.Service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import Project.Model.DTO.OrderWebSocketEvent;
import Project.Model.DTO.Response.OrderResponseDTO;
import Project.Repository.PaymentRepository;

@ExtendWith(MockitoExtension.class)
class OrderExpirationServiceTest {

    @Mock
    private OrderService orderService;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private OrderExpirationService orderExpirationService;

    @Test
    void expireSingleOrder_shouldMarkPaymentsExpiredAndNotifyWhenOrderCancelled() {
        Instant cutoff = Instant.now();
        OrderResponseDTO cancelledDto = OrderResponseDTO.builder()
                .id(101)
                .status("CANCELLED")
                .paymentMethod("VNPAY")
                .build();

        when(orderService.expirePendingVNPayOrder(101, cutoff)).thenReturn(Optional.of(cancelledDto));
        when(orderService.getUserIdByOrderId(101)).thenReturn(7);

        boolean result = orderExpirationService.expireSingleOrder(101, cutoff);

        assertTrue(result);
        verify(paymentRepository).updatePendingPaymentsStatusByOrderId(101, "EXPIRED");
        verify(messagingTemplate).convertAndSend(eq("/topic/orders/user/7"), any(OrderWebSocketEvent.class));
    }

    @Test
    void expireSingleOrder_shouldDoNothingWhenOrderWasNotExpired() {
        Instant cutoff = Instant.now();
        when(orderService.expirePendingVNPayOrder(101, cutoff)).thenReturn(Optional.empty());

        boolean result = orderExpirationService.expireSingleOrder(101, cutoff);

        assertFalse(result);
        verify(paymentRepository, never()).updatePendingPaymentsStatusByOrderId(any(), any());
        verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));
    }
}
