package Project.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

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

    private OutfitStylistService outfitStylistService;

    @BeforeEach
    void setUp() {
        outfitStylistService = new OutfitStylistService(
                productService,
                geminiService,
                new ObjectMapper()
        );
    }

    @Test
    void generateOutfit_shouldParseValidAiJsonAndGenerateLookbookUrl() {
        ProductResponseDTO shoe = new ProductResponseDTO();
        shoe.setId(1);
        shoe.setName("Vans Old Skool");
        shoe.setPrice(1_800_000);

        when(productService.fetchProductById(1)).thenReturn(shoe);
        when(geminiService.chat(anyString())).thenReturn("""
                ```json
                {
                  "outfitName": "Skater Streetwear Classic",
                  "style": "Streetwear",
                  "occasion": "Trượt ván",
                  "items": [
                    {"category": "Áo", "name": "Áo thun Oversize đen", "color": "Đen", "note": "Thoáng mát"},
                    {"category": "Quần", "name": "Quần Cargo túi hộp", "color": "Be", "note": "Rộng rãi dễ vận động"}
                  ],
                  "stylingTips": "Xắn nhẹ gấu quần để khoe cổ giày Vans.",
                  "imagePrompt": "Full body skater outfit with black tee and beige cargo pants"
                }
                ```
                """);

        OutfitResponseDTO result = outfitStylistService.generateOutfit(1, "Phối đồ trượt ván", "Streetwear", "Trượt ván");

        assertThat(result).isNotNull();
        assertThat(result.getOutfitName()).isEqualTo("Skater Streetwear Classic");
        assertThat(result.getShoe()).isSameAs(shoe);
        assertThat(result.getItems()).hasSize(2);
        assertThat(result.getImageUrl()).contains("image.pollinations.ai");
        assertThat(result.getStylingTips()).contains("Vans");
    }

    @Test
    void generateOutfit_shouldUseFallbackOutfitWhenGeminiFails() {
        when(geminiService.chat(anyString())).thenThrow(new RuntimeException("API Timeout"));

        OutfitResponseDTO result = outfitStylistService.generateOutfit(null, "Gợi ý đồ đi chơi", "Casual", "Đi chơi");

        assertThat(result).isNotNull();
        assertThat(result.getItems()).hasSize(3);
        assertThat(result.getImageUrl()).contains("image.pollinations.ai");
    }
}