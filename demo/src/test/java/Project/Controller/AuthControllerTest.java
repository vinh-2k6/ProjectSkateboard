package Project.Controller;

import Project.Config.JWTService;
import Project.Config.SecurityConfig;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Model.DTO.Request.ForgotPasswordRequest;
import Project.Model.DTO.Request.GoogleLoginRequestDTO;
import Project.Model.DTO.Request.LoginRequestDTO;
import Project.Model.DTO.Request.ResetPasswordRequest;
import Project.Model.DTO.Response.ExchangeTokenResponse;
import Project.Model.DTO.Response.LoginResponseDTO;
import Project.Model.Entity.RefreshToken;
import Project.Model.Entity.Role;
import Project.Model.Entity.User;
import Project.Service.GoogleAuthService;
import Project.Service.PasswordResetService;
import Project.Service.RefreshTokenService;
import Project.Service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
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

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = AuthController.class,
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class
)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class})
@EnableWebSecurity
@TestPropertySource(properties = {
        "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
        "project.jwt.access-token-validity-in-seconds=3600",
        "project.jwt.refresh-token-validity-in-seconds=7200"
})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private UserService userService;
    @MockitoBean
    private JWTService jwtService;
    @MockitoBean
    private RefreshTokenService refreshTokenService;
    @MockitoBean
    private AuthenticationManager authenticationManager;
    @MockitoBean
    private GoogleAuthService googleAuthService;
    @MockitoBean
    private PasswordResetService passwordResetService;

    private String generateToken(String roleName) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .subject("user@gmail.com")
                .claim("id", 7)
                .claim("scope", "ROLE_" + roleName)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void postLogin_shouldReturnAccessTokenAndSetRefreshCookie() throws Exception {
        Role role = new Role();
        role.setId(2);
        role.setName("USER");

        User user = new User();
        user.setId(7);
        user.setEmail("user@gmail.com");
        user.setRole(role);

        Authentication auth = new UsernamePasswordAuthenticationToken(
                "user@gmail.com",
                "password123",
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        when(authenticationManager.authenticate(any())).thenReturn(auth);
        when(userService.findUserByEmail("user@gmail.com")).thenReturn(user);
        when(jwtService.createAccessToken(auth, 7)).thenReturn("access-jwt");
        when(jwtService.createRefreshToken(user)).thenReturn("refresh-tok");

        LoginRequestDTO req = new LoginRequestDTO("user@gmail.com", "password123");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refreshToken=refresh-tok")))
                .andExpect(jsonPath("$.data.accessToken").value("access-jwt"))
                .andExpect(jsonPath("$.data.user.role").value("USER"));
    }

    @Test
    void getAccount_shouldReturnCurrentUserFromJwt() throws Exception {
        String token = generateToken("ADMIN");

        mockMvc.perform(get("/api/v1/auth/account")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.data.username").value("user@gmail.com"))
                .andExpect(jsonPath("$.data.role").value("ROLE_ADMIN"));
    }

    @Test
    void postLogout_shouldDeleteRefreshTokenAndClearCookie() throws Exception {
        String token = generateToken("USER");
        RefreshToken rt = new RefreshToken();
        rt.setId(99);
        rt.setToken("rf-cookie");

        when(refreshTokenService.findRefreshTokenByToken("rf-cookie")).thenReturn(rt);

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + token)
                        .cookie(new Cookie("refreshToken", "rf-cookie")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
                .andExpect(jsonPath("$.data").value("ok"));

        verify(refreshTokenService).deleteById(99);
    }

    @Test
    void postRefreshToken_shouldExchangeToken() throws Exception {
        String token = generateToken("USER");
        ExchangeTokenResponse ex = new ExchangeTokenResponse(
                "new-access", "new-refresh", "Bearer",
                new LoginResponseDTO.UserLogin(7, "user@gmail.com", "ROLE_USER")
        );
        when(jwtService.handleExchangeToken("old-rf")).thenReturn(ex);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header("Authorization", "Bearer " + token)
                        .param("token", "old-rf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value("new-access"));
    }

    @Test
    void postGoogleLogin_shouldReturnTokenAndCookie() throws Exception {
        LoginResponseDTO res = new LoginResponseDTO(
                "g-access", "g-refresh", "Bearer",
                new LoginResponseDTO.UserLogin(8, "g@gmail.com", "USER")
        );
        when(googleAuthService.login("google-cred")).thenReturn(res);

        GoogleLoginRequestDTO req = new GoogleLoginRequestDTO();
        req.setCredential("google-cred");

        mockMvc.perform(post("/api/v1/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refreshToken=g-refresh")))
                .andExpect(jsonPath("$.data.accessToken").value("g-access"));
    }

    @Test
    void forgotAndResetPassword_shouldInvokePasswordResetService() throws Exception {
        ForgotPasswordRequest forgotReq = new ForgotPasswordRequest("user@gmail.com");
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgotReq)))
                .andExpect(status().isOk());
        verify(passwordResetService).forgotPassword(eq("user@gmail.com"));

        ResetPasswordRequest resetReq = new ResetPasswordRequest("raw-token", "NewPassword@123");
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetReq)))
                .andExpect(status().isOk());
        verify(passwordResetService).resetPassword("raw-token", "NewPassword@123");
    }

    @Test
    void resetPassword_shouldReturnBadRequestWhenPasswordIsWeak() throws Exception {
        ResetPasswordRequest weakReq = new ResetPasswordRequest("raw-token", "weakpass1");
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(weakReq)))
                .andExpect(status().isBadRequest());
    }
}
