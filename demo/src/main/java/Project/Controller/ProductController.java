package Project.Controller;

import java.math.BigDecimal;
import java.util.List;

import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import Project.Helper.ApiResponse;
import Project.Helper.PageResponse;
import Project.Model.Entity.Role;
import Project.Model.DTO.Request.ProductRequestDTO;
import Project.Model.DTO.Response.MarketComparisonResponseDTO;
import Project.Model.DTO.Response.ProductResponseDTO;
import Project.Model.DTO.Response.RoleResponseDTO;
import Project.Model.DTO.ProductWebSocketEvent;
import Project.Service.MarketComparisonService;
import Project.Service.ProductService;
import Project.Service.RoleService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;


@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ProductController {
    private final ProductService productService;
    private final MarketComparisonService marketComparisonService;
    private final SimpMessagingTemplate messagingTemplate;

    @PostMapping("/products")
    public ResponseEntity<ApiResponse<ProductResponseDTO>> postProduct(@Valid @RequestBody ProductRequestDTO productRequestDTO) {
        ProductResponseDTO productResponseDTO = this.productService.createProduct(productRequestDTO);
        
        ProductWebSocketEvent event =
            new ProductWebSocketEvent(
                    "CREATE",
                    productResponseDTO
            );
        
        messagingTemplate.convertAndSend(
                "/topic/products",
                event
        );
        
        return ApiResponse.created(productResponseDTO);
    }

    public static final String PRODUCTS_V1_SUNSET = "Wed, 31 Mar 2027 23:59:59 GMT";

    @Operation(
            summary = "List products (v1 - Deprecated)",
            description = "Deprecated in favor of GET /api/v2/products. Scheduled sunset: 2027-03-31.",
            deprecated = true
    )
    @GetMapping("/products")
    public ResponseEntity<ApiResponse<PageResponse<ProductResponseDTO>>> getProducts(
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            Pageable pageable) {

        Page<ProductResponseDTO> productResponseDTOs;

        if (minPrice != null || maxPrice != null) {
            productResponseDTOs = 
                this.productService.filterProducts(brand, category, minPrice,maxPrice, pageable);
        }
        else if (brand != null && category != null) {
            productResponseDTOs =
                    this.productService.fetchProductWithBrandAndCategory(brand, category, pageable);

        } else if (brand != null) {
            productResponseDTOs =
                    this.productService.fetchProductWithBrand(brand, pageable);

        } else if (category != null) {
            productResponseDTOs =
                    this.productService.fetchProductWithCategory(category, pageable);

        } else {
            productResponseDTOs =
                    this.productService.fetchProducts(pageable);
        }

        ApiResponse<PageResponse<ProductResponseDTO>> body =
                new ApiResponse<>(HttpStatus.OK, "Call API success.", PageResponse.from(productResponseDTOs), null);

        return ResponseEntity.ok()
                .header("X-API-Version", "v1")
                .header("Deprecation", "true")
                .header("Sunset", PRODUCTS_V1_SUNSET)
                .header("Link", "</api/v2/products>; rel=\"successor-version\"")
                .body(body);
    }


    @GetMapping("/products/{id}/market-comparison")
    public ResponseEntity<ApiResponse<MarketComparisonResponseDTO>> getMarketComparison(@PathVariable int id) {
        return ApiResponse.success(
                marketComparisonService.compare(
                        id,
                        "So sánh giá với Shopee, Lazada, TikTok Shop"
                )
        );
    }

    @GetMapping("/products/{id}")
    public ResponseEntity<ApiResponse<ProductResponseDTO>> getProduct(@PathVariable int id) {
        ProductResponseDTO productResponseDTO = this.productService.fetchProductById(id);
        return ApiResponse.success(productResponseDTO);
    }

    @GetMapping("/products/name")
    public ResponseEntity<ApiResponse<List<ProductResponseDTO>>> getProduct(@RequestParam("name") String product_name) {
        List<ProductResponseDTO> productResponseDTOs = this.productService.fetchProductByName(product_name);
        return ApiResponse.success(productResponseDTOs);
    }

    @PutMapping("/products/{id}")
    public ResponseEntity<ApiResponse<ProductResponseDTO>> updateProduct(@PathVariable int id, 
        @Valid @RequestBody ProductRequestDTO updateProductRequestDTO) {
        ProductResponseDTO productResponseDTO = this.productService.updateProductById(id, updateProductRequestDTO);
        ProductWebSocketEvent event =
            new ProductWebSocketEvent(
                    "UPDATE",
                    productResponseDTO
            );

        messagingTemplate.convertAndSend(
                "/topic/products",
                event
        );
        return ApiResponse.success(productResponseDTO);
    }

    @DeleteMapping("/products/{id}")
    public ResponseEntity<ApiResponse<String>> deleteProduct(@PathVariable int id) {
        this.productService.deleteProductById(id);
        ProductWebSocketEvent event =
            new ProductWebSocketEvent(
                    "DELETE",
                    id
            );

        messagingTemplate.convertAndSend(
                "/topic/products",
                event
        );
        return ApiResponse.success("delete successful");
    }
}
