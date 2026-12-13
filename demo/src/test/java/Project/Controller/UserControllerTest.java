package Project.Controller;

import Project.Config.SecurityConfig;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Model.DTO.Request.UserRequestDTO;
import Project.Model.DTO.Response.RoleResponseDTO;
import Project.Model.DTO.Response.UserResponseDTO;
import Project.Service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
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
        controllers = UserController.class,
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class
)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class})
@EnableWebSecurity
@TestPropertySource(properties = {
        "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
        "project.jwt.access-token-validity-in-seconds=3600",
        "project.jwt.refresh-token-validity-in-seconds=3600"
})
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private UserService userService;

    private String generateToken(String roleName) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .subject("test@gmail.com")
                .claim("id", 1)
                .claim("scope", "ROLE_" + roleName)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void registerUser_shouldAllowPublicAccessAndReturnCreated() throws Exception {
        UserRequestDTO req = new UserRequestDTO("An", "an@gmail.com", "Password@123", "0912345678", "Hanoi");
        UserResponseDTO res = new UserResponseDTO(1, "An", "an@gmail.com", "Hanoi", "0912345678",
                new RoleResponseDTO(2, "USER", "Normal user"));

        when(userService.createUser(any(UserRequestDTO.class))).thenReturn(res);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value("an@gmail.com"));
    }

    @Test
    void registerUser_shouldReturnBadRequestWhenPasswordIsWeak() throws Exception {
        UserRequestDTO weakReq = new UserRequestDTO("An", "an@gmail.com", "password123", "0912345678", "Hanoi");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(weakReq)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getAllAndDeleteUser_shouldWorkForAdmin() throws Exception {
        String adminToken = generateToken("ADMIN");
        UserResponseDTO dto = new UserResponseDTO(1, "An", "an@gmail.com", "Hanoi", "0912345678",
                new RoleResponseDTO(2, "USER", "Normal user"));
        Page<UserResponseDTO> page = new PageImpl<>(List.of(dto));

        when(userService.fetchUsers(any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].email").value("an@gmail.com"));

        mockMvc.perform(delete("/api/v1/users/1")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("delete success"));

        verify(userService).deleteUserById(1);
    }

    @Test
    void getAndUpdateUserById_shouldWorkForUser() throws Exception {
        String userToken = generateToken("USER");
        UserResponseDTO dto = new UserResponseDTO(1, "An", "an@gmail.com", "Hanoi", "0912345678",
                new RoleResponseDTO(2, "USER", "Normal user"));
        UserRequestDTO updateReq = new UserRequestDTO("An Updated", "an@gmail.com", "password123", "0912345678", "HCM");

        when(userService.fetchUserById(1)).thenReturn(dto);
        when(userService.updateUserById(eq(1), any(UserRequestDTO.class))).thenReturn(dto);

        mockMvc.perform(get("/api/v1/users/1")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1));

        mockMvc.perform(put("/api/v1/users/1")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk());
    }
}
