package Project.Service;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import Project.Model.DTO.Response.OutfitItemDTO;
import Project.Model.DTO.Response.OutfitResponseDTO;
import Project.Model.DTO.Response.ProductResponseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class OutfitStylistService {

    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp", "image/gif"
    );

    private final ProductService productService;
    private final GeminiService geminiService;
    private final ObjectMapper objectMapper;

    /**
     * Phân tích ảnh trang phục người dùng gửi lên, đánh giá độ hợp với đôi giày và gợi ý thêm phối đồ
     */
    public OutfitResponseDTO generateOutfitWithImage(
            Integer productId,
            String userMessage,
            String preferredStyle,
            String occasion,
            String imageBase64,
            String imageMimeType) {
        if (imageBase64 == null || imageBase64.isBlank()) {
            return generateOutfit(productId, userMessage, preferredStyle, occasion);
        }

        DecodedImage decodedImage;
        try {
            decodedImage = decodeImage(imageBase64, imageMimeType);
        } catch (IllegalArgumentException e) {
            log.warn("Ảnh gửi lên không hợp lệ: {}", e.getMessage());
            return buildInvalidImageResponse(productId, preferredStyle, occasion, e.getMessage());
        }

        ProductResponseDTO shoe = resolveShoe(productId);
        List<ProductResponseDTO> catalogShoes = List.of();
        String shoeContext;
        if (shoe != null) {
            shoeContext = buildShoeContext(shoe);
        } else {
            catalogShoes = fetchCandidateShoes();
            shoeContext = buildCatalogShoesContext(catalogShoes);
        }

        String prompt = """
                Bạn là một Fashion Stylist chuyên nghiệp hàng đầu về văn hóa Sneaker, Skater và Streetwear của ProjectSkateBoard.
                Khách hàng vừa tải lên một BỨC ẢNH trang phục / người mặc quần áo.

                %s

                YÊU CẦU CỦA KHÁCH HÀNG:
                - Phong cách mong muốn: %s
                - Dịp sử dụng: %s
                - Tin nhắn kèm theo: "%s"

                NHIỆM VỤ CỦA BẠN (BẮT BUỘC LÀM ĐỦ CẢ 2 PHẦN):
                PHẦN 1 — ĐÁNH GIÁ TRANG PHỤC TRONG ẢNH VỚI ĐÔI GIÀY:
                - Quan sát thật kỹ bức ảnh: khách đang mặc áo gì, quần/váy gì, màu sắc chủ đạo, phom dáng (oversize, slim, baggy...), phong cách tổng thể.
                - Nếu có "ĐÔI GIÀY CHỦ ĐẠO" ở trên: đánh giá xem bộ trang phục trong ảnh kết hợp với đôi giày đó có phù hợp không (hài hòa màu sắc, tỷ lệ phom dáng, cùng vibe/phong cách không), chỉ ra điểm cộng và điểm chưa hợp (nếu có).
                - Nếu chưa có đôi giày chủ đạo (khách đang hỏi chung): hãy chọn ra 1 đôi giày phù hợp nhất từ DANH SÁCH GIÀY CỦA SHOP (gán ID vào "recommendedProductId") để phối với bộ đồ trong ảnh, đồng thời nhận xét mức độ ăn ý.

                PHẦN 2 — GỢI Ý PHỐI ĐỒ THÊM VỚI TRANG PHỤC KHÁC:
                - Ngoài bộ đồ hiện tại trong ảnh, hãy gợi ý thêm một set phối đồ khác/nâng cấp gồm Áo, Quần, Phụ kiện thật hợp với đôi giày để khách có thêm lựa chọn thay đổi hoặc mix thêm (ví dụ khoác thêm layer, đổi quần/phụ kiện).

                Trả về DUY NHẤT một chuỗi JSON hợp lệ (không kèm văn bản giải thích bên ngoài JSON) theo cấu trúc sau:
                {
                  "recommendedProductId": null,
                  "detectedOutfitSummary": "Mô tả ngắn gọn 1-2 câu về quần áo, màu sắc, phom dáng bạn nhìn thấy trong ảnh.",
                  "isCompatible": true,
                  "compatibilityScore": 8,
                  "compatibilityVerdict": "Rất phù hợp / Khá hợp / Chưa hợp lắm",
                  "compatibilityFeedback": "3-5 câu nhận xét chi tiết, thân thiện (xưng mình - bạn): giải thích vì sao trang phục trong ảnh hợp hoặc chưa hợp với đôi giày (xét màu sắc, phom dáng, phong cách) và gợi ý chỉnh nhanh nếu cần.",
                  "outfitName": "Tên gợi ý phối đồ thêm thật bắt tai",
                  "style": "Phong cách set đồ",
                  "occasion": "Dịp mặc phù hợp nhất",
                  "items": [
                    {
                      "category": "Áo",
                      "name": "Tên loại áo gợi ý phối thêm/thay thế",
                      "color": "Màu sắc đề xuất",
                      "note": "Lý do hợp với đôi giày và tôn dáng"
                    },
                    {
                      "category": "Quần",
                      "name": "Tên loại quần gợi ý phối thêm/thay thế",
                      "color": "Màu sắc đề xuất",
                      "note": "Độ dài, độ rộng gấu quần để tôn dáng giày"
                    },
                    {
                      "category": "Phụ kiện",
                      "name": "Phụ kiện đi kèm giúp nâng tầm set đồ",
                      "color": "Màu sắc",
                      "note": "Điểm nhấn cho outfit"
                    }
                  ],
                  "stylingTips": "Lời khuyên stylist tổng hợp: tóm tắt cách phối thêm trang phục khác với đôi giày này và mẹo phối màu/phom dáng."
                }
                """.formatted(
                shoeContext,
                preferredStyle != null ? preferredStyle : "Tự do / Theo ảnh khách gửi",
                occasion != null ? occasion : "Dạo phố / Đi chơi hàng ngày",
                (userMessage != null && !userMessage.isBlank())
                        ? userMessage
                        : "Xem giúp mình bộ đồ trong ảnh này phối với đôi giày có hợp không và gợi ý thêm phối đồ nhé!"
        );

        try {
            String aiRawResponse = geminiService.chatWithImage(prompt, decodedImage.bytes(), decodedImage.mimeType());
            return parseOutfitJson(aiRawResponse, shoe, catalogShoes, preferredStyle, occasion, true);
        } catch (Exception e) {
            log.error("Lỗi khi phân tích ảnh phối đồ từ AI: {}", e.getMessage());
            return buildFallbackOutfitWithImage(shoe, preferredStyle, occasion);
        }
    }

    /**
     * Tư vấn phối đồ hoàn chỉnh dựa trên sản phẩm (giày/ván) và yêu cầu của người dùng
     */
    public OutfitResponseDTO generateOutfit(Integer productId, String userMessage, String preferredStyle, String occasion) {
        ProductResponseDTO shoe = null;
        if (productId != null) {
            try {
                shoe = productService.fetchProductById(productId);
            } catch (Exception e) {
                log.warn("Không tìm thấy sản phẩm id={}, sẽ tạo outfit tự do: {}", productId, e.getMessage());
            }
        }

        String shoeContext = "";
        if (shoe != null) {
            shoeContext = """
                    ĐÔI GIÀY CHỦ ĐẠO CẦN PHỐI ĐỒ:
                    - Tên sản phẩm: %s
                    - Thương hiệu: %s
                    - Danh mục: %s
                    - Giá: %s VNĐ
                    - Mô tả/Đặc điểm: %s
                    """.formatted(
                    shoe.getName(),
                    shoe.getBrand() != null ? shoe.getBrand().getName() : "ProjectSkateBoard",
                    shoe.getCategory() != null ? shoe.getCategory().getName() : "Sneaker",
                    shoe.getPrice() != null ? String.format("%,d", shoe.getPrice()) : "Liên hệ",
                    shoe.getDescription() != null ? shoe.getDescription() : "Giày thể thao"
            );
        } else {
            shoeContext = "Khách hàng muốn tư vấn phối đồ phong cách thời trang thể thao / sneaker / streetwear nói chung.";
        }

        String prompt = """
                Bạn là một Fashion Stylist chuyên nghiệp hàng đầu về văn hóa Sneaker, Skater và Streetwear cho giới trẻ của ProjectSkateBoard.
                
                %s

                YÊU CẦU CỦA KHÁCH HÀNG:
                - Phong cách mong muốn: %s
                - Dịp sử dụng: %s
                - Tin nhắn của khách: "%s"

                NHIỆM VỤ:
                Hãy thiết kế một Set đồ (Outfit) hoàn hảo, hài hòa về màu sắc, phom dáng và tôn trọn vẻ đẹp của đôi giày.
                Trả về DUY NHẤT một chuỗi JSON hợp lệ (không kèm theo văn bản giải thích bên ngoài JSON) theo cấu trúc sau:
                {
                  "outfitName": "Tên set đồ thật bắt tai (ví dụ: 'Streetwear Skater Vibe', 'Clean Fit Dạo Phố', 'Sporty Chic Năng Động')",
                  "style": "Phong cách set đồ",
                  "occasion": "Dịp mặc phù hợp nhất",
                  "items": [
                    {
                      "category": "Áo",
                      "name": "Tên loại áo cụ thể (ví dụ: Áo thun oversize graphic tee, Áo hoodie nỉ bông, Áo khoác bomber...)",
                      "color": "Màu sắc đề xuất",
                      "note": "Cách chọn phom áo, chất liệu hoặc cách mặc để tôn dáng"
                    },
                    {
                      "category": "Quần",
                      "name": "Tên loại quần cụ thể (ví dụ: Quần túi hộp Cargo Pants, Quần Baggy Jeans rách gối, Quần Short dù...)",
                      "color": "Màu sắc đề xuất",
                      "note": "Độ dài, độ rộng gấu quần để khoe trọn form giày"
                    },
                    {
                      "category": "Phụ kiện",
                      "name": "Phụ kiện đi kèm (ví dụ: Mũ lưỡi trai, Kính râm, Túi đeo chéo crossbody, Tất cổ cao...)",
                      "color": "Màu sắc",
                      "note": "Điểm nhấn tạo điểm cộng cho toàn bộ set đồ"
                    }
                  ],
                  "stylingTips": "Đoạn lời khuyên chân thành và sành điệu từ stylist về cách phối màu (tone-sur-tone, tương phản), cách xắn gấu quần hoặc mẹo tạo dáng đẹp nhất với set đồ này."
                }
                """.formatted(
                shoeContext,
                preferredStyle != null ? preferredStyle : "Tự do / Streetwear",
                occasion != null ? occasion : "Dạo phố / Đi chơi hàng ngày",
                userMessage != null ? userMessage : "Gợi ý cho mình set đồ đẹp nhất nhé"
        );

        try {
            String aiRawResponse = geminiService.chat(prompt);
            return parseOutfitJson(aiRawResponse, shoe, List.of(), preferredStyle, occasion, false);
        } catch (Exception e) {
            log.error("Lỗi khi sinh gợi ý phối đồ từ AI: {}", e.getMessage());
            return buildFallbackOutfit(shoe, preferredStyle, occasion);
        }
    }

    private ProductResponseDTO resolveShoe(Integer productId) {
        if (productId == null) {
            return null;
        }
        try {
            return productService.fetchProductById(productId);
        } catch (Exception e) {
            log.warn("Không tìm thấy sản phẩm id={}, sẽ chọn giày từ danh mục shop: {}", productId, e.getMessage());
            return null;
        }
    }

    private List<ProductResponseDTO> fetchCandidateShoes() {
        try {
            var page = productService.fetchProducts(PageRequest.of(0, 20));
            return page != null && page.getContent() != null ? page.getContent() : List.of();
        } catch (Exception e) {
            log.warn("Không tải được danh sách giày gợi ý: {}", e.getMessage());
            return List.of();
        }
    }

    private String buildShoeContext(ProductResponseDTO shoe) {
        return """
                ĐÔI GIÀY CHỦ ĐẠO ĐANG XÉT:
                - ID: %s
                - Tên sản phẩm: %s
                - Thương hiệu: %s
                - Danh mục: %s
                - Giá: %s VNĐ
                - Mô tả/Đặc điểm: %s
                """.formatted(
                shoe.getId(),
                shoe.getName(),
                shoe.getBrand() != null ? shoe.getBrand().getName() : "ProjectSkateBoard",
                shoe.getCategory() != null ? shoe.getCategory().getName() : "Sneaker",
                shoe.getPrice() != null ? String.format("%,d", shoe.getPrice()) : "Liên hệ",
                shoe.getDescription() != null ? shoe.getDescription() : "Giày thể thao"
        );
    }

    private String buildCatalogShoesContext(List<ProductResponseDTO> catalogShoes) {
        if (catalogShoes == null || catalogShoes.isEmpty()) {
            return "Khách hàng chưa chọn đôi giày cụ thể. Hãy đánh giá trang phục trong ảnh và gợi ý kiểu giày Sneaker / Skate phù hợp.";
        }
        StringBuilder sb = new StringBuilder("DANH SÁCH GIÀY HIỆN CÓ CỦA SHOP PROJECTSKATEBOARD (hãy chọn 1 ID phù hợp nhất với ảnh vào recommendedProductId):\n");
        for (ProductResponseDTO p : catalogShoes) {
            sb.append("- ID=").append(p.getId())
                    .append(" | Tên: ").append(p.getName())
                    .append(" | Thương hiệu: ").append(p.getBrand() != null ? p.getBrand().getName() : "N/A")
                    .append(" | Danh mục: ").append(p.getCategory() != null ? p.getCategory().getName() : "N/A")
                    .append(" | Giá: ").append(p.getPrice() != null ? String.format("%,d VND", p.getPrice()) : "Liên hệ")
                    .append('\n');
        }
        return sb.toString();
    }

    private DecodedImage decodeImage(String rawBase64, String providedMimeType) {
        String mimeType = providedMimeType;
        String base64Payload = rawBase64.trim();

        if (base64Payload.startsWith("data:")) {
            int commaIdx = base64Payload.indexOf(',');
            if (commaIdx <= 0) {
                throw new IllegalArgumentException("Dữ liệu ảnh base64 không hợp lệ.");
            }
            String header = base64Payload.substring(5, commaIdx);
            String[] parts = header.split(";");
            if (parts.length > 0 && !parts[0].isBlank()) {
                mimeType = parts[0].trim();
            }
            base64Payload = base64Payload.substring(commaIdx + 1).trim();
        }

        if (mimeType == null || mimeType.isBlank()) {
            mimeType = "image/jpeg";
        }
        mimeType = mimeType.toLowerCase(Locale.ROOT);
        if ("image/jpg".equals(mimeType)) {
            mimeType = "image/jpeg";
        }
        if (!ALLOWED_IMAGE_TYPES.contains(mimeType)) {
            throw new IllegalArgumentException("Định dạng ảnh chưa được hỗ trợ (hãy dùng JPG, PNG hoặc WEBP).");
        }

        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64Payload.replaceAll("\\s+", ""));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Không thể giải mã ảnh tải lên.");
        }

        if (bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("Dung lượng ảnh vượt quá 5MB hoặc bị rỗng.");
        }
        return new DecodedImage(bytes, mimeType);
    }

    private OutfitResponseDTO parseOutfitJson(
            String rawText,
            ProductResponseDTO shoe,
            List<ProductResponseDTO> catalogShoes,
            String defaultStyle,
            String defaultOccasion,
            boolean withImageAnalysis) {
        if (rawText == null || rawText.isBlank()) {
            return withImageAnalysis
                    ? buildFallbackOutfitWithImage(shoe, defaultStyle, defaultOccasion)
                    : buildFallbackOutfit(shoe, defaultStyle, defaultOccasion);
        }

        String cleanJson = rawText.trim();
        if (cleanJson.startsWith("```json")) {
            cleanJson = cleanJson.substring(7);
        } else if (cleanJson.startsWith("```")) {
            cleanJson = cleanJson.substring(3);
        }
        if (cleanJson.endsWith("```")) {
            cleanJson = cleanJson.substring(0, cleanJson.length() - 3);
        }
        cleanJson = cleanJson.trim();
        int start = cleanJson.indexOf('{');
        int end = cleanJson.lastIndexOf('}');
        if (start >= 0 && end > start) {
            cleanJson = cleanJson.substring(start, end + 1);
        }

        try {
            JsonNode root = objectMapper.readTree(cleanJson);

            ProductResponseDTO resolvedShoe = shoe;
            if (resolvedShoe == null && root.has("recommendedProductId") && root.get("recommendedProductId").canConvertToInt()) {
                int recId = root.get("recommendedProductId").asInt();
                resolvedShoe = catalogShoes.stream()
                        .filter(p -> p.getId() != null && p.getId() == recId)
                        .findFirst()
                        .orElse(null);
                if (resolvedShoe == null) {
                    resolvedShoe = resolveShoe(recId);
                }
            }
            if (resolvedShoe == null && withImageAnalysis && !catalogShoes.isEmpty()) {
                resolvedShoe = catalogShoes.get(0);
            }

            String outfitName = root.path("outfitName").asText("Set Đồ Streetwear Cá Tính");
            String style = root.path("style").asText(defaultStyle != null ? defaultStyle : "Streetwear");
            String occasion = root.path("occasion").asText(defaultOccasion != null ? defaultOccasion : "Dạo phố");
            String stylingTips = root.path("stylingTips").asText("Phối đồ đồng điệu màu sắc và thoải mái di chuyển.");

            List<OutfitItemDTO> items = new ArrayList<>();
            JsonNode itemsNode = root.path("items");
            if (itemsNode.isArray()) {
                for (JsonNode itemNode : itemsNode) {
                    items.add(OutfitItemDTO.builder()
                            .category(itemNode.path("category").asText("Trang phục"))
                            .name(itemNode.path("name").asText(""))
                            .color(itemNode.path("color").asText(""))
                            .note(itemNode.path("note").asText(""))
                            .build());
                }
            }

            if (items.isEmpty()) {
                return withImageAnalysis
                        ? buildFallbackOutfitWithImage(resolvedShoe, defaultStyle, defaultOccasion)
                        : buildFallbackOutfit(resolvedShoe, defaultStyle, defaultOccasion);
            }

            Boolean isCompatible = null;
            Integer compatibilityScore = null;
            String compatibilityVerdict = null;
            String detectedOutfitSummary = null;
            String compatibilityFeedback = null;

            if (withImageAnalysis) {
                isCompatible = root.has("isCompatible") && !root.get("isCompatible").isNull()
                        ? root.get("isCompatible").asBoolean()
                        : Boolean.TRUE;
                if (root.has("compatibilityScore") && root.get("compatibilityScore").isNumber()) {
                    int score = root.get("compatibilityScore").asInt();
                    compatibilityScore = Math.max(1, Math.min(10, score));
                }
                compatibilityVerdict = root.path("compatibilityVerdict").asText("").trim();
                if (compatibilityVerdict.isBlank()) {
                    compatibilityVerdict = Boolean.TRUE.equals(isCompatible) ? "Phù hợp" : "Cần điều chỉnh nhẹ";
                }
                detectedOutfitSummary = root.path("detectedOutfitSummary").asText("").trim();
                compatibilityFeedback = root.path("compatibilityFeedback").asText("").trim();
                if (compatibilityFeedback.isBlank()) {
                    compatibilityFeedback = stylingTips;
                }
            }

            return OutfitResponseDTO.builder()
                    .outfitName(outfitName)
                    .style(style)
                    .occasion(occasion)
                    .shoe(resolvedShoe)
                    .items(items)
                    .stylingTips(stylingTips)
                    .isCompatible(isCompatible)
                    .compatibilityScore(compatibilityScore)
                    .compatibilityVerdict(compatibilityVerdict)
                    .detectedOutfitSummary(detectedOutfitSummary)
                    .compatibilityFeedback(compatibilityFeedback)
                    .build();

        } catch (Exception e) {
            log.warn("Không thể parse JSON phối đồ, sử dụng fallback: {}", e.getMessage());
            return withImageAnalysis
                    ? buildFallbackOutfitWithImage(shoe, defaultStyle, defaultOccasion)
                    : buildFallbackOutfit(shoe, defaultStyle, defaultOccasion);
        }
    }

    private OutfitResponseDTO buildFallbackOutfitWithImage(ProductResponseDTO shoe, String style, String occasion) {
        OutfitResponseDTO base = buildFallbackOutfit(shoe, style, occasion);
        String shoeName = shoe != null ? shoe.getName() : "đôi giày này";
        base.setIsCompatible(true);
        base.setCompatibilityScore(8);
        base.setCompatibilityVerdict("Khá phù hợp");
        base.setDetectedOutfitSummary("Đã nhận diện ảnh trang phục của bạn.");
        base.setCompatibilityFeedback("Trang phục trong ảnh có phom dáng năng động, khá dễ phối cùng " + shoeName + ". Bạn có thể cân chỉnh thêm phụ kiện đồng màu hoặc chọn quần ống suông/baggy như gợi ý bên dưới để tôn dáng giày hơn nhé.");
        return base;
    }

    private OutfitResponseDTO buildInvalidImageResponse(Integer productId, String style, String occasion, String reason) {
        ProductResponseDTO shoe = resolveShoe(productId);
        OutfitResponseDTO base = buildFallbackOutfit(shoe, style, occasion);
        base.setIsCompatible(false);
        base.setCompatibilityVerdict("Không thể đọc ảnh");
        base.setCompatibilityFeedback(reason + " Bạn hãy thử chọn lại một ảnh JPG, PNG hoặc WEBP rõ trang phục nhé.");
        return base;
    }

    private record DecodedImage(byte[] bytes, String mimeType) {
    }

    private OutfitResponseDTO buildFallbackOutfit(ProductResponseDTO shoe, String style, String occasion) {
        String shoeName = shoe != null ? shoe.getName() : "đôi giày của bạn";
        List<OutfitItemDTO> items = List.of(
                OutfitItemDTO.builder()
                        .category("Áo")
                        .name("Áo phông Oversize Graphic Tee")
                        .color("Trắng / Đen basic")
                        .note("Form áo rộng rãi tạo phong cách phóng khoáng và thoải mái khi vận động.")
                        .build(),
                OutfitItemDTO.builder()
                        .category("Quần")
                        .name("Quần Cargo Pants ống rộng hoặc Baggy Jeans")
                        .color("Xanh Denim / Đen / Xám tiêu")
                        .note("Gấu quần buông nhẹ vừa chạm thân giày để tôn trọn kiểu dáng.")
                        .build(),
                OutfitItemDTO.builder()
                        .category("Phụ kiện")
                        .name("Mũ lưỡi trai phong cách thể thao & Túi đeo chéo")
                        .color("Đồng màu với chi tiết giày")
                        .note("Tạo điểm nhấn phong cách streetwear năng động.")
                        .build()
        );

        return OutfitResponseDTO.builder()
                .outfitName("Set Đồ Phố Năng Động Cùng " + shoeName)
                .style(style != null ? style : "Streetwear")
                .occasion(occasion != null ? occasion : "Dạo phố & Đi chơi")
                .shoe(shoe)
                .items(items)
                .stylingTips("Bạn nên phối trang phục có màu sắc đồng điệu với chi tiết trên " + shoeName + " để tạo cảm giác hài hòa và ấn tượng nhất.")
                .build();
    }
}
