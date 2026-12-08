package Project.Config;

import Project.Controller.BrandController;
import Project.Controller.CartController;
import Project.Controller.CategoryController;
import Project.Controller.ChatController;
import Project.Controller.CommentController;
import Project.Controller.OrderController;
import Project.Controller.ProductController;
import Project.Controller.RoleController;
import Project.Controller.UserController;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Model.DTO.Request.ProductRequestDTO;
import Project.Model.DTO.Response.BrandDTO;
import Project.Model.DTO.Response.CartResponseDTO;
import Project.Model.DTO.Response.CategoryDTO;
import Project.Model.DTO.Response.CommentResponseDTO;
import Project.Model.DTO.Response.ProductResponseDTO;
import Project.Model.DTO.Response.RoleResponseDTO;
import Project.Model.DTO.Response.UserResponseDTO;
import Project.Model.Entity.Brand;
import Project.Model.Entity.Category;
import Project.Model.Entity.Comment;
import Project.Model.Entity.Role;
import Project.Service.BrandService;
import Project.Service.CartService;
import Project.Service.CategoryService;
import Project.Service.ChatService;
import Project.Service.CommentService;
import Project.Service.MarketComparisonService;
import Project.Service.OrderService;
import Project.Service.ProductService;
import Project.Service.RoleService;
import Project.Service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = {
                ProductController.class,
                BrandController.class,
                CategoryController.class,
                RoleController.class,
                UserController.class,
                CartController.class,
                OrderController.class,
                CommentController.class,
                ChatController.class
        },
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class
)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class})
@EnableWebSecurity
@TestPropertySource(properties = {
        "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
        "project.jwt.access-token-validity-in-seconds=3600",
        "project.jwt.refresh-token-validity-in-seconds=3600"
})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private ProductService productService;
    @MockitoBean
    private MarketComparisonService marketComparisonService;
    @MockitoBean
    private BrandService brandService;
    @MockitoBean
    private CategoryService categoryService;
    @MockitoBean
    private RoleService roleService;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private CartService cartService;
    @MockitoBean
    private OrderService orderService;
    @MockitoBean
    private CommentService commentService;
    @MockitoBean
    private ChatService chatService;
    @MockitoBean
    private SimpMessagingTemplate messagingTemplate;

    private String generateToken(String roleName) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .subject("test@gmail.com")
                .claim("id", 1)
                .claim("scope", "ROLE_" + roleName)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private ProductRequestDTO validProductRequest() {
        ProductRequestDTO dto = new ProductRequestDTO();
        dto.setName("Board");
        dto.setDescription("Skateboard deck");
        dto.setPrice(100000);
        dto.setQuantity(10);
        dto.setBrandId(1);
        dto.setCategoryId(1);
        dto.setImage("https://example.com/img.png");
        return dto;
    }

    @Test
    void publicGetEndpoints_shouldBeAccessibleWithoutAuth() throws Exception {
        when(productService.fetchProducts(any(Pageable.class))).thenReturn(Page.empty());
        when(productService.fetchProductById(1)).thenReturn(new ProductResponseDTO());
        when(commentService.fetchComments(1)).thenReturn(List.of());
        when(brandService.fetchBrands()).thenReturn(List.of());
        when(categoryService.fetchCategories()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/products")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/products/1")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/products/1/comments")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/brands")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/categories")).andExpect(status().isOk());
    }

    @Test
    void protectedEndpoints_shouldReturn401WithoutToken() throws Exception {
        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validProductRequest())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/roles")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/1/cart")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/my-orders")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Nice\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminEndpoints_shouldReturn403ForUserRole() throws Exception {
        String userToken = generateToken("USER");

        mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validProductRequest())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(put("/api/v1/products/1")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validProductRequest())))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/products/1")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/brands")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nike\",\"description\":\"Shoes\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/brands/1")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nike\",\"description\":\"Shoes\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/brands/1")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Deck\",\"description\":\"Skate deck\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/roles")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"MOD\",\"description\":\"Moderator\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/users/1")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminEndpoints_shouldAllowAdminRole() throws Exception {
        String adminToken = generateToken("ADMIN");

        when(productService.createProduct(any())).thenReturn(new ProductResponseDTO());
        when(productService.updateProductById(anyInt(), any())).thenReturn(new ProductResponseDTO());
        doNothing().when(productService).deleteProductById(1);
        when(brandService.createBrand(any())).thenReturn(new Brand());
        when(brandService.updateBrandById(anyInt(), any())).thenReturn(new BrandDTO());
        doNothing().when(brandService).deleteBrandById(1);
        when(categoryService.createCategory(any())).thenReturn(new Category());
        when(roleService.fetchRoles()).thenReturn(List.of(new RoleResponseDTO()));
        when(roleService.createRole(any())).thenReturn(new Role());
        when(userService.fetchUsers(any(Pageable.class))).thenReturn(Page.empty());
        doNothing().when(userService).deleteUserById(1);

        mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validProductRequest())))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/v1/products/1")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validProductRequest())))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/products/1")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/brands")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nike\",\"description\":\"Shoes\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/v1/brands/1")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nike\",\"description\":\"Shoes\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/brands/1")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Deck\",\"description\":\"Skate deck\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"MOD\",\"description\":\"Moderator\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/users/1")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void userEndpoints_shouldAllowBothUserAndAdmin() throws Exception {
        String userToken = generateToken("USER");
        String adminToken = generateToken("ADMIN");

        when(cartService.fetchCartResponseDTO(1)).thenReturn(new CartResponseDTO());
        doNothing().when(cartService).deleteCartItemById(1, 2);
        when(userService.fetchUserById(1)).thenReturn(new UserResponseDTO());
        when(userService.updateUserById(anyInt(), any())).thenReturn(new UserResponseDTO());
        when(orderService.fetchOrders(1)).thenReturn(List.of());
        when(commentService.createComment(any(Comment.class))).thenReturn(new CommentResponseDTO());
        when(commentService.updateCommentById(anyInt(), any(Comment.class))).thenReturn(new CommentResponseDTO());
        doNothing().when(commentService).deleteCommentById(2);

        for (String token : List.of(userToken, adminToken)) {
            mockMvc.perform(get("/api/v1/users/1/cart")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());

            mockMvc.perform(delete("/api/v1/users/1/cart/items/2")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/v1/users/1")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());

            mockMvc.perform(put("/api/v1/users/1")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"User\",\"email\":\"test@gmail.com\"}"))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/v1/my-orders")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());

            mockMvc.perform(post("/api/v1/comments")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"content\":\"Great product\"}"))
                    .andExpect(status().isCreated());

            mockMvc.perform(put("/api/v1/products/1/comments/2")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"content\":\"Updated comment\"}"))
                    .andExpect(status().isOk());

            mockMvc.perform(delete("/api/v1/comments/2")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());
        }
    }
}
