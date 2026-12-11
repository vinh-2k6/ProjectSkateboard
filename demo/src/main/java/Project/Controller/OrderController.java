package Project.Controller;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import Project.Helper.ApiResponse;
import Project.Model.DTO.Request.CreateOrderItemDTO;
import Project.Model.DTO.Response.OrderResponseDTO;
import Project.Model.DTO.OrderWebSocketEvent;
import Project.Service.OrderService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final SimpMessagingTemplate messagingTemplate;

    @PostMapping("/orders")
    public ResponseEntity<ApiResponse<OrderResponseDTO>> postOrder(
            @Valid @RequestBody CreateOrderItemDTO request) {

        OrderResponseDTO order = this.orderService.createOrder(request);

        return ApiResponse.created(order);
    }

    @GetMapping("/orders")
    public ResponseEntity<ApiResponse<List<OrderResponseDTO>>> getAllOrders(
            @RequestParam(required = false) String status) {
        List<OrderResponseDTO> orders = this.orderService.fetchAllOrders(status);
        return ApiResponse.success(orders);
    }

    @GetMapping("my-orders")
    public ResponseEntity<ApiResponse<List<OrderResponseDTO>>> getOrders() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		Jwt jwt = (Jwt) auth.getPrincipal();

		Integer userId = Integer.valueOf(jwt.getClaimAsString("id"));
        List<OrderResponseDTO> orders = this.orderService.fetchOrders(userId);

        return ApiResponse.success(orders);
    }

    @GetMapping("/orders/{id}")
    public ResponseEntity<ApiResponse<OrderResponseDTO>> getOrder(
            @PathVariable int id) {

        OrderResponseDTO order = this.orderService.fetchOrderById(id);

        return ApiResponse.success(order);
    }

    @PatchMapping("/orders/{id}")
    public ResponseEntity<ApiResponse<OrderResponseDTO>> updateOrderStatus(
            @PathVariable int id,
            @RequestParam String status) {      

        String normalizedStatus = status == null ? "" : status.trim().toUpperCase();
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = false;

        if(auth != null) {
            for(GrantedAuthority authority : auth.getAuthorities()) {
                if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                    isAdmin = true;
                    break;
                }
            }
        }

        if (!isAdmin) {
            int ownerId = this.orderService.getUserIdByOrderId(id);
            if(auth != null) {
                Jwt jwt = (Jwt) auth.getPrincipal();
                Integer currentUserId = Integer.valueOf(jwt.getClaimAsString("id"));
                if (!currentUserId.equals(ownerId)) {
                    throw new IllegalArgumentException("Bạn không có quyền cập nhật đơn hàng này");
                }
            }

            OrderResponseDTO currentOrder = this.orderService.fetchOrderById(id);
            boolean canCancelPending = "CANCELLED".equals(normalizedStatus)
                    && "PENDING".equals(currentOrder.getStatus());
            boolean canConfirmReceived = "COMPLETED".equals(normalizedStatus)
                    && "SHIPPING".equals(currentOrder.getStatus());

            if(!canCancelPending && !canConfirmReceived) {
                throw new IllegalArgumentException("Bạn không có quyền chuyển sang trạng thái: " + normalizedStatus);
            }
        }

        OrderResponseDTO order = this.orderService.updateOrderStatus(id, normalizedStatus);

        int userId = this.orderService.getUserIdByOrderId(id);

        OrderWebSocketEvent event = new OrderWebSocketEvent("UPDATE", order);

        messagingTemplate.convertAndSend(
                "/topic/orders/user/" + userId,
                event
        );

        return ApiResponse.success(order);
    }

    @PatchMapping("/orders/{id}/complete")
    public ResponseEntity<ApiResponse<OrderResponseDTO>> completeOrder(
            @PathVariable int id) {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if(auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            throw new IllegalArgumentException("Không xác thực được người dùng");
        }

        Integer currentUserId = Integer.valueOf(jwt.getClaimAsString("id"));
        OrderResponseDTO order = this.orderService.completeOrderByCustomer(id, currentUserId);

        OrderWebSocketEvent event = new OrderWebSocketEvent("UPDATE", order);
        messagingTemplate.convertAndSend(
                "/topic/orders/user/" + currentUserId,
                event
        );

        return ApiResponse.success(order);
    }
}