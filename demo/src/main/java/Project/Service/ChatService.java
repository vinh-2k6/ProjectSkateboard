package Project.Service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import Project.Model.DTO.Request.ChatRequestDTO;
import Project.Model.DTO.Request.ProductSearchDTO;
import Project.Model.DTO.Response.ChatResponseDTO;
import Project.Model.DTO.Response.MarketComparisonResponseDTO;
import Project.Model.DTO.Response.OutfitResponseDTO;
import Project.Model.DTO.Response.ProductResponseDTO;
import Project.Model.Enum.MessageType;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class ChatService {

    private final ProductService productService;
    private final GeminiService geminiService;
    private final CategoryService categoryService;
    private final BrandService brandService;
    private final OutfitStylistService outfitStylistService;
    private final MarketComparisonService marketComparisonService;
    private final AiEvaluationService aiEvaluationService;

    @Autowired
    public ChatService(
            ProductService productService,
            GeminiService geminiService,
            CategoryService categoryService,
            BrandService brandService,
            OutfitStylistService outfitStylistService,
            MarketComparisonService marketComparisonService,
            AiEvaluationService aiEvaluationService) {
        this.productService = productService;
        this.geminiService = geminiService;
        this.categoryService = categoryService;
        this.brandService = brandService;
        this.outfitStylistService = outfitStylistService;
        this.marketComparisonService = marketComparisonService;
        this.aiEvaluationService = aiEvaluationService;
    }

    public ChatService(
            ProductService productService,
            GeminiService geminiService,
            CategoryService categoryService,
            BrandService brandService,
            OutfitStylistService outfitStylistService,
            MarketComparisonService marketComparisonService) {
        this(productService, geminiService, categoryService, brandService,
                outfitStylistService, marketComparisonService, null);
    }

    public ChatResponseDTO chat(String message) {
        return chat(new ChatRequestDTO(message, null));
    }

    public ChatResponseDTO chat(ChatRequestDTO request) {
        long startTime = System.currentTimeMillis();
        String message = request.getMessage() != null ? request.getMessage().trim() : "";
        Integer productId = request.getProductId();

        ChatResponseDTO response = executeChatFlow(request, message, productId);
        long latencyMs = System.currentTimeMillis() - startTime;

        if (aiEvaluationService != null && !message.isBlank()) {
            String intentType = response.getType() != null ? response.getType().name() : "TEXT";
            String groundTruth = buildGroundTruthSummary(response);
            aiEvaluationService.evaluateAndSave(
                    intentType,
                    productId,
                    message,
                    groundTruth,
                    response.getMessage(),
                    latencyMs
            );
        }

        return response;
    }

    private ChatResponseDTO executeChatFlow(ChatRequestDTO request, String message, Integer productId) {
        boolean hasImage = request.getImageBase64() != null && !request.getImageBase64().isBlank();

        // 1. So sánh giá shop với Shopee, Lazada, TikTok Shop
        if (!hasImage && ("MARKETPLACE_COMPARISON".equalsIgnoreCase(request.getType()) || isMarketComparisonIntent(message))) {
            return compareMarketplaces(productId, message);
        }

        // 2. Nếu người dùng gửi ảnh trang phục -> AI xem ảnh đánh giá độ hợp với đôi giày + gợi ý phối đồ thêm
        if (hasImage) {
            OutfitResponseDTO outfit = outfitStylistService.generateOutfitWithImage(
                    productId,
                    message,
                    request.getStyle(),
                    request.getOccasion(),
                    request.getImageBase64(),
                    request.getImageMimeType()
            );
            String replyMessage = (outfit.getCompatibilityFeedback() != null && !outfit.getCompatibilityFeedback().isBlank())
                    ? outfit.getCompatibilityFeedback()
                    : outfit.getStylingTips();
            return ChatResponseDTO.builder()
                    .type(MessageType.OUTFIT_RECOMMENDATION)
                    .message(replyMessage)
                    .data(outfit)
                    .products(outfit.getShoe() != null ? List.of(outfit.getShoe()) : List.of())
                    .build();
        }

        // 3. Nhận diện ý định phối đồ thuần text (AI Outfit Stylist)
        if ("OUTFIT_RECOMMENDATION".equalsIgnoreCase(request.getType()) || isOutfitIntent(message)) {
            OutfitResponseDTO outfit = outfitStylistService.generateOutfit(
                    productId,
                    message,
                    request.getStyle(),
                    request.getOccasion()
            );
            return ChatResponseDTO.builder()
                    .type(MessageType.OUTFIT_RECOMMENDATION)
                    .message(outfit.getStylingTips())
                    .data(outfit)
                    .products(outfit.getShoe() != null ? List.of(outfit.getShoe()) : List.of())
                    .build();
        }

        // 4. Nếu khách hàng đang xem hoặc hỏi về một sản phẩm cụ thể (có productId)
        if (productId != null) {
            return consultProductDetail(productId, message);
        }

        // 5. Luồng chung khi không có productId: Phân tích tìm kiếm hoặc chat thông thường
        return handleGeneralChat(message);
    }

    private String buildGroundTruthSummary(ChatResponseDTO response) {
        if (response.getProducts() == null || response.getProducts().isEmpty()) {
            return "Không tìm thấy sản phẩm khớp trong DB hoặc đây là câu hỏi hội thoại chung.";
        }
        StringBuilder sb = new StringBuilder();
        for (ProductResponseDTO p : response.getProducts()) {
            sb.append(String.format("- ID=%d | Tên=%s | Giá=%s VND | Tồn kho=%s | Mô tả=%s%n",
                    p.getId(),
                    p.getName(),
                    p.getPrice(),
                    p.getQuantity(),
                    p.getDescription()));
        }
        return sb.toString();
    }

    private ChatResponseDTO compareMarketplaces(Integer productId, String message) {
        try {
            MarketComparisonResponseDTO comparison = marketComparisonService.compare(productId, message);
            if (!comparison.isResolved()) {
                return new ChatResponseDTO(MessageType.TEXT, comparison.getSummary(), List.of());
            }
            return ChatResponseDTO.builder()
                    .type(MessageType.MARKETPLACE_COMPARISON)
                    .message(comparison.getSummary())
                    .data(comparison)
                    .products(comparison.getProduct() != null ? List.of(comparison.getProduct()) : List.of())
                    .build();
        } catch (Exception e) {
            log.error("Lỗi khi so sánh giá đa sàn: {}", e.getMessage());
            return new ChatResponseDTO(
                    MessageType.TEXT,
                    "Mình chưa đối chiếu được giá với các sàn lúc này. Bạn thử lại sau, hoặc mở trang sản phẩm rồi bấm So sánh sàn nhé.",
                    List.of()
            );
        }
    }

    private boolean isMarketComparisonIntent(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }
        String lower = message.toLowerCase();
        return lower.contains("so sánh")
                || lower.contains("so sanh")
                || lower.contains("đối chiếu")
                || lower.contains("doi chieu")
                || lower.contains("shopee")
                || lower.contains("lazada")
                || lower.contains("tiki")
                || lower.contains("tiktok")
                || lower.contains("tik tok")
                || lower.contains("sàn khác")
                || lower.contains("giá thị trường")
                || lower.contains("gia thi truong");
    }

    private boolean isOutfitIntent(String message) {
        if (message == null || message.isBlank()) return false;
        String lower = message.toLowerCase();
        return lower.contains("phối đồ") ||
               lower.contains("mix đồ") ||
               lower.contains("outfit") ||
               lower.contains("mặc gì") ||
               lower.contains("mặc với") ||
               lower.contains("hợp với quần") ||
               lower.contains("hợp với áo") ||
               lower.contains("set đồ") ||
               lower.contains("kết hợp với");
    }

    public ChatResponseDTO consultProductDetail(Integer productId, String userMessage) {
        try {
            ProductResponseDTO product = productService.fetchProductById(productId);

            String brandName = product.getBrand() != null ? product.getBrand().getName() : "ProjectSkateBoard";
            String categoryName = product.getCategory() != null ? product.getCategory().getName() : "Không xác định";
            String stockStatus = (product.getQuantity() != null && product.getQuantity() > 0)
                    ? "Còn hàng (" + product.getQuantity() + " sản phẩm)"
                    : "Tạm hết hàng";
            String formattedPrice = product.getPrice() != null
                    ? String.format("%,d VNĐ", product.getPrice())
                    : "Liên hệ";

            String prompt = """
                    Bạn là chuyên viên tư vấn bán hàng chuyên nghiệp, am hiểu và nhiệt tình của cửa hàng ProjectSkateBoard.
                    Khách hàng đang xem và hỏi về sản phẩm cụ thể sau:
                    - Tên sản phẩm: %s
                    - Thương hiệu: %s
                    - Danh mục: %s
                    - Giá bán: %s
                    - Tình trạng: %s
                    - Mô tả chi tiết: %s

                    Câu hỏi của khách hàng:
                    "%s"

                    QUY TẮC TƯ VẤN:
                    1. Trả lời trực tiếp, thân thiện, xưng hô "mình" - "bạn" (hoặc "ProjectSkateBoard").
                    2. Đánh giá ưu điểm, công dụng, độ phù hợp (ví dụ: người mới bắt đầu hay dân chuyên, phong cách đi kèm, độ bền) dựa trên thông tin sản phẩm trên.
                    3. Tuyệt đối KHÔNG tự bịa đặt thông số kỹ thuật hoặc giá bán khác với thông tin đã cung cấp.
                    4. Nếu khách hàng hỏi những chi tiết không có trong mô tả, hãy trung thực trả lời và gợi ý khách nhắn tin fanpage hoặc liên hệ hotline để được nhân viên hỗ trợ trực tiếp.
                    5. Trả lời bằng tiếng Việt, ngắn gọn, súc tích và dễ đọc.
                    """.formatted(
                    product.getName(),
                    brandName,
                    categoryName,
                    formattedPrice,
                    stockStatus,
                    product.getDescription() != null ? product.getDescription() : "Chưa có mô tả chi tiết",
                    (userMessage != null && !userMessage.isBlank()) ? userMessage : "Tư vấn chi tiết về sản phẩm này giúp mình nhé."
            );

            String reply = geminiService.chat(prompt);

            return ChatResponseDTO.builder()
                    .type(MessageType.PRODUCT_DETAIL)
                    .message(reply)
                    .products(List.of(product))
                    .data(product)
                    .build();

        } catch (Exception e) {
            log.error("Lỗi khi tư vấn chi tiết sản phẩm id={}: {}", productId, e.getMessage());
            return handleGeneralChat(userMessage);
        }
    }

    private ChatResponseDTO handleGeneralChat(String message) {
        if (message == null || message.isBlank()) {
            return new ChatResponseDTO(
                    MessageType.TEXT,
                    "Xin chào! Mình là tư vấn viên ProjectSkateBoard. Bạn cần tìm mẫu giày hay ván trượt nào?",
                    List.of()
            );
        }

        List<String> categories = categoryService.getCategoryNames();
        List<String> brands = brandService.getBrandNames();

        ProductSearchDTO criteria;
        try {
            criteria = geminiService.extractProductSearch(
                    message,
                    categories,
                    brands
            );
        } catch (Exception e) {
            log.warn("Không thể trích xuất tiêu chí tìm kiếm từ Gemini: {}", e.getMessage());
            criteria = new ProductSearchDTO(message, null, null, null, null);
        }

        boolean hasCriteria = criteria.getKeyword() != null ||
                criteria.getBrand() != null ||
                criteria.getMinPrice() != null ||
                criteria.getMaxPrice() != null ||
                criteria.getCategory() != null;

        if (!hasCriteria) {
            String reply = geminiService.chat("""
                    Bạn là chatbot của cửa hàng ProjectSkateBoard.
                    Hãy trả lời ngắn gọn, thân thiện câu hỏi của khách hàng bằng tiếng Việt.

                    Khách hàng:
                    %s
                    """.formatted(message));

            return new ChatResponseDTO(MessageType.TEXT, reply, List.of());
        }

        List<ProductResponseDTO> products = productService.searchProducts(
                criteria.getKeyword(),
                criteria.getBrand(),
                criteria.getMinPrice(),
                criteria.getMaxPrice(),
                criteria.getCategory()
        );

        StringBuilder productInfo = new StringBuilder();
        for (ProductResponseDTO product : products) {
            productInfo.append("- ")
                    .append(product.getName())
                    .append(" - ")
                    .append(product.getPrice())
                    .append(" VND\n");
        }

        String prompt = """
                Bạn là chatbot của cửa hàng ProjectSkateBoard.

                Khách hàng hỏi:
                %s

                Các sản phẩm tìm được trong database:
                %s

                Hãy tư vấn cho khách hàng dựa trên danh sách sản phẩm trên.
                Không được tự tạo ra sản phẩm không có trong danh sách.
                Nếu danh sách sản phẩm trống, hãy nói rằng hiện tại không tìm thấy sản phẩm phù hợp.
                Trả lời bằng tiếng Việt.
                """.formatted(message, productInfo);

        String reply = geminiService.chat(prompt);

        return new ChatResponseDTO(MessageType.TEXT, reply, products);
    }
}
