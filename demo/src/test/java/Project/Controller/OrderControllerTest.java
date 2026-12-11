package Project.Controller;

import Project.Config.SecurityConfig;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Model.DTO.OrderWebSocketEvent;
import Project.Model.DTO.Request.CreateOrderItemDTO;
import Project.Model.DTO.Request.OrderItemRequestDTO;
import Project.Model.DTO.Response.OrderResponseDTO;
import Project.Service.OrderService;
import Project.Service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = OrderController.class,
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class
)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class})
@EnableWebSecurity
@TestPropertySource(properties = {
        "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
        "project.jwt.access-token-validity-in-seconds=3600",
        "project.jwt.refresh-token-validity-in-seconds=3600"
})
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private SimpMessagingTemplate messagingTemplate;

    private String userToken() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .subject("user@gmail.com")
                .claim("id", 5)
                .claim("scope", "ROLE_USER")
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private String adminToken() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .subject("admin@gmail.com")
                .claim("id", 1)
                .claim("scope", "ROLE_ADMIN")
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void orderEndpoints_shouldHandleCreateFetchAndUpdateWithWebSocket() throws Exception {
        OrderResponseDTO orderDto = OrderResponseDTO.builder()
                .id(100)
                .totalPrice(2000000)
                .status("PENDING")
                .orderItems(List.of())
                .build();
        OrderResponseDTO cancelledDto = OrderResponseDTO.builder()
                .id(100)
                .totalPrice(2000000)
                .status("CANCELLED")
                .orderItems(List.of())
                .build();

        CreateOrderItemDTO req = CreateOrderItemDTO.builder()
                .items(List.of(OrderItemRequestDTO.builder().product_Id(1).size(40).quantity(1).build()))
                .build();

        when(orderService.createOrder(any(CreateOrderItemDTO.class))).thenReturn(orderDto);
        when(orderService.fetchOrders(5)).thenReturn(List.of(orderDto));
        when(orderService.fetchOrderById(100)).thenReturn(orderDto);
        when(orderService.updateOrderStatus(100, "CANCELLED")).thenReturn(cancelledDto);
        when(orderService.getUserIdByOrderId(100)).thenReturn(5);

        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + userToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(100));

        mockMvc.perform(get("/api/v1/my-orders")
                        .header("Authorization", "Bearer " + userToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(100));

        mockMvc.perform(get("/api/v1/orders/100")
                        .header("Authorization", "Bearer " + userToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        mockMvc.perform(patch("/api/v1/orders/100")
                        .header("Authorization", "Bearer " + userToken())
                        .param("status", "CANCELLED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        verify(messagingTemplate).convertAndSend(eq("/topic/orders/user/5"), any(OrderWebSocketEvent.class));
    }

    @Test
    void getAllOrders_shouldAllowAdminAndForbidUser() throws Exception {
        OrderResponseDTO orderDto = OrderResponseDTO.builder()
                .id(100)
                .totalPrice(2000000)
                .status("PENDING")
                .orderItems(List.of())
                .build();
        when(orderService.fetchAllOrders(null)).thenReturn(List.of(orderDto));

        mockMvc.perform(get("/api/v1/orders")
                        .header("Authorization", "Bearer " + userToken()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/orders")
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(100));
    }

    @Test
    void completeOrder_shouldAllowCustomerConfirmReceiptWithWebSocket() throws Exception {
        OrderResponseDTO completedDto = OrderResponseDTO.builder()
                .id(100)
                .totalPrice(2000000)
                .status("COMPLETED")
                .orderItems(List.of())
                .build();

        when(orderService.completeOrderByCustomer(100, 5)).thenReturn(completedDto);

        mockMvc.perform(patch("/api/v1/orders/100/complete")
                        .header("Authorization", "Bearer " + userToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        verify(messagingTemplate).convertAndSend(eq("/topic/orders/user/5"), any(OrderWebSocketEvent.class));
    }
}
