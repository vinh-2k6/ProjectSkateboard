package Project.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import Project.Repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderCompletionScheduler {

    private final OrderRepository orderRepository;
    private final OrderCompletionService orderCompletionService;

    @Value("${order.auto-complete-days:5}")
    private long autoCompleteDays;

    @Scheduled(fixedDelay = 3600000)
    public void completeDeliveredOrders() {
        Instant cutoff = Instant.now().minus(autoCompleteDays, ChronoUnit.DAYS);
        List<Integer> orderIds = orderRepository.findShippingOrderIdsReadyForAutoComplete(cutoff);

        for (Integer orderId : orderIds) {
            try {
                orderCompletionService.autoCompleteSingleOrder(orderId, cutoff);
            } catch (Exception ex) {
                log.error("Failed to auto-complete SHIPPING order {}", orderId, ex);
            }
        }
    }
}
