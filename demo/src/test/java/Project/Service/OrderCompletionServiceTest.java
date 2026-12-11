package Project.Service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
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

@ExtendWith(MockitoExtension.class)
class OrderCompletionServiceTest {

    @Mock
    private OrderService orderService;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private OrderCompletionService orderCompletionService;

    @Test
    void autoCompleteSingleOrder_shouldNotifyOwnerWhenCompleted() {
        Instant cutoff = Instant.now();
        OrderResponseDTO completedDto = OrderResponseDTO.builder()
                .id(200)
                .status("COMPLETED")
                .build();

        when(orderService.autoCompleteShippingOrder(200, cutoff)).thenReturn(Optional.of(completedDto));
        when(orderService.getUserIdByOrderId(200)).thenReturn(9);

        boolean result = orderCompletionService.autoCompleteSingleOrder(200, cutoff);

        assertTrue(result);
        verify(messagingTemplate).convertAndSend(eq("/topic/orders/user/9"), any(OrderWebSocketEvent.class));
    }

    @Test
    void autoCompleteSingleOrder_shouldDoNothingWhenNotReady() {
        Instant cutoff = Instant.now();
        when(orderService.autoCompleteShippingOrder(200, cutoff)).thenReturn(Optional.empty());

        boolean result = orderCompletionService.autoCompleteSingleOrder(200, cutoff);

        assertFalse(result);
        verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));
    }
}
