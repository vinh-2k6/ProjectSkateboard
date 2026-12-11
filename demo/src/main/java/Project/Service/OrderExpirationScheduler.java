package Project.Service;

import java.time.Instant;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import Project.Repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderExpirationScheduler {

    // Small grace buffer past vnp_ExpireDate so an in-flight IPN at minute 15:00 can finish before auto-cancel.
    private static final long EXPIRATION_GRACE_SECONDS = 30L;

    private final OrderRepository orderRepository;
    private final OrderExpirationService orderExpirationService;

    @Scheduled(fixedDelay = 30000)
    public void cancelExpiredVNPayOrders() {
        Instant cutoff = Instant.now().minusSeconds(EXPIRATION_GRACE_SECONDS);
        List<Integer> expiredOrderIds = orderRepository.findExpiredPendingVNPayOrderIds(cutoff);

        for (Integer orderId : expiredOrderIds) {
            try {
                orderExpirationService.expireSingleOrder(orderId, cutoff);
            } catch (Exception ex) {
                log.error("Failed to auto-cancel expired VNPay order {}", orderId, ex);
            }
        }
    }
}
