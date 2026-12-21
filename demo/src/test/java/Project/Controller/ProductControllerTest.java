package Project.Controller;

import Project.Config.SecurityConfig;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Model.DTO.ProductWebSocketEvent;
import Project.Model.DTO.Request.ProductRequestDTO;
import Project.Model.DTO.Response.MarketComparisonResponseDTO;
import Project.Model.DTO.Response.ProductResponseDTO;
import Project.Service.MarketComparisonService;
import Project.Service.ProductService;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
    controllers = ProductController.class,
    excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class
)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class})
@EnableWebSecurity
@TestPropertySource(properties = {
    "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
    "project.jwt.access-token-validity-in-seconds=3600",
    "project.jwt.refresh-token-validity-in-seconds=3600"
})
class ProductControllerTest {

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
    private UserService userService;

    @MockitoBean
    private SimpMessagingTemplate messagingTemplate;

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

    private ProductRequestDTO createProductRequestDTO() {
        ProductRequestDTO request = new ProductRequestDTO();
        request.setName("Nike Air Max");
        request.setDescription("Nike running shoes");
        request.setPrice(2500000);
        request.setQuantity(10);
        request.setBrandId(1);
        request.setCategoryId(2);
        request.setImage("https://example.com/nike-air-max.jpg");
        return request;
    }

    private ProductResponseDTO createProductResponseDTO() {
        ProductResponseDTO response = new ProductResponseDTO();
        response.setId(1);
        response.setName("Nike Air Max");
        response.setPrice(2500000);
        response.setQuantity(10);
        return response;
    }

    @Test
    void postProduct_shouldReturnCreatedAndSendWebSocketEvent() throws Exception {
        ProductRequestDTO request = createProductRequestDTO();
        ProductResponseDTO response = createProductResponseDTO();

        when(productService.createProduct(any(ProductRequestDTO.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Nike Air Max"));

        verify(productService, times(1)).createProduct(any(ProductRequestDTO.class));
        verify(messagingTemplate, times(1))
                .convertAndSend(eq("/topic/products"), any(ProductWebSocketEvent.class));
    }

    @Test
    void getProducts_shouldFetchAllProducts() throws Exception {
        Page<ProductResponseDTO> page = new PageImpl<>(List.of(createProductResponseDTO()));
        when(productService.fetchProducts(any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/v1/products")
                        .param("page", "0")
                        .param("size", "6"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-API-Version", "v1"))
                .andExpect(header().string("Deprecation", "true"))
                .andExpect(header().string("Sunset", ProductController.PRODUCTS_V1_SUNSET))
                .andExpect(header().string("Link", "</api/v2/products>; rel=\"successor-version\""))
                .andExpect(jsonPath("$.data.content[0].price").value(2500000))
                .andExpect(jsonPath("$.data.content[0].quantity").value(10));

        verify(productService).fetchProducts(any(Pageable.class));
        verify(productService, never()).fetchProductWithBrand(anyString(), any(Pageable.class));
        verify(productService, never()).fetchProductWithCategory(anyString(), any(Pageable.class));
        verify(productService, never()).fetchProductWithBrandAndCategory(anyString(), anyString(), any(Pageable.class));
    }

    @Test
    void getProducts_shouldFilterByBrand() throws Exception {
        Page<ProductResponseDTO> page = new PageImpl<>(List.of());
        when(productService.fetchProductWithBrand(eq("Nike"), any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/v1/products").param("brand", "Nike"))
                .andExpect(status().isOk());

        verify(productService).fetchProductWithBrand(eq("Nike"), any(Pageable.class));
    }

    @Test
    void getProducts_shouldFilterByCategory() throws Exception {
        Page<ProductResponseDTO> page = new PageImpl<>(List.of());
        when(productService.fetchProductWithCategory(eq("Shoes"), any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/v1/products").param("category", "Shoes"))
                .andExpect(status().isOk());

        verify(productService).fetchProductWithCategory(eq("Shoes"), any(Pageable.class));
    }

    @Test
    void getProducts_shouldFilterByBrandAndCategory() throws Exception {
        Page<ProductResponseDTO> page = new PageImpl<>(List.of());
        when(productService.fetchProductWithBrandAndCategory(eq("Nike"), eq("Shoes"), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/products")
                        .param("brand", "Nike")
                        .param("category", "Shoes"))
                .andExpect(status().isOk());

        verify(productService).fetchProductWithBrandAndCategory(eq("Nike"), eq("Shoes"), any(Pageable.class));
    }

    @Test
    void getMarketComparison_shouldReturnComparison() throws Exception {
        when(marketComparisonService.compare(eq(1), anyString()))
                .thenReturn(new MarketComparisonResponseDTO());

        mockMvc.perform(get("/api/v1/products/1/market-comparison"))
                .andExpect(status().isOk());

        verify(marketComparisonService).compare(eq(1), anyString());
    }

    @Test
    void getProductById_andByName_shouldReturnOk() throws Exception {
        when(productService.fetchProductById(1)).thenReturn(createProductResponseDTO());
        when(productService.fetchProductByName("Nike")).thenReturn(List.of(createProductResponseDTO()));

        mockMvc.perform(get("/api/v1/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1));

        mockMvc.perform(get("/api/v1/products/name").param("name", "Nike"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("Nike Air Max"));
    }

    @Test
    void updateProduct_shouldReturnUpdatedProductAndSendEvent() throws Exception {
        ProductRequestDTO request = createProductRequestDTO();
        ProductResponseDTO response = createProductResponseDTO();

        when(productService.updateProductById(eq(1), any(ProductRequestDTO.class))).thenReturn(response);

        mockMvc.perform(put("/api/v1/products/{id}", 1)
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        verify(productService, times(1)).updateProductById(eq(1), any(ProductRequestDTO.class));
        verify(messagingTemplate).convertAndSend(eq("/topic/products"), any(ProductWebSocketEvent.class));
    }

    @Test
    void deleteProduct_shouldDeleteAndSendEvent() throws Exception {
        doNothing().when(productService).deleteProductById(1);

        mockMvc.perform(delete("/api/v1/products/{id}", 1)
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk());

        verify(productService, times(1)).deleteProductById(1);
        verify(messagingTemplate).convertAndSend(eq("/topic/products"), any(ProductWebSocketEvent.class));
    }
}
