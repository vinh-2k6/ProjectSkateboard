package Project.Model.DTO.Response;

import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatFeedbackResponseDTO {

    private Integer id;
    private Integer userId;
    private String userEmail;
    private Integer productId;
    private String intentType;
    private String userPrompt;
    private String aiResponse;
    private Boolean helpful;
    private String reason;
    private String comment;
    private String followUpReply;
    private Instant createdAt;
    private Instant updatedAt;
}
