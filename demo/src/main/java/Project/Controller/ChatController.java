package Project.Controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import Project.Helper.ApiResponse;
import Project.Model.DTO.Request.ChatFeedbackRequestDTO;
import Project.Model.DTO.Request.ChatRequestDTO;
import Project.Model.DTO.Response.ChatFeedbackDashboardDTO;
import Project.Model.DTO.Response.ChatFeedbackResponseDTO;
import Project.Model.DTO.Response.ChatResponseDTO;
import Project.Service.ChatFeedbackService;
import Project.Service.ChatService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
public class ChatController {

    private final ChatService chatService;

    @Autowired(required = false)
    private ChatFeedbackService chatFeedbackService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/chat")
    public ChatResponseDTO chat(@RequestBody ChatRequestDTO request) {
        return chatService.chat(request);
    }

    @PostMapping("/chat/feedback")
    public ResponseEntity<ApiResponse<ChatFeedbackResponseDTO>> submitFeedback(
            @Valid @RequestBody ChatFeedbackRequestDTO request) {
        if (chatFeedbackService == null) {
            return ApiResponse.success(null, "Dịch vụ đánh giá chưa sẵn sàng.");
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Integer userId = extractUserId(auth);
        String userEmail = extractUserEmail(auth);
        ChatFeedbackResponseDTO saved = chatFeedbackService.submitFeedback(request, userId, userEmail);
        return ApiResponse.success(saved, "Cảm ơn bạn đã đánh giá câu trả lời!");
    }

    @GetMapping("/chat/feedback")
    public ResponseEntity<ApiResponse<ChatFeedbackDashboardDTO>> getFeedbackDashboard(
            @RequestParam(required = false) Boolean helpful) {
        if (chatFeedbackService == null) {
            return ApiResponse.success(ChatFeedbackDashboardDTO.builder()
                    .totalFeedback(0)
                    .helpfulCount(0)
                    .notHelpfulCount(0)
                    .helpfulRate(0.0)
                    .feedbacks(List.of())
                    .build());
        }
        return ApiResponse.success(chatFeedbackService.getFeedbackDashboard(helpful));
    }

    private Integer extractUserId(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            return null;
        }
        Object rawId = jwt.getClaim("id");
        if (rawId instanceof Number num) {
            return num.intValue();
        }
        if (rawId instanceof String str && !str.isBlank()) {
            try {
                return Integer.valueOf(str);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private String extractUserEmail(Authentication auth) {
        if (auth == null) {
            return null;
        }
        if (auth.getPrincipal() instanceof Jwt jwt) {
            return jwt.getSubject();
        }
        return auth.getName();
    }
}