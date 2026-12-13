package Project.Controller;

import Project.Config.SecurityConfig;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Model.DTO.Request.ChatFeedbackRequestDTO;
import Project.Model.DTO.Request.ChatRequestDTO;
import Project.Model.DTO.Response.ChatFeedbackDashboardDTO;
import Project.Model.DTO.Response.ChatFeedbackResponseDTO;
import Project.Model.DTO.Response.ChatResponseDTO;
import Project.Model.Enum.MessageType;
import Project.Service.ChatFeedbackService;
import Project.Service.ChatService;
import Project.Service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = ChatController.class,
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class
)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class})
@EnableWebSecurity
@TestPropertySource(properties = {
        "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
        "project.jwt.access-token-validity-in-seconds=3600",
        "project.jwt.refresh-token-validity-in-seconds=3600"
})
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private ChatService chatService;

    @MockitoBean
    private ChatFeedbackService chatFeedbackService;

    @MockitoBean
    private UserService userService;

    private String tokenWithRole(String scope) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .subject("user@gmail.com")
                .claim("id", 1)
                .claim("scope", scope)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private String userToken() {
        return tokenWithRole("ROLE_USER");
    }

    private String adminToken() {
        return tokenWithRole("ROLE_ADMIN");
    }

    @Test
    void postChat_shouldReturnChatResponseForAuthenticatedUser() throws Exception {
        ChatRequestDTO req = new ChatRequestDTO("Gợi ý giày Nike", null);
        ChatResponseDTO res = new ChatResponseDTO(MessageType.TEXT, "Bạn có thể chọn Nike SB", List.of());

        when(chatService.chat(any(ChatRequestDTO.class))).thenReturn(res);

        mockMvc.perform(post("/api/v1/chat")
                        .header("Authorization", "Bearer " + userToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Bạn có thể chọn Nike SB"));
    }

    @Test
    void postChatFeedback_shouldSaveFeedbackForAuthenticatedUser() throws Exception {
        ChatFeedbackRequestDTO req = ChatFeedbackRequestDTO.builder()
                .userPrompt("Phối đồ")
                .aiResponse("Áo hoodie đen + quần jean xanh")
                .helpful(false)
                .reason("Thiếu thông tin")
                .comment("Chưa có giá sản phẩm")
                .build();

        ChatFeedbackResponseDTO saved = ChatFeedbackResponseDTO.builder()
                .id(10)
                .userId(1)
                .userEmail("user@gmail.com")
                .helpful(false)
                .reason("Thiếu thông tin")
                .comment("Chưa có giá sản phẩm")
                .build();

        when(chatFeedbackService.submitFeedback(any(ChatFeedbackRequestDTO.class), eq(1), eq("user@gmail.com")))
                .thenReturn(saved);

        mockMvc.perform(post("/api/v1/chat/feedback")
                        .header("Authorization", "Bearer " + userToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(10))
                .andExpect(jsonPath("$.data.helpful").value(false))
                .andExpect(jsonPath("$.data.reason").value("Thiếu thông tin"));
    }

    @Test
    void getChatFeedback_shouldBeForbiddenForUserAndAllowedForAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/chat/feedback")
                        .header("Authorization", "Bearer " + userToken()))
                .andExpect(status().isForbidden());

        ChatFeedbackDashboardDTO dashboard = ChatFeedbackDashboardDTO.builder()
                .totalFeedback(2)
                .helpfulCount(1)
                .notHelpfulCount(1)
                .helpfulRate(50.0)
                .feedbacks(List.of())
                .build();

        when(chatFeedbackService.getFeedbackDashboard(null)).thenReturn(dashboard);

        mockMvc.perform(get("/api/v1/chat/feedback")
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalFeedback").value(2))
                .andExpect(jsonPath("$.data.helpfulRate").value(50.0));
    }
}
