package Project.Service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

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

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductSizeRepository productSizeRepository;

    @InjectMocks
    private OrderService orderService;

    private Product product;
    private ProductSize productSize;
    private User user;
    private Order order;
    private OrderItem orderItem;

    @BeforeEach
    void setUp() {
        product = new Product();
        product.setId(10);
        product.setName("Skateboard");
        product.setPrice(500);
        product.setQuantity(10);

        productSize = new ProductSize();
        productSize.setId(1);
        productSize.setSize(40);
        productSize.setQuantity(10);
        productSize.setProduct(product);

        product.setSizes(new ArrayList<>(List.of(productSize)));

        user = new User();
        user.setId(1);
        user.setEmail("test@gmail.com");

        order = new Order();
        order.setId(100);
        order.setUser(user);
        order.setTotalPrice(1000);
        order.setStatus("PENDING");
        order.setCreatedAt(Instant.parse("2026-01-01T10:00:00Z"));

        orderItem = new OrderItem();
        orderItem.setId(1);
        orderItem.setProduct(product);
        orderItem.setSize(40);
        orderItem.setQuantity(2);
        orderItem.setPrice(500);
        orderItem.setOrder(order);

        order.setOrderItems(new ArrayList<>(List.of(orderItem)));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // Helper tạo OrderItemRequestDTO
    private OrderItemRequestDTO createOrderItemRequestDTO(
            int productId, int size, int quantity) {

        OrderItemRequestDTO request = new OrderItemRequestDTO();
        request.setProduct_Id(productId);
        request.setSize(size);
        request.setQuantity(quantity);

        return request;
    }

    // Helper tạo CreateOrderItemDTO
    private CreateOrderItemDTO createOrderRequest() {
        CreateOrderItemDTO request = new CreateOrderItemDTO();

        request.setItems(
                new ArrayList<>(List.of(
                        createOrderItemRequestDTO(10, 40, 2)
                ))
        );

        return request;
    }

    // Helper giả lập người dùng đã đăng nhập
    private void setAuthenticatedUser(String email) {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        email,
                        null
                );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);
    }

    // 1. convertOrderItemToDTO
    @Test
    void convertOrderItemToDTO_shouldReturnCorrectDTO() {

        OrderItemResponseDTO result =
                orderService.convertOrderItemToDTO(orderItem);

        assertNotNull(result);
        assertEquals(1, result.getId());
        assertEquals(10, result.getProduct_Id());
        assertEquals("Skateboard", result.getProduct_Name());
        assertEquals(40, result.getSize());
        assertEquals(2, result.getQuantity());
        assertEquals(500, result.getPrice());
    }

    // 2. convertOrderToDTO
    @Test
    void convertOrderToDTO_shouldReturnCorrectDTO() {

        OrderResponseDTO result =
                orderService.convertOrderToDTO(order);

        assertNotNull(result);
        assertEquals(100, result.getId());
        assertEquals(1000, result.getTotalPrice());
        assertEquals("PENDING", result.getStatus());
        assertEquals(order.getCreatedAt(), result.getCreatedAt());

        assertEquals(1, result.getOrderItems().size());

        OrderItemResponseDTO itemDTO =
                result.getOrderItems().get(0);

        assertEquals(1, itemDTO.getId());
        assertEquals(10, itemDTO.getProduct_Id());
        assertEquals("Skateboard", itemDTO.getProduct_Name());
        assertEquals(2, itemDTO.getQuantity());
    }

    // 3. createOrder thành công
    @Test
    void createOrder_shouldCreateOrderSuccessfully() {

        CreateOrderItemDTO request = createOrderRequest();

        setAuthenticatedUser("test@gmail.com");

        when(productRepository.findById(10))
                .thenReturn(Optional.of(product));

        when(productSizeRepository.deductSizeStock(10, 40, 2))
                .thenReturn(1);

        when(productRepository.deductProductStock(10, 2))
                .thenReturn(1);

        when(userRepository.findByEmail("test@gmail.com"))
                .thenReturn(user);

        // save() trả về chính Order được truyền vào
        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponseDTO result =
                orderService.createOrder(request);

        assertNotNull(result);
        assertEquals(1000, result.getTotalPrice());
        assertEquals("PENDING", result.getStatus());
        assertEquals(1, result.getOrderItems().size());

        verify(productRepository).findById(10);
        verify(productSizeRepository).deductSizeStock(10, 40, 2);
        verify(productRepository).deductProductStock(10, 2);
        verify(productRepository, never()).save(any(Product.class));
        verify(userRepository).findByEmail("test@gmail.com");
        verify(orderRepository).save(any(Order.class));
    }

    // 3b. createOrder thất bại khi size không đủ tồn kho
    @Test
    void createOrder_shouldThrowExceptionWhenSizeStockInsufficient() {

        CreateOrderItemDTO request = createOrderRequest();

        when(productRepository.findById(10))
                .thenReturn(Optional.of(product));

        when(productSizeRepository.deductSizeStock(10, 40, 2))
                .thenReturn(0);

        assertThrows(
                IllegalArgumentException.class,
                () -> orderService.createOrder(request)
        );

        verify(productRepository, never()).deductProductStock(anyInt(), anyInt());
        verify(orderRepository, never()).save(any(Order.class));
    }

    // 3c. createOrder thất bại khi tổng tồn kho sản phẩm không đủ
    @Test
    void createOrder_shouldThrowExceptionWhenProductStockInsufficient() {

        CreateOrderItemDTO request = createOrderRequest();

        when(productRepository.findById(10))
                .thenReturn(Optional.of(product));

        when(productSizeRepository.deductSizeStock(10, 40, 2))
                .thenReturn(1);

        when(productRepository.deductProductStock(10, 2))
                .thenReturn(0);

        assertThrows(
                IllegalArgumentException.class,
                () -> orderService.createOrder(request)
        );

        verify(orderRepository, never()).save(any(Order.class));
    }

    // 4. createOrder khi Product không tồn tại
    @Test
    void createOrder_shouldThrowExceptionWhenProductNotFound() {

        CreateOrderItemDTO request = createOrderRequest();

        when(productRepository.findById(10))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> orderService.createOrder(request)
        );

        verify(orderRepository, never()).save(any(Order.class));
    }

    // 5. fetchOrders thành công
    @Test
    void fetchOrders_shouldReturnOrdersOfUser() {

        when(orderRepository.searchOrdersOfUser(1))
                .thenReturn(List.of(order));

        List<OrderResponseDTO> result =
                orderService.fetchOrders(1);

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(100, result.get(0).getId());

        verify(orderRepository).searchOrdersOfUser(1);
    }

    // 6. fetchOrders khi không có đơn hàng
    @Test
    void fetchOrders_shouldReturnEmptyList() {

        when(orderRepository.searchOrdersOfUser(1))
                .thenReturn(List.of());

        List<OrderResponseDTO> result =
                orderService.fetchOrders(1);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // 7. fetchOrderById thành công
    @Test
    void fetchOrderById_shouldReturnOrderWhenFound() {

        when(orderRepository.findById(100))
                .thenReturn(Optional.of(order));

        OrderResponseDTO result =
                orderService.fetchOrderById(100);

        assertNotNull(result);
        assertEquals(100, result.getId());
        assertEquals(1000, result.getTotalPrice());

        verify(orderRepository).findById(100);
    }

    // 8. fetchOrderById khi không tìm thấy
    @Test
    void fetchOrderById_shouldThrowExceptionWhenNotFound() {

        when(orderRepository.findById(999))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> orderService.fetchOrderById(999)
        );
    }

    // 9. updateOrderStatus sang CANCELLED hoàn kho thành công
    @Test
    void updateOrderStatus_shouldCancelAndRestoreStock() {

        when(orderRepository.findById(100))
                .thenReturn(Optional.of(order));

        when(orderRepository.cancelOrderIfNotCancelled(100))
                .thenReturn(1);

        when(productSizeRepository.restoreSizeQuantity(10, 40, 2))
                .thenReturn(1);

        when(productRepository.restoreProductQuantity(10, 2))
                .thenReturn(1);

        OrderResponseDTO result =
                orderService.updateOrderStatus(100, "CANCELLED");

        assertNotNull(result);
        assertEquals("CANCELLED", result.getStatus());

        verify(orderRepository).cancelOrderIfNotCancelled(100);
        verify(productSizeRepository).restoreSizeQuantity(10, 40, 2);
        verify(productRepository).restoreProductQuantity(10, 2);
        verify(orderRepository, never()).save(any(Order.class));
    }

    // 10. updateOrderStatus sang CANCELLED khi đơn đã CANCELLED (hoặc bị request khác hủy trước) không hoàn kho lần nữa
    @Test
    void updateOrderStatus_shouldNotRestoreStockWhenAlreadyCancelled() {

        when(orderRepository.findById(100))
                .thenReturn(Optional.of(order));

        when(orderRepository.cancelOrderIfNotCancelled(100))
                .thenReturn(0);

        OrderResponseDTO result =
                orderService.updateOrderStatus(100, "CANCELLED");

        assertNotNull(result);
        assertEquals("CANCELLED", result.getStatus());

        verify(orderRepository).cancelOrderIfNotCancelled(100);
        verify(productSizeRepository, never()).restoreSizeQuantity(anyInt(), any(), anyInt());
        verify(productRepository, never()).restoreProductQuantity(anyInt(), anyInt());
        verify(orderRepository, never()).save(any(Order.class));
    }

    // 11. updateOrderStatus thành công
    @Test
    void updateOrderStatus_shouldUpdateStatusSuccessfully() {

        when(orderRepository.findById(100))
                .thenReturn(Optional.of(order));

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponseDTO result =
                orderService.updateOrderStatus(100, "SHIPPED");

        assertNotNull(result);
        assertEquals("SHIPPED", result.getStatus());

        verify(orderRepository).save(order);
    }

    // 12. updateOrderStatus khi không tìm thấy
    @Test
    void updateOrderStatus_shouldThrowExceptionWhenNotFound() {

        when(orderRepository.findById(999))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> orderService.updateOrderStatus(999, "SHIPPED")
        );

        verify(orderRepository, never()).save(any(Order.class));
    }

    // 13. updateOrderById thành công
    @Test
    void updateOrderById_shouldUpdateOrderItemsSuccessfully() {

        CreateOrderItemDTO request = createOrderRequest();

        when(orderRepository.findById(100))
                .thenReturn(Optional.of(order));

        when(productRepository.findById(10))
                .thenReturn(Optional.of(product));

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponseDTO result =
                orderService.updateOrderById(100, request);

        assertNotNull(result);
        assertEquals(1000, result.getTotalPrice());
        assertEquals(1, result.getOrderItems().size());

        OrderItemResponseDTO updatedItem =
                result.getOrderItems().get(0);

        assertEquals(10, updatedItem.getProduct_Id());
        assertEquals(2, updatedItem.getQuantity());
        assertEquals(500, updatedItem.getPrice());

        verify(orderRepository).findById(100);
        verify(productRepository).findById(10);
        verify(orderRepository).save(order);
    }

    // 14. updateOrderById khi Order không tồn tại
    @Test
    void updateOrderById_shouldThrowExceptionWhenOrderNotFound() {

        CreateOrderItemDTO request = createOrderRequest();

        when(orderRepository.findById(999))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> orderService.updateOrderById(999, request)
        );

        verify(productRepository, never()).findById(anyInt());
        verify(orderRepository, never()).save(any(Order.class));
    }

    // 15. updateOrderById khi Product không tồn tại
    @Test
    void updateOrderById_shouldThrowExceptionWhenProductNotFound() {

        CreateOrderItemDTO request = createOrderRequest();

        when(orderRepository.findById(100))
                .thenReturn(Optional.of(order));

        when(productRepository.findById(10))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> orderService.updateOrderById(100, request)
        );

        verify(orderRepository, never()).save(any(Order.class));
    }

    // 16. getUserIdByOrderId thành công
    @Test
    void getUserIdByOrderId_shouldReturnUserId() {

        when(orderRepository.findById(100))
                .thenReturn(Optional.of(order));

        int result = orderService.getUserIdByOrderId(100);

        assertEquals(1, result);

        verify(orderRepository).findById(100);
    }

    // 17. getUserIdByOrderId khi không tìm thấy Order
    @Test
    void getUserIdByOrderId_shouldThrowExceptionWhenNotFound() {

        when(orderRepository.findById(999))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> orderService.getUserIdByOrderId(999)
        );
    }

    @Test
    void createOrder_shouldSetVNPayPaymentMethodAnd15MinuteExpiry() {
        CreateOrderItemDTO request = createOrderRequest();
        request.setPaymentMethod("vnpay");

        setAuthenticatedUser("test@gmail.com");

        when(productRepository.findById(10)).thenReturn(Optional.of(product));
        when(productSizeRepository.deductSizeStock(10, 40, 2)).thenReturn(1);
        when(productRepository.deductProductStock(10, 2)).thenReturn(1);
        when(userRepository.findByEmail("test@gmail.com")).thenReturn(user);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponseDTO result = orderService.createOrder(request);

        assertEquals("VNPAY", result.getPaymentMethod());
        assertNotNull(result.getExpiresAt());
        assertEquals(
                result.getCreatedAt().plus(OrderService.VNPAY_PAYMENT_TIMEOUT_MINUTES, ChronoUnit.MINUTES),
                result.getExpiresAt()
        );
    }

    @Test
    void createOrder_shouldDefaultToCodWithNoExpiry() {
        CreateOrderItemDTO request = createOrderRequest();

        setAuthenticatedUser("test@gmail.com");

        when(productRepository.findById(10)).thenReturn(Optional.of(product));
        when(productSizeRepository.deductSizeStock(10, 40, 2)).thenReturn(1);
        when(productRepository.deductProductStock(10, 2)).thenReturn(1);
        when(userRepository.findByEmail("test@gmail.com")).thenReturn(user);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponseDTO result = orderService.createOrder(request);

        assertEquals("COD", result.getPaymentMethod());
        assertNull(result.getExpiresAt());
    }

    @Test
    void expirePendingVNPayOrder_shouldCancelAndRestoreStockWhenExpired() {
        Instant now = Instant.now();
        order.setPaymentMethod("VNPAY");
        order.setStatus("PENDING");
        order.setExpiresAt(now.minusSeconds(60));

        when(orderRepository.findByIdForUpdate(100)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productSizeRepository.restoreSizeQuantity(10, 40, 2)).thenReturn(1);
        when(productRepository.restoreProductQuantity(10, 2)).thenReturn(1);

        Optional<OrderResponseDTO> result = orderService.expirePendingVNPayOrder(100, now);

        assertTrue(result.isPresent());
        assertEquals("CANCELLED", result.get().getStatus());
        verify(productSizeRepository).restoreSizeQuantity(10, 40, 2);
        verify(productRepository).restoreProductQuantity(10, 2);
    }

    @Test
    void expirePendingVNPayOrder_shouldSkipWhenAlreadyConfirmedByIPN() {
        Instant now = Instant.now();
        order.setPaymentMethod("VNPAY");
        order.setStatus("CONFIRMED");
        order.setExpiresAt(now.minusSeconds(60));

        when(orderRepository.findByIdForUpdate(100)).thenReturn(Optional.of(order));

        Optional<OrderResponseDTO> result = orderService.expirePendingVNPayOrder(100, now);

        assertTrue(result.isEmpty());
        verify(orderRepository, never()).save(any(Order.class));
        verify(productSizeRepository, never()).restoreSizeQuantity(anyInt(), any(), anyInt());
        verify(productRepository, never()).restoreProductQuantity(anyInt(), anyInt());
    }

    @Test
    void expirePendingVNPayOrder_shouldSkipCodOrder() {
        Instant now = Instant.now();
        order.setPaymentMethod("COD");
        order.setStatus("PENDING");
        order.setExpiresAt(null);

        when(orderRepository.findByIdForUpdate(100)).thenReturn(Optional.of(order));

        Optional<OrderResponseDTO> result = orderService.expirePendingVNPayOrder(100, now);

        assertTrue(result.isEmpty());
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void updateOrderStatus_shouldRejectCancelWhenOrderIsShippingOrCompleted() {
        order.setStatus("SHIPPING");
        when(orderRepository.findById(100)).thenReturn(Optional.of(order));

        assertThrows(
                IllegalArgumentException.class,
                () -> orderService.updateOrderStatus(100, "CANCELLED")
        );

        order.setStatus("COMPLETED");
        assertThrows(
                IllegalArgumentException.class,
                () -> orderService.updateOrderStatus(100, "CANCELLED")
        );

        verify(orderRepository, never()).cancelOrderIfNotCancelled(anyInt());
    }

    @Test
    void completeOrderByCustomer_shouldCompleteWhenOwnerAndShipping() {
        order.setStatus("SHIPPING");
        when(orderRepository.findByIdForUpdate(100)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponseDTO result = orderService.completeOrderByCustomer(100, 1);

        assertEquals("COMPLETED", result.getStatus());
        verify(orderRepository).save(order);
    }

    @Test
    void completeOrderByCustomer_shouldRejectWhenNotOwnerOrNotShipping() {
        order.setStatus("SHIPPING");
        when(orderRepository.findByIdForUpdate(100)).thenReturn(Optional.of(order));

        assertThrows(IllegalArgumentException.class, () -> orderService.completeOrderByCustomer(100, 999));

        order.setStatus("PENDING");
        assertThrows(IllegalArgumentException.class, () -> orderService.completeOrderByCustomer(100, 1));
    }

    @Test
    void autoCompleteShippingOrder_shouldCompleteWhenPastCutoff() {
        Instant now = Instant.now();
        order.setStatus("SHIPPING");
        order.setShippedAt(now.minus(6, ChronoUnit.DAYS));

        when(orderRepository.findByIdForUpdate(100)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Optional<OrderResponseDTO> result = orderService.autoCompleteShippingOrder(100, now.minus(5, ChronoUnit.DAYS));

        assertTrue(result.isPresent());
        assertEquals("COMPLETED", result.get().getStatus());
    }
}