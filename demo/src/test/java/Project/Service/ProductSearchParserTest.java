package Project.Service;

import Project.Model.DTO.Request.ProductSearchDTO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProductSearchParserTest {

    private final ProductSearchParser parser = new ProductSearchParser();

    @Test
    void parse_shouldExtractBrandCategoryAndUnderPrice() {
        ProductSearchDTO dto = parser.parse("Tìm giày Nike chạy bộ dưới 2.5 triệu");

        assertEquals("Nike", dto.getBrand());
        assertEquals("Running", dto.getCategory());
        assertNull(dto.getMinPrice());
        assertEquals(2_500_000, dto.getMaxPrice());
    }

    @Test
    void parse_shouldExtractOverPrice() {
        ProductSearchDTO dto = parser.parse("Giày Adidas bóng rổ trên 3 triệu");

        assertEquals("Adidas", dto.getBrand());
        assertEquals("Basketball", dto.getCategory());
        assertEquals(3_000_000, dto.getMinPrice());
        assertNull(dto.getMaxPrice());
    }

    @Test
    void parse_shouldExtractRangePrice() {
        ProductSearchDTO dto = parser.parse("Puma đi chơi từ 1 đến 2 triệu");

        assertEquals("Puma", dto.getBrand());
        assertEquals("Lifestyte", dto.getCategory());
        assertEquals(1_000_000, dto.getMinPrice());
        assertEquals(2_000_000, dto.getMaxPrice());
    }

    @Test
    void parse_shouldExtractApproxPrice() {
        ProductSearchDTO dto = parser.parse("Nike khoảng 2 triệu");

        assertEquals("Nike", dto.getBrand());
        assertEquals(1_500_000, dto.getMinPrice());
        assertEquals(2_500_000, dto.getMaxPrice());
    }

    @Test
    void parse_shouldHandleInvalidNumberGracefully() {
        ProductSearchDTO dto = parser.parse("Giày dưới abc triệu");

        assertNull(dto.getBrand());
        assertNull(dto.getMinPrice());
        assertNull(dto.getMaxPrice());
    }
}
