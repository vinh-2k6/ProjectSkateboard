package Project.Controller;

import Project.Config.SecurityConfig;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Model.DTO.Response.CommentResponseDTO;
import Project.Model.Entity.Comment;
import Project.Service.CommentService;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = CommentController.class,
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class
)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class})
@EnableWebSecurity
@TestPropertySource(properties = {
        "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
        "project.jwt.access-token-validity-in-seconds=3600",
        "project.jwt.refresh-token-validity-in-seconds=3600"
})
class CommentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private CommentService commentService;

    @MockitoBean
    private UserService userService;

    private String userToken() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .subject("user@gmail.com")
                .claim("id", 1)
                .claim("scope", "ROLE_USER")
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void commentEndpoints_shouldWorkCorrectly() throws Exception {
        CommentResponseDTO dto = new CommentResponseDTO();
        dto.setId(10);
        dto.setContent("Great board");
        dto.setProductId(1);
        dto.setRating(5.0);

        Comment req = new Comment();
        req.setContent("Great board");

        when(commentService.createComment(any(Comment.class))).thenReturn(dto);
        when(commentService.fetchComments(1)).thenReturn(List.of(dto));
        when(commentService.fetchCommentById(10)).thenReturn(dto);
        when(commentService.updateCommentById(eq(10), any(Comment.class))).thenReturn(dto);

        mockMvc.perform(post("/api/v1/comments")
                        .header("Authorization", "Bearer " + userToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.content").value("Great board"));

        mockMvc.perform(get("/api/v1/products/1/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(10));

        mockMvc.perform(get("/api/v1/comments/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(10));

        mockMvc.perform(put("/api/v1/products/1/comments/10")
                        .header("Authorization", "Bearer " + userToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/comments/10")
                        .header("Authorization", "Bearer " + userToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("ok"));

        verify(commentService).deleteCommentById(10);
    }
}
