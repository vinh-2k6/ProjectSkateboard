package Project.Service;

import java.time.Instant;
import java.util.Optional;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import Project.Model.DTO.OrderWebSocketEvent;
import Project.Model.DTO.Response.OrderResponseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderCompletionService {

    private final OrderService orderService;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Auto-completes a single SHIPPING order past the delivery confirmation window
     * and pushes a WebSocket update to the order owner.
     */
    @Transactional
    public boolean autoCompleteSingleOrder(int orderId, Instant cutoff) {
        Optional<OrderResponseDTO> completedOpt = orderService.autoCompleteShippingOrder(orderId, cutoff);
        if (completedOpt.isEmpty()) {
            return false;
        }

        OrderResponseDTO completedOrder = completedOpt.get();
        try {
            int userId = orderService.getUserIdByOrderId(orderId);
            messagingTemplate.convertAndSend(
                    "/topic/orders/user/" + userId,
                    new OrderWebSocketEvent("UPDATE", completedOrder)
            );
        } catch (Exception ex) {
            log.warn("Auto-completed order {}, but WebSocket notification failed", orderId, ex);
        }

        log.info("Auto-completed SHIPPING order {} after delivery window", orderId);
        return true;
    }
}
