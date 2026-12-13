package Project.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import Project.Model.DTO.Request.ChatFeedbackRequestDTO;
import Project.Model.DTO.Response.ChatFeedbackDashboardDTO;
import Project.Model.DTO.Response.ChatFeedbackResponseDTO;
import Project.Model.Entity.ChatFeedback;
import Project.Repository.ChatFeedbackRepository;

@ExtendWith(MockitoExtension.class)
class ChatFeedbackServiceTest {

    @Mock
    private ChatFeedbackRepository chatFeedbackRepository;

    @Mock
    private GeminiService geminiService;

    @InjectMocks
    private ChatFeedbackService chatFeedbackService;

    @Test
    void submitFeedback_helpfulTrue_shouldSaveAndIgnoreNegativeFields() {
        ChatFeedbackRequestDTO request = ChatFeedbackRequestDTO.builder()
                .productId(1)
                .intentType("OUTFIT_RECOMMENDATION")
                .userPrompt("Phối đồ với giày trắng")
                .aiResponse("Bạn có thể phối áo hoodie đen với quần jean xanh.")
                .helpful(true)
                .reason("Thông tin không chính xác")
                .comment("Nên bỏ qua")
                .build();

        when(chatFeedbackRepository.save(any(ChatFeedback.class))).thenAnswer(inv -> {
            ChatFeedback saved = inv.getArgument(0);
            saved.setId(10);
            saved.setCreatedAt(Instant.now());
            return saved;
        });

        ChatFeedbackResponseDTO res = chatFeedbackService.submitFeedback(request, 5, "user@gmail.com");

        assertThat(res.getId()).isEqualTo(10);
        assertThat(res.getHelpful()).isTrue();
        assertThat(res.getReason()).isNull();
        assertThat(res.getComment()).isNull();
        assertThat(res.getUserId()).isEqualTo(5);
        assertThat(res.getUserEmail()).isEqualTo("user@gmail.com");
    }

    @Test
    void submitFeedback_notHelpful_shouldSaveReasonAndComment() {
        ChatFeedbackRequestDTO request = ChatFeedbackRequestDTO.builder()
                .intentType("TEXT")
                .userPrompt("Có size 42 không?")
                .aiResponse("Không rõ.")
                .helpful(false)
                .reason("Thiếu thông tin")
                .comment("Không báo số lượng tồn kho")
                .build();

        when(chatFeedbackRepository.save(any(ChatFeedback.class))).thenAnswer(inv -> {
            ChatFeedback saved = inv.getArgument(0);
            saved.setId(11);
            return saved;
        });

        ChatFeedbackResponseDTO res = chatFeedbackService.submitFeedback(request, 5, "user@gmail.com");

        assertThat(res.getId()).isEqualTo(11);
        assertThat(res.getHelpful()).isFalse();
        assertThat(res.getReason()).isEqualTo("Thiếu thông tin");
        assertThat(res.getComment()).isEqualTo("Không báo số lượng tồn kho");
        assertThat(res.getFollowUpReply()).isNull();
        verify(geminiService, never()).chat(anyString());
    }

    @Test
    void submitFeedback_notHelpfulWithRequestFollowUp_shouldGenerateAndSaveFollowUpReply() {
        ChatFeedbackRequestDTO request = ChatFeedbackRequestDTO.builder()
                .intentType("TEXT")
                .userPrompt("Có size 42 không?")
                .aiResponse("Không rõ.")
                .helpful(false)
                .reason("Câu trả lời khó hiểu")
                .comment("Nói ngắn gọn hơn giúp mình")
                .requestFollowUp(true)
                .build();

        when(geminiService.chat(anyString())).thenReturn("Xin lỗi bạn! Hiện mẫu này có sẵn size 42 tại cửa hàng ạ.");
        when(chatFeedbackRepository.save(any(ChatFeedback.class))).thenAnswer(inv -> {
            ChatFeedback saved = inv.getArgument(0);
            saved.setId(15);
            return saved;
        });

        ChatFeedbackResponseDTO res = chatFeedbackService.submitFeedback(request, 5, "user@gmail.com");

        assertThat(res.getId()).isEqualTo(15);
        assertThat(res.getFollowUpReply()).isEqualTo("Xin lỗi bạn! Hiện mẫu này có sẵn size 42 tại cửa hàng ạ.");
        verify(geminiService).chat(anyString());
    }

    @Test
    void submitFeedback_updateExistingByDifferentUser_shouldThrow() {
        ChatFeedback existing = ChatFeedback.builder()
                .id(12)
                .userId(99)
                .aiResponse("Old response")
                .helpful(false)
                .build();

        when(chatFeedbackRepository.findById(12)).thenReturn(Optional.of(existing));

        ChatFeedbackRequestDTO request = ChatFeedbackRequestDTO.builder()
                .id(12)
                .helpful(true)
                .build();

        assertThatThrownBy(() -> chatFeedbackService.submitFeedback(request, 5, "user@gmail.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("không có quyền");
    }

    @Test
    void getFeedbackDashboard_shouldComputeStatsAndFilterCorrectly() {
        ChatFeedback f1 = ChatFeedback.builder()
                .id(1)
                .helpful(true)
                .aiResponse("OK")
                .build();
        ChatFeedback f2 = ChatFeedback.builder()
                .id(2)
                .helpful(false)
                .reason("Thông tin không chính xác")
                .aiResponse("Sai giá")
                .build();
        ChatFeedback f3 = ChatFeedback.builder()
                .id(3)
                .helpful(false)
                .aiResponse("Khó hiểu")
                .build();

        when(chatFeedbackRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(f1, f2, f3));

        ChatFeedbackDashboardDTO dashboard = chatFeedbackService.getFeedbackDashboard(false);

        assertThat(dashboard.getTotalFeedback()).isEqualTo(3);
        assertThat(dashboard.getHelpfulCount()).isEqualTo(1);
        assertThat(dashboard.getNotHelpfulCount()).isEqualTo(2);
        assertThat(dashboard.getHelpfulRate()).isEqualTo(33.3);
        assertThat(dashboard.getReasonCounts())
                .containsEntry("Thông tin không chính xác", 1L)
                .containsEntry("Không chọn lý do", 1L);
        assertThat(dashboard.getFeedbacks()).hasSize(2);
    }
}
