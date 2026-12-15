package Project.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;

import Project.Model.DTO.Response.OutfitResponseDTO;
import Project.Model.DTO.Response.ProductResponseDTO;

@ExtendWith(MockitoExtension.class)
class OutfitStylistServiceTest {

    @Mock
    private ProductService productService;

    @Mock
    private GeminiService geminiService;

    private OutfitStylistService service;

    @BeforeEach
    void setUp() {
        service = new OutfitStylistService(productService, geminiService, new ObjectMapper());
    }

    @Test
    void generateOutfitWithImage_shouldEvaluateCompatibilityAndReturnExtraItems() {
        ProductResponseDTO shoe = new ProductResponseDTO();
        shoe.setId(1);
        shoe.setName("adidas Supernova Rise 3");
        shoe.setPrice(3_800_000);
        shoe.setDescription("Đệm Dreamstrike+ êm ái");

        when(productService.fetchProductById(1)).thenReturn(shoe);
        when(geminiService.chatWithImage(anyString(), any(byte[].class), eq("image/png"))).thenReturn("""
                {
                  "detectedOutfitSummary": "Áo phông đen oversize và quần short kaki màu be.",
                  "isCompatible": true,
                  "compatibilityScore": 9,
                  "compatibilityVerdict": "Rất phù hợp",
                  "compatibilityFeedback": "Tông đen - be rất hài hòa với dáng chạy năng động của đôi Supernova Rise 3.",
                  "outfitName": "Sporty Casual Dạo Phố",
                  "style": "Sporty Casual",
                  "occasion": "Dạo phố cuối tuần",
                  "items": [
                    {"category": "Áo", "name": "Áo khoác gió nhẹ", "color": "Xám bạc", "note": "Tạo thêm layer thể thao"},
                    {"category": "Quần", "name": "Quần jogger nỉ mỏng", "color": "Đen", "note": "Tôn trọn phần đế giày"},
                    {"category": "Phụ kiện", "name": "Tất cổ trung thể thao", "color": "Trắng", "note": "Cân bằng màu sắc"}
                  ],
                  "stylingTips": "Giữ nguyên tông trung tính và thêm tất cổ trung để tổng thể gọn mắt hơn."
                }
                """);

        String rawBytes = Base64.getEncoder().encodeToString(new byte[]{1, 2, 3, 4});
        OutfitResponseDTO result = service.generateOutfitWithImage(
                1,
                "Xem bộ này hợp với giày không?",
                null,
                null,
                "data:image/png;base64," + rawBytes,
                null
        );

        assertThat(result.getIsCompatible()).isTrue();
        assertThat(result.getCompatibilityScore()).isEqualTo(9);
        assertThat(result.getCompatibilityVerdict()).isEqualTo("Rất phù hợp");
        assertThat(result.getDetectedOutfitSummary()).contains("Áo phông đen");
        assertThat(result.getCompatibilityFeedback()).contains("Supernova Rise 3");
        assertThat(result.getShoe()).isSameAs(shoe);
        assertThat(result.getItems()).hasSize(3);
        verify(geminiService).chatWithImage(anyString(), eq(new byte[]{1, 2, 3, 4}), eq("image/png"));
    }

    @Test
    void generateOutfit_shouldResolveShoeFromMessageWithoutProductId() {
        ProductResponseDTO supernova = new ProductResponseDTO();
        supernova.setId(9);
        supernova.setName("Giày chạy bộ adidas Supernova Rise 3");
        supernova.setPrice(3_800_000);
        supernova.setDescription("Đệm Dreamstrike+");

        when(productService.searchProducts(null, null, null, null, null))
                .thenReturn(List.of(supernova));
        when(geminiService.chat(anyString())).thenReturn("""
                {
                  "outfitName": "Sporty Runner Fit",
                  "style": "Sporty",
                  "occasion": "Chạy bộ & dạo phố",
                  "items": [
                    {"category": "Áo", "name": "Áo thun thể thao thoáng khí", "color": "Xanh navy", "note": "Tông đồng điệu với giày"}
                  ],
                  "stylingTips": "Phối cùng quần short chạy bộ hoặc jogger gọn gàng."
                }
                """);

        OutfitResponseDTO result = service.generateOutfit(
                null,
                "Phối đồ với giày chạy bộ adidas supernova rise 3",
                null,
                null
        );

        assertThat(result.getShoe()).isSameAs(supernova);
        assertThat(result.getOutfitName()).isEqualTo("Sporty Runner Fit");
    }

    @Test
    void generateOutfit_shouldNotFalselyMatchShoeOnGenericStyleRequest() {
        ProductResponseDTO supernova = new ProductResponseDTO();
        supernova.setId(9);
        supernova.setName("Giày chạy bộ adidas Supernova Rise 3");
        supernova.setPrice(3_800_000);

        when(productService.searchProducts(null, null, null, null, null))
                .thenReturn(List.of(supernova));
        when(geminiService.chat(anyString())).thenReturn("""
                {
                  "outfitName": "Skater Street Vibe",
                  "style": "Skater",
                  "occasion": "Dạo phố",
                  "items": [
                    {"category": "Áo", "name": "Áo thun oversize", "color": "Đen", "note": "Thoải mái"}
                  ],
                  "stylingTips": "Ưu tiên phom rộng."
                }
                """);

        OutfitResponseDTO result = service.generateOutfit(
                null,
                "Gợi ý cho mình một set đồ phong cách Skater năng động",
                null,
                null
        );

        assertThat(result.getShoe()).isNull();
    }

    @Test
    void generateOutfitWithImage_shouldResolveShoeFromMessageWithoutProductId() {
        ProductResponseDTO supernova = new ProductResponseDTO();
        supernova.setId(9);
        supernova.setName("Giày chạy bộ adidas Supernova Rise 3");
        supernova.setPrice(3_800_000);
        supernova.setDescription("Đệm Dreamstrike+");

        when(productService.searchProducts(null, null, null, null, null))
                .thenReturn(List.of(supernova));
        when(geminiService.chatWithImage(anyString(), any(byte[].class), eq("image/png"))).thenReturn("""
                {
                  "detectedOutfitSummary": "Áo phông trắng và quần short đen.",
                  "isCompatible": true,
                  "compatibilityScore": 9,
                  "compatibilityVerdict": "Rất phù hợp",
                  "compatibilityFeedback": "Bộ đồ này hợp với đôi adidas Supernova Rise 3.",
                  "outfitName": "Sporty Runner",
                  "style": "Sporty",
                  "occasion": "Dạo phố",
                  "items": [
                    {"category": "Áo", "name": "Áo thun thoáng khí", "color": "Trắng", "note": "Thoáng mát"}
                  ],
                  "stylingTips": "Giữ tông trung tính."
                }
                """);

        String rawBytes = Base64.getEncoder().encodeToString(new byte[]{1, 2, 3, 4});
        OutfitResponseDTO result = service.generateOutfitWithImage(
                null,
                "Bộ này phối với đôi adidas supernova rise 3 hợp không?",
                null,
                null,
                "data:image/png;base64," + rawBytes,
                null
        );

        assertThat(result.getShoe()).isSameAs(supernova);
        assertThat(result.getIsCompatible()).isTrue();
    }
}
