package Project.E2E;

import Project.Config.JWTService;
import Project.Config.SecurityConfig;
import Project.Controller.AuthController;
import Project.Controller.BrandController;
import Project.Controller.CartController;
import Project.Controller.CategoryController;
import Project.Controller.CommentController;
import Project.Controller.OrderController;
import Project.Controller.ProductController;
import Project.Controller.RoleController;
import Project.Controller.UserController;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Helper.GlobalExceptionHandler;
import Project.Model.DTO.Request.CartItemRequestDTO;
import Project.Model.DTO.Request.CreateOrderItemDTO;
import Project.Model.DTO.Request.LoginRequestDTO;
import Project.Model.DTO.Request.OrderItemRequestDTO;
import Project.Model.DTO.Request.ProductRequestDTO;
import Project.Model.DTO.Request.ProductSizeRequestDTO;
import Project.Model.DTO.Request.UserRequestDTO;
import Project.Model.Entity.Brand;
import Project.Model.Entity.Cart;
import Project.Model.Entity.CartItem;
import Project.Model.Entity.Category;
import Project.Model.Entity.Comment;
import Project.Model.Entity.Order;
import Project.Model.Entity.Product;
import Project.Model.Entity.RefreshToken;
import Project.Model.Entity.Role;
import Project.Model.Entity.User;
import Project.Repository.BrandRepository;
import Project.Repository.CartItemRepository;
import Project.Repository.CartRepository;
import Project.Repository.CategoryRepository;
import Project.Repository.CommentRepository;
import Project.Repository.OrderRepository;
import Project.Repository.ProductRepository;
import Project.Repository.ProductSizeRepository;
import Project.Repository.RefreshTokenRepository;
import Project.Repository.RoleRepository;
import Project.Repository.UserRepository;
import Project.Service.BrandService;
import Project.Service.CartService;
import Project.Service.CategoryService;
import Project.Service.CommentService;
import Project.Service.GoogleAuthService;
import Project.Service.MarketComparisonService;
import Project.Service.OrderService;
import Project.Service.PasswordResetService;
import Project.Service.ProductService;
import Project.Service.RefreshTokenService;
import Project.Service.RoleService;
import Project.Service.UserService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = {
                AuthController.class,
                UserController.class,
                RoleController.class,
                BrandController.class,
                CategoryController.class,
                ProductController.class,
                CartController.class,
                OrderController.class,
                CommentController.class
        },
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class
)
@Import({
        SecurityConfig.class,
        CustomAccessDeniedHandler.class,
        CustomAuthenticationEntryPoint.class,
        GlobalExceptionHandler.class,
        JWTService.class,
        UserService.class,
        RefreshTokenService.class,
        RoleService.class,
        BrandService.class,
        CategoryService.class,
        ProductService.class,
        CartService.class,
        OrderService.class,
        CommentService.class
})
@EnableWebSecurity
@TestPropertySource(properties = {
        "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
        "project.jwt.access-token-validity-in-seconds=3600",
        "project.jwt.refresh-token-validity-in-seconds=7200"
})
class E2EShoppingAndAdminFlowTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private RoleRepository roleRepository;
    @MockitoBean
    private RefreshTokenRepository refreshTokenRepository;
    @MockitoBean
    private BrandRepository brandRepository;
    @MockitoBean
    private CategoryRepository categoryRepository;
    @MockitoBean
    private ProductRepository productRepository;
    @MockitoBean
    private ProductSizeRepository productSizeRepository;
    @MockitoBean
    private CartRepository cartRepository;
    @MockitoBean
    private CartItemRepository cartItemRepository;
    @MockitoBean
    private OrderRepository orderRepository;
    @MockitoBean
    private CommentRepository commentRepository;
    @MockitoBean
    private GoogleAuthService googleAuthService;
    @MockitoBean
    private PasswordResetService passwordResetService;
    @MockitoBean
    private MarketComparisonService marketComparisonService;
    @MockitoBean
    private SimpMessagingTemplate messagingTemplate;

    private Map<Integer, User> usersById;
    private Map<String, User> usersByEmail;
    private Map<Integer, Role> rolesById;
    private Map<String, Role> rolesByName;
    private Map<Integer, Brand> brandsById;
    private Map<Integer, Category> categoriesById;
    private Map<Integer, Product> productsById;
    private Map<Integer, Order> ordersById;
    private Map<Integer, Comment> commentsById;
    private Map<Integer, RefreshToken> refreshTokensById;
    private Map<String, RefreshToken> refreshTokensByValue;
    private AtomicInteger idSeq;

    @BeforeEach
    void initStore() {
        usersById = new ConcurrentHashMap<>();
        usersByEmail = new ConcurrentHashMap<>();
        rolesById = new ConcurrentHashMap<>();
        rolesByName = new ConcurrentHashMap<>();
        brandsById = new ConcurrentHashMap<>();
        categoriesById = new ConcurrentHashMap<>();
        productsById = new ConcurrentHashMap<>();
        ordersById = new ConcurrentHashMap<>();
        commentsById = new ConcurrentHashMap<>();
        refreshTokensById = new ConcurrentHashMap<>();
        refreshTokensByValue = new ConcurrentHashMap<>();
        idSeq = new AtomicInteger(100);

        Role adminRole = new Role(1, "ADMIN", "Administrator", null);
        Role userRole = new Role(2, "USER", "Customer", null);
        rolesById.put(1, adminRole);
        rolesById.put(2, userRole);
        rolesByName.put("ADMIN", adminRole);
        rolesByName.put("USER", userRole);

        when(roleRepository.findByName(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(rolesByName.get(inv.<String>getArgument(0))));
        when(roleRepository.findAll()).thenAnswer(inv -> new ArrayList<>(rolesById.values()));

        when(userRepository.existsByEmail(anyString()))
                .thenAnswer(inv -> usersByEmail.containsKey(inv.<String>getArgument(0)));
        when(userRepository.findByEmail(anyString()))
                .thenAnswer(inv -> usersByEmail.get(inv.<String>getArgument(0)));
        when(userRepository.findById(anyInt()))
                .thenAnswer(inv -> Optional.ofNullable(usersById.get(inv.<Integer>getArgument(0))));
        when(userRepository.findAll(any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(new ArrayList<>(usersById.values())));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null || u.getId() == 0) u.setId(idSeq.incrementAndGet());
            if (u.getCart() != null && u.getCart().getId() == null) {
                u.getCart().setId(idSeq.incrementAndGet());
            }
            usersById.put(u.getId(), u);
            usersByEmail.put(u.getEmail(), u);
            return u;
        });

        when(brandRepository.existsByName(anyString())).thenAnswer(inv ->
                brandsById.values().stream().anyMatch(b -> b.getName().equals(inv.getArgument(0))));
        when(brandRepository.save(any(Brand.class))).thenAnswer(inv -> {
            Brand b = inv.getArgument(0);
            if (b.getId() == null) b.setId(idSeq.incrementAndGet());
            brandsById.put(b.getId(), b);
            return b;
        });
        when(brandRepository.findById(anyInt()))
                .thenAnswer(inv -> Optional.ofNullable(brandsById.get(inv.<Integer>getArgument(0))));
        when(brandRepository.findAll()).thenAnswer(inv -> new ArrayList<>(brandsById.values()));

        when(categoryRepository.existsByName(anyString())).thenAnswer(inv ->
                categoriesById.values().stream().anyMatch(c -> c.getName().equals(inv.getArgument(0))));
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> {
            Category c = inv.getArgument(0);
            if (c.getId() == null) c.setId(idSeq.incrementAndGet());
            categoriesById.put(c.getId(), c);
            return c;
        });
        when(categoryRepository.findById(anyInt()))
                .thenAnswer(inv -> Optional.ofNullable(categoriesById.get(inv.<Integer>getArgument(0))));
        when(categoryRepository.findAll()).thenAnswer(inv -> new ArrayList<>(categoriesById.values()));

        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            if (p.getId() == null) p.setId(idSeq.incrementAndGet());
            if (p.getSizes() != null) {
                p.getSizes().forEach(s -> {
                    if (s.getId() == null) s.setId(idSeq.incrementAndGet());
                });
            }
            productsById.put(p.getId(), p);
            return p;
        });
        when(productRepository.findById(anyInt()))
                .thenAnswer(inv -> Optional.ofNullable(productsById.get(inv.<Integer>getArgument(0))));
        when(productSizeRepository.deductSizeStock(anyInt(), anyInt(), anyInt())).thenAnswer(inv -> {
            Product p = productsById.get(inv.<Integer>getArgument(0));
            int size = inv.getArgument(1);
            int qty = inv.getArgument(2);
            if (p == null || p.getSizes() == null) return 0;
            return p.getSizes().stream()
                    .filter(s -> s.getSize().equals(size) && s.getQuantity() != null && s.getQuantity() >= qty)
                    .findFirst()
                    .map(s -> {
                        s.setQuantity(s.getQuantity() - qty);
                        return 1;
                    })
                    .orElse(0);
        });
        when(productRepository.deductProductStock(anyInt(), anyInt())).thenAnswer(inv -> {
            Product p = productsById.get(inv.<Integer>getArgument(0));
            int qty = inv.getArgument(1);
            if (p != null && p.getQuantity() >= qty) {
                p.setQuantity(p.getQuantity() - qty);
                return 1;
            }
            return 0;
        });
        when(productSizeRepository.restoreSizeQuantity(anyInt(), any(), anyInt())).thenAnswer(inv -> {
            Product p = productsById.get(inv.<Integer>getArgument(0));
            Integer size = inv.getArgument(1);
            int qty = inv.getArgument(2);
            if (p == null || p.getSizes() == null) return 0;
            return p.getSizes().stream()
                    .filter(s -> s.getSize().equals(size))
                    .findFirst()
                    .map(s -> {
                        s.setQuantity(s.getQuantity() + qty);
                        return 1;
                    })
                    .orElse(0);
        });
        when(productRepository.restoreProductQuantity(anyInt(), anyInt())).thenAnswer(inv -> {
            Product p = productsById.get(inv.<Integer>getArgument(0));
            int qty = inv.getArgument(1);
            if (p != null) {
                p.setQuantity(p.getQuantity() + qty);
                return 1;
            }
            return 0;
        });
        when(productRepository.findAll(any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(new ArrayList<>(productsById.values())));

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
        when(orderRepository.searchOrdersOfUser(anyInt())).thenAnswer(inv -> {
            int uid = inv.getArgument(0);
            return ordersById.values().stream()
                    .filter(o -> o.getUser() != null && o.getUser().getId() == uid)
                    .toList();
        });

        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            if (c.getId() == null) c.setId(idSeq.incrementAndGet());
            commentsById.put(c.getId(), c);
            return c;
        });
        when(commentRepository.searchCommentOfProduct(anyInt())).thenAnswer(inv -> {
            int pid = inv.getArgument(0);
            return commentsById.values().stream()
                    .filter(c -> c.getProduct() != null && pid == c.getProduct().getId())
                    .toList();
        });

        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> {
            RefreshToken rt = inv.getArgument(0);
            if (rt.getId() == null) rt.setId(idSeq.incrementAndGet());
            refreshTokensById.put(rt.getId(), rt);
            refreshTokensByValue.put(rt.getToken(), rt);
            return rt;
        });
        when(refreshTokenRepository.findByToken(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(refreshTokensByValue.get(inv.<String>getArgument(0))));
        doAnswer(inv -> {
            int id = inv.getArgument(0);
            RefreshToken removed = refreshTokensById.remove(id);
            if (removed != null) refreshTokensByValue.remove(removed.getToken());
            return null;
        }).when(refreshTokenRepository).deleteById(anyInt());
    }

    @Test
    void fullEndToEndAdminCatalogSetupAndCustomerPurchaseJourney() throws Exception {
        // --- Step 1: Admin registers & logs in ---
        UserRequestDTO adminReg = new UserRequestDTO(
                "Admin", "daotrongvinha1k63tp@gmail.com", "Admin@1234", "0901112222", "Hanoi");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminReg)))
                .andExpect(status().isCreated());

        MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequestDTO("daotrongvinha1k63tp@gmail.com", "Admin@1234"))))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();

        // --- Step 2: Admin creates Brand, Category, and Product ---
        MvcResult brandRes = mockMvc.perform(post("/api/v1/brands")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nike\",\"description\":\"Skate & Sport\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        int brandId = objectMapper.readTree(brandRes.getResponse().getContentAsString())
                .get("data").get("id").asInt();

        MvcResult categoryRes = mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"SkateShoe\",\"description\":\"Skateboarding shoes\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        int categoryId = objectMapper.readTree(categoryRes.getResponse().getContentAsString())
                .get("data").get("id").asInt();

        ProductRequestDTO productReq = new ProductRequestDTO(
                "Nike SB Dunk Low",
                "Pro skate shoe",
                2000000,
                5,
                brandId,
                categoryId,
                "https://example.com/dunk.jpg",
                null,
                List.of(new ProductSizeRequestDTO(40, 5))
        );
        MvcResult productRes = mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Nike SB Dunk Low"))
                .andReturn();
        int productId = objectMapper.readTree(productRes.getResponse().getContentAsString())
                .get("data").get("id").asInt();

        // --- Step 3: Customer registers & logs in ---
        UserRequestDTO customerReg = new UserRequestDTO(
                "Khach Hang", "buyer@gmail.com", "Buyer@1234", "0988888888", "HCM");
        MvcResult customerRegRes = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(customerReg)))
                .andExpect(status().isCreated())
                .andReturn();
        int customerId = objectMapper.readTree(customerRegRes.getResponse().getContentAsString())
                .get("data").get("id").asInt();

        MvcResult customerLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequestDTO("buyer@gmail.com", "Buyer@1234"))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode customerAuthData = objectMapper.readTree(customerLogin.getResponse().getContentAsString()).get("data");
        String customerToken = customerAuthData.get("accessToken").asText();
        String customerRefresh = customerAuthData.get("refreshToken").asText();

        // Customer is blocked (403) from Admin routes
        mockMvc.perform(delete("/api/v1/products/" + productId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // --- Step 4: Public catalog browsing & Customer cart -> checkout -> review -> cancel -> logout ---
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(productId));

        CartItemRequestDTO addCart = CartItemRequestDTO.builder()
                .productId(productId)
                .size(40)
                .quantity(2)
                .build();
        MvcResult cartRes = mockMvc.perform(post("/api/v1/users/" + customerId + "/cart/items")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addCart)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].quantity").value(2))
                .andReturn();
        int cartItemId = objectMapper.readTree(cartRes.getResponse().getContentAsString())
                .get("data").get("items").get(0).get("id").asInt();

        mockMvc.perform(put("/api/v1/users/" + customerId + "/cart/items/" + cartItemId)
                        .header("Authorization", "Bearer " + customerToken)
                        .param("newQuantity", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].quantity").value(3));

        CreateOrderItemDTO orderReq = CreateOrderItemDTO.builder()
                .items(List.of(OrderItemRequestDTO.builder().product_Id(productId).size(40).quantity(3).build()))
                .build();
        MvcResult orderRes = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalPrice").value(6000000))
                .andReturn();
        int orderId = objectMapper.readTree(orderRes.getResponse().getContentAsString())
                .get("data").get("id").asInt();

        // Verify stock decreased from 5 -> 2
        mockMvc.perform(get("/api/v1/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(2));

        // Customer checks their orders & leaves a product review
        mockMvc.perform(get("/api/v1/my-orders")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(orderId));

        String commentPayload = "{\"content\":\"Đi rất êm chân\",\"rating\":5,\"user\":{\"id\":"
                + customerId + "},\"product\":{\"id\":" + productId + "}}";
        mockMvc.perform(post("/api/v1/comments")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(commentPayload))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/products/" + productId + "/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].content").value("Đi rất êm chân"));

        // Customer cancels order -> stock restored back to 5
        mockMvc.perform(patch("/api/v1/orders/" + orderId)
                        .header("Authorization", "Bearer " + customerToken)
                        .param("status", "CANCELLED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        mockMvc.perform(get("/api/v1/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(5));

        // Customer logs out -> refresh token invalidated
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + customerToken)
                        .cookie(new Cookie("refreshToken", customerRefresh)))
                .andExpect(status().isOk());

        assertFalse(refreshTokensByValue.containsKey(customerRefresh));
    }
}
