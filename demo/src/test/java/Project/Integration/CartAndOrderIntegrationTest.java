package Project.Integration;

import Project.Config.JWTService;
import Project.Config.SecurityConfig;
import Project.Controller.CartController;
import Project.Controller.OrderController;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Helper.GlobalExceptionHandler;
import Project.Model.DTO.OrderWebSocketEvent;
import Project.Model.DTO.Request.CartItemRequestDTO;
import Project.Model.DTO.Request.CreateOrderItemDTO;
import Project.Model.DTO.Request.OrderItemRequestDTO;
import Project.Model.Entity.Brand;
import Project.Model.Entity.Cart;
import Project.Model.Entity.CartItem;
import Project.Model.Entity.Category;
import Project.Model.Entity.Order;
import Project.Model.Entity.Product;
import Project.Model.Entity.ProductSize;
import Project.Model.Entity.Role;
import Project.Model.Entity.User;
import Project.Repository.CartItemRepository;
import Project.Repository.CartRepository;
import Project.Repository.OrderRepository;
import Project.Repository.ProductRepository;
import Project.Repository.ProductSizeRepository;
import Project.Repository.RefreshTokenRepository;
import Project.Repository.UserRepository;
import Project.Service.CartService;
import Project.Service.OrderService;
import Project.Service.RefreshTokenService;
import Project.Service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = {CartController.class, OrderController.class},
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class
)
@Import({
        SecurityConfig.class,
        CustomAccessDeniedHandler.class,
        CustomAuthenticationEntryPoint.class,
        GlobalExceptionHandler.class,
        JWTService.class,
        CartService.class,
        OrderService.class,
        RefreshTokenService.class
})
@EnableWebSecurity
@TestPropertySource(properties = {
        "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
        "project.jwt.access-token-validity-in-seconds=3600",
        "project.jwt.refresh-token-validity-in-seconds=3600"
})
class CartAndOrderIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private CartRepository cartRepository;
    @MockitoBean
    private CartItemRepository cartItemRepository;
    @MockitoBean
    private OrderRepository orderRepository;
    @MockitoBean
    private ProductRepository productRepository;
    @MockitoBean
    private ProductSizeRepository productSizeRepository;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private RefreshTokenRepository refreshTokenRepository;
    @MockitoBean
    private SimpMessagingTemplate messagingTemplate;

    private User customer;
    private Product product;
    private ProductSize size40;
    private Map<Integer, Order> ordersById;
    private AtomicInteger idSeq;

    @BeforeEach
    void setUp() {
        ordersById = new ConcurrentHashMap<>();
        idSeq = new AtomicInteger(100);

        Role userRole = new Role(2, "USER", "User", null);
        Cart cart = new Cart();
        cart.setId(50);
        cart.setItems(new ArrayList<>());

        customer = new User();
        customer.setId(1);
        customer.setName("Customer");
        customer.setEmail("customer@gmail.com");
        customer.setRole(userRole);
        customer.setCart(cart);
        cart.setUser(customer);

        Brand brand = new Brand(1, "Nike", "Nike", null);
        Category category = new Category(1, "Sneaker", "Sneaker", null);

        product = new Product();
        product.setId(10);
        product.setName("Nike SB Dunk");
        product.setDescription("Skate shoe");
        product.setPrice(2000000);
        product.setQuantity(5);
        product.setImage("img.jpg");
        product.setBrand(brand);
        product.setCategory(category);

        size40 = new ProductSize();
        size40.setId(1);
        size40.setSize(40);
        size40.setQuantity(5);
        size40.setProduct(product);
        product.setSizes(new ArrayList<>(List.of(size40)));

        when(userRepository.findById(1)).thenReturn(Optional.of(customer));
        when(userRepository.findByEmail("customer@gmail.com")).thenReturn(customer);
        when(productRepository.findById(10)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productSizeRepository.deductSizeStock(anyInt(), anyInt(), anyInt())).thenAnswer(inv -> {
            int pid = inv.getArgument(0);
            int size = inv.getArgument(1);
            int qty = inv.getArgument(2);
            if (product.getId() != pid) return 0;
            return product.getSizes().stream()
                    .filter(s -> s.getSize().equals(size) && s.getQuantity() != null && s.getQuantity() >= qty)
                    .findFirst()
                    .map(s -> {
                        s.setQuantity(s.getQuantity() - qty);
                        return 1;
                    })
                    .orElse(0);
        });
        when(productRepository.deductProductStock(anyInt(), anyInt())).thenAnswer(inv -> {
            int pid = inv.getArgument(0);
            int qty = inv.getArgument(1);
            if (product.getId() == pid && product.getQuantity() >= qty) {
                product.setQuantity(product.getQuantity() - qty);
                return 1;
            }
            return 0;
        });
        when(productSizeRepository.restoreSizeQuantity(anyInt(), any(), anyInt())).thenAnswer(inv -> {
            int pid = inv.getArgument(0);
            Integer size = inv.getArgument(1);
            int qty = inv.getArgument(2);
            if (product.getId() != pid) return 0;
            return product.getSizes().stream()
                    .filter(s -> s.getSize().equals(size))
                    .findFirst()
                    .map(s -> {
                        s.setQuantity(s.getQuantity() + qty);
                        return 1;
                    })
                    .orElse(0);
        });
        when(productRepository.restoreProductQuantity(anyInt(), anyInt())).thenAnswer(inv -> {
            int pid = inv.getArgument(0);
            int qty = inv.getArgument(1);
            if (product.getId() == pid) {
                product.setQuantity(product.getQuantity() + qty);
                return 1;
            }
            return 0;
        });

        when(cartItemRepository.save(any(CartItem.class))).thenAnswer(inv -> {
            CartItem item = inv.getArgument(0);
            if (item.getId() == null) item.setId(idSeq.incrementAndGet());
            return item;
        });
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            if (o.getId() == 0) o.setId(idSeq.incrementAndGet());
            ordersById.put(o.getId(), o);
            return o;
        });
        when(orderRepository.findById(anyInt()))
                .thenAnswer(inv -> Optional.ofNullable(ordersById.get(inv.<Integer>getArgument(0))));
        when(orderRepository.cancelOrderIfNotCancelled(anyInt())).thenAnswer(inv -> {
            Order o = ordersById.get(inv.<Integer>getArgument(0));
            if (o != null && !"CANCELLED".equals(o.getStatus())) {
                o.setStatus("CANCELLED");
                return 1;
            }
            return 0;
        });
        when(orderRepository.searchOrdersOfUser(1))
                .thenAnswer(inv -> new ArrayList<>(ordersById.values()));
    }

    private String customerJwt() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .subject("customer@gmail.com")
                .claim("id", 1)
                .claim("scope", "ROLE_USER")
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void cartAddMergeCheckoutAndCancel_shouldManageInventoryCorrectly() throws Exception {
        String token = customerJwt();

        // 1. Add 2 items of size 40
        CartItemRequestDTO addFirst = CartItemRequestDTO.builder().productId(10).size(40).quantity(2).build();
        mockMvc.perform(post("/api/v1/users/1/cart/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addFirst)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].quantity").value(2));

        // 2. Add 1 more of same product + size -> merges to 3
        CartItemRequestDTO addMore = CartItemRequestDTO.builder().productId(10).size(40).quantity(1).build();
        MvcResult cartRes = mockMvc.perform(post("/api/v1/users/1/cart/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addMore)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].quantity").value(3))
                .andExpect(jsonPath("$.data.items[0].price").value(6000000))
                .andReturn();

        int cartItemId = objectMapper.readTree(cartRes.getResponse().getContentAsString())
                .get("data").get("items").get(0).get("id").asInt();

        // 3. Updating beyond stock returns 400
        mockMvc.perform(put("/api/v1/users/1/cart/items/" + cartItemId)
                        .header("Authorization", "Bearer " + token)
                        .param("newQuantity", "10"))
                .andExpect(status().isBadRequest());

        // 4. Create order for 3 items -> stock drops from 5 to 2
        CreateOrderItemDTO orderReq = CreateOrderItemDTO.builder()
                .items(List.of(OrderItemRequestDTO.builder().product_Id(10).size(40).quantity(3).build()))
                .build();

        MvcResult orderRes = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalPrice").value(6000000))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();

        int orderId = objectMapper.readTree(orderRes.getResponse().getContentAsString())
                .get("data").get("id").asInt();

        assertEquals(2, size40.getQuantity());
        assertEquals(2, product.getQuantity());

        // 5. Cancel order -> stock restored to 5 and WebSocket event dispatched
        mockMvc.perform(patch("/api/v1/orders/" + orderId)
                        .header("Authorization", "Bearer " + token)
                        .param("status", "CANCELLED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        assertEquals(5, size40.getQuantity());
        assertEquals(5, product.getQuantity());
        verify(messagingTemplate).convertAndSend(eq("/topic/orders/user/1"), any(OrderWebSocketEvent.class));
    }
}
