package Project.Integration;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;

import Project.Model.DTO.Request.ChatRequestDTO;
import Project.Model.Entity.*;
import Project.Model.Enum.MarketplacePlatform;
import Project.Repository.*;
import Project.Service.GeminiService;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;MODE=MySQL",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "gemini.api-key=dummy-key-for-test",
    "google.client-id=dummy-client-id",
    "project.jwt.base64-secret=dGhpc2lzYXZlcnlsb25nc2VjcmV0a2V5Zm9ydGVzdGluZ2p3dHRva2VuaW5zcHJpbmdib290MTIzNDU2",
    "project.jwt.access-token-validity-in-seconds=3600",
    "project.jwt.refresh-token-validity-in-seconds=86400"
})
class AiAndProductIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private BrandRepository brandRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private MarketplaceListingRepository listingRepository;

    @MockitoBean
    private GeminiService geminiService;

    private Product savedProduct;

    @BeforeEach
    void setUpData() {
        Brand brand = brandRepository.save(new Brand(null, "Nike", "Nike Brand", null));
        Category category = categoryRepository.save(new Category(null, "Sneaker", "Giày thể thao", null));

        Product p = new Product();
        p.setName("Nike Dunk Low Panda");
        p.setDescription("Phối màu trắng đen kinh điển");
        p.setPrice(2_900_000);
        p.setQuantity(20);
        p.setImage("https://example.com/panda.jpg");
        p.setBrand(brand);
        p.setCategory(category);
        savedProduct = productRepository.save(p);

        MarketplaceListing shopee = new MarketplaceListing();
        shopee.setProduct(savedProduct);
        shopee.setPlatform(MarketplacePlatform.SHOPEE);
        shopee.setPrice(2_750_000);
        shopee.setRating(4.9);
        shopee.setSoldCount(500);
        shopee.setDescription("Giày Nike Dunk Low Panda chính hãng");
        listingRepository.save(shopee);
    }

    @Test
    void testGetProductsAndMarketComparisonFlow() throws Exception {
        // 1. Lấy danh sách sản phẩm từ API thật
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].name").value("Nike Dunk Low Panda"));

        // 2. Gọi API so sánh giá đa sàn (Controller -> Service -> DB -> AI)
        when(geminiService.chat(anyString())).thenReturn("""
                {
                  "summary": "Giá shop là 2.900.000đ, Shopee đang lưu 2.750.000đ.",
                  "verdict": "Đặc điểm tương đồng",
                  "platforms": [
                    {"platform": "SHOPEE", "matched": true, "highlights": "Khớp mẫu"}
                  ]
                }
                """);

        mockMvc.perform(get("/api/v1/products/{id}/market-comparison", savedProduct.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resolved").value(true))
                .andExpect(jsonPath("$.data.offers", hasSize(4)))
                .andExpect(jsonPath("$.data.offers[1].price").value(2_750_000));
    }

    @Test
    void testChatbotOutfitRecommendationEndpoint() throws Exception {
        when(geminiService.chat(anyString())).thenReturn("""
                {
                  "outfitName": "Panda Clean Fit",
                  "style": "Streetwear",
                  "occasion": "Đi học",
                  "items": [
                    {"category": "Áo", "name": "Hoodie xám", "color": "Xám", "note": "Dễ phối"}
                  ],
                  "stylingTips": "Phối cùng tất trắng cổ cao."
                }
                """);

        ChatRequestDTO chatReq = new ChatRequestDTO("Phối đồ với đôi này", savedProduct.getId());

        mockMvc.perform(post("/api/v1/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(chatReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("OUTFIT_RECOMMENDATION"))
                .andExpect(jsonPath("$.data.outfitName").value("Panda Clean Fit"));
    }
}