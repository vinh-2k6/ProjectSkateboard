package Project.Service;

import java.time.Instant;
import java.util.Optional;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import Project.Model.DTO.OrderWebSocketEvent;
import Project.Model.DTO.Response.OrderResponseDTO;
import Project.Repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderExpirationService {

    private final OrderService orderService;
    private final PaymentRepository paymentRepository;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Expires a single timed-out PENDING VNPay order, restores inventory, marks its pending payments EXPIRED,
     * and broadcasts a WebSocket update to the order owner.
     */
    @Transactional
    public boolean expireSingleOrder(int orderId, Instant cutoff) {
        Optional<OrderResponseDTO> cancelledOpt = orderService.expirePendingVNPayOrder(orderId, cutoff);
        if (cancelledOpt.isEmpty()) {
            return false;
        }

        paymentRepository.updatePendingPaymentsStatusByOrderId(orderId, "EXPIRED");

        OrderResponseDTO cancelledOrder = cancelledOpt.get();
        try {
            int userId = orderService.getUserIdByOrderId(orderId);
            messagingTemplate.convertAndSend(
                    "/topic/orders/user/" + userId,
                    new OrderWebSocketEvent("UPDATE", cancelledOrder)
            );
        } catch (Exception ex) {
            log.warn("Expired order {} cancelled and stock restored, but WebSocket notification failed", orderId, ex);
        }

        log.info("Auto-cancelled expired VNPay order {} and restored stock", orderId);
        return true;
    }
}
