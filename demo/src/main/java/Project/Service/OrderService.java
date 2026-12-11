package Project.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import Project.Exception.ResourceNotFoundException;
import Project.Model.Entity.Order;
import Project.Model.Entity.OrderItem;
import Project.Model.Entity.Product;
import Project.Model.Entity.ProductSize;
import Project.Model.Entity.User;
import Project.Model.DTO.Request.CreateOrderItemDTO;
import Project.Model.DTO.Request.OrderItemRequestDTO;
import Project.Model.DTO.Response.OrderItemResponseDTO;
import Project.Model.DTO.Response.OrderResponseDTO;
import Project.Repository.OrderRepository;
import Project.Repository.ProductRepository;
import Project.Repository.ProductSizeRepository;
import Project.Repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class OrderService {

    public static final long VNPAY_PAYMENT_TIMEOUT_MINUTES = 15L;

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final ProductSizeRepository productSizeRepository;

    public OrderItemResponseDTO convertOrderItemToDTO(OrderItem orderItem) {

        return OrderItemResponseDTO.builder()
                .id(orderItem.getId())
                .product_Id(orderItem.getProduct().getId())
                .product_Name(orderItem.getProduct().getName())
                .size(orderItem.getSize())
                .quantity(orderItem.getQuantity())
                .price(orderItem.getPrice())
                .build();
    }

    public OrderResponseDTO convertOrderToDTO(Order order) {

        List<OrderItemResponseDTO> orderItems = order.getOrderItems().stream()
                .map(orderItem -> {
                    return convertOrderItemToDTO(orderItem);
                })
                .collect(Collectors.toList());

        return OrderResponseDTO.builder()
                .id(order.getId())
                .totalPrice(order.getTotalPrice())
                .status(order.getStatus())
                .paymentMethod(order.getPaymentMethod())
                .createdAt(order.getCreatedAt())
                .expiresAt(order.getExpiresAt())
                .shippedAt(order.getShippedAt())
                .receiverName(order.getReceiverName())
                .receiverPhone(order.getReceiverPhone())
                .shippingAddress(order.getShippingAddress())
                .orderItems(orderItems)
                .build();
    }

    @Transactional 
    public OrderResponseDTO createOrder(CreateOrderItemDTO request) {
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException(
                "Đơn hàng phải có ít nhất một sản phẩm"
            );
        }

        String paymentMethod = normalizePaymentMethod(request.getPaymentMethod());
        Instant now = Instant.now();

        Order order = new Order();

        order.setStatus("PENDING");
        order.setPaymentMethod(paymentMethod);
        order.setCreatedAt(now);
        order.setExpiresAt("VNPAY".equals(paymentMethod)
                ? now.plus(VNPAY_PAYMENT_TIMEOUT_MINUTES, ChronoUnit.MINUTES)
                : null);
        order.setReceiverName(request.getReceiverName());
        order.setReceiverPhone(request.getReceiverPhone());
        order.setShippingAddress(request.getShippingAddress());

        int totalPrice = 0;

        List<OrderItem> orderItems = new ArrayList<>();

        // Sort items deterministically by (productId, size) so concurrent multi-item orders lock rows in the same order and avoid deadlocks.
        List<OrderItemRequestDTO> sortedItems = new ArrayList<>(request.getItems());
        sortedItems.sort(Comparator.comparingInt(OrderItemRequestDTO::getProduct_Id)
                .thenComparingInt(OrderItemRequestDTO::getSize));

        for(OrderItemRequestDTO itemRequest : sortedItems) {

            // 1. Kiểm tra số lượng đặt mua
            int quantity = itemRequest.getQuantity();

            if(quantity <= 0) {
                throw new IllegalArgumentException(
                    "Số lượng phải lớn hơn 0"
                );
            }

            // 2. Tìm Product
            Product product = this.productRepository
                    .findById(itemRequest.getProduct_Id())
                    .orElseThrow(() ->
                            new ResourceNotFoundException("Không có product"));

            // 3. Tìm size tương ứng
            ProductSize matchedSize = null;

            if(product.getSizes() != null) {
                for (ProductSize ps : product.getSizes()) {
                    if (ps.getSize().equals(itemRequest.getSize())) {
                        matchedSize = ps;
                        break;
                    }
                }
            }

            if(matchedSize == null) {
                throw new ResourceNotFoundException("Size không tồn tại");
            }

            // 4. Kiểm tra tồn kho của size
            if(matchedSize.getQuantity() != null) {
                int sizeUpdated = this.productSizeRepository.deductSizeStock(product.getId(), itemRequest.getSize(), quantity);

                if(sizeUpdated == 0) {
                    throw new IllegalArgumentException("Size " + matchedSize.getSize() + " không đủ số lượng tồn kho");
                }

            } 

            int productUpdated = this.productRepository.deductProductStock(product.getId(), quantity);
            if(productUpdated == 0) {
                throw new IllegalArgumentException("Sản phẩm không đủ tồn kho");
            }

            OrderItem orderItem = new OrderItem();

            orderItem.setProduct(product);
            orderItem.setPrice(product.getPrice());
            orderItem.setQuantity(quantity);
            orderItem.setSize(itemRequest.getSize());
            orderItem.setOrder(order);

            totalPrice += product.getPrice() * quantity;

            orderItems.add(orderItem);
        }

        order.setTotalPrice(totalPrice);
        order.setOrderItems(orderItems);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
	    String email = auth.getName();

        System.out.println("AUTH NAME = [" + auth.getName() + "]");
        System.out.println("PRINCIPAL = [" + auth.getPrincipal() + "]");

        User user = userRepository.findByEmail(email);

        order.setUser(user);
        return convertOrderToDTO(
                this.orderRepository.save(order)
        );
    }

    public List<OrderResponseDTO> fetchOrdersForAdmin() {

        List<OrderResponseDTO> orderResponseDTO = this.orderRepository
                .findAll()
                .stream()
                .map(order -> {
                    return convertOrderToDTO(order);
                })
                .collect(Collectors.toList());

        return orderResponseDTO;
    }

    public List<OrderResponseDTO> fetchOrders(int userId) {

        List<OrderResponseDTO> orderResponseDTO = this.orderRepository
                .searchOrdersOfUser(userId)
                .stream()
                .map(order -> {
                    return convertOrderToDTO(order);
                })
                .collect(Collectors.toList());

        return orderResponseDTO;
    }

    public List<OrderResponseDTO> fetchAllOrders(String status) {
        List<Order> orders;
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) {
            orders = this.orderRepository.findAllByOrderByCreatedAtDesc();
        } else {
            orders = this.orderRepository.findByStatusOrderByCreatedAtDesc(status.trim().toUpperCase());
        }
        return orders.stream()
                .map(this::convertOrderToDTO)
                .collect(Collectors.toList());
    }

    public OrderResponseDTO fetchOrderById(int id) {

        Order order = this.orderRepository
                .findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Khong co don hang"));

        return convertOrderToDTO(order);
    }

    // public OrderResponseDTO cancelOrder(int id) {

    //     Order order = orderRepository
    //             .findById(id)
    //             .orElseThrow(() ->
    //                     new ResourceNotFoundException("Khong co don hang"));

    //     order.setStatus("CANCELLED");

    //     return convertOrderToDTO(
    //             orderRepository.save(order)
    //     );
    // }

    @Transactional
    public OrderResponseDTO updateOrderStatus(int id, String status) {

        Order order = orderRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Không có đơn hàng"));

        String normalizedStatus = status == null ? "" : status.trim().toUpperCase();

        // Chặn hủy đơn khi đang giao hàng hoặc đã hoàn thành
        if ("CANCELLED".equals(normalizedStatus)) {
            if ("SHIPPING".equals(order.getStatus()) || "COMPLETED".equals(order.getStatus())) {
                throw new IllegalArgumentException(
                        "Không thể hủy đơn hàng đang giao hàng hoặc đã hoàn thành");
            }

            // Chỉ hoàn kho khi chuyển sang CANCELLED lần đầu
            int updated = this.orderRepository.cancelOrderIfNotCancelled(id);

            if (updated == 0) {
                OrderResponseDTO response = convertOrderToDTO(order);
                response.setStatus("CANCELLED");
                return response;
            }

            restoreOrderStock(order);
            OrderResponseDTO orderResponseDTO = convertOrderToDTO(order);
            orderResponseDTO.setStatus("CANCELLED");
            return orderResponseDTO;
        }

        if ("SHIPPING".equals(normalizedStatus)) {
            if ("CANCELLED".equals(order.getStatus()) || "COMPLETED".equals(order.getStatus())) {
                throw new IllegalArgumentException(
                        "Không thể chuyển đơn hàng đã hủy hoặc đã hoàn thành sang SHIPPING");
            }
            if (order.getShippedAt() == null) {
                order.setShippedAt(Instant.now());
            }
        }

        order.setStatus(normalizedStatus);

        return convertOrderToDTO(
                orderRepository.save(order)
        );
    }

    @Transactional
    public OrderResponseDTO completeOrderByCustomer(int orderId, int userId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không có đơn hàng"));

        if (order.getUser() == null || !order.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("Bạn không có quyền xác nhận đơn hàng này");
        }

        if (!"SHIPPING".equals(order.getStatus())) {
            throw new IllegalArgumentException("Chỉ có thể xác nhận đã nhận hàng khi đơn đang ở trạng thái SHIPPING");
        }

        order.setStatus("COMPLETED");
        return convertOrderToDTO(orderRepository.save(order));
    }

    /**
     * Atomically completes a SHIPPING order after the auto-complete window without customer confirmation.
     */
    @Transactional
    public Optional<OrderResponseDTO> autoCompleteShippingOrder(int orderId, Instant cutoff) {
        Order order = orderRepository.findByIdForUpdate(orderId).orElse(null);
        if (order == null || !"SHIPPING".equals(order.getStatus())) {
            return Optional.empty();
        }

        Instant shippedAnchor = order.getShippedAt() != null ? order.getShippedAt() : order.getCreatedAt();
        if (shippedAnchor == null || shippedAnchor.isAfter(cutoff)) {
            return Optional.empty();
        }

        order.setStatus("COMPLETED");
        Order savedOrder = orderRepository.save(order);
        return Optional.of(convertOrderToDTO(savedOrder));
    }

    /**
     * Atomically cancels an expired PENDING VNPay order under a row lock and restores its reserved inventory.
     * Returns empty if the order was already confirmed, cancelled, or not yet past the cutoff.
     */
    @Transactional
    public Optional<OrderResponseDTO> expirePendingVNPayOrder(int orderId, Instant cutoff) {
        Order order = orderRepository.findByIdForUpdate(orderId).orElse(null);
        if(order == null) {
            return Optional.empty();
        }
        if(!"PENDING".equals(order.getStatus()) || !"VNPAY".equalsIgnoreCase(order.getPaymentMethod())) {
            return Optional.empty();
        }
        if(order.getExpiresAt() == null || order.getExpiresAt().isAfter(cutoff)) {
            return Optional.empty();
        }

        order.setStatus("CANCELLED");
        Order savedOrder = orderRepository.save(order);
        restoreOrderStock(savedOrder);

        return Optional.of(convertOrderToDTO(savedOrder));
    }

    private String normalizePaymentMethod(String rawPaymentMethod) {
        if(rawPaymentMethod == null || rawPaymentMethod.isBlank()) {
            return "COD";
        }
        String normalized = rawPaymentMethod.trim().toUpperCase();
        if(!"COD".equals(normalized) && !"VNPAY".equals(normalized)) {
            throw new IllegalArgumentException("Phương thức thanh toán không hợp lệ: " + rawPaymentMethod);
        }
        return normalized;
    }

    private void restoreOrderStock(Order order) {
        if(order.getOrderItems() == null) {
            return;
        }

        for(OrderItem item : order.getOrderItems()) {
            Product product = item.getProduct();

            ProductSize matchedSize = null;
            if (product.getSizes() != null) {
                for (ProductSize ps : product.getSizes()) {
                    if (ps.getSize().equals(item.getSize())) {
                        matchedSize = ps;
                        break;
                    }
                }
            }

            if(matchedSize != null && matchedSize.getQuantity() != null) {
                int sizeUpdated = this.productSizeRepository.restoreSizeQuantity(
                        product.getId(), item.getSize(), item.getQuantity());
                if (sizeUpdated == 0) {
                    throw new IllegalArgumentException("Không tìm thấy size để hoàn kho");
                }
            }

            int productUpdated = this.productRepository.restoreProductQuantity(
                    product.getId(), item.getQuantity());
            if(productUpdated == 0) {
                throw new IllegalArgumentException("Không tìm thấy sản phẩm để hoàn kho");
            }
        }
    }

    @Transactional 
    public OrderResponseDTO updateOrderById(int id, CreateOrderItemDTO updateOrderItem) {

        Order order = this.orderRepository
                .findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Khong co don hang"));

        int totalPrice = 0;

        // Xóa các OrderItem cũ
        order.getOrderItems().clear();

        // Thêm các OrderItem mới
        for(OrderItemRequestDTO itemRequest : updateOrderItem.getItems()) {

            Product product = this.productRepository
                    .findById(itemRequest.getProduct_Id())
                    .orElseThrow(() ->
                            new ResourceNotFoundException("Khong co product"));

            ProductSize matchedSize = null;
            if(product.getSizes() != null) {
                for(ProductSize ps : product.getSizes()) {
                    if(ps.getSize().equals(itemRequest.getSize())) {
                        matchedSize = ps;
                        break;
                    }
                }
            }

            if(matchedSize == null) {
                throw new ResourceNotFoundException("Size khong ton tai");
            }

            if(matchedSize.getQuantity() != null && matchedSize.getQuantity() < itemRequest.getQuantity()) {
                throw new IllegalArgumentException("Số lượng tồn kho cho size " + itemRequest.getSize() + " không đủ");
            }

            OrderItem orderItem = new OrderItem();

            orderItem.setProduct(product);
            orderItem.setPrice(product.getPrice());
            orderItem.setQuantity(itemRequest.getQuantity());
            orderItem.setSize(itemRequest.getSize());

            // Thiết lập quan hệ OrderItem -> Order
            orderItem.setOrder(order);

            // Thêm vào List mà Hibernate đang quản lý
            order.getOrderItems().add(orderItem);

            totalPrice += product.getPrice() * itemRequest.getQuantity();
        }

        order.setTotalPrice(totalPrice);

        return convertOrderToDTO(
                this.orderRepository.save(order)
        );
    }

    public int getUserIdByOrderId(int orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Khong tim duoc order"));

        return order.getUser().getId();
    }
}