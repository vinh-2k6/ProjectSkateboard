package Project.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import com.fasterxml.jackson.databind.ObjectMapper;

import Project.Model.DTO.Response.MarketComparisonResponseDTO;
import Project.Model.DTO.Response.MarketplaceOfferDTO;
import Project.Model.DTO.Response.ProductResponseDTO;
import Project.Model.Entity.MarketplaceListing;
import Project.Model.Enum.MarketplacePlatform;
import Project.Repository.MarketplaceListingRepository;

@ExtendWith(MockitoExtension.class)
class MarketComparisonServiceTest {

    @Mock
    private ProductService productService;

    @Mock
    private MarketplaceListingRepository listingRepository;

    @Mock
    private GeminiService geminiService;

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private MarketComparisonService service;

    @BeforeEach
    void setUp() {
        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        service = new MarketComparisonService(
                productService,
                listingRepository,
                geminiService,
                new ObjectMapper(),
                stringRedisTemplate
        );
    }

    @Test
    void compare_shouldKeepStorePriceAndEstimateMissingPlatforms() {
        ProductResponseDTO product = sampleProduct();
        when(productService.fetchProductById(1)).thenReturn(product);
        when(listingRepository.findByProduct_Id(1)).thenReturn(List.of());
        when(geminiService.chat(anyString())).thenReturn("""
                {
                  "summary": "Giá shop là 2.500.000đ, bạn nên mở Shopee để đối chiếu voucher.",
                  "verdict": "Mở link sàn để chốt giá",
                  "platforms": [
                    {"platform": "SHOPEE", "priceMin": 2400000, "priceMax": 2800000, "highlights": "Nhiều voucher"},
                    {"platform": "LAZADA", "priceMin": 100, "priceMax": 200, "highlights": "Khoảng giá không hợp lệ"},
                    {"platform": "TIKTOK_SHOP", "priceMin": null, "priceMax": null, "highlights": "Xem hàng chính hãng"}
                  ]
                }
                """);

        MarketComparisonResponseDTO result = service.compare(1, "So sánh với Shopee");

        assertThat(result.isResolved()).isTrue();
        assertThat(result.getSummary()).contains("2.500.000");
        assertThat(result.getOffers()).hasSize(4);
        assertThat(result.getComparisonRows()).isNotEmpty();

        MarketplaceOfferDTO ours = result.getOffers().get(0);
        assertThat(ours.isOurs()).isTrue();
        assertThat(ours.getPrice()).isEqualTo(2_500_000);
        assertThat(ours.getSource()).isEqualTo("STORE");

        MarketplaceOfferDTO shopee = offer(result, "SHOPEE");
        assertThat(shopee.getSource()).isEqualTo("ESTIMATE");
        assertThat(shopee.getPriceMin()).isEqualTo(2_400_000);
        assertThat(shopee.getPriceMax()).isEqualTo(2_800_000);
        assertThat(shopee.getUrl()).contains("shopee.vn");
        assertThat(shopee.getHighlights()).isEqualTo("Nhiều voucher");

        MarketplaceOfferDTO lazada = offer(result, "LAZADA");
        assertThat(lazada.getSource()).isEqualTo("SEARCH");
        assertThat(lazada.getPriceMin()).isNull();
        assertThat(lazada.getUrl()).contains("lazada.vn");
    }

    @Test
    void compare_shouldPreferSavedListingOverAiPrice() {
        ProductResponseDTO product = sampleProduct();
        MarketplaceListing listing = new MarketplaceListing();
        listing.setPlatform(MarketplacePlatform.SHOPEE);
        listing.setPrice(2_100_000);
        listing.setDescription("Giày da thật, đế chống trượt");
        listing.setRating(4.9);
        listing.setSoldCount(120);
        listing.setProductUrl("https://shopee.vn/nike-dunk");

        when(productService.fetchProductById(1)).thenReturn(product);
        when(listingRepository.findByProduct_Id(1)).thenReturn(List.of(listing));
        when(geminiService.chat(anyString())).thenReturn("""
                {
                  "summary": "Shopee đang lưu 2.100.000đ.",
                  "verdict": "Shopee thấp hơn giá shop trong dữ liệu đã lưu",
                  "platforms": [
                    {"platform": "SHOPEE", "priceMin": 900000, "priceMax": 950000, "highlights": "Shop Mall, 4.9 sao"}
                  ]
                }
                """);

        MarketComparisonResponseDTO result = service.compare(1, "So sánh Shopee");

        MarketplaceOfferDTO shopee = offer(result, "SHOPEE");
        assertThat(shopee.getSource()).isEqualTo("CATALOG");
        assertThat(shopee.getPrice()).isEqualTo(2_100_000);
        assertThat(shopee.getPriceMin()).isNull();
        assertThat(shopee.getDescription()).isEqualTo("Giày da thật, đế chống trượt");
        assertThat(shopee.getUrl()).isEqualTo("https://shopee.vn/nike-dunk");
        assertThat(shopee.getHighlights()).isEqualTo("Shop Mall, 4.9 sao");
        assertThat(result.getDisclaimer()).contains("bản ghi đã lưu");
    }

    @Test
    void compare_shouldAskForProductWhenNameIsMissing() {
        MarketComparisonResponseDTO result = service.compare(null, "So sánh giá với Shopee");

        assertThat(result.isResolved()).isFalse();
        assertThat(result.getSummary()).contains("một mẫu");
        verify(productService, times(0)).searchProducts(anyString(), isNull(), isNull(), isNull(), isNull());
    }

    @Test
    void compare_shouldSearchCatalogWhenMessageNamesAProduct() {
        ProductResponseDTO product = sampleProduct();
        when(productService.searchProducts(eq("nike dunk"), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(List.of(product));
        when(listingRepository.findByProduct_Id(1)).thenReturn(List.of());
        when(geminiService.chat(anyString())).thenThrow(new RuntimeException("gemini down"));

        MarketComparisonResponseDTO result = service.compare(null, "So sánh Nike Dunk với Shopee");

        assertThat(result.isResolved()).isTrue();
        assertThat(result.getProduct().getName()).isEqualTo("Nike Dunk Low");
        assertThat(result.getSummary()).contains("Nike Dunk Low");
        assertThat(offer(result, "TIKTOK_SHOP").getUrl()).contains("tiktok.com");
        assertThat(result.getOffers()).allMatch(offer -> offer.getPrice() == null || offer.isOurs());
    }

    @Test
    void compare_shouldNotCorruptProductNamesContainingOOrVaAndShouldStripFillerWords() {
        ProductResponseDTO supernova = new ProductResponseDTO();
        supernova.setId(9);
        supernova.setName("Giày chạy bộ adidas Supernova Rise 3");
        supernova.setPrice(3_800_000);
        supernova.setQuantity(5);

        when(productService.searchProducts(eq("giày chạy bộ adidas supernova rise 3"), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(List.of(supernova));
        when(listingRepository.findByProduct_Id(9)).thenReturn(List.of());
        when(geminiService.chat(anyString())).thenThrow(new RuntimeException("gemini down"));

        MarketComparisonResponseDTO result = service.compare(
                null,
                "hãy so sánh giày chạy bộ adidas supernova rise 3 với các sàn khác"
        );

        assertThat(result.isResolved()).isTrue();
        assertThat(result.getProduct().getId()).isEqualTo(9);
        assertThat(result.getProduct().getName()).isEqualTo("Giày chạy bộ adidas Supernova Rise 3");
    }

    @Test
    void compare_shouldFallbackToTokenMatchingWhenDirectSearchMisses() {
        ProductResponseDTO supernova = new ProductResponseDTO();
        supernova.setId(9);
        supernova.setName("Giày chạy bộ adidas Supernova Rise 3");
        supernova.setPrice(3_800_000);
        supernova.setQuantity(5);

        when(productService.searchProducts(eq("giày adidas supernova rise 3"), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(List.of());
        when(productService.searchProducts(isNull(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(List.of(sampleProduct(), supernova));
        when(listingRepository.findByProduct_Id(9)).thenReturn(List.of());
        when(geminiService.chat(anyString())).thenThrow(new RuntimeException("gemini down"));

        MarketComparisonResponseDTO result = service.compare(
                null,
                "so sánh giày adidas supernova rise 3 với các sàn khác"
        );

        assertThat(result.isResolved()).isTrue();
        assertThat(result.getProduct().getId()).isEqualTo(9);
    }

    @Test
    void compare_shouldReuseCachedResult() {
        ProductResponseDTO product = sampleProduct();
        when(productService.fetchProductById(1)).thenReturn(product);
        when(listingRepository.findByProduct_Id(1)).thenReturn(List.of());
        when(geminiService.chat(anyString())).thenReturn("""
                {"summary": "Đã đối chiếu.", "verdict": "Xem link", "platforms": []}
                """);

        AtomicReference<String> storedJson = new AtomicReference<>();
        when(valueOperations.get(anyString())).thenAnswer(invocation -> storedJson.get());
        doAnswer(invocation -> {
            storedJson.set(invocation.getArgument(1));
            return null;
        }).when(valueOperations).set(anyString(), anyString(), any(Duration.class));

        MarketComparisonResponseDTO first = service.compare(1, "So sánh");
        MarketComparisonResponseDTO second = service.compare(1, "So sánh lần nữa");

        verify(geminiService, times(1)).chat(anyString());
        verify(valueOperations).set(contains("market:compare:1|STORE:2500000"), anyString(), eq(Duration.ofMinutes(10)));
        assertThat(second.getSummary()).isEqualTo(first.getSummary());
        assertThat(second.getOffers()).hasSameSizeAs(first.getOffers());
    }

    @Test
    void compare_shouldFallbackToGeminiWhenRedisThrows() {
        ProductResponseDTO product = sampleProduct();
        when(productService.fetchProductById(1)).thenReturn(product);
        when(listingRepository.findByProduct_Id(1)).thenReturn(List.of());
        when(stringRedisTemplate.opsForValue()).thenThrow(new RuntimeException("Redis down"));
        when(geminiService.chat(anyString())).thenReturn("""
                {"summary": "Vẫn chạy khi Redis tắt.", "verdict": "OK", "platforms": []}
                """);

        MarketComparisonResponseDTO result = service.compare(1, "So sánh");

        assertThat(result.isResolved()).isTrue();
        assertThat(result.getSummary()).isEqualTo("Vẫn chạy khi Redis tắt.");
        verify(geminiService, times(1)).chat(anyString());
    }

    @Test
    void compare_shouldParseComparisonRowsAndExtraPlatformInfo() {
        ProductResponseDTO product = sampleProduct();
        MarketplaceListing shopeeListing = new MarketplaceListing();
        shopeeListing.setPlatform(MarketplacePlatform.SHOPEE);
        shopeeListing.setListingTitle("Nike Dunk Low Panda Mall");
        shopeeListing.setPrice(2_450_000);
        shopeeListing.setRating(4.9);
        shopeeListing.setSoldCount(320);
        shopeeListing.setDescription("Da thật toàn phần, đế cao su bám đường");

        when(productService.fetchProductById(1)).thenReturn(product);
        when(listingRepository.findByProduct_Id(1)).thenReturn(List.of(shopeeListing));
        when(geminiService.chat(anyString())).thenReturn("""
                {
                  "summary": "Shopee khớp chất liệu da thật với shop.",
                  "verdict": "Shopee khớp thông số",
                  "comparisonRows": [
                    {
                      "criterion": "Chất liệu thân",
                      "ourValue": "Da thật",
                      "platforms": {
                        "SHOPEE": {"value": "Da thật toàn phần", "status": "MATCH"},
                        "LAZADA": {"value": "Chưa có dữ liệu", "status": "UNKNOWN"},
                        "TIKTOK_SHOP": {"value": "Chưa có dữ liệu", "status": "UNKNOWN"}
                      }
                    }
                  ],
                  "platforms": [
                    {
                      "platform": "SHOPEE",
                      "matched": true,
                      "highlights": "Khớp chất liệu da thật, giá thấp hơn nhẹ.",
                      "matchedPoints": ["Khớp chất liệu da thật", "Đúng mẫu Nike Dunk Low"],
                      "differences": [],
                      "extraInfo": "Shop Mall đạt 4.9 sao với 320 lượt bán; cần lưu ý phí ship và chính sách đổi size trên sàn."
                    }
                  ]
                }
                """);

        MarketComparisonResponseDTO result = service.compare(1, "So sánh Shopee");

        assertThat(result.getComparisonRows()).hasSize(1);
        assertThat(result.getComparisonRows().get(0).getCriterion()).isEqualTo("Chất liệu thân");
        assertThat(result.getComparisonRows().get(0).getPlatforms().get("SHOPEE").getStatus()).isEqualTo("MATCH");

        MarketplaceOfferDTO shopee = offer(result, "SHOPEE");
        assertThat(shopee.getMatched()).isTrue();
        assertThat(shopee.getMatchedPoints()).containsExactly("Khớp chất liệu da thật", "Đúng mẫu Nike Dunk Low");
        assertThat(shopee.getExtraInfo()).contains("4.9 sao");
    }

    @Test
    void compare_shouldIncludeSavedVietnameseRetailShopsWithoutAddingEmptyRetailers() {
        ProductResponseDTO product = sampleProduct();
        MarketplaceListing supersports = new MarketplaceListing();
        supersports.setPlatform(MarketplacePlatform.SUPERSPORTS);
        supersports.setListingTitle("Supersports VN | Nike Dunk Low Chính Hãng");
        supersports.setPrice(2_450_000);
        supersports.setRating(4.8);
        supersports.setSoldCount(90);
        supersports.setDescription("Da thật cao cấp, bảo hành 6 tháng");

        MarketplaceListing authentic = new MarketplaceListing();
        authentic.setPlatform(MarketplacePlatform.AUTHENTIC_SHOES);
        authentic.setListingTitle("Authentic Shoes | Nike Dunk Low");
        authentic.setPrice(2_390_000);
        authentic.setRating(4.9);
        authentic.setSoldCount(55);
        authentic.setDescription("Da thật chính hãng fullbox");

        when(productService.fetchProductById(1)).thenReturn(product);
        when(listingRepository.findByProduct_Id(1)).thenReturn(List.of(supersports, authentic));
        when(geminiService.chat(anyString())).thenReturn("""
                {
                  "summary": "Supersports và Authentic Shoes đều có dữ liệu khớp.",
                  "verdict": "Khớp chuẩn hãng",
                  "comparisonRows": [
                    {
                      "criterion": "Chất liệu",
                      "ourValue": "Da thật",
                      "platforms": {
                        "SHOPEE": {"value": "Chưa có dữ liệu", "status": "UNKNOWN"},
                        "LAZADA": {"value": "Chưa có dữ liệu", "status": "UNKNOWN"},
                        "TIKTOK_SHOP": {"value": "Chưa có dữ liệu", "status": "UNKNOWN"},
                        "SUPERSPORTS": {"value": "Da thật cao cấp", "status": "MATCH"},
                        "AUTHENTIC_SHOES": {"value": "Da thật fullbox", "status": "MATCH"}
                      }
                    }
                  ],
                  "platforms": []
                }
                """);

        MarketComparisonResponseDTO result = service.compare(1, "So sánh với Supersports và Authentic Shoes");

        assertThat(result.getOffers()).extracting(MarketplaceOfferDTO::getPlatform)
                .containsExactly("PROJECT_SKATEBOARD", "SHOPEE", "LAZADA", "TIKTOK_SHOP", "SUPERSPORTS", "AUTHENTIC_SHOES");
        assertThat(offer(result, "SUPERSPORTS").getSource()).isEqualTo("CATALOG");
        assertThat(offer(result, "AUTHENTIC_SHOES").getPlatformLabel()).isEqualTo("Authentic Shoes");
        assertThat(result.getComparisonRows().get(0).getPlatforms()).containsKeys("SUPERSPORTS", "AUTHENTIC_SHOES");
    }

    private ProductResponseDTO sampleProduct() {
        ProductResponseDTO product = new ProductResponseDTO();
        product.setId(1);
        product.setName("Nike Dunk Low");
        product.setDescription("Da thật");
        product.setPrice(2_500_000);
        product.setQuantity(4);
        return product;
    }

    private MarketplaceOfferDTO offer(MarketComparisonResponseDTO result, String platform) {
        return result.getOffers().stream()
                .filter(item -> platform.equals(item.getPlatform()))
                .findFirst()
                .orElseThrow();
    }
}
