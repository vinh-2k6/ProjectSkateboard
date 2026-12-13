package Project.Integration;

import Project.Config.JWTService;
import Project.Config.SecurityConfig;
import Project.Controller.AuthController;
import Project.Controller.ProductController;
import Project.Controller.RoleController;
import Project.Controller.UserController;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Helper.GlobalExceptionHandler;
import Project.Model.DTO.Request.LoginRequestDTO;
import Project.Model.DTO.Request.ProductRequestDTO;
import Project.Model.DTO.Request.UserRequestDTO;
import Project.Model.Entity.Cart;
import Project.Model.Entity.RefreshToken;
import Project.Model.Entity.Role;
import Project.Model.Entity.User;
import Project.Repository.BrandRepository;
import Project.Repository.CategoryRepository;
import Project.Repository.ProductRepository;
import Project.Repository.RefreshTokenRepository;
import Project.Repository.RoleRepository;
import Project.Repository.UserRepository;
import Project.Service.GoogleAuthService;
import Project.Service.MarketComparisonService;
import Project.Service.PasswordResetService;
import Project.Service.ProductService;
import Project.Service.RefreshTokenService;
import Project.Service.RoleService;
import Project.Service.UserService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = {AuthController.class, UserController.class, RoleController.class, ProductController.class},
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
        ProductService.class
})
@EnableWebSecurity
@TestPropertySource(properties = {
        "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
        "project.jwt.access-token-validity-in-seconds=3600",
        "project.jwt.refresh-token-validity-in-seconds=7200"
})
class AuthAndRoleIntegrationTest {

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
    private ProductRepository productRepository;
    @MockitoBean
    private BrandRepository brandRepository;
    @MockitoBean
    private CategoryRepository categoryRepository;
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
    private Map<Integer, RefreshToken> refreshTokensById;
    private Map<String, RefreshToken> refreshTokensByValue;
    private AtomicInteger idSeq;

    @BeforeEach
    void setUpInMemoryStore() {
        usersById = new ConcurrentHashMap<>();
        usersByEmail = new ConcurrentHashMap<>();
        rolesById = new ConcurrentHashMap<>();
        rolesByName = new ConcurrentHashMap<>();
        refreshTokensById = new ConcurrentHashMap<>();
        refreshTokensByValue = new ConcurrentHashMap<>();
        idSeq = new AtomicInteger(10);

        Role adminRole = new Role(1, "ADMIN", "Full access", null);
        Role userRole = new Role(2, "USER", "Standard user", null);
        rolesById.put(1, adminRole);
        rolesById.put(2, userRole);
        rolesByName.put("ADMIN", adminRole);
        rolesByName.put("USER", userRole);

        when(roleRepository.findByName(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(rolesByName.get(inv.<String>getArgument(0))));
        when(roleRepository.findById(anyInt()))
                .thenAnswer(inv -> Optional.ofNullable(rolesById.get(inv.<Integer>getArgument(0))));
        when(roleRepository.findAll()).thenAnswer(inv -> new ArrayList<>(rolesById.values()));
        when(roleRepository.existsByName(anyString()))
                .thenAnswer(inv -> rolesByName.containsKey(inv.<String>getArgument(0)));
        when(roleRepository.save(any(Role.class))).thenAnswer(inv -> {
            Role r = inv.getArgument(0);
            if (r.getId() == null) r.setId(idSeq.incrementAndGet());
            rolesById.put(r.getId(), r);
            rolesByName.put(r.getName(), r);
            return r;
        });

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
                Cart c = u.getCart();
                c.setId(idSeq.incrementAndGet());
            }
            usersById.put(u.getId(), u);
            usersByEmail.put(u.getEmail(), u);
            return u;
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
    void registerLoginRefreshAndRbac_shouldIntegrateAcrossLayers() throws Exception {
        // 1. Register normal USER
        UserRequestDTO userReg = new UserRequestDTO(
                "Nguyen Van A", "user1@gmail.com", "Secret@123", "0912345678", "Hanoi");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(userReg)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.roleResponseDTO.name").value("USER"));

        // 2. Wrong password returns 401 via GlobalExceptionHandler
        LoginRequestDTO wrongLogin = new LoginRequestDTO("user1@gmail.com", "wrongpass");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongLogin)))
                .andExpect(status().isUnauthorized());

        // 3. Valid USER login issues real JWT + refresh token
        LoginRequestDTO userLogin = new LoginRequestDTO("user1@gmail.com", "Secret@123");
        MvcResult userLoginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(userLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("USER"))
                .andReturn();

        JsonNode userJson = objectMapper.readTree(userLoginRes.getResponse().getContentAsString()).get("data");
        String userJwt = userJson.get("accessToken").asText();
        String userRefresh = userJson.get("refreshToken").asText();

        // 4. USER can read /auth/account, but is forbidden (403) on /roles and /users list
        mockMvc.perform(get("/api/v1/auth/account")
                        .header("Authorization", "Bearer " + userJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value(containsString("ROLE_USER")));

        mockMvc.perform(get("/api/v1/roles")
                        .header("Authorization", "Bearer " + userJwt))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + userJwt))
                .andExpect(status().isForbidden());

        ProductRequestDTO prodReq = new ProductRequestDTO(
                "Nike Dunk", "Desc", 1500000, 5, 1, 1, "img.jpg", List.of(40), null);
        mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + userJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(prodReq)))
                .andExpect(status().isForbidden());

        // 5. Refresh token rotation works and invalidates old refresh token
        MvcResult refreshRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .header("Authorization", "Bearer " + userJwt)
                        .param("token", userRefresh))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();

        String rotatedRefresh = objectMapper.readTree(refreshRes.getResponse().getContentAsString())
                .get("data").get("refreshToken").asText();
        assertNotEquals(userRefresh, rotatedRefresh);

        // Old refresh token is gone -> 400
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header("Authorization", "Bearer " + userJwt)
                        .param("token", userRefresh))
                .andExpect(status().isBadRequest());

        // 6. Register ADMIN email & login -> can access ADMIN endpoints
        UserRequestDTO adminReg = new UserRequestDTO(
                "Admin", "daotrongvinha1k63tp@gmail.com", "Admin@1234", "0900000000", "Hanoi");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminReg)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.roleResponseDTO.name").value("ADMIN"));

        MvcResult adminLoginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequestDTO("daotrongvinha1k63tp@gmail.com", "Admin@1234"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("ADMIN"))
                .andReturn();

        String adminJwt = objectMapper.readTree(adminLoginRes.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();

        mockMvc.perform(get("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(2));
    }
}
