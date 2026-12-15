package Project.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import Project.Model.DTO.Response.ComparisonCellDTO;
import Project.Model.DTO.Response.ComparisonRowDTO;
import Project.Model.DTO.Response.MarketComparisonResponseDTO;
import Project.Model.DTO.Response.MarketplaceOfferDTO;
import Project.Model.DTO.Response.ProductResponseDTO;
import Project.Model.Entity.MarketplaceListing;
import Project.Model.Enum.MarketplacePlatform;
import Project.Repository.MarketplaceListingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class MarketComparisonService {

    private static final Duration CACHE_TTL = Duration.ofMinutes(10);
    private static final String CACHE_KEY_PREFIX = "market:compare:";

    private static final String DISCLAIMER_CATALOG =
            "Giá ProjectSkateBoard lấy đúng trong kho của shop. Giá các sàn TMĐT và shop bán lẻ lấy từ bản ghi đã lưu, có thể chưa phải giá đang bán. Voucher, phí ship và khuyến mãi làm giá thực tế thay đổi — hãy mở link để kiểm tra.";

    private static final String DISCLAIMER_ESTIMATE =
            "Giá ProjectSkateBoard lấy đúng trong kho của shop. Các sàn còn lại chưa có bản ghi giá: khoảng giá (nếu có) là ước lượng của AI, không phải giá realtime. Bấm link để xem giá, voucher và shop đang bán.";

    private static final List<String> NOISE_PHRASES = List.of(
            "so sánh giá", "so sanh gia", "so sánh", "so sanh",
            "đối chiếu", "doi chieu", "giá thị trường", "gia thi truong",
            "thị trường", "thi truong",
            "shopee", "lazada", "tiktok", "tik tok", "tiktok shop", "tiki",
            "adidas việt nam", "adidas viet nam", "nike việt nam", "nike viet nam",
            "supersports", "mixsport", "authentic shoes", "jordan việt nam", "jordan viet nam",
            "myshoes", "kingshoes", "shop bán lẻ", "shop ban le", "bán lẻ", "ban le",
            "projectskateboard", "project skateboard", "sneaker store", "cửa hàng", "cua hang",
            "các sàn", "cac san", "sàn khác", "san khac", "sàn", "san", "khác", "khac",
            "giúp mình", "giup minh", "cho mình", "cho minh", "giúp em", "giup em", "cho em",
            "sản phẩm này", "san pham nay", "đôi này", "doi nay", "mẫu này", "mau nay",
            "giày này", "giay nay", "được không", "duoc khong",
            "bao nhiêu", "bao nhieu", "thế nào", "the nao", "ra sao", "hiện tại", "hien tai",
            "rẻ hơn", "re hon", "đắt hơn", "dat hon", "chênh lệch", "chenh lech",
            "kiểm tra", "kiem tra", "shop ơi", "shop oi", "bạn ơi", "ban oi",
            "giá bán", "gia ban",
            "với", "voi", "trên", "tren", "giữa", "giua", "và", "va", "hoặc", "hoac",
            "giá", "gia", "ở", "nhé", "nhe", "nhỉ", "nhi", "ạ",
            "hãy", "hay", "cho", "xem", "tìm", "tim", "check", "hộ", "ho",
            "giùm", "gium", "nhờ", "nho", "thử", "thu", "đi", "di", "nào", "nao",
            "cần", "can", "muốn", "muon", "mẫu", "mau", "đôi", "doi",
            "chiếc", "chiec", "cái", "cai", "này", "nay", "kia", "đó", "do",
            "giúp", "giup", "mình", "minh", "em", "anh", "chị", "chi", "bạn", "ban",
            "các", "cac", "những", "nhung", "mấy", "may", "ko",
            "marketplace", "shop"
    );

    private final ProductService productService;
    private final MarketplaceListingRepository listingRepository;
    private final GeminiService geminiService;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate stringRedisTemplate;

    public MarketComparisonResponseDTO compare(Integer productId, String userMessage) {
        ProductResponseDTO product = resolveProduct(productId, userMessage);
        if (product == null) {
            return MarketComparisonResponseDTO.builder()
                    .resolved(false)
                    .summary("Mình cần đúng một mẫu trên ProjectSkateBoard để đối chiếu. Bạn mở trang sản phẩm rồi bấm So sánh sàn, hoặc nhắn tên mẫu, ví dụ: \"So sánh Nike Dunk với Shopee, Lazada, Tiki và TikTok Shop\".")
                    .offers(List.of())
                    .build();
        }

        List<MarketplaceListing> listings = listingRepository.findByProduct_Id(product.getId());
        String cacheKey = cacheKey(product, listings);
        MarketComparisonResponseDTO cached = readFromCache(cacheKey);
        if (cached != null) {
            return cached;
        }

        List<MarketplaceOfferDTO> offers = buildOffers(product, listings);
        boolean hasCatalog = offers.stream().anyMatch(offer -> "CATALOG".equals(offer.getSource()));
        String disclaimer = hasCatalog ? DISCLAIMER_CATALOG : DISCLAIMER_ESTIMATE;

        String summary = fallbackSummary(product, offers, hasCatalog);
        String verdict = hasCatalog ? "Đối chiếu theo giá đã lưu" : "Mở sàn để xem giá thật";
        List<ComparisonRowDTO> comparisonRows = List.of();

        try {
            String raw = geminiService.chat(buildPrompt(product, offers, userMessage, hasCatalog));
            JsonNode root = parseJson(raw);
            if (root != null) {
                String aiSummary = root.path("summary").asText("").trim();
                String aiVerdict = root.path("verdict").asText("").trim();
                if (!aiSummary.isBlank()) {
                    summary = aiSummary;
                }
                if (!aiVerdict.isBlank()) {
                    verdict = aiVerdict;
                }
                mergePlatformNotes(offers, root.path("platforms"), product.getPrice(), hasCatalog);
                comparisonRows = parseComparisonRows(root.path("comparisonRows"), offers);
            }
        } catch (Exception e) {
            log.warn("Không gọi được AI để phân tích so sánh sàn: {}", e.getMessage());
        }

        if (comparisonRows.isEmpty()) {
            comparisonRows = buildFallbackComparisonRows(product, offers);
        }
        enrichExtraInfoDefaults(offers, product);

        MarketComparisonResponseDTO response = MarketComparisonResponseDTO.builder()
                .resolved(true)
                .summary(summary)
                .verdict(verdict)
                .disclaimer(disclaimer)
                .product(product)
                .offers(offers)
                .comparisonRows(comparisonRows)
                .build();
        writeToCache(cacheKey, response);
        return response;
    }

    private ProductResponseDTO resolveProduct(Integer productId, String userMessage) {
        if (productId != null) {
            return productService.fetchProductById(productId);
        }
        String keyword = extractKeyword(userMessage);
        if (keyword == null) {
            return null;
        }
        List<ProductResponseDTO> found = productService.searchProducts(keyword, null, null, null, null);
        if (found != null && !found.isEmpty()) {
            if (found.size() == 1) {
                return found.get(0);
            }
            ProductResponseDTO best = ProductMessageMatcher.findBestMatch(found, userMessage, false);
            return best != null ? best : found.get(0);
        }
        return ProductMessageMatcher.findMentionedProduct(productService, userMessage);
    }

    String extractKeyword(String message) {
        if (message == null || message.isBlank()) {
            return null;
        }
        String cleaned = ProductMessageMatcher.stripNoisePhrases(message, NOISE_PHRASES);
        if (cleaned.length() < 2 || ProductMessageMatcher.isOnlyGenericProductWords(cleaned)) {
            return null;
        }
        return cleaned;
    }

    private List<MarketplaceOfferDTO> buildOffers(ProductResponseDTO product, List<MarketplaceListing> listings) {
        Map<MarketplacePlatform, MarketplaceListing> byPlatform = new LinkedHashMap<>();
        for (MarketplaceListing listing : listings) {
            if (listing.getPlatform() != null) {
                byPlatform.putIfAbsent(listing.getPlatform(), listing);
            }
        }

        List<MarketplaceOfferDTO> offers = new ArrayList<>();
        String stock = (product.getQuantity() != null && product.getQuantity() > 0)
                ? "Còn " + product.getQuantity() + " sản phẩm trong kho shop."
                : "Đang tạm hết hàng trên shop.";
        offers.add(MarketplaceOfferDTO.builder()
                .platform("PROJECT_SKATEBOARD")
                .platformLabel("ProjectSkateBoard")
                .price(product.getPrice())
                .listingTitle(product.getName())
                .description(product.getDescription())
                .url("/products/" + product.getId())
                .highlights("Giá niêm yết và đặc điểm sản phẩm của shop. " + stock)
                .source("STORE")
                .matched(true)
                .ours(true)
                .build());

        for (MarketplacePlatform platform : MarketplacePlatform.values()) {
            MarketplaceListing listing = byPlatform.get(platform);
            if (listing != null && listing.getPrice() != null) {
                offers.add(MarketplaceOfferDTO.builder()
                        .platform(platform.name())
                        .platformLabel(platform.getLabel())
                        .price(listing.getPrice())
                        .rating(listing.getRating())
                        .soldCount(listing.getSoldCount())
                        .listingTitle(listing.getListingTitle() != null ? listing.getListingTitle() : product.getName())
                        .description(listing.getDescription())
                        .url(listing.getProductUrl() != null && !listing.getProductUrl().isBlank()
                                ? listing.getProductUrl()
                                : platform.searchUrl(product.getName()))
                        .highlights("Dữ liệu sản phẩm thực tế đã lưu trong hệ thống.")
                        .source("CATALOG")
                        .ours(false)
                        .build());
            } else if (platform.isDefaultVisible()) {
                offers.add(MarketplaceOfferDTO.builder()
                        .platform(platform.name())
                        .platformLabel(platform.getLabel())
                        .listingTitle(product.getName())
                        .url(platform.searchUrl(product.getName()))
                        .highlights("Chưa có bản ghi dữ liệu sàn. Bấm link để tự tìm kiếm trên sàn.")
                        .source("SEARCH")
                        .ours(false)
                        .build());
            }
        }
        return offers;
    }

    private void mergePlatformNotes(List<MarketplaceOfferDTO> offers, JsonNode platforms, Integer ourPrice, boolean hasCatalog) {
        if (platforms == null || !platforms.isArray()) {
            return;
        }
        Map<String, JsonNode> byName = new LinkedHashMap<>();
        for (JsonNode node : platforms) {
            String platform = node.path("platform").asText("").trim().toUpperCase(Locale.ROOT);
            if (!platform.isBlank()) {
                byName.put(platform, node);
            }
        }
        for (MarketplaceOfferDTO offer : offers) {
            if (offer.isOurs()) {
                continue;
            }
            JsonNode node = byName.get(offer.getPlatform());
            if (node == null) {
                continue;
            }
            if (node.has("matched") && !node.get("matched").isNull()) {
                offer.setMatched(node.get("matched").asBoolean());
            }
            String highlights = node.path("highlights").asText("").trim();
            if (!highlights.isBlank()) {
                offer.setHighlights(highlights);
            }
            List<String> matchedPoints = readStringList(node.get("matchedPoints"));
            if (!matchedPoints.isEmpty()) {
                offer.setMatchedPoints(matchedPoints);
            }
            List<String> differences = readStringList(node.get("differences"));
            if (!differences.isEmpty()) {
                offer.setDifferences(differences);
            }
            String extraInfo = node.path("extraInfo").asText("").trim();
            if (!extraInfo.isBlank()) {
                offer.setExtraInfo(extraInfo);
            }
            if ("CATALOG".equals(offer.getSource()) || hasCatalog && offer.getPrice() != null) {
                continue;
            }
            Integer min = readPrice(node.get("priceMin"));
            Integer max = readPrice(node.get("priceMax"));
            if (min == null || max == null || ourPrice == null) {
                continue;
            }
            if (min > max) {
                Integer swap = min;
                min = max;
                max = swap;
            }
            int lowBound = (int) Math.round(ourPrice * 0.35);
            int highBound = ourPrice * 4;
            if (min < lowBound || max > highBound || max - min > ourPrice * 2) {
                continue;
            }
            offer.setPriceMin(min);
            offer.setPriceMax(max);
            offer.setSource("ESTIMATE");
        }
    }

    private Integer readPrice(JsonNode node) {
        if (node == null || node.isNull() || !node.isNumber()) {
            return null;
        }
        long value = node.asLong();
        if (value <= 0 || value > Integer.MAX_VALUE) {
            return null;
        }
        return (int) value;
    }

    private String buildPrompt(
            ProductResponseDTO product,
            List<MarketplaceOfferDTO> offers,
            String userMessage,
            boolean hasCatalog) {
        String brand = product.getBrand() != null ? product.getBrand().getName() : "ProjectSkateBoard";
        String category = product.getCategory() != null ? product.getCategory().getName() : "Không rõ";
        StringBuilder rows = new StringBuilder();
        for (MarketplaceOfferDTO offer : offers) {
            rows.append("- ")
                    .append(offer.getPlatform())
                    .append(" | tiêu đề=").append(offer.getListingTitle() == null ? "" : offer.getListingTitle())
                    .append(" | nguồn=").append(offer.getSource())
                    .append(" | giá=").append(offer.getPrice() == null ? "không có" : offer.getPrice())
                    .append(" | đánh giá=").append(offer.getRating() == null ? "" : offer.getRating())
                    .append(" | đã bán=").append(offer.getSoldCount() == null ? "" : offer.getSoldCount());
            if (offer.getDescription() != null && !offer.getDescription().isBlank()) {
                rows.append(" | thông số/mô tả trên sàn: ").append(offer.getDescription());
            }
            rows.append('\n');
        }

        List<MarketplaceOfferDTO> externalOffers = offers.stream()
                .filter(offer -> !offer.isOurs())
                .toList();
        String externalLabels = externalOffers.stream()
                .map(MarketplaceOfferDTO::getPlatformLabel)
                .reduce((a, b) -> a + ", " + b)
                .orElse("Shopee, Lazada, TikTok Shop");
        String externalCodes = externalOffers.stream()
                .map(offer -> "\"" + offer.getPlatform() + "\"")
                .reduce((a, b) -> a + ", " + b)
                .orElse("\"SHOPEE\", \"LAZADA\", \"TIKTOK_SHOP\"");
        StringBuilder rowPlatformsExample = new StringBuilder();
        StringBuilder platformEntriesExample = new StringBuilder();
        for (int i = 0; i < externalOffers.size(); i++) {
            MarketplaceOfferDTO offer = externalOffers.get(i);
            String comma = (i < externalOffers.size() - 1) ? "," : "";
            rowPlatformsExample.append("        \"")
                    .append(offer.getPlatform())
                    .append("\": {\"value\": \"...\", \"status\": \"MATCH\"}")
                    .append(comma).append('\n');
            platformEntriesExample.append("    {\n")
                    .append("      \"platform\": \"").append(offer.getPlatform()).append("\",\n")
                    .append("      \"matched\": true,\n")
                    .append("      \"priceMin\": null,\n")
                    .append("      \"priceMax\": null,\n")
                    .append("      \"highlights\": \"một câu tóm tắt độ khớp và giá\",\n")
                    .append("      \"matchedPoints\": [\"Khớp công nghệ đệm...\", \"Đúng mã SP...\"],\n")
                    .append("      \"differences\": [\"Khác chất liệu upper...\"],\n")
                    .append("      \"extraInfo\": \"2-3 câu thông tin khác về sản phẩm trên ")
                    .append(offer.getPlatformLabel())
                    .append(" (độ uy tín, đánh giá/lượt bán, lưu ý voucher/phí ship/bảo hành).\"\n")
                    .append("    }").append(comma).append('\n');
        }

        String priceRule = hasCatalog
                ? "Đã có dữ liệu thật CATALOG từ sàn/shop bán lẻ. Không được bịa số khác."
                : "Chưa có giá sàn ngoài. Không được đưa một mức giá exact. Nếu đủ tự tin, đưa priceMin và priceMax (VND, số nguyên) trong khoảng hợp lý quanh giá shop; nếu không chắc thì để null.";

        return """
                Bạn là chuyên gia phân tích và đối chiếu sản phẩm của ProjectSkateBoard.
                Khách muốn so sánh sản phẩm của shop với các sàn TMĐT và shop bán lẻ Việt Nam (%s), đồng thời xem bảng điểm khớp và thông tin khác về sản phẩm trên các kênh đó.

                SẢN PHẨM SHOP (thông số & giá chuẩn của shop):
                - Tên: %s
                - Thương hiệu: %s
                - Danh mục: %s
                - Giá: %s VND
                - Đặc điểm / Mô tả sản phẩm shop: %s

                DỮ LIỆU ĐỐI CHIẾU TỪ CÁC SÀN & SHOP BÁN LẺ:
                %s

                Câu hỏi khách: "%s"

                %s

                QUY TẮC SO SÁNH:
                1. SO KHỚP ĐẶC ĐIỂM (Feature Matching):
                   - Đọc kỹ tiêu đề & thông số/mô tả trên từng kênh (nếu có) để đối chiếu với đặc điểm của shop (mã SP/phiên bản, công nghệ đệm, chất liệu thân, đế ngoài, trọng lượng/drop, phối màu).
                   - Nếu sản phẩm KHÔNG CÙNG PHIÊN BẢN hoặc KHÔNG KHỚP đặc điểm cốt lõi: gán "matched": false, ghi rõ điểm lệch trong "differences" và "highlights".
                   - Nếu sản phẩm TƯƠNG ĐỒNG đặc điểm: gán "matched": true, liệt kê rõ những điểm khớp vào "matchedPoints".
                   - Nếu kênh nào nguồn=SEARCH (chưa có dữ liệu thông số/giá): gán "matched": null, giá trị ô trong bảng là "Chưa có dữ liệu" với status "UNKNOWN".
                2. BẢNG SO SÁNH ĐIỂM KHỚP ("comparisonRows"):
                   - Tạo 4 đến 6 dòng tiêu chí cốt lõi phù hợp nhất với sản phẩm (ví dụ: "Phiên bản / Mã SP", "Công nghệ đệm", "Chất liệu thân (Upper)", "Đế ngoài / Độ bám", "Thông số (Trọng lượng / Drop / Màu)", "Giá niêm yết").
                   - Với mỗi dòng, ghi "ourValue" ngắn gọn (3-10 từ) cho shop ProjectSkateBoard, và cho ĐẦY ĐỦ từng kênh (%s) ghi:
                     * "value": thông tin tương ứng trên kênh đó (ngắn gọn, súc tích)
                     * "status": "MATCH" (khớp hoàn toàn), "PARTIAL" (khớp một phần), "MISMATCH" (khác/thiếu), hoặc "UNKNOWN" (chưa có dữ liệu).
                3. THÔNG TIN KHÁC VỀ SẢN PHẨM ("extraInfo", "matchedPoints", "differences"):
                   - Dưới bảng, hãy tổng hợp vào "extraInfo" (2-3 câu) cho từng kênh gồm: phân loại/tình trạng phiên bản đang bán, đánh giá uy tín (rating/lượt bán nếu có), điểm mạnh/rủi ro hoặc lưu ý về bảo hành, đổi size, voucher/phí ship so với mua tại ProjectSkateBoard.

                Trả về DUY NHẤT JSON:
                {
                  "summary": "3-5 câu tiếng Việt, xưng mình-bạn. Tóm tắt ngắn gọn các điểm khớp chính giữa shop và từng sàn/shop bán lẻ, chênh lệch giá và lời khuyên chọn mua.",
                  "verdict": "một câu ngắn gọn (ví dụ: 'adidas VN & Supersports khớp chuẩn, một số nơi khác bản')",
                  "comparisonRows": [
                    {
                      "criterion": "Phiên bản / Mã SP",
                      "ourValue": "...",
                      "platforms": {
                %s      }
                    }
                  ],
                  "platforms": [
                %s  ]
                }
                """.formatted(
                externalLabels,
                product.getName(),
                brand,
                category,
                product.getPrice() == null ? "Liên hệ" : String.format("%,d", product.getPrice()),
                product.getDescription() == null ? "Chưa có mô tả" : product.getDescription(),
                rows,
                userMessage == null ? "So sánh giá giúp mình" : userMessage,
                priceRule,
                externalCodes,
                rowPlatformsExample,
                platformEntriesExample
        );
    }

    private List<String> readStringList(JsonNode arrayNode) {
        List<String> list = new ArrayList<>();
        if (arrayNode != null && arrayNode.isArray()) {
            for (JsonNode item : arrayNode) {
                String text = item.asText("").trim();
                if (!text.isBlank()) {
                    list.add(text);
                }
            }
        }
        return list;
    }

    private List<ComparisonRowDTO> parseComparisonRows(JsonNode rowsNode, List<MarketplaceOfferDTO> offers) {
        List<ComparisonRowDTO> result = new ArrayList<>();
        if (rowsNode == null || !rowsNode.isArray()) {
            return result;
        }
        List<MarketplaceOfferDTO> externalOffers = offers.stream()
                .filter(offer -> !offer.isOurs())
                .toList();
        for (JsonNode rowNode : rowsNode) {
            String criterion = rowNode.path("criterion").asText("").trim();
            String ourValue = rowNode.path("ourValue").asText("").trim();
            if (criterion.isBlank()) {
                continue;
            }
            Map<String, ComparisonCellDTO> cells = new LinkedHashMap<>();
            JsonNode platformsNode = rowNode.path("platforms");
            for (MarketplaceOfferDTO offer : externalOffers) {
                String platformCode = offer.getPlatform();
                JsonNode cellNode = platformsNode.path(platformCode);
                String val = cellNode.path("value").asText("").trim();
                String status = normalizeStatus(cellNode.path("status").asText("UNKNOWN"));
                if (val.isBlank()) {
                    val = "Chưa rõ";
                    status = "UNKNOWN";
                }
                cells.put(platformCode, ComparisonCellDTO.builder()
                        .value(val)
                        .status(status)
                        .build());
            }
            result.add(ComparisonRowDTO.builder()
                    .criterion(criterion)
                    .ourValue(ourValue.isBlank() ? "—" : ourValue)
                    .platforms(cells)
                    .build());
        }
        return result;
    }

    private String normalizeStatus(String raw) {
        if (raw == null) {
            return "UNKNOWN";
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        return switch (upper) {
            case "MATCH", "MISMATCH", "PARTIAL", "UNKNOWN" -> upper;
            default -> "UNKNOWN";
        };
    }

    private List<ComparisonRowDTO> buildFallbackComparisonRows(ProductResponseDTO product, List<MarketplaceOfferDTO> offers) {
        List<ComparisonRowDTO> rows = new ArrayList<>();

        Map<String, ComparisonCellDTO> titleCells = new LinkedHashMap<>();
        Map<String, ComparisonCellDTO> priceCells = new LinkedHashMap<>();
        Map<String, ComparisonCellDTO> matchCells = new LinkedHashMap<>();
        Map<String, ComparisonCellDTO> ratingCells = new LinkedHashMap<>();

        for (MarketplaceOfferDTO offer : offers) {
            if (offer.isOurs()) {
                continue;
            }
            String key = offer.getPlatform();
            boolean hasCatalog = "CATALOG".equals(offer.getSource());

            String titleStatus = !hasCatalog ? "UNKNOWN"
                    : Boolean.TRUE.equals(offer.getMatched()) ? "MATCH"
                    : Boolean.FALSE.equals(offer.getMatched()) ? "MISMATCH" : "PARTIAL";
            titleCells.put(key, ComparisonCellDTO.builder()
                    .value(hasCatalog && offer.getListingTitle() != null ? offer.getListingTitle() : "Tìm theo tên SP")
                    .status(titleStatus)
                    .build());

            String priceText;
            String priceStatus;
            if (offer.getPrice() != null) {
                priceText = String.format("%,d đ", offer.getPrice());
                priceStatus = (product.getPrice() != null && offer.getPrice().equals(product.getPrice()))
                        ? "MATCH"
                        : "PARTIAL";
            } else if (offer.getPriceMin() != null && offer.getPriceMax() != null) {
                priceText = String.format("%,d – %,d đ", offer.getPriceMin(), offer.getPriceMax());
                priceStatus = "PARTIAL";
            } else {
                priceText = "Mở sàn xem giá";
                priceStatus = "UNKNOWN";
            }
            priceCells.put(key, ComparisonCellDTO.builder().value(priceText).status(priceStatus).build());

            String matchText = Boolean.TRUE.equals(offer.getMatched())
                    ? "Khớp đặc điểm"
                    : Boolean.FALSE.equals(offer.getMatched()) ? "Khác phiên bản / thiếu thông số"
                    : "Chưa có dữ liệu đối chiếu";
            String matchStatus = Boolean.TRUE.equals(offer.getMatched()) ? "MATCH"
                    : Boolean.FALSE.equals(offer.getMatched()) ? "MISMATCH" : "UNKNOWN";
            matchCells.put(key, ComparisonCellDTO.builder().value(matchText).status(matchStatus).build());

            String ratingText = (offer.getRating() != null || offer.getSoldCount() != null)
                    ? ((offer.getRating() != null ? offer.getRating() + "★" : "")
                    + (offer.getSoldCount() != null ? " · " + offer.getSoldCount() + " đã bán" : "")).trim()
                    : "Chưa có số liệu";
            ratingCells.put(key, ComparisonCellDTO.builder()
                    .value(ratingText)
                    .status(hasCatalog ? "PARTIAL" : "UNKNOWN")
                    .build());
        }

        rows.add(ComparisonRowDTO.builder()
                .criterion("Tên / Phiên bản")
                .ourValue(product.getName())
                .platforms(titleCells)
                .build());
        rows.add(ComparisonRowDTO.builder()
                .criterion("Giá bán")
                .ourValue(product.getPrice() != null ? String.format("%,d đ", product.getPrice()) : "Liên hệ")
                .platforms(priceCells)
                .build());
        rows.add(ComparisonRowDTO.builder()
                .criterion("Mức độ khớp thông số")
                .ourValue("Chuẩn chính hãng tại shop")
                .platforms(matchCells)
                .build());
        rows.add(ComparisonRowDTO.builder()
                .criterion("Đánh giá & Lượt bán")
                .ourValue(product.getQuantity() != null ? "Sẵn kho (" + product.getQuantity() + " đôi)" : "Sẵn kho")
                .platforms(ratingCells)
                .build());
        return rows;
    }

    private void enrichExtraInfoDefaults(List<MarketplaceOfferDTO> offers, ProductResponseDTO product) {
        for (MarketplaceOfferDTO offer : offers) {
            if (offer.isOurs()) {
                continue;
            }
            if (offer.getExtraInfo() == null || offer.getExtraInfo().isBlank()) {
                if ("CATALOG".equals(offer.getSource()) && offer.getDescription() != null && !offer.getDescription().isBlank()) {
                    StringBuilder sb = new StringBuilder(offer.getDescription());
                    if (offer.getPrice() != null && product.getPrice() != null) {
                        int diff = offer.getPrice() - product.getPrice();
                        if (diff < 0) {
                            sb.append(" Giá niêm yết thấp hơn shop ").append(String.format("%,d đ", Math.abs(diff))).append(" (chưa tính phí ship/voucher).");
                        } else if (diff > 0) {
                            sb.append(" Giá niêm yết cao hơn shop ").append(String.format("%,d đ", diff)).append(".");
                        } else {
                            sb.append(" Bằng giá niêm yết tại shop.");
                        }
                    }
                    offer.setExtraInfo(sb.toString());
                } else {
                    offer.setExtraInfo("Chưa có dữ liệu chi tiết từ " + offer.getPlatformLabel() + ". Bạn có thể bấm link để kiểm tra shop bán, đánh giá người mua, voucher và phí vận chuyển thực tế.");
                }
            }
        }
    }

    private JsonNode parseJson(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return null;
        }
        String clean = rawText.trim();
        if (clean.startsWith("```json")) {
            clean = clean.substring(7);
        } else if (clean.startsWith("```")) {
            clean = clean.substring(3);
        }
        if (clean.endsWith("```")) {
            clean = clean.substring(0, clean.length() - 3);
        }
        clean = clean.trim();
        int start = clean.indexOf('{');
        int end = clean.lastIndexOf('}');
        if (start >= 0 && end > start) {
            clean = clean.substring(start, end + 1);
        }
        try {
            return objectMapper.readTree(clean);
        } catch (Exception e) {
            log.warn("Không đọc được JSON so sánh sàn: {}", e.getMessage());
            return null;
        }
    }

    private String fallbackSummary(ProductResponseDTO product, List<MarketplaceOfferDTO> offers, boolean hasCatalog) {
        String price = product.getPrice() == null ? "liên hệ" : String.format("%,d đ", product.getPrice());
        String externalLabels = offers.stream()
                .filter(offer -> !offer.isOurs())
                .map(MarketplaceOfferDTO::getPlatformLabel)
                .reduce((a, b) -> a + ", " + b)
                .orElse("Shopee, Lazada, TikTok Shop");
        if (hasCatalog) {
            return "Mình đối chiếu " + product.getName() + " giá " + price
                    + " trên ProjectSkateBoard với bản ghi " + externalLabels + " đang lưu. Bạn mở từng link để xem voucher và phí ship trước khi chốt.";
        }
        return "Mình lấy giá " + product.getName() + " trên ProjectSkateBoard là " + price
                + ". " + externalLabels + " chưa có bản ghi giá trong hệ thống, nên mình để link tìm đúng mẫu để bạn xem giá đang bán.";
    }

    private String cacheKey(ProductResponseDTO product, List<MarketplaceListing> listings) {
        StringBuilder key = new StringBuilder(CACHE_KEY_PREFIX)
                .append(product.getId())
                .append("|STORE:")
                .append(product.getPrice());
        for (MarketplaceListing listing : listings) {
            key.append('|')
                    .append(listing.getPlatform())
                    .append(':')
                    .append(listing.getPrice());
        }
        return key.toString();
    }

    private MarketComparisonResponseDTO readFromCache(String cacheKey) {
        if (stringRedisTemplate == null) {
            return null;
        }
        try {
            String cachedJson = stringRedisTemplate.opsForValue().get(cacheKey);
            if (cachedJson == null || cachedJson.isBlank()) {
                log.info("MarketComparison Redis cache MISS: key={}", cacheKey);
                return null;
            }
            MarketComparisonResponseDTO cached = objectMapper.readValue(cachedJson, MarketComparisonResponseDTO.class);
            log.info("MarketComparison Redis cache HIT: key={}", cacheKey);
            return cached;
        } catch (Exception e) {
            log.warn("Không đọc được cache Redis cho key {}: {}", cacheKey, e.getMessage());
            return null;
        }
    }

    private void writeToCache(String cacheKey, MarketComparisonResponseDTO response) {
        if (stringRedisTemplate == null || response == null) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(response);
            stringRedisTemplate.opsForValue().set(cacheKey, json, CACHE_TTL);
            log.info("MarketComparison Redis cache SAVED: key={}, ttl={}m", cacheKey, CACHE_TTL.toMinutes());
        } catch (Exception e) {
            log.warn("Không ghi được cache Redis cho key {}: {}", cacheKey, e.getMessage());
        }
    }
}
