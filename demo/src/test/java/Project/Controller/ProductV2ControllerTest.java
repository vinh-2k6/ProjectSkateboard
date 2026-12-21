package Project.Controller;

import Project.Config.SecurityConfig;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Model.DTO.Response.ProductResponseDTO;
import Project.Service.ProductService;
import Project.Service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = ProductV2Controller.class,
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class
)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class})
@EnableWebSecurity
@TestPropertySource(properties = {
        "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
        "project.jwt.access-token-validity-in-seconds=3600",
        "project.jwt.refresh-token-validity-in-seconds=3600"
})
class ProductV2ControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private UserService userService;

    private ProductResponseDTO dto(int id, String name, int price, int quantity) {
        ProductResponseDTO dto = new ProductResponseDTO();
        dto.setId(id);
        dto.setName(name);
        dto.setPrice(price);
        dto.setQuantity(quantity);
        return dto;
    }

    @Test
    void getProductsV2_shouldReturnStructuredSchemaAndInStockBoundary() throws Exception {
        Page<ProductResponseDTO> page = new PageImpl<>(List.of(
                dto(1, "Nike Dunk Low", 2500000, 1),   // boundary min in-stock = 1 -> true
                dto(2, "Vans Old Skool", 1800000, 0)   // boundary out-of-stock = 0 -> false
        ));
        when(productService.fetchProducts(any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/v2/products").param("page", "0").param("size", "6"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-API-Version", "v2"))
                .andExpect(header().doesNotExist("Deprecation"))
                .andExpect(jsonPath("$.data.content[0].apiVersion").value("v2"))
                .andExpect(jsonPath("$.data.content[0].priceInfo.amount").value(2500000))
                .andExpect(jsonPath("$.data.content[0].priceInfo.currency").value("VND"))
                .andExpect(jsonPath("$.data.content[0].stockQuantity").value(1))
                .andExpect(jsonPath("$.data.content[0].inStock").value(true))
                .andExpect(jsonPath("$.data.content[0].price").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].quantity").doesNotExist())
                .andExpect(jsonPath("$.data.content[1].stockQuantity").value(0))
                .andExpect(jsonPath("$.data.content[1].inStock").value(false));

        verify(productService).fetchProducts(any(Pageable.class));
    }

    @Test
    void getProductsV2_shouldDelegateFiltersToProductService() throws Exception {
        Page<ProductResponseDTO> page = new PageImpl<>(List.of());
        when(productService.filterProducts(eq("Nike"), eq("Shoes"), any(BigDecimal.class), any(BigDecimal.class), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v2/products")
                        .param("brand", "Nike")
                        .param("category", "Shoes")
                        .param("minPrice", "1000000")
                        .param("maxPrice", "3000000"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-API-Version", "v2"));

        verify(productService).filterProducts(eq("Nike"), eq("Shoes"), any(BigDecimal.class), any(BigDecimal.class), any(Pageable.class));
    }
}
