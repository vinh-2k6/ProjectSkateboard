package Project.Controller;

import Project.Config.SecurityConfig;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Model.DTO.Response.BrandDTO;
import Project.Model.Entity.Brand;
import Project.Service.BrandService;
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
        controllers = BrandController.class,
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class
)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class})
@EnableWebSecurity
@TestPropertySource(properties = {
        "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
        "project.jwt.access-token-validity-in-seconds=3600",
        "project.jwt.refresh-token-validity-in-seconds=3600"
})
class BrandControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private BrandService brandService;

    @MockitoBean
    private UserService userService;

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
    void crudBrand_shouldWorkForValidRequests() throws Exception {
        Brand brand = new Brand();
        brand.setId(1);
        brand.setName("Nike");
        brand.setDescription("Sportswear");

        BrandDTO dto = new BrandDTO(1, "Nike", "Sportswear");

        when(brandService.createBrand(any(Brand.class))).thenReturn(brand);
        when(brandService.fetchBrands()).thenReturn(List.of(dto));
        when(brandService.fetchBrandById(1)).thenReturn(dto);
        when(brandService.updateBrandById(eq(1), any(Brand.class))).thenReturn(dto);

        mockMvc.perform(post("/api/v1/brands")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(brand)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Nike"));

        mockMvc.perform(get("/api/v1/brands"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("Nike"));

        mockMvc.perform(get("/api/v1/brands/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1));

        mockMvc.perform(put("/api/v1/brands/1")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(brand)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/brands/1")
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("ok"));

        verify(brandService).deleteBrandById(1);
    }
}
