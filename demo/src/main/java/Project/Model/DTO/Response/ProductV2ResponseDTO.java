package Project.Model.DTO.Response;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Product response schema for API v2.
 * Breaking changes compared to v1:
 * - {@code price} (flat integer) replaced by structured {@code priceInfo} ({@code amount}, {@code currency}).
 * - {@code quantity} renamed to {@code stockQuantity} with derived {@code inStock} flag.
 * - Added {@code apiVersion} marker.
 */
@Setter
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductV2ResponseDTO {

    private String apiVersion;
    private Integer id;
    private String name;
    private String description;
    private PriceInfo priceInfo;
    private Integer stockQuantity;
    private boolean inStock;
    private String image;
    private BrandDTO brand;
    private CategoryDTO category;
    private List<Integer> sizes;
    private List<ProductSizeResponseDTO> sizeDetails;

    @Setter
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PriceInfo {
        private Integer amount;
        private String currency;
    }

    public static ProductV2ResponseDTO from(ProductResponseDTO v1) {
        if (v1 == null) {
            return null;
        }
        Integer qty = v1.getQuantity();
        return ProductV2ResponseDTO.builder()
                .apiVersion("v2")
                .id(v1.getId())
                .name(v1.getName())
                .description(v1.getDescription())
                .priceInfo(new PriceInfo(v1.getPrice(), "VND"))
                .stockQuantity(qty)
                .inStock(qty != null && qty > 0)
                .image(v1.getImage())
                .brand(v1.getBrand())
                .category(v1.getCategory())
                .sizes(v1.getSizes())
                .sizeDetails(v1.getSizeDetails())
                .build();
    }
}
