package Project.Config;

import Project.Exception.ResourceNotFoundException;
import Project.Model.DTO.Response.ExchangeTokenResponse;
import Project.Model.Entity.RefreshToken;
import Project.Model.Entity.Role;
import Project.Model.Entity.User;
import Project.Repository.UserRepository;
import Project.Service.RefreshTokenService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JWTServiceTest {

    private static final String BASE64_SECRET =
            "dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==";

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenService refreshTokenService;

    private JwtEncoder jwtEncoder;
    private JwtDecoder jwtDecoder;
    private JWTService jwtService;

    private User adminUser;

    @BeforeEach
    void setUp() {
        byte[] keyBytes = Base64.from(BASE64_SECRET).decode();
        SecretKey key = new SecretKeySpec(keyBytes, 0, keyBytes.length, JWTService.JWT_ALGORITHM.getName());
        jwtEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        jwtDecoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(JWTService.JWT_ALGORITHM).build();

        jwtService = new JWTService(jwtEncoder, userRepository, refreshTokenService);
        ReflectionTestUtils.setField(jwtService, "accessTokenExpiration", 3600L);
        ReflectionTestUtils.setField(jwtService, "refreshTokenExpiration", "7200");

        Role adminRole = new Role();
        adminRole.setId(1);
        adminRole.setName("ADMIN");

        adminUser = new User();
        adminUser.setId(10);
        adminUser.setEmail("admin@gmail.com");
        adminUser.setName("Admin User");
        adminUser.setRole(adminRole);
    }

    @Test
    void getScope_shouldJoinAuthoritiesOrReturnUnknown() {
        Authentication auth = new UsernamePasswordAuthenticationToken(
                "admin@gmail.com",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );

        assertEquals("ROLE_ADMIN", jwtService.getScope(auth));
        assertEquals("UNKNOWN", jwtService.getScope(null));
    }

    @Test
    void createAccessToken_shouldEncodeExpectedClaims() {
        Authentication auth = new UsernamePasswordAuthenticationToken(
                "admin@gmail.com",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
        when(userRepository.findById(10)).thenReturn(Optional.of(adminUser));

        String token = jwtService.createAccessToken(auth, 10);
        Jwt decoded = jwtDecoder.decode(token);

        assertEquals("admin@gmail.com", decoded.getSubject());
        assertEquals(10L, ((Number) decoded.getClaim("id")).longValue());
        assertEquals("Admin User", decoded.getClaimAsString("fullname"));
        assertEquals("ROLE_ADMIN", decoded.getClaimAsString("scope"));
    }

    @Test
    void createRefreshToken_shouldPersistAndReturnToken() {
        String token = jwtService.createRefreshToken(adminUser);

        assertNotNull(token);
        assertFalse(token.isBlank());
        verify(refreshTokenService).createRefreshToken(argThat(rt ->
                rt.getUser() == adminUser && rt.getToken().equals(token) && rt.getExpiresAt().isAfter(Instant.now())
        ));
    }

    @Test
    void handleExchangeToken_shouldRotateTokenAndReturnNewAccessToken() {
        RefreshToken existing = new RefreshToken();
        existing.setId(5);
        existing.setToken("old-refresh");
        existing.setUser(adminUser);
        existing.setExpiresAt(Instant.now().plus(1, ChronoUnit.HOURS));

        when(refreshTokenService.findRefreshTokenByToken("old-refresh")).thenReturn(existing);

        ExchangeTokenResponse response = jwtService.handleExchangeToken("old-refresh");

        assertNotNull(response.getAccessToken());
        assertNotNull(response.getRefreshToken());
        assertNotEquals("old-refresh", response.getRefreshToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals("ROLE_ADMIN", response.getUser().getRole());

        Jwt decoded = jwtDecoder.decode(response.getAccessToken());
        assertEquals("ROLE_ADMIN", decoded.getClaimAsString("scope"));
        verify(refreshTokenService).deleteById(5);
    }

    @Test
    void handleExchangeToken_shouldThrowWhenExpired() {
        RefreshToken expired = new RefreshToken();
        expired.setId(6);
        expired.setToken("expired-refresh");
        expired.setUser(adminUser);
        expired.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));

        when(refreshTokenService.findRefreshTokenByToken("expired-refresh")).thenReturn(expired);

        assertThrows(ResourceNotFoundException.class, () -> jwtService.handleExchangeToken("expired-refresh"));
        verify(refreshTokenService, never()).deleteById(anyInt());
    }
}
