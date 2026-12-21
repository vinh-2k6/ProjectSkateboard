package Project.Service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import Project.Model.DTO.Request.CartItemRequestDTO;
import Project.Model.DTO.Response.CartResponseDTO;
import Project.Model.DTO.Response.OrderResponseDTO;
import Project.Model.Entity.Brand;
import Project.Model.Entity.Cart;
import Project.Model.Entity.CartItem;
import Project.Model.Entity.Category;
import Project.Model.Entity.Order;
import Project.Model.Entity.OrderItem;
import Project.Model.Entity.Product;
import Project.Model.Entity.ProductSize;
import Project.Model.Entity.User;
import Project.Repository.CartItemRepository;
import Project.Repository.CartRepository;
import Project.Repository.OrderRepository;
import Project.Repository.ProductRepository;
import Project.Repository.ProductSizeRepository;
import Project.Repository.UserRepository;

/**
 * Kiểm thử theo kỹ thuật chuẩn:
 * 1. Boundary Value Analysis (min-1, min, max, max+1) cho tồn kho giỏ hàng và mốc hết hạn VNPay 15 phút.
 * 2. Equivalence Partitioning & Decision Table cho hết hạn đơn VNPay và chuyển trạng thái đơn hàng.
 */
@ExtendWith(MockitoExtension.class)
class OrderAndCartBoundaryDecisionTest {

    @Mock private CartRepository cartRepository;
    @Mock private CartItemRepository cartItemRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProductRepository productRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private ProductSizeRepository productSizeRepository;

    private CartService cartService;
    private OrderService orderService;

    private User user;
    private Cart cart;
    private Product product;
    private ProductSize size40;

    @BeforeEach
    void setUp() {
        cartService = new CartService(cartRepository, cartItemRepository, userRepository, productRepository);
        orderService = new OrderService(orderRepository, userRepository, productRepository, productSizeRepository);

        Brand brand = new Brand();
        brand.setId(1);
        brand.setName("Vans");

        Category category = new Category();
        category.setId(2);
        category.setName("Skate");

        product = new Product();
        product.setId(10);
        product.setName("Vans Old Skool");
        product.setPrice(1500000);
        product.setQuantity(10);
        product.setBrand(brand);
        product.setCategory(category);

        size40 = new ProductSize();
        size40.setId(1);
        size40.setSize(40);
        size40.setQuantity(5); // Tồn kho size 40: [1..5]
        size40.setProduct(product);
        product.setSizes(new ArrayList<>(List.of(size40)));

        cart = new Cart();
        cart.setId(100);
        cart.setItems(new ArrayList<>());

        user = new User();
        user.setId(1);
        user.setEmail("buyer@example.com");
        user.setCart(cart);
        cart.setUser(user);
    }

    // ==================== BVA: Cart quantity (valid range [1..5]) ====================

    @ParameterizedTest(name = "BVA invalid addCartItem quantity={0} (min-1 / max+1 / negative)")
    @ValueSource(ints = {-1, 0, 6})
    @DisplayName("BVA: Thêm giỏ hàng từ chối giá trị ngoài biên tồn kho size [1..5]")
    void addCartItem_boundaryInvalidQuantities(int qty) {
        CartItemRequestDTO req = CartItemRequestDTO.builder()
                .productId(10).size(40).quantity(qty).build();
        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(productRepository.findById(10)).thenReturn(Optional.of(product));

        assertThrows(IllegalArgumentException.class, () -> cartService.AddACartitemToCart(req, 1));
        verify(cartItemRepository, never()).save(any());
    }

    @ParameterizedTest(name = "BVA valid addCartItem quantity={0} (min=1, max=5)")
    @ValueSource(ints = {1, 5})
    @DisplayName("BVA: Thêm giỏ hàng chấp nhận đúng biên min=1 và max=5")
    void addCartItem_boundaryValidQuantities(int qty) {
        CartItemRequestDTO req = CartItemRequestDTO.builder()
                .productId(10).size(40).quantity(qty).build();
        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(productRepository.findById(10)).thenReturn(Optional.of(product));
        when(cartItemRepository.save(any(CartItem.class))).thenAnswer(inv -> {
            CartItem item = inv.getArgument(0);
            item.setId(77);
            return item;
        });
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        CartResponseDTO res = cartService.AddACartitemToCart(req, 1);

        assertEquals(qty, res.getItems().get(0).getQuantity());
        assertEquals(1500000 * qty, res.getItems().get(0).getPrice());
    }

    @Test
    @DisplayName("BVA: Cộng dồn giỏ hàng đúng biên max=5 thành công, max+1=6 bị từ chối")
    void addCartItem_mergeBoundaryExactMaxAndOverflow() {
        CartItem existing = new CartItem();
        existing.setId(50);
        existing.setProduct(product);
        existing.setSize(40);
        existing.setQuantity(2);
        existing.setPrice(3000000);
        existing.setCart(cart);
        cart.getItems().add(existing);

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(productRepository.findById(10)).thenReturn(Optional.of(product));

        // max+1 = 2 + 4 = 6 -> reject
        CartItemRequestDTO overflow = CartItemRequestDTO.builder()
                .productId(10).size(40).quantity(4).build();
        assertThrows(IllegalArgumentException.class, () -> cartService.AddACartitemToCart(overflow, 1));

        // max = 2 + 3 = 5 -> accept
        when(cartItemRepository.save(any(CartItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));
        CartItemRequestDTO exactMax = CartItemRequestDTO.builder()
                .productId(10).size(40).quantity(3).build();
        CartResponseDTO res = cartService.AddACartitemToCart(exactMax, 1);
        assertEquals(5, res.getItems().get(0).getQuantity());
    }

    @ParameterizedTest(name = "BVA updateCartItemQuantity={0} -> invalid")
    @ValueSource(ints = {-1, 0})
    @DisplayName("BVA: Cập nhật số lượng giỏ hàng <= 0 bị từ chối")
    void updateCartItemQuantity_nonPositiveRejected(int qty) {
        assertThrows(IllegalArgumentException.class, () -> cartService.updateCartItemQuantity(1, 50, qty));
    }

    // ==================== BVA: VNPay 15-minute expiration boundary ====================

    @ParameterizedTest(name = "BVA expiresAt offset={0}s relative to cutoff -> expectedExpired={1}")
    @CsvSource({
        "-1, true",   // quá hạn 1 giây -> hủy & hoàn kho
        "0,  true",   // đúng biên 15 phút (expiresAt == cutoff) -> hủy & hoàn kho
        "1,  false"   // còn 1 giây (expiresAt > cutoff) -> chưa hủy
    })
    @DisplayName("BVA: Kiểm tra biên hết hạn đơn VNPay (cutoff -1s, 0s, +1s)")
    void expirePendingVNPayOrder_timeBoundary(long offsetSeconds, boolean expectedExpired) {
        Instant cutoff = Instant.parse("2026-12-21T10:15:00Z");
        Order order = createOrder("PENDING", "VNPAY", cutoff.plusSeconds(offsetSeconds));

        when(orderRepository.findByIdForUpdate(200)).thenReturn(Optional.of(order));
        if (expectedExpired) {
            when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
            when(productSizeRepository.restoreSizeQuantity(10, 40, 2)).thenReturn(1);
            when(productRepository.restoreProductQuantity(10, 2)).thenReturn(1);
        }

        Optional<OrderResponseDTO> result = orderService.expirePendingVNPayOrder(200, cutoff);

        assertEquals(expectedExpired, result.isPresent());
        if (expectedExpired) {
            assertEquals("CANCELLED", result.get().getStatus());
            verify(productSizeRepository).restoreSizeQuantity(10, 40, 2);
            verify(productRepository).restoreProductQuantity(10, 2);
        } else {
            verify(orderRepository, never()).save(any());
            verify(productRepository, never()).restoreProductQuantity(anyInt(), anyInt());
        }
    }

    // ==================== Decision Table: expirePendingVNPayOrder ====================

    @ParameterizedTest(name = "Decision Table: status={0}, method={1}, hasExpiry={2} -> expired={3}")
    @CsvSource({
        "PENDING,   VNPAY, true,  true",   // R1: đủ cả 3 điều kiện -> hết hạn
        "PENDING,   VNPAY, false, false",  // R2: expiresAt null -> bỏ qua
        "PENDING,   COD,   true,  false",  // R3: COD -> bỏ qua
        "CONFIRMED, VNPAY, true,  false",  // R4: đã xác nhận -> bỏ qua
        "SHIPPING,  VNPAY, true,  false",  // R5: đang giao -> bỏ qua
        "CANCELLED, VNPAY, true,  false"   // R6: đã hủy -> bỏ qua
    })
    @DisplayName("Decision Table: Điều kiện hủy đơn VNPay hết hạn (status x paymentMethod x expiresAt)")
    void expirePendingVNPayOrder_decisionTable(String status, String method, boolean hasExpiry, boolean expected) {
        Instant cutoff = Instant.parse("2026-12-21T10:15:00Z");
        Instant expiresAt = hasExpiry ? cutoff.minus(1, ChronoUnit.MINUTES) : null;
        Order order = createOrder(status, method, expiresAt);

        when(orderRepository.findByIdForUpdate(200)).thenReturn(Optional.of(order));
        if (expected) {
            when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
            when(productSizeRepository.restoreSizeQuantity(10, 40, 2)).thenReturn(1);
            when(productRepository.restoreProductQuantity(10, 2)).thenReturn(1);
        }

        Optional<OrderResponseDTO> res = orderService.expirePendingVNPayOrder(200, cutoff);
        assertEquals(expected, res.isPresent());
    }

    // ==================== Decision Table: updateOrderStatus invalid transitions ====================

    @ParameterizedTest(name = "Decision Table: {0} -> {1} phải bị chặn")
    @CsvSource({
        "SHIPPING,  CANCELLED",
        "COMPLETED, CANCELLED",
        "CANCELLED, SHIPPING",
        "COMPLETED, SHIPPING"
    })
    @DisplayName("Decision Table: Chặn các chuyển trạng thái đơn hàng không hợp lệ")
    void updateOrderStatus_invalidTransitionsBlocked(String fromStatus, String toStatus) {
        Order order = createOrder(fromStatus, "COD", null);
        when(orderRepository.findById(200)).thenReturn(Optional.of(order));

        assertThrows(IllegalArgumentException.class, () -> orderService.updateOrderStatus(200, toStatus));
    }

    private Order createOrder(String status, String paymentMethod, Instant expiresAt) {
        Order order = new Order();
        order.setId(200);
        order.setUser(user);
        order.setStatus(status);
        order.setPaymentMethod(paymentMethod);
        order.setCreatedAt(Instant.parse("2026-12-21T10:00:00Z"));
        order.setExpiresAt(expiresAt);
        order.setTotalPrice(3000000);

        OrderItem item = new OrderItem();
        item.setId(1);
        item.setProduct(product);
        item.setSize(40);
        item.setQuantity(2);
        item.setPrice(1500000);
        item.setOrder(order);
        order.setOrderItems(new ArrayList<>(List.of(item)));
        return order;
    }
}
