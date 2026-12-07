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
}
