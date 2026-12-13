package Project.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import Project.Exception.ResourceNotFoundException;
import Project.Model.DTO.Request.ChatFeedbackRequestDTO;
import Project.Model.DTO.Response.ChatFeedbackDashboardDTO;
import Project.Model.DTO.Response.ChatFeedbackResponseDTO;
import Project.Model.Entity.ChatFeedback;
import Project.Repository.ChatFeedbackRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatFeedbackService {

    private final ChatFeedbackRepository chatFeedbackRepository;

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
        } else {
            entity.setReason(trimToNull(request.getReason()));
            entity.setComment(trimToNull(request.getComment()));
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
