package Project.Controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import Project.Model.DTO.Request.ChatRequestDTO;
import Project.Model.DTO.Response.ChatResponseDTO;
import Project.Model.Entity.AiEvaluation;
import Project.Repository.AiEvaluationRepository;
import Project.Service.ChatService;

@RestController
@RequestMapping("/api/v1")
public class ChatController {

    private final ChatService chatService;
    private final AiEvaluationRepository aiEvaluationRepository;

    @Autowired
    public ChatController(ChatService chatService, AiEvaluationRepository aiEvaluationRepository) {
        this.chatService = chatService;
        this.aiEvaluationRepository = aiEvaluationRepository;
    }

    public ChatController(ChatService chatService) {
        this(chatService, null);
    }

    @PostMapping("/chat")
    public ChatResponseDTO chat(@RequestBody ChatRequestDTO request) {
        return chatService.chat(request);
    }

    @GetMapping("/chat/evaluations")
    public List<AiEvaluation> getRecentEvaluations() {
        if (aiEvaluationRepository == null) {
            return List.of();
        }
        return aiEvaluationRepository.findTop20ByOrderByCreatedAtDesc();
    }
}
