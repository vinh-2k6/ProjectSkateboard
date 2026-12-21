package Project.Controller;

import java.math.BigDecimal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import Project.Helper.ApiResponse;
import Project.Helper.PageResponse;
import Project.Model.DTO.Response.ProductResponseDTO;
import Project.Model.DTO.Response.ProductV2ResponseDTO;
import Project.Service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v2")
@RequiredArgsConstructor
@Tag(name = "products-v2", description = "Products API v2 — structured priceInfo & inStock status")
public class ProductV2Controller {

    private final ProductService productService;

    @Operation(
            summary = "List products (v2)",
            description = "Returns paginated products with structured priceInfo ({amount, currency}) and inStock flag."
    )
    @GetMapping("/products")
    public ResponseEntity<ApiResponse<PageResponse<ProductV2ResponseDTO>>> getProductsV2(
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            Pageable pageable) {

        Page<ProductResponseDTO> v1Page;

        if (minPrice != null || maxPrice != null) {
            v1Page = this.productService.filterProducts(brand, category, minPrice, maxPrice, pageable);
        } else if (brand != null && category != null) {
            v1Page = this.productService.fetchProductWithBrandAndCategory(brand, category, pageable);
        } else if (brand != null) {
            v1Page = this.productService.fetchProductWithBrand(brand, pageable);
        } else if (category != null) {
            v1Page = this.productService.fetchProductWithCategory(category, pageable);
        } else {
            v1Page = this.productService.fetchProducts(pageable);
        }

        Page<ProductV2ResponseDTO> v2Page = v1Page.map(ProductV2ResponseDTO::from);
        ApiResponse<PageResponse<ProductV2ResponseDTO>> body =
                new ApiResponse<>(HttpStatus.OK, "Call API success.", PageResponse.from(v2Page), null);

        return ResponseEntity.ok()
                .header("X-API-Version", "v2")
                .body(body);
    }
}
