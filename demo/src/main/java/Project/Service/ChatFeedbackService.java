package Project.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import Project.Exception.ResourceNotFoundException;
import Project.Model.DTO.Request.ChatFeedbackRequestDTO;
import Project.Model.DTO.Response.ChatFeedbackDashboardDTO;
import Project.Model.DTO.Response.ChatFeedbackResponseDTO;
import Project.Model.DTO.Response.ProductResponseDTO;
import Project.Model.Entity.ChatFeedback;
import Project.Model.Entity.MarketplaceListing;
import Project.Repository.ChatFeedbackRepository;
import Project.Repository.MarketplaceListingRepository;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class ChatFeedbackService {

    private final ChatFeedbackRepository chatFeedbackRepository;
    private final GeminiService geminiService;
    private final ProductService productService;
    private final MarketplaceListingRepository marketplaceListingRepository;

    @Autowired
    public ChatFeedbackService(
            ChatFeedbackRepository chatFeedbackRepository,
            @Nullable GeminiService geminiService,
            @Nullable ProductService productService,
            @Nullable MarketplaceListingRepository marketplaceListingRepository) {
        this.chatFeedbackRepository = chatFeedbackRepository;
        this.geminiService = geminiService;
        this.productService = productService;
        this.marketplaceListingRepository = marketplaceListingRepository;
    }

    public ChatFeedbackService(ChatFeedbackRepository chatFeedbackRepository) {
        this(chatFeedbackRepository, null, null, null);
    }

    public ChatFeedbackResponseDTO submitFeedback(
            ChatFeedbackRequestDTO request,
            Integer currentUserId,
            String currentUserEmail) {

        if (request == null || request.getHelpful() == null) {
            throw new IllegalArgumentException("Vui lòng chọn đánh giá hữu ích hoặc không hữu ích");
        }

        ChatFeedback entity;
        if (request.getId() != null) {
            entity = chatFeedbackRepository.findById(request.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đánh giá chatbot"));
            if (entity.getUserId() != null && currentUserId != null && !entity.getUserId().equals(currentUserId)) {
                throw new IllegalArgumentException("Bạn không có quyền cập nhật đánh giá này");
            }
        } else {
            String aiResponse = trimToNull(request.getAiResponse());
            if (aiResponse == null) {
                throw new IllegalArgumentException("Nội dung câu trả lời AI không được để trống");
            }
            entity = ChatFeedback.builder()
                    .userId(currentUserId)
                    .userEmail(trimToNull(currentUserEmail))
                    .productId(request.getProductId())
                    .intentType(trimToNull(request.getIntentType()))
                    .userPrompt(trimToNull(request.getUserPrompt()))
                    .aiResponse(aiResponse)
                    .build();
        }

        boolean isHelpful = Boolean.TRUE.equals(request.getHelpful());
        entity.setHelpful(isHelpful);

        if (isHelpful) {
            entity.setReason(null);
            entity.setComment(null);
            entity.setFollowUpReply(null);
        } else {
            entity.setReason(trimToNull(request.getReason()));
            entity.setComment(trimToNull(request.getComment()));

            if (Boolean.TRUE.equals(request.getRequestFollowUp())) {
                String followUpReply = generateFollowUpExplanation(entity);
                entity.setFollowUpReply(followUpReply);
            }
        }

        ChatFeedback saved = chatFeedbackRepository.save(entity);
        return toDTO(saved);
    }

    public ChatFeedbackDashboardDTO getFeedbackDashboard(Boolean helpfulFilter) {
        List<ChatFeedback> all = chatFeedbackRepository.findAllByOrderByCreatedAtDesc();

        long helpfulCount = all.stream().filter(f -> Boolean.TRUE.equals(f.getHelpful())).count();
        long notHelpfulCount = all.stream().filter(f -> Boolean.FALSE.equals(f.getHelpful())).count();
        long total = all.size();
        double helpfulRate = total == 0 ? 0.0 : Math.round((helpfulCount * 1000.0) / total) / 10.0;

        Map<String, Long> reasonCounts = new LinkedHashMap<>();
        for (ChatFeedback item : all) {
            if (Boolean.FALSE.equals(item.getHelpful())) {
                String label = trimToNull(item.getReason());
                if (label == null) {
                    label = "Không chọn lý do";
                }
                reasonCounts.merge(label, 1L, Long::sum);
            }
        }

        List<ChatFeedbackResponseDTO> filtered = all.stream()
                .filter(f -> helpfulFilter == null || helpfulFilter.equals(f.getHelpful()))
                .map(this::toDTO)
                .toList();

        return ChatFeedbackDashboardDTO.builder()
                .totalFeedback(total)
                .helpfulCount(helpfulCount)
                .notHelpfulCount(notHelpfulCount)
                .helpfulRate(helpfulRate)
                .reasonCounts(reasonCounts)
                .feedbacks(filtered)
                .build();
    }

    private String generateFollowUpExplanation(ChatFeedback entity) {
        if (geminiService == null) {
            return buildFallbackFollowUp(entity);
        }

        String productContext = buildProductContext(entity.getProductId());
        String prompt = """
                Bạn là trợ lý tư vấn AI của cửa hàng ProjectSkateBoard.
                Khách hàng vừa đánh giá câu trả lời trước của bạn là CHƯA HỮU ÍCH (👎) và gửi phản ánh để bạn giải thích / trả lời lại.

                [LOẠI TƯ VẤN]: %s
                [CÂU HỎI BAN ĐẦU CỦA KHÁCH]:
                %s

                [CÂU TRẢ LỜI TRƯỚC CỦA BẠN]:
                %s

                [LÝ DO KHÁCH CHỌN]: %s
                [MÔ TẢ CỤ THỂ CỦA KHÁCH]:
                %s

                [DỮ LIỆU GỐC TỪ DATABASE (NẾU CÓ)]:
                %s

                YÊU CẦU TRẢ LỜI LẠI:
                1. Xin lỗi ngắn gọn (1 câu, thân thiện, xưng "mình" - "bạn") và đi thẳng vào việc khắc phục đúng phản ánh của khách:
                   - Nếu lý do là "Thông tin không chính xác": đối chiếu dữ liệu gốc ở trên để đính chính rõ ràng; tuyệt đối không tự bịa số liệu/giá/tồn kho không có trong dữ liệu.
                   - Nếu lý do là "Không liên quan đến câu hỏi": trả lời lại đúng trọng tâm câu hỏi ban đầu và yêu cầu cụ thể của khách.
                   - Nếu lý do là "Câu trả lời khó hiểu": diễn đạt lại thật đơn giản, chia ý ngắn gọn, dễ hiểu.
                   - Nếu lý do là "Thiếu thông tin": bổ sung thông tin chi tiết hơn từ dữ liệu sẵn có, hoặc nêu rõ những gì còn thiếu và hỏi thêm 1-2 ý ngắn gọn nếu cần khách làm rõ.
                2. Trả lời bằng tiếng Việt tự nhiên, súc tích, không lặp lại máy móc nguyên văn câu cũ.
                """.formatted(
                entity.getIntentType() != null ? entity.getIntentType() : "TEXT",
                entity.getUserPrompt() != null ? entity.getUserPrompt() : "(Không có câu hỏi cụ thể)",
                entity.getAiResponse(),
                entity.getReason() != null ? entity.getReason() : "Không chọn lý do cụ thể",
                entity.getComment() != null ? entity.getComment() : "Không có mô tả thêm",
                productContext
        );

        try {
            String reply = trimToNull(geminiService.chat(prompt));
            return reply != null ? reply : buildFallbackFollowUp(entity);
        } catch (Exception e) {
            log.warn("Không thể tạo câu trả lời giải thích lại từ Gemini: {}", e.getMessage());
            return buildFallbackFollowUp(entity);
        }
    }

    private String buildProductContext(Integer productId) {
        if (productId == null || productService == null) {
            return "Không gắn với sản phẩm cụ thể.";
        }
        try {
            ProductResponseDTO product = productService.fetchProductById(productId);
            if (product == null) {
                return "Không tìm thấy sản phẩm #" + productId + " trong database.";
            }
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("- Sản phẩm #%d: %s | Thương hiệu: %s | Danh mục: %s | Giá shop: %s VND | Tồn kho: %s%n- Mô tả: %s%n",
                    product.getId(),
                    product.getName(),
                    product.getBrand() != null ? product.getBrand().getName() : "N/A",
                    product.getCategory() != null ? product.getCategory().getName() : "N/A",
                    product.getPrice(),
                    product.getQuantity(),
                    product.getDescription() != null ? product.getDescription() : "Chưa có mô tả"));

            if (marketplaceListingRepository != null) {
                List<MarketplaceListing> listings = marketplaceListingRepository.findByProduct_Id(productId);
                if (!listings.isEmpty()) {
                    sb.append("- Dữ liệu đối chiếu các sàn đã lưu:\n");
                    for (MarketplaceListing listing : listings) {
                        sb.append(String.format("  + %s: %s | Giá=%s VND | Rating=%s | Đã bán=%s%n",
                                listing.getPlatform(),
                                listing.getListingTitle(),
                                listing.getPrice(),
                                listing.getRating(),
                                listing.getSoldCount()));
                    }
                }
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("Không lấy được ngữ cảnh sản phẩm id={}: {}", productId, e.getMessage());
            return "Không lấy được thông tin chi tiết sản phẩm #" + productId + ".";
        }
    }

    private String buildFallbackFollowUp(ChatFeedback entity) {
        String reason = entity.getReason() != null ? entity.getReason() : "";
        return switch (reason) {
            case "Câu trả lời khó hiểu" ->
                    "Xin lỗi bạn vì câu trả lời trước chưa rõ ràng. Bạn cho mình biết phần nào bạn đang muốn làm rõ hơn để mình giải thích ngắn gọn lại nhé!";
            case "Thiếu thông tin" ->
                    "Xin lỗi bạn vì câu trả lời trước còn thiếu thông tin. Bạn có thể nhắn thêm chi tiết cần xem (như size giày, tầm giá, chất liệu hoặc phong cách phối đồ) để mình hỗ trợ đầy đủ hơn nhé!";
            case "Thông tin không chính xác" ->
                    "Cảm ơn bạn đã phản ánh! Mình đã ghi nhận nội dung chưa chính xác này để kiểm tra lại. Bạn có thể mở trực tiếp trang sản phẩm để đối chiếu giá và tồn kho theo size mới nhất nhé.";
            case "Không liên quan đến câu hỏi" ->
                    "Xin lỗi bạn vì câu trả lời trước chưa đi đúng trọng tâm. Bạn hãy nhắn lại ngắn gọn yêu cầu chính của bạn để mình trả lời đúng ý hơn nhé!";
            default ->
                    "Cảm ơn bạn đã góp ý! Bạn có thể nhắn rõ hơn điều bạn đang cần tìm để mình hỗ trợ lại chính xác hơn nhé.";
        };
    }

    private ChatFeedbackResponseDTO toDTO(ChatFeedback entity) {
        return ChatFeedbackResponseDTO.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .userEmail(entity.getUserEmail())
                .productId(entity.getProductId())
                .intentType(entity.getIntentType())
                .userPrompt(entity.getUserPrompt())
                .aiResponse(entity.getAiResponse())
                .helpful(entity.getHelpful())
                .reason(entity.getReason())
                .comment(entity.getComment())
                .followUpReply(entity.getFollowUpReply())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
